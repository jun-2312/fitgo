<template>
  <section class="auth-split">
    <aside class="auth-hero">
      <div>
        <div class="hero-logo"><i>F</i><span>健行 FitGo</span></div>
        <span class="hero-kicker">TRAIN · TRACK · REPEAT</span>
        <h1>练得明白，<br /><em>进步有据。</em></h1>
        <p class="hero-lead">健身训练打卡与计划管理系统：教练编制计划并派发日课，学员逐组打卡留痕，阶段报告用数据说话。</p>
        <ul class="hero-points">
          <li><b>01</b>教练派发日课与动作，学员按组打卡，支持多次补交</li>
          <li><b>02</b>逐项数据授权、关系状态机与合规审计全程留痕</li>
          <li><b>03</b>周期报告、肌群周组数与出勤日历自动汇总</li>
        </ul>
      </div>
      <div class="hero-foot">
        <span>FR-01 · API-01～03</span>
        <span>广州商学院 · 软件工程课程综合实践</span>
      </div>
    </aside>

    <div class="auth-panel">
      <div class="auth-form-card">
        <div class="form-head">
          <span class="form-kicker">账号入口</span>
          <h2>{{ modeTitle }}</h2>
          <p class="mode-desc">{{ modeDesc }}</p>
        </div>

        <div class="tabs">
          <button v-for="t in tabs" :key="t.key" type="button" class="tab" :class="{ active: mode === t.key }"
                  @click="switchMode(t.key)">{{ t.label }}</button>
        </div>

        <div v-if="mode === 'register'" class="field">
          <label>账号类型</label>
          <div class="role-pick">
            <button type="button" class="role-opt" :class="{ on: regRole === 'STUDENT' }" @click="regRole = 'STUDENT'">
              <b>学员</b><small>注册即可使用</small>
            </button>
            <button type="button" class="role-opt" :class="{ on: regRole === 'COACH' }" @click="regRole = 'COACH'">
              <b>教练</b><small>提交资质，审核通过后启用</small>
            </button>
          </div>
        </div>

        <div class="field">
          <label>手机号</label>
          <input ref="phoneEl" v-model="phone" class="input" placeholder="请输入手机号" maxlength="11"
                 autocomplete="off" />
        </div>

        <div class="field">
          <label>{{ mode === 'login' ? '密码' : '验证码' }}</label>
          <input v-if="mode === 'login'" ref="passwordEl" v-model="password" type="password" class="input"
                 placeholder="请输入密码" autocomplete="new-password" @keyup.enter="submit" />
          <div v-else class="code-row">
            <input v-model="code" class="input" placeholder="6 位验证码" maxlength="6"
                   autocomplete="one-time-code" />
            <button class="btn btn-ghost" :disabled="sending" @click="send">{{ sending ? '发送中…' : '发送验证码' }}</button>
          </div>
        </div>

        <div v-if="mode !== 'login'" class="field">
          <label>{{ mode === 'register' ? '设置密码' : '新密码' }} <span class="muted">（8-64 位）</span></label>
          <input v-model="newPassword" type="password" class="input" placeholder="请输入密码"
                 autocomplete="new-password" @keyup.enter="submit" />
        </div>

        <div v-if="mode === 'register' && regRole === 'COACH'" class="coach-fields">
          <p class="coach-fields-tip">教练为资质审核岗位，以下信息将提交管理员审核；审核通过前无法登录和接单。</p>
          <div class="field">
            <label>真实姓名 <span class="req">*</span></label>
            <input v-model="coachForm.displayName" class="input" placeholder="如 张伟" maxlength="50" />
          </div>
          <div class="field">
            <label>擅长方向</label>
            <input v-model="coachForm.specialty" class="input" placeholder="如 减脂与体态管理" maxlength="100" />
          </div>
          <div class="field-row">
            <div class="field">
              <label>从业年限</label>
              <input v-model.number="coachForm.yearsOfExp" class="input" type="number" min="0" max="60" placeholder="可空" />
            </div>
          </div>
          <div class="field">
            <label>个人简介 <span class="muted">（可空，500 字内）</span></label>
            <textarea v-model="coachForm.intro" class="input" rows="3" maxlength="500" placeholder="简单介绍你的教学风格与专长"></textarea>
          </div>
        </div>

        <button class="btn btn-block submit-btn" :disabled="busy" @click="submit">
          {{ busy ? '处理中…' : submitLabel }}
        </button>

        <div v-if="err" class="ui-notice ui-notice-error" style="margin-bottom:0">
          <span class="ui-notice-icon">!</span><span>{{ err }}</span>
        </div>
        <div v-if="ok" class="ui-notice ui-notice-ok" style="margin-bottom:0">
          <span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span>
        </div>

        <p class="auth-foot">验证码仅用于注册与找回密码，不能代替密码；登录即表示遵循项目隐私与数据授权规则。</p>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api01, api02, apiRegister, apiCoachApply, apiResetPassword } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { useRouter } from 'vue-router'

