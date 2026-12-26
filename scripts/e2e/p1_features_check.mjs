// P1 增强功能端到端验证：管理端分页、动作库 CRUD、通知分页/未读、登录口令校验。
// 用法：node scripts/e2e/p1_features_check.mjs（可用 FITGO_BASE 覆盖后端地址）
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
  return { status: res.status, json }
}
async function ok(method, path, token, body) {
  const r = await call(method, path, token, body)
  if (!r.json || r.json.code !== 20000) throw new Error(`${method} ${path} -> ${JSON.stringify(r.json)}`)
  return r.json.data
}
async function login(phone, password) {
  return ok('POST', '/auth/login', null, { phone, password })
}

const ctx = {}
async function main() {
  // ---------- 1. 管理端分页 ----------
  ctx.admin = await login('13900000000', '12345678')
  const coaches1 = await ok('GET', '/admin/coaches?page=1&size=1', ctx.admin.accessToken)
  const coaches2 = await ok('GET', '/admin/coaches?page=2&size=1', ctx.admin.accessToken)
  check('教练列表返回分页结构 list/total/page/size/pages',
    Array.isArray(coaches1.list) && Number(coaches1.total) >= 2 && coaches1.page === 1 && coaches1.size === 1 && coaches1.pages >= 2, coaches1)
  check('教练列表第 2 页与第 1 页不重复',
    coaches2.list.length === 1 && String(coaches2.list[0].coachId) !== String(coaches1.list[0].coachId), { p1: coaches1.list, p2: coaches2.list })
  const studs = await ok('GET', '/admin/students?page=1&size=1', ctx.admin.accessToken)
  check('学员列表分页结构正确', Array.isArray(studs.list) && typeof studs.total === 'number' && studs.page === 1, studs)
  const aud = await ok('GET', '/admin/audit-logs?page=1&size=2', ctx.admin.accessToken)
  check('审计日志分页结构正确', Array.isArray(aud.list) && typeof aud.total === 'number' && aud.size === 2, aud)

  // ---------- 2. 动作库管理 ----------
  const before = await ok('GET', '/admin/exercises', ctx.admin.accessToken)
  check('管理端动作库列表可读且含启用状态字段', Array.isArray(before) && before.length >= 27 && before.every(e => e.enabled === 0 || e.enabled === 1), before && before.length)
  const name = '【E2E】绳索上斜飞鸟' + Date.now().toString().slice(-5)
  const created = await ok('POST', '/admin/exercises', ctx.admin.accessToken, {
    name, muscleGroup: '胸', equipment: '绳索', sets: 3, reps: 12, intensityPct: 60, restSec: 60, rpe: 7.5,
    warmup: '肩袖绕环', substitute: '哑铃飞鸟', stopCondition: '肩前侧疼痛立即停止',
  })
  check('新建动作成功且落为内置启用', String(created.name) === name && created.source === 'BUILTIN' && created.enabled === 1 && created.defaultSets === 3, created)
  const dup = await call('POST', '/admin/exercises', ctx.admin.accessToken, { name, muscleGroup: '胸' })
  check('同名动作被拒绝(42201)', dup.json && dup.json.code === 42201, dup.json)
  const updated = await ok('PUT', `/admin/exercises/${created.exerciseId}`, ctx.admin.accessToken, {
    name: name + '改', muscleGroup: '背', equipment: '绳索', sets: 4, reps: 10, intensityPct: 65, restSec: 90,
  })
  check('编辑动作成功（名称/肌群/参数更新）', updated.name === name + '改' && updated.muscleGroup === '背' && updated.defaultSets === 4, updated)
  const off = await ok('POST', `/admin/exercises/${created.exerciseId}/status`, ctx.admin.accessToken, { enabled: false })
  check('停用动作成功', off.enabled === 0, off)
  const disabledList = await ok('GET', `/admin/exercises?keyword=${encodeURIComponent(name + '改')}&enabled=0`, ctx.admin.accessToken)
  check('停用后仍可在管理端列表查到（enabled=0）', disabledList.some(e => String(e.exerciseId) === String(created.exerciseId)), disabledList)
  const coachView = await ok('GET', '/exercises?keyword=' + encodeURIComponent(name + '改'), ctx.coach ? ctx.coach.accessToken : ctx.admin.accessToken)
  // 教练端动作字典只返回启用项：管理员查询走 admin 接口，这里用 admin token 调 /exercises 会被角色检查拒绝（仅 COACH/ADMIN 均允许，ADMIN 只看到 BUILTIN 启用项）
  check('停用动作不下发教练端字典', Array.isArray(coachView) && !coachView.some(e => String(e.exerciseId) === String(created.exerciseId)), coachView)
  const on = await ok('POST', `/admin/exercises/${created.exerciseId}/status`, ctx.admin.accessToken, { enabled: true })
  check('重新启用动作成功', on.enabled === 1, on)

  // ---------- 3. 通知分页与未读 ----------
  // 公告只推送学员/教练（管理员不在广播名单内），所以用一个新注册学员账号验证未读与游标分页
  const notifyPhone = '137' + String(Math.floor(10000000 + Math.random() * 89999999))
  const notifySms = await ok('POST', '/auth/sms-code', null, { phone: notifyPhone })
  await ok('POST', '/auth/register', null, { phone: notifyPhone, code: notifySms.devCode, password: 'Notify@2026' })
  const student = await login(notifyPhone, 'Notify@2026')
  await ok('POST', '/admin/announcements', ctx.admin.accessToken, { content: '【P1检查】通知分页与未读角标验证' })
  const unread = await ok('GET', '/notify/unread', student.accessToken)
  check('未读接口返回数字', typeof unread.unread === 'number' && unread.unread >= 1, unread)
  const np1 = await ok('GET', '/notify/page?limit=1', student.accessToken)
  check('通知分页第一页返回 items/hasMore/unread',
    Array.isArray(np1.items) && np1.items.length === 1 && typeof np1.hasMore === 'boolean' && typeof np1.unread === 'number' && np1.unread >= 1, np1)
  if (np1.hasMore) {
    const np2 = await ok('GET', `/notify/page?limit=1&beforeId=${np1.nextBeforeId}`, student.accessToken)
    check('通知第二页游标不重复且更早', np2.items.length === 1 && String(np2.items[0].id) !== String(np1.items[0].id), { p1: np1.items[0], p2: np2.items[0] })
  } else {
    check('通知第二页游标（当前仅一条，跳过）', true, np1)
  }
  const mark = await ok('POST', '/notify/read', student.accessToken, { all: true })
  check('全部已读后未读数为 0', Number(mark.unread) === 0, mark)

  // ---------- 4. 登录口令校验（不做失败锁定，密码错误不应挡住正确密码） ----------
  const phone = '139' + String(Math.floor(10000000 + Math.random() * 89999999))
  const sms = await ok('POST', '/auth/sms-code', null, { phone })
  const code = sms.devCode
  check('dev 环境短信验证码可下发(devCode)', /^\d{6}$/.test(String(code || '')), sms)
  const pwd = 'LockTest@2026'
  await ok('POST', '/auth/register', null, { phone, code, password: pwd })
  let wrong = null
  for (let i = 1; i <= 6; i++) wrong = await call('POST', '/auth/login', null, { phone, password: 'WrongPass@' + i })
  check('密码错误返回 40101 且提示统一文案', wrong.json && wrong.json.code === 40101 && wrong.json.message === '手机号或密码错误', wrong.json)
  const rightAfter = await ok('POST', '/auth/login', null, { phone, password: pwd })
  check('连续输错后仍可用正确密码登录（无锁定）', !!rightAfter.accessToken, rightAfter)

  const failed = results.filter(r => !r.ok)
  console.log(`\n结果：${results.length - failed.length}/${results.length} 通过`)
  if (failed.length) process.exit(1)
}
main().catch(e => { console.error('脚本异常：', e); process.exit(1) })
