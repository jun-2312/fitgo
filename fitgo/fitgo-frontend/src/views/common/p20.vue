<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">20</span>
        <div>
          <h1>统一消息／通知中心</h1>
          <p class="ui-page-sub">FR-07／11／15 · E-06</p>
        </div>
      </div>
      <span class="ui-page-role">通用</span>
    </header>
    <p class="ui-page-note">提醒先落站内消息，推送失败不影响可查；消息按游标分页加载，历史超过保留期（默认 90 天）自动清理。</p>

    <div class="card">
      <div class="bar">
        <div class="filters">
          <button v-for="f in filters" :key="f.key" class="filter" :aria-pressed="active === f.key"
            :class="{ on: active === f.key }" @click="active = f.key">
            {{ f.label }}<span v-if="unreadOf(f.key)" class="badge">{{ unreadOf(f.key) }}</span>
          </button>
        </div>
        <div class="bar-right">
          <span v-if="unreadCount" class="unread-tip">未读 {{ unreadCount }} 条 · 点消息即可标记已读</span>
          <span v-else-if="items.length" class="all-read-tip">已全部读完</span>
          <button class="btn btn-ghost btn-sm" :disabled="!unreadCount || markingAll" @click="markAll">
            {{ markingAll ? '处理中…' : '全部标为已读' }}
          </button>
          <button class="btn btn-sm" :disabled="loading" @click="reload">{{ loading ? '刷新中…' : '刷新消息' }}</button>
        </div>
      </div>

      <div v-if="shown.length" class="groups">
        <div v-for="g in grouped" :key="g.category" class="group">
          <p class="group-title">{{ categoryLabel[g.category] || '其他' }}</p>
          <ul class="list">
            <li v-for="(m, i) in g.items" :key="m.id || (m.raw + i)" class="msg"
              :class="{ read: m.read, unread: !m.read }" :title="m.read ? '已读' : '点击标记为已读'"
              tabindex="0" role="button" :aria-label="m.read ? m.title : `${m.title}（未读，点击标记已读）`"
              @click="markOne(m)" @keyup.enter="markOne(m)">
              <span class="dot" :class="['c-' + m.category, { off: m.read }]" aria-hidden="true"></span>
              <div class="msg-body">
                <div class="msg-head">
                  <b>{{ m.title }}<span v-if="!m.read" class="unread-tag">未读</span></b>
                  <time>{{ m.time }}</time>
                </div>
                <p>{{ m.content }}</p>
              </div>
            </li>
          </ul>
        </div>
        <div class="more-bar">
          <button v-if="hasMore" class="btn btn-ghost btn-sm" :disabled="loadingMore" @click="loadMore">
            {{ loadingMore ? '加载中…' : '加载更早的消息' }}
          </button>
          <span v-else class="muted">已加载全部 {{ items.length }} 条消息</span>
        </div>
      </div>
      <div v-else-if="loading" class="ui-empty-inline"><span class="muted">正在加载消息…</span></div>
      <div v-else class="ui-empty-inline">
        <div class="ui-empty-icon">🔔</div>
        <div>
          <strong>{{ active === 'ALL' ? '暂无站内消息' : '这一类暂无消息' }}</strong>
          <span>{{ active === 'ALL' ? '绑定、计划、复盘、批注与新提醒会出现在这里。' : '切换上方类别查看其他消息。' }}</span>
        </div>
      </div>
    </div>

    <div v-if="err" class="ui-notice ui-notice-error"><span class="ui-notice-icon">!</span><span>{{ err }}</span></div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { markNotifyRead, notifyPage } from '@/api/common'
import type { NotifyView } from '@/types/dto'

const PAGE_SIZE = 20
const items = ref<NotifyView[]>([])
/** 服务端未读总数（含尚未加载的更早消息），顶栏角标与页面提示共用。 */
const unread = ref(0)
const hasMore = ref(false)
const nextBeforeId = ref<string | null>(null)
const active = ref<'ALL' | NotifyView['category']>('ALL')
const loading = ref(false)
const loadingMore = ref(false)
const markingAll = ref(false)
const err = ref('')

const filters: { key: 'ALL' | NotifyView['category']; label: string }[] = [
  { key: 'ALL', label: '全部' },
  { key: 'REVIEW', label: '复盘与批注' },
  { key: 'PLAN', label: '计划' },
  { key: 'RELATION', label: '绑定与授权' },
  { key: 'FEEDBACK', label: '点评与问答' },
  { key: 'CHECKIN', label: '打卡' },
  { key: 'SYSTEM', label: '系统' },
]
const categoryLabel: Record<string, string> = {
  REVIEW: '复盘与批注', PLAN: '计划与排课', RELATION: '绑定与授权',
  FEEDBACK: '点评与问答', CHECKIN: '打卡', SYSTEM: '系统消息',
}

function publishUnread() {
  window.dispatchEvent(new CustomEvent('fitgo:unread', { detail: unread.value }))
}

