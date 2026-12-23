/**
 * 全局模型配置（只支持阿里云百炼）：文本对话 / 文本向量 / 全模态实时语音。
 *
 * 三类模型共用同一个 Base URL 与同一个 API Key，只额外保存：
 *   - 文本模型名（二选一）
 *   - 百炼业务空间 ID（实时语音 WSS 专属域名前缀）
 *   - 面试音色（准备页选择）
 *
 * 所有配置都由前端持有，随请求一起发给后端；后端不落库、不写死任何 Key。
 */

const KEY_API = 'chat_api_key'
const KEY_MODEL = 'chat_model_name'
const KEY_VOICE_WORKSPACE = 'voice_workspace_id'
const KEY_VOICE = 'voice_name'

/** 兼容旧版本分开保存的三个 Key，首次读取时合并到统一 Key 上 */
const LEGACY_KEYS = ['voice_api_key', 'embedding_api_key', 'embedding_base_url', 'embedding_model_name', 'chat_base_url', 'chat_provider']

/** 阿里云百炼 OpenAI 兼容模式地址 */
export const ALIYUN_BASE_URL = 'https://dashscope.aliyuncs.com/compatible-mode/v1'

/** 可选的文本对话模型（只保留百炼两种主流模型） */
export const CHAT_MODELS = ['qwen3.7-flash', 'qwen3.7-max'] as const

/** 文本向量模型固定（向量表 1024 维，不可切换） */
export const EMBEDDING_MODEL = 'text-embedding-v3'
export const EMBEDDING_DIMENSIONS = 1024

export const DEFAULT_CHAT_MODEL = CHAT_MODELS[0]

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

/** 统一 API Key：文本 / 向量 / 语音共用，旧版本的分项 Key 直接迁移过来 */
export function getApiKey(): string {
  const saved = localStorage.getItem(KEY_API)
  if (saved && saved.trim()) return saved.trim()
  for (const legacy of ['voice_api_key', 'embedding_api_key']) {
    const value = (localStorage.getItem(legacy) || '').trim()
    if (value) return value
  }
  return ''
}
export function setApiKey(value: string) {
  if (value && value.trim()) localStorage.setItem(KEY_API, value.trim())
  else localStorage.removeItem(KEY_API)
  LEGACY_KEYS.forEach(k => localStorage.removeItem(k))
}

export function hasApiKey(): boolean {
  return !!getApiKey()
}

export function getModelName(): string {
  const saved = localStorage.getItem(KEY_MODEL)
  return saved && (CHAT_MODELS as readonly string[]).includes(saved) ? saved : DEFAULT_CHAT_MODEL
}
export function setModelName(value: string) {
  if (value) localStorage.setItem(KEY_MODEL, value)
  else localStorage.removeItem(KEY_MODEL)
}

/** 拼接 OpenAI 兼容的 chat/completions 完整地址 */
export function getChatEndpoint(): string {
  return `${ALIYUN_BASE_URL.replace(/\/+$/, '')}/chat/completions`
}

/** 对话模型请求参数：随每轮提问发给后端，后端只做代理 */
export interface ModelPayload {
  baseUrl: string
  apiKey: string
  model: string
  dimensions?: number
}

/** 是否已配置 API Key（kbChat 提交前校验用） */
export function hasChatApiKey(): boolean {
  return hasApiKey()
}

export function getChatModelPayload(): ModelPayload {
  return {
    baseUrl: ALIYUN_BASE_URL,
    apiKey: getApiKey(),
    model: getModelName()
  }
}

// ==================== 文本向量（知识库向量化 / 检索） ====================

/** 向量模型固定为 text-embedding-v3，与文本模型共用同一个 Key */
export function hasEmbeddingConfig(): boolean {
  return hasApiKey()
}

export function getEmbeddingPayload(): ModelPayload {
  return {
    baseUrl: ALIYUN_BASE_URL,
    apiKey: getApiKey(),
    model: EMBEDDING_MODEL,
    dimensions: EMBEDDING_DIMENSIONS
  }
}

// ==================== 全模态实时语音 ====================

/** 语音面试 API Key：与文本 / 向量共用，未填写时回退到 .env.local 的环境变量 */
export function getVoiceApiKey(): string {
  const configured = getApiKey()
  if (configured) return configured
  return (import.meta.env.VITE_ALIYUN_APIKEY as string) || ''
}
export function hasVoiceApiKeyConfigured(): boolean {
  return !!getApiKey()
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