import service, { type SilentConfig } from '@/utils/request'

/** 自助面试简历列表项 */
export interface SelfResumeItem {
    id: number
    name: string
    textLength: number
    updateTime: string
}

/** 自助面试简历详情（含可编辑正文） */
export interface SelfResumeDetail extends SelfResumeItem {
    content: string
}

/** 上传简历：自动解析文字并存库 */
export function uploadSelfResume(file: File, config?: SilentConfig) {
    const form = new FormData()
    form.append('file', file)
    return service.post('/api/user/self/resume/upload', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: 120000,
        ...config
    }) as unknown as Promise<SelfResumeDetail>
}

export function listSelfResumes() {
    return service.get('/api/user/self/resume/list') as unknown as Promise<SelfResumeItem[]>
}

export function getSelfResume(id: number) {
    return service.get(`/api/user/self/resume/${id}`) as unknown as Promise<SelfResumeDetail>
}

/** 保存用户调整后的简历文字 */
export function updateSelfResume(id: number, payload: { name?: string; content: string }) {
    return service.put(`/api/user/self/resume/${id}`, payload) as unknown as Promise<SelfResumeDetail>
}

export function deleteSelfResume(id: number) {
    return service.delete(`/api/user/self/resume/${id}`) as unknown as Promise<void>
}