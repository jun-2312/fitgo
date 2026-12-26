<template>
  <!-- 40302 角色无权限：统一提示页，路由守卫跳转至此 -->
  <section class="ui-page">
    <div class="ui-empty forbidden-empty">
      <div class="ui-empty-icon" style="background:#FEF2F2;color:#DC2626">⊘</div>
      <strong>无权访问该页面</strong>
      <p>错误码 40302 · 当前角色不在该功能入口内，已为你拦截。</p>
      <button class="btn mt" @click="$router.replace('/student/login')">返回登录</button>
    </div>
  </section>
</template>

<style scoped>
.forbidden-empty { padding: 72px 20px; }
</style>
