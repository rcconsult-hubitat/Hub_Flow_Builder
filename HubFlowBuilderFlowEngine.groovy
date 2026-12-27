library(
    name: "HubFlowBuilderFlowEngine",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Runtime Subscriptions, Solar/Clock Schedulers, Event Dispatchers, Waits, Repeats, and Condition Evaluators for Hub Flow Builder Flow."
)

void initializeFlowRuntime() {
    unschedule()
    unsubscribe()

    subscribe(location, "systemStart", "handleSystemStart")

    Map doc = getFlowDocument()
    syncLocalVarState(doc)

    Set<String> allRefHubVars = collectReferencedHubVars(doc)
    try {
        removeAllInUseGlobalVar()
        if (!allRefHubVars.isEmpty()) {
            addInUseGlobalVar(new ArrayList<String>(allRefHubVars))
        }
    } catch (Exception e) {
        logDebug("Hub Variable in-use registration note: ${e.message}")
    }

    if (isFlowPaused()) {
        refreshAppLabelBadge(doc)
        logDebug("Runtime initialized in Paused state (subscriptions cleared)")
        return
    }

    int attrSubCount = 0
    Map<Long, Set<String>> subMap = collectSubscriptionMap(doc)
    subMap.each { Long devId, Set<String> attrs ->
        def dev = resolveDevice(devId)
        if (dev != null) {
            attrs.each { String attr ->
                subscribe(dev, attr, "handleDeviceEvent")
                attrSubCount++
            }
        }
    }

    int hubVarSubCount = 0
    Set<String> subHubVars = collectSubscribedHubVars(doc)
    subHubVars.each { String hvName ->
        if (hvName) {
            subscribe(location, "variable:${hvName}", "handleVariableEvent")
            hubVarSubCount++
        }
    }

    Boolean modeUsed = usesModeEvents(doc)
    state.lastKnownMode = (location?.mode ?: "").toString()
    if (modeUsed) {
        subscribe(location, "mode", "handleModeEvent")
    }

    Boolean hsmStatusUsed = usesHsmStatusEvents(doc)
    if (hsmStatusUsed) {
        subscribe(location, "hsmStatus", "handleHsmStatusEvent")
    }

    Boolean hsmAlertUsed = usesHsmAlertEvents(doc)
    if (hsmAlertUsed) {
        subscribe(location, "hsmAlert", "handleHsmAlertEvent")
    }

    Boolean timeSolarUsed = usesTimeOrSolar(doc)
    if (timeSolarUsed) {
        subscribe(location, "sunriseTime", "handleSolarRefresh")
        subscribe(location, "sunsetTime", "handleSolarRefresh")
        subscribe(location, "sunrise", "handleSolarEvent")
        subscribe(location, "sunset", "handleSolarEvent")
        int jitterSec = ((app.id ?: 5L) as int) % 55
        int jitterMin = 1 + (((app.id ?: 0L) as int) % 3)
        schedule("${jitterSec} ${jitterMin} 0 * * ?", "scheduleDailyTimers")
        scheduleDailyTimers()
    } else {
        state.dailyScheduledPoints = []
    }

    schedulePeriodicTriggers(doc)

    Boolean reqNow = evaluateRequiredExpressionCurrent(doc, true)
    if (state.reqExprState != reqNow) state.reqExprState = reqNow

    rescheduleNextWakeup()
    refreshAppLabelBadge(doc)
    logDebug("Initialized runtime: ${subMap.size()} device(s), ${attrSubCount} attr subscription(s), modeSub=${modeUsed}, hsmSub=${hsmStatusUsed || hsmAlertUsed}, timeSolarSub=${timeSolarUsed}, reqExpr=${reqNow}")
}

String resolveEffectiveRebootPolicy(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    String perFlow = (d?.rebootPolicy ?: "default").toString().trim()
    if (perFlow in ["resume", "resetWaits", "resetAll"]) {
        return perFlow
    }
    String globalPol = (parent?.getGlobalRebootStatePolicy() ?: "resume").toString().trim()
    return (globalPol in ["resume", "resetWaits", "resetAll"]) ? globalPol : "resume"
}

void handleSystemStart(evt) {
    Map doc = getFlowDocument()
    String policy = resolveEffectiveRebootPolicy(doc)
    int waitCnt = (state.pendingWaits instanceof List) ? ((List) state.pendingWaits).size() : 0
    int repCnt = (state.activeRepeats instanceof Map) ? ((Map) state.activeRepeats).size() : 0
    int staysCnt = (state.triggerStaysTimers instanceof Map) ? ((Map) state.triggerStaysTimers).size() : 0
    int totalInFlight = waitCnt + repCnt + staysCnt

    if (policy == "resetWaits" || policy == "resetAll") {
        state.pendingWaits = []
        state.activeRepeats = [:]
        state.triggerStaysTimers = [:]
        state.crossingState = [:]
        if (policy == "resetAll") {
            state.capturedStates = [:]
            Map<String, Object> initVars = new LinkedHashMap<String, Object>()
            getLocalVarDefs(doc).each { Map vd ->
                initVars[vd.name as String] = vd.initialValue
            }
            state.localVars = initVars
            String msgAll = "Hub restarted — cleared in-flight state (${waitCnt} wait, ${repCnt} repeat, ${staysCnt} stays) & reset local variables"
            logFlow(doc, "events", msgAll)
            recordTrace("system", msgAll)
        } else if (totalInFlight > 0) {
            String msgW = "Hub restarted — cleared in-flight state (${waitCnt} wait, ${repCnt} repeat, ${staysCnt} stays)"
            logFlow(doc, "events", msgW)
            recordTrace("system", msgW)
        }
    } else if (totalInFlight > 0 && !isFlowPaused()) {
        String msgRes = "Hub restarted — resuming saved state (${waitCnt} wait, ${repCnt} repeat, ${staysCnt} stays)"
        logFlow(doc, "events", msgRes)
        recordTrace("system", msgRes)
    }

    initializeFlowRuntime()
    if (checkInactiveAndLog("systemStart")) return
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        if (expandTriggerSpecs(trig).any { it.type == "systemStart" }) {
            fireTriggerNode(doc, trig, "Hub System Startup", false, [device: "Hub", value: "systemStart"])
        }
    }
}

void schedulePeriodicTriggers(Map doc) {
    if (doc == null || isFlowPaused()) return
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    int pIdx = 0
    boolean hasDeviceHealth = false
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if (n.kind != "trigger" || n.disabled == true) return
        expandTriggerSpecs(n).each { Map sp ->
            if (sp.type == "deviceHealth") {
                hasDeviceHealth = true
                return
            }
            if (sp.type != "periodic") return
            Map cfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
            String cronExpr = buildPeriodicCronExpression(cfg, pIdx++)
            if (cronExpr) {
                try {
                    schedule(cronExpr, "handlePeriodicTrigger", [data: [nodeId: n.id.toString(), specId: sp.id.toString()], overwrite: false])
                } catch (Exception e) {
                    warnLog("Invalid periodic cron '${cronExpr}' on '${n.id}': ${e.message}")
                }
            }
        }
    }
    if (hasDeviceHealth) {
        int hSec = (((app.id ?: 7L) as int) * 3) % 55
        try {
            schedule("${hSec} 2/15 * * * ?", "handleDeviceHealthCheck", [overwrite: true])
        } catch (Exception e) {
            warnLog("Failed to schedule device health check: ${e.message}")
        }
    }
}

String buildPeriodicCronExpression(Map cfg, int idx = 0) {
    String customCron = (cfg?.cronExpression ?: "").toString().trim()
    if (customCron) return customCron
    int val = (cfg?.everyValue != null && cfg.everyValue.toString().trim().isInteger()) ? Math.max(cfg.everyValue.toString().trim().toInteger(), 1) : 5
    String unit = (cfg?.everyUnit ?: "minutes").toString().trim().toLowerCase()
    int secJit = (((app.id ?: 3L) as int) + (idx * 7)) % 55
    if (unit == "seconds") {
        int sStep = Math.min(Math.max(val, 5), 59)
        return "0/${sStep} * * * * ?"
    }
    if (unit == "hours") {
        int hStep = Math.min(Math.max(val, 1), 23)
        int mAt = (cfg?.atMinute != null && cfg.atMinute.toString().isInteger()) ? Math.min(Math.max(cfg.atMinute.toString().toInteger(), 0), 59) : 0
        return "${secJit} ${mAt} 0/${hStep} * * ?"
    }
    if (unit == "days") {
        int dStep = Math.min(Math.max(val, 1), 31)
        Map hm = parseHourMinute((cfg?.atTime ?: "00:00").toString())
        return "${secJit} ${hm.minute} ${hm.hour % 24} 1/${dStep} * ?"
    }
    int mStep = Math.min(Math.max(val, 1), 59)
    return "${secJit} 0/${mStep} * * * ?"
}

synchronized void handlePeriodicTrigger(data = null) {
    if (checkInactiveAndLog("periodic trigger")) return
    Map doc = getFlowDocument()
    String trigId = (data instanceof Map && data.nodeId != null) ? data.nodeId.toString() : ""
    if (!trigId) {
        List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
        Map firstP = (Map) nodes.find { it instanceof Map && it.kind == "trigger" && it.disabled != true && expandTriggerSpecs((Map) it).any { sp -> sp.type == "periodic" } }
        trigId = firstP?.id?.toString() ?: ""
    }
    if (!trigId) return
    Map trigNode = findNodeById(doc, trigId)
    if (trigNode != null && trigNode.disabled != true) {
        String spId = (data instanceof Map && data.specId != null) ? data.specId.toString() : (expandTriggerSpecs(trigNode).find { it.type == "periodic" }?.id?.toString() ?: trigId)
        if (checkTriggerCardSiblingGate(doc, trigNode, spId)) {
            fireTriggerNode(doc, trigNode, "Periodic schedule '${trigNode.label ?: trigId}'", false, [device: "Schedule", value: "periodic"])
        } else {
            logDebug("Trigger '${trigNode.label ?: spId}' event matched on '${spId}', waiting for sibling AND trigger condition(s)")
        }
    }
}

synchronized void handleDeviceHealthCheck() {
    if (checkInactiveAndLog("device health check")) return
    Map doc = getFlowDocument()
    Boolean reqAllowed = syncRequiredExpressionState(doc, "deviceHealthCheck")
    long nowMs = now()
    Map alerted = (state.healthAlertedDevs instanceof Map) ? new LinkedHashMap((Map) state.healthAlertedDevs) : [:]
    boolean alertedDirty = false

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        expandTriggerSpecs(trig).findAll { it.type == "deviceHealth" }.each { Map sp ->
            Map cfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
            boolean checkOff = (cfg.checkOffline != false)
            long staleSec = Math.max((((cfg.inactiveHours ?: 0) as long) * 3600L) + (((cfg.inactiveMinutes ?: 0) as long) * 60L), 0L)
            extractDeviceIds(cfg).each { Long dId ->
                def dev = resolveDevice(dId)
                if (dev == null) return
                String dName = (dev.displayName ?: dev.label ?: dev.name ?: "Device #${dId}").toString()
                boolean isOff = checkOff && (dev.currentValue("healthStatus")?.toString()?.equalsIgnoreCase("offline") == true)
                boolean isStale = false
                if (staleSec > 0L) {
                    Date la = null
                    try { la = dev.getLastActivity() } catch (Exception ignored) {}
                    isStale = (la == null) || ((nowMs - la.time) >= (staleSec * 1000L))
                }
                String aKey = "${sp.id}:${dId}"
                if (isOff || isStale) {
                    if (!alerted.containsKey(aKey)) {
                        alerted[aKey] = nowMs
                        alertedDirty = true
                        if (reqAllowed) {
                            String spId = (sp.id ?: trig.id).toString()
                            if (checkTriggerCardSiblingGate(doc, trig, spId, dId, (isOff ? "healthStatus" : "activity"), (isOff ? "offline" : "stale"))) {
                                String dLog = formatDeviceLogRef(dev, dId, dName)
                                String why = isOff
                                    ? "${dLog} healthStatus is offline"
                                    : "${dLog} inactive for >= ${formatDurationSeconds((int) Math.min(staleSec, 2147483647L))}"
                                fireTriggerNode(doc, trig, why, false, [device: dName, deviceId: dId, name: (isOff ? "healthStatus" : "activity"), value: (isOff ? "offline" : "stale")])
                            } else {
                                logDebug("Trigger '${trig.label ?: spId}' event matched on '${spId}', waiting for sibling AND trigger condition(s)")
                            }
                        }
                    }
                } else if (alerted.containsKey(aKey)) {
                    alerted.remove(aKey)
                    alertedDirty = true
                }
            }
        }
    }

    if (alerted.size() > 200) {
        List<String> dropKeys = new ArrayList<String>(alerted.keySet()).subList(0, alerted.size() - 200)
        dropKeys.each { alerted.remove(it) }
        alertedDirty = true
    }
    if (alertedDirty) {
        state.healthAlertedDevs = alerted
    }
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
}

void walkConditionGroupItems(Map grp, Closure onCond, int depth = 0) {
    if (grp == null || depth > 5) return
    if (grp.conditions instanceof List) {
        ((List) grp.conditions).each { def c ->
            if (c instanceof Map) onCond((Map) c)
        }
    }
    if (grp.groups instanceof List) {
        ((List) grp.groups).each { def sub ->
            if (sub instanceof Map) walkConditionGroupItems((Map) sub, onCond, depth + 1)
        }
    }
}

String resolveHubVarClockHHmm(String varName, String fallback = "00:00") {
    String vn = (varName ?: "").toString().trim()
    if (!vn) return fallback
    try {
        String raw = ""
        if (simSandboxCtx != null && simSandboxCtx.globalVars instanceof Map) {
            Map gMap = (Map) simSandboxCtx.globalVars
            def simEntry = gMap.entrySet().find { it.key?.toString()?.equalsIgnoreCase(vn) }
            if (simEntry != null && simEntry.value != null) {
                raw = simEntry.value.toString().trim()
            }
        }
        if (!raw) {
            def rec = getGlobalVar(vn)
            raw = (rec?.value != null) ? rec.value.toString().trim() : ""
        }
        if (!raw) return fallback
        def mIso = ISO_TIME_PATTERN.matcher(raw)
        if (mIso.find()) {
            return mIso.group(1)
        }
        if (HHMM_PATTERN.matcher(raw).matches()) {
            String[] p = raw.split(":")
            return String.format("%02d:%02d", Math.min(Math.max(p[0].toInteger(), 0), 23), Math.min(Math.max(p[1].toInteger(), 0), 59))
        }
    } catch (Exception ignored) {}
    return fallback
}

void handleSolarRefresh(evt) {
    scheduleDailyTimers()
    rescheduleNextWakeup()
}

void handleSolarEvent(evt) {
    recheckRequiredExpressionAndTimers("solar:${evt?.name}")
}

