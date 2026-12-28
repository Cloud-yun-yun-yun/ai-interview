<script setup lang="ts">
/**
 * 企业面试 · 第二步：补全个人信息（姓名 + 手机号）核验身份
 * 核验通过后在同一张卡片里展示约面信息，并要求完成摄像头 / 麦克风授权，全部授权后才可点击「进入面试」。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowRight, CircleCheckFilled, Iphone, Microphone, User, VideoCamera
} from '@element-plus/icons-vue'
import {
  startExamSession, verifyExamIdentity, type ExamInfoVO
} from '@/api/enterpriseExam'

const route = useRoute()
const router = useRouter()

/** 上一步校验通过后带过来的归一化邀请码 */
const code = ref<string>((route.query.code as string) || '')
const codeDisplay = computed(() => {
  const raw = code.value.replace(/[^0-9A-Z]/g, '')
  return raw.replace(/(.{4})/g, '$1-').replace(/-$/, '')
})

const step = ref<'identity' | 'info'>('identity')
const name = ref('')
const phone = ref('')
const verifying = ref(false)
const entering = ref(false)
const error = ref('')
const examInfo = ref<ExamInfoVO | null>(null)

onMounted(() => {
  if (!code.value) {
    router.replace('/backend/enterprise/invite')
  }
})

function changeCode() {
  router.replace('/backend/enterprise/invite')
}

/** 手机号输入只留数字，最多 11 位 */
function onPhoneInput(val: string) {
  phone.value = val.replace(/\D/g, '').slice(0, 11)
}

async function submitIdentity() {
  if (verifying.value) return
  error.value = ''
  const n = name.value.trim()
  const p = phone.value.trim()
  if (!n) {
    error.value = '请填写您的姓名'
    return
  }
  if (!/^1[3-9]\d{9}$/.test(p)) {
    error.value = '请填写正确的 11 位手机号'
    return
  }
  verifying.value = true
  try {
    const vo = await verifyExamIdentity({ code: code.value, name: n, phone: p }, { silentError: true })
    name.value = n
    phone.value = p
    examInfo.value = vo
    step.value = 'info'
  } catch (e) {
    error.value = (e as Error)?.message || '身份核验失败，请稍后重试'
  } finally {
    verifying.value = false
  }
}

// ==================== 约面信息展示 ====================

function formatTime(v?: string | null, fallback = '—') {
  if (!v) return fallback
  return v.replace('T', ' ').slice(0, 16)
}

const infoItems = computed(() => {
  const info = examInfo.value
  if (!info) return []
  return [
    { label: '姓名', value: info.candidateName },
    { label: '手机号码', value: info.candidatePhone },
    { label: '面试岗位', value: info.directionName || '—' },
    { label: '考试配置', value: info.configName || '—' },
    { label: '预计时长', value: info.durationMinutes ? `${info.durationMinutes} 分钟` : '不限时' },
    { label: '预约时间', value: formatTime(info.interviewTime, '未指定') },
    { label: '截止时间', value: formatTime(info.expireAt, '长期有效') },
    { label: '绑定简历', value: info.resumeName || '未绑定简历' }
  ]
})

// ==================== 设备授权（摄像头 + 麦克风） ====================

const cameraGranted = ref(false)
const micGranted = ref(false)
const cameraError = ref('')
const micError = ref('')
const authorizing = ref(false)
const videoEl = ref<HTMLVideoElement | null>(null)
let camStream: MediaStream | null = null
let micStream: MediaStream | null = null

function mediaErrorText(e: unknown, device: '摄像头' | '麦克风'): string {
  const errName = (e as DOMException)?.name || ''
  if (errName === 'NotAllowedError' || errName === 'SecurityError') {
    return `${device}权限被拒绝，请在浏览器地址栏允许访问后重试`
  }
  if (errName === 'NotFoundError' || errName === 'DevicesNotFoundError') {
    return `未检测到${device}设备，请检查设备连接`
  }
  if (errName === 'NotReadableError' || errName === 'TrackStartError') {
    return `${device}被其他程序占用，请关闭后重试`
  }
  return `${device}开启失败：${(e as Error)?.message || '未知错误'}`
}

