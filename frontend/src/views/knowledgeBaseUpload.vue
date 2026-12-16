<script setup lang="ts">
import { uploadKnowledgeBase } from '@/api/business'
import FileUploadPage from '@/components/FileUploadPage.vue'
</script>

<template>
  <FileUploadPage
      title="知识库上传"
      subtitle="上传知识库文件，后续可依据知识库进行智能面试"
      accept-tip="支持 PDF / Word / PPT / Excel / Markdown / TXT / HTML，大小不超过 10MB"
      :accept-exts="['pdf', 'doc', 'docx', 'ppt', 'pptx', 'xls', 'xlsx', 'md', 'markdown', 'txt', 'html', 'htm']"
      back-path="/backend/knowledgeBase"
      uploading-tip="正在解析您的文件，请稍候..."
      :upload-fn="uploadKnowledgeBase"
  />
</template>
