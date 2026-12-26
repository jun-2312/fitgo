// 复制计划版本给另一名学员 + 草稿编辑 接口验证（沿用当前已重置的数据库）
const BASE = process.env.FITGO_BASE || 'http://localhost:8080/api/v1'
const PWD = '12345678'
let pass = 0, fail = 0
function check(name, cond, detail) {
  if (cond) { pass++; console.log('[PASS]', name) }
  else { fail++; console.log('[FAIL]', name, '::', JSON.stringify(detail)) }
}
async function call(method, path, token, body) {
  const headers = {}
  if (token) headers['Authorization'] = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const r = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await r.text()
  let json = null
  try { json = JSON.parse(text.replace(/:\s*(-?\d{16,})(?=\s*[,}\]])/g, ':"$1"')) } catch {}
  return { status: r.status, json, text }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${r.json && r.json.code} ${r.json && r.json.message}`)
  return r.json.data
}
async function register(phone) {
  const sms = await ok('POST', '/auth/sms-code', null, { phone })
  const code = sms.devCode || sms.code || sms.smsCode
  return ok('POST', '/auth/register', null, { phone, code, password: PWD })
}
function todayStr(offset = 0) {
  const d = new Date(Date.now() + 8 * 3600 * 1000 + offset * 86400000)
  return d.toISOString().slice(0, 10)
}

try {
  const coach = await ok('POST', '/auth/login', null, { phone: '13800001001', password: 'FitGo@2026' })
  const ct = coach.accessToken

  // 新学员：申请 → 确认 → 授权
  const stPair = await register('137' + String(Date.now()).slice(-8))
  const st = stPair.accessToken
  const relRes = await ok('POST', '/relations/applications', st, { coachId: 1001 })
  const relId = String(relRes.relationId || relRes.id)
  await ok('POST', `/relations/${relId}/confirm`, ct, { agree: true })
  const validUntil = todayStr(60)
  await ok('POST', `/relations/${relId}/grants`, st, { grants: [
    { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'PLAN_SCHEDULE', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'CHECKIN_DETAIL', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'BODY_REPORT', isGranted: true, consentTextVer: 'v1', validUntil },
  ] })

  const srcPlan = '262607986990518481'
  const copied = await ok('POST', `/plans/${srcPlan}/copy`, ct, { relationId: relId, changeSummary: '从老学员复制' })
  const newPlanId = String(copied.planId)
  check('复制生成新草稿', !!newPlanId && newPlanId !== srcPlan && copied.scheduleCount >= 2, copied)
  const det = await ok('GET', `/plans/${newPlanId}`, ct)
  check('复制后的草稿含日课与开局日且为 DRAFT', det.scheduleCount >= 2 && det.status === 'DRAFT' && !!det.startDate, { startDate: det.startDate, scheduleCount: det.scheduleCount, weeks: det.weeks && det.weeks.length })
  const wk1 = det.weeks && det.weeks.find(w => w.weekNo === 1)
  check('复制保留第 1 周锁定（开局日前休息）', !!wk1 && (wk1.days || []).some(d => d.rest), wk1)

  // 复制到未绑定的关系应被拒（用不存在的关系 id）
  const badCopy = await call('POST', `/plans/${srcPlan}/copy`, ct, { relationId: '123456789' })
  check('复制给无关系学员被拒', badCopy.json && badCopy.json.code !== 20000, badCopy.json)

  // 草稿原地编辑：把开局日改早一天应被拒或按规则处理；改晚一天合法
  const d0 = new Date(todayStr() + 'T00:00:00')
  const dno = d0.getDay() === 0 ? 7 : d0.getDay()
  const upd = await call('PUT', `/plans/${newPlanId}`, ct, {
    totalWeeks: 2, splitPattern: 'FULL_BODY', weeklyDays: 1,
    startDate: todayStr(), weeks: [{ weekNo: 1, trainingDays: [dno <= 6 ? dno : 7], items: [{ dayNo: dno <= 6 ? dno : 7, exerciseName: '深蹲', muscleGroup: '腿', sets: 3, reps: 8, intensityPct: 70, restSec: 90 }] }],
  })
  check('草稿原地编辑接口可调用', upd.json && upd.json.code === 20000, upd.json)

  // 删除草稿
  await ok('DELETE', `/plans/${newPlanId}`, ct)
  const gone = await call('GET', `/plans/${newPlanId}`, ct)
  check('删除草稿后详情返回业务错误', gone.json && gone.json.code !== 20000, gone.json)
} catch (e) {
  fail++; console.log('[FAIL] 脚本异常 ::', e.message)
}
console.log(`\n== copy/draft: ${pass} pass, ${fail} fail ==`)
process.exit(fail ? 1 : 0)
