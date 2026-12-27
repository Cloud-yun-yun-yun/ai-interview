import service, { type SilentConfig } from '@/utils/request'
import { getEmbeddingPayload } from '@/utils/chatConfig'

// ==================== 简历（轻量化：上传 / 列表 / 删除） ====================

export function uploadResume(file: File, config?: SilentConfig) {
    const formData = new FormData()
    formData.append('file', file)
    return service.post('/api/user/resume/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data'
        },
        ...config
    })
}

export type AsyncTaskStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED'

export interface ResumeVO {
    name: string;
    id: number;
    userId: number;
    textLength: number;
    interviewStatus: string;
}

export async function getResumeList(): Promise<ResumeVO[]> {
    return await service.get('/api/user/resume/list') as any
}

export function deleteResume(resumeId: number) {
    return service.delete('/api/user/resume/remove', { params: { resumeId } }) as any
}

// ==================== 知识库（上传 / 列表 / 删除） ====================

/**
 * 上传知识库：向量化用的嵌入模型配置由前端随文件一起传，后端不存任何模型配置。
 */
export function uploadKnowledgeBase(file: File, config?: SilentConfig) {
    const embedding = getEmbeddingPayload()
    if (!embedding.apiKey || !embedding.apiKey.trim()) {
        return Promise.reject(new Error('缺少模型配置：请先在「模型配置」里填写阿里云百炼 API Key'))
    }
    const formData = new FormData()
    formData.append('file', file)
    formData.append('embeddingBaseUrl', embedding.baseUrl)
    formData.append('embeddingApiKey', embedding.apiKey)
    formData.append('embeddingModel', embedding.model)
    formData.append('embeddingDimensions', String(embedding.dimensions ?? 1024))
    return service.post('/api/user/kbs/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data'
        },
        ...config
    })
}

export interface KnowledgeBaseVO {
    id: number;
    name: string;
    fileSize: string;
    uploadTime: string;
    vectorStatus: AsyncTaskStatus;
}

export function getKnowledgeBaseList() {
    return service.get<KnowledgeBaseVO[]>('/api/user/kbs/list') as any
}

export function deleteKnowledgeBase(kbId: number) {
    return service.delete(`/api/user/kbs/${kbId}`) as any
}

/**
 * 重新向量化：把当前配置里的嵌入模型发给后端，用库里已存正文重跑分块 + 向量化。
 */
export function revectorizeKnowledgeBase(kbId: number) {
    const embedding = getEmbeddingPayload()
    if (!embedding.apiKey || !embedding.apiKey.trim()) {
        return Promise.reject(new Error('缺少模型配置：请先在「模型配置」里填写阿里云百炼 API Key'))
    }
    return service.post(`/api/user/kbs/${kbId}/revectorize`, embedding) as any
}

// ==================== 语音面试（接口保留，视图暂用假数据，后续复用） ====================

/** 面试记录列表项 */
export interface VoiceSessionVO {
    sessionId: string;
    directionName: string;
    resumeName: string;
    sessionStatus: string;
    resumeId: number | null;
    createTime: string;
}

/** 首页面试统计 */
export interface InterviewStatsVO {
    total: number;
    lastSevenDays: number;
}

/** 后端编排好的面试系统提示词 */
export interface InterviewPromptVO {
    instructions: string;
    directionName: string;
    resumeName: string;
}

/** 编排面试系统提示词：传方向 id + 简历 id + 自定义 JD，简历正文与历史记忆由后端读取拼接 */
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

/** 语音面试会话列表 */
export function getVoiceSessionList() {
    return service.get<VoiceSessionVO[]>('/api/user/interview/voice/session/list') as any
}

/** 结束面试：标记完成 */
export function finishVoiceSession(sessionId: string) {
    return service.post<void>('/api/user/interview/voice/session/finish', null, {
        params: { sessionId }
    }) as any
}

/** 删除语音面试会话 */
export function deleteVoiceSession(sessionId: string) {
    return service.delete('/api/user/interview/voice/session/remove', { params: { sessionId } }) as any
}

/** 首页面试统计 */
export function getInterviewStats() {
    return service.get<InterviewStatsVO>('/api/user/interview/voice/stats') as any
}

// ==================== 知识库对话（RAG） ====================

export interface RagChatSessionVO {
    sessionId: string;
    sessionName: string;
    kbId: number | null;
    kbName: string | null;
    createTime: string;
    updateTime: string;
}

export interface RagChatMessageVO {
    id: number;
    role: 'user' | 'assistant';
    content: string;
    createTime: string;
}

export interface CreateRagSessionDTO {
    kbId?: number | null;
    sessionName?: string;
}

/** 会话列表 */
export function getRagSessions() {
    return service.get<RagChatSessionVO[]>('/api/user/rag/sessions') as any
}

/** 新建会话 */
export function createRagSession(dto: CreateRagSessionDTO) {
    return service.post<RagChatSessionVO>('/api/user/rag/sessions', dto) as any
}

/** 会话消息历史 */
export function getRagSessionMessages(sessionId: string) {
    return service.get<RagChatMessageVO[]>(`/api/user/rag/sessions/${sessionId}/messages`) as any
}

/** 删除会话 */
export function deleteRagSession(sessionId: string) {
    return service.delete<void>(`/api/user/rag/sessions/${sessionId}`) as any
}