type Mode = 'login' | 'register' | 'reset'
const tabs = [
  { key: 'login' as Mode, label: '登录' },
  { key: 'register' as Mode, label: '注册' },
  { key: 'reset' as Mode, label: '找回密码' },
]
const auth = useAuthStore()
const router = useRouter()
const mode = ref<Mode>('login')
const regRole = ref<'STUDENT' | 'COACH'>('STUDENT')
const phone = ref('')
const password = ref('')
const code = ref('')
const newPassword = ref('')
const coachForm = ref({
  displayName: '', specialty: '', yearsOfExp: null as number | null, intro: '',
})
const sending = ref(false)
const busy = ref(false)
const err = ref('')
const ok = ref('')
const phoneEl = ref<HTMLInputElement | null>(null)
const passwordEl = ref<HTMLInputElement | null>(null)

onMounted(() => {
  // 浏览器可能在挂载后自动回填历史账号密码（如 tom），用户未聚焦输入时清空，保证初始表单为空
  const clearAutofill = () => {
    const active = document.activeElement
    if (active === phoneEl.value || active === passwordEl.value || busy.value) return
    phone.value = ''
    password.value = ''
  }
  window.setTimeout(clearAutofill, 250)
  window.setTimeout(clearAutofill, 900)
})

const modeTitle = computed(() => {
  if (mode.value === 'register') return regRole.value === 'COACH' ? '教练入驻申请' : '注册学员账号'
  return mode.value === 'login' ? '欢迎回来' : '找回密码'
})
const modeDesc = computed(() => {
  if (mode.value === 'register') {
    return regRole.value === 'COACH'
      ? '教练为资质审核岗位：验证码验证手机号并设置密码后提交入驻申请，待管理员审核通过方可登录。'
      : '验证码验证手机号归属，并设置密码，首次注册自动创建学员账号。'
  }
  return mode.value === 'login'
    ? '使用手机号和密码登录。验证码不能代替密码。'
    : '忘记密码？用手机验证码设置新密码，随后返回登录。'
})
const submitLabel = computed(() => {
  if (mode.value === 'register') return regRole.value === 'COACH' ? '提交入驻申请' : '注册并登录'
  return mode.value === 'login' ? '登录' : '重置密码'
})

function switchMode(m: Mode) {
  mode.value = m
  err.value = ''
  ok.value = ''
  code.value = ''
}
async function send() {
  err.value = ''
  ok.value = ''
  if (!/^1[3-9]\d{9}$/.test(phone.value)) { err.value = '请输入正确的手机号'; return }
  sending.value = true
  try {
    const r = await api01({ phone: phone.value })
    if (r.devCode) code.value = String(r.devCode)
    ok.value = '验证码已发送' + (r.devCode ? '（本地联调模式已自动填入）' : '')
  } catch (e) { fail(e) } finally { sending.value = false }
}

async function submit() {
  err.value = ''
  ok.value = ''
  busy.value = true
  try {
    if (mode.value === 'reset') {
      await apiResetPassword({ phone: phone.value, code: code.value, newPassword: newPassword.value })
      ok.value = '密码已重置，请切换到「登录」用新密码登录。'
      switchMode('login')
      password.value = ''
      return
    }
    // 教练入驻申请：落 PENDING 待审，不签发令牌、不跳转
    if (mode.value === 'register' && regRole.value === 'COACH') {
      const f = coachForm.value
      if (!f.displayName.trim()) {
        throw new Error('请填写真实姓名')
      }
      await apiCoachApply({
        phone: phone.value, code: code.value, password: newPassword.value,
        displayName: f.displayName.trim(),
        specialty: f.specialty.trim() || undefined,
        yearsOfExp: f.yearsOfExp == null ? null : Number(f.yearsOfExp),
        intro: f.intro.trim() || undefined,
      })
      ok.value = '入驻申请已提交，请等待管理员审核资质；审核通过后可用该手机号登录教练端。'
      code.value = ''
      newPassword.value = ''
      return
    }
    const r = mode.value === 'login'
      ? await api02({ phone: phone.value, password: password.value })
      : await apiRegister({ phone: phone.value, code: code.value, password: newPassword.value })
    auth.setSession(r.accessToken, r.userId, r.role as 'STUDENT' | 'COACH' | 'ADMIN')
    ok.value = '登录成功：' + r.role
    await router.push(r.role === 'COACH' ? '/coach/students/profile'
      : r.role === 'ADMIN' ? '/admin/dashboard' : '/student/profile')
  } catch (e) { fail(e) } finally { busy.value = false }
}

function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
</script>

