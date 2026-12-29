import { http } from './http'

export interface AdminLoginResult {
  token: string | null
  adminId: number
  username: string
  nickname: string
}

/** 管理端登录：账号密码换 JWT（role=ADMIN） */
export const adminLogin = (username: string, password: string) =>
  http.post<AdminLoginResult>('/api/admin/auth/login', { username, password })

/** 用当前 token 换回登录人信息，token 失效会 401 */
export const adminMe = () => http.get<AdminLoginResult>('/api/admin/auth/me')

export const adminLogout = () => http.post<void>('/api/admin/auth/logout')

export interface ExamConfigItem {
  id: number
  configName: string
  directionId: string
  directionName: string
  voice: string
  durationMinutes: number
  modelConfigId: number | null
  modelConfigLabel: string
  remark: string | null
  createTime: string
}

export interface ExamConfigCreatePayload {
  directionId: string
  voice: string
  durationMinutes: number
  modelConfigId: number | null
  remark: string
}

export interface ModelConfigOption {
  id: number
  label: string
  isDefault: boolean
}

/** 当前全局模型配置（服务端只回显脱敏 Key，绝不返回明文） */
export interface ModelConfigCurrent {
  id: number
  provider: string
  keyMask: string
  workspaceId: string | null
  status: 'ACTIVE' | 'DISABLED' | string
  isDefault: boolean
  lastUsedAt: string | null
  updateTime: string | null
}

/** 模型连通性测试结果 */
export interface ModelConfigTestResult {
  ok: boolean
  message: string
  latencyMs: number | null
}

export interface CandidateResumeVO {
  id: number
  name: string
  textLength: number
  createTime: string
}

/** 语音面试配置列表 */
export const listExamConfigs = () => http.get<ExamConfigItem[]>('/api/admin/exam-config/list')

/** 新增语音面试配置，返回新配置 id */
export const createExamConfig = (payload: ExamConfigCreatePayload) =>
  http.post<number>('/api/admin/exam-config/create', payload)

/** 模型配置下拉项（只返回脱敏标签） */
export const listModelConfigs = () => http.get<ModelConfigOption[]>('/api/admin/model-config/list')

/** 当前全局模型配置（从数据库拉取，只回显脱敏 Key；未配置返回 null） */
export const getCurrentModelConfig = () => http.get<ModelConfigCurrent | null>('/api/admin/model-config/current')

/** 保存全局模型配置：apiKey 留空表示不修改已保存的 Key */
export const saveModelConfig = (payload: { apiKey: string; workspaceId: string }) =>
  http.post<ModelConfigCurrent>('/api/admin/model-config/save', payload)

/** 测试模型连通性：对百炼实时语音做一次真实 WSS 握手；字段留空回退已保存配置 */
export const testModelConfig = (payload: { apiKey?: string; workspaceId?: string }) =>
  http.post<ModelConfigTestResult>('/api/admin/model-config/test', payload)

/** 删除面试配置；被约面引用时后端会拒绝 */
export const deleteExamConfig = (id: number) => http.delete<void>(`/api/admin/exam-config/${id}`)

/** 上传候选人简历，先入简历库 */
export const uploadCandidateResume = (file: File) => {
  const form = new FormData()
  form.append('file', file)
  return http.post<CandidateResumeVO>('/api/admin/resume/upload', form)
}

export interface AppointmentItem {
  id: number
  candidateName: string
  candidatePhone: string
  voiceConfigId: number
  voiceConfigName: string
  resumeId: number | null
  resumeName: string | null
  /** 约面自身的邀请码（展示格式），建单时自动生成 */
  inviteCode: string | null
  /** 完成截止时间：需在此时间之前完成面试 */
  interviewTime: string | null
  status: 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED'
  remark: string | null
  createTime: string
}

export interface AppointmentCreatePayload {
  candidateName: string
  candidatePhone: string
  voiceConfigId: number
  resumeId: number | null
  interviewTime: string | null
  remark: string
}

/** 约面列表：已摊平配置名 / 简历名 / 邀请码 */
export const listAppointments = () => http.get<AppointmentItem[]>('/api/admin/appointment/list')

/** 新建约面：简历在这里挂，邀请码由后端自动生成 */
export const createAppointment = (payload: AppointmentCreatePayload) =>
  http.post<number>('/api/admin/appointment/create', payload)

/** 编辑约面：改人/配置/时间/简历，邀请码不变 */
export const updateAppointment = (id: number, payload: AppointmentCreatePayload) =>
  http.put<void>(`/api/admin/appointment/${id}`, payload)

export const deleteAppointment = (id: number) => http.delete<void>(`/api/admin/appointment/${id}`)

export interface InterviewRecordItem {
  sessionId: string
  appointmentId: number
  candidateName: string
  candidatePhone: string
  directionId: string | null
  directionName: string | null
  resumeName: string | null
  /** 计划时长（配置快照） */
  durationMinutes: number | null
  /** 实际用时（秒） */
  durationSeconds: number | null
  startTime: string | null
  endTime: string | null
  sessionStatus: 'CREATED' | 'IN_PROGRESS' | 'FINISHED' | 'ABORTED'
  videoStatus: 'NONE' | 'UPLOADING' | 'READY' | 'FAILED'
  createTime: string
}

/** 面试记录列表：企业端正式考试，字段全是记录里的快照 */
export const listInterviewRecords = () =>
  http.get<InterviewRecordItem[]>('/api/admin/interview-record/list')

/** 面试录像播放地址（MinIO 预签名 GET，1 小时有效） */
export interface InterviewRecordRecording {
  url: string
  objectKey: string
  size: number | null
  uploadTime: string | null
  expiresInSeconds: number | null
}

/** 获取单场面试录像地址：仅录像状态为 READY 时可取 */
export const getInterviewRecordRecording = (sessionId: string) =>
  http.get<InterviewRecordRecording>(`/api/admin/interview-record/${encodeURIComponent(sessionId)}/recording`)

/** 删除面试记录：后端同步清理录像、对话记忆与个人记忆 */
export const deleteInterviewRecord = (sessionId: string) =>
  http.delete<void>(`/api/admin/interview-record/${encodeURIComponent(sessionId)}`)

export interface DashboardStats {
  /** 约面总数（不含已取消） */
  totalAppointments: number
  /** 已有邀请码、还没开考 */
  awaitingExam: number
  /** 正在考试 */
  inProgress: number
  /** 已完成人数 */
  finished: number
  /** 近 14 天完成趋势：每日完成人数 + 累计完成人数 */
  completionTrend: Array<{
    date: string
    label: string
    count: number
    total: number
  }>
}

/** 工作台统计：可用码 / 队列人数 / 排期 / 记录状态 / 方向分布 */
export const getDashboardStats = () => http.get<DashboardStats>('/api/admin/dashboard/stats')