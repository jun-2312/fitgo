<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">14</span>
        <div>
          <h1>阶段报告</h1>
          <p class="ui-page-sub">FR-13 · API-26</p>
        </div>
      </div>
      <span class="ui-page-role">通用</span>
    </header>
    <p class="ui-page-note">
      报告按训练周期汇总出勤、执行率与各肌群的周组数；每项的口径与读法收在「?」或「口径」按钮里，点开再看。
    </p>

    <div v-if="loading" class="card"><span class="muted">正在加载报告…</span></div>
    <div v-else-if="!relationId" class="card">
      <div class="ui-empty-inline">
        <div class="ui-empty-icon">📊</div>
        <div><strong>还没有进行中的指导关系</strong><span>绑定教练并由教练派发计划、完成打卡后，系统会按周期生成报告。</span></div>
        <router-link class="btn ui-empty-btn" to="/student/coaches">去找教练 →</router-link>
      </div>
    </div>

    <template v-else-if="report">
      <div class="card">
        <div class="apply-head">
          <p class="card-title">我的阶段报告<span class="muted" v-if="cycleNo"> · 第 {{ cycleNo }} 周期</span></p>
          <div class="head-actions">
            <ExplainDialog label="口径说明" title="阶段报告口径说明">
              <p><b>观察窗口</b> {{ report.windowStart }} ~ {{ report.windowEnd }}，共 {{ report.weeks }} 个自然周（含本周进行中）。周组数 = 窗口内总组数 ÷ {{ report.weeks }}，这样停训周也会被摊进平均值。</p>
              <p v-if="report.ruleBasis"><b>区间怎么来的</b> {{ report.ruleBasis }}——基准取自群体研究，再按你的训练水平、目标与关节情况调整，不是给所有人同一把尺子。</p>
              <p v-if="report.dataSufficient === false"><b>暂不判定</b> {{ report.withheldNote }}</p>
              <p><b>有效组</b> 一条打卡记录 = 1 组，RPE ≥ 6 才计入；RPE &lt; 6 视为热身不计。</p>
              <p v-if="report.disclaimer">{{ report.disclaimer }}</p>
            </ExplainDialog>
            <button class="btn btn-sm" @click="exportPdf" title="在打印对话框里把目标打印机选为「另存为 PDF」即可导出存档">导出 PDF</button>
            <button class="btn btn-ghost btn-sm" @click="load">刷新</button>
          </div>
        </div>
        <p class="win-line">
          观察窗口 {{ report.windowStart }} ~ {{ report.windowEnd }} · 共 {{ report.weeks }} 个自然周（含本周）
        </p>
        <div v-if="report.dataSufficient === false" class="notice-line slim">
          <span class="notice-tag">暂不判定</span>窗口样本不足，暂不下剂量结论；详见「口径说明」。
        </div>

        <div class="metric-grid">
          <div v-for="m in report.metrics" :key="m.key" class="metric" :class="'tone-' + m.tone">
            <div class="metric-top">
              <span class="metric-label">{{ m.label }}</span>
              <span v-if="m.tone === 'warn'" class="metric-tag warn">需关注</span>
              <span v-else-if="m.tone === 'good'" class="metric-tag good">良好</span>
            </div>
            <div class="metric-value">{{ m.value }}<i v-if="m.unit">{{ m.unit }}</i></div>
            <div v-if="m.parts && m.parts.length" class="metric-parts">
              <span v-for="p in m.parts.slice(0, 6)" :key="p.label" class="mp-chip" :class="p.tone ? 'tone-' + p.tone : ''">
                <template v-if="m.key === 'coverage'">{{ p.label }}·{{ p.value }}</template>
                <template v-else>{{ p.label }} {{ p.value }}{{ p.unit }}</template>
              </span>
            </div>
            <div v-if="m.percent !== undefined && m.percent !== null" class="metric-bar">
              <span :style="{ width: clamp(m.percent) + '%' }"></span>
            </div>
            <div class="metric-foot">
              <ExplainDialog :title="m.label + ' · 口径说明'">
                <p><b>怎么算</b> {{ m.explain }}</p>
                <p><b>怎么读</b> {{ m.note }}</p>
                <div v-if="m.parts && m.parts.length" class="mp-list">
                  <p v-if="m.key === 'coverage'"><b>各部位明细</b>（已打卡 {{ m.value }} {{ m.unit }}）</p>
                  <p v-else><b>按肌群拆分</b>（合计 {{ m.value }} {{ m.unit }}）</p>
                  <div v-for="p in m.parts" :key="p.label" class="mp-row">
                    <span class="mp-label">{{ p.label }}</span>
                    <b class="mp-val" :class="p.tone ? 'tone-' + p.tone : ''">{{ p.value }}<template v-if="p.unit"> {{ p.unit }}</template></b>
                    <small v-if="p.note">{{ p.note }}</small>
                  </div>
                </div>
              </ExplainDialog>
            </div>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="apply-head">
          <p class="card-title">每块肌肉每周练了几组</p>
          <ExplainDialog label="口径说明" title="每块肌肉每周练了几组">
            <p>这是判断「部位练够没有」的指标。累计容量做不到这件事：深蹲一组顶卧推好几组，跨部位不可比。</p>
            <p><b>有效组</b> 一条打卡记录 = 1 组，RPE ≥ 6 才计入；RPE &lt; 6 视为热身不计。</p>
            <p><b>参考区间</b> 蓝色色带是该学员按水平、目标与关节情况调整后的每周组数区间；柱条落在带内即「在参考区间内」。</p>
          </ExplainDialog>
        </div>
        <div class="mg-legend">
          <span><i class="sw fill"></i>本周均有效组</span>
          <span><i class="sw band"></i>参考区间</span>
        </div>

        <div v-for="m in report.muscles" :key="m.muscle" class="mg-row">
          <span class="mg-name">{{ m.muscle }}</span>
          <div class="mg-track">
            <div class="mg-band" :style="bandStyle(m)"></div>
            <div class="mg-fill" :class="{ under: m.verdict === 'BELOW' }" :style="{ width: barWidth(m.weeklySets) }"></div>
          </div>
          <span class="mg-val">{{ fmt1(m.weeklySets) }}<i>组/周</i></span>
          <span class="mg-side">
            <span class="mg-verdict" :class="'v-' + m.verdict">{{ m.verdictText }}</span>
            <ExplainDialog icon label="?" :title="m.muscle + ' · 口径与区间依据'">
              <p><b>怎么算</b> {{ m.explain }}</p>
              <p v-if="m.volumeKg > 0"><b>该部位累计容量</b> {{ m.volumeKg }} kg（只反映这一肌群做了多少功，不跨部位比较）</p>
              <p v-if="m.rangeBasis"><b>区间依据</b> {{ m.rangeBasis }}</p>
            </ExplainDialog>
          </span>
        </div>

        <p v-if="!report.muscles.length" class="muted">本周期还没有能归属到肌群的训练记录。</p>
        <p v-if="report.unmappedSets > 0" class="mg-note">
          另有 {{ report.unmappedSets }} 组因早期记录缺动作信息无法归属肌群，已单列，不参与判定。
        </p>
      </div>

      <div class="card">
        <div class="apply-head">
          <p class="card-title">出勤日历</p>
          <ExplainDialog label="日历怎么读" title="出勤日历口径">
            <p>每格一天，按周一到周日排列。实练组数达到当天计划组数才算完成。</p>
            <p>缺卡表示当天有排课但没有记录；计划外表示当天没有排课但有训练记录。</p>
          </ExplainDialog>
        </div>
        <div class="cal">
          <div class="cal-head">
            <span v-for="d in WEEK" :key="d">{{ d }}</span>
          </div>
          <div class="cal-grid">
            <span
              v-for="d in report.days"
              :key="d.statDate"
              class="cal-cell"
              :class="'s-' + d.state"
              :title="cellTip(d)"
              role="img"
              :aria-label="cellTip(d)"
            ></span>
          </div>
        </div>
        <div class="cal-legend">
          <span><i class="lg s-DONE"></i>完成</span>
          <span><i class="lg s-PARTIAL"></i>部分完成</span>
          <span><i class="lg s-MISSED"></i>缺卡</span>
          <span><i class="lg s-EXTRA"></i>计划外加练</span>
          <span><i class="lg s-REST"></i>休息日</span>
          <span><i class="lg s-PAUSED"></i>暂停豁免</span>
          <span><i class="lg s-FUTURE"></i>未到</span>
        </div>
      </div>

      <div class="card">
        <p class="card-title">教练批注</p>
        <div v-if="report.coachNote" class="note-box coach">
          <div class="note-head">
            <span class="note-tag">教练</span>
            <span class="muted">{{ report.coachNote.createdAt }}</span>
          </div>
          <p class="note-text">{{ report.coachNote.content }}</p>
          <p class="muted small">教练判断优先于上面的自动观察；有冲突时按这条执行。</p>
        </div>
        <div v-else class="ui-empty-inline">
          <div class="ui-empty-icon">✍️</div>
          <div><strong>教练还没有批注</strong>
            <span>上面的结论是系统按规则生成的观察，只反映记录，不等于教练判断。</span></div>
        </div>
      </div>

      <div v-if="report.conclusion" class="card">
        <p class="card-title">教练周期复盘结论</p>
        <div class="note-box coach">
          <p class="note-text">{{ report.conclusion }}</p>
        </div>
        <p class="muted small">教练在本周期复盘时写下的结论，是下一周期计划调整的依据；与教练批注一起看。</p>
      </div>

      <div class="card">
        <p class="card-title">我这一期的感受</p>
        <p class="card-sub">
          疲劳、酸痛、睡眠与疼痛只有你自己知道；填了教练才能区分「练不动」是计划太重还是没恢复。
        </p>

        <button class="how-toggle" :aria-expanded="showAnchor" @click="showAnchor = !showAnchor">
          <span>{{ showAnchor ? '收起对照说明' : '怎么填 1–10？' }}</span>
          <span class="how-arrow">{{ showAnchor ? '▲' : '▼' }}</span>
        </button>
        <div v-if="showAnchor" class="anchor-panel">
          <p class="anchor-intro">
            分数没有统一标准，请用下面「身体表现出来的样子」选最接近的一档，不要凭心情打分。
            这和训练时填 RPE 是同一个思路：看行为，不看感觉的名字。
          </p>
          <div class="anchor-grid">
            <div class="anchor-block">
              <p class="anchor-title">主观疲劳 · 看全身状态</p>
              <table class="anchor-table">
                <tbody>
                  <tr v-for="r in FATIGUE_ANCHORS" :key="r.score">
                    <td class="anchor-score">{{ r.score }}</td>
                    <td>{{ r.text }}</td>
                  </tr>
                </tbody>
              </table>
              <p class="anchor-tip">小技巧：用「还能不能说完整句子」辅助——能正常聊天约 3–4，只能蹦短句约 7，说不出话接近 9–10。</p>
            </div>
            <div class="anchor-block">
              <p class="anchor-title">肌肉酸痛 · 看局部肌肉</p>
              <table class="anchor-table">
                <tbody>
                  <tr v-for="r in SORENESS_ANCHORS" :key="r.score">
                    <td class="anchor-score">{{ r.score }}</td>
                    <td>{{ r.text }}</td>
                  </tr>
                </tbody>
              </table>
              <p class="anchor-tip alert">
                酸痛是肌腹的钝胀、活动后缓解。若出现<u>单侧锐痛、关节刺痛、夜间静息痛、持续加重或伴麻木无力</u>，
                不要打分——暂停相关动作、写进下方「想说的」并告知教练，找合格专业人员确认。
              </p>
            </div>
          </div>
          <p class="anchor-foot">以上为教学用的行为对照，不是医学量表；不同人群是否适用需由专业人员复核。</p>
        </div>

        <div class="grid">
          <div class="field"><label>主观疲劳（1–10）</label>
            <input class="input" type="number" min="1" max="10" v-model.number="form.fatigue" placeholder="例如 7" /></div>
          <div class="field"><label>肌肉酸痛（1–10）</label>
            <input class="input" type="number" min="1" max="10" v-model.number="form.soreness" placeholder="例如 5" /></div>
          <div class="field"><label>平均睡眠（小时）</label>
            <input class="input" type="number" min="0" max="24" step="0.5" v-model.number="form.sleepHours" placeholder="例如 7" /></div>
          <div class="field"><label>疼痛部位（可多写）</label>
            <input class="input" v-model="form.painParts" placeholder="例如：右膝、下背" />
            <p class="field-warn">锐痛 / 夜间痛请填文字并告知教练，不要算进酸痛。</p>
          </div>
        </div>
        <div class="field mt"><label>想说的</label>
          <input class="input" v-model="form.content" maxlength="500" placeholder="例如：周三深蹲后右膝有点酸，组间休息够用" /></div>
        <button class="btn mt" :disabled="saving" @click="submitFeedback">{{ saving ? '提交中…' : '提交本期反馈' }}</button>
        <p v-if="okMsg" class="ok-line">{{ okMsg }}</p>

        <div v-if="report.selfReports && report.selfReports.length" class="self-list">
          <p class="card-sub">已提交的记录</p>
          <div v-for="s in report.selfReports" :key="s.feedbackId" class="note-box">
            <div class="note-head">
              <span class="note-tag me">我</span><span class="muted">{{ s.createdAt }}</span>
            </div>
            <p class="note-text">
              <span v-if="s.fatigue">疲劳 {{ s.fatigue }} · </span>
              <span v-if="s.soreness">酸痛 {{ s.soreness }} · </span>
              <span v-if="s.sleepHours">睡眠 {{ s.sleepHours }}h · </span>
              <span v-if="s.painParts">疼痛 {{ s.painParts }}</span>
              <span v-if="s.content">{{ s.content }}</span>
            </p>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="apply-head">
          <p class="card-title">这一期能说什么</p>
          <ExplainDialog v-if="report.disclaimer" label="报告声明" title="报告口径与声明">
            <p>{{ report.disclaimer }}</p>
          </ExplainDialog>
        </div>
        <ul class="hl">
          <li v-for="(h, i) in report.highlights" :key="i">{{ h }}</li>
        </ul>
        <p class="foot-line">
          训练水平：{{ report.levelTag || '未填写' }}（按个人中心填写的基础情况推算，仅用于选择起始强度）
          · 生成时间 {{ report.generatedAt }}
        </p>
      </div>
    </template>

    <div v-else class="card">
      <div class="ui-empty-inline">
        <div class="ui-empty-icon">📊</div>
        <div><strong>本周期报告尚未生成</strong><span>完成一个训练周期（或累计足够打卡）后，报告会自动生成。</span></div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { api26, reportSelfFeedback } from '@/api/review'
