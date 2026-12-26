<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">25</span>
        <div>
          <h1>平台运营看板</h1>
          <p class="ui-page-sub">运营后台 · /admin/dashboard</p>
        </div>
      </div>
      <div class="head-actions">
        <button class="btn btn-ghost btn-sm" :disabled="loading" @click="load">{{ loading ? '刷新中…' : '刷新' }}</button>
        <span class="ui-page-role role-ADMIN">ADMIN</span>
      </div>
    </header>
    <p class="ui-page-note">
      只做汇总，不展示任何学员的体测数值、打卡明细或手机号；待处理事项直接给出入口，数字与教练审核页同源。
    </p>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>

    <div v-if="!d && loading" class="card"><span class="muted">正在加载看板数据…</span></div>

    <template v-if="d">
      <div class="card">
        <p class="card-title">平台规模</p>
        <div class="ov-grid">
          <div class="ov">
            <span>学员总数</span><b>{{ d.studentTotal }}</b>
            <small>正常 {{ d.studentNormal }} · 冻结/注销 {{ d.studentTotal - d.studentNormal }}</small>
          </div>
          <div class="ov">
            <span>服务中关系</span><b>{{ d.relations.active }}</b>
            <small>含周期复盘 · 待确认 {{ d.relations.pending }} · 已解绑 {{ d.relations.ended }}</small>
          </div>
          <div class="ov">
            <span>教练总数</span><b>{{ d.coaches.totalCoaches }}</b>
            <small>可接收 {{ d.coaches.availableCoaches }} · 已通过 {{ d.coaches.passedCoaches }}</small>
          </div>
          <div class="ov" :class="{ warn: d.coaches.pendingCoaches > 0 }">
            <span>待审教练</span><b>{{ d.coaches.pendingCoaches }}</b>
            <small><router-link to="/admin/coach-audit">去教练审核 →</router-link></small>
          </div>
          <div class="ov" :class="{ warn: d.adjusts.pending > 0 }">
            <span>待审批调休</span><b>{{ d.adjusts.pending }}</b>
            <small>累计 {{ d.adjusts.total }} · 通过 {{ d.adjusts.approved }} · 拒绝 {{ d.adjusts.rejected }}</small>
          </div>
          <div class="ov" :class="{ good: rateTone === 'good', warn: rateTone === 'warn' }" title="近 28 天完课率 = 窗口内实练组数 ÷ 应练组数（仅统计应练日期 ≤ 今天的已派发/归档计划，排除暂停期与补录日课）；没有应练组数时显示 —">
            <span>近 28 天完课率</span>
            <b>{{ rateText }}</b>
            <small v-if="windowEmpty">窗口内暂无应练组（{{ d.window.from }} ~ {{ d.window.to }}）</small>
            <small v-else>实练 {{ d.window.doneSets }} / 应练 {{ d.window.plannedSets }} 组（{{ d.window.from }} ~ {{ d.window.to }}）</small>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-head">
          <p class="card-title">近 7 日打卡量</p>
          <span class="muted small">柱高 = 当日实练组数；悬停看应练组数与打卡人数</span>
        </div>
        <div class="bars" role="img" aria-label="近 7 日每日实练组数柱状图，数值与打卡人数见各柱下方文字">
          <div v-for="t in d.trend" :key="t.statDate" class="bar-col" :title="`${t.statDate} · 实练 ${t.doneSets} 组 / 应练 ${t.plannedSets} 组 · ${t.activeStudents} 人打卡`">
            <span class="bar-val">{{ t.doneSets || '' }}</span>
            <span class="bar-track"><i class="bar-fill" :style="{ height: barHeight(t.doneSets) + '%' }"></i></span>
            <span class="bar-date">{{ t.statDate.slice(5) }}</span>
            <span class="bar-sub">{{ t.activeStudents }} 人</span>
          </div>
        </div>
        <p class="hint">
          7 日合计：实练 {{ weekDone }} 组 / 应练 {{ weekPlanned }} 组（{{ weekRate }}）。应练组数只计应练日期 ≤ 今天的日课（排除暂停期），实练组数来自打卡汇总快照，同一天多次打卡会累加。
        </p>
      </div>

      <div class="card">
        <p class="card-title">教练负荷（在服学员 / 20 上限）</p>
        <table v-if="d.coachLoad.length" class="tbl">
          <thead><tr><th>教练</th><th>在服学员</th><th>负荷</th><th>服务状态</th></tr></thead>
          <tbody>
            <tr v-for="c in d.coachLoad" :key="String(c.coachId)">
              <td><b>{{ c.displayName || '未命名教练' }}</b></td>
              <td>{{ c.activeStudentCnt }} / 20</td>
              <td>
                <div class="load-track" role="progressbar" :aria-valuenow="Number(c.activeStudentCnt)" aria-valuemin="0" aria-valuemax="20" :aria-label="`${c.displayName || '教练'} 在服学员负荷`"><i class="load-fill" :class="{ full: c.activeStudentCnt >= 18 }" :style="{ width: loadPct(c.activeStudentCnt) + '%' }"></i></div>
              </td>
              <td><span class="tag" :class="c.serviceStatus === 'AVAILABLE' ? 'tag-on' : 'tag-warn'">{{ serviceLabel[c.serviceStatus] || c.serviceStatus }}</span></td>
            </tr>
          </tbody>
        </table>
        <p v-else class="muted">还没有已通过资质的教练。</p>
      </div>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { adminDashboard, type AdminDashboard } from '@/api/admin'

