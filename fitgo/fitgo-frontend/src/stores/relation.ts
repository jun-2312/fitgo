import { defineStore } from 'pinia'
import { currentRelation } from '@/api/common'
import type { Id } from '@/types/dto'

/** M-03 枢纽状态：当前关系与四类逐项授权（撤销 ≤1 s 生效，页面刷新即重取）。 */
export const useRelationStore = defineStore('relation', {
  state: () => ({ grants: [] as string[], relationStatus: '', relationId: '' as Id }),
  actions: {
    setGrants(g: string[]) { this.grants = g },
    async refresh() {
      const c = await currentRelation()
      this.relationStatus = c.relation ? c.relation.relationStatus : 'RS_01'
      this.relationId = c.relation ? c.relation.relationId : ''
      this.grants = c.grants.filter(g => g.isGranted).map(g => g.grantType)
    },
  },
})
