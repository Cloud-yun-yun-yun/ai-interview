<script setup lang="ts">
import { uploadKnowledgeBase } from '@/api/business'
import FileUploadPage from '@/components/FileUploadPage.vue'
</script>

<template>
  <FileUploadPage
      title="知识库上传"
      subtitle="上传知识库文件，后续可依据知识库进行智能面试"
      accept-tip="支持 PDF / Word / Markdown / TXT / HTML 等文本文件，大小不超过 10MB"
      uploading-tip="正在解析您的文件，请稍候..."
      :upload-fn="uploadKnowledgeBase"
  />
</template>
