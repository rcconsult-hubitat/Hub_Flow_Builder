library(
    name: "HubFlowBuilderImporterExtendedC",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Rule Importers for Color Animation, Group-2.1, Scene Transition, HSM Built-In Rules, Power and Energy Manager, Smarter Humidity Fan, Circadian Daylight, Combined Presence, and Vacation Lighting Simulator."
)

// ============================================================================
// SHARED EXTENDED-C HELPERS
// ============================================================================

List<Long> extcParseIdListFromAny(def rawVal) {
    List<Long> out = []
    if (rawVal == null) return out
    if (rawVal instanceof Collection) {
        ((Collection) rawVal).each { def item ->
            if (item != null && item.toString().trim().isLong()) {
                Long v = item.toString().trim().toLong()
                if (!out.contains(v)) out << v
            } else if (item instanceof Map) {
                ((Map) item).keySet().each { def k ->
                    if (k != null && k.toString().trim().isLong()) {
                        Long v = k.toString().trim().toLong()
                        if (!out.contains(v)) out << v
                    }
                }
            }
        }
        return out
    }
    String s = rawVal.toString().trim()
    if (!s || s == "null" || s == "[]") return out
    (s =~ /\d+/).findAll().each { String numStr ->
        if (numStr.isLong()) {
            Long v = numStr.toLong()
            if (v > 0L && !out.contains(v)) out << v
        }
    }
    return out
}

Long extcExtractChildDeviceId(Map statusData, Map<Long, String> devLabels) {
    List rawChildren = (statusData?.childDevices instanceof List) ? (List) statusData.childDevices : []
    for (def chObj : rawChildren) {
        if (chObj instanceof Map && chObj.id != null && chObj.id.toString().trim().isLong()) {
            Long cid = chObj.id.toString().trim().toLong()
            if (chObj.name != null && chObj.name.toString().trim() && !devLabels.containsKey(cid)) {
                devLabels[cid] = chObj.name.toString().trim()
            }
            return cid
        }
    }
    return null
}

// ============================================================================
// 1. COLOR ANIMATION IMPORTER (Native — Color Animation)
// ============================================================================

