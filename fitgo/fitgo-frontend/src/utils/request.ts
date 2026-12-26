import axios, {
  type AxiosError, type AxiosRequestConfig, type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import type { ApiResponse } from '@/types/api'
import type { TokenPairDTO } from '@/types/dto'
import type { RoleValue } from '@/types/enums'
import { ErrorCode, ERROR_HINT } from '@/types/errorCode'
import { useAuthStore } from '@/stores/auth'

/** 生成 24 位 traceId，与后端 TraceIdUtil / MDC 对齐。 */
function traceId(): string {
  return Array.from(crypto.getRandomValues(new Uint8Array(12)))
    .map((b) => b.toString(16).padStart(2, '0')).join('')
}

/** 未授权占位错误：供 GrantPlaceholder / TriStateContainer 识别，禁止渲染缓存数据。 */
export class GrantRequiredError extends Error {
  constructor(public code: number, message: string) { super(message) }
}

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api/v1',
  timeout: 10000,
})

request.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const auth = useAuthStore()
  // 访问令牌仅存 Pinia 内存，禁止 localStorage；刷新令牌在 HttpOnly Cookie 中
  if (auth.accessToken) config.headers.Authorization = `Bearer ${auth.accessToken}`
  config.headers['X-Trace-Id'] = traceId()
  return config
})

/** 会话类业务码：先尝试一次静默刷新，失败才清理会话。 */
const SESSION_CODES: ReadonlySet<number> = new Set<number>([
  ErrorCode.UNAUTHORIZED, ErrorCode.TOKEN_EXPIRED, ErrorCode.TOKEN_REVOKED,
])
/** 认证端点本身不参与重试，避免刷新失败时死循环。 */
const NO_RETRY = ['/auth/refresh', '/auth/login', '/auth/sms-code', '/auth/logout']

interface RetriableConfig extends InternalAxiosRequestConfig {
  _fitgoRetry?: boolean
}

function noRetry(cfg?: AxiosRequestConfig): boolean {
  const url = cfg?.url || ''
  return NO_RETRY.some((p) => url.startsWith(p))
}

/**
 * CMP-01 单次使用轮换：刷新后旧访问令牌立即失效，必须换新令牌重放原请求。
 * 使用同一 request 实例直接发 API-03，避免与 api/auth.ts 形成循环依赖。
 */
/** 跨标签页令牌同步：令牌刷新后广播新 accessToken，避免多个标签页各自刷新互相顶下线。 */
const AUTH_CHANNEL = 'fitgo-auth-sync'
let authChannel: BroadcastChannel | null = null
function getAuthChannel(): BroadcastChannel | null {
  if (typeof BroadcastChannel === 'undefined') return null
  if (!authChannel) {
    authChannel = new BroadcastChannel(AUTH_CHANNEL)
    authChannel.onmessage = (e: MessageEvent) => {
      const d = e.data as { type?: string; accessToken?: string; userId?: string; role?: string }
      if (d?.type === 'token-rotated' && d.accessToken) {
        const auth = useAuthStore()
        // 仅当本地会话仍是旧令牌时才采纳，避免覆盖用户主动重新登录的新会话
        if (auth.accessToken && auth.accessToken !== d.accessToken) {
          const role = (d.role || auth.role || 'STUDENT') as RoleValue
          auth.setSession(d.accessToken, d.userId ?? auth.userId, role, auth.menus)
        }
      }
    }
  }
  return authChannel
}

async function refreshAccessToken(): Promise<string> {
  const resp = await request.request<ApiResponse<TokenPairDTO>>({ url: '/auth/refresh', method: 'POST' })
  const pair = resp.data.data
  const auth = useAuthStore()
  auth.setSession(pair.accessToken, pair.userId, pair.role as RoleValue, auth.menus)
  getAuthChannel()?.postMessage({
    type: 'token-rotated',
    accessToken: pair.accessToken,
    userId: pair.userId,
    role: pair.role,
  })
  return pair.accessToken
}

