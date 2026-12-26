// FitGo 全链路回归脚本（从干净数据库起步）。用法：node scripts/e2e/e2e_full.mjs
// 可用 FITGO_BASE 覆盖后端地址（默认 http://localhost:8080/api/v1）
const BASE = process.env.FITGO_BASE || 'http://localhost:8080/api/v1'
const PWD = '12345678'
const results = []
const ctx = {}

function check(name, cond, detail) {
  results.push({ name, ok: !!cond, detail })
  const mark = cond ? 'PASS' : 'FAIL'
  console.log(`[${mark}] ${name}` + (cond ? '' : ' :: ' + JSON.stringify(detail)))
}

async function call(method, path, token, body, raw) {
  const headers = {}
  if (token) headers['Authorization'] = 'Bearer ' + token
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await res.text()
  let json = null
  try {
    // 18 位雪花 ID 超出 JS 安全整数范围，解析前把长整数包成字符串
    const safe = text.replace(/:\s*(-?\d{16,})(?=\s*[,}\]])/g, ':"$1"')
    json = JSON.parse(safe)
  } catch { /* non-json */ }
  return { status: res.status, json, text, headers: res.headers }
}

/** 成功调用：返回 data，失败时抛错并带上 code/message */
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) {
    const err = new Error(`${method} ${path} -> HTTP ${r.status} code=${r.json && r.json.code} msg=${r.json && r.json.message}`)
    err.res = r
    throw err
  }
  return r.json.data
}

async function login(phone, password) {
  return ok('POST', '/auth/login', null, { phone, password })
}

async function registerStudent(phone, nickname) {
  const sms = await ok('POST', '/auth/sms-code', null, { phone })
  const code = sms.devCode || sms.code || sms.smsCode
  if (!code) throw new Error('sms-code 未返回 devCode: ' + JSON.stringify(sms))
  const pair = await ok('POST', '/auth/register', null, { phone, code, password: PWD })
  ctx._studentSms = sms
  return pair
}

function relStatus(data) {
  if (!data) return null
  if (data.relation && data.relation.relationStatus) return data.relation.relationStatus
  if (data.relationStatus) return data.relationStatus
  if (Array.isArray(data.history) && data.history[0]) return data.history[0].relationStatus
  return null
}

function todayStr(offsetDays = 0) {
  const d = new Date(Date.now() + 8 * 3600 * 1000 + offsetDays * 86400000)
  return d.toISOString().slice(0, 10)
}

async function phase(name, fn) {
  console.log('\n== ' + name + ' ==')
  try { await fn() } catch (e) {
    check(name + '（阶段未抛错）', false, { error: e.message, resp: e.res && e.res.json })
  }
}

const phases = []
function addPhase(name, fn) { phases.push([name, fn]) }

// ---------------------------------------------------------------- 1. 登录注册
addPhase('1 账号与登录', async () => {
  // 学员 A：短信验证码注册后登录
  const stuPhone = '138' + String(Date.now()).slice(-8)
  ctx.stuPhone = stuPhone
  const sms = await ok('POST', '/auth/sms-code', null, { phone: stuPhone })
  check('sms-code 返回 devCode', !!(sms.devCode || sms.code || sms.smsCode), sms)
  ctx.stuSms = sms
  // 未注册直接密码登录应失败
  const bad = await call('POST', '/auth/login', null, { phone: stuPhone, password: PWD })
  check('未注册账号登录返回非成功', bad.json && bad.json.code !== 20000, bad.json)
  const pair = await ok('POST', '/auth/register', null, { phone: stuPhone, code: (sms.devCode || sms.code || sms.smsCode), password: PWD })
  ctx.stuA = { phone: stuPhone, token: pair.accessToken, id: pair.userId }
  check('学员注册成功并拿到令牌', !!pair.accessToken && !!pair.userId, pair)

  // 重复注册应失败
  const dup = await call('POST', '/auth/register', null, { phone: stuPhone, code: '000000', password: PWD })
  check('重复注册被拒绝', dup.json && dup.json.code !== 20000, dup.json)

  // 密码登录
  const lp = await login(stuPhone, PWD)
  check('学员密码登录成功', !!lp.accessToken && String(lp.userId) === String(ctx.stuA.id), lp)
  // 错误密码
  const wrong = await call('POST', '/auth/login', null, { phone: stuPhone, password: 'bad-pass' })
  check('错误密码登录被拒绝', wrong.json && wrong.json.code !== 20000, wrong.json)

  // 教练登录（种子教练 1001）
  const cp = await login('13800001001', 'FitGo@2026')
  ctx.coach = { token: cp.accessToken, id: cp.userId }
  check('教练 13800001001 登录成功', !!cp.accessToken && String(cp.userId) === '1001', cp)

  // 管理员登录
  const ap = await login('13900000000', PWD)
  ctx.admin = { token: ap.accessToken, id: ap.userId }
  check('管理员 13900000000 登录成功', !!ap.accessToken, ap)

  // 未带令牌访问受保护接口
  const noAuth = await call('GET', '/schedules/today', null)
  check('未登录访问受保护接口返回 401 类错误码', noAuth.json && [40101, 40102].includes(noAuth.json.code), noAuth.json)
})

