<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">07</span>
        <div>
          <h1>教练学员画像查看</h1>
          <p class="ui-page-sub">FR-06 · API-12</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>
    <p class="ui-page-note">★ 需 PROFILE_BODY 授权，未授权返回 40901；优先从已绑定学员中选择，不必手动抄 ID</p>

    <div class="card">
      <div class="apply-head">
        <div>
          <p class="card-title">选择学员</p>
          <p class="muted">共 {{ students.length }} 名服务中学员 · 直接选名字即可，不需要编号</p>
        </div>
        <button class="btn btn-ghost" @click="loadStudents">刷新学员列表</button>
      </div>

      <div v-if="students.length">
        <div class="row mt">
          <div class="field">
            <label>选择学员</label>
            <select class="input" v-model="selectedKey" @change="choose">
              <option value="">— 请选择学员 —</option>
              <option v-for="r in students" :key="r.relationId" :value="r.studentId">
                {{ r.studentName || '未命名学员' }} · {{ r.studentPhoneMasked || '未绑定手机号' }}
                （{{ r.profileGranted ? '已开启画像授权' : '未开启画像授权' }}）
              </option>
            </select>
          </div>
        </div>
        <div class="student-chips">
          <button v-for="r in students" :key="r.relationId" class="student-chip"
            :class="{ active: selectedKey === r.studentId }" @click="pick(r)">
            <span class="chip-avatar">
              <img v-if="r.studentAvatarUrl && !brokenAvatars[r.studentId]" :src="r.studentAvatarUrl"
                :alt="(r.studentName || '学员') + '头像'" @error="avatarError(r.studentId)" />
              <template v-else>{{ (r.studentName || '学').slice(0, 1) }}</template>
            </span>
            <span class="chip-body">
              <strong>{{ r.studentName || '未命名学员' }}</strong>
            </span>
            <span class="tag" :class="r.profileGranted ? 'tag-ok' : 'tag-warn'">
              {{ r.profileGranted ? '画像已授权' : '待授权' }}
            </span>
          </button>
        </div>
      </div>
      <div v-else class="ui-empty-inline">
        <div class="ui-empty-icon">👥</div>
        <div>
          <strong>暂无可查看的学员</strong>
          <span>学员发起绑定后，你需在「绑定申请」中同意；学员随后在授权页开启「个人画像与体测数据」，才会出现在这里。</span>
        </div>
      </div>

      <div class="row mt">
        <button class="btn" :disabled="!sid" @click="load">查看画像</button>
        <router-link class="btn btn-ghost" to="/coach/relations">去处理绑定申请</router-link>
      </div>
    </div>

    <div class="card" v-if="profile">
      <p class="card-title">画像快照<span v-if="current"> · {{ current.studentName || '该学员' }}</span></p>
      <table><tr><th>姓名</th><td>{{ profile.realName || profile.nickname || '未填' }}</td></tr>
        <tr><th>性别 / 年龄</th><td>{{ profile.gender ? label(GenderLabel, profile.gender) : '未填' }} / {{ profile.age != null ? profile.age + ' 岁' : '未填' }}</td></tr>
        <tr><th>训练水平</th><td>{{ profile.levelTag }}</td></tr>
        <tr><th>目标倾向</th><td>{{ profile.goalTendency || '—' }}</td></tr>
        <tr><th>身高 / 体重</th><td>{{ profile.heightCm }} / {{ profile.weightKg }}</td></tr>
        <tr><th>体脂率</th><td>{{ profile.bodyFatPct != null ? profile.bodyFatPct + '%' : '未填' }}</td></tr>
        <tr><th>训练基础</th><td>{{ trainingBaseText }}</td></tr>
        <tr v-if="profile.bodyShape"><th>体型（自评）</th><td>{{ label(BodyShapeLabel, profile.bodyShape) }}</td></tr>
        <tr v-if="profile.targetMuscles?.length"><th>目标肌群</th><td>{{ muscleText }}</td></tr>
        <tr v-if="jointEntries.length"><th>关节情况</th><td>{{ jointEntries.map(j => j.text).join('；') }}</td></tr>
      </table>
    </div>

    <div class="card" v-if="advice">
      <p class="card-title">计划参数建议<span class="muted"> · 系统给依据，你定参数</span></p>
      <p class="muted">{{ advice.levelBasis }}，训练水平 {{ advice.levelTag }}。</p>
      <div class="advice-grid">
        <div class="advice-cell"><span>块长</span><strong>{{ advice.blockWeeks }} 周</strong>
          <small>前 {{ advice.blockWeeks - 1 }} 周累积，第 {{ advice.blockWeeks }} 周减载</small></div>
        <div class="advice-cell"><span>每周强度递进</span><strong>+{{ advice.weeklyStepPct }} 点</strong>
          <small>块与块之间从块首重新起算</small></div>
        <div class="advice-cell"><span>减载降幅</span><strong>组数 −{{ advice.deloadSetCut }} · 强度 −{{ advice.deloadIntensityDrop }}</strong>
          <small>砍容量为主，强度只小幅回落</small></div>
        <div class="advice-cell"><span>建议训练日</span><strong>{{ advice.suggestedTrainingDays.map(d => WEEKDAYS[d - 1]).join('、') }}</strong>
          <small>按恢复间隔错开安排</small></div>
      </div>
      <p class="advice-note">{{ advice.deloadNote }}</p>
      <div class="advice-list">
        <p class="advice-h">为什么这样建议</p>
        <ul><li v-for="(r, i) in advice.reasons" :key="'r' + i">{{ r }}</li></ul>
      </div>
      <div v-if="advice.cautions.length" class="advice-list">
        <p class="advice-h">需要注意</p>
        <ul class="caution"><li v-for="(c, i) in advice.cautions" :key="'c' + i">{{ c }}</li></ul>
      </div>
      <div v-if="advice.loadNote" class="advice-list">
        <p class="advice-h">基于历史成绩的目标重量参考 <span class="muted small">（上次成绩 → 计划 → 进步曲线闭环）</span></p>
        <p class="muted small">{{ advice.loadNote }}</p>
        <table v-if="advice.loadSuggestions?.length" class="mt">
          <thead><tr><th>动作</th><th>最佳估算 1RM / 次数</th><th>建议起始重量</th><th>说明</th></tr></thead>
          <tbody><tr v-for="(s, i) in advice.loadSuggestions" :key="'l' + i">
            <td>{{ s.exerciseName }}</td>
            <td>{{ s.bestE1rmKg != null ? s.bestE1rmKg + ' kg' : (s.bestReps != null ? s.bestReps + ' 次' : '—') }}</td>
            <td>{{ s.suggestedWeightKg != null ? s.suggestedWeightKg + ' kg' : (s.bestReps != null ? '目标 ' + (s.bestReps + 1) + ' 次' : '—') }}</td>
            <td class="muted small">{{ s.note }}</td>
          </tr></tbody>
        </table>
      </div>
      <div class="row mt">
        <router-link class="btn" to="/coach/plan/edit">去编制计划</router-link>
        <span class="muted">参数在编制页可逐项改写，系统不会自动套用。</span>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}<br /><small v-if="err.includes('40901') || err.includes('未授权')">请让学员在「数据授权确认」页勾选「个人画像与体测数据」并重新提交。</small></span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { api12, apiPlanAdvice } from '@/api/profile'