import { currentRelation } from '@/api/common'
import ExplainDialog from '@/components/ExplainDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { buildReportSections, exportReportPdf } from '@/utils/reportExport'
import type { DayMark, MuscleSetView, ReportFeedbackDTO, ReportView } from '@/types/dto'

const WEEK = ['一', '二', '三', '四', '五', '六', '日']
const auth = useAuthStore()
const relationId = ref('')
const cycleNo = ref(0)
const report = ref<ReportView | null>(null)
const loading = ref(true)
const err = ref('')
const saving = ref(false)
const okMsg = ref('')
const form = ref<ReportFeedbackDTO>({ fatigue: undefined, soreness: undefined, sleepHours: undefined, painParts: '', content: '' })

/** 「怎么填」展开状态：默认收起，避免一进页面就是两张大表。 */
const showAnchor = ref(false)

/** 行为锚点：把 1–10 的数字翻译成可观察的动作表现，减少「同一个 7 各自理解不同」。 */
const FATIGUE_ANCHORS = [
  { score: '1–2', text: '练完精神还好，晚点还能散步、做家务' },
  { score: '3–4', text: '有点累，歇一会儿就恢复，不影响后续安排' },
  { score: '5–6', text: '明显想坐下或躺着，但仍能完成日常事务' },
  { score: '7–8', text: '说话变少、动作变慢，得逼自己才能收尾训练' },
  { score: '9–10', text: '几乎撑不住，出现头晕、恶心、注意力涣散' },
]
const SORENESS_ANCHORS = [
  { score: '1–2', text: '只有按压时才知道酸' },
  { score: '3–4', text: '活动开之后就消失，不影响动作' },
  { score: '5–6', text: '热身后仍有，动作幅度略打折' },
  { score: '7–8', text: '下楼、起身、抬手都受影响' },
  { score: '9–10', text: '日常动作做不了，或疼到睡不好' },
]

