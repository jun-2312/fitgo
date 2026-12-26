/** M-06 反馈与互动：API-22～25。 */
import { api } from '@/utils/request'
import type {
  DashboardView, FeedbackDTO, QuestionDTO, ReplyDTO, IdResultDTO,
} from '@/types/dto'

export const api22 = (sid: string) =>
  api<DashboardView>({ url: `/students/${sid}/dashboard`, method: 'GET' })
export const api23 = (payload: FeedbackDTO) =>
  api<IdResultDTO>({ url: '/feedback', method: 'POST', data: payload })
export const api24 = (payload: QuestionDTO) =>
  api<IdResultDTO>({ url: '/questions', method: 'POST', data: payload })
export const api25 = (id: string, payload: ReplyDTO) =>
  api<IdResultDTO>({ url: `/questions/${id}/reply`, method: 'POST', data: payload })

export interface TrainingFeedbackPayload {
  fatigue?: number | null
  soreness?: number | null
  painParts?: string
  /** 相关动作：出现不适/疼痛时对应的动作名称（选填） */
  exerciseName?: string
  note?: string
}
export interface TrainingFeedbackView {
  feedbackId: string
  relationId: string
  studentId: string
  studentName?: string
  fatigue?: number | null
  soreness?: number | null
  painParts?: string | null
  exerciseName?: string | null
  note?: string | null
  status: 'PENDING' | 'HANDLED'
  reply?: string | null
  createdAt?: string
  handledAt?: string | null
  /** 疼痛反馈高危标记（疼痛部位非空） */
  highRisk?: boolean
  /** 固定安全提示：暂停该动作、必要时咨询专业人士；不构成医疗建议 */
  safetyTip?: string
}
/** 学员提交训练后反馈（疲劳/酸痛/疼痛部位/备注），会通知教练并进入待处理。 */
export const submitTrainingFeedback = (payload: TrainingFeedbackPayload) =>
  api<TrainingFeedbackView>({ url: '/student/training-feedback', method: 'POST', data: payload })
/** 教练查看学员训练后反馈（默认待处理）。 */
export const coachTrainingFeedbacks = (status: 'PENDING' | 'HANDLED' | '' = 'PENDING', limit = 50) =>
  api<TrainingFeedbackView[]>({ url: '/coach/training-feedback', method: 'GET', params: { status, limit } })
/** 学员查看自己的训练后反馈与教练回复。 */
export const myTrainingFeedbacks = (limit = 20) =>
  api<TrainingFeedbackView[]>({ url: '/student/training-feedback', method: 'GET', params: { limit } })
/** 教练名下反馈的待处理 / 已处理计数。 */
export const coachFeedbackCounts = () =>
  api<{ pending: number; handled: number }>({ url: '/coach/training-feedback/summary', method: 'GET' })
/** 教练处理训练后反馈（处理后会通知学员）。 */
export const coachHandleFeedback = (id: string, reply?: string) =>
  api<TrainingFeedbackView>({ url: `/coach/training-feedback/${id}/handle`, method: 'POST', data: { reply } })
