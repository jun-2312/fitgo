<template>
  <section class="ui-page">
    <header class="ui-page-head">
      <div class="ui-page-ident">
        <span class="ui-page-no">08</span>
        <div>
          <h1>计划编制与版本管理</h1>
          <p class="ui-page-sub">按周排课 · 草稿可改可删 · 派发后只读</p>
        </div>
      </div>
      <div class="head-right">
        <button type="button" class="btn btn-ghost btn-sm" @click="helpOpen = true">使用说明</button>
        <span class="ui-page-role role-COACH">COACH</span>
      </div>
    </header>

    <div class="card">
      <p class="card-title">第 1 步 · 选择学员与周期</p>
      <div class="grid">
        <div class="field">
          <label>选择学员</label>
          <select class="input" v-model="selectedRelation" @change="onSelect">
            <option value="">— 请选择学员 —</option>
            <option v-for="r in students" :key="r.relationId" :value="r.relationId">
              {{ studentLabel(r) }} · {{ label(RelationStatus, r.relationStatus) }}
            </option>
          </select>
        </div>
        <div class="field"><label>开始日期（开局日）</label><input class="input" v-model="startDate" type="date" :min="minStartDate" @change="onStartChange" /></div>
        <div class="field"><label>总周数（1-52）</label><input class="input" v-model.number="totalWeeks" type="number" min="1" max="52" /></div>
        <div class="field"><label>分化方式</label><input class="input" v-model="splitPattern" /></div>
      </div>
      <p class="muted">当前学员：{{ currentRelationLabel }}</p>

      <div v-if="fromFeedback" class="fb-banner">
        <b>来自训练后反馈</b>
        <span v-if="fbReplaceName">相关动作「{{ fbReplaceName }}」已在下方标出：可直接点「用替代动作替换」或改为其他动作；改完点「② 保存为新版本」再派发。</span>
        <span v-else>已带入该学员的近期负荷与减载建议（见下方「渐进复制」弹窗，可直接采纳建议参数）。</span>
      </div>

      <div v-if="!students.length" class="ui-notice ui-notice-error mt">
        <span class="ui-notice-icon">!</span>
        <span>你还没有「服务中／周期复盘」的学员。需要先在「绑定申请」同意学员申请，再让学员在「数据授权」页提交授权把关系推进到 RS_04。</span>
      </div>

      <p class="card-title mt">周历排课</p>
      <div class="week-tabs">
        <button v-for="w in weeks" :key="w.weekNo" type="button" class="wk-tab"
          :class="{ 'wk-tab-on': activeWeek === w.weekNo }" @click="activeWeek = w.weekNo">
          第 {{ w.weekNo }} 周
          <span class="wk-tab-dot">{{ weekSummary(w) }}</span>
        </button>
        <span class="week-tabs-gap"></span>
        <button class="btn btn-ghost btn-sm" :disabled="activeWeek >= totalWeeks"
          title="把当前这一周的安排，原样铺到它后面的每一周" @click="copyToLater(false)">复制到后续周</button>
        <button class="btn btn-ghost btn-sm" :disabled="activeWeek >= totalWeeks"
          title="先看系统按学员画像给出的块长与减载建议，确认后再铺开" @click="openProgressive">渐进复制…</button>
      </div>

      <div class="week-strip">
        <button v-for="d in currentWeek.days" :key="d.dayNo" type="button" class="wk-cell"
          :class="{ 'wk-on': !d.rest && !isLocked(d.dayNo), 'wk-off': d.rest && !isLocked(d.dayNo),
                    'wk-active': activeDay === d.dayNo && !isLocked(d.dayNo), 'wk-locked': isLocked(d.dayNo) }"
          :disabled="isLocked(d.dayNo)"
          :title="isLocked(d.dayNo) ? '开始日 ' + startDate + ' 之前的日期不可排课' : ''"
          @click="selectDay(d.dayNo)">
          <span class="wk-name">{{ WEEKDAYS[d.dayNo - 1] }}<i class="wk-date">{{ dayDateLabel(d.dayNo) }}</i></span>
          <span class="wk-state">{{ isLocked(d.dayNo) ? '未开始' : (d.rest ? '休息' : '训练') }}</span>
          <span class="wk-parts">{{ isLocked(d.dayNo) ? '开始日前不可选' : (d.rest ? '—' : partsOf(d)) }}</span>
          <span class="wk-count">{{ isLocked(d.dayNo) ? '—' : (d.rest ? '不排课' : d.items.length + ' 个动作') }}</span>
        </button>
      </div>

      <div class="day-bar">
        <span class="day-bar-title">第 {{ activeWeek }} 周 · {{ WEEKDAYS[activeDay - 1] }} · {{ isLocked(activeDay) ? '未开始（不可排课）' : (currentDay.rest ? '休息日' : '训练日') }}</span>
        <span class="day-bar-parts">{{ isLocked(activeDay) ? '第 1 周从 ' + startDate + ' 开始，之前的星期几不可选' : (currentDay.rest ? '这天不排课，学员端不会出现任务' : partsOf(currentDay)) }}</span>
        <button class="btn btn-ghost btn-sm" :disabled="isLocked(activeDay)" @click="toggleRest">
          {{ currentDay.rest ? '改为训练日' : '改为休息日' }}
        </button>
        <select v-if="!currentDay.rest && !isLocked(activeDay)" class="input day-copy" v-model="copyTarget" @change="copyDay">
          <option value="">复制到…</option>
          <option v-for="d in currentWeek.days" :key="d.dayNo" :value="String(d.dayNo)" :disabled="d.dayNo === activeDay || isLocked(d.dayNo)">
            {{ WEEKDAYS[d.dayNo - 1] }}
          </option>
        </select>
        <select v-if="!currentDay.rest && !isLocked(activeDay)" class="input day-copy" v-model="templatePick" @change="applyTemplate">
          <option value="">套用模板…</option>
          <option v-for="t in dayTemplates" :key="t.key" :value="t.key">{{ t.label }}</option>
        </select>
      </div>
      <template v-if="!currentDay.rest && !isLocked(activeDay)">
        <div class="ex-list">
          <div v-for="(it, i) in currentDay.items" :key="i" class="ex-card" :class="{ 'ex-fb-target': isReplaceTarget(it) }">
            <div class="ex-card-head">
              <span class="ex-no">动作 {{ i + 1 }}</span>
              <span class="ex-summary">{{ it.exerciseName || '未命名动作' }}<template v-if="it.muscleGroup"> · {{ it.muscleGroup }}</template></span>
              <button v-if="isReplaceTarget(it) && it.substitute" class="btn btn-ghost btn-sm" @click="replaceWithSubstitute(it)">用替代动作替换</button>
              <button class="btn btn-ghost btn-sm" @click="currentDay.items.splice(i, 1)">删除</button>
            </div>
            <div class="ex-grid">
              <div class="ex-field ex-field-wide">
                <label class="ex-label" :for="'ex-pick-' + activeWeek + '-' + activeDay + '-' + i">动作名称
                  <i class="ex-unit" v-if="inLib(it.exerciseName)">来自动作库</i>
                  <i class="ex-unit ex-unit-new" v-else-if="(it.exerciseName || '').trim()">新动作 · 保存时自动入库</i>
                </label>
                <select :id="'ex-pick-' + activeWeek + '-' + activeDay + '-' + i" class="input" :value="pickOf(it)" @change="onPick(it, $event)">
                  <option value="">— 从动作库选择 —</option>
                  <option v-for="e in exLib" :key="e.exerciseId" :value="e.name">{{ e.name }}（{{ e.muscleGroup }} · {{ e.defaultSets }}×{{ e.defaultReps }}）</option>
                  <option value="__custom__">＋ 输入新动作（保存时自动存入动作库）</option>
                </select>
                <input v-if="isCustomName(it)" class="input" v-model="it.exerciseName" maxlength="60" placeholder="输入动作名称，如 壶铃摆动" @blur="onCustomName(it)" />
              </div>
              <label class="ex-field">
                <span class="ex-label">部位</span>
                <input class="input" v-model="it.muscleGroup" placeholder="如 胸" />
              </label>
              <label class="ex-field">
                <span class="ex-label">组数 <i class="ex-unit">组</i></span>
                <input class="input" v-model.number="it.sets" type="number" min="1" placeholder="4" />
              </label>
              <label class="ex-field">
                <span class="ex-label">次数 <i class="ex-unit">次/组</i></span>
                <input class="input" v-model.number="it.reps" type="number" min="1" placeholder="8" />
              </label>
              <label class="ex-field">
                <span class="ex-label">强度 <i class="ex-unit">%1RM</i></span>
                <input class="input" v-model.number="it.intensityPct" type="number" min="1" max="100" placeholder="70" />
              </label>
              <label class="ex-field">
                <span class="ex-label">休息 <i class="ex-unit">秒</i></span>
                <input class="input" v-model.number="it.restSec" type="number" min="0" placeholder="90" />
              </label>
            </div>
            <div v-if="libTipsOf(it.exerciseName)" class="lib-tips">
              <div v-if="libTipsOf(it.exerciseName)!.keyPoints" class="lib-tip-line"><span class="lib-tag">要点</span><span>{{ libTipsOf(it.exerciseName)!.keyPoints }}</span></div>
              <div v-if="libTipsOf(it.exerciseName)!.commonMistakes" class="lib-tip-line"><span class="lib-tag lib-tag-warn">易错</span><span>{{ libTipsOf(it.exerciseName)!.commonMistakes }}</span></div>
              <a v-if="libTipsOf(it.exerciseName)!.demoUrl" class="lib-link" :href="libTipsOf(it.exerciseName)!.demoUrl!" target="_blank" rel="noopener">查看教学视频 / 动作示范 ↗</a>
            </div>
            <button class="ex-toggle" type="button" @click="it._open = !it._open">
              {{ it._open ? '收起 执行与保护 ↑' : '展开 热身 / 替代 / 停止条件 / 时长 / RPE ↓' }}
            </button>
            <div v-if="it._open" class="ex-grid ex-extra">
              <label class="ex-field ex-field-wide">
                <span class="ex-label">热身建议 <i class="ex-unit">选填</i></span>
                <input class="input" v-model="it.warmup" placeholder="如 肩袖绕环 + 空杆 2 组" />
              </label>
              <label class="ex-field ex-field-wide">
                <span class="ex-label">替代动作 <i class="ex-unit">选填·不适时降级</i></span>
                <input class="input" v-model="it.substitute" placeholder="如 哑铃卧推 / 弹力带下拉" />
              </label>
              <label class="ex-field ex-field-wide">
                <span class="ex-label">停止条件 <i class="ex-unit">选填·出现即停</i></span>
                <input class="input" v-model="it.stopCondition" placeholder="如 尖锐痛、眩晕、异常气短立即停止" />
              </label>
              <label class="ex-field">
                <span class="ex-label">预计时长 <i class="ex-unit">分钟</i></span>
                <input class="input" v-model.number="it.durationMin" type="number" min="0" placeholder="选填" />
              </label>
              <label class="ex-field">
                <span class="ex-label">目标 RPE <i class="ex-unit">1-10</i></span>
                <input class="input" v-model.number="it.rpeTarget" type="number" min="1" max="10" step="0.5" placeholder="选填" />
              </label>
            </div>
          </div>
        </div>
        <button class="btn btn-ghost mt" @click="addItem">+ 给第 {{ activeWeek }} 周 {{ WEEKDAYS[activeDay - 1] }}添加动作</button>
      </template>
      <div v-else-if="isLocked(activeDay)" class="wk-empty">
        <p class="muted">{{ WEEKDAYS[activeDay - 1] }}早于开局日 {{ startDate }}，不可排课。需要更早开始请调整「开始日期」。</p>
      </div>
      <div v-else class="wk-empty">
        <p class="muted">{{ WEEKDAYS[activeDay - 1] }}为休息日，不生成日课。</p>
      </div>

      <p class="muted mt">本周训练 {{ trainingDaysOf(currentWeek).length }} 天 · 全部 {{ totalWeeks }} 周共 {{ totalScheduleDays }} 天日课</p>
    </div>

    <div class="card">
      <div class="card-head">
        <p class="card-title">我的计划模板</p>
        <span class="muted small">把常用周计划存为模板，一键套用到新学员（自动按周展开）</span>
      </div>
      <div class="tpl-save">
        <input class="input" v-model="tplName" maxlength="60" placeholder="模板名称，如：新手四周全身计划" />
        <input class="input" v-model="tplNote" maxlength="200" placeholder="备注（选填），如：适合每周 3 练" />
        <button class="btn btn-ghost" :disabled="!tplName.trim() || tplSaving" @click="saveTpl">
          {{ tplSaving ? '保存中…' : '把当前周历存为模板' }}
        </button>
      </div>
      <p v-if="tplErr" class="tpl-err">{{ tplErr }}</p>
      <div v-if="tplList.length" class="tpl-list">
        <div v-for="t in tplList" :key="t.templateId" class="tpl-item">
          <div class="tpl-info">
            <b>{{ t.name }}</b>
            <span class="tpl-meta">{{ t.totalWeeks }} 周 · 每周 {{ t.weeklyDays }} 天 · {{ t.splitPattern }}</span>
            <span v-if="t.note" class="tpl-note">{{ t.note }}</span>
          </div>
          <div class="tpl-actions">
            <button class="btn btn-ghost btn-sm" :disabled="!relationId || tplApplying === t.templateId" @click="applyTpl(t)">
              {{ tplApplying === t.templateId ? '生成中…' : '套用到当前学员' }}
            </button>
            <template v-if="tplDeleting === t.templateId">
              <span class="del-ask">确认删除？</span>
              <button class="btn btn-ghost btn-sm" @click="removeTpl(t)">确认</button>
              <button class="btn btn-ghost btn-sm" @click="tplDeleting = ''">取消</button>
            </template>
            <button v-else class="btn btn-ghost btn-sm" @click="tplDeleting = t.templateId">删除</button>
          </div>
        </div>
      </div>
      <p v-else class="muted">还没有模板：先在上方排好周历并填个名字存下来；下次选好学员后点「套用到当前学员」即可。</p>
      <p class="muted mt">套用会为当前学员生成一份新的计划草稿（自动按周展开，未列出的周沿用上一周），仍需你检查后手动派发。</p>
    </div>

    <div class="card">
      <p class="card-title">第 2～3 步 · 保存与派发</p>
      <p v-if="editingPlanId" class="edit-banner">
        正在修改草稿 v{{ editingVersionNo }}：保存会<strong>直接覆盖这一版</strong>，版本号不变。
      </p>
      <div v-if="jointWarnings.length" class="joint-warning">
        <b>关节禁忌提示（软拦截，不自动改动作）</b>
        <ul><li v-for="(w, i) in jointWarnings" :key="'jw' + i">{{ w }}</li></ul>
        <p class="muted">请结合学员画像与动作质量判断，必要时先替换动作或降幅度；派发时会再要求一次确认。</p>
      </div>
      <div class="row mt">
        <button class="btn btn-ghost" :disabled="!canDraft" @click="draft">① 创建草稿</button>
        <button v-if="editingPlanId" class="btn" :disabled="!canDraft" @click="saveEdit">保存修改（覆盖草稿）</button>
        <button v-else class="btn btn-ghost" :disabled="!planId" @click="version">② 保存为新版本</button>
        <button v-if="editingPlanId" class="btn btn-ghost" @click="cancelEdit">取消编辑</button>
        <button class="btn" :disabled="!planId || dispatched || !!editingPlanId" @click="dispatch">③ 派发日课</button>
        <button class="btn btn-ghost" :disabled="!relationId" @click="versions">刷新版本列表</button>
      </div>
      <p class="muted">{{ stepHint }}</p>
    </div>

    <div class="card" v-if="list.length">
      <p class="card-title">版本列表</p>
      <div v-for="p in list" :key="p.planId" class="ver-item" :class="{ 'ver-item-on': expandedId === String(p.planId) }">
        <div class="ver-head" @click="toggle(p.planId)">
          <span class="ver-no">v{{ p.versionNo }}</span>
          <span class="ver-meta">{{ p.totalWeeks }} 周 · 每周 {{ p.weeklyDays }} 天 · {{ p.splitPattern }}</span>
          <span class="tag" :class="p.status === 'DISPATCHED' ? 'tag-ok' : 'tag-off'">{{ label(PlanStatusLabel, p.status) }}</span>
          <span class="ver-caret">{{ expandedId === String(p.planId) ? '收起' : '查看周历 ▾' }}</span>
        </div>
        <div class="ver-sub-row">
          <span v-if="p.status !== 'DRAFT'" class="ver-lock">已派发 · 只读</span>
          <template v-else>
            <template v-if="deletingId === String(p.planId)">
              <span class="del-ask">确认删除这一版草稿？</span>
              <button class="btn btn-ghost btn-sm" @click.stop="removePlan(p)">确认删除</button>
              <button class="btn btn-ghost btn-sm" @click.stop="deletingId = ''">取消</button>
            </template>
            <template v-else>
              <button class="btn btn-ghost btn-sm" @click.stop="editPlan(p)">编辑</button>
              <button class="btn btn-ghost btn-sm" @click.stop="deletingId = String(p.planId)">删除</button>
            </template>
          </template>
        </div>

        <div v-if="expandedId === String(p.planId)" class="ver-body">
          <p v-if="detailLoading" class="muted">正在载入该版本内容…</p>
          <template v-else-if="detail && String(detail.planId) === String(p.planId)">
            <div class="ver-facts">
              <span>训练周期 <b>{{ detail.totalWeeks }}</b> 周</span>
              <span>已展开日课 <b>{{ detail.scheduleCount }}</b> 天</span>
              <span v-if="detail.startDate">开局日 <b>{{ detail.startDate }}</b></span>
              <span v-if="detail.startDate">末节日课 <b>{{ detail.endDate }}</b></span>
              <span>分化 <b>{{ detail.splitPattern }}</b></span>
            </div>

            <div v-if="detail.scheduleCount" class="detail-weeks">
              <button v-for="w in detail.weeks" :key="w.weekNo" type="button" class="wk-tab"
                :class="{ 'wk-tab-on': detailWeek === w.weekNo }" @click="detailWeek = w.weekNo">
                第 {{ w.weekNo }} 周
                <span class="wk-tab-dot">{{ w.trainingDays.length }} 练</span>
              </button>
            </div>

            <div v-if="detail.scheduleCount" class="cal">
              <div v-for="day in detailDays" :key="day.dayNo" class="cal-col" :class="{ 'cal-rest': day.rest }">
                <div class="cal-head">
                  <span class="cal-day">{{ WEEKDAYS[day.dayNo - 1] }}</span>
                  <span class="cal-tag">{{ day.rest ? '休息' : '训练' }}</span>
                </div>
                <p v-if="day.rest" class="cal-rest-txt">恢复 / 不排课</p>
                <template v-else>
                  <p class="cal-part">{{ partsOfDay(day) }}</p>
                  <ul class="cal-items">
                    <li v-for="(it, idx) in day.items" :key="idx">
                      <b>{{ it.exerciseName }}</b>
                      <span>{{ it.sets }}×{{ it.reps }} · {{ it.intensityPct }}% · {{ it.restSec }}s</span>
                    </li>
                  </ul>
                  <p v-if="!day.items.length" class="cal-rest-txt">未填动作</p>
                </template>
              </div>
            </div>
            <div v-else class="ver-empty">
              <p class="muted">这个版本是旧流程留下的空草稿（当时创建草稿时还没有写入动作明细），所以没有可展示的内容。</p>
              <button class="btn btn-ghost btn-sm" @click="fillVersion(p)">用当前周历为它生成内容版本</button>
            </div>

            <div class="row mt">
              <button class="btn btn-ghost btn-sm" @click="editPlan(p)">载入到编辑器</button>
              <button class="btn btn-ghost btn-sm" title="把这一版设为待派发版本，再点上方「③ 派发日课」"
                @click="setPending(p)">设为待派发</button>
              <select class="input day-copy" v-model="copyRelation" @change="copyPlan(p)">
                <option value="">复制给其他学员…</option>
                <option v-for="r in students.filter(x => x.relationId !== relationId)" :key="r.relationId" :value="r.relationId">
                  {{ studentLabel(r) }}
                </option>
              </select>
            </div>
          </template>
          <p v-else class="muted">该版本内容读取失败，请点「刷新版本列表」后重试。</p>
        </div>
      </div>
    </div>

    <div v-if="helpOpen" class="modal-mask" @click.self="helpOpen = false">
      <div class="modal help-modal">
        <div class="modal-head">
          <div>
            <p class="card-title">计划编制使用说明</p>
            <p class="muted">按需展开查看，关闭后不影响操作。</p>
          </div>
          <button class="btn btn-ghost btn-sm" @click="helpOpen = false">关闭</button>
        </div>

        <details class="help-sec" open>
          <summary>操作流程</summary>
          <ol class="help-list">
            <li>选择学员与周期（开始日期＝开局日，总周数 1–52）。</li>
            <li>在周历里点某一天，填写当天的训练动作；也可先点「套用模板」。</li>
            <li>点「① 创建草稿」保存；草稿随时可改、可删，版本号不变。</li>
            <li>确认无误后点「③ 派发日课」，学员端才会看到；派发后只读。</li>
          </ol>
        </details>

        <details class="help-sec">
          <summary>复制与渐进复制</summary>
          <ul class="help-list">
            <li>「复制到后续周」：后面几周原样照抄当前这一周。</li>
            <li>「渐进复制」：先按学员训练基础、频率与关节情况给出块长与减载建议，确认或改写参数后铺开。</li>
            <li>块内逐周递增强度；块末减载（组数下调、强度回落到块首以下）；下一块从块首重新起算。</li>
            <li>点周标签可对比各周摘要（训练天数与强度区间）。</li>
          </ul>
        </details>

        <details class="help-sec">
          <summary>模板、动作库与科学字段</summary>
          <ul class="help-list">
            <li>「套用模板」用常见分化快速填好当天动作（含热身/替代/停止条件建议），会覆盖当前动作，套用后仍可逐项修改；模板只是起点，需按学员实际情况审阅。</li>
            <li>「我的计划模板」把当前编辑器里的整份周历存为模板（教练本人可见），下次选好学员点「套用到当前学员」，会直接生成一份新草稿并载入编辑器，确认后再派发。</li>
            <li>动作名称以下拉选择为主：选中库里的动作会自动带出默认组数、次数、强度、组间歇及热身/替代/停止条件，并显示要点、易错与示范链接。</li>
            <li>库里没有的动作：在下拉里选「＋ 输入新动作」并填写名称与部位，保存草稿/新版本时会自动存入动作库（仅自己可见）；随后可在动作库补充要点与示范视频。</li>
          </ul>
        </details>

        <details class="help-sec">
          <summary>开局日、休息日与版本</summary>
          <ul class="help-list">
            <li>开局日之前的星期几在第 1 周自动锁定，不可排课，也不会生成日课。</li>
            <li>休息日不生成日课；需要训练时点「改为训练日」。</li>
            <li>草稿可「编辑」「删除」；已派发版本只读，要调整请重新创建草稿或「保存为新版本」。</li>
          </ul>
        </details>
      </div>
    </div>

    <div v-if="adviceOpen" class="modal-mask" @click.self="adviceOpen = false">
      <div class="modal">
        <div class="modal-head">
          <div>
            <p class="card-title">渐进复制 · 先看建议，你来定参数</p>
            <p class="muted">以第 {{ currentWeek.weekNo }} 周为块首，往后每 {{ cfg.blockWeeks }} 周一个块，块末减载。</p>
          </div>
          <button class="btn btn-ghost btn-sm" @click="adviceOpen = false">关闭</button>
        </div>

        <div v-if="loadInfo" class="load-box" :class="'load-' + loadInfo.risk.toLowerCase()">
          <div class="load-head">
            <b>近期负荷与恢复</b>
            <span class="load-pill">{{ loadInfo.risk === 'HIGH' ? '偏高 · 建议减载' : loadInfo.risk === 'LOW' ? '偏低 · 恢复良好可渐进' : loadInfo.risk === 'COLLECTING' ? '数据积累中 · 暂不判定' : '正常' }}</span>
            <span v-if="loadInfo.ratio != null" class="muted">负荷比 {{ loadInfo.ratio }}（近 7 天 ÷ 4 周周均）</span>
            <span class="muted">近 7 天疼痛上报 {{ loadInfo.painReports }} 次</span>
          </div>
          <p class="load-advice">{{ loadInfo.advice }}</p>
          <button v-if="loadInfo.risk === 'HIGH'" type="button" class="btn btn-ghost btn-sm" @click="adoptLoadSuggestion">
            {{ loadApplied ? '已采纳建议参数' : `按建议加大减载（强度降幅 ${loadInfo.suggestDeload.intensityDrop} 点 · 减载多减 ${loadInfo.suggestDeload.setCut} 组）` }}
          </button>
        </div>

        <p v-if="adviceLoading" class="muted">正在读取该学员的画像建议…</p>
        <template v-else>
          <p v-if="advice" class="muted">{{ advice.levelBasis }} · 训练水平 {{ advice.levelTag }}</p>
          <p v-else class="muted">没有取到该学员的画像建议（可能未授权画像或未填训练基础），下面是一组通用默认值，请按实际情况改。</p>

          <div class="advice-grid">
            <label class="advice-field"><span>块长（周）</span>
              <input class="input" v-model.number="cfg.blockWeeks" type="number" min="2" max="12" />
              <small>最后一周为减载周</small></label>
            <label class="advice-field"><span>每周强度递进（点）</span>
              <input class="input" v-model.number="cfg.weeklyStepPct" type="number" min="0.5" max="5" step="0.5" />
              <small>累积周每周加多少</small></label>
            <label class="advice-field"><span>减载强度降幅（点）</span>
              <input class="input" v-model.number="cfg.deloadIntensityDrop" type="number" min="0" max="20" step="1" />
              <small>相对块首向下落</small></label>
            <label class="advice-field"><span>减载减组数</span>
              <input class="input" v-model.number="cfg.deloadSetCut" type="number" min="0" max="3" step="1" />
              <small>每项不低于 2 组</small></label>
          </div>

          <p v-if="advice" class="advice-note">{{ advice.deloadNote }}</p>

          <div class="preview-line">
            <span class="preview-title">铺开预览</span>
            <span v-for="r in previewRows" :key="r.wn" class="preview-chip" :class="{ 'preview-deload': r.deload }">
              第 {{ r.wn }} 周 {{ r.delta >= 0 ? '+' : '−' }}{{ Math.abs(r.delta) }}{{ r.deload ? ' 减载' : '' }}
            </span>
          </div>

          <div v-if="advice && advice.reasons.length" class="advice-list">
            <p class="advice-h">为什么这样建议</p>
            <ul><li v-for="(r, i) in advice.reasons" :key="'r' + i">{{ r }}</li></ul>
          </div>
          <div v-if="advice && advice.cautions.length" class="advice-list">
            <p class="advice-h">需要注意</p>
            <ul class="caution"><li v-for="(c, i) in advice.cautions" :key="'c' + i">{{ c }}</li></ul>
          </div>

          <div class="row mt">
            <button class="btn" @click="applyProgressive">按这组参数铺开</button>
            <button class="btn btn-ghost" @click="adviceOpen = false">取消</button>
          </div>
        </template>
      </div>
    </div>

    <transition name="toast">
      <div v-if="err" class="toast toast-err"><span class="toast-icon">!</span><span>{{ err }}</span></div>
    </transition>
    <transition name="toast">
      <div v-if="ok" class="toast toast-ok"><span class="toast-icon">&#10003;</span><span>{{ ok }}</span></div>
    </transition>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, reactive, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { api13, api14, api15, apiPlanUpdate, apiPlanDelete, planCopy,
  planTemplates, savePlanTemplate, applyPlanTemplate, deletePlanTemplate, type PlanTemplateView } from '@/api/plan'
