<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">17</span>
        <div>
          <h1>授权状态与隐私中心（枢纽）</h1>
          <p class="ui-page-sub">FR-05 · API-09～11</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">逐项开启/撤销，撤销 ≤1 s 生效，解绑回收全部授权</p>
    <div class="card"><p class="card-title">关系 {{ relationId || '未就绪' }}｜<span class="tag" :class="canUnbind ? 'tag-ok' : 'tag-warn'">{{ statusText }}</span></p>
      <p v-if="!canUnbind && blockReason" class="muted">{{ blockReason }}</p>
      <ul class="list"><li v-for="g in grants" :key="g.grantType">
        <span class="tag">{{ GRANT_LABEL[g.grantType as GrantTypeValue] || g.grantType }}</span>
        <span :class="g.isGranted ? 'tag tag-ok' : 'tag tag-off'">{{ g.isGranted ? '已开启' : '已关闭' }}</span>
        <span class="muted">｜同意文本 {{ g.consentTextVer }}｜<template v-if="g.isGranted">有效期至 {{ fmtTime(g.validUntil) }}</template><template v-else>未开启，暂无有效期</template></span>
        <button class="btn btn-ghost" v-if="g.isGranted" @click="revoke(g.grantType)">撤销</button>
        <button class="btn btn-ghost" v-else @click="open(g.grantType)">开启</button>
      </li></ul>
      <p v-if="status === 'RS_05'" class="muted">关系已暂停：教练端暂时看不到你的数据；点「恢复指导关系」可回到服务中。</p>
      <div class="row mt"><div class="field"><label>解绑原因</label><input class="input" v-model="reason" /></div>
        <button class="btn" :disabled="!canUnbind" @click="unbind">解绑</button>
        <button v-if="status === 'RS_04'" class="btn btn-ghost" :disabled="busy" @click="pause">暂停指导关系</button>
        <button v-else-if="status === 'RS_05'" class="btn" :disabled="busy" @click="resume">恢复指导关系</button>
        <button class="btn btn-ghost" :disabled="busy" @click="load">刷新状态</button></div></div>
    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { api09, api10, api11, pauseRelation, resumeRelation } from '@/api/relation'
import { currentRelation } from '@/api/common'
import type { GrantItemDTO } from '@/types/dto'
import { GRANT_LABEL, label, RelationStatus } from '@/types/enums'
import type { GrantTypeValue } from '@/types/enums'
const relationId = ref('')
const status = ref('')
const grants = ref<GrantItemDTO[]>([])
const reason = ref('个人原因')
const busy = ref(false)
const statusText = computed(() => status.value ? label(RelationStatus, status.value) : '无进行中关系')
const canUnbind = computed(() =>
  ['RS_02', 'RS_03', 'RS_04', 'RS_05', 'RS_06'].includes(status.value))
const blockReason = computed(() => {
  if (!relationId.value) return '当前没有进行中的关系，请先发起绑定申请'
  if (status.value === 'RS_07') return '该关系已解绑，无需重复操作'
  return '当前关系状态不支持解绑'
})
async function load() {
  try {
    const c = await currentRelation()
    relationId.value = c.relation ? c.relation.relationId : ''
    status.value = c.relation ? c.relation.relationStatus : 'RS_01'
    grants.value = c.grants
  } catch (e) { fail(e) }
}
async function revoke(type: GrantTypeValue) {
  try { await api10(relationId.value, type); await load(); done('已撤销「' + grantName(type) + '」，教练端授权已回收') } catch (e) { fail(e) }
}
async function open(type: GrantTypeValue) {
  try { await api09(relationId.value, { grants: [
    { grantType: type, isGranted: true, consentTextVer: 'v1.0', validUntil: '' }] });
    await load(); done('已开启「' + grantName(type) + '」，教练端可见对应数据') } catch (e) { fail(e) }
}
async function pause() {
  busy.value = true
  try { await pauseRelation(relationId.value); await load(); done('指导关系已暂停，恢复后继续服务') }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function resume() {
  busy.value = true
  try { await resumeRelation(relationId.value); await load(); done('指导关系已恢复为服务中') }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function unbind() {
  if (!canUnbind.value) { fail(new Error(blockReason.value)); return }
  try { await api11(relationId.value, reason.value); await load(); done('已解绑并回收全部授权') }
  catch (e) { fail(e) }
}
/** 后端返回 ISO 时间（2027-03-21T22:41:22），展示成「2027-03-21 22:41」。 */
function fmtTime(t: string) {
  if (!t) return '—'
  return t.replace('T', ' ').slice(0, 16)
}
/** 提示文案用中文授权项名称，避免把后端枚举码（如 BODY_REPORT）直接暴露给用户。 */
function grantName(type: GrantTypeValue) {
  return GRANT_LABEL[type] || type
}
onMounted(load)
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>
