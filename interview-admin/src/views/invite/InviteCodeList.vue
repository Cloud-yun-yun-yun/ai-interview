<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  createInviteCode,
  listInviteCodes,
  setInviteCodeEnabled,
  type InviteCodeItem,
} from '@/api/admin'

type DisplayStatus = '可用' | '已分配' | '已过期' | '已禁用'

const loading = ref(false)
const rows = ref<InviteCodeItem[]>([])

/** draft 存输入框，query 存「点查询后生效」的条件，避免输入即筛 */
const draft = reactive({ keyword: '', status: '' as '' | DisplayStatus })
const query = reactive({ keyword: '', status: '' as '' | DisplayStatus })
const page = ref(1)
const pageSize = ref(10)

const dialogVisible = ref(false)
const submitting = ref(false)
const form = reactive({
  expireAt: '' as string,
  remark: '',
})

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    rows.value = await listInviteCodes()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

/**
 * 码没有 status 列，状态全部现算，优先级：
 * 已禁用（人工开关）> 已过期（自身有效期）> 已分配（被某条约面占用）> 可用
 */
function displayStatus(row: InviteCodeItem): DisplayStatus {
  if (!row.enabled) return '已禁用'
  if (row.expireAt && new Date(row.expireAt).getTime() < Date.now()) return '已过期'
  if (row.appointmentId != null) return '已分配'
  return '可用'
}

const filtered = computed(() =>
  rows.value.filter((row) => {
    const kw = query.keyword.trim().toUpperCase()
    const matchKw =
      !kw ||
      row.code.toUpperCase().includes(kw) ||
      (row.candidateName ?? '').toUpperCase().includes(kw)
    const matchStatus = !query.status || displayStatus(row) === query.status
    return matchKw && matchStatus
  }),
)

const pageRows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

function onSearch() {
  query.keyword = draft.keyword
  query.status = draft.status
  page.value = 1
}

function onReset() {
  draft.keyword = ''
  draft.status = ''
  query.keyword = ''
  query.status = ''
  page.value = 1
}

function openDialog() {
  form.expireAt = ''
  form.remark = ''
  dialogVisible.value = true
}

async function submit() {
  submitting.value = true
  try {
    const created = await createInviteCode({
      expireAt: form.expireAt || null,
      remark: form.remark.trim(),
    })
    dialogVisible.value = false
    ElMessage.success(`已生成：${created.code}`)
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '生成失败')
  } finally {
    submitting.value = false
  }
}

async function toggleEnabled(row: InviteCodeItem) {
  const next = !row.enabled
  const action = next ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(
      `确定${action}邀请码「${row.code}」吗？${next ? '启用后可以发给候选人。' : '禁用后该码立刻发不出去，有效期与分配记录会保留。'}`,
      `${action}确认`,
      { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await setInviteCodeEnabled(row.id, next)
    ElMessage.success(`已${action}`)
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : `${action}失败`)
  }
}

async function copyCode(code: string) {
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('邀请码已复制')
  } catch {
    ElMessage.warning(`复制失败，请手动选择：${code}`)
  }
}

function statusTagType(status: DisplayStatus): 'success' | 'danger' | 'warning' | 'info' {
  if (status === '可用') return 'success'
  if (status === '已分配') return 'warning'
  if (status === '已过期') return 'danger'
  return 'info'
}

/** 后端返回 ISO 字符串，展示成 2026-12-26 23:20:07 */
function formatTime(value?: string | null) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 19)
}
</script>

<template>
  <div class="page">
    <FilterCard @search="onSearch" @reset="onReset">
      <el-form-item label="邀请码/候选人">
        <el-input
          v-model="draft.keyword"
          placeholder="邀请码或被分配的候选人"
          clearable
          style="width: 240px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="draft.status" placeholder="全部" clearable style="width: 130px">
          <el-option label="可用" value="可用" />
          <el-option label="已分配" value="已分配" />
          <el-option label="已过期" value="已过期" />
          <el-option label="已禁用" value="已禁用" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <TableCard
      title="邀请码列表"
      tip="一码一人：码只带自己的有效期，发给某条约面后即被占用；考什么（配置、简历）都在约面上。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
      fill
      action-text="生成邀请码"
      :action-icon="Plus"
      empty-text="还没有邀请码，点右上角「生成邀请码」创建第一个"
      @action="openDialog"
    >
      <template #toolbar>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </template>

      <el-table-column label="邀请码" width="180">
        <template #default="{ row }">
          <span class="code-text">{{ row.code }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(displayStatus(row))" size="small" effect="light">
            {{ displayStatus(row) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="分配给" min-width="130" show-overflow-tooltip>
        <template #default="{ row }">
          <span :class="{ muted: !row.candidateName }">{{ row.candidateName || '未分配' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="有效期至" width="170">
        <template #default="{ row }">{{ row.expireAt ? formatTime(row.expireAt) : '长期有效' }}</template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="copyCode(row.code)">复制</el-button>
          <el-button
            link
            :type="row.enabled ? 'danger' : 'success'"
            @click="toggleEnabled(row)"
          >
            {{ row.enabled ? '禁用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </TableCard>

    <el-dialog
      v-model="dialogVisible"
      title="生成邀请码"
      width="460px"
      :close-on-click-modal="false"
    >
      <el-form :model="form" label-width="88px">
        <el-form-item label="有效期至">
          <el-date-picker
            v-model="form.expireAt"
            type="datetime"
            placeholder="留空表示长期有效"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="可留空，例如：2026 校招第一批"
          />
        </el-form-item>
      </el-form>

      <div class="form-tip">
        码不绑人、不绑配置：发给候选人时在「预约面试」里占用，占用后不再可用。
      </div>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">生成</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* 一屏放下：筛选区固定，表格卡片撑满剩余高度，表体内部滚动 */
.page {
  height: 100%;
  min-height: 0;
}

.code-text {
  font-family: Consolas, 'Courier New', monospace;
  letter-spacing: 0.5px;
  color: var(--admin-heading);
}

.muted {
  color: #a8a294;
}

.form-tip {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: #8a8272;
  background: #f7f3e9;
  border-radius: 6px;
  padding: 8px 10px;
}
</style>