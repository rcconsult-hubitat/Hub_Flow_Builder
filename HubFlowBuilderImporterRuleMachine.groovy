library(
    name: "HubFlowBuilderImporterRuleMachine",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Rule Machine 5.1 (Rule-5.1 / Rule-5.0) Full DAG Translator (Required Expressions, Conditional & Stays Triggers, IF/ELSE-IF/ELSE, Waits, Delays, Variables, Modes, HSM, and Actions) for Hub Flow Builder."
)

Map translateRuleMachine51StatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!(typeLow.startsWith("rule-5") || typeLow.startsWith("rule-4") || typeLow == "rule machine")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Rule Machine 5.x rule."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Rule #${sourceAppId}").toString()
    String cleanName = rawLabel
        .replaceAll(/<span[^>]*>.*?<\/span>/, "")
        .replaceAll(/<[^>]+>/, "")
        .replace("&nbsp;", " ")
        .trim()
    if (!cleanName) cleanName = "Rule #${sourceAppId}"

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    List<Map> localVars = []
    Set<String> seenLocalVarNames = new HashSet<String>()
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // 1. Logging categories (keep steady-state 'events' off to avoid high-frequency DB noise)
    List<String> loggingList = ["triggers", "actions"]
    if (valMap.logging != null) {
        String logRaw = valMap.logging.toString().trim().toLowerCase()
        if (logRaw in ["[]", "none", "false", "off"]) {
            loggingList = []
        } else {
            Set<String> mappedLogs = new LinkedHashSet<String>()
            if (logRaw.contains("trigger")) mappedLogs.add("triggers")
            if (logRaw.contains("action")) mappedLogs.add("actions")
            if (mappedLogs.isEmpty() && logRaw.contains("event")) {
                mappedLogs.add("triggers")
                mappedLogs.add("actions")
            }
            loggingList = new ArrayList<String>(mappedLogs)
        }
    }

    // 2. Local Variables & Private Boolean
    Map rawLvMap = (stMap.allLocalVars instanceof Map) ? (Map) stMap.allLocalVars : ((stMap.lvList instanceof Map) ? (Map) stMap.lvList : [:])
    rawLvMap.each { def vNameObj, def vMeta ->
        String vNm = (vNameObj ?: "").toString().trim()
        if (!vNm || vNm.contains("%") || seenLocalVarNames.contains(vNm.toLowerCase())) return
        seenLocalVarNames.add(vNm.toLowerCase())
        String rawVt = (vMeta instanceof Map ? vMeta.type : "string")?.toString()?.toLowerCase() ?: "string"
        String normVt = (rawVt in ["number", "decimal", "integer"]) ? "number" : (rawVt == "boolean" ? "boolean" : "string")
        def initV = (vMeta instanceof Map && vMeta.value != null) ? vMeta.value : (normVt == "number" ? 0 : (normVt == "boolean" ? false : ""))
        localVars << [name: vNm, type: normVt, initialValue: initV]
    }

    boolean usesPrivateBool = false
    Map actionsMetaCheck = (stMap.actions instanceof Map) ? (Map) stMap.actions : [:]
    if (actionsMetaCheck.values().any { it instanceof Map && it.method?.toString()?.contains("PrivateBoolean") }) {
        usesPrivateBool = true
    }
    valMap.each { String k, def v ->
        if (k != null && k.startsWith("rCapab_") && v?.toString()?.toLowerCase()?.contains("private boolean")) {
            usesPrivateBool = true
        }
    }
    if (usesPrivateBool && !seenLocalVarNames.contains("privateboolean")) {
        seenLocalVarNames.add("privateboolean")
        localVars << [name: "PrivateBoolean", type: "boolean", initialValue: brParseBool(stMap["p.PB"], true)]
    }

    // 3. Required Expression (useST / eval["0"] / predCapabs + common restrictions)
    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    List<Map> reqGroups = []
    Boolean reqNegate = false
    String reqOp = "all"
    Boolean useReq = brParseBool(valMap.useST, false)
    Boolean cancelOnReqFalse = brParseBool(valMap.stopOnST, false)

    if (useReq) {
        Map evalMap = (stMap.eval instanceof Map) ? (Map) stMap.eval : [:]
        def reqTokens = evalMap["0"] ?: evalMap[0]
        if (reqTokens instanceof Collection && !((Collection) reqTokens).isEmpty()) {
            Map parsedReq = rm51ParseEvalConditionGroup((Collection) reqTokens, "", valMap, devIdsMap, stMap, nextId, warnings)
            List<Map> pConds = (parsedReq.conditions instanceof List) ? (List<Map>) parsedReq.conditions : []
            List<Map> pGrps = (parsedReq.groups instanceof List) ? (List<Map>) parsedReq.groups : []
            String pOp = (parsedReq.operator ?: "all").toString()
            Boolean pNeg = (parsedReq.negate == true)
            if (reqConds.isEmpty()) {
                reqOp = pOp
                reqConds = pConds
                reqGroups = pGrps
                reqNegate = pNeg
            } else if (!pConds.isEmpty() || !pGrps.isEmpty()) {
                if (pOp == "all" && !pNeg) {
                    reqConds.addAll(pConds)
                    reqGroups.addAll(pGrps)
                } else {
                    Map subReq = [operator: pOp, conditions: pConds]
                    if (!pGrps.isEmpty()) subReq.groups = pGrps
                    if (pNeg) subReq.negate = true
                    reqGroups << subReq
                }
            }
        } else if (stMap.predCapabs instanceof Collection) {
            List<String> condIndices = []
            ((Collection) stMap.predCapabs).each { def pc ->
                if (pc instanceof Number) condIndices << pc.intValue().toString()
            }
            if (condIndices.isEmpty()) {
                ((Collection) stMap.predCapabs).each { def pc ->
                    String s = (pc ?: "").toString().trim()
                    if (s.isInteger() && !condIndices.contains(s)) condIndices << s
                }
            }
            condIndices.unique().each { String cIdx ->
                Map builtC = rm51BuildSingleConditionByIndex(cIdx, valMap, devIdsMap, stMap, nextId, warnings)
                if (builtC != null) reqConds << builtC
            }
        }
    }

    // 4. Compile Action DAG Subgraph (supports IF / ELSE-IF / ELSE / END-IF, Waits, Delays, Repeat, Variables, etc.)
    Map subRes = rm51CompileActionListWithRepeats(valMap, devIdsMap, devLabels, stMap, nextId, warnings, cleanName)
    List<Map> actNodes = (List<Map>) subRes.nodes
    List<Map> actEdges = (List<Map>) subRes.edges
    String entryActionId = subRes.entryId as String

    if (entryActionId == null || actNodes.isEmpty()) {
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Rule Machine rule '${cleanName}' (#${sourceAppId}) has no active actions configured."
        ]
    }

    // 5. Compile Triggers (tCapab1..tCapab40, including Stays and Conditional Triggers isCondTrig.<n>)
    Set<String> disabledTrigs = (stMap.disabledTriggers instanceof Collection)
        ? (((Collection) stMap.disabledTriggers).collect { it.toString() } as Set)
        : ([] as Set)

    List<Integer> trigNums = []
    valMap.keySet().each { String k ->
        def m = (k =~ /^tCapab(\d+)$/)
        if (m.find()) {
            String v = (valMap[k] ?: "").toString().trim()
            if (v) trigNums << m.group(1).toInteger()
        }
    }
    trigNums = trigNums.unique().sort()

    int builtTrigCnt = 0
    int activeTrigCnt = 0
    trigNums.each { Integer tNum ->
        String ts = tNum.toString()
        Boolean isTrigDis = disabledTrigs.contains(ts) || brParseBool(valMap["disableT${ts}"], false)
        Map trigNode = rm51BuildTriggerNode(ts, valMap, devIdsMap, devLabels, nextId, warnings, cleanName)
        if (trigNode == null) return
        if (isTrigDis) trigNode.disabled = true
        else activeTrigCnt++

        nodes << trigNode
        builtTrigCnt++

        // Check RM 5.1 Conditional Trigger (ONLY IF condition condTrig.<tNum>)
        Boolean isCondT = brParseBool(valMap["isCondTrig.${ts}"], false)
        String condTrigIdx = (valMap["condTrig.${ts}"] ?: "").toString().trim()
        if (isCondT && condTrigIdx) {
            Map tCond = rm51BuildSingleConditionByIndex(condTrigIdx, valMap, devIdsMap, stMap, nextId, warnings)
            if (tCond != null) {
                String cDecId = nextId("dec")
                Map cDecNode = [
                    id    : cDecId,
                    kind  : "decision",
                    type  : "ifElse",
                    label : "Trigger Condition",
                    config: [
                        hasElse : false,
                        branches: [[port: "b0", label: "IF", operator: "all", conditions: [tCond]]]
                    ]
                ]
                if (isTrigDis) cDecNode.disabled = true
                nodes << cDecNode
                edges << [from: (trigNode.id as String), to: cDecId, port: "next"]
                edges << [from: cDecId, to: entryActionId, port: "b0"]
                return
            }
        }
        edges << [from: (trigNode.id as String), to: entryActionId, port: "next"]
    }

    if (builtTrigCnt == 0) {
        String phTrigId = nextId("trig")
        nodes << [id: phTrigId, kind: "trigger", type: "systemStart", label: "Callable / Manual Rule Entry", disabled: true, config: [:]]
        edges << [from: phTrigId, to: entryActionId, port: "next"]
        warnings << "Note: '${cleanName}' had no event triggers (callable/manual Rule Machine subroutine). Imported with a disabled entry trigger so other Flows can execute it via Run Flow without firing on hub reboot."
    }

    nodes.addAll(actNodes)
    edges.addAll(actEdges)

    Map reqExprOut = [
        enabled             : (!reqConds.isEmpty() || !reqGroups.isEmpty()),
        operator            : reqOp,
        cancelPendingOnFalse: cancelOnReqFalse,
        conditions          : reqConds
    ]
    if (!reqGroups.isEmpty()) reqExprOut.groups = reqGroups
    if (reqNegate) reqExprOut.negate = true

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Rule Machine",
            retriggerMode     : "restart",
            logging           : loggingList,
            localVariables    : localVars,
            requiredExpression: reqExprOut,
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

