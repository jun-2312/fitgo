<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">03</span>
        <div>
          <h1>个人中心</h1>
          <p class="ui-page-sub">体测采集 · 生效画像 · 目标基线　FR-02 · API-05</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">个人中心汇总你的体测记录、生效画像与目标基线；教练需经你授权后才能查看这些数据。</p>

    <div class="card">
      <p class="card-title">我的头像</p>
      <AvatarUploadCard :url="info.avatarUrl" :name="displayName" @updated="onAvatarUpdated" />
    </div>

    <div class="card">
      <p class="card-title">个人信息</p>
      <table>
        <tr><th>姓名</th><td>{{ info.realName || (info.nickname ? info.nickname + '（昵称）' : '未填') }}</td></tr>
        <tr><th>性别</th><td>{{ info.gender ? label(GenderLabel, info.gender) : '未填' }}</td></tr>
        <tr><th>年龄</th><td>{{ info.age != null ? info.age + ' 岁' : (info.birthDate ? info.birthDate : '未填出生日期') }}</td></tr>
      </table>
      <p class="muted mt">姓名和年龄会展示给已授权的教练，用于安排动作与强度；年龄由出生日期实时计算。</p>
      <div class="row mt"><router-link class="btn btn-ghost" to="/student/profile/edit">编辑个人信息 / 体测</router-link></div>
    </div>

    <div class="card">
      <p class="card-title">快捷操作</p>
      <div class="page-actions">
        <router-link class="btn" to="/student/profile/edit">{{ profile ? '更新体测记录' : '填写体测记录' }}</router-link>
        <router-link class="btn btn-ghost" to="/student/coaches">我的教练</router-link>
        <router-link class="btn btn-ghost" to="/student/grants/consent">数据授权</router-link>
        <router-link class="btn btn-ghost" to="/student/privacy">隐私中心</router-link>
      </div>
      <p class="muted mt">首次使用请先「填写体测记录」，系统会据此生成画像版本与目标基线。</p>
    </div>

    <div class="card">
      <p class="card-title">生效画像</p>
      <router-link v-if="!profile" class="ui-empty-inline ui-empty-action" to="/student/profile/edit">
        <div class="ui-empty-icon">👤</div>
        <div>
          <strong>暂无画像</strong>
          <span>点此填写体测记录（身高、体重、训练年限、每周天数、目标类型；体脂率不知道可以留空），提交后立即生成画像。</span>
        </div>
        <span class="ui-empty-go">去填写 →</span>
      </router-link>
      <table v-else>
        <tr><th>训练水平</th><td>{{ profile.levelTag }}</td></tr>
        <tr><th>目标倾向</th><td>{{ profile.goalTendency || '—' }}</td></tr>
        <tr><th>画像版本</th><td>v{{ profile.versionNo }}</td></tr>
        <tr><th>身高 / 体重</th><td>{{ profile.heightCm }} cm / {{ profile.weightKg }} kg</td></tr>
        <tr><th>体脂率</th><td>{{ profile.bodyFatPct != null ? profile.bodyFatPct + '%' : '未填' }}</td></tr>
        <tr><th>训练基础</th><td>{{ trainingBaseText }}</td></tr>
        <tr v-if="profile.bodyShape"><th>体型（自评）</th><td>{{ label(BodyShapeLabel, profile.bodyShape) }}</td></tr>
        <tr v-if="profile.targetMuscles?.length"><th>目标肌群</th><td>{{ muscleText }}</td></tr>
        <tr v-if="jointEntries.length"><th>关节情况</th><td>{{ jointEntries.map(j => j.text).join('；') }}</td></tr>
        <tr><th>每周可用天数</th><td>{{ profile.weeklyDays }}</td></tr>
      </table>
      <div v-if="profile" class="row mt">
        <router-link class="btn btn-ghost" to="/student/profile/edit">更新体测记录</router-link>
      </div>
    </div>

    <div class="card">
      <p class="card-title">目标基线（DT-03）</p>
      <router-link v-if="!baseline" class="ui-empty-inline ui-empty-action" to="/student/profile/edit">
        <div class="ui-empty-icon">🎯</div>
        <div>
          <strong>暂无目标基线</strong>
          <span>提交体测时选择目标类型与期望周期，系统会自动生成目标基线。</span>
        </div>
        <span class="ui-empty-go">去填写 →</span>
      </router-link>
      <div v-else class="schedule-strip">
        <span class="tag">{{ label(GoalTypeLabel, baseline.goalType) }}</span>
        <span class="muted">期望 {{ baseline.expectedWeeks }} 周</span>
        <span class="muted">起点 {{ baseline.baselineAt }}</span>
      </div>
    </div>

    <ChangePasswordCard />

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { api05, accountBasic } from '@/api/profile'
import type { AvatarView, BasicInfoDTO, ProfileDTO, GoalBaselineDTO } from '@/types/dto'
import { label, GoalTypeLabel, BodyShapeLabel, MuscleLabel, JointLabel, JointLevelLabel, GenderLabel } from '@/types/enums'
import ChangePasswordCard from '@/components/ChangePasswordCard.vue'
import AvatarUploadCard from '@/components/AvatarUploadCard.vue'
const profile = ref<ProfileDTO | null>(null)
const baseline = ref<GoalBaselineDTO | null>(null)
const info = ref<BasicInfoDTO>({})
const displayName = computed(() => info.value.realName || info.value.nickname || '学员')
function onAvatarUpdated(v: AvatarView) {
  info.value = { ...info.value, avatarKey: v.avatarKey ?? null, avatarUrl: v.avatarUrl }
}
onMounted(async () => {
  try { const b = await accountBasic(); if (b) info.value = b } catch { /* 个人信息失败不阻断画像展示 */ }
  try { const r = await api05(); profile.value = r.profile; baseline.value = r.baseline }
  catch (e) { fail(e) }
})
const trainingBaseText = computed(() => {
  const p = profile.value
  if (!p) return '—'
  if (p.hasTrainingBase === false) return '无系统训练基础'
  if (p.trainingMonths == null) return '—'
  const m = p.trainingMonths
  const dur = m >= 12 ? `${m} 个月（约 ${(m / 12).toFixed(1)} 年）` : `${m} 个月`
  return p.trainingFreqPerWeek != null ? `${dur} · 每周 ${p.trainingFreqPerWeek} 练` : dur
})
const muscleText = computed(() => {
  const list = profile.value?.targetMuscles || []
  return list.map((c, i) => `${i + 1}. ${label(MuscleLabel, c)}`).join('　')
})
const jointEntries = computed(() => {
  const flags = profile.value?.jointFlags || {}
  return Object.entries(flags).map(([k, v]) => ({
    text: `${label(JointLabel, k)}：${label(JointLevelLabel, v)}`,
  }))
})
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>
