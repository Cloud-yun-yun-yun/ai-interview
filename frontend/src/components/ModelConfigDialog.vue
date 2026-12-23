<script setup lang="ts">
/**
 * 统一模型配置弹窗（全部存浏览器 localStorage，随请求发给后端，不落库）。
 * 三段：
 *   1. 文本对话：厂商（阿里云百炼 / DeepSeek）/ Base URL / API Key / 文本模型
 *   2. 嵌入模型：Base URL / API Key / 模型名（知识库向量化与检索用）
 *   3. 语音面试：API Key / 百炼业务空间 ID（模型锁死 qwen3.8-omni-flash-realtime，音色在面试准备页选）
 * 不含温度等无关配置。
 */
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Key, Cpu, Headset, QuestionFilled, Link as LinkIcon, Lock, DataLine
} from '@element-plus/icons-vue'
import {
  PROVIDER_PRESETS, getProvider, setProvider,
  getBaseUrl, setBaseUrl, getApiKey, setApiKey, getModelName, setModelName,
  getEmbeddingBaseUrl, setEmbeddingBaseUrl, getEmbeddingApiKey, setEmbeddingApiKey,
  getEmbeddingModel, setEmbeddingModel,
  getVoiceApiKey, setVoiceApiKey, getVoiceWorkspaceId, setVoiceWorkspaceId,
  hasVoiceApiKeyConfigured, getVoice, VOICE_PRESETS
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()

// 文本对话
const provider = ref(getProvider())
const baseUrl = ref(getBaseUrl())
const apiKey = ref(getApiKey())
const modelName = ref(getModelName())
// 嵌入模型
const embBaseUrl = ref(getEmbeddingBaseUrl())
const embApiKey = ref(getEmbeddingApiKey())
const embModel = ref(getEmbeddingModel())
// 语音面试
const voiceKey = ref(getVoiceApiKey())
const voiceWorkspace = ref(getVoiceWorkspaceId())
const voiceConfigured = ref(hasVoiceApiKeyConfigured())
const voiceLabel = ref(VOICE_PRESETS.find(v => v.id === getVoice())?.label || getVoice())

/** 当前厂商预设 */
const preset = () => PROVIDER_PRESETS.find(p => p.id === provider.value) || PROVIDER_PRESETS[0]

/** 厂商切换：Base URL 换成该厂商公域默认值，文本模型换成该厂商第一个预设 */
function onProviderChange() {
  const p = preset()
  baseUrl.value = p.defaultBaseUrl
  modelName.value = p.models[0]
}

// 每次打开时用最新 localStorage 值回填，避免展示过期数据
watch(() => props.modelValue, (open) => {
  if (!open) return
  provider.value = getProvider()
  baseUrl.value = getBaseUrl()
  apiKey.value = getApiKey()
  modelName.value = getModelName()
  embBaseUrl.value = getEmbeddingBaseUrl()
  embApiKey.value = getEmbeddingApiKey()
  embModel.value = getEmbeddingModel()
  voiceKey.value = getVoiceApiKey()
  voiceWorkspace.value = getVoiceWorkspaceId()
  voiceConfigured.value = hasVoiceApiKeyConfigured()
  voiceLabel.value = VOICE_PRESETS.find(v => v.id === getVoice())?.label || getVoice()
})

function close() {
  emit('update:modelValue', false)
}

function save() {
  if (!apiKey.value.trim()) {
    ElMessage.warning('请填写文本对话的 API Key')
    return
  }
  if (!baseUrl.value.trim()) {
    ElMessage.warning('请填写 Base URL')
    return
  }
  setProvider(provider.value)
  setBaseUrl(baseUrl.value.trim())
  setApiKey(apiKey.value.trim())
  setModelName(modelName.value)

  setEmbeddingBaseUrl(embBaseUrl.value.trim())
  setEmbeddingApiKey(embApiKey.value.trim())
  setEmbeddingModel(embModel.value.trim())

  setVoiceApiKey(voiceKey.value.trim())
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
      width="560px"
      align-center
      :close-on-click-modal="false"
      @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="cfg-form">
      <!-- 文本对话配置 -->
      <div class="section-title"><el-icon><Cpu /></el-icon> 文本对话配置</div>

      <div class="field">
        <label class="field-label">模型厂商 <span class="req">*</span></label>
        <el-select v-model="provider" placeholder="请选择厂商" class="full" @change="onProviderChange">
          <el-option v-for="p in PROVIDER_PRESETS" :key="p.id" :label="p.label" :value="p.id" />
        </el-select>
      </div>

      <div class="field">
        <label class="field-label">Base URL <span class="req">*</span></label>
        <el-input v-model="baseUrl" placeholder="例如 https://api.deepseek.com/v1" clearable class="full" />
        <div class="field-tip">已按厂商填入公域地址，如有私域 / 专属端点可直接修改</div>
      </div>

      <div class="field">
        <label class="field-label">API Key <span class="req">*</span></label>
        <el-input
            v-model="apiKey"
            type="password"
            show-password
            clearable
            placeholder="输入所选厂商的 API Key"
            class="full"
        />
      </div>

      <div class="field">
        <label class="field-label">文本模型 <span class="req">*</span></label>
        <el-select v-model="modelName" placeholder="请选择模型" class="full">
          <el-option v-for="m in preset().models" :key="m" :label="m" :value="m" />
        </el-select>
        <div class="field-tip">{{ preset().label }} 仅支持以上两种主流模型</div>
      </div>

      <el-divider />

      <!-- 嵌入模型配置 -->
      <div class="section-title"><el-icon><DataLine /></el-icon> 嵌入模型配置（知识库）</div>

      <div class="field">
        <label class="field-label">嵌入模型 Base URL</label>
        <el-input
            v-model="embBaseUrl"
            placeholder="例如 https://dashscope.aliyuncs.com/compatible-mode/v1"
            clearable
            class="full"
        />
        <div class="field-tip">留空使用默认阿里云百炼兼容模式地址；知识库向量化与检索都用它</div>
      </div>

      <div class="field">
        <label class="field-label">嵌入模型 API Key</label>
        <el-input
            v-model="embApiKey"
            type="password"
            show-password
            clearable
            placeholder="上传 / 检索知识库时必填"
            class="full"
        />
      </div>

      <div class="field">
        <label class="field-label">嵌入模型名称</label>
        <el-input v-model="embModel" placeholder="例如 text-embedding-v3" clearable class="full" />
        <div class="field-tip">当前向量表固定 1024 维，请使用 1024 维的嵌入模型</div>
      </div>

      <el-divider />

      <!-- 语音面试配置（锁死阿里云） -->
      <div class="section-title">
        <el-icon><Headset /></el-icon> 语音面试配置
        <el-popover placement="bottom-end" :width="340" trigger="click">
          <template #reference>
            <button class="help-btn" title="如何获取 API Key">
              <el-icon><QuestionFilled /></el-icon>
            </button>
          </template>
          <div class="guide">
            <div class="guide-title">如何获取语音面试 API Key 与业务空间 ID</div>
            <ol class="guide-steps">
              <li>打开<el-link type="primary" href="https://bailian.console.aliyun.com/" target="_blank">阿里云百炼控制台<i class="el-icon--right"><LinkIcon /></i></el-link>，登录并完成实名认证。</li>
              <li>进入「模型广场」，开通 <b>Qwen-Omni-Realtime</b>（qwen3.8-omni-flash-realtime）模型服务。</li>
              <li>在右上角头像菜单进入「API-Key 管理」，创建一个 API Key 并复制。</li>
              <li>在「业务空间管理」里复制业务空间 ID（形如 ws-xxxxxxxx），与 Key 一起填到下方。</li>
            </ol>
            <div class="guide-tip">
              注：语音链路是「浏览器 → 本服务 → 阿里云」，Key 由后端带入请求头，
              普通 API Key 与 sk-ws- 临时 Key 都可用。
            </div>
          </div>
        </el-popover>
      </div>

      <div class="readonly-row">
        <div class="readonly-item">
          <span class="readonly-label"><el-icon><Lock /></el-icon> 面试平台</span>
          <span class="readonly-value">阿里云百炼</span>
        </div>
        <div class="readonly-item">
          <span class="readonly-label"><el-icon><Lock /></el-icon> 面试模型</span>
          <span class="readonly-value">{{ DEFAULT_OMNI_MODEL }}</span>
        </div>
        <div class="readonly-item">
          <span class="readonly-label"><el-icon><Lock /></el-icon> 音色</span>
          <span class="readonly-value">{{ voiceLabel }}</span>
        </div>
      </div>

      <div class="field">
        <label class="field-label">语音 API Key</label>
        <el-input
            v-model="voiceKey"
            type="password"
            show-password
            clearable
            placeholder="阿里云百炼 API Key"
            class="full"
        />
        <div class="field-tip">
          <el-icon><Key /></el-icon>
          {{ voiceConfigured ? '已配置，将优先使用此 Key' : '未配置，将使用环境变量中的默认 Key' }}
        </div>
      </div>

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
  width: 22px;
  height: 22px;
  padding: 0;
  margin-left: auto;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: #909399;
  font-size: 17px;
  cursor: pointer;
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