import { coachStudents, planDetail, planVersions } from '@/api/common'
import { apiPlanAdvice } from '@/api/profile'
import { coachTrainingLoad, type TrainingLoadView } from '@/api/review'
import { exerciseLibrary, exerciseCreate, type ExerciseView } from '@/api/exercise'
import type { PlanDayDTO, PlanDetailDTO, PlanVersionDTO, RelationView, PlanAdviceDTO } from '@/types/dto'
import { label, PlanStatusLabel, RelationStatus } from '@/types/enums'

interface ExerciseItem {
  exerciseName: string; muscleGroup: string; sets: number; reps: number
  intensityPct: number; restSec: number
  /** 科学执行字段（选填）+ 前端折叠态（_open 不提交）+ 动作库带出标记（不提交） */
  warmup?: string; substitute?: string; stopCondition?: string
  durationMin?: number; rpeTarget?: number; _open?: boolean; _libName?: string
  /** 下拉里选了「＋ 输入新动作」但名称还没填时的临时标记（不提交） */
  _custom?: boolean
}
interface DayPlanEdit { dayNo: number; rest: boolean; items: ExerciseItem[] }
interface WeekPlanEdit { weekNo: number; days: DayPlanEdit[] }
interface DayTemplate { key: string; label: string; note: string; items: Partial<ExerciseItem>[] }