/** 周期与学员都从当前关系自动取，用户不需要输入任何 ID。 */
async function load() {
  loading.value = true
  err.value = ''
  try {
    const c = await currentRelation()
    relationId.value = c.relation ? c.relation.relationId : ''
    cycleNo.value = c.relation ? c.relation.cycleNo : 0
    if (!relationId.value) { report.value = null; return }
    try { report.value = await api26(relationId.value, auth.userId) }
    catch { report.value = null }
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { loading.value = false }
}
onMounted(load)

/** 主观反馈：至少填一项，成功后刷新报告让教练批注区与列表中可见。 */
async function submitFeedback() {
  if (!report.value) return
  saving.value = true
  okMsg.value = ''
  err.value = ''
  try {
    await reportSelfFeedback(report.value.cycleId, {
      fatigue: form.value.fatigue || undefined,
      soreness: form.value.soreness || undefined,
      sleepHours: form.value.sleepHours || undefined,
      painParts: form.value.painParts || undefined,
      content: form.value.content || undefined,
    })
    okMsg.value = '已提交，教练在复盘时能看到这条反馈。'
    form.value = { fatigue: undefined, soreness: undefined, sleepHours: undefined, painParts: '', content: '' }
    report.value = await api26(relationId.value, auth.userId)
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { saving.value = false }
}

/** 图的横轴上限取「实测最大值」与「区间上限」的较大者，再留 10% 余量。 */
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
const clamp = (v: number) => Math.min(100, Math.max(0, v))
const fmt1 = (v: number) => Number(v).toFixed(1)

/** 导出当前报告为 PDF（浏览器打印 → 另存为 PDF），内容与页面看到的同一份数据。 */
function exportPdf() {
  const r = report.value
  if (!r) return
  exportReportPdf({
    title: '阶段报告',
    subtitle: `第 ${(cycleNo.value || r.cycleNo || 0)} 训练周期 · 观察窗口 ${r.windowStart} ~ ${r.windowEnd}（${r.weeks} 个自然周）`,
    meta: [`学员：本人`, `训练水平：${r.levelTag || '未填写'}`, `生成时间：${r.generatedAt}`],
    sections: buildReportSections(r),
    footer: '由健行 FitGo 阶段报告导出 · 报告只反映打卡记录与规则观察，不构成医学诊断',
  })
}

function cellTip(d: DayMark) {
  const label: Record<string, string> = {
    DONE: '完成', PARTIAL: '部分完成', MISSED: '缺卡', EXTRA: '计划外加练', REST: '休息日', FUTURE: '未到', PAUSED: '暂停豁免'
  }
  return `${d.statDate} · ${label[d.state] ?? d.state} · 计划 ${d.plannedSets} 组 / 实练 ${d.doneSets} 组`
}
</script>

<style scoped>
.apply-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; margin-bottom: 8px; }
.apply-head .card-title { margin: 0; }
.head-actions { display: flex; align-items: center; gap: 8px; }
.win-line { margin: 4px 0 12px; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.card-sub { margin: 4px 0 14px; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }

.how-toggle { display: inline-flex; align-items: center; gap: 8px; padding: 4px 10px; font-size: 12px; font-weight: 700; color: var(--fit-primary); background: var(--fit-primary-soft); border: 1px solid #F0E6D6; border-radius: 999px; cursor: pointer; }
.how-toggle:hover { background: #FFF3E9; }
.how-arrow { font-size: 9px; }
.anchor-panel { margin: 10px 0 18px; padding: 14px; border: 1px solid #F0E6D6; border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.anchor-intro { margin: 0 0 12px; font-size: 12px; line-height: 1.75; color: var(--fit-ink-soft); }
.anchor-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 14px; }
.anchor-block { padding: 10px 12px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #fff; }
.anchor-title { margin: 0 0 8px; font-size: 12px; font-weight: 700; color: var(--fit-ink); }
.anchor-table { width: 100%; border-collapse: collapse; }
.anchor-table td { padding: 5px 0; border-top: 1px solid var(--fit-border-soft); font-size: 11.5px; line-height: 1.6; color: var(--fit-ink-soft); vertical-align: top; }
.anchor-table tr:first-child td { border-top: 0; }
.anchor-score { width: 52px; white-space: nowrap; font-weight: 700; color: var(--fit-primary); }
.anchor-tip { margin: 10px 0 0; font-size: 11.5px; line-height: 1.7; color: var(--fit-grey); }
.anchor-tip.alert { color: var(--fit-warn); }
.anchor-tip.alert u { text-underline-offset: 2px; }
.anchor-foot { margin: 12px 0 0; font-size: 11px; line-height: 1.6; color: var(--fit-grey-light); }
.field-warn { margin: 5px 0 0; font-size: 11px; line-height: 1.55; color: var(--fit-warn); }

.metric-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 14px; }
.metric { padding: 14px 16px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.metric.tone-warn { background: var(--fit-warn-soft); border-color: #FDE9C8; }
.metric-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.metric-label { font-size: 12px; color: var(--fit-grey); }
.metric-tag { font-size: 11px; padding: 1px 6px; border-radius: 999px; }
.metric-tag.warn { color: var(--fit-warn); background: #FFF3DE; }
.metric-tag.good { color: var(--fit-success); background: var(--fit-success-soft); }
.metric-value { margin: 6px 0 4px; font-size: 24px; font-weight: 800; color: var(--fit-ink); }
.metric-value i { font-style: normal; font-size: 13px; font-weight: 600; color: var(--fit-grey); margin-left: 3px; }
.metric-parts { display: flex; flex-wrap: wrap; gap: 5px; margin: 2px 0 4px; }
.mp-chip { display: inline-flex; align-items: center; font-size: 11px; line-height: 1.55; padding: 1px 7px;
  border-radius: 999px; background: var(--fit-primary-soft); color: var(--fit-primary-dark); white-space: nowrap; }
.mp-chip.tone-good { background: var(--fit-success-soft); color: var(--fit-success); font-weight: 600; }
.mp-chip.tone-warn { background: #FFF3DE; color: var(--fit-warn); font-weight: 600; }
.metric-bar { height: 5px; border-radius: 999px; background: #EBE4D5; overflow: hidden; margin: 8px 0 10px; }
.metric-bar span { display: block; height: 100%; border-radius: 999px; background: var(--fit-primary); }
.tone-warn .metric-bar span { background: var(--fit-warn); }
.metric-line { margin: 0 0 6px; font-size: 12px; line-height: 1.65; color: var(--fit-ink-soft); }
.metric-line b { display: inline-block; margin-right: 6px; font-size: 11px; font-weight: 700; color: var(--fit-primary); }
.metric-line.read b { color: var(--fit-grey); }

.mg-legend { display: flex; flex-wrap: wrap; gap: 16px; font-size: 12px; color: var(--fit-ink-soft); margin-bottom: 12px; }
.mg-legend .sw { display: inline-block; width: 10px; height: 10px; border-radius: 2px; margin-right: 5px; }
.sw.fill { background: var(--fit-primary); }
.sw.band { background: var(--fit-primary-soft); border: 1px solid #F0E6D6; }
.metric-foot { display: flex; justify-content: flex-start; margin-top: 8px; }
.mp-list { margin-top: 8px; padding-top: 8px; border-top: 1px dashed var(--fit-border); }
.mp-row { display: flex; align-items: baseline; gap: 8px; padding: 5px 0; border-top: 1px solid var(--fit-border-soft); font-size: 12.5px; }
.mp-row:first-of-type { border-top: 0; }
.mp-label { min-width: 66px; font-weight: 700; color: var(--fit-ink); }
.mp-val { color: var(--fit-primary-dark); white-space: nowrap; }
.mp-val.tone-good { color: var(--fit-success); }
.mp-val.tone-warn { color: var(--fit-warn); }
.mp-row small { color: var(--fit-grey); font-size: 11.5px; }
.mg-row { display: grid; grid-template-columns: 42px 1fr 92px 150px; align-items: center; gap: 10px; padding: 8px 0; border-top: 1px solid var(--fit-border-soft); }
.mg-side { display: flex; align-items: center; justify-content: flex-end; gap: 6px; }
.mg-side .mg-verdict { white-space: nowrap; }
.mg-name { font-size: 13px; font-weight: 700; color: var(--fit-ink); }
.mg-track { position: relative; height: 14px; border-radius: 999px; background: #F1EDE3; }
.mg-band { position: absolute; top: 0; height: 100%; border-radius: 3px; background: var(--fit-primary-soft); border: 1px solid #F0E6D6; }
.mg-fill { position: absolute; top: 2px; height: 10px; border-radius: 999px; background: var(--fit-primary); }
.mg-fill.under { background: #FFB699; }
.mg-val { font-size: 13px; font-weight: 700; color: var(--fit-ink); text-align: right; }
.mg-val i { font-style: normal; font-size: 11px; font-weight: 500; color: var(--fit-grey); margin-left: 2px; }
.mg-verdict { font-size: 11.5px; text-align: right; }
.v-BELOW { color: var(--fit-warn); }
.v-NOT_STARTED { color: var(--fit-warn); }
.v-IN_RANGE { color: var(--fit-success); }
.v-ABOVE { color: var(--fit-danger); }
.v-NO_PLAN { color: var(--fit-grey-light); }
.v-INSUFFICIENT { color: var(--fit-grey); }
.mg-explain { grid-column: 2 / -1; margin: 2px 0 0; font-size: 11.5px; line-height: 1.6; color: var(--fit-grey); }
.mg-note { margin: 12px 0 0; font-size: 12px; color: var(--fit-warn); }

.cal { max-width: 420px; }
.cal-head, .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 6px; }
.cal-head span { font-size: 11px; color: var(--fit-grey); text-align: center; }
.cal-grid { margin-top: 6px; }
.cal-cell { display: block; height: 26px; border-radius: 6px; background: #FAF8F2; border: 1px solid #EAE5D8; }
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
  .cal-cell { height: 22px; }
  .cal-legend { gap: 8px 12px; font-size: 11.5px; }
}
.cal-legend { display: flex; flex-wrap: wrap; gap: 14px; margin-top: 14px; font-size: 12px; color: var(--fit-ink-soft); }
.cal-legend .lg { display: inline-block; width: 10px; height: 10px; border-radius: 3px; margin-right: 5px; border: 1px solid var(--fit-border); }

.hl { margin: 0; padding-left: 18px; }
.hl li { font-size: 13px; line-height: 1.85; color: var(--fit-ink-soft); }
.foot-line { margin: 14px 0 0; font-size: 12px; color: var(--fit-grey); }
.disclaimer { margin: 10px 0 0; padding-top: 10px; border-top: 1px dashed var(--fit-border); font-size: 11.5px; line-height: 1.7; color: var(--fit-grey-light); }

.basis-line { margin: -4px 0 14px; font-size: 12.5px; line-height: 1.75; color: var(--fit-ink-soft); }
.basis-line b { display: inline-block; margin-right: 6px; font-size: 11px; font-weight: 700; color: var(--fit-primary); }
.notice-line { margin: 0 0 14px; padding: 10px 12px; border-radius: var(--fit-radius-sm); background: var(--fit-warn-soft); border: 1px solid #FDE9C8; font-size: 12.5px; line-height: 1.7; color: var(--fit-ink-soft); }
.notice-line.slim { margin: 0 0 12px; padding: 6px 10px; font-size: 12px; }
.notice-tag { display: inline-block; margin-right: 8px; padding: 1px 7px; border-radius: 999px; background: #FFF3DE; color: var(--fit-warn); font-size: 11px; font-weight: 700; }

.note-box { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.note-box + .note-box { margin-top: 10px; }
.note-box.coach { background: var(--fit-primary-soft); border-color: #F0E6D6; }
.note-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.note-tag { padding: 1px 7px; border-radius: 999px; background: var(--fit-primary); color: #fff; font-size: 11px; font-weight: 700; }
.note-tag.me { background: var(--fit-grey); }
.note-text { margin: 0 0 4px; font-size: 13px; line-height: 1.75; color: var(--fit-ink); white-space: pre-wrap; }
.small { font-size: 11.5px; }
.self-list { margin-top: 16px; padding-top: 12px; border-top: 1px dashed var(--fit-border); }
.ok-line { margin: 8px 0 0; font-size: 12px; color: var(--fit-success); }
</style>
