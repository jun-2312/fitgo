<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">28</span>
        <div>
          <h1>教练工作台</h1>
          <p class="ui-page-sub">名下学员逐日安排与打卡状态 · 负荷风险提示 · 训练后反馈待处理</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>

    <div class="card todo-card">
      <div class="todo-head">
        <div>
          <p class="card-title">待办中心<span v-if="todo && todo.total" class="todo-total"> · {{ todo.total }} 项</span></p>
          <p class="muted small" v-if="todo">
            按紧急度排序：疼痛反馈 → 其他反馈 → 授权到期 → 连续未打卡 → 新身体数据 · 更新于 {{ (todo.generatedAt || '').slice(11) }}
          </p>
          <p class="muted small" v-else>正在汇总待处理事项…</p>
        </div>
        <button class="btn btn-ghost btn-sm" :disabled="todoLoading" @click="loadTodo">{{ todoLoading ? '刷新中…' : '刷新待办' }}</button>
      </div>
      <p v-if="todoErr" class="ui-notice ui-notice-error mt"><span class="ui-notice-icon">!</span><span>{{ todoErr }}</span></p>
      <div v-if="todo && todo.items.length" class="todo-list">
        <article v-for="it in todo.items" :key="it.type" class="todo-item" :class="'todo-' + it.type.toLowerCase()">
          <button type="button" class="todo-main" @click="openTodo(it)">
            <span class="todo-badge">{{ it.count }}</span>
            <span class="todo-body">
              <b>{{ it.title }}</b>
              <span class="todo-desc">{{ it.desc }}</span>
            </span>
            <span class="todo-go">去处理 →</span>
          </button>
          <div v-if="it.students?.length" class="todo-chips">
            <button
              v-for="s in it.students.slice(0, 6)"
              :key="s.relationId + (s.feedbackId || s.grantType || s.lastDate || '')"
              type="button"
              class="todo-chip"
              @click="openTodoStudent(it, s)"
            >{{ s.studentName }}<template v-if="s.painParts"> · {{ s.painParts }}</template><template v-if="s.exerciseName"> · {{ s.exerciseName }}</template><template v-if="s.days != null"> · {{ s.days }} 天未打卡</template><template v-if="s.grantLabel"> · {{ s.grantLabel }} {{ s.daysLeft }} 天后到期</template><template v-if="s.summary"> · {{ s.summary }}</template></button>
            <span v-if="it.students.length > 6" class="muted small">等 {{ it.students.length }} 项</span>
          </div>
        </article>
      </div>
      <p v-else-if="todo && !todoErr" class="muted todo-empty">当前没有待处理事项：反馈已清空、学员都在正常打卡、授权也未临近到期。</p>
    </div>

    <div class="card">
      <div class="wb-toolbar">
        <div class="week-nav">
          <button class="btn btn-ghost btn-sm" @click="shiftWeek(-1)">← 上一周</button>
          <button class="btn btn-ghost btn-sm" @click="thisWeek">本周</button>
          <button class="btn btn-ghost btn-sm" @click="shiftWeek(1)">下一周 →</button>
          <span class="week-range">{{ rangeText }}</span>
        </div>
        <button class="btn btn-sm" :disabled="loading" @click="loadWorkbench">{{ loading ? '加载中…' : '刷新' }}</button>
      </div>
      <p v-if="wbErr" class="ui-notice ui-notice-error mt"><span class="ui-notice-icon">!</span><span>{{ wbErr }}</span></p>

      <div class="tbl-wrap mt">
        <table class="tbl wb-tbl">
          <thead>
            <tr>
              <th class="col-stu">学员</th>
              <th v-for="d in columns" :key="d" class="col-day">{{ weekdayOf(d) }}<span>{{ d.slice(5) }}</span></th>
              <th class="col-sum">执行</th>
              <th class="col-load">负荷与恢复</th>
            </tr>
          </thead>
          <tbody>
            <template v-for="s in students" :key="s.relationId">
              <tr :id="'stu-' + s.relationId" :class="{ 'row-flash': flashId === s.relationId }">
                <td class="col-stu">
                  <b>{{ s.studentName || '学员' }}</b>
                  <span class="muted small">{{ relationLabel(s.relationStatus) }}</span>
                  <button type="button" class="stu-metric-link" :class="{ on: expandedStudent === s.relationId }" @click="toggleStudentMetrics(s.relationId)">
                    身体数据 {{ expandedStudent === s.relationId ? '▴' : '▾' }}
                  </button>
                  <router-link
                    class="stu-archive-link"
                    :to="{ path: '/coach/students/' + s.studentId + '/archive', query: { relationId: s.relationId } }"
                  >档案与成绩 →</router-link>
                </td>
                <td v-for="d in columns" :key="d + s.relationId" class="col-day">
                  <span
                    class="day-cell"
                    :class="'st-' + (findDay(s, d)?.status || 'REST').toLowerCase()"
                    :title="cellTitle(findDay(s, d))"
                  >{{ shortStatus(findDay(s, d)?.status || 'REST') }}</span>
                </td>
                <td class="col-sum">
                  <template v-if="s.trainDays > 0">
                    <b>{{ s.doneDays }}</b> / {{ s.trainDays }} 天
                    <span v-if="s.missedDays > 0" class="miss-txt">缺 {{ s.missedDays }}</span>
                  </template>
                  <span v-else class="muted small">本周暂无安排</span>
                </td>
                <td class="col-load">
                  <template v-if="s.loadRisk">
                    <span class="risk-pill" :class="'risk-' + s.loadRisk.toLowerCase()">{{ riskLabel(s.loadRisk) }}</span>
                    <span v-if="s.loadRisk === 'COLLECTING'" class="muted small ratio-txt">数据积累中（未满 28 天）</span>
                    <span v-if="s.loadRatio != null" class="muted small ratio-txt">负荷比 {{ s.loadRatio }}</span>
                    <p class="load-advice">{{ s.loadAdvice }}</p>
                  </template>
                  <span v-else class="muted small">暂无训练记录</span>
                </td>
              </tr>
              <tr v-if="expandedStudent === s.relationId" class="metric-row">
                <td colspan="10">
                  <div class="metric-panel">
                    <p v-if="metricLoading[s.relationId]" class="muted small">正在读取该学员的身体数据…</p>
                    <template v-else-if="metricView">
                      <p v-if="!metricView.granted" class="metric-unauth">
                        {{ metricView.message || '学员未授权身体数据' }}
                      </p>
                      <template v-else-if="(metricView.metrics || []).length">
                        <div class="metric-top">
                          <b>最新身体数据</b>
                          <span class="muted small">{{ latestMetric?.recordDate }}</span>
                          <span v-if="latestMetric?.weightKg != null" class="metric-chip">体重 {{ latestMetric.weightKg }} kg</span>
                          <span v-if="latestMetric?.bodyFatPct != null" class="metric-chip">体脂 {{ latestMetric.bodyFatPct }}%</span>
                          <span v-if="latestMetric?.waistCm != null" class="metric-chip">腰围 {{ latestMetric.waistCm }} cm</span>
                          <span v-if="latestMetric?.chestCm != null" class="metric-chip">胸围 {{ latestMetric.chestCm }} cm</span>
                          <span v-if="latestMetric?.hipCm != null" class="metric-chip">臀围 {{ latestMetric.hipCm }} cm</span>
                          <span v-if="latestMetric?.armCm != null" class="metric-chip">上臂围 {{ latestMetric.armCm }} cm</span>
                          <span v-if="latestMetric?.thighCm != null" class="metric-chip">大腿围 {{ latestMetric.thighCm }} cm</span>
                          <span v-if="latestMetric?.note" class="muted small">备注：{{ latestMetric.note }}</span>
                        </div>
                        <div class="metric-chart-wrap">
                          <div class="metric-tabs">
                            <button v-for="m in METRIC_TABS" :key="m.key" type="button" class="mtab" :class="{ on: metricTab === m.key }" @click="metricTab = m.key">{{ m.label }}</button>
                          </div>
                          <template v-if="metricSeries.length >= 2">
                            <svg class="metric-svg" viewBox="0 0 560 140" role="img" :aria-label="activeMetricLabel + '趋势图'">
                              <line v-for="g in 3" :key="g" x1="40" :y1="g * 40" x2="548" :y2="g * 40" class="grid-line" />
                              <polyline :points="metricPolyline" class="trend-line" fill="none" />
                              <circle v-for="(p, i) in metricPoints" :key="i" :cx="p.x" :cy="p.y" r="3" class="trend-dot" />
                              <text x="34" :y="mTopY + 4" text-anchor="end" class="axis-txt">{{ metricMax }}</text>
                              <text x="34" :y="mBottomY + 4" text-anchor="end" class="axis-txt">{{ metricMin }}</text>
                            </svg>
                            <p class="muted small metric-summary">
                              共 {{ metricSeries.length }} 条记录 · {{ metricSeries[0].date }} ~ {{ metricSeries[metricSeries.length - 1].date }}
                              · 最近 {{ metricSeries[metricSeries.length - 1].val }} {{ activeMetricUnit }} · 较首次 {{ metricDeltaText }}
                            </p>
                          </template>
                          <p v-else class="muted small">该指标至少需要 2 条记录才能画出趋势。</p>
                        </div>
                      </template>
                      <p v-else class="muted small">学员暂未记录身体数据（体重 / 体脂 / 围度）。可提醒学员在「身体数据与档案」中记录。</p>
                    </template>
                    <p v-else class="muted small">暂时无法读取身体数据，请稍后重试。</p>
                  </div>
                </td>
              </tr>
            </template>
          </tbody>
        </table>
        <p v-if="!students.length && !loading" class="muted">名下还没有服务中的学员；绑定申请通过后会出现在这里。</p>
      </div>
      <p class="muted small legend">
        <span class="day-cell st-done">完成</span> 达标 · <span class="day-cell st-partial">部分</span> 未练完 ·
        <span class="day-cell st-missed">缺勤</span> 计划未打卡 · <span class="day-cell st-pending">待打卡</span> 今天 ·
        <span class="day-cell st-planned">计划</span> 未来安排 · <span class="day-cell st-extra">加练</span> 计划外加练 ·
        <span class="day-cell st-rest">休</span> 休息
      </p>
    </div>

    <div id="coach-feedback" class="card">
      <div class="fb-head">
        <div>
          <p class="card-title">训练后反馈</p>
          <p class="muted">学员上报的疲劳、酸痛与疼痛信息；带疼痛部位的反馈标红为高危，请优先处理。处理后学员端可在档案中留存回复。</p>
        </div>
        <div class="fb-tabs">
          <button class="mtab" :class="{ on: fbStatus === 'PENDING' }" @click="switchFb('PENDING')">待处理（{{ counts.pending }}）</button>
          <button class="mtab" :class="{ on: fbStatus === 'HANDLED' }" @click="switchFb('HANDLED')">已处理（{{ counts.handled }}）</button>
        </div>
      </div>
      <p v-if="fbMsg" class="hint-msg">{{ fbMsg }}</p>
      <p v-if="fbErr" class="ui-notice ui-notice-error mt"><span class="ui-notice-icon">!</span><span>{{ fbErr }}</span></p>

      <div v-if="feedbacks.length" class="fb-list">
        <article v-for="f in feedbacks" :key="f.feedbackId" class="fb-item" :class="{ handled: f.status === 'HANDLED', 'fb-high': f.highRisk || !!f.painParts }">
          <div class="fb-top">
            <b>{{ f.studentName || '学员' }}</b>
            <span v-if="f.highRisk || f.painParts" class="high-tag">高危 · 疼痛反馈</span>
            <span class="muted small">{{ f.createdAt }}</span>
            <span v-if="f.painParts" class="pain-tag">疼痛：{{ f.painParts }}</span>
            <span v-if="f.exerciseName" class="ex-tag">相关动作：{{ f.exerciseName }}</span>
          </div>
          <p v-if="f.highRisk || f.painParts" class="fb-safety">
            <b>安全边界：</b>请先提示学员暂停该动作、必要时咨询专业人士；回复只写训练安排建议，不做诊断或医疗建议。
          </p>
          <div class="fb-metrics">
            <span v-if="f.fatigue != null" class="metric-chip">疲劳 {{ f.fatigue }}/10</span>
            <span v-if="f.soreness != null" class="metric-chip">酸痛 {{ f.soreness }}/10</span>
            <span v-if="f.note" class="fb-note">{{ f.note }}</span>
          </div>
          <template v-if="f.status === 'PENDING'">
            <textarea
              class="input fb-reply"
              rows="2"
              maxlength="500"
              :placeholder="f.painParts ? '如：先暂停该动作，必要时咨询专业人士；本周改为不痛的动作，先降低强度' : '给学员的处理建议（选填，如：降低下肢强度，明天改为拉伸恢复）'"
              v-model="replyDraft[f.feedbackId]"
            ></textarea>
            <div class="fb-actions">
              <button class="btn btn-sm" :disabled="handlingId === f.feedbackId" @click="handleFb(f)">
                {{ handlingId === f.feedbackId ? '处理中…' : '标记已处理' }}
              </button>
            </div>
          </template>
          <template v-else>
            <p class="fb-reply-done"><b>回复：</b>{{ f.reply || '（未填写回复，仅标记已处理）' }}</p>
            <p class="muted small">处理时间：{{ f.handledAt || '—' }} · 已通过站内消息通知学员</p>
          </template>
          <div class="fb-quick">
            <button type="button" class="btn btn-ghost btn-sm" @click="goAdjust(f, 'load')">按减载建议调整计划 →</button>
            <button v-if="f.exerciseName" type="button" class="btn btn-ghost btn-sm" @click="goAdjust(f, 'replace')">替换「{{ f.exerciseName }}」→</button>
            <span v-else class="muted small">学员未指定相关动作，可先去计划里直接调整</span>
          </div>
        </article>
      </div>
      <p v-else-if="!fbLoading" class="muted">{{ fbStatus === 'PENDING' ? '暂无待处理的训练后反馈。' : '暂无已处理的反馈记录。' }}</p>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  coachBodyMetrics, coachTodo, coachWorkbench, type CoachBodyMetricView, type CoachTodoView, type TodoEntry, type TodoItem,
  type WorkbenchDay, type WorkbenchStudent, type WorkbenchView,
} from '@/api/review'
import {
  coachFeedbackCounts, coachHandleFeedback, coachTrainingFeedbacks, type TrainingFeedbackView,
} from '@/api/feedback'

