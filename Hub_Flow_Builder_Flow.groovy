import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field
import hubitat.helper.NetworkUtils
import hubitat.helper.RMUtils
import java.util.concurrent.ConcurrentHashMap

@Field static final int MAX_TRACE_ENTRIES = 50
@Field static final int MAX_SYNC_STEPS = 120
@Field static ConcurrentHashMap<String, Map> PARSED_DOC_CACHE = new ConcurrentHashMap<String, Map>()
@Field static final java.util.regex.Pattern LIB_MARKER_PATTERN = ~/ \/\/ library marker [A-Za-z0-9_.:-]+, line \d+/
@Field static final java.util.regex.Pattern HTML_BADGE_PATTERN = ~/<span[^>]*>.*?<\/span>/
@Field static final java.util.regex.Pattern LEADING_NUM_PATTERN = ~/^\s*(-?\d+(?:\.\d+)?)/
@Field static final java.util.regex.Pattern ORIGIN_VIA_PATTERN = ~/via ([^)]+)\)/
@Field static final java.util.regex.Pattern GLOBAL_VAR_TOKEN_PATTERN = ~/%global\.([^%]+)%/
@Field static final java.util.regex.Pattern URL_QUERY_REDACT_PATTERN = ~/\?[^\s"']+/
@Field static final java.util.regex.Pattern SAFE_PING_HOST_PATTERN = ~/^[A-Za-z0-9._:-]{1,253}$/
@Field static final java.util.regex.Pattern ISO_TIME_PATTERN = ~/T(\d{2}:\d{2})/
@Field static final java.util.regex.Pattern HHMM_PATTERN = ~/\d{1,2}:\d{2}(:\d{2})?/
@Field static final java.util.regex.Pattern MSG_PERCENT_TOKEN_PATTERN = ~/%([^%]+)%/
@Field static final java.util.regex.Pattern CAMEL_BOUNDARY_PATTERN = ~/([a-z])([A-Z])/
@Field static final Set<String> BINARY_DEVICE_TYPES = [
    "acceleration", "alarm", "carbonMonoxide", "contact", "door", "gas", "lock", "motion", "presence",
    "shock", "smoke", "sound", "switch", "tamper", "thermostatMode", "thermostatOperatingState",
    "valve", "water", "windowShade"
] as Set
@Field static final Set<String> NUMERIC_DEVICE_TYPES = [
    "battery", "carbonDioxide", "energy", "humidity", "illuminance", "level", "position", "power", "temperature"
] as Set

definition(
    name: "Hub Flow Builder Flow",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    parent: "rcHubFlowBuilder:Hub Flow Builder",
    description: "Child flow execution engine for Hub Flow Builder with Required Expressions, solar offsets, multi-branch IF/ELSE-IF/ELSE, stateful mid-flow Waits, Capture/Restore, Dry-Run simulation, and per-flow In-Use-By device binding.",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    installOnOpen: true,
    oauth: false
)

preferences {
    page(name: "childFlowPage")
}

Boolean isFlowPaused() {
    return (state.flowPaused == true)
}

void installed() {
    if (state.flowPaused == null) state.flowPaused = false
    if (!state.baseFlowName) {
        state.baseFlowName = stripHtmlBadge((app.label ?: "New Flow").toString())
    }
    Map doc = getFlowDocument()
    syncLocalVarState(doc)
    syncBoundDevices(doc)
    initializeFlowRuntime()
}

void updated() {
    Map doc = getFlowDocument()
    syncLocalVarState(doc)
    syncBoundDevices(doc)
    initializeFlowRuntime()
}

void uninstalled() {
    try {
        evictParsedDocCache()
        removeAllInUseGlobalVar()
        unschedule()
        unsubscribe()
        parent?.notifyChildFlowRemoved(app.id as Long)
    } catch (Exception e) {
        logDebug("Uninstall cleanup note: ${e.message}")
    }
}

void evictParsedDocCache() {
    if (app?.id == null) return
    String pfx = "${app.id}:"
    PARSED_DOC_CACHE.keySet().removeIf { String k -> k != null && k.startsWith(pfx) }
}

void prewarmChildFlowCache() {
    try {
        getFlowDocument()
    } catch (Exception ignored) {}
}

String getCleanFlowName() {
    String base = (state.baseFlowName ?: "").toString().trim()
    if (base) return base
    return stripHtmlBadge(app.label ?: "Flow #${app.id}")
}

String stripHtmlBadge(String rawLabel) {
    if (!rawLabel) return ""
    return HTML_BADGE_PATTERN.matcher(rawLabel).replaceAll("").trim()
}

String normalizeOriginFromActor(String actor, String explicitOrigin = null) {
    if (explicitOrigin != null && explicitOrigin.trim()) {
        return explicitOrigin.trim()
    }
    String a = (actor ?: "UI").toString().trim()
    if (a.equalsIgnoreCase("Basic Rule Import") || a.equalsIgnoreCase("Basic Rules Import")) {
        return "Import from Basic Rules"
    }
    if (a.equalsIgnoreCase("JSON Bundle Import") || a.equalsIgnoreCase("JSON Import")) {
        return "Import from JSON"
    }
    if (a.toLowerCase().endsWith(" import") && a.length() > 7) {
        return "Import from " + a.substring(0, a.length() - 7).trim()
    }
    if (a.equalsIgnoreCase("MCP")) {
        return "Created via MCP"
    }
    return "Manually"
}

String resolveFlowOrigin(Map rawDoc = null) {
    String cur = (state.origin ?: "").toString().trim()
    if (cur) return cur
    String docOrig = (rawDoc?.origin ?: "").toString().trim()
    if (docOrig) {
        state.origin = docOrig
        return docOrig
    }
    String inferred = "Manually"
    List trace = getRecentTraceList()
    for (int i = trace.size() - 1; i >= 0; i--) {
        def item = trace[i]
        String msg = (item instanceof Map ? item.message : "")?.toString() ?: ""
        if (msg.startsWith("Created flow")) {
            def m = ORIGIN_VIA_PATTERN.matcher(msg)
            if (m.find()) {
                inferred = normalizeOriginFromActor(m.group(1)?.trim(), null)
            }
            break
        }
    }
    state.origin = inferred
    return inferred
}

Long resolveFlowCreatedAt(Map rawDoc = null) {
    if (state.createdAt instanceof Number && ((Number) state.createdAt).longValue() > 0L) {
        return ((Number) state.createdAt).longValue()
    }
    if (rawDoc?.createdAt instanceof Number && ((Number) rawDoc.createdAt).longValue() > 0L) {
        Long dt = ((Number) rawDoc.createdAt).longValue()
        state.createdAt = dt
        return dt
    }
    Long inferredTs = null
    List trace = getRecentTraceList()
    for (int i = trace.size() - 1; i >= 0; i--) {
        def item = trace[i]
        if (item instanceof Map && item.ts instanceof Number) {
            if (inferredTs == null) inferredTs = ((Number) item.ts).longValue()
            String msg = (item.message ?: "").toString()
            if (msg.startsWith("Created flow")) {
                inferredTs = ((Number) item.ts).longValue()
                break
            }
        }
    }
    if (inferredTs == null && state.updatedAt instanceof Number) {
        inferredTs = ((Number) state.updatedAt).longValue()
    }
    if (inferredTs != null && inferredTs > 0L) {
        state.createdAt = inferredTs
    }
    return inferredTs
}

Long resolveLastModifiedAt(Map rawDoc = null) {
    if (state.lastModifiedAt instanceof Number && ((Number) state.lastModifiedAt).longValue() > 0L) {
        return ((Number) state.lastModifiedAt).longValue()
    }
    if (state.updatedAt instanceof Number && ((Number) state.updatedAt).longValue() > 0L) {
        Long ut = ((Number) state.updatedAt).longValue()
        state.lastModifiedAt = ut
        return ut
    }
    return resolveFlowCreatedAt(rawDoc)
}

Long resolveLastTriggeredAt() {
    if (state.lastTriggeredAt instanceof Number && ((Number) state.lastTriggeredAt).longValue() > 0L) {
        return ((Number) state.lastTriggeredAt).longValue()
    }
    if (state.lastTriggerContext instanceof Map && state.lastTriggerContext.ts instanceof Number) {
        Long cts = ((Number) state.lastTriggerContext.ts).longValue()
        if (cts > 0L) {
            state.lastTriggeredAt = cts
            return cts
        }
    }
    List trace = getRecentTraceList()
    for (int i = 0; i < trace.size(); i++) {
        def item = trace[i]
        if (item instanceof Map && item.ts instanceof Number) {
            String cat = (item.category ?: "").toString()
            String msg = (item.message ?: "").toString()
            if ((cat == "trigger" || cat == "manual") && msg.startsWith("Triggered")) {
                Long tts = ((Number) item.ts).longValue()
                state.lastTriggeredAt = tts
                return tts
            }
        }
    }
    return null
}

Long resolveRunCount() {
    if (state.runCount instanceof Number && ((Number) state.runCount).longValue() >= 0L) {
        return ((Number) state.runCount).longValue()
    }
    long cnt = 0L
    List trace = getRecentTraceList()
    trace.each { def item ->
        if (item instanceof Map) {
            String cat = (item.category ?: "").toString()
            String msg = (item.message ?: "").toString()
            if ((cat == "trigger" || cat == "manual") && msg.startsWith("Triggered")) {
                cnt++
            }
        }
    }
    state.runCount = cnt
    return cnt
}

int resolveFlowVersion() {
    if (state.flowVersion instanceof Number && ((Number) state.flowVersion).intValue() >= 1) {
        return ((Number) state.flowVersion).intValue()
    }
    return 1
}

List<Map> collectOutgoingFlowLinks(Map doc) {
    List<Map> links = []
    if (doc == null || !(doc.nodes instanceof List)) return links
    Set<String> seen = new HashSet<String>()
    Closure inspectAct = { String type, Map cfg ->
        if (cfg == null) return
        if (type == "runFlow") {
            Long tId = (cfg.targetFlowId != null && cfg.targetFlowId.toString().trim().isLong()) ? cfg.targetFlowId.toString().trim().toLong() : null
            if (tId != null && tId > 0L) {
                String tType = (cfg.targetType?.toString() == "ruleMachine") ? "ruleMachine" : "flow"
                String op = (cfg.operation ?: "run").toString()
                String k = "${tType}:${tId}:${op}"
                if (!seen.contains(k)) {
                    seen.add(k)
                    links << [targetType: tType, targetFlowId: tId, operation: op]
                }
            }
        } else if (type == "cancelPendingWaits") {
            Long tId = (cfg.targetFlowId != null && cfg.targetFlowId.toString().trim().isLong()) ? cfg.targetFlowId.toString().trim().toLong() : null
            if (tId != null && tId > 0L && (app?.id == null || tId != (app.id as Long))) {
                String k = "flow:${tId}:cancelWaits"
                if (!seen.contains(k)) {
                    seen.add(k)
                    links << [targetType: "flow", targetFlowId: tId, operation: "cancelWaits"]
                }
            }
        }
    }
    ((List) doc.nodes).each { def n ->
        if (!(n instanceof Map) || n.kind != "action") return
        String tp = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        inspectAct(tp, cfg)
        if (tp == "repeatAction" && cfg.action instanceof Map) {
            inspectAct((cfg.action.type ?: "").toString(), (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:])
        }
    }
    return links
}

Map computeScheduleSummary(Map doc) {
    long nowMs = now()
    Boolean paused = isFlowPaused()
    Long earliest = null
    String earliestLabel = null
    List<String> configured = []

    List nodes = (doc?.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def n ->
        if (!(n instanceof Map) || n.kind != "trigger" || n.disabled == true) return
        String tType = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (tType == "timeOfDay") {
            String tVar = (cfg.timeVariable ?: "").toString().trim()
            boolean isVar = (cfg.timeSource?.toString() == "variable" || tVar != "")
            String clk = isVar ? resolveHubVarClockHHmm(tVar, (cfg.time ?: "00:00").toString()) : (cfg.time ?: "00:00").toString()
            String lbl = isVar ? "At %${tVar}% (${clk})" : "At ${clk}"
            configured << lbl
            if (!paused) {
                Long ep = computeNextOccurrenceEpoch("clock", clk, 0)
                if (ep != null && (earliest == null || ep < earliest)) {
                    earliest = ep
                    earliestLabel = lbl
                }
            }
        } else if (tType == "periodic") {
            String cronEx = (cfg.cronExpression ?: "").toString().trim()
            String pLbl = cronEx ? "Cron ${cronEx}" : "Every ${cfg.everyValue ?: 5} ${cfg.everyUnit ?: 'minutes'}"
            configured << pLbl
        } else if (tType == "sunriseSunset") {
            String anchor = (cfg.anchor ?: "sunset").toString()
            int offMin = ((cfg.offsetMinutes ?: 0) as int)
            String lbl = formatTimePointLabel(anchor, "00:00", offMin)
            configured << lbl
            if (!paused) {
                Long ep = computeNextOccurrenceEpoch(anchor, "00:00", offMin)
                if (ep != null && (earliest == null || ep < earliest)) {
                    earliest = ep
                    earliestLabel = lbl
                }
            }
        }
    }

    if (!paused) {
        Map trigTimers = (state.triggerStaysTimers instanceof Map) ? (Map) state.triggerStaysTimers : [:]
        trigTimers.values().each { def t ->
            if (t instanceof Map && t.deadlineEpoch instanceof Number) {
                long ep = ((Number) t.deadlineEpoch).longValue()
                if (ep > nowMs && (earliest == null || ep < earliest)) {
                    earliest = ep
                    earliestLabel = "Trigger stays timer"
                }
            }
        }
        getPendingWaitsList().each { def w ->
            if (w instanceof Map) {
                Long due = (w.resumeEpoch ?: w.holdDeadlineEpoch ?: w.timeoutEpoch) as Long
                if (due != null && due > nowMs && (earliest == null || due < earliest)) {
                    earliest = due
                    earliestLabel = (w.timeoutEpoch != null && due == (w.timeoutEpoch as Long)) ? "Wait timeout" : "Active wait"
                }
            }
        }
        Map repeats = (state.activeRepeats instanceof Map) ? (Map) state.activeRepeats : [:]
        repeats.values().each { def r ->
            if (r instanceof Map && r.nextTickEpoch instanceof Number) {
                long ep = ((Number) r.nextTickEpoch).longValue()
                if (ep > nowMs && (earliest == null || ep < earliest)) {
                    earliest = ep
                    earliestLabel = "Repeat loop"
                }
            }
        }
    }

    return [
        nextEpoch          : earliest,
        nextLabel          : earliestLabel,
        configuredSchedules: configured
    ]
}

Map getFlowDocument() {
    if (state.flowJson instanceof String && (state.flowJson as String).trim()) {
        String raw = state.flowJson as String
        String cacheKey = "${app?.id ?: 0}:${state.updatedAt ?: 0L}:${raw.hashCode()}"
        Map cached = PARSED_DOC_CACHE.get(cacheKey)
        if (cached != null) return cached
        try {
            Object parsed = new JsonSlurper().parseText(raw)
            if (parsed instanceof Map) {
                Map docMap = new LinkedHashMap((Map) parsed)
                docMap.origin = resolveFlowOrigin(docMap)
                Long cAt = resolveFlowCreatedAt(docMap)
                if (cAt != null) docMap.createdAt = cAt
                evictParsedDocCache()
                PARSED_DOC_CACHE.put(cacheKey, docMap)
                return docMap
            }
        } catch (Exception e) {
            logDebug("Failed to parse state.flowJson: ${e.message}")
        }
    }
    return [
        version           : 1,
        origin            : resolveFlowOrigin(null),
        createdAt         : resolveFlowCreatedAt(null),
        retriggerMode     : "restart",
        logging           : ["triggers", "actions"],
        requiredExpression: [enabled: false, operator: "all", cancelPendingOnFalse: false, conditions: []],
        nodes             : [],
        edges             : []
    ]
}

Map configureFromParent(String flowName, Map doc, Boolean pausedFlag = null, Boolean isUpdate = true, String actor = "UI", String explicitOrigin = null, Long explicitCreatedAt = null, Integer explicitFlowVersion = null) {
    String src = (actor ?: "UI").toString()
    String cleanName = stripHtmlBadge(flowName ?: getCleanFlowName()) ?: "Flow #${app.id}"
    state.baseFlowName = cleanName
    if (pausedFlag != null) {
        state.flowPaused = (pausedFlag == true)
    } else if (state.flowPaused == null) {
        state.flowPaused = false
    }

    Map cleanDoc = new LinkedHashMap(doc ?: [:])
    long nowTs = now()
    if (!isUpdate || !state.origin) {
        String origVal = isUpdate
            ? resolveFlowOrigin(cleanDoc)
            : normalizeOriginFromActor(src, explicitOrigin ?: (cleanDoc.origin ? cleanDoc.origin.toString() : null))
        state.origin = origVal
    }
    if (!isUpdate || state.createdAt == null) {
        Long cTs = isUpdate
            ? (resolveFlowCreatedAt(cleanDoc) ?: nowTs)
            : (explicitCreatedAt ?: ((cleanDoc.createdAt instanceof Number && ((Number) cleanDoc.createdAt).longValue() > 0L) ? ((Number) cleanDoc.createdAt).longValue() : nowTs))
        state.createdAt = cTs
    }
    cleanDoc.origin = state.origin
    cleanDoc.createdAt = state.createdAt

    int nextVer = (explicitFlowVersion != null && explicitFlowVersion.intValue() >= 1)
        ? explicitFlowVersion.intValue()
        : (isUpdate ? (resolveFlowVersion() + 1) : 1)
    state.flowVersion = nextVer

    String serialized = JsonOutput.toJson(cleanDoc)
    state.flowJson = serialized
    state.updatedAt = nowTs
    state.lastModifiedAt = nowTs
    evictParsedDocCache()
    PARSED_DOC_CACHE.put("${app?.id ?: 0}:${state.updatedAt}:${serialized.hashCode()}", cleanDoc)

    state.pendingWaits = []
    state.activeRepeats = [:]
    state.crossingState = [:]
    state.triggerStaysTimers = [:]

    syncLocalVarState(cleanDoc)
    recordTrace("config", "${isUpdate ? 'Updated' : 'Created'} flow v${nextVer} (paused=${state.flowPaused}, via ${src})")

    syncBoundDevices(cleanDoc)
    initializeFlowRuntime()
    return getFlowMetadataSummary(cleanDoc)
}

Map updateFlowNameFromParent(String newName, String actor = "UI", Integer explicitFlowVersion = null) {
    String src = (actor ?: "UI").toString()
    String clean = stripHtmlBadge(newName ?: "")
    String prevName = getCleanFlowName()
    if (clean && clean != prevName) {
        long nowTs = now()
        int nextVer = (explicitFlowVersion != null && explicitFlowVersion.intValue() >= 1)
            ? explicitFlowVersion.intValue()
            : (resolveFlowVersion() + 1)
        state.baseFlowName = clean
        state.flowVersion = nextVer
        state.updatedAt = nowTs
        state.lastModifiedAt = nowTs
        recordTrace("config", "Renamed flow to '${clean}' (v${nextVer}, via ${src})")
        refreshAppLabelBadge()
    }
    return getFlowMetadataSummary()
}

Map setPausedFromParent(Boolean pauseFlag, String actor = "UI", Boolean suppressChildInfoLog = false) {
    String src = (actor ?: "UI").toString()
    state.flowPaused = (pauseFlag == true)
    Map doc = getFlowDocument()
    if (state.flowPaused == true) {
        state.triggerStaysTimers = [:]
        recordTrace("status", "Flow paused (via ${src})")
        if (!suppressChildInfoLog) {
            log.info "[${getCleanFlowName()}] Flow paused (via ${src})"
        }
    } else {
        recordTrace("status", "Flow resumed (via ${src})")
        if (!suppressChildInfoLog) {
            log.info "[${getCleanFlowName()}] Flow resumed (via ${src})"
        }
    }
    initializeFlowRuntime()
    return getFlowMetadataSummary(doc)
}

void syncBoundDevices(Map doc) {
    Set<Long> devIds = collectReferencedDeviceIds(doc)
    List actuatorWrappers = []
    List sensorWrappers = []
    devIds.each { Long dId ->
        def dev = resolveDevice(dId)
        if (dev != null) {
            boolean isAct = false
            boolean isSen = false
            try {
                isAct = dev.hasCapability("Actuator") || (dev.supportedCommands && !dev.supportedCommands.isEmpty())
                isSen = dev.hasCapability("Sensor") || (dev.supportedAttributes && !dev.supportedAttributes.isEmpty())
            } catch (Exception ignored) {
                isAct = true
            }
            if (isAct) actuatorWrappers << dev
            if (isSen) sensorWrappers << dev
        }
    }
    try {
        app.updateSetting("boundActuators", [type: "capability.actuator", value: actuatorWrappers])
    } catch (Exception e) {
        logDebug("boundActuators sync note: ${e.message}")
    }
    try {
        app.updateSetting("boundSensors", [type: "capability.sensor", value: sensorWrappers])
    } catch (Exception e) {
        logDebug("boundSensors sync note: ${e.message}")
    }
}

def resolveDevice(def rawId) {
    if (rawId == null) return null
    String idStr = rawId.toString().trim()
    if (!idStr || !idStr.isLong()) return null
    Long targetId = idStr.toLong()

    def found = null
    if (settings?.boundActuators) {
        Collection coll = (settings.boundActuators instanceof Collection) ? settings.boundActuators : [settings.boundActuators]
        found = coll.find { it != null && (it.id as Long) == targetId }
        if (found != null) return found
    }
    if (settings?.boundSensors) {
        Collection coll = (settings.boundSensors instanceof Collection) ? settings.boundSensors : [settings.boundSensors]
        found = coll.find { it != null && (it.id as Long) == targetId }
        if (found != null) return found
    }
    return parent?.resolveAuthorizedDevice(targetId)
}

Set<Long> collectReferencedDeviceIds(Map doc) {
    Set<Long> ids = new LinkedHashSet<Long>()
    if (doc == null) return ids
    Closure addFromCfg = { Map cfg ->
        if (cfg == null) return
        if (cfg.deviceIds instanceof Collection) {
            cfg.deviceIds.each { item ->
                if (item != null && item.toString().trim().isLong()) ids.add(item.toString().trim().toLong())
            }
        }
        if (cfg.sensorDeviceIds instanceof Collection) {
            cfg.sensorDeviceIds.each { item ->
                if (item != null && item.toString().trim().isLong()) ids.add(item.toString().trim().toLong())
            }
        }
        if (cfg.deviceId != null && cfg.deviceId.toString().trim().isLong()) {
            ids.add(cfg.deviceId.toString().trim().toLong())
        }
        if (cfg.compareSource == "device" && cfg.compareDeviceId != null && cfg.compareDeviceId.toString().trim().isLong()) {
            ids.add(cfg.compareDeviceId.toString().trim().toLong())
        }
        if (cfg.sourceDeviceId != null && cfg.sourceDeviceId.toString().trim().isLong()) {
            ids.add(cfg.sourceDeviceId.toString().trim().toLong())
        }
        if (cfg.wrapperDeviceId != null && cfg.wrapperDeviceId.toString().trim().isLong()) {
            ids.add(cfg.wrapperDeviceId.toString().trim().toLong())
        }
    }
    if (doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression) { Map c ->
            addFromCfg((c.config instanceof Map) ? (Map) c.config : c)
        }
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map)) return
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        addFromCfg(cfg)
        walkConditionGroupItems(cfg) { Map c ->
            addFromCfg((c.config instanceof Map) ? (Map) c.config : c)
        }
        if (cfg.branches instanceof List) {
            cfg.branches.each { b ->
                if (b instanceof Map) {
                    walkConditionGroupItems((Map) b) { Map c ->
                        addFromCfg((c.config instanceof Map) ? (Map) c.config : c)
                    }
                }
            }
        }
        if (cfg.action instanceof Map) {
            addFromCfg((cfg.action.config instanceof Map) ? (Map) cfg.action.config : (Map) cfg.action)
        }
        if (cfg.actions instanceof List) {
            ((List) cfg.actions).each { def ao ->
                if (ao instanceof Map) addFromCfg((ao.config instanceof Map) ? (Map) ao.config : (Map) ao)
            }
        }
        if (cfg.stopWhen instanceof Map) {
            walkConditionGroupItems((Map) cfg.stopWhen) { Map c ->
                addFromCfg((c.config instanceof Map) ? (Map) c.config : c)
            }
        }
    }
    return ids
}

