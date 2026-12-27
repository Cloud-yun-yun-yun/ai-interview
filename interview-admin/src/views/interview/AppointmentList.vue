<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  cancelAppointment,
  createAppointment,
  deleteAppointment,
  listAppointments,
  listExamConfigs,
  listInviteCodes,
  sendAppointmentInvite,
  uploadCandidateResume,
  type AppointmentItem,
  type CandidateResumeVO,
  type ExamConfigItem,
  type InviteCodeItem,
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

/** draft 为输入框值，query 为点「查询」后生效的值 */
const draft = reactive({ keyword: '', status: '' as '' | Status })
const query = reactive({ keyword: '', status: '' as '' | Status })
const page = ref(1)
const pageSize = ref(10)

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  candidateName: '',
  candidatePhone: '',
  voiceConfigId: null as number | null,
  interviewTime: '' as string,
  remark: '',
})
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
const uploaded = ref<CandidateResumeVO | null>(null)
const fileInput = ref<HTMLInputElement>()

const uploadButtonText = computed(() => {
  if (uploadState.value === 'uploading') return '上传中…'
  if (uploadState.value === 'success' || uploadState.value === 'error') return '重新上传'
  return '上传简历'
})

const uploadHint = computed(() => {
  if (uploadState.value === 'uploading') return '正在解析简历…'
  if (uploadState.value === 'success') return `已上传：${uploaded.value?.name ?? ''}`
  if (uploadState.value === 'error') return '上传失败，可重试'
  return '可选，不上传就是通用面试'
})

/** 发送邀请码弹窗 */
const sendVisible = ref(false)
const sending = ref(false)
const sendTarget = ref<AppointmentItem | null>(null)
const sendCodeId = ref<number | null>(null)
const sendCode = computed(() => codes.value.find((c) => c.id === sendCodeId.value) ?? null)

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    const [appointments, configList, codeList] = await Promise.all([
      listAppointments(),
      listExamConfigs(),
      listInviteCodes(),
    ])
    rows.value = appointments
    configs.value = configList
    codes.value = codeList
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

function openDialog() {
  form.candidateName = ''
  form.candidatePhone = ''
  form.voiceConfigId = configs.value[0]?.id ?? null
  form.interviewTime = ''
  form.remark = ''
  uploaded.value = null
  uploadState.value = 'idle'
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
    uploaded.value = await uploadCandidateResume(file)
    uploadState.value = 'success'
    ElMessage.success('简历上传成功')
  } catch (e) {
    uploadState.value = 'error'
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    input.value = ''
  }
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || !form.voiceConfigId) return

  submitting.value = true
  try {
    await createAppointment({
      candidateName: form.candidateName.trim(),
      candidatePhone: form.candidatePhone.trim(),
      voiceConfigId: form.voiceConfigId,
      resumeId: uploaded.value?.id ?? null,
      interviewTime: form.interviewTime || null,
      remark: form.remark.trim(),
    })
    dialogVisible.value = false
    ElMessage.success('约面已创建')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '创建失败')
  } finally {
    submitting.value = false
  }
}

function openSend(row: AppointmentItem) {
  sendTarget.value = row
  sendCodeId.value = null
  sendVisible.value = true
}

async function confirmSend() {
  if (!sendTarget.value || !sendCodeId.value) {
    ElMessage.warning('请选择邀请码')
    return
  }
  sending.value = true
  try {
    await sendAppointmentInvite(sendTarget.value.id, sendCodeId.value)
    sendVisible.value = false
    ElMessage.success(`已发给 ${sendTarget.value.candidateName}`)
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '发送失败')
  } finally {
    sending.value = false
  }
}

async function handleCancel(row: AppointmentItem) {
  try {
    await ElMessageBox.confirm(`确定取消「${row.candidateName}」的约面吗？`, '取消约面', {
      type: 'warning',
      confirmButtonText: '取消约面',
      cancelButtonText: '再想想',
    })
  } catch {
    return
  }
  try {
    await cancelAppointment(row.id)
    ElMessage.success('已取消')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '取消失败')
  }
}

