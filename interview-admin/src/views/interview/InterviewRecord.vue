<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'

interface InterviewRecord {
  id: number
  sessionId: string
  candidate: string
  direction: string
  resume: string
  mode: 'AI 语音面试' | '文字面试'
  startTime: string
  duration: string
  score: number | null
  status: '已完成' | '进行中' | '已中断'
}

const query = reactive({
  keyword: '',
  direction: '',
  status: '',
})

const page = ref(1)
const pageSize = ref(10)

const allRows: InterviewRecord[] = [
  {
    id: 1,
    sessionId: 'a3f1c9e2-7b54-4d21-9c8e-6f0a12d3b451',
    candidate: '张子豪',
    direction: 'Java 后端开发',
    resume: '张子豪_Java后端_2026.pdf',
    mode: 'AI 语音面试',
    startTime: '2026-12-26 10:02',
    duration: '24 分 18 秒',
    score: 82,
    status: '已完成',
  },
  {
    id: 2,
    sessionId: 'b7d2e4a8-1c93-4f60-8a5d-22e9c7b6410f',
    candidate: '赵一鸣',
    direction: '算法工程师',
    resume: '赵一鸣_算法_2026.pdf',
    mode: 'AI 语音面试',
    startTime: '2026-12-25 16:05',
    duration: '31 分 02 秒',
    score: 88,
    status: '已完成',
  },
  {
    id: 3,
    sessionId: 'c1e8f5b3-9a27-4d84-b6f1-5d3c8e902a76',
    candidate: '王海洋',
    direction: 'Java 后端开发',
    resume: '王海洋_后端_2026.pdf',
    mode: '文字面试',
    startTime: '2026-12-25 09:31',
    duration: '18 分 40 秒',
    score: 64,
    status: '已完成',
  },
  {
    id: 4,
    sessionId: 'd9a4c2f7-3e18-4b95-9d72-8f1b6a3c5e04',
    candidate: '周凯',
    direction: '前端开发工程师',
    resume: '周凯_前端_2026.pdf',
    mode: 'AI 语音面试',
    startTime: '2026-12-24 15:03',
    duration: '6 分 12 秒',
    score: null,
    status: '已中断',
  },
  {
    id: 5,
    sessionId: 'e5b3d1a9-6f42-4c70-a8e3-90d2f4b17c68',
    candidate: '孙佳怡',
    direction: '测试开发工程师',
    resume: '孙佳怡_测开_2026.pdf',
    mode: '文字面试',
    startTime: '2026-12-24 10:20',
    duration: '27 分 55 秒',
    score: 76,
    status: '已完成',
  },
  {
    id: 6,
    sessionId: 'f2c7a8d4-5b19-4e63-b7a2-1c4d8e3f9b50',
    candidate: '李思颖',
    direction: '前端开发工程师',
    resume: '李思颖_前端_2026.pdf',
    mode: 'AI 语音面试',
    startTime: '2026-12-23 14:10',
    duration: '21 分 33 秒',
    score: 71,
    status: '已完成',
  },
]

const filtered = computed(() =>
  allRows.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw = !kw || row.candidate.includes(kw) || row.sessionId.includes(kw)
    const matchDirection = !query.direction || row.direction === query.direction
    const matchStatus = !query.status || row.status === query.status
    return matchKw && matchDirection && matchStatus
  }),
)

const rows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

const statusType = (status: InterviewRecord['status']) => {
  if (status === '已完成') return 'success'
  if (status === '进行中') return 'primary'
  return 'info'
}

const scoreType = (score: number) => (score >= 80 ? 'success' : score >= 60 ? 'warning' : 'danger')

function onSearch() {
  page.value = 1
}

function onReset() {
  query.keyword = ''
  query.direction = ''
  query.status = ''
  page.value = 1
}

function todo(action: string) {
  ElMessage.info(`「${action}」待接入后端接口`)
}
</script>

<template>
  <div class="page">
    <el-card shadow="never" class="page-card">
      <el-form :inline="true" :model="query" class="filter-form" @submit.prevent>
        <el-form-item label="候选人/会话">
          <el-input
            v-model="query.keyword"
            placeholder="姓名或会话 ID"
            clearable
            style="width: 220px"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item label="面试方向">
          <el-select v-model="query.direction" placeholder="全部" clearable style="width: 170px">
            <el-option label="Java 后端开发" value="Java 后端开发" />
            <el-option label="前端开发工程师" value="前端开发工程师" />
            <el-option label="算法工程师" value="算法工程师" />
            <el-option label="测试开发工程师" value="测试开发工程师" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option label="已完成" value="已完成" />
            <el-option label="进行中" value="进行中" />
            <el-option label="已中断" value="已中断" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="onSearch">查询</el-button>
          <el-button :icon="Refresh" @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="page-card">
      <div class="table-toolbar">
        <span class="table-title">面试记录</span>
        <span class="card-tip">共 {{ filtered.length }} 条记录</span>
      </div>

      <el-table :data="rows" stripe border style="width: 100%">
        <el-table-column prop="sessionId" label="会话 ID" min-width="150" show-overflow-tooltip />
        <el-table-column prop="candidate" label="候选人" min-width="90" />
        <el-table-column prop="direction" label="面试方向" min-width="120" />
        <el-table-column prop="resume" label="使用简历" min-width="150" show-overflow-tooltip />
        <el-table-column prop="mode" label="面试形式" min-width="105" />
        <el-table-column prop="startTime" label="开始时间" min-width="145" />
        <el-table-column prop="duration" label="时长" min-width="105" />
        <el-table-column label="综合评分" width="85" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.score !== null" :type="scoreType(row.score)" size="small" effect="light">
              {{ row.score }}
            </el-tag>
            <span v-else class="card-tip">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="light">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="todo(`查看 ${row.candidate} 的面试详情`)">
              查看详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="filtered.length"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </el-card>
  </div>
</template>