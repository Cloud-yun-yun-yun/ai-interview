<script setup lang="ts">
import { ref, computed, watch, onMounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  User, Promotion, Clock, Plus, ChatDotRound, Reading, Document, Search, Delete, ArrowRight
} from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getRagSessions, createRagSession, getRagSessionMessages,
  deleteRagSession, getKnowledgeBaseList,
  type RagChatSessionVO, type KnowledgeBaseVO
} from '@/api/business'
import { askAi } from '@/utils/aiChat'
import { hasChatApiKey, hasEmbeddingConfig } from '@/utils/chatConfig'

const route = useRoute()
const router = useRouter()

// ==================== 左侧：会话（记忆）列表 ====================
const sessions = ref<RagChatSessionVO[]>([])
/** 当前会话来自 URL 的 query 参数，刷新后可直接恢复 */
const activeSessionId = computed(() => (route.query.sessionId as string) || null)

function formatTime(t?: string) {
  if (!t) return ''
  const parts = t.split(' ')
  if (parts.length < 2) return t
  const date = parts[0]
  const hm = parts[1].slice(0, 5)
  const now = new Date()
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  return date === today ? `今天 ${hm}` : `${date.slice(5)} ${hm}`
}

async function loadSessions() {
  const list = await getRagSessions()
  sessions.value = Array.isArray(list) ? list : []
}

function selectSession(sessionId: string) {
  if (sessionId === activeSessionId.value) return
  router.push({ path: '/backend/kbChat', query: { sessionId } })
}

