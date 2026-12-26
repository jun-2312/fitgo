/** 统一响应 {code, message, data, traceId}，与后端 ApiResponse 一致（概要设计 5.2）。 */
export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
  traceId: string
}

/** 分页/列表通用包装，批次 1 起按接口契约细化。 */
export interface PageResult<T> {
  list: T[]
  total: number
}