Map simulateFlowDryRun() {
    Map doc = getFlowDocument()
    Boolean reqEnabled = isReqExprEnabled(doc)
    Map reqEval = (reqEnabled && doc.requiredExpression instanceof Map)
        ? evaluateConditionGroupMap((Map) doc.requiredExpression, null, true)
        : [passed: true, operator: "all", details: []]

    List<Map> simSteps = []
    List<String> entryTargets = findEntryActionTargets(doc)
    entryTargets.each { String targetId ->
        executeFromNode(doc, targetId, "dryrun_${now()}", true, simSteps)
    }
    logDebug("Simulated dry-run: wouldExecute=${!isFlowPaused() && reqEval.passed == true}, steps=${simSteps.size()}")

    return [
        success              : true,
        flowId               : (app.id as Long),
        name                 : getCleanFlowName(),
        paused               : isFlowPaused(),
        requiredExpression   : [
            enabled: reqEnabled,
            passed : (reqEval.passed == true),
            details: reqEval.details
        ],
        wouldExecuteOnTrigger: (!isFlowPaused() && reqEval.passed == true),
        simulatedPath        : simSteps
    ]
}

Map getLiveEvaluationSnapshot(Map doc = null, Boolean quietEval = true) {
    Map d = doc ?: getFlowDocument()
    Boolean reqEnabled = isReqExprEnabled(d)
    Map reqEval = (reqEnabled && d.requiredExpression instanceof Map)
        ? evaluateConditionGroupMap((Map) d.requiredExpression, null, quietEval)
        : [passed: true, operator: "all", details: []]

    Map nodeStatus = [:]
    List nodes = (d.nodes instanceof List) ? (List) d.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map)) return
        String nId = n.id.toString()
        if (n.kind == "decision") {
            nodeStatus[nId] = evaluateDecisionNode((Map) n, quietEval)
        } else if (n.kind == "wait" && n.type == "waitForConditions") {
            Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
            nodeStatus[nId] = evaluateConditionGroupMap(cfg, null, quietEval)
        }
    }

    long nowMs = now()
    List activeWaitsOut = getPendingWaitsList().collect { w ->
        Map m = new LinkedHashMap((Map) w)
        Long due = (m.resumeEpoch ?: m.holdDeadlineEpoch ?: m.timeoutEpoch) as Long
        m.remainingSeconds = (due != null) ? Math.max((int) Math.ceil((due - nowMs) / 1000.0d), 0) : null
        return m
    }

    return [
        requiredExpression: reqEval,
        nodeEvaluations   : nodeStatus,
        pendingWaits      : activeWaitsOut,
        activeRepeats     : (state.activeRepeats ?: [:])
    ]
}