/** 删除某条记忆会话：删除后刷新列表；若删除的是当前会话则回到欢迎态 */
async function deleteMemory(m: RagChatSessionVO) {
  try {
    await ElMessageBox.confirm(`确定删除记忆「${m.sessionName}」吗？删除后不可恢复。`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (e: any) {
    if (e === 'cancel' || e?.message === 'cancel' || e?.toString?.() === 'cancel') return
    ElMessage.error('删除失败')
    return
  }
  try {
    await deleteRagSession(m.sessionId)
    ElMessage.success('删除成功')
    await loadSessions()
    if (activeSessionId.value === m.sessionId) {
      router.push({ path: '/backend/kbChat' })
    }
  } catch (e) {
    console.error('删除记忆失败', e)
    ElMessage.error('删除失败')
  }
}

/** 新建对话：清空 URL 的 sessionId，回到欢迎态；首次发言时再真正建会话 */
function createMemory() {
  if (activeSessionId.value) {
    router.push({ path: '/backend/kbChat' })
  } else {
    pickGreeting()
    messages.value = [{ role: 'ai', content: greeting.value }]
  }
}

// ==================== 右侧：可选知识库（进入页面自动加载） ====================
const kbList = ref<KnowledgeBaseVO[]>([])
const selectedKbId = ref<number | null>(null)
const kbSearch = ref('')

async function loadKbList() {
  const list = await getKnowledgeBaseList()
  kbList.value = Array.isArray(list) ? list : []
}

const filteredKbList = computed(() => {
  const key = kbSearch.value.trim()
  return key ? kbList.value.filter(kb => kb.name.includes(key)) : kbList.value
})

function kbStatusText(status?: string) {
  if (status === 'COMPLETED') return '已就绪'
  if (status === 'PROCESSING') return '向量化中'
  if (status === 'PENDING') return '等待向量化'
  if (status === 'FAILED') return '向量化失败'
  return '知识库'
}

function selectKb(id: number) {
  // 只改前端选中态；会话默认库由后端在本次提问的 /api/user/rag/context 中顺带更新
  selectedKbId.value = id
}

// ==================== 中间：对话区（复用文字面试对话框元素） ====================
interface Message {
  role: 'ai' | 'user'
  content: string
  tag?: string
}

const GREETINGS = [
  '今天要开始学习哪些知识呢？',
  '今天又是涨知识的一天，想聊点什么？',
  '通川聚粮，伐吴之业当步步为营。今天从哪一块开始？',
  '知识库已经准备好了，随时可以开始提问。',
  '温故而知新，今天想复习哪个知识点？',
  '业精于勤，荒于嬉。来吧，一起把知识讲清楚。'
]
const greeting = ref('')
function pickGreeting() {
  greeting.value = GREETINGS[Math.floor(Math.random() * GREETINGS.length)]
}

const messages = ref<Message[]>([])
const answerText = ref('')
const sending = ref(false)
const loadingMessages = ref(false)
const chatScrollRef = ref<HTMLElement | null>(null)

const scrollToBottom = async () => {
  await nextTick()
  if (chatScrollRef.value) {
    chatScrollRef.value.scrollTop = chatScrollRef.value.scrollHeight
  }
}

/** 根据会话 id 加载记忆；无会话则展示随机欢迎语 */
async function loadMessages(sessionId: string | null) {
  if (!sessionId) {
    messages.value = [{ role: 'ai', content: greeting.value }]
    return
  }
  loadingMessages.value = true
  try {
    const list = await getRagSessionMessages(sessionId)
    const arr = Array.isArray(list) ? list : []
    messages.value = arr.map(m => ({
      role: m.role === 'assistant' ? 'ai' : 'user',
      content: m.content
    }))
    if (messages.value.length === 0) {
      messages.value = [{ role: 'ai', content: greeting.value }]
    }
    const session = sessions.value.find(s => s.sessionId === sessionId)
    if (session) {
      selectedKbId.value = session.kbId
    }
    await scrollToBottom()
  } catch {
    messages.value = [{ role: 'ai', content: greeting.value }]
  } finally {
    loadingMessages.value = false
  }
}

/** 点击会话 / 浏览器前进后退时，URL 变化即重新加载对应记忆 */
watch(activeSessionId, (sessionId) => {
  loadMessages(sessionId)
})

onMounted(async () => {
  pickGreeting()
  await Promise.all([loadSessions(), loadKbList()])
  await loadMessages(activeSessionId.value)
})

/** 提交回答：建会话 -> 后端检索 + 调模型（SSE 流式）-> 前后端各自落库 */
async function handleSubmit() {
  const text = answerText.value.trim()
  if (!text || sending.value) return
  if (!hasChatApiKey()) {
    ElMessage.warning('尚未配置 API Key，请先在控制台填写并保存后再开始对话')
    return
  }
  if (selectedKbId.value != null && !hasEmbeddingConfig()) {
    ElMessage.warning('已选择知识库，请先在「模型配置」里填写阿里云百炼 API Key')
    return
  }
  answerText.value = ''
  sending.value = true

  // activeSessionId 可能为 null，显式标注 string 类型；空会话先建再取 sessionId
  let sessionId: string = activeSessionId.value || ''
  try {
    if (!sessionId) {
      const created: RagChatSessionVO = await createRagSession({ kbId: selectedKbId.value })
      sessionId = created.sessionId
      await loadSessions()
    }

    // 用户消息先上屏（落库由后端流式接口完成）
    messages.value.push({ role: 'user', content: text })
    await scrollToBottom()

    // 先放一个空的 AI 气泡，随后把流式 token 逐步追加进去
    const kb = kbList.value.find(k => k.id === selectedKbId.value)
    messages.value.push({ role: 'ai', tag: kb ? kb.name : undefined, content: '' })
    // 关键：必须从响应式数组里把代理对象取回来再改。
    // 直接改 push 进去的原始对象不会触发 Vue 更新，打字机的每次回调都被"吞掉"，
    // 直到后续 sending.value/loadSessions 触发重渲染，才一次性显示完整答案。
    const aiMessage = messages.value[messages.value.length - 1]
    await scrollToBottom()

    const { answer } = await askAi(
      { sessionId, kbId: selectedKbId.value, question: text },
      (delta) => {
        aiMessage.content += delta
        scrollToBottom()
      }
    )

    // 流式结束，兜底对齐完整回答（助手消息由后端落库）
    if (answer) aiMessage.content = answer
    await scrollToBottom()

    // 刷新会话列表（首条消息会自动生成标题），并让 URL 带上 sessionId 以便刷新恢复
    await loadSessions()
    if (!activeSessionId.value) {
      await router.push({ path: '/backend/kbChat', query: { sessionId } })
    }
  } catch (e: any) {
    // 失败：移除可能已创建的空 AI 气泡，输入还原，避免丢失用户内容
    if (messages.value.length && messages.value[messages.value.length - 1].role === 'ai'
        && !messages.value[messages.value.length - 1].content) {
      messages.value.pop()
    }
    if (!answerText.value) answerText.value = text
    console.error('AI 对话失败', e)
    ElMessage.error(e?.message || 'AI 对话失败，请稍后重试')
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <div class="kb-chat-page">
    <!-- 左侧：会话（记忆）列表 -->
    <aside class="side-panel memory-panel">
      <div class="panel-header">
        <span class="panel-title"><el-icon><Clock /></el-icon> 记忆列表</span>
        <el-tooltip content="新建对话" placement="top">
          <button class="panel-add" @click="createMemory"><el-icon><Plus /></el-icon></button>
        </el-tooltip>
      </div>
      <div class="panel-body">
        <div
            v-for="m in sessions"
            :key="m.sessionId"
            class="memory-item"
            :class="{ active: activeSessionId === m.sessionId }"
            @click="selectSession(m.sessionId)"
        >
          <span class="memory-icon"><el-icon><ChatDotRound /></el-icon></span>
          <div class="memory-info">
            <span class="memory-title">{{ m.sessionName }}</span>
            <div class="memory-meta">
              <small class="memory-time">{{ formatTime(m.updateTime) }}</small>
              <button class="memory-delete" title="删除" @click.stop="deleteMemory(m)">
                <el-icon><Delete /></el-icon>
              </button>
            </div>
          </div>
        </div>
        <div v-if="sessions.length === 0" class="empty-hint">暂无记忆，开始对话吧</div>
      </div>
    </aside>

    <!-- 中间：对话区（复用文字面试对话框） -->
    <section class="chat-panel">
      <div class="chat-messages" ref="chatScrollRef">
        <div class="message-item" v-for="(msg, index) in messages" :key="index">
          <!-- AI 消息：头像 + 标签 + 淡紫色气泡（已去掉"面试官"文字） -->
          <div v-if="msg.role === 'ai'" class="in-content">
            <div class="normal-image"><el-icon><User /></el-icon></div>
            <div class="in-message">
              <div class="message-header">
                <el-tag v-if="msg.tag" size="small">{{ msg.tag }}</el-tag>
              </div>
              <span class="in-message-content">{{ msg.content }}</span>
            </div>
          </div>
          <!-- 用户消息：紫色气泡 + 头像 -->
          <div v-else class="user-content">
            <span class="user-message-content">{{ msg.content }}</span>
            <div class="normal-image"><el-icon><User /></el-icon></div>
          </div>
        </div>
      </div>

      <div class="content-answer">
        <div class="answer-wrapper">
          <el-input
              class="answer-input"
              type="textarea"
              :rows="4"
              resize="none"
              placeholder="请输入你的回答..."
              v-model="answerText"
              @keyup.enter="handleSubmit"
          ></el-input>
          <el-button
              type="primary"
              class="submit-btn"
              :icon="Promotion"
              :loading="sending || loadingMessages"
              @click="handleSubmit"
          >提交</el-button>
        </div>
      </div>
    </section>

    <!-- 右侧：可选知识库 -->
    <aside class="side-panel kb-panel">
      <div class="panel-header">
        <span class="panel-title"><el-icon><Reading /></el-icon> 可选知识库</span>
        <el-tooltip content="管理你的知识库" placement="top">
          <button class="panel-add" @click="router.push('/backend/knowledgeBase')">
            <el-icon><ArrowRight /></el-icon>
          </button>
        </el-tooltip>
      </div>
      <div class="kb-search">
        <el-input v-model="kbSearch" size="small" placeholder="搜索知识库" :prefix-icon="Search" clearable />
      </div>
      <div class="panel-body">
        <div
            v-for="kb in filteredKbList"
            :key="kb.id"
            class="kb-item"
            :class="{ active: selectedKbId === kb.id }"
            @click="selectKb(kb.id)"
        >
          <span class="kb-icon"><el-icon><Document /></el-icon></span>
          <div class="kb-info">
            <span class="kb-name">{{ kb.name }}</span>
            <small class="kb-count">{{ kbStatusText(kb.vectorStatus) }}</small>
          </div>
        </div>
        <div v-if="kbList.length === 0" class="empty-hint">暂无知识库</div>
      </div>
    </aside>
  </div>
</template>

<style scoped>
/* 三栏页面根容器 */
.kb-chat-page {
  display: flex;
  gap: 16px;
  height: 100%;
  box-sizing: border-box;
}

/* 左右侧栏：顶部对齐「回到主页」按钮下方，底部留相同距离（上下对称） */
.side-panel {
  width: 200px;
  flex-shrink: 0;
  margin: 66px 0;
  display: flex;
  flex-direction: column;
  background-color: #fff;
  border-radius: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
  overflow: hidden;
  box-sizing: border-box;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 16px 12px;
  border-bottom: 1px solid #f0f0f0;
}

.panel-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
}

.panel-title .el-icon {
  color: #626aef;
  font-size: 16px;
}

.panel-add {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  padding: 0;
  border: none;
  border-radius: 6px;
  background-color: #f0f2ff;
  color: #626aef;
  font-size: 14px;
  cursor: pointer;
  transition: background 0.2s ease;
}

.panel-add:hover {
  background-color: #e2e6ff;
}

.panel-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px;
  box-sizing: border-box;
}

/* 记忆列表项 */
.memory-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s ease;
}

.memory-item:hover {
  background-color: #f5f7fa;
}

.memory-item.active {
  background-color: #f0f2ff;
}

.memory-icon,
.kb-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 8px;
  background-color: #eef2ff;
  color: #626aef;
  font-size: 15px;
}

