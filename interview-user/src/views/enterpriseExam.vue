<script setup lang="ts">
/**
 * 企业面试 · 第三步：考试页（与自助语音面试页布局 / UI 一致，独立页面）
 * 差异：企业面试文案、按约面配置倒计时、进入即获取摄像头并展示预览、
 *      会话与计时的开始 / 结束都登记到 interview_record，而不是个人自助会话表。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Close, Microphone, Mute, Phone, VideoCamera } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import robotFace from '@/assets/robot_face.png'
import { lockExam, unlockExam } from '@/utils/examLock'
import { getVoiceApiKey, getVoiceWorkspaceId } from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL, buildInstructions } from '@/utils/omniRealtime'
import { VoiceSocket } from '@/utils/voiceSocket'
import {
  beginExamSession, finishExamSession, getExamSession, getExamVoiceCredentials, submitExamDialogues,
  uploadExamRecording, type ExamDialogueMessage, type ExamSessionVO
} from '@/api/enterpriseExam'
import { createRecorder, sendPcmInChunks, PcmPlayer } from '@/utils/audio'
import type { RecorderHandlers } from '@/utils/audio'

const router = useRouter()
const route = useRoute()
const sessionId = computed(() => (route.params.sessionId as string) || '')

// ==================== 会话与状态 ====================
const session = ref<ExamSessionVO | null>(null)
const loading = ref(true)
const loadError = ref('')

/** idle 未开始 / connecting 连接中 / connected 已连接 / listening 聆听 / thinking 思考 / speaking 播放 */
const state = ref('idle')
const statusText = ref('设备就绪后，点击下方绿色按钮开始面试')
const transcript = ref('')
let currentMessage = ''
const micOn = ref(false)
const interviewStarted = ref(false)
const disconnected = ref(false)
const finished = ref(false)
let manualClose = false
let starting = false

// 计时：有预计时长倒计时，无预计时长正计时
const nowTick = ref(Date.now())
let timerHandle: ReturnType<typeof setInterval> | null = null
/** 倒计时截止时间戳；CREATED 未开始时为 null（展示完整时长，不再流逝） */
const deadlineMs = ref<number | null>(null)
/** 正计时起点（仅不限时模式使用） */
const elapsedBaseMs = ref<number | null>(null)
let autoFinishing = false

let client: VoiceSocket | null = null
let recorder: Awaited<ReturnType<typeof createRecorder>> | null = null
let player: PcmPlayer | null = null
let uploadWatchdog: ReturnType<typeof setTimeout> | null = null
let replyWatchdog: ReturnType<typeof setTimeout> | null = null

// 本场对话记忆（文字版）：AI 问题 + 候选人回答（模型音频转写），结束 / 异常退出时上报
const dialogue: ExamDialogueMessage[] = []
let dialogueTask: Promise<void> | null = null
let dialogueSentCount = 0
// 录像：摄像头画面 + 麦克风音轨合成一条流，MediaRecorder 录成 webm，结束上传 MinIO
let mediaRecorder: MediaRecorder | null = null
let recordedChunks: Blob[] = []
let lastRecordingBlob: Blob | null = null
let recordingTask: Promise<void> | null = null
let recordingMime = 'video/webm'

function pad2(n: number) {
  return String(n).padStart(2, '0')
}

const hasDuration = computed(() => session.value?.durationMinutes != null)

const formattedRemaining = computed(() => {
  const totalSec = (session.value?.durationMinutes ?? 0) * 60
  const sec = deadlineMs.value != null
    ? Math.max(0, Math.ceil((deadlineMs.value - nowTick.value) / 1000))
    : Math.max(0, totalSec)
  return `${pad2(Math.floor(sec / 60))}:${pad2(sec % 60)}`
})

const formattedElapsed = computed(() => {
  const sec = elapsedBaseMs.value
    ? Math.max(0, Math.floor((nowTick.value - elapsedBaseMs.value) / 1000))
    : 0
  return `${pad2(Math.floor(sec / 3600))}:${pad2(Math.floor((sec % 3600) / 60))}:${pad2(sec % 60)}`
})

const timerText = computed(() => (hasDuration.value ? formattedRemaining.value : formattedElapsed.value))
const timerLabel = computed(() => (hasDuration.value ? '剩余时间' : '已用时'))
const isSpeaking = computed(() => state.value === 'speaking')