/** 载入历史动作时补齐新字段，避免旧计划缺字段导致绑定异常。 */
function normItem(it: Partial<ExerciseItem>): ExerciseItem {
  return {
    exerciseName: it.exerciseName || '', muscleGroup: it.muscleGroup || '',
    sets: it.sets ?? 3, reps: it.reps ?? 10,
    intensityPct: it.intensityPct ?? 65, restSec: it.restSec ?? 90,
    warmup: it.warmup || '', substitute: it.substitute || '', stopCondition: it.stopCondition || '',
    durationMin: it.durationMin, rpeTarget: it.rpeTarget, _open: false,
  }
}

const WEEKDAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

/**
 * 训练日模板库：A 上肢推 / B 下肢 / C 上肢拉。
 * 每个动作自带热身、低暴露替代与停止条件建议——模板是起点，不构成个体处方，
 * 套用后需教练按学员水平、伤病与限制审阅调整。
 */
const COMMON_STOP = '尖锐痛、眩晕、异常气短或动作变形立即停止'
const dayTemplates: DayTemplate[] = [
  {
    key: 'A', label: 'A · 上肢推（胸/肩/三头）', note: '推类动作，注意肩关节活动度',
    items: [
      { exerciseName: '卧推', muscleGroup: '胸', sets: 4, reps: 8, intensityPct: 70, restSec: 90,
        warmup: '肩袖绕环 + 空杆 2 组', substitute: '哑铃卧推或俯卧撑', stopCondition: COMMON_STOP, rpeTarget: 7.5 },
      { exerciseName: '坐姿肩推', muscleGroup: '肩', sets: 3, reps: 10, intensityPct: 65, restSec: 90,
        warmup: '肩关节动态活动 1 组', substitute: '哑铃肩推', stopCondition: COMMON_STOP, rpeTarget: 7 },
      { exerciseName: '绳索下压', muscleGroup: '三头', sets: 3, reps: 12, intensityPct: 60, restSec: 60,
        substitute: '哑铃臂屈伸', stopCondition: COMMON_STOP },
    ],
  },
  {
    key: 'B', label: 'B · 下肢（腿/臀）', note: '大肌群，充分热身后再上重量',
    items: [
      { exerciseName: '深蹲', muscleGroup: '腿', sets: 4, reps: 8, intensityPct: 72, restSec: 120,
        warmup: '髋踝活动 + 空杆 2 组', substitute: '箱式深蹲或腿举', stopCondition: '膝/腰尖锐痛立即停止', rpeTarget: 8 },
      { exerciseName: '罗马尼亚硬拉', muscleGroup: '腿/臀', sets: 3, reps: 10, intensityPct: 68, restSec: 120,
        warmup: '腘绳肌动态拉伸 1 组', substitute: '臀桥', stopCondition: '腰部尖锐痛立即停止', rpeTarget: 7.5 },
      { exerciseName: '箭步蹲', muscleGroup: '腿', sets: 3, reps: 10, intensityPct: 60, restSec: 90,
        substitute: '台阶踏步', stopCondition: COMMON_STOP },
    ],
  },
  {
    key: 'C', label: 'C · 上肢拉（背/二头）', note: '拉类动作，注意肩胛控制',
    items: [
      { exerciseName: '高位下拉', muscleGroup: '背', sets: 4, reps: 10, intensityPct: 65, restSec: 90,
        warmup: '肩胛激活 + 轻阻力 1 组', substitute: '弹力带下拉', stopCondition: COMMON_STOP, rpeTarget: 7 },
      { exerciseName: '坐姿划船', muscleGroup: '背', sets: 3, reps: 10, intensityPct: 65, restSec: 90,
        substitute: '哑铃单臂划船', stopCondition: COMMON_STOP },
      { exerciseName: '哑铃弯举', muscleGroup: '二头', sets: 3, reps: 12, intensityPct: 60, restSec: 60,
        substitute: '弹力带弯举', stopCondition: COMMON_STOP },
    ],
  },
]
const templatePick = ref('')
function applyTemplate() {
  const t = dayTemplates.find(x => x.key === templatePick.value)
  templatePick.value = ''
  if (!t) return
  if (currentDay.value.items.length && !confirm('套用模板会覆盖这一周当天已填的动作，确定继续？')) return
  currentDay.value.items = t.items.map(it => normItem(it))
  done(`已套用「${t.label}」到本周${WEEKDAYS[activeDay.value - 1]}：${t.note}。可逐项修改，或展开看热身/替代/停止条件。`)
}

