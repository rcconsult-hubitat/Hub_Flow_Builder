import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field
import hubitat.helper.NetworkUtils
import hubitat.helper.RMUtils
import java.util.concurrent.ConcurrentHashMap

@Field static final int MAX_TRACE_ENTRIES = 50
@Field static final int MAX_SYNC_STEPS = 120
@Field static final int MAX_STATIC_FLOW_CACHE_ENTRIES = 256
@Field static ConcurrentHashMap<String, Map> PARSED_DOC_CACHE = new ConcurrentHashMap<String, Map>()
@Field static ConcurrentHashMap<Long, List<Map>> LIVE_TRACE_CACHE = new ConcurrentHashMap<Long, List<Map>>()
@Field static ConcurrentHashMap<Long, Boolean> TRACE_DIRTY_FLAGS = new ConcurrentHashMap<Long, Boolean>()
@Field static ConcurrentHashMap<Long, List<Map>> LIVE_EXEC_STEP_CACHE = new ConcurrentHashMap<Long, List<Map>>()
@Field static ConcurrentHashMap<Long, Long> LIVE_EXEC_SEQ_MAP = new ConcurrentHashMap<Long, Long>()
@Field Map simSandboxCtx = null
@Field static final java.util.regex.Pattern LIB_MARKER_PATTERN = ~/ \/\/ library marker [A-Za-z0-9_.:-]+, line \d+/
@Field static final java.util.regex.Pattern HTML_BADGE_PATTERN = ~/<span[^>]*>.*?<\/span>/
@Field static final java.util.regex.Pattern LEADING_NUM_PATTERN = ~/^\s*(-?\d+(?:\.\d+)?)/
@Field static final java.util.regex.Pattern GLOBAL_VAR_TOKEN_PATTERN = ~/%global\.([^%]+)%/
@Field static final java.util.regex.Pattern URL_QUERY_REDACT_PATTERN = ~/\?[^\s"']+/
@Field static final java.util.regex.Pattern LOG_SECRET_KV_PATTERN = ~/(?i)(access_token|editor_key|api_key|apikey|authorization|x-editor-key)(\s*[=:]\s*)(Bearer\s+)?([^\s&"',;}\]]+)/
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
@Field static final Set<String> LIVE_STATUS_ATTR_SET = [
    "acceleration", "alarm", "battery", "carbonMonoxide", "colorMode", "colorTemperature",
    "contact", "coolingSetpoint", "door", "doubleTapped", "energy", "heatingSetpoint",
    "held", "hue", "humidity", "illuminance", "level", "lock", "motion", "numberOfButtons", "position",
    "power", "presence", "pushed", "released", "saturation", "shock", "smoke", "sound",
    "speed", "switch", "temperature", "thermostatFanMode", "thermostatMode",
    "thermostatOperatingState", "valve", "volume", "water", "windowShade"
] as Set

definition(
    name: "Hub Flow Builder Flow",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    version: "1.3.0",
    parent: "rcHubFlowBuilder:Hub Flow Builder",
    description: "Child flow execution engine for Hub Flow Builder with Required Expressions, solar offsets, multi-branch IF/ELSE-IF/ELSE, stateful mid-flow Waits, Capture/Restore, Dry-Run simulation, and per-flow In-Use-By device binding.",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    installOnOpen: true,
    singleThreaded: true,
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
    flushDeferredTraceToState()
    Map doc = getFlowDocument()
    syncLocalVarState(doc)
    syncBoundDevices(doc)
    initializeFlowRuntime()
}

void uninstalled() {
    try { unschedule() } catch (Exception e) { logDebug("Uninstall unschedule note: ${e.message ?: e.class.simpleName}") }
    try { unsubscribe() } catch (Exception e) { logDebug("Uninstall unsubscribe note: ${e.message ?: e.class.simpleName}") }
    try { removeAllInUseGlobalVar() } catch (Exception e) { logDebug("Uninstall globalVar note: ${e.message ?: e.class.simpleName}") }
    try {
        if (app?.id != null) {
            Long aid = app.id as Long
            LIVE_TRACE_CACHE.remove(aid)
            TRACE_DIRTY_FLAGS.remove(aid)
            LIVE_EXEC_STEP_CACHE.remove(aid)
            LIVE_EXEC_SEQ_MAP.remove(aid)
        }
        evictParsedDocCache()
        boolean clearAll = false
        try {
            clearAll = (parent == null || parent.isParentUninstalling() || (parent.getChildApps()?.size() ?: 0) <= 1)
        } catch (Exception e) {
            clearAll = true
            logDebug("Uninstall parent check note: ${e.message ?: e.class.simpleName}")
        }
        if (clearAll) {
            PARSED_DOC_CACHE.clear()
            LIVE_TRACE_CACHE.clear()
            TRACE_DIRTY_FLAGS.clear()
            LIVE_EXEC_STEP_CACHE.clear()
            LIVE_EXEC_SEQ_MAP.clear()
        }
    } catch (Exception e) {
        logDebug("Uninstall cache cleanup note: ${e.message ?: e.class.simpleName}")
    }
    try {
        if (app?.id != null && parent != null && !parent.isParentUninstalling()) {
            parent.notifyChildFlowRemoved(app.id as Long)
        }
    } catch (Exception e) {
        logDebug("Uninstall parent notify note: ${e.message ?: e.class.simpleName}")
    }
    try { state.clear() } catch (Exception e) { logDebug("Uninstall state note: ${e.message ?: e.class.simpleName}") }
}

void evictParsedDocCache() {
    if (app?.id == null) return
    String pfx = "${app.id}:"
    PARSED_DOC_CACHE.keySet().removeIf { String k -> k != null && k.startsWith(pfx) }
}

void pruneStaticMapIfOversized(ConcurrentHashMap map, Object keepKey = null) {
    if (map == null || map.size() <= MAX_STATIC_FLOW_CACHE_ENTRIES) return
    def iter = map.keySet().iterator()
    while (map.size() > MAX_STATIC_FLOW_CACHE_ENTRIES && iter.hasNext()) {
        Object k = iter.next()
        if (keepKey == null || k != keepKey) {
            map.remove(k)
        }
    }
}

void prewarmChildFlowCache() {
    try {
        getFlowDocument()
    } catch (Exception e) {
        logDebug("Child prewarm note: ${e.message}")
    }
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
    state.origin = "Manually"
    return "Manually"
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
        expandActionSpecs((Map) n).each { Map sp ->
            String tp = (sp.type ?: "").toString()
            Map cfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
            inspectAct(tp, cfg)
            if (tp == "repeatAction" && cfg.action instanceof Map) {
                inspectAct((cfg.action.type ?: "").toString(), (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:])
            }
        }
    }
    return links
}

List<Map> expandActionSpecs(Map actNode) {
    if (!(actNode instanceof Map) || actNode.kind != "action") return []
    String baseId = (actNode.id ?: "act").toString()
    String baseLbl = (actNode.label ?: baseId).toString()
    Map baseCfg = (actNode.config instanceof Map) ? (Map) actNode.config : [:]
    List<Map> specs = [[
        id    : baseId,
        nodeId: baseId,
        type  : (actNode.type ?: "").toString(),
        label : baseLbl,
        config: baseCfg
    ]]
    if (baseCfg.additionalActions instanceof List) {
        ((List) baseCfg.additionalActions).eachWithIndex { def subObj, int idx ->
            if (subObj instanceof Map) {
                Map sub = (Map) subObj
                String subId = (sub.id ?: "then${idx + 1}").toString()
                specs << [
                    id    : "${baseId}__${subId}",
                    nodeId: baseId,
                    type  : (sub.type ?: "").toString(),
                    label : baseLbl,
                    config: ((sub.config instanceof Map) ? (Map) sub.config : [:])
                ]
            }
        }
    }
    return specs
}

List<Map> expandTriggerSpecs(Map trigNode) {
    if (!(trigNode instanceof Map) || trigNode.kind != "trigger") return []
    String baseId = (trigNode.id ?: "trig").toString()
    String baseLbl = (trigNode.label ?: baseId).toString()
    Map baseCfg = (trigNode.config instanceof Map) ? (Map) trigNode.config : [:]
    List<Map> specs = [[
        id    : baseId,
        nodeId: baseId,
        type  : (trigNode.type ?: "").toString(),
        label : baseLbl,
        config: baseCfg
    ]]
    if (baseCfg.additionalTriggers instanceof List) {
        ((List) baseCfg.additionalTriggers).eachWithIndex { def subObj, int idx ->
            if (subObj instanceof Map) {
                Map sub = (Map) subObj
                String subId = (sub.id ?: "or${idx + 1}").toString()
                specs << [
                    id    : "${baseId}__${subId}",
                    nodeId: baseId,
                    type  : (sub.type ?: "").toString(),
                    label : baseLbl,
                    config: ((sub.config instanceof Map) ? (Map) sub.config : [:])
                ]
            }
        }
    }
    return specs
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
        expandTriggerSpecs((Map) n).each { Map sp ->
            String tType = (sp.type ?: "").toString()
            Map cfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
            if (tType == "timeOfDay") {
                String tVar = (cfg.timeVariable ?: "").toString().trim()
                boolean isVar = (cfg.timeSource?.toString() == "variable" || tVar != "")
                String clk = isVar ? resolveHubVarClockHHmm(tVar, (cfg.time ?: "00:00").toString()) : (cfg.time ?: "00:00").toString()
                String dispClk = formatClockHHmmForHub(clk)
                String lbl = isVar ? "At %${tVar}% (${dispClk})" : "At ${dispClk}"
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
            } else if (tType == "deviceHealth") {
                if (!configured.contains("Device Health Check (every 15m)")) {
                    configured << "Device Health Check (every 15m)"
                }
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
                pruneStaticMapIfOversized(PARSED_DOC_CACHE, cacheKey)
                return docMap
            }
        } catch (Exception e) {
            warnLog("Failed to parse state.flowJson: ${e.message}")
        }
    }
    return [
        version           : 1,
        origin            : resolveFlowOrigin(null),
        createdAt         : resolveFlowCreatedAt(null),
        retriggerMode     : "restart",
        rebootPolicy      : "default",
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
    state.lastModifiedActor = src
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
        state.lastModifiedActor = src
        recordTrace("config", "Renamed flow to '${clean}' (v${nextVer}, via ${src})")
        refreshAppLabelBadge()
        parent?.notifyChildFlowActivity(app?.id as Long)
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
            log.info "[Hub Flow Builder Flow #${app.id}] '${sanitizeLogMessage(getCleanFlowName())}': Flow paused (via ${sanitizeLogMessage(src)})"
        }
    } else {
        recordTrace("status", "Flow resumed (via ${src})")
        if (!suppressChildInfoLog) {
            log.info "[Hub Flow Builder Flow #${app.id}] '${sanitizeLogMessage(getCleanFlowName())}': Flow resumed (via ${sanitizeLogMessage(src)})"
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
        if (cfg.additionalTriggers instanceof List) {
            ((List) cfg.additionalTriggers).each { def sub ->
                if (sub instanceof Map) addFromCfg((sub.config instanceof Map) ? (Map) sub.config : (Map) sub)
            }
        }
        if (cfg.additionalActions instanceof List) {
            ((List) cfg.additionalActions).each { def sub ->
                if (sub instanceof Map) addFromCfg((sub.config instanceof Map) ? (Map) sub.config : (Map) sub)
            }
        }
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
    return simulateFlowInteractive([op: "full"])
}

Map<String, List<String>> getSimAttrEnumOptionsMap() {
    return [
        acceleration            : ["active", "inactive"],
        alarm                   : ["both", "off", "siren", "strobe"],
        carbonMonoxide          : ["clear", "detected"],
        contact                 : ["closed", "open"],
        door                    : ["closed", "closing", "open", "opening"],
        lock                    : ["locked", "unlocked"],
        motion                  : ["active", "inactive"],
        mute                    : ["muted", "unmuted"],
        naturalGas              : ["clear", "detected"],
        presence                : ["not present", "present"],
        shock                   : ["clear", "detected"],
        smoke                   : ["clear", "detected"],
        sound                   : ["detected", "not detected"],
        speed                   : ["auto", "high", "low", "medium", "medium-high", "medium-low", "off", "on"],
        status                  : ["paused", "playing", "stopped"],
        switch                  : ["off", "on"],
        tamper                  : ["clear", "detected"],
        thermostatFanMode       : ["auto", "circulate", "on"],
        thermostatMode          : ["auto", "cool", "emergency heat", "heat", "off"],
        thermostatOperatingState: ["cooling", "fan only", "heating", "idle", "pending cool", "pending heat"],
        valve                   : ["closed", "open"],
        water                   : ["dry", "wet"],
        windowShade             : ["closed", "open", "partially open"]
    ]
}

String advanceClockHHmm(String baseHHmm, int addSeconds) {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Calendar cal = Calendar.getInstance(tz)
    cal.setTimeInMillis(simNowMs())
    if (baseHHmm && HHMM_PATTERN.matcher(baseHHmm.trim()).matches()) {
        Map hm = parseHourMinute(baseHHmm.trim())
        cal.set(Calendar.HOUR_OF_DAY, hm.hour as int)
        cal.set(Calendar.MINUTE, hm.minute as int)
        cal.set(Calendar.SECOND, 0)
    }
    cal.add(Calendar.SECOND, Math.max(addSeconds, 0))
    return String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

Map normalizeSimSandbox(Map rawSb, Map doc) {
    Map sb = new LinkedHashMap()
    sb.doc = doc
    sb.devices = new LinkedHashMap()
    if (rawSb?.devices instanceof Map) {
        ((Map) rawSb.devices).each { def dK, def aObj ->
            if (dK != null && aObj instanceof Map) {
                Map copyA = new LinkedHashMap()
                ((Map) aObj).each { def aK, def aV -> if (aK != null) copyA[aK.toString()] = aV }
                ((Map) sb.devices)[dK.toString()] = copyA
            }
        }
    }
    sb.localVars = (rawSb?.localVars instanceof Map) ? new LinkedHashMap((Map) rawSb.localVars) : new LinkedHashMap()
    sb.globalVars = (rawSb?.globalVars instanceof Map) ? new LinkedHashMap((Map) rawSb.globalVars) : new LinkedHashMap()
    sb.captures = (rawSb?.captures instanceof Map) ? new LinkedHashMap((Map) rawSb.captures) : new LinkedHashMap()
    sb.triggerContext = (rawSb?.triggerContext instanceof Map) ? new LinkedHashMap((Map) rawSb.triggerContext) : null
    sb.mode = (rawSb?.mode != null) ? rawSb.mode.toString().trim() : ""
    sb.hsmStatus = (rawSb?.hsmStatus != null) ? rawSb.hsmStatus.toString().trim() : ""
    sb.simTime = (rawSb?.simTime != null) ? rawSb.simTime.toString().trim() : ""
    sb.simDayOfWeek = (rawSb?.simDayOfWeek != null && rawSb.simDayOfWeek.toString().isInteger()) ? rawSb.simDayOfWeek.toString().toInteger() : 0
    sb.simPaused = (rawSb?.simPaused != null) ? (rawSb.simPaused == true) : isFlowPaused()
    return sb
}

Map serializeSimSandboxOut(Map sb) {
    return [
        devices       : sb.devices ?: [:],
        localVars     : sb.localVars ?: [:],
        globalVars    : sb.globalVars ?: [:],
        captures      : sb.captures ?: [:],
        triggerContext: sb.triggerContext,
        mode          : (sb.mode ?: simLocationMode()),
        hsmStatus     : (sb.hsmStatus ?: simHsmStatus()),
        simTime       : (sb.simTime ?: ""),
        simDayOfWeek  : (sb.simDayOfWeek ?: 0),
        simPaused     : (sb.simPaused == true)
    ]
}

Map buildSimulatorCatalog(Map doc) {
    Map<String, List<String>> enumMap = getSimAttrEnumOptionsMap()
    Map<String, String> unitMap = [
        battery: "%", carbonDioxide: "ppm", colorTemperature: "K", coolingSetpoint: "\u00b0",
        energy: "kWh", heatingSetpoint: "\u00b0", hue: "%", humidity: "%", illuminance: "lx",
        level: "%", position: "%", power: "W", saturation: "%", temperature: "\u00b0", volume: "%"
    ]
    Set<String> numericAttrs = [
        "battery", "carbonDioxide", "colorTemperature", "coolingSetpoint", "energy",
        "heatingSetpoint", "hue", "humidity", "illuminance", "level", "position",
        "power", "saturation", "temperature", "volume"
    ] as Set

    Map<String, Set<String>> devAttrs = new LinkedHashMap<String, Set<String>>()
    Closure addAttr = { def rawDevId, String attr ->
        if (rawDevId == null || !attr) return
        String sId = rawDevId.toString().trim()
        if (!sId.isLong()) return
        if (!devAttrs.containsKey(sId)) devAttrs[sId] = new LinkedHashSet<String>()
        devAttrs[sId].add(attr)
    }
    Closure addAttrsForIds = { Map cfg, List<String> attrs ->
        extractDeviceIds(cfg).each { Long idVal ->
            attrs.each { String a -> addAttr(idVal, a) }
        }
    }
    Closure inspectCond = { Map c ->
        if (c == null) return
        String cType = (c.type ?: "").toString()
        Map cCfg = (c.config instanceof Map) ? (Map) c.config : c
        String attr = attributeForType(cType, cCfg)
        if (attr) addAttrsForIds(cCfg, [attr])
        if (cType == "variable" && (cCfg.compareSource ?: "").toString() == "device") {
            addAttr(cCfg.compareDeviceId, (cCfg.compareAttribute ?: "switch").toString())
        }
    }

    if (doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, inspectCond)
    }

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        String kind = (n.kind ?: "").toString()
        String type = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (kind == "trigger") {
            expandTriggerSpecs(n).each { Map sp ->
                String spType = (sp.type ?: "").toString()
                Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                String tAttr = attributeForType(spType, spCfg)
                if (tAttr) addAttrsForIds(spCfg, [tAttr])
                if (spType == "variable" && (spCfg.compareSource ?: "").toString() == "device") {
                    addAttr(spCfg.compareDeviceId, (spCfg.compareAttribute ?: "switch").toString())
                }
            }
        } else if (kind == "decision") {
            if (cfg.branches instanceof List) {
                ((List) cfg.branches).each { def b -> if (b instanceof Map) walkConditionGroupItems((Map) b, inspectCond) }
            }
        } else if (kind == "wait") {
            walkConditionGroupItems(cfg, inspectCond)
            if (type == "waitForEvent") {
                String evType = (cfg.eventType ?: "switch").toString()
                String wAttr = attributeForType(evType, cfg)
                if (wAttr) addAttrsForIds(cfg, [wAttr])
                if (evType == "variable" && (cfg.compareSource ?: "").toString() == "device") {
                    addAttr(cfg.compareDeviceId, (cfg.compareAttribute ?: "switch").toString())
                }
            }
        } else if (kind == "action") {
            if (cfg.stopWhen instanceof Map) walkConditionGroupItems((Map) cfg.stopWhen, inspectCond)
            expandActionSpecs(n).each { Map sp ->
                String spType = (sp.type ?: "").toString()
                Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                switch (spType) {
                    case "turnOn": case "turnOff": addAttrsForIds(spCfg, ["switch"]); break
                    case "toggle":
                        List<String> tA = ["switch"]
                        if (spCfg.level != null || spCfg.levelVar) tA << "level"
                        if (spCfg.colorTemperature != null || spCfg.ctVar) tA << "colorTemperature"
                        addAttrsForIds(spCfg, tA)
                        break
                    case "setLevel": case "adjustLevel": addAttrsForIds(spCfg, ["switch", "level"]); break
                    case "setColor": addAttrsForIds(spCfg, ["switch", "level", "hue", "saturation"]); break
                    case "setColorTemperature": case "setModeLighting": addAttrsForIds(spCfg, ["switch", "colorTemperature", "level"]); break
                    case "lock": case "unlock": addAttrsForIds(spCfg, ["lock"]); break
                    case "openShade": case "closeShade": case "setShadePosition": addAttrsForIds(spCfg, ["windowShade", "position"]); break
                    case "controlGarageDoor": addAttrsForIds(spCfg, ["door", "contact"]); break
                    case "controlValve": addAttrsForIds(spCfg, ["valve"]); break
                    case "controlSiren": addAttrsForIds(spCfg, ["alarm"]); break
                    case "setFanSpeed": addAttrsForIds(spCfg, ["switch", "speed"]); break
                    case "controlThermostat": addAttrsForIds(spCfg, ["thermostatMode", "heatingSetpoint", "coolingSetpoint"]); break
                    case "controlPlayer": addAttrsForIds(spCfg, ["status", "mute", "volume"]); break
                    case "captureDevices": case "restoreDevices": addAttrsForIds(spCfg, ["switch", "level"]); break
                    case "setVariable":
                        if ((spCfg.operation ?: "").toString() == "fromDevice") {
                            addAttr(spCfg.sourceDeviceId, (spCfg.sourceAttribute ?: "switch").toString())
                        }
                        break
                }
            }
        }
    }

    List<Map> attrRows = []
    devAttrs.each { String dIdStr, Set<String> attrs ->
        def dev = resolveDevice(dIdStr)
        String devName = (dev?.displayName ?: dev?.label ?: dev?.name ?: "Device #${dIdStr}").toString()
        attrs.each { String attr ->
            Object liveV = dev?.currentValue(attr)
            Object effV = readEffectiveDeviceAttr(dev, attr)
            List<String> opts = enumMap[attr]
            String vType = (opts != null) ? "enum" : (numericAttrs.contains(attr) ? "number" : "string")
            attrRows << [
                deviceId  : dIdStr,
                deviceName: devName,
                attribute : attr,
                liveValue : liveV,
                value     : effV,
                valueType : vType,
                options   : (opts ?: []),
                unit      : (unitMap[attr] ?: "")
            ]
        }
    }
    attrRows.sort { Map a, Map b ->
        int c = nordicSortKey(a.deviceName) <=> nordicSortKey(b.deviceName)
        c != 0 ? c : (nordicSortKey(a.attribute) <=> nordicSortKey(b.attribute))
    }

    List<Map> varRows = []
    getLocalVarDefs(doc).each { Map vd ->
        String nm = vd.name as String
        Map snap = resolveVariableSnapshot(doc, "local", nm)
        Map cur = (state.localVars instanceof Map) ? (Map) state.localVars : [:]
        Object liveVal = cur.containsKey(nm) ? coerceVarValue(cur[nm], vd.type as String) : vd.initialValue
        varRows << [
            scope    : "local",
            name     : nm,
            type     : (vd.type ?: "string").toString(),
            liveValue: liveVal,
            value    : snap.value
        ]
    }
    Set<String> refGlobals = collectReferencedHubVars(doc)
    refGlobals.each { String gNm ->
        Map snap = resolveVariableSnapshot(doc, "global", gNm)
        def gv = null
        try { gv = getGlobalVar(snap.name ?: gNm) } catch (Exception ignored) {}
        Object liveVal = (gv instanceof Map) ? gv.value : gv?.value
        varRows << [
            scope    : "global",
            name     : (snap.name ?: gNm).toString(),
            type     : (snap.type ?: "string").toString(),
            liveValue: liveVal,
            value    : snap.value
        ]
    }
    varRows.sort { Map a, Map b ->
        int c = nordicSortKey(a.name) <=> nordicSortKey(b.name)
        c != 0 ? c : ((a.scope as String) <=> (b.scope as String))
    }

    List<Map> trigItems = []
    nodes.findAll { it instanceof Map && it.kind == "trigger" }.each { Map tn ->
        String tId = tn.id.toString()
        String tType = (tn.type ?: "").toString()
        Map cfg = (tn.config instanceof Map) ? (Map) tn.config : [:]
        List<Long> dIds = extractDeviceIds(cfg)
        Long firstDevId = !dIds.isEmpty() ? dIds[0] : null
        def firstDev = firstDevId != null ? resolveDevice(firstDevId) : null
        String firstDevName = (firstDev?.displayName ?: firstDev?.label ?: firstDev?.name ?: (firstDevId != null ? "Device #${firstDevId}" : "")).toString()
        String tAttr = attributeForType(tType, cfg)
        Map defEvt = [triggerId: tId, type: tType]
        if (BINARY_DEVICE_TYPES.contains(tType)) {
            String want = (cfg.event ?: "on").toString()
            if (want == "any" || want == "changes") {
                List<String> eOpts = enumMap[tAttr] ?: ["on", "off"]
                String curS = readEffectiveDeviceAttr(firstDev, tAttr)?.toString()
                want = eOpts.find { it != curS } ?: eOpts[0]
            }
            defEvt += [kind: "device", deviceId: (firstDevId != null ? "${firstDevId}" : ""), deviceName: firstDevName, attribute: tAttr, value: want]
        } else if (NUMERIC_DEVICE_TYPES.contains(tType)) {
            String op = (cfg.operator ?: "lte").toString()
            Double thr = parseDoubleSafe(cfg.value) ?: 50d
            Double sampleV = thr
            if (op == "lt") sampleV = thr - 1d
            else if (op == "gt") sampleV = thr + 1d
            else if (op == "neq") sampleV = thr + 1d
            defEvt += [kind: "device", deviceId: (firstDevId != null ? "${firstDevId}" : ""), deviceName: firstDevName, attribute: tAttr, value: sampleV]
        } else if (tType == "button") {
            defEvt += [kind: "button", deviceId: (firstDevId != null ? "${firstDevId}" : ""), deviceName: firstDevName, buttonAction: (cfg.event ?: "pushed").toString(), buttonNumber: ((cfg.buttonNumber ?: 1) as int) ?: 1]
        } else if (tType == "timeOfDay" || tType == "sunriseSunset") {
            String clk = (cfg.time ?: "08:00").toString()
            if (tType == "sunriseSunset" || (cfg.timeType && cfg.timeType != "clock")) {
                String anch = (tType == "sunriseSunset") ? (cfg.anchor ?: "sunset").toString() : cfg.timeType.toString()
                Long ep = computeTodayPointEpoch(anch, clk, ((cfg.offsetMinutes ?: 0) as int))
                if (ep != null) {
                    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
                    clk = new Date(ep).format("HH:mm", tz)
                }
            }
            defEvt += [kind: "time", simTime: clk]
        } else if (tType == "systemMode") {
            List mNames = (cfg.modes instanceof List) ? (List) cfg.modes : []
            String firstM = !mNames.isEmpty() ? mNames[0].toString() : ""
            if (!firstM && cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty()) {
                Long wantMId = cfg.modeIds[0].toString().isLong() ? cfg.modeIds[0].toString().toLong() : null
                def mObj = (location?.modes ?: []).find { (it?.id as Long) == wantMId }
                if (mObj != null) firstM = mObj.name.toString()
            }
            defEvt += [kind: "mode", mode: (firstM ?: simLocationMode())]
        } else if (tType == "hsmStatus") {
            List stL = (cfg.statuses instanceof List) ? (List) cfg.statuses : (cfg.status ? [cfg.status] : ["armedAway"])
            defEvt += [kind: "hsmStatus", hsmStatus: (!stL.isEmpty() ? stL[0].toString() : "armedAway")]
        } else if (tType == "hsmAlert") {
            List alL = (cfg.alerts instanceof List) ? (List) cfg.alerts : (cfg.alert ? [cfg.alert] : ["intrusion"])
            defEvt += [kind: "hsmAlert", hsmAlert: (!alL.isEmpty() ? alL[0].toString() : "intrusion")]
        } else if (tType == "variable") {
            String sc = ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
            defEvt += [kind: "variable", scope: sc, varName: (cfg.varName ?: "").toString(), value: (cfg.value != null ? cfg.value : "true")]
        } else {
            defEvt += [kind: tType]
        }
        trigItems << [
            id          : tId,
            type        : tType,
            label       : (tn.label ?: tType).toString(),
            disabled    : (tn.disabled == true),
            staysSeconds: Math.max(((cfg.staysSeconds ?: 0) as int), 0),
            defaultEvent: defEvt,
            nextTargets : findNextTargets(doc, tId, "next")
        ]
    }
    trigItems.sort { Map a, Map b -> nordicSortKey(a.label) <=> nordicSortKey(b.label) }

    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Date nowDt = new Date(now())
    Calendar cal = Calendar.getInstance(tz)
    cal.setTime(nowDt)
    int jDow = cal.get(Calendar.DAY_OF_WEEK)
    int isoDow = (jDow == Calendar.SUNDAY) ? 7 : (jDow - 1)
    Long srEp = computeTodayPointEpoch("sunrise", "06:00", 0, nowDt)
    Long ssEp = computeTodayPointEpoch("sunset", "18:00", 0, nowDt)

    List<String> modeList = ((location?.modes ?: []).collect { it?.name?.toString() ?: "" }.findAll { it != "" } as List<String>)
    modeList.sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) }
    List<String> hsmList = ["allDisarmed", "armedAway", "armedHome", "armedNight", "disarmed"]

    return [
        attributes : attrRows,
        variables  : varRows,
        triggers   : trigItems,
        modes      : modeList,
        hsmStatuses: hsmList,
        liveEnv    : [
            mode        : (location?.mode ?: "").toString(),
            hsmStatus   : (location?.hsmStatus ?: "disarmed").toString(),
            clock       : nowDt.format("HH:mm", tz),
            isoDayOfWeek: isoDow,
            sunrise     : (srEp != null ? new Date(srEp).format("HH:mm", tz) : "06:00"),
            sunset      : (ssEp != null ? new Date(ssEp).format("HH:mm", tz) : "18:00"),
            paused      : isFlowPaused()
        ]
    ]
}

