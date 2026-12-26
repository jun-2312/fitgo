<template>
  <section class="ui-page" :class="{ 'has-rest-dock': !!rest.itemId }">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">10</span>
        <div>
          <h1>逐组打卡（枢纽）</h1>
          <p class="ui-page-sub">FR-09／FT-10 · API-18、19</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">按计划里的每个动作逐组填重量与次数；同一动作同一组再交一次＝更正，不会重复计数。</p>

    <!-- 恢复日：周历化后休息日不排课，这里给出恢复指引而不是空任务 -->
    <div v-if="isRestDay" class="card rest-card">
      <p class="card-title">今天是恢复日<span class="muted"> · 没有安排训练</span></p>
      <p class="muted">
        第 {{ today?.weekNo || nextWeekNo || 1 }} 周的计划里今天不排课。恢复不是停下——肌肉修复、糖原回填和神经系统调整都在这段时间完成，
        它是下一次训练能继续进步的前提。
      </p>
      <ul class="rest-list">
        <li><strong>想活动一下：</strong>散步、轻松拉伸或泡沫轴放松，自觉强度 RPE 2～3（能完整说句子、不喘、不力竭）。</li>
        <li><strong>睡好与补给：</strong>保证 7～9 小时睡眠，注意补水与蛋白质摄入。</li>
        <li><strong>留意身体信号：</strong>训练后 1～2 天的延迟性酸痛属常见反应；但若是尖锐痛、单侧异常或持续加重，先停止活动并咨询医生或物理治疗师。</li>
      </ul>
      <p class="field-hint">以上为一般性恢复建议，不替代针对你个人伤病或健康状况的专业意见。</p>
      <div class="row mt rest-foot">
        <span v-if="nextTrainDate" class="tag">下次训练：第 {{ nextWeekNo || '—' }} 周 · {{ nextTrainDate }}</span>
        <router-link class="btn btn-ghost" to="/student/today">看整周安排 →</router-link>
      </div>
    </div>

    <!-- 计划窗口外：还没开始或已结束 -->
    <div v-else-if="isOutOfWindow" class="card">
      <p class="card-title">今天不在当前计划的训练周期内</p>
      <p class="muted">
        当前计划周期为 {{ planStartDate || '—' }} 至 {{ planEndDate || '—' }}。
        <template v-if="today && today.trainDate && today.trainDate > (planEndDate || '')">这一周期已结束，可联系教练复盘并进入下一周期。</template>
        <template v-else>计划尚未开始，开始训练后这里会自动显示当天的动作。</template>
      </p>
      <div class="row mt"><router-link class="btn btn-ghost" to="/student/today">看整周安排 →</router-link></div>
    </div>

    <template v-else>
    <div class="card">
      <p class="card-title">本次打卡</p>
      <div v-if="loading" class="muted">正在获取今天的日课…</div>
      <div v-else-if="!scheduleId" class="ui-empty-inline">
        <div class="ui-empty-icon">📅</div>
        <div>
          <strong>今天还没有可打卡的日课</strong>
          <span>需教练先编制并派发计划；已派发但不在今天，请到「今日任务」查看。</span>
        </div>
        <router-link class="btn ui-empty-btn" to="/student/today">去今日任务 →</router-link>
      </div>
      <div v-else class="schedule-strip">
        <span class="tag" v-if="today">第 {{ today.weekNo }} 周 · 第 {{ today.dayNo }} 天</span>
        <span class="tag" v-else>今日日课</span>
        <span class="muted" v-if="today">{{ today.trainDate }}</span>
        <span class="tag tag-warn" v-if="today">{{ label(ScheduleStatusLabel, today.scheduleStatus) }}</span>
        <span v-if="streak > 0" class="tag tag-streak" title="连续打卡天数（暂停期不计断签）">连续打卡 {{ streak }} 天</span>
      </div>
      <div v-if="progressText" class="progress-line">
        <div class="bar"><div class="bar-fill" :style="{ width: progressPct + '%' }"></div></div>
        <span>{{ progressText }}</span>
      </div>
    </div>

    <!-- 未确认接收：打卡在这里被拦住，必须先点一下确认 -->
    <div v-if="needAck" class="card ack-card">
      <p class="card-title">还不能打卡：先确认接收这份计划</p>
      <p class="muted">
        教练已派发<template v-if="today">第 {{ today.weekNo }} 周第 {{ today.dayNo }} 天的日课</template>，共
        {{ exercises.length }} 个动作、{{ totalPlanned }} 组。确认接收后这份计划整个周期的日课都会变为「已确认」，
        后面的训练日不用再点一次。
      </p>
      <div class="row mt ack-actions">
        <button class="btn" :disabled="ackBusy" @click="ackPlan">{{ ackBusy ? '确认中…' : '确认接收这份计划' }}</button>
        <router-link class="btn btn-ghost" to="/student/today">先看计划详情</router-link>
      </div>
      <p class="field-hint">确认前动作可以看，但重量与提交按钮是锁住的——避免练完才发现计划版本不对。</p>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>

    <!-- 有动作明细：一个动作一张卡，按计划组数铺开组次行 -->
    <template v-if="exercises.length">
      <div v-for="(ex, ei) in exercises" :key="ex.itemId" class="card ex-card">
        <div class="ex-head">
          <div class="ex-name">
            <span class="ex-no">{{ ei + 1 }}</span>
            <strong>{{ ex.exerciseName }}</strong>
            <span class="tag" v-if="ex.muscleGroup">{{ ex.muscleGroup }}</span>
            <router-link class="lib-mini-link" :to="{ path: '/student/exercises', query: { keyword: ex.exerciseName } }">动作教学 →</router-link>
          </div>
          <div class="ex-plan">
            <span>计划 <b>{{ ex.planSets }}</b> 组 × <b>{{ ex.planReps }}</b> 次</span>
            <span>强度 <b>{{ ex.intensityPct }}%</b></span>
            <span>间歇 <b>{{ ex.restSec }}s</b></span>
            <span v-if="ex.rpeTarget">目标 RPE <b>{{ ex.rpeTarget }}</b></span>
            <span v-if="ex.expectedDurationSec">约 <b>{{ Math.round(ex.expectedDurationSec / 60) }}</b> 分钟</span>
          </div>
        </div>

        <!-- #9 上次成绩：最近一次同动作（早于今天）的逐组重量×次数，已预填未填写的组 -->
        <div v-if="ex.last" class="last-perf">
          <span class="tag tag-last">上次 {{ ex.last.statDate.slice(5) }}</span>
          <span class="last-sets">{{ lastSetsText(ex.last) }}</span>
          <span class="muted small">已按上次成绩预填未填写的组，可直接修改</span>
        </div>

        <!-- 教练填写的执行提示：热身 / 替代 / 停止条件。没有则不显示，不编造。 -->
        <div v-if="ex.warmup || ex.substitute || ex.stopCondition" class="ex-guide">
          <div v-if="ex.warmup" class="guide-line"><span class="guide-tag guide-warm">热身</span><span>{{ ex.warmup }}</span></div>
          <div v-if="ex.substitute" class="guide-line"><span class="guide-tag guide-sub">替代</span><span>做不了或不适时改为：{{ ex.substitute }}</span></div>
          <div v-if="ex.stopCondition" class="guide-line"><span class="guide-tag guide-stop">停止</span><span>{{ ex.stopCondition }}</span></div>
        </div>

        <div v-if="libTipsOf(ex.exerciseName)" class="ex-tips">
          <div v-if="libTipsOf(ex.exerciseName)!.keyPoints" class="tip-line"><span class="tip-tag">要点</span><span>{{ libTipsOf(ex.exerciseName)!.keyPoints }}</span></div>
          <div v-if="libTipsOf(ex.exerciseName)!.commonMistakes" class="tip-line"><span class="tip-tag tip-tag-warn">易错</span><span>{{ libTipsOf(ex.exerciseName)!.commonMistakes }}</span></div>
          <a v-if="libTipsOf(ex.exerciseName)!.demoUrl" class="tip-link" :href="libTipsOf(ex.exerciseName)!.demoUrl!" target="_blank" rel="noopener">查看教学视频 / 动作示范 ↗</a>
          <router-link class="tip-link" :to="{ path: '/student/exercises', query: { keyword: ex.exerciseName } }">在动作库中查看该动作 →</router-link>
        </div>

        <div class="set-table">
          <div class="set-row set-head-row">
            <span>组次</span><span>重量 kg</span><span>次数</span><span>RPE</span>
            <span title="该组后实际休息秒数，用于核对计划组间歇">间歇 s</span>
            <span title="平板支撑等计时动作填本组实际用时，按次数记录可留空">计时 s</span>
            <span></span>
          </div>
          <div v-for="(r, ri) in ex.rows" :key="ri" class="set-row" :class="{ filled: hasWeight(r.weightKg) }">
            <span class="set-no">第 {{ r.setNo }} 组<em v-if="r.recordId" class="saved-dot" title="这组已保存，再提交会覆盖">已存</em></span>
            <input class="input" v-model.number="r.weightKg" type="number" min="0" max="500" step="2.5"
                   :disabled="needAck" :placeholder="ex.isBodyweight ? '自重填 0' : 'kg'" />
            <input class="input" v-model.number="r.reps" type="number" min="1" max="100" :disabled="needAck" />
            <input class="input" v-model.number="r.rpe" type="number" min="0" max="10" step="0.5" :disabled="needAck" />
            <input class="input" v-model.number="r.restActualSec" type="number" min="0" max="1800" :disabled="needAck"
                   :placeholder="String(ex.restSec || 90)" title="实测组间歇（秒），留空表示未记录" />
            <input class="input" v-model.number="r.durationSec" type="number" min="0" max="3600" :disabled="needAck"
                   placeholder="选填" title="计时动作本组实际用时（秒），如平板支撑；按次数记录可留空" />
            <button class="btn btn-ghost btn-sm" :disabled="needAck || withdrawBusy"
              :title="r.recordId ? '撤回这组已保存的打卡记录' : '从本次填写里移除这组'"
              @click="removeRow(ex, ri)">{{ r.recordId ? '撤回' : '删' }}</button>
          </div>
        </div>

        <div class="ex-actual">
          <label>实际替换动作<span class="muted">（可选）</span></label>
          <input class="input" v-model="ex.actualExercise" maxlength="60" :disabled="needAck"
            placeholder="做不了计划动作时填实际做的，例如：坐姿划船；留空=按计划动作" />
        </div>

        <div class="row mt ex-actions">
          <button class="btn btn-ghost btn-sm" :disabled="needAck" @click="addRow(ex)">增加一组</button>
          <button class="btn btn-ghost btn-sm" :disabled="needAck" @click="fillPlanned(ex)">按计划填满次数与 RPE</button>
          <button class="btn btn-ghost btn-sm" :disabled="needAck" @click="copyFirstWeight(ex)">同动作沿用第 1 组重量</button>
        </div>

        <!-- 组间休息倒计时：按本动作计划里的「间歇秒数」计时，仅本机提醒，不上传 -->
        <div class="rest-row">
          <span class="rest-hint">组间休息 <b>{{ ex.restSec }}</b> 秒（按计划设定的间歇倒计时）</span>
          <button class="btn btn-ghost btn-sm" :disabled="needAck" @click="startRest(ex)">
            {{ isRestActive(ex) ? '重新计时' : '开始休息倒计时' }}
          </button>
        </div>
      </div>

      <p class="field-hint">RPE 是自觉强度 1～10：7 表示「还能再做 3 次左右」，10 表示已到极限。重量留空的组不会提交；「间歇 s」填实测组间歇，「计时 s」供平板支撑等计时动作填本组实际用时，都可选。</p>
      <div class="row submit-row">
        <button class="btn" :disabled="busy || !scheduleId || needAck" @click="submit">{{ busy ? '提交中…' : needAck ? '先确认接收计划' : '提交打卡' }}</button>
        <label class="duration-field">本次训练时长
          <input class="input" v-model.number="durationMin" type="number" min="1" max="600" :disabled="needAck" placeholder="选填" />
          <span>分钟</span>
        </label>
        <span class="muted">本次提交 {{ filledSets.length }} 组，预计容量 {{ volumeKg }} kg</span>
      </div>
    </template>

    <!-- 无动作明细（旧计划）：保留手填兜底 -->
    <div v-else-if="scheduleId && !loading" class="card">
      <p class="card-title">逐组数据<span class="muted"> 这节课没有动作明细，按组手填</span></p>
      <table>
        <thead><tr><th style="width:90px">组号</th><th>重量 kg</th><th>次数</th><th>RPE</th><th style="width:80px"></th></tr></thead>
        <tbody>
          <tr v-for="(s, i) in manualSets" :key="i">
            <td>第 {{ s.setNo }} 组</td>
            <td><input class="input" v-model.number="s.weightKg" type="number" min="0" max="500" /></td>
            <td><input class="input" v-model.number="s.reps" type="number" min="1" max="100" /></td>
            <td><input class="input" v-model.number="s.rpe" type="number" min="0" max="10" /></td>
            <td><button class="btn btn-ghost btn-sm" v-if="manualSets.length > 1" @click="removeManual(i)">删除</button></td>
          </tr>
        </tbody>
      </table>
      <div class="row mt">
        <button class="btn btn-ghost" @click="addManual">增加一组</button>
        <button class="btn" :disabled="busy" @click="submit">{{ busy ? '提交中…' : '提交打卡' }}</button>
      </div>
    </div>

    <div class="card fb-card" :class="{ 'fb-pain-on': !!fb.painParts.trim() }">
      <p class="card-title">训练后反馈 <span class="muted">（给教练：疲劳 / 酸痛 / 疼痛，提交后教练会收到提醒）</span></p>
      <p class="fb-safety">
        <b>安全提示：</b>如出现疼痛，请暂停该动作，必要时咨询专业人士；反馈仅用于教练调整训练安排，不构成医疗诊断或医疗建议。
        填写疼痛部位后，系统会把这条反馈标为「高危」并优先提醒教练。
      </p>
      <div class="fb-grid">
        <label class="fb-field"><span>主观疲劳（1-10）</span>
          <input class="input" type="number" min="1" max="10" v-model.number="fb.fatigue" placeholder="如 7" /></label>
        <label class="fb-field"><span>肌肉酸痛（1-10）</span>
          <input class="input" type="number" min="1" max="10" v-model.number="fb.soreness" placeholder="如 5" /></label>
        <label class="fb-field fb-wide"><span>疼痛部位（有则填，逗号分隔）</span>
          <input class="input" v-model="fb.painParts" maxlength="100" placeholder="如 右膝、下背；没有可留空" /></label>
        <label class="fb-field fb-wide"><span>相关动作（选填，不适发生在哪个动作）</span>
          <select class="input" v-model="fb.exerciseName">
            <option value="">— 不指定 —</option>
            <option v-for="n in todayExerciseNames" :key="n" :value="n">{{ n }}</option>
          </select></label>
        <label class="fb-field fb-wide"><span>补充说明（≤500 字）</span>
          <input class="input" v-model="fb.note" maxlength="500" placeholder="如：深蹲到底时右膝有轻微不适，其他动作正常" /></label>
      </div>
      <p v-if="fb.painParts.trim()" class="fb-pain-warn">
        ⚠ 已填写疼痛部位「{{ fb.painParts.trim() }}」：请先暂停该动作，必要时咨询专业人士；提交后教练会优先处理。
      </p>
      <div class="row mt">
        <button class="btn btn-ghost" :disabled="fbBusy" @click="submitFeedback">{{ fbBusy ? '提交中…' : '提交训练后反馈' }}</button>
        <span v-if="fbHint" class="muted">{{ fbHint }}</span>
      </div>
    </div>

    <div class="card">
      <p class="card-title">训练照片 / 视频 <span class="muted">（可选，可多张）</span></p>
      <p class="muted">
        可以上传多张训练照片或短视频作为本次打卡凭证（一次最多 {{ MAX_MEDIA }} 个，单个文件 ≤ 10 MB，支持 JPG / PNG / GIF / WebP 图片与
        MP4 / MOV / WebM 视频）；不上传也可以正常提交文字打卡。
      </p>
      <input ref="fileInput" class="file-hidden" type="file" accept="image/*,video/*" multiple @change="onPickMedia" />
      <div class="row mt media-actions">
        <button class="btn btn-ghost" :disabled="mediaBusy || mediaList.length >= MAX_MEDIA" @click="pickMedia">
          {{ mediaBusy ? mediaBusyText : (mediaList.length ? '继续添加照片 / 视频' : '选择照片或视频（可多选）') }}
        </button>
        <button v-if="mediaList.length" class="btn btn-ghost" :disabled="mediaBusy" @click="clearMedia">清空</button>
        <span class="muted media-meta">
          已选 {{ mediaList.length }} / {{ MAX_MEDIA }} 个<template v-if="mediaList.length"> · 提交打卡时一并保存</template>
        </span>
      </div>
      <div v-if="mediaList.length" class="media-grid">
        <div v-for="(m, i) in mediaList" :key="m.key || i" class="media-item">
          <img v-if="m.mediaType === 'IMAGE'" :src="m.url" :alt="m.name || '训练照片预览'" />
          <video v-else :src="m.url" controls playsinline preload="metadata"></video>
          <button class="media-del" type="button" title="移除这个凭证" @click="removeMedia(i)">×</button>
          <span class="media-name" :title="(m.name || ('凭证 ' + (i + 1))) + (m.size ? ' · ' + fileSize(m.size) : '')">{{ m.name || ('凭证 ' + (i + 1)) }}</span>
        </div>
      </div>
      <p class="field-hint">文件保存在服务端私有目录，读取地址带时效签名，不会生成永久公开链接；不上传不影响打卡保存。</p>
    </div>
    </template>

    <!-- 组间休息倒计时浮条：固定在底部，滚动到任何动作都能看到剩余时间 -->
    <div v-if="rest.itemId" class="rest-dock" :class="{ 'rest-done': rest.ended }" role="timer" aria-live="polite">
      <div class="rd-bar"><span :style="{ width: restPct + '%' }"></span></div>
      <div class="rd-body">
        <div class="rd-info">
          <b class="rd-name">{{ rest.name }}</b>
          <span class="rd-state">{{ rest.ended ? '休息结束（已响铃 / 震动提醒），可以开始下一组' : rest.running ? '组间休息中 · 切到后台也会继续计时' : '已暂停' }}</span>
        </div>
        <div class="rd-time">{{ mmss(rest.remain) }}</div>
        <div class="rd-actions">
          <template v-if="!rest.ended">
            <button class="btn btn-ghost btn-sm" @click="toggleRest">{{ rest.running ? '暂停' : '继续' }}</button>
            <button class="btn btn-ghost btn-sm" @click="addRest(30)">+30s</button>
          </template>
          <button class="btn btn-sm" @click="stopRest">{{ rest.ended ? '知道了' : '跳过' }}</button>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { api18, api20, api21, removeCheckinSet, uploadCheckinMedia } from '@/api/checkin'
