/**
 * 阶段报告导出：把报告数据拼成一份带打印样式的独立 HTML，写进隐藏 iframe 调起浏览器打印，
 * 用户在选择目标打印机时选「另存为 PDF」即可存档/发送（不依赖任何后端组件或第三方库，中文不乱码）。
 */
import type { DayMark, ReportView } from '@/types/dto'

export interface ExportSection {
  title: string
  /** 已转义好的 HTML 片段（调用方用 esc() 拼装，禁止直接拼用户输入原文） */
  html: string
}

export interface ExportDoc {
  title: string
  /** 副标题：周期、观察窗口等 */
  subtitle?: string
  /** 顶部信息条：学员、生成时间、等级等短文本 */
  meta?: string[]
  sections: ExportSection[]
  footer?: string
}

/** HTML 转义：报告里的姓名、批注、反馈都来自用户输入，导出前一律转义。 */
export function esc(v: unknown): string {
  return String(v ?? '')
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;')
}

const fmt1 = (v: unknown) => (Number.isFinite(Number(v)) ? Number(v).toFixed(1) : '—')

const STATE_LABEL: Record<string, string> = {
  DONE: '完成', PARTIAL: '部分完成', MISSED: '缺卡', EXTRA: '计划外加练', REST: '休息日', FUTURE: '未到', PAUSED: '暂停豁免',
}
const VERDICT_CLASS: Record<string, string> = {
  IN_RANGE: 'ok', BELOW: 'warn', NOT_STARTED: 'warn', ABOVE: 'bad', NO_PLAN: 'muted', INSUFFICIENT: 'muted',
}

/** 出勤日历：7 列按周对齐，每格一天，状态用底色区分并配文字图例（不靠颜色单通道表达）。 */
function calHtml(days: DayMark[]): string {
  if (!days.length) return '<p class="muted">窗口内没有日历数据。</p>'
  const cells: string[] = []
  let row: string[] = []
  days.forEach((d, i) => {
    row.push(`<td class="cal-cell s-${esc(d.state)}" title="${esc(d.statDate)} · ${esc(STATE_LABEL[d.state] ?? d.state)}">${esc(d.statDate.slice(5))}</td>`)
    if (row.length === 7 || i === days.length - 1) {
      while (row.length < 7) row.push('<td class="cal-cell s-EMPTY"></td>')
      cells.push(`<tr>${row.join('')}</tr>`)
      row = []
    }
  })
  return `<table class="cal"><thead><tr>${['一', '二', '三', '四', '五', '六', '日'].map(w => `<th>${w}</th>`).join('')}</tr></thead><tbody>${cells.join('')}</tbody></table>
    <p class="legend">${Object.entries(STATE_LABEL).map(([k, v]) => `<span><i class="sw s-${k}"></i>${v}</span>`).join('')}</p>`
}

function metricsHtml(r: ReportView): string {
  const rows = (r.metrics ?? []).map(m => {
    const parts = (m.parts ?? []).map(p => `<span class="chip">${esc(p.label)} ${esc(p.value)}${esc(p.unit || '')}</span>`).join('')
    return `<tr>
      <td class="k">${esc(m.label)}</td>
      <td class="v">${esc(m.value)}<small>${esc(m.unit || '')}</small></td>
      <td>${parts || '<span class="muted">—</span>'}</td>
      <td class="exp">${esc(m.note || '')}</td>
    </tr>`
  }).join('')
  if (!rows) return '<p class="muted">本周期未生成核心指标。</p>'
  return `<table class="tbl"><thead><tr><th>指标</th><th>数值</th><th>分项</th><th>怎么读</th></tr></thead><tbody>${rows}</tbody></table>`
}

function musclesHtml(r: ReportView): string {
  const rows = (r.muscles ?? []).map(m => `<tr>
      <td class="k">${esc(m.muscle)}</td>
      <td>${fmt1(m.weeklySets)} 组/周</td>
      <td>${esc(fmt1(m.minSets))} ~ ${esc(fmt1(m.maxSets))}</td>
      <td class="v ${VERDICT_CLASS[m.verdict] ?? ''}">${esc(m.verdictText)}</td>
      <td>${Math.round(Number(m.volumeKg) || 0)} kg</td>
      <td class="exp">${esc(m.explain || '')}</td>
    </tr>`).join('')
  if (!rows) return '<p class="muted">本周期还没有能归属到肌群的训练记录。</p>'
  return `<table class="tbl"><thead><tr><th>肌群</th><th>周均有效组</th><th>参考区间</th><th>判定</th><th>累计容量</th><th>口径</th></tr></thead><tbody>${rows}</tbody></table>`
}

