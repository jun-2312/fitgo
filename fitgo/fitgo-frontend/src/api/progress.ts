/** 成绩进步曲线（估算 1RM，1~10 次上限）与打卡页「上次成绩」：由打卡记录派生。 */
import { api } from '@/utils/request'

export interface ExerciseCurvePoint {
  statDate: string
  exerciseName: string
  e1rmKg: number | null
  weightKg: number
  reps: number
  metricType: 'E1RM' | 'REPS'
  metricValue: number
}
export interface ExerciseCurveExercise {
  exerciseName: string
  metricType: 'E1RM' | 'REPS'
  first: ExerciseCurvePoint
  latest: ExerciseCurvePoint
  best: ExerciseCurvePoint
  sessions: number
  points: ExerciseCurvePoint[]
}
export interface ExerciseCurveView {
  repCap: number
  windowDays: number
  totalExercises: number
  exercises: ExerciseCurveExercise[]
}
/** 学员查看自己的各动作成绩进步曲线（默认近 84 天，每日取最佳估算 1RM 组）。 */
export const myExerciseCurve = (days = 84) =>
  api<ExerciseCurveView>({ url: '/student/exercise-progress', method: 'GET', params: { days } })
/** 教练查看学员成绩曲线（需学员开启「打卡明细」授权）。 */
export const coachExerciseCurve = (sid: string, days = 84) =>
  api<ExerciseCurveView>({ url: `/students/${sid}/exercise-curve`, method: 'GET', params: { days } })

export interface LastPerformanceSet {
  setNo: number
  weightKg: number
  reps: number
}
export interface LastPerformance {
  exerciseName: string
  statDate: string
  sets: LastPerformanceSet[]
}
/** 打卡页「上次成绩」：每个动作最近一个训练日（早于今天）的逐组重量 × 次数，用于预填。 */
export const studentLastPerformance = (names: string[]) =>
  api<LastPerformance[]>({ url: '/student/last-performance', method: 'GET', params: { names: names.join(',') } })
