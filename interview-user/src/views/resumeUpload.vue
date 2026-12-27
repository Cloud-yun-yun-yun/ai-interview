<script setup lang="ts">
import { uploadResume } from '@/api/business'
import FileUploadPage from '@/components/FileUploadPage.vue'
</script>

<template>
  <FileUploadPage
      title="简历上传"
      subtitle="上传简历文件，面试时可作为提问参考"
      accept-tip="支持 PDF / Word / Markdown / TXT / HTML 格式，大小不超过 10MB"
      :accept-exts="['pdf', 'doc', 'docx', 'md', 'markdown', 'txt', 'html', 'htm']"
      back-path="/backend/resume"
      uploading-tip="正在解析您的简历，请稍候..."
      :upload-fn="uploadResume"
  />
</template>
