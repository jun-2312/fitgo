<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">09</span>
        <div>
          <h1>今日任务／日课表</h1>
          <p class="ui-page-sub">FR-08 · API-16、17</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">日课按周展开，缺卡可顺延</p>
    <div class="card"><p class="card-title">今日日课</p>
      <div v-if="isRestDay" class="rest-inline">
        <span class="rest-icon">🌿</span>
        <div>
          <strong>今天是恢复日，不安排训练</strong>
          <span>第 {{ nextWeekNo || 1 }} 周计划里今天休息。可做低强度活动（散步、拉伸，RPE 2～3）、保证睡眠与补水；下次训练 {{ nextTrainDate || '待教练安排' }}。</span>
        </div>
      </div>
      <div v-else-if="isOutOfWindow" class="ui-empty-inline">
        <div class="ui-empty-icon">📅</div>
        <div><strong>今天不在当前计划周期内</strong><span>计划周期 {{ planStartDate || '—' }} 至 {{ planEndDate || '—' }}，开始训练后会自动显示当天动作。</span></div>
      </div>
      <div v-else-if="!schedule" class="ui-empty-inline">
        <div class="ui-empty-icon">📅</div>
        <div><strong>今日无已派发日课</strong><span>需教练先编制并派发计划，派发后这里会自动显示。</span></div>
      </div>
      <div v-else>
        <div class="schedule-strip">
          <span class="tag">第 {{ schedule.weekNo }} 周 · 第 {{ schedule.dayNo }} 天</span>
          <span class="muted">{{ schedule.trainDate }}</span>
          <span class="tag tag-warn">{{ label(ScheduleStatusLabel, schedule.scheduleStatus) }}</span>
          <span v-if="streak > 0" class="tag tag-streak" title="连续打卡天数（暂停期不计断签）">连续打卡 {{ streak }} 天</span>
        </div>
        <p class="muted">提醒时间 {{ schedule.reminderAt || '未设置' }} · 已顺延 {{ schedule.postponeCnt }} 次</p>
        <p class="muted" v-if="receivedAt">你已确认接收这份计划（{{ receivedAt }}）。确认一次覆盖整个周期，后续训练日不用再点。</p>
        <div class="row mt"><button class="btn" v-if="canAck" :disabled="busy" @click="ack">{{ busy ? '确认中…' : '确认接收计划' }}</button>
          <span class="tag" v-else>已确认接收</span>
          <button class="btn btn-ghost" @click="goCheckin">去打卡（自动带入日课）</button></div>
      </div></div>
    <div class="card"><p class="card-title">计划动作 <span class="muted" v-if="items.length">（{{ items.length }} 项）</span></p>
      <div v-if="!items.length" class="ui-empty-inline">
        <div class="ui-empty-icon">🏋️</div>
        <div><strong>暂无动作明细</strong><span>教练编制计划并添加训练动作后显示。</span></div>
      </div>
      <div v-else class="ui-item-list">
        <div v-for="(it, i) in items" :key="i" class="ui-item">
          <span class="ui-item-title">{{ i + 1 }}. {{ it.exerciseName || '训练动作' }}</span>
          <span class="ui-item-meta"><b>{{ it.sets }}</b> 组</span>
          <span class="ui-item-meta"><b>{{ it.reps }}</b> 次</span>
          <span class="ui-item-meta">强度 <b>{{ it.intensityPct }}%</b></span>
          <span class="ui-item-meta">间歇 <b>{{ it.restSec }}s</b></span>
          <span class="ui-item-meta" v-if="it.muscleGroup">{{ it.muscleGroup }}</span>
          <router-link v-if="it.exerciseName" class="item-lib-link" :to="{ path: '/student/exercises', query: { keyword: it.exerciseName } }">动作教学 / 要点 →</router-link>
        </div>
      </div></div>
    <div class="card">
      <p class="card-title">申请调休 <span class="muted">（训练日 ↔ 休息日，教练审批后生效）</span></p>
      <p class="hint">今天／明天是训练日想请假、是休息日想加练，都可以发起调休，把日课从一天挪到另一天（休息日 ↔ 训练日）。教练审批通过后日课与动作自动跟着移动，计划版本不变；当天调整需在当天由教练审批。</p>
      <div v-if="calError" class="adjust-warn">调休日历暂不可用：{{ calError }}。请确认已绑定教练并有已派发、服务中的训练计划。</div>
      <div class="week-strip" v-if="upcoming.length">
        <div v-for="d in upcoming" :key="d.date" class="week-cell"
             :class="{ train: d.train, chosen: d.date === fromDate || d.date === toDate, today: d.isToday }">
          <span class="week-day">{{ d.isToday ? '今天' : d.isTomorrow ? '明天' : d.label }}</span>
          <span class="week-date">{{ d.date.slice(5) }}</span>
          <span class="week-flag">{{ d.flag }}</span>
        </div>
      </div>
      <div class="row quick-row">
        <button class="btn btn-ghost" :disabled="busy" @click="quickLeave">今天临时请假</button>
        <button class="btn btn-ghost" :disabled="busy" @click="quickTrainToday">今天想加练</button>
        <button class="btn btn-ghost" :disabled="busy" @click="quickRest">明天想休息</button>
        <button class="btn btn-ghost" :disabled="busy" @click="quickTrain">明天想加练</button>
      </div>
      <div class="adjust-form">
        <div class="field"><label>原训练日（想调走的日期，可含今天）</label>
          <input v-model="fromDate" type="date" class="input" :min="today" />
        </div>
        <div class="field"><label>目标训练日（可含今天）</label>
          <input v-model="toDate" type="date" class="input" :min="today" />
        </div>
        <div class="field field-wide"><label>调休原因（选填）</label>
          <input v-model="reason" class="input" placeholder="例如：今天临时有事／明天有考试，想换到后天练" maxlength="200" />
        </div>
      </div>
      <div class="row mt">
        <button class="btn" :disabled="busy || !fromDate || !toDate || !!calError" @click="submitAdjust">
          {{ busy ? '提交中…' : '提交调休申请' }}
        </button>
        <span class="muted" v-if="cal.planStart">计划周期 {{ cal.planStart }} 至 {{ cal.planEnd }}</span>
      </div>
      <div v-if="mine.length" class="adjust-list mt">
        <p class="card-title">我的调休记录</p>
        <div v-for="a in mine" :key="a.adjustId" class="adjust-row">
          <span class="adjust-range">{{ a.fromDate }} → {{ a.toDate }}</span>
          <span class="tag" :class="statusClass(a.status)">{{ statusText(a) }}</span>
          <span class="muted" v-if="a.reason">{{ a.reason }}</span>
          <button v-if="a.status === 'PENDING'" class="btn btn-ghost btn-sm" :disabled="busy" @click="cancelAdjust(a.adjustId)">撤回</button>
        </div>
      </div>
    </div>
    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<style scoped>
