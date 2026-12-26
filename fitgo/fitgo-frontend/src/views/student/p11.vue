<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">11</span>
        <div>
          <h1>打卡明细与同步状态</h1>
          <p class="ui-page-sub">FR-09／FR-10 · API-20</p>
        </div>
      </div>
      <span class="ui-page-role role-STUDENT">STUDENT</span>
    </header>
    <p class="ui-page-note">汇总快照同步教练端 ≤5 s</p>
    <div class="card"><p class="card-title">最近 7 日执行率</p>
      <table v-if="recent.length"><thead><tr><th>日期</th><th>计划组</th><th>完成组</th><th>执行率</th><th>容量 kg</th><th>连续天数</th></tr></thead>
        <tbody><tr v-for="s in recent" :key="s.statDate"><td>{{ s.statDate }}</td><td>{{ s.plannedSets }}</td>
          <td>{{ s.doneSets }}</td><td>{{ s.plannedSets > 0 ? s.executionRate + '%' : '自由训练（无计划）' }}</td><td>{{ s.volumeKg }}</td><td>{{ s.streakDays }}</td></tr></tbody></table>
      <div class="ui-empty-inline" v-else><div class="ui-empty-icon">📊</div><div><strong>暂无打卡汇总</strong><span>完成逐组打卡后，汇总快照会同步到这里。</span></div></div>
      <div class="row mt"><button class="btn" @click="load">刷新</button></div></div>
    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { api20 } from '@/api/checkin'
import type { SummaryView } from '@/types/dto'
const recent = ref<SummaryView[]>([])
async function load() {
  try { recent.value = (await api20(7)).recent } catch (e) { fail(e) }
}
onMounted(load)
const err = ref('')
const ok = ref('')
function fail(e: unknown) { err.value = e instanceof Error ? e.message : String(e); ok.value = '' }
function done(msg: string) { ok.value = msg; err.value = '' }
</script>
