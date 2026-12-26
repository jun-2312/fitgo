<template>
  <div class="card">
    <p class="card-title">修改登录密码</p>
    <p class="muted">修改后当前页面不会退出，下次登录请使用新密码。密码需 8-64 位；管理员内置账号不支持在此修改。</p>
    <div class="pw-grid">
      <div class="field">
        <label>原密码</label>
        <input v-model="form.oldPassword" class="input" type="password" maxlength="64"
          autocomplete="current-password" placeholder="请输入当前使用的密码" />
      </div>
      <div class="field">
        <label>新密码</label>
        <input v-model="form.newPassword" class="input" type="password" maxlength="64"
          autocomplete="new-password" placeholder="8-64 位" />
      </div>
      <div class="field">
        <label>确认新密码</label>
        <input v-model="form.confirm" class="input" type="password" maxlength="64"
          autocomplete="new-password" placeholder="再输入一次新密码" @keyup.enter="submit" />
      </div>
    </div>
    <div class="row mt">
      <button class="btn" :disabled="busy" @click="submit">{{ busy ? '提交中…' : '修改密码' }}</button>
    </div>
    <div v-if="err" class="ui-notice ui-notice-error mt"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
    <div v-if="ok" class="ui-notice ui-notice-ok mt"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { apiChangePassword } from '@/api/auth'

const form = ref({ oldPassword: '', newPassword: '', confirm: '' })
const busy = ref(false)
const err = ref('')
const ok = ref('')

async function submit() {
  err.value = ''
  ok.value = ''
  const f = form.value
  if (!f.oldPassword) { err.value = '请输入原密码'; return }
  if (f.newPassword.length < 8 || f.newPassword.length > 64) { err.value = '新密码长度需为 8-64 位'; return }
  if (f.newPassword !== f.confirm) { err.value = '两次输入的新密码不一致'; return }
  if (f.newPassword === f.oldPassword) { err.value = '新密码不能与原密码相同'; return }
  busy.value = true
  try {
    await apiChangePassword({ oldPassword: f.oldPassword, newPassword: f.newPassword })
    ok.value = '密码已修改，下次登录请使用新密码。'
    form.value = { oldPassword: '', newPassword: '', confirm: '' }
  } catch (e) {
    err.value = e instanceof Error ? e.message : String(e)
  } finally {
    busy.value = false
  }
}
</script>

<style scoped>
.pw-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 14px; margin-top: 12px; }
.row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
</style>
