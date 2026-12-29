<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import FilterCard from '@/components/admin/FilterCard.vue'
import TableCard from '@/components/admin/TableCard.vue'
import {
  deleteInterviewRecord,
  getInterviewRecordRecording,
  listInterviewRecords,
  type InterviewRecordItem,
  type InterviewRecordRecording,
} from '@/api/admin'

type Status = InterviewRecordItem['sessionStatus']
type VideoStatus = InterviewRecordItem['videoStatus']

const STATUS_TEXT: Record<Status, string> = {
  CREATED: '待开始',
  IN_PROGRESS: '进行中',
  FINISHED: '已完成',
  ABORTED: '已中断',
}

const VIDEO_TEXT: Record<VideoStatus, string> = {
  NONE: '未录制',
  UPLOADING: '上传中',
  READY: '可播放',
  FAILED: '上传失败',
}

const loading = ref(false)
const rows = ref<InterviewRecordItem[]>([])

/** draft 存输入框，query 存「点查询后生效」的条件 */
const draft = reactive({ keyword: '', direction: '', status: '' as '' | Status })
const query = reactive({ keyword: '', direction: '', status: '' as '' | Status })
const page = ref(1)
const pageSize = ref(10)

const detailVisible = ref(false)
const current = ref<InterviewRecordItem | null>(null)

/** 录像播放：打开详情时按需向后端换取 MinIO 预签名地址 */
const videoUrl = ref('')
const videoMeta = ref<InterviewRecordRecording | null>(null)
const videoLoading = ref(false)
const videoError = ref('')

onMounted(() => {
  void loadAll()
})

async function loadAll() {
  loading.value = true
  try {
    rows.value = await listInterviewRecords()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

/** 方向选项从数据里取，避免和配置里的方向名写死两份 */
const directionOptions = computed(() => {
  const set = new Set<string>()
  rows.value.forEach((r) => {
    if (r.directionName) set.add(r.directionName)
  })
  return [...set]
})

const filtered = computed(() =>
  rows.value.filter((row) => {
    const kw = query.keyword.trim()
    const matchKw =
      !kw ||
      row.candidateName.includes(kw) ||
      row.candidatePhone.includes(kw) ||
      row.sessionId.toLowerCase().includes(kw.toLowerCase())
    const matchDirection = !query.direction || row.directionName === query.direction
    const matchStatus = !query.status || row.sessionStatus === query.status
    return matchKw && matchDirection && matchStatus
  }),
)

const pageRows = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

function onSearch() {
  query.keyword = draft.keyword
  query.direction = draft.direction
  query.status = draft.status
  page.value = 1
}

function onReset() {
  draft.keyword = ''
  draft.direction = ''
  draft.status = ''
  query.keyword = ''
  query.direction = ''
  query.status = ''
  page.value = 1
}

function openDetail(row: InterviewRecordItem) {
  current.value = row
  detailVisible.value = true
  videoUrl.value = ''
  videoMeta.value = null
  videoError.value = ''
  videoLoading.value = false
  if (row.videoStatus === 'READY') {
    void loadVideo(row.sessionId)
  }
}

async function loadVideo(sessionId = current.value?.sessionId) {
  if (!sessionId) return
  videoLoading.value = true
  videoError.value = ''
  videoUrl.value = ''
  videoMeta.value = null
  try {
    const info = await getInterviewRecordRecording(sessionId)
    if (current.value?.sessionId !== sessionId) return
    videoUrl.value = info.url
    videoMeta.value = info
  } catch (e) {
    if (current.value?.sessionId === sessionId) {
      videoError.value = e instanceof Error ? e.message : '获取录像地址失败'
    }
  } finally {
    if (current.value?.sessionId === sessionId) {
      videoLoading.value = false
    }
  }
}

function videoText(status?: string | null) {
  return VIDEO_TEXT[(status || 'NONE') as VideoStatus] ?? '未录制'
}

function videoTagType(status?: string | null): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'READY') return 'success'
  if (status === 'UPLOADING') return 'warning'
  if (status === 'FAILED') return 'danger'
  return 'info'
}

function videoHint(status?: string | null) {
  if (status === 'UPLOADING') return '录像正在上传，请稍后刷新查看'
  if (status === 'FAILED') return '录像上传失败，未归档到对象存储，请查看后端日志'
  return '本场未录制录像（考生点击「开始面试」后才会开始录制）'
}

/** 文件大小：字节 → KB / MB */
function formatSize(bytes?: number | null) {
  if (bytes == null) return '-'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

async function removeRecord(row: InterviewRecordItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除「${row.candidateName}」的面试记录吗？本场录像、对话记忆将一并删除且不可恢复（约面记录保留）。`,
      '删除面试记录',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  try {
    await deleteInterviewRecord(row.sessionId)
    ElMessage.success('面试记录已删除')
    if (current.value?.sessionId === row.sessionId) {
      detailVisible.value = false
      current.value = null
    }
    await loadAll()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

const statusText = (status: Status) => STATUS_TEXT[status] ?? status

function statusType(status: Status): 'success' | 'primary' | 'info' | 'warning' {
  if (status === 'FINISHED') return 'success'
  if (status === 'IN_PROGRESS') return 'primary'
  if (status === 'ABORTED') return 'warning'
  return 'info'
}

/** 实际用时：秒 → 29:03 */
function actualDuration(seconds: number | null) {
  if (seconds == null) return '-'
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${m}:${String(s).padStart(2, '0')}`
}

/** 计划时长：30 分钟 */
function plannedDuration(minutes: number | null) {
  return minutes == null ? '-' : `${minutes} 分钟`
}

/** 后端返回 ISO 字符串，展示成 2026-12-27 20:15 */
function formatTime(value?: string | null) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}
</script>