import { api16, api17 } from '@/api/plan'
import { exerciseLibrary, type ExerciseView } from '@/api/exercise'
import { studentLastPerformance, type LastPerformance } from '@/api/progress'
import { submitTrainingFeedback } from '@/api/feedback'
import type {
  CheckinSetDTO, PlanItemView, ScheduleView, SetRecordView, TodayDTO,
} from '@/types/dto'
import { label, ScheduleStatusLabel } from '@/types/enums'

interface Row {
  setNo: number; weightKg: number | string | null; reps: number; rpe: number; recordId?: string
  /** 实测组间歇（秒）与计时动作用时（秒），可选。 */
  restActualSec?: number | string | null; durationSec?: number | string | null
}
interface Ex {
  itemId: string; exerciseName: string; muscleGroup?: string
  planSets: number; planReps: number; intensityPct: number; restSec: number
  warmup?: string; substitute?: string; stopCondition?: string
  rpeTarget?: number; expectedDurationSec?: number
  actualExercise?: string
  isBodyweight: boolean; rows: Row[]
  /** 上次成绩（最近一次早于今天的同动作记录），用于展示与预填。 */
  last?: LastPerformance | null
}

const route = useRoute()
const scheduleId = ref('')
const today = ref<ScheduleView | null>(null)
/** 连续打卡天数：来自汇总快照最新一条，暂停期不计断签。 */
const streak = ref(0)
async function loadStreak() {
  try {
    const r = await api20(1)
    streak.value = r.latest?.streakDays ?? 0
  } catch { /* 连续天数读取失败不影响打卡 */ }
}
const exercises = ref<Ex[]>([])
const manualSets = ref<Array<{ setNo: number; weightKg: number | string | null; reps: number; rpe: number }>>([
  { setNo: 1, weightKg: null, reps: 10, rpe: 7 },
])
interface MediaState { key: string; url: string; name?: string; mediaType: string; size?: number }

