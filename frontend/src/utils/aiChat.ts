/**
 * AI 对话工具：所有模型调用都走后端 SSE 代理。
 *
 * 流程：POST /api/user/rag/chat/stream（带 chatModel / embeddingModel / kbId / sessionId / question）
 *   -> 后端检索 + 拼提示词 + 代理调用对话模型
 *   -> SSE 回推 sources / delta / done / error
 * 前端不直连任何厂商，Key 只在请求体里出现一次。
 */

import { getChatModelPayload, getEmbeddingPayload } from '@/utils/chatConfig'

export interface ChatMessage {
  role: 'system' | 'user' | 'assistant'
  content: string
}

export interface RagSource {
  content: string
  score?: number
}

/**
 * 打字机节奏：每次吐出的字符数、两次之间的间隔(ms)。
 * 调小 → 更慢、打字感更明显；调大 → 更快。
 */
const TYPE_CHARS_PER_TICK = 2
const TYPE_INTERVAL_MS = 18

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

/** 解析一行 SSE 里的 data 载荷 */
function parseSseLine(line: string): string | null {
  const trimmed = line.trim()
  if (!trimmed.startsWith('data:')) return null
  const payload = trimmed.slice(5).trim()
  return payload ? payload : null
}

/**
 * 高层编排：一轮问答，后端流式返回。
 * onToken 收到正文增量；返回完整回答与引用来源。
 */
export async function askAi(
  params: { sessionId: string; kbId: number | null; question: string },
  onToken: (delta: string) => void,
  signal?: AbortSignal
): Promise<{ answer: string; sources: RagSource[] }> {
  const token = localStorage.getItem('token') || ''
  const resp = await fetch('/api/user/rag/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({
      sessionId: params.sessionId,
      question: params.question,
      knowledgeBaseId: params.kbId,
      chatModel: getChatModelPayload(),
      embeddingModel: getEmbeddingPayload()
    }),
    signal
  })

  if (!resp.ok || !resp.body) {
    const detail = await resp.text().catch(() => '')
    let message = `AI 请求失败: HTTP ${resp.status}`
    try {
      const parsed = JSON.parse(detail)
      if (parsed?.msg) message = parsed.msg
    } catch {
      if (detail) message = `${message} ${detail.slice(0, 200)}`
    }
    throw new Error(message)
  }

  const reader = resp.body.getReader()
  const decoder = new TextDecoder('utf-8')
  const typewriter = createTypewriter(onToken)
  let buffer = ''
  let full = ''
  let sources: RagSource[] = []

  const handlePayload = (payload: string) => {
    let event: any
    try {
      event = JSON.parse(payload)
    } catch {
      return
    }
    switch (event?.type) {
      case 'sources':
        sources = Array.isArray(event.sources) ? event.sources : []
        break
      case 'delta': {
        const delta = typeof event.content === 'string' ? event.content : ''
        if (delta) {
          full += delta
          typewriter.push(delta)
        }
        break
      }
      case 'error':
        throw new Error(event.message || '对话失败')
      default:
        break
    }
  }

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      const payload = parseSseLine(line)
      if (payload) handlePayload(payload)
    }
  }
  const tail = parseSseLine(buffer)
  if (tail) handlePayload(tail)

  await typewriter.drain()
  return { answer: full, sources }
}