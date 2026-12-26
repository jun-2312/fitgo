import{d as g,J as x,N as f,a as r,c as u,e as i,I as h,n as $,t as b,G as w,O as v,f as E,T as F,i as k}from"./index-C90Kt-sJ.js";import{_ as y}from"./_plugin-vue_export-helper-DlAUqK2U.js";const D={class:"ed-wrap"},S=["aria-expanded"],T=["aria-label"],A={class:"ed-head"},C={class:"ed-title"},B={class:"ed-body"},N={class:"ed-foot"},z=g({__name:"ExplainDialog",props:{title:{},label:{},icon:{type:Boolean}},setup(t){const a=k(!1);function o(s){s.key==="Escape"&&(a.value=!1)}return x(a,s=>{s?window.addEventListener("keydown",o):window.removeEventListener("keydown",o)}),f(()=>window.removeEventListener("keydown",o)),(s,n)=>(r(),u("span",D,[i("button",{type:"button",class:$(["ed-btn",{icon:t.icon}]),"aria-expanded":a.value,onClick:n[0]||(n[0]=h(l=>a.value=!a.value,["stop"]))},b(t.label||"说明"),11,S),(r(),w(F,{to:"body"},[a.value?(r(),u("div",{key:0,class:"ed-mask",onClick:n[3]||(n[3]=h(l=>a.value=!1,["self"]))},[i("div",{class:"ed-dialog",role:"dialog","aria-modal":"true","aria-label":t.title},[i("div",A,[i("p",C,b(t.title),1),i("button",{type:"button",class:"ed-close","aria-label":"关闭",onClick:n[1]||(n[1]=l=>a.value=!1)},"×")]),i("div",B,[v(s.$slots,"default",{},void 0,!0)]),i("div",N,[i("button",{type:"button",class:"btn btn-sm",onClick:n[2]||(n[2]=l=>a.value=!1)},"知道了")])],8,T)])):E("",!0)]))]))}}),H=y(z,[["__scopeId","data-v-c782f038"]]);function e(t){return String(t??"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&#39;")}const p=t=>Number.isFinite(Number(t))?Number(t).toFixed(1):"—",m={DONE:"完成",PARTIAL:"部分完成",MISSED:"缺卡",EXTRA:"计划外加练",REST:"休息日",FUTURE:"未到",PAUSED:"暂停豁免"},R={IN_RANGE:"ok",BELOW:"warn",NOT_STARTED:"warn",ABOVE:"bad",NO_PLAN:"muted",INSUFFICIENT:"muted"};function _(t){if(!t.length)return'<p class="muted">窗口内没有日历数据。</p>';const a=[];let o=[];return t.forEach((s,n)=>{if(o.push(`<td class="cal-cell s-${e(s.state)}" title="${e(s.statDate)} · ${e(m[s.state]??s.state)}">${e(s.statDate.slice(5))}</td>`),o.length===7||n===t.length-1){for(;o.length<7;)o.push('<td class="cal-cell s-EMPTY"></td>');a.push(`<tr>${o.join("")}</tr>`),o=[]}}),`<table class="cal"><thead><tr>${["一","二","三","四","五","六","日"].map(s=>`<th>${s}</th>`).join("")}</tr></thead><tbody>${a.join("")}</tbody></table>
    <p class="legend">${Object.entries(m).map(([s,n])=>`<span><i class="sw s-${s}"></i>${n}</span>`).join("")}</p>`}function j(t){const a=(t.metrics??[]).map(o=>{const s=(o.parts??[]).map(n=>`<span class="chip">${e(n.label)} ${e(n.value)}${e(n.unit||"")}</span>`).join("");return`<tr>
      <td class="k">${e(o.label)}</td>
      <td class="v">${e(o.value)}<small>${e(o.unit||"")}</small></td>
      <td>${s||'<span class="muted">—</span>'}</td>
      <td class="exp">${e(o.note||"")}</td>
    </tr>`}).join("");return a?`<table class="tbl"><thead><tr><th>指标</th><th>数值</th><th>分项</th><th>怎么读</th></tr></thead><tbody>${a}</tbody></table>`:'<p class="muted">本周期未生成核心指标。</p>'}function I(t){const a=(t.muscles??[]).map(o=>`<tr>
      <td class="k">${e(o.muscle)}</td>
      <td>${p(o.weeklySets)} 组/周</td>
      <td>${e(p(o.minSets))} ~ ${e(p(o.maxSets))}</td>
      <td class="v ${R[o.verdict]??""}">${e(o.verdictText)}</td>
      <td>${Math.round(Number(o.volumeKg)||0)} kg</td>
      <td class="exp">${e(o.explain||"")}</td>
    </tr>`).join("");return a?`<table class="tbl"><thead><tr><th>肌群</th><th>周均有效组</th><th>参考区间</th><th>判定</th><th>累计容量</th><th>口径</th></tr></thead><tbody>${a}</tbody></table>`:'<p class="muted">本周期还没有能归属到肌群的训练记录。</p>'}function P(t){const a=[];return t.fatigue&&a.push(`疲劳 ${t.fatigue}`),t.soreness&&a.push(`酸痛 ${t.soreness}`),t.sleepHours&&a.push(`睡眠 ${t.sleepHours}h`),t.painParts&&a.push(`疼痛 ${e(t.painParts)}`),t.content&&a.push(e(t.content)),a.join(" · ")||"（未填写文字）"}function M(t){var o,s;const a=[];return a.push({title:"一、核心指标",html:`${t.dataSufficient===!1?`<p class="warn-box">暂不判定：${e(t.withheldNote||"窗口样本不足")}</p>`:""}
      <table class="kv">
        <tr><td>观察窗口</td><td>${e(t.windowStart)} ~ ${e(t.windowEnd)}（${e(t.weeks)} 个自然周）</td></tr>
        <tr><td>执行率</td><td><b>${e(t.executionRate)}%</b></td></tr>
        <tr><td>出勤</td><td>${e(t.doneDays)} / ${e(t.plannedDays)} 天</td></tr>
        <tr><td>累计容量</td><td>${e(t.volumeKg)} kg</td></tr>
        <tr><td>训练水平</td><td>${e(t.levelTag||"未填写")}</td></tr>
        ${t.ruleBasis?`<tr><td>区间依据</td><td>${e(t.ruleBasis)}</td></tr>`:""}
      </table>
      ${j(t)}`}),a.push({title:"二、每块肌肉每周练了几组",html:I(t)}),a.push({title:"三、出勤日历",html:_(t.days??[])}),(o=t.highlights)!=null&&o.length&&a.push({title:"四、系统观察（未经教练确认）",html:`<ul class="hl">${t.highlights.map(n=>`<li>${e(n)}</li>`).join("")}</ul>`}),a.push({title:"五、教练批注",html:t.coachNote?`<div class="note"><div class="note-head"><span class="tag">教练</span><span class="muted">${e(t.coachNote.createdAt)}</span></div><p>${e(t.coachNote.content)}</p></div>
         <p class="muted">教练判断优先于上面的自动观察；有冲突时按这条执行。</p>`:'<p class="muted">教练还没有写批注；以上结论是系统按规则生成的观察，只反映记录，不等于教练判断。</p>'}),(s=t.selfReports)!=null&&s.length&&a.push({title:"六、学员主观反馈",html:t.selfReports.map(n=>`<div class="note"><div class="note-head"><span class="tag tag-stu">学员</span><span class="muted">${e(n.createdAt)}</span></div><p>${P(n)}</p></div>`).join("")}),t.disclaimer&&a.push({title:"附：口径与声明",html:`<p class="muted">${e(t.disclaimer)}</p>`}),a}const L=`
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
`;function K(t){var c;const a=`<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8" /><title>${e(t.title)}</title>
<style>${L}</style></head><body>
<h1>${e(t.title)}</h1>
${t.subtitle?`<p class="sub">${e(t.subtitle)}</p>`:""}
${(c=t.meta)!=null&&c.length?`<div class="meta">${t.meta.map(d=>`<span>${e(d)}</span>`).join("")}</div>`:""}
${t.sections.map(d=>`<section><h2>${e(d.title)}</h2>${d.html}</section>`).join("")}
${t.footer?`<p class="tip">${e(t.footer)}</p>`:""}
</body></html>`,o=document.getElementById("fitgo-report-print-frame");o&&o.remove();const s=document.createElement("iframe");s.id="fitgo-report-print-frame",s.setAttribute("aria-hidden","true"),s.style.cssText="position:fixed;right:0;bottom:0;width:0;height:0;border:0;",document.body.appendChild(s);const n=s.contentWindow;if(!n){s.remove();return}const l=n.document;l.open(),l.write(a),l.close(),window.setTimeout(()=>{try{n.focus(),n.print()}catch{}const d=()=>window.setTimeout(()=>{document.body.contains(s)&&s.remove()},800);n.addEventListener("afterprint",d,{once:!0}),window.setTimeout(()=>{document.body.contains(s)&&s.remove()},6e4)},100)}export{H as E,e as a,M as b,K as e};