<style scoped>
.auth-split {
  display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  min-height: 100vh; background: var(--fit-dark);
}
.auth-hero {
  padding: 44px 46px 34px;
  display: flex; flex-direction: column; justify-content: space-between; gap: 32px;
  color: #fff;
  background:
    radial-gradient(520px 360px at 100% 0%, rgba(204, 245, 63, .18), transparent 70%),
    radial-gradient(420px 300px at 0% 100%, rgba(255, 90, 31, .16), transparent 70%),
    var(--fit-dark);
}
.hero-logo {
  display: flex; align-items: center; gap: 10px;
  font-size: 18px; font-weight: 900; letter-spacing: .06em; margin-bottom: 40px;
}
.hero-logo i {
  width: 34px; height: 34px; border-radius: 10px;
  background: var(--fit-lime); color: var(--fit-dark);
  display: grid; place-items: center; font-style: normal; font-weight: 900; font-size: 17px;
  font-family: Arial, Helvetica, sans-serif;
}
.hero-kicker {
  display: block; font-size: 11px; font-weight: 800; letter-spacing: .22em;
  color: var(--fit-primary); margin-bottom: 12px;
}
.auth-hero h1 {
  font-size: clamp(36px, 4.6vw, 56px); font-weight: 900;
  letter-spacing: -2px; line-height: 1.04; margin: 0;
}
.auth-hero h1 em { font-style: normal; color: var(--fit-lime); }
.hero-lead { color: #B4BAA9; font-size: 14px; line-height: 1.8; margin: 18px 0 0; max-width: 430px; }
.hero-points { list-style: none; padding: 0; margin: 30px 0 0; display: grid; gap: 0; max-width: 460px; }
.hero-points li {
  display: flex; gap: 12px; font-size: 12.5px; line-height: 1.65; color: #C9CEC0;
  padding: 11px 0; border-top: 1px solid #242822;
}
.hero-points b { color: var(--fit-primary); font-weight: 900; font-variant-numeric: tabular-nums; flex: none; }
.hero-foot {
  display: flex; justify-content: space-between; gap: 12px; flex-wrap: wrap;
  font-size: 11px; color: #6E7563; letter-spacing: .04em;
  border-top: 1px solid #242822; padding-top: 16px;
}

.auth-panel {
  display: grid; place-items: center; padding: 34px;
  background: var(--fit-bg);
  background-image: radial-gradient(420px 260px at 100% 100%, rgba(255, 90, 31, .07), transparent 70%);
}
.auth-form-card {
  width: 100%; max-width: 412px;
  background: #fff; border: 1px solid var(--fit-border); border-radius: 18px;
  padding: 28px 28px 22px;
  box-shadow: 0 18px 40px rgba(20, 23, 19, .10);
}
.form-kicker { font-size: 10.5px; font-weight: 800; letter-spacing: .16em; color: var(--fit-primary); }
.form-head h2 { font-size: 27px; font-weight: 900; letter-spacing: -.8px; margin: 4px 0 6px; line-height: 1.15; color: var(--fit-ink); }
.mode-desc { margin: 0 0 16px; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.tabs { display: flex; gap: 4px; padding: 4px; border-radius: 11px; background: #F6F1E6; margin-bottom: 18px; }
.tab {
  flex: 1; border: 0; background: none; padding: 9px 10px; font-family: inherit;
  font-size: 13px; font-weight: 700; color: var(--fit-grey); cursor: pointer;
  border-radius: 8px; transition: background .15s, color .15s;
}
.tab:hover { color: var(--fit-ink); }
.tab.active { background: var(--fit-dark); color: var(--fit-lime); font-weight: 800; }

.auth-form-card .field { margin-bottom: 13px; min-width: 0; }
.role-pick { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.role-opt {
  display: flex; flex-direction: column; align-items: flex-start; gap: 3px;
  padding: 11px 13px; border: 1px solid var(--fit-border); border-radius: 11px;
  background: var(--fit-warm); cursor: pointer; text-align: left; font-family: inherit;
  transition: border-color .15s, background .15s, box-shadow .15s;
}
.role-opt:hover { border-color: #F6DCC8; }
.role-opt.on { border-color: var(--fit-primary); background: var(--fit-primary-soft); box-shadow: inset 0 0 0 1px var(--fit-primary); }
.role-opt b { font-size: 13.5px; font-weight: 800; color: var(--fit-ink); }
.role-opt small { font-size: 11px; color: var(--fit-grey); line-height: 1.45; }
.coach-fields {
  display: flex; flex-direction: column; gap: 12px;
  margin: 4px 0 8px; padding: 14px;
  border: 1px dashed #F6DCC8; border-radius: 12px; background: #FFFBF6;
}
.coach-fields-tip { margin: 0; font-size: 12px; line-height: 1.65; color: var(--fit-primary-dark); font-weight: 600; }
.coach-fields .field { margin: 0; }
.field-row { display: flex; gap: 12px; }
.field-row .field { flex: 1; }
.req { color: var(--fit-danger); }
.code-row { display: flex; gap: 10px; }
.code-row .btn { white-space: nowrap; }
.submit-btn { width: 100%; padding: 12px; font-size: 15px; margin-top: 2px; }
.auth-foot { margin: 14px 0 0; font-size: 11px; line-height: 1.65; color: var(--fit-grey-light); }

@media (max-width: 900px) {
  .auth-split { grid-template-columns: 1fr; }
  .auth-hero { padding: 26px 22px 22px; gap: 20px; }
  .hero-logo { margin-bottom: 22px; }
  .auth-hero h1 { font-size: 34px; letter-spacing: -1.2px; }
  .hero-lead { font-size: 13px; margin-top: 12px; }
  .hero-points { display: none; }
  .auth-panel { padding: 22px 16px 38px; }
  .auth-form-card { padding: 22px 18px 18px; }
}
</style>
