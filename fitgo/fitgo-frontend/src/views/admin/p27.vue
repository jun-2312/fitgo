<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">27</span>
        <div>
          <h1>动作库管理</h1>
          <p class="ui-page-sub">运营后台 · /admin/exercises · 内置与教练自建动作统一维护</p>
        </div>
      </div>
      <div class="head-actions">
        <button class="btn btn-sm" @click="openCreate">＋ 新建动作</button>
        <span class="ui-page-role role-ADMIN">ADMIN</span>
      </div>
    </header>
    <p class="ui-page-note">停用动作不再下发教练编辑器，但历史计划与报告仍能按 ID 回显动作名称；动作名称全库唯一，肌群固定为胸/背/腿/肩/臂/核心。</p>

    <div class="card">
      <div class="filters">
        <div class="field">
          <label for="ex-group">肌群</label>
          <select id="ex-group" class="input" v-model="filterGroup" @change="load">
            <option value="">全部</option>
            <option v-for="g in GROUPS" :key="g" :value="g">{{ g }}</option>
          </select>
        </div>
        <div class="field">
          <label for="ex-enabled">状态</label>
          <select id="ex-enabled" class="input" v-model="filterEnabled" @change="load">
            <option value="">全部</option>
            <option value="1">启用</option>
            <option value="0">已停用</option>
          </select>
        </div>
        <div class="field grow">
          <label for="ex-kw">关键字</label>
          <input id="ex-kw" class="input" v-model="keyword" placeholder="动作名称，如 卧推" @keyup.enter="load" />
        </div>
        <button class="btn" :disabled="loading" @click="load">{{ loading ? '加载中…' : '查询' }}</button>
      </div>
    </div>

    <div v-if="editing" class="card">
      <p class="card-title">{{ editingId ? '编辑动作' : '新建动作' }}</p>
      <div class="form-grid">
        <div class="field"><label for="f-name">名称（必填）</label><input id="f-name" class="input" v-model="form.name" maxlength="60" /></div>
        <div class="field"><label for="f-group">肌群（必填）</label>
          <select id="f-group" class="input" v-model="form.muscleGroup">
            <option v-for="g in GROUPS" :key="g" :value="g">{{ g }}</option>
          </select>
        </div>
        <div class="field"><label for="f-equip">器械</label><input id="f-equip" class="input" v-model="form.equipment" placeholder="杠铃 / 哑铃 / 器械 / 自重…" /></div>
        <div class="field"><label for="f-sets">默认组数（1-10）</label><input id="f-sets" class="input" type="number" min="1" max="10" v-model.number="form.sets" /></div>
        <div class="field"><label for="f-reps">默认次数（1-30）</label><input id="f-reps" class="input" type="number" min="1" max="30" v-model.number="form.reps" /></div>
        <div class="field"><label for="f-int">默认强度 %1RM（30-100）</label><input id="f-int" class="input" type="number" min="30" max="100" v-model.number="form.intensityPct" /></div>
        <div class="field"><label for="f-rest">组间歇秒（30-300）</label><input id="f-rest" class="input" type="number" min="30" max="300" v-model.number="form.restSec" /></div>
        <div class="field"><label for="f-rpe">目标 RPE（1-10，可空）</label><input id="f-rpe" class="input" type="number" step="0.5" min="1" max="10" v-model.number="form.rpe" /></div>
        <div class="field span2"><label for="f-warmup">热身建议</label><input id="f-warmup" class="input" v-model="form.warmup" maxlength="200" /></div>
        <div class="field span2"><label for="f-sub">替代动作</label><input id="f-sub" class="input" v-model="form.substitute" maxlength="200" /></div>
        <div class="field span2"><label for="f-stop">停止条件</label><input id="f-stop" class="input" v-model="form.stopCondition" maxlength="200" /></div>
        <div class="field span2"><label for="f-demo">示范链接（可选，教学视频 / 动图 URL，建议填具体视频页而不是网站首页）</label><input id="f-demo" class="input" v-model="form.demoUrl" maxlength="300" placeholder="https://..." /></div>
        <div class="field span2"><label for="f-key">动作要点（可选，≤500 字）</label><textarea id="f-key" class="input" rows="2" v-model="form.keyPoints" maxlength="500" placeholder="例：肩胛后缩下沉，脚掌踩实，杠铃贴近锁骨下放" /></div>
        <div class="field span2"><label for="f-mistake">常见错误（可选，≤500 字）</label><textarea id="f-mistake" class="input" rows="2" v-model="form.commonMistakes" maxlength="500" placeholder="例：耸肩、肘部过度外展、臀部离凳" /></div>
      </div>
      <div class="form-actions">
        <button class="btn" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</button>
        <button class="btn btn-ghost" :disabled="saving" @click="editing = false">取消</button>
      </div>
    </div>

    <div class="card">
      <p class="card-title">动作列表<span v-if="rows.length" class="muted"> · 共 {{ rows.length }} 条</span></p>
      <div class="tbl-wrap">
        <table v-if="rows.length" class="tbl">
          <thead><tr><th>动作</th><th>肌群</th><th>器械</th><th>默认参数</th><th>来源</th><th>状态</th><th>操作</th></tr></thead>
          <tbody>
            <tr v-for="e in rows" :key="e.exerciseId" :class="{ off: e.enabled !== 1 }">
              <td><b>{{ e.name }}</b><div v-if="e.warmup" class="muted small">热身：{{ e.warmup }}</div><div v-if="e.keyPoints" class="muted small">要点：{{ e.keyPoints }}</div></td>
              <td><span class="tag">{{ e.muscleGroup }}</span></td>
              <td class="muted">{{ e.equipment || '—' }}</td>
              <td class="muted small">{{ e.defaultSets }} 组 × {{ e.defaultReps }} 次 · {{ e.defaultIntensityPct }}% · 休 {{ e.defaultRestSec }}s<template v-if="e.defaultRpe"> · RPE {{ e.defaultRpe }}</template></td>
              <td><span class="tag tag-off">{{ e.source === 'BUILTIN' ? '内置' : '教练自建' }}</span></td>
              <td><span class="tag" :class="e.enabled === 1 ? 'tag-on' : 'tag-warn'">{{ e.enabled === 1 ? '启用' : '已停用' }}</span></td>
              <td class="acts">
                <button class="mini" @click="openEdit(e)">编辑</button>
                <button v-if="e.enabled === 1" class="mini rej" :disabled="busyId === e.exerciseId" @click="toggle(e, false)">停用</button>
                <button v-else class="mini pass" :disabled="busyId === e.exerciseId" @click="toggle(e, true)">启用</button>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-else class="ui-empty-inline">
          <div class="ui-empty-icon">🏋️</div>
          <div><strong>{{ loading ? '正在加载动作库…' : '没有符合条件的动作' }}</strong><span>调整筛选条件，或点击右上角「新建动作」。</span></div>
        </div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import {
  adminCreateExercise, adminExerciseStatus, adminExercises, adminUpdateExercise,
} from '@/api/exerciseAdmin'
import type { AdminExerciseView, ExerciseSaveDTO } from '@/types/dto'