Map<Long, Set<String>> collectSubscriptionMap(Map doc) {
    Map<Long, Set<String>> map = new LinkedHashMap<Long, Set<String>>()
    Closure addSub = { def rawIds, String attr ->
        if (!attr || !(rawIds instanceof Collection)) return
        rawIds.each { rawId ->
            if (rawId != null && rawId.toString().trim().isLong()) {
                Long id = rawId.toString().trim().toLong()
                Set<String> set = map.get(id)
                if (set == null) {
                    set = new LinkedHashSet<String>()
                    map.put(id, set)
                }
                set.add(attr)
            }
        }
    }
    Closure inspectCondition = { Map cond ->
        if (cond == null) return
        String cType = (cond.type ?: "").toString()
        Map cfg = (cond.config instanceof Map) ? (Map) cond.config : cond
        if (cType == "button") {
            addSub(cfg.deviceIds, (cfg.event ?: "pushed").toString())
        } else if (cType == "variable") {
            if (cfg.compareSource == "device" && cfg.compareDeviceId != null && cfg.compareAttribute) {
                addSub([cfg.compareDeviceId], cfg.compareAttribute.toString())
            }
        } else {
            String attr = attributeForType(cType, cfg)
            if (attr) addSub(cfg.deviceIds, attr)
        }
    }

    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, inspectCondition)
    }

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map) || n.disabled == true) return
        String kind = (n.kind ?: "").toString()
        String type = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (kind == "trigger") {
            expandTriggerSpecs((Map) n).each { Map sp ->
                String spType = (sp.type ?: "").toString()
                Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                if (spType == "button") {
                    String btnEvt = (spCfg.event ?: "pushed").toString()
                    addSub(spCfg.deviceIds, btnEvt)
                } else {
                    String attr = attributeForType(spType, spCfg)
                    if (attr) addSub(spCfg.deviceIds, attr)
                }
            }
        } else if (kind == "wait" && type == "waitForConditions") {
            walkConditionGroupItems(cfg, inspectCondition)
        } else if (kind == "wait" && type == "waitForEvent") {
            String evType = (cfg.eventType ?: "switch").toString()
            if (evType == "button") {
                addSub(cfg.deviceIds, (cfg.event ?: "pushed").toString())
            } else if (evType == "variable") {
                if (cfg.compareSource == "device" && cfg.compareDeviceId != null && cfg.compareAttribute) {
                    addSub([cfg.compareDeviceId], cfg.compareAttribute.toString())
                }
            } else {
                String attr = attributeForType(evType, cfg)
                if (attr) addSub(cfg.deviceIds, attr)
            }
        } else if (kind == "action" && type == "repeatAction") {
            if (cfg.stopWhen instanceof Map) {
                walkConditionGroupItems((Map) cfg.stopWhen, inspectCondition)
            }
        }
    }
    return map
}

String attributeForType(String type, Map cfg = null) {
    switch (type) {
        case "acceleration": return "acceleration"
        case "alarm": return "alarm"
        case "battery": return "battery"
        case "carbonDioxide": return "carbonDioxide"
        case "carbonMonoxide": return "carbonMonoxide"
        case "contact": return "contact"
        case "door": return "door"
        case "energy": return "energy"
        case "gas": return "naturalGas"
        case "humidity": return "humidity"
        case "illuminance": return "illuminance"
        case "level": return "level"
        case "lock": return "lock"
        case "motion": return "motion"
        case "position": return "position"
        case "power": return "power"
        case "presence": return "presence"
        case "shock": return "shock"
        case "smoke": return "smoke"
        case "sound": return "sound"
        case "switch": return "switch"
        case "tamper": return "tamper"
        case "temperature": return "temperature"
        case "thermostatMode": return "thermostatMode"
        case "thermostatOperatingState": return "thermostatOperatingState"
        case "valve": return "valve"
        case "water": return "water"
        case "windowShade": return "windowShade"
        case "customAttribute":
            String ca = (cfg?.attribute ?: "").toString().trim()
            return (ca && !(ca in ["lockCodes", "codeChanged", "maxCodes"])) ? ca : null
        case "deviceHealth": return "healthStatus"
        default: return null
    }
}

Boolean groupHasCondType(Map grp, String targetType) {
    if (grp == null) return false
    boolean found = false
    walkConditionGroupItems(grp) { Map c ->
        if (c.type == targetType) found = true
    }
    return found
}

Boolean usesTimeOrSolar(Map doc) {
    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        if (groupHasCondType((Map) doc.requiredExpression, "timeBetween")) return true
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    return nodes.any { n ->
        if (!(n instanceof Map) || n.disabled == true) return false
        if (n.type in ["timeOfDay", "sunriseSunset", "waitUntilTime"]) return true
        if (n.kind == "trigger" && expandTriggerSpecs((Map) n).any { it.type in ["timeOfDay", "sunriseSunset"] }) return true
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (groupHasCondType(cfg, "timeBetween")) return true
        if (cfg.branches instanceof List && ((List) cfg.branches).any { b -> b instanceof Map && groupHasCondType((Map) b, "timeBetween") }) return true
        if (cfg.stopWhen instanceof Map && groupHasCondType((Map) cfg.stopWhen, "timeBetween")) return true
        return false
    }
}

Boolean usesModeEvents(Map doc) {
    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        if (groupHasCondType((Map) doc.requiredExpression, "systemMode")) return true
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    return nodes.any { n ->
        if (!(n instanceof Map) || n.disabled == true) return false
        if (n.type == "systemMode") return true
        if (n.kind == "trigger" && expandTriggerSpecs((Map) n).any { it.type == "systemMode" }) return true
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (n.kind == "wait" && n.type == "waitForEvent" && cfg.eventType?.toString() == "systemMode") return true
        if (groupHasCondType(cfg, "systemMode")) return true
        if (cfg.branches instanceof List && ((List) cfg.branches).any { b -> b instanceof Map && groupHasCondType((Map) b, "systemMode") }) return true
        if (cfg.stopWhen instanceof Map && groupHasCondType((Map) cfg.stopWhen, "systemMode")) return true
        return false
    }
}

Boolean usesHsmStatusEvents(Map doc) {
    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        if (groupHasCondType((Map) doc.requiredExpression, "hsmStatus")) return true
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    return nodes.any { n ->
        if (!(n instanceof Map) || n.disabled == true) return false
        if (n.type == "hsmStatus") return true
        if (n.kind == "trigger" && expandTriggerSpecs((Map) n).any { it.type == "hsmStatus" }) return true
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (n.kind == "wait" && n.type == "waitForEvent" && cfg.eventType?.toString() == "hsmStatus") return true
        if (groupHasCondType(cfg, "hsmStatus")) return true
        if (cfg.branches instanceof List && ((List) cfg.branches).any { b -> b instanceof Map && groupHasCondType((Map) b, "hsmStatus") }) return true
        if (cfg.stopWhen instanceof Map && groupHasCondType((Map) cfg.stopWhen, "hsmStatus")) return true
        return false
    }
}

Boolean usesHsmAlertEvents(Map doc) {
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    return nodes.any { n ->
        if (!(n instanceof Map) || n.disabled == true) return false
        if (n.type == "hsmAlert") return true
        if (n.kind == "trigger" && expandTriggerSpecs((Map) n).any { it.type == "hsmAlert" }) return true
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (n.kind == "wait" && n.type == "waitForEvent" && cfg.eventType?.toString() == "hsmAlert") return true
        if (groupHasCondType(cfg, "hsmAlert")) return true
        return false
    }
}

void scheduleDailyTimers() {
    if (isFlowPaused()) return
    Map doc = getFlowDocument()
    long nowMs = now()
    List<Map> scheduledPoints = []

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map) || n.kind != "trigger" || n.disabled == true) return
        String nId = n.id.toString()
        expandTriggerSpecs((Map) n).each { Map sp ->
            String tType = (sp.type ?: "").toString()
            Map cfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
            Long targetMs = null
            if (tType == "timeOfDay") {
                String tVar = (cfg.timeVariable ?: "").toString().trim()
                String clockStr = (cfg.timeSource?.toString() == "variable" || tVar != "")
                    ? resolveHubVarClockHHmm(tVar, (cfg.time ?: "00:00").toString())
                    : (cfg.time ?: "00:00").toString()
                targetMs = computeTodayPointEpoch("clock", clockStr, 0)
            } else if (tType == "sunriseSunset") {
                String anchor = (cfg.anchor ?: "sunset").toString()
                int offsetMin = ((cfg.offsetMinutes ?: 0) as int)
                targetMs = computeTodayPointEpoch(anchor, "00:00", offsetMin)
            }
            if (targetMs != null && targetMs > (nowMs - 1500L)) {
                scheduledPoints << [epoch: targetMs, kind: "trigger", nodeId: nId, specId: (sp.id ?: nId).toString()]
            }
        }
    }

    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression) { Map c ->
            if (c.type == "timeBetween") {
                Map cfg = (c.config instanceof Map) ? (Map) c.config : c
                Long sMs = computeTodayPointEpoch((cfg.startType ?: "clock").toString(), (cfg.startTime ?: "00:00").toString(), ((cfg.startOffsetMinutes ?: 0) as int))
                Long eMs = computeTodayPointEpoch((cfg.endType ?: "clock").toString(), (cfg.endTime ?: "00:00").toString(), ((cfg.endOffsetMinutes ?: 0) as int))
                if (sMs != null && sMs > nowMs) scheduledPoints << [epoch: sMs + 500L, kind: "reqBoundary", nodeId: (c.id ?: "req").toString()]
                if (eMs != null && eMs > nowMs) scheduledPoints << [epoch: eMs + 500L, kind: "reqBoundary", nodeId: (c.id ?: "req").toString()]
            }
        }
    }

    state.dailyScheduledPoints = scheduledPoints
    rescheduleNextWakeup()
}

