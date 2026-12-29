import service from '@/utils/request'

/** 后端编排好的面试系统提示词 */
export interface InterviewPromptVO {
    instructions: string;
    directionName: string;
    resumeName: string;
}

/** 编排面试系统提示词：传方向 id + 简历 id + 自定义 JD，简历正文与历史记忆由后端按 token 读取拼接 */
export function buildInterviewPrompt(directionId: string, resumeId?: number | string | null, jdText?: string) {
    return service.post<InterviewPromptVO>('/api/user/interview/prompt', {
        directionId,
        resumeId: resumeId || null,
        jdText: jdText || null
    }) as any
}

/** 面试结束上报 AI 历史提问（持久化到面试记忆表） */
export function saveInterviewMemory(sessionId: string, directionId: string, messages: string[]) {
    return service.post<number>('/api/user/interview/memory/save', {
        sessionId,
        directionId,
        messages
    }) as any
}

/** 开始面试：登记会话，返回 sessionId（作为考试页路径参数） */
export function createVoiceInterviewSession(directionId: string, resumeId?: number | string | null) {
    return service.post<string>('/api/user/interview/voice/session/create', null, {
        params: { directionId, resumeId: resumeId || null }
    }) as any
}

/** 结束面试：标记完成 */
export function finishVoiceSession(sessionId: string) {
    return service.post<void>('/api/user/interview/voice/session/finish', null, {
        params: { sessionId }
    }) as any
}