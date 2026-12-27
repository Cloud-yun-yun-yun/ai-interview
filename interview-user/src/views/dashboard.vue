<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {
  Key, ArrowRight, ChatDotRound, Cpu, SwitchButton, Microphone,
  Edit, Lock, FolderOpened, DataAnalysis, Document
} from '@element-plus/icons-vue'
import ModelConfigDialog from '@/components/ModelConfigDialog.vue'
import {
  ALIYUN_BASE_URL, EMBEDDING_MODEL, getApiKey, getModelName, getVoiceWorkspaceId
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const router = useRouter()

// 配置弹窗开关与展示信息
const configVisible = ref(false)
const textModel = ref(getModelName())
const embeddingModel = ref(EMBEDDING_MODEL)
const omniModel = ref(DEFAULT_OMNI_MODEL)
const workspaceId = ref(getVoiceWorkspaceId())
const configured = ref(!!getApiKey())
const apiKeyLabel = ref('')

function maskKey(key: string): string {
  if (!key) return '未填写'
  if (key.length <= 8) return '****'
  return `${key.slice(0, 4)}****${key.slice(-4)}`
}

function refreshConfig() {
  const key = getApiKey()
  configured.value = !!key
  apiKeyLabel.value = maskKey(key)
  textModel.value = getModelName()
  workspaceId.value = getVoiceWorkspaceId()
}

refreshConfig()

/** 右侧五个快捷入口 */
const quickEntries = [
  { title: '语音面试', desc: '开始一场实时语音模拟面试', icon: Microphone, path: '/backend/voice/interview/prepare' },
  { title: '知识库对话', desc: '选择知识库，与文档内容对话', icon: ChatDotRound, path: '/backend/kbChat' },
  { title: '知识库管理', desc: '管理文档与向量化状态', icon: FolderOpened, path: '/backend/knowledgeBase' },
  { title: '简历管理', desc: '上传与管理简历文件', icon: Document, path: '/backend/resume' },
  { title: '查看面试记录', desc: '查看历史面试记录', icon: DataAnalysis, path: '/backend/record' }
]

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
        <p>配置模型密钥、管理简历，开启一场沉浸式的 AI 模拟面试。</p>
      </div>
      <button class="welcome-logout" @click="handleLogout" title="退出登录">
        <el-icon><SwitchButton /></el-icon>
        <span>退出登录</span>
      </button>
    </section>

    <!-- 第二行：模型配置（左半宽）+ 五个快捷入口（右半宽纵向排列） -->
    <div class="card-grid">
      <!-- 模型配置：完整展示当前配置 -->
      <section class="card config-card">
        <div class="card-head">
          <span class="card-icon icon-purple"><el-icon><Cpu /></el-icon></span>
          <h3>模型配置</h3>
          <el-button class="edit-btn" text type="primary" @click="configVisible = true">
            <el-icon><Edit /></el-icon> 修改
          </el-button>
        </div>
        <p class="card-desc">仅支持阿里云百炼，文本、向量、语音三类模型共用一处 API Key。</p>

        <div class="config-list">
          <div class="config-item">
            <span class="config-label"><el-icon><Key /></el-icon> API Key</span>
            <span class="config-value" :class="{ 'config-locked': !configured }">
              {{ configured ? apiKeyLabel : '未配置' }}
            </span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><ChatDotRound /></el-icon> 文本模型</span>
            <span class="config-value">{{ textModel }}</span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><DataAnalysis /></el-icon> 向量模型</span>
            <span class="config-value config-locked">
              {{ embeddingModel }} <el-icon><Lock /></el-icon>
            </span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><Microphone /></el-icon> 全模态模型</span>
            <span class="config-value config-locked">
              {{ omniModel }} <el-icon><Lock /></el-icon>
            </span>
          </div>
          <div class="config-item">
            <span class="config-label"><el-icon><FolderOpened /></el-icon> 业务空间 ID</span>
            <span class="config-value" :class="{ 'config-locked': !workspaceId }">
              {{ workspaceId || '未配置' }}
            </span>
          </div>
        </div>
        <div class="config-foot">Base URL：{{ ALIYUN_BASE_URL }}</div>
      </section>

      <!-- 右侧：五个快捷按钮，与模型配置卡片等高 -->
      <div class="quick-list">
        <button
            v-for="entry in quickEntries"
            :key="entry.path"
            class="quick-card"
            @click="go(entry.path)"
        >
          <span class="quick-icon"><el-icon><component :is="entry.icon" /></el-icon></span>
          <span class="quick-text">
            <strong>{{ entry.title }}</strong>
            <small>{{ entry.desc }}</small>
          </span>
          <el-icon class="quick-arrow"><ArrowRight /></el-icon>
        </button>
      </div>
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
  gap: 30px;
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

/* 第二行：左半宽模型配置 + 右半宽五个快捷入口 */
.card-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  align-items: stretch;
}

.config-card {
  display: flex;
  flex-direction: column;
}

.quick-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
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
  white-space: nowrap;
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

.icon-purple {
  background-color: #f0f2ff;
  color: #626aef;
}

.card-desc {
  margin: 0 0 14px;
  font-size: 13px;
  line-height: 1.6;
  color: #6b7280;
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
  padding: 8px 12px;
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

.config-foot {
  margin-top: auto;
  padding-top: 10px;
  font-size: 12px;
  color: #9ca3af;
  word-break: break-all;
}

/* 快捷入口卡片：沿用原有样式，纵向平分右侧高度 */
.quick-card {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 14px 20px;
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
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background-color: #f0f2ff;
  color: #626aef;
  font-size: 20px;
  flex-shrink: 0;
}


.quick-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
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

/* 手机等极窄窗口才落成单列，桌面保持左右分栏 */
@media (max-width: 700px) {
  .card-grid {
    grid-template-columns: minmax(0, 1fr);
  }
  .quick-card {
    flex: none;
  }
}
</style>