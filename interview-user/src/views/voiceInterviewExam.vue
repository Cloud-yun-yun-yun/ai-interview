<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Close, Microphone, Mute, Phone } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import robotFace from '@/assets/robot_face.png'
import {
  getVoiceApiKey, getVoice, getVoiceWorkspaceId, getClientToken, loadUserConfig, VOICE_PRESETS
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL, buildInstructions } from '@/utils/omniRealtime'
import { VoiceSocket } from '@/utils/voiceSocket'
import { buildInterviewPrompt, finishVoiceSession, saveInterviewMemory } from '@/api/business'
import { createRecorder, sendPcmInChunks, PcmPlayer } from '@/utils/audio'
import type { RecorderHandlers } from '@/utils/audio'

const router = useRouter()
const route = useRoute()

// ==================== 页面状态 ====================
/** idle 未开始 / connecting 连接中 / connected 已连接 / listening 聆听 / thinking 思考 / speaking 播放 / closed 关闭 */
const state = ref('idle')
const statusText = ref('准备就绪，点击下方电话按钮开始面试')
const timerText = ref('00:00:00')
const transcript = ref('')
/** 当前这一轮 AI 回复的累积文本（流式 delta 逐字追加，回复结束时收成一条） */
let currentMessage = ''
/** 本场面试收集到的 AI 完整问题（内存表），结束时一次性上报后端持久化 */
const aiMessages: string[] = []
const micOn = ref(false)
const interviewStarted = ref(false)
const disconnected = ref(false)
const finished = ref(false)

const startedAt = ref(0)
let timerHandle: ReturnType<typeof setInterval> | null = null
let uploadWatchdog: ReturnType<typeof setTimeout> | null = null
let replyWatchdog: ReturnType<typeof setTimeout> | null = null
let manualClose = false

// 配置摘要：由准备页通过 query 传入，后端编排提示词成功后用返回值覆盖为权威数据
// API Key 每次开始时读取界面「模型配置」里保存的统一 Key
/** 方向 id / 简历 id：传给后端编排接口 */
/** 会话 id：路径参数，进入本页时已由准备页登记 */
const sessionId = computed(() => (route.params.sessionId as string) || '')
const directionId = computed(() => (route.query.directionId as string) || '')
const resumeId = computed(() => (route.query.resumeId as string) || '')
/** 面试方向名称：来自准备页，直接进本页时兜底 */
const directionName = ref((route.query.direction as string) || '通用面试')
const resumeName = ref((route.query.resume as string) || '')
const voiceName = computed(() => {
  const v = getVoice()
  return VOICE_PRESETS.find(p => p.id === v)?.label || v
})
const resumeSummary = computed(() => resumeName.value || '未选择')
const isSpeaking = computed(() => state.value === 'speaking')

let client: VoiceSocket | null = null
let recorder: Awaited<ReturnType<typeof createRecorder>> | null = null
let player: PcmPlayer | null = null

