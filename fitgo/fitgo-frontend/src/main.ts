import { createApp } from 'vue'
import { createPinia, type Pinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import './styles/main.css'
import { useAuthStore } from '@/stores/auth'
import { ErrorCode } from '@/types/errorCode'
import type { ApiResponse } from '@/types/api'
import type { TokenPairDTO } from '@/types/dto'
import type { RoleValue } from '@/types/enums'

/**
 * 启动时用 HttpOnly 的 refresh cookie 静默恢复会话。
 * 访问令牌只存 Pinia 内存，刷新页面即丢失；refresh cookie 仍在，故挂载前先换新令牌。
 * 用裸 fetch 而非 api03()：不走响应拦截器，避免 refresh 失败时触发 window.location.assign
 * 与路由守卫重定向打架；这里失败就保持未登录，交给路由守卫跳登录页。
 */
async function restoreSession(pinia: Pinia): Promise<void> {
  try {
    const base = import.meta.env.VITE_API_BASE || '/api/v1'
    const resp = await fetch(`${base}/auth/refresh`, {
      method: 'POST',
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
    })
    if (!resp.ok) return
    const body = await resp.json() as ApiResponse<TokenPairDTO>
    if (!body || body.code !== ErrorCode.OK || !body.data?.accessToken) return
    const auth = useAuthStore(pinia)
    // 仅在没有会话时写入，避免覆盖启动时已有的登录态
    if (!auth.accessToken) {
      auth.setSession(body.data.accessToken, body.data.userId, body.data.role as RoleValue)
    }
  } catch {
    // 后端未启动 / 无 refresh cookie：保持未登录，由路由守卫处理
  }
}

/**
 * 只有“刷新当前页(reload)”才静默恢复会话，保持登录不掉线。
 * 在地址栏直接输入网址、新标签打开等属于普通导航(navigate)，不恢复会话，
 * 由路由守卫统一拦截到 P-01 登录页，避免直接输内部网址就进入用户端/教练端。
 */
function isPageReload(): boolean {
  try {
    const nav = performance.getEntriesByType('navigation')[0] as
      | (PerformanceNavigationTiming & { type: string })
      | undefined
    if (nav && typeof nav.type === 'string') return nav.type === 'reload'
    // 兼容未提供 Navigation Timing Level 2 的浏览器
    const legacy = (performance as unknown as {
      navigation?: { type: number; TYPE_RELOAD: number }
    }).navigation
    return !!legacy && legacy.type === legacy.TYPE_RELOAD
  } catch {
    return true // 无法判断时按刷新处理，避免误伤正常刷新
  }
}

async function bootstrap() {
  const app = createApp(App)
  const pinia = createPinia()
  app.use(pinia)
  // 仅刷新时恢复会话；直接输入网址不恢复，交给路由守卫拦截到登录页
  if (isPageReload()) {
    await restoreSession(pinia)
  }
  app.use(router).use(ElementPlus).mount('#app')
}

bootstrap()
