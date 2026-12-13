/**
 * 全局模型配置：厂商 / Base URL / API Key / 文本模型 / 语音 Key。
 *
 * 只在工作台写入、aiChat 与语音页读取，用 localStorage 共享即可，
 * 无需引入 Pinia；跨组件、跨刷新都生效。
 *
 * 厂商与模型为「预设二选一」，Base URL 给默认值但允许用户改成私域地址。
 */

const KEY_PROVIDER = 'chat_provider'
const KEY_BASE_URL = 'chat_base_url'
const KEY_API = 'chat_api_key'
const KEY_MODEL = 'chat_model_name'
const KEY_VOICE_API = 'voice_api_key'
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

/** 单个厂商预设 */
export interface ProviderPreset {
  id: string
  /** 下拉显示名 */
  label: string
  /** 默认 Base URL（公域，用户可改为私域） */
  defaultBaseUrl: string
  /** 该厂商允许选择的两种主流文本模型 */
  models: [string, string]
}

/** 四家厂商预设：每家只允许两种主流文本模型 */
export const PROVIDER_PRESETS: ProviderPreset[] = [
  {
    id: 'aliyun',
    label: '阿里云百炼',
    defaultBaseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    models: ['qwen3.8-flash', 'qwen3.8-max']
  },
  {
    id: 'deepseek',
    label: 'DeepSeek',
    defaultBaseUrl: 'https://api.deepseek.com/v1',
    models: ['deepseek-v4-pro', 'deepseek-v4-flash']
  },
  {
    id: 'kimi',
    label: 'Kimi（月之暗面）',
    defaultBaseUrl: 'https://api.moonshot.cn/v1',
    models: ['kimi-k2.5', 'kimi-k2']
  },
  {
    id: 'hunyuan',
    label: '腾讯混元',
    defaultBaseUrl: 'https://api.hunyuan.cloud.tencent.com/v1',
    models: ['hunyuan-turbos-latest', 'hunyuan-t1-latest']
  }
]

export const DEFAULT_PROVIDER = PROVIDER_PRESETS[1].id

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

/** 当前面试官音色：准备页可切换，未配置时为默认 Tina */
export function getVoice(): string {
  return localStorage.getItem(KEY_VOICE) || DEFAULT_VOICE
}
export function setVoice(value: string) {
  if (value && value !== DEFAULT_VOICE) localStorage.setItem(KEY_VOICE, value)
  else localStorage.removeItem(KEY_VOICE)
}
