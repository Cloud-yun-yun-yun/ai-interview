import service, { type SilentConfig } from '@/utils/request'

/** 邀请码校验回执 */
export interface ExamInviteCheckVO {
    /** 归一化后的码（大写、无分隔符） */
    code: string
    /** 展示格式（每 4 位一个横线） */
    codeDisplay: string
    expireAt: string | null
}

/** 身份核验通过后的约面信息 */
export interface ExamInfoVO {
    candidateName: string
    candidatePhone: string
    directionName: string
    configName: string
    durationMinutes: number | null
    interviewTime: string | null
    expireAt: string | null
    resumeName: string | null
    remark: string | null
}

/** 企业面试会话（考试页用） */
export interface ExamSessionVO {
    sessionId: string
    candidateName: string
    directionId: string
    directionName: string
    configName: string | null
    resumeName: string | null
    durationMinutes: number | null
    voice: string
    sessionStatus: 'CREATED' | 'IN_PROGRESS' | 'FINISHED' | 'ABORTED' | string
    startTime: string | null
    remainingSeconds: number | null
    instructions: string
}

export interface ExamIdentityPayload {
    code: string
    name: string
    phone: string
}

/** 第一步：校验邀请码是否有效 */
export function checkExamInvite(code: string, config?: SilentConfig) {
    return service.post('/api/user/exam/invite/check', { code }, config as any) as Promise<ExamInviteCheckVO> as any
}

/** 第二步：补全姓名 + 手机号核验身份，返回约面信息 */
export function verifyExamIdentity(payload: ExamIdentityPayload, config?: SilentConfig) {
    return service.post('/api/user/exam/invite/verify', payload, config as any) as Promise<ExamInfoVO> as any
}

/** 第三步：点击「进入面试」，登记正式考试并返回 sessionId */
export function startExamSession(payload: ExamIdentityPayload, config?: SilentConfig) {
    return service.post('/api/user/exam/session/start', payload, config as any) as Promise<ExamSessionVO> as any
}

/** 考试页加载 / 刷新：按 sessionId 取会话详情 */
export function getExamSession(sessionId: string, config?: SilentConfig) {
    return service.get(`/api/user/exam/session/${sessionId}`, config as any) as Promise<ExamSessionVO> as any
}

/** 点击开始面试：开始计时（CREATED -> IN_PROGRESS） */
export function beginExamSession(sessionId: string, config?: SilentConfig) {
    return service.post(`/api/user/exam/session/${sessionId}/begin`, null, config as any) as Promise<ExamSessionVO> as any
}

/** 结束面试：写入实际用时与结束时间 */
export function finishExamSession(sessionId: string, config?: SilentConfig) {
    return service.post(`/api/user/exam/session/${sessionId}/finish`, null, config as any) as Promise<void> as any
}

/** 企业考试语音模型凭据（服务端按约面绑定的全局模型解密下发） */
export interface ExamVoiceVO {
    apiKey: string
    workspaceId: string
    voice: string
}

/** 获取本场考试的语音模型凭据：候选人浏览器不再保存管理端 API Key */
export function getExamVoiceCredentials(sessionId: string, config?: SilentConfig) {
    return service.get(`/api/user/exam/session/${sessionId}/voice`, config as any) as Promise<ExamVoiceVO> as any
}

/** 本场对话记忆（文字版）：role 为 AI / USER */
export interface ExamDialogueMessage {
    role: 'AI' | 'USER'
    content: string
}

/** 提交本场对话记忆（AI 提问 + 候选人回答文字版），落库 interview_dialogue */
export function submitExamDialogues(sessionId: string, messages: ExamDialogueMessage[], config?: SilentConfig) {
    return service.post(`/api/user/exam/session/${sessionId}/dialogues`, { messages }, {
        timeout: 30000,
        ...(config || {}),
    } as any) as Promise<number> as any
}

/** 上传本场面试录像（webm）到 MinIO */
export function uploadExamRecording(sessionId: string, blob: Blob, config?: SilentConfig) {
    const form = new FormData()
    form.append('file', blob, `${sessionId}.webm`)
    return service.post(`/api/user/exam/session/${sessionId}/recording`, form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: 600000,
        ...(config || {}),
    } as any) as Promise<void> as any
}