const MAX_MEDIA = 9
const loading = ref(true)
const withdrawBusy = ref(false)
const studentId = ref('')
const trainDate = ref('')
const mediaList = ref<MediaState[]>([])
/** 本次训练总时长（分钟，学员实测），随打卡提交写入会话，阶段报告据此核对训练密度。 */
const durationMin = ref<number | string | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const busy = ref(false)
const mediaBusy = ref(false)
const mediaBusyText = ref('上传中…')
const ackBusy = ref(false)
const planReceivedAt = ref('')
const dayType = ref<'TRAIN' | 'REST' | 'OUT_OF_WINDOW' | 'NO_PLAN' | ''>('')
const planStartDate = ref('')
const planEndDate = ref('')
const nextTrainDate = ref('')
const nextWeekNo = ref<number | undefined>(undefined)
/** 只有明确落在计划窗口内的休息日才显示恢复提示；窗口外走另一分支。 */
const isRestDay = computed(() => dayType.value === 'REST')
const isOutOfWindow = computed(() => dayType.value === 'OUT_OF_WINDOW')

/** 自重动作常见（引体、俯卧撑），重量只能填 0，提前在占位符里说清楚。 */
const BODYWEIGHT = ['引体', '俯卧撑', '双杠', '悬垂', '平板', '卷腹', '自重']

