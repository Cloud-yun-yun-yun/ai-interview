/**
 * 语音面试音频工具（浏览器 Web Audio API）
 * 上行：16kHz / 16bit / mono 裸 PCM，base64 后分块 sendAudio
 * 下行：24kHz / 16bit / mono 裸 PCM，逐块流式无缝播放
 */

/** ArrayBuffer -> base64（浏览器用 btoa，分块避免栈溢出） */
function arrayBufferToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer)
  let binary = ''
  const chunk = 0x8000
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk))
  }
  return btoa(binary)
}

/** base64 -> Uint8Array */
export function base64ToBytes(base64: string): Uint8Array {
  const binary = atob(base64)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes
}

export interface RecorderHandlers {
  onStart?: () => void
  onStop?: (base64Pcm: string) => void
  onError?: (message: string) => void
}

/**
 * 创建录音器（点击说话 -> 再点结束）。
 * 用 ScriptProcessorNode 采集 16kHz 单声道 PCM16，结束时合并为一段 base64 整段上传。
 */
export async function createRecorder(handlers: RecorderHandlers) {
  let ctx: AudioContext | null = null
  let stream: MediaStream | null = null
  let processor: ScriptProcessorNode | null = null
  let source: MediaStreamAudioSourceNode | null = null
  let chunks: Float32Array[] = []
  let recording = false

  const Ctor = window.AudioContext || (window as any).webkitAudioContext
  if (!Ctor) {
    handlers.onError?.('当前浏览器不支持音频采集')
    return { start: async () => {}, stop: () => {}, isRecording: () => false, getStream: (): MediaStream | null => null }
  }

  stream = await navigator.mediaDevices.getUserMedia({
    audio: {
      sampleRate: 16000,
      channelCount: 1,
      echoCancellation: true,
      noiseSuppression: true,
    },
  })

  return {
    isRecording: () => recording,
    /** 暴露底层麦克风流：企业面试录像（MediaRecorder）需要复用它作为音轨 */
    getStream: (): MediaStream | null => stream,
    async start() {
      if (recording) return
      ctx = new Ctor()
      if (ctx.state === 'suspended') await ctx.resume()
      chunks = []
      source = ctx.createMediaStreamSource(stream!)
      // 4096 采样缓冲；请求 1 声道，输出静音（不回连 destination 避免啸叫）
      processor = ctx.createScriptProcessor(4096, 1, 1)
      processor.onaudioprocess = (e) => {
        if (!recording) return
        const data = e.inputBuffer.getChannelData(0)
        chunks.push(new Float32Array(data))
      }
      source.connect(processor)
      // ScriptProcessorNode 必须连到 destination 才会触发 onaudioprocess
      const silentGain = ctx.createGain()
      silentGain.gain.value = 0
      processor.connect(silentGain)
      silentGain.connect(ctx.destination)
      recording = true
      handlers.onStart?.()
    },
    stop() {
      if (!recording) return
      recording = false
      try {
        processor?.disconnect()
        source?.disconnect()
        processor = null
        source = null
      } catch {
        /* ignore */
      }
      // 合并所有 Float32 块 -> PCM16 -> base64
      if (!chunks.length) {
        handlers.onStop?.('')
        return
      }
      const total = chunks.reduce((n, c) => n + c.length, 0)
      const pcm = new Int16Array(total)
      let p = 0
      for (const c of chunks) {
        for (let i = 0; i < c.length; i++) {
          let s = Math.max(-1, Math.min(1, c[i]))
          pcm[p++] = s < 0 ? s * 0x8000 : s * 0x7fff
        }
      }
      handlers.onStop?.(arrayBufferToBase64(pcm.buffer))
    },
  }
}

/** base64 PCM 分块上传：每块 4268 字符（约 3200 字节），批间让出主线程 */
export function sendPcmInChunks(
  sendAudio: (base64: string) => void,
  base64: string,
  onProgress?: (sent: number, total: number) => void
): Promise<number> {
  const chunkChars = 4268
  const batch = 16
  if (!base64) return Promise.resolve(0)
  const total = Math.ceil(base64.length / chunkChars)
  return new Promise((resolve) => {
    let offset = 0
    let sent = 0
    const sendBatch = () => {
      for (let n = 0; n < batch && offset < base64.length; n++, offset += chunkChars) {
        sendAudio(base64.slice(offset, offset + chunkChars))
        sent++
      }
      onProgress?.(sent, total)
      if (offset < base64.length) setTimeout(sendBatch, 12)
      else resolve(sent)
    }
    sendBatch()
  })
}