async function handleDelete(row: AppointmentItem) {
  try {
    await ElMessageBox.confirm(`删除后不可恢复，确定删除「${row.candidateName}」的约面吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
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
  <div class="page">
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
          <el-option label="已取消" value="CANCELLED" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <TableCard
      title="约面列表"
      tip="一条约面 = 一个人一次面试：简历挂在人身上，点「发送邀请码」把码临时绑到这条约面。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
      action-text="新建约面"
      :action-icon="Plus"
      empty-text="还没有约面，点右上角「新建约面」创建第一条"
      @action="openDialog"
    >
      <template #toolbar>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </template>

      <el-table-column prop="candidateName" label="候选人" width="100" show-overflow-tooltip />
      <el-table-column prop="candidatePhone" label="手机号" width="130" />
      <el-table-column prop="voiceConfigName" label="面试配置" min-width="170" show-overflow-tooltip />
      <el-table-column label="简历" width="140" show-overflow-tooltip>
        <template #default="{ row }">
          <span :class="{ muted: !row.resumeName }">{{ row.resumeName || '未上传' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="邀请码" width="160">
        <template #default="{ row }">
          <span :class="['code-text', { muted: !row.inviteCode }]">{{ row.inviteCode || '未发送' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="预约时间" width="150">
        <template #default="{ row }">{{ formatTime(row.interviewTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small" effect="light">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" width="130" show-overflow-tooltip />
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button
            link
            type="primary"
            :disabled="row.status === 'CANCELLED' || row.status === 'COMPLETED'"
            @click="openSend(row)"
          >
            发送邀请码
          </el-button>
          <el-button
            link
            type="primary"
            :disabled="row.status === 'CANCELLED' || row.status === 'COMPLETED'"
            @click="handleCancel(row)"
          >
            取消
          </el-button>
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </TableCard>

    <!-- 新建约面：简历跟人走，所以上传入口在这里 -->
    <el-dialog
      v-model="dialogVisible"
      title="新建约面"
      width="540px"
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
          <span class="upload-hint" :class="`is-${uploadState}`">{{ uploadHint }}</span>
        </el-form-item>

        <el-form-item label="预约时间">
          <el-date-picker
            v-model="form.interviewTime"
            type="datetime"
            placeholder="可留空，先建单后约时间"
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
            placeholder="可留空，例如：内推渠道 / 一面"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">创建</el-button>
      </template>
    </el-dialog>

    <!-- 发送邀请码：选一个码，配置 / 有效期 / 可用状态都从码上带出来 -->
    <el-dialog
      v-model="sendVisible"
      title="发送邀请码"
      width="500px"
      :close-on-click-modal="false"
    >
      <el-form label-width="92px">
        <el-form-item label="候选人">
          <span class="readonly-text">
            {{ sendTarget?.candidateName }} · {{ sendTarget?.candidatePhone }}
          </span>
        </el-form-item>

        <el-form-item label="邀请码">
          <el-select v-model="sendCodeId" placeholder="请选择一个可用邀请码" style="width: 100%">
            <el-option
              v-for="c in codes"
              :key="c.id"
              :label="c.code"
              :value="c.id"
              :disabled="!codeUsable(c)"
            >
              <span>{{ c.code }}</span>
              <span class="option-status" :class="{ 'is-off': !codeUsable(c) }">
                {{ codeStatusText(c) }}
              </span>
            </el-option>
          </el-select>
          <div v-if="!codes.length" class="form-tip">
            还没有邀请码，先去「邀请码管理」生成一个
          </div>
        </el-form-item>

        <el-form-item label="考试配置">
          <span class="readonly-text">{{ sendTarget?.voiceConfigName || '-' }}</span>
        </el-form-item>

        <el-form-item label="有效期至">
          <span class="readonly-text">
            {{ sendCode ? (sendCode.expireAt ? formatTime(sendCode.expireAt) : '长期有效') : '-' }}
          </span>
        </el-form-item>

        <el-form-item label="可用状态">
          <el-tag v-if="sendCode" :type="codeUsable(sendCode) ? 'success' : 'info'" size="small">
            {{ codeStatusText(sendCode) }}
          </el-tag>
          <span v-else class="readonly-text">-</span>
        </el-form-item>
      </el-form>

      <div class="send-tip">
        一个码只给一个人：发送后该码即被占用（不再是可用状态），这条约面变为「已约面」。
      </div>

      <template #footer>
        <el-button @click="sendVisible = false">取消</el-button>
        <el-button type="primary" :loading="sending" :disabled="!sendCodeId" @click="confirmSend">
          发送
        </el-button>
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

.muted {
  color: #a8a294;
}

.readonly-text {
  color: #4a453a;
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
  color: #8a8272;
}

.option-status {
  float: right;
  font-size: 12px;
  color: #2f7d5b;
}

.option-status.is-off {
  color: #a8a294;
}

.send-tip {
  font-size: 12px;
  line-height: 1.6;
  color: #8a8272;
  background: #f7f3e9;
  border-radius: 6px;
  padding: 8px 10px;
}
</style>