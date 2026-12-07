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
      bodyEl.innerHTML = '<div style="color:var(--hfb-muted);font-size:12px;">Select a Flow above to view its attributes.</div>';
      var listEmpty = document.getElementById('flowListEl');
      if (listEmpty) listEmpty.style.paddingBottom = Math.max(panelEl.offsetHeight + 10, 48) + 'px';
      return;
    }

    var usage = collectActiveDocUsage(state.doc);
    var createdTs = state.activeFlowCreatedAt || state.doc.createdAt || null;
    var createdTxt = createdTs ? new Date(Number(createdTs)).toLocaleString() : '--';
    var lastModTs = state.activeFlowLastModifiedAt || createdTs || null;
    var lastModTxt = lastModTs ? new Date(Number(lastModTs)).toLocaleString() : '--';
    var originTxt = state.activeFlowOrigin || state.doc.origin || 'Manually';

    var trigTs = state.activeFlowLastTriggeredAt || null;
    var runCnt = Number(state.activeFlowRunCount || 0);
    var trigTxt = (trigTs ? new Date(Number(trigTs)).toLocaleString() : 'Never') + ' · ' + runCnt + ' run' + (runCnt === 1 ? '' : 's');

    var retrigLbl = RETRIGGER_LABELS[state.doc.retriggerMode || 'restart'] || humanizeCamel(state.doc.retriggerMode || 'restart');
    var pWaits = (state.liveStatus && Array.isArray(state.liveStatus.pendingWaits)) ? state.liveStatus.pendingWaits : [];
    var aRepeats = (state.liveStatus && state.liveStatus.activeRepeats && typeof state.liveStatus.activeRepeats === 'object') ? Object.keys(state.liveStatus.activeRepeats).length : 0;
    var waitSummary = '0 active waits';
    if (pWaits.length > 0) {
      var firstRem = (pWaits[0].remainingSeconds !== null && pWaits[0].remainingSeconds !== undefined) ? (' (' + pWaits[0].remainingSeconds + 's)') : '';
      waitSummary = pWaits.length + ' waiting' + firstRem;
    }
    if (aRepeats > 0) {
      waitSummary += ' · ' + aRepeats + ' repeat' + (aRepeats === 1 ? '' : 's');
    }

    var schedTxt = 'None';
    if (!state.paused && state.activeFlowNextScheduleEpoch) {
      var nxtStr = new Date(Number(state.activeFlowNextScheduleEpoch)).toLocaleString();
      schedTxt = (state.activeFlowNextScheduleLabel ? (state.activeFlowNextScheduleLabel + ' · ') : '') + nxtStr;
    } else if (usage.docSchedules.length > 0) {
      schedTxt = usage.docSchedules.join(', ') + (state.paused ? ' (Paused)' : '');
    }

    var mutedNone = '<span style="color:var(--hfb-muted);font-size:11.5px;">None</span>';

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
    bodyEl.innerHTML =
      '<div class="hfb-attr-group">' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-rotate-left"></i><span>Version</span></span></div>' +
          '<div class="hfb-attr-val"><button type="button" id="attrVersionHistBtn" class="hfb-attr-chip" title="Open Version History &amp; Revert">v' + verNum + ' &middot; History</button></div>' +
        '</div>' +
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
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-bolt"></i><span>Last triggered &amp; runs</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(trigTxt) + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-hourglass-half"></i><span>Re-trigger &amp; active waits</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(retrigLbl + ' · ' + waitSummary) + '</div>' +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-stopwatch"></i><span>Schedules &amp; timers</span></span></div>' +
          '<div class="hfb-attr-val">' + esc(schedTxt) + '</div>' +
        '</div>' +
      '</div>' +
      '<div class="hfb-attr-group">' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-lightbulb"></i><span>Devices in use</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:10px;">' + usage.devices.length + '</span></div>' +
          devHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-brackets-curly"></i><span>Variables in use</span><button type="button" id="attrManageVarsBtn" class="hfb-attr-plus-btn" title="Manage Flow Local Variables &amp; Hubitat Global Variables" aria-label="Manage Variables"><i class="fa-regular fa-plus"></i></button></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:10px;">' + usage.variables.length + '</span></div>' +
          varHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-shield-halved"></i><span>Modes &amp; HSM in use</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:10px;">' + usage.modesAndHsm.length + '</span></div>' +
          modeHsmHtml +
        '</div>' +
        '<div class="hfb-attr-row">' +
          '<div class="hfb-attr-lbl"><span class="hfb-attr-lbl-grp"><i class="fa-regular fa-diagram-project"></i><span>Linked flows</span></span><span class="hfb-pill hfb-pill-muted" style="padding:0 6px;font-size:10px;">' + usage.linkedFlows.length + '</span></div>' +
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
        var doSwitch = function() {
          apiGet('/api/flows/get', { flowId: targetRid }).then(function(res) {
            if (res && res.success) applyLoadedFlow(res);
          });
        };
        if (state.dirty) {
          openConfirmModal('Discard Unsaved Changes', 'Switch flows and discard unsaved changes to <strong>' + esc(state.activeFlowName) + '</strong>?', 'Discard Changes', true, doSwitch);
          return;
        }
        doSwitch();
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
    ['jsonEditorBtn', 'runNowBtn', 'simulateBtn', 'historyDrawerBtn', 'traceDrawerBtn', 'deleteFlowBtn', 'saveFlowBtn'].forEach(function(btnId) {
      var bEl = document.getElementById(btnId);
      if (bEl) bEl.disabled = !hasFlow;
    });
    var verBadge = document.getElementById('toolbarVersionBadge');
    var verTxt = document.getElementById('toolbarVersionText');
    if (verBadge) {
      verBadge.style.display = hasFlow ? 'inline-flex' : 'none';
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
  }

  function renderFlowSidebar() {
    var box = document.getElementById('flowListEl');
    var q = (state.searchQuery || '').toLowerCase();
    var clrBtn = document.getElementById('flowSearchClearBtn');
    if (clrBtn) clrBtn.style.display = q ? 'inline-flex' : 'none';
    var filtered = state.flows
      .filter(function(r) { return !q || String(r.name || '').toLowerCase().indexOf(q) !== -1; })
      .sort(function(a, b) {
        return String(a.name || '').localeCompare(String(b.name || ''), undefined, { numeric: true, sensitivity: 'base' }) || ((Number(a.id) || 0) - (Number(b.id) || 0));
      });
    if (filtered.length === 0) {
      box.innerHTML = '<div style="padding:16px;text-align:center;color:var(--hfb-muted);font-size:12.5px;">No matching flows</div>';
      return;
    }
    box.innerHTML = filtered.map(function(r) {
      var isPaused = Boolean(r.paused);
      var pIcon = isPaused ? 'fa-pause' : 'fa-play';
      var pTitle = isPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
      var waitTag = (!isPaused && (r.pendingWaitCount || 0) > 0)
        ? ('<span class="hfb-pill hfb-pill-info">Waiting (' + r.pendingWaitCount + ')</span>')
        : '';
      var act = (r.id === state.activeFlowId) ? ' active' : '';
      return '<div class="hfb-flow-item' + act + '" data-fid="' + r.id + '">' +
        '<div class="hfb-flow-item-hdr">' +
          '<button type="button" class="hfb-flow-status-btn ' + (isPaused ? 'is-paused' : 'is-active') + '" data-pause-fid="' + r.id + '" data-paused="' + isPaused + '" title="' + pTitle + '" aria-label="' + pTitle + '"><i class="fa-regular ' + pIcon + '"></i></button>' +
          '<div class="hfb-flow-item-title" title="' + esc(r.name) + '">' + esc(r.name) + '</div>' +
          waitTag +
        '</div>' +
      '</div>';
    }).join('');
    box.querySelectorAll('button[data-pause-fid]').forEach(function(pBtn) {
      pBtn.addEventListener('click', function(e) {
        e.preventDefault();
        e.stopPropagation();
        var rid = Number(pBtn.getAttribute('data-pause-fid'));
        var curPaused = pBtn.getAttribute('data-paused') === 'true';
        pBtn.disabled = true;
        apiPost('/api/flows/pause', { flowId: rid, paused: !curPaused }).then(function(res) {
          if (res && res.success) {
            if (res.summary && Array.isArray(res.summary.flows)) {
              state.flows = res.summary.flows;
            }
            if (Number(rid) === Number(state.activeFlowId)) {
              state.paused = Boolean(res.paused);
              syncToolbar();
              renderFlowAttributesPanel();
              pollLiveFlowStatus();
            }
            renderFlowSidebar();
            broadcastFlowPauseSync({ flowId: rid, paused: Boolean(res.paused) });
            showBanner(res.paused ? 'Flow paused' : 'Flow resumed', 'info', 2200);
          } else {
            pBtn.disabled = false;
          }
        }).catch(function() { pBtn.disabled = false; });
      });
    });
    box.querySelectorAll('.hfb-flow-item').forEach(function(el) {
      el.addEventListener('click', function(e) {
        if (e.target && e.target.closest && e.target.closest('button[data-pause-fid]')) return;
        var rid = Number(el.getAttribute('data-fid'));
        if (rid === state.activeFlowId) return;
        var loadTarget = function() {
          apiGet('/api/flows/get', { flowId: rid }).then(function(res) {
            if (res && res.success) applyLoadedFlow(res);
          });
        };
        if (state.dirty) {
          openConfirmModal('Discard Unsaved Changes', 'Switch flows and discard unsaved changes to <strong>' + esc(state.activeFlowName) + '</strong>?', 'Discard Changes', true, loadTarget);
          return;
        }
        loadTarget();
      });
    });
  }

  function renderEmptyCanvas() {
    document.getElementById('edgesSvg').innerHTML = '';
    document.getElementById('nodesLayer').innerHTML = '<div style="padding:80px;color:var(--hfb-muted);font-size:15px;">Select a flow on the left or click <strong>+ New Flow</strong> to begin.</div>';
    if (!CFG.embed) renderFlowAttributesPanel();
  }

  function computeAutoLayout(doc, measuredSizes) {
    var sizes = measuredSizes || {};
    var nodes = (doc && doc.nodes) ? doc.nodes : [];
    var edges = (doc && doc.edges) ? doc.edges : [];
    var ranks = {};
    var inDeg = {};
    var adj = {};
    nodes.forEach(function(n) {
      ranks[n.id] = (n.kind === 'trigger') ? 0 : 1;
      inDeg[n.id] = 0;
      adj[n.id] = [];
    });
    edges.forEach(function(e) {
      if (adj[e.from] && inDeg[e.to] !== undefined) {
        adj[e.from].push(e.to);
        inDeg[e.to]++;
      }
    });
    var queue = nodes.filter(function(n) { return inDeg[n.id] === 0; }).map(function(n) { return n.id; });
    var guard = 0;
    while (queue.length > 0 && guard < 600) {
      guard++;
      var u = queue.shift();
      (adj[u] || []).forEach(function(v) {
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

    var pos = {};
    var reqDim = sizes['__req__'] || { w: 280, h: 96 };

    if (state.layoutDir === 'TB') {
      var CENTER_X = 360;
      var GAP_X = 36;
      var GAP_Y = 64;
      pos['__req__'] = {
        x: Math.round(CENTER_X - reqDim.w / 2),
        y: 24,
        w: reqDim.w,
        h: reqDim.h
      };
      var curY = pos['__req__'].y + reqDim.h + 56;
      for (var r = 0; r <= maxRank; r++) {
        var row = byRank[r] || [];
        if (row.length === 0) continue;
        var totalW = 0;
        var rowMaxH = 0;
        row.forEach(function(n, idx) {
          var d = sizes[n.id] || { w: 240, h: 92 };
          totalW += d.w + (idx > 0 ? GAP_X : 0);
          if (d.h > rowMaxH) rowMaxH = d.h;
        });
        var curX = CENTER_X - totalW / 2;
        row.forEach(function(n) {
          var d = sizes[n.id] || { w: 240, h: 92 };
          pos[n.id] = { x: Math.round(curX), y: Math.round(curY + (rowMaxH - d.h) / 2), w: d.w, h: d.h };
          curX += d.w + GAP_X;
        });
        curY += rowMaxH + GAP_Y;
      }
    } else {
      var CENTER_Y = 260;
      var GAP_COL_X = 84;
      var GAP_COL_Y = 28;
      pos['__req__'] = {
        x: 24,
        y: Math.round(CENTER_Y - reqDim.h / 2),
        w: reqDim.w,
        h: reqDim.h
      };
      var curColX = pos['__req__'].x + reqDim.w + 72;
      for (var r2 = 0; r2 <= maxRank; r2++) {
        var col = byRank[r2] || [];
        if (col.length === 0) continue;
        var totalH = 0;
        var colMaxW = 0;
        col.forEach(function(n, idx) {
          var d = sizes[n.id] || { w: 240, h: 92 };
          totalH += d.h + (idx > 0 ? GAP_COL_Y : 0);
          if (d.w > colMaxW) colMaxW = d.w;
        });
        var curColY = CENTER_Y - totalH / 2;
        col.forEach(function(n) {
          var d = sizes[n.id] || { w: 240, h: 92 };
          pos[n.id] = { x: Math.round(curColX + (colMaxW - d.w) / 2), y: Math.round(curColY), w: d.w, h: d.h };
          curColY += d.h + GAP_COL_Y;
        });
        curColX += colMaxW + GAP_COL_X;
      }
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
    return pos;
  }
'''
}

String getCanvasJsPart2() {
    return '''
  function renderCanvas() {
    if (!state.doc) return renderEmptyCanvas();
    var doc = state.doc;
    var nodesEl = document.getElementById('nodesLayer');
    var svgEl = document.getElementById('edgesSvg');

    // Pass 1: Render node cards first so we can measure exact rendered box heights/widths
    var cardHtmlParts = [];
    var curDiff = (state.dirty && state.savedDoc) ? (state.cachedDiff || computeFlowDiff()) : null;
    var nodeDiffMap = curDiff ? curDiff.nodeDiffStatus : {};

    var req = doc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
    var reqLive = (state.liveStatus && state.liveStatus.requiredExpression) ? state.liveStatus.requiredExpression : null;
    var reqPill = !req.enabled
      ? '<span class="hfb-pill hfb-pill-muted">Disabled</span>'
      : ((reqLive && reqLive.passed === false) ? '<span class="hfb-pill hfb-pill-err">FALSE</span>' : '<span class="hfb-pill hfb-pill-ok">TRUE</span>');
    var reqDiffBadge = nodeDiffMap['__req__'] ? '<span class="hfb-pill hfb-pill-warn">EDITED</span>' : '';
    var reqDiffCls = nodeDiffMap['__req__'] ? ' diff-modified' : '';
    var reqOpVerbose = GROUP_OP_LABELS[req.operator || 'all'] || 'All True';
    var retrigVerbose = RETRIGGER_LABELS[doc.retriggerMode || 'restart'] || humanizeCamel(doc.retriggerMode || 'restart');

    cardHtmlParts.push(
      '<div class="hfb-node hfb-node-req' + reqDiffCls + (state.selectedNodeId === '__req__' ? ' selected' : '') + '" data-nid="__req__" style="left:0px;top:0px;">' +
        '<div class="hfb-node-hdr"><span class="hfb-node-kind kind-req"><i class="fa-regular fa-shield-halved"></i> <span>Gate &amp; Settings</span></span><span style="display:inline-flex;gap:4px;align-items:center;">' + reqDiffBadge + reqPill + '</span></div>' +
        '<div class="hfb-node-title"><i class="hfb-node-title-ico fa-regular fa-shield-halved"></i><span>Required Expression (' + esc(reqOpVerbose) + ') &middot; ' + esc(retrigVerbose) + '</span></div>' +
        '<div class="hfb-node-sub">' + renderReqCardBodyHtml(doc) + '</div>' +
      '</div>'
    );

    var nodeByIdMap = {};
    (doc.nodes || []).forEach(function(n) {
      nodeByIdMap[n.id] = n;
      var selCls = (state.selectedNodeId === n.id) ? ' selected' : '';
      var simCls = state.simulatedIds[n.id] ? ' sim-hit' : '';
      var dStat = nodeDiffMap[n.id] || '';
      var diffCls = dStat === 'added' ? ' diff-added' : (dStat === 'modified' ? ' diff-modified' : '');
      var diffPill = dStat === 'added'
        ? '<span class="hfb-pill hfb-pill-ok">NEW</span>'
        : (dStat === 'modified' ? '<span class="hfb-pill hfb-pill-warn">EDITED</span>' : '');
      var liveBadge = '';
      if (state.liveStatus) {
        var waits = (state.liveStatus.pendingWaits || []).filter(function(w) { return w.nodeId === n.id; });
        if (waits.length > 0) {
          var rem = waits[0].remainingSeconds !== null && waits[0].remainingSeconds !== undefined ? (waits[0].remainingSeconds + 's') : 'Active';
          liveBadge = '<span class="hfb-pill hfb-pill-info">&#9203; ' + esc(rem) + '</span>';
        } else if (state.liveStatus.nodeEvaluations && state.liveStatus.nodeEvaluations[n.id]) {
          var ne = state.liveStatus.nodeEvaluations[n.id];
          if (n.kind === 'decision') {
            var pLbl = ne.selectedPort ? portDisplayLabel(n, ne.selectedPort) : 'None';
            liveBadge = '<span class="hfb-pill hfb-pill-info">&rarr; ' + esc(pLbl) + '</span>';
          } else if (ne.passed !== undefined) {
            liveBadge = ne.passed ? '<span class="hfb-pill hfb-pill-ok">TRUE</span>' : '<span class="hfb-pill hfb-pill-warn">FALSE</span>';
          }
        }
      }
      var badgeText = kindLabel(n.kind) + ' · ' + nodeTypeLabel(n.kind, n.type);
      var kIco = kindIconClass(n.kind);
      var nIco = nodeIconClass(n.kind, n.type);
      var disCls = n.disabled ? ' is-disabled' : '';
      var disPill = n.disabled ? '<span class="hfb-pill hfb-pill-muted">Disabled</span>' : '';
      cardHtmlParts.push(
        '<div class="hfb-node' + disCls + diffCls + selCls + simCls + '" data-kind="' + esc(n.kind) + '" data-nid="' + esc(n.id) + '" style="left:0px;top:0px;">' +
          '<div class="hfb-node-hdr"><span class="hfb-node-kind kind-' + esc(n.kind) + '"><i class="' + kIco + '"></i> <span>' + esc(badgeText) + '</span></span><span style="display:inline-flex;gap:4px;align-items:center;">' + disPill + diffPill + liveBadge + '</span></div>' +
          '<div class="hfb-node-title"><i class="hfb-node-title-ico ' + nIco + '"></i><span>' + esc(n.label || nodeTypeLabel(n.kind, n.type)) + '</span></div>' +
          '<div class="hfb-node-sub">' + renderNodeBodyHtml(n) + '</div>' +
        '</div>'
      );
    });

    nodesEl.innerHTML = cardHtmlParts.join('');

    // Measure natural card widths first, then unify all boxes in the flow to the same width
    var measuredSizes = {};
    var nodeDomById = {};
    var nodeEls = nodesEl.querySelectorAll('.hfb-node');
    var uniformW = 280;
    nodeEls.forEach(function(el) {
      var nid = el.getAttribute('data-nid');
      nodeDomById[nid] = el;
      var nw = el.offsetWidth || 280;
      if (nw > uniformW) uniformW = nw;
    });
    uniformW = Math.min(Math.max(Math.ceil(uniformW), 280), 480);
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
    var maxSvgX = 1200;
    var maxSvgY = 1200;
    var bMinX = Infinity, bMinY = Infinity, bMaxX = -Infinity, bMaxY = -Infinity;
    Object.keys(pos).forEach(function(nid) {
      var p = pos[nid];
      var el = nodeDomById[nid];
      if (el && p) {
        el.style.left = p.x + 'px';
        el.style.top = p.y + 'px';
      }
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
        maxX: bMaxX + (!CFG.embed && state.layoutDir === 'LR' ? 46 : 0),
        maxY: bMaxY + (!CFG.embed && state.layoutDir === 'TB' ? 46 : 0)
      };
    }

    var rp = pos['__req__'];
    var overlayParts = [];
    var svgPaths = [];

    // Dashed Gate connector wires from Required Expression card to Trigger node(s)
    var trigNodes = (doc.nodes || []).filter(function(n) { return n.kind === 'trigger'; });
    trigNodes.forEach(function(tn) {
      var tp = pos[tn.id];
      if (!rp || !tp) return;
      var gx1, gy1, gx2, gy2, gc1x, gc1y, gc2x, gc2y;
      if (state.layoutDir === 'TB') {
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

    if (!CFG.embed) {
      var addTrigX = rp.x + rp.w + 20;
      var addTrigY = rp.y + Math.round((rp.h - 32) / 2);
      if (trigNodes.length > 0 && pos[trigNodes[trigNodes.length - 1].id]) {
        var lp = pos[trigNodes[trigNodes.length - 1].id];
        if (state.layoutDir === 'TB') {
          addTrigX = lp.x + lp.w + 18;
          addTrigY = lp.y + Math.round((lp.h - 32) / 2);
        } else {
          addTrigX = lp.x + Math.round((lp.w - 116) / 2);
          addTrigY = lp.y + lp.h + 16;
        }
      }
      overlayParts.push('<button id="addTriggerQuickBtn" class="hfb-btn" style="position:absolute;left:' + addTrigX + 'px;top:' + addTrigY + 'px;"><i class="fa-regular fa-bolt"></i> <span>+ Add Trigger</span></button>');
    }

    // Solid Flow Edges — anchored to exact measured card borders, with '+' button at exact Bezier t=0.5 midpoint
    var outPortsByNode = {};
    (doc.edges || []).forEach(function(e, eIdx) {
      outPortsByNode[e.from] = outPortsByNode[e.from] || [];
      outPortsByNode[e.from].push(e.port || 'next');
      var p1 = pos[e.from];
      var p2 = pos[e.to];
      if (!p1 || !p2) return;
      var x1, y1, x2, y2, c1x, c1y, c2x, c2y;
      if (state.layoutDir === 'TB') {
        x1 = p1.x + p1.w / 2;
        y1 = p1.y + p1.h;
        x2 = p2.x + p2.w / 2;
        y2 = p2.y;
        var dy = Math.max(Math.abs(y2 - y1) * 0.5, 28);
        c1x = x1; c1y = y1 + dy; c2x = x2; c2y = y2 - dy;
      } else {
        x1 = p1.x + p1.w;
        y1 = p1.y + p1.h / 2;
        x2 = p2.x;
        y2 = p2.y + p2.h / 2;
        var dx = Math.max(Math.abs(x2 - x1) * 0.5, 34);
        c1x = x1 + dx; c1y = y1; c2x = x2 - dx; c2y = y2;
      }
      var strokeCol = (state.simulatedIds[e.from] && state.simulatedIds[e.to]) ? 'var(--hfb-ok)' : 'var(--hfb-edge)';
      svgPaths.push('<path d="M ' + x1 + ' ' + y1 + ' C ' + c1x + ' ' + c1y + ', ' + c2x + ' ' + c2y + ', ' + x2 + ' ' + y2 + '" fill="none" stroke="' + strokeCol + '" stroke-width="2.2" />');
      var mx = Math.round(0.125 * x1 + 0.375 * c1x + 0.375 * c2x + 0.125 * x2);
      var my = Math.round(0.125 * y1 + 0.375 * c1y + 0.375 * c2y + 0.125 * y2);
      if (e.port && e.port !== 'next') {
        var edgeLbl = portDisplayLabel(nodeByIdMap[e.from], e.port);
        overlayParts.push('<div class="hfb-edge-lbl" style="left:' + mx + 'px;top:' + (my - 20) + 'px;">' + esc(edgeLbl) + '</div>');
      }
      if (!CFG.embed) {
        overlayParts.push('<button class="hfb-edge-btn" data-edge-idx="' + eIdx + '" title="Insert step on this connection" style="left:' + mx + 'px;top:' + my + 'px;">+</button>');
      }
    });

    // Open Tail '+' buttons with short dashed stem connecting to the card border
    if (!CFG.embed) {
      (doc.nodes || []).forEach(function(n) {
        var p = pos[n.id];
        if (!p) return;
        var existing = outPortsByNode[n.id] || [];
        var wantedPorts = ['next'];
        if (n.kind === 'decision') {
          var brs = (n.config && n.config.branches) ? n.config.branches : [];
          wantedPorts = brs.map(function(b, i) { return b.port || ('b' + i); });
          if (!n.config || n.config.hasElse !== false) wantedPorts.push('else');
        } else if (n.kind === 'action' && n.type === 'repeatAction' && ((n.config && n.config.useLoopPort) || existing.indexOf('loop') !== -1)) {
          wantedPorts = ['loop', 'next'];
        }
        wantedPorts.forEach(function(portName, pIdx) {
          if (existing.indexOf(portName) !== -1) return;
          var sx, sy, bx, by;
          if (state.layoutDir === 'TB') {
            var xOff = (pIdx - (wantedPorts.length - 1) / 2) * 56;
            sx = p.x + p.w / 2 + xOff;
            sy = p.y + p.h;
            bx = sx;
            by = sy + 34;
          } else {
            var yOff = (pIdx - (wantedPorts.length - 1) / 2) * 36;
            sx = p.x + p.w;
            sy = p.y + p.h / 2 + yOff;
            bx = sx + 34;
            by = sy;
          }
          svgPaths.push('<line x1="' + sx + '" y1="' + sy + '" x2="' + bx + '" y2="' + by + '" stroke="var(--hfb-edge)" stroke-width="1.8" stroke-dasharray="4 4" opacity="0.65" />');
          var tailLbl = portDisplayLabel(n, portName);
          if (portName !== 'next') {
            overlayParts.push('<div class="hfb-edge-lbl" style="left:' + Math.round((sx + bx) / 2) + 'px;top:' + Math.round((sy + by) / 2 - 14) + 'px;">' + esc(tailLbl) + '</div>');
          }
          overlayParts.push('<button class="hfb-edge-btn" data-tail-from="' + esc(n.id) + '" data-tail-port="' + esc(portName) + '" title="Append step (' + esc(tailLbl) + ')" style="left:' + Math.round(bx) + 'px;top:' + Math.round(by) + 'px;">+</button>');
        });
      });
    }

    svgEl.setAttribute('width', String(Math.max(4000, Math.ceil(maxSvgX))));
    svgEl.setAttribute('height', String(Math.max(4000, Math.ceil(maxSvgY))));
    svgEl.innerHTML = svgPaths.join('');
    nodesEl.insertAdjacentHTML('beforeend', overlayParts.join(''));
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
          state.selectedNodeId = el.getAttribute('data-nid');
          renderCanvas();
          openInspector(state.selectedNodeId);
        });
      });

      var addTrigBtn = document.getElementById('addTriggerQuickBtn');
      if (addTrigBtn) {
        addTrigBtn.addEventListener('click', function(ev) {
          ev.stopPropagation();
          addNewTriggerNode();
        });
      }

      nodesEl.querySelectorAll('.hfb-edge-btn').forEach(function(btn) {
        btn.addEventListener('click', function(ev) {
          ev.stopPropagation();
          var eIdx = btn.getAttribute('data-edge-idx');
          var tailFrom = btn.getAttribute('data-tail-from');
          var tailPort = btn.getAttribute('data-tail-port');
          promptInsertNodeModal(eIdx !== null ? Number(eIdx) : null, tailFrom, tailPort);
        });
      });
      renderFlowAttributesPanel();
    }
  }

  function applyTransform() {
    var stage = document.getElementById('canvasStage');
    stage.style.transform = 'translate(' + state.panX + 'px,' + state.panY + 'px) scale(' + state.zoom + ')';
    document.getElementById('zoomPctLabel').textContent = Math.round(state.zoom * 100) + '%';
  }

  function centerFlowInViewport(autoFitZoom) {
    var vpEl = document.getElementById('canvasViewport');
    var b = state.lastBounds;
    if (!vpEl || !b) return;
    var vpW = vpEl.clientWidth || 900;
    var vpH = vpEl.clientHeight || 700;
    var flowW = Math.max(b.maxX - b.minX, 1);
    var flowH = Math.max(b.maxY - b.minY, 1);
    var pad = CFG.embed ? 48 : 96;
    if (autoFitZoom) {
      var fitZ = Math.min(1.0, (vpW - pad) / flowW, (vpH - pad) / flowH);
      state.zoom = Math.max(0.4, Math.round(fitZ * 100) / 100);
    }
    var minMargin = CFG.embed ? 18 : 24;
    var cx = (b.minX + b.maxX) / 2;
    var cy = (b.minY + b.maxY) / 2;
    state.panX = Math.round(vpW / 2 - cx * state.zoom);
    state.panY = Math.round(vpH / 2 - cy * state.zoom);
    if (b.minY * state.zoom + state.panY < minMargin) state.panY = Math.round(minMargin - b.minY * state.zoom);
    if (b.minX * state.zoom + state.panX < minMargin) state.panX = Math.round(minMargin - b.minX * state.zoom);
    applyTransform();
  }
''' + "\n" + '''
  function genId(prefix) {
    return prefix + '_' + Math.random().toString(36).substring(2, 7);
  }

  function defaultDeviceIdsForCap(capName) {
    var found = state.devices.find(function(d) { return (d.capabilities || []).indexOf(capName) !== -1; }) || state.devices[0];
    return found ? [found.id] : [];
  }

  function addNewTriggerNode() {
    var newId = genId('trig');
    var firstAction = (state.doc.nodes || []).find(function(n) { return n.kind !== 'trigger'; });
    var newTrig = {
      id: newId,
      kind: 'trigger',
      type: 'motion',
      label: 'Motion Trigger',
      config: { deviceIds: defaultDeviceIdsForCap('MotionSensor'), event: 'active', staysSeconds: 0 }
    };
    state.doc.nodes.push(newTrig);
    if (firstAction) {
      var existingTrigEdge = (state.doc.edges || []).find(function(e) {
        var fn = state.doc.nodes.find(function(x) { return x.id === e.from; });
        return fn && fn.kind === 'trigger';
      });
      var entryId = existingTrigEdge ? existingTrigEdge.to : firstAction.id;
      state.doc.edges.push({ from: newId, to: entryId, port: 'next' });
    }
    setDirty(true);
    state.selectedNodeId = newId;
    renderCanvas();
    openInspector(newId);
  }

  function promptInsertNodeModal(edgeIdx, tailFrom, tailPort) {
    openModal('Insert Step into Flow',
      '<div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">' +
        '<button class="hfb-btn" data-pick="action:adjustColorTemperature" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-palette"></i> Adjust Color Temp (±K)</button>' +
        '<button class="hfb-btn" data-pick="action:adjustLevel" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-sliders"></i> Adjust Dimmer Level (±)</button>' +
        '<button class="hfb-btn" data-pick="action:captureDevices" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-camera"></i> Capture Device State</button>' +
        '<button class="hfb-btn" data-pick="action:controlSiren" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-bell-on"></i> Control Alarm / Siren</button>' +
        '<button class="hfb-btn" data-pick="action:controlGarageDoor" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-warehouse"></i> Control Garage Door</button>' +
        '<button class="hfb-btn" data-pick="action:controlThermostat" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-sliders"></i> Control Thermostat</button>' +
        '<button class="hfb-btn" data-pick="action:controlValve" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-faucet-drip"></i> Control Valve</button>' +
        '<button class="hfb-btn" data-pick="action:setLevel" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-lightbulb"></i> Dim / Set Level</button>' +
        '<button class="hfb-btn" data-pick="wait:delay" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-stopwatch"></i> Fixed Delay</button>' +
        '<button class="hfb-btn" data-pick="decision:ifElse" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-code-branch"></i> IF / ELSE-IF / ELSE Branch</button>' +
        '<button class="hfb-btn" data-pick="action:pingHost" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-network-wired"></i> ICMP Ping Host / IP</button>' +
        '<button class="hfb-btn" data-pick="action:playChime" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-music"></i> Play Chime / Tone</button>' +
        '<button class="hfb-btn" data-pick="action:sendNotification" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-bell"></i> Push Notification</button>' +
        '<button class="hfb-btn" data-pick="action:repeatAction" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-arrows-rotate"></i> Repeat Action Loop</button>' +
        '<button class="hfb-btn" data-pick="action:restoreDevices" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-rotate-left"></i> Restore Device State</button>' +
        '<button class="hfb-btn" data-pick="action:runFlow" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-diagram-project"></i> Run / Control Flow</button>' +
        '<button class="hfb-btn" data-pick="action:customCommand" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-code"></i> Run Custom Device Command</button>' +
        '<button class="hfb-btn" data-pick="action:httpRequest" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-file-code"></i> Send HTTP Request</button>' +
        '<button class="hfb-btn" data-pick="action:setCircadianCT" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-sun-bright"></i> Set Circadian Solar CT</button>' +
        '<button class="hfb-btn" data-pick="action:setHsm" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-shield-halved"></i> Set HSM Arm State</button>' +
        '<button class="hfb-btn" data-pick="action:setColor" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-palette"></i> Set RGB Color</button>' +
        '<button class="hfb-btn" data-pick="action:setVariable" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-brackets-curly"></i> Set Variable (Local / Global)</button>' +
        '<button class="hfb-btn" data-pick="action:speak" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-volume-high"></i> Speak TTS (with Volume)</button>' +
        '<button class="hfb-btn" data-pick="action:startLevelChange" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-arrows-up-down"></i> Start / Stop Dimmer Change</button>' +
        '<button class="hfb-btn" data-pick="action:turnOff" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-power-off"></i> Turn Off</button>' +
        '<button class="hfb-btn" data-pick="action:turnOn" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-power-off"></i> Turn On</button>' +
        '<button class="hfb-btn" data-pick="wait:waitForConditions" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-hourglass-half"></i> Wait for Conditions (Stays)</button>' +
        '<button class="hfb-btn" data-pick="wait:waitUntilTime" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-clock"></i> Wait Until Time / Sunset</button>' +
        '<button class="hfb-btn" data-pick="action:logMessage" style="height:auto;padding:11px 14px;border-radius:var(--border-radius,0.5rem);justify-content:flex-start;"><i class="fa-regular fa-list-timeline"></i> Write to Hubitat Logs</button>' +
      '</div>', '');

    document.getElementById('modalBody').querySelectorAll('[data-pick]').forEach(function(b) {
      b.addEventListener('click', function() {
        var parts = b.getAttribute('data-pick').split(':');
        closeModal();
        insertNewFlowNode(parts[0], parts[1], edgeIdx, tailFrom, tailPort);
      });
    });
  }

  function insertNewFlowNode(kind, type, edgeIdx, tailFrom, tailPort) {
    var id = genId(kind.substring(0, 3));
    var newNode = { id: id, kind: kind, type: type, label: type, config: {} };
    if (kind === 'action') {
      if (type === 'setLevel') { newNode.label = 'Dim Lights'; newNode.config = { deviceIds: defaultDeviceIdsForCap('SwitchLevel'), level: 100 }; }
      else if (type === 'adjustLevel') { newNode.label = 'Adjust Dimmer +10%'; newNode.config = { deviceIds: defaultDeviceIdsForCap('SwitchLevel'), delta: 10, wrap: false }; }
      else if (type === 'adjustColorTemperature') { newNode.label = 'Adjust CT +200K'; newNode.config = { deviceIds: defaultDeviceIdsForCap('ColorTemperature'), delta: 200, minCT: 1800, maxCT: 6500 }; }
      else if (type === 'setCircadianCT') { newNode.label = 'Circadian Solar CT'; newNode.config = { deviceIds: defaultDeviceIdsForCap('ColorTemperature'), minCT: 2700, maxCT: 5500, adjustBrightness: false, minLevel: 30, maxLevel: 100, onlyWhenOn: true }; }
      else if (type === 'pingHost') { newNode.label = 'ICMP Ping'; newNode.config = { host: '192.168.1.1', count: 3, resultScope: 'local', resultVar: '', resultField: 'packetLoss' }; }
      else if (type === 'setVariable') {
        var firstLv = getDocLocalVars()[0];
        var firstHv = getSortedHubVars()[0];
        newNode.label = 'Set Variable';
        newNode.config = firstLv
          ? { scope: 'local', varName: firstLv.name, operation: 'set', value: firstLv.initialValue }
          : (firstHv ? { scope: 'global', varName: firstHv.name, operation: 'set', value: firstHv.value } : { scope: 'local', varName: '', operation: 'set', value: '' });
      }
      else if (type === 'startLevelChange') { newNode.label = 'Start Raising Dimmer'; newNode.config = { deviceIds: defaultDeviceIdsForCap('ChangeLevel'), direction: 'up' }; }
      else if (type === 'stopLevelChange') { newNode.label = 'Stop Dimmer Change'; newNode.config = { deviceIds: defaultDeviceIdsForCap('ChangeLevel') }; }
      else if (type === 'turnOn') { newNode.label = 'Turn On'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Switch') }; }
      else if (type === 'turnOff') { newNode.label = 'Turn Off'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Switch') }; }
      else if (type === 'setColor') { newNode.label = 'Set Color'; newNode.config = { deviceIds: defaultDeviceIdsForCap('ColorControl'), hue: 11, saturation: 100, level: 40 }; }
      else if (type === 'controlGarageDoor') { newNode.label = 'Open Garage Door'; newNode.config = { deviceIds: defaultDeviceIdsForCap('GarageDoorControl'), command: 'open' }; }
      else if (type === 'controlValve') { newNode.label = 'Close Valve'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Valve'), command: 'close' }; }
      else if (type === 'controlSiren') { newNode.label = 'Siren & Strobe'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Alarm'), command: 'both' }; }
      else if (type === 'playChime') { newNode.label = 'Play Chime'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Chime'), soundNumber: 1 }; }
      else if (type === 'setHsm') { newNode.label = 'Set HSM'; newNode.config = { operation: 'armAway' }; }
      else if (type === 'sendNotification') { newNode.label = 'Send Notification'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Notification'), message: 'Alert' }; }
      else if (type === 'speak') { newNode.label = 'Speak Message'; newNode.config = { deviceIds: defaultDeviceIdsForCap('SpeechSynthesis'), message: 'Alert', volume: 50 }; }
      else if (type === 'captureDevices') { newNode.label = 'Capture State'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Switch'), slot: 'default' }; }
      else if (type === 'restoreDevices') { newNode.label = 'Restore State'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Switch'), slot: 'default' }; }
      else if (type === 'repeatAction') { newNode.label = 'Repeat Every 30s'; newNode.config = { minutes: 0, seconds: 30, maxIterations: 5, action: { type: 'toggle', config: { deviceIds: defaultDeviceIdsForCap('Switch') } }, stopWhen: { operator: 'all', conditions: [] } }; }
      else if (type === 'controlThermostat') { newNode.label = 'Set Thermostat'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Thermostat'), heatingSetpoint: 21 }; }
      else if (type === 'customCommand') { newNode.label = 'Custom Command'; newNode.config = { deviceIds: defaultDeviceIdsForCap('Actuator'), command: 'refresh', parameters: [] }; }
      else if (type === 'httpRequest') { newNode.label = 'HTTP Request'; newNode.config = { method: 'GET', url: 'http://127.0.0.1', contentType: 'application/json', body: '' }; }
      else if (type === 'logMessage') { newNode.label = 'Write Log'; newNode.config = { level: 'info', message: 'Flow step reached' }; }
      else if (type === 'runFlow') { var otherR = (state.flows || []).find(function(x) { return Number(x.id) !== Number(state.activeFlowId); }); newNode.label = 'Run Flow'; newNode.config = { targetFlowId: otherR ? Number(otherR.id) : null, bypassConditions: false }; }
    } else if (kind === 'wait') {
      if (type === 'waitForConditions') {
        newNode.label = 'Wait for Inactivity';
        newNode.config = { operator: 'all', staysSeconds: 240, conditions: [{ id: genId('c'), type: 'motion', config: { deviceIds: defaultDeviceIdsForCap('MotionSensor'), state: 'inactive', matchMode: 'all' } }] };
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
        hasElse: true,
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
      state.doc.edges.push({ from: tailFrom, to: id, port: tailPort || 'next' });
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
    state.selectedNodeId = null;
    document.getElementById('inspectorDrawer').style.display = 'none';
    setDirty(true);
    renderCanvas();
  }

  function renderDevicePickerHtml(fieldKey, selectedIds, filterCap) {
    var selSet = {};
    (selectedIds || []).forEach(function(x) { selSet[String(x)] = true; });
    var list = state.devices.filter(function(d) {
      if (!filterCap) return true;
      return (d.capabilities || []).indexOf(filterCap) !== -1 || selSet[String(d.id)];
    });
    if (list.length === 0) list = state.devices;
    list = sortByAlphaLabel(list, function(d) { return d.name; });
    return '<div class="hfb-dev-box" data-dev-picker="' + esc(fieldKey) + '">' +
      list.map(function(d) {
        var chk = selSet[String(d.id)] ? ' checked' : '';
        var rm = d.room ? (' <span style="color:var(--hfb-muted);font-size:11px;">(' + esc(d.room) + ')</span>') : '';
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
        body =
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<div><label>Start Reference</label><select class="hfb-input" data-cfield="startType" data-cidx="' + idx + '">' +
              ['clock','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + ((cfg.startType || 'clock') === o ? ' selected' : '') + '>' + esc(timeRefLabel(o)) + '</option>'; }).join('') +
            '</select></div>' +
            '<div><label>' + (cfg.startType && cfg.startType !== 'clock' ? 'Offset (Minutes)' : 'Clock Time (HH:mm)') + '</label>' +
              (cfg.startType && cfg.startType !== 'clock'
                ? '<input type="number" class="hfb-input" data-cfield="startOffsetMinutes" data-cidx="' + idx + '" value="' + (cfg.startOffsetMinutes || 0) + '">'
                : '<input type="text" class="hfb-input" data-cfield="startTime" data-cidx="' + idx + '" value="' + esc(cfg.startTime || '07:00') + '">') +
            '</div>' +
            '<div><label>End Reference</label><select class="hfb-input" data-cfield="endType" data-cidx="' + idx + '">' +
              ['clock','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + ((cfg.endType || 'clock') === o ? ' selected' : '') + '>' + esc(timeRefLabel(o)) + '</option>'; }).join('') +
            '</select></div>' +
            '<div><label>' + (cfg.endType && cfg.endType !== 'clock' ? 'Offset (Minutes)' : 'Clock Time (HH:mm)') + '</label>' +
              (cfg.endType && cfg.endType !== 'clock'
                ? '<input type="number" class="hfb-input" data-cfield="endOffsetMinutes" data-cidx="' + idx + '" value="' + (cfg.endOffsetMinutes || 0) + '">'
                : '<input type="text" class="hfb-input" data-cfield="endTime" data-cidx="' + idx + '" value="' + esc(cfg.endTime || '22:00') + '">') +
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
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.operator || 'lte') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
            '</select>' +
            '<input type="number" step="any" class="hfb-input" data-cfield="value" data-cidx="' + idx + '" value="' + (cfg.value !== undefined ? cfg.value : 50) + '"' + (cfg.operator === 'changes' ? ' disabled' : '') + '>' +
          '</div>';
      } else if (t === 'button') {
        var bOpts = sortByAlphaLabel(['pushed','held','doubleTapped','released'], stateValueLabel);
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="event" data-cidx="' + idx + '">' +
              bOpts.map(function(ev) { return '<option value="' + ev + '"' + ((cfg.event || 'pushed') === ev ? ' selected' : '') + '>' + esc(stateValueLabel(ev)) + '</option>'; }).join('') +
            '</select>' +
            '<input type="number" min="0" class="hfb-input" data-cfield="buttonNumber" data-cidx="' + idx + '" placeholder="Btn # (0=Any)" value="' + (cfg.buttonNumber || 0) + '">' +
          '</div>';
      } else if (t === 'deviceActivity') {
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div style="display:grid;grid-template-columns:1.2fr 0.8fr 0.8fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="operator" data-cidx="' + idx + '">' +
              '<option value="activeWithin"' + (cfg.operator === 'activeWithin' ? ' selected' : '') + '>Active Within</option>' +
              '<option value="inactiveFor"' + (cfg.operator !== 'activeWithin' ? ' selected' : '') + '>Inactive For &gt;=</option>' +
            '</select>' +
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
          }).join('') + '</div>';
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
          rhsHtml = '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="compareScope" data-cidx="' + idx + '">' +
              '<option value="global"' + (cmpSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (cmpSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select>' +
            '<select class="hfb-input" data-cfield="compareVarName" data-cidx="' + idx + '">' +
              '<option value="">-- Select Variable --</option>' +
              cmpPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.compareVarName === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
            '</select></div>';
        } else if (cmpSrc === 'device') {
          rhsHtml = '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="compareDeviceId" data-cidx="' + idx + '">' +
              sortedDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.compareDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select>' +
            '<select class="hfb-input" data-cfield="compareAttribute" data-cidx="' + idx + '">' +
              COMMON_DEVICE_ATTRS.map(function(a) { return '<option value="' + a + '"' + ((cfg.compareAttribute || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div>';
        } else {
          rhsHtml = '<input type="text" class="hfb-input" placeholder="Target value (e.g. true, 25, home)" data-cfield="value" data-cidx="' + idx + '" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '">';
        }
        body =
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<select class="hfb-input" data-cfield="scope" data-cidx="' + idx + '">' +
              '<option value="global"' + (vSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (vSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select>' +
            '<select class="hfb-input" data-cfield="varName" data-cidx="' + idx + '">' +
              '<option value="">-- Select Variable --</option>' +
              vPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.type + ')') + '</option>'; }).join('') +
            '</select>' +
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
        body = renderDevicePickerHtml('cond_dev_' + idx, cfg.deviceIds || [], null) +
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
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
        '<div style="display:flex;gap:6px;align-items:center;">' +
          '<select class="hfb-input" data-ctype-idx="' + idx + '">' +
            condTypeList.map(function(ct) {
              return '<option value="' + ct + '"' + (t === ct ? ' selected' : '') + '>' + esc(conditionTypeLabel(ct)) + '</option>';
            }).join('') +
          '</select>' +
          '<button class="hfb-icon-btn" data-del-cond="' + idx + '" title="Remove Condition">&times;</button>' +
        '</div>' + body +
      '</div>';
    }).join('');
    return items + '<button class="hfb-btn w-full" data-add-cond="' + esc(groupKey) + '">+ Add Condition</button>';
  }
''' + "\n" + '''
  function renderConditionGroupEditorHtml(grpObj, groupKey) {
    grpObj.conditions = grpObj.conditions || [];
    grpObj.groups = grpObj.groups || [];
    var subHtml = grpObj.groups.map(function(sg, gIdx) {
      sg.conditions = sg.conditions || [];
      var sgKey = groupKey + '_sg_' + gIdx;
      return '<div class="hfb-cond-card" style="margin-top:8px;border-left:3px solid var(--hfb-accent);">' +
        '<div style="display:flex;align-items:center;justify-content:space-between;gap:6px;margin-bottom:6px;">' +
          '<span class="font-bold" style="font-size:12px;">Sub-Group #' + (gIdx + 1) + '</span>' +
          '<div style="display:flex;align-items:center;gap:6px;">' +
            '<label style="font-size:11.5px;display:inline-flex;align-items:center;gap:4px;"><input type="checkbox" data-sg-neg="' + gIdx + '"' + (sg.negate ? ' checked' : '') + '> NOT</label>' +
            '<select class="hfb-input" style="width:auto;" data-sg-op="' + gIdx + '">' +
              '<option value="all"' + (sg.operator !== 'any' ? ' selected' : '') + '>All True (AND)</option>' +
              '<option value="any"' + (sg.operator === 'any' ? ' selected' : '') + '>Any True (OR)</option>' +
            '</select>' +
            '<button type="button" class="hfb-icon-btn" title="Remove Sub-Group" data-del-sg="' + gIdx + '">&times;</button>' +
          '</div>' +
        '</div>' +
        '<div data-sg-conds="' + gIdx + '">' + renderConditionsEditorHtml(sg.conditions, sgKey) + '</div>' +
      '</div>';
    }).join('');
    return '<div data-main-conds="' + esc(groupKey) + '">' + renderConditionsEditorHtml(grpObj.conditions, groupKey) + '</div>' +
      subHtml +
      '<button type="button" class="hfb-btn w-full" style="margin-top:6px;" data-add-sg="' + esc(groupKey) + '">+ Add Condition Sub-Group (AND / OR)</button>';
  }

  function bindConditionGroupEditorEvents(containerEl, grpObj, refreshFn) {
    if (!containerEl || !grpObj) return;
    grpObj.conditions = grpObj.conditions || [];
    grpObj.groups = grpObj.groups || [];
    var mainBox = containerEl.querySelector('[data-main-conds]');
    if (mainBox) {
      bindConditionEditorEvents(mainBox, grpObj.conditions, refreshFn);
    }
    var addSgBtn = containerEl.querySelector('[data-add-sg]');
    if (addSgBtn) {
      addSgBtn.onclick = function() {
        grpObj.groups.push({ operator: (grpObj.operator === 'any' ? 'all' : 'any'), conditions: [{ id: genId('c'), type: 'switch', config: { deviceIds: defaultDeviceIdsForCap('Switch'), state: 'on', matchMode: 'any' } }] });
        setDirty(true);
        refreshFn();
        renderCanvas();
      };
    }
    containerEl.querySelectorAll('[data-sg-op]').forEach(function(sel) {
      sel.onchange = function() {
        var gi = Number(sel.getAttribute('data-sg-op'));
        if (grpObj.groups[gi]) grpObj.groups[gi].operator = sel.value;
        setDirty(true);
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-sg-neg]').forEach(function(cb) {
      cb.onchange = function() {
        var gi = Number(cb.getAttribute('data-sg-neg'));
        if (grpObj.groups[gi]) grpObj.groups[gi].negate = cb.checked;
        setDirty(true);
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-del-sg]').forEach(function(btn) {
      btn.onclick = function() {
        var gi = Number(btn.getAttribute('data-del-sg'));
        grpObj.groups.splice(gi, 1);
        setDirty(true);
        refreshFn();
        renderCanvas();
      };
    });
    containerEl.querySelectorAll('[data-sg-conds]').forEach(function(sgBox) {
      var gi = Number(sgBox.getAttribute('data-sg-conds'));
      if (grpObj.groups[gi]) {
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
        var defCfg = { deviceIds: defaultDeviceIdsForCap(null), state: defStateMap[nt] || 'off', matchMode: 'all' };
        if (nt === 'motion') defCfg = { deviceIds: defaultDeviceIdsForCap('MotionSensor'), state: 'inactive', matchMode: 'all' };
        else if (nt === 'button') defCfg = { deviceIds: defaultDeviceIdsForCap('PushableButton'), event: 'pushed', buttonNumber: 0 };
        else if (nt === 'deviceActivity') defCfg = { deviceIds: defaultDeviceIdsForCap(null), operator: 'inactiveFor', hours: 24, minutes: 0, matchMode: 'any' };
        else if (nt === 'timeBetween') defCfg = { startType: 'clock', startTime: '07:00', endType: 'clock', endTime: '22:00' };
        else if (nt === 'daysOfWeek') defCfg = { days: [1,2,3,4,5] };
        else if (NUMERIC_TYPES_LIST.indexOf(nt) !== -1) defCfg = { deviceIds: defaultDeviceIdsForCap(null), operator: 'lte', value: 50 };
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
        condArray[idx] = { id: condArray[idx].id || genId('c'), type: nt, config: defCfg };
        setDirty(true);
        refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-cfield]').forEach(function(inp) {
      inp.addEventListener('change', function() {
        var idx = Number(inp.getAttribute('data-cidx'));
        var f = inp.getAttribute('data-cfield');
        var cfg = condArray[idx].config = condArray[idx].config || {};
        cfg[f] = (inp.type === 'number' || f === 'compareDeviceId') ? Number(inp.value) : inp.value;
        setDirty(true);
        if (f === 'startType' || f === 'endType' || f === 'operator' || f === 'scope' || f === 'compareSource' || f === 'compareScope') refreshFn();
        renderCanvas();
      });
    });
    containerEl.querySelectorAll('[data-dev-picker^="cond_dev_"]').forEach(function(box) {
      var idx = Number(box.getAttribute('data-dev-picker').replace('cond_dev_', ''));
      box.addEventListener('change', function() {
        var ids = [];
        box.querySelectorAll('input[type="checkbox"]:checked').forEach(function(cb) { ids.push(Number(cb.value)); });
        condArray[idx].config = condArray[idx].config || {};
        condArray[idx].config.deviceIds = ids;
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