import { coachStudents } from '@/api/common'
import type { ProfileDTO, RelationView, PlanAdviceDTO } from '@/types/dto'
import { label, BodyShapeLabel, MuscleLabel, JointLabel, JointLevelLabel, GenderLabel } from '@/types/enums'

const WEEKDAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const students = ref<RelationView[]>([])
const brokenAvatars = ref<Record<string, boolean>>({})
function avatarError(studentId: string) {
  brokenAvatars.value = { ...brokenAvatars.value, [studentId]: true }
}
const selectedKey = ref('')
const sid = ref('')
const profile = ref<ProfileDTO | null>(null)
const advice = ref<PlanAdviceDTO | null>(null)
const current = computed(() => students.value.find(r => r.studentId === sid.value) || null)
const trainingBaseText = computed(() => {
  const p = profile.value
  if (!p) return '—'
  if (p.hasTrainingBase === false) return '无系统训练基础'
  if (p.trainingMonths == null) return '—'
  const m = p.trainingMonths
  const dur = m >= 12 ? `${m} 个月（约 ${(m / 12).toFixed(1)} 年）` : `${m} 个月`
  return p.trainingFreqPerWeek != null ? `${dur} · 每周 ${p.trainingFreqPerWeek} 练` : dur
})
const muscleText = computed(() =>
  (profile.value?.targetMuscles || []).map((c, i) => `${i + 1}. ${label(MuscleLabel, c)}`).join('　'))
