<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">15</span>
        <div>
          <h1>周期复盘与计划调整</h1>
          <p class="ui-page-sub">FR-14 · API-27、14、29</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>
    <p class="ui-page-note">提交复盘结论后关系进入「周期复盘」，之后可调整计划或续约进入下一周期。</p>

    <div class="card">
      <p class="card-title">选择复盘对象</p>
      <div v-if="!students.length" class="ui-empty-inline">
        <div class="ui-empty-icon">👥</div>
        <div><strong>还没有服务中的学员</strong><span>需先处理绑定申请，关系进入「服务中」后才能复盘。</span></div>
        <router-link class="btn ui-empty-btn" to="/coach/relations">去处理申请 →</router-link>
      </div>
      <div v-else class="grid">
        <div class="field">
          <label>服务中学员</label>
          <select class="input" v-model="selected" @change="onSelect">
            <option v-for="r in students" :key="r.relationId" :value="String(r.relationId)">
              {{ r.studentName || ('学员 ' + String(r.studentId).slice(-4)) }} · {{ r.studentPhoneMasked || '未绑定手机号' }} · {{ label(RelationStatus, r.relationStatus) }}
            </option>
          </select>
        </div>
        <div class="field">
          <label>计划版本（调整时生成新版本）</label>
          <select class="input" v-model="planId" :disabled="!versions.length">
            <option value="">{{ versions.length ? '请选择计划版本' : '该学员暂无计划' }}</option>
            <option v-for="v in versions" :key="v.planId" :value="String(v.planId)">
              v{{ v.versionNo }} · {{ v.totalWeeks }} 周 · {{ v.splitPattern }} · {{ label(PlanStatusLabel, v.status) }}
            </option>
          </select>
        </div>
        <div class="field">
          <label>复盘结论</label>
          <textarea class="input conclusion" v-model="conclusion" maxlength="500" rows="4"
            placeholder="例如：本周期执行稳定，下周期提升 5% 强度"></textarea>
          <span class="counter">{{ conclusion.length }} / 500</span>
        </div>
      </div>
      <div class="row mt">
        <button class="btn" :disabled="!selected || busy" @click="conclude">{{ busy ? '提交中…' : '提交复盘结论' }}</button>
        <button class="btn btn-ghost" :disabled="!planId || busy" @click="newVersion">生成计划新版本</button>
        <button class="btn btn-ghost" :disabled="!selected || busy" @click="renew">
          {{ currentStatus === 'RS_04' ? '复盘并续约下一周期' : '续约进入下一周期' }}
        </button>
        <router-link class="btn btn-ghost" :to="{ path: '/coach/students/report' }">先看该学员训练与报告 →</router-link>
      </div>
      <p class="field-hint">
        「生成计划新版本」会在所选计划上复制一份可编辑版本并展开日课；「续约」把关系从周期复盘拉回服务中，周期号 +1。
        复盘前建议先看「学员报告」：那里有出勤、按肌群的周组数和学员自己填的疲劳/疼痛，比凭印象写结论可靠。
      </p>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { api27 } from '@/api/review'
import { api14 } from '@/api/plan'
import { api29 } from '@/api/relation'
import { coachStudents, planVersions } from '@/api/common'
import type { PlanVersionDTO, RelationView } from '@/types/dto'
import { label, PlanStatusLabel, RelationStatus } from '@/types/enums'

const students = ref<RelationView[]>([])
const versions = ref<PlanVersionDTO[]>([])
const selected = ref('')      // 关系（内部用）
const planId = ref('')
const conclusion = ref('本周期执行稳定，下周期提升 5% 强度')
const busy = ref(false)

async function loadStudents() {
  try {
    students.value = await coachStudents()
    if (students.value.length) { selected.value = String(students.value[0].relationId); await loadVersions() }
  } catch (e) { fail(e) }
}
async function loadVersions() {
  versions.value = []
  planId.value = ''
  if (!selected.value) return
  try {
    versions.value = await planVersions(selected.value)
    if (versions.value.length) planId.value = String(versions.value[0].planId)
  } catch (e) { fail(e) }
}
function onSelect() { loadVersions() }

async function conclude() {
  if (!selected.value) return
  busy.value = true
  try { await api27(selected.value, { conclusion: conclusion.value }); done('复盘结论已提交，关系进入「周期复盘」') }
  catch (e) { fail(e) } finally { busy.value = false }
}
async function newVersion() {
  if (!planId.value) return
  busy.value = true
  try {
    const r = await api14(planId.value, { changeSummary: '周期复盘后调整' })
    done('已生成新版本 v' + r.versionNo + '，展开日课 ' + r.scheduleCount + ' 天')
    await loadVersions()
  } catch (e) { fail(e) } finally { busy.value = false }
}
const currentStatus = computed(() =>
  students.value.find(r => String(r.relationId) === selected.value)?.relationStatus || '')
async function renew() {
  if (!selected.value) return
  busy.value = true
  try {
    // 服务中（RS_04）不能直接续约：先提交复盘结论进入 RS_06，再续约回 RS_04，一次点击完成两步。
    if (currentStatus.value === 'RS_04') {
      if (!conclusion.value.trim()) { fail('请先填写复盘结论，再续约'); return }
      await api27(selected.value, { conclusion: conclusion.value.trim() })
    }
    await api29(selected.value)
    done('续约成功，关系回到「服务中」，周期号 +1')
    await loadStudents()
  } catch (e) { fail(e) } finally { busy.value = false }
}

onMounted(loadStudents)

const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.conclusion { min-height: 108px; resize: vertical; line-height: 1.7; font-family: inherit; }
.counter { display: block; margin-top: 4px; font-size: 11px; color: var(--fit-grey); text-align: right; }
</style>
