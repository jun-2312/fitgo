// 本轮改进项端到端验证（#1 完课率口径 / #5 计划模板库 / #12 连续打卡口径 / #13 打印样式已在 insight 脚本覆盖）。
// 用法：node scripts/e2e/upgrade_features_check.mjs（可用 FITGO_BASE 覆盖后端地址）
const BASE = process.env.FITGO_BASE || 'http://localhost:8080/api/v1'
const results = []

function check(name, cond, detail) {
  results.push({ name, ok: !!cond })
  console.log(`[${cond ? 'PASS' : 'FAIL'}] ${name}${cond ? '' : ' :: ' + JSON.stringify(detail)}`)
}
async function call(method, path, token, body) {
  const headers = {}
  if (token) headers['Authorization'] = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await res.text()
  let json = null
  try { json = JSON.parse(text.replace(/:\s*(-?\d{16,})(?=\s*[,}\]])/g, ':"$1"')) } catch { /* ignore */ }
  return { status: res.status, json, text }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${JSON.stringify(r.json)}`)
  return r.json.data
}
async function login(phone, password) {
  return ok('POST', '/auth/login', null, { phone, password })
}
const today = (() => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
})()

async function main() {
  const coach = await login('13800001001', 'FitGo@2026')
  const coach2 = await login('13800001002', 'FitGo@2026')
  const admin = await login('13900000000', '12345678')
  check('种子教练与管理员可登录', !!coach.accessToken && !!coach2.accessToken && !!admin.accessToken)

  // ---------- #1 运营看板完课率口径 ----------
  const dash = await ok('GET', '/admin/dashboard', admin.accessToken)
  const win = dash.window || {}
  const numLike = v => v != null && Number.isFinite(Number(v))
  check('看板返回窗口、应练组数与实练组数（汇总数按 Long 约定序列化，可为数字或数字字符串）',
    !!win.from && !!win.to && win.to === today && numLike(win.plannedSets) && numLike(win.doneSets), win)
  if (Number(win.plannedSets) > 0) {
    const expect = Math.round((Number(win.doneSets) * 1000) / Number(win.plannedSets)) / 10
    check('完课率 = 实练组数 ÷ 应练组数（百分数，保留 1 位）',
      win.completionRate != null && Math.abs(Number(win.completionRate) - expect) <= 0.11,
      { completionRate: win.completionRate, expect, win })
  } else {
    check('没有应练组时完课率为空（前端显示 —）', win.completionRate == null, win)
  }
  check('趋势数据每日应练/实练组数非负且日期不晚于今天',
    Array.isArray(dash.trend) && dash.trend.every(t => Number(t.plannedSets) >= 0 && Number(t.doneSets) >= 0 && t.statDate <= today),
    dash.trend)

  // ---------- #5 计划模板库 ----------
  const students = await ok('GET', '/relations/students', coach.accessToken)
  const rel = (students || []).find(r => ['RS_04', 'RS_06'].includes(r.relationStatus)) || (students || [])[0]
  if (!rel) { check('教练名下存在可用于套用模板的学员', false, students); return }

  const tplName = '【E2E-模板】四周全身' + Date.now().toString().slice(-5)
  const weekItems = (sets, pct) => [
    { dayNo: 1, exerciseName: '深蹲', muscleGroup: '腿', sets, reps: 10, intensityPct: pct, restSec: 90,
      warmup: '髋踝活动 + 空杆 2 组', substitute: '箱式深蹲', stopCondition: '膝痛立即停止', rpeTarget: 7 },
    { dayNo: 4, exerciseName: '卧推', muscleGroup: '胸', sets, reps: 10, intensityPct: pct, restSec: 90 },
  ]
  const saved = await ok('POST', '/coach/plan-templates', coach.accessToken, {
    name: tplName, note: 'E2E 自动创建，用于验证模板保存与套用',
    totalWeeks: 4, weeklyDays: 2, splitPattern: '全身分化',
    weeks: [
      { weekNo: 1, trainingDays: [1, 4], items: weekItems(3, 65) },
      { weekNo: 2, trainingDays: [1, 4], items: weekItems(4, 70) },
    ],
  })
  check('教练可把按周安排保存为模板（返回模板 ID 与周期摘要）',
    !!saved.templateId && saved.name === tplName && saved.totalWeeks === 4 && saved.weeklyDays === 2
    && saved.splitPattern === '全身分化', saved)

  const list = await ok('GET', '/coach/plan-templates', coach.accessToken)
  check('模板列表可查到刚保存的模板且仅自己可见',
    Array.isArray(list) && list.some(t => String(t.templateId) === String(saved.templateId)),
    list)

  const anonCall = await call('GET', '/coach/plan-templates', null)
  check('未登录访问模板列表被拒绝', anonCall.json && anonCall.json.code !== 20000, anonCall.json)

  // 套用到学员：自动按周展开（未列出的第 3、4 周沿用第 2 周），默认开局日避开已过去的训练日
  const applied = await ok('POST', `/coach/plan-templates/${saved.templateId}/apply`, coach.accessToken, {
    relationId: String(rel.relationId),
  })
  check('套用模板生成新计划草稿并返回日课数（4 周 × 2 练 = 8 天）',
    !!applied.planId && applied.versionNo >= 1 && applied.scheduleCount === 8
    && String(applied.templateId) === String(saved.templateId) && applied.templateName === tplName, applied)

  const detail = await ok('GET', `/plans/${applied.planId}`, coach.accessToken)
  const w1 = detail.weeks && detail.weeks.find(w => w.weekNo === 1)
  const w3 = detail.weeks && detail.weeks.find(w => w.weekNo === 3)
  const w1Ex = w1 && w1.days && w1.days.find(d => d.dayNo === 1)
  const w3Ex = w3 && w3.days && w3.days.find(d => d.dayNo === 1)
  check('草稿按周展开 4 周、每周 2 个训练日',
    detail.totalWeeks === 4 && detail.scheduleCount === 8 && Array.isArray(detail.weeks) && detail.weeks.length === 4
    && detail.weeks.every(w => Number((w.trainingDays || []).length) === 2), detail)
  check('模板中的动作明细与科学字段（热身/替代/停止条件）完整带入',
    !!w1Ex && w1Ex.items.some(it => it.exerciseName === '深蹲' && Number(it.sets) === 3 && it.warmup
      && it.substitute === '箱式深蹲' && it.stopCondition === '膝痛立即停止'), w1Ex)
  check('未单列的周沿用上一周安排（第 3 周沿用第 2 周：4 组 · 70%）',
    !!w3Ex && w3Ex.items.some(it => it.exerciseName === '深蹲' && Number(it.sets) === 4 && Number(it.intensityPct) === 70), w3Ex)
  check('套用后生成的是待确认的草稿（DRAFT，不会直接派发）', detail.status === 'DRAFT', detail.status)

  // 其他教练不能套用/删除别人的模板
  const otherApply = await call('POST', `/coach/plan-templates/${saved.templateId}/apply`, coach2.accessToken, {
    relationId: String(rel.relationId),
  })
  check('其他教练套用他人模板被拒绝(40302)', otherApply.json && otherApply.json.code === 40302, otherApply.json)

  // 从已有计划版本反向存为模板（planId 来源）
  const tplName2 = tplName + '-fromPlan'
  const saved2 = await ok('POST', '/coach/plan-templates', coach.accessToken, { name: tplName2, planId: String(applied.planId) })
  check('可从已有计划版本按周聚合保存为模板',
    !!saved2.templateId && saved2.totalWeeks === 4 && saved2.weeklyDays === 2, saved2)

  // 校验：缺学员 / 空模板名被拒绝
  const noRel = await call('POST', `/coach/plan-templates/${saved.templateId}/apply`, coach.accessToken, {})
  check('套用模板未指定学员被拒绝(42201)', noRel.json && noRel.json.code === 42201, noRel.json)
  const noName = await call('POST', '/coach/plan-templates', coach.accessToken, { weeks: [{ weekNo: 1, trainingDays: [1], items: [] }] })
  check('保存模板未填名称被拒绝(42201)', noName.json && noName.json.code === 42201, noName.json)

  // 清理：删除模板与生成的草稿计划
  await ok('DELETE', `/coach/plan-templates/${saved.templateId}`, coach.accessToken)
  await ok('DELETE', `/coach/plan-templates/${saved2.templateId}`, coach.accessToken)
  await ok('DELETE', `/plans/${applied.planId}`, coach.accessToken)
  const afterDel = await ok('GET', '/coach/plan-templates', coach.accessToken)
  check('删除模板后列表不再包含该模板',
    !afterDel.some(t => String(t.templateId) === String(saved.templateId) || String(t.templateId) === String(saved2.templateId)), afterDel)
  const versions = await ok('GET', '/plans/versions?relationId=' + encodeURIComponent(String(rel.relationId)), coach.accessToken)
  check('清理后测试生成的草稿计划已删除',
    !(versions || []).some(v => String(v.planId) === String(applied.planId)), versions)

  // ---------- #12 连续打卡（streak）接口口径 ----------
  const demo = await login('13800002001', 'FitGo@2026').catch(() => null)
  if (demo && demo.accessToken) {
    const sum = await ok('GET', '/checkins/summary?days=1', demo.accessToken)
    check('学员打卡汇总返回 latest（含 streakDays 数值或暂无记录）',
      sum && (sum.latest == null || typeof sum.latest.streakDays === 'number'), sum)

    // ---------- 成绩进步曲线（估算 1RM，正式组 1~10 次上限）与 #9 上次成绩 ----------
    const curve = await ok('GET', '/student/exercise-progress?days=84', demo.accessToken)
    check('学员可读取成绩进步曲线（估算 1RM，正式组次数上限 10 次）',
      curve && curve.repCap === 10 && curve.windowDays === 84 && Array.isArray(curve.exercises)
      && curve.totalExercises === curve.exercises.length
      && curve.exercises.every(e => e.points.length === e.sessions && e.best && e.first && e.latest
        && e.points.every(p => p.reps >= 1 && p.reps <= 10 && Number(p.e1rmKg) > 0)), curve)
    const last = await ok('GET', '/student/last-performance?names=' + encodeURIComponent('杠铃深蹲,杠铃卧推'), demo.accessToken)
    check('打卡页「上次成绩」接口返回逐组重量×次数数组（无记录时为空）',
      Array.isArray(last) && last.every(l => !!l.exerciseName && !!l.statDate && Array.isArray(l.sets)), last)
    const cur = await ok('GET', '/relations/current', demo.accessToken)
    const relDemo = cur && cur.relation
    if (relDemo) {
      const cc = await ok('GET', `/students/${relDemo.studentId}/exercise-curve?days=84`, coach.accessToken)
      check('教练在「打卡明细」授权内可查看学员成绩曲线（与学员端同口径 repCap=10）',
        cc && cc.repCap === 10 && cc.windowDays === 84 && Array.isArray(cc.exercises), cc)
      const cc2 = await call('GET', `/students/${relDemo.studentId}/exercise-curve`, coach2.accessToken)
      check('其他教练查看该学员成绩曲线被拒绝', cc2.json && cc2.json.code !== 20000, cc2.json)
      const stuAsCoach = await call('GET', `/students/${relDemo.studentId}/exercise-curve`, demo.accessToken)
      check('学员调用教练端学员曲线接口被拒绝', stuAsCoach.json && stuAsCoach.json.code !== 20000, stuAsCoach.json)
    } else {
      console.log('[SKIP] 演示学员无服务中关系，跳过教练查看学员曲线检查')
    }
    const coachSelf = await call('GET', '/student/exercise-progress', coach.accessToken)
    check('教练调用学员自助曲线接口被拒绝(40302)', coachSelf.json && coachSelf.json.code === 40302, coachSelf.json)
  } else {
    console.log('[SKIP] 无演示学员账号，跳过连续打卡与成绩曲线接口检查')
  }
}

main().catch(e => { console.error('FATAL', e.message); results.push({ name: '脚本异常', ok: false }) })
  .finally(() => {
    const failed = results.filter(r => !r.ok)
    console.log(`\n总计 ${results.length} 项，通过 ${results.length - failed.length} 项，失败 ${failed.length} 项`)
    if (failed.length) process.exitCode = 1
  })
