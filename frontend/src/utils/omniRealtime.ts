/**
 * 阿里云百炼 Qwen-Omni-Realtime WebSocket 客户端（浏览器端直连，端到端打通）。
 *
 * 职责：连接鉴权 -> session.update -> 触发首问 -> 事件分发。
 * 音频采集/播放由页面层处理，本模块只暴露 sendAudio / commitAudio / onAudio 回调。
 *
 * 注意：浏览器原生 WebSocket 不能自定义 Authorization header，
 * 因此通过 URL 查询参数 api_key 传鉴权（需使用 sk-ws- 开头的 WebSocket 临时 Key）。
 * qwen3.8 系列实时模型必须使用业务空间专属域名 + 带 -realtime 后缀的模型名。
 */

import { getVoice } from '@/utils/chatConfig'

/** 实时语音模型准确名（qwen3.8 系列必须带 -realtime 后缀） */
export const DEFAULT_OMNI_MODEL = 'qwen3.8-omni-flash-realtime'
/** 默认音色常量（单一来源在 chatConfig，重导出供展示用） */
export { DEFAULT_VOICE } from '@/utils/chatConfig'
/** 业务空间专属 WSS 域名：WorkspaceId 来自后端 application.yaml 的 base-url */
const WORKSPACE_ID = 'ws-snlscsj5heo4kuyy'
const DEFAULT_WS_URL = `wss://${WORKSPACE_ID}.cn-beijing.maas.aliyuncs.com/api-ws/v1/realtime`

export interface OmniHandlers {
  onState?: (state: string) => void
  onStatus?: (text: string) => void
  onText?: (delta: string) => void
  onAudio?: (delta: string) => void
  onAudioDone?: () => void
  onError?: (message: string) => void
}

/** 组装面试官提示词：只输出要亲口说的话，不复述简历/JD */
export function buildInstructions(resumeText: string, jd: string): string {
  let base =
    '你是中文 AI 面试官，正在进行一场语音模拟面试。\n' +
    '规则：\n' +
    '1. 只输出你「要亲口对候选人说」的中文内容，每次只问一个问题，简短、专业、友好。\n' +
    '2. 不要复述、朗读、引用或解释下面的简历与岗位要求原文，也不要提到「简历」「JD」「提示词」等字眼。\n' +
    '3. 不要输出任何标签、XML/HTML、JSON、代码、格式说明或内部标记，直接说中文问题。\n' +
    '4. 第一轮先简短问候，再结合候选人背景提第一个问题。'
  if (resumeText && resumeText.trim()) {
    base += '\n\n【候选人简历（仅供你参考，切勿朗读或复述）】\n' + resumeText.trim()
  }
  if (jd && jd.trim()) {
    base += '\n\n【岗位要求（仅供你参考，切勿朗读或复述）】\n' + jd.trim()
  }
  return base
}

/** 构造带 api_key 鉴权的 WSS URL */
export function buildWsUrl(apiKey: string, model: string = DEFAULT_OMNI_MODEL): string {
  const key = encodeURIComponent(apiKey.trim())
  return `${DEFAULT_WS_URL}?model=${encodeURIComponent(model)}&api_key=${key}`
}

export class OmniRealtimeClient {
  private handlers: OmniHandlers
  private socket: WebSocket | null = null
  private instructions = ''
  private sessionRetry = 0
  private textMode = ''
  private commitTimer: ReturnType<typeof setTimeout> | null = null
  private responseRequested = false
  private audioDoneSent = false
  private sendErrorReported = false

  constructor(handlers: OmniHandlers = {}) {
    this.handlers = handlers
  }

  private emit(name: keyof OmniHandlers, ...args: unknown[]) {
    const fn = this.handlers[name]
    if (typeof fn === 'function') {
      (fn as (...a: unknown[]) => void)(...args)
    }
  }

  connect(apiKey: string, instructions: string) {
    this.instructions = instructions || ''
    this.sessionRetry = 0
    this.sendErrorReported = false
    this.audioDoneSent = false
    this.responseRequested = false

    if (!apiKey || !String(apiKey).trim()) {
      this.emit('onError', '未配置 API Key，请先在控制台填写并保存')
      return
    }

    this.emit('onState', 'connecting')
    this.emit('onStatus', '正在连接 AI 面试官…')

    const url = buildWsUrl(apiKey)
    try {
      this.socket = new WebSocket(url)
    } catch (e) {
      this.emit('onError', '连接创建失败：' + ((e as Error)?.message || '未知错误'))
      return
    }
    this.socket.onopen = () => this.onOpen()
    this.socket.onmessage = (e) => this.onMessage(e.data)
    this.socket.onerror = () => this.emit('onError', 'WebSocket 连接错误，请检查 API Key / 网络 / 模型是否开通')
    this.socket.onclose = () => {
      this.emit('onState', 'closed')
    }
  }

