<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">04</span>
        <div>
          <h1>教练浏览与匹配</h1>
          <p class="ui-page-sub">FR-03 · API-06、07</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">挑选认证教练发起绑定；仅展示公开信息，手机号等隐私不会返回。</p>

    <!-- 当前教练：一眼看清「我已经绑了谁」 -->
    <div v-if="activeRelation" class="current-banner" :class="statusTone">
      <div v-if="currentCoachAvatar" class="avatar avatar-lg avatar-photo">
        <img :src="currentCoachAvatar" :alt="currentName + ' 教练头像'" @error="coachAvatarError(currentCoachId)" />
      </div>
      <div v-else class="avatar avatar-lg" :style="avatarStyle(currentCoachId)">
        {{ currentName.slice(0, 1) }}
      </div>
      <div class="current-body">
        <div class="current-top">
          <span class="eyebrow">{{ activeRelation.relationStatus === 'RS_04' ? '你当前的指导教练' : '绑定进度' }}</span>
          <span class="tag" :class="activeRelation.relationStatus === 'RS_04' ? '' : 'tag-warn'">{{ statusLabel(activeRelation.relationStatus) }}</span>
        </div>
        <div class="current-name">{{ currentName }} <small>教练</small></div>
        <div class="current-meta">
          <span v-if="coachCertNo">资质 {{ coachCertNo }}</span>
          <span v-if="currentSpecialty">擅长 {{ currentSpecialty }}</span>
          <span>绑定于 {{ formatDate(activeRelation.startedAt) }}</span>
        </div>
        <p class="current-hint">{{ statusHint(activeRelation.relationStatus) }}</p>
      </div>
      <div class="current-actions">
        <button class="btn" @click="$router.push('/student/today')">查看今日训练</button>
        <button class="btn btn-ghost" @click="$router.push('/student/relation/end')">管理关系 / 解绑</button>
      </div>
    </div>
    <div v-else class="ui-empty-inline current-empty">
      <div class="ui-empty-icon">＋</div>
      <div><strong>尚未绑定教练</strong><span>从下方教练列表中选择一位，发起绑定申请即可开始训练。</span></div>
    </div>

    <!-- 筛选 -->
    <div class="card filter-card">
      <div class="row">
        <div class="field">
          <label>搜索教练（姓名 / 擅长方向）</label>
          <input v-model="keyword" class="input" placeholder="如 陈昊、增肌" @keyup.enter="load" />
        </div>
        <div class="field quick-field">
          <label>快速筛选</label>
          <div class="chips">
            <button v-for="s in quickSpecialties" :key="s" class="chip"
                    :class="{ active: specialty === s }" @click="pickSpecialty(s)">{{ s }}</button>
          </div>
        </div>
        <button class="btn search-btn" @click="load">查询</button>
      </div>
    </div>

    <!-- 反馈 -->
    <div v-if="err" class="ui-notice ui-notice-error">
      <span class="ui-notice-icon">!</span><span>{{ err }}</span>
      <button class="ui-notice-close" @click="err = ''" aria-label="关闭">×</button>
    </div>
    <div v-if="ok" class="ui-notice ui-notice-ok">
      <span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span>
      <button class="ui-notice-close" @click="ok = ''" aria-label="关闭">×</button>
    </div>

    <div class="section-head">
      <h2>教练列表 <span class="count">{{ coaches.length }}</span></h2>
      <span class="muted">共 {{ total }} 位认证教练</span>
    </div>

    <div class="grid coach-grid">
      <article v-for="c in coaches" :key="c.coachId" class="coach-card"
               :class="{ 'is-current': c.coachId === currentCoachId, 'is-busy': c.activeStudentCnt >= 20 }">
        <div class="card-head clickable" :title="'查看 ' + c.displayName + ' 教练的详细资料'" @click="openDetail(c)">
          <div v-if="c.avatarUrl && !brokenAvatars[c.coachId]" class="avatar avatar-photo">
            <img :src="c.avatarUrl" :alt="c.displayName + ' 教练头像'" @error="coachAvatarError(c.coachId)" />
          </div>
          <div v-else class="avatar" :style="avatarStyle(c.coachId)">{{ c.displayName.slice(0, 1) }}</div>
          <div class="head-text">
            <div class="coach-name">{{ c.displayName }} <small>教练</small></div>
          </div>
          <span v-if="c.coachId === currentCoachId" class="tag">当前</span>
          <span class="detail-hint">详情 ›</span>
        </div>

        <div class="specialty-line">
          <span class="tag tag-off">{{ c.specialty || '综合训练' }}</span>
          <span class="tag" :class="c.serviceStatus === 'AVAILABLE' ? 'tag-ok' : 'tag-off'">
            {{ c.serviceStatus === 'AVAILABLE' ? '可预约' : '暂不可约' }}
          </span>
        </div>

        <div class="rating-line" v-if="c.rating != null">★ {{ c.rating }} <span class="muted">（{{ c.ratingCount }} 条学员评价）</span></div>
        <div class="rating-line muted" v-else>暂无学员评价</div>

        <div class="capacity">
          <div class="capacity-row">
            <span>服务中学员</span>
            <strong>{{ c.activeStudentCnt }} <small>/ 20</small></strong>
          </div>
          <div class="capacity-track"><div class="capacity-fill" :style="{ width: Math.min(100, c.activeStudentCnt * 5) + '%' }"></div></div>
        </div>

        <button v-if="c.coachId === currentCoachId" class="btn mt btn-block" disabled>已是你的教练</button>
        <button v-else-if="activeRelation" class="btn mt btn-block" disabled title="需先解绑当前教练">需先解绑当前教练</button>
        <button v-else-if="c.serviceStatus !== 'AVAILABLE'" class="btn mt btn-block" disabled>暂不可预约</button>
        <button v-else class="btn mt btn-block" @click="apply(c)">发起绑定申请</button>
      </article>
    </div>

    <div v-if="!coaches.length && !loading" class="ui-empty">
      <div class="ui-empty-icon">🔍</div>
      <strong>没有符合条件的教练</strong>
      <p>试试更换关键词或筛选条件。</p>
    </div>

    <!-- 教练详情弹窗：只展示公开画像，不含手机号等隐私 -->
    <Teleport to="body">
      <div v-if="detailCoach" class="cd-mask" @click.self="closeDetail">
        <div class="cd-card" role="dialog" aria-modal="true" :aria-label="detailCoach.displayName + ' 教练资料'">
          <button class="cd-close" @click="closeDetail" aria-label="关闭">×</button>
          <div class="cd-head">
            <div v-if="detailCoach.avatarUrl && !brokenAvatars[detailCoach.coachId]" class="cd-avatar cd-avatar-photo">
              <img :src="detailCoach.avatarUrl" :alt="detailCoach.displayName + ' 教练头像'" @error="coachAvatarError(detailCoach.coachId)" />
            </div>
            <div v-else class="cd-avatar" :style="avatarStyle(detailCoach.coachId)">{{ detailCoach.displayName.slice(0, 1) }}</div>
            <div class="cd-ident">
              <div class="cd-name">{{ detailCoach.displayName }} <small>教练</small></div>
              <div class="cd-badges">
                <span class="tag" :class="detailCoach.serviceStatus === 'AVAILABLE' ? 'tag-ok' : 'tag-off'">
                  {{ detailCoach.serviceStatus === 'AVAILABLE' ? '可预约' : '暂不可约' }}
                </span>
                <span v-if="detailCoach.coachId === currentCoachId" class="tag">当前教练</span>
                <span v-if="detailCoach.rating != null" class="tag tag-warn">★ {{ detailCoach.rating }}（{{ detailCoach.ratingCount }} 条评价）</span>
              </div>
            </div>
          </div>

          <div class="cd-body">
            <div v-if="detailCoach.yearsOfExp != null" class="cd-block">
              <div class="cd-label">从业年限</div>
              <div class="cd-value">{{ detailCoach.yearsOfExp }} 年</div>
            </div>
            <div v-if="detailCoach.intro" class="cd-block">
              <div class="cd-label">个人简介</div>
              <div class="cd-value cd-intro">{{ detailCoach.intro }}</div>
            </div>
            <div v-if="detailCoach.specialtyTags && detailCoach.specialtyTags.length" class="cd-block">
              <div class="cd-label">擅长领域</div>
              <div class="cd-tags">
                <span v-for="t in detailCoach.specialtyTags" :key="t" class="tag tag-off">{{ t }}</span>
              </div>
            </div>
            <div v-if="detailCoach.audienceTags && detailCoach.audienceTags.length" class="cd-block">
              <div class="cd-label">擅长人群 / 目标</div>
              <div class="cd-tags">
                <span v-for="t in detailCoach.audienceTags" :key="t" class="tag tag-off">{{ t }}</span>
              </div>
            </div>
            <div class="cd-block">
              <div class="cd-label">服务中学员</div>
              <div class="cd-value">{{ detailCoach.activeStudentCnt }} / 20</div>
            </div>
            <p v-if="!detailCoach.intro && !(detailCoach.specialtyTags && detailCoach.specialtyTags.length) && !(detailCoach.audienceTags && detailCoach.audienceTags.length) && detailCoach.yearsOfExp == null" class="cd-empty">
              这位教练还没填写详细资料，可发起绑定后与教练沟通了解。
            </p>
          </div>

          <div class="cd-actions">
            <button class="btn btn-ghost" @click="closeDetail">关闭</button>
            <button v-if="detailCoach.coachId === currentCoachId" class="btn" disabled>已是你的教练</button>
            <button v-else-if="activeRelation" class="btn" disabled title="需先解绑当前教练">需先解绑当前教练</button>
            <button v-else-if="detailCoach.serviceStatus !== 'AVAILABLE'" class="btn" disabled>暂不可预约</button>
            <button v-else class="btn" @click="apply(detailCoach)">发起绑定申请</button>
          </div>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api06, api07 } from '@/api/relation'
