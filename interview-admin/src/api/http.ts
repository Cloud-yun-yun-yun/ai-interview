/**
 * 管理端请求封装：原生 fetch，统一带 token、统一解 Result。
 * 后端约定：{ code: 1, msg, data }，code 非 1 视为业务失败。
 */
export interface ApiResult<T> {
  code: number
  msg: string
  data: T
}

const TOKEN_KEY = 'admin_token'

export async function request<T>(url: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }

  const resp = await fetch(url, { ...init, headers })
  const text = await resp.text()

  let payload: ApiResult<T> | null = null
  try {
    payload = text ? (JSON.parse(text) as ApiResult<T>) : null
  } catch {
    // 非 JSON 响应，交给下面的状态码分支报错
  }

  if (resp.status === 401) {
    // token 失效：清掉本地登录态并回登录页，登录接口自身的 401 只提示不跳转
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem('admin_name')
    if (!window.location.pathname.startsWith('/login')) {
      const redirect = encodeURIComponent(window.location.pathname + window.location.search)
      window.location.replace(`/login?redirect=${redirect}`)
    }
    throw new Error(payload?.msg || '登录已过期，请重新登录')
  }
  if (!resp.ok) {
    throw new Error(payload?.msg || `请求失败（HTTP ${resp.status}）`)
  }
  if (payload && typeof payload.code === 'number' && payload.code !== 1) {
    throw new Error(payload.msg || '请求失败')
  }
  return (payload ? payload.data : (undefined as T))
}

export const http = {
  get: <T>(url: string) => request<T>(url),
  post: <T>(url: string, body?: unknown) =>
    request<T>(url, {
      method: 'POST',
      body: body instanceof FormData ? body : JSON.stringify(body ?? {}),
    }),
  put: <T>(url: string, body?: unknown) =>
    request<T>(url, {
      method: 'PUT',
      body: body instanceof FormData ? body : JSON.stringify(body ?? {}),
    }),
  delete: <T>(url: string) => request<T>(url, { method: 'DELETE' }),
}