library(
    name: "HubFlowBuilderCanvasInspector",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Flow Canvas Inspector, Diff Viewer, and Live Status Poller for Hub Flow Builder."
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
      disBtn.disabled = isReq || !nodeObj;
      var curDis = Boolean(nodeObj && nodeObj.disabled);
      if (disIco) disIco.className = 'fa-regular ' + (curDis ? 'fa-circle-check' : 'fa-ban');
      if (disLbl) disLbl.textContent = curDis ? 'Enable' : 'Disable';
      disBtn.title = isReq ? 'Use Enable Required Expression Gate checkbox above' : (curDis ? 'Enable this step' : 'Disable this step (keep on canvas without running)');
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
      delBtn.disabled = isReq;
      delBtn.title = isReq ? 'Required Expression Gate is built into every Flow' : 'Delete step';
      delBtn.onclick = isReq ? null : function() { deleteNodeById(nodeId); };
    }
    syncStepActionsPadding();
  }

  function openInspector(nodeId) {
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
      bodyEl.innerHTML =
        '<div class="hfb-field"><label>Re-Trigger Concurrency Mode</label>' +
          '<select id="insRetrig" class="hfb-input">' +
            '<option value="ignore"' + (state.doc.retriggerMode === 'ignore' ? ' selected' : '') + '>Ignore Re-Triggers While Waiting</option>' +
            '<option value="parallel"' + (state.doc.retriggerMode === 'parallel' ? ' selected' : '') + '>Parallel Execution</option>' +
            '<option value="restart"' + (state.doc.retriggerMode !== 'ignore' && state.doc.retriggerMode !== 'parallel' ? ' selected' : '') + '>Restart (Cancel pending waits &amp; restart)</option>' +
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
      syncStepActionsFooter('__req__', null);
      return;
    }

    var node = (state.doc.nodes || []).find(function(n) { return n.id === nodeId; });
    if (!node) { drawer.style.display = 'none'; return; }
    node.config = node.config || {};
    var cfg = node.config;
    titleEl.innerHTML = '<i class="' + kindIconClass(node.kind) + '"></i> <span>Edit ' + esc(kindLabel(node.kind)) + '</span>';

    var specificHtml = '';
    if (node.kind === 'trigger') {
      var trigTypes = sortByAlphaLabel(Object.keys(TRIGGER_TYPE_LABELS), triggerTypeLabel);
      var sortedHsmStTrig = sortByAlphaLabel(HSM_STATUS_OPTIONS, stateValueLabel);
      var sortedHsmAlTrig = sortByAlphaLabel(HSM_ALERT_OPTIONS, stateValueLabel);
      specificHtml += '<div class="hfb-field"><label>Trigger Type</label><select id="insType" class="hfb-input">' +
        trigTypes.map(function(t) { return '<option value="' + t + '"' + (node.type === t ? ' selected' : '') + '>' + esc(triggerTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (node.type === 'timeOfDay') {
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
          specificHtml += '<div class="hfb-field"><label>Time of Day (HH:mm)</label><input id="insTime" type="text" class="hfb-input" value="' + esc(cfg.time || '08:00') + '"></div>';
        }
      } else if (node.type === 'periodic') {
        var isCron = Boolean(cfg.cronExpression);
        specificHtml += '<div class="hfb-field"><label>Schedule Mode</label><select id="insPeriodicMode" class="hfb-input">' +
          '<option value="interval"' + (!isCron ? ' selected' : '') + '>Every N Interval</option>' +
          '<option value="cron"' + (isCron ? ' selected' : '') + '>Custom Quartz Cron Expression</option>' +
        '</select></div>';
        if (isCron) {
          specificHtml += '<div class="hfb-field"><label>Quartz Cron Expression</label><input id="insCronExpr" type="text" class="hfb-input" placeholder="0 */15 * * * ?" value="' + esc(cfg.cronExpression || '0 */15 * * * ?') + '"></div>';
        } else {
          specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
            '<div class="hfb-field"><label>Every</label><input id="insEveryVal" type="number" min="1" class="hfb-input" value="' + (cfg.everyValue || 5) + '"></div>' +
            '<div class="hfb-field"><label>Unit</label><select id="insEveryUnit" class="hfb-input">' +
              [['days','Days'],['hours','Hours'],['minutes','Minutes'],['seconds','Seconds']].map(function(u) { return '<option value="' + u[0] + '"' + ((cfg.everyUnit || 'minutes') === u[0] ? ' selected' : '') + '>' + u[1] + '</option>'; }).join('') +
            '</select></div>' +
          '</div>';
        }
      } else if (node.type === 'sunriseSunset') {
        specificHtml += '<div class="hfb-field"><label>Solar Anchor</label><select id="insAnchor" class="hfb-input"><option value="sunrise"' + (cfg.anchor === 'sunrise' ? ' selected' : '') + '>Sunrise</option><option value="sunset"' + (cfg.anchor !== 'sunrise' ? ' selected' : '') + '>Sunset</option></select></div>' +
          '<div class="hfb-field"><label>Offset Minutes (- before / + after)</label><input id="insOffset" type="number" class="hfb-input" value="' + (cfg.offsetMinutes || 0) + '"></div>';
      } else if (node.type === 'systemStart') {
        specificHtml += '<div class="hfb-field"><div style="font-size:12.5px;color:var(--hfb-muted);">Fires automatically when the Hubitat hub restarts / boots up.</div></div>';
      } else if (node.type === 'systemMode') {
        var tModes = (cfg.modeIds || []).map(String);
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Target System Modes</label><div class="hfb-dev-box" id="insTrigModes">' +
          sortedModes.map(function(m) {
            var ck = tModes.indexOf(String(m.id)) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + m.id + '"' + ck + '> <span>' + esc(m.name) + '</span></label>';
          }).join('') + '</div></div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insModeNegate"' + (cfg.negate ? ' checked' : '') + '> Trigger when mode becomes NOT in selected modes</label></div>';
      } else if (node.type === 'hsmStatus') {
        var tHsm = Array.isArray(cfg.statuses) ? cfg.statuses.map(String) : (cfg.status ? [String(cfg.status)] : []);
        specificHtml += '<div class="hfb-field"><label>Target HSM Statuses</label><div class="hfb-dev-box" id="insTrigHsmStatus">' +
          sortedHsmStTrig.map(function(st) {
            var ck = tHsm.indexOf(st) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(st) + '"' + ck + '> <span>' + esc(stateValueLabel(st)) + '</span></label>';
          }).join('') + '</div></div>';
      } else if (node.type === 'hsmAlert') {
        var tAlerts = Array.isArray(cfg.alerts) ? cfg.alerts.map(String) : (cfg.alert ? [String(cfg.alert)] : ['any']);
        specificHtml += '<div class="hfb-field"><label>Target HSM Alerts</label><div class="hfb-dev-box" id="insTrigHsmAlert">' +
          sortedHsmAlTrig.map(function(al) {
            var ck = tAlerts.indexOf(al) !== -1 ? ' checked' : '';
            return '<label class="hfb-dev-row"><input type="checkbox" value="' + esc(al) + '"' + ck + '> <span>' + esc(stateValueLabel(al)) + '</span></label>';
          }).join('') + '</div></div>';
      } else if (node.type === 'variable') {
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
            specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><div class="hfb-field"><label>Scope</label><select id="insCmpScope" class="hfb-input">' +
              '<option value="global"' + (curCmpSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
              '<option value="local"' + (curCmpSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
            '</select></div><div class="hfb-field"><label>Variable</label><select id="insCmpVar" class="hfb-input">' +
              '<option value="">-- Select --</option>' +
              cmpVarsPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.compareVarName === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
            '</select></div></div>';
          } else if (curCmpSrc === 'device') {
            specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><div class="hfb-field"><label>Device</label><select id="insCmpDev" class="hfb-input">' +
              sortedAllDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.compareDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select></div><div class="hfb-field"><label>Attribute</label><select id="insCmpAttr" class="hfb-input">' +
              COMMON_DEVICE_ATTRS.map(function(a) { return '<option value="' + a + '"' + ((cfg.compareAttribute || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div></div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Target Value</label><input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : '') + '"></div>';
          }
          specificHtml += '<div class="hfb-field"><label>Stays That Way Duration (Seconds, 0 = Immediate)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>';
        }
      } else {
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], null) + '</div>';
        if (NUMERIC_TYPES_LIST.indexOf(node.type) !== -1) {
          specificHtml += '<div class="hfb-field"><label>Comparison Operator &amp; Threshold</label><div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><select id="insOp" class="hfb-input">' +
            OP_SELECT_OPTIONS.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.operator || 'lte') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select><input id="insVal" type="number" step="any" class="hfb-input" value="' + (cfg.value !== undefined ? cfg.value : 50) + '"' + (cfg.operator === 'changes' ? ' disabled' : '') + '></div></div>';
          if (node.type === 'level') {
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
          var rawTOpts = trigStatesMap[node.type];
          var curEvt = cfg.event || (rawTOpts ? rawTOpts[0] : 'active');
          var tOpts = rawTOpts ? sortByAlphaLabel(rawTOpts, stateValueLabel) : null;
          if (tOpts) {
            specificHtml += '<div class="hfb-field"><label>Trigger Event</label><select id="insEvt" class="hfb-input">' +
              tOpts.map(function(ev) { return '<option value="' + ev + '"' + (curEvt === ev ? ' selected' : '') + '>' + esc(stateValueLabel(ev)) + '</option>'; }).join('') +
            '</select></div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Trigger Event Value</label><input id="insEvt" type="text" class="hfb-input" value="' + esc(curEvt) + '"></div>';
          }
          if (node.type === 'switch') {
            specificHtml += '<div class="hfb-field"><label>Event Source Filter</label><select id="insEvtType" class="hfb-input">' +
              [['any','Any (Physical or Digital)'],['digital','Digital Only'],['physical','Physical Only']].map(function(p) {
                return '<option value="' + p[0] + '"' + ((cfg.eventType || 'any') === p[0] ? ' selected' : '') + '>' + p[1] + '</option>';
              }).join('') +
            '</select></div>';
          }
          if (node.type === 'lock') {
            var codeCsv = cfg.anyLockCode ? 'any' : (Array.isArray(cfg.lockCodes) ? cfg.lockCodes.join(', ') : '');
            specificHtml += '<div class="hfb-field"><label>Lock Code Filter (Optional: "any", slot #, or code name)</label><input id="insLockCodes" type="text" class="hfb-input" placeholder="Leave blank for any unlock" value="' + esc(codeCsv) + '"></div>';
          }
          if (node.type === 'button') {
            specificHtml += '<div class="hfb-field"><label>Button Number (0 = Any Button)</label><input id="insBtnNum" type="number" min="0" class="hfb-input" value="' + (cfg.buttonNumber || 0) + '"></div>';
          } else {
            specificHtml += '<div class="hfb-field"><label>Stays That Way Duration (Seconds, 0 = Immediate)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>';
          }
        }
      }
    } else if (node.kind === 'wait') {
      var waitTypes = sortByAlphaLabel(['waitForConditions','waitUntilTime','delay'], waitTypeLabel);
      specificHtml += '<div class="hfb-field"><label>Wait Mode</label><select id="insType" class="hfb-input">' +
        waitTypes.map(function(t) { return '<option value="' + t + '"' + (node.type === t ? ' selected' : '') + '>' + esc(waitTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (node.type === 'waitForConditions') {
        cfg.conditions = cfg.conditions || [];
        specificHtml += '<div class="hfb-field"><label>Match Operator</label><select id="insWaitOp" class="hfb-input"><option value="all"' + (cfg.operator !== 'any' ? ' selected' : '') + '>All Conditions True (AND)</option><option value="any"' + (cfg.operator === 'any' ? ' selected' : '') + '>Any Condition True (OR)</option></select></div>' +
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
            '<div class="hfb-field"><label>Stays That Way (Sec)</label><input id="insStays" type="number" min="0" class="hfb-input" value="' + (cfg.staysSeconds || 0) + '"></div>' +
            '<div class="hfb-field"><label>Timeout (Sec, 0 = None)</label><input id="insTimeout" type="number" min="0" class="hfb-input" value="' + (cfg.timeoutSeconds || 0) + '"></div>' +
          '</div>' +
          '<div class="hfb-field hfb-field-grow"><label>Conditions</label><div id="insWaitConds">' + renderConditionGroupEditorHtml(cfg, 'wait') + '</div></div>';
      } else if (node.type === 'waitUntilTime') {
        var curWRef = (cfg.timeType === 'variable' || cfg.timeVariable) ? 'variable' : (cfg.timeType || 'clock');
        var wHubVars = getSortedHubVars();
        specificHtml += '<div class="hfb-field"><label>Time Reference</label><select id="insTimeType" class="hfb-input">' +
          ['clock','variable','sunrise','sunset'].map(function(o) { return '<option value="' + o + '"' + (curWRef === o ? ' selected' : '') + '>' + esc(timeRefLabel(o)) + '</option>'; }).join('') +
        '</select></div>';
        if (curWRef === 'variable') {
          specificHtml += '<div class="hfb-field"><label>DateTime Global Variable</label><select id="insTimeVar" class="hfb-input">' +
            '<option value="">-- Select Global Variable --</option>' +
            wHubVars.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.timeVariable === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.rawType + ')') + '</option>'; }).join('') +
          '</select></div>';
        } else if (curWRef === 'clock') {
          specificHtml += '<div class="hfb-field"><label>Clock Time (HH:mm)</label><input id="insTime" type="text" class="hfb-input" value="' + esc(cfg.time || '23:00') + '"></div>';
        } else {
          specificHtml += '<div class="hfb-field"><label>Solar Offset Minutes (- before / + after)</label><input id="insOffset" type="number" class="hfb-input" value="' + (cfg.offsetMinutes || 0) + '"></div>';
        }
      } else {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Minutes</label><input id="insMin" type="number" min="0" class="hfb-input" value="' + (cfg.minutes || 0) + '"></div>' +
          '<div class="hfb-field"><label>Seconds</label><input id="insSec" type="number" min="0" class="hfb-input" value="' + (cfg.seconds || 0) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Or Delay Seconds From Number Variable</label>' + renderNumberVarRefSelectHtml('insSecVar', cfg.secondsVar) + '</div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Random Jitter (±Sec, Optional)</label><input id="insJitterSec" type="number" min="0" class="hfb-input" value="' + (cfg.randomJitterSeconds || '') + '"></div>' +
          '<div class="hfb-field" style="display:flex;align-items:flex-end;padding-bottom:6px;"><label><input type="checkbox" id="insRandomUpTo"' + (cfg.randomUpTo ? ' checked' : '') + '> Random 1s..Delay</label></div>' +
        '</div>';
      }
    } else if (node.kind === 'decision') {
      cfg.branches = cfg.branches || [{ port: 'b0', label: 'IF', operator: 'all', conditions: [] }];
      specificHtml += cfg.branches.map(function(b, bIdx) {
        var bTitle = b.label || (bIdx === 0 ? 'IF' : ('ELSE-IF #' + bIdx));
        return '<div class="hfb-cond-card"><div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">' +
          '<span class="font-bold">' + esc(bTitle) + ' Branch</span>' +
          '<select class="hfb-input" style="width:auto;" data-dec-op="' + bIdx + '">' +
            '<option value="all"' + (b.operator !== 'any' ? ' selected' : '') + '>All True (AND)</option>' +
            '<option value="any"' + (b.operator === 'any' ? ' selected' : '') + '>Any True (OR)</option>' +
          '</select></div>' +
          '<div id="insDecBranch_' + bIdx + '">' + renderConditionGroupEditorHtml(b, 'dec_' + bIdx) + '</div></div>';
      }).join('') + '<button id="addElseIfBtn" class="hfb-btn w-full">+ Add ELSE-IF Branch</button>';
    } else if (node.kind === 'action') {
      var actTypes = sortByAlphaLabel(Object.keys(ACTION_TYPE_LABELS), actionTypeLabel);
      specificHtml += '<div class="hfb-field"><label>Action Type</label><select id="insType" class="hfb-input">' +
        actTypes.map(function(t) { return '<option value="' + t + '"' + (node.type === t ? ' selected' : '') + '>' + esc(actionTypeLabel(t)) + '</option>'; }).join('') +
      '</select></div>';
      if (['appendToFile','cancelPendingWaits','pingHost','setMode','setHsm','runFlow','repeatAction','setVariable','httpRequest','logMessage'].indexOf(node.type) === -1) {
        specificHtml += '<div class="hfb-field hfb-field-grow"><label>Target Devices</label>' + renderDevicePickerHtml('node_devs', cfg.deviceIds || [], null) + '</div>';
      }
''' + "\n" + '''
      if (node.type === 'setMode') {
        specificHtml += '<div class="hfb-field"><label>System Mode</label><select id="insActMode" class="hfb-input">' +
          sortedModes.map(function(m) { return '<option value="' + m.id + '"' + (String(cfg.modeId || '') === String(m.id) ? ' selected' : '') + '>' + esc(m.name) + '</option>'; }).join('') +
        '</select></div>';
      } else if (node.type === 'setHsm') {
        var sortedHsmOps = sortByAlphaLabel(HSM_OPERATION_OPTIONS, stateValueLabel);
        specificHtml += '<div class="hfb-field"><label>HSM Arm / Alert Command</label><select id="insHsmOp" class="hfb-input">' +
          sortedHsmOps.map(function(op) { return '<option value="' + op + '"' + ((cfg.operation || 'armAway') === op ? ' selected' : '') + '>' + esc(stateValueLabel(op)) + '</option>'; }).join('') +
        '</select></div>';
      } else if (node.type === 'setVariable') {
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
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Variable Scope</label><select id="insVarScope" class="hfb-input">' +
            '<option value="global"' + (svSc === 'global' ? ' selected' : '') + '>Global Variable</option>' +
            '<option value="local"' + (svSc !== 'global' ? ' selected' : '') + '>Local Variable</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Target Variable</label><select id="insVarName" class="hfb-input">' +
            '<option value="">-- Select Variable --</option>' +
            svPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.varName === v.name ? ' selected' : '') + '>' + esc(v.name + ' (' + v.type + ')') + '</option>'; }).join('') +
          '</select></div></div>' +
          '<div style="margin-bottom:8px;"><button type="button" id="insOpenVarsModalBtn" class="hfb-btn w-full" style="font-size:12px;padding:5px 10px;"><i class="fa-regular fa-brackets-curly"></i> Manage Flow Local &amp; Global Variables...</button></div>' +
          '<div class="hfb-field"><label>Operation</label><select id="insVarOp" class="hfb-input">' +
            svOpsList.map(function(p) { return '<option value="' + p[0] + '"' + (svOp === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
          '</select></div>';
        if (svOp === 'fromVariable') {
          var srcSc = (cfg.sourceScope || 'local') === 'global' ? 'global' : 'local';
          var srcPool = srcSc === 'global' ? getSortedHubVars() : getDocLocalVars();
          specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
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
          specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
            '<div class="hfb-field"><label>Source Device</label><select id="insSrcDev" class="hfb-input">' +
              sDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.sourceDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
            '</select></div>' +
            '<div class="hfb-field"><label>Attribute</label><select id="insSrcAttr" class="hfb-input">' +
              COMMON_DEVICE_ATTRS.map(function(a) { return '<option value="' + a + '"' + ((cfg.sourceAttribute || 'switch') === a ? ' selected' : '') + '>' + esc(a) + '</option>'; }).join('') +
            '</select></div></div>';
        } else if (svOp !== 'toggle') {
          specificHtml += '<div class="hfb-field"><label>' + (svOp === 'add' || svOp === 'subtract' ? 'Amount (Number)' : 'Value (Supports %device%, %value%, %varName%)') + '</label>' +
            '<input id="insValTxt" type="text" class="hfb-input" value="' + esc(cfg.value !== undefined ? cfg.value : (svOp === 'add' || svOp === 'subtract' ? '1' : '')) + '"></div>';
        }
      } else if (node.type === 'runFlow') {
        var rSys = cfg.targetType || 'flow';
        var rOpCur = cfg.operation || 'run';
        var rTargetNoun = (rSys === 'ruleMachine') ? 'Rule' : 'Flow';
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">' +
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
      } else if (node.type === 'cancelPendingWaits') {
        var otherWaitRules = sortByAlphaLabel((state.flows || []).filter(function(r) { return Number(r.id) !== Number(state.activeFlowId); }), function(r) { return r.name; });
        var allRuleOpts = '<option value="">This Flow (Self)</option>' +
          otherWaitRules.map(function(r) {
            return '<option value="' + r.id + '"' + (Number(cfg.targetFlowId) === Number(r.id) ? ' selected' : '') + '>' + esc(r.name) + '</option>';
          }).join('');
        specificHtml += '<div class="hfb-field"><label>Target Flow</label><select id="insTargetFlow" class="hfb-input">' + allRuleOpts + '</select></div>';
      } else if (node.type === 'setLevel') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Dimmer Level (0..100%)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : 100) + '"></div>' +
          '<div class="hfb-field"><label>Fade Duration Seconds (Optional)</label><input id="insDur" type="number" min="0" step="0.5" class="hfb-input" value="' + (cfg.duration !== undefined ? cfg.duration : '') + '"></div></div>' +
          '<div class="hfb-field"><label>Or Level From Number Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div>';
      } else if (node.type === 'adjustLevel') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Brightness Delta (-100..+100%)</label><input id="insDelta" type="number" min="-100" max="100" class="hfb-input" value="' + (cfg.delta !== undefined ? cfg.delta : 10) + '"></div>' +
          '<div class="hfb-field"><label>Fade Duration Seconds (Optional)</label><input id="insDur" type="number" min="0" step="0.5" class="hfb-input" value="' + (cfg.duration !== undefined ? cfg.duration : '') + '"></div></div>' +
          '<div class="hfb-field"><label>Or Delta From Number Variable</label>' + renderNumberVarRefSelectHtml('insDeltaVar', cfg.deltaVar) + '</div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insWrapLvl"' + (cfg.wrap ? ' checked' : '') + '> Wrap around 0% / 100%</label></div>';
      } else if (node.type === 'startLevelChange') {
        specificHtml += '<div class="hfb-field"><label>Dimmer Change Direction</label><select id="insLevelDir" class="hfb-input">' +
          '<option value="down"' + (cfg.direction === 'down' ? ' selected' : '') + '>Down (Lower Brightness)</option>' +
          '<option value="up"' + (cfg.direction !== 'down' ? ' selected' : '') + '>Up (Raise Brightness)</option>' +
        '</select></div>';
      } else if (node.type === 'controlGarageDoor' || node.type === 'controlValve') {
        specificHtml += '<div class="hfb-field"><label>Command</label><select id="insDevCmd" class="hfb-input">' +
          '<option value="close"' + (cfg.command === 'close' ? ' selected' : '') + '>Close</option>' +
          '<option value="open"' + (cfg.command !== 'close' ? ' selected' : '') + '>Open</option>' +
        '</select></div>';
      } else if (node.type === 'controlSiren') {
        var sirenOpts = [['both', 'Both (Siren & Strobe)'], ['off', 'Off'], ['siren', 'Siren Only'], ['strobe', 'Strobe Only']];
        specificHtml += '<div class="hfb-field"><label>Alarm Command</label><select id="insDevCmd" class="hfb-input">' +
          sirenOpts.map(function(p) { return '<option value="' + p[0] + '"' + ((cfg.command || 'both') === p[0] ? ' selected' : '') + '>' + esc(p[1]) + '</option>'; }).join('') +
        '</select></div>';
      } else if (node.type === 'playChime') {
        specificHtml += '<div class="hfb-field"><label>Sound / Tone Number</label><input id="insSoundNum" type="number" min="1" max="99" class="hfb-input" value="' + (cfg.soundNumber || 1) + '"></div>';
      } else if (node.type === 'setShadePosition') {
        specificHtml += '<div class="hfb-field"><label>Shade Position (0..100%)</label><input id="insPos" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.position !== undefined ? cfg.position : 50) + '"></div>' +
          '<div class="hfb-field"><label>Or Position From Number Variable</label>' + renderNumberVarRefSelectHtml('insPosVar', cfg.positionVar) + '</div>';
      } else if (node.type === 'setFanSpeed') {
        var fanSpeeds = sortByAlphaLabel(['auto','cycle','low','medium-low','medium','medium-high','high','on','off'], humanizeCamel);
        specificHtml += '<div class="hfb-field"><label>Fan Speed</label><select id="insFanSpeed" class="hfb-input">' +
          fanSpeeds.map(function(s) { return '<option value="' + s + '"' + ((cfg.speed || 'auto') === s ? ' selected' : '') + '>' + esc(humanizeCamel(s)) + '</option>'; }).join('') +
        '</select></div>';
      } else if (node.type === 'controlThermostat') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Thermostat Mode</label><select id="insThermMode" class="hfb-input">' +
            [''].concat(sortByAlphaLabel(['auto','cool','emergency heat','heat','off'], humanizeCamel)).map(function(m) { return '<option value="' + m + '"' + ((cfg.thermostatMode || '') === m ? ' selected' : '') + '>' + esc(m ? humanizeCamel(m) : '(Unchanged)') + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Fan Mode</label><select id="insThermFan" class="hfb-input">' +
            [''].concat(sortByAlphaLabel(['auto','circulate','on'], humanizeCamel)).map(function(m) { return '<option value="' + m + '"' + ((cfg.fanMode || '') === m ? ' selected' : '') + '>' + esc(m ? humanizeCamel(m) : '(Unchanged)') + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Heat Setpoint</label><input id="insHeatSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.heatingSetpoint !== undefined && cfg.heatingSetpoint !== null ? cfg.heatingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Cool Setpoint</label><input id="insCoolSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.coolingSetpoint !== undefined && cfg.coolingSetpoint !== null ? cfg.coolingSetpoint : '') + '"></div>' +
        '</div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Heat Setpoint Variable</label>' + renderNumberVarRefSelectHtml('insHeatSpVar', cfg.heatingSetpointVar) + '</div>' +
          '<div class="hfb-field"><label>Cool Setpoint Variable</label>' + renderNumberVarRefSelectHtml('insCoolSpVar', cfg.coolingSetpointVar) + '</div>' +
        '</div>' +
        '<div class="hfb-field"><label>EcoMode Setpoint Offset (±°, Optional)</label><input id="insEcoOffset" type="number" step="0.5" class="hfb-input" value="' + (cfg.ecoOffset !== undefined && cfg.ecoOffset !== null ? cfg.ecoOffset : '') + '"></div>';
      } else if (node.type === 'pushButton') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Button Command</label><select id="insBtnAct" class="hfb-input">' +
            sortByAlphaLabel(['push','hold','doubleTap','release'], humanizeCamel).map(function(a) { return '<option value="' + a + '"' + ((cfg.action || 'push') === a ? ' selected' : '') + '>' + esc(humanizeCamel(a)) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Button Number</label><input id="insBtnNum" type="number" min="1" max="99" class="hfb-input" value="' + (cfg.buttonNumber || 1) + '"></div>' +
        '</div>';
      } else if (node.type === 'captureDevices' || node.type === 'restoreDevices') {
        specificHtml += '<div class="hfb-field"><label>Snapshot Slot Name</label><input id="insSlot" type="text" class="hfb-input" value="' + esc(cfg.slot || 'default') + '"></div>';
      } else if (node.type === 'repeatAction') {
        cfg.stopWhen = cfg.stopWhen || { operator: 'all', conditions: [] };
        cfg.stopWhen.conditions = cfg.stopWhen.conditions || [];
        var hasLoopEdge = ((state.doc && state.doc.edges) || []).some(function(e) { return e.from === node.id && e.port === 'loop'; });
        var isLoopMode = Boolean(cfg.useLoopPort || hasLoopEdge);
        if (!isLoopMode) {
          cfg.action = cfg.action || { type: 'toggle', config: { deviceIds: defaultDeviceIdsForCap('Switch') } };
          cfg.action.config = cfg.action.config || {};
        }
        var innerTypes = sortByAlphaLabel(['adjustColorTemperature','adjustLevel','turnOn','turnOff','toggle','setCircadianCT','setLevel','sendNotification','speak'], actionTypeLabel);
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr 1fr 1fr;gap:6px;">' +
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
          ? '<div class="hfb-field"><div style="font-size:12px;color:var(--hfb-muted);">Connect repeated steps to this node&rsquo;s <strong>LOOP</strong> output port on the canvas; steps on <strong>Next</strong> run after the repeat completes.</div></div>'
          : ('<div class="hfb-cond-card"><div class="font-bold">Repeated Action</div>' +
              '<select id="insRepActType" class="hfb-input">' +
                innerTypes.map(function(it) { return '<option value="' + it + '"' + (((cfg.action && cfg.action.type) || 'toggle') === it ? ' selected' : '') + '>' + esc(actionTypeLabel(it)) + '</option>'; }).join('') +
              '</select>' +
              renderDevicePickerHtml('rep_inner_devs', (cfg.action && cfg.action.config && cfg.action.config.deviceIds) || [], null) +
              ((cfg.action && (cfg.action.type === 'sendNotification' || cfg.action.type === 'speak'))
                ? '<input id="insRepMsg" type="text" class="hfb-input" placeholder="Message..." value="' + esc((cfg.action.config && cfg.action.config.message) || '') + '">'
                : ((cfg.action && cfg.action.type === 'setLevel') ? '<input id="insRepLvl" type="number" min="0" max="100" class="hfb-input" placeholder="Level %" value="' + ((cfg.action.config && cfg.action.config.level !== undefined) ? cfg.action.config.level : 100) + '">' : '')) +
            '</div>')) +
        '<div class="hfb-field"><label>Stop Repeat When Conditions True</label><div id="insRepStopConds">' + renderConditionGroupEditorHtml(cfg.stopWhen, 'rep_stop') + '</div></div>';
''' + "\n" + '''
      } else if (node.type === 'setVolume') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Mute Option</label><select id="insMuteOp" class="hfb-input">' +
            '<option value=""' + (!cfg.mute ? ' selected' : '') + '>Set Volume Only</option>' +
            '<option value="mute"' + (cfg.mute === 'mute' ? ' selected' : '') + '>Mute Speaker</option>' +
            '<option value="unmute"' + (cfg.mute === 'unmute' ? ' selected' : '') + '>Unmute &amp; Set Volume</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Speaker Volume (0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined ? cfg.volume : 50) + '"></div></div>' +
          '<div class="hfb-field"><label>Or Volume From Number Variable</label>' + renderNumberVarRefSelectHtml('insVolVar', cfg.volumeVar) + '</div>';
      } else if (node.type === 'setColor') {
        var curColMode = cfg.mode || 'custom';
        specificHtml += '<div class="hfb-field"><label>Color Mode</label><select id="insColorMode" class="hfb-input">' +
          '<option value="custom"' + (curColMode === 'custom' ? ' selected' : '') + '>Custom Hue &amp; Saturation</option>' +
          '<option value="random"' + (curColMode === 'random' ? ' selected' : '') + '>Random Color</option>' +
          '<option value="stepHue"' + (curColMode === 'stepHue' || curColMode === 'stephue' ? ' selected' : '') + '>Step Hue (±Delta)</option>' +
          '<option value="toggle"' + (curColMode === 'toggle' ? ' selected' : '') + '>Toggle Color (Off if already matching)</option>' +
        '</select></div>' +
        ((curColMode === 'stepHue' || curColMode === 'stephue')
          ? ('<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;"><div class="hfb-field"><label>Hue Delta (-100..+100)</label><input id="insDeltaHue" type="number" min="-100" max="100" class="hfb-input" value="' + (cfg.deltaHue !== undefined ? cfg.deltaHue : 5) + '"></div><div class="hfb-field"><label>Saturation (0-100)</label><input id="insSat" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.saturation !== undefined ? cfg.saturation : 100) + '"></div></div>')
          : ('<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
              '<div class="hfb-field"><label>Hue (0-100)</label><input id="insHue" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.hue !== undefined ? cfg.hue : 11) + '"' + (curColMode === 'random' ? ' disabled' : '') + '></div>' +
              '<div class="hfb-field"><label>Saturation (0-100)</label><input id="insSat" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.saturation !== undefined ? cfg.saturation : 100) + '"' + (curColMode === 'random' ? ' disabled' : '') + '></div>' +
              '<div class="hfb-field"><label>Level (0-100)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : 40) + '"></div></div>' +
              '<div class="hfb-field"><label>Or Level From Number Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div>'));
      } else if (node.type === 'setColorTemperature') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Color Temperature (Kelvin)</label><input id="insCt" type="number" class="hfb-input" value="' + (cfg.colorTemperature || 2700) + '"></div>' +
          '<div class="hfb-field"><label>Dimmer Level (Optional)</label><input id="insLevel" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.level !== undefined ? cfg.level : '') + '"></div></div>' +
          '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>CT From Variable</label>' + renderNumberVarRefSelectHtml('insCtVar', cfg.ctVar) + '</div>' +
          '<div class="hfb-field"><label>Level From Variable</label>' + renderNumberVarRefSelectHtml('insLvlVar', cfg.levelVar) + '</div></div>';
      } else if (node.type === 'adjustColorTemperature') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>CT Delta (±Kelvin)</label><input id="insDelta" type="number" min="-5000" max="5000" step="50" class="hfb-input" value="' + (cfg.delta !== undefined ? cfg.delta : 200) + '"></div>' +
          '<div class="hfb-field"><label>Min CT (K)</label><input id="insMinCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.minCT || 1800) + '"></div>' +
          '<div class="hfb-field"><label>Max CT (K)</label><input id="insMaxCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.maxCT || 6500) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Or Delta From Number Variable</label>' + renderNumberVarRefSelectHtml('insDeltaVar', cfg.deltaVar) + '</div>';
      } else if (node.type === 'setCircadianCT') {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Night / Warm CT (K)</label><input id="insMinCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.minCT || 2700) + '"></div>' +
          '<div class="hfb-field"><label>Solar Noon / Cool CT (K)</label><input id="insMaxCt" type="number" min="1500" max="9000" class="hfb-input" value="' + (cfg.maxCT || 5500) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insCircBri"' + (cfg.adjustBrightness ? ' checked' : '') + '> Also scale dimmer brightness along solar curve</label></div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Min Brightness (%)</label><input id="insMinLvl" type="number" min="1" max="100" class="hfb-input" value="' + (cfg.minLevel !== undefined ? cfg.minLevel : 30) + '"></div>' +
          '<div class="hfb-field"><label>Max Brightness (%)</label><input id="insMaxLvl" type="number" min="1" max="100" class="hfb-input" value="' + (cfg.maxLevel !== undefined ? cfg.maxLevel : 100) + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insCircOnlyOn"' + (cfg.onlyWhenOn !== false ? ' checked' : '') + '> Only update lights currently turned On</label></div>';
      } else if (node.type === 'pingHost') {
        var pingSc = (cfg.resultScope || 'local') === 'global' ? 'global' : 'local';
        var pingPool = pingSc === 'global' ? getSortedHubVars() : getDocLocalVars();
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 90px;gap:8px;">' +
          '<div class="hfb-field"><label>Host or IP Address</label><input id="insPingHost" type="text" class="hfb-input" placeholder="e.g. 192.168.1.1" value="' + esc(cfg.host || '') + '"></div>' +
          '<div class="hfb-field"><label>Count (1..5)</label><input id="insPingCnt" type="number" min="1" max="5" class="hfb-input" value="' + (cfg.count || 3) + '"></div>' +
        '</div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Store Metric</label><select id="insPingField" class="hfb-input">' +
            '<option value="packetLoss"' + (cfg.resultField !== 'rttAvg' ? ' selected' : '') + '>Packet Loss %</option>' +
            '<option value="rttAvg"' + (cfg.resultField === 'rttAvg' ? ' selected' : '') + '>Avg RTT (ms)</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Scope</label><select id="insPingScope" class="hfb-input">' +
            '<option value="global"' + (pingSc === 'global' ? ' selected' : '') + '>Global Var</option>' +
            '<option value="local"' + (pingSc !== 'global' ? ' selected' : '') + '>Local Var</option>' +
          '</select></div>' +
          '<div class="hfb-field"><label>Variable (Opt)</label><select id="insPingVar" class="hfb-input"><option value="">(None)</option>' +
            pingPool.map(function(v) { return '<option value="' + esc(v.name) + '"' + (cfg.resultVar === v.name ? ' selected' : '') + '>' + esc(v.name) + '</option>'; }).join('') +
          '</select></div>' +
        '</div>';
      } else if (node.type === 'setLightEffect') {
        specificHtml += '<div class="hfb-field"><label>Light Effect ID</label><input id="insEffectId" type="number" min="1" max="999" class="hfb-input" value="' + (cfg.effectId || 1) + '"></div>';
      } else if (node.type === 'controlPlayer') {
        var pCmds = sortByAlphaLabel(['mute','nextTrack','pause','play','playTrack','previousTrack','setVolume','stop','toggleMuteUnmute','togglePlayPause','unmute','volumeDown','volumeUp'], humanizeCamel);
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Media Command</label><select id="insDevCmd" class="hfb-input">' +
            pCmds.map(function(c) { return '<option value="' + c + '"' + ((cfg.command || 'play') === c ? ' selected' : '') + '>' + esc(humanizeCamel(c)) + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>Volume (Optional 0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined && cfg.volume !== null ? cfg.volume : '') + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Track URI / URL (For Play Track)</label><input id="insTrackUri" type="text" class="hfb-input" value="' + esc(cfg.trackUri || '') + '"></div>';
      } else if (node.type === 'sendNotification' || node.type === 'speak') {
        specificHtml += '<div class="hfb-field"><label>Message <span style="font-weight:400;color:var(--hfb-muted);font-size:11px;">(Supports %device%, %value%, %date%, %time%, %varName%)</span></label><textarea id="insMsg" rows="3" class="hfb-input">' + esc(cfg.message || '') + '</textarea></div>' +
          '<div class="hfb-field"><label><input type="checkbox" id="insRandomPick"' + (cfg.randomPick ? ' checked' : '') + '> Pick random message separated by &ldquo;;&rdquo;</label></div>';
        if (node.type === 'speak') {
          specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;"><div class="hfb-field"><label>Speaker Volume (0..100%)</label><input id="insVol" type="number" min="0" max="100" class="hfb-input" value="' + (cfg.volume !== undefined && cfg.volume !== null ? cfg.volume : '') + '"></div>' +
            '<div class="hfb-field"><label>Or Volume Variable</label>' + renderNumberVarRefSelectHtml('insVolVar', cfg.volumeVar) + '</div></div>';
        }
      } else if (node.type === 'customCommand') {
        var curParamsCsv = Array.isArray(cfg.parameters) ? cfg.parameters.map(function(p) { return (p && typeof p === 'object') ? String(p.value !== undefined ? p.value : '') : String(p !== undefined ? p : ''); }).join(', ') : '';
        specificHtml += '<div class="hfb-field"><label>Device Command Name</label><input id="insDevCmd" type="text" class="hfb-input" placeholder="e.g. refresh, configure, setEffect" value="' + esc(cfg.command || '') + '"></div>' +
          '<div class="hfb-field"><label>Parameters (Optional, comma-separated)</label><input id="insCustomParams" type="text" class="hfb-input" placeholder="Leave blank for no parameters" value="' + esc(curParamsCsv) + '"></div>';
      } else if (node.type === 'httpRequest') {
        specificHtml += '<div style="display:grid;grid-template-columns:120px 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Method</label><select id="insHttpMethod" class="hfb-input">' +
            ['GET','POST','PUT'].map(function(m) { return '<option value="' + m + '"' + (String(cfg.method || 'GET').toUpperCase() === m ? ' selected' : '') + '>' + m + '</option>'; }).join('') +
          '</select></div>' +
          '<div class="hfb-field"><label>URL</label><input id="insHttpUrl" type="text" class="hfb-input" placeholder="http://..." value="' + esc(cfg.url || '') + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label>Body (Optional, for POST / PUT)</label><textarea id="insHttpBody" rows="3" class="hfb-input">' + esc(cfg.body || '') + '</textarea></div>';
      } else if (node.type === 'appendToFile') {
        specificHtml += '<div class="hfb-field"><label>Hubitat Local File Name</label><input id="insFileName" type="text" class="hfb-input" placeholder="e.g. alerts.txt" value="' + esc(cfg.fileName || 'alerts.txt') + '"></div>' +
          '<div class="hfb-field"><label>Line Text <span style="font-weight:400;color:var(--hfb-muted);font-size:11px;">(Supports %date%, %time%, %device%, %value%, %lowBatterySummary%, %inactiveDevicesSummary%)</span></label><textarea id="insMsg" rows="3" class="hfb-input">' + esc(cfg.message || cfg.text || '%date% %time% - %device%: %value%') + '</textarea></div>';
      } else if (node.type === 'mirrorDevices') {
        var mSortedDevs = sortByAlphaLabel(state.devices || [], function(d) { return d.name; });
        specificHtml += '<div class="hfb-field"><label>Source Device</label><select id="insSrcDev" class="hfb-input">' +
          '<option value=""' + (!cfg.sourceDeviceId ? ' selected' : '') + '>Triggering Device (Bidirectional / Event Source)</option>' +
          mSortedDevs.map(function(d) { return '<option value="' + d.id + '"' + (Number(cfg.sourceDeviceId) === Number(d.id) ? ' selected' : '') + '>' + esc(d.name) + '</option>'; }).join('') +
        '</select></div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;font-size:12.5px;">' +
          '<label><input type="checkbox" id="insMirSw"' + (cfg.syncSwitch !== false ? ' checked' : '') + '> Sync Switch On/Off</label>' +
          '<label><input type="checkbox" id="insMirOff"' + (cfg.forwardOff !== false ? ' checked' : '') + '> Forward Off</label>' +
          '<label><input type="checkbox" id="insMirLvl"' + (cfg.syncLevel !== false ? ' checked' : '') + '> Sync Dimmer Level</label>' +
          '<label><input type="checkbox" id="insMirCt"' + (cfg.syncColorTemperature ? ' checked' : '') + '> Sync Color Temp</label>' +
          '<label><input type="checkbox" id="insMirCol"' + (cfg.syncColor ? ' checked' : '') + '> Sync RGB Color</label>' +
          '<label><input type="checkbox" id="insMirLck"' + (cfg.syncLock ? ' checked' : '') + '> Sync Lock State</label>' +
        '</div>';
      } else if (node.type === 'syncThermostatSensors') {
        specificHtml += '<div class="hfb-field"><label>Remote Temperature Sensors (Averaged)</label>' + renderDevicePickerHtml('therm_sensor_devs', cfg.sensorDeviceIds || [], 'TemperatureMeasurement') + '</div>' +
        '<div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">' +
          '<div class="hfb-field"><label>Target Heat°</label><input id="insTargetHeatSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.targetHeatingSetpoint !== undefined && cfg.targetHeatingSetpoint !== null ? cfg.targetHeatingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Target Cool°</label><input id="insTargetCoolSp" type="number" step="0.5" class="hfb-input" value="' + (cfg.targetCoolingSetpoint !== undefined && cfg.targetCoolingSetpoint !== null ? cfg.targetCoolingSetpoint : '') + '"></div>' +
          '<div class="hfb-field"><label>Sensor Offset°</label><input id="insSensorOffset" type="number" step="0.5" class="hfb-input" value="' + (cfg.sensorOffset !== undefined ? cfg.sensorOffset : 0) + '"></div>' +
        '</div>';
      } else if (node.type === 'logMessage') {
        specificHtml += '<div class="hfb-field"><label>Log Level</label><select id="insLogLevel" class="hfb-input">' +
          ['debug', 'error', 'info', 'warn'].map(function(lv) { return '<option value="' + lv + '"' + ((cfg.level || 'info') === lv ? ' selected' : '') + '>' + lv.toUpperCase() + '</option>'; }).join('') +
        '</select></div>' +
        '<div class="hfb-field"><label>Log Message</label><textarea id="insMsg" rows="2" class="hfb-input">' + esc(cfg.message || '') + '</textarea></div>';
      }
      if (['turnOn','turnOff','toggle','setLevel','adjustLevel','adjustColorTemperature','setCircadianCT','startLevelChange','stopLevelChange','setColor','setColorTemperature','lock','unlock','openShade','closeShade','setShadePosition','mirrorDevices','customCommand'].indexOf(node.type) !== -1) {
        specificHtml += '<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">' +
          '<div class="hfb-field"><label>Metering (0..2000 ms, opt)</label><input id="insMeteringMs" type="number" min="0" max="2000" step="25" class="hfb-input" placeholder="0" value="' + (cfg.meteringMs !== undefined && cfg.meteringMs !== null && Number(cfg.meteringMs) > 0 ? cfg.meteringMs : '') + '"></div>' +
          '<div class="hfb-field"><label>Random Subset (0=All, opt)</label><input id="insRandPickCnt" type="number" min="0" max="100" class="hfb-input" placeholder="All devices" value="' + (cfg.randomPickCount !== undefined && cfg.randomPickCount !== null && Number(cfg.randomPickCount) > 0 ? cfg.randomPickCount : '') + '"></div>' +
        '</div>' +
        '<div class="hfb-field"><label><input type="checkbox" id="insSendTwice"' + (cfg.sendTwice ? ' checked' : '') + '> Send command twice (150 ms hardware retry)</label></div>';
      }
    }

    bodyEl.innerHTML =
      '<div class="hfb-field"><label>Step Label</label><input id="insLabel" type="text" class="hfb-input" value="' + esc(node.label || '') + '"></div>' +
      specificHtml;

    document.getElementById('insLabel').oninput = function(e) { node.label = e.target.value; setDirty(true); renderCanvas(); };
    syncStepActionsFooter(node.id, node);

    var typeEl = document.getElementById('insType');
    if (typeEl) {
      typeEl.onchange = function(e) {
        node.type = e.target.value;
        if (node.kind === 'trigger') {
          var defTrigEvts = {
            acceleration: 'active', carbonMonoxide: 'detected', contact: 'open', door: 'open',
            lock: 'locked', motion: 'active', presence: 'present', shock: 'detected',
            smoke: 'detected', sound: 'detected', switch: 'on', thermostatMode: 'heat',
            thermostatOperatingState: 'heating', valve: 'open', water: 'wet', windowShade: 'open', button: 'pushed'
          };
          if (defTrigEvts[node.type]) cfg.event = defTrigEvts[node.type];
          if (node.type === 'hsmStatus' && (!Array.isArray(cfg.statuses) || !cfg.statuses.length)) cfg.statuses = ['armedAway'];
          if (node.type === 'hsmAlert' && (!Array.isArray(cfg.alerts) || !cfg.alerts.length)) cfg.alerts = ['any'];
          if (node.type === 'periodic') {
            if (!cfg.everyValue) cfg.everyValue = 5;
            if (!cfg.everyUnit) cfg.everyUnit = 'minutes';
          }
          if (node.type === 'variable') {
            var defHv = getSortedHubVars()[0];
            if (!cfg.varName && defHv) cfg.varName = defHv.name;
            if (!cfg.operator) cfg.operator = 'changes';
          }
        } else if (node.kind === 'action') {
          if (node.type === 'setHsm' && !cfg.operation) cfg.operation = 'armAway';
          if (node.type === 'startLevelChange' && !cfg.direction) cfg.direction = 'up';
          if ((node.type === 'controlGarageDoor' || node.type === 'controlValve') && !cfg.command) cfg.command = 'open';
          if (node.type === 'controlSiren' && !cfg.command) cfg.command = 'both';
          if (node.type === 'playChime' && !cfg.soundNumber) cfg.soundNumber = 1;
          if (node.type === 'adjustLevel' && cfg.delta === undefined) cfg.delta = 10;
          if (node.type === 'adjustColorTemperature') {
            if (cfg.delta === undefined) cfg.delta = 200;
            if (!cfg.minCT) cfg.minCT = 1800;
            if (!cfg.maxCT) cfg.maxCT = 6500;
          }
          if (node.type === 'setCircadianCT') {
            if (!cfg.minCT) cfg.minCT = 2700;
            if (!cfg.maxCT) cfg.maxCT = 5500;
            if (cfg.onlyWhenOn === undefined) cfg.onlyWhenOn = true;
          }
          if (node.type === 'pingHost') {
            if (!cfg.host) cfg.host = '192.168.1.1';
            if (!cfg.count) cfg.count = 3;
          }
          if (node.type === 'appendToFile') {
            if (!cfg.fileName) cfg.fileName = 'alerts.txt';
            if (!cfg.message) cfg.message = '%date% %time% - %device%: %value%';
          }
          if (node.type === 'mirrorDevices') {
            if (cfg.syncSwitch === undefined) cfg.syncSwitch = true;
            if (cfg.syncLevel === undefined) cfg.syncLevel = true;
            if (cfg.forwardOff === undefined) cfg.forwardOff = true;
          }
          if (node.type === 'syncThermostatSensors') {
            if (!Array.isArray(cfg.sensorDeviceIds)) cfg.sensorDeviceIds = defaultDeviceIdsForCap('TemperatureMeasurement');
          }
          if (node.type === 'setVariable' && !cfg.operation) cfg.operation = 'set';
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
        setDirty(true);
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
    bindVal('insAnchor', 'anchor', false);
    bindVal('insOffset', 'offsetMinutes', true);
    bindVal('insOp', 'operator', false);
    bindVal('insVal', 'value', true);
    bindVal('insValTxt', 'value', false);
    bindVal('insVarScope', 'scope', false, true);
    bindVal('insVarName', 'varName', false);
    bindVal('insVarOp', 'operation', false, true);
    bindVal('insCmpSrc', 'compareSource', false, true);
    bindVal('insCmpScope', 'compareScope', false, true);
    bindVal('insCmpVar', 'compareVarName', false);
    bindVal('insCmpDev', 'compareDeviceId', true);
    bindVal('insCmpAttr', 'compareAttribute', false);
    bindVal('insSrcScope', 'sourceScope', false, true);
    bindVal('insSrcVar', 'sourceVarName', false);
    bindVal('insSrcDev', 'sourceDeviceId', true);
    bindVal('insSrcAttr', 'sourceAttribute', false);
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
    bindVal('insEvt', 'event', false);
    bindVal('insEvtType', 'eventType', false);
    bindVal('insTimeVar', 'timeVariable', false);
    bindVal('insCronExpr', 'cronExpression', false);
    bindVal('insEveryVal', 'everyValue', true);
    bindVal('insEveryUnit', 'everyUnit', false);
    bindVal('insFileName', 'fileName', false);
    bindVal('insBtnNum', 'buttonNumber', true);
    bindVal('insBtnAct', 'action', false);
    bindVal('insStays', 'staysSeconds', true);
    bindVal('insTimeout', 'timeoutSeconds', true);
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
    [['insSendTwice','sendTwice'],['insRandomUpTo','randomUpTo'],['insCircBri','adjustBrightness'],['insCircOnlyOn','onlyWhenOn']].forEach(function(pair) {
      var cbOpt = document.getElementById(pair[0]);
      if (cbOpt) cbOpt.onchange = function(e) { cfg[pair[1]] = e.target.checked; setDirty(true); renderCanvas(); };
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
      var addBrBtn = document.getElementById('addElseIfBtn');
      if (addBrBtn) {
        addBrBtn.onclick = function() {
          var nextIdx = cfg.branches.length;
          cfg.branches.push({ port: 'b' + nextIdx, label: 'ELSE-IF #' + nextIdx, operator: 'all', conditions: [] });
          setDirty(true);
          openInspector(node.id);
          renderCanvas();
        };
      }
    }
    initCanvasPrimeDropdowns(bodyEl);
  }

  function openModal(title, bodyHtml, footerHtml) {
    cleanupCanvasPrimeDropdowns(document.getElementById('modalBody'));
    document.getElementById('modalTitle').textContent = title;
    document.getElementById('modalBody').innerHTML = bodyHtml;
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

  function openConfirmModal(title, htmlMsg, confirmLabel, isDanger, onConfirm) {
    document.getElementById('confirmModalTitle').textContent = title || 'Confirmation';
    document.getElementById('confirmModalBody').innerHTML =
      '<i class="fa-regular fa-triangle-exclamation" style="font-size:20px;color:' + (isDanger ? 'var(--hfb-err)' : 'var(--hfb-warn)') + ';margin-top:2px;flex-shrink:0;"></i>' +
      '<div style="flex:1;min-width:0;">' + htmlMsg + '</div>';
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
        btn.textContent = 'Creating...';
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

  document.getElementById('layoutDirBtn').onclick = function() {
    state.layoutDir = state.layoutDir === 'TB' ? 'LR' : 'TB';
    localStorage.setItem('hfb_layout_dir', state.layoutDir);
    syncToolbar();
    renderCanvas();
    centerFlowInViewport(true);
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

  document.getElementById('newFlowBtn').onclick = function() {
    openNewFlowModal();
  };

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
          showBanner(state.paused ? 'Flow paused' : 'Flow resumed', 'info', 2500);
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
    apiPost('/api/flows/simulate', { flowId: state.activeFlowId }).then(function(res) {
      if (!res || !res.success) return showBanner((res && res.error) || 'Simulation failed', 'err');
      state.simulatedIds = {};
      (res.simulatedPath || []).forEach(function(s) { state.simulatedIds[s.nodeId] = true; });
      renderCanvas();
      var lines = (res.simulatedPath || []).map(function(s, i) {
        return (i + 1) + '. [' + s.kind.toUpperCase() + '] ' + (s.summary || (s.label + ' -> ' + s.selectedPort));
      }).join('\\n');
      openModal('Dry-Run Simulation — ' + state.activeFlowName,
        '<div style="margin-bottom:10px;">Would trigger right now: <strong>' + (res.wouldExecuteOnTrigger ? 'YES' : 'NO (Paused or Required Expression FALSE)') + '</strong></div>' +
        '<pre style="background:var(--hfb-bg);padding:12px;border-radius:var(--border-radius,0.5rem);border:1px solid var(--hfb-border);overflow:auto;font-size:12.5px;">' + esc(lines || '(No downstream steps)') + '</pre>', '');
    });
  };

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
      localRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:12.5px;">Select or create a Flow first to manage flow-scoped Local Variables.</div>';
    } else if (lVars.length === 0) {
      localRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:12.5px;border:1px dashed var(--hfb-border);border-radius:var(--border-radius,0.5rem);text-align:center;">No Local Variables defined on this flow yet. Add one above.</div>';
    } else {
      localRowsHtml = lVars.map(function(v, idx) {
        var vTp = (v.type || 'string').toLowerCase();
        var initVal = (v.initialValue !== undefined && v.initialValue !== null) ? String(v.initialValue) : (vTp === 'boolean' ? 'false' : (vTp === 'number' ? '0' : ''));
        var isSavedOnHub = Boolean(savedVarSet[String(v.name || '').toLowerCase()]);
        var liveValRaw = (state.localVariableValues && state.localVariableValues[v.name] !== undefined) ? state.localVariableValues[v.name] : initVal;
        var liveValStr = (liveValRaw !== undefined && liveValRaw !== null) ? String(liveValRaw) : '';
        var initCtrl = (vTp === 'boolean')
          ? ('<select class="hfb-input" data-lv-init="' + esc(v.name) + '" style="width:96px;padding:4px 8px;font-size:12px;"><option value="false"' + (initVal !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (initVal === 'true' ? ' selected' : '') + '>true</option></select>')
          : ('<input type="' + (vTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input" data-lv-init="' + esc(v.name) + '" value="' + esc(initVal) + '" style="width:105px;padding:4px 8px;font-size:12px;">');
        var liveCtrl = '';
        if (isSavedOnHub) {
          var liveInput = (vTp === 'boolean')
            ? ('<select class="hfb-input" id="lvLiveIn_' + idx + '" style="width:96px;padding:4px 8px;font-size:12px;"><option value="false"' + (liveValStr !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (liveValStr === 'true' ? ' selected' : '') + '>true</option></select>')
            : ('<input type="' + (vTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input" id="lvLiveIn_' + idx + '" value="' + esc(liveValStr) + '" style="width:105px;padding:4px 8px;font-size:12px;">');
          liveCtrl = '<div style="display:inline-flex;align-items:center;gap:4px;">' + liveInput + '<button type="button" class="hfb-btn" data-lv-set="' + esc(v.name) + '" data-lv-idx="' + idx + '" style="padding:4px 8px;font-size:11.5px;">Set Live</button></div>';
        } else {
          liveCtrl = '<span class="hfb-pill hfb-pill-warn" title="Save the flow to initialize this variable on the hub">Unsaved (Save flow)</span>';
        }
        return '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;padding:8px 10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
          '<div style="display:flex;align-items:center;gap:8px;min-width:160px;">' +
            '<strong style="font-size:13px;">' + esc(v.name) + '</strong>' +
            '<span class="hfb-pill hfb-pill-muted">' + esc(vTp) + '</span>' +
          '</div>' +
          '<div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">' +
            '<div style="display:inline-flex;align-items:center;gap:5px;font-size:11.5px;color:var(--hfb-muted);"><span>Initial:</span>' + initCtrl + '</div>' +
            '<div style="display:inline-flex;align-items:center;gap:5px;font-size:11.5px;color:var(--hfb-muted);"><span>Live:</span>' + liveCtrl + '</div>' +
            '<button type="button" class="hfb-btn hfb-btn-danger-ghost" data-lv-del="' + esc(v.name) + '" title="Delete Local Variable" style="padding:4px 8px;font-size:11.5px;"><i class="fa-regular fa-trash-can"></i></button>' +
          '</div>' +
        '</div>';
      }).join('');
    }
''' + "\n" + '''
    var addLocalFormHtml = !hasRule ? '' : (
      '<div style="display:flex;align-items:flex-end;gap:8px;flex-wrap:wrap;margin-bottom:10px;padding:10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
        '<div class="hfb-field" style="margin:0;flex:1;min-width:140px;"><label>Variable Name</label><input id="newLvNameIn" type="text" class="hfb-input" placeholder="e.g. retryCount"></div>' +
        '<div class="hfb-field" style="margin:0;width:130px;"><label>Type</label><select id="newLvTypeSel" class="hfb-input"><option value="boolean">Boolean</option><option value="number">Number</option><option value="string" selected>String</option></select></div>' +
        '<div class="hfb-field" style="margin:0;width:140px;"><label>Initial Value</label><div id="newLvInitWrap"><input id="newLvInitIn" type="text" class="hfb-input" placeholder="Initial value"></div></div>' +
        '<button id="addNewLvBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-plus"></i> Add Local</button>' +
      '</div>' +
      '<div id="lvModalErr" style="display:none;margin-bottom:8px;padding:7px 10px;border-radius:var(--border-radius,0.375rem);background:var(--hfb-err-soft);border:1px solid var(--hfb-err);color:var(--hfb-err);font-size:12px;"></div>'
    );

    var hubRowsHtml = '';
    if (hVars.length === 0) {
      hubRowsHtml = '<div style="padding:12px;color:var(--hfb-muted);font-size:12.5px;border:1px dashed var(--hfb-border);border-radius:var(--border-radius,0.5rem);text-align:center;">No Hubitat Global Variables found. Create shared variables in <strong>Hubitat Settings &rarr; Hub Variables</strong>.</div>';
    } else {
      hubRowsHtml = hVars.map(function(hv, hIdx) {
        var hTp = (hv.type || 'string').toLowerCase();
        var rawTp = hv.rawType || hTp;
        var curValStr = (hv.value !== undefined && hv.value !== null) ? String(hv.value) : '';
        var hvInput = (hTp === 'boolean')
          ? ('<select class="hfb-input" id="hvLiveIn_' + hIdx + '" style="width:105px;padding:4px 8px;font-size:12px;"><option value="false"' + (curValStr !== 'true' ? ' selected' : '') + '>false</option><option value="true"' + (curValStr === 'true' ? ' selected' : '') + '>true</option></select>')
          : ('<input type="' + (hTp === 'number' ? 'number' : 'text') + '" step="any" class="hfb-input" id="hvLiveIn_' + hIdx + '" value="' + esc(curValStr) + '" style="width:130px;padding:4px 8px;font-size:12px;">');
        return '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;padding:8px 10px;border:1px solid var(--hfb-border);border-radius:var(--border-radius,0.5rem);background:var(--hfb-bg);">' +
          '<div style="display:flex;align-items:center;gap:8px;min-width:160px;">' +
            '<strong style="font-size:13px;">' + esc(hv.name) + '</strong>' +
            '<span class="hfb-pill hfb-pill-info">' + esc(rawTp) + '</span>' +
          '</div>' +
          '<div style="display:inline-flex;align-items:center;gap:6px;">' +
            hvInput +
            '<button type="button" class="hfb-btn" data-hv-set="' + esc(hv.name) + '" data-hv-idx="' + hIdx + '" style="padding:4px 10px;font-size:11.5px;">Set Global Value</button>' +
          '</div>' +
        '</div>';
      }).join('');
    }

    var bodyHtml =
      '<div style="display:flex;flex-direction:column;gap:16px;">' +
        '<div>' +
          '<div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:8px;">' +
            '<div style="font-weight:700;font-size:13.5px;">Flow Local Variables ' + (hasRule ? ('<span class="hfb-pill hfb-pill-muted">' + lVars.length + '</span>') : '') + '</div>' +
            '<span style="font-size:11.5px;color:var(--hfb-muted);">Scoped privately to this Flow</span>' +
          '</div>' +
          addLocalFormHtml +
          '<div style="display:flex;flex-direction:column;gap:6px;max-height:230px;overflow:auto;">' + localRowsHtml + '</div>' +
        '</div>' +
        '<div style="border-top:1px solid var(--hfb-border);padding-top:14px;">' +
          '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:8px;">' +
            '<div style="font-weight:700;font-size:13.5px;">Hubitat Global Variables <span class="hfb-pill hfb-pill-info">' + hVars.length + '</span></div>' +
            '<span style="font-size:11.5px;color:var(--hfb-muted);">Manage definitions in Hubitat Settings &rarr; Hub Variables</span>' +
          '</div>' +
          '<div style="display:flex;flex-direction:column;gap:6px;max-height:220px;overflow:auto;">' + hubRowsHtml + '</div>' +
        '</div>' +
        '<div style="font-size:11.5px;color:var(--hfb-muted);padding:8px 10px;border-radius:var(--border-radius,0.375rem);background:var(--hfb-bg);">' +
          '<strong>Interpolation Tip:</strong> Reference variables in Notifications, Speak (TTS), or String Set Variable actions with <code>%varName%</code>, <code>%local.varName%</code>, or <code>%global.varName%</code>.' +
        '</div>' +
      '</div>';

    openModal('Variables — ' + (state.activeFlowName || 'Hub Flow Builder'), bodyHtml, '<button id="closeVarsModalBtn" type="button" class="hfb-btn hfb-btn-primary">Done</button>');
    var doneBtn = document.getElementById('closeVarsModalBtn');
    if (doneBtn) doneBtn.onclick = closeModal;
''' + "\n" + '''
    var mBody = document.getElementById('modalBody');
    var tpSel = document.getElementById('newLvTypeSel');
    var initWrap = document.getElementById('newLvInitWrap');
    if (tpSel && initWrap) {
      tpSel.onchange = function() {
        var t = tpSel.value;
        if (t === 'boolean') {
          initWrap.innerHTML = '<select id="newLvInitIn" class="hfb-input"><option value="false">false</option><option value="true">true</option></select>';
        } else if (t === 'number') {
          initWrap.innerHTML = '<input id="newLvInitIn" type="number" step="any" class="hfb-input" value="0">';
        } else {
          initWrap.innerHTML = '<input id="newLvInitIn" type="text" class="hfb-input" placeholder="Initial value">';
        }
      };
    }

    var addLvBtn = document.getElementById('addNewLvBtn');
    if (addLvBtn && hasRule) {
      addLvBtn.onclick = function() {
        var errEl = document.getElementById('lvModalErr');
        var showErr = function(msg) { if (errEl) { errEl.textContent = msg; errEl.style.display = 'block'; } };
        var nmIn = document.getElementById('newLvNameIn');
        var rawNm = nmIn ? nmIn.value.trim() : '';
        if (!rawNm || !/^[A-Za-z_][A-Za-z0-9_]*$/.test(rawNm)) {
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
  document.addEventListener('click', function(e) {
    if (actionsMenuEl && actionsWrapEl && actionsMenuEl.style.display === 'flex' && !actionsWrapEl.contains(e.target)) {
      closeActionsMenu();
    }
  });
  document.addEventListener('keydown', function(e) {
    if (e.key === 'Escape') {
      if (document.querySelector('.p-dropdown.hfb-pv-dropdown.p-overlay-open')) return;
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

  document.getElementById('jsonEditorBtn').onclick = function() {
    closeActionsMenu();
    if (!state.doc) return;
    openModal('Flow Schema v1 JSON — ' + state.activeFlowName,
      '<div id="rawJsonErrorBox" style="display:none;margin-bottom:10px;padding:10px 12px;border-radius:var(--border-radius,0.5rem);background:var(--hfb-err-soft);border:1px solid var(--hfb-err);color:var(--hfb-err);font-size:12.5px;line-height:1.45;white-space:pre-wrap;"></div>' +
      '<textarea id="rawJsonTextarea" class="hfb-input" style="height:400px;font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:12px;">' + esc(JSON.stringify(state.doc, null, 2)) + '</textarea>',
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
        var d = new Date(t.ts).toLocaleString();
        return '[' + d + '] (' + t.category + ') ' + t.message;
      }).join('\\n');
      openModal('Execution Trace (Last ' + tr.length + ' events) — ' + state.activeFlowName,
        '<pre style="background:var(--hfb-bg);padding:12px;border-radius:var(--border-radius,0.5rem);border:1px solid var(--hfb-border);max-height:420px;overflow:auto;font-size:12px;">' + esc(txt || 'No execution events recorded yet.') + '</pre>', '');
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
      openModal('Import File Too Large', '<div style="font-size:13px;color:var(--text);">Selected JSON bundle exceeds the <strong>5 MB</strong> import size limit.</div>');
      return;
    }
    var reader = new FileReader();
    reader.onload = function() {
      e.target.value = '';
      try {
        var bundle = JSON.parse(String(reader.result));
        apiPost('/api/backup/import', bundle).then(function(res) {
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
    reader.readAsText(f);
  };

  var vp = document.getElementById('canvasViewport');
  var isPanning = false, didDragPan = false, downClientX = 0, downClientY = 0, startX = 0, startY = 0;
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
    if (!isPanning) return;
    if (Math.abs(e.clientX - downClientX) > 4 || Math.abs(e.clientY - downClientY) > 4) {
      didDragPan = true;
    }
    state.panX = e.clientX - startX;
    state.panY = e.clientY - startY;
    applyTransform();
  });
  window.addEventListener('mouseup', function() {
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
  vp.addEventListener('wheel', function(e) {
    if (CFG.embed && !e.ctrlKey && !e.metaKey) return;
    e.preventDefault();
    var factor = e.deltaY < 0 ? 1.08 : 0.92;
    state.zoom = Math.min(Math.max(state.zoom * factor, 0.35), 2.0);
    applyTransform();
  }, { passive: false });

  window.addEventListener('resize', function() {
    if (CFG.embed && state.doc) centerFlowInViewport(true);
  });

  document.getElementById('zoomInBtn').onclick = function() { state.zoom = Math.min(state.zoom + 0.15, 2.0); applyTransform(); };
  document.getElementById('zoomOutBtn').onclick = function() { state.zoom = Math.max(state.zoom - 0.15, 0.35); applyTransform(); };
  document.getElementById('zoomFitBtn').onclick = function() { centerFlowInViewport(true); };

  function pollLiveFlowStatus(forcePoll) {
    if (!state.activeFlowId || (!forcePoll && document.hidden)) return;
    apiGet('/api/flows/status', { flowId: state.activeFlowId }).then(function(res) {
      if (!res || !res.success || Number(res.id) !== Number(state.activeFlowId)) return;
      state.recentTrace = res.recentTrace || [];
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
      if (state.dirty) {
        if (Boolean(state.paused) !== Boolean(res.paused)) {
          state.paused = Boolean(res.paused);
          syncToolbar();
          renderFlowAttributesPanel();
        }
        return;
      }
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
      if (res.showLiveValues !== undefined) state.showLiveValues = Boolean(res.showLiveValues);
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
      }
    }).catch(function() {});
  }
  setInterval(pollLiveFlowStatus, CFG.embed ? 10000 : 4000);
  document.addEventListener('visibilitychange', function() {
    if (!document.hidden) pollLiveFlowStatus();
  });

  loadBootstrap();
  if (document.fonts && document.fonts.ready && document.fonts.ready.then) {
    document.fonts.ready.then(function() {
      if (state.doc) {
        renderCanvas();
        if (CFG.embed) centerFlowInViewport(true);
      }
    });
  }
'''
}

String getCanvasJsPart4() {
    return '''
  function canonicalClone(val) {
    if (val === null || val === undefined || typeof val !== 'object') return val;
    if (Array.isArray(val)) return val.map(canonicalClone);
    var out = {};
    Object.keys(val).sort().forEach(function(k) {
      if (val[k] !== undefined) out[k] = canonicalClone(val[k]);
    });
    return out;
  }
''' + "\n" + '''
  function canonicalStr(val) {
    return JSON.stringify(canonicalClone(val));
  }

  function computeFlowDiffBetween(oldDocArg, newDocArg, oldNameArg, newNameArg, allowNameDiff) {
    var oldDoc = oldDocArg || {};
    var newDoc = newDocArg || {};
    var oldName = String(oldNameArg || '').trim();
    var newName = String(newNameArg || '').trim();
    var nameChanged = Boolean(allowNameDiff && oldName !== newName);

    var oldSettings = {
      retriggerMode: oldDoc.retriggerMode || 'restart',
      logging: Array.isArray(oldDoc.logging) ? oldDoc.logging.slice().sort() : ['actions','triggers'],
      requiredExpression: oldDoc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] }
    };
    var newSettings = {
      retriggerMode: newDoc.retriggerMode || 'restart',
      logging: Array.isArray(newDoc.logging) ? newDoc.logging.slice().sort() : ['actions','triggers'],
      requiredExpression: newDoc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] }
    };
    var settingsChanged = canonicalStr(oldSettings) !== canonicalStr(newSettings);
    var normVars = function(arr) {
      return sortByAlphaLabel(Array.isArray(arr) ? arr : [], function(v) { return v && v.name ? v.name : ''; }).map(function(v) {
        return { name: String(v.name || ''), type: String(v.type || 'string'), initialValue: v.initialValue };
      });
    };
    var oldVars = normVars(oldDoc.localVariables);
    var newVars = normVars(newDoc.localVariables);
    var varsChanged = canonicalStr(oldVars) !== canonicalStr(newVars);

    var oldNodeMap = {};
    var newNodeMap = {};
    (oldDoc.nodes || []).forEach(function(n) { oldNodeMap[n.id] = n; });
    (newDoc.nodes || []).forEach(function(n) { newNodeMap[n.id] = n; });

    var addedNodes = [];
    var modifiedNodes = [];
    var removedNodes = [];
    var nodeDiffStatus = {};
    if (settingsChanged) nodeDiffStatus['__req__'] = 'modified';

    (newDoc.nodes || []).forEach(function(nn) {
      var on = oldNodeMap[nn.id];
      if (!on) {
        addedNodes.push(nn);
        nodeDiffStatus[nn.id] = 'added';
      } else if (canonicalStr(on) !== canonicalStr(nn)) {
        modifiedNodes.push({ oldNode: on, newNode: nn });
        nodeDiffStatus[nn.id] = 'modified';
      }
    });
    (oldDoc.nodes || []).forEach(function(on) {
      if (!newNodeMap[on.id]) removedNodes.push(on);
    });

    var edgeKey = function(e) { return (e.from || '') + '|' + (e.port || 'next') + '|' + (e.to || ''); };
    var oldEdgeSet = {};
    var newEdgeSet = {};
    (oldDoc.edges || []).forEach(function(e) { oldEdgeSet[edgeKey(e)] = e; });
    (newDoc.edges || []).forEach(function(e) { newEdgeSet[edgeKey(e)] = e; });

    var addedEdges = [];
    var removedEdges = [];
    (newDoc.edges || []).forEach(function(e) { if (!oldEdgeSet[edgeKey(e)]) addedEdges.push(e); });
    (oldDoc.edges || []).forEach(function(e) { if (!newEdgeSet[edgeKey(e)]) removedEdges.push(e); });

    var standaloneEdgeOps = addedEdges.concat(removedEdges).filter(function(e) {
      return Boolean(oldNodeMap[e.from] && newNodeMap[e.from] && oldNodeMap[e.to] && newNodeMap[e.to]);
    }).length;

    var hasAnyChange = nameChanged || (canonicalStr(oldDoc) !== canonicalStr(newDoc));
    var totalChanges = (nameChanged ? 1 : 0) + (settingsChanged ? 1 : 0) + (varsChanged ? 1 : 0) + addedNodes.length + modifiedNodes.length + removedNodes.length + standaloneEdgeOps;
    if (hasAnyChange && totalChanges === 0) totalChanges = 1;

    return {
      hasAnyChange: hasAnyChange,
      totalChanges: totalChanges,
      nameChanged: nameChanged,
      oldName: oldName,
      newName: newName,
      settingsChanged: settingsChanged,
      varsChanged: varsChanged,
      oldVars: oldVars,
      newVars: newVars,
      oldDoc: oldDoc,
      newDoc: newDoc,
      oldNodeMap: oldNodeMap,
      newNodeMap: newNodeMap,
      addedNodes: addedNodes,
      modifiedNodes: modifiedNodes,
      removedNodes: removedNodes,
      addedEdges: addedEdges,
      removedEdges: removedEdges,
      nodeDiffStatus: nodeDiffStatus
    };
  }

  function computeFlowDiff() {
    return computeFlowDiffBetween(state.savedDoc || {}, state.doc || {}, state.savedName || '', state.activeFlowName || '', Boolean(state.savedDoc));
  }

  function describeEdgeEndpoint(nodeId, diff) {
    var n = diff.newNodeMap[nodeId] || diff.oldNodeMap[nodeId];
    if (!n) return nodeId;
    return (n.label || nodeTypeLabel(n.kind, n.type)) + ' [' + kindLabel(n.kind) + ']';
  }

  function describeEdgeVerbose(e, diff) {
    var srcNode = diff.newNodeMap[e.from] || diff.oldNodeMap[e.from];
    var p = (e.port && e.port !== 'next') ? (' (' + portDisplayLabel(srcNode, e.port) + ') ') : ' ';
    return describeEdgeEndpoint(e.from, diff) + p + '-> ' + describeEdgeEndpoint(e.to, diff);
  }

  function computeUnifiedJsonDiffHtml(oldObj, newObj) {
    var a = JSON.stringify(oldObj || {}, null, 2).split('\\n');
    var b = JSON.stringify(newObj || {}, null, 2).split('\\n');
    var n = a.length, m = b.length;
    var ops = [];
    if (n * m <= 220000) {
      var dp = new Array(n + 1);
      for (var i = 0; i <= n; i++) dp[i] = new Int16Array(m + 1);
      for (var i2 = n - 1; i2 >= 0; i2--) {
        for (var j2 = m - 1; j2 >= 0; j2--) {
          dp[i2][j2] = (a[i2] === b[j2]) ? (dp[i2 + 1][j2 + 1] + 1) : Math.max(dp[i2 + 1][j2], dp[i2][j2 + 1]);
        }
      }
      var x = 0, y = 0;
      while (x < n && y < m) {
        if (a[x] === b[y]) { ops.push({ t: 'ctx', s: a[x] }); x++; y++; }
        else if (dp[x + 1][y] >= dp[x][y + 1]) { ops.push({ t: 'del', s: a[x] }); x++; }
        else { ops.push({ t: 'add', s: b[y] }); y++; }
      }
      while (x < n) { ops.push({ t: 'del', s: a[x++] }); }
      while (y < m) { ops.push({ t: 'add', s: b[y++] }); }
    } else {
      a.forEach(function(l) { ops.push({ t: 'del', s: l }); });
      b.forEach(function(l) { ops.push({ t: 'add', s: l }); });
    }

    var nearChange = new Array(ops.length);
    for (var k = 0; k < ops.length; k++) {
      if (ops[k].t !== 'ctx') {
        for (var w = Math.max(0, k - 3); w <= Math.min(ops.length - 1, k + 3); w++) nearChange[w] = true;
      }
    }
    var out = [];
    var skipped = 0;
    for (var idx = 0; idx < ops.length; idx++) {
      if (!nearChange[idx]) {
        skipped++;
        continue;
      }
      if (skipped > 0) {
        out.push('<div class="hfb-jline j-skip">... ' + skipped + ' unchanged line' + (skipped === 1 ? '' : 's') + ' ...</div>');
        skipped = 0;
      }
      var op = ops[idx];
      var pfx = op.t === 'add' ? '+ ' : (op.t === 'del' ? '- ' : '  ');
      out.push('<div class="hfb-jline j-' + op.t + '">' + esc(pfx + op.s) + '</div>');
    }
    if (skipped > 0) {
      out.push('<div class="hfb-jline j-skip">... ' + skipped + ' unchanged line' + (skipped === 1 ? '' : 's') + ' ...</div>');
    }
    return '<div class="hfb-jdiff">' + (out.join('') || '<div class="hfb-jline j-ctx">(No JSON document changes)</div>') + '</div>';
  }

  function renderSettingsSummaryHtml(doc) {
    state.suppressLiveInDiff = true;
    try {
      var req = (doc && doc.requiredExpression) ? doc.requiredExpression : { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
      var retrig = RETRIGGER_LABELS[doc.retriggerMode || 'restart'] || humanizeCamel(doc.retriggerMode || 'restart');
      var gateState = req.enabled ? ('Enabled (' + (GROUP_OP_LABELS[req.operator || 'all'] || 'All True') + ')') : 'Disabled';
      var logsArr = Array.isArray(doc.logging) ? doc.logging : ['triggers', 'actions'];
      var logsLbl = logsArr.length > 0 ? logsArr.map(humanizeCamel).join(', ') : 'None';
      var topMeta = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span><strong>Re-Trigger:</strong> ' + esc(retrig) + '</span></div>' +
        '<div class="hfb-sub-line"><span><strong>Logging:</strong> ' + esc(logsLbl) + '</span></div>' +
        '<div class="hfb-sub-line"><span><strong>Gate:</strong> ' + esc(gateState) + '</span></div></div>';
      return '<div class="hfb-node-sub">' + topMeta + (req.enabled ? renderReqCardBodyHtml(doc) : '') + '</div>';
    } finally {
      state.suppressLiveInDiff = false;
    }
  }

  function renderNodeSnapshotHtml(n) {
    state.suppressLiveInDiff = true;
    try {
      return '<div style="font-weight:700;font-size:12.5px;margin-bottom:2px;">' + esc(n.label || nodeTypeLabel(n.kind, n.type)) + ' <span style="font-weight:600;color:var(--hfb-muted);">(' + esc(nodeTypeLabel(n.kind, n.type)) + ')</span></div>' +
        '<div class="hfb-node-sub">' + renderNodeBodyHtml(n) + '</div>';
    } finally {
      state.suppressLiveInDiff = false;
    }
  }

  function buildDiffViewHtml(diff, beforeColLbl, afterColLbl, summaryPrefix) {
    var cards = [];
    if (diff.nameChanged) {
      cards.push(
        '<div class="hfb-diff-card is-mod">' +
          '<div class="hfb-diff-hdr"><span class="font-bold">Flow Name</span><span class="hfb-pill hfb-pill-warn">Renamed</span></div>' +
          '<div class="hfb-diff-cols">' +
            '<div class="hfb-diff-col col-before"><div class="hfb-diff-col-lbl">' + esc(beforeColLbl) + '</div><div>' + esc(diff.oldName) + '</div></div>' +
            '<div class="hfb-diff-col col-after"><div class="hfb-diff-col-lbl">' + esc(afterColLbl) + '</div><div class="font-bold">' + esc(diff.newName) + '</div></div>' +
          '</div>' +
        '</div>'
      );
    }

    if (diff.settingsChanged) {
      cards.push(
        '<div class="hfb-diff-card is-mod">' +
          '<div class="hfb-diff-hdr"><span class="font-bold hfb-title-with-icon"><i class="fa-regular fa-shield-halved"></i> <span>Gate &amp; Flow Settings</span></span><span class="hfb-pill hfb-pill-warn">Modified</span></div>' +
          '<div class="hfb-diff-cols">' +
            '<div class="hfb-diff-col col-before"><div class="hfb-diff-col-lbl">' + esc(beforeColLbl) + '</div>' + renderSettingsSummaryHtml(diff.oldDoc) + '</div>' +
            '<div class="hfb-diff-col col-after"><div class="hfb-diff-col-lbl">' + esc(afterColLbl) + '</div>' + renderSettingsSummaryHtml(diff.newDoc) + '</div>' +
          '</div>' +
        '</div>'
      );
    }

    if (diff.varsChanged) {
      var renderVarsList = function(list) {
        if (!list || list.length === 0) return '<div class="hfb-node-sub"><div class="hfb-sub-line" style="opacity:0.65;">(No Local Variables)</div></div>';
        return '<div class="hfb-node-sub">' + list.map(function(v) {
          return '<div class="hfb-sub-line"><span><strong>' + esc(v.name) + '</strong> (' + esc(v.type) + ') = ' + esc(v.initialValue !== undefined && v.initialValue !== null ? String(v.initialValue) : '') + '</span></div>';
        }).join('') + '</div>';
      };
      cards.push(
        '<div class="hfb-diff-card is-mod">' +
          '<div class="hfb-diff-hdr"><span class="font-bold">Flow Local Variables</span><span class="hfb-pill hfb-pill-info">Updated</span></div>' +
          '<div class="hfb-diff-cols">' +
            '<div class="hfb-diff-col col-before"><div class="hfb-diff-col-lbl">' + esc(beforeColLbl) + '</div>' + renderVarsList(diff.oldVars) + '</div>' +
            '<div class="hfb-diff-col col-after"><div class="hfb-diff-col-lbl">' + esc(afterColLbl) + '</div>' + renderVarsList(diff.newVars) + '</div>' +
          '</div>' +
        '</div>'
      );
    }

    diff.addedNodes.forEach(function(nn) {
      cards.push(
        '<div class="hfb-diff-card is-add">' +
          '<div class="hfb-diff-hdr"><span class="font-bold hfb-title-with-icon"><i class="' + kindIconClass(nn.kind) + '"></i> <span>' + esc(kindLabel(nn.kind) + ' · ' + nodeTypeLabel(nn.kind, nn.type)) + '</span></span><span class="hfb-pill hfb-pill-ok">+ Added Step</span></div>' +
          '<div class="hfb-diff-col col-after"><div class="hfb-diff-col-lbl">' + esc(afterColLbl) + '</div>' + renderNodeSnapshotHtml(nn) + '</div>' +
        '</div>'
      );
    });

    diff.modifiedNodes.forEach(function(pair) {
      cards.push(
        '<div class="hfb-diff-card is-mod">' +
          '<div class="hfb-diff-hdr"><span class="font-bold hfb-title-with-icon"><i class="' + kindIconClass(pair.newNode.kind) + '"></i> <span>' + esc(kindLabel(pair.newNode.kind) + ' · ' + (pair.newNode.label || nodeTypeLabel(pair.newNode.kind, pair.newNode.type))) + '</span></span><span class="hfb-pill hfb-pill-warn">~ Modified Step</span></div>' +
          '<div class="hfb-diff-cols">' +
            '<div class="hfb-diff-col col-before"><div class="hfb-diff-col-lbl">' + esc(beforeColLbl) + '</div>' + renderNodeSnapshotHtml(pair.oldNode) + '</div>' +
            '<div class="hfb-diff-col col-after"><div class="hfb-diff-col-lbl">' + esc(afterColLbl) + '</div>' + renderNodeSnapshotHtml(pair.newNode) + '</div>' +
          '</div>' +
        '</div>'
      );
    });

    diff.removedNodes.forEach(function(on) {
      cards.push(
        '<div class="hfb-diff-card is-del">' +
          '<div class="hfb-diff-hdr"><span class="font-bold hfb-title-with-icon"><i class="' + kindIconClass(on.kind) + '"></i> <span>' + esc(kindLabel(on.kind) + ' · ' + nodeTypeLabel(on.kind, on.type)) + '</span></span><span class="hfb-pill hfb-pill-err">&minus; Removed Step</span></div>' +
          '<div class="hfb-diff-col col-before"><div class="hfb-diff-col-lbl">' + esc(beforeColLbl) + '</div>' + renderNodeSnapshotHtml(on) + '</div>' +
        '</div>'
      );
    });

    if (diff.addedEdges.length > 0 || diff.removedEdges.length > 0) {
      var edgeLines = [];
      diff.removedEdges.forEach(function(e) {
        edgeLines.push('<div class="hfb-sub-line" style="color:var(--hfb-err);"><strong>&minus;</strong> <span>' + esc(describeEdgeVerbose(e, diff)) + '</span></div>');
      });
      diff.addedEdges.forEach(function(e) {
        edgeLines.push('<div class="hfb-sub-line" style="color:var(--hfb-ok);"><strong>+</strong> <span>' + esc(describeEdgeVerbose(e, diff)) + '</span></div>');
      });
      cards.push(
        '<div class="hfb-diff-card is-mod">' +
          '<div class="hfb-diff-hdr"><span class="font-bold">Flow Connections</span><span class="hfb-pill hfb-pill-info">+' + diff.addedEdges.length + ' / &minus;' + diff.removedEdges.length + '</span></div>' +
          '<div class="hfb-node-sub">' + edgeLines.join('') + '</div>' +
        '</div>'
      );
    }

    if (cards.length === 0) {
      cards.push(
        '<div class="hfb-diff-card">' +
          '<div style="color:var(--hfb-muted);font-size:13px;">' + (diff.hasAnyChange ? 'Canvas node positions adjusted (identical automation logic).' : 'No differences between these two versions.') + '</div>' +
        '</div>'
      );
    }

    var pills = [];
    if (diff.nameChanged) pills.push('<span class="hfb-pill hfb-pill-warn">Renamed</span>');
    if (diff.settingsChanged) pills.push('<span class="hfb-pill hfb-pill-warn">Gate / Settings</span>');
    if (diff.varsChanged) pills.push('<span class="hfb-pill hfb-pill-info">Local Variables</span>');
    if (diff.addedNodes.length) pills.push('<span class="hfb-pill hfb-pill-ok">+' + diff.addedNodes.length + ' Added</span>');
    if (diff.modifiedNodes.length) pills.push('<span class="hfb-pill hfb-pill-warn">~' + diff.modifiedNodes.length + ' Modified</span>');
    if (diff.removedNodes.length) pills.push('<span class="hfb-pill hfb-pill-err">&minus;' + diff.removedNodes.length + ' Removed</span>');
    if (pills.length === 0) pills.push('<span class="hfb-pill hfb-pill-muted">' + (diff.hasAnyChange ? 'Layout only' : 'Identical') + '</span>');

    return (
      '<div style="display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;margin-bottom:12px;">' +
        '<div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">' +
          '<span style="font-size:12.5px;color:var(--hfb-muted);">' + esc(summaryPrefix) + '</span>' +
          pills.join('') +
        '</div>' +
        '<div style="display:inline-flex;gap:6px;">' +
          '<button id="diffTabVisualBtn" type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm">Visual Summary</button>' +
          '<button id="diffTabJsonBtn" type="button" class="hfb-btn hfb-btn-sm">JSON Diff</button>' +
        '</div>' +
      '</div>' +
      '<div id="diffVisualPane" class="hfb-diff-list">' + cards.join('') + '</div>' +
      '<div id="diffJsonPane" style="display:none;"></div>'
    );
  }

  function bindDiffViewTabs(diff) {
    var visBtn = document.getElementById('diffTabVisualBtn');
    var jsnBtn = document.getElementById('diffTabJsonBtn');
    var visPane = document.getElementById('diffVisualPane');
    var jsnPane = document.getElementById('diffJsonPane');
    if (!visBtn || !jsnBtn || !visPane || !jsnPane) return;
    visBtn.onclick = function() {
      visBtn.classList.add('hfb-btn-primary');
      jsnBtn.classList.remove('hfb-btn-primary');
      visPane.style.display = 'flex';
      jsnPane.style.display = 'none';
    };
    jsnBtn.onclick = function() {
      jsnBtn.classList.add('hfb-btn-primary');
      visBtn.classList.remove('hfb-btn-primary');
      if (!jsnPane.innerHTML) jsnPane.innerHTML = computeUnifiedJsonDiffHtml(diff.oldDoc, diff.newDoc);
      visPane.style.display = 'none';
      jsnPane.style.display = 'block';
    };
  }

  function openSaveDiffModal() {
    var diff = computeFlowDiff();
    if (!diff.hasAnyChange) {
      setDirty(false);
      renderCanvas();
      showBanner('No unsaved changes to save', 'info', 2500);
      return;
    }

    var curVer = Number(state.activeFlowVersion || 1);
    var bodyHtml = buildDiffViewHtml(diff, 'Saved (v' + curVer + ')', 'Pending (v' + (curVer + 1) + ')', 'Pending changes');

    var footerHtml =
      '<button id="revertAllChangesBtn" type="button" class="hfb-btn hfb-btn-danger-ghost"><i class="fa-regular fa-rotate-left"></i> Discard Changes</button>' +
      '<div style="display:flex;align-items:center;gap:8px;">' +
        '<button id="keepEditingDiffBtn" type="button" class="hfb-btn">Keep Editing</button>' +
        '<button id="confirmSaveFlowBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-floppy-disk"></i> Confirm &amp; Save (v' + (curVer + 1) + ')</button>' +
      '</div>';

    openModal('Review Changes Before Saving — ' + state.activeFlowName, bodyHtml, footerHtml);
    bindDiffViewTabs(diff);

    document.getElementById('keepEditingDiffBtn').onclick = closeModal;
    document.getElementById('revertAllChangesBtn').onclick = function() {
      openConfirmModal('Discard Unsaved Changes', 'Discard all unsaved edits and revert <strong>' + esc(state.activeFlowName) + '</strong> to its last saved state (v' + curVer + ')?', 'Discard Changes', true, function() {
        state.activeFlowName = state.savedName;
        state.doc = JSON.parse(JSON.stringify(state.savedDoc));
        state.selectedNodeId = null;
        document.getElementById('inspectorDrawer').style.display = 'none';
        setDirty(false);
        syncToolbar();
        closeModal();
        renderCanvas();
        showBanner('Discarded unsaved changes', 'info', 3000);
      });
    };
    document.getElementById('confirmSaveFlowBtn').onclick = function() {
      executeSaveFlow(document.getElementById('confirmSaveFlowBtn'));
    };
  }

  function executeSaveFlow(btnEl) {
    if (!state.activeFlowId || !state.doc) return;
    if (btnEl) {
      btnEl.disabled = true;
      btnEl.textContent = 'Saving...';
    }
    apiPost('/api/flows/save', {
      flowId: state.activeFlowId,
      name: state.activeFlowName,
      document: state.doc
    }).then(function(res) {
      if (!res || !res.success) {
        if (btnEl) {
          btnEl.disabled = false;
          btnEl.innerHTML = '<i class="fa-regular fa-floppy-disk"></i> Confirm &amp; Save';
        }
        var msg = (res && res.validationErrors && res.validationErrors.length) ? res.validationErrors.join(' | ') : ((res && res.error) || 'Save rejected');
        closeModal();
        showBanner(msg, 'err');
        return;
      }
      state.savedName = state.activeFlowName;
      state.savedDoc = JSON.parse(JSON.stringify(state.doc));
      if (res.flowVersion !== undefined && res.flowVersion !== null) {
        state.activeFlowVersion = Number(res.flowVersion);
      }
      state.activeFlowLastModifiedAt = res.lastModifiedAt || Date.now();
      if (res.nextScheduleEpoch !== undefined) state.activeFlowNextScheduleEpoch = res.nextScheduleEpoch;
      if (res.nextScheduleLabel !== undefined) state.activeFlowNextScheduleLabel = res.nextScheduleLabel;
      state.lastStatusSig = '';
      if (res.summary && res.summary.flows) state.flows = res.summary.flows;
      setDirty(false);
      closeModal();
      syncToolbar();
      renderFlowSidebar();
      renderCanvas();
      pollLiveFlowStatus();
      showBanner('Saved Flow v' + state.activeFlowVersion + ' (backup scheduled)', 'ok', 3500);
    });
  }
''' + "\n" + '''
  function applyHistoryEntryToCanvas(entry) {
    if (!entry || !entry.document) return;
    var applyNow = function() {
      var cloned = JSON.parse(JSON.stringify(entry.document));
      if (!Array.isArray(cloned.localVariables)) cloned.localVariables = [];
      if (!cloned.origin && state.activeFlowOrigin) cloned.origin = state.activeFlowOrigin;
      if (!cloned.createdAt && state.activeFlowCreatedAt) cloned.createdAt = state.activeFlowCreatedAt;
      state.activeFlowName = entry.name || state.activeFlowName;
      state.doc = cloned;
      state.selectedNodeId = null;
      var drw = document.getElementById('inspectorDrawer');
      if (drw) drw.style.display = 'none';
      setDirty(true);
      syncToolbar();
      closeModal();
      renderCanvas();
      var nextVerNum = Number(state.activeFlowVersion || 1) + 1;
      if (state.dirty) {
        showBanner('Loaded v' + entry.flowVersion + ' into Canvas — review changes or click Save to create v' + nextVerNum, 'info', 5000);
      } else {
        showBanner('v' + entry.flowVersion + ' matches the current saved Flow', 'info', 3500);
      }
    };
    if (state.dirty) {
      openConfirmModal(
        'Replace Unsaved Edits',
        'Load historical version <strong>v' + esc(entry.flowVersion) + '</strong> into the Canvas and replace your current unsaved edits?',
        'Load v' + entry.flowVersion,
        false,
        applyNow
      );
      return;
    }
    applyNow();
  }

  function confirmAndRevertToHistoryEntry(entry, curVerNum) {
    if (!entry || !state.activeFlowId) return;
    var targetVer = Number(entry.flowVersion);
    var nextVer = Math.max(Number(curVerNum || state.activeFlowVersion || 1), targetVer) + 1;
    var extraWarn = state.dirty
      ? '<br><br><span style="color:var(--hfb-warn);font-size:12.5px;">Note: Your current unsaved Canvas edits will be discarded.</span>'
      : '';
    openConfirmModal(
      'Revert Flow to v' + targetVer,
      'Restore <strong>' + esc(entry.name || state.activeFlowName) + ' (v' + targetVer + ')</strong> immediately on the hub and save it as <strong>v' + nextVer + '</strong>?<br><span style="font-size:12.5px;color:var(--hfb-muted);">All intermediate versions remain in History so you can undo this revert at any time.</span>' + extraWarn,
      'Revert & Save',
      false,
      function() {
        apiPost('/api/flows/revert', {
          flowId: state.activeFlowId,
          targetVersion: targetVer
        }).then(function(res) {
          if (!res || !res.success) {
            var errMsg = (res && res.validationErrors && res.validationErrors.length)
              ? res.validationErrors.join(' | ')
              : ((res && res.error) || ('Failed reverting to v' + targetVer));
            showBanner(errMsg, 'err');
            return;
          }
          if (res.summary && Array.isArray(res.summary.flows)) {
            state.flows = res.summary.flows;
          }
          closeModal();
          if (res.flow && res.flow.success) {
            applyLoadedFlow(res.flow);
          } else {
            state.activeFlowVersion = Number(res.flowVersion || nextVer);
            syncToolbar();
            renderFlowSidebar();
            renderCanvas();
          }
          showBanner('Reverted to v' + targetVer + ' (saved as v' + (res.flowVersion || nextVer) + ')', 'ok', 4500);
        });
      }
    );
  }

  function openHistoryCompareModal(entry, histRes) {
    if (!entry || !entry.document) return;
    var curVer = Number((histRes && histRes.currentVersion) || state.activeFlowVersion || 1);
    var compareTargetDoc = state.doc || state.savedDoc || {};
    var compareTargetName = state.activeFlowName || state.savedName || '';
    var rightLbl = state.dirty ? ('Canvas (unsaved, from v' + curVer + ')') : ('Current (v' + curVer + ')');
    var diff = computeFlowDiffBetween(entry.document, compareTargetDoc, entry.name || '', compareTargetName, true);
    var bodyHtml = buildDiffViewHtml(diff, 'Historical (v' + entry.flowVersion + ')', rightLbl, 'Changes from v' + entry.flowVersion + ' -> ' + rightLbl);

    var footerHtml =
      '<button id="histDiffBackBtn" type="button" class="hfb-btn"><i class="fa-regular fa-arrow-left"></i> Back to History</button>' +
      '<div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">' +
        '<button id="histDiffLoadBtn" type="button" class="hfb-btn"><i class="fa-regular fa-diagram-project"></i> Load v' + esc(entry.flowVersion) + ' in Canvas</button>' +
        '<button id="histDiffRevertBtn" type="button" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-rotate-left"></i> Revert &amp; Save</button>' +
      '</div>';

    openModal('Compare v' + entry.flowVersion + ' vs ' + rightLbl + ' — ' + state.activeFlowName, bodyHtml, footerHtml);
    bindDiffViewTabs(diff);

    var backBtn = document.getElementById('histDiffBackBtn');
    if (backBtn) backBtn.onclick = function() { renderHistoryModalFromPayload(histRes); };
    var loadBtn = document.getElementById('histDiffLoadBtn');
    if (loadBtn) loadBtn.onclick = function() { applyHistoryEntryToCanvas(entry); };
    var revBtn = document.getElementById('histDiffRevertBtn');
    if (revBtn) revBtn.onclick = function() { confirmAndRevertToHistoryEntry(entry, curVer); };
  }

  function renderHistoryModalFromPayload(res) {
    var curVer = Number((res && res.currentVersion) || state.activeFlowVersion || 1);
    var entries = (res && Array.isArray(res.entries)) ? res.entries : [];
    var maxRet = Number((res && res.maxRetained) || 30);

    var dirtyNotice = state.dirty
      ? '<div style="margin-bottom:10px;padding:9px 12px;border-radius:var(--border-radius,0.5rem);border:1px solid var(--hfb-warn);background:var(--hfb-warn-soft);color:var(--hfb-warn);font-size:12.5px;display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">' +
          '<span><i class="fa-regular fa-circle-exclamation"></i> You currently have unsaved edits in the Canvas that are not yet saved as a version.</span>' +
          '<button id="histReviewDirtyBtn" type="button" class="hfb-btn hfb-btn-sm">Review &amp; Save</button>' +
        '</div>'
      : '';

    var rowsHtml = entries.length === 0
      ? '<div style="color:var(--hfb-muted);font-size:13px;padding:12px 0;">No version history recorded yet for this Flow.</div>'
      : entries.map(function(ent, idx) {
          var vNum = Number(ent.flowVersion || 1);
          var isCur = (vNum === curVer);
          var tsStr = ent.savedAt ? new Date(Number(ent.savedAt)).toLocaleString() : '--';
          var actorStr = ent.actor || 'UI';
          var stepCnt = (ent.document && Array.isArray(ent.document.nodes)) ? ent.document.nodes.length : 0;
          var sumStr = ent.changeSummary || (vNum <= 1 ? 'Initial version' : 'Updated flow');
          var nameNote = (ent.name && ent.name !== state.activeFlowName)
            ? ('<span>Name: <strong>' + esc(ent.name) + '</strong></span> &middot; ')
            : '';
          var actionsHtml = '';
          if (!isCur) {
            actionsHtml =
              '<button type="button" class="hfb-btn hfb-btn-sm" data-hist-compare="' + idx + '" title="Compare v' + vNum + ' against current Flow"><i class="fa-regular fa-code-compare"></i> <span>Compare</span></button>' +
              '<button type="button" class="hfb-btn hfb-btn-sm" data-hist-load="' + idx + '" title="Load v' + vNum + ' into Canvas as unsaved changes"><i class="fa-regular fa-diagram-project"></i> <span>Load in Canvas</span></button>' +
              '<button type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm" data-hist-revert="' + idx + '" title="Immediately revert Flow to v' + vNum + ' and save as v' + (curVer + 1) + '"><i class="fa-regular fa-rotate-left"></i> <span>Revert &amp; Save</span></button>';
          } else if (state.dirty) {
            actionsHtml =
              '<button type="button" class="hfb-btn hfb-btn-sm" data-hist-compare="' + idx + '" title="Compare saved v' + vNum + ' against unsaved Canvas"><i class="fa-regular fa-code-compare"></i> <span>Compare Unsaved</span></button>';
          } else {
            actionsHtml = '<span class="hfb-pill hfb-pill-muted">Active head</span>';
          }
          return (
            '<div class="hfb-hist-card' + (isCur ? ' is-current' : '') + '">' +
              '<div class="hfb-hist-meta">' +
                '<div class="hfb-hist-top">' +
                  '<span class="hfb-pill hfb-pill-info">v' + vNum + '</span>' +
                  (isCur ? '<span class="hfb-pill hfb-pill-ok">Current</span>' : '') +
                  '<span class="hfb-hist-summary">' + esc(sumStr) + '</span>' +
                '</div>' +
                '<div class="hfb-hist-sub">' +
                  nameNote +
                  '<span><i class="fa-regular fa-clock"></i> ' + esc(tsStr) + '</span>' +
                  '<span>&middot;</span>' +
                  '<span>via ' + esc(actorStr) + '</span>' +
                  '<span>&middot;</span>' +
                  '<span>' + stepCnt + ' step' + (stepCnt === 1 ? '' : 's') + '</span>' +
                '</div>' +
              '</div>' +
              '<div class="hfb-hist-actions">' + actionsHtml + '</div>' +
            '</div>'
          );
        }).join('');

    var bodyHtml =
      '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:12px;font-size:12.5px;color:var(--hfb-muted);">' +
        '<span>Showing <strong>' + entries.length + '</strong> saved version' + (entries.length === 1 ? '' : 's') + ' (newest first &middot; retains last ' + maxRet + ' in File Manager GZIP).</span>' +
        '<span class="hfb-pill hfb-pill-info">Head: v' + curVer + '</span>' +
      '</div>' +
      dirtyNotice +
      '<div id="histTimelineList" class="hfb-hist-list">' + rowsHtml + '</div>';

    openModal('Version History — ' + state.activeFlowName, bodyHtml, '<button id="histCloseFooterBtn" type="button" class="hfb-btn">Close</button>');

    var clsBtn = document.getElementById('histCloseFooterBtn');
    if (clsBtn) clsBtn.onclick = closeModal;
    var revDirtyBtn = document.getElementById('histReviewDirtyBtn');
    if (revDirtyBtn) revDirtyBtn.onclick = openSaveDiffModal;

    var listBox = document.getElementById('histTimelineList');
    if (listBox) {
      listBox.querySelectorAll('[data-hist-compare]').forEach(function(b) {
        b.onclick = function() {
          var ent = entries[Number(b.getAttribute('data-hist-compare'))];
          if (ent) openHistoryCompareModal(ent, res);
        };
      });
      listBox.querySelectorAll('[data-hist-load]').forEach(function(b) {
        b.onclick = function() {
          var ent = entries[Number(b.getAttribute('data-hist-load'))];
          if (ent) applyHistoryEntryToCanvas(ent);
        };
      });
      listBox.querySelectorAll('[data-hist-revert]').forEach(function(b) {
        b.onclick = function() {
          var ent = entries[Number(b.getAttribute('data-hist-revert'))];
          if (ent) confirmAndRevertToHistoryEntry(ent, curVer);
        };
      });
    }
  }

  function openHistoryModal() {
    if (!state.activeFlowId) return;
    openModal(
      'Version History — ' + state.activeFlowName,
      '<div style="padding:18px 4px;color:var(--hfb-muted);font-size:13px;"><i class="fa-regular fa-rotate-left"></i> Loading version history...</div>',
      '<button id="histLoadingCloseBtn" type="button" class="hfb-btn">Close</button>'
    );
    var cBtn = document.getElementById('histLoadingCloseBtn');
    if (cBtn) cBtn.onclick = closeModal;
    apiGet('/api/flows/history', { flowId: state.activeFlowId }).then(function(res) {
      if (!res || !res.success) {
        showBanner((res && res.error) || 'Failed to load version history', 'err');
        closeModal();
        return;
      }
      if (res.currentVersion !== undefined && res.currentVersion !== null) {
        state.activeFlowVersion = Number(res.currentVersion);
        syncToolbar();
        renderFlowAttributesPanel();
      }
      renderHistoryModalFromPayload(res);
    }).catch(function(err) {
      closeModal();
      showBanner('Failed loading version history: ' + (err && err.message ? err.message : 'network error'), 'err');
    });
  }
})();
'''
}