Map evaluateSimulatedTriggerNode(Map doc, Map trig, Map evt, Boolean reqPassed, Boolean simPaused) {
    String tId = trig.id.toString()
    String tType = (trig.type ?: "").toString()
    String tLabel = (trig.label ?: tType).toString()
    List<String> nextTargets = findNextTargets(doc, tId, "next")
    if (trig.disabled == true) {
        return [id: tId, label: tLabel, type: tType, matched: false, wouldFire: false, reason: "Trigger is disabled", nextTargets: nextTargets]
    }
    List<Map> specs = expandTriggerSpecs(trig)
    Map chosen = null
    for (Map sp : specs) {
        Map res = evaluateSingleSimulatedTriggerSpec(doc, tId, sp, evt)
        if (chosen == null) chosen = res
        if (res.matched == true) {
            chosen = res
            break
        }
    }
    boolean matched = (chosen?.matched == true)
    int staysSec = (chosen?.staysSeconds ?: 0) as int
    String reason = (chosen?.reason ?: "Did not match event").toString()
    boolean wouldFire = (matched && !simPaused && reqPassed)
    String blockNote = !matched ? "" : (simPaused ? " (Blocked: Flow is Paused)" : (!reqPassed ? " (Blocked: Required Expression is FALSE)" : (staysSec > 0 ? " (After ${staysSec}s stays hold)" : "")))
    return [
        id          : tId,
        label       : tLabel,
        type        : (chosen?.type ?: tType).toString(),
        matched     : matched,
        staysSeconds: staysSec,
        wouldFire   : wouldFire,
        reason      : reason + blockNote,
        nextTargets : nextTargets
    ]
}

