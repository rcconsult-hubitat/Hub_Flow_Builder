library(
    name: "HubFlowBuilderImporterBasicRules",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Basic Rules 1.0 Translator (Triggers, Waits, Conditions, and Actions) for Hub Flow Builder."
)

Map translateBasicRuleStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    if (appTypeName && !appTypeName.contains("Basic Rule")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Basic Rule."]
    }

    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = (valMap.newName ?: stMap.appName ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Basic Rule #${sourceAppId ?: ''}").toString()
    cleanName = cleanName.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").trim()
    if (!cleanName) cleanName = "Basic Rule #${sourceAppId ?: ''}"

    Boolean logOn = brParseBool(valMap.logging, true)
    List<String> loggingList = logOn ? ["triggers", "actions"] : []
    List<String> warnings = []

    Map reqExpr = extractCommonRestrictions(instApp, valMap, devIdsMap)

    // 2. Primary Trigger
    Map trigNode = brBuildTriggerNode(valMap, devIdsMap, devLabels)
    if (trigNode == null) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Unsupported or unconfigured Basic Rule trigger ('${valMap.trigCapab ?: 'none'}' / '${valMap.trigger ?: ''}')."]
    }
    trigNode.id = "trig_1"
    trigNode.x = 340
    trigNode.y = 70

    List<Map> nodes = [trigNode]
    List<Map> edges = []

    // 3. Ordered Actions & Waits from actionList (excluding deleted)
    List<Integer> deletedIds = brParseIntList(stMap.deleted)
    List<Integer> actionList = brParseIntList(stMap.actionList).findAll { !deletedIds.contains(it) }
    List<Integer> waitSet = brParseIntList(stMap.waits)
    List<Integer> orWaitSet = brParseIntList(stMap.orWaits)
    if (actionList.isEmpty()) {
        int maxAct = brParseInt(stMap.actNo, 20)
        for (int i = 1; i <= maxAct; i++) {
            if (!deletedIds.contains(i) && valMap["action${i}"] != null && valMap["action${i}"].toString().trim() != "") {
                actionList << i
            }
        }
    }

    int idxCursor = 0
    while (idxCursor < actionList.size()) {
        int stepNum = actionList[idxCursor]
        idxCursor++
        if (orWaitSet.contains(stepNum)) {
            continue
        }
        String rawAct = (valMap["action${stepNum}"] ?: "").toString().trim()
        if (!rawAct && !waitSet.contains(stepNum)) continue

        if (rawAct.equalsIgnoreCase("Wait Until") || waitSet.contains(stepNum)) {
            List<Integer> combinedWaitIndices = [stepNum]
            while (idxCursor < actionList.size() && orWaitSet.contains(actionList[idxCursor])) {
                combinedWaitIndices << actionList[idxCursor]
                idxCursor++
            }
            Map waitRes = brBuildWaitNode(combinedWaitIndices, valMap, devIdsMap, devLabels)
            if (waitRes.error) {
                return [success: false, sourceAppId: sourceAppId, name: cleanName, error: waitRes.error as String]
            }
            nodes << (Map) waitRes.node
        } else {
            Map actRes = brBuildActionNodes(stepNum, rawAct, valMap, devIdsMap, devLabels)
            if (actRes.error) {
                return [success: false, sourceAppId: sourceAppId, name: cleanName, error: actRes.error as String]
            }
            ((List<Map>) actRes.nodes).each { Map n -> nodes << n }
        }
    }

    // Assign clean sequential IDs, vertical layout coordinates, and linear edges
    int actSeq = 1
    int waitSeq = 1
    for (int i = 1; i < nodes.size(); i++) {
        Map n = nodes[i]
        if (n.kind == "wait") {
            n.id = "wait_${waitSeq++}"
        } else {
            n.id = "act_${actSeq++}"
        }
        n.x = 340
        n.y = 70 + (i * 128)
        edges << [from: nodes[i - 1].id, port: "next", to: n.id]
    }

    Map doc = [
        version           : 1,
        origin            : "Import from Basic Rules",
        retriggerMode     : "restart",
        logging           : loggingList,
        requiredExpression: reqExpr,
        nodes             : nodes,
        edges             : edges
    ]
    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : doc,
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