const lib = ref<Map<string, ExerciseView>>(new Map())
function libTipsOf(name: string) {
  const e = lib.value.get((name || '').trim())
  if (!e) return null
  if (!e.keyPoints && !e.commonMistakes && !e.demoUrl) return null
  return e
}

const fb = ref<{ fatigue?: number | ''; soreness?: number | ''; painParts: string; exerciseName: string; note: string }>({
  fatigue: '', soreness: '', painParts: '', exerciseName: '', note: '',
})
const todayExerciseNames = computed(() => Array.from(new Set(exercises.value.map(e => e.exerciseName).filter(Boolean))))
const fbBusy = ref(false)
const fbHint = ref('')
async function submitFeedback() {
  fbBusy.value = true
  fbHint.value = ''
  try {
    const num = (v: number | '' | undefined) => (v === '' || v === undefined || v === null ? undefined : Number(v))
    await submitTrainingFeedback({
      fatigue: num(fb.value.fatigue), soreness: num(fb.value.soreness),
      painParts: fb.value.painParts.trim() || undefined, exerciseName: fb.value.exerciseName || undefined,
      note: fb.value.note.trim() || undefined,
    })
    fbHint.value = '已提交，教练端会收到提醒；处理结果会通过站内消息通知你，也可在「身体数据与档案」页查看回复。'
    fb.value = { fatigue: '', soreness: '', painParts: '', exerciseName: '', note: '' }
  } catch (e) {
    fbHint.value = e instanceof Error ? e.message : String(e)
  } finally { fbBusy.value = false }
}

/**
 * 幂等键是内部技术细节，不暴露给用户：进入页面自动生成一次，
 * 提交成功后自动换新，保证「同一批数据只记一遍」而用户完全无感。
 */
let idemKey = newKeyValue()
function newKeyValue(): string {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) return crypto.randomUUID()
  return 'k-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
}

onMounted(async () => {
  exerciseLibrary().then(list => { lib.value = new Map(list.map(e => [e.name, e])) }).catch(() => {})
  loadStreak()
  document.addEventListener('visibilitychange', onRestVisibility)
  const fromQuery = String(route.query.scheduleId || '')
  try {
    const r = await api16()
    today.value = r.schedule
    planReceivedAt.value = r.planReceivedAt || ''
    dayType.value = r.dayType || ''
    planStartDate.value = r.planStartDate || ''
    planEndDate.value = r.planEndDate || ''
    nextTrainDate.value = r.nextTrainDate || ''
    nextWeekNo.value = r.nextWeekNo
    scheduleId.value = fromQuery || (r.schedule ? String(r.schedule.scheduleId) : '')
    trainDate.value = r.schedule?.trainDate || ''
    buildExercises(r.items || [])
    if (scheduleId.value && r.relation?.studentId) {
      studentId.value = String(r.relation.studentId)
      await prefill(r)
    }
    await applyLastPerformance()
  } catch {
    scheduleId.value = fromQuery                  // 今日无课时静默降级
  } finally { loading.value = false }
})

function buildExercises(items: PlanItemView[]) {
  exercises.value = items.map(it => ({
    itemId: String(it.itemId),
    exerciseName: it.exerciseName || '训练动作',
    muscleGroup: it.muscleGroup,
    planSets: it.sets || 3,
    planReps: it.reps || 10,
    intensityPct: it.intensityPct ?? 70,
    restSec: it.restSec ?? 90,
    warmup: it.warmup, substitute: it.substitute, stopCondition: it.stopCondition,
    rpeTarget: it.rpeTarget, expectedDurationSec: it.expectedDurationSec,
    actualExercise: '',
    isBodyweight: BODYWEIGHT.some(k => (it.exerciseName || '').includes(k)),
    rows: Array.from({ length: Math.max(1, it.sets || 3) }, (_, i) => ({
      setNo: i + 1, weightKg: null, reps: it.reps || 10, rpe: it.rpeTarget ?? 7,
    })),
    last: null,
  }))
}

/**
 * #9 上次成绩：每个动作取最近一次（早于今天）的逐组重量 × 次数，
 * 显示在动作卡顶部，并把尚未填写的组（无今日记录、重量为空）按相同组次预填。
 */
