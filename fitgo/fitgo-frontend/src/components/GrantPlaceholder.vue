<template>
  <!-- 40901 / 40303 占位：禁止展示空白、缓存或历史残留数据 -->
  <div class="placeholder" role="note">
    <p class="title">该数据项未获授权或授权已失效</p>
    <p class="muted">40901 · 禁止展示空白、缓存或历史残留数据；可前往隐私中心开启授权</p>
  </div>
</template>

<style scoped>
.placeholder { border: 1px dashed #C6D4E2; border-radius: var(--fit-radius);
  padding: 20px 24px; margin-bottom: 16px; color: var(--fit-grey); }
.title { font-weight: 600; color: var(--fit-ink); margin: 0 0 6px; }
.muted { font-size: 13px; margin: 0; }
</style>
