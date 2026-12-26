<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">30</span>
        <div>
          <h1>动作库 · 教学与要点</h1>
          <p class="ui-page-sub">动作要点 / 常见错误 / 示范视频 · 学员只读</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">
      动作库由管理员与教练维护。这里能看到每个动作的要点、常见错误和教练填写的示范链接；
      在「打卡」页当前动作卡片里也会直接显示该动作的教学内容。
    </p>

    <template v-if="selectedName">
      <div class="card detail-head">
        <div class="detail-top">
          <button type="button" class="btn btn-ghost btn-sm" @click="selectedName = ''">← 返回动作列表</button>
          <span class="muted small">动作详情与成绩</span>
        </div>
        <template v-if="selectedExercise">
          <div class="ex-head">
            <div class="ex-title">
              <strong class="detail-name">{{ selectedExercise.name }}</strong>
              <span class="tag">{{ selectedExercise.muscleGroup }}</span>
              <span v-if="selectedExercise.equipment" class="tag tag-soft">{{ selectedExercise.equipment }}</span>
              <span v-if="selectedExercise.source === 'COACH'" class="tag tag-soft">教练自建</span>
            </div>
            <span class="ex-presc">建议 {{ selectedExercise.defaultSets }} 组 × {{ selectedExercise.defaultReps }} 次 · 强度 {{ selectedExercise.defaultIntensityPct }}% · 间歇 {{ selectedExercise.defaultRestSec }}s<template v-if="selectedExercise.defaultRpe"> · 目标 RPE {{ selectedExercise.defaultRpe }}</template></span>
          </div>
          <div v-if="selectedExercise.keyPoints || selectedExercise.commonMistakes || selectedExercise.demoUrl" class="ex-tips">
            <div v-if="selectedExercise.keyPoints" class="tip-line"><span class="tip-tag">要点</span><span>{{ selectedExercise.keyPoints }}</span></div>
            <div v-if="selectedExercise.commonMistakes" class="tip-line"><span class="tip-tag tip-tag-warn">易错</span><span>{{ selectedExercise.commonMistakes }}</span></div>
            <a v-if="selectedExercise.demoUrl" class="tip-link" :href="selectedExercise.demoUrl" target="_blank" rel="noopener">查看教学视频 / 动作示范 ↗</a>
          </div>
          <p v-else class="muted small no-tips">暂时还没有补充教学要点与示范链接，可先参考计划里的热身与停止条件。</p>
          <div v-if="selectedExercise.warmup || selectedExercise.substitute || selectedExercise.stopCondition" class="ex-guide">
            <div v-if="selectedExercise.warmup" class="guide-line"><span class="guide-tag guide-warm">热身</span><span>{{ selectedExercise.warmup }}</span></div>
            <div v-if="selectedExercise.substitute" class="guide-line"><span class="guide-tag guide-sub">替代</span><span>做不了或不适时改为：{{ selectedExercise.substitute }}</span></div>
            <div v-if="selectedExercise.stopCondition" class="guide-line"><span class="guide-tag guide-stop">停止</span><span>{{ selectedExercise.stopCondition }}</span></div>
          </div>
        </template>
        <p v-else class="muted small">动作库里没有找到「{{ selectedName }}」的教学资料，下面仅展示你的历史成绩。</p>
      </div>
      <ExerciseCurveCard
        :curve="curve"
        :loading="curveLoading"
        :error="curveError"
        :initial-exercise="selectedName"
        :title="`成绩进步 · ${selectedName}`"
      />
    </template>

    <template v-else>
    <div class="card">
      <div class="lib-toolbar">
        <div class="mg-tabs" role="tablist" aria-label="按肌群筛选">
          <button v-for="g in GROUPS" :key="g" type="button" class="mg-tab" :class="{ on: group === g }"
                  role="tab" :aria-selected="group === g" @click="group = g">{{ g }}</button>
        </div>
        <div class="lib-search">
          <input v-model="keyword" class="input" type="search" placeholder="搜索动作名称，如 卧推" maxlength="30" aria-label="搜索动作名称" />
          <label class="only-toggle"><input type="checkbox" v-model="onlyTeaching" /> 只看有教学内容的</label>
        </div>
      </div>
      <p class="muted small lib-count">
        共 {{ filtered.length }} 个动作<template v-if="lib.length">（动作库共 {{ lib.length }} 个）</template>
        <template v-if="keyword.trim()"> · 关键字「{{ keyword.trim() }}」</template>
      </p>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="loading && !lib.length" class="card"><span class="muted">正在加载动作库…</span></div>

    <div v-if="filtered.length" class="ex-grid">
      <article v-for="e in filtered" :key="String(e.exerciseId)" class="card ex-card">
        <div class="ex-head">
          <div class="ex-title">
            <strong>{{ e.name }}</strong>
            <span class="tag">{{ e.muscleGroup }}</span>
            <span v-if="e.equipment" class="tag tag-soft">{{ e.equipment }}</span>
            <span v-if="e.source === 'COACH'" class="tag tag-soft">教练自建</span>
          </div>
          <span class="ex-presc">建议 {{ e.defaultSets }} 组 × {{ e.defaultReps }} 次 · 强度 {{ e.defaultIntensityPct }}% · 间歇 {{ e.defaultRestSec }}s<template v-if="e.defaultRpe"> · 目标 RPE {{ e.defaultRpe }}</template></span>
        </div>

        <div v-if="e.keyPoints || e.commonMistakes || e.demoUrl" class="ex-tips">
          <div v-if="e.keyPoints" class="tip-line"><span class="tip-tag">要点</span><span>{{ e.keyPoints }}</span></div>
          <div v-if="e.commonMistakes" class="tip-line"><span class="tip-tag tip-tag-warn">易错</span><span>{{ e.commonMistakes }}</span></div>
          <a v-if="e.demoUrl" class="tip-link" :href="e.demoUrl" target="_blank" rel="noopener">查看教学视频 / 动作示范 ↗</a>
        </div>
        <p v-else class="muted small no-tips">暂时还没有补充教学要点与示范链接，可先参考计划里的热身与停止条件。</p>

        <div v-if="e.warmup || e.substitute || e.stopCondition" class="ex-guide">
          <div v-if="e.warmup" class="guide-line"><span class="guide-tag guide-warm">热身</span><span>{{ e.warmup }}</span></div>
          <div v-if="e.substitute" class="guide-line"><span class="guide-tag guide-sub">替代</span><span>做不了或不适时改为：{{ e.substitute }}</span></div>
          <div v-if="e.stopCondition" class="guide-line"><span class="guide-tag guide-stop">停止</span><span>{{ e.stopCondition }}</span></div>
        </div>

        <div class="ex-actions">
          <button type="button" class="btn btn-ghost btn-sm" @click="openDetail(e.name)">查看详情与成绩 →</button>
        </div>
      </article>
    </div>

    <div v-else-if="!loading" class="card ui-empty-inline">
      <div>
        <strong>没有符合条件的动作</strong>
        <span>换个肌群或关键字试试；也可以清空筛选查看全部动作。</span>
      </div>
    </div>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { exerciseLibrary, type ExerciseView } from '@/api/exercise'