const d = ref<AdminDashboard | null>(null)
const loading = ref(false)
const err = ref('')

const serviceLabel: Record<string, string> = { AVAILABLE: '可接收', UNAVAILABLE: '暂不可接收', DISABLED: '已停用' }

async function load() {
  loading.value = true; err.value = ''
  try { d.value = await adminDashboard() }
  catch (e) { err.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}
onMounted(load)

// 注意：后端把 Long 统一序列化成字符串（防雪花 ID 丢精度），汇总数要显式转 Number 再相加
const maxDone = computed(() => Math.max(...(d.value?.trend ?? []).map(t => Number(t.doneSets)), 0))
const barHeight = (v: number) => (maxDone.value > 0 ? Math.max(2, Math.round((Number(v) / maxDone.value) * 100)) : 0)
const loadPct = (n: number) => Math.min(100, Math.round((Number(n) / 20) * 100))

const weekDone = computed(() => (d.value?.trend ?? []).reduce((s, t) => s + Number(t.doneSets), 0))
const weekPlanned = computed(() => (d.value?.trend ?? []).reduce((s, t) => s + Number(t.plannedSets), 0))
const weekRate = computed(() => {
  if (weekPlanned.value <= 0) return '暂无应练组数'
  return (weekDone.value * 100 / weekPlanned.value).toFixed(1) + '%'
})
// 后端全局 Jackson 配置了 non_null，completionRate 为 null 时字段会被整个省略，前端拿到的是 undefined，
// 因此这里必须用 == null 同时兜住 null / undefined，不能写 === null，否则会渲染出 "undefined%"。
const rateText = computed(() => {
  const r = d.value?.window.completionRate
  return r == null ? '—' : `${r}%`
})
const windowEmpty = computed(() => {
  const w = d.value?.window
  if (!w) return false
  return Number(w.plannedSets) <= 0
})
const rateTone = computed(() => {
  const r = d.value?.window.completionRate
  if (r == null) return ''
  if (r >= 80) return 'good'
  return r < 50 ? 'warn' : ''
})
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 8px; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; margin-bottom: 6px; }
.card-head .card-title { margin: 0; }
.small { font-size: 11.5px; }
.ov-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(190px, 1fr)); gap: 12px; }
.ov { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; display: flex; flex-direction: column; gap: 2px; }
.ov span { font-size: 12px; color: var(--fit-grey); }
.ov b { font-size: 22px; font-weight: 800; color: var(--fit-ink); line-height: 1.3; }
.ov small { font-size: 11px; line-height: 1.6; color: var(--fit-grey); }
.ov small a { color: var(--fit-primary); text-decoration: none; }
.ov.warn { background: var(--fit-warn-soft); border-color: #FDE9C8; }
.ov.warn b { color: var(--fit-warn); }
.ov.good b { color: var(--fit-success); }
.bars { display: flex; align-items: flex-end; gap: 10px; padding: 8px 4px 0; overflow-x: auto; }
.bar-col { flex: 1 0 56px; display: flex; flex-direction: column; align-items: center; gap: 4px; }
.bar-val { font-size: 11.5px; font-weight: 700; color: var(--fit-ink); min-height: 16px; }
.bar-track { display: flex; align-items: flex-end; width: 26px; height: 110px; border-radius: 6px; background: #F1EDE3; overflow: hidden; }
.bar-fill { display: block; width: 100%; border-radius: 5px 5px 0 0; background: repeating-linear-gradient(135deg, var(--fit-primary) 0 6px, #FF7A45 6px 12px); }
.bar-date { font-size: 11px; color: var(--fit-ink-soft); }
.bar-sub { font-size: 10.5px; color: var(--fit-grey); }
.hint { margin: 10px 0 0; font-size: 12px; line-height: 1.7; color: var(--fit-grey); }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); vertical-align: middle; }
.load-track { width: 100%; max-width: 220px; height: 8px; border-radius: 999px; background: #EFEAE0; overflow: hidden; }
.load-fill { display: block; height: 100%; border-radius: 999px; background: var(--fit-primary); }
.load-fill.full { background: var(--fit-warn); }
.tag { display: inline-block; padding: 1px 8px; border-radius: 999px; font-size: 11.5px; }
.tag-on { color: var(--fit-success); background: var(--fit-success-soft); }
.tag-warn { color: var(--fit-warn); background: #FFF3DE; }
@media (max-width: 640px) {
  .ov-grid { grid-template-columns: 1fr 1fr; }
  .bar-col { flex: 1 0 44px; }
  .bars { gap: 6px; }
}
</style>
