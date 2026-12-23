/**
 * 语音面试前端 WSS 客户端：只和后端同源 /api/voice/stream 打交道。
 * 后端负责与云端实时模型通信，前端不接触任何厂商协议细节。
 */

export interface VoiceStartPayload {
  apiKey: string
  workspaceId: string
  model: string
  voice: string
  instructions: string
}

export interface VoiceSocketHandlers {
  onReady?: () => void
  onAssistantStart?: () => void
  onAssistantText?: (delta: string) => void
  onUserText?: (text: string) => void
  onAudio?: (base64: string) => void
  onAudioDone?: () => void
  onThinking?: () => void
  onError?: (message: string) => void
  onClose?: (code: number, reason: string) => void
}

const PING_INTERVAL_MS = 20_000

export class VoiceSocket {
  private socket: WebSocket | null = null
  private pingTimer: ReturnType<typeof setInterval> | null = null
  private readonly handlers: VoiceSocketHandlers

  constructor(handlers: VoiceSocketHandlers = {}) {
    this.handlers = handlers
  }

  isOpen(): boolean {
    return this.socket !== null && this.socket.readyState === WebSocket.OPEN
  }

  connect(token: string, payload: VoiceStartPayload) {
    const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
    const url = `${protocol}://${window.location.host}/api/voice/stream?token=${encodeURIComponent(token)}`

    const socket = new WebSocket(url)
    socket.binaryType = 'arraybuffer'
    this.socket = socket

    socket.onopen = () => {
      socket.send(JSON.stringify({ type: 'start', ...payload }))
      this.startPing()
    }
    socket.onmessage = (event) => this.onMessage(event.data)
    socket.onerror = () => {
      this.handlers.onError?.('语音通道连接失败，请确认后端服务已启动')
    }
    socket.onclose = (event) => {
      this.stopPing()
      this.socket = null
      this.handlers.onClose?.(event.code, event.reason)
    }
  }

  /** 发送一块 16k PCM16（base64），后端转给云端 */
  sendAudio(base64Pcm: string) {
    if (!base64Pcm) return
    this.send({ type: 'audio', audio: base64Pcm })
  }

  /** 说完了，提交本轮音频 */
  commit() {
    this.send({ type: 'commit' })
  }

  /** 打断面试官当前回复 */
  cancel() {
    this.send({ type: 'cancel' })
  }

  /** 结束面试，前后端连接一起关掉 */
  close() {
    this.stopPing()
    const socket = this.socket
    this.socket = null
    if (!socket) return
    try {
      if (socket.readyState === WebSocket.OPEN) {
        socket.send(JSON.stringify({ type: 'stop' }))
      }
      socket.close(1000, 'interview ended')
    } catch {
      /* ignore */
    }
  }

  private send(payload: Record<string, unknown>) {
    if (!this.isOpen()) return
    try {
      this.socket!.send(JSON.stringify(payload))
    } catch {
      /* ignore */
    }
  }

  private startPing() {
    this.stopPing()
    this.pingTimer = setInterval(() => this.send({ type: 'ping' }), PING_INTERVAL_MS)
  }

  private stopPing() {
    if (this.pingTimer) {
      clearInterval(this.pingTimer)
      this.pingTimer = null
    }
  }

  private onMessage(raw: unknown) {
    if (typeof raw !== 'string') return

    let event: Record<string, unknown>
    try {
      event = JSON.parse(raw) as Record<string, unknown>
    } catch {
      return
    }

    const text = (value: unknown) => (typeof value === 'string' ? value : '')

    switch (text(event.type)) {
      case 'ready':
        this.handlers.onReady?.()
        break
      case 'assistant-start':
        this.handlers.onAssistantStart?.()
        break
      case 'assistant-text':
        this.handlers.onAssistantText?.(text(event.delta))
        break
      case 'user-text':
        this.handlers.onUserText?.(text(event.text))
        break
      case 'audio':
        this.handlers.onAudio?.(text(event.delta))
        break
      case 'audio-done':
        this.handlers.onAudioDone?.()
        break
      case 'thinking':
        this.handlers.onThinking?.()
        break
      case 'error':
        this.handlers.onError?.(text(event.message) || '语音服务异常')
        break
      default:
        break
    }
  }
}