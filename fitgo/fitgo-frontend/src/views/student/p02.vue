<template>
  <section class="ui-page">
    <router-link class="ui-back" to="/student/profile">← 返回个人中心</router-link>
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">02</span>
        <div>
          <h1>体测与目标采集</h1>
          <p class="ui-page-sub">FR-01／FR-02.1 · API-04</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">个人信息与体测分两处保存：改姓名/性别/生日不会生成新的画像版本；体测提交后才生成新画像与目标基线。训练基础、体型与关节情况用于教练编制计划时的参数建议，不构成诊断结论。</p>

    <div class="card">
      <p class="card-title">个人信息<span class="muted"> 姓名、性别、年龄与体测分开放：改这些不会生成新的画像版本</span></p>
      <div class="grid">
        <div class="field">
          <label>姓名</label>
          <input class="input" v-model="info.realName" maxlength="30" :placeholder="info.nickname ? '未填时显示昵称：' + info.nickname : '如 张三'" />
        </div>
        <div class="field">
          <label>性别</label>
          <div class="seg seg-sm">
            <button v-for="g in genders" :key="g.code" class="seg-btn"
                    :class="{ on: info.gender === g.code }" @click="pickGender(g.code)">{{ g.label }}</button>
          </div>
        </div>
        <div class="field">
          <label>出生日期<span class="muted"> → 年龄自动算</span></label>
          <input class="input" v-model="info.birthDate" type="date" min="1900-01-01" />
          <p class="hint">{{ info.age != null ? '当前年龄：' + info.age + ' 岁' : '填了生日才能算出年龄；年龄影响计划强度与恢复安排' }}</p>
        </div>
      </div>
      <div class="row mt">
        <button class="btn btn-ghost" :disabled="infoBusy" @click="saveInfo">{{ infoBusy ? '保存中…' : '保存个人信息' }}</button>
        <span class="muted" v-if="infoSaved">已保存</span>
      </div>
    </div>

    <div class="card">
      <p class="card-title">基础数据</p>
      <div class="grid">
        <div class="field"><label>身高 cm</label><input class="input" v-model.number="f.heightCm" type="number" min="100" max="250" /></div>
        <div class="field"><label>体重 kg</label><input class="input" v-model.number="f.weightKg" type="number" min="30" max="300" /></div>
        <div class="field"><label>体脂率 %（选填）</label><input class="input" v-model.number="f.bodyFatPct" type="number" min="3" max="60" placeholder="不知道可留空" /></div>
        <div class="field"><label>每周可用天数</label><input class="input" v-model.number="f.weeklyDays" type="number" min="1" max="7" /></div>
        <div class="field"><label>目标类型</label><select class="input" v-model="f.goalType">
          <option value="FAT_LOSS">减脂</option><option value="MUSCLE_GAIN">增肌</option>
          <option value="CONDITIONING">体能提升</option><option value="HABIT">习惯养成</option></select></div>
        <div class="field"><label>期望周期（周）</label><input class="input" v-model.number="f.expectedWeeks" type="number" min="1" max="104" /></div>
      </div>
    </div>

    <div class="card">
      <p class="card-title">训练基础</p>
      <p class="muted">决定计划按几周一个块推进、多久减载一次。填「实际」而不是「希望」。</p>
      <div class="field">
        <label>是否有系统训练基础</label>
        <div class="seg">
          <button class="seg-btn" :class="{ on: f.hasTrainingBase === true }" @click="setBase(true)">有，一直在规律训练</button>
          <button class="seg-btn" :class="{ on: f.hasTrainingBase === false }" @click="setBase(false)">没有／刚开始</button>
        </div>
      </div>
      <div v-if="f.hasTrainingBase" class="grid mt">
        <div class="field">
          <label>累计系统训练时长</label>
          <div class="unit-row">
            <input class="input" v-model.number="dur.value" type="number" min="1" max="720" />
            <select class="input unit-sel" v-model="dur.unit">
              <option value="day">天</option><option value="month">月</option><option value="year">年</option>
            </select>
          </div>
          <p class="hint">折算约 {{ monthsText }}</p>
        </div>
        <div class="field">
          <label>每周实际训练天数</label>
          <input class="input" v-model.number="f.trainingFreqPerWeek" type="number" min="0" max="7" />
          <p class="hint">近 3 个月平均；中途停练超过 3 个月按恢复期算</p>
        </div>
      </div>
    </div>

    <div class="card">
      <p class="card-title">体型（选填）</p>
      <p class="muted">只作训练偏好参考。体型与脂肪分布主要由遗传和激素决定，不能据此判断「练哪瘦哪」。</p>
      <div class="chips">
        <button v-for="s in shapes" :key="s.code" class="chip" :class="{ on: f.bodyShape === s.code }"
                @click="pickShape(s.code)">
          <strong>{{ s.label }}</strong><small>{{ s.desc }}</small>
        </button>
      </div>
    </div>

    <div class="card">
      <p class="card-title">希望改善的目标肌群<span class="muted"> 最多 3 个，点选顺序即优先级</span></p>
      <div class="chips chips-sm">
        <button v-for="m in muscles" :key="m.code" class="chip chip-sm" :class="{ on: order(m.code) > 0 }"
                @click="toggleMuscle(m.code)">
          <span v-if="order(m.code) > 0" class="ord">{{ order(m.code) }}</span>{{ m.label }}
        </button>
      </div>
      <p class="hint">{{ targetMusclesText }}</p>
    </div>

    <div class="card">
      <p class="card-title">关节与伤病（选填）</p>
      <p class="muted">只在有情况下填。数据加密存储，仅用于教练降强度与换动作的提示，不构成诊断结论。</p>
      <div class="row mt"><label><input type="checkbox" v-model="f.healthConsent" /> 单独同意记录健康限制</label></div>
      <template v-if="f.healthConsent">
        <div class="joint-wrap">
          <table class="joint-table">
            <thead>
              <tr><th>部位</th><th v-for="l in levels" :key="l.code">{{ l.label }}</th></tr>
            </thead>
            <tbody>
              <tr v-for="j in joints" :key="j.code">
                <th>{{ j.label }}</th>
                <td v-for="l in levels" :key="l.code">
                  <label class="pick"><input type="radio" :name="j.code" :value="l.code" v-model="jointState[j.code]" /></label>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div class="field mt"><label>补充说明（选填）</label>
          <input class="input" v-model="f.healthLimit" placeholder="如：左膝半月板 2023 年手术，医生允许力量训练" /></div>
        <p class="hint">有明确诊断或术后康复期，请以医生与康复师意见为准；系统只做训练强度与动作选择的提示。</p>
      </template>
    </div>

    <div class="row">
      <button class="btn" :disabled="busy" @click="submit">{{ busy ? '提交中…' : (loaded ? '提交并更新画像' : '提交体测记录') }}</button>
      <router-link class="btn btn-ghost" to="/student/profile">取消</router-link>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok">
      <span class="ui-notice-icon">&#10003;</span>
      <span>{{ ok }}</span>
      <router-link class="ui-notice-link" to="/student/profile">查看个人中心 →</router-link>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { api04, api05, accountBasic, saveAccountBasic } from '@/api/profile'