async function applyLastPerformance() {
  const names = todayExerciseNames.value
  if (!names.length) return
  try {
    const list = await studentLastPerformance(names)
    const map = new Map(list.map(l => [l.exerciseName, l]))
    for (const ex of exercises.value) {
      const last = map.get(ex.exerciseName)
      if (!last || !last.sets?.length) continue
      ex.last = last
      for (const row of ex.rows) {
        if (row.recordId || hasWeight(row.weightKg)) continue
        const prev = last.sets.find(s => s.setNo === row.setNo)
        if (!prev || prev.weightKg == null) continue
        row.weightKg = Number(prev.weightKg)
        if (prev.reps) row.reps = Number(prev.reps)
      }
    }
  } catch { /* 上次成绩读取失败不影响正常打卡 */ }
}
function fmtKgText(v: number | string | null | undefined): string {
  const n = Number(v)
  if (!Number.isFinite(n)) return '—'
  return Number.isInteger(n) ? String(n) : n.toFixed(1)
}
function lastSetsText(last: LastPerformance): string {
  const parts = last.sets.slice(0, 4).map(s => `${fmtKgText(s.weightKg)}×${s.reps}`)
  const more = last.sets.length > 4 ? ` 等 ${last.sets.length} 组` : ''
  return parts.join(' / ') + more
}

/** 已经打过卡就直接把记录填回来：再交一次是更正，不是新增。 */
async function prefill(r: TodayDTO) {
  const sid = String(r.relation?.studentId || '')
  if (!sid) return
  let rows: SetRecordView[] = []
  try { rows = await api21(sid, r.schedule?.trainDate) } catch { return }
  if (!rows.length) return
  for (const rec of rows) {
    const ex = exercises.value.find(e => String(e.itemId) === String(rec.planExerciseId))
    if (!ex) continue
    let row = ex.rows.find(x => x.setNo === rec.setNo)
    if (!row) { row = { setNo: rec.setNo, weightKg: null, reps: ex.planReps, rpe: 7 }; ex.rows.push(row) }
    row.weightKg = rec.weightKg
    row.reps = rec.reps
    row.rpe = rec.rpe
    if (rec.restActualSec != null) row.restActualSec = rec.restActualSec
    if (rec.durationSec != null) row.durationSec = rec.durationSec
    row.recordId = rec.recordId ? String(rec.recordId) : undefined
    if (rec.actualExercise) ex.actualExercise = rec.actualExercise
  }
  exercises.value.forEach(e => e.rows.sort((a, b) => a.setNo - b.setNo))
  const saved = rows.find(rec => (rec.photoUrls && rec.photoUrls.length) || rec.photoUrl)
  if (saved) {
    const urls = saved.photoUrls && saved.photoUrls.length
      ? saved.photoUrls
      : (saved.photoUrl ? [saved.photoUrl] : [])
    const keys = saved.photoKeys && saved.photoKeys.length
      ? saved.photoKeys
      : (saved.photoKey ? saved.photoKey.split(',').map(k => k.trim()).filter(Boolean) : [])
    mediaList.value = urls.map((url, i) => ({
      key: keys[i] || '',
      url,
      name: urls.length > 1 ? `已上传凭证 ${i + 1}` : '今日已上传的打卡凭证',
      mediaType: /\.(mp4|mov|webm)(\?|$)/i.test(keys[i] || '') ? 'VIDEO' : 'IMAGE',
    }))
  }
  if (rows.length) done('已载入今天的打卡记录，修改后再提交会覆盖对应组')
}

/** 空输入框在 v-model.number 下会变成空字符串，判断「填没填」必须一起处理。 */
function hasWeight(v: number | string | null | undefined): boolean {
  if (v === null || v === undefined || v === '') return false
  const n = Number(v)
  return Number.isFinite(n) && n >= 0
}

/** 实测值可选：空输入与非法值一律不提交，避免把 '' 当成 0 秒写进库。 */
function measured(v: number | string | null | undefined): number | undefined {
  if (v === null || v === undefined || v === '') return undefined
  const n = Number(v)
  return Number.isFinite(n) && n >= 0 ? Math.round(n) : undefined
}
const filledSets = computed<CheckinSetDTO[]>(() => {
  const out: CheckinSetDTO[] = []
  for (const ex of exercises.value) {
    for (const r of ex.rows) {
      if (!hasWeight(r.weightKg)) continue
      out.push({
        setNo: r.setNo,
        weightKg: Number(r.weightKg),
        reps: Number(r.reps) || 0,
        rpe: Number(r.rpe) || 0,
        planExerciseId: ex.itemId,
        exerciseName: ex.exerciseName,
        actualExercise: ex.actualExercise?.trim() || undefined,
        restActualSec: measured(r.restActualSec),
        durationSec: measured(r.durationSec),
      })
    }
  }
  return out
})
const volumeKg = computed(() => Math.round(filledSets.value.reduce((s, x) => s + x.weightKg * x.reps, 0)))
const totalPlanned = computed(() => exercises.value.reduce((s, e) => s + e.planSets, 0))
const progressPct = computed(() => {
  if (!totalPlanned.value) return 0
  return Math.min(100, Math.round((filledSets.value.length / totalPlanned.value) * 100))
})
const progressText = computed(() => {
  if (!exercises.value.length) return ''
  return `已填 ${filledSets.value.length} / ${totalPlanned.value} 组（计划）· 预计容量 ${volumeKg.value} kg`
})

/** 计划未确认接收时锁住录入与提交：确认是打卡的前置条件，不是可跳过的提示。 */
const needAck = computed(() => !!scheduleId.value && today.value?.scheduleStatus === 'PENDING')

async function ackPlan() {
  err.value = ''; ok.value = ''
  if (!scheduleId.value) { fail('今天没有可确认的日课'); return }
  ackBusy.value = true
  try {
    await api17(scheduleId.value)
    if (today.value) today.value.scheduleStatus = 'CONFIRMED'
    planReceivedAt.value = new Date().toISOString()
    done('已确认接收这份计划，可以开始打卡了')
  } catch (e) { fail(e) } finally { ackBusy.value = false }
}

/** 空输入框在 v-model.number 下会变成空字符串，判断「填没填」必须一起处理。 */
function addRow(ex: Ex) {
  const nextNo = Math.max(0, ...ex.rows.map(r => r.setNo)) + 1
  ex.rows.push({ setNo: nextNo, weightKg: null, reps: ex.planReps, rpe: 7 })
}
/** 已保存的组走撤回接口（真正删除并重算统计）；未保存的组只是从本次填写里移除。 */
async function removeRow(ex: Ex, i: number) {
  const row = ex.rows[i]
  if (!row) return
  if (row.recordId) {
    if (!confirm(`撤回第 ${row.setNo} 组已保存的打卡记录？撤回后这组不再计入执行率与容量。`)) return
    err.value = ''; ok.value = ''
    withdrawBusy.value = true
    try {
      const r = await removeCheckinSet(row.recordId)
      ex.rows.splice(i, 1)
      if (!ex.rows.length) ex.rows.push({ setNo: row.setNo, weightKg: null, reps: ex.planReps, rpe: ex.rpeTarget ?? 7 })
      ok.value = `已撤回第 ${row.setNo} 组${r.sessionRemoved ? '（本节课已无剩余记录，日课恢复为待完成）' : ''}；其余已存组保留原组号，可继续补交`
    } catch (e) { fail(e) } finally { withdrawBusy.value = false }
    return
  }
  if (ex.rows.length <= 1) return
  ex.rows.splice(i, 1)
  ex.rows.forEach((r, idx) => { r.setNo = idx + 1 })
}
/** 次数与 RPE 可以按计划一把填好；重量只有学员自己知道，绝不代填。目标 RPE 由教练设定，没有则用通用值 7。 */
function fillPlanned(ex: Ex) {
  const target = ex.rpeTarget ?? 7
  ex.rows.forEach(r => { r.reps = ex.planReps; r.rpe = target })
}
function copyFirstWeight(ex: Ex) {
  const first = ex.rows[0]?.weightKg
  if (!hasWeight(first)) { fail('第 1 组还没填重量'); return }
  ex.rows.forEach(r => { if (!hasWeight(r.weightKg)) r.weightKg = Number(first) })
}
function addManual() { manualSets.value.push({ setNo: manualSets.value.length + 1, weightKg: null, reps: 10, rpe: 7 }) }
function removeManual(i: number) {
  manualSets.value.splice(i, 1)
  manualSets.value.forEach((s, idx) => { s.setNo = idx + 1 })
}

