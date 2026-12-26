<template>
  <!-- P-07/P-11/P-12/P-14/P-15 常驻且不可折叠；窄屏换行但不隐藏 -->
  <div class="grant-bar" aria-live="polite">
    <span class="bar-label">当前授权范围</span>
    <span v-for="g in grants" :key="g.grantType" class="tag" :class="{ off: !g.isGranted }">
      {{ g.label }}：{{ g.isGranted ? '已授权' : '未授权' }}
    </span>
  </div>
</template>

<script setup lang="ts">
import { GrantType, GRANT_LABEL, type GrantTypeValue } from '@/types/enums'

withDefaults(defineProps<{
  grants?: { grantType: GrantTypeValue; isGranted: boolean; label?: string }[]
}>(), {
  grants: () => Object.values(GrantType).map((grantType) => ({
    grantType, isGranted: false, label: GRANT_LABEL[grantType],
  })),
})
</script>

<style scoped>
.grant-bar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center;
  padding: 12px 16px; border-bottom: 1px solid var(--fit-border); margin-bottom: 20px; }
.bar-label { font-size: 13px; color: var(--fit-grey); margin-right: 4px; }
.tag.off { background: #F1EDE3; color: var(--fit-grey); }
</style>