private Map evaluateSingleSimulatedTriggerSpec(Map doc, String ownerNodeId, Map spec, Map evt) {
    String spId = (spec.id ?: ownerNodeId).toString()
    String tType = (spec.type ?: "").toString()
    Map cfg = (spec.config instanceof Map) ? (Map) spec.config : [:]
    String targetTrigId = (evt?.triggerId ?: "").toString().trim()
    String eKind = (evt?.kind ?: "").toString().trim()
    boolean explicitSelf = (targetTrigId == ownerNodeId || targetTrigId == spId)
    boolean matched = false
    String reason = "Did not match event"
    int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)

    if (BINARY_DEVICE_TYPES.contains(tType)) {
        List<Long> devIds = extractDeviceIds(cfg)
        String expectedAttr = attributeForType(tType, cfg)
        Long eDevId = (evt?.deviceId != null && evt.deviceId.toString().isLong()) ? evt.deviceId.toString().toLong() : null
        String eAttr = (evt?.attribute ?: "").toString()
        String eVal = (evt?.value != null) ? evt.value.toString() : null
        String targetState = (cfg.event ?: "").toString()
        String reqEvtType = (tType in ["switch", "level"]) ? (cfg.eventType ?: "any").toString().toLowerCase() : "any"
        String actEvtType = (evt?.eventType ?: "any").toString().toLowerCase()
        if (eKind == "device" && eDevId != null && devIds.contains(eDevId) && eAttr == expectedAttr) {
            if (reqEvtType in ["physical", "digital"] && actEvtType in ["physical", "digital"] && reqEvtType != actEvtType) {
                matched = false
                reason = "Event type '${actEvtType}' != required '${reqEvtType}'"
            } else if (targetState == "any" || targetState == "changes") {
                matched = true
                reason = "${expectedAttr} changed to '${eVal}'"
            } else {
                String matchMode = (cfg.matchMode ?: (tType == "presence" && targetState == "not present" ? "all" : "any")).toString()
                boolean directMatch = (eVal == targetState) || (expectedAttr == "alarm" && targetState == "on" && eVal in ["siren", "strobe", "both", "on"])
                boolean groupNow = checkBinaryDevicesState(devIds, expectedAttr, targetState, matchMode, eDevId, eVal)
                matched = (directMatch && groupNow)
                reason = matched ? "${expectedAttr} == '${eVal}' (${matchMode} matched)" : "Expected ${expectedAttr} == '${targetState}' (${matchMode}), got '${eVal}'"
            }
        } else if (explicitSelf) {
            String matchMode = (cfg.matchMode ?: "any").toString()
            matched = (targetState in ["any", "changes"]) ? true : checkBinaryDevicesState(devIds, expectedAttr, targetState, matchMode, null, null)
            reason = matched ? "Current virtual state satisfies ${expectedAttr} == '${targetState}'" : "Virtual state does not satisfy ${expectedAttr} == '${targetState}'"
        }
    } else if (NUMERIC_DEVICE_TYPES.contains(tType)) {
        List<Long> devIds = extractDeviceIds(cfg)
        String expectedAttr = attributeForType(tType, cfg)
        Long eDevId = (evt?.deviceId != null && evt.deviceId.toString().isLong()) ? evt.deviceId.toString().toLong() : null
        String eAttr = (evt?.attribute ?: "").toString()
        Double eVal = parseDoubleSafe(evt?.value)
        String op = (cfg.operator ?: "lte").toString()
        Double thr = parseDoubleSafe(cfg.value)
        if (eKind == "device" && eDevId != null && devIds.contains(eDevId) && eAttr == expectedAttr && eVal != null) {
            if (op == "changes") {
                matched = true
                reason = "${expectedAttr} changed to ${eVal}"
            } else if (thr != null) {
                matched = compareNumeric(eVal, op, thr)
                reason = "${expectedAttr} (${eVal}) ${formatOp(op)} ${thr} -> ${matched ? 'TRUE' : 'FALSE'}"
            }
        } else if (explicitSelf && thr != null) {
            matched = devIds.any { Long dId ->
                Double v = parseDoubleSafe(readEffectiveDeviceAttr(resolveDevice(dId), expectedAttr))
                v != null && compareNumeric(v, op, thr)
            }
            reason = matched ? "Virtual ${expectedAttr} satisfies ${formatOp(op)} ${thr}" : "Virtual ${expectedAttr} does not satisfy ${formatOp(op)} ${thr}"
        }
    } else if (tType == "button") {
        List<Long> devIds = extractDeviceIds(cfg)
        Long eDevId = (evt?.deviceId != null && evt.deviceId.toString().isLong()) ? evt.deviceId.toString().toLong() : null
        String wantAct = (cfg.event ?: "pushed").toString()
        int wantBtn = ((cfg.buttonNumber ?: 0) as int)
        String gotAct = (evt?.buttonAction ?: wantAct).toString()
        int gotBtn = ((evt?.buttonNumber ?: (wantBtn > 0 ? wantBtn : 1)) as int)
        if ((eKind == "button" && eDevId != null && devIds.contains(eDevId)) || explicitSelf) {
            matched = (gotAct == wantAct) && (wantBtn <= 0 || wantBtn == gotBtn)
            reason = "Button #${gotBtn} ${gotAct}" + (matched ? " matched" : " != #${wantBtn > 0 ? wantBtn : 'any'} ${wantAct}")
        }
    } else if (tType == "timeOfDay" || tType == "sunriseSunset") {
        if (explicitSelf || eKind == "time") {
            String anch = (tType == "sunriseSunset") ? (cfg.anchor ?: "sunset").toString() : (cfg.timeType ?: "clock").toString()
            Long ep = computeTodayPointEpoch(anch, (cfg.time ?: "08:00").toString(), ((cfg.offsetMinutes ?: 0) as int))
            TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
            String wantHHmm = (ep != null) ? new Date(ep).format("HH:mm", tz) : (cfg.time ?: "08:00").toString()
            String curHHmm = new Date(simNowMs()).format("HH:mm", tz)
            matched = explicitSelf || (curHHmm == wantHHmm)
            reason = matched ? "Scheduled time ${wantHHmm} reached" : "Clock ${curHHmm} != ${wantHHmm}"
        }
    } else if (tType == "systemMode") {
        if (explicitSelf || eKind == "mode") {
            matched = matchesSystemModeConfig(cfg)
            reason = "Mode '${simLocationMode()}' ${matched ? 'matches' : 'does not match'}"
        }
    } else if (tType == "hsmStatus") {
        if (explicitSelf || eKind == "hsmStatus") {
            matched = matchesHsmStatusConfig(cfg, simHsmStatus())
            reason = "HSM '${simHsmStatus()}' ${matched ? 'matches' : 'does not match'}"
        }
    } else if (tType == "hsmAlert") {
        String alVal = (evt?.hsmAlert ?: "intrusion").toString()
        if (explicitSelf || eKind == "hsmAlert") {
            matched = matchesHsmAlertConfig(cfg, alVal)
            reason = "HSM Alert '${alVal}' ${matched ? 'matches' : 'does not match'}"
        }
    } else if (tType == "variable") {
        String sc = ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
        String vn = (cfg.varName ?: "").toString().trim()
        String op = (cfg.operator ?: "eq").toString()
        if (explicitSelf || (eKind == "variable" && (evt?.varName ?: "").toString().equalsIgnoreCase(vn))) {
            if (op == "changes") {
                matched = true
                reason = "Variable '${vn}' changed"
            } else {
                Map ve = evaluateVariableComparison(doc, sc, vn, op, (cfg.compareSource ?: "constant").toString(), cfg)
                matched = (ve.passed == true)
                reason = (ve.summary ?: "Variable '${vn}' evaluated")
            }
        }
    } else if (tType == "customAttribute") {
        List<Long> devIds = extractDeviceIds(cfg)
        String attr = (cfg.attribute ?: "").toString().trim()
        String op = (cfg.operator ?: "eq").toString()
        Long eDevId = (evt?.deviceId != null && evt.deviceId.toString().isLong()) ? evt.deviceId.toString().toLong() : null
        String eAttr = (evt?.attribute ?: "").toString()
        if (eKind == "device" && eDevId != null && devIds.contains(eDevId) && eAttr == attr) {
            matched = evaluateCustomAttrValue(evt?.value, op, cfg.value)
            reason = "${attr} (${evt?.value}) ${formatOp(op)} ${cfg.value ?: ''} -> ${matched ? 'TRUE' : 'FALSE'}"
        } else if (explicitSelf && attr) {
            matched = devIds.any { Long dId ->
                evaluateCustomAttrValue(readEffectiveDeviceAttr(resolveDevice(dId), attr), op, cfg.value)
            }
            reason = matched ? "Virtual ${attr} satisfies ${formatOp(op)} ${cfg.value ?: ''}" : "Virtual ${attr} does not satisfy ${formatOp(op)} ${cfg.value ?: ''}"
        }
    } else if (tType == "deviceHealth") {
        List<Long> devIds = extractDeviceIds(cfg)
        Long eDevId = (evt?.deviceId != null && evt.deviceId.toString().isLong()) ? evt.deviceId.toString().toLong() : null
        String eAttr = (evt?.attribute ?: "").toString()
        if (explicitSelf) {
            matched = true
            reason = "Simulated device offline / stale health alert"
        } else if (eKind == "device" && eDevId != null && devIds.contains(eDevId) && eAttr == "healthStatus") {
            matched = (evt?.value?.toString()?.equalsIgnoreCase("offline") == true)
            reason = "healthStatus == '${evt?.value}' -> ${matched ? 'OFFLINE' : 'ONLINE'}"
        }
    } else if (tType == "periodic" || tType == "systemStart") {
        if (explicitSelf || eKind == tType) {
            matched = true
            reason = "Simulated ${tType} trigger"
        }
    }

    return [
        id          : spId,
        type        : tType,
        matched     : matched,
        staysSeconds: staysSec,
        reason      : reason
    ]
}

