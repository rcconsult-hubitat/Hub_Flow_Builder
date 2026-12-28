library(
    name: "HubFlowBuilderCanvasRenderer",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Flow Canvas DAG Auto-Layout, SVG Node/Connector Renderer, Attributes & Sidebar View, and Node Modals for Hub Flow Builder."
)

String getCanvasRendererJs() {
    return '''  function collectActiveDocUsage(doc) {
    var devIdSet = {};
    var localSet = {};
    var hubSet = {};
    var modeHsmSet = {};
    var linkedMap = {};
    var docSchedules = [];
    if (!doc || typeof doc !== 'object') {
      return { devices: [], variables: [], modesAndHsm: [], linkedFlows: [], docSchedules: [] };
    }
    (Array.isArray(doc.localVariables) ? doc.localVariables : []).forEach(function(lv) {
      if (lv && lv.name) localSet[String(lv.name).trim()] = true;
    });
    var addDevId = function(rawId) {
      if (rawId === null || rawId === undefined) return;
      var s = String(rawId).trim();
      if (/^[0-9]+$/.test(s)) devIdSet[s] = true;
    };
    var addVar = function(sc, nm) {
      var clean = String(nm || '').trim();
      if (!clean) return;
      if (String(sc || 'local').toLowerCase() === 'global') hubSet[clean] = true;
      else localSet[clean] = true;
    };
    var addRefStr = function(ref) {
      var s = String(ref || '').trim();
      if (s.indexOf('global:') === 0) addVar('global', s.substring(7));
      else if (s.indexOf('local:') === 0) addVar('local', s.substring(6));
    };
    var addModeRef = function(mVal) {
      if (mVal === null || mVal === undefined || mVal === '') return;
      var lbl = modeLabel(mVal);
      if (lbl) modeHsmSet['Mode: ' + lbl] = true;
    };
    var addHsmRef = function(prefix, rawVal) {
      if (rawVal === null || rawVal === undefined || rawVal === '') return;
      modeHsmSet[prefix + ': ' + stateValueLabel(String(rawVal))] = true;
    };
    var scanTokens = function(txt) {
      var s = String(txt || '');
      if (s.indexOf('%') === -1) return;
      var parts = s.split('%');
      for (var i = 1; i < parts.length - 1; i += 2) {
        var tok = parts[i].trim();
        if (!tok || tok === 'device' || tok === 'value' || tok === 'date' || tok === 'time' || tok === 'now' || tok === 'lowBatterySummary' || tok === 'inactiveDevicesSummary') continue;
        if (tok.indexOf('global.') === 0) addVar('global', tok.substring(7));
        else if (tok.indexOf('local.') === 0) addVar('local', tok.substring(6));
        else {
          var isHv = (state.hubVariables || []).some(function(hv) { return String(hv.name || '').toLowerCase() === tok.toLowerCase(); });
          if (isHv) addVar('global', tok);
          else addVar('local', tok);
        }
      }
    };
    var inspectCond = function(c) {
      if (!c || typeof c !== 'object') return;
      var cfg = (c.config && typeof c.config === 'object') ? c.config : c;
      if (Array.isArray(cfg.deviceIds)) cfg.deviceIds.forEach(addDevId);
      if (Array.isArray(cfg.sensorDeviceIds)) cfg.sensorDeviceIds.forEach(addDevId);
      if (cfg.sourceDeviceId !== undefined && cfg.sourceDeviceId !== null && cfg.sourceDeviceId !== '') addDevId(cfg.sourceDeviceId);
      if (cfg.deviceId !== undefined) addDevId(cfg.deviceId);
      if (c.type === 'variable') {
        addVar(cfg.scope || 'local', cfg.varName);
        if (cfg.compareSource === 'variable') addVar(cfg.compareScope || 'local', cfg.compareVarName);
        else if (cfg.compareSource === 'device') addDevId(cfg.compareDeviceId);
      } else if (c.type === 'systemMode') {
        var mArr = Array.isArray(cfg.modeIds) && cfg.modeIds.length ? cfg.modeIds : (Array.isArray(cfg.modes) ? cfg.modes : []);
        mArr.forEach(addModeRef);
      } else if (c.type === 'hsmStatus') {
        var sArr = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
        sArr.forEach(function(st) { addHsmRef('HSM', st); });
      } else if (c.type === 'hsmAlert') {
        var aArr = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : []);
        aArr.forEach(function(al) { addHsmRef('HSM Alert', al); });
      }
    };
    var addOutgoingFlow = function(targetType, targetId, opVerb) {
      if (targetId === null || targetId === undefined || targetId === '') return;
      var tid = Number(targetId);
      if (!tid || isNaN(tid)) return;
      var tt = targetType === 'ruleMachine' ? 'ruleMachine' : 'flow';
      var key = 'out:' + tt + ':' + tid;
      if (linkedMap[key]) return;
      if (tt === 'ruleMachine') {
        var rm = (state.rmRules || []).find(function(x) { return Number(x.id) === tid; });
        var rmName = rm ? rm.name : ('RM Rule #' + tid);
        linkedMap[key] = { key: key, dir: 'out', targetType: 'ruleMachine', id: tid, label: opVerb + ': ' + rmName + ' (RM)' };
      } else {
        var fr = (state.flows || []).find(function(x) { return Number(x.id) === tid; });
        var frName = fr ? fr.name : ('Flow #' + tid);
        linkedMap[key] = { key: key, dir: 'out', targetType: 'flow', id: tid, label: opVerb + ': ' + frName };
      }
    };
    var inspectNodeCfg = function(kind, type, cfg) {
      if (!cfg || typeof cfg !== 'object') return;
      if (Array.isArray(cfg.deviceIds)) cfg.deviceIds.forEach(addDevId);
      if (Array.isArray(cfg.sensorDeviceIds)) cfg.sensorDeviceIds.forEach(addDevId);
      if (cfg.sourceDeviceId !== undefined && cfg.sourceDeviceId !== null && cfg.sourceDeviceId !== '') addDevId(cfg.sourceDeviceId);
      if (cfg.deviceId !== undefined) addDevId(cfg.deviceId);
      if (kind === 'trigger') {
        if (type === 'variable') {
          addVar('global', cfg.varName);
          if (cfg.compareSource === 'variable') addVar(cfg.compareScope || 'local', cfg.compareVarName);
          else if (cfg.compareSource === 'device') addDevId(cfg.compareDeviceId);
        } else if (type === 'systemMode') {
          var tmArr = Array.isArray(cfg.modeIds) && cfg.modeIds.length ? cfg.modeIds : (Array.isArray(cfg.modes) ? cfg.modes : []);
          tmArr.forEach(addModeRef);
          var fmArr = Array.isArray(cfg.fromModeIds) && cfg.fromModeIds.length ? cfg.fromModeIds : (Array.isArray(cfg.fromModes) ? cfg.fromModes : []);
          fmArr.forEach(addModeRef);
        } else if (type === 'systemStart') {
          docSchedules.push('On System Start');
        } else if (type === 'hsmStatus') {
          var tsArr = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
          tsArr.forEach(function(st) { addHsmRef('HSM', st); });
        } else if (type === 'hsmAlert') {
          var taArr = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : []);
          taArr.forEach(function(al) { addHsmRef('HSM Alert', al); });
        } else if (type === 'timeOfDay') {
          if (cfg.timeSource === 'variable' || cfg.timeVariable) {
            addVar('global', cfg.timeVariable);
            docSchedules.push('At %' + cfg.timeVariable + '%');
          } else {
            docSchedules.push('At ' + (cfg.time || '00:00'));
          }
        } else if (type === 'periodic') {
          docSchedules.push(cfg.cronExpression ? ('Cron ' + cfg.cronExpression) : ('Every ' + (cfg.everyValue || 5) + ' ' + (cfg.everyUnit || 'minutes')));
        } else if (type === 'deviceHealth') {
          if (docSchedules.indexOf('Device Health Check (every 15m)') === -1) docSchedules.push('Device Health Check (every 15m)');
        } else if (type === 'sunriseSunset') {
          docSchedules.push(formatTimePointVerbose(cfg.anchor || 'sunset', '00:00', cfg.offsetMinutes));
        }
      }
      if (kind === 'action') {
        if (type === 'setVariable') {
          addVar(cfg.scope || 'local', cfg.varName);
          if (cfg.operation === 'fromVariable') addVar(cfg.sourceScope || 'local', cfg.sourceVarName);
          else if (cfg.operation === 'fromDevice') addDevId(cfg.sourceDeviceId);
          scanTokens(cfg.value);
        } else if (type === 'setMode') {
          addModeRef(cfg.modeId !== undefined && cfg.modeId !== null && cfg.modeId !== '' ? cfg.modeId : cfg.modeName);
        } else if (type === 'setModeLighting' && cfg.presets && typeof cfg.presets === 'object') {
          Object.keys(cfg.presets).forEach(function(mk) {
            var pe = cfg.presets[mk];
            if (mk !== 'default' && pe && (pe.action === 'on' || pe.action === 'off')) addModeRef(mk);
          });
        } else if (type === 'setHsm') {
          addHsmRef('HSM', cfg.operation || 'disarm');
        } else if (type === 'runFlow') {
          var opMap = { run: 'Calls', pause: 'Pauses', resume: 'Resumes', stop: 'Stops', cancelWaits: 'Stops' };
          addOutgoingFlow(cfg.targetType || 'flow', cfg.targetFlowId, opMap[cfg.operation || 'run'] || 'Calls');
        } else if (type === 'cancelPendingWaits' && cfg.targetFlowId && Number(cfg.targetFlowId) !== Number(state.activeFlowId)) {
          addOutgoingFlow('flow', cfg.targetFlowId, 'Cancels waits');
        }
      }
      ['levelVar', 'positionVar', 'volumeVar', 'ctVar', 'deltaVar', 'valueVar', 'secondsVar', 'heatingSetpointVar', 'coolingSetpointVar'].forEach(function(rk) {
        addRefStr(cfg[rk]);
      });
      if (kind === 'wait' && type === 'waitUntilTime' && cfg.timeVariable) {
        addVar('global', cfg.timeVariable);
      }
      if (kind === 'wait' && type === 'waitForEvent') {
        inspectNodeCfg('trigger', cfg.eventType || 'switch', cfg);
      }
      scanTokens(cfg.message);
      scanTokens(cfg.text);
    };
    var walkCondGrp = function(grp) {
      if (!grp || typeof grp !== 'object') return;
      if (Array.isArray(grp.conditions)) grp.conditions.forEach(inspectCond);
      if (Array.isArray(grp.groups)) grp.groups.forEach(walkCondGrp);
    };
    if (doc.requiredExpression) {
      walkCondGrp(doc.requiredExpression);
    }
    (Array.isArray(doc.nodes) ? doc.nodes : []).forEach(function(n) {
      if (!n || typeof n !== 'object') return;
      var cfg = (n.config && typeof n.config === 'object') ? n.config : {};
      inspectNodeCfg(n.kind, n.type, cfg);
      if (n.kind === 'trigger' && Array.isArray(cfg.additionalTriggers)) {
        cfg.additionalTriggers.forEach(function(sub) {
          if (sub && typeof sub === 'object') inspectNodeCfg('trigger', sub.type, sub.config || {});
        });
      }
      if (n.kind === 'action' && Array.isArray(cfg.additionalActions)) {
        cfg.additionalActions.forEach(function(sub) {
          if (sub && typeof sub === 'object') inspectNodeCfg('action', sub.type, sub.config || {});
        });
      }
      walkCondGrp(cfg);
      if (Array.isArray(cfg.branches)) {
        cfg.branches.forEach(walkCondGrp);
      }
      if (cfg.action && typeof cfg.action === 'object') {
        inspectNodeCfg('action', cfg.action.type, cfg.action.config || {});
      }
      if (Array.isArray(cfg.actions)) {
        cfg.actions.forEach(function(ao) {
          if (ao && typeof ao === 'object') inspectNodeCfg('action', ao.type, ao.config || {});
        });
      }
      if (cfg.stopWhen) {
        walkCondGrp(cfg.stopWhen);
      }
    });

    (state.flows || []).forEach(function(other) {
      if (!other || Number(other.id) === Number(state.activeFlowId)) return;
      var outLinks = Array.isArray(other.outgoingFlowLinks) ? other.outgoingFlowLinks : [];
      var hitsSelf = outLinks.some(function(lk) {
        return lk && lk.targetType === 'flow' && Number(lk.targetFlowId) === Number(state.activeFlowId);
      });
      if (hitsSelf) {
        var inKey = 'in:flow:' + other.id;
        linkedMap[inKey] = { key: inKey, dir: 'in', targetType: 'flow', id: Number(other.id), label: 'Called by: ' + (other.name || ('Flow #' + other.id)) };
      }
    });

    var devItems = sortByAlphaLabel(Object.keys(devIdSet).map(function(id) {
      return { id: id, name: devLabel(id) };
    }), function(d) { return d.name; });

    var varItems = [];
    Object.keys(localSet).forEach(function(nm) { varItems.push({ scope: 'local', name: nm, label: 'Local: ' + nm }); });
    Object.keys(hubSet).forEach(function(nm) { varItems.push({ scope: 'global', name: nm, label: 'Global: ' + nm }); });
    varItems = sortByAlphaLabel(varItems, function(v) { return v.name + '_' + v.scope; });

    var modeHsmItems = sortByAlphaLabel(Object.keys(modeHsmSet), function(x) { return x; });
    var linkedItems = sortByAlphaLabel(Object.keys(linkedMap).map(function(k) { return linkedMap[k]; }), function(x) { return x.label; });

    return {
      devices: devItems,
      variables: varItems,
      modesAndHsm: modeHsmItems,
      linkedFlows: linkedItems,
      docSchedules: docSchedules
    };
  }
''' + "\n" + '''
  function renderFlowAttributesPanel() {
    var panelEl = document.getElementById('flowAttributesPanel');
    var bodyEl = document.getElementById('attrPanelBody');
    var hdrBtn = document.getElementById('attrPanelToggleBtn');
    if (!panelEl || !bodyEl) return;

    panelEl.classList.toggle('is-open', Boolean(state.attrPanelOpen));
    if (hdrBtn) hdrBtn.setAttribute('aria-expanded', state.attrPanelOpen ? 'true' : 'false');

    if (!state.activeFlowId || !state.doc) {
      bodyEl.innerHTML = '<div style="color:var(--hfb-muted);font-size:0.875rem;">Select a Flow above to view its attributes.</div>';
      var listEmpty = document.getElementById('flowListEl');
      if (listEmpty) listEmpty.style.paddingBottom = Math.max(panelEl.offsetHeight + 10, 48) + 'px';
      return;
    }

    var usage = collectActiveDocUsage(state.doc);
    var createdTs = state.activeFlowCreatedAt || state.doc.createdAt || null;
    var createdTxt = createdTs ? formatDateTimeForHub(createdTs) : '--';
    var lastModTs = state.activeFlowLastModifiedAt || createdTs || null;
    var lastModTxt = lastModTs ? formatDateTimeForHub(lastModTs) : '--';
    var originTxt = state.activeFlowOrigin || state.doc.origin || 'Manually';

    var trigTs = state.activeFlowLastTriggeredAt || null;
    var runCnt = Number(state.activeFlowRunCount || 0);
    var trigTxt = (trigTs ? formatDateTimeForHub(trigTs) : 'Never') + ' · ' + runCnt + ' run' + (runCnt === 1 ? '' : 's');

    var lsExecAttr = (state.liveStatus && state.liveStatus.executionState) ? state.liveStatus.executionState : null;
    var isVerbAttr = Boolean(state.verboseStatusLabels || (lsExecAttr && lsExecAttr.verbose));
    var stToneAttr = state.paused ? 'muted' : (lsExecAttr && lsExecAttr.tone ? lsExecAttr.tone : 'ok');
    var stLblAttr = state.paused ? 'Paused' : (lsExecAttr && lsExecAttr.label ? lsExecAttr.label : 'Ready');
    var stPillClsAttr = stToneAttr === 'ok' ? 'hfb-pill-ok' : (stToneAttr === 'info' ? 'hfb-pill-info' : (stToneAttr === 'warn' ? 'hfb-pill-warn' : 'hfb-pill-muted'));
    var stDetBaseAttr = (!state.paused && lsExecAttr && lsExecAttr.detail) ? String(lsExecAttr.detail) : '';
    var stCountdownHtmlAttr = '';
    if (!state.paused && lsExecAttr && lsExecAttr.nextDueEpoch) {
      var stRemAttr = Math.max(Math.ceil((Number(lsExecAttr.nextDueEpoch) - Date.now()) / 1000), 0);
      stCountdownHtmlAttr = ' <span data-hfb-due="' + Number(lsExecAttr.nextDueEpoch) + '" data-hfb-mode="paren">(' + stRemAttr + 's)</span>';
    }
    var stateAttrHtml = isVerbAttr
      ? ('<span class="hfb-pill is-verbose ' + stPillClsAttr + '"><span>' + esc(stLblAttr) + stCountdownHtmlAttr + '</span></span>' +
          (stDetBaseAttr && stDetBaseAttr !== stLblAttr ? ('<div style="color:var(--hfb-muted);font-size:0.875rem;margin-top:3px;">' + esc(stDetBaseAttr) + '</div>') : ''))
      : ('<span class="hfb-pill ' + stPillClsAttr + '">' + esc(stLblAttr) + '</span>' +
          (stDetBaseAttr ? (' <span style="color:var(--hfb-muted);font-size:0.875rem;">&middot; ' + esc(stDetBaseAttr) + stCountdownHtmlAttr + '</span>') : stCountdownHtmlAttr));

    var retrigLbl = RETRIGGER_LABELS[state.doc.retriggerMode || 'restart'] || humanizeCamel(state.doc.retriggerMode || 'restart');
    var pWaits = (state.liveStatus && Array.isArray(state.liveStatus.pendingWaits)) ? state.liveStatus.pendingWaits : [];
    var tStays = (state.liveStatus && Array.isArray(state.liveStatus.triggerStaysTimers)) ? state.liveStatus.triggerStaysTimers : [];
    var aRepeats = (state.liveStatus && state.liveStatus.activeRepeats && typeof state.liveStatus.activeRepeats === 'object') ? Object.keys(state.liveStatus.activeRepeats).length : 0;
    var waitSummaryHtml = '0 active waits';
    var summaryParts = [];
    if (pWaits.length > 0) {
      var pwDue = pWaits[0].resumeEpoch || pWaits[0].holdDeadlineEpoch || pWaits[0].timeoutEpoch || null;
      if (pwDue) {
        var pwRem = Math.max(Math.ceil((Number(pwDue) - Date.now()) / 1000), 0);
        summaryParts.push(pWaits.length + ' waiting <span data-hfb-due="' + Number(pwDue) + '" data-hfb-mode="paren">(' + pwRem + 's)</span>');
      } else {
        var firstRem = (pWaits[0].remainingSeconds !== null && pWaits[0].remainingSeconds !== undefined) ? (' (' + pWaits[0].remainingSeconds + 's)') : '';
        summaryParts.push(esc(pWaits.length + ' waiting' + firstRem));
      }
    }
    if (tStays.length > 0) {
      var tsDue = tStays[0].deadlineEpoch || null;
      if (tsDue) {
        var tsRem = Math.max(Math.ceil((Number(tsDue) - Date.now()) / 1000), 0);
        summaryParts.push(tStays.length + ' trigger wait <span data-hfb-due="' + Number(tsDue) + '" data-hfb-mode="paren">(' + tsRem + 's)</span>');
      } else {
        summaryParts.push(esc(tStays.length + ' trigger wait'));
      }
    }
    if (aRepeats > 0) {
      summaryParts.push(esc(aRepeats + ' repeat' + (aRepeats === 1 ? '' : 's')));
    }
    if (summaryParts.length > 0) waitSummaryHtml = summaryParts.join(' &middot; ');

    var schedTxt = 'None';
    if (!state.paused && state.activeFlowNextScheduleEpoch) {
      var nxtStr = formatDateTimeForHub(state.activeFlowNextScheduleEpoch);
      schedTxt = (state.activeFlowNextScheduleLabel ? (state.activeFlowNextScheduleLabel + ' · ') : '') + nxtStr;
    } else if (usage.docSchedules.length > 0) {
      schedTxt = usage.docSchedules.join(', ') + (state.paused ? ' (Paused)' : '');
    }

    var mutedNone = '<span style="color:var(--hfb-muted);font-size:0.875rem;">None</span>';

    var devHtml = usage.devices.length === 0
      ? mutedNone
      : ('<div class="hfb-attr-chips is-stacked">' + usage.devices.map(function(d) {
          return '<a href="/device/edit/' + encodeURIComponent(d.id) + '" target="_blank" class="hfb-attr-chip" title="Open ' + esc(d.name) + ' (#' + esc(d.id) + ')">' + esc(d.name) + '</a>';
        }).join('') + '</div>');

    var varHtml = usage.variables.length === 0
      ? mutedNone
      : ('<div class="hfb-attr-chips">' + usage.variables.map(function(v) {
          return '<button type="button" class="hfb-attr-chip hfb-attr-var-btn" title="Open Variables Manager">' + esc(v.label) + '</button>';
        }).join('') + '</div>');

    var modeHsmHtml = usage.modesAndHsm.length === 0
      ? mutedNone
      : ('<div class="hfb-attr-chips">' + usage.modesAndHsm.map(function(item) {
          return '<span class="hfb-attr-chip">' + esc(item) + '</span>';
        }).join('') + '</div>');

    var linkedHtml = usage.linkedFlows.length === 0
      ? mutedNone
      : ('<div class="hfb-attr-chips">' + usage.linkedFlows.map(function(lk) {
          if (lk.targetType === 'ruleMachine') {
            return '<a href="/installedapp/configure/' + encodeURIComponent(lk.id) + '" target="_blank" class="hfb-attr-chip" title="Open Rule Machine Rule #' + esc(lk.id) + '">' + esc(lk.label) + '</a>';
          }
          return '<button type="button" class="hfb-attr-chip hfb-attr-flow-btn" data-link-fid="' + esc(lk.id) + '" title="Switch to Flow #' + esc(lk.id) + '">' + esc(lk.label) + '</button>';
        }).join('') + '</div>');

    var verNum = Number(state.activeFlowVersion || 1);
    var histBtnEl = document.getElementById('historyDrawerBtn');
    if (histBtnEl) {
      histBtnEl.style.display = state.flowHistoryEnabled ? '' : 'none';
      if (histBtnEl.parentElement && histBtnEl.parentElement.classList.contains('hfb-attr-ftr-grid')) {
        histBtnEl.parentElement.style.gridTemplateColumns = state.flowHistoryEnabled ? '1fr 1fr' : '1fr';
      }
    }
    var verRowHtml = state.flowHistoryEnabled
      ? ('<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-rotate-left"></i><span>Version</span></span></div>' +
          '<div class="hfb-attr-val"><button type="button" id="attrVersionHistBtn" class="hfb-attr-chip" title="Open Version History &amp; Revert">v' + verNum + ' &middot; History</button></div>' +
        '</div>')
      : '';
    bodyEl.innerHTML =
      '<div class="hfb-attr-group">' +
        verRowHtml +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-circle-info"></i><span>Origin</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(originTxt) + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-clock"></i><span>Creation date</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(createdTxt) + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-clock"></i><span>Last modified</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(lastModTxt) + '</div>' +
        '</div>' +
      '</div>' +
      '<div class="hfb-attr-group">' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-circle-play"></i><span>State</span></span></div>' +
          '<div class="hfb-attr-val" style="display:flex;align-items:center;gap:4px;flex-wrap:wrap;">' + stateAttrHtml + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-bolt"></i><span>Last triggered &amp; runs</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(trigTxt) + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-hourglass-half"></i><span>Re-trigger &amp; active waits</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(retrigLbl) + ' &middot; ' + waitSummaryHtml + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-stopwatch"></i><span>Schedules &amp; timers</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(schedTxt) + '</div>' +
        '</div>' +
      '</div>' +
      '<div class="hfb-attr-group">' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-lightbulb"></i><span>Devices in use</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:0.75rem;">' + usage.devices.length + '</span></div>' +
          devHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-brackets-curly"></i><span>Variables in use</span><button type="button" id="attrManageVarsBtn" class="hfb-attr-plus-btn" title="Manage Flow Local Variables &amp; Hubitat Global Variables" aria-label="Manage Variables"><i class="fa-regular fa-plus"></i></button></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:0.75rem;">' + usage.variables.length + '</span></div>' +
          varHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-shield-halved"></i><span>Modes &amp; HSM in use</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:0.75rem;">' + usage.modesAndHsm.length + '</span></div>' +
          modeHsmHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-diagram-project"></i><span>Linked flows</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:0.75rem;">' + usage.linkedFlows.length + '</span></div>' +
          linkedHtml +
        '</div>' +
      '</div>';

    var attrVerBtn = document.getElementById('attrVersionHistBtn');
    if (attrVerBtn) {
      attrVerBtn.onclick = function() {
        if (typeof openHistoryModal === 'function') openHistoryModal();
      };
    }

    var attrVarsPlusBtn = document.getElementById('attrManageVarsBtn');
    if (attrVarsPlusBtn) {
      attrVarsPlusBtn.onclick = function() {
        if (typeof openVariablesManagerModal === 'function') openVariablesManagerModal();
      };
    }

    bodyEl.querySelectorAll('.hfb-attr-var-btn').forEach(function(b) {
      b.onclick = function() {
        if (typeof openVariablesManagerModal === 'function') openVariablesManagerModal();
      };
    });

    bodyEl.querySelectorAll('.hfb-attr-flow-btn').forEach(function(b) {
      b.onclick = function() {
        var targetRid = Number(b.getAttribute('data-link-fid'));
        if (!targetRid || targetRid === state.activeFlowId) return;
        requestSwitchToFlow(targetRid);
      };
    });

    var listEl = document.getElementById('flowListEl');
    if (listEl) {
      listEl.style.paddingBottom = Math.max(panelEl.offsetHeight + 10, 48) + 'px';
    }
  }

  function syncTitleInputSize() {
    var nameEl = document.getElementById('flowNameInput');
    var mirrorEl = document.getElementById('flowNameMirror');
    if (!nameEl) return;
    var txt = nameEl.value || nameEl.placeholder || '';
    nameEl.title = nameEl.value || '';
    if (mirrorEl) mirrorEl.textContent = txt + ' ';
  }

  function syncToolbar() {
    var hasFlow = Boolean(state.activeFlowId);
    var nameEl = document.getElementById('flowNameInput');
    nameEl.disabled = !hasFlow;
    nameEl.value = state.activeFlowName || '';
    syncTitleInputSize();
    ['jsonEditorBtn', 'runNowBtn', 'simulateBtn', 'resetFlowStateBtn', 'historyDrawerBtn', 'traceDrawerBtn', 'deleteFlowBtn', 'saveFlowBtn'].forEach(function(btnId) {
      var bEl = document.getElementById(btnId);
      if (bEl) bEl.disabled = !hasFlow;
    });
    var verBadge = document.getElementById('toolbarVersionBadge');
    var verTxt = document.getElementById('toolbarVersionText');
    if (verBadge) {
      verBadge.style.display = (hasFlow && state.flowHistoryEnabled) ? 'inline-flex' : 'none';
      verBadge.disabled = !hasFlow;
      if (verTxt) verTxt.textContent = 'v' + Number(state.activeFlowVersion || 1);
    }
    var tbPauseBtn = document.getElementById('toolbarPauseBtn');
    var tbPauseIco = document.getElementById('toolbarPauseBtnIcon');
    if (tbPauseBtn) {
      tbPauseBtn.style.display = hasFlow ? 'inline-flex' : 'none';
      tbPauseBtn.disabled = !hasFlow;
      var isPaused = Boolean(state.paused);
      tbPauseBtn.classList.toggle('is-paused', isPaused);
      tbPauseBtn.classList.toggle('is-active', !isPaused);
      var pTitle = isPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
      tbPauseBtn.setAttribute('title', pTitle);
      tbPauseBtn.setAttribute('aria-label', pTitle);
      if (tbPauseIco) tbPauseIco.className = 'fa-regular ' + (isPaused ? 'fa-pause' : 'fa-play');
    }
    document.getElementById('layoutDirLabel').textContent = state.layoutDir === 'TB' ? 'Top-Down' : 'Left-Right';
    var alignBtn = document.getElementById('autoAlignBtn');
    if (alignBtn) {
      alignBtn.disabled = !hasFlow;
      var hasCust = hasFlow && hasCustomCanvasPositions(state.doc, state.layoutDir);
      alignBtn.classList.toggle('has-custom-pos', Boolean(hasCust));
      alignBtn.setAttribute('title', hasCust ? 'Reset manually dragged blocks back into crossing-free columns' : 'Auto-align blocks into crossing-free columns');
    }
  }

''' + "\n" + '''
  function closeInspectorPaneImmediate() {
    document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
      if (dd._pvClose) dd._pvClose();
    });
    var insBody = document.getElementById('inspectorBody');
    cleanupCanvasPrimeDropdowns(insBody);
    state.selectedNodeId = null;
    var insDrw = document.getElementById('inspectorDrawer');
    if (insDrw) insDrw.style.display = 'none';
  }

  function requestSwitchToFlow(targetRid) {
    var rid = Number(targetRid);
    if (!rid || rid === Number(state.activeFlowId)) return;
    var insDrw = document.getElementById('inspectorDrawer');
    if (document.activeElement && insDrw && insDrw.contains(document.activeElement)) {
      try { document.activeElement.blur(); } catch (eBlur) {}
    }
    var executeSwitch = function() {
      closeInspectorPaneImmediate();
      apiGet('/api/flows/get', { flowId: rid }).then(function(res) {
        if (res && res.success) applyLoadedFlow(res);
      });
    };
    if (state.dirty) {
      document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
        if (dd._pvClose) dd._pvClose();
      });
      openConfirmModal('Discard Unsaved Changes', 'Close the step editor, discard unsaved changes to <strong>' + esc(state.activeFlowName) + '</strong>, and switch flows?', 'Discard & Switch', true, executeSwitch);
      return;
    }
    executeSwitch();
  }

  var sidebarSeenSigById = {};
  var sidebarFlashUntilById = {};
  var sidebarFlashTimer = null;
  var sidebarSeededOnce = false;

  function scheduleSidebarFlashCleanup() {
    if (sidebarFlashTimer) clearTimeout(sidebarFlashTimer);
    var nowMs = Date.now();
    var earliest = null;
    Object.keys(sidebarFlashUntilById).forEach(function(fid) {
      var u = Number(sidebarFlashUntilById[fid] || 0);
      if (u <= nowMs) delete sidebarFlashUntilById[fid];
      else if (earliest === null || u < earliest) earliest = u;
    });
    if (earliest !== null) {
      sidebarFlashTimer = setTimeout(function() {
        sidebarFlashTimer = null;
        renderFlowSidebar();
        scheduleSidebarFlashCleanup();
      }, Math.max(earliest - nowMs + 40, 80));
    }
  }

  function computeSidebarItemModel(r) {
    var fidStr = String(r.id);
    var isPaused = Boolean(r.paused);
    var pIcon = isPaused ? 'fa-pause' : 'fa-play';
    var pTitle = isPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
    var es = r.executionState || {};
    var isVerbSb = Boolean(state.verboseStatusLabels || es.verbose);
    var isEngineOffSb = (es.code === 'enginePaused');
    var isSelfExecuting = Boolean(r.id === state.activeFlowId && state.liveExecAnimNodeId && !isPaused && !isEngineOffSb);
    var baseLbl = isSelfExecuting ? 'Executing' : ((isVerbSb ? (es.label || es.shortLabel) : es.shortLabel) || (isPaused ? 'Paused' : ((r.pendingWaitCount || 0) > 0 ? ('Waiting (' + r.pendingWaitCount + ')') : 'Ready')));
    var dueEpSb = (!isPaused && !isSelfExecuting && isVerbSb && es.nextDueEpoch) ? Number(es.nextDueEpoch) : 0;
    var shortLbl = baseLbl;
    if (dueEpSb > 0) {
      var remSb = Math.max(Math.ceil((dueEpSb - Date.now()) / 1000), 0);
      shortLbl = baseLbl + ' \u00b7 ' + remSb + 's';
    }
    var tone = isSelfExecuting ? 'info' : (es.tone || (isPaused ? 'muted' : ((r.pendingWaitCount || 0) > 0 ? 'info' : 'ok')));
    var pillCls = tone === 'ok' ? 'hfb-pill-ok' : (tone === 'info' ? 'hfb-pill-info' : (tone === 'warn' ? 'hfb-pill-warn' : 'hfb-pill-muted'));
    var pillTitle = String(es.detail ? (baseLbl + ' \u00b7 ' + es.detail) : (es.label || baseLbl));
    var curSig = String(isPaused) + '|' + String(isVerbSb) + '|' + baseLbl + '|' + pillTitle + '|' + String(r.lastExecSeq || 0);
    if (!sidebarSeededOnce || sidebarSeenSigById[fidStr] === undefined) {
      sidebarSeenSigById[fidStr] = curSig;
    } else if (sidebarSeenSigById[fidStr] !== curSig) {
      sidebarSeenSigById[fidStr] = curSig;
      sidebarFlashUntilById[fidStr] = Date.now() + 1150;
      scheduleSidebarFlashCleanup();
    }
    var sbFlashCls = (sidebarFlashUntilById[fidStr] && sidebarFlashUntilById[fidStr] > Date.now()) ? ' hfb-pill-flash-once' : '';
    return {
      isPaused: isPaused,
      isVerbose: isVerbSb,
      pIcon: pIcon,
      pTitle: pTitle,
      baseLbl: baseLbl,
      shortLbl: shortLbl,
      dueEpoch: dueEpSb,
      pillFullCls: 'hfb-pill' + (isVerbSb ? ' is-verbose ' : ' ') + pillCls + sbFlashCls,
      pillTitle: pillTitle,
      isActive: (Number(r.id) === Number(state.activeFlowId))
    };
  }

  function ensureFlowSidebarDelegation(box) {
    if (!box || box._hfbSidebarBound) return;
    box._hfbSidebarBound = true;
    var pendingDownFid = null;
    var pendingDownTs = 0;

    box.addEventListener('mousedown', function(e) {
      if (e.button !== undefined && e.button !== 0) return;
      if (e.target && e.target.closest && e.target.closest('button[data-pause-fid]')) {
        pendingDownFid = null;
        return;
      }
      var itemEl = e.target && e.target.closest ? e.target.closest('.hfb-flow-item') : null;
      if (!itemEl) {
        pendingDownFid = null;
        return;
      }
      pendingDownFid = Number(itemEl.getAttribute('data-fid'));
      pendingDownTs = Date.now();
    });

    box.addEventListener('mouseup', function(e) {
      if (!pendingDownFid) return;
      var fid = pendingDownFid;
      var dt = Date.now() - pendingDownTs;
      pendingDownFid = null;
      if (e.target && e.target.closest && e.target.closest('button[data-pause-fid]')) return;
      if (dt < 1200) {
        box._lastHandledSwitchFid = fid;
        box._lastHandledSwitchTs = Date.now();
        requestSwitchToFlow(fid);
      }
    });

    box.addEventListener('click', function(e) {
      var pauseBtn = e.target && e.target.closest ? e.target.closest('button[data-pause-fid]') : null;
      if (pauseBtn) {
        e.preventDefault();
        e.stopPropagation();
        var prid = Number(pauseBtn.getAttribute('data-pause-fid'));
        var curPaused = pauseBtn.getAttribute('data-paused') === 'true';
        pauseBtn.disabled = true;
        apiPost('/api/flows/pause', { flowId: prid, paused: !curPaused }).then(function(res) {
          pauseBtn.disabled = false;
          if (res && res.success) {
            if (res.summary && Array.isArray(res.summary.flows)) {
              state.flows = res.summary.flows;
            }
            if (Number(prid) === Number(state.activeFlowId)) {
              state.paused = Boolean(res.paused);
              syncToolbar();
              renderFlowAttributesPanel();
              pollLiveFlowStatus();
            }
            renderFlowSidebar();
            broadcastFlowPauseSync({ flowId: prid, paused: Boolean(res.paused) });
          }
        }).catch(function() { pauseBtn.disabled = false; });
        return;
      }
      var itemEl = e.target && e.target.closest ? e.target.closest('.hfb-flow-item') : null;
      if (!itemEl) return;
      var rid = Number(itemEl.getAttribute('data-fid'));
      if (box._lastHandledSwitchFid === rid && (Date.now() - (box._lastHandledSwitchTs || 0)) < 450) return;
      requestSwitchToFlow(rid);
    });
  }

  function renderFlowSidebar() {
    var box = document.getElementById('flowListEl');
    if (!box) return;
    ensureFlowSidebarDelegation(box);
    var q = (state.searchQuery || '').toLowerCase();
    var clrBtn = document.getElementById('flowSearchClearBtn');
    if (clrBtn) clrBtn.style.display = q ? 'inline-flex' : 'none';
    var filtered = state.flows
      .filter(function(r) { return !q || String(r.name || '').toLowerCase().indexOf(q) !== -1; })
      .sort(function(a, b) {
        return String(a.name || '').localeCompare(String(b.name || ''), 'da', { numeric: true, sensitivity: 'base' }) || ((Number(a.id) || 0) - (Number(b.id) || 0));
      });
    if (filtered.length === 0) {
      box.removeAttribute('data-flow-ids');
      box.innerHTML = '<div style="padding:16px;text-align:center;color:var(--hfb-muted);font-size:0.875rem;">No matching flows</div>';
      return;
    }
''' + "\n" + '''
    var sigIds = filtered.map(function(r) { return String(r.id); }).join(',');
    if (box.getAttribute('data-flow-ids') === sigIds) {
      var byId = {};
      filtered.forEach(function(r) { byId[String(r.id)] = r; });
      var existingEls = box.querySelectorAll('.hfb-flow-item');
      if (existingEls.length === filtered.length) {
        existingEls.forEach(function(el) {
          var fidStr = el.getAttribute('data-fid');
          var rObj = byId[fidStr];
          if (!rObj) return;
          var m = computeSidebarItemModel(rObj);
          el.classList.toggle('active', m.isActive);
          el.classList.toggle('is-verbose', m.isVerbose);
          var pBtn = el.querySelector('button[data-pause-fid]');
          if (pBtn) {
            pBtn.className = 'hfb-flow-status-btn ' + (m.isPaused ? 'is-paused' : 'is-active');
            pBtn.setAttribute('data-paused', String(m.isPaused));
            pBtn.setAttribute('title', m.pTitle);
            pBtn.setAttribute('aria-label', m.pTitle);
            var pIco = pBtn.querySelector('i');
            if (pIco) pIco.className = 'fa-regular ' + m.pIcon;
          }
          var tEl = el.querySelector('.hfb-flow-item-title');
          if (tEl && tEl.textContent !== String(rObj.name || '')) {
            tEl.textContent = String(rObj.name || '');
            tEl.setAttribute('title', String(rObj.name || ''));
          }
          var pillEl = el.querySelector('.hfb-pill');
          if (pillEl) {
            pillEl.className = m.pillFullCls;
            pillEl.setAttribute('title', m.pillTitle);
            if (m.dueEpoch > 0) {
              pillEl.setAttribute('data-hfb-due', String(m.dueEpoch));
              pillEl.setAttribute('data-hfb-mode', 'label-due');
              pillEl.setAttribute('data-hfb-prefix', m.baseLbl);
            } else {
              pillEl.removeAttribute('data-hfb-due');
              pillEl.removeAttribute('data-hfb-mode');
              pillEl.removeAttribute('data-hfb-prefix');
            }
            if (pillEl.textContent !== m.shortLbl) pillEl.textContent = m.shortLbl;
          }
        });
        sidebarSeededOnce = true;
        return;
      }
    }
    box.setAttribute('data-flow-ids', sigIds);
    box.innerHTML = filtered.map(function(r) {
      var m = computeSidebarItemModel(r);
      var dueAttrsSb = m.dueEpoch > 0
        ? (' data-hfb-due="' + m.dueEpoch + '" data-hfb-mode="label-due" data-hfb-prefix="' + esc(m.baseLbl) + '"')
        : '';
      var stateTag = '<span class="' + m.pillFullCls + '" title="' + esc(m.pillTitle) + '"' + dueAttrsSb + '>' + esc(m.shortLbl) + '</span>';
      var act = (m.isActive ? ' active' : '') + (m.isVerbose ? ' is-verbose' : '');
      return '<div class="hfb-flow-item' + act + '" data-fid="' + r.id + '">' +
        '<div class="hfb-flow-item-hdr">' +
          '<button type="button" class="hfb-flow-status-btn ' + (m.isPaused ? 'is-paused' : 'is-active') + '" data-pause-fid="' + r.id + '" data-paused="' + m.isPaused + '" title="' + m.pTitle + '" aria-label="' + m.pTitle + '"><i class="fa-regular ' + m.pIcon + '"></i></button>' +
          '<div class="hfb-flow-item-title" title="' + esc(r.name) + '">' + esc(r.name) + '</div>' +
          stateTag +
        '</div>' +
      '</div>';
    }).join('');
    sidebarSeededOnce = true;
  }

  function renderEmptyCanvas() {
    document.getElementById('edgesSvg').innerHTML = '';
    document.getElementById('nodesLayer').innerHTML = '<div style="padding:80px;color:var(--hfb-muted);font-size:1.25rem;">Select a flow on the left or click <strong><i class="fa-regular fa-plus"></i> New Flow</strong> to begin.</div>';
    if (!CFG.embed) renderFlowAttributesPanel();
  }

  function hasCustomCanvasPositions(doc, dirKey) {
    var dk = dirKey || 'TB';
    return Boolean(doc && doc.ui && doc.ui.pos && doc.ui.pos[dk] && Object.keys(doc.ui.pos[dk]).length > 0);
  }

  function setCustomCanvasNodePos(doc, dirKey, nid, x, y) {
    if (!doc || !nid) return;
    var dk = dirKey || 'TB';
    if (!doc.ui || typeof doc.ui !== 'object') doc.ui = {};
    if (!doc.ui.pos || typeof doc.ui.pos !== 'object') doc.ui.pos = {};
    if (!doc.ui.pos[dk] || typeof doc.ui.pos[dk] !== 'object') doc.ui.pos[dk] = {};
    doc.ui.pos[dk][nid] = { x: Math.round(x), y: Math.round(y) };
  }

  function clearCustomCanvasPositions(doc, dirKey) {
    if (!doc || !doc.ui || !doc.ui.pos) return false;
    var dk = dirKey || 'TB';
    var had = Boolean(doc.ui.pos[dk] && Object.keys(doc.ui.pos[dk]).length > 0);
    delete doc.ui.pos[dk];
    if (Object.keys(doc.ui.pos).length === 0) delete doc.ui.pos;
    if (Object.keys(doc.ui).length === 0) delete doc.ui;
    return had;
  }

  function pruneCustomCanvasPosForNode(doc, nid) {
    if (!doc || !doc.ui || !doc.ui.pos || !nid) return;
    ['TB', 'LR'].forEach(function(dk) {
      if (doc.ui.pos[dk]) {
        delete doc.ui.pos[dk][nid];
        if (Object.keys(doc.ui.pos[dk]).length === 0) delete doc.ui.pos[dk];
      }
    });
    if (Object.keys(doc.ui.pos).length === 0) delete doc.ui.pos;
    if (Object.keys(doc.ui).length === 0) delete doc.ui;
  }

  function getOrderedPortsForNode(n, extraPorts) {
    var list = [];
    var pushUniq = function(pt) {
      var k = pt || 'next';
      if (list.indexOf(k) === -1) list.push(k);
    };
    if (n && n.kind === 'decision') {
      var brs = (n.config && Array.isArray(n.config.branches)) ? n.config.branches : [];
      brs.forEach(function(b, idx) {
        var bp = b && b.port ? String(b.port) : ('b' + idx);
        if (bp !== 'else') pushUniq(bp);
      });
      var hasElseBranch = brs.some(function(b) { return b && b.port === 'else'; }) || Boolean(n.config && n.config.hasElse);
      if (hasElseBranch || (Array.isArray(extraPorts) && extraPorts.indexOf('else') !== -1)) {
        pushUniq('else');
      }
    } else if (n && n.kind === 'action' && n.type === 'repeatAction' && ((n.config && n.config.useLoopPort) || (Array.isArray(extraPorts) && extraPorts.indexOf('loop') !== -1))) {
      pushUniq('loop');
      pushUniq('next');
    } else if (n && n.kind === 'wait' && (n.type === 'waitForConditions' || n.type === 'waitForEvent') && ((n.config && Number(n.config.timeoutSeconds || 0) > 0) || (Array.isArray(extraPorts) && extraPorts.indexOf('timeout') !== -1))) {
      pushUniq('next');
      pushUniq('timeout');
    } else {
      pushUniq('next');
    }
    if (Array.isArray(extraPorts)) {
      extraPorts.forEach(function(ep) {
        if (ep !== 'else') pushUniq(ep);
      });
      if (extraPorts.indexOf('else') !== -1) pushUniq('else');
    }
    return list;
  }

  function computePortExitAnchor(p, portIdx, portCount, isTB) {
    if (!p) return { x: 0, y: 0 };
    if (!portCount || portCount <= 1) {
      return isTB
        ? { x: Math.round(p.x + p.w / 2), y: Math.round(p.y + p.h) }
        : { x: Math.round(p.x + p.w), y: Math.round(p.y + p.h / 2) };
    }
    if (isTB) {
      var stepX = Math.min(108, Math.max(52, Math.floor((p.w - 110) / Math.max(portCount - 1, 1))));
      var xOff = Math.round((portIdx - (portCount - 1) / 2) * stepX);
      return { x: Math.round(p.x + p.w / 2 + xOff), y: Math.round(p.y + p.h) };
    }
    var stepY = Math.min(40, Math.max(22, Math.floor((p.h - 36) / Math.max(portCount - 1, 1))));
    var yOff = Math.round((portIdx - (portCount - 1) / 2) * stepY);
    return { x: Math.round(p.x + p.w), y: Math.round(p.y + p.h / 2 + yOff) };
  }
''' + "\n" + '''
  function packLineNoOverlap(items, desiredCenterMap, sizes, gap, isTB) {
    if (!items || items.length === 0) return {};
    var blocks = items.map(function(n) {
      var d = sizes[n.id] || { w: 450, h: 92 };
      var span = isTB ? d.w : d.h;
      var c = (desiredCenterMap[n.id] !== undefined && isFinite(desiredCenterMap[n.id])) ? desiredCenterMap[n.id] : 0;
      return { id: n.id, span: span, pos: c - span / 2 };
    });
    for (var pass = 0; pass < 6; pass++) {
      var moved = false;
      for (var i = 0; i < blocks.length - 1; i++) {
        var overlap = (blocks[i].pos + blocks[i].span + gap) - blocks[i + 1].pos;
        if (overlap > 0.5) {
          blocks[i].pos -= overlap / 2;
          blocks[i + 1].pos += overlap / 2;
          moved = true;
        }
      }
      if (!moved) break;
    }
    var out = {};
    blocks.forEach(function(b) { out[b.id] = Math.round(b.pos); });
    return out;
  }

  function computeAutoLayout(doc, measuredSizes) {
    var sizes = measuredSizes || {};
    var nodes = (doc && doc.nodes) ? doc.nodes : [];
    var edges = (doc && doc.edges) ? doc.edges : [];
    var nodeMap = {};
    var origIndex = {};
    nodes.forEach(function(n, idx) {
      nodeMap[n.id] = n;
      origIndex[n.id] = idx;
    });

    var outPortsRaw = {};
    var rawAdj = {};
    nodes.forEach(function(n) {
      outPortsRaw[n.id] = [];
      rawAdj[n.id] = [];
    });
    edges.forEach(function(e) {
      if (!nodeMap[e.from] || !nodeMap[e.to]) return;
      var pt = e.port || 'next';
      if (outPortsRaw[e.from].indexOf(pt) === -1) outPortsRaw[e.from].push(pt);
      rawAdj[e.from].push(e);
    });

    var orderedPortsMap = {};
    nodes.forEach(function(n) {
      orderedPortsMap[n.id] = getOrderedPortsForNode(n, outPortsRaw[n.id]);
    });

    var portFrac = function(fromId, portName) {
      var plist = orderedPortsMap[fromId] || ['next'];
      if (plist.length <= 1) return 0;
      var idx = plist.indexOf(portName || 'next');
      if (idx === -1) idx = 0;
      return (idx - (plist.length - 1) / 2) / Math.max(plist.length - 1, 1);
    };

    // Break any cycle back-edges via DFS ordered by logical branch ports so rank & Sugiyama sweeps stay strictly DAG
    var visState = {};
    var backEdgeKeys = {};
    function dfsCycleCheck(uid) {
      visState[uid] = 1;
      var uEdges = (rawAdj[uid] || []).slice().sort(function(a, b) {
        return portFrac(uid, a.port) - portFrac(uid, b.port);
      });
      uEdges.forEach(function(e) {
        var vid = e.to;
        var ek = e.from + '|' + (e.port || 'next') + '|' + e.to;
        if (visState[vid] === 1) {
          backEdgeKeys[ek] = true;
        } else if (!visState[vid]) {
          dfsCycleCheck(vid);
        }
      });
      visState[uid] = 2;
    }
    nodes.filter(function(n) { return n.kind === 'trigger'; }).forEach(function(n) {
      if (!visState[n.id]) dfsCycleCheck(n.id);
    });
    nodes.forEach(function(n) {
      if (!visState[n.id]) dfsCycleCheck(n.id);
    });

    var fwdOut = {};
    var fwdIn = {};
    var inDeg = {};
    var hasTriggers = nodes.some(function(n) { return n.kind === 'trigger'; });
    var ranks = {};
    nodes.forEach(function(n) {
      fwdOut[n.id] = [];
      fwdIn[n.id] = [];
      inDeg[n.id] = 0;
      ranks[n.id] = (n.kind === 'trigger' || !hasTriggers) ? 0 : 1;
    });
    edges.forEach(function(e) {
      if (!nodeMap[e.from] || !nodeMap[e.to]) return;
      var ek = e.from + '|' + (e.port || 'next') + '|' + e.to;
      if (backEdgeKeys[ek]) return;
      fwdOut[e.from].push(e);
      fwdIn[e.to].push(e);
      inDeg[e.to]++;
    });

    var queue = nodes.filter(function(n) { return inDeg[n.id] === 0; }).map(function(n) { return n.id; });
    var guard = 0;
    while (queue.length > 0 && guard < 800) {
      guard++;
      var u = queue.shift();
      (fwdOut[u] || []).forEach(function(e) {
        var v = e.to;
        if (ranks[v] < ranks[u] + 1) ranks[v] = ranks[u] + 1;
        inDeg[v]--;
        if (inDeg[v] <= 0) queue.push(v);
      });
    }

    var byRank = {};
    var maxRank = 0;
    nodes.forEach(function(n) {
      var r = ranks[n.id] || 0;
      if (r > maxRank) maxRank = r;
      if (!byRank[r]) byRank[r] = [];
      byRank[r].push(n);
    });

    var orderPos = {};
    var syncRankOrderPos = function(r) {
      var arr = byRank[r] || [];
      arr.forEach(function(n, i) { orderPos[n.id] = i; });
    };
    for (var ri = 0; ri <= maxRank; ri++) syncRankOrderPos(ri);

    // 2-Pass Port-Aware Sugiyama Crossing Minimization (IF -> ELSE-IF -> ELSE left-to-right / top-to-bottom)
    for (var sweep = 0; sweep < 2; sweep++) {
      for (var rd = 1; rd <= maxRank; rd++) {
        var rowD = byRank[rd] || [];
        var weightD = {};
        rowD.forEach(function(n) {
          var ins = fwdIn[n.id] || [];
          if (ins.length === 0) {
            weightD[n.id] = orderPos[n.id];
          } else {
            var sum = 0;
            ins.forEach(function(e) {
              sum += (orderPos[e.from] || 0) + portFrac(e.from, e.port) * 0.36;
            });
            weightD[n.id] = sum / ins.length;
          }
        });
        rowD.sort(function(a, b) {
          var diff = weightD[a.id] - weightD[b.id];
          if (Math.abs(diff) > 0.0001) return diff;
          return (origIndex[a.id] || 0) - (origIndex[b.id] || 0);
        });
        syncRankOrderPos(rd);
      }
      for (var ru = maxRank - 1; ru >= 0; ru--) {
        var rowU = byRank[ru] || [];
        var weightU = {};
        rowU.forEach(function(n) {
          var outs = fwdOut[n.id] || [];
          if (outs.length === 0) {
            weightU[n.id] = orderPos[n.id];
          } else {
            var sumU = 0;
            outs.forEach(function(e) {
              sumU += (orderPos[e.to] || 0) - portFrac(n.id, e.port) * 0.18;
            });
            weightU[n.id] = sumU / outs.length;
          }
        });
        rowU.sort(function(a, b) {
          var diff = weightU[a.id] - weightU[b.id];
          if (Math.abs(diff) > 0.0001) return diff;
          return (orderPos[a.id] || 0) - (orderPos[b.id] || 0);
        });
        syncRankOrderPos(ru);
      }
    }

    var isTB = (state.layoutDir === 'TB');
    var pos = {};
    var reqDim = sizes['__req__'] || { w: 450, h: 96 };
    var CROSS_GAP = isTB ? 42 : 34;
    var CENTER_CROSS = isTB ? 380 : 280;

    // Seed initial centered cross-axis positions & top/left-aligned rank coordinates
    var rankMainCoord = {};
    var curMain = isTB ? (24 + reqDim.h + 56) : (24 + reqDim.w + 76);
    for (var r = 0; r <= maxRank; r++) {
      var row = byRank[r] || [];
      if (row.length === 0) continue;
      rankMainCoord[r] = curMain;
      var totalCross = 0;
      var maxMainSpan = 0;
      var hasBranchLabels = false;
      row.forEach(function(n, idx) {
        var d = sizes[n.id] || { w: 450, h: 92 };
        totalCross += (isTB ? d.w : d.h) + (idx > 0 ? CROSS_GAP : 0);
        var mSpan = isTB ? d.h : d.w;
        if (mSpan > maxMainSpan) maxMainSpan = mSpan;
        if ((orderedPortsMap[n.id] || []).length > 1 || (fwdOut[n.id] || []).some(function(e) { return e.port && e.port !== 'next'; })) {
          hasBranchLabels = true;
        }
      });
      var startCross = CENTER_CROSS - totalCross / 2;
      row.forEach(function(n) {
        var d = sizes[n.id] || { w: 450, h: 92 };
        if (isTB) {
          pos[n.id] = { x: Math.round(startCross), y: Math.round(curMain), w: d.w, h: d.h };
          startCross += d.w + CROSS_GAP;
        } else {
          pos[n.id] = { x: Math.round(curMain), y: Math.round(startCross), w: d.w, h: d.h };
          startCross += d.h + CROSS_GAP;
        }
      });
      var rankGap = isTB ? (hasBranchLabels ? 88 : 66) : (hasBranchLabels ? 112 : 84);
      curMain += maxMainSpan + rankGap;
    }

    var getNodeCenterCross = function(nid) {
      var p = pos[nid];
      return p ? (isTB ? (p.x + p.w / 2) : (p.y + p.h / 2)) : CENTER_CROSS;
    };
    var getPortCross = function(fromId, portName) {
      var p = pos[fromId];
      if (!p) return CENTER_CROSS;
      var plist = orderedPortsMap[fromId] || ['next'];
      var pidx = plist.indexOf(portName || 'next');
      if (pidx === -1) pidx = 0;
      var anc = computePortExitAnchor(p, pidx, plist.length, isTB);
      return isTB ? anc.x : anc.y;
    };

    // Subtree & Parent-Column Relaxation (Downward -> Upward -> Final Downward 1-to-1 straightener)
    for (var relax = 0; relax < 2; relax++) {
      for (var rd2 = 1; rd2 <= maxRank; rd2++) {
        var rNodesD = byRank[rd2] || [];
        if (rNodesD.length === 0) continue;
        var desD = {};
        rNodesD.forEach(function(n) {
          var ins = fwdIn[n.id] || [];
          if (ins.length === 0) {
            desD[n.id] = getNodeCenterCross(n.id);
          } else {
            var s = 0;
            ins.forEach(function(e) { s += getPortCross(e.from, e.port); });
            desD[n.id] = s / ins.length;
          }
        });
        var packedD = packLineNoOverlap(rNodesD, desD, sizes, CROSS_GAP, isTB);
        rNodesD.forEach(function(n) {
          if (isTB) pos[n.id].x = packedD[n.id];
          else pos[n.id].y = packedD[n.id];
        });
      }
      if (relax === 0) {
        for (var ru2 = maxRank - 1; ru2 >= 0; ru2--) {
          var rNodesU = byRank[ru2] || [];
          if (rNodesU.length === 0) continue;
          var desU = {};
          rNodesU.forEach(function(n) {
            var outs = fwdOut[n.id] || [];
            if (outs.length === 0) {
              desU[n.id] = getNodeCenterCross(n.id);
            } else {
              var sU = 0;
              outs.forEach(function(e) { sU += getNodeCenterCross(e.to); });
              desU[n.id] = sU / outs.length;
            }
          });
          var packedU = packLineNoOverlap(rNodesU, desU, sizes, CROSS_GAP, isTB);
          rNodesU.forEach(function(n) {
            if (isTB) pos[n.id].x = packedU[n.id];
            else pos[n.id].y = packedU[n.id];
          });
        }
      }
    }

    // Center Gate & Settings (__req__) cleanly above / left of Rank 0 triggers
    var r0 = byRank[0] || [];
    var reqCenter = CENTER_CROSS;
    if (r0.length > 0) {
      var minR0 = Infinity, maxR0 = -Infinity;
      r0.forEach(function(n) {
        var c = getNodeCenterCross(n.id);
        if (c < minR0) minR0 = c;
        if (c > maxR0) maxR0 = c;
      });
      if (isFinite(minR0)) reqCenter = (minR0 + maxR0) / 2;
    }
    if (isTB) {
      pos['__req__'] = { x: Math.round(reqCenter - reqDim.w / 2), y: 24, w: reqDim.w, h: reqDim.h };
    } else {
      pos['__req__'] = { x: 24, y: Math.round(reqCenter - reqDim.h / 2), w: reqDim.w, h: reqDim.h };
    }

    var minX = 24, minY = 20;
    Object.keys(pos).forEach(function(k) {
      if (pos[k].x < minX) minX = pos[k].x;
      if (pos[k].y < minY) minY = pos[k].y;
    });
    if (minX < 24 || minY < 20) {
      var dx = minX < 24 ? (24 - minX) : 0;
      var dy = minY < 20 ? (20 - minY) : 0;
      Object.keys(pos).forEach(function(k) { pos[k].x += dx; pos[k].y += dy; });
    }

    // Overlay any user-dragged manual coordinates for the active layout direction
    var dirKey = state.layoutDir || 'TB';
    var customMap = (doc && doc.ui && doc.ui.pos && doc.ui.pos[dirKey]) ? doc.ui.pos[dirKey] : null;
    if (customMap) {
      Object.keys(customMap).forEach(function(nid) {
        var ov = customMap[nid];
        if (pos[nid] && ov && isFinite(Number(ov.x)) && isFinite(Number(ov.y))) {
          pos[nid].x = Math.max(16, Math.round(Number(ov.x)));
          pos[nid].y = Math.max(16, Math.round(Number(ov.y)));
        }
      });
    }
    return pos;
  }
'''
}