import { myExerciseCurve, type ExerciseCurveView } from '@/api/progress'
import ExerciseCurveCard from '@/components/ExerciseCurveCard.vue'

const GROUPS = ['全部', '胸', '背', '腿', '肩', '臂', '核心']
const route = useRoute()
const lib = ref<ExerciseView[]>([])
const loading = ref(false)
const err = ref('')
const group = ref('全部')
const keyword = ref('')
const onlyTeaching = ref(false)
/** 动作详情：选中后展示教学资料与该动作的成绩进步曲线。 */
const selectedName = ref('')
const selectedExercise = computed(() => lib.value.find(e => e.name === selectedName.value) || null)
const curve = ref<ExerciseCurveView | null>(null)
const curveLoading = ref(false)
const curveError = ref('')

async function openDetail(name: string) {
  selectedName.value = name
  window.scrollTo({ top: 0, behavior: 'smooth' })
  if (curve.value || curveLoading.value) return
  curveLoading.value = true
  curveError.value = ''
  try {
    curve.value = await myExerciseCurve(84)
  } catch (e) {
    curveError.value = e instanceof Error ? e.message : String(e)
  } finally { curveLoading.value = false }
}

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  const g = group.value
  return lib.value.filter(e => {
    if (g !== '全部' && e.muscleGroup !== g) return false
    if (kw && !(e.name || '').toLowerCase().includes(kw)) return false
    if (onlyTeaching.value && !(e.keyPoints || e.commonMistakes || e.demoUrl)) return false
    return true
  })
})