Map getFlowMetadataSummary(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    Boolean paused = isFlowPaused()
    Boolean reqEnabled = isReqExprEnabled(d)
    Boolean reqTrue = reqEnabled ? evaluateRequiredExpressionCurrent(d, true) : true
    List waits = getPendingWaitsList()
    List trace = getRecentTraceList()
    Long lastRunTs = trace ? (trace[0].ts as Long) : null

    String badge = "Active"
    if (paused) badge = "Paused"
    else if (!waits.isEmpty()) badge = "Waiting (${waits.size()})"
    else if (reqEnabled && !reqTrue) badge = "Required Expression false"

    List<Map> localDefs = getLocalVarDefs(d)
    Long lastModTs = resolveLastModifiedAt(d)
    Map sched = computeScheduleSummary(d)
    return [
        id                     : (app.id as Long),
        name                   : getCleanFlowName(),
        flowVersion            : resolveFlowVersion(),
        origin                 : resolveFlowOrigin(d),
        createdAt              : resolveFlowCreatedAt(d),
        lastModifiedAt         : lastModTs,
        lastTriggeredAt        : resolveLastTriggeredAt(),
        runCount               : resolveRunCount(),
        nextScheduleEpoch      : sched.nextEpoch,
        nextScheduleLabel      : sched.nextLabel,
        configuredSchedules    : sched.configuredSchedules,
        outgoingFlowLinks      : collectOutgoingFlowLinks(d),
        paused                 : paused,
        requiredExpressionUsed : reqEnabled,
        requiredExpressionState: reqTrue,
        pendingWaitCount       : waits.size(),
        statusBadge            : badge,
        referencedDeviceIds    : new ArrayList<Long>(collectReferencedDeviceIds(d)),
        referencedHubVars      : new ArrayList<String>(collectReferencedHubVars(d)).sort { String a, String b -> a.toLowerCase() <=> b.toLowerCase() },
        localVarNames          : localDefs.collect { it.name as String },
        localVarCount          : localDefs.size(),
        triggerCount           : ((d.nodes instanceof List) ? ((List) d.nodes).count { it instanceof Map && it.kind == "trigger" } : 0),
        nodeCount              : ((d.nodes instanceof List) ? ((List) d.nodes).size() : 0),
        lastActivityAt         : lastRunTs,
        updatedAt              : lastModTs
    ]
}

