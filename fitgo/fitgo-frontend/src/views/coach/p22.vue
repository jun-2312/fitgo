<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">22</span>
        <div>
          <h1>教练个人中心</h1>
          <p class="ui-page-sub">FR-06 附属 · /coach/profile</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>
    <p class="ui-page-note">
      姓名与资质状态由管理员审核维护，不可自改；教龄、擅长领域、擅长人群与简介由你维护，学员在「找教练」时看到的就是这些。
    </p>

    <div v-if="loading" class="card"><span class="muted">正在加载资料…</span></div>

    <template v-else-if="profile">
      <div class="card">
        <p class="card-title">我的头像</p>
        <AvatarUploadCard :url="profile.avatarUrl" :name="profile.displayName" @updated="onAvatarUpdated" />
      </div>

      <div class="card">
        <p class="card-title">资质与服务状态（只读）</p>
        <div class="info-grid">
          <div class="info"><span>姓名</span><b>{{ profile.displayName }}</b></div>
          <div class="info"><span>手机号</span><b>{{ profile.phoneMasked }}</b></div>
          <div class="info"><span>资质状态</span><b :class="statusClass(profile.certStatus)">{{ label(CertStatusLabel, profile.certStatus) }}</b></div>
          <div class="info"><span>服务状态</span><b :class="statusClass(profile.serviceStatus)">{{ label(ServiceStatusLabel, profile.serviceStatus) }}</b></div>
          <div class="info"><span>在服学员</span><b>{{ profile.activeStudentCnt }} / 20</b></div>
        </div>
        <p class="hint">资质状态为「待审」时不会出现在学员的教练列表里；被驳回请联系管理员复核。</p>
      </div>

      <div class="card">
        <p class="card-title">我的画像</p>
        <div class="grid">
          <div class="field">
            <label>从业年限（年）</label>
            <input class="input" type="number" min="0" max="60" v-model.number="form.yearsOfExp" placeholder="例如 3" />
          </div>
          <div class="field">
            <label>个人简介（≤500 字）</label>
            <input class="input" v-model="form.intro" maxlength="500" placeholder="例如：带过 40+ 位零基础学员，擅长用动作分解降低受伤风险" />
          </div>
        </div>

        <p class="sub-title mt">擅长领域（最多 6 项，点选即添加）</p>
        <div class="chips">
          <button v-for="t in SPECIALTY_OPTIONS" :key="t" class="chip" :class="{ on: form.specialtyTags.includes(t) }"
            @click="toggle(form.specialtyTags, t)">{{ t }}</button>
        </div>
        <div class="row mt">
          <input class="input" v-model="customSpecialty" maxlength="20" placeholder="没有合适的？自己写一个" />
          <button class="btn btn-ghost" :disabled="!customSpecialty.trim()" @click="addSpecialty">添加</button>
        </div>
        <p class="hint">已选：{{ form.specialtyTags.length ? form.specialtyTags.join('、') : '未选择' }}（顺序不影响匹配）</p>

        <p class="sub-title mt">擅长人群／目标（最多 6 项）</p>
        <div class="chips">
          <button v-for="t in AUDIENCE_OPTIONS" :key="t" class="chip" :class="{ on: form.audienceTags.includes(t) }"
            @click="toggle(form.audienceTags, t)">{{ t }}</button>
        </div>
        <div class="row mt">
          <input class="input" v-model="customAudience" maxlength="20" placeholder="例如：长期出差人群" />
          <button class="btn btn-ghost" :disabled="!customAudience.trim()" @click="addAudience">添加</button>
        </div>

        <button class="btn mt" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存画像' }}</button>
        <p class="hint">保存后学员端「找教练」按擅长领域筛选立刻生效；已生成的历史关系不受影响。</p>
      </div>

      <div class="card">
        <p class="card-title">学员评价</p>
        <div v-if="evalLoading" class="muted">正在加载评价…</div>
        <template v-else>
          <div class="eval-summary">
            <strong class="eval-avg">{{ evals && evals.avg != null ? '★ ' + Number(evals.avg).toFixed(1) : '暂无评分' }}</strong>
            <span class="muted">累计 {{ evals ? evals.count : 0 }} 条学员评价 · 学员在「找教练」看到的评分即来自这里</span>
          </div>
          <div v-if="evals && evals.rows.length" class="eval-list">
            <div v-for="r in evals.rows" :key="r.evaluationId" class="eval-row">
              <div class="eval-head">
                <span class="eval-star">{{ stars(r.score) }}</span>
                <span class="muted">{{ r.studentName || '学员' }} · 第 {{ r.cycleNo || 1 }} 期 · {{ r.evaluatedAt || '' }}</span>
              </div>
              <p class="eval-body">{{ r.content || '学员未填写文字评价' }}</p>
            </div>
          </div>
          <p v-else class="hint">还没有学员评价。学员在「阶段报告」页评价后，评分会汇总到学员端的教练列表里。</p>
        </template>
      </div>

      <ChangePasswordCard />
    </template>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { coachProfile, saveCoachProfile } from '@/api/coach'
import { coachEvaluations } from '@/api/review'
import type { AvatarView, CoachEvaluationsView, CoachProfileDTO, CoachProfileView } from '@/types/dto'
import { CertStatusLabel, ServiceStatusLabel, label } from '@/types/enums'
import ChangePasswordCard from '@/components/ChangePasswordCard.vue'
import AvatarUploadCard from '@/components/AvatarUploadCard.vue'

const SPECIALTY_OPTIONS = [
  '增肌与力量训练', '减脂与体态管理', '康复与关节保护', '力量举三大项',
  '女性塑形', '青少年体能', '产后恢复', '跑步与耐力', '柔韧与活动度',
]
const AUDIENCE_OPTIONS = [
  '零基础', '久坐上班族', '中老年', '学生党', '关节伤病者', '备赛选手', '产后女性',
]

const profile = ref<CoachProfileView | null>(null)
const form = ref<{ yearsOfExp?: number | null; intro?: string | null; specialtyTags: string[]; audienceTags: string[] }>({
  yearsOfExp: null, intro: '', specialtyTags: [], audienceTags: [],
})
const customSpecialty = ref('')
const customAudience = ref('')
const loading = ref(true)
const saving = ref(false)
const err = ref('')
const ok = ref('')
const evals = ref<CoachEvaluationsView | null>(null)
const evalLoading = ref(true)

onMounted(async () => {
  try {
    const p = await coachProfile()
    profile.value = p
    form.value = {
      yearsOfExp: p.yearsOfExp ?? null, intro: p.intro ?? '',
      specialtyTags: [...(p.specialtyTags || [])], audienceTags: [...(p.audienceTags || [])],
    }
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { loading.value = false }
  try {
    evals.value = await coachEvaluations(20)
  } catch {
    // 评分加载失败不阻塞资料编辑，卡片会显示「暂无评分」
    evals.value = { avg: null, count: 0, rows: [] }
  } finally {
    evalLoading.value = false
  }
})

function stars(score: number | null | undefined) {
  const n = Math.max(0, Math.min(5, Math.round(Number(score) || 0)))
  return '★'.repeat(n) + '☆'.repeat(5 - n)
}

function toggle(list: string[], t: string) {
  const i = list.indexOf(t)
  if (i >= 0) list.splice(i, 1)
  else if (list.length < 6) list.push(t)
  else err.value = '最多选 6 项，先取消一个再选。'
}

function pushTag(list: string[], raw: string) {
  const v = raw.trim()
  if (!v) return false
  if (list.includes(v)) return true
  if (list.length >= 6) { err.value = '最多选 6 项，先取消一个再选。'; return false }
  list.push(v)
  err.value = ''
  return true
}
function addSpecialty() { if (pushTag(form.value.specialtyTags, customSpecialty.value)) customSpecialty.value = '' }
function addAudience() { if (pushTag(form.value.audienceTags, customAudience.value)) customAudience.value = '' }

async function save() {
  saving.value = true; err.value = ''; ok.value = ''
  try {
    const payload: CoachProfileDTO = {
      yearsOfExp: form.value.yearsOfExp ?? undefined,
      intro: form.value.intro || undefined,
      specialtyTags: form.value.specialtyTags,
      audienceTags: form.value.audienceTags,
    }
    const p = await saveCoachProfile(payload)
    profile.value = p
    form.value = {
      yearsOfExp: p.yearsOfExp ?? null, intro: p.intro ?? '',
      specialtyTags: [...(p.specialtyTags || [])], audienceTags: [...(p.audienceTags || [])],
    }
    ok.value = '已保存，学员端展示同步更新。'
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { saving.value = false }
}

function onAvatarUpdated(v: AvatarView) {
  if (!profile.value) return
  profile.value = { ...profile.value, avatarKey: v.avatarKey ?? null, avatarUrl: v.avatarUrl }
}

function statusClass(v: string) {
  if (v === 'PASSED' || v === 'AVAILABLE') return 'good'
  if (v === 'REJECTED' || v === 'DISABLED' || v === 'EXPIRED') return 'bad'
  return 'warn'
}
</script>

<style scoped>
.info-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 12px; }
.info { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.info span { display: block; font-size: 12px; color: var(--fit-grey); margin-bottom: 4px; }
.info b { font-size: 14px; color: var(--fit-ink); }
.info b.good { color: var(--fit-success); }
.info b.warn { color: var(--fit-warn); }
.info b.bad { color: var(--fit-danger); }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 14px; }
.chips { display: flex; flex-wrap: wrap; gap: 8px; }
.chip { padding: 5px 11px; border-radius: 999px; font-size: 12.5px; border: 1px solid var(--fit-border); background: #fff; color: var(--fit-ink-soft); cursor: pointer; }
.chip.on { background: var(--fit-primary-soft); border-color: #FFD2BF; color: var(--fit-primary); font-weight: 700; }
.sub-title { font-size: 13px; font-weight: 700; color: var(--fit-ink); margin: 18px 0 10px; }
.hint { margin: 10px 0 0; font-size: 12.5px; line-height: 1.7; color: var(--fit-grey); }
.eval-summary { display: flex; flex-wrap: wrap; align-items: baseline; gap: 10px; padding: 12px 14px; border-radius: var(--fit-radius-sm); background: var(--fit-primary-soft); }
.eval-avg { font-size: 20px; color: var(--fit-primary-dark); }
.eval-list { margin-top: 12px; display: flex; flex-direction: column; gap: 10px; }
.eval-row { padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; }
.eval-head { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; font-size: 12.5px; }
.eval-star { color: #E8A13A; letter-spacing: 1px; font-size: 13px; }
.eval-body { margin: 8px 0 0; font-size: 13.5px; line-height: 1.7; color: var(--fit-ink); white-space: pre-wrap; }
</style>