import type { BasicInfoDTO, MeasurementDTO } from '@/types/dto'

const genders = [
  { code: 'MALE', label: '男' }, { code: 'FEMALE', label: '女' }, { code: 'SECRET', label: '不透露' },
]
const info = reactive<BasicInfoDTO>({ realName: '', gender: undefined, birthDate: undefined })
const infoBusy = ref(false)
const infoSaved = ref(false)

const JOINT_CODES = ['KNEE', 'LOW_BACK', 'SHOULDER', 'ELBOW', 'WRIST', 'HIP', 'ANKLE', 'NECK']
const shapes = [
  { code: 'RECTANGLE', label: '直筒型', desc: '肩腰臀宽度接近' },
  { code: 'HOURGLASS', label: '沙漏型', desc: '肩臀接近、腰明显细' },
  { code: 'PEAR', label: '梨型', desc: '臀腿比肩围宽' },
  { code: 'APPLE', label: '苹果型', desc: '腰腹围度大于臀' },
  { code: 'UNKNOWN', label: '不确定', desc: '不影响排课' },
]
const muscles = [
  { code: 'CHEST', label: '胸' }, { code: 'BACK', label: '背' }, { code: 'SHOULDER', label: '肩' },
  { code: 'ARM', label: '手臂' }, { code: 'CORE', label: '腹／核心' }, { code: 'GLUTE', label: '臀' },
  { code: 'LEG', label: '腿' },
]
const joints = [
  { code: 'KNEE', label: '膝' }, { code: 'LOW_BACK', label: '腰／下背' }, { code: 'SHOULDER', label: '肩' },
  { code: 'ELBOW', label: '肘' }, { code: 'WRIST', label: '腕' }, { code: 'HIP', label: '髋' },
  { code: 'ANKLE', label: '踝' }, { code: 'NECK', label: '颈' },
]
const levels = [
  { code: 'NONE', label: '正常' }, { code: 'MILD', label: '偶有不适' },
  { code: 'INJURY', label: '有诊断或旧伤' }, { code: 'POST_OP', label: '术后康复期' },
]

