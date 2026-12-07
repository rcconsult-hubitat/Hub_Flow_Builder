library(
    name: "HubFlowBuilderImporterOtherSources",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Visual Rule Builder 2.0, Simple Automation Rules 1.2, and Notifier 2.0 Translators for Hub Flow Builder."
)


// =============================================================================
// Visual Rule Builder 2.0 Importer
// =============================================================================

Map translateVrb2StatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    if (appTypeName && !appTypeName.toLowerCase().contains("visual rule")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Visual Rule Builder 2.0 rule."]
    }

    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = (instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Visual Rule #${sourceAppId ?: ''}").toString()
    cleanName = cleanName.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").trim()
    if (!cleanName) cleanName = "Visual Rule #${sourceAppId ?: ''}"

    Map vrbDoc = null
    if (stMap.ruleJson instanceof String && (stMap.ruleJson as String).trim()) {
        try {
            Object parsed = new groovy.json.JsonSlurper().parseText(stMap.ruleJson as String)
            if (parsed instanceof Map) vrbDoc = (Map) parsed
        } catch (Exception e) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Invalid Visual Rule Builder JSON: ${e.message}"]
        }
    } else if (stMap.graphDocument instanceof Map) {
        vrbDoc = (Map) stMap.graphDocument
    }

    if (vrbDoc == null || vrbDoc.version != 1 || !(vrbDoc.nodes instanceof List) || ((List) vrbDoc.nodes).isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Visual Rule Builder rule #${sourceAppId} has no saved v1 graph document."]
    }

    List rawNodes = (List) vrbDoc.nodes
    List rawEdges = (vrbDoc.edges instanceof List) ? (List) vrbDoc.edges : []
    Map<String, Map> vrbNodesById = new LinkedHashMap<String, Map>()
    rawNodes.each { def nObj ->
        if (nObj instanceof Map && nObj.id != null) {
            vrbNodesById[nObj.id.toString()] = (Map) nObj
        }
    }

    Closure<List<Map>> outEdges = { String fromId, String wantPort = null ->
        rawEdges.findAll { def e ->
            e instanceof Map && e.from?.toString() == fromId && (wantPort == null || (e.port ?: "next").toString() == wantPort)
        }.collect { (Map) it }
    }

    List<Map> mappedTriggers = []
    int trigSeq = 1
    for (def nObj : rawNodes) {
        if (!(nObj instanceof Map) || nObj.kind != "trigger") continue
        Map tRes = vrb2BuildTriggerNode((Map) nObj, devLabels)
        if (tRes.error) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: tRes.error as String]
        }
        Map tn = (Map) tRes.node
        tn.id = "trig_${trigSeq++}"
        mappedTriggers << tn
    }
    if (mappedTriggers.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Visual Rule Builder rule #${sourceAppId} has no triggers."]
    }

    Map decisionVrb = (Map) rawNodes.find { it instanceof Map && it.kind == "decision" }
    Map branchMergeVrb = (Map) rawNodes.find { it instanceof Map && it.kind == "merge" && it.type == "branchMerge" }
    String branchMergeId = branchMergeVrb?.id?.toString()

    List<Map> mappedConds = []
    String decOp = "all"
    if (decisionVrb != null) {
        decOp = (decisionVrb.type?.toString() == "any") ? "any" : "all"
        Map decCfg = (decisionVrb.config instanceof Map) ? (Map) decisionVrb.config : [:]
        List rawConds = (decCfg.conditions instanceof List) ? (List) decCfg.conditions : []
        int cIdx = 1
        for (def cObj : rawConds) {
            if (!(cObj instanceof Map)) continue
            Map cRes = vrb2BuildCondition((Map) cObj, "dc_${cIdx++}")
            if (cRes.error) {
                return [success: false, sourceAppId: sourceAppId, name: cleanName, error: cRes.error as String]
            }
            mappedConds << (Map) cRes.condition
        }
    }

    boolean hasWaitInVrb = false
    Closure<Map> walkLinearChain = { String startId ->
        List<Map> stepOut = []
        Set<String> visited = new HashSet<String>()
        String curId = startId
        while (curId != null && curId != branchMergeId && !visited.contains(curId)) {
            visited.add(curId)
            Map vn = vrbNodesById[curId]
            if (vn == null) break
            if (vn.kind == "action") {
                Map sRes = vrb2BuildFlowStepNodes(vn, devLabels)
                if (sRes.error) return [error: sRes.error]
                List<Map> built = (List<Map>) sRes.nodes
                built.each { Map bn ->
                    if (bn.kind == "wait") hasWaitInVrb = true
                    stepOut << bn
                }
            }
            List<Map> nx = outEdges(curId, "next")
            curId = nx.isEmpty() ? null : nx[0].to?.toString()
        }
        return [nodes: stepOut]
    }

    String decId = decisionVrb?.id?.toString()
    List<Map> trueEdges = decId ? outEdges(decId, "true") : []
    List<Map> falseEdges = decId ? outEdges(decId, "false") : []
    boolean hasFalseEdgeInVrb = !falseEdges.isEmpty()

    Map trueChain = trueEdges.isEmpty() ? [nodes: []] : walkLinearChain(trueEdges[0].to?.toString())
    if (trueChain.error) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: trueChain.error as String]

    Map falseChain = falseEdges.isEmpty() ? [nodes: []] : walkLinearChain(falseEdges[0].to?.toString())
    if (falseChain.error) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: falseChain.error as String]

    List<Map> commonEdges = branchMergeId ? outEdges(branchMergeId, "next") : []
    Map commonChain = commonEdges.isEmpty() ? [nodes: []] : walkLinearChain(commonEdges[0].to?.toString())
    if (commonChain.error) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: commonChain.error as String]

    List<Map> trueNodes = (List<Map>) trueChain.nodes
    List<Map> falseNodes = (List<Map>) falseChain.nodes
    List<Map> commonNodes = (List<Map>) commonChain.nodes

    int actSeq = 1
    int waitSeq = 1
    Closure assignStepId = { Map n ->
        if (n.kind == "wait") n.id = "wait_${waitSeq++}"
        else n.id = "act_${actSeq++}"
    }
    trueNodes.each(assignStepId)
    falseNodes.each(assignStepId)
    commonNodes.each(assignStepId)

    List<Map> finalNodes = []
    List<Map> finalEdges = []
    mappedTriggers.each { Map tn -> finalNodes << tn }

    String postTriggerId = mappedTriggers[0].id as String
    if (mappedTriggers.size() > 1) {
        Map tMerge = [id: "merge_trig", kind: "merge", type: "merge", label: "Merge Triggers", config: [:]]
        finalNodes << tMerge
        mappedTriggers.each { Map tn ->
            finalEdges << [from: tn.id, port: "next", to: "merge_trig"]
        }
        postTriggerId = "merge_trig"
    }

    Closure wireLinear = { String headFromId, String headPort, List<Map> chain ->
        String prevId = headFromId
        String prevPort = headPort
        chain.each { Map cn ->
            finalNodes << cn
            finalEdges << [from: prevId, port: prevPort, to: cn.id]
            prevId = cn.id as String
            prevPort = "next"
        }
        return [id: prevId, port: prevPort]
    }

    boolean needsDecision = !mappedConds.isEmpty() || !falseNodes.isEmpty()
    if (!needsDecision) {
        List<Map> linearAll = []
        linearAll.addAll(trueNodes)
        linearAll.addAll(commonNodes)
        wireLinear(postTriggerId, "next", linearAll)
    } else {
        boolean includeElse = !falseNodes.isEmpty() || (hasFalseEdgeInVrb && !commonNodes.isEmpty())
        Map decNode = [
            id    : "dec_1",
            kind  : "decision",
            type  : "ifElse",
            label : (decOp == "any") ? "IF (Any True)" : "IF (All True)",
            config: [
                hasElse : includeElse,
                branches: [
                    [
                        port      : "b0",
                        label     : "IF",
                        operator  : decOp,
                        conditions: mappedConds
                    ]
                ]
            ]
        ]
        finalNodes << decNode
        finalEdges << [from: postTriggerId, port: "next", to: "dec_1"]

        Map trueTail = wireLinear("dec_1", "b0", trueNodes)
        Map falseTail = includeElse ? wireLinear("dec_1", "else", falseNodes) : null

        if (!commonNodes.isEmpty()) {
            Map bMerge = [id: "merge_branch", kind: "merge", type: "merge", label: "Merge Branches", config: [:]]
            finalNodes << bMerge
            finalEdges << [from: trueTail.id, port: trueTail.port, to: "merge_branch"]
            if (falseTail != null) {
                finalEdges << [from: falseTail.id, port: falseTail.port, to: "merge_branch"]
            }
            wireLinear("merge_branch", "next", commonNodes)
        }
    }

    Map doc = [
        version           : 1,
        origin            : "Import from Visual Rule Builder",
        retriggerMode     : hasWaitInVrb ? "parallel" : "restart",
        logging           : ["triggers", "actions"],
        requiredExpression: [enabled: false, operator: "all", cancelPendingOnFalse: false, conditions: []],
        nodes             : finalNodes,
        edges             : finalEdges
    ]
    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : doc,
        deviceLabels: devLabels,
        warnings    : []
    ]
}

