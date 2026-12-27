<script setup lang="ts">
/**
 * 统一模型配置弹窗（全部存浏览器 localStorage，随请求发给后端，不落库）。
 * 只支持阿里云百炼，三类模型共用一处 API Key：
 *   - 文本对话：qwen3.7-flash / qwen3.7-max（可选）
 *   - 文本向量：text-embedding-v3（固定）
 *   - 全模态语音：qwen3.8-omni-flash-realtime（固定，音色在面试准备页选）
 * 另需填写百炼业务空间 ID（实时语音 WSS 专属域名）。
 */
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Key, Cpu, Headset, DataLine, QuestionFilled, Link as LinkIcon, Lock } from '@element-plus/icons-vue'
import {
  ALIYUN_BASE_URL, CHAT_MODELS, EMBEDDING_MODEL, EMBEDDING_DIMENSIONS,
  getApiKey, setApiKey, getModelName, setModelName,
  getVoiceWorkspaceId, setVoiceWorkspaceId
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()

const apiKey = ref(getApiKey())
const modelName = ref(getModelName())
const voiceWorkspace = ref(getVoiceWorkspaceId())

const modelOptions = CHAT_MODELS as unknown as string[]

// 每次打开时用最新 localStorage 值回填，避免展示过期数据
watch(() => props.modelValue, (open) => {
  if (!open) return
  apiKey.value = getApiKey()
  modelName.value = getModelName()
  voiceWorkspace.value = getVoiceWorkspaceId()
})

function close() {
  emit('update:modelValue', false)
}

function save() {
  if (!apiKey.value.trim()) {
    ElMessage.warning('请填写阿里云百炼 API Key')
    return
  }
  setApiKey(apiKey.value.trim())
  setModelName(modelName.value)
  setVoiceWorkspaceId(voiceWorkspace.value.trim())

  ElMessage.success('模型配置已保存到本地浏览器')
  emit('saved')
  close()
}
</script>

<template>
  <el-dialog
      :model-value="modelValue"
      title="模型配置"
      width="540px"
      align-center
      :close-on-click-modal="false"
      @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="cfg-form">
      <!-- 统一入口：一处 Key 覆盖三类模型 -->
      <div class="field">
        <label class="field-label">
          API Key <span class="req">*</span>
          <el-popover placement="bottom-end" :width="340" trigger="click">
            <template #reference>
              <button class="help-btn" title="如何获取 API Key">
                <el-icon><QuestionFilled /></el-icon>
              </button>
            </template>
            <div class="guide">
              <div class="guide-title">如何获取阿里云百炼 API Key</div>
              <ol class="guide-steps">
                <li>打开<el-link type="primary" href="https://bailian.console.aliyun.com/" target="_blank">阿里云百炼控制台<i class="el-icon--right"><LinkIcon /></i></el-link>，登录并完成实名认证。</li>
                <li>在「模型广场」开通 Qwen 文本模型、text-embedding-v3 与 Qwen-Omni-Realtime。</li>
                <li>在右上角头像菜单进入「API-Key 管理」，创建一个 API Key 并复制。</li>
                <li>在「业务空间管理」里复制业务空间 ID（形如 ws-xxxxxxxx），填到下方。</li>
              </ol>
              <div class="guide-tip">
                注：文本、向量、语音三类模型共用这一个 Key，语音链路是「浏览器 → 本服务 → 阿里云」，
                Key 由后端带入请求头，普通 API Key 与 sk-ws- 临时 Key 都可用。
              </div>
            </div>
          </el-popover>
        </label>
        <el-input
            v-model="apiKey"
            type="password"
            show-password
            clearable
            placeholder="阿里云百炼 API Key"
            class="full"
        />
        <div class="field-tip"><el-icon><Key /></el-icon> 文本对话、知识库向量化、语音面试共用此 Key</div>
      </div>

      <el-divider />

      <!-- 文本对话 -->
      <div class="section-title"><el-icon><Cpu /></el-icon> 文本对话</div>
      <div class="field">
        <label class="field-label">文本模型 <span class="req">*</span></label>
        <el-select v-model="modelName" placeholder="请选择模型" class="full">
          <el-option v-for="m in modelOptions" :key="m" :label="m" :value="m" />
        </el-select>
        <div class="field-tip">Base URL 固定为 {{ ALIYUN_BASE_URL }}</div>
      </div>

      <el-divider />

      <!-- 固定模型只读展示 -->
      <div class="section-title"><el-icon><DataLine /></el-icon> 向量与全模态模型</div>
      <div class="readonly-row">
        <div class="readonly-item">
          <span class="readonly-label"><el-icon><Lock /></el-icon> 文本向量</span>
          <span class="readonly-value">{{ EMBEDDING_MODEL }}（{{ EMBEDDING_DIMENSIONS }} 维）</span>
        </div>
        <div class="readonly-item">
          <span class="readonly-label"><el-icon><Lock /></el-icon> 全模态语音</span>
          <span class="readonly-value">{{ DEFAULT_OMNI_MODEL }}</span>
        </div>
      </div>
      <div class="field-tip" style="margin-bottom: 12px;">
        <el-icon><Headset /></el-icon> 音色在「语音面试」准备页选择，不在这里配置
      </div>

      <el-divider />

      <!-- 语音业务空间 -->
      <div class="section-title"><el-icon><Headset /></el-icon> 语音面试</div>
      <div class="field">
        <label class="field-label">业务空间 ID</label>
        <el-input
            v-model="voiceWorkspace"
            clearable
            placeholder="形如 ws-snlscsj5heo4kuyy"
            class="full"
        />
        <div class="field-tip">实时语音的全部请求都要带业务空间专属域名，必填</div>
      </div>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" class="save-btn" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
/* 压缩弹窗内部留白，确保一屏放得下、不出现滚动 */
:deep(.el-dialog__header) {
  padding: 14px 20px 10px;
  margin-right: 0;
}
:deep(.el-dialog__body) {
  padding: 4px 20px 0;
  max-height: 68vh;
  overflow-y: auto;
}
:deep(.el-dialog__footer) {
  padding: 8px 20px 14px;
}
:deep(.el-divider--horizontal) {
  margin: 10px 0;
}

.cfg-form {
  padding: 0;
}

.section-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 700;
  color: #626aef;
}

