library(
    name: "HubFlowBuilderCanvasSimulator",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Flow Canvas Interactive Sandbox Simulator Drawer and Step Trace for Hub Flow Builder."
)
String getCanvasJsPart5() {
    return '''
  var simPlayTimer = null;

  function stopSimAutoPlay() {
    if (simPlayTimer) {
      clearTimeout(simPlayTimer);
      simPlayTimer = null;
    }
    if (state.simSession) state.simSession.autoPlaying = false;
  }

  function clearSimCanvasHighlights() {
    state.simulatedIds = {};
    state.simulatedEdges = {};
    state.simStepNums = {};
    state.simCursorId = null;
    state.simWaitingId = null;
  }

  function pauseInteractiveSimulatorUi() {
    stopSimAutoPlay();
    cleanupCanvasPrimeDropdowns(document.getElementById("simulatorBody"));
    var drw = document.getElementById("simulatorDrawer");
    if (drw) drw.style.display = "none";
    if (state.simSession) state.simSession.active = false;
    syncToolbar();
    renderCanvas();
  }

  function closeInteractiveSimulator(silent) {
    stopSimAutoPlay();
    cleanupCanvasPrimeDropdowns(document.getElementById("simulatorBody"));
    var drw = document.getElementById("simulatorDrawer");
    if (drw) drw.style.display = "none";
    state.simSession = null;
    clearSimCanvasHighlights();
    syncToolbar();
    if (!silent) renderCanvas();
  }

  var closeSimBtnEl = document.getElementById("closeSimulatorBtn");
  if (closeSimBtnEl) {
    closeSimBtnEl.onclick = function() { closeInteractiveSimulator(false); };
  }
  var resetSimBtnEl = document.getElementById("simResetAllBtn");
  if (resetSimBtnEl) {
    resetSimBtnEl.onclick = function() { openInteractiveSimulator(true); };
  }

  function openInteractiveSimulator(forceFresh) {
    if (!state.activeFlowId || !state.doc) return;
    stopSimAutoPlay();
    var ins = document.getElementById("inspectorDrawer");
    if (ins) ins.style.display = "none";
    var drw = document.getElementById("simulatorDrawer");
    var bodyEl = document.getElementById("simulatorBody");
    if (!drw || !bodyEl) return;
    drw.style.display = "flex";

    if (!forceFresh && state.simSession && state.simSession.flowId === state.activeFlowId && state.simSession.catalog) {
      state.simSession.active = true;
      syncToolbar();
      if (typeof ensureFlowClearOfRightDrawer === 'function') ensureFlowClearOfRightDrawer();
      simSyncEvaluationOnly();
      return;
    }

    cleanupCanvasPrimeDropdowns(bodyEl);
    bodyEl.innerHTML = '<div style="padding:18px 8px;color:var(--hfb-muted);font-size:0.875rem;"><i class="fa-regular fa-spinner fa-spin"></i> Initializing virtual sandbox from live hub values...</div>';
    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "init",
      doc: state.doc
    }).then(function(res) {
      if (!res || !res.success) {
        showBanner((res && res.error) || "Failed to initialize simulator", "err");
        return;
      }
      clearSimCanvasHighlights();
      var cat = res.catalog || {};
      var env = cat.liveEnv || {};
      state.simSession = {
        active: true,
        flowId: state.activeFlowId,
        catalog: cat,
        sandbox: {
          devices: {},
          localVars: {},
          globalVars: {},
          captures: {},
          triggerContext: null,
          mode: env.mode || state.curMode || "",
          hsmStatus: env.hsmStatus || state.hsmStatus || "disarmed",
          simTime: "",
          simDayOfWeek: 0,
          simPaused: Boolean(env.paused)
        },
        evaluation: res.evaluation || null,
        queue: [],
        repeatStack: [],
        waitingStep: null,
        trace: [],
        lastFromId: null,
        customEvtTarget: "",
        customEvtValue: "",
        secOpen: { trig: true, env: true, attr: true, vars: true, trace: true },
        autoPlaying: false,
        busy: false
      };
      syncToolbar();
      renderCanvas();
      if (typeof ensureFlowClearOfRightDrawer === 'function') ensureFlowClearOfRightDrawer();
      renderSimulatorDrawer();
    }).catch(function(err) {
      showBanner("Simulator error: " + (err && err.message ? err.message : "network error"), "err");
    });
  }

  function findNodeLabelInDoc(nid) {
    if (nid === "__req__") return "Required Expression Gate";
    var hit = ((state.doc && state.doc.nodes) || []).find(function(x) { return x.id === nid; });
    if (!hit) return nid || "";
    return hit.label || nodeTypeLabel(hit.kind, hit.type) || hit.id;
  }

  function findNodeInDoc(nid) {
    return ((state.doc && state.doc.nodes) || []).find(function(x) { return x.id === nid; }) || null;
  }

  function getSimEffectiveAttrVal(row) {
    var sb = state.simSession && state.simSession.sandbox;
    var dBag = sb && sb.devices ? sb.devices[String(row.deviceId)] : null;
    if (dBag && dBag[row.attribute] !== undefined && dBag[row.attribute] !== null) {
      return dBag[row.attribute];
    }
    return row.liveValue !== undefined && row.liveValue !== null ? row.liveValue : "";
  }

  function isSimAttrOverridden(row) {
    var sb = state.simSession && state.simSession.sandbox;
    var dBag = sb && sb.devices ? sb.devices[String(row.deviceId)] : null;
    if (!dBag || dBag[row.attribute] === undefined) return false;
    return String(dBag[row.attribute]) !== String(row.liveValue !== undefined && row.liveValue !== null ? row.liveValue : "");
  }

  function getSimEffectiveVarVal(vRow) {
    var sb = state.simSession && state.simSession.sandbox;
    var bag = (vRow.scope === "global") ? (sb && sb.globalVars) : (sb && sb.localVars);
    if (bag && bag[vRow.name] !== undefined) return bag[vRow.name];
    return vRow.liveValue !== undefined && vRow.liveValue !== null ? vRow.liveValue : "";
  }

  function isSimVarOverridden(vRow) {
    var sb = state.simSession && state.simSession.sandbox;
    var bag = (vRow.scope === "global") ? (sb && sb.globalVars) : (sb && sb.localVars);
    if (!bag || bag[vRow.name] === undefined) return false;
    return String(bag[vRow.name]) !== String(vRow.liveValue !== undefined && vRow.liveValue !== null ? vRow.liveValue : "");
  }

  function simSyncEvaluationOnly(cb) {
    if (!state.simSession || !state.activeFlowId) return;
    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "eval",
      doc: state.doc,
      sandbox: state.simSession.sandbox
    }).then(function(res) {
      if (!res || !res.success || !state.simSession) return;
      state.simSession.evaluation = res.evaluation || state.simSession.evaluation;
      if (state.simSession.waitingStep && state.simSession.waitingStep.type === "waitForConditions") {
        var ne = res.evaluation && res.evaluation.nodeEvaluations ? res.evaluation.nodeEvaluations[state.simSession.waitingStep.nodeId] : null;
        if (ne) {
          state.simSession.waitingStep.conditionPassed = Boolean(ne.passed);
          state.simSession.waitingStep.conditionDetails = ne.details || [];
        }
      }
      renderCanvas();
      renderSimulatorDrawer();
      if (typeof cb === "function") cb(res);
    });
  }

  function pushSimTrace(entry) {
    if (!state.simSession) return;
    var idx = state.simSession.trace.length + 1;
    entry.stepNum = idx;
    state.simSession.trace.push(entry);
    if (entry.nodeId) {
      state.simulatedIds[entry.nodeId] = true;
      if (entry.nodeId !== "__req__") {
        state.simStepNums[entry.nodeId] = idx;
      }
      if (entry.fromNodeId && entry.fromNodeId !== entry.nodeId) {
        state.simulatedEdges[entry.fromNodeId + "->" + entry.nodeId] = true;
      }
    }
  }

  function simStartFromEntry() {
    if (!state.simSession || state.simSession.busy) return;
    stopSimAutoPlay();
    clearSimCanvasHighlights();
    state.simSession.trace = [];
    state.simSession.repeatStack = [];
    state.simSession.waitingStep = null;
    state.simSession.busy = true;

    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "step",
      doc: state.doc,
      nodeId: "__req__",
      sandbox: state.simSession.sandbox
    }).then(function(res) {
      state.simSession.busy = false;
      if (!res || !res.success || !state.simSession) return;
      state.simSession.evaluation = res.evaluation || state.simSession.evaluation;
      var gateStep = res.step || {};
      pushSimTrace({
        nodeId: "__req__",
        kind: "gate",
        label: "Required Expression",
        summary: gateStep.summary || "Checked Required Expression",
        details: gateStep.details || [],
        mutations: []
      });
      if (state.simSession.sandbox.simPaused) {
        pushSimTrace({
          nodeId: "__req__",
          kind: "blocked",
          label: "Flow Paused",
          summary: "Blocked: Simulated Flow State is Paused (switch Flow State to Active below to step through)",
          mutations: []
        });
        state.simSession.queue = [];
        state.simCursorId = null;
        renderCanvas();
        renderSimulatorDrawer();
        return;
      }
      if (gateStep.passed === false) {
        pushSimTrace({
          nodeId: "__req__",
          kind: "blocked",
          label: "Gate Blocked",
          summary: "Stopped at Gate: Required Expression is FALSE under current virtual values",
          mutations: []
        });
        state.simSession.queue = [];
        state.simCursorId = null;
        renderCanvas();
        renderSimulatorDrawer();
        return;
      }
      var trigs = ((state.doc && state.doc.nodes) || []).filter(function(n) { return n.kind === "trigger" && !n.disabled; });
      var entryQ = [];
      var firstTrigId = trigs.length > 0 ? trigs[0].id : null;
      trigs.forEach(function(tn) {
        state.simulatedIds[tn.id] = true;
        ((state.doc && state.doc.edges) || []).forEach(function(e) {
          if (e.from === tn.id && entryQ.indexOf(e.to) === -1) {
            entryQ.push({ nodeId: e.to, fromId: tn.id });
          }
        });
      });
      state.simSession.queue = entryQ;
      state.simCursorId = entryQ.length > 0 ? entryQ[0].nodeId : null;
      state.simSession.lastFromId = entryQ.length > 0 ? entryQ[0].fromId : firstTrigId;
      renderCanvas();
      renderSimulatorDrawer();
    }).catch(function() {
      if (state.simSession) state.simSession.busy = false;
    });
  }
''' + "\n" + '''

  function simFireEventPayload(evtObj, resetRun) {
    if (!state.simSession || state.simSession.busy) return;
    stopSimAutoPlay();
    if (resetRun !== false) {
      clearSimCanvasHighlights();
      state.simSession.trace = [];
      state.simSession.repeatStack = [];
      state.simSession.waitingStep = null;
      state.simSession.queue = [];
    }
    state.simSession.busy = true;
    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "eval",
      doc: state.doc,
      sandbox: state.simSession.sandbox,
      event: evtObj
    }).then(function(res) {
      state.simSession.busy = false;
      if (!res || !res.success || !state.simSession) return;
      state.simSession.sandbox = res.sandbox || state.simSession.sandbox;
      state.simSession.evaluation = res.evaluation || state.simSession.evaluation;

      var reqEv = (res.evaluation && res.evaluation.requiredExpression) || {};
      pushSimTrace({
        nodeId: "__req__",
        kind: "gate",
        label: "Required Expression",
        summary: !reqEv.enabled ? "Gate Disabled (passes)" : ("Required Expression -> " + (reqEv.passed ? "TRUE" : "FALSE")),
        details: reqEv.details || [],
        mutations: res.eventMutations || []
      });

      var matchedQ = [];
      (res.triggerResults || []).forEach(function(tr) {
        if (tr.matched || (evtObj && evtObj.triggerId === tr.id)) {
          pushSimTrace({
            nodeId: tr.id,
            fromNodeId: "__req__",
            kind: tr.wouldFire ? "trigger" : "blocked",
            label: tr.label || tr.id,
            summary: (tr.wouldFire ? "FIRED: " : "DID NOT FIRE: ") + (tr.reason || ""),
            mutations: []
          });
        }
        if (tr.wouldFire && Array.isArray(tr.nextTargets)) {
          tr.nextTargets.forEach(function(nt) {
            if (!matchedQ.some(function(x) { return x.nodeId === nt; })) {
              matchedQ.push({ nodeId: nt, fromId: tr.id });
            }
          });
        }
      });

      if ((res.triggerResults || []).every(function(tr) { return !tr.matched && (!evtObj || evtObj.triggerId !== tr.id); })) {
        pushSimTrace({
          nodeId: null,
          kind: "blocked",
          label: "Event Ignored",
          summary: "No Trigger step matched this simulated event",
          mutations: []
        });
      }

      if (state.simSession.waitingStep && state.simSession.waitingStep.type === "waitForConditions") {
        var wNid = state.simSession.waitingStep.nodeId;
        var ne = res.evaluation && res.evaluation.nodeEvaluations ? res.evaluation.nodeEvaluations[wNid] : null;
        if (ne) {
          state.simSession.waitingStep.conditionPassed = Boolean(ne.passed);
          state.simSession.waitingStep.conditionDetails = ne.details || [];
        }
      } else {
        state.simSession.queue = matchedQ;
        state.simCursorId = matchedQ.length > 0 ? matchedQ[0].nodeId : null;
        state.simWaitingId = null;
      }

      renderCanvas();
      renderSimulatorDrawer();
    }).catch(function() {
      if (state.simSession) state.simSession.busy = false;
    });
  }
''' + "\n" + '''

  function advanceSimQueueAfterStep(curNodeId, nextIds) {
    var ss = state.simSession;
    if (!ss) return;
    var prepended = (nextIds || []).map(function(nid) {
      return { nodeId: nid, fromId: curNodeId };
    });
    ss.queue = prepended.concat(ss.queue);
    while (ss.queue.length === 0 && ss.repeatStack.length > 0) {
      var topRep = ss.repeatStack[ss.repeatStack.length - 1];
      topRep.iteration += 1;
      ss.queue.push({
        nodeId: topRep.nodeId,
        fromId: curNodeId,
        stepOptions: { repeatIteration: topRep.iteration }
      });
      break;
    }
    state.simCursorId = ss.queue.length > 0 ? ss.queue[0].nodeId : null;
  }

  function simStepForward(resumeAction, afterStepCb) {
    var ss = state.simSession;
    if (!ss || ss.busy) return;

    var targetItem = null;
    var stepOpts = {};
    if (ss.waitingStep) {
      if (!resumeAction) {
        if (ss.waitingStep.type === "waitForConditions" && ss.waitingStep.conditionPassed) {
          resumeAction = "fastForward";
        } else {
          return;
        }
      }
      targetItem = { nodeId: ss.waitingStep.nodeId, fromId: ss.waitingStep.fromId };
      stepOpts = { resumeAction: resumeAction };
    } else {
      if (!ss.queue || ss.queue.length === 0) return;
      targetItem = ss.queue.shift();
      stepOpts = targetItem.stepOptions || {};
      if (resumeAction === "exitRepeat") {
        stepOpts.exitRepeat = true;
        ss.repeatStack = ss.repeatStack.filter(function(r) { return r.nodeId !== targetItem.nodeId; });
      }
    }

    ss.busy = true;
    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "step",
      doc: state.doc,
      nodeId: targetItem.nodeId,
      stepOptions: stepOpts,
      sandbox: ss.sandbox
    }).then(function(res) {
      ss.busy = false;
      if (!res || !res.success || !state.simSession) return;
      ss.sandbox = res.sandbox || ss.sandbox;
      ss.evaluation = res.evaluation || ss.evaluation;
      var st = res.step || {};

      if (st.kind === "wait" && st.suspended) {
        ss.waitingStep = {
          nodeId: st.nodeId,
          fromId: targetItem.fromId,
          type: st.type,
          label: st.label,
          summary: st.summary,
          timeoutSeconds: st.timeoutSeconds || 0,
          staysSeconds: st.staysSeconds || 0,
          conditionPassed: st.conditionPassed,
          conditionDetails: st.conditionDetails || [],
          resumeTargets: st.resumeTargets || []
        };
        state.simWaitingId = st.nodeId;
        state.simCursorId = null;
        if (targetItem.fromId) state.simulatedEdges[targetItem.fromId + "->" + st.nodeId] = true;
        pushSimTrace({
          nodeId: st.nodeId,
          fromNodeId: targetItem.fromId,
          kind: "wait",
          label: st.label,
          summary: "PAUSED AT WAIT: " + (st.summary || st.label),
          details: st.conditionDetails || [],
          mutations: []
        });
        stopSimAutoPlay();
        renderCanvas();
        renderSimulatorDrawer();
        if (typeof afterStepCb === "function") afterStepCb(st);
        return;
      }

      ss.waitingStep = null;
      state.simWaitingId = null;

      if (st.isRepeatLoop) {
        var existingRep = ss.repeatStack.find(function(r) { return r.nodeId === st.nodeId; });
        if (!existingRep) {
          ss.repeatStack.push({ nodeId: st.nodeId, iteration: st.repeatIteration || 1, maxIterations: st.maxIterations || 0 });
        } else {
          existingRep.iteration = st.repeatIteration || existingRep.iteration;
        }
      } else if (st.repeatExited) {
        ss.repeatStack = ss.repeatStack.filter(function(r) { return r.nodeId !== st.nodeId; });
      }

      var branchConds = [];
      if (Array.isArray(st.branchDetails)) {
        st.branchDetails.forEach(function(b) {
          branchConds.push({
            passed: Boolean(b.passed),
            summary: (b.label || b.port) + " -> " + (b.passed ? "TRUE" : "FALSE")
          });
        });
      }

      pushSimTrace({
        nodeId: st.nodeId,
        fromNodeId: targetItem.fromId,
        kind: st.kind || "action",
        label: st.label || st.nodeId,
        summary: st.summary || st.label,
        details: branchConds,
        mutations: st.mutations || []
      });

      advanceSimQueueAfterStep(st.nodeId, st.nextTargets || []);
      renderCanvas();
      renderSimulatorDrawer();
      if (typeof afterStepCb === "function") afterStepCb(st);
    }).catch(function() {
      ss.busy = false;
      stopSimAutoPlay();
    });
  }

  function simRunToWait() {
    var ss = state.simSession;
    if (!ss || ss.busy) return;
    stopSimAutoPlay();
    var guard = 0;
    function tick() {
      if (!state.simSession || state.simSession.waitingStep || !state.simSession.queue || state.simSession.queue.length === 0 || guard >= 50) {
        return;
      }
      guard++;
      simStepForward(null, function(st) {
        if (st && !(st.kind === "wait" && st.suspended) && state.simSession && state.simSession.queue.length > 0) {
          tick();
        }
      });
    }
    if ((!ss.queue || ss.queue.length === 0) && !ss.waitingStep) {
      simStartFromEntry();
      setTimeout(tick, 180);
    } else {
      tick();
    }
  }

  function simToggleAutoPlay() {
    var ss = state.simSession;
    if (!ss) return;
    if (ss.autoPlaying) {
      stopSimAutoPlay();
      renderSimulatorDrawer();
      return;
    }
    ss.autoPlaying = true;
    renderSimulatorDrawer();
    function scheduleNext() {
      if (!state.simSession || !state.simSession.autoPlaying) return;
      if (state.simSession.waitingStep || !state.simSession.queue || state.simSession.queue.length === 0) {
        stopSimAutoPlay();
        renderSimulatorDrawer();
        return;
      }
      simStepForward(null, function(st) {
        if (!state.simSession || !state.simSession.autoPlaying) return;
        if (st && st.kind === "wait" && st.suspended) {
          stopSimAutoPlay();
          renderSimulatorDrawer();
          return;
        }
        if (state.simSession.queue && state.simSession.queue.length > 0) {
          simPlayTimer = setTimeout(scheduleNext, 550);
        } else {
          stopSimAutoPlay();
          renderSimulatorDrawer();
        }
      });
    }
    if ((!ss.queue || ss.queue.length === 0) && !ss.waitingStep) {
      simStartFromEntry();
      simPlayTimer = setTimeout(scheduleNext, 550);
    } else {
      scheduleNext();
    }
  }

  function simRunInstantFull() {
    var ss = state.simSession;
    if (!ss || ss.busy) return;
    stopSimAutoPlay();
    ss.busy = true;
    apiPost("/api/flows/simulate", {
      flowId: state.activeFlowId,
      op: "full",
      doc: state.doc,
      sandbox: ss.sandbox
    }).then(function(res) {
      ss.busy = false;
      if (!res || !res.success) return;
      clearSimCanvasHighlights();
      ss.trace = [];
      ss.queue = [];
      ss.waitingStep = null;
      ss.repeatStack = [];
      var req = res.requiredExpression || {};
      pushSimTrace({
        nodeId: "__req__",
        kind: "gate",
        label: "Required Expression",
        summary: "Would execute on trigger: " + (res.wouldExecuteOnTrigger ? "YES" : "NO"),
        details: req.details || [],
        mutations: []
      });
      var prevNid = "__req__";
      (res.simulatedPath || []).forEach(function(s) {
        pushSimTrace({
          nodeId: s.nodeId,
          fromNodeId: prevNid,
          kind: s.kind || "action",
          label: s.label || findNodeLabelInDoc(s.nodeId),
          summary: s.summary || ((s.label || "Decision") + " -> " + (s.selectedPort || "none")),
          details: [],
          mutations: []
        });
        prevNid = s.nodeId;
      });
      renderCanvas();
      renderSimulatorDrawer();
    }).catch(function() {
      ss.busy = false;
    });
  }

  function handleSimNodeClick(nodeId) {
    var ss = state.simSession;
    if (!ss || !ss.active || !nodeId) return;
    state.selectedNodeId = nodeId;
    if (nodeId === "__req__") {
      simStartFromEntry();
      return;
    }
    var n = findNodeInDoc(nodeId);
    if (!n) return;
    if (n.kind === "trigger") {
      var tCat = ((ss.catalog && ss.catalog.triggers) || []).find(function(t) { return t.id === nodeId; });
      var evt = tCat && tCat.defaultEvent ? JSON.parse(JSON.stringify(tCat.defaultEvent)) : { triggerId: nodeId, kind: n.type };
      evt.onlySelectedTrigger = true;
      simFireEventPayload(evt, true);
      return;
    }
    if (state.simWaitingId === nodeId) {
      simStepForward("fastForward");
      return;
    }
    if (state.simCursorId === nodeId) {
      simStepForward(null);
      return;
    }
    stopSimAutoPlay();
    ss.waitingStep = null;
    state.simWaitingId = null;
    ss.queue = [{ nodeId: nodeId, fromId: null }];
    state.simCursorId = nodeId;
    renderCanvas();
    renderSimulatorDrawer();
  }

  function renderSimulatorDrawer() {
    var ss = state.simSession;
    var bodyEl = document.getElementById("simulatorBody");
    if (!ss || !bodyEl) return;
    cleanupCanvasPrimeDropdowns(bodyEl);

    var cat = ss.catalog || {};
    var sb = ss.sandbox || {};
    var env = cat.liveEnv || {};
    var hasCursor = Boolean(state.simCursorId);
    var waitSt = ss.waitingStep;
    var isDone = !hasCursor && !waitSt && ss.trace.length > 0;

    var bannerCls = waitSt ? " is-waiting" : (hasCursor ? " is-cursor" : (isDone ? " is-done" : ""));
    var statusHeadline = "";
    var waitActionBtns = "";

    if (waitSt) {
      statusHeadline = "<div><strong><i class='fa-regular fa-pause' aria-hidden='true'></i> Paused at Wait:</strong> " + esc(waitSt.summary || waitSt.label) + "</div>";
      if (waitSt.type === "waitForConditions") {
        var condOk = Boolean(waitSt.conditionPassed);
        statusHeadline += '<div style="font-size:0.875rem;margin-top:2px;">Condition right now: <strong>' + (condOk ? "TRUE (Ready to continue)" : "FALSE (Adjust attributes below or force)") + "</strong></div>";
        waitActionBtns =
          '<button id="simWaitSatisfyBtn" type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm"><i class="fa-regular fa-forward-step"></i> <span>' + (condOk ? "Condition Met — Step" : "Force Satisfy &amp; Step") + "</span></button>" +
          (waitSt.timeoutSeconds > 0 ? '<button id="simWaitTimeoutBtn" type="button" class="hfb-btn hfb-btn-sm"><i class="fa-regular fa-clock"></i> <span>Simulate Timeout (' + esc(String(waitSt.timeoutSeconds)) + "s)</span></button>" : "");
      } else {
        waitActionBtns = '<button id="simWaitFfBtn" type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm"><i class="fa-regular fa-forward-fast"></i> <span>Fast-Forward Timer &amp; Continue</span></button>';
      }
    } else if (hasCursor) {
      var curNode = findNodeInDoc(state.simCursorId);
      var curKind = curNode ? kindLabel(curNode.kind) : "Step";
      statusHeadline = "<div><strong><i class='fa-regular fa-play' aria-hidden='true'></i> Next Step (" + esc(curKind) + "):</strong> " + esc(findNodeLabelInDoc(state.simCursorId)) + "</div>" +
        '<div style="font-size:0.75rem;color:var(--hfb-muted);">Click <strong>Step</strong> (or click the highlighted card on canvas) to execute in sandbox.</div>';
      if (curNode && curNode.type === "repeatAction" && ss.repeatStack.some(function(r) { return r.nodeId === curNode.id; })) {
        waitActionBtns = '<button id="simExitRepeatBtn" type="button" class="hfb-btn hfb-btn-sm"><i class="fa-regular fa-arrow-right-from-bracket"></i> <span>Exit Repeat Loop</span></button>';
      }
    } else if (isDone) {
      statusHeadline = "<div><strong><i class='fa-regular fa-check' aria-hidden='true'></i> Simulation Path Finished</strong> (" + ss.trace.length + " trace item" + (ss.trace.length === 1 ? "" : "s") + ")</div>" +
        '<div style="font-size:0.75rem;color:var(--hfb-muted);">Fire another trigger, tweak virtual attributes, or click any card on the canvas to jump cursor.</div>';
    } else {
      statusHeadline = "<div><strong>Ready — Dry-Run Sandbox</strong> (Zero real device changes)</div>" +
        '<div style="font-size:0.75rem;color:var(--hfb-muted);">Fire a Trigger below, change virtual attributes, or click any card on the canvas to place the cursor.</div>';
    }

    var editInspectBtn = state.selectedNodeId
      ? '<button id="simOpenInspectorBtn" type="button" class="hfb-btn hfb-btn-sm" title="Switch to Step Inspector for selected card"><i class="fa-regular fa-sliders"></i> <span>Edit Selected</span></button>'
      : "";
''' + "\n" + '''

    var stepDis = (!hasCursor && !waitSt);
    var stepTip = stepDis ? "Fire a Trigger or click Start first to place the simulation cursor" : "Execute next step in virtual sandbox";
    var transportHtml =
      '<div class="hfb-sim-banner' + bannerCls + '">' +
        '<div style="font-size:0.875rem;line-height:1.38;">' + statusHeadline + "</div>" +
        (waitActionBtns ? '<div class="hfb-sim-controls">' + waitActionBtns + "</div>" : "") +
        '<div class="hfb-sim-controls">' +
          '<button id="simStartBtn" type="button" class="hfb-btn hfb-btn-sm" title="Evaluate Gate &amp; queue entry step(s)"><i class="fa-regular fa-rotate-right"></i> <span>Start</span></button>' +
          '<span class="hfb-disabled-tip-wrap' + (stepDis ? ' is-disabled-wrap" title="' + esc(stepTip) + '"' : '"') + '><button id="simStepBtn" type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm"' + (stepDis ? ' disabled' : ' title="' + esc(stepTip) + '"') + '><i class="fa-regular fa-forward-step"></i> <span>Step</span></button></span>' +
          '<button id="simRunWaitBtn" type="button" class="hfb-btn hfb-btn-sm" title="Step forward until next Wait or end"><i class="fa-regular fa-forward"></i> <span>Run to Wait</span></button>' +
          '<button id="simPlayBtn" type="button" class="hfb-btn hfb-btn-sm" title="Animated step-by-step walk"><i class="fa-regular ' + (ss.autoPlaying ? "fa-stop" : "fa-play") + '"></i> <span>' + (ss.autoPlaying ? "Stop" : "Auto-Play") + "</span></button>" +
          '<button id="simFullBtn" type="button" class="hfb-btn hfb-btn-sm" title="Instant full dry-run with virtual values"><i class="fa-regular fa-bolt"></i> <span>Full Path</span></button>' +
          editInspectBtn +
        "</div>" +
      "</div>";

    // Section 1: Triggers & Simulated Events
    var trigs = cat.triggers || [];
    var trigRowsHtml = trigs.length === 0
      ? '<div style="font-size:0.875rem;color:var(--hfb-muted);">No Trigger steps in this flow yet.</div>'
      : trigs.map(function(t) {
          return '<div class="hfb-sim-trig-item">' +
            '<div style="min-width:0;flex:1 1 auto;"><div style="display:flex;align-items:center;gap:6px;min-width:0;"><span style="font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;min-width:0;" title="' + esc(t.label) + '">' + esc(t.label) + '</span>' + (t.disabled ? '<span class="hfb-pill hfb-pill-muted" style="flex-shrink:0;">Disabled</span>' : "") + "</div>" +
            '<div style="font-size:0.75rem;color:var(--hfb-muted);">' + esc(nodeTypeLabel("trigger", t.type)) + (t.staysSeconds > 0 ? " &middot; stays " + t.staysSeconds + "s" : "") + "</div></div>" +
            '<button type="button" class="hfb-btn hfb-btn-primary hfb-btn-sm sim-fire-trig-btn" data-tid="' + esc(t.id) + '"><i class="fa-regular fa-bolt"></i> <span>Fire</span></button>' +
          "</div>";
        }).join("");

    var attrs = cat.attributes || [];
    var customTargetOpts = ['<option value="">-- Select attribute to emit event --</option>'];
    attrs.forEach(function(a, idx) {
      var key = a.deviceId + "::" + a.attribute;
      customTargetOpts.push('<option value="' + esc(key) + '"' + (ss.customEvtTarget === key || (!ss.customEvtTarget && idx === 0) ? " selected" : "") + ">" + esc(a.deviceName + " · " + a.attribute) + "</option>");
    });
    var activeTargetKey = ss.customEvtTarget || (attrs.length > 0 ? (attrs[0].deviceId + "::" + attrs[0].attribute) : "");
    var selAttrRow = attrs.find(function(a) { return (a.deviceId + "::" + a.attribute) === activeTargetKey; }) || null;
    var customValInputHtml = "";
    if (selAttrRow) {
      var curCustomV = ss.customEvtValue !== "" ? ss.customEvtValue : String(getSimEffectiveAttrVal(selAttrRow));
      if (selAttrRow.valueType === "enum" && Array.isArray(selAttrRow.options) && selAttrRow.options.length > 0) {
        var sortedEnum = selAttrRow.options.slice().sort(function(x, y) { return String(x).toLowerCase().localeCompare(String(y).toLowerCase(), "da", { numeric: true, sensitivity: "base" }); });
        customValInputHtml = '<select id="simCustomEvtVal" class="hfb-sim-input">' +
          sortedEnum.map(function(o) { return '<option value="' + esc(o) + '"' + (String(curCustomV) === String(o) ? " selected" : "") + ">" + esc(o) + "</option>"; }).join("") +
        "</select>";
      } else {
        customValInputHtml = '<input id="simCustomEvtVal" type="' + (selAttrRow.valueType === "number" ? "number" : "text") + '" step="any" class="hfb-sim-input" value="' + esc(String(curCustomV)) + '" placeholder="New value">';
      }
    }

    var customEmitHtml = attrs.length > 0
      ? '<div style="margin-top:4px;padding-top:6px;border-top:1px dashed var(--hfb-border);display:flex;flex-direction:column;gap:5px;">' +
          '<div style="font-size:0.75rem;font-weight:600;color:var(--hfb-muted);">Simulate Attribute Change Event</div>' +
          '<select id="simCustomEvtAttr" class="hfb-sim-input">' + customTargetOpts.join("") + "</select>" +
          '<div style="display:grid;grid-template-columns:1fr auto;gap:6px;align-items:center;">' +
            customValInputHtml +
            '<button id="simEmitEvtBtn" type="button" class="hfb-btn hfb-btn-sm"><i class="fa-regular fa-paper-plane"></i> <span>Emit Event</span></button>' +
          "</div>" +
        "</div>"
      : "";

    var trigSecHtml =
      '<div class="hfb-sim-sec">' +
        '<button type="button" class="hfb-sim-sec-hdr" data-sec="trig"><span><i class="fa-regular fa-bolt"></i> Triggers &amp; Events (' + trigs.length + ')</span><i class="fa-regular fa-chevron-' + (ss.secOpen.trig ? "up" : "down") + '"></i></button>' +
        (ss.secOpen.trig ? '<div class="hfb-sim-sec-body">' + trigRowsHtml + customEmitHtml + "</div>" : "") +
      "</div>";

    // Section 2: Virtual Environment (Paused, Mode, HSM, Clock, Day)
    var modeOpts = (cat.modes || []).map(function(m) {
      return '<option value="' + esc(m) + '"' + (sb.mode === m ? " selected" : "") + ">" + esc(m) + "</option>";
    }).join("");
    var hsmOpts = (cat.hsmStatuses || []).map(function(h) {
      return '<option value="' + esc(h) + '"' + (sb.hsmStatus === h ? " selected" : "") + ">" + esc(stateValueLabel(h)) + "</option>";
    }).join("");
    var dayNames = [
      { v: 0, l: "Live Today" }, { v: 1, l: "Monday" }, { v: 2, l: "Tuesday" }, { v: 3, l: "Wednesday" },
      { v: 4, l: "Thursday" }, { v: 5, l: "Friday" }, { v: 6, l: "Saturday" }, { v: 7, l: "Sunday" }
    ];
    var dayOpts = dayNames.map(function(d) {
      return '<option value="' + d.v + '"' + (Number(sb.simDayOfWeek || 0) === d.v ? " selected" : "") + ">" + esc(d.l) + "</option>";
    }).join("");

    var envSecHtml =
      '<div class="hfb-sim-sec">' +
        '<button type="button" class="hfb-sim-sec-hdr" data-sec="env"><span><i class="fa-regular fa-compass"></i> Virtual Environment &amp; Clock</span><i class="fa-regular fa-chevron-' + (ss.secOpen.env ? "up" : "down") + '"></i></button>' +
        (ss.secOpen.env ? (
          '<div class="hfb-sim-sec-body">' +
            '<div class="hfb-sim-row"><div class="hfb-sim-lbl"><span class="hfb-sim-dev">Flow Status</span><span class="hfb-sim-attr">Live: ' + (env.paused ? "Paused" : "Active") + '</span></div>' +
              '<select id="simEnvPaused" class="hfb-sim-input"><option value="false"' + (!sb.simPaused ? " selected" : "") + '>Active</option><option value="true"' + (sb.simPaused ? " selected" : "") + '>Paused</option></select></div>' +
            '<div class="hfb-sim-row"><div class="hfb-sim-lbl"><span class="hfb-sim-dev">Location Mode</span><span class="hfb-sim-attr">Live: ' + esc(env.mode || "-") + '</span></div>' +
              '<select id="simEnvMode" class="hfb-sim-input">' + modeOpts + "</select></div>" +
            '<div class="hfb-sim-row"><div class="hfb-sim-lbl"><span class="hfb-sim-dev">HSM Status</span><span class="hfb-sim-attr">Live: ' + esc(stateValueLabel(env.hsmStatus || "disarmed")) + '</span></div>' +
              '<select id="simEnvHsm" class="hfb-sim-input">' + hsmOpts + "</select></div>" +
            '<div class="hfb-sim-row"><div class="hfb-sim-lbl"><span class="hfb-sim-dev">Simulated Clock</span><span class="hfb-sim-attr">Live ' + esc(env.clock || "") + " &middot; SR " + esc(env.sunrise || "") + " &middot; SS " + esc(env.sunset || "") + (sb.simTime ? ' <span id="simClearTimeBtn" class="hfb-sim-tag" title="Reset to live hub clock">SIM <i class="fa-regular fa-xmark" aria-hidden="true"></i></span>' : "") + "</span></div>" +
              '<input id="simEnvTime" type="time" class="hfb-sim-input" value="' + esc(sb.simTime || env.clock || "") + '"></div>' +
            '<div class="hfb-sim-row"><div class="hfb-sim-lbl"><span class="hfb-sim-dev">Day of Week</span></div>' +
              '<select id="simEnvDow" class="hfb-sim-input">' + dayOpts + "</select></div>" +
          "</div>"
        ) : "") +
      "</div>";

    // Section 3: Virtual Device Attributes (A-Z)
    var attrRowsHtml = attrs.length === 0
      ? '<div style="font-size:0.875rem;color:var(--hfb-muted);">No device attributes referenced in this flow.</div>'
      : attrs.map(function(r) {
          var eff = getSimEffectiveAttrVal(r);
          var isOv = isSimAttrOverridden(r);
          var simBadge = isOv ? '<span class="hfb-sim-tag sim-reset-attr" data-did="' + esc(r.deviceId) + '" data-attr="' + esc(r.attribute) + '" title="Click to revert to live value (' + esc(String(r.liveValue)) + ')">SIM <i class="fa-regular fa-xmark" aria-hidden="true"></i></span>' : "";
          var ctrl = "";
          if (r.valueType === "enum" && Array.isArray(r.options) && r.options.length > 0) {
            var optsList = r.options.slice().sort(function(x, y) { return String(x).toLowerCase().localeCompare(String(y).toLowerCase(), "da", { numeric: true, sensitivity: "base" }); });
            if (eff !== "" && optsList.indexOf(String(eff)) === -1) optsList.unshift(String(eff));
            ctrl = '<select class="hfb-sim-input sim-attr-ctrl" data-did="' + esc(r.deviceId) + '" data-attr="' + esc(r.attribute) + '">' +
              optsList.map(function(o) { return '<option value="' + esc(o) + '"' + (String(eff) === String(o) ? " selected" : "") + ">" + esc(o) + "</option>"; }).join("") +
            "</select>";
          } else {
            ctrl = '<input type="' + (r.valueType === "number" ? "number" : "text") + '" step="any" class="hfb-sim-input sim-attr-ctrl" data-did="' + esc(r.deviceId) + '" data-attr="' + esc(r.attribute) + '" data-vtype="' + esc(r.valueType) + '" value="' + esc(String(eff)) + '">';
          }
          return '<div class="hfb-sim-row">' +
            '<div class="hfb-sim-lbl"><span class="hfb-sim-dev" title="' + esc(r.deviceName) + '">' + esc(r.deviceName) + '</span>' +
            '<span class="hfb-sim-attr">' + esc(r.attribute + (r.unit ? " (" + r.unit + ")" : "")) + " &middot; live: " + esc(String(r.liveValue !== null && r.liveValue !== undefined ? r.liveValue : "-")) + " " + simBadge + "</span></div>" +
            ctrl +
          "</div>";
        }).join("");

    var attrSecHtml =
      '<div class="hfb-sim-sec">' +
        '<button type="button" class="hfb-sim-sec-hdr" data-sec="attr"><span><i class="fa-regular fa-microchip"></i> Device Attributes (' + attrs.length + ')</span><i class="fa-regular fa-chevron-' + (ss.secOpen.attr ? "up" : "down") + '"></i></button>' +
        (ss.secOpen.attr ? '<div class="hfb-sim-sec-body">' + attrRowsHtml + "</div>" : "") +
      "</div>";

    // Section 4: Virtual Variables (A-Z)
    var vars = cat.variables || [];
    var varsSecHtml = "";
    if (vars.length > 0) {
      var varRowsHtml = vars.map(function(v) {
        var effV = getSimEffectiveVarVal(v);
        var isOv = isSimVarOverridden(v);
        var simBadge = isOv ? '<span class="hfb-sim-tag sim-reset-var" data-scope="' + esc(v.scope) + '" data-vname="' + esc(v.name) + '" title="Revert to live value">SIM <i class="fa-regular fa-xmark" aria-hidden="true"></i></span>' : "";
        var ctrl = "";
        if (v.type === "boolean") {
          var bStr = String(effV).toLowerCase() === "true" ? "true" : "false";
          ctrl = '<select class="hfb-sim-input sim-var-ctrl" data-scope="' + esc(v.scope) + '" data-vname="' + esc(v.name) + '" data-vtype="boolean">' +
            '<option value="false"' + (bStr === "false" ? " selected" : "") + '>false</option>' +
            '<option value="true"' + (bStr === "true" ? " selected" : "") + '>true</option></select>';
        } else {
          ctrl = '<input type="' + (v.type === "number" ? "number" : "text") + '" step="any" class="hfb-sim-input sim-var-ctrl" data-scope="' + esc(v.scope) + '" data-vname="' + esc(v.name) + '" data-vtype="' + esc(v.type) + '" value="' + esc(String(effV)) + '">';
        }
        return '<div class="hfb-sim-row">' +
          '<div class="hfb-sim-lbl"><span class="hfb-sim-dev">%' + esc(v.name) + '%</span>' +
          '<span class="hfb-sim-attr">' + esc(v.scope === "global" ? "Hub Variable" : "Local Variable") + " (" + esc(v.type) + ") " + simBadge + "</span></div>" +
          ctrl +
        "</div>";
      }).join("");
      varsSecHtml =
        '<div class="hfb-sim-sec">' +
          '<button type="button" class="hfb-sim-sec-hdr" data-sec="vars"><span><i class="fa-regular fa-brackets-curly"></i> Variables (' + vars.length + ')</span><i class="fa-regular fa-chevron-' + (ss.secOpen.vars ? "up" : "down") + '"></i></button>' +
          (ss.secOpen.vars ? '<div class="hfb-sim-sec-body">' + varRowsHtml + "</div>" : "") +
        "</div>";
    }

    // Section 5: Interactive Step-by-Step Execution Trace
    var traceItemsHtml = ss.trace.length === 0
      ? '<div style="font-size:0.875rem;color:var(--hfb-muted);">No steps simulated yet. Fire a Trigger or click <strong>Start</strong> / <strong>Step</strong> above.</div>'
      : ss.trace.map(function(t) {
          var pillCls = t.kind === "blocked" ? "hfb-pill-err" : (t.kind === "wait" ? "hfb-pill-warn" : (t.kind === "decision" ? "hfb-pill-info" : "hfb-pill-ok"));
          var muts = (t.mutations || []).map(function(m) {
            return '<div class="hfb-sim-mut"><i class="fa-regular fa-arrow-turn-down-right"></i> <span>' + esc(m.summary || "") + "</span></div>";
          }).join("");
          var conds = (t.details || []).map(function(d) {
            return '<div class="hfb-sim-cond">' + (d.passed ? "<i class='fa-regular fa-check' aria-hidden='true'></i> " : "<i class='fa-regular fa-xmark' aria-hidden='true'></i> ") + esc(d.summary || "") + "</div>";
          }).join("");
          return '<div class="hfb-sim-trace-item" data-nid="' + esc(t.nodeId || "") + '">' +
            '<div style="display:flex;align-items:center;justify-content:space-between;gap:6px;">' +
              '<span style="font-weight:700;">#' + t.stepNum + " &middot; " + esc(t.label || t.kind) + '</span>' +
              '<span class="hfb-pill ' + pillCls + '">' + esc(String(t.kind || "step").toUpperCase()) + "</span>" +
            "</div>" +
            '<div style="color:var(--hfb-text);line-height:1.35;">' + esc(t.summary || "") + "</div>" +
            conds + muts +
          "</div>";
        }).join("");

    var traceSecHtml =
      '<div class="hfb-sim-sec">' +
        '<button type="button" class="hfb-sim-sec-hdr" data-sec="trace"><span><i class="fa-regular fa-list-check"></i> Step Execution Trace (' + ss.trace.length + ')</span><i class="fa-regular fa-chevron-' + (ss.secOpen.trace ? "up" : "down") + '"></i></button>' +
        (ss.secOpen.trace ? '<div class="hfb-sim-sec-body"><div class="hfb-sim-trace-list">' + traceItemsHtml + "</div></div>" : "") +
      "</div>";

    bodyEl.innerHTML = transportHtml + trigSecHtml + envSecHtml + attrSecHtml + varsSecHtml + traceSecHtml;
''' + "\n" + '''
    // Bind events
    var byId = function(id) { return document.getElementById(id); };
    if (byId("simStartBtn")) byId("simStartBtn").onclick = simStartFromEntry;
    if (byId("simStepBtn")) byId("simStepBtn").onclick = function() { simStepForward(null); };
    if (byId("simRunWaitBtn")) byId("simRunWaitBtn").onclick = simRunToWait;
    if (byId("simPlayBtn")) byId("simPlayBtn").onclick = simToggleAutoPlay;
    if (byId("simFullBtn")) byId("simFullBtn").onclick = simRunInstantFull;
    if (byId("simWaitFfBtn")) byId("simWaitFfBtn").onclick = function() { simStepForward("fastForward"); };
    if (byId("simWaitSatisfyBtn")) byId("simWaitSatisfyBtn").onclick = function() { simStepForward("fastForward"); };
    if (byId("simWaitTimeoutBtn")) byId("simWaitTimeoutBtn").onclick = function() { simStepForward("timeout"); };
    if (byId("simExitRepeatBtn")) byId("simExitRepeatBtn").onclick = function() { simStepForward("exitRepeat"); };
    if (byId("simOpenInspectorBtn")) {
      byId("simOpenInspectorBtn").onclick = function() {
        if (state.selectedNodeId) openInspector(state.selectedNodeId);
      };
    }

    bodyEl.querySelectorAll(".hfb-sim-sec-hdr").forEach(function(hdr) {
      hdr.onclick = function() {
        var sec = hdr.getAttribute("data-sec");
        if (sec && state.simSession) {
          state.simSession.secOpen[sec] = !state.simSession.secOpen[sec];
          renderSimulatorDrawer();
        }
      };
    });

    bodyEl.querySelectorAll(".sim-fire-trig-btn").forEach(function(btn) {
      btn.onclick = function() {
        var tid = btn.getAttribute("data-tid");
        var tItem = (cat.triggers || []).find(function(x) { return x.id === tid; });
        var evt = tItem && tItem.defaultEvent ? JSON.parse(JSON.stringify(tItem.defaultEvent)) : { triggerId: tid };
        simFireEventPayload(evt, true);
      };
    });

    if (byId("simCustomEvtAttr")) {
      byId("simCustomEvtAttr").onchange = function(ev) {
        ss.customEvtTarget = ev.target.value;
        ss.customEvtValue = "";
        renderSimulatorDrawer();
      };
    }
    if (byId("simCustomEvtVal")) {
      byId("simCustomEvtVal").onchange = function(ev) { ss.customEvtValue = ev.target.value; };
      byId("simCustomEvtVal").oninput = function(ev) { ss.customEvtValue = ev.target.value; };
    }
    if (byId("simEmitEvtBtn")) {
      byId("simEmitEvtBtn").onclick = function() {
        var key = byId("simCustomEvtAttr") ? byId("simCustomEvtAttr").value : activeTargetKey;
        var valEl = byId("simCustomEvtVal");
        if (!key || !valEl) return;
        var parts = key.split("::");
        var rawV = valEl.value;
        ss.customEvtTarget = key;
        ss.customEvtValue = rawV;
        simFireEventPayload({
          kind: "device",
          deviceId: parts[0],
          attribute: parts[1],
          value: (selAttrRow && selAttrRow.valueType === "number" && rawV !== "" && !isNaN(Number(rawV))) ? Number(rawV) : rawV
        }, !ss.waitingStep);
      };
    }

    if (byId("simEnvPaused")) {
      byId("simEnvPaused").onchange = function(ev) {
        sb.simPaused = (ev.target.value === "true");
        simSyncEvaluationOnly();
      };
    }
    if (byId("simEnvMode")) {
      byId("simEnvMode").onchange = function(ev) {
        sb.mode = ev.target.value;
        simSyncEvaluationOnly();
      };
    }
    if (byId("simEnvHsm")) {
      byId("simEnvHsm").onchange = function(ev) {
        sb.hsmStatus = ev.target.value;
        simSyncEvaluationOnly();
      };
    }
    if (byId("simEnvTime")) {
      byId("simEnvTime").onchange = function(ev) {
        sb.simTime = ev.target.value || "";
        simSyncEvaluationOnly();
      };
    }
    if (byId("simClearTimeBtn")) {
      byId("simClearTimeBtn").onclick = function() {
        sb.simTime = "";
        simSyncEvaluationOnly();
      };
    }
    if (byId("simEnvDow")) {
      byId("simEnvDow").onchange = function(ev) {
        sb.simDayOfWeek = Number(ev.target.value || 0);
        simSyncEvaluationOnly();
      };
    }

    bodyEl.querySelectorAll(".sim-attr-ctrl").forEach(function(el) {
      el.onchange = function() {
        var dId = el.getAttribute("data-did");
        var attr = el.getAttribute("data-attr");
        var vt = el.getAttribute("data-vtype");
        var val = (vt === "number" && el.value !== "" && !isNaN(Number(el.value))) ? Number(el.value) : el.value;
        if (!sb.devices[dId]) sb.devices[dId] = {};
        sb.devices[dId][attr] = val;
        simSyncEvaluationOnly();
      };
    });

    bodyEl.querySelectorAll(".sim-reset-attr").forEach(function(tag) {
      tag.onclick = function() {
        var dId = tag.getAttribute("data-did");
        var attr = tag.getAttribute("data-attr");
        if (sb.devices[dId]) {
          delete sb.devices[dId][attr];
          if (Object.keys(sb.devices[dId]).length === 0) delete sb.devices[dId];
        }
        simSyncEvaluationOnly();
      };
    });

    bodyEl.querySelectorAll(".sim-var-ctrl").forEach(function(el) {
      el.onchange = function() {
        var sc = el.getAttribute("data-scope");
        var nm = el.getAttribute("data-vname");
        var vt = el.getAttribute("data-vtype");
        var val = el.value;
        if (vt === "boolean") val = (val === "true");
        else if (vt === "number" && val !== "" && !isNaN(Number(val))) val = Number(val);
        var bag = sc === "global" ? sb.globalVars : sb.localVars;
        bag[nm] = val;
        simSyncEvaluationOnly();
      };
    });

    bodyEl.querySelectorAll(".sim-reset-var").forEach(function(tag) {
      tag.onclick = function() {
        var sc = tag.getAttribute("data-scope");
        var nm = tag.getAttribute("data-vname");
        var bag = sc === "global" ? sb.globalVars : sb.localVars;
        delete bag[nm];
        simSyncEvaluationOnly();
      };
    });

    bodyEl.querySelectorAll(".hfb-sim-trace-item").forEach(function(item) {
      item.onclick = function() {
        var nid = item.getAttribute("data-nid");
        if (nid) {
          state.selectedNodeId = nid;
          renderCanvas();
        }
      };
    });
    initCanvasPrimeDropdowns(bodyEl);
    initCanvasPrimeSwitches(bodyEl);
  }
})();
'''
}
