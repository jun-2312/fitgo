<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">21</span>
        <div>
          <h1>学员训练与阶段报告</h1>
          <p class="ui-page-sub">FR-11／FR-14 · API-26 附属</p>
        </div>
      </div>
      <div class="head-actions">
        <button class="btn btn-sm" :disabled="!report || !cur" @click="exportPdf"
          title="在打印对话框里把目标打印机选为「另存为 PDF」即可导出给学员或存档">导出报告 PDF</button>
        <router-link class="btn btn-ghost btn-sm" to="/coach/backfill">训练补录 →</router-link>
        <button class="btn btn-ghost btn-sm" :disabled="refreshing" @click="refreshAll">
          {{ refreshing ? '刷新中…' : '刷新数据' }}
        </button>
        <span class="ui-page-role role-COACH">COACH</span>
      </div>
    </header>
    <p class="ui-page-note">
      出勤属于低敏信息，服务中关系内直接可见；逐组重量与阶段报告按学员授权显示。
      <ExplainDialog label="授权规则" title="P-21 可见范围与授权规则">
        <p>出勤属于低敏信息，服务中关系内直接可见，不依赖任何授权项。</p>
        <p>逐组重量明细需要学员开启「打卡明细」授权；阶段报告需要学员开启「身体指标与阶段报告」授权。未授权时页面会明确写出原因，而不是显示空白。</p>
        <p>教练点评与督促、写批注不受上述授权限制；批注会在学员自己的报告页可见，并优先于系统自动观察。</p>
      </ExplainDialog>
    </p>

    <div class="card">
      <div class="card-head">
        <p class="card-title">选择学员</p>
        <span class="card-head-note">切换学员会重新加载其出勤与报告</span>
      </div>
      <div v-if="!students.length" class="ui-empty-inline">
        <div class="ui-empty-icon">👥</div>
        <div><strong>还没有服务中的学员</strong><span>需先处理绑定申请，关系进入「服务中」后才会出现在这里。</span></div>
        <router-link class="btn ui-empty-btn" to="/coach/relations">去处理申请 →</router-link>
      </div>
      <div v-else class="grid">
        <div class="field">
          <label>服务中学员</label>
          <select class="input" v-model="selected" @change="loadAll">
            <option v-for="r in students" :key="r.relationId" :value="String(r.relationId)">
              {{ r.studentName }} · {{ r.studentPhoneMasked || '未绑定手机号' }} · {{ r.lastCheckinDate ? '最近 ' + r.lastCheckinDate : '还没有打卡' }}
            </option>
          </select>
        </div>
        <div class="field">
          <label>授权状态（只读）</label>
          <div class="chips">
            <span class="chip" :class="cur?.profileGranted ? 'on' : 'off'">画像 {{ cur?.profileGranted ? '已授权' : '未授权' }}</span>
            <span class="chip" :class="cur?.reportGranted ? 'on' : 'off'">阶段报告 {{ cur?.reportGranted ? '已授权' : '未授权' }}</span>
            <span class="chip" :class="cur?.todayCheckedIn ? 'on' : 'off'">今日 {{ cur?.todayCheckedIn ? '已打卡' : '未打卡' }}</span>
          </div>
        </div>
      </div>
      <div v-if="cur" class="cur-student">
        <span class="stu-avatar">
          <img v-if="cur.studentAvatarUrl && !stuAvatarBroken" :src="cur.studentAvatarUrl"
            :alt="(cur.studentName || '学员') + '头像'" @error="stuAvatarBroken = true" />
          <template v-else>{{ (cur.studentName || '学').slice(0, 1) }}</template>
        </span>
        <div class="cur-student-info">
          <strong>{{ cur.studentName || ('学员 ' + (cur.studentId + '').slice(-4)) }}</strong>
          <span class="muted">当前督学学员 · {{ cur.studentPhoneMasked || '未绑定手机号' }}
            <template v-if="cur.lastCheckinDate"> · 最近打卡 {{ cur.lastCheckinDate }}</template>
          </span>
        </div>
        <button v-if="cur.relationStatus === 'RS_04'" class="btn btn-ghost btn-sm cur-rel-btn"
          :disabled="relBusy" @click="pauseCur">暂停关系</button>
      </div>
      <div v-if="pausedStudents.length" class="paused-box">
        <p class="card-sub">暂停中的学员（{{ pausedStudents.length }}）—— 暂停期间学员数据对你不可见，恢复后重新进入服务中</p>
        <div v-for="p in pausedStudents" :key="p.relationId" class="paused-row">
          <span class="paused-name">{{ p.studentName || ('学员 ' + (p.studentId + '').slice(-4)) }}</span>
          <span class="muted">{{ p.studentPhoneMasked || '未绑定手机号' }}</span>
          <button class="btn btn-ghost btn-sm" :disabled="relBusy" @click="resumePaused(p)">恢复关系</button>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">执行概览与快捷督促</p>
        <ExplainDialog label="口径说明" title="执行概览与快捷督促">
          <p>原「执行监督」页内容已并入这里。逐组看板依赖学员开启「打卡明细」授权，未授权时显示「—」，但下面的出勤与阶段报告仍可使用。</p>
          <p>点评与督促属于教练主动反馈，不受该授权限制；学员会在消息中心收到。</p>
        </ExplainDialog>
      </div>
      <div class="report-grid">
        <div class="report-item"><span class="report-label">执行率</span><b class="report-value">{{ board ? (board.freeTraining ? '自由训练' : board.executionRate + '%') : '—' }}</b></div>
        <div class="report-item"><span class="report-label">累计容量</span><b class="report-value">{{ board ? board.volumeKg + ' kg' : '—' }}</b></div>
        <div class="report-item"><span class="report-label">连续打卡</span><b class="report-value">{{ board ? board.streakDays + ' 天' : '—' }}</b></div>
      </div>
      <p v-if="!board" class="hint">逐组看板需学员开启「打卡明细」授权；出勤与阶段报告仍可使用。</p>
      <div class="grid mt">
        <div class="field"><label>督促类型</label>
          <select class="input" v-model="urgeType">
            <option value="COMMENT">点评</option><option value="URGE">督促</option>
          </select></div>
        <div class="field"><label>内容</label>
          <input class="input" v-model="urgeContent" maxlength="200" placeholder="例如：本周完成度不错，注意组间歇息" /></div>
      </div>
      <p v-if="urgeRefHint" class="hint">{{ urgeRefHint }}</p>
      <button class="btn mt" :disabled="!cur || urgeBusy || !urgeContent.trim()" @click="postUrge">
        {{ urgeBusy ? '发送中…' : '发送点评／督促' }}
      </button>
    </div>

    <div v-if="attendance" class="card">
      <div class="card-head">
        <p class="card-title">出勤（低敏，不依赖授权）</p>
        <ExplainDialog label="日历怎么读" title="出勤日历口径">
          <p>每格一天，按周一到周日排列。应练来自当前生效计划的日课排期；实练来自打卡记录，同一天多次打卡只算一天。</p>
          <p>实练组数达到当天计划组数记为完成；缺卡表示当天有排课但没有记录。</p>
        </ExplainDialog>
      </div>
      <div class="report-grid">
        <div class="report-item"><span class="report-label">应练 / 实练</span><b class="report-value">{{ attendance.doneDays }}<i>/ {{ attendance.plannedDays }} 天</i></b></div>
        <div class="report-item"><span class="report-label">缺卡</span><b class="report-value">{{ attendance.missedDays }}<i>天</i></b></div>
        <div class="report-item"><span class="report-label">连续打卡</span><b class="report-value">{{ attendance.streakDays }}<i>天</i></b></div>
        <div class="report-item"><span class="report-label">最近一次</span><b class="report-value small">{{ attendance.lastCheckinDate || '无记录' }}</b></div>
      </div>
      <p class="hint">{{ attendance.note }}</p>
      <div class="cal">
        <div class="cal-head"><span v-for="d in WEEK" :key="d">{{ d }}</span></div>
        <div class="cal-grid">
          <span v-for="d in attendance.days" :key="d.statDate" class="cal-cell" :class="'s-' + d.state" :title="cellTip(d)" role="img" :aria-label="cellTip(d)"></span>
        </div>
      </div>
      <div class="cal-legend">
        <span><i class="lg s-DONE"></i>完成</span>
        <span><i class="lg s-PARTIAL"></i>部分</span>
        <span><i class="lg s-MISSED"></i>缺卡</span>
        <span><i class="lg s-EXTRA"></i>计划外</span>
        <span><i class="lg s-REST"></i>休息</span>
        <span><i class="lg s-PAUSED"></i>暂停豁免</span>
        <span><i class="lg s-FUTURE"></i>未到</span>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">学员打卡记录与照片 / 视频</p>
        <div class="ck-tools">
          <select class="input ck-date" v-model="checkinDate" :disabled="checkinsBusy || !checkinDates.length" @change="loadCheckins">
            <option v-for="d in checkinDates" :key="d" :value="d">{{ d }}</option>
          </select>
          <button class="btn btn-ghost btn-sm" :disabled="checkinsBusy || !cur" @click="loadCheckins">
            {{ checkinsBusy ? '刷新中…' : '刷新' }}
          </button>
        </div>
      </div>
      <p class="hint">
        按所选日期展示学员的逐组打卡与上传的照片 / 视频（支持一天多次打卡，按实际提交时间排序；需学员开启「打卡明细」授权）。
        媒体为带时效的私有地址，约 5 分钟过期后点「刷新」重新获取。
      </p>
      <div v-if="checkinErr" class="ck-err">
        <strong>暂时看不到这天的打卡记录</strong>
        <span>{{ checkinErr }}</span>
      </div>
      <template v-else-if="checkins.length">
        <div v-if="checkinMedia.length" class="media-grid">
          <div v-for="(m, i) in checkinMedia" :key="m.key" class="media-item">
            <video v-if="m.mediaType === 'VIDEO'" :src="m.url" controls playsinline preload="metadata"></video>
            <a v-else :href="m.url" target="_blank" rel="noopener" :title="'查看原图 ' + (i + 1)">
              <img :src="m.url" :alt="'训练照片 ' + (i + 1)" />
            </a>
          </div>
        </div>
        <p v-else class="hint">这一天没有上传照片或视频。</p>
        <p class="hint">{{ checkinDate }} 共 {{ checkins.length }} 组记录，照片 / 视频 {{ checkinMedia.length }} 个（已按凭证去重）。</p>
        <div class="ck-table-wrap">
          <table class="ck-table">
            <thead><tr><th>时间</th><th>组次</th><th>重量</th><th>次数</th><th>RPE</th><th>实际动作</th></tr></thead>
            <tbody>
              <tr v-for="(row, i) in checkins" :key="row.recordId ? String(row.recordId) : i">
                <td>{{ fmtTime(row.occurredAt) }}</td>
                <td>第 {{ row.setNo }} 组</td>
                <td>{{ row.weightKg }} kg</td>
                <td>{{ row.reps }}</td>
                <td>{{ row.rpe }}</td>
                <td>{{ row.actualExercise || '按计划' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
      <p v-else class="hint">
        {{ !cur ? '选择学员后显示其打卡记录与照片 / 视频。'
          : (checkinsBusy ? '正在加载打卡记录…' : `${checkinDate || '所选日期'} 没有该学员的打卡记录。`) }}
      </p>
    </div>

    <div v-if="cur" class="card">
      <div class="card-head">
        <p class="card-title">动作进步曲线<span class="muted"> · 近 {{ progressDays }} 天有效组</span></p>
        <ExplainDialog label="口径说明" title="动作进步曲线口径">
          <p>按「动作 + 日期」汇总学员的有效组（RPE ≥ 6）：柱高取当天该动作的最大重量，下方列出容量 = Σ(重量 × 次数)。</p>
          <p>只统计能归属到动作明细的记录；早期没有动作信息的打卡不参与（不猜动作）。属于打卡明细，需学员开启「打卡明细」授权。</p>
        </ExplainDialog>
      </div>
      <p v-if="progressErr" class="hint">{{ progressErr }}</p>
      <template v-else-if="progress.length">
        <div class="chips">
          <button v-for="n in progressNames" :key="n" class="chip" :class="{ on: n === progressPick }" @click="progressPick = n">{{ n }}</button>
        </div>
        <template v-if="progressSeries.length">
          <div class="pg-chart">
            <div v-for="p in progressSeries" :key="p.statDate" class="pg-col" :title="`${p.statDate} · 最大 ${p.maxWeightKg}kg · ${p.setsDone} 组 · 容量 ${Math.round(Number(p.volumeKg))}kg`">
              <span class="pg-val">{{ fmtKg(p.maxWeightKg) }}</span>
              <span class="pg-track"><i class="pg-bar" :style="{ height: pgHeight(p.maxWeightKg) + '%' }"></i></span>
              <span class="pg-date">{{ p.statDate.slice(5) }}</span>
            </div>
          </div>
          <p class="hint">
            「{{ progressPick }}」近 {{ progressDays }} 天练了 {{ progressSeries.length }} 次 ·
            最高 {{ fmtKg(progressBest?.maxWeightKg) }} kg（{{ progressBest?.statDate || '—' }}）·
            容量合计 {{ progressVolume }} kg
          </p>
        </template>
      </template>
      <p v-else class="hint">
        {{ progressLoading ? '正在加载动作进步数据…' : '近 8 周还没有可归属到动作的有效打卡记录，或学员尚未开启「打卡明细」授权。' }}
      </p>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">阶段报告</p>
        <ExplainDialog v-if="report" label="报告口径" title="阶段报告口径与说明">
          <p><b>观察窗口</b> {{ report.windowStart }} ~ {{ report.windowEnd }}（{{ report.weeks }} 个自然周，含本周进行中）。周组数 = 窗口内总组数 ÷ {{ report.weeks }}，停训周也会被摊进平均值。</p>
          <p v-if="report.ruleBasis"><b>区间依据</b> {{ report.ruleBasis }}</p>
          <p v-if="report.dataSufficient === false"><b>暂不判定</b> {{ report.withheldNote }}</p>
          <p><b>有效组</b> 一条打卡记录 = 1 组，RPE ≥ 6 才计入；RPE &lt; 6 视为热身不计。</p>
          <p v-if="report.disclaimer">{{ report.disclaimer }}</p>
        </ExplainDialog>
      </div>
      <div v-if="!cur?.reportGranted" class="ui-empty-inline">
        <div class="ui-empty-icon">🔒</div>
        <div><strong>学员尚未开启「身体指标与阶段报告」授权</strong>
          <span>可按授权边界在下方写批注，或请学员在隐私中心开启。</span></div>
      </div>
      <template v-else-if="report">
        <p class="win-line">
          窗口 {{ report.windowStart }} ~ {{ report.windowEnd }}（{{ report.weeks }} 周）·
          执行率 {{ report.executionRate }}% · 出勤 {{ report.doneDays }} / {{ report.plannedDays }} 天 · 等级 {{ report.levelTag || '未填' }}
        </p>
        <p v-if="report.dataSufficient === false" class="notice">窗口样本不足，暂不判定；口径见右上「报告口径」。</p>

        <div class="mg-legend"><span><i class="sw fill"></i>周均有效组</span><span><i class="sw band"></i>该学员参考区间</span></div>
        <div v-for="m in report.muscles" :key="m.muscle" class="mg-row">
          <span class="mg-name">{{ m.muscle }}</span>
          <div class="mg-track">
            <div class="mg-band" :style="bandStyle(m)"></div>
            <div class="mg-fill" :style="{ width: barWidth(m.weeklySets) }"></div>
          </div>
          <span class="mg-val">{{ fmt1(m.weeklySets) }}<i>组/周</i></span>
          <span class="mg-side">
            <span class="mg-verdict" :class="'v-' + m.verdict">{{ m.verdictText }}</span>
            <ExplainDialog icon label="?" :title="m.muscle + ' · 口径与区间依据'">
              <p><b>怎么算</b> {{ m.explain }}</p>
              <p v-if="m.rangeBasis"><b>区间依据</b> {{ m.rangeBasis }}</p>
              <p><b>怎么读</b> 参考区间来自群体平均并按学员水平、目标与关节限制调整，只是提示，不是医学结论；以教练判断为准。</p>
            </ExplainDialog>
          </span>
        </div>
        <p v-if="!report.muscles.length" class="muted">窗口内没有可归属肌群的记录。</p>

        <p class="card-sub mt">系统观察（未经教练确认）</p>
        <ul class="hl"><li v-for="(h, i) in report.highlights" :key="i">{{ h }}</li></ul>

        <div v-if="report.selfReports && report.selfReports.length" class="self">
          <p class="card-sub">学员主观反馈</p>
          <div v-for="s in report.selfReports" :key="s.feedbackId" class="note-box">
            <div class="note-head"><span class="note-tag me">学员</span><span class="muted">{{ s.createdAt }}</span></div>
            <p class="note-text">
              <span v-if="s.fatigue">疲劳 {{ s.fatigue }} · </span>
              <span v-if="s.soreness">酸痛 {{ s.soreness }} · </span>
              <span v-if="s.sleepHours">睡眠 {{ s.sleepHours }}h · </span>
              <span v-if="s.painParts">疼痛 {{ s.painParts }}</span>
              <span v-if="s.content">{{ s.content }}</span>
            </p>
          </div>
        </div>
        <p v-else class="muted mt">学员还没有填写主观反馈。</p>
      </template>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">教练批注<span class="muted" v-if="cur"> · {{ cur.studentName }}</span></p>
        <ExplainDialog label="说明" title="教练批注">
          <p>批注不需要报告授权，写在这里学员能在自己的报告页看到，并会覆盖系统观察的默认解读。</p>
          <p>批注只进这条报告，不改计划；要改计划请去「计划编制」。</p>
        </ExplainDialog>
      </div>
      <div v-if="report?.coachNote" class="note-box coach">
        <div class="note-head"><span class="note-tag">最近一条</span><span class="muted">{{ report.coachNote.createdAt }}</span></div>
        <p class="note-text">{{ report.coachNote.content }}</p>
      </div>
      <div class="field mt">
        <label>本次批注</label>
        <input class="input" v-model="note" maxlength="500"
          placeholder="例如：本周少练是出差，不必降计划量；下周把腿放到周三单独一天" />
      </div>
      <button class="btn mt" :disabled="!cur || busy || !note.trim()" @click="submitNote">
        {{ busy ? '提交中…' : '提交批注' }}
      </button>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { coachPausedStudents, coachStudents } from '@/api/common'
import { pauseRelation, resumeRelation } from '@/api/relation'
import { api21, studentSchedules } from '@/api/checkin'
import { api22, api23 } from '@/api/feedback'
import { api26, reportCoachNote, studentAttendance } from '@/api/review'
import { exerciseProgress, type ExerciseProgressPoint } from '@/api/exercise'
import { buildReportSections, esc, exportReportPdf, type ExportSection } from '@/utils/reportExport'
import ExplainDialog from '@/components/ExplainDialog.vue'
import type { AttendanceView, DashboardView, DayMark, MuscleSetView, RelationView, ReportView, SetRecordView, StudentScheduleView } from '@/types/dto'

const WEEK = ['一', '二', '三', '四', '五', '六', '日']
const students = ref<RelationView[]>([])
const pausedStudents = ref<RelationView[]>([])
const relBusy = ref(false)
const selected = ref('')
const attendance = ref<AttendanceView | null>(null)
const report = ref<ReportView | null>(null)
const note = ref('')
const board = ref<DashboardView | null>(null)
const urgeType = ref('COMMENT')
const urgeContent = ref('本周完成度不错，注意组间歇息')
const urgeBusy = ref(false)
const busy = ref(false)
const refreshing = ref(false)
const err = ref('')
const ok = ref('')
const stuAvatarBroken = ref(false)

interface CheckinMedia { key: string; url: string; mediaType: 'IMAGE' | 'VIDEO' }
const checkins = ref<SetRecordView[]>([])
const checkinMedia = ref<CheckinMedia[]>([])
const checkinDate = ref('')
const checkinsBusy = ref(false)
const checkinErr = ref('')
/** 学员当前计划日课，用来把点评挂到具体某天的日课（refId=scheduleId）上。 */
const schedules = ref<StudentScheduleView[]>([])

/** 动作进步曲线（近 8 周按动作聚合，需 CHECKIN_DETAIL 授权）。 */
const progress = ref<ExerciseProgressPoint[]>([])
const progressErr = ref('')
const progressLoading = ref(false)
const progressPick = ref('')
const progressDays = 56

const cur = computed(() => students.value.find(r => String(r.relationId) === selected.value) || null)

function localDate(d = new Date()): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}
/** 有打卡的日期（来自出勤日历的实练天数 + 最近打卡日），倒序。 */
const checkinDates = computed(() => {
  const set = new Set<string>()
  for (const d of attendance.value?.days ?? []) {
    if (d.doneSets > 0) set.add(d.statDate)
  }
  if (cur.value?.lastCheckinDate) set.add(cur.value.lastCheckinDate)
  if (checkinDate.value) set.add(checkinDate.value)
  if (!set.size) set.add(localDate())
  return Array.from(set).sort().reverse()
})

onMounted(async () => {
  await refreshAll()
})

/** 页面内刷新：重新拉学员列表（保留当前选择）并刷新出勤、看板与报告。 */
async function refreshAll() {
  refreshing.value = true
  try {
    const list = await coachStudents()
    students.value = list
    try { pausedStudents.value = await coachPausedStudents() } catch { pausedStudents.value = [] }
    if (!list.some(r => String(r.relationId) === selected.value)) {
      selected.value = list.length ? String(list[0].relationId) : ''
    }
    await loadAll()
  } catch (e) { fail(e) } finally { refreshing.value = false }
}

/** 出勤必定拉取；阶段报告按授权决定是否请求，未授权不请求以免刷错误提示。 */
async function loadAll() {
  err.value = ''; ok.value = ''; report.value = null; attendance.value = null; board.value = null
  checkins.value = []; checkinMedia.value = []; checkinErr.value = ''; checkinDate.value = ''
  schedules.value = []
  stuAvatarBroken.value = false
  progress.value = []; progressPick.value = ''; progressErr.value = ''
  const r = cur.value
  if (!r) return
  try { schedules.value = await studentSchedules(r.studentId, r.relationId) } catch { schedules.value = [] }
  try {
    attendance.value = await studentAttendance(r.studentId, r.relationId, 28)
  } catch (e) { fail(e) }
  // 默认定位最近一次有打卡的日期，打开页面即可看到学员上传的照片 / 视频
  const trained = (attendance.value?.days ?? [])
    .filter(d => d.doneSets > 0).map(d => d.statDate).sort().reverse()
  checkinDate.value = trained[0] || r.lastCheckinDate || localDate()
  await loadCheckins()
  // 执行看板依赖「打卡明细」授权，未授权不请求，避免刷错误提示
  try { board.value = await api22(r.studentId) } catch { /* 未授权时保持 —，不影响其他区块 */ }
  await loadProgress(r.studentId)
  if (r.reportGranted) {
    try { report.value = await api26(r.relationId, r.studentId) } catch { report.value = null }
  }
}

/** 加载动作进步曲线：未授权时明确写出原因，而不是空着让人以为没数据。 */
async function loadProgress(studentId: string) {
  progressLoading.value = true
  try {
    const rows = await exerciseProgress(studentId, progressDays)
    progress.value = rows
    progressErr.value = ''
    if (rows.length) progressPick.value = rows[rows.length - 1].exerciseName
  } catch (e) {
    progress.value = []
    progressErr.value = `动作进步曲线暂不可用：${e instanceof Error ? e.message : String(e)}`
  } finally { progressLoading.value = false }
}

/** 加载所选日期的逐组打卡与照片 / 视频（需「打卡明细」授权，媒体地址由后端现签）。 */
async function loadCheckins() {
  const r = cur.value
  if (!r || !checkinDate.value) return
  checkinsBusy.value = true
  checkinErr.value = ''
  try {
    const rows = await api21(r.studentId, checkinDate.value)
    checkins.value = rows
    const seen = new Set<string>()
    const media: CheckinMedia[] = []
    for (const row of rows) {
      const urls = row.photoUrls?.length ? row.photoUrls : (row.photoUrl ? [row.photoUrl] : [])
      const keys = row.photoKeys?.length
        ? row.photoKeys
        : (row.photoKey ? row.photoKey.split(',').map(k => k.trim()).filter(Boolean) : [])
      urls.forEach((url, i) => {
        if (!url) return
        const key = keys[i] || url
        if (seen.has(key)) return
        seen.add(key)
        const mediaType: 'IMAGE' | 'VIDEO' = /\.(mp4|mov|webm)(\?|$)/i.test(key) ? 'VIDEO' : 'IMAGE'
        media.push({ key, url, mediaType })
      })
    }
    checkinMedia.value = media
  } catch (e) {
    checkins.value = []; checkinMedia.value = []
    checkinErr.value = e instanceof Error ? e.message : String(e)
  } finally { checkinsBusy.value = false }
}

function fmtTime(t?: string): string {
  if (!t) return '—'
  return t.length >= 19 ? t.substring(11, 19) : t
}

/** 当前选中的打卡日期对应的日课；找不到则点评作为通用互动发送（refId=0）。 */
const refSchedule = computed(() =>
  checkinDate.value ? schedules.value.find(s => s.trainDate === checkinDate.value) || null : null)
const urgeRefHint = computed(() => {
  const s = refSchedule.value
  if (!cur.value) return ''
  return s
    ? `本次点评将关联到 ${s.trainDate}（第 ${s.weekNo} 周第 ${s.dayNo} 天）的日课。`
    : '未匹配到所选日期的日课；点评将作为本关系的通用互动发送，不挂在具体某天。'
})

async function pauseCur() {
  const r = cur.value
  if (!r) return
  if (!confirm(`暂停与「${r.studentName || '该学员'}」的指导关系？暂停期间学员数据对你不可见，之后可在「暂停中的学员」里恢复。`)) return
  relBusy.value = true; err.value = ''; ok.value = ''
  try {
    await pauseRelation(r.relationId)
    ok.value = '已暂停指导关系，学员会收到通知；需要恢复时在下方「暂停中的学员」里操作。'
    await refreshAll()
  } catch (e) { fail(e) } finally { relBusy.value = false }
}

async function resumePaused(p: RelationView) {
  relBusy.value = true; err.value = ''; ok.value = ''
  try {
    await resumeRelation(p.relationId)
    ok.value = `已恢复与「${p.studentName || '该学员'}」的指导关系，重新进入服务中。`
    await refreshAll()
  } catch (e) { fail(e) } finally { relBusy.value = false }
}

async function postUrge() {
  const r = cur.value
  if (!r) return
  urgeBusy.value = true
  err.value = ''; ok.value = ''
  try {
    const target = refSchedule.value
    await api23({ relationId: r.relationId, refType: 'SESSION',
      refId: target ? String(target.scheduleId) : '0',
      msgType: urgeType.value, content: urgeContent.value.trim() })
    ok.value = target
      ? `已发送点评／督促，关联 ${target.trainDate} 的日课；学员会在消息中心收到。`
      : '已发送点评／督促，学员会在消息中心收到。'
  } catch (e) { fail(e) } finally { urgeBusy.value = false }
}

async function submitNote() {
  const r = cur.value
  if (!r) return
  busy.value = true; err.value = ''; ok.value = ''
  try {
    await reportCoachNote(r.relationId, { content: note.value.trim() })
    note.value = ''
    ok.value = '批注已保存，学员在自己的报告页可以看到。'
    if (r.reportGranted) report.value = await api26(r.relationId, r.studentId)
  } catch (e) { fail(e) } finally { busy.value = false }
}

const scaleMax = computed(() => {
  const m = report.value?.muscles ?? []
  const top = m.reduce((acc, x) => Math.max(acc, Number(x.weeklySets), x.maxSets), 0)
  return Math.max(20, Math.ceil(top * 1.1))
})
const barWidth = (v: number) => Math.min(100, (Number(v) / scaleMax.value) * 100) + '%'
const bandStyle = (m: MuscleSetView) => ({
  left: (m.minSets / scaleMax.value) * 100 + '%',
  width: ((m.maxSets - m.minSets) / scaleMax.value) * 100 + '%'
})
const fmt1 = (v: number) => Number(v).toFixed(1)

/** 动作进步：按最近一次出现排序，默认选最近练过的动作。 */
const progressNames = computed(() => {
  const last = new Map<string, string>()
  for (const p of progress.value) last.set(p.exerciseName, p.statDate)
  return Array.from(last.entries()).sort((a, b) => b[1].localeCompare(a[1])).map(([n]) => n)
})
const progressSeries = computed(() =>
  progress.value.filter(p => p.exerciseName === progressPick.value).sort((a, b) => a.statDate.localeCompare(b.statDate)))
const progressBest = computed(() => progressSeries.value.reduce<ExerciseProgressPoint | null>(
  (best, p) => (!best || Number(p.maxWeightKg) > Number(best.maxWeightKg) ? p : best), null))
const progressMaxWeight = computed(() => Math.max(...progressSeries.value.map(p => Number(p.maxWeightKg)), 0))
const progressVolume = computed(() => Math.round(progressSeries.value.reduce((s, p) => s + Number(p.volumeKg), 0)))
const pgHeight = (w: number) => progressMaxWeight.value > 0
  ? Math.max(10, Math.round((Number(w) / progressMaxWeight.value) * 100)) : 0
const fmtKg = (v: unknown) => {
  const n = Number(v)
  return Number.isFinite(n) ? (Number.isInteger(n) ? String(n) : n.toFixed(1)) : '—'
}

/** 导出报告 PDF：出勤概览 + 阶段报告（同一份数据），学员与教练看到的数字一致。 */
function exportPdf() {
  const r = report.value
  const stu = cur.value
  if (!r || !stu) return
  const sections: ExportSection[] = []
  const a = attendance.value
  if (a) {
    sections.push({
      title: '出勤概览（低敏，不依赖授权）',
      html: `<table class="kv">
        <tr><td>观察窗口</td><td>${esc(a.windowStart)} ~ ${esc(a.windowEnd)}（${esc(a.windowDays)} 天）</td></tr>
        <tr><td>应练 / 实练</td><td>${esc(a.plannedDays)} 天 / ${esc(a.doneDays)} 天</td></tr>
        <tr><td>缺卡</td><td>${esc(a.missedDays)} 天</td></tr>
        <tr><td>连续打卡</td><td>${esc(a.streakDays)} 天</td></tr>
        <tr><td>最近一次</td><td>${esc(a.lastCheckinDate || '无记录')}</td></tr>
      </table>`,
    })
  }
  sections.push(...buildReportSections(r))
  exportReportPdf({
    title: '学员训练与阶段报告',
    subtitle: `学员 ${stu.studentName || '未命名'} · 观察窗口 ${r.windowStart} ~ ${r.windowEnd}（${r.weeks} 个自然周）`,
    meta: [`学员：${stu.studentName || '未命名'}`, `训练水平：${r.levelTag || '未填写'}`, `生成时间：${r.generatedAt}`],
    sections,
    footer: '由健行 FitGo 学员训练与阶段报告导出 · 报告只反映打卡记录与规则观察，不构成医学诊断',
  })
}

function cellTip(d: DayMark) {
  const label: Record<string, string> = { DONE: '完成', PARTIAL: '部分', MISSED: '缺卡', EXTRA: '计划外', REST: '休息', FUTURE: '未到', PAUSED: '暂停豁免' }
  return `${d.statDate} · ${label[d.state] ?? d.state} · 计划 ${d.plannedSets} 组 / 实练 ${d.doneSets} 组`
}
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 4px; }
.card-head .card-title { margin: 0; }
.card-head-note { font-size: 11.5px; color: var(--fit-grey-light); }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 14px; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; }
.chip { padding: 3px 9px; border-radius: 999px; font-size: 11.5px; border: 1px solid var(--fit-border); }
.chip.on { color: var(--fit-success); background: var(--fit-success-soft); border-color: #BBF7D0; }
.chip.off { color: var(--fit-grey); background: #F3F0E8; }
.report-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr)); gap: 12px; }
.report-item { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.report-label { display: block; font-size: 12px; color: var(--fit-grey); margin-bottom: 4px; }
.report-value { font-size: 20px; font-weight: 800; color: var(--fit-ink); }
.report-value i { font-style: normal; font-size: 12px; font-weight: 600; color: var(--fit-grey); margin-left: 3px; }
.report-value.small { font-size: 14px; }
.hint { margin: 8px 0 0; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.notice { margin: 8px 0; padding: 8px 12px; border-radius: var(--fit-radius-sm); background: var(--fit-warn-soft); border: 1px solid #FDE9C8; font-size: 12.5px; line-height: 1.7; color: var(--fit-ink-soft); }
.win-line { margin: 6px 0 12px; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.card-sub { margin: 4px 0 10px; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.cal { max-width: 420px; margin-top: 12px; }
.cal-head, .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 6px; }
.cal-head span { font-size: 11px; color: var(--fit-grey); text-align: center; }
.cal-cell { display: block; height: 24px; border-radius: 6px; background: #FAF8F2; border: 1px solid #EAE5D8; }
.s-DONE { background: #FFF1E9; border-color: #FFD2BF; box-shadow: inset 0 -4px 0 #FF5A1F; }
.s-PARTIAL { background: repeating-linear-gradient(45deg, #FEF3C7 0 4px, #FDE68A 4px 8px); border-color: #FCD34D; }
.s-MISSED { background: #fff; border: 1px dashed #FF5A1F; }
.s-EXTRA { background: #FFE4D2; border: 1px dotted #FF7A45; }
.s-REST { background: #F3F0E8; border-color: #EFEAE0; }
.s-FUTURE { background: transparent; border: 1px dashed #E0DACB; }
.s-PAUSED { background: repeating-linear-gradient(135deg, #EEF2F7 0 4px, #DCE4EE 4px 8px); border: 1px dotted #9AA7B8; }
@media (max-width: 480px) {
  .cal { max-width: 100%; }
  .cal-head, .cal-grid { gap: 4px; }
  .cal-cell { height: 21px; }
  .cal-legend { gap: 8px 12px; font-size: 11.5px; }
}
.cal-legend { display: flex; flex-wrap: wrap; gap: 14px; margin-top: 12px; font-size: 12px; color: var(--fit-ink-soft); }
.cal-legend .lg { display: inline-block; width: 10px; height: 10px; border-radius: 3px; margin-right: 5px; border: 1px solid var(--fit-border); }
.mg-legend { display: flex; flex-wrap: wrap; gap: 16px; font-size: 12px; color: var(--fit-ink-soft); margin: 6px 0 10px; }
.mg-legend .sw { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 5px; }
.sw.fill { background: var(--fit-primary); }
.sw.band { background: var(--fit-primary-soft); border: 1px solid #F0E6D6; }
.mg-row { display: grid; grid-template-columns: 42px 1fr 92px 168px; align-items: center; gap: 10px; padding: 8px 0; border-top: 1px solid var(--fit-border-soft); }
.mg-name { font-size: 13px; font-weight: 700; color: var(--fit-ink); }
.mg-track { position: relative; height: 14px; border-radius: 999px; background: #F1EDE3; }
.mg-band { position: absolute; top: 0; height: 100%; border-radius: 3px; background: var(--fit-primary-soft); border: 1px solid #F0E6D6; }
.mg-fill { position: absolute; top: 2px; height: 10px; border-radius: 999px; background: var(--fit-primary); }
.mg-val { font-size: 13px; font-weight: 700; color: var(--fit-ink); text-align: right; }
.mg-val i { font-style: normal; font-size: 11px; font-weight: 500; color: var(--fit-grey); margin-left: 2px; }
.mg-side { display: flex; align-items: center; justify-content: flex-end; gap: 6px; font-size: 11.5px; }
.mg-verdict { text-align: right; }
.v-BELOW, .v-NOT_STARTED { color: var(--fit-warn); }
.v-IN_RANGE { color: var(--fit-success); }
.v-ABOVE { color: var(--fit-danger); }
.v-NO_PLAN, .v-INSUFFICIENT { color: var(--fit-grey); }
.hl { margin: 0; padding-left: 18px; }
.hl li { font-size: 13px; line-height: 1.85; color: var(--fit-ink-soft); }
.self { margin-top: 14px; padding-top: 10px; border-top: 1px dashed var(--fit-border); }
.note-box { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.note-box.coach { background: var(--fit-primary-soft); border-color: #F0E6D6; }
.note-box + .note-box { margin-top: 10px; }
.note-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.note-tag { padding: 1px 7px; border-radius: 999px; background: var(--fit-primary); color: #fff; font-size: 11px; font-weight: 700; }
.note-tag.me { background: var(--fit-grey); }
.note-text { margin: 0; font-size: 13px; line-height: 1.75; color: var(--fit-ink); white-space: pre-wrap; }
.ck-tools { display: flex; align-items: center; gap: 8px; }
.ck-date { width: auto; min-width: 132px; padding-top: 6px; padding-bottom: 6px; font-size: 12.5px; }
.ck-err { margin-top: 8px; padding: 10px 12px; border-radius: var(--fit-radius-sm); background: var(--fit-warn-soft); border: 1px solid #FDE9C8; display: grid; gap: 3px; }
.ck-err strong { font-size: 13px; color: var(--fit-ink); }
.ck-err span { font-size: 12.5px; line-height: 1.7; color: var(--fit-ink-soft); }
.media-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 10px; margin-top: 10px; }
.media-item { border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); overflow: hidden; background: #F3F0E8; aspect-ratio: 4 / 3; display: flex; align-items: center; justify-content: center; }
.media-item a { display: block; width: 100%; height: 100%; }
.media-item img, .media-item video { display: block; width: 100%; height: 100%; object-fit: contain; background: #F3F0E8; }
.ck-table-wrap { margin-top: 8px; overflow-x: auto; }
.ck-table { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.ck-table th, .ck-table td { padding: 7px 10px; text-align: left; border-bottom: 1px solid var(--fit-border-soft); white-space: nowrap; }
.ck-table th { color: var(--fit-grey); font-weight: 600; background: #FFFDF8; }
.cur-student { display: flex; align-items: center; gap: 12px; margin-top: 14px; padding-top: 14px; border-top: 1px dashed var(--fit-border); }
.stu-avatar {
  width: 46px; height: 46px; border-radius: 50%; flex-shrink: 0; overflow: hidden;
  display: grid; place-items: center; color: #fff; font-weight: 700; font-size: 18px;
  background: linear-gradient(135deg, #10B981, #34D399);
}
.stu-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }
.cur-student-info { min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.cur-student-info strong { font-size: 15px; color: var(--fit-ink); }
.cur-rel-btn { margin-left: auto; flex: 0 0 auto; }
.paused-box { margin-top: 14px; padding-top: 12px; border-top: 1px dashed var(--fit-border); }
.paused-row { display: flex; align-items: center; gap: 10px; padding: 6px 0; font-size: 13px; }
.paused-name { font-weight: 600; color: var(--fit-ink); }
.paused-row .muted { flex: 1; font-size: 12px; }
.cur-student-info .muted { font-size: 12px; line-height: 1.6; }
.pg-chart { display: flex; align-items: flex-end; gap: 10px; margin: 12px 0 4px; padding: 10px 12px 6px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; overflow-x: auto; }
.pg-col { display: flex; flex-direction: column; align-items: center; gap: 4px; min-width: 46px; flex: 0 0 auto; }
.pg-val { font-size: 11px; font-weight: 700; color: var(--fit-ink); white-space: nowrap; }
.pg-track { display: flex; align-items: flex-end; width: 22px; height: 84px; border-radius: 5px; background: #F1EDE3; overflow: hidden; }
.pg-bar { display: block; width: 100%; border-radius: 4px 4px 0 0; background: var(--fit-primary); }
.pg-date { font-size: 10.5px; color: var(--fit-grey); white-space: nowrap; }
.chip { cursor: pointer; background: #fff; }
.chip.on { color: var(--fit-primary-dark); background: var(--fit-primary-soft); border-color: #F0E6D6; font-weight: 600; }
</style>
