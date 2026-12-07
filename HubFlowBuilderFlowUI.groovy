library(
    name: "HubFlowBuilderFlowUI",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Child Flow Overview Page (childFlowPage), KPI Status Toggle, Read-Only Diagram Embed, and Full-Width Attributes Card for Hub Flow Builder Flow."
)
Map childFlowPage() {
    dynamicPage(name: "childFlowPage", title: "", install: true, uninstall: true) {
        section {
            paragraph renderChildFlowOverviewHtml()
        }
    }
}

Map collectChildFlowAttributeUsage(Map doc) {
    Set<Long> devIdSet = collectReferencedDeviceIds(doc)
    List<Map> devEntries = []
    devIdSet.each { Long dId ->
        def dev = resolveDevice(dId)
        String dName = (dev != null ? (dev.displayName ?: dev.label ?: dev.name ?: "Device #${dId}") : "Device #${dId}").toString()
        devEntries << [id: dId, name: dName]
    }
    devEntries.sort { Map a, Map b -> (a.name as String).toLowerCase() <=> (b.name as String).toLowerCase() ?: ((a.id as Long) <=> (b.id as Long)) }

    Set<String> localNames = new LinkedHashSet<String>()
    Set<String> globalNames = new LinkedHashSet<String>()
    getLocalVarDefs(doc).each { Map v ->
        String nm = (v.name ?: "").toString().trim()
        if (nm) localNames.add(nm)
    }
    collectReferencedHubVars(doc).each { String hv ->
        String nm = (hv ?: "").toString().trim()
        if (nm) globalNames.add(nm)
    }
    Closure addRefStr = { def raw ->
        if (!raw) return
        String s = raw.toString().trim()
        if (!s) return
        int idx = s.indexOf(":")
        if (idx > 0) {
            String sc = s.substring(0, idx).toLowerCase()
            String nm = s.substring(idx + 1).trim()
            if (nm) {
                if (sc == "global") globalNames.add(nm)
                else localNames.add(nm)
            }
        } else {
            localNames.add(s)
        }
    }
    Closure scanMsgTokens = { def txt ->
        if (!txt) return
        def m = (txt.toString() =~ /%([^%]+)%/)
        while (m.find()) {
            String tok = (m.group(1) ?: "").toString().trim()
            if (!tok || (tok.toLowerCase() in ["device", "value", "date", "time", "now", "lowbatterysummary", "inactivedevicessummary"])) continue
            if (tok.toLowerCase().startsWith("global.") || tok.toLowerCase().startsWith("global:")) {
                String gNm = tok.substring(7).trim()
                if (gNm) globalNames.add(gNm)
            } else if (tok.toLowerCase().startsWith("local.") || tok.toLowerCase().startsWith("local:")) {
                String lNm = tok.substring(6).trim()
                if (lNm) localNames.add(lNm)
            } else if (localNames.any { it.equalsIgnoreCase(tok) }) {
                localNames.add(tok)
            } else {
                globalNames.add(tok)
            }
        }
    }

    Map<Long, String> modeNameById = [:]
    try {
        (parent?.buildModesCatalog() ?: []).each { Map m ->
            if (m.id != null) modeNameById[m.id as Long] = (m.name ?: "Mode #${m.id}").toString()
        }
    } catch (Exception ignored) {}

    Map<String, String> hsmStatusLabels = [
        armedAway : "Armed Away",
        armAway   : "Arm Away",
        armedHome : "Armed Home",
        armHome   : "Arm Home",
        armedNight: "Armed Night",
        armNight  : "Arm Night",
        disarmed  : "Disarmed",
        disarm    : "Disarm",
        disarmAll : "Disarm All",
        allDisarmed: "All Disarmed",
        armRules  : "Arm HSM Rules",
        disarmRules: "Disarm HSM Rules",
        cancelAlerts: "Cancel Alerts"
    ]
    Set<String> modeHsmSet = new LinkedHashSet<String>()
    Closure addModeRef = { def raw ->
        if (raw == null) return
        String s = raw.toString().trim()
        if (!s) return
        if (s.isLong() && modeNameById.containsKey(s.toLong())) {
            modeHsmSet.add("Mode: ${modeNameById[s.toLong()]}" as String)
        } else {
            modeHsmSet.add("Mode: ${s}" as String)
        }
    }
    Closure addHsmRef = { String prefix, def raw ->
        if (raw == null) return
        String s = raw.toString().trim()
        if (!s) return
        String lbl = hsmStatusLabels[s] ?: s.replaceAll(/([a-z])([A-Z])/, '$1 $2').capitalize()
        modeHsmSet.add("${prefix}: ${lbl}" as String)
    }

    Closure inspectCond = { def cObj ->
        if (!(cObj instanceof Map)) return
        Map c = (Map) cObj
        String cType = (c.type ?: "").toString()
        Map cfg = (c.config instanceof Map) ? (Map) c.config : c
        if (cType == "variable") {
            String vNm = (cfg.varName ?: "").toString().trim()
            if (vNm) {
                if ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) globalNames.add(vNm)
                else localNames.add(vNm)
            }
            if (cfg.compareSource == "variable") {
                String cNm = (cfg.compareVarName ?: "").toString().trim()
                if (cNm) {
                    if ((cfg.compareScope ?: "local").toString().equalsIgnoreCase("global")) globalNames.add(cNm)
                    else localNames.add(cNm)
                }
            }
        } else if (cType == "systemMode") {
            List arr = (cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty()) ? (List) cfg.modeIds : ((cfg.modes instanceof List) ? (List) cfg.modes : [])
            arr.each { addModeRef(it) }
        } else if (cType == "hsmStatus") {
            List arr = (cfg.statuses instanceof List) ? (List) cfg.statuses : (cfg.status != null ? [cfg.status] : [])
            arr.each { addHsmRef("HSM", it) }
        } else if (cType == "hsmAlert") {
            List arr = (cfg.alerts instanceof List) ? (List) cfg.alerts : (cfg.alert != null ? [cfg.alert] : [])
            arr.each { addHsmRef("HSM Alert", it) }
        }
        addRefStr(cfg.valueVar)
    }

    Closure inspectNodeCfg
    inspectNodeCfg = { String kind, String type, Map cfg ->
        if (cfg == null) return
        if (kind == "trigger") {
            if (type == "variable") {
                String vNm = (cfg.varName ?: "").toString().trim()
                if (vNm) globalNames.add(vNm)
                if (cfg.compareSource == "variable") {
                    String cNm = (cfg.compareVarName ?: "").toString().trim()
                    if (cNm) {
                        if ((cfg.compareScope ?: "local").toString().equalsIgnoreCase("global")) globalNames.add(cNm)
                        else localNames.add(cNm)
                    }
                }
            } else if (type == "systemMode") {
                List arr = (cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty()) ? (List) cfg.modeIds : ((cfg.modes instanceof List) ? (List) cfg.modes : [])
                arr.each { addModeRef(it) }
                List fArr = (cfg.fromModeIds instanceof List && !((List) cfg.fromModeIds).isEmpty()) ? (List) cfg.fromModeIds : ((cfg.fromModes instanceof List) ? (List) cfg.fromModes : [])
                fArr.each { addModeRef(it) }
            } else if (type == "hsmStatus") {
                List arr = (cfg.statuses instanceof List) ? (List) cfg.statuses : (cfg.status != null ? [cfg.status] : [])
                arr.each { addHsmRef("HSM", it) }
            } else if (type == "timeOfDay") {
                String tVar = (cfg.timeVariable ?: "").toString().trim()
                if (tVar) globalNames.add(tVar)
            } else if (type == "hsmAlert") {
                List arr = (cfg.alerts instanceof List) ? (List) cfg.alerts : (cfg.alert != null ? [cfg.alert] : [])
                arr.each { addHsmRef("HSM Alert", it) }
            }
        } else if (kind == "wait" && type == "waitUntilTime") {
            String wVar = (cfg.timeVariable ?: "").toString().trim()
            if (wVar) globalNames.add(wVar)
        } else if (kind == "action") {
            if (type == "setVariable") {
                String vNm = (cfg.varName ?: "").toString().trim()
                if (vNm) {
                    if ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) globalNames.add(vNm)
                    else localNames.add(vNm)
                }
                if (cfg.operation == "fromVariable") {
                    String sNm = (cfg.sourceVarName ?: "").toString().trim()
                    if (sNm) {
                        if ((cfg.sourceScope ?: "local").toString().equalsIgnoreCase("global")) globalNames.add(sNm)
                        else localNames.add(sNm)
                    }
                }
                scanMsgTokens(cfg.value)
            } else if (type == "setMode") {
                if (cfg.exitAway == true) modeHsmSet.add("Mode: Exit Away")
                else addModeRef((cfg.modeId != null && cfg.modeId.toString().trim() != "") ? cfg.modeId : cfg.modeName)
            } else if (type == "setHsm") {
                addHsmRef("HSM", cfg.operation ?: "disarm")
            }
        }
        ["levelVar", "positionVar", "volumeVar", "ctVar", "deltaVar", "valueVar", "secondsVar", "heatingSetpointVar", "coolingSetpointVar"].each { String rk ->
            addRefStr(cfg[rk])
        }
        scanMsgTokens(cfg.message)
    }

    if (doc?.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, inspectCond)
    }
    ((doc?.nodes instanceof List) ? (List) doc.nodes : []).each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        inspectNodeCfg((n.kind ?: "").toString(), (n.type ?: "").toString(), cfg)
        walkConditionGroupItems(cfg, inspectCond)
        if (cfg.branches instanceof List) {
            ((List) cfg.branches).each { def bObj ->
                if (bObj instanceof Map) walkConditionGroupItems((Map) bObj, inspectCond)
            }
        }
        if (cfg.action instanceof Map) {
            inspectNodeCfg("action", (cfg.action.type ?: "").toString(), (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:])
        }
        if (cfg.actions instanceof List) {
            ((List) cfg.actions).each { def ao ->
                if (ao instanceof Map) inspectNodeCfg("action", (ao.type ?: "").toString(), (ao.config instanceof Map) ? (Map) ao.config : [:])
            }
        }
        if (cfg.stopWhen instanceof Map) {
            walkConditionGroupItems((Map) cfg.stopWhen, inspectCond)
        }
    }

    List<Map> varEntries = []
    localNames.each { String nm -> varEntries << [scope: "local", name: nm, label: "Local: ${nm}" as String] }
    globalNames.each { String nm -> varEntries << [scope: "global", name: nm, label: "Global: ${nm}" as String] }
    varEntries.sort { Map a, Map b ->
        ("${a.name}_${a.scope}".toLowerCase()) <=> ("${b.name}_${b.scope}".toLowerCase())
    }

    List<String> modeHsmList = new ArrayList<String>(modeHsmSet).sort { String a, String b -> a.toLowerCase() <=> b.toLowerCase() }
    List<Map> outgoing = collectOutgoingFlowLinks(doc)
    List<Map> linkedFlows = (parent?.getLinkedFlowsForChild(app?.id as Long, outgoing) ?: [])

    return [
        devices    : devEntries,
        variables  : varEntries,
        modesAndHsm: modeHsmList,
        linkedFlows: linkedFlows
    ]
}