long simNowMs() {
    if (simSandboxCtx == null) return now()
    long baseMs = now()
    String simClock = (simSandboxCtx.simTime ?: "").toString().trim()
    int simDow = ((simSandboxCtx.simDayOfWeek ?: 0) as int)
    if (!simClock && simDow <= 0) return baseMs
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Calendar cal = Calendar.getInstance(tz)
    cal.setTimeInMillis(baseMs)
    if (simDow >= 1 && simDow <= 7) {
        int curJavaDow = cal.get(Calendar.DAY_OF_WEEK)
        int curIsoDow = (curJavaDow == Calendar.SUNDAY) ? 7 : (curJavaDow - 1)
        int diffDays = simDow - curIsoDow
        if (diffDays != 0) cal.add(Calendar.DAY_OF_MONTH, diffDays)
    }
    if (simClock && HHMM_PATTERN.matcher(simClock).matches()) {
        Map hm = parseHourMinute(simClock)
        cal.set(Calendar.HOUR_OF_DAY, hm.hour as int)
        cal.set(Calendar.MINUTE, hm.minute as int)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

String simLocationMode() {
    if (simSandboxCtx != null && simSandboxCtx.mode != null && simSandboxCtx.mode.toString().trim() != "") {
        return simSandboxCtx.mode.toString().trim()
    }
    return (location?.mode ?: "").toString()
}

Long simLocationModeId(String modeName) {
    if (simSandboxCtx != null && simSandboxCtx.mode != null && simSandboxCtx.mode.toString().trim() != "") {
        def hit = (location?.modes ?: []).find { it?.name?.toString()?.equalsIgnoreCase(modeName) }
        return hit?.id as Long
    }
    return location?.currentMode?.id as Long
}

String simHsmStatus() {
    if (simSandboxCtx != null && simSandboxCtx.hsmStatus != null && simSandboxCtx.hsmStatus.toString().trim() != "") {
        return simSandboxCtx.hsmStatus.toString().trim()
    }
    return (location?.hsmStatus ?: "disarmed").toString()
}

Object readEffectiveDeviceAttr(def dev, String attr) {
    if (attr == null || !attr) return null
    if (simSandboxCtx != null && dev?.id != null && simSandboxCtx.devices instanceof Map) {
        Map devMap = (Map) simSandboxCtx.devices
        String dKey = dev.id.toString()
        if (devMap[dKey] instanceof Map) {
            Map aMap = (Map) devMap[dKey]
            if (aMap.containsKey(attr) && aMap[attr] != null) {
                return aMap[attr]
            }
        }
    }
    return dev?.currentValue(attr)
}

Long computeTodayPointEpoch(String refType, String clockStr, int offsetMinutes = 0, Date baseDay = null) {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Date refDate = baseDay ?: new Date(simNowMs())
    if (refType == "sunrise" || refType == "sunset") {
        Date solarBase = null
        try {
            Map ss = getSunriseAndSunset([date: refDate])
            solarBase = (refType == "sunrise") ? (ss?.sunrise as Date) : (ss?.sunset as Date)
        } catch (Exception ignored) {}
        if (solarBase == null) {
            solarBase = (refType == "sunrise") ? location?.sunrise : location?.sunset
        }
        if (solarBase == null) return null
        return solarBase.time + (offsetMinutes * 60000L)
    }

    Map hm = parseHourMinute(clockStr)
    Calendar cal = Calendar.getInstance(tz)
    cal.setTime(refDate)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    if (hm.hour == 24 && hm.minute == 0) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.add(Calendar.DAY_OF_MONTH, 1)
    } else {
        cal.set(Calendar.HOUR_OF_DAY, hm.hour as int)
        cal.set(Calendar.MINUTE, hm.minute as int)
    }
    return cal.timeInMillis + (offsetMinutes * 60000L)
}

Long computeNextOccurrenceEpoch(String refType, String clockStr, int offsetMinutes = 0) {
    long nowMs = simNowMs()
    Long todayTarget = computeTodayPointEpoch(refType, clockStr, offsetMinutes, new Date(nowMs))
    if (todayTarget != null && todayTarget > (nowMs + 500L)) {
        return todayTarget
    }
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Calendar cal = Calendar.getInstance(tz)
    cal.setTimeInMillis(nowMs)
    cal.add(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 12)
    cal.set(Calendar.MINUTE, 0)
    Long tomorrowTarget = computeTodayPointEpoch(refType, clockStr, offsetMinutes, cal.time)
    if (tomorrowTarget != null && tomorrowTarget > nowMs) {
        return tomorrowTarget
    }
    return (todayTarget != null) ? (todayTarget + 86400000L) : (nowMs + 3600000L)
}

Map parseHourMinute(String raw) {
    String s = (raw ?: "00:00").toString().trim()
    if (s == "24:00" || s == "2400") return [hour: 24, minute: 0]
    int h = 0
    int m = 0
    if (s.contains(":")) {
        String[] parts = s.split(":")
        if (parts.length >= 2 && parts[0].trim().isInteger() && parts[1].trim().isInteger()) {
            h = parts[0].trim().toInteger()
            m = parts[1].trim().toInteger()
        }
    } else if (s.length() == 4 && s.isInteger()) {
        h = s.substring(0, 2).toInteger()
        m = s.substring(2, 4).toInteger()
    }
    h = Math.min(Math.max(h, 0), 23)
    m = Math.min(Math.max(m, 0), 59)
    return [hour: h, minute: m]
}

void rescheduleNextWakeup() {
    if (isFlowPaused()) return
    long nowMs = now()
    Long earliest = null

    List daily = (state.dailyScheduledPoints instanceof List) ? (List) state.dailyScheduledPoints : []
    daily.each { item ->
        if (item instanceof Map && item.fired != true && item.epoch != null) {
            long ep = item.epoch as long
            if (earliest == null || ep < earliest) earliest = ep
        }
    }

    Map trigTimers = (state.triggerStaysTimers instanceof Map) ? (Map) state.triggerStaysTimers : [:]
    trigTimers.values().each { t ->
        if (t instanceof Map && t.deadlineEpoch != null) {
            long ep = t.deadlineEpoch as long
            if (earliest == null || ep < earliest) earliest = ep
        }
    }

    List waits = getPendingWaitsList()
    waits.each { w ->
        if (w instanceof Map) {
            if (w.resumeEpoch != null) {
                long ep = w.resumeEpoch as long
                if (earliest == null || ep < earliest) earliest = ep
            }
            if (w.holdDeadlineEpoch != null) {
                long ep = w.holdDeadlineEpoch as long
                if (earliest == null || ep < earliest) earliest = ep
            }
            if (w.timeoutEpoch != null) {
                long ep = w.timeoutEpoch as long
                if (earliest == null || ep < earliest) earliest = ep
            }
        }
    }

    Map repeats = (state.activeRepeats instanceof Map) ? (Map) state.activeRepeats : [:]
    repeats.values().each { r ->
        if (r instanceof Map && r.nextTickEpoch != null) {
            long ep = r.nextTickEpoch as long
            if (earliest == null || ep < earliest) earliest = ep
        }
    }

    if (earliest != null) {
        long delayMs = Math.max(earliest - nowMs, 250L)
        if (delayMs < 60000L) {
            runInMillis(delayMs, "handleTimerDispatch", [overwrite: true])
        } else {
            long delaySec = Math.max((long) Math.ceil(delayMs / 1000.0d), 1L)
            runIn(delaySec, "handleTimerDispatch", [overwrite: true])
        }
        logDebug("Scheduled next timer wakeup in ${delayMs}ms (${formatTs(earliest)})")
    } else {
        unschedule("handleTimerDispatch")
    }
}

Boolean isFlowInactive() {
    return isFlowPaused() || (parent?.isEngineDisabled() == true)
}

Boolean checkInactiveAndLog(String evtSummary) {
    if (isFlowPaused()) return true
    if (parent?.isEngineDisabled() == true) {
        logDebug("Ignored ${evtSummary}: Automation Engine is globally paused")
        return true
    }
    return false
}

synchronized void handleTimerDispatch() {
    if (checkInactiveAndLog("scheduled timer wakeup")) return
    Map doc = getFlowDocument()
    long nowMs = now() + 150L

    syncRequiredExpressionState(doc, "timer")

    List daily = (state.dailyScheduledPoints instanceof List) ? new ArrayList((List) state.dailyScheduledPoints) : []
    boolean dailyChanged = false
    List<Map> dueTriggers = []
    daily.each { item ->
        if (item instanceof Map && item.fired != true && item.epoch != null && (item.epoch as long) <= nowMs) {
            item.fired = true
            dailyChanged = true
            if (item.kind == "trigger") {
                dueTriggers << [nodeId: item.nodeId.toString(), specId: (item.specId ?: item.nodeId).toString()]
            }
        }
    }
    if (dailyChanged) {
        state.dailyScheduledPoints = daily
    }
    dueTriggers.each { Map dt ->
        String trigId = dt.nodeId as String
        String spId = dt.specId as String
        Map trigNode = findNodeById(doc, trigId)
        if (trigNode != null) {
            if (checkTriggerCardSiblingGate(doc, trigNode, spId)) {
                fireTriggerNode(doc, trigNode, "Scheduled trigger '${trigNode.label ?: trigId}'")
            } else {
                logDebug("Trigger '${trigNode.label ?: spId}' event matched on '${spId}', waiting for sibling AND trigger condition(s)")
            }
        }
    }

    Map trigTimers = (state.triggerStaysTimers instanceof Map) ? new LinkedHashMap((Map) state.triggerStaysTimers) : [:]
    List<String> expiredTrigKeys = []
    trigTimers.each { String k, def t ->
        if (t instanceof Map && t.deadlineEpoch != null && (t.deadlineEpoch as long) <= nowMs) {
            expiredTrigKeys << k
        }
    }
    if (!expiredTrigKeys.isEmpty()) {
        expiredTrigKeys.each { String k ->
            Map tInfo = (Map) trigTimers.remove(k)
            state.triggerStaysTimers = trigTimers
            Map trigNode = findNodeById(doc, (tInfo?.nodeId ?: "").toString())
            String spId = (tInfo?.specId ?: tInfo?.nodeId ?: "").toString()
            Map trigSpec = (trigNode != null) ? (expandTriggerSpecs(trigNode).find { it.id == spId } ?: trigNode) : null
            if (trigNode != null && trigSpec != null && checkTriggerConditionStillHolds(trigSpec)) {
                if (checkTriggerCardSiblingGate(doc, trigNode, spId, (tInfo?.deviceId != null ? (tInfo.deviceId as Long) : null), (tInfo?.name ?: "").toString(), (tInfo?.value ?: "").toString())) {
                    String staysDevInfo = (tInfo?.deviceId != null) ? " (${tInfo?.device ?: 'Device'} (#${tInfo.deviceId}))" : (tInfo?.device ? " (${tInfo.device})" : "")
                    fireTriggerNode(doc, trigNode, "Trigger '${trigNode.label ?: trigNode.id}' stayed in target state${staysDevInfo}", false, [device: (tInfo?.device ?: trigNode.label), deviceId: tInfo?.deviceId, value: (tInfo?.value ?: "")])
                } else {
                    logDebug("Trigger '${trigNode.label ?: spId}' event matched on '${spId}', waiting for sibling AND trigger condition(s)")
                }
            }
        }
        parent?.notifyChildFlowActivity()
    }

    processPendingWaits(doc, nowMs, null)
    processActiveRepeats(doc, nowMs)

    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
}

synchronized void handleModeEvent(evt) {
    String prevMode = (state.lastKnownMode ?: "").toString()
    String newMode = (evt?.value ?: location?.mode ?: "").toString()
    state.lastKnownMode = newMode
    if (checkInactiveAndLog("mode event '${newMode}'")) return
    Map doc = getFlowDocument()
    logFlow(doc, "events", "Location mode changed to '${newMode}'")

    syncRequiredExpressionState(doc, "mode:${newMode}")

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        Map matchedSp = expandTriggerSpecs(trig).find { it.type == "systemMode" && matchesSystemModeConfig((Map) it.config ?: [:], prevMode) }
        if (matchedSp != null) {
            String tId = (matchedSp.id ?: trig.id).toString()
            if (checkTriggerCardSiblingGate(doc, trig, tId, null, "mode", newMode)) {
                fireTriggerNode(doc, trig, "Mode became '${newMode}'", false, [device: "Mode", value: newMode])
            } else {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            }
        }
    }

    processPendingWaits(doc, now(), evt)
    processActiveRepeats(doc, now())
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

synchronized void handleHsmStatusEvent(evt) {
    String newStatus = (evt?.value ?: location?.hsmStatus ?: "disarmed").toString()
    if (checkInactiveAndLog("HSM status '${newStatus}'")) return
    Map doc = getFlowDocument()
    logFlow(doc, "events", "HSM status changed to '${newStatus}'")

    syncRequiredExpressionState(doc, "hsmStatus:${newStatus}")

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        Map matchedSp = expandTriggerSpecs(trig).find { it.type == "hsmStatus" && matchesHsmStatusConfig((Map) it.config ?: [:], newStatus) }
        if (matchedSp != null) {
            String tId = (matchedSp.id ?: trig.id).toString()
            if (checkTriggerCardSiblingGate(doc, trig, tId, null, "hsmStatus", newStatus)) {
                fireTriggerNode(doc, trig, "HSM status became '${newStatus}'", false, [device: "HSM", value: newStatus])
            } else {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            }
        }
    }

    processPendingWaits(doc, now(), evt)
    processActiveRepeats(doc, now())
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

synchronized void handleHsmAlertEvent(evt) {
    String alertVal = (evt?.value ?: "").toString()
    if (checkInactiveAndLog("HSM alert '${alertVal}'")) return
    Map doc = getFlowDocument()
    logFlow(doc, "events", "HSM alert event '${alertVal}'")

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        Map matchedSp = expandTriggerSpecs(trig).find { it.type == "hsmAlert" && matchesHsmAlertConfig((Map) it.config ?: [:], alertVal) }
        if (matchedSp != null) {
            String tId = (matchedSp.id ?: trig.id).toString()
            if (checkTriggerCardSiblingGate(doc, trig, tId, null, "hsmAlert", alertVal)) {
                fireTriggerNode(doc, trig, "HSM alert '${alertVal}'", false, [device: "HSM Alert", value: alertVal])
            } else {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            }
        }
    }

    processPendingWaits(doc, now(), evt)
    processActiveRepeats(doc, now())
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

synchronized void handleVariableEvent(evt) {
    String rawEvtName = (evt?.name ?: "").toString()
    String varName = rawEvtName.startsWith("variable:") ? rawEvtName.substring(9).trim() : rawEvtName.trim()
    String evtVal = (evt?.value != null ? evt.value.toString() : "")
    if (!varName || checkInactiveAndLog("Global Variable '${varName}'=${evtVal}")) return
    Map doc = getFlowDocument()

    logFlow(doc, "events", "Event: Global Variable '${varName}' = ${evtVal}")

    Boolean prevReq = (state.reqExprState != null) ? (state.reqExprState as Boolean) : evaluateRequiredExpressionCurrent(doc, true)
    Boolean curReq = syncRequiredExpressionState(doc, "variable:${varName}=${evtVal}")
    Boolean reqAllowed = curReq || (prevReq && isSameVarInReqExprAndTrigger(doc, varName))

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        expandTriggerSpecs(trig).findAll { it.type == "variable" }.each { Map sp ->
            evaluateVariableTriggerOnEvent(doc, trig, varName, evtVal, reqAllowed, sp)
        }
    }

    boolean anyTimeVarTrig = nodes.any { def n ->
        n instanceof Map && n.kind == "trigger" && n.disabled != true &&
            expandTriggerSpecs((Map) n).any { Map sp ->
                sp.type == "timeOfDay" && ((sp.config instanceof Map ? sp.config.timeVariable : null)?.toString()?.trim()?.equalsIgnoreCase(varName))
            }
    }
    if (anyTimeVarTrig) {
        scheduleDailyTimers()
    }

    List curWaits = getPendingWaitsList()
    if (!curWaits.isEmpty()) {
        boolean waitsUpdated = false
        List adjWaits = curWaits.collect { def wObj ->
            if (!(wObj instanceof Map)) return wObj
            Map w = new LinkedHashMap((Map) wObj)
            if (w.type == "waitUntilTime" && w.timeVariable?.toString()?.equalsIgnoreCase(varName)) {
                String resolvedHHmm = resolveHubVarClockHHmm(varName, "00:00")
                w.resumeEpoch = computeNextOccurrenceEpoch("clock", resolvedHHmm, ((w.offsetMinutes ?: 0) as int))
                waitsUpdated = true
            }
            return w
        }
        if (waitsUpdated) state.pendingWaits = adjWaits
    }

    processPendingWaits(doc, now(), evt)
    processActiveRepeats(doc, now())
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

synchronized void handleDeviceEvent(evt) {
    Long evtDevId = (evt?.deviceId != null) ? (evt.deviceId as Long) : null
    String evtName = (evt?.name ?: "").toString()
    String evtVal = (evt?.value ?: "").toString()
    String devName = (evt?.displayName ?: "Device").toString().trim()
    String devLog = (evtDevId != null && !devName.contains("(#${evtDevId})")) ? "${devName} (#${evtDevId})" : devName
    if (checkInactiveAndLog("${devLog} ${evtName}=${evtVal}")) return
    Map doc = getFlowDocument()

    logFlow(doc, "events", "Event: ${devLog} ${evtName} = ${evtVal}")

    Boolean prevReq = (state.reqExprState != null) ? (state.reqExprState as Boolean) : evaluateRequiredExpressionCurrent(doc, true)
    Boolean curReq = syncRequiredExpressionState(doc, "${devLog}.${evtName}=${evtVal}")

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        Boolean allowForTrig = curReq || (prevReq && isSameDeviceInReqExprAndTrigger(doc, trig, evtDevId))
        expandTriggerSpecs(trig).each { Map sp ->
            evaluateDeviceTriggerOnEvent(doc, trig, evtDevId, evtName, evtVal, devName, allowForTrig, evt, sp)
        }
    }

    processPendingWaits(doc, now(), evt)
    processActiveRepeats(doc, now())

    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

Boolean isSameDeviceInReqExprAndTrigger(Map doc, Map trig, Long evtDevId) {
    if (evtDevId == null || !isReqExprEnabled(doc)) return false
    boolean inTrig = expandTriggerSpecs(trig).any { Map sp ->
        Map tCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
        List tDevs = (tCfg.deviceIds instanceof List) ? (List) tCfg.deviceIds : []
        tDevs.any { it?.toString()?.trim()?.isLong() && it.toString().trim().toLong() == evtDevId }
    }
    if (!inTrig) return false
    boolean found = false
    if (doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression) { Map c ->
            Map cCfg = (c.config instanceof Map) ? (Map) c.config : c
            List cDevs = (cCfg.deviceIds instanceof List) ? (List) cCfg.deviceIds : []
            if (cDevs.any { it?.toString()?.toLong() == evtDevId }) found = true
        }
    }
    return found
}

void recheckRequiredExpressionAndTimers(String reason) {
    if (isFlowPaused()) return
    Map doc = getFlowDocument()
    syncRequiredExpressionState(doc, reason)
    processPendingWaits(doc, now(), null)
    processActiveRepeats(doc, now())
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    parent?.notifyChildFlowActivity()
}

Boolean isReqExprEnabled(Map doc) {
    if (!(doc?.requiredExpression instanceof Map)) return false
    Map req = (Map) doc.requiredExpression
    if (req.enabled == false) return false
    List conds = (req.conditions instanceof List) ? (List) req.conditions : []
    List grps = (req.groups instanceof List) ? (List) req.groups : []
    return !conds.isEmpty() || !grps.isEmpty()
}

Boolean evaluateRequiredExpressionCurrent(Map doc, Boolean quietEval = false) {
    if (!isReqExprEnabled(doc)) return true
    Map req = (Map) doc.requiredExpression
    return evaluateConditionGroupMap(req, null, quietEval, 0).passed == true
}

Boolean syncRequiredExpressionState(Map doc, String sourceDesc = "") {
    Boolean prev = (state.reqExprState != null) ? (state.reqExprState as Boolean) : true
    Boolean cur = evaluateRequiredExpressionCurrent(doc)
    if (state.reqExprState != cur) state.reqExprState = cur
    if (isReqExprEnabled(doc) && prev && !cur) {
        Boolean cancelOnFalse = (doc.requiredExpression?.cancelPendingOnFalse == true)
        logFlow(doc, "events", "Required Expression became FALSE (${sourceDesc})${cancelOnFalse ? ' — canceling pending waits' : ''}")
        recordTrace("reqExpr", "Required Expression became FALSE${cancelOnFalse ? ' (canceled pending waits)' : ''}")
        if (cancelOnFalse) {
            state.pendingWaits = []
            state.activeRepeats = [:]
            state.triggerStaysTimers = [:]
        }
    } else if (isReqExprEnabled(doc) && !prev && cur) {
        logFlow(doc, "events", "Required Expression became TRUE (${sourceDesc})")
        recordTrace("reqExpr", "Required Expression became TRUE")
    }
    return cur
}