const jointEntries = computed(() =>
  Object.entries(profile.value?.jointFlags || {}).map(([k, v]) => ({
    text: `${label(JointLabel, k)}：${label(JointLevelLabel, v)}`,
  })))

async function loadStudents() {
  try {
    students.value = await coachStudents()
    brokenAvatars.value = {}
    const first = students.value.find(r => r.profileGranted) || students.value[0]
    if (first && !sid.value) pick(first)
  } catch (e) { fail(e) }
}

function pick(r: RelationView) {
  selectedKey.value = r.studentId
  sid.value = r.studentId
  load()
}

function choose() {
  const r = students.value.find(x => x.studentId === selectedKey.value)
  sid.value = r ? r.studentId : ''
  if (sid.value) load()
  else { profile.value = null; advice.value = null }
}

async function load() {
  if (!sid.value) { fail(new Error('请先选择一名学员')); return }
  try {
    profile.value = await api12(sid.value)
    done('已加载 ' + (current.value?.studentName || '该学员') + ' 的画像')
  } catch (e) { fail(e); profile.value = null }
  // 建议参数单独取：画像能看但没有建议时，不阻断画像展示
  try { advice.value = await apiPlanAdvice(sid.value) } catch { advice.value = null }
}

onMounted(loadStudents)
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>

<style scoped>
.apply-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.student-chips { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 10px; margin-top: 14px; }
.student-chip {
  display: flex; align-items: center; gap: 10px; text-align: left;
  padding: 11px 13px; border: 1px solid var(--fit-border);
  border-radius: 12px; background: #fff; cursor: pointer; font-family: inherit;
  transition: border-color .15s, box-shadow .15s, transform .15s;
}
.student-chip:hover { border-color: #FFD2BF; box-shadow: var(--fit-shadow-hover); transform: translateY(-1px); }
.student-chip.active { border-color: var(--fit-primary); background: var(--fit-primary-soft); }
.chip-avatar {
  width: 36px; height: 36px; border-radius: 10px; flex-shrink: 0;
  display: grid; place-items: center; color: #fff; font-weight: 700;
  background: linear-gradient(135deg, #FFA07A, var(--fit-primary));
  overflow: hidden; padding: 0;
}
.chip-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }
.chip-body { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.chip-body strong { font-size: 14px; color: var(--fit-ink); }
.chip-body small { font-size: 11px; color: var(--fit-grey); }
.advice-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 10px; margin: 12px 0; }
.advice-cell { background: #F3F0E8; border-radius: 10px; padding: 11px 13px; display: flex; flex-direction: column; gap: 3px; }
.advice-cell span { font-size: 12px; color: var(--fit-grey); }
.advice-cell strong { font-size: 15px; color: var(--fit-ink); }
.advice-cell small { font-size: 11px; color: var(--fit-grey); line-height: 1.4; }
.advice-note { font-size: 12px; color: var(--fit-grey); line-height: 1.6; margin: 0 0 10px;
  padding-left: 10px; border-left: 2px solid #FFD2BF; }
.advice-list { margin-top: 8px; }
.advice-h { font-size: 13px; font-weight: 700; margin: 0 0 6px; color: var(--fit-ink); }
.advice-list ul { margin: 0; padding-left: 18px; }
.advice-list li { font-size: 13px; line-height: 1.7; color: var(--fit-ink); }
.advice-list ul.caution li { color: #B45309; }
</style>