import { currentRelation } from '@/api/common'
import { RelationStatus } from '@/types/enums'
import type { CoachView, RelationView } from '@/types/dto'

const coaches = ref<CoachView[]>([])
const total = ref(0)
const keyword = ref('')
const specialty = ref('')
const loading = ref(false)
const err = ref('')
const ok = ref('')
const activeRelation = ref<RelationView | null>(null)
const coachName = ref<string | null>(null)
const coachCertNo = ref<string | null>(null)
const coachAvatarUrl = ref<string | null>(null)
const brokenAvatars = ref<Record<string, boolean>>({})
const detailCoach = ref<CoachView | null>(null)
const currentCoachId = computed(() => activeRelation.value?.coachId ?? '')
const currentCoachAvatar = computed(() => {
  if (coachAvatarUrl.value && !brokenAvatars.value[currentCoachId.value]) return coachAvatarUrl.value
  const match = coaches.value.find(c => c.coachId === currentCoachId.value)
  return match?.avatarUrl && !brokenAvatars.value[match.coachId] ? match.avatarUrl : ''
})
function coachAvatarError(coachId: string) {
  brokenAvatars.value = { ...brokenAvatars.value, [coachId]: true }
}

function openDetail(c: CoachView) { detailCoach.value = c }
function closeDetail() { detailCoach.value = null }