void evaluateDeviceTriggerOnEvent(Map doc, Map trig, Long evtDevId, String evtName, String evtVal, String devName, Boolean reqAllowed, def rawEvt = null, Map specOverride = null) {
    Map spec = specOverride ?: trig
    String ownerNodeId = trig.id.toString()
    String tId = (spec.id ?: ownerNodeId).toString()
    String tType = (spec.type ?: "").toString()
    Map cfg = (spec.config instanceof Map) ? (Map) spec.config : [:]
    List rawIds = (cfg.deviceIds instanceof List) ? (List) cfg.deviceIds : []
    List<Long> devIds = rawIds.findAll { it != null && it.toString().trim().isLong() }.collect { it.toString().trim().toLong() }
    if (evtDevId == null || !devIds.contains(evtDevId)) return
    String devLog = (evtDevId != null && !devName.contains("(#${evtDevId})")) ? "${devName} (#${evtDevId})" : devName

    if (tType in ["switch", "level"]) {
        String reqEvtType = (cfg.eventType ?: "any").toString().trim().toLowerCase()
        if (reqEvtType in ["physical", "digital"]) {
            String actualEvtType = (rawEvt?.type ?: "").toString().trim().toLowerCase()
            if (actualEvtType != reqEvtType) {
                logDebug("Trigger '${trig.label ?: tId}' (${devLog}) skipped: event type '${actualEvtType ?: 'unspecified'}' != '${reqEvtType}'")
                return
            }
        }
    }

    if (BINARY_DEVICE_TYPES.contains(tType)) {
        String expectedAttr = attributeForType(tType, cfg)
        if (evtName != expectedAttr) return
        String targetState = (cfg.event ?: "").toString()
        boolean hasLockCodeFilter = (tType == "lock") && (cfg.anyLockCode == true || (cfg.lockCodes instanceof Collection && !((Collection) cfg.lockCodes).isEmpty()))
        String lockCodeDesc = null
        if (hasLockCodeFilter) {
            if (evtVal != "unlocked") return
            Map lcMatch = checkLockCodeEvent(cfg, rawEvt)
            if (lcMatch.matched != true) return
            lockCodeDesc = lcMatch.codeLabel as String
        }
        if (targetState == "any" || targetState == "changes") {
            if (reqAllowed) {
                if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                    fireTriggerNode(doc, trig, "${devLog} ${evtName} changed to ${evtVal}", false, [device: devName, deviceId: evtDevId, name: evtName, value: evtVal])
                } else {
                    logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                }
            }
            return
        }
        int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)
        String matchMode = (cfg.matchMode ?: (tType == "presence" && targetState == "not present" ? "all" : "any")).toString()

        boolean matchesNow = checkBinaryDevicesState(devIds, expectedAttr, targetState, matchMode, evtDevId, evtVal)
        String timerKey = "${tId}"
        Map trigTimers = (state.triggerStaysTimers instanceof Map) ? new LinkedHashMap((Map) state.triggerStaysTimers) : [:]

        if (staysSec <= 0) {
            boolean directEvtMatch = (evtVal == targetState) || (expectedAttr == "alarm" && targetState == "on" && evtVal in ["siren", "strobe", "both", "on"])
            if (directEvtMatch && matchesNow) {
                if (reqAllowed) {
                    if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                        String ctxVal = lockCodeDesc ?: evtVal
                        fireTriggerNode(doc, trig, "${devLog} ${evtName} ${evtVal}${lockCodeDesc ? ' (code: ' + lockCodeDesc + ')' : ''}", false, [device: devName, deviceId: evtDevId, name: evtName, value: ctxVal])
                    } else {
                        logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                    }
                } else {
                    logDebug("Trigger '${trig.label ?: tId}' matched (${devLog} ${evtName}=${evtVal}) but skipped: Required Expression is FALSE")
                }
            }
        } else {
            if (matchesNow && reqAllowed) {
                if (!trigTimers.containsKey(timerKey)) {
                    trigTimers[timerKey] = [nodeId: ownerNodeId, specId: tId, deviceId: evtDevId, name: evtName, deadlineEpoch: now() + (staysSec * 1000L), device: devName, value: evtVal]
                    state.triggerStaysTimers = trigTimers
                    String startMsg = "Trigger '${trig.label ?: ownerNodeId}' started ${staysSec}s stays countdown (${devLog} ${evtName}=${evtVal})"
                    logFlow(doc, "triggers", startMsg)
                    recordTrace("trigger", startMsg)
                }
            } else if (trigTimers.containsKey(timerKey)) {
                trigTimers.remove(timerKey)
                state.triggerStaysTimers = trigTimers
                String cancelMsg = "Trigger '${trig.label ?: ownerNodeId}' canceled stays countdown (${devLog} ${evtName}=${evtVal})"
                logFlow(doc, "triggers", cancelMsg)
                recordTrace("trigger", cancelMsg)
            }
        }
        return
    }

    if (tType == "button") {
        String targetBtnEvt = (cfg.event ?: "pushed").toString()
        if (evtName != targetBtnEvt) return
        int expectedBtn = ((cfg.buttonNumber ?: 0) as int)
        int actualBtn = evtVal.isInteger() ? evtVal.toInteger() : 1
        if (expectedBtn <= 0 || expectedBtn == actualBtn) {
            if (reqAllowed) {
                if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                    fireTriggerNode(doc, trig, "${devLog} button ${actualBtn} ${evtName}", false, [device: devName, deviceId: evtDevId, value: "${actualBtn}"])
                } else {
                    logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                }
            } else {
                logDebug("Button trigger '${trig.label ?: tId}' matched (${devLog} button #${actualBtn} ${evtName}) but skipped: Required Expression is FALSE")
            }
        }
        return
    }

    if (NUMERIC_DEVICE_TYPES.contains(tType)) {
        String expectedAttr = attributeForType(tType, cfg)
        if (evtName != expectedAttr) return
        Double numVal = parseDoubleSafe(evtVal)
        String op = (cfg.operator ?: "lte").toString()
        if (op == "changes") {
            if (numVal != null && reqAllowed) {
                if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                    fireTriggerNode(doc, trig, "${devLog} ${evtName} changed (${numVal})", false, [device: devName, deviceId: evtDevId, name: evtName, value: "${numVal}"])
                } else {
                    logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                }
            }
            return
        }
        Double threshold = parseDoubleSafe(cfg.value)
        if (numVal == null || threshold == null) return
        boolean crossingOnly = (cfg.crossingOnly != false)
        String matchMode = (cfg.matchMode ?: "any").toString()
        boolean evtPasses = compareNumeric(numVal, op, threshold)
        boolean passesNow = evtPasses && ((matchMode != "all" || devIds.size() <= 1) || devIds.every { Long dId ->
            if (dId == evtDevId) return evtPasses
            Double v = parseDoubleSafe(readEffectiveDeviceAttr(resolveDevice(dId), expectedAttr))
            v != null && compareNumeric(v, op, threshold)
        })

        String crossKey = (matchMode == "all" && devIds.size() > 1) ? "${tId}:all" : "${tId}:${evtDevId}"
        Map crossMap = (state.crossingState instanceof Map) ? new LinkedHashMap((Map) state.crossingState) : [:]
        Boolean wasPassing = crossMap.containsKey(crossKey) ? (crossMap[crossKey] == true) : false
        crossMap[crossKey] = passesNow
        state.crossingState = crossMap

        int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)
        if (staysSec > 0) {
            String timerKey = (matchMode == "all" && devIds.size() > 1) ? "${tId}:all" : "${tId}:${evtDevId}"
            Map trigTimers = (state.triggerStaysTimers instanceof Map) ? new LinkedHashMap((Map) state.triggerStaysTimers) : [:]
            if (passesNow && reqAllowed) {
                if (!trigTimers.containsKey(timerKey)) {
                    trigTimers[timerKey] = [nodeId: ownerNodeId, specId: tId, deviceId: evtDevId, name: evtName, deadlineEpoch: now() + (staysSec * 1000L), device: devName, value: "${numVal}"]
                    state.triggerStaysTimers = trigTimers
                    String startMsg = "Numeric trigger '${trig.label ?: ownerNodeId}' started ${staysSec}s stays countdown (${devLog} ${evtName}=${numVal})"
                    logFlow(doc, "triggers", startMsg)
                    recordTrace("trigger", startMsg)
                }
            } else if (trigTimers.containsKey(timerKey)) {
                trigTimers.remove(timerKey)
                state.triggerStaysTimers = trigTimers
                String cancelMsg = "Numeric trigger '${trig.label ?: ownerNodeId}' canceled stays countdown (${devLog} ${evtName}=${numVal})"
                logFlow(doc, "triggers", cancelMsg)
                recordTrace("trigger", cancelMsg)
            }
            return
        }

        if (passesNow) {
            if (crossingOnly && wasPassing) {
                logDebug("Numeric trigger '${trig.label ?: tId}' (${devLog} ${evtName}=${numVal} ${formatOp(op)} ${threshold}) skipped: already past threshold (crossingOnly)")
            } else if (!reqAllowed) {
                logDebug("Numeric trigger '${trig.label ?: tId}' (${devLog} ${evtName}=${numVal} ${formatOp(op)} ${threshold}) skipped: Required Expression is FALSE")
            } else if (!checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            } else {
                fireTriggerNode(doc, trig, "${devLog} ${evtName} (${numVal}) ${formatOp(op)} ${threshold}", false, [device: devName, deviceId: evtDevId, name: evtName, value: "${numVal}"])
            }
        }
        return
    }

    if (tType == "customAttribute") {
        String expectedAttr = attributeForType(tType, cfg)
        if (!expectedAttr || evtName != expectedAttr) return
        String op = (cfg.operator ?: "eq").toString()
        if (op == "changes") {
            if (reqAllowed) {
                if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                    fireTriggerNode(doc, trig, "${devLog} ${evtName} changed to ${evtVal}", false, [device: devName, deviceId: evtDevId, name: evtName, value: evtVal])
                } else {
                    logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                }
            }
            return
        }
        String matchMode = (cfg.matchMode ?: "any").toString()
        boolean evtPasses = evaluateCustomAttrValue(evtVal, op, cfg.value)
        boolean passesNow = evtPasses && ((matchMode != "all" || devIds.size() <= 1) || devIds.every { Long dId ->
            if (dId == evtDevId) return evtPasses
            def dev = resolveDevice(dId)
            dev != null && evaluateCustomAttrValue(readEffectiveDeviceAttr(dev, expectedAttr), op, cfg.value)
        })
        boolean isIneq = (op in ["lt", "lte", "gt", "gte"])
        boolean crossingOnly = isIneq && (cfg.crossingOnly != false)
        String crossKey = (matchMode == "all" && devIds.size() > 1) ? "${tId}:all" : "${tId}:${evtDevId}"
        Boolean wasPassing = false
        if (isIneq) {
            Map crossMap = (state.crossingState instanceof Map) ? new LinkedHashMap((Map) state.crossingState) : [:]
            wasPassing = crossMap.containsKey(crossKey) ? (crossMap[crossKey] == true) : false
            crossMap[crossKey] = passesNow
            state.crossingState = crossMap
        }
        int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)
        if (staysSec > 0) {
            String timerKey = (matchMode == "all" && devIds.size() > 1) ? "${tId}:all" : "${tId}:${evtDevId}"
            Map trigTimers = (state.triggerStaysTimers instanceof Map) ? new LinkedHashMap((Map) state.triggerStaysTimers) : [:]
            if (passesNow && reqAllowed) {
                if (!trigTimers.containsKey(timerKey)) {
                    trigTimers[timerKey] = [nodeId: ownerNodeId, specId: tId, deviceId: evtDevId, name: evtName, deadlineEpoch: now() + (staysSec * 1000L), device: devName, value: evtVal]
                    state.triggerStaysTimers = trigTimers
                    String startMsg = "Custom attribute trigger '${trig.label ?: ownerNodeId}' started ${staysSec}s stays countdown (${devLog} ${evtName}=${evtVal})"
                    logFlow(doc, "triggers", startMsg)
                    recordTrace("trigger", startMsg)
                }
            } else if (trigTimers.containsKey(timerKey)) {
                trigTimers.remove(timerKey)
                state.triggerStaysTimers = trigTimers
                String cancelMsg = "Custom attribute trigger '${trig.label ?: ownerNodeId}' canceled stays countdown (${devLog} ${evtName}=${evtVal})"
                logFlow(doc, "triggers", cancelMsg)
                recordTrace("trigger", cancelMsg)
            }
            return
        }
        if (passesNow) {
            if (crossingOnly && wasPassing) {
                logDebug("Custom attribute trigger '${trig.label ?: tId}' (${devLog} ${evtName}=${evtVal}) skipped: already past threshold")
            } else if (!reqAllowed) {
                logDebug("Custom attribute trigger '${trig.label ?: tId}' (${devLog} ${evtName}=${evtVal}) skipped: Required Expression is FALSE")
            } else if (!checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            } else {
                fireTriggerNode(doc, trig, "${devLog} ${evtName} (${evtVal}) ${formatOp(op)} ${cfg.value ?: ''}", false, [device: devName, deviceId: evtDevId, name: evtName, value: evtVal])
            }
        }
        return
    }

    if (tType == "deviceHealth") {
        if (evtName != "healthStatus" || cfg.checkOffline == false) return
        Map alerted = (state.healthAlertedDevs instanceof Map) ? new LinkedHashMap((Map) state.healthAlertedDevs) : [:]
        String aKey = "${tId}:${evtDevId}"
        if (evtVal.equalsIgnoreCase("offline")) {
            if (!alerted.containsKey(aKey)) {
                alerted[aKey] = now()
                state.healthAlertedDevs = alerted
                if (reqAllowed) {
                    if (checkTriggerCardSiblingGate(doc, trig, tId, evtDevId, evtName, evtVal)) {
                        fireTriggerNode(doc, trig, "${devLog} healthStatus became offline", false, [device: devName, deviceId: evtDevId, name: "healthStatus", value: "offline"])
                    } else {
                        logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
                    }
                }
            }
        } else if (alerted.containsKey(aKey)) {
            alerted.remove(aKey)
            state.healthAlertedDevs = alerted
        }
    }
}

Boolean evaluateCustomAttrValue(Object actualRaw, String op, Object expectedRaw) {
    if (op == "changes") return true
    if (actualRaw == null) return false
    String actualStr = actualRaw.toString().trim()
    String expectedStr = (expectedRaw != null) ? expectedRaw.toString().trim() : ""
    if (op == "contains") {
        return expectedStr != "" && actualStr.toLowerCase().contains(expectedStr.toLowerCase())
    }
    Double aNum = parseDoubleSafe(actualStr)
    Double eNum = parseDoubleSafe(expectedStr)
    if (op in ["lt", "lte", "gt", "gte"]) {
        if (aNum == null || eNum == null) return false
        return compareNumeric(aNum, op, eNum)
    }
    if (aNum != null && eNum != null) {
        return compareNumeric(aNum, op, eNum)
    }
    boolean eq = actualStr.equalsIgnoreCase(expectedStr)
    return (op == "neq") ? !eq : eq
}

