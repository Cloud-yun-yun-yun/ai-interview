/**
 * 全局对话配置：API Key 与模型名称。
 * 只在工作台写入、aiChat 读取两个消费点，用 localStorage 共享即可，
 * 无需引入 Pinia；跨组件、跨刷新都生效。
 */

const KEY_API = 'chat_api_key'
const KEY_MODEL = 'chat_model_name'

/** 默认模型：与后端 application.yaml / 直连端点保持一致 */
export const DEFAULT_MODEL = 'deepseek-v4.1-flash'

export function getApiKey(): string {
  return localStorage.getItem(KEY_API) || ''
}

export function setApiKey(value: string) {
  if (value) localStorage.setItem(KEY_API, value)
  else localStorage.removeItem(KEY_API)
}

export function getModelName(): string {
  return localStorage.getItem(KEY_MODEL) || DEFAULT_MODEL
}

export function setModelName(value: string) {
  if (value) localStorage.setItem(KEY_MODEL, value)
  else localStorage.removeItem(KEY_MODEL)
}
