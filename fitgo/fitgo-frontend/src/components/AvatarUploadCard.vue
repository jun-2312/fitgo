<template>
  <div class="avatar-uploader">
    <div class="avatar-preview" :class="{ 'has-photo': !!shownUrl }">
      <img v-if="shownUrl" :src="shownUrl" :alt="name ? name + '的头像' : '头像'" @error="onImgError" />
      <span v-else>{{ initial }}</span>
    </div>
    <div class="avatar-body">
      <div class="avatar-actions">
        <button class="btn" type="button" :disabled="busy" @click="pick">
          {{ busy ? (removing ? '移除中…' : '上传中…') : (shownUrl ? '更换头像' : '上传头像') }}
        </button>
        <button v-if="shownUrl" class="btn btn-ghost" type="button" :disabled="busy" @click="remove">移除头像</button>
      </div>
      <p class="muted avatar-hint">
        支持 JPG / PNG / GIF / WebP 图片，单张不超过 10 MB；上传后立即生效。头像保存在服务端私有目录，通过带时效签名的地址访问。
      </p>
      <input ref="fileInput" class="file-hidden" type="file" accept="image/jpeg,image/png,image/gif,image/webp" @change="onPick" />
      <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
      <div v-if="ok" class="ui-notice ui-notice-ok"><span class="ui-notice-icon">&#10003;</span><span>{{ ok }}</span></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { removeAccountAvatar, uploadAccountAvatar } from '@/api/auth'
import type { AvatarView } from '@/types/dto'

const props = defineProps<{ url?: string | null; name?: string }>()
const emit = defineEmits<{ (e: 'updated', value: AvatarView): void }>()

const fileInput = ref<HTMLInputElement | null>(null)
const localUrl = ref<string | null>(null)
const busy = ref(false)
const removing = ref(false)
const err = ref('')
const ok = ref('')

const shownUrl = computed(() => (localUrl.value !== null ? localUrl.value : (props.url || '')))
const initial = computed(() => (props.name || '我').trim().slice(0, 1) || '我')

function fail(e: unknown) {
  err.value = e instanceof Error ? e.message : String(e)
  ok.value = ''
}

function pick() {
  if (busy.value) return
  fileInput.value?.click()
}

async function onPick(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''                                   // 允许重复选择同一个文件
  if (!file) return
  err.value = ''; ok.value = ''
  if (file.type && !/^image\/(jpeg|png|gif|webp)$/i.test(file.type)) {
    err.value = '头像仅支持 JPG / PNG / GIF / WebP 图片'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    err.value = '头像图片不能超过 10 MB'
    return
  }
  busy.value = true; removing.value = false
  try {
    const r = await uploadAccountAvatar(file)
    localUrl.value = r.avatarUrl
    emit('updated', r)
    ok.value = '头像已更新'
  } catch (e2) { fail(e2) } finally { busy.value = false }
}

async function remove() {
  if (busy.value) return
  if (!window.confirm('确定移除当前头像吗？移除后将恢复为姓名首字头像。')) return
  err.value = ''; ok.value = ''
  busy.value = true; removing.value = true
  try {
    await removeAccountAvatar()
    localUrl.value = ''
    emit('updated', { avatarKey: null, avatarUrl: '' })
    ok.value = '头像已移除'
  } catch (e) { fail(e) } finally { busy.value = false; removing.value = false }
}

function onImgError() {
  // 签名地址过期或图片被删除：回退显示姓名首字，等待重新上传
  localUrl.value = ''
}
</script>

<style scoped>
.avatar-uploader { display: flex; align-items: flex-start; gap: 20px; margin-top: 12px; }
.avatar-preview {
  width: 92px; height: 92px; border-radius: 50%; flex-shrink: 0; overflow: hidden;
  display: grid; place-items: center; font-size: 34px; font-weight: 700; color: #fff;
  background: linear-gradient(135deg, var(--fit-primary), var(--fit-primary-dark));
  box-shadow: 0 8px 20px rgba(79, 70, 229, .18);
}
.avatar-preview.has-photo { background: #FFF1E9; border: 1px solid var(--fit-border-soft); }
.avatar-preview img { width: 100%; height: 100%; object-fit: cover; display: block; }
.avatar-body { flex: 1; min-width: 0; }
.avatar-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.avatar-actions .btn { margin: 0; }
.avatar-hint { margin: 10px 0; font-size: 12.5px; line-height: 1.7; }
.file-hidden { display: none; }
.ui-notice { margin-top: 10px; }
@media (max-width: 560px) {
  .avatar-uploader { flex-direction: column; align-items: center; text-align: center; }
  .avatar-actions { justify-content: center; }
}
</style>