Map getFullFlowPayload() {
    Map doc = getFlowDocument()
    Map summary = getFlowMetadataSummary(doc)
    summary.document = doc
    summary.localVariableValues = getLocalVariablesLiveMap(doc)
    summary.hubVariables = parent?.buildHubVariablesCatalog() ?: []
    summary.liveStatus = getLiveEvaluationSnapshot(doc, true)
    summary.recentTrace = getRecentTraceList()
    return summary
}

Map getLiveStatusPayload() {
    Map doc = getFlowDocument()
    Map<String, Map> devStates = [:]
    collectReferencedDeviceIds(doc).each { Long dId ->
        def dev = resolveDevice(dId)
        if (dev != null) {
            Map<String, Object> attrs = [:]
            try {
                [
                    "acceleration", "alarm", "battery", "carbonMonoxide", "colorMode", "colorTemperature",
                    "contact", "coolingSetpoint", "door", "doubleTapped", "energy", "heatingSetpoint",
                    "held", "hue", "humidity", "illuminance", "level", "lock", "motion", "position",
                    "power", "presence", "pushed", "released", "saturation", "shock", "smoke", "sound",
                    "speed", "switch", "temperature", "thermostatFanMode", "thermostatMode",
                    "thermostatOperatingState", "valve", "volume", "water", "windowShade"
                ].each { String a ->
                    def v = dev.currentValue(a)
                    if (v != null) attrs[a] = v
                }
            } catch (Exception ignored) {}
            devStates[dId.toString()] = attrs
        }
    }
    Map sched = computeScheduleSummary(doc)
    return [
        success            : true,
        id                 : (app.id as Long),
        flowVersion        : resolveFlowVersion(),
        paused             : isFlowPaused(),
        lastModifiedAt     : resolveLastModifiedAt(doc),
        lastTriggeredAt    : resolveLastTriggeredAt(),
        runCount           : resolveRunCount(),
        nextScheduleEpoch  : sched.nextEpoch,
        nextScheduleLabel  : sched.nextLabel,
        configuredSchedules: sched.configuredSchedules,
        curMode            : (location?.mode ?: "").toString(),
        hsmStatus          : (location?.hsmStatus ?: "disarmed").toString(),
        showLiveValues     : (parent?.isShowCanvasLiveValues() != false),
        deviceStates       : devStates,
        localVariableValues: getLocalVariablesLiveMap(doc),
        hubVariables       : (parent?.buildHubVariablesCatalog() ?: []),
        liveStatus         : getLiveEvaluationSnapshot(doc, true),
        recentTrace        : getRecentTraceList()
    ]
}

