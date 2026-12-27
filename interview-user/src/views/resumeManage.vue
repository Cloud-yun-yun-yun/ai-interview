<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Document } from '@element-plus/icons-vue'
import { getResumeList, deleteResume, type ResumeVO } from '@/api/business'
import ManagePage from '@/components/ManagePage.vue'

const router = useRouter()
const resumes = ref<ResumeVO[]>([])
const loading = ref(false)

const loadResumes = async () => {
  loading.value = true
  try {
    resumes.value = await getResumeList() || []
  } catch (e) {
    console.error('获取简历列表失败：', e)
    ElMessage.error('获取简历列表失败')
  } finally {
    loading.value = false
  }
}

const handleDelete = async (id: number) => {
  try {
    await ElMessageBox.confirm('确定要删除该简历吗？删除后不可恢复。', '确认删除', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
    })
    await deleteResume(id)
    ElMessage.success('删除成功')
    resumes.value = resumes.value.filter(r => r.id !== id)
  } catch (e: any) {
    if (e === 'cancel' || e?.message === 'cancel' || e?.toString?.() === 'cancel') return
    ElMessage.error('删除失败')
  }
}

onMounted(loadResumes)
</script>

<template>
  <ManagePage
      title="简历管理"
      subtitle="上传简历并解析，面试时作为提问参考"
      action-text="上传简历"
      :icon="Document"
      :data="resumes"
      :loading="loading"
      empty-text="暂无简历"
      @action="router.push('/backend/resume/upload')"
  >
    <template #columns>
      <el-table-column label="简历名称" min-width="220">
        <template #default="scope">
          <div class="name-with-icon">
            <el-icon><Document /></el-icon>
            <span>{{ scope.row.name }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="内容字数" min-width="120" align="center">
        <template #default="scope">{{ scope.row.textLength ?? 0 }} 字</template>
      </el-table-column>
      <el-table-column label="可用于面试" min-width="120" align="center">
        <template #default="scope">
          <span :style="{ color: scope.row.interviewStatus === 'ACCEPT' ? '#67c23a' : '#909399' }">
            {{ scope.row.interviewStatus === 'ACCEPT' ? '是' : '否' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="100" fixed="right" align="center">
        <template #default="scope">
          <el-button type="danger" link :icon="Delete" @click.stop="handleDelete(scope.row.id)">删除</el-button>
        </template>
      </el-table-column>
    </template>
  </ManagePage>
</template>

<style scoped>
.name-with-icon { display: flex; align-items: center; gap: 6px; }
.name-with-icon .el-icon { color: #909399; }
</style>
