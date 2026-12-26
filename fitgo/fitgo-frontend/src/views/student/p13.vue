<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">13</span>
        <div>
          <h1>反馈接收与在线提问</h1>
          <p class="ui-page-sub">FR-12 · API-24、25</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">提问与回复统一落在你的互动记录里，教练回复后会出现在下方。</p>

    <div class="card">
      <p class="card-title">发起提问<span class="muted" v-if="coachName"> · 给 {{ coachName }}</span></p>
      <div class="row">
        <div class="field"><label>问题内容</label><input class="input" v-model="content" placeholder="例如：今天深蹲腰部有点酸，要不要降重量？" /></div>
        <button class="btn" :disabled="busy || !content" @click="ask">{{ busy ? '提交中…' : '提交提问' }}</button>
      </div>
      <p class="field-hint" v-if="!relationId">当前还没有进行中的指导关系，提问会先记录，绑定教练后即可看到。</p>
    </div>

    <div class="card">
      <div class="apply-head">
        <p class="card-title">互动记录 <span class="muted" v-if="list.length">（{{ list.length }} 条）</span></p>
        <button class="btn btn-ghost btn-sm" @click="load">刷新</button>
      </div>
      <div v-if="!list.length" class="ui-empty-inline">
        <div class="ui-empty-icon">💬</div>
        <div><strong>还没有互动记录</strong><span>提交提问后，你和教练的问答都会出现在这里。</span></div>
      </div>
      <div v-else class="ui-item-list">
        <div v-for="(it, i) in list" :key="i" class="ui-item feedback-item">
          <span class="ui-item-title">{{ it.content || '（无内容）' }}</span>
          <span class="ui-item-meta">{{ it.msgType === 'QUESTION' ? '提问' : it.msgType === 'REPLY' ? '回复' : (it.msgType || '消息') }}</span>
          <span class="ui-item-meta" v-if="it.refType">{{ label(RefTypeLabel, it.refType) }}</span>
        </div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { api24 } from '@/api/feedback'
import { feedbackList, currentRelation } from '@/api/common'
import { label, RefTypeLabel } from '@/types/enums'
interface FeedbackItem {
  content?: string; msgType?: string; refType?: string; refId?: string; relationId?: string
}
const content = ref('')
const coachName = ref('')
const relationId = ref('')
const list = ref<FeedbackItem[]>([])
const busy = ref(false)

async function ask() {
  if (!content.value) { fail('请先填写问题内容'); return }
  busy.value = true
  try { await api24({ content: content.value }); done('提问已提交，教练回复后会出现在下方'); content.value = ''; await load() }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function load() {
  if (!relationId.value) { list.value = []; return }
  try { list.value = await feedbackList(relationId.value) as FeedbackItem[] } catch (e) { fail(e) }
}
/** 关系由系统自动识别，用户不需要知道任何 ID。 */
async function init() {
  try {
    const c = await currentRelation()
    relationId.value = c.relation ? c.relation.relationId : ''
    coachName.value = c.coachName || ''
    await load()
  } catch (e) { fail(e) }
}
onMounted(init)

const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.apply-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
</style>