String getCanvasJsPart2() {
    return '''
  function computeActiveLiveGlowMap() {
    var glowMap = {};
    if (state.simSession && state.simSession.active) return glowMap;
    if (!state.doc || state.paused) return glowMap;
    var ls = state.liveStatus;
    if (ls && ls.executionState && ls.executionState.code === 'enginePaused') return glowMap;

    if (state.liveExecAnimNodeId) {
      glowMap[state.liveExecAnimNodeId] = (state.liveExecAnimNodeId === '__req__') ? 'gate' : 'exec';
      return glowMap;
    }

    var req = state.doc.requiredExpression || { enabled: false };
    var reqLive = (ls && ls.requiredExpression) ? ls.requiredExpression : null;
    if (req.enabled && reqLive && reqLive.passed === false) {
      glowMap['__req__'] = 'gate';
      return glowMap;
    }

    var hasMidFlowWaitOrRepeat = false;
    var hasHoldingTrigger = false;
    if (ls) {
      (ls.pendingWaits || []).forEach(function(w) {
        if (w && w.nodeId) { glowMap[w.nodeId] = 'wait'; hasMidFlowWaitOrRepeat = true; }
      });
      if (ls.activeRepeats && typeof ls.activeRepeats === 'object') {
        Object.keys(ls.activeRepeats).forEach(function(rk) {
          var rObj = ls.activeRepeats[rk];
          var rnid = (rObj && rObj.nodeId) ? rObj.nodeId : rk;
          if (rnid) { glowMap[rnid] = 'repeat'; hasMidFlowWaitOrRepeat = true; }
        });
      }
      (ls.triggerStaysTimers || []).forEach(function(t) {
        if (t && t.nodeId) { glowMap[t.nodeId] = 'hold'; hasHoldingTrigger = true; }
      });
    }
    if (hasMidFlowWaitOrRepeat) {
      var retrigMode = (state.doc.retriggerMode || 'restart');
      if (retrigMode === 'restart' || retrigMode === 'parallel') {
        (state.doc.nodes || []).forEach(function(n) {
          if (n && n.kind === 'trigger' && !n.disabled && !glowMap[n.id]) {
            glowMap[n.id] = 'retriggerArmed';
          }
        });
      }
      return glowMap;
    }
    if (hasHoldingTrigger) return glowMap;

    (state.doc.nodes || []).forEach(function(n) {
      if (n && n.kind === 'trigger' && !n.disabled) {
        glowMap[n.id] = 'armed';
      }
    });
    return glowMap;
  }

  function syncLiveGlowClassesInDom() {
    var nodesEl = document.getElementById('nodesLayer');
    if (!nodesEl) return;
    var glowMap = computeActiveLiveGlowMap();
    nodesEl.querySelectorAll('.hfb-node').forEach(function(el) {
      var nid = el.getAttribute('data-nid');
      var gKind = nid ? glowMap[nid] : null;
      el.classList.toggle('live-running-node', Boolean(gKind && gKind !== 'gate' && gKind !== 'retriggerArmed'));
      el.classList.toggle('live-gate-blocked-node', gKind === 'gate');
      el.classList.toggle('live-retrigger-armed-node', gKind === 'retriggerArmed');
      var execDecPill = el.querySelector('.hfb-exec-dec-pill');
      if (execDecPill) {
        var showExecBranch = Boolean(!state.simSession && state.liveExecAnimNodeId === nid && state.liveExecAnimPort);
        execDecPill.style.display = showExecBranch ? '' : 'none';
      }
    });
  }

  function renderCanvas() {
    if (!state.doc) return renderEmptyCanvas();
    var doc = state.doc;
    var nodesEl = document.getElementById('nodesLayer');
    var svgEl = document.getElementById('edgesSvg');

    // Pass 1: Render node cards first so we can measure exact rendered box heights/widths
    var cardHtmlParts = [];
    var curDiff = (state.dirty && state.savedDoc) ? (state.cachedDiff || computeFlowDiff()) : null;
    var nodeDiffMap = curDiff ? curDiff.nodeDiffStatus : {};

    var simEval = (state.simSession && state.simSession.active && state.simSession.evaluation) ? state.simSession.evaluation : null;
    var activeEvalSource = simEval || state.liveStatus;
    var isEffectivePaused = simEval
      ? Boolean(state.simSession && state.simSession.sandbox && state.simSession.sandbox.simPaused)
      : Boolean(state.paused || (state.liveStatus && state.liveStatus.executionState && state.liveStatus.executionState.code === 'enginePaused'));
    var liveGlowMap = computeActiveLiveGlowMap();
    var req = doc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
    var reqLive = (activeEvalSource && activeEvalSource.requiredExpression) ? activeEvalSource.requiredExpression : null;
    var reqPill = !req.enabled
      ? '<span class="hfb-pill hfb-pill-muted">Disabled</span>'
      : (isEffectivePaused
          ? '<span class="hfb-pill hfb-pill-muted">Paused</span>'
          : ((reqLive && reqLive.passed === false) ? '<span class="hfb-pill hfb-pill-err">FALSE</span>' : '<span class="hfb-pill hfb-pill-ok">TRUE</span>'));
    var reqSimCls = (state.simulatedIds && state.simulatedIds['__req__'] ? ' sim-hit' : '') + (state.simCursorId === '__req__' ? ' sim-cursor' : '');
    var reqLiveGlowCls = liveGlowMap['__req__'] === 'gate' ? ' live-gate-blocked-node' : (liveGlowMap['__req__'] ? ' live-running-node' : '');
    var reqDiffBadge = nodeDiffMap['__req__'] ? '<span class="hfb-pill hfb-pill-warn">EDITED</span>' : '';
    var reqDiffCls = nodeDiffMap['__req__'] ? ' diff-modified' : '';
    var showReqItemEvals = Boolean(req.enabled && !isEffectivePaused && reqLive && Array.isArray(reqLive.details) && (!nodeDiffMap['__req__'] || simEval));

    cardHtmlParts.push(
      '<div class="hfb-node hfb-node-req' + reqDiffCls + reqSimCls + reqLiveGlowCls + (state.selectedNodeId === '__req__' ? ' selected' : '') + '" data-nid="__req__" style="left:0px;top:0px;">' +
        '<div class="hfb-node-hdr"><span class="hfb-node-kind kind-req"><i class="fa-regular fa-shield-halved"></i> <span>Gate &amp; Settings</span></span><span style="display:inline-flex;gap:4px;align-items:center;flex-wrap:wrap;">' + reqDiffBadge + reqPill + '</span></div>' +
        '<div class="hfb-node-title"><i class="hfb-node-title-ico fa-regular fa-shield-halved"></i><span>Required Expression</span></div>' +
        '<div class="hfb-node-sub">' + renderReqCardBodyHtml(doc, showReqItemEvals ? reqLive.details : null) + '</div>' +
      '</div>'
    );

    var nodeByIdMap = {};
    (doc.nodes || []).forEach(function(n) {
      nodeByIdMap[n.id] = n;
      var selCls = (state.selectedNodeId === n.id) ? ' selected' : '';
      var simCls = (state.simulatedIds[n.id] ? ' sim-hit' : '') + (state.simCursorId === n.id ? ' sim-cursor' : '') + (state.simWaitingId === n.id ? ' sim-waiting' : '');
      var dStat = nodeDiffMap[n.id] || '';
      var diffCls = dStat === 'added' ? ' diff-added' : (dStat === 'modified' ? ' diff-modified' : '');
      var diffPill = dStat === 'added'
        ? '<span class="hfb-pill hfb-pill-ok">NEW</span>'
        : (dStat === 'modified' ? '<span class="hfb-pill hfb-pill-warn">EDITED</span>' : '');
      var simStepBadge = '';
      if (state.simWaitingId === n.id) {
        simStepBadge = '<span class="hfb-pill hfb-pill-warn"><i class="fa-regular fa-pause" aria-hidden="true"></i> WAITING</span>';
      } else if (state.simCursorId === n.id) {
        simStepBadge = '<span class="hfb-pill hfb-pill-info"><i class="fa-regular fa-play" aria-hidden="true"></i> NEXT</span>';
      } else if (state.simStepNums && state.simStepNums[n.id]) {
        simStepBadge = '<span class="hfb-pill hfb-pill-ok">#' + esc(String(state.simStepNums[n.id])) + '</span>';
      }
      var liveBadge = '';
      var gKindNode = liveGlowMap[n.id] || null;
      var liveRunningCls = (gKindNode === 'retriggerArmed') ? ' live-retrigger-armed-node' : (gKindNode ? ' live-running-node' : '');
      if (activeEvalSource) {
        var waits = (!simEval && activeEvalSource.pendingWaits ? activeEvalSource.pendingWaits : []).filter(function(w) { return w.nodeId === n.id; });
        var repRec = (!simEval && activeEvalSource.activeRepeats && activeEvalSource.activeRepeats[n.id]) ? activeEvalSource.activeRepeats[n.id] : null;
        var staysList = (!simEval && Array.isArray(activeEvalSource.triggerStaysTimers) ? activeEvalSource.triggerStaysTimers : []).filter(function(t) { return t.nodeId === n.id; });
        if (waits.length > 0) {
          var w0 = waits[0];
          if (w0.type === 'waitForConditions') {
            if (w0.holdDeadlineEpoch) {
              var remHold = Math.max(Math.ceil((Number(w0.holdDeadlineEpoch) - Date.now()) / 1000), 0);
              liveBadge = '<span class="hfb-pill hfb-pill-info" data-hfb-due="' + Number(w0.holdDeadlineEpoch) + '" data-hfb-mode="wait"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING &middot; ' + remHold + 's</span>';
            } else if (w0.timeoutEpoch) {
              var remTo = Math.max(Math.ceil((Number(w0.timeoutEpoch) - Date.now()) / 1000), 0);
              liveBadge = '<span class="hfb-pill hfb-pill-warn" data-hfb-due="' + Number(w0.timeoutEpoch) + '" data-hfb-mode="timeout"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> TIMEOUT &middot; ' + remTo + 's</span>';
            } else {
              liveBadge = '<span class="hfb-pill hfb-pill-info"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING</span>';
            }
          } else {
            var wDue = w0.resumeEpoch || w0.holdDeadlineEpoch || w0.timeoutEpoch || null;
            if (wDue) {
              var remSecW = Math.max(Math.ceil((Number(wDue) - Date.now()) / 1000), 0);
              liveBadge = '<span class="hfb-pill hfb-pill-info" data-hfb-due="' + Number(wDue) + '" data-hfb-mode="wait"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING &middot; ' + remSecW + 's</span>';
            } else {
              var remFallback = (w0.remainingSeconds !== null && w0.remainingSeconds !== undefined) ? (' &middot; ' + esc(String(w0.remainingSeconds)) + 's') : '';
              liveBadge = '<span class="hfb-pill hfb-pill-info"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING' + remFallback + '</span>';
            }
          }
        } else if (repRec) {
          var rDue = repRec.nextTickEpoch || null;
          var rIter = String(repRec.iterations || 1);
          if (rDue) {
            var rRemSec = Math.max(Math.ceil((Number(rDue) - Date.now()) / 1000), 0);
            liveBadge = '<span class="hfb-pill hfb-pill-info" data-hfb-due="' + Number(rDue) + '" data-hfb-mode="repeat" data-hfb-iter="' + esc(rIter) + '"><i class="fa-regular fa-arrows-repeat" aria-hidden="true"></i> REPEAT #' + esc(rIter) + ' &middot; ' + rRemSec + 's</span>';
          } else {
            liveBadge = '<span class="hfb-pill hfb-pill-info"><i class="fa-regular fa-arrows-repeat" aria-hidden="true"></i> REPEAT #' + esc(rIter) + '</span>';
          }
        } else if (staysList.length > 0) {
          var sDue = staysList[0].deadlineEpoch || null;
          if (sDue) {
            var sRemSec = Math.max(Math.ceil((Number(sDue) - Date.now()) / 1000), 0);
            liveBadge = '<span class="hfb-pill hfb-pill-info" data-hfb-due="' + Number(sDue) + '" data-hfb-mode="wait"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING &middot; ' + sRemSec + 's</span>';
          } else {
            liveBadge = '<span class="hfb-pill hfb-pill-info"><i class="fa-regular fa-hourglass-half" aria-hidden="true"></i> WAITING</span>';
          }
        } else if (n.kind === 'decision') {
          if (simEval && activeEvalSource.nodeEvaluations && activeEvalSource.nodeEvaluations[n.id]) {
            var neSim = activeEvalSource.nodeEvaluations[n.id];
            var pLblSim = neSim.selectedPort ? portDisplayLabel(n, neSim.selectedPort) : 'None';
            liveBadge = '<span class="hfb-pill hfb-pill-info">&rarr; ' + esc(pLblSim) + '</span>';
          } else if (!simEval && !isEffectivePaused) {
            var execPort = (state.liveExecAnimNodeId === n.id && state.liveExecAnimPort)
              ? state.liveExecAnimPort
              : ((activeEvalSource.nodeEvaluations && activeEvalSource.nodeEvaluations[n.id]) ? activeEvalSource.nodeEvaluations[n.id].selectedPort : null);
            var pLblLive = execPort ? portDisplayLabel(n, execPort) : 'None';
            var showLiveDec = (state.liveExecAnimNodeId === n.id);
            liveBadge = '<span class="hfb-pill hfb-pill-info hfb-exec-dec-pill" style="' + (showLiveDec ? '' : 'display:none;') + '">&rarr; ' + esc(pLblLive) + '</span>';
          }
        }
      }
      var orTrigCnt = (n.kind === 'trigger' && n.config && Array.isArray(n.config.additionalTriggers)) ? n.config.additionalTriggers.length : 0;
      var trigBadgeOp = (n.config && n.config.triggerOperator === 'all') ? 'AND' : 'OR';
      var thenActCnt = (n.kind === 'action' && n.config && Array.isArray(n.config.additionalActions)) ? n.config.additionalActions.length : 0;
      var badgeText = kindLabel(n.kind) + ' · ' + (orTrigCnt > 0 ? ((1 + orTrigCnt) + ' Events (' + trigBadgeOp + ')') : (thenActCnt > 0 ? ((1 + thenActCnt) + ' Steps') : nodeTypeLabel(n.kind, n.type)));
      var kIco = kindIconClass(n.kind);
      var nIco = nodeIconClass(n.kind, n.type);
      var disCls = n.disabled ? ' is-disabled' : '';
      var disPill = n.disabled ? '<span class="hfb-pill hfb-pill-muted">Disabled</span>' : '';
      cardHtmlParts.push(
        '<div class="hfb-node' + disCls + diffCls + selCls + simCls + liveRunningCls + '" data-kind="' + esc(n.kind) + '" data-nid="' + esc(n.id) + '" style="left:0px;top:0px;">' +
          '<div class="hfb-node-hdr"><span class="hfb-node-kind kind-' + esc(n.kind) + '"><i class="' + kIco + '"></i> <span>' + esc(badgeText) + '</span></span><span style="display:inline-flex;gap:4px;align-items:center;flex-wrap:wrap;">' + simStepBadge + disPill + diffPill + liveBadge + '</span></div>' +
          '<div class="hfb-node-title"><i class="hfb-node-title-ico ' + nIco + '"></i><span>' + esc(n.label || nodeTypeLabel(n.kind, n.type)) + '</span></div>' +
          '<div class="hfb-node-sub">' + renderNodeBodyHtml(n) + '</div>' +
        '</div>'
      );
    });

    nodesEl.innerHTML = cardHtmlParts.join('') + '<div id="hfbSnapGuideV" class="hfb-snap-guide is-v"></div><div id="hfbSnapGuideH" class="hfb-snap-guide is-h"></div><div id="hfbOverlaysLayer"></div>';
''' + "\n" + '''
    // Default all cards to 450px and only expand (up to 640px) if a card's natural content exceeds 450px
    var measuredSizes = {};
    var nodeDomById = {};
    var nodeEls = nodesEl.querySelectorAll('.hfb-node');
    var uniformW = 450;
    nodeEls.forEach(function(el) {
      var nid = el.getAttribute('data-nid');
      nodeDomById[nid] = el;
      var nw = el.offsetWidth || 450;
      if (nw > uniformW) uniformW = nw;
    });
    uniformW = Math.min(Math.max(Math.ceil(uniformW), 450), 640);
    nodeEls.forEach(function(el) {
      el.style.width = uniformW + 'px';
    });
    nodeEls.forEach(function(el) {
      var nid = el.getAttribute('data-nid');
      measuredSizes[nid] = {
        w: el.offsetWidth || uniformW,
        h: el.offsetHeight || 92
      };
    });

    // Pass 2: Compute pixel-exact layout & position cards
    var pos = computeAutoLayout(doc, measuredSizes);
    state.lastLayoutPos = pos;
    state.lastNodeByIdMap = nodeByIdMap;
    Object.keys(pos).forEach(function(nid) {
      var p = pos[nid];
      var el = nodeDomById[nid];
      if (el && p) {
        el.style.left = p.x + 'px';
        el.style.top = p.y + 'px';
      }
    });
    renderCanvasEdgesAndOverlays(doc, pos, nodeByIdMap);
    applyTransform();

    if (CFG.embed && window.parent && window.parent !== window && state.lastBounds) {
      try {
        window.parent.postMessage({
          type: 'hfbEmbedBounds',
          flowId: state.activeFlowId,
          layoutDir: state.layoutDir,
          nodeCount: (state.doc && Array.isArray(state.doc.nodes)) ? state.doc.nodes.length : 0,
          width: Math.ceil(state.lastBounds.maxX - state.lastBounds.minX),
          height: Math.ceil(state.lastBounds.maxY - state.lastBounds.minY)
        }, '*');
      } catch (e) {}
    }

    if (!CFG.embed) {
      nodesEl.querySelectorAll('.hfb-node').forEach(function(el) {
        el.addEventListener('click', function(ev) {
          ev.stopPropagation();
          if (state._suppressNextNodeClick) {
            state._suppressNextNodeClick = false;
            return;
          }
          var clickedId = el.getAttribute('data-nid');
          if (state.simSession && state.simSession.active && typeof handleSimNodeClick === 'function') {
            handleSimNodeClick(clickedId);
            return;
          }
          state.selectedNodeId = clickedId;
          renderCanvas();
          openInspector(state.selectedNodeId);
        });
      });
      renderFlowAttributesPanel();
    }
  }
''' + "\n" + '''
  function renderCanvasEdgesAndOverlays(doc, pos, nodeByIdMap) {
    var svgEl = document.getElementById('edgesSvg');
    var ovContainer = document.getElementById('hfbOverlaysLayer');
    if (!svgEl || !ovContainer || !doc || !pos) return;

    var simEval = (state.simSession && state.simSession.active && state.simSession.evaluation) ? state.simSession.evaluation : null;
    var activeEvalSource = simEval || state.liveStatus;
    var req = doc.requiredExpression || { enabled: false };
    var reqLive = (activeEvalSource && activeEvalSource.requiredExpression) ? activeEvalSource.requiredExpression : null;

    var maxSvgX = 1200;
    var maxSvgY = 1200;
    var bMinX = Infinity, bMinY = Infinity, bMaxX = -Infinity, bMaxY = -Infinity;
    Object.keys(pos).forEach(function(nid) {
      var p = pos[nid];
      if (!p) return;
      if (p.x < bMinX) bMinX = p.x;
      if (p.y < bMinY) bMinY = p.y;
      if (p.x + p.w > bMaxX) bMaxX = p.x + p.w;
      if (p.y + p.h > bMaxY) bMaxY = p.y + p.h;
      if (p.x + p.w + 300 > maxSvgX) maxSvgX = p.x + p.w + 300;
      if (p.y + p.h + 300 > maxSvgY) maxSvgY = p.y + p.h + 300;
    });
    if (isFinite(bMinX)) {
      state.lastBounds = {
        minX: bMinX,
        minY: bMinY,
        maxX: bMaxX + (!CFG.embed && state.layoutDir === 'LR' ? 90 : 0),
        maxY: bMaxY + (!CFG.embed && state.layoutDir === 'TB' ? 68 : 0)
      };
    }

    var isTB = (state.layoutDir === 'TB');
    var rp = pos['__req__'];
    var overlayParts = [];
    var svgPaths = [];

    // Dashed Gate connector wires from Required Expression card to Trigger node(s)
    var trigNodes = (doc.nodes || []).filter(function(n) { return n.kind === 'trigger'; });
    trigNodes.forEach(function(tn) {
      var tp = pos[tn.id];
      if (!rp || !tp) return;
      var gx1, gy1, gx2, gy2, gc1x, gc1y, gc2x, gc2y;
      if (isTB) {
        gx1 = rp.x + rp.w / 2; gy1 = rp.y + rp.h;
        gx2 = tp.x + tp.w / 2; gy2 = tp.y;
        var gdy = Math.max(Math.abs(gy2 - gy1) * 0.5, 22);
        gc1x = gx1; gc1y = gy1 + gdy; gc2x = gx2; gc2y = gy2 - gdy;
      } else {
        gx1 = rp.x + rp.w; gy1 = rp.y + rp.h / 2;
        gx2 = tp.x; gy2 = tp.y + tp.h / 2;
        var gdx = Math.max(Math.abs(gx2 - gx1) * 0.5, 28);
        gc1x = gx1 + gdx; gc1y = gy1; gc2x = gx2 - gdx; gc2y = gy2;
      }
      var gateStroke = req.enabled ? ((reqLive && reqLive.passed === false) ? 'var(--hfb-err)' : 'var(--hfb-edge)') : 'var(--hfb-edge)';
      var gateOpacity = req.enabled ? '0.7' : '0.35';
      svgPaths.push('<path d="M ' + gx1 + ' ' + gy1 + ' C ' + gc1x + ' ' + gc1y + ', ' + gc2x + ' ' + gc2y + ', ' + gx2 + ' ' + gy2 + '" fill="none" stroke="' + gateStroke + '" stroke-width="1.8" stroke-dasharray="5 5" opacity="' + gateOpacity + '" />');
    });

    if (!CFG.embed && rp && !(state.singleLaneCanvasMode && trigNodes.length > 0)) {
      var isParallelAdd = (trigNodes.length > 0);
      var addBtnWidthEst = isParallelAdd ? 172 : 128;
      var addTrigX = rp.x + rp.w + 20;
      var addTrigY = rp.y + Math.round((rp.h - 34) / 2);
      if (isParallelAdd) {
        var rightmostTrig = null;
        trigNodes.forEach(function(tn) {
          var pT = pos[tn.id];
          if (!pT) return;
          if (!rightmostTrig || (isTB ? (pT.x + pT.w > rightmostTrig.x + rightmostTrig.w) : (pT.y + pT.h > rightmostTrig.y + rightmostTrig.h))) {
            rightmostTrig = pT;
          }
        });
        if (rightmostTrig) {
          if (isTB) {
            addTrigX = rightmostTrig.x + rightmostTrig.w + 18;
            addTrigY = rightmostTrig.y + Math.round((rightmostTrig.h - 34) / 2);
          } else {
            addTrigX = rightmostTrig.x + Math.round((rightmostTrig.w - addBtnWidthEst) / 2);
            addTrigY = rightmostTrig.y + rightmostTrig.h + 16;
          }
        }
      }
      if (state.lastBounds) {
        if (addTrigX + addBtnWidthEst > state.lastBounds.maxX) state.lastBounds.maxX = addTrigX + addBtnWidthEst;
        if (addTrigY + 38 > state.lastBounds.maxY) state.lastBounds.maxY = addTrigY + 38;
      }
      var addBtnIcon = isParallelAdd ? 'fa-code-branch' : 'fa-bolt';
      var addBtnText = isParallelAdd ? 'Add Parallel Lane' : 'Add Trigger';
      var addBtnTitle = isParallelAdd ? 'Add an independent parallel trigger lane (switches Re-Trigger Mode to Parallel Execution)' : 'Add initial Trigger card';
      overlayParts.push('<button id="addTriggerQuickBtn" class="hfb-btn" title="' + addBtnTitle + '" style="position:absolute;left:' + addTrigX + 'px;top:' + addTrigY + 'px;"><i class="fa-regular ' + addBtnIcon + '"></i> <span>' + addBtnText + '</span></button>');
    }

    var outPortsByNode = {};
    (doc.edges || []).forEach(function(e) {
      outPortsByNode[e.from] = outPortsByNode[e.from] || [];
      var pt = e.port || 'next';
      if (outPortsByNode[e.from].indexOf(pt) === -1) outPortsByNode[e.from].push(pt);
    });
    var allOrderedPortsByNode = {};
    (doc.nodes || []).forEach(function(n) {
      allOrderedPortsByNode[n.id] = getOrderedPortsForNode(n, outPortsByNode[n.id]);
    });

    // Solid Flow Edges — fanned across multi-branch card borders so IF / ELSE-IF / ELSE wires never pile onto one pixel
    (doc.edges || []).forEach(function(e, eIdx) {
      var p1 = pos[e.from];
      var p2 = pos[e.to];
      if (!p1 || !p2) return;
      var plist = allOrderedPortsByNode[e.from] || ['next'];
      var pIdx = plist.indexOf(e.port || 'next');
      if (pIdx === -1) pIdx = 0;
      var exitAnc = computePortExitAnchor(p1, pIdx, plist.length, isTB);
      var x1 = exitAnc.x, y1 = exitAnc.y, x2, y2, c1x, c1y, c2x, c2y;
      if (isTB) {
        x2 = Math.round(p2.x + p2.w / 2);
        y2 = p2.y;
        var dy = Math.max(Math.abs(y2 - y1) * 0.5, 28);
        c1x = x1; c1y = y1 + dy; c2x = x2; c2y = y2 - dy;
      } else {
        x2 = p2.x;
        y2 = Math.round(p2.y + p2.h / 2);
        var dx = Math.max(Math.abs(x2 - x1) * 0.5, 34);
        c1x = x1 + dx; c1y = y1; c2x = x2 - dx; c2y = y2;
      }
      var edgeKey = e.from + '->' + e.to;
      var hasExplicitEdges = state.simulatedEdges && Object.keys(state.simulatedEdges).length > 0;
      var isTraversedEdge = hasExplicitEdges ? Boolean(state.simulatedEdges[edgeKey]) : Boolean(state.simulatedIds[e.from] && state.simulatedIds[e.to]);
      var isNextCursorEdge = Boolean(state.simCursorId && state.simulatedIds[e.from] && state.simCursorId === e.to);
      var strokeCol = isTraversedEdge ? 'var(--hfb-ok)' : (isNextCursorEdge ? 'var(--hfb-accent)' : 'var(--hfb-edge)');
      var strokeW = (isTraversedEdge || isNextCursorEdge) ? '3' : '2.2';
      svgPaths.push('<path d="M ' + x1 + ' ' + y1 + ' C ' + c1x + ' ' + c1y + ', ' + c2x + ' ' + c2y + ', ' + x2 + ' ' + y2 + '" fill="none" stroke="' + strokeCol + '" stroke-width="' + strokeW + '" />');
      var mx = Math.round(0.125 * x1 + 0.375 * c1x + 0.375 * c2x + 0.125 * x2);
      var my = Math.round(0.125 * y1 + 0.375 * c1y + 0.375 * c2y + 0.125 * y2);
      if (e.port && e.port !== 'next') {
        var edgeLbl = portDisplayLabel(nodeByIdMap[e.from], e.port);
        overlayParts.push('<div class="hfb-edge-lbl" style="left:' + mx + 'px;top:' + (my - 20) + 'px;">' + esc(edgeLbl) + '</div>');
      }
      if (!CFG.embed) {
        overlayParts.push('<button class="hfb-edge-btn" data-edge-idx="' + eIdx + '" title="Insert step on this connection" aria-label="Insert step on this connection" style="left:' + mx + 'px;top:' + my + 'px;"><i class="fa-regular fa-plus"></i></button>');
      }
    });

    // Open Tail '+' buttons with fanned dashed stems + non-colliding corner '+ Add Branch' button
    if (!CFG.embed) {
      (doc.nodes || []).forEach(function(n) {
        var p = pos[n.id];
        if (!p) return;
        var existing = outPortsByNode[n.id] || [];
        var wantedPorts = allOrderedPortsByNode[n.id] || ['next'];
        if (n.kind === 'decision') {
          var bAddX = isTB ? Math.round(p.x + p.w - 22) : Math.round(p.x + p.w);
          var bAddY = isTB ? Math.round(p.y + p.h) : Math.round(p.y + p.h - 18);
          overlayParts.push('<button class="hfb-edge-btn hfb-branch-add-btn" data-branch-add="' + esc(n.id) + '" title="Add ELSE or ELSE-IF branch" aria-label="Add ELSE or ELSE-IF branch" style="left:' + bAddX + 'px;top:' + bAddY + 'px;"><i class="fa-regular fa-plus"></i></button>');
        }
        wantedPorts.forEach(function(portName, pIdx) {
          if (existing.indexOf(portName) !== -1) return;
          var anc = computePortExitAnchor(p, pIdx, wantedPorts.length, isTB);
          var sx = anc.x, sy = anc.y, bx, by, lblX, lblY;
          if (isTB) {
            bx = sx;
            by = sy + 54;
            lblX = Math.round(sx);
            lblY = Math.round((sy + by) / 2);
          } else {
            bx = sx + 76;
            by = sy;
            lblX = Math.round((sx + bx) / 2);
            lblY = Math.round((sy + by) / 2 - 14);
          }
          svgPaths.push('<line x1="' + sx + '" y1="' + sy + '" x2="' + bx + '" y2="' + by + '" stroke="var(--hfb-edge)" stroke-width="1.8" stroke-dasharray="4 4" opacity="0.65" />');
          var tailLbl = portDisplayLabel(n, portName);
          if (portName !== 'next') {
            overlayParts.push('<div class="hfb-edge-lbl" style="left:' + lblX + 'px;top:' + lblY + 'px;">' + esc(tailLbl) + '</div>');
          }
          overlayParts.push('<button class="hfb-edge-btn" data-tail-from="' + esc(n.id) + '" data-tail-port="' + esc(portName) + '" title="Append step (' + esc(tailLbl) + ')" aria-label="Append step (' + esc(tailLbl) + ')" style="left:' + Math.round(bx) + 'px;top:' + Math.round(by) + 'px;"><i class="fa-regular fa-plus"></i></button>');
        });
      });
    }

    svgEl.setAttribute('width', String(Math.max(4000, Math.ceil(maxSvgX))));
    svgEl.setAttribute('height', String(Math.max(4000, Math.ceil(maxSvgY))));
    svgEl.innerHTML = svgPaths.join('');
    ovContainer.innerHTML = overlayParts.join('');
    bindCanvasOverlayButtons(ovContainer);
  }

  function bindCanvasOverlayButtons(rootEl) {
    if (CFG.embed || !rootEl) return;
    var addQuick = rootEl.querySelector('#addTriggerQuickBtn');
    if (addQuick) {
      addQuick.onclick = function(ev) {
        ev.stopPropagation();
        addNewTriggerNode();
      };
    }
    rootEl.querySelectorAll('.hfb-edge-btn').forEach(function(btn) {
      btn.onclick = function(ev) {
        ev.stopPropagation();
        var branchAddFrom = btn.getAttribute('data-branch-add');
        if (branchAddFrom) {
          promptAddDecisionBranchModal(branchAddFrom);
          return;
        }
        var eIdx = btn.getAttribute('data-edge-idx');
        var tailFrom = btn.getAttribute('data-tail-from');
        var tailPort = btn.getAttribute('data-tail-port');
        promptInsertNodeModal(eIdx !== null ? Number(eIdx) : null, tailFrom, tailPort);
      };
    });
  }

  function applyTransform() {
    var stage = document.getElementById('canvasStage');
    stage.style.transform = 'translate(' + state.panX + 'px,' + state.panY + 'px) scale(' + state.zoom + ')';
    var curPct = Math.round(state.zoom * 100);
    var zIn = document.getElementById('zoomPctInput');
    if (zIn && document.activeElement !== zIn) {
      zIn.value = curPct + '%';
    }
    var zMenu = document.getElementById('zoomPresetMenu');
    if (zMenu) {
      zMenu.querySelectorAll('.hfb-zoom-opt').forEach(function(opt) {
        opt.classList.toggle('is-active', Number(opt.getAttribute('data-zpct')) === curPct);
      });
    }
  }

  function getRightDrawerMetrics(vpEl) {
    if (!vpEl) return { rightDrawerW: 0, overlapW: 0, availW: 900 };
    var vpW = vpEl.clientWidth || 900;
    var vpRect = vpEl.getBoundingClientRect();
    var rightDrawerW = 0;
    var overlapW = 0;
    var drawers = [
      document.getElementById('inspectorDrawer'),
      document.getElementById('simulatorDrawer'),
      document.querySelector('.hfb-inspector.is-open'),
      document.querySelector('.hfb-simulator.is-open')
    ];
    for (var i = 0; i < drawers.length; i++) {
      var d = drawers[i];
      if (!d || d.offsetWidth <= 0) continue;
      if (d.offsetWidth > rightDrawerW) rightDrawerW = d.offsetWidth;
      var dRect = d.getBoundingClientRect();
      if (dRect.width > 0 && dRect.left < vpRect.right) {
        var ov = Math.max(0, vpRect.right - dRect.left);
        if (ov > overlapW) overlapW = ov;
      }
    }
    return {
      rightDrawerW: rightDrawerW,
      overlapW: overlapW,
      availW: Math.max(240, vpW - overlapW)
    };
  }

  function centerFlowInViewport(autoFitZoom) {
    var vpEl = document.getElementById('canvasViewport');
    var b = state.lastBounds;
    if (!vpEl || !b) return;
    var dm = getRightDrawerMetrics(vpEl);
    var availW = dm.availW;
    var vpH = vpEl.clientHeight || 700;
    var flowW = Math.max(b.maxX - b.minX, 1);
    var flowH = Math.max(b.maxY - b.minY, 1);
    var pad = CFG.embed ? 48 : (availW < 880 ? 48 : 96);
    if (autoFitZoom) {
      var fitZ = Math.min(1.0, (availW - pad) / flowW, (vpH - pad) / flowH);
      var minFitZ = CFG.embed ? 0.35 : 0.50;
      state.zoom = Math.max(minFitZ, Math.round(fitZ * 100) / 100);
    }
    var minMargin = CFG.embed ? 18 : 20;
    var cx = (b.minX + b.maxX) / 2;
    var cy = (b.minY + b.maxY) / 2;
    state.panX = Math.round(availW / 2 - cx * state.zoom);
    state.panY = Math.round(vpH / 2 - cy * state.zoom);
    if (b.minY * state.zoom + state.panY < minMargin) state.panY = Math.round(minMargin - b.minY * state.zoom);
    if (b.minX * state.zoom + state.panX < minMargin) state.panX = Math.round(minMargin - b.minX * state.zoom);
    applyTransform();
  }

  function ensureFlowClearOfRightDrawer() {
    if (CFG.embed) return;
    var vpEl = document.getElementById('canvasViewport');
    var b = state.lastBounds;
    if (!vpEl || !b) return;
    var dm = getRightDrawerMetrics(vpEl);
    if (dm.rightDrawerW <= 0) return;
    var availW = dm.availW;
    var vpRect = vpEl.getBoundingClientRect();
    var visibleRightScreenX = vpRect.left + availW;
    var effMaxX = b.maxX;
    var addBtn = document.getElementById('addTriggerQuickBtn');
    if (addBtn && addBtn.offsetWidth > 0) {
      var btnRight = addBtn.offsetLeft + addBtn.offsetWidth;
      if (btnRight > effMaxX) effMaxX = btnRight;
    }
    var minMargin = 16;
    var leftBoundScreenX = vpRect.left + state.panX + b.minX * state.zoom;
    var rightBoundScreenX = vpRect.left + state.panX + effMaxX * state.zoom;
    if (rightBoundScreenX <= visibleRightScreenX - 12 && leftBoundScreenX >= vpRect.left + 8) return;
    var fullFlowW = Math.max(effMaxX - b.minX, 1);
    var flowScreenW = fullFlowW * state.zoom;
    if (flowScreenW > availW - minMargin * 2) {
      var prevMaxX = b.maxX;
      b.maxX = effMaxX;
      centerFlowInViewport(true);
      b.maxX = prevMaxX;
      return;
    }
    var cx = (b.minX + effMaxX) / 2;
    state.panX = Math.round(availW / 2 - cx * state.zoom);
    if (b.minX * state.zoom + state.panX < minMargin) state.panX = Math.round(minMargin - b.minX * state.zoom);
    applyTransform();
  }
''' + "\n" + '''
  function genId(prefix) {
    return prefix + '_' + Math.random().toString(36).substring(2, 7);
  }

  function defaultDeviceIdsForCap(capName) {
    return [];
  }

  function canNodeReachTarget(fromId, targetId) {
    if (!fromId || !targetId) return false;
    if (String(fromId) === String(targetId)) return true;
    var edges = (state.doc && Array.isArray(state.doc.edges)) ? state.doc.edges : [];
    var visited = {};
    var queue = [String(fromId)];
    visited[String(fromId)] = true;
    while (queue.length > 0) {
      var cur = queue.shift();
      for (var i = 0; i < edges.length; i++) {
        var e = edges[i];
        if (!e || String(e.from) !== cur || !e.to) continue;
        var nxt = String(e.to);
        if (nxt === String(targetId)) return true;
        if (!visited[nxt]) {
          visited[nxt] = true;
          queue.push(nxt);
        }
      }
    }
    return false;
  }

  function connectFlowBranchToExistingStep(fromId, portName, targetNodeId) {
    if (!state.doc || !fromId || !targetNodeId) return;
    if (canNodeReachTarget(targetNodeId, fromId)) return;
    var effPort = portName || 'next';
    state.doc.edges = (state.doc.edges || []).filter(function(e) {
      return !(e && e.from === fromId && e.to === targetNodeId && (e.port || 'next') === effPort);
    });
    state.doc.edges.push({ from: fromId, to: targetNodeId, port: effPort });
    if (effPort === 'else') {
      var srcNode = (state.doc.nodes || []).find(function(n) { return n && n.id === fromId; });
      if (srcNode && srcNode.kind === 'decision') {
        srcNode.config = srcNode.config || {};
        srcNode.config.hasElse = true;
      }
    }
    setDirty(true);
    state.selectedNodeId = targetNodeId;
    renderCanvas();
    openInspector(targetNodeId);
  }

  function addNewTriggerNode() {
    if (!state.doc) return;
    var existingTrigs = (state.doc.nodes || []).filter(function(n) { return n && n.kind === 'trigger'; });
    if (existingTrigs.length > 0 && state.singleLaneCanvasMode) return;
    var isParallelLane = (existingTrigs.length > 0);
    var newId = genId('trig');
    var firstAction = (state.doc.nodes || []).find(function(n) { return n.kind !== 'trigger'; });
    var newTrig = {
      id: newId,
      kind: 'trigger',
      type: 'motion',
      label: isParallelLane ? ('Lane ' + (existingTrigs.length + 1) + ' Trigger') : 'Motion Trigger',
      config: { deviceIds: defaultDeviceIdsForCap('MotionSensor'), event: 'active', staysSeconds: 0 }
    };
    state.doc.nodes.push(newTrig);
    if (!isParallelLane && firstAction) {
      state.doc.edges.push({ from: newId, to: firstAction.id, port: 'next' });
    }
    if (isParallelLane && state.doc.retriggerMode !== 'parallel') {
      state.doc.retriggerMode = 'parallel';
    }
    setDirty(true);
    state.selectedNodeId = newId;
    renderCanvas();
    openInspector(newId);
  }

''' + "\n" + '''
  function promptAddDecisionBranchModal(decNodeId) {
    if (!state.doc) return;
    var decNode = (state.doc.nodes || []).find(function(n) { return n.id === decNodeId; });
    if (!decNode || decNode.kind !== 'decision') return;
    decNode.config = decNode.config || {};
    if (!Array.isArray(decNode.config.branches)) {
      decNode.config.branches = [{ port: 'b0', label: 'IF', operator: 'all', conditions: [] }];
    }
    var hasElseEdge = (state.doc.edges || []).some(function(e) { return e.from === decNodeId && e.port === 'else'; });
    var usedPorts = {};
    decNode.config.branches.forEach(function(b) { if (b && b.port) usedPorts[String(b.port)] = true; });
    var nextIdx = decNode.config.branches.length;
    while (usedPorts['b' + nextIdx]) nextIdx++;

    openModal('Add Branch — ' + (decNode.label || 'Condition Branch'),
      '<div style="display:flex;flex-direction:column;gap:10px;">' +
        '<button id="btnAddDecElse" type="button" class="hfb-btn"' + (hasElseEdge ? ' disabled' : '') + ' style="height:auto;padding:12px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;text-align:left;align-items:flex-start;gap:10px;' + (hasElseEdge ? 'opacity:0.55;cursor:not-allowed;' : '') + '">' +
          '<i class="fa-regular fa-code-branch" style="margin-top:3px;"></i>' +
          '<span style="display:flex;flex-direction:column;gap:2px;">' +
            '<span class="font-bold">Add ELSE Branch Step...</span>' +
            '<span style="font-size:0.875rem;font-weight:400;color:var(--hfb-muted);">' +
              (hasElseEdge ? 'ELSE branch already connected — use + on the ELSE wire to insert more steps.' : 'Choose a step to run when none of the IF / ELSE-IF conditions match.') +
            '</span>' +
          '</span>' +
        '</button>' +
        '<button id="btnAddDecElseIf" type="button" class="hfb-btn" style="height:auto;padding:12px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;text-align:left;align-items:flex-start;gap:10px;">' +
          '<i class="fa-regular fa-plus" style="margin-top:3px;"></i>' +
          '<span style="display:flex;flex-direction:column;gap:2px;">' +
            '<span class="font-bold">Add ELSE-IF Condition Branch (ELSE-IF #' + nextIdx + ')</span>' +
            '<span style="font-size:0.875rem;font-weight:400;color:var(--hfb-muted);">Add another condition branch to this card and configure its conditions.</span>' +
          '</span>' +
        '</button>' +
      '</div>', '');

    var elseBtn = document.getElementById('btnAddDecElse');
    if (elseBtn && !hasElseEdge) {
      elseBtn.onclick = function() {
        closeModal();
        promptInsertNodeModal(null, decNodeId, 'else');
      };
    }
    var elseIfBtn = document.getElementById('btnAddDecElseIf');
    if (elseIfBtn) {
      elseIfBtn.onclick = function() {
        decNode.config.branches.push({
          port: 'b' + nextIdx,
          label: 'ELSE-IF #' + nextIdx,
          operator: 'all',
          conditions: [{ id: genId('c'), type: 'switch', config: { deviceIds: defaultDeviceIdsForCap('Switch'), state: 'on', matchMode: 'any' } }]
        });
        setDirty(true);
        closeModal();
        state.selectedNodeId = decNodeId;
        renderCanvas();
        openInspector(decNodeId);
      };
    }
  }

  function promptInsertNodeModal(edgeIdx, tailFrom, tailPort) {
    var effTailPort = tailPort || 'next';
    var mergeTargets = [];
    if (tailFrom && edgeIdx === null && state.doc && Array.isArray(state.doc.nodes)) {
      var existingEdges = Array.isArray(state.doc.edges) ? state.doc.edges : [];
      mergeTargets = state.doc.nodes.filter(function(n) {
        if (!n || n.kind === 'trigger' || n.id === tailFrom) return false;
        if (canNodeReachTarget(n.id, tailFrom)) return false;
        var alreadyLinked = existingEdges.some(function(e) {
          return e && e.from === tailFrom && e.to === n.id && (e.port || 'next') === effTailPort;
        });
        return !alreadyLinked;
      }).sort(function(a, b) {
        return String(a.label || a.id).localeCompare(String(b.label || b.id), 'da', { numeric: true, sensitivity: 'base' });
      });
    }

    var mergeHtml = '';
    if (mergeTargets.length > 0) {
      mergeHtml = '<div class="hfb-cond-card" style="margin-bottom:12px;">' +
        '<div class="font-bold" style="font-size:1rem;display:flex;align-items:center;gap:6px;"><i class="fa-regular fa-code-branch" style="color:var(--hfb-accent);"></i><span>Connect / Merge Branch into Existing Step</span></div>' +
        '<div style="font-size:0.875rem;color:var(--hfb-muted);">Route this branch into an existing downstream step without duplicating actions.</div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          mergeTargets.map(function(tn) {
            var tnTitle = tn.label || nodeTypeLabel(tn.kind, tn.type) || tn.id;
            var tnSub = kindLabel(tn.kind) + ' \u00b7 ' + nodeTypeLabel(tn.kind, tn.type);
            return '<button type="button" class="hfb-btn" data-merge-to="' + esc(tn.id) + '" style="height:auto;padding:8px 12px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;text-align:left;white-space:normal;">' +
              '<i class="fa-regular fa-code-branch" style="color:var(--hfb-accent);flex-shrink:0;"></i>' +
              '<span style="display:flex;flex-direction:column;min-width:0;">' +
                '<span class="font-bold" style="font-size:0.875rem;line-height:1.25;">' + esc(tnTitle) + '</span>' +
                '<span style="font-size:0.75rem;font-weight:400;color:var(--hfb-muted);line-height:1.25;">' + esc(tnSub) + '</span>' +
              '</span>' +
            '</button>';
          }).join('') +
        '</div>' +
      '</div>' +
      '<div class="font-bold" style="font-size:0.875rem;color:var(--hfb-muted);margin-bottom:8px;">Or Insert a New Step</div>';
    }

    var lightingSet = {
      adjustColorTemperature: 1, adjustLevel: 1, setCircadianCT: 1, setColor: 1, setColorTemperature: 1,
      setLevel: 1, setLightEffect: 1, setModeLighting: 1, startLevelChange: 1, stopLevelChange: 1,
      toggle: 1, turnOff: 1, turnOn: 1
    };
    var modesVarsFilesSet = {
      appendToFile: 1, httpRequest: 1, logMessage: 1, pingHost: 1, setHsm: 1, setMode: 1, setVariable: 1
    };
    var logicActionsSet = {
      cancelPendingWaits: 1, repeatAction: 1, runFlow: 1
    };
    var stepCatalog = [];
    Object.keys(ACTION_TYPE_LABELS).forEach(function(at) {
      var cat = lightingSet[at] ? 'lighting' : (modesVarsFilesSet[at] ? 'modes' : (logicActionsSet[at] ? 'logic' : 'devices'));
      stepCatalog.push({ kind: 'action', type: at, pick: 'action:' + at, label: actionTypeLabel(at), cat: cat, icon: nodeIconClass('action', at) });
    });
    Object.keys(WAIT_TYPE_LABELS).forEach(function(wt) {
      stepCatalog.push({ kind: 'wait', type: wt, pick: 'wait:' + wt, label: waitTypeLabel(wt), cat: 'logic', icon: nodeIconClass('wait', wt) });
    });
    stepCatalog.push({ kind: 'decision', type: 'ifElse', pick: 'decision:ifElse', label: 'IF / ELSE-IF / ELSE Branch', cat: 'logic', icon: nodeIconClass('decision', 'ifElse') });
    stepCatalog.sort(function(a, b) {
      return String(a.label || '').localeCompare(String(b.label || ''), 'da', { numeric: true, sensitivity: 'base' });
    });

    var catDefs = [
      ['all', 'All'],
      ['lighting', 'Lighting & Color'],
      ['devices', 'Devices & Media'],
      ['modes', 'Modes, Variables & Files'],
      ['logic', 'Logic & Waits']
    ];

    openModal('Insert Step into Flow',
      mergeHtml +
      '<div style="display:flex;flex-direction:column;gap:10px;">' +
        '<input id="insModalStepFilter" type="text" class="hfb-input" style="height:2.4rem;min-height:2.4rem;font-size:1rem;" placeholder="Search ' + stepCatalog.length + ' steps...">' +
        '<div id="insModalCatBar" style="display:flex;flex-wrap:wrap;gap:6px;">' +
          catDefs.map(function(cd, cIdx) {
            return '<button type="button" class="hfb-btn hfb-btn-sm' + (cIdx === 0 ? ' hfb-btn-primary' : '') + '" data-step-cat="' + cd[0] + '">' + esc(cd[1]) + '</button>';
          }).join('') +
        '</div>' +
        '<div id="insModalStepGrid" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"></div>' +
      '</div>', '');

    var modalBodyEl = document.getElementById('modalBody');
    if (!modalBodyEl) return;

    modalBodyEl.querySelectorAll('[data-merge-to]').forEach(function(mb) {
      mb.addEventListener('click', function() {
        var targetId = mb.getAttribute('data-merge-to');
        closeModal();
        connectFlowBranchToExistingStep(tailFrom, effTailPort, targetId);
      });
    });

    var activeCat = 'all';
    var filterInp = document.getElementById('insModalStepFilter');
    var gridEl = document.getElementById('insModalStepGrid');
    var catBarEl = document.getElementById('insModalCatBar');

    function renderStepCatalogGrid() {
      if (!gridEl) return;
      var q = filterInp ? String(filterInp.value || '').trim().toLowerCase() : '';
      var matches = stepCatalog.filter(function(item) {
        if (activeCat !== 'all' && item.cat !== activeCat) return false;
        if (!q) return true;
        return item.label.toLowerCase().indexOf(q) !== -1 || item.type.toLowerCase().indexOf(q) !== -1 || item.kind.toLowerCase().indexOf(q) !== -1;
      });
      if (matches.length === 0) {
        gridEl.innerHTML = '<div style="grid-column:1 / -1;padding:16px;text-align:center;color:var(--hfb-muted);font-size:0.875rem;">No steps match your filter.</div>';
        return;
      }
      gridEl.innerHTML = matches.map(function(item) {
        return '<button type="button" class="hfb-btn" data-pick="' + esc(item.pick) + '" style="height:auto;padding:10px 12px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;text-align:left;white-space:normal;">' +
          '<i class="' + item.icon + '" style="flex-shrink:0;"></i> ' +
          '<span>' + esc(item.label) + '</span>' +
        '</button>';
      }).join('');
      gridEl.querySelectorAll('[data-pick]').forEach(function(b) {
        b.addEventListener('click', function() {
          var parts = b.getAttribute('data-pick').split(':');
          closeModal();
          insertNewFlowNode(parts[0], parts[1], edgeIdx, tailFrom, tailPort);
        });
      });
    }

    if (catBarEl) {
      catBarEl.querySelectorAll('[data-step-cat]').forEach(function(cb) {
        cb.addEventListener('click', function() {
          activeCat = cb.getAttribute('data-step-cat') || 'all';
          catBarEl.querySelectorAll('[data-step-cat]').forEach(function(x) {
            x.classList.toggle('hfb-btn-primary', x.getAttribute('data-step-cat') === activeCat);
          });
          renderStepCatalogGrid();
        });
      });
    }
    if (filterInp) {
      filterInp.addEventListener('input', renderStepCatalogGrid);
    }
    renderStepCatalogGrid();
    if (filterInp) {
      try { filterInp.focus(); } catch (eFocus) {}
    }
  }
''' + "\n" + '''
  function insertNewFlowNode(kind, type, edgeIdx, tailFrom, tailPort) {
    var id = genId(kind.substring(0, 3));
    var newNode = { id: id, kind: kind, type: type, label: nodeTypeLabel(kind, type), config: {} };
    if (kind === 'action') {
      if (type === 'setLevel') { newNode.label = 'Dim Lights'; newNode.config = { deviceIds: [], level: 100 }; }
      else if (type === 'adjustLevel') { newNode.label = 'Adjust Dimmer +10%'; newNode.config = { deviceIds: [], delta: 10, wrap: false }; }
      else if (type === 'adjustColorTemperature') { newNode.label = 'Adjust CT +200K'; newNode.config = { deviceIds: [], delta: 200, minCT: 1800, maxCT: 6500 }; }
      else if (type === 'setCircadianCT') { newNode.label = 'Circadian Solar CT'; newNode.config = { deviceIds: [], minCT: 2700, maxCT: 5500, adjustBrightness: false, minLevel: 30, maxLevel: 100, onlyWhenOn: true }; }
      else if (type === 'setColorTemperature') { newNode.label = 'Set Color Temperature'; newNode.config = { deviceIds: [], colorTemperature: 2700 }; }
      else if (type === 'setLightEffect') { newNode.label = 'Set Light Effect'; newNode.config = { deviceIds: [], effectId: 1 }; }
      else if (type === 'pingHost') { newNode.label = 'ICMP Ping'; newNode.config = { host: '192.168.1.1', count: 3, resultScope: 'local', resultVar: '', resultField: 'packetLoss' }; }
      else if (type === 'setVariable') {
        var firstLv = getDocLocalVars()[0];
        var firstHv = getSortedHubVars()[0];
        newNode.label = 'Set Variable';
        newNode.config = firstLv
          ? { scope: 'local', varName: firstLv.name, operation: 'set', value: firstLv.initialValue }
          : (firstHv ? { scope: 'global', varName: firstHv.name, operation: 'set', value: firstHv.value } : { scope: 'local', varName: '', operation: 'set', value: '' });
      }
      else if (type === 'startLevelChange') { newNode.label = 'Start Raising Dimmer'; newNode.config = { deviceIds: [], direction: 'up' }; }
      else if (type === 'stopLevelChange') { newNode.label = 'Stop Dimmer Change'; newNode.config = { deviceIds: [] }; }
      else if (type === 'turnOn') { newNode.label = 'Turn On'; newNode.config = { deviceIds: [] }; }
      else if (type === 'turnOff') { newNode.label = 'Turn Off'; newNode.config = { deviceIds: [] }; }
      else if (type === 'toggle') { newNode.label = 'Toggle Switch'; newNode.config = { deviceIds: [] }; }
      else if (type === 'setColor') { newNode.label = 'Set Color'; newNode.config = { deviceIds: [], hue: 11, saturation: 100, level: 40 }; }
      else if (type === 'setMode') {
        var firstMode = sortByAlphaLabel(state.modes || [], function(m) { return m.name; })[0];
        newNode.label = 'Set System Mode';
        newNode.config = { modeId: firstMode ? firstMode.id : '' };
      }
      else if (type === 'setModeLighting') {
        var initPresets = {};
        (state.modes || []).forEach(function(m, mIdx) {
          initPresets[String(m.id)] = (mIdx === 0) ? { action: 'on', level: 80 } : { action: 'skip' };
        });
        newNode.label = 'Set Lighting by Mode';
        newNode.config = { deviceIds: [], presets: initPresets };
      }
      else if (type === 'lock') { newNode.label = 'Lock'; newNode.config = { deviceIds: [] }; }
      else if (type === 'unlock') { newNode.label = 'Unlock'; newNode.config = { deviceIds: [] }; }
      else if (type === 'openShade') { newNode.label = 'Open Shade'; newNode.config = { deviceIds: [] }; }
      else if (type === 'closeShade') { newNode.label = 'Close Shade'; newNode.config = { deviceIds: [] }; }
      else if (type === 'setShadePosition') { newNode.label = 'Set Shade Position'; newNode.config = { deviceIds: [], position: 50 }; }
      else if (type === 'setFanSpeed') { newNode.label = 'Set Fan Speed'; newNode.config = { deviceIds: [], speed: 'auto' }; }
      else if (type === 'pushButton') { newNode.label = 'Push Button'; newNode.config = { deviceIds: [], action: 'push', buttonNumber: 1 }; }
      else if (type === 'controlPlayer') { newNode.label = 'Control Media Player'; newNode.config = { deviceIds: [], command: 'play' }; }
      else if (type === 'setVolume') { newNode.label = 'Set Speaker Volume'; newNode.config = { deviceIds: [], volume: 50 }; }
      else if (type === 'controlGarageDoor') { newNode.label = 'Open Garage Door'; newNode.config = { deviceIds: [], command: 'open' }; }
      else if (type === 'controlValve') { newNode.label = 'Close Valve'; newNode.config = { deviceIds: [], command: 'close' }; }
      else if (type === 'controlSiren') { newNode.label = 'Siren & Strobe'; newNode.config = { deviceIds: [], command: 'both' }; }
      else if (type === 'playChime') { newNode.label = 'Play Chime'; newNode.config = { deviceIds: [], soundNumber: 1 }; }
      else if (type === 'setHsm') { newNode.label = 'Set HSM'; newNode.config = { operation: 'armAway' }; }
      else if (type === 'sendNotification') { newNode.label = 'Send Notification'; newNode.config = { deviceIds: [], message: 'Alert' }; }
      else if (type === 'speak') { newNode.label = 'Speak Message'; newNode.config = { deviceIds: [], message: 'Alert', volume: 50 }; }
      else if (type === 'captureDevices') { newNode.label = 'Capture State'; newNode.config = { deviceIds: [], slot: 'default' }; }
      else if (type === 'restoreDevices') { newNode.label = 'Restore State'; newNode.config = { deviceIds: [], slot: 'default' }; }
      else if (type === 'mirrorDevices') { newNode.label = 'Mirror / Sync Devices'; newNode.config = { deviceIds: [], sourceDeviceId: null, syncSwitch: true, forwardOff: true, syncLevel: true }; }
      else if (type === 'repeatAction') { newNode.label = 'Repeat Every 30s'; newNode.config = { minutes: 0, seconds: 30, maxIterations: 5, action: { type: 'toggle', config: { deviceIds: [] } }, stopWhen: { operator: 'all', conditions: [] } }; }
      else if (type === 'controlThermostat') { newNode.label = 'Set Thermostat'; newNode.config = { deviceIds: [], heatingSetpoint: 21 }; }
      else if (type === 'syncThermostatSensors') { newNode.label = 'Sync Thermostat Sensors'; newNode.config = { deviceIds: [], sensorDeviceIds: [], sensorOffset: 0 }; }
      else if (type === 'customCommand') { newNode.label = 'Custom Command'; newNode.config = { deviceIds: [], command: 'refresh', parameters: [] }; }
      else if (type === 'appendToFile') { newNode.label = 'Append to Local File'; newNode.config = { fileName: 'alerts.txt', message: '%date% %time% - %device%: %value%' }; }
      else if (type === 'cancelPendingWaits') { newNode.label = 'Cancel Pending Waits'; newNode.config = { targetFlowId: null }; }
      else if (type === 'httpRequest') { newNode.label = 'HTTP Request'; newNode.config = { method: 'GET', url: 'http://127.0.0.1', contentType: 'application/json', body: '' }; }
      else if (type === 'logMessage') { newNode.label = 'Write Log'; newNode.config = { level: 'info', message: 'Flow step reached' }; }
      else if (type === 'runFlow') { var otherR = (state.flows || []).find(function(x) { return Number(x.id) !== Number(state.activeFlowId); }); newNode.label = 'Run Flow'; newNode.config = { targetFlowId: otherR ? Number(otherR.id) : null, bypassConditions: false }; }
    } else if (kind === 'wait') {
      if (type === 'waitForConditions') {
        newNode.label = 'Wait for Inactivity';
        newNode.config = { operator: 'all', staysSeconds: 240, conditions: [{ id: genId('c'), type: 'motion', config: { deviceIds: defaultDeviceIdsForCap('MotionSensor'), state: 'inactive', matchMode: 'all' } }] };
      } else if (type === 'waitForEvent') {
        newNode.label = 'Wait for Event';
        newNode.config = { eventType: 'switch', deviceIds: defaultDeviceIdsForCap('Switch'), event: 'off', timeoutSeconds: 0 };
      } else if (type === 'waitUntilTime') {
        newNode.label = 'Wait Until 23:00';
        newNode.config = { timeType: 'clock', time: '23:00', offsetMinutes: 0 };
      } else {
        newNode.label = 'Delay 1m';
        newNode.config = { minutes: 1, seconds: 0 };
      }
    } else if (kind === 'decision') {
      newNode.label = 'IF Condition';
      newNode.config = {
        hasElse: false,
        branches: [{ port: 'b0', label: 'IF', operator: 'all', conditions: [{ id: genId('c'), type: 'switch', config: { deviceIds: defaultDeviceIdsForCap('Switch'), state: 'off', matchMode: 'all' } }] }]
      };
    }

    state.doc.nodes.push(newNode);
    if (edgeIdx !== null && state.doc.edges[edgeIdx]) {
      var oldEdge = state.doc.edges[edgeIdx];
      var oldTarget = oldEdge.to;
      oldEdge.to = id;
      var outPort = (kind === 'decision') ? 'b0' : 'next';
      state.doc.edges.push({ from: id, to: oldTarget, port: outPort });
    } else if (tailFrom) {
      var effTailPort = tailPort || 'next';
      state.doc.edges.push({ from: tailFrom, to: id, port: effTailPort });
      if (effTailPort === 'else') {
        var tailSrcNode = (state.doc.nodes || []).find(function(n) { return n.id === tailFrom; });
        if (tailSrcNode && tailSrcNode.kind === 'decision') {
          tailSrcNode.config = tailSrcNode.config || {};
          tailSrcNode.config.hasElse = true;
        }
      }
    }
    setDirty(true);
    state.selectedNodeId = id;
    renderCanvas();
    openInspector(id);
  }

  function deleteNodeById(nodeId) {
    if (!state.doc || nodeId === '__req__') return;
    var incoming = state.doc.edges.filter(function(e) { return e.to === nodeId; });
    var outgoing = state.doc.edges.filter(function(e) { return e.from === nodeId; });
    state.doc.edges = state.doc.edges.filter(function(e) { return e.from !== nodeId && e.to !== nodeId; });
    if (incoming.length > 0 && outgoing.length === 1) {
      incoming.forEach(function(inc) {
        state.doc.edges.push({ from: inc.from, to: outgoing[0].to, port: inc.port });
      });
    }
    state.doc.nodes = state.doc.nodes.filter(function(n) { return n.id !== nodeId; });
    pruneCustomCanvasPosForNode(state.doc, nodeId);
    (state.doc.nodes || []).forEach(function(dn) {
      if (dn && dn.kind === 'decision' && dn.config) {
        dn.config.hasElse = (state.doc.edges || []).some(function(e) { return e.from === dn.id && e.port === 'else'; });
      }
    });
    state.selectedNodeId = null;
    document.getElementById('inspectorDrawer').style.display = 'none';
    setDirty(true);
    renderCanvas();
  }

  function renderDevicePickerHtml(fieldKey, selectedIds, filterCap) {
    var selSet = {};
    (selectedIds || []).forEach(function(x) { selSet[String(x)] = true; });
    var capsArr = Array.isArray(filterCap) ? filterCap : (filterCap ? [filterCap] : []);
    var showAll = Boolean(state.devPickerShowAll && state.devPickerShowAll[fieldKey]);
    var matchingList = state.devices.filter(function(d) {
      if (capsArr.length === 0) return true;
      if (selSet[String(d.id)]) return true;
      var dCaps = Array.isArray(d.capabilities) ? d.capabilities : [];
      return capsArr.some(function(c) { return dCaps.indexOf(c) !== -1; });
    });
    var hasSubset = (capsArr.length > 0 && matchingList.length > 0 && matchingList.length < state.devices.length);
    var list = (!hasSubset || showAll) ? state.devices : matchingList;
    list = sortByAlphaLabel(list, function(d) { return d.name; });
    var hdrBar = '';
    if (hasSubset) {
      hdrBar = '<div class="hfb-picker-filter-bar">' +
        '<span>' + (showAll ? ('Showing all ' + state.devices.length + ' devices') : ('Showing ' + matchingList.length + ' matching of ' + state.devices.length)) + '</span>' +
        '<button type="button" class="hfb-picker-toggle-link" data-picker-toggle="' + esc(fieldKey) + '">' +
          (showAll ? ('Filter matching (' + matchingList.length + ')') : ('Show all (' + state.devices.length + ')')) +
        '</button>' +
      '</div>';
    }
    return hdrBar + '<div class="hfb-dev-box" data-dev-picker="' + esc(fieldKey) + '">' +
      list.map(function(d) {
        var chk = selSet[String(d.id)] ? ' checked' : '';
        var rm = d.room ? (' <span style="color:var(--hfb-muted);font-size:0.75rem;">(' + esc(d.room) + ')</span>') : '';
        return '<label class="hfb-dev-row"><input type="checkbox" value="' + d.id + '"' + chk + '> <span>' + esc(d.name) + rm + '</span></label>';
      }).join('') +
    '</div>';
  }
''' + "\n" + '''
  function renderConditionsEditorHtml(conds, groupKey) {
    var condTypeList = sortByAlphaLabel(Object.keys(CONDITION_TYPE_LABELS), conditionTypeLabel);
    var sortedModes = sortByAlphaLabel(state.modes || [], function(m) { return m.name; });
    var sortedHsmSt = sortByAlphaLabel(HSM_STATUS_OPTIONS, stateValueLabel);
    var sortedHsmAl = sortByAlphaLabel(HSM_ALERT_OPTIONS, stateValueLabel);
    var items = (conds || []).map(function(c, idx) {
      var cfg = c.config || c;
      var t = c.type || 'motion';
      var body = '';
      if (t === 'timeBetween') {
        var stIsSol = Boolean(cfg.startType && cfg.startType !== 'clock');
        var enIsSol = Boolean(cfg.endType && cfg.endType !== 'clock');
        var stCalc = stIsSol ? calcSolarPointHHmm(cfg.startType, cfg.startOffsetMinutes || 0) : '';
        var enCalc = enIsSol ? calcSolarPointHHmm(cfg.endType, cfg.endOffsetMinutes || 0) : '';
        body =
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<div><label>Start Reference</label><select class="hfb-input" data-cfield="startType" data-cidx="' + idx + '">' +
              ['clock','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + ((cfg.startType || 'clock') === o ? ' selected' : '') + '>' + esc(timeRefOptionLabel(o)) + '</option>'; }).join('') +
            '</select></div>' +
            '<div><label>' + (stIsSol ? ('Offset (Minutes)' + (stCalc ? (' (' + esc(stCalc) + ')') : '')) : 'Clock Time') + '</label>' +
              (stIsSol
                ? '<input type="number" class="hfb-input" data-cfield="startOffsetMinutes" data-cidx="' + idx + '" value="' + (cfg.startOffsetMinutes || 0) + '">'
                : '<input type="time" class="hfb-input" data-cfield="startTime" data-cidx="' + idx + '" value="' + esc(cfg.startTime || '07:00') + '">') +
            '</div>' +
            '<div><label>End Reference</label><select class="hfb-input" data-cfield="endType" data-cidx="' + idx + '">' +
              ['clock','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + ((cfg.endType || 'clock') === o ? ' selected' : '') + '>' + esc(timeRefOptionLabel(o)) + '</option>'; }).join('') +
            '</select></div>' +
            '<div><label>' + (enIsSol ? ('Offset (Minutes)' + (enCalc ? (' (' + esc(enCalc) + ')') : '')) : 'Clock Time') + '</label>' +
              (enIsSol
                ? '<input type="number" class="hfb-input" data-cfield="endOffsetMinutes" data-cidx="' + idx + '" value="' + (cfg.endOffsetMinutes || 0) + '">'
                : '<input type="time" class="hfb-input" data-cfield="endTime" data-cidx="' + idx + '" value="' + esc(cfg.endTime || '22:00') + '">') +
            '</div>' +
          '</div>';
      } else if (t === 'daysOfWeek') {
        var dSel = Array.isArray(cfg.days) ? cfg.days.map(Number) : [];
        body = '<div class="hfb-dev-box" data-days-picker="' + idx + '">' +
          ISO_DAYS.map(function(pair) {
            var ck = dSel.indexOf(pair[0]) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + pair[0] + '"' + ck + '> <span>' + esc(pair[1]) + '</span></label>';
          }).join('') + '</div>';
      } else if (NUMERIC_TYPES_LIST.indexOf(t) !== -1) {
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], capFilterForStep(t)) +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.operator || 'lte') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
            '</select>' +
          '</div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:0.85fr 1.25fr;gap:6px;">' +
            '<input type="number" step="any" class="hfb-input" data-cfield="value" data-cidx="' + idx + '" value="' + (cfg.value !== undefined ? cfg.value : 50) + '"' + (cfg.operator === 'changes' ? ' disabled' : '') + '>' +
            '<select class="hfb-input" data-cfield="matchMode" data-cidx="' + idx + '">' +
              '<option value="all"' + (cfg.matchMode === 'all' ? ' selected' : '') + '>All selected devices</option>' +
              '<option value="any"' + (cfg.matchMode !== 'all' ? ' selected' : '') + '>Any selected device</option>' +
            '</select>' +
          '</div>';
      } else if (t === 'button') {
        var bOpts = getDeviceSupportedButtonEvents(cfg.deviceIds, false);
        if (cfg.event && bOpts.indexOf(cfg.event) === -1) bOpts = sortByAlphaLabel(bOpts.concat([cfg.event]), stateValueLabel);
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], capFilterForStep('button')) +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="event" data-cidx="' + idx + '">' +
              bOpts.map(function(ev) { return '<option value="' + ev + '"' + ((cfg.event || 'pushed') === ev ? ' selected' : '') + '>' + esc(stateValueLabel(ev)) + '</option>'; }).join('') +
            '</select>' +
            renderButtonNumberSelectHtml('data-cfield="buttonNumber" data-cidx="' + idx + '"', cfg.deviceIds, cfg.buttonNumber || 0, true) +
          '</div>';
      } else if (t === 'customAttribute') {
        var caAttrs = getDevicesUnionAttributes(cfg.deviceIds);
        var curCaAttr = cfg.attribute || caAttrs[0] || 'switch';
        if (curCaAttr && caAttrs.indexOf(curCaAttr) === -1) caAttrs = sortByAlphaLabel(caAttrs.concat([curCaAttr]), function(x) { return x; });
        var caSpec = getDeviceAttributeSpec(cfg.deviceIds, curCaAttr);
        var caOps = VAR_OP_SELECT_OPTIONS.concat([['changes', 'Changes (Any new reading)']]);
        var curCaOp = cfg.operator || 'eq';
        var caValCtrl = '';
        if (curCaOp === 'changes') {
          caValCtrl = '<input type="text" class="hfb-input" disabled value="" placeholder="(Any change)">';
        } else if (caSpec.values.length > 0 && (curCaOp === 'eq' || curCaOp === 'neq')) {
          var caEnumVals = caSpec.values.slice();
          var curCaStr = String(cfg.value !== undefined ? cfg.value : caEnumVals[0]);
          if (curCaStr && caEnumVals.indexOf(curCaStr) === -1) caEnumVals = sortByAlphaLabel(caEnumVals.concat([curCaStr]), function(x) { return x; });
          caValCtrl = '<select class="hfb-input" data-cfield="value" data-cidx="' + idx + '">' +
            caEnumVals.map(function(ev) { return '<option value="' + esc(ev) + '"' + (curCaStr === ev ? ' selected' : '') + '>' + esc(ev) + '</option>'; }).join('') +
          '</select>';
        } else if (caSpec.dataType === 'BOOLEAN' && (curCaOp === 'eq' || curCaOp === 'neq')) {
          var curBoolStr = String(cfg.value) === 'true' ? 'true' : 'false';
          caValCtrl = '<select class="hfb-input" data-cfield="value" data-cidx="' + idx + '"><option value="false"' + (curBoolStr !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (curBoolStr === 'true' ? ' selected' : '') + '>true</option></select>';
        } else {
          caValCtrl = '<input type="text" class="hfb-input" placeholder="Target value..." data-cfield="value" data-cidx="' + idx + '" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '">';
        }
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="attribute" data-cidx="' + idx + '">' +
              caAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + (curCaAttr === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select>' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              caOps.map(function(p) { return '<option value="' + p[0] + '"' + (curCaOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
            '</select>' +
          '</div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:0.85fr 1.25fr;gap:6px;">' +
            caValCtrl +
            '<select class="hfb-input" data-cfield="matchMode" data-cidx="' + idx + '">' +
              '<option value="all"' + (cfg.matchMode === 'all' ? ' selected' : '') + '>All selected devices</option>' +
              '<option value="any"' + (cfg.matchMode !== 'all' ? ' selected' : '') + '>Any selected device</option>' +
            '</select>' +
          '</div>';
      } else if (t === 'deviceActivity') {
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              '<option value="activeWithin"' + (cfg.operator === 'activeWithin' ? ' selected' : '') + '>Active Within</option>' +
              '<option value="inactiveFor"' + (cfg.operator !== 'activeWithin' ? ' selected' : '') + '>Inactive For &gt;=</option>' +
            '</select>' +
          '</div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<input type="number" min="0" class="hfb-input" data-cfield="hours" data-cidx="' + idx + '" placeholder="Hours" value="' + (cfg.hours !== undefined ? cfg.hours : 24) + '">' +
            '<input type="number" min="0" class="hfb-input" data-cfield="minutes" data-cidx="' + idx + '" placeholder="Mins" value="' + (cfg.minutes !== undefined ? cfg.minutes : 0) + '">' +
          '</div>' +
          '<select class="hfb-input" data-cfield="matchMode" data-cidx="' + idx + '">' +
            '<option value="all"' + (cfg.matchMode === 'all' ? ' selected' : '') + '>All selected devices</option>' +
            '<option value="any"' + (cfg.matchMode !== 'all' ? ' selected' : '') + '>Any selected device</option>' +
          '</select>';
      } else if (t === 'systemMode') {
        var mSel = (cfg.modeIds || []).map(String);
        body = '<div class="hfb-dev-box" data-mode-picker="' + idx + '">' +
          sortedModes.map(function(m) {
            var ck = mSel.indexOf(String(m.id)) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + m.id + '"' + ck + '> <span>' + esc(m.name) + '</span></label>';
          }).join('') + '</div>' +
          '<div class="hfb-compact-checks"><label style="font-size:0.875rem;display:inline-flex;align-items:center;gap:6px;cursor:pointer;"><input type="checkbox" data-cfield="negate" data-cidx="' + idx + '"' + (cfg.negate ? ' checked' : '') + '> <span>NOT in selected modes</span></label></div>';
      } else if (t === 'hsmStatus') {
        var hsSel = Array.isArray(cfg.statuses) ? cfg.statuses.map(String) : (cfg.status ? [String(cfg.status)] : []);
        body = '<div class="hfb-dev-box" data-hsm-picker="' + idx + '">' +
          sortedHsmSt.map(function(st) {
            var ck = hsSel.indexOf(st) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(st) + '"' + ck + '> <span>' + esc(stateValueLabel(st)) + '</span></label>';
          }).join('') + '</div>';
      } else if (t === 'hsmAlert') {
        var haSel = Array.isArray(cfg.alerts) ? cfg.alerts.map(String) : (cfg.alert ? [String(cfg.alert)] : ['any']);
        body = '<div class="hfb-dev-box" data-hsm-alert-picker="' + idx + '">' +
          sortedHsmAl.map(function(al) {
            var ck = haSel.indexOf(al) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(al) + '"' + ck + '> <span>' + esc(stateValueLabel(al)) + '</span></label>';
          }).join('') + '</div>';
      } else if (t === 'variable') {
        var vSc = (cfg.scope || 'local') === 'global' ? 'global' : 'local';
        var vPool = vSc === 'global' ? getSortedHubVars() : getDocLocalVars();
        var cmpSrc = cfg.compareSource || 'constant';
        var cmpSc = (cfg.compareScope || 'local') === 'global' ? 'global' : 'local';
        var cmpPool = cmpSc === 'global' ? getSortedHubVars() : getDocLocalVars();
        var sortedDevs = sortByAlphaLabel(state.devices || [], function(d) { return d.name; });
        var rhsHtml = '';
        if (cmpSrc === 'variable') {
          rhsHtml = '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="compareScope" data-cidx="' + idx + '">' +
              '<option value="global"' + (cmpSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (cmpSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select>' +
            '<select class="hfb-input" data-cfield="compareVarName" data-cidx="' + idx + '">' +
              '<option value="">-- Select Variable --</option>' +
              cmpPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.compareVarName === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
            '</select></div>';
        } else if (cmpSrc === 'device') {
          var cmpDevAttrs = getDevicesUnionAttributes(cfg.compareDeviceId);
          if (cfg.compareAttribute && cmpDevAttrs.indexOf(cfg.compareAttribute) === -1) cmpDevAttrs = sortByAlphaLabel(cmpDevAttrs.concat([cfg.compareAttribute]), function(x) { return x; });
          rhsHtml = '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="compareDeviceId" data-cidx="' + idx + '">' +
              '<option value=""' + (!cfg.compareDeviceId ? ' selected' : '') + '>-- Select Device --</option>' +
              sortedDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.compareDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select>' +
            '<select class="hfb-input" data-cfield="compareAttribute" data-cidx="' + idx + '">' +
              cmpDevAttrs.map(function(a) { return '<option value="' + esc(a) + '"' + ((cfg.compareAttribute || cmpDevAttrs[0] || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div>';
        } else if (getVarDataType(vSc, cfg.varName) === 'boolean') {
          var curVarBool = String(cfg.value) === 'true' ? 'true' : 'false';
          rhsHtml = '<select class="hfb-input" data-cfield="value" data-cidx="' + idx + '"><option value="false"' + (curVarBool !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (curVarBool === 'true' ? ' selected' : '') + '>true</option></select>';
        } else {
          rhsHtml = '<input type="text" class="hfb-input" placeholder="Target value (e.g. 25, home)" data-cfield="value" data-cidx="' + idx + '" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '">';
        }
        body =
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:0.85fr 1.15fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="scope" data-cidx="' + idx + '">' +
              '<option value="global"' + (vSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (vSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select>' +
            '<select class="hfb-input" data-cfield="varName" data-cidx="' + idx + '">' +
              '<option value="">-- Select Variable --</option>' +
              vPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.type + ')') + '</option>'; }).join('') +
            '</select>' +
          '</div>' +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              VAR_OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.operator || 'eq') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
            '</select>' +
            '<select class="hfb-input" data-cfield="compareSource" data-cidx="' + idx + '">' +
              '<option value="constant"' + (cmpSrc === 'constant' ? ' selected' : '') + '>Constant Value</option>' +
              '<option value="device"' + (cmpSrc === 'device' ? ' selected' : '') + '>Device Attribute</option>' +
              '<option value="variable"' + (cmpSrc === 'variable' ? ' selected' : '') + '>Another Variable</option>' +
            '</select>' +
          '</div>' + rhsHtml;
      } else {
        var statesByType = {
          acceleration: ['active','inactive'], alarm: ['both','off','on','siren','strobe'], carbonMonoxide: ['clear','detected','tested'], contact: ['closed','open'],
          door: ['closed','closing','open','opening'], gas: ['clear','detected','tested'], lock: ['locked','unlocked'], motion: ['active','inactive'],
          presence: ['not present','present'], shock: ['clear','detected'], smoke: ['clear','detected','tested'],
          sound: ['detected','not detected'], switch: ['off','on'], tamper: ['clear','detected'],
          thermostatMode: ['auto','cool','emergency heat','heat','off'],
          thermostatOperatingState: ['cooling','fan only','heating','idle'],
          valve: ['closed','open'], water: ['dry','wet'], windowShade: ['closed','closing','open','opening','partially open']
        };
        var opts = sortByAlphaLabel(statesByType[t] || ['off','on'], stateValueLabel);
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], capFilterForStep(t)) +
          '<div class="hfb-compact-grid" style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="state" data-cidx="' + idx + '">' +
              opts.map(function(s) { return '<option value="' + s + '"' + (cfg.state === s ? ' selected' : '') + '>' + esc(stateValueLabel(s)) + '</option>'; }).join('') +
            '</select>' +
            '<select class="hfb-input" data-cfield="matchMode" data-cidx="' + idx + '">' +
              '<option value="all"' + (cfg.matchMode === 'all' ? ' selected' : '') + '>All selected devices</option>' +
              '<option value="any"' + (cfg.matchMode !== 'all' ? ' selected' : '') + '>Any selected device</option>' +
            '</select>' +
          '</div>';
      }

      return '<div class="hfb-cond-card" data-cgroup="' + esc(groupKey) + '" data-cidx="' + idx + '">' +
        '<div class="hfb-compact-checks" style="display:flex;gap:6px;align-items:center;">' +
          '<select class="hfb-input" style="flex:1;min-width:0;" data-ctype-idx="' + idx + '">' +
            condTypeList.map(function(ct) {
              return '<option value="' + ct + '"' + (t === ct ? ' selected' : '') + '>' + esc(conditionTypeLabel(ct)) + '</option>';
            }).join('') +
          '</select>' +
          '<label style="font-size:0.875rem;display:inline-flex;align-items:center;gap:4px;flex-shrink:0;cursor:pointer;" title="Invert condition (NOT)"><input type="checkbox" data-cneg-idx="' + idx + '"' + (c.negate === true ? ' checked' : '') + '> <span>NOT</span></label>' +
          '<button class="hfb-icon-btn" data-del-cond="' + idx + '" title="Remove Condition"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>' +
        '</div>' + body +
      '</div>';
    }).join('');
    return items + '<button class="hfb-btn w-full" data-add-cond="' + esc(groupKey) + '"><i class="fa-regular fa-plus"></i> <span>Add Condition</span></button>';
  }
''' + "\n" + '''
  function renderConditionGroupEditorHtml(grpObj, groupKey) {
    grpObj.conditions = grpObj.conditions || [];
    grpObj.groups = grpObj.groups || [];
    var subHtml = grpObj.groups.map(function(sg, gIdx) {
      sg.conditions = sg.conditions || [];
      var sgKey = groupKey + '_sg_' + gIdx;
      return '<div class="hfb-cond-card" style="margin-top:8px;border-left:3px solid var(--hfb-accent);">' +
        '<div class="hfb-sg-hdr hfb-compact-checks" style="display:flex;align-items:center;justify-content:space-between;gap:6px;margin-bottom:6px;flex-wrap:wrap;">' +
          '<span class="font-bold" style="font-size:0.875rem;">Sub-Group #' + (gIdx + 1) + '</span>' +
          '<div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">' +
            '<label style="font-size:0.875rem;display:inline-flex;align-items:center;gap:6px;"><input type="checkbox" data-sg-neg="' + gIdx + '"' + (sg.negate ? ' checked' : '') + '> <span>NOT</span></label>' +
            '<select class="hfb-input hfb-input-cell" style="width:auto;" data-sg-op="' + gIdx + '">' +
              '<option value="all"' + (sg.operator !== 'any' ? ' selected' : '') + '>All True (AND)</option>' +
              '<option value="any"' + (sg.operator === 'any' ? ' selected' : '') + '>Any True (OR)</option>' +
            '</select>' +
            '<button type="button" class="hfb-icon-btn" title="Remove Sub-Group" data-del-sg="' + gIdx + '"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>' +
          '</div>' +
        '</div>' +
        '<div data-sg-conds="' + gIdx + '">' + renderConditionsEditorHtml(sg.conditions, sgKey) + '</div>' +
      '</div>';
    }).join('');
    return '<div data-main-conds="' + esc(groupKey) + '">' + renderConditionsEditorHtml(grpObj.conditions, groupKey) + '</div>' +
      subHtml +
      '<button type="button" class="hfb-btn w-full" style="margin-top:6px;" data-add-sg="' + esc(groupKey) + '"><i class="fa-regular fa-plus"></i> <span>Add Condition Sub-Group (AND / OR)</span></button>';
  }

  function bindConditionGroupEditorEvents(containerEl, grpObj, refreshFn) {
    if (!containerEl || !grpObj) return;
    initCanvasPrimeDropdowns(containerEl);
    initCanvasPrimeSwitches(containerEl);
    if (!Array.isArray(grpObj.conditions)) grpObj.conditions = [];
    var mainBox = containerEl.querySelector('[data-main-conds]');
    if (mainBox) {
      bindConditionEditorEvents(mainBox, grpObj.conditions, refreshFn);
    }
    var addSgBtn = containerEl.querySelector('[data-add-sg]');
    if (addSgBtn) {
      addSgBtn.onclick = function() {
        if (!Array.isArray(grpObj.groups)) grpObj.groups = [];
        grpObj.groups.push({ operator: (grpObj.operator === 'any' ? 'all' : 'any'), conditions: [{ id: genId('c'), type: 'switch', config: { deviceIds: defaultDeviceIdsForCap('Switch'), state: 'on', matchMode: 'any' } }] });
        setDirty(true);
        refreshFn();
        renderCanvas();
      };
    }
    containerEl.querySelectorAll('[data-sg-op]').forEach(function(sel) {
      sel.onchange = function() {
        var gi = Number(sel.getAttribute('data-sg-op'));
        if (Array.isArray(grpObj.groups) && grpObj.groups[gi]) grpObj.groups[gi].operator = sel.value;
        setDirty(true);
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-sg-neg]').forEach(function(cb) {
      cb.onchange = function() {
        var gi = Number(cb.getAttribute('data-sg-neg'));
        if (Array.isArray(grpObj.groups) && grpObj.groups[gi]) grpObj.groups[gi].negate = cb.checked;
        setDirty(true);
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-del-sg]').forEach(function(btn) {
      btn.onclick = function() {
        var gi = Number(btn.getAttribute('data-del-sg'));
        if (Array.isArray(grpObj.groups)) {
          grpObj.groups.splice(gi, 1);
          if (grpObj.groups.length === 0) delete grpObj.groups;
        }
        setDirty(true);
        refreshFn();
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-sg-conds]').forEach(function(sgBox) {
      var gi = Number(sgBox.getAttribute('data-sg-conds'));
      if (Array.isArray(grpObj.groups) && grpObj.groups[gi]) {
        bindConditionEditorEvents(sgBox, grpObj.groups[gi].conditions, refreshFn);
      }
    });
  }

  function bindConditionEditorEvents(containerEl, condArray, refreshFn) {
    containerEl.querySelectorAll('[data-add-cond]').forEach(function(btn) {
      btn.addEventListener('click', function() {
        condArray.push({ id: genId('c'), type: 'motion', config: { deviceIds: defaultDeviceIdsForCap('MotionSensor'), state: 'inactive', matchMode: 'all' } });
        setDirty(true);
        refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-del-cond]').forEach(function(btn) {
      btn.addEventListener('click', function() {
        condArray.splice(Number(btn.getAttribute('data-del-cond')), 1);
        setDirty(true);
        refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-ctype-idx]').forEach(function(sel) {
      sel.addEventListener('change', function() {
        var idx = Number(sel.getAttribute('data-ctype-idx'));
        var nt = sel.value;
        var defStateMap = {
          acceleration: 'active', carbonMonoxide: 'detected', contact: 'open', door: 'open',
          lock: 'locked', motion: 'inactive', presence: 'present', shock: 'detected',
          smoke: 'detected', sound: 'detected', switch: 'off', thermostatMode: 'heat',
          thermostatOperatingState: 'heating', valve: 'open', water: 'wet', windowShade: 'open'
        };
        var ntCaps = capFilterForStep(nt);
        var defCapName = (Array.isArray(ntCaps) && ntCaps.length > 0) ? ntCaps[0] : null;
        var defCfg = { deviceIds: defaultDeviceIdsForCap(defCapName), state: defStateMap[nt] || 'off', matchMode: 'all' };
        if (nt === 'motion') defCfg = { deviceIds: defaultDeviceIdsForCap('MotionSensor'), state: 'inactive', matchMode: 'all' };
        else if (nt === 'button') defCfg = { deviceIds: defaultDeviceIdsForCap('PushableButton'), event: 'pushed', buttonNumber: 0 };
        else if (nt === 'customAttribute') {
          var caDefDevs = defaultDeviceIdsForCap('Actuator');
          var caDefAttrs = getDevicesUnionAttributes(caDefDevs);
          var caFirstAttr = caDefAttrs[0] || 'switch';
          var caFirstSpec = getDeviceAttributeSpec(caDefDevs, caFirstAttr);
          defCfg = { deviceIds: caDefDevs, attribute: caFirstAttr, operator: 'eq', value: (caFirstSpec.values[0] || ''), matchMode: 'any' };
        }
        else if (nt === 'deviceActivity') defCfg = { deviceIds: defaultDeviceIdsForCap(null), operator: 'inactiveFor', hours: 24, minutes: 0, matchMode: 'any' };
        else if (nt === 'timeBetween') defCfg = { startType: 'clock', startTime: '07:00', endType: 'clock', endTime: '22:00' };
        else if (nt === 'daysOfWeek') defCfg = { days: [1,2,3,4,5] };
        else if (NUMERIC_TYPES_LIST.indexOf(nt) !== -1) defCfg = { deviceIds: defaultDeviceIdsForCap(defCapName), operator: 'lte', value: 50, matchMode: 'any' };
        else if (nt === 'systemMode') defCfg = { modeIds: state.modes[0] ? [state.modes[0].id] : [] };
        else if (nt === 'hsmStatus') defCfg = { statuses: ['armedAway'] };
        else if (nt === 'hsmAlert') defCfg = { alerts: ['any'] };
        else if (nt === 'variable') {
          var flv = getDocLocalVars()[0];
          var fhv = getSortedHubVars()[0];
          defCfg = flv
            ? { scope: 'local', varName: flv.name, operator: 'eq', compareSource: 'constant', value: flv.initialValue }
            : { scope: 'global', varName: fhv ? fhv.name : '', operator: 'eq', compareSource: 'constant', value: fhv ? fhv.value : '' };
        }
        var nextCondObj = { id: condArray[idx].id || genId('c'), type: nt, config: defCfg };
        if (condArray[idx] && condArray[idx].negate === true) nextCondObj.negate = true;
        condArray[idx] = nextCondObj;
        setDirty(true);
        refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-cneg-idx]').forEach(function(cb) {
      cb.addEventListener('change', function() {
        var idx = Number(cb.getAttribute('data-cneg-idx'));
        if (!condArray[idx]) return;
        if (cb.checked) condArray[idx].negate = true;
        else delete condArray[idx].negate;
        setDirty(true);
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-cfield]').forEach(function(inp) {
      inp.addEventListener('change', function() {
        var idx = Number(inp.getAttribute('data-cidx'));
        var f = inp.getAttribute('data-cfield');
        var cfg = condArray[idx].config = condArray[idx].config || {};
        cfg[f] = (inp.type === 'checkbox')
          ? Boolean(inp.checked)
          : ((inp.type === 'number' || f === 'compareDeviceId' || f === 'buttonNumber') ? (inp.value === '' ? null : Number(inp.value)) : inp.value);
        if (f === 'compareDeviceId' && cfg.compareDeviceId) {
          var cmpAttrs = getDevicesUnionAttributes(cfg.compareDeviceId);
          if (!cfg.compareAttribute || cmpAttrs.indexOf(cfg.compareAttribute) === -1) cfg.compareAttribute = cmpAttrs[0] || 'switch';
        }
        if (inp.type === 'checkbox' && !cfg[f]) delete cfg[f];
        setDirty(true);
        if (f === 'attribute' && condArray[idx].type === 'customAttribute') {
          var newSpec = getDeviceAttributeSpec(cfg.deviceIds, cfg.attribute);
          if (newSpec.values.length > 0 && newSpec.values.indexOf(String(cfg.value || '')) === -1) cfg.value = newSpec.values[0];
          else if (newSpec.dataType === 'BOOLEAN' && cfg.value !== 'true' && cfg.value !== 'false') cfg.value = 'false';
          refreshFn();
          renderCanvas();
          return;
        }
        if (f === 'startType' || f === 'endType' || f === 'startOffsetMinutes' || f === 'endOffsetMinutes' || f === 'operator' || f === 'scope' || f === 'varName' || f === 'compareSource' || f === 'compareScope' || f === 'compareDeviceId') refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-picker-toggle]').forEach(function(tBtn) {
      tBtn.addEventListener('click', function(e) {
        e.preventDefault();
        e.stopPropagation();
        var pk = tBtn.getAttribute('data-picker-toggle');
        if (!state.devPickerShowAll) state.devPickerShowAll = {};
        state.devPickerShowAll[pk] = !state.devPickerShowAll[pk];
        refreshFn();
      });
    });
    containerEl.querySelectorAll('[data-dev-picker^="cond_dev_"]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-dev-picker').replace('cond_dev_', ''));
      box.addEventListener('change', function() {
        var ids = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.deviceIds = ids;
        if (condArray[idx].type === 'button' || condArray[idx].type === 'customAttribute') {
          if (condArray[idx].type === 'button') {
            var detCondBtns = resolveDeviceButtonCount(ids);
            if (detCondBtns > 0 && Number(condArray[idx].config.buttonNumber || 0) > detCondBtns) {
              condArray[idx].config.buttonNumber = 0;
            }
          } else {
            var uAttrs = getDevicesUnionAttributes(ids);
            if (uAttrs.length > 0 && (!condArray[idx].config.attribute || uAttrs.indexOf(condArray[idx].config.attribute) === -1)) {
              condArray[idx].config.attribute = uAttrs[0];
            }
          }
          setDirty(true);
          refreshFn();
          renderCanvas();
          return;
        }
        setDirty(true);
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-mode-picker]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-mode-picker'));
      box.addEventListener('change', function() {
        var ids = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.modeIds = ids;
        setDirty(true);
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-hsm-picker]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-hsm-picker'));
      box.addEventListener('change', function() {
        var sts = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { sts.push(cb.value); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.statuses = sts;
        setDirty(true);
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-hsm-alert-picker]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-hsm-alert-picker'));
      box.addEventListener('change', function() {
        var als = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { als.push(cb.value); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.alerts = als;
        setDirty(true);
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-days-picker]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-days-picker'));
      box.addEventListener('change', function() {
        var days = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { days.push(Number(cb.value)); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.days = days;
        setDirty(true);
        renderCanvas();
      });
    });
  }
'''
}
