<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, type UploadFile } from 'element-plus'
import { Document, Loading, UploadFilled } from '@element-plus/icons-vue'

/** 通用文件上传页：知识库上传、简历上传共用。差异全部由 props 传入。 */
const props = defineProps<{
  title: string
  subtitle: string
  /** 默认态的格式提示文案 */
  acceptTip: string
  /** 上传中提示文案 */
  uploadingTip?: string
  /** 上传函数：接收 File，返回 Promise */
  uploadFn: (file: File) => Promise<unknown>
}>()

const isUploading = ref(false)
const hasUploaded = ref(false)
const fileName = ref('')

const resetUpload = () => {
  hasUploaded.value = false
  fileName.value = ''
}

const handleChange = async (uploadFile: UploadFile) => {
  const file = uploadFile.raw
  if (!file) return
  try {
    isUploading.value = true
    fileName.value = file.name
    await props.uploadFn(file)
    ElMessage.success('上传成功！')
    hasUploaded.value = true
  } catch {
    ElMessage.error('上传失败，请检查文件或网络')
  } finally {
    isUploading.value = false
  }
  return false
}
</script>

<template>
  <div class="page-container">
    <div class="page-top">
      <div class="page-title">{{ title }}</div>
      <div class="page-subtitle">{{ subtitle }}</div>
    </div>

    <div class="upload-container">
      <el-upload
          drag
          action="#"
          :auto-upload="false"
          :show-file-list="false"
          :on-change="handleChange"
      >
        <div v-if="isUploading" class="upload-status-box">
          <el-icon class="is-loading" :size="50"><Loading /></el-icon>
          <p>{{ uploadingTip || '正在处理，请稍候...' }}</p>
        </div>

        <div v-else-if="hasUploaded" class="upload-success-box">
          <el-icon :size="60" color="#67C23A"><Document /></el-icon>
          <div class="file-info">
            <span class="file-name">{{ fileName }}</span>
            <span class="file-desc">已上传成功</span>
          </div>
          <el-button type="info" plain @click.stop="resetUpload">重新上传</el-button>
        </div>

        <div v-else class="default-upload-box">
          <el-icon class="el-icon--upload" style="color: #626aef;"><UploadFilled /></el-icon>
          <div class="el-upload__text">
            拖拽文件至此，或 <span class="highlight">点击上传</span>
            <div class="sub-text">{{ acceptTip }}</div>
          </div>
        </div>
      </el-upload>
    </div>
  </div>
</template>

<style scoped>
.page-container {
  width: 100%;
  height: 100%;
  background-color: #f7f9fc;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-sizing: border-box;
}
.page-top {
  padding-top: 100px;
  padding-bottom: 50px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}
.page-title {
  font-size: 36px;
  color: #1a1a1a;
  font-weight: 600;
  letter-spacing: 1px;
  line-height: 1.4;
}
.page-subtitle {
  font-size: 16px;
  color: #8c92a4;
  font-weight: 400;
  letter-spacing: 0.5px;
}
.upload-container {
  width: 520px;
  height: 320px;
  margin: 0 auto;
}
:deep(.el-upload-dragger) {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  border-radius: 12px;
  background-color: #ffffff;
  border: 2px dashed #dcdfe6;
  transition: all 0.3s ease;
}
:deep(.el-upload-dragger:hover) {
  border-color: #626aef;
  background-color: #f5f5ff;
}
.el-icon--upload {
  font-size: 60px;
  color: #626aef;
  margin-bottom: 16px;
}
.el-upload__text {
  font-size: 15px;
  color: #606266;
  line-height: 1.6;
  margin-top: 16px;
  text-align: center;
}
.highlight {
  color: #626aef;
  font-weight: 500;
  cursor: pointer;
}
.sub-text {
  font-size: 13px;
  color: #a8abb2;
  margin-top: 8px;
}
.upload-status-box,
.upload-success-box,
.default-upload-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
}
.upload-success-box {
  cursor: default;
}
.file-info {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}
.file-name { font-size: 16px; color: #333; }
.file-desc { font-size: 13px; color: #909399; }
.is-loading { animation: rotating 2s linear infinite; }
@keyframes rotating { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }
</style>