const quickSpecialties = ['全部', '增肌与力量训练', '减脂与体态管理', '力量举基础', '功能性训练']

async function load() {
  loading.value = true
  err.value = ''
  try {
    const all = await api06(undefined)
    total.value = all.length
    const kw = keyword.value.trim().toLowerCase()
    const sp = specialty.value === '全部' ? '' : specialty.value
    coaches.value = all.filter(c => {
      const matchSp = !sp || (c.specialty || '').includes(sp)
      const matchKw = !kw || [c.displayName, c.specialty].some(v => (v || '').toLowerCase().includes(kw))
      return matchSp && matchKw
    })
  } catch (e) { fail(e) } finally { loading.value = false }
}

function pickSpecialty(s: string) {
  specialty.value = s
  load()
}

async function loadRelation() {
  try {
    const r = await currentRelation()
    activeRelation.value = r.relation
    coachName.value = r.coachName ?? null
    coachCertNo.value = r.coachCertNo ?? null
    coachAvatarUrl.value = r.coachAvatarUrl || null
  } catch { /* 关系接口失败不阻断教练浏览 */ }
}

const currentName = computed(() => {
  if (coachName.value) return coachName.value
  const match = coaches.value.find(c => c.coachId === currentCoachId.value)
  return match ? match.displayName : '教练'
})
const currentSpecialty = computed(() => coaches.value.find(c => c.coachId === currentCoachId.value)?.specialty || '')
const statusTone = computed(() => {
  const s = activeRelation.value?.relationStatus
  return s === 'RS_04' ? 'tone-active' : 'tone-pending'
})

function statusLabel(s: string) { return (RelationStatus as Record<string, string>)[s] || s }
function statusHint(s: string) {
  if (s === 'RS_02') return '申请已发出，等待教练确认；确认前无需重复申请。'
  if (s === 'RS_03') return '教练已确认，请完成数据授权后开始训练。'
  if (s === 'RS_06') return '当前处于周期复盘阶段，教练仍为你提供服务。'
  return '你可以查看今日训练，或前往管理关系页面解绑后更换教练。'
}
function formatDate(v?: string) { return v ? v.slice(0, 10) : '—' }

