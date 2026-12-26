<template>
  <!-- 加载／空／失败三态；失败态提供可重试入口 -->
  <div class="tri-state">
    <div v-if="state === 'loading'" class="muted">加载中…</div>
    <div v-else-if="state === 'error'" class="card">
      <p>{{ errorMessage }}</p>
      <button class="btn btn-ghost" @click="$emit('retry')">重试</button>
    </div>
    <div v-else-if="state === 'empty'" class="card muted">暂无数据</div>
    <slot v-else />
  </div>
</template>

<script setup lang="ts">
withDefaults(defineProps<{
  state: 'loading' | 'empty' | 'error' | 'ready'
  errorMessage?: string
}>(), { errorMessage: '加载失败，请稍后重试' })
defineEmits(['retry'])
</script>
