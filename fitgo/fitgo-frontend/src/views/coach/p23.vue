<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">23</span>
        <div>
          <h1>训练补录（代学员补交打卡）</h1>
          <p class="ui-page-sub">演示／漏记补录 · 独立页面 · 不影响原计划排期</p>
        </div>
      </div>
      <div class="head-actions">
        <button class="btn btn-ghost btn-sm" :disabled="loading" @click="refresh">{{ loading ? '刷新中…' : '刷新' }}</button>
        <span class="ui-page-role role-COACH">COACH</span>
      </div>
    </header>
    <p class="ui-page-note">
      可按<strong>自然月补交：本月今天及以前 + 上月整月</strong>内任意一天：教练代学员录入逐组数据，按所选日期写入出勤、连续打卡与阶段报告，并留审计日志。
      所选日期还没有日课时，会按模板动作自动生成一节「补录日课」；已有日课则按其动作覆盖写。
    </p>

    <div class="card">
      <div class="card-head">
        <p class="card-title">选择学员</p>
        <router-link class="btn btn-ghost btn-sm" to="/coach/students/report">查看出勤与报告 →</router-link>
      </div>
      <div v-if="!students.length" class="ui-empty-inline">
        <div class="ui-empty-icon">👥</div>
        <div><strong>还没有服务中的学员</strong><span>需先处理绑定申请，关系进入「服务中」后才会出现在这里。</span></div>
        <router-link class="btn ui-empty-btn" to="/coach/relations">去处理申请 →</router-link>
      </div>
      <div v-else class="grid">
        <div class="field">
          <label>服务中学员</label>
          <select class="input" v-model="selected" @change="onStudentChange">
            <option v-for="r in students" :key="r.relationId" :value="String(r.relationId)">
              {{ r.studentName }} · {{ r.studentPhoneMasked || '未绑定手机号' }} · {{ r.lastCheckinDate ? '最近 ' + r.lastCheckinDate : '还没有打卡' }}
            </option>
          </select>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">补交训练打卡<span class="muted" v-if="cur"> · {{ cur.studentName }}</span></p>
        <button class="btn btn-ghost btn-sm" :disabled="loading || !cur" @click="refresh">刷新状态</button>
      </div>
      <div v-if="!cur" class="hint">先在上方选择学员。</div>
      <div v-else-if="!schedules.length" class="ui-empty-inline">
        <div class="ui-empty-icon">📅</div>
        <div><strong>该学员还没有已派发的计划</strong><span>补交需要用计划里的动作当模板，请先派发一份训练计划。</span></div>
      </div>
      <template v-else>
        <div class="grid">
          <div class="field">
            <label>补交月份（本月 / 上月）</label>
            <select class="input" v-model="monthKey" @change="onMonthChange">
              <option v-for="m in monthOptions" :key="m.key" :value="m.key">{{ m.label }}</option>
            </select>
          </div>
          <div class="field">
            <label>补交日期（{{ monthKey.slice(5) }}月）</label>
            <select class="input" v-model="dayStr" @change="onDateChange">
              <option v-for="d in dayOptions" :key="d" :value="d">{{ monthLabel(monthKey) }}{{ Number(d) }}日{{ d === todayDay ? '（今天）' : '' }}</option>
            </select>
          </div>
          <div class="field">
            <label>动作来源</label>
            <div v-if="existing" class="source-fixed">
              <span class="tag" :class="existing.scheduleStatus === 'DONE' ? 'tag-ok' : 'tag-warn'">
                {{ existing.scheduleStatus === 'DONE' ? '当日已打卡，可再次补交加练' : '当日日课未打卡' }}
              </span>
              <span class="source-text">{{ existing.items.map(i => i.exerciseName).join(' / ') || '无动作' }}</span>
            </div>
            <select v-else class="input" v-model="templateId" @change="buildRows">
              <option v-for="s in templates" :key="s.scheduleId" :value="String(s.scheduleId)">
                {{ s.trainDate }}（周{{ WEEK[(s.dayNo || 1) - 1] }}）· {{ s.items.map(i => i.exerciseName).join(' / ') }}
              </option>
            </select>
          </div>
        </div>
        <p v-if="!existing && source" class="hint">
          该日期当前计划里没有日课：将按「{{ source.trainDate }}」的动作克隆生成一节补录日课（不进入计划编制视图，但计入出勤与报告计划量）。
        </p>

        <div class="chips mt">
          <span class="chip" :class="rows.length ? 'on' : 'off'">{{ rows.length }} 组</span>
          <span class="chip" :class="volume > 0 ? 'on' : 'off'">容量 {{ fmtNum(volume) }} kg</span>
          <span class="chip off">日期 {{ trainDate || '—' }}</span>
          <span class="chip" :class="existing ? 'on' : 'off'">{{ existing ? '复用当日日课' : '新建补录日课' }}</span>
        </div>

        <div v-if="rows.length" class="bf-table mt">
          <div class="bf-head">
            <span>动作</span><span>组</span><span>重量 kg</span><span>次数</span><span>RPE</span>
          </div>
          <div v-for="(row, idx) in rows" :key="idx" class="bf-row">
            <span class="bf-name">{{ row.exerciseName }}</span>
            <span class="bf-set">#{{ row.setNo }}</span>
            <input class="input bf-in" type="number" min="0" max="500" step="0.5" v-model.number="row.weightKg" />
            <input class="input bf-in" type="number" min="1" max="100" step="1" v-model.number="row.reps" />
            <input class="input bf-in" type="number" min="0" max="10" step="0.5" v-model.number="row.rpe" />
          </div>
        </div>
        <p v-else class="hint">该动作模板没有动作明细，无法补交。</p>
        <p class="hint">RPE ≥ 6 的组才计入阶段报告的「有效组」；重量填 0 表示自重／空杆。可直接改写任何一行的重量、次数与 RPE。</p>

        <p v-if="existing?.scheduleStatus === 'DONE'" class="hint">
          这一天已有打卡记录；再次补交会新增一节补录日课，作为当天另一次训练计入统计（支持一天多次打卡）。
        </p>
        <div class="actions mt">
          <button class="btn" :disabled="busy || !rows.length" @click="submit(false)">
            {{ busy ? '提交中…' : '确认补交这一天' }}
          </button>
          <button class="btn btn-ghost" :disabled="busy || !rows.length || !source" @click="submit(true)">
            {{ busy ? '处理中…' : '补齐上月与本月（跳过已有日课）' }}
          </button>
        </div>
        <p class="hint">
          批量补交会用当前填写的重量／次数／RPE，从 {{ minDateStr }}（上月 1 日）到今天逐个补录；某天已有正式日课会跳过，避免覆盖教练原安排。
        </p>
      </template>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { coachStudents } from '@/api/common'
