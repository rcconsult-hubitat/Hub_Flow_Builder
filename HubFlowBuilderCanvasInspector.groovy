library(
    name: "HubFlowBuilderCanvasInspector",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Flow Canvas Node Inspector, Variables Manager, JSON Editor, and Live Status Poller for Hub Flow Builder."
)
String getCanvasJsPart3() {
    return '''
  function deselectInspectorNode() {
    var drawer = document.getElementById('inspectorDrawer');
    var bodyEl = document.getElementById('inspectorBody');
    cleanupCanvasPrimeDropdowns(bodyEl);
    state.selectedNodeId = null;
    if (drawer) drawer.style.display = 'none';
    renderCanvas();
  }

  function syncStepActionsPadding() {
    var bodyEl = document.getElementById('inspectorBody');
    var stepActionsEl = document.getElementById('inspectorStepActions');
    var stepToggleBtn = document.getElementById('stepActionsToggleBtn');
    if (stepActionsEl) {
      stepActionsEl.classList.toggle('is-open', Boolean(state.stepActionsOpen));
    }
    if (stepToggleBtn) {
      stepToggleBtn.setAttribute('aria-expanded', state.stepActionsOpen ? 'true' : 'false');
    }
    if (bodyEl && stepActionsEl) {
      bodyEl.style.paddingBottom = Math.max((stepActionsEl.offsetHeight || 40) + 14, 52) + 'px';
    }
  }

  function syncStepActionsFooter(nodeId, nodeObj) {
    var disBtn = document.getElementById('insToggleDisableBtn');
    var disIco = document.getElementById('insToggleDisableIco');
    var disLbl = document.getElementById('insToggleDisableLbl');
    var execBtn = document.getElementById('insExecuteStepBtn');
    var execLbl = document.getElementById('insExecuteStepLbl');
    var delBtn = document.getElementById('insDeleteNodeBtn');
    var isReq = (nodeId === '__req__');
    if (disBtn) {
      var curDis = Boolean(nodeObj && nodeObj.disabled);
      if (disIco) disIco.className = 'fa-regular ' + (curDis ? 'fa-circle-check' : 'fa-ban');
      if (disLbl) disLbl.textContent = curDis ? 'Enable' : 'Disable';
      var disTip = isReq ? 'Use Enable Required Expression Gate switch above' : (curDis ? 'Enable this step' : 'Disable this step (keep on canvas without running)');
      syncCanvasDisabledTipBtn(disBtn, isReq || !nodeObj, disTip);
      disBtn.onclick = (isReq || !nodeObj) ? null : function() {
        nodeObj.disabled = !nodeObj.disabled;
        setDirty(true);
        syncStepActionsFooter(nodeId, nodeObj);
        renderCanvas();
      };
    }
    if (execLbl) {
      execLbl.textContent = 'Execute';
    }
    if (execBtn) {
      execBtn.disabled = !state.activeFlowId;
      execBtn.onclick = function() {
        if (!state.activeFlowId) return;
        execBtn.disabled = true;
        execBtn.innerHTML = '<i class="fa-regular fa-spinner fa-spin"></i> <span id="insExecuteStepLbl">Executing...</span>';
        var payload = { flowId: state.activeFlowId, nodeId: nodeId };
        if (isReq && state.doc && state.doc.requiredExpression) {
          payload.requiredExpression = state.doc.requiredExpression;
        } else if (!isReq && nodeObj) {
          payload.node = nodeObj;
        }
        apiPost('/api/flows/execute-step', payload).then(function(res) {
          execBtn.disabled = false;
          execBtn.innerHTML = '<i class="fa-regular fa-play"></i> <span id="insExecuteStepLbl">Execute</span>';
          if (!res || !res.success) {
            showBanner((res && res.error) || 'Step execution failed', 'err');
            return;
          }
          showBanner(res.summary || 'Executed step', 'ok', 4500);
          if (typeof pollLiveFlowStatus === 'function') pollLiveFlowStatus(true);
        }).catch(function(err) {
          execBtn.disabled = false;
          execBtn.innerHTML = '<i class="fa-regular fa-play"></i> <span id="insExecuteStepLbl">Execute</span>';
          showBanner((err && err.message) || 'Step execution failed', 'err');
        });
      };
    }
    if (delBtn) {
      syncCanvasDisabledTipBtn(delBtn, isReq, isReq ? 'Required Expression Gate is built into every Flow' : 'Delete step');
      delBtn.onclick = isReq ? null : function() { deleteNodeById(nodeId); };
    }
    syncStepActionsPadding();
  }

  function insCanReach(fromId, targetId) {
    if (!fromId || !targetId) return false;
    if (fromId === targetId) return true;
    var edges = (state.doc && Array.isArray(state.doc.edges)) ? state.doc.edges : [];
    var adj = {};
    edges.forEach(function(e) {
      if (!e || !e.from || !e.to) return;
      if (!adj[e.from]) adj[e.from] = [];
      adj[e.from].push(e.to);
    });
    var visited = {};
    var queue = [fromId];
    visited[fromId] = true;
    while (queue.length > 0) {
      var cur = queue.shift();
      var nexts = adj[cur] || [];
      for (var i = 0; i < nexts.length; i++) {
        var nx = nexts[i];
        if (nx === targetId) return true;
        if (!visited[nx]) {
          visited[nx] = true;
          queue.push(nx);
        }
      }
    }
    return false;
  }

  function openInspector(nodeId) {
    var simDrw = document.getElementById('simulatorDrawer');
    if (simDrw && simDrw.style.display !== 'none' && typeof pauseInteractiveSimulatorUi === 'function') {
      pauseInteractiveSimulatorUi();
    }
    var drawer = document.getElementById('inspectorDrawer');
    var titleEl = document.getElementById('inspectorTitle');
    var bodyEl = document.getElementById('inspectorBody');
    cleanupCanvasPrimeDropdowns(bodyEl);
    drawer.style.display = 'flex';
    var sortedModes = sortByAlphaLabel(state.modes || [], function(m) { return m.name; });

    if (nodeId === '__req__') {
      titleEl.innerHTML = '<i class="fa-regular fa-shield-halved"></i> <span>Gate &amp; Flow Settings</span>';
      var req = state.doc.requiredExpression = state.doc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
      req.conditions = req.conditions || [];
      var curLogs = Array.isArray(state.doc.logging) ? state.doc.logging : ['triggers', 'actions'];
      var hasLog = function(cat) { return curLogs.some(function(x) { return String(x).toLowerCase() === cat; }); };
      var curRbPol = state.doc.rebootPolicy || 'default';
      var globPolMap = {
        resetWaits: 'Clear waits & repeats',
        resetAll: 'Clear waits & vars',
        resume: 'Resume saved state'
      };
      var globDesc = globPolMap[state.globalRebootPolicy || 'resume'] || 'Resume saved state';
      bodyEl.innerHTML =
        '<div class="hfb-field"><label>Re-Trigger Concurrency Mode</label>' +
          '<select id="insRetrig" class="hfb-input">' +
            '<option value="ignore"' + (state.doc.retriggerMode === 'ignore' ? ' selected' : '') + '>Ignore Re-Triggers While Waiting</option>' +
            '<option value="parallel"' + (state.doc.retriggerMode === 'parallel' ? ' selected' : '') + '>Parallel Execution</option>' +
            '<option value="restart"' + (state.doc.retriggerMode !== 'ignore' && state.doc.retriggerMode !== 'parallel' ? ' selected' : '') + '>Restart (Cancel pending waits &amp; restart)</option>' +
          '</select>' +
        '</div>' +
        '<div class="hfb-field"><label>On Hub Restart / Reboot</label>' +
          '<select id="insRebootPol" class="hfb-input">' +
            '<option value="resetWaits"' + (curRbPol === 'resetWaits' ? ' selected' : '') + '>Clear in-flight waits &amp; repeats</option>' +
            '<option value="resetAll"' + (curRbPol === 'resetAll' ? ' selected' : '') + '>Clear waits, repeats &amp; reset local variables</option>' +
            '<option value="resume"' + (curRbPol === 'resume' ? ' selected' : '') + '>Resume saved waits, repeats &amp; variables</option>' +
            '<option value="default"' + (curRbPol === 'default' ? ' selected' : '') + '>Use global default (' + esc(globDesc) + ')</option>' +
          '</select>' +
        '</div>' +
        '<div class="hfb-field"><label>Flow Logging (Hubitat Live Logs)</label>' +
          '<div class="hfb-dev-box" id="insFlowLoggingBox">' +
            '<label class="hfb-dev-row"><input type="checkbox" value="actions"' + (hasLog('actions') ? ' checked' : '') + '> <i class="fa-regular fa-play" style="width:14px;color:var(--hfb-muted);"></i> <span>Actions, Branches &amp; Waits</span></label>' +
            '<label class="hfb-dev-row"><input type="checkbox" value="events"' + (hasLog('events') ? ' checked' : '') + '> <i class="fa-regular fa-list-timeline" style="width:14px;color:var(--hfb-muted);"></i> <span>Incoming Device / Mode Events (verbose)</span></label>' +
            '<label class="hfb-dev-row"><input type="checkbox" value="triggers"' + (hasLog('triggers') ? ' checked' : '') + '> <i class="fa-regular fa-bolt" style="width:14px;color:var(--hfb-muted);"></i> <span>Triggers (flow triggered &amp; stays countdowns)</span></label>' +
          '</div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insReqEn"' + (req.enabled ? ' checked' : '') + '> Enable Required Expression Gate</label></div>' +
        '<div class="hfb-field"><label>Combine Conditions With</label>' +
          '<select id="insReqOp" class="hfb-input">' +
            '<option value="all"' + (req.operator !== 'any' ? ' selected' : '') + '>All Conditions True (AND)</option>' +
            '<option value="any"' + (req.operator === 'any' ? ' selected' : '') + '>Any Condition True (OR)</option>' +
          '</select>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insReqCancel"' + (req.cancelPendingOnFalse ? ' checked' : '') + '> Cancel pending waits if Required Expression becomes FALSE</label></div>' +
        '<div class="hfb-field hfb-field-grow"><label>Required Expression Conditions</label><div id="insReqConds">' + renderConditionGroupEditorHtml(req, 'req') + '</div></div>';

      document.getElementById('insRetrig').onchange = function(e) { state.doc.retriggerMode = e.target.value; setDirty(true); renderCanvas(); };
      document.getElementById('insRebootPol').onchange = function(e) { state.doc.rebootPolicy = e.target.value; setDirty(true); renderCanvas(); };
      document.getElementById('insFlowLoggingBox').onchange = function() {
        var selLogs = [];
        document.getElementById('insFlowLoggingBox').querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { selLogs.push(cb.value); });
        state.doc.logging = selLogs;
        setDirty(true);
        renderCanvas();
      };
      document.getElementById('insReqEn').onchange = function(e) { req.enabled = e.target.checked; setDirty(true); renderCanvas(); };
      document.getElementById('insReqOp').onchange = function(e) { req.operator = e.target.value; setDirty(true); renderCanvas(); };
      document.getElementById('insReqCancel').onchange = function(e) { req.cancelPendingOnFalse = e.target.checked; setDirty(true); renderCanvas(); };
      bindConditionGroupEditorEvents(document.getElementById('insReqConds'), req, function() { openInspector('__req__'); });
      initCanvasPrimeDropdowns(bodyEl);
      initCanvasPrimeSwitches(bodyEl);
      syncStepActionsFooter('__req__', null);
      if (typeof ensureFlowClearOfRightDrawer === 'function') ensureFlowClearOfRightDrawer();
      return;
    }
''' + "\n" + '''
    var node = (state.doc.nodes || []).find(function(n) { return n.id === nodeId; });
    if (!node) { drawer.style.display = 'none'; return; }
    if (state.inspectorLastNodeId !== nodeId) {
      state.inspectorLastNodeId = nodeId;
      state.activeTriggerSubIdx = 0;
      state.activeActionSubIdx = 0;
    }
    node.config = node.config || {};
    var activeTrigSpec = node;
    var addTrigsList = [];
    var curTrigSubIdx = 0;
    if (node.kind === 'trigger') {
      addTrigsList = Array.isArray(node.config.additionalTriggers) ? node.config.additionalTriggers : [];
      curTrigSubIdx = Math.min(Math.max(Number(state.activeTriggerSubIdx || 0), 0), addTrigsList.length);
      state.activeTriggerSubIdx = curTrigSubIdx;
      if (curTrigSubIdx > 0 && addTrigsList[curTrigSubIdx - 1]) {
        activeTrigSpec = addTrigsList[curTrigSubIdx - 1];
        activeTrigSpec.config = activeTrigSpec.config || {};
      }
    }
    var activeActSpec = node;
    var addActsList = [];
    var curActSubIdx = 0;
    if (node.kind === 'action' && node.type !== 'repeatAction') {
      addActsList = Array.isArray(node.config.additionalActions) ? node.config.additionalActions : [];
      curActSubIdx = Math.min(Math.max(Number(state.activeActionSubIdx || 0), 0), addActsList.length);
      state.activeActionSubIdx = curActSubIdx;
      if (curActSubIdx > 0 && addActsList[curActSubIdx - 1]) {
        activeActSpec = addActsList[curActSubIdx - 1];
        activeActSpec.config = activeActSpec.config || {};
      }
    }
    var cfg = (node.kind === 'action' && node.type !== 'repeatAction') ? activeActSpec.config : activeTrigSpec.config;
    titleEl.innerHTML = '<i class="' + kindIconClass(node.kind) + '"></i> <span>Edit ' + esc(kindLabel(node.kind)) + '</span>';

    var validStepTargets = ((state.doc && state.doc.nodes) || []).filter(function(n2) {
      return n2 && n2.kind !== 'trigger' && n2.id !== node.id && !insCanReach(n2.id, node.id);
    });
    var tgtKeyCounts = {};
    validStepTargets.forEach(function(n2) {
      var bl = (n2.label && String(n2.label).trim()) ? String(n2.label).trim() : (n2.kind === 'action' ? actionTypeLabel(n2.type || 'turnOn') : (n2.kind === 'wait' ? waitTypeLabel(n2.type || 'waitDelay') : kindLabel(n2.kind)));
      var k = bl.toLowerCase() + '|' + n2.kind;
      tgtKeyCounts[k] = (tgtKeyCounts[k] || 0) + 1;
    });
    var fmtStepTargetLabel = function(n2) {
      var bl = (n2.label && String(n2.label).trim()) ? String(n2.label).trim() : (n2.kind === 'action' ? actionTypeLabel(n2.type || 'turnOn') : (n2.kind === 'wait' ? waitTypeLabel(n2.type || 'waitDelay') : kindLabel(n2.kind)));
      var k = bl.toLowerCase() + '|' + n2.kind;
      return bl + ' (' + kindLabel(n2.kind) + (tgtKeyCounts[k] > 1 ? (' - ' + n2.id) : '') + ')';
    };
    validStepTargets.sort(function(a, b) {
      return fmtStepTargetLabel(a).localeCompare(fmtStepTargetLabel(b), 'da', { numeric: true, sensitivity: 'base' });
    });
    var getInspectorPortTarget = function(portName) {
      var pName = portName || 'next';
      var curEdge = ((state.doc && state.doc.edges) || []).find(function(e) {
        return e && e.from === node.id && (e.port || 'next') === pName;
      });
      return curEdge ? String(curEdge.to || '') : '';
    };
    var renderPortTargetOptionsHtml = function(curTgtId) {
      return '<option value=""' + (!curTgtId ? ' selected' : '') + '>(End of Branch)</option>' +
        validStepTargets.map(function(n2) {
          return '<option value="' + esc(n2.id) + '"' + (String(curTgtId) === String(n2.id) ? ' selected' : '') + '>' + esc(fmtStepTargetLabel(n2)) + '</option>';
        }).join('');
    };
    var setInspectorPortTarget = function(portName, nextTargetId) {
      if (!state.doc) return;
      if (!Array.isArray(state.doc.edges)) state.doc.edges = [];
      var pName = portName || 'next';
      state.doc.edges = state.doc.edges.filter(function(e) {
        return !(e && e.from === node.id && (e.port || 'next') === pName);
      });
      if (nextTargetId && !insCanReach(nextTargetId, node.id)) {
        state.doc.edges.push({ from: node.id, port: pName, to: nextTargetId });
      }
      if (node.kind === 'decision' && pName === 'else') {
        node.config.hasElse = Boolean(nextTargetId);
      }
      setDirty(true);
      openInspector(node.id);
      renderCanvas();
    };

    var specificHtml = '';
    if (node.kind === 'trigger') {
      var curTrigType = activeTrigSpec.type || 'switch';
      var trigTypes = sortByAlphaLabel(Object.keys(TRIGGER_TYPE_LABELS), triggerTypeLabel);
      var sortedHsmStTrig = sortByAlphaLabel(HSM_STATUS_OPTIONS, stateValueLabel);
      var sortedHsmAlTrig = sortByAlphaLabel(HSM_ALERT_OPTIONS, stateValueLabel);
      var isCardAnd = (String(node.config.triggerOperator || 'any').toLowerCase() === 'all');
      var renderTrigMatchModeHtml = function() {
        var isAllM = (cfg.matchMode === 'all');
        return '<div class="hfb-field"><label>Multi-Device Match Mode</label><select id="insMatchMode" class="hfb-input">' +
          '<option value="all"' + (isAllM ? ' selected' : '') + '>All selected devices in target state (AND)</option>' +
          '<option value="any"' + (!isAllM ? ' selected' : '') + '>Any selected device (OR)</option>' +
        '</select></div>';
      };
      var renderTrigCrossingHtml = function(opVal) {
        if (['lt', 'lte', 'gt', 'gte'].indexOf(opVal) === -1) return '';
        return '<div class="hfb-field"><label><input type="checkbox" id="insCrossingOnly"' + (cfg.crossingOnly !== false ? ' checked' : '') + '> Only trigger when crossing threshold</label></div>';
      };
      var orTabsHtml = '<button type="button" class="hfb-or-trig-tab' + (curTrigSubIdx === 0 ? ' is-active' : '') + '" data-trig-sub-idx="0">1: ' + esc(triggerTypeLabel(node.type || 'switch')) + '</button>';
      addTrigsList.forEach(function(sub, sIdx) {
        var subT = (sub && sub.type) ? sub.type : 'switch';
        orTabsHtml += '<button type="button" class="hfb-or-trig-tab' + (curTrigSubIdx === (sIdx + 1) ? ' is-active' : '') + '" data-trig-sub-idx="' + (sIdx + 1) + '">' + (isCardAnd ? 'AND ' : 'OR ') + (sIdx + 2) + ': ' + esc(triggerTypeLabel(subT)) + '</button>';
      });
      orTabsHtml += '<button type="button" id="insAddOrTrigBtn" class="hfb-or-trig-add" title="Add another trigger event to this Trigger card"><i class="fa-regular fa-plus"></i> <span>Add Trigger Event</span></button>';
      var remOrBtnHtml = addTrigsList.length > 0
        ? '<button type="button" id="insRemOrTrigBtn" class="hfb-btn hfb-btn-sm" style="margin-left:auto;color:var(--hfb-err);" title="Remove selected trigger event"><i class="fa-regular fa-trash-can"></i> <span>Remove Event</span></button>'
        : '';
      specificHtml += '<div class="hfb-field"><label style="width:100%;display:flex;align-items:center;justify-content:space-between;"><span>Trigger Events' + (addTrigsList.length > 0 ? (isCardAnd ? ' (AND)' : ' (OR)') : '') + '</span>' + remOrBtnHtml + '</label><div class="hfb-or-trig-bar">' + orTabsHtml + '</div></div>';
      if (addTrigsList.length > 0) {
        specificHtml += '<div class="hfb-field"><label>Trigger Events Match</label><select id="insTrigCardOp" class="hfb-input">' +
          '<option value="all"' + (isCardAnd ? ' selected' : '') + '>All Trigger Conditions Match (AND)</option>' +
          '<option value="any"' + (!isCardAnd ? ' selected' : '') + '>Any Event Fires (OR)</option>' +
        '</select></div>';
      }
      specificHtml += '<div class="hfb-field"><label>Trigger Type' + (addTrigsList.length > 0 ? (' (Event #' + (curTrigSubIdx + 1) + ')') : '') + '</label><select id="insType" class="hfb-input">' +
        trigTypes.map(function(t) { return '<option value="' + t + '"' + (curTrigType === t ? ' selected' : '') + '>' + esc(triggerTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (curTrigType === 'timeOfDay') {
        var tSrc = (cfg.timeSource === 'variable' || cfg.timeVariable) ? 'variable' : 'clock';
        var dtVars = getSortedHubVars();
        specificHtml += '<div class="hfb-field"><label>Time Source</label><select id="insTimeSrc" class="hfb-input">' +
          '<option value="clock"' + (tSrc !== 'variable' ? ' selected' : '') + '>Fixed Clock Time (HH:mm)</option>' +
          '<option value="variable"' + (tSrc === 'variable' ? ' selected' : '') + '>DateTime Global Variable (Dynamic)</option>' +
        '</select></div>';
        if (tSrc === 'variable') {
          specificHtml += '<div class="hfb-field"><label>DateTime Global Variable</label><select id="insTimeVar" class="hfb-input">' +
            '<option value="">-- Select Global Variable --</option>' +
            dtVars.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.timeVariable === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.rawType + ')') + '</option>'; }).join('') +
          '</select></div>';
        } else {
          specificHtml += '<div class="hfb-field"><label>Time of Day</label><input id="insTime" type="time" class="hfb-input" value="' + esc(cfg.time || '08:00') + '"></div>';
        }
      } else if (curTrigType === 'periodic') {
        var isCron = Boolean(cfg.cronExpression);
        specificHtml += '<div class="hfb-field"><label>Schedule Mode</label><select id="insPeriodicMode" class="hfb-input">' +
          '<option value="interval"' + (!isCron ? ' selected' : '') + '>Every N Interval</option>' +
          '<option value="cron"' + (isCron ? ' selected' : '') + '>Custom Quartz Cron Expression</option>' +
        '</select></div>';
        if (isCron) {
          specificHtml += '<div class="hfb-field"><label>Quartz Cron Expression</label><input id="insCronExpr" type="text" class="hfb-input" placeholder="0 */15 * * * ?" value="' + esc(cfg.cronExpression || '0 */15 * * * ?') + '"></div>';
        } else {
          var curEvUnit = cfg.everyUnit || 'minutes';
          specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
            '<div class="hfb-field"><label>Every</label><input id="insEveryVal" type="number" min="1" class="hfb-input" value="' + (cfg.everyValue || 5) + '"></div>' +
            '<div class="hfb-field"><label>Unit</label><select id="insEveryUnit" class="hfb-input">' +
              [['days','Days'],['hours','Hours'],['minutes','Minutes'],['seconds','Seconds']].map(function(u) { return '<option value="' + u[0] + '"' + (curEvUnit === u[0] ? ' selected' : '') + '>' + u[1] + '</option>'; }).join('') +
            '</select></div>' +
          '</div>' +
          (curEvUnit === 'hours'
            ? '<div class="hfb-field"><label>At Minute (0..59)</label><input id="insAtMinute" type="number" min="0" max="59" class="hfb-input" value="' + (cfg.atMinute !== undefined && cfg.atMinute !== null && cfg.atMinute !== '' ? cfg.atMinute : 0) + '"></div>'
            : (curEvUnit === 'days'
                ? '<div class="hfb-field"><label>At Time</label><input id="insAtTime" type="time" class="hfb-input" value="' + esc(cfg.atTime || '00:00') + '"></div>'
                : ''));
        }
      } else if (curTrigType === 'sunriseSunset') {
        var curSolAnchor = (cfg.anchor === 'sunrise') ? 'sunrise' : 'sunset';
        var calcSolTrigHHmm = calcSolarPointHHmm(curSolAnchor, cfg.offsetMinutes || 0);
        specificHtml += '<div class="hfb-field"><label>Solar Anchor</label><select id="insAnchor" class="hfb-input"><option value="sunrise"' + (curSolAnchor === 'sunrise' ? ' selected' : '') + '>' + esc(timeRefOptionLabel('sunrise')) + '</option><option value="sunset"' + (curSolAnchor !== 'sunrise' ? ' selected' : '') + '>' + esc(timeRefOptionLabel('sunset')) + '</option></select></div>' +
          '<div class="hfb-field"><label>Offset Minutes (- before / + after)' + (calcSolTrigHHmm ? (' <span id="insSolarCalcHint" style="color:var(--hfb-accent);font-weight:700;">(' + esc(calcSolTrigHHmm) + ')</span>') : '') + '</label><input id="insOffset" type="number" class="hfb-input" value="' + (cfg.offsetMinutes || 0) + '"></div>';
      } else if (curTrigType === 'systemStart') {
        specificHtml += '<div class="hfb-field"><div style="font-size:0.875rem;color:var(--hfb-muted);">Fires automatically when the Hubitat hub restarts / boots up.</div></div>';
      } else if (curTrigType === 'systemMode') {
        var tModes = (cfg.modeIds || []).map(String);
        var fModes = (cfg.fromModeIds || []).map(String);
        var fModeNames = Array.isArray(cfg.fromModes) ? cfg.fromModes.map(function(x) { return String(x).toLowerCase(); }) : [];
        var hasFromModes = fModes.length > 0 || fModeNames.length > 0;
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Target System Modes</label><div class="hfb-dev-box" id="insTrigModes">' +
          sortedModes.map(function(m) {
            var ck = tModes.indexOf(String(m.id)) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + m.id + '"' + ck + '> <span>' + esc(m.name) + '</span></label>';
          }).join('') + '</div></div>' +
          '<div class="hfb-field"><details class="hfb-cond-card" style="padding:8px 10px;"' + (hasFromModes ? ' open' : '') + '>' +
            '<summary style="cursor:pointer;font-size:0.875rem;font-weight:600;color:var(--hfb-text);">From System Modes (Optional &mdash; any previous mode if none checked)</summary>' +
            '<div class="hfb-dev-box" id="insTrigFromModes" style="margin-top:8px;">' +
              sortedModes.map(function(m) {
                var fck = (fModes.indexOf(String(m.id)) !== -1 || fModeNames.indexOf(String(m.name || '').toLowerCase()) !== -1) ? ' checked' : '';
                return '<label class="hfb-dev-row"><input type="checkbox" value="' + m.id + '"' + fck + '> <span>' + esc(m.name) + '</span></label>';
              }).join('') +
            '</div>' +
          '</details></div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insModeNegate"' + (cfg.negate ? ' checked' : '') + '> Trigger when mode becomes NOT in selected modes</label></div>';
      } else if (curTrigType === 'hsmStatus') {
        var tHsm = Array.isArray(cfg.statuses) ? cfg.statuses.map(String) : (cfg.status ? [String(cfg.status)] : []);
        specificHtml += '<div class="hfb-field"><label>Target HSM Statuses</label><div class="hfb-dev-box" id="insTrigHsmStatus">' +
          sortedHsmStTrig.map(function(st) {
            var ck = tHsm.indexOf(st) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(st) + '"' + ck + '> <span>' + esc(stateValueLabel(st)) + '</span></label>';
          }).join('') + '</div></div>';
      } else if (curTrigType === 'hsmAlert') {
        var tAlerts = Array.isArray(cfg.alerts) ? cfg.alerts.map(String) : (cfg.alert ? [String(cfg.alert)] : ['any']);
        specificHtml += '<div class="hfb-field"><label>Target HSM Alerts</label><div class="hfb-dev-box" id="insTrigHsmAlert">' +
          sortedHsmAlTrig.map(function(al) {
            var ck = tAlerts.indexOf(al) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(al) + '"' + ck + '> <span>' + esc(stateValueLabel(al)) + '</span></label>';
          }).join('') + '</div></div>';
      } else if (curTrigType === 'variable') {
        var hVars = getSortedHubVars();
        var trigVarOps = [['changes', 'Changes (Any new value)']].concat(VAR_OP_SELECT_OPTIONS);
        var curTrigOp = cfg.operator || 'changes';
        var curCmpSrc = cfg.compareSource || 'constant';
        var curCmpSc = (cfg.compareScope || 'local') === 'global' ? 'global' : 'local';
        var cmpVarsPool = curCmpSc === 'global' ? hVars : getDocLocalVars();
        var sortedAllDevs = sortByAlphaLabel(state.devices || [], function(d) { return d.name; });
        specificHtml += '<div class="hfb-field"><label>Global Variable</label><select id="insVarName" class="hfb-input">' +
          '<option value="">-- Select Global Variable --</option>' +
          hVars.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.rawType + ')') + '</option>'; }).join('') +
        '</select></div>' +
        '<div class="hfb-field"><label>Trigger Condition</label><select id="insOp" class="hfb-input">' +
          trigVarOps.map(function(p) { return '<option value="' + p[0] + '"' + (curTrigOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
        '</select></div>';
        if (curTrigOp !== 'changes') {
          specificHtml += '<div class="hfb-field"><label>Compare Against</label><select id="insCmpSrc" class="hfb-input">' +
            '<option value="constant"' + (curCmpSrc === 'constant' ? ' selected' : '') + '>Constant Value</option>' +
            '<option value="device"' + (curCmpSrc === 'device' ? ' selected' : '') + '>Device Attribute</option>' +
            '<option value="variable"' + (curCmpSrc === 'variable' ? ' selected' : '') + '>Another Variable</option>' +
          '</select></div>';
          if (curCmpSrc === 'variable') {
            specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><div class="hfb-field"><label>Scope</label><select id="insCmpScope" class="hfb-input">' +
              '<option value="global"' + (curCmpSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (curCmpSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select></div><div class="hfb-field"><label>Variable</label><select id="insCmpVar" class="hfb-input">' +
              '<option value="">-- Select --</option>' +
              cmpVarsPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.compareVarName === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
            '</select></div></div>';
          } else if (curCmpSrc === 'device') {
            var trigCmpAttrs = getDevicesUnionAttributes(cfg.compareDeviceId);
            if (cfg.compareAttribute && trigCmpAttrs.indexOf(cfg.compareAttribute) === -1) trigCmpAttrs = sortByAlphaLabel(trigCmpAttrs.concat([cfg.compareAttribute]), function(x) { return x; });
            specificHtml += '<div class="hfb-field"><label>Device</label><select id="insCmpDev" class="hfb-input">' +
              '<option value=""' + (!cfg.compareDeviceId ? ' selected' : '') + '>-- Select Device --</option>' +
              sortedAllDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.compareDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select></div><div class="hfb-field"><label>Attribute</label><select id="insCmpAttr" class="hfb-input">' +
              trigCmpAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + ((cfg.compareAttribute || trigCmpAttrs[0] || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div>';
          } else if (getVarDataType('global', cfg.varName) === 'boolean') {
            var curTrigBool = String(cfg.value) === 'true' ? 'true' : 'false';
            specificHtml += '<div class="hfb-field"><label>Target Value</label><select id="insValTxt" class="hfb-input"><option value="false"' + (curTrigBool !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (curTrigBool === 'true' ? ' selected' : '') + '>true</option></select></div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Target Value</label><input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '"></div>';
          }
          specificHtml += renderTrigCrossingHtml(curTrigOp) +
            '<div class="hfb-field"><label>Stays That Way Duration (Seconds, 0 = Immediate)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>';
        }
''' + "\n" + '''
      } else if (curTrigType === 'deviceHealth') {
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Monitored Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], null) + '</div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insCheckOffline"' + (cfg.checkOffline !== false ? ' checked' : '') + '> Trigger when device reports healthStatus == &ldquo;offline&rdquo;</label></div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
            '<div class="hfb-field"><label>Stale Inactive Hours (0 = Off)</label><input id="insInactHours" type="number" min="0" class="hfb-input" value="' + (cfg.inactiveHours !== undefined ? cfg.inactiveHours : 24) + '"></div>' +
            '<div class="hfb-field"><label>Stale Inactive Minutes</label><input id="insInactMins" type="number" min="0" max="59" class="hfb-input" value="' + (cfg.inactiveMinutes !== undefined ? cfg.inactiveMinutes : 0) + '"></div>' +
          '</div>';
      } else if (curTrigType === 'customAttribute') {
        var tCaAttrs = getDevicesUnionAttributes(cfg.deviceIds);
        var curTCaAttr = cfg.attribute || tCaAttrs[0] || 'switch';
        if (curTCaAttr && tCaAttrs.indexOf(curTCaAttr) === -1) tCaAttrs = sortByAlphaLabel(tCaAttrs.concat([curTCaAttr]), function(x) { return x; });
        var tCaSpec = getDeviceAttributeSpec(cfg.deviceIds, curTCaAttr);
        var tCaOps = [['changes', 'Changes (Any new reading)']].concat(VAR_OP_SELECT_OPTIONS);
        var curTCaOp = cfg.operator || 'eq';
        var tCaValHtml = '';
        if (curTCaOp !== 'changes') {
          if (tCaSpec.values.length > 0 && (curTCaOp === 'eq' || curTCaOp === 'neq')) {
            var tCaEnums = tCaSpec.values.slice();
            var tCaCurV = String(cfg.value !== undefined ? cfg.value : tCaEnums[0]);
            if (tCaCurV && tCaEnums.indexOf(tCaCurV) === -1) tCaEnums = sortByAlphaLabel(tCaEnums.concat([tCaCurV]), function(x) { return x; });
            tCaValHtml = '<div class="hfb-field"><label>Target Value</label><select id="insValTxt" class="hfb-input">' +
              tCaEnums.map(function(ev) { return '<option value="' + esc(ev) + '"' + (tCaCurV === ev ? ' selected' : '') + '>' + esc(ev) + '</option>'; }).join('') +
            '</select></div>';
          } else if (tCaSpec.dataType === 'BOOLEAN' && (curTCaOp === 'eq' || curTCaOp === 'neq')) {
            var tCaBool = String(cfg.value) === 'true' ? 'true' : 'false';
            tCaValHtml = '<div class="hfb-field"><label>Target Value</label><select id="insValTxt" class="hfb-input"><option value="false"' + (tCaBool !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (tCaBool === 'true' ? ' selected' : '') + '>true</option></select></div>';
          } else {
            tCaValHtml = '<div class="hfb-field"><label>Target Value</label><input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '"></div>';
          }
        }
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], null) + '</div>' +
          '<div class="hfb-field"><label>Attribute</label><select id="insCustomAttr" class="hfb-input">' +
            tCaAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + (curTCaAttr === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Operator</label><select id="insOp" class="hfb-input">' +
            tCaOps.map(function(p) { return '<option value="' + p[0] + '"' + (curTCaOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select></div>' +
          tCaValHtml +
          (curTCaOp !== 'changes' ? (renderTrigMatchModeHtml() + renderTrigCrossingHtml(curTCaOp) + '<div class="hfb-field"><label>Stays That Way Duration (Seconds, 0 = Immediate)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>') : '');
      } else {
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], capFilterForStep(curTrigType)) + '</div>';
        if (NUMERIC_TYPES_LIST.indexOf(curTrigType) !== -1) {
          var curNumOp = cfg.operator || 'lte';
          specificHtml += '<div class="hfb-field"><label>Comparison Operator</label><select id="insOp" class="hfb-input">' +
            OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + (curNumOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Threshold Value</label><input id="insVal" type="number" step="any" class="hfb-input" value="' + (cfg.value !== undefined ? cfg.value : 50) + '"' + (curNumOp === 'changes' ? ' disabled' : '') + '></div>' +
          (curNumOp !== 'changes' ? renderTrigMatchModeHtml() : '') +
          renderTrigCrossingHtml(curNumOp);
          if (curTrigType === 'level') {
            specificHtml += '<div class="hfb-field"><label>Event Source Filter</label><select id="insEvtType" class="hfb-input">' +
              [['any','Any (Physical or Digital)'],['Digital Only','digital'],['Physical Only','physical']].map(function(p) {
                var val = p[0] === 'any' ? 'any' : p[1];
                var lbl = p[0] === 'any' ? p[1] : p[0];
                return '<option value="' + val + '"' + ((cfg.eventType || 'any') === val ? ' selected' : '') + '>' + lbl + '</option>';
              }).join('') +
            '</select></div>';
          }
        } else {
          var trigStatesMap = {
            acceleration: ['active','inactive','any'],
            alarm: ['both','off','on','siren','strobe','any'],
            carbonMonoxide: ['clear','detected','tested','any'],
            contact: ['open','closed','any'],
            door: ['open','closed','opening','closing','any'],
            gas: ['detected','clear','tested','any'],
            lock: ['locked','unlocked','any'],
            motion: ['active','inactive','any'],
            presence: ['present','not present','any'],
            shock: ['detected','clear','any'],
            smoke: ['detected','clear','tested','any'],
            sound: ['detected','not detected','any'],
            switch: ['on','off','any'],
            tamper: ['detected','clear','any'],
            thermostatMode: ['auto','cool','emergency heat','heat','off','any'],
            thermostatOperatingState: ['cooling','fan only','heating','idle','any'],
            valve: ['open','closed','any'],
            water: ['wet','dry','any'],
            windowShade: ['open','closed','partially open','opening','closing','any'],
            button: ['pushed','held','doubleTapped','released']
          };
          var rawTOpts = (curTrigType === 'button') ? getDeviceSupportedButtonEvents(cfg.deviceIds, false) : trigStatesMap[curTrigType];
          var curEvt = cfg.event || (rawTOpts ? rawTOpts[0] : 'active');
          if (curTrigType === 'button' && curEvt && rawTOpts.indexOf(curEvt) === -1) rawTOpts = sortByAlphaLabel(rawTOpts.concat([curEvt]), stateValueLabel);
          var tOpts = rawTOpts ? sortByAlphaLabel(rawTOpts, stateValueLabel) : null;
          if (tOpts) {
            specificHtml += '<div class="hfb-field"><label>Trigger Event</label><select id="insEvt" class="hfb-input">' +
              tOpts.map(function(ev) { return '<option value="' + ev + '"' + (curEvt === ev ? ' selected' : '') + '>' + esc(stateValueLabel(ev)) + '</option>'; }).join('') +
            '</select></div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Trigger Event Value</label><input id="insEvt" type="text" class="hfb-input" value="' + esc(curEvt) + '"></div>';
          }
          if (curTrigType !== 'button' && curEvt !== 'any' && curEvt !== 'changes') {
            specificHtml += renderTrigMatchModeHtml();
          }
          if (curTrigType === 'switch') {
            specificHtml += '<div class="hfb-field"><label>Event Source Filter</label><select id="insEvtType" class="hfb-input">' +
              [['any','Any (Physical or Digital)'],['digital','Digital Only'],['physical','Physical Only']].map(function(p) {
                return '<option value="' + p[0] + '"' + ((cfg.eventType || 'any') === p[0] ? ' selected' : '') + '>' + p[1] + '</option>';
              }).join('') +
            '</select></div>';
          }
          if (curTrigType === 'lock') {
            var codeCsv = cfg.anyLockCode ? 'any' : (Array.isArray(cfg.lockCodes) ? cfg.lockCodes.join(', ') : '');
            specificHtml += '<div class="hfb-field"><label>Lock Code Filter (Optional: "any", slot #, or code name)</label><input id="insLockCodes" type="text" class="hfb-input" placeholder="Leave blank for any unlock" value="' + esc(codeCsv) + '"></div>';
          }
          if (curTrigType === 'button') {
            specificHtml += '<div class="hfb-field"><label>Button</label>' + renderButtonNumberSelectHtml('id="insBtnNum"', cfg.deviceIds, cfg.buttonNumber || 0, true) + '</div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Stays That Way Duration (Seconds, 0 = Immediate)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>';
          }
        }
      }
''' + "\n" + '''
    } else if (node.kind === 'wait') {
      var waitTypes = sortByAlphaLabel(Object.keys(WAIT_TYPE_LABELS), waitTypeLabel);
      specificHtml += '<div class="hfb-field"><label>Wait Mode</label><select id="insType" class="hfb-input">' +
        waitTypes.map(function(t) { return '<option value="' + t + '"' + (node.type === t ? ' selected' : '') + '>' + esc(waitTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (node.type === 'waitForConditions') {
        cfg.conditions = cfg.conditions || [];
        var sbmObj = (cfg.staysByMode && typeof cfg.staysByMode === 'object') ? cfg.staysByMode : {};
        var hasSbmKeys = Object.keys(sbmObj).some(function(k) { return sbmObj[k] !== undefined && sbmObj[k] !== null && sbmObj[k] !== ''; });
        var perModeStaysHtml = sortedModes.length > 0
          ? ('<div class="hfb-field"><details class="hfb-cond-card" style="padding:8px 10px;"' + (hasSbmKeys ? ' open' : '') + '>' +
              '<summary style="cursor:pointer;font-size:0.875rem;font-weight:600;color:var(--hfb-text);">Per-Mode Stays Overrides (Optional, Seconds)</summary>' +
              '<div style="display:flex;flex-direction:column;gap:6px;margin-top:8px;">' +
                sortedModes.map(function(m) {
                  var mk = String(m.id);
                  var mv = (sbmObj[mk] !== undefined && sbmObj[mk] !== null) ? sbmObj[mk] : ((sbmObj[m.name] !== undefined && sbmObj[m.name] !== null) ? sbmObj[m.name] : '');
                  return '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1.2fr 1fr;gap:8px;align-items:center;">' +
                    '<span style="font-size:0.875rem;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(m.name) + '</span>' +
                    '<input type="number" min="0" class="hfb-input" placeholder="Use default" data-wmode-stays="' + esc(mk) + '" data-wmode-name="' + esc(m.name) + '" value="' + (mv !== '' ? mv : '') + '">' +
                  '</div>';
                }).join('') +
              '</div>' +
            '</details></div>')
          : '';
        specificHtml += '<div class="hfb-field"><label>Match Operator</label><select id="insWaitOp" class="hfb-input"><option value="all"' + (cfg.operator !== 'any' ? ' selected' : '') + '>All Conditions True (AND)</option><option value="any"' + (cfg.operator === 'any' ? ' selected' : '') + '>Any Condition True (OR)</option></select></div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
            '<div class="hfb-field"><label>Stays That Way (Sec)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>' +
            '<div class="hfb-field"><label>Timeout (Sec, 0 = None)</label><input id="insTimeout" type="number" min="0" class="hfb-input" value="' + (cfg.timeoutSeconds || 0) + '"></div>' +
          '</div>' +
          perModeStaysHtml +
          '<div class="hfb-field hfb-field-grow"><label>Conditions</label><div id="insWaitConds">' + renderConditionGroupEditorHtml(cfg, 'wait') + '</div></div>';
      } else if (node.type === 'waitForEvent') {
        var evTypesPool = sortByAlphaLabel(Object.keys(TRIGGER_TYPE_LABELS).filter(function(k) {
          return ['periodic', 'sunriseSunset', 'systemStart', 'timeOfDay', 'deviceHealth'].indexOf(k) === -1;
        }), triggerTypeLabel);
        var wEvType = cfg.eventType || 'switch';
        specificHtml += '<div class="hfb-field"><label>Event Type to Wait For</label><select id="insWaitEvType" class="hfb-input">' +
          evTypesPool.map(function(k) { return '<option value="' + k + '"' + (wEvType === k ? ' selected' : '') + '>' + esc(triggerTypeLabel(k)) + '</option>'; }).join('') +
        '</select></div>';
        if (wEvType === 'systemMode') {
          var wModes = (cfg.modeIds || []).map(String);
          specificHtml += '<div class="hfb-field hfb-field-grow"><label>Target System Modes</label><div class="hfb-dev-box" id="insTrigModes">' +
            sortedModes.map(function(m) {
              var ck = wModes.indexOf(String(m.id)) !== -1 ? ' checked' : '';
              return '<label class="hfb-dev-row"><input type="checkbox" value="' + m.id + '"' + ck + '> <span>' + esc(m.name) + '</span></label>';
            }).join('') + '</div></div>' +
            '<div class="hfb-field"><label><input type="checkbox" id="insModeNegate"' + (cfg.negate ? ' checked' : '') + '> Resume when mode becomes NOT in selected modes</label></div>';
        } else if (wEvType === 'hsmStatus') {
          var wHsmSt = Array.isArray(cfg.statuses) ? cfg.statuses.map(String) : [];
          specificHtml += '<div class="hfb-field"><label>Target HSM Statuses</label><div class="hfb-dev-box" id="insTrigHsmStatus">' +
            sortByAlphaLabel(HSM_STATUS_OPTIONS, stateValueLabel).map(function(st) {
              return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(st) + '"' + (wHsmSt.indexOf(st) !== -1 ? ' checked' : '') + '> <span>' + esc(stateValueLabel(st)) + '</span></label>';
            }).join('') + '</div></div>';
        } else if (wEvType === 'hsmAlert') {
          var wHsmAl = Array.isArray(cfg.alerts) ? cfg.alerts.map(String) : ['any'];
          specificHtml += '<div class="hfb-field"><label>Target HSM Alerts</label><div class="hfb-dev-box" id="insTrigHsmAlert">' +
            sortByAlphaLabel(HSM_ALERT_OPTIONS, stateValueLabel).map(function(al) {
              return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(al) + '"' + (wHsmAl.indexOf(al) !== -1 ? ' checked' : '') + '> <span>' + esc(stateValueLabel(al)) + '</span></label>';
            }).join('') + '</div></div>';
        } else if (wEvType === 'variable') {
          var wHVars = getSortedHubVars();
          var wVarOps = [['changes', 'Changes (Any new value)']].concat(VAR_OP_SELECT_OPTIONS);
          var curWVarOp = cfg.operator || 'changes';
          specificHtml += '<div class="hfb-field"><label>Global Variable</label><select id="insVarName" class="hfb-input">' +
            '<option value="">-- Select Global Variable --</option>' +
            wHVars.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.rawType + ')') + '</option>'; }).join('') +
          '</select></div><div class="hfb-field"><label>Operator</label><select id="insOp" class="hfb-input">' +
            wVarOps.map(function(p) { return '<option value="' + p[0] + '"' + (curWVarOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select></div>' +
          (curWVarOp !== 'changes'
            ? (getVarDataType('global', cfg.varName) === 'boolean'
                ? '<div class="hfb-field"><label>Target Value</label><select id="insValTxt" class="hfb-input"><option value="false"' + (String(cfg.value) !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (String(cfg.value) === 'true' ? ' selected' : '') + '>true</option></select></div>'
                : '<div class="hfb-field"><label>Target Value</label><input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '"></div>')
            : '');
        } else if (wEvType === 'customAttribute') {
          var wCaAttrs = getDevicesUnionAttributes(cfg.deviceIds);
          var wCurCa = cfg.attribute || wCaAttrs[0] || 'switch';
          if (wCurCa && wCaAttrs.indexOf(wCurCa) === -1) wCaAttrs = sortByAlphaLabel(wCaAttrs.concat([wCurCa]), function(x) { return x; });
          var wCaSpec = getDeviceAttributeSpec(cfg.deviceIds, wCurCa);
          var wCaOps = [['changes', 'Changes (Any new reading)']].concat(VAR_OP_SELECT_OPTIONS);
          var wCurOp = cfg.operator || 'eq';
          specificHtml += '<div class="hfb-field hfb-field-grow"><label>Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], null) + '</div>' +
            '<div class="hfb-field"><label>Attribute</label><select id="insCustomAttr" class="hfb-input">' + wCaAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + (wCurCa === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') + '</select></div>' +
            '<div class="hfb-field"><label>Operator</label><select id="insOp" class="hfb-input">' + wCaOps.map(function(p) { return '<option value="' + p[0] + '"' + (wCurOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') + '</select></div>' +
            (wCurOp !== 'changes'
              ? ((wCaSpec.values.length > 0 && (wCurOp === 'eq' || wCurOp === 'neq'))
                  ? '<div class="hfb-field"><label>Target Value</label><select id="insValTxt" class="hfb-input">' + wCaSpec.values.map(function(ev) { return '<option value="' + esc(ev) + '"' + (String(cfg.value) === ev ? ' selected' : '') + '>' + esc(ev) + '</option>'; }).join('') + '</select></div>'
                  : '<div class="hfb-field"><label>Target Value</label><input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '"></div>')
              : '');
        } else {
          specificHtml += '<div class="hfb-field hfb-field-grow"><label>Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], capFilterForStep(wEvType)) + '</div>';
          if (NUMERIC_TYPES_LIST.indexOf(wEvType) !== -1) {
            specificHtml += '<div class="hfb-field"><label>Comparison Operator</label><select id="insOp" class="hfb-input">' +
              OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.operator || 'lte') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
            '</select></div>' +
            '<div class="hfb-field"><label>Threshold Value</label><input id="insVal" type="number" step="any" class="hfb-input" value="' + (cfg.value !== undefined ? cfg.value : 50) + '"' + (cfg.operator === 'changes' ? ' disabled' : '') + '></div>';
          } else {
            var wStatesMap = {
              acceleration: ['active','inactive','any'], alarm: ['both','off','on','siren','strobe','any'], carbonMonoxide: ['clear','detected','tested','any'],
              contact: ['open','closed','any'], door: ['open','closed','opening','closing','any'], gas: ['detected','clear','tested','any'],
              lock: ['locked','unlocked','any'], motion: ['active','inactive','any'], presence: ['present','not present','any'],
              shock: ['detected','clear','any'], smoke: ['detected','clear','tested','any'], sound: ['detected','not detected','any'],
              switch: ['on','off','any'], tamper: ['detected','clear','any'], thermostatMode: ['auto','cool','emergency heat','heat','off','any'],
              thermostatOperatingState: ['cooling','fan only','heating','idle','any'], valve: ['open','closed','any'], water: ['wet','dry','any'],
              windowShade: ['open','closed','partially open','opening','closing','any']
            };
            var wEvOpts = (wEvType === 'button') ? getDeviceSupportedButtonEvents(cfg.deviceIds, false) : sortByAlphaLabel(wStatesMap[wEvType] || ['on','off','any'], stateValueLabel);
            var wCurEv = cfg.event || wEvOpts[0] || 'on';
            specificHtml += '<div class="hfb-field"><label>Event</label><select id="insEvt" class="hfb-input">' +
              wEvOpts.map(function(ev) { return '<option value="' + ev + '"' + (wCurEv === ev ? ' selected' : '') + '>' + esc(stateValueLabel(ev)) + '</option>'; }).join('') +
            '</select></div>';
            if (wEvType === 'button') {
              specificHtml += '<div class="hfb-field"><label>Button</label>' + renderButtonNumberSelectHtml('id="insBtnNum"', cfg.deviceIds, cfg.buttonNumber || 0, true) + '</div>';
            }
          }
        }
        specificHtml += '<div class="hfb-field"><label>Timeout (Seconds, 0 = None &mdash; adds Timeout port when &gt; 0)</label><input id="insTimeout" type="number" min="0" class="hfb-input" value="' + (cfg.timeoutSeconds || 0) + '"></div>';
      } else if (node.type === 'waitUntilTime') {
        var curWRef = (cfg.timeType === 'variable' || cfg.timeVariable) ? 'variable' : (cfg.timeType || 'clock');
        var wHubVars = getSortedHubVars();
        specificHtml += '<div class="hfb-field"><label>Time Reference</label><select id="insTimeType" class="hfb-input">' +
          ['clock','variable','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + (curWRef === o ? ' selected' : '') + '>' + esc(timeRefOptionLabel(o)) + '</option>'; }).join('') +
        '</select></div>';
        if (curWRef === 'variable') {
          specificHtml += '<div class="hfb-field"><label>DateTime Global Variable</label><select id="insTimeVar" class="hfb-input">' +
            '<option value="">-- Select Global Variable --</option>' +
            wHubVars.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.timeVariable === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.rawType + ')') + '</option>'; }).join('') +
          '</select></div>';
        } else if (curWRef === 'clock') {
          specificHtml += '<div class="hfb-field"><label>Clock Time</label><input id="insTime" type="time" class="hfb-input" value="' + esc(cfg.time || '23:00') + '"></div>';
        } else {
          var calcWaitSolHHmm = calcSolarPointHHmm(curWRef, cfg.offsetMinutes || 0);
          specificHtml += '<div class="hfb-field"><label>Solar Offset Minutes (- before / + after)' + (calcWaitSolHHmm ? (' <span id="insSolarCalcHint" style="color:var(--hfb-accent);font-weight:700;">(' + esc(calcWaitSolHHmm) + ')</span>') : '') + '</label><input id="insOffset" type="number" class="hfb-input" value="' + (cfg.offsetMinutes || 0) + '"></div>';
        }
      } else {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Minutes</label><input id="insMin" type="number" min="0" class="hfb-input" value="' + (cfg.minutes || 0) + '"></div>' +
          '<div class="hfb-field"><label>Seconds</label><input id="insSec" type="number" min="0" class="hfb-input" value="' + (cfg.seconds || 0) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Or Delay Seconds From Number Variable</label>' + renderNumberVarRefSelectHtml('insSecVar', cfg.secondsVar) + '</div>' +
        '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Random Jitter (±Sec, Optional)</label><input id="insJitterSec" type="number" min="0" class="hfb-input" value="' + (cfg.randomJitterSeconds || '') + '"></div>' +
          '<div class="hfb-field" style="display:flex;align-items:flex-end;padding-bottom:6px;"><label><input type="checkbox" id="insRandomUpTo"' + (cfg.randomUpTo ? ' checked' : '') + '> Random 1s..Delay</label></div>' +
        '</div>';
      }
    } else if (node.kind === 'decision') {
      cfg.branches = cfg.branches || [{ port: 'b0', label: 'IF', operator: 'all', conditions: [] }];
      specificHtml += cfg.branches.map(function(b, bIdx) {
        var bTitle = b.label || (bIdx === 0 ? 'IF' : ('ELSE-IF #' + bIdx));
        var bPort = b.port || ('b' + bIdx);
        var delBrBtnHtml = bIdx > 0
          ? '<button type="button" class="hfb-icon-btn" data-del-dec-br="' + bIdx + '" title="Remove ' + esc(bTitle) + ' branch"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>'
          : '';
        return '<div class="hfb-cond-card"><div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">' +
          '<span class="font-bold">' + esc(bTitle) + ' Branch</span>' +
          '<div class="hfb-sg-hdr" style="display:inline-flex;align-items:center;gap:6px;">' +
            '<select class="hfb-input" style="width:auto;" data-dec-op="' + bIdx + '">' +
              '<option value="all"' + (b.operator !== 'any' ? ' selected' : '') + '>All True (AND)</option>' +
              '<option value="any"' + (b.operator === 'any' ? ' selected' : '') + '>Any True (OR)</option>' +
            '</select>' +
            delBrBtnHtml +
          '</div></div>' +
          '<div class="hfb-field" style="margin-top:6px;margin-bottom:6px;"><label>' + esc(bTitle) + ' Branch Target (Connect / Merge)</label>' +
            '<select class="hfb-input" data-dec-port-target="' + esc(bPort) + '">' +
              renderPortTargetOptionsHtml(getInspectorPortTarget(bPort)) +
            '</select>' +
          '</div>' +
          '<div id="insDecBranch_' + bIdx + '">' + renderConditionGroupEditorHtml(b, 'dec_' + bIdx) + '</div></div>';
      }).join('') +
      '<button id="addElseIfBtn" class="hfb-btn w-full"><i class="fa-regular fa-plus"></i> Add ELSE-IF Branch</button>' +
      '<div class="hfb-field" style="margin-top:8px;"><label>ELSE Branch Target (Connect / Merge)</label>' +
        '<select id="insElseTargetSelect" class="hfb-input" data-dec-port-target="else">' +
          renderPortTargetOptionsHtml(getInspectorPortTarget('else')) +
        '</select>' +
      '</div>';
    } else if (node.kind === 'action') {
      var curActType = activeActSpec.type || 'turnOn';
      if (node.type !== 'repeatAction') {
        var outEdgesForMerge = ((state.doc && state.doc.edges) || []).filter(function(e) { return e && e.from === node.id && (e.port || 'next') === 'next'; });
        var mergeCandNode = null;
        if (outEdgesForMerge.length === 1 && !node.disabled) {
          var candId = outEdgesForMerge[0].to;
          var candInCnt = ((state.doc && state.doc.edges) || []).filter(function(e) { return e && e.to === candId; }).length;
          var candObj = (candId && candId !== node.id && candInCnt === 1)
            ? ((state.doc && state.doc.nodes) || []).find(function(x) { return x && x.id === candId; })
            : null;
          if (candObj && candObj.kind === 'action' && candObj.type !== 'repeatAction' && !candObj.disabled) {
            mergeCandNode = candObj;
          }
        }
        var thenTabsHtml = '<button type="button" class="hfb-or-trig-tab hfb-then-act-tab' + (curActSubIdx === 0 ? ' is-active' : '') + '" data-act-sub-idx="0">1: ' + esc(actionTypeLabel(node.type || 'turnOn')) + '</button>';
        addActsList.forEach(function(sub, sIdx) {
          var subT = (sub && sub.type) ? sub.type : 'turnOn';
          thenTabsHtml += '<button type="button" class="hfb-or-trig-tab hfb-then-act-tab' + (curActSubIdx === (sIdx + 1) ? ' is-active' : '') + '" data-act-sub-idx="' + (sIdx + 1) + '">THEN ' + (sIdx + 2) + ': ' + esc(actionTypeLabel(subT)) + '</button>';
        });
        thenTabsHtml += '<button type="button" id="insAddThenActBtn" class="hfb-or-trig-add" title="Add another sequential THEN action inside this Action card"><i class="fa-regular fa-plus"></i> <span>Add THEN Action</span></button>';
        if (mergeCandNode) {
          thenTabsHtml += '<button type="button" id="insMergeNextActBtn" class="hfb-or-trig-add" title="Merge the next connected Action card (' + esc(mergeCandNode.label || actionTypeLabel(mergeCandNode.type || 'turnOn')) + ') into this card"><i class="fa-regular fa-object-group"></i> <span>Merge Next Card</span></button>';
        }
        var stepToolsHtml = '';
        if (addActsList.length > 0) {
          var canMoveUp = curActSubIdx > 0;
          var canMoveDn = curActSubIdx < addActsList.length;
          stepToolsHtml = '<span style="margin-left:auto;display:inline-flex;align-items:center;gap:4px;">' +
            '<button type="button" id="insMoveActPrevBtn" class="hfb-btn hfb-btn-sm"' + (canMoveUp ? '' : ' disabled') + ' title="Move selected step earlier"><i class="fa-regular fa-arrow-up"></i></button>' +
            '<button type="button" id="insMoveActNextBtn" class="hfb-btn hfb-btn-sm"' + (canMoveDn ? '' : ' disabled') + ' title="Move selected step later"><i class="fa-regular fa-arrow-down"></i></button>' +
            '<button type="button" id="insSplitThenActBtn" class="hfb-btn hfb-btn-sm" title="Extract selected step into its own Action card"><i class="fa-regular fa-arrows-split-up-and-left"></i> <span>Split</span></button>' +
            '<button type="button" id="insRemThenActBtn" class="hfb-btn hfb-btn-sm" style="color:var(--hfb-err);" title="Remove selected action step"><i class="fa-regular fa-trash-can"></i></button>' +
          '</span>';
        }
        specificHtml += '<div class="hfb-field"><label style="width:100%;display:flex;align-items:center;justify-content:space-between;gap:6px;"><span>Action Steps (THEN)</span>' + stepToolsHtml + '</label><div class="hfb-or-trig-bar">' + thenTabsHtml + '</div></div>';
      }
      var actTypes = sortByAlphaLabel(Object.keys(ACTION_TYPE_LABELS).filter(function(k) {
        return !(k === 'repeatAction' && (curActSubIdx > 0 || addActsList.length > 0));
      }), actionTypeLabel);
      specificHtml += '<div class="hfb-field"><label>Action Type' + (addActsList.length > 0 ? (' (Step #' + (curActSubIdx + 1) + ')') : '') + '</label><select id="insType" class="hfb-input">' +
        actTypes.map(function(t) { return '<option value="' + t + '"' + (curActType === t ? ' selected' : '') + '>' + esc(actionTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (['appendToFile','cancelPendingWaits','pingHost','setMode','setHsm','runFlow','repeatAction','setVariable','httpRequest','logMessage'].indexOf(curActType) === -1) {
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Target Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], capFilterForStep(curActType)) + '</div>';
      }
''' + "\n" + '''
      if (curActType === 'setMode') {
        var hasModeSel = (cfg.modeId !== undefined && cfg.modeId !== null && cfg.modeId !== '') || Boolean(cfg.modeName);
        specificHtml += '<div class="hfb-field"><label>System Mode</label><select id="insActMode" class="hfb-input">' +
          '<option value=""' + (!hasModeSel ? ' selected' : '') + '>-- Select Mode --</option>' +
          sortedModes.map(function(m) {
            var isMSel = (String(cfg.modeId || '') === String(m.id)) || (!cfg.modeId && cfg.modeName && String(cfg.modeName).toLowerCase() === String(m.name || '').toLowerCase());
            return '<option value="' + m.id + '"' + (isMSel ? ' selected' : '') + '>' + esc(m.name) + '</option>';
          }).join('') +
        '</select></div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insUnlessAway"' + (cfg.unlessAway ? ' checked' : '') + '> Skip mode change if hub is currently in Away mode</label></div>';
      } else if (curActType === 'setModeLighting') {
        cfg.presets = (cfg.presets && typeof cfg.presets === 'object') ? cfg.presets : {};
        specificHtml += '<div class="hfb-field"><label>Per-Mode Lighting Table</label><div class="hfb-cond-card" style="display:flex;flex-direction:column;gap:8px;">' +
          sortedModes.map(function(m) {
            var mk = String(m.id);
            var pe = cfg.presets[mk] || cfg.presets[m.name] || { action: 'skip', level: 80 };
            var pAct = pe.action || 'skip';
            var isOn = (pAct === 'on');
            var cardBorderCol = isOn ? 'color-mix(in srgb, var(--hfb-accent) 45%, var(--hfb-border))' : 'var(--hfb-border)';
            return '<div style="border:1px solid ' + cardBorderCol + ';border-radius:var(--border-radius, 0.5rem);padding:8px 10px;background:var(--hfb-surface);display:flex;flex-direction:column;gap:6px;">' +
              '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:minmax(0, 1.1fr) minmax(0, 1.5fr);gap:8px;align-items:center;">' +
                '<span style="font-size:0.875rem;font-weight:700;color:var(--hfb-text);white-space:normal;word-break:break-word;line-height:1.25;">' + esc(m.name) + '</span>' +
                '<select class="hfb-input" data-ml-mode="' + esc(mk) + '" data-ml-field="action">' +
                  '<option value="skip"' + (pAct === 'skip' ? ' selected' : '') + '>No Change</option>' +
                  '<option value="on"' + (pAct === 'on' ? ' selected' : '') + '>Set Level / CT</option>' +
                  '<option value="off"' + (pAct === 'off' ? ' selected' : '') + '>Turn Off</option>' +
                '</select>' +
              '</div>' +
              (isOn
                ? ('<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
                    '<div class="hfb-field"><label>Level %</label><input type="number" min="0" max="100" class="hfb-input" data-ml-mode="' + esc(mk) + '" data-ml-field="level" value="' + (pe.level !== undefined ? pe.level : 80) + '"></div>' +
                    '<div class="hfb-field"><label>CT (K)</label><input type="number" min="1500" max="9000" step="100" class="hfb-input" placeholder="Keep" data-ml-mode="' + esc(mk) + '" data-ml-field="colorTemperature" value="' + (pe.colorTemperature !== undefined && pe.colorTemperature !== null ? pe.colorTemperature : '') + '"></div>' +
                    '<div class="hfb-field"><label>Auto-Off (s)</label><input type="number" min="0" class="hfb-input" placeholder="Default" data-ml-mode="' + esc(mk) + '" data-ml-field="autoOffSeconds" value="' + (pe.autoOffSeconds !== undefined && pe.autoOffSeconds !== null && pe.autoOffSeconds !== '' ? pe.autoOffSeconds : '') + '"></div>' +
                  '</div>')
                : '') +
            '</div>';
          }).join('') +
        '</div></div>';
      } else if (curActType === 'setHsm') {
        var sortedHsmOps = sortByAlphaLabel(HSM_OPERATION_OPTIONS, stateValueLabel);
        specificHtml += '<div class="hfb-field"><label>HSM Arm / Alert Command</label><select id="insHsmOp" class="hfb-input">' +
          sortedHsmOps.map(function(op) { return '<option value="' + op + '"' + ((cfg.operation || 'armAway') === op ? ' selected' : '') + '>' + esc(stateValueLabel(op)) + '</option>'; }).join('') +
        '</select></div>';
      } else if (curActType === 'setVariable') {
        var svSc = (cfg.scope || 'local') === 'global' ? 'global' : 'local';
        var svPool = svSc === 'global' ? getSortedHubVars() : getDocLocalVars();
        var svOp = cfg.operation || 'set';
        var svOpsList = [
          ['add', 'Add (+ Math)'],
          ['fromDevice', 'Capture Device Attribute'],
          ['fromVariable', 'Copy From Variable'],
          ['set', 'Set Value'],
          ['subtract', 'Subtract (- Math)'],
          ['toggle', 'Toggle Boolean']
        ];
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Variable Scope</label><select id="insVarScope" class="hfb-input">' +
            '<option value="global"' + (svSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
            '<option value="local"' + (svSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Target Variable</label><select id="insVarName" class="hfb-input">' +
            '<option value="">-- Select Variable --</option>' +
            svPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.type + ')') + '</option>'; }).join('') +
          '</select></div></div>' +
          '<div style="margin-bottom:8px;"><button type="button" id="insOpenVarsModalBtn" class="hfb-btn w-full" style="font-size:0.875rem;padding:5px 10px;"><i class="fa-regular fa-brackets-curly"></i> Manage Flow Local &amp; Global Variables...</button></div>' +
          '<div class="hfb-field"><label>Operation</label><select id="insVarOp" class="hfb-input">' +
            svOpsList.map(function(p) { return '<option value="' + p[0] + '"' + (svOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select></div>';
        if (svOp === 'fromVariable') {
          var srcSc = (cfg.sourceScope || 'local') === 'global' ? 'global' : 'local';
          var srcPool = srcSc === 'global' ? getSortedHubVars() : getDocLocalVars();
          specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<div class="hfb-field"><label>Source Scope</label><select id="insSrcScope" class="hfb-input">' +
              '<option value="global"' + (srcSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (srcSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select></div>' +
            '<div class="hfb-field"><label>Source Variable</label><select id="insSrcVar" class="hfb-input">' +
              '<option value="">-- Select --</option>' +
              srcPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.sourceVarName === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
            '</select></div></div>';
        } else if (svOp === 'fromDevice') {
          var sDevs = sortByAlphaLabel(state.devices || [], function(d) { return d.name; });
          var svDevAttrs = getDevicesUnionAttributes(cfg.sourceDeviceId);
          if (cfg.sourceAttribute && svDevAttrs.indexOf(cfg.sourceAttribute) === -1) svDevAttrs = sortByAlphaLabel(svDevAttrs.concat([cfg.sourceAttribute]), function(x) { return x; });
          specificHtml += '<div class="hfb-field"><label>Source Device</label><select id="insSrcDev" class="hfb-input">' +
              '<option value=""' + (!cfg.sourceDeviceId ? ' selected' : '') + '>-- Select Device --</option>' +
              sDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.sourceDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select></div>' +
            '<div class="hfb-field"><label>Attribute</label><select id="insSrcAttr" class="hfb-input">' +
              svDevAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + ((cfg.sourceAttribute || svDevAttrs[0] || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div>';
        } else if (svOp === 'set' && getVarDataType(svSc, cfg.varName) === 'boolean') {
          var svBoolV = String(cfg.value) === 'true' ? 'true' : 'false';
          specificHtml += '<div class="hfb-field"><label>Boolean Value</label><select id="insValTxt" class="hfb-input"><option value="false"' + (svBoolV !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (svBoolV === 'true' ? ' selected' : '') + '>true</option></select></div>';
        } else if (svOp !== 'toggle') {
          specificHtml += '<div class="hfb-field"><label>' + (svOp === 'add' || svOp === 'subtract' ? 'Amount (Number)' : 'Value (Supports %device%, %value%, %varName%)') + '</label>' +
            '<input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : (svOp === 'add' || svOp === 'subtract' ? '1' : '')) + '"></div>';
        }
      } else if (curActType === 'runFlow') {
        var rSys = cfg.targetType || 'flow';
        var rOpCur = cfg.operation || 'run';
        var rTargetNoun = (rSys === 'ruleMachine') ? 'Rule' : 'Flow';
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Target Type</label><select id="insFlowTargetType" class="hfb-input">' +
            '<option value="flow"' + (rSys !== 'ruleMachine' ? ' selected' : '') + '>Hub Flow Builder Flow</option>' +
            '<option value="ruleMachine"' + (rSys === 'ruleMachine' ? ' selected' : '') + '>Rule Machine Rule</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Command</label><select id="insFlowOp" class="hfb-input">' +
            '<option value="pause"' + (rOpCur === 'pause' ? ' selected' : '') + '>Pause ' + rTargetNoun + '</option>' +
            '<option value="resume"' + (rOpCur === 'resume' ? ' selected' : '') + '>Resume ' + rTargetNoun + '</option>' +
            '<option value="run"' + (rOpCur === 'run' ? ' selected' : '') + '>Run ' + rTargetNoun + ' Actions</option>' +
            '<option value="stop"' + (rOpCur === 'stop' || rOpCur === 'cancelWaits' ? ' selected' : '') + '>Stop / Cancel Waits</option>' +
          '</select></div></div>';
        if (rSys === 'ruleMachine') {
          var rmList = sortByAlphaLabel(state.rmRules || [], function(r) { return r.name; });
          specificHtml += '<div class="hfb-field"><label>Target Rule Machine Rule</label>' +
            (rmList.length > 0
              ? ('<select id="insTargetFlow" class="hfb-input"><option value="">-- Select RM Rule --</option>' +
                  rmList.map(function(r) { return '<option value="' + r.id + '" data-rmver="' + esc(r.rmVersion || '5.0') + '"' + (Number(cfg.targetFlowId) === Number(r.id) ? ' selected' : '') + '>' + esc(r.name + ' (RM ' + (r.rmVersion || '5.0') + ')') + '</option>'; }).join('') +
                 '</select>')
              : ('<input id="insTargetFlow" type="number" min="1" class="hfb-input" placeholder="Rule Machine App ID" value="' + (cfg.targetFlowId || '') + '">')) +
          '</div>';
        } else {
          var otherRules = sortByAlphaLabel((state.flows || []).filter(function(r) { return rOpCur !== 'run' || Number(r.id) !== Number(state.activeFlowId); }), function(r) { return r.name; });
          specificHtml += '<div class="hfb-field"><label>Target Flow</label><select id="insTargetFlow" class="hfb-input">' +
            '<option value="">-- Select Flow --</option>' +
            otherRules.map(function(r) { return '<option value="' + r.id + '"' + (Number(cfg.targetFlowId) === Number(r.id) ? ' selected' : '') + '>' + esc(r.name) + '</option>'; }).join('') +
          '</select></div>' +
          (rOpCur === 'run' ? '<div class="hfb-field"><label><input type="checkbox" id="insBypassConds"' + (cfg.bypassConditions ? ' checked' : '') + '> Bypass target Required Expression Gate</label></div>' : '');
        }
''' + "\n" + '''
      } else if (curActType === 'cancelPendingWaits') {
        var otherWaitRules = sortByAlphaLabel((state.flows || []).filter(function(r) { return Number(r.id) !== Number(state.activeFlowId); }), function(r) { return r.name; });
        var allRuleOpts = '<option value="">This Flow (Self)</option>' +
          otherWaitRules.map(function(r) {
            return '<option value="' + r.id + '"' + (Number(cfg.targetFlowId) === Number(r.id) ? ' selected' : '') + '>' + esc(r.name) + '</option>';
          }).join('');
        specificHtml += '<div class="hfb-field"><label>Target Flow</label><select id="insTargetFlow" class="hfb-input">' + allRuleOpts + '</select></div>';
      } else if (curActType === 'setLevel') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Dimmer Level (0..100%)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : 100) + '"></div>' +
          '<div class="hfb-field"><label>Fade Duration Seconds (Optional)</label><input id="insDur" type="number" min="0" step="0.5" class="hfb-input" value="' + (cfg.duration !== undefined ? cfg.duration : '') + '"></div></div>' +
          '<div class="hfb-field"><label>Or Level From Number Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div>';
      } else if (curActType === 'adjustLevel') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Brightness Delta (-100..+100%)</label><input id="insDelta" type="number" min="-100" max="100" class="hfb-input" value="' + (cfg.delta !== undefined ? cfg.delta : 10) + '"></div>' +
          '<div class="hfb-field"><label>Fade Duration Seconds (Optional)</label><input id="insDur" type="number" min="0" step="0.5" class="hfb-input" value="' + (cfg.duration !== undefined ? cfg.duration : '') + '"></div></div>' +
          '<div class="hfb-field"><label>Or Delta From Number Variable</label>' + renderNumberVarRefSelectHtml('insDeltaVar', cfg.deltaVar) + '</div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insWrapLvl"' + (cfg.wrap ? ' checked' : '') + '> Wrap around 0% / 100%</label></div>';
      } else if (curActType === 'startLevelChange') {
        specificHtml += '<div class="hfb-field"><label>Dimmer Change Direction</label><select id="insLevelDir" class="hfb-input">' +
          '<option value="down"' + (cfg.direction === 'down' ? ' selected' : '') + '>Down (Lower Brightness)</option>' +
          '<option value="up"' + (cfg.direction !== 'down' ? ' selected' : '') + '>Up (Raise Brightness)</option>' +
        '</select></div>';
      } else if (curActType === 'controlGarageDoor' || curActType === 'controlValve') {
        specificHtml += '<div class="hfb-field"><label>Command</label><select id="insDevCmd" class="hfb-input">' +
          '<option value="close"' + (cfg.command === 'close' ? ' selected' : '') + '>Close</option>' +
          '<option value="open"' + (cfg.command !== 'close' ? ' selected' : '') + '>Open</option>' +
        '</select></div>';
      } else if (curActType === 'controlSiren') {
        var sirenOpts = [['both', 'Both (Siren & Strobe)'], ['off', 'Off'], ['siren', 'Siren Only'], ['strobe', 'Strobe Only']];
        specificHtml += '<div class="hfb-field"><label>Alarm Command</label><select id="insDevCmd" class="hfb-input">' +
          sirenOpts.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.command || 'both') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
        '</select></div>';
      } else if (curActType === 'playChime') {
        var chimeOpts = getDevicesJsonMapAttr(cfg.deviceIds, 'soundEffects');
        if (chimeOpts.length > 0) {
          var curSndNum = Number(cfg.soundNumber || chimeOpts[0].id || 1);
          specificHtml += '<div class="hfb-field"><label>Sound / Tone</label><select id="insSoundNum" class="hfb-input">' +
            chimeOpts.map(function(e) { return '<option value="' + e.id + '"' + (curSndNum === e.id ? ' selected' : '') + '>' + esc(e.label) + '</option>'; }).join('') +
          '</select></div>';
        } else {
          specificHtml += '<div class="hfb-field"><label>Sound / Tone Number</label><input id="insSoundNum" type="number" min="1" max="99" class="hfb-input" value="' + (cfg.soundNumber || 1) + '"></div>';
        }
      } else if (curActType === 'setShadePosition') {
        specificHtml += '<div class="hfb-field"><label>Shade Position (0..100%)</label><input id="insPos" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.position !== undefined ? cfg.position : 50) + '"></div>' +
          '<div class="hfb-field"><label>Or Position From Number Variable</label>' + renderNumberVarRefSelectHtml('insPosVar', cfg.positionVar) + '</div>';
      } else if (curActType === 'setFanSpeed') {
        var fanSpeeds = getDevicesJsonListAttr(cfg.deviceIds, 'supportedFanSpeeds', ['auto','cycle','low','medium-low','medium','medium-high','high','on','off']);
        if (cfg.speed && fanSpeeds.indexOf(cfg.speed) === -1) fanSpeeds = sortByAlphaLabel(fanSpeeds.concat([cfg.speed]), humanizeCamel);
        specificHtml += '<div class="hfb-field"><label>Fan Speed</label><select id="insFanSpeed" class="hfb-input">' +
          fanSpeeds.map(function(s) { return '<option value="' + esc(s) + '"' + ((cfg.speed || fanSpeeds[0] || 'auto') === s ? ' selected' : '') + '>' + esc(humanizeCamel(s)) + '</option>'; }).join('') +
        '</select></div>';
      } else if (curActType === 'controlThermostat') {
        var supThermModes = getDevicesJsonListAttr(cfg.deviceIds, 'supportedThermostatModes', ['auto','cool','emergency heat','heat','off']);
        if (cfg.thermostatMode && supThermModes.indexOf(cfg.thermostatMode) === -1) supThermModes = sortByAlphaLabel(supThermModes.concat([cfg.thermostatMode]), humanizeCamel);
        var supFanModes = getDevicesJsonListAttr(cfg.deviceIds, 'supportedThermostatFanModes', ['auto','circulate','on']);
        if (cfg.fanMode && supFanModes.indexOf(cfg.fanMode) === -1) supFanModes = sortByAlphaLabel(supFanModes.concat([cfg.fanMode]), humanizeCamel);
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Thermostat Mode</label><select id="insThermMode" class="hfb-input">' +
            [''].concat(supThermModes).map(function(m) { return '<option value="' + esc(m) + '"' + ((cfg.thermostatMode || '') === m ? ' selected' : '') + '>' + esc(m ? humanizeCamel(m) : '(Unchanged)') + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Fan Mode</label><select id="insThermFan" class="hfb-input">' +
            [''].concat(supFanModes).map(function(m) { return '<option value="' + esc(m) + '"' + ((cfg.fanMode || '') === m ? ' selected' : '') + '>' + esc(m ? humanizeCamel(m) : '(Unchanged)') + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Heat Setpoint</label><input id="insHeatSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.heatingSetpoint !== undefined && cfg.heatingSetpoint !== null ? cfg.heatingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Cool Setpoint</label><input id="insCoolSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.coolingSetpoint !== undefined && cfg.coolingSetpoint !== null ? cfg.coolingSetpoint : '') + '"></div>' +
        '</div>' +
        '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Heat Setpoint Variable</label>' + renderNumberVarRefSelectHtml('insHeatSpVar', cfg.heatingSetpointVar) + '</div>' +
          '<div class="hfb-field"><label>Cool Setpoint Variable</label>' + renderNumberVarRefSelectHtml('insCoolSpVar', cfg.coolingSetpointVar) + '</div>' +
        '</div>' +
        '<div class="hfb-field"><label>EcoMode Setpoint Offset (±°, Optional)</label><input id="insEcoOffset" type="number" step="0.5" class="hfb-input" value="' + (cfg.ecoOffset !== undefined && cfg.ecoOffset !== null ? cfg.ecoOffset : '') + '"></div>';
      } else if (curActType === 'pushButton') {
        var btnCmdOpts = getDeviceSupportedButtonEvents(cfg.deviceIds, true);
        if (cfg.action && btnCmdOpts.indexOf(cfg.action) === -1) btnCmdOpts = sortByAlphaLabel(btnCmdOpts.concat([cfg.action]), humanizeCamel);
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Button Command</label><select id="insBtnAct" class="hfb-input">' +
            btnCmdOpts.map(function(a) { return '<option value="' + a + '"' + ((cfg.action || btnCmdOpts[0] || 'push') === a ? ' selected' : '') + '>' + esc(humanizeCamel(a)) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Button</label>' + renderButtonNumberSelectHtml('id="insBtnNum"', cfg.deviceIds, cfg.buttonNumber || 1, false) + '</div>' +
        '</div>';
      } else if (curActType === 'captureDevices') {
        specificHtml += '<div class="hfb-field"><label>Snapshot Slot Name</label><input id="insSlot" type="text" class="hfb-input" value="' + esc(cfg.slot || 'default') + '"></div>';
      } else if (curActType === 'restoreDevices') {
        var capSlots = getFlowCaptureSlots();
        var curSlot = cfg.slot || 'default';
        var isCustomSlot = (capSlots.indexOf(curSlot) === -1);
        specificHtml += '<div class="hfb-field"><label>Snapshot Slot</label><select id="insSlotPick" class="hfb-input">' +
          capSlots.map(function(sl) { return '<option value="' + esc(sl) + '"' + (!isCustomSlot && curSlot === sl ? ' selected' : '') + '>' + esc(sl) + '</option>'; }).join('') +
          '<option value="__custom__"' + (isCustomSlot ? ' selected' : '') + '>Custom slot name...</option>' +
        '</select></div>' +
        (isCustomSlot ? '<div class="hfb-field"><label>Custom Slot Name</label><input id="insSlot" type="text" class="hfb-input" value="' + esc(curSlot) + '"></div>' : '');
      } else if (curActType === 'repeatAction') {
        cfg.stopWhen = cfg.stopWhen || { operator: 'all', conditions: [] };
        cfg.stopWhen.conditions = cfg.stopWhen.conditions || [];
        var hasLoopEdge = ((state.doc && state.doc.edges) || []).some(function(e) { return e.from === node.id && e.port === 'loop'; });
        var isLoopMode = Boolean(cfg.useLoopPort || hasLoopEdge);
        if (!isLoopMode) {
          cfg.action = cfg.action || { type: 'toggle', config: { deviceIds: defaultDeviceIdsForCap('Switch') } };
          cfg.action.config = cfg.action.config || {};
        }
        var innerTypes = sortByAlphaLabel(['adjustColorTemperature','adjustLevel','turnOn','turnOff','toggle','setCircadianCT','setLevel','sendNotification','speak'], actionTypeLabel);
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Minutes</label><input id="insMin" type="number" min="0" class="hfb-input" value="' + (cfg.minutes || 0) + '"></div>' +
          '<div class="hfb-field"><label>Seconds</label><input id="insSec" type="number" min="0" class="hfb-input" value="' + (cfg.seconds !== undefined ? cfg.seconds : 30) + '"></div>' +
          '<div class="hfb-field"><label>±Jitter (s)</label><input id="insJitterSec" type="number" min="0" class="hfb-input" value="' + (cfg.randomJitterSeconds || '') + '"></div>' +
          '<div class="hfb-field"><label>Max (0=Inf)</label><input id="insMaxIter" type="number" min="0" class="hfb-input" value="' + (cfg.maxIterations || 0) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Repeat Mode</label><select id="insRepMode" class="hfb-input">' +
          '<option value="single"' + (!isLoopMode ? ' selected' : '') + '>Single Embedded Action</option>' +
          '<option value="loop"' + (isLoopMode ? ' selected' : '') + '>Multi-Step Subgraph (LOOP Branch Port)</option>' +
        '</select></div>' +
        (isLoopMode
          ? '<div class="hfb-field"><div style="font-size:0.875rem;color:var(--hfb-muted);">Connect repeated steps to this node&rsquo;s <strong>LOOP</strong> output port on the canvas; steps on <strong>Next</strong> run after the repeat completes.</div></div>'
          : ('<div class="hfb-cond-card"><div class="font-bold">Repeated Action</div>' +
              '<select id="insRepActType" class="hfb-input">' +
                innerTypes.map(function(it) { return '<option value="' + it + '"' + (((cfg.action && cfg.action.type) || 'toggle') === it ? ' selected' : '') + '>' + esc(actionTypeLabel(it)) + '</option>'; }).join('') +
              '</select>' +
              renderDevicePickerHtml('rep_inner_devs', (cfg.action && cfg.action.config && cfg.action.config.deviceIds) || [], capFilterForStep((cfg.action && cfg.action.type) || 'toggle')) +
              ((cfg.action && (cfg.action.type === 'sendNotification' || cfg.action.type === 'speak'))
                ? '<input id="insRepMsg" type="text" class="hfb-input" placeholder="Message..." value="' + esc((cfg.action.config && cfg.action.config.message) || '') + '">'
                : ((cfg.action && cfg.action.type === 'setLevel') ? '<input id="insRepLvl" type="number" min="0" max="100" class="hfb-input" placeholder="Level %" value="' + ((cfg.action.config && cfg.action.config.level !== undefined) ? cfg.action.config.level : 100) + '">' : '')) +
            '</div>')) +
        '<div class="hfb-field"><label>Stop Repeat When Conditions True</label><div id="insRepStopConds">' + renderConditionGroupEditorHtml(cfg.stopWhen, 'rep_stop') + '</div></div>';
''' + "\n" + '''
      } else if (curActType === 'setVolume') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Mute Option</label><select id="insMuteOp" class="hfb-input">' +
            '<option value=""' + (!cfg.mute ? ' selected' : '') + '>Set Volume Only</option>' +
            '<option value="mute"' + (cfg.mute === 'mute' ? ' selected' : '') + '>Mute Speaker</option>' +
            '<option value="unmute"' + (cfg.mute === 'unmute' ? ' selected' : '') + '>Unmute &amp; Set Volume</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Speaker Volume (0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined ? cfg.volume : 50) + '"></div></div>' +
          '<div class="hfb-field"><label>Or Volume From Number Variable</label>' + renderNumberVarRefSelectHtml('insVolVar', cfg.volumeVar) + '</div>';
      } else if (curActType === 'setColor') {
        var curColMode = cfg.mode || 'custom';
        var curH = Number(cfg.hue !== undefined ? cfg.hue : 11);
        var curS = Number(cfg.saturation !== undefined ? cfg.saturation : 100);
        var matchedPreset = NAMED_COLOR_PRESETS.find(function(p) { return p[2] === curH && p[3] === curS; });
        var curPresetKey = matchedPreset ? matchedPreset[0] : 'custom';
        specificHtml += '<div class="hfb-field"><label>Color Mode</label><select id="insColorMode" class="hfb-input">' +
          '<option value="custom"' + (curColMode === 'custom' ? ' selected' : '') + '>Custom / Named Color</option>' +
          '<option value="random"' + (curColMode === 'random' ? ' selected' : '') + '>Random Color</option>' +
          '<option value="stepHue"' + (curColMode === 'stepHue' || curColMode === 'stephue' ? ' selected' : '') + '>Step Hue (±Delta)</option>' +
          '<option value="toggle"' + (curColMode === 'toggle' ? ' selected' : '') + '>Toggle Color (Off if already matching)</option>' +
        '</select></div>' +
        ((curColMode === 'stepHue' || curColMode === 'stephue')
          ? ('<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><div class="hfb-field"><label>Hue Delta (-100..+100)</label><input id="insDeltaHue" type="number" min="-100" max="100" class="hfb-input" value="' + (cfg.deltaHue !== undefined ? cfg.deltaHue : 5) + '"></div><div class="hfb-field"><label>Saturation (0-100)</label><input id="insSat" type="number" min="0" max="100" class="hfb-input" value="' + curS + '"></div></div>')
          : ((curColMode !== 'random'
              ? ('<div class="hfb-field"><label>Color Preset</label><select id="insColorPreset" class="hfb-input">' +
                  '<option value="custom"' + (curPresetKey === 'custom' ? ' selected' : '') + '>Custom Hue &amp; Saturation</option>' +
                  NAMED_COLOR_PRESETS.map(function(p) { return '<option value="' + p[0] + '"' + (curPresetKey === p[0] ? ' selected' : '') + '>' + esc(p[1] + ' (H:' + p[2] + ', S:' + p[3] + ')') + '</option>'; }).join('') +
                '</select></div>')
              : '') +
            '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
              '<div class="hfb-field"><label>Hue (0-100)</label><input id="insHue" type="number" min="0" max="100" class="hfb-input" value="' + curH + '"' + (curColMode === 'random' ? ' disabled' : '') + '></div>' +
              '<div class="hfb-field"><label>Saturation (0-100)</label><input id="insSat" type="number" min="0" max="100" class="hfb-input" value="' + curS + '"' + (curColMode === 'random' ? ' disabled' : '') + '></div>' +
              '<div class="hfb-field"><label>Level (0-100)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : 40) + '"></div></div>' +
              '<div class="hfb-field"><label>Or Level From Number Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div>'));
      } else if (curActType === 'setColorTemperature') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Color Temperature (Kelvin)</label><input id="insCt" type="number" class="hfb-input" value="' + (cfg.colorTemperature || 2700) + '"></div>' +
          '<div class="hfb-field"><label>Dimmer Level (Optional)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : '') + '"></div></div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>CT From Variable</label>' + renderNumberVarRefSelectHtml('insCtVar', cfg.ctVar) + '</div>' +
          '<div class="hfb-field"><label>Level From Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div></div>';
      } else if (curActType === 'adjustColorTemperature') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>CT Delta (±Kelvin)</label><input id="insDelta" type="number" min="-5000" max="5000" step="50" class="hfb-input" value="' + (cfg.delta !== undefined ? cfg.delta : 200) + '"></div>' +
          '<div class="hfb-field"><label>Min CT (K)</label><input id="insMinCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.minCT || 1800) + '"></div>' +
          '<div class="hfb-field"><label>Max CT (K)</label><input id="insMaxCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.maxCT || 6500) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Or Delta From Number Variable</label>' + renderNumberVarRefSelectHtml('insDeltaVar', cfg.deltaVar) + '</div>';
      } else if (curActType === 'setCircadianCT') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Night / Warm CT (K)</label><input id="insMinCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.minCT || 2700) + '"></div>' +
          '<div class="hfb-field"><label>Solar Noon / Cool CT (K)</label><input id="insMaxCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.maxCT || 5500) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insCircBri"' + (cfg.adjustBrightness ? ' checked' : '') + '> Also scale dimmer brightness along solar curve</label></div>' +
        '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Min Brightness (%)</label><input id="insMinLvl" type="number" min="1" max="100" class="hfb-input" value="' + (cfg.minLevel !== undefined ? cfg.minLevel : 30) + '"></div>' +
          '<div class="hfb-field"><label>Max Brightness (%)</label><input id="insMaxLvl" type="number" min="1" max="100" class="hfb-input" value="' + (cfg.maxLevel !== undefined ? cfg.maxLevel : 100) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insCircOnlyOn"' + (cfg.onlyWhenOn !== false ? ' checked' : '') + '> Only update lights currently turned On</label></div>';
      } else if (curActType === 'pingHost') {
        var pingSc = (cfg.resultScope || 'local') === 'global' ? 'global' : 'local';
        var pingPool = pingSc === 'global' ? getSortedHubVars() : getDocLocalVars();
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 90px;gap:8px;">' +
          '<div class="hfb-field"><label>Host or IP Address</label><input id="insPingHost" type="text" class="hfb-input" placeholder="e.g. 192.168.1.1" value="' + esc(cfg.host || '') + '"></div>' +
          '<div class="hfb-field"><label>Count (1..5)</label><input id="insPingCnt" type="number" min="1" max="5" class="hfb-input" value="' + (cfg.count || 3) + '"></div>' +
        '</div>' +
        '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Store Metric</label><select id="insPingField" class="hfb-input">' +
            '<option value="packetLoss"' + (cfg.resultField !== 'rttAvg' ? ' selected' : '') + '>Packet Loss %</option>' +
            '<option value="rttAvg"' + (cfg.resultField === 'rttAvg' ? ' selected' : '') + '>Avg RTT (ms)</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Scope</label><select id="insPingScope" class="hfb-input">' +
            '<option value="global"' + (pingSc === 'global' ? ' selected' : '') + '>Global Var</option>' +
            '<option value="local"' + (pingSc !== 'global' ? ' selected' : '') + '>Local Var</option>' +
          '</select></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Variable (Optional)</label><select id="insPingVar" class="hfb-input"><option value="">(None)</option>' +
          pingPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.resultVar === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
        '</select></div>';
      } else if (curActType === 'setLightEffect') {
        var lightEffOpts = getDevicesJsonMapAttr(cfg.deviceIds, 'lightEffects');
        if (lightEffOpts.length > 0) {
          var curEffId = Number(cfg.effectId || lightEffOpts[0].id || 1);
          specificHtml += '<div class="hfb-field"><label>Light Effect</label><select id="insEffectId" class="hfb-input">' +
            lightEffOpts.map(function(e) { return '<option value="' + e.id + '"' + (curEffId === e.id ? ' selected' : '') + '>' + esc(e.label) + '</option>'; }).join('') +
          '</select></div>';
        } else {
          specificHtml += '<div class="hfb-field"><label>Light Effect ID</label><input id="insEffectId" type="number" min="1" max="999" class="hfb-input" value="' + (cfg.effectId || 1) + '"></div>';
        }
      } else if (curActType === 'controlPlayer') {
        var pCmds = sortByAlphaLabel(['mute','nextTrack','pause','play','playTrack','previousTrack','setVolume','stop','toggleMuteUnmute','togglePlayPause','unmute','volumeDown','volumeUp'], humanizeCamel);
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Media Command</label><select id="insDevCmd" class="hfb-input">' +
            pCmds.map(function(c) { return '<option value="' + c + '"' + ((cfg.command || 'play') === c ? ' selected' : '') + '>' + esc(humanizeCamel(c)) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Volume (Optional 0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined && cfg.volume !== null ? cfg.volume : '') + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Track URI / URL (For Play Track)</label><input id="insTrackUri" type="text" class="hfb-input" value="' + esc(cfg.trackUri || '') + '"></div>';
      } else if (curActType === 'sendNotification' || curActType === 'speak') {
        specificHtml += '<div class="hfb-field"><label>Message <span style="font-weight:400;color:var(--hfb-muted);font-size:0.75rem;">(Supports %device%, %value%, %date%, %time%, %varName%)</span></label><textarea id="insMsg" rows="3" class="hfb-input">' + esc(cfg.message || '') + '</textarea></div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insRandomPick"' + (cfg.randomPick ? ' checked' : '') + '> Pick random message separated by &ldquo;;&rdquo;</label></div>';
        if (curActType === 'speak') {
          specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Speaker Volume (0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined && cfg.volume !== null ? cfg.volume : '') + '"></div>' +
            '<div class="hfb-field"><label>Or Volume Variable</label>' + renderNumberVarRefSelectHtml('insVolVar', cfg.volumeVar) + '</div></div>';
        }
      } else if (curActType === 'customCommand') {
        var cmdSpecs = getDevicesCommandSpecs(cfg.deviceIds);
        if (cmdSpecs.length > 0) {
          var curCmdName = cfg.command || cmdSpecs[0].name;
          var matchedSpec = cmdSpecs.find(function(cs) { return cs.name === curCmdName; });
          var isCustomCmd = Boolean(curCmdName && !matchedSpec);
          specificHtml += '<div class="hfb-field"><label>Device Command</label><select id="insDevCmdPick" class="hfb-input">' +
            cmdSpecs.map(function(cs) {
              var pSig = cs.params.length > 0 ? (' (' + cs.params.map(function(p) { return p.type || 'STRING'; }).join(', ') + ')') : '';
              return '<option value="' + esc(cs.name) + '"' + (!isCustomCmd && curCmdName === cs.name ? ' selected' : '') + '>' + esc(cs.name + pSig) + '</option>';
            }).join('') +
            '<option value="__custom__"' + (isCustomCmd ? ' selected' : '') + '>Custom command name...</option>' +
          '</select></div>';
          if (isCustomCmd) {
            var fbParamsCsv = Array.isArray(cfg.parameters) ? cfg.parameters.map(function(p) { return (p && typeof p === 'object') ? String(p.value !== undefined ? p.value : '') : String(p !== undefined ? p : ''); }).join(', ') : '';
            specificHtml += '<div class="hfb-field"><label>Custom Command Name</label><input id="insDevCmd" type="text" class="hfb-input" value="' + esc(curCmdName) + '"></div>' +
              '<div class="hfb-field"><label>Parameters (Optional, comma-separated)</label><input id="insCustomParams" type="text" class="hfb-input" value="' + esc(fbParamsCsv) + '"></div>';
          } else {
            if (!cfg.command) cfg.command = curCmdName;
            var spParams = matchedSpec ? matchedSpec.params : [];
            if (spParams.length === 0) {
              specificHtml += '<div style="font-size:0.875rem;color:var(--hfb-muted);margin-bottom:6px;">No parameters required for <code>' + esc(curCmdName) + '()</code>.</div>';
            } else {
              var curPArr = Array.isArray(cfg.parameters) ? cfg.parameters : [];
              spParams.forEach(function(ps, pIdx) {
                var pType = String(ps.type || 'STRING').toUpperCase();
                var pRaw = curPArr[pIdx];
                var pVal = (pRaw && typeof pRaw === 'object') ? (pRaw.value !== undefined ? pRaw.value : '') : (pRaw !== undefined ? pRaw : '');
                var pLbl = (ps.name || ('Parameter #' + (pIdx + 1))) + ' (' + pType + ')';
                if (Array.isArray(ps.constraints) && ps.constraints.length > 0) {
                  var cOpts = sortByAlphaLabel(ps.constraints.map(String), function(x) { return x; });
                  specificHtml += '<div class="hfb-field"><label>' + esc(pLbl) + '</label><select class="hfb-input" data-cmd-pidx="' + pIdx + '" data-cmd-ptype="ENUM">' +
                    cOpts.map(function(co) { return '<option value="' + esc(co) + '"' + (String(pVal) === co ? ' selected' : '') + '>' + esc(co) + '</option>'; }).join('') +
                  '</select></div>';
                } else if (pType === 'NUMBER') {
                  specificHtml += '<div class="hfb-field"><label>' + esc(pLbl) + '</label><input type="number" step="any" class="hfb-input" data-cmd-pidx="' + pIdx + '" data-cmd-ptype="NUMBER" value="' + esc(pVal) + '"></div>';
                } else {
                  specificHtml += '<div class="hfb-field"><label>' + esc(pLbl) + '</label><input type="text" class="hfb-input" data-cmd-pidx="' + pIdx + '" data-cmd-ptype="' + esc(pType) + '" value="' + esc(pVal) + '"></div>';
                }
              });
            }
          }
        } else {
          var curParamsCsv = Array.isArray(cfg.parameters) ? cfg.parameters.map(function(p) { return (p && typeof p === 'object') ? String(p.value !== undefined ? p.value : '') : String(p !== undefined ? p : ''); }).join(', ') : '';
          specificHtml += '<div class="hfb-field"><label>Device Command Name</label><input id="insDevCmd" type="text" class="hfb-input" placeholder="e.g. refresh, configure, setEffect" value="' + esc(cfg.command || '') + '"></div>' +
            '<div class="hfb-field"><label>Parameters (Optional, comma-separated)</label><input id="insCustomParams" type="text" class="hfb-input" placeholder="Leave blank for no parameters" value="' + esc(curParamsCsv) + '"></div>';
        }
      } else if (curActType === 'httpRequest') {
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:120px 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Method</label><select id="insHttpMethod" class="hfb-input">' +
            ['GET','POST','PUT'].map(function(m) { return '<option value="' + m + '"' + (String(cfg.method || 'GET').toUpperCase() === m ? ' selected' : '') + '>' + m + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>URL</label><input id="insHttpUrl" type="text" class="hfb-input" placeholder="http://..." value="' + esc(cfg.url || '') + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Body (Optional, for POST / PUT)</label><textarea id="insHttpBody" rows="3" class="hfb-input">' + esc(cfg.body || '') + '</textarea></div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insHttpIgnoreSsl"' + (cfg.ignoreSSLIssues ? ' checked' : '') + '> Ignore Self-Signed TLS / SSL Certificate Issues (LAN HTTPS)</label></div>';
      } else if (curActType === 'appendToFile') {
        specificHtml += '<div class="hfb-field"><label>Hubitat Local File Name</label><input id="insFileName" type="text" class="hfb-input" placeholder="e.g. alerts.txt" value="' + esc(cfg.fileName || 'alerts.txt') + '"></div>' +
          '<div class="hfb-field"><label>Line Text <span style="font-weight:400;color:var(--hfb-muted);font-size:0.75rem;">(Supports %date%, %time%, %device%, %value%, %lowBatterySummary%, %inactiveDevicesSummary%)</span></label><textarea id="insMsg" rows="3" class="hfb-input">' + esc(cfg.message || cfg.text || '%date% %time% - %device%: %value%') + '</textarea></div>';
      } else if (curActType === 'mirrorDevices') {
        var mSortedDevs = sortByAlphaLabel(state.devices || [], function(d) { return d.name; });
        specificHtml += '<div class="hfb-field"><label>Source Device</label><select id="insSrcDev" class="hfb-input">' +
          '<option value=""' + (!cfg.sourceDeviceId ? ' selected' : '') + '>Triggering Device (Bidirectional / Event Source)</option>' +
          mSortedDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.sourceDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
        '</select></div>' +
        '<div class="hfb-compact-checks" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:0.875rem;">' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirSw"' + (cfg.syncSwitch !== false ? ' checked' : '') + '> <span>Sync Switch On/Off</span></label>' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirOff"' + (cfg.forwardOff !== false ? ' checked' : '') + '> <span>Forward Off</span></label>' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirLvl"' + (cfg.syncLevel !== false ? ' checked' : '') + '> <span>Sync Dimmer Level</span></label>' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirCt"' + (cfg.syncColorTemperature ? ' checked' : '') + '> <span>Sync Color Temp</span></label>' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirCol"' + (cfg.syncColor ? ' checked' : '') + '> <span>Sync RGB Color</span></label>' +
          '<label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" id="insMirLck"' + (cfg.syncLock ? ' checked' : '') + '> <span>Sync Lock State</span></label>' +
        '</div>';
      } else if (curActType === 'syncThermostatSensors') {
        var thermWrapDevs = sortByAlphaLabel((state.devices || []).filter(function(d) {
          return Array.isArray(d.capabilities) && (d.capabilities.indexOf('Thermostat') !== -1 || Number(d.id) === Number(cfg.wrapperDeviceId));
        }), function(d) { return d.name; });
        specificHtml += '<div class="hfb-field"><label>Remote Temperature Sensors (Averaged)</label>' + renderDevicePickerHtml('therm_sensor_devs', cfg.sensorDeviceIds || [], 'TemperatureMeasurement') + '</div>' +
        '<div class="hfb-field"><label>Virtual Thermostat Wrapper Device (Optional)</label><select id="insWrapperDev" class="hfb-input">' +
          '<option value=""' + (!cfg.wrapperDeviceId ? ' selected' : '') + '>(None)</option>' +
          thermWrapDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.wrapperDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
        '</select></div>' +
        '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Target Heat°</label><input id="insTargetHeatSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.targetHeatingSetpoint !== undefined && cfg.targetHeatingSetpoint !== null ? cfg.targetHeatingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Target Cool°</label><input id="insTargetCoolSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.targetCoolingSetpoint !== undefined && cfg.targetCoolingSetpoint !== null ? cfg.targetCoolingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Sensor Offset°</label><input id="insSensorOffset" type="number" step="0.5" class="hfb-input" value="' + (cfg.sensorOffset !== undefined ? cfg.sensorOffset : 0) + '"></div>' +
        '</div>';
      } else if (curActType === 'logMessage') {
        specificHtml += '<div class="hfb-field"><label>Log Level</label><select id="insLogLevel" class="hfb-input">' +
          ['debug', 'error', 'info', 'warn'].map(function(lv) { return '<option value="' + lv + '"' + ((cfg.level || 'info') === lv ? ' selected' : '') + '>' + lv.toUpperCase() + '</option>'; }).join('') +
        '</select></div>' +
        '<div class="hfb-field"><label>Log Message</label><textarea id="insMsg" rows="2" class="hfb-input">' + esc(cfg.message || '') + '</textarea></div>';
      }
''' + "\n" + '''
      if (['turnOn','turnOff','toggle','setLevel','setColor','setColorTemperature','setModeLighting'].indexOf(curActType) !== -1) {
        var supportsAutoOff = (curActType !== 'turnOff');
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:' + (supportsAutoOff ? '1fr 1fr' : '1fr') + ';gap:8px;">' +
          '<div class="hfb-field"><label>Delay Before Action (Sec, Opt)</label><input id="insActDelaySec" type="number" min="0" class="hfb-input" placeholder="0 (Immediate)" value="' + (cfg.delaySeconds ? cfg.delaySeconds : '') + '"></div>' +
          (supportsAutoOff ? '<div class="hfb-field"><label>Auto-Off After (Sec, Opt)</label><input id="insActAutoOffSec" type="number" min="0" class="hfb-input" placeholder="0 (Disabled)" value="' + (cfg.autoOffSeconds ? cfg.autoOffSeconds : '') + '"></div>' : '') +
        '</div>';
      }
      if (['turnOn','turnOff','toggle','setLevel','adjustLevel','adjustColorTemperature','setCircadianCT','startLevelChange','stopLevelChange','setColor','setColorTemperature','setModeLighting','lock','unlock','openShade','closeShade','setShadePosition','mirrorDevices','customCommand','restoreDevices'].indexOf(curActType) !== -1) {
        var supportsRandPick = (curActType !== 'restoreDevices');
        specificHtml += '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:' + (supportsRandPick ? '1fr 1fr' : '1fr') + ';gap:8px;">' +
          '<div class="hfb-field"><label>Metering (0..2000 ms, opt)</label><input id="insMeteringMs" type="number" min="0" max="2000" step="25" class="hfb-input" placeholder="0" value="' + (cfg.meteringMs !== undefined && cfg.meteringMs !== null && Number(cfg.meteringMs) > 0 ? cfg.meteringMs : '') + '"></div>' +
          (supportsRandPick ? '<div class="hfb-field"><label>Random Subset (0=All, opt)</label><input id="insRandPickCnt" type="number" min="0" max="100" class="hfb-input" placeholder="All devices" value="' + (cfg.randomPickCount !== undefined && cfg.randomPickCount !== null && Number(cfg.randomPickCount) > 0 ? cfg.randomPickCount : '') + '"></div>' : '') +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insSendTwice"' + (cfg.sendTwice ? ' checked' : '') + '> Send command twice (150 ms hardware retry)</label></div>';
      }
    }

    if (node.kind === 'action' || node.kind === 'wait') {
      var curNextEdgeTarget = getInspectorPortTarget('next');
      specificHtml += '<div class="hfb-field"><label>Next Step (Connect / Merge Path)</label>' +
        '<select id="insNextTargetSelect" class="hfb-input">' +
          renderPortTargetOptionsHtml(curNextEdgeTarget) +
        '</select></div>';
    }
''' + "\n" + '''
    bodyEl.innerHTML =
      '<div class="hfb-field"><label>Step Label</label><input id="insLabel" type="text" class="hfb-input" value="' + esc(node.label || '') + '"></div>' +
      specificHtml;

    document.getElementById('insLabel').oninput = function(e) { node.label = e.target.value; setDirty(true); renderCanvas(); };
    syncStepActionsFooter(node.id, node);

    var nextTgtSelEl = document.getElementById('insNextTargetSelect');
    if (nextTgtSelEl) {
      nextTgtSelEl.onchange = function(e) {
        setInspectorPortTarget('next', e.target.value);
      };
    }

    var trigCardOpEl = document.getElementById('insTrigCardOp');
    if (trigCardOpEl) {
      trigCardOpEl.onchange = function(e) {
        node.config.triggerOperator = (e.target.value === 'all') ? 'all' : 'any';
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }

    bodyEl.querySelectorAll('[data-trig-sub-idx]').forEach(function(tabBtn) {
      tabBtn.onclick = function() {
        state.activeTriggerSubIdx = Number(tabBtn.getAttribute('data-trig-sub-idx') || 0);
        openInspector(node.id);
      };
    });
    var addOrTrigBtn = document.getElementById('insAddOrTrigBtn');
    if (addOrTrigBtn) {
      addOrTrigBtn.onclick = function() {
        if (!Array.isArray(node.config.additionalTriggers)) node.config.additionalTriggers = [];
        var defDevs = defaultDeviceIdsForCap('Switch');
        node.config.additionalTriggers.push({
          id: 'or_' + Date.now().toString(36) + '_' + (node.config.additionalTriggers.length + 1),
          type: 'switch',
          config: { deviceIds: defDevs, event: 'on', matchMode: 'any', staysSeconds: 0 }
        });
        state.activeTriggerSubIdx = node.config.additionalTriggers.length;
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var remOrTrigBtn = document.getElementById('insRemOrTrigBtn');
    if (remOrTrigBtn) {
      remOrTrigBtn.onclick = function() {
        if (!Array.isArray(node.config.additionalTriggers) || node.config.additionalTriggers.length === 0) return;
        if (curTrigSubIdx === 0) {
          var prevCardOp = node.config.triggerOperator;
          var promoted = node.config.additionalTriggers.shift();
          var rest = node.config.additionalTriggers;
          node.type = (promoted && promoted.type) ? promoted.type : 'switch';
          node.config = JSON.parse(JSON.stringify((promoted && promoted.config) ? promoted.config : {}));
          delete node.config.additionalTriggers;
          if (rest.length > 0) {
            node.config.additionalTriggers = rest;
            if (prevCardOp) node.config.triggerOperator = prevCardOp;
          } else {
            delete node.config.triggerOperator;
          }
        } else {
          node.config.additionalTriggers.splice(curTrigSubIdx - 1, 1);
          if (node.config.additionalTriggers.length === 0) {
            delete node.config.additionalTriggers;
            delete node.config.triggerOperator;
          }
          var maxSub = Array.isArray(node.config.additionalTriggers) ? node.config.additionalTriggers.length : 0;
          if (state.activeTriggerSubIdx > maxSub) state.activeTriggerSubIdx = maxSub;
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }

    bodyEl.querySelectorAll('[data-act-sub-idx]').forEach(function(tabBtn) {
      tabBtn.onclick = function() {
        state.activeActionSubIdx = Number(tabBtn.getAttribute('data-act-sub-idx') || 0);
        openInspector(node.id);
      };
    });
    var addThenActBtn = document.getElementById('insAddThenActBtn');
    if (addThenActBtn) {
      addThenActBtn.onclick = function() {
        if (!Array.isArray(node.config.additionalActions)) node.config.additionalActions = [];
        node.config.additionalActions.push({
          id: 'then_' + Date.now().toString(36) + '_' + (node.config.additionalActions.length + 1),
          type: 'turnOn',
          config: { deviceIds: defaultDeviceIdsForCap('Switch') }
        });
        state.activeActionSubIdx = node.config.additionalActions.length;
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    function extractAllActionSteps(actNode) {
      var baseCopy = JSON.parse(JSON.stringify((actNode && actNode.config) ? actNode.config : {}));
      var subsCopy = Array.isArray(baseCopy.additionalActions) ? baseCopy.additionalActions : [];
      delete baseCopy.additionalActions;
      var arr = [{ id: 'step_0', type: (actNode && actNode.type) ? actNode.type : 'turnOn', config: baseCopy }];
      subsCopy.forEach(function(s, idx) {
        if (s && typeof s === 'object') {
          var sc = JSON.parse(JSON.stringify(s.config || {}));
          delete sc.additionalActions;
          arr.push({ id: s.id || ('then_' + Date.now().toString(36) + '_' + (idx + 1)), type: s.type || 'turnOn', config: sc });
        }
      });
      return arr;
    }
    function applyActionStepsToNode(actNode, stepsArr) {
      if (!actNode || !Array.isArray(stepsArr) || stepsArr.length === 0) return;
      var first = stepsArr[0];
      actNode.type = first.type || 'turnOn';
      var nextCfg = JSON.parse(JSON.stringify(first.config || {}));
      delete nextCfg.additionalActions;
      if (stepsArr.length > 1) {
        nextCfg.additionalActions = stepsArr.slice(1).map(function(s, i) {
          var sc = JSON.parse(JSON.stringify(s.config || {}));
          delete sc.additionalActions;
          return { id: (s.id && s.id !== 'step_0') ? s.id : ('then_' + Date.now().toString(36) + '_' + (i + 1)), type: s.type || 'turnOn', config: sc };
        });
      }
      actNode.config = nextCfg;
    }
    var mergeNextActBtn = document.getElementById('insMergeNextActBtn');
    if (mergeNextActBtn) {
      mergeNextActBtn.onclick = function() {
        if (!state.doc || !Array.isArray(state.doc.edges) || !Array.isArray(state.doc.nodes)) return;
        var outE = state.doc.edges.filter(function(e) { return e && e.from === node.id && (e.port || 'next') === 'next'; });
        if (outE.length !== 1) return;
        var nextId = outE[0].to;
        var inCnt = state.doc.edges.filter(function(e) { return e && e.to === nextId; }).length;
        var nextN = (nextId && nextId !== node.id && inCnt === 1) ? state.doc.nodes.find(function(x) { return x && x.id === nextId; }) : null;
        if (!nextN || nextN.kind !== 'action' || nextN.type === 'repeatAction' || nextN.disabled) return;
        var curSteps = extractAllActionSteps(node);
        var nextSteps = extractAllActionSteps(nextN);
        var focusIdx = curSteps.length;
        applyActionStepsToNode(node, curSteps.concat(nextSteps));
        state.doc.edges = state.doc.edges.filter(function(e) { return !(e && e.from === node.id && e.to === nextId); });
        state.doc.edges.forEach(function(e) { if (e && e.from === nextId) e.from = node.id; });
        state.doc.nodes = state.doc.nodes.filter(function(x) { return x && x.id !== nextId; });
        state.activeActionSubIdx = focusIdx;
        setDirty(true);
        renderCanvas();
        openInspector(node.id);
      };
    }
    var moveActPrevBtn = document.getElementById('insMoveActPrevBtn');
    if (moveActPrevBtn) {
      moveActPrevBtn.onclick = function() {
        var steps = extractAllActionSteps(node);
        if (curActSubIdx <= 0 || curActSubIdx >= steps.length) return;
        var tmp = steps[curActSubIdx - 1];
        steps[curActSubIdx - 1] = steps[curActSubIdx];
        steps[curActSubIdx] = tmp;
        applyActionStepsToNode(node, steps);
        state.activeActionSubIdx = curActSubIdx - 1;
        setDirty(true);
        renderCanvas();
        openInspector(node.id);
      };
    }
    var moveActNextBtn = document.getElementById('insMoveActNextBtn');
    if (moveActNextBtn) {
      moveActNextBtn.onclick = function() {
        var steps = extractAllActionSteps(node);
        if (curActSubIdx < 0 || curActSubIdx >= steps.length - 1) return;
        var tmp = steps[curActSubIdx + 1];
        steps[curActSubIdx + 1] = steps[curActSubIdx];
        steps[curActSubIdx] = tmp;
        applyActionStepsToNode(node, steps);
        state.activeActionSubIdx = curActSubIdx + 1;
        setDirty(true);
        renderCanvas();
        openInspector(node.id);
      };
    }
    var splitThenActBtn = document.getElementById('insSplitThenActBtn');
    if (splitThenActBtn) {
      splitThenActBtn.onclick = function() {
        if (!state.doc || !Array.isArray(state.doc.nodes) || !Array.isArray(state.doc.edges)) return;
        var steps = extractAllActionSteps(node);
        if (steps.length <= 1 || curActSubIdx < 0 || curActSubIdx >= steps.length) return;
        var picked = steps[curActSubIdx];
        var newId = genId('act');
        var newCard = {
          id: newId,
          kind: 'action',
          type: picked.type || 'turnOn',
          label: actionTypeLabel(picked.type || 'turnOn'),
          config: JSON.parse(JSON.stringify(picked.config || {}))
        };
        if (curActSubIdx === 0) {
          applyActionStepsToNode(node, steps.slice(1));
          state.doc.edges.forEach(function(e) { if (e && e.to === node.id) e.to = newId; });
          state.doc.edges.push({ from: newId, port: 'next', to: node.id });
          var nIdx0 = state.doc.nodes.indexOf(node);
          state.doc.nodes.splice(nIdx0 >= 0 ? nIdx0 : state.doc.nodes.length, 0, newCard);
        } else if (curActSubIdx === steps.length - 1) {
          applyActionStepsToNode(node, steps.slice(0, steps.length - 1));
          state.doc.edges.forEach(function(e) { if (e && e.from === node.id && (e.port || 'next') === 'next') e.from = newId; });
          state.doc.edges.push({ from: node.id, port: 'next', to: newId });
          var nIdxL = state.doc.nodes.indexOf(node);
          state.doc.nodes.splice(nIdxL >= 0 ? (nIdxL + 1) : state.doc.nodes.length, 0, newCard);
        } else {
          var headSteps = steps.slice(0, curActSubIdx);
          var tailSteps = steps.slice(curActSubIdx + 1);
          applyActionStepsToNode(node, headSteps);
          var tailId = genId('act');
          var tailCard = { id: tailId, kind: 'action', type: tailSteps[0].type || 'turnOn', label: actionTypeLabel(tailSteps[0].type || 'turnOn'), config: {} };
          applyActionStepsToNode(tailCard, tailSteps);
          state.doc.edges.forEach(function(e) { if (e && e.from === node.id && (e.port || 'next') === 'next') e.from = tailId; });
          state.doc.edges.push({ from: node.id, port: 'next', to: newId });
          state.doc.edges.push({ from: newId, port: 'next', to: tailId });
          var nIdxM = state.doc.nodes.indexOf(node);
          state.doc.nodes.splice(nIdxM >= 0 ? (nIdxM + 1) : state.doc.nodes.length, 0, newCard, tailCard);
        }
        state.selectedNodeId = newId;
        state.activeActionSubIdx = 0;
        setDirty(true);
        renderCanvas();
        openInspector(newId);
      };
    }
    var remThenActBtn = document.getElementById('insRemThenActBtn');
    if (remThenActBtn) {
      remThenActBtn.onclick = function() {
        if (!Array.isArray(node.config.additionalActions) || node.config.additionalActions.length === 0) return;
        if (curActSubIdx === 0) {
          var promotedAct = node.config.additionalActions.shift();
          var restActs = node.config.additionalActions;
          node.type = (promotedAct && promotedAct.type) ? promotedAct.type : 'turnOn';
          node.config = JSON.parse(JSON.stringify((promotedAct && promotedAct.config) ? promotedAct.config : {}));
          delete node.config.additionalActions;
          if (restActs.length > 0) node.config.additionalActions = restActs;
        } else {
          node.config.additionalActions.splice(curActSubIdx - 1, 1);
          if (node.config.additionalActions.length === 0) delete node.config.additionalActions;
          var maxActSub = Array.isArray(node.config.additionalActions) ? node.config.additionalActions.length : 0;
          if (state.activeActionSubIdx > maxActSub) state.activeActionSubIdx = maxActSub;
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    bodyEl.querySelectorAll('[data-picker-toggle]').forEach(function(tBtn) {
      tBtn.onclick = function(e) {
        e.preventDefault();
        e.stopPropagation();
        var pk = tBtn.getAttribute('data-picker-toggle');
        if (!state.devPickerShowAll) state.devPickerShowAll = {};
        state.devPickerShowAll[pk] = !state.devPickerShowAll[pk];
        openInspector(node.id);
      };
    });

    var typeEl = document.getElementById('insType');
    if (typeEl) {
      typeEl.onchange = function(e) {
        if (node.kind === 'trigger') {
          activeTrigSpec.type = e.target.value;
          var defTrigEvts = {
            acceleration: 'active', carbonMonoxide: 'detected', contact: 'open', door: 'open',
            lock: 'locked', motion: 'active', presence: 'present', shock: 'detected',
            smoke: 'detected', sound: 'detected', switch: 'on', thermostatMode: 'heat',
            thermostatOperatingState: 'heating', valve: 'open', water: 'wet', windowShade: 'open', button: 'pushed'
          };
          if (defTrigEvts[activeTrigSpec.type]) cfg.event = defTrigEvts[activeTrigSpec.type];
          if (activeTrigSpec.type === 'hsmStatus' && (!Array.isArray(cfg.statuses) || !cfg.statuses.length)) cfg.statuses = ['armedAway'];
          if (activeTrigSpec.type === 'hsmAlert' && (!Array.isArray(cfg.alerts) || !cfg.alerts.length)) cfg.alerts = ['any'];
          if (activeTrigSpec.type === 'periodic') {
            if (!cfg.everyValue) cfg.everyValue = 5;
            if (!cfg.everyUnit) cfg.everyUnit = 'minutes';
          }
          if (activeTrigSpec.type === 'variable') {
            var defHv = getSortedHubVars()[0];
            if (!cfg.varName && defHv) cfg.varName = defHv.name;
            if (!cfg.operator) cfg.operator = 'changes';
          }
          if (activeTrigSpec.type === 'customAttribute') {
            if (!Array.isArray(cfg.deviceIds) || cfg.deviceIds.length === 0) cfg.deviceIds = defaultDeviceIdsForCap('Actuator');
            var caAttrsInit = getDevicesUnionAttributes(cfg.deviceIds);
            if (!cfg.attribute) cfg.attribute = caAttrsInit[0] || 'switch';
            if (!cfg.operator) cfg.operator = 'eq';
          }
          if (activeTrigSpec.type === 'deviceHealth') {
            if (!Array.isArray(cfg.deviceIds) || cfg.deviceIds.length === 0) cfg.deviceIds = defaultDeviceIdsForCap(null);
            if (cfg.checkOffline === undefined) cfg.checkOffline = true;
            if (cfg.inactiveHours === undefined) cfg.inactiveHours = 24;
          }
        } else if (node.kind === 'wait') {
          node.type = e.target.value;
          if (node.type === 'waitForEvent') {
            if (!cfg.eventType) cfg.eventType = 'switch';
            if (!Array.isArray(cfg.deviceIds) || cfg.deviceIds.length === 0) cfg.deviceIds = defaultDeviceIdsForCap('Switch');
            if (!cfg.event) cfg.event = 'off';
          }
        } else {
          if (node.kind === 'action' && node.type !== 'repeatAction') activeActSpec.type = e.target.value;
          else node.type = e.target.value;
          var nextAType = (node.kind === 'action' && node.type !== 'repeatAction') ? activeActSpec.type : node.type;
          if (node.kind === 'action') {
          if (nextAType === 'setMode' && (cfg.modeId === undefined || cfg.modeId === null || cfg.modeId === '') && !cfg.modeName && sortedModes[0]) cfg.modeId = sortedModes[0].id;
          if (nextAType === 'setHsm' && !cfg.operation) cfg.operation = 'armAway';
          if (nextAType === 'startLevelChange' && !cfg.direction) cfg.direction = 'up';
          if ((nextAType === 'controlGarageDoor' || nextAType === 'controlValve') && !cfg.command) cfg.command = 'open';
          if (nextAType === 'controlSiren' && !cfg.command) cfg.command = 'both';
          if (nextAType === 'playChime' && !cfg.soundNumber) cfg.soundNumber = 1;
          if (nextAType === 'adjustLevel' && cfg.delta === undefined) cfg.delta = 10;
          if (nextAType === 'adjustColorTemperature') {
            if (cfg.delta === undefined) cfg.delta = 200;
            if (!cfg.minCT) cfg.minCT = 1800;
            if (!cfg.maxCT) cfg.maxCT = 6500;
          }
          if (nextAType === 'setCircadianCT') {
            if (!cfg.minCT) cfg.minCT = 2700;
            if (!cfg.maxCT) cfg.maxCT = 5500;
            if (cfg.onlyWhenOn === undefined) cfg.onlyWhenOn = true;
          }
          if (nextAType === 'pingHost') {
            if (!cfg.host) cfg.host = '192.168.1.1';
            if (!cfg.count) cfg.count = 3;
          }
          if (nextAType === 'appendToFile') {
            if (!cfg.fileName) cfg.fileName = 'alerts.txt';
            if (!cfg.message) cfg.message = '%date% %time% - %device%: %value%';
          }
          if (nextAType === 'mirrorDevices') {
            if (cfg.syncSwitch === undefined) cfg.syncSwitch = true;
            if (cfg.syncLevel === undefined) cfg.syncLevel = true;
            if (cfg.forwardOff === undefined) cfg.forwardOff = true;
          }
          if (nextAType === 'syncThermostatSensors') {
            if (!Array.isArray(cfg.sensorDeviceIds)) cfg.sensorDeviceIds = defaultDeviceIdsForCap('TemperatureMeasurement');
          }
          if (nextAType === 'setModeLighting') {
            if (!cfg.presets || typeof cfg.presets !== 'object') {
              cfg.presets = {};
              sortedModes.forEach(function(m, mi) { cfg.presets[String(m.id)] = (mi === 0) ? { action: 'on', level: 80 } : { action: 'skip' }; });
            }
          }
          if (nextAType === 'setVariable' && !cfg.operation) cfg.operation = 'set';
          }
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
''' + "\n" + '''
    var devBox = bodyEl.querySelector('[data-dev-picker="node_devs"]');
    if (devBox) {
      devBox.onchange = function() {
        var ids = [];
        devBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        cfg.deviceIds = ids;
        var effActT = (node.kind === 'action') ? (activeActSpec.type || node.type) : '';
        var isBtnTrig = (node.kind === 'trigger' && activeTrigSpec.type === 'button') || (node.kind === 'wait' && node.type === 'waitForEvent' && cfg.eventType === 'button');
        var isBtnAct = (node.kind === 'action' && effActT === 'pushButton');
        var needsMetaRefresh = isBtnTrig || isBtnAct ||
          (node.kind === 'trigger' && activeTrigSpec.type === 'customAttribute') ||
          (node.kind === 'wait' && node.type === 'waitForEvent' && cfg.eventType === 'customAttribute') ||
          (node.kind === 'action' && ['customCommand','setFanSpeed','controlThermostat','setLightEffect','playChime'].indexOf(effActT) !== -1);
        if (isBtnTrig || isBtnAct) {
          var detBtns = resolveDeviceButtonCount(ids);
          if (detBtns > 0 && Number(cfg.buttonNumber || 0) > detBtns) {
            cfg.buttonNumber = isBtnTrig ? 0 : 1;
          }
        }
        setDirty(true);
        if (needsMetaRefresh) {
          openInspector(node.id);
        }
        renderCanvas();
      };
    }
    var trigModesBox = document.getElementById('insTrigModes');
    if (trigModesBox) {
      trigModesBox.onchange = function() {
        var ids = [];
        trigModesBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        cfg.modeIds = ids;
        setDirty(true);
        renderCanvas();
      };
    }
    var trigFromModesBox = document.getElementById('insTrigFromModes');
    if (trigFromModesBox) {
      trigFromModesBox.onchange = function() {
        var fIds = [];
        trigFromModesBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { fIds.push(Number(cb.value)); });
        if (fIds.length > 0) cfg.fromModeIds = fIds;
        else delete cfg.fromModeIds;
        delete cfg.fromModes;
        setDirty(true);
        renderCanvas();
      };
    }
    var trigHsmStBox = document.getElementById('insTrigHsmStatus');
    if (trigHsmStBox) {
      trigHsmStBox.onchange = function() {
        var sts = [];
        trigHsmStBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { sts.push(cb.value); });
        cfg.statuses = sts;
        setDirty(true);
        renderCanvas();
      };
    }
    var trigHsmAlBox = document.getElementById('insTrigHsmAlert');
    if (trigHsmAlBox) {
      trigHsmAlBox.onchange = function() {
        var als = [];
        trigHsmAlBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { als.push(cb.value); });
        cfg.alerts = als;
        setDirty(true);
        renderCanvas();
      };
    }
    var lockCodesEl = document.getElementById('insLockCodes');
    if (lockCodesEl) {
      lockCodesEl.onchange = function() {
        var rawLc = lockCodesEl.value.trim();
        if (!rawLc) {
          delete cfg.anyLockCode;
          delete cfg.lockCodes;
        } else if (rawLc.toLowerCase() === 'any' || rawLc === '*') {
          cfg.anyLockCode = true;
          delete cfg.lockCodes;
          cfg.event = 'unlocked';
        } else {
          delete cfg.anyLockCode;
          cfg.lockCodes = rawLc.split(',').map(function(s) { return s.trim(); }).filter(Boolean);
          cfg.event = 'unlocked';
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }

    var bindVal = function(elId, prop, isNum, rerenderIns) {
      var el = document.getElementById(elId);
      if (!el) return;
      el.onchange = function() {
        cfg[prop] = isNum ? (el.value === '' ? null : Number(el.value)) : el.value;
        if (elId === 'insActMode' && cfg.modeId !== null) delete cfg.modeName;
        if (elId === 'insCmpDev' && cfg.compareDeviceId) {
          var cmpAttrs = getDevicesUnionAttributes(cfg.compareDeviceId);
          if (!cfg.compareAttribute || cmpAttrs.indexOf(cfg.compareAttribute) === -1) cfg.compareAttribute = cmpAttrs[0] || 'switch';
        }
        if (elId === 'insSrcDev' && cfg.sourceDeviceId && ((node.kind === 'action' && node.type !== 'repeatAction' ? activeActSpec.type : node.type) === 'setVariable')) {
          var srcAttrs = getDevicesUnionAttributes(cfg.sourceDeviceId);
          if (!cfg.sourceAttribute || srcAttrs.indexOf(cfg.sourceAttribute) === -1) cfg.sourceAttribute = srcAttrs[0] || 'switch';
        }
        if (elId === 'insTargetFlow' && el.options && el.selectedIndex >= 0) {
          var selOpt = el.options[el.selectedIndex];
          if (selOpt && selOpt.getAttribute('data-rmver')) cfg.rmVersion = selOpt.getAttribute('data-rmver');
        }
        setDirty(true);
        if (elId === 'insOp' || rerenderIns) openInspector(node.id);
        renderCanvas();
      };
    };
    bindVal('insTime', 'time', false);
    bindVal('insAnchor', 'anchor', false, true);
    bindVal('insOffset', 'offsetMinutes', true, true);
    bindVal('insOp', 'operator', false);
    bindVal('insVal', 'value', true);
    bindVal('insValTxt', 'value', false);
    bindVal('insVarScope', 'scope', false, true);
    bindVal('insVarName', 'varName', false, true);
    bindVal('insVarOp', 'operation', false, true);
    bindVal('insCmpSrc', 'compareSource', false, true);
    bindVal('insCmpScope', 'compareScope', false, true);
    bindVal('insCmpVar', 'compareVarName', false);
    bindVal('insCmpDev', 'compareDeviceId', true, true);
    bindVal('insCmpAttr', 'compareAttribute', false);
    bindVal('insSrcScope', 'sourceScope', false, true);
    bindVal('insSrcVar', 'sourceVarName', false);
    bindVal('insSrcDev', 'sourceDeviceId', true, true);
    bindVal('insSrcAttr', 'sourceAttribute', false);
    bindVal('insCustomAttr', 'attribute', false, true);
    bindVal('insInactHours', 'inactiveHours', true);
    bindVal('insInactMins', 'inactiveMinutes', true);
    bindVal('insActDelaySec', 'delaySeconds', true);
    bindVal('insActAutoOffSec', 'autoOffSeconds', true);
    bindVal('insFlowTargetType', 'targetType', false, true);
    bindVal('insFlowOp', 'operation', false, true);
    bindVal('insColorMode', 'mode', false, true);
    bindVal('insDelta', 'delta', true);
    bindVal('insDeltaVar', 'deltaVar', false);
    bindVal('insLvlVar', 'levelVar', false);
    bindVal('insPosVar', 'positionVar', false);
    bindVal('insVolVar', 'volumeVar', false);
    bindVal('insCtVar', 'ctVar', false);
    bindVal('insSecVar', 'secondsVar', false);
''' + "\n" + '''
    bindVal('insEvt', 'event', false, true);
    bindVal('insEvtType', 'eventType', false);
    bindVal('insMatchMode', 'matchMode', false);
    bindVal('insTimeVar', 'timeVariable', false);
    bindVal('insCronExpr', 'cronExpression', false);
    bindVal('insEveryVal', 'everyValue', true);
    bindVal('insEveryUnit', 'everyUnit', false, true);
    bindVal('insAtMinute', 'atMinute', true);
    bindVal('insAtTime', 'atTime', false);
    bindVal('insFileName', 'fileName', false);
    bindVal('insBtnNum', 'buttonNumber', true);
    bindVal('insBtnAct', 'action', false);
    bindVal('insStays', 'staysSeconds', true);
    bindVal('insTimeout', 'timeoutSeconds', true, true);
    bindVal('insWaitOp', 'operator', false);
    bindVal('insTimeType', 'timeType', false, true);
    bindVal('insMin', 'minutes', true);
    bindVal('insSec', 'seconds', true);
    bindVal('insMaxIter', 'maxIterations', true);
    bindVal('insLevel', 'level', true);
    bindVal('insLevelDir', 'direction', false);
    bindVal('insDevCmd', 'command', false);
    bindVal('insSoundNum', 'soundNumber', true);
    bindVal('insHsmOp', 'operation', false);
    bindVal('insMuteOp', 'mute', false);
    bindVal('insDur', 'duration', true);
    bindVal('insPos', 'position', true);
    bindVal('insFanSpeed', 'speed', false);
    bindVal('insThermMode', 'thermostatMode', false);
    bindVal('insThermFan', 'fanMode', false);
    bindVal('insHeatSp', 'heatingSetpoint', true);
    bindVal('insCoolSp', 'coolingSetpoint', true);
    bindVal('insHeatSpVar', 'heatingSetpointVar', false);
    bindVal('insCoolSpVar', 'coolingSetpointVar', false);
    bindVal('insEcoOffset', 'ecoOffset', true);
    bindVal('insHttpMethod', 'method', false);
    bindVal('insHttpUrl', 'url', false);
    bindVal('insHttpBody', 'body', false);
    bindVal('insLogLevel', 'level', false);
    bindVal('insSlot', 'slot', false);
    bindVal('insActMode', 'modeId', true);
    bindVal('insTargetFlow', 'targetFlowId', true);
    bindVal('insHue', 'hue', true);
    bindVal('insDeltaHue', 'deltaHue', true);
    bindVal('insTargetHeatSp', 'targetHeatingSetpoint', true);
    bindVal('insTargetCoolSp', 'targetCoolingSetpoint', true);
    bindVal('insSensorOffset', 'sensorOffset', true);
    bindVal('insWrapperDev', 'wrapperDeviceId', true);
    bindVal('insMeteringMs', 'meteringMs', true);
    bindVal('insRandPickCnt', 'randomPickCount', true);
    bindVal('insJitterSec', 'randomJitterSeconds', true);
    bindVal('insMinCt', 'minCT', true);
    bindVal('insMaxCt', 'maxCT', true);
    bindVal('insMinLvl', 'minLevel', true);
    bindVal('insMaxLvl', 'maxLevel', true);
    bindVal('insPingHost', 'host', false);
    bindVal('insPingCnt', 'count', true);
    bindVal('insPingField', 'resultField', false);
    bindVal('insPingScope', 'resultScope', false, true);
    bindVal('insPingVar', 'resultVar', false);
    [['insSendTwice','sendTwice'],['insRandomUpTo','randomUpTo'],['insCircBri','adjustBrightness'],['insCircOnlyOn','onlyWhenOn'],['insCheckOffline','checkOffline'],['insHttpIgnoreSsl','ignoreSSLIssues'],['insCrossingOnly','crossingOnly'],['insUnlessAway','unlessAway']].forEach(function(pair) {
      var cbOpt = document.getElementById(pair[0]);
      if (cbOpt) cbOpt.onchange = function(e) { cfg[pair[1]] = e.target.checked; setDirty(true); renderCanvas(); };
    });
    var waitEvTypeEl = document.getElementById('insWaitEvType');
    if (waitEvTypeEl) {
      waitEvTypeEl.onchange = function(e) {
        var nextEvT = e.target.value;
        cfg.eventType = nextEvT;
        var defEvCaps = capFilterForStep(nextEvT);
        if (!Array.isArray(cfg.deviceIds) || cfg.deviceIds.length === 0) {
          cfg.deviceIds = defaultDeviceIdsForCap(Array.isArray(defEvCaps) ? defEvCaps[0] : null);
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var slotPickEl = document.getElementById('insSlotPick');
    if (slotPickEl) {
      slotPickEl.onchange = function(e) {
        if (e.target.value === '__custom__') {
          cfg.slot = 'custom_slot';
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        } else {
          cfg.slot = e.target.value;
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        }
      };
    }
    var colPresetEl = document.getElementById('insColorPreset');
    if (colPresetEl) {
      colPresetEl.onchange = function(e) {
        var hit = NAMED_COLOR_PRESETS.find(function(p) { return p[0] === e.target.value; });
        if (hit) {
          cfg.hue = hit[2];
          cfg.saturation = hit[3];
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        }
      };
    }
    var cmdPickEl = document.getElementById('insDevCmdPick');
    if (cmdPickEl) {
      cmdPickEl.onchange = function(e) {
        if (e.target.value === '__custom__') {
          cfg.command = 'customCommand';
          cfg.parameters = [];
        } else {
          cfg.command = e.target.value;
          var spHit = getDevicesCommandSpecs(cfg.deviceIds).find(function(cs) { return cs.name === cfg.command; });
          cfg.parameters = (spHit && Array.isArray(spHit.params)) ? spHit.params.map(function(ps) {
            var pt = String(ps.type || 'STRING').toUpperCase();
            if (Array.isArray(ps.constraints) && ps.constraints.length > 0) return { type: 'ENUM', value: String(ps.constraints[0]) };
            if (pt === 'NUMBER') return { type: 'NUMBER', value: 0 };
            return { type: pt, value: '' };
          }) : [];
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    bodyEl.querySelectorAll('[data-cmd-pidx]').forEach(function(pInp) {
      pInp.onchange = function() {
        var pIdx = Number(pInp.getAttribute('data-cmd-pidx'));
        var pType = pInp.getAttribute('data-cmd-ptype') || 'STRING';
        if (!Array.isArray(cfg.parameters)) cfg.parameters = [];
        cfg.parameters[pIdx] = {
          type: pType,
          value: (pType === 'NUMBER') ? (pInp.value === '' ? 0 : Number(pInp.value)) : pInp.value
        };
        setDirty(true);
        renderCanvas();
      };
    });
    bodyEl.querySelectorAll('[data-ml-mode]').forEach(function(mlInp) {
      mlInp.onchange = function() {
        var mk = mlInp.getAttribute('data-ml-mode');
        var mf = mlInp.getAttribute('data-ml-field');
        if (!cfg.presets || typeof cfg.presets !== 'object') cfg.presets = {};
        cfg.presets[mk] = cfg.presets[mk] || { action: 'skip', level: 80 };
        if (mf === 'action') {
          cfg.presets[mk].action = mlInp.value;
          if (mlInp.value === 'on' && cfg.presets[mk].level === undefined) cfg.presets[mk].level = 80;
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
          return;
        }
        if (mf === 'level') cfg.presets[mk].level = (mlInp.value === '' ? 80 : Number(mlInp.value));
        else if (mf === 'colorTemperature') {
          if (mlInp.value === '') delete cfg.presets[mk].colorTemperature;
          else cfg.presets[mk].colorTemperature = Number(mlInp.value);
        } else if (mf === 'autoOffSeconds') {
          if (mlInp.value === '') delete cfg.presets[mk].autoOffSeconds;
          else cfg.presets[mk].autoOffSeconds = Math.max(Number(mlInp.value), 0);
        }
        setDirty(true);
        renderCanvas();
      };
    });
    bodyEl.querySelectorAll('[data-wmode-stays]').forEach(function(wmInp) {
      wmInp.onchange = function() {
        var mk = wmInp.getAttribute('data-wmode-stays');
        var mName = wmInp.getAttribute('data-wmode-name');
        if (!cfg.staysByMode || typeof cfg.staysByMode !== 'object') cfg.staysByMode = {};
        if (mName && mName !== mk && cfg.staysByMode[mName] !== undefined) delete cfg.staysByMode[mName];
        if (wmInp.value === '') {
          delete cfg.staysByMode[mk];
          if (Object.keys(cfg.staysByMode).length === 0) delete cfg.staysByMode;
        } else {
          cfg.staysByMode[mk] = Math.max(Math.round(Number(wmInp.value)), 0);
        }
        setDirty(true);
        renderCanvas();
      };
    });
    var thermSensBox = bodyEl.querySelector('[data-dev-picker="therm_sensor_devs"]');
    if (thermSensBox) {
      thermSensBox.onchange = function() {
        var ids = [];
        thermSensBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        cfg.sensorDeviceIds = ids;
        setDirty(true);
        renderCanvas();
      };
    }
    [['insMirSw','syncSwitch'],['insMirOff','forwardOff'],['insMirLvl','syncLevel'],['insMirCt','syncColorTemperature'],['insMirCol','syncColor'],['insMirLck','syncLock']].forEach(function(pair) {
      var mCb = document.getElementById(pair[0]);
      if (mCb) mCb.onchange = function(e) { cfg[pair[1]] = e.target.checked; setDirty(true); renderCanvas(); };
    });
    bindVal('insSat', 'saturation', true);
    bindVal('insCt', 'colorTemperature', true);
    bindVal('insEffectId', 'effectId', true);
    bindVal('insTrackUri', 'trackUri', false);
    bindVal('insMsg', 'message', false);
    bindVal('insVol', 'volume', true);
    var modeNegEl = document.getElementById('insModeNegate');
    if (modeNegEl) modeNegEl.onchange = function(e) { cfg.negate = e.target.checked; setDirty(true); renderCanvas(); };
    var rndPickEl = document.getElementById('insRandomPick');
    if (rndPickEl) rndPickEl.onchange = function(e) { cfg.randomPick = e.target.checked; setDirty(true); renderCanvas(); };
    var custParamsEl = document.getElementById('insCustomParams');
    if (custParamsEl) {
      custParamsEl.onchange = function() {
        var rawP = custParamsEl.value.trim();
        cfg.parameters = rawP ? rawP.split(',').map(function(s) {
          var v = s.trim();
          if (/^-?[0-9]+([.][0-9]+)?$/.test(v)) return { type: 'NUMBER', value: Number(v) };
          return { type: 'STRING', value: v };
        }) : [];
        setDirty(true);
        renderCanvas();
      };
    }
    var bypassEl = document.getElementById('insBypassConds');
    if (bypassEl) bypassEl.onchange = function(e) { cfg.bypassConditions = e.target.checked; setDirty(true); renderCanvas(); };
    var wrapLvlEl = document.getElementById('insWrapLvl');
    if (wrapLvlEl) wrapLvlEl.onchange = function(e) { cfg.wrap = e.target.checked; setDirty(true); renderCanvas(); };
    var openVarsFromInsBtn = document.getElementById('insOpenVarsModalBtn');
    if (openVarsFromInsBtn) openVarsFromInsBtn.onclick = function() { openVariablesManagerModal(); };

    var timeSrcEl = document.getElementById('insTimeSrc');
    if (timeSrcEl) {
      timeSrcEl.onchange = function(e) {
        cfg.timeSource = e.target.value;
        if (cfg.timeSource !== 'variable') {
          delete cfg.timeVariable;
          if (!cfg.time) cfg.time = '08:00';
        } else {
          var firstHv = getSortedHubVars()[0];
          if (!cfg.timeVariable && firstHv) cfg.timeVariable = firstHv.name;
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var periodicModeEl = document.getElementById('insPeriodicMode');
    if (periodicModeEl) {
      periodicModeEl.onchange = function(e) {
        if (e.target.value === 'cron') {
          cfg.cronExpression = cfg.cronExpression || '0 */15 * * * ?';
        } else {
          delete cfg.cronExpression;
          cfg.everyValue = cfg.everyValue || 5;
          cfg.everyUnit = cfg.everyUnit || 'minutes';
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var repModeEl = document.getElementById('insRepMode');
    if (repModeEl) {
      repModeEl.onchange = function(e) {
        cfg.useLoopPort = (e.target.value === 'loop');
        if (!cfg.useLoopPort && !cfg.action) {
          cfg.action = { type: 'toggle', config: { deviceIds: defaultDeviceIdsForCap('Switch') } };
        }
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var repActTypeEl = document.getElementById('insRepActType');
    if (repActTypeEl) {
      repActTypeEl.onchange = function(e) {
        cfg.action = cfg.action || { config: {} };
        cfg.action.type = e.target.value;
        setDirty(true);
        openInspector(node.id);
        renderCanvas();
      };
    }
    var repDevBox = bodyEl.querySelector('[data-dev-picker="rep_inner_devs"]');
    if (repDevBox) {
      repDevBox.onchange = function() {
        var ids = [];
        repDevBox.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        cfg.action = cfg.action || { type: 'toggle', config: {} };
        cfg.action.config = cfg.action.config || {};
        cfg.action.config.deviceIds = ids;
        setDirty(true);
        renderCanvas();
      };
    }
    var repMsgEl = document.getElementById('insRepMsg');
    if (repMsgEl) repMsgEl.onchange = function(e) { cfg.action.config.message = e.target.value; setDirty(true); renderCanvas(); };
    var repLvlEl = document.getElementById('insRepLvl');
    if (repLvlEl) repLvlEl.onchange = function(e) { cfg.action.config.level = Number(e.target.value); setDirty(true); renderCanvas(); };
    var repStopEl = document.getElementById('insRepStopConds');
    if (repStopEl && cfg.stopWhen) bindConditionGroupEditorEvents(repStopEl, cfg.stopWhen, function() { openInspector(node.id); });

    var waitCondsEl = document.getElementById('insWaitConds');
    if (waitCondsEl) bindConditionGroupEditorEvents(waitCondsEl, cfg, function() { openInspector(node.id); });
''' + "\n" + '''
    if (node.kind === 'decision' && Array.isArray(cfg.branches)) {
      bodyEl.querySelectorAll('[data-dec-port-target]').forEach(function(ptSel) {
        ptSel.onchange = function() {
          var pName = ptSel.getAttribute('data-dec-port-target');
          if (pName) setInspectorPortTarget(pName, ptSel.value);
        };
      });
      bodyEl.querySelectorAll('[data-dec-op]').forEach(function(sel) {
        sel.onchange = function() {
          var bIdx = Number(sel.getAttribute('data-dec-op'));
          if (cfg.branches[bIdx]) cfg.branches[bIdx].operator = sel.value;
          setDirty(true);
          renderCanvas();
        };
      });
      cfg.branches.forEach(function(b, bIdx) {
        b.conditions = b.conditions || [];
        var bEl = document.getElementById('insDecBranch_' + bIdx);
        if (bEl) bindConditionGroupEditorEvents(bEl, b, function() { openInspector(node.id); });
      });
      bodyEl.querySelectorAll('[data-del-dec-br]').forEach(function(delBtn) {
        delBtn.onclick = function() {
          var bIdx = Number(delBtn.getAttribute('data-del-dec-br'));
          if (bIdx <= 0 || !cfg.branches[bIdx]) return;
          var removed = cfg.branches.splice(bIdx, 1)[0];
          var remPort = removed && removed.port ? removed.port : ('b' + bIdx);
          if (state.doc && Array.isArray(state.doc.edges)) {
            state.doc.edges = state.doc.edges.filter(function(e) { return !(e.from === node.id && e.port === remPort); });
          }
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        };
      });
      var addBrBtn = document.getElementById('addElseIfBtn');
      if (addBrBtn) {
        addBrBtn.onclick = function() {
          var usedP = {};
          cfg.branches.forEach(function(b) { if (b && b.port) usedP[String(b.port)] = true; });
          var nextIdx = cfg.branches.length;
          while (usedP['b' + nextIdx]) nextIdx++;
          cfg.branches.push({ port: 'b' + nextIdx, label: 'ELSE-IF #' + nextIdx, operator: 'all', conditions: [] });
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        };
      }
    }
    initCanvasPrimeDropdowns(bodyEl);
    initCanvasPrimeSwitches(bodyEl);
    if (typeof ensureFlowClearOfRightDrawer === 'function') ensureFlowClearOfRightDrawer();
  }

  function openModal(title, bodyHtml, footerHtml) {
    cleanupCanvasPrimeDropdowns(document.getElementById('modalBody'));
    document.getElementById('modalTitle').textContent = title;
    document.getElementById('modalBody').innerHTML = bodyHtml;
    initCanvasPrimeSwitches(document.getElementById('modalBody'));
    document.getElementById('modalFooter').innerHTML = footerHtml || '<button class="hfb-btn" onclick="document.getElementById(\\'modalBackdrop\\').style.display=\\'none\\'">Close</button>';
    var mb = document.getElementById('modalBackdrop');
    mb.onclick = function(e) { if (e && e.target === mb) closeModal(); };
    mb.style.display = 'flex';
  }
  function closeModal() {
    cleanupCanvasPrimeDropdowns(document.getElementById('modalBody'));
    document.getElementById('modalBackdrop').style.display = 'none';
  }

  function closeConfirmModal() {
    document.getElementById('confirmBackdrop').style.display = 'none';
  }

  function reloadActiveFlowFromExternalUpdate() {
    if (!state.activeFlowId) return;
    var fid = state.activeFlowId;
    Promise.all([
      apiGet('/api/flows/get', { flowId: fid }),
      apiGet('/api/flows/list')
    ]).then(function(pair) {
      var flowRes = pair[0];
      var listRes = pair[1];
      if (listRes && Array.isArray(listRes.flows)) {
        state.flows = listRes.flows;
        if (!CFG.embed) renderFlowSidebar();
      }
      if (flowRes && flowRes.success) {
        applyLoadedFlow(flowRes);
        if (!CFG.embed) {
          closeModal();
          var inspEl = document.getElementById('inspectorDrawer');
          if (inspEl && state.selectedNodeId) {
            var stillExists = (state.doc && state.doc.nodes || []).some(function(n) { return n.id === state.selectedNodeId; }) || state.selectedNodeId === '__req__';
            if (stillExists && inspEl.style.display !== 'none') openInspector(state.selectedNodeId);
            else { state.selectedNodeId = null; inspEl.style.display = 'none'; }
          }
        }
      }
    });
  }

  function openExternalFlowUpdatedPrompt(actorStr, modKey) {
    state.promptedExternalModKey = modKey;
    var isMcp = String(actorStr || '').toUpperCase().indexOf('MCP') !== -1;
    var srcLabel = isMcp ? 'MCP' : (actorStr && actorStr !== 'UI' ? actorStr : 'another session');
    document.getElementById('confirmModalTitle').textContent = isMcp ? 'Flow Updated by MCP' : 'Flow Updated';
    document.getElementById('confirmModalBody').innerHTML =
      '<i class="fa-regular fa-arrows-rotate" style="font-size:1.5rem;color:var(--hfb-accent);margin-top:2px;flex-shrink:0;"></i>' +
      '<div style="flex:1;min-width:0;"><strong>' + esc(state.activeFlowName || 'This Flow') + '</strong> has been updated by <strong>' + esc(srcLabel) + '</strong> and will now be reloaded.</div>';
    document.getElementById('confirmModalFooter').innerHTML =
      '<div style="display:flex;align-items:center;gap:8px;">' +
        '<button id="confirmModalYesBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-arrows-rotate"></i> Reload Flow</button>' +
      '</div>';
    var doReloadNow = function() {
      closeConfirmModal();
      reloadActiveFlowFromExternalUpdate();
    };
    document.getElementById('confirmModalCloseBtn').onclick = doReloadNow;
    document.getElementById('confirmModalYesBtn').onclick = doReloadNow;
    var cb = document.getElementById('confirmBackdrop');
    cb.onclick = function(e) { if (e && e.target === cb) doReloadNow(); };
    cb.style.display = 'flex';
    try { document.getElementById('confirmModalYesBtn').focus(); } catch (eF) {}
  }

  function openConfirmModal(title, htmlMsg, confirmLabel, isDanger, onConfirm) {
    document.getElementById('confirmModalTitle').textContent = title || 'Confirmation';
    document.getElementById('confirmModalBody').innerHTML =
      '<i class="fa-regular fa-triangle-exclamation" style="font-size:1.5rem;color:' + (isDanger ? 'var(--hfb-err)' : 'var(--hfb-warn)') + ';margin-top:2px;flex-shrink:0;"></i>' +
      '<div style="flex:1;min-width:0;">' + htmlMsg + '</div>';
    initCanvasPrimeSwitches(document.getElementById('confirmModalBody'));
    document.getElementById('confirmModalFooter').innerHTML =
      '<div style="display:flex;align-items:center;gap:8px;">' +
        '<button id="confirmModalNoBtn" type="button" class="hfb-btn">Cancel</button>' +
        '<button id="confirmModalYesBtn" type="button" class="hfb-btn ' + (isDanger ? 'hfb-btn-danger' : 'hfb-btn-primary') + '">' + esc(confirmLabel || 'Confirm') + '</button>' +
      '</div>';
    document.getElementById('confirmModalCloseBtn').onclick = closeConfirmModal;
    var noBtn = document.getElementById('confirmModalNoBtn');
    noBtn.onclick = closeConfirmModal;
    document.getElementById('confirmModalYesBtn').onclick = function() {
      closeConfirmModal();
      if (onConfirm) onConfirm();
    };
    var cb = document.getElementById('confirmBackdrop');
    cb.onclick = function(e) { if (e && e.target === cb) closeConfirmModal(); };
    cb.style.display = 'flex';
    try { noBtn.focus(); } catch (eF) {}
  }

  function openNewFlowModal() {
    var createAndLoad = function() {
      document.getElementById('confirmModalTitle').textContent = 'Create New Flow';
      document.getElementById('confirmModalBody').innerHTML =
        '<div style="width:100%;" class="hfb-field">' +
          '<label for="newFlowModalInput">Flow Name</label>' +
          '<input id="newFlowModalInput" type="text" class="hfb-input" placeholder="Enter Flow name..." value="New Motion Flow">' +
        '</div>';
      document.getElementById('confirmModalFooter').innerHTML =
        '<div style="display:flex;align-items:center;gap:8px;">' +
          '<button id="confirmModalNoBtn" type="button" class="hfb-btn">Cancel</button>' +
          '<button id="confirmModalCreateBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-plus"></i> Create Flow</button>' +
        '</div>';
      document.getElementById('confirmModalCloseBtn').onclick = closeConfirmModal;
      document.getElementById('confirmModalNoBtn').onclick = closeConfirmModal;
      var inp = document.getElementById('newFlowModalInput');
      var btn = document.getElementById('confirmModalCreateBtn');
      var submitCreate = function() {
        var rName = inp ? inp.value.trim() : '';
        btn.disabled = true;
        btn.innerHTML = '<i class="fa-regular fa-spinner fa-spin"></i> Creating...';
        apiPost('/api/flows/create', { name: rName, paused: false }).then(function(res) {
          closeConfirmModal();
          if (!res || !res.success) {
            showBanner((res && (res.validationErrors ? res.validationErrors.join('; ') : res.error)) || 'Create failed', 'err');
            return;
          }
          state.flows = (res.summary && res.summary.flows) ? res.summary.flows : state.flows;
          apiGet('/api/flows/get', { flowId: res.flowId }).then(function(rFull) {
            if (rFull && rFull.success) applyLoadedFlow(rFull);
            showBanner('Created Flow "' + ((rFull && rFull.name) || rName || 'New Flow') + '"', 'ok', 3500);
          });
        }).catch(function() { closeConfirmModal(); });
      };
      btn.onclick = submitCreate;
      if (inp) {
        inp.onkeydown = function(ev) {
          if (ev.key === 'Enter') { ev.preventDefault(); submitCreate(); }
          else if (ev.key === 'Escape') { closeConfirmModal(); }
        };
      }
      document.getElementById('confirmBackdrop').style.display = 'flex';
      setTimeout(function() { if (inp) { inp.focus(); inp.select(); } }, 20);
    };
    if (state.dirty) {
      openConfirmModal('Discard Unsaved Changes', 'Create a new Flow and discard unsaved changes to <strong>' + esc(state.activeFlowName) + '</strong>?', 'Discard Changes', true, createAndLoad);
      return;
    }
    createAndLoad();
  }

  function openDuplicateFlowModal(preselectedFlowId) {
    closeActionsMenu();
    var sortedFlows = sortByAlphaLabel(state.flows || [], function(f) { return f.name || ''; });
    if (sortedFlows.length === 0) {
      showBanner('No existing flows available to duplicate', 'warn', 3000);
      return;
    }
    var launchDupDialog = function() {
      var initSrcId = preselectedFlowId || state.activeFlowId || sortedFlows[0].id;
      var initSrcObj = sortedFlows.find(function(f) { return Number(f.id) === Number(initSrcId); }) || sortedFlows[0];
      var defaultCopyName = function(fObj) { return ((fObj && fObj.name) ? fObj.name : 'Flow') + ' (Copy)'; };
      openModal('Duplicate Flow',
        '<div style="display:flex;flex-direction:column;gap:12px;">' +
          '<div class="hfb-field" style="margin:0;">' +
            '<label for="dupSourceFlowSelect">Flow to Duplicate</label>' +
            '<select id="dupSourceFlowSelect" class="hfb-input">' +
              sortedFlows.map(function(f) {
                return '<option value="' + f.id + '"' + (Number(f.id) === Number(initSrcObj.id) ? ' selected' : '') + '>' + esc(f.name || ('Flow #' + f.id)) + '</option>';
              }).join('') +
            '</select>' +
          '</div>' +
          '<div class="hfb-field" style="margin:0;">' +
            '<label for="dupNewFlowNameInput">New Flow Name</label>' +
            '<input id="dupNewFlowNameInput" type="text" class="hfb-input" placeholder="Enter new Flow name..." value="' + esc(defaultCopyName(initSrcObj)) + '">' +
          '</div>' +
        '</div>',
        '<button id="dupCancelModalBtn" type="button" class="hfb-btn">Cancel</button>' +
        '<button id="dupConfirmSaveBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-copy"></i> Duplicate &amp; Save</button>');
      initCanvasPrimeDropdowns(document.getElementById('modalBody'));
      var selEl = document.getElementById('dupSourceFlowSelect');
      var nameEl = document.getElementById('dupNewFlowNameInput');
      var cancelEl = document.getElementById('dupCancelModalBtn');
      var saveEl = document.getElementById('dupConfirmSaveBtn');
      var lastAutoName = defaultCopyName(initSrcObj);
      var manualEdited = false;
      if (cancelEl) cancelEl.onclick = closeModal;
      if (nameEl) {
        nameEl.oninput = function() {
          manualEdited = (nameEl.value.trim() !== '' && nameEl.value !== lastAutoName);
        };
      }
      if (selEl) {
        selEl.onchange = function() {
          var chosen = sortedFlows.find(function(f) { return Number(f.id) === Number(selEl.value); });
          var nextAuto = defaultCopyName(chosen);
          if (nameEl && (!manualEdited || !nameEl.value.trim() || nameEl.value === lastAutoName)) {
            nameEl.value = nextAuto;
            manualEdited = false;
          }
          lastAutoName = nextAuto;
        };
      }
      var submitDuplicate = function() {
        var srcId = selEl ? Number(selEl.value) : Number(initSrcObj.id);
        var newNm = nameEl ? nameEl.value.trim() : '';
        if (!srcId) return;
        if (saveEl) { saveEl.disabled = true; saveEl.innerHTML = '<i class="fa-regular fa-spinner fa-spin"></i> Duplicating...'; }
        apiPost('/api/flows/duplicate', { sourceFlowId: srcId, name: newNm }).then(function(res) {
          closeModal();
          if (!res || !res.success) {
            showBanner((res && (res.validationErrors ? res.validationErrors.join('; ') : res.error)) || 'Duplicate failed', 'err');
            return;
          }
          if (res.summary && Array.isArray(res.summary.flows)) {
            state.flows = res.summary.flows;
          }
          apiGet('/api/flows/get', { flowId: res.flowId }).then(function(rFull) {
            if (rFull && rFull.success) applyLoadedFlow(rFull);
            showBanner('Duplicated Flow as "' + ((rFull && rFull.name) || res.name || newNm) + '"', 'ok', 3500);
          });
        }).catch(function() { closeModal(); });
      };
      if (saveEl) saveEl.onclick = submitDuplicate;
      if (nameEl) {
        nameEl.onkeydown = function(ev) {
          if (ev.key === 'Enter') { ev.preventDefault(); submitDuplicate(); }
          else if (ev.key === 'Escape') { closeModal(); }
        };
        setTimeout(function() { try { nameEl.focus(); nameEl.select(); } catch (eF) {} }, 25);
      }
    };
    if (state.dirty) {
      openConfirmModal('Discard Unsaved Changes', 'Duplicate a Flow and discard unsaved changes to <strong>' + esc(state.activeFlowName) + '</strong>?', 'Discard Changes', true, launchDupDialog);
      return;
    }
    launchDupDialog();
  }

  document.getElementById('modalCloseBtn').onclick = closeModal;
  document.getElementById('closeInspectorBtn').onclick = function() {
    deselectInspectorNode();
  };
  var stepToggleBtnEl = document.getElementById('stepActionsToggleBtn');
  if (stepToggleBtnEl) {
    stepToggleBtnEl.onclick = function() {
      state.stepActionsOpen = !state.stepActionsOpen;
      syncStepActionsPadding();
    };
  }

  var autoAlignBtnEl = document.getElementById('autoAlignBtn');
  if (autoAlignBtnEl) {
    autoAlignBtnEl.onclick = function() {
      if (!state.doc) return;
      var cleared = clearCustomCanvasPositions(state.doc, state.layoutDir);
      if (cleared) setDirty(true);
      syncToolbar();
      renderCanvas();
      centerFlowInViewport(false);
    };
  }

  document.getElementById('layoutDirBtn').onclick = function() {
    state.layoutDir = state.layoutDir === 'TB' ? 'LR' : 'TB';
    localStorage.setItem('hfb_layout_dir', state.layoutDir);
    syncToolbar();
    renderCanvas();
    centerFlowInViewport(false);
  };

  document.getElementById('flowSearchInput').oninput = function(e) {
    state.searchQuery = e.target.value || '';
    renderFlowSidebar();
  };
  var ruleSearchClr = document.getElementById('flowSearchClearBtn');
  if (ruleSearchClr) {
    ruleSearchClr.onclick = function() {
      var sIn = document.getElementById('flowSearchInput');
      if (sIn) sIn.value = '';
      state.searchQuery = '';
      renderFlowSidebar();
      if (sIn) sIn.focus();
    };
  }

  document.getElementById('flowNameInput').oninput = function(e) {
    state.activeFlowName = e.target.value;
    syncTitleInputSize();
    setDirty(true);
  };

''' + "\n" + '''
  document.getElementById('newFlowBtn').onclick = function() {
    openNewFlowModal();
  };
  ['dupFlowSideBtn', 'dupFlowMenuBtn'].forEach(function(dId) {
    var dBtn = document.getElementById(dId);
    if (dBtn) dBtn.onclick = function() { openDuplicateFlowModal(state.activeFlowId); };
  });

  document.getElementById('saveFlowBtn').onclick = function() {
    if (!state.activeFlowId || !state.doc) return;
    openSaveDiffModal();
  };

  var dirtyBtn = document.getElementById('dirtyIndicator');
  if (dirtyBtn) {
    dirtyBtn.onclick = function() {
      if (!state.activeFlowId || !state.doc) return;
      openSaveDiffModal();
    };
  }

  var actionsWrapEl = document.getElementById('actionsWrap');
  var actionsBtnEl = document.getElementById('actionsBtn');
  var actionsMenuEl = document.getElementById('actionsMenu');
  function closeActionsMenu() {
    if (!actionsMenuEl || !actionsWrapEl || !actionsBtnEl) return;
    actionsMenuEl.style.display = 'none';
    actionsWrapEl.classList.remove('is-open');
    actionsBtnEl.setAttribute('aria-expanded', 'false');
  }

  var tbPauseBtnEl = document.getElementById('toolbarPauseBtn');
  if (tbPauseBtnEl) {
    tbPauseBtnEl.onclick = function() {
      if (!state.activeFlowId) return;
      tbPauseBtnEl.disabled = true;
      apiPost('/api/flows/pause', { flowId: state.activeFlowId, paused: !state.paused }).then(function(res) {
        if (res && res.success) {
          state.paused = Boolean(res.paused);
          if (res.summary && Array.isArray(res.summary.flows)) {
            state.flows = res.summary.flows;
          }
          syncToolbar();
          renderFlowSidebar();
          renderFlowAttributesPanel();
          broadcastFlowPauseSync({ flowId: state.activeFlowId, paused: state.paused });
          pollLiveFlowStatus(true);
        } else {
          tbPauseBtnEl.disabled = false;
        }
      }).catch(function() {
        tbPauseBtnEl.disabled = false;
      });
    };
  }

  document.getElementById('simulateBtn').onclick = function() {
    closeActionsMenu();
    if (!state.activeFlowId) return;
    if (state.simSession && state.simSession.active && document.getElementById('simulatorDrawer').style.display !== 'none') {
      closeInteractiveSimulator(false);
    } else {
      openInteractiveSimulator();
    }
  };

  function triggerResetActiveFlowModal() {
    closeActionsMenu();
    if (!state.activeFlowId) return;
    window._hfbResetVarsChk = false;
    var msgHtml = '<div>Clear all in-flight <strong>Pending Waits</strong>, <strong>Active Repeats</strong>, <strong>Trigger Stays Timers</strong>, and <strong>Captured Device Snapshots</strong> on <strong>' + esc(state.activeFlowName) + '</strong>?' +
      '<label style="display:flex;align-items:center;gap:8px;margin-top:10px;cursor:pointer;font-size:1rem;">' +
      '<input type="checkbox" onchange="window._hfbResetVarsChk=this.checked;">' +
      '<span>Also reset Local Variables to initial values</span></label></div>';
    openConfirmModal('Reset Flow State', msgHtml, 'Reset State', false, function() {
      var doVars = Boolean(window._hfbResetVarsChk);
      apiPost('/api/flows/reset', { flowId: state.activeFlowId, resetLocalVars: doVars }).then(function(res) {
        if (res && res.success) {
          if (res.summary && Array.isArray(res.summary.flows)) {
            state.flows = res.summary.flows;
            renderFlowSidebar();
          }
          pollLiveFlowStatus();
          showBanner('Reset flow state (' + (res.clearedWaits || 0) + ' wait, ' + (res.clearedRepeats || 0) + ' repeat, ' + (res.clearedStays || 0) + ' timer cleared)', 'ok', 2800);
        } else {
          showBanner((res && res.error) || 'Failed to reset flow state', 'err');
        }
      });
    });
  }

  var rstFlowBtnEl = document.getElementById('resetFlowStateBtn');
  if (rstFlowBtnEl) {
    rstFlowBtnEl.onclick = triggerResetActiveFlowModal;
  }

  document.getElementById('runNowBtn').onclick = function() {
    closeActionsMenu();
    if (!state.activeFlowId) return;
    apiPost('/api/flows/run', { flowId: state.activeFlowId, bypassConditions: true }).then(function(res) {
      if (res && res.success) {
        pollLiveFlowStatus();
        showBanner('Triggered flow actions manually', 'ok', 2500);
      } else {
        showBanner((res && (res.reason || res.error)) || 'Run skipped', 'err');
      }
    });
  };

  document.getElementById('deleteFlowBtn').onclick = function() {
    if (!state.activeFlowId) return;
    openConfirmModal('Delete Flow', 'This will permanently delete <strong>' + esc(state.activeFlowName) + '</strong>. Are you sure?', 'Delete', true, function() {
      apiPost('/api/flows/delete', { flowId: state.activeFlowId }).then(function(res) {
        if (res && res.success) {
          state.activeFlowId = null;
          state.activeFlowOrigin = 'Manually';
          state.activeFlowCreatedAt = null;
          state.activeFlowLastModifiedAt = null;
          state.activeFlowLastTriggeredAt = null;
          state.activeFlowRunCount = 0;
          state.activeFlowNextScheduleEpoch = null;
          state.activeFlowNextScheduleLabel = null;
          state.activeFlowConfiguredSchedules = [];
          state.doc = null;
          setDirty(false);
          loadBootstrap();
        }
      });
    });
  };

  function openVariablesManagerModal() {
    var hasRule = Boolean(state.activeFlowId && state.doc);
    var savedVarSet = {};
    if (state.savedDoc && Array.isArray(state.savedDoc.localVariables)) {
      state.savedDoc.localVariables.forEach(function(sv) {
        if (sv && sv.name) savedVarSet[String(sv.name).toLowerCase()] = true;
      });
    }
    var lVars = hasRule ? getDocLocalVars() : [];
    var hVars = getSortedHubVars();

    var localRowsHtml = '';
    if (!hasRule) {
      localRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:0.875rem;">Select or create a Flow first to manage flow-scoped Local Variables.</div>';
    } else if (lVars.length === 0) {
      localRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:0.875rem;border:1px dashed var(--hfb-border);border-radius:var(--border-radius,0.5rem);text-align:center;">No Local Variables defined on this flow yet. Add one above.</div>';
    } else {
      localRowsHtml = lVars.map(function(v, idx) {
        var vTp = (v.type || 'string').toLowerCase();
        var initVal = (v.initialValue !== undefined && v.initialValue !== null) ? String(v.initialValue) : (vTp === 'boolean' ? 'false' : (vTp === 'number' ? '0' : ''));
        var isSavedOnHub = Boolean(savedVarSet[String(v.name || '').toLowerCase()]);
        var liveValRaw = (state.localVariableValues && state.localVariableValues[v.name] !== undefined) ? state.localVariableValues[v.name] : initVal;
        var liveValStr = (liveValRaw !== undefined && liveValRaw !== null) ? String(liveValRaw) : '';
        var initCtrl = (vTp === 'boolean')
          ? ('<select class="hfb-input hfb-input-cell rc-pv-select" data-lv-init="' + esc(v.name) + '" style="width:108px;padding:4px 8px;font-size:0.875rem;"><option value="false"' + (initVal !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (initVal === 'true' ? ' selected' : '') + '>true</option></select>')
          : ('<input type="' + (vTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input hfb-input-cell" data-lv-init="' + esc(v.name) + '" value="' + esc(initVal) + '" style="width:110px;padding:4px 8px;font-size:0.875rem;">');
        var liveCtrl = '';
        if (isSavedOnHub) {
          var liveInput = (vTp === 'boolean')
            ? ('<select class="hfb-input hfb-input-cell rc-pv-select" id="lvLiveIn_' + idx + '" style="width:108px;padding:4px 8px;font-size:0.875rem;"><option value="false"' + (liveValStr !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (liveValStr === 'true' ? ' selected' : '') + '>true</option></select>')
            : ('<input type="' + (vTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input hfb-input-cell" id="lvLiveIn_' + idx + '" value="' + esc(liveValStr) + '" style="width:110px;padding:4px 8px;font-size:0.875rem;">');
          liveCtrl = '<div style="display:inline-flex;align-items:center;gap:4px;">' + liveInput + '<button type="button" class="hfb-btn hfb-btn-sm" data-lv-set="' + esc(v.name) + '" data-lv-idx="' + idx + '" style="padding:4px 8px;font-size:0.875rem;">Set Live</button></div>';
        } else {
          liveCtrl = '<span class="hfb-pill hfb-pill-warn" title="Save the flow to initialize this variable on the hub">Unsaved (Save flow)</span>';
        }
        return '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;padding:8px 10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
          '<div style="display:flex;align-items:center;gap:8px;min-width:160px;">' +
            '<strong style="font-size:1rem;">' + esc(v.name) + '</strong>' +
            '<span class="hfb-pill hfb-pill-muted">' + esc(vTp) + '</span>' +
          '</div>' +
          '<div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">' +
            '<div class="hfb-var-cell" style="display:inline-flex;align-items:center;gap:5px;font-size:0.875rem;color:var(--hfb-muted);"><span>Initial:</span>' + initCtrl + '</div>' +
            '<div class="hfb-var-cell" style="display:inline-flex;align-items:center;gap:5px;font-size:0.875rem;color:var(--hfb-muted);"><span>Live:</span>' + liveCtrl + '</div>' +
            '<button type="button" class="hfb-btn hfb-btn-sm hfb-btn-danger-ghost" data-lv-del="' + esc(v.name) + '" title="Delete Local Variable" style="padding:4px 8px;font-size:0.875rem;"><i class="fa-regular fa-trash-can"></i></button>' +
          '</div>' +
        '</div>';
      }).join('');
    }
''' + "\n" + '''
    var addLocalFormHtml = !hasRule ? '' : (
      '<div class="hfb-compact-grid" style="display:flex;align-items:flex-end;gap:8px;flex-wrap:wrap;margin-bottom:10px;padding:10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
        '<div class="hfb-field" style="margin:0;flex:1;min-width:140px;"><label>Variable Name</label><input id="newLvNameIn" type="text" class="hfb-input" placeholder="e.g. retryCount"></div>' +
        '<div class="hfb-field" style="margin:0;width:136px;"><label>Type</label><select id="newLvTypeSel" class="hfb-input rc-pv-select"><option value="boolean">Boolean</option><option value="number">Number</option><option value="string" selected>String</option></select></div>' +
        '<div class="hfb-field" style="margin:0;width:144px;"><label>Initial Value</label><div id="newLvInitWrap"><input id="newLvInitIn" type="text" class="hfb-input" placeholder="Initial value"></div></div>' +
        '<button id="addNewLvBtn" type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm"><i class="fa-regular fa-plus"></i> Add Local</button>' +
      '</div>' +
      '<div id="lvModalErr" style="display:none;margin-bottom:8px;padding:7px 10px;border-radius:var(--border-radius,0.375rem);background:var(--hfb-err-soft);border:1px solid var(--hfb-err);color:var(--hfb-err);font-size:0.875rem;"></div>'
    );

    var hubRowsHtml = '';
    if (hVars.length === 0) {
      hubRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:0.875rem;border:1px dashed var(--hfb-border);border-radius:var(--border-radius,0.5rem);text-align:center;">No Hubitat Global Variables found. Create shared variables in <strong>Hubitat Settings &rarr; Hub Variables</strong>.</div>';
    } else {
      hubRowsHtml = hVars.map(function(hv, hIdx) {
        var hTp = (hv.type || 'string').toLowerCase();
        var rawTp = hv.rawType || hTp;
        var curValStr = (hv.value !== undefined && hv.value !== null) ? String(hv.value) : '';
        var hvInput = (hTp === 'boolean')
          ? ('<select class="hfb-input hfb-input-cell rc-pv-select" id="hvLiveIn_' + hIdx + '" style="width:110px;padding:4px 8px;font-size:0.875rem;"><option value="false"' + (curValStr !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (curValStr === 'true' ? ' selected' : '') + '>true</option></select>')
          : ('<input type="' + (hTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input hfb-input-cell" id="hvLiveIn_' + hIdx + '" value="' + esc(curValStr) + '" style="width:130px;padding:4px 8px;font-size:0.875rem;">');
        return '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;padding:8px 10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
          '<div style="display:flex;align-items:center;gap:8px;min-width:160px;">' +
            '<strong style="font-size:1rem;">' + esc(hv.name) + '</strong>' +
            '<span class="hfb-pill hfb-pill-info">' + esc(rawTp) + '</span>' +
          '</div>' +
          '<div class="hfb-var-cell" style="display:inline-flex;align-items:center;gap:6px;">' +
            hvInput +
            '<button type="button" class="hfb-btn hfb-btn-sm" data-hv-set="' + esc(hv.name) + '" data-hv-idx="' + hIdx + '" style="padding:4px 10px;font-size:0.875rem;">Set Global Value</button>' +
          '</div>' +
        '</div>';
      }).join('');
    }

    var bodyHtml =
      '<div style="display:flex;flex-direction:column;gap:16px;">' +
        '<div>' +
          '<div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:8px;">' +
            '<div style="font-weight:700;font-size:1rem;">Flow Local Variables ' + (hasRule ? ('<span class="hfb-pill hfb-pill-muted">' + lVars.length + '</span>') : '') + '</div>' +
            '<span style="font-size:0.875rem;color:var(--hfb-muted);">Scoped privately to this Flow</span>' +
          '</div>' +
          addLocalFormHtml +
          '<div style="display:flex;flex-direction:column;gap:6px;max-height:230px;overflow:auto;">' + localRowsHtml + '</div>' +
        '</div>' +
        '<div style="border-top:1px solid var(--hfb-border);padding-top:14px;">' +
          '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:8px;">' +
            '<div style="font-weight:700;font-size:1rem;">Hubitat Global Variables <span class="hfb-pill hfb-pill-info">' + hVars.length + '</span></div>' +
            '<span style="font-size:0.875rem;color:var(--hfb-muted);">Manage definitions in Hubitat Settings &rarr; Hub Variables</span>' +
          '</div>' +
          '<div style="display:flex;flex-direction:column;gap:6px;max-height:220px;overflow:auto;">' + hubRowsHtml + '</div>' +
        '</div>' +
        '<div style="font-size:0.875rem;color:var(--hfb-muted);padding:8px 10px;border-radius:var(--border-radius,0.375rem);background:var(--hfb-bg);">' +
          '<strong>Interpolation Tip:</strong> Reference variables in Notifications, Speak (TTS), or String Set Variable actions with <code>%varName%</code>, <code>%local.varName%</code>, or <code>%global.varName%</code>.' +
        '</div>' +
      '</div>';

    openModal('Variables — ' + (state.activeFlowName || 'Hub Flow Builder'), bodyHtml, '<button id="closeVarsModalBtn" type="button" class="hfb-btn hfb-btn-primary">Done</button>');
    var doneBtn = document.getElementById('closeVarsModalBtn');
    if (doneBtn) doneBtn.onclick = closeModal;
''' + "\n" + '''
    var mBody = document.getElementById('modalBody');
    initCanvasPrimeDropdowns(mBody);
    var tpSel = document.getElementById('newLvTypeSel');
    var initWrap = document.getElementById('newLvInitWrap');
    if (tpSel && initWrap) {
      tpSel.onchange = function() {
        var t = tpSel.value;
        cleanupCanvasPrimeDropdowns(initWrap);
        if (t === 'boolean') {
          initWrap.innerHTML = '<select id="newLvInitIn" class="hfb-input rc-pv-select"><option value="false">false</option><option value="true">true</option></select>';
        } else if (t === 'number') {
          initWrap.innerHTML = '<input id="newLvInitIn" type="number" step="any" class="hfb-input" value="0">';
        } else {
          initWrap.innerHTML = '<input id="newLvInitIn" type="text" class="hfb-input" placeholder="Initial value">';
        }
        initCanvasPrimeDropdowns(initWrap);
      };
    }

    var addLvBtn = document.getElementById('addNewLvBtn');
    if (addLvBtn && hasRule) {
      addLvBtn.onclick = function() {
        var errEl = document.getElementById('lvModalErr');
        var showErr = function(msg) { if (errEl) { errEl.textContent = msg; errEl.style.display = 'block'; } };
        var nmIn = document.getElementById('newLvNameIn');
        var rawNm = nmIn ? nmIn.value.trim() : '';
        if (!rawNm || !/^[A-Za-z_\u00C0-\u024F][A-Za-z0-9_\u00C0-\u024F]*$/.test(rawNm)) {
          showErr('Variable name must start with a letter or underscore and contain only letters, digits, or underscores.');
          return;
        }
        state.doc.localVariables = Array.isArray(state.doc.localVariables) ? state.doc.localVariables : [];
        var dup = state.doc.localVariables.some(function(x) { return String(x.name || '').toLowerCase() === rawNm.toLowerCase(); });
        if (dup) {
          showErr('A Local Variable named "' + rawNm + '" already exists on this flow.');
          return;
        }
        var tp = tpSel ? tpSel.value : 'string';
        var initEl = document.getElementById('newLvInitIn');
        var rawInit = initEl ? initEl.value : '';
        var coercedInit = rawInit;
        if (tp === 'boolean') coercedInit = (rawInit === 'true');
        else if (tp === 'number') coercedInit = (rawInit !== '' && !isNaN(Number(rawInit))) ? Number(rawInit) : 0;
        else coercedInit = String(rawInit || '');
        state.doc.localVariables.push({ name: rawNm, type: tp, initialValue: coercedInit });
        setDirty(true);
        syncToolbar();
        renderCanvas();
        if (state.selectedNodeId) openInspector(state.selectedNodeId);
        openVariablesManagerModal();
      };
    }

    if (mBody && hasRule) {
      mBody.querySelectorAll('[data-lv-init]').forEach(function(inp) {
        inp.onchange = function() {
          var vName = inp.getAttribute('data-lv-init');
          var target = (state.doc.localVariables || []).find(function(x) { return x.name === vName; });
          if (!target) return;
          if (target.type === 'boolean') target.initialValue = (inp.value === 'true');
          else if (target.type === 'number') target.initialValue = (inp.value !== '' && !isNaN(Number(inp.value))) ? Number(inp.value) : 0;
          else target.initialValue = String(inp.value || '');
          setDirty(true);
          renderCanvas();
        };
      });
      mBody.querySelectorAll('[data-lv-del]').forEach(function(btn) {
        btn.onclick = function() {
          var vName = btn.getAttribute('data-lv-del');
          state.doc.localVariables = (state.doc.localVariables || []).filter(function(x) { return x.name !== vName; });
          setDirty(true);
          syncToolbar();
          renderCanvas();
          if (state.selectedNodeId) openInspector(state.selectedNodeId);
          openVariablesManagerModal();
        };
      });
      mBody.querySelectorAll('[data-lv-set]').forEach(function(btn) {
        btn.onclick = function() {
          var vName = btn.getAttribute('data-lv-set');
          var idx = btn.getAttribute('data-lv-idx');
          var inp = document.getElementById('lvLiveIn_' + idx);
          if (!inp) return;
          btn.disabled = true;
          apiPost('/api/variables/set', { scope: 'local', flowId: state.activeFlowId, name: vName, value: inp.value }).then(function(res) {
            btn.disabled = false;
            if (!res || !res.success) {
              showBanner((res && res.error) || 'Failed to set Local Variable', 'err');
              return;
            }
            if (res.localVariableValues) state.localVariableValues = res.localVariableValues;
            renderCanvas();
            showBanner('Local Variable "' + res.name + '" = ' + res.value, 'ok', 2500);
          });
        };
      });
    }

    if (mBody) {
      mBody.querySelectorAll('[data-hv-set]').forEach(function(btn) {
        btn.onclick = function() {
          var hName = btn.getAttribute('data-hv-set');
          var idx = btn.getAttribute('data-hv-idx');
          var inp = document.getElementById('hvLiveIn_' + idx);
          if (!inp) return;
          btn.disabled = true;
          apiPost('/api/variables/set', { scope: 'global', name: hName, value: inp.value }).then(function(res) {
            btn.disabled = false;
            if (!res || !res.success) {
              showBanner((res && res.error) || 'Failed to set Global Variable', 'err');
              return;
            }
            if (Array.isArray(res.hubVariables)) state.hubVariables = res.hubVariables;
            syncToolbar();
            renderCanvas();
            showBanner('Global Variable "' + res.name + '" = ' + res.value, 'ok', 2500);
          });
        };
      });
    }
  }

  function setSidebarCollapsed(collapsed, recenterFlow) {
    state.sidebarCollapsed = Boolean(collapsed);
    var appShellEl = document.getElementById('hfbApp');
    if (appShellEl) appShellEl.classList.toggle('is-sidebar-collapsed', state.sidebarCollapsed);
    var colBtn = document.getElementById('collapseSidebarBtn');
    if (colBtn) colBtn.setAttribute('aria-expanded', state.sidebarCollapsed ? 'false' : 'true');
    var existingExpBtn = document.getElementById('expandSidebarBtn');
    if (state.sidebarCollapsed && !CFG.embed) {
      if (!existingExpBtn) {
        var tbLeft = document.querySelector('.hfb-toolbar-left');
        if (tbLeft) {
          var newExpBtn = document.createElement('button');
          newExpBtn.id = 'expandSidebarBtn';
          newExpBtn.type = 'button';
          newExpBtn.className = 'hfb-icon-btn hfb-expand-sidebar-btn';
          newExpBtn.title = 'Show Left Pane';
          newExpBtn.setAttribute('aria-label', 'Show Left Pane');
          newExpBtn.setAttribute('aria-expanded', 'false');
          newExpBtn.innerHTML = '<i class="fa-regular fa-chevron-right"></i>';
          newExpBtn.onclick = function() { setSidebarCollapsed(false, true); };
          tbLeft.insertBefore(newExpBtn, tbLeft.firstChild);
        }
      }
    } else if (existingExpBtn && existingExpBtn.parentNode) {
      existingExpBtn.parentNode.removeChild(existingExpBtn);
    }
    if (!CFG.embed) {
      try { localStorage.setItem('hfb_sidebar_collapsed', state.sidebarCollapsed ? '1' : '0'); } catch (eSb) {}
    }
    if (recenterFlow && state.lastBounds && typeof centerFlowInViewport === 'function') {
      centerFlowInViewport(false);
    }
  }
  setSidebarCollapsed(state.sidebarCollapsed, false);
  var collapseSidebarBtnEl = document.getElementById('collapseSidebarBtn');
  if (collapseSidebarBtnEl) {
    collapseSidebarBtnEl.onclick = function() { setSidebarCollapsed(true, true); };
  }

  var attrToggleBtnEl = document.getElementById('attrPanelToggleBtn');
  if (attrToggleBtnEl) {
    attrToggleBtnEl.onclick = function() {
      state.attrPanelOpen = !state.attrPanelOpen;
      try { localStorage.setItem('hfb_attr_open', state.attrPanelOpen ? '1' : '0'); } catch (eLs) {}
      renderFlowAttributesPanel();
    };
  }

  if (actionsBtnEl && actionsMenuEl && actionsWrapEl) {
    actionsBtnEl.onclick = function(e) {
      e.preventDefault();
      e.stopPropagation();
      var openNow = (actionsMenuEl.style.display !== 'flex');
      actionsMenuEl.style.display = openNow ? 'flex' : 'none';
      actionsWrapEl.classList.toggle('is-open', openNow);
      actionsBtnEl.setAttribute('aria-expanded', openNow ? 'true' : 'false');
    };
  }
  if (!window._hfbCanvasGlobalsBound) {
    window._hfbCanvasGlobalsBound = true;
    document.addEventListener('click', function(e) {
      if (actionsMenuEl && actionsWrapEl && actionsMenuEl.style.display === 'flex' && !actionsWrapEl.contains(e.target)) {
        closeActionsMenu();
      }
      var zMenuOut = document.getElementById('zoomPresetMenu');
      var zWrapOut = document.getElementById('zoomComboWrap');
      if (zMenuOut && zWrapOut && zMenuOut.classList.contains('is-open') && !zWrapOut.contains(e.target)) {
        zMenuOut.classList.remove('is-open');
        var zBtnOut = document.getElementById('zoomPresetBtn');
        if (zBtnOut) zBtnOut.setAttribute('aria-expanded', 'false');
      }
    });
    document.addEventListener('keydown', function(e) {
      if (e.key === 'Escape') {
        if (document.querySelector('.p-dropdown.hfb-pv-dropdown.p-overlay-open')) return;
        var zMenuEsc = document.getElementById('zoomPresetMenu');
        if (zMenuEsc && zMenuEsc.classList.contains('is-open')) {
          zMenuEsc.classList.remove('is-open');
          var zBtnEsc = document.getElementById('zoomPresetBtn');
          if (zBtnEsc) zBtnEsc.setAttribute('aria-expanded', 'false');
          return;
        }
        var anyMenuOpen = Boolean(actionsMenuEl && actionsMenuEl.style.display === 'flex');
        closeActionsMenu();
        var confirmOpen = (document.getElementById('confirmBackdrop').style.display === 'flex');
        var modalOpen = (document.getElementById('modalBackdrop').style.display === 'flex');
        if (confirmOpen) {
          closeConfirmModal();
        } else if (modalOpen) {
          closeModal();
        } else if (!anyMenuOpen && state.selectedNodeId !== null) {
          deselectInspectorNode();
        }
      }
    });
  }
''' + "\n" + '''
  document.getElementById('jsonEditorBtn').onclick = function() {
    closeActionsMenu();
    if (!state.doc) return;
    openModal('Flow Schema v1 JSON — ' + state.activeFlowName,
      '<div id="rawJsonErrorBox" style="display:none;margin-bottom:10px;padding:10px 12px;border-radius:var(--border-radius,0.5rem);background:var(--hfb-err-soft);border:1px solid var(--hfb-err);color:var(--hfb-err);font-size:0.875rem;line-height:1.45;white-space:pre-wrap;"></div>' +
      '<textarea id="rawJsonTextarea" class="hfb-input" style="height:400px;font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:0.875rem;">' + esc(JSON.stringify(state.doc, null, 2)) + '</textarea>',
      '<button id="applyJsonModalBtn" class="hfb-btn hfb-btn-primary">Validate &amp; Apply to Canvas</button>');
    var showJsonErr = function(msg) {
      var box = document.getElementById('rawJsonErrorBox');
      if (box) { box.textContent = msg; box.style.display = 'block'; }
    };
    document.getElementById('applyJsonModalBtn').onclick = function() {
      var box = document.getElementById('rawJsonErrorBox');
      if (box) box.style.display = 'none';
      try {
        var parsed = JSON.parse(document.getElementById('rawJsonTextarea').value);
        apiPost('/api/flows/validate', { flowId: state.activeFlowId, document: parsed }).then(function(vRes) {
          if (!vRes || !vRes.valid) {
            showJsonErr('Validation errors:\\n- ' + ((vRes && vRes.validationErrors) || ['Invalid document']).join('\\n- '));
            return;
          }
          if (!parsed.origin && state.savedDoc && state.savedDoc.origin) parsed.origin = state.savedDoc.origin;
          if (!parsed.createdAt && state.savedDoc && state.savedDoc.createdAt) parsed.createdAt = state.savedDoc.createdAt;
          state.doc = parsed;
          if (!Array.isArray(state.doc.localVariables)) state.doc.localVariables = [];
          setDirty(true);
          syncToolbar();
          closeModal();
          renderCanvas();
          showBanner('JSON validated & applied — click Save to activate', 'ok', 3500);
        });
      } catch (ex) {
        showJsonErr('Invalid JSON syntax: ' + ex.message);
      }
    };
  };

  document.getElementById('traceDrawerBtn').onclick = function() {
    if (!state.activeFlowId) return;
    apiGet('/api/flows/get', { flowId: state.activeFlowId }).then(function(res) {
      var tr = (res && res.recentTrace) ? res.recentTrace : state.recentTrace;
      var txt = tr.map(function(t) {
        var d = formatDateTimeForHub(t.ts);
        return '[' + d + '] (' + t.category + ') ' + t.message;
      }).join('\\n');
      openModal('Execution Trace (Last ' + tr.length + ' events) — ' + state.activeFlowName,
        '<pre style="background:var(--hfb-bg);padding:12px;border-radius:var(--border-radius,0.5rem);border:1px solid var(--hfb-border);max-height:420px;overflow:auto;font-size:0.875rem;">' + esc(txt || 'No execution events recorded yet.') + '</pre>', '');
    });
  };

  ['historyDrawerBtn', 'toolbarVersionBadge'].forEach(function(hBtnId) {
    var hBtnEl = document.getElementById(hBtnId);
    if (hBtnEl) {
      hBtnEl.onclick = function() {
        closeActionsMenu();
        if (typeof openHistoryModal === 'function') openHistoryModal();
      };
    }
  });

  document.getElementById('exportBundleBtn').onclick = function() {
    closeActionsMenu();
    window.open(apiUrl('/api/backup/export'), '_blank');
  };

  document.getElementById('importBundleInput').onchange = function(e) {
    closeActionsMenu();
    var f = e.target.files && e.target.files[0];
    if (!f) return;
    if (f.size > 5 * 1024 * 1024) {
      e.target.value = '';
      openModal('Import File Too Large', '<div style="font-size:1rem;color:var(--text-primary);">Selected JSON bundle exceeds the <strong>5 MB</strong> import size limit.</div>');
      return;
    }
    var reader = new FileReader();
    reader.onload = function() {
      e.target.value = '';
      try {
        var rawTxt = String(reader.result || '');
        if (rawTxt.charCodeAt(0) === 0xFEFF) rawTxt = rawTxt.slice(1);
        var bundle = JSON.parse(rawTxt);
        state.localSaveInFlight = true;
        state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
        apiPost('/api/backup/import', bundle).then(function(res) {
          state.localSaveInFlight = false;
          state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
          if (!res.success && res.error && !res.importedCnt) {
            showBanner('Import failed: ' + res.error, 'err', 5000);
            return;
          }
          loadBootstrap();
          showBanner('Imported ' + (res.importedCnt || 0) + ' flow(s)', res.success ? 'ok' : 'err', 4500);
        });
      } catch (err) {
        showBanner('Invalid JSON bundle: ' + err.message, 'err');
      }
    };
    reader.readAsText(f, 'UTF-8');
  };

  var vp = document.getElementById('canvasViewport');
  var nodesLayerRoot = document.getElementById('nodesLayer');
  var isPanning = false, didDragPan = false, downClientX = 0, downClientY = 0, startX = 0, startY = 0;
  var nodeDrag = null;

  if (!CFG.embed && nodesLayerRoot) {
    nodesLayerRoot.addEventListener('mousedown', function(e) {
      if (e.button !== 0) return;
      if (e.target.closest('button, a, input, select, textarea, .hfb-edge-btn')) return;
      var hdrEl = e.target.closest('.hfb-node-hdr');
      if (!hdrEl) return;
      var cardEl = hdrEl.closest('.hfb-node');
      if (!cardEl) return;
      var nid = cardEl.getAttribute('data-nid');
      if (!nid || !state.lastLayoutPos || !state.lastLayoutPos[nid]) return;
      e.stopPropagation();
      var curP = state.lastLayoutPos[nid];
      var others = [];
      Object.keys(state.lastLayoutPos).forEach(function(ok) {
        if (ok === nid) return;
        var op = state.lastLayoutPos[ok];
        if (op) others.push({ id: ok, x: op.x, y: op.y, w: op.w, h: op.h, cx: op.x + op.w / 2, cy: op.y + op.h / 2 });
      });
      nodeDrag = {
        nid: nid,
        el: cardEl,
        startClientX: e.clientX,
        startClientY: e.clientY,
        origX: curP.x,
        origY: curP.y,
        w: curP.w,
        h: curP.h,
        curX: curP.x,
        curY: curP.y,
        moved: false,
        others: others
      };
    });
  }

  vp.addEventListener('mousedown', function(e) {
    if (e.target.closest('.hfb-node, .hfb-edge-btn, .hfb-zoom-bar, .hfb-btn')) return;
    isPanning = true;
    didDragPan = false;
    downClientX = e.clientX;
    downClientY = e.clientY;
    vp.classList.add('panning');
    startX = e.clientX - state.panX;
    startY = e.clientY - state.panY;
  });
  window.addEventListener('mousemove', function(e) {
    if (nodeDrag) {
      var dxPx = e.clientX - nodeDrag.startClientX;
      var dyPx = e.clientY - nodeDrag.startClientY;
      if (!nodeDrag.moved) {
        if (Math.abs(dxPx) <= 5 && Math.abs(dyPx) <= 5) return;
        nodeDrag.moved = true;
        state._suppressNextNodeClick = true;
        nodeDrag.el.classList.add('is-dragging');
      }
      var z = state.zoom || 1;
      var rawX = Math.max(16, nodeDrag.origX + dxPx / z);
      var rawY = Math.max(16, nodeDrag.origY + dyPx / z);
      var candCx = rawX + nodeDrag.w / 2;
      var snapTol = 11;
      var bestDx = snapTol + 1, guideX = null, snappedX = Math.round(rawX / 16) * 16;
      var bestDy = snapTol + 1, guideY = null, snappedY = Math.round(rawY / 16) * 16;

      for (var i = 0; i < nodeDrag.others.length; i++) {
        var ob = nodeDrag.others[i];
        var dCenter = Math.abs(candCx - ob.cx);
        if (dCenter < bestDx) {
          bestDx = dCenter;
          snappedX = Math.round(ob.cx - nodeDrag.w / 2);
          guideX = Math.round(ob.cx);
        }
        var dLeft = Math.abs(rawX - ob.x);
        if (dLeft < bestDx) {
          bestDx = dLeft;
          snappedX = Math.round(ob.x);
          guideX = Math.round(ob.x);
        }
        var dTop = Math.abs(rawY - ob.y);
        if (dTop < bestDy) {
          bestDy = dTop;
          snappedY = Math.round(ob.y);
          guideY = Math.round(ob.y);
        }
        var dMidY = Math.abs((rawY + nodeDrag.h / 2) - ob.cy);
        if (dMidY < bestDy) {
          bestDy = dMidY;
          snappedY = Math.round(ob.cy - nodeDrag.h / 2);
          guideY = Math.round(ob.cy);
        }
      }
      snappedX = Math.max(16, snappedX);
      snappedY = Math.max(16, snappedY);
      nodeDrag.curX = snappedX;
      nodeDrag.curY = snappedY;
      nodeDrag.el.style.left = snappedX + 'px';
      nodeDrag.el.style.top = snappedY + 'px';
      if (state.lastLayoutPos && state.lastLayoutPos[nodeDrag.nid]) {
        state.lastLayoutPos[nodeDrag.nid].x = snappedX;
        state.lastLayoutPos[nodeDrag.nid].y = snappedY;
      }
      var gV = document.getElementById('hfbSnapGuideV');
      var gH = document.getElementById('hfbSnapGuideH');
      if (gV) {
        if (guideX !== null) { gV.style.left = guideX + 'px'; gV.style.display = 'block'; }
        else gV.style.display = 'none';
      }
      if (gH) {
        if (guideY !== null) { gH.style.top = guideY + 'px'; gH.style.display = 'block'; }
        else gH.style.display = 'none';
      }
      if (typeof renderCanvasEdgesAndOverlays === 'function' && state.doc && state.lastLayoutPos) {
        renderCanvasEdgesAndOverlays(state.doc, state.lastLayoutPos, state.lastNodeByIdMap || {});
      }
      return;
    }
    if (!isPanning) return;
    if (Math.abs(e.clientX - downClientX) > 4 || Math.abs(e.clientY - downClientY) > 4) {
      didDragPan = true;
    }
    state.panX = e.clientX - startX;
    state.panY = e.clientY - startY;
    applyTransform();
  });
  window.addEventListener('mouseup', function() {
    if (nodeDrag) {
      var finishedDrag = nodeDrag;
      nodeDrag = null;
      finishedDrag.el.classList.remove('is-dragging');
      var gV2 = document.getElementById('hfbSnapGuideV');
      var gH2 = document.getElementById('hfbSnapGuideH');
      if (gV2) gV2.style.display = 'none';
      if (gH2) gH2.style.display = 'none';
      if (finishedDrag.moved && state.doc) {
        setCustomCanvasNodePos(state.doc, state.layoutDir, finishedDrag.nid, finishedDrag.curX, finishedDrag.curY);
        setDirty(true);
        syncToolbar();
        renderCanvas();
        setTimeout(function() { state._suppressNextNodeClick = false; }, 40);
      }
    }
    isPanning = false;
    vp.classList.remove('panning');
  });
  vp.addEventListener('click', function(e) {
    if (CFG.embed) return;
    if (didDragPan) { didDragPan = false; return; }
    if (e.target.closest('.hfb-node, .hfb-edge-btn, .hfb-zoom-bar, .hfb-btn')) return;
    var drw = document.getElementById('inspectorDrawer');
    if (state.selectedNodeId !== null || (drw && drw.style.display !== 'none')) {
      deselectInspectorNode();
    }
  });
  function setCanvasZoomPct(rawPct, focalX, focalY) {
    var minPct = CFG.embed ? 35 : 50;
    var parsed = Number(rawPct);
    if (!isFinite(parsed)) parsed = Math.round((state.zoom || 1) * 100);
    var pct = Math.min(Math.max(Math.round(parsed), minPct), 200);
    var prevZ = state.zoom || 1;
    var nextZ = pct / 100;
    if (Math.abs(nextZ - prevZ) > 0.0001) {
      var fx = (typeof focalX === 'number') ? focalX : ((vp.clientWidth || 900) / 2);
      var fy = (typeof focalY === 'number') ? focalY : ((vp.clientHeight || 700) / 2);
      var worldX = (fx - state.panX) / prevZ;
      var worldY = (fy - state.panY) / prevZ;
      state.zoom = nextZ;
      state.panX = Math.round(fx - worldX * nextZ);
      state.panY = Math.round(fy - worldY * nextZ);
    }
    applyTransform();
    persistGlobalZoomPct(pct);
    var zInSync = document.getElementById('zoomPctInput');
    if (zInSync && document.activeElement !== zInSync) {
      zInSync.value = pct + '%';
    }
    return pct;
  }

  vp.addEventListener('wheel', function(e) {
    if (!e.deltaY) return;
    e.preventDefault();
    var curPct = Math.round(state.zoom * 100);
    var nextPct = curPct + (e.deltaY < 0 ? 5 : -5);
    var rect = vp.getBoundingClientRect();
    setCanvasZoomPct(nextPct, e.clientX - rect.left, e.clientY - rect.top);
  }, { passive: false });

  document.getElementById('zoomInBtn').onclick = function() {
    setCanvasZoomPct(Math.round(state.zoom * 100) + 5);
  };
  document.getElementById('zoomOutBtn').onclick = function() {
    setCanvasZoomPct(Math.round(state.zoom * 100) - 5);
  };
  document.getElementById('zoomFitBtn').onclick = function() {
    centerFlowInViewport(true);
    persistGlobalZoomPct(Math.round(state.zoom * 100));
  };

  var zoomPctInputEl = document.getElementById('zoomPctInput');
  var zoomPresetBtnEl = document.getElementById('zoomPresetBtn');
  var zoomPresetMenuEl = document.getElementById('zoomPresetMenu');

  function closeZoomPresetMenu() {
    if (zoomPresetMenuEl) zoomPresetMenuEl.classList.remove('is-open');
    if (zoomPresetBtnEl) zoomPresetBtnEl.setAttribute('aria-expanded', 'false');
  }

  function commitZoomInputField() {
    if (!zoomPctInputEl) return;
    var cleaned = String(zoomPctInputEl.value || '').replace(/[^0-9.-]/g, '');
    if (!cleaned) {
      zoomPctInputEl.value = Math.round(state.zoom * 100) + '%';
      return;
    }
    var applied = setCanvasZoomPct(parseFloat(cleaned));
    zoomPctInputEl.value = applied + '%';
  }

  if (zoomPctInputEl) {
    zoomPctInputEl.addEventListener('focus', function() {
      closeZoomPresetMenu();
      setTimeout(function() { try { zoomPctInputEl.select(); } catch (e) {} }, 0);
    });
    zoomPctInputEl.addEventListener('blur', function() {
      commitZoomInputField();
    });
    zoomPctInputEl.addEventListener('keydown', function(ev) {
      ev.stopPropagation();
      if (ev.key === 'Enter') {
        ev.preventDefault();
        commitZoomInputField();
        zoomPctInputEl.blur();
      } else if (ev.key === 'Escape') {
        ev.preventDefault();
        zoomPctInputEl.value = Math.round(state.zoom * 100) + '%';
        zoomPctInputEl.blur();
      } else if (ev.key === 'ArrowUp') {
        ev.preventDefault();
        var upPct = setCanvasZoomPct(Math.round(state.zoom * 100) + 1);
        zoomPctInputEl.value = upPct + '%';
      } else if (ev.key === 'ArrowDown') {
        ev.preventDefault();
        var dnPct = setCanvasZoomPct(Math.round(state.zoom * 100) - 1);
        zoomPctInputEl.value = dnPct + '%';
      }
    });
  }

  if (zoomPresetBtnEl && zoomPresetMenuEl) {
    zoomPresetBtnEl.addEventListener('click', function(ev) {
      ev.stopPropagation();
      var willOpen = !zoomPresetMenuEl.classList.contains('is-open');
      zoomPresetMenuEl.classList.toggle('is-open', willOpen);
      zoomPresetBtnEl.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
    });
    zoomPresetMenuEl.querySelectorAll('.hfb-zoom-opt').forEach(function(optBtn) {
      optBtn.addEventListener('click', function(ev) {
        ev.stopPropagation();
        var targetZ = Number(optBtn.getAttribute('data-zpct') || 100);
        closeZoomPresetMenu();
        setCanvasZoomPct(targetZ);
      });
    });
  }
''' + "\n" + '''
  var liveExecAnimTimer = null;
  var MIN_EXEC_STEP_GLOW_MS = 650;

  function resetLiveExecGlowTimer() {
    if (liveExecAnimTimer) {
      clearTimeout(liveExecAnimTimer);
      liveExecAnimTimer = null;
    }
    state.liveExecQueue = [];
    state.liveExecAnimNodeId = null;
    state.liveExecAnimPort = null;
  }

  function pumpLiveExecGlowQueue() {
    if (liveExecAnimTimer) return;
    if (state.paused || (state.simSession && state.simSession.active)) {
      resetLiveExecGlowTimer();
      syncLiveGlowClassesInDom();
      return;
    }
    if (!state.liveExecQueue || state.liveExecQueue.length === 0) {
      if (state.liveExecAnimNodeId !== null) {
        state.liveExecAnimNodeId = null;
        state.liveExecAnimPort = null;
        syncLiveGlowClassesInDom();
        if (!CFG.embed) renderFlowSidebar();
      }
      return;
    }
    var wasIdleBefore = (state.liveExecAnimNodeId === null);
    var nextItem = state.liveExecQueue.shift();
    state.liveExecAnimNodeId = (typeof nextItem === 'object' && nextItem) ? nextItem.nodeId : nextItem;
    state.liveExecAnimPort = (typeof nextItem === 'object' && nextItem && nextItem.selectedPort) ? nextItem.selectedPort : null;
    if (wasIdleBefore && !CFG.embed) renderFlowSidebar();
    if (state.liveExecAnimNodeId && state.liveExecAnimPort) {
      var decEl = document.querySelector('.hfb-node[data-nid="' + state.liveExecAnimNodeId + '"] .hfb-exec-dec-pill');
      var decNode = findNodeInDoc(state.liveExecAnimNodeId);
      if (decEl && decNode) {
        decEl.innerHTML = '&rarr; ' + esc(portDisplayLabel(decNode, state.liveExecAnimPort));
      }
    }
    syncLiveGlowClassesInDom();
    liveExecAnimTimer = setTimeout(function() {
      liveExecAnimTimer = null;
      pumpLiveExecGlowQueue();
    }, MIN_EXEC_STEP_GLOW_MS);
  }

  function ingestLiveExecutedSteps(stepsArr, latestSeq) {
    if (state.paused || (state.simSession && state.simSession.active)) {
      if (latestSeq !== undefined && latestSeq !== null) {
        var sq = Number(latestSeq || 0);
        if (sq > (state.lastSeenExecSeq || 0)) state.lastSeenExecSeq = sq;
      }
      resetLiveExecGlowTimer();
      return;
    }
    if (!Array.isArray(stepsArr) || stepsArr.length === 0) return;
    var baseSeq = Number(state.lastSeenExecSeq || 0);
    var cutoffTs = Date.now() - 15000;
    var maxSeq = baseSeq;
    var added = false;
    stepsArr.forEach(function(item) {
      if (!item || !item.nodeId) return;
      var s = Number(item.seq || 0);
      var t = Number(item.ts || 0);
      if (s > baseSeq) {
        if (s > maxSeq) maxSeq = s;
        if (!t || t >= cutoffTs) {
          if (!Array.isArray(state.liveExecQueue)) state.liveExecQueue = [];
          var lastQueued = state.liveExecQueue.length > 0 ? state.liveExecQueue[state.liveExecQueue.length - 1] : null;
          var lastQId = (typeof lastQueued === 'object' && lastQueued) ? lastQueued.nodeId : lastQueued;
          if (lastQId !== item.nodeId) {
            state.liveExecQueue.push({ nodeId: item.nodeId, selectedPort: item.selectedPort || null });
            added = true;
          }
        }
      }
    });
    state.lastSeenExecSeq = maxSeq;
    if (added) pumpLiveExecGlowQueue();
  }

  var liveFullPollInFlight = false;
  function pollLiveFlowStatus(forcePoll) {
    if (!state.activeFlowId || (!forcePoll && document.hidden)) return;
    if (liveFullPollInFlight && !forcePoll) return;
    liveFullPollInFlight = true;
    var pollEpochAtStart = Number(state.localSaveEpoch || 0);
    apiGet('/api/flows/status', { flowId: state.activeFlowId }).then(function(res) {
      liveFullPollInFlight = false;
      if (!res || !res.success || Number(res.id) !== Number(state.activeFlowId)) return;
      if (res.rev) state.lastLiteStatusRev = String(res.rev);
      if (!state.localSaveInFlight && pollEpochAtStart === Number(state.localSaveEpoch || 0)) {
        var srvVerChk = (res.flowVersion !== undefined && res.flowVersion !== null) ? Number(res.flowVersion) : Number(state.activeFlowVersion || 1);
        var srvModChk = (res.lastModifiedAt !== undefined && res.lastModifiedAt !== null) ? Number(res.lastModifiedAt) : 0;
        var curModChk = Number(state.activeFlowLastModifiedAt || 0);
        var verDiff = (srvVerChk >= 1 && Number(state.activeFlowVersion || 0) >= 1 && srvVerChk !== Number(state.activeFlowVersion));
        var modDiff = (srvModChk > 0 && curModChk > 0 && srvModChk !== curModChk);
        if (verDiff || modDiff) {
          var extKey = String(srvModChk || 0) + '_' + String(srvVerChk || 1);
          if (CFG.embed) {
            if (state.promptedExternalModKey !== extKey) {
              state.promptedExternalModKey = extKey;
              reloadActiveFlowFromExternalUpdate();
            }
            return;
          }
          if (String(res.lastModifiedActor || '').toUpperCase().indexOf('MCP') !== -1 || verDiff || modDiff) {
            if (state.promptedExternalModKey !== extKey) {
              openExternalFlowUpdatedPrompt(res.lastModifiedActor || 'MCP', extKey);
            }
            return;
          }
        }
      }
      state.recentTrace = res.recentTrace || [];
      var nowPaused = Boolean(res.paused);
      if (nowPaused && !state.paused) {
        resetLiveExecGlowTimer();
      }
      if (!state.dirty) {
        state.paused = nowPaused;
        if (res.liveStatus) state.liveStatus = res.liveStatus;
      }
      if (!nowPaused) {
        ingestLiveExecutedSteps(res.recentExecutedSteps, res.lastExecSeq);
      } else if (res.lastExecSeq !== undefined && res.lastExecSeq !== null) {
        state.lastSeenExecSeq = Number(res.lastExecSeq || 0);
      }
      if (res.allFlowsPaused && typeof res.allFlowsPaused === 'object') {
        var sidebarDirty = false;
        (state.flows || []).forEach(function(f) {
          var k = String(f.id);
          if (res.allFlowsPaused[k] !== undefined && Boolean(f.paused) !== Boolean(res.allFlowsPaused[k])) {
            f.paused = Boolean(res.allFlowsPaused[k]);
            sidebarDirty = true;
          }
        });
        if (sidebarDirty && !CFG.embed) renderFlowSidebar();
      }
      if (res.verboseStatusLabels !== undefined && Boolean(state.verboseStatusLabels) !== Boolean(res.verboseStatusLabels)) {
        state.verboseStatusLabels = Boolean(res.verboseStatusLabels);
        if (!CFG.embed) renderFlowSidebar();
      }
      if (res.flowHistoryEnabled !== undefined && Boolean(state.flowHistoryEnabled) !== Boolean(res.flowHistoryEnabled)) {
        state.flowHistoryEnabled = Boolean(res.flowHistoryEnabled);
        if (!CFG.embed) {
          syncToolbar();
          renderFlowAttributesPanel();
        }
      }
      if (res.singleLaneCanvasMode !== undefined && Boolean(state.singleLaneCanvasMode) !== Boolean(res.singleLaneCanvasMode)) {
        state.singleLaneCanvasMode = Boolean(res.singleLaneCanvasMode);
        if (!CFG.embed) renderCanvas();
      }
      if (res.liveStatus && res.liveStatus.executionState && !CFG.embed) {
        var selfItem = (state.flows || []).find(function(f) { return Number(f.id) === Number(state.activeFlowId); });
        if (selfItem) {
          var prevCode = selfItem.executionState ? selfItem.executionState.code : '';
          var prevLbl = selfItem.executionState ? selfItem.executionState.label : '';
          selfItem.executionState = res.liveStatus.executionState;
          if (prevCode !== res.liveStatus.executionState.code || prevLbl !== res.liveStatus.executionState.label) renderFlowSidebar();
        }
      }
      if (state.dirty) {
        if (Boolean(state.paused) !== Boolean(res.paused)) {
          state.paused = Boolean(res.paused);
          syncToolbar();
          renderFlowAttributesPanel();
        }
        return;
      }
''' + "\n" + '''
      if (res.flowVersion !== undefined && res.flowVersion !== null && Number(res.flowVersion) >= 1) {
        state.activeFlowVersion = Number(res.flowVersion);
      }
      if (res.lastModifiedAt !== undefined && res.lastModifiedAt !== null) state.activeFlowLastModifiedAt = res.lastModifiedAt;
      if (res.lastTriggeredAt !== undefined) state.activeFlowLastTriggeredAt = res.lastTriggeredAt || null;
      if (res.runCount !== undefined) state.activeFlowRunCount = Number(res.runCount || 0);
      if (res.nextScheduleEpoch !== undefined) state.activeFlowNextScheduleEpoch = res.nextScheduleEpoch || null;
      if (res.nextScheduleLabel !== undefined) state.activeFlowNextScheduleLabel = res.nextScheduleLabel || null;
      if (Array.isArray(res.configuredSchedules)) state.activeFlowConfiguredSchedules = res.configuredSchedules;
      if (res.curMode !== undefined) state.curMode = res.curMode || '';
      if (res.hsmStatus !== undefined) state.hsmStatus = res.hsmStatus || 'disarmed';
      if (res.hubTimeFormat) state.hubTimeFormat = String(res.hubTimeFormat);
      if (res.hubTimeZone) state.hubTimeZone = String(res.hubTimeZone);
      if (res.sunriseHHmm) state.sunriseHHmm = String(res.sunriseHHmm);
      if (res.sunsetHHmm) state.sunsetHHmm = String(res.sunsetHHmm);
      if (res.showLiveValues !== undefined) state.showLiveValues = Boolean(res.showLiveValues);
      if (res.verboseStatusLabels !== undefined) state.verboseStatusLabels = Boolean(res.verboseStatusLabels);
      if (res.singleLaneCanvasMode !== undefined) state.singleLaneCanvasMode = Boolean(res.singleLaneCanvasMode);
      if (res.flowHistoryEnabled !== undefined) state.flowHistoryEnabled = Boolean(res.flowHistoryEnabled);
      if (res.localVariableValues && typeof res.localVariableValues === 'object') {
        state.localVariableValues = res.localVariableValues;
      }
      if (Array.isArray(res.hubVariables)) {
        state.hubVariables = res.hubVariables;
      }
      if (res.deviceStates && typeof res.deviceStates === 'object') {
        Object.keys(res.deviceStates).forEach(function(did) {
          if (state.deviceMap[did]) {
            state.deviceMap[did].attributes = Object.assign({}, state.deviceMap[did].attributes || {}, res.deviceStates[did] || {});
          }
        });
      }
      var sig = JSON.stringify({
        p: res.paused,
        fv: state.activeFlowVersion,
        ls: res.liveStatus,
        lt: state.activeFlowLastTriggeredAt,
        rc: state.activeFlowRunCount,
        nse: state.activeFlowNextScheduleEpoch,
        slv: state.showLiveValues,
        vsl: state.verboseStatusLabels,
        slm: state.singleLaneCanvasMode,
        fhe: state.flowHistoryEnabled,
        cm: state.curMode,
        ds: state.showLiveValues ? (res.deviceStates || null) : null,
        lv: state.showLiveValues ? (res.localVariableValues || null) : null,
        hv: state.showLiveValues ? (res.hubVariables || null) : null
      });
      if (sig !== state.lastStatusSig) {
        state.lastStatusSig = sig;
        state.paused = Boolean(res.paused);
        state.liveStatus = res.liveStatus;
        syncToolbar();
        renderCanvas();
      } else {
        syncLiveGlowClassesInDom();
      }
    }).catch(function(err) {
      console.warn('[Hub Flow Builder] pollLiveFlowStatus note:', err && err.message ? err.message : err);
      liveFullPollInFlight = false;
    });
  }
  var liveLiteCheckInFlight = false;
  var lastFullFallbackPollMs = Date.now();
  var lastLitePollMs = 0;
  var lastCountdownZeroPollMs = 0;
  var lastCanvasUserActiveMs = Date.now();
  function markCanvasUserActive(triggerWakePoll) {
    var nowAct = Date.now();
    var wasIdle = (nowAct - lastCanvasUserActiveMs) >= 120000;
    lastCanvasUserActiveMs = nowAct;
    if (triggerWakePoll && wasIdle && !document.hidden && state.activeFlowId) {
      lastLitePollMs = nowAct;
      lastFullFallbackPollMs = nowAct;
      pollLiveFlowStatus(false);
    }
  }
  if (!window._hfbCanvasActivityListenersBound) {
    window._hfbCanvasActivityListenersBound = true;
    ['pointerdown', 'keydown', 'wheel', 'touchstart'].forEach(function(evName) {
      window.addEventListener(evName, function() { markCanvasUserActive(true); }, { passive: true });
    });
    window.addEventListener('mousemove', function() {
      if ((Date.now() - lastCanvasUserActiveMs) >= 5000) markCanvasUserActive(true);
    }, { passive: true });
    window.addEventListener('focus', function() {
      lastCanvasUserActiveMs = Date.now();
      if (!document.hidden && state.activeFlowId) {
        lastLitePollMs = Date.now();
        lastFullFallbackPollMs = Date.now();
        pollLiveFlowStatus(false);
      }
    });
    document.addEventListener('visibilitychange', function() {
      if (!document.hidden) {
        lastCanvasUserActiveMs = Date.now();
        pollLiveFlowStatus();
      }
    });
  }
  if (window._hfbCanvasPollTimer) {
    clearInterval(window._hfbCanvasPollTimer);
    window._hfbCanvasPollTimer = null;
  }
  window._hfbCanvasPollTimer = setInterval(function() {
    if (!document.getElementById('hfbApp')) {
      if (window._hfbCanvasPollTimer) {
        clearInterval(window._hfbCanvasPollTimer);
        window._hfbCanvasPollTimer = null;
      }
      return;
    }
    if (document.hidden || !state.activeFlowId) return;
    var nowMs = Date.now();
    var els = document.querySelectorAll('[data-hfb-due]');
    var reachedZero = false;
    if (els && els.length > 0) {
      els.forEach(function(el) {
        var ep = Number(el.getAttribute('data-hfb-due') || 0);
        if (!ep) return;
        var rem = Math.max(Math.ceil((ep - nowMs) / 1000), 0);
        var mode = el.getAttribute('data-hfb-mode') || 'wait';
        if (mode === 'label-due') {
          var pfx = el.getAttribute('data-hfb-prefix') || '';
          el.textContent = (pfx ? (pfx + ' \u00b7 ') : '') + rem + 's';
        } else if (mode === 'timeout') {
          el.innerHTML = '<i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> TIMEOUT &middot; ' + rem + 's';
        } else if (mode === 'repeat') {
          var iter = el.getAttribute('data-hfb-iter') || '1';
          el.innerHTML = '<i class="fa-regular fa-arrows-repeat" aria-hidden="true"></i> REPEAT #' + esc(iter) + ' &middot; ' + rem + 's';
        } else if (mode === 'paren') {
          el.textContent = '(' + rem + 's)';
        } else {
          el.innerHTML = '<i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING &middot; ' + rem + 's';
        }
        if (rem <= 0) reachedZero = true;
      });
    }
    if (reachedZero && (nowMs - lastCountdownZeroPollMs) > 1500) {
      lastCountdownZeroPollMs = nowMs;
      lastFullFallbackPollMs = nowMs;
      lastLitePollMs = nowMs;
      pollLiveFlowStatus(true);
      return;
    }
    var idleMs = nowMs - lastCanvasUserActiveMs;
    var hasWinFocus = (typeof document.hasFocus === 'function') ? document.hasFocus() : true;
    var liteIntervalMs = (!hasWinFocus || idleMs >= 900000) ? 15000 : (idleMs >= 120000 ? 5000 : 1500);
    var fullIntervalMs = (!hasWinFocus || idleMs >= 900000) ? 60000 : (idleMs >= 120000 ? 30000 : (CFG.embed ? 10000 : 8000));
    if ((nowMs - lastFullFallbackPollMs) >= fullIntervalMs) {
      lastFullFallbackPollMs = nowMs;
      lastLitePollMs = nowMs;
      pollLiveFlowStatus(false);
      return;
    }
    if ((nowMs - lastLitePollMs) < liteIntervalMs) return;
    if (!liveLiteCheckInFlight && !liveFullPollInFlight) {
      liveLiteCheckInFlight = true;
      lastLitePollMs = nowMs;
      apiGet('/api/flows/status', {
        flowId: state.activeFlowId,
        lite: '1',
        rev: state.lastLiteStatusRev || ''
      }).then(function(lRes) {
        liveLiteCheckInFlight = false;
        if (!lRes || !lRes.success) return;
        if (lRes.unchanged === true) return;
        if (lRes.rev) state.lastLiteStatusRev = String(lRes.rev);
        lastFullFallbackPollMs = Date.now();
        pollLiveFlowStatus(true);
      }).catch(function(err) {
        console.warn('[Hub Flow Builder] lite status poll note:', err && err.message ? err.message : err);
        liveLiteCheckInFlight = false;
      });
    }
  }, 1000);

  loadBootstrap();
  if (document.fonts && document.fonts.ready && document.fonts.ready.then) {
    document.fonts.ready.then(function() {
      if (state.doc) {
        renderCanvas();
        if (CFG.embed) centerFlowInViewport(false);
      }
    });
  }
'''
}