Boolean checkTriggerCardSiblingGate(Map doc, Map trig, String firingSpecId, Long evtDevId = null, String evtName = null, String evtVal = null) {
    String trigOp = ((trig?.config instanceof Map) ? (((Map) trig.config).triggerOperator ?: "any") : "any").toString().trim().toLowerCase()
    if (trigOp != "all") return true
    List<Map> specs = expandTriggerSpecs(trig)
    if (specs.size() <= 1) return true
    return specs.every { Map sp ->
        String spId = (sp.id ?: "").toString()
        if (spId == firingSpecId) return true
        String spType = (sp.type ?: "").toString()
        Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
        if (spType == "systemMode") {
            return matchesSystemModeConfig(spCfg, null)
        }
        if (spType == "hsmStatus") {
            return matchesHsmStatusConfig(spCfg, null)
        }
        if (spType == "variable") {
            String vName = (spCfg.varName ?: "").toString().trim()
            if (!vName) return false
            String vOp = (spCfg.operator ?: "eq").toString()
            if (vOp == "changes" || vOp == "any") {
                return evtName != null && evtName.equalsIgnoreCase("variable:${vName}")
            }
            return evaluateVariableComparison(doc, "global", vName, vOp, (spCfg.compareSource ?: "constant").toString(), spCfg, evtName, evtVal).passed == true
        }
        if (BINARY_DEVICE_TYPES.contains(spType) || NUMERIC_DEVICE_TYPES.contains(spType) || spType == "customAttribute") {
            return checkTriggerConditionStillHolds([type: spType, config: spCfg], evtDevId, evtName, evtVal)
        }
        if (spType == "deviceHealth") {
            List<Long> dIds = extractDeviceIds(spCfg)
            if (dIds.isEmpty()) return false
            return dIds.any { Long dId ->
                if (evtDevId != null && dId == evtDevId && evtName == "healthStatus" && evtVal != null) {
                    return evtVal.equalsIgnoreCase("offline")
                }
                def dev = resolveDevice(dId)
                dev != null && readEffectiveDeviceAttr(dev, "healthStatus")?.toString()?.equalsIgnoreCase("offline")
            }
        }
        return false
    }
}

Boolean checkTriggerConditionStillHolds(Map trig, Long overrideDevId = null, String overrideAttr = null, String overrideVal = null) {
    String tType = (trig.type ?: "").toString()
    Map cfg = (trig.config instanceof Map) ? (Map) trig.config : [:]
    if (tType == "variable") {
        Map d = getFlowDocument()
        return evaluateVariableComparison(d, "global", (cfg.varName ?: "").toString(), (cfg.operator ?: "eq").toString(), (cfg.compareSource ?: "constant").toString(), cfg, overrideAttr, overrideVal).passed == true
    }
    List<Long> devIds = ((cfg.deviceIds instanceof List) ? (List) cfg.deviceIds : []).findAll { it != null && it.toString().trim().isLong() }.collect { it.toString().trim().toLong() }
    String expectedAttr = attributeForType(tType, cfg)
    if (!expectedAttr || devIds.isEmpty()) return false
    Long effDevId = (overrideDevId != null && overrideAttr == expectedAttr) ? overrideDevId : null
    if (NUMERIC_DEVICE_TYPES.contains(tType)) {
        String op = (cfg.operator ?: "lte").toString()
        if (op == "changes") return effDevId != null && devIds.contains(effDevId)
        Double threshold = parseDoubleSafe(cfg.value)
        if (threshold == null) return false
        String matchMode = (cfg.matchMode ?: "any").toString()
        Closure<Boolean> checkNumDev = { Long dId ->
            Object rawV = (effDevId != null && dId == effDevId && overrideVal != null) ? overrideVal : readEffectiveDeviceAttr(resolveDevice(dId), expectedAttr)
            Double val = parseDoubleSafe(rawV)
            val != null && compareNumeric(val, op, threshold)
        }
        return (matchMode == "all") ? devIds.every(checkNumDev) : devIds.any(checkNumDev)
    }
    if (tType == "customAttribute") {
        String op = (cfg.operator ?: "eq").toString()
        if (op == "changes") return effDevId != null && devIds.contains(effDevId)
        String matchMode = (cfg.matchMode ?: "any").toString()
        Closure<Boolean> checkDev = { Long dId ->
            def dev = resolveDevice(dId)
            if (dev == null && !(effDevId != null && dId == effDevId)) return false
            Object rawV = (effDevId != null && dId == effDevId && overrideVal != null) ? overrideVal : readEffectiveDeviceAttr(dev, expectedAttr)
            evaluateCustomAttrValue(rawV, op, cfg.value)
        }
        return (matchMode == "all") ? devIds.every(checkDev) : devIds.any(checkDev)
    }
    String targetState = (cfg.event ?: "").toString()
    if (targetState == "any" || targetState == "changes") {
        return effDevId != null && devIds.contains(effDevId)
    }
    String matchMode = (cfg.matchMode ?: (tType == "presence" && targetState == "not present" ? "all" : "any")).toString()
    return checkBinaryDevicesState(devIds, expectedAttr, targetState, matchMode, effDevId, overrideVal)
}

Boolean checkBinaryDevicesState(List<Long> devIds, String attr, String expectedVal, String matchMode, Long overrideDevId = null, String overrideVal = null) {
    if (!devIds || devIds.isEmpty()) return false
    Closure<Boolean> valMatches = { String v ->
        if (v == null) return false
        if (attr == "alarm" && expectedVal == "on") return v in ["siren", "strobe", "both", "on"]
        return v == expectedVal
    }
    Closure<Boolean> devMatches = { Long dId ->
        if (overrideDevId != null && dId == overrideDevId && overrideVal != null) {
            return valMatches(overrideVal)
        }
        def dev = resolveDevice(dId)
        if (dev == null) return false
        String cur = readEffectiveDeviceAttr(dev, attr)?.toString()
        return valMatches(cur)
    }
    return (matchMode == "all") ? devIds.every(devMatches) : devIds.any(devMatches)
}

void fireTriggerNode(Map doc, Map trigNode, String reason, Boolean bypassReqExpr = false, Map triggerCtx = null) {
    if (isFlowPaused()) return
    if (!bypassReqExpr && !evaluateRequiredExpressionCurrent(doc, true)) {
        logDebug("Ignored trigger '${reason}' because Required Expression is FALSE")
        return
    }

    state.lastTriggerContext = [
        device  : (triggerCtx?.device ?: trigNode?.label ?: "Trigger").toString(),
        deviceId: (triggerCtx?.deviceId != null ? (triggerCtx.deviceId as Long) : null),
        name    : (triggerCtx?.name != null ? triggerCtx.name.toString() : ""),
        value   : (triggerCtx?.value != null ? triggerCtx.value.toString() : ""),
        ts      : now()
    ]

    String retriggerMode = (doc.retriggerMode ?: "restart").toString()
    List existingWaits = getPendingWaitsList()
    if (!existingWaits.isEmpty()) {
        if (retriggerMode == "ignore") {
            logFlow(doc, "triggers", "Ignored trigger '${reason}' (retriggerMode=ignore, ${existingWaits.size()} wait active)")
            recordTrace("trigger", "Ignored re-trigger (${reason}) while waiting")
            return
        } else if (retriggerMode == "restart") {
            state.pendingWaits = []
            logFlow(doc, "triggers", "Re-triggered (${reason}) — canceled ${existingWaits.size()} pending wait(s) and restarting")
        }
    }

    long trigTs = now()
    state.lastTriggeredAt = trigTs
    state.runCount = resolveRunCount() + 1L
    logFlow(doc, "triggers", "Triggered: ${reason}")
    recordTrace("trigger", "Triggered: ${reason}")
    recordExecutedStep(trigNode.id.toString(), "trigger")

    String runId = "run_${now()}_${Math.abs(new Random().nextInt(9999))}"
    List<String> nextNodeIds = findNextTargets(doc, trigNode.id.toString(), "next")
    nextNodeIds.each { String targetId ->
        executeFromNode(doc, targetId, runId, false, [])
    }
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
}

Map runFlowFromParent(Boolean bypassConditions = false, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    if (isFlowPaused()) {
        return [success: false, error: "Flow is currently paused"]
    }
    if (parent?.isEngineDisabled() == true) {
        logDebug("Manual run (via ${src}) rejected: Automation Engine is globally paused")
        return [success: false, error: "Automation Engine is currently paused"]
    }
    Map doc = getFlowDocument()
    if (!bypassConditions && !evaluateRequiredExpressionCurrent(doc)) {
        String skipMsg = "Manual run (via ${src}) skipped: Required Expression is FALSE"
        logFlow(doc, "triggers", skipMsg)
        recordTrace("manual", skipMsg)
        return [success: false, skipped: true, reason: "Required Expression is FALSE"]
    }

    long runTs = now()
    state.lastTriggerContext = [device: src, value: "manual", ts: runTs]
    state.lastTriggeredAt = runTs
    state.runCount = resolveRunCount() + 1L

    String retriggerMode = (doc.retriggerMode ?: "restart").toString()
    if (retriggerMode == "restart") {
        state.pendingWaits = []
    }
    String runId = "manual_${now()}"
    String startMsg = "Triggered manually (via ${src}, bypassConditions=${bypassConditions})"
    logFlow(doc, "triggers", startMsg)
    recordTrace("manual", startMsg)

    List<String> entryTargets = findEntryActionTargets(doc)
    entryTargets.each { String targetId ->
        executeFromNode(doc, targetId, runId, false, [])
    }
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
    return [success: true, runId: runId, pendingWaitCount: getPendingWaitsList().size()]
}

Map executeSingleStepFromParent(String nodeId, Map overrideNode = null, Map overrideReq = null, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    if (parent?.isEngineDisabled() == true) {
        return [success: false, error: "Automation Engine is currently paused"]
    }
    Map doc = getFlowDocument()
    String targetId = (nodeId ?: "").toString().trim()
    if (!targetId) {
        return [success: false, error: "Missing step ID."]
    }
    if (targetId == "__req__") {
        Map evalDoc = (overrideReq instanceof Map) ? (new LinkedHashMap(doc) + [requiredExpression: overrideReq]) : doc
        Boolean passed = evaluateRequiredExpressionCurrent(evalDoc, false)
        String gateSummary = !isReqExprEnabled(evalDoc)
            ? "Required Expression Gate is Disabled (passes)"
            : "Required Expression Gate evaluated -> ${passed ? 'TRUE' : 'FALSE'}"
        logFlow(doc, "actions", "Step Execute (${src}): ${gateSummary}")
        recordTrace("manual", "Step Execute (${src}): ${gateSummary}")
        recordExecutedStep("__req__", "gate")
        return [success: true, nodeId: targetId, kind: "gate", passed: passed, summary: gateSummary]
    }
    Map node = (overrideNode instanceof Map && overrideNode.kind) ? (Map) overrideNode : findNodeById(doc, targetId)
    if (node == null) {
        return [success: false, error: "Step '${targetId}' not found in Flow."]
    }
    String kind = (node.kind ?: "").toString()
    String label = (node.label ?: node.type ?: targetId).toString()
    if (kind == "action") {
        recordExecutedStep(targetId, "action")
        String sum = executeActionNode(doc, node, false)
        refreshAppLabelBadge(doc)
        rescheduleNextWakeup()
        return [success: true, nodeId: targetId, kind: "action", summary: sum]
    }
    if (kind == "decision") {
        Map decRes = evaluateDecisionNode(node, false)
        String chosen = (decRes.selectedPort ?: "none").toString()
        recordExecutedStep(targetId, "decision", chosen)
        String sum = "Branch '${label}' evaluated -> ${chosen}"
        logFlow(doc, "actions", "Step Execute (${src}): ${sum}")
        recordTrace("decision", "Step Execute (${src}): ${sum}")
        return [success: true, nodeId: targetId, kind: "decision", selectedPort: chosen, summary: sum]
    }
    if (kind == "wait") {
        recordExecutedStep(targetId, "wait")
        Map wOut = handleWaitNodeArrival(doc, node, "step_eval_${now()}", true)
        String sum = "Wait '${label}' evaluated -> ${wOut.summary ?: (wOut.immediatePass ? 'Passed immediately' : 'Would wait')}"
        logFlow(doc, "actions", "Step Execute (${src}): ${sum}")
        recordTrace("manual", "Step Execute (${src}): ${sum}")
        return [success: true, nodeId: targetId, kind: "wait", immediatePass: (wOut.immediatePass == true), summary: sum]
    }
    if (kind == "trigger") {
        recordExecutedStep(targetId, "trigger")
        List<String> nextIds = findNextTargets(doc, targetId, "next")
        if (nextIds.isEmpty()) {
            return [success: true, nodeId: targetId, kind: "trigger", summary: "Trigger '${label}' has no connected downstream steps."]
        }
        String runId = "step_trig_${now()}"
        state.lastTriggerContext = [device: label, value: "step-test", ts: now()]
        logFlow(doc, "triggers", "Manual trigger step test (${src}): ${label}")
        recordTrace("manual", "Executed trigger step '${label}'")
        nextIds.each { String nxId -> executeFromNode(doc, nxId, runId, false, []) }
        refreshAppLabelBadge(doc)
        rescheduleNextWakeup()
        return [success: true, nodeId: targetId, kind: "trigger", summary: "Fired trigger '${label}' -> ran ${nextIds.size()} downstream path(s)"]
    }
    return [success: true, nodeId: targetId, kind: kind, summary: "Step '${label}' checked"]
}

List<String> findEntryActionTargets(Map doc) {
    Set<String> targets = new LinkedHashSet<String>()
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.findAll { it instanceof Map && it.kind == "trigger" && it.disabled != true }.each { Map trig ->
        findNextTargets(doc, trig.id.toString(), "next").each { String t -> targets.add(t) }
    }
    return new ArrayList<String>(targets)
}

