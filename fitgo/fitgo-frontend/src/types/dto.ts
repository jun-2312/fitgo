/** 共享 DTO：与后端 common.api.dto 及 scripts/db/schema.sql 逐项对齐，禁止页面另造字段。 */
import type { GrantTypeValue } from './enums'

/**
 * 雪花 ID 统一用字符串承载：18 位 ID 超过 JS 安全整数上限，
 * 用 number 会被静默截断（例 ...977345 → ...977340），导致接口用错 ID。
 */
export type Id = string

export interface PhoneDTO { phone: string }
export interface LoginDTO { phone: string; password: string }
export interface RegisterDTO { phone: string; code: string; password: string }
export interface CoachApplyDTO {
  phone: string; code: string; password: string
  displayName: string; certNo?: string; specialty?: string
  yearsOfExp?: number | null; intro?: string
}
export interface CoachApplyResult { coachId: string; certStatus: string; message: string }
export interface ResetPasswordDTO { phone: string; code: string; newPassword: string }
/** 个人中心修改密码（需原密码；新密码 8-64 位）。 */
export interface ChangePasswordDTO { oldPassword: string; newPassword: string }
export interface TokenPairDTO { accessToken: string; expiresIn: number; role: string; userId: Id }

export interface CoachView {
  coachId: Id; certNo: string; specialty?: string; serviceStatus: string
  activeStudentCnt: number; displayName: string
  /** 教练个人中心维护、对学员公开的画像（可能为空，前端需优雅降级） */
  yearsOfExp?: number | null; intro?: string | null
  specialtyTags?: string[]; audienceTags?: string[]
  /** 教练头像的带时效签名地址；未设置为空串。 */
  avatarUrl?: string
  /** 学员评价平均分（1-5，一位小数）与评价条数；暂无评价为空。 */
  rating?: number | null; ratingCount?: number | null
}
export interface RelationView {
  relationId: Id; studentId: Id; coachId: Id; relationStatus: string
  sourceType: string; cycleNo: number; startedAt: string; endedAt: string; endReason?: string
  createdAt?: string
  studentName?: string
  profileGranted?: boolean
  /** 阶段报告是否已授权，决定教练端「看报告」是否可点。 */
  reportGranted?: boolean
  /** 最近一次有效打卡日期；低敏，不受「打卡明细」授权限制。 */
  lastCheckinDate?: string | null
  todayCheckedIn?: boolean
  /** 脱敏手机号，教练端下拉与昵称一起显示以消歧。 */
  studentPhoneMasked?: string | null
  /** 学员头像的带时效签名地址；未设置为空串。 */
  studentAvatarUrl?: string
}
/** 本人头像上传/移除结果（POST/DELETE /account/avatar）。 */
export interface AvatarView { avatarKey?: string | null; avatarUrl: string }
/** 站内消息的结构化视图。 */
export interface NotifyView {
  raw: string; eventType: string; title: string
  category: 'RELATION' | 'PLAN' | 'CHECKIN' | 'REVIEW' | 'FEEDBACK' | 'SYSTEM'
  content: string; time: string
  /** 消息稳定标识与已读状态：点击标记已读时回传 id */
  id?: string; read?: boolean
}
export interface GrantItemDTO {
  grantType: GrantTypeValue; isGranted: boolean; consentTextVer: string; validUntil: string
}
export interface GrantSubmitDTO { grants: GrantItemDTO[] }
export interface GrantSubmitResultDTO {
  relationId: Id; submitted: number; grantedCount: number; relationStatus: string
}
export interface CurrentRelationDTO {
  relation: RelationView | null; grants: GrantItemDTO[]; history: RelationView[]
  coachName?: string | null; coachCertNo?: string | null; coachAvatarUrl?: string | null
}
export interface RelationApplyDTO { coachId: Id; studentId?: Id; sourceType?: string }
export interface ConfirmDTO { agree: boolean }

