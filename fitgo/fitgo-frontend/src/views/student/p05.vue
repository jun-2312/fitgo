<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">05</span>
        <div>
          <h1>绑定申请与邀请处理</h1>
          <p class="ui-page-sub">FR-03／FR-04 · API-07、08</p>
        </div>
      </div>
      <span class="ui-page-role">通用</span>
    </header>
    <p class="ui-page-note">双向确认后关系进入「已确认」；确认后才能到「授权」页开启数据权限</p>

    <div class="card">
      <p class="card-title">当前关系</p>
      <div class="ui-empty-inline" v-if="!relation">
        <div class="ui-empty-icon">🔗</div>
        <div><strong>暂无进行中的指导关系</strong><span>在下方选择一位教练，提交绑定申请即可开始。</span></div>
      </div>
      <div v-else>
        <div class="schedule-strip">
          <span class="tag">{{ label(RelationStatus, relation.relationStatus) }}</span>
          <span class="muted">教练 {{ coachName || '—' }}</span>
          <span class="muted" v-if="relation.cycleNo">第 {{ relation.cycleNo }} 周期</span>
        </div>
        <div v-if="relation.relationStatus === 'RS_02'" class="ui-notice ui-notice-error" style="margin-bottom:0">
          <span class="ui-notice-icon">!</span>
          <span>{{ relation.sourceType === 'STUDENT_APPLY'
            ? '你已发起申请，正在等待教练确认。教练同意后即可到「授权」页开启数据权限。'
            : '教练向你发起邀请，请点击下方按钮确认同意。' }}</span>
        </div>
      </div>
      <div class="row mt" v-if="relation && relation.relationStatus === 'RS_02'">
        <button v-if="canConfirm" class="btn" :disabled="busy" @click="confirm">确认同意</button>
        <button class="btn btn-ghost" :disabled="busy" @click="reject">
          {{ relation.sourceType === 'STUDENT_APPLY' ? '撤回申请' : '拒绝邀请' }}
        </button>
      </div>
    </div>

    <div class="card" v-if="!relation">
      <p class="card-title">发起绑定申请</p>
      <div class="row">
        <div class="field">
          <label>选择教练</label>
          <select class="input" v-model="coachId">
            <option value="">请选择一位教练</option>
            <option v-for="c in coaches" :key="c.coachId" :value="String(c.coachId)">
              {{ c.displayName }} · {{ c.specialty || '综合训练' }} · 在服学员 {{ c.activeStudentCnt }} 人{{ c.rating != null ? ' · ★' + c.rating : '' }}
            </option>
          </select>
        </div>
        <button class="btn" :disabled="!coachId || busy" @click="apply">提交申请</button>
      </div>
      <p class="field-hint">提交后需教练同意；同意后你再到「授权」页选择要开放的数据，教练才能看到你的画像与训练记录。</p>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { api06, api07, api08 } from '@/api/relation'
import { currentRelation } from '@/api/common'
import type { CoachView, RelationView } from '@/types/dto'
import { label, RelationStatus } from '@/types/enums'

const relation = ref<RelationView | null>(null)
const coachName = ref('')
const coaches = ref<CoachView[]>([])
const coachId = ref('')
const busy = ref(false)

/** 只有「教练邀请我」的待确认关系才需要我点同意；我自己发起的只需等待。 */
const canConfirm = computed(() =>
  !!relation.value && relation.value.relationStatus === 'RS_02' && relation.value.sourceType === 'COACH_INVITE')

async function load() {
  try {
    const c = await currentRelation()
    relation.value = c.relation
    coachName.value = c.coachName || ''
  } catch (e) { fail(e) }
}
async function loadCoaches() {
  try { coaches.value = await api06() } catch (e) { fail(e) }
}
async function apply() {
  if (!coachId.value) return
  busy.value = true
  try { await api07({ coachId: coachId.value }); await load(); done('绑定申请已提交，等待教练确认') }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function confirm() {
  if (!relation.value) return
  busy.value = true
  try { await api08(relation.value.relationId, { agree: true }); await load(); done('双向确认完成，可到「授权」页开启数据权限') }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function reject() {
  if (!relation.value) return
  busy.value = true
  try {
    const wasApply = relation.value.sourceType === 'STUDENT_APPLY'
    await api08(relation.value.relationId, { agree: false })
    await load()
    done(wasApply ? '已撤回绑定申请，可重新选择教练' : '已拒绝教练邀请')
  } catch (e) { fail(e) } finally { busy.value = false }
}
onMounted(() => { load(); loadCoaches() })

const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>
