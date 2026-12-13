<script setup lang="ts">
import { DataBoard, List, Reading, ChatDotRound, Microphone, Document } from "@element-plus/icons-vue";

import { useRouter } from 'vue-router'

const router = useRouter()

const menus = [
  { path: '/backend/dashboard', title: '工作台', icon: DataBoard },
  { path: '/backend/voice/interview/prepare', title: '语音面试', icon: Microphone },
  { path: '/backend/kbChat', title: '知识库对话', icon: ChatDotRound },
  { path: '/backend/knowledgeBase', title: '知识库管理', icon: Reading },
  { path: '/backend/resume', title: '简历管理', icon: Document },
  { path: '/backend/record', title: '面试记录', icon: List }
]

const handleMenuClick = (path: string) => {
  router.push(path)
}
</script>

<template>
  <el-aside width="100%" class="my-aside">
    <div class="brand">
      <svg class="brand-cloud" viewBox="0 0 640 512" aria-hidden="true">
        <defs>
          <linearGradient id="cloudGradient" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#9ec5ff" />
            <stop offset="100%" stop-color="#626aef" />
          </linearGradient>
        </defs>
        <path fill="url(#cloudGradient)" d="M537.6 226.6c4.1-10.7 6.4-22.4 6.4-34.6 0-53-43-96-96-96-19.7 0-38.2 6-53.3 16.2C367 64.2 315.3 32 256 32c-88.4 0-160 71.6-160 160 0 2.7.1 5.4.2 8.1C40.2 219.8 0 269.8 0 328c0 61.9 50.1 112 112 112h416c61.9 0 112-50.1 112-112 0-44.9-26.4-83.6-64.4-101.4z" />
      </svg>
      <span class="brand-name">云端面试</span>
    </div>

    <el-scrollbar>
      <el-menu
          class="my-menu"
          background-color="#fff"
          active-text-color="#626aef"
          :default-active="$route.path"
          text-color="#303133"
      >
        <el-menu-item
            v-for="item in menus"
            :key="item.path"
            :index="item.path"
            @click="handleMenuClick(item.path)"
        >
          <el-icon class="sidebar-icon">
            <component :is="item.icon" />
          </el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-scrollbar>
  </el-aside>
</template>

<style scoped>
.my-aside {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 24px 20px 20px;
}

.brand-cloud {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  filter: drop-shadow(0 2px 5px rgba(98, 106, 239, 0.3));
}

.brand-name {
  font-size: 20px;
  font-weight: 700;
  background: linear-gradient(135deg, #6ba8ff, #626aef);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  white-space: nowrap;
}

.sidebar-icon {
  background-color: #f0f2ff;
  padding: 2px;
  border-radius: 4px;
}

.my-menu {
  border-right: none;
}

.my-menu :deep(.el-menu-item) {
  margin: 4px 12px;
  border-radius: 8px;
  height: 50px;
  line-height: 50px;
  font-size: 16px;
}

.my-menu :deep(.el-menu-item.is-active) {
  background-color: #f0f2ff;
  color: #626aef;
  font-weight: bold;
}

.my-menu :deep(.el-menu-item:hover) {
  background-color: #f5f7fa;
}
</style>
