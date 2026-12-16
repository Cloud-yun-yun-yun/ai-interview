<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  UploadFilled, Key, DataAnalysis, ArrowRight, Reading,
  DocumentAdd, ChatDotRound, Cpu, SwitchButton, Microphone, Edit, Lock, FolderOpened
} from '@element-plus/icons-vue'
import { uploadResume, getInterviewStats } from '@/api/business'
import ModelConfigDialog from '@/components/ModelConfigDialog.vue'
import {
  hasChatApiKey, getModelName, getProvider, getProviderPreset, getVoice, VOICE_PRESETS
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const router = useRouter()

const uploading = ref(false)

// 配置弹窗开关与展示信息
const configVisible = ref(false)
const textModel = ref(getModelName())
const textProviderLabel = ref(getProviderPreset(getProvider()).label)
const voiceLabel = ref(VOICE_PRESETS.find(v => v.id === getVoice())?.label || getVoice())
const configured = ref(hasChatApiKey())

function refreshConfig() {
  textModel.value = getModelName()
  textProviderLabel.value = getProviderPreset(getProvider()).label
  voiceLabel.value = VOICE_PRESETS.find(v => v.id === getVoice())?.label || getVoice()
  configured.value = hasChatApiKey()
}

// 面试统计：后端真实数据
const totalInterviews = ref(0)
const lastSevenDays = ref(0)

onMounted(async () => {
  try {
    const stats = await getInterviewStats()
    totalInterviews.value = stats?.total ?? 0
    lastSevenDays.value = stats?.lastSevenDays ?? 0
  } catch (e) {
    console.error('获取面试统计失败：', e)
  }
})

async function handleResumeUpload(file: File) {
  uploading.value = true
  try {
    await uploadResume(file)
    ElMessage.success('简历上传成功，正在解析')
  } catch {
    ElMessage.error('简历上传失败，请重试')
  } finally {
    uploading.value = false
  }
}

function go(path: string) {
  router.push(path)
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '退出确认', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
    localStorage.removeItem('token')
    router.push('/login')
  } catch {
  }
}
</script>

<template>
  <div class="dashboard">
    <!-- 欢迎卡片 -->
    <section class="card welcome-card">
      <div class="welcome-text">
        <h1>欢迎使用云端面试</h1>
        <p>上传简历、配置密钥，开启一场沉浸式的 AI 模拟面试。</p>
      </div>
      <button class="welcome-logout" @click="handleLogout" title="退出登录">
        <el-icon><SwitchButton /></el-icon>
        <span>退出登录</span>
      </button>

    </section>

    <!-- 三个功能卡片 -->
    <div class="card-grid">
      <!-- 上传简历 -->
      <section class="card">
        <div class="card-head">
          <span class="card-icon icon-blue"><el-icon><DocumentAdd /></el-icon></span>
          <h3>上传简历</h3>
        </div>
        <p class="card-desc">上传你的简历，AI 会自动解析并生成专属面试题。</p>
        <el-upload
            class="upload-area"
            drag
            :auto-upload="true"
            :show-file-list="false"
            :before-upload="handleResumeUpload"
            accept=".pdf,.md,.txt,.html,.doc,.docx"
        >
          <el-icon class="upload-icon"><UploadFilled /></el-icon>
          <div class="upload-text">{{ uploading ? '上传中…' : '拖拽简历到此处，或点击上传' }}</div>
          <div class="upload-tip">支持 PDF / Word / Markdown / TXT</div>
        </el-upload>
        <p class="card-desc" style="margin-top: 12px;">简历已在上传时完成解析，用于知识库对话参考。</p>
        <el-button class="card-btn" text type="primary" @click="go('/backend/resume')">
          管理简历 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </section>

      <!-- 模型配置（展示当前值 + 修改按钮） -->
      <section class="card">
        <div class="card-head">
          <span class="card-icon icon-purple"><el-icon><Cpu /></el-icon></span>
          <h3>模型配置</h3>
          <el-button class="edit-btn" text type="primary" @click="configVisible = true">
            <el-icon><Edit /></el-icon> 修改
          </el-button>
        </div>
        <div class="config-list">
          <div class="config-item">
            <span class="config-label"><el-icon><Cpu /></el-icon> 文本模型</span>
            <span class="config-value">
              {{ textModel }}
              <em class="provider-tag">{{ textProviderLabel }}</em>
            </span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><Microphone /></el-icon> 面试模型</span>
            <span class="config-value config-locked">
              {{ DEFAULT_OMNI_MODEL }} <el-icon><Lock /></el-icon>
            </span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><Key /></el-icon> 音色</span>
            <span class="config-value config-locked">
              {{ voiceLabel }}
            </span>
          </div>
        </div>
        <div class="key-status" :class="{ saved: configured }">
          <el-icon><Key /></el-icon>
          {{ configured ? '文本对话 Key 已配置' : '尚未配置文本对话 Key' }}
        </div>
      </section>

      <!-- 数据记录 -->
      <section class="card">
        <div class="card-head">
          <span class="card-icon icon-green"><el-icon><DataAnalysis /></el-icon></span>
          <h3>面试记录</h3>
        </div>
        <p class="card-desc">你的面试数据概览。</p>
        <div class="stat-list">
          <div class="stat-item">
            <span class="stat-label">面试总次数</span>
            <span class="stat-value">{{ totalInterviews }}</span>
          </div>
          <div class="stat-item">
            <span class="stat-label">近七天面试次数</span>
            <span class="stat-value accent">{{ lastSevenDays }}</span>
          </div>
        </div>
        <el-button class="card-btn" text type="primary" @click="go('/backend/record')">
          查看全部记录 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </section>
    </div>

    <!-- 快捷入口 -->
    <div class="quick-grid">
      <button class="quick-card" @click="go('/backend/voice/interview/prepare')">
        <span class="quick-icon voice"><el-icon><Microphone /></el-icon></span>
        <span class="quick-text">
          <strong>语音面试</strong>
          <small>开始一场实时语音模拟面试</small>
        </span>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-card" @click="go('/backend/knowledgeBase/upload')">
        <span class="quick-icon"><el-icon><Reading /></el-icon></span>
        <span class="quick-text">
          <strong>上传知识库</strong>
          <small>上传文档并向量化，供对话检索</small>
        </span>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-card" @click="go('/backend/kbChat')">
        <span class="quick-icon"><el-icon><ChatDotRound /></el-icon></span>
        <span class="quick-text">
          <strong>知识库对话</strong>
          <small>选择知识库，与文档内容对话</small>
        </span>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
      <button class="quick-card" @click="go('/backend/knowledgeBase')">
        <span class="quick-icon"><el-icon><FolderOpened /></el-icon></span>
        <span class="quick-text">
          <strong>知识库管理</strong>
          <small>管理文档与向量化状态</small>
        </span>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
    </div>

    <!-- 统一模型配置弹窗 -->
    <ModelConfigDialog v-model="configVisible" @saved="refreshConfig" />
  </div>
