<template>
  <!-- 高风险操作二次确认：撤销授权、解绑、删除草稿 -->
  <div v-if="visible" class="card">
    <p class="card-title">{{ title }}</p>
    <p class="muted">{{ description }}</p>
    <div style="display:flex; gap:12px; margin-top:16px">
      <button class="btn" @click="$emit('confirm')">确认</button>
      <button class="btn btn-ghost" @click="$emit('cancel')">取消</button>
    </div>
  </div>
</template>

<script setup lang="ts">
withDefaults(defineProps<{ visible: boolean; title?: string; description?: string }>(), {
  title: '确认执行该操作？', description: '该操作不可撤销，请确认后再继续。',
})
defineEmits(['confirm', 'cancel'])
</script>
