library(
    name: "HubFlowBuilderImporterExtendedA",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Rule Importers for Auto Lock, Device Activity Check, Event Engine, HSM Custom Monitoring Rules, and Mirror / Switch Bindings."
)

// ============================================================================
// 1. AUTO LOCK IMPORTER (Community — Auto Lock / Auto Lock Door / Reliable Locks)
// ============================================================================

Map translateAutoLockStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Auto Lock #${sourceAppId}")

    List<Long> lockDevs = devIdsMap["lock1"] ?: devIdsMap["locks"] ?: devIdsMap["lock"] ?: devIdsMap["lockDevices"] ?: devIdsMap["theLock"] ?: []
    if (lockDevs.isEmpty()) {
        devIdsMap.each { String k, List<Long> ids ->
            if (lockDevs.isEmpty() && k.toLowerCase().contains("lock") && !k.toLowerCase().contains("switch")) lockDevs = ids
        }
    }
    if (lockDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Auto Lock '${cleanName}' (#${sourceAppId}) has no lock device selected."]
    }

    List<Long> contactDevs = devIdsMap["contact"] ?: devIdsMap["contact1"] ?: devIdsMap["contactSensor"] ?: devIdsMap["openSensor"] ?: devIdsMap["doorSensor"] ?: []
    List<Long> notifyDevs = devIdsMap["notificationDevice"] ?: devIdsMap["notifyDevices"] ?: devIdsMap["sendPushMessage"] ?: devIdsMap["noteDev"] ?: []
    List<Long> speakDevs = devIdsMap["speechDevice"] ?: devIdsMap["speakDevices"] ?: devIdsMap["speaker"] ?: []
    List<Long> unlockPresence = devIdsMap["presence1"] ?: devIdsMap["unlockPresence"] ?: []
    List<Long> lockSwitches = devIdsMap["lockSwitch"] ?: devIdsMap["triggerSwitch"] ?: []

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String unitLow = (valMap.timeUnit ?: valMap.delayUnit ?: "minutes").toString().toLowerCase()
    int rawDur = brParseInt(valMap.minutesLater ?: valMap.duration ?: valMap.lockDelay ?: valMap.secondsLater ?: valMap.delay, 5)
    int relockSec = unitLow.contains("sec") ? Math.max(rawDur, 1) : Math.max(rawDur * 60, 0)
    int maxRetries = brParseInt(valMap.retries ?: valMap.maxRetries ?: valMap.retryCount, 0)
    int retrySec = Math.max(brParseInt(valMap.retryDelay ?: valMap.retrySeconds, 15), 5)

    // Build primary lock execution subgraph (with optional contact-closed guard and retry loop)
    String lockEntryId = null
    String curTailId = null
    String curTailPort = "next"

    Closure wireStep = { Map stp ->
        if (!stp.id) stp.id = nextId(stp.kind == "wait" ? "wait" : (stp.kind == "decision" ? "dec" : "act"))
        nodes << stp
        if (lockEntryId == null) {
            lockEntryId = stp.id as String
        } else if (curTailId != null) {
            edges << [from: curTailId, to: (stp.id as String), port: curTailPort]
        }
        curTailId = stp.id as String
        curTailPort = "next"
    }

    if (!contactDevs.isEmpty()) {
        // Trigger on door contact closed (stays closed for relockSec) AND on lock unlocked while contact is already closed
        String tContactId = nextId("trig")
        nodes << [
            id    : tContactId,
            kind  : "trigger",
            type  : "contact",
            label : "Door Closed: ${brSummarizeDevs(contactDevs, devLabels)}",
            config: [deviceIds: contactDevs, event: "closed", matchMode: "all", staysSeconds: relockSec]
        ]

        String tUnlockId = nextId("trig")
        nodes << [
            id    : tUnlockId,
            kind  : "trigger",
            type  : "lock",
            label : "Unlocked: ${brSummarizeDevs(lockDevs, devLabels)}",
            config: [deviceIds: lockDevs, event: "unlocked", matchMode: "any", staysSeconds: 0]
        ]
        String wClosedId = nextId("wait")
        nodes << [
            id    : wClosedId,
            kind  : "wait",
            type  : "waitForConditions",
            label : "Wait Door Closed (${formatDurationCompact(relockSec)})",
            config: [
                operator      : "all",
                staysSeconds  : relockSec,
                timeoutSeconds: 0,
                conditions    : [[id: nextId("c"), type: "contact", config: [deviceIds: contactDevs, state: "closed", matchMode: "all"]]]
            ]
        ]
        edges << [from: tUnlockId, to: wClosedId, port: "next"]

        String mrgId = nextId("mrg")
        nodes << [id: mrgId, kind: "merge", type: "merge", label: "Ready to Lock", config: [:]]
        edges << [from: tContactId, to: mrgId, port: "next"]
        edges << [from: wClosedId, to: mrgId, port: "next"]
        lockEntryId = mrgId
        curTailId = mrgId
        curTailPort = "next"
    } else {
        String tUnlockId = nextId("trig")
        nodes << [
            id    : tUnlockId,
            kind  : "trigger",
            type  : "lock",
            label : "Unlocked: ${brSummarizeDevs(lockDevs, devLabels)}",
            config: [deviceIds: lockDevs, event: "unlocked", matchMode: "any", staysSeconds: relockSec]
        ]
        lockEntryId = tUnlockId
        curTailId = tUnlockId
        curTailPort = "next"
    }

    if (!lockSwitches.isEmpty()) {
        String tSwId = nextId("trig")
        nodes << [id: tSwId, kind: "trigger", type: "switch", label: "Lock Switch On", config: [deviceIds: lockSwitches, event: "on", matchMode: "any", staysSeconds: 0]]
        edges << [from: tSwId, to: lockEntryId, port: "next"]
    }

    if (maxRetries > 0) {
        String repId = nextId("act")
        Map repNode = [
            id    : repId,
            kind  : "action",
            type  : "repeatAction",
            label : "Lock with Retry (x${maxRetries + 1})",
            config: [
                useLoopPort  : false,
                hours        : 0,
                minutes      : (int) (retrySec / 60),
                seconds      : (retrySec % 60),
                maxIterations: maxRetries + 1,
                action       : [type: "lock", config: [deviceIds: lockDevs]],
                stopWhen     : [
                    operator  : "all",
                    conditions: [[id: nextId("c"), type: "lock", config: [deviceIds: lockDevs, state: "locked", matchMode: "all"]]]
                ]
            ]
        ]
        wireStep(repNode)
    } else {
        wireStep([kind: "action", type: "lock", label: "Lock: ${brSummarizeDevs(lockDevs, devLabels)}", config: [deviceIds: lockDevs]])
    }

    if (!notifyDevs.isEmpty() || !speakDevs.isEmpty()) {
        String msg = (valMap.lockMessage ?: valMap.notifyMsg ?: "${cleanName}: Locked ${brSummarizeDevs(lockDevs, devLabels)} at %time%.").toString()
        Boolean onlyOnFail = brParseBool(valMap.notifyOnFailureOnly ?: valMap.jamNotifyOnly, false)
        if (onlyOnFail) {
            String failDecId = nextId("dec")
            nodes << [
                id    : failDecId,
                kind  : "decision",
                type  : "ifElse",
                label : "Still Unlocked?",
                config: [
                    hasElse : false,
                    branches: [[
                        port      : "b0",
                        label     : "Failed to Lock",
                        operator  : "all",
                        conditions: [[id: nextId("c"), type: "lock", config: [deviceIds: lockDevs, state: "unlocked", matchMode: "any"]]]
                    ]]
                ]
            ]
            edges << [from: curTailId, to: failDecId, port: curTailPort]
            curTailId = failDecId
            curTailPort = "b0"
            msg = (valMap.failMessage ?: "${cleanName}: Warning — ${brSummarizeDevs(lockDevs, devLabels)} failed to lock!").toString()
        }
        if (!notifyDevs.isEmpty()) {
            wireStep([kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(notifyDevs, devLabels)}", config: [deviceIds: notifyDevs, message: msg]])
        }
        if (!speakDevs.isEmpty()) {
            wireStep([kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(speakDevs, devLabels)}", config: [deviceIds: speakDevs, message: msg]])
        }
    }

    if (!unlockPresence.isEmpty()) {
        String tpId = nextId("trig")
        String uaId = nextId("act")
        nodes << [id: tpId, kind: "trigger", type: "presence", label: "Arrived: ${brSummarizeDevs(unlockPresence, devLabels)}", config: [deviceIds: unlockPresence, event: "present", matchMode: "any", staysSeconds: 0]]
        nodes << [id: uaId, kind: "action", type: "unlock", label: "Unlock on Arrival", config: [deviceIds: lockDevs]]
        edges << [from: tpId, to: uaId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Auto Lock",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: true, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 2. DEVICE ACTIVITY CHECK IMPORTER (Community — RMoRobert)
// ============================================================================

Map translateDeviceActivityCheckStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appName ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Device Activity Check #${sourceAppId}")

    List<Map> groupConds = []
    Set<Long> allMonitoredDevs = new LinkedHashSet<Long>()
    Set<Long> batteryDevs = new LinkedHashSet<Long>()
    int batteryThreshold = brParseInt(valMap.batteryThreshold ?: valMap.lowBatteryLevel ?: valMap.battLevel, 25)

    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Collect DAC numbered groups (devices1..devices20 / group1.devices) + top-level devices
    for (int g = 1; g <= 20; g++) {
        List<Long> gDevs = devIdsMap["devices${g}"] ?: devIdsMap["group${g}.devices"] ?: devIdsMap["devs${g}"] ?: []
        if (gDevs.isEmpty()) continue
        String methodLow = (valMap["inactivityMethod${g}"] ?: valMap["method${g}"] ?: "activity").toString().toLowerCase()
        if (methodLow.contains("battery")) {
            batteryDevs.addAll(gDevs)
            allMonitoredDevs.addAll(gDevs)
        } else {
            int dDays = brParseInt(valMap["days${g}"] ?: valMap["inactivityDays${g}"], 0)
            int dHrs = brParseInt(valMap["hours${g}"] ?: valMap["inactivityHours${g}"], (dDays == 0 ? 24 : 0))
            int dMin = brParseInt(valMap["minutes${g}"] ?: valMap["inactivityMinutes${g}"], 0)
            int totHrs = (dDays * 24) + dHrs
            if (totHrs == 0 && dMin == 0) totHrs = 24
            groupConds << [id: nextId("c"), type: "deviceActivity", config: [deviceIds: gDevs, operator: "inactiveFor", hours: totHrs, minutes: dMin, matchMode: "any"]]
            allMonitoredDevs.addAll(gDevs)
            if (brParseBool(valMap["checkBattery${g}"], false)) batteryDevs.addAll(gDevs)
        }
    }

    if (allMonitoredDevs.isEmpty()) {
        List<Long> rootDevs = devIdsMap["devices"] ?: devIdsMap["monitoredDevices"] ?: devIdsMap["sensorDevices"] ?: []
        if (rootDevs.isEmpty()) {
            devIdsMap.each { String k, List<Long> ids ->
                String kl = k.toLowerCase()
                if (!kl.contains("notif") && !kl.contains("speak") && !kl.contains("switch") && !kl.contains("button")) rootDevs.addAll(ids)
            }
            rootDevs = rootDevs.unique()
        }
        if (!rootDevs.isEmpty()) {
            int rDays = brParseInt(valMap.inactivityDays ?: valMap.days, 0)
            int rHrs = brParseInt(valMap.inactivityHours ?: valMap.hours, (rDays == 0 ? 24 : 0))
            int rMin = brParseInt(valMap.inactivityMinutes ?: valMap.minutes, 0)
            if ((rDays * 24 + rHrs) == 0 && rMin == 0) rHrs = 24
            groupConds << [id: nextId("c"), type: "deviceActivity", config: [deviceIds: rootDevs, operator: "inactiveFor", hours: (rDays * 24) + rHrs, minutes: rMin, matchMode: "any"]]
            allMonitoredDevs.addAll(rootDevs)
        }
    }
    if (devIdsMap["batteryDevices"] && !devIdsMap["batteryDevices"].isEmpty()) {
        batteryDevs.addAll(devIdsMap["batteryDevices"])
        allMonitoredDevs.addAll(devIdsMap["batteryDevices"])
    }
    if (!batteryDevs.isEmpty()) {
        groupConds << [id: nextId("c"), type: "battery", config: [deviceIds: new ArrayList<Long>(batteryDevs), operator: "lte", value: batteryThreshold, matchMode: "any"]]
    }

    if (allMonitoredDevs.isEmpty() || groupConds.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Device Activity Check '${cleanName}' (#${sourceAppId}) has no monitored devices configured."]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    List<String> trigIds = []

    // Triggers: Daily time / DateTime variable, Periodic interval, Switch, Button, Mode
    String varTm = (valMap.varTime ?: valMap.timeVariable ?: "").toString().trim()
    String rawDaily = (valMap.dailyCheckTime ?: valMap.checkTime ?: valMap.atTime ?: "").toString().trim()
    if (varTm) {
        String fbHm = brResolveHubVarTimeHHmm(varTm, "09:00")
        boolean hvOk = false
        try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(varTm) } catch (Exception ignored) {}
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "timeOfDay", label: (hvOk ? "At %${varTm}%" : "At ${fbHm}"), config: (hvOk ? [timeSource: "variable", timeVariable: varTm, time: fbHm] : [time: fbHm])]
        trigIds << tid
    } else if (rawDaily || trigIds.isEmpty()) {
        int everyHrs = brParseInt(valMap.everyHours ?: valMap.intervalHours, 0)
        if (everyHrs > 0) {
            String tid = nextId("trig")
            nodes << [id: tid, kind: "trigger", type: "periodic", label: "Every ${everyHrs} hours", config: [mode: "interval", everyValue: everyHrs, everyUnit: "hours"]]
            trigIds << tid
        } else {
            String hm = brNormalizeHHmm(rawDaily ?: "09:00", "09:00")
            String tid = nextId("trig")
            nodes << [id: tid, kind: "trigger", type: "timeOfDay", label: "Daily Check (${hm})", config: [time: hm]]
            trigIds << tid
        }
    }

    List<Long> trigSw = devIdsMap["reportSwitch"] ?: devIdsMap["testSwitch"] ?: devIdsMap["checkSwitch"] ?: []
    if (!trigSw.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "switch", label: "Report Switch On", config: [deviceIds: trigSw, event: "on", matchMode: "any", staysSeconds: 0]]
        trigIds << tid
    }
    List<Long> trigBtn = devIdsMap["checkButton"] ?: devIdsMap["reportButton"] ?: []
    if (!trigBtn.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "button", label: "Report Button Pushed", config: [deviceIds: trigBtn, event: "pushed", buttonNumber: brParseInt(valMap.buttonNumber, 1)]]
        trigIds << tid
    }

    String entryId = null
    String prevId = null
    String prevPort = "next"

    // Optional Refresh-Before-Report support (100% 1:1!)
    List<Long> refreshDevs = devIdsMap["refreshDevices"] ?: (brParseBool(valMap.refreshBeforeReport ?: valMap.refreshDevicesFirst, false) ? new ArrayList<Long>(allMonitoredDevs) : [])
    if (!refreshDevs.isEmpty()) {
        String rfId = nextId("act")
        String dlId = nextId("wait")
        nodes << [id: rfId, kind: "action", type: "customCommand", label: "Refresh Devices Before Check", config: [deviceIds: refreshDevs, command: "refresh", parameters: []]]
        nodes << [id: dlId, kind: "wait", type: "delay", label: "Wait 10s for Refresh", config: [hours: 0, minutes: 0, seconds: 10]]
        edges << [from: rfId, to: dlId, port: "next"]
        entryId = rfId
        prevId = dlId
        prevPort = "next"
    }

    Boolean onlyIfInactive = brParseBool(valMap.onlySendIfInactive ?: valMap.suppressEmpty, true)
    if (onlyIfInactive) {
        String decId = nextId("dec")
        nodes << [
            id    : decId,
            kind  : "decision",
            type  : "ifElse",
            label : "Any Inactive / Low-Battery Device?",
            config: [
                hasElse : false,
                branches: [[port: "b0", label: "Alert Needed", operator: "any", conditions: groupConds]]
            ]
        ]
        if (entryId == null) entryId = decId
        else edges << [from: prevId, to: decId, port: prevPort]
        prevId = decId
        prevPort = "b0"
    }

    String summaryMsg = !batteryDevs.isEmpty()
        ? "${cleanName}: Inactive: %inactiveDevicesSummary% | Battery: %lowBatterySummary%"
        : "${cleanName}: Inactive devices: %inactiveDevicesSummary%"

    List<Long> notifyDevs = devIdsMap["notificationDevice"] ?: devIdsMap["notifyDevices"] ?: devIdsMap["noteDev"] ?: []
    List<Long> speakDevs = devIdsMap["speechDevice"] ?: devIdsMap["speakDevices"] ?: []

    if (!notifyDevs.isEmpty()) {
        String nId = nextId("act")
        nodes << [id: nId, kind: "action", type: "sendNotification", label: "Send Activity Report", config: [deviceIds: notifyDevs, message: summaryMsg]]
        if (entryId == null) entryId = nId
        else edges << [from: prevId, to: nId, port: prevPort]
        prevId = nId
        prevPort = "next"
    }
    if (!speakDevs.isEmpty()) {
        String sId = nextId("act")
        nodes << [id: sId, kind: "action", type: "speak", label: "Speak Activity Report", config: [deviceIds: speakDevs, message: summaryMsg]]
        if (entryId == null) entryId = sId
        else edges << [from: prevId, to: sId, port: prevPort]
        prevId = sId
        prevPort = "next"
    }
    if (notifyDevs.isEmpty() && speakDevs.isEmpty()) {
        String lId = nextId("act")
        nodes << [id: lId, kind: "action", type: "logMessage", label: "Log Activity Report", config: [level: "warn", message: summaryMsg]]
        if (entryId == null) entryId = lId
        else edges << [from: prevId, to: lId, port: prevPort]
    }

    trigIds.each { String tid -> edges << [from: tid, to: entryId, port: "next"] }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Device Activity Check",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}
''' + "\n" + '''
// ============================================================================
// 3. EVENT ENGINE IMPORTER (Community — BPTWorld Event Engine Cog)
// ============================================================================

Map translateEventEngineStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.cogName ?: valMap.customLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Event Engine Cog #${sourceAppId}")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<Map> trigNodes = []
    List<Map> gateConds = []
    List<Map> reverseWaitConds = []
    Boolean useOr = brParseBool(valMap.andOr, false) // Event Engine: false=AND, true=OR

    Map<String, List> binInputs = [
        "switch"  : [devIdsMap["cSwitch"] ?: devIdsMap["switchEvent"] ?: [], (valMap.csState ?: "on").toString().toLowerCase(), "off"],
        "motion"  : [devIdsMap["cMotion"] ?: devIdsMap["motionEvent"] ?: [], (valMap.cmState ?: "active").toString().toLowerCase(), "inactive"],
        "contact" : [devIdsMap["cContact"] ?: devIdsMap["contactEvent"] ?: [], (valMap.ccState ?: "open").toString().toLowerCase(), "closed"],
        "presence": [devIdsMap["cPresence"] ?: devIdsMap["presenceEvent"] ?: [], (valMap.cpState ?: "present").toString().toLowerCase(), "not present"],
        "lock"    : [devIdsMap["cLock"] ?: devIdsMap["lockEvent"] ?: [], (valMap.clState ?: "unlocked").toString().toLowerCase(), "locked"],
        "water"   : [devIdsMap["cWater"] ?: devIdsMap["waterEvent"] ?: [], (valMap.cwState ?: "wet").toString().toLowerCase(), "dry"],
        "smoke"   : [devIdsMap["cSmoke"] ?: [], "detected", "clear"]
    ]
    binInputs.each { String tp, List spec ->
        List<Long> ids = (List<Long>) spec[0]
        if (!ids.isEmpty()) {
            String st = spec[1].toString()
            String opp = spec[2].toString()
            trigNodes << [id: nextId("trig"), kind: "trigger", type: tp, label: "${tp.capitalize()} ${st}: ${brSummarizeDevs(ids, devLabels)}", config: [deviceIds: ids, event: st, matchMode: "any", staysSeconds: 0]]
            gateConds << [id: nextId("c"), type: tp, config: [deviceIds: ids, state: st, matchMode: (useOr ? "any" : "all")]]
            reverseWaitConds << [id: nextId("wc"), type: tp, config: [deviceIds: ids, state: opp, matchMode: "all"]]
        }
    }

    [["temperature", "cTemp", "ctState", "ctRel"], ["humidity", "cHumid", "chState", "chRel"], ["illuminance", "cIllum", "ciState", "ciRel"], ["power", "cPower", "cpwState", "cpwRel"]].each { List nSpec ->
        String tp = nSpec[0]
        List<Long> ids = devIdsMap[nSpec[1]] ?: []
        if (!ids.isEmpty()) {
            Double thr = brParseDouble(valMap[nSpec[2]]) ?: 50d
            String op = brNormalizeNumericOp(valMap[nSpec[3]], "gte")
            def cleanV = (thr == Math.floor(thr)) ? thr.intValue() : thr
            trigNodes << [id: nextId("trig"), kind: "trigger", type: tp, label: "${tp.capitalize()} ${op} ${cleanV}", config: [deviceIds: ids, operator: op, value: cleanV, crossingOnly: true]]
            gateConds << [id: nextId("c"), type: tp, config: [deviceIds: ids, operator: op, value: cleanV, matchMode: "any"]]
        }
    }

    if (valMap.atTime != null || brParseBool(valMap.cTime, false)) {
        String hm = brNormalizeHHmm(valMap.atTime ?: valMap.startTime, "08:00")
        trigNodes << [id: nextId("trig"), kind: "trigger", type: "timeOfDay", label: "At ${hm}", config: [time: hm]]
    }
    if (brParseBool(valMap.useSunrise, false)) {
        trigNodes << [id: nextId("trig"), kind: "trigger", type: "sunriseSunset", label: "At Sunrise", config: [anchor: "sunrise", offsetMinutes: brParseInt(valMap.sunriseOffset, 0)]]
    }
    if (brParseBool(valMap.useSunset, false)) {
        trigNodes << [id: nextId("trig"), kind: "trigger", type: "sunriseSunset", label: "At Sunset", config: [anchor: "sunset", offsetMinutes: brParseInt(valMap.sunsetOffset, 0)]]
    }

    // Build Cog Actions
    List<Map> actSteps = []
    List<Map> reverseSteps = []
    int actDelaySec = (brParseInt(valMap.delayMin, 0) * 60) + brParseInt(valMap.delaySec ?: valMap.delayAct, 0)
    if (actDelaySec > 0) {
        actSteps << [kind: "wait", type: "delay", label: "Delay ${formatDurationCompact(actDelaySec)}", config: [hours: 0, minutes: (int) (actDelaySec / 60), seconds: (actDelaySec % 60)]]
    }

    List<Long> swOn = devIdsMap["switchesOn"] ?: devIdsMap["onSwitches"] ?: []
    List<Long> swOff = devIdsMap["switchesOff"] ?: devIdsMap["offSwitches"] ?: []
    List<Long> swTog = devIdsMap["switchesToggle"] ?: []
    List<Long> dimDevs = devIdsMap["dimmersOn"] ?: devIdsMap["dimmers"] ?: []
    List<Long> ctDevs = devIdsMap["ctDimmers"] ?: []
    List<Long> lckOn = devIdsMap["locksLock"] ?: []
    List<Long> lckOff = devIdsMap["locksUnlock"] ?: []
    List<Long> vlvOpen = devIdsMap["valvesOpen"] ?: []
    List<Long> vlvClose = devIdsMap["valvesClose"] ?: []
    List<Long> notifyDevs = devIdsMap["sendPush"] ?: devIdsMap["pushMsg"] ?: devIdsMap["notificationDevice"] ?: []
    List<Long> speakDevs = devIdsMap["speakers"] ?: devIdsMap["speechDevice"] ?: []

    Boolean permanent = brParseBool(valMap.permanent, !brParseBool(valMap.reverseActions, false))
    List<Long> reversibleLights = new ArrayList<Long>()
    reversibleLights.addAll(swOn)
    reversibleLights.addAll(dimDevs)
    reversibleLights.addAll(ctDevs)
    reversibleLights = reversibleLights.unique()

    if (!permanent && brParseBool(valMap.captureState, false) && !reversibleLights.isEmpty()) {
        actSteps << [kind: "action", type: "captureDevices", label: "Capture Pre-Cog State", config: [deviceIds: reversibleLights, slot: "cogState"]]
        reverseSteps << [kind: "action", type: "restoreDevices", label: "Restore Pre-Cog State", config: [deviceIds: reversibleLights, slot: "cogState"]]
    } else if (!permanent && !reversibleLights.isEmpty()) {
        reverseSteps << [kind: "action", type: "turnOff", label: "Reverse Off: ${brSummarizeDevs(reversibleLights, devLabels)}", config: [deviceIds: reversibleLights]]
    }

    if (!swOn.isEmpty()) actSteps << [kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(swOn, devLabels)}", config: [deviceIds: swOn]]
    if (!swOff.isEmpty()) actSteps << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(swOff, devLabels)}", config: [deviceIds: swOff]]
    if (!swTog.isEmpty()) actSteps << [kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(swTog, devLabels)}", config: [deviceIds: swTog]]
    if (!dimDevs.isEmpty()) actSteps << [kind: "action", type: "setLevel", label: "Dim ${brParseInt(valMap.dimLevel, 100)}%: ${brSummarizeDevs(dimDevs, devLabels)}", config: [deviceIds: dimDevs, level: brParseInt(valMap.dimLevel, 100)]]
    if (!ctDevs.isEmpty()) actSteps << [kind: "action", type: "setColorTemperature", label: "Set CT ${brParseInt(valMap.ctTemp, 2700)}K", config: [deviceIds: ctDevs, colorTemperature: brParseInt(valMap.ctTemp, 2700), level: brParseInt(valMap.ctLevel ?: valMap.dimLevel, 100)]]
    if (!lckOn.isEmpty()) actSteps << [kind: "action", type: "lock", label: "Lock: ${brSummarizeDevs(lckOn, devLabels)}", config: [deviceIds: lckOn]]
    if (!lckOff.isEmpty()) actSteps << [kind: "action", type: "unlock", label: "Unlock: ${brSummarizeDevs(lckOff, devLabels)}", config: [deviceIds: lckOff]]
    if (!vlvOpen.isEmpty()) actSteps << [kind: "action", type: "controlValve", label: "Open Valve", config: [deviceIds: vlvOpen, command: "open"]]
    if (!vlvClose.isEmpty()) actSteps << [kind: "action", type: "controlValve", label: "Close Valve", config: [deviceIds: vlvClose, command: "close"]]

    String msgTxt = (valMap.msg ?: valMap.message ?: "").toString().trim()
    if (!notifyDevs.isEmpty() && msgTxt) actSteps << [kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(notifyDevs, devLabels)}", config: [deviceIds: notifyDevs, message: msgTxt]]
    if (!speakDevs.isEmpty() && msgTxt) actSteps << [kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(speakDevs, devLabels)}", config: [deviceIds: speakDevs, message: msgTxt]]

    if (trigNodes.isEmpty() || actSteps.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Event Engine Cog '${cleanName}' (#${sourceAppId}) has incomplete triggers or actions."]
    }

    if (!permanent && !reverseWaitConds.isEmpty() && !reverseSteps.isEmpty()) {
        int revWaitSec = (brParseInt(valMap.reverseDelayMin ?: valMap.revMin, 0) * 60) + brParseInt(valMap.reverseDelay ?: valMap.revSec, 0)
        actSteps << [
            kind  : "wait",
            type  : "waitForConditions",
            label : "Wait to Reverse",
            config: [operator: "all", staysSeconds: Math.max(revWaitSec, 0), timeoutSeconds: 0, conditions: reverseWaitConds]
        ]
        actSteps.addAll(reverseSteps)
    }

    nodes.addAll(trigNodes)
    String prevId = null
    String prevPort = "next"
    if (gateConds.size() > 1 && !useOr) {
        String decId = nextId("dec")
        nodes << [id: decId, kind: "decision", type: "ifElse", label: "All Cog Conditions True?", config: [hasElse: false, branches: [[port: "b0", label: "IF All True", operator: "all", conditions: gateConds]]]]
        trigNodes.each { Map tn -> edges << [from: (tn.id as String), to: decId, port: "next"] }
        prevId = decId
        prevPort = "b0"
    }

    actSteps.eachWithIndex { Map stp, int idx ->
        stp.id = nextId(stp.kind == "wait" ? "wait" : "act")
        nodes << stp
        if (idx == 0 && prevId == null) {
            trigNodes.each { Map tn -> edges << [from: (tn.id as String), to: (stp.id as String), port: "next"] }
        } else {
            edges << [from: prevId, to: (stp.id as String), port: prevPort]
        }
        prevId = stp.id as String
        prevPort = "next"
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Event Engine",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: true, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 4. HSM CUSTOM MONITORING RULES IMPORTER (Native — AlertCustom / hsmRule)
// ============================================================================

Map translateHsmCustomRuleStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.ruleName ?: valMap.customLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "HSM Custom Rule #${sourceAppId}")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    int staysSec = (brParseInt(valMap.howLong ?: valMap.staysMinutes, 0) * 60) + brParseInt(valMap.staysSeconds, 0)
    List<Map> trigNodes = []

    [["contact", "contactSensors", "contact", (valMap.contactState ?: "open").toString().toLowerCase()],
     ["motion", "motionSensors", "motion", (valMap.motionState ?: "active").toString().toLowerCase()],
     ["water", "waterSensors", "water", (valMap.waterState ?: "wet").toString().toLowerCase()],
     ["smoke", "smokeDetectors", "smoke", "detected"],
     ["carbonMonoxide", "coDetectors", "carbonMonoxide", "detected"],
     ["shock", "shockSensors", "shock", "detected"],
     ["acceleration", "accelSensors", "acceleration", "active"],
     ["tamper", "tamperSensors", "tamper", "detected"],
     ["lock", "locks", "lock", (valMap.lockState ?: "unlocked").toString().toLowerCase()]
    ].each { List bSpec ->
        String tp = bSpec[0]
        List<Long> ids = devIdsMap[bSpec[1]] ?: devIdsMap[bSpec[2]] ?: []
        if (!ids.isEmpty()) {
            trigNodes << [id: nextId("trig"), kind: "trigger", type: tp, label: "${tp.capitalize()} ${bSpec[3]}: ${brSummarizeDevs(ids, devLabels)}", config: [deviceIds: ids, event: bSpec[3], matchMode: "any", staysSeconds: staysSec]]
        }
    }

    [["temperature", "tempSensors", "temperature", "tempThreshold", "tempRel"],
     ["humidity", "humidSensors", "humidity", "humidThreshold", "humidRel"],
     ["battery", "batteryDevs", "battery", "batteryThreshold", "battRel"],
     ["power", "powerMeters", "power", "powerThreshold", "powerRel"]
    ].each { List nSpec ->
        String tp = nSpec[0]
        List<Long> ids = devIdsMap[nSpec[1]] ?: devIdsMap[nSpec[2]] ?: []
        if (!ids.isEmpty()) {
            Double thr = brParseDouble(valMap[nSpec[3]] ?: valMap.threshold ?: valMap.highTemp ?: valMap.lowTemp) ?: 50d
            String rawRel = (valMap[nSpec[4]] ?: (valMap.lowTemp != null && valMap.highTemp == null ? "<=" : ">=")).toString()
            String op = brNormalizeNumericOp(rawRel, "gte")
            def cleanV = (thr == Math.floor(thr)) ? thr.intValue() : thr
            trigNodes << [id: nextId("trig"), kind: "trigger", type: tp, label: "${tp.capitalize()} ${op} ${cleanV}", config: [deviceIds: ids, operator: op, value: cleanV, staysSeconds: staysSec, crossingOnly: true]]
        }
    }

    List<Map> actSteps = []
    String msg = (valMap.message ?: valMap.textMessage ?: "${cleanName}: %device% is %value% at %time%").toString().trim()
    List<Long> noteDevs = devIdsMap["noteDev"] ?: devIdsMap["sendPushMessage"] ?: devIdsMap["notificationDevices"] ?: []
    List<Long> speakDevs = devIdsMap["speakDev"] ?: devIdsMap["speechDevices"] ?: devIdsMap["audioDevices"] ?: []
    List<Long> sirenDevs = devIdsMap["sirenDevices"] ?: devIdsMap["alarms"] ?: devIdsMap["sirens"] ?: []
    List<Long> chimeDevs = devIdsMap["chimeDevices"] ?: devIdsMap["chimes"] ?: []
    List<Long> onLights = devIdsMap["onSwitches"] ?: devIdsMap["lightsOn"] ?: devIdsMap["switches"] ?: []
    List<Long> dimLights = devIdsMap["dimmers"] ?: devIdsMap["dimSwitches"] ?: []
    List<Long> colorLights = devIdsMap["colorBulbs"] ?: devIdsMap["bulbs"] ?: []
    List<Long> flashLights = devIdsMap["flashLights"] ?: devIdsMap["flashSwitches"] ?: []
    List<Long> closeValves = devIdsMap["closeValves"] ?: devIdsMap["valves"] ?: []

    if (brParseBool(valMap.restoreLights, false)) {
        List<Long> capAll = new ArrayList<Long>()
        capAll.addAll(onLights); capAll.addAll(dimLights); capAll.addAll(colorLights)
        capAll = capAll.unique()
        if (!capAll.isEmpty()) actSteps << [kind: "action", type: "captureDevices", label: "Capture Alert Lights", config: [deviceIds: capAll, slot: "hsmPreAlert"]]
    }
    if (!noteDevs.isEmpty()) actSteps << [kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(noteDevs, devLabels)}", config: [deviceIds: noteDevs, message: msg]]
    if (!speakDevs.isEmpty()) {
        Map spCfg = [deviceIds: speakDevs, message: (valMap.audioMessage ?: msg).toString()]
        if (valMap.speakVolume != null) spCfg.volume = brParseInt(valMap.speakVolume, 60)
        actSteps << [kind: "action", type: "speak", label: "Speak Alert", config: spCfg]
    }
    if (!sirenDevs.isEmpty()) actSteps << [kind: "action", type: "controlSiren", label: "Sound Siren", config: [deviceIds: sirenDevs, command: (valMap.sirenCmd ?: "both").toString().toLowerCase()]]
    if (!chimeDevs.isEmpty()) actSteps << [kind: "action", type: "playChime", label: "Play Chime", config: [deviceIds: chimeDevs, soundNumber: brParseInt(valMap.soundNumber ?: valMap.chimeNum, 1)]]
    if (!onLights.isEmpty()) actSteps << [kind: "action", type: "turnOn", label: "Turn On Alert Lights", config: [deviceIds: onLights]]
    if (!dimLights.isEmpty()) actSteps << [kind: "action", type: "setLevel", label: "Alert Dimmers ${brParseInt(valMap.dimLevel, 100)}%", config: [deviceIds: dimLights, level: brParseInt(valMap.dimLevel, 100)]]
    if (!colorLights.isEmpty()) {
        Map resolved = brResolveHubitatColor((valMap.bulbColor ?: "Red").toString(), "")
        actSteps << [kind: "action", type: "setColor", label: "Alert Color Bulbs", config: [deviceIds: colorLights, mode: "custom", hue: (resolved.hue ?: 0), saturation: (resolved.saturation ?: 100), level: brParseInt(valMap.bulbLevel ?: valMap.dimLevel, 100)]]
    }
    if (!closeValves.isEmpty()) actSteps << [kind: "action", type: "controlValve", label: "Close Water Valve", config: [deviceIds: closeValves, command: "close"]]
    if (!flashLights.isEmpty()) {
        int flSec = Math.max(brParseInt(valMap.flashRate ?: valMap.flashInterval, 2), 1)
        actSteps << [kind: "action", type: "repeatAction", label: "Flash Lights", config: [useLoopPort: false, hours: 0, minutes: 0, seconds: flSec, maxIterations: brParseInt(valMap.flashCount, 10), action: [type: "toggle", config: [deviceIds: flashLights]]]]
    }

    if (trigNodes.isEmpty() || actSteps.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "HSM Custom Rule '${cleanName}' (#${sourceAppId}) has no active sensors or alert actions."]
    }

    nodes.addAll(trigNodes)
    String prevId = null
    actSteps.eachWithIndex { Map stp, int idx ->
        stp.id = nextId("act")
        nodes << stp
        if (idx == 0) trigNodes.each { Map tn -> edges << [from: (tn.id as String), to: (stp.id as String), port: "next"] }
        else edges << [from: prevId, to: (stp.id as String), port: "next"]
        prevId = stp.id as String
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from HSM Custom Monitoring Rules",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: true, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 5. MIRROR / SWITCH BINDINGS 2.0 IMPORTER (Native Mirror Me + Community Switch Bindings)
// ============================================================================

Map translateMirrorSwitchBindingsStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.bindingName ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Mirror / Binding #${sourceAppId}")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Detect Native "Mirror Me" (source -> slaves/targets) vs Community "Switch Bindings" (switches[] bidirectional or masterSwitchId)
    List<Long> mirrorSrc = devIdsMap["source"] ?: devIdsMap["master"] ?: devIdsMap["primary"] ?: []
    List<Long> mirrorTargets = devIdsMap["targets"] ?: devIdsMap["slaves"] ?: devIdsMap["followers"] ?: devIdsMap["replica"] ?: []
    List<Long> boundSwitches = devIdsMap["switches"] ?: devIdsMap["locks"] ?: devIdsMap["boundDevices"] ?: []

    Boolean isOneWay = !mirrorSrc.isEmpty() || brParseBool(valMap.oneWay ?: valMap.masterOnly, false)
    Long explicitMasterId = !mirrorSrc.isEmpty() ? mirrorSrc[0] : ((valMap.masterSwitchId != null && valMap.masterSwitchId.toString().isLong()) ? valMap.masterSwitchId.toString().toLong() : null)

    List<Long> triggerDevs = []
    List<Long> followerDevs = []
    if (isOneWay && explicitMasterId != null) {
        triggerDevs = [explicitMasterId]
        followerDevs = !mirrorTargets.isEmpty() ? mirrorTargets : boundSwitches.findAll { it != explicitMasterId }
    } else if (!boundSwitches.isEmpty() && boundSwitches.size() >= 2) {
        triggerDevs = boundSwitches
        followerDevs = boundSwitches
    } else if (!mirrorSrc.isEmpty() && !mirrorTargets.isEmpty()) {
        triggerDevs = mirrorSrc
        followerDevs = mirrorTargets
    }

    if (triggerDevs.isEmpty() || followerDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Mirror / Switch Binding '${cleanName}' (#${sourceAppId}) requires source and target devices."]
    }

    Boolean syncSw = brParseBool(valMap.syncOnOff ?: valMap.syncSwitch, true)
    Boolean forwardOff = !brParseBool(valMap.ignoreOff ?: valMap.disableOff, false)
    Boolean syncLvl = brParseBool(valMap.syncLevel, !typeLow.contains("lock"))
    Boolean syncCt = brParseBool(valMap.syncColorTemp ?: valMap.syncCT, typeLow.contains("mirror"))
    Boolean syncCol = brParseBool(valMap.syncColor ?: valMap.syncHueSat, typeLow.contains("mirror"))
    Boolean syncLck = brParseBool(valMap.syncLocks ?: valMap.syncLock, Boolean.valueOf(devIdsMap["locks"] != null && !devIdsMap["locks"].isEmpty()))
    int meterMs = brParseInt(valMap.metering ?: valMap.responseTime ?: 0, 0)

    String actId = nextId("act")
    Map mirCfg = [
        deviceIds           : followerDevs,
        syncSwitch          : syncSw,
        forwardOff          : forwardOff,
        syncLevel           : syncLvl,
        syncColorTemperature: syncCt,
        syncColor           : syncCol,
        syncLock            : syncLck
    ]
    if (isOneWay && explicitMasterId != null) mirCfg.sourceDeviceId = explicitMasterId
    if (meterMs > 0 && meterMs <= 2000) mirCfg.meteringMs = meterMs

    List<String> tIds = []
    if (syncSw) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "switch", label: "Switch Changed: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, event: "changes", matchMode: "any", staysSeconds: 0]]
        tIds << tid
    }
    if (syncLvl) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "level", label: "Level Changed: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, operator: "changes", value: 0, crossingOnly: false]]
        tIds << tid
    }
    if (syncLck) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "lock", label: "Lock Changed: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, event: "changes", matchMode: "any", staysSeconds: 0]]
        tIds << tid
    }
    if (tIds.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "switch", label: "Switch Changed: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, event: "changes", matchMode: "any", staysSeconds: 0]]
        tIds << tid
    }

    nodes << [id: actId, kind: "action", type: "mirrorDevices", label: "Mirror State: ${brSummarizeDevs(followerDevs, devLabels)}", config: mirCfg]
    tIds.each { String tid -> edges << [from: tid, to: actId, port: "next"] }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Mirror / Switch Bindings",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

String cleanImportedRuleLabel(def rawObj, String fallback) {
    String raw = (rawObj ?: fallback ?: "").toString()
    String clean = raw.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    return clean ?: fallback
}