/** 单飞（single-flight）：并发失效请求只触发一次 API-03，防止刷新令牌被并发消耗。 */
let refreshFlight: Promise<string> | null = null
function refreshOnce(): Promise<string> {
  if (!refreshFlight) {
    refreshFlight = refreshAccessToken().finally(() => { refreshFlight = null })
  }
  return refreshFlight
}

async function retryAfterRefresh(cfg?: InternalAxiosRequestConfig): Promise<AxiosResponse | null> {
  if (!cfg || noRetry(cfg) || (cfg as RetriableConfig)._fitgoRetry) return null
  ;(cfg as RetriableConfig)._fitgoRetry = true
  const sent = String(cfg.headers?.Authorization || '')
  const stale = sent.startsWith('Bearer ') ? sent.substring(7) : ''
  const auth = useAuthStore()
  // 并发响应错开时单飞已结束：若会话已换发新令牌，直接重放，不再消耗一次刷新令牌
  if (stale && auth.accessToken && auth.accessToken !== stale) {
    cfg.headers.Authorization = `Bearer ${auth.accessToken}`
    try {
      return await request.request(cfg)
    } catch {
      return null
    }
  }
  try {
    const token = await refreshOnce()
    cfg.headers.Authorization = `Bearer ${token}`
    return await request.request(cfg)
  } catch {
    // 刷新令牌是单次使用的：本标签页刷新失败，可能是另一个标签页已先一步换发。
    // 给广播一个极短的到达窗口，再读一次会话；若已被其他标签页更新则直接重放，不误踢下线。
    await new Promise((r) => setTimeout(r, 120))
    const latest = useAuthStore().accessToken
    if (latest && latest !== stale) {
      cfg.headers.Authorization = `Bearer ${latest}`
      try {
        return await request.request(cfg)
      } catch {
        return null
      }
    }
    return null
  }
}

/** 业务码统一出口：后端业务异常同样返回 HTTP 200，会话治理必须在成功拦截器完成。 */
async function onBizFailure(body: ApiResponse, cfg?: InternalAxiosRequestConfig): Promise<AxiosResponse> {
  const code = body.code
  const auth = useAuthStore()
  if (code === ErrorCode.GRANT_REQUIRED || code === ErrorCode.RELATION_INVALID) {
    throw new GrantRequiredError(code, ERROR_HINT[code] || body.message)
  }
  if (SESSION_CODES.has(code)) {
    const retried = await retryAfterRefresh(cfg)
    if (retried) return retried
    auth.clear()
    if (typeof window !== 'undefined') window.location.assign('/student/login')
  }
  if (code === ErrorCode.FORBIDDEN_ROLE && typeof window !== 'undefined') {
    window.location.assign('/403')
  }
  throw new Error(body.message || ERROR_HINT[code] || '请求失败')
}

request.interceptors.response.use(
  (resp) => {
    const body = resp.data as ApiResponse
    if (body && typeof body.code === 'number' && body.code !== ErrorCode.OK) {
      return onBizFailure(body, resp.config as InternalAxiosRequestConfig)
    }
    return resp
  },
  (err: AxiosError) => {
    const body = err.response?.data as ApiResponse | undefined
    if (body && typeof body.code === 'number' && body.code !== ErrorCode.OK) {
      return onBizFailure(body, err.config as InternalAxiosRequestConfig)
    }
    // 网关／容器返回的裸 401（无统一响应体）同样按会话失效处理
    if (err.response?.status === 401) {
      useAuthStore().clear()
      if (typeof window !== 'undefined') window.location.assign('/student/login')
    }
    return Promise.reject(err)
  },
)

/** 统一解包 data；批次 0 的 NOT_IMPLEMENTED 占位通过 message 前缀识别。 */
export async function api<T>(config: AxiosRequestConfig): Promise<T> {
  const resp = await request.request<ApiResponse<T>>(config)
  return resp.data.data
}

export default request
