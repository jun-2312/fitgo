import { defineStore } from 'pinia'

/** P-20 统一消息／通知中心；推送失败不影响站内消息可查 */
export const useNotifyStore = defineStore('notify', {
  state: () => ({ items: [] as { id: number; title: string; read: boolean }[] }),
  actions: {
    push(t: string) { this.items.unshift({ id: Date.now(), title: t, read: false }) }
  },
})
