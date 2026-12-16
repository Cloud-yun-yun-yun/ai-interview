<script setup lang="ts">
import {
  DataBoard, List, Reading, ChatDotRound, Microphone, Document,
  FullScreen, Moon, Sunny
} from "@element-plus/icons-vue";
import { useRouter } from 'vue-router'
import { isDark, toggleDark } from '@/utils/theme'

defineProps<{
  isFullscreen: boolean
}>()

const emit = defineEmits<{
  (e: 'toggle-fullscreen'): void
}>()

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

/* 全屏切换：由父组件 InterviewLayout 统一管理状态，这里只负责发送事件 */
/* 黑夜/白天模式：状态与初始化统一收敛到 utils/theme.ts（main.ts 导入即生效），
   这里只消费 isDark 并调用 toggleDark，保证登录页等无侧栏页面也应用同一主题。 */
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
          active-text-color="#626aef"
          :default-active="$route.path"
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

    <div class="sidebar-footer">
      <el-tooltip :content="isFullscreen ? '退出全屏' : '全屏'" placement="top">
        <el-button link class="side-icon-btn" @click="emit('toggle-fullscreen')">
          <el-icon><FullScreen /></el-icon>
        </el-button>
      </el-tooltip>
      <el-tooltip :content="isDark ? '切换白天模式' : '切换黑夜模式'" placement="top">
        <el-button link class="side-icon-btn" @click="toggleDark">
          <el-icon><Sunny v-if="!isDark" /><Moon v-else /></el-icon>
        </el-button>
      </el-tooltip>
    </div>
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

/* 底部操作栏：全屏 + 黑夜/白天切换（从姊妹项目 .logout-wrap 样式同步） */
.sidebar-footer {
  padding: 14px 16px;
  border-top: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  flex-shrink: 0;
}

.side-icon-btn {
  font-size: 18px;
  color: #606266;
}

.side-icon-btn:hover {
  color: #626aef;
}

/* 黑夜模式的全部配色统一收敛到全局 styles/dark.css（含侧栏），此处不再重复定义 */
</style>