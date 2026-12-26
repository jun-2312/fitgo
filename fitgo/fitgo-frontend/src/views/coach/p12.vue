<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">12</span>
        <div>
          <h1>执行监督与点评</h1>
          <p class="ui-page-sub">FR-11 · API-22、23（已并入 P-21）</p>
        </div>
      </div>
      <span class="ui-page-role role-COACH">COACH</span>
    </header>

    <div class="card">
      <p class="card-title">本页内容已合并</p>
      <p class="card-sub">
        执行率看板、出勤、阶段报告、点评／督促与教练批注现在集中在同一个页面，避免两处重复维护、口径不一致。
        P-12 作为页码保留兼容，功能入口已迁移到「执行监督与学员报告」。
      </p>
      <div class="merge-list">
        <div class="merge-item"><b>原 P-12</b><span>执行率看板、点评/督促</span></div>
        <div class="merge-item"><b>原 P-21</b><span>出勤日历、阶段报告、学员主观反馈、教练批注</span></div>
        <div class="merge-item merged"><b>合并后 P-21</b><span>一个学员下拉 → 执行概览 → 出勤 → 报告 → 双向反馈，授权状态就地可见</span></div>
      </div>
      <router-link class="btn mt" to="/coach/students/report">前往「执行监督与学员报告」 →</router-link>
    </div>
  </section>
</template>

<style scoped>
.card-sub { margin: 4px 0 16px; font-size: 13px; line-height: 1.8; color: var(--fit-grey); }
.merge-list { display: grid; gap: 10px; }
.merge-item { display: grid; grid-template-columns: 96px 1fr; gap: 12px; padding: 12px 14px; border: 1px solid var(--fit-border-soft); border-radius: var(--fit-radius-sm); background: #FFFDF8; font-size: 13px; }
.merge-item b { color: var(--fit-primary); }
.merge-item span { color: var(--fit-ink-soft); line-height: 1.6; }
.merge-item.merged { background: var(--fit-primary-soft); border-color: #F0E6D6; }
</style>
