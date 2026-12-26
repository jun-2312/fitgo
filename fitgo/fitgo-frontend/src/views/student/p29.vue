<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">29</span>
        <div>
          <h1>{{ isCoach ? '学员档案（教练查看）' : '身体数据与训练档案' }}</h1>
          <p class="ui-page-sub">{{ isCoach ? '成绩进步曲线 / 训练负荷 / 身体数据 · 只读' : '体重 / 体脂 / 围度趋势 · 打卡前后对比 · 导出周报与档案' }}</p>
        </div>
      </div>
      <span class="ui-page-role" :class="isCoach ? 'role-COACH' : 'role-STUDENT'">{{ isCoach ? 'COACH' : 'STUDENT' }}</span>
    </header>

    <p v-if="isCoach" class="ui-page-note coach-back">
      <router-link class="ui-back-link" to="/coach/workbench">← 返回教练工作台</router-link>
      <span v-if="load?.studentName"> · 学员：{{ load.studentName }}</span>
      <span class="muted"> · 本页为只读视图：成绩曲线需学员开启「打卡明细」授权，训练负荷按服务中关系可见，身体数据需「个人画像与体测数据」授权。</span>
    </p>

    <div v-if="!isCoach" class="card">
      <div class="export-row">
        <div>
          <p class="card-title">导出训练档案</p>
          <p class="muted">下载可打印的 HTML 文件，或直接调起打印并「另存为 PDF」：含打卡明细、容量统计与身体数据，适合存档或发给教练。</p>
        </div>
        <div class="export-actions">
          <button class="btn" :disabled="!!exporting || !!printing" @click="exportDoc('weekly')">{{ exporting === 'weekly' ? '生成中…' : '导出本周周报' }}</button>
          <button class="btn btn-ghost" :disabled="!!exporting || !!printing" @click="printDoc('weekly')">{{ printing === 'weekly' ? '准备打印…' : '打印 / 另存 PDF（周报）' }}</button>
          <button class="btn btn-ghost" :disabled="!!exporting || !!printing" @click="exportDoc('archive')">{{ exporting === 'archive' ? '生成中…' : '导出训练档案（近 12 周）' }}</button>
          <button class="btn btn-ghost" :disabled="!!exporting || !!printing" @click="printDoc('archive')">{{ printing === 'archive' ? '准备打印…' : '打印 / 另存 PDF（档案）' }}</button>
        </div>
      </div>
      <p class="muted small export-tip">「打印 / 另存 PDF」会打开浏览器打印窗口，在目标打印机里选「另存为 PDF」即可得到排版好的 PDF（A4 分页、表头不重复、保留底色）。</p>
      <p v-if="exportErr" class="ui-notice ui-notice-error mt"><span class="ui-notice-icon">!</span><span>{{ exportErr }}</span></p>
    </div>

    <div class="two-col">
      <div class="card">
        <p class="card-title">训练负荷与恢复</p>
        <div v-if="load" class="load-top">
          <span class="risk-pill" :class="'risk-' + load.risk.toLowerCase()">{{ riskLabel(load.risk) }}</span>
          <span v-if="load.enoughData === false" class="muted">数据积累中（{{ load.dataDays ?? 0 }}/{{ load.dataDaysNeeded ?? 28 }} 天）</span>
          <span v-if="load.ratio != null" class="muted">负荷比 {{ load.ratio }}（近 7 天 ÷ 4 周周均）</span>
          <span class="muted">近 7 天：{{ load.sets7 }} 组 / {{ load.days7 }} 天<template v-if="load.avgRpe7"> · 平均 RPE {{ load.avgRpe7 }}</template></span>
        </div>
        <p v-if="load" class="load-advice">{{ load.advice }}</p>
        <p v-if="load && load.enoughData === false" class="field-hint load-collecting">
          训练负荷需要至少 28 天的连续记录才能与个人基线对比；目前积累 {{ load.dataDays ?? 0 }}/{{ load.dataDaysNeeded ?? 28 }} 天，
          暂不判定「偏高 / 偏低」，继续按计划记录即可。出现疼痛请先暂停该动作，必要时咨询专业人士。
        </p>
        <div v-if="load && load.weeks.length" class="week-bars" role="img" :aria-label="'近 ' + load.weeks.length + ' 周训练容量趋势'">
          <div v-for="w in load.weeks" :key="w.weekNo" class="wb-col" :title="`第 ${w.weekNo} 周（${w.startDate} ~ ${w.endDate}）容量 ${w.volumeKg} kg · ${w.sets} 组`">
            <div class="wb-bar-wrap"><div class="wb-bar" :style="{ height: barHeight(w.volumeKg) + '%' }"></div></div>
            <span class="wb-sets">{{ w.sets }}</span>
            <span class="wb-label">{{ w.startDate.slice(5) }}</span>
          </div>
        </div>
        <p v-else-if="!loading" class="muted">还没有足够训练记录，完成几次打卡后这里会显示负荷趋势。</p>
      </div>

      <div v-if="!isCoach" class="card">
        <p class="card-title">记录今天的身体数据</p>
        <div class="form-grid">
          <div class="field"><label for="m-date">测量日期</label><input id="m-date" class="input" type="date" v-model="form.recordDate" :max="today" /></div>
          <div class="field"><label for="m-weight">体重 kg</label><input id="m-weight" class="input" type="number" step="0.1" min="20" max="300" v-model="form.weightKg" placeholder="如 65.5" /></div>
          <div class="field"><label for="m-fat">体脂率 %</label><input id="m-fat" class="input" type="number" step="0.1" min="3" max="60" v-model="form.bodyFatPct" placeholder="如 18.5" /></div>
          <div class="field"><label for="m-waist">腰围 cm</label><input id="m-waist" class="input" type="number" step="0.1" v-model="form.waistCm" placeholder="选填" /></div>
          <div class="field"><label for="m-chest">胸围 cm</label><input id="m-chest" class="input" type="number" step="0.1" v-model="form.chestCm" placeholder="选填" /></div>
          <div class="field"><label for="m-hip">臀围 cm</label><input id="m-hip" class="input" type="number" step="0.1" v-model="form.hipCm" placeholder="选填" /></div>
          <div class="field"><label for="m-arm">上臂围 cm</label><input id="m-arm" class="input" type="number" step="0.1" v-model="form.armCm" placeholder="选填" /></div>
          <div class="field"><label for="m-thigh">大腿围 cm</label><input id="m-thigh" class="input" type="number" step="0.1" v-model="form.thighCm" placeholder="选填" /></div>
          <div class="field span2"><label for="m-note">备注</label><input id="m-note" class="input" v-model="form.note" maxlength="200" placeholder="如：晨起空腹测量" /></div>
        </div>
        <div class="row mt">
          <button class="btn" :disabled="saving" @click="saveMetric">{{ saving ? '保存中…' : '保存记录' }}</button>
          <span class="muted small">同一天重复保存会覆盖当天那条记录。</span>
        </div>
        <p v-if="formMsg" class="hint-msg">{{ formMsg }}</p>
      </div>
    </div>

    <div class="card">
      <div class="chart-head">
        <p class="card-title">变化趋势</p>
        <div class="metric-tabs">
          <button v-for="m in METRICS" :key="m.key" type="button" class="mtab" :class="{ on: activeMetric === m.key }" @click="activeMetric = m.key">{{ m.label }}</button>
        </div>
      </div>
      <p v-if="isCoach && bodyNotice" class="body-notice">{{ bodyNotice }}</p>
      <template v-else-if="series.length >= 2">
        <svg class="trend-svg" viewBox="0 0 680 200" role="img" :aria-label="activeLabel + '趋势图'">
          <line v-for="g in 4" :key="g" x1="46" :y1="g * 38" x2="668" :y2="g * 38" class="grid-line" />
          <polyline :points="polyline" class="trend-line" fill="none" />
          <circle v-for="(p, i) in chartPoints" :key="i" :cx="p.x" :cy="p.y" r="3.5" class="trend-dot" />
          <text x="40" :y="topY + 4" text-anchor="end" class="axis-txt">{{ maxVal }}</text>
          <text x="40" :y="bottomY + 4" text-anchor="end" class="axis-txt">{{ minVal }}</text>
        </svg>
        <div class="chart-dates"><span>{{ series[0].date }}</span><span>{{ series[series.length - 1].date }}</span></div>
        <p class="muted small chart-summary">共 {{ series.length }} 条记录 · 最近一次 {{ series[series.length - 1].val }} {{ activeUnit }}<template v-if="series.length >= 2"> · 较首次 {{ deltaText }}</template></p>
      </template>
      <p v-else class="muted">该指标至少需要 2 条记录才能画出趋势，先多记录几天吧。</p>
    </div>

    <ExerciseCurveCard
      :curve="curve"
      :loading="curveLoading"
      :error="curveError"
      :coach-view="isCoach"
      :title="isCoach ? '学员成绩进步 · 估算 1RM' : '我的成绩进步 · 估算 1RM'"
    />

    <div class="card">
      <p class="card-title">身体数据记录<span v-if="rows.length" class="muted"> · 共 {{ rows.length }} 条</span></p>
      <p v-if="isCoach && bodyNotice" class="body-notice">{{ bodyNotice }}</p>
      <div v-else class="tbl-wrap">
        <table v-if="rows.length" class="tbl">
          <thead><tr><th>日期</th><th>体重 kg</th><th>体脂 %</th><th>腰围</th><th>胸围</th><th>臀围</th><th>上臂围</th><th>大腿围</th><th>备注</th><th></th></tr></thead>
          <tbody>
            <tr v-for="r in descRows" :key="r.metricId">
              <td><b>{{ r.recordDate }}</b></td>
              <td>{{ num(r.weightKg) }}</td><td>{{ num(r.bodyFatPct) }}</td><td>{{ num(r.waistCm) }}</td>
              <td>{{ num(r.chestCm) }}</td><td>{{ num(r.hipCm) }}</td><td>{{ num(r.armCm) }}</td><td>{{ num(r.thighCm) }}</td>
              <td class="muted">{{ r.note || '—' }}</td>
              <td><button v-if="!isCoach" class="mini-del" @click="removeMetric(r)">删除</button><span v-else class="muted">—</span></td>
            </tr>
          </tbody>
        </table>
        <p v-else class="muted">{{ isCoach ? '学员暂未记录身体数据（体重 / 体脂 / 围度）。' : '还没有身体数据记录，先在上方录入第一条。' }}</p>
      </div>
    </div>

    <div v-if="!isCoach" class="card">
      <p class="card-title">训练照片 / 视频对比<span v-if="photos.length" class="muted"> · 共 {{ photos.length }} 条影像</span></p>
      <p class="muted">影像来自你提交的打卡照片/视频；点击可放大查看。</p>
      <template v-if="photos.length >= 2">
        <div class="compare-row">
          <figure class="cmp-item">
            <figcaption><span>较早</span><b>{{ photos[photos.length - 1].date }}</b></figcaption>
            <img v-if="photos[photos.length - 1].mediaType === 'IMAGE'" :src="photos[photos.length - 1].url" alt="较早训练照片" @click="viewer = photos[photos.length - 1]" />
            <video v-else :src="photos[photos.length - 1].url" controls preload="metadata"></video>
          </figure>
          <figure class="cmp-item">
            <figcaption><span>最近</span><b>{{ photos[0].date }}</b></figcaption>
            <img v-if="photos[0].mediaType === 'IMAGE'" :src="photos[0].url" alt="最近训练照片" @click="viewer = photos[0]" />
            <video v-else :src="photos[0].url" controls preload="metadata"></video>
          </figure>
        </div>
      </template>
      <div v-if="photos.length" class="photo-timeline">
        <button v-for="(p, i) in photos" :key="i" type="button" class="pt-item" @click="viewer = p">
          <img v-if="p.mediaType === 'IMAGE'" :src="p.url" :alt="p.date + ' ' + p.exerciseName" loading="lazy" />
          <span v-else class="pt-video">▶ 视频</span>
          <span class="pt-cap">{{ p.date.slice(5) }} · {{ p.exerciseName }}</span>
        </button>
      </div>
      <p v-else-if="!loading" class="muted">还没有打卡照片/视频。下次打卡时上传后，这里会自动形成对比时间轴。</p>
    </div>

    <div v-if="!isCoach" class="card">
      <p class="card-title">我的训练后反馈与教练回复<span v-if="feedbacks.length" class="muted"> · 共 {{ feedbacks.length }} 条</span></p>
      <p class="muted">你在打卡页提交的疲劳 / 酸痛 / 疼痛反馈；教练处理后，回复会显示在这里，并同步一条站内消息。</p>
      <div v-if="feedbacks.length" class="fb-list">
        <article v-for="f in feedbacks" :key="f.feedbackId" class="fb-item" :class="{ done: f.status === 'HANDLED', 'fb-high': f.highRisk || !!f.painParts }">
          <div class="fb-top">
            <span class="fb-pill" :class="f.status === 'HANDLED' ? 'p-done' : 'p-wait'">{{ f.status === 'HANDLED' ? '已处理' : '待教练处理' }}</span>
            <span v-if="f.highRisk || f.painParts" class="fb-pill fb-pill-high">高危 · 疼痛反馈</span>
            <span class="muted small">{{ f.createdAt }}</span>
            <span v-if="f.exerciseName" class="fb-tag">相关动作：{{ f.exerciseName }}</span>
            <span v-if="f.painParts" class="fb-tag fb-tag-pain">疼痛：{{ f.painParts }}</span>
          </div>
          <p class="fb-self">
            <template v-if="f.fatigue != null">疲劳 {{ f.fatigue }}/10</template>
            <template v-if="f.soreness != null"><template v-if="f.fatigue != null"> · </template>酸痛 {{ f.soreness }}/10</template>
            <template v-if="f.note"><template v-if="f.fatigue != null || f.soreness != null"> · </template>{{ f.note }}</template>
          </p>
          <p v-if="f.highRisk || f.painParts" class="fb-safety">
            <b>安全提示：</b>{{ f.safetyTip || '如出现疼痛，请暂停该动作，必要时咨询专业人士；系统与教练的回复仅作训练安排建议，不构成医疗诊断。' }}
          </p>
          <p v-if="f.status === 'HANDLED'" class="fb-reply">
            <b>教练回复：</b>{{ f.reply || '（教练已查看，未填写补充说明）' }}
            <span class="muted small"> · {{ f.handledAt || '' }}</span>
          </p>
          <p v-else class="muted small">等待教练处理，处理后这里会显示回复。</p>
        </article>
      </div>
      <p v-else-if="!loading" class="muted">你还没有提交过训练后反馈；打卡页的「训练后反馈」可以随时上报疲劳、酸痛或疼痛。</p>
    </div>

    <div v-if="viewer" class="viewer-mask" @click.self="viewer = null">
      <div class="viewer-box">
        <div class="viewer-head"><span>{{ viewer.date }} {{ viewer.time }} · {{ viewer.exerciseName }}</span><button class="btn btn-ghost btn-sm" @click="viewer = null">关闭</button></div>
        <img v-if="viewer.mediaType === 'IMAGE'" :src="viewer.url" alt="训练照片大图" />
        <video v-else :src="viewer.url" controls autoplay playsinline></video>
      </div>
    </div>

    <p v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></p>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { bodyMetrics, deleteBodyMetric, saveBodyMetric, type BodyMetric } from '@/api/profile'