const GROUPS = ['胸', '背', '腿', '肩', '臂', '核心']
const rows = ref<AdminExerciseView[]>([])
const filterGroup = ref('')
const filterEnabled = ref('')
const keyword = ref('')
const loading = ref(false)
const err = ref('')
const ok = ref('')

const editing = ref(false)
const editingId = ref<string | null>(null)
const saving = ref(false)
const busyId = ref<string | null>(null)
const form = reactive<ExerciseSaveDTO>({
  name: '', muscleGroup: '胸', equipment: '', sets: 3, reps: 10, intensityPct: 65, restSec: 90,
  rpe: null, warmup: '', substitute: '', stopCondition: '',
  demoUrl: '', keyPoints: '', commonMistakes: '',
})

function resetForm(e?: AdminExerciseView) {
  form.name = e?.name || ''
  form.muscleGroup = e?.muscleGroup || '胸'
  form.equipment = e?.equipment || ''
  form.sets = e?.defaultSets ?? 3
  form.reps = e?.defaultReps ?? 10
  form.intensityPct = e?.defaultIntensityPct ?? 65
  form.restSec = e?.defaultRestSec ?? 90
  form.rpe = e?.defaultRpe ?? null
  form.warmup = e?.warmup || ''
  form.substitute = e?.substitute || ''
  form.stopCondition = e?.stopCondition || ''
  form.demoUrl = e?.demoUrl || ''
  form.keyPoints = e?.keyPoints || ''
  form.commonMistakes = e?.commonMistakes || ''
}
function openCreate() {
  editingId.value = null
  resetForm()
  editing.value = true
  ok.value = ''
  err.value = ''
}
function openEdit(e: AdminExerciseView) {
  editingId.value = e.exerciseId
  resetForm(e)
  editing.value = true
  ok.value = ''
  err.value = ''
}