const students = ref<RelationView[]>([])
const selectedRelation = ref('')
const relationId = ref('')
const copyRelation = ref('')
function pad2(n: number) { return String(n).padStart(2, '0') }
function ymd(d: Date) { return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}` }
/** 开局日期：第 1 周该日期之前的星期几自动锁定不可选（不是让教练手动改成休息日）。 */
const startDate = ref(ymd(new Date()))
const loadedStartDate = ref('')
const minStartDate = computed(() => loadedStartDate.value || ymd(new Date()))
const startDayNo = computed(() => {
  const d = new Date(startDate.value + 'T00:00:00')
  const w = d.getDay()
  return w === 0 ? 7 : w
})
/** 只有第 1 周、且星期几位于开局日之前，才属于锁定不可选。 */
function isLocked(dayNo: number) { return activeWeek.value === 1 && dayNo < startDayNo.value }
function selectDay(dayNo: number) { if (!isLocked(dayNo)) activeDay.value = dayNo }
/** 当前周某天对应的真实日期（第 1 周按开局日所在自然周对齐），方便教练确认排期。 */
function dayDateLabel(dayNo: number) {
  const base = new Date(startDate.value + 'T00:00:00')
  const monday = new Date(base.getTime() - ((base.getDay() === 0 ? 7 : base.getDay()) - 1) * 86400000)
  const d = new Date(monday.getTime() + ((activeWeek.value - 1) * 7 + dayNo - 1) * 86400000)
  return `${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
}
/** 把开局日之前的星期几统一置为休息并清空动作，避免误把过去日期排进计划。 */
function applyStartLock(silent = true) {
  if (!weeks.value.length) return
  const first = startDayNo.value
  let changed = 0
  for (const d of weeks.value[0].days) {
    if (d.dayNo < first && (!d.rest || d.items.length)) {
      d.rest = true; d.items = []; changed++
    }
  }
  if (activeWeek.value === 1 && activeDay.value < first) activeDay.value = first
  if (!silent && changed) done(`已按开始日期 ${startDate.value} 锁定第 1 周 ${WEEKDAYS.slice(0, first - 1).join('、')}：不可排课`)
}
function onStartChange() {
  if (!startDate.value) { startDate.value = ymd(new Date()); return }
  applyStartLock(false)
}
const totalWeeks = ref(4)
const splitPattern = ref('胸背肩分化')
const planId = ref('')
const editingPlanId = ref('')
const editingVersionNo = ref(0)
const list = ref<PlanVersionDTO[]>([])
const dispatched = ref(false)
const activeWeek = ref(1)
const activeDay = ref(1)
const copyTarget = ref('')
const helpOpen = ref(false)
const deletingId = ref('')
const expandedId = ref('')
const detail = ref<PlanDetailDTO | null>(null)
const detailWeek = ref(1)
const detailLoading = ref(false)

/** 第 1 周默认安排：周一胸、周二背、周三肩、周四～周日休息。 */
function defaultDays(): DayPlanEdit[] {
  return [
    { dayNo: 1, rest: false, items: [
      { exerciseName: '卧推', muscleGroup: '胸', sets: 4, reps: 8, intensityPct: 70, restSec: 90 },
      { exerciseName: '上斜哑铃卧推', muscleGroup: '胸', sets: 3, reps: 10, intensityPct: 65, restSec: 90 },
      { exerciseName: '绳索夹胸', muscleGroup: '胸', sets: 3, reps: 12, intensityPct: 60, restSec: 60 },
    ] },
    { dayNo: 2, rest: false, items: [
      { exerciseName: '高位下拉', muscleGroup: '背', sets: 4, reps: 10, intensityPct: 65, restSec: 90 },
      { exerciseName: '坐姿划船', muscleGroup: '背', sets: 3, reps: 10, intensityPct: 65, restSec: 90 },
      { exerciseName: '硬拉', muscleGroup: '背', sets: 3, reps: 6, intensityPct: 75, restSec: 120 },
    ] },
    { dayNo: 3, rest: false, items: [
      { exerciseName: '坐姿肩推', muscleGroup: '肩', sets: 4, reps: 8, intensityPct: 65, restSec: 90 },
      { exerciseName: '哑铃侧平举', muscleGroup: '肩', sets: 3, reps: 12, intensityPct: 55, restSec: 60 },
    ] },
    { dayNo: 4, rest: true, items: [] },
    { dayNo: 5, rest: true, items: [] },
    { dayNo: 6, rest: true, items: [] },
    { dayNo: 7, rest: true, items: [] },
  ]
}
function cloneDays(src: DayPlanEdit[]): DayPlanEdit[] {
  return src.map(d => ({ dayNo: d.dayNo, rest: d.rest, items: d.items.map(it => ({ ...it })) }))
}
function buildWeeks(n: number): WeekPlanEdit[] {
  const out: WeekPlanEdit[] = []
  const base = defaultDays()
  for (let i = 1; i <= n; i++) out.push({ weekNo: i, days: cloneDays(base) })
  return out
}
const weeks = ref<WeekPlanEdit[]>(buildWeeks(4))
applyStartLock()

const currentWeek = computed(() => weeks.value.find(w => w.weekNo === activeWeek.value) || weeks.value[0])
const currentDay = computed(() => currentWeek.value.days.find(d => d.dayNo === activeDay.value) || currentWeek.value.days[0])
const totalScheduleDays = computed(() =>
  weeks.value.reduce((n, w) => n + w.days.filter(d => !d.rest).length, 0))
const canDraft = computed(() => !!relationId.value && totalScheduleDays.value > 0)
const detailDays = computed<PlanDayDTO[]>(() => {
  const d = detail.value
  if (!d) return []
  const w = d.weeks?.find(x => x.weekNo === detailWeek.value)
  return w ? w.days : d.days
})

const currentRelationLabel = computed(() => {
  const r = students.value.find(x => x.relationId === relationId.value)
  if (!r) return relationId.value ? '未在服务中列表中，请重新选择' : '未选择'
  return `${studentLabel(r)} · ${label(RelationStatus, r.relationStatus)}`
})
/** 脱敏手机号（如 138****5678）取后 4 位尾号；未绑定实体号时为空。 */
function phoneTail(r: RelationView): string {
  const digits = (r.studentPhoneMasked || '').replace(/\D/g, '')
  return digits.length >= 4 ? digits.slice(-4) : ''
}
/** 「学员5678 / 学员 5678」这类占位式昵称视为无姓名；其余为真姓名。 */
function studentBase(r: RelationView): string {
  const raw = (r.studentName || '').trim()
  return raw && !/^学员\s*\d+$/.test(raw) ? raw : '学员'
}
/** 下拉框：有姓名=姓名+手机尾号，无姓名=学员+手机尾号；同名同尾号才加序号消歧。 */
function studentLabel(r: RelationView) {
  const base = studentBase(r)
  const tail = phoneTail(r)
  const label = tail ? `${base} ${tail}` : base
  const same = students.value.filter(x => studentBase(x) === base && phoneTail(x) === tail)
  if (same.length < 2) return label
  return `${label}（${same.findIndex(x => x.relationId === r.relationId) + 1}）`
}
const stepHint = computed(() => {
  if (!relationId.value) return '先在上方选一名服务中的学员'
  if (!totalScheduleDays.value) return '周历里至少要留 1 个训练日，否则这份计划没有任何日课'
  if (editingPlanId.value) return '改完点「保存修改（覆盖草稿）」，版本号不变；也可以「取消编辑」放弃改动'
  if (!planId.value) return '下一步：点「① 创建草稿」，把周历安排和动作一起存进去'
  if (!dispatched.value) return '下一步：点「③ 派发日课」，学员端才会看到；要留历史就点「② 保存为新版本」'
  return '已派发，学员端「今日任务／日课表」可见；要调整请重新创建草稿'
})

watch(totalWeeks, (n, o) => {
  if (n === o) return
  resizeWeeks(n)
})
function resizeWeeks(n: number) {
  const target = Math.max(1, Math.min(52, Math.floor(n || 1)))
  while (weeks.value.length < target) {
    const last = weeks.value[weeks.value.length - 1]
    weeks.value.push({ weekNo: weeks.value.length + 1, days: cloneDays(last ? last.days : defaultDays()) })
  }
  if (weeks.value.length > target) weeks.value = weeks.value.slice(0, target)
  if (activeWeek.value > target) activeWeek.value = target
}

function trainingDaysOf(w: WeekPlanEdit) { return w.days.filter(d => !d.rest) }
/** 周标签摘要：几天训练 + 强度区间，这样复制/渐进复制后能立刻看出差别。 */
function weekSummary(w: WeekPlanEdit) {
  const days = trainingDaysOf(w)
  if (!days.length) return '全休息'
  const pcts = days.flatMap(d => d.items.map(i => i.intensityPct)).filter(v => typeof v === 'number')
  if (!pcts.length) return days.length + ' 练'
  const lo = Math.min(...pcts)
  const hi = Math.max(...pcts)
  return `${days.length} 练 · ${lo}${lo === hi ? '' : '–' + hi}%`
}
function partsOf(d: DayPlanEdit) {
  const set = new Set(d.items.map(i => i.muscleGroup).filter(Boolean))
  return set.size ? Array.from(set).join(' / ') : '未填部位'
}
function partsOfDay(day: PlanDayDTO) {
  const set = new Set(day.items.map(i => i.muscleGroup).filter(Boolean))
  return set.size ? Array.from(set).join(' / ') : '待填'
}
function toggleRest() {
  if (isLocked(activeDay.value)) { fail(new Error('第 1 周开始日之前的星期几不可排课，请调整开始日期')); return }
  const d = currentDay.value
  d.rest = !d.rest
  if (d.rest) d.items = []
  else if (!d.items.length) addItem()
}
function addItem() {
  if (isLocked(activeDay.value)) return
  currentDay.value.items.push(normItem({}))
}