import { myTrainingPhotos, type PhotoTimelineItem } from '@/api/checkin'
import { coachBodyMetrics, coachTrainingLoad, myTrainingLoad, type TrainingLoadView } from '@/api/review'
import { myTrainingFeedbacks, type TrainingFeedbackView } from '@/api/feedback'
import { coachExerciseCurve, myExerciseCurve, type ExerciseCurveView } from '@/api/progress'
import ExerciseCurveCard from '@/components/ExerciseCurveCard.vue'

const auth = useAuthStore()
const route = useRoute()
/** 教练从工作台进入 `/coach/students/:sid/archive?relationId=...` 时，同一页面切换为只读学员档案。 */
const isCoach = computed(() => auth.role === 'COACH')
const coachSid = computed(() => String(route.params.sid || ''))
const coachRelId = computed(() => String(route.query.relationId || ''))
const today = (() => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
})()
const loading = ref(true)
const err = ref('')
const rows = ref<BodyMetric[]>([])
const load = ref<TrainingLoadView | null>(null)
const photos = ref<PhotoTimelineItem[]>([])
const feedbacks = ref<TrainingFeedbackView[]>([])
const viewer = ref<PhotoTimelineItem | null>(null)
/** 成绩进步曲线（估算 1RM）：学员看自己；教练在授权内看学员。 */
const curve = ref<ExerciseCurveView | null>(null)
const curveLoading = ref(false)
const curveError = ref('')
/** 教练视图下的体测未授权/读取失败提示；学员视图恒为空。 */
const bodyNotice = ref('')
const exporting = ref<'' | 'weekly' | 'archive'>('')
const printing = ref<'' | 'weekly' | 'archive'>('')
const exportErr = ref('')
const saving = ref(false)
const formMsg = ref('')