import { backfillCheckin, studentSchedules } from '@/api/checkin'
import type { RelationView, StudentScheduleView } from '@/types/dto'

const WEEK = ['一', '二', '三', '四', '五', '六', '日']

interface BfRow { planExerciseId: string; exerciseName: string; setNo: number; weightKg: number; reps: number; rpe: number }

const students = ref<RelationView[]>([])
const selected = ref('')
const schedules = ref<StudentScheduleView[]>([])
const templateId = ref('')
const rows = ref<BfRow[]>([])
const busy = ref(false)
const loading = ref(false)
const err = ref('')
const ok = ref('')

const pad2 = (n: number) => String(n).padStart(2, '0')
function fmtDate(d: Date) {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
}
const now = new Date()
const todayStr = fmtDate(now)
const todayDay = pad2(now.getDate())
/** 补交窗口：上月 1 日至今天（按自然月，不再允许翻更早年份）。 */
const minDateStr = fmtDate(new Date(now.getFullYear(), now.getMonth() - 1, 1))
const curMonth = new Date(now.getFullYear(), now.getMonth(), 1)
const prevMonth = new Date(now.getFullYear(), now.getMonth() - 1, 1)
const monthOptions = [
  { key: `${curMonth.getFullYear()}-${pad2(curMonth.getMonth() + 1)}`,
    label: `${curMonth.getFullYear()}年${curMonth.getMonth() + 1}月（本月）` },
  { key: `${prevMonth.getFullYear()}-${pad2(prevMonth.getMonth() + 1)}`,
    label: `${prevMonth.getFullYear()}年${prevMonth.getMonth() + 1}月（上月）` },
]
const monthKey = ref(monthOptions[0].key)
const dayStr = ref(todayDay)
const trainDate = computed(() => `${monthKey.value}-${dayStr.value}`)
/** 可选日期：本月只到今天，上月整月（按当月实际天数生成，避免出现跨年长列表）。 */
const dayOptions = computed(() => {
  const [y, m] = monthKey.value.split('-').map(Number)
  const max = monthKey.value === monthOptions[0].key ? now.getDate() : new Date(y, m, 0).getDate()
  return Array.from({ length: max }, (_, i) => pad2(i + 1))
})
const monthLabel = (key: string) => `${Number(key.slice(5))}月`

