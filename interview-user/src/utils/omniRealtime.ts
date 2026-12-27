/**
 * 实时语音模型的常量与提示词工具。
 *
 * 注意：浏览器不再直连阿里云 —— 实际连接由 utils/voiceSocket.ts 打到后端
 * /api/voice/stream，由后端持 Key 与云端建立 WSS 长连接。
 */

/** 实时语音模型准确名（qwen3.8 系列必须带 -realtime 后缀） */
export const DEFAULT_OMNI_MODEL = 'qwen3.8-omni-flash-realtime'
/** 默认音色常量（单一来源在 chatConfig，重导出供展示用） */
export { DEFAULT_VOICE } from '@/utils/chatConfig'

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