Map buildSimEvaluationSnapshot(Map doc) {
    Boolean reqEnabled = isReqExprEnabled(doc)
    Map reqEval = (reqEnabled && doc.requiredExpression instanceof Map)
        ? evaluateConditionGroupMap((Map) doc.requiredExpression, null, true)
        : [passed: true, operator: "all", details: []]
    Map nodeEvals = [:]
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        String nId = n.id.toString()
        if (n.kind == "decision") {
            nodeEvals[nId] = evaluateDecisionNode(n, true)
        } else if (n.kind == "wait" && n.type == "waitForConditions") {
            Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
            nodeEvals[nId] = evaluateConditionGroupMap(cfg, null, true)
        }
    }
    return [
        requiredExpression: [
            enabled: reqEnabled,
            passed : (reqEval.passed == true),
            details: (reqEval.details ?: [])
        ],
        nodeEvaluations   : nodeEvals
    ]
}

Map executeSimulatedSingleStep(Map doc, String nodeId, Map sb, Map opts = [:]) {
    if (nodeId == "__req__") {
        Boolean reqEn = isReqExprEnabled(doc)
        Map rEv = (reqEn && doc.requiredExpression instanceof Map)
            ? evaluateConditionGroupMap((Map) doc.requiredExpression, null, true)
            : [passed: true, operator: "all", details: []]
        boolean ok = (rEv.passed == true)
        return [
            nodeId     : "__req__",
            kind       : "gate",
            type       : "requiredExpression",
            label      : "Required Expression",
            passed     : ok,
            details    : (rEv.details ?: []),
            summary    : !reqEn ? "Required Expression is disabled (passes)" : "Required Expression -> ${ok ? 'TRUE' : 'FALSE'}",
            mutations  : [],
            nextTargets: []
        ]
    }
    Map node = findNodeById(doc, nodeId)
    if (node == null) {
        return [nodeId: nodeId, kind: "unknown", summary: "Step '${nodeId}' not found", mutations: [], nextTargets: []]
    }
    String kind = (node.kind ?: "").toString()
    String type = (node.type ?: "").toString()
    String label = (node.label ?: type ?: nodeId).toString()
    Map cfg = (node.config instanceof Map) ? (Map) node.config : [:]

    if (node.disabled == true) {
        List<String> nxDis = (kind == "decision") ? (findNextTargets(doc, nodeId, "else") ?: findNextTargets(doc, nodeId, "b0")) : findNextTargets(doc, nodeId, "next")
        return [
            nodeId     : nodeId,
            kind       : kind,
            type       : type,
            label      : label,
            disabled   : true,
            summary    : "Skipped disabled step '${label}'",
            mutations  : [],
            nextTargets: (nxDis ? [nxDis[0]] : [])
        ]
    }

    if (kind == "trigger") {
        List<String> nx = findNextTargets(doc, nodeId, "next")
        if (sb.triggerContext == null) {
            sb.triggerContext = [device: label, value: "simulated", ts: simNowMs()]
        }
        return [
            nodeId     : nodeId,
            kind       : "trigger",
            type       : type,
            label      : label,
            summary    : "Trigger '${label}' fired -> ${nx.size()} downstream step(s)",
            mutations  : [],
            nextTargets: nx
        ]
    }

    if (kind == "merge") {
        List<String> nx = findNextTargets(doc, nodeId, "next")
        return [
            nodeId     : nodeId,
            kind       : "merge",
            type       : type,
            label      : label,
            summary    : "Merged path -> continuing",
            mutations  : [],
            nextTargets: (nx ? [nx[0]] : [])
        ]
    }

    if (kind == "decision") {
        Map decRes = evaluateDecisionNode(node, true)
        String chosen = decRes.selectedPort as String
        List<String> nx = chosen ? findNextTargets(doc, nodeId, chosen) : []
        return [
            nodeId       : nodeId,
            kind         : "decision",
            type         : type,
            label        : label,
            selectedPort : chosen,
            branchDetails: decRes.branches,
            summary      : "Decision '${label}' -> ${chosen ?: 'no matching branch'}",
            mutations    : [],
            nextTargets  : (nx ? [nx[0]] : [])
        ]
    }

    if (kind == "action") {
        if (type == "repeatAction") {
            List<String> loopTargets = findNextTargets(doc, nodeId, "loop")
            List<String> exitTargets = findNextTargets(doc, nodeId, "next")
            int intervalSec = Math.max(resolveDurationSeconds(cfg, doc), 1)
            int maxIter = ((cfg.maxIterations ?: 0) as int)
            int curIter = Math.max(((opts?.repeatIteration ?: 1) as int), 1)
            Map stopWhen = (cfg.stopWhen instanceof Map) ? (Map) cfg.stopWhen : null
            boolean stopTrue = (stopWhen != null && isConditionGroupNonEmpty(stopWhen) && evaluateConditionGroupMap(stopWhen, null, true).passed == true)
            boolean exitLoop = (opts?.exitRepeat == true) || stopTrue || (maxIter > 0 && curIter > maxIter) || loopTargets.isEmpty()
            if (exitLoop) {
                String exitWhy = stopTrue ? "stopWhen is TRUE" : ((maxIter > 0 && curIter > maxIter) ? "reached ${maxIter} iteration(s)" : "exited repeat")
                return [
                    nodeId       : nodeId,
                    kind         : "action",
                    type         : "repeatAction",
                    label        : label,
                    repeatExited : true,
                    summary      : "Repeat '${label}' finished (${exitWhy})",
                    mutations    : [],
                    nextTargets  : (exitTargets ? [exitTargets[0]] : [])
                ]
            }
            return [
                nodeId         : nodeId,
                kind           : "action",
                type           : "repeatAction",
                label          : label,
                isRepeatLoop   : true,
                repeatIteration: curIter,
                maxIterations  : maxIter,
                intervalSeconds: intervalSec,
                summary        : "Repeat '${label}' iteration #${curIter} (every ${formatDurationSeconds(intervalSec)})",
                mutations      : [],
                loopTargets    : loopTargets,
                exitTargets    : exitTargets,
                nextTargets    : loopTargets
            ]
        }
        String summary = executeActionNode(doc, node, true)
        List<Map> mutations = applyVirtualActionMutations(doc, node, sb)
        List<String> nx = findNextTargets(doc, nodeId, "next")
        return [
            nodeId     : nodeId,
            kind       : "action",
            type       : type,
            label      : label,
            summary    : summary,
            mutations  : mutations,
            nextTargets: (nx ? [nx[0]] : [])
        ]
    }

    if (kind == "wait") {
        List<String> nx = findNextTargets(doc, nodeId, "next")
        String resumeAct = (opts?.resumeAction ?: "").toString().trim()
        List<Map> mutations = []
        if (resumeAct == "fastForward") {
            String oldClock = new Date(simNowMs()).format("HH:mm", location?.timeZone ?: TimeZone.getDefault())
            String newClock = oldClock
            String ffSummary = "Resumed from Wait '${label}'"
            if (type == "delay") {
                int sec = Math.max(resolveDurationSeconds(cfg, doc), 0)
                newClock = advanceClockHHmm(sb.simTime as String, sec)
                sb.simTime = newClock
                ffSummary = "Fast-forwarded Delay ${formatDurationSeconds(sec)} (clock ${oldClock} -> ${newClock})"
            } else if (type == "waitUntilTime") {
                String refType = (cfg.timeType ?: "clock").toString()
                String tVar = (cfg.timeVariable ?: "").toString().trim()
                boolean isVarTime = (refType == "variable" || tVar != "")
                String clockStr = isVarTime ? resolveHubVarClockHHmm(tVar, (cfg.time ?: "23:00").toString()) : (cfg.time ?: "23:00").toString()
                Long targetEp = computeNextOccurrenceEpoch(isVarTime ? "clock" : refType, clockStr, ((cfg.offsetMinutes ?: 0) as int))
                newClock = new Date(targetEp).format("HH:mm", location?.timeZone ?: TimeZone.getDefault())
                sb.simTime = newClock
                ffSummary = "Fast-forwarded clock to ${newClock} (${label})"
            } else if (type == "waitForConditions") {
                int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)
                if (staysSec > 0) {
                    newClock = advanceClockHHmm(sb.simTime as String, staysSec)
                    sb.simTime = newClock
                }
                Map wEv = evaluateConditionGroupMap(cfg, null, true)
                ffSummary = (wEv.passed == true)
                    ? "Wait conditions TRUE${staysSec > 0 ? ' for ' + formatDurationSeconds(staysSec) : ''} -> continuing"
                    : "Forced continue past Wait '${label}' (override)"
            } else if (type == "waitForEvent") {
                ffSummary = "Simulated incoming event for Wait '${label}' -> continuing"
            }
            if (newClock != oldClock) {
                mutations << [kind: "clock", from: oldClock, to: newClock, summary: "Simulated Clock: ${oldClock} -> ${newClock}"]
            }
            return [
                nodeId       : nodeId,
                kind         : "wait",
                type         : type,
                label        : label,
                suspended    : false,
                immediatePass: true,
                summary      : ffSummary,
                mutations    : mutations,
                nextTargets  : (nx ? [nx[0]] : [])
            ]
        }
        if (resumeAct == "timeout") {
            int toSec = Math.max(((cfg.timeoutSeconds ?: 0) as int), 0)
            String oldClock = new Date(simNowMs()).format("HH:mm", location?.timeZone ?: TimeZone.getDefault())
            String newClock = advanceClockHHmm(sb.simTime as String, toSec)
            sb.simTime = newClock
            if (newClock != oldClock) {
                mutations << [kind: "clock", from: oldClock, to: newClock, summary: "Simulated Clock: ${oldClock} -> ${newClock}"]
            }
            List<String> toTargets = findNextTargets(doc, nodeId, "timeout")
            List<String> effTargets = toTargets ? toTargets : nx
            return [
                nodeId     : nodeId,
                kind       : "wait",
                type       : type,
                label      : label,
                suspended  : false,
                timedOut   : true,
                summary    : "Wait '${label}' timed out after ${formatDurationSeconds(toSec)} -> continuing",
                mutations  : mutations,
                nextTargets: (effTargets ? [effTargets[0]] : [])
            ]
        }

        Map waitOut = handleWaitNodeArrival(doc, node, "sim_${now()}", true)
        boolean imm = (waitOut.immediatePass == true)
        Map condDetails = (type == "waitForConditions") ? evaluateConditionGroupMap(cfg, null, true) : null
        return [
            nodeId          : nodeId,
            kind            : "wait",
            type            : type,
            label           : label,
            suspended       : !imm,
            immediatePass   : imm,
            timeoutSeconds  : Math.max(((cfg.timeoutSeconds ?: 0) as int), 0),
            staysSeconds    : Math.max(((cfg.staysSeconds ?: 0) as int), 0),
            conditionPassed : (condDetails != null ? (condDetails.passed == true) : null),
            conditionDetails: (condDetails?.details ?: []),
            summary         : waitOut.summary,
            mutations       : [],
            resumeTargets   : (nx ? [nx[0]] : []),
            nextTargets     : (imm && nx ? [nx[0]] : [])
        ]
    }

    return [nodeId: nodeId, kind: kind, type: type, label: label, summary: "Evaluated '${label}'", mutations: [], nextTargets: []]
}

