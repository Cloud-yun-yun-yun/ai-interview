/**
 * 全局模型配置：厂商 / Base URL / API Key / 文本模型 / 嵌入模型 / 语音配置。
 *
 * 只在工作台（模型配置弹窗）写入，聊天页与语音页读取，用 localStorage 共享即可，
 * 无需引入 Pinia；跨组件、跨刷新都生效。
 *
 * 所有配置都由前端持有，随请求一起发给后端；后端不落库、不写死任何 Key。
 */

const KEY_PROVIDER = 'chat_provider'
const KEY_BASE_URL = 'chat_base_url'
const KEY_API = 'chat_api_key'
const KEY_MODEL = 'chat_model_name'
const KEY_EMB_BASE_URL = 'embedding_base_url'
const KEY_EMB_API = 'embedding_api_key'
const KEY_EMB_MODEL = 'embedding_model_name'
const KEY_VOICE_API = 'voice_api_key'
const KEY_VOICE_WORKSPACE = 'voice_workspace_id'
const KEY_VOICE = 'voice_name'

/** 音色预设：Qwen3.8-Omni-Flash-Realtime 支持的典型音色，默认 Tina */
export interface VoicePreset {
  id: string
  label: string
  desc: string
}
export const VOICE_PRESETS: VoicePreset[] = [
  { id: 'Tina', label: '甜甜 Tina', desc: '温暖甜美，默认音色' },
  { id: 'Cici', label: '茜茜 Cici', desc: '活泼清亮的邻家女孩' },
  { id: 'Ryan', label: 'Ryan', desc: '沉稳有力，戏剧感男声' },
  { id: 'Katerina', label: 'Katerina', desc: '成熟知性，富有节奏' }
]
export const DEFAULT_VOICE = 'Tina'

/** 单个厂商预设（只保留阿里云百炼与 DeepSeek） */
export interface ProviderPreset {
  id: string
  /** 下拉显示名 */
  label: string
  /** 默认 Base URL（公域，用户可改为私域） */
  defaultBaseUrl: string
  /** 该厂商允许选择的两种主流文本模型 */
  models: [string, string]
}

export const PROVIDER_PRESETS: ProviderPreset[] = [
  {
    id: 'aliyun',
    label: '阿里云百炼',
    defaultBaseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    models: ['qwen3.7-flash', 'qwen3.7-max']
  },
  {
    id: 'deepseek',
    label: 'DeepSeek',
    defaultBaseUrl: 'https://api.deepseek.com/v1',
    models: ['deepseek-v4.1-flash', 'deepseek-v4.1-pro']
  }
]

export const DEFAULT_PROVIDER = PROVIDER_PRESETS[1].id

/** 嵌入模型默认值（阿里云百炼文本向量模型，1024 维） */
export const DEFAULT_EMBEDDING_BASE_URL = 'https://dashscope.aliyuncs.com/compatible-mode/v1'
export const DEFAULT_EMBEDDING_MODEL = 'text-embedding-v3'
export const EMBEDDING_DIMENSIONS = 1024

/** 根据厂商 id 找预设，找不到时回退默认 */
export function getProviderPreset(id: string): ProviderPreset {
  return PROVIDER_PRESETS.find(p => p.id === id) || PROVIDER_PRESETS[1]
}

/** 当前文本模型 id（deepseek） */
export function getProvider(): string {
  return localStorage.getItem(KEY_PROVIDER) || DEFAULT_PROVIDER
}
export function setProvider(value: string) {
  if (value) localStorage.setItem(KEY_PROVIDER, value)
}

/** 当前 Base URL：未配置时用厂商预设默认；已配置则用用户值 */
export function getBaseUrl(): string {
  const saved = localStorage.getItem(KEY_BASE_URL)
  if (saved && saved.trim()) return saved.trim()
  return getProviderPreset(getProvider()).defaultBaseUrl
}
export function setBaseUrl(value: string) {
  if (value && value.trim()) localStorage.setItem(KEY_BASE_URL, value.trim())
  else localStorage.removeItem(KEY_BASE_URL)
}

/** 默认文本模型：跟随当前厂商的第一个预设 */
export function getDefaultModel(providerId: string = getProvider()): string {
  return getProviderPreset(providerId).models[0]
}

export function getApiKey(): string {
  return localStorage.getItem(KEY_API) || ''
}
export function setApiKey(value: string) {
  if (value) localStorage.setItem(KEY_API, value)
  else localStorage.removeItem(KEY_API)
}