String renderChildFlowOverviewHtml() {
    String editorUrl = parent?.getFlowCanvasUrl(app.id as Long) ?: "#"
    String embedUrl = parent?.getFlowCanvasEmbedUrl(app.id as Long) ?: "#"
    String pauseApiUrl = parent?.getFlowPauseApiUrl() ?: ""
    String statusApiUrl = parent?.getFlowStatusApiUrl(app.id as Long) ?: ""
    Long parentAppId = parent?.getParentAppId()
    String parentMainUrl = parent?.getParentMainPageUrl() ?: ""
    String headLinks = parent?.getSharedBootstrapHeadLinks() ?: '<meta name="referrer" content="same-origin"><link rel="stylesheet" href="/ui2/css/vue-hub2.min.css">'
    String sharedCss = parent?.getSharedCssBlock() ?: ""
    String sharedJs = parent?.getSharedJsPrelude() ?: ""

    Map doc = getFlowDocument()
    Boolean paused = isFlowPaused()
    Boolean reqEnabled = isReqExprEnabled(doc)
    Boolean reqState = reqEnabled ? evaluateRequiredExpressionCurrent(doc, true) : true
    List waits = getPendingWaitsList()
    int activeRepeatCnt = (state.activeRepeats instanceof Map) ? ((Map) state.activeRepeats).size() : 0
    List trace = getRecentTraceList()

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    int nodeCount = nodes.size()
    int triggerCount = nodes.count { it instanceof Map && it.kind == "trigger" } as int
    int actionCount = nodes.count { it instanceof Map && it.kind == "action" } as int
    int logicCount = nodes.count { it instanceof Map && (it.kind == "wait" || it.kind == "decision") } as int

    String retrigRaw = (doc.retriggerMode ?: "restart").toString()
    String retrigVerbose = (retrigRaw == "ignore") ? "Ignore While Running" : ((retrigRaw == "parallel") ? "Allow Parallel" : "Restart & Cancel Waits")
    String retrigShort = (retrigRaw == "ignore") ? "Ignore Re-Triggers" : ((retrigRaw == "parallel") ? "Parallel" : "Restart")

    String statusHeadline = paused ? "Paused" : "Active"
    String statusBtnTitle = paused ? "Paused - click to Resume" : "Active - click to Pause"
    String statusBtnCls = paused ? "is-paused" : "is-active"
    String statusBtnIcon = paused ? "fa-pause" : "fa-play"

    String gateHeadline = !reqEnabled ? "Disabled" : (reqState ? "TRUE" : "FALSE")
    String gateIconWrap = !reqEnabled
        ? "flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"
        : (reqState
            ? "flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem reliability-healthy-icon"
            : "flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-warning")
    String gateIconGlyph = !reqEnabled ? "fa-shield" : "fa-shield-halved"

    int flowVer = resolveFlowVersion()
    String originStr = resolveFlowOrigin(doc)
    Long createdTs = resolveFlowCreatedAt(doc)
    Long modifiedTs = resolveLastModifiedAt(doc)
    Long lastTrigTs = resolveLastTriggeredAt()
    Long runCnt = resolveRunCount()
    String createdStr = createdTs ? formatTs(createdTs) : "--"
    String updatedStr = modifiedTs ? formatTs(modifiedTs) : "--"
    String lastTraceStr = (!trace.isEmpty() && trace[0]?.ts) ? formatTs(trace[0].ts as Long) : "No events yet"
    String trigRunsStr = "${lastTrigTs ? formatTs(lastTrigTs) : 'Never'} · ${runCnt} run${runCnt == 1L ? '' : 's'}"

    long nowMs = now()
    String waitSummary = "0 active waits"
    if (!waits.isEmpty()) {
        Map firstW = (waits[0] instanceof Map) ? (Map) waits[0] : [:]
        Long due = (firstW.resumeEpoch ?: firstW.holdDeadlineEpoch ?: firstW.timeoutEpoch) as Long
        Integer remSec = (due != null) ? Math.max((int) Math.ceil((due - nowMs) / 1000.0d), 0) : null
        waitSummary = "${waits.size()} waiting${remSec != null ? ' (' + remSec + 's)' : ''}"
    }
    if (activeRepeatCnt > 0) {
        waitSummary += " · ${activeRepeatCnt} repeat${activeRepeatCnt == 1 ? '' : 's'}"
    }
    String retrigWaitsStr = "${retrigShort} · ${waitSummary}"

    Map schedSummary = computeScheduleSummary(doc)
    List<String> cfgSchedList = (schedSummary.configuredSchedules instanceof List) ? (List<String>) schedSummary.configuredSchedules : []
    String activeSchedStr = "None"
    if (schedSummary.nextEpoch != null) {
        String nxtLbl = (schedSummary.nextLabel ?: "").toString().trim()
        activeSchedStr = "${nxtLbl ? nxtLbl + ' · ' : ''}${formatTs(schedSummary.nextEpoch as Long)}"
    } else if (!cfgSchedList.isEmpty()) {
        activeSchedStr = cfgSchedList.join(", ")
    }
    String pausedSchedStr = cfgSchedList.isEmpty() ? "None" : "${cfgSchedList.join(', ')} (Paused)"
    String schedDisplayStr = paused ? pausedSchedStr : activeSchedStr

    Map attrUsage = collectChildFlowAttributeUsage(doc)
    List<Map> attrDevs = (List<Map>) attrUsage.devices
    List<Map> attrVars = (List<Map>) attrUsage.variables
    List<String> attrModesHsm = (List<String>) attrUsage.modesAndHsm
    List<Map> attrLinks = (List<Map>) attrUsage.linkedFlows

    String mutedNoneHtml = '<span class="rc-attr-none">None</span>'
    String attrDevsHtml = attrDevs.isEmpty()
        ? mutedNoneHtml
        : '<div class="rc-attr-chips">' + attrDevs.collect { Map d ->
            """<a href="/device/edit/${d.id}" target="_blank" class="rc-attr-chip" title="Open ${escapeHtml(d.name as String)} (#${d.id})">${escapeHtml(d.name as String)}</a>"""
        }.join("") + '</div>'

    String attrVarsHtml = attrVars.isEmpty()
        ? mutedNoneHtml
        : '<div class="rc-attr-chips">' + attrVars.collect { Map v ->
            """<span class="rc-attr-chip">${escapeHtml(v.label as String)}</span>"""
        }.join("") + '</div>'

    String attrModesHtml = attrModesHsm.isEmpty()
        ? mutedNoneHtml
        : '<div class="rc-attr-chips">' + attrModesHsm.collect { String mh ->
            """<span class="rc-attr-chip">${escapeHtml(mh)}</span>"""
        }.join("") + '</div>'

    String attrLinksHtml = attrLinks.isEmpty()
        ? mutedNoneHtml
        : '<div class="rc-attr-chips">' + attrLinks.collect { Map lk ->
            String href = "/installedapp/configure/${lk.id}"
            String tgt = (lk.targetType == "ruleMachine") ? ' target="_blank"' : ''
            """<a href="${href}"${tgt} class="rc-attr-chip" title="Open #${lk.id}">${escapeHtml(lk.label as String)}</a>"""
        }.join("") + '</div>'

    String editFlowOverlayBtnHtml = """
        <a href="${editorUrl}" target="_blank" class="p-button p-component p-button-rounded px-3 white-space-nowrap no-underline rc-diagram-edit-btn" title="Open in Visual Flow Canvas">
            <span class="p-button-icon p-button-icon-left fa-regular fa-diagram-project"></span>
            <span class="p-button-label">Edit</span>
        </a>
    """

    int diagNodeCnt = (doc?.nodes instanceof List) ? ((List) doc.nodes).size() : 0
    int diagReqCnt = ((doc?.requiredExpression instanceof Map) && ((Map) doc.requiredExpression).enabled == true && (((Map) doc.requiredExpression).conditions instanceof List))
        ? ((List) ((Map) doc.requiredExpression).conditions).size()
        : 0
    int diagElemCnt = diagNodeCnt + (diagReqCnt > 0 ? 1 : 0)
    String initialIframeStyle = (diagElemCnt >= 4) ? ' style="height:calc(100vh - 330px);min-height:460px;"' : ''

    String diagramContentHtml = (embedUrl == "#")
        ? """<div class="rc-child-flow-frame-wrap p-4 text-center text-600 text-sm" style="min-height:140px;display:flex;align-items:center;justify-content:center;">Enable OAuth on <strong>Hub Flow Builder</strong> to render the live Flow Diagram.${editFlowOverlayBtnHtml}</div>"""
        : """<div class="rc-child-flow-frame-wrap"><iframe id="rcChildFlowIframe" class="rc-child-flow-iframe" data-embed-url="${escapeHtml(embedUrl)}" data-elem-count="${diagElemCnt}"${initialIframeStyle} title="Flow Diagram"></iframe>${editFlowOverlayBtnHtml}</div>"""

    String traceBodyHtml
    if (trace.isEmpty()) {
        traceBodyHtml = """<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm">No execution trace events recorded yet.</div>"""
    } else {
        String rowsHtml = trace.collect { Map t ->
            String catRaw = (t?.category ?: "info").toString().toLowerCase()
            String catTagCls = traceCategoryTagClass(catRaw)
            String tsStr = formatTs((t?.ts instanceof Number) ? ((Number) t.ts).longValue() : null)
            String msgStr = (t?.message ?: "").toString()
            """<div class="rc-trace-row"><span class="rc-trace-ts">${escapeHtml(tsStr)}</span><span class="${catTagCls} rc-trace-cat">${escapeHtml(catRaw.toUpperCase())}</span><span class="rc-trace-msg">${escapeHtml(msgStr)}</span></div>"""
        }.join("")
        traceBodyHtml = """<div class="rc-trace-list">${rowsHtml}</div>"""
    }

    return stripLibraryMarkers("""
        ${headLinks}
        <style class="rc-theme-style">
            ${sharedCss}
            .rc-flow-status-circle {
                width: 3rem;
                min-width: 3rem;
                max-width: 3rem;
                height: 3rem;
                padding: 0;
                margin: 0;
                border: 1.5px solid transparent;
                border-radius: 50%;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                flex-shrink: 0;
                cursor: pointer;
                outline: none;
                font-size: 1.15rem;
                line-height: 1;
                transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease;
            }
            .rc-flow-status-circle.is-active {
                background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent);
                color: var(--green-700, #15803d) !important;
                border-color: color-mix(in srgb, var(--green-600, #16a34a) 32%, transparent);
            }
            .rc-flow-status-circle.is-active:hover:not(:disabled) {
                background-color: color-mix(in srgb, var(--green-500, #22c55e) 25%, transparent);
                border-color: color-mix(in srgb, var(--green-600, #16a34a) 58%, transparent);
                transform: scale(1.04);
            }
            [data-theme="dark"] .rc-flow-status-circle.is-active,
            [data-hubitat-theme="dark"] .rc-flow-status-circle.is-active {
                background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent);
                color: var(--green-400, #4ade80) !important;
                border-color: color-mix(in srgb, var(--green-400, #4ade80) 36%, transparent);
            }
            [data-theme="dark"] .rc-flow-status-circle.is-active:hover:not(:disabled),
            [data-hubitat-theme="dark"] .rc-flow-status-circle.is-active:hover:not(:disabled) {
                background-color: color-mix(in srgb, var(--green-400, #4ade80) 30%, transparent);
                border-color: color-mix(in srgb, var(--green-400, #4ade80) 65%, transparent);
                transform: scale(1.04);
            }
            .rc-flow-status-circle.is-active > i {
                margin-left: 2px;
            }
            .rc-flow-status-circle.is-paused {
                background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent);
                color: var(--red-700, #b91c1c) !important;
                border-color: color-mix(in srgb, var(--red-600, #dc2626) 32%, transparent);
            }
            .rc-flow-status-circle.is-paused:hover:not(:disabled) {
                background-color: color-mix(in srgb, var(--red-500, #ef4444) 25%, transparent);
                border-color: color-mix(in srgb, var(--red-600, #dc2626) 58%, transparent);
                transform: scale(1.04);
            }
            [data-theme="dark"] .rc-flow-status-circle.is-paused,
            [data-hubitat-theme="dark"] .rc-flow-status-circle.is-paused {
                background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent);
                color: var(--red-400, #f87171) !important;
                border-color: color-mix(in srgb, var(--red-400, #f87171) 36%, transparent);
            }
            [data-theme="dark"] .rc-flow-status-circle.is-paused:hover:not(:disabled),
            [data-hubitat-theme="dark"] .rc-flow-status-circle.is-paused:hover:not(:disabled) {
                background-color: color-mix(in srgb, var(--red-400, #f87171) 30%, transparent);
                border-color: color-mix(in srgb, var(--red-400, #f87171) 65%, transparent);
                transform: scale(1.04);
            }
            .rc-flow-status-circle:disabled {
                opacity: 0.6;
                cursor: wait;
            }
            #childFlowDiagramCard > .p-card-body,
            #childFlowAttributesCard > .p-card-body {
                padding: 1.25rem !important;
            }
            .rc-child-flow-frame-wrap {
                position: relative;
                width: 100%;
                border-radius: var(--border-radius, 0.5rem);
                overflow: hidden;
                border: 1px solid var(--surface-border, var(--border-color, #dee2e6));
                background: var(--surface-ground, #f8f9fa);
            }
            .rc-child-flow-iframe {
                display: block;
                width: 100%;
                height: 460px;
                border: 0;
                background: transparent;
            }
            .rc-diagram-edit-btn {
                position: absolute !important;
                right: 12px;
                bottom: 12px;
                z-index: 8;
                box-shadow: 0 2px 10px rgba(15, 23, 42, 0.14);
            }
            .rc-child-attr-grid {
                display: grid;
                grid-template-columns: repeat(4, minmax(0, 1fr));
                gap: 1.15rem 1.5rem;
                width: 100%;
            }
            .rc-child-attr-col {
                display: flex;
                flex-direction: column;
                gap: 0.8rem;
                min-width: 0;
            }
            .rc-child-attr-col + .rc-child-attr-col {
                padding-left: 1.5rem;
                border-left: 1px dashed var(--surface-border, var(--border-color, #dee2e6));
            }
            @media (max-width: 1100px) {
                .rc-child-attr-grid {
                    grid-template-columns: repeat(2, minmax(0, 1fr));
                }
                .rc-child-attr-col:nth-child(3) {
                    padding-left: 0;
                    border-left: 0;
                }
            }
            @media (max-width: 640px) {
                .rc-child-attr-grid {
                    grid-template-columns: 1fr;
                }
                .rc-child-attr-col + .rc-child-attr-col {
                    padding-left: 0;
                    border-left: 0;
                    padding-top: 0.8rem;
                    border-top: 1px dashed var(--surface-border, var(--border-color, #dee2e6));
                }
            }
            .rc-attr-row {
                display: flex;
                flex-direction: column;
                gap: 0.22rem;
                min-width: 0;
            }
            .rc-attr-lbl {
                font-size: 0.68rem;
                font-weight: 700;
                color: var(--text-color-secondary, var(--text-secondary, #6c757d));
                text-transform: uppercase;
                letter-spacing: 0.04em;
                display: flex;
                align-items: center;
                gap: 0.45rem;
            }
            .rc-attr-cnt {
                font-size: 0.65rem;
                font-weight: 700;
                padding: 0.05rem 0.45rem;
                border-radius: 999px;
                border: 1px solid var(--surface-border, var(--border-color, #dee2e6));
                background: var(--surface-ground, rgba(128, 128, 128, 0.08));
                color: var(--text-color-secondary, var(--text-secondary, #6c757d));
            }
            .rc-attr-val {
                font-size: 0.84rem;
                font-weight: 500;
                color: var(--text-color, var(--text-primary, #212529));
                word-break: break-word;
            }
            .rc-attr-none {
                font-size: 0.8rem;
                color: var(--text-color-secondary, var(--text-secondary, #6c757d));
            }
            .rc-attr-chips {
                display: flex;
                flex-wrap: wrap;
                gap: 0.32rem;
                margin-top: 0.1rem;
            }
            .rc-attr-chip {
                display: inline-flex;
                align-items: center;
                gap: 0.3rem;
                padding: 0.16rem 0.58rem;
                border-radius: 999px;
                border: 1px solid var(--surface-border, var(--border-color, #dee2e6));
                background: var(--surface-ground, rgba(128, 128, 128, 0.06));
                color: var(--text-color, var(--text-primary, #212529)) !important;
                font-size: 0.76rem;
                font-weight: 500;
                text-decoration: none !important;
                max-width: 100%;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
                transition: border-color 0.12s ease, color 0.12s ease;
            }
            a.rc-attr-chip:hover {
                border-color: var(--primary-color, #3f51b5);
                color: var(--primary-color, #3f51b5) !important;
            }
            .rc-trace-list {
                max-height: 360px;
                overflow-y: auto;
                border: 1px solid var(--surface-border, var(--border-color, #dee2e6));
                border-radius: var(--border-radius, 0.5rem);
                background: var(--surface-ground, rgba(128, 128, 128, 0.06));
                display: flex;
                flex-direction: column;
            }
            .rc-trace-row {
                display: flex;
                align-items: baseline;
                gap: 0.65rem;
                padding: 0.5rem 0.85rem;
                font-size: 0.83rem;
                line-height: 1.4;
                border-bottom: 1px solid var(--surface-border, var(--border-color, #dee2e6));
                flex-wrap: wrap;
            }
            .rc-trace-row:last-child {
                border-bottom: none;
            }
            .rc-trace-ts {
                font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
                font-size: 0.78rem;
                color: var(--text-color-secondary, var(--text-secondary, #6c757d));
                white-space: nowrap;
                flex-shrink: 0;
            }
            .rc-trace-cat {
                font-size: 0.68rem !important;
                font-weight: 700 !important;
                padding: 0.12rem 0.48rem !important;
                border-radius: 999px !important;
                letter-spacing: 0.04em;
                flex-shrink: 0;
            }
            .rc-trace-msg {
                color: var(--text-color, var(--text-primary, #212529));
                flex: 1 1 260px;
                word-break: break-word;
            }
        </style>""" + "\n" + """
        <div class="reliability-center w-full">
            <div class="grid mb-1">
                <div class="col-12 md:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <button type="button"
                                id="childFlowStatusToggleBtn"
                                class="rc-flow-status-circle ${statusBtnCls}"
                                data-flow-id="${app.id ?: ''}"
                                data-flow-name="${escapeHtml(getCleanFlowName())}"
                                data-paused="${paused}"
                                data-pause-url="${escapeHtml(pauseApiUrl)}"
                                data-status-url="${escapeHtml(statusApiUrl)}"
                                data-active-sched="${escapeHtml(activeSchedStr)}"
                                data-paused-sched="${escapeHtml(pausedSchedStr)}"
                                title="${escapeHtml(statusBtnTitle)}"
                                aria-label="${escapeHtml(statusBtnTitle)}">
                            <i id="childFlowStatusToggleIcon" class="fa-regular ${statusBtnIcon}"></i>
                        </button>
                        <div class="flex-1 min-w-0">
                            <div id="childFlowStatusHeadline" class="text-2xl font-semibold">${escapeHtml(statusHeadline)}</div>
                            <div class="font-medium">Flow Status</div>
                            <div class="text-sm text-600 mt-1">${escapeHtml(retrigVerbose)}</div>
                        </div>
                    </section>
                </div>
                <div class="col-12 md:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <span class="${gateIconWrap}" aria-hidden="true">
                            <i class="fa-regular ${gateIconGlyph} text-xl"></i>
                        </span>
                        <div class="flex-1 min-w-0">
                            <div class="text-2xl font-semibold">${escapeHtml(gateHeadline)}</div>
                            <div class="font-medium">Required Expression Gate</div>
                            <div class="text-sm text-600 mt-1">${waits.size()} pending wait${waits.size() == 1 ? '' : 's'} &middot; ${activeRepeatCnt} active repeat${activeRepeatCnt == 1 ? '' : 's'}</div>
                        </div>
                    </section>
                </div>
                <div class="col-12 md:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <span class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info" aria-hidden="true">
                            <i class="fa-regular fa-diagram-project text-xl"></i>
                        </span>
                        <div class="flex-1 min-w-0">
                            <div class="text-2xl font-semibold">${nodeCount} Step${nodeCount == 1 ? '' : 's'}</div>
                            <div class="font-medium">${triggerCount} trigger${triggerCount == 1 ? '' : 's'} &middot; ${logicCount} wait/branch &middot; ${actionCount} action${actionCount == 1 ? '' : 's'}</div>
                            <div class="text-sm text-600 mt-1">Last trace: ${escapeHtml(lastTraceStr)}</div>
                        </div>
                    </section>
                </div>
            </div>

            <div id="childFlowDiagramCard" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3" data-pc-name="card" data-pc-section="root">
                <div class="p-card-body" data-pc-section="body">
                    <div class="p-card-caption mb-2" data-pc-section="caption">
                        <div class="p-card-title" data-pc-section="title">
                            <div class="flex align-items-center justify-content-between flex-wrap gap-2">
                                <span>Flow Diagram</span>
                                <span id="childFlowDiagramDirLabel" class="text-sm text-500 font-normal">Read-Only Live Preview</span>
                            </div>
                        </div>
                    </div>
                    <div class="p-card-content" data-pc-section="content">
                        ${diagramContentHtml}
                    </div>
                </div>
            </div>

            <div id="childFlowAttributesCard" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3" data-pc-name="card" data-pc-section="root">
                <div class="p-card-body" data-pc-section="body">
                    <div class="p-card-caption mb-3" data-pc-section="caption">
                        <div class="p-card-title" data-pc-section="title">
                            <div class="flex align-items-center gap-2">
                                <span>Attributes</span>
                            </div>
                        </div>
                    </div>
                    <div class="p-card-content" data-pc-section="content">
                        <div class="rc-child-attr-grid">
                            <div class="rc-child-attr-col">
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Version</span></div>
                                    <div id="childFlowAttrVersion" class="rc-attr-val" data-version="${flowVer}">v${flowVer}</div>
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Origin</span></div>
                                    <div class="rc-attr-val">${escapeHtml(originStr)}</div>
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Creation date</span></div>
                                    <div class="rc-attr-val">${escapeHtml(createdStr)}</div>
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Last modified</span></div>
                                    <div class="rc-attr-val">${escapeHtml(updatedStr)}</div>
                                </div>
                            </div>
                            <div class="rc-child-attr-col">
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Last triggered &amp; runs</span></div>
                                    <div class="rc-attr-val">${escapeHtml(trigRunsStr)}</div>
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Re-trigger &amp; active waits</span></div>
                                    <div class="rc-attr-val">${escapeHtml(retrigWaitsStr)}</div>
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Schedules &amp; timers</span></div>
                                    <div id="childFlowAttrSchedules" class="rc-attr-val">${escapeHtml(schedDisplayStr)}</div>
                                </div>
                            </div>
                            <div class="rc-child-attr-col">
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Devices in use</span><span class="rc-attr-cnt">${attrDevs.size()}</span></div>
                                    ${attrDevsHtml}
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Variables in use</span><span class="rc-attr-cnt">${attrVars.size()}</span></div>
                                    ${attrVarsHtml}
                                </div>
                            </div>
                            <div class="rc-child-attr-col">
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Modes &amp; HSM in use</span><span class="rc-attr-cnt">${attrModesHsm.size()}</span></div>
                                    ${attrModesHtml}
                                </div>
                                <div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Linked flows</span><span class="rc-attr-cnt">${attrLinks.size()}</span></div>
                                    ${attrLinksHtml}
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <details id="traceAccordion" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3 hubitat-accordion" data-pc-name="card" data-pc-section="root">
                <summary>
                    <div class="hubitat-summary-left"><span>Recent Execution Trace</span></div>
                    <div class="hubitat-summary-right">
                        <span class="text-sm text-500 font-normal">${trace.size()} event${trace.size() == 1 ? '' : 's'}</span>
                        <span id="traceAccordionIcon" class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span>
                    </div>
                </summary>
                <div class="rc-accordion-body">
                    ${traceBodyHtml}
                </div>
            </details>
        </div>

        <script>(function() {
            ${sharedJs}
            function ensureHostBackButton() {
                try {
                    var pUrl = ${JsonOutput.toJson(parentMainUrl ?: "")};
                    var bar = document.getElementById('divAppUISettings');
                    if (!pUrl || !bar || document.getElementById('rcBackToParentWrap')) return;
                    var w = document.createElement('div');
                    w.id = 'rcBackToParentWrap';
                    w.className = 'p-2';
                    var a = document.createElement('a');
                    a.id = 'rcBackToParentLink';
                    a.href = pUrl;
                    a.title = 'Back to Hub Flow Builder';
                    a.setAttribute('aria-label', 'Back to Hub Flow Builder');
                    a.addEventListener('click', function(ev) {
                        if (ev && (ev.ctrlKey || ev.metaKey || ev.shiftKey || ev.altKey || (ev.button != null && ev.button !== 0))) return;
                        if (ev) { ev.preventDefault(); ev.stopPropagation(); }
                        window.location.href = pUrl;
                    });
                    var ic = document.createElement('i');
                    ic.className = 'fa-regular fa-arrow-left text-2xl';
                    a.appendChild(ic);
                    w.appendChild(a);
                    var tEl = document.getElementById('divAppUIAppTitle');
                    if (tEl && tEl.parentElement === bar) {
                        bar.insertBefore(w, tEl.nextSibling);
                    } else {
                        var firstIcon = bar.querySelector('a[href*="/installedapp/status/"], #divExpandAppUI, a[href*="/logs"]');
                        var refWrap = firstIcon ? (firstIcon.parentElement === bar ? firstIcon : firstIcon.parentElement) : bar.firstChild;
                        bar.insertBefore(w, refWrap);
                    }
                } catch (eBack) {}
            }
            ensureHostBackButton();
            setTimeout(ensureHostBackButton, 50);
            if (window.autoCommitHubitatAppInstall) {
                window.autoCommitHubitatAppInstall('${app.id ?: ""}', false);
            }
            var iframe = document.getElementById('rcChildFlowIframe');
            function applyChildTheme() {
                var themeName = window.syncHubitatShellTheme
                    ? window.syncHubitatShellTheme()
                    : ((window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light');
                document.documentElement.setAttribute('data-theme', themeName);
                if (iframe && iframe.contentWindow) {
                    try { iframe.contentWindow.postMessage({ type: 'hfbSetTheme', theme: themeName }, '*'); } catch (e2) {}
                }
                return themeName;
            }
            var initialTheme = applyChildTheme();
            if (typeof MutationObserver !== 'undefined') {
                var obs = new MutationObserver(applyChildTheme);
                if (document.documentElement) obs.observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
                if (document.body) obs.observe(document.body, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
            }

            var acc = document.getElementById('traceAccordion');
            if (acc) {
                acc.open = false;
            }

            var childTabId = 'child_' + Math.random().toString(36).substring(2, 10);
            var childSyncKey = 'rc_hfb_live_sync_' + String('${parentAppId ?: "default"}');
            var childSyncChannel = (typeof BroadcastChannel !== 'undefined') ? new BroadcastChannel(childSyncKey) : null;
            var statusBtn = document.getElementById('childFlowStatusToggleBtn');
            var childStatusApiUrl = statusBtn ? (statusBtn.getAttribute('data-status-url') || '') : '';
            var selfFlowId = Number('${app.id ?: 0}');

            function broadcastChildFlowPauseSync(isPausedVal) {
                var msg = { ts: Date.now(), src: childTabId, type: 'flowPauseChanged', flowId: selfFlowId, paused: Boolean(isPausedVal) };
                try { if (childSyncChannel) childSyncChannel.postMessage(msg); } catch (eBc) {}
                try { localStorage.setItem(childSyncKey, JSON.stringify(msg)); } catch (eLs) {}
            }

            function applyChildFlowPausedUi(isNowPaused, optActiveSched) {
                if (!statusBtn) return;
                statusBtn.setAttribute('data-paused', String(isNowPaused));
                statusBtn.classList.toggle('is-paused', isNowPaused);
                statusBtn.classList.toggle('is-active', !isNowPaused);
                var ttl = isNowPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
                statusBtn.setAttribute('title', ttl);
                statusBtn.setAttribute('aria-label', ttl);
                var ic = document.getElementById('childFlowStatusToggleIcon');
                if (ic) {
                    ic.className = 'fa-regular ' + (isNowPaused ? 'fa-pause' : 'fa-play');
                }
                var hl = document.getElementById('childFlowStatusHeadline');
                if (hl) {
                    hl.textContent = isNowPaused ? 'Paused' : 'Active';
                }
                if (optActiveSched !== undefined && optActiveSched !== null) {
                    statusBtn.setAttribute('data-active-sched', optActiveSched);
                }
                var schedEl = document.getElementById('childFlowAttrSchedules');
                if (schedEl) {
                    schedEl.textContent = isNowPaused
                        ? (statusBtn.getAttribute('data-paused-sched') || 'None')
                        : (statusBtn.getAttribute('data-active-sched') || 'None');
                }
                var fName = statusBtn.getAttribute('data-flow-name') || '';
                var foundAnyBadge = false;
                document.querySelectorAll('.text-hubitat-danger').forEach(function(badgeEl) {
                    var txt = (badgeEl.textContent || '').trim();
                    if (txt === '(Paused)') {
                        foundAnyBadge = true;
                        badgeEl.style.display = isNowPaused ? '' : 'none';
                    }
                });
                if (isNowPaused && !foundAnyBadge && fName) {
                    document.querySelectorAll('h1, h2, h3, h4, .p-breadcrumb-item-label, .app-header-title, .text-xl, .font-bold').forEach(function(hEl) {
                        if (hEl.closest('.reliability-center')) return;
                        if (hEl.children && hEl.children.length > 0 && !hEl.querySelector('.text-hubitat-danger')) {
                            var hasBlockChild = Array.prototype.some.call(hEl.children, function(ch) { return ch.tagName !== 'SPAN'; });
                            if (hasBlockChild) return;
                        }
                        var rawT = (hEl.textContent || '').trim();
                        if (rawT === fName) {
                            var sp = document.createElement('span');
                            sp.className = 'text-hubitat-danger';
                            sp.textContent = ' (Paused)';
                            hEl.appendChild(sp);
                        }
                    });
                }
                if (iframe && iframe.contentWindow) {
                    try { iframe.contentWindow.postMessage({ type: 'hfbRefreshStatus' }, '*'); } catch (e3) {}
                }
            }

            function pollChildFlowStatusFromServer() {
                if (!childStatusApiUrl || document.hidden || !statusBtn) return;
                fetch(childStatusApiUrl, { cache: 'no-store' })
                    .then(function(r) { return r.ok ? r.json() : null; })
                    .then(function(st) {
                        if (!st || st.success !== true) return;
                        var curPaused = statusBtn.getAttribute('data-paused') === 'true';
                        var srvPaused = Boolean(st.paused);
                        if (curPaused !== srvPaused) {
                            applyChildFlowPausedUi(srvPaused);
                        }
                        var verEl = document.getElementById('childFlowAttrVersion');
                        if (verEl && st.flowVersion != null) {
                            var prevVer = Number(verEl.getAttribute('data-version') || 1);
                            var nextVer = Number(st.flowVersion || 1);
                            if (nextVer >= 1 && nextVer !== prevVer) {
                                verEl.setAttribute('data-version', String(nextVer));
                                verEl.textContent = 'v' + nextVer;
                                if (iframe && iframe.src) {
                                    iframe.src = iframe.src.replace(/([?&]_v=)[0-9]+/, '\$1' + nextVer) + (iframe.src.indexOf('_v=') === -1 ? '&_v=' + nextVer : '');
                                }
                            }
                        }
                    })
                    .catch(function() {});
            }

            function handleChildIncomingPauseSync(msg) {
                if (!msg || msg.src === childTabId || msg.type !== 'flowPauseChanged') return;
                if (msg.allPaused !== undefined && msg.allPaused !== null) {
                    applyChildFlowPausedUi(Boolean(msg.allPaused));
                    pollChildFlowStatusFromServer();
                } else if (Number(msg.flowId) === selfFlowId) {
                    applyChildFlowPausedUi(Boolean(msg.paused));
                    pollChildFlowStatusFromServer();
                }
            }

            if (childSyncChannel) {
                childSyncChannel.onmessage = function(ev) { if (ev && ev.data) handleChildIncomingPauseSync(ev.data); };
            }
            window.addEventListener('storage', function(ev) {
                if (ev && ev.key === childSyncKey && ev.newValue) {
                    try { handleChildIncomingPauseSync(JSON.parse(ev.newValue)); } catch (eP) {}
                }
            });
            window.addEventListener('focus', pollChildFlowStatusFromServer);
            document.addEventListener('visibilitychange', function() {
                if (!document.hidden) pollChildFlowStatusFromServer();
            });
            setInterval(pollChildFlowStatusFromServer, 6000);

            if (statusBtn) {
                statusBtn.addEventListener('click', function(ev) {
                    ev.preventDefault();
                    var pUrl = statusBtn.getAttribute('data-pause-url') || '';
                    var fId = Number(statusBtn.getAttribute('data-flow-id') || 0);
                    if (!pUrl || !fId) return;
                    var curPaused = statusBtn.getAttribute('data-paused') === 'true';
                    var nextPaused = !curPaused;
                    statusBtn.disabled = true;
                    fetch(pUrl, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ flowId: fId, paused: nextPaused })
                    })
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!res || res.success !== true) return;
                        var isNowPaused = Boolean(res.paused);
                        applyChildFlowPausedUi(isNowPaused);
                        broadcastChildFlowPauseSync(isNowPaused);
                    })
                    .finally(function() {
                        statusBtn.disabled = false;
                    });
                });
            }

            if (iframe) {
                var baseUrl = iframe.getAttribute('data-embed-url') || '';
                if (baseUrl && baseUrl !== '#') {
                    iframe.src = baseUrl + '&theme=' + encodeURIComponent(initialTheme);
                }
                var initElemCnt = Number(iframe.getAttribute('data-elem-count') || 0);
                var latestEmbedBounds = null;
                function getCumulativeScrollTop(el) {
                    var sum = window.pageYOffset || document.documentElement.scrollTop || 0;
                    var cur = el ? el.parentElement : null;
                    while (cur && cur !== document.documentElement) {
                        if (cur.scrollTop) sum += cur.scrollTop;
                        cur = cur.parentElement;
                    }
                    return sum;
                }
                function computeFillBottomHeight() {
                    var cardEl = document.getElementById('childFlowDiagramCard');
                    var iframeRect = iframe.getBoundingClientRect();
                    var unscrolledTop = Math.max(120, iframeRect.top + getCumulativeScrollTop(iframe));
                    var cardBottomPad = cardEl ? Math.max(18, Math.ceil(cardEl.getBoundingClientRect().bottom - iframeRect.bottom)) : 22;
                    return Math.min(1100, Math.max(440, Math.floor(window.innerHeight - unscrolledTop - cardBottomPad - 12)));
                }
                function applyDiagramIframeHeight(bounds) {
                    var rawH = bounds ? Number(bounds.height || 0) : 0;
                    var rawW = bounds ? Number(bounds.width || 0) : 0;
                    var nCnt = bounds && bounds.nodeCount != null ? Number(bounds.nodeCount) : initElemCnt;
                    var elemCnt = Math.max(initElemCnt, nCnt);
                    var fillBottomH = computeFillBottomHeight();
                    var manyElements = (elemCnt >= 4) || (rawW > 760) || (rawH + 84 > 440);
                    var desired;
                    if (manyElements) {
                        desired = fillBottomH;
                    } else if (rawH > 0) {
                        desired = Math.min(fillBottomH, Math.max(360, Math.ceil(rawH + 84)));
                    } else {
                        desired = Math.min(fillBottomH, 420);
                    }
                    iframe.style.minHeight = '';
                    iframe.style.height = desired + 'px';
                }
                if (initElemCnt >= 4) {
                    applyDiagramIframeHeight(null);
                }
                window.addEventListener('message', function(ev) {
                    var d = ev && ev.data;
                    if (!d || d.type !== 'hfbEmbedBounds') return;
                    latestEmbedBounds = d;
                    applyDiagramIframeHeight(d);
                });
                window.addEventListener('resize', function() {
                    if (latestEmbedBounds || initElemCnt >= 4) applyDiagramIframeHeight(latestEmbedBounds);
                });
            }
        })();</script>
    """)
}

String traceCategoryTagClass(String cat) {
    switch (cat) {
        case "trigger": return "p-tag p-tag-success"
        case "action":
        case "manual":
        case "wait":
        case "waitResume":
        case "repeat": return "p-tag p-tag-info"
        case "decision":
        case "reqexpr": return "p-tag p-tag-warning"
        case "error": return "p-tag p-tag-danger"
        default: return "inline-block surface-ground border-1 surface-border text-900"
    }
}
