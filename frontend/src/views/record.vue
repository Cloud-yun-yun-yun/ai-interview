<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Monitor, Delete } from '@element-plus/icons-vue'
import { getVoiceSessionList, deleteVoiceSession, type VoiceSessionVO } from '@/api/business'
import ManagePage from '@/components/ManagePage.vue'

const router = useRouter()
const sessions = ref<VoiceSessionVO[]>([])
const loading = ref(false)

const loadSessions = async () => {
  loading.value = true
  try {
    sessions.value = await getVoiceSessionList() || []
  } catch (e) {
    console.error('获取面试记录失败：', e)
    ElMessage.error('获取面试记录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

const formatDuration = (seconds: number) => {
  const s = Number(seconds) || 0
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(Math.floor(s / 60))}:${pad(s % 60)}`
}

const handleDelete = async (sessionId: string) => {
  try {
    await ElMessageBox.confirm('确定要删除该面试记录吗？删除后不可恢复。', '确认删除', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
    })
    await deleteVoiceSession(sessionId)
    ElMessage.success('删除成功')
    sessions.value = sessions.value.filter(s => s.sessionId !== sessionId)
  } catch (e: any) {
    if (e === 'cancel' || e?.message === 'cancel' || e?.toString?.() === 'cancel') return
    ElMessage.error('删除失败')
  }
}

onMounted(loadSessions)
</script>

<template>
  <ManagePage
      title="面试记录"
      subtitle="你的语音模拟面试历史记录"
      action-text="开启新面试"
      :icon="Monitor"
      :data="sessions"
      :loading="loading"
      empty-text="暂无面试记录"
      @action="router.push('/backend/voice/interview/prepare')"
  >
    <template #columns>
      <el-table-column label="面试方向" prop="directionName" min-width="200" show-overflow-tooltip />
      <el-table-column label="简历" min-width="160" show-overflow-tooltip>
        <template #default="scope">
          <span>{{ scope.row.resumeName || '通用面试（无简历）' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" prop="createTime" min-width="170" align="center" />
      <el-table-column label="面试时长" min-width="120" align="center">
        <template #default="scope">{{ formatDuration(scope.row.durationSeconds) }}</template>
      </el-table-column>
      <el-table-column label="状态" min-width="100" align="center">
        <template #default>
          <span style="color: #909399;">已结束</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="100" fixed="right" align="center">
        <template #default="scope">
          <el-button type="danger" link :icon="Delete" @click.stop="handleDelete(scope.row.sessionId)">删除</el-button>
        </template>
      </el-table-column>
    </template>
  </ManagePage>
</template>
