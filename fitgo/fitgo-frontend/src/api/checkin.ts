/** M-05 训练打卡：API-18～21 + 教练／管理员补交历史打卡。 */
import { api } from '@/utils/request'
import type {
  BackfillResultDTO, CheckinBackfillDTO, Id, CheckinSubmitDTO, CheckinResultDTO, PhotoCredentialDTO,
  PhotoUploadDTO, StudentScheduleView, SummaryResultDTO, SetRecordView,
} from '@/types/dto'

export const api18 = (payload: CheckinSubmitDTO) =>
  api<CheckinResultDTO>({ url: '/checkins', method: 'POST', data: payload })
export const api19 = (photoKey?: string) =>
  api<PhotoCredentialDTO>({ url: '/checkins/photos/credential', method: 'POST', data: { photoKey } })
/** 上传本次打卡的照片或视频（multipart，≤10MB）；不手动设 Content-Type，交给浏览器带 boundary。 */
export const uploadCheckinMedia = (file: File) => {
  const form = new FormData()
  form.append('file', file)
  return api<PhotoUploadDTO>({ url: '/photos/upload', method: 'POST', data: form, timeout: 60000 })
}
/** 学员撤回自己误录的一组（重算会话容量与当日汇总）。 */
export const removeCheckinSet = (recordId: string) =>
  api<{ recordId: Id; executionRate?: number; sessionRemoved?: boolean }>({ url: `/checkins/${recordId}`, method: 'DELETE' })
export const api20 = (days = 7) =>
  api<SummaryResultDTO>({ url: '/checkins/summary', method: 'GET', params: { days } })
export const api21 = (sid: string, date?: string) =>
  api<SetRecordView[]>({ url: `/students/${sid}/checkins`, method: 'GET', params: { date } })

/** 学员当前生效计划下的日课（含动作），补交打卡时选日期与动作用。 */
export const studentSchedules = (sid: string, relationId?: string) =>
  api<StudentScheduleView[]>({ url: `/students/${sid}/schedules`, method: 'GET', params: { relationId } })
/** 教练／管理员代学员补交「近 14 天内任意一天」的训练打卡，按所选日期写入。 */
export const backfillCheckin = (sid: string, payload: CheckinBackfillDTO) =>
  api<BackfillResultDTO>({ url: `/students/${sid}/checkins/backfill`, method: 'POST', data: payload })

export interface PhotoTimelineItem {
  recordId: string
  date: string
  time: string
  exerciseName: string
  mediaType: 'IMAGE' | 'VIDEO'
  url: string
}
/** 本人打卡照片/视频时间轴（前后对比用，地址带时效签名）。 */
export const myTrainingPhotos = (limit = 24) =>
  api<PhotoTimelineItem[]>({ url: '/checkins/photos', method: 'GET', params: { limit } })