  private onOpen() {
    // 服务端会先下发 session.created，收到后再发 session.update
  }

  private onMessage(raw: string) {
    let event: Record<string, any>
    try {
      event = typeof raw === 'string' ? JSON.parse(raw) : raw
    } catch {
      return
    }
    switch (event.type) {
      case 'session.created':
        this.sendSessionUpdate()
        break
      case 'session.updated':
        this.emit('onState', 'connected')
        this.emit('onStatus', '连接成功，AI 面试官正在准备提问')
        this.startInterview()
        break
      case 'error': {
        const message = event.error?.message || '未知错误'
        if (this.sessionRetry === 0 && /session/i.test(message)) {
          this.sessionRetry = 1
          this.sendMinimalSessionUpdate()
        } else {
          this.emit('onError', message)
        }
        break
      }
      case 'input_audio_buffer.speech_started':
        this.emit('onState', 'listening')
        this.emit('onStatus', '正在聆听…')
        break
      case 'input_audio_buffer.speech_stopped':
        this.emit('onState', 'thinking')
        this.emit('onStatus', '正在思考…')
        break
      case 'input_audio_buffer.committed':
        this.requestResponse()
        break
      case 'response.audio.delta':
        this.emit('onState', 'speaking')
        this.emit('onStatus', 'AI 面试官正在提问…')
        this.emit('onAudio', event.delta)
        break
      case 'response.audio_transcript.delta':
        if (this.textMode !== 'text') {
          this.textMode = 'audio_transcript'
          this.emit('onText', event.delta || '')
        }
        break
      case 'response.text.delta':
        if (this.textMode !== 'audio_transcript') {
          this.textMode = 'text'
          this.emit('onText', event.delta || '')
        }
        break
      case 'response.audio.done':
      case 'response.done':
        if (!this.audioDoneSent) {
          this.audioDoneSent = true
          this.emit('onAudioDone')
        }
        break
      default:
        break
    }
  }

  private send(event: Record<string, unknown>) {
    if (!this.socket || this.socket.readyState !== WebSocket.OPEN) return
    try {
      this.socket.send(JSON.stringify(event))
    } catch (e) {
      if (this.sendErrorReported) return
      this.sendErrorReported = true
      this.emit('onError', '发送失败：' + ((e as Error)?.message || ''))
    }
  }

  private sendSessionUpdate() {
    const session = {
      modalities: ['text', 'audio'],
      instructions: this.instructions || '',
      audio: {
        input: {
          format: {
            type: 'pcm',
            sample_rate: 16000,
            sample_format: 's16le',
            channels: 1,
          },
        },
        output: {
          format: { type: 'pcm', sample_rate: 24000 },
          voice: getVoice(),
        },
      },
      input_audio_transcription: { model: 'qwen3-asr-flash-realtime' },
      // Manual 模式：关闭服务端 VAD，由客户端录音结束后 commit
      turn_detection: null,
    }
    this.send({ type: 'session.update', session })
  }

  private sendMinimalSessionUpdate() {
    const session = {
      modalities: ['text', 'audio'],
      instructions: this.instructions || '',
      voice: getVoice(),
      turn_detection: null,
    }
    this.send({ type: 'session.update', session })
  }

  /** 连接成功后发一条文本，让 AI 主动开始面试 */
  private startInterview() {
    this.audioDoneSent = false
    const item = {
      type: 'message',
      role: 'user',
      content: [{ type: 'input_text', text: '请开始面试，先提第一个问题。' }],
    }
    this.send({ type: 'conversation.item.create', item })
    this.send({ type: 'response.create' })
  }

  /** 追加一段 16kHz PCM16 base64 音频（分块多次调用） */
  sendAudio(base64Pcm: string) {
    this.send({ type: 'input_audio_buffer.append', audio: base64Pcm })
  }

  private requestResponse() {
    if (this.responseRequested) return
    this.responseRequested = true
    this.audioDoneSent = false
    if (this.commitTimer) {
      clearTimeout(this.commitTimer)
      this.commitTimer = null
    }
    this.send({ type: 'response.create' })
  }

  /** Manual 模式：提交音频缓冲区，等 committed 后再 response.create */
  commitAudio() {
    this.responseRequested = false
    this.send({ type: 'input_audio_buffer.commit' })
    this.emit('onState', 'thinking')
    this.emit('onStatus', '正在等待 AI 面试官回复…')
    if (this.commitTimer) clearTimeout(this.commitTimer)
    this.commitTimer = setTimeout(() => this.requestResponse(), 1500)
  }

  close() {
    if (this.commitTimer) {
      clearTimeout(this.commitTimer)
      this.commitTimer = null
    }
    if (this.socket) {
      try {
        this.socket.close(1000, 'interview ended')
      } catch {
        /* ignore */
      }
    }
    this.socket = null
  }
}
