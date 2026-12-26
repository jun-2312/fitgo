<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">18</span>
        <div>
          <h1>教练资质审核</h1>
          <p class="ui-page-sub">运营后台 · /admin/coaches</p>
        </div>
      </div>
      <span class="ui-page-role role-ADMIN">ADMIN</span>
    </header>
    <p class="ui-page-note">
      按钮按账号状态给出：未注册（待审核 / 已拒绝）只有「通过」与「拒绝」；已通过（已注册）只有「停用」与「恢复」。
      审核与服务状态变更都会写入审计日志。
    </p>

    <div class="card">
      <div class="ov-grid">
        <div class="ov"><span>教练总数</span><b>{{ ov?.totalCoaches ?? '-' }}</b></div>
        <div class="ov warn"><span>待审核</span><b>{{ ov?.pendingCoaches ?? '-' }}</b></div>
        <div class="ov good"><span>已通过</span><b>{{ ov?.passedCoaches ?? '-' }}</b></div>
        <div class="ov"><span>可接收</span><b>{{ ov?.availableCoaches ?? '-' }}</b></div>
      </div>
      <div class="row mt">
        <div class="field">
          <label for="coach-cert-filter">按资质状态筛选</label>
          <select id="coach-cert-filter" class="input" v-model="filter" @change="onFilterChange">
            <option value="">全部</option>
            <option value="PENDING">待审核（未通过）</option>
            <option value="PASSED">已通过（已注册）</option>
            <option value="REJECTED">已拒绝</option>
          </select>
        </div>
        <button class="btn" @click="load(page)">刷新</button>
      </div>
    </div>

    <div class="card">
      <p class="card-title">教练列表<span v-if="total" class="muted"> · 共 {{ total }} 人</span></p>
      <div class="tbl-wrap">
        <table v-if="rows.length" class="tbl">
          <thead>
            <tr><th>教练</th><th>资质</th><th>服务</th><th>擅长</th><th>年限</th><th>在服</th><th>操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="c in rows" :key="c.coachId">
              <td><b>{{ c.displayName }}</b></td>
              <td><span class="tag" :class="tagClass(c.certStatus)">{{ label(CertStatusLabel, c.certStatus) }}</span></td>
              <td><span class="tag" :class="tagClass(c.serviceStatus)">{{ label(ServiceStatusLabel, c.serviceStatus) }}</span></td>
              <td class="muted">{{ c.specialty || '未填写' }}</td>
              <td class="muted">{{ c.yearsOfExp ?? '-' }}</td>
              <td class="muted">{{ c.activeStudentCnt }} / 20</td>
              <td>
                <div class="acts">
                  <!-- 已通过（已注册）：只保留「停用 / 恢复」，按当前服务状态启用其一 -->
                  <template v-if="c.certStatus === 'PASSED'">
                    <button class="mini rej" :disabled="c.serviceStatus === 'DISABLED' || busy"
                      @click="service(c, 'DISABLED')">停用</button>
                    <button class="mini pass" :disabled="c.serviceStatus === 'AVAILABLE' || busy"
                      @click="service(c, 'AVAILABLE')">恢复</button>
                  </template>
                  <!-- 未注册（待审核 / 已拒绝）：只保留「通过 / 拒绝」 -->
                  <template v-else>
                    <button class="mini pass" :disabled="busy" @click="review(c, 'PASSED')">通过</button>
                    <button class="mini rej" :disabled="c.certStatus === 'REJECTED' || busy"
                      @click="review(c, 'REJECTED')">拒绝</button>
                  </template>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-else class="ui-empty-inline">
          <div class="ui-empty-icon">🧾</div>
          <div><strong>没有符合条件的教练</strong><span>换一个筛选条件，或确认教练是否已完成注册。</span></div>
        </div>
      </div>
      <UiPager v-if="total > 0" :page="page" :total="total" :size="PAGE_SIZE" :disabled="loading" @change="load" />
      <p class="hint">
        未注册（待审核 / 已拒绝）：「通过」＝开通教练账号（资质通过并自动恢复可接收状态），「拒绝」＝驳回入驻申请（保留记录，之后仍可再通过）。<br />
        已注册（已通过）：「停用」＝停用账号与教练权限（立即无法登录、不被新学员绑定），「恢复」＝重新开放教练权限。<br />
        已服务中的指导关系与历史数据不因停用被删除；确有纠纷请配合 P-19 的审计记录处理。
      </p>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { adminCertStatus, adminCoaches, adminOverview, adminServiceStatus } from '@/api/admin'
import UiPager from '@/components/UiPager.vue'
import type { AdminCoachView } from '@/types/dto'
import { CertStatusLabel, ServiceStatusLabel, label } from '@/types/enums'

const PAGE_SIZE = 10
const rows = ref<AdminCoachView[]>([])
const total = ref(0)
const page = ref(1)
const ov = ref<{ totalCoaches: number; pendingCoaches: number; passedCoaches: number; availableCoaches: number } | null>(null)
const filter = ref('')
const loading = ref(false)
const busy = ref(false)
const err = ref('')
const ok = ref('')

async function load(p = 1) {
  loading.value = true
  err.value = ''
  try {
    const res = await adminCoaches(filter.value || undefined, p, PAGE_SIZE)
    rows.value = res.list || []
    total.value = Number(res.total) || 0
    page.value = Number(res.page) || p
    ov.value = await adminOverview()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { loading.value = false }
}
function onFilterChange() { load(1) }
onMounted(() => load(1))

async function review(c: AdminCoachView, status: string) {
  busy.value = true; err.value = ''; ok.value = ''
  try {
    await adminCertStatus(c.coachId, status)
    ok.value = status === 'PASSED'
      ? `${c.displayName} 已通过审核，教练账号已开通`
      : `${c.displayName} 的入驻申请已拒绝（之后仍可重新通过）`
    await load(page.value)
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { busy.value = false }
}

async function service(c: AdminCoachView, status: string) {
  busy.value = true; err.value = ''; ok.value = ''
  try {
    await adminServiceStatus(c.coachId, status)
    ok.value = status === 'DISABLED'
      ? `${c.displayName} 已停用，教练端无法登录且不再被新学员绑定`
      : `${c.displayName} 已恢复，教练权限重新开放`
    await load(page.value)
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { busy.value = false }
}

function tagClass(v: string) {
  if (v === 'PASSED' || v === 'AVAILABLE') return 'tag-on'
  if (v === 'PENDING' || v === 'UNAVAILABLE') return 'tag-warn'
  return 'tag-off'
}
</script>

<style scoped>
.ov-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 12px; }
.ov { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.ov span { display: block; font-size: 12px; color: var(--fit-grey); margin-bottom: 4px; }
.ov b { font-size: 22px; font-weight: 800; color: var(--fit-ink); }
.ov.warn b { color: var(--fit-warn); }
.ov.good b { color: var(--fit-success); }
.row { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; }
.field { min-width: 180px; }
.tbl-wrap { overflow-x: auto; }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); vertical-align: middle; }
.tag { display: inline-block; padding: 1px 8px; border-radius: 999px; font-size: 11.5px; }
.tag-on { color: var(--fit-success); background: var(--fit-success-soft); }
.tag-warn { color: var(--fit-warn); background: #FFF3DE; }
.tag-off { color: var(--fit-grey); background: #F1EDE3; }
.acts { display: flex; flex-wrap: wrap; gap: 6px; }
.mini { padding: 3px 9px; border-radius: 6px; font-size: 11.5px; border: 1px solid var(--fit-border); background: #fff; color: var(--fit-ink-soft); cursor: pointer; }
.mini.pass { color: var(--fit-success); border-color: #BBF7D0; }
.mini.rej { color: var(--fit-danger); border-color: #FECACA; }
.mini:disabled { opacity: .45; cursor: not-allowed; }
.mini:focus-visible { outline: 2px solid var(--fit-primary); outline-offset: 2px; }
.hint { margin: 12px 0 0; font-size: 12px; line-height: 1.7; color: var(--fit-grey); }
@media (max-width: 640px) {
  .ov-grid { grid-template-columns: repeat(2, 1fr); }
  .field { min-width: 0; flex: 1 1 100%; }
}
</style>