async function reload() {
  loading.value = true
  err.value = ''
  try {
    const page = await notifyPage({ limit: PAGE_SIZE })
    items.value = page.items || []
    hasMore.value = !!page.hasMore
    nextBeforeId.value = page.nextBeforeId || null
    unread.value = Number(page.unread) || 0
    publishUnread()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) }
  finally { loading.value = false }
}
async function loadMore() {
  if (!hasMore.value || !nextBeforeId.value || loadingMore.value) return
  loadingMore.value = true
  err.value = ''
  try {
    const page = await notifyPage({ beforeId: nextBeforeId.value, limit: PAGE_SIZE })
    const known = new Set(items.value.map(m => m.id))
    items.value = items.value.concat((page.items || []).filter(m => !m.id || !known.has(m.id)))
    hasMore.value = !!page.hasMore
    nextBeforeId.value = page.nextBeforeId || null
    unread.value = Number(page.unread) || 0
    publishUnread()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) }
  finally { loadingMore.value = false }
}
onMounted(reload)

const unreadCount = computed(() => unread.value)
/** 分组筛选上的角标：已加载条目里各类的未读数。 */
function unreadOf(key: string) {
  if (key === 'ALL') return unread.value
  return items.value.filter(m => m.category === key && !m.read).length
}
const shown = computed(() => active.value === 'ALL' ? items.value : items.value.filter(m => m.category === active.value))

/** 点击一条消息：未读则调后端标记已读，成功后本地同步为已读并刷新未读数。 */
async function markOne(m: NotifyView) {
  if (m.read) return
  if (!m.id) { err.value = '消息缺少标识（后端可能仍是旧版本，请重启后端服务后再试）'; return }
  err.value = ''
  try {
    const res = await markNotifyRead({ ids: [m.id] })
    m.read = true
    unread.value = Number(res?.unread ?? Math.max(0, unread.value - 1))
    publishUnread()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) }
}

async function markAll() {
  if (!unread.value || markingAll.value) return
  markingAll.value = true
  err.value = ''
  try {
    const res = await markNotifyRead({ all: true })
    for (const m of items.value) m.read = true
    unread.value = Number(res?.unread ?? 0)
    publishUnread()
  } catch (e) { err.value = e instanceof Error ? e.message : String(e) }
  finally { markingAll.value = false }
}
const grouped = computed(() => {
  const map = new Map<string, NotifyView[]>()
  for (const m of shown.value) {
    if (!map.has(m.category)) map.set(m.category, [])
    map.get(m.category)!.push(m)
  }
  return [...map.entries()].map(([category, items]) => ({ category, items }))
})
</script>

<style scoped>
.bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.bar-right { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.unread-tip { font-size: 12px; font-weight: 600; color: var(--fit-primary); }
.all-read-tip { font-size: 12px; color: var(--fit-grey); }
.filters { display: flex; flex-wrap: wrap; gap: 6px; }
.filter { padding: 5px 11px; border-radius: 999px; border: 1px solid var(--fit-border); background: #fff; font-size: 12px; color: var(--fit-grey); cursor: pointer; }
.filter.on { color: var(--fit-primary); background: var(--fit-primary-soft); border-color: #F0E6D6; font-weight: 700; }
.filter:focus-visible, .msg:focus-visible { outline: 2px solid var(--fit-primary); outline-offset: 2px; }
.badge { display: inline-block; margin-left: 5px; padding: 0 6px; border-radius: 999px; background: var(--fit-primary); color: #fff; font-size: 10px; }
.group + .group { margin-top: 18px; }
.group-title { margin: 0 0 8px; font-size: 12px; font-weight: 700; color: var(--fit-ink-soft); }
.list { list-style: none; margin: 0; padding: 0; }
.msg { display: flex; gap: 10px; padding: 11px 8px; border-top: 1px solid var(--fit-border-soft); border-radius: 6px; }
.msg:first-child { border-top: 0; }
.msg.unread { cursor: pointer; }
.msg.unread:hover { background: var(--fit-primary-soft); }
.msg.read .msg-head b { font-weight: 500; color: var(--fit-grey); }
.msg.read .msg-body p { color: var(--fit-grey); }
.unread-tag { display: inline-block; margin-left: 6px; padding: 0 6px; border-radius: 999px; background: var(--fit-danger-soft); color: var(--fit-danger); font-size: 10px; font-weight: 700; vertical-align: 1px; }
.dot { flex: 0 0 8px; height: 8px; margin-top: 5px; border-radius: 50%; background: var(--fit-primary); }
.dot.off { background: #E6E0D3; }
.dot.c-REVIEW { background: #E0480F; }
.dot.c-PLAN { background: var(--fit-primary); }
.dot.c-RELATION { background: #FF7A45; }
.dot.c-FEEDBACK { background: var(--fit-success); }
.dot.c-CHECKIN { background: #F59E0B; }
.dot.c-SYSTEM { background: var(--fit-grey-light); }
.msg-body { flex: 1; min-width: 0; }
.msg-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
.msg-head b { font-size: 13px; color: var(--fit-ink); }
.msg-head time { font-size: 11px; color: var(--fit-grey-light); white-space: nowrap; }
.msg-body p { margin: 3px 0 0; font-size: 12.5px; line-height: 1.6; color: var(--fit-ink-soft); word-break: break-word; }
.more-bar { display: flex; justify-content: center; padding: 14px 0 4px; }
.more-bar .muted { font-size: 12px; color: var(--fit-grey); }
@media (max-width: 640px) {
  .bar { align-items: flex-start; flex-direction: column; }
  .bar-right { width: 100%; }
  .msg-head { flex-direction: column; gap: 2px; }
}
</style>
