library(
    name: "HubFlowBuilderCanvasHistory",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Flow Canvas Diff Viewer, Save Review Modal, and Flow Version History for Hub Flow Builder."
)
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
      rebootPolicy: oldDoc.rebootPolicy || 'default',
      logging: Array.isArray(oldDoc.logging) ? oldDoc.logging.slice().sort() : ['actions','triggers'],
      requiredExpression: oldDoc.requiredExpression || { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] }
    };
    var newSettings = {
      retriggerMode: newDoc.retriggerMode || 'restart',
      rebootPolicy: newDoc.rebootPolicy || 'default',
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
      var rbPolMap = {
        default: 'Global Default',
        resume: 'Resume Saved State',
        resetWaits: 'Clear Waits & Repeats',
        resetAll: 'Clear Waits, Repeats & Local Vars'
      };
      var rbKey = (doc && doc.rebootPolicy) ? String(doc.rebootPolicy) : 'default';
      var rbLbl = rbPolMap[rbKey] || humanizeCamel(rbKey);
      var gateState = req.enabled ? 'Enabled' : 'Disabled';
      var logsArr = Array.isArray(doc.logging) ? doc.logging : ['triggers', 'actions'];
      var logsLbl = logsArr.length > 0 ? logsArr.map(humanizeCamel).join(', ') : 'None';
      var topMeta = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span><strong>Re-Trigger:</strong> ' + esc(retrig) + '</span></div>' +
        '<div class="hfb-sub-line"><span><strong>Reboot Policy:</strong> ' + esc(rbLbl) + '</span></div>' +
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
      return '<div style="font-weight:700;font-size:0.875rem;margin-bottom:2px;">' + esc(n.label || nodeTypeLabel(n.kind, n.type)) + ' <span style="font-weight:600;color:var(--hfb-muted);">(' + esc(nodeTypeLabel(n.kind, n.type)) + ')</span></div>' +
        '<div class="hfb-node-sub">' + renderNodeBodyHtml(n) + '</div>';
    } finally {
      state.suppressLiveInDiff = false;
    }
  }
''' + "\n" + '''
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
          '<div style="color:var(--hfb-muted);font-size:1rem;">' + (diff.hasAnyChange ? 'Canvas node positions adjusted (identical automation logic).' : 'No differences between these two versions.') + '</div>' +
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
          '<span style="font-size:0.875rem;color:var(--hfb-muted);">' + esc(summaryPrefix) + '</span>' +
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
      btnEl.innerHTML = '<i class="fa-regular fa-spinner fa-spin"></i> Saving...';
    }
    state.localSaveInFlight = true;
    state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
    apiPost('/api/flows/save', {
      flowId: state.activeFlowId,
      name: state.activeFlowName,
      document: state.doc
    }).then(function(res) {
      state.localSaveInFlight = false;
      state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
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
      state.promptedExternalModKey = String(state.activeFlowLastModifiedAt || 0) + '_' + String(state.activeFlowVersion || 1);
      if (res.nextScheduleEpoch !== undefined) state.activeFlowNextScheduleEpoch = res.nextScheduleEpoch;
      if (res.nextScheduleLabel !== undefined) state.activeFlowNextScheduleLabel = res.nextScheduleLabel;
      state.lastStatusSig = '';
      if (res.summary && res.summary.flows) state.flows = res.summary.flows;
      setDirty(false);
      closeModal();
      var bElOnSave = document.getElementById('bannerBar');
      if (bElOnSave) bElOnSave.style.display = 'none';
      syncToolbar();
      renderFlowSidebar();
      renderCanvas();
      pollLiveFlowStatus();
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
      ? '<br><br><span style="color:var(--hfb-warn);font-size:0.875rem;">Note: Your current unsaved Canvas edits will be discarded.</span>'
      : '';
    openConfirmModal(
      'Revert Flow to v' + targetVer,
      'Restore <strong>' + esc(entry.name || state.activeFlowName) + ' (v' + targetVer + ')</strong> immediately on the hub and save it as <strong>v' + nextVer + '</strong>?<br><span style="font-size:0.875rem;color:var(--hfb-muted);">All intermediate versions remain in History so you can undo this revert at any time.</span>' + extraWarn,
      'Revert & Save',
      false,
      function() {
        state.localSaveInFlight = true;
        state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
        apiPost('/api/flows/revert', {
          flowId: state.activeFlowId,
          targetVersion: targetVer
        }).then(function(res) {
          state.localSaveInFlight = false;
          state.localSaveEpoch = (state.localSaveEpoch || 0) + 1;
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
      ? '<div style="margin-bottom:10px;padding:9px 12px;border-radius:var(--border-radius,0.5rem);border:1px solid var(--hfb-warn);background:var(--hfb-warn-soft);color:var(--hfb-warn);font-size:0.875rem;display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;">' +
          '<span><i class="fa-regular fa-circle-exclamation"></i> You currently have unsaved edits in the Canvas that are not yet saved as a version.</span>' +
          '<button id="histReviewDirtyBtn" type="button" class="hfb-btn hfb-btn-sm">Review &amp; Save</button>' +
        '</div>'
      : '';

    var rowsHtml = entries.length === 0
      ? '<div style="color:var(--hfb-muted);font-size:1rem;padding:12px 0;">No version history recorded yet for this Flow.</div>'
      : entries.map(function(ent, idx) {
          var vNum = Number(ent.flowVersion || 1);
          var isCur = (vNum === curVer);
          var tsStr = ent.savedAt ? formatDateTimeForHub(ent.savedAt) : '--';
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
      '<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:12px;font-size:0.875rem;color:var(--hfb-muted);">' +
        '<span>Showing <strong>' + entries.length + '</strong> saved version' + (entries.length === 1 ? '' : 's') + ' (newest first &middot; keeps up to ' + maxRet + ' versions).</span>' +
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
    if (!state.activeFlowId || !state.flowHistoryEnabled) return;
    openModal(
      'Version History — ' + state.activeFlowName,
      '<div style="padding:18px 4px;color:var(--hfb-muted);font-size:1rem;"><i class="fa-regular fa-spinner fa-spin"></i> Loading version history...</div>',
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
'''
}
