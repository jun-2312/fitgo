const BASE = process.env.FITGO_BASE || 'http://localhost:8080/api/v1'
const PWD = '12345678'
let failed = 0
function check(name, cond, detail) {
  console.log(`[${cond ? 'PASS' : 'FAIL'}] ${name}` + (cond ? '' : ' :: ' + JSON.stringify(detail)))
  if (!cond) failed++
}
async function call(method, path, token, body) {
  const headers = {}
  if (token) headers['Authorization'] = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await res.text()
  let json = null
  try { json = JSON.parse(text.replace(/:\s*(-?\d{16,})(?=\s*[,}\]])/g, ':"$1"')) } catch {}
  return { status: res.status, json }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${r.status} ${JSON.stringify(r.json)}`)
  return r.json.data
}
function relStatus(d) {
  if (!d) return null
  if (d.relation && d.relation.relationStatus) return d.relation.relationStatus
  return d.relationStatus || null
}

const coach = await ok('POST', '/auth/login', null, { phone: '13800001001', password: 'FitGo@2026' })
const ct = coach.accessToken

const emptyEval = await ok('GET', '/coach/evaluations', ct)
check('教练初始评价为空', emptyEval.count === 0 && emptyEval.avg == null && Array.isArray(emptyEval.rows) && emptyEval.rows.length === 0, emptyEval)

const phone = '137' + String(Date.now()).slice(-8)
const sms = await ok('POST', '/auth/sms-code', null, { phone })
const reg = await ok('POST', '/auth/register', null, { phone, code: sms.devCode || sms.code || sms.smsCode, password: PWD })
const st = reg.accessToken

const denied = await call('GET', '/coach/evaluations', st)
check('学员访问教练评价接口被拒', denied.json && denied.json.code !== 20000, denied.json)

await ok('PUT', '/students/me/profile', st, {
  nickname: '验证学员', gender: 'MALE', heightCm: 175, weightKg: 70, bodyShape: 'RECTANGLE',
  targetType: 'MUSCLE_GAIN', targetMuscles: ['CHEST'], weeklyFrequency: 3, experienceLevel: 'BEGINNER',
}).catch(() => {})

const relRes = await ok('POST', '/relations/applications', st, { coachId: 1001 })
const relId = String(relRes.relationId)
await ok('POST', `/relations/${relId}/confirm`, ct, { agree: true })
const validUntil = new Date(Date.now() + 30 * 86400000).toISOString().slice(0, 10)
await ok('POST', `/relations/${relId}/grants`, st, { grants: [
  { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1.0', validUntil },
] })
check('授权后进入 RS_04', relStatus(await ok('GET', '/relations/current', st)) === 'RS_04')

await ok('POST', `/relations/${relId}/pause`, st, {})
check('暂停成功进入 RS_05', relStatus(await ok('GET', '/relations/current', st)) === 'RS_05')

const pauseAgain = await call('POST', `/relations/${relId}/pause`, st, {})
check('重复暂停被状态校验拦截', pauseAgain.json && pauseAgain.json.code !== 20000, pauseAgain.json)

await ok('POST', `/relations/${relId}/resume`, st, {})
check('恢复成功回到 RS_04', relStatus(await ok('GET', '/relations/current', st)) === 'RS_04')

const resumeAgain = await call('POST', `/relations/${relId}/resume`, st, {})
check('未暂停时恢复被拒绝', resumeAgain.json && resumeAgain.json.code !== 20000, resumeAgain.json)

await ok('POST', '/evaluations', st, { relationId: relId, score: 5, content: '【验证】计划很细致' })
await ok('POST', '/evaluations', st, { relationId: relId, score: 4, content: '【验证】复盘很及时' })

const ev = await ok('GET', '/coach/evaluations', ct)
check('同周期覆盖后评分更新为 4.0 且仅 1 条', ev.count === 1 && Number(ev.avg) === 4 && ev.rows.length === 1, ev)
check('评价明细含学员展示名/内容/时间', ev.rows[0] && ev.rows[0].score === 4 && ev.rows[0].content === '【验证】复盘很及时'
  && !!ev.rows[0].studentName && !!ev.rows[0].evaluatedAt && ev.rows[0].cycleNo === 1, ev.rows[0])

// 另一个教练看不到该教练的评价
const coach2 = await ok('POST', '/auth/login', null, { phone: '13800001002', password: 'FitGo@2026' })
const ev2 = await ok('GET', '/coach/evaluations', coach2.accessToken)
check('其他教练看不到别人的评价', ev2.count === 0 && ev2.rows.length === 0, ev2)

console.log(failed === 0 ? '\nALL PASS' : `\n${failed} FAILED`)
process.exit(failed === 0 ? 0 : 1)
