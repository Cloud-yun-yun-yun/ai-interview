<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type UploadFile } from 'element-plus'
import { UploadFilled, Document, CircleCheck, Close, ArrowLeft } from '@element-plus/icons-vue'
import type { SilentConfig } from '@/utils/request'

/**
 * 通用文件上传页：知识库上传、简历上传共用。差异全部由 props 传入。
 * 交互：选择文件 -> 预览 -> 点“开始上传”显式上传 -> 失败弹窗显示原因并可“重新上传” -> 成功后“返回”。
 */
const props = defineProps<{
  title: string
  subtitle: string
  /** 默认态的格式提示文案 */
  acceptTip: string
  /** 允许的文件扩展名白名单（小写，不含点），由调用方按后端支持格式传入 */
  acceptExts: string[]
  /** 上传成功后的返回路径 */
  backPath: string
  /** 上传中提示文案 */
  uploadingTip?: string
  /** 上传函数：接收 File 与静默配置，返回 Promise */
  uploadFn: (file: File, config?: SilentConfig) => Promise<unknown>
}>()

const router = useRouter()

type Phase = 'choose' | 'preview' | 'success'
const phase = ref<Phase>('choose')
const file = ref<File | null>(null)
const uploading = ref(false)
const failed = ref(false)

const fileSize = computed(() => {
  if (!file.value) return ''
  const kb = file.value.size / 1024
  return kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${Math.round(kb)} KB`
})

/** 选中文件：进入预览态，不立即上传 */
const handleChange = (uploadFile: UploadFile) => {
  const raw = uploadFile.raw
  if (!raw) return
  const dot = raw.name.lastIndexOf('.')
  const ext = dot !== -1 ? raw.name.slice(dot + 1).toLowerCase() : ''
  if (!props.acceptExts.includes(ext)) {
    ElMessage.error(`仅支持 ${props.acceptExts.map(e => e.toUpperCase()).join(' / ')} 格式`)
    return false
  }
  if (raw.size > 10 * 1024 * 1024) {
    ElMessage.error('文件大小不能超过 10MB')
    return false
  }
  file.value = raw
  failed.value = false
  phase.value = 'preview'
  return false
}

/** 移除文件，回到选择态 */
const removeFile = () => {
  file.value = null
  failed.value = false
  phase.value = 'choose'
}

/** 开始上传：失败弹窗显示后端原因，按钮变“重新上传”；成功后显示“返回” */
const startUpload = async () => {
  if (!file.value || uploading.value) return
  uploading.value = true
  failed.value = false
  try {
    // silentError：不让拦截器重复弹 toast，统一用下方弹窗反馈
    await props.uploadFn(file.value, { silentError: true })
    phase.value = 'success'
  } catch (e: any) {
    const reason = e?.message || '未知错误，请稍后重试'
    await ElMessageBox.alert(reason, '上传失败', {
      type: 'error',
      confirmButtonText: '我知道了',
      autofocus: true
    }).catch(() => {})
    failed.value = true // phase 保持 preview，按钮文案切为“重新上传”
  } finally {
    uploading.value = false
  }
}
</script>

<template>
  <div class="page-container">
    <h1 class="title">{{ title }}</h1>
    <p class="subtitle">{{ subtitle }}</p>

    <!-- 卡片：选择态 -->
    <div v-if="phase === 'choose'" class="card">
      <el-upload
          drag
          action="#"
          :auto-upload="false"
          :show-file-list="false"
          :on-change="handleChange"
          class="uploader"
      >
        <div class="choose-inner">
          <div class="upload-icon-box">
            <el-icon :size="30"><UploadFilled /></el-icon>
          </div>
          <div class="choose-main">点击或拖拽文件至此处</div>
          <div class="choose-tip">{{ acceptTip }}</div>
          <button class="pick-btn" type="button">选择文件</button>
        </div>
      </el-upload>
    </div>

    <!-- 卡片：预览 / 上传中 / 成功 -->
    <div v-else class="card">
      <div class="file-hero">
        <div class="file-icon" :class="{ done: phase === 'success' }">
          <el-icon :size="30"><CircleCheck v-if="phase === 'success'" /><Document v-else /></el-icon>
        </div>
      </div>
      <div class="preview-item">
        <div class="preview-info">
          <span class="preview-name">{{ file?.name }}</span>
          <span class="preview-size">{{ fileSize }}</span>
        </div>
        <button
            v-if="phase !== 'success'"
            class="remove-btn"
            type="button"
            title="移除文件"
            @click="removeFile"
        >
          <el-icon :size="16"><Close /></el-icon>
        </button>
      </div>
    </div>

    <!-- 底部操作按钮 -->
    <div v-if="phase === 'preview'" class="action-area">
      <el-button
          class="start-btn"
          :loading="uploading"
          @click="startUpload"
      >
        {{ uploading ? (uploadingTip || '正在上传...') : (failed ? '重新上传' : '开始上传') }}
      </el-button>
    </div>
    <div v-else-if="phase === 'success'" class="action-area">
      <el-tooltip content="已上传成功，可返回" placement="top" :show-after="200">
        <el-button class="back-btn" @click="router.push(backPath)">
          <el-icon style="margin-right:6px"><ArrowLeft /></el-icon>返回
        </el-button>
      </el-tooltip>
    </div>
  </div>
</template>

<style scoped>
.page-container {
  width: 100%;
  height: 100%;
  min-height: 560px;
  background-color: #f5f6fb;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-sizing: border-box;
  padding: 40px 20px 60px;
}
.title {
  font-size: 34px;
  font-weight: 800;
  color: #1a1d3a;
  margin: 24px 0 8px;
  letter-spacing: 0.5px;
}
.subtitle {
  font-size: 15px;
  color: #8c92a4;
  margin: 0 0 30px;
}
.card {
  width: 720px;
  max-width: 100%;
  min-height: 240px;
  background: #ffffff;
  border-radius: 20px;
  box-shadow: 0 12px 32px rgba(20, 24, 70, 0.06);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 30px 40px;
  box-sizing: border-box;
}
/* 选择态 */
.uploader { width: 100%; }
:deep(.el-upload) { width: 100%; }
:deep(.el-upload-dragger) {
  width: 100%;
  border: none;
  border-radius: 16px;
  background: transparent;
  padding: 10px 0;
}
.choose-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
}
.upload-icon-box {
  width: 60px;
  height: 60px;
  border-radius: 16px;
  background: #f0f1f6;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9aa0b4;
  margin-bottom: 20px;
}
.choose-main {
  font-size: 18px;
  font-weight: 700;
  color: #2b2f45;
  margin-bottom: 8px;
}
.choose-tip {
  font-size: 13px;
  color: #a8abb2;
  margin-bottom: 24px;
  text-align: center;
}
.pick-btn {
  border: none;
  background: #626aef;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  padding: 12px 26px;
  border-radius: 12px;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(98, 106, 239, 0.28);
  transition: background 0.2s, box-shadow 0.2s;
}
.pick-btn:hover {
  background: #7c83f5;
  box-shadow: 0 10px 22px rgba(98, 106, 239, 0.36);
}
/* 预览态 */
.file-hero { margin-bottom: 20px; }
.file-icon {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: #eef0ff;
  color: #626aef;
  display: flex;
  align-items: center;
  justify-content: center;
}
.file-icon.done {
  background: #e9f9ef;
  color: #22a06b;
}
.preview-item {
  width: 440px;
  max-width: 100%;
  background: #f7f8fc;
  border-radius: 12px;
  padding: 14px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-sizing: border-box;
}
.preview-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
  overflow: hidden;
}
.preview-name {
  font-size: 15px;
  font-weight: 600;
  color: #2b2f45;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.preview-size { font-size: 12px; color: #9aa0b4; }
.remove-btn {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border: none;
  border-radius: 8px;
  background: #ffe9e9;
  color: #f56c6c;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}
.remove-btn:hover { background: #ffd6d6; }
/* 底部按钮 */
.action-area {
  margin-top: 28px;
  display: flex;
  justify-content: center;
}
.start-btn {
  height: 46px;
  padding: 0 34px;
  font-size: 16px;
  font-weight: 700;
  border: none;
  border-radius: 12px;
  background: #18a058;
  color: #fff;
  box-shadow: 0 8px 18px rgba(24, 160, 88, 0.28);
}
.start-btn:hover { background: #36ad6a; }
.back-btn {
  height: 46px;
  padding: 0 34px;
  font-size: 16px;
  font-weight: 700;
  border-radius: 12px;
  background: #ffffff;
  color: #5a6079;
  border: 1px solid #dcdfe6;
  box-shadow: 0 4px 12px rgba(20, 24, 70, 0.06);
}
.back-btn:hover {
  color: #626aef;
  border-color: #626aef;
  background: #f7f8ff;
}
</style>
