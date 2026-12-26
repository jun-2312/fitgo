<template>
  <div class="id-card">
    <div class="id-card-icon">#</div>
    <div class="id-card-body">
      <div class="id-card-title">我的学员 ID</div>
      <div class="id-card-value">{{ value }}</div>
      <div class="id-card-hint">{{ hint }}</div>
    </div>
    <button class="btn btn-ghost" @click="copy">{{ copied ? '已复制 ✓' : '复制 ID' }}</button>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const props = withDefaults(defineProps<{
  value: number | string
  hint?: string
}>(), {
  hint: '把此 ID 告诉教练，教练即可在「学员画像」页定位到你；需先完成绑定与画像授权。',
})

const copied = ref(false)

async function copy() {
  const text = String(props.value)
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    const el = document.createElement('textarea')
    el.value = text
    el.style.position = 'fixed'
    el.style.opacity = '0'
    document.body.appendChild(el)
    el.select()
    document.execCommand('copy')
    document.body.removeChild(el)
  }
  copied.value = true
  window.setTimeout(() => { copied.value = false }, 1500)
}
</script>