void refreshAppLabelBadge(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    String base = getCleanFlowName()
    Boolean paused = isFlowPaused()
    List waits = getPendingWaitsList()
    Boolean reqEnabled = isReqExprEnabled(d)
    Boolean reqTrue = (state.reqExprState != null) ? (state.reqExprState as Boolean) : evaluateRequiredExpressionCurrent(d, true)

    String suffix = ""
    if (paused) {
        suffix = " <span class='text-hubitat-danger'>(Paused)</span>"
    } else if (!waits.isEmpty()) {
        suffix = " <span style='color:var(--primary-color,#3f51b5)'>(Waiting)</span>"
    } else if (reqEnabled && !reqTrue) {
        suffix = " <span class='text-hubitat-danger'>(Required Expression false)</span>"
    }
    String desired = "${base}${suffix}"
    if (app.label != desired) {
        app.updateLabel(desired)
    }
}

void recordTrace(String category, String message) {
    List trace = (state.executionTrace instanceof List) ? new ArrayList((List) state.executionTrace) : []
    trace.add(0, [ts: now(), category: category, message: message.take(260)])
    if (trace.size() > MAX_TRACE_ENTRIES) {
        trace = new ArrayList(trace.subList(0, MAX_TRACE_ENTRIES))
    }
    state.executionTrace = trace
}

