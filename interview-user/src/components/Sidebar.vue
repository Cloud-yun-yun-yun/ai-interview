<script setup lang="ts">
import { computed } from 'vue'
import {
  DataBoard, List, Reading, ChatDotRound, Microphone, Document, Briefcase,
  FullScreen, Moon, Sunny
} from "@element-plus/icons-vue";
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { isDark, toggleDark } from '@/utils/theme'
import { examLock } from '@/utils/examLock'

defineProps<{
  isFullscreen: boolean
}>()

const emit = defineEmits<{
  (e: 'toggle-fullscreen'): void
}>()

const route = useRoute()
const router = useRouter()

const menus = [
  { path: '/backend/dashboard', title: '工作台', icon: DataBoard },
  { path: '/backend/enterprise/invite', title: '企业面试', icon: Briefcase },
  { path: '/backend/voice/interview/prepare', title: '语音面试', icon: Microphone },
  { path: '/backend/kbChat', title: '知识库对话', icon: ChatDotRound },
  { path: '/backend/knowledgeBase', title: '知识库管理', icon: Reading },
  { path: '/backend/resume', title: '简历管理', icon: Document },
  { path: '/backend/record', title: '面试记录', icon: List }
]

/** 子页面（确认信息 / 考试页）通过 meta.activeMenu 归到「企业面试」菜单下高亮 */
const activeMenu = computed(() => (route.meta.activeMenu as string) || route.path)

const handleMenuClick = (path: string) => {
  // 考试中：菜单置灰，点击只提示不跳转（路由守卫还会再拦一道，兜住浏览器前进后退）
  if (examLock.locked) {
    ElMessage.warning('请先完成当前考试')
    return
  }
  router.push(path)
}

/* 全屏切换：由父组件 InterviewLayout 统一管理状态，这里只负责发送事件 */
/* 黑夜/白天模式：状态与初始化统一收敛到 utils/theme.ts（main.ts 导入即生效），
   这里只消费 isDark 并调用 toggleDark，保证登录页等无侧栏页面也应用同一主题。 */
</script>

<template>
  <el-aside width="100%" class="my-aside">
    <div class="brand">
      <img class="brand-cloud" src="/cloud.svg" alt="" aria-hidden="true" />
      <span class="brand-name">云端面试</span>
    </div>

    <el-scrollbar>
      <el-menu
          class="my-menu"
          :class="{ 'is-locked': examLock.locked }"
          active-text-color="#626aef"
          :default-active="activeMenu"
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
  /* 侧栏变宽后同步放大品牌区，避免只剩一片空白 */
  padding: 24px clamp(16px, 1.4vw, 24px) 20px;
}

.brand-cloud {
  width: clamp(32px, 2.4vw, 38px);
  height: clamp(32px, 2.4vw, 38px);
  flex-shrink: 0;
  filter: drop-shadow(0 2px 5px rgba(98, 106, 239, 0.3));
}

.brand-name {
  font-size: clamp(19px, 1.5vw, 22px);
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
  /* 高度/字号/边距跟随窗口缩放，窗口放大时菜单项整体变大一档 */
  margin: 4px clamp(10px, 0.9vw, 16px);
  border-radius: 8px;
  height: clamp(48px, 3.1vw, 58px);
  line-height: clamp(48px, 3.1vw, 58px);
  font-size: clamp(15px, 1.05vw, 17px);
}

.my-menu :deep(.el-menu-item.is-active) {
  background-color: #f0f2ff;
  color: #626aef;
  font-weight: bold;
}

.my-menu :deep(.el-menu-item:hover) {
  background-color: #f5f7fa;
}

/* 企业面试进行中：除当前「企业面试」外的菜单全部置灰不可用 */
.my-menu.is-locked :deep(.el-menu-item) {
  cursor: not-allowed;
}
.my-menu.is-locked :deep(.el-menu-item:not(.is-active)) {
  color: #c0c4cc;
}
.my-menu.is-locked :deep(.el-menu-item:not(.is-active) .sidebar-icon) {
  background-color: #f4f4f5;
  color: #c0c4cc;
}
.my-menu.is-locked :deep(.el-menu-item:not(.is-active):hover) {
  background-color: transparent;
}

/* 底部操作栏：全屏 + 黑夜/白天切换（从姊妹项目 .logout-wrap 样式同步） */
.sidebar-footer {
  padding: 14px clamp(14px, 1.2vw, 20px);
  border-top: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: clamp(20px, 2vw, 32px);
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