function feedbackLines(s: { fatigue?: number | null; soreness?: number | null; sleepHours?: number | null; painParts?: string | null; content?: string | null }): string {
  const bits: string[] = []
  if (s.fatigue) bits.push(`疲劳 ${s.fatigue}`)
  if (s.soreness) bits.push(`酸痛 ${s.soreness}`)
  if (s.sleepHours) bits.push(`睡眠 ${s.sleepHours}h`)
  if (s.painParts) bits.push(`疼痛 ${esc(s.painParts)}`)
  if (s.content) bits.push(esc(s.content))
  return bits.join(' · ') || '（未填写文字）'
}

/** 把阶段报告（学员端 / 教练端同一份 ReportView）拆成可打印的几段。 */
export function buildReportSections(r: ReportView): ExportSection[] {
  const out: ExportSection[] = []

  out.push({
    title: '一、核心指标',
    html: `${r.dataSufficient === false ? `<p class="warn-box">暂不判定：${esc(r.withheldNote || '窗口样本不足')}</p>` : ''}
      <table class="kv">
        <tr><td>观察窗口</td><td>${esc(r.windowStart)} ~ ${esc(r.windowEnd)}（${esc(r.weeks)} 个自然周）</td></tr>
        <tr><td>执行率</td><td><b>${esc(r.executionRate)}%</b></td></tr>
        <tr><td>出勤</td><td>${esc(r.doneDays)} / ${esc(r.plannedDays)} 天</td></tr>
        <tr><td>累计容量</td><td>${esc(r.volumeKg)} kg</td></tr>
        <tr><td>训练水平</td><td>${esc(r.levelTag || '未填写')}</td></tr>
        ${r.ruleBasis ? `<tr><td>区间依据</td><td>${esc(r.ruleBasis)}</td></tr>` : ''}
      </table>
      ${metricsHtml(r)}`,
  })

  out.push({ title: '二、每块肌肉每周练了几组', html: musclesHtml(r) })
  out.push({ title: '三、出勤日历', html: calHtml(r.days ?? []) })

  if (r.highlights?.length) {
    out.push({ title: '四、系统观察（未经教练确认）', html: `<ul class="hl">${r.highlights.map(h => `<li>${esc(h)}</li>`).join('')}</ul>` })
  }

  out.push({
    title: '五、教练批注',
    html: r.coachNote
      ? `<div class="note"><div class="note-head"><span class="tag">教练</span><span class="muted">${esc(r.coachNote.createdAt)}</span></div><p>${esc(r.coachNote.content)}</p></div>
         <p class="muted">教练判断优先于上面的自动观察；有冲突时按这条执行。</p>`
      : '<p class="muted">教练还没有写批注；以上结论是系统按规则生成的观察，只反映记录，不等于教练判断。</p>',
  })

  if (r.selfReports?.length) {
    out.push({
      title: '六、学员主观反馈',
      html: r.selfReports.map(s => `<div class="note"><div class="note-head"><span class="tag tag-stu">学员</span><span class="muted">${esc(s.createdAt)}</span></div><p>${feedbackLines(s)}</p></div>`).join(''),
    })
  }

  if (r.disclaimer) {
    out.push({ title: '附：口径与声明', html: `<p class="muted">${esc(r.disclaimer)}</p>` })
  }
  return out
}