Map simulateFlowInteractive(Map reqBody = null) {
    Map body = (reqBody instanceof Map) ? (Map) reqBody : [:]
    String op = (body.op ?: "full").toString().trim().toLowerCase()
    Map doc = (body.doc instanceof Map && body.doc.nodes instanceof List) ? (Map) body.doc : getFlowDocument()
    Map sb = normalizeSimSandbox((body.sandbox instanceof Map) ? (Map) body.sandbox : null, doc)

    try {
        simSandboxCtx = sb

        if (op == "init") {
            Map catalog = buildSimulatorCatalog(doc)
            Map evalSnap = buildSimEvaluationSnapshot(doc)
            return [
                success   : true,
                op        : "init",
                flowId    : (app.id as Long),
                name      : getCleanFlowName(),
                catalog   : catalog,
                sandbox   : serializeSimSandboxOut(sb),
                evaluation: evalSnap
            ]
        }

        if (op == "eval") {
            List<Map> eventMutations = []
            Map evt = (body.event instanceof Map) ? new LinkedHashMap((Map) body.event) : null
            if (evt != null) {
                String eKind = (evt.kind ?: "").toString()
                if (eKind == "device" && evt.deviceId != null && evt.attribute) {
                    String dKey = evt.deviceId.toString().trim()
                    String attr = evt.attribute.toString().trim()
                    def dev = resolveDevice(dKey)
                    String dName = (dev?.displayName ?: dev?.label ?: dev?.name ?: "Device #${dKey}").toString()
                    Object oldV = readEffectiveDeviceAttr(dev, attr)
                    if (!(((Map) sb.devices)[dKey] instanceof Map)) ((Map) sb.devices)[dKey] = new LinkedHashMap()
                    ((Map) ((Map) sb.devices)[dKey])[attr] = evt.value
                    sb.triggerContext = [device: dName, deviceId: dKey, name: attr, value: evt.value, ts: simNowMs()]
                    if ("${oldV}" != "${evt.value}") {
                        eventMutations << [kind: "device", deviceId: dKey, deviceName: dName, attribute: attr, from: oldV, to: evt.value, summary: "${dName}.${attr}: ${oldV} -> ${evt.value}"]
                    }
                } else if (eKind == "button" && evt.deviceId != null) {
                    def dev = resolveDevice(evt.deviceId)
                    String dName = (dev?.displayName ?: dev?.label ?: dev?.name ?: "Button #${evt.deviceId}").toString()
                    sb.triggerContext = [device: dName, value: "${evt.buttonNumber ?: 1}", name: (evt.buttonAction ?: "pushed").toString(), ts: simNowMs()]
                } else if (eKind == "time" && evt.simTime) {
                    sb.simTime = evt.simTime.toString().trim()
                    sb.triggerContext = [device: "Schedule", value: sb.simTime, ts: simNowMs()]
                } else if (eKind == "mode" && evt.mode) {
                    sb.mode = evt.mode.toString().trim()
                    sb.triggerContext = [device: "Location Mode", value: sb.mode, ts: simNowMs()]
                } else if (eKind == "hsmStatus" && evt.hsmStatus) {
                    sb.hsmStatus = evt.hsmStatus.toString().trim()
                    sb.triggerContext = [device: "HSM Status", value: sb.hsmStatus, ts: simNowMs()]
                } else if (eKind == "hsmAlert" && evt.hsmAlert) {
                    sb.triggerContext = [device: "HSM Alert", value: evt.hsmAlert.toString(), ts: simNowMs()]
                } else if (eKind == "variable" && evt.varName) {
                    String sc = ((evt.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
                    String vn = evt.varName.toString().trim()
                    Map snap = resolveVariableSnapshot(doc, sc, vn)
                    Object coerced = coerceVarValue(evt.value, snap.rawType ?: "string")
                    if (sc == "local") ((Map) sb.localVars)[snap.name ?: vn] = coerced
                    else ((Map) sb.globalVars)[snap.name ?: vn] = coerced
                    sb.triggerContext = [device: "Variable ${vn}", value: "${coerced}", ts: simNowMs()]
                }
            }

            Map evalSnap = buildSimEvaluationSnapshot(doc)
            boolean reqPassed = (evalSnap.requiredExpression?.passed == true)
            boolean simPaused = (sb.simPaused == true)

            List<Map> trigResults = []
            List<String> entryQueue = []
            if (evt != null) {
                List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
                String onlyTrigId = (evt.onlySelectedTrigger == true && evt.triggerId) ? evt.triggerId.toString() : null
                nodes.findAll { it instanceof Map && it.kind == "trigger" }.each { Map tn ->
                    if (onlyTrigId != null && tn.id.toString() != onlyTrigId) return
                    Map tr = evaluateSimulatedTriggerNode(doc, tn, evt, reqPassed, simPaused)
                    trigResults << tr
                    if (tr.wouldFire == true && tr.nextTargets instanceof List) {
                        ((List) tr.nextTargets).each { def nt ->
                            String sNt = nt?.toString()
                            if (sNt && !entryQueue.contains(sNt)) entryQueue << sNt
                        }
                    }
                }
            }

            return [
                success       : true,
                op            : "eval",
                sandbox       : serializeSimSandboxOut(sb),
                evaluation    : evalSnap,
                eventMutations: eventMutations,
                triggerResults: trigResults,
                entryQueue    : entryQueue
            ]
        }

        if (op == "step") {
            String targetNodeId = (body.nodeId ?: "").toString().trim()
            Map stepOpts = (body.stepOptions instanceof Map) ? (Map) body.stepOptions : [:]
            Map stepRes = executeSimulatedSingleStep(doc, targetNodeId, sb, stepOpts)
            Map evalSnap = buildSimEvaluationSnapshot(doc)
            return [
                success   : true,
                op        : "step",
                step      : stepRes,
                sandbox   : serializeSimSandboxOut(sb),
                evaluation: evalSnap
            ]
        }

        // Default op == "full" (backward-compatible one-shot dry-run, also supports sandbox overrides)
        Boolean reqEnabled = isReqExprEnabled(doc)
        Map reqEval = (reqEnabled && doc.requiredExpression instanceof Map)
            ? evaluateConditionGroupMap((Map) doc.requiredExpression, null, true)
            : [passed: true, operator: "all", details: []]

        List<Map> simSteps = []
        List<String> entryTargets = findEntryActionTargets(doc)
        entryTargets.each { String targetId ->
            executeFromNode(doc, targetId, "dryrun_${now()}", true, simSteps)
        }
        boolean simPaused = (sb.simPaused == true)
        logDebug("Simulated dry-run: wouldExecute=${!simPaused && reqEval.passed == true}, steps=${simSteps.size()}")

        return [
            success              : true,
            flowId               : (app.id as Long),
            name                 : getCleanFlowName(),
            paused               : simPaused,
            requiredExpression   : [
                enabled: reqEnabled,
                passed : (reqEval.passed == true),
                details: reqEval.details
            ],
            wouldExecuteOnTrigger: (!simPaused && reqEval.passed == true),
            simulatedPath        : simSteps
        ]
    } finally {
        simSandboxCtx = null
    }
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
    Map rawRepeats = (state.activeRepeats instanceof Map) ? (Map) state.activeRepeats : [:]
    Map activeRepeatsOut = new LinkedHashMap()
    rawRepeats.each { def k, def r ->
        if (k != null && r instanceof Map) {
            Map rm = new LinkedHashMap((Map) r)
            Long due = rm.nextTickEpoch as Long
            rm.remainingSeconds = (due != null) ? Math.max((int) Math.ceil((due - nowMs) / 1000.0d), 0) : null
            activeRepeatsOut[k.toString()] = rm
        }
    }
    Map rawStays = (state.triggerStaysTimers instanceof Map) ? (Map) state.triggerStaysTimers : [:]
    List triggerStaysOut = []
    rawStays.each { def k, def t ->
        if (t instanceof Map) {
            Map tm = new LinkedHashMap((Map) t)
            Long due = tm.deadlineEpoch as Long
            tm.remainingSeconds = (due != null) ? Math.max((int) Math.ceil((due - nowMs) / 1000.0d), 0) : null
            triggerStaysOut << tm
        }
    }

    return [
        requiredExpression: reqEval,
        nodeEvaluations   : nodeStatus,
        pendingWaits      : activeWaitsOut,
        activeRepeats     : activeRepeatsOut,
        triggerStaysTimers: triggerStaysOut,
        executionState    : buildExecutionStateSummary(d, reqEnabled, (reqEval.passed == true))
    ]
}

synchronized Map resetFlowRuntimeState(Boolean resetLocalVars = false, String actor = "UI", Boolean skipSummary = false) {
    String src = (actor ?: "UI").toString()
    Map doc = getFlowDocument()
    int clearedWaits = (state.pendingWaits instanceof List) ? ((List) state.pendingWaits).size() : 0
    int clearedRepeats = (state.activeRepeats instanceof Map) ? ((Map) state.activeRepeats).size() : 0
    int clearedStays = (state.triggerStaysTimers instanceof Map) ? ((Map) state.triggerStaysTimers).size() : 0
    int clearedCaptures = (state.capturedStates instanceof Map) ? ((Map) state.capturedStates).size() : 0

    state.pendingWaits = []
    state.activeRepeats = [:]
    state.triggerStaysTimers = [:]
    state.crossingState = [:]
    state.capturedStates = [:]
    state.healthAlertedDevs = [:]
    if (app?.id != null) {
        LIVE_EXEC_STEP_CACHE.remove(app.id as Long)
    }

    int resetVarsCnt = 0
    if (resetLocalVars == true) {
        Map<String, Object> nextVars = new LinkedHashMap<String, Object>()
        getLocalVarDefs(doc).each { Map vd ->
            nextVars[vd.name as String] = vd.initialValue
            resetVarsCnt++
        }
        state.localVars = nextVars
    }

    initializeFlowRuntime()
    String msg = "Reset flow state (${clearedWaits} wait, ${clearedRepeats} repeat, ${clearedStays} stays cleared${resetLocalVars ? ', ' + resetVarsCnt + ' local var(s) reset' : ''}; via ${src})"
    logFlow(doc, "actions", msg)
    recordTrace("reset", msg)

    Map out = [
        success        : true,
        flowId         : (app.id as Long),
        name           : getCleanFlowName(),
        clearedWaits   : clearedWaits,
        clearedRepeats : clearedRepeats,
        clearedStays   : clearedStays,
        clearedCaptures: clearedCaptures,
        resetVarsCount : resetVarsCnt
    ]
    if (!skipSummary) {
        out.flowSummary = getFlowMetadataSummary(doc)
    }
    return out
}

Map buildExecutionStateSummary(Map doc = null, Boolean precomputedReqEnabled = null, Boolean precomputedReqTrue = null) {
    Map d = doc ?: getFlowDocument()
    Boolean engineOff = (parent?.isEngineDisabled() == true)
    Boolean paused = isFlowPaused()
    Boolean reqEnabled = (precomputedReqEnabled != null) ? precomputedReqEnabled : isReqExprEnabled(d)
    Boolean reqTrue = (precomputedReqTrue != null) ? precomputedReqTrue : (reqEnabled ? evaluateRequiredExpressionCurrent(d, true) : true)

    List waits = getPendingWaitsList()
    Map repeats = (state.activeRepeats instanceof Map) ? (Map) state.activeRepeats : [:]
    Map stays = (state.triggerStaysTimers instanceof Map) ? (Map) state.triggerStaysTimers : [:]
    int waitCnt = waits.size()
    int repeatCnt = repeats.size()
    int staysCnt = stays.size()
    long nowMs = now()
    Boolean verbose = (parent?.isVerboseStatusLabels() == true)

    String code = "ready"
    String label = "Ready"
    String shortLabel = "Ready"
    String tone = "ok"
    String detail = reqEnabled ? "Armed (Required Expression TRUE)" : "Listening for triggers"
    Long nextDue = null
    List<String> activeIds = []

    if (paused) {
        code = "paused"
        label = "Paused"
        shortLabel = "Paused"
        tone = "muted"
        detail = "Flow paused"
    } else if (engineOff) {
        code = "enginePaused"
        label = "Engine Paused"
        shortLabel = "Engine Paused"
        tone = "warn"
        detail = "Automation Engine globally paused"
    } else if (waitCnt > 0) {
        Map firstW = null
        waits.each { def wObj ->
            if (wObj instanceof Map) {
                Map w = (Map) wObj
                if (w.nodeId) activeIds << w.nodeId.toString()
                Long due = (w.resumeEpoch ?: w.holdDeadlineEpoch ?: w.timeoutEpoch) as Long
                if (firstW == null || (due != null && (nextDue == null || due < nextDue))) {
                    firstW = w
                    if (due != null) nextDue = due
                }
            }
        }
        code = "waiting"
        tone = "info"
        String wNodeLbl = firstW?.nodeId ? ((findNodeById(d, firstW.nodeId.toString())?.label ?: firstW.description ?: "Wait").toString()) : "Wait"
        boolean hasTimeoutOnly = ((firstW?.type in ["waitForConditions", "waitForEvent"]) && firstW?.timeoutEpoch != null && firstW?.holdDeadlineEpoch == null)
        if (verbose) {
            label = (waitCnt > 1) ? "${wNodeLbl} (+${waitCnt - 1} more)" : wNodeLbl
            shortLabel = label
            detail = hasTimeoutOnly ? "Waiting (timeout)" : "Waiting"
        } else {
            label = (waitCnt > 1) ? "Waiting (${waitCnt})" : "Waiting"
            shortLabel = "Waiting"
            detail = hasTimeoutOnly ? "Waiting at ${wNodeLbl} (timeout)" : "Waiting at ${wNodeLbl}"
        }
    } else if (repeatCnt > 0) {
        code = "repeating"
        tone = "info"
        Map firstR = null
        repeats.each { def k, def rObj ->
            if (rObj instanceof Map) {
                Map r = (Map) rObj
                String nid = (r.nodeId ?: k)?.toString()
                if (nid) activeIds << nid
                Long due = r.nextTickEpoch as Long
                if (firstR == null || (due != null && (nextDue == null || due < nextDue))) {
                    firstR = r
                    if (due != null) nextDue = due
                }
            }
        }
        String rNid = (firstR?.nodeId ?: "")?.toString()
        String rLbl = rNid ? ((findNodeById(d, rNid)?.label ?: "Repeat").toString()) : "Repeat"
        int iter = ((firstR?.iterations ?: 1) as int)
        if (verbose) {
            label = (repeatCnt > 1) ? "${rLbl} (#${iter}, +${repeatCnt - 1} more)" : "${rLbl} (#${iter})"
            shortLabel = label
            detail = "Repeating (iteration #${iter})"
        } else {
            label = (repeatCnt > 1) ? "Repeating (${repeatCnt})" : "Repeating"
            shortLabel = "Repeating"
            detail = "${rLbl} (iteration #${iter})"
        }
    } else if (staysCnt > 0) {
        code = "waitingTrigger"
        tone = "info"
        Map firstS = null
        stays.each { def k, def sObj ->
            if (sObj instanceof Map) {
                Map s = (Map) sObj
                if (s.nodeId) activeIds << s.nodeId.toString()
                Long due = s.deadlineEpoch as Long
                if (firstS == null || (due != null && (nextDue == null || due < nextDue))) {
                    firstS = s
                    if (due != null) nextDue = due
                }
            }
        }
        String sNid = (firstS?.nodeId ?: "")?.toString()
        String sLbl = sNid ? ((findNodeById(d, sNid)?.label ?: "Trigger").toString()) : "Trigger"
        if (verbose) {
            label = (staysCnt > 1) ? "${sLbl} (+${staysCnt - 1} more)" : sLbl
            shortLabel = label
            detail = "Waiting on trigger stays"
        } else {
            label = (staysCnt > 1) ? "Waiting (${staysCnt})" : "Waiting"
            shortLabel = "Waiting"
            detail = "Trigger stays on ${sLbl}"
        }
    } else if (reqEnabled && !reqTrue) {
        code = "reqExprFalse"
        label = verbose ? "Required Expression False" : "Gated"
        shortLabel = "Gated"
        tone = "warn"
        detail = "Required Expression is FALSE"
        if (!verbose && app?.label?.contains("(Required Expression False)")) {
            try { app.updateLabel("${getCleanFlowName()} <span class='text-hubitat-danger'>(Gated)</span>") } catch (Exception ignored) {}
        }
    }

    Integer remSec = (nextDue != null) ? Math.max((int) Math.ceil((nextDue - nowMs) / 1000.0d), 0) : null
    String rawPol = (d?.rebootPolicy ?: "default").toString()
    String effPol = resolveEffectiveRebootPolicy(d)

    return [
        code                 : code,
        label                : label,
        shortLabel           : shortLabel,
        verbose              : verbose,
        tone                 : tone,
        detail               : detail,
        nextDueEpoch         : nextDue,
        remainingSeconds     : remSec,
        activeNodeIds        : activeIds.unique(),
        pendingWaitCount     : waitCnt,
        activeRepeatCount    : repeatCnt,
        triggerStaysCount    : staysCnt,
        hasInFlightState     : ((waitCnt + repeatCnt + staysCnt) > 0),
        rebootPolicy         : rawPol,
        effectiveRebootPolicy: effPol
    ]
}

String resolveLastModifiedActor() {
    return (state.lastModifiedActor ?: "UI").toString()
}

Map getFlowMetadataSummary(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    Boolean paused = isFlowPaused()
    Boolean reqEnabled = isReqExprEnabled(d)
    Boolean reqTrue = reqEnabled ? evaluateRequiredExpressionCurrent(d, true) : true
    Map execSt = buildExecutionStateSummary(d, reqEnabled, reqTrue)
    List trace = getRecentTraceList()
    Long lastRunTs = trace ? (trace[0].ts as Long) : null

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
        lastModifiedActor      : resolveLastModifiedActor(),
        lastTriggeredAt        : resolveLastTriggeredAt(),
        runCount               : resolveRunCount(),
        nextScheduleEpoch      : sched.nextEpoch,
        nextScheduleLabel      : sched.nextLabel,
        configuredSchedules    : sched.configuredSchedules,
        outgoingFlowLinks      : collectOutgoingFlowLinks(d),
        paused                 : paused,
        requiredExpressionUsed : reqEnabled,
        requiredExpressionState: reqTrue,
        pendingWaitCount       : execSt.pendingWaitCount,
        activeRepeatCount      : execSt.activeRepeatCount,
        triggerStaysCount      : execSt.triggerStaysCount,
        hasInFlightState       : execSt.hasInFlightState,
        rebootPolicy           : execSt.rebootPolicy,
        effectiveRebootPolicy  : execSt.effectiveRebootPolicy,
        executionState         : execSt,
        statusBadge            : execSt.label,
        referencedDeviceIds    : new ArrayList<Long>(collectReferencedDeviceIds(d)),
        referencedHubVars      : new ArrayList<String>(collectReferencedHubVars(d)).sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) },
        localVarNames          : localDefs.collect { it.name as String },
        localVarCount          : localDefs.size(),
        triggerCount           : ((d.nodes instanceof List) ? ((List) d.nodes).count { it instanceof Map && it.kind == "trigger" } : 0),
        enabledTriggerCount    : ((d.nodes instanceof List) ? ((List) d.nodes).count { it instanceof Map && it.kind == "trigger" && it.disabled != true } : 0),
        lastExecSeq            : getLastExecSeq(),
        nodeCount              : ((d.nodes instanceof List) ? ((List) d.nodes).size() : 0),
        lastActivityAt         : lastRunTs,
        updatedAt              : lastModTs
    ]
}

