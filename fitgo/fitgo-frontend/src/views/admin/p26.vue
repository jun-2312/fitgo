<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">26</span>
        <div>
          <h1>学员管理与评价治理</h1>
          <p class="ui-page-sub">运营后台 · 学员账号 · 评价与反馈 · 系统公告</p>
        </div>
      </div>
      <div class="head-actions">
        <button class="btn btn-ghost btn-sm" :disabled="loading" @click="loadAll">{{ loading ? '刷新中…' : '刷新全部' }}</button>
        <span class="ui-page-role role-ADMIN">ADMIN</span>
      </div>
    </header>
    <p class="ui-page-note">只展示脱敏元数据（不返回手机号、体测数值与打卡明细）；评价按周期存档，续约不会覆盖上一期；列表均分页加载。</p>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>

    <div class="card">
      <p class="card-title">推送系统公告</p>
      <div class="row">
        <div class="field grow"><label for="announce-input">公告内容（≤500 字，发送给全体正常学员与已通过教练）</label>
          <input id="announce-input" class="input" v-model="announcement" maxlength="500" placeholder="如：本周六 22:00–23:00 系统维护，训练打卡将暂停" />
        </div>
        <button class="btn" :disabled="!announcement.trim() || busy" @click="sendAnnounce">发布公告</button>
      </div>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">学员账号管理<span v-if="stuTotal" class="muted"> · 共 {{ stuTotal }} 人</span></p>
        <div class="row">
          <input class="input search" v-model="keyword" aria-label="搜索学员" placeholder="姓名 / 昵称 / 学员 ID" @keyup.enter="loadStudents(1)" />
          <button class="btn btn-ghost btn-sm" :disabled="loading" @click="loadStudents(1)">搜索</button>
        </div>
      </div>
      <div class="tbl-wrap">
        <table class="tbl">
          <thead><tr><th>学员</th><th>账号状态</th><th>最近关系</th><th>指导教练</th><th>注册时间</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="s in students" :key="s.studentId">
              <td><b>{{ showName(s) }}</b><small class="muted"> · {{ tail(s.studentId) }}</small></td>
              <td><span class="tag" :class="s.accountStatus === 'NORMAL' ? 'tag-on' : 'tag-warn'">{{ accountLabel[s.accountStatus] || s.accountStatus }}</span></td>
              <td>{{ s.relationStatus ? (relationLabel[s.relationStatus] || s.relationStatus) : '未绑定' }}</td>
              <td>{{ s.coachName || '—' }}</td>
              <td>{{ (s.createdAt || '').toString().slice(0, 10) }}</td>
              <td>
                <button v-if="s.accountStatus === 'NORMAL'" class="btn btn-ghost btn-sm" :disabled="busy" @click="setStatus(s, 'FROZEN')">冻结</button>
                <button v-else-if="s.accountStatus === 'FROZEN'" class="btn btn-ghost btn-sm" :disabled="busy" @click="setStatus(s, 'NORMAL')">恢复</button>
                <span v-else class="muted">—</span>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!students.length" class="muted">没有符合条件的学员。</p>
      </div>
      <UiPager v-if="stuTotal > 0" :page="stuPage" :total="stuTotal" :size="PAGE_SIZE" :disabled="loading" @change="loadStudents" />
    </div>

    <div class="two-col">
      <div class="card">
        <p class="card-title">教练评分（来自学员逐期评价）</p>
        <table v-if="ratings.length" class="tbl">
          <thead><tr><th>教练</th><th>均分</th><th>评价数</th></tr></thead>
          <tbody>
            <tr v-for="r in ratings" :key="r.coachId">
              <td><b>{{ r.coachName || '未命名教练' }}</b></td>
              <td class="score">★ {{ r.avgScore }}</td>
              <td>{{ r.cnt }} 条</td>
            </tr>
          </tbody>
        </table>
        <p v-else class="muted">还没有学员评价。</p>
      </div>
      <div class="card">
        <p class="card-title">最新学员评价<span v-if="evalTotal" class="muted"> · 共 {{ evalTotal }} 条</span></p>
        <div v-if="evaluations.length" class="feed">
          <div v-for="e in evaluations" :key="e.evaluationId" class="feed-item">
            <div class="feed-head">
              <b>{{ e.studentName || '学员' }}</b> → <b>{{ e.coachName || '教练' }}</b>
              <span class="score">★ {{ e.score }}</span>
              <span class="muted">第 {{ e.cycleNo }} 期 · {{ e.createdAt }}</span>
            </div>
            <p>{{ e.content || '（未填写评语）' }}</p>
          </div>
        </div>
        <p v-else class="muted">暂无评价记录。</p>
        <UiPager v-if="evalTotal > 0" :page="evalPage" :total="evalTotal" :size="PAGE_SIZE" :disabled="loading" @change="loadEvaluations" />
      </div>
    </div>

    <div class="card">
      <p class="card-title">互动与反馈（点评 / 督促 / 提问 / 回复）<span v-if="fbTotal" class="muted"> · 共 {{ fbTotal }} 条</span></p>
      <div v-if="feedback.length" class="feed">
        <div v-for="f in feedback" :key="f.feedbackId" class="feed-item">
          <div class="feed-head">
            <span class="tag">{{ senderLabel[f.senderRole] || f.senderRole }}</span>
            <span class="tag tag-off">{{ msgLabel[f.msgType] || f.msgType }}</span>
            <b>{{ f.studentName || '学员' }}</b> / <b>{{ f.coachName || '教练' }}</b>
            <span class="muted">{{ f.createdAt }}</span>
          </div>
          <p>{{ f.content }}</p>
        </div>
      </div>
      <p v-else class="muted">暂无互动记录。</p>
      <UiPager v-if="fbTotal > 0" :page="fbPage" :total="fbTotal" :size="PAGE_SIZE" :disabled="loading" @change="loadFeedback" />
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import {
  adminAnnounce, adminCoachRatings, adminEvaluations, adminFeedback, adminStudents, adminStudentStatus,
  type AdminCoachRating, type AdminEvaluationRow, type AdminFeedbackRow, type AdminStudentRow,
} from '@/api/admin'
import UiPager from '@/components/UiPager.vue'