export function getModelName(): string {
  return localStorage.getItem(KEY_MODEL) || getDefaultModel()
}
export function setModelName(value: string) {
  if (value) localStorage.setItem(KEY_MODEL, value)
  else localStorage.removeItem(KEY_MODEL)
}

/** 拼接 OpenAI 兼容的 chat/completions 完整地址，去掉 base-url 尾部斜杠 */
export function getChatEndpoint(): string {
  return `${getBaseUrl().replace(/\/+$/, '')}/chat/completions`
}

/** 是否已配置文本对话 Key（kbChat 提交前校验用） */
export function hasChatApiKey(): boolean {
  return !!(localStorage.getItem(KEY_API) || '').trim()
}

/** 对话模型请求参数：随每轮提问发给后端，后端只做代理 */
export interface ModelPayload {
  baseUrl: string
  apiKey: string
  model: string
  dimensions?: number
}

export function getChatModelPayload(): ModelPayload {
  return {
    baseUrl: getBaseUrl(),
    apiKey: getApiKey().trim(),
    model: getModelName()
  }
}

// ==================== 嵌入模型（知识库向量化 / 检索） ====================

export function getEmbeddingBaseUrl(): string {
  const saved = localStorage.getItem(KEY_EMB_BASE_URL)
  return saved && saved.trim() ? saved.trim() : DEFAULT_EMBEDDING_BASE_URL
}
export function setEmbeddingBaseUrl(value: string) {
  if (value && value.trim()) localStorage.setItem(KEY_EMB_BASE_URL, value.trim())
  else localStorage.removeItem(KEY_EMB_BASE_URL)
}

export function getEmbeddingApiKey(): string {
  return localStorage.getItem(KEY_EMB_API) || ''
}
export function setEmbeddingApiKey(value: string) {
  if (value) localStorage.setItem(KEY_EMB_API, value)
  else localStorage.removeItem(KEY_EMB_API)
}

export function getEmbeddingModel(): string {
  const saved = localStorage.getItem(KEY_EMB_MODEL)
  return saved && saved.trim() ? saved.trim() : DEFAULT_EMBEDDING_MODEL
}
export function setEmbeddingModel(value: string) {
  if (value && value.trim()) localStorage.setItem(KEY_EMB_MODEL, value.trim())
  else localStorage.removeItem(KEY_EMB_MODEL)
}

/** 嵌入模型是否配置完整（知识库上传 / 检索前校验） */
export function hasEmbeddingConfig(): boolean {
  return !!getEmbeddingApiKey().trim()
}

export function getEmbeddingPayload(): ModelPayload {
  return {
    baseUrl: getEmbeddingBaseUrl(),
    apiKey: getEmbeddingApiKey().trim(),
    model: getEmbeddingModel(),
    dimensions: EMBEDDING_DIMENSIONS
  }
}

// ==================== 语音面试 ====================

/** 语音面试 API Key：优先读界面配置的 localStorage，未配置时回退到 .env.local 的环境变量 */
export function getVoiceApiKey(): string {
  const configured = localStorage.getItem(KEY_VOICE_API)
  if (configured && configured.trim()) return configured.trim()
  return (import.meta.env.VITE_ALIYUN_APIKEY as string) || ''
}
export function setVoiceApiKey(value: string) {
  if (value) localStorage.setItem(KEY_VOICE_API, value)
  else localStorage.removeItem(KEY_VOICE_API)
}
export function hasVoiceApiKeyConfigured(): boolean {
  return !!(localStorage.getItem(KEY_VOICE_API) || '').trim()
}

/** 百炼业务空间 ID（实时语音 WSS 专属域名前缀，形如 ws-xxxxxxxx） */
export function getVoiceWorkspaceId(): string {
  return localStorage.getItem(KEY_VOICE_WORKSPACE) || ''
}
export function setVoiceWorkspaceId(value: string) {
  if (value && value.trim()) localStorage.setItem(KEY_VOICE_WORKSPACE, value.trim())
  else localStorage.removeItem(KEY_VOICE_WORKSPACE)
}

/** 当前面试官音色：准备页可切换，未配置时为默认 Tina */
export function getVoice(): string {
  return localStorage.getItem(KEY_VOICE) || DEFAULT_VOICE
}
export function setVoice(value: string) {
  if (value && value !== DEFAULT_VOICE) localStorage.setItem(KEY_VOICE, value)
  else localStorage.removeItem(KEY_VOICE)
}