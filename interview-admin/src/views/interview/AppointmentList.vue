<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  createAppointment,
  deleteAppointment,
  listAppointments,
  listExamConfigs,
  listInviteCodes,
  listModelConfigs,
  updateAppointment,
  uploadCandidateResume,
  type AppointmentItem,
  type ExamConfigItem,
  type InviteCodeItem,
  type ModelConfigOption,
} from '@/api/admin'

type Status = AppointmentItem['status']

const STATUS_TEXT: Record<Status, string> = {
  PENDING: '待发码',
  CONFIRMED: '已约面',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
}

const loading = ref(false)
const rows = ref<AppointmentItem[]>([])
const configs = ref<ExamConfigItem[]>([])
const codes = ref<InviteCodeItem[]>([])
const models = ref<ModelConfigOption[]>([])
const router = useRouter()

/**
 * 约面前置条件：全局模型必须已配置好（存在启用的默认模型），否则面试跑不起来，禁止约面。
 * 后端 AppointmentService 也会做同样校验兜底，这里提前拦截并给出去配置的入口。
 */
const modelReady = computed(() => models.value.some((m) => m.isDefault))
const modelTip = computed(() => {
  if (modelReady.value) return ''
  return models.value.length
    ? '尚未设置默认全局模型：请先到「API Key 配置」将已启用的模型设为默认，否则不能新建约面。'
    : '全局模型尚未配置：请先到「API Key 配置」完成阿里云百炼模型配置，否则不能新建约面。'
})

function blockIfModelNotReady() {
  if (modelReady.value) return false
  ElMessage.warning('全局模型尚未配置，请先前往「API Key 配置」完成配置后再约面')
  return true
}

/** draft 为输入框值，query 为点「查询」后生效的值 */
const draft = reactive({ keyword: '', status: '' as '' | Status })
const query = reactive({ keyword: '', status: '' as '' | Status })
const page = ref(1)
const pageSize = ref(10)

const dialogVisible = ref(false)
const submitting = ref(false)
/** null = 新建，有值 = 编辑这条 */
const editingId = ref<number | null>(null)
const dialogTitle = computed(() => (editingId.value ? '编辑约面' : '新建约面'))
const formRef = ref<FormInstance>()

const form = reactive({
  candidateName: '',
  candidatePhone: '',
  voiceConfigId: null as number | null,
  resumeId: null as number | null,
  resumeName: '',
  /** 约面时间拆成「日期 + 小时」，只让选到小时，且不能挑过去 */
  interviewDate: '' as string,
  interviewHour: '' as string,
  remark: '',
  inviteCodeId: null as number | null,
})

const HOURS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0'))

function todayStr() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 只能选今天及以后 */
function disabledDate(date: Date) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date.getTime() < today.getTime()
}

/** 选的是今天时，过去的小时置灰不可选 */
function hourDisabled(hour: string) {
  if (form.interviewDate !== todayStr()) return false
  return Number(hour) < new Date().getHours()
}

const rules: FormRules<typeof form> = {
  candidateName: [{ required: true, message: '请填写候选人姓名', trigger: 'blur' }],
  candidatePhone: [
    { required: true, message: '请填写手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请填写 11 位手机号', trigger: 'blur' },
  ],
  voiceConfigId: [{ required: true, message: '请选择面试配置', trigger: 'change' }],
}

/** 简历是个人数据，挂在约面上：先调上传接口拿 id，再随表单一起提交 */
const uploadState = ref<'idle' | 'uploading' | 'success' | 'error'>('idle')
const fileInput = ref<HTMLInputElement>()

const uploadButtonText = computed(() => {
  if (uploadState.value === 'uploading') return '上传中…'
  if (form.resumeId) return '重新上传'
  return '上传简历'
})

