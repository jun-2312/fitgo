/** 附属：训练日调休申请与教练审批。 */
import { api } from '@/utils/request'

export interface AdjustView {
  adjustId: string
  relationId: string
  studentId: string
  studentName?: string
  coachId: string
  fromDate: string
  toDate: string
  reason?: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
  rejectReason?: string
  createdAt: string
  handledAt?: string
}

export interface AdjustCalendarDay {
  date: string
  status: string
  weekNo?: number
  dayNo?: number
  postponeCnt?: number
}

export interface AdjustCalendar {
  planVersionNo?: number
  planStart: string
  planEnd: string
  days: AdjustCalendarDay[]
}

export const apiAdjustCalendar = () =>
  api<AdjustCalendar>({ url: '/schedules/adjust/calendar', method: 'GET' })

export const apiAdjustApply = (payload: { fromDate: string; toDate: string; reason?: string }) =>
  api<AdjustView>({ url: '/schedules/adjust', method: 'POST', data: payload })

export const apiAdjustMine = () =>
  api<AdjustView[]>({ url: '/schedules/adjust/mine', method: 'GET' })

export const apiAdjustCancel = (id: string) =>
  api<void>({ url: `/schedules/adjust/${id}/cancel`, method: 'POST' })

export const apiAdjustCoachList = () =>
  api<AdjustView[]>({ url: '/schedules/adjust/coach', method: 'GET' })

export const apiAdjustReview = (id: string, payload: { approve: boolean; reason?: string }) =>
  api<AdjustView>({ url: `/schedules/adjust/${id}/review`, method: 'POST', data: payload })
