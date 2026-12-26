/** M-01 认证与会话：API-01～03。访问令牌存 Pinia 内存，刷新令牌在 HttpOnly Cookie。 */
import { api } from '@/utils/request'
import type { PhoneDTO, LoginDTO, RegisterDTO, ResetPasswordDTO, ChangePasswordDTO, TokenPairDTO, CoachApplyDTO, CoachApplyResult, AvatarView } from '@/types/dto'

export interface SmsResultDTO { sent: boolean; expiresIn: number; maskedPhone: string; devCode?: string }

export const api01 = (payload: PhoneDTO) =>
  api<SmsResultDTO>({ url: '/auth/sms-code', method: 'POST', data: payload })
export const api02 = (payload: LoginDTO) =>
  api<TokenPairDTO>({ url: '/auth/login', method: 'POST', data: payload })
export const api03 = () => api<TokenPairDTO>({ url: '/auth/refresh', method: 'POST' })
/** 退出登录：撤销服务端 refresh 令牌家族并清除 Cookie（best-effort，失败也要清本地会话）。 */
export const apiLogout = () => api<void>({ url: '/auth/logout', method: 'POST' })
export const apiRegister = (payload: RegisterDTO) =>
  api<TokenPairDTO>({ url: '/auth/register', method: 'POST', data: payload })
export const apiCoachApply = (payload: CoachApplyDTO) =>
  api<CoachApplyResult>({ url: '/auth/coach-apply', method: 'POST', data: payload })
export const apiResetPassword = (payload: ResetPasswordDTO) =>
  api<void>({ url: '/auth/reset-password', method: 'POST', data: payload })
/** 个人中心修改密码（学员 / 教练，需登录态）。 */
export const apiChangePassword = (payload: ChangePasswordDTO) =>
  api<void>({ url: '/auth/change-password', method: 'POST', data: payload })
/** 上传本人头像（学员 / 教练，multipart，仅图片）；不手动设 Content-Type，交给浏览器带 boundary。 */
export const uploadAccountAvatar = (file: File) => {
  const form = new FormData()
  form.append('file', file)
  return api<AvatarView>({ url: '/account/avatar', method: 'POST', data: form, timeout: 60000 })
}
/** 移除本人头像（学员 / 教练）。 */
export const removeAccountAvatar = () =>
  api<void>({ url: '/account/avatar', method: 'DELETE' })
