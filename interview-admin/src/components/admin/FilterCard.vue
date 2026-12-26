<script setup lang="ts">
import { Refresh, Search } from '@element-plus/icons-vue'

/**
 * 列表页筛选卡片：统一的查询 / 重置按钮，表单项由使用方通过默认插槽传入。
 * 管理端所有列表页（邀请码 / 考试配置 / 约面）共用，保证交互与间距一致。
 */
const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
}>()
</script>

<template>
  <el-card shadow="never" class="page-card">
    <el-form :inline="true" class="filter-form" @submit.prevent>
      <slot />
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="emit('search')">查询</el-button>
        <el-button :icon="Refresh" @click="emit('reset')">重置</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>