/** 后端 LocalDateTime 字符串（yyyy-MM-ddTHH:mm:ss）按本地时间解析 */
function parseLocalTime(value?: string | null): number {
  if (!value) return NaN
  return new Date(value.replace(' ', 'T')).getTime()
}

function applyTiming(vo: ExamSessionVO) {
  const now = Date.now()
  nowTick.value = now
  if (vo.durationMinutes != null) {
    elapsedBaseMs.value = null
    // 已开始（IN_PROGRESS 且服务端给了剩余秒数）才进入倒计时；CREATED 未开始时展示完整时长
    if (vo.sessionStatus === 'IN_PROGRESS' && vo.remainingSeconds != null) {
      deadlineMs.value = now + vo.remainingSeconds * 1000
    } else {
      deadlineMs.value = null
    }
  } else {
    deadlineMs.value = null
    const start = parseLocalTime(vo.startTime)
    elapsedBaseMs.value = Number.isFinite(start) ? start : null
  }
}

function tick() {
  nowTick.value = Date.now()
  if (finished.value || autoFinishing) return
  if (deadlineMs.value != null && nowTick.value >= deadlineMs.value) {
    const began = session.value?.sessionStatus === 'IN_PROGRESS' || interviewStarted.value
    if (began) {
      autoFinishing = true
      finishInterview('考试时间到，面试已自动结束')
    }
  }
}

// ==================== 摄像头 ====================
const cameraEl = ref<HTMLVideoElement | null>(null)
const cameraReady = ref(false)
const cameraError = ref('')
let camStream: MediaStream | null = null

async function openCamera() {
  cameraError.value = ''
  if (!navigator.mediaDevices?.getUserMedia) {
    cameraError.value = '当前访问方式无法调用摄像头'
    return
  }
  try {
    camStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
    cameraReady.value = true
    await nextTick()
    if (cameraEl.value) {
      cameraEl.value.srcObject = camStream
      cameraEl.value.play().catch(() => {})
    }
  } catch (e) {
    cameraReady.value = false
    const errName = (e as DOMException)?.name || ''
    if (errName === 'NotAllowedError' || errName === 'SecurityError') cameraError.value = '摄像头权限未授权'
    else if (errName === 'NotFoundError' || errName === 'DevicesNotFoundError') cameraError.value = '未检测到摄像头'
    else if (errName === 'NotReadableError' || errName === 'TrackStartError') cameraError.value = '摄像头被其他程序占用'
    else cameraError.value = '摄像头开启失败'
  }
}

function closeCamera() {
  camStream?.getTracks().forEach(t => t.stop())
  camStream = null
  cameraReady.value = false
}

// ==================== 转录清洗 ====================
function cleanTranscript(text: string) {
  return String(text || '')
    .replace(/<tags\b[^>]*>[\s\S]*?<\/tags\s*>/gi, '')
    .replace(/<\/?tags\b[^>]*>/gi, '')
    .replace(/<\/?[a-zA-Z][a-zA-Z0-9_-]*\s*\/?>/g, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}
const displayTranscript = computed(() => cleanTranscript(transcript.value))

// ==================== 看门狗 ====================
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
    statusText.value = 'AI 面试官未回复，请重新点击麦克风再说一次'
    micOn.value = false
    state.value = 'connected'
  }, 20000)
}

// ==================== 会话加载与开始 ====================
async function loadSession() {
  loading.value = true
  loadError.value = ''
  try {
    const vo = await getExamSession(sessionId.value, { silentError: true })
    session.value = vo
    applyTiming(vo)
    if (vo.sessionStatus === 'FINISHED' || vo.sessionStatus === 'ABORTED') {
      loadError.value = '本场面试已结束，无法继续作答'
      return
    }
    // 进入考试页即上锁：菜单置灰，路由守卫拦截其它跳转，直到确认结束面试
    lockExam(sessionId.value)
    statusText.value = vo.sessionStatus === 'IN_PROGRESS'
      ? '面试进行中，点击下方绿色按钮继续面试'
      : '设备就绪后，点击下方绿色按钮开始面试'
  } catch (e) {
    loadError.value = (e as Error)?.message || '面试信息加载失败，请返回重试'
  } finally {
    loading.value = false
  }
}

