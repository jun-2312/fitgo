<template>
  <div class="card curve-card">
    <div class="curve-head">
      <div>
        <p class="card-title">{{ title }}</p>
        <p class="muted small curve-sub">负重动作：e1RM = 重量 × (1 + 次数 ÷ 30) · Epley 公式 · 仅 1–{{ repCap }} 次且 RPE ≥ 6；自重动作按最高有效次数进步</p>
      </div>
    </div>

    <div v-if="error" class="curve-notice">
      <b>暂时看不到成绩曲线</b>
      <span>{{ error }}</span>
    </div>
    <p v-else-if="loading && !curve" class="muted curve-loading">正在计算成绩曲线…</p>

    <template v-else-if="curve && curve.exercises.length">
      <div class="ex-chips" role="tablist" aria-label="选择动作">
        <button
          v-for="e in curve.exercises"
          :key="e.exerciseName"
          type="button"
          role="tab"
          :aria-selected="e.exerciseName === activeName"
          class="ex-chip"
          :class="{ on: keyOf(e) === activeName }"
          @click="activeName = keyOf(e)"
        >{{ e.exerciseName }}{{ e.metricType === 'REPS' ? '（自重·次数）' : '' }}</button>
      </div>

      <template v-if="active && chart">
        <div class="curve-metrics">
          <div class="cm-item">
            <span>{{ isReps ? '最佳有效次数' : '最佳估算 1RM' }}</span>
            <b>{{ fmt1(active.best.metricValue) }}<i>{{ unit }}</i></b>
            <em>{{ isReps ? `${active.best.statDate.slice(5)} · 自重最高次数` : `${active.best.statDate.slice(5)} · ${fmt1(active.best.weightKg)} kg × ${active.best.reps}` }}</em>
          </div>
          <div class="cm-item">
            <span>较首次提升</span>
            <b>{{ delta.pct }}</b>
            <em>{{ delta.note }}</em>
          </div>
          <div class="cm-item">
            <span>有效记录</span>
            <b>{{ active.sessions }}<i>次</i></b>
            <em>近 {{ curve.windowDays }} 天 · 每日取最佳组</em>
          </div>
        </div>

        <svg class="curve-svg" viewBox="0 0 680 210" role="img"
             :aria-label="`${active.exerciseName}${isReps ? '最高有效次数' : '估算 1RM'} 趋势图，共 ${active.sessions} 次记录，最佳 ${fmt1(active.best.metricValue)} ${unit}（${active.best.statDate}）`">
          <title>{{ active.exerciseName }} {{ isReps ? '最高有效次数' : '估算 1RM' }} 趋势</title>
          <desc>按日期展示每次训练当日最佳表现，橙色虚线标出历史最佳成绩。</desc>
          <line v-for="(g, i) in chart.grid" :key="'g' + i" x1="52" :y1="g.y" x2="666" :y2="g.y" class="c-grid" />
          <text v-for="(g, i) in chart.grid" :key="'gt' + i" x="44" :y="g.y + 4" text-anchor="end" class="c-axis">{{ g.label }}</text>
          <line x1="52" :y1="chart.bestY" x2="666" :y2="chart.bestY" class="c-best-line" />
          <text x="664" :y="chart.bestLabelY" text-anchor="end" class="c-best-label">最佳 {{ fmt1(active.best.metricValue) }} {{ unit }} · {{ active.best.statDate.slice(5) }}</text>
          <polygon :points="chart.area" class="c-area" />
          <polyline :points="chart.line" class="c-line" fill="none" />
          <template v-for="(p, i) in chart.points" :key="i">
            <template v-if="p.isBest">
              <circle :cx="p.x" :cy="p.y" r="6" class="c-dot-best">
                <title>{{ p.date }} · {{ fmt1(p.value) }} {{ unit }}（最佳）</title>
              </circle>
              <circle :cx="p.x" :cy="p.y" r="2.2" class="c-dot-best-in" />
            </template>
            <circle v-else :cx="p.x" :cy="p.y" r="3.5" class="c-dot">
              <title>{{ p.date }} · {{ fmt1(p.value) }} {{ unit }}</title>
            </circle>
          </template>
          <text v-for="(l, i) in chart.xLabels" :key="'x' + i" :x="l.x" y="200" text-anchor="middle" class="c-axis">{{ l.text }}</text>
        </svg>

        <div class="curve-last">
          <span>最近一次 {{ active.latest.statDate }} · {{ isReps ? `最高有效 ${active.latest.reps} 次` : `${fmt1(active.latest.weightKg)} kg × ${active.latest.reps} → 估算 ${fmt1(active.latest.metricValue)} kg` }}</span>
          <span v-if="coachView" class="muted small">仅作趋势参考，不替代对动作质量与恢复状态的判断</span>
        </div>
      </template>
    </template>

    <p v-else class="muted curve-empty">
      还没有可用于绘制进步曲线的记录。完成负重正式组打卡（1–{{ repCap }} 次、RPE ≥ 6）或自重动作有效组打卡（RPE ≥ 6）后，这里会按动作画出趋势并标出最佳成绩。
    </p>
    <p class="field-hint curve-foot">
      口径：负重动作按组计算 e1RM 后取当日最佳（超过 {{ repCap }} 次与 RPE &lt; 6 的热身组不纳入）；自重动作（weight = 0）按当日最高有效次数衡量进步；曲线仅用于趋势对比，不作为极限重量测试建议。
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { ExerciseCurveView } from '@/api/progress'

const props = defineProps<{
  curve: ExerciseCurveView | null
  loading?: boolean
  error?: string
  title?: string
  initialExercise?: string
  coachView?: boolean
}>()

const activeName = ref('')
function keyOf(e: { exerciseName: string; metricType?: string }): string {
  return `${e.exerciseName}|${e.metricType || 'E1RM'}`
}
function valOf(p: { metricValue?: number; e1rmKg?: number | null }): number {
  return Number(p.metricValue ?? p.e1rmKg ?? 0)
}
function unitOf(e: { metricType?: string } | null): string {
  return e?.metricType === 'REPS' ? '次' : 'kg'
}
const active = computed(() => {
  const list = props.curve?.exercises || []
  return list.find(e => keyOf(e) === activeName.value) || list[0] || null
})
const repCap = computed(() => props.curve?.repCap ?? 10)
const isReps = computed(() => active.value?.metricType === 'REPS')
const unit = computed(() => unitOf(active.value))

watch(
  () => [props.curve, props.initialExercise] as const,
  ([curve, initial]) => {
    const list = curve?.exercises || []
    if (!list.length) { activeName.value = ''; return }
    const want = (initial || '').trim()
    const found = want
      ? list.find(e => e.exerciseName === want)
        || list.find(e => e.exerciseName.includes(want) || want.includes(e.exerciseName))
      : undefined
    if (found) { activeName.value = keyOf(found); return }
    if (!list.some(e => keyOf(e) === activeName.value)) activeName.value = keyOf(list[0])
  },
  { immediate: true },
)

function fmt1(v: number | null | undefined): string {
  const n = Number(v)
  if (!Number.isFinite(n)) return '—'
  return Number.isInteger(n) ? String(n) : n.toFixed(1)
}
function fmtTick(v: number): string {
  return Number.isInteger(v) ? String(v) : v.toFixed(1)
}

const delta = computed(() => {
  const a = active.value
  if (!a || a.sessions < 2) return { pct: '—', note: '至少 2 次记录后展示进步幅度' }
  const first = valOf(a.first)
  const best = valOf(a.best)
  if (!(first > 0)) return { pct: '—', note: '首次记录无法计算' }
  const pct = ((best - first) / first) * 100
  const sign = pct > 0 ? '+' : ''
  return { pct: `${sign}${Math.round(pct)}%`, note: `${fmt1(first)} → ${fmt1(best)} ${unit.value}（${a.first.statDate.slice(5)} 起）` }
})

const chart = computed(() => {
  const a = active.value
  if (!a || !a.points || !a.points.length) return null
  const TOP = 24
  const BOTTOM = 176
  const LEFT = 52
  const RIGHT = 666
  const vals = a.points.map(p => valOf(p))
  const rawMin = Math.min(...vals)
  const rawMax = Math.max(...vals)
  const span = rawMax - rawMin
  const pad = span > 0 ? Math.max(span * 0.18, isReps.value ? 0.5 : 1.5) : Math.max(rawMax * 0.05, isReps.value ? 1 : 2)
  let lo = Math.floor((rawMin - pad) * 2) / 2
  let hi = Math.ceil((rawMax + pad) * 2) / 2
  if (lo < 0) lo = 0
  if (hi <= lo) hi = lo + 1
  const n = a.points.length
  const xOf = (i: number) => (n === 1 ? (LEFT + RIGHT) / 2 : LEFT + (i * (RIGHT - LEFT)) / (n - 1))
  const yOf = (v: number) => BOTTOM - ((v - lo) / (hi - lo)) * (BOTTOM - TOP)

  const points = a.points.map((p, i) => ({
    x: Number(xOf(i).toFixed(1)),
    y: Number(yOf(valOf(p)).toFixed(1)),
    date: p.statDate,
    value: valOf(p),
    weightKg: Number(p.weightKg),
    reps: Number(p.reps),
    isBest: p.statDate === a.best.statDate && valOf(p) === valOf(a.best),
  }))
  const line = points.map(p => `${p.x},${p.y}`).join(' ')
  const area = `${points[0].x},${BOTTOM} ${line} ${points[points.length - 1].x},${BOTTOM}`
  const grid = [0, 1, 2, 3].map(i => {
    const v = hi - (i * (hi - lo)) / 3
    return { y: Number(yOf(v).toFixed(1)), label: fmtTick(isReps.value ? Math.round(v) : Math.round(v * 10) / 10) }
  })
  const step = n <= 7 ? 1 : Math.ceil(n / 6)
  const shown = new Set<number>()
  for (let i = 0; i < n; i += step) shown.add(i)
  shown.add(n - 1)
  const xLabels = Array.from(shown).sort((p, q) => p - q).map(i => ({
    x: points[i].x,
    text: a.points[i].statDate.slice(5),
  }))
  const bestY = yOf(valOf(a.best))
  const bestLabelY = bestY - 8 < 16 ? bestY + 16 : bestY - 8
  return { points, line, area, grid, xLabels, bestY: Number(bestY.toFixed(1)), bestLabelY: Number(bestLabelY.toFixed(1)) }
})
</script>

<style scoped>
.curve-sub { margin: 4px 0 0; }
.curve-loading { margin: 12px 0 0; }
.curve-empty { margin: 12px 0 0; }
.ex-chips { display: flex; flex-wrap: wrap; gap: 6px; margin: 12px 0 10px; }
.ex-chip { border: 1px solid var(--fit-border); background: #FFFDF8; color: var(--fit-ink-soft); border-radius: 999px;
  padding: 5px 12px; font-size: 12.5px; cursor: pointer; transition: background .15s, border-color .15s, color .15s; }
.ex-chip:hover { border-color: #FFD2BF; }
.ex-chip.on { background: var(--fit-dark); border-color: var(--fit-dark); color: var(--fit-lime); font-weight: 700; }
.curve-metrics { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 10px; }
.cm-item { background: #FAF8F2; border: 1px solid var(--fit-border-soft); border-radius: 10px; padding: 9px 12px; display: flex; flex-direction: column; gap: 2px; }
.cm-item span { font-size: 11.5px; color: var(--fit-grey); }
.cm-item b { font-size: 20px; font-weight: 800; color: var(--fit-ink); line-height: 1.25; }
.cm-item b i { font-style: normal; font-size: 11.5px; font-weight: 600; color: var(--fit-grey); margin-left: 3px; }
.cm-item em { font-style: normal; font-size: 11.5px; color: var(--fit-grey); line-height: 1.5; }
.curve-svg { width: 100%; height: auto; display: block; margin-top: 8px; }
.c-grid { stroke: #EFEAE0; stroke-width: 1; }
.c-axis { font-size: 11px; fill: #8A8F98; }
.c-area { fill: #FF5A1F; opacity: .08; }
.c-line { stroke: #FF5A1F; stroke-width: 2.5; stroke-linecap: round; stroke-linejoin: round; }
.c-dot { fill: #fff; stroke: #FF5A1F; stroke-width: 2; }
.c-dot-best { fill: #FF5A1F; stroke: #fff; stroke-width: 2; }
.c-dot-best-in { fill: #fff; }
.c-best-line { stroke: #FF5A1F; stroke-width: 1; stroke-dasharray: 4 4; opacity: .55; }
.c-best-label { font-size: 11.5px; font-weight: 700; fill: #B4441F; }
.curve-last { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 6px; margin-top: 8px; padding: 8px 10px;
  border-radius: 10px; background: #FFF9F3; border: 1px dashed #FFD2BF; font-size: 12.5px; color: var(--fit-ink-soft); }
.curve-notice { margin-top: 12px; padding: 10px 12px; border-radius: 10px; background: #FEF3F2; border: 1px dashed #FDA29B;
  color: #912018; font-size: 12.5px; display: flex; flex-direction: column; gap: 3px; }
.curve-foot { margin-top: 10px; }
</style>