const uploadHint = computed(() => {
  if (uploadState.value === 'uploading') return '正在解析简历…'
  if (form.resumeId) return `已上传：${form.resumeName || '简历'}`
  if (uploadState.value === 'error') return '上传失败，可重试'
  return '可选，不上传就是通用面试'
})

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    const [appointments, configList, codeList, modelList] = await Promise.all([
      listAppointments(),
      listExamConfigs(),
      listInviteCodes(),
      listModelConfigs().catch(() => [] as ModelConfigOption[]),
    ])
    rows.value = appointments
    configs.value = configList
    codes.value = codeList
    models.value = modelList
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

/** 一码一人：可用 = 未禁用 + 未过期 + 还没被占用 */
function codeUsable(code: InviteCodeItem) {
  if (!code.enabled) return false
  if (code.expireAt && new Date(code.expireAt).getTime() < Date.now()) return false
  if (code.appointmentId != null) return false
  return true
}

function codeStatusText(code: InviteCodeItem) {
  if (!code.enabled) return '已禁用'
  if (code.expireAt && new Date(code.expireAt).getTime() < Date.now()) return '已过期'
  if (code.appointmentId != null) return '已分配'
  return '可用'
}

/** 可选码：可用码 + 当前这条已绑定的码（换码时能看见它有谁的） */
const inviteOptions = computed(() =>
  codes.value.filter((c) => codeUsable(c) || c.id === form.inviteCodeId),
)

const pickedCode = computed(() => codes.value.find((c) => c.id === form.inviteCodeId) ?? null)