Map rm51BuildTriggerNode(String tIdx, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels, Closure<String> nextId, List<String> warnings, String ruleName) {
    String rawCap = (valMap["tCapab${tIdx}"] ?: "").toString().trim()
    String capLow = rawCap.toLowerCase()
    if (!rawCap) return null

    int staysSec = brParseBool(valMap["stays${tIdx}"], false)
        ? Math.max((brParseInt(valMap["SHours${tIdx}"], 0) * 3600) + (brParseInt(valMap["SMins${tIdx}"], 0) * 60) + brParseInt(valMap["SSecs${tIdx}"], 0), 0)
        : 0
    String matchMode = brParseBool(valMap["AlltDev${tIdx}"], false) ? "all" : "any"

    // 1. Certain Time / Sunrise / Sunset
    if (capLow.contains("certain time") || capLow.contains("specific time")) {
        String tmMode = (valMap["time${tIdx}"] ?: "A specific time").toString()
        if (tmMode == "Sunrise" || tmMode == "Sunset") {
            String sEv = tmMode.toLowerCase()
            int off = brParseInt(sEv == "sunrise" ? valMap["atSunriseOffset${tIdx}"] : valMap["atSunsetOffset${tIdx}"], 0)
            return [
                id    : nextId("trig"),
                kind  : "trigger",
                type  : "sunriseSunset",
                label : formatSolarOrClockPoint(sEv, "00:00", off),
                config: [event: sEv, offsetMinutes: off]
            ]
        }
        String varTm = (valMap["timeVar${tIdx}"] ?: "").toString().trim()
        String hhmm = varTm
            ? brResolveHubVarTimeHHmm(varTm, "08:00")
            : brNormalizeHHmm(valMap["atTime${tIdx}"] ?: valMap["startingA${tIdx}"], "08:00")
        Map tCfg = [time: hhmm]
        String tLbl = "At ${hhmm}"
        if (varTm) {
            boolean hvOk = false
            try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(varTm) } catch (Exception ignored) {}
            if (hvOk) {
                tCfg.timeSource = "variable"
                tCfg.timeVariable = varTm
                tLbl = "At %${varTm}%"
            } else {
                warnings << "Not 100% identical: DateTime Variable '${varTm}' in '${ruleName}' was not found in Hub Variables. Closest match applied: Time of Day trigger at ${hhmm}."
            }
        }
        List<Integer> ds = brExtractDaysOfWeek(valMap["daysT${tIdx}"] ?: valMap["days${tIdx}"])
        if (!ds.isEmpty()) tCfg.daysOfWeek = ds
        return [
            id    : nextId("trig"),
            kind  : "trigger",
            type  : "timeOfDay",
            label : tLbl,
            config: tCfg
        ]
    }

    // 2. Periodic Schedule
    if (capLow.contains("periodic")) {
        String cronRaw = (valMap["cronStr${tIdx}"] ?: valMap["cron${tIdx}"] ?: "").toString().trim()
        if (cronRaw) {
            return [id: nextId("trig"), kind: "trigger", type: "periodic", label: "Periodic (${cronRaw})", config: [mode: "cron", cronExpression: cronRaw, everyValue: 1, everyUnit: "hours"]]
        }
        String freqLow = (valMap["periodicFreq${tIdx}"] ?: valMap["every${tIdx}"] ?: valMap["unit${tIdx}"] ?: "Hours").toString().toLowerCase()
        String pUnit = freqLow.contains("sec") ? "seconds" : (freqLow.contains("min") ? "minutes" : (freqLow.contains("day") ? "days" : "hours"))
        int pVal = brParseInt(valMap["nSeconds${tIdx}"] ?: valMap["nMinutes${tIdx}"] ?: valMap["nHours${tIdx}"] ?: valMap["nDays${tIdx}"] ?: valMap["everyN${tIdx}"], 1)
        if (pVal < 1) pVal = 1
        Map pCfg = [mode: "interval", everyValue: pVal, everyUnit: pUnit]
        if (pUnit == "days" && valMap["atTime${tIdx}"] != null) {
            pCfg.atTime = brNormalizeHHmm(valMap["atTime${tIdx}"], "00:00")
        }
        return [id: nextId("trig"), kind: "trigger", type: "periodic", label: "Every ${pVal} ${pUnit}", config: pCfg]
    }

    // 3. Mode / HSM / System Start / Variable
    if (capLow == "mode") {
        Map mCfg = brExtractModesConfig(valMap["modesT${tIdx}"] ?: valMap["modes${tIdx}"] ?: valMap["tstate${tIdx}"])
        if (mCfg != null) {
            return [id: nextId("trig"), kind: "trigger", type: "systemMode", label: "Mode Changed", config: mCfg]
        }
    }
    if (capLow.contains("hsm status")) {
        List<String> sts = brExtractHsmStatuses(valMap["tstate${tIdx}"])
        if (sts.isEmpty()) sts = ["any"]
        return [id: nextId("trig"), kind: "trigger", type: "hsmStatus", label: "HSM Status", config: [statuses: sts]]
    }
    if (capLow.contains("hsm alert")) {
        List<String> alrts = brExtractHsmAlerts(valMap["tstate${tIdx}"])
        return [id: nextId("trig"), kind: "trigger", type: "hsmAlert", label: "HSM Alert", config: [alerts: alrts]]
    }
    if (capLow.contains("location event") || capLow.contains("systemstart") || capLow.contains("system start")) {
        return [id: nextId("trig"), kind: "trigger", type: "systemStart", label: "System Start", config: [:]]
    }
    if (capLow.contains("variable")) {
        String vn = (valMap["varT${tIdx}"] ?: valMap["var${tIdx}"] ?: "").toString().trim()
        if (vn) {
            String rawRel = (valMap["ReltDev${tIdx}"] ?: "=").toString().trim()
            String rawVal = (valMap["tstate${tIdx}"] ?: "").toString().trim()
            String op = (rawRel.toLowerCase().contains("chang") || rawVal.toLowerCase().contains("chang")) ? "changes" : brNormalizeNumericOp(rawRel, "eq")
            return [
                id    : nextId("trig"),
                kind  : "trigger",
                type  : "variable",
                label : "Variable ${vn}",
                config: [varName: vn, operator: op, compareSource: "constant", value: (op == "changes" ? "" : rawVal)]
            ]
        }
    }

    // 4. Device-based triggers
    List<Long> devs = devIdsMap["tDev${tIdx}"] ?: []
    if (devs.isEmpty()) return null

    if (capLow.contains("button")) {
        int bNum = brParseInt(valMap["ButtontDev${tIdx}"] ?: valMap["btnNo${tIdx}"], 1)
        String bRaw = (valMap["tstate${tIdx}"] ?: "pushed").toString().toLowerCase()
        String bEvt = bRaw.contains("held") ? "held" : (bRaw.contains("double") ? "doubleTapped" : (bRaw.contains("releas") ? "released" : "pushed"))
        return [
            id    : nextId("trig"),
            kind  : "trigger",
            type  : "button",
            label : "Button #${bNum} ${bEvt}: ${brSummarizeDevs(devs, devLabels)}",
            config: [deviceIds: devs, buttonNumber: bNum, event: bEvt]
        ]
    }

    Map<String, String> numCapMap = [
        "illuminance"   : "illuminance",
        "temperature"   : "temperature",
        "humidity"      : "humidity",
        "dimmer level"  : "level",
        "shade position": "position",
        "power meter"   : "power",
        "energy meter"  : "energy",
        "battery"       : "battery",
        "carbon dioxide": "carbonDioxide"
    ]
    String numType = numCapMap.find { k, v -> capLow.contains(k) }?.value
    if (numType != null) {
        String relRaw = (valMap["ReltDev${tIdx}"] ?: "<=").toString().trim()
        String stRaw = (valMap["tstate${tIdx}"] ?: "0").toString().trim()
        boolean isChg = relRaw.toLowerCase().contains("chang") || stRaw.toLowerCase().contains("chang")
        String op = isChg ? "changes" : brNormalizeNumericOp(relRaw, "lte")
        Double nv = isChg ? 0d : (brParseDouble(stRaw) ?: 0d)
        Map nCfg = [deviceIds: devs, operator: op, value: (nv == Math.floor(nv) ? nv.intValue() : nv)]
        if (matchMode == "all") nCfg.matchMode = "all"
        if (staysSec > 0) nCfg.staysSeconds = staysSec
        if (numType == "level") {
            if (capLow.contains("physical")) nCfg.eventType = "physical"
            else if (capLow.contains("digital")) nCfg.eventType = "digital"
        }
        return [
            id    : nextId("trig"),
            kind  : "trigger",
            type  : numType,
            label : "${rawCap}: ${brSummarizeDevs(devs, devLabels)}",
            config: nCfg
        ]
    }

    Map<String, String> binCapMap = [
        "motion"           : "motion",
        "switch"           : "switch",
        "contact"          : "contact",
        "presence"         : "presence",
        "lock"             : "lock",
        "water"            : "water",
        "smoke"            : "smoke",
        "carbon monoxide"  : "carbonMonoxide",
        "valve"            : "valve",
        "garage"           : "door",
        "door"             : "door",
        "shade"            : "windowShade",
        "acceleration"     : "acceleration",
        "shock"            : "shock",
        "sound"            : "sound",
        "tamper"           : "tamper",
        "alarm"            : "alarm",
        "thermostat mode"  : "thermostatMode",
        "thermostat state" : "thermostatOperatingState"
    ]
    String binType = binCapMap.find { k, v -> capLow.contains(k) }?.value ?: "switch"
    String evRaw = (valMap["tstate${tIdx}"] ?: "on").toString().trim().toLowerCase()
    String ev = (evRaw.contains("chang") || evRaw == "*changed*") ? "changes" : evRaw
    Map bCfg = [deviceIds: devs, event: ev]
    if (matchMode == "all") bCfg.matchMode = "all"
    if (staysSec > 0) bCfg.staysSeconds = staysSec
    if (binType == "switch") {
        if (capLow.contains("physical")) bCfg.eventType = "physical"
        else if (capLow.contains("digital")) bCfg.eventType = "digital"
    }
    if (capLow.contains("lock code")) {
        bCfg.event = "unlocked"
        List<String> lCodes = brExtractLockCodes(valMap["lockCode${tIdx}"] ?: valMap["tstate${tIdx}"])
        if (!lCodes.isEmpty()) bCfg.lockCodes = lCodes
    }
    return [
        id    : nextId("trig"),
        kind  : "trigger",
        type  : binType,
        label : "${rawCap} ${ev}: ${brSummarizeDevs(devs, devLabels)}",
        config: bCfg
    ]
}

// Compiles RM 5.1 Action Lists including full Repeat..End-Rep loop subgraphs via rm51CompileActionListSubgraph
Map rm51CompileActionListWithRepeats(Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<Long, String> devLabels, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings, String ruleCtx) {
    return rm51CompileActionListSubgraph(cVal, cDevs, devLabels, cSt, nextId, warnings, ruleCtx)
}
