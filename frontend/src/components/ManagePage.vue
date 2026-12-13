<script setup lang="ts">
/**
 * 通用管理页：统一「标题栏 + 数据表格」外壳，供知识库管理 / 简历管理 / 面试记录复用。
 * 表格列由父组件通过 #columns slot 自定义（放 el-table-column），
 * 头部按钮文案通过 actionText 配置，点击事件通过 @action 抛出。
 */
import { ArrowRight } from '@element-plus/icons-vue'

const props = withDefaults(defineProps<{
  title: string
  subtitle: string
  actionText: string
  icon?: any
  data: any[]
  loading?: boolean
  emptyText?: string
}>(), {
  icon: null,
  loading: false,
  emptyText: '暂无数据'
})

const emit = defineEmits<{
  (e: 'action'): void
}>()
</script>

<template>
  <div class="manage-page">
    <div class="manage-header">
      <div class="header-left">
        <div class="title">
          <el-icon style="color: #626aef;"><component :is="props.icon" v-if="props.icon" /></el-icon>
          <span>{{ props.title }}</span>
        </div>
        <div class="sub-title">{{ props.subtitle }}</div>
      </div>
      <div class="header-right">
        <el-button
            color="#626aef"
            style="height: 40px; border-radius: 15px;"
            @click="emit('action')"
        >
          {{ props.actionText }}<el-icon class="el-icon--right"><ArrowRight /></el-icon>
        </el-button>
      </div>
    </div>

    <div class="manage-content">
      <el-table
          class="manage-table"
          :data="props.data"
          v-loading="props.loading"
          style="width: 100%; border-radius: 20px;"
          :empty-text="props.emptyText"
      >
        <slot name="columns" />
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.manage-header {
  font-size: 20px;
  font-weight: bold;
  margin-bottom: 20px;
  display: flex;
  padding: 20px;
  justify-content: space-between;
  background-color: #ffffff;
  border-radius: 20px;
}
.header-left {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.header-right {
  display: flex;
  align-items: center;
}
.title {
  font-size: 24px;
  color: #333;
  font-weight: bold;
  line-height: 1.8;
  display: flex;
  align-items: center;
  gap: 6px;
}
.sub-title {
  color: #909399;
  font-size: 14px;
}
.manage-table {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}
:deep(.manage-table th.el-table__cell) {
  color: #333;
  font-weight: 600;
  background-color: #ffffff;
}
:deep(.manage-table .el-table__body td.el-table__cell) {
  height: 60px;
  color: #606266;
  font-size: 14px;
}
</style>
