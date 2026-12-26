<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'

interface Appointment {
  id: number
  candidate: string
  phone: string
  position: string
  mode: 'AI 语音面试' | '文字面试'
  time: string
  interviewer: string
  status: '待确认' | '已约面' | '已完成' | '已取消'
}

const query = reactive({
  keyword: '',
  status: '',
})

const page = ref(1)
const pageSize = ref(10)

const allRows: Appointment[] = [
  {
    id: 1,
    candidate: '张子豪',
    phone: '138****2043',
    position: 'Java 后端开发',
    mode: 'AI 语音面试',
    time: '2026-12-26 10:00',
    interviewer: '刘敏',
    status: '已约面',
  },
  {
    id: 2,
    candidate: '李思颖',
    phone: '186****7781',
    position: '前端开发工程师',
    mode: 'AI 语音面试',
    time: '2026-12-26 14:30',
    interviewer: '刘敏',
    status: '待确认',
  },
  {
    id: 3,
    candidate: '王海洋',
    phone: '135****9912',
    position: 'Java 后端开发',
    mode: '文字面试',
    time: '2026-12-27 09:30',
    interviewer: '陈晨',
    status: '已约面',
  },
  {
    id: 4,
    candidate: '赵一鸣',
    phone: '159****3320',
    position: '算法工程师',
    mode: 'AI 语音面试',
    time: '2026-12-25 16:00',
    interviewer: '陈晨',
    status: '已完成',
  },
  {
    id: 5,
    candidate: '孙佳怡',
    phone: '188****4567',
    position: '测试开发工程师',
    mode: '文字面试',
    time: '2026-12-27 11:00',
    interviewer: '刘敏',
    status: '待确认',
  },
  {
    id: 6,
    candidate: '周凯',
    phone: '137****8890',
    position: '前端开发工程师',
    mode: 'AI 语音面试',
    time: '2026-12-24 15:00',
    interviewer: '陈晨',
    status: '已取消',
  },
]

const filtered = computed(() =>
  allRows.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw = !kw || row.candidate.includes(kw) || row.position.includes(kw)
    const matchStatus = !query.status || row.status === query.status
    return matchKw && matchStatus
  }),
)

const rows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

const statusType = (status: Appointment['status']) => {
  switch (status) {
    case '已约面':
      return 'primary'
    case '已完成':
      return 'success'
    case '待确认':
      return 'warning'
    default:
      return 'info'
  }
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
</script>

<template>
  <div class="page">
    <!-- 筛选 -->
    <el-card shadow="never" class="page-card">
      <el-form :inline="true" :model="query" class="filter-form" @submit.prevent>
        <el-form-item label="候选人/岗位">
          <el-input
            v-model="query.keyword"
            placeholder="请输入姓名或岗位"
            clearable
            style="width: 220px"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
            <el-option label="待确认" value="待确认" />
            <el-option label="已约面" value="已约面" />
            <el-option label="已完成" value="已完成" />
            <el-option label="已取消" value="已取消" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="onSearch">查询</el-button>
          <el-button :icon="Refresh" @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never" class="page-card">
      <div class="table-toolbar">
        <span class="table-title">约面列表</span>
        <el-button type="primary" :icon="Plus" @click="todo('新建约面')">新建约面</el-button>
      </div>

      <el-table :data="rows" stripe border style="width: 100%">
        <el-table-column prop="candidate" label="候选人" min-width="100" />
        <el-table-column prop="phone" label="手机号" min-width="120" />
        <el-table-column prop="position" label="应聘岗位" min-width="140" />
        <el-table-column prop="mode" label="面试形式" min-width="120" />
        <el-table-column prop="time" label="预约时间" min-width="150" />
        <el-table-column prop="interviewer" label="面试官" min-width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="light">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="todo(`给 ${row.candidate} 发送邀请码`)">
              发送邀请码
            </el-button>
            <el-button link type="primary" @click="todo('编辑约面')">编辑</el-button>
            <el-button link type="danger" @click="todo('取消约面')">取消</el-button>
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