/** 动作字典：内置动作 + 当前教练自建动作；按名称索引方便输入时带出默认参数。 */
const exLib = ref<ExerciseView[]>([])
const exLibByName = computed(() => new Map(exLib.value.map(e => [e.name, e])))
async function loadLib() {
  try { exLib.value = await exerciseLibrary() } catch { exLib.value = [] }
}
/** 动作名称与动作库匹配时，把默认组数/次数/强度/组间歇与热身、替代、停止条件、RPE 带出来。 */
function applyLib(it: ExerciseItem) {
  const name = (it.exerciseName || '').trim()
  if (!name) return
  const e = exLibByName.value.get(name)
  if (!e || it._libName === name) return
  it.exerciseName = name
  it.muscleGroup = e.muscleGroup
  it.sets = e.defaultSets
  it.reps = e.defaultReps
  it.intensityPct = e.defaultIntensityPct
  it.restSec = e.defaultRestSec
  if (e.warmup) it.warmup = e.warmup
  if (e.substitute) it.substitute = e.substitute
  if (e.stopCondition) it.stopCondition = e.stopCondition
  if (e.defaultRpe !== null && e.defaultRpe !== undefined) it.rpeTarget = Number(e.defaultRpe)
  it._libName = name
  it._open = true
  done(`已从动作库带出「${e.name}」的默认参数：${e.defaultSets}×${e.defaultReps} · ${e.defaultIntensityPct}% · 组休 ${e.defaultRestSec}s，请按学员实际再调`)
}
/** 名称是否已在动作库（内置 + 本人自建）。 */
function inLib(name: string) { return !!exLibByName.value.get((name || '').trim()) }
/** 下拉当前值：库里的名称 → 该名称；非空且不在库 → __custom__；空 → ''。 */
function pickOf(it: ExerciseItem): string {
  const n = (it.exerciseName || '').trim()
  if (n && inLib(n)) return n
  if (it._custom || n) return '__custom__'
  return ''
}
function isCustomName(it: ExerciseItem) { return pickOf(it) === '__custom__' }
/** 以下拉选择为主：选中库里动作 → 带出默认参数；选「输入新动作」→ 显示名称输入框。 */
function onPick(it: ExerciseItem, ev: Event) {
  const v = (ev.target as HTMLSelectElement).value
  if (v === '__custom__') {
    it._custom = true
    if (inLib(it.exerciseName)) { it.exerciseName = ''; it._libName = undefined }
    return
  }
  it._custom = false
  if (!v) { it.exerciseName = ''; it._libName = undefined; return }
  it.exerciseName = v
  it._libName = undefined
  applyLib(it)
}
function onCustomName(it: ExerciseItem) {
  const n = (it.exerciseName || '').trim()
  it.exerciseName = n
  if (!n) { it._custom = false; return }
  if (inLib(n)) applyLib(it)
}

/**
 * 新动作自动入库：保存草稿 / 保存修改 / 保存新版本前，把周历里「有名称但不在动作库」的动作
 * 创建为教练自建动作（source=COACH，仅自己可见），保证每条计划动作都能查到教学与默认参数。
 * 返回给用户看的补充提示（空串表示全部成功或没有新动作）。
 */
async function autoSaveNewExercises(): Promise<string> {
  const targets = new Map<string, ExerciseItem>()
  for (const w of weeks.value) {
    for (const d of w.days) {
      for (const it of d.items) {
        const n = (it.exerciseName || '').trim()
        if (!n || inLib(n) || targets.has(n)) continue
        targets.set(n, it)
      }
    }
  }
  if (!targets.size) return ''
  let created = 0
  const skipped: string[] = []
  for (const [n, it] of targets) {
    const group = (it.muscleGroup || '').trim()
    if (!group) { skipped.push(n); continue }
    try {
      const v = await exerciseCreate({
        name: n, muscleGroup: group, sets: it.sets, reps: it.reps,
        intensityPct: it.intensityPct, restSec: it.restSec,
        rpe: typeof it.rpeTarget === 'number' ? it.rpeTarget : null,
        warmup: it.warmup || null, substitute: it.substitute || null, stopCondition: it.stopCondition || null,
      })
      created++
      it._libName = v.name
      it._custom = false
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e)
      if (/已有同名动作/.test(msg)) continue // 服务端已有（可能本地动作库未刷新），不阻断保存
      skipped.push(n)
    }
  }
  if (created) await loadLib()
  const parts: string[] = []
  if (created) parts.push(`已自动将 ${created} 个新动作存入动作库（仅自己可见）`)
  if (skipped.length) parts.push(`有 ${skipped.length} 个新动作未能自动入库（${skipped.join('、')}）：请把「部位」填为 胸/背/腿/肩/臂/核心 且参数在有效范围内后重试`)
  return parts.join('；')
}

/** 替代动作文案可能写成「箱式深蹲或腿举」，取第一个作为替换后的动作名称。 */
function firstSubstitute(raw?: string): string {
  const s = (raw || '').trim()
  if (!s) return ''
  return s.split(/[或/、,，;；]/)[0].trim()
}
/** 来自训练后反馈的「替换该动作」：标出对应动作卡片。 */
function isReplaceTarget(it: ExerciseItem): boolean {
  return !!fbReplaceName.value && (it.exerciseName || '').trim() === fbReplaceName.value
}
function replaceWithSubstitute(it: ExerciseItem) {
  const name = firstSubstitute(it.substitute)
  if (!name) return
  const old = it.exerciseName
  // 只换动作名称，保留教练为这位学员设定的组数/次数/强度/组间歇
  it.exerciseName = name
  it._libName = undefined
  it._custom = !inLib(name)
  done(`已把「${old}」替换为替代动作「${name}」；组数/强度等参数保持不变，改完点「② 保存为新版本」再派发`)
}
function copyDay() {
  const to = Number(copyTarget.value)
  copyTarget.value = ''
  if (!to) return
  const target = currentWeek.value.days.find(d => d.dayNo === to)
  if (!target) return
  target.rest = false
  target.items = currentDay.value.items.map(x => ({ ...x }))
  done(`已把第 ${activeWeek.value} 周${WEEKDAYS[activeDay.value - 1]}的安排复制到${WEEKDAYS[to - 1]}`)
}
/** 把当前周原样复制到后续所有周（不做任何强度变化）。 */
function copyToLater(progressive = false) {
  if (progressive) { openProgressive(); return }
  const src = currentWeek.value
  const from = src.weekNo
  let n = 0
  let changed = 0
  for (const w of weeks.value) {
    if (w.weekNo <= from) continue
    const oldSig = JSON.stringify(w.days)
    w.days = cloneDays(src.days)
    if (JSON.stringify(w.days) !== oldSig) changed++
    n++
  }
  if (!n) { done('这已经是最后一周，后面没有可复制的周'); return }
  activeWeek.value = from
  done(changed
    ? `已把第 ${from} 周铺到后面 ${n} 周（${changed} 周有变化）`
    : `第 ${from + 1}～${from + n} 周原本就和第 ${from} 周一样，内容没有变化`)
}

/** 渐进复制的参数：默认取系统建议，教练可逐项改写后再铺开。 */
const cfg = reactive({ blockWeeks: 4, weeklyStepPct: 2, deloadIntensityDrop: 5, deloadSetCut: 1 })
const BLOCK_GAIN = 2.5
const adviceOpen = ref(false)
const advice = ref<PlanAdviceDTO | null>(null)
const adviceLoading = ref(false)
const loadInfo = ref<TrainingLoadView | null>(null)
const loadApplied = ref(false)

/** 动作库里的教学信息（要点/常见错误/示范链接）；库里没有则返回 null，不编造。 */
function libTipsOf(name: string) {
  const e = exLibByName.value.get((name || '').trim())
  if (!e) return null
  if (!e.keyPoints && !e.commonMistakes && !e.demoUrl) return null
  return e
}

function adoptLoadSuggestion() {
  if (!loadInfo.value) return
  cfg.deloadIntensityDrop = loadInfo.value.suggestDeload.intensityDrop
  cfg.deloadSetCut = loadInfo.value.suggestDeload.setCut
  loadApplied.value = true
  done('已按近期负荷建议调整减载参数，可继续改写或直接铺开')
}

async function openProgressive() {
  adviceOpen.value = true
  adviceLoading.value = true
  advice.value = null
  loadInfo.value = null
  loadApplied.value = false
  const rel = students.value.find(r => r.relationId === relationId.value)
  const loadTask = rel
    ? coachTrainingLoad(rel.relationId).then(v => { loadInfo.value = v }).catch(() => { loadInfo.value = null })
    : Promise.resolve()
  try {
    if (!rel) throw new Error('未选择学员')
    const a = await apiPlanAdvice(rel.studentId)
    advice.value = a
    cfg.blockWeeks = a.blockWeeks
    cfg.weeklyStepPct = Number(a.weeklyStepPct)
    cfg.deloadIntensityDrop = Number(a.deloadIntensityDrop)
    cfg.deloadSetCut = a.deloadSetCut
  } catch {
    advice.value = null
    cfg.blockWeeks = 4; cfg.weeklyStepPct = 2; cfg.deloadIntensityDrop = 5; cfg.deloadSetCut = 1
  } finally { await loadTask; adviceLoading.value = false }
}

/** 铺开预览：只算强度相对块首的偏移，方便教练确认节奏再落地。 */
const previewRows = computed(() => {
  const from = currentWeek.value.weekNo
  const L = Math.max(2, Math.round(cfg.blockWeeks || 4))
  const n = Math.min(totalWeeks.value - from, 8)
  const rows: { wn: number; deload: boolean; delta: number }[] = []
  for (let k = 1; k <= n; k++) {
    const b = Math.floor(k / L)
    const j = k % L
    const deload = j === L - 1
    const base = BLOCK_GAIN * b
    const delta = deload ? base - (cfg.deloadIntensityDrop || 0) : base + (cfg.weeklyStepPct || 0) * j
    rows.push({ wn: from + k, deload, delta: Math.round(delta * 10) / 10 })
  }
  return rows
})

