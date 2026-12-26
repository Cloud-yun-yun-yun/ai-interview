<script setup lang="ts">
import type { Component } from 'vue'

/**
 * 列表页表格卡片：统一「标题 + 说明 + 右上主操作」工具栏、表格空态与分页。
 * 列定义用默认插槽传入 el-table-column，额外按钮用 #toolbar 插槽。
 */
withDefaults(
  defineProps<{
    title: string
    tip?: string
    rows: unknown[]
    total: number
    page: number
    pageSize: number
    loading?: boolean
    /** 右上主操作按钮文案，不传则不显示 */
    actionText?: string
    actionIcon?: Component
    emptyText?: string
  }>(),
  { loading: false, tip: '', actionText: '', emptyText: '暂无数据' },
)

const emit = defineEmits<{
  (e: 'action'): void
  (e: 'update:page', value: number): void
  (e: 'update:pageSize', value: number): void
}>()
</script>

<template>
  <el-card shadow="never" class="page-card">
    <div class="table-toolbar">
      <span class="table-title">{{ title }}</span>
      <div class="toolbar-actions">
        <slot name="toolbar" />
        <el-button
          v-if="actionText"
          type="primary"
          :icon="actionIcon"
          @click="emit('action')"
        >
          {{ actionText }}
        </el-button>
      </div>
    </div>
    <p v-if="tip" class="card-tip table-tip">{{ tip }}</p>

    <el-table v-loading="loading" :data="rows" stripe style="width: 100%">
      <slot />
      <template #empty>
        <slot name="empty">
          <div class="empty-text">{{ emptyText }}</div>
        </slot>
      </template>
    </el-table>

    <div class="pager">
      <el-pagination
        :current-page="page"
        :page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        background
        @update:current-page="emit('update:page', $event)"
        @update:page-size="emit('update:pageSize', $event)"
      />
    </div>
  </el-card>
</template>

<style scoped>
.table-toolbar {
  margin-bottom: 4px;
}

.table-tip {
  margin: 0 0 14px;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.empty-text {
  padding: 28px 0;
  color: #8a8272;
  font-size: 13px;
}
</style>