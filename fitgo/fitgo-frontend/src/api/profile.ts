/** M-02 画像与目标基线：API-04 / 05 / 12；API-12b 计划参数建议。 */
import { api } from '@/utils/request'
import type {
  MeasurementDTO, MeasurementResultDTO, ProfileMeDTO, ProfileDTO, PlanAdviceDTO, BasicInfoDTO,
} from '@/types/dto'

export interface BodyMetric {
  metricId?: string
  recordDate: string
  weightKg?: number | null
  bodyFatPct?: number | null
  waistCm?: number | null
  chestCm?: number | null
  hipCm?: number | null
  armCm?: number | null
  thighCm?: number | null
  note?: string | null
}

export const api04 = (payload: MeasurementDTO) =>
  api<MeasurementResultDTO>({ url: '/profile/measurements', method: 'PUT', data: payload })
export const api05 = () => api<ProfileMeDTO>({ url: '/profile/me', method: 'GET' })
export const api12 = (sid: string) =>
  api<ProfileDTO>({ url: `/students/${sid}/profile`, method: 'GET' })
/** 个人信息：独立于体测版本，改姓名/性别/生日不会生成新的画像版本。 */
export const accountBasic = () => api<BasicInfoDTO>({ url: '/account/basic', method: 'GET' })
export const saveAccountBasic = (payload: BasicInfoDTO) =>
  api<BasicInfoDTO>({ url: '/account/basic', method: 'PUT', data: payload })
/** 系统按画像给出块长与减载参数；教练可全部改写，不自动生效。 */
export const apiPlanAdvice = (sid: string) =>
  api<PlanAdviceDTO>({ url: `/students/${sid}/plan-advice`, method: 'GET' })

/** 学员身体数据记录（体重 / 体脂 / 围度）：同一天按日期覆盖。 */
export const bodyMetrics = (days = 180) =>
  api<BodyMetric[]>({ url: '/profile/metrics', method: 'GET', params: { days } })
export const saveBodyMetric = (payload: BodyMetric) =>
  api<BodyMetric>({ url: '/profile/metrics', method: 'POST', data: payload })
export const deleteBodyMetric = (id: string) =>
  api<{ deleted: boolean }>({ url: `/profile/metrics/${id}`, method: 'DELETE' })
