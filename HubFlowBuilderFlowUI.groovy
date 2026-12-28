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

Map getFlowLinkIndexEntry() {
    Map d = getFlowDocument()
    return [
        id               : (app.id as Long),
        name             : getCleanFlowName(),
        outgoingFlowLinks: collectOutgoingFlowLinks(d)
    ]
}

Map collectChildFlowAttributeUsage(Map doc) {
    Set<Long> devIdSet = collectReferencedDeviceIds(doc)
    List<Map> devEntries = []
    devIdSet.each { Long dId ->
        def dev = resolveDevice(dId)
        String dName = (dev != null ? (dev.displayName ?: dev.label ?: dev.name ?: "Device #${dId}") : "Device #${dId}").toString()
        devEntries << [id: dId, name: dName]
    }
    devEntries.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) ?: ((a.id as Long) <=> (b.id as Long)) }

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
        def m = MSG_PERCENT_TOKEN_PATTERN.matcher(txt.toString())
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
        String lbl = hsmStatusLabels[s] ?: CAMEL_BOUNDARY_PATTERN.matcher(s).replaceAll('$1 $2').capitalize()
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
            if (cfg.additionalTriggers instanceof List) {
                ((List) cfg.additionalTriggers).each { def sub ->
                    if (sub instanceof Map) {
                        inspectNodeCfg("trigger", (sub.type ?: "").toString(), (sub.config instanceof Map) ? (Map) sub.config : [:])
                    }
                }
            }
        } else if (kind == "wait" && type == "waitUntilTime") {
            String wVar = (cfg.timeVariable ?: "").toString().trim()
            if (wVar) globalNames.add(wVar)
        } else if (kind == "wait" && type == "waitForEvent") {
            inspectNodeCfg("trigger", (cfg.eventType ?: "switch").toString(), cfg)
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
            } else if (type == "setModeLighting" && cfg.presets instanceof Map) {
                ((Map) cfg.presets).each { def mk, def mv ->
                    if (mk != null && mk.toString() != "default" && mv instanceof Map && mv.action?.toString() in ["on", "off"]) {
                        addModeRef(mk)
                    }
                }
            } else if (type == "setHsm") {
                addHsmRef("HSM", cfg.operation ?: "disarm")
            }
            if (cfg.additionalActions instanceof List) {
                ((List) cfg.additionalActions).each { def sub ->
                    if (sub instanceof Map) {
                        inspectNodeCfg("action", (sub.type ?: "").toString(), (sub.config instanceof Map) ? (Map) sub.config : [:])
                    }
                }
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
        nordicSortKey(a.name) <=> nordicSortKey(b.name) ?: ((a.scope as String) <=> (b.scope as String))
    }

    List<String> modeHsmList = new ArrayList<String>(modeHsmSet).sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) }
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
    String resetApiUrl = parent?.getFlowResetApiUrl() ?: ""
    String statusApiUrl = parent?.getFlowStatusApiUrl(app.id as Long) ?: ""
    Long parentAppId = parent?.getParentAppId()
    String parentMainUrl = parent?.getParentMainPageUrl() ?: ""
    String headLinks = parent?.getSharedBootstrapHeadLinks() ?: '<meta name="referrer" content="same-origin"><link rel="stylesheet" href="/ui2/css/vue-hub2.min.css">'
    String staticVer = parent?.getStaticBundleVersion() ?: "hfb139"
    String childCssUrl = parent?.getStaticAssetApiUrl("child_css") ?: ""
    String childJsUrl = parent?.getStaticAssetApiUrl("child_js") ?: ""
    String headStylesHtml = childCssUrl
        ? """<style class="rc-critical-style">${parent?.getCriticalAntiFoucCss() ?: ''}</style><link rel="stylesheet" href="${childCssUrl}">"""
        : """<style class="rc-theme-style">${parent?.getChildFlowCssBlock() ?: ''}</style>"""
    Map bootPayload = [
        appId        : (app.id ?: "").toString(),
        flowId       : ((app.id ?: 0) as Long),
        parentAppId  : (parentAppId != null ? parentAppId.toString() : "default"),
        parentMainUrl: (parentMainUrl ?: ""),
        editorKey    : (parent?.getEditorKeyForChild() ?: "")
    ]
    String bootJson = parent ? parent.safeInlineJson(bootPayload) : JsonOutput.toJson(bootPayload)
    String mountFn = "_rcMountChildFlow_${staticVer}"
    String childScriptHtml = childJsUrl
        ? """<script>(function(){var b=${bootJson},fn='${mountFn}',u='${childJsUrl}';try{var pUrl=String((b&&b.parentMainUrl)||'').trim(),bar=document.getElementById('divAppUISettings');if(pUrl&&bar&&!document.getElementById('rcBackToParentWrap')){var w=document.createElement('div'),a=document.createElement('a'),ic=document.createElement('i'),tEl=document.getElementById('divAppUIAppTitle');w.id='rcBackToParentWrap';w.className='p-2';a.id='rcBackToParentLink';a.className='no-underline';a.href=pUrl;a.title='Back to Hub Flow Builder';a.setAttribute('aria-label','Back to Hub Flow Builder');a.addEventListener('click',function(ev){if(ev&&(ev.ctrlKey||ev.metaKey||ev.shiftKey||ev.altKey||(ev.button!=null&&ev.button!==0)))return;if(ev){ev.preventDefault();ev.stopPropagation();}window.location.href=pUrl;});ic.className='fa-regular fa-arrow-left text-2xl';a.appendChild(ic);w.appendChild(a);if(tEl&&tEl.parentElement===bar)bar.insertBefore(w,tEl.nextSibling);else bar.insertBefore(w,bar.firstChild);}}catch(eB){}if(typeof window[fn]==='function'){window[fn](b);return;}var s=document.createElement('script');s.src=u;s.async=false;s.onload=function(){if(typeof window[fn]==='function')window[fn](b);};document.head.appendChild(s);})();</script>"""
        : """<script>(function(){${parent?.getChildFlowBundleJs() ?: ''}\nif(typeof window['${mountFn}']==='function')window['${mountFn}'](${bootJson});})();</script>"""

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

    Map execSt = buildExecutionStateSummary(doc, reqEnabled, reqState)
    String statusHeadline = (execSt.label ?: (paused ? "Paused" : "Ready")).toString()
    String execDetailStr = (execSt.detail ?: retrigVerbose).toString()
    if (execSt.remainingSeconds != null) {
        execDetailStr = "${execDetailStr} · ${execSt.remainingSeconds}s left"
    }
    String effRbPol = (execSt.effectiveRebootPolicy ?: "resume").toString()
    String rebootPolShort = (effRbPol == "resetAll") ? "Reset All on Reboot" : ((effRbPol == "resetWaits") ? "Reset Waits on Reboot" : "Resume on Reboot")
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
        ${headStylesHtml}
        <div class="reliability-center w-full">
            <div class="grid mb-2">
                <div class="col-12 lg:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex flex-wrap align-items-center gap-3">
                        <button type="button"
                                id="childFlowStatusToggleBtn"
                                class="rc-flow-status-circle ${statusBtnCls}"
                                data-flow-id="${app.id ?: ''}"
                                data-flow-name="${escapeHtml(getCleanFlowName())}"
                                data-flow-version="${flowVer}"
                                data-last-modified="${modifiedTs ?: 0}"
                                data-paused="${paused}"
                                data-pause-url="${escapeHtml(pauseApiUrl)}"
                                data-status-url="${escapeHtml(statusApiUrl)}"
                                data-active-sched="${escapeHtml(activeSchedStr)}"
                                data-paused-sched="${escapeHtml(pausedSchedStr)}"
                                title="${escapeHtml(statusBtnTitle)}"
                                aria-label="${escapeHtml(statusBtnTitle)}">
                            <i id="childFlowStatusToggleIcon" class="fa-regular ${statusBtnIcon}"></i>
                        </button>
                        <div class="flex-1 min-w-0" style="min-width:11rem;">
                            <div id="childFlowStatusHeadline" class="text-2xl font-semibold" style="white-space:normal;word-break:break-word;line-height:1.3;">${escapeHtml(statusHeadline)}</div>
                            <div id="childFlowExecDetail" class="text-sm text-700 font-medium mt-1" style="white-space:normal;word-break:break-word;" data-rc-prefix="${escapeHtml((execSt.detail ?: retrigVerbose).toString())}"${execSt.nextDueEpoch != null ? ' data-rc-due="' + execSt.nextDueEpoch + '"' : ''}>${escapeHtml(execDetailStr)}</div>
                            <div class="text-xs text-600 mt-1">${escapeHtml(retrigVerbose)} &middot; ${escapeHtml(rebootPolShort)}</div>
                        </div>
                        <button type="button" id="childFlowResetStateBtn" data-reset-url="${escapeHtml(resetApiUrl)}" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap flex-shrink-0" title="Clear pending waits, active repeats &amp; timers on this Flow"><span class="p-button-icon p-button-icon-left fa-regular fa-rotate-left"></span><span class="p-button-label">Reset</span></button>
                    </section>
                </div>
                <div class="col-12 lg:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <span class="${gateIconWrap}" aria-hidden="true">
                            <i class="fa-regular ${gateIconGlyph} text-xl"></i>
                        </span>
                        <div class="flex-1 min-w-0">
                            <div class="text-2xl font-semibold">${escapeHtml(gateHeadline)}</div>
                            <div class="font-medium">Required Expression</div>
                            <div class="text-sm text-600 mt-1">${waits.size()} pending wait${waits.size() == 1 ? '' : 's'} &middot; ${activeRepeatCnt} active repeat${activeRepeatCnt == 1 ? '' : 's'}</div>
                        </div>
                    </section>
                </div>
                <div class="col-12 lg:col-4">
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
                                ${(parent?.isFlowHistoryEnabled() != false) ? """<div class="rc-attr-row">
                                    <div class="rc-attr-lbl"><span>Version</span></div>
                                    <div id="childFlowAttrVersion" class="rc-attr-val" data-version="${flowVer}">v${flowVer}</div>
                                </div>""" : ""}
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
                                    <div class="rc-attr-lbl"><span>State</span></div>
                                    <div id="childFlowAttrState" class="rc-attr-val">${escapeHtml(statusHeadline)}${execDetailStr ? ' &middot; ' + escapeHtml(execDetailStr) : ''}</div>
                                </div>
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
                        <span class="rc-meta-pill">${trace.size()} event${trace.size() == 1 ? '' : 's'}${!trace.isEmpty() && lastTraceStr && lastTraceStr != 'No events yet' ? ' &middot; Last: ' + escapeHtml(lastTraceStr) : ''}</span>
                        <span id="traceAccordionIcon" class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span>
                    </div>
                </summary>
                <div class="rc-accordion-body">
                    ${traceBodyHtml}
                </div>
            </details>
        </div>

        ${childScriptHtml}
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