void recordExecutedStep(String nodeId, String kind, String selectedPort = null) {
    if (!nodeId || simSandboxCtx != null) return
    Long fid = (app?.id != null) ? (app.id as Long) : null
    if (fid == null) return
    long nextSeq = 1L
    long tsNow = now()
    synchronized (LIVE_EXEC_SEQ_MAP) {
        nextSeq = ((LIVE_EXEC_SEQ_MAP.get(fid) ?: 0L) as long) + 1L
        LIVE_EXEC_SEQ_MAP.put(fid, nextSeq)
        List<Map> cur = LIVE_EXEC_STEP_CACHE.get(fid)
        List<Map> copy = (cur != null) ? new ArrayList<Map>(cur) : new ArrayList<Map>()
        Map rec = [seq: nextSeq, ts: tsNow, nodeId: nodeId, kind: (kind ?: "step")]
        if (selectedPort) rec.selectedPort = selectedPort
        copy.add(rec)
        if (copy.size() > 40) {
            copy = new ArrayList<Map>(copy.subList(copy.size() - 40, copy.size()))
        }
        LIVE_EXEC_STEP_CACHE.put(fid, copy)
        pruneStaticMapIfOversized(LIVE_EXEC_SEQ_MAP, fid)
        pruneStaticMapIfOversized(LIVE_EXEC_STEP_CACHE, fid)
    }
    parent?.notifyChildFlowActivity()
}

