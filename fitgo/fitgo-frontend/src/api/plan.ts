/** M-04 训练计划：API-13～17。 */
import { api } from '@/utils/request'
import type {
  PlanDraftDTO, PlanVersionSubmitDTO, PlanUpdateDTO, DispatchDTO, TodayDTO, IdResultDTO,
} from '@/types/dto'

export const api13 = (payload: PlanDraftDTO) =>
  api<IdResultDTO>({ url: '/plans', method: 'POST', data: payload })
export const api14 = (id: string, payload: PlanVersionSubmitDTO) =>
  api<IdResultDTO>({ url: `/plans/${id}/versions`, method: 'POST', data: payload })
export const api15 = (id: string, payload?: DispatchDTO) =>
  api<IdResultDTO>({ url: `/plans/${id}/dispatch`, method: 'POST', data: payload })
/** 草稿原地编辑：覆盖周历与动作明细，版本号不变。 */
export const apiPlanUpdate = (id: string, payload: PlanUpdateDTO) =>
  api<IdResultDTO>({ url: `/plans/${id}`, method: 'PUT', data: payload })
/** 删除草稿（已派发版本不可删）。 */
export const apiPlanDelete = (id: string) =>
  api<void>({ url: `/plans/${id}`, method: 'DELETE' })
/** 把某版本复制成另一名学员的草稿（模板复用）。 */
export const planCopy = (id: string, relationId: string, changeSummary?: string) =>
  api<IdResultDTO>({ url: `/plans/${id}/copy`, method: 'POST', data: { relationId, changeSummary } })
export const api16 = () => api<TodayDTO>({ url: '/schedules/today', method: 'GET' })
export const api17 = (id: string) =>
  api<void>({ url: `/schedules/${id}/ack`, method: 'POST' })

export interface PlanTemplateView {
  templateId: string
  name: string
  note?: string | null
  totalWeeks: number
  weeklyDays: number
  splitPattern: string
  createdAt?: string
  updatedAt?: string
}
/** 教练计划模板列表。 */
export const planTemplates = () =>
  api<PlanTemplateView[]>({ url: '/coach/plan-templates', method: 'GET' })
/** 保存计划模板：传 planId 从已有版本保存，或直接传按周安排 weeks。 */
export const savePlanTemplate = (payload: {
  name: string; note?: string; planId?: string; totalWeeks?: number; weeklyDays?: number
  splitPattern?: string; weeks?: any[]
}) => api<PlanTemplateView>({ url: '/coach/plan-templates', method: 'POST', data: payload })
/** 删除计划模板。 */
export const deletePlanTemplate = (id: string) =>
  api<void>({ url: `/coach/plan-templates/${id}`, method: 'DELETE' })
/** 套用模板到学员：生成新计划草稿并按周展开日课。 */
export const applyPlanTemplate = (id: string, relationId: string, startDate?: string, changeSummary?: string) =>
  api<{ planId: string; versionNo: number; scheduleCount: number; templateId: string; templateName: string }>({
    url: `/coach/plan-templates/${id}/apply`, method: 'POST', data: { relationId, startDate, changeSummary },
  })
