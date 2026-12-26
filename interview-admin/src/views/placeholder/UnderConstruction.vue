<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const title = computed(() => (route.meta.title as string) ?? '页面')
const desc = computed(() => (route.meta.desc as string) ?? '该页面暂未开发，先保留菜单与路由。')
</script>

<template>
  <div class="page">
    <el-card shadow="never" class="page-card">
      <div class="under-construction">
        <div class="uc-icon">
          <el-icon :size="26"><Tools /></el-icon>
        </div>
        <h2 class="uc-title">{{ title }}</h2>
        <p class="uc-desc">{{ desc }}</p>
        <el-button class="uc-btn" @click="router.push('/dashboard')">返回工作台</el-button>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.under-construction {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 72px 24px 80px;
  text-align: center;
}

.uc-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  margin-bottom: 18px;
  border-radius: 14px;
  color: var(--el-color-primary);
  background-color: #e9ecf0;
}

.uc-title {
  margin: 0 0 10px;
  font-size: 17px;
  font-weight: 600;
  color: var(--admin-heading);
}

.uc-desc {
  max-width: 520px;
  margin: 0 0 22px;
  font-size: 13px;
  line-height: 1.9;
  color: #8a8274;
}

.uc-btn {
  min-width: 110px;
}
</style>