</template>

<style scoped>
.dashboard {
  padding: 4px 8px 20px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  box-sizing: border-box;
}

.card {
  background-color: #fff;
  border-radius: 16px;
  padding: 24px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
  box-sizing: border-box;
}

.welcome-card {
  position: relative;
  overflow: hidden;
  background: #626aef;
  color: #fff;
  padding: 30px 32px;
}

.welcome-text {
  position: relative;
  z-index: 1;
}

.welcome-text h1 {
  margin: 0 0 8px;
  font-size: 24px;
  font-weight: 700;
  color: #fff;
}

.welcome-text p {
  margin: 0;
  font-size: 14px;
  opacity: 0.9;
}

.welcome-logout {
  position: absolute;
  top: 22px;
  right: 26px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 14px;
  border: 1px solid rgba(255, 255, 255, 0.45);
  border-radius: 999px;
  background-color: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-size: 13px;
  cursor: pointer;
  transition: background-color 0.2s ease, transform 0.2s ease;
}

.welcome-logout:hover {
  background-color: rgba(255, 255, 255, 0.3);
}

.card-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.card-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.card-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
}

.card-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  font-size: 18px;
}

.icon-blue {
  background-color: #e8f1ff;
  color: #4a90e2;
}

.icon-purple {
  background-color: #f0f2ff;
  color: #626aef;
}

.icon-green {
  background-color: #e8f8f0;
  color: #22a06b;
}

.card-desc {
  margin: 0 0 16px;
  font-size: 13px;
  line-height: 1.6;
  color: #6b7280;
}

.upload-area {
  width: 100%;
}

:deep(.el-upload) {
  width: 100%;
}

:deep(.el-upload-dragger) {
  width: 100%;
  padding: 18px 10px;
  border-radius: 12px;
}

.upload-icon {
  font-size: 34px;
  color: #626aef;
}

.upload-text {
  margin-top: 6px;
  font-size: 13px;
  color: #374151;
}

.upload-tip {
  margin-top: 2px;
  font-size: 11px;
  color: #9ca3af;
}

.card-btn {
  margin-top: 12px;
  width: 100%;
  display: inline-flex;
  justify-content: center;
  align-items: center;
  gap: 4px;
}

.edit-btn {
  margin-left: auto;
  height: 28px;
  padding: 0 12px;
  border-radius: 8px;
  font-size: 13px;
}

.config-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.config-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 9px 12px;
  background-color: #f7f9fc;
  border-radius: 10px;
}

.config-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #9ca3af;
}

.config-value {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
  word-break: break-all;
}

.config-locked {
  color: #6b7280;
  font-weight: 500;
}

.config-locked .el-icon {
  color: #c0c4cc;
  font-size: 12px;
}

.provider-tag {
  font-style: normal;
  font-size: 11px;
  font-weight: 500;
  color: #626aef;
  background: #eef0ff;
  border-radius: 4px;
  padding: 1px 6px;
}

.key-status {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 12px;
  font-size: 12px;
  color: #9ca3af;
}

.key-status.saved {
  color: #22a06b;
}

.stat-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.stat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  background-color: #f7f9fc;
  border-radius: 10px;
}

.stat-label {
  font-size: 13px;
  color: #6b7280;
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  color: #1f2937;
}

.stat-value.accent {
  color: #626aef;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 18px 20px;
  border: none;
  border-radius: 16px;
  background-color: #fff;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
  cursor: pointer;
  text-align: left;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
  box-sizing: border-box;
}

.quick-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 18px rgba(98, 106, 239, 0.15);
}

.quick-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background-color: #f0f2ff;
  color: #626aef;
  font-size: 22px;
  flex-shrink: 0;
}

.quick-icon.voice {
  background-color: #e8f7f0;
  color: #19a66a;
}

.quick-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.quick-text strong {
  font-size: 15px;
  color: #1f2937;
}

.quick-text small {
  font-size: 12px;
  color: #9ca3af;
}

.quick-arrow {
  margin-left: auto;
  color: #c0c4cc;
}
</style>