<template>
  <div class="page">
    <FilterCard @search="onSearch" @reset="onReset">
      <el-form-item label="候选人/会话">
        <el-input
          v-model="draft.keyword"
          placeholder="姓名、手机号或会话 ID"
          clearable
          style="width: 230px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="面试方向">
        <el-select v-model="draft.direction" placeholder="全部" clearable style="width: 160px">
          <el-option v-for="d in directionOptions" :key="d" :label="d" :value="d" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="draft.status" placeholder="全部" clearable style="width: 130px">
          <el-option label="待开始" value="CREATED" />
          <el-option label="进行中" value="IN_PROGRESS" />
          <el-option label="已完成" value="FINISHED" />
          <el-option label="已中断" value="ABORTED" />
        </el-select>
      </el-form-item>
    </FilterCard>

    <TableCard
      title="面试记录"
      tip="一次正式考试一条记录：候选人在用户端凭邀请码开考后产生；时长、简历、方向都是当时的快照。"
      :rows="pageRows"
      :total="filtered.length"
      v-model:page="page"
      v-model:page-size="pageSize"
      :loading="loading"
      fill
      empty-text="还没有面试记录：候选人在用户端凭邀请码开始考试后会出现在这里"
    >
      <template #toolbar>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </template>

      <el-table-column label="会话 ID" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span class="session-text">{{ row.sessionId }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="candidateName" label="候选人" width="100" show-overflow-tooltip />
      <el-table-column prop="directionName" label="面试方向" min-width="140" show-overflow-tooltip />
      <el-table-column label="简历" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">
          <span :class="{ muted: !row.resumeName }">{{ row.resumeName || '未使用' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="开始时间" width="150">
        <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
      </el-table-column>
      <el-table-column label="时长（计划/实际）" width="150">
        <template #default="{ row }">
          {{ plannedDuration(row.durationMinutes) }} / {{ actualDuration(row.durationSeconds) }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <el-tag :type="statusType(row.sessionStatus)" size="small" effect="light">
            {{ statusText(row.sessionStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看详情</el-button>
          <el-button link type="danger" @click="removeRecord(row)">删除</el-button>
        </template>
      </el-table-column>
    </TableCard>

    <el-dialog v-model="detailVisible" title="面试记录详情" width="640px">
      <el-descriptions v-if="current" :column="2" border size="small">
        <el-descriptions-item label="会话 ID" :span="2">
          <span class="session-text">{{ current.sessionId }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="约面 ID">{{ current.appointmentId }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(current.sessionStatus)" size="small" effect="light">
            {{ statusText(current.sessionStatus) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="候选人">{{ current.candidateName }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ current.candidatePhone }}</el-descriptions-item>
        <el-descriptions-item label="面试方向">{{ current.directionName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="使用简历">{{ current.resumeName || '未使用' }}</el-descriptions-item>
        <el-descriptions-item label="计划时长">{{ plannedDuration(current.durationMinutes) }}</el-descriptions-item>
        <el-descriptions-item label="实际用时">{{ actualDuration(current.durationSeconds) }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ formatTime(current.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ formatTime(current.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="面试录像" :span="2">
          <div class="recording-box">
            <div class="recording-head">
              <el-tag :type="videoTagType(current.videoStatus)" size="small" effect="light">
                {{ videoText(current.videoStatus) }}
              </el-tag>
              <span v-if="videoMeta?.size != null" class="muted">大小 {{ formatSize(videoMeta.size) }}</span>
              <span v-if="videoMeta?.uploadTime" class="muted">上传于 {{ formatTime(videoMeta.uploadTime) }}</span>
            </div>

            <div v-if="videoLoading" class="recording-tip muted">正在获取录像地址…</div>
            <div v-else-if="videoError" class="recording-error">
              <span>{{ videoError }}</span>
              <el-button link type="primary" @click="loadVideo()">重试</el-button>
            </div>
            <template v-else-if="videoUrl">
              <video class="recording-video" :src="videoUrl" controls preload="metadata" />
              <div class="recording-actions">
                <a class="recording-link" :href="videoUrl" target="_blank" rel="noopener">新窗口打开 / 下载录像</a>
                <span class="muted">链接 1 小时内有效，重新打开详情可刷新</span>
              </div>
            </template>
            <div v-else class="recording-tip muted">{{ videoHint(current.videoStatus) }}</div>
          </div>
        </el-descriptions-item>
      </el-descriptions>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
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

.session-text {
  font-family: Consolas, 'Courier New', monospace;
  font-size: 12px;
  letter-spacing: 0.3px;
  color: var(--admin-heading);
}

.muted {
  color: #a8a294;
}

.recording-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.recording-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 12px;
}

.recording-tip {
  font-size: 13px;
}

.recording-error {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #b4483c;
  line-height: 1.5;
}

.recording-video {
  display: block;
  width: 100%;
  max-height: 360px;
  background: #000;
  border-radius: 8px;
}

.recording-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 12px;
}

.recording-link {
  color: var(--el-color-primary);
  text-decoration: none;
}

.recording-link:hover {
  text-decoration: underline;
}
</style>