function onMonthChange() {
  // 切到本月时若日期超过今天，收回到今天
  if (monthKey.value === monthOptions[0].key && dayStr.value > todayDay) dayStr.value = todayDay
  onDateChange()
}

const cur = computed(() => students.value.find(r => String(r.relationId) === selected.value) || null)
/** 正式日课（weekNo>=1）可作动作模板；补录生成的 weekNo=0 也可复用但不作模板选项。 */
const templates = computed(() => schedules.value.filter(s => (s.weekNo ?? 0) >= 1 && s.items?.length))
const existing = computed(() => schedules.value.find(s => s.trainDate === trainDate.value && (s.items?.length ?? 0) > 0) || null)
const source = computed(() => existing.value || templates.value.find(s => String(s.scheduleId) === templateId.value)
  || templates.value[0] || schedules.value.find(s => s.items?.length) || null)
const volume = computed(() => rows.value.reduce((acc, r) => {
  const w = Number(r.weightKg), n = Number(r.reps)
  return acc + (Number.isFinite(w) && Number.isFinite(n) ? w * n : 0)
}, 0))

onMounted(async () => {
  await loadStudents()
  await loadSchedules()
})

async function loadStudents() {
  loading.value = true
  try {
    students.value = await coachStudents()
    if (!students.value.some(r => String(r.relationId) === selected.value)) {
      selected.value = students.value.length ? String(students.value[0].relationId) : ''
    }
  } catch (e) { fail(e) } finally { loading.value = false }
}

async function loadSchedules() {
  const r = cur.value
  schedules.value = []
  rows.value = []
  if (!r) return
  try {
    schedules.value = await studentSchedules(r.studentId, r.relationId)
    if (!templates.value.some(s => String(s.scheduleId) === templateId.value)) {
      const recent = templates.value[templates.value.length - 1]
      templateId.value = recent ? String(recent.scheduleId) : ''
    }
    buildRows()
  } catch (e) { fail(e) }
}

async function refresh() {
  err.value = ''; ok.value = ''
  loading.value = true
  try {
    await loadStudents()
    await loadSchedules()
  } finally { loading.value = false }
}

function onStudentChange() {
  err.value = ''; ok.value = ''
  templateId.value = ''
  loadSchedules()
}

function onDateChange() {
  err.value = ''; ok.value = ''
  buildRows()
}

