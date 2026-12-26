<template>
  <span class="ed-wrap">
    <button type="button" class="ed-btn" :class="{ icon: icon }" :aria-expanded="open" @click.stop="open = !open">
      {{ label || '说明' }}
    </button>
    <Teleport to="body">
      <div v-if="open" class="ed-mask" @click.self="open = false">
        <div class="ed-dialog" role="dialog" aria-modal="true" :aria-label="title">
          <div class="ed-head">
            <p class="ed-title">{{ title }}</p>
            <button type="button" class="ed-close" aria-label="关闭" @click="open = false">×</button>
          </div>
          <div class="ed-body"><slot /></div>
          <div class="ed-foot">
            <button type="button" class="btn btn-sm" @click="open = false">知道了</button>
          </div>
        </div>
      </div>
    </Teleport>
  </span>
</template>

<script setup lang="ts">
/** 可点击弹窗说明：把长段「怎么算／怎么读」收进按钮，避免卡片被注释撑满。 */
import { onBeforeUnmount, ref, watch } from 'vue'

defineProps<{ title: string; label?: string; icon?: boolean }>()
const open = ref(false)

function onKey(e: KeyboardEvent) {
  if (e.key === 'Escape') open.value = false
}
watch(open, (v) => {
  if (v) window.addEventListener('keydown', onKey)
  else window.removeEventListener('keydown', onKey)
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>

<style scoped>
.ed-wrap { display: inline-flex; vertical-align: middle; }
.ed-btn {
  display: inline-flex; align-items: center; justify-content: center;
  padding: 2px 9px; font-size: 11.5px; font-weight: 600; line-height: 1.5;
  color: var(--fit-primary); background: var(--fit-primary-soft);
  border: 1px solid #F0E6D6; border-radius: 999px; cursor: pointer;
}
.ed-btn:hover { background: #FFF3E9; }
.ed-btn.icon { width: 18px; height: 18px; padding: 0; font-size: 11px; font-weight: 800; }

.ed-mask {
  position: fixed; inset: 0; z-index: 2000;
  display: flex; align-items: center; justify-content: center;
  padding: 20px; background: rgba(15, 23, 42, 0.38);
}
.ed-dialog {
  width: min(560px, 100%); max-height: 80vh; display: flex; flex-direction: column;
  background: #fff; border-radius: 14px; box-shadow: 0 20px 50px rgba(15, 23, 42, 0.22);
  overflow: hidden;
}
.ed-head {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  padding: 14px 18px; border-bottom: 1px solid var(--fit-border-soft);
}
.ed-title { margin: 0; font-size: 14px; font-weight: 800; color: var(--fit-ink); }
.ed-close {
  width: 28px; height: 28px; border: 0; border-radius: 8px; background: transparent;
  font-size: 20px; line-height: 1; color: var(--fit-grey); cursor: pointer;
}
.ed-close:hover { background: #F3F0E8; color: var(--fit-ink); }
.ed-body {
  padding: 14px 18px; overflow-y: auto; font-size: 12.5px; line-height: 1.8;
  color: var(--fit-ink-soft);
}
.ed-body :deep(p) { margin: 0 0 9px; }
.ed-body :deep(p:last-child) { margin-bottom: 0; }
.ed-body :deep(b), .ed-body :deep(strong) { color: var(--fit-ink); }
.ed-foot {
  display: flex; justify-content: flex-end; padding: 10px 18px;
  border-top: 1px solid var(--fit-border-soft); background: #FFFDF8;
}
</style>
