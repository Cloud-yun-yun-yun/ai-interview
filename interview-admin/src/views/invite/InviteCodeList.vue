<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'

interface InviteCode {
  id: number
  code: string
  examName: string
  status: '未使用' | '已使用' | '已失效'
  user: string
  expireAt: string
  createTime: string
}

const query = reactive({
  keyword: '',
  status: '',
})

const page = ref(1)
const pageSize = ref(10)

const allRows: InviteCode[] = [
  {
    id: 1,
    code: 'AI26-8F2K-9Q7L',
    examName: 'Java 后端 · AI 语音面试（2026 校招）',
    status: '未使用',
    user: '-',
    expireAt: '2027-01-10 23:59',
    createTime: '2026-12-26 09:12',
  },
  {
    id: 2,
    code: 'AI26-3XW7-M4PA',
    examName: 'Java 后端 · AI 语音面试（2026 校招）',
    status: '已使用',
    user: '张子豪',
    expireAt: '2027-01-10 23:59',
    createTime: '2026-12-25 18:30',
  },
  {
    id: 3,
    code: 'AI26-QK92-7TBL',
    examName: '前端开发 · 文字面试（社招）',
    status: '已使用',
    user: '李思颖',
    expireAt: '2026-12-31 23:59',
    createTime: '2026-12-25 11:02',
  },
  {
    id: 4,
    code: 'AI26-6ND8-1VZC',
    examName: '算法工程师 · AI 语音面试（2026 校招）',
    status: '未使用',
    user: '-',
    expireAt: '2027-01-05 23:59',
    createTime: '2026-12-24 16:45',
  },
  {
    id: 5,
    code: 'AI26-PT41-8HYR',
    examName: '测试开发 · 文字面试（社招）',
    status: '已失效',
    user: '-',
    expireAt: '2026-12-20 23:59',
    createTime: '2026-12-14 10:20',
  },
]

const filtered = computed(() =>
  allRows.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw = !kw || row.code.includes(kw.toUpperCase()) || row.examName.includes(kw)
    const matchStatus = !query.status || row.status === query.status
    return matchKw && matchStatus
  }),
)

const rows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

const statusType = (status: InviteCode['status']) => {
  if (status === '未使用') return 'success'
  if (status === '已使用') return 'info'
  return 'danger'
}

function onSearch() {
  page.value = 1
}

function onReset() {
  query.keyword = ''
  query.status = ''
  page.value = 1
}

function todo(action: string) {
  ElMessage.info(`「${action}」待接入后端接口`)
}

async function copyCode(code: string) {
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('邀请码已复制')
  } catch {
    ElMessage.warning(`复制失败，请手动选择：${code}`)
  }
}

async function disableCode(row: InviteCode) {
  try {
    await ElMessageBox.confirm(`确定作废邀请码 ${row.code} 吗？`, '提示', {
      type: 'warning',
      confirmButtonText: '作废',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  ElMessage.info('作废接口待接入')
}
</script>

<template>
  <div class="page">
    <el-card shadow="never" class="page-card">
      <el-form :inline="true" :model="query" class="filter-form" @submit.prevent>
        <el-form-item label="邀请码/考试">
          <el-input
            v-model="query.keyword"
            placeholder="邀请码或考试名称"
            clearable
            style="width: 240px"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option label="未使用" value="未使用" />
            <el-option label="已使用" value="已使用" />
            <el-option label="已失效" value="已失效" />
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
        <div>
          <span class="table-title">邀请码列表</span>
          <p class="card-tip">候选人凭邀请码进入 AI 模拟面试，邀请码与考试配置绑定。</p>
        </div>
        <el-button type="primary" :icon="Plus" @click="todo('生成邀请码')">生成邀请码</el-button>
      </div>

      <el-table :data="rows" stripe border style="width: 100%">
        <el-table-column prop="code" label="邀请码" min-width="180">
          <template #default="{ row }">
            <span class="code-text">{{ row.code }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="examName" label="绑定考试" min-width="250" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="light">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="user" label="使用人" min-width="100" />
        <el-table-column prop="expireAt" label="有效期至" min-width="150" />
        <el-table-column prop="createTime" label="创建时间" min-width="150" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="copyCode(row.code)">复制</el-button>
            <el-button
              link
              type="danger"
              :disabled="row.status !== '未使用'"
              @click="disableCode(row)"
            >
              作废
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

<style scoped>
.code-text {
  font-family: Consolas, 'Courier New', monospace;
  letter-spacing: 0.5px;
  color: var(--admin-heading);
}
</style>