/** 按来源日课的动作与计划组数铺逐组行：次数默认计划次数、RPE 默认计划目标或 7、重量从 0 起填。 */
function buildRows() {
  const s = source.value
  if (!s) { rows.value = []; return }
  const out: BfRow[] = []
  for (const it of s.items) {
    if (!it?.itemId) continue
    const n = Math.max(1, Math.min(30, Number(it.sets) || 1))
    const reps = Math.max(1, Math.min(100, Number(it.reps) || 8))
    const rpe = it.rpeTarget == null ? 7 : Math.min(10, Math.max(0, Number(it.rpeTarget)))
    for (let k = 1; k <= n; k++) {
      out.push({ planExerciseId: String(it.itemId), exerciseName: it.exerciseName, setNo: k, weightKg: 0, reps, rpe })
    }
  }
  rows.value = out
}

function validateRows(): string | null {
  if (!rows.value.length) return '该模板没有动作明细，无法补交'
  for (const row of rows.value) {
    const w = Number(row.weightKg), n = Number(row.reps), rp = Number(row.rpe)
    if (!Number.isFinite(w) || w < 0 || w > 500) return `「${row.exerciseName}」第 ${row.setNo} 组重量需在 0–500 kg`
    if (!Number.isFinite(n) || n < 1 || n > 100 || !Number.isInteger(n)) return `「${row.exerciseName}」第 ${row.setNo} 组次数需为 1–100 的整数`
    if (!Number.isFinite(rp) || rp < 0 || rp > 10) return `「${row.exerciseName}」第 ${row.setNo} 组 RPE 需在 0–10`
  }
  return null
}

function payloadFor(date: string, src: StudentScheduleView) {
  return {
    trainDate: date,
    templateScheduleId: src.scheduleId,
    idempotencyKey: newKey(),
    sets: rows.value.map(x => ({
      setNo: x.setNo, planExerciseId: x.planExerciseId, exerciseName: x.exerciseName,
      weightKg: Number(x.weightKg), reps: Number(x.reps), rpe: Number(x.rpe),
    })),
  }
}

async function submit(batch: boolean) {
  const r = cur.value
  const src = source.value
  if (!r || !src) return
  if (!trainDate.value || trainDate.value < minDateStr || trainDate.value > todayStr) {
    fail(new Error(`补交日期需在 ${minDateStr} ~ ${todayStr}（上月 1 日至今天）之间`)); return
  }
  const bad = validateRows()
  if (bad) { fail(new Error(bad)); return }

  busy.value = true; err.value = ''; ok.value = ''
  try {
    if (!batch) {
      const groups = rows.value.length
      const res = await backfillCheckin(r.studentId, payloadFor(trainDate.value, src))
      const v = Number(res.volumeKg)
      await reloadAfterSubmit()
      ok.value = `已为 ${r.studentName || '学员'} 补交 ${trainDate.value} 的训练打卡：${groups} 组、容量 ${fmtNum(v)} kg`
        + (res.newSchedule ? '（已生成补录日课）' : '') + '；出勤与阶段报告已刷新。'
      return
    }
    // 批量：从「上月 1 日」到今天逐日补录；已有正式日课的日期跳过，只补没有日课的日期
    const dates: string[] = []
    const start = new Date(now.getFullYear(), now.getMonth() - 1, 1)
    const cursor = new Date(start.getFullYear(), start.getMonth(), start.getDate())
    while (fmtDate(cursor) <= todayStr) {
      dates.push(fmtDate(cursor))
      cursor.setDate(cursor.getDate() + 1)
    }
    const realDates = new Set(schedules.value.filter(s => (s.weekNo ?? 0) >= 1).map(s => s.trainDate))
    const skipped: string[] = []
    const done: string[] = []
    const failed: string[] = []
    for (const d of dates) {
      if (d === trainDate.value) {
        // 所选日期按当前动作模板处理（已打卡则追加一次训练）
        try {
          await backfillCheckin(r.studentId, payloadFor(d, src))
          done.push(d)
        } catch (e) { failed.push(`${d}（${e instanceof Error ? e.message : String(e)}）`) }
        continue
      }
      if (realDates.has(d)) { skipped.push(d); continue }
      const cloneTarget = schedules.value.find(s => s.trainDate === d)
      if (cloneTarget && (cloneTarget.weekNo ?? 0) >= 1) { skipped.push(d); continue }
      // 已存在的补录日课：按其自身动作重铺行会丢失用户当前填写值，故视为已有日课跳过
      if (cloneTarget) { skipped.push(d); continue }
      try {
        await backfillCheckin(r.studentId, payloadFor(d, src))
        done.push(d)
      } catch (e) { failed.push(`${d}（${e instanceof Error ? e.message : String(e)}）`) }
    }
    await reloadAfterSubmit()
    const parts = [`已补交 ${done.length} 天`]
    if (skipped.length) parts.push(`跳过 ${skipped.length} 天（已有日课：${skipped.map(d => d.slice(5)).join('、')}）`)
    if (failed.length) parts.push(`失败 ${failed.length} 天：${failed.slice(0, 3).join('；')}${failed.length > 3 ? ' 等' : ''}`)
    if (failed.length) { err.value = parts.join('；'); ok.value = '' } else { ok.value = parts.join('；') + '。出勤与阶段报告已刷新。' }
  } catch (e) { fail(e) } finally { busy.value = false }
}

