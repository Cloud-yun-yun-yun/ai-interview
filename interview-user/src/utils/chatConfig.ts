/**
 * 全局模型配置（只支持阿里云百炼）：文本对话 / 文本向量 / 全模态实时语音。
 *
 * 用户端已去掉登录：浏览器 localStorage 只保存服务端下发的 access_token（登录记忆），
 * API Key / 业务空间 ID 加密存储在服务端 user_model_config 表，页面启动时凭 token 拉取到内存，
 * 不在浏览器持久化保存 Key。无 token 时首次保存配置由后端创建记录并返回 token。
 */
import service from '@/utils/request'

const KEY_TOKEN = 'client_token'
const KEY_VOICE = 'voice_name'

/** 清除旧版本遗留在浏览器的明文模型配置，避免继续落盘 */
const LEGACY_KEYS = [
  'token',
  'chat_api_key', 'chat_model_name', 'voice_workspace_id',
  'voice_api_key', 'embedding_api_key', 'embedding_base_url',
  'embedding_model_name', 'chat_base_url', 'chat_provider'
]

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

export interface UserModelConfigVO {
  token: string
  apiKey: string
  keyMask: string
  workspaceId: string
  chatModel: string
  voice: string
}

/** 内存态配置：每次刷新页面后凭 token 从服务端拉取，不写入 localStorage */
const state = {
  apiKey: '',
  keyMask: '',
  workspaceId: '',
  chatModel: DEFAULT_CHAT_MODEL as string,
  voice: (localStorage.getItem(KEY_VOICE) || DEFAULT_VOICE) as string,
}

function applyConfig(vo: UserModelConfigVO | null) {
  if (!vo) {
    state.apiKey = ''
    state.keyMask = ''
    state.workspaceId = ''
    state.chatModel = DEFAULT_CHAT_MODEL
    return
  }
  state.apiKey = vo.apiKey || ''
  state.keyMask = vo.keyMask || ''
  state.workspaceId = vo.workspaceId || ''
  state.chatModel = vo.chatModel || DEFAULT_CHAT_MODEL
  if (vo.voice) state.voice = vo.voice
}

export function getClientToken(): string {
  return (localStorage.getItem(KEY_TOKEN) || '').trim()
}

function setClientToken(token: string) {
  if (token && token.trim()) localStorage.setItem(KEY_TOKEN, token.trim())
  else localStorage.removeItem(KEY_TOKEN)
}

/** 启动 / 进入自助面试时拉取服务端配置；无 token 或拉取失败则视为未配置 */
export async function loadUserConfig(): Promise<void> {
  LEGACY_KEYS.forEach(k => localStorage.removeItem(k))
  const token = getClientToken()
  if (!token) {
    applyConfig(null)
    return
  }
  try {
    const vo = await service.get('/api/user/model-config', { silentError: true } as any) as unknown as UserModelConfigVO | null
    if (vo && vo.token) {
      applyConfig(vo)
    } else {
      applyConfig(null)
    }
  } catch (e) {
    console.warn('[chatConfig] 拉取服务端模型配置失败：', e)
    applyConfig(null)
  }
}

/** 保存配置到服务端：只传 API Key 与业务空间 ID，首次保存响应带回 token 写入本地作为登录记忆 */
export async function saveUserConfig(payload: {
  apiKey?: string
  workspaceId: string
}): Promise<UserModelConfigVO> {
  const vo = await service.post('/api/user/model-config', payload) as unknown as UserModelConfigVO
  if (vo?.token) setClientToken(vo.token)
  applyConfig(vo)
  return vo
}

export interface ModelConfigTestVO {
  ok: boolean
  message: string
  latencyMs?: number
}

/** 测试连通性：复用后端管理端 WSS 握手逻辑，Key / 业务空间留空时回退服务端已存配置 */
export async function testUserConfig(payload: {
  apiKey?: string
  workspaceId?: string
}): Promise<ModelConfigTestVO> {
  return await service.post('/api/user/model-config/test', payload, { silentError: true } as any) as unknown as ModelConfigTestVO
}

export function getApiKey(): string {
  return state.apiKey
}
export function hasApiKey(): boolean {
  return !!state.apiKey
}
export function getKeyMask(): string {
  return state.keyMask
}

export function getModelName(): string {
  return (CHAT_MODELS as readonly string[]).includes(state.chatModel) ? state.chatModel : DEFAULT_CHAT_MODEL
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

// ==================== 文本向量 ====================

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

/** 语音面试 API Key：与文本 / 向量共用同一个 Key */
export function getVoiceApiKey(): string {
  return getApiKey()
}
export function hasVoiceApiKeyConfigured(): boolean {
  return !!getApiKey()
}

/** 百炼业务空间 ID（实时语音 WSS 专属域名前缀，形如 ws-xxxxxxxx） */
export function getVoiceWorkspaceId(): string {
  return state.workspaceId
}

/** 当前面试官音色：准备页可切换，未配置时为默认 Tina */
export function getVoice(): string {
  return state.voice || DEFAULT_VOICE
}
export function setVoice(value: string) {
  if (value) {
    state.voice = value
    if (value !== DEFAULT_VOICE) localStorage.setItem(KEY_VOICE, value)
    else localStorage.removeItem(KEY_VOICE)
  }
}