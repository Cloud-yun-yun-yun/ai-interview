<script setup lang="ts">
/**
 * 统一模型配置弹窗。
 * 上半部分：文本对话配置（厂商 / Base URL / API Key / 文本模型，随厂商联动，每家两种模型）。
 * 下半部分：语音面试配置（暂只支持阿里云，面试模型与音色锁死，仅 Key 可填 + 申请指引）。
 * 不含温度、嵌入向量化模型。
 */
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Key, Cpu, Headset, QuestionFilled, Link as LinkIcon, Lock
} from '@element-plus/icons-vue'
import {
  PROVIDER_PRESETS, getProvider, setProvider,
  getBaseUrl, setBaseUrl, getApiKey, setApiKey, getModelName, setModelName,
  getVoiceApiKey, setVoiceApiKey, hasVoiceApiKeyConfigured,
  getVoice, VOICE_PRESETS
} from '@/utils/chatConfig'
import { DEFAULT_OMNI_MODEL } from '@/utils/omniRealtime'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()

// 表单字段
const provider = ref(getProvider())
const baseUrl = ref(getBaseUrl())
const apiKey = ref(getApiKey())
const modelName = ref(getModelName())
const voiceKey = ref(getVoiceApiKey())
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
  voiceKey.value = getVoiceApiKey()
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
  if (voiceKey.value.trim()) {
    setVoiceApiKey(voiceKey.value.trim())
  } else {
    setVoiceApiKey('')
  }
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
            <div class="guide-title">如何获取语音面试 API Key</div>
            <ol class="guide-steps">
              <li>打开<el-link type="primary" href="https://bailian.console.aliyun.com/" target="_blank">阿里云百炼控制台<i class="el-icon--right"><LinkIcon /></i></el-link>，登录并完成实名认证。</li>
              <li>进入「模型广场」，开通 <b>Qwen-Omni-Realtime</b>（qwen3.8-omni-flash-realtime）模型服务。</li>
              <li>在右上角头像菜单进入「API-Key 管理」，创建一个 API Key 并复制。</li>
              <li>将 Key 粘贴到下方输入框，点击保存即可开始语音面试。</li>
            </ol>
            <div class="guide-tip">
              注：浏览器直连实时语音需支持 WebSocket 的 Key（sk-ws- 开头）。若用普通 Key 连接失败，请通过服务端换取临时 Key。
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
            placeholder="阿里云百炼 API Key（支持 WebSocket，sk-ws- 开头）"
            class="full"
        />
        <div class="field-tip">
          <el-icon><Key /></el-icon>
          {{ voiceConfigured ? '已配置，将优先使用此 Key' : '未配置，将使用环境变量中的默认 Key' }}
        </div>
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