function applyProgressive() {
  adviceOpen.value = false
  const src = currentWeek.value
  const from = src.weekNo
  const L = Math.max(2, Math.round(cfg.blockWeeks || 4))
  const step = Number(cfg.weeklyStepPct) || 0
  const drop = Number(cfg.deloadIntensityDrop) || 0
  const cut = Math.max(0, Math.round(Number(cfg.deloadSetCut) || 0))
  let n = 0
  let changed = 0
  for (const w of weeks.value) {
    if (w.weekNo <= from) continue
    const oldSig = JSON.stringify(w.days)
    const k = w.weekNo - from
    const b = Math.floor(k / L)
    const j = k % L
    const deload = j === L - 1
    const blockStart = BLOCK_GAIN * b
    w.days = cloneDays(src.days).map(d => ({
      ...d,
      items: d.items.map(it => {
        const bias = deload ? blockStart - drop : blockStart + step * j
        const pct = Math.max(30, Math.min(100, Math.round(it.intensityPct + bias)))
        const sets = deload ? Math.max(2, it.sets - cut) : it.sets
        return { ...it, intensityPct: pct, sets }
      }),
    }))
    if (JSON.stringify(w.days) !== oldSig) changed++
    n++
  }
  activeWeek.value = from
  if (!n) { done('这已经是最后一周，后面没有可复制的周'); return }
  done(`已按「${L} 周一块 · 每周 +${step} 点 · 块末减载（组数 −${cut}、强度 −${drop}）」把第 ${from} 周铺到后面 ${n} 周`)
  if (!changed) done(`参数已应用，但后面 ${n} 周原本就是同样的数值，可点周标签确认`)
}
function onSelect() {
  relationId.value = selectedRelation.value
  planId.value = ''
  editingPlanId.value = ''
  dispatched.value = false
  expandedId.value = ''
  detail.value = null
  jointWarnings.value = []
  return versions()
}
function setPending(p: PlanVersionDTO) {
  planId.value = String(p.planId)
  editingPlanId.value = ''
  dispatched.value = false
  done(`已把 v${p.versionNo} 设为待派发版本，点上方「③ 派发日课」生效`)
}
function payloadWeeks() {
  // 前端编辑态字段 → 后端契约字段：durationMin(分钟) → expectedDurationSec(秒)；_open 不提交
  const pack = (it: ExerciseItem, dayNo: number) => {
    const out: Record<string, unknown> = {
      exerciseName: it.exerciseName, muscleGroup: it.muscleGroup, sets: it.sets, reps: it.reps,
      intensityPct: it.intensityPct, restSec: it.restSec, dayNo,
    }
    if (it.warmup) out.warmup = it.warmup
    if (it.substitute) out.substitute = it.substitute
    if (it.stopCondition) out.stopCondition = it.stopCondition
    if (typeof it.durationMin === 'number' && it.durationMin > 0) out.expectedDurationSec = Math.round(it.durationMin * 60)
    if (typeof it.rpeTarget === 'number') out.rpeTarget = it.rpeTarget
    return out
  }
  return weeks.value.map(w => ({
    weekNo: w.weekNo,
    trainingDays: w.days.filter(d => !d.rest).map(d => d.dayNo),
    items: w.days.filter(d => !d.rest).flatMap(d => d.items.map(it => pack(it, d.dayNo))),
  }))
}
async function openDetail(id: string) {
  expandedId.value = id
  detailWeek.value = 1
  detail.value = null
  detailLoading.value = true
  try { detail.value = await planDetail(id) } catch (e) { fail(e) } finally { detailLoading.value = false }
}
async function toggle(id: string) {
  const key = String(id)
  if (expandedId.value === key) { expandedId.value = ''; return }
  await openDetail(key)
}
/** 编辑草稿：载入到编辑器并进入覆盖模式（保存时原地更新，版本号不变）。 */
async function editPlan(p: PlanVersionDTO) {
  if (p.status !== 'DRAFT') { fail('已派发的版本只读，请创建新版本'); return }
  const d = detail.value && String(detail.value.planId) === String(p.planId)
    ? detail.value : await planDetail(String(p.planId))
  detail.value = d
  planId.value = String(p.planId)
  editingPlanId.value = String(p.planId)
  editingVersionNo.value = p.versionNo
  totalWeeks.value = p.totalWeeks
  splitPattern.value = p.splitPattern
  const sd = (d && d.startDate) || p.startDate
  if (sd) { startDate.value = sd.slice(0, 10); loadedStartDate.value = startDate.value }
  dispatched.value = false
  if (d && d.weeks?.length) {
    weeks.value = d.weeks.map(w => ({
      weekNo: w.weekNo,
      days: w.days.map(day => ({
        dayNo: day.dayNo,
        rest: !!day.rest,
        items: day.items.map(it => normItem({
          exerciseName: it.exerciseName, muscleGroup: it.muscleGroup, sets: it.sets,
          reps: it.reps, intensityPct: it.intensityPct, restSec: it.restSec,
          warmup: it.warmup, substitute: it.substitute, stopCondition: it.stopCondition,
          durationMin: it.expectedDurationSec ? Math.round(it.expectedDurationSec / 60) : undefined,
          rpeTarget: it.rpeTarget != null ? Number(it.rpeTarget) : undefined,
        })),
      })),
    }))
  } else {
    weeks.value = buildWeeks(totalWeeks.value)
  }
  activeWeek.value = 1
  const first = weeks.value[0].days.find(x => !x.rest && x.dayNo >= startDayNo.value)
  activeDay.value = first ? first.dayNo : startDayNo.value
  applyStartLock(true)
  done(`已载入 v${p.versionNo} 到编辑器，改完点「保存修改（覆盖草稿）」`)
}
function cancelEdit() {
  editingPlanId.value = ''
  editingVersionNo.value = 0
  done('已退出编辑模式，改动未保存')
}
async function saveEdit() {
  try {
    const libMsg = await autoSaveNewExercises()
    const r = await apiPlanUpdate(editingPlanId.value, {
      totalWeeks: totalWeeks.value, splitPattern: splitPattern.value,
      startDate: startDate.value, weeks: payloadWeeks(),
    })
    editingVersionNo.value = r.versionNo ?? editingVersionNo.value
    dispatched.value = false
    captureWarnings(r)
    done('草稿 v' + editingVersionNo.value + ' 已更新，含 ' + r.scheduleCount + ' 天日课'
      + (libMsg ? '；' + libMsg : '') + warnSuffix())
    await versions()
    await openDetail(String(r.planId || editingPlanId.value))
  } catch (e) { fail(e) }
}
async function removePlan(p: PlanVersionDTO) {
  try {
    await apiPlanDelete(String(p.planId))
    deletingId.value = ''
    if (String(p.planId) === planId.value) { planId.value = ''; editingPlanId.value = '' }
    if (expandedId.value === String(p.planId)) expandedId.value = ''
    done(`已删除草稿 v${p.versionNo}`)
    await versions()
  } catch (e) { fail(e) }
}
async function draft() {
  try {
    const libMsg = await autoSaveNewExercises()
    const r = await api13({ relationId: relationId.value, totalWeeks: totalWeeks.value,
      weeklyDays: totalScheduleDays.value, splitPattern: splitPattern.value,
      startDate: startDate.value, weeks: payloadWeeks() })
    planId.value = String(r.planId || '')
    editingPlanId.value = ''
    loadedStartDate.value = startDate.value
    dispatched.value = false
    captureWarnings(r)
    done('草稿 v' + r.versionNo + ' 已创建（' + startDate.value + ' 开始），含 ' + (r.scheduleCount ?? 0) + ' 天日课（学员暂不可见）；确认无误后点「③ 派发日课」'
      + (libMsg ? '；' + libMsg : '') + warnSuffix())
    await versions()
    if (planId.value) await openDetail(planId.value)
  } catch (e) { fail(e) }
}
async function version() {
  try {
    const libMsg = await autoSaveNewExercises()
    const r = await api14(planId.value, {
      totalWeeks: totalWeeks.value, weeklyDays: totalScheduleDays.value, splitPattern: splitPattern.value,
      startDate: startDate.value, weeks: payloadWeeks() })
    planId.value = String(r.planId || planId.value)
    dispatched.value = false
    captureWarnings(r)
    done('新版本 v' + r.versionNo + ' 已保存，含 ' + r.scheduleCount + ' 天日课；下一步点「③ 派发日课」'
      + (libMsg ? '；' + libMsg : '') + warnSuffix())
    await versions()
    if (planId.value) await openDetail(planId.value)
  } catch (e) { fail(e) }
}
/** 旧版空草稿：用编辑器当前周历为它生成一个有内容的版本。 */
async function fillVersion(p: PlanVersionDTO) {
  planId.value = String(p.planId)
  await version()
}
async function dispatch() {
  // 软拦截：有严重关节标记相关动作时要教练显式二次确认，系统不自动改计划
  if (jointWarnings.value.length
    && !confirm('这份计划含学员关节禁忌相关的动作：\n\n' + jointWarnings.value.join('\n')
      + '\n\n请确认已按画像调整幅度或替换动作，且判断可以派发。仍要派发吗？')) return
  try {
    const r = await api15(planId.value)
    dispatched.value = r.status === 'DISPATCHED'
    const n = captureWarnings(r)
    done('派发完成：日课 ' + r.scheduleCount + ' 天已生效；学员端「今日任务／日课表」现在可见'
      + (n ? `；另有 ${n} 条关节禁忌提示，请在跟进时留意` : ''))
    await versions()
  } catch (e) { fail(e) }
}
async function copyPlan(p: PlanVersionDTO) {
  const target = copyRelation.value
  copyRelation.value = ''
  if (!target) return
  const t = students.value.find(x => x.relationId === target)
  try {
    const r = await planCopy(String(p.planId), target)
    done(`已把 v${p.versionNo} 复制给 ${t ? studentLabel(t) : '所选学员'}，生成草稿 v${r.versionNo}（${(r as any).startDate || '今天'} 开始，${r.scheduleCount ?? 0} 天日课），可切换到该学员查看`)
  } catch (e) { fail(e) }
}
async function versions() {
  if (!relationId.value) { list.value = []; return }
  try { list.value = await planVersions(relationId.value) } catch (e) { fail(e) }
}
async function loadStudents() {
  try { students.value = await coachStudents() } catch (e) { fail(e) }
}

/* ---------- 计划模板库（#5）：保存常用周计划为模板，一键套用到学员 ---------- */
const tplList = ref<PlanTemplateView[]>([])
const tplName = ref('')
const tplNote = ref('')
const tplSaving = ref(false)
const tplApplying = ref('')
const tplDeleting = ref('')
const tplErr = ref('')