async function requestCamera() {
  cameraError.value = ''
  if (!navigator.mediaDevices?.getUserMedia) {
    cameraError.value = '当前访问方式无法调用摄像头，请使用 localhost 或 HTTPS 访问'
    return
  }
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
    camStream?.getTracks().forEach(t => t.stop())
    camStream = stream
    cameraGranted.value = true
    await nextTick()
    if (videoEl.value) {
      videoEl.value.srcObject = stream
      videoEl.value.play().catch(() => {})
    }
  } catch (e) {
    cameraGranted.value = false
    cameraError.value = mediaErrorText(e, '摄像头')
  }
}

async function requestMic() {
  micError.value = ''
  if (!navigator.mediaDevices?.getUserMedia) {
    micError.value = '当前访问方式无法调用麦克风，请使用 localhost 或 HTTPS 访问'
    return
  }
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    micStream?.getTracks().forEach(t => t.stop())
    micStream = stream
    micGranted.value = true
  } catch (e) {
    micGranted.value = false
    micError.value = mediaErrorText(e, '麦克风')
  }
}

async function authorizeDevices() {
  if (authorizing.value) return
  authorizing.value = true
  cameraError.value = ''
  micError.value = ''
  const jobs: Promise<void>[] = []
  if (!cameraGranted.value) jobs.push(requestCamera())
  if (!micGranted.value) jobs.push(requestMic())
  await Promise.allSettled(jobs)
  authorizing.value = false
  if (cameraGranted.value && micGranted.value) {
    ElMessage.success('摄像头与麦克风已授权，可以进入面试了')
  }
}

function stopStreams() {
  camStream?.getTracks().forEach(t => t.stop())
  camStream = null
  micStream?.getTracks().forEach(t => t.stop())
  micStream = null
}

const canEnter = computed(() => cameraGranted.value && micGranted.value && !entering.value)

async function enterExam() {
  if (!canEnter.value || !examInfo.value) return
  error.value = ''
  entering.value = true
  try {
    const vo = await startExamSession(
      { code: code.value, name: name.value.trim(), phone: phone.value.trim() },
      { silentError: true }
    )
    stopStreams()
    router.push(`/backend/enterprise/exam/${vo.sessionId}`)
  } catch (e) {
    error.value = (e as Error)?.message || '进入面试失败，请稍后重试'
  } finally {
    entering.value = false
  }
}

onBeforeUnmount(stopStreams)
</script>