const filtered = computed(() =>
  rows.value.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw =
      !kw ||
      row.candidateName.includes(kw) ||
      row.candidatePhone.includes(kw) ||
      row.voiceConfigName.includes(kw)
    const matchStatus = !query.status || row.status === query.status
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

function resetForm() {
  form.candidateName = ''
  form.candidatePhone = ''
  form.voiceConfigId = configs.value[0]?.id ?? null
  form.resumeId = null
  form.resumeName = ''
  form.interviewDate = ''
  form.interviewHour = ''
  form.remark = ''
  form.inviteCodeId = null
  uploadState.value = 'idle'
}

function openCreate() {
  if (blockIfModelNotReady()) return
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

/** 编辑：时间、姓名、配置、简历、备注都能改，顺手发码 */
function openEdit(row: AppointmentItem) {
  if (blockIfModelNotReady()) return
  editingId.value = row.id
  form.candidateName = row.candidateName
  form.candidatePhone = row.candidatePhone
  form.voiceConfigId = row.voiceConfigId
  form.resumeId = row.resumeId
  form.resumeName = row.resumeName ?? ''
  form.interviewDate = row.interviewTime ? row.interviewTime.slice(0, 10) : ''
  form.interviewHour = row.interviewTime ? row.interviewTime.slice(11, 13) : ''
  form.remark = row.remark ?? ''
  form.inviteCodeId = row.inviteCodeId
  uploadState.value = row.resumeId ? 'success' : 'idle'
  dialogVisible.value = true
}

function pickFile() {
  fileInput.value?.click()
}

async function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  uploadState.value = 'uploading'
  try {
    const resume = await uploadCandidateResume(file)
    form.resumeId = resume.id
    form.resumeName = resume.name
    uploadState.value = 'success'
    ElMessage.success('简历上传成功')
  } catch (e) {
    uploadState.value = 'error'
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    input.value = ''
  }
}

function clearResume() {
  form.resumeId = null
  form.resumeName = ''
  uploadState.value = 'idle'
}

async function submit() {
  if (!formRef.value) return
  if (blockIfModelNotReady()) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || !form.voiceConfigId) return

  // 日期和小时要么都填，要么都不填（都不填 = 先建单后约时间）
  if ((form.interviewDate && !form.interviewHour) || (!form.interviewDate && form.interviewHour)) {
    ElMessage.warning('预约时间要选完整的「日期 + 小时」')
    return
  }
  if (form.interviewDate && form.interviewHour) {
    const now = new Date()
    const picked = new Date(`${form.interviewDate}T${form.interviewHour}:00:00`)
    const currentHour = new Date(now.getFullYear(), now.getMonth(), now.getDate(), now.getHours())
    if (picked.getTime() < currentHour.getTime()) {
      ElMessage.warning('预约时间不能早于当前时间')
      return
    }
  }

  const payload = {
    candidateName: form.candidateName.trim(),
    candidatePhone: form.candidatePhone.trim(),
    voiceConfigId: form.voiceConfigId,
    resumeId: form.resumeId,
    interviewTime: form.interviewDate && form.interviewHour
      ? `${form.interviewDate}T${form.interviewHour}:00:00`
      : null,
    remark: form.remark.trim(),
    inviteCodeId: form.inviteCodeId,
  }

  submitting.value = true
  try {
    if (editingId.value) {
      await updateAppointment(editingId.value, payload)
      ElMessage.success('已保存')
    } else {
      const id = await createAppointment(payload)
      // 新建时顺手选了码，就再走一次编辑把码签上（一码一人）
      if (payload.inviteCodeId) await updateAppointment(id, payload)
      ElMessage.success('约面已创建')
    }
    dialogVisible.value = false
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: AppointmentItem) {
  try {
    await ElMessageBox.confirm(
      `删除后不可恢复，已发的邀请码会回到可用池。确定删除「${row.candidateName}」的约面吗？`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await deleteAppointment(row.id)
    ElMessage.success('已删除')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

const statusText = (status: Status) => STATUS_TEXT[status] ?? status

const statusType = (status: Status) => {
  switch (status) {
    case 'CONFIRMED':
      return 'primary'
    case 'COMPLETED':
      return 'success'
    case 'PENDING':
      return 'warning'
    default:
      return 'info'
  }
}

/** 后端返回 ISO 字符串，展示成 2026-12-26 23:20 */
function formatTime(value?: string | null) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}
</script>

<template>
  <div class="page appointment-page">
    <FilterCard @search="onSearch" @reset="onReset">
      <el-form-item label="候选人/配置">
        <el-input
          v-model="draft.keyword"
          placeholder="姓名、手机号或面试配置"
          clearable
          style="width: 240px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="draft.status" placeholder="全部" clearable style="width: 140px">
          <el-option label="待发码" value="PENDING" />
          <el-option label="已约面" value="CONFIRMED" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <!-- 全局模型未配置：提示并给出去配置的入口，新建 / 编辑约面按钮同时置灰 -->
    <div v-if="!modelReady" class="model-alert">
      <el-alert type="warning" :closable="false" show-icon :title="modelTip" />
      <el-button type="primary" link @click="router.push('/ai/api-key')">前往 API Key 配置</el-button>
    </div>

    <TableCard
      title="约面列表"
      tip="一条约面 = 一个人一次面试；点「编辑」能改时间和简历，也能顺手把邀请码发给这个人。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
      fill
      action-text="新建约面"
      :action-icon="Plus"
      :action-disabled="!modelReady"
      empty-text="还没有约面，点右上角「新建约面」创建第一条"
      @action="openCreate"
    >
      <template #toolbar>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </template>

      <el-table-column prop="candidateName" label="候选人" min-width="100" show-overflow-tooltip />
      <el-table-column prop="candidatePhone" label="手机号" width="120" />
      <el-table-column prop="voiceConfigName" label="面试配置" min-width="160" show-overflow-tooltip />
      <el-table-column label="简历" min-width="120" show-overflow-tooltip>
        <template #default="{ row }">
          <span :class="{ muted: !row.resumeName }">{{ row.resumeName || '未上传' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="邀请码" width="150">
        <template #default="{ row }">
          <span :class="['code-text', { muted: !row.inviteCode }]">{{ row.inviteCode || '未发送' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="预约时间" width="145">
        <template #default="{ row }">{{ formatTime(row.interviewTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small" effect="light">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="100" show-overflow-tooltip />
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </TableCard>

    <!-- 新建 / 编辑同一个弹窗：编辑里能改时间、姓名、简历，也能发邀请码 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="候选人" prop="candidateName">
          <el-input v-model="form.candidateName" maxlength="50" placeholder="请输入姓名" />
        </el-form-item>

        <el-form-item label="手机号" prop="candidatePhone">
          <el-input v-model="form.candidatePhone" maxlength="11" placeholder="11 位手机号，兑换时用来认人" />
        </el-form-item>

        <el-form-item label="面试配置" prop="voiceConfigId">
          <el-select v-model="form.voiceConfigId" placeholder="请选择" style="width: 100%">
            <el-option v-for="c in configs" :key="c.id" :label="c.configName" :value="c.id" />
          </el-select>
          <div v-if="!configs.length" class="form-tip">
            还没有面试配置，先去「AI 考试配置」创建一条
          </div>
        </el-form-item>

        <el-form-item label="候选人简历">
          <input
            ref="fileInput"
            type="file"
            class="hidden-file"
            accept=".pdf,.doc,.docx,.md,.markdown,.txt,.html,.htm"
            @change="onFileChange"
          />
          <el-button size="small" :loading="uploadState === 'uploading'" @click="pickFile">
            {{ uploadButtonText }}
          </el-button>
          <span v-if="form.resumeId" class="upload-hint is-success">{{ uploadHint }}</span>
          <span v-else class="upload-hint" :class="`is-${uploadState}`">{{ uploadHint }}</span>
          <el-button v-if="form.resumeId" link type="danger" size="small" @click="clearResume">
            清除
          </el-button>
        </el-form-item>

        <el-form-item label="预约时间">
          <div class="time-row">
            <el-date-picker
              v-model="form.interviewDate"
              type="date"
              placeholder="选日期"
              value-format="YYYY-MM-DD"
              :disabled-date="disabledDate"
              :clearable="false"
              style="flex: 1"
            />
            <el-select
              v-model="form.interviewHour"
              placeholder="时"
              clearable
              style="width: 108px"
            >
              <el-option
                v-for="h in HOURS"
                :key="h"
                :label="`${h}:00`"
                :value="h"
                :disabled="hourDisabled(h)"
              />
            </el-select>
          </div>
          <div class="form-tip">只精确到小时；今天只开放当前小时及以后，过去的日期不可选。</div>
        </el-form-item>

        <el-form-item label="邀请码">
          <el-select v-model="form.inviteCodeId" placeholder="可留空，先建单后发码" clearable style="width: 100%">
            <el-option
              v-for="c in inviteOptions"
              :key="c.id"
              :label="c.code"
              :value="c.id"
              :disabled="!codeUsable(c) && c.id !== form.inviteCodeId"
            >
              <span>{{ c.code }}</span>
              <span class="option-status" :class="{ 'is-off': !codeUsable(c) }">
                {{ codeStatusText(c) }}
              </span>
            </el-option>
          </el-select>
          <div class="form-tip">
            <template v-if="pickedCode">
              有效期：{{ pickedCode.expireAt ? formatTime(pickedCode.expireAt) : '长期有效' }}；保存后这个码就签给当前候选人，别人用不了。
            </template>
            <template v-else>
              可留空；选了码点保存即发送，那条约面会变成「已约面」。
            </template>
          </div>
          <div v-if="!codes.length" class="form-tip">还没有邀请码，先去「邀请码管理」生成一个</div>
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="可留空，例如：内推渠道 / 一面"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">
          {{ editingId ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* 一屏放下：筛选区固定，表格卡片吃掉剩余高度，表格内部滚动 */
.appointment-page {
  height: 100%;
  min-height: 0;
}

.model-alert {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.model-alert :deep(.el-alert) {
  flex: 1;
  min-width: 0;
}

.code-text {
  font-family: Consolas, 'Courier New', monospace;
  letter-spacing: 0.5px;
  color: var(--admin-heading);
}

.muted {
  color: #a8a294;
}

.hidden-file {
  display: none;
}

.upload-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #8a8272;
}

.upload-hint.is-success {
  color: #2f7d5b;
}

.upload-hint.is-error {
  color: #b4483c;
}

.form-tip {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  color: #8a8272;
}

.time-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.option-status {
  float: right;
  font-size: 12px;
  color: #2f7d5b;
}

.option-status.is-off {
  color: #a8a294;
}
</style>