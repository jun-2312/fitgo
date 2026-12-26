// P0 并发与幂等真实并发验证：并发派发 / 并发同键打卡 / 并发撤回同一组 / 并发暂停
// 用法：node .workbuddy/tmp/p0_concurrency_check.mjs
const BASE = process.env.FITGO_BASE || 'http://localhost:8080/api/v1'
const PWD = '12345678'
const results = []
function check(name, cond, detail) {
  results.push({ name, ok: !!cond })
  console.log(`[${cond ? 'PASS' : 'FAIL'}] ${name}` + (cond ? '' : ' :: ' + JSON.stringify(detail)))
}
async function call(method, path, token, body) {
  const headers = {}
  if (token) headers['Authorization'] = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await res.text()
  let json = null
  try { json = JSON.parse(text.replace(/:\s*(-?\d{16,})(?=\s*[,}\]])/g, ':"$1"')) } catch {}
  return { status: res.status, json, text }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${r.status} ${r.text.slice(0, 300)}`)
  return r.json.data
}
function todayStr(offsetDays = 0) {
  const d = new Date(Date.now() + 8 * 3600 * 1000 + offsetDays * 86400000)
  return d.toISOString().slice(0, 10)
}
const ctx = {}

// 1) 注册学员 + 体测 + 建立关系到 RS_04
const phone = '137' + String(Date.now()).slice(-8)
const sms = await ok('POST', '/auth/sms-code', null, { phone })
const pair = await ok('POST', '/auth/register', null, { phone, code: sms.devCode || sms.code || sms.smsCode, password: PWD })
ctx.stu = { token: pair.accessToken, id: pair.userId }
await ok('PUT', '/profile/measurements', ctx.stu.token, { heightCm: 176, weightKg: 72.5, bodyFatPct: 18, trainingYears: 2, weeklyDays: 3, hasTrainingBase: true, trainingMonths: 24, trainingFreqPerWeek: 3, bodyShape: 'RECTANGLE', targetMuscles: ['CHEST'], healthLimit: '', goalType: 'MUSCLE_GAIN', expectedWeeks: 8, healthConsent: true })
const cp = await ok('POST', '/auth/login', null, { phone: '13800001001', password: 'FitGo@2026' })
ctx.coach = { token: cp.accessToken, id: cp.userId }
const relRes = await ok('POST', '/relations/applications', ctx.stu.token, { coachId: 1001 })
ctx.relId = String(relRes.relationId || relRes.id)
await ok('POST', `/relations/${ctx.relId}/confirm`, ctx.coach.token, { agree: true })
const validUntil = todayStr(60)
await ok('POST', `/relations/${ctx.relId}/grants`, ctx.stu.token, { grants: [
  { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1', validUntil },
  { grantType: 'PLAN_SCHEDULE', isGranted: true, consentTextVer: 'v1', validUntil },
  { grantType: 'CHECKIN_DETAIL', isGranted: true, consentTextVer: 'v1', validUntil },
  { grantType: 'BODY_REPORT', isGranted: true, consentTextVer: 'v1', validUntil },
] })
const cur = await ok('GET', '/relations/current', ctx.stu.token)
check('关系进入 RS_04', (cur.relation || cur).relationStatus === 'RS_04', cur)

// 2) 建草稿（今天开局、今天排课）
const dow = (() => { const d = new Date(todayStr() + 'T00:00:00').getDay(); return d === 0 ? 7 : d })()
const startDate = todayStr()
const items = [{ exerciseName: '深蹲', muscleGroup: '腿', sets: 3, reps: 8, intensityPct: 70, restSec: 90, dayNo: dow }]
const created = await ok('POST', '/plans', ctx.coach.token, {
  relationId: ctx.relId, totalWeeks: 1, splitPattern: 'FULL_BODY', weeklyDays: 1, startDate,
  weeks: [{ weekNo: 1, trainingDays: [dow], items }], changeSummary: 'P0 并发验证',
})
ctx.planId = String(created.planId)

// 3) 并发派发同一草稿：只能成功一次，另一次 40905
const disp = await Promise.all([
  call('POST', `/plans/${ctx.planId}/dispatch`, ctx.coach.token, {}),
  call('POST', `/plans/${ctx.planId}/dispatch`, ctx.coach.token, {}),
])
const dispCodes = disp.map(r => r.json && r.json.code).sort()
check('并发派发仅一次成功、另一次报 40905', JSON.stringify(dispCodes) === JSON.stringify([20000, 40905]), disp.map(r => r.json))

// 4) 学员确认接收，拿到今日日课
const today = await ok('GET', '/schedules/today', ctx.stu.token)
const schedId = today.schedule && today.schedule.scheduleId
check('今日任务存在 scheduleId', !!schedId, today)
if (schedId) {
  await ok('POST', `/schedules/${schedId}/ack`, ctx.stu.token, {})
  const key = 'p0-conc-' + Date.now()
  const sets = [{ setNo: 1, weightKg: 60, reps: 8, rpe: 7, planExerciseId: null, exerciseName: '深蹲' }]
  // 5) 同一幂等键并发两次提交：只落一次，另一次回放或提示处理中；随后同键再交必为回放
  const sub = await Promise.all([
    call('POST', '/checkins', ctx.stu.token, { scheduleId: schedId, idempotencyKey: key, sets }),
    call('POST', '/checkins', ctx.stu.token, { scheduleId: schedId, idempotencyKey: key, sets }),
  ])
  const codes = sub.map(r => r.json && r.json.code)
  const okOnes = sub.filter(r => r.json && r.json.code === 20000)
  check('同键并发提交至少一次成功且至多一次非重放', okOnes.length >= 1 && okOnes.filter(r => r.json.data.replayed === false).length === 1, sub.map(r => r.json))
  check('同键并发第二次为回放或处理中提示', okOnes.length === 2 ? okOnes.some(r => r.json.data.replayed === true) : codes.includes(40905), codes)
  // 稍后同键重试必为原结果回放（含 replayed=true，且 sessionId 与首次一致）
  await new Promise(r => setTimeout(r, 300))
  const again = await ok('POST', '/checkins', ctx.stu.token, { scheduleId: schedId, idempotencyKey: key, sets })
  const firstOk = okOnes.find(r => r.json.data.replayed === false)
  check('同键稍后重试原样回放首次结果', again.replayed === true && String(again.sessionId) === String(firstOk.json.data.sessionId) && Number(again.volumeKg) === Number(firstOk.json.data.volumeKg), { again, first: firstOk.json.data })
  check('回放不产生新记录（recordIds 与首次一致）', JSON.stringify(again.recordIds) === JSON.stringify(firstOk.json.data.recordIds), { again, first: firstOk.json.data })

  // 6) 并发撤回同一组：只有一次成功，另一次 40905
  const detail = await ok('GET', `/students/${ctx.stu.id}/checkins?date=${todayStr()}`, ctx.coach.token)
  const rec = Array.isArray(detail) ? detail[0] : null
  check('打卡明细有且仅有 1 组（并发提交未重复落库）', !!rec && Array.isArray(detail) && detail.length === 1, detail)
  if (rec && rec.recordId) {
    const del = await Promise.all([
      call('DELETE', `/checkins/${rec.recordId}`, ctx.stu.token),
      call('DELETE', `/checkins/${rec.recordId}`, ctx.stu.token),
    ])
    const delCodes = del.map(r => r.json && r.json.code).sort()
    check('并发撤回同一组：一次成功、一次 40905', JSON.stringify(delCodes) === JSON.stringify([20000, 40905]), del.map(r => r.json))
    const after = await ok('GET', `/students/${ctx.stu.id}/checkins?date=${todayStr()}`, ctx.coach.token)
    check('撤回后明细为空且会话已作废', Array.isArray(after) && after.length === 0, after)
  }
}

// 7) 并发暂停同一关系：只有一次成功，另一次 40905
const pz = await Promise.all([
  call('POST', `/relations/${ctx.relId}/pause`, ctx.stu.token, {}),
  call('POST', `/relations/${ctx.relId}/pause`, ctx.coach.token, {}),
])
const pzCodes = pz.map(r => r.json && r.json.code).sort()
check('并发暂停同一关系：一次成功、一次 40905', JSON.stringify(pzCodes) === JSON.stringify([20000, 40905]), pz.map(r => r.json))
const curAfter = await ok('GET', '/relations/current', ctx.stu.token)
check('暂停后关系为 RS_05', (curAfter.relation || curAfter).relationStatus === 'RS_05', curAfter)
console.log('CTX=' + JSON.stringify({ relId: ctx.relId, planId: ctx.planId, studentId: ctx.stu.id }))
const failed = results.filter(r => !r.ok)
console.log(`\n===== 并发验证：${results.length - failed.length}/${results.length} 通过 =====`)
process.exit(failed.length ? 1 : 0)
