<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">06</span>
        <div>
          <h1>数据授权确认（枢纽）</h1>
          <p class="ui-page-sub">FR-05 · API-09</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">四类授权默认全关、逐项勾选、逐项同意文本，无一键全选</p>

    <div class="card">
      <div class="apply-head">
        <div>
          <p class="card-title">{{ relationId ? '我的指导关系' : '尚未建立指导关系' }}</p>
          <p class="muted">
            当前状态 <span class="tag" :class="statusTagClass">{{ statusText }}</span>
            · 教练 {{ coachName || '—' }}
          </p>
        </div>
        <button class="btn btn-ghost" @click="load">刷新状态</button>
      </div>

      <div v-if="stage === 'pending'" class="ui-notice ui-notice-error">
        <span class="ui-notice-icon">!</span>
        <span>绑定申请已提交，正在等待教练{{ coachName ? '（' + coachName + '）' : '' }}确认。教练同意后关系进入 RS_03，届时才能提交授权；可在「消息中心」查看进度。</span>
      </div>
      <div v-else-if="stage === 'none'" class="ui-notice ui-notice-error">
        <span class="ui-notice-icon">!</span>
        <span>当前没有可授权的关系。请先在「找教练」发起绑定申请，或确认教练邀请。</span>
      </div>
      <div v-else class="ui-notice ui-notice-ok">
        <span class="ui-notice-icon">&#10003;</span>
        <span>关系已确认，可以逐项开启授权。提交后由 RS_03 转入 RS_04 服务中。</span>
      </div>

      <div class="row mt"><div class="field"><label>同意文本版本</label>
        <input class="input" v-model="consentVer" /></div></div>
      <ul class="list mt">
        <li v-for="g in dict" :key="g.grantType">
          <label><input type="checkbox" :value="g.grantType" v-model="selected" /> {{ g.label }}</label>
          <p class="muted">撤销影响：{{ g.revokeEffect }}</p>
        </li>
      </ul>
      <div class="row mt">
        <button class="btn" :disabled="!canGrant || submitting" @click="submit">
          {{ submitting ? '提交中…' : '逐项提交授权' }}
        </button>
        <span class="muted" v-if="!canGrant">{{ blockReason }}</span>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { api09 } from '@/api/relation'
import { currentRelation, grantDict } from '@/api/common'
import { label, RelationStatus } from '@/types/enums'
import type { GrantTypeValue } from '@/types/enums'

const relationId = ref('')
const relationStatus = ref('')
const coachName = ref('')
const consentVer = ref('v1.0')
const selected = ref<GrantTypeValue[]>([])
const submitting = ref(false)
const dict = ref<{ grantType: GrantTypeValue; label: string; revokeEffect: string; defaultGranted: boolean }[]>([])

const statusText = computed(() => relationStatus.value ? label(RelationStatus, relationStatus.value) : '无进行中关系')
const canGrant = computed(() => ['RS_03', 'RS_04', 'RS_05', 'RS_06'].includes(relationStatus.value))
const stage = computed(() => canGrant.value ? 'ready' : relationStatus.value === 'RS_02' ? 'pending' : 'none')
const statusTagClass = computed(() => canGrant.value ? 'tag-ok' : 'tag-warn')
const blockReason = computed(() => {
  if (relationStatus.value === 'RS_02') return '需教练先确认绑定（RS_03）后才能提交授权'
  if (!relationId.value) return '请先发起绑定申请'
  return '当前关系不可变更授权，请重新发起绑定'
})

async function load() {
  try {
    const [c, d] = await Promise.all([currentRelation(), grantDict()])
    relationId.value = c.relation ? c.relation.relationId : ''
    relationStatus.value = c.relation ? c.relation.relationStatus : ''
    coachName.value = c.coachName || ''
    selected.value = c.grants.filter(g => g.isGranted).map(g => g.grantType)
    dict.value = d
  } catch (e) { fail(e) }
}

async function submit() {
  if (!canGrant.value) { fail(new Error(blockReason.value)); return }
  submitting.value = true
  try {
    const r = await api09(relationId.value, {
      grants: dict.value.map(g => ({
        grantType: g.grantType, isGranted: selected.value.includes(g.grantType),
        consentTextVer: consentVer.value, validUntil: '',
      })),
    })
    done('已提交 ' + r.submitted + ' 项，开启 ' + r.grantedCount + ' 项，关系状态 ' + r.relationStatus)
    await load()
  } catch (e) { fail(e) } finally { submitting.value = false }
}

onMounted(load)
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.apply-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
</style>
