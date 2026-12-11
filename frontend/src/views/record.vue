<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Monitor,
  VideoPlay,
  CircleCheck,
  Loading,
  CircleClose,
  Delete
} from '@element-plus/icons-vue'
import type { AsyncTaskStatus } from '@/api/business'

/** 语音面试记录展示结构（后端语音面试已下线，暂用本地假数据，后续接回真实接口） */
interface VoiceRecordVO {
  sessionId: string
  sessionName: string
  sessionStatus: 'CREATED' | 'FINISHED'
  evaluationStatus?: AsyncTaskStatus
  currentTurn: number
  totalTurns: number
  createTime: string
  totalScore?: number
}

const router = useRouter()

const sessions = ref<VoiceRecordVO[]>([])
const loading = ref(true)

/** 假数据：仅用于页面占位演示 */
const MOCK_RECORDS: VoiceRecordVO[] = [
  {
    sessionId: 'mock-1',
    sessionName: 'Java 基础语音面试',
    sessionStatus: 'FINISHED',
    evaluationStatus: 'COMPLETED',
    currentTurn: 5,
    totalTurns: 5,
    createTime: '2026-12-10 14:30',
    totalScore: 86
  },
  {
    sessionId: 'mock-2',
    sessionName: 'SpringBoot 项目复盘',
    sessionStatus: 'CREATED',
    evaluationStatus: undefined,
    currentTurn: 2,
    totalTurns: 6,
    createTime: '2026-12-11 09:15'
  }
]

const loadSessions = async () => {
  loading.value = true
  try {
    sessions.value = MOCK_RECORDS.map(r => ({ ...r }))
  } catch (error) {
    console.error('获取面试记录失败:', error)
    ElMessage.error('获取面试记录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

onMounted(loadSessions)

const isInProgress = (s: VoiceRecordVO) => s.sessionStatus === 'CREATED'

const handleContinue = (_s: VoiceRecordVO) => {
  // 语音页当前为端到端直连演示，不依赖具体 sessionId
  router.push('/backend/voice/interview/exam')
}

const statusMap: Record<AsyncTaskStatus, { icon: any; text: string; color: string }> = {
  PENDING: { icon: Loading, text: '待分析', color: '#909399' },
  PROCESSING: { icon: Loading, text: '分析中', color: '#e6a23c' },
  COMPLETED: { icon: CircleCheck, text: '已完成', color: '#67c23a' },
  FAILED: { icon: CircleClose, text: '失败', color: '#f56c6c' },
}

const handleDelete = async (row: VoiceRecordVO) => {
  try {
    await ElMessageBox.confirm(
        '是否删除该记录？删除后将不可恢复。',
        '警告',
        {
          confirmButtonText: '删除',
          cancelButtonText: '取消',
          type: 'warning',
        }
    )
    sessions.value = sessions.value.filter(item => item.sessionId !== row.sessionId)
    ElMessage.success('删除成功')
  } catch (error: any) {
    if (error === 'cancel' || error?.message === 'cancel') {
      return
    }
    console.error('删除失败', error)
  }
}
</script>

<template>
  <div class="record-container">
    <div class="record-header">
      <div class="header-left">
        <div class="title">
          <el-icon style="color: #626aef;"><Monitor/></el-icon>
          <span>面试记录</span>
        </div>
        <div class="sub-title">语音面试记录（演示数据）</div>
      </div>
      <div class="header-right">
        <el-button
            size="small"
            color="#626aef"
            style="height: 40px; border-radius: 15px;"
            :loading="loading"
            @click="loadSessions"
        >刷新</el-button>
      </div>
    </div>

    <el-table
        class="record-table"
        v-loading="loading"
        :data="sessions"
        style="width: 100%; border-radius: 20px;"
        empty-text="暂无面试记录"
    >
      <el-table-column label="名称" prop="sessionName" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.sessionName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" prop="createTime" min-width="160" align="center">
        <template #default="{ row }">
          <span>{{ row.createTime }}</span>
        </template>
      </el-table-column>
      <el-table-column label="评估状态" min-width="100" align="center">
        <template #default="{ row }">
          <template v-if="row.evaluationStatus">
            <div
                class="status-text-wrapper"
                :style="{ color: statusMap[row.evaluationStatus]?.color }"
            >
              <el-icon v-if="statusMap[row.evaluationStatus]?.icon">
                <component :is="statusMap[row.evaluationStatus]?.icon" />
              </el-icon>
              <span>{{ statusMap[row.evaluationStatus]?.text || row.evaluationStatus }}</span>
            </div>
          </template>
          <span v-else style="color: #909399;">暂无</span>
        </template>
      </el-table-column>
      <el-table-column label="当前进度" min-width="120" align="center">
        <template #default="{ row }">
          <span v-if="row.sessionStatus === 'FINISHED'" style="color: #909399;">已完成</span>
          <span v-else style="color: #606266;">第 {{ row.currentTurn }} / {{ row.totalTurns }} 题</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="120" align="center">
        <template #default="{ row }">
          <el-button
              v-if="isInProgress(row)"
              type="primary"
              link
              :icon="VideoPlay"
              @click.stop="handleContinue(row)"
          >继续作答</el-button>
          <div class="status-text-wrapper" v-else-if="row.totalScore != null">
            <el-icon color="#67c23a"><CircleCheck/></el-icon>
            <span style="color: #67c23a;">{{ row.totalScore }} 分</span>
          </div>
          <span v-else style="color: #909399;">已结束</span>
        </template>
      </el-table-column>
      <el-table-column label="删除" width="100" align="center">
        <template #default="{ row }">
          <el-icon @click.stop="handleDelete(row)" class="delete-icon" size="16">
            <Delete/>
          </el-icon>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.record-container {
  padding: 20px;
}
.record-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20px;
  margin-bottom: 20px;
  background-color: #ffffff;
  border-radius: 20px;
}
.header-left {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.header-right {
  display: flex;
  align-items: center;
}
.title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 24px;
  font-weight: bold;
  color: #333;
  line-height: 1.8;
}
.sub-title {
  color: #909399;
  font-size: 14px;
}
.record-table {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}
:deep(.record-table th.el-table__cell) {
  color: #333;
  font-weight: 600;
  background-color: #ffffff;
}
:deep(.record-table .el-table__body td.el-table__cell) {
  height: 60px;
  color: #606266;
  font-size: 14px;
}
.status-text-wrapper {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  font-size: 14px;
}
.delete-icon {
  cursor: pointer;
  transition: color 0.2s;
}
.delete-icon:hover {
  color: #f56c6c;
}
</style>
