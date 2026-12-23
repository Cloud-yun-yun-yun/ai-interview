<script setup lang="ts">
import { onMounted, onBeforeUnmount, ref } from 'vue';
import { useRouter } from 'vue-router';
import {
  Delete, Document, Reading, Loading, CircleCheck, CircleClose, Refresh
} from "@element-plus/icons-vue";
import {
  getKnowledgeBaseList,
  deleteKnowledgeBase,
  revectorizeKnowledgeBase,
  type KnowledgeBaseVO,
  type AsyncTaskStatus
} from "@/api/business";
import { ElMessage, ElMessageBox } from "element-plus";
import ManagePage from '@/components/ManagePage.vue';

const POLL_INTERVAL = 3000;
let pollingTimer: ReturnType<typeof setTimeout> | null = null;

const router = useRouter();

const kbList = ref<KnowledgeBaseVO[]>([]);
const loading = ref(false);

const vectorStatusMap: Record<AsyncTaskStatus, { icon: any; text: string; color: string }> = {
  PENDING: { icon: Loading, text: '准备中', color: '#e6a23c' },
  PROCESSING: { icon: Loading, text: '向量化中', color: '#e6a23c' },
  COMPLETED: { icon: CircleCheck, text: '已就绪', color: '#67c23a' },
  FAILED: { icon: CircleClose, text: '失败', color: '#f56c6c' },
};

/** 重新向量化：用当前模型配置里的嵌入模型重跑一遍，状态会回到「准备中」再变「已就绪」 */
const handleRevectorize = async (row: KnowledgeBaseVO) => {
  if (['PENDING', 'PROCESSING'].includes(row.vectorStatus)) return;
  try {
    await revectorizeKnowledgeBase(row.id);
    ElMessage.success('已开始重新向量化');
    row.vectorStatus = 'PENDING';
    startPolling();
  } catch (e: any) {
    ElMessage.error(e?.message || '重新向量化失败');
    console.error('重新向量化失败:', e);
  }
}

const handleDelete = async (kbId: number) => {
  try {
    await ElMessageBox.confirm('确定要删除该知识库吗？删除后不可恢复。', '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    });
    await deleteKnowledgeBase(kbId);
    ElMessage.success('删除成功');
    kbList.value = kbList.value.filter(item => item.id !== kbId);
  } catch (e: any) {
    if (e === 'cancel' || e?.toString?.() === 'cancel' || e?.message === 'cancel') {
      return;
    }
    ElMessage.error('删除失败');
    console.error('删除失败:', e);
  }
}

const stopPolling = () => {
  if (pollingTimer !== null) {
    clearTimeout(pollingTimer);
    pollingTimer = null;
  }
};
const startPolling = () => {
  stopPolling();
  pollingTimer = setTimeout(async () => {
    try {
      const res = await getKnowledgeBaseList();
      kbList.value = res || [];
      const hasAsyncTask = res.some((item) =>
          ['PENDING', 'PROCESSING'].includes(item.vectorStatus)
      );
      if (hasAsyncTask) {
        startPolling();
      } else {
        stopPolling();
      }
    } catch {
      stopPolling();
    }
  }, POLL_INTERVAL);
};

const handleUpload = () => {
  router.push('/backend/knowledgeBase/upload');
}

onMounted(async () => {
  loading.value = true;
  try {
    const res = await getKnowledgeBaseList();
    kbList.value = res || [];
    startPolling();
  } catch (e) {
    console.error('获取知识库列表失败:', e);
    ElMessage.error('获取知识库列表失败');
  } finally {
    loading.value = false;
  }
})

onBeforeUnmount(stopPolling);
</script>

<template>
  <ManagePage
      title="知识库管理"
      subtitle="上传文档并向量化，供知识库对话使用"
      action-text="上传知识库"
      :icon="Reading"
      :data="kbList"
      :loading="loading"
      empty-text="暂无知识库"
      @action="handleUpload"
  >
    <template #columns>
      <el-table-column label="知识库名称" min-width="200">
        <template #default="scope">
          <div class="name-with-icon">
            <el-icon><Document /></el-icon>
            <span>{{ scope.row.name }}</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column prop="fileSize" label="文件大小" min-width="120" />
      <el-table-column prop="uploadTime" label="上传时间" min-width="160" />

      <el-table-column label="向量化状态" min-width="140" align="center">
        <template #default="scope">
          <template v-if="scope.row.vectorStatus">
            <div class="status-text-wrapper" :style="{ color: vectorStatusMap[scope.row.vectorStatus]?.color }">
              <el-icon :class="{ 'is-loading': ['PENDING','PROCESSING'].includes(scope.row.vectorStatus) }">
                <component :is="vectorStatusMap[scope.row.vectorStatus]?.icon" />
              </el-icon>
              <span>{{ vectorStatusMap[scope.row.vectorStatus]?.text || scope.row.vectorStatus }}</span>
            </div>
          </template>
          <span v-else style="color: #909399;">未处理</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" min-width="100" fixed="right" align="center">
        <template #default="scope">
          <el-tooltip content="重新向量化" placement="top">
            <el-button
                link
                :icon="Refresh"
                aria-label="重新向量化"
                class="revectorize-btn"
                :disabled="['PENDING', 'PROCESSING'].includes(scope.row.vectorStatus)"
                @click.stop="handleRevectorize(scope.row)"
            />
          </el-tooltip>
          <el-button type="danger" link :icon="Delete" @click.stop="handleDelete(scope.row.id)">删除</el-button>
        </template>
      </el-table-column>
    </template>
  </ManagePage>
</template>

<style scoped>
.name-with-icon {
  display: flex;
  align-items: center;
  gap: 6px;
}
.name-with-icon .el-icon {
  color: #909399;
}
.status-text-wrapper {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  font-size: 14px;
}
.is-loading {
  animation: rotating 2s linear infinite;
}
.revectorize-btn {
  color: #626aef;
  margin-right: 6px;
}
@keyframes rotating {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
</style>