Map vrb2BuildTriggerNode(Map n, Map<Long, String> devLabels) {
    String tp = (n.type ?: "").toString().trim()
    Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]

    if (tp == "timeOfDay") {
        String tm = brNormalizeHHmm(cfg.timeOfDay, "08:00")
        return [node: [kind: "trigger", type: "timeOfDay", label: "At ${tm}", config: [time: tm]]]
    }
    if (tp == "sunriseSunset") {
        String tc = (cfg.triggerCondition ?: "sunset").toString()
        String anchor = tc.toLowerCase().contains("sunrise") ? "sunrise" : "sunset"
        int off = 0
        if (tc == "beforeSunrise") off = -Math.abs(brParseInt(cfg.minutesBeforeSunrise, 0))
        else if (tc == "afterSunrise") off = Math.abs(brParseInt(cfg.minutesAfterSunrise, 0))
        else if (tc == "beforeSunset") off = -Math.abs(brParseInt(cfg.minutesBeforeSunset, 0))
        else if (tc == "afterSunset") off = Math.abs(brParseInt(cfg.minutesAfterSunset, 0))
        String aLbl = anchor.capitalize()
        String lbl = (off == 0) ? "At ${aLbl}" : (off > 0 ? "${aLbl} +${off}m" : "${aLbl} ${off}m")
        return [node: [kind: "trigger", type: "sunriseSunset", label: lbl, config: [anchor: anchor, offsetMinutes: off]]]
    }
    if (tp == "systemMode") {
        Map mCfg = brExtractModesConfig(cfg.modes)
        if (mCfg == null) return [error: "Visual Rule Builder systemMode trigger has no modes configured."]
        return [node: [kind: "trigger", type: "systemMode", label: "Mode becomes ${(mCfg.modes ?: mCfg.modeIds).join(', ')}", config: mCfg]]
    }
    if (tp == "motion") {
        List<Long> devs = brSortedLongs(cfg.motionSensors)
        String rawEv = (cfg.motionSensorEvent ?: "Motion starts").toString()
        String evt = rawEv.toLowerCase().contains("stop") ? "inactive" : "active"
        int stays = rawEv.toLowerCase().contains("stay") ? ((brParseInt(cfg.motionStaysMinutes, 0) * 60) + brParseInt(cfg.motionStaysSeconds, 0)) : 0
        return [node: [kind: "trigger", type: "motion", label: "Motion ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: stays]]]
    }
    if (tp == "contact") {
        List<Long> devs = brSortedLongs(cfg.contactSensors)
        String rawEv = (cfg.contactSensorEvent ?: "Contact opens").toString()
        String evt = rawEv.toLowerCase().contains("clos") ? "closed" : "open"
        int stays = rawEv.toLowerCase().contains("stay") ? ((brParseInt(cfg.contactStaysMinutes, 0) * 60) + brParseInt(cfg.contactStaysSeconds, 0)) : 0
        return [node: [kind: "trigger", type: "contact", label: "Contact ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: stays]]]
    }
    if (tp == "presence") {
        List<Long> devs = brSortedLongs(cfg.presenceSensors)
        String rawEv = (cfg.presenceSensorEvent ?: "Someone arrives").toString()
        boolean everyoneLeaves = rawEv.toLowerCase().contains("leave")
        String evt = everyoneLeaves ? "not present" : "present"
        String mm = everyoneLeaves ? "all" : "any"
        return [node: [kind: "trigger", type: "presence", label: "${everyoneLeaves ? 'Everyone leaves' : 'Someone arrives'}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: mm, staysSeconds: 0]]]
    }
    if (tp == "acceleration") {
        List<Long> devs = brSortedLongs(cfg.accelerationSensors)
        String rawEv = (cfg.accelerationSensorEvent ?: "").toString()
        String evt = rawEv.toLowerCase().contains("stop") ? "inactive" : "active"
        int stays = rawEv.toLowerCase().contains("stay") ? ((brParseInt(cfg.accelerationStaysMinutes, 0) * 60) + brParseInt(cfg.accelerationStaysSeconds, 0)) : 0
        return [node: [kind: "trigger", type: "acceleration", label: "Acceleration ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: stays]]]
    }
    if (tp == "water") {
        List<Long> devs = brSortedLongs(cfg.waterSensors)
        String evt = (cfg.waterSensorEvent ?: "").toString().toLowerCase().contains("dry") ? "dry" : "wet"
        return [node: [kind: "trigger", type: "water", label: "Water ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    if (tp == "smoke") {
        List<Long> devs = brSortedLongs(cfg.smokeSensors)
        String evt = (cfg.smokeSensorEvent ?: "").toString().toLowerCase().contains("clear") ? "clear" : "detected"
        return [node: [kind: "trigger", type: "smoke", label: "Smoke ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    if (tp == "co") {
        List<Long> devs = brSortedLongs(cfg.coSensors)
        String evt = (cfg.coSensorEvent ?: "").toString().toLowerCase().contains("clear") ? "clear" : "detected"
        return [node: [kind: "trigger", type: "carbonMonoxide", label: "CO ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    if (tp == "alarm") {
        List<Long> devs = brSortedLongs(cfg.alarms)
        String evt = (cfg.alarmEvent ?: "").toString().toLowerCase().contains("off") ? "off" : "on"
        return [node: [kind: "trigger", type: "alarm", label: "Alarm ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    if (tp == "switch") {
        List<Long> devs = brSortedLongs(cfg.switches)
        String rawEv = (cfg.switchEvent ?: "Turns on").toString()
        String evt = rawEv.toLowerCase().contains("off") ? "off" : "on"
        int stays = rawEv.toLowerCase().contains("stay") ? ((brParseInt(cfg.switchStaysMinutes, 0) * 60) + brParseInt(cfg.switchStaysSeconds, 0)) : 0
        return [node: [kind: "trigger", type: "switch", label: "Switch ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: stays]]]
    }
    if (tp == "button") {
        List<Long> devs = brSortedLongs(cfg.buttons)
        String rawEv = (cfg.buttonEvent ?: "Pushed").toString().toLowerCase()
        String evt = rawEv.contains("held") ? "held" : (rawEv.contains("double") ? "doubleTapped" : (rawEv.contains("releas") ? "released" : "pushed"))
        int btnIdx = brParseInt(cfg.buttonIndex, 1)
        return [node: [kind: "trigger", type: "button", label: "Button #${btnIdx} ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, buttonNumber: btnIdx]]]
    }
    if (tp == "lock") {
        List<Long> devs = brSortedLongs(cfg.locks)
        String evt = (cfg.lockEvent ?: "Locked").toString().toLowerCase().contains("unlock") ? "unlocked" : "locked"
        return [node: [kind: "trigger", type: "lock", label: "Lock ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    if (tp == "shock") {
        List<Long> devs = brSortedLongs(cfg.shockSensors)
        String evt = (cfg.shockSensorEvent ?: "").toString().toLowerCase().contains("clear") ? "clear" : "detected"
        return [node: [kind: "trigger", type: "shock", label: "Shock ${evt}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: evt, matchMode: "any", staysSeconds: 0]]]
    }
    Map<String, Map> vrbNumTrig = [
        "temperature": [devKey: "temperatureSensors", evtKey: "temperatureSensorEvent", valKey: "temperature", label: "Temperature"],
        "humidity"   : [devKey: "humiditySensors",    evtKey: "humiditySensorEvent",    valKey: "humidity",    label: "Humidity"],
        "illuminance": [devKey: "illuminanceSensors", evtKey: "illuminanceSensorEvent", valKey: "illuminance", label: "Illuminance"],
        "power"      : [devKey: "powerMeters",        evtKey: "powerMeterEvent",        valKey: "power",       label: "Power"]
    ]
    if (vrbNumTrig.containsKey(tp)) {
        Map sp = vrbNumTrig[tp]
        List<Long> devs = brSortedLongs(cfg[sp.devKey as String])
        String rawEv = (cfg[sp.evtKey as String] ?: "").toString().toLowerCase()
        String op = rawEv.contains("below") ? "lt" : "gt"
        Double val = brParseDouble(cfg[sp.valKey as String])
        if (val == null) return [error: "Visual Rule Builder '${tp}' trigger is missing numeric threshold."]
        def cleanVal = (val == Math.floor(val)) ? val.intValue() : val
        int stays = (tp == "power" && rawEv.contains("stay")) ? ((brParseInt(cfg.powerStaysMinutes, 0) * 60) + brParseInt(cfg.powerStaysSeconds, 0)) : 0
        Map outCfg = [deviceIds: devs, operator: op, value: cleanVal, crossingOnly: true]
        if (stays > 0) outCfg.staysSeconds = stays
        return [node: [kind: "trigger", type: tp, label: "${sp.label} ${op == 'lt' ? '<' : '>'} ${cleanVal}", config: outCfg]]
    }

    return [error: "Unsupported Visual Rule Builder trigger type '${tp}'."]
}

Map vrb2BuildCondition(Map c, String condId) {
    String tp = (c.type ?: "").toString().trim()
    Map cfg = (c.config instanceof Map) ? (Map) c.config : [:]

    if (tp == "daysOfWeek") {
        Set<Integer> isoDays = new TreeSet<Integer>()
        brParseIntList(cfg.daysOfWeek).each { int d ->
            if (d == 0) isoDays.add(7)
            else if (d >= 1 && d <= 7) isoDays.add(d)
        }
        return [condition: [id: condId, type: "daysOfWeek", config: [days: new ArrayList<Integer>(isoDays)]]]
    }
    if (tp == "timeIsBetween") {
        String tc = (cfg.triggerCondition ?: "specificTimes").toString()
        if (tc == "sunriseToSunset") {
            return [condition: [id: condId, type: "timeBetween", config: [startType: "sunrise", startTime: "00:00", startOffsetMinutes: 0, endType: "sunset", endTime: "00:00", endOffsetMinutes: 0, crossesMidnight: "auto"]]]
        }
        if (tc == "sunsetToSunrise") {
            return [condition: [id: condId, type: "timeBetween", config: [startType: "sunset", startTime: "00:00", startOffsetMinutes: 0, endType: "sunrise", endTime: "00:00", endOffsetMinutes: 0, crossesMidnight: "true"]]]
        }
        String sTm = brNormalizeHHmm(cfg.startTime, "00:00")
        String eTm = brNormalizeHHmm(cfg.endTime, "00:00")
        return [condition: [id: condId, type: "timeBetween", config: [startType: "clock", startTime: sTm, startOffsetMinutes: 0, endType: "clock", endTime: eTm, endOffsetMinutes: 0, crossesMidnight: "auto"]]]
    }
    if (tp == "systemModeCondition") {
        Map mCfg = brExtractModesConfig(cfg.modes)
        if (mCfg == null) return [error: "Visual Rule Builder systemModeCondition has no modes."]
        return [condition: [id: condId, type: "systemMode", config: mCfg]]
    }
    if (tp == "motionCondition") {
        List<Long> devs = brSortedLongs(cfg.motionSensors)
        String st = (cfg.motionSensorState ?: "").toString().toLowerCase().contains("inactive") ? "inactive" : "active"
        return [condition: [id: condId, type: "motion", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "contactCondition") {
        List<Long> devs = brSortedLongs(cfg.contactSensors)
        String st = (cfg.contactSensorState ?: "").toString().toLowerCase().contains("clos") ? "closed" : "open"
        return [condition: [id: condId, type: "contact", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "presenceCondition") {
        List<Long> devs = brSortedLongs(cfg.presenceSensors)
        boolean noPres = (cfg.presenceSensorState ?: "").toString().toLowerCase().contains("no presence")
        String st = noPres ? "not present" : "present"
        String mm = noPres ? "any" : "all"
        return [condition: [id: condId, type: "presence", config: [deviceIds: devs, state: st, matchMode: mm]]]
    }
    if (tp == "accelerationCondition") {
        List<Long> devs = brSortedLongs(cfg.accelerationSensors)
        String st = (cfg.accelerationSensorState ?: "").toString().toLowerCase().startsWith("no ") ? "inactive" : "active"
        return [condition: [id: condId, type: "acceleration", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "waterCondition") {
        List<Long> devs = brSortedLongs(cfg.waterSensors)
        String st = (cfg.waterSensorState ?: "").toString().toLowerCase().contains("dry") ? "dry" : "wet"
        return [condition: [id: condId, type: "water", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "smokeCondition") {
        List<Long> devs = brSortedLongs(cfg.smokeSensors)
        String st = (cfg.smokeSensorState ?: "").toString().toLowerCase().contains("clear") ? "clear" : "detected"
        return [condition: [id: condId, type: "smoke", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "coCondition") {
        List<Long> devs = brSortedLongs(cfg.coSensors)
        String st = (cfg.coSensorState ?: "").toString().toLowerCase().contains("clear") ? "clear" : "detected"
        return [condition: [id: condId, type: "carbonMonoxide", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "switchCondition") {
        List<Long> devs = brSortedLongs(cfg.switches)
        String st = (cfg.switchState ?: "").toString().toLowerCase().contains("off") ? "off" : "on"
        return [condition: [id: condId, type: "switch", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    if (tp == "lockCondition") {
        List<Long> devs = brSortedLongs(cfg.locks)
        boolean unlocked = (cfg.lockState ?: "").toString().toLowerCase().contains("unlock")
        String st = unlocked ? "unlocked" : "locked"
        String mm = unlocked ? "any" : "all"
        return [condition: [id: condId, type: "lock", config: [deviceIds: devs, state: st, matchMode: mm]]]
    }
    if (tp == "thermostatModeCondition") {
        List<Long> devs = brSortedLongs(cfg.thermostats)
        String st = (cfg.thermostatMode ?: "heat").toString().toLowerCase()
        return [condition: [id: condId, type: "thermostatMode", config: [deviceIds: devs, state: st, matchMode: "any"]]]
    }
    Map<String, Map> vrbNumCond = [
        "temperatureCondition": [type: "temperature", devKey: "temperatureSensors", stKey: "temperatureSensorState", valKey: "temperature"],
        "humidityCondition"   : [type: "humidity",    devKey: "humiditySensors",    stKey: "humiditySensorState",    valKey: "humidity"],
        "illuminanceCondition": [type: "illuminance", devKey: "illuminanceSensors", stKey: "illuminanceSensorState", valKey: "illuminance"],
        "powerCondition"      : [type: "power",       devKey: "powerMeters",        stKey: "powerMeterState",        valKey: "power"]
    ]
    if (vrbNumCond.containsKey(tp)) {
        Map sp = vrbNumCond[tp]
        List<Long> devs = brSortedLongs(cfg[sp.devKey as String])
        String op = (cfg[sp.stKey as String] ?: "").toString().toLowerCase().contains("below") ? "lt" : "gt"
        Double val = brParseDouble(cfg[sp.valKey as String])
        if (val == null) return [error: "Visual Rule Builder '${tp}' condition is missing numeric value."]
        def cleanVal = (val == Math.floor(val)) ? val.intValue() : val
        return [condition: [id: condId, type: sp.type, config: [deviceIds: devs, operator: op, value: cleanVal, matchMode: "any"]]]
    }

    return [error: "Unsupported Visual Rule Builder condition type '${tp}'."]
}

Map vrb2BuildFlowStepNodes(Map n, Map<Long, String> devLabels) {
    String tp = (n.type ?: "").toString().trim()
    Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]

    if (tp == "sample") {
        return [nodes: []]
    }
    if (tp == "wait") {
        int totalMins = brParseInt(cfg.minutes, 0)
        int secs = brParseInt(cfg.seconds, 0)
        int hrs = (int) (totalMins / 60)
        int remM = totalMins % 60
        String lbl = "Delay ${hrs > 0 ? hrs + 'h ' : ''}${remM > 0 ? remM + 'm ' : ''}${secs > 0 || (hrs == 0 && remM == 0) ? secs + 's' : ''}".trim()
        return [nodes: [[kind: "wait", type: "delay", label: lbl, config: [hours: hrs, minutes: remM, seconds: secs]]]]
    }
    if (tp == "cancelWait") {
        return [nodes: [[kind: "action", type: "cancelPendingWaits", label: "Cancel Pending Waits", config: [:]]]]
    }
    if (tp == "turnOn") {
        List<Long> devs = brSortedLongs(cfg.switches)
        return [nodes: [[kind: "action", type: "turnOn", label: "On: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs]]]]
    }
    if (tp == "turnOff") {
        List<Long> devs = brSortedLongs(cfg.switches)
        return [nodes: [[kind: "action", type: "turnOff", label: "Off: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs]]]]
    }
    if (tp == "toggle") {
        List<Long> devs = brSortedLongs(cfg.switches)
        return [nodes: [[kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs]]]]
    }
    if (tp == "setBrightness") {
        List<Long> devs = brSortedLongs(cfg.dimmers)
        int lvl = Math.min(Math.max(brParseInt(cfg.brightness, 100), 0), 100)
        return [nodes: [[kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, level: lvl]]]]
    }
    if (tp == "setColorTemp") {
        List<Long> devs = brSortedLongs(cfg.colorTempBulbs)
        int ct = Math.min(Math.max(brParseInt(cfg.colorTemp, 2700), 1500), 9000)
        return [nodes: [[kind: "action", type: "setColorTemperature", label: "CT ${ct}K: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, colorTemperature: ct]]]]
    }
    if (tp == "setColor") {
        List<Long> devs = brSortedLongs(cfg.colorBulbs)
        Map col = (cfg.color instanceof Map) ? (Map) cfg.color : [:]
        int h = Math.min(Math.max(brParseInt(col.h, 11), 0), 100)
        int s = Math.min(Math.max(brParseInt(col.s, 100), 0), 100)
        int b = Math.min(Math.max(brParseInt(col.b, 100), 0), 100)
        return [nodes: [[kind: "action", type: "setColor", label: "Color (${h},${s} @ ${b}%): ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, mode: "custom", hue: h, saturation: s, level: b]]]]
    }
    if (tp == "setLightEffect") {
        List<Long> devs = brSortedLongs(cfg.effectDevices)
        int eff = Math.max(brParseInt(cfg.effectId, 1), 1)
        return [nodes: [[kind: "action", type: "setLightEffect", label: "Light Effect #${eff}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, effectId: eff]]]]
    }
    if (tp == "lock" || tp == "unlock") {
        List<Long> devs = brSortedLongs(cfg.locks)
        return [nodes: [[kind: "action", type: tp, label: "${tp.capitalize()}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs]]]]
    }
    if (tp == "turnOnAlarm" || tp == "turnOffAlarm") {
        List<Long> devs = brSortedLongs(cfg.alarms)
        String cmd = (tp == "turnOffAlarm") ? "off" : "both"
        return [nodes: [[kind: "action", type: "controlSiren", label: "Alarm (${cmd}): ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, command: cmd]]]]
    }
    if (tp == "openValve" || tp == "closeValve") {
        List<Long> devs = brSortedLongs(cfg.valves)
        String cmd = (tp == "closeValve") ? "close" : "open"
        return [nodes: [[kind: "action", type: "controlValve", label: "${cmd.capitalize()} Valve: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, command: cmd]]]]
    }
    if (tp == "openGarageDoor" || tp == "closeGarageDoor") {
        List<Long> devs = brSortedLongs(cfg.garageDoors)
        String cmd = (tp == "closeGarageDoor") ? "close" : "open"
        return [nodes: [[kind: "action", type: "controlGarageDoor", label: "${cmd.capitalize()} Door: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, command: cmd]]]]
    }
    if (tp == "openWindowShade" || tp == "closeWindowShade") {
        List<Long> devs = brSortedLongs(cfg.windowShades)
        boolean isClose = (tp == "closeWindowShade")
        return [nodes: [[kind: "action", type: (isClose ? "closeShade" : "openShade"), label: "${isClose ? 'Close' : 'Open'} Shade: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs]]]]
    }
    if (tp == "pushButton") {
        List<Long> devs = brSortedLongs(cfg.button ?: cfg.buttons)
        String rawAct = (cfg.buttonAction ?: "Push").toString().toLowerCase()
        String act = rawAct.contains("hold") ? "hold" : (rawAct.contains("double") ? "doubleTap" : (rawAct.contains("release") ? "release" : "push"))
        int btnIdx = Math.max(brParseInt(cfg.buttonIndex, 1), 1)
        return [nodes: [[kind: "action", type: "pushButton", label: "Button ${act} #${btnIdx}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, action: act, buttonNumber: btnIdx]]]]
    }
    if (tp == "sendNotification") {
        List<Long> devs = brSortedLongs(cfg.notificationDevices)
        String msg = (cfg.notificationMessage ?: "").toString()
        return [nodes: [[kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, message: msg]]]]
    }
    if (tp == "speakNotification") {
        List<Long> devs = brSortedLongs(cfg.speechDevices)
        String msg = (cfg.speakMessage ?: "").toString()
        return [nodes: [[kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, message: msg]]]]
    }
    if (tp == "controlPlayer") {
        List<Long> devs = brSortedLongs(cfg.musicPlayers)
        String mpAct = (cfg.musicPlayerAction ?: "play").toString()
        if (mpAct == "setVolume") {
            int vol = Math.min(Math.max(brParseInt(cfg.musicPlayerVolume, 50), 0), 100)
            return [nodes: [[kind: "action", type: "setVolume", label: "Set Volume ${vol}%: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, volume: vol]]]]
        }
        if (mpAct == "mute") {
            return [nodes: [[kind: "action", type: "setVolume", label: "Mute: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, volume: 0, mute: "mute"]]]]
        }
        return [nodes: [[kind: "action", type: "controlPlayer", label: "Media (${mpAct}): ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, command: mpAct]]]]
    }
    if (tp == "controlThermostat") {
        List<Long> devs = brSortedLongs(cfg.thermostats)
        Map outCfg = [deviceIds: devs]
        if (cfg.setThermostatMode == true || cfg.thermostatMode) {
            if (cfg.thermostatMode) outCfg.thermostatMode = cfg.thermostatMode.toString()
        }
        if (cfg.setThermostatFanMode == true || cfg.thermostatFanMode) {
            if (cfg.thermostatFanMode) outCfg.fanMode = cfg.thermostatFanMode.toString()
        }
        if ((cfg.setThermostatHeatingSetpoint == true || cfg.thermostatHeatingSetpoint != null) && brParseDouble(cfg.thermostatHeatingSetpoint) != null) {
            outCfg.heatingSetpoint = brParseDouble(cfg.thermostatHeatingSetpoint)
        }
        if ((cfg.setThermostatCoolingSetpoint == true || cfg.thermostatCoolingSetpoint != null) && brParseDouble(cfg.thermostatCoolingSetpoint) != null) {
            outCfg.coolingSetpoint = brParseDouble(cfg.thermostatCoolingSetpoint)
        }
        return [nodes: [[kind: "action", type: "controlThermostat", label: "Thermostat: ${brSummarizeDevs(devs, devLabels)}", config: outCfg]]]
    }
    if (tp == "setFanSpeed") {
        List<Long> devs = brSortedLongs(cfg.fans)
        String spd = (cfg.fanSpeed ?: "auto").toString()
        return [nodes: [[kind: "action", type: "setFanSpeed", label: "Fan (${spd}): ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, speed: spd]]]]
    }
    if (tp == "setMode" || tp == "setModeUnlessAway") {
        String rawM = (cfg.mode ?: "").toString().replaceAll(/^.*-(\d+)$/, '$1')
        Map mCfg = brExtractModesConfig(rawM)
        if (mCfg == null) return [error: "Visual Rule Builder '${tp}' action is missing mode ID."]
        Long mId = !((List) mCfg.modeIds).isEmpty() ? (mCfg.modeIds[0] as Long) : null
        String mNm = !((List) mCfg.modes).isEmpty() ? (mCfg.modes[0] as String) : ""
        Map outCfg = [modeId: mId, modeName: mNm]
        if (tp == "setModeUnlessAway") outCfg.unlessAway = true
        return [nodes: [[kind: "action", type: "setMode", label: "Set Mode: ${mNm ?: mId}${tp == 'setModeUnlessAway' ? ' (unless Away)' : ''}", config: outCfg]]]
    }
    if (tp == "exitAwayMode") {
        return [nodes: [[kind: "action", type: "setMode", label: "Exit Away Mode", config: [exitAway: true]]]]
    }
    if (tp == "runRule") {
        Long targetId = (cfg.appId != null && cfg.appId.toString().isLong()) ? cfg.appId.toString().toLong() : null
        if (targetId == null || targetId <= 0L) return [error: "Visual Rule Builder 'runRule' action is missing target appId."]
        def childMatch = findFlowChildApp(targetId)
        if (childMatch != null) {
            return [nodes: [[kind: "action", type: "runFlow", label: "Run Flow #${targetId}", config: [targetType: "flow", operation: "run", targetFlowId: targetId, bypassConditions: true]]]]
        }
        Map rmHit = (buildRuleMachineCatalog() ?: []).find { (it.id as Long) == targetId }
        if (rmHit != null) {
            return [nodes: [[kind: "action", type: "runFlow", label: "Run RM Rule #${targetId}", config: [targetType: "ruleMachine", operation: "run", targetFlowId: targetId, rmVersion: (rmHit.rmVersion ?: "5.0")]]]]
        }
        return [error: "Visual Rule Builder 'runRule' targets external App #${targetId}, which is not a Flow or Rule Machine rule."]
    }
    if (tp == "repeatAction") {
        int hrs = Math.max(brParseInt(cfg.hours, 0), 0)
        int mins = Math.max(brParseInt(cfg.minutes, 0), 0)
        int secs = Math.max(brParseInt(cfg.seconds, 0), 0)
        Map innerRaw = (cfg.action instanceof Map) ? (Map) cfg.action : null
        if (innerRaw == null) return [error: "Visual Rule Builder 'repeatAction' is missing inner action."]
        Map innerRes = vrb2BuildFlowStepNodes([kind: "action", type: innerRaw.type, config: innerRaw.config ?: [:]], devLabels)
        if (innerRes.error) return [error: innerRes.error]
        List<Map> innerList = (List<Map>) innerRes.nodes
        if (innerList.isEmpty()) return [error: "Visual Rule Builder 'repeatAction' inner action produced no executable action."]
        Map innerFirst = innerList[0]
        Map swRaw = (cfg.stopWhen instanceof Map) ? (Map) cfg.stopWhen : [:]
        String swOp = (swRaw.type?.toString() == "any") ? "any" : "all"
        List<Map> swConds = []
        int scIdx = 1
        for (def scObj : ((swRaw.conditions instanceof List) ? (List) swRaw.conditions : [])) {
            if (!(scObj instanceof Map)) continue
            Map scRes = vrb2BuildCondition((Map) scObj, "rsc_${scIdx++}")
            if (scRes.error) return [error: scRes.error]
            swConds << (Map) scRes.condition
        }
        return [nodes: [[
            kind  : "action",
            type  : "repeatAction",
            label : "Repeat (${innerFirst.label ?: innerFirst.type})",
            config: [
                hours        : hrs,
                minutes      : mins,
                seconds      : secs,
                maxIterations: 0,
                action       : [type: innerFirst.type, config: innerFirst.config ?: [:]],
                stopWhen     : [operator: swOp, conditions: swConds]
            ]
        ]]]
    }

    return [error: "Unsupported Visual Rule Builder action type '${tp}'."]
}

// =============================================================================
// Simple Automation Rules 1.2 Importer
// =============================================================================

Map translateSimpleAutomationRuleStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    if (appTypeName && !appTypeName.toLowerCase().contains("simple automation")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Simple Automation Rule."]
    }

    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = (valMap.newName ?: stMap.appName ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Simple Automation Rule #${sourceAppId ?: ''}").toString()
    cleanName = cleanName.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").trim()
    if (!cleanName) cleanName = "Simple Automation Rule #${sourceAppId ?: ''}"

    Boolean logOn = brParseBool(valMap.logging, true)
    List<String> loggingList = logOn ? ["triggers", "actions"] : []
    List<String> warnings = []

    Map reqExpr = extractCommonRestrictions(instApp, valMap, devIdsMap)

    List<Long> targetDevs = devIdsMap["lights"]
        ?: devIdsMap["locks"]
        ?: devIdsMap["lock"]
        ?: devIdsMap["doors"]
        ?: devIdsMap["garageDoors"]
        ?: devIdsMap["garageDoor"]
        ?: devIdsMap["door"]
        ?: devIdsMap["shades"]
        ?: devIdsMap["windowShades"]
        ?: devIdsMap["shade"]
        ?: devIdsMap["valves"]
        ?: devIdsMap["valve"]
        ?: []
    if (targetDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Simple Automation Rule #${sourceAppId} has no target devices selected."]
    }

    String how = (valMap.howToTrigger ?: "").toString().trim()
    String howLow = how.toLowerCase()
    String rawAct = (valMap.action ?: "").toString().trim()
    if (howLow.contains("button") && brParseBool(valMap.toggle, false) && rawAct in ["Turn On", "Turn Off", ""]) {
        rawAct = "Toggle"
    }

    Map actPair = sarBuildActionPairs(rawAct, targetDevs, valMap, devLabels)
    if (actPair.error) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: actPair.error as String]
    }
    List<Map> onNodes = (List<Map>) actPair.onNodes
    List<Map> antiNodes = (List<Map>) actPair.antiNodes

    List<Map> nodes = []
    int delayMin = Math.max(brParseInt(valMap.delayMinutes, 0), 0)
    Boolean stopOnOpposite = brParseBool(valMap.stop, false)
    Boolean useOffTimer = brParseBool(valMap.useMinutes, false)
    int offMin = Math.max(brParseInt(valMap.minutes, 0), 0)

    if (how == "At a Specific Time" || howLow.contains("specific time")) {
        String atT = (valMap.atT ?: "time").toString().trim().toLowerCase()
        if (atT == "variable") {
            String vName = (valMap.timeVariable ?: "DateTime variable").toString().trim()
            String vTm = brResolveHubVarTimeHHmm(vName, "08:00")
            boolean hvOk = false
            try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(vName) } catch (Exception ignored) {}
            if (hvOk) {
                nodes << [kind: "trigger", type: "timeOfDay", label: "At %${vName}%", config: [timeSource: "variable", timeVariable: vName, time: vTm]]
            } else {
                warnings << "Not 100% identical: DateTime variable '${vName}' was not found in Hub Variables. Closest match applied: Imported as fixed Time of Day '${vTm}'."
                nodes << [kind: "trigger", type: "timeOfDay", label: "At ${vTm} (${vName})", config: [time: vTm]]
            }
        } else if (atT == "sunrise" || atT == "sunset") {
            int off = (atT == "sunrise") ? brParseInt(valMap.sunriseOffset, 0) : brParseInt(valMap.sunsetOffset, 0)
            String lbl = (off == 0) ? "At ${atT.capitalize()}" : "${atT.capitalize()} ${off > 0 ? '+' + off : off}m"
            nodes << [kind: "trigger", type: "sunriseSunset", label: lbl, config: [anchor: atT, offsetMinutes: off]]
        } else {
            String rawTm = (valMap.atTime ?: "").toString().trim()
            if (!rawTm) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Simple Automation Rule has no trigger time configured."]
            String tm = brNormalizeHHmm(rawTm, "08:00")
            nodes << [kind: "trigger", type: "timeOfDay", label: "At ${tm}", config: [time: tm]]
        }
        onNodes.each { nodes << new LinkedHashMap(it) }

        String at2T = (valMap.at2T ?: "").toString().trim().toLowerCase()
        String rawTm2 = (valMap.at2Time ?: "").toString().trim()
        boolean hasSecondTime = (at2T in ["sunrise", "sunset"]) || (at2T == "time" && !rawTm2.isEmpty())
        if (at2T == "variable" && !antiNodes.isEmpty()) {
            String vName2 = (valMap.timeVariable2 ?: "DateTime variable").toString().trim()
            String vTm2 = brResolveHubVarTimeHHmm(vName2, "23:00")
            boolean hvOk2 = false
            try { hvOk2 = (getAllGlobalVars() ?: [:]).containsKey(vName2) } catch (Exception ignored) {}
            if (hvOk2) {
                nodes << [kind: "wait", type: "waitUntilTime", label: "Wait until %${vName2}%", config: [timeType: "variable", timeVariable: vName2, time: vTm2, offsetMinutes: 0]]
            } else {
                warnings << "Not 100% identical: Secondary DateTime variable '${vName2}' was not found in Hub Variables. Closest match applied: Imported as Wait Until '${vTm2}'."
                nodes << [kind: "wait", type: "waitUntilTime", label: "Wait until ${vTm2} (${vName2})", config: [timeType: "clock", time: vTm2, offsetMinutes: 0]]
            }
            antiNodes.each { nodes << new LinkedHashMap(it) }
        } else if (hasSecondTime && !antiNodes.isEmpty()) {
            if (at2T in ["sunrise", "sunset"]) {
                int off2 = (at2T == "sunrise") ? brParseInt(valMap.sunriseOffset2 ?: valMap.at2SunriseOffset, 0) : brParseInt(valMap.sunsetOffset2 ?: valMap.at2SunsetOffset, 0)
                nodes << [kind: "wait", type: "waitUntilTime", label: (off2 == 0 ? "Wait until ${at2T.capitalize()}" : "Wait until ${at2T.capitalize()} ${off2 > 0 ? '+' + off2 : off2}m"), config: [timeType: at2T, time: "00:00", offsetMinutes: off2]]
            } else {
                String tm2 = brNormalizeHHmm(rawTm2, "23:00")
                nodes << [kind: "wait", type: "waitUntilTime", label: "Wait until ${tm2}", config: [timeType: "clock", time: tm2, offsetMinutes: 0]]
            }
            antiNodes.each { nodes << new LinkedHashMap(it) }
        }
    } else if (howLow.contains("button")) {
        List<Long> bDevs = devIdsMap["buttonDev"] ?: devIdsMap["button"] ?: []
        if (bDevs.isEmpty()) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Simple Automation Rule button trigger has no button device selected."]
        String rawBEvt = (valMap.buttonEvt ?: "pushed").toString().toLowerCase()
        String bEvt = rawBEvt.contains("held") ? "held" : (rawBEvt.contains("double") ? "doubleTapped" : (rawBEvt.contains("releas") ? "released" : "pushed"))
        int btnNo = brParseInt(valMap.buttonNo ?: valMap.btnNo, 0)
        nodes << [kind: "trigger", type: "button", label: (btnNo > 0 ? "Button #${btnNo} ${bEvt}" : "Any Button ${bEvt}"), config: [deviceIds: bDevs, event: bEvt, buttonNumber: btnNo]]
        onNodes.each { nodes << new LinkedHashMap(it) }
    } else if (how in ["Temperature", "Humidity", "Illuminance"] || howLow in ["temperature", "humidity", "illuminance"]) {
        Map<String, Map> sarNumMap = [
            "temperature": [type: "temperature", devKey: "tempDev",  relKey: "tempRel",  valKey: "tempLevel",  lbl: "Temperature"],
            "humidity"   : [type: "humidity",    devKey: "humidDev", relKey: "humidRel", valKey: "humidLevel", lbl: "Humidity"],
            "illuminance": [type: "illuminance", devKey: "luxDev",   relKey: "luxRel",   valKey: "luxLevel",   lbl: "Illuminance"]
        ]
        Map sp = sarNumMap[howLow]
        List<Long> nDevs = devIdsMap[sp.devKey as String] ?: []
        Double thr = brParseDouble(valMap[sp.valKey as String])
        if (nDevs.isEmpty() || thr == null) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Simple Automation Rule '${sp.lbl}' trigger is missing sensor or threshold."]
        }
        String rawRel = (valMap[sp.relKey as String] ?: "lt").toString().toLowerCase()
        String op = (rawRel == "gt" || rawRel == "gte" || rawRel == ">=") ? "gte" : "lte"
        def cleanThr = (thr == Math.floor(thr)) ? thr.intValue() : thr
        nodes << [kind: "trigger", type: sp.type, label: "${sp.lbl} ${op == 'gte' ? '>=' : '<='} ${cleanThr}", config: [deviceIds: nDevs, operator: op, value: cleanThr, crossingOnly: true]]
        onNodes.each { nodes << new LinkedHashMap(it) }
    } else if (how == "Mode Changes" || how == "Mode Transition" || howLow.contains("mode")) {
        def targetM = (how == "Mode Transition") ? valMap.toMode : valMap.onMode
        Map mCfg = brExtractModesConfig(targetM)
        if (mCfg == null) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Simple Automation Rule mode trigger has no target mode selected."]
        String trigLbl = "Mode becomes ${(mCfg.modes ?: mCfg.modeIds).join(', ')}"
        if (how == "Mode Transition" && valMap.fromMode) {
            Map fromMCfg = brExtractModesConfig(valMap.fromMode)
            if (fromMCfg != null) {
                if (fromMCfg.modeIds) mCfg.fromModeIds = fromMCfg.modeIds
                if (fromMCfg.modes) mCfg.fromModes = fromMCfg.modes
                trigLbl = "Mode ${(fromMCfg.modes ?: fromMCfg.modeIds).join(', ')} -> ${(mCfg.modes ?: mCfg.modeIds).join(', ')}"
            }
        }
        nodes << [kind: "trigger", type: "systemMode", label: trigLbl, config: mCfg]
        onNodes.each { nodes << new LinkedHashMap(it) }
        if (stopOnOpposite && valMap.offMode && !(valMap.offMode instanceof Boolean) && valMap.offMode.toString().trim() != "" && valMap.offMode.toString() != "true" && valMap.offMode.toString() != "false") {
            Map offMCfg = brExtractModesConfig(valMap.offMode)
            if (offMCfg != null && !antiNodes.isEmpty()) {
                nodes << [kind: "wait", type: "waitForConditions", label: "Wait for Mode ${(offMCfg.modes ?: offMCfg.modeIds).join(', ')}", config: [operator: "all", staysSeconds: 0, timeoutSeconds: 0, conditions: [[id: "wc_mode", type: "systemMode", config: offMCfg]]]]
                antiNodes.each { nodes << new LinkedHashMap(it) }
            }
        }
    } else if (howLow.contains("hsm") || howLow.contains("safety monitor")) {
        List<String> sts = brExtractHsmStatuses(valMap.hsmStatus ?: valMap.hsm ?: how)
        if (sts.isEmpty()) sts = ["any"]
        nodes << [kind: "trigger", type: "hsmStatus", label: "HSM Status: ${sts.join(', ')}", config: [statuses: sts]]
        onNodes.each { nodes << new LinkedHashMap(it) }
    } else {
        // Binary device triggers: Motion, Contact, Arrival/Departure, Switches, Water Leak, Lock, Smoke, CO, Acceleration, Shock
        String bType = null
        List<Long> bDevs = []
        String evt = null
        String oppEvt = null
        if (howLow.contains("motion")) {
            bType = "motion"
            bDevs = devIdsMap["motionDev"] ?: devIdsMap["motion"] ?: []
            evt = (valMap.motionEvt ?: "active").toString().toLowerCase().contains("inactive") ? "inactive" : "active"
            oppEvt = (evt == "active") ? "inactive" : "active"
        } else if (howLow.contains("contact")) {
            bType = "contact"
            bDevs = devIdsMap["contactDev"] ?: devIdsMap["contact"] ?: []
            evt = (valMap.contactEvt ?: "open").toString().toLowerCase().contains("clos") ? "closed" : "open"
            oppEvt = (evt == "open") ? "closed" : "open"
        } else if (howLow.contains("arrival") || howLow.contains("departure") || howLow.contains("presence")) {
            bType = "presence"
            bDevs = devIdsMap["presenceDev"] ?: devIdsMap["presence"] ?: []
            evt = (valMap.presenceEvt ?: "present").toString().toLowerCase().contains("not") ? "not present" : "present"
            oppEvt = (evt == "present") ? "not present" : "present"
        } else if (howLow.contains("switch")) {
            bType = "switch"
            bDevs = devIdsMap["switchDev"] ?: devIdsMap["switch"] ?: []
            evt = (valMap.switchEvt ?: "on").toString().toLowerCase() == "off" ? "off" : "on"
            oppEvt = (evt == "on") ? "off" : "on"
        } else if (howLow.contains("water") || howLow.contains("leak")) {
            bType = "water"
            bDevs = devIdsMap["waterDev"] ?: devIdsMap["water"] ?: []
            evt = (valMap.waterEvt ?: "wet").toString().toLowerCase().contains("dry") ? "dry" : "wet"
            oppEvt = (evt == "wet") ? "dry" : "wet"
        } else if (howLow.contains("lock")) {
            bType = "lock"
            bDevs = devIdsMap["lockDev"] ?: devIdsMap["lock"] ?: []
            evt = (valMap.lockEvt ?: "locked").toString().toLowerCase().contains("unlock") ? "unlocked" : "locked"
            oppEvt = (evt == "locked") ? "unlocked" : "locked"
        } else if (howLow.contains("smoke")) {
            bType = "smoke"
            bDevs = devIdsMap["smokeDev"] ?: devIdsMap["smoke"] ?: []
            evt = (valMap.smokeEvt ?: "detected").toString().toLowerCase().contains("clear") ? "clear" : "detected"
            oppEvt = (evt == "detected") ? "clear" : "detected"
        } else if (howLow.contains("carbon") || howLow == "co") {
            bType = "carbonMonoxide"
            bDevs = devIdsMap["coDev"] ?: devIdsMap["carbonMonoxideDev"] ?: []
            evt = (valMap.coEvt ?: "detected").toString().toLowerCase().contains("clear") ? "clear" : "detected"
            oppEvt = (evt == "detected") ? "clear" : "detected"
        } else if (howLow.contains("accel")) {
            bType = "acceleration"
            bDevs = devIdsMap["accelDev"] ?: devIdsMap["accelerationDev"] ?: []
            evt = (valMap.accelEvt ?: "active").toString().toLowerCase().contains("inactive") ? "inactive" : "active"
            oppEvt = (evt == "active") ? "inactive" : "active"
        } else if (howLow.contains("shock")) {
            bType = "shock"
            bDevs = devIdsMap["shockDev"] ?: devIdsMap["shock"] ?: []
            evt = "detected"
            oppEvt = "clear"
        }

        if (!bType || bDevs.isEmpty()) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Unsupported or unconfigured Simple Automation Rule trigger ('${how ?: 'none'}')."]
        }

        String trigMm = (bType == "presence" && evt == "not present" && bDevs.size() > 1) ? "all" : "any"
        nodes << [kind: "trigger", type: bType, label: "${bType.capitalize()} ${evt}: ${brSummarizeDevs(bDevs, devLabels)}", config: [deviceIds: bDevs, event: evt, matchMode: trigMm, staysSeconds: 0]]
        if (delayMin > 0) {
            int dh = (int) (delayMin / 60)
            int dm = delayMin % 60
            nodes << [kind: "wait", type: "delay", label: "Delay ${dh > 0 ? dh + 'h ' : ''}${dm}m".trim(), config: [hours: dh, minutes: dm, seconds: 0]]
        }
        onNodes.each { nodes << new LinkedHashMap(it) }

        if (stopOnOpposite && oppEvt != null && !antiNodes.isEmpty()) {
            int holdSec = (useOffTimer && offMin > 0) ? (offMin * 60) : 0
            String oppMm = (bDevs.size() > 1 && oppEvt in ["inactive", "closed", "not present", "off", "dry", "clear", "locked"]) ? "all" : "any"
            String holdSuffix = (holdSec > 0) ? " for ${offMin}m" : ""
            nodes << [
                kind  : "wait",
                type  : "waitForConditions",
                label : "Wait: ${bType} ${oppEvt}${holdSuffix}",
                config: [
                    operator      : "all",
                    staysSeconds  : holdSec,
                    timeoutSeconds: 0,
                    conditions    : [[id: "wc_1", type: bType, config: [deviceIds: bDevs, state: oppEvt, matchMode: oppMm]]]
                ]
            ]
            antiNodes.each { nodes << new LinkedHashMap(it) }
        } else if (useOffTimer && offMin > 0 && !antiNodes.isEmpty()) {
            int oh = (int) (offMin / 60)
            int om = offMin % 60
            nodes << [kind: "wait", type: "delay", label: "Delay ${oh > 0 ? oh + 'h ' : ''}${om}m".trim(), config: [hours: oh, minutes: om, seconds: 0]]
            antiNodes.each { nodes << new LinkedHashMap(it) }
        }
    }

    nodes[0].id = "trig_1"
    nodes[0].x = 340
    nodes[0].y = 70
    List<Map> edges = []
    int actSeq = 1
    int waitSeq = 1
    for (int i = 1; i < nodes.size(); i++) {
        Map n = nodes[i]
        n.id = (n.kind == "wait") ? "wait_${waitSeq++}" : "act_${actSeq++}"
        n.x = 340
        n.y = 70 + (i * 128)
        edges << [from: nodes[i - 1].id, port: "next", to: n.id]
    }

    Map doc = [
        version           : 1,
        origin            : "Import from Simple Automation Rules",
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

Map sarBuildActionPairs(String rawAct, List<Long> devs, Map<String, Object> valMap, Map<Long, String> devLabels) {
    String actLow = (rawAct ?: "").toLowerCase().trim()
    String devSummary = brSummarizeDevs(devs, devLabels)
    if (!actLow) return [error: "Simple Automation Rule has no action selected."]

    if (actLow == "turn on") {
        return [
            onNodes  : [[kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]],
            antiNodes: [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow == "turn off") {
        return [
            onNodes  : [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]],
            antiNodes: [[kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow == "toggle") {
        return [
            onNodes  : [[kind: "action", type: "toggle", label: "Toggle: ${devSummary}", config: [deviceIds: devs]]],
            antiNodes: [[kind: "action", type: "toggle", label: "Toggle: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow in ["turn on & set level", "turn on and set level", "set level"]) {
        int lvl = Math.min(Math.max(brParseInt(valMap.level, 100), 0), 100)
        Double fade = brParseDouble(valMap.fade)
        Map dimCfg = [deviceIds: devs, level: lvl]
        if (fade != null && fade > 0d) dimCfg.duration = fade
        List<Map> onList = []
        if (actLow.startsWith("turn on")) {
            onList << [kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]
        }
        onList << [kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${devSummary}", config: dimCfg]
        return [
            onNodes  : onList,
            antiNodes: [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow in ["turn on & set color", "turn on and set color", "set color"]) {
        String rawCol = (valMap.color ?: "").toString().trim()
        boolean isRand = rawCol.toLowerCase().contains("random")
        Map hs = brResolveHubitatColor(rawCol, (valMap.colorHex ?: valMap.colorH ?: "").toString())
        int cLvl = Math.min(Math.max(brParseInt(valMap.colorLevel ?: valMap.level, 100), 0), 100)
        List<Map> onList = []
        if (actLow.startsWith("turn on")) {
            onList << [kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]
        }
        onList << [kind: "action", type: "setColor", label: "Color (${isRand ? 'Random' : (rawCol ?: 'Custom')} @ ${cLvl}%): ${devSummary}", config: [deviceIds: devs, mode: (isRand ? "random" : "custom"), hue: hs.hue, saturation: hs.saturation, level: cLvl]]
        return [
            onNodes  : onList,
            antiNodes: [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow in ["turn on & set temperature", "turn on & set color temperature", "turn on and set color temperature", "set color temperature", "set temperature"]) {
        int ct = Math.min(Math.max(brParseInt(valMap.temperature ?: valMap.colorTemp, 2700), 1500), 9000)
        Map ctCfg = [deviceIds: devs, colorTemperature: ct]
        if (valMap.level != null && valMap.level.toString().trim() != "") {
            ctCfg.level = Math.min(Math.max(brParseInt(valMap.level, 100), 0), 100)
        }
        List<Map> onList = []
        if (actLow.startsWith("turn on")) {
            onList << [kind: "action", type: "turnOn", label: "On: ${devSummary}", config: [deviceIds: devs]]
        }
        onList << [kind: "action", type: "setColorTemperature", label: "CT ${ct}K: ${devSummary}", config: ctCfg]
        return [
            onNodes  : onList,
            antiNodes: [[kind: "action", type: "turnOff", label: "Off: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow == "lock" || actLow == "unlock") {
        String opp = (actLow == "lock") ? "unlock" : "lock"
        return [
            onNodes  : [[kind: "action", type: actLow, label: "${actLow.capitalize()}: ${devSummary}", config: [deviceIds: devs]]],
            antiNodes: [[kind: "action", type: opp, label: "${opp.capitalize()}: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }
    if (actLow in ["open", "close", "open shade", "close shade", "open garage door", "close garage door", "open valve", "close valve"]) {
        boolean isClose = actLow.startsWith("close")
        def sampleDev = !devs.isEmpty() ? resolveAuthorizedDevice(devs[0]) : null
        boolean isValve = actLow.contains("valve") || ((sampleDev != null) && sampleDev.hasCapability("Valve") && !sampleDev.hasCapability("WindowShade"))
        boolean isGarage = actLow.contains("door") || ((sampleDev != null) && (sampleDev.hasCapability("GarageDoorControl") || sampleDev.hasCapability("DoorControl")) && !sampleDev.hasCapability("WindowShade"))
        if (isValve) {
            return [
                onNodes  : [[kind: "action", type: "controlValve", label: "${isClose ? 'Close' : 'Open'} Valve: ${devSummary}", config: [deviceIds: devs, command: (isClose ? "close" : "open")]]],
                antiNodes: [[kind: "action", type: "controlValve", label: "${isClose ? 'Open' : 'Close'} Valve: ${devSummary}", config: [deviceIds: devs, command: (isClose ? "open" : "close")]]]
            ]
        }
        if (isGarage) {
            return [
                onNodes  : [[kind: "action", type: "controlGarageDoor", label: "${isClose ? 'Close' : 'Open'} Door: ${devSummary}", config: [deviceIds: devs, command: (isClose ? "close" : "open")]]],
                antiNodes: [[kind: "action", type: "controlGarageDoor", label: "${isClose ? 'Open' : 'Close'} Door: ${devSummary}", config: [deviceIds: devs, command: (isClose ? "open" : "close")]]]
            ]
        }
        return [
            onNodes  : [[kind: "action", type: (isClose ? "closeShade" : "openShade"), label: "${isClose ? 'Close' : 'Open'} Shade: ${devSummary}", config: [deviceIds: devs]]],
            antiNodes: [[kind: "action", type: (isClose ? "openShade" : "closeShade"), label: "${isClose ? 'Open' : 'Close'} Shade: ${devSummary}", config: [deviceIds: devs]]]
        ]
    }

    return [error: "Unsupported Simple Automation Rule action '${rawAct}'."]
}

// =============================================================================
// Notifier 2.0 (Notifications) Importer
// =============================================================================

Map translateNotifierStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    if (appTypeName && !(appTypeName.toLowerCase().contains("notifier") || appTypeName.toLowerCase().contains("notification"))) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Notifier 2.0 rule."]
    }

    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = (valMap.origLabel ?: valMap.newName ?: stMap.appName ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Notifier #${sourceAppId ?: ''}").toString()
    cleanName = cleanName.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").trim()
    if (!cleanName) cleanName = "Notifier #${sourceAppId ?: ''}"

    Boolean logOn = brParseBool(valMap.logging, true)
    List<String> loggingList = logOn ? ["triggers", "actions"] : []
    List<String> warnings = []

    Map reqExpr = extractCommonRestrictions(instApp, valMap, devIdsMap)

    Map trigBundle = notifierBuildTriggersAndStopConds(valMap, devIdsMap, devLabels)
    if (trigBundle.error) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: trigBundle.error as String]
    }
    List<Map> trigNodes = (List<Map>) trigBundle.triggers
    List<Map> stopConds = (List<Map>) (trigBundle.stopConditions ?: [])

    // Build base notification / speech / media actions
    Boolean useRanMsg = brParseBool(valMap.ranMsg, false)
    List<Map> baseActions = []
    List<Long> noteDevs = devIdsMap["noteDev"] ?: []
    String msgText = (valMap.msgText ?: "").toString().trim()
    if (!noteDevs.isEmpty() && msgText) {
        Map noteCfg = [deviceIds: noteDevs, message: msgText]
        if (useRanMsg) noteCfg.randomPick = true
        baseActions << [kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(noteDevs, devLabels)}", config: noteCfg]
    }
    Boolean forceActionLog = false
    if (valMap.fileName != null && valMap.fileName.toString().trim() != "") {
        String rawFn = valMap.fileName.toString().trim()
        boolean safeFn = !(rawFn.contains("/") || rawFn.contains("\\") || rawFn.contains("..") || rawFn.toLowerCase().startsWith("rc_flow_builder"))
        if (safeFn) {
            baseActions << [kind: "action", type: "appendToFile", label: "Append to ${rawFn}", config: [fileName: rawFn, message: (msgText ?: "%date% %time% - %device%: %value%"), addNewline: true]]
        } else {
            forceActionLog = true
            warnings << "Not 100% identical: File name '${rawFn}' contains a restricted path. Closest match applied: Added a Hubitat Live Log action."
            baseActions << [kind: "action", type: "logMessage", label: "Log Alert (${rawFn})", config: [level: "info", message: (msgText ?: "Notification triggered")]]
        }
    }

    List<Long> speakDevs = devIdsMap["speakDevice"] ?: []
    String msgAudio = (valMap.msgAudio ?: "").toString().trim()
    String effectiveSpeakMsg = msgAudio ?: msgText
    if (!speakDevs.isEmpty() && effectiveSpeakMsg) {
        Map spkCfg = [deviceIds: speakDevs, message: effectiveSpeakMsg]
        if (useRanMsg) spkCfg.randomPick = true
        if (valMap.speakVolume != null && valMap.speakVolume.toString().trim() != "") {
            spkCfg.volume = Math.min(Math.max(brParseInt(valMap.speakVolume, 50), 0), 100)
        }
        baseActions << [kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(speakDevs, devLabels)}", config: spkCfg]
    }

    List<Long> mediaDevs = devIdsMap["mediaDevice"] ?: []
    String playerTrack = (valMap.playerTrack ?: "").toString().trim()
    if (!mediaDevs.isEmpty()) {
        Integer mVol = (valMap.mediaVolume != null && valMap.mediaVolume.toString().trim() != "")
            ? Math.min(Math.max(brParseInt(valMap.mediaVolume, 50), 0), 100)
            : null
        if (playerTrack) {
            Map mpCfg = [deviceIds: mediaDevs, command: "playTrack", trackUri: playerTrack]
            if (mVol != null) mpCfg.volume = mVol
            baseActions << [kind: "action", type: "controlPlayer", label: "Play Track: ${brSummarizeDevs(mediaDevs, devLabels)}", config: mpCfg]
        } else if (effectiveSpeakMsg) {
            List<Long> extraMediaDevs = mediaDevs.findAll { !speakDevs.contains(it) }
            if (!extraMediaDevs.isEmpty()) {
                Map mSpkCfg = [deviceIds: extraMediaDevs, message: effectiveSpeakMsg]
                if (mVol != null) mSpkCfg.volume = mVol
                baseActions << [kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(extraMediaDevs, devLabels)}", config: mSpkCfg]
            }
        }
    }

    if (baseActions.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Notifier #${sourceAppId} has no notification, speech, or audio target and message configured."]
    }

    Boolean isRepeat = brParseBool(valMap.repeat, false)
    int repHrs = Math.max(brParseInt(valMap.hour, 0), 0)
    int repMins = Math.max(brParseInt(valMap.minute, 0), 0)
    int repSecs = Math.max(brParseInt(valMap.second, 0), 0)
    int repTotalSec = (repHrs * 3600) + (repMins * 60) + repSecs
    if (isRepeat && repTotalSec <= 0 && stMap.repeatSecs != null) {
        repTotalSec = Math.max(brParseInt(stMap.repeatSecs, 0), 0)
        repHrs = (int) (repTotalSec / 3600)
        repMins = (int) ((repTotalSec % 3600) / 60)
        repSecs = repTotalSec % 60
    }

    String retriggerMode = "restart"
    List<Map> stepNodes = []
    if (isRepeat && repTotalSec > 0) {
        int maxIter = 0
        if (brParseBool(valMap.stopCount, false) && brParseInt(valMap.stopNumber, 0) > 0) {
            maxIter = brParseInt(valMap.stopNumber, 0) + 1
        }
        if (brParseBool(valMap.stopTime, false) && brParseInt(valMap.stopMinutes, 0) > 0) {
            int byTime = Math.max((int) Math.floor((brParseInt(valMap.stopMinutes, 0) * 60.0d) / repTotalSec) + 1, 1)
            maxIter = (maxIter > 0) ? Math.min(maxIter, byTime) : byTime
        }
        List<Map> activeStopConds = brParseBool(valMap.stop, false) ? stopConds : []
        baseActions.each { Map ba ->
            stepNodes << [
                kind  : "action",
                type  : "repeatAction",
                label : "Repeat (${ba.label})",
                config: [
                    hours        : repHrs,
                    minutes      : repMins,
                    seconds      : repSecs,
                    maxIterations: maxIter,
                    action       : [type: ba.type, config: ba.config],
                    stopWhen     : [operator: "all", conditions: activeStopConds]
                ]
            ]
        }
    } else {
        baseActions.each { Map ba -> stepNodes << ba }
        if (brParseBool(valMap.onceADay, false)) {
            retriggerMode = "ignore"
            stepNodes << [kind: "wait", type: "waitUntilTime", label: "Cooldown until 00:00 (once per day)", config: [timeType: "clock", time: "00:00", offsetMinutes: 0]]
        } else if (brParseInt(valMap.everyX, 0) > 0) {
            int throttleMin = brParseInt(valMap.everyX, 0)
            int th = (int) (throttleMin / 60)
            int tm = throttleMin % 60
            retriggerMode = "ignore"
            stepNodes << [kind: "wait", type: "delay", label: "Throttle cooldown (${th > 0 ? th + 'h ' : ''}${tm}m)".trim(), config: [hours: th, minutes: tm, seconds: 0]]
        }
    }

    List<Map> finalNodes = []
    List<Map> finalEdges = []
    trigNodes.eachWithIndex { Map tn, int idx ->
        tn.id = "trig_${idx + 1}"
        finalNodes << tn
    }
    String prevId = trigNodes[0].id as String
    if (trigNodes.size() > 1) {
        finalNodes << [id: "merge_trig", kind: "merge", type: "merge", label: "Merge Triggers", config: [:]]
        trigNodes.each { Map tn ->
            finalEdges << [from: tn.id, port: "next", to: "merge_trig"]
        }
        prevId = "merge_trig"
    }

    int actSeq = 1
    int waitSeq = 1
    stepNodes.each { Map sn ->
        sn.id = (sn.kind == "wait") ? "wait_${waitSeq++}" : "act_${actSeq++}"
        finalNodes << sn
        finalEdges << [from: prevId, port: "next", to: sn.id]
        prevId = sn.id as String
    }

    Map doc = [
        version           : 1,
        origin            : "Import from Notifier",
        retriggerMode     : retriggerMode,
        logging           : loggingList,
        requiredExpression: reqExpr,
        nodes             : finalNodes,
        edges             : finalEdges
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

Map notifierBuildTriggersAndStopConds(Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels) {
    String dt = (valMap.devType ?: "").toString().trim()
    String dtLow = dt.toLowerCase()
    if (!dt) return [error: "Notifier rule has no event/device type selected."]

    if (dt == "Mode" || dtLow == "system mode") {
        Map mCfg = brExtractModesConfig(valMap.thisMode ?: valMap.mode)
        if (mCfg == null) return [error: "Notifier Mode trigger has no modes selected."]
        return [
            triggers      : [[kind: "trigger", type: "systemMode", label: "Mode becomes ${(mCfg.modes ?: mCfg.modeIds).join(', ')}", config: mCfg]],
            stopConditions: []
        ]
    }
    if (dt == "Button" || dtLow.contains("button")) {
        List<Long> devs = devIdsMap["XButton"] ?: devIdsMap["button"] ?: []
        if (devs.isEmpty()) return [error: "Notifier Button trigger has no button device selected."]
        String rawBt = (valMap.buttonType ?: "pushed").toString().toLowerCase()
        String evt = rawBt.contains("held") ? "held" : (rawBt.contains("double") ? "doubleTapped" : (rawBt.contains("releas") ? "released" : "pushed"))
        int btnNo = brParseInt(valMap.buttonNumber ?: valMap.btnNo, 0)
        return [
            triggers      : [[kind: "trigger", type: "button", label: (btnNo > 0 ? "Button #${btnNo} ${evt}" : "Any Button ${evt}"), config: [deviceIds: devs, event: evt, buttonNumber: btnNo]]],
            stopConditions: []
        ]
    }
    if (dt == "Lock Code" || dtLow.contains("lock code")) {
        List<Long> devs = devIdsMap["XLock_Code"] ?: devIdsMap["lockCode"] ?: devIdsMap["lock"] ?: []
        if (devs.isEmpty()) return [error: "Notifier Lock Code trigger has no lock selected."]
        List<String> codes = brExtractLockCodes(valMap.lockCode ?: valMap.lockCodes ?: valMap.codeNames)
        Map lCfg = [deviceIds: devs, event: "unlocked", matchMode: "any", staysSeconds: 0]
        if (codes.isEmpty() || codes.contains("any")) lCfg.anyLockCode = true else lCfg.lockCodes = codes
        return [
            triggers      : [[kind: "trigger", type: "lock", label: "Lock Code: ${brSummarizeDevs(devs, devLabels)}", config: lCfg]],
            stopConditions: []
        ]
    }
    if (dt == "Battery Level" || dtLow.contains("battery")) {
        List<Long> devs = devIdsMap["batteries"] ?: devIdsMap["XBattery_Level"] ?: []
        if (brParseBool(valMap.allBattery, false) && devs.isEmpty()) {
            getAuthorizedDeviceMap().each { Long dId, def dev ->
                try {
                    if (dev != null && dev.hasCapability("Battery")) devs << dId
                } catch (Exception ignored) {}
            }
            devs = brSortedLongs(devs)
        }
        Double bLvl = brParseDouble(valMap.batteryLevel ?: 20)
        if (devs.isEmpty() || bLvl == null) return [error: "Notifier Battery Level trigger has no battery devices or threshold."]
        def cleanB = (bLvl == Math.floor(bLvl)) ? bLvl.intValue() : bLvl
        return [
            triggers      : [[kind: "trigger", type: "battery", label: "Battery < ${cleanB}%: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, operator: "lt", value: cleanB, crossingOnly: true]]],
            stopConditions: [[id: "sc_batt", type: "battery", config: [deviceIds: devs, operator: "gte", value: cleanB, matchMode: "all"]]]
        ]
    }
    if (dtLow.contains("hsm") || dtLow.contains("safety monitor")) {
        if (dtLow.contains("alert") || valMap.hsmAlert != null) {
            List<String> als = brExtractHsmAlerts(valMap.hsmAlert ?: valMap.thisHsm)
            return [triggers: [[kind: "trigger", type: "hsmAlert", label: "HSM Alert: ${als.join(', ')}", config: [alerts: als]]], stopConditions: []]
        }
        List<String> sts = brExtractHsmStatuses(valMap.hsmStatus ?: valMap.thisHsm)
        if (sts.isEmpty()) sts = ["any"]
        return [triggers: [[kind: "trigger", type: "hsmStatus", label: "HSM Status: ${sts.join(', ')}", config: [statuses: sts]]], stopConditions: []]
    }

    // Dual-threshold numeric sensors in Notifier 2.0
    Map<String, Map> notifNumSpecs = [
        "Temperature Sensor"   : [type: "temperature",   devKey: "XTemperature_Sensor",    k1: "firstTemperature",   k2: "secondTemperature",   minKey: "minutesTemperature",   lbl: "Temperature"],
        "Humidity Sensor"      : [type: "humidity",      devKey: "XHumidity_Sensor",       k1: "firstHumidity",      k2: "secondHumidity",      minKey: "minutesHumidity",      lbl: "Humidity"],
        "Illuminance Sensor"   : [type: "illuminance",   devKey: "XIlluminance_Sensor",    k1: "firstIlluminance",   k2: "secondIlluminance",   minKey: "minutesIlluminance",   lbl: "Illuminance"],
        "Power Meter"          : [type: "power",         devKey: "XPower_Meter",           k1: "firstPower",         k2: "secondPower",         minKey: "minutesPower",         lbl: "Power"],
        "Carbon Dioxide Sensor": [type: "carbonDioxide", devKey: "XCarbon_Dioxide_Sensor", k1: "firstCarbonDioxide", k2: "secondCarbonDioxide", minKey: "minutesCarbonDioxide", lbl: "CO2"]
    ]
    if (notifNumSpecs.containsKey(dt)) {
        Map sp = notifNumSpecs[dt]
        String underscored = "X" + dt.replace(" ", "_")
        List<Long> devs = devIdsMap[sp.devKey as String] ?: devIdsMap[underscored] ?: []
        if (devs.isEmpty()) return [error: "Notifier '${dt}' trigger has no sensor devices selected."]
        Double lowThr = brParseDouble(valMap[sp.k1 as String] ?: valMap["first${dt}"])
        Double highThr = brParseDouble(valMap[sp.k2 as String] ?: valMap["second${dt}"])
        int staysSec = Math.max(brParseInt(valMap[sp.minKey as String] ?: valMap["minutes${dt}"], 0), 0) * 60
        List<Map> trigs = []
        List<Map> stops = []
        if (lowThr != null) {
            def cl = (lowThr == Math.floor(lowThr)) ? lowThr.intValue() : lowThr
            Map tCfg = [deviceIds: devs, operator: "lte", value: cl, crossingOnly: true]
            if (staysSec > 0) tCfg.staysSeconds = staysSec
            trigs << [kind: "trigger", type: sp.type, label: "${sp.lbl} <= ${cl}: ${brSummarizeDevs(devs, devLabels)}", config: tCfg]
            stops << [id: "sc_low", type: sp.type, config: [deviceIds: devs, operator: "gt", value: cl, matchMode: "all"]]
        }
        if (highThr != null) {
            def ch = (highThr == Math.floor(highThr)) ? highThr.intValue() : highThr
            Map tCfg = [deviceIds: devs, operator: "gte", value: ch, crossingOnly: true]
            if (staysSec > 0) tCfg.staysSeconds = staysSec
            trigs << [kind: "trigger", type: sp.type, label: "${sp.lbl} >= ${ch}: ${brSummarizeDevs(devs, devLabels)}", config: tCfg]
            stops << [id: "sc_high", type: sp.type, config: [deviceIds: devs, operator: "lt", value: ch, matchMode: "all"]]
        }
        if (trigs.isEmpty()) return [error: "Notifier '${dt}' trigger has neither low nor high threshold configured."]
        return [triggers: trigs, stopConditions: stops]
    }

    // Binary sensors in Notifier 2.0
    Map<String, Map> notifBinSpecs = [
        "Motion Sensor"           : [type: "motion",         firstVal: "active",   secondVal: "inactive",     defaultFirst: false],
        "Contact Sensor"          : [type: "contact",        firstVal: "open",     secondVal: "closed",       defaultFirst: false],
        "Presence Sensor"         : [type: "presence",       firstVal: "present",  secondVal: "not present",  defaultFirst: false],
        "Switch"                  : [type: "switch",         firstVal: "on",       secondVal: "off",          defaultFirst: false],
        "Water Sensor"            : [type: "water",          firstVal: "wet",      secondVal: "dry",          defaultFirst: false],
        "Lock"                    : [type: "lock",           firstVal: "locked",   secondVal: "unlocked",     defaultFirst: false],
        "Smoke Detector"          : [type: "smoke",          firstVal: "detected", secondVal: "clear",        defaultFirst: true],
        "Carbon Monoxide Detector": [type: "carbonMonoxide", firstVal: "detected", secondVal: "clear",        defaultFirst: true],
        "Gas Detector"            : [type: "gas",            firstVal: "detected", secondVal: "clear",        defaultFirst: true],
        "Valve"                   : [type: "valve",          firstVal: "open",     secondVal: "closed",       defaultFirst: false],
        "Vibration Sensor"        : [type: "acceleration",   firstVal: "active",   secondVal: "inactive",     defaultFirst: false],
        "Acceleration Sensor"     : [type: "acceleration",   firstVal: "active",   secondVal: "inactive",     defaultFirst: false],
        "Shock Sensor"            : [type: "shock",          firstVal: "detected", secondVal: "clear",        defaultFirst: true],
        "Sound Sensor"            : [type: "sound",          firstVal: "detected", secondVal: "not detected", defaultFirst: true],
        "Tamper Sensor"           : [type: "tamper",         firstVal: "detected", secondVal: "clear",        defaultFirst: true]
    ]
    Map binSpec = notifBinSpecs[dt]
    if (binSpec != null) {
        String xKey = "X" + dt.replace(" ", "_")
        List<Long> devs = devIdsMap[xKey] ?: devIdsMap[binSpec.type as String] ?: []
        if (devs.isEmpty()) return [error: "Notifier '${dt}' trigger has no devices selected."]
        Boolean firstOn = brParseBool(valMap["first${dt}"], false)
        Boolean secondOn = brParseBool(valMap["second${dt}"], false)
        if (!firstOn && !secondOn && binSpec.defaultFirst == true) {
            firstOn = true
        }
        if (!firstOn && !secondOn) {
            return [error: "Notifier '${dt}' trigger has no trigger state selected."]
        }
        int staysSec = Math.max(brParseInt(valMap["minutes${dt}"], 0), 0) * 60
        String bType = binSpec.type as String
        String v1 = binSpec.firstVal as String
        String v2 = binSpec.secondVal as String

        if (firstOn && secondOn) {
            if (staysSec == 0) {
                return [
                    triggers      : [[kind: "trigger", type: bType, label: "${dt} changes: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: "any", matchMode: "any", staysSeconds: 0]]],
                    stopConditions: []
                ]
            }
            return [
                triggers: [
                    [kind: "trigger", type: bType, label: "${dt} ${v1}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: v1, matchMode: "any", staysSeconds: staysSec]],
                    [kind: "trigger", type: bType, label: "${dt} ${v2}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: v2, matchMode: (bType == "presence" && devs.size() > 1 ? "all" : "any"), staysSeconds: staysSec]]
                ],
                stopConditions: []
            ]
        }

        String chosen = firstOn ? v1 : v2
        String opp = firstOn ? v2 : v1
        String trigMm = (bType == "presence" && chosen == "not present" && devs.size() > 1) ? "all" : "any"
        String oppMm = (devs.size() > 1 && opp in ["inactive", "closed", "not present", "off", "dry", "clear", "locked"]) ? "all" : "any"
        return [
            triggers      : [[kind: "trigger", type: bType, label: "${dt} ${chosen}: ${brSummarizeDevs(devs, devLabels)}", config: [deviceIds: devs, event: chosen, matchMode: trigMm, staysSeconds: staysSec]]],
            stopConditions: [[id: "sc_bin", type: bType, config: [deviceIds: devs, state: opp, matchMode: oppMm]]]
        ]
    }

    return [error: "Unsupported Notifier event/device type '${dt}'."]
}
