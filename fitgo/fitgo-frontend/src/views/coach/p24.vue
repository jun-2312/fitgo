<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">24</span>
        <div>
          <h1>学员调休审批</h1>
          <p class="ui-page-sub">附属 M-04 · 训练日 ↔ 休息日调整</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>

    <p class="ui-page-note">学员申请调休不会直接改计划；由你确认后，系统自动改日课执行日期并通知双方，统计口径同步更新。</p>

    <div class="card">
      <p class="card-title">待审批 <span class="muted" v-if="pending.length">（{{ pending.length }}）</span></p>
      <div v-if="!pending.length" class="ui-empty-inline">
        <div class="ui-empty-icon">✅</div>
        <div><strong>暂无待处理的调休申请</strong><span>学员提交申请后会出现在这里，并同步推送到消息中心。</span></div>
      </div>
      <div v-else class="adjust-list">
        <div v-for="a in pending" :key="a.adjustId" class="adjust-card">
          <div class="adjust-head">
            <strong>{{ a.studentName || '学员' }}</strong>
            <span class="tag tag-warn">待审批</span>
            <span v-if="a.fromDate === todayStr()" class="tag tag-warn">当天临时请假</span>
            <span v-if="a.toDate === todayStr()" class="tag tag-warn">今天改训练</span>
            <span class="muted">申请于 {{ a.createdAt }}</span>
          </div>
          <div class="adjust-body">
            <span class="adjust-range">{{ a.fromDate }} <b>→</b> {{ a.toDate }}</span>
            <span v-if="a.reason" class="muted">原因：{{ a.reason }}</span>
          </div>
          <div class="row mt">
            <button class="btn" :disabled="busy" @click="review(a, true)">同意调休</button>
            <button class="btn btn-ghost" :disabled="busy" @click="toggleReject(a.adjustId)">拒绝</button>
          </div>
          <div v-if="rejecting === a.adjustId" class="reject-box mt">
            <input v-model="rejectReason" class="input" placeholder="填写拒绝原因（选填，会通知学员）" maxlength="200" />
            <button class="btn" :disabled="busy" @click="review(a, false)">确认拒绝</button>
            <button class="btn btn-ghost" @click="rejecting = ''">取消</button>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <p class="card-title">处理记录</p>
      <div v-if="!history.length" class="ui-empty-inline">
        <div class="ui-empty-icon">📋</div>
        <div><strong>暂无历史记录</strong><span>审批或撤回后的调休申请会留在这里备查。</span></div>
      </div>
      <div v-else class="adjust-list">
        <div v-for="a in history" :key="a.adjustId" class="adjust-row">
          <strong>{{ a.studentName || '学员' }}</strong>
          <span class="adjust-range">{{ a.fromDate }} → {{ a.toDate }}</span>
          <span class="tag" :class="a.status === 'APPROVED' ? 'tag-ok' : 'tag-warn'">{{ statusText(a.status) }}</span>
          <span class="muted" v-if="a.rejectReason">{{ a.rejectReason }}</span>
          <span class="muted">{{ a.handledAt }}</span>
        </div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<style scoped>
.hint { margin: 6px 0 12px; font-size: 12px; color: var(--fit-grey); }
.adjust-list { display: grid; gap: 10px; }
.adjust-card { border: 1px solid var(--fit-border-soft); border-radius: 10px; padding: 12px 14px; background: #FFFDF8; }
.adjust-head { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; font-size: 13px; }
.adjust-body { display: flex; gap: 14px; flex-wrap: wrap; margin-top: 8px; font-size: 12px; }
.adjust-range { font-weight: 600; color: var(--fit-primary); }
.adjust-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; padding: 9px 0; border-bottom: 1px dashed var(--fit-border-soft); font-size: 12px; }
.reject-box { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.reject-box .input { flex: 1; min-width: 220px; }
</style>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { apiAdjustCoachList, apiAdjustReview, type AdjustView } from '@/api/adjust'

const list = ref<AdjustView[]>([])
const busy = ref(false)
const rejecting = ref('')
const rejectReason = ref('')
const err = ref('')
const ok = ref('')
const pending = computed(() => list.value.filter(a => a.status === 'PENDING'))
const history = computed(() => list.value.filter(a => a.status !== 'PENDING'))

async function load() {
  try { list.value = await apiAdjustCoachList() }
  catch (e) { err.value = e instanceof Error ? e.message : String(e) }
}
async function review(a: AdjustView, approve: boolean) {
  busy.value = true
  try {
    await apiAdjustReview(a.adjustId, { approve, reason: approve ? '' : rejectReason.value })
    ok.value = approve
      ? `已同意 ${a.studentName || '学员'} 的调休：${a.fromDate} → ${a.toDate}，日课已更新`
      : `已拒绝 ${a.studentName || '学员'} 的调休申请`
    err.value = ''
    rejecting.value = ''
    rejectReason.value = ''
    await load()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
  finally { busy.value = false }
}
function toggleReject(id: string) {
  rejecting.value = rejecting.value === id ? '' : id
  rejectReason.value = ''
}
function todayStr(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function statusText(s: string): string {
  return ({ PENDING: '待审批', APPROVED: '已通过', REJECTED: '已拒绝', CANCELLED: '学员撤回' } as Record<string, string>)[s] || s
}
onMounted(load)
</script>
