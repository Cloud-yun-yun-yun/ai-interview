<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { TOKEN_KEY, ADMIN_NAME_KEY } from '@/router'
import { adminLogout } from '@/api/admin'
import { menus } from './menu'

const route = useRoute()
const router = useRouter()

const collapsed = ref(false)

const adminName = ref(localStorage.getItem(ADMIN_NAME_KEY) || 'admin')
const avatarText = computed(() => adminName.value.slice(0, 1).toUpperCase())

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => (route.meta.title as string) ?? '')
const currentGroup = computed(() => (route.meta.group as string) ?? '')

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  // JWT 无状态，服务端不需要真正注销，失败也不影响本地退出
  await adminLogout().catch(() => undefined)
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(ADMIN_NAME_KEY)
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<template>
  <el-container class="layout">
    <!-- 左侧菜单 -->
    <el-aside class="sidebar" :width="collapsed ? '64px' : '220px'">
      <div class="logo">
        <div class="logo-mark">
          <el-icon :size="16" color="#fff"><Monitor /></el-icon>
        </div>
        <span v-show="!collapsed" class="logo-text">AI 面试管理端</span>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapsed"
          :collapse-transition="false"
          router
          class="side-menu"
        >
          <template v-for="item in menus" :key="item.title">
            <el-sub-menu v-if="item.children" :index="item.title">
              <template #title>
                <el-icon><component :is="item.icon" /></el-icon>
                <span>{{ item.title }}</span>
              </template>
              <el-menu-item v-for="child in item.children" :key="child.path" :index="child.path!">
                <el-icon><component :is="child.icon" /></el-icon>
                <template #title>{{ child.title }}</template>
              </el-menu-item>
            </el-sub-menu>

            <el-menu-item v-else :index="item.path!">
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div v-show="!collapsed" class="sidebar-footer">AI Interview · Enterprise</div>
    </el-aside>

    <el-container class="right">
      <!-- 顶部栏 -->
      <el-header class="header" height="56px">
        <div class="header-left">
          <el-icon class="header-icon" :size="18" @click="collapsed = !collapsed">
            <Expand v-if="collapsed" />
            <Fold v-else />
          </el-icon>

          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="currentGroup">{{ currentGroup }}</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <el-dropdown trigger="click">
          <div class="user">
            <el-avatar :size="28" class="avatar">{{ avatarText }}</el-avatar>
            <span class="username">{{ adminName }}</span>
            <el-icon :size="12"><CaretBottom /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled>企业信息（待接入）</el-dropdown-item>
              <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <!-- 中间视图 -->
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100vh;
}

.sidebar {
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, var(--admin-sidebar-top) 0%, var(--admin-sidebar-bottom) 100%);
  transition: width 0.25s;
  overflow: hidden;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 56px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  flex-shrink: 0;
  white-space: nowrap;
}

.logo-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 8px;
  background: linear-gradient(135deg, #2f6299, #1b3a5f);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.35);
}

.logo-text {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
  color: #f2f6fb;
}

.menu-scroll {
  flex: 1;
  overflow-y: auto;
}

.side-menu {
  --el-menu-bg-color: transparent;
  --el-menu-text-color: var(--admin-sidebar-text);
  --el-menu-hover-bg-color: var(--admin-sidebar-hover);
  --el-menu-active-color: #fff;
  border-right: none;
  padding: 10px 0;
}

.side-menu:not(.el-menu--collapse) {
  width: 220px;
}

.side-menu .el-menu-item,
.side-menu :deep(.el-sub-menu__title) {
  height: 44px;
  line-height: 44px;
  margin: 2px 8px;
  border-radius: 6px;
  color: var(--admin-sidebar-text);
}

.side-menu :deep(.el-sub-menu__title:hover),
.side-menu .el-menu-item:hover {
  background-color: var(--admin-sidebar-hover);
  color: #e7eef7;
}

.side-menu :deep(.el-sub-menu .el-menu-item) {
  min-width: auto;
  padding-left: 44px !important;
}

/* 展开的子菜单底色再暗一点，和父级拉开层次 */
.side-menu :deep(.el-menu--inline) {
  background-color: rgba(0, 0, 0, 0.14);
  border-radius: 6px;
  margin: 0 8px;
  padding: 2px 0;
}

.side-menu :deep(.el-menu--inline .el-menu-item) {
  margin: 2px 0;
  border-radius: 6px;
}

.side-menu :deep(.el-menu-item.is-active) {
  position: relative;
  background-color: var(--admin-sidebar-active);
  color: #fff;
  font-weight: 500;
}

.side-menu :deep(.el-menu-item.is-active)::before {
  content: '';
  position: absolute;
  left: 0;
  top: 11px;
  bottom: 11px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background-color: #5f9ae6;
}

.side-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  color: #e7eef7;
}

.sidebar-footer {
  padding: 12px 16px;
  font-size: 11px;
  letter-spacing: 0.5px;
  color: rgba(179, 196, 217, 0.45);
  border-top: 1px solid rgba(255, 255, 255, 0.05);
  white-space: nowrap;
  overflow: hidden;
}

.right {
  min-width: 0;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--admin-surface);
  border-bottom: 1px solid var(--admin-card-border);
  box-shadow: 0 1px 4px rgba(13, 34, 61, 0.05);
  padding: 0 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.header-icon {
  display: flex;
  cursor: pointer;
  color: #5c6b80;
  transition: color 0.2s;
}

.header-icon:hover {
  color: var(--el-color-primary);
}

.header :deep(.el-breadcrumb__inner) {
  color: #7b8899;
  font-weight: 400;
}

.header :deep(.el-breadcrumb__inner.is-link:hover) {
  color: var(--el-color-primary);
}

.header :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: var(--admin-heading);
  font-weight: 500;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: #3c4a5c;
  outline: none;
}

.avatar {
  background: linear-gradient(135deg, #2f6299, #1b3a5f);
  color: #fff;
  font-size: 13px;
}

.main {
  background-color: var(--admin-page-bg);
  padding: 16px;
  overflow-y: auto;
}
</style>