void executeFromNode(Map doc, String startNodeId, String runId, Boolean dryRun, List<Map> simSteps) {
    String curId = startNodeId
    int steps = 0
    while (curId != null && steps < MAX_SYNC_STEPS) {
        steps++
        Map node = findNodeById(doc, curId)
        if (node == null) break

        String kind = (node.kind ?: "").toString()
        String type = (node.type ?: "").toString()
        Map cfg = (node.config instanceof Map) ? (Map) node.config : [:]

        if (node.disabled == true) {
            if (dryRun) {
                simSteps << [nodeId: curId, kind: kind, type: type, disabled: true, summary: "Skipped disabled step '${node.label ?: curId}'"]
            } else {
                logDebug("Skipped disabled step '${node.label ?: curId}'")
            }
            List<String> nxDis = (kind == "decision") ? (findNextTargets(doc, curId, "else") ?: findNextTargets(doc, curId, "b0")) : findNextTargets(doc, curId, "next")
            curId = nxDis ? nxDis[0] : null
            continue
        }

        if (kind == "merge") {
            if (!dryRun) recordExecutedStep(curId, "merge")
            List<String> nx = findNextTargets(doc, curId, "next")
            curId = nx ? nx[0] : null
            continue
        }

        if (kind == "decision") {
            Map decResult = evaluateDecisionNode(node)
            String chosenPort = decResult.selectedPort as String
            if (dryRun) {
                simSteps << [
                    nodeId       : curId,
                    kind         : "decision",
                    label        : (node.label ?: "Decision"),
                    selectedPort : chosenPort,
                    branchDetails: decResult.branches
                ]
            } else {
                recordExecutedStep(curId, "decision", chosenPort)
                logFlow(doc, "actions", "Decision '${node.label ?: curId}' -> port '${chosenPort}'")
                recordTrace("decision", "Decision '${node.label ?: curId}' selected '${chosenPort}'")
            }
            if (!chosenPort) break
            List<String> nx = findNextTargets(doc, curId, chosenPort)
            curId = nx ? nx[0] : null
            continue
        }

        if (kind == "action") {
            if (type == "repeatAction") {
                List<String> loopTargets = findNextTargets(doc, curId, "loop")
                if (!loopTargets.isEmpty()) {
                    int intervalSec = Math.max(resolveDurationSeconds(cfg, doc), 1)
                    if (dryRun) {
                        simSteps << [nodeId: curId, kind: "action", type: type, summary: "Repeat subgraph every ${formatDurationSeconds(intervalSec)}"]
                        loopTargets.each { String lId -> executeFromNode(doc, lId, "${runId}_loop", true, simSteps) }
                        List<String> nxDry = findNextTargets(doc, curId, "next")
                        curId = nxDry ? nxDry[0] : null
                        continue
                    }
                    Map stopWhen = (cfg.stopWhen instanceof Map) ? (Map) cfg.stopWhen : null
                    boolean stopAlready = (stopWhen != null && isConditionGroupNonEmpty(stopWhen) && evaluateConditionGroupMap(stopWhen).passed == true)
                    if (stopAlready) {
                        logFlow(doc, "actions", "Repeat '${node.label ?: curId}' skipped — stopWhen already TRUE")
                        List<String> nxSkip = findNextTargets(doc, curId, "next")
                        curId = nxSkip ? nxSkip[0] : null
                        continue
                    }
                    recordExecutedStep(curId, "repeat")
                    logFlow(doc, "actions", "Action: Repeat subgraph every ${formatDurationSeconds(intervalSec)} (iteration #1)")
                    recordTrace("repeat", "Started repeat subgraph '${node.label ?: curId}'")
                    loopTargets.each { String lId -> executeFromNode(doc, lId, "${runId}_rep1", false, []) }
                    int maxIter = ((cfg.maxIterations ?: 0) as int)
                    if (maxIter == 1) {
                        List<String> nxOne = findNextTargets(doc, curId, "next")
                        curId = nxOne ? nxOne[0] : null
                        continue
                    }
                    Map repeats = (state.activeRepeats instanceof Map) ? new LinkedHashMap((Map) state.activeRepeats) : [:]
                    repeats[curId] = [
                        nodeId               : curId,
                        iterations           : 1,
                        isSubgraph           : true,
                        resumeNextAfterRepeat: true,
                        runId                : runId,
                        triggerContext       : (state.lastTriggerContext instanceof Map ? new LinkedHashMap((Map) state.lastTriggerContext) : null),
                        nextTickEpoch        : now() + (intervalSec * 1000L)
                    ]
                    state.activeRepeats = repeats
                    break
                }
            }
            if (!dryRun) recordExecutedStep(curId, "action")
            String summary = executeActionNode(doc, node, dryRun)
            if (dryRun) {
                simSteps << [nodeId: curId, kind: "action", type: type, summary: summary]
            }
            List<String> nx = findNextTargets(doc, curId, "next")
            curId = nx ? nx[0] : null
            continue
        }

        if (kind == "wait") {
            Map waitOutcome = handleWaitNodeArrival(doc, node, runId, dryRun)
            if (dryRun) {
                simSteps << [
                    nodeId       : curId,
                    kind         : "wait",
                    type         : type,
                    wouldSuspend : (waitOutcome.suspended == true),
                    immediatePass: (waitOutcome.immediatePass == true),
                    summary      : waitOutcome.summary
                ]
                List<String> nx = findNextTargets(doc, curId, "next")
                curId = nx ? nx[0] : null
                continue
            }
            if (waitOutcome.immediatePass == true) {
                recordExecutedStep(curId, "wait")
                List<String> nx = findNextTargets(doc, curId, "next")
                curId = nx ? nx[0] : null
                continue
            }
            break
        }

        break
    }
}

int resolveWaitStaysSeconds(Map cfg) {
    if (cfg?.staysByMode instanceof Map) {
        Map sbm = (Map) cfg.staysByMode
        String curModeName = simLocationMode()
        Long curModeId = simLocationModeId(curModeName)
        def rawOverride = null
        if (curModeId != null && sbm.containsKey(curModeId.toString())) {
            rawOverride = sbm[curModeId.toString()]
        } else if (curModeName && sbm.containsKey(curModeName)) {
            rawOverride = sbm[curModeName]
        } else if (curModeName) {
            def ciKey = sbm.keySet().find { it != null && it.toString().equalsIgnoreCase(curModeName) }
            if (ciKey != null) rawOverride = sbm[ciKey]
        }
        if (rawOverride != null && rawOverride.toString().trim() != "") {
            Double parsed = parseDoubleSafe(rawOverride)
            if (parsed != null && parsed >= 0d) {
                return Math.max((int) Math.round(parsed), 0)
            }
        }
    }
    return Math.max(((cfg?.staysSeconds ?: 0) as int), 0)
}

Map handleWaitNodeArrival(Map doc, Map waitNode, String runId, Boolean dryRun) {
    String wId = waitNode.id.toString()
    String wType = (waitNode.type ?: "").toString()
    Map cfg = (waitNode.config instanceof Map) ? (Map) waitNode.config : [:]
    long nowMs = simNowMs()

    if (wType == "delay") {
        int baseSec = resolveDurationSeconds(cfg, doc)
        if (baseSec <= 0) {
            return [immediatePass: true, suspended: false, summary: "Delay 0s (immediate)"]
        }
        int jitterSec = Math.max(((cfg.randomJitterSeconds ?: 0) as int), 0)
        boolean randomUpTo = (cfg.randomUpTo == true)
        int totalSec = baseSec
        if (!dryRun) {
            if (randomUpTo && baseSec > 1) {
                totalSec = 1 + new Random().nextInt(baseSec)
            } else if (jitterSec > 0) {
                totalSec = Math.max(1, baseSec + new Random().nextInt((jitterSec * 2) + 1) - jitterSec)
            }
        }
        String jitterNote = randomUpTo ? " (random <= ${formatDurationSeconds(baseSec)})" : (jitterSec > 0 ? " (\u00b1${formatDurationSeconds(jitterSec)})" : "")
        String desc = "Delay ${formatDurationSeconds(totalSec)}${jitterNote}"
        if (!dryRun) {
            enqueuePendingWait([
                waitId     : "w_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                runId      : runId,
                nodeId     : wId,
                type       : "delay",
                createdAt  : nowMs,
                resumeEpoch: nowMs + (totalSec * 1000L),
                description: desc
            ])
            logFlow(doc, "actions", "Waiting: ${desc}")
            recordTrace("wait", "Started ${desc}")
        }
        return [immediatePass: false, suspended: true, summary: desc]
    }

    if (wType == "waitUntilTime") {
        String refType = (cfg.timeType ?: "clock").toString()
        String tVar = (cfg.timeVariable ?: "").toString().trim()
        boolean isVarTime = (refType == "variable" || tVar != "")
        String clockStr = isVarTime
            ? resolveHubVarClockHHmm(tVar, (cfg.time ?: "23:00").toString())
            : (cfg.time ?: "23:00").toString()
        String calcRef = isVarTime ? "clock" : refType
        int offsetMin = ((cfg.offsetMinutes ?: 0) as int)
        Long targetEpoch = computeNextOccurrenceEpoch(calcRef, clockStr, offsetMin)
        String labelPt = isVarTime ? "%${tVar}% (${clockStr})" : formatTimePointLabel(refType, clockStr, offsetMin)
        String desc = "Wait until ${labelPt} (${formatTs(targetEpoch)})"
        if (!dryRun) {
            enqueuePendingWait([
                waitId       : "w_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                runId        : runId,
                nodeId       : wId,
                type         : "waitUntilTime",
                timeVariable : (isVarTime ? tVar : null),
                offsetMinutes: offsetMin,
                createdAt    : nowMs,
                resumeEpoch  : targetEpoch,
                description  : desc
            ])
            logFlow(doc, "actions", "Waiting: ${desc}")
            recordTrace("wait", "Started ${desc}")
        }
        return [immediatePass: false, suspended: true, summary: desc]
    }

    if (wType == "waitForConditions") {
        int staysSec = resolveWaitStaysSeconds(cfg)
        int timeoutSec = Math.max(((cfg.timeoutSeconds ?: 0) as int), 0)
        Map eval = evaluateConditionGroupMap(cfg)
        boolean currentlyTrue = (eval.passed == true)

        if (currentlyTrue && staysSec <= 0) {
            String desc = "Wait conditions already TRUE (continued immediately)"
            if (!dryRun) {
                logFlow(doc, "actions", desc)
                recordTrace("wait", desc)
            }
            return [immediatePass: true, suspended: false, summary: desc]
        }

        Long holdDeadline = (currentlyTrue && staysSec > 0) ? (nowMs + (staysSec * 1000L)) : null
        Long timeoutEp = (timeoutSec > 0) ? (nowMs + (timeoutSec * 1000L)) : null
        String desc = staysSec > 0
            ? "Wait for conditions (${currentlyTrue ? 'currently TRUE, waiting ' + formatDurationSeconds(staysSec) : 'currently FALSE, then wait ' + formatDurationSeconds(staysSec)})"
            : "Wait for conditions (currently FALSE)"

        if (!dryRun) {
            enqueuePendingWait([
                waitId           : "w_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                runId            : runId,
                nodeId           : wId,
                type             : "waitForConditions",
                createdAt        : nowMs,
                holdDeadlineEpoch: holdDeadline,
                timeoutEpoch     : timeoutEp,
                staysSeconds     : staysSec,
                description      : desc
            ])
            logFlow(doc, "actions", "Waiting: ${desc}")
            recordTrace("wait", "Started ${desc}")
        }
        return [immediatePass: false, suspended: true, summary: desc]
    }

    if (wType == "waitForEvent") {
        int timeoutSec = Math.max(((cfg.timeoutSeconds ?: 0) as int), 0)
        Long timeoutEp = (timeoutSec > 0) ? (nowMs + (timeoutSec * 1000L)) : null
        String evType = (cfg.eventType ?: "switch").toString()
        String desc = "Wait for event (${evType}${timeoutSec > 0 ? ', timeout ' + formatDurationSeconds(timeoutSec) : ''})"
        if (!dryRun) {
            enqueuePendingWait([
                waitId      : "w_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                runId       : runId,
                nodeId      : wId,
                type        : "waitForEvent",
                createdAt   : nowMs,
                timeoutEpoch: timeoutEp,
                description : desc
            ])
            logFlow(doc, "actions", "Waiting: ${desc}")
            recordTrace("wait", "Started ${desc}")
        }
        return [immediatePass: false, suspended: true, summary: desc]
    }

    return [immediatePass: true, suspended: false, summary: "Unknown wait type '${wType}' skipped"]
}

Boolean matchesWaitForEvent(Map doc, Map cfg, def evt) {
    if (evt == null || cfg == null) return false
    String evType = (cfg.eventType ?: "switch").toString()
    String evtName = (evt?.name ?: "").toString()
    String evtVal = (evt?.value != null) ? evt.value.toString() : ""

    if (evType == "systemMode") {
        return evtName == "mode" && matchesSystemModeConfig(cfg)
    }
    if (evType == "hsmStatus") {
        return evtName == "hsmStatus" && matchesHsmStatusConfig(cfg, evtVal)
    }
    if (evType == "hsmAlert") {
        return evtName == "hsmAlert" && matchesHsmAlertConfig(cfg, evtVal)
    }
    if (evType == "variable") {
        String vn = (cfg.varName ?: "").toString().trim()
        String rawVar = evtName.startsWith("variable:") ? evtName.substring(9).trim() : evtName.trim()
        if (!vn || !rawVar.equalsIgnoreCase(vn)) return false
        String op = (cfg.operator ?: "eq").toString()
        if (op == "changes") return true
        return evaluateVariableComparison(doc, "global", vn, op, (cfg.compareSource ?: "constant").toString(), cfg, evtName, evtVal).passed == true
    }

    Long evtDevId = (evt?.deviceId != null) ? (evt.deviceId as Long) : null
    List<Long> devIds = extractDeviceIds(cfg)
    if (evtDevId == null || !devIds.contains(evtDevId)) return false

    if (evType == "button") {
        String targetBtnEvt = (cfg.event ?: "pushed").toString()
        if (evtName != targetBtnEvt) return false
        int expectedBtn = ((cfg.buttonNumber ?: 0) as int)
        int actualBtn = evtVal.isInteger() ? evtVal.toInteger() : 1
        return (expectedBtn <= 0 || expectedBtn == actualBtn)
    }
    if (BINARY_DEVICE_TYPES.contains(evType)) {
        String attr = attributeForType(evType, cfg)
        if (evtName != attr) return false
        String target = (cfg.event ?: cfg.state ?: "").toString()
        if (target == "any" || target == "changes") return true
        if (attr == "alarm" && target == "on") return evtVal in ["siren", "strobe", "both", "on"]
        return evtVal == target
    }
    if (NUMERIC_DEVICE_TYPES.contains(evType)) {
        String attr = attributeForType(evType, cfg)
        if (evtName != attr) return false
        String op = (cfg.operator ?: "lte").toString()
        if (op == "changes") return parseDoubleSafe(evtVal) != null
        Double numV = parseDoubleSafe(evtVal)
        Double thr = parseDoubleSafe(cfg.value)
        return (numV != null && thr != null) && compareNumeric(numV, op, thr)
    }
    if (evType == "customAttribute") {
        String attr = attributeForType("customAttribute", cfg)
        if (!attr || evtName != attr) return false
        String op = (cfg.operator ?: "eq").toString()
        return evaluateCustomAttrValue(evtVal, op, cfg.value)
    }
    return false
}

void enqueuePendingWait(Map waitEntry) {
    Map entry = new LinkedHashMap(waitEntry)
    if (state.lastTriggerContext instanceof Map) {
        entry.triggerContext = new LinkedHashMap((Map) state.lastTriggerContext)
    }
    List waits = new ArrayList(getPendingWaitsList())
    waits << entry
    state.pendingWaits = waits
}

List getPendingWaitsList() {
    return (state.pendingWaits instanceof List) ? (List) state.pendingWaits : []
}