const PRINT_CSS = `
  @page { size: A4; margin: 14mm 12mm; }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
  body { margin: 0; font-family: "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "Source Han Sans SC", sans-serif; color: #151812; font-size: 11.5px; line-height: 1.65; }
  h1 { margin: 0 0 4px; font-size: 19px; }
  .sub { margin: 0 0 8px; color: #6E7065; font-size: 12px; }
  .meta { display: flex; flex-wrap: wrap; gap: 6px 14px; padding: 6px 0 10px; border-bottom: 2px solid #FF5A1F; margin-bottom: 12px; color: #3D4037; font-size: 11px; }
  h2 { font-size: 13.5px; margin: 16px 0 8px; padding-left: 8px; border-left: 3px solid #FF5A1F; page-break-after: avoid; }
  section { page-break-inside: avoid; }
  .muted { color: #6B7280; }
  .v { font-weight: 700; color: #151812; white-space: nowrap; }
  .v small { font-weight: 500; color: #6B7280; margin-left: 2px; }
  .v.ok { color: #15803D; } .v.warn { color: #B45309; } .v.bad { color: #B91C1C; }
  table { width: 100%; border-collapse: collapse; }
  table.tbl { font-size: 11px; margin-top: 6px; }
  table.tbl th { text-align: left; color: #6E7065; font-weight: 600; padding: 5px 6px; border-bottom: 1px solid #E6E0D3; background: #FAF8F2; }
  table.tbl td { padding: 5px 6px; border-bottom: 1px solid #F0ECE1; vertical-align: top; }
  table.tbl td.k { font-weight: 700; white-space: nowrap; }
  table.tbl td.exp { color: #6E7065; font-size: 10px; }
  table.kv { font-size: 11.5px; margin-bottom: 8px; }
  table.kv td { padding: 4px 6px; border-bottom: 1px solid #F0ECE1; }
  table.kv td:first-child { width: 92px; color: #6E7065; }
  .chip { display: inline-block; margin: 0 4px 3px 0; padding: 1px 6px; border-radius: 999px; background: #FFF1E9; color: #C93D0B; font-size: 10px; }
  table.cal { max-width: 380px; table-layout: fixed; margin-top: 4px; }
  table.cal th { font-size: 10px; color: #6B7280; font-weight: 500; padding: 2px 0; text-align: center; }
  table.cal td.cal-cell { height: 26px; border: 1px solid #fff; text-align: center; font-size: 9.5px; color: #3D4037; padding: 0; }
  .s-DONE { background: #FFF1E9; } .s-PARTIAL { background: #FDE68A; } .s-MISSED { background: #FDE2DB; }
  .s-EXTRA { background: #FFE4D2; } .s-REST { background: #F3F0E8; } .s-FUTURE { background: #FFFFFF; border: 1px dashed #D6CFC0 !important; }
  .s-PAUSED { background: #EEF2F7; border: 1px dotted #9AA7B8 !important; }
  .s-EMPTY { background: #FFFFFF; }
  .legend { display: flex; flex-wrap: wrap; gap: 4px 12px; font-size: 10px; color: #6E7065; margin: 8px 0 0; }
  .legend .sw { display: inline-block; width: 9px; height: 9px; border-radius: 2px; border: 1px solid #D6CFC0; margin-right: 4px; vertical-align: -1px; }
  .legend .sw.s-FUTURE { border-style: dashed; }
  .hl { margin: 0; padding-left: 18px; } .hl li { margin: 3px 0; }
  .note { padding: 8px 10px; border: 1px solid #E6E0D3; border-radius: 6px; background: #FFFBF6; margin-bottom: 6px; page-break-inside: avoid; }
  .note p { margin: 4px 0 0; white-space: pre-wrap; }
  .note-head { display: flex; gap: 8px; align-items: center; font-size: 10.5px; }
  .tag { padding: 1px 7px; border-radius: 999px; background: #FF5A1F; color: #fff; font-weight: 700; }
  .tag-stu { background: #6B7280; }
  .warn-box { padding: 6px 10px; border: 1px solid #F5D9A8; background: #FFF8E8; border-radius: 6px; margin: 0 0 8px; }
  .tip { margin-top: 14px; padding-top: 8px; border-top: 1px dashed #E6E0D3; font-size: 10px; color: #6B7280; }
`

/** 调起打印（隐藏 iframe，不弹新窗口、不被拦截器拦）；关闭打印对话框后自动清理。 */
export function exportReportPdf(doc: ExportDoc): void {
  const html = `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8" /><title>${esc(doc.title)}</title>
<style>${PRINT_CSS}</style></head><body>
<h1>${esc(doc.title)}</h1>
${doc.subtitle ? `<p class="sub">${esc(doc.subtitle)}</p>` : ''}
${doc.meta?.length ? `<div class="meta">${doc.meta.map(m => `<span>${esc(m)}</span>`).join('')}</div>` : ''}
${doc.sections.map(s => `<section><h2>${esc(s.title)}</h2>${s.html}</section>`).join('')}
${doc.footer ? `<p class="tip">${esc(doc.footer)}</p>` : ''}
</body></html>`

  const old = document.getElementById('fitgo-report-print-frame')
  if (old) old.remove()
  const iframe = document.createElement('iframe')
  iframe.id = 'fitgo-report-print-frame'
  iframe.setAttribute('aria-hidden', 'true')
  iframe.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0;'
  document.body.appendChild(iframe)
  const win = iframe.contentWindow
  if (!win) { iframe.remove(); return }
  const d = win.document
  d.open()
  d.write(html)
  d.close()

  // 等一帧让字体与排版落定，再调起打印；用户选「另存为 PDF」即可导出
  window.setTimeout(() => {
    try {
      win.focus()
      win.print()
    } catch { /* 打印被浏览器阻止时静默失败，页面不受影响 */ }
    const cleanup = () => window.setTimeout(() => { if (document.body.contains(iframe)) iframe.remove() }, 800)
    win.addEventListener('afterprint', cleanup, { once: true })
    window.setTimeout(() => { if (document.body.contains(iframe)) iframe.remove() }, 60000)
  }, 100)
}
