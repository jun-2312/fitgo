/** M-08 教练个人中心（附属端点，不新增 API 编号）。 */
import { api } from '@/utils/request'
import type { CoachProfileDTO, CoachProfileView } from '@/types/dto'

export const coachProfile = () =>
  api<CoachProfileView>({ url: '/coach/profile', method: 'GET' })
export const saveCoachProfile = (payload: CoachProfileDTO) =>
  api<CoachProfileView>({ url: '/coach/profile', method: 'PUT', data: payload })
