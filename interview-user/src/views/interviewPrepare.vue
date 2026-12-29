<script setup lang="ts">
/**
 * 自助面试准备页：模型配置（服务端存 Key + token 登录记忆）、面试方向、简历（上传解析，可查看/编辑文字）、音色。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Microphone, Document, Headset, ArrowRight, MagicStick, Key, Setting,
  Upload, View, Delete
} from '@element-plus/icons-vue'
import { createVoiceInterviewSession } from '@/api/business'
import {
  listSelfResumes, uploadSelfResume, getSelfResume, updateSelfResume, deleteSelfResume,
  type SelfResumeItem
} from '@/api/selfInterview'
import {
  VOICE_PRESETS, getVoice, setVoice, getApiKey, getKeyMask, getVoiceWorkspaceId,
  getModelName, getClientToken, loadUserConfig, saveUserConfig
} from '@/utils/chatConfig'
import ModelConfigDialog from '@/components/ModelConfigDialog.vue'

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
const selectedVoice = ref(getVoice())

// ==================== 模型配置 ====================
const showModelDialog = ref(false)
const configMask = ref('')
const configWorkspace = ref('')
const configModel = ref('')
const configReady = computed(() => !!configMask.value && !!configWorkspace.value)

function refreshConfigState() {
  const hasKey = !!getApiKey()
  let mask = getKeyMask()
  if (!mask && hasKey) {
    const key = getApiKey()
    mask = key.length > 8 ? `${key.slice(0, 4)}****${key.slice(-4)}` : '****'
  }
  configMask.value = hasKey ? (mask || '已保存') : ''
  configWorkspace.value = getVoiceWorkspaceId()
  configModel.value = getModelName()
}

async function onConfigSaved() {
  await loadUserConfig().catch(() => {})
  refreshConfigState()
  if (getClientToken()) await loadResumes()
}

// ==================== 简历（上传解析 + 查看/编辑文字） ====================
const resumes = ref<SelfResumeItem[]>([])
const selectedResume = ref<number | ''>('')
const fileInput = ref<HTMLInputElement | null>(null)
const uploading = ref(false)

const resumeDialogOpen = ref(false)
const resumeEditingId = ref<number | null>(null)
const resumeNameDraft = ref('')
const resumeDraft = ref('')
const resumeSaving = ref(false)

async function loadResumes() {
  if (!getClientToken()) {
    resumes.value = []
    selectedResume.value = ''
    return
  }
  try {
    const list = await listSelfResumes()
    resumes.value = Array.isArray(list) ? list : []
    if (selectedResume.value && !resumes.value.some(r => r.id === selectedResume.value)) {
      selectedResume.value = ''
    }
  } catch (e) {
    console.warn('[interviewPrepare] 加载简历列表失败：', e)
    resumes.value = []
  }
}

function pickFile() {
  if (!getClientToken()) {
    ElMessage.warning('请先完成模型配置（保存 API Key），再上传简历')
    showModelDialog.value = true
    return
  }
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const vo = await uploadSelfResume(file)
    ElMessage.success('简历已上传并解析为文字')
    await loadResumes()
    if (vo?.id) selectedResume.value = vo.id
  } catch (e) {
    console.warn('[interviewPrepare] 上传简历失败：', e)
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function openResumeDialog() {
  if (!selectedResume.value) {
    ElMessage.info('请先选择一份简历')
    return
  }
  try {
    const vo = await getSelfResume(Number(selectedResume.value))
    resumeEditingId.value = vo.id
    resumeNameDraft.value = vo.name
    resumeDraft.value = vo.content || ''
    resumeDialogOpen.value = true
  } catch (e) {
    console.warn('[interviewPrepare] 读取简历文字失败：', e)
  }
}

async function saveResumeText() {
  if (!resumeEditingId.value) return
  if (!resumeDraft.value.trim()) {
    ElMessage.warning('简历文字不能为空')
    return
  }
  resumeSaving.value = true
  try {
    await updateSelfResume(resumeEditingId.value, {
      name: resumeNameDraft.value.trim(),
      content: resumeDraft.value,
    })
    ElMessage.success('简历文字已保存')
    resumeDialogOpen.value = false
    await loadResumes()
  } catch (e) {
    console.warn('[interviewPrepare] 保存简历文字失败：', e)
  } finally {
    resumeSaving.value = false
  }
}

async function removeSelectedResume() {
  if (!selectedResume.value) return
  const target = resumes.value.find(r => r.id === selectedResume.value)
  try {
    await ElMessageBox.confirm(
      `删除后不可恢复，确定删除简历「${target?.name || ''}」吗？`,
      '删除简历',
      { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deleteSelfResume(Number(selectedResume.value))
    ElMessage.success('简历已删除')
    selectedResume.value = ''
    await loadResumes()
  } catch (e) {
    console.warn('[interviewPrepare] 删除简历失败：', e)
  }
}

onMounted(async () => {
  refreshConfigState()
  if (getClientToken()) await loadResumes()
})

// ==================== 开始面试 ====================
async function startInterview() {
  if (starting.value) return
  if (selectedDirection.value === 'custom' && !customJd.value.trim()) {
    ElMessage.warning('自定义 JD 需要先粘贴岗位描述')
    return
  }
  if (!getApiKey() || !getVoiceWorkspaceId()) {
    ElMessage.warning('请先完成模型配置（API Key 与业务空间 ID）')
    showModelDialog.value = true
    return
  }
  if (!getClientToken()) {
    ElMessage.warning('登录凭证缺失，请重新保存模型配置')
    showModelDialog.value = true
    return
  }
  starting.value = true
  try {
    const direction = DIRECTIONS.find(d => d.id === selectedDirection.value)!
    setVoice(selectedVoice.value)
    // 顺手把当前音色偏好保存到服务端配置
    try {
      await saveUserConfig({
        apiKey: '',
        workspaceId: getVoiceWorkspaceId(),
        chatModel: getModelName(),
        voice: selectedVoice.value,
      })
    } catch {
      // 偏好保存失败不影响开始面试
    }
    // 自定义 JD 文本随会话带给考试页，考试页调提示词接口时一起提交
    if (direction.id === 'custom') {
      sessionStorage.setItem(CUSTOM_JD_KEY, customJd.value.trim())
    } else {
      sessionStorage.removeItem(CUSTOM_JD_KEY)
    }
    // 先登记会话，后端返回 sessionId
    const sessionId = await createVoiceInterviewSession(direction.id, selectedResume.value || null)
    router.push({
      path: `/interview/self/exam/${sessionId}`,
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
      <!-- 模型配置（服务端存 Key，浏览器只保留 token 登录记忆） -->
      <div class="section">
        <div class="section-title">
          <el-icon><Key /></el-icon> 模型配置
          <em class="optional" :class="{ 'warn': !configReady }">{{ configReady ? '已配置' : '未配置' }}</em>
        </div>
        <div class="config-row">
          <div class="config-info">
            <template v-if="configReady">
              API Key：{{ configMask }} · 业务空间：{{ configWorkspace }} · 文本模型：{{ configModel }}
            </template>
            <template v-else>
              首次使用需填写阿里云百炼 API Key 与业务空间 ID，密钥加密存于服务端，浏览器仅保存登录 token。
            </template>
          </div>
          <el-button type="primary" plain size="small" @click="showModelDialog = true">
            <el-icon><Setting /></el-icon> 模型配置
          </el-button>
        </div>
      </div>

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

      <!-- 简历：上传自动解析入后端数据库，可查看/编辑文字 -->
      <div class="section">
        <div class="section-title"><el-icon><Document /></el-icon> 基于简历面试 <em class="optional">可选</em></div>
        <div class="resume-toolbar">
          <el-select v-model="selectedResume" placeholder="不使用简历（通用提问）" clearable class="resume-select">
            <el-option
                v-for="r in resumes"
                :key="r.id"
                :label="r.name"
                :value="r.id"
            />
          </el-select>
          <el-button :loading="uploading" @click="pickFile">
            <el-icon><Upload /></el-icon> 上传简历
          </el-button>
          <el-button :disabled="!selectedResume" @click="openResumeDialog">
            <el-icon><View /></el-icon> 查看/编辑文字
          </el-button>
          <el-button :disabled="!selectedResume" type="danger" plain @click="removeSelectedResume">
            <el-icon><Delete /></el-icon> 删除
          </el-button>
          <input
              ref="fileInput"
              type="file"
              accept=".pdf,.doc,.docx,.txt,.md,.markdown,.html,.htm"
              hidden
              @change="onFileChange"
          />
        </div>
        <p class="resume-tip">
          支持 PDF / Word / TXT / Markdown / HTML，上传后自动解析为文字并保存到服务端，可点击「查看/编辑文字」自行调整。
        </p>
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

    <!-- 模型配置弹窗 -->
    <ModelConfigDialog v-model="showModelDialog" @saved="onConfigSaved" />

    <!-- 简历文字查看 / 编辑 -->
    <el-dialog v-model="resumeDialogOpen" title="简历文字" width="720px" align-center :close-on-click-modal="false">
      <div class="resume-edit-head">
        <span>简历名称</span>
        <el-input v-model="resumeNameDraft" maxlength="80" placeholder="简历名称" />
      </div>
      <el-input
          v-model="resumeDraft"
          type="textarea"
          :rows="16"
          maxlength="20000"
          show-word-limit
          placeholder="解析后的简历文字，可自行调整"
      />
      <template #footer>
        <el-button @click="resumeDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="resumeSaving" @click="saveResumeText">保存文字</el-button>
      </template>
    </el-dialog>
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
.optional.warn {
  color: #b88230;
  background: #fdf6ec;
}

.config-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 12px;
  background: #f7f8fc;
}
.config-info {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  color: #606266;
  line-height: 1.5;
  white-space: nowrap;
}
.config-row :deep(.el-button) {
  flex-shrink: 0;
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

.resume-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.resume-select {
  width: 260px;
  max-width: 100%;
}
.resume-tip {
  margin: 8px 0 0;
  font-size: 12px;
  color: #9ca3af;
  line-height: 1.6;
}

.resume-edit-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  font-size: 13px;
  color: #606266;
}
.resume-edit-head span {
  flex-shrink: 0;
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