Map translateColorAnimationStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = cleanImportedRuleLabel(valMap.appLabel ?: valMap.origLabel ?: valMap.name ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Color Animation #${sourceAppId}")

    List<Long> targetBulbs = devIdsMap["bulbs"] ?: devIdsMap["lights"] ?: devIdsMap["colorBulbs"] ?: devIdsMap["devices"] ?: extcParseIdListFromAny(valMap.bulbs ?: valMap.lights ?: stMap.bulbs)
    if (targetBulbs.isEmpty()) {
        devIdsMap.each { String k, List<Long> ids ->
            String kl = k.toLowerCase()
            if (targetBulbs.isEmpty() && ids != null && !ids.isEmpty() && !kl.contains("switch") && !kl.contains("button")) {
                targetBulbs = ids
            }
        }
    }
    if (targetBulbs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Color Animation '${cleanName}' (#${sourceAppId}) has no target color bulbs selected."]
    }

    Long childActId = extcExtractChildDeviceId(statusData, devLabels)
    List<Long> actSwitches = (childActId != null && devLabels.containsKey(childActId)) ? [childActId] : []
    if (actSwitches.isEmpty()) {
        actSwitches = devIdsMap["activator"] ?: devIdsMap["triggerSwitch"] ?: devIdsMap["controlSwitch"] ?: []
    }

    // Collect color steps from indexed settings (hue_1/sat_1/level_1/ct_1 or colorActions list in state/settings)
    List<Map> colorSteps = []
    if (stMap.colorActions instanceof List) {
        ((List) stMap.colorActions).each { def ca ->
            if (ca instanceof Map) colorSteps << (Map) ca
        }
    } else if (valMap.colorActions instanceof List) {
        ((List) valMap.colorActions).each { def ca ->
            if (ca instanceof Map) colorSteps << (Map) ca
        }
    }
    if (colorSteps.isEmpty()) {
        for (int i = 1; i <= 16; i++) {
            def hRaw = valMap["hue_${i}"] ?: valMap["hue${i}"] ?: valMap["colorHue_${i}"]
            def ctRaw = valMap["ct_${i}"] ?: valMap["colorTemp_${i}"] ?: valMap["kelvin_${i}"]
            if (hRaw != null && hRaw.toString().trim() != "") {
                colorSteps << [
                    hue       : brParseInt(hRaw, 0),
                    saturation: brParseInt(valMap["sat_${i}"] ?: valMap["saturation_${i}"] ?: valMap["sat${i}"], 100),
                    level     : brParseInt(valMap["level_${i}"] ?: valMap["lvl_${i}"] ?: valMap.level, 100),
                    duration  : brParseInt(valMap["duration_${i}"] ?: valMap["hold_${i}"] ?: valMap.duration, 5)
                ]
            } else if (ctRaw != null && ctRaw.toString().trim() != "") {
                colorSteps << [
                    colorTemperature: brParseInt(ctRaw, 2700),
                    level           : brParseInt(valMap["level_${i}"] ?: valMap.level, 100),
                    duration        : brParseInt(valMap["duration_${i}"] ?: valMap.duration, 5)
                ]
            }
        }
    }
    if (colorSteps.isEmpty()) {
        // Default 3-step rainbow animation when Color Animation uses preset palette defaults
        int defHold = Math.max(brParseInt(valMap.duration ?: valMap.holdTime ?: valMap.interval, 5), 1)
        int defLvl = brParseInt(valMap.level, 100)
        colorSteps = [
            [hue: 0, saturation: 100, level: defLvl, duration: defHold],
            [hue: 33, saturation: 100, level: defLvl, duration: defHold],
            [hue: 66, saturation: 100, level: defLvl, duration: defHold]
        ]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<Long> triggerDevs = !actSwitches.isEmpty() ? actSwitches : targetBulbs
    String trigOnId = nextId("trig")
    nodes << [
        id    : trigOnId,
        kind  : "trigger",
        type  : "switch",
        label : "Animation On: ${brSummarizeDevs(triggerDevs, devLabels)}",
        config: [deviceIds: triggerDevs, event: "on", matchMode: "any", staysSeconds: 0]
    ]

    int totalCycleSec = Math.max((colorSteps.collect { brParseInt(it.duration, 5) }.sum() ?: 5) as int, 2)
    String repId = nextId("act")
    Map stopCond = [
        operator  : "all",
        conditions: [
            [id: nextId("c"), type: "switch", config: [deviceIds: triggerDevs, state: "off", matchMode: "all"]]
        ]
    ]
    nodes << [
        id    : repId,
        kind  : "action",
        type  : "repeatAction",
        label : "Cycle ${colorSteps.size()} Color Step(s)",
        config: [
            useLoopPort  : true,
            hours        : (int) (totalCycleSec / 3600),
            minutes      : (int) ((totalCycleSec % 3600) / 60),
            seconds      : (totalCycleSec % 60),
            maxIterations: brParseInt(valMap.repeatCount ?: valMap.cycles, 0),
            stopWhen     : stopCond
        ]
    ]
    edges << [from: trigOnId, to: repId, port: "next"]

    String prevLoopNodeId = repId
    String prevLoopPort = "loop"
    colorSteps.eachWithIndex { Map cs, int idx ->
        String stepActId = nextId("act")
        if (cs.colorTemperature != null) {
            int ctVal = brParseInt(cs.colorTemperature, 2700)
            int lvlVal = brParseInt(cs.level, 100)
            nodes << [
                id    : stepActId,
                kind  : "action",
                type  : "setColorTemperature",
                label : "Step ${idx + 1}: ${ctVal}K @ ${lvlVal}%",
                config: [deviceIds: targetBulbs, colorTemperature: ctVal, level: lvlVal]
            ]
        } else {
            int hVal = brParseInt(cs.hue, 0)
            int sVal = brParseInt(cs.saturation, 100)
            int lVal = brParseInt(cs.level, 100)
            nodes << [
                id    : stepActId,
                kind  : "action",
                type  : "setColor",
                label : "Step ${idx + 1}: Hue ${hVal} / Sat ${sVal}",
                config: [deviceIds: targetBulbs, mode: "custom", hue: hVal, saturation: sVal, level: lVal]
            ]
        }
        edges << [from: prevLoopNodeId, to: stepActId, port: prevLoopPort]
        prevLoopNodeId = stepActId
        prevLoopPort = "next"

        int holdSec = Math.max(brParseInt(cs.duration, 5), 1)
        if (idx < colorSteps.size() - 1 && holdSec > 0) {
            String dlyId = nextId("wait")
            nodes << [
                id    : dlyId,
                kind  : "wait",
                type  : "delay",
                label : "Hold ${formatDurationCompact(holdSec)}",
                config: [hours: (int) (holdSec / 3600), minutes: (int) ((holdSec % 3600) / 60), seconds: (holdSec % 60)]
            ]
            edges << [from: prevLoopNodeId, to: dlyId, port: "next"]
            prevLoopNodeId = dlyId
        }
    }

    if (!actSwitches.isEmpty()) {
        String trigOffId = nextId("trig")
        String cancelId = nextId("act")
        String offBulbsId = nextId("act")
        nodes << [id: trigOffId, kind: "trigger", type: "switch", label: "Activator Off: ${brSummarizeDevs(actSwitches, devLabels)}", config: [deviceIds: actSwitches, event: "off", matchMode: "all", staysSeconds: 0]]
        nodes << [id: cancelId, kind: "action", type: "cancelPendingWaits", label: "Stop Color Loop", config: [:]]
        nodes << [id: offBulbsId, kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(targetBulbs, devLabels)}", config: [deviceIds: targetBulbs]]
        edges << [from: trigOffId, to: cancelId, port: "next"]
        edges << [from: cancelId, to: offBulbsId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Color Animation",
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
// 2. GROUPS AND SCENES — GROUP 2.1 IMPORTER (Native — Group-2.1)
// ============================================================================

Map translateGroup21StatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    // Enrich device labels from Group-2.1 appState catalogs (bulbDevs, dimmerDevs, switchDevs, zigbeeMap)
    ["bulbDevs", "dimmerDevs", "switchDevs"].each { String stKey ->
        if (stMap[stKey] instanceof List) {
            ((List) stMap[stKey]).each { def entry ->
                if (entry instanceof Map) {
                    ((Map) entry).each { def k, def v ->
                        if (k != null && k.toString().trim().isLong() && v != null && v.toString().trim()) {
                            Long dId = k.toString().trim().toLong()
                            if (!devLabels.containsKey(dId)) devLabels[dId] = v.toString().trim()
                        }
                    }
                }
            }
        }
    }
    if (stMap.zigbeeMap instanceof Map) {
        ((Map) stMap.zigbeeMap).each { def k, def v ->
            if (k != null && k.toString().trim().isLong() && v instanceof Map && v.name) {
                Long dId = k.toString().trim().toLong()
                if (!devLabels.containsKey(dId)) devLabels[dId] = v.name.toString().trim()
            }
        }
    }

    String cleanName = cleanImportedRuleLabel(valMap.name ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Group #${sourceAppId}")

    Set<Long> memberSet = new LinkedHashSet<Long>()
    ["bulbs", "dimmers", "switches"].each { String k ->
        extcParseIdListFromAny(valMap[k]).each { Long id -> memberSet.add(id) }
        if (devIdsMap[k] != null) memberSet.addAll(devIdsMap[k])
    }
    ["otherBulbs", "otherDimmers", "otherColors", "otherCTs", "otherDevices"].each { String k ->
        if (devIdsMap[k] != null) memberSet.addAll(devIdsMap[k])
        extcParseIdListFromAny(valMap[k]).each { Long id -> memberSet.add(id) }
    }
    if (memberSet.isEmpty()) {
        extcParseIdListFromAny(stMap.allDevs).each { Long id -> memberSet.add(id) }
    }

    Long childActId = extcExtractChildDeviceId(statusData, devLabels)
    if (childActId != null) memberSet.remove(childActId)

    Map<Long, Object> authPool = [:]
    try { authPool = getAuthorizedDeviceMap() ?: [:] } catch (Exception ignored) {}
    List<Long> prunedStaleIds = []
    if (!authPool.isEmpty()) {
        List<Long> activeOnly = []
        memberSet.each { Long id ->
            if (authPool.containsKey(id)) activeOnly << id
            else prunedStaleIds << id
        }
        if (!activeOnly.isEmpty()) {
            memberSet = new LinkedHashSet<Long>(activeOnly)
        }
    }

    List<Long> memberDevs = new ArrayList<Long>(memberSet)
    if (memberDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Group-2.1 '${cleanName}' (#${sourceAppId}) has no member devices selected."]
    }

    Boolean hasAuthorizedActivator = (childActId != null) && (!authPool.isEmpty() ? authPool.containsKey(childActId) : devLabels.containsKey(childActId))

    String driverStr = (valMap.driver ?: "Group Bulb Dimmer-2.1").toString().toLowerCase()
    Boolean hasBulbsOrColors = (!extcParseIdListFromAny(valMap.bulbs).isEmpty()) || (devIdsMap["otherColors"] != null && !devIdsMap["otherColors"].isEmpty()) || driverStr.contains("bulb")
    Boolean hasDimmers = hasBulbsOrColors || (!extcParseIdListFromAny(valMap.dimmers).isEmpty()) || (devIdsMap["otherDimmers"] != null && !devIdsMap["otherDimmers"].isEmpty()) || driverStr.contains("dimmer")
    Boolean hasCT = hasBulbsOrColors || (devIdsMap["otherCTs"] != null && !devIdsMap["otherCTs"].isEmpty())
    Boolean forwardOff = !brParseBool(valMap.indicatorOff, false)
    int meterMs = Math.min(Math.max(brParseInt(valMap.meter, 0), 0), 2000)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    if (!prunedStaleIds.isEmpty()) {
        String staleLbls = prunedStaleIds.collect { Long sid -> devLabels[sid] ? "${devLabels[sid]} (#${sid})" : "#${sid}" }.join(", ")
        warnings << "Not 100% identical: Group-2.1 enum setting referenced removed hub device(s) ${staleLbls} in '${cleanName}'. Closest match applied: Pruned removed device(s) and bound the ${memberDevs.size()} active group member(s)."
    }
    if (brParseBool(valMap.zbGroups, false)) {
        warnings << "Not 100% identical: Group-2.1 had Zigbee Group Messaging enabled in '${cleanName}'. Closest match applied: Syncs all group member devices via loop-safe mirrorDevices instead of raw Zigbee radio group broadcast."
    }

    List<Long> triggerDevs = hasAuthorizedActivator ? [childActId] : memberDevs
    Map mirCfg = [
        deviceIds           : memberDevs,
        syncSwitch          : true,
        forwardOff          : forwardOff,
        syncLevel           : hasDimmers,
        syncColorTemperature: hasCT,
        syncColor           : hasBulbsOrColors,
        syncLock            : false
    ]
    if (hasAuthorizedActivator) {
        mirCfg.sourceDeviceId = childActId
    } else if (childActId != null) {
        warnings << "Not 100% identical: Group Activator device #${childActId} is not in the hub device pool in '${cleanName}'. Closest match applied: Configured bidirectional mirrorDevices sync across all ${memberDevs.size()} group member devices."
    }
    if (meterMs > 0) mirCfg.meteringMs = meterMs

    List<String> tIds = []
    String tSwId = nextId("trig")
    nodes << [id: tSwId, kind: "trigger", type: "switch", label: "Group Switch: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, event: "changes", matchMode: "any", staysSeconds: 0]]
    tIds << tSwId

    if (hasDimmers) {
        String tLvlId = nextId("trig")
        nodes << [id: tLvlId, kind: "trigger", type: "level", label: "Group Level: ${brSummarizeDevs(triggerDevs, devLabels)}", config: [deviceIds: triggerDevs, operator: "changes", value: 0, crossingOnly: false]]
        tIds << tLvlId
    }

    String actId = nextId("act")
    nodes << [id: actId, kind: "action", type: "mirrorDevices", label: "Sync Group: ${brSummarizeDevs(memberDevs, devLabels)}", config: mirCfg]
    tIds.each { String tid -> edges << [from: tid, to: actId, port: "next"] }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Group-2.1",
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

// ============================================================================
// 3. GROUPS AND SCENES — SCENE TRANSITION IMPORTER (Native — Scene Transition)
// ============================================================================

Map translateSceneTransitionStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.name ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Scene Transition #${sourceAppId}")

    List<Long> startSceneDevs = devIdsMap["scene1"] ?: devIdsMap["startScene"] ?: extcParseIdListFromAny(valMap.scene1 ?: valMap.startScene)
    List<Long> endSceneDevs = devIdsMap["scene2"] ?: devIdsMap["endScene"] ?: extcParseIdListFromAny(valMap.scene2 ?: valMap.endScene)
    List<Long> dimmers = devIdsMap["dimmers"] ?: devIdsMap["bulbs"] ?: extcParseIdListFromAny(valMap.dimmers ?: valMap.bulbs)
    Long childActId = extcExtractChildDeviceId(statusData, devLabels)
    List<Long> trigDevs = (childActId != null && devLabels.containsKey(childActId)) ? [childActId] : (devIdsMap["triggerSwitch"] ?: [])
    if (trigDevs.isEmpty()) {
        try {
            getAuthorizedDeviceMap().each { Long dId, def d ->
                String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString().trim()
                if (trigDevs.isEmpty() && dn.equalsIgnoreCase(cleanName)) {
                    trigDevs << dId
                    devLabels[dId] = dn
                }
            }
        } catch (Exception ignored) {}
    }
    if (trigDevs.isEmpty() && statusData?._allowCreateVirtual == true) {
        def virtTr = ensureImportedVirtualDevice("Virtual Switch", "scenetrans_${sourceAppId}", cleanName)
        if (virtTr != null && virtTr.id != null) {
            Long vid = virtTr.id as Long
            trigDevs << vid
            devLabels[vid] = (virtTr.displayName ?: virtTr.label ?: cleanName).toString()
        }
    }
    if (trigDevs.isEmpty()) {
        trigDevs = startSceneDevs ?: endSceneDevs ?: dimmers
    }

    // Parse optional cross-app Start Scene & End Scene statusJson snapshots fetched by UI Import
    Closure<Map<Long, Map>> extractSceneSnap = { def rawSceneStatus ->
        Map<Long, Map> snap = new LinkedHashMap<Long, Map>()
        if (!(rawSceneStatus instanceof Map)) return snap
        Map sEx = extractStatusJsonMaps((Map) rawSceneStatus)
        Map<String, Object> sVal = (Map<String, Object>) sEx.valMap
        Map<String, Object> sSt = (Map<String, Object>) sEx.stMap
        devLabels.putAll((Map<Long, String>) sEx.devLabels)
        Map rawCap = [:]
        ["captured", "capturedDevices", "capturedMap", "devSettings", "sceneSettings", "capture"].each { String ck ->
            if (rawCap.isEmpty() && sSt[ck] instanceof Map) rawCap = (Map) sSt[ck]
        }
        rawCap.each { def kObj, def vObj ->
            String ks = (kObj ?: "").toString().trim()
            if (!ks.isLong() || !(vObj instanceof Map)) return
            Long dId = ks.toLong()
            if (resolveAuthorizedDevice(dId) == null) return
            Map ce = (Map) vObj
            snap[dId] = [
                level: (ce.level != null ? brParseInt(ce.level, -1) : (sVal["lvl_${ks}"] != null ? brParseInt(sVal["lvl_${ks}"], -1) : -1)),
                ct   : (ce.colorTemperature != null ? brParseInt(ce.colorTemperature, -1) : (sVal["ct_${ks}"] != null ? brParseInt(sVal["ct_${ks}"], -1) : -1)),
                hue  : (ce.hue != null ? brParseInt(ce.hue, -1) : (sVal["hue_${ks}"] != null ? brParseInt(sVal["hue_${ks}"], -1) : -1)),
                sat  : (ce.saturation != null ? brParseInt(ce.saturation, 100) : 100)
            ]
        }
        return snap
    }
    Map<Long, Map> startSnap = extractSceneSnap(statusData?.startSceneStatus)
    Map<Long, Map> endSnap = extractSceneSnap(statusData?.endSceneStatus)

    if (trigDevs.isEmpty() && startSceneDevs.isEmpty() && endSceneDevs.isEmpty() && dimmers.isEmpty() && startSnap.isEmpty() && endSnap.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Scene Transition '${cleanName}' (#${sourceAppId}) has no scene activator or target dimmer devices."]
    }

    int totalSec = Math.max(brParseInt(valMap.transitionTime ?: valMap.duration ?: 60, 60), 5)
    int intervalSec = Math.max(brParseInt(valMap.transitionInterval ?: valMap.interval ?: 5, 5), 1)
    int steps = Math.min(Math.max((int) Math.round((double) totalSec / (double) intervalSec), 1), 120)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String trigId = nextId("trig")
    nodes << [id: trigId, kind: "trigger", type: "switch", label: "Transition Activated: ${brSummarizeDevs(trigDevs, devLabels)}", config: [deviceIds: trigDevs, event: "on", matchMode: "any", staysSeconds: 0]]
    String prevId = trigId

    if (!startSceneDevs.isEmpty()) {
        String sId = nextId("act")
        nodes << [id: sId, kind: "action", type: "turnOn", label: "Activate Start Scene: ${brSummarizeDevs(startSceneDevs, devLabels)}", config: [deviceIds: startSceneDevs]]
        edges << [from: prevId, to: sId, port: "next"]
        prevId = sId
    }

    List<Map> perBulbStepActs = []
    if (!startSnap.isEmpty() && !endSnap.isEmpty()) {
        Set<Long> sharedBulbs = new LinkedHashSet<Long>(startSnap.keySet())
        sharedBulbs.retainAll(endSnap.keySet())
        sharedBulbs.each { Long bId ->
            Map sB = startSnap[bId]
            Map eB = endSnap[bId]
            int sL = (sB.level as int)
            int eL = (eB.level as int)
            if (sL >= 0 && eL >= 0 && sL != eL) {
                int dL = (int) Math.round((eL - sL) / (double) steps)
                if (dL == 0) dL = (eL > sL) ? 1 : -1
                perBulbStepActs << [type: "adjustLevel", config: [deviceIds: [bId], delta: dL]]
            }
            int sCt = (sB.ct as int)
            int eCt = (eB.ct as int)
            if (sCt > 0 && eCt > 0 && sCt != eCt) {
                int dCt = (int) Math.round((eCt - sCt) / (double) steps)
                if (dCt == 0) dCt = (eCt > sCt) ? 25 : -25
                perBulbStepActs << [type: "adjustColorTemperature", config: [deviceIds: [bId], delta: dCt, minCT: Math.min(sCt, eCt), maxCT: Math.max(sCt, eCt)]]
            } else if ((sB.hue as int) >= 0 && (eB.hue as int) >= 0 && sB.hue != eB.hue) {
                int dH = (int) Math.round(((eB.hue as int) - (sB.hue as int)) / (double) steps)
                if (dH == 0) dH = ((eB.hue as int) > (sB.hue as int)) ? 1 : -1
                perBulbStepActs << [type: "setColor", config: [deviceIds: [bId], mode: "stepHue", deltaHue: dH, saturation: (eB.sat as int), preserveLevel: true]]
            }
        }
    }

    if (!perBulbStepActs.isEmpty()) {
        String repId = nextId("act")
        String wtId = nextId("wait")
        nodes << [
            id    : repId,
            kind  : "action",
            type  : "repeatAction",
            label : "Interpolate Scene Bulbs (${steps} steps)",
            config: [
                hours        : 0,
                minutes      : (int) (intervalSec / 60),
                seconds      : (intervalSec % 60),
                maxIterations: steps,
                actions      : perBulbStepActs
            ]
        ]
        nodes << [id: wtId, kind: "wait", type: "delay", label: "Wait ${formatDurationCompact(totalSec)} for Transition", config: [hours: (int) (totalSec / 3600), minutes: (int) ((totalSec % 3600) / 60), seconds: (totalSec % 60)]]
        edges << [from: prevId, to: repId, port: "next"]
        edges << [from: repId, to: wtId, port: "next"]
        prevId = wtId
    } else if (!dimmers.isEmpty()) {
        int startLvl = brParseInt(valMap.startLevel, 20)
        int endLvl = brParseInt(valMap.endLevel, 100)
        int stepDelta = (steps > 0) ? (int) Math.round((double) (endLvl - startLvl) / (double) steps) : (endLvl - startLvl)
        if (stepDelta == 0) stepDelta = (endLvl >= startLvl) ? 1 : -1

        String initId = nextId("act")
        nodes << [id: initId, kind: "action", type: "setLevel", label: "Initial Level ${startLvl}%", config: [deviceIds: dimmers, level: startLvl]]
        edges << [from: prevId, to: initId, port: "next"]

        String repId = nextId("act")
        String wtId = nextId("wait")
        nodes << [
            id    : repId,
            kind  : "action",
            type  : "repeatAction",
            label : "Transition Ramp (${steps} steps)",
            config: [
                hours        : 0,
                minutes      : (int) (intervalSec / 60),
                seconds      : (intervalSec % 60),
                maxIterations: steps,
                action       : [type: "adjustLevel", config: [deviceIds: dimmers, delta: stepDelta]]
            ]
        ]
        nodes << [id: wtId, kind: "wait", type: "delay", label: "Wait ${formatDurationCompact(totalSec)} for Ramp", config: [hours: (int) (totalSec / 3600), minutes: (int) ((totalSec % 3600) / 60), seconds: (totalSec % 60)]]
        edges << [from: initId, to: repId, port: "next"]
        edges << [from: repId, to: wtId, port: "next"]
        prevId = wtId
    } else {
        String wtId = nextId("wait")
        nodes << [id: wtId, kind: "wait", type: "delay", label: "Transition ${formatDurationCompact(totalSec)}", config: [hours: (int) (totalSec / 3600), minutes: (int) ((totalSec % 3600) / 60), seconds: (totalSec % 60)]]
        edges << [from: prevId, to: wtId, port: "next"]
        prevId = wtId
    }

    if (!endSceneDevs.isEmpty()) {
        String eId = nextId("act")
        nodes << [id: eId, kind: "action", type: "turnOn", label: "Activate End Scene: ${brSummarizeDevs(endSceneDevs, devLabels)}", config: [deviceIds: endSceneDevs]]
        edges << [from: prevId, to: eId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Scene Transition",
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
// 4. HUBITAT SAFETY MONITOR — BUILT-IN RULES IMPORTER (Native — HSM Main App)
// ============================================================================

Map translateHsmBuiltInStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Hubitat Safety Monitor #${sourceAppId}")

    Set<Long> contactIntrusion = new LinkedHashSet<Long>()
    Set<Long> motionIntrusion = new LinkedHashSet<Long>()
    ["contactSensors", "contactAway", "contactHome", "contactNight", "intrusionContacts"].each { String k ->
        if (devIdsMap[k] != null) contactIntrusion.addAll(devIdsMap[k])
    }
    ["motionSensors", "motionAway", "motionHome", "motionNight", "intrusionMotions"].each { String k ->
        if (devIdsMap[k] != null) motionIntrusion.addAll(devIdsMap[k])
    }
    List<Long> smokeDevs = devIdsMap["smoke"] ?: devIdsMap["smokeSensors"] ?: []
    List<Long> coDevs = devIdsMap["carbonMonoxide"] ?: devIdsMap["coSensors"] ?: []
    List<Long> waterDevs = devIdsMap["water"] ?: devIdsMap["waterSensors"] ?: []

    List<Long> sirens = devIdsMap["siren"] ?: devIdsMap["sirens"] ?: devIdsMap["alarm"] ?: []
    List<Long> valves = devIdsMap["valve"] ?: devIdsMap["valves"] ?: devIdsMap["waterValves"] ?: []
    List<Long> alertLights = devIdsMap["lights"] ?: devIdsMap["alertLights"] ?: devIdsMap["flashLights"] ?: []
    List<Long> notifyDevs = devIdsMap["sendPushMessage"] ?: devIdsMap["notifyDevices"] ?: devIdsMap["notificationDevice"] ?: []
    List<Long> speakDevs = devIdsMap["speaker"] ?: devIdsMap["speechDevices"] ?: []

    if (contactIntrusion.isEmpty() && motionIntrusion.isEmpty() && smokeDevs.isEmpty() && coDevs.isEmpty() && waterDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Hubitat Safety Monitor '${cleanName}' (#${sourceAppId}) has no built-in intrusion, smoke, CO, or water sensors configured."]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String alertMsg = (valMap.message ?: valMap.intrusionMsg ?: "HSM Alert: %device% is %value% at %time%").toString()
    int entryDelaySec = Math.max(brParseInt(valMap.intrusionDelay ?: valMap.delayAway ?: valMap.entryDelay, 0), 0)

    if (devIdsMap["keypads"] != null && !devIdsMap["keypads"].isEmpty()) {
        warnings << "Not 100% identical: HSM hardware security keypad beeps/PIN arming in '${cleanName}' remain managed by the Keypad driver. Closest match applied: Imported all intrusion/safety triggers, entry delays, sirens, valves, light alerts, and notifications."
    }

    // Build shared Alert Action chain
    List<String> alertChainIds = []
    Closure<String> addAlertStep = { Map n ->
        n.id = nextId("act")
        nodes << n
        if (!alertChainIds.isEmpty()) {
            edges << [from: alertChainIds.last(), to: (n.id as String), port: "next"]
        }
        alertChainIds << (n.id as String)
        return n.id as String
    }

    if (!sirens.isEmpty()) {
        addAlertStep([kind: "action", type: "controlSiren", label: "Sound Siren: ${brSummarizeDevs(sirens, devLabels)}", config: [deviceIds: sirens, command: "both"]])
    }
    if (!alertLights.isEmpty()) {
        addAlertStep([kind: "action", type: "captureDevices", label: "Capture Pre-Alert Lights", config: [deviceIds: alertLights, slot: "hsm_pre_alert"]])
        addAlertStep([kind: "action", type: "turnOn", label: "Alert Lights On: ${brSummarizeDevs(alertLights, devLabels)}", config: [deviceIds: alertLights]])
    }
    if (!notifyDevs.isEmpty()) {
        addAlertStep([kind: "action", type: "sendNotification", label: "Send HSM Alert", config: [deviceIds: notifyDevs, message: alertMsg]])
    }
    if (!speakDevs.isEmpty()) {
        addAlertStep([kind: "action", type: "speak", label: "Speak HSM Alert", config: [deviceIds: speakDevs, message: alertMsg]])
    }
    if (alertChainIds.isEmpty()) {
        addAlertStep([kind: "action", type: "logMessage", label: "Log HSM Alert", config: [level: "warn", message: alertMsg]])
    }
    String alertHeadId = alertChainIds[0]

    // Intrusion branch (gated by HSM Armed state + optional cancelable entry delay)
    List<String> intrusionTrigIds = []
    if (!contactIntrusion.isEmpty()) {
        String tid = nextId("trig")
        List<Long> cList = new ArrayList<Long>(contactIntrusion)
        nodes << [id: tid, kind: "trigger", type: "contact", label: "Intrusion Contact: ${brSummarizeDevs(cList, devLabels)}", config: [deviceIds: cList, event: "open", matchMode: "any", staysSeconds: 0]]
        intrusionTrigIds << tid
    }
    if (!motionIntrusion.isEmpty()) {
        String tid = nextId("trig")
        List<Long> mList = new ArrayList<Long>(motionIntrusion)
        nodes << [id: tid, kind: "trigger", type: "motion", label: "Intrusion Motion: ${brSummarizeDevs(mList, devLabels)}", config: [deviceIds: mList, event: "active", matchMode: "any", staysSeconds: 0]]
        intrusionTrigIds << tid
    }
    if (!intrusionTrigIds.isEmpty()) {
        String decId = nextId("dec")
        nodes << [
            id    : decId,
            kind  : "decision",
            type  : "ifElse",
            label : "HSM Armed?",
            config: [
                hasElse : false,
                branches: [
                    [
                        port      : "b0",
                        label     : "Armed",
                        operator  : "any",
                        conditions: [
                            [id: nextId("c"), type: "hsmStatus", config: [statuses: ["armedAway", "armedHome", "armedNight"]]]
                        ]
                    ]
                ]
            ]
        ]
        intrusionTrigIds.each { String tid -> edges << [from: tid, to: decId, port: "next"] }

        if (entryDelaySec > 0) {
            String dlyId = nextId("wait")
            String recheckId = nextId("dec")
            nodes << [id: dlyId, kind: "wait", type: "delay", label: "Entry Delay (${formatDurationCompact(entryDelaySec)})", config: [hours: 0, minutes: (int) (entryDelaySec / 60), seconds: (entryDelaySec % 60)]]
            nodes << [
                id    : recheckId,
                kind  : "decision",
                type  : "ifElse",
                label : "Still Armed?",
                config: [
                    hasElse : false,
                    branches: [
                        [port: "b0", label: "Still Armed", operator: "any", conditions: [[id: nextId("c"), type: "hsmStatus", config: [statuses: ["armedAway", "armedHome", "armedNight"]]]]]
                    ]
                ]
            ]
            edges << [from: decId, to: dlyId, port: "b0"]
            edges << [from: dlyId, to: recheckId, port: "next"]
            edges << [from: recheckId, to: alertHeadId, port: "b0"]
        } else {
            edges << [from: decId, to: alertHeadId, port: "b0"]
        }
    }

    // 24/7 Safety Sensors (Smoke, CO, Water + Valve Shutoff)
    if (!smokeDevs.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "smoke", label: "Smoke Detected: ${brSummarizeDevs(smokeDevs, devLabels)}", config: [deviceIds: smokeDevs, event: "detected", matchMode: "any", staysSeconds: 0]]
        edges << [from: tid, to: alertHeadId, port: "next"]
    }
    if (!coDevs.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "carbonMonoxide", label: "CO Detected: ${brSummarizeDevs(coDevs, devLabels)}", config: [deviceIds: coDevs, event: "detected", matchMode: "any", staysSeconds: 0]]
        edges << [from: tid, to: alertHeadId, port: "next"]
    }
    if (!waterDevs.isEmpty()) {
        String tid = nextId("trig")
        nodes << [id: tid, kind: "trigger", type: "water", label: "Water Wet: ${brSummarizeDevs(waterDevs, devLabels)}", config: [deviceIds: waterDevs, event: "wet", matchMode: "any", staysSeconds: 0]]
        if (!valves.isEmpty()) {
            String vId = nextId("act")
            nodes << [id: vId, kind: "action", type: "controlValve", label: "Close Water Valve: ${brSummarizeDevs(valves, devLabels)}", config: [deviceIds: valves, command: "close"]]
            edges << [from: tid, to: vId, port: "next"]
            edges << [from: vId, to: alertHeadId, port: "next"]
        } else {
            edges << [from: tid, to: alertHeadId, port: "next"]
        }
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Hubitat Safety Monitor",
            retriggerMode     : "parallel",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: false, operator: "all", cancelPendingOnFalse: false, conditions: []],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 5. POWER AND ENERGY MANAGER IMPORTER (Native — Load Shedding & Auto-Off)
// ============================================================================

Map translatePowerEnergyManagerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.appLabel ?: valMap.origLabel ?: valMap.name ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Power Manager #${sourceAppId}")

    List<Long> meterDevs = devIdsMap["powerMeter"] ?: devIdsMap["powerMeters"] ?: devIdsMap["meters"] ?: devIdsMap["energyMeter"] ?: devIdsMap["meter"] ?: []
    List<Long> shedSwitches = devIdsMap["shedDevices"] ?: devIdsMap["switches"] ?: devIdsMap["devices"] ?: devIdsMap["offDevices"] ?: []
    List<Long> notifyDevs = devIdsMap["notifyDevices"] ?: devIdsMap["sendPushMessage"] ?: devIdsMap["notificationDevice"] ?: []

    if (shedSwitches.isEmpty() && !meterDevs.isEmpty()) shedSwitches = meterDevs
    if (meterDevs.isEmpty() && !shedSwitches.isEmpty()) meterDevs = shedSwitches

    if (shedSwitches.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Power and Energy Manager '${cleanName}' (#${sourceAppId}) has no target switch or meter devices selected."]
    }

    int maxWatts = brParseInt(valMap.maxPower ?: valMap.powerThreshold ?: valMap.highThreshold ?: valMap.watts, 0)
    int maxEnergy = brParseInt(valMap.maxEnergy ?: valMap.energyThreshold ?: valMap.kwhLimit, 0)
    int maxOnMin = brParseInt(valMap.maxDuration ?: valMap.maxOnTime ?: valMap.autoOffMinutes ?: valMap.durationMinutes, 0)
    int staysSec = Math.max(brParseInt(valMap.staysSeconds ?: valMap.aboveSeconds, 0) + (brParseInt(valMap.staysMinutes ?: valMap.aboveMinutes, 0) * 60), 0)
    int restoreWatts = brParseInt(valMap.restorePower ?: valMap.lowThreshold ?: valMap.recoveryThreshold, 0)
    int restoreMin = Math.max(brParseInt(valMap.restoreMinutes ?: valMap.belowMinutes, 5), 1)
    Boolean autoRestore = brParseBool(valMap.restoreWhenBelow ?: valMap.autoRestore, restoreWatts > 0)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<String> trigIds = []
    if (maxWatts > 0 || (maxEnergy <= 0 && maxOnMin <= 0)) {
        int thrW = maxWatts > 0 ? maxWatts : 1500
        String tPowId = nextId("trig")
        nodes << [
            id    : tPowId,
            kind  : "trigger",
            type  : "power",
            label : "Power > ${thrW}W: ${brSummarizeDevs(meterDevs, devLabels)}",
            config: [deviceIds: meterDevs, operator: "gt", value: thrW, staysSeconds: staysSec]
        ]
        trigIds << tPowId
    }
    if (maxEnergy > 0) {
        String tEnId = nextId("trig")
        nodes << [
            id    : tEnId,
            kind  : "trigger",
            type  : "energy",
            label : "Energy > ${maxEnergy} kWh: ${brSummarizeDevs(meterDevs, devLabels)}",
            config: [deviceIds: meterDevs, operator: "gt", value: maxEnergy, staysSeconds: 0]
        ]
        trigIds << tEnId
    }
    if (maxOnMin > 0) {
        String tDurId = nextId("trig")
        nodes << [
            id    : tDurId,
            kind  : "trigger",
            type  : "switch",
            label : "On >= ${maxOnMin}m: ${brSummarizeDevs(shedSwitches, devLabels)}",
            config: [deviceIds: shedSwitches, event: "on", matchMode: "any", staysSeconds: maxOnMin * 60]
        ]
        trigIds << tDurId
    }

    String offId = nextId("act")
    nodes << [id: offId, kind: "action", type: "turnOff", label: "Shed / Turn Off: ${brSummarizeDevs(shedSwitches, devLabels)}", config: [deviceIds: shedSwitches]]
    trigIds.each { String tid -> edges << [from: tid, to: offId, port: "next"] }
    String tailId = offId

    if (!notifyDevs.isEmpty()) {
        String nId = nextId("act")
        String msg = (valMap.message ?: "Power Manager '${cleanName}': Turned off ${brSummarizeDevs(shedSwitches, devLabels)} (%device% = %value%)").toString()
        nodes << [id: nId, kind: "action", type: "sendNotification", label: "Notify Load Shed", config: [deviceIds: notifyDevs, message: msg]]
        edges << [from: tailId, to: nId, port: "next"]
        tailId = nId
    }

    if (autoRestore && restoreWatts > 0) {
        String wId = nextId("wait")
        String onId = nextId("act")
        nodes << [
            id    : wId,
            kind  : "wait",
            type  : "waitForConditions",
            label : "Wait Power <= ${restoreWatts}W (${restoreMin}m)",
            config: [
                operator      : "all",
                staysSeconds  : restoreMin * 60,
                timeoutSeconds: 0,
                conditions    : [
                    [id: nextId("c"), type: "power", config: [deviceIds: meterDevs, operator: "lte", value: restoreWatts, matchMode: "all"]]
                ]
            ]
        ]
        nodes << [id: onId, kind: "action", type: "turnOn", label: "Restore Load: ${brSummarizeDevs(shedSwitches, devLabels)}", config: [deviceIds: shedSwitches]]
        edges << [from: tailId, to: wId, port: "next"]
        edges << [from: wId, to: onId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Power and Energy Manager",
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

// ============================================================================
// 6. BATHROOM / SMARTER HUMIDITY FAN IMPORTER (Community — Smarter Humidity Fan)
// ============================================================================

Map translateSmarterHumidityFanStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Smarter Humidity Fan #${sourceAppId}")

    List<Long> humSensors = devIdsMap["humiditySensor"] ?: devIdsMap["sensor"] ?: devIdsMap["humiditySensors"] ?: []
    List<Long> baseSensors = devIdsMap["compareSensor"] ?: devIdsMap["baselineSensor"] ?: devIdsMap["refSensor"] ?: []
    List<Long> fanDevs = devIdsMap["fanSwitch"] ?: devIdsMap["fan"] ?: devIdsMap["switches"] ?: devIdsMap["exhaustFan"] ?: []

    if (humSensors.isEmpty() || fanDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Smarter Humidity Fan '${cleanName}' (#${sourceAppId}) requires both a humidity sensor and a fan switch."]
    }

    int highPct = brParseInt(valMap.highThreshold ?: valMap.maxHumidity ?: valMap.humidityHigh, 65)
    int lowPct = brParseInt(valMap.lowThreshold ?: valMap.minHumidity ?: valMap.humidityLow, Math.max(highPct - 8, 50))
    int deltaOverBase = brParseInt(valMap.humidityDelta ?: valMap.baselineOffset ?: valMap.deltaThreshold, 10)
    int maxRunMin = Math.max(brParseInt(valMap.maxRunTime ?: valMap.autoOffMinutes ?: valMap.maxRuntime, 45), 5)

    List<Map> nodes = []
    List<Map> edges = []
    List<Map> localVars = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String onId = nextId("act")
    String waitDropId = nextId("wait")
    String offId = nextId("act")

    if (!baseSensors.isEmpty()) {
        Long baseId = baseSensors[0]
        localVars << [name: "targetHumidity", type: "number", initialValue: highPct]
        localVars << [name: "roomHumidity", type: "number", initialValue: lowPct]

        String trigChgId = nextId("trig")
        String capBaseId = nextId("act")
        String addDeltaId = nextId("act")
        String capRoomId = nextId("act")
        String decId = nextId("dec")

        nodes << [id: trigChgId, kind: "trigger", type: "humidity", label: "Humidity Changed: ${brSummarizeDevs(humSensors, devLabels)}", config: [deviceIds: humSensors, operator: "changes", value: 0]]
        nodes << [id: capBaseId, kind: "action", type: "setVariable", label: "Read Baseline Humidity", config: [scope: "local", varName: "targetHumidity", operation: "fromDevice", sourceDeviceId: baseId, sourceAttribute: "humidity"]]
        nodes << [id: addDeltaId, kind: "action", type: "setVariable", label: "Add +${deltaOverBase}% Offset", config: [scope: "local", varName: "targetHumidity", operation: "add", value: deltaOverBase.toString()]]
        nodes << [id: capRoomId, kind: "action", type: "setVariable", label: "Read Bathroom Humidity", config: [scope: "local", varName: "roomHumidity", operation: "fromDevice", sourceDeviceId: humSensors[0], sourceAttribute: "humidity"]]
        nodes << [
            id    : decId,
            kind  : "decision",
            type  : "ifElse",
            label : "Above Baseline + ${deltaOverBase}% or >= ${highPct}%?",
            config: [
                hasElse : false,
                branches: [
                    [
                        port      : "b0",
                        label     : "Humid",
                        operator  : "any",
                        conditions: [
                            [id: nextId("c"), type: "variable", config: [scope: "local", varName: "roomHumidity", operator: "gte", compareSource: "variable", compareScope: "local", compareVarName: "targetHumidity"]],
                            [id: nextId("c"), type: "humidity", config: [deviceIds: humSensors, operator: "gte", value: highPct, matchMode: "any"]]
                        ]
                    ]
                ]
            ]
        ]
        edges << [from: trigChgId, to: capBaseId, port: "next"]
        edges << [from: capBaseId, to: addDeltaId, port: "next"]
        edges << [from: addDeltaId, to: capRoomId, port: "next"]
        edges << [from: capRoomId, to: decId, port: "next"]
        edges << [from: decId, to: onId, port: "b0"]
    } else {
        String trigHiId = nextId("trig")
        nodes << [id: trigHiId, kind: "trigger", type: "humidity", label: "Humidity >= ${highPct}%: ${brSummarizeDevs(humSensors, devLabels)}", config: [deviceIds: humSensors, operator: "gte", value: highPct, staysSeconds: 0]]
        edges << [from: trigHiId, to: onId, port: "next"]
    }

    nodes << [id: onId, kind: "action", type: "turnOn", label: "Fan On: ${brSummarizeDevs(fanDevs, devLabels)}", config: [deviceIds: fanDevs]]
    nodes << [
        id    : waitDropId,
        kind  : "wait",
        type  : "waitForConditions",
        label : "Wait Humidity <= ${lowPct}% (Max ${maxRunMin}m)",
        config: [
            operator      : "all",
            staysSeconds  : 60,
            timeoutSeconds: maxRunMin * 60,
            conditions    : [
                [id: nextId("c"), type: "humidity", config: [deviceIds: humSensors, operator: "lte", value: lowPct, matchMode: "all"]]
            ]
        ]
    ]
    nodes << [id: offId, kind: "action", type: "turnOff", label: "Fan Off: ${brSummarizeDevs(fanDevs, devLabels)}", config: [deviceIds: fanDevs]]
    edges << [from: onId, to: waitDropId, port: "next"]
    edges << [from: waitDropId, to: offId, port: "next"]

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Smarter Humidity Fan",
            retriggerMode     : "ignore",
            logging           : ["triggers", "actions"],
            localVariables    : localVars,
            requiredExpression: [enabled: !reqConds.isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 7. CIRCADIAN / ADAPTIVE DAYLIGHT IMPORTER (Community — Circadian Daylight)
// ============================================================================

Map translateCircadianDaylightStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Circadian Daylight #${sourceAppId}")

    Set<Long> bulbSet = new LinkedHashSet<Long>()
    ["ctBulbs", "colorTempBulbs", "bulbs", "dimmers", "lights", "colorBulbs"].each { String k ->
        if (devIdsMap[k] != null) bulbSet.addAll(devIdsMap[k])
    }
    List<Long> targetBulbs = new ArrayList<Long>(bulbSet)
    if (targetBulbs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Circadian Daylight '${cleanName}' (#${sourceAppId}) has no color-temperature or dimmer lights selected."]
    }

    int minCt = Math.min(Math.max(brParseInt(valMap.minCT ?: valMap.warmCT ?: valMap.nightCT, 2700), 1800), 6500)
    int maxCt = Math.min(Math.max(brParseInt(valMap.maxCT ?: valMap.coolCT ?: valMap.dayCT, 5500), minCt), 7500)
    Boolean adjustBri = brParseBool(valMap.dynamicBrightness ?: valMap.adjustBrightness, false)
    int minLvl = Math.min(Math.max(brParseInt(valMap.minBrightness ?: valMap.minLevel, 30), 1), 100)
    int maxLvl = Math.min(Math.max(brParseInt(valMap.maxBrightness ?: valMap.maxLevel, 100), minLvl), 100)
    int refreshMin = Math.min(Math.max(brParseInt(valMap.updateInterval ?: valMap.intervalMinutes, 5), 1), 60)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String tPerId = nextId("trig")
    String tOnId = nextId("trig")
    String actCircId = nextId("act")

    nodes << [id: tPerId, kind: "trigger", type: "periodic", label: "Every ${refreshMin} Minutes", config: [mode: "interval", everyValue: refreshMin, everyUnit: "minutes"]]
    nodes << [id: tOnId, kind: "trigger", type: "switch", label: "Lights Turned On: ${brSummarizeDevs(targetBulbs, devLabels)}", config: [deviceIds: targetBulbs, event: "on", matchMode: "any", staysSeconds: 0]]

    Map circCfg = [
        deviceIds       : targetBulbs,
        minCT           : minCt,
        maxCT           : maxCt,
        adjustBrightness: adjustBri,
        minLevel        : minLvl,
        maxLevel        : maxLvl,
        onlyWhenOn      : true
    ]
    nodes << [id: actCircId, kind: "action", type: "setCircadianCT", label: "Parabolic Solar CT (${minCt}K..${maxCt}K)", config: circCfg]
    edges << [from: tPerId, to: actCircId, port: "next"]
    edges << [from: tOnId, to: actCircId, port: "next"]

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    reqConds << [id: nextId("c"), type: "switch", config: [deviceIds: targetBulbs, state: "on", matchMode: "any"]]

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Circadian Daylight",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [enabled: true, operator: "all", cancelPendingOnFalse: false, conditions: reqConds],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 8. COMBINED PRESENCE IMPORTER (Community — Combined Presence / Presence Governor)
// ============================================================================

Map translateCombinedPresenceStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Combined Presence #${sourceAppId}")

    Set<Long> inputSet = new LinkedHashSet<Long>()
    ["presenceSensors", "wifiSensors", "gpsSensors", "fobSensors", "inputs", "inputSensors"].each { String k ->
        if (devIdsMap[k] != null) inputSet.addAll(devIdsMap[k])
    }
    List<Long> outDevs = devIdsMap["outputDevice"] ?: devIdsMap["outputSensor"] ?: devIdsMap["virtualPresence"] ?: devIdsMap["combinedSensor"] ?: []
    if (!outDevs.isEmpty()) inputSet.removeAll(outDevs)

    List<Long> inDevs = new ArrayList<Long>(inputSet)
    if (inDevs.isEmpty() || outDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Combined Presence '${cleanName}' (#${sourceAppId}) requires input presence sensors and an output virtual presence device."]
    }

    int depDelaySec = Math.max(brParseInt(valMap.departureDelay ?: valMap.delayMinutes ?: 0, 0) * 60 + brParseInt(valMap.delaySeconds ?: 0, 0), 0)
    Boolean requireAllArrive = brParseBool(valMap.requireAllForArrival ?: valMap.allArrive, false)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String tArrId = nextId("trig")
    String actArrId = nextId("act")
    nodes << [
        id    : tArrId,
        kind  : "trigger",
        type  : "presence",
        label : "Arrived: ${brSummarizeDevs(inDevs, devLabels)}",
        config: [deviceIds: inDevs, event: "present", matchMode: requireAllArrive ? "all" : "any", staysSeconds: 0]
    ]
    nodes << [
        id    : actArrId,
        kind  : "action",
        type  : "customCommand",
        label : "Mark Present: ${brSummarizeDevs(outDevs, devLabels)}",
        config: [deviceIds: outDevs, command: "arrived", parameters: []]
    ]
    edges << [from: tArrId, to: actArrId, port: "next"]

    String tDepId = nextId("trig")
    String actDepId = nextId("act")
    nodes << [
        id    : tDepId,
        kind  : "trigger",
        type  : "presence",
        label : "All Departed: ${brSummarizeDevs(inDevs, devLabels)}",
        config: [deviceIds: inDevs, event: "not present", matchMode: "all", staysSeconds: depDelaySec]
    ]
    nodes << [
        id    : actDepId,
        kind  : "action",
        type  : "customCommand",
        label : "Mark Not Present: ${brSummarizeDevs(outDevs, devLabels)}",
        config: [deviceIds: outDevs, command: "departed", parameters: []]
    ]
    edges << [from: tDepId, to: actDepId, port: "next"]

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Combined Presence",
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

// ============================================================================
// 9. VACATION LIGHTING SIMULATOR IMPORTER (Community — Vacation Lighting)
// ============================================================================

Map translateVacationLightingStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Vacation Lighting #${sourceAppId}")

    List<Long> simLights = devIdsMap["switches"] ?: devIdsMap["lights"] ?: devIdsMap["vacationLights"] ?: devIdsMap["dimmers"] ?: []
    List<Long> anchorLights = devIdsMap["anchorLights"] ?: devIdsMap["alwaysOnSwitches"] ?: []
    if (simLights.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Vacation Lighting '${cleanName}' (#${sourceAppId}) has no target lights selected."]
    }

    int freqMin = Math.max(brParseInt(valMap.frequencyMinutes ?: valMap.interval ?: valMap.cycleMinutes, 30), 5)
    int jitterMin = Math.min(Math.max(brParseInt(valMap.randomJitterMinutes ?: valMap.jitterMinutes ?: valMap.randomOffset, Math.min(5, (int) (freqMin / 3))), 0), 30)
    int pickCount = Math.min(Math.max(brParseInt(valMap.numberOfActiveLights ?: valMap.numLights ?: valMap.activeLights, Math.min(2, simLights.size())), 1), simLights.size())
    String endClock = brNormalizeHHmm((valMap.endTime ?: "23:00").toString(), "23:00")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String tSunId = nextId("trig")
    nodes << [id: tSunId, kind: "trigger", type: "sunriseSunset", label: "At Sunset", config: [anchor: "sunset", offsetMinutes: brParseInt(valMap.startOffset, 0)]]

    String prevId = tSunId
    if (!anchorLights.isEmpty()) {
        String ancOnId = nextId("act")
        nodes << [id: ancOnId, kind: "action", type: "turnOn", label: "Anchor Lights On: ${brSummarizeDevs(anchorLights, devLabels)}", config: [deviceIds: anchorLights]]
        edges << [from: prevId, to: ancOnId, port: "next"]
        prevId = ancOnId
    }

    String repId = nextId("act")
    String waitEndId = nextId("wait")
    String allOffId = nextId("act")
    List<Long> allCleanupDevs = new ArrayList<Long>(new LinkedHashSet<Long>(simLights + anchorLights))
    Map togCfg = [deviceIds: simLights]
    if (pickCount < simLights.size()) togCfg.randomPickCount = pickCount
    nodes << [
        id    : repId,
        kind  : "action",
        type  : "repeatAction",
        label : "Cycle Vacation Lights (${freqMin}m \u00b1 ${jitterMin}m)",
        config: [
            hours              : (int) (freqMin / 60),
            minutes            : (freqMin % 60),
            seconds            : 0,
            randomJitterSeconds: (jitterMin * 60),
            maxIterations      : 0,
            action             : [type: "toggle", config: togCfg],
            stopWhen           : [
                operator  : "all",
                conditions: [
                    [id: nextId("c"), type: "timeBetween", config: [startType: "clock", startTime: endClock, endType: "sunrise", endOffsetMinutes: 0]]
                ]
            ]
        ]
    ]
    nodes << [id: waitEndId, kind: "wait", type: "waitUntilTime", label: "Wait Until ${endClock}", config: [timeType: "clock", time: endClock, offsetMinutes: 0]]
    nodes << [id: allOffId, kind: "action", type: "turnOff", label: "End-of-Evening Off: ${brSummarizeDevs(allCleanupDevs, devLabels)}", config: [deviceIds: allCleanupDevs]]
    edges << [from: prevId, to: repId, port: "next"]
    edges << [from: repId, to: waitEndId, port: "next"]
    edges << [from: waitEndId, to: allOffId, port: "next"]

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    if (reqConds.every { it.type != "timeBetween" }) {
        reqConds << [id: nextId("c"), type: "timeBetween", config: [startType: "sunset", startOffsetMinutes: brParseInt(valMap.startOffset, 0), endType: "clock", endTime: endClock]]
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Vacation Lighting Simulator",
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
// 10. ADVANCED BUTTON CONTROLLER (ABC) IMPORTER (Community — stephack ABC)
// ============================================================================

Map translateAbcButtonControllerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "ABC Button Mapping #${sourceAppId}")

    List<Long> btnDevs = devIdsMap["buttonDevice"] ?: devIdsMap["buttons"] ?: devIdsMap["button"] ?: devIdsMap["btnDevice"] ?: []
    if (btnDevs.isEmpty()) {
        devIdsMap.each { String k, List<Long> ids ->
            if (btnDevs.isEmpty() && k.toLowerCase().contains("button") && ids != null && !ids.isEmpty()) {
                btnDevs = ids
            }
        }
    }
    if (btnDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Advanced Button Controller '${cleanName}' (#${sourceAppId}) has no button device selected."]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    int maxBtns = Math.min(Math.max(brParseInt(valMap.buttonCount ?: valMap.numButtons, 12), 4), 24)
    List<String> gestures = ["pushed", "held", "doubleTapped", "released"]
    Set<Integer> stopRampBtns = new LinkedHashSet<Integer>()
    Map<Integer, List<Long>> rampDevsByBtn = [:]

    for (int bNum = 1; bNum <= maxBtns; bNum++) {
        gestures.each { String gest ->
            String sfx = "_${gest}_${bNum}"
            String altSfx = "_${bNum}_${gest}"
            Closure<List<Long>> pickDevs = { List<String> prefixes ->
                Set<Long> out = new LinkedHashSet<Long>()
                prefixes.each { String p ->
                    [p + sfx, p + altSfx, "${p}${bNum}_${gest}"].each { String candKey ->
                        if (devIdsMap[candKey] != null) out.addAll(devIdsMap[candKey])
                    }
                }
                return new ArrayList<Long>(out)
            }
            Closure<Object> pickVal = { List<String> prefixes ->
                for (String p : prefixes) {
                    for (String candKey : [p + sfx, p + altSfx, "${p}${bNum}_${gest}"]) {
                        if (valMap[candKey] != null && valMap[candKey].toString().trim() != "") return valMap[candKey]
                    }
                }
                return null
            }

            List<Map> stepSpecs = []
            List<Long> togLights = pickDevs(["lights", "toggleLights", "switchesToToggle"])
            if (!togLights.isEmpty()) stepSpecs << [type: "toggle", label: "Toggle: ${brSummarizeDevs(togLights, devLabels)}", config: [deviceIds: togLights]]

            List<Long> onLights = pickDevs(["lightOn", "lightsOn", "switchesToTurnOn", "turnOn"])
            if (!onLights.isEmpty()) stepSpecs << [type: "turnOn", label: "Turn On: ${brSummarizeDevs(onLights, devLabels)}", config: [deviceIds: onLights]]

            List<Long> offLights = pickDevs(["lightOff", "lightsOff", "switchesToTurnOff", "turnOff"])
            if (!offLights.isEmpty()) stepSpecs << [type: "turnOff", label: "Turn Off: ${brSummarizeDevs(offLights, devLabels)}", config: [deviceIds: offLights]]

            List<Long> setDims = pickDevs(["dimmers_toSet", "lightDim", "dimmers", "setLevel"])
            if (!setDims.isEmpty()) {
                int lvl = Math.min(Math.max(brParseInt(pickVal(["valLight", "dimLevel", "level"]), 100), 0), 100)
                stepSpecs << [type: "setLevel", label: "Set Level ${lvl}%: ${brSummarizeDevs(setDims, devLabels)}", config: [deviceIds: setDims, level: lvl]]
            }

            List<Long> dimPlus = pickDevs(["dimPlus", "brighten", "levelUp"])
            if (!dimPlus.isEmpty()) {
                int deltaUp = Math.min(Math.max(brParseInt(pickVal(["valDimPlus", "dimStep", "step"]), 15), 1), 100)
                stepSpecs << [type: "adjustLevel", label: "Brighten +${deltaUp}%: ${brSummarizeDevs(dimPlus, devLabels)}", config: [deviceIds: dimPlus, delta: deltaUp]]
            }

            List<Long> dimMinus = pickDevs(["dimMinus", "dimDown", "levelDown"])
            if (!dimMinus.isEmpty()) {
                int deltaDn = Math.min(Math.max(brParseInt(pickVal(["valDimMinus", "dimStep", "step"]), 15), 1), 100)
                stepSpecs << [type: "adjustLevel", label: "Dim -${deltaDn}%: ${brSummarizeDevs(dimMinus, devLabels)}", config: [deviceIds: dimMinus, delta: -deltaDn]]
            }

            List<Long> rampUp = pickDevs(["rampUp", "startLevelUp"])
            if (!rampUp.isEmpty()) {
                stepSpecs << [type: "startLevelChange", label: "Ramp Up: ${brSummarizeDevs(rampUp, devLabels)}", config: [deviceIds: rampUp, direction: "up"]]
                stopRampBtns << bNum
                rampDevsByBtn[bNum] = rampUp
            }
            List<Long> rampDown = pickDevs(["rampDown", "startLevelDown"])
            if (!rampDown.isEmpty()) {
                stepSpecs << [type: "startLevelChange", label: "Ramp Down: ${brSummarizeDevs(rampDown, devLabels)}", config: [deviceIds: rampDown, direction: "down"]]
                stopRampBtns << bNum
                rampDevsByBtn[bNum] = ((rampDevsByBtn[bNum] ?: []) + rampDown).unique()
            }
            List<Long> stopRamp = pickDevs(["stopRamp", "stopLevel"])
            if (gest == "released" && stopRamp.isEmpty() && stopRampBtns.contains(bNum)) {
                stopRamp = rampDevsByBtn[bNum] ?: []
            }
            if (!stopRamp.isEmpty()) {
                stepSpecs << [type: "stopLevelChange", label: "Stop Level Ramp: ${brSummarizeDevs(stopRamp, devLabels)}", config: [deviceIds: stopRamp]]
            }

            List<Long> ctDevs = pickDevs(["colourTemp", "colorTemp", "ctLights"])
            if (!ctDevs.isEmpty()) {
                int ctK = Math.min(Math.max(brParseInt(pickVal(["valColourTemp", "valColorTemp", "ct"]), 2700), 1800), 7500)
                int ctLvl = brParseInt(pickVal(["valColourTempLevel", "valLight"]), 100)
                stepSpecs << [type: "setColorTemperature", label: "Set CT ${ctK}K: ${brSummarizeDevs(ctDevs, devLabels)}", config: [deviceIds: ctDevs, colorTemperature: ctK, level: ctLvl]]
            }

            List<Long> colDevs = pickDevs(["colour", "color", "colorLights"])
            if (!colDevs.isEmpty()) {
                int hueV = Math.min(Math.max(brParseInt(pickVal(["valHue", "hue"]), 0), 0), 100)
                int satV = Math.min(Math.max(brParseInt(pickVal(["valSat", "saturation"]), 100), 0), 100)
                int colLvl = Math.min(Math.max(brParseInt(pickVal(["valColLevel", "valLight", "level"]), 100), 1), 100)
                stepSpecs << [type: "setColor", label: "Set Color (H:${hueV}, S:${satV}): ${brSummarizeDevs(colDevs, devLabels)}", config: [deviceIds: colDevs, mode: "custom", hue: hueV, saturation: satV, level: colLvl]]
            }

            List<Long> fanDevs = pickDevs(["fans", "fanAdjust", "fanSpeed"])
            if (!fanDevs.isEmpty()) {
                String spd = (pickVal(["valFanSpeed", "fanSet"]) ?: "cycleSpeed").toString()
                stepSpecs << [type: "setFanSpeed", label: "Fan (${spd}): ${brSummarizeDevs(fanDevs, devLabels)}", config: [deviceIds: fanDevs, speed: spd]]
            }

            List<Long> lockDevs = pickDevs(["locks", "lock"])
            if (!lockDevs.isEmpty()) {
                Boolean doUnlock = pickVal(["unlock"]) != null ? brParseBool(pickVal(["unlock"]), false) : false
                stepSpecs << [type: (doUnlock ? "unlock" : "lock"), label: "${doUnlock ? 'Unlock' : 'Lock'}: ${brSummarizeDevs(lockDevs, devLabels)}", config: [deviceIds: lockDevs]]
            }

            List<Long> shadeDevs = pickDevs(["shades", "blinds"])
            if (!shadeDevs.isEmpty()) {
                Boolean doClose = brParseBool(pickVal(["closeShade"]), false)
                stepSpecs << [type: (doClose ? "closeShade" : "openShade"), label: "${doClose ? 'Close' : 'Open'} Shades: ${brSummarizeDevs(shadeDevs, devLabels)}", config: [deviceIds: shadeDevs]]
            }

            List<Long> spkDevs = pickDevs(["speech", "tts"])
            if (!spkDevs.isEmpty()) {
                String spkMsg = (pickVal(["valSpeech", "speechMsg", "message"]) ?: "Button ${bNum} ${gest}").toString()
                stepSpecs << [type: "speak", label: "Speak Message", config: [deviceIds: spkDevs, message: spkMsg]]
            }

            List<Long> notDevs = pickDevs(["notifications", "notify", "sendPush"])
            if (!notDevs.isEmpty()) {
                String notMsg = (pickVal(["valNotify", "notifyMsg", "message"]) ?: "Button ${bNum} ${gest}").toString()
                stepSpecs << [type: "sendNotification", label: "Send Notification", config: [deviceIds: notDevs, message: notMsg]]
            }

            def modeRaw = pickVal(["mode", "setMode"])
            if (modeRaw != null && modeRaw.toString().trim()) {
                String mName = modeRaw.toString().replace("[", "").replace("]", "").trim()
                if (mName) stepSpecs << [type: "setMode", label: "Set Mode: ${mName}", config: [mode: mName]]
            }

            if (!stepSpecs.isEmpty()) {
                String tId = nextId("trig")
                nodes << [
                    id    : tId,
                    kind  : "trigger",
                    type  : "button",
                    label : "Button ${bNum} ${gest}: ${brSummarizeDevs(btnDevs, devLabels)}",
                    config: [deviceIds: btnDevs, buttonNumber: bNum, action: gest]
                ]
                String prevId = tId
                stepSpecs.each { Map sp ->
                    String aId = nextId("act")
                    nodes << [id: aId, kind: "action", type: sp.type, label: sp.label, config: sp.config]
                    edges << [from: prevId, to: aId, port: "next"]
                    prevId = aId
                }
            }
        }
    }

    if (nodes.isEmpty()) {
        List<Long> fallbackTargets = devIdsMap["lights"] ?: devIdsMap["switches"] ?: devIdsMap["dimmers"] ?: []
        if (!fallbackTargets.isEmpty()) {
            String tId = nextId("trig")
            String aId = nextId("act")
            int bNum = Math.max(brParseInt(valMap.buttonNumber ?: valMap.btnNum, 1), 1)
            String gest = (valMap.buttonAction ?: "pushed").toString()
            if (!(gest in gestures)) gest = "pushed"
            nodes << [id: tId, kind: "trigger", type: "button", label: "Button ${bNum} ${gest}: ${brSummarizeDevs(btnDevs, devLabels)}", config: [deviceIds: btnDevs, buttonNumber: bNum, action: gest]]
            nodes << [id: aId, kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(fallbackTargets, devLabels)}", config: [deviceIds: fallbackTargets]]
            edges << [from: tId, to: aId, port: "next"]
        }
    }

    if (nodes.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Advanced Button Controller '${cleanName}' (#${sourceAppId}) has no button actions configured."]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Advanced Button Controller (ABC)",
            retriggerMode     : "parallel",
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

// ============================================================================
// 11. AUTO OFF / SMART SWITCH TIMER IMPORTER (Community — Auto Off / Timer)
// ============================================================================

Map translateAutoOffTimerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Auto Off Timer #${sourceAppId}")

    Set<Long> swSet = new LinkedHashSet<Long>()
    ["switches", "devices", "switch", "targetSwitches", "autoOffSwitches", "timedSwitches"].each { String k ->
        if (devIdsMap[k] != null) swSet.addAll(devIdsMap[k])
    }
    List<Long> targetSwitches = new ArrayList<Long>(swSet)
    if (targetSwitches.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Auto Off Timer '${cleanName}' (#${sourceAppId}) has no target switches selected."]
    }

    int mins = Math.max(brParseInt(valMap.autoOffMinutes ?: valMap.minutes ?: valMap.delayMinutes ?: valMap.timer ?: valMap.duration ?: valMap.time, 0), 0)
    int secs = Math.max(brParseInt(valMap.autoOffSeconds ?: valMap.seconds ?: valMap.delaySeconds, 0), 0)
    int totalSec = (mins * 60) + secs
    if (totalSec <= 0) totalSec = 300

    Boolean invertMode = brParseBool(valMap.invert ?: valMap.turnOnAfterOff ?: valMap.autoOn, false)
    String trigEvent = invertMode ? "off" : "on"
    String finalActType = invertMode ? "turnOn" : "turnOff"

    List<Long> resetMotions = devIdsMap["motionSensors"] ?: devIdsMap["motions"] ?: devIdsMap["motion"] ?: []
    List<Long> resetContacts = devIdsMap["contactSensors"] ?: devIdsMap["contacts"] ?: devIdsMap["contact"] ?: []
    List<Long> notifyDevs = devIdsMap["notifyDevices"] ?: devIdsMap["sendPushMessage"] ?: devIdsMap["notificationDevices"] ?: []

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    Boolean hasResetSensors = (!resetMotions.isEmpty() || !resetContacts.isEmpty())
    targetSwitches.each { Long swId ->
        String swLbl = brSummarizeDevs([swId], devLabels)
        String tId = nextId("trig")
        String tailId = tId
        if (hasResetSensors) {
            nodes << [
                id    : tId,
                kind  : "trigger",
                type  : "switch",
                label : "${invertMode ? 'Turned Off' : 'Turned On'}: ${swLbl}",
                config: [deviceIds: [swId], event: trigEvent, matchMode: "any", staysSeconds: 0]
            ]
            List<Map> wConds = []
            if (!resetMotions.isEmpty()) {
                wConds << [id: nextId("c"), type: "motion", config: [deviceIds: resetMotions, state: "inactive", matchMode: "all"]]
            }
            if (!resetContacts.isEmpty()) {
                wConds << [id: nextId("c"), type: "contact", config: [deviceIds: resetContacts, state: "closed", matchMode: "all"]]
            }
            String wId = nextId("wait")
            nodes << [
                id    : wId,
                kind  : "wait",
                type  : "waitForConditions",
                label : "Wait Quiet for ${formatDurationCompact(totalSec)}",
                config: [operator: "all", staysSeconds: totalSec, timeoutSeconds: 0, conditions: wConds]
            ]
            edges << [from: tId, to: wId, port: "next"]
            tailId = wId
        } else {
            nodes << [
                id    : tId,
                kind  : "trigger",
                type  : "switch",
                label : "${invertMode ? 'Off' : 'On'} for ${formatDurationCompact(totalSec)}: ${swLbl}",
                config: [deviceIds: [swId], event: trigEvent, matchMode: "any", staysSeconds: totalSec]
            ]
        }
        String aId = nextId("act")
        nodes << [
            id    : aId,
            kind  : "action",
            type  : finalActType,
            label : "${invertMode ? 'Auto Turn On' : 'Auto Turn Off'}: ${swLbl}",
            config: [deviceIds: [swId]]
        ]
        edges << [from: tailId, to: aId, port: "next"]
        if (!notifyDevs.isEmpty()) {
            String nId = nextId("act")
            String msg = (valMap.message ?: "${cleanName}: ${invertMode ? 'Turned on' : 'Turned off'} ${swLbl} after ${formatDurationCompact(totalSec)}").toString()
            nodes << [id: nId, kind: "action", type: "sendNotification", label: "Send Notification", config: [deviceIds: notifyDevs, message: msg]]
            edges << [from: aId, to: nId, port: "next"]
        }
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Auto Off / Smart Switch Timer",
            retriggerMode     : hasResetSensors ? "restart" : "parallel",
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

// ============================================================================
// 12. BETTER LAUNDRY MONITOR / APPLIANCE CYCLE MONITOR IMPORTER (Community)
// ============================================================================

Map translateLaundryMonitorStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Laundry Monitor #${sourceAppId}")

    List<Long> powerMeters = devIdsMap["powerMeter"] ?: devIdsMap["meter"] ?: devIdsMap["powerMeters"] ?: devIdsMap["pwrMeter"] ?: devIdsMap["washer"] ?: []
    List<Long> accelDevs = devIdsMap["accelSensor"] ?: devIdsMap["accelerationSensor"] ?: devIdsMap["acceleration"] ?: devIdsMap["accel"] ?: []
    List<Long> indSwitches = devIdsMap["switchList"] ?: devIdsMap["switches"] ?: devIdsMap["indicatorSwitch"] ?: []
    List<Long> notifyDevs = devIdsMap["sendPushMessage"] ?: devIdsMap["notifyDevices"] ?: devIdsMap["notificationDevices"] ?: devIdsMap["pushDevices"] ?: []
    List<Long> speechDevs = devIdsMap["speech"] ?: devIdsMap["speechDevices"] ?: devIdsMap["ttsDevices"] ?: devIdsMap["musicPlayer"] ?: devIdsMap["player"] ?: []

    if (powerMeters.isEmpty() && accelDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Better Laundry Monitor '${cleanName}' (#${sourceAppId}) requires a power meter or acceleration sensor."]
    }

    int startWatts = Math.max(brParseInt(valMap.startThreshold ?: valMap.minimumWatt ?: valMap.wattThreshold ?: valMap.onThreshold, 8), 1)
    int endWatts = Math.max(brParseInt(valMap.endThreshold ?: valMap.deadBand ?: valMap.belowThreshold ?: valMap.offThreshold, Math.max(1, (int) (startWatts / 2))), 0)
    int startDelaySec = Math.max(brParseInt(valMap.startTimeThreshold ?: valMap.delayStart ?: valMap.startMinutes, 0) * 60 + brParseInt(valMap.startSeconds, 0), 0)
    int endHoldMin = Math.max(brParseInt(valMap.delayEnd ?: valMap.timeBelow ?: valMap.fillTime ?: valMap.inactiveMinutes ?: valMap.offDelay, 2), 1)
    int endHoldSec = endHoldMin * 60

    String startMsg = (valMap.startMsg ?: valMap.messageStart ?: "").toString().trim()
    String doneMsg = (valMap.message ?: valMap.endMsg ?: valMap.doneMsg ?: "${cleanName} cycle is complete!").toString().trim()

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<String> trigIds = []
    List<Map> finishConds = []
    if (!powerMeters.isEmpty()) {
        String tpId = nextId("trig")
        nodes << [
            id    : tpId,
            kind  : "trigger",
            type  : "power",
            label : "Cycle Start (> ${startWatts}W): ${brSummarizeDevs(powerMeters, devLabels)}",
            config: [deviceIds: powerMeters, operator: "gt", value: startWatts, crossingOnly: true, staysSeconds: startDelaySec]
        ]
        trigIds << tpId
        finishConds << [id: nextId("c"), type: "power", config: [deviceIds: powerMeters, operator: "lte", value: endWatts, matchMode: "all"]]
    }
    if (!accelDevs.isEmpty()) {
        String taId = nextId("trig")
        nodes << [
            id    : taId,
            kind  : "trigger",
            type  : "acceleration",
            label : "Vibration Active: ${brSummarizeDevs(accelDevs, devLabels)}",
            config: [deviceIds: accelDevs, event: "active", matchMode: "any", staysSeconds: startDelaySec]
        ]
        trigIds << taId
        finishConds << [id: nextId("c"), type: "acceleration", config: [deviceIds: accelDevs, state: "inactive", matchMode: "all"]]
    }

    String wDoneId = nextId("wait")
    nodes << [
        id    : wDoneId,
        kind  : "wait",
        type  : "waitForConditions",
        label : "Wait Cycle Finished (${endHoldMin}m hold)",
        config: [operator: "all", staysSeconds: endHoldSec, timeoutSeconds: 0, conditions: finishConds]
    ]

    String firstStartNode = null
    String prevStartTail = null
    Closure appendStartAct = { Map nodeMap ->
        nodes << nodeMap
        if (firstStartNode == null) {
            firstStartNode = nodeMap.id as String
        } else {
            edges << [from: prevStartTail, to: (nodeMap.id as String), port: "next"]
        }
        prevStartTail = nodeMap.id as String
    }

    if (!indSwitches.isEmpty()) {
        appendStartAct([id: nextId("act"), kind: "action", type: "turnOn", label: "Indicator On: ${brSummarizeDevs(indSwitches, devLabels)}", config: [deviceIds: indSwitches]])
    }
    if (startMsg && !notifyDevs.isEmpty()) {
        appendStartAct([id: nextId("act"), kind: "action", type: "sendNotification", label: "Notify Cycle Started", config: [deviceIds: notifyDevs, message: startMsg]])
    }
    if (firstStartNode != null) {
        trigIds.each { String tid -> edges << [from: tid, to: firstStartNode, port: "next"] }
        edges << [from: prevStartTail, to: wDoneId, port: "next"]
    } else {
        trigIds.each { String tid -> edges << [from: tid, to: wDoneId, port: "next"] }
    }

    String tailId = wDoneId
    if (!indSwitches.isEmpty()) {
        String indOffId = nextId("act")
        nodes << [id: indOffId, kind: "action", type: "turnOff", label: "Indicator Off: ${brSummarizeDevs(indSwitches, devLabels)}", config: [deviceIds: indSwitches]]
        edges << [from: tailId, to: indOffId, port: "next"]
        tailId = indOffId
    }
    if (!notifyDevs.isEmpty()) {
        String notId = nextId("act")
        nodes << [id: notId, kind: "action", type: "sendNotification", label: "Notify Cycle Complete", config: [deviceIds: notifyDevs, message: doneMsg]]
        edges << [from: tailId, to: notId, port: "next"]
        tailId = notId
    }
    if (!speechDevs.isEmpty()) {
        String spkId = nextId("act")
        Map spkCfg = [deviceIds: speechDevs, message: doneMsg]
        int vol = brParseInt(valMap.volume ?: valMap.speechVolume, -1)
        if (vol >= 0 && vol <= 100) spkCfg.volume = vol
        nodes << [id: spkId, kind: "action", type: "speak", label: "Speak Cycle Complete", config: spkCfg]
        edges << [from: tailId, to: spkId, port: "next"]
        tailId = spkId
    }
    if (tailId == wDoneId) {
        String logId = nextId("act")
        nodes << [id: logId, kind: "action", type: "logMessage", label: "Log Cycle Complete", config: [level: "info", message: doneMsg]]
        edges << [from: tailId, to: logId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Better Laundry Monitor",
            retriggerMode     : "ignore",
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

// ============================================================================
// 13. DAY LIGHTS IMPORTER (Built-In — Hubitat Day Lights)
// ============================================================================

Map translateDayLightsStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.appLabel ?: valMap.customLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Day Lights #${sourceAppId}")

    Set<Long> lightSet = new LinkedHashSet<Long>()
    ["lights", "dimmers", "bulbs", "ctBulbs", "colorBulbs", "devices", "switches"].each { String k ->
        if (devIdsMap[k] != null) lightSet.addAll(devIdsMap[k])
    }
    List<Long> targetLights = new ArrayList<Long>(lightSet)
    if (targetLights.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Day Lights '${cleanName}' (#${sourceAppId}) has no target lights or dimmers selected."]
    }

    List<Map> periods = []
    for (int i = 1; i <= 8; i++) {
        def tTypeRaw = valMap["timeType_${i}"] ?: valMap["startType_${i}"] ?: valMap["periodType_${i}"]
        def tClockRaw = valMap["time_${i}"] ?: valMap["startTime_${i}"] ?: valMap["periodTime_${i}"]
        def lvlRaw = valMap["level_${i}"] ?: valMap["dim_${i}"]
        def ctRaw = valMap["ct_${i}"] ?: valMap["colorTemp_${i}"]
        if (tTypeRaw != null || tClockRaw != null || lvlRaw != null || ctRaw != null) {
            String pType = (tTypeRaw ?: "clock").toString().trim().toLowerCase()
            if (!(pType in ["clock", "sunrise", "sunset"])) pType = "clock"
            periods << [
                name  : (valMap["name_${i}"] ?: "Period ${i}").toString(),
                type  : pType,
                time  : brNormalizeHHmm(tClockRaw, (i == 1 ? "07:00" : "19:00")),
                offset: brParseInt(valMap["offset_${i}"] ?: valMap["startOffset_${i}"], 0),
                level : Math.min(Math.max(brParseInt(lvlRaw, 100), 1), 100),
                ct    : (ctRaw != null && ctRaw.toString().trim() != "") ? Math.min(Math.max(brParseInt(ctRaw, 3000), 1800), 7500) : null
            ]
        }
    }
    if (periods.isEmpty()) {
        int dayLvl = Math.min(Math.max(brParseInt(valMap.dayLevel ?: valMap.maxLevel ?: valMap.level, 100), 1), 100)
        int eveLvl = Math.min(Math.max(brParseInt(valMap.eveningLevel ?: valMap.nightLevel ?: valMap.minLevel, 50), 1), 100)
        Integer dayCt = (valMap.dayCT ?: valMap.maxCT ?: valMap.colorTemp) != null ? brParseInt(valMap.dayCT ?: valMap.maxCT ?: valMap.colorTemp, 5000) : 5000
        Integer eveCt = (valMap.eveningCT ?: valMap.nightCT ?: valMap.minCT) != null ? brParseInt(valMap.eveningCT ?: valMap.nightCT ?: valMap.minCT, 2700) : 2700
        periods << [name: "Daytime", type: "sunrise", time: "07:00", offset: brParseInt(valMap.sunriseOffset, 0), level: dayLvl, ct: dayCt]
        periods << [name: "Evening", type: "sunset", time: "19:00", offset: brParseInt(valMap.sunsetOffset, 0), level: eveLvl, ct: eveCt]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    Boolean autoTurnOn = brParseBool(valMap.turnOnAtStart ?: valMap.autoTurnOn, false)

    periods.eachWithIndex { Map p, int idx ->
        Map nextP = periods[(idx + 1) % periods.size()]
        String trigId = nextId("trig")
        if (p.type in ["sunrise", "sunset"]) {
            nodes << [
                id    : trigId,
                kind  : "trigger",
                type  : "sunriseSunset",
                label : "${p.name} (${formatSolarOrClockPoint(p.type as String, '07:00', p.offset as int)})",
                config: [event: p.type, offsetMinutes: p.offset]
            ]
        } else {
            nodes << [
                id    : trigId,
                kind  : "trigger",
                type  : "timeOfDay",
                label : "${p.name} (${p.time})",
                config: [timeSource: "clock", time: p.time]
            ]
        }

        String actId = nextId("act")
        if (p.ct != null) {
            nodes << [id: actId, kind: "action", type: "setColorTemperature", label: "${p.name}: ${p.ct}K @ ${p.level}%", config: [deviceIds: targetLights, colorTemperature: p.ct, level: p.level]]
        } else {
            nodes << [id: actId, kind: "action", type: "setLevel", label: "${p.name}: ${p.level}%", config: [deviceIds: targetLights, level: p.level]]
        }

        if (autoTurnOn) {
            edges << [from: trigId, to: actId, port: "next"]
        } else {
            String gateId = nextId("dec")
            nodes << [
                id    : gateId,
                kind  : "decision",
                label : "Any Light Currently On?",
                config: [
                    branches: [
                        [label: "Lights On", operator: "all", conditions: [[id: nextId("c"), type: "switch", config: [deviceIds: targetLights, state: "on", matchMode: "any"]]]]
                    ]
                ]
            ]
            edges << [from: trigId, to: gateId, port: "next"]
            edges << [from: gateId, to: actId, port: "branch_0"]
        }
        p._actId = actId
        p._endType = nextP.type
        p._endTime = nextP.time
        p._endOffset = nextP.offset
    }

    String swOnTrigId = nextId("trig")
    nodes << [
        id    : swOnTrigId,
        kind  : "trigger",
        type  : "switch",
        label : "Light Turned On: ${brSummarizeDevs(targetLights, devLabels)}",
        config: [deviceIds: targetLights, event: "on", matchMode: "any", staysSeconds: 0]
    ]
    if (periods.size() == 1) {
        edges << [from: swOnTrigId, to: (periods[0]._actId as String), port: "next"]
    } else {
        List<Map> branches = []
        for (int i = 0; i < periods.size() - 1; i++) {
            Map p = periods[i]
            branches << [
                label     : (p.name as String),
                operator  : "all",
                conditions: [[
                    id    : nextId("c"),
                    type  : "timeBetween",
                    config: [
                        startType         : p.type,
                        startTime         : p.time,
                        startOffsetMinutes: p.offset,
                        endType           : p._endType,
                        endTime           : p._endTime,
                        endOffsetMinutes  : p._endOffset
                    ]
                ]]
            ]
        }
        String decPeriodId = nextId("dec")
        nodes << [id: decPeriodId, kind: "decision", label: "Active Day Lights Period", config: [branches: branches]]
        edges << [from: swOnTrigId, to: decPeriodId, port: "next"]
        for (int i = 0; i < periods.size() - 1; i++) {
            edges << [from: decPeriodId, to: (periods[i]._actId as String), port: "branch_${i}"]
        }
        edges << [from: decPeriodId, to: (periods[periods.size() - 1]._actId as String), port: "else"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Day Lights",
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

// ============================================================================
// 14. HOLIDAY LIGHTING / LIGHTING EFFECTS IMPORTER (Community)
// ============================================================================

Map translateHolidayLightingStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Holiday Lighting #${sourceAppId}")

    Set<Long> bulbSet = new LinkedHashSet<Long>()
    ["lights", "bulbs", "colorBulbs", "holidayLights", "rgbLights", "devices", "dimmers"].each { String k ->
        if (devIdsMap[k] != null) bulbSet.addAll(devIdsMap[k])
    }
    List<Long> targetBulbs = new ArrayList<Long>(bulbSet)
    if (targetBulbs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Holiday Lighting '${cleanName}' (#${sourceAppId}) has no target color/holiday lights selected."]
    }

    List<Long> ctrlSwitches = devIdsMap["controlSwitch"] ?: devIdsMap["triggerSwitch"] ?: devIdsMap["activator"] ?: []
    int intervalSec = Math.min(Math.max(brParseInt(valMap.colorInterval ?: valMap.intervalSeconds ?: valMap.cycleSeconds ?: (brParseInt(valMap.intervalMinutes, 0) * 60), 30), 2), 3600)
    int effectNum = brParseInt(valMap.effectNumber ?: valMap.lightEffect, -1)
    int defLvl = Math.min(Math.max(brParseInt(valMap.level ?: valMap.brightness, 100), 1), 100)

    List<Map> palette = []
    for (int i = 1; i <= 12; i++) {
        def hRaw = valMap["hue_${i}"] ?: valMap["colorHue_${i}"]
        def cName = valMap["color_${i}"] ?: valMap["paletteColor_${i}"]
        if (hRaw != null && hRaw.toString().trim() != "") {
            palette << [hue: brParseInt(hRaw, 0), saturation: brParseInt(valMap["sat_${i}"] ?: valMap["saturation_${i}"], 100), level: brParseInt(valMap["level_${i}"], defLvl)]
        } else if (cName != null && cName.toString().trim() != "") {
            Map resolved = brResolveHubitatColor(cName.toString(), null)
            palette << [hue: (resolved.hue ?: 0), saturation: (resolved.saturation ?: 100), level: defLvl]
        }
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<String> startTrigs = []
    if (!ctrlSwitches.isEmpty()) {
        String tSwOn = nextId("trig")
        nodes << [id: tSwOn, kind: "trigger", type: "switch", label: "Effect Switch On: ${brSummarizeDevs(ctrlSwitches, devLabels)}", config: [deviceIds: ctrlSwitches, event: "on", matchMode: "any", staysSeconds: 0]]
        startTrigs << tSwOn
    }
    String startMode = (valMap.startTimeType ?: (ctrlSwitches.isEmpty() ? "sunset" : "")).toString().toLowerCase()
    if (startMode in ["sunset", "sunrise"]) {
        String tSol = nextId("trig")
        int sOff = brParseInt(valMap.startOffset ?: valMap.sunsetOffset, 0)
        nodes << [id: tSol, kind: "trigger", type: "sunriseSunset", label: "Holiday Start (${formatSolarOrClockPoint(startMode, '18:00', sOff)})", config: [event: startMode, offsetMinutes: sOff]]
        startTrigs << tSol
    } else if (valMap.startTime != null && valMap.startTime.toString().trim() != "") {
        String tClk = nextId("trig")
        String sClk = brNormalizeHHmm(valMap.startTime, "18:00")
        nodes << [id: tClk, kind: "trigger", type: "timeOfDay", label: "Holiday Start (${sClk})", config: [timeSource: "clock", time: sClk]]
        startTrigs << tClk
    }
    if (startTrigs.isEmpty()) {
        String tDef = nextId("trig")
        nodes << [id: tDef, kind: "trigger", type: "sunriseSunset", label: "Holiday Start (Sunset)", config: [event: "sunset", offsetMinutes: 0]]
        startTrigs << tDef
    }

    if (effectNum >= 0) {
        String effId = nextId("act")
        nodes << [id: effId, kind: "action", type: "setLightEffect", label: "Start Light Effect #${effectNum}", config: [deviceIds: targetBulbs, effectNumber: effectNum]]
        startTrigs.each { String tid -> edges << [from: tid, to: effId, port: "next"] }
    } else {
        List<Long> stopDevs = !ctrlSwitches.isEmpty() ? ctrlSwitches : targetBulbs
        String onInitId = nextId("act")
        Map firstCol = !palette.isEmpty() ? palette[0] : [hue: 0, saturation: 100, level: defLvl]
        nodes << [id: onInitId, kind: "action", type: "setColor", label: "Turn On Initial Palette Color", config: [deviceIds: targetBulbs, mode: "custom", hue: firstCol.hue, saturation: firstCol.saturation, level: firstCol.level]]
        startTrigs.each { String tid -> edges << [from: tid, to: onInitId, port: "next"] }

        String repId = nextId("act")
        Map innerAction = (palette.size() >= 2)
            ? [type: "setColor", config: [deviceIds: targetBulbs, mode: "stepHue", step: Math.max(8, (int) Math.round(100.0d / palette.size())), saturation: 100, level: defLvl]]
            : [type: "setColor", config: [deviceIds: targetBulbs, mode: "random", saturation: 100, level: defLvl]]
        nodes << [
            id    : repId,
            kind  : "action",
            type  : "repeatAction",
            label : "Cycle Holiday Colors (every ${formatDurationCompact(intervalSec)})",
            config: [
                useLoopPort  : false,
                hours        : (int) (intervalSec / 3600),
                minutes      : (int) ((intervalSec % 3600) / 60),
                seconds      : (intervalSec % 60),
                maxIterations: 0,
                action       : innerAction,
                stopWhen     : [
                    operator  : "all",
                    conditions: [[id: nextId("c"), type: "switch", config: [deviceIds: stopDevs, state: "off", matchMode: "all"]]]
                ]
            ]
        ]
        edges << [from: onInitId, to: repId, port: "next"]
    }

    List<String> stopTrigs = []
    if (!ctrlSwitches.isEmpty()) {
        String tSwOff = nextId("trig")
        nodes << [id: tSwOff, kind: "trigger", type: "switch", label: "Effect Switch Off: ${brSummarizeDevs(ctrlSwitches, devLabels)}", config: [deviceIds: ctrlSwitches, event: "off", matchMode: "all", staysSeconds: 0]]
        stopTrigs << tSwOff
    }
    String endMode = (valMap.endTimeType ?: "").toString().toLowerCase()
    if (endMode in ["sunrise", "sunset"]) {
        String tEndSol = nextId("trig")
        int eOff = brParseInt(valMap.endOffset ?: valMap.sunriseOffset, 0)
        nodes << [id: tEndSol, kind: "trigger", type: "sunriseSunset", label: "Holiday End (${formatSolarOrClockPoint(endMode, '23:00', eOff)})", config: [event: endMode, offsetMinutes: eOff]]
        stopTrigs << tEndSol
    } else if (valMap.endTime != null && valMap.endTime.toString().trim() != "" || ctrlSwitches.isEmpty()) {
        String tEndClk = nextId("trig")
        String eClk = brNormalizeHHmm(valMap.endTime, "23:00")
        nodes << [id: tEndClk, kind: "trigger", type: "timeOfDay", label: "Holiday End (${eClk})", config: [timeSource: "clock", time: eClk]]
        stopTrigs << tEndClk
    }
    if (!stopTrigs.isEmpty()) {
        String cancelId = nextId("act")
        String offId = nextId("act")
        nodes << [id: cancelId, kind: "action", type: "cancelPendingWaits", label: "Stop Color Cycle", config: [:]]
        nodes << [id: offId, kind: "action", type: "turnOff", label: "Turn Off Holiday Lights: ${brSummarizeDevs(targetBulbs, devLabels)}", config: [deviceIds: targetBulbs]]
        stopTrigs.each { String stId -> edges << [from: stId, to: cancelId, port: "next"] }
        edges << [from: cancelId, to: offId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Holiday Lighting / Lighting Effects",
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
// 15. HVAC / WINDOW CONTACT AUTO-OFF IMPORTER (Community)
// ============================================================================

Map translateHvacContactAutoOffStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "HVAC Window Auto-Off #${sourceAppId}")

    Set<Long> contactSet = new LinkedHashSet<Long>()
    ["contactSensors", "contacts", "windows", "doors", "sensors", "openSensors"].each { String k ->
        if (devIdsMap[k] != null) contactSet.addAll(devIdsMap[k])
    }
    Set<Long> tstatSet = new LinkedHashSet<Long>()
    ["thermostats", "thermostat", "hvac", "tstats", "climateDevices"].each { String k ->
        if (devIdsMap[k] != null) tstatSet.addAll(devIdsMap[k])
    }
    List<Long> contacts = new ArrayList<Long>(contactSet)
    List<Long> thermostats = new ArrayList<Long>(tstatSet)
    List<Long> notifyDevs = devIdsMap["notifyDevices"] ?: devIdsMap["sendPushMessage"] ?: devIdsMap["notificationDevices"] ?: []

    if (contacts.isEmpty() || thermostats.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "HVAC Window Auto-Off '${cleanName}' (#${sourceAppId}) requires contact sensors and at least one thermostat."]
    }

    int openDelaySec = Math.max(brParseInt(valMap.openDelayMinutes ?: valMap.openDelay ?: valMap.delayMinutes ?: valMap.turnOffDelay, 5) * 60 + brParseInt(valMap.openDelaySeconds ?: valMap.openSeconds, 0), 0)
    int restoreDelaySec = Math.max(brParseInt(valMap.closeDelayMinutes ?: valMap.restoreDelay ?: valMap.restoreMinutes, 1) * 60 + brParseInt(valMap.closeDelaySeconds ?: valMap.restoreSeconds, 0), 0)

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String tOpenId = nextId("trig")
    String capId = nextId("act")
    String offId = nextId("act")
    String waitCloseId = nextId("wait")
    String resId = nextId("act")

    nodes << [
        id    : tOpenId,
        kind  : "trigger",
        type  : "contact",
        label : "Window/Door Open (${formatDurationCompact(openDelaySec)}): ${brSummarizeDevs(contacts, devLabels)}",
        config: [deviceIds: contacts, event: "open", matchMode: "any", staysSeconds: openDelaySec]
    ]
    nodes << [
        id    : capId,
        kind  : "action",
        type  : "captureDevices",
        label : "Capture HVAC State: ${brSummarizeDevs(thermostats, devLabels)}",
        config: [deviceIds: thermostats, snapshotName: "preWindowHvac"]
    ]
    nodes << [
        id    : offId,
        kind  : "action",
        type  : "controlThermostat",
        label : "Turn HVAC Off: ${brSummarizeDevs(thermostats, devLabels)}",
        config: [deviceIds: thermostats, thermostatMode: "off"]
    ]
    edges << [from: tOpenId, to: capId, port: "next"]
    edges << [from: capId, to: offId, port: "next"]

    String tailBeforeWait = offId
    if (!notifyDevs.isEmpty()) {
        String nOpenId = nextId("act")
        String openMsg = (valMap.openMessage ?: valMap.message ?: "HVAC paused: ${brSummarizeDevs(contacts, devLabels)} remained open").toString()
        nodes << [id: nOpenId, kind: "action", type: "sendNotification", label: "Notify HVAC Paused", config: [deviceIds: notifyDevs, message: openMsg]]
        edges << [from: tailBeforeWait, to: nOpenId, port: "next"]
        tailBeforeWait = nOpenId
    }

    nodes << [
        id    : waitCloseId,
        kind  : "wait",
        type  : "waitForConditions",
        label : "Wait All Contacts Closed (${formatDurationCompact(restoreDelaySec)})",
        config: [
            operator      : "all",
            staysSeconds  : restoreDelaySec,
            timeoutSeconds: 0,
            conditions    : [
                [id: nextId("c"), type: "contact", config: [deviceIds: contacts, state: "closed", matchMode: "all"]]
            ]
        ]
    ]
    nodes << [
        id    : resId,
        kind  : "action",
        type  : "restoreDevices",
        label : "Restore HVAC State: ${brSummarizeDevs(thermostats, devLabels)}",
        config: [deviceIds: thermostats, snapshotName: "preWindowHvac"]
    ]
    edges << [from: tailBeforeWait, to: waitCloseId, port: "next"]
    edges << [from: waitCloseId, to: resId, port: "next"]

    if (!notifyDevs.isEmpty() && valMap.restoreMessage != null && valMap.restoreMessage.toString().trim() != "") {
        String nResId = nextId("act")
        nodes << [id: nResId, kind: "action", type: "sendNotification", label: "Notify HVAC Restored", config: [deviceIds: notifyDevs, message: valMap.restoreMessage.toString().trim()]]
        edges << [from: resId, to: nResId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from HVAC / Window Contact Auto-Off",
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

// ============================================================================
// 16. ONE AT A TIME / MUTUAL-EXCLUSION SWITCHES IMPORTER (Community)
// ============================================================================

Map translateOneAtATimeStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "One At A Time #${sourceAppId}")

    Set<Long> swSet = new LinkedHashSet<Long>()
    ["switches", "devices", "groupSwitches", "exclusiveSwitches", "switchList"].each { String k ->
        if (devIdsMap[k] != null) swSet.addAll(devIdsMap[k])
    }
    List<Long> groupSwitches = new ArrayList<Long>(swSet)
    if (groupSwitches.size() < 2) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "One At A Time '${cleanName}' (#${sourceAppId}) requires at least 2 switches in the mutual-exclusion group."]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    groupSwitches.each { Long activeId ->
        List<Long> siblingIds = groupSwitches.findAll { Long oid -> oid != activeId }
        String tId = nextId("trig")
        String offId = nextId("act")
        nodes << [
            id    : tId,
            kind  : "trigger",
            type  : "switch",
            label : "Turned On: ${brSummarizeDevs([activeId], devLabels)}",
            config: [deviceIds: [activeId], event: "on", matchMode: "any", staysSeconds: 0]
        ]
        nodes << [
            id    : offId,
            kind  : "action",
            type  : "turnOff",
            label : "Turn Off Siblings: ${brSummarizeDevs(siblingIds, devLabels)}",
            config: [deviceIds: siblingIds]
        ]
        edges << [from: tId, to: offId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from One At A Time",
            retriggerMode     : "parallel",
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

// ============================================================================
// 17. PRESENCE PLUS IMPORTER (Community — BPTWorld / Multi-Sensor Presence Plus)
// ============================================================================

Map translatePresencePlusStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.customLabel ?: valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Presence Plus #${sourceAppId}")

    Set<Long> arrPresSet = new LinkedHashSet<Long>()
    ["arrSensors", "arrivalSensors", "presenceSensors", "wifiSensors", "gpsSensors", "sensors", "presSensors"].each { String k ->
        if (devIdsMap[k] != null) arrPresSet.addAll(devIdsMap[k])
    }
    Set<Long> depPresSet = new LinkedHashSet<Long>()
    ["depSensors", "departureSensors", "presenceSensors", "wifiSensors", "gpsSensors", "sensors", "presSensors"].each { String k ->
        if (devIdsMap[k] != null) depPresSet.addAll(devIdsMap[k])
    }
    List<Long> arrContacts = devIdsMap["contactSensors"] ?: devIdsMap["arrContacts"] ?: []
    List<Long> arrMotions = devIdsMap["motionSensors"] ?: devIdsMap["arrMotions"] ?: []

    List<Long> outDevs = devIdsMap["outputSensor"] ?: devIdsMap["outputDevice"] ?: devIdsMap["virtualPresence"] ?: devIdsMap["presDev"] ?: devIdsMap["combinedSensor"] ?: []
    if (outDevs.isEmpty()) {
        Long childDevId = extcExtractChildDeviceId(statusData, devLabels)
        if (childDevId != null && devLabels.containsKey(childDevId)) {
            outDevs = [childDevId]
        } else if (statusData?._allowCreateVirtual == true) {
            def createdVirt = ensureImportedVirtualDevice("Virtual Presence", "pplus_${sourceAppId ?: now()}", "${cleanName} Presence")
            if (createdVirt?.id != null) {
                Long vid = createdVirt.id as Long
                outDevs = [vid]
                devLabels[vid] = (createdVirt.displayName ?: createdVirt.label ?: "${cleanName} Presence").toString()
            }
        }
    }
    if (!outDevs.isEmpty()) {
        arrPresSet.removeAll(outDevs)
        depPresSet.removeAll(outDevs)
    }

    List<Long> arrPres = new ArrayList<Long>(arrPresSet)
    List<Long> depPres = new ArrayList<Long>(depPresSet)
    if (arrPres.isEmpty() && depPres.isEmpty() && arrContacts.isEmpty() && arrMotions.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Presence Plus '${cleanName}' (#${sourceAppId}) has no input presence, motion, or contact sensors selected."]
    }
    if (outDevs.isEmpty() && statusData?._allowCreateVirtual == true) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Presence Plus '${cleanName}' (#${sourceAppId}) has no output virtual presence sensor."]
    }
    List<Long> effectiveOutDevs = !outDevs.isEmpty() ? outDevs : (!arrPres.isEmpty() ? [arrPres[0]] : (!depPres.isEmpty() ? [depPres[0]] : [arrContacts ? arrContacts[0] : arrMotions[0]]))
    List<String> warnings = []
    if (outDevs.isEmpty()) {
        warnings << "No output Virtual Presence device found yet — will auto-create '${cleanName} Presence' on import."
    }

    Boolean allForArrival = brParseBool(valMap.arrTriggerType ?: valMap.requireAllForArrival ?: valMap.allArrive, false)
    Boolean anyForDepart = brParseBool(valMap.depTriggerType ?: valMap.anyDepart, false)
    int depDelaySec = Math.max(brParseInt(valMap.depDelay ?: valMap.departureDelay ?: valMap.delayMinutes, 0) * 60 + brParseInt(valMap.depDelaySeconds ?: valMap.delaySeconds, 0), 0)

    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    List<String> arrTrigIds = []
    if (!arrPres.isEmpty()) {
        String tAp = nextId("trig")
        nodes << [
            id    : tAp,
            kind  : "trigger",
            type  : "presence",
            label : "Arrived: ${brSummarizeDevs(arrPres, devLabels)}",
            config: [deviceIds: arrPres, event: "present", matchMode: allForArrival ? "all" : "any", staysSeconds: 0]
        ]
        arrTrigIds << tAp
    }
    if (!arrContacts.isEmpty()) {
        String tAc = nextId("trig")
        nodes << [id: tAc, kind: "trigger", type: "contact", label: "Arrival Contact Open: ${brSummarizeDevs(arrContacts, devLabels)}", config: [deviceIds: arrContacts, event: "open", matchMode: "any", staysSeconds: 0]]
        arrTrigIds << tAc
    }
    if (!arrMotions.isEmpty()) {
        String tAm = nextId("trig")
        nodes << [id: tAm, kind: "trigger", type: "motion", label: "Arrival Motion Active: ${brSummarizeDevs(arrMotions, devLabels)}", config: [deviceIds: arrMotions, event: "active", matchMode: "any", staysSeconds: 0]]
        arrTrigIds << tAm
    }
    if (!arrTrigIds.isEmpty()) {
        String actArr = nextId("act")
        nodes << [id: actArr, kind: "action", type: "customCommand", label: "Mark Present: ${brSummarizeDevs(effectiveOutDevs, devLabels)}", config: [deviceIds: effectiveOutDevs, command: "arrived", parameters: []]]
        arrTrigIds.each { String tid -> edges << [from: tid, to: actArr, port: "next"] }
    }

    if (!depPres.isEmpty()) {
        String tDep = nextId("trig")
        String actDep = nextId("act")
        nodes << [
            id    : tDep,
            kind  : "trigger",
            type  : "presence",
            label : "Departed: ${brSummarizeDevs(depPres, devLabels)}",
            config: [deviceIds: depPres, event: "not present", matchMode: anyForDepart ? "any" : "all", staysSeconds: depDelaySec]
        ]
        nodes << [id: actDep, kind: "action", type: "customCommand", label: "Mark Not Present: ${brSummarizeDevs(effectiveOutDevs, devLabels)}", config: [deviceIds: effectiveOutDevs, command: "departed", parameters: []]]
        edges << [from: tDep, to: actDep, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Presence Plus",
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

// ============================================================================
// 18. HUBITAT EXPORT / IMPORT / CLONE (.JSON) NORMALIZER & DEVICE REMAPPER
// ============================================================================

List<Map> normalizeHubitatExportJsonToStatusList(Map rawBody) {
    if (!(rawBody instanceof Map) || rawBody.isEmpty()) return []
    Map<Long, Object> authMap = getAuthorizedDeviceMap()
    Map<String, Long> localDevIdByLabelLow = new LinkedHashMap<String, Long>()
    authMap.each { Long dId, def dev ->
        if (dId != null && dev != null) {
            [(dev.displayName ?: ""), (dev.label ?: ""), (dev.name ?: "")].each { def nm ->
                String s = nm.toString().trim().toLowerCase()
                if (s && !localDevIdByLabelLow.containsKey(s)) localDevIdByLabelLow[s] = dId
            }
        }
    }

    Map<String, String> exportedDevNamesById = new LinkedHashMap<String, String>()
    [rawBody.deviceReplacements, rawBody.devices, rawBody.deviceMap].each { def dm ->
        if (dm instanceof Map) {
            ((Map) dm).each { def k, def v ->
                String kStr = k?.toString()?.trim() ?: ""
                if (!kStr) return
                String lbl = ""
                if (v instanceof Map) {
                    lbl = (v.deviceLabel ?: v.label ?: v.displayName ?: v.deviceName ?: v.name ?: "").toString().trim()
                } else if (v != null) {
                    lbl = v.toString().trim()
                }
                if (lbl) exportedDevNamesById[kStr] = lbl
            }
        }
    }

    Closure<Long> remapExportedDevId = { def rawId, String hintLabel ->
        String idStr = (rawId != null) ? rawId.toString().trim() : ""
        String candidateLabel = (hintLabel ?: exportedDevNamesById[idStr] ?: "").toString().trim()
        if (idStr.isLong()) {
            Long idL = idStr.toLong()
            if (authMap.containsKey(idL)) {
                if (!candidateLabel) return idL
                def locDev = authMap[idL]
                String locLbl = (locDev?.displayName ?: locDev?.label ?: locDev?.name ?: "").toString().trim()
                if (locLbl.equalsIgnoreCase(candidateLabel) || !localDevIdByLabelLow.containsKey(candidateLabel.toLowerCase())) {
                    return idL
                }
            }
        }
        if (candidateLabel) {
            Long byName = localDevIdByLabelLow[candidateLabel.toLowerCase()]
            if (byName != null) return byName
        }
        return idStr.isLong() ? idStr.toLong() : null
    }

    Closure<Map> coerceSingleAppExport = { def keyId, Map entry ->
        if (entry == null) return null
        if (entry.installedApp instanceof Map && (entry.appSettings instanceof List || entry.appState instanceof List)) {
            Map copySt = new LinkedHashMap(entry)
            List remappedSettings = []
            ((entry.appSettings instanceof List) ? (List) entry.appSettings : []).each { def sObj ->
                if (!(sObj instanceof Map)) return
                Map sm = new LinkedHashMap((Map) sObj)
                Map origDevList = (sm.deviceList instanceof Map) ? (Map) sm.deviceList : [:]
                if (sm.deviceIdsForDeviceList instanceof Collection) {
                    List<Long> newIds = []
                    Map<String, String> newDevList = [:]
                    ((Collection) sm.deviceIdsForDeviceList).each { def oldId ->
                        String oldKey = oldId?.toString()?.trim() ?: ""
                        String lblHint = (origDevList[oldKey] ?: origDevList[oldId] ?: exportedDevNamesById[oldKey] ?: "").toString()
                        Long mapped = remapExportedDevId(oldId, lblHint)
                        if (mapped != null && !newIds.contains(mapped)) {
                            newIds << mapped
                            if (lblHint) newDevList[mapped.toString()] = lblHint
                        }
                    }
                    sm.deviceIdsForDeviceList = newIds
                    if (!newDevList.isEmpty()) sm.deviceList = newDevList
                }
                remappedSettings << sm
            }
            copySt.appSettings = remappedSettings
            return copySt
        }

        String appType = (entry.appTypeName ?: entry.type ?: entry.appType?.name ?: entry.name ?: "").toString().trim()
        String appLbl = (entry.label ?: entry.appLabel ?: entry.name ?: appType ?: "Exported Rule").toString().trim()
        if (!appType && !(entry.settings instanceof Map) && !(entry.appSettings instanceof List)) return null

        Long parsedId = null
        if (entry.id != null && entry.id.toString().trim().isLong()) parsedId = entry.id.toString().trim().toLong()
        else if (keyId != null && keyId.toString().trim().isLong()) parsedId = keyId.toString().trim().toLong()
        else parsedId = (long) Math.abs((appLbl + "_" + appType).hashCode())

        List<Map> normSettings = []
        if (entry.appSettings instanceof List) {
            ((List) entry.appSettings).each { def s -> if (s instanceof Map) normSettings << new LinkedHashMap((Map) s) }
        } else if (entry.settings instanceof Map) {
            ((Map) entry.settings).each { def sName, def sObj ->
                if (sName == null) return
                String nm = sName.toString()
                String tp = ""
                def val = sObj
                List<Long> devIds = []
                Map<String, String> devList = [:]
                if (sObj instanceof Map) {
                    tp = (sObj.type ?: "").toString()
                    val = sObj.value
                    if (sObj.devices instanceof Map) {
                        ((Map) sObj.devices).each { def dk, def dv ->
                            Long mapped = remapExportedDevId(dk, dv?.toString() ?: "")
                            if (mapped != null && !devIds.contains(mapped)) {
                                devIds << mapped
                                if (dv != null) devList[mapped.toString()] = dv.toString()
                            }
                        }
                    }
                }
                if (devIds.isEmpty() && (tp.startsWith("capability") || tp.startsWith("device."))) {
                    Collection rawColl = (val instanceof Collection) ? (Collection) val : (val != null ? val.toString().replace("[", "").replace("]", "").split(",") as List : [])
                    rawColl.each { def rawD ->
                        String dStr = rawD?.toString()?.trim() ?: ""
                        if (dStr) {
                            Long mapped = remapExportedDevId(dStr, exportedDevNamesById[dStr] ?: "")
                            if (mapped != null && !devIds.contains(mapped)) {
                                devIds << mapped
                                String eLbl = exportedDevNamesById[dStr] ?: ""
                                if (eLbl) devList[mapped.toString()] = eLbl
                            }
                        }
                    }
                }
                Map sEntry = [name: nm, type: tp, value: val]
                if (!devIds.isEmpty()) {
                    sEntry.deviceIdsForDeviceList = devIds
                    if (!devList.isEmpty()) sEntry.deviceList = devList
                }
                normSettings << sEntry
            }
        }

        List<Map> normState = []
        if (entry.appState instanceof List) {
            ((List) entry.appState).each { def st -> if (st instanceof Map) normState << new LinkedHashMap((Map) st) }
        } else if (entry.state instanceof Map) {
            ((Map) entry.state).each { def sk, def sv ->
                if (sk != null) normState << [name: sk.toString(), value: sv]
            }
        }

        return [
            installedApp: [
                id       : parsedId,
                label    : appLbl,
                trueLabel: appLbl,
                name     : (entry.name ?: appType ?: appLbl),
                appType  : [name: (appType ?: entry.name ?: "Basic Rule-1.0")]
            ],
            appSettings : normSettings,
            appState    : normState
        ]
    }

    List<Map> out = []
    if (rawBody.installedApp instanceof Map) {
        Map single = coerceSingleAppExport(rawBody.installedApp.id, rawBody)
        if (single != null) out << single
    } else if (rawBody.apps instanceof Map) {
        ((Map) rawBody.apps).each { def k, def v ->
            if (v instanceof Map) {
                Map c = coerceSingleAppExport(k, (Map) v)
                if (c != null) out << c
            }
        }
    } else if (rawBody.apps instanceof List || rawBody.exportedApps instanceof List) {
        List arr = (List) (rawBody.apps instanceof List ? rawBody.apps : rawBody.exportedApps)
        arr.eachWithIndex { def v, int idx ->
            if (v instanceof Map) {
                Map c = coerceSingleAppExport(idx + 1, (Map) v)
                if (c != null) out << c
            }
        }
    } else if (rawBody.appData instanceof Map) {
        Map c = coerceSingleAppExport(rawBody.appId ?: 1, (Map) rawBody.appData)
        if (c != null) out << c
    } else if (rawBody.settings instanceof Map || rawBody.appSettings instanceof List) {
        Map c = coerceSingleAppExport(rawBody.id ?: 1, rawBody)
        if (c != null) out << c
    }
    return out
}

Map parseHubitatExportJsonCandidates(Map rawBody) {
    List<Map> statusList = normalizeHubitatExportJsonToStatusList(rawBody)
    if (statusList.isEmpty()) {
        return [success: false, error: "JSON file does not contain any recognizable Hubitat Export/Import/Clone rule definitions."]
    }
    List<Map> candidates = []
    statusList.eachWithIndex { Map stPayload, int idx ->
        Map resolvedMeta = resolveImportSourceMeta("", stPayload)
        Long synId = 900000L + (long) (idx + 1) + ((now() % 80000L))
        if (stPayload.installedApp instanceof Map) {
            ((Map) stPayload.installedApp).id = synId
        }
        Map batchAna = analyzeSourceAppsBatch(resolvedMeta.key as String, [stPayload])
        Map anaItem = (batchAna.results instanceof List && !((List) batchAna.results).isEmpty()) ? (Map) ((List) batchAna.results)[0] : [:]
        candidates << [
            id             : synId,
            sourceKey      : resolvedMeta.key,
            sourceTitle    : resolvedMeta.label,
            name           : (anaItem.name ?: stPayload.installedApp?.label ?: "Exported Rule #${idx + 1}").toString(),
            alreadyImported: (anaItem.alreadyImported == true),
            canImport      : (anaItem.canImport == true),
            matchPercent   : (anaItem.matchPercent ?: 0),
            matchedFlowName: (anaItem.matchedFlowName ?: ""),
            matchDiffs     : (anaItem.matchDiffs ?: []),
            warnings       : (anaItem.warnings ?: []),
            error          : (anaItem.error ?: ""),
            statusData     : stPayload
        ]
    }
    return [success: true, count: candidates.size(), candidates: candidates]
}