async function reloadAfterSubmit() {
  const keepDate = trainDate.value
  const r = cur.value
  try {
    students.value = await coachStudents()
    if (r) {
      const fresh = students.value.find(x => String(x.relationId) === String(r.relationId))
      if (fresh) selected.value = String(fresh.relationId)
      schedules.value = await studentSchedules(r.studentId, r.relationId)
      const ex = schedules.value.find(s => s.trainDate === keepDate && (s.items?.length ?? 0) > 0)
      if (ex && (ex.weekNo ?? 0) >= 1) templateId.value = String(ex.scheduleId)
      else if (!templates.value.some(s => String(s.scheduleId) === templateId.value)) {
        const recent = templates.value[templates.value.length - 1]
        templateId.value = recent ? String(recent.scheduleId) : ''
      }
      // 日期选择保持用户当前所选（keepDate 即当前 trainDate，无需回写）
      buildRows()
    }
  } catch { /* 刷新失败不影响已成功提示 */ }
}

function newKey(): string {
  const c = (globalThis as { crypto?: { randomUUID?: () => string } }).crypto
  if (c?.randomUUID) return c.randomUUID()
  return 'bf-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
}
const fmtNum = (v: number) => (Math.round(v * 10) / 10).toLocaleString('zh-CN')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 10px; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
.card-head .card-title { margin: 0; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 14px; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; }
.chip { padding: 3px 9px; border-radius: 999px; font-size: 11.5px; border: 1px solid var(--fit-border); }
.chip.on { color: var(--fit-success); background: var(--fit-success-soft); border-color: #BBF7D0; }
.chip.off { color: var(--fit-grey); background: #F3F0E8; }
.hint { margin: 8px 0 0; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.source-fixed { display: flex; align-items: center; gap: 8px; min-height: 36px; }
.source-text { font-size: 12.5px; color: var(--fit-ink-soft); }
.bf-table { border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); overflow: hidden; }
.bf-head, .bf-row { display: grid; grid-template-columns: minmax(120px, 1fr) 44px 96px 84px 84px; align-items: center; gap: 10px; padding: 7px 12px; }
.bf-head { background: #F3F0E8; font-size: 11.5px; color: var(--fit-grey); }
.bf-row { border-top: 1px solid var(--fit-border-soft); }
.bf-name { font-size: 13px; font-weight: 600; color: var(--fit-ink); }
.bf-set { font-size: 12px; color: var(--fit-grey); }
.bf-in { height: 32px; padding: 0 8px; text-align: right; }
.actions { display: flex; flex-wrap: wrap; gap: 10px; }
</style>
