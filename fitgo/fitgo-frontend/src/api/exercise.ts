/** 动作字典（t_exercise）：后端 M-04；动作进步曲线来自 M-05 打卡记录（需 CHECKIN_DETAIL 授权）。 */
import { api } from '@/utils/request'

export interface ExerciseView {
  exerciseId: string
  name: string
  muscleGroup: string
  equipment?: string | null
  defaultSets: number
  defaultReps: number
  defaultIntensityPct: number
  defaultRestSec: number
  defaultRpe?: number | null
  warmup?: string | null
  substitute?: string | null
  stopCondition?: string | null
  demoUrl?: string | null
  keyPoints?: string | null
  commonMistakes?: string | null
  source: 'BUILTIN' | 'COACH'
}

export interface ExerciseCreate {
  name: string
  muscleGroup: string
  equipment?: string | null
  sets?: number
  reps?: number
  intensityPct?: number
  restSec?: number
  rpe?: number | null
  warmup?: string | null
  substitute?: string | null
  stopCondition?: string | null
  demoUrl?: string | null
  keyPoints?: string | null
  commonMistakes?: string | null
}

export interface ExerciseProgressPoint {
  statDate: string
  exerciseName: string
  maxWeightKg: number
  volumeKg: number
  setsDone: number
  topReps: number
}

/** 动作字典列表：内置动作 + 当前教练自建动作；可按肌群/关键字过滤。 */
export const exerciseLibrary = (params?: { muscleGroup?: string; keyword?: string }) =>
  api<ExerciseView[]>({ url: '/exercises', method: 'GET', params })

/** 教练把自建动作存入字典（仅本人可见），同名会被拒绝。 */
export const exerciseCreate = (data: ExerciseCreate) =>
  api<ExerciseView>({ url: '/exercises', method: 'POST', data })

/** 停用动作：内置仅管理员可停用，自建仅本人可停用。 */
export const exerciseDisable = (id: string) =>
  api<void>({ url: `/exercises/${id}/disable`, method: 'POST' })

/** 近 N 天按「日期 + 动作」的进步曲线（有效组 RPE ≥ 6），需学员开启「打卡明细」授权。 */
export const exerciseProgress = (studentId: string, days = 56) =>
  api<ExerciseProgressPoint[]>({ url: `/students/${studentId}/exercise-progress`, method: 'GET', params: { days } })
