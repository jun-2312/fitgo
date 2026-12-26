import { defineStore } from 'pinia'
import type { RoleValue } from '@/types/enums'
import type { Id } from '@/types/dto'

/** CMP-01 认证上下文：访问令牌仅存内存，刷新令牌由 HttpOnly + Secure Cookie 承载。 */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    accessToken: '' as string,
    // 雪花 ID 超出 JS 安全整数范围，必须用字符串保存
    userId: '' as Id,
    role: '' as RoleValue | '',
    menus: [] as string[],
  }),
  getters: {
    isLoggedIn: (s) => !!s.accessToken,
  },
  actions: {
    setSession(token: string, userId: Id, role: RoleValue, menus: string[] = []) {
      this.accessToken = token
      this.userId = userId
      this.role = role
      this.menus = menus
    },
    clear() {
      this.accessToken = ''
      this.userId = ''
      this.role = ''
      this.menus = []
    },
  },
})