Map brBuildTriggerNode(Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels) {
    String cap = (valMap.trigCapab ?: "").toString().trim()
    String capLow = cap.toLowerCase()
    String trigTxt = (valMap.trigger ?: "").toString().trim()
    String trigLow = trigTxt.toLowerCase()
    int staysSec = trigLow.contains("stay")
        ? ((brParseInt(valMap.period ?: valMap.period0, 0) * 60) + brParseInt(valMap.seconds ?: valMap.seconds0, 0))
        : 0

    if (cap == "Time of Day") {
        String atT = (valMap.atT ?: "").toString().trim().toLowerCase()
        if (atT == "sunset" || trigLow.contains("sunset")) {
            int off = brParseInt(valMap.atSunsetOffset ?: valMap.sunsetOffset, 0)
            String lbl = (off == 0) ? "At Sunset" : (off > 0 ? "Sunset +${off}m" : "Sunset ${off}m")
            return [kind: "trigger", type: "sunriseSunset", label: lbl, config: [anchor: "sunset", offsetMinutes: off]]
        }
        if (atT == "sunrise" || trigLow.contains("sunrise")) {
            int off = brParseInt(valMap.atSunriseOffset ?: valMap.sunriseOffset, 0)
            String lbl = (off == 0) ? "At Sunrise" : (off > 0 ? "Sunrise +${off}m" : "Sunrise ${off}m")
            return [kind: "trigger", type: "sunriseSunset", label: lbl, config: [anchor: "sunrise", offsetMinutes: off]]
        }
        String brVarTm = (valMap.varTime ?: valMap.timeVar ?: valMap.timeVariable ?: "").toString().trim()
        if (atT.contains("variable") || brVarTm) {
            String effVar = brVarTm ?: "DateTime"
            String fbTm = brResolveHubVarTimeHHmm(effVar, "08:00")
            boolean hvOk = false
            try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(effVar) } catch (Exception ignored) {}
            if (hvOk) {
                return [kind: "trigger", type: "timeOfDay", label: "At %${effVar}%", config: [timeSource: "variable", timeVariable: effVar, time: fbTm]]
            }
            return [kind: "trigger", type: "timeOfDay", label: "At ${fbTm}", config: [time: fbTm]]
        }
        String tm = brNormalizeHHmm(valMap.atTime, "08:00")
        return [kind: "trigger", type: "timeOfDay", label: "At ${tm}", config: [time: tm]]
    }

    if (cap == "Motion Sensor" || capLow == "motion") {
        List<Long> devs = devIdsMap["motion"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : ((trigLow.contains("inactive") || trigLow.contains("stop")) ? "inactive" : "active")
        String mm = trigLow.contains("all") ? "all" : "any"
        return [kind: "trigger", type: "motion", label: "Motion ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: mm, staysSeconds: staysSec]]
    }

    if (cap == "Contact Sensor" || capLow == "contact") {
        List<Long> devs = devIdsMap["contact"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("clos") ? "closed" : "open")
        String mm = trigLow.contains("all") ? "all" : "any"
        return [kind: "trigger", type: "contact", label: "Contact ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: mm, staysSeconds: staysSec]]
    }

    if (cap in ["Switch", "Dimmer"]) {
        List<Long> devs = devIdsMap["switch"] ?: devIdsMap["dimmer"] ?: []
        if (devs.isEmpty()) return null
        Double dimThr = brParseDouble(valMap.dimLevel ?: (cap == "Dimmer" ? valMap.level : null))
        boolean isDimNumeric = (cap == "Dimmer") && (dimThr != null || trigLow.contains("level") || trigLow.contains("<") || trigLow.contains(">") || trigLow.contains("=") || trigLow.contains("above") || trigLow.contains("below"))
        if (isDimNumeric) {
            String op = brResolveTriggerNumericOp(trigLow, valMap.dimRel ?: valMap.rel)
            if (op == "changes") {
                return [kind: "trigger", type: "level", label: "Dimmer changes: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, operator: "changes", value: 0, crossingOnly: false]]
            }
            if (dimThr == null) return null
            def cleanDim = (dimThr == Math.floor(dimThr)) ? dimThr.intValue() : dimThr
            return [kind: "trigger", type: "level", label: "Dimmer ${op} ${cleanDim}%", config: [deviceIds: devs, operator: op, value: cleanDim, crossingOnly: true]]
        }
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("off") ? "off" : "on")
        String mm = trigLow.contains("all") ? "all" : "any"
        return [kind: "trigger", type: "switch", label: "Switch ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: mm, staysSeconds: staysSec]]
    }

    if (capLow.contains("shade") || capLow.contains("blind")) {
        List<Long> devs = devIdsMap["shade"] ?: devIdsMap["windowShade"] ?: []
        if (devs.isEmpty()) return null
        Double posThr = brParseDouble(valMap.shadePosition ?: valMap.position ?: valMap.level)
        if (posThr != null && (trigLow.contains("position") || trigLow.contains("<") || trigLow.contains(">") || trigLow.contains("="))) {
            String op = brResolveTriggerNumericOp(trigLow, valMap.shadeRel ?: valMap.rel)
            def cleanPos = (posThr == Math.floor(posThr)) ? posThr.intValue() : posThr
            return [kind: "trigger", type: "position", label: "Shade ${op} ${cleanPos}%", config: [deviceIds: devs, operator: op, value: cleanPos, crossingOnly: true]]
        }
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("partial") ? "partially open" : (trigLow.contains("closing") ? "closing" : (trigLow.contains("opening") ? "opening" : (trigLow.contains("clos") ? "closed" : "open"))))
        return [kind: "trigger", type: "windowShade", label: "Shade ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("garage") || capLow == "door" || capLow == "door control") {
        List<Long> devs = devIdsMap["garageDoor"] ?: devIdsMap["door"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("closing") ? "closing" : (trigLow.contains("opening") ? "opening" : (trigLow.contains("clos") ? "closed" : "open")))
        return [kind: "trigger", type: "door", label: "Door ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("valve")) {
        List<Long> devs = devIdsMap["valve"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("clos") ? "closed" : "open")
        return [kind: "trigger", type: "valve", label: "Valve ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (cap.contains("Water") || cap.contains("Leak")) {
        List<Long> devs = devIdsMap["water"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("dry") ? "dry" : "wet")
        return [kind: "trigger", type: "water", label: "Water ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (cap.contains("Presence")) {
        List<Long> devs = devIdsMap["presence"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : ((trigLow.contains("depart") || trigLow.contains("leave") || trigLow.contains("not present")) ? "not present" : "present")
        String mm = trigLow.contains("all") ? "all" : (evt == "not present" && devs.size() > 1 ? "all" : "any")
        return [kind: "trigger", type: "presence", label: "Presence ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: mm, staysSeconds: staysSec]]
    }

    if (cap == "Lock Code" || capLow.contains("lock code")) {
        List<Long> devs = devIdsMap["lockCode"] ?: devIdsMap["lock"] ?: []
        if (devs.isEmpty()) return null
        List<String> codes = brExtractLockCodes(valMap.lockCode ?: valMap.lockCodes ?: valMap.codeName ?: valMap.lockCodeName)
        Map lCfg = [deviceIds: devs, event: "unlocked", matchMode: "any", staysSeconds: 0]
        if (codes.isEmpty() || codes.contains("any")) {
            lCfg.anyLockCode = true
        } else {
            lCfg.lockCodes = codes
        }
        return [kind: "trigger", type: "lock", label: "Lock Code (${codes.isEmpty() ? 'Any' : codes.join(', ')}): ${brSummarizeDevs(devs, devLabels)}", config: lCfg]
    }

    if (cap == "Lock") {
        List<Long> devs = devIdsMap["lock"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("unlock") ? "unlocked" : "locked")
        return [kind: "trigger", type: "lock", label: "Lock ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("smoke")) {
        List<Long> devs = devIdsMap["smoke"] ?: devIdsMap["smokeDetector"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("clear") ? "clear" : (trigLow.contains("test") ? "tested" : "detected"))
        return [kind: "trigger", type: "smoke", label: "Smoke ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("carbon") || capLow == "co" || capLow.contains("monoxide")) {
        List<Long> devs = devIdsMap["carbonMonoxide"] ?: devIdsMap["co"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("clear") ? "clear" : (trigLow.contains("test") ? "tested" : "detected"))
        return [kind: "trigger", type: "carbonMonoxide", label: "CO ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("acceleration")) {
        List<Long> devs = devIdsMap["acceleration"] ?: devIdsMap["accel"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("inactive") || trigLow.contains("stop") ? "inactive" : "active")
        return [kind: "trigger", type: "acceleration", label: "Acceleration ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: (trigLow.contains("all") ? "all" : "any"), staysSeconds: staysSec]]
    }

    if (capLow.contains("shock")) {
        List<Long> devs = devIdsMap["shock"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("clear") ? "clear" : "detected")
        return [kind: "trigger", type: "shock", label: "Shock ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: staysSec]]
    }

    if (capLow.contains("sound")) {
        List<Long> devs = devIdsMap["sound"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("change") ? "any" : (trigLow.contains("not") || trigLow.contains("quiet") ? "not detected" : "detected")
        return [kind: "trigger", type: "sound", label: "Sound ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: staysSec]]
    }

    if (capLow.contains("thermostat")) {
        List<Long> devs = devIdsMap["thermostat"] ?: devIdsMap["temperature"] ?: []
        if (devs.isEmpty()) return null
        Double tThr = brParseDouble(valMap.tempLevel ?: valMap.thermostatLevel ?: valMap.value)
        if (tThr != null || trigLow.contains("temperature") || trigLow.contains("<") || trigLow.contains(">")) {
            String op = brResolveTriggerNumericOp(trigLow, valMap.tempRel ?: valMap.rel)
            if (op == "changes") return [kind: "trigger", type: "temperature", label: "Thermostat Temp changes", config: [deviceIds: devs, operator: "changes", value: 0, crossingOnly: false]]
            if (tThr == null) return null
            def cleanT = (tThr == Math.floor(tThr)) ? tThr.intValue() : tThr
            return [kind: "trigger", type: "temperature", label: "Thermostat Temp ${op} ${cleanT}", config: [deviceIds: devs, operator: op, value: cleanT, crossingOnly: true]]
        }
        if (trigLow.contains("heating") || trigLow.contains("cooling") || trigLow.contains("idle") || trigLow.contains("fan only") || trigLow.contains("operating")) {
            String opSt = trigLow.contains("cooling") ? "cooling" : (trigLow.contains("idle") ? "idle" : (trigLow.contains("fan") ? "fan only" : "heating"))
            return [kind: "trigger", type: "thermostatOperatingState", label: "Thermostat ${opSt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: opSt, matchMode: "any", staysSeconds: staysSec]]
        }
        String tMode = (valMap.thermostatMode ?: (trigLow.contains("cool") ? "cool" : (trigLow.contains("auto") ? "auto" : (trigLow.contains("off") ? "off" : "heat")))).toString().toLowerCase()
        return [kind: "trigger", type: "thermostatMode", label: "Thermostat Mode ${tMode}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: tMode, matchMode: "any", staysSeconds: staysSec]]
    }

    if (cap.contains("Button") || capLow.contains("button")) {
        List<Long> devs = devIdsMap["button"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("held") || trigLow.contains("hold") ? "held" : (trigLow.contains("double") ? "doubleTapped" : (trigLow.contains("releas") ? "released" : "pushed"))
        int btnNum = brParseInt(valMap.btnNo ?: valMap.buttonNumber, 0)
        return [kind: "trigger", type: "button", label: (btnNum > 0 ? "Button #${btnNum} ${evt}" : "Any Button ${evt}"), config: [deviceIds: devs, event: evt, buttonNumber: btnNum]]
    }

    Map<String, Map> numCapLookup = [
        "Illuminance" : [type: "illuminance", devKey: "illuminance", altDevKey: "lux",    valKey: "luxLevel",    relKey: "luxRel"],
        "Temperature" : [type: "temperature", devKey: "temperature", altDevKey: "temp",   valKey: "tempLevel",   relKey: "tempRel"],
        "Humidity"    : [type: "humidity",    devKey: "humidity",    altDevKey: "humid",  valKey: "humidLevel",  relKey: "humidRel"],
        "Power"       : [type: "power",       devKey: "power",       altDevKey: "meter",  valKey: "powerLevel",  relKey: "powerRel"],
        "Power Meter" : [type: "power",       devKey: "power",       altDevKey: "meter",  valKey: "powerLevel",  relKey: "powerRel"],
        "Energy"      : [type: "energy",      devKey: "energy",      altDevKey: "energyMeter", valKey: "energyLevel", relKey: "energyRel"],
        "Energy Meter": [type: "energy",      devKey: "energy",      altDevKey: "energyMeter", valKey: "energyLevel", relKey: "energyRel"],
        "Battery"     : [type: "battery",     devKey: "battery",     altDevKey: "batt",   valKey: "battLevel",   relKey: "battRel"]
    ]
    if (numCapLookup.containsKey(cap)) {
        Map spec = numCapLookup[cap]
        List<Long> devs = devIdsMap[spec.devKey as String] ?: devIdsMap[spec.altDevKey as String] ?: []
        if (devs.isEmpty()) return null
        String op = brResolveTriggerNumericOp(trigLow, valMap[spec.relKey as String] ?: valMap.rel)
        if (op == "changes") {
            return [kind: "trigger", type: spec.type, label: "${cap} changes", config: [deviceIds: devs, operator: "changes", value: 0, crossingOnly: false]]
        }
        Double thr = brParseDouble(valMap[spec.valKey as String] ?: valMap.level ?: valMap.value)
        if (thr == null) return null
        def cleanThr = (thr == Math.floor(thr)) ? thr.intValue() : thr
        return [kind: "trigger", type: spec.type, label: "${cap} ${op} ${cleanThr}", config: [deviceIds: devs, operator: op, value: cleanThr, crossingOnly: true]]
    }

    if (cap == "Mode" || capLow == "system mode") {
        Map mCfg = brExtractModesConfig(valMap.trigModes ?: valMap.mode ?: valMap.modes)
        if (mCfg == null) return null
        return [kind: "trigger", type: "systemMode", label: "Mode becomes ${(mCfg.modes ?: mCfg.modeIds).join(', ')}", config: mCfg]
    }

    if (capLow.contains("hsm") || capLow.contains("safety monitor")) {
        if (capLow.contains("alert") || trigLow.contains("alert") || trigLow.contains("intrusion") || valMap.hsmAlert != null) {
            List<String> alerts = brExtractHsmAlerts(valMap.hsmAlert ?: valMap.trigHsmAlert ?: trigTxt)
            return [kind: "trigger", type: "hsmAlert", label: "HSM Alert: ${alerts.join(', ')}", config: [alerts: alerts]]
        }
        List<String> statuses = brExtractHsmStatuses(valMap.hsmStatus ?: valMap.trigHsm ?: valMap.hsm ?: trigTxt)
        if (statuses.isEmpty()) statuses = ["any"]
        return [kind: "trigger", type: "hsmStatus", label: "HSM Status: ${statuses.join(', ')}", config: [statuses: statuses]]
    }

    return null
}

Map brBuildWaitNode(List<Integer> indices, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels) {
    int primary = indices[0]
    String cap = (valMap["trigCapab${primary}"] ?: "").toString().trim()
    String trigTxt = (valMap["trigger${primary}"] ?: "").toString().trim()
    String waitSummaryTxt = (valMap["wait${primary}"] ?: trigTxt).toString()

    if (indices.size() == 1 && (cap == "Elapsed Time" || trigTxt.equalsIgnoreCase("Elapsed Time"))) {
        int mins = brParseInt(valMap["period${primary}"], 0)
        int secs = brParseInt(valMap["seconds${primary}"], 0)
        int hrs = (int) (mins / 60)
        int remM = mins % 60
        return [node: [kind: "wait", type: "delay", label: "Delay ${hrs > 0 ? hrs + 'h ' : ''}${remM > 0 ? remM + 'm ' : ''}${secs > 0 || (hrs == 0 && remM == 0) ? secs + 's' : ''}".trim(), config: [hours: hrs, minutes: remM, seconds: secs]]]
    }

    if (indices.size() == 1 && cap == "Time of Day") {
        String atT = (valMap["atT${primary}"] ?: "").toString().trim().toLowerCase()
        String trigLow = trigTxt.toLowerCase()
        if (atT == "sunset" || trigLow.contains("sunset")) {
            int off = brParseInt(valMap["atSunsetOffset${primary}"] ?: valMap["sunsetOffset${primary}"], 0)
            return [node: [kind: "wait", type: "waitUntilTime", label: (off == 0 ? "Wait until Sunset" : "Wait until Sunset ${off > 0 ? '+' + off : off}m"), config: [timeType: "sunset", time: "00:00", offsetMinutes: off]]]
        }
        if (atT == "sunrise" || trigLow.contains("sunrise")) {
            int off = brParseInt(valMap["atSunriseOffset${primary}"] ?: valMap["sunriseOffset${primary}"], 0)
            return [node: [kind: "wait", type: "waitUntilTime", label: (off == 0 ? "Wait until Sunrise" : "Wait until Sunrise ${off > 0 ? '+' + off : off}m"), config: [timeType: "sunrise", time: "00:00", offsetMinutes: off]]]
        }
        String wVarTm = (valMap["varTime${primary}"] ?: valMap["timeVar${primary}"] ?: valMap["timeVariable${primary}"] ?: "").toString().trim()
        if (atT.contains("variable") || wVarTm) {
            String effWVar = wVarTm ?: "DateTime"
            String fbWTm = brResolveHubVarTimeHHmm(effWVar, "23:00")
            boolean hvWOk = false
            try { hvWOk = (getAllGlobalVars() ?: [:]).containsKey(effWVar) } catch (Exception ignored) {}
            if (hvWOk) {
                return [node: [kind: "wait", type: "waitUntilTime", label: "Wait until %${effWVar}%", config: [timeType: "variable", timeVariable: effWVar, time: fbWTm, offsetMinutes: 0]]]
            }
            return [node: [kind: "wait", type: "waitUntilTime", label: "Wait until ${fbWTm}", config: [timeType: "clock", time: fbWTm, offsetMinutes: 0]]]
        }
        String tm = brNormalizeHHmm(valMap["atTime${primary}"], "23:00")
        return [node: [kind: "wait", type: "waitUntilTime", label: "Wait until ${tm}", config: [timeType: "clock", time: tm, offsetMinutes: 0]]]
    }

    List<Map> conds = []
    int maxStaysSec = 0
    for (int idx : indices) {
        String cCap = (valMap["trigCapab${idx}"] ?: "").toString().trim()
        String cTrig = (valMap["trigger${idx}"] ?: "").toString().trim().toLowerCase()
        String cWaitTxt = (valMap["wait${idx}"] ?: "").toString().toLowerCase()
        int stSec = (brParseInt(valMap["period${idx}"], 0) * 60) + brParseInt(valMap["seconds${idx}"], 0)
        if (stSec > maxStaysSec) maxStaysSec = stSec

        Map cond = brBuildWaitCondition(idx, cCap, cTrig, cWaitTxt, valMap, devIdsMap)
        if (cond == null) {
            String rawWaitTrig = (valMap["trigger${idx}"] ?: "").toString()
            return [error: "Unsupported Basic Rule 'Wait Until' condition at step #${idx} ('${cCap}' / '${rawWaitTrig}')."]
        }
        conds << cond
    }

    String op = (indices.size() > 1) ? "any" : "all"
    return [
        node: [
            kind  : "wait",
            type  : "waitForConditions",
            label : "Wait: ${waitSummaryTxt.take(48)}",
            config: [
                operator      : op,
                staysSeconds  : maxStaysSec,
                timeoutSeconds: 0,
                conditions    : conds
            ]
        ]
    ]
}

Map brBuildWaitCondition(int idx, String cap, String trigLow, String waitLow, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap) {
    String capLow = cap.toLowerCase()
    if (cap == "Motion Sensor" || capLow == "motion") {
        List<Long> devs = devIdsMap["motion${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("inactive") || trigLow.contains("stop") || waitLow.contains("inactive")) ? "inactive" : "active"
        String mm = waitLow.contains("all") || trigLow.contains("all") ? "all" : ((st == "inactive" && devs.size() > 1) ? "all" : "any")
        return [id: "wc_${idx}", type: "motion", config: [deviceIds: devs, state: st, matchMode: mm]]
    }
    if (cap == "Contact Sensor" || capLow == "contact") {
        List<Long> devs = devIdsMap["contact${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clos") || waitLow.contains("clos")) ? "closed" : "open"
        String mm = waitLow.contains("all") || trigLow.contains("all") ? "all" : ((st == "closed" && devs.size() > 1) ? "all" : "any")
        return [id: "wc_${idx}", type: "contact", config: [deviceIds: devs, state: st, matchMode: mm]]
    }
    if (cap in ["Switch", "Dimmer"]) {
        List<Long> devs = devIdsMap["switch${idx}"] ?: devIdsMap["dimmer${idx}"] ?: []
        if (devs.isEmpty()) return null
        Double dimThr = brParseDouble(valMap["dimLevel${idx}"] ?: (cap == "Dimmer" ? valMap["level${idx}"] : null))
        boolean isDimNumeric = (cap == "Dimmer") && (dimThr != null || trigLow.contains("level") || trigLow.contains("<") || trigLow.contains(">") || trigLow.contains("="))
        if (isDimNumeric) {
            String op = brResolveTriggerNumericOp(trigLow, valMap["dimRel${idx}"] ?: valMap["rel${idx}"])
            if (dimThr == null) return null
            def cleanDim = (dimThr == Math.floor(dimThr)) ? dimThr.intValue() : dimThr
            return [id: "wc_${idx}", type: "level", config: [deviceIds: devs, operator: op, value: cleanDim, matchMode: (waitLow.contains("all") ? "all" : "any")]]
        }
        String st = (trigLow.contains("off") || waitLow.contains("off")) ? "off" : "on"
        String mm = waitLow.contains("all") || trigLow.contains("all") ? "all" : "any"
        return [id: "wc_${idx}", type: "switch", config: [deviceIds: devs, state: st, matchMode: mm]]
    }
    if (capLow.contains("shade") || capLow.contains("blind")) {
        List<Long> devs = devIdsMap["shade${idx}"] ?: devIdsMap["windowShade${idx}"] ?: []
        if (devs.isEmpty()) return null
        Double posThr = brParseDouble(valMap["shadePosition${idx}"] ?: valMap["position${idx}"] ?: valMap["level${idx}"])
        if (posThr != null && (trigLow.contains("position") || trigLow.contains("<") || trigLow.contains(">") || trigLow.contains("="))) {
            String op = brResolveTriggerNumericOp(trigLow, valMap["shadeRel${idx}"] ?: valMap["rel${idx}"])
            def cleanPos = (posThr == Math.floor(posThr)) ? posThr.intValue() : posThr
            return [id: "wc_${idx}", type: "position", config: [deviceIds: devs, operator: op, value: cleanPos, matchMode: (waitLow.contains("all") ? "all" : "any")]]
        }
        String st = (trigLow.contains("clos") || waitLow.contains("clos")) ? "closed" : "open"
        return [id: "wc_${idx}", type: "windowShade", config: [deviceIds: devs, state: st, matchMode: (waitLow.contains("all") ? "all" : "any")]]
    }
    if (capLow.contains("garage") || capLow == "door" || capLow == "door control") {
        List<Long> devs = devIdsMap["garageDoor${idx}"] ?: devIdsMap["door${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clos") || waitLow.contains("clos")) ? "closed" : "open"
        return [id: "wc_${idx}", type: "door", config: [deviceIds: devs, state: st, matchMode: (waitLow.contains("all") ? "all" : "any")]]
    }
    if (capLow.contains("valve")) {
        List<Long> devs = devIdsMap["valve${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clos") || waitLow.contains("clos")) ? "closed" : "open"
        return [id: "wc_${idx}", type: "valve", config: [deviceIds: devs, state: st, matchMode: (waitLow.contains("all") ? "all" : "any")]]
    }
    if (cap.contains("Water") || cap.contains("Leak")) {
        List<Long> devs = devIdsMap["water${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("dry") || waitLow.contains("dry")) ? "dry" : "wet"
        return [id: "wc_${idx}", type: "water", config: [deviceIds: devs, state: st, matchMode: (st == "dry" && devs.size() > 1 ? "all" : "any")]]
    }
    if (cap.contains("Presence")) {
        List<Long> devs = devIdsMap["presence${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("depart") || trigLow.contains("leave") || trigLow.contains("not present")) ? "not present" : "present"
        return [id: "wc_${idx}", type: "presence", config: [deviceIds: devs, state: st, matchMode: (waitLow.contains("all") ? "all" : "any")]]
    }
    if (cap == "Lock Code" || capLow.contains("lock code")) {
        List<Long> devs = devIdsMap["lockCode${idx}"] ?: devIdsMap["lock${idx}"] ?: []
        if (devs.isEmpty()) return null
        List<String> codes = brExtractLockCodes(valMap["lockCode${idx}"] ?: valMap["lockCodes${idx}"] ?: valMap["codeName${idx}"])
        Map lCfg = [deviceIds: devs, state: "unlocked", matchMode: "any"]
        if (codes.isEmpty() || codes.contains("any")) lCfg.anyLockCode = true else lCfg.lockCodes = codes
        return [id: "wc_${idx}", type: "lock", config: lCfg]
    }
    if (cap == "Lock") {
        List<Long> devs = devIdsMap["lock${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = trigLow.contains("unlock") ? "unlocked" : "locked"
        return [id: "wc_${idx}", type: "lock", config: [deviceIds: devs, state: st, matchMode: (st == "locked" && devs.size() > 1 ? "all" : "any")]]
    }
    if (capLow.contains("smoke")) {
        List<Long> devs = devIdsMap["smoke${idx}"] ?: devIdsMap["smokeDetector${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clear") || waitLow.contains("clear")) ? "clear" : "detected"
        return [id: "wc_${idx}", type: "smoke", config: [deviceIds: devs, state: st, matchMode: (st == "clear" && devs.size() > 1 ? "all" : "any")]]
    }
    if (capLow.contains("carbon") || capLow == "co" || capLow.contains("monoxide")) {
        List<Long> devs = devIdsMap["carbonMonoxide${idx}"] ?: devIdsMap["co${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clear") || waitLow.contains("clear")) ? "clear" : "detected"
        return [id: "wc_${idx}", type: "carbonMonoxide", config: [deviceIds: devs, state: st, matchMode: (st == "clear" && devs.size() > 1 ? "all" : "any")]]
    }
    if (capLow.contains("acceleration")) {
        List<Long> devs = devIdsMap["acceleration${idx}"] ?: devIdsMap["accel${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("inactive") || trigLow.contains("stop") || waitLow.contains("inactive")) ? "inactive" : "active"
        return [id: "wc_${idx}", type: "acceleration", config: [deviceIds: devs, state: st, matchMode: (st == "inactive" && devs.size() > 1 ? "all" : "any")]]
    }
    if (capLow.contains("shock")) {
        List<Long> devs = devIdsMap["shock${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("clear") || waitLow.contains("clear")) ? "clear" : "detected"
        return [id: "wc_${idx}", type: "shock", config: [deviceIds: devs, state: st, matchMode: "any"]]
    }
    if (capLow.contains("sound")) {
        List<Long> devs = devIdsMap["sound${idx}"] ?: []
        if (devs.isEmpty()) return null
        String st = (trigLow.contains("not") || waitLow.contains("not")) ? "not detected" : "detected"
        return [id: "wc_${idx}", type: "sound", config: [deviceIds: devs, state: st, matchMode: "any"]]
    }
    if (capLow.contains("thermostat")) {
        List<Long> devs = devIdsMap["thermostat${idx}"] ?: devIdsMap["temperature${idx}"] ?: []
        if (devs.isEmpty()) return null
        Double tThr = brParseDouble(valMap["tempLevel${idx}"] ?: valMap["thermostatLevel${idx}"])
        if (tThr != null) {
            String op = brResolveTriggerNumericOp(trigLow, valMap["tempRel${idx}"])
            def cleanT = (tThr == Math.floor(tThr)) ? tThr.intValue() : tThr
            return [id: "wc_${idx}", type: "temperature", config: [deviceIds: devs, operator: op, value: cleanT, matchMode: "any"]]
        }
        if (trigLow.contains("heating") || trigLow.contains("cooling") || trigLow.contains("idle") || trigLow.contains("fan only") || trigLow.contains("operating")) {
            String opSt = trigLow.contains("cooling") ? "cooling" : (trigLow.contains("idle") ? "idle" : (trigLow.contains("fan") ? "fan only" : "heating"))
            return [id: "wc_${idx}", type: "thermostatOperatingState", config: [deviceIds: devs, state: opSt, matchMode: "any"]]
        }
        String tMode = (valMap["thermostatMode${idx}"] ?: (trigLow.contains("cool") ? "cool" : (trigLow.contains("auto") ? "auto" : (trigLow.contains("off") ? "off" : "heat")))).toString().toLowerCase()
        return [id: "wc_${idx}", type: "thermostatMode", config: [deviceIds: devs, state: tMode, matchMode: "any"]]
    }
    if (cap.contains("Button") || capLow.contains("button")) {
        List<Long> devs = devIdsMap["button${idx}"] ?: []
        if (devs.isEmpty()) return null
        String evt = trigLow.contains("held") || trigLow.contains("hold") ? "held" : (trigLow.contains("double") ? "doubleTapped" : (trigLow.contains("releas") ? "released" : "pushed"))
        int btnNum = brParseInt(valMap["btnNo${idx}"] ?: valMap["buttonNumber${idx}"], 0)
        return [id: "wc_${idx}", type: "button", config: [deviceIds: devs, event: evt, buttonNumber: btnNum]]
    }
    if (cap == "Mode" || capLow == "system mode") {
        Map mCfg = brExtractModesConfig(valMap["modes${idx}"] ?: valMap["mode${idx}"])
        return (mCfg != null) ? [id: "wc_${idx}", type: "systemMode", config: mCfg] : null
    }
    if (capLow.contains("hsm") || capLow.contains("safety monitor")) {
        if (capLow.contains("alert") || trigLow.contains("alert") || trigLow.contains("intrusion") || valMap["hsmAlert${idx}"] != null) {
            List<String> alerts = brExtractHsmAlerts(valMap["hsmAlert${idx}"] ?: trigLow)
            return [id: "wc_${idx}", type: "hsmAlert", config: [alerts: alerts]]
        }
        List<String> statuses = brExtractHsmStatuses(valMap["hsmStatus${idx}"] ?: valMap["hsm${idx}"] ?: trigLow)
        if (statuses.isEmpty()) statuses = ["any"]
        return [id: "wc_${idx}", type: "hsmStatus", config: [statuses: statuses]]
    }
    Map<String, Map> numWaitCaps = [
        "Illuminance" : [type: "illuminance", devPfx: "illuminance", altPfx: "lux",         valPfx: "luxLevel",    relPfx: "luxRel"],
        "Temperature" : [type: "temperature", devPfx: "temperature", altPfx: "temp",        valPfx: "tempLevel",   relPfx: "tempRel"],
        "Humidity"    : [type: "humidity",    devPfx: "humidity",    altPfx: "humid",       valPfx: "humidLevel",  relPfx: "humidRel"],
        "Power"       : [type: "power",       devPfx: "power",       altPfx: "meter",       valPfx: "powerLevel",  relPfx: "powerRel"],
        "Power Meter" : [type: "power",       devPfx: "power",       altPfx: "meter",       valPfx: "powerLevel",  relPfx: "powerRel"],
        "Energy"      : [type: "energy",      devPfx: "energy",      altPfx: "energyMeter", valPfx: "energyLevel", relPfx: "energyRel"],
        "Energy Meter": [type: "energy",      devPfx: "energy",      altPfx: "energyMeter", valPfx: "energyLevel", relPfx: "energyRel"],
        "Battery"     : [type: "battery",     devPfx: "battery",     altPfx: "batt",        valPfx: "battLevel",   relPfx: "battRel"]
    ]
    if (numWaitCaps.containsKey(cap)) {
        Map spec = numWaitCaps[cap]
        String dKey1 = "${spec.devPfx}${idx}"
        String dKey2 = "${spec.altPfx}${idx}"
        String vKey1 = "${spec.valPfx}${idx}"
        String vKey2 = "level${idx}"
        List<Long> devs = devIdsMap[dKey1] ?: devIdsMap[dKey2] ?: []
        Double thr = brParseDouble(valMap[vKey1] ?: valMap[vKey2])
        if (devs.isEmpty()) return null
        String op = brResolveTriggerNumericOp(trigLow, valMap["${spec.relPfx}${idx}"] ?: valMap["rel${idx}"])
        if (op == "changes") {
            return [id: "wc_${idx}", type: spec.type, config: [deviceIds: devs, operator: "changes", value: 0, matchMode: "any"]]
        }
        if (thr == null) return null
        def cleanThr = (thr == Math.floor(thr)) ? thr.intValue() : thr
        return [id: "wc_${idx}", type: spec.type, config: [deviceIds: devs, operator: op, value: cleanThr, matchMode: (waitLow.contains("all") ? "all" : "any")]]
    }
    return null
}

Map brBuildActionNodes(int stepNum, String rawAct, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels) {
    String actLow = rawAct.toLowerCase().trim()
    List<Long> devs = devIdsMap["device${stepNum}"]
        ?: devIdsMap["devices${stepNum}"]
        ?: devIdsMap["switch${stepNum}"]
        ?: devIdsMap["dimmer${stepNum}"]
        ?: devIdsMap["lock${stepNum}"]
        ?: devIdsMap["shade${stepNum}"]
        ?: devIdsMap["valve${stepNum}"]
        ?: devIdsMap["garageDoor${stepNum}"]
        ?: devIdsMap["door${stepNum}"]
        ?: devIdsMap["chime${stepNum}"]
        ?: devIdsMap["siren${stepNum}"]
        ?: devIdsMap["alarm${stepNum}"]
        ?: devIdsMap["thermostat${stepNum}"]
        ?: devIdsMap["fan${stepNum}"]
        ?: devIdsMap["button${stepNum}"]
        ?: devIdsMap["speech${stepNum}"]
        ?: devIdsMap["speaker${stepNum}"]
        ?: devIdsMap["noticeDev${stepNum}"]
        ?: []
    String devSummary = brSummarizeDevs(devs, devLabels)

    if (actLow == "turn on") {
        return [nodes: [[kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow == "turn off") {
        return [nodes: [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow == "toggle") {
        return [nodes: [[kind: "action", type: "toggle", label: "Toggle: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow in ["adjust brightness", "adjust dimmer", "adjust level", "change brightness", "bump dimmer"]) {
        int delta = Math.min(Math.max(brParseInt(valMap["adjust${stepNum}"] ?: valMap["delta${stepNum}"] ?: valMap["level${stepNum}"], 10), -100), 100)
        Boolean wrap = brParseBool(valMap["wrap${stepNum}"], false)
        Double fade = brParseDouble(valMap["fade${stepNum}"] ?: valMap["duration${stepNum}"])
        Map cfg = [deviceIds: devs, delta: delta, wrap: wrap]
        if (fade != null && fade > 0d) cfg.duration = fade
        String sign = (delta >= 0) ? "+${delta}" : "${delta}"
        return [nodes: [[kind: "action", type: "adjustLevel", label: "Adjust Dimmer ${sign}%: ${devSummary}", config: cfg]]]
    }
    if (actLow in ["set brightness", "dim", "set level"]) {
        int lvl = Math.min(Math.max(brParseInt(valMap["level${stepNum}"], 100), 0), 100)
        Double fade = brParseDouble(valMap["fade${stepNum}"] ?: valMap["duration${stepNum}"])
        Map cfg = [deviceIds: devs, level: lvl]
        if (fade != null && fade > 0d) cfg.duration = fade
        return [nodes: [[kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${devSummary}", config: cfg]]]
    }
    if (actLow == "turn on and set brightness" || actLow == "turn on and set level") {
        int lvl = Math.min(Math.max(brParseInt(valMap["level${stepNum}"], 100), 0), 100)
        Double fade = brParseDouble(valMap["fade${stepNum}"] ?: valMap["duration${stepNum}"])
        Map dimCfg = [deviceIds: devs, level: lvl]
        if (fade != null && fade > 0d) dimCfg.duration = fade
        return [nodes: [
            [kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]],
            [kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${devSummary}", config: dimCfg]
        ]]
    }
    if (actLow.contains("start raising") || actLow == "raise dimmer" || actLow == "start level change up") {
        return [nodes: [[kind: "action", type: "startLevelChange", label: "Start Raising: ${devSummary}", config: [deviceIds: devs, direction: "up"]]]]
    }
    if (actLow.contains("start lowering") || actLow == "lower dimmer" || actLow == "start level change down") {
        return [nodes: [[kind: "action", type: "startLevelChange", label: "Start Lowering: ${devSummary}", config: [deviceIds: devs, direction: "down"]]]]
    }
    if (actLow.contains("stop changing") || actLow == "stop dimmer" || actLow == "stop level change") {
        return [nodes: [[kind: "action", type: "stopLevelChange", label: "Stop Dimmer Change: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow == "set color" || actLow == "turn on and set color" || actLow == "toggle color" || actLow == "set random color") {
        String rawCol = (valMap["color${stepNum}"] ?: "").toString().trim()
        boolean isRand = (actLow == "set random color") || rawCol.toLowerCase().contains("random")
        boolean isTog = (actLow == "toggle color")
        Map hs = brResolveHubitatColor(rawCol, (valMap["colorH${stepNum}"] ?: "").toString())
        int lvl = Math.min(Math.max(brParseInt(valMap["level${stepNum}"], 100), 0), 100)
        List<Map> out = []
        if (actLow.startsWith("turn on")) {
            out << [kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]
        }
        String colMode = isRand ? "random" : (isTog ? "toggle" : "custom")
        String colLbl = isRand ? "Random" : (rawCol ?: "Custom")
        Map colCfg = [deviceIds: devs, mode: colMode, hue: hs.hue, saturation: hs.saturation, level: lvl]
        out << [kind: "action", type: "setColor", label: "${isTog ? 'Toggle Color' : 'Color'} (${colLbl} @ ${lvl}%): ${devSummary}", config: colCfg]
        return [nodes: out]
    }
    if (actLow == "set color temperature" || actLow == "turn on and set color temperature") {
        int ct = Math.min(Math.max(brParseInt(valMap["temp${stepNum}"] ?: valMap["colorTemp${stepNum}"], 2700), 1500), 9000)
        Map cfg = [deviceIds: devs, colorTemperature: ct]
        if (valMap["level${stepNum}"] != null && valMap["level${stepNum}"].toString().trim() != "") {
            cfg.level = Math.min(Math.max(brParseInt(valMap["level${stepNum}"], 100), 0), 100)
        }
        Double fade = brParseDouble(valMap["fade${stepNum}"] ?: valMap["duration${stepNum}"])
        if (fade != null && fade > 0d) cfg.duration = fade
        return [nodes: [[kind: "action", type: "setColorTemperature", label: "CT ${ct}K: ${devSummary}", config: cfg]]]
    }
    if (actLow == "send notification" || actLow == "notify") {
        String msg = (valMap["notice${stepNum}"] ?: valMap["message${stepNum}"] ?: "").toString()
        return [nodes: [[kind: "action", type: "sendNotification", label: "Notify: ${devSummary}", config: [deviceIds: devs, message: msg]]]]
    }
    if (actLow == "speak notification" || actLow == "speak" || actLow == "speak message") {
        String msg = (valMap["notice${stepNum}"] ?: valMap["message${stepNum}"] ?: "").toString()
        Map cfg = [deviceIds: devs, message: msg]
        if (valMap["volume${stepNum}"] != null && valMap["volume${stepNum}"].toString().trim() != "") {
            cfg.volume = Math.min(Math.max(brParseInt(valMap["volume${stepNum}"], 50), 0), 100)
        }
        return [nodes: [[kind: "action", type: "speak", label: "Speak: ${devSummary}", config: cfg]]]
    }
    if (actLow == "set volume") {
        int vol = Math.min(Math.max(brParseInt(valMap["volume${stepNum}"] ?: valMap["level${stepNum}"], 50), 0), 100)
        return [nodes: [[kind: "action", type: "setVolume", label: "Set Volume ${vol}%: ${devSummary}", config: [deviceIds: devs, volume: vol]]]]
    }
    if (actLow == "mute") {
        return [nodes: [[kind: "action", type: "setVolume", label: "Mute: ${devSummary}", config: [deviceIds: devs, volume: 0, mute: "mute"]]]]
    }
    if (actLow == "unmute") {
        int vol = Math.min(Math.max(brParseInt(valMap["volume${stepNum}"], 50), 0), 100)
        return [nodes: [[kind: "action", type: "setVolume", label: "Unmute: ${devSummary}", config: [deviceIds: devs, volume: vol, mute: "unmute"]]]]
    }
    if (actLow == "lock") {
        return [nodes: [[kind: "action", type: "lock", label: "Lock: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow == "unlock") {
        return [nodes: [[kind: "action", type: "unlock", label: "Unlock: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow in ["open garage door", "close garage door", "open door", "close door"]) {
        String cmd = actLow.startsWith("close") ? "close" : "open"
        return [nodes: [[kind: "action", type: "controlGarageDoor", label: "${cmd.capitalize()} Door: ${devSummary}", config: [deviceIds: devs, command: cmd]]]]
    }
    if (actLow in ["open valve", "close valve"]) {
        String cmd = actLow.startsWith("close") ? "close" : "open"
        return [nodes: [[kind: "action", type: "controlValve", label: "${cmd.capitalize()} Valve: ${devSummary}", config: [deviceIds: devs, command: cmd]]]]
    }
    if (actLow in ["open", "open shade", "close", "close shade"]) {
        boolean isClose = actLow.startsWith("close")
        def sampleDev = !devs.isEmpty() ? resolveAuthorizedDevice(devs[0]) : null
        boolean isValve = (sampleDev != null) && (sampleDev.hasCapability("Valve") && !sampleDev.hasCapability("WindowShade"))
        boolean isGarage = (sampleDev != null) && ((sampleDev.hasCapability("GarageDoorControl") || sampleDev.hasCapability("DoorControl")) && !sampleDev.hasCapability("WindowShade"))
        if (isValve) {
            String cmd = isClose ? "close" : "open"
            return [nodes: [[kind: "action", type: "controlValve", label: "${cmd.capitalize()} Valve: ${devSummary}", config: [deviceIds: devs, command: cmd]]]]
        }
        if (isGarage) {
            String cmd = isClose ? "close" : "open"
            return [nodes: [[kind: "action", type: "controlGarageDoor", label: "${cmd.capitalize()} Door: ${devSummary}", config: [deviceIds: devs, command: cmd]]]]
        }
        return [nodes: [[kind: "action", type: (isClose ? "closeShade" : "openShade"), label: "${isClose ? 'Close' : 'Open'}: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow in ["set position", "set shade position"]) {
        int pos = Math.min(Math.max(brParseInt(valMap["position${stepNum}"] ?: valMap["level${stepNum}"], 50), 0), 100)
        return [nodes: [[kind: "action", type: "setShadePosition", label: "Shade ${pos}%: ${devSummary}", config: [deviceIds: devs, position: pos]]]]
    }
    if (actLow == "set mode") {
        Map mCfg = brExtractModesConfig(valMap["mode${stepNum}"] ?: valMap["modes${stepNum}"])
        if (mCfg != null) {
            Long mId = (mCfg.modeIds instanceof List && !((List) mCfg.modeIds).isEmpty()) ? (mCfg.modeIds[0] as Long) : null
            String mNm = (mCfg.modes instanceof List && !((List) mCfg.modes).isEmpty()) ? (mCfg.modes[0] as String) : ""
            return [nodes: [[kind: "action", type: "setMode", label: "Set Mode: ${mNm ?: mId}", config: [modeId: mId, modeName: mNm]]]]
        }
    }
    if (actLow.contains("hsm") || actLow.contains("safety monitor")) {
        String hsmOp = brNormalizeHsmOperation(valMap["hsm${stepNum}"] ?: valMap["hsmOp${stepNum}"] ?: valMap["hsmStatus${stepNum}"] ?: rawAct)
        return [nodes: [[kind: "action", type: "setHsm", label: "Set HSM: ${hsmOp}", config: [operation: hsmOp]]]]
    }
    if (actLow in ["push button", "hold button", "double tap button", "release button"]) {
        int btnNum = Math.max(brParseInt(valMap["btnNo${stepNum}"] ?: valMap["buttonNumber${stepNum}"], 1), 1)
        String btnAct = actLow.startsWith("hold") ? "hold" : (actLow.startsWith("double") ? "doubleTap" : (actLow.startsWith("release") ? "release" : "push"))
        return [nodes: [[kind: "action", type: "pushButton", label: "Button ${btnAct} #${btnNum}: ${devSummary}", config: [deviceIds: devs, action: btnAct, buttonNumber: btnNum]]]]
    }
    if (actLow in ["chime", "play chime", "sound chime", "sound tone", "beep"]) {
        int soundNum = Math.max(brParseInt(valMap["soundNo${stepNum}"] ?: valMap["chimeNo${stepNum}"] ?: valMap["tone${stepNum}"], 1), 1)
        return [nodes: [[kind: "action", type: "playChime", label: "Chime #${soundNum}: ${devSummary}", config: [deviceIds: devs, soundNumber: soundNum]]]]
    }
    if (actLow in ["siren", "strobe", "siren and strobe", "both", "alarm off", "turn off siren", "turn off alarm", "stop siren"]) {
        String sCmd = (actLow.contains("off") || actLow.contains("stop")) ? "off" : ((actLow.contains("siren") && actLow.contains("strobe")) || actLow == "both" ? "both" : (actLow.contains("strobe") ? "strobe" : "siren"))
        if (valMap["alarm${stepNum}"] != null) {
            String sub = valMap["alarm${stepNum}"].toString().toLowerCase()
            if (sub in ["siren", "strobe", "both", "off"]) sCmd = sub
        }
        return [nodes: [[kind: "action", type: "controlSiren", label: "Alarm (${sCmd}): ${devSummary}", config: [deviceIds: devs, command: sCmd]]]]
    }
    if (actLow in ["activate scene", "activate room lights"]) {
        return [nodes: [[kind: "action", type: "turnOn", label: "Activate: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow in ["turn off scene", "turn off room lights", "deactivate room lights"]) {
        return [nodes: [[kind: "action", type: "turnOff", label: "Turn Off: ${devSummary}", config: [deviceIds: devs]]]]
    }
    if (actLow in ["set fan speed", "adjust fan", "cycle fan"]) {
        String spd = actLow.contains("cycle") ? "cycle" : (valMap["fanSpeed${stepNum}"] ?: valMap["speed${stepNum}"] ?: "auto").toString()
        return [nodes: [[kind: "action", type: "setFanSpeed", label: "Fan (${spd}): ${devSummary}", config: [deviceIds: devs, speed: spd]]]]
    }
    if (actLow.startsWith("set thermostat") || actLow in ["set heating setpoint", "set cooling setpoint"]) {
        Map cfg = [deviceIds: devs]
        if (valMap["thermostatMode${stepNum}"]) cfg.thermostatMode = valMap["thermostatMode${stepNum}"].toString()
        if (valMap["thermostatFanMode${stepNum}"]) cfg.fanMode = valMap["thermostatFanMode${stepNum}"].toString()
        if (brParseDouble(valMap["heatingSetpoint${stepNum}"] ?: (actLow == "set heating setpoint" ? valMap["temp${stepNum}"] : null)) != null) {
            cfg.heatingSetpoint = brParseDouble(valMap["heatingSetpoint${stepNum}"] ?: valMap["temp${stepNum}"])
        }
        if (brParseDouble(valMap["coolingSetpoint${stepNum}"] ?: (actLow == "set cooling setpoint" ? valMap["temp${stepNum}"] : null)) != null) {
            cfg.coolingSetpoint = brParseDouble(valMap["coolingSetpoint${stepNum}"] ?: valMap["temp${stepNum}"])
        }
        return [nodes: [[kind: "action", type: "controlThermostat", label: "Thermostat: ${devSummary}", config: cfg]]]
    }
    if (actLow in ["capture", "capture devices"]) {
        return [nodes: [[kind: "action", type: "captureDevices", label: "Capture: ${devSummary}", config: [deviceIds: devs, slot: "default"]]]]
    }
    if (actLow in ["restore", "restore devices"]) {
        return [nodes: [[kind: "action", type: "restoreDevices", label: "Restore: ${devSummary}", config: [deviceIds: devs, slot: "default"]]]]
    }
    if (actLow.contains("rule machine") || actLow in ["run rule", "run rule actions", "pause rule", "resume rule", "stop rule actions"]) {
        List<Long> rIds = brSortedLongs(valMap["rule${stepNum}"] ?: valMap["rules${stepNum}"] ?: valMap["rmRule${stepNum}"])
        if (!rIds.isEmpty()) {
            String op = actLow.contains("pause") ? "pause" : (actLow.contains("resume") ? "resume" : (actLow.contains("stop") ? "stop" : "run"))
            String rmVer = (valMap["rmVersion${stepNum}"] ?: "5.0").toString()
            List<Map> rmNodes = rIds.collect { Long rId ->
                [kind: "action", type: "runFlow", label: "${op.capitalize()} RM Rule #${rId}", config: [targetType: "ruleMachine", operation: op, targetFlowId: rId, rmVersion: rmVer]]
            }
            return [nodes: rmNodes]
        }
    }

    return [error: "Unsupported Basic Rule action '${rawAct}' at step #${stepNum}."]
}