/**
 * 24kHz PCM16 流式播放器：收到一个 delta 就解码排入无缝播放队列。
 */
export class PcmPlayer {
  private ctx: AudioContext | null = null
  private sources: AudioBufferSourceNode[] = []
  private active = 0
  private nextTime = 0
  private carry: number | null = null
  private streamDone = true
  private started = false
  private onStart?: () => void
  private onEnd?: () => void
  private onError?: (message: string) => void

  constructor(handlers: { onStart?: () => void; onEnd?: () => void; onError?: (message: string) => void } = {}) {
    this.onStart = handlers.onStart
    this.onEnd = handlers.onEnd
    this.onError = handlers.onError
  }

  private ensureContext(): AudioContext | null {
    if (this.ctx) return this.ctx
    const Ctor = window.AudioContext || (window as any).webkitAudioContext
    if (!Ctor) {
      this.onError?.('当前浏览器不支持音频播放')
      return null
    }
    this.ctx = new Ctor()
    return this.ctx
  }

  /** 用户点击手势时调用，提前解锁 AudioContext */
  unlock() {
    const ctx = this.ensureContext()
    if (ctx && ctx.state === 'suspended') ctx.resume().catch(() => {})
  }

  private stopAll() {
    for (const s of this.sources) {
      try {
        s.onended = null
        s.stop()
      } catch {
        /* already stopped */
      }
    }
    this.sources = []
    this.active = 0
    this.nextTime = 0
    this.carry = null
    this.streamDone = true
    this.started = false
  }

  /** 收到一块音频增量，立即排队播放 */
  push(base64: string) {
    if (!base64) return
    const ctx = this.ensureContext()
    if (!ctx) return
    if (this.streamDone) this.reset()

    const resume = ctx.state === 'suspended' ? ctx.resume() : Promise.resolve()
    resume
      .then(() => {
        try {
          let bytes = base64ToBytes(base64)
          // 服务端分块可能落在半个采样上，用 carry 保证 PCM16 对齐
          if (this.carry !== null) {
            const merged = new Uint8Array(bytes.length + 1)
            merged[0] = this.carry
            merged.set(bytes, 1)
            bytes = merged
            this.carry = null
          }
          const usable = bytes.length - (bytes.length % 2)
          if (usable < 2) {
            if (bytes.length === 1) this.carry = bytes[0]
            return
          }
          if (usable < bytes.length) this.carry = bytes[usable]

          const n = usable / 2
          const samples = new Float32Array(n)
          for (let i = 0; i < n; i++) {
            let v = bytes[i * 2] | (bytes[i * 2 + 1] << 8)
            if (v >= 32768) v -= 65536
            samples[i] = v / 32768
          }
          const buffer = ctx.createBuffer(1, n, 24000)
          if (buffer.copyToChannel) buffer.copyToChannel(samples, 0)
          else buffer.getChannelData(0).set(samples)

          const now = ctx.currentTime
          if (!this.nextTime || this.nextTime < now) this.nextTime = now + 0.03
          const source = ctx.createBufferSource()
          source.buffer = buffer
          source.connect(ctx.destination)
          source.onended = () => {
            this.active--
            if (this.active <= 0 && this.streamDone && this.started) {
              this.started = false
              this.onEnd?.()
            }
          }
          this.active++
          this.sources.push(source)
          source.start(this.nextTime)
          this.nextTime += buffer.duration
          if (!this.started) {
            this.started = true
            this.onStart?.()
          }
        } catch (err) {
          this.onError?.((err as Error)?.message || '音频解码失败')
        }
      })
      .catch(() => this.onError?.('音频上下文未解锁，请点击页面后重试'))
  }

  private reset() {
    this.stopAll()
    this.streamDone = false
  }

  /** 一轮音频流结束，等队列播完再回调 onEnd */
  finish() {
    this.carry = null
    this.streamDone = true
    if (this.active <= 0 && this.started) {
      this.started = false
      this.onEnd?.()
    }
  }

  stop() {
    this.stopAll()
  }
}
