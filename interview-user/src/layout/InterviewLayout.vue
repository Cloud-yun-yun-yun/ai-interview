<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Expand, Fold, House } from '@element-plus/icons-vue'
import Sidebar from "../components/Sidebar.vue";
import { examLock } from '@/utils/examLock'

const router = useRouter()
const collapsed = ref(true)

/* 全屏状态：仅让应用窗口（默认 75%/85%）撑满浏览器可视区域，不调用浏览器原生全屏 */
const isFullscreen = ref(false)

const toggleFullscreen = () => {
  isFullscreen.value = !isFullscreen.value
}
</script>
<template>
  <!-- 新增一个全屏的外层背景 -->
  <div class="app-wrapper">
    <!-- 这里是你的主应用窗口 -->
    <div class="common-layout" :class="{ 'is-fullscreen': isFullscreen }">
      <el-container>
        <el-aside class="aside-layout" :class="{ collapsed }">
          <Sidebar :is-fullscreen="isFullscreen" @toggle-fullscreen="toggleFullscreen"/>
        </el-aside>
        <el-container class="main-layout">
          <el-main class="main-content">
            <router-view></router-view>
          </el-main>
        </el-container>
      </el-container>

      <button
          class="sidebar-toggle"
          :class="{ collapsed }"
          @click="collapsed = !collapsed"
          :title="collapsed ? '展开菜单' : '收起菜单'"
      >
        <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
      </button>

      <el-tooltip content="回到企业面试" placement="right">
        <button
            class="home-fab"
            :class="{ collapsed, locked: examLock.locked }"
            @click="router.push('/interview/enterprise/invite')"
        >
          <el-icon><House /></el-icon>
        </button>
      </el-tooltip>

    </div>
  </div>
</template>
<style scoped>
/* 1. 最外层背景（全屏） */
.app-wrapper {
  height: 100vh;
  width: 100vw;
  display: flex;
  justify-content: center;
  align-items: center;
  background-color: #eef2f9;
  overflow: hidden; /* 关键：外面的世界绝对不准滚动 */
}

/* 2. 你的白色应用窗口 */
.common-layout {
  position: relative;
  width: 75%;
  height: 85%;
  max-width: 1400px;
  max-height: 900px;
  background-color: #fff;
  border-radius: 16px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.08);
  overflow: hidden; /* 关键：保护圆角，禁止溢出 */
  display: flex;
  /* 侧栏按窗口宽度百分比走：16% ≈ 企业端 220px / 1400px 的占比，
     放大缩小时不用再改数值；190px 下限兜住小窗口，避免菜单被压扁。 */
  --aside-width: max(190px, 16%);
  transition: width 0.3s ease, height 0.3s ease, border-radius 0.3s ease;
}

/* 全屏展开：窗口从 75%/85% 撑满浏览器可视区域（侧栏仍按 16% 比例走） */
.common-layout.is-fullscreen {
  width: 100%;
  height: 100%;
  max-width: none;
  max-height: none;
  border-radius: 0;
  box-shadow: none;
}

/* 3. 左侧菜单 */
.aside-layout {
  height: 100%;
  width: var(--aside-width);
  flex-shrink: 0; /* 保证不被右侧挤压 */
  background-color: #fff;
  border-right: 1px solid #f0f0f0;
  box-sizing: border-box;
  overflow: hidden; /* 菜单内部超长时不把外层撑出滚动条 */
  transition: width 0.3s ease;
}

/* 收起：宽度归零，内容被裁掉，只留边缘的按钮 */
.aside-layout.collapsed {
  width: 0;
  border-right: none;
}

/* 4. 折叠开关：贴在主窗口左边缘，随侧栏收起而移动 */
.sidebar-toggle {
  position: absolute;
  top: 18px;
  left: var(--aside-width);
  transform: translateX(-50%);
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid #e5e7eb;
  border-radius: 50%;
  background-color: #fff;
  color: #626aef;
  font-size: 15px;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  transition: left 0.3s ease;
}

.sidebar-toggle:hover {
  background-color: #f0f2ff;
}

.sidebar-toggle.collapsed {
  left: 0;
  transform: translateX(0);
}

/* 折叠按钮下方的全局「回到工作台」按钮 */
.home-fab {
  position: absolute;
  top: 56px;
  left: var(--aside-width);
  transform: translateX(-50%);
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid #e5e7eb;
  border-radius: 50%;
  background-color: #fff;
  color: #626aef;
  font-size: 15px;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  transition: left 0.3s ease, background 0.2s ease;
}

.home-fab:hover {
  background-color: #f0f2ff;
}

.home-fab.collapsed {
  left: 0;
  transform: translateX(0);
}

/* 企业面试进行中：回到工作台按钮置灰（点击由路由守卫拦截并提示） */
.home-fab.locked {
  color: #c0c4cc;
  cursor: not-allowed;
}
.home-fab.locked:hover {
  background-color: #fff;
}

/* 5. 右侧大容器 */
.main-layout {
  background-color: #f5f7fa;
  height: 100%;
  flex: 1; /* 关键：占据剩余空间 */
  display: flex;
  flex-direction: column;
  overflow: hidden; /* 关键：让滚动条交给内部的 main-content */
}

/* 6. 包裹你路由页面的区域（出滚动条的地方） */
.main-content {
  flex: 1;
  /* 内边距跟着窗口放大，否则窗口越大，内容越贴边 */
  padding: clamp(16px, 1.4vw, 30px);
  box-sizing: border-box;
  overflow-y: auto; /* 这里出现纵向滚动条 */
  overflow-x: hidden; /* 这里绝对禁止横向滚动条 */
}

/* 如果你用了 Element Plus，一定要重置它的默认高度 */
.el-container {
  height: 100%;
}
</style>