<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'

interface CandidateResult {
  id: number
  candidate: string
  phone: string
  examName: string
  finished: number
  total: number
  score: number | null
  cost: string
  submitTime: string
  status: '已提交' | '进行中' | '未开始' | '已超时'
}

const query = reactive({
  keyword: '',
  examName: '',
  status: '',
})

const page = ref(1)
const pageSize = ref(10)

const allRows: CandidateResult[] = [
  {
    id: 1,
    candidate: '张子豪',
    phone: '138****2043',
    examName: 'Java 后端 · AI 语音面试（2026 校招）',
    finished: 10,
    total: 10,
    score: 82,
    cost: '24 分 18 秒',
    submitTime: '2026-12-26 10:27',
    status: '已提交',
  },
  {
    id: 2,
    candidate: '李思颖',
    phone: '186****7781',
    examName: '前端开发 · 文字面试（社招）',
    finished: 6,
    total: 10,
    score: null,
    cost: '12 分 05 秒',
    submitTime: '-',
    status: '进行中',
  },
  {
    id: 3,
    candidate: '王海洋',
    phone: '135****9912',
    examName: 'Java 后端 · 文字面试（社招）',
    finished: 10,
    total: 10,
    score: 64,
    cost: '18 分 40 秒',
    submitTime: '2026-12-25 09:50',
    status: '已提交',
  },
  {
    id: 4,
    candidate: '赵一鸣',
    phone: '159****3320',
    examName: '算法工程师 · AI 语音面试（2026 校招）',
    finished: 10,
    total: 10,
    score: 88,
    cost: '31 分 02 秒',
    submitTime: '2026-12-25 16:36',
    status: '已提交',
  },
  {
    id: 5,
    candidate: '孙佳怡',
    phone: '188****4567',
    examName: '测试开发 · 文字面试（社招）',
    finished: 10,
    total: 10,
    score: 76,
    cost: '27 分 55 秒',
    submitTime: '2026-12-24 10:48',
    status: '已提交',
  },
  {
    id: 6,
    candidate: '周凯',
    phone: '137****8890',
    examName: '前端开发 · AI 语音面试（社招）',
    finished: 3,
    total: 10,
    score: null,
    cost: '6 分 12 秒',
    submitTime: '-',
    status: '已超时',
  },
  {
    id: 7,
    candidate: '陈雨桐',
    phone: '150****6631',
    examName: 'Java 后端 · AI 语音面试（2026 校招）',
    finished: 0,
    total: 10,
    score: null,
    cost: '-',
    submitTime: '-',
    status: '未开始',
  },
]

const filtered = computed(() =>
  allRows.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw = !kw || row.candidate.includes(kw) || row.phone.includes(kw)
    const matchExam = !query.examName || row.examName === query.examName
    const matchStatus = !query.status || row.status === query.status
    return matchKw && matchExam && matchStatus
  }),
)

const rows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

const statusType = (status: CandidateResult['status']) => {
  switch (status) {
    case '已提交':
      return 'success'
    case '进行中':
      return 'primary'
    case '已超时':
      return 'danger'
    default:
      return 'info'
  }
}

const scoreType = (score: number) => (score >= 80 ? 'success' : score >= 60 ? 'warning' : 'danger')

function onSearch() {
  page.value = 1
}

function onReset() {
  query.keyword = ''
  query.examName = ''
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
        <el-form-item label="候选人">
          <el-input
            v-model="query.keyword"
            placeholder="姓名或手机号"
            clearable
            style="width: 200px"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item label="考试">
          <el-select v-model="query.examName" placeholder="全部" clearable style="width: 280px">
            <el-option
              label="Java 后端 · AI 语音面试（2026 校招）"
              value="Java 后端 · AI 语音面试（2026 校招）"
            />
            <el-option label="前端开发 · 文字面试（社招）" value="前端开发 · 文字面试（社招）" />
            <el-option label="算法工程师 · AI 语音面试（2026 校招）" value="算法工程师 · AI 语音面试（2026 校招）" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option label="未开始" value="未开始" />
            <el-option label="进行中" value="进行中" />
            <el-option label="已提交" value="已提交" />
            <el-option label="已超时" value="已超时" />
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
        <span class="table-title">候选人考试情况</span>
        <el-button @click="todo('导出考试结果')">导出结果</el-button>
      </div>

      <el-table :data="rows" stripe border style="width: 100%">
        <el-table-column prop="candidate" label="候选人" min-width="90" />
        <el-table-column prop="phone" label="手机号" min-width="110" />
        <el-table-column prop="examName" label="考试名称" min-width="230" show-overflow-tooltip />
        <el-table-column label="完成进度" width="105" align="center">
          <template #default="{ row }">
            <span>{{ row.finished }} / {{ row.total }}</span>
          </template>
        </el-table-column>
        <el-table-column label="得分" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.score !== null" :type="scoreType(row.score)" size="small" effect="light">
              {{ row.score }}
            </el-tag>
            <span v-else class="card-tip">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="cost" label="用时" min-width="100" />
        <el-table-column prop="submitTime" label="提交时间" min-width="145" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="light">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              :disabled="row.status === '未开始' || row.status === '进行中'"
              @click="todo(`查看 ${row.candidate} 的考试报告`)"
            >
              查看报告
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