onMounted(async () => {
  const q = route.query
  if (typeof q.keyword === 'string') keyword.value = q.keyword
  if (typeof q.muscleGroup === 'string' && GROUPS.includes(q.muscleGroup)) group.value = q.muscleGroup
  loading.value = true
  err.value = ''
  try {
    lib.value = await exerciseLibrary()
  } catch (e) {
    err.value = e instanceof Error ? e.message : String(e)
  } finally { loading.value = false }
})
</script>

<style scoped>
.lib-toolbar { display: flex; flex-wrap: wrap; gap: 12px 16px; align-items: center; justify-content: space-between; }
.mg-tabs { display: flex; flex-wrap: wrap; gap: 6px; }
.mg-tab { border: 1px solid var(--fit-border); background: #FFFDF8; color: var(--fit-ink-soft); border-radius: 999px;
  padding: 5px 14px; font-size: 12.5px; cursor: pointer; transition: background .15s, border-color .15s, color .15s; }
.mg-tab:hover { border-color: #FFD2BF; }
.mg-tab.on { background: var(--fit-dark); border-color: var(--fit-dark); color: var(--fit-lime); font-weight: 700; }
.lib-search { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.lib-search .input { width: 200px; }
.only-toggle { display: inline-flex; align-items: center; gap: 5px; font-size: 12px; color: var(--fit-grey); cursor: pointer; user-select: none; }
.small { font-size: 11.5px; }
.lib-count { margin: 10px 0 0; }
.ex-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(320px, 1fr)); gap: 14px; align-items: start; }
.ex-card { margin: 0; display: flex; flex-direction: column; gap: 10px; }
.ex-head { display: flex; flex-direction: column; gap: 6px; }
.ex-title { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.ex-title strong { font-size: 15px; font-weight: 800; color: var(--fit-ink); }
.tag-soft { background: #F4F1E8; color: var(--fit-grey); }
.ex-presc { font-size: 11.5px; line-height: 1.6; color: var(--fit-grey); }
.ex-tips { padding: 9px 11px; border-radius: 10px; background: #FFF9F3; border: 1px dashed #FFD2BF; display: grid; gap: 5px; }
.tip-line { display: flex; gap: 6px; align-items: flex-start; font-size: 12.5px; line-height: 1.65; color: var(--fit-ink-soft); }
.tip-tag { flex: none; padding: 0 6px; border-radius: 5px; background: #FFE9DD; color: var(--fit-primary-dark, #B4441F);
  font-size: 11px; font-weight: 700; line-height: 1.65; }
.tip-tag-warn { background: #FFEFD6; color: #A15C00; }
.tip-link { font-size: 12.5px; font-weight: 700; color: var(--fit-primary); text-decoration: none; align-self: flex-start; }
.tip-link:hover { text-decoration: underline; }
.no-tips { margin: 0; }
.ex-guide { padding: 9px 11px; border-radius: 10px; background: #FAF8F2; border: 1px solid var(--fit-border-soft); display: grid; gap: 5px; }
.guide-line { display: flex; gap: 6px; align-items: flex-start; font-size: 12px; line-height: 1.65; color: var(--fit-ink-soft); }
.guide-tag { flex: none; padding: 0 6px; border-radius: 5px; font-size: 11px; font-weight: 700; line-height: 1.65; }
.guide-warm { background: #FFF1D6; color: #9A5B00; }
.guide-sub { background: #E8F1FF; color: #2B5CA8; }
.guide-stop { background: #FDE8E8; color: #B42318; }
.ui-empty-inline { padding: 18px 16px; }
.ex-actions { display: flex; justify-content: flex-end; margin-top: 2px; }
.detail-top { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
.detail-head { display: flex; flex-direction: column; gap: 10px; }
.detail-name { font-size: 18px; font-weight: 800; color: var(--fit-ink); }
@media (max-width: 640px) {
  .ex-grid { grid-template-columns: 1fr; }
  .lib-search .input { width: 100%; }
  .lib-search { width: 100%; }
}
</style>
