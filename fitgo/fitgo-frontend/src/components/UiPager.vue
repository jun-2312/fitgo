<template>
  <div class="ui-pager" role="navigation" aria-label="分页">
    <span class="pager-info">共 {{ total }} 条 · 第 {{ page }} / {{ pages }} 页</span>
    <div class="pager-acts">
      <button type="button" class="pager-btn" :disabled="page <= 1 || disabled" @click="go(page - 1)" aria-label="上一页">上一页</button>
      <button type="button" class="pager-btn" :disabled="page >= pages || disabled" @click="go(page + 1)" aria-label="下一页">下一页</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(defineProps<{ page: number; total: number; size?: number; disabled?: boolean }>(), {
  size: 10,
  disabled: false,
})
const emit = defineEmits<{ (e: 'change', page: number): void }>()

const pages = computed(() => Math.max(1, Math.ceil((Number(props.total) || 0) / Math.max(1, props.size))))
const page = computed(() => Math.min(Math.max(1, Number(props.page) || 1), pages.value))

function go(p: number) {
  const next = Math.min(Math.max(1, p), pages.value)
  if (next !== page.value) emit('change', next)
}
</script>

<style scoped>
.ui-pager { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; margin-top: 12px; }
.pager-info { font-size: 12px; color: var(--fit-grey, #6B7280); }
.pager-acts { display: flex; gap: 6px; }
.pager-btn { padding: 4px 12px; border-radius: 8px; border: 1px solid var(--fit-border, #E6E0D3); background: #fff; font-size: 12px; color: var(--fit-ink-soft, #374151); cursor: pointer; }
.pager-btn:hover:not(:disabled) { border-color: var(--fit-primary, #FF5A1F); color: var(--fit-primary, #FF5A1F); }
.pager-btn:disabled { opacity: .45; cursor: not-allowed; }
.pager-btn:focus-visible { outline: 2px solid var(--fit-primary, #FF5A1F); outline-offset: 2px; }
</style>
