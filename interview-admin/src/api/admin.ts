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

/** 删除面试配置；被邀请码引用时后端会拒绝 */
export const deleteExamConfig = (id: number) => http.delete<void>(`/api/admin/exam-config/${id}`)

/** 上传候选人简历，先入简历库 */
export const uploadCandidateResume = (file: File) => {
  const form = new FormData()
  form.append('file', file)
  return http.post<CandidateResumeVO>('/api/admin/resume/upload', form)
}

export interface InviteCodeItem {
  id: number
  code: string
  rawCode: string
  expireAt: string | null
  /** false = 手动禁用 */
  enabled: boolean
  /** 占用的约面 id；非空 = 已分配给人 */
  appointmentId: number | null
  candidateName: string | null
  usedAt: string | null
  createTime: string
}

export interface InviteCodeCreatePayload {
  expireAt: string | null
  remark: string
}

/** 邀请码列表 */
export const listInviteCodes = () => http.get<InviteCodeItem[]>('/api/admin/invite-code/list')

/** 生成邀请码：一码一人，生成时只定有效期，不绑人也不绑配置 */
export const createInviteCode = (payload: InviteCodeCreatePayload) =>
  http.post<InviteCodeItem>('/api/admin/invite-code/create', payload)

/** 启用/禁用：禁用后发不出这个码，有效期与使用记录保留 */
export const setInviteCodeEnabled = (id: number, enabled: boolean) =>
  http.put<void>(`/api/admin/invite-code/${id}/enabled?enabled=${enabled}`)

export interface AppointmentItem {
  id: number
  candidateName: string
  candidatePhone: string
  voiceConfigId: number
  voiceConfigName: string
  resumeId: number | null
  resumeName: string | null
  inviteCodeId: number | null
  inviteCode: string | null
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

/** 新建约面：简历在这里挂，不在面试配置上挂 */
export const createAppointment = (payload: AppointmentCreatePayload) =>
  http.post<number>('/api/admin/appointment/create', payload)

/** 发送邀请码：只绑码不消耗次数，配置对齐成码上的配置，状态转已约面 */
export const sendAppointmentInvite = (id: number, inviteCodeId: number) =>
  http.post<void>(`/api/admin/appointment/${id}/send-invite`, { inviteCodeId })

export const cancelAppointment = (id: number) =>
  http.post<void>(`/api/admin/appointment/${id}/cancel`)

export const deleteAppointment = (id: number) => http.delete<void>(`/api/admin/appointment/${id}`)