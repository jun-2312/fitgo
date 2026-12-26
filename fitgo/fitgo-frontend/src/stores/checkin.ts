import { defineStore } from 'pinia'

/** M-05 打卡草稿、幂等键与同步状态（≤5 s） */
export const useCheckinStore = defineStore('checkin', {
  state: () => ({ draft: null as unknown, idempotencyKey: '', syncedAt: '' }),
  actions: {
    newKey() { this.idempotencyKey = crypto.randomUUID() },
    resetDraft() { this.draft = null }
  },
})