/** 连接断开 / 异常：回到未开始态，允许点击绿色按钮重新连接（计时不停止） */
function resetInterview(reason?: string) {
  if (finished.value || disconnected.value) return
  disconnected.value = true
  manualClose = true
  clearWatchdogs()
  recorder?.stop()
  player?.stop()
  client?.close()
  client = null
  micOn.value = false
  state.value = 'idle'
  interviewStarted.value = false
  transcript.value = ''
  currentMessage = ''
  statusText.value = '连接已断开，请点击绿色按钮重新连接面试'
  ElMessage.warning(reason || '面试已中断，请重新连接')
  console.warn('[enterpriseExam] WebSocket 断开：' + (reason || '未知原因'))
}

/** 点击绿色电话按钮：登记开始计时并建立 WSS 连接 */
async function startInterview() {
  if (finished.value || interviewStarted.value || starting || !session.value) return
  // 语音模型凭据由服务端按约面绑定的全局模型下发；获取失败再回退浏览器本地配置（旧的自主配置遗留）
  let apiKey = ''
  let workspaceId = ''
  try {
    const cred = await getExamVoiceCredentials(sessionId.value, { silentError: true })
    apiKey = cred.apiKey || ''
    workspaceId = cred.workspaceId || ''
  } catch (e) {
    console.warn('[enterpriseExam] 获取语音模型凭据失败：', e)
  }
  if (!apiKey || !workspaceId) {
    apiKey = getVoiceApiKey()
    workspaceId = getVoiceWorkspaceId()
  }
  if (!apiKey || !workspaceId) {
    ElMessage.warning('语音模型未配置，请联系面试官或管理员完成「API Key 配置」')
    return
  }
  // 用户端已去登录：WSS 握手以本场考试 sessionId 作为凭证（服务端校验 interview_record）
  const token = sessionId.value
  if (!token) {
    ElMessage.warning('考试会话不存在，请返回重新进入')
    return
  }

  starting = true
  let vo: ExamSessionVO
  try {
    vo = await beginExamSession(sessionId.value, { silentError: true })
    session.value = vo
    applyTiming(vo)
  } catch (e) {
    if (!finished.value) {
      ElMessage.warning((e as Error)?.message || '开始面试失败，请稍后重试')
    }
    return
  } finally {
    starting = false
  }

  disconnected.value = false
  manualClose = false
  interviewStarted.value = true
  player?.unlock()
  // 点击开始面试即启动本场录像（重复点击重连不会重复开录）
  startRecording()

  const instructions = vo.instructions || buildInstructions('', vo.directionName || '通用面试')
  statusText.value = '正在连接…'
  state.value = 'connecting'
  clearWatchdogs()
  nowTick.value = Date.now()

  client = new VoiceSocket({
    onReady: () => {
      state.value = 'connected'
      statusText.value = '连接成功，企业面试官正在准备提问'
      // 兜底：点击开始时摄像头若尚未就绪，连接成功后补启录像（已在录则跳过）
      startRecording()
    },
    onAssistantStart: () => {
      currentMessage = ''
    },
    onAssistantText: (delta) => {
      transcript.value += delta
      currentMessage += delta
      if (replyWatchdog) { clearTimeout(replyWatchdog); replyWatchdog = null }
    },
    // 候选人回答文字版：来自全模态模型的输入音频转写（拿不到时不会有该事件，仅存 AI 问题）
    onUserText: (text) => {
      const answer = cleanTranscript(text)
      if (answer) dialogue.push({ role: 'USER', content: answer })
    },
    onAudio: (delta) => {
      player?.push(delta)
      if (replyWatchdog) { clearTimeout(replyWatchdog); replyWatchdog = null }
    },
    onAudioDone: () => {
      player?.finish()
      // 一轮回答播完 = AI 这一问结束，把问题文字版收进对话记忆
      const question = cleanTranscript(currentMessage)
      currentMessage = ''
      if (question) dialogue.push({ role: 'AI', content: question })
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
  client.connect(token, {
    apiKey,
    workspaceId,
    model: DEFAULT_OMNI_MODEL,
    voice: vo.voice || 'Tina',
    instructions,
  })
}

// ==================== 麦克风作答 ====================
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
    statusText.value = '麦克风设备尚未就绪'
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
    statusText.value = '正在聆听…（再次点击麦克风结束回答）'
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

// ==================== 录像 ====================
function pickRecordingMime(): string {
  if (typeof MediaRecorder === 'undefined') return ''
  const candidates = ['video/webm;codecs=vp8,opus', 'video/webm;codecs=vp9,opus', 'video/webm']
  for (const mime of candidates) {
    if (MediaRecorder.isTypeSupported(mime)) return mime
  }
  return ''
}

/** 点击开始面试后启动录像：摄像头画轨 + 麦克风音轨（复用录音器的麦克风流） */
function startRecording() {
  if (mediaRecorder || typeof MediaRecorder === 'undefined') return
  const tracks: MediaStreamTrack[] = []
  if (camStream) tracks.push(...camStream.getVideoTracks())
  const micStream = recorder?.getStream?.()
  if (micStream) tracks.push(...micStream.getAudioTracks())
  if (!tracks.length) {
    console.warn('[enterpriseExam] 没有可用的摄像头 / 麦克风轨道，跳过录像')
    return
  }
  try {
    const mix = new MediaStream(tracks)
    const mime = pickRecordingMime()
    recordingMime = mime || 'video/webm'
    // 面试场景不需要高码率：压低码率控制单场录像体积（约 5MB/分钟）
    const options: MediaRecorderOptions = { videoBitsPerSecond: 600_000, audioBitsPerSecond: 64_000 }
    mediaRecorder = mime
      ? new MediaRecorder(mix, { mimeType: mime, ...options })
      : new MediaRecorder(mix, options)
    recordedChunks = []
    mediaRecorder.ondataavailable = (e) => {
      if (e.data && e.data.size > 0) recordedChunks.push(e.data)
    }
    // 每 1 秒出一片数据，降低结束时丢数据的风险
    mediaRecorder.start(1000)
    console.info('[enterpriseExam] 面试录像已开始，mime=' + recordingMime)
  } catch (e) {
    console.warn('[enterpriseExam] 启动录像失败：', e)
    mediaRecorder = null
  }
}

/**
 * 停止录像并上传到 MinIO（只执行一次，返回上传完成 Promise）。
 * 正常结束、异常退出、离开页面都会调用；失败只记日志不阻塞离开。
 */
function stopRecording(): Promise<void> {
  if (recordingTask) return recordingTask
  recordingTask = new Promise<void>((resolve) => {
    const mr = mediaRecorder
    if (!mr || mr.state === 'inactive') {
      mediaRecorder = null
      resolve()
      return
    }
    mr.onstop = () => {
      mediaRecorder = null
      const blob = recordedChunks.length ? new Blob(recordedChunks, { type: recordingMime }) : null
      recordedChunks = []
      if (!blob || blob.size === 0 || !sessionId.value) {
        resolve()
        return
      }
      lastRecordingBlob = blob
      uploadExamRecording(sessionId.value, blob, { silentError: true })
        .then(() => console.info('[enterpriseExam] 面试录像上传成功：' + blob.size + ' bytes'))
        .catch((e) => console.warn('[enterpriseExam] 面试录像上传失败：', e))
        .finally(resolve)
    }
    try {
      mr.stop()
    } catch {
      mediaRecorder = null
      resolve()
    }
  })
  return recordingTask
}

// ==================== 对话记忆上报 ====================
/** 把还没上报的对话增量提交到后端（文字版落库 interview_dialogue），失败只记日志 */
function submitDialogues(): Promise<void> {
  if (dialogueTask) return dialogueTask
  const pending = dialogue.slice(dialogueSentCount)
  if (!pending.length || !sessionId.value) return Promise.resolve()
  dialogueSentCount = dialogue.length
  dialogueTask = submitExamDialogues(sessionId.value, pending, { silentError: true })
    .then((count) => console.info('[enterpriseExam] 对话记忆已保存：' + count + ' 条'))
    .catch((e) => {
      // 失败回退游标，后续再次提交还能补上
      dialogueSentCount = Math.max(0, dialogueSentCount - pending.length)
      console.warn('[enterpriseExam] 对话记忆上报失败：', e)
    })
    .finally(() => { dialogueTask = null })
  return dialogueTask
}

// ==================== 结束上报 ====================
let finishRequest: Promise<void> | null = null

/** 向后端上报面试结束（只上报一次）：写结束时间 / 实际用时，约面转已完成 */
function reportFinish(): Promise<void> {
  if (finishRequest) return finishRequest
  if (!sessionId.value) return Promise.resolve()
  finishRequest = finishExamSession(sessionId.value, { silentError: true })
    .catch(e => console.warn('[enterpriseExam] 上报面试结束失败：', e))
  return finishRequest
}

/** 点击挂断：连接正常 -> 二次确认后结束考试（不可补救）；异常断开态 -> 仅退出，不作废 */
async function handleHangup() {
  if (finished.value) return
  if (disconnected.value) {
    try {
      await ElMessageBox.confirm(
        '当前面试因连接异常等原因中断，现在退出不会作废本场面试，稍后可凭邀请码重新进入继续作答。确认退出吗？',
        '退出面试',
        { confirmButtonText: '确认退出', cancelButtonText: '继续留在本页', type: 'warning' }
      )
    } catch {
      return
    }
    exitWithoutVoid()
    return
  }
  try {
    await ElMessageBox.confirm(
      '挂断后本次面试将立即结束，且不可补救或重新进入。确定要结束面试吗？',
      '结束面试',
      { confirmButtonText: '确认结束', cancelButtonText: '继续作答', type: 'warning' }
    )
  } catch {
    return
  }
  finishInterview()
}

/** 正常结束面试：登记 FINISHED + 约面 COMPLETED，归档录像与对话记忆，解锁路由 */
async function finishInterview(tip?: string) {
  if (finished.value) return
  finished.value = true
  manualClose = true
  clearWatchdogs()
  if (timerHandle) { clearInterval(timerHandle); timerHandle = null }
  recorder?.stop()
  player?.stop()
  client?.close()
  client = null
  micOn.value = false
  statusText.value = '面试已结束，正在保存考试记录…'
  const recTask = stopRecording()
  // 结束登记、录像上传、对话记忆并行收尾，都有结果后再解锁跳转
  await Promise.allSettled([reportFinish(), submitDialogues(), recTask])
  // 结束上报完成后再解锁，恢复菜单与路由自由跳转
  unlockExam(sessionId.value)
  // 给候选人本地留一份录像（浏览器直接下载本次录制的 webm）
  if (lastRecordingBlob) {
    try {
      await ElMessageBox.confirm(
        '面试已结束，本场录像已归档。是否将录像下载到本地留存一份？',
        '保存录像',
        { confirmButtonText: '下载录像', cancelButtonText: '不下载', type: 'success' }
      )
      downloadRecordingLocally()
    } catch {
      // 用户选择不下载
    }
  }
  ElMessage.success(tip || '面试已结束，感谢您的参与')
  router.replace('/interview/enterprise/invite')
}

/** 把本场录像 Blob 保存为本地 webm 文件 */
function downloadRecordingLocally() {
  if (!lastRecordingBlob) return
  const url = URL.createObjectURL(lastRecordingBlob)
  const a = document.createElement('a')
  const name = session.value?.candidateName || '候选人'
  a.href = url
  a.download = `企业面试录像-${name}-${Date.now()}.webm`
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10000)
}

/**
 * 非用户原因（连接失败 / 服务异常断开）退出：
 * 不调用 finish，面试记录保持进行中，可凭邀请码重新进入（计时继续走），本场面试不作废；
 * 本段已产生的录像与对话记忆照常归档，不丢数据。
 */
function exitWithoutVoid() {
  if (finished.value) return
  finished.value = true
  manualClose = true
  clearWatchdogs()
  if (timerHandle) { clearInterval(timerHandle); timerHandle = null }
  recorder?.stop()
  player?.stop()
  client?.close()
  client = null
  micOn.value = false
  void stopRecording()
  void submitDialogues()
  unlockExam(sessionId.value)
  ElMessage.info('已退出面试，本场面试未作废，可凭邀请码重新进入')
  router.replace('/interview/enterprise/invite')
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
  openCamera()
  timerHandle = setInterval(tick, 1000)
  await loadSession()
})

onBeforeUnmount(() => {
  if (timerHandle) { clearInterval(timerHandle); timerHandle = null }
  clearWatchdogs()
  const pendingRecord = finished.value ? null : stopRecording()
  recorder?.stop()
  player?.stop()
  manualClose = true
  client?.close()
  client = null
  closeCamera()
  // 离开页面兜底释放路由锁（正常结束 / 异常退出已在各自流程里 unlock）
  unlockExam(sessionId.value)
  if (finished.value) return
  // 非正常离开（刷新 / 关页等）：不调用 finish，本场面试不作废，可凭邀请码重新进入；
  // 已录到的录像与已产生的对话照常归档
  void pendingRecord
  void submitDialogues()
})
</script>

<template>
  <div class="voice-page">
    <!-- 加载中 / 加载失败 -->
    <div v-if="loading" class="center-state">正在加载面试信息…</div>
    <div v-else-if="loadError" class="center-state">
      <p class="error-text">{{ loadError }}</p>
      <button class="back-btn" @click="router.replace('/interview/enterprise/invite')">返回输入邀请码</button>
    </div>

    <template v-else>
      <h2 class="page-title">企业面试</h2>
      <p class="page-sub">AI 企业面试 · 请独立作答，全程计时</p>

      <!-- 左上角：约面摘要 -->
      <div class="config-summary">
        <div class="summary-row">候选人：{{ session?.candidateName || '—' }}</div>
        <div class="summary-row">面试岗位：{{ session?.directionName || '—' }}</div>
        <div class="summary-row">预计时长：{{ hasDuration ? `${session?.durationMinutes} 分钟` : '不限时' }}</div>
      </div>

      <!-- 右上角：摄像头预览 -->
      <div class="camera-card">
        <video
            v-show="cameraReady"
            ref="cameraEl"
            class="camera-video"
            autoplay
            muted
            playsinline
        />
        <div v-if="!cameraReady" class="camera-placeholder">
          <el-icon :size="20"><VideoCamera /></el-icon>
          <span>{{ cameraError || '正在开启摄像头…' }}</span>
        </div>
        <span class="camera-tag" :class="{ off: !cameraReady }">
          {{ cameraReady ? '摄像头已就绪' : '摄像头未就绪' }}
        </span>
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

        <div class="timer-block">
          <span class="timer-label">{{ timerLabel }}</span>
          <span class="timer" :class="{ 'timer-warn': hasDuration && formattedRemaining <= '01:00' }">{{ timerText }}</span>
        </div>
        <div class="status" :class="{ 'status-error': disconnected }">{{ statusText }}</div>

        <div class="transcript">
          <div v-if="displayTranscript" class="transcript-text">{{ displayTranscript }}</div>
          <div v-else class="transcript-placeholder">面试官的问题将在这里显示</div>
        </div>
      </div>

      <div class="controls">
        <button class="circle-btn mic-btn" :class="{ 'mic-on': micOn }" @click="toggleMic" title="回答（点击说话）">
          <el-icon :size="26"><Microphone v-if="micOn" /><Mute v-else /></el-icon>
        </button>
        <button class="circle-btn hangup-btn" @click="handleHangup" :title="disconnected ? '退出面试（不作废）' : '结束面试'">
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
    </template>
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
  padding: 18px 0 2px;
  text-align: center;
  font-size: 20px;
  font-weight: 700;
  color: #1a1a56;
  flex-shrink: 0;
}