function fmt(d: Date) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${dd}`
}
function addDays(d: Date, n: number) {
  const x = new Date(d.getFullYear(), d.getMonth(), d.getDate())
  x.setDate(x.getDate() + n)
  return x
}
function startOfWeek(d: Date) {
  const x = new Date(d.getFullYear(), d.getMonth(), d.getDate())
  const offset = (x.getDay() + 6) % 7
  return addDays(x, -offset)
}
function parseDate(s: string) {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, (m || 1) - 1, d || 1)
}
const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
function weekdayOf(s: string) { return WEEKDAYS[parseDate(s).getDay()] }

const anchor = ref(startOfWeek(new Date()))
const view = ref<WorkbenchView | null>(null)
const loading = ref(false)
const wbErr = ref('')
const students = computed<WorkbenchStudent[]>(() => view.value?.students || [])

const columns = computed(() => {
  const base = view.value ? parseDate(view.value.from) : anchor.value
  return Array.from({ length: 7 }, (_, i) => fmt(addDays(base, i)))
})
const rangeText = computed(() => {
  if (view.value) return `${view.value.from} ~ ${view.value.to}`
  return `${fmt(anchor.value)} ~ ${fmt(addDays(anchor.value, 6))}`
})

function findDay(s: WorkbenchStudent, date: string): WorkbenchDay | undefined {
  return s.days?.find(d => d.date === date)
}
const STATUS_SHORT: Record<string, string> = {
  DONE: '完成', PARTIAL: '部分', MISSED: '缺勤', PENDING: '待打卡', PLANNED: '计划', EXTRA: '加练', REST: '休息',
}
function shortStatus(st: string) { return STATUS_SHORT[st] || st }
function cellTitle(d?: WorkbenchDay) {
  if (!d) return '休息'
  const parts = [shortStatus(d.status), `计划 ${d.plannedSets} 组`, `完成 ${d.doneSets} 组`]
  if (d.volumeKg > 0) parts.push(`容量 ${d.volumeKg} kg`)
  return parts.join(' · ')
}
function relationLabel(st: string) {
  return ({ RS_04: '服务中', RS_05: '服务中（待确认）', RS_06: '待续约' } as Record<string, string>)[st] || st
}
function riskLabel(r: string) {
  return r === 'HIGH' ? '偏高 · 建议减载'
    : r === 'LOW' ? '偏低 · 可加量'
      : r === 'COLLECTING' ? '数据积累中' : '正常'
}

/* ---------- 待办中心：首屏汇总四类事项，按紧急度排序，点开即处理 ---------- */
const todo = ref<CoachTodoView | null>(null)
const todoLoading = ref(false)
const todoErr = ref('')
const flashId = ref('')

async function loadTodo() {
  todoLoading.value = true
  todoErr.value = ''
  try {
    todo.value = await coachTodo()
  } catch (e) {
    todoErr.value = e instanceof Error ? e.message : String(e)
  } finally {
    todoLoading.value = false
  }
}

function scrollToId(id: string) {
  nextTick(() => {
    const el = document.getElementById(id)
    if (el && typeof el.scrollIntoView === 'function') {
      el.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  })
}
function openFeedbackPanel() {
  if (fbStatus.value !== 'PENDING') switchFb('PENDING')
  scrollToId('coach-feedback')
}
function focusStudent(relationId: string, expandMetrics = false) {
  flashId.value = relationId
  window.setTimeout(() => { if (flashId.value === relationId) flashId.value = '' }, 2200)
  scrollToId('stu-' + relationId)
  if (expandMetrics && expandedStudent.value !== relationId) toggleStudentMetrics(relationId)
}
function openTodo(it: TodoItem) {
  if (it.action === 'feedback') { openFeedbackPanel(); return }
  if (it.type === 'GRANT_EXPIRING') {
    // 授权到期在身体数据展开区会显示未授权提示，直接展开对应学员
    focusStudent(it.students?.[0]?.relationId || '', true)
    return
  }
  focusStudent(it.students?.[0]?.relationId || '', it.type === 'NEW_METRIC')
}
function openTodoStudent(it: TodoItem, s: TodoEntry) {
  if (it.action === 'feedback') { openFeedbackPanel(); return }
  focusStudent(s.relationId, it.type === 'NEW_METRIC' || it.type === 'GRANT_EXPIRING')
}

/* ---------- 学员身体数据趋势（行展开，需学员「个人画像与体测数据」授权） ---------- */
const expandedStudent = ref('')
const metricLoading = reactive<Record<string, boolean>>({})
const metricCache = reactive<Record<string, CoachBodyMetricView | undefined>>({})
const metricView = computed(() => (expandedStudent.value ? metricCache[expandedStudent.value] : undefined))
const METRIC_TABS = [
  { key: 'weightKg', label: '体重', unit: 'kg' },
  { key: 'bodyFatPct', label: '体脂率', unit: '%' },
  { key: 'waistCm', label: '腰围', unit: 'cm' },
] as const
type MetricKey = typeof METRIC_TABS[number]['key']
const metricTab = ref<MetricKey>('weightKg')
const activeMetricLabel = computed(() => METRIC_TABS.find(m => m.key === metricTab.value)?.label || '')
const activeMetricUnit = computed(() => METRIC_TABS.find(m => m.key === metricTab.value)?.unit || '')
const latestMetric = computed(() => {
  const list = metricView.value?.metrics || []
  return list.length ? list[list.length - 1] : null
})
const metricSeries = computed(() => {
  const key = metricTab.value
  return (metricView.value?.metrics || [])
    .map(m => ({ date: m.recordDate, val: Number((m as unknown as Record<string, unknown>)[key]) }))
    .filter(p => Number.isFinite(p.val))
    .sort((a, b) => (a.date < b.date ? -1 : 1))
})
const metricMax = computed(() => (metricSeries.value.length ? Math.max(...metricSeries.value.map(p => p.val)) : 0))
const metricMin = computed(() => (metricSeries.value.length ? Math.min(...metricSeries.value.map(p => p.val)) : 0))
const mTopY = 18
const mBottomY = 118
const mMinX = 44
const mMaxX = 544
function mxOf(i: number) {
  return metricSeries.value.length <= 1 ? 294 : mMinX + (i * (mMaxX - mMinX)) / (metricSeries.value.length - 1)
}
function myOf(v: number) {
  const span = metricMax.value - metricMin.value
  if (span <= 0) return (mTopY + mBottomY) / 2
  return mBottomY - ((v - metricMin.value) / span) * (mBottomY - mTopY)
}
const metricPolyline = computed(() => metricSeries.value.map((p, i) => `${mxOf(i).toFixed(1)},${myOf(p.val).toFixed(1)}`).join(' '))
const metricPoints = computed(() => metricSeries.value.map((p, i) => ({ x: mxOf(i), y: myOf(p.val) })))
const metricDeltaText = computed(() => {
  if (metricSeries.value.length < 2) return ''
  const diff = metricSeries.value[metricSeries.value.length - 1].val - metricSeries.value[0].val
  const rounded = Math.round(diff * 10) / 10
  return `${rounded > 0 ? '+' : ''}${rounded} ${activeMetricUnit.value}`
})
async function toggleStudentMetrics(relationId: string) {
  if (expandedStudent.value === relationId) { expandedStudent.value = ''; return }
  expandedStudent.value = relationId
  metricLoading[relationId] = true
  try {
    metricCache[relationId] = await coachBodyMetrics(relationId)
  } catch (e) {
    delete metricCache[relationId]
    wbErr.value = e instanceof Error ? e.message : String(e)
  } finally {
    metricLoading[relationId] = false
  }
}

async function loadWorkbench() {
  loading.value = true
  wbErr.value = ''
  try {
    view.value = await coachWorkbench(fmt(anchor.value), fmt(addDays(anchor.value, 6)))
  } catch (e) {
    wbErr.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}
function shiftWeek(delta: number) {
  anchor.value = addDays(anchor.value, delta * 7)
  loadWorkbench()
}
function thisWeek() {
  anchor.value = startOfWeek(new Date())
  loadWorkbench()
}

const fbStatus = ref<'PENDING' | 'HANDLED'>('PENDING')
const feedbacks = ref<TrainingFeedbackView[]>([])
const fbLoading = ref(false)
const fbErr = ref('')
const fbMsg = ref('')
const handlingId = ref('')
const replyDraft = reactive<Record<string, string>>({})
const router = useRouter()
const counts = reactive({ pending: 0, handled: 0 })

async function loadCounts() {
  try {
    const c = await coachFeedbackCounts()
    counts.pending = Number(c.pending) || 0
    counts.handled = Number(c.handled) || 0
  } catch { /* 计数失败不打断主流程 */ }
}
/** 反馈快捷处置：带参跳到计划编制页（load=1 按减载建议；replace=<动作名> 标出待替换动作）。 */
function goAdjust(f: TrainingFeedbackView, mode: 'load' | 'replace') {
  const query: Record<string, string> = { relationId: f.relationId, from: 'feedback' }
  if (mode === 'load') query.load = '1'
  else if (f.exerciseName) query.replace = f.exerciseName
  router.push({ path: '/coach/plan/edit', query })
}

async function loadFeedbacks() {
  fbLoading.value = true
  fbErr.value = ''
  try {
    feedbacks.value = await coachTrainingFeedbacks(fbStatus.value, 50)
  } catch (e) {
    fbErr.value = e instanceof Error ? e.message : String(e)
  } finally {
    fbLoading.value = false
  }
}
function switchFb(st: 'PENDING' | 'HANDLED') {
  if (fbStatus.value === st) return
  fbStatus.value = st
  fbMsg.value = ''
  loadFeedbacks()
}
async function handleFb(f: TrainingFeedbackView) {
  handlingId.value = f.feedbackId
  fbErr.value = ''
  fbMsg.value = ''
  try {
    const reply = (replyDraft[f.feedbackId] || '').trim()
    await coachHandleFeedback(f.feedbackId, reply || undefined)
    delete replyDraft[f.feedbackId]
    fbMsg.value = `已处理 ${f.studentName || '学员'} 的反馈，回复已通过站内消息通知学员。`
    await Promise.all([loadFeedbacks(), loadCounts(), loadTodo()])
  } catch (e) {
    fbErr.value = e instanceof Error ? e.message : String(e)
  } finally {
    handlingId.value = ''
  }
}

onMounted(() => {
  loadTodo()
  loadWorkbench()
  loadFeedbacks()
  loadCounts()
})
</script>

<style scoped>
.todo-card { margin-bottom: 16px; }
.todo-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: flex-start; gap: 10px; }
.todo-total { color: #B42318; font-weight: 700; }
.todo-list { display: grid; gap: 8px; margin-top: 12px; }
.todo-item { border: 1px solid var(--fit-border-soft); border-radius: 10px; background: #FFFDF8; overflow: hidden; }
.todo-item.todo-pain_feedback { border-color: #FDA29B; background: #FFF8F7; }
.todo-item.todo-grant_expiring { border-color: #F5C36B; background: #FFFDF4; }
.todo-main { width: 100%; display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 0; background: none;
  text-align: left; cursor: pointer; font-family: inherit; }
.todo-main:hover { background: rgba(255, 90, 31, .05); }
.todo-badge { flex: none; min-width: 26px; height: 26px; padding: 0 6px; border-radius: 999px; display: inline-grid; place-items: center;
  background: var(--fit-primary); color: #fff; font-size: 12px; font-weight: 800; }
.todo-pain_feedback .todo-badge { background: #B42318; }
.todo-grant_expiring .todo-badge { background: #B54708; }
.todo-body { display: flex; flex-direction: column; gap: 2px; min-width: 0; flex: 1; }
.todo-body b { font-size: 13px; color: var(--fit-ink); }
.todo-desc { font-size: 12px; line-height: 1.55; color: var(--fit-grey); }
.todo-go { flex: none; font-size: 12px; font-weight: 700; color: var(--fit-primary-dark); white-space: nowrap; }
.todo-chips { display: flex; flex-wrap: wrap; gap: 6px; padding: 0 12px 10px 48px; }
.todo-chip { border: 1px solid var(--fit-border); background: #fff; border-radius: 999px; padding: 2px 9px; font-size: 11.5px;
  color: var(--fit-ink-soft); cursor: pointer; font-family: inherit; }
.todo-chip:hover { border-color: var(--fit-primary); color: var(--fit-primary-dark); }
.todo-empty { margin: 10px 0 0; }
.row-flash td { background: #FFF7E6 !important; transition: background .2s; }
.wb-toolbar { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px; }
.week-nav { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.week-range { font-size: 13px; font-weight: 700; color: var(--fit-ink); margin-left: 4px; }
.wb-tbl { min-width: 860px; }
.wb-tbl .col-stu { min-width: 108px; }
.wb-tbl .col-stu b { display: block; font-size: 13px; }
.wb-tbl .col-stu .muted { font-size: 11px; }
.wb-tbl .col-day { text-align: center; padding-left: 4px; padding-right: 4px; }
.wb-tbl thead .col-day { font-size: 11.5px; line-height: 1.35; white-space: nowrap; }
.wb-tbl thead .col-day span { display: block; font-weight: 400; color: var(--fit-grey-light); font-size: 10.5px; }
.wb-tbl .col-sum { min-width: 96px; font-size: 12.5px; white-space: nowrap; }
.wb-tbl .col-load { min-width: 190px; }
.day-cell {
  display: inline-flex; align-items: center; justify-content: center;
  min-width: 38px; padding: 2px 6px; border-radius: 6px;
  font-size: 11px; font-weight: 700; line-height: 1.5; white-space: nowrap;
}
.st-done { background: #ECFDF3; color: #027A48; }
.st-partial { background: #E0F2FE; color: #075985; }
.st-missed { background: #FEE4E2; color: #B42318; }
.st-pending { background: #FFF7E6; color: #B54708; }
.st-planned { background: #F2F4F7; color: #475467; }
.st-extra { background: #F4F3FF; color: #5925DC; }
.st-rest { background: transparent; color: var(--fit-grey-light); font-weight: 400; }
.miss-txt { display: block; color: #B42318; font-size: 11.5px; }
.risk-pill { font-size: 11.5px; font-weight: 700; border-radius: 999px; padding: 2px 9px; white-space: nowrap; }
.risk-high { background: #FEE4E2; color: #B42318; }
.risk-low { background: #FEF3C7; color: #92400E; }
.risk-ok { background: #ECFDF3; color: #027A48; }
.risk-collecting { background: #EEF4FF; color: #1D4ED8; }
.ratio-txt { margin-left: 4px; }
.load-advice { margin: 5px 0 0; font-size: 12px; line-height: 1.55; color: var(--fit-ink-soft); }
.legend { margin-top: 10px; line-height: 2; }
.legend .day-cell { min-width: 0; margin: 0 2px; }
.fb-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: flex-start; gap: 10px; }
.fb-tabs { display: flex; gap: 6px; }
.mtab {
  border: 1px solid var(--fit-border-soft); background: #fff; color: var(--fit-ink-soft);
  border-radius: 999px; padding: 4px 14px; font-size: 12.5px; cursor: pointer;
}
.mtab.on { background: var(--fit-primary); border-color: var(--fit-primary); color: #fff; font-weight: 700; }
.fb-list { display: grid; gap: 10px; margin-top: 12px; }
.fb-item { border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); padding: 12px 14px; background: #FFFDF8; }
.fb-item.handled { background: #FAFAFA; }
.fb-item.fb-high { border-color: #FDA29B; border-left: 4px solid #D92D20; background: #FFF8F7; }
.fb-item.fb-high.handled { background: #FFF8F7; }
.high-tag { background: #B42318; color: #fff; font-size: 11.5px; font-weight: 700; padding: 2px 9px; border-radius: 999px; }
.fb-safety { margin: 8px 0 0; padding: 8px 10px; border-radius: 8px; background: #FEF3F2; border: 1px dashed #FDA29B;
  font-size: 12px; line-height: 1.6; color: #912018; }
.fb-top { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.fb-top b { font-size: 13.5px; }
.pain-tag { background: #FEE4E2; color: #B42318; font-size: 11.5px; font-weight: 700; padding: 2px 9px; border-radius: 999px; }
.fb-metrics { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-top: 8px; }
.metric-chip { background: #FFF7E6; color: #92400E; font-size: 12px; padding: 2px 9px; border-radius: 999px; font-weight: 600; }
.fb-note { font-size: 13px; line-height: 1.65; color: var(--fit-ink); }
.fb-reply { width: 100%; margin-top: 10px; resize: vertical; font-size: 13px; }
.fb-actions { display: flex; justify-content: flex-end; margin-top: 8px; }
.fb-reply-done { margin: 10px 0 4px; font-size: 13px; line-height: 1.65; color: var(--fit-ink); }
.ex-tag { background: #E0F2FE; color: #075985; font-size: 11.5px; font-weight: 700; padding: 2px 9px; border-radius: 999px; }
.fb-quick { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-top: 10px; padding-top: 10px; border-top: 1px dashed var(--fit-border-soft); }
.stu-metric-link {
  display: block; margin-top: 4px; padding: 0; border: 0; background: none; cursor: pointer;
  font-size: 11.5px; font-weight: 600; color: var(--fit-primary-dark); font-family: inherit;
}
.stu-metric-link:hover, .stu-metric-link.on { text-decoration: underline; }
.stu-archive-link { margin-left: 8px; font-size: 11.5px; font-weight: 600; color: var(--fit-primary); text-decoration: none; white-space: nowrap; }
.stu-archive-link:hover { text-decoration: underline; }
.metric-row td { background: #FAF8F3; padding: 10px 12px 14px; border-bottom: 1px solid var(--fit-border-soft); }
.metric-panel { display: grid; gap: 8px; }
.metric-top { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.metric-top b { font-size: 12.5px; color: var(--fit-ink); }
.metric-chip { background: #FFF7E6; color: #92400E; font-size: 11.5px; padding: 2px 9px; border-radius: 999px; font-weight: 600; }
.metric-unauth { margin: 0; font-size: 12.5px; color: #B42318; background: #FEF3F2; border: 1px solid #FDA29B; border-radius: 8px; padding: 8px 10px; }
.metric-chart-wrap { max-width: 620px; }
.metric-tabs { display: flex; gap: 6px; margin-bottom: 4px; }
.metric-tabs .mtab { padding: 3px 12px; font-size: 11.5px; }
.metric-svg { width: 100%; height: auto; display: block; }
.metric-svg .grid-line { stroke: #E7E1D4; stroke-width: 1; }
.metric-svg .trend-line { stroke: #FF5A1F; stroke-width: 2.2; stroke-linecap: round; stroke-linejoin: round; }
.metric-svg .trend-dot { fill: #fff; stroke: #FF5A1F; stroke-width: 1.8; }
.metric-svg .axis-txt { font-size: 10.5px; fill: #8A8F98; }
.metric-summary { margin: 2px 0 0; }
</style>
