// 新增能力端到端验证：身体数据、训练后反馈闭环、训练负荷与恢复、教练工作台周历、
// 动作库教学字段（示范链接/要点/常见错误）、学员训练档案导出。
// 用法：node scripts/e2e/insight_features_check.mjs（可用 FITGO_BASE 覆盖后端地址）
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
  return { status: res.status, json, text, headers: res.headers }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${JSON.stringify(r.json)}`)
  return r.json.data
}
async function login(phone, password) {
  return ok('POST', '/auth/login', null, { phone, password })
}
async function rawGet(path, token) {
  const res = await fetch(BASE + path, { headers: token ? { Authorization: 'Bearer ' + token } : {} })
  const text = await res.text()
  return { status: res.status, headers: res.headers, text }
}

const ctx = {}
const today = (() => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
})()

async function main() {
  ctx.coach = await login('13800001001', 'FitGo@2026')
  ctx.coach2 = await login('13800001002', 'FitGo@2026')
  ctx.admin = await login('13900000000', '12345678')
  check('种子教练与管理员可登录',
    !!ctx.coach.accessToken && !!ctx.coach2.accessToken && !!ctx.admin.accessToken)

  // 演示学员 13800002001 仅在本地演示库存在；CI 干净库没有学员账号，此时直接注册新学员
  let rel = null
  const demo = await login('13800002001', 'FitGo@2026').catch(() => null)
  if (demo && demo.accessToken) {
    ctx.stu = demo
    const cur = await ok('GET', '/relations/current', demo.accessToken)
    if (cur.relation && ['RS_04', 'RS_06'].includes(cur.relation.relationStatus)) rel = cur.relation
  }
  if (!rel) {
    // 自动注册一个新学员并走完「申请 → 教练确认 → 逐项授权」流程
    const phone = '138' + String(Date.now()).slice(-8)
    const sms = await ok('POST', '/auth/sms-code', null, { phone })
    const code = sms.devCode || sms.code || sms.smsCode
    ctx.stu = await ok('POST', '/auth/register', null, { phone, code, password: 'FitGo@2026' })
    const applied = await ok('POST', '/relations/applications', ctx.stu.accessToken, { coachId: 1001 })
    const newRelId = String(applied.relationId || applied.id)
    await ok('POST', `/relations/${newRelId}/confirm`, ctx.coach.accessToken, { agree: true })
    const validUntil = new Date(Date.now() + 8 * 3600 * 1000 + 60 * 86400000).toISOString().slice(0, 10)
    const grants = ['PROFILE_BODY', 'PLAN_SCHEDULE', 'CHECKIN_DETAIL', 'BODY_REPORT']
      .map(t => ({ grantType: t, isGranted: true, consentTextVer: 'v1', validUntil }))
    await ok('POST', `/relations/${newRelId}/grants`, ctx.stu.accessToken, { grants })
    rel = (await ok('GET', '/relations/current', ctx.stu.accessToken)).relation
  }
  check('测试学员存在服务中的指导关系（无可用演示学员时自动注册并绑定教练 1001）',
    !!rel && !!rel.relationId && ['RS_04', 'RS_06'].includes(rel.relationStatus), rel)
  if (!rel) return

  // ---------- 1. 动作库教学字段 ----------
  const name = '【E2E-教学】高脚杯深蹲' + Date.now().toString().slice(-5)
  const created = await ok('POST', '/admin/exercises', ctx.admin.accessToken, {
    name, muscleGroup: '腿', equipment: '哑铃', sets: 3, reps: 12, intensityPct: 60, restSec: 60, rpe: 7,
    demoUrl: 'https://example.com/demo/goblet-squat', keyPoints: '核心收紧，膝盖朝脚尖方向', commonMistakes: '塌腰、膝盖内扣',
  })
  check('管理员新建动作可保存示范链接/要点/常见错误',
    created.demoUrl === 'https://example.com/demo/goblet-squat'
    && created.keyPoints === '核心收紧，膝盖朝脚尖方向'
    && created.commonMistakes === '塌腰、膝盖内扣', created)
  const badUrl = await call('POST', '/admin/exercises', ctx.admin.accessToken, {
    name: name + '坏链接', muscleGroup: '腿', demoUrl: 'javascript:alert(1)',
  })
  check('示范链接非 http(s) 被拒绝(42201)', badUrl.json && badUrl.json.code === 42201, badUrl.json)
  const coachEx = await ok('GET', '/exercises?keyword=' + encodeURIComponent(name), ctx.coach.accessToken)
  check('教练端动作库返回教学字段', coachEx.some(e => e.name === name && e.keyPoints === '核心收紧，膝盖朝脚尖方向' && e.demoUrl), coachEx)
  const stuEx = await ok('GET', '/exercises', ctx.stu.accessToken)
  check('学员可只读访问动作库并拿到教学字段（含教练自建动作）',
    Array.isArray(stuEx) && stuEx.length >= 27 && stuEx.some(e => e.name === name && e.commonMistakes), { n: stuEx.length })
  // P-08「输入新动作自动入库」复用的教练自建动作接口
  const coachExName = '【E2E-自建】壶铃摆动' + Date.now().toString().slice(-5)
  const cp = await ok('POST', '/exercises', ctx.coach.accessToken, {
    name: coachExName, muscleGroup: '核心', sets: 3, reps: 12, intensityPct: 55, restSec: 60,
  })
  check('教练新建自建动作入库成功（source=COACH）', !!cp.exerciseId && cp.source === 'COACH' && cp.name === coachExName, cp)
  const stuEx2 = await ok('GET', '/exercises?keyword=' + encodeURIComponent(coachExName), ctx.stu.accessToken)
  check('学员动作库可查到教练新建的自建动作', Array.isArray(stuEx2) && stuEx2.some(e => e.name === coachExName), stuEx2)

  // ---------- 2. 身体数据与趋势 ----------
  const before = await ok('GET', '/profile/metrics?days=180', ctx.stu.accessToken)
  check('学员可读取身体数据列表', Array.isArray(before), before)
  const saved = await ok('POST', '/profile/metrics', ctx.stu.accessToken, {
    recordDate: today, weightKg: 66.6, bodyFatPct: 20.1, waistCm: 82.5, armCm: 31.2, note: 'E2E 测试记录',
  })
  check('新增身体数据成功并返回指标值',
    !!saved.metricId && String(saved.weightKg) === '66.6' && saved.recordDate === today, saved)
  const saved2 = await ok('POST', '/profile/metrics', ctx.stu.accessToken, {
    recordDate: today, weightKg: 66.2, bodyFatPct: 20.0, waistCm: 82.0,
  })
  check('同一天重复保存为覆盖更新（同一 metricId）', String(saved2.metricId) === String(saved.metricId) && String(saved2.weightKg) === '66.2', saved2)
  const badMetric = await call('POST', '/profile/metrics', ctx.stu.accessToken, { recordDate: today, weightKg: 999 })
  check('体重超范围被拒绝(42201)', badMetric.json && badMetric.json.code === 42201, badMetric.json)
  const futureMetric = await call('POST', '/profile/metrics', ctx.stu.accessToken, { recordDate: '2999-01-01', weightKg: 60 })
  check('未来日期被拒绝(42201)', futureMetric.json && futureMetric.json.code === 42201, futureMetric.json)
  const afterSave = await ok('GET', '/profile/metrics?days=180', ctx.stu.accessToken)
  const mine = afterSave.find(m => String(m.metricId) === String(saved.metricId))
  check('保存后列表可查到当天记录且为覆盖后的值', !!mine && String(mine.weightKg) === '66.2', mine)
  const coachMetrics = await call('GET', '/profile/metrics', ctx.coach.accessToken)
  check('教练访问学员自助身体数据接口被拒绝(40302)', coachMetrics.json && coachMetrics.json.code === 40302, coachMetrics.json)
  const coachM = await ok('GET', `/coach/relations/${rel.relationId}/metrics?days=180`, ctx.coach.accessToken)
  const coachHit = (coachM.metrics || []).find(m => String(m.metricId) === String(saved.metricId))
  check('教练可通过关系接口查看学员身体数据（已授权时 granted=true 且含最新记录）',
    coachM.granted === true && !!coachHit && String(coachHit.weightKg) === '66.2', coachM)
  const otherM = await call('GET', `/coach/relations/${rel.relationId}/metrics`, ctx.coach2.accessToken)
  check('其他教练查看该学员身体数据被拒绝(40302)', otherM.json && otherM.json.code === 40302, otherM.json)
  await ok('DELETE', '/profile/metrics/' + saved.metricId, ctx.stu.accessToken)
  const afterDel = await ok('GET', '/profile/metrics?days=180', ctx.stu.accessToken)
  check('删除身体数据后列表不再包含该记录', !afterDel.some(m => String(m.metricId) === String(saved.metricId)), afterDel)

  // ---------- 3. 训练后反馈闭环 ----------
  const emptyFb = await call('POST', '/student/training-feedback', ctx.stu.accessToken, {})
  check('训练后反馈空内容被拒绝(42201)', emptyFb.json && emptyFb.json.code === 42201, emptyFb.json)
  const fb = await ok('POST', '/student/training-feedback', ctx.stu.accessToken, {
    fatigue: 7, soreness: 6, painParts: '左膝', exerciseName: '杠铃深蹲', note: '深蹲后左膝不适（E2E）',
  })
  check('学员提交训练后反馈成功且状态为 PENDING（可带相关动作）',
    !!fb.feedbackId && fb.status === 'PENDING' && fb.exerciseName === '杠铃深蹲', fb)
  check('疼痛反馈返回高危标记与固定安全边界提示（只提示暂停/咨询专业人士，不给医疗建议）',
    fb.highRisk === true && /暂停该动作/.test(fb.safetyTip || '') && /必要时咨询专业人士/.test(fb.safetyTip || '')
    && /不构成医疗/.test(fb.safetyTip || ''), { highRisk: fb.highRisk, safetyTip: fb.safetyTip })
  const pending = await ok('GET', '/coach/training-feedback?status=PENDING&limit=50', ctx.coach.accessToken)
  const hit = pending.find(f => String(f.feedbackId) === String(fb.feedbackId))
  check('教练待处理列表能看到该反馈并带学员姓名、相关动作、高危标记与安全提示',
    !!hit && !!hit.studentName && hit.painParts === '左膝' && hit.exerciseName === '杠铃深蹲'
    && hit.highRisk === true && /暂停该动作/.test(hit.safetyTip || ''), hit)
  // #6 教练待办中心：疼痛反馈应排在待办最前（priority 100），并带学员快捷入口
  const todo = await ok('GET', '/coach/todo', ctx.coach.accessToken)
  const todoPain = (todo.items || []).find(it => it.type === 'PAIN_FEEDBACK')
  check('教练待办中心汇总四类事项并按紧急度排序（疼痛反馈在首位）',
    !!todo && typeof todo.total === 'number' && !!todo.summary && Array.isArray(todo.items)
    && ['pendingFeedback', 'painFeedback', 'expiringGrants', 'inactiveStudents', 'newMetrics'].every(k => typeof todo.summary[k] === 'number')
    && todo.summary.pendingFeedback >= 1 && todo.summary.painFeedback >= 1
    && !!todoPain && todoPain.priority === 100 && todo.items[0].priority === 100
    && (todoPain.students || []).length >= 1
    && todo.items.every((it, i) => i === 0 || todo.items[i - 1].priority >= it.priority),
    { total: todo.total, summary: todo.summary, first: todo.items && todo.items[0] })
  const notes = await ok('GET', '/notify/structured', ctx.coach.accessToken)
  check('提交后教练收到「训练后反馈」站内通知（疼痛反馈带优先处理前缀与安全提示）',
    Array.isArray(notes) && notes.some(n => n.eventType === 'TRAIN_FEEDBACK' && n.category === 'FEEDBACK' && /相关动作：杠铃深蹲/.test(n.content || '')
      && /【疼痛反馈·请优先处理】/.test(n.content || '') && /暂停该动作/.test(n.content || '')),
    notes && notes.slice(0, 3))
  const otherHandle = await call('POST', `/coach/training-feedback/${fb.feedbackId}/handle`, ctx.coach2.accessToken, { reply: '越权处理' })
  check('其他教练不能处理该反馈(40302)', otherHandle.json && otherHandle.json.code === 40302, otherHandle.json)
  const handled = await ok('POST', `/coach/training-feedback/${fb.feedbackId}/handle`, ctx.coach.accessToken, { reply: '明天改为上肢训练，注意膝盖热身' })
  check('本人教练处理反馈成功并记录回复', handled.status === 'HANDLED' && /上肢训练/.test(handled.reply || ''), handled)
  const handledList = await ok('GET', '/coach/training-feedback?status=HANDLED&limit=20', ctx.coach.accessToken)
  check('已处理列表包含该反馈与回复', handledList.some(f => String(f.feedbackId) === String(fb.feedbackId) && f.status === 'HANDLED'), handledList)
  const pendingAgain = await ok('GET', '/coach/training-feedback?status=PENDING&limit=50', ctx.coach.accessToken)
  check('处理后的反馈不再出现在待处理列表', !pendingAgain.some(f => String(f.feedbackId) === String(fb.feedbackId)), pendingAgain)
  const stuFb = await ok('GET', '/student/training-feedback?limit=10', ctx.stu.accessToken)
  const stuHit = stuFb.find(f => String(f.feedbackId) === String(fb.feedbackId))
  check('学员端可查看自己的反馈与教练回复',
    !!stuHit && stuHit.status === 'HANDLED' && /上肢训练/.test(stuHit.reply || ''), stuHit)
  const stuNotes = await ok('GET', '/notify/structured', ctx.stu.accessToken)
  check('教练处理后学员收到「教练回复训练反馈」站内通知',
    Array.isArray(stuNotes) && stuNotes.some(n => n.eventType === 'TRAIN_FEEDBACK_REPLY' && n.category === 'FEEDBACK' && /上肢训练/.test(n.content || '')),
    stuNotes && stuNotes.slice(0, 3))
  const fbSum = await ok('GET', '/coach/training-feedback/summary', ctx.coach.accessToken)
  check('教练端返回待处理 / 已处理反馈计数', typeof fbSum.pending === 'number' && typeof fbSum.handled === 'number' && fbSum.handled >= 1, fbSum)

  // ---------- 4. 训练负荷与恢复度 ----------
  const myLoad = await ok('GET', '/student/load?weeks=8', ctx.stu.accessToken)
  check('学员端返回训练负荷与恢复度（8 周；样本不足时返回 COLLECTING）',
    myLoad && ['HIGH', 'LOW', 'OK', 'COLLECTING'].includes(myLoad.risk) && Array.isArray(myLoad.weeks) && myLoad.weeks.length === 8
    && typeof myLoad.advice === 'string' && !!myLoad.suggestDeload, myLoad)
  check('负荷结果带 28 天数据充足度字段（不足时不出负荷比，仅疼痛反馈可判 HIGH）',
    typeof myLoad.dataDays === 'number' && myLoad.dataDaysNeeded === 28 && typeof myLoad.enoughData === 'boolean'
    && (myLoad.enoughData
      ? myLoad.risk !== 'COLLECTING'
      : myLoad.ratio == null && (myLoad.risk === 'COLLECTING'
        ? /数据积累中（\d+\/28 天）/.test(myLoad.advice || '')
        : myLoad.risk === 'HIGH')),
    { dataDays: myLoad.dataDays, enoughData: myLoad.enoughData, ratio: myLoad.ratio, risk: myLoad.risk, advice: myLoad.advice })
  check('负荷比与建议减载参数口径一致（COLLECTING 也给默认减载幅度）',
    typeof myLoad.suggestDeload.intensityDrop === 'number' && typeof myLoad.suggestDeload.setCut === 'number', myLoad.suggestDeload)
  const cLoad = await ok('GET', `/coach/relations/${rel.relationId}/load?weeks=8`, ctx.coach.accessToken)
  check('教练端可查看名下学员负荷并带关系/学员标识',
    String(cLoad.relationId) === String(rel.relationId) && String(cLoad.studentId) === String(rel.studentId) && Array.isArray(cLoad.weeks), cLoad)
  const otherLoad = await call('GET', `/coach/relations/${rel.relationId}/load`, ctx.coach2.accessToken)
  check('其他教练查看该学员负荷被拒绝(40302)', otherLoad.json && otherLoad.json.code === 40302, otherLoad.json)

  // ---------- 5. 教练工作台周历 ----------
  const wb = await ok('GET', '/coach/workbench', ctx.coach.accessToken)
  const row = wb.students.find(s => String(s.studentId) === String(rel.studentId))
  check('工作台返回本周日期范围与学员行（含 7 天状态格）',
    !!wb.from && !!wb.to && !!wb.today && Array.isArray(wb.students) && !!row && row.days.length === 7, wb)
  check('工作台学员行包含执行统计与负荷风险字段',
    !!row && typeof row.doneDays === 'number' && typeof row.missedDays === 'number'
    && ['HIGH', 'LOW', 'OK', 'COLLECTING'].includes(row.loadRisk) && typeof row.loadAdvice === 'string'
    && row.days.every(d => ['DONE', 'PARTIAL', 'MISSED', 'PENDING', 'PLANNED', 'EXTRA', 'REST'].includes(d.status)), row)
  const wb2 = await ok('GET', '/coach/workbench', ctx.coach2.accessToken)
  check('其他教练工作台只包含自己名下学员', Array.isArray(wb2.students) && !wb2.students.some(s => String(s.studentId) === String(rel.studentId)), wb2)
  const bigRange = await call('GET', '/coach/workbench?from=2026-01-01&to=2026-03-01', ctx.coach.accessToken)
  check('工作台跨度超过 30 天被拒绝(42201)', bigRange.json && bigRange.json.code === 42201, bigRange.json)

  // ---------- 6. 训练档案 / 周报导出 ----------
  const wk = await rawGet('/student/export?type=weekly', ctx.stu.accessToken)
  const wkBody = wk.text
  check('导出本周周报返回 HTML 附件（200 / text/html / attachment）',
    wk.status === 200 && /text\/html/i.test(wk.headers.get('content-type') || '')
    && /attachment/i.test(wk.headers.get('content-disposition') || '') && /\.html/i.test(wk.headers.get('content-disposition') || ''), { status: wk.status, h: wk.headers.get('content-disposition') })
  check('周报内容包含标题与统计区块', /FitGo 训练周报/.test(wkBody) && /打卡天数|训练容量|身体数据/.test(wkBody) && wkBody.length > 500, wkBody.slice(0, 120))
  const ar = await rawGet('/student/export?type=archive', ctx.stu.accessToken)
  check('导出近 12 周档案返回 HTML 且标题为「训练档案」', ar.status === 200 && /FitGo 训练档案/.test(ar.text) && ar.text.length > 500, { status: ar.status, n: ar.text.length })
  check('周报/档案 HTML 带打印友好样式（@page / @media print / 避免表格跨页断裂）',
    /@media print/.test(wkBody) && /@page/.test(wkBody) && /page-break-inside\s*:\s*avoid/.test(wkBody)
    && /@media print/.test(ar.text) && /@page/.test(ar.text) && /print-color-adjust/.test(ar.text),
    { weekly: /@media print/.test(wkBody), archive: /@media print/.test(ar.text) })
  const coachExport = await rawGet('/student/export?type=weekly', ctx.coach.accessToken)
  check('教练调用学员导出接口被拒绝(40302)', /40302/.test(coachExport.text) && !/FitGo 训练周报/.test(coachExport.text), { status: coachExport.status, t: coachExport.text.slice(0, 120) })

  // 清理：停用 E2E 动作，避免污染教练端动作库
  await ok('POST', `/admin/exercises/${created.exerciseId}/status`, ctx.admin.accessToken, { enabled: false })
  if (cp && cp.exerciseId) await ok('POST', `/exercises/${cp.exerciseId}/disable`, ctx.coach.accessToken)
}

main().catch(e => { console.error('FATAL', e.message); results.push({ name: '脚本异常', ok: false }) })
  .finally(() => {
    const failed = results.filter(r => !r.ok)
    console.log(`\n总计 ${results.length} 项，通过 ${results.length - failed.length} 项，失败 ${failed.length} 项`)
    if (failed.length) process.exitCode = 1
  })