void processPendingWaits(Map doc, long nowMs, def evt) {
    List currentWaits = getPendingWaitsList()
    if (currentWaits.isEmpty()) return

    List remaining = []
    List<Map> toResume = []
    List<Map> dueInlineActions = []

    currentWaits.each { item ->
        if (!(item instanceof Map)) return
        Map w = new LinkedHashMap((Map) item)
        String wType = (w.type ?: "").toString()
        String nodeId = (w.nodeId ?: "").toString()
        Map wNode = findNodeById(doc, nodeId)
        if (wNode == null && !(wType in ["actionAutoOff"])) return

        if (wType == "actionDelay" || wType == "actionAutoOff") {
            long targetEp = (w.resumeEpoch ?: 0L) as long
            if (targetEp <= nowMs) {
                dueInlineActions << w
            } else {
                remaining << w
            }
            return
        }

        if (wType == "delay" || wType == "waitUntilTime") {
            long targetEp = (w.resumeEpoch ?: 0L) as long
            if (targetEp <= nowMs) {
                toResume << [wait: w, port: "next", reason: "${wType} completed"]
            } else {
                remaining << w
            }
            return
        }

        if (wType == "waitForEvent") {
            Map cfg = (wNode.config instanceof Map) ? (Map) wNode.config : [:]
            if (evt != null && matchesWaitForEvent(doc, cfg, evt)) {
                String evTarget = (evt?.deviceId != null)
                    ? "${formatDeviceLogRef(null, evt.deviceId, (evt?.displayName ?: 'Device').toString())} ${evt?.name ?: 'event'}"
                    : "${evt?.displayName ?: evt?.name ?: 'event'}"
                String evDesc = "${evTarget}=${evt?.value ?: ''}"
                toResume << [wait: w, port: "next", reason: "Event matched (${evDesc})"]
                return
            }
            if (w.timeoutEpoch != null && (w.timeoutEpoch as long) <= nowMs) {
                List<String> timeoutTargets = findNextTargets(doc, nodeId, "timeout")
                String port = timeoutTargets ? "timeout" : "next"
                toResume << [wait: w, port: port, reason: "Wait for event timed out"]
                return
            }
            remaining << w
            return
        }

        if (wType == "waitForConditions") {
            Map cfg = (wNode.config instanceof Map) ? (Map) wNode.config : [:]
            int staysSec = (cfg.staysByMode instanceof Map || cfg.staysSeconds != null)
                ? resolveWaitStaysSeconds(cfg)
                : Math.max(((w.staysSeconds ?: 0) as int), 0)
            boolean condTrue = (evaluateConditionGroupMap(cfg, evt).passed == true)

            if (condTrue) {
                if (staysSec <= 0) {
                    toResume << [wait: w, port: "next", reason: "Wait conditions became TRUE"]
                    return
                }
                if (w.holdDeadlineEpoch == null) {
                    w.holdDeadlineEpoch = now() + (staysSec * 1000L)
                    w.staysSeconds = staysSec
                    w.description = "Waiting '${wNode.label ?: nodeId}' (${formatDurationSeconds(staysSec)})"
                    logFlow(doc, "actions", "Wait '${wNode.label ?: nodeId}' conditions TRUE — started ${formatDurationSeconds(staysSec)} stays timer")
                    parent?.notifyChildFlowActivity()
                } else if (w.staysSeconds != null && (w.staysSeconds as int) != staysSec) {
                    long maxDeadline = now() + (staysSec * 1000L)
                    if ((w.holdDeadlineEpoch as long) > maxDeadline) {
                        w.holdDeadlineEpoch = maxDeadline
                    }
                    w.staysSeconds = staysSec
                    w.description = "Waiting '${wNode.label ?: nodeId}' (${formatDurationSeconds(staysSec)})"
                }
                if ((w.holdDeadlineEpoch as long) <= nowMs) {
                    toResume << [wait: w, port: "next", reason: "Wait conditions stayed TRUE for ${formatDurationSeconds(staysSec)}"]
                    return
                }
            } else {
                if (w.holdDeadlineEpoch != null) {
                    w.holdDeadlineEpoch = null
                    w.description = "Wait for conditions (currently FALSE)"
                    logFlow(doc, "actions", "Wait '${wNode.label ?: nodeId}' hold timer reset (conditions became FALSE)")
                    parent?.notifyChildFlowActivity()
                }
            }

            if (w.timeoutEpoch != null && (w.timeoutEpoch as long) <= nowMs) {
                List<String> timeoutTargets = findNextTargets(doc, nodeId, "timeout")
                String port = timeoutTargets ? "timeout" : "next"
                toResume << [wait: w, port: port, reason: "Wait timed out"]
                return
            }

            remaining << w
        }
    }

    state.pendingWaits = remaining

    dueInlineActions.each { Map w ->
        if (w.triggerContext instanceof Map) {
            state.lastTriggerContext = new LinkedHashMap((Map) w.triggerContext)
        }
        String wType = (w.type ?: "").toString()
        String nodeId = (w.nodeId ?: "").toString()
        if (wType == "actionDelay") {
            Map wNode = findNodeById(doc, nodeId)
            if (wNode != null) {
                String spId = (w.specId ?: nodeId).toString()
                Map spec = expandActionSpecs(wNode).find { it.id == spId }
                if (spec != null) {
                    executeSingleActionSpec(doc, wNode, spec, false, true)
                }
            }
        } else if (wType == "actionAutoOff") {
            List rawIds = (w.deviceIds instanceof Collection) ? new ArrayList((Collection) w.deviceIds) : []
            List devs = rawIds.collect { resolveDevice(it) }.findAll { it != null }
            if (!devs.isEmpty()) {
                String devNames = devs.collect { formatDeviceLogRef(it) }.join(", ")
                devs.each { d -> safeDeviceCall(d, "autoOff") { d.off() } }
                String msg = "Auto-Off: ${devNames}"
                logFlow(doc, "actions", "Action: ${msg}")
                recordTrace("action", msg)
            }
        }
    }

    toResume.each { Map res ->
        Map w = (Map) res.wait
        if (w.triggerContext instanceof Map) {
            state.lastTriggerContext = new LinkedHashMap((Map) w.triggerContext)
        }
        String port = res.port as String
        String nodeId = w.nodeId.toString()
        logFlow(doc, "actions", "Resuming after wait '${nodeId}': ${res.reason}")
        recordTrace("waitResume", "Resumed '${nodeId}': ${res.reason}")
        List<String> nextIds = findNextTargets(doc, nodeId, port)
        nextIds.each { String nxId ->
            executeFromNode(doc, nxId, (w.runId ?: "resume_${now()}").toString(), false, [])
        }
    }
}

void processActiveRepeats(Map doc, long nowMs) {
    Map repeats = (state.activeRepeats instanceof Map) ? new LinkedHashMap((Map) state.activeRepeats) : [:]
    if (repeats.isEmpty()) return

    List<String> removeKeys = []
    List<Map> dueExecutions = []
    List<Map> postRepeatResumes = []
    repeats.each { String nodeId, def rObj ->
        if (!(rObj instanceof Map)) {
            removeKeys << nodeId
            return
        }
        Map rep = new LinkedHashMap((Map) rObj)
        Map node = findNodeById(doc, nodeId)
        if (node == null || node.disabled == true) {
            removeKeys << nodeId
            return
        }
        Map cfg = (node.config instanceof Map) ? (Map) node.config : [:]
        Map stopWhen = (cfg.stopWhen instanceof Map) ? (Map) cfg.stopWhen : [:]
        if (isConditionGroupNonEmpty(stopWhen) && evaluateConditionGroupMap(stopWhen).passed == true) {
            logFlow(doc, "actions", "Stopped repeat '${node.label ?: nodeId}' (stopWhen became TRUE)")
            recordTrace("repeat", "Stopped repeat '${node.label ?: nodeId}'")
            removeKeys << nodeId
            if (rep.resumeNextAfterRepeat == true) {
                postRepeatResumes << [nodeId: nodeId, rep: rep]
            }
            return
        }

        long nextTick = (rep.nextTickEpoch ?: 0L) as long
        if (nextTick <= nowMs) {
            int count = ((rep.iterations ?: 0) as int) + 1
            int maxIter = ((cfg.maxIterations ?: 0) as int)
            dueExecutions << [nodeId: nodeId, node: node, cfg: cfg, rep: rep, count: count]
            if (maxIter > 0 && count >= maxIter) {
                removeKeys << nodeId
                if (rep.resumeNextAfterRepeat == true) {
                    postRepeatResumes << [nodeId: nodeId, rep: rep]
                }
            } else {
                int baseIntSec = Math.max(resolveDurationSeconds(cfg, doc), 1)
                int jitterSec = Math.max(((cfg.randomJitterSeconds ?: 0) as int), 0)
                int intervalSec = (jitterSec > 0)
                    ? Math.max(1, baseIntSec + new Random().nextInt((jitterSec * 2) + 1) - jitterSec)
                    : baseIntSec
                rep.iterations = count
                rep.nextTickEpoch = nowMs + (intervalSec * 1000L)
                repeats[nodeId] = rep
            }
        }
    }
    removeKeys.each { String k -> repeats.remove(k) }
    // Persist updated repeat state BEFORE running loop bodies so nested setVariable -> processActiveRepeats never recurses
    state.activeRepeats = repeats

    dueExecutions.each { Map de ->
        String nodeId = de.nodeId as String
        Map cfg = (Map) de.cfg
        Map rep = (Map) de.rep
        int count = de.count as int
        if (rep.triggerContext instanceof Map) {
            state.lastTriggerContext = new LinkedHashMap((Map) rep.triggerContext)
        }
        List<String> loopTargets = findNextTargets(doc, nodeId, "loop")
        if (!loopTargets.isEmpty()) {
            loopTargets.each { String lId ->
                executeFromNode(doc, lId, "${rep.runId ?: 'rep'}_${count}", false, [])
            }
        } else if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
            ((List) cfg.actions).eachWithIndex { def actObj, int aIdx ->
                if (actObj instanceof Map && actObj.type) {
                    executeActionNode(doc, [id: "${nodeId}_inner_${aIdx}", kind: "action", type: actObj.type, config: actObj.config ?: [:]], false)
                }
            }
        } else {
            Map innerAction = (cfg.action instanceof Map) ? (Map) cfg.action : null
            if (innerAction != null) {
                executeActionNode(doc, [id: "${nodeId}_inner", kind: "action", type: innerAction.type, config: innerAction.config ?: [:]], false)
            }
        }
    }

    postRepeatResumes.each { Map pr ->
        String nodeId = pr.nodeId as String
        Map rep = (Map) pr.rep
        if (rep.triggerContext instanceof Map) {
            state.lastTriggerContext = new LinkedHashMap((Map) rep.triggerContext)
        }
        List<String> nxIds = findNextTargets(doc, nodeId, "next")
        nxIds.each { String nxId ->
            executeFromNode(doc, nxId, "${rep.runId ?: 'repDone'}_next", false, [])
        }
    }
}

Boolean isConditionGroupNonEmpty(Map grp) {
    if (grp == null) return false
    List conds = (grp.conditions instanceof List) ? (List) grp.conditions : []
    List grps = (grp.groups instanceof List) ? (List) grp.groups : []
    return !conds.isEmpty() || !grps.isEmpty()
}

Map evaluateDecisionNode(Map node, Boolean quietEval = false) {
    Map cfg = (node.config instanceof Map) ? (Map) node.config : [:]
    List branches = (cfg.branches instanceof List) ? (List) cfg.branches : []
    List<Map> evalBranches = []
    String selectedPort = null

    branches.eachWithIndex { def bObj, int idx ->
        if (!(bObj instanceof Map)) return
        Map b = (Map) bObj
        String port = (b.port ?: "b${idx}").toString()
        String op = (b.operator ?: "all").toString()
        Map res = evaluateConditionGroupMap(b, null, quietEval, 0)
        boolean passed = (res.passed == true)
        evalBranches << [
            port      : port,
            label     : (b.label ?: (idx == 0 ? "IF" : "ELSE-IF #${idx}")),
            operator  : op,
            passed    : passed,
            conditions: res.details
        ]
        if (selectedPort == null && passed) {
            selectedPort = port
        }
    }

    if (selectedPort == null) {
        Map d = (simSandboxCtx?.doc instanceof Map) ? (Map) simSandboxCtx.doc : getFlowDocument()
        boolean hasElseWire = !findNextTargets(d, (node?.id ?: "").toString(), "else").isEmpty()
        if (hasElseWire || cfg.hasElse == true) {
            selectedPort = "else"
        }
    }
    return [selectedPort: selectedPort, branches: evalBranches]
}

Map evaluateConditionGroupMap(Map grp, def currentEvt = null, Boolean quietEval = false, int depth = 0) {
    String operator = (grp?.operator ?: "all").toString()
    List conditions = (grp?.conditions instanceof List) ? (List) grp.conditions : []
    List subGroups = (grp?.groups instanceof List) ? (List) grp.groups : []
    if ((conditions.isEmpty() && subGroups.isEmpty()) || depth > 5) {
        boolean emptyPass = (operator != "any")
        if (grp?.negate == true) emptyPass = !emptyPass
        return [passed: emptyPass, operator: operator, details: []]
    }
    List<Map> details = []
    boolean debugOn = (!quietEval && parent?.isDebugEnabled() == true)
    conditions.each { c ->
        if (c instanceof Map) {
            Map cMap = (Map) c
            Map cRes = new LinkedHashMap(evaluateSingleCondition(cMap, currentEvt))
            boolean negCond = (cMap.negate == true || (cMap.config instanceof Map && cMap.config.negate == true && cMap.type != "systemMode"))
            if (negCond) {
                cRes.passed = !(cRes.passed == true)
                cRes.summary = "NOT (${cRes.summary})"
            }
            if (debugOn) {
                logDebug("Condition [${cRes.id}] (${cRes.type}) -> ${cRes.passed ? 'TRUE' : 'FALSE'} (${cRes.summary})")
            }
            details << cRes
        }
    }
    subGroups.eachWithIndex { def sg, int sgIdx ->
        if (sg instanceof Map) {
            Map sgRes = evaluateConditionGroupMap((Map) sg, currentEvt, quietEval, depth + 1)
            details << [id: "group_${depth}_${sgIdx}", type: "group", passed: (sgRes.passed == true), summary: "Group (${sgRes.operator})", details: (sgRes.details ?: [])]
        }
    }
    boolean passed = (operator == "any")
        ? details.any { it.passed == true }
        : details.every { it.passed == true }
    if (grp?.negate == true) {
        passed = !passed
    }
    return [passed: passed, operator: operator, details: details]
}