async function loadTemplates() {
  tplErr.value = ''
  try { tplList.value = await planTemplates() } catch (e) { tplList.value = []; tplErr.value = e instanceof Error ? e.message : String(e) }
}
async function saveTpl() {
  const name = tplName.value.trim()
  if (!name) return
  tplSaving.value = true
  tplErr.value = ''
  try {
    const w0 = weeks.value[0]
    const weeklyDays = w0 ? trainingDaysOf(w0).length : 0
    const t = await savePlanTemplate({
      name,
      note: tplNote.value.trim() || undefined,
      totalWeeks: totalWeeks.value,
      weeklyDays: weeklyDays || 3,
      splitPattern: splitPattern.value || undefined,
      weeks: payloadWeeks(),
    })
    tplName.value = ''
    tplNote.value = ''
    done(`模板「${t.name}」已保存（${t.totalWeeks} 周 · 每周 ${t.weeklyDays} 天 · ${t.splitPattern}），可在下方套用到学员`)
    await loadTemplates()
  } catch (e) { fail(e) } finally { tplSaving.value = false }
}
/** 把某个已落库的计划版本载入编辑器（不进入覆盖编辑态，保存时走「② 保存为新版本」）。 */
async function loadPlanToEditor(id: string) {
  const d = await planDetail(id)
  detail.value = d
  totalWeeks.value = d.totalWeeks
  splitPattern.value = d.splitPattern
  if (d.startDate) { startDate.value = d.startDate.slice(0, 10); loadedStartDate.value = startDate.value }
  if (d.weeks?.length) {
    weeks.value = d.weeks.map(w => ({
      weekNo: w.weekNo,
      days: w.days.map(day => ({
        dayNo: day.dayNo,
        rest: !!day.rest,
        items: day.items.map(it => normItem({
          exerciseName: it.exerciseName, muscleGroup: it.muscleGroup, sets: it.sets,
          reps: it.reps, intensityPct: it.intensityPct, restSec: it.restSec,
          warmup: it.warmup, substitute: it.substitute, stopCondition: it.stopCondition,
          durationMin: it.expectedDurationSec ? Math.round(it.expectedDurationSec / 60) : undefined,
          rpeTarget: it.rpeTarget != null ? Number(it.rpeTarget) : undefined,
        })),
      })),
    }))
  }
  planId.value = id
  editingPlanId.value = ''
  editingVersionNo.value = 0
  dispatched.value = false
  activeWeek.value = 1
  const first = weeks.value[0]?.days.find(x => !x.rest && x.dayNo >= startDayNo.value)
  activeDay.value = first ? first.dayNo : startDayNo.value
  applyStartLock(true)
}
async function applyTpl(t: PlanTemplateView) {
  if (!relationId.value) { fail(new Error('请先在第 1 步选择接收学员')); return }
  const target = currentRelationLabel.value
  if (!confirm(`将把模板「${t.name}」套用到 ${target}，生成一份新的计划草稿（${t.totalWeeks} 周，自动按周展开）并载入编辑器。继续？`)) return
  tplApplying.value = t.templateId
  try {
    const r = await applyPlanTemplate(t.templateId, relationId.value)
    await versions()
    if (r.planId) await loadPlanToEditor(String(r.planId))
    done(`已套用模板「${t.name}」：为 ${target} 生成草稿 v${r.versionNo}（含 ${r.scheduleCount} 天日课），已载入编辑器；确认后点「③ 派发日课」`)
  } catch (e) { fail(e) } finally { tplApplying.value = '' }
}
async function removeTpl(t: PlanTemplateView) {
  try {
    await deletePlanTemplate(t.templateId)
    tplDeleting.value = ''
    done(`模板「${t.name}」已删除`)
    await loadTemplates()
  } catch (e) { fail(e) }
}

/** 从训练后反馈跳转而来时的上下文参数。 */
const route = useRoute()
const fromFeedback = ref(false)
const fbReplaceName = ref('')

/** 把最新版本计划载入编辑器（不改版本号，保存时走「② 保存为新版本」）。 */
async function primeFromLatestPlan() {
  try {
    await versions()
    const latest = [...list.value].sort((a, b) => b.versionNo - a.versionNo)[0]
    if (!latest) return
    const d = await planDetail(String(latest.planId))
    detail.value = d
    totalWeeks.value = latest.totalWeeks
    splitPattern.value = latest.splitPattern
    const sd = (d && d.startDate) || latest.startDate
    if (sd) { startDate.value = sd.slice(0, 10); loadedStartDate.value = startDate.value }
    dispatched.value = latest.status === 'DISPATCHED'
    if (d && d.weeks?.length) {
      weeks.value = d.weeks.map(w => ({
        weekNo: w.weekNo,
        days: w.days.map(day => ({
          dayNo: day.dayNo,
          rest: !!day.rest,
          items: day.items.map(it => normItem({
            exerciseName: it.exerciseName, muscleGroup: it.muscleGroup, sets: it.sets,
            reps: it.reps, intensityPct: it.intensityPct, restSec: it.restSec,
            warmup: it.warmup, substitute: it.substitute, stopCondition: it.stopCondition,
            durationMin: it.expectedDurationSec ? Math.round(it.expectedDurationSec / 60) : undefined,
            rpeTarget: it.rpeTarget != null ? Number(it.rpeTarget) : undefined,
          })),
        })),
      }))
    }
    planId.value = String(latest.planId)
    editingPlanId.value = ''
    activeWeek.value = 1
    const first = weeks.value[0]?.days.find(x => !x.rest && x.dayNo >= startDayNo.value)
    activeDay.value = first ? first.dayNo : startDayNo.value
    applyStartLock(true)
  } catch (e) { fail(e) }
}

/**
 * 应用反馈快捷入口带来的 query：
 * - relationId：自动选中该学员并载入版本列表；
 * - replace=<动作名>：载入最新版本并把该动作标出，可一键用替代动作替换；
 * - load=1：打开渐进复制并预填减载参数（风险偏高或近期有疼痛上报时直接采纳建议）。
 */
async function applyFeedbackQuery() {
  const q = route.query
  const qr = typeof q.relationId === 'string' ? q.relationId : ''
  if (q.from === 'feedback') fromFeedback.value = true
  if (!qr) return
  const target = students.value.find(r => r.relationId === qr)
  if (!target) {
    fail(new Error('链接里的学员不在你的服务中列表（可能关系已结束或未授权），请手动重新选择学员'))
    return
  }
  selectedRelation.value = qr
  await onSelect()
  if (typeof q.replace === 'string' && q.replace.trim()) {
    fbReplaceName.value = q.replace.trim()
    await primeFromLatestPlan()
    ok.value = ''
  }
  if (q.load === '1') {
    await openProgressive()
    if (loadInfo.value && (loadInfo.value.risk === 'HIGH' || loadInfo.value.painReports > 0)) adoptLoadSuggestion()
  }
}

onMounted(async () => {
  await loadStudents()
  await loadLib()
  await loadTemplates()
  await applyFeedbackQuery()
})
const err = ref('')
const ok = ref('')
/** 后端排课时按学员画像的严重关节标记给出的软拦截提示，派发前需二次确认。 */
const jointWarnings = ref<string[]>([])
function captureWarnings(r: unknown): number {
  const raw = (r as { jointWarnings?: unknown } | null)?.jointWarnings
  jointWarnings.value = Array.isArray(raw)
    ? raw.filter((w): w is string => typeof w === 'string' && !!w.trim()).map(w => w.trim())
    : []
  return jointWarnings.value.length
}
function warnSuffix(): string {
  return jointWarnings.value.length ? `；另有 ${jointWarnings.value.length} 条关节禁忌提示（见上方警示条）` : ''
}
let toastTimer: number | undefined
/** 结果用右下角浮层提示并自动消失，避免在长页面里看不见操作反馈。 */
function fail(e: unknown) {
  err.value = e instanceof Error ? e.message : String(e)
  ok.value = ''
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { err.value = '' }, 6000)
}
function done(msg: string) {
  ok.value = msg
  err.value = ''
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { ok.value = '' }, 5000)
}
</script>

<style scoped>
/* 周标签 */
.week-tabs { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin: 10px 0 6px; }
.week-tabs-gap { flex: 1; }
.wk-tab { display: inline-flex; align-items: center; gap: 6px; padding: 6px 12px; border-radius: 999px;
  border: 1px solid var(--fit-border); background: var(--fit-surface); color: var(--fit-ink-soft);
  font-size: 13px; font-weight: 600; cursor: pointer; font-family: inherit; }