Long getLastExecSeq() {
    Long fid = (app?.id != null) ? (app.id as Long) : null
    return (fid != null) ? ((LIVE_EXEC_SEQ_MAP.get(fid) ?: 0L) as Long) : 0L
}

List<Map> getRecentExecutedStepsList() {
    Long fid = (app?.id != null) ? (app.id as Long) : null
    if (fid == null) return []
    List<Map> cur = LIVE_EXEC_STEP_CACHE.get(fid)
    return (cur != null) ? new ArrayList<Map>(cur) : []
}

Map getFullFlowPayload() {
    Map doc = getFlowDocument()
    Map summary = getFlowMetadataSummary(doc)
    summary.document = doc
    summary.localVariableValues = getLocalVariablesLiveMap(doc)
    summary.hubVariables = parent?.buildHubVariablesCatalog() ?: []
    summary.liveStatus = getLiveEvaluationSnapshot(doc, true)
    summary.recentTrace = getRecentTraceList()
    summary.lastExecSeq = getLastExecSeq()
    summary.recentExecutedSteps = getRecentExecutedStepsList()
    return summary
}

Object extractTypedDeviceStateValue(def st) {
    if (st == null) return null
    String rawVal = st.value
    if (rawVal == null) return null
    String dt = (st.dataType ?: "").toString().toUpperCase()
    if (dt == "NUMBER") {
        try {
            BigDecimal num = st.getNumberValue()
            if (num != null) return num
        } catch (Exception ignored) {}
    }
    return rawVal
}