Map evaluateSingleCondition(Map cond, def currentEvt = null) {
    String cId = (cond.id ?: "cond").toString()
    String cType = (cond.type ?: "").toString()
    Map cfg = (cond.config instanceof Map) ? (Map) cond.config : cond
    Long evtDevId = (currentEvt?.deviceId != null) ? (currentEvt.deviceId as Long) : null
    String evtName = (currentEvt?.name ?: "").toString()
    String evtVal = (currentEvt?.value != null) ? currentEvt.value.toString() : null

    if (BINARY_DEVICE_TYPES.contains(cType)) {
        String attr = attributeForType(cType, cfg)
        String target = (cfg.state ?: cfg.value ?: "").toString()
        List<Long> devIds = extractDeviceIds(cfg)
        String devListRef = devIds.collect { Long dId -> formatDeviceLogRef(resolveDevice(dId), dId) }.join(", ")
        boolean hasLockCodeFilter = (cType == "lock") && (cfg.anyLockCode == true || (cfg.lockCodes instanceof Collection && !((Collection) cfg.lockCodes).isEmpty()))
        if (hasLockCodeFilter) {
            boolean okLc = (currentEvt != null && evtDevId != null && devIds.contains(evtDevId) && evtName == "lock" && evtVal == "unlocked" && checkLockCodeEvent(cfg, currentEvt).matched == true)
            return [id: cId, type: cType, passed: okLc, summary: "lock code match [${devListRef}]"]
        }
        if (target == "any" || target == "changes") {
            boolean okAny = (currentEvt != null && evtDevId != null && devIds.contains(evtDevId) && evtName == attr)
            return [id: cId, type: cType, passed: okAny, summary: "${cType} changes [${devListRef}]"]
        }
        String matchMode = (cfg.matchMode ?: ((cType in ["presence", "lock"] && target in ["present", "locked"]) ? "all" : "any")).toString()
        Long overrideId = (evtName == attr) ? evtDevId : null
        boolean ok = checkBinaryDevicesState(devIds, attr, target, matchMode, overrideId, evtVal)
        return [id: cId, type: cType, passed: ok, summary: "${cType} ${matchMode} [${devListRef}] == ${target}"]
    }

    if (NUMERIC_DEVICE_TYPES.contains(cType)) {
        String attr = attributeForType(cType, cfg)
        String op = (cfg.operator ?: "lte").toString()
        List<Long> devIds = extractDeviceIds(cfg)
        if (op == "changes") {
            boolean okChg = (currentEvt != null && evtDevId != null && devIds.contains(evtDevId) && evtName == attr)
            String devListRef = devIds.collect { Long dId -> formatDeviceLogRef(resolveDevice(dId), dId) }.join(", ")
            return [id: cId, type: cType, passed: okChg, summary: "${attr} changes [${devListRef}]"]
        }
        Double threshold = parseDoubleSafe(cfg.value)
        String matchMode = (cfg.matchMode ?: "any").toString()
        if (threshold == null || devIds.isEmpty()) {
            return [id: cId, type: cType, passed: false, summary: "Invalid numeric condition"]
        }
        List<String> readings = []
        Closure<Boolean> checkOne = { Long dId ->
            def dev = resolveDevice(dId)
            Double val = null
            if (evtDevId != null && dId == evtDevId && evtName == attr && evtVal != null) {
                val = parseDoubleSafe(evtVal)
            } else {
                val = parseDoubleSafe(readEffectiveDeviceAttr(dev, attr))
            }
            readings << "${formatDeviceLogRef(dev, dId)}:${val}"
            return (val != null) && compareNumeric(val, op, threshold)
        }
        boolean ok = (matchMode == "all") ? devIds.every(checkOne) : devIds.any(checkOne)
        return [id: cId, type: cType, passed: ok, summary: "${attr} (${readings.join(', ')}) ${formatOp(op)} ${threshold}"]
    }

    if (cType == "button") {
        List<Long> devIds = extractDeviceIds(cfg)
        String devListRef = devIds.collect { Long dId -> formatDeviceLogRef(resolveDevice(dId), dId) }.join(", ")
        String targetBtnEvt = (cfg.event ?: "pushed").toString()
        int expectedBtn = ((cfg.buttonNumber ?: 0) as int)
        int actualBtn = (evtVal != null && evtVal.isInteger()) ? evtVal.toInteger() : 1
        boolean ok = (currentEvt != null && evtDevId != null && devIds.contains(evtDevId) && evtName == targetBtnEvt && (expectedBtn <= 0 || expectedBtn == actualBtn))
        return [id: cId, type: cType, passed: ok, summary: "Button ${expectedBtn > 0 ? '#' + expectedBtn : 'any'} ${targetBtnEvt} [${devListRef}]"]
    }

    if (cType == "deviceActivity") {
        List<Long> devIds = extractDeviceIds(cfg)
        if (devIds.isEmpty()) return [id: cId, type: cType, passed: false, summary: "No devices selected"]
        String devListRef = devIds.collect { Long dId -> formatDeviceLogRef(resolveDevice(dId), dId) }.join(", ")
        String op = (cfg.operator ?: "inactiveFor").toString()
        String matchMode = (cfg.matchMode ?: "any").toString()
        long thrMs = Math.max((((cfg.hours ?: 0) as long) * 3600L) + (((cfg.minutes ?: 0) as long) * 60L), 60L) * 1000L
        long nowMs = simNowMs()
        Closure<Boolean> checkAct = { Long dId ->
            def dev = resolveDevice(dId)
            if (dev == null) return false
            Date la = null
            try { la = dev.getLastActivity() } catch (Exception ignored) {}
            if (op == "activeWithin") {
                return (la != null) && ((nowMs - la.time) <= thrMs)
            }
            return (la == null) || ((nowMs - la.time) >= thrMs)
        }
        boolean ok = (matchMode == "all") ? devIds.every(checkAct) : devIds.any(checkAct)
        return [id: cId, type: cType, passed: ok, summary: "Device activity (${op}) [${devListRef}]"]
    }

    if (cType == "timeBetween") {
        boolean ok = evaluateTimeBetweenCondition(cfg)
        String sLbl = formatTimePointLabel((cfg.startType ?: "clock").toString(), (cfg.startTime ?: "00:00").toString(), ((cfg.startOffsetMinutes ?: 0) as int))
        String eLbl = formatTimePointLabel((cfg.endType ?: "clock").toString(), (cfg.endTime ?: "00:00").toString(), ((cfg.endOffsetMinutes ?: 0) as int))
        return [id: cId, type: cType, passed: ok, summary: "Time between ${sLbl} and ${eLbl}"]
    }

    if (cType == "daysOfWeek") {
        TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
        Calendar cal = Calendar.getInstance(tz)
        cal.setTimeInMillis(simNowMs())
        int javaDow = cal.get(Calendar.DAY_OF_WEEK)
        int isoDow = (javaDow == Calendar.SUNDAY) ? 7 : (javaDow - 1)
        List rawDays = (cfg.days instanceof List) ? (List) cfg.days : []
        boolean ok = rawDays.any { d -> d != null && d.toString().isInteger() && d.toString().toInteger() == isoDow }
        return [id: cId, type: cType, passed: ok, summary: "Day of week (${isoDow}) in ${rawDays}"]
    }

    if (cType == "systemMode") {
        boolean ok = matchesSystemModeConfig(cfg)
        return [id: cId, type: cType, passed: ok, summary: "Mode (${simLocationMode()}) matches"]
    }

    if (cType == "hsmStatus") {
        String curHsm = (evtName == "hsmStatus" && evtVal != null) ? evtVal : simHsmStatus()
        boolean ok = matchesHsmStatusConfig(cfg, curHsm)
        return [id: cId, type: cType, passed: ok, summary: "HSM Status (${curHsm}) matches"]
    }

    if (cType == "hsmAlert") {
        boolean ok = (evtName == "hsmAlert" && evtVal != null) && matchesHsmAlertConfig(cfg, evtVal)
        return [id: cId, type: cType, passed: ok, summary: "HSM Alert (${evtVal ?: 'none'}) matches"]
    }

    if (cType == "customAttribute") {
        String attr = attributeForType("customAttribute", cfg)
        String op = (cfg.operator ?: "eq").toString()
        List<Long> devIds = extractDeviceIds(cfg)
        if (!attr || devIds.isEmpty()) {
            return [id: cId, type: cType, passed: false, summary: "Invalid customAttribute condition"]
        }
        if (op == "changes") {
            boolean okChg = (currentEvt != null && evtDevId != null && devIds.contains(evtDevId) && evtName == attr)
            String devListRef = devIds.collect { Long dId -> formatDeviceLogRef(resolveDevice(dId), dId) }.join(", ")
            return [id: cId, type: cType, passed: okChg, summary: "${attr} changes [${devListRef}]"]
        }
        String matchMode = (cfg.matchMode ?: "any").toString()
        List<String> readings = []
        Closure<Boolean> checkOne = { Long dId ->
            def dev = resolveDevice(dId)
            Object val = (evtDevId != null && dId == evtDevId && evtName == attr && evtVal != null)
                ? evtVal
                : readEffectiveDeviceAttr(dev, attr)
            readings << "${formatDeviceLogRef(dev, dId)}:${val}"
            return evaluateCustomAttrValue(val, op, cfg.value)
        }
        boolean ok = (matchMode == "all") ? devIds.every(checkOne) : devIds.any(checkOne)
        return [id: cId, type: cType, passed: ok, summary: "${attr} (${readings.join(', ')}) ${formatOp(op)} ${cfg.value ?: ''}"]
    }

    if (cType == "variable") {
        Map d = (simSandboxCtx?.doc instanceof Map) ? (Map) simSandboxCtx.doc : getFlowDocument()
        String scope = ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
        String varNm = (cfg.varName ?: "").toString().trim()
        String op = (cfg.operator ?: "eq").toString()
        String cmpSrc = (cfg.compareSource ?: "constant").toString()
        Map vEval = evaluateVariableComparison(d, scope, varNm, op, cmpSrc, cfg, evtName, evtVal)
        return [id: cId, type: cType, passed: (vEval.passed == true), summary: (vEval.summary ?: "Variable ${varNm}")]
    }

    return [id: cId, type: cType, passed: false, summary: "Unsupported condition '${cType}'"]
}

Boolean evaluateTimeBetweenCondition(Map cfg) {
    long nowMs = simNowMs()
    Date nowDate = new Date(nowMs)
    String sType = (cfg.startType ?: "clock").toString()
    String sTime = (cfg.startTime ?: "00:00").toString()
    int sOff = ((cfg.startOffsetMinutes ?: 0) as int)

    String eType = (cfg.endType ?: "clock").toString()
    String eTime = (cfg.endTime ?: "00:00").toString()
    int eOff = ((cfg.endOffsetMinutes ?: 0) as int)

    String effectiveEndTime = (eType == "clock" && (eTime == "00:00" || eTime == "0000")) ? "24:00" : eTime

    Long startToday = computeTodayPointEpoch(sType, sTime, sOff, nowDate)
    Long endToday = computeTodayPointEpoch(eType, effectiveEndTime, eOff, nowDate)
    if (startToday == null || endToday == null) return false

    if (startToday < endToday) {
        return (nowMs >= startToday && nowMs < endToday)
    }
    if (startToday == endToday) {
        return false
    }

    String crossPref = (cfg.crossesMidnight ?: "auto").toString()
    if (crossPref == "false") {
        return false
    }
    if (crossPref == "auto" && (sType == "sunset" || sType == "sunrise") && eType == "clock" && effectiveEndTime != "24:00") {
        Map endHm = parseHourMinute(eTime)
        if ((endHm.hour as int) >= 12) {
            return false
        }
    }

    return (nowMs >= startToday || nowMs < endToday)
}

Boolean matchesSystemModeConfig(Map cfg, String prevMode = null) {
    String curModeName = simLocationMode()
    Long curModeId = simLocationModeId(curModeName)
    if (prevMode != null) {
        boolean hasFromIds = (cfg.fromModeIds instanceof List && !((List) cfg.fromModeIds).isEmpty())
        boolean hasFromNames = (cfg.fromModes instanceof List && !((List) cfg.fromModes).isEmpty())
        if (hasFromIds || hasFromNames) {
            def prevObj = (location?.modes ?: []).find { it.name?.toString()?.equalsIgnoreCase(prevMode) }
            Long prevId = prevObj?.id as Long
            boolean fromMatched = false
            if (hasFromIds && prevId != null && ((List) cfg.fromModeIds).any { it != null && it.toString().isLong() && it.toString().toLong() == prevId }) fromMatched = true
            if (hasFromNames && ((List) cfg.fromModes).any { it != null && it.toString().equalsIgnoreCase(prevMode) }) fromMatched = true
            if (!fromMatched) return false
        }
    }
    boolean matched = false
    if (cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty()) {
        if (((List) cfg.modeIds).any { it != null && it.toString().isLong() && it.toString().toLong() == curModeId }) matched = true
    }
    if (!matched && cfg.modes instanceof List && !((List) cfg.modes).isEmpty()) {
        if (((List) cfg.modes).any { it != null && it.toString().equalsIgnoreCase(curModeName) }) matched = true
    }
    return (cfg.negate == true) ? !matched : matched
}

Boolean matchesHsmStatusConfig(Map cfg, String curStatus = null) {
    String actual = (curStatus ?: simHsmStatus()).toString().trim()
    List rawList = (cfg.statuses instanceof Collection) ? new ArrayList((Collection) cfg.statuses) : (cfg.status != null ? [cfg.status] : [])
    if (rawList.isEmpty()) return false
    return rawList.any { def item ->
        String want = (item ?: "").toString().trim()
        want.equalsIgnoreCase("any") || want.equalsIgnoreCase(actual) || (want.equalsIgnoreCase("disarmed") && actual.equalsIgnoreCase("allDisarmed"))
    }
}

Boolean matchesHsmAlertConfig(Map cfg, String alertVal) {
    String actual = (alertVal ?: "").toString().trim()
    if (!actual) return false
    List rawList = (cfg.alerts instanceof Collection) ? new ArrayList((Collection) cfg.alerts) : (cfg.alert != null ? [cfg.alert] : [])
    if (rawList.isEmpty()) return true
    return rawList.any { def item ->
        String want = (item ?: "").toString().trim()
        want.equalsIgnoreCase("any") || want.equalsIgnoreCase(actual) || (want.equalsIgnoreCase("intrusion") && actual.toLowerCase().startsWith("intrusion"))
    }
}

Map checkLockCodeEvent(Map cfg, def evt) {
    if (evt == null) return [matched: false]
    String rawData = (evt?.data ?: "").toString().trim()
    if (!rawData || rawData == "{}" || rawData == "null") return [matched: false]
    Map parsed = null
    try {
        Object o = new JsonSlurper().parseText(rawData)
        if (o instanceof Map) parsed = (Map) o
    } catch (Exception ignored) {}
    if (parsed == null || parsed.isEmpty()) return [matched: false]

    List<String> slots = []
    List<String> names = []
    parsed.each { def k, def v ->
        if (k != null) slots << k.toString().trim()
        if (v instanceof Map && v.name != null) names << v.name.toString().trim()
    }
    String firstLabel = !names.isEmpty() ? names[0] : (!slots.isEmpty() ? "Slot #${slots[0]}" : "Code")
    if (cfg.anyLockCode == true) {
        return [matched: true, codeLabel: firstLabel]
    }
    List wanted = (cfg.lockCodes instanceof Collection) ? new ArrayList((Collection) cfg.lockCodes) : []
    if (wanted.isEmpty()) return [matched: true, codeLabel: firstLabel]
    boolean hit = wanted.any { def w ->
        String ws = (w ?: "").toString().trim()
        ws.equalsIgnoreCase("any") || slots.any { it.equalsIgnoreCase(ws) } || names.any { it.equalsIgnoreCase(ws) }
    }
    return [matched: hit, codeLabel: firstLabel]
}