List getRecentTraceList() {
    return (state.executionTrace instanceof List) ? (List) state.executionTrace : []
}

void logFlow(Map doc, String category, String msg) {
    List enabled = (doc?.logging instanceof List) ? (List) doc.logging : []
    if (enabled.any { it?.toString()?.equalsIgnoreCase(category) }) {
        log.info "[${getCleanFlowName()}] ${msg}"
    } else if (parent?.isDebugEnabled() == true) {
        log.debug "[Hub Flow Builder Flow #${app.id}] (${category}) ${msg}"
    }
}

void logDebug(String msg) {
    if (parent?.isDebugEnabled() == true) {
        log.debug "[Hub Flow Builder Flow #${app.id}] ${msg}"
    }
}

Map findNodeById(Map doc, String nodeId) {
    if (!nodeId || !(doc?.nodes instanceof List)) return null
    return (Map) ((List) doc.nodes).find { it instanceof Map && it.id?.toString() == nodeId }
}

List<String> findNextTargets(Map doc, String fromId, String portName = "next") {
    if (!fromId || !(doc?.edges instanceof List)) return []
    List<String> out = []
    ((List) doc.edges).each { e ->
        if (e instanceof Map && e.from?.toString() == fromId) {
            String p = (e.port ?: "next").toString()
            if (p == portName && e.to != null) {
                out << e.to.toString()
            }
        }
    }
    return out
}

