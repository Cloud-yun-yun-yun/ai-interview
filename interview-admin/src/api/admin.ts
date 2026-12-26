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
  voiceConfigId: number
  voiceConfigName: string
  maxUses: number | null
  usedCount: number
  expireAt: string | null
  status: 'ACTIVE' | 'DISABLED'
  createTime: string
}

export interface InviteCodeCreatePayload {
  voiceConfigId: number
  maxUses: number | null
  expireAt: string | null
  remark: string
}

/** 邀请码列表 */
export const listInviteCodes = () => http.get<InviteCodeItem[]>('/api/admin/invite-code/list')

/** 生成邀请码：只绑配置，不绑人 */
export const createInviteCode = (payload: InviteCodeCreatePayload) =>
  http.post<InviteCodeItem>('/api/admin/invite-code/create', payload)