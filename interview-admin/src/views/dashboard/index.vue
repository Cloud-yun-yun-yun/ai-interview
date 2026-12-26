<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

const router = useRouter()

const stats = [
  {
    label: '今日面试场次',
    value: 12,
    icon: 'Calendar',
    color: '#1e4266',
    bg: '#e6ebef',
  },
  {
    label: '待约面候选人',
    value: 5,
    icon: 'AlarmClock',
    color: '#a8762a',
    bg: '#f7ecd9',
  },
  {
    label: '本周完成面试',
    value: 34,
    icon: 'CircleCheck',
    color: '#4a7a4e',
    bg: '#e8efe4',
  },
  {
    label: '平均得分',
    value: '78.6',
    icon: 'TrendCharts',
    color: '#6b7684',
    bg: '#ece8e0',
  },
]

const shortcuts = [
  { title: '出题管理', desc: '维护题库与题目', icon: 'EditPen', path: '/question/bank' },
  { title: '约面管理', desc: '安排候选人面试', icon: 'AlarmClock', path: '/interview/appointment' },
  { title: 'AI 考试配置', desc: '配置考试参数', icon: 'Setting', path: '/ai/exam-config' },
  { title: '邀请码', desc: '发送面试邀请', icon: 'Ticket', path: '/invite-code' },
]

function go(path: string) {
  router.push(path)
}

function todo() {
  ElMessage.info('该功能待接入后端接口')
}
</script>

<template>
  <div class="page">
    <!-- 数据概览 -->
    <el-row :gutter="16">
      <el-col v-for="item in stats" :key="item.label" :xs="12" :sm="12" :md="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-inner">
            <div class="stat-icon" :style="{ background: item.bg, color: item.color }">
              <el-icon :size="20"><component :is="item.icon" /></el-icon>
            </div>
            <div class="stat-text">
              <p class="stat-label">{{ item.label }}</p>
              <p class="stat-value">{{ item.value }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <!-- 快捷入口 -->
      <el-col :xs="24" :md="14">
        <el-card shadow="never" class="page-card">
          <template #header>
            <span class="table-title">快捷入口</span>
          </template>
          <div class="shortcut-grid">
            <div
              v-for="item in shortcuts"
              :key="item.path"
              class="shortcut"
              @click="go(item.path)"
            >
              <span class="shortcut-icon">
                <el-icon :size="16"><component :is="item.icon" /></el-icon>
              </span>
              <div>
                <p class="shortcut-title">{{ item.title }}</p>
                <p class="shortcut-desc">{{ item.desc }}</p>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>

      <!-- 进度说明 -->
      <el-col :xs="24" :md="10">
        <el-card shadow="never" class="page-card">
          <template #header>
            <span class="table-title">当前进度</span>
          </template>
          <ul class="progress-list">
            <li><el-tag type="success" size="small" effect="plain">已完成</el-tag> 布局、登录、菜单路由</li>
            <li><el-tag type="success" size="small" effect="plain">已完成</el-tag> 面试记录 / 候选人考试情况 / 约面列表</li>
            <li><el-tag type="info" size="small" effect="plain">待开发</el-tag> 出题、文字面试考题、AI 考试配置</li>
            <li><el-tag type="info" size="small" effect="plain">待开发</el-tag> 接口对接与权限</li>
          </ul>
          <el-button class="todo-btn" @click="todo">查看待办</el-button>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.stat-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.stat-inner {
  display: flex;
  align-items: center;
  gap: 12px;
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 10px;
}

.stat-text {
  min-width: 0;
}

.stat-label {
  margin: 0 0 4px;
  font-size: 13px;
  color: #7d8694;
  white-space: nowrap;
}

.stat-value {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  color: var(--admin-heading);
  line-height: 1.2;
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.shortcut {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border: 1px solid var(--admin-card-border);
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
}

.shortcut:hover {
  border-color: var(--el-color-primary-light-7);
  background-color: #f7f3e9;
}

.shortcut-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  border-radius: 8px;
  color: var(--el-color-primary);
  background-color: #e9ecf0;
}

.shortcut-title {
  margin: 0 0 2px;
  font-size: 14px;
  color: var(--admin-heading);
}

.shortcut-desc {
  margin: 0;
  font-size: 12px;
  color: #8a8274;
}

.progress-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.progress-list li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 0;
  font-size: 13px;
  color: var(--admin-text);
}

.todo-btn {
  margin-top: 12px;
}
</style>