<template>
  <div class="confirm-page">
    <div class="confirm-card" :class="{ wide: step === 'info' }">
      <!-- 第一步：补全个人信息 -->
      <template v-if="step === 'identity'">
        <div class="head-icon">
          <el-icon :size="26"><User /></el-icon>
        </div>
        <h1 class="title">补全个人信息</h1>
        <p class="subtitle">请填写面试官为您登记的姓名与手机号，用于验证身份</p>

        <div class="code-chip">
          <span>邀请码：{{ codeDisplay }}</span>
          <button class="change-link" @click="changeCode">更换邀请码</button>
        </div>

        <div class="form">
          <div class="field">
            <label class="field-label">姓名</label>
            <el-input
                v-model="name"
                size="large"
                maxlength="50"
                placeholder="请输入您的真实姓名"
                :prefix-icon="User"
                @keyup.enter="submitIdentity"
            />
          </div>
          <div class="field">
            <label class="field-label">手机号</label>
            <el-input
                :model-value="phone"
                size="large"
                maxlength="11"
                placeholder="请输入约面时登记的 11 位手机号"
                :prefix-icon="Iphone"
                @input="onPhoneInput"
                @keyup.enter="submitIdentity"
            />
          </div>
        </div>

        <p v-if="error" class="error-tip">{{ error }}</p>

        <button class="primary-btn" :disabled="verifying" @click="submitIdentity">
          {{ verifying ? '正在核验…' : '验证身份' }}
          <el-icon v-if="!verifying"><ArrowRight /></el-icon>
        </button>
      </template>

      <!-- 第二步：展示约面信息 + 设备授权 -->
      <template v-else>
        <div class="success-head">
          <el-icon class="success-icon" :size="30"><CircleCheckFilled /></el-icon>
          <div>
            <h1 class="title success-title">身份验证通过</h1>
            <p class="subtitle">请核对以下约面信息，完成设备授权后即可进入面试</p>
          </div>
        </div>

        <div class="info-grid">
          <div v-for="item in infoItems" :key="item.label" class="info-item">
            <span class="info-label">{{ item.label }}</span>
            <span class="info-value">{{ item.value }}</span>
          </div>
          <div v-if="examInfo?.remark" class="info-item full">
            <span class="info-label">备注</span>
            <span class="info-value">{{ examInfo.remark }}</span>
          </div>
        </div>

        <div class="tips-box">
          <p class="tips-title">考前须知</p>
          <ul>
            <li>本场为企业正式面试，进入后将按预计时长开始计时，请合理安排时间。</li>
            <li>面试全程需要摄像头与麦克风，请在下方完成授权后再点击「进入面试」。</li>
            <li>建议使用 Chrome / Edge 浏览器，在安静环境下佩戴耳机独立作答。</li>
            <li>面试开始后中途退出视为放弃本次面试，请勿刷新或关闭页面。</li>
          </ul>
        </div>

        <div class="device-box">
          <div class="device-left">
            <p class="device-title">设备授权</p>
            <div class="device-row">
              <el-icon class="device-icon"><VideoCamera /></el-icon>
              <span class="device-name">摄像头</span>
              <span class="device-status" :class="cameraGranted ? 'ok' : 'wait'">
                {{ cameraGranted ? '已授权' : '未授权' }}
              </span>
            </div>
            <p v-if="cameraError" class="device-error">{{ cameraError }}</p>
            <div class="device-row">
              <el-icon class="device-icon"><Microphone /></el-icon>
              <span class="device-name">麦克风</span>
              <span class="device-status" :class="micGranted ? 'ok' : 'wait'">
                {{ micGranted ? '已授权' : '未授权' }}
              </span>
            </div>
            <p v-if="micError" class="device-error">{{ micError }}</p>

            <button class="ghost-btn" :disabled="authorizing" @click="authorizeDevices">
              {{ authorizing ? '等待浏览器授权…' : (cameraGranted && micGranted ? '重新检测设备' : '授权摄像头与麦克风') }}
            </button>
          </div>

          <div class="device-preview">
            <video
                v-show="cameraGranted"
                ref="videoEl"
                class="preview-video"
                autoplay
                muted
                playsinline
            />
            <div v-if="!cameraGranted" class="preview-placeholder">
              <el-icon :size="30"><VideoCamera /></el-icon>
              <span>摄像头预览</span>
            </div>
          </div>
        </div>

        <p v-if="error" class="error-tip">{{ error }}</p>

        <button class="primary-btn" :disabled="!canEnter" @click="enterExam">
          {{ entering ? '正在进入面试…' : (canEnter ? '进入面试' : '请先完成设备授权') }}
          <el-icon v-if="canEnter && !entering"><ArrowRight /></el-icon>
        </button>
        <p class="foot-tip">点击「进入面试」即开始计时，进入后请点击绿色按钮开始作答</p>
      </template>
    </div>
  </div>
</template>

<style scoped>
.confirm-page {
  /* 准备页不做整页背景，只保留居中的独立卡片；min-height + margin:auto 保证缩小窗口时顶部不被裁掉，交给外层滚动 */
  min-height: 100%;
  display: flex;
  justify-content: center;
  padding: 8px;
  box-sizing: border-box;
}

.confirm-card {
  width: min(520px, 100%);
  margin: auto;
  padding: clamp(24px, 3vw, 40px) clamp(18px, 3.5vw, 44px) 26px;
  box-sizing: border-box;
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 12px 40px rgba(80, 70, 150, 0.1);
  text-align: center;
  /* 以卡片自身宽度做容器查询，窗口缩小时内部布局自适应，不依赖视口宽度 */
  container-type: inline-size;
  transition: width 0.2s ease;
}

.confirm-card.wide {
  width: min(760px, 100%);
}

.head-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border-radius: 16px;
  background: #eef0ff;
  color: #626aef;
  margin-bottom: 14px;
}

.title {
  margin: 0 0 8px;
  font-size: 23px;
  font-weight: 700;
  color: #1f2937;
}