async function submit() {
  err.value = ''; ok.value = ''
  if (!scheduleId.value) { fail('今天还没有可打卡的日课，请先到「今日任务」查看'); return }
  if (needAck.value) { fail('请先在上面点「确认接收这份计划」，再提交打卡'); return }
  const sets: CheckinSetDTO[] = exercises.value.length
    ? filledSets.value
    : manualSets.value
        .filter(s => hasWeight(s.weightKg))
        .map(s => ({ setNo: s.setNo, weightKg: Number(s.weightKg), reps: Number(s.reps), rpe: Number(s.rpe) }))
  const empty = exercises.value.length
    ? exercises.value.some(e => e.rows.every(r => !hasWeight(r.weightKg)))
    : false
  if (!sets.length) { fail('还没有填任何一组的重量（自重动作填 0）'); return }
  if (empty && !confirm('有动作一组都没填重量，这些动作不会计入本次打卡。仍要提交吗？')) return
  const photoKeys = mediaList.value.map(m => m.key).filter(Boolean)
  const payloadSets: CheckinSetDTO[] = photoKeys.length
    ? sets.map(s => ({ ...s, photoKey: photoKeys.join(',') }))
    : sets
  const dm = measured(durationMin.value)
  if (dm !== undefined && (dm < 1 || dm > 600)) { fail('训练总时长请填 1–600 分钟'); return }
  busy.value = true
  try {
    const r = await api18({ scheduleId: scheduleId.value, idempotencyKey: idemKey,
      sets: payloadSets, durationMin: dm })
    done(`打卡成功：${sets.length} 组，训练容量 ${r.volumeKg} kg，${(r.plannedSets ?? 0) > 0 ? '执行率 ' + r.executionRate + '%' : '自由训练（当日无派发计划）'}`)
    idemKey = newKeyValue()                       // 下一批数据用新键
    mediaList.value = []                          // 凭证已随本次打卡保存
    await refreshSavedIds()                       // 重新拉取已存标记，刚提交的组可以直接撤回
    loadStreak()                                  // 刷新连续打卡天数
  } catch (e) {
    const msg = e instanceof Error ? e.message : String(e)
    if (msg.includes('已提交')) { done('这批数据刚提交过，教练端可见；改动后可直接再交一次'); idemKey = newKeyValue() }
    else fail(e)
  } finally { busy.value = false }
}

/** 提交后用服务端返回的记录主键刷新「已存」标记，避免重复撤回或撤回错组。 */
async function refreshSavedIds() {
  if (!studentId.value) return
  try {
    const rows = await api21(studentId.value, trainDate.value || undefined)
    for (const rec of rows) {
      const ex = exercises.value.find(e => String(e.itemId) === String(rec.planExerciseId))
      if (!ex) continue
      const row = ex.rows.find(r => r.setNo === rec.setNo)
      if (row) row.recordId = rec.recordId ? String(rec.recordId) : undefined
      if (rec.actualExercise) ex.actualExercise = rec.actualExercise
    }
  } catch { /* 刷新已存标记失败不影响本次打卡结果 */ }
}

function pickMedia() {
  if (mediaBusy.value || mediaList.value.length >= MAX_MEDIA) return
  fileInput.value?.click()
}

async function onPickMedia(e: Event) {
  const input = e.target as HTMLInputElement
  const files = Array.from(input.files || [])
  input.value = ''                               // 允许重复选择同一文件
  if (!files.length) return
  err.value = ''; ok.value = ''
  const room = MAX_MEDIA - mediaList.value.length
  if (room <= 0) { fail(`一次最多保留 ${MAX_MEDIA} 个照片或视频`); return }
  const picked = files.slice(0, room)
  const overflow = files.length > room
  const skipped: string[] = []
  let uploaded = 0
  mediaBusy.value = true
  try {
    for (let i = 0; i < picked.length; i++) {
      const file = picked[i]
      if (file.size > 10 * 1024 * 1024) { skipped.push(`「${file.name}」超过 10 MB`); continue }
      mediaBusyText.value = picked.length > 1 ? `上传中 ${i + 1}/${picked.length}…` : '上传中…'
      try {
        const r = await uploadCheckinMedia(file)
        mediaList.value.push({
          key: r.key,
          url: r.url,
          name: r.name || file.name,
          mediaType: r.mediaType || (file.type.startsWith('video/') ? 'VIDEO' : 'IMAGE'),
          size: r.size ?? file.size,
        })
        uploaded++
      } catch (err2) {
        skipped.push(`「${file.name}」上传失败：${err2 instanceof Error ? err2.message : String(err2)}`)
      }
    }
    if (skipped.length) {
      fail(`已上传 ${uploaded} 个；${skipped.join('；')}`)
    } else if (overflow) {
      done(`已上传 ${uploaded} 个，最多保留 ${MAX_MEDIA} 个照片或视频（多出的文件已忽略）`)
    } else {
      done(`已上传 ${uploaded} 个，提交打卡时会一并保存`)
    }
  } finally {
    mediaBusy.value = false
    mediaBusyText.value = '上传中…'
  }
}

function removeMedia(i: number) { mediaList.value.splice(i, 1) }
function clearMedia() { if (!mediaBusy.value) mediaList.value = [] }

function fileSize(n: number): string {
  if (n >= 1024 * 1024) return (n / 1024 / 1024).toFixed(1) + ' MB'
  return Math.max(1, Math.round(n / 1024)) + ' KB'
}

const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }

/**
 * 组间休息倒计时（本机计时，不写入服务端）：
 * 按当前动作计划里的「间歇 restSec」开始倒计时，支持暂停/继续、+30s、跳过，
 * 结束用响铃 + 轻震动提醒，不影响打卡数据。
 * 计时始终以 restEndAt 时间戳为准：切到后台被浏览器节流 / 锁屏后，
 * 回到页面时由 visibilitychange 立即按时间戳校正剩余秒数，不会多算也不会漏响铃。
 */
