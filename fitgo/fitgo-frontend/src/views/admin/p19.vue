<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">19</span>
        <div>
          <h1>绑定关系与合规审计</h1>
          <p class="ui-page-sub">运营后台约束 · API-30</p>
        </div>
      </div>
      <span class="ui-page-role role-ADMIN">ADMIN</span>
    </header>
    <p class="ui-page-note">授权变更审计留存 ≥3 年；日志按页检索，全量可翻不截断。</p>
    <div class="card"><div class="row">
      <div class="field"><label for="audit-action">操作类型</label><select id="audit-action" class="input" v-model="actionType">
        <option value="">全部</option><option value="GRANT_OPEN">GRANT_OPEN</option>
        <option value="GRANT_REVOKE">GRANT_REVOKE</option><option value="STATUS_CHANGE">STATUS_CHANGE</option>
        <option value="DATA_VIEW">DATA_VIEW</option><option value="ACCESS_DENIED">ACCESS_DENIED</option></select></div>
      <button class="btn" :disabled="loading" @click="load(1)">{{ loading ? '检索中…' : '检索审计日志' }}</button></div>
      <p class="muted mt">仅元数据，禁止返回体测数值与打卡明细（IDX-07）。<span v-if="total"> 共 {{ total }} 条记录。</span></p></div>
    <div class="card">
      <div class="tbl-wrap">
        <table v-if="rows.length" class="tbl"><thead><tr><th>日志 ID</th><th>操作类型</th><th>角色</th><th>traceId</th><th>时间</th></tr></thead>
          <tbody><tr v-for="r in rows" :key="r.logId"><td>{{ r.logId }}</td>
            <td><span class="tag">{{ label(AuditActionLabel, r.actionType) }}</span></td>
            <td><span class="tag tag-off">{{ label(OperatorRoleLabel, r.operatorRole) }}</span></td>
            <td class="muted">{{ r.traceId }}</td><td class="muted">{{ r.createdAt }}</td></tr></tbody></table>
        <div class="ui-empty-inline" v-else><div class="ui-empty-icon">📋</div><div><strong>暂无审计日志</strong><span>授权与关系变更操作会在此留痕，留存 ≥3 年。</span></div></div>
      </div>
      <UiPager v-if="total > 0" :page="page" :total="total" :size="PAGE_SIZE" :disabled="loading" @change="load" />
    </div>
    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { api30 } from '@/api/admin'
import UiPager from '@/components/UiPager.vue'
import type { AuditLogDTO } from '@/types/dto'
import { label, AuditActionLabel, OperatorRoleLabel } from '@/types/enums'
const PAGE_SIZE = 20
const actionType = ref('')
const rows = ref<AuditLogDTO[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
async function load(p = 1) {
  loading.value = true
  try {
    const res = await api30({ actionType: actionType.value || undefined, page: p, size: PAGE_SIZE })
    rows.value = res.list || []
    total.value = Number(res.total) || 0
    page.value = Number(res.page) || p
    err.value = ''
  } catch (e) { fail(e) } finally { loading.value = false }
}
onMounted(() => load(1))
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
</script>

<style scoped>
.row { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; }
.field { min-width: 180px; }
.tbl-wrap { overflow-x: auto; }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 9px 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); }
.tag { display: inline-block; padding: 1px 8px; border-radius: 999px; font-size: 11.5px; background: var(--fit-primary-soft); color: var(--fit-primary-dark); }
.tag-off { color: var(--fit-grey); background: #F1EDE3; }
.muted { color: var(--fit-grey); }
.mt { margin-top: 8px; }
@media (max-width: 640px) {
  .field { min-width: 0; flex: 1 1 100%; }
}
</style>