export interface MeasurementDTO {
  heightCm?: number; weightKg?: number; bodyFatPct?: number; trainingYears?: number
  weeklyDays?: number; healthLimit?: string; goalType?: string; expectedWeeks?: number
  healthConsent?: boolean
  /** 是否有系统训练基础；false 时服务端按 0 个月处理。 */
  hasTrainingBase?: boolean
  /** 累计系统训练时长（月），由「天/月/年」折算后提交。 */
  trainingMonths?: number
  /** 近 3 个月实际训练频率（天/周）。 */
  trainingFreqPerWeek?: number
  bodyShape?: string
  /** 目标肌群，顺序即优先级，最多 3 项。 */
  targetMuscles?: string[]
  /** 关节/部位限制：键为部位码、值为程度码；仅记录「有情况」的部位。 */
  jointFlags?: Record<string, string>
}
export interface ProfileDTO {
  studentId: Id; levelTag: string; goalTendency?: string; weeklyDays?: number
  versionNo: number; heightCm?: number; weightKg?: number; bodyFatPct?: number
  trainingYears?: number
  hasTrainingBase?: boolean; trainingMonths?: number; trainingFreqPerWeek?: number
  bodyShape?: string; targetMuscles?: string[]; jointFlags?: Record<string, string>
  realName?: string; nickname?: string; gender?: string; age?: number
}
/** 个人信息（M-01）：姓名 / 性别 / 出生日期；age 由后端按生日实时计算。 */
export interface BasicInfoDTO {
  studentId?: Id; nickname?: string; realName?: string
  gender?: string; birthDate?: string; age?: number
  /** 只读：头像对象 key 与带时效签名的头像地址 */
  avatarKey?: string | null; avatarUrl?: string
}
/** 计划参数建议（教练决策辅助，可全部改写）。 */
export interface PlanAdviceDTO {
  studentId: Id; levelTag?: string; levelBasis?: string
  blockWeeks: number; weeklyStepPct: number; deloadIntensityDrop: number; deloadSetCut: number
  deloadNote?: string; suggestedTrainingDays: number[]
  reasons: string[]; cautions: string[]
  loadNote?: string
  loadSuggestions?: Array<{
    exerciseName: string; bestE1rmKg?: number | null; suggestedWeightKg?: number | null
    bestReps?: number | null; note?: string
  }>
}
export interface GoalBaselineDTO {
  goalType: string; targetValue?: number; expectedWeeks: number; baselineAt: string
}
export interface ProfileMeDTO { profile: ProfileDTO | null; baseline: GoalBaselineDTO | null }
export interface MeasurementResultDTO {
  profileId: Id; baselineId: Id | null; levelTag: string
  goalTendency?: string; versionNo: number
}

export interface PlanWeekDTO {
  weekNo: number; trainingDays?: number[]; items?: Record<string, unknown>[]
}
export interface PlanDraftDTO {
  relationId: Id; totalWeeks: number; splitPattern?: string; weeklyDays: number
  items?: Record<string, unknown>[]; changeSummary?: string; trainingDays?: number[]
  weeks?: PlanWeekDTO[]
  /** 开局日期 yyyy-MM-dd；该日期之前的星期几在第 1 周不可排课。 */
  startDate?: string
}
export interface PlanUpdateDTO {
  totalWeeks?: number; splitPattern?: string; changeSummary?: string
  weeks?: PlanWeekDTO[]; trainingDays?: number[]; items?: Record<string, unknown>[]
  startDate?: string
}
export interface PlanVersionDTO {
  planId: Id; versionNo: number; totalWeeks: number; splitPattern: string
  weeklyDays: number; status: string; changeSummary?: string; startDate?: string
}
export interface PlanItemDTO {
  exerciseName: string; muscleGroup: string; sets: number; reps: number
  intensityPct: number; restSec: number
  warmup?: string; substitute?: string; stopCondition?: string
  expectedDurationSec?: number; rpeTarget?: number
}
export interface PlanDayDTO { dayNo: number; rest?: boolean; items: PlanItemDTO[] }
export interface PlanWeekDetailDTO { weekNo: number; trainingDays: number[]; days: PlanDayDTO[] }
export interface PlanDetailDTO extends PlanVersionDTO {
  scheduleCount: number; trainingDays: number[]; startDate: string; endDate: string
  days: PlanDayDTO[]; weeks: PlanWeekDetailDTO[]
}
export interface PlanVersionSubmitDTO {
  changeSummary?: string; items?: Record<string, unknown>[]
  totalWeeks?: number; weeklyDays?: number; splitPattern?: string; trainingDays?: number[]
  weeks?: PlanWeekDTO[]
  startDate?: string
}
export interface DispatchDTO { planId?: Id }
export interface ScheduleView {
  scheduleId: Id; planId: Id; trainDate: string; weekNo: number
  dayNo: number; scheduleStatus: string; postponeCnt: number; reminderAt: string
}
/** TRAIN 有课 / REST 计划窗口内的休息日 / OUT_OF_WINDOW 计划未开始或已结束 / NO_PLAN 无计划 */
export type DayType = 'TRAIN' | 'REST' | 'OUT_OF_WINDOW' | 'NO_PLAN'
export interface TodayDTO {
  relation: RelationView | null; schedule: ScheduleView | null; items: PlanItemView[]
  /** 学员确认接收时间；为空表示还没确认，此时不允许打卡 */
  planReceivedAt?: string
  planVersionNo?: number
  dayType?: DayType
  planStartDate?: string; planEndDate?: string
  nextTrainDate?: string; nextWeekNo?: number
}
/** 日课里的计划动作（t_plan_exercise）：打卡按 itemId 逐组录入。 */
export interface PlanItemView {
  itemId: Id; scheduleId: Id; exerciseName: string; muscleGroup?: string
  sets: number; reps: number; intensityPct: number; restSec: number
  /** 科学执行字段：全部可选，未填则按通用提示处理 */
  warmup?: string; substitute?: string; stopCondition?: string
  expectedDurationSec?: number; rpeTarget?: number
}

export interface CheckinSetDTO {
  setNo: number; weightKg: number; reps: number; rpe: number; photoKey?: string
  planExerciseId?: Id; exerciseName?: string
  /** 本次实际做的动作（替换/降级时填写），空=按计划动作。 */
  actualExercise?: string
  /** 该组后实测组间歇（秒，0-1800），可选。 */
  restActualSec?: number
  /** 计时动作本组实际用时（秒，0-3600），可选。 */
  durationSec?: number
}
export interface CheckinSubmitDTO {
  scheduleId: Id; idempotencyKey: string; sets: CheckinSetDTO[]
  /** 本次训练总时长（分钟，1-600），可选。 */
  durationMin?: number
}
export interface CheckinResultDTO {
  sessionId: Id; recordIds: Id[]; volumeKg: number; executionRate: number; plannedSets?: number
}
/** 训练照片/视频上传结果（POST /photos/upload）。 */
export interface PhotoUploadDTO {
  key: string; url: string; name?: string; contentType?: string
  mediaType?: 'IMAGE' | 'VIDEO' | string; size?: number
}
/** 教练／管理员端补交历史打卡时选中的日课动作（后端 StudentScheduleView.PlanItem）。 */
export interface StudentScheduleItem {
  itemId: Id; scheduleId: Id; exerciseName: string; muscleGroup?: string
  sets: number; reps: number; intensityPct?: number; restSec?: number; rpeTarget?: number | null
}
/** 学员当前生效计划下的一节日课（后端 StudentScheduleView）。 */
export interface StudentScheduleView {
  scheduleId: Id; planId: Id; trainDate: string; weekNo?: number; dayNo?: number
  scheduleStatus: string; items: StudentScheduleItem[]
}
/** 教练／管理员代录补交打卡请求体：近 14 天内任意日期；无日课时按模板克隆补录日课。 */
export interface CheckinBackfillDTO {
  trainDate: string
  templateScheduleId?: Id | null
  idempotencyKey: string
  sets: CheckinSetDTO[]
}
export interface BackfillResultDTO extends CheckinResultDTO {
  trainDate: string; studentId: Id; scheduleId?: Id; newSchedule?: boolean
}
export interface PhotoCredentialDTO {
  bucket: string; key: string; expiresIn: number; uploadUrl: string
}
export interface SummaryView {
  statDate: string; plannedSets: number; doneSets: number
  executionRate: number; volumeKg: number; streakDays: number
}
export interface SummaryResultDTO { latest: SummaryView | null; recent: SummaryView[] }
export interface SetRecordView {
  recordId?: Id; setNo: number; planExerciseId?: Id; actualExercise?: string; weightKg: number; reps: number; rpe: number
  estimated1Rm: number; occurredAt: string
  /** 实测组间歇与计时动作用时（秒），未记录为空。 */
  restActualSec?: number; durationSec?: number
  photoKey?: string; photoUrl?: string
  /** 多张凭证拆分后的 key 与签名地址（与 photoKeys 同序；单张时长度为 1） */
  photoKeys?: string[]; photoUrls?: string[]
}
export interface DashboardView {
  studentId: Id; executionRate: number; volumeKg: number
  streakDays: number; last7Days: SummaryView[]
  /** 当日无派发日课（自由训练）：执行率不适用，展示「自由训练」而不是百分比。 */
  freeTraining?: boolean
}

export interface FeedbackDTO {
  relationId: Id; refType: string; refId: Id; msgType: string; content: string
}
export interface QuestionDTO { content: string }
export interface ReplyDTO { content: string }
export interface MetricPart {
  label: string; value: string; unit?: string; note?: string
  /** good / warn / normal，用于状态着色；可空 */
  tone?: string
}
export interface MetricView {
  key: string; label: string; value: string; unit: string
  explain: string; note: string; tone: string; percent?: number
  /** 分项明细（如累计容量按肌群拆分）；无分项时为空 */
  parts?: MetricPart[]
}
export interface MuscleSetView {
  muscle: string; setsDone: number; setsPlanned: number
  weeklySets: number; weeklyPlanned: number; volumeKg: number; avgRpe: number
  trainDays: number; minSets: number; maxSets: number
  verdict: string; verdictText: string; explain: string
  /** 该肌群参考区间的推导依据（按画像个性化）。 */
  rangeBasis?: string
}
export interface DayMark {
  statDate: string; plannedSets: number; doneSets: number
  state: 'DONE' | 'PARTIAL' | 'MISSED' | 'EXTRA' | 'REST' | 'FUTURE' | 'PAUSED'
}
/** 阶段报告里的一条批注或主观反馈。 */
export interface ReportFeedbackView {
  feedbackId: Id; authorRole: 'COACH' | 'STUDENT'
  fatigue?: number | null; soreness?: number | null; sleepHours?: number | null
  painParts?: string | null; content?: string | null; createdAt: string
}
export interface ReportFeedbackDTO {
  fatigue?: number; soreness?: number; sleepHours?: number; painParts?: string; content?: string
}
export interface ReportView {
  cycleId: Id; studentId: Id; cycleNo: number; executionRate: number
  volumeKg: number; levelTag: string; generatedAt: string
  weeks: number; windowStart: string; windowEnd: string
  plannedDays: number; doneDays: number; plannedSets: number; doneSets: number
  avgRpe: number; unmappedSets: number
  metrics: MetricView[]; muscles: MuscleSetView[]; days: DayMark[]
  highlights: string[]; disclaimer: string
  studentName?: string
  /** 参考区间的推导依据（个性化），不再是全员同一把尺子。 */
  ruleBasis?: string
  /** 窗口样本是否足以下判定；false 时肌肉条目为 INSUFFICIENT。 */
  dataSufficient?: boolean
  withheldNote?: string
  coachNote?: ReportFeedbackView | null
  selfReports?: ReportFeedbackView[]
  /** 本期教练复盘结论（按关系 + 周期号存档） */
  conclusion?: string | null
}
/** 低敏出勤：只回答哪天该练、哪天练过。 */
export interface AttendanceView {
  studentId: Id; studentName?: string
  windowStart: string; windowEnd: string; windowDays: number
  plannedDays: number; doneDays: number; missedDays: number
  lastCheckinDate?: string | null; streakDays: number
  days: DayMark[]; note: string
}
/** 教练个人中心。 */
export interface CoachProfileView {
  coachId: Id; displayName: string; phoneMasked: string
  certNo: string; certStatus: string; serviceStatus: string; activeStudentCnt: number
  specialty?: string | null; yearsOfExp?: number | null; intro?: string | null
  specialtyTags: string[]; audienceTags: string[]; updatedAt: string
  /** 头像对象 key 与带时效签名的头像地址 */
  avatarKey?: string | null; avatarUrl?: string
}
export interface CoachProfileDTO {
  yearsOfExp?: number | null; intro?: string | null
  specialtyTags?: string[]; audienceTags?: string[]
}
/** 后台教练审核条目（仅元数据）。 */
export interface AdminCoachView {
  coachId: Id; displayName: string; certNo: string; certStatus: string; serviceStatus: string
  specialty?: string | null; yearsOfExp?: number | null; activeStudentCnt: number
  intro?: string | null; updatedAt: string
}
export interface ReviewDTO { conclusion: string; nextCycleWeeks?: number }
export interface EvaluationDTO { relationId: Id; score: number; content?: string }
export interface AuditLogDTO {
  logId: Id; actionType: string; operatorRole: string; traceId: string; createdAt: string
}
export interface IdResultDTO {
  relationId?: Id; feedbackId?: Id; planId?: Id; scheduleCount?: number; versionNo?: number; status?: string
}

/** 教练查看自己的评分与学员评价（后端 /coach/evaluations）。 */
export interface CoachEvaluationRow {
  evaluationId: Id
  score: number
  content?: string | null
  cycleNo?: number | null
  studentName?: string | null
  evaluatedAt?: string | null
}
export interface CoachEvaluationsView {
  avg?: number | null
  count: number
  rows: CoachEvaluationRow[]
}

/** 统一分页响应：后端 PageResult<T>（page 从 1 开始）。 */
export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
  pages: number
}
/** 站内消息游标分页视图（/notify/page）。 */
export interface NotifyPageView {
  items: NotifyView[]
  hasMore: boolean
  nextBeforeId?: string | null
  unread: number
}
/** 管理端动作库条目（含启用状态）。 */
export interface AdminExerciseView {
  exerciseId: Id; name: string; muscleGroup: string; equipment?: string | null
  defaultSets: number; defaultReps: number; defaultIntensityPct: number; defaultRestSec: number
  defaultRpe?: number | null; warmup?: string | null; substitute?: string | null; stopCondition?: string | null
  demoUrl?: string | null; keyPoints?: string | null; commonMistakes?: string | null
  source: string; enabled: number
}
export interface ExerciseSaveDTO {
  name: string; muscleGroup: string; equipment?: string
  sets?: number; reps?: number; intensityPct?: number; restSec?: number; rpe?: number | null
  warmup?: string; substitute?: string; stopCondition?: string
  demoUrl?: string; keyPoints?: string; commonMistakes?: string
}