.subtitle {
  margin: 0 0 20px;
  font-size: 13px;
  color: #9ca3af;
  line-height: 1.7;
}

.code-chip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  margin-bottom: 22px;
  font-size: 13px;
  color: #626aef;
  background: #f6f7ff;
  border-radius: 10px;
  padding: 9px 14px;
}

.change-link {
  border: none;
  background: none;
  color: #9ca3af;
  font-size: 12px;
  cursor: pointer;
  text-decoration: underline;
  padding: 0;
}

.change-link:hover {
  color: #626aef;
}

.form {
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.field-label {
  display: block;
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #374151;
}

.form :deep(.el-input__wrapper) {
  height: 46px;
  border-radius: 10px;
}

.error-tip {
  margin: 12px 0 0;
  font-size: 13px;
  color: #e05a5a;
  text-align: left;
  padding-left: 4px;
}

.primary-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  height: 48px;
  margin-top: 20px;
  border: none;
  border-radius: 12px;
  background: #626aef;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.2s;
}

.primary-btn:hover {
  opacity: 0.9;
}

.primary-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.foot-tip {
  margin: 14px 0 0;
  font-size: 12px;
  color: #a7a7c4;
  line-height: 1.6;
}

/* ---------- 第二步：信息展示 ---------- */

.success-head {
  display: flex;
  align-items: center;
  gap: 12px;
  text-align: left;
  margin-bottom: 18px;
}

.success-icon {
  color: #51cba7;
  flex-shrink: 0;
}

.success-title {
  margin-bottom: 4px;
  font-size: 21px;
}

.success-head .subtitle {
  margin: 0;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 14px;
  padding: 16px 18px;
  background: #f8f9ff;
  border-radius: 12px;
  text-align: left;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.info-item.full {
  grid-column: 1 / -1;
}

.info-label {
  font-size: 12px;
  color: #9ca3af;
}

.info-value {
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
  word-break: break-all;
}

.tips-box {
  margin-top: 14px;
  padding: 14px 18px;
  border-radius: 12px;
  background: #fffaf0;
  border: 1px solid #fdf0d5;
  text-align: left;
}

.tips-title {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 700;
  color: #b7791f;
}

.tips-box ul {
  margin: 0;
  padding-left: 18px;
  color: #8a6d3b;
  font-size: 12.5px;
  line-height: 1.9;
}

.device-box {
  margin-top: 14px;
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid #e8e9f5;
  display: flex;
  gap: 18px;
  text-align: left;
}

.device-left {
  flex: 1;
  min-width: 0;
}

.device-title {
  margin: 0 0 10px;
  font-size: 13px;
  font-weight: 700;
  color: #374151;
}

.device-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 0;
}

.device-icon {
  color: #626aef;
  font-size: 17px;
}

.device-name {
  font-size: 13.5px;
  color: #374151;
  flex: 1;
}

.device-status {
  font-size: 12px;
  font-weight: 600;
  padding: 2px 10px;
  border-radius: 999px;
}

.device-status.ok {
  color: #2b9e6f;
  background: #e6f8ef;
}

.device-status.wait {
  color: #a07a2c;
  background: #fff5e0;
}

.device-error {
  margin: 0 0 6px;
  font-size: 12px;
  color: #e05a5a;
  line-height: 1.6;
}

.ghost-btn {
  margin-top: 10px;
  padding: 9px 16px;
  border: 1.5px solid #626aef;
  border-radius: 10px;
  background: #fff;
  color: #626aef;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s;
}

.ghost-btn:hover {
  background: #f3f4ff;
}

.ghost-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.device-preview {
  width: 190px;
  height: 142px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
  background: #1b1b3a;
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview-video {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transform: scaleX(-1);
}

.preview-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: #8d8db5;
  font-size: 12px;
}

/* 卡片容器变窄时：信息改单列、设备授权改上下排布，避免内容被挤出卡片 */
@container (max-width: 600px) {
  .info-grid {
    grid-template-columns: 1fr;
  }
  .device-box {
    flex-direction: column;
  }
  .device-preview {
    width: 100%;
    height: 180px;
  }
  .success-title {
    font-size: 19px;
  }
}
</style>