interface RestState { itemId: string; name: string; remain: number; total: number; running: boolean; ended: boolean }
const rest = reactive<RestState>({ itemId: '', name: '', remain: 0, total: 0, running: false, ended: false })
let restEndAt = 0
let restTicker: ReturnType<typeof setInterval> | undefined
let audioCtx: AudioContext | undefined
let beeped = false

/** 在用户点击（开始休息）的同一手势里创建/恢复 AudioContext，后台到点才能放响铃。 */
function unlockAudio() {
  try {
    const AC = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
    if (!AC) return
    if (!audioCtx) audioCtx = new AC()
    if (audioCtx.state === 'suspended') void audioCtx.resume()
  } catch { /* 浏览器不支持音频时忽略，仍保留震动与浮条提示 */ }
}
function ringRest() {
  if (beeped) return
  beeped = true
  try {
    if (audioCtx) {
      const now = audioCtx.currentTime
      for (let i = 0; i < 2; i++) {
        const osc = audioCtx.createOscillator()
        const gain = audioCtx.createGain()
        osc.type = 'sine'
        osc.frequency.value = 880
        const t = now + i * 0.36
        gain.gain.setValueAtTime(0.0001, t)
        gain.gain.exponentialRampToValueAtTime(0.22, t + 0.02)
        gain.gain.exponentialRampToValueAtTime(0.0001, t + 0.26)
        osc.connect(gain)
        gain.connect(audioCtx.destination)
        osc.start(t)
        osc.stop(t + 0.28)
      }
    }
  } catch { /* 音频被拦截时忽略 */ }
  if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
    try { navigator.vibrate([200, 100, 200]) } catch { /* 震动不可用时忽略 */ }
  }
}
function clearRestTicker() {
  if (restTicker) { clearInterval(restTicker); restTicker = undefined }
}
function startRest(ex: Ex) {
  unlockAudio()
  const sec = Math.max(5, Math.min(600, Math.round(Number(ex.restSec) || 60)))
  rest.itemId = ex.itemId
  rest.name = ex.exerciseName
  rest.total = sec
  rest.remain = sec
  rest.running = true
  rest.ended = false
  beeped = false
  restEndAt = Date.now() + sec * 1000
  clearRestTicker()
  restTicker = setInterval(tickRest, 250)
}
function tickRest() {
  if (!rest.running && !rest.ended) return
  if (rest.ended) return
  const left = Math.max(0, Math.ceil((restEndAt - Date.now()) / 1000))
  rest.remain = left
  if (left <= 0) {
    rest.running = false
    rest.ended = true
    rest.remain = 0
    clearRestTicker()
    ringRest()
  }
}
/** 切回前台时立即按时间戳对一次表：后台期间即使定时器被节流，也能立刻结束并响铃。 */
function onRestVisibility() {
  if (typeof document !== 'undefined' && document.visibilityState === 'visible' && rest.itemId && rest.running) {
    tickRest()
  }
}
function toggleRest() {
  if (rest.ended) return
  unlockAudio()
  if (rest.running) {
    rest.remain = Math.max(0, Math.ceil((restEndAt - Date.now()) / 1000))
    rest.running = false
    clearRestTicker()
  } else {
    rest.running = true
    restEndAt = Date.now() + rest.remain * 1000
    clearRestTicker()
    restTicker = setInterval(tickRest, 250)
  }
}
function addRest(sec: number) {
  if (rest.ended) return
  const next = Math.min(3600, rest.remain + sec)
  rest.total = Math.max(rest.total, next)
  rest.remain = next
  if (rest.running) restEndAt += sec * 1000
}
function stopRest() {
  clearRestTicker()
  rest.itemId = ''
  rest.name = ''
  rest.remain = 0
  rest.total = 0
  rest.running = false
  rest.ended = false
  beeped = false
}
function isRestActive(ex: Ex) { return rest.itemId === ex.itemId }
const restPct = computed(() => (rest.total > 0 ? Math.max(0, Math.min(100, Math.round((rest.remain / rest.total) * 100))) : 0))
function mmss(sec: number) {
  const s = Math.max(0, Math.round(sec))
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
}
onBeforeUnmount(() => {
  clearRestTicker()
  document.removeEventListener('visibilitychange', onRestVisibility)
  try { if (audioCtx && audioCtx.state !== 'closed') void audioCtx.close() } catch { /* 忽略关闭失败 */ }
})
</script>