const f = reactive<MeasurementDTO>({
  heightCm: 175, weightKg: 70, bodyFatPct: undefined, weeklyDays: 4,
  goalType: 'MUSCLE_GAIN', expectedWeeks: 12, healthConsent: false, healthLimit: '',
  hasTrainingBase: true, trainingFreqPerWeek: 4, bodyShape: undefined, targetMuscles: [],
})
const dur = reactive({ value: 1, unit: 'year' as 'day' | 'month' | 'year' })
const jointState = reactive<Record<string, string>>(
  Object.fromEntries(JOINT_CODES.map(c => [c, 'NONE'])),
)
const loaded = ref(false)
const busy = ref(false)

/** 天/月/年统一折算为月，避免同一时长在不同单位下算出不同块长。 */
const months = computed(() => {
  const v = Number(dur.value)
  if (!Number.isFinite(v) || v <= 0) return 0
  if (dur.unit === 'year') return Math.round(v * 12)
  if (dur.unit === 'month') return Math.round(v)
  return Math.max(1, Math.round(v / 30))
})
const monthsText = computed(() => {
  const m = months.value
  if (m <= 0) return '0 个月（按初学处理）'
  return m >= 12 ? `${m} 个月（约 ${(m / 12).toFixed(1)} 年）` : `${m} 个月`
})
const targetMusclesText = computed(() => {
  const list = f.targetMuscles || []
  if (!list.length) return '未选：教练按全身均衡安排'
  const names = list.map(c => muscles.find(m => m.code === c)?.label || c)
  return '当前优先级：' + names.map((n, i) => `${i + 1}. ${n}`).join('　')
})

onMounted(async () => {
  loadBasic()
  try {
    const r = await api05()
    if (r.profile) {
      const p = r.profile
      if (p.heightCm) f.heightCm = p.heightCm
      if (p.weightKg) f.weightKg = p.weightKg
      if (p.bodyFatPct) f.bodyFatPct = p.bodyFatPct
      if (p.weeklyDays) f.weeklyDays = p.weeklyDays
      if (typeof p.hasTrainingBase === 'boolean') f.hasTrainingBase = p.hasTrainingBase
      if (p.trainingFreqPerWeek != null) f.trainingFreqPerWeek = p.trainingFreqPerWeek
      if (p.trainingMonths != null && p.trainingMonths > 0) {
        const m = p.trainingMonths
        if (m % 12 === 0 && m >= 12) { dur.value = m / 12; dur.unit = 'year' }
        else { dur.value = m; dur.unit = 'month' }
      }
      if (p.bodyShape) f.bodyShape = p.bodyShape
      if (p.targetMuscles?.length) f.targetMuscles = [...p.targetMuscles]
      if (p.jointFlags && Object.keys(p.jointFlags).length) {
        for (const [k, v] of Object.entries(p.jointFlags)) if (k in jointState) jointState[k] = v
      }
      loaded.value = true
    }
    if (r.baseline) {
      if (r.baseline.goalType) f.goalType = r.baseline.goalType
      if (r.baseline.expectedWeeks) f.expectedWeeks = r.baseline.expectedWeeks
    }
  } catch { /* 首次使用没有画像，保持默认值即可 */ }
})

function setBase(v: boolean) { f.hasTrainingBase = v }
function pickShape(code: string) { f.bodyShape = f.bodyShape === code ? undefined : code }
function pickGender(code: string) { info.gender = info.gender === code ? undefined : code }

async function loadBasic() {
  try {
    const b = await accountBasic()
    if (!b) return
    info.realName = b.realName || ''
    info.gender = b.gender || undefined
    info.birthDate = b.birthDate || undefined
    info.age = b.age ?? undefined
    info.nickname = b.nickname
  } catch { /* 个人信息拉取失败不影响体测表单 */ }
}

async function saveInfo() {
  infoBusy.value = true
  infoSaved.value = false
  err.value = ''; ok.value = ''
  try {
    const r = await saveAccountBasic({
      realName: info.realName?.trim() || undefined,
      gender: info.gender || undefined,
      birthDate: info.birthDate || undefined,
    })
    info.age = r.age ?? undefined
    info.nickname = r.nickname
    infoSaved.value = true
    done('个人信息已保存' + (r.age != null ? '（' + r.age + ' 岁）' : ''))
  } catch (e) { fail(e) } finally { infoBusy.value = false }
}
function order(code: string) { return (f.targetMuscles || []).indexOf(code) + 1 }
function toggleMuscle(code: string) {
  const list = f.targetMuscles || []
  const i = list.indexOf(code)
  if (i >= 0) { list.splice(i, 1); f.targetMuscles = [...list]; return }
  if (list.length >= 3) { fail('目标肌群最多选 3 个，先取消一个再选'); return }
  f.targetMuscles = [...list, code]
}