const PAGE_SIZE = 10
const announcement = ref('')
const keyword = ref('')
const students = ref<AdminStudentRow[]>([])
const stuPage = ref(1)
const stuTotal = ref(0)
const ratings = ref<AdminCoachRating[]>([])
const evaluations = ref<AdminEvaluationRow[]>([])
const evalPage = ref(1)
const evalTotal = ref(0)
const feedback = ref<AdminFeedbackRow[]>([])
const fbPage = ref(1)
const fbTotal = ref(0)
const loading = ref(false)
const busy = ref(false)
const err = ref('')
const ok = ref('')

const accountLabel: Record<string, string> = { NORMAL: '正常', FROZEN: '已冻结', CANCELLED: '已注销' }
const relationLabel: Record<string, string> = {
  RS_02: '申请中', RS_03: '已确认待授权', RS_04: '服务中', RS_05: '已暂停', RS_06: '周期复盘', RS_07: '已解绑',
}
const senderLabel: Record<string, string> = { STUDENT: '学员', COACH: '教练' }
const msgLabel: Record<string, string> = { COMMENT: '点评', URGE: '督促', QUESTION: '提问', REPLY: '回复' }

function showName(s: AdminStudentRow) { return s.realName || s.nickname || '学员' }
function tail(id: string) { const t = String(id || ''); return t.slice(-4) }

async function loadStudents(p = 1) {
  try {
    const res = await adminStudents(keyword.value.trim() || undefined, p, PAGE_SIZE)
    students.value = res.list || []
    stuTotal.value = Number(res.total) || 0
    stuPage.value = Number(res.page) || p
    err.value = ''
  } catch (e) { fail(e) }
}
async function loadEvaluations(p = 1) {
  try {
    const res = await adminEvaluations(p, PAGE_SIZE)
    evaluations.value = res.list || []
    evalTotal.value = Number(res.total) || 0
    evalPage.value = Number(res.page) || p
  } catch (e) { fail(e) }
}
async function loadFeedback(p = 1) {
  try {
    const res = await adminFeedback(p, PAGE_SIZE)
    feedback.value = res.list || []
    fbTotal.value = Number(res.total) || 0
    fbPage.value = Number(res.page) || p
  } catch (e) { fail(e) }
}
async function loadAll() {
  loading.value = true
  try {
    await Promise.all([
      loadStudents(stuPage.value), loadEvaluations(evalPage.value), loadFeedback(fbPage.value),
      adminCoachRatings().then(rt => { ratings.value = rt }),
    ])
  } catch (e) { fail(e) } finally { loading.value = false }
}
async function setStatus(s: AdminStudentRow, status: string) {
  if (status === 'FROZEN' && !confirm(`确认冻结 ${showName(s)} 的账号？冻结后该学员将无法登录。`)) return
  busy.value = true
  try {
    await adminStudentStatus(s.studentId, status)
    done(status === 'FROZEN' ? `已冻结 ${showName(s)} 的账号` : `已恢复 ${showName(s)} 的账号`)
    await loadStudents(stuPage.value)
  } catch (e) { fail(e) } finally { busy.value = false }
}
async function sendAnnounce() {
  const text = announcement.value.trim()
  if (!text) return
  busy.value = true
  try {
    const r = await adminAnnounce(text)
    announcement.value = ''
    done(`公告已推送给 ${r.pushed} 位学员与教练，可在各端「消息中心」查看`)
  } catch (e) { fail(e) } finally { busy.value = false }
}
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
onMounted(loadAll)
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 8px; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.grow { flex: 1; min-width: 220px; }
.search { max-width: 230px; }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
@media (max-width: 900px) { .two-col { grid-template-columns: 1fr; } }
.tbl-wrap { overflow-x: auto; }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 9px 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); vertical-align: middle; }
.tbl small.muted { font-size: 11px; }
.muted { color: var(--fit-grey); font-size: 12px; }
.tag { display: inline-block; padding: 1px 8px; border-radius: 999px; font-size: 11.5px; background: var(--fit-primary-soft); color: var(--fit-primary-dark); }
.tag-on { color: var(--fit-success); background: var(--fit-success-soft); }
.tag-warn { color: var(--fit-warn); background: #FFF3DE; }
.tag-off { color: var(--fit-grey); background: #F1EDE3; }
.score { color: #B45309; font-weight: 700; }
.feed { display: flex; flex-direction: column; gap: 10px; max-height: 360px; overflow-y: auto; }
.feed-item { border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); padding: 10px 12px; background: #FFFDF8; }
.feed-head { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; font-size: 12px; }
.feed-head .muted { color: var(--fit-grey); }
.feed-item p { margin: 6px 0 0; font-size: 13px; line-height: 1.6; color: var(--fit-ink); word-break: break-word; }
@media (max-width: 640px) {
  .card-head { align-items: stretch; flex-direction: column; }
  .search { max-width: none; flex: 1; }
  .row { flex-wrap: wrap; }
  .grow { min-width: 0; flex: 1 1 100%; }
}
</style>
