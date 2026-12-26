import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ErrorCode } from '@/types/errorCode'

/**
 * 三角色路由分区 /student、/coach、/admin；P-01～P-20 与概要设计 5.1 页面清单一一对应。
 * 越权访问返回 40302 并跳转统一提示页；未登录跳转 P-01。
 */
const routes: RouteRecordRaw[] = [
  { path: '/student/login', name: 'P-01', component: () => import('@/views/student/p01.vue'),
    meta: { page: 'P-01', title: '注册／登录与短信验证', roles: ['STUDENT'], fr: 'FR-01', api: 'API-01～03' }},
  { path: '/student/profile/edit', name: 'P-02', component: () => import('@/views/student/p02.vue'),
    meta: { page: 'P-02', title: '体测与目标采集', roles: ['STUDENT'], fr: 'FR-01', api: 'API-04' }},
  { path: '/student/profile', name: 'P-03', component: () => import('@/views/student/p03.vue'),
    meta: { page: 'P-03', title: '个人中心（体测 · 画像 · 目标基线）', roles: ['STUDENT'], fr: 'FR-02', api: 'API-05' }},
  { path: '/student/coaches', name: 'P-04', component: () => import('@/views/student/p04.vue'),
    meta: { page: 'P-04', title: '教练浏览与匹配', roles: ['STUDENT'], fr: 'FR-03', api: 'API-06' }},
  { path: '/student/relations', name: 'P-05', component: () => import('@/views/student/p05.vue'),
    meta: { page: 'P-05', title: '绑定申请与邀请处理', roles: ['STUDENT'], fr: 'FR-03／FR-04', api: 'API-07、08' }},
  { path: '/student/grants/consent', name: 'P-06', component: () => import('@/views/student/p06.vue'),
    meta: { page: 'P-06', title: '数据授权确认（枢纽）', roles: ['STUDENT'], fr: 'FR-05', api: 'API-09' }},
  { path: '/coach/relations', name: 'P-05C', component: () => import('@/views/coach/p05c.vue'),
    meta: { page: 'P-05C', title: '绑定申请处理（教练端）', roles: ['COACH'], fr: 'FR-03／FR-04', api: 'API-07、08' }},
  { path: '/coach/students/profile', name: 'P-07', component: () => import('@/views/coach/p07.vue'),
    meta: { page: 'P-07', title: '教练学员画像查看', roles: ['COACH'], fr: 'FR-06', api: 'API-12' }},
  { path: '/coach/plan/edit', name: 'P-08', component: () => import('@/views/coach/p08.vue'),
    meta: { page: 'P-08', title: '计划编制与版本管理', roles: ['COACH'], fr: 'FR-06／FR-07', api: 'API-13～15' }},
  { path: '/student/today', name: 'P-09', component: () => import('@/views/student/p09.vue'),
    meta: { page: 'P-09', title: '今日任务／日课表', roles: ['STUDENT'], fr: 'FR-08', api: 'API-16、17' }},
  { path: '/student/checkin', name: 'P-10', component: () => import('@/views/student/p10.vue'),
    meta: { page: 'P-10', title: '逐组打卡（枢纽）', roles: ['STUDENT'], fr: 'FR-09', api: 'API-18、19' }},
  { path: '/student/records', name: 'P-11', component: () => import('@/views/student/p11.vue'),
    meta: { page: 'P-11', title: '打卡明细与同步状态', roles: ['STUDENT'], fr: 'FR-09／FR-10', api: 'API-20、21' }},
  { path: '/coach/supervision', name: 'P-12', component: () => import('@/views/coach/p12.vue'),
    meta: { page: 'P-12', title: '执行监督与点评', roles: ['COACH'], fr: 'FR-11', api: 'API-22、23' }},
  { path: '/student/feedback', name: 'P-13', component: () => import('@/views/student/p13.vue'),
    meta: { page: 'P-13', title: '反馈接收与在线提问', roles: ['STUDENT'], fr: 'FR-12', api: 'API-24、25' }},
  { path: '/student/reports', name: 'P-14', component: () => import('@/views/student/p14.vue'),
    meta: { page: 'P-14', title: '阶段报告', roles: ['STUDENT'], fr: 'FR-13', api: 'API-26' }},
  { path: '/coach/review', name: 'P-15', component: () => import('@/views/coach/p15.vue'),
    meta: { page: 'P-15', title: '周期复盘与计划调整', roles: ['COACH'], fr: 'FR-14', api: 'API-27、14' }},
  { path: '/coach/students/report', name: 'P-21', component: () => import('@/views/coach/p21.vue'),
    meta: { page: 'P-21', title: '学员训练与阶段报告', roles: ['COACH'], fr: 'FR-11／FR-14', api: 'API-26 附属' }},
  { path: '/coach/profile', name: 'P-22', component: () => import('@/views/coach/p22.vue'),
    meta: { page: 'P-22', title: '教练个人中心', roles: ['COACH'], fr: 'FR-06', api: '附属 /coach/profile' }},
  { path: '/coach/backfill', name: 'P-23', component: () => import('@/views/coach/p23.vue'),
    meta: { page: 'P-23', title: '训练补录（代学员补交打卡）', roles: ['COACH'], fr: 'FR-09 附属', api: '附属 /students/{sid}/checkins/backfill' }},
  { path: '/coach/schedule-adjust', name: 'P-24', component: () => import('@/views/coach/p24.vue'),
    meta: { page: 'P-24', title: '学员调休审批', roles: ['COACH'], fr: 'FR-08 附属', api: '附属 /schedules/adjust' }},
  { path: '/coach/workbench', name: 'P-28', component: () => import('@/views/coach/p28.vue'),
    meta: { page: 'P-28', title: '教练工作台（周历与训练反馈）', roles: ['COACH'], fr: 'FR-11 附属', api: '附属 /coach/workbench、/coach/training-feedback' }},
  { path: '/student/health', name: 'P-29', component: () => import('@/views/student/p29.vue'),
    meta: { page: 'P-29', title: '身体数据与训练档案', roles: ['STUDENT'], fr: 'FR-13 附属', api: '附属 /profile/metrics、/student/load、/student/export' }},
  { path: '/coach/students/:sid/archive', name: 'P-29C', component: () => import('@/views/student/p29.vue'),
    meta: { page: 'P-29', title: '学员档案（教练查看）', roles: ['COACH'], fr: 'FR-13 附属',
      api: '附属 /students/{sid}/exercise-curve、/coach/relations/{id}/load、/metrics' }},
  { path: '/student/exercises', name: 'P-30', component: () => import('@/views/student/p30.vue'),
    meta: { page: 'P-30', title: '动作库 · 教学与要点', roles: ['STUDENT'], fr: 'FR-08 附属', api: '附属 /exercises（学员只读）' }},
  { path: '/student/relation/end', name: 'P-16', component: () => import('@/views/student/p16.vue'),
    meta: { page: 'P-16', title: '教练评价与续约／解绑', roles: ['STUDENT'], fr: 'FR-15', api: 'API-28、29' }},
  { path: '/student/privacy', name: 'P-17', component: () => import('@/views/student/p17.vue'),
    meta: { page: 'P-17', title: '授权状态与隐私中心（枢纽）', roles: ['STUDENT'], fr: 'FR-05', api: 'API-09～11' }},
  { path: '/admin/dashboard', name: 'P-25', component: () => import('@/views/admin/p25.vue'),
    meta: { page: 'P-25', title: '平台运营看板', roles: ['ADMIN'], fr: '运营后台约束', api: '附属 /admin/dashboard' }},
  { path: '/admin/coach-audit', name: 'P-18', component: () => import('@/views/admin/p18.vue'),
    meta: { page: 'P-18', title: '教练资质审核', roles: ['ADMIN'], fr: '运营后台约束', api: 'API-30' }},
  { path: '/admin/audit', name: 'P-19', component: () => import('@/views/admin/p19.vue'),
    meta: { page: 'P-19', title: '绑定关系与合规审计', roles: ['ADMIN'], fr: '运营后台约束', api: 'API-30' }},
  { path: '/admin/governance', name: 'P-26', component: () => import('@/views/admin/p26.vue'),
    meta: { page: 'P-26', title: '学员管理与评价治理', roles: ['ADMIN'], fr: '运营后台约束', api: '附属 /admin/students、/admin/evaluations' }},
  { path: '/admin/exercises', name: 'P-27', component: () => import('@/views/admin/p27.vue'),
    meta: { page: 'P-27', title: '动作库管理', roles: ['ADMIN'], fr: '运营后台约束', api: '附属 /admin/exercises' }},
  { path: '/messages', name: 'P-20', component: () => import('@/views/common/p20.vue'),
    meta: { page: 'P-20', title: '统一消息／通知中心', roles: ['STUDENT','COACH','ADMIN'], fr: 'FR-07／11／15', api: 'E-06' }},
  { path: '/403', name: 'Forbidden', component: () => import('@/views/common/Forbidden.vue'), meta: { public: true } },
  { path: '/', redirect: '/student/login' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  const auth = useAuthStore()
  if (!auth.isLoggedIn) {
    if (to.name === 'P-01') return true
    return { name: 'P-01' }
  }
  const allowed = to.meta.roles as string[] | undefined
  if (allowed && auth.role && !allowed.includes(auth.role)) {
    // 40302 角色无权限
    return { path: '/403', query: { code: String(ErrorCode.FORBIDDEN_ROLE) } }
  }
  return true
})

export default router