.wk-tab:hover { border-color: #FFD2BF; }
.wk-tab-on { background: var(--fit-primary-soft); border-color: var(--fit-primary); color: var(--fit-primary-dark); }
.wk-tab-dot { font-size: 11px; font-weight: 500; color: var(--fit-grey); }
.wk-tab-on .wk-tab-dot { color: var(--fit-primary-dark); }

/* 周历选择条 */
.week-strip { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 8px; margin: 10px 0 12px; }
.wk-cell { display: flex; flex-direction: column; align-items: flex-start; gap: 3px; padding: 10px;
  border: 1px solid var(--fit-border); border-radius: var(--fit-radius-sm); background: var(--fit-surface);
  cursor: pointer; text-align: left; font: inherit; transition: border-color .15s, box-shadow .15s; }
.wk-cell:hover { border-color: #FFD2BF; }
.wk-on { background: var(--fit-primary-soft); border-color: #FFD2BF; }
.wk-locked { background: repeating-linear-gradient(135deg, #F6F2E9, #F6F2E9 6px, #EFEAE0 6px, #EFEAE0 12px);
  border-style: dashed; cursor: not-allowed; opacity: .7; }
.wk-locked .wk-state { background: #E8E3D8; color: var(--fit-grey); }
.wk-date { display: block; font-style: normal; font-weight: 500; font-size: 10.5px; color: var(--fit-grey); margin-top: 1px; }
.wk-off { background: var(--fit-bg); }
.wk-active { border-color: var(--fit-primary); box-shadow: 0 0 0 2px rgba(79, 70, 229, .12); }
.wk-name { font-size: 13px; font-weight: 700; color: var(--fit-ink); }
.wk-state { font-size: 11px; font-weight: 600; padding: 1px 7px; border-radius: 999px;
  background: #FFF1E9; color: var(--fit-primary-dark); }
.wk-off .wk-state { background: #F1EDE3; color: var(--fit-grey); }
.wk-parts { font-size: 12px; color: var(--fit-ink-soft); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 100%; }
.wk-count { font-size: 11px; color: var(--fit-grey); }

/* 当天编辑栏 */
.day-bar { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; padding: 10px 12px;
  background: var(--fit-bg); border-radius: var(--fit-radius-sm); margin-bottom: 12px; }
.day-bar-title { font-size: 13px; font-weight: 700; color: var(--fit-ink); }
.day-bar-parts { font-size: 12px; color: var(--fit-grey); margin-right: auto; }
.day-copy { max-width: 130px; padding: 5px 8px; font-size: 12px; }

/* 动作卡片 */
.ex-list { display: grid; gap: 12px; }
.ex-card { border: 1px solid var(--fit-border); border-radius: var(--fit-radius-sm); padding: 14px; background: var(--fit-bg); }
.ex-card-head { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.ex-no { font-size: 12px; font-weight: 700; color: var(--fit-primary-dark);
  background: var(--fit-primary-soft); padding: 3px 10px; border-radius: 999px; }
.ex-summary { font-size: 13px; color: var(--fit-ink-soft); margin-right: auto; }
.ex-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(120px, 1fr)); gap: 12px; }
.ex-field { display: flex; flex-direction: column; gap: 6px; }
.ex-field-wide { grid-column: span 2; }
.ex-label { font-size: 12px; font-weight: 600; color: var(--fit-grey); letter-spacing: .2px; }
.ex-unit { font-style: normal; font-weight: 500; color: var(--fit-grey-light); }
.ex-toggle { margin-top: 12px; padding: 0; border: 0; background: none; cursor: pointer;
  font-size: 12px; font-weight: 600; color: var(--fit-primary); }
.ex-toggle:hover { text-decoration: underline; }
.ex-extra { margin-top: 10px; padding: 12px; border-left: 3px solid #FFD2BF; background: var(--fit-bg);
  border-radius: 0 var(--fit-radius-sm) var(--fit-radius-sm) 0; }
.wk-empty { background: var(--fit-bg); border-radius: var(--fit-radius-sm); padding: 12px 14px; }

/* 编辑态提示 */
.edit-banner { margin: 10px 0 0; padding: 8px 12px; border-radius: var(--fit-radius-sm);
  background: var(--fit-warn-soft); color: var(--fit-warn); font-size: 13px; }

/* 版本列表 */
.ver-item { border: 1px solid var(--fit-border); border-radius: var(--fit-radius-sm); padding: 12px 14px; margin-top: 10px;
  background: var(--fit-surface); transition: border-color .15s, box-shadow .15s; }
.ver-item:hover { border-color: #F6DCC8; box-shadow: 0 4px 12px rgba(16, 24, 40, .05); }
.ver-item-on { border-color: var(--fit-primary); box-shadow: 0 6px 18px rgba(79, 70, 229, .10); }
.ver-head { display: flex; align-items: center; gap: 10px; cursor: pointer; }
.ver-no { font-weight: 800; color: var(--fit-ink); font-size: 14px; }
.ver-meta { font-size: 13px; color: var(--fit-ink-soft); margin-right: auto; }
.ver-caret { font-size: 12px; font-weight: 600; color: var(--fit-primary-dark); }
.ver-sub-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-top: 6px; }
.ver-sub { margin: 0; font-size: 12px; color: var(--fit-grey); margin-right: auto; }
.ver-lock { font-size: 12px; color: var(--fit-grey-light); }
.del-ask { font-size: 12px; color: var(--fit-danger); font-weight: 600; }
.ver-body { margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--fit-border); }
.ver-facts { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.ver-facts span { font-size: 12px; color: var(--fit-ink-soft); background: var(--fit-bg);
  border-radius: 999px; padding: 4px 12px; }
.ver-facts b { color: var(--fit-ink); }
.ver-empty { background: var(--fit-bg); border-radius: var(--fit-radius-sm); padding: 12px 14px; }
.ver-empty p { margin: 0 0 8px; }
.detail-weeks { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 10px; }

/* 周历视图 */
.cal { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 8px; }
.cal-col { border: 1px solid var(--fit-border); border-radius: var(--fit-radius-sm); padding: 10px; background: var(--fit-surface); }
.cal-rest { background: var(--fit-bg); border-style: dashed; }
.cal-head { display: flex; align-items: center; justify-content: space-between; gap: 6px; margin-bottom: 6px; }
.cal-day { font-size: 12px; font-weight: 700; color: var(--fit-ink); }
.cal-tag { font-size: 10px; font-weight: 600; padding: 1px 6px; border-radius: 999px; background: #ECFDF5; color: var(--fit-success); }
.cal-rest .cal-tag { background: #F1EDE3; color: var(--fit-grey); }
.cal-part { margin: 0 0 6px; font-size: 11px; color: var(--fit-primary-dark); font-weight: 600; }
.cal-items { list-style: none; margin: 0; padding: 0; display: grid; gap: 6px; }
.cal-items li { display: flex; flex-direction: column; gap: 1px; padding-bottom: 6px; border-bottom: 1px dashed var(--fit-border-soft); }
.cal-items li:last-child { border-bottom: 0; padding-bottom: 0; }
.cal-items b { font-size: 12px; color: var(--fit-ink); font-weight: 600; }
.cal-items span { font-size: 11px; color: var(--fit-grey); }
.cal-rest-txt { margin: 0; font-size: 11px; color: var(--fit-grey-light); }
.head-right { display: flex; align-items: center; gap: 10px; }
.help-modal { width: min(640px, 100%); }
.help-sec { border-top: 1px dashed var(--fit-border); padding: 12px 0; }
.help-sec summary { cursor: pointer; font-size: 13.5px; font-weight: 700; color: var(--fit-ink); list-style: none; display: flex; align-items: center; gap: 8px; }
.help-sec summary::before { content: '▸'; font-size: 12px; color: var(--fit-primary-dark); transition: transform .15s ease; }
.help-sec[open] summary::before { transform: rotate(90deg); }
.help-sec summary:focus-visible { outline: 2px solid var(--fit-primary); outline-offset: 2px; border-radius: 4px; }
.help-list { margin: 10px 0 0; padding-left: 20px; display: grid; gap: 6px; }
.help-list li { font-size: 13px; line-height: 1.7; color: var(--fit-ink-soft); }

/* 右下角浮层提示：任何操作都有可见反馈 */
.toast { position: fixed; right: 24px; bottom: 24px; z-index: 60; max-width: 420px;
  display: flex; align-items: flex-start; gap: 10px; padding: 12px 16px;
  border-radius: var(--fit-radius-sm); font-size: 13px; line-height: 1.6;
  background: var(--fit-surface); border: 1px solid var(--fit-border);
  box-shadow: 0 12px 32px rgba(16, 24, 40, .14); }
.toast-icon { flex: none; width: 20px; height: 20px; border-radius: 50%; font-size: 12px; font-weight: 700;
  display: inline-flex; align-items: center; justify-content: center; }
.toast-ok { border-color: #A6F4C5; color: var(--fit-success); }
.toast-ok .toast-icon { background: #ECFDF3; color: var(--fit-success); }
.toast-err { border-color: #FDA29B; color: var(--fit-danger); }
.toast-err .toast-icon { background: #FEF3F2; color: var(--fit-danger); }
.toast-enter-active, .toast-leave-active { transition: opacity .18s ease, transform .18s ease; }
.toast-enter-from, .toast-leave-to { opacity: 0; transform: translateY(8px); }
@media (max-width: 640px) { .toast { left: 16px; right: 16px; bottom: 16px; max-width: none; } }
@media (max-width: 900px) {
  .week-strip, .cal { grid-template-columns: repeat(4, minmax(0, 1fr)); }
}

.lib-tips { margin-top: 8px; padding: 8px 10px; border-radius: 10px; background: #FFF9F3; border: 1px dashed #FFD2BF; display: grid; gap: 4px; }
.lib-tip-line { display: flex; gap: 6px; align-items: flex-start; font-size: 12px; color: var(--fit-ink-soft); line-height: 1.6; }
.lib-tag { flex: none; font-size: 11px; font-weight: 700; color: var(--fit-primary-dark); background: #FFE8DC; border-radius: 999px; padding: 1px 7px; }
.lib-tag-warn { color: #92400E; background: #FEF3C7; }
.lib-link { font-size: 12px; font-weight: 600; color: var(--fit-primary-dark); text-decoration: none; }
.lib-link:hover { text-decoration: underline; }
.load-box { border-radius: 12px; padding: 10px 12px; margin-bottom: 12px; border: 1px solid var(--fit-border); background: #F8F7F2; }
.load-high { border-color: #FDA29B; background: #FEF3F2; }
.load-low { border-color: #FCD34D; background: #FFFBEB; }
.load-collecting { border-style: dashed; background: #F8F7F2; }
.load-head { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; font-size: 12.5px; }
.load-pill { font-size: 11.5px; font-weight: 700; padding: 1px 8px; border-radius: 999px; background: #fff; color: var(--fit-ink); border: 1px solid var(--fit-border); }
.load-advice { margin: 6px 0 8px; font-size: 12.5px; line-height: 1.65; color: var(--fit-ink); }
.modal-mask { position: fixed; inset: 0; background: rgba(16, 24, 40, .42); display: grid; place-items: center;
  padding: 20px; z-index: 60; }
.modal { width: min(720px, 100%); max-height: 86vh; overflow-y: auto; background: #fff; border-radius: 16px;
  padding: 20px 22px; box-shadow: 0 20px 50px rgba(16, 24, 40, .22); }
.modal-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 8px; }
.modal-head .card-title { margin-bottom: 4px; }
.modal-head .muted { margin: 0; }
.advice-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(158px, 1fr)); gap: 10px; margin: 14px 0; }
.advice-field { display: flex; flex-direction: column; gap: 5px; background: #F3F0E8; border-radius: 10px; padding: 10px 12px; }
.advice-field span { font-size: 12px; color: var(--fit-grey); }
.advice-field small { font-size: 11px; color: var(--fit-grey); line-height: 1.4; }
.advice-note { font-size: 12px; color: var(--fit-grey); line-height: 1.6; margin: 0 0 12px;
  padding-left: 10px; border-left: 2px solid #FFD2BF; }
.preview-line { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; margin: 12px 0 4px; }
.preview-title { font-size: 12px; color: var(--fit-grey); margin-right: 4px; }
.preview-chip { font-size: 12px; padding: 3px 8px; border-radius: 999px; background: #FFF1E9; color: #C93D0B; }
.preview-chip.preview-deload { background: #FEF3C7; color: #92400E; }
.advice-list { margin-top: 10px; }
.advice-h { font-size: 13px; font-weight: 700; margin: 0 0 6px; color: var(--fit-ink); }
.advice-list ul { margin: 0; padding-left: 18px; }
.advice-list li { font-size: 13px; line-height: 1.7; color: var(--fit-ink); }
.advice-list ul.caution li { color: #B45309; }
.ex-unit-new { color: #B54708; }
.ex-fb-target { border-color: #FDA29B; box-shadow: 0 0 0 2px rgba(180, 35, 24, .12); background: #FFF8F6; }
.fb-banner { margin-top: 10px; display: flex; flex-wrap: wrap; gap: 8px; align-items: baseline;
  padding: 10px 12px; border-radius: var(--fit-radius-sm); background: #FEF3F2; border: 1px solid #FDA29B;
  color: #912018; font-size: 13px; line-height: 1.6; }
.fb-banner b { flex: none; background: #B42318; color: #fff; border-radius: 999px; padding: 1px 9px; font-size: 11.5px; }
.joint-warning { margin-top: 10px; padding: 10px 12px; border-radius: var(--fit-radius-sm);
  background: #FFFAEB; border: 1px solid #FEC84B; color: #92400E; font-size: 13px; line-height: 1.65; }
.joint-warning b { display: block; margin-bottom: 4px; color: #B54708; }
.joint-warning ul { margin: 0 0 4px; padding-left: 18px; }
.joint-warning .muted { font-size: 12px; margin: 0; }

/* 计划模板库 */
.tpl-save { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.2fr) auto; gap: 8px; align-items: center; margin: 8px 0; }
.tpl-err { margin: 4px 0 8px; font-size: 12px; color: var(--fit-danger); }
.tpl-list { display: grid; gap: 8px; margin: 8px 0; }
.tpl-item { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; padding: 10px 12px;
  border: 1px solid var(--fit-border); border-radius: var(--fit-radius-sm); background: var(--fit-bg); }
.tpl-info { display: flex; flex-direction: column; gap: 2px; margin-right: auto; min-width: 180px; }
.tpl-info b { font-size: 13.5px; color: var(--fit-ink); }
.tpl-meta { font-size: 12px; color: var(--fit-grey); }
.tpl-note { font-size: 12px; color: var(--fit-ink-soft); }
.tpl-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
@media (max-width: 720px) { .tpl-save { grid-template-columns: 1fr; } }
</style>