Map getLiveStatusPayload() {
    Map doc = getFlowDocument()
    Map<String, Map> devStates = [:]
    collectReferencedDeviceIds(doc).each { Long dId ->
        def dev = resolveDevice(dId)
        if (dev != null) {
            Map<String, Object> attrs = [:]
            try {
                (dev.getCurrentStates() ?: []).each { def st ->
                    String an = st?.name?.toString()
                    if (an && LIVE_STATUS_ATTR_SET.contains(an)) {
                        def tv = extractTypedDeviceStateValue(st)
                        if (tv != null) attrs[an] = tv
                    }
                }
            } catch (Exception e) {
                logDebug("Device '${formatDeviceLogRef(dev, dId)}' currentStates read note: ${e.message}")
            }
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
        lastModifiedActor  : resolveLastModifiedActor(),
        lastTriggeredAt    : resolveLastTriggeredAt(),
        runCount           : resolveRunCount(),
        nextScheduleEpoch  : sched.nextEpoch,
        nextScheduleLabel  : sched.nextLabel,
        configuredSchedules: sched.configuredSchedules,
        curMode            : (location?.mode ?: "").toString(),
        hsmStatus          : (location?.hsmStatus ?: "disarmed").toString(),
        showLiveValues      : (parent?.isShowCanvasLiveValues() != false),
        verboseStatusLabels : (parent?.isVerboseStatusLabels() == true),
        singleLaneCanvasMode: (parent?.isSingleLaneCanvasMode() == true),
        flowHistoryEnabled  : (parent?.isFlowHistoryEnabled() != false),
        deviceStates       : devStates,
        localVariableValues: getLocalVariablesLiveMap(doc),
        hubVariables       : (parent?.buildHubVariablesCatalog() ?: []),
        liveStatus         : getLiveEvaluationSnapshot(doc, true),
        recentTrace        : getRecentTraceList(),
        lastExecSeq        : getLastExecSeq(),
        recentExecutedSteps: getRecentExecutedStepsList()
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
    } else if (!waits.isEmpty() || (state.activeRepeats instanceof Map && !((Map) state.activeRepeats).isEmpty()) || (state.triggerStaysTimers instanceof Map && !((Map) state.triggerStaysTimers).isEmpty())) {
        Boolean verbose = (parent?.isVerboseStatusLabels() == true)
        String badgeTxt = verbose ? escapeHtml((buildExecutionStateSummary(d, reqEnabled, reqTrue).label ?: "Waiting").toString()) : "Waiting"
        suffix = " <span style='color:var(--primary-color,#3f51b5)'>(${badgeTxt})</span>"
    } else if (reqEnabled && !reqTrue) {
        Boolean verbose = (parent?.isVerboseStatusLabels() == true)
        String gateTxt = verbose ? "Required Expression False" : "Gated"
        suffix = " <span class='text-hubitat-danger'>(${gateTxt})</span>"
    }
    String desired = "${base}${suffix}"
    if (app.label != desired) {
        app.updateLabel(desired)
    }
}

synchronized void recordTrace(String category, String message) {
    Long aid = (app?.id != null) ? (app.id as Long) : 0L
    List<Map> existing = (aid > 0L) ? LIVE_TRACE_CACHE.get(aid) : null
    List<Map> trace = (existing != null)
        ? new ArrayList<Map>(existing)
        : ((state.executionTrace instanceof List) ? new ArrayList<Map>((List) state.executionTrace) : new ArrayList<Map>())
    trace.add(0, [ts: now(), category: category, message: message.take(260)])
    if (trace.size() > MAX_TRACE_ENTRIES) {
        trace = new ArrayList<Map>(trace.subList(0, MAX_TRACE_ENTRIES))
    }
    if (aid > 0L) {
        LIVE_TRACE_CACHE.put(aid, trace)
        pruneStaticMapIfOversized(LIVE_TRACE_CACHE, aid)
    }
    try {
        parent?.notifyChildFlowActivity(aid)
    } catch (Exception ignored) {}
    if (aid <= 0L || category == "config" || category == "status") {
        if (aid > 0L) TRACE_DIRTY_FLAGS.remove(aid)
        state.executionTrace = trace
    } else if (TRACE_DIRTY_FLAGS.putIfAbsent(aid, true) == null) {
        pruneStaticMapIfOversized(TRACE_DIRTY_FLAGS, aid)
        try {
            runIn(15, "flushDeferredTraceToState", [overwrite: true])
        } catch (Exception ignored) {
            TRACE_DIRTY_FLAGS.remove(aid)
            state.executionTrace = trace
        }
    }
}

synchronized void flushDeferredTraceToState() {
    Long aid = (app?.id != null) ? (app.id as Long) : 0L
    if (aid <= 0L) return
    TRACE_DIRTY_FLAGS.remove(aid)
    List<Map> cached = LIVE_TRACE_CACHE.get(aid)
    if (cached != null) {
        state.executionTrace = new ArrayList<Map>(cached)
    }
}

List getRecentTraceList() {
    Long aid = (app?.id != null) ? (app.id as Long) : 0L
    if (aid > 0L) {
        List<Map> cached = LIVE_TRACE_CACHE.get(aid)
        if (cached != null) return cached
    }
    List persisted = (state.executionTrace instanceof List) ? (List) state.executionTrace : []
    if (aid > 0L && !persisted.isEmpty()) {
        LIVE_TRACE_CACHE.put(aid, new ArrayList<Map>(persisted))
        pruneStaticMapIfOversized(LIVE_TRACE_CACHE, aid)
    }
    return persisted
}

String sanitizeLogMessage(def rawMsg) {
    String s = (rawMsg != null) ? rawMsg.toString() : ""
    if (!s) return ""
    s = LOG_SECRET_KV_PATTERN.matcher(s).replaceAll('$1$2[REDACTED]')
    try {
        if (parent != null) s = parent.sanitizeLogMessage(s)
    } catch (Exception ignored) {}
    return s
}

String formatDeviceLogRef(def dev, def fallbackId = null, String fallbackName = null) {
    String nm = (dev?.displayName ?: dev?.label ?: dev?.name ?: fallbackName ?: "Device").toString().trim()
    String id = (dev?.id ?: fallbackId ?: "").toString().trim()
    if (!id) return nm
    return nm.contains("(#${id})") ? nm : "${nm} (#${id})"
}

void warnLog(def msg) {
    log.warn "[Hub Flow Builder Flow #${app.id}] ${sanitizeLogMessage(msg)}"
}

void errorLog(def msg) {
    log.error "[Hub Flow Builder Flow #${app.id}] ${sanitizeLogMessage(msg)}"
}

void logFlow(Map doc, String category, String msg) {
    List enabled = (doc?.logging instanceof List) ? (List) doc.logging : []
    String safeMsg = sanitizeLogMessage(msg)
    if (enabled.any { it?.toString()?.equalsIgnoreCase(category) }) {
        log.info "[Hub Flow Builder Flow #${app.id}] '${sanitizeLogMessage(getCleanFlowName())}': ${safeMsg}"
    } else if (parent?.isDebugEnabled() == true) {
        log.debug "[Hub Flow Builder Flow #${app.id}] (${category}) ${safeMsg}"
    }
}

void logDebug(def msg) {
    if (parent?.isDebugEnabled() == true) {
        log.debug "[Hub Flow Builder Flow #${app.id}] ${sanitizeLogMessage(msg)}"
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

Boolean isHub12HourFormat() {
    try {
        String tf = (location?.getTimeFormat() ?: "24").toString().trim()
        return (tf == "12" || tf.contains("12") || tf.toLowerCase().contains("a"))
    } catch (Exception ignored) {
        return false
    }
}

String formatClockHHmmForHub(String rawHHmm) {
    String raw = (rawHHmm ?: "00:00").toString().trim()
    Map hm = parseHourMinute(raw)
    int hh = (hm.hour ?: 0) as int
    int mm = (hm.minute ?: 0) as int
    String mmStr = (mm < 10) ? "0${mm}" : "${mm}"
    if (isHub12HourFormat()) {
        int hNorm = hh % 24
        String sfx = (hNorm >= 12) ? "PM" : "AM"
        int h12 = hNorm % 12
        if (h12 == 0) h12 = 12
        return "${h12}:${mmStr} ${sfx}"
    }
    String hhStr = (hh < 10) ? "0${hh}" : "${hh}"
    return "${hhStr}:${mmStr}"
}

String formatTimePointLabel(String refType, String clockStr, int offsetMin) {
    if (refType == "sunrise" || refType == "sunset") {
        String cap = refType.capitalize()
        String base = (offsetMin == 0) ? cap : (offsetMin > 0 ? "${cap} +${offsetMin}m" : "${cap} ${offsetMin}m")
        Long ep = computeTodayPointEpoch(refType, "00:00", offsetMin)
        if (ep != null) {
            TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
            String fmt = isHub12HourFormat() ? "h:mm a" : "HH:mm"
            return "${base} (${new Date(ep).format(fmt, tz)})"
        }
        return base
    }
    return formatClockHHmmForHub(clockStr ?: "00:00")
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
    String fmt = isHub12HourFormat() ? "yyyy-MM-dd h:mm:ss a" : "yyyy-MM-dd HH:mm:ss"
    return new Date(ep).format(fmt, tz)
}

String escapeHtml(String s) {
    if (!s) return ""
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
}

String nordicSortKey(def raw) {
    String s = (raw ?: "").toString().toLowerCase()
    if (s.indexOf((int) 0x00E6) < 0 && s.indexOf((int) 0x00F8) < 0 && s.indexOf((int) 0x00E5) < 0) return s
    return s.replace("\u00E6", "\uE001").replace("\u00F8", "\uE002").replace("\u00E5", "\uE003")
}

String stripLibraryMarkers(String s) {
    return s ? LIB_MARKER_PATTERN.matcher(s).replaceAll("") : ""
}

#include rcHubFlowBuilder.HubFlowBuilderFlowActions
#include rcHubFlowBuilder.HubFlowBuilderFlowEngine
#include rcHubFlowBuilder.HubFlowBuilderFlowUI