const form = reactive<Record<string, string>>({
  recordDate: today, weightKg: '', bodyFatPct: '', waistCm: '', chestCm: '', hipCm: '', armCm: '', thighCm: '', note: '',
})

const METRICS = [
  { key: 'weightKg', label: '体重', unit: 'kg' },
  { key: 'bodyFatPct', label: '体脂率', unit: '%' },
  { key: 'waistCm', label: '腰围', unit: 'cm' },
  { key: 'armCm', label: '上臂围', unit: 'cm' },
] as const
type MetricKey = typeof METRICS[number]['key']
const activeMetric = ref<MetricKey>('weightKg')
const activeLabel = computed(() => METRICS.find(m => m.key === activeMetric.value)?.label || '')
const activeUnit = computed(() => METRICS.find(m => m.key === activeMetric.value)?.unit || '')

const descRows = computed(() => [...rows.value].sort((a, b) => (a.recordDate < b.recordDate ? 1 : -1)))
const series = computed(() => {
  const key = activeMetric.value
  const pts = rows.value
    .map(r => ({ date: r.recordDate, val: Number(r[key]) }))
    .filter(p => Number.isFinite(p.val))
    .sort((a, b) => (a.date < b.date ? -1 : 1))
  return pts
})
const vals = computed(() => series.value.map(p => p.val))
const maxVal = computed(() => (vals.value.length ? Math.max(...vals.value) : 0))
const minVal = computed(() => (vals.value.length ? Math.min(...vals.value) : 0))
const topY = 26
const bottomY = 174
const minX = 56
const maxX = 656
function xOf(i: number) { return series.value.length <= 1 ? 356 : minX + (i * (maxX - minX)) / (series.value.length - 1) }
function yOf(v: number) {
  const span = maxVal.value - minVal.value
  if (span <= 0) return (topY + bottomY) / 2
  return bottomY - ((v - minVal.value) / span) * (bottomY - topY)
}
const polyline = computed(() => series.value.map((p, i) => `${xOf(i).toFixed(1)},${yOf(p.val).toFixed(1)}`).join(' '))
const chartPoints = computed(() => series.value.map((p, i) => ({ x: xOf(i), y: yOf(p.val) })))
const deltaText = computed(() => {
  if (series.value.length < 2) return ''
  const first = series.value[0].val
  const last = series.value[series.value.length - 1].val
  const diff = last - first
  const sign = diff > 0 ? '+' : ''
  return `${sign}${(Math.round(diff * 10) / 10)} ${activeUnit.value}`
})

function num(v: number | null | undefined) { return v == null ? '—' : String(v) }
function riskLabel(r: string) {
  return r === 'HIGH' ? '偏高 · 建议减载'
    : r === 'LOW' ? '偏低 · 可逐步加量'
      : r === 'COLLECTING' ? '数据积累中' : '正常'
}
const maxVol = computed(() => Math.max(1, ...(load.value?.weeks || []).map(w => w.volumeKg)))
function barHeight(v: number) { return Math.max(4, Math.round((v / maxVol.value) * 100)) }

async function loadAll() {
  loading.value = true
  err.value = ''
  bodyNotice.value = ''
  curveLoading.value = true
  curveError.value = ''
  try {
    if (isCoach.value) {
      if (!coachRelId.value || !coachSid.value) {
        err.value = '缺少学员或关系标识，请从教练工作台进入学员档案'
        return
      }
      const [l, m] = await Promise.all([
        coachTrainingLoad(coachRelId.value, 8).catch(e => {
          err.value = e instanceof Error ? e.message : String(e)
          return null
        }),
        coachBodyMetrics(coachRelId.value, 180).catch(e => {
          bodyNotice.value = e instanceof Error ? e.message : String(e)
          return null
        }),
      ])
      load.value = l
      if (m) {
        if (m.granted) rows.value = m.metrics || []
        else {
          rows.value = []
          bodyNotice.value = m.message || '学员未授权身体数据（需学员在「数据授权确认」勾选「个人画像与体测数据」）'
        }
      }
      try {
        curve.value = await coachExerciseCurve(coachSid.value, 84)
      } catch (e) {
        curve.value = null
        curveError.value = e instanceof Error ? e.message : String(e)
      }
      return
    }
    const [m, l, p, f, c] = await Promise.all([
      bodyMetrics(180),
      myTrainingLoad(8).catch(() => null),
      myTrainingPhotos(24).catch(() => []),
      myTrainingFeedbacks(20).catch(() => []),
      myExerciseCurve(84).catch(e => {
        curveError.value = e instanceof Error ? e.message : String(e)
        return null
      }),
    ])
    rows.value = m
    load.value = l
    photos.value = p
    feedbacks.value = f
    curve.value = c
  } catch (e) {
    err.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
    curveLoading.value = false
  }
}
onMounted(loadAll)

function numOrUndef(v: string) {
  const t = String(v ?? '').trim()
  if (!t) return undefined
  const n = Number(t)
  return Number.isFinite(n) ? n : undefined
}

async function saveMetric() {
  if (!form.recordDate) { formMsg.value = '请选择测量日期'; return }
  const payload: BodyMetric = {
    recordDate: form.recordDate,
    weightKg: numOrUndef(form.weightKg), bodyFatPct: numOrUndef(form.bodyFatPct),
    waistCm: numOrUndef(form.waistCm), chestCm: numOrUndef(form.chestCm),
    hipCm: numOrUndef(form.hipCm), armCm: numOrUndef(form.armCm), thighCm: numOrUndef(form.thighCm),
    note: form.note.trim() || undefined,
  }
  saving.value = true
  formMsg.value = ''
  try {
    await saveBodyMetric(payload)
    formMsg.value = `已保存 ${form.recordDate} 的身体数据`
    form.weightKg = ''; form.bodyFatPct = ''; form.waistCm = ''; form.chestCm = ''
    form.hipCm = ''; form.armCm = ''; form.thighCm = ''; form.note = ''
    rows.value = await bodyMetrics(180)
  } catch (e) {
    formMsg.value = e instanceof Error ? e.message : String(e)
  } finally { saving.value = false }
}

