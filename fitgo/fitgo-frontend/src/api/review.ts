/** M-07 复盘与评价：API-26～28（API-29 归属 M-03）+ 报告批注／主观反馈／低敏出勤。 */
import { api } from '@/utils/request'
import type {
  AttendanceView, CoachEvaluationsView, ReportFeedbackDTO, ReportFeedbackView, ReportView, ReviewDTO, EvaluationDTO,
} from '@/types/dto'
import type { BodyMetric } from './profile'

export const api26 = (cycleId: string, sid: string) =>
  api<ReportView>({ url: `/reports/${cycleId}`, method: 'GET', params: { sid } })
export const api27 = (cycleId: string, payload: ReviewDTO) =>
  api<void>({ url: `/reviews/${cycleId}`, method: 'POST', data: payload })
export const api28 = (payload: EvaluationDTO) =>
  api<void>({ url: '/evaluations', method: 'POST', data: payload })

/** 教练批注（服务中关系即可，不需要「身体指标与阶段报告」授权）。 */
export const reportCoachNote = (cycleId: string, payload: ReportFeedbackDTO) =>
  api<ReportFeedbackView>({ url: `/reports/${cycleId}/notes`, method: 'POST', data: payload })
/** 学员本期主观反馈：疲劳 / 酸痛 / 睡眠 / 疼痛部位 / 文字。 */
export const reportSelfFeedback = (cycleId: string, payload: ReportFeedbackDTO) =>
  api<ReportFeedbackView>({ url: `/reports/${cycleId}/self-report`, method: 'POST', data: payload })
/** 低敏出勤（应练/实练天数、最近打卡日、逐日状态），不含重量次数。 */
export const studentAttendance = (sid: string, relationId?: string, days = 28) =>
  api<AttendanceView>({
    url: `/students/${sid}/attendance`, method: 'GET',
    params: { relationId, days },
  })

/** 教练查看自己的评分汇总与最近学员评价。 */
export const coachEvaluations = (limit = 20) =>
  api<CoachEvaluationsView>({ url: '/coach/evaluations', method: 'GET', params: { limit } })

export interface TrainingLoadWeek {
  weekNo: number; startDate: string; endDate: string
  sets: number; volumeKg: number; trainingDays: number; avgRpe?: number | null
}
export interface TrainingLoadView {
  relationId?: string | null; studentId?: string | null; studentName?: string | null
  risk: 'HIGH' | 'LOW' | 'OK' | 'COLLECTING'
  advice: string
  ratio?: number | null
  painReports: number
  acuteVolumeKg: number
  chronicWeeklyVolumeKg: number
  sets7: number; days7: number; avgRpe7?: number | null
  /** 数据积累进度：近 28 天窗口内最早一条记录距今天数（上限 28）；不足 28 天不判定 HIGH/LOW */
  dataDays?: number
  dataDaysNeeded?: number
  enoughData?: boolean
  weeks: TrainingLoadWeek[]
  suggestDeload: { intensityDrop: number; setCut: number; note: string }
}
/** 学员查看自己的训练负荷与恢复度。 */
export const myTrainingLoad = (weeks = 8) =>
  api<TrainingLoadView>({ url: '/student/load', method: 'GET', params: { weeks } })
/** 教练查看某学员的训练负荷与恢复度（含减载建议）。 */
export const coachTrainingLoad = (relationId: string, weeks = 8) =>
  api<TrainingLoadView>({ url: `/coach/relations/${relationId}/load`, method: 'GET', params: { weeks } })

export interface WorkbenchDay {
  date: string; status: 'DONE' | 'PARTIAL' | 'MISSED' | 'PENDING' | 'PLANNED' | 'EXTRA' | 'REST'
  plannedSets: number; doneSets: number; volumeKg: number
}
export interface WorkbenchStudent {
  relationId: string; studentId: string; studentName?: string; relationStatus: string
  lastCheckinDate?: string | null
  trainDays: number; doneDays: number; missedDays: number
  days: WorkbenchDay[]
  loadRisk?: 'HIGH' | 'LOW' | 'OK' | 'COLLECTING'
  loadRatio?: number | null
  loadAdvice?: string
}
export interface WorkbenchView { from: string; to: string; today: string; students: WorkbenchStudent[] }
/** 教练工作台周历：名下学员逐日状态与负荷风险。 */
export const coachWorkbench = (from?: string, to?: string) =>
  api<WorkbenchView>({ url: '/coach/workbench', method: 'GET', params: { from, to } })

export interface CoachBodyMetricView {
  relationId: string
  studentId: string
  granted: boolean
  /** 未授权时的明确提示文案 */
  message?: string
  metrics: BodyMetric[]
}
/** 教练查看学员身体数据趋势（需学员开启「个人画像与体测数据」授权；未授权返回 granted=false）。 */
export const coachBodyMetrics = (relationId: string, days = 180) =>
  api<CoachBodyMetricView>({ url: `/coach/relations/${relationId}/metrics`, method: 'GET', params: { days } })

export interface TodoEntry {
  relationId: string
  studentName: string
  feedbackId?: string
  painParts?: string | null
  exerciseName?: string | null
  createdAt?: string
  grantType?: string
  grantLabel?: string
  validUntil?: string
  daysLeft?: number
  lastCheckinDate?: string | null
  days?: number
  relationStatus?: string
  lastDate?: string
  count?: number
  summary?: string
}
export interface TodoItem {
  type: 'PAIN_FEEDBACK' | 'FEEDBACK' | 'GRANT_EXPIRING' | 'NO_CHECKIN' | 'NEW_METRIC'
  priority: number
  count: number
  action: 'feedback' | 'relation' | 'student'
  title: string
  desc: string
  students: TodoEntry[]
}
export interface CoachTodoView {
  generatedAt: string
  total: number
  summary: {
    pendingFeedback: number
    painFeedback: number
    expiringGrants: number
    inactiveStudents: number
    newMetrics: number
  }
  items: TodoItem[]
}
/** 教练待办中心：首屏汇总待处理反馈 / 连续未打卡 / 授权将到期 / 新身体数据，按紧急度排序。 */
export const coachTodo = () =>
  api<CoachTodoView>({ url: '/coach/todo', method: 'GET' })