List<Long> extractDeviceIds(Map cfg) {
    List<Long> out = []
    if (cfg == null) return out
    if (cfg.deviceIds instanceof Collection) {
        cfg.deviceIds.each { v ->
            if (v != null && v.toString().trim().isLong()) out << v.toString().trim().toLong()
        }
    } else if (cfg.deviceId != null && cfg.deviceId.toString().trim().isLong()) {
        out << cfg.deviceId.toString().trim().toLong()
    }
    return out
}

int resolveDurationSeconds(Map cfg, Map doc = null) {
    if (cfg == null) return 0
    if (cfg.secondsVar != null && cfg.secondsVar.toString().trim() != "") {
        Map d = doc ?: getFlowDocument()
        Double vSec = resolveNumericWithVar(d, null, cfg.secondsVar, -1d)
        if (vSec != null && vSec >= 0d) {
            return Math.max((int) Math.round(vSec), 0)
        }
    }
    int h = ((cfg.hours ?: 0) as int)
    int m = ((cfg.minutes ?: 0) as int)
    int s = ((cfg.seconds ?: 0) as int)
    if (h == 0 && m == 0 && s == 0 && cfg.staysSeconds != null) {
        return Math.max((cfg.staysSeconds as int), 0)
    }
    if (h == 0 && m == 0 && s == 0 && cfg.intervalSeconds != null) {
        return Math.max((cfg.intervalSeconds as int), 0)
    }
    return Math.max((h * 3600) + (m * 60) + s, 0)
}

