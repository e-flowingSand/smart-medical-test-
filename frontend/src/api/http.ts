export interface ApiEnvelope<T = any> {
  code: number
  message: string
  data: T
  timestamp?: string
}

export async function apiRequest<T = any>(
  url: string,
  options: { method?: string; body?: any; token?: string | null } = {}
): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json'
  }
  const token = options.token ?? localStorage.getItem('sh_token')
  if (token) {
    headers['Authorization'] = `Bearer ${token}`
  }

  const res = await fetch(url, {
    method: options.method || 'GET',
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined
  })

  const payload: ApiEnvelope<T> = await res.json().catch(() => ({
    code: res.status,
    message: res.statusText || '网络异常',
    data: null as T
  }))

  if (!res.ok || payload.code !== 0) {
    const err: any = new Error(payload.message || '请求失败')
    err.status = res.status
    err.errorCode = payload.data?.errorCode || `HTTP_${res.status}`
    throw err
  }
  return payload.data
}
