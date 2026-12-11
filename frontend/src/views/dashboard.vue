<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  UploadFilled, Key, DataAnalysis, ArrowRight, Reading,
  DocumentAdd, Check, ChatDotRound, Cpu, SwitchButton
} from '@element-plus/icons-vue'
import { uploadResume } from '@/api/business'
import {
  getApiKey, setApiKey,
  getModelName, setModelName, DEFAULT_MODEL
} from '@/utils/chatConfig'

const router = useRouter()

const uploading = ref(false)
const apiKey = ref(getApiKey())
const apiKeySaved = ref(!!getApiKey())
const modelName = ref(getModelName())
const modelSaved = ref(true)

// 语音面试后端已下线，记录数暂用本地占位，后续接入真实数据
const voiceInterviewCount = ref(0)
const inProgressCount = ref(0)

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

function saveApiKey() {
  setApiKey(apiKey.value.trim())
  saveModel()
  apiKeySaved.value = !!getApiKey()
}

function clearApiKey() {
  apiKey.value = ''
  setApiKey('')
  apiKeySaved.value = false
}

function saveModel() {
  const value = modelName.value.trim() || DEFAULT_MODEL
  modelName.value = value
  setModelName(value)
  modelSaved.value = true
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
      </section>

      <!-- API Key + 模型名称 -->
      <section class="card">
        <div class="card-head">
          <span class="card-icon icon-purple"><el-icon><Key /></el-icon></span>
          <h3>模型配置</h3>
        </div>
        <p class="card-desc">填写你的 API Key 与模型名称，用于知识库对话直连大模型。</p>
        <el-input
            v-model="apiKey"
            style="color: #626aef;border-radius: 12px;"
            type="password"
            show-password
            placeholder="请输入 API Key"
            clearable
        />
        <div class="field-label"><el-icon><Cpu /></el-icon> 模型名称</div>
        <el-input
            v-model="modelName"
            style="color: #626aef;border-radius: 12px;"
            placeholder="例如 deepseek-v4.1-flash"
            clearable
        />
        <div class="key-status" :class="{ saved: apiKeySaved && modelSaved }">
          <el-icon><Check v-if="apiKeySaved && modelSaved" /><Key v-else /></el-icon>
          {{ apiKeySaved && modelSaved ? '已保存到本地浏览器' : '尚未保存' }}
        </div>
        <div class="key-actions">
          <el-button class="save-btn" @click="saveApiKey">保存</el-button>
          <el-button class="card-btn" text v-if="apiKeySaved" @click="clearApiKey">清除</el-button>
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
            <span class="stat-label">语音面试总次数</span>
            <span class="stat-value">{{ voiceInterviewCount }}</span>
          </div>
          <div class="stat-item">
            <span class="stat-label">进行中的面试</span>
            <span class="stat-value accent">{{ inProgressCount }}</span>
          </div>
        </div>
        <el-button class="card-btn" text type="primary" @click="go('/backend/record')">
          查看全部记录 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </section>
    </div>

    <!-- 快捷入口 -->
    <div class="quick-grid">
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
    </div>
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

.field-label {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 12px;
  margin-bottom: 6px;
  font-size: 13px;
  color: #6b7280;
}

.key-status {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  font-size: 12px;
  color: #9ca3af;
}

.key-status.saved {
  color: #22a06b;
}

.key-actions {
  display: flex;
  gap: 8px;
}

.key-actions .card-btn {
  margin-top: 12px;
}

.save-btn {
  margin-top: 12px;
  width: 100%;
  height: 34px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #6ba8ff, #626aef);
  color: #fff;
  font-weight: 500;
  transition: opacity 0.2s ease;
}

.save-btn:hover {
  opacity: 0.88;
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
