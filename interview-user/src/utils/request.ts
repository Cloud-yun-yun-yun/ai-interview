import axios, { type InternalAxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

//创建axios实例
const service = axios.create({
    // 简历/知识库上传需解析文本，耗时较长，放宽超时
    timeout: 30000
})
export interface ApiResult<T=any>{
    code:number
    msg:string
    data:T
}

/** 扩展配置：silentError=true 时不自动弹 toast，由调用方（如上传失败弹窗）自行展示 */
export interface SilentConfig {
    silentError?: boolean
}
type ReqConfig = InternalAxiosRequestConfig & { silentError?: boolean }

//添加请求拦截器
service.interceptors.request.use(
    config => {
        // 用户端已去登录：统一携带服务端下发的客户端凭证 token（首次保存模型配置后获得）
        const token = localStorage.getItem('client_token')
        if (token) {
            config.headers['X-Client-Token'] = token
        }
        return config
    },
    error => {
        return Promise.reject(error)
    }
)
//添加响应拦截器
service.interceptors.response.use(
    (response)=>{
        const res = response.data as ApiResult
        if(res&&res.code!==undefined){
            if(res.code===1||res.code===200){
                return res.data
            }
            // 业务失败：把后端 msg 透传出去，供上传失败弹窗显示具体原因
            const msg = res.msg || '请求失败'
            if (!(response.config as ReqConfig)?.silentError) ElMessage.error(msg)
            return Promise.reject(new Error(msg))
        }
        return response
    },
    (error) => {
        // 网络层面/HTTP 非 2xx：后端统一返回 {code,msg,data}，取 msg
        const msg = error.response?.data?.msg || error.response?.data?.message || '网络请求失败'
        if (!(error.config as ReqConfig | undefined)?.silentError) ElMessage.error(msg)
        const wrapped = new Error(msg) as Error & { config?: any; response?: any }
        wrapped.config = error.config
        wrapped.response = error.response
        return Promise.reject(wrapped)
    }
)
export default service