<style scoped>
.ack-card { border: 1px solid #F5C36B; background: #FFFBF2; }
.ack-card .card-title { color: #92560B; }
.ack-actions { gap: 10px; flex-wrap: wrap; }
.rest-card { border: 1px solid #B7E4D4; background: #F4FBF8; }
.rest-card .card-title { color: #0F6B4F; }
.rest-list { margin: 12px 0 4px; padding-left: 20px; color: var(--fit-ink); font-size: 13px; line-height: 1.9; }
.rest-list strong { color: #0F6B4F; }
.rest-foot { align-items: center; gap: 12px; flex-wrap: wrap; }
.progress-line { display: flex; align-items: center; gap: 12px; margin-top: 12px; font-size: 12px; color: var(--fit-grey); }
.bar { flex: 1; height: 6px; border-radius: 999px; background: #FFF1E9; overflow: hidden; }
.bar-fill { height: 100%; background: linear-gradient(90deg, #FF7A45, #FFA07A); transition: width .2s; }

.ex-card { padding-bottom: 14px; }
.ex-head { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 10px; }
.ex-name { display: flex; align-items: center; gap: 8px; font-size: 15px; }
.lib-mini-link { margin-left: auto; font-size: 12px; font-weight: 600; color: var(--fit-primary-dark); text-decoration: none; white-space: nowrap; }
.lib-mini-link:hover { text-decoration: underline; }
.ex-no { display: inline-grid; place-items: center; width: 20px; height: 20px; border-radius: 6px;
  background: var(--fit-primary-soft); color: var(--fit-primary-dark); font-size: 12px; font-weight: 700; }
.ex-plan { display: flex; gap: 14px; font-size: 12px; color: var(--fit-grey); flex-wrap: wrap; }
.ex-plan b { color: var(--fit-ink); }

.ex-guide { margin-top: 12px; padding: 10px 12px; background: var(--fit-bg); border-radius: var(--fit-radius-sm);
  display: flex; flex-direction: column; gap: 6px; }
.guide-line { display: flex; gap: 8px; align-items: flex-start; font-size: 12px; line-height: 1.6; color: var(--fit-ink-soft); }
.guide-tag { flex: 0 0 auto; font-size: 11px; font-weight: 700; padding: 1px 8px; border-radius: 999px; }
.guide-warm { background: #FEF3C7; color: #92400E; }
.guide-sub { background: #FFE4D2; color: #C93D0B; }
.guide-stop { background: #FEE2E2; color: #991B1B; }

.set-table { margin-top: 12px; display: flex; flex-direction: column; gap: 6px; }
.set-table { overflow-x: auto; }
.set-row { display: grid; grid-template-columns: 76px 1fr 1fr 1fr 1fr 1fr 48px; gap: 8px; align-items: center; min-width: 660px; }
.set-head-row { font-size: 12px; color: var(--fit-grey); }
.set-row .input { margin: 0; }
.set-row.filled .set-no { color: var(--fit-primary-dark); font-weight: 700; }
.set-no { font-size: 13px; color: var(--fit-ink); }
.saved-dot { display: inline-block; margin-left: 4px; padding: 0 4px; border-radius: 4px; font-style: normal;
  font-size: 10px; font-weight: 600; background: var(--fit-success-soft); color: var(--fit-success); }
.ex-actual { margin-top: 10px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.ex-actual label { flex: 0 0 auto; font-size: 12px; color: var(--fit-ink-soft); }
.ex-actual .input { flex: 1 1 240px; margin: 0; }
.ex-actual label .muted { color: var(--fit-grey); }
.ex-actions { gap: 8px; flex-wrap: wrap; margin-top: 10px; }
.submit-row { margin: 4px 0 16px; align-items: center; gap: 14px; flex-wrap: wrap; }
.duration-field { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; color: var(--fit-ink-soft); }
.duration-field .input { width: 88px; margin: 0; }
.field-hint { font-size: 12px; color: var(--fit-grey); margin: 0 0 10px; line-height: 1.6; }
.file-hidden { display: none; }
.media-actions { align-items: center; gap: 10px; flex-wrap: wrap; }
.media-meta { font-size: 12px; line-height: 1.6; }
.media-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(132px, 1fr)); gap: 10px; margin: 12px 0 10px; }
.media-item { position: relative; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm);
  overflow: hidden; background: #F3F0E8; }
.media-item img, .media-item video { display: block; width: 100%; height: 112px; object-fit: cover; background: #F3F0E8; }
.media-item video { object-fit: contain; }
.media-del { position: absolute; top: 4px; right: 4px; width: 22px; height: 22px; border-radius: 50%; border: 0;
  background: rgba(17, 24, 39, .62); color: #fff; font-size: 14px; line-height: 1; cursor: pointer; display: grid; place-items: center; }
.media-del:hover { background: rgba(17, 24, 39, .82); }
.media-name { display: block; padding: 4px 6px; font-size: 11px; color: var(--fit-grey);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
@media (max-width: 640px) {
  .set-row { grid-template-columns: 64px 1fr 1fr 1fr 1fr 1fr 40px; gap: 6px; }
}

.ex-tips { margin-top: 8px; padding: 8px 10px; border-radius: 10px; background: #FFF9F3; border: 1px dashed #FFD2BF; display: grid; gap: 4px; }
.tip-line { display: flex; gap: 6px; align-items: flex-start; font-size: 12px; line-height: 1.6; color: var(--fit-ink-soft); }
.tip-tag { flex: none; font-size: 11px; font-weight: 700; color: var(--fit-primary-dark); background: #FFE8DC; border-radius: 999px; padding: 1px 7px; }
.tip-tag-warn { color: #92400E; background: #FEF3C7; }
.tip-link { font-size: 12px; font-weight: 600; color: var(--fit-primary-dark); text-decoration: none; }
.tip-link:hover { text-decoration: underline; }
.fb-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 10px 14px; }
.fb-field { display: flex; flex-direction: column; gap: 5px; font-size: 12.5px; color: var(--fit-grey); }
.fb-field.fb-wide { grid-column: span 2; }
.fb-card.fb-pain-on { border-color: #FDA29B; box-shadow: 0 0 0 2px rgba(217, 45, 32, .08); }
.fb-safety { margin: 0 0 10px; padding: 8px 10px; border-radius: 8px; background: #FEF3F2; border: 1px dashed #FDA29B;
  font-size: 12px; line-height: 1.65; color: #912018; }
.fb-pain-warn { margin: 10px 0 0; padding: 8px 10px; border-radius: 8px; background: #FEF3F2; border: 1px solid #FDA29B;
  font-size: 12px; line-height: 1.6; color: #912018; font-weight: 600; }
.tag-streak { background: #FFF4E5; color: #B54708; border-color: #F5C36B; }
.last-perf { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin: 0 0 10px; padding: 7px 10px;
  border-radius: 10px; background: #FAF8F2; border: 1px dashed var(--fit-border); }
.tag-last { background: #E8F1FF; color: #2B5CA8; border-color: #BFD6FA; }
.last-sets { font-size: 12.5px; font-weight: 700; color: var(--fit-ink); }
@media (max-width: 640px) { .fb-field.fb-wide { grid-column: span 1; } }

.rest-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap;
  margin-top: 8px; padding: 8px 10px; border-radius: var(--fit-radius-sm); background: var(--fit-bg); }
.rest-hint { font-size: 12px; color: var(--fit-grey); }
.rest-hint b { color: var(--fit-ink); }
.has-rest-dock { padding-bottom: 96px; }
.rest-dock { position: fixed; left: 50%; bottom: 18px; transform: translateX(-50%); width: min(560px, calc(100vw - 24px));
  z-index: 60; background: #fff; border: 1px solid #F5D9C7; border-radius: 14px;
  box-shadow: 0 10px 28px rgba(17, 24, 39, .16); overflow: hidden; }
.rest-dock.rest-done { border-color: #B7E4D4; }
.rd-bar { height: 4px; background: #FFF1E9; }
.rd-bar span { display: block; height: 100%; background: linear-gradient(90deg, #FF7A45, #FFA07A); transition: width .25s linear; }
.rest-done .rd-bar span { background: #12B76A; }
.rd-body { display: flex; align-items: center; gap: 12px; padding: 10px 14px; }
.rd-info { display: flex; flex-direction: column; gap: 2px; min-width: 0; flex: 1; }
.rd-name { font-size: 13px; color: var(--fit-ink); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.rd-state { font-size: 11.5px; color: var(--fit-grey); }
.rd-time { font-size: 26px; font-weight: 800; letter-spacing: .5px; color: var(--fit-primary-dark);
  font-variant-numeric: tabular-nums; line-height: 1; }
.rest-done .rd-time { color: #027A48; }
.rd-actions { display: flex; gap: 6px; flex-wrap: wrap; justify-content: flex-end; }
@media (max-width: 520px) {
  .rd-body { flex-wrap: wrap; gap: 8px 10px; }
  .rd-info { flex-basis: 100%; }
  .rd-time { flex: 1; }
}
</style>