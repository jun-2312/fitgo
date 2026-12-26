<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">05</span>
        <div>
          <h1>绑定申请处理</h1>
          <p class="ui-page-sub">FR-03／FR-04 · API-07、08</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>
    <p class="ui-page-note">学员发起的绑定申请在此确认，同意后进入 RS_03 双向确认完成</p>

    <div class="card">
      <div class="apply-head">
        <div>
          <p class="card-title">待确认申请</p>
          <p class="muted">共 {{ list.length }} 条 · 由学员发起，等待你确认</p>
        </div>
        <button class="btn btn-ghost" @click="load">刷新</button>
      </div>

      <div class="apply-list" v-if="list.length">
        <div class="apply-item" v-for="r in list" :key="r.relationId">
          <div class="apply-avatar">
            <img v-if="r.studentAvatarUrl" :src="r.studentAvatarUrl" :alt="(r.studentName || '学员') + '头像'" />
            <template v-else>{{ (r.studentName || '学').slice(0, 1) }}</template>
          </div>
          <div class="apply-info">
            <div class="apply-line">
              <strong>{{ r.studentName || ('学员 ' + (r.studentId + '').slice(-4)) }}</strong>
              <span class="tag tag-warn">等待确认</span>
            </div>
            <div class="apply-meta">
              申请时间 {{ fmt(r.createdAt) }}
            </div>
          </div>
          <div class="apply-actions">
            <button class="btn" :disabled="busy === r.relationId" @click="confirm(r)">
              {{ busy === r.relationId ? '处理中…' : '同意绑定' }}
            </button>
            <button class="btn btn-ghost" :disabled="busy === r.relationId" @click="reject(r)">拒绝</button>
          </div>
        </div>
      </div>

      <div class="ui-empty-inline" v-else>
        <div class="ui-empty-icon">📨</div>
        <div><strong>暂无待确认申请</strong><span>学员发起绑定申请后会出现在这里，消息中心也会同步提醒。</span></div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { pendingApplications, api08 } from '@/api/relation'
import type { RelationView } from '@/types/dto'

const list = ref<RelationView[]>([])
const busy = ref<string | null>(null)
async function load() {
  try { list.value = await pendingApplications() } catch (e) { fail(e) }
}
async function confirm(r: RelationView) {
  busy.value = r.relationId
  try {
    await api08(r.relationId, { agree: true })
    await load()
    done(`已同意 ${r.studentName || ('学员 ' + (r.studentId + '').slice(-4))} 的绑定申请，关系进入 RS_03`)
  } catch (e) { fail(e) } finally { busy.value = null }
}
async function reject(r: RelationView) {
  busy.value = r.relationId
  try {
    await api08(r.relationId, { agree: false })
    await load()
    done(`已拒绝 ${r.studentName || ('学员 ' + (r.studentId + '').slice(-4))} 的绑定申请，对方会收到通知`)
  } catch (e) { fail(e) } finally { busy.value = null }
}
function fmt(v?: string) { return v ? v.replace('T', ' ').slice(0, 19) : '—' }
onMounted(load)
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.apply-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.apply-list { display: flex; flex-direction: column; gap: 10px; margin-top: 14px; }
.apply-item { display: flex; align-items: center; gap: 14px; padding: 14px 16px; border: 1px solid var(--fit-border); border-radius: 12px; transition: box-shadow .18s, transform .18s; }
.apply-item:hover { box-shadow: var(--fit-shadow-hover); transform: translateY(-1px); }
.apply-avatar { width: 46px; height: 46px; border-radius: 12px; background: linear-gradient(135deg, var(--fit-primary), var(--fit-primary-dark)); color: #fff; display: grid; place-items: center; font-weight: 700; font-size: 14px; flex-shrink: 0; overflow: hidden; }
.apply-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }
.apply-info { flex: 1; min-width: 0; }
.apply-line { display: flex; align-items: center; gap: 10px; }
.apply-line strong { font-size: 15px; color: var(--fit-ink); }
.apply-meta { color: var(--fit-grey); font-size: 12px; margin-top: 5px; word-break: break-all; }
.apply-actions { flex-shrink: 0; display: flex; gap: 8px; }
@media (max-width: 640px) { .apply-item { flex-wrap: wrap; } .apply-actions { width: 100%; } .apply-actions .btn { width: 100%; } }
</style>
