/**
 * AI 对话工具（测试阶段：前端直连阿里云）。
 *
 * 职责：
 * 1. 调后端 /api/rag/context 拿 OpenAI 兼容的 messages（RAG 检索 + 历史记忆由后端组装）
 * 2. 用本地环境变量里的 Key 直连阿里云兼容模式 /chat/completions 做流式对话
 *
 * Key 与模型名在工作台填写，存 localStorage，由 chatConfig 统一读写。
 * 后端接口走统一 axios 封装；只有直连阿里云读 SSE 时才用原生 fetch。
 */

import service from '@/utils/request'
import { getApiKey, getModelName } from '@/utils/chatConfig'

/** 与后端 spring.ai.openai.base-url 一致，补上 /v1/chat/completions */
const CHAT_URL = 'https://ws-snlscsj5heo4kuyy.cn-beijing.maas.aliyuncs.com/compatible-mode/v1/chat/completions'
/** 与后端 temperature 一致 */
const TEMPERATURE = 0.8

/**
 * 打字机节奏：每次吐出的字符数、两次之间的间隔(ms)。
 * 调小 → 更慢、打字感更明显；调大 → 更快。
 */
const TYPE_CHARS_PER_TICK = 2
const TYPE_INTERVAL_MS = 18

export interface ChatMessage {
  role: 'system' | 'user' | 'assistant'
  content: string
}

export interface RagContextResult {
  messages: ChatMessage[]
  sources?: Array<{ content: string; score?: number }>
}

/**
 * 调后端组装 RAG 上下文。
 * 后端负责：校验会话归属 -> 按 kbId 检索向量库 -> 读历史记忆 -> 拼 system 防注入提示词。
 * token、data 解包、错误提示都由 request.ts 拦截器统一处理。
 */
export function fetchRagContext(
  sessionId: string,
  kbId: number | null,
  question: string,
  signal?: AbortSignal
): Promise<RagContextResult> {
  return service.post('/api/rag/context', { sessionId, kbId, question }, { signal }) as any
}

/**
 * 打字机节奏控制器。
 * 模型可能瞬间返回大量 token，直接渲染会"一次性全出"、看不到流式效果；
 * 这里把收到的文本放进队列，按固定间隔匀速吐给界面，形成打字机观感。
 */
function createTypewriter(onToken: (delta: string) => void) {
  const queue: string[] = []
  let timer: number | null = null

  const pump = () => {
    if (queue.length === 0) {
      if (timer !== null) {
        clearInterval(timer)
        timer = null
      }
      return
    }
    let chunk = ''
    for (let i = 0; i < TYPE_CHARS_PER_TICK && queue.length > 0; i++) {
      chunk += queue.shift()
    }
    onToken(chunk)
  }

  return {
    push(text: string) {
      if (!text) return
      for (const ch of text) queue.push(ch)
      if (timer === null) {
        timer = window.setInterval(pump, TYPE_INTERVAL_MS)
      }
    },
    /** 流读完后把队列剩余字符匀速吐完，避免丢字 */
    async drain() {
      while (queue.length > 0) {
        pump()
        await new Promise<void>(resolve => setTimeout(resolve, TYPE_INTERVAL_MS))
      }
      if (timer !== null) {
        clearInterval(timer)
        timer = null
      }
    }
  }
}

/**
 * 直连阿里云兼容模式，流式对话。
 * 逐块读取 SSE，正文经打字机匀速回调 onToken，返回完整正文（不含思考链）。
 */
export async function streamAliyunChat(
  messages: ChatMessage[],
  onToken: (delta: string) => void,
  signal?: AbortSignal
): Promise<string> {
  const apiKey = getApiKey()
  if (!apiKey) {
    throw new Error('未配置 API Key，请在工作台填写')
  }
  const model = getModelName()
  const resp = await fetch(CHAT_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${apiKey}`
    },
    body: JSON.stringify({
      model,
      messages,
      temperature: TEMPERATURE,
      stream: true
    }),
    signal
  })
  if (!resp.ok || !resp.body) {
    const detail = await resp.text().catch(() => '')
    throw new Error(`AI 请求失败: HTTP ${resp.status} ${detail.slice(0, 200)}`)
  }

  const reader = resp.body.getReader()
  const decoder = new TextDecoder('utf-8')
  const typewriter = createTypewriter(onToken)
  let buffer = ''
  let full = ''
  let networkChunks = 0
  const netStart = performance.now()

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    networkChunks++
    buffer += decoder.decode(value, { stream: true })
    // SSE 以空行分隔事件，逐行解析 data: 前缀
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      const trimmed = line.trim()
      if (!trimmed.startsWith('data:')) continue
      const payload = trimmed.slice(5).trim()
      if (!payload || payload === '[DONE]') continue
      try {
        const json = JSON.parse(payload)
        // 只取正文 content；推理模型的 reasoning_content 思考链忽略，不显示也不落库
        const delta = json?.choices?.[0]?.delta?.content
        if (typeof delta === 'string' && delta.length) {
          full += delta
          typewriter.push(delta)
        }
      } catch {
        // 忽略无法解析的片段，继续读后续流
      }
    }
  }
  await typewriter.drain()
  console.info(
    `[aiChat] 网络层: ${networkChunks} 个数据块 / ${Math.round(performance.now() - netStart)}ms 收完，正文 ${full.length} 字`
  )
  return full
}

/**
 * 高层编排：组装上下文 -> 流式问答 -> 回调增量 -> 返回完整回答与引用来源。
 * vue 组件只需调用本函数并处理增量渲染，不接触 AI 协议细节。
 */
export async function askAi(
  params: { sessionId: string; kbId: number | null; question: string },
  onToken: (delta: string) => void,
  signal?: AbortSignal
): Promise<{ answer: string; sources: RagContextResult['sources'] }> {
  const t0 = performance.now()
  const context = await fetchRagContext(params.sessionId, params.kbId, params.question, signal)
  const t1 = performance.now()
  let firstTokenAt = 0
  const answer = await streamAliyunChat(context.messages, (delta) => {
    if (!firstTokenAt) firstTokenAt = performance.now()
    onToken(delta)
  }, signal)
  const t2 = performance.now()
  console.info(
    `[aiChat] 阶段耗时: 后端RAG上下文 ${Math.round(t1 - t0)}ms | 首Token(TTFT) ${Math.round(firstTokenAt - t1)}ms | 流式总时长 ${Math.round(t2 - t1)}ms`
  )
  return { answer, sources: context.sources }
}
