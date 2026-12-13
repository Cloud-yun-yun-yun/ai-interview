import service from '@/utils/request'

// ==================== 简历（轻量化：上传 / 列表 / 删除） ====================

export function uploadResume(file: File) {
    const formData = new FormData()
    formData.append('file', file)
    return service.post('/api/resume/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data'
        }
    })
}

export type AsyncTaskStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED'

export interface ResumeVO {
    name: string;
    id: number;
    userId: number;
    textLength: number;
    interviewStatus: string;
    asyncTaskStatus: AsyncTaskStatus;
}

export async function getResumeList(): Promise<ResumeVO[]> {
    return await service.get('/api/resume/list') as any
}

export function deleteResume(resumeId: number) {
    return service.delete('/api/resume/remove', { params: { resumeId } }) as any
}

// ==================== 知识库（上传 / 列表 / 删除） ====================

export function uploadKnowledgeBase(file: File) {
    const formData = new FormData()
    formData.append('file', file)
    return service.post('/api/kbs/upload', formData, {
        headers: {
            'Content-Type': 'multipart/form-data'
        }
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
    return service.get<KnowledgeBaseVO[]>('/api/kbs/list') as any
}

export function deleteKnowledgeBase(kbId: number) {
    return service.delete(`/api/kbs/${kbId}`) as any
}

// ==================== 语音面试（接口保留，视图暂用假数据，后续复用） ====================

export interface VoiceSessionVO {
    sessionId: string;
    userId: number;
    currentTurn: number;
    totalTurns: number;
    sessionStatus: string;
    evaluationStatus?: AsyncTaskStatus;
    resumeId: number;
    introAudioUrl: string;
    outroAudioUrl?: string;
    createTime: string;
    sessionName: string;
    totalScore?: number;
    feedback?: string;
    type: string;
    questionGenStatus?: string;
}

export interface VoiceTurnVO {
    sessionId: string;
    turnIndex: number;
    questionContent: string;
    questionAudioUrl: string;
}

/** 后端编排好的面试系统提示词 */
export interface InterviewPromptVO {
    instructions: string;
    directionName: string;
    resumeName: string;
}

/** 编排面试系统提示词：只传方向 id + 简历 id，简历正文由后端读取 */
export function buildInterviewPrompt(directionId: string, resumeId?: number | string | null) {
    return service.post<InterviewPromptVO>('/api/interview/prompt', {
        directionId,
        resumeId: resumeId || null
    }) as any
}

export interface VoiceSubmitDTO {
    sessionId: string;
    userAudioKey: string;
    turnIndex: number;
}

/** 创建语音面试会话 */
export function createVoiceInterviewSession(resumeId: number | string) {
    return service.post<VoiceSessionVO>('/api/interview/voice/session/create', null, {
        params: { resumeId }
    }) as any
}

/** 获取当前回合（问题 + 音频 url） */
export function getVoiceCurrentTurn(sessionId: string) {
    return service.get<VoiceTurnVO>('/api/interview/voice/current/turn', { params: { sessionId } }) as any
}

/** 语音面试会话列表 */
export function getVoiceSessionList() {
    return service.get<VoiceSessionVO[]>('/api/interview/voice/session/list') as any
}

/** 获取当前语音面试会话 */
export function getVoiceSession(sessionId: string) {
    return service.get<VoiceSessionVO>('/api/interview/voice/current/session', { params: { sessionId } }) as any
}

/** 提交当前回合回答 */
export function submitVoiceTurn(dto: VoiceSubmitDTO) {
    return service.post<VoiceSessionVO>('/api/interview/voice/submit/turn', dto) as any
}

/** 上传用户回答音频，返回存储 key */
export function uploadVoiceAudio(sessionId: string, file: Blob, filename = 'answer.mp3') {
    const formData = new FormData()
    formData.append('file', file, filename)
    formData.append('sessionId', sessionId)
    return service.post<string>('/api/interview/voice/audio/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
    }) as any
}

/** 删除语音面试会话 */
export function deleteVoiceSession(sessionId: string) {
    return service.delete('/api/interview/voice/session/remove', { params: { sessionId } }) as any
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
    return service.get<RagChatSessionVO[]>('/api/rag/sessions') as any
}

/** 新建会话 */
export function createRagSession(dto: CreateRagSessionDTO) {
    return service.post<RagChatSessionVO>('/api/rag/sessions', dto) as any
}

/** 会话消息历史 */
export function getRagSessionMessages(sessionId: string) {
    return service.get<RagChatMessageVO[]>(`/api/rag/sessions/${sessionId}/messages`) as any
}

/** 保存一条消息（user / assistant） */
export function saveRagMessage(sessionId: string, role: 'user' | 'assistant', content: string) {
    return service.post<void>(`/api/rag/sessions/${sessionId}/messages`, { role, content }) as any
}

/** 切换会话关联的知识库 */
export function updateRagSessionKb(sessionId: string, kbId: number | null) {
    return service.put<void>(`/api/rag/sessions/${sessionId}/kb`, null, { params: { kbId } }) as any
}

/** 删除会话 */
export function deleteRagSession(sessionId: string) {
    return service.delete<void>(`/api/rag/sessions/${sessionId}`) as any
}