async function load() {
  loading.value = true
  err.value = ''
  try {
    const params: { muscleGroup?: string; keyword?: string; enabled?: number } = {}
    if (filterGroup.value) params.muscleGroup = filterGroup.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (filterEnabled.value !== '') params.enabled = Number(filterEnabled.value)
    rows.value = await adminExercises(params)
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { loading.value = false }
}
onMounted(load)

function payload(): ExerciseSaveDTO {
  const out: ExerciseSaveDTO = {
    name: form.name.trim(), muscleGroup: form.muscleGroup,
    equipment: form.equipment?.trim() || undefined,
    sets: Number(form.sets), reps: Number(form.reps),
    intensityPct: Number(form.intensityPct), restSec: Number(form.restSec),
    warmup: form.warmup?.trim() || undefined,
    substitute: form.substitute?.trim() || undefined,
    stopCondition: form.stopCondition?.trim() || undefined,
    demoUrl: form.demoUrl?.trim() || undefined,
    keyPoints: form.keyPoints?.trim() || undefined,
    commonMistakes: form.commonMistakes?.trim() || undefined,
  }
  const rpe = form.rpe
  if (rpe !== null && rpe !== undefined && String(rpe) !== '' && !Number.isNaN(Number(rpe))) out.rpe = Number(rpe)
  return out
}

async function save() {
  if (!form.name.trim()) { err.value = '请填写动作名称'; return }
  saving.value = true
  err.value = ''
  ok.value = ''
  try {
    if (editingId.value) {
      await adminUpdateExercise(editingId.value, payload())
      ok.value = `已保存动作「${form.name.trim()}」的修改`
    } else {
      await adminCreateExercise(payload())
      ok.value = `已新建动作「${form.name.trim()}」`
    }
    editing.value = false
    await load()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) } finally { saving.value = false }
}

async function toggle(e: AdminExerciseView, enabled: boolean) {
  busyId.value = e.exerciseId
  err.value = ''
  ok.value = ''
  try {
    await adminExerciseStatus(e.exerciseId, enabled)
    ok.value = enabled ? `已启用「${e.name}」` : `已停用「${e.name}」（历史计划不受影响）`
    await load()
  } catch (ex) { err.value = ex instanceof Error ? ex.message : String(ex) } finally { busyId.value = null }
}
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.filters { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; }
.field { display: flex; flex-direction: column; gap: 4px; min-width: 150px; }
.field label { font-size: 12px; color: var(--fit-grey); }
.field.grow { flex: 1; min-width: 200px; }
.form-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(210px, 1fr)); gap: 10px 14px; }
.field.span2 { grid-column: span 2; }
.form-actions { display: flex; gap: 8px; margin-top: 12px; }
.tbl-wrap { overflow-x: auto; }
.tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.tbl th { text-align: left; font-weight: 600; color: var(--fit-grey); padding: 8px 10px; border-bottom: 1px solid var(--fit-border); white-space: nowrap; }
.tbl td { padding: 9px 10px; border-bottom: 1px solid var(--fit-border-soft); color: var(--fit-ink-soft); vertical-align: top; }
.tbl tr.off td { opacity: .72; }
.muted { color: var(--fit-grey); }
.small { font-size: 11.5px; margin-top: 2px; }
.tag { display: inline-block; padding: 1px 8px; border-radius: 999px; font-size: 11.5px; background: var(--fit-primary-soft); color: var(--fit-primary-dark); white-space: nowrap; }
.tag-on { color: var(--fit-success); background: var(--fit-success-soft); }
.tag-warn { color: var(--fit-warn); background: #FFF3DE; }
.tag-off { color: var(--fit-grey); background: #F1EDE3; }
.acts { white-space: nowrap; }
.mini { padding: 3px 9px; margin-right: 4px; border-radius: 6px; font-size: 11.5px; border: 1px solid var(--fit-border); background: #fff; color: var(--fit-ink-soft); cursor: pointer; }
.mini.pass { color: var(--fit-success); border-color: #BBF7D0; }
.mini.rej { color: var(--fit-danger); border-color: #FECACA; }
.mini:disabled { opacity: .45; cursor: not-allowed; }
.mini:focus-visible, .btn:focus-visible { outline: 2px solid var(--fit-primary); outline-offset: 2px; }
@media (max-width: 640px) {
  .field { min-width: 0; flex: 1 1 100%; }
  .field.span2 { grid-column: auto; }
  .form-grid { grid-template-columns: 1fr; }
}
</style>
