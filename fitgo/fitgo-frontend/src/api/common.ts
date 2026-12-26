/** 附属只读端点（不新增 API 编号）：关系状态、学员列表、字典、消息、互动、计划版本。 */
import { api } from '@/utils/request'
import type {
  CurrentRelationDTO, RelationView, GrantItemDTO, PlanVersionDTO, PlanDetailDTO, NotifyView, NotifyPageView,
} from '@/types/dto'
import type { GrantTypeValue } from '@/types/enums'

export const currentRelation = () =>
  api<CurrentRelationDTO>({ url: '/relations/current', method: 'GET' })
export const coachStudents = () =>
  api<RelationView[]>({ url: '/relations/students', method: 'GET' })
/** 教练暂停中的学员（RS_05），用于恢复关系。 */
export const coachPausedStudents = () =>
  api<RelationView[]>({ url: '/relations/students/paused', method: 'GET' })
export const grantDict = () =>
  api<{ grantType: GrantTypeValue; label: string; revokeEffect: string; defaultGranted: boolean }[]>(
    { url: '/dict/grants', method: 'GET' })
export const exerciseDict = () =>
  api<string[]>({ url: '/dict/exercises', method: 'GET' })
export const notifications = () =>
  api<string[]>({ url: '/notify/me', method: 'GET' })
/** 结构化站内消息：后端已拆出事件类型、中文标题与大类，前端按类分组。 */
export const notificationsStructured = () =>
  api<NotifyView[]>({ url: '/notify/structured', method: 'GET' })
/** 消息游标分页：beforeId 为空取最新一页；返回 items/hasMore/nextBeforeId/unread。 */
export const notifyPage = (params?: { beforeId?: string; limit?: number }) =>
  api<NotifyPageView>({ url: '/notify/page', method: 'GET', params })
/** 顶栏未读角标轮询：只返回未读数，不加载消息体。 */
export const notifyUnread = () =>
  api<{ unread: number }>({ url: '/notify/unread', method: 'GET' })
/** 标记站内消息已读：ids 指定消息，all=true 全部已读；返回剩余未读数。 */
export const markNotifyRead = (payload: { ids?: string[]; all?: boolean }) =>
  api<{ unread: number }>({ url: '/notify/read', method: 'POST', data: payload })
export const feedbackList = (relationId: string) =>
  api<unknown[]>({ url: '/feedback/list', method: 'GET', params: { relationId } })
export const planVersions = (relationId: string) =>
  api<PlanVersionDTO[]>({ url: '/plans/versions', method: 'GET', params: { relationId } })
/** 某一版本的完整内容（周期信息 + 按训练日分组的动作明细）。 */
export const planDetail = (planId: string) =>
  api<PlanDetailDTO>({ url: `/plans/${planId}`, method: 'GET' })
