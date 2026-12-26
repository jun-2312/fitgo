/** 管理端动作库维护：/admin/exercises（仅 ADMIN）。 */
import { api } from '@/utils/request'
import type { AdminExerciseView, ExerciseSaveDTO } from '@/types/dto'

export const adminExercises = (params?: { muscleGroup?: string; keyword?: string; enabled?: number }) =>
  api<AdminExerciseView[]>({ url: '/admin/exercises', method: 'GET', params })

export const adminCreateExercise = (data: ExerciseSaveDTO) =>
  api<AdminExerciseView>({ url: '/admin/exercises', method: 'POST', data })

export const adminUpdateExercise = (id: string, data: ExerciseSaveDTO) =>
  api<AdminExerciseView>({ url: `/admin/exercises/${id}`, method: 'PUT', data })

export const adminExerciseStatus = (id: string, enabled: boolean) =>
  api<AdminExerciseView>({ url: `/admin/exercises/${id}/status`, method: 'POST', data: { enabled } })