.page-sub {
  margin: 0;
  text-align: center;
  font-size: 12px;
  color: #8d8db5;
  flex-shrink: 0;
}

.center-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  font-size: 15px;
  color: #6d6d99;
}

.error-text {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #d0705a;
}

.back-btn {
  padding: 10px 22px;
  border: none;
  border-radius: 10px;
  background: #626aef;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.back-btn:hover {
  opacity: 0.9;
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
  width: 236px;
  height: 236px;
  margin-top: 4px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.pulse {
  position: absolute;
  width: 210px;
  height: 210px;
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
  width: 180px;
  height: 180px;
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
  width: 150px;
  height: 150px;
  object-fit: contain;
}

.timer-block {
  margin-top: 10px;
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.timer-label {
  font-size: 12px;
  color: #8d8db5;
}

.timer {
  font-size: 18px;
  font-weight: 600;
  color: #6d6d99;
  font-variant-numeric: tabular-nums;
}

.timer-warn {
  color: #e05a5a;
}

.status {
  margin-top: 8px;
  font-size: 17px;
  font-weight: 700;
  color: #1a1a56;
  text-align: center;
}

.status-error {
  color: #d0705a;
}

/* 左上角约面摘要卡片 */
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

/* 右上角摄像头预览 */
.camera-card {
  position: absolute;
  top: 18px;
  right: 20px;
  z-index: 2;
  width: 156px;
  height: 112px;
  border-radius: 12px;
  overflow: hidden;
  background: #1b1b3a;
  box-shadow: 0 4px 18px rgba(80, 70, 150, 0.14);
}

.camera-video {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: scaleX(-1);
}

.camera-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 8px;
  box-sizing: border-box;
  color: #9a9ac2;
  font-size: 11px;
  text-align: center;
}

.camera-tag {
  position: absolute;
  left: 6px;
  bottom: 6px;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
  color: #2b9e6f;
  background: rgba(255, 255, 255, 0.9);
}

.camera-tag.off {
  color: #d0705a;
}

.transcript {
  flex-shrink: 0;
  width: min(560px, 100%);
  height: 124px;
  margin-top: 12px;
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
  padding: 20px 0 30px;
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