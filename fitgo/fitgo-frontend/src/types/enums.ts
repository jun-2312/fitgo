/** 四类逐项授权（DT-06.grant_type），默认全关，无「一键全选同意」。 */
export const GrantType = {
  PROFILE_BODY: 'PROFILE_BODY',
  PLAN_SCHEDULE: 'PLAN_SCHEDULE',
  CHECKIN_DETAIL: 'CHECKIN_DETAIL',
  BODY_REPORT: 'BODY_REPORT',
} as const
export type GrantTypeValue = (typeof GrantType)[keyof typeof GrantType]

export const GRANT_LABEL: Record<GrantTypeValue, string> = {
  PROFILE_BODY: '个人画像与体测数据',
  PLAN_SCHEDULE: '训练计划与日课表',
  CHECKIN_DETAIL: '打卡明细',
  BODY_REPORT: '身体指标与阶段报告',
}

/** 关系状态 RS-01～RS-07（需求报告分析书口径）。 */
export const RelationStatus = {
  RS_01: '未绑定', RS_02: '申请中／已被邀请', RS_03: '双向确认＋数据授权',
  RS_04: '服务中', RS_05: '暂停', RS_06: '周期复盘', RS_07: '已解绑',
} as const

/** 三角色（决定功能入口），数据可见性由关系状态与授权项决定（RBAC + ABAC）。 */
export const Role = { STUDENT: 'STUDENT', COACH: 'COACH', ADMIN: 'ADMIN' } as const
export type RoleValue = (typeof Role)[keyof typeof Role]

/** 通用展示映射：把后端枚举码转成可读中文，未命中时原样返回。 */
export function label(map: Record<string, string>, value?: string | null): string {
  if (!value) return '—'
  return map[value] || value
}

export const GoalTypeLabel: Record<string, string> = {
  FAT_LOSS: '减脂', MUSCLE_GAIN: '增肌', CONDITIONING: '体能提升', HABIT: '习惯养成',
}
export const PlanStatusLabel: Record<string, string> = {
  DRAFT: '草稿', DISPATCHED: '已派发', ARCHIVED: '已归档',
}
export const ScheduleStatusLabel: Record<string, string> = {
  PENDING: '待确认', CONFIRMED: '已确认', DONE: '已完成', POSTPONED: '已顺延', CANCELLED: '已取消',
}
export const OperatorRoleLabel: Record<string, string> = {
  STUDENT: '学员', COACH: '教练', ADMIN: '管理员',
}
export const AuditActionLabel: Record<string, string> = {
  STATUS_CHANGE: '状态变更', GRANT_CHANGE: '授权变更', GRANT_OPEN: '授权开启', GRANT_REVOKE: '授权撤销',
  BIND: '绑定', UNBIND: '解绑', DATA_VIEW: '数据查看', ACCESS_DENIED: '越权拦截',
  LOGIN: '登录', PLAN_DISPATCH: '计划派发',
}
export const RefTypeLabel: Record<string, string> = {
  PLAN: '计划', SCHEDULE: '日课', CHECKIN: '打卡', RELATION: '关系',
}

/** 体型自评：仅作训练偏好参考，不用于判断局部减脂。 */
export const BodyShapeLabel: Record<string, string> = {
  RECTANGLE: '直筒型', PEAR: '梨型', HOURGLASS: '沙漏型', APPLE: '苹果型', UNKNOWN: '不确定',
}
/** 目标肌群（顺序即优先级）。 */
export const MuscleLabel: Record<string, string> = {
  CHEST: '胸', BACK: '背', SHOULDER: '肩', ARM: '手臂', CORE: '腹／核心', GLUTE: '臀', LEG: '腿',
}
/** 关节/部位限制：部位码与程度码。 */
export const JointLabel: Record<string, string> = {
  KNEE: '膝', LOW_BACK: '腰／下背', SHOULDER: '肩', ELBOW: '肘',
  WRIST: '腕', HIP: '髋', ANKLE: '踝', NECK: '颈',
}
export const JointLevelLabel: Record<string, string> = {
  NONE: '正常', MILD: '偶有不适', INJURY: '有诊断或旧伤', POST_OP: '术后康复期',
}
/** 性别：SECRET 是「不透露」而不是「未填」，避免被误当成数据缺失。 */
export const GenderLabel: Record<string, string> = {
  MALE: '男', FEMALE: '女', SECRET: '不透露',
}
/** 教练资质状态（t_coach.cert_status）。 */
export const CertStatusLabel: Record<string, string> = {
  PENDING: '待审核', PASSED: '已通过', REJECTED: '已驳回', EXPIRED: '已失效',
}
/** 教练服务状态（t_coach.service_status）。 */
export const ServiceStatusLabel: Record<string, string> = {
  AVAILABLE: '可接收', UNAVAILABLE: '暂不可接收', DISABLED: '已停用',
}

/** 响应式断点 BP-1～BP-5。 */
export const Breakpoints = { BP_1: 1920, BP_2: 1440, BP_3: 1024, BP_4: 768, BP_5: 480 } as const
