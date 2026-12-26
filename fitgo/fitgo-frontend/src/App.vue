<template>
  <div class="fitgo-app">
    <div v-if="auth.isLoggedIn" class="app-shell">
      <aside class="shell-side">
        <router-link class="side-logo" to="/"><i>F</i><span>健行 FitGo</span></router-link>
        <div class="side-role">{{ roleLabel }}端 · 训练管理</div>

        <nav class="side-nav">
          <template v-if="auth.role === 'STUDENT'">
            <router-link to="/student/profile">个人中心</router-link>
            <router-link to="/student/coaches">找教练</router-link>
            <router-link to="/student/grants/consent">授权</router-link>
            <router-link to="/student/today">今日任务</router-link>
            <router-link to="/student/checkin">打卡</router-link>
            <router-link to="/student/exercises">动作库</router-link>
            <router-link to="/student/health">身体数据与档案</router-link>
            <router-link to="/student/reports">阶段报告</router-link>
            <router-link to="/student/privacy">隐私中心</router-link>
          </template>
          <template v-else-if="auth.role === 'COACH'">
            <router-link to="/coach/profile">个人中心</router-link>
            <router-link to="/coach/workbench">教练工作台</router-link>
            <router-link to="/coach/relations">绑定申请</router-link>
            <router-link to="/coach/students/profile">学员画像</router-link>
            <router-link to="/coach/plan/edit">计划编制</router-link>
            <router-link to="/coach/students/report">执行监督与学员报告</router-link>
            <router-link to="/coach/backfill">训练补录</router-link>
            <router-link to="/coach/schedule-adjust">调休审批</router-link>
            <router-link to="/coach/review">周期复盘</router-link>
          </template>
          <template v-else>
            <router-link to="/admin/dashboard">运营看板</router-link>
            <router-link to="/admin/coach-audit">教练审核</router-link>
            <router-link to="/admin/audit">合规审计</router-link>
            <router-link to="/admin/governance">学员与评价</router-link>
            <router-link to="/admin/exercises">动作库管理</router-link>
          </template>
        </nav>

        <div class="side-foot">
          <router-link to="/messages" class="side-msg" :aria-label="unread > 0 ? `消息中心，${unread} 条未读` : '消息中心'">
            消息中心
            <span v-if="unread > 0" class="side-badge" aria-hidden="true">{{ unread > 99 ? '99+' : unread }}</span>
          </router-link>
          <button type="button" class="side-logout" @click="logout">退出登录</button>
          <div class="side-user">{{ roleLabel }} · 已登录</div>
        </div>
      </aside>

      <div class="shell-body">
        <main class="app-main">
          <router-view v-slot="{ Component }">
            <component :is="Component" />
          </router-view>
        </main>
        <footer class="app-footer">健行 FitGo · 健身训练打卡与计划管理系统 · 广州商学院软件工程课程综合实践</footer>
      </div>
    </div>

    <template v-else>
      <main class="app-main app-main--guest">
        <router-view v-slot="{ Component }">
          <component :is="Component" />
        </router-view>
      </main>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useRoute, useRouter } from 'vue-router'
import { apiLogout } from '@/api/auth'
import { notifyUnread } from '@/api/common'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const unread = ref(0)
const roleLabel = computed(() => ({ STUDENT: '学员', COACH: '教练', ADMIN: '管理员' } as Record<string, string>)[auth.role] || auth.role)

let timer: ReturnType<typeof setInterval> | undefined

async function refreshUnread() {
  if (!auth.isLoggedIn) { unread.value = 0; return }
  try { unread.value = Number((await notifyUnread()).unread) || 0 } catch { /* 角标失败不打扰页面 */ }
}
function onUnreadEvent(e: Event) {
  const detail = (e as CustomEvent<number>).detail
  if (typeof detail === 'number') unread.value = Math.max(0, detail)
}

// 登录态变化、路由切换时刷新；每 30 秒轮询一次未读数；消息中心标记已读时通过事件即时同步。
watch(() => auth.isLoggedIn, (v) => { if (v) refreshUnread(); else unread.value = 0 })
watch(() => route.fullPath, () => { if (auth.isLoggedIn) refreshUnread() })
onMounted(() => {
  window.addEventListener('fitgo:unread', onUnreadEvent)
  if (auth.isLoggedIn) refreshUnread()
  timer = setInterval(refreshUnread, 30000)
})
onBeforeUnmount(() => {
  window.removeEventListener('fitgo:unread', onUnreadEvent)
  if (timer) clearInterval(timer)
})

async function logout() {
  // 先撤销服务端令牌家族；失败也要清本地会话，保证前端一定能退出
  try { await apiLogout() } catch { /* 网络/服务端异常不阻塞本地退出 */ }
  auth.clear()
  unread.value = 0
  router.push('/student/login')
}
</script>

<style scoped>
.side-msg { display: inline-flex; align-items: center; gap: 6px; }
.side-badge {
  display: inline-flex; align-items: center; justify-content: center;
  min-width: 18px; height: 18px; padding: 0 5px; border-radius: 999px;
  background: var(--fit-danger, #DC2626); color: #fff; font-size: 10.5px; font-weight: 700; line-height: 1;
}
@media (max-width: 760px) {
  .side-msg { padding: 6px 0; }
}
</style>