.memory-item.active .memory-icon,
.kb-item.active .kb-icon {
  background-color: #626aef;
  color: #fff;
}

.memory-info,
.kb-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.memory-title,
.kb-name {
  font-size: 13px;
  color: #303133;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.memory-time,
.kb-count {
  font-size: 11px;
  color: #9ca3af;
}

.memory-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
}

.memory-delete {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #c0c4cc;
  font-size: 13px;
  flex-shrink: 0;
  cursor: pointer;
  transition: color 0.2s ease, background-color 0.2s ease;
}

.memory-delete:hover {
  color: #f56c6c;
  background-color: #fef0f0;
}

.empty-hint {
  padding: 20px 8px;
  text-align: center;
  font-size: 12px;
  color: #c0c4cc;
}

/* 知识库搜索 */
.kb-search {
  padding: 12px 12px 4px;
}

/* 知识库列表项 */
.kb-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s ease;
}

.kb-item:hover {
  background-color: #f5f7fa;
}

.kb-item.active {
  background-color: #f0f2ff;
}

/* 中间对话卡片（复用文字面试对话框样式） */
.chat-panel {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background-color: #fff;
  border-radius: 20px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
}

.chat-messages {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  gap: 15px;
  padding: 20px;
  box-sizing: border-box;
}

.message-item {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.in-content {
  display: flex;
  gap: 6px;
}

.normal-image {
  width: 30px;
  height: 30px;
  background-color: #7b82f3;
  color: #ffffff;
  flex-shrink: 0;
  border-radius: 50%;
  box-sizing: border-box;
  padding: 3px;
  display: flex;
  justify-content: center;
  align-items: center;
  align-self: flex-start;
}

.in-message {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-width: 80%;
}

.message-header {
  display: flex;
  gap: 4px;
}

.in-message-content {
  box-sizing: border-box;
  padding: 10px;
  border-radius: 20px;
  background-color: #f0f2ff;
  color: #333333;
  font-size: 14px;
  font-weight: 325;
  line-height: 1.6;
  white-space: pre-wrap;
}

.user-content {
  display: flex;
  gap: 6px;
  justify-content: flex-end;
}

.user-message-content {
  box-sizing: border-box;
  padding: 10px;
  border-radius: 20px;
  background-color: #626aef;
  color: #ffffff;
  font-weight: 325;
  font-size: 14px;
  line-height: 1.6;
  max-width: 80%;
  white-space: pre-wrap;
}

/* 输入区 */
.content-answer {
  background-color: #e9ebf0;
  height: 120px;
  flex-shrink: 0;
  padding: 7px 20px;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: center;
}

.answer-wrapper {
  position: relative;
  width: 100%;
  height: 106px;
}

:deep(.answer-input .el-textarea__inner) {
  height: 106px !important;
  max-height: 106px !important;
  background-color: #ffffff;
  border: 1px solid #dcdfe6;
  border-radius: 12px;
  padding: 12px;
  padding-bottom: 40px; /* 给底部按钮留出空间 */
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.04);
  resize: none;
  font-family: inherit;
  font-size: 14px;
  transition: box-shadow 0.3s;
}

:deep(.answer-input .el-textarea__inner:focus) {
  box-shadow: 0 0 0 2px rgba(98, 106, 239, 0.2);
  border-color: #4b53d8;
}

.submit-btn {
  position: absolute;
  right: 8px;
  bottom: 8px;
  border-radius: 8px;
  padding: 8px 20px;
  font-weight: 500;
  box-shadow: 0 2px 6px rgba(98, 106, 239, 0.3);
  background-color: #626aef;
  border-color: #626aef;
}

.submit-btn:hover {
  background-color: #7b82f3;
  border-color: #7b82f3;
}
</style>