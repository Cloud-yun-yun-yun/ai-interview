<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  createExamConfig,
  deleteExamConfig,
  listExamConfigs,
  listModelConfigs,
  uploadCandidateResume,
  type CandidateResumeVO,
  type ExamConfigItem,
  type ModelConfigOption,
} from '@/api/admin'

const DIRECTIONS = [
  { label: '前端开发工程师', value: 'frontend' },
  { label: '后端开发工程师', value: 'backend' },
  { label: '全栈工程师', value: 'fullstack' },
]

const VOICES = [
  { label: '甜甜 Tina', value: 'Tina' },
  { label: '茜茜 Cici', value: 'Cici' },
  { label: 'Ryan', value: 'Ryan' },
  { label: 'Katerina', value: 'Katerina' },
]

const DURATIONS = [15, 20, 30, 45]

/** 下拉里的 0 表示不指定，提交时转成 null，走后端默认模型配置 */
const DEFAULT_MODEL_OPTION: ModelConfigOption = { id: 0, label: '默认配置', isDefault: true }

const loading = ref(false)
const rows = ref<ExamConfigItem[]>([])
const modelOptions = ref<ModelConfigOption[]>([])

/** draft 为输入框值，query 为点「查询」后生效的值 */
const draft = reactive({ keyword: '', directionId: '' })
const query = reactive({ keyword: '', directionId: '' })
const page = ref(1)
const pageSize = ref(10)

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  directionId: 'backend',
  voice: 'Tina',
  durationMinutes: 30,
  modelConfigId: 0,
  remark: '',
})

const rules: FormRules<typeof form> = {
  directionId: [{ required: true, message: '请选择面试方向', trigger: 'change' }],
  voice: [{ required: true, message: '请选择音色', trigger: 'change' }],
  durationMinutes: [{ required: true, message: '请选择时长', trigger: 'change' }],
}

/** 简历上传是独立接口，状态只影响按钮文案，不阻塞表单提交 */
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
  return '可选，不上传也能创建配置'
})

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    const [configs, models] = await Promise.all([listExamConfigs(), listModelConfigs()])
    rows.value = configs
    modelOptions.value = [DEFAULT_MODEL_OPTION, ...models]
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

const filtered = computed(() =>
  rows.value.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw = !kw
      || row.configName.includes(kw)
      || (row.remark ?? '').includes(kw)
    const matchDirection = !query.directionId || row.directionId === query.directionId
    return matchKw && matchDirection
  }),
)

const pageRows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

function onSearch() {
  query.keyword = draft.keyword
  query.directionId = draft.directionId
  page.value = 1
}

function onReset() {
  draft.keyword = ''
  draft.directionId = ''
  query.keyword = ''
  query.directionId = ''
  page.value = 1
}

function openDialog() {
  form.directionId = 'backend'
  form.voice = 'Tina'
  form.durationMinutes = 30
  form.modelConfigId = 0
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
  if (!valid) return

  submitting.value = true
  try {
    await createExamConfig({
      directionId: form.directionId,
      voice: form.voice,
      durationMinutes: form.durationMinutes,
      modelConfigId: form.modelConfigId || null,
      remark: form.remark.trim(),
    })
    ElMessage.success('配置已创建')
    dialogVisible.value = false
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '创建失败')
  } finally {
    submitting.value = false
  }
}

/** 后端返回 ISO 字符串（2026-12-26T23:20:07.812588），展示成 2026-12-26 23:20:07 */
function formatTime(value?: string | null) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 19)
}

async function handleDelete(row: ExamConfigItem) {
  try {
    await ElMessageBox.confirm(`确定删除配置「${row.configName}」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await deleteExamConfig(row.id)
    ElMessage.success('已删除')
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}
</script>

<template>
  <div class="page">
    <FilterCard @search="onSearch" @reset="onReset">
      <el-form-item label="配置名称">
        <el-input
          v-model="draft.keyword"
          placeholder="配置名称或备注"
          clearable
          style="width: 220px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="面试方向">
        <el-select v-model="draft.directionId" placeholder="全部" clearable style="width: 170px">
          <el-option v-for="d in DIRECTIONS" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <TableCard
      title="面试配置"
      tip="一套配置 = 面试方向 + 音色 + 时长 + 模型；邀请码绑定配置后，候选人按配置创建考试会话。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
      action-text="新增配置"
      :action-icon="Plus"
      empty-text="还没有面试配置，点右上角「新增配置」创建第一条"
      @action="openDialog"
    >
      <template #toolbar>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </template>

      <el-table-column prop="configName" label="配置名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="directionName" label="面试方向" width="130" />
      <el-table-column prop="voice" label="音色" width="100" />
      <el-table-column label="时长" width="90">
        <template #default="{ row }">{{ row.durationMinutes }} 分钟</template>
      </el-table-column>
      <el-table-column prop="modelConfigLabel" label="模型配置" width="140" />
      <el-table-column prop="remark" label="备注" width="150" show-overflow-tooltip />
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="80" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </TableCard>

    <el-dialog
      v-model="dialogVisible"
      title="新增面试配置"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="面试方向" prop="directionId">
          <el-select v-model="form.directionId" style="width: 100%">
            <el-option v-for="d in DIRECTIONS" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="音色" prop="voice">
          <el-select v-model="form.voice" style="width: 100%">
            <el-option v-for="v in VOICES" :key="v.value" :label="v.label" :value="v.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="时长" prop="durationMinutes">
          <el-select v-model="form.durationMinutes" style="width: 100%">
            <el-option v-for="d in DURATIONS" :key="d" :label="`${d} 分钟`" :value="d" />
          </el-select>
        </el-form-item>

        <el-form-item label="模型配置">
          <el-select v-model="form.modelConfigId" style="width: 100%">
            <el-option v-for="m in modelOptions" :key="m.id" :label="m.label" :value="m.id" />
          </el-select>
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
        <el-button type="primary" :loading="submitting" @click="submit">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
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
</style>