<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">16</span>
        <div>
          <h1>教练评价与续约／解绑</h1>
          <p class="ui-page-sub">FR-15 · API-28、11</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">解绑回收全部授权，终止原因必填</p>

    <div class="card">
      <div class="apply-head">
        <div>
          <p class="card-title">当前指导关系</p>
          <p class="muted">
            当前状态 <span class="tag" :class="statusTagClass">{{ statusText }}</span>
            · 教练 {{ coachName || '—' }}
          </p>
        </div>
        <button class="btn btn-ghost" @click="load">刷新状态</button>
      </div>

      <div v-if="!relationId" class="ui-notice ui-notice-error mt">
        <span class="ui-notice-icon">!</span>
        <span>当前没有进行中的关系，无法评价或解绑。请先在「找教练」发起绑定申请。</span>
      </div>
      <div v-else-if="!canUnbind" class="ui-notice ui-notice-error mt">
        <span class="ui-notice-icon">!</span>
        <span>{{ blockReason }}</span>
      </div>
      <div v-else class="ui-notice ui-notice-ok mt">
        <span class="ui-notice-icon">&#10003;</span>
        <span>当前状态允许解绑：确认后关系进入「已解绑」，四类授权全部回收，教练名额同步释放。</span>
      </div>
    </div>

    <div class="card"><p class="card-title">评价教练<span class="muted" v-if="coachName"> · {{ coachName }}</span></p><div class="grid">
      <div class="field"><label>评分 1-5</label><input class="input" v-model.number="score" type="number" min="1" max="5" /></div>
      <div class="field"><label>评语</label><input class="input" v-model="content" /></div></div>
      <button class="btn mt" :disabled="!relationId" @click="evaluate">提交评价</button></div>

    <div class="card"><p class="card-title">解绑并回收授权</p><div class="row">
      <div class="field"><label>终止原因</label><input class="input" v-model="reason" /></div>
      <button class="btn btn-ghost" :disabled="!canUnbind" @click="unbind">确认解绑</button></div>
      <p v-if="!canUnbind && blockReason" class="muted">{{ blockReason }}</p></div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { api28 } from '@/api/review'
import { api11 } from '@/api/relation'
import { currentRelation } from '@/api/common'
import { label, RelationStatus } from '@/types/enums'

const relationId = ref('')
const relationStatus = ref('')
const coachName = ref('')
const score = ref(5)
const content = ref('指导很专业')
const reason = ref('训练周期结束')

const statusText = computed(() =>
  relationStatus.value ? label(RelationStatus, relationStatus.value) : '无进行中关系')
const canUnbind = computed(() =>
  ['RS_02', 'RS_03', 'RS_04', 'RS_05', 'RS_06'].includes(relationStatus.value))
const statusTagClass = computed(() => canUnbind.value ? 'tag-ok' : 'tag-warn')
const blockReason = computed(() => {
  if (!relationId.value) return '请先发起绑定申请'
  if (relationStatus.value === 'RS_07') return '该关系已解绑，无需重复操作'
  return '当前关系状态不支持解绑，请刷新状态后再试'
})

async function evaluate() {
  if (!relationId.value) { fail(new Error('当前没有可评价的关系')); return }
  try { await api28({ relationId: relationId.value, score: score.value, content: content.value });
    done('评价已提交') } catch (e) { fail(e) }
}
async function unbind() {
  if (!canUnbind.value) { fail(new Error(blockReason.value)); return }
  try {
    await api11(relationId.value, reason.value)
    done('已解绑，四类授权全部回收')
    await load()
  } catch (e) { fail(e) }
}
async function load() {
  try {
    const c = await currentRelation()
    relationId.value = c.relation ? c.relation.relationId : ''
    relationStatus.value = c.relation ? c.relation.relationStatus : ''
    coachName.value = c.coachName || ''
  } catch (e) { fail(e) }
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