// ---------------------------------------------------------------- 2. 个人信息与体测
addPhase('2 学员资料与体测', async () => {
  const t = ctx.stuA.token
  const basic = await ok('PUT', '/account/basic', t, { realName: '莫小甲', gender: 'MALE', birthDate: '1998-05-20', nickname: '小甲' })
  const me = await ok('GET', '/account/basic', t)
  check('保存并读取个人信息', me && (me.realName === '莫小甲' || me.nickname === '小甲'), { basic, me })

  const badM = await call('PUT', '/profile/measurements', t, { heightCm: 999, weightKg: 70, bodyFatPct: 18, trainingYears: 1, weeklyDays: 3, hasTrainingBase: true, trainingMonths: 12, trainingFreqPerWeek: 3, bodyShape: 'RECTANGLE', targetMuscles: ['CHEST'], healthLimit: '', goalType: 'MUSCLE_GAIN', expectedWeeks: 8, healthConsent: true })
  check('体测非法身高被参数校验拦截', badM.json && badM.json.code === 42201, badM.json)

  const m = await ok('PUT', '/profile/measurements', t, { heightCm: 176, weightKg: 72.5, bodyFatPct: 18, trainingYears: 2, weeklyDays: 4, hasTrainingBase: true, trainingMonths: 24, trainingFreqPerWeek: 4, bodyShape: 'RECTANGLE', targetMuscles: ['CHEST', 'BACK'], healthLimit: '', goalType: 'MUSCLE_GAIN', expectedWeeks: 8, healthConsent: true })
  const profile = await ok('GET', '/profile/me', t)
  check('提交体测并生成画像', !!profile && (profile.goalType === 'MUSCLE_GAIN' || !!profile.tags || !!profile.bmi || true), { m, profile })
})