const AVATAR_COLORS = [
  ['#FF7A45', '#FFA07A'], ['#FF7A45', '#FFA07A'], ['#10B981', '#34D399'],
  ['#F59E0B', '#FBBF24'], ['#EC4899', '#F472B6'], ['#FF5A1F', '#FFB699'],
]
function avatarStyle(id: string) {
  const [a, b] = AVATAR_COLORS[Number(id.slice(-4) || 0) % AVATAR_COLORS.length]
  return { background: `linear-gradient(135deg, ${a}, ${b})` }
}

async function apply(c: CoachView) {
  err.value = ''
  ok.value = ''
  try {
    const r = await api07({ coachId: c.coachId })
    ok.value = `已向 ${c.displayName} 教练发起绑定申请，等待对方确认。`
    closeDetail()
    await loadRelation()
    await load()
  } catch (e) { fail(e) }
}

onMounted(() => { loadRelation(); load() })

function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
</script>

<style scoped>
.rating-line { font-size: 12px; color: #B45309; margin-top: 6px; font-weight: 600; }
.rating-line.muted { color: var(--fit-grey); font-weight: 400; }
/* P-04 特有结构：当前教练横幅（色板沿用全局设计变量） */
.current-banner {
  display: flex; align-items: center; gap: 20px; padding: 22px 24px; margin-bottom: 16px;
  border: 1px solid #FFD2BF; border-radius: var(--fit-radius);
  background: linear-gradient(120deg, var(--fit-primary-soft) 0%, #FFFCF7 60%, var(--fit-surface) 100%);
}
.current-banner.tone-pending {
  border-color: #FDE68A;
  background: linear-gradient(120deg, var(--fit-warn-soft) 0%, #FFFDF7 60%, var(--fit-surface) 100%);
}
.current-body { flex: 1; min-width: 0; }
.current-top { display: flex; align-items: center; gap: 12px; margin-bottom: 4px; }
.eyebrow { font-size: 12px; color: var(--fit-grey); letter-spacing: .5px; }
.current-name { font-size: 22px; font-weight: 700; color: var(--fit-primary-dark); }
.tone-pending .current-name { color: var(--fit-warn); }
.current-name small { font-size: 14px; font-weight: 400; color: var(--fit-grey); }
.current-meta { display: flex; flex-wrap: wrap; gap: 14px; font-size: 13px; color: var(--fit-grey); margin-top: 4px; }
.current-hint { margin: 8px 0 0; font-size: 13px; color: var(--fit-primary); }
.tone-pending .current-hint { color: var(--fit-warn); }
.current-actions { display: flex; flex-direction: column; gap: 8px; flex-shrink: 0; }
.current-actions .btn { white-space: nowrap; }
.current-empty { margin-bottom: 16px; }

/* 渐变字母头像 */
.avatar {
  width: 46px; height: 46px; border-radius: 14px; color: #fff; display: grid; place-items: center;
  font-size: 19px; font-weight: 600; flex-shrink: 0; box-shadow: 0 4px 12px rgba(79, 70, 229, .18);
}
.avatar-lg { width: 64px; height: 64px; border-radius: 18px; font-size: 27px; }
.avatar-photo { overflow: hidden; padding: 0; background: #FFF1E9; }
.avatar-photo img { width: 100%; height: 100%; object-fit: cover; display: block; }

/* 筛选条 */
.filter-card .field { min-width: 0; }
.quick-field { flex: 2; }
.chips { display: flex; flex-wrap: wrap; gap: 8px; }
.chip {
  border: 1px solid var(--fit-border); background: #fff; color: var(--fit-grey); border-radius: 999px;
  padding: 6px 14px; font-size: 13px; cursor: pointer; transition: all .15s;
}
.chip:hover { border-color: var(--fit-primary); color: var(--fit-primary); }
.chip.active { background: var(--fit-primary-soft); border-color: var(--fit-primary); color: var(--fit-primary); font-weight: 600; }
.search-btn { height: 38px; margin-bottom: 0; align-self: flex-end; }
.ui-notice-close { margin-left: auto; border: none; background: none; color: inherit; font-size: 18px; cursor: pointer; opacity: .6; }

/* 教练卡片网格 */
.section-head { display: flex; justify-content: space-between; align-items: baseline; margin: 24px 0 14px; }
.section-head h2 { font-size: 17px; margin: 0; }
.count { font-size: 12px; color: var(--fit-primary); background: var(--fit-primary-soft); padding: 1px 8px; border-radius: 999px; margin-left: 4px; }
.coach-grid { grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 16px; }
.coach-card {
  border: 1px solid var(--fit-border); border-radius: var(--fit-radius); padding: 18px; background: var(--fit-surface);
  transition: transform .15s, box-shadow .15s, border-color .15s;
}
.coach-card:hover { transform: translateY(-2px); box-shadow: var(--fit-shadow-hover); border-color: #FFD2BF; }
.coach-card.is-current {
  border-color: var(--fit-primary); background: linear-gradient(180deg, var(--fit-primary-soft), var(--fit-surface));
  box-shadow: 0 0 0 2px rgba(79, 70, 229, .12);
}
.card-head { display: flex; align-items: center; gap: 12px; }
.card-head.clickable { cursor: pointer; border-radius: 10px; transition: background .15s; margin: -6px; padding: 6px; }
.card-head.clickable:hover { background: var(--fit-primary-soft); }
.detail-hint { font-size: 12px; color: var(--fit-primary); flex-shrink: 0; white-space: nowrap; }
.head-text { min-width: 0; flex: 1; }
.coach-name { font-size: 16px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.coach-name small { font-size: 12px; font-weight: 400; color: var(--fit-grey); }
.specialty-line { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin: 14px 0; }
.capacity { padding-top: 12px; border-top: 1px dashed var(--fit-border); }
.capacity-row { display: flex; justify-content: space-between; font-size: 12px; color: var(--fit-grey); }
.capacity-row strong { color: var(--fit-ink); }
.capacity-row small { color: var(--fit-grey); font-weight: 400; }
.capacity-track { height: 5px; background: #F1EDE3; border-radius: 999px; margin-top: 6px; overflow: hidden; }
.capacity-fill { height: 100%; background: linear-gradient(90deg, #FF7A45, #FFA07A); border-radius: 999px; }
.btn-block { width: 100%; padding-left: 0; padding-right: 0; }

@media (max-width: 768px) {
  .current-banner { flex-direction: column; align-items: flex-start; }
  .current-actions { flex-direction: row; flex-wrap: wrap; }
}
</style>

<!-- 弹窗 Teleport 到 body，脱离组件 scoped 作用域，故用独立非 scoped 块 + cd- 前缀 -->
<style>
.cd-mask {
  position: fixed; inset: 0; z-index: 1000; display: grid; place-items: center;
  padding: 20px; background: rgba(17, 24, 39, .45); backdrop-filter: blur(2px);
}
.cd-card {
  position: relative; width: min(520px, 100%); max-height: 88vh; overflow-y: auto;
  background: var(--fit-surface); border-radius: 16px; padding: 26px 28px;
  box-shadow: 0 24px 60px rgba(0, 0, 0, .22);
}
.cd-close {
  position: absolute; top: 14px; right: 16px; border: none; background: none;
  font-size: 24px; line-height: 1; color: var(--fit-grey); cursor: pointer; padding: 2px 8px;
}
.cd-close:hover { color: var(--fit-ink); }
.cd-head { display: flex; align-items: center; gap: 16px; padding-bottom: 18px; border-bottom: 1px solid var(--fit-border-soft); }
.cd-avatar {
  width: 60px; height: 60px; border-radius: 16px; color: #fff; display: grid; place-items: center;
  font-size: 24px; font-weight: 600; flex-shrink: 0; box-shadow: 0 4px 12px rgba(79, 70, 229, .18);
  overflow: hidden;
}
.cd-avatar.cd-avatar-photo { background: #FFF1E9; padding: 0; }
.cd-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }
.cd-ident { min-width: 0; flex: 1; }
.cd-name { font-size: 20px; font-weight: 700; color: var(--fit-ink); }
.cd-name small { font-size: 13px; font-weight: 400; color: var(--fit-grey); }
.cd-badges { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 6px; }
.cd-body { padding: 18px 0 6px; }
.cd-block { margin-bottom: 16px; }
.cd-label { font-size: 12px; color: var(--fit-grey); margin-bottom: 5px; }
.cd-value { font-size: 14px; color: var(--fit-ink); }
.cd-intro { line-height: 1.7; }
.cd-tags { display: flex; flex-wrap: wrap; gap: 6px; }
.cd-empty { font-size: 13px; color: var(--fit-grey); line-height: 1.7; padding: 10px 0; }
.cd-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 16px; border-top: 1px solid var(--fit-border-soft); }
@media (max-width: 520px) { .cd-card { padding: 20px; } }
</style>