// 转录文本清洗：去掉偶发的语音风格标签
function cleanTranscript(text: string) {
  return String(text || '')
    .replace(/<tags\b[^>]*>[\s\S]*?<\/tags\s*>/gi, '')
    .replace(/<\/?tags\b[^>]*>/gi, '')
    .replace(/<\/?[a-zA-Z][a-zA-Z0-9_-]*\s*\/?>/g, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}
const displayTranscript = computed(() => cleanTranscript(transcript.value))

function formatDuration(seconds: number) {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(Math.floor(seconds / 3600))}:${pad(Math.floor((seconds % 3600) / 60))}:${pad(seconds % 60)}`
}

function clearWatchdogs() {
  if (uploadWatchdog) { clearTimeout(uploadWatchdog); uploadWatchdog = null }
  if (replyWatchdog) { clearTimeout(replyWatchdog); replyWatchdog = null }
}

function armUploadWatchdog() {
  if (uploadWatchdog) clearTimeout(uploadWatchdog)
  uploadWatchdog = setTimeout(() => {
    uploadWatchdog = null
    if (finished.value || disconnected.value) return
    statusText.value = '录音处理超时，请重新点击麦克风再说一次'
    micOn.value = false
    state.value = 'connected'
  }, 15000)
}

function armReplyWatchdog() {
  if (replyWatchdog) clearTimeout(replyWatchdog)
  replyWatchdog = setTimeout(() => {
    replyWatchdog = null
    if (finished.value || disconnected.value) return
    statusText.value = 'AI 未回复，请重新点击麦克风再说一次'
    micOn.value = false
    state.value = 'connected'
  }, 20000)
}

function startTimer() {
  timerHandle = setInterval(() => {
    if (!startedAt.value) return
    timerText.value = formatDuration(Math.floor((Date.now() - startedAt.value) / 1000))
  }, 1000)
}

/** 连接断开 / 异常：取消本次面试，回到未开始态 */
function resetInterview(reason?: string) {
  if (finished.value || disconnected.value) return
  disconnected.value = true
  manualClose = true
  clearWatchdogs()
  if (timerHandle) { clearInterval(timerHandle); timerHandle = null }
  startedAt.value = 0
  timerText.value = '00:00:00'
  recorder?.stop()
  player?.stop()
  client?.close()
  client = null
  micOn.value = false
  state.value = 'idle'
  interviewStarted.value = false
  transcript.value = ''
  currentMessage = ''
  statusText.value = '连接已断开，请点击绿色按钮重新开始面试'
  ElMessage.warning(reason || '面试已中断，请重新开始')
  console.warn('[voiceInterview] WebSocket 断开：' + (reason || '未知原因'))
}

/** 点击绿色电话按钮：建立 WSS 连接，开始面试 */
async function startInterview() {
  if (finished.value || interviewStarted.value) return
  // 页面刷新后若内存配置为空，凭本地 token 再从服务端拉一次
  if (!getVoiceApiKey() || !getVoiceWorkspaceId()) {
    await loadUserConfig().catch(() => {})
  }
  const apiKey = getVoiceApiKey()
  if (!apiKey) {
    ElMessage.warning('请先在「自助面试」页面完成模型配置')
    return
  }
  const workspaceId = getVoiceWorkspaceId()
  if (!workspaceId) {
    ElMessage.warning('请先在「自助面试」页面填写百炼业务空间 ID（形如 ws-xxxxxxxx）')
    return
  }
  const token = getClientToken()
  if (!token) {
    ElMessage.warning('登录凭证缺失，请先在「自助面试」页面重新保存模型配置')
    return
  }

  disconnected.value = false
  manualClose = false
  interviewStarted.value = true

  player?.unlock()

  // 向后端请求编排好的系统提示词（方向 id + 简历 id + 自定义 JD，简历正文由后端读取）
  statusText.value = '正在编排面试题目…'
  let instructions = ''
  try {
    const customJd = sessionStorage.getItem('interview_custom_jd') || ''
    const vo = await buildInterviewPrompt(directionId.value || 'general', resumeId.value || null, customJd)
    if (vo && vo.instructions) {
      instructions = vo.instructions
      // 用后端返回的权威名称覆盖摘要
      if (vo.directionName) directionName.value = vo.directionName
      if (vo.resumeName !== undefined) resumeName.value = vo.resumeName
    }
  } catch (e) {
    console.warn('[voiceInterview] 后端提示词编排失败，改用本地提示词兜底：', e)
  }
  if (!instructions) {
    instructions = buildInstructions('', directionName.value)
  }

  startedAt.value = Date.now()
  statusText.value = '正在连接…'
  state.value = 'connecting'
  clearWatchdogs()
  startTimer()

  client = new VoiceSocket({
    onReady: () => {
      state.value = 'connected'
      statusText.value = '连接成功，AI 面试官正在准备提问'
    },
    onAssistantStart: () => {
      currentMessage = ''
    },
    onAssistantText: (delta) => {
      transcript.value += delta
      currentMessage += delta
      if (replyWatchdog) { clearTimeout(replyWatchdog); replyWatchdog = null }
    },
    onAudio: (delta) => {
      player?.push(delta)
      if (replyWatchdog) { clearTimeout(replyWatchdog); replyWatchdog = null }
    },
    onAudioDone: () => {
      player?.finish()
      // 一条完整 AI 回复说完：清洗后收进内存表，供面试结束持久化
      const question = cleanTranscript(currentMessage)
      currentMessage = ''
      if (question) aiMessages.push(question)
    },
    onThinking: () => {
      state.value = 'thinking'
      statusText.value = 'AI 面试官正在思考…'
    },
    onError: (message) => resetInterview(message),
    onClose: () => {
      if (!manualClose && !disconnected.value) {
        resetInterview('连接已关闭')
      }
    },
  })
  // WSS 握手 token：这里传客户端登录记忆 token（客户端身份），模型 key 仍随会话 payload 下发
  client.connect(token, {
    apiKey,
    workspaceId,
    model: DEFAULT_OMNI_MODEL,
    voice: getVoice(),
    instructions,
  })
}

/** 点击麦克风：开始录音 / 结束录音并提交 */
async function toggleMic() {
  if (finished.value || disconnected.value) return
  if (!client) {
    ElMessage.info('请先点击绿色电话按钮开始面试')
    return
  }
  if (micOn.value) {
    recorder?.stop()
    statusText.value = '录音结束，正在读取录音…'
    armUploadWatchdog()
    return
  }
  if (!recorder) {
    statusText.value = '录音设备尚未就绪'
    return
  }
  player?.stop()
  micOn.value = true
  state.value = 'listening'
  statusText.value = '正在启动麦克风…'
  try {
    await recorder.start()
  } catch (e) {
    micOn.value = false
    state.value = 'connected'
    statusText.value = '无法启动麦克风：' + ((e as Error)?.message || '未知错误')
  }
}

const recorderHandlers: RecorderHandlers = {
  onStart: () => {
    if (disconnected.value || finished.value) return
    micOn.value = true
    state.value = 'listening'
    statusText.value = '正在聆听…（再次点击麦克风结束）'
  },
  onStop: async (base64) => {
    micOn.value = false
    clearWatchdogs()
    if (disconnected.value || finished.value) return
    if (!client || !base64) {
      statusText.value = base64 ? '连接已断开' : '未采集到声音，请重试'
      return
    }
    statusText.value = '正在上传录音…'
    const chunks = await sendPcmInChunks(
      (b) => client!.sendAudio(b),
      base64,
      (sent, total) => {
        if (disconnected.value || finished.value) return
        statusText.value = `正在上传录音（${sent}/${total} 块）…`
      }
    )
    if (disconnected.value || finished.value) return
    statusText.value = `已上传录音（${chunks} 块），等待回复…`
    armReplyWatchdog()
    client.commit()
  },
  onError: (message) => {
    micOn.value = false
    clearWatchdogs()
    if (disconnected.value || finished.value) return
    statusText.value = '录音失败：' + message
  },
}

/** 向后端上报面试结束（持久化 AI 历史提问）；用 flag 防止重复上报 */
let finishReported = false
function reportFinish() {
  if (finishReported || !sessionId.value) return
  finishReported = true
  finishVoiceSession(sessionId.value).catch(e => console.warn('上报面试结束失败：', e))

  // 把本场收集的 AI 完整问题落库，作为下次同方向面试的历史记忆
  // 若本轮末尾还有未收口的文本，先补收
  const tail = cleanTranscript(currentMessage)
  currentMessage = ''
  if (tail) aiMessages.push(tail)
  if (aiMessages.length) {
    saveInterviewMemory(sessionId.value, directionId.value || 'general', [...aiMessages])
      .catch(e => console.warn('上报面试记忆失败：', e))
  }
}

/** 点击红色 X：结束面试并退出 */
function finishInterview() {
  if (disconnected.value) { reportFinish(); router.back(); return }
  if (finished.value) return
  finished.value = true
  manualClose = true
  if (timerHandle) clearInterval(timerHandle)
  recorder?.stop()
  player?.stop()
  clearWatchdogs()
  client?.close()
  client = null
  micOn.value = false
  reportFinish()
  ElMessage.success('面试已结束')
  router.back()
}

onMounted(async () => {
  player = new PcmPlayer({
    onStart: () => {
      if (disconnected.value || finished.value) return
      state.value = 'speaking'
      statusText.value = 'AI 面试官正在提问…'
    },
    onEnd: () => {
      if (!finished.value && !disconnected.value && state.value === 'speaking') {
        state.value = 'connected'
        statusText.value = '点击麦克风回答，或结束面试'
      }
    },
    onError: (message) => {
      if (disconnected.value || finished.value) return
      statusText.value = '语音播放失败：' + message
    },
  })
  try {
    recorder = await createRecorder(recorderHandlers)
  } catch (e) {
    statusText.value = '麦克风不可用，请检查浏览器权限：' + ((e as Error)?.message || '')
  }
})

onBeforeUnmount(() => {
  if (timerHandle) clearInterval(timerHandle)
  recorder?.stop()
  player?.stop()
  clearWatchdogs()
  manualClose = true
  client?.close()
  client = null
  // 退出即结束：兜底上报，确保离开页面也标记 FINISHED
  reportFinish()
})
</script>

<template>
  <div class="voice-page">
    <h2 class="page-title">AI 模拟面试</h2>

    <!-- 配置摘要：左上角小卡片 -->
    <div class="config-summary">
      <div class="summary-row">面试方向：{{ directionName }}</div>
      <div class="summary-row">简历：{{ resumeSummary }}</div>
      <div class="summary-row">音色：{{ voiceName }}</div>
    </div>

    <div class="stage">
      <div class="avatar-wrap">
        <div
            v-for="n in 3"
            :key="n"
            class="pulse"
            :class="{ 'pulse-active': isSpeaking }"
            :style="{ animationDelay: (n - 1) * 0.4 + 's' }"
        />
        <div class="avatar" :class="{ 'avatar-speaking': isSpeaking }">
          <img class="robot-img" :src="robotFace" alt="AI 面试官" />
        </div>
      </div>

      <div class="timer">{{ timerText }}</div>
      <div class="status" :class="{ 'status-error': disconnected }">{{ statusText }}</div>

      <!-- 字幕：占满计时与状态下方的全部空间 -->
      <div class="transcript">
        <div v-if="displayTranscript" class="transcript-text">{{ displayTranscript }}</div>
        <div v-else class="transcript-placeholder">面试官的问题将在这里显示</div>
      </div>
    </div>

    <div class="controls">
      <button class="circle-btn mic-btn" :class="{ 'mic-on': micOn }" @click="toggleMic" title="回答（点击说话）">
        <el-icon :size="26"><Microphone v-if="micOn" /><Mute v-else /></el-icon>
      </button>
      <button class="circle-btn hangup-btn" @click="finishInterview" title="结束面试">
        <el-icon :size="26"><Close /></el-icon>
      </button>
      <button
          class="circle-btn start-btn"
          :class="{ 'start-btn-disabled': interviewStarted }"
          :disabled="interviewStarted"
          @click="startInterview"
          title="开始面试"
      >
        <el-icon :size="28"><Phone /></el-icon>
      </button>
    </div>
  </div>
</template>

<style scoped>
.voice-page {
  position: relative;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #e9e6fb 0%, #f1eefd 45%, #f8f6ff 100%);
  border-radius: 16px;
  font-family: -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Helvetica Neue', sans-serif;
  color: #1b1b4d;
  box-sizing: border-box;
  overflow: hidden;
}

.page-title {
  margin: 0;
  padding: 22px 0 6px;
  text-align: center;
  font-size: 20px;
  font-weight: 700;
  color: #1a1a56;
  flex-shrink: 0;
}

.stage {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 0 24px;
}

.avatar-wrap {
  position: relative;
  width: 260px;
  height: 260px;
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.pulse {
  position: absolute;
  width: 230px;
  height: 230px;
  border-radius: 50%;
  background: rgba(126, 145, 247, 0.18);
  opacity: 0;
}

.pulse-active {
  animation: pulse-anim 1.4s ease-out infinite;
}

@keyframes pulse-anim {
  0% { transform: scale(0.7); opacity: 0.5; }
  100% { transform: scale(1.2); opacity: 0; }
}

.avatar {
  width: 196px;
  height: 196px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 16px 48px rgba(80, 70, 150, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.3s ease;
}

.avatar-speaking {
  transform: scale(1.05);
}

.robot-img {
  width: 164px;
  height: 164px;
  object-fit: contain;
}

.timer {
  margin-top: 14px;
  font-size: 16px;
  color: #6d6d99;
  font-variant-numeric: tabular-nums;
}

.status {
  margin-top: 10px;
  font-size: 17px;
  font-weight: 700;
  color: #1a1a56;
  text-align: center;
}

.status-error {
  color: #d0705a;
}

/* 左上角配置小卡片 */
.config-summary {
  position: absolute;
  top: 18px;
  left: 20px;
  z-index: 2;
  padding: 10px 14px;
  box-sizing: border-box;
  background: rgba(255, 255, 255, 0.75);
  border-radius: 12px;
  box-shadow: 0 4px 18px rgba(80, 70, 150, 0.08);
}

.summary-row {
  font-size: 12px;
  color: #6d6d99;
  line-height: 1.8;
  white-space: nowrap;
}

/* 字幕问题区：收窄、压低高度 */
.transcript {
  flex-shrink: 0;
  width: min(560px, 100%);
  height: 130px;
  margin-top: 16px;
  margin-bottom: 4px;
  overflow-y: auto;
  padding: 16px 22px;
  box-sizing: border-box;
  background: rgba(255, 255, 255, 0.78);
  border-radius: 16px;
  box-shadow: 0 6px 24px rgba(80, 70, 150, 0.06);
}

.transcript-text {
  font-size: 17px;
  color: #2d2d5e;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.transcript-placeholder {
  font-size: 15px;
  color: #a7a7c4;
  line-height: 1.8;
}

.controls {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 44px;
  padding: 22px 0 34px;
  flex-shrink: 0;
}

.circle-btn {
  width: 68px;
  height: 68px;
  border: none;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: opacity 0.2s ease, transform 0.15s ease;
}

.circle-btn:hover {
  transform: translateY(-2px);
}

.mic-btn {
  background: #fff;
  color: #6d6d99;
  box-shadow: 0 8px 24px rgba(80, 70, 150, 0.12);
}

.mic-on {
  background: #ded9fb;
  color: #4a5bd6;
}

.hangup-btn {
  background: #e05a5a;
  color: #fff;
  box-shadow: 0 8px 24px rgba(224, 90, 90, 0.28);
}

.start-btn {
  background: linear-gradient(90deg, #51cba7 0%, #2b9eaa 100%);
  color: #fff;
  box-shadow: 0 8px 24px rgba(45, 160, 158, 0.28);
}

.start-btn-disabled,
.start-btn:disabled {
  background: #c9c9d2;
  color: #e9e9ef;
  box-shadow: none;
  cursor: not-allowed;
  opacity: 0.75;
}

.start-btn-disabled:hover,
.start-btn:disabled:hover {
  transform: none;
}
</style>