.rest-inline { display: flex; gap: 12px; align-items: flex-start; padding: 14px 16px; border: 1px solid #B7E4D4;
  background: #F4FBF8; border-radius: 10px; }
.rest-inline .rest-icon { font-size: 22px; }
.rest-inline strong { display: block; color: #0F6B4F; font-size: 14px; margin-bottom: 4px; }
.rest-inline span { display: block; color: var(--fit-grey); font-size: 12px; line-height: 1.7; }
.hint { margin: 6px 0 12px; font-size: 12px; line-height: 1.7; color: var(--fit-grey); }
.adjust-warn { margin: 8px 0 12px; padding: 10px 12px; border: 1px solid #F2D2A9; background: #FFF8EE;
  border-radius: 8px; font-size: 12px; line-height: 1.6; color: #9A5B00; }
.week-strip { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 6px; margin: 10px 0 12px; }
.week-cell { border: 1px solid var(--fit-border); border-radius: 10px; padding: 8px 4px; text-align: center; background: #FAF8F2; transition: background .15s, border-color .15s; }
.week-cell.train { background: var(--fit-primary-soft); border-color: #FFD2BF; }
.week-cell.chosen { outline: 2px solid var(--fit-primary); outline-offset: 1px; }
.week-cell.today { background: var(--fit-dark); border-color: var(--fit-dark); outline: none; }
.week-day, .week-date, .week-flag { display: block; font-size: 11px; }
.week-day { color: var(--fit-grey); font-weight: 600; }
.week-date { font-weight: 900; margin: 2px 0; font-size: 14px; letter-spacing: -.3px; font-variant-numeric: tabular-nums; }
.week-flag { color: var(--fit-primary-dark); font-weight: 800; font-size: 10.5px; }
.week-cell.today .week-day { color: #9AA08F; }
.week-cell.today .week-date, .week-cell.today .week-flag { color: var(--fit-lime); }
.week-cell.train .week-flag { color: var(--fit-primary); }
.week-cell.today .week-flag { color: var(--fit-lime); }
.quick-row { gap: 8px; margin-bottom: 10px; }
.adjust-form { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.adjust-form .field-wide { grid-column: 1 / -1; }
.adjust-form .field label { display: block; font-size: 12px; color: var(--fit-grey); margin-bottom: 5px; }
.adjust-form .input { width: 100%; box-sizing: border-box; }
.adjust-list { border-top: 1px solid var(--fit-border-soft); padding-top: 12px; }
.adjust-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; padding: 8px 0; border-bottom: 1px dashed var(--fit-border-soft); font-size: 12px; }
.adjust-range { font-weight: 600; }
.btn-sm { padding: 4px 10px; font-size: 12px; }
.item-lib-link { margin-left: 6px; font-size: 12px; font-weight: 600; color: var(--fit-primary); text-decoration: none; }
.item-lib-link:hover { text-decoration: underline; }
.tag-streak { background: #FFF4E5; color: #B54708; border-color: #F5C36B; }
</style>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { api16, api17 } from '@/api/plan'
import { api20 } from '@/api/checkin'
import { apiAdjustApply, apiAdjustCalendar, apiAdjustCancel, apiAdjustMine, type AdjustCalendar, type AdjustView } from '@/api/adjust'
import type { ScheduleView } from '@/types/dto'
import { label, ScheduleStatusLabel } from '@/types/enums'
interface PlanExerciseItem {
  exerciseName?: string; muscleGroup?: string; sets?: number
  reps?: number; intensityPct?: number; restSec?: number
}
const router = useRouter()
const schedule = ref<ScheduleView | null>(null)
const items = ref<PlanExerciseItem[]>([])
const receivedAt = ref('')
const busy = ref(false)
const dayType = ref('')
const planStartDate = ref('')
const planEndDate = ref('')
const nextTrainDate = ref('')
const nextWeekNo = ref<number | undefined>(undefined)
const streak = ref(0)
async function loadStreak() {
  try { streak.value = (await api20(1)).latest?.streakDays ?? 0 } catch { /* 忽略 */ }
}
const isRestDay = computed(() => dayType.value === 'REST')
const isOutOfWindow = computed(() => dayType.value === 'OUT_OF_WINDOW')
/** 只有「待确认」才需要点确认；已确认／已完成不再显示按钮，避免重复动作。 */
const canAck = computed(() => !!schedule.value && schedule.value.scheduleStatus === 'PENDING')
async function load() {
  try {
    const r = await api16()
    schedule.value = r.schedule; items.value = r.items as PlanExerciseItem[]
    receivedAt.value = (r.planReceivedAt || '').replace('T', ' ').slice(0, 16)
    dayType.value = r.dayType || ''
    planStartDate.value = r.planStartDate || ''
    planEndDate.value = r.planEndDate || ''
    nextTrainDate.value = r.nextTrainDate || ''
    nextWeekNo.value = r.nextWeekNo
  } catch (e) { fail(e) }
}
async function ack() {
  if (!schedule.value) return
  busy.value = true
  try {
    await api17(schedule.value.scheduleId)
    done('已确认接收，整份计划的日课都已就绪，可以去打卡了')
    await load()
  } catch (e) { fail(e) } finally { busy.value = false }
}
function goCheckin() {
  if (!schedule.value) return
  router.push({ path: '/student/checkin', query: { scheduleId: String(schedule.value.scheduleId) } })
}
const cal = ref<AdjustCalendar>({ planStart: '', planEnd: '', days: [] })
const mine = ref<AdjustView[]>([])
const fromDate = ref('')
const toDate = ref('')
const reason = ref('')

function fmt(d: Date): string {
  const y = d.getFullYear(), m = String(d.getMonth() + 1).padStart(2, '0'), day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}
function shift(base: string, n: number): string {
  const [y, m, d] = base.split('-').map(Number)
  return fmt(new Date(y, m - 1, d + n))
}
const today = computed(() => fmt(new Date()))
const tomorrow = computed(() => shift(today.value, 1))
const calError = ref('')
const trainDates = computed(() => new Map(cal.value.days.map(d => [d.date, d])))
const movableOn = (d: string) => {
  const row = trainDates.value.get(d)
  return !!row && row.status !== 'DONE' && row.status !== 'CANCELLED'
}
const inPlan = (d: string) => !!cal.value.planStart && d >= cal.value.planStart && d <= cal.value.planEnd
const upcoming = computed(() => Array.from({ length: 7 }, (_, i) => {
  const date = shift(today.value, i)
  const row = trainDates.value.get(date)
  const labelDay = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][new Date(date + 'T00:00:00').getDay()]
  return {
    date, label: labelDay, isToday: i === 0, isTomorrow: i === 1,
    train: movableOn(date),
    flag: !row ? '休息' : row.status === 'DONE' ? '已练' : '训练',
    status: row?.status || ''
  }
}))

async function loadAdjust() {
  try {
    const [c, list] = await Promise.all([apiAdjustCalendar(), apiAdjustMine()])
    cal.value = c
    mine.value = list
    calError.value = ''
    if (!fromDate.value) fromDate.value = movableOn(today.value) ? today.value : tomorrow.value
    if (!toDate.value) toDate.value = shift(today.value, 2)
  } catch (e) {
    calError.value = e instanceof Error ? e.message : String(e)
  }
}
function nextRestAfter(start: string): string {
  for (let i = 1; i <= 60; i++) {
    const d = shift(start, i)
    if (inPlan(d) && !trainDates.value.has(d)) return d
  }
  return ''
}
function nextTrainAfter(start: string): string {
  for (let i = 1; i <= 60; i++) {
    const d = shift(start, i)
    const row = trainDates.value.get(d)
    if (row && row.status !== 'DONE' && row.status !== 'CANCELLED') return d
  }
  return ''
}
function quickLeave() {
  if (!movableOn(today.value)) { fail('今天本来就是休息日或已完成打卡，不用请假；想把今天改成训练日请点「今天想加练」'); return }
  const target = nextRestAfter(today.value) || nextTrainAfter(today.value)
  if (!target) { fail('当前计划周期内没有更晚的日期可承接这节课，请联系教练调整计划'); return }
  fromDate.value = today.value; toDate.value = target; reason.value = ''
  done(`已选好：把今天（${fromDate.value}）的训练调到 ${target}，请在打卡前提交给教练审批`)
}
function quickTrainToday() {
  if (movableOn(today.value)) { fail('今天已有待执行的训练日课；想请假请点「今天临时请假」'); return }
  const source = nextTrainAfter(today.value)
  if (!source) { fail('后面没有可调的训练日课，请联系教练调整计划'); return }
  fromDate.value = source; toDate.value = today.value; reason.value = ''
  done(`已选好：把 ${source} 的训练提前到今天，今天由休息日改为训练日，待教练审批后生效`)
}
function quickRest() {
  if (!movableOn(tomorrow.value)) { fail('明天本来就是休息日，不用请假；想把明天改成训练日请点「明天想加练」'); return }
  const target = nextRestAfter(tomorrow.value)
  if (!target) { fail('当前计划周期内没有更晚的休息日可换，请联系教练调整计划'); return }
  fromDate.value = tomorrow.value; toDate.value = target; reason.value = ''
  done(`已选好：把 ${fromDate.value} 的训练调到 ${target}（休息日）`)
}
function quickTrain() {
  if (movableOn(tomorrow.value)) { fail('明天本来就是训练日；想休息请点「明天想休息」'); return }
  const source = nextTrainAfter(tomorrow.value)
  if (!source) { fail('后面没有可调的训练日课，请联系教练'); return }
  fromDate.value = source; toDate.value = tomorrow.value; reason.value = ''
  done(`已选好：把 ${source} 的训练提前到明天，明天由休息日改为训练日`)
}
async function submitAdjust() {
  if (!fromDate.value || !toDate.value) return
  busy.value = true
  try {
    await apiAdjustApply({ fromDate: fromDate.value, toDate: toDate.value, reason: reason.value })
    done('调休申请已提交，教练审批通过后会同步更新日课表与消息通知')
    reason.value = ''
    await loadAdjust()
  } catch (e) { fail(e) } finally { busy.value = false }
}
async function cancelAdjust(id: string) {
  busy.value = true
  try { await apiAdjustCancel(id); done('已撤回调休申请'); await loadAdjust() }
  catch (e) { fail(e) } finally { busy.value = false }
}
function statusText(a: AdjustView): string {
  return ({ PENDING: '待教练审批', APPROVED: '已通过', REJECTED: '未通过', CANCELLED: '已撤回' } as Record<string, string>)[a.status] || a.status
}
function statusClass(s: string): string {
  return s === 'APPROVED' ? 'tag-ok' : s === 'REJECTED' ? 'tag-warn' : ''
}
onMounted(() => { load(); loadAdjust(); loadStreak() })
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>
