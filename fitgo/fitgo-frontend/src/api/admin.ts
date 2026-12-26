/** M-08 轻量审核后台：API-30（仅元数据，IDX-07 脱敏）+ 教练审核 / 服务状态；列表统一 page/size 分页。 */
import { api } from '@/utils/request'
import type { AdminCoachView, AuditLogDTO, PageResult } from '@/types/dto'

export interface AuditQuery { actionType?: string; operatorId?: string; page?: number; size?: number }
export const api30 = (params?: AuditQuery) =>
  api<PageResult<AuditLogDTO>>({ url: '/admin/audit-logs', method: 'GET', params })

export const adminOverview = () =>
  api<{ totalCoaches: number; pendingCoaches: number; passedCoaches: number; availableCoaches: number }>(
    { url: '/admin/overview', method: 'GET' })

export const adminCoaches = (certStatus?: string, page = 1, size = 10) =>
  api<PageResult<AdminCoachView>>({ url: '/admin/coaches', method: 'GET', params: { certStatus, page, size } })

/** 资质审核：PASSED / REJECTED / EXPIRED / PENDING。 */
export const adminCertStatus = (coachId: string, certStatus: string) =>
  api<void>({ url: `/admin/coaches/${coachId}/cert-status`, method: 'POST', data: { certStatus } })

/** 服务状态：AVAILABLE / UNAVAILABLE / DISABLED。 */
export const adminServiceStatus = (coachId: string, serviceStatus: string) =>
  api<void>({ url: `/admin/coaches/${coachId}/service-status`, method: 'POST', data: { serviceStatus } })

/** 运营看板（仅汇总元数据，不含任何学员明细）。 */
export interface AdminDashboard {
  studentTotal: number
  studentNormal: number
  coaches: { totalCoaches: number; pendingCoaches: number; passedCoaches: number; availableCoaches: number }
  relations: { active: number; pending: number; ended: number; total: number }
  adjusts: { pending: number; approved: number; rejected: number; cancelled: number; total: number }
  window: { from: string; to: string; plannedSets: number; doneSets: number; completionRate?: number | null }
  trend: { statDate: string; plannedSets: number; doneSets: number; activeStudents: number }[]
  coachLoad: { coachId: string; displayName: string; activeStudentCnt: number; serviceStatus: string }[]
}

export const adminDashboard = () =>
  api<AdminDashboard>({ url: '/admin/dashboard', method: 'GET' })

/** 学员管理列表（脱敏，可按姓名/昵称/ID 搜索，分页）。 */
export interface AdminStudentRow {
  studentId: string; nickname?: string; realName?: string; gender?: string
  accountStatus: string; createdAt?: string; lastLoginAt?: string
  relationStatus?: string; coachName?: string
}
export const adminStudents = (keyword?: string, page = 1, size = 10) =>
  api<PageResult<AdminStudentRow>>({ url: '/admin/students', method: 'GET', params: { keyword, page, size } })
/** 学员账号状态：NORMAL 恢复 / FROZEN 冻结。 */
export const adminStudentStatus = (studentId: string, accountStatus: string) =>
  api<void>({ url: `/admin/students/${studentId}/status`, method: 'POST', data: { accountStatus } })
export interface AdminFeedbackRow {
  feedbackId: string; relationId: string; senderRole: string; refType: string; msgType: string
  content: string; createdAt: string; coachName?: string; studentName?: string
}
export const adminFeedback = (page = 1, size = 10) =>
  api<PageResult<AdminFeedbackRow>>({ url: '/admin/feedback', method: 'GET', params: { page, size } })
export interface AdminEvaluationRow {
  evaluationId: string; relationId: string; cycleNo: number; score: number; content?: string
  createdAt: string; coachName?: string; studentName?: string
}
export const adminEvaluations = (page = 1, size = 10) =>
  api<PageResult<AdminEvaluationRow>>({ url: '/admin/evaluations', method: 'GET', params: { page, size } })
export interface AdminCoachRating { coachId: string; coachName?: string; avgScore: number; cnt: number }
export const adminCoachRatings = () =>
  api<AdminCoachRating[]>({ url: '/admin/coach-ratings', method: 'GET' })
/** 推送系统公告给全体学员与教练。 */
export const adminAnnounce = (content: string) =>
  api<{ pushed: number }>({ url: '/admin/announcements', method: 'POST', data: { content } })
