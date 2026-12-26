<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  createInviteCode,
  listExamConfigs,
  listInviteCodes,
  type ExamConfigItem,
  type InviteCodeItem,
} from '@/api/admin'

type DisplayStatus = '可用' | '已过期' | '已停用'

const loading = ref(false)
const rows = ref<InviteCodeItem[]>([])
const configs = ref<ExamConfigItem[]>([])

/** draft 存输入框，query 存「点查询后生效」的条件，避免输入即筛 */
const draft = reactive({ keyword: '', status: '' as '' | DisplayStatus })
const query = reactive({ keyword: '', status: '' as '' | DisplayStatus })
const page = ref(1)
const pageSize = ref(10)

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  voiceConfigId: null as number | null,
  maxUses: null as number | null,
  expireAt: '' as string,
  remark: '',
})

const rules: FormRules<typeof form> = {
  voiceConfigId: [{ required: true, message: '请选择面试配置', trigger: 'change' }],
}

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    const [codes, configList] = await Promise.all([listInviteCodes(), listExamConfigs()])
    rows.value = codes
    configs.value = configList
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function displayStatus(row: InviteCodeItem): DisplayStatus {
  if (row.status === 'DISABLED') return '已停用'
  if (row.expireAt && new Date(row.expireAt).getTime() < Date.now()) return '已过期'
  return '可用'
}

const filtered = computed(() =>
  rows.value.filter((row) => {
    const kw = query.keyword.trim().toUpperCase()
    const matchKw = !kw
      || row.code.toUpperCase().includes(kw)
      || row.voiceConfigName.toUpperCase().includes(kw)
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
  form.voiceConfigId = configs.value[0]?.id ?? null
  form.maxUses = null
  form.expireAt = ''
  form.remark = ''
  dialogVisible.value = true
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || !form.voiceConfigId) return

  submitting.value = true
  try {
    const created = await createInviteCode({
      voiceConfigId: form.voiceConfigId,
      maxUses: form.maxUses || null,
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

async function copyCode(code: string) {
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('邀请码已复制')
  } catch {
    ElMessage.warning(`复制失败，请手动选择：${code}`)
  }
}

function usageText(row: InviteCodeItem) {
  return row.maxUses == null ? `${row.usedCount} / 不限` : `${row.usedCount} / ${row.maxUses}`
}

function statusTagType(status: DisplayStatus): 'success' | 'danger' | 'info' {
  if (status === '可用') return 'success'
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
      <el-form-item label="邀请码/配置">
        <el-input
          v-model="draft.keyword"
          placeholder="邀请码或面试配置名称"
          clearable
          style="width: 240px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="draft.status" placeholder="全部" clearable style="width: 130px">
          <el-option label="可用" value="可用" />
          <el-option label="已过期" value="已过期" />
          <el-option label="已停用" value="已停用" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <TableCard
      title="邀请码列表"
      tip="候选人凭邀请码进入 AI 模拟面试，一个码绑定一个面试配置，可多人使用。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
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
      <el-table-column prop="voiceConfigName" label="绑定配置" min-width="200" show-overflow-tooltip />
      <el-table-column label="使用次数" width="110">
        <template #default="{ row }">{{ usageText(row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(displayStatus(row))" size="small" effect="light">
            {{ displayStatus(row) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="有效期至" width="170">
        <template #default="{ row }">{{ row.expireAt ? formatTime(row.expireAt) : '长期有效' }}</template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="copyCode(row.code)">复制</el-button>
        </template>
      </el-table-column>
    </TableCard>

    <el-dialog
      v-model="dialogVisible"
      title="生成邀请码"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="面试配置" prop="voiceConfigId">
          <el-select v-model="form.voiceConfigId" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="c in configs"
              :key="c.id"
              :label="c.configName"
              :value="c.id"
            />
          </el-select>
          <div v-if="!configs.length" class="form-tip">
            还没有面试配置，先去「AI 考试配置」创建一条
          </div>
        </el-form-item>

        <el-form-item label="最大使用次数">
          <el-input-number
            v-model="form.maxUses"
            :min="1"
            :max="9999"
            :controls="false"
            placeholder="留空表示不限"
            style="width: 160px"
          />
          <span class="form-tip inline">留空表示不限次数</span>
        </el-form-item>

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

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">生成</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.code-text {
  font-family: Consolas, 'Courier New', monospace;
  letter-spacing: 0.5px;
  color: var(--admin-heading);
}

.form-tip {
  margin-top: 6px;
  font-size: 12px;
  color: #8a8272;
}

.form-tip.inline {
  margin: 0 0 0 10px;
}
</style>