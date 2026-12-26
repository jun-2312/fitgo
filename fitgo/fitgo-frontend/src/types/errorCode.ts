/**
 * 全局错误码枚举（与后端 com.gs.fitgo.common.exception.ErrorCode 逐项对应）。
 * 分段：40 认证与权限 / 409 状态与授权冲突 / 422 参数校验 / 429 限流 / 500 内部错误。
 * 前后端共用一份，禁止硬编码提示字符串。
 */
export const ErrorCode = {
  OK: 20000,
  UNAUTHORIZED: 40101,
  TOKEN_EXPIRED: 40102,
  TOKEN_REVOKED: 40103,
  FORBIDDEN_ROLE: 40302,
  RELATION_INVALID: 40303,
  GRANT_REQUIRED: 40901,
  COACH_CAPACITY_FULL: 40902,
  STATE_CONFLICT: 40905,
  PARAM_INVALID: 42201,
  RATE_LIMITED: 42901,
  INTERNAL_ERROR: 50000,
} as const

export type ErrorCodeValue = (typeof ErrorCode)[keyof typeof ErrorCode]

export const ERROR_MESSAGE: Record<number, string> = {
  [ErrorCode.OK]: '成功',
  [ErrorCode.UNAUTHORIZED]: '未登录',
  [ErrorCode.TOKEN_EXPIRED]: '令牌过期',
  [ErrorCode.TOKEN_REVOKED]: '令牌已吊销',
  [ErrorCode.FORBIDDEN_ROLE]: '当前账号无权访问该页面',
  [ErrorCode.RELATION_INVALID]: '指导关系已结束，无法查看该学员数据',
  [ErrorCode.GRANT_REQUIRED]: '该数据项未获授权或授权已失效',
  [ErrorCode.COACH_CAPACITY_FULL]: '该教练当前服务名额已满',
  [ErrorCode.STATE_CONFLICT]: '状态冲突，请刷新后重试',
  [ErrorCode.PARAM_INVALID]: '参数校验失败',
  [ErrorCode.RATE_LIMITED]: '请求过于频繁',
  [ErrorCode.INTERNAL_ERROR]: '内部错误',
}

/** 错误码到界面提示的映射（实验六表 6-2 / 详细设计 5.2）。 */
export const ERROR_HINT: Record<number, string> = {
  [ErrorCode.FORBIDDEN_ROLE]: '当前账号无权访问该页面，已跳转至本角色首页',
  [ErrorCode.RELATION_INVALID]: '指导关系已结束，无法查看该学员数据',
  [ErrorCode.GRANT_REQUIRED]: '该数据项未获授权或授权已失效（对应区域整体占位，不显示空白与历史缓存）',
  [ErrorCode.COACH_CAPACITY_FULL]: '该教练当前服务名额已满，已推荐其他教练',
  [ErrorCode.STATE_CONFLICT]: '已提交，教练端稍后可见',
  [ErrorCode.PARAM_INVALID]: '授权项不存在，请返回重新选择',
}