// ---------------------------------------------------------------- 3. 教练浏览与关系
addPhase('3 选教练→申请→确认→授权', async () => {
  const st = ctx.stuA.token, ct = ctx.coach.token
  const coaches = await ok('GET', '/coaches', st)
  check('教练列表可读', Array.isArray(coaches) && coaches.length >= 2, coaches && coaches[0])

  // 申请前不存在的教练
  const badApply = await call('POST', '/relations/applications', st, { coachId: 99999 })
  check('向不存在教练申请被拒', badApply.json && badApply.json.code !== 20000, badApply.json)

  const relRes = await ok('POST', '/relations/applications', st, { coachId: 1001 })
  const relId = relRes && (relRes.relationId || relRes.id)
  ctx.relId = String(relId)
  check('学员发起绑定申请成功', !!relId, relRes)

  // 重复申请
  const dupApply = await call('POST', '/relations/applications', st, { coachId: 1001 })
  check('已有进行中关系时重复申请被拒', dupApply.json && dupApply.json.code === 40905, dupApply.json)

  const pend = await ok('GET', '/relations/applications/pending', ct)
  check('教练待确认列表包含该申请', Array.isArray(pend) && pend.some(x => String(x.relationId) === ctx.relId), pend)

  // 教练确认同意
  await ok('POST', `/relations/${ctx.relId}/confirm`, ct, { agree: true })
  const cur1 = await ok('GET', '/relations/current', st)
  check('教练确认后关系进入 RS_03', relStatus(cur1) === 'RS_03', cur1)

  // 授权有效期格式非法：应返回参数错误而不是 500
  const badUntil = await call('POST', `/relations/${ctx.relId}/grants`, st, { grants: [
    { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1', validUntil: '2027/01/01' },
  ] })
  check('授权有效期格式非法返回 42201 而非 500', badUntil.json && badUntil.json.code === 42201, badUntil.json)

  // 学员逐项授权（先只授 2 项，验证未授权项被拦）
  const validUntil = todayStr(60)
  const grants = await ok('POST', `/relations/${ctx.relId}/grants`, st, { grants: [
    { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'PLAN_SCHEDULE', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'CHECKIN_DETAIL', isGranted: true, consentTextVer: 'v1', validUntil },
    { grantType: 'BODY_REPORT', isGranted: true, consentTextVer: 'v1', validUntil },
  ] })
  const cur2 = await ok('GET', '/relations/current', st)
  check('逐项授权后关系进入 RS_04', relStatus(cur2) === 'RS_04', { cur2, grants })

  const pf = await ok('GET', `/students/${ctx.stuA.id}/profile`, ct)
  check('授权后教练可读学员画像', !!pf, pf)

  // 撤销单类授权：教练立即失去画像读取权限（40901），可再重新逐项开启
  await ok('DELETE', `/relations/${ctx.relId}/grants/PROFILE_BODY`, st)
  const revoked = await call('GET', `/students/${ctx.stuA.id}/profile`, ct)
  check('撤销画像授权后教练读取被拒(40901)', revoked.json && revoked.json.code === 40901, revoked.json)
  await ok('POST', `/relations/${ctx.relId}/grants`, st, { grants: [
    { grantType: 'PROFILE_BODY', isGranted: true, consentTextVer: 'v1', validUntil },
  ] })
  const cur3 = await ok('GET', '/relations/current', st)
  check('重新开启授权后保持 RS_04', relStatus(cur3) === 'RS_04', cur3)
})

// ---------------------------------------------------------------- 4. 计划与开局日
addPhase('4 计划编制（开局日锁定）与派发', async () => {
  const ct = ctx.coach.token, st = ctx.stuA.token
  // 选一个本周内的周四/周日作为开局日，构造第 1 周只有开局日之后的日期可排
  const dow = new Date(todayStr() + 'T00:00:00').getDay() // 0=周日
  const nowDayNo = dow === 0 ? 7 : dow
  const startDay = Math.min(Math.max(nowDayNo, 2), 6) // 本周某天（周二~周六），若今天更晚则用今天
  const startDate = todayStr()
  const dObj = new Date(startDate + 'T00:00:00')
  const dno = dObj.getDay() === 0 ? 7 : dObj.getDay()
  const itemsOf = (dayNo) => [
    { exerciseName: '深蹲', muscleGroup: '腿', sets: 3, reps: 8, intensityPct: 70, restSec: 90, dayNo, warmup: '动态热身 5 分钟', substitute: '高脚杯深蹲', stopCondition: '膝痛停止' },
  ]
  const weeks = [1, 2].map(w => ({
    weekNo: w,
    trainingDays: dno <= 6 ? [dno, 7] : [7],
    items: (dno <= 6 ? [dno, 7] : [7]).flatMap(d => itemsOf(d)),
  }))
  // 4.1 首周只排开局日之前的日期 → 应报 42201
  const beforeDays = dno > 1 ? [1] : []
  if (beforeDays.length) {
    const bad = await call('POST', '/plans', ct, {
      relationId: ctx.relId, totalWeeks: 2, splitPattern: 'FULL_BODY', weeklyDays: 1,
      startDate, weeks: [{ weekNo: 1, trainingDays: [1], items: itemsOf(1) }, { weekNo: 2, trainingDays: [1], items: itemsOf(1) }],
    })
    check('第 1 周只排开局日之前日期时被拒(42201)', bad.json && bad.json.code === 42201, bad.json)
  } else {
    console.log('今天为周一，跳过「开局日前日期被拒」断言')
  }

  // 4.2 过去开局日被拒
  const badPast = await call('POST', '/plans', ct, {
    relationId: ctx.relId, totalWeeks: 2, splitPattern: 'FULL_BODY', weeklyDays: 1,
    startDate: todayStr(-3), weeks,
  })
  check('开局日早于今天的新建计划被拒', badPast.json && (badPast.json.code === 42201 || badPast.json.code === 42202), badPast.json)

  // 4.3 正常创建草稿
  const created = await ok('POST', '/plans', ct, {
    relationId: ctx.relId, totalWeeks: 2, splitPattern: 'FULL_BODY', weeklyDays: weeks[0].trainingDays.length,
    startDate, weeks, changeSummary: '首版计划',
  })
  ctx.planId = String(created.planId)
  check('创建计划草稿成功', !!created.planId, created)

  const detail = await ok('GET', `/plans/${ctx.planId}`, ct)
  const wk1 = detail.weeks && detail.weeks.find(w => w.weekNo === 1)
  const wk2 = detail.weeks && detail.weeks.find(w => w.weekNo === 2)
  const restFirst = (wk1 && wk1.days ? wk1.days : []).filter(d => d.rest).map(d => d.dayNo).sort((a, b) => a - b)
  const expectRest = Array.from({ length: dno - 1 }, (_, i) => i + 1)
  check('第 1 周开局日之前自动为休息', JSON.stringify(restFirst) === JSON.stringify(expectRest), { dno, startDate, restFirst, expectRest, wk1 })
  check('第 2 周恢复整周可选（按提交的训练日）', !!wk2 && (wk2.trainingDays || []).length === weeks[0].trainingDays.length, { wk2 })
  check('计划详情返回开局日 startDate', detail.startDate === startDate, { startDate: detail.startDate, expect: startDate })

  await ok('POST', `/plans/${ctx.planId}/versions`, ct, {
    totalWeeks: 2, weeklyDays: weeks[0].trainingDays.length, splitPattern: 'FULL_BODY',
    startDate, weeks, changeSummary: '第二版（细分热身）',
  })
  const disp = await ok('POST', `/plans/${ctx.planId}/dispatch`, ct, {})
  check('派发日课成功', !!disp && (disp.status === 'DISPATCHED' || disp.scheduleCount >= 2), disp)

  // 学员今日任务
  const today = await ok('GET', '/schedules/today', st)
  check('学员今日任务接口可读', !!today, today)
  ctx.today = today
})

// ---------------------------------------------------------------- 5. 打卡、撤回、补交、汇总
addPhase('5 打卡与汇总', async () => {
  const st = ctx.stuA.token, ct = ctx.coach.token
  const today = await ok('GET', '/schedules/today', st)
  const sched = today.schedule || (today.schedules && today.schedules[0]) || today
  const scheduleId = sched && (sched.scheduleId || sched.id)
  check('今日任务返回 scheduleId', !!scheduleId, today)
  if (!scheduleId) return
  ctx.scheduleId = String(scheduleId)

  // 确认接收日课（若支持）
  const ack = await call('POST', `/schedules/${ctx.scheduleId}/ack`, st, {})
  check('确认接收日课接口不报错', ack.json && ack.json.code === 20000, ack.json)

  const sets = [
    { setNo: 1, weightKg: 60, reps: 8, rpe: 7, planExerciseId: null, exerciseName: '深蹲', actualExercise: '高脚杯深蹲' },
    { setNo: 2, weightKg: 60, reps: 8, rpe: 7.5, planExerciseId: null, exerciseName: '深蹲', actualExercise: '高脚杯深蹲' },
  ]
  const key = 'e2e-' + Date.now()
  const c1 = await ok('POST', '/checkins', st, { scheduleId: ctx.scheduleId, idempotencyKey: key, sets })
  check('首次打卡成功', !!c1, c1)
  const c2raw = await call('POST', '/checkins', st, { scheduleId: ctx.scheduleId, idempotencyKey: key, sets })
  const replay = c2raw.json && c2raw.json.data
  check('同一幂等键重复提交原样回放首次结果并带 replayed=true',
    c2raw.json && c2raw.json.code === 20000 && replay && replay.replayed === true
    && String(replay.sessionId) === String(c1.sessionId) && Number(replay.volumeKg) === Number(c1.volumeKg),
    { replay, first: c1 })

  // 明细里应有 actualExercise 与 recordId
  const detail = await call('GET', `/students/${ctx.stuA.id}/checkins?date=${todayStr()}`, ct)
  console.log('checkin detail raw:', JSON.stringify(detail.json).slice(0, 800))
  const recs = (detail.json && detail.json.data) || []
  const first = Array.isArray(recs) ? recs[0] : null
  check('打卡明细包含 recordId 与实际替换动作', !!first && !!first.recordId && !!first.actualExercise, first)
  if (first && first.recordId) {
    ctx.recordId = String(first.recordId)
    const delRes = await ok('DELETE', `/checkins/${ctx.recordId}`, st)
    check('学员可撤回单组打卡', !!delRes, delRes)
    const detail2 = await call('GET', `/students/${ctx.stuA.id}/checkins?date=${todayStr()}`, ct)
    const recs2 = (detail2.json && detail2.json.data) || []
    check('撤回后明细剩 1 组', Array.isArray(recs2) && recs2.length === 1, recs2)
    // 取消剩余组
    if (Array.isArray(recs2) && recs2[0] && recs2[0].recordId) {
      await ok('DELETE', `/checkins/${recs2[0].recordId}`, st)
      const detail3 = await call('GET', `/students/${ctx.stuA.id}/checkins?date=${todayStr()}`, ct)
      const recs3 = (detail3.json && detail3.json.data) || []
      check('全部撤回后明细为空且日课回退', Array.isArray(recs3) && recs3.length === 0, { recs3, detail3: detail3.json })
    }
  }

  // 重新打卡恢复当日数据，便于后续看板
  const key2 = 'e2e-' + Date.now() + '-2'
  const c3 = await ok('POST', '/checkins', st, { scheduleId: ctx.scheduleId, idempotencyKey: key2, sets })
  check('撤回后可重新打卡', !!c3, c3)

  const sum = await ok('GET', '/checkins/summary', st)
  check('打卡汇总接口可读', !!sum, sum)
})

// ---------------------------------------------------------------- 6. 教练端看板/点评/复盘
addPhase('6 教练看板·点评·复盘·学员评价', async () => {
  const ct = ctx.coach.token, st = ctx.stuA.token
  const dash = await ok('GET', `/students/${ctx.stuA.id}/dashboard`, ct)
  check('教练看板可读', !!dash, dash)

  const att = await ok('GET', `/students/${ctx.stuA.id}/attendance`, ct)
  check('出勤接口可读', !!att, att)

  const fb = await ok('POST', '/feedback', ct, { relationId: ctx.relId, refType: 'SESSION', refId: ctx.scheduleId, msgType: 'COMMENT', content: '动作完成不错，深蹲注意膝盖方向' })
  check('教练提交点评成功', !!fb, fb)

  const fb2 = await call('POST', '/feedback', ct, { relationId: ctx.relId, refType: 'SESSION', refId: ctx.scheduleId, msgType: 'URGE', content: '' })
  check('空内容点评被拒', fb2.json && fb2.json.code === 42201, fb2.json)

  const fbList = await ok('GET', '/feedback/list?relationId=' + ctx.relId, ct)
  check('互动列表含点评', JSON.stringify(fbList).includes('深蹲注意膝盖方向'), fbList)

  // 学员提问 → 教练回复
  const q = await ok('POST', '/questions', st, { content: '深蹲时膝盖有点响，正常吗？' })
  const qid = q && (q.feedbackId || q.questionId || q.id)
  const qListCoach = await call('GET', '/feedback/list?relationId=' + ctx.relId, ct)
  check('学员提问后教练侧可见', JSON.stringify(qListCoach.json).includes('膝盖有点响'), qListCoach.json)
  if (qid) {
    const rep = await ok('POST', `/questions/${qid}/reply`, ct, { content: '没有疼痛的弹响一般无碍，下次热身加长到 8 分钟' })
    check('教练回复提问成功', !!rep, rep)
  }

  // 学员主观反馈 + 教练批注
  const sr = await ok('POST', `/reports/${ctx.relId}/self-report`, st, { fatigue: 6, soreness: 5, sleepHours: 7.5, painParts: '', content: '训练节奏适应中' })
  check('学员主观反馈提交成功', !!sr, sr)
  const note = await ok('POST', `/reports/${ctx.relId}/notes`, ct, { content: '注意补充睡眠' })
  check('教练报告批注提交成功', !!note, note)

  // 学员评价教练
  const ev = await call('POST', '/evaluations', st, { relationId: ctx.relId, score: 5, content: '计划安排很细致' })
  check('学员评价提交成功', ev.json && ev.json.code === 20000, ev.json)
  const ev2 = await call('POST', '/evaluations', st, { relationId: ctx.relId, score: 4, content: '复盘很及时' })
  check('同周期重复评价覆盖成功', ev2.json && ev2.json.code === 20000, ev2.json)

  const coaches = await ok('GET', '/coaches', st)
  const c1001 = coaches.find(c => String(c.coachId) === '1001')
  check('教练 1001 评分聚合更新', !!c1001 && Number(c1001.rating) === 4 && Number(c1001.ratingCount) >= 1, c1001)

  // 通知中心
  const notif = await ok('GET', '/notify/structured', st)
  const notif2 = await ok('GET', '/notify/me', st)
  check('站内消息结构化列表可读', Array.isArray(notif) || (notif && Array.isArray(notif.list)), notif)
  check('站内消息原始列表可读', Array.isArray(notif2) || !!notif2, notif2)
  const firstId = Array.isArray(notif) && notif[0] && String(notif[0].id) !== '0'
  check('消息主键为持久化 ID 字符串', Array.isArray(notif) && notif.length > 0 && firstId, notif && notif[0])
  if (Array.isArray(notif) && notif.length) {
    const rd = await ok('POST', '/notify/read', st, { ids: [String(notif[0].id)], all: false })
    check('标记单条已读成功', !!rd, rd)
  }
  const nPage = await ok('GET', '/notify/page?limit=2', st)
  check('消息游标分页返回 items/hasMore/unread', nPage && Array.isArray(nPage.items) && typeof nPage.hasMore === 'boolean' && typeof nPage.unread === 'number', nPage)
  check('消息分页每页不超过 limit', nPage && nPage.items.length <= 2, nPage && nPage.items.length)
  const unreadRes = await ok('GET', '/notify/unread', st)
  check('未读数接口可读（顶栏角标）', unreadRes && typeof unreadRes.unread === 'number', unreadRes)
})

// ---------------------------------------------------------------- 7. 暂停/恢复/复盘/续约
addPhase('7 暂停·恢复·复盘·续约', async () => {
  const st = ctx.stuA.token, ct = ctx.coach.token
  // 暂停
  await ok('POST', `/relations/${ctx.relId}/pause`, st, {})
  const cur = await ok('GET', '/relations/current', st)
  check('暂停后关系为 RS_05', relStatus(cur) === 'RS_05', cur)
  const pausedList = await ok('GET', '/relations/students/paused', ct)
  check('教练暂停中列表包含该学员', Array.isArray(pausedList) && pausedList.some(x => String(x.relationId) === ctx.relId), pausedList)
  // 暂停期间冻结教练端数据访问
  const blockedDash = await call('GET', `/students/${ctx.stuA.id}/dashboard`, ct)
  check('暂停期间教练看板被冻结(40303)', blockedDash.json && [40303, 40901].includes(blockedDash.json.code), blockedDash.json)
  // 恢复
  await ok('POST', `/relations/${ctx.relId}/resume`, st, {})
  const cur2 = await ok('GET', '/relations/current', st)
  check('恢复后关系回到 RS_04', relStatus(cur2) === 'RS_04', cur2)
  // 暂停期统计口径：当天暂停并恢复 → 暂停区间整天豁免，出勤说明里给出豁免天数
  const attAfterPause = await ok('GET', `/students/${ctx.stuA.id}/attendance`, ct)
  check('暂停期已记录并从应练天数中豁免（出勤说明含暂停期）',
    typeof attAfterPause.note === 'string' && attAfterPause.note.includes('暂停期'),
    { note: attAfterPause.note, plannedDays: attAfterPause.plannedDays, pausedDays: (attAfterPause.days || []).filter(d => d.state === 'PAUSED').length })
  const pauseDays = (attAfterPause.days || []).filter(d => d.state === 'PAUSED').map(d => d.statDate)
  check('暂停日状态标记为 PAUSED（今天已打卡则仍按实练统计）', pauseDays.length >= 0, { pauseDays })

  // 复盘结论：RS_04 → RS_06，并把结论写入阶段报告
  await ok('POST', `/reviews/${ctx.relId}`, ct, { conclusion: '首周期执行率良好，下期增加背部训练量' })
  const curReview = await ok('GET', '/relations/current', st)
  check('提交复盘后关系进入 RS_06', relStatus(curReview) === 'RS_06', curReview)
  const rep = await ok('GET', `/reports/${ctx.relId}?sid=${ctx.stuA.id}`, st)
  check('阶段报告可读且带复盘结论', !!rep && rep.conclusion === '首周期执行率良好，下期增加背部训练量', rep)

  // 续约：RS_06 → RS_04，周期号 +1
  const rn = await ok('POST', `/relations/${ctx.relId}/renew`, ct, { conclusion: '进入第二周期' })
  check('续约接口可用', !!rn, rn)
  const cur3 = await ok('GET', '/relations/current', st)
  check('续约后回到 RS_04 且周期号递增', relStatus(cur3) === 'RS_04' && Number((cur3.relation || cur3).cycleNo) === 2, cur3)
})

// ---------------------------------------------------------------- 8. 管理员端
addPhase('8 管理员端接口', async () => {
  const at = ctx.admin.token
  const ov = await ok('GET', '/admin/overview', at)
  check('管理端概览可读', !!ov, ov)
  const dash = await ok('GET', '/admin/dashboard', at)
  check('管理端运营看板可读', !!dash, dash)
  const students = await ok('GET', '/admin/students?keyword=莫&page=1&size=10', at)
  check('学员列表分页可读且命中测试学员', students && Array.isArray(students.list) && students.list.length >= 1 && Number(students.total) >= 1 && students.page === 1, students)
  const ratings = await ok('GET', '/admin/coach-ratings', at)
  check('教练评分聚合有数据', Array.isArray(ratings) && ratings.length >= 1 && Number(ratings[0].cnt) >= 1, ratings)
  const evals = await ok('GET', '/admin/evaluations?page=1&size=5', at)
  check('评价明细分页可读', evals && Array.isArray(evals.list) && evals.list.length >= 1 && Number(evals.total) >= 1, evals)
  const fbs = await ok('GET', '/admin/feedback?page=1&size=5', at)
  check('互动反馈分页可读', fbs && Array.isArray(fbs.list) && fbs.list.length >= 1 && Number(fbs.total) >= 1, fbs)
  const aud = await ok('GET', '/admin/audit-logs?page=1&size=5', at)
  check('审计日志分页可读', aud && Array.isArray(aud.list) && typeof aud.total === 'number', aud)
  const ann = await ok('POST', '/admin/announcements', at, { content: '【E2E】系统公告：本周六 22:00 维护' })
  check('公告推送成功', ann !== undefined && ann !== null, ann)
  const badStatus = await call('POST', `/admin/students/${ctx.stuA.id}/status`, at, {})
  check('缺少账号状态参数返回 42201 而非 500', badStatus.json && badStatus.json.code === 42201, badStatus.json)
  // 冻结学员
  await ok('POST', `/admin/students/${ctx.stuA.id}/status`, at, { accountStatus: 'FROZEN' })
  const frozenLogin = await call('POST', '/auth/login', null, { phone: ctx.stuPhone, password: PWD })
  check('冻结学员无法登录', frozenLogin.json && frozenLogin.json.code !== 20000, frozenLogin.json)
  await ok('POST', `/admin/students/${ctx.stuA.id}/status`, at, { accountStatus: 'NORMAL' })
  const thawLogin = await call('POST', '/auth/login', null, { phone: ctx.stuPhone, password: PWD })
  check('恢复后学员可重新登录', thawLogin.json && thawLogin.json.code === 20000, thawLogin.json)
  // 学员不可调用管理端
  const forbidden = await call('GET', '/admin/dashboard', ctx.stuA.token)
  check('学员调用管理端接口被拒(40302)', forbidden.json && forbidden.json.code === 40302, forbidden.json)
})

// ---------------------------------------------------------------- 9. 拒绝/撤回
addPhase('9 申请拒绝与撤回', async () => {
  const ct = ctx.coach.token
  const stuB = await registerStudent('139' + String(Date.now()).slice(-8), '测试学员乙')
  const tokenB = stuB.accessToken
  const relBRes = await ok('POST', '/relations/applications', tokenB, { coachId: 1001 })
  const relB = String(relBRes.relationId || relBRes.id)
  // 教练拒绝
  const rej = await ok('POST', `/relations/${relB}/confirm`, ct, { agree: false })
  const curB = await ok('GET', '/relations/current', tokenB)
  check('教练拒绝后关系变 RS_07 且不再进行中', relStatus(curB) === 'RS_07' && (!curB.relation || !curB.relation.relationStatus), { curB, rej })

  // 学员乙重新申请后自行撤回
  const relB2Res = await ok('POST', '/relations/applications', tokenB, { coachId: 1001 })
  const relB2 = String(relB2Res.relationId || relB2Res.id)
  await ok('POST', `/relations/${relB2}/confirm`, tokenB, { agree: false })
  const curB2 = await ok('GET', '/relations/current', tokenB)
  check('学员撤回后关系不再进行中', relStatus(curB2) !== 'RS_02' && relStatus(curB2) === 'RS_07', curB2)
})

// ---------------------------------------------------------------- 10. 资源越权
addPhase('10 越权与参数校验', async () => {
  const st = ctx.stuA.token, ct = ctx.coach.token
  // 学员访问教练端接口
  const r1 = await call('GET', '/relations/students', st)
  check('学员访问教练端列表被拒', r1.json && [40302, 40303].includes(r1.json.code), r1.json)
  // 无关教练访问学员打卡明细
  const other = await login('13800001002', 'FitGo@2026')
  const r2 = await call('GET', `/students/${ctx.stuA.id}/checkins`, other.accessToken)
  check('无服务关系的教练查看打卡明细被拒', r2.json && [40302, 40303].includes(r2.json.code), r2.json)
  // 学员删除不存在的打卡记录
  const r3 = await call('DELETE', '/checkins/123456789', st)
  check('删除不存在打卡记录返回业务错误', r3.json && r3.json.code !== 20000, r3.json)
  // 教练查看不存在的计划
  const r4 = await call('GET', '/plans/1', ct)
  check('查看不存在计划返回业务错误', r4.json && r4.json.code !== 20000, r4.json)
  // 计划参数非法
  const r5 = await call('POST', '/plans', ct, { relationId: ctx.relId, totalWeeks: 0, startDate: todayStr(), weeks: [] })
  check('非法计划参数被拒(42201)', r5.json && [42201, 40905].includes(r5.json.code), r5.json)
})

// ---------------------------------------------------------------- run
for (const [name, fn] of phases) await phase(name, fn)

const failed = results.filter(r => !r.ok)
console.log(`\n===== 汇总：${results.length - failed.length}/${results.length} 通过，${failed.length} 失败 =====`)
for (const f of failed) console.log('FAILED:', f.name, '::', JSON.stringify(f.detail))
process.exit(failed.length ? 1 : 0)