String formatDurationSeconds(int sec) {
    if (sec <= 0) return "0s"
    int h = (int) (sec / 3600)
    int m = (int) ((sec % 3600) / 60)
    int s = sec % 60
    List<String> parts = []
    if (h > 0) parts << "${h}h"
    if (m > 0) parts << "${m}m"
    if (s > 0 || parts.isEmpty()) parts << "${s}s"
    return parts.join(" ")
}

String formatTimePointLabel(String refType, String clockStr, int offsetMin) {
    if (refType == "sunrise" || refType == "sunset") {
        String cap = refType.capitalize()
        if (offsetMin == 0) return cap
        return offsetMin > 0 ? "${cap} +${offsetMin}m" : "${cap} ${offsetMin}m"
    }
    return clockStr ?: "00:00"
}

Boolean compareNumeric(double actual, String op, double target) {
    switch (op) {
        case "lt": case "<": return actual < target
        case "lte": case "<=": return actual <= target
        case "gt": case ">": return actual > target
        case "gte": case ">=": return actual >= target
        case "eq": case "==": return Math.abs(actual - target) < 0.0001d
        case "neq": case "!=": return Math.abs(actual - target) >= 0.0001d
        default: return false
    }
}

String formatOp(String op) {
    switch (op) {
        case "lt": return "<"
        case "lte": return "<="
        case "gt": return ">"
        case "gte": return ">="
        case "eq": return "=="
        case "neq": return "!="
        default: return op
    }
}

Double parseDoubleSafe(def raw) {
    if (raw == null) return null
    if (raw instanceof Number) {
        double d = ((Number) raw).doubleValue()
        return (Double.isNaN(d) || Double.isInfinite(d)) ? null : d
    }
    String s = raw.toString().trim()
    if (!s) return null
    try {
        double d = Double.parseDouble(s)
        return (Double.isNaN(d) || Double.isInfinite(d)) ? null : d
    } catch (Exception ignored) {
        def m = LEADING_NUM_PATTERN.matcher(s)
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)) } catch (Exception ignored2) {}
        }
    }
    return null
}

int clampInt(def raw, int minVal, int maxVal, int fallback) {
    Double d = parseDoubleSafe(raw)
    if (d == null) return fallback
    int v = (int) Math.round(d)
    return Math.min(Math.max(v, minVal), maxVal)
}

String formatTs(Long ep) {
    if (ep == null || ep <= 0L) return "--"
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    return new Date(ep).format("yyyy-MM-dd HH:mm:ss", tz)
}

String escapeHtml(String s) {
    if (!s) return ""
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

String stripLibraryMarkers(String s) {
    return s ? LIB_MARKER_PATTERN.matcher(s).replaceAll("") : ""
}

#include rcHubFlowBuilder.HubFlowBuilderFlowActions
#include rcHubFlowBuilder.HubFlowBuilderFlowEngine
#include rcHubFlowBuilder.HubFlowBuilderFlowUI