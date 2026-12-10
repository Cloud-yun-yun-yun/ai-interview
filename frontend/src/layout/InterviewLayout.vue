<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import {Expand, Fold, House, Close, SwitchButton} from '@element-plus/icons-vue'

import AppMain from "../components/AppMain.vue";
import Sidebar from "../components/Sidebar.vue";

const router = useRouter()
const collapsed = ref(true)

const handleLogout = async () => {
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
  <!-- 新增一个全屏的外层背景 -->
  <div class="app-wrapper">
    <!-- 这里是你的主应用窗口 -->
    <div class="common-layout">
      <el-container>
        <el-aside class="aside-layout" :class="{ collapsed }">
          <Sidebar/>
        </el-aside>
        <el-container class="main-layout">
          <el-main class="main-content">
            <AppMain/>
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

      <el-tooltip content="回到工作台" placement="right">
        <button
            class="home-fab"
            :class="{ collapsed }"
            @click="router.push('/backend/dashboard')"
        >
          <el-icon><House /></el-icon>
        </button>
      </el-tooltip>

      <el-tooltip content="退出登录" placement="bottom">
        <button class="logout-fab" @click="handleLogout">
          <el-icon><SwitchButton /></el-icon>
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
  width: 60%;
  height: 75%;
  max-width: 1400px;
  max-height: 900px;
  background-color: #fff;
  border-radius: 16px;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.08);
  overflow: hidden; /* 关键：保护圆角，禁止溢出 */
  display: flex;
}

/* 3. 左侧菜单 */
.aside-layout {
  height: 100%;
  width: 200px;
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
  left: 200px;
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
  left: 200px;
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

/* 右上角退出按钮：与折叠按钮等高，红色叉、无背景 */
.logout-fab {
  position: absolute;
  top: 18px;
  right: 18px;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  background: transparent;
  color: #f56c6c;
  font-size: 18px;
  font-weight: bold;
  cursor: pointer;
  transition: color 0.2s ease;
}

.logout-fab:hover {
  color: #d95757;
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
  padding: 20px;
  box-sizing: border-box;
  overflow-y: auto; /* 这里出现纵向滚动条 */
  overflow-x: hidden; /* 这里绝对禁止横向滚动条 */
}

/* 如果你用了 Element Plus，一定要重置它的默认高度 */
.el-container {
  height: 100%;
}
</style>