async function removeMetric(r: BodyMetric) {
  if (!r.metricId) return
  if (!window.confirm(`确认删除 ${r.recordDate} 的身体数据记录？`)) return
  try {
    await deleteBodyMetric(r.metricId)
    rows.value = await bodyMetrics(180)
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) }
}

async function fetchArchiveHtml(type: 'weekly' | 'archive'): Promise<string> {
  const base = import.meta.env.VITE_API_BASE || '/api/v1'
  const res = await fetch(`${base}/student/export?type=${type}`, {
    headers: auth.accessToken ? { Authorization: `Bearer ${auth.accessToken}` } : {},
  })
  if (!res.ok) throw new Error(`导出失败（HTTP ${res.status}），请稍后重试`)
  return await res.text()
}

async function exportDoc(type: 'weekly' | 'archive') {
  exporting.value = type
  exportErr.value = ''
  try {
    const base = import.meta.env.VITE_API_BASE || '/api/v1'
    const res = await fetch(`${base}/student/export?type=${type}`, {
      headers: auth.accessToken ? { Authorization: `Bearer ${auth.accessToken}` } : {},
    })
    if (!res.ok) throw new Error(`导出失败（HTTP ${res.status}），请稍后重试`)
    const blob = await res.blob()
    const cd = res.headers.get('content-disposition') || ''
    const m = /filename="?([^";]+)"?/i.exec(cd)
    const name = m ? m[1] : `fitgo-${type}.html`
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = name
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (e) {
    exportErr.value = e instanceof Error ? e.message : String(e)
  } finally { exporting.value = '' }
}

/** 打印 / 另存为 PDF：把后端生成的打印友好 HTML 写进隐藏 iframe 后调起浏览器打印。 */
async function printDoc(type: 'weekly' | 'archive') {
  printing.value = type
  exportErr.value = ''
  try {
    const html = await fetchArchiveHtml(type)
    const old = document.getElementById('fitgo-archive-print-frame')
    if (old) old.remove()
    const iframe = document.createElement('iframe')
    iframe.id = 'fitgo-archive-print-frame'
    iframe.setAttribute('aria-hidden', 'true')
    iframe.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0;'
    document.body.appendChild(iframe)
    const win = iframe.contentWindow
    if (!win) throw new Error('当前浏览器不支持打印预览，请改用「导出 HTML」后打开打印')
    win.document.open()
    win.document.write(html)
    win.document.close()
    window.setTimeout(() => {
      try { win.focus(); win.print() } catch { /* 被浏览器拦截时忽略，页面不受影响 */ }
      const cleanup = () => window.setTimeout(() => { if (document.body.contains(iframe)) iframe.remove() }, 800)
      win.addEventListener('afterprint', cleanup, { once: true })
      window.setTimeout(() => { if (document.body.contains(iframe)) iframe.remove() }, 60000)
    }, 180)
  } catch (e) {
    exportErr.value = e instanceof Error ? e.message : String(e)
  } finally { printing.value = '' }
}
</script>

<style scoped>
.two-col { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 16px; }
.export-row { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; }
.export-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.load-top { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin-bottom: 6px; font-size: 12.5px; }
.risk-pill { font-size: 12px; font-weight: 700; border-radius: 999px; padding: 2px 10px; }
.risk-high { background: #FEE4E2; color: #B42318; }
.risk-low { background: #FEF3C7; color: #92400E; }
.risk-ok { background: #ECFDF3; color: #027A48; }
.risk-collecting { background: #EEF4FF; color: #1D4ED8; }
.export-tip { margin: 8px 0 0; }
.coach-back { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; }
.ui-back-link { color: var(--fit-primary); font-weight: 700; text-decoration: none; }
.ui-back-link:hover { text-decoration: underline; }
.body-notice { margin: 10px 0 0; padding: 10px 12px; border-radius: 10px; background: #FFF7E6; border: 1px dashed #FCD34D;
  color: #92400E; font-size: 12.5px; line-height: 1.65; }
.load-collecting { margin-top: -4px; }
.fb-item.fb-high { border-color: #FDA29B; border-left: 4px solid #D92D20; background: #FFF8F7; }
.fb-pill-high { background: #B42318; color: #fff; }
.fb-safety { margin: 8px 0 0; padding: 8px 10px; border-radius: 8px; background: #FEF3F2; border: 1px dashed #FDA29B;
  font-size: 12px; line-height: 1.65; color: #912018; }
.load-advice { font-size: 13px; line-height: 1.65; margin: 4px 0 12px; color: var(--fit-ink); }
.week-bars { display: flex; align-items: flex-end; gap: 8px; height: 120px; padding-top: 6px; overflow-x: auto; }
.wb-col { flex: 1; min-width: 34px; display: flex; flex-direction: column; align-items: center; gap: 3px; height: 100%; justify-content: flex-end; }
.wb-bar-wrap { width: 100%; height: 78px; display: flex; align-items: flex-end; justify-content: center; }
.wb-bar { width: 70%; background: linear-gradient(180deg, #FF8A4C, #FF5A1F); border-radius: 6px 6px 0 0; min-height: 4px; }
.wb-sets { font-size: 11px; color: var(--fit-grey); }
.wb-label { font-size: 10.5px; color: var(--fit-grey-light); white-space: nowrap; }
.form-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(130px, 1fr)); gap: 10px 12px; }
.field { display: flex; flex-direction: column; gap: 4px; }
.field label { font-size: 12px; color: var(--fit-grey); }
.field.span2 { grid-column: span 2; }
.small { font-size: 12px; }
.hint-msg { margin: 10px 0 0; font-size: 12.5px; color: var(--fit-primary-dark); }
.chart-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px; }
.metric-tabs { display: flex; gap: 6px; flex-wrap: wrap; }
.mtab { border: 1px solid var(--fit-border); background: #fff; border-radius: 999px; padding: 4px 12px; font-size: 12px; color: var(--fit-ink-soft); cursor: pointer; }
.mtab.on { background: var(--fit-primary); border-color: var(--fit-primary); color: #fff; font-weight: 600; }
.trend-svg { width: 100%; height: auto; display: block; margin-top: 8px; }
.grid-line { stroke: #EFEAE0; stroke-width: 1; }
.trend-line { stroke: #FF5A1F; stroke-width: 2.5; stroke-linecap: round; stroke-linejoin: round; }
.trend-dot { fill: #fff; stroke: #FF5A1F; stroke-width: 2 } 
.axis-txt { font-size: 11px; fill: #8A8F98; }
.chart-dates { display: flex; justify-content: space-between; font-size: 11.5px; color: var(--fit-grey); padding: 0 8px 0 52px; }
.chart-summary { margin: 8px 0 0; }
.tbl-wrap { overflow-x: auto; }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 8px 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); }
.mini-del { border: 1px solid #FDA29B; color: #B42318; background: #fff; border-radius: 8px; font-size: 11.5px; padding: 2px 8px; cursor: pointer; }
.compare-row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin: 12px 0; }
.cmp-item { margin: 0; border: 1px solid var(--fit-border); border-radius: 12px; overflow: hidden; background: #FFFDF8; }
.cmp-item figcaption { display: flex; justify-content: space-between; padding: 8px 10px; font-size: 12px; color: var(--fit-grey); }
.cmp-item figcaption b { color: var(--fit-ink); }
.cmp-item img, .cmp-item video { width: 100%; max-height: 260px; object-fit: cover; display: block; background: #111; cursor: zoom-in; }
.photo-timeline { display: grid; grid-template-columns: repeat(auto-fill, minmax(108px, 1fr)); gap: 8px; margin-top: 10px; }
.pt-item { border: 1px solid var(--fit-border); border-radius: 10px; overflow: hidden; background: #fff; padding: 0; cursor: pointer; display: flex; flex-direction: column; text-align: left; }
.pt-item img { width: 100%; height: 88px; object-fit: cover; display: block; }
.pt-video { height: 88px; display: flex; align-items: center; justify-content: center; background: #1F2937; color: #fff; font-size: 12px; }
.pt-cap { font-size: 10.5px; color: var(--fit-grey); padding: 4px 6px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.viewer-mask { position: fixed; inset: 0; background: rgba(16, 24, 40, .6); z-index: 60; display: grid; place-items: center; padding: 20px; }
.viewer-box { background: #fff; border-radius: 14px; padding: 12px; max-width: min(760px, 100%); max-height: 90vh; overflow: auto; }
.viewer-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 8px; font-size: 12.5px; color: var(--fit-grey); }
.viewer-box img, .viewer-box video { max-width: 100%; max-height: 74vh; display: block; margin: 0 auto; border-radius: 8px; }
.fb-list { display: grid; gap: 10px; margin-top: 12px; }
.fb-item { border: 1px solid var(--fit-border-soft); border-radius: 10px; padding: 12px 14px; background: #FFFDF8; }
.fb-item.done { background: #FAFAFA; }
.fb-top { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.fb-pill { font-size: 11.5px; font-weight: 700; border-radius: 999px; padding: 1px 9px; }
.p-wait { background: #FFF7E6; color: #B54708; }
.p-done { background: #ECFDF3; color: #027A48; }
.fb-tag { background: #E0F2FE; color: #075985; font-size: 11.5px; font-weight: 600; padding: 1px 8px; border-radius: 999px; }
.fb-tag-pain { background: #FEE4E2; color: #B42318; }
.fb-self { margin: 8px 0 0; font-size: 13px; line-height: 1.65; color: var(--fit-ink); }
.fb-reply { margin: 8px 0 0; font-size: 13px; line-height: 1.65; color: var(--fit-ink); background: #FFF9F3; border-left: 3px solid #FFD2BF; padding: 8px 10px; border-radius: 0 8px 8px 0; }
@media (max-width: 640px) {
  .compare-row { grid-template-columns: 1fr; }
  .field.span2 { grid-column: span 1; }
}
</style>
