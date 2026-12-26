/** M-03 关系与授权枢纽：API-06～11、29。★ 数据权限由后端 @RequireGrant 判定。 */
import { api } from '@/utils/request'
import type {
  CoachView, RelationApplyDTO, ConfirmDTO, GrantSubmitDTO, GrantSubmitResultDTO,
  IdResultDTO, ReviewDTO,
} from '@/types/dto'

export const api06 = (specialty?: string, availableOnly = true) =>
  api<CoachView[]>({ url: '/coaches', method: 'GET', params: { specialty, availableOnly } })
export const api07 = (payload: RelationApplyDTO) =>
  api<IdResultDTO>({ url: '/relations/applications', method: 'POST', data: payload })
export const api08 = (id: string, payload: ConfirmDTO) =>
  api<void>({ url: `/relations/${id}/confirm`, method: 'POST', data: payload })
/** 教练端：查看待自己确认的学员申请（RS_02 学员发起）。 */
export const pendingApplications = () =>
  api<import('@/types/dto').RelationView[]>({ url: '/relations/applications/pending', method: 'GET' })
export const api09 = (id: string, payload: GrantSubmitDTO) =>
  api<GrantSubmitResultDTO>({ url: `/relations/${id}/grants`, method: 'POST', data: payload })
export const api10 = (id: string, type: string) =>
  api<void>({ url: `/relations/${id}/grants/${type}`, method: 'DELETE' })
export const api11 = (id: string, endReason: string) =>
  api<void>({ url: `/relations/${id}`, method: 'DELETE', params: { endReason } })
export const api29 = (id: string, payload?: ReviewDTO) =>
  api<IdResultDTO>({ url: `/relations/${id}/renew`, method: 'POST', data: payload })
/** 暂停关系（RS_04 → RS_05）。 */
export const pauseRelation = (id: string) =>
  api<void>({ url: `/relations/${id}/pause`, method: 'POST' })
/** 恢复关系（RS_05 → RS_04）。 */
export const resumeRelation = (id: string) =>
  api<void>({ url: `/relations/${id}/resume`, method: 'POST' })