async function submit() {
  err.value = ''; ok.value = ''
  const jointFlags: Record<string, string> = {}
  for (const c of JOINT_CODES) if (jointState[c] && jointState[c] !== 'NONE') jointFlags[c] = jointState[c]
  const hasJoint = Object.keys(jointFlags).length > 0
  if ((hasJoint || f.healthLimit) && !f.healthConsent) {
    fail('填写了关节/伤病或健康限制，就必须勾选「单独同意记录健康限制」')
    return
  }
  busy.value = true
  try {
    const payload: MeasurementDTO = {
      ...f,
      bodyFatPct: numOrUndef(f.bodyFatPct),
      hasTrainingBase: f.hasTrainingBase === true,
      trainingMonths: f.hasTrainingBase ? months.value : 0,
      trainingFreqPerWeek: f.hasTrainingBase ? numOrUndef(f.trainingFreqPerWeek) : 0,
      bodyShape: f.bodyShape || undefined,
      targetMuscles: f.targetMuscles?.length ? [...f.targetMuscles] : undefined,
      jointFlags: f.healthConsent && hasJoint ? jointFlags : undefined,
      healthLimit: f.healthConsent ? f.healthLimit : undefined,
    }
    const r = await api04(payload)
    done('已生成画像 v' + r.versionNo + '，训练水平：' + r.levelTag + '，目标倾向：' + (r.goalTendency || '未设置'))
  } catch (e) { fail(e) } finally { busy.value = false }
}
/** 空字符串 / NaN / null 统一视为「未填」，避免把空值当 0 提交。 */
function numOrUndef(v: unknown): number | undefined {
  if (v === '' || v === null || v === undefined) return undefined
  const n = typeof v === 'number' ? v : Number(v)
  return Number.isFinite(n) ? n : undefined
}
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.hint { font-size: 12px; color: var(--fit-grey); margin: 6px 0 0; line-height: 1.5; }
.seg { display: flex; gap: 8px; flex-wrap: wrap; }
.seg-sm .seg-btn { padding: 9px 18px; }
.seg-btn { padding: 9px 14px; border: 1px solid var(--fit-border); border-radius: 10px;
  background: #fff; font-family: inherit; font-size: 13px; color: var(--fit-ink); cursor: pointer; }
.seg-btn.on { border-color: var(--fit-primary); background: var(--fit-primary-soft); color: var(--fit-primary-dark); font-weight: 700; }
.unit-row { display: flex; gap: 8px; }
.unit-sel { max-width: 96px; }
.chips { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 8px; margin-top: 10px; }
.chips-sm { grid-template-columns: repeat(auto-fill, minmax(112px, 1fr)); }
.chip { text-align: left; padding: 9px 11px; border: 1px solid var(--fit-border); border-radius: 10px;
  background: #fff; font-family: inherit; cursor: pointer; display: flex; flex-direction: column; gap: 2px; }
.chip strong { font-size: 13px; color: var(--fit-ink); font-weight: 700; }
.chip small { font-size: 11px; color: var(--fit-grey); }
.chip-sm { flex-direction: row; align-items: center; gap: 6px; justify-content: flex-start; font-size: 13px; }
.chip.on { border-color: var(--fit-primary); background: var(--fit-primary-soft); }
.chip.on strong { color: var(--fit-primary-dark); }
.ord { display: inline-grid; place-items: center; width: 17px; height: 17px; border-radius: 50%;
  background: var(--fit-primary); color: #fff; font-size: 11px; font-weight: 700; }
.joint-wrap { margin-top: 12px; overflow-x: auto; }
.joint-table { width: 100%; border-collapse: collapse; font-size: 13px; min-width: 520px; }
.joint-table th, .joint-table td { border-bottom: 1px solid var(--fit-border); padding: 7px 6px; text-align: center; }
.joint-table thead th { font-size: 12px; color: var(--fit-grey); font-weight: 400; }
.joint-table tbody th { text-align: left; color: var(--fit-ink); font-weight: 400; }
.pick { display: grid; place-items: center; cursor: pointer; }
@media (max-width: 768px) { .chips { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