.help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  margin-left: 4px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #909399;
  font-size: 16px;
  cursor: pointer;
  vertical-align: middle;
}
.help-btn:hover {
  color: #626aef;
  background: rgba(98, 106, 239, 0.1);
}

.field {
  margin-bottom: 10px;
}

.field-label {
  display: block;
  margin-bottom: 4px;
  font-size: 13px;
  font-weight: 600;
  color: #606266;
}

.req {
  color: #f56c6c;
}

.full {
  width: 100%;
}

.field-tip {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  font-size: 12px;
  color: #9ca3af;
}

.readonly-row {
  display: flex;
  gap: 8px;
  margin-bottom: 10px;
}

.readonly-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 8px 10px;
  border-radius: 10px;
  background: #f7f8fc;
}

.readonly-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #909399;
}

.readonly-value {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  word-break: break-all;
}

.save-btn {
  border-radius: 10px;
  padding: 8px 24px;
  /* 覆盖 el-button primary 默认蓝，改用项目主配色 */
  --el-button-bg-color: #626aef;
  --el-button-border-color: #626aef;
  --el-button-hover-bg-color: #7c83f5;
  --el-button-hover-border-color: #7c83f5;
  --el-button-active-bg-color: #4f56d4;
  --el-button-active-border-color: #4f56d4;
  background-color: #626aef;
  border-color: #626aef;
}
.save-btn:hover,
.save-btn:focus {
  background-color: #7c83f5;
  border-color: #7c83f5;
}

/* 申请指引 */
.guide-title {
  font-size: 15px;
  font-weight: 700;
  color: #303133;
  margin-bottom: 10px;
}
.guide-steps {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
  line-height: 1.9;
  color: #606266;
}
.guide-tip {
  margin-top: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fdf6ec;
  color: #b88230;
  font-size: 12px;
  line-height: 1.6;
}
</style>