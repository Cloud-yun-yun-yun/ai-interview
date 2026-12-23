<script setup lang="ts">
/**
 * 语音面试准备页：选择面试方向、简历、音色，点击开始先登记会话，
 * 拿到 sessionId 作为路径参数进入考试页，音色存入 chatConfig。
 */
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Microphone, Document, Headset, ArrowRight, MagicStick } from '@element-plus/icons-vue'
import { getResumeList, createVoiceInterviewSession, type ResumeVO } from '@/api/business'
import { VOICE_PRESETS, getVoice, setVoice } from '@/utils/chatConfig'

const router = useRouter()
const starting = ref(false)

/** 内联品牌 SVG：Vue / 后端 / Node 六边形 / 自定义 JD */
const BRAND_SVG: Record<string, string> = {
  vue: `<svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path fill="#41B883" d="M0 2.5 2.4 0h19.2L24 2.5 12 23.3z"/><path fill="#41B883" d="M4.8 2.5h14.4L12 15.1z"/><path fill="#35495E" d="m4.8 2.5 2.6 0L12 7.6l4.6-5.1h2.6L12 11.9z"/></svg>`,
  server: `<svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><rect x="3" y="4" width="18" height="6" rx="2" fill="none" stroke="#E76F00" stroke-width="1.8"/><rect x="3" y="14" width="18" height="6" rx="2" fill="none" stroke="#5382A1" stroke-width="1.8"/><circle cx="7" cy="7" r="1" fill="#E76F00"/><circle cx="7" cy="17" r="1" fill="#5382A1"/></svg>`,
  node: `<svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path fill="#539E43" d="M12 1.3 21 6.4v11.2L12 22.7 3 17.6V6.4z"/><path fill="none" stroke="#fff" stroke-width="1.3" stroke-linejoin="round" d="M12 5.6 17.4 8.7v6.6L12 18.4 6.6 15.3V8.7z"/><text x="12" y="14.3" text-anchor="middle" font-size="5.4" font-family="Arial,sans-serif" font-weight="700" fill="#fff">JS</text></svg>`,
  custom: `<svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><rect x="3.5" y="3.5" width="17" height="17" rx="3" fill="none" stroke="#626aef" stroke-width="1.7"/><path fill="none" stroke="#626aef" stroke-width="1.7" stroke-linecap="round" d="M7.5 8.5h9M7.5 12h9M7.5 15.5h5"/></svg>`
}
function brandSvg(name: string): string {
  return BRAND_SVG[name] || ''
}

interface Direction {
  id: string
  label: string
  sub: string
  icon: string
}
const DIRECTIONS: Direction[] = [
  { id: 'frontend', label: '前端开发工程师', sub: 'Vue / React', icon: 'vue' },
  { id: 'backend', label: '后端开发工程师', sub: 'Java / 服务端', icon: 'server' },
  { id: 'fullstack', label: '全栈工程师', sub: 'Node / 全链路', icon: 'node' },
  { id: 'custom', label: '自定义 JD', sub: '粘贴岗位描述', icon: 'custom' }
]

/** 自定义 JD 文本，仅选 custom 时使用；随会话传给考试页 */
const CUSTOM_JD_KEY = 'interview_custom_jd'

const selectedDirection = ref<string>(DIRECTIONS[0].id)
const customJd = ref<string>(sessionStorage.getItem(CUSTOM_JD_KEY) || '')
const resumes = ref<ResumeVO[]>([])
const selectedResume = ref<number | ''>('')
const selectedVoice = ref(getVoice())

onMounted(async () => {
  try {
    const list = await getResumeList()
    // 只有可用于面试（解析完成）的简历才允许被选中
    resumes.value = Array.isArray(list) ? list.filter(r => r.interviewStatus === 'ACCEPT') : []
  } catch {
    resumes.value = []
  }
})

async function startInterview() {
  if (starting.value) return
  if (selectedDirection.value === 'custom' && !customJd.value.trim()) {
    ElMessage.warning('自定义 JD 需要先粘贴岗位描述')
    return
  }
  starting.value = true
  try {
    const direction = DIRECTIONS.find(d => d.id === selectedDirection.value)!
    setVoice(selectedVoice.value)
    // 自定义 JD 文本随会话带给考试页，考试页调提示词接口时一起提交
    if (direction.id === 'custom') {
      sessionStorage.setItem(CUSTOM_JD_KEY, customJd.value.trim())
    } else {
      sessionStorage.removeItem(CUSTOM_JD_KEY)
    }
    // 先登记会话，后端返回 sessionId
    const sessionId = await createVoiceInterviewSession(direction.id, selectedResume.value || null)
    // 以 sessionId 作为路径参数进入考试页；方向/简历名称仍走 query 供摘要展示
    router.push({
      path: `/backend/voice/interview/exam/${sessionId}`,
      query: {
        direction: direction.label,
        directionId: direction.id,
        resumeId: selectedResume.value || undefined,
        resume: selectedResume.value ? (resumes.value.find(r => r.id === selectedResume.value)?.name || '') : ''
      }
    })
    ElMessage.success('准备完成，开始面试')
  } catch (e) {
    console.error('登记面试会话失败：', e)
    ElMessage.error('开始面试失败，请稍后重试')
  } finally {
    starting.value = false
  }
}
</script>

<template>
  <div class="prepare-page">
    <div class="page-head">
      <div class="head-icon"><el-icon><MagicStick /></el-icon></div>
      <div>
        <h1>模拟面试</h1>
        <p>选择面试方向、简历与音色，快速开始语音练习</p>
      </div>
    </div>

    <section class="panel">
      <!-- 面试方向 -->
      <div class="section">
        <div class="section-title"><el-icon><Microphone /></el-icon> 面试方向</div>
        <div class="direction-grid">
          <button
              v-for="d in DIRECTIONS"
              :key="d.id"
              class="option-card"
              :class="{ active: selectedDirection === d.id }"
              @click="selectedDirection = d.id"
          >
            <span class="brand-icon" v-html="brandSvg(d.icon)" />
            <span class="option-text">
              <strong>{{ d.label }}</strong>
              <small>{{ d.sub }}</small>
            </span>
          </button>
        </div>
      </div>

      <!-- 自定义 JD -->
      <div class="section" v-if="selectedDirection === 'custom'">
        <div class="section-title"><el-icon><Document /></el-icon> 岗位 JD <em class="optional">必填</em></div>
        <el-input
            v-model="customJd"
            type="textarea"
            :rows="5"
            maxlength="2000"
            show-word-limit
            placeholder="粘贴目标岗位的职责与要求，面试官会围绕这份 JD 提问"
        />
      </div>

      <!-- 简历 -->
      <div class="section">
        <div class="section-title"><el-icon><Document /></el-icon> 基于简历面试 <em class="optional">可选</em></div>
        <el-select v-model="selectedResume" placeholder="不使用简历（通用提问）" clearable class="resume-select">
          <el-option
              v-for="r in resumes"
              :key="r.id"
              :label="r.name"
              :value="r.id"
          />
        </el-select>
      </div>

      <!-- 音色 -->
      <div class="section">
        <div class="section-title"><el-icon><Headset /></el-icon> 面试官音色 <em class="optional">默认 Tina</em></div>
        <div class="voice-grid">
          <button
              v-for="v in VOICE_PRESETS"
              :key="v.id"
              class="voice-card"
              :class="{ active: selectedVoice === v.id }"
              @click="selectedVoice = v.id"
          >
            <strong>{{ v.label }}</strong>
            <small>{{ v.desc }}</small>
          </button>
        </div>
      </div>

      <button class="start-btn" :disabled="starting" @click="startInterview">
        {{ starting ? '正在开始…' : '开始语音面试' }} <el-icon><ArrowRight /></el-icon>
      </button>
    </section>
  </div>
</template>

<style scoped>
.prepare-page {
  padding: 4px 8px 24px;
  box-sizing: border-box;
}

.page-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 4px 4px 18px;
}
.head-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #eef0ff;
  color: #626aef;
  font-size: 24px;
}
.page-head h1 {
  margin: 0 0 4px;
  font-size: 22px;
  font-weight: 700;
  color: #1f2937;
}
.page-head p {
  margin: 0;
  font-size: 13px;
  color: #9ca3af;
}

.panel {
  background: #fff;
  border-radius: 16px;
  padding: 26px 30px 30px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
  box-sizing: border-box;
}

.section {
  margin-bottom: 24px;
}
.section-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 700;
  color: #374151;
}
.optional {
  font-style: normal;
  font-size: 11px;
  font-weight: 500;
  color: #626aef;
  background: #eef0ff;
  border-radius: 4px;
  padding: 1px 6px;
  margin-left: 4px;
}

.direction-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.option-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 12px;
  border: 1.5px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: border-color .2s, background .2s, box-shadow .2s;
}
.option-card:hover {
  border-color: #b9bdf5;
}
.option-card.active {
  border-color: #626aef;
  background: #f6f7ff;
  box-shadow: 0 2px 10px rgba(98, 106, 239, .12);
}
.brand-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}
.brand-icon :deep(svg) {
  width: 26px;
  height: 26px;
}
.option-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.option-text strong {
  font-size: 13px;
  color: #1f2937;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.option-text small {
  font-size: 11px;
  color: #9ca3af;
}

.resume-select {
  width: 100%;
  max-width: 420px;
}

.voice-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.voice-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border: 1.5px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: border-color .2s, background .2s, box-shadow .2s;
}
.voice-card:hover {
  border-color: #b9bdf5;
}
.voice-card.active {
  border-color: #626aef;
  background: #f6f7ff;
  box-shadow: 0 2px 10px rgba(98, 106, 239, .12);
}
.voice-card strong {
  font-size: 13px;
  color: #1f2937;
}
.voice-card small {
  font-size: 11px;
  color: #9ca3af;
}

.start-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  height: 48px;
  border: none;
  border-radius: 12px;
  background: #626aef;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity .2s;
}
.start-btn:hover {
  opacity: .9;
}
</style>
