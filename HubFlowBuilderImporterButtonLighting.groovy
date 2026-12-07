library(
    name: "HubFlowBuilderImporterButtonLighting",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "100% Fidelity Rule Importers for Hubitat Button Controllers (Button Controller 5.1 / Button Rule 5.1 / Basic Button Controller / Dimmer Button Controller) and Motion and Mode Lighting Apps."
)

// ============================================================================
// 1. BUTTON CONTROLLER IMPORTER (Button Controller 5.1 / 3.x / Basic / Dimmer BC)
// ============================================================================

Map translateButtonControllerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!(typeLow.contains("button controller") || typeLow.startsWith("button rule") || typeLow.startsWith("basic button"))) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Button Controller."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.label ?: "Button Controller #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Button Controller #${sourceAppId}"

    // Case A: Dimmer Button Controller (Child App) 3 (RMoRobert)
    if (typeLow.contains("dimmer button controller")) {
        return translateDimmerButtonControllerToFlow(sourceAppId, cleanName, instApp, valMap, devIdsMap, devLabels, stMap)
    }

    // Case B: Button Controller-5.1 container with grandchild Button Rule-5.1 payloads OR standalone Button Rule-5.1
    List childPayloads = (statusData?.childRules instanceof List) ? (List) statusData.childRules : []
    if (typeLow.startsWith("button rule")) {
        childPayloads = [statusData]
    }
    if (typeLow.startsWith("basic button")) {
        return translateBasicButtonControllerToFlow(sourceAppId, cleanName, instApp, valMap, devIdsMap, devLabels, stMap, childPayloads)
    }

    List<Long> parentBtnDevs = devIdsMap["buttonDev"] ?: devIdsMap["buttonDevice"] ?: []
    if (parentBtnDevs.isEmpty() && stMap.buttonDev instanceof Collection) {
        parentBtnDevs = brSortedLongs(stMap.buttonDev)
    }

    if (childPayloads.isEmpty()) {
        // Legacy Button Controller-3.x or unconfigured Button Controller-5.1
        Map legacyAttempt = translateLegacyButtonController3ToFlow(sourceAppId, cleanName, parentBtnDevs, instApp, valMap, devIdsMap, devLabels, stMap)
        if (legacyAttempt.success == true) return legacyAttempt
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Button Controller '${cleanName}' (#${sourceAppId}) has no configured Button Rules yet."
        ]
    }

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    List<Map> localVars = []
    Set<String> seenLocalVarNames = new HashSet<String>()
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    childPayloads.each { def rawChild ->
        if (!(rawChild instanceof Map)) return
        Map cEx = extractStatusJsonMaps((Map) rawChild)
        Map<String, Object> cVal = (Map<String, Object>) cEx.valMap
        Map<String, List<Long>> cDevs = (Map<String, List<Long>>) cEx.devIdsMap
        Map<Long, String> cLbls = (Map<Long, String>) cEx.devLabels
        Map<String, Object> cSt = (Map<String, Object>) cEx.stMap
        devLabels.putAll(cLbls)

        List<Long> bDevs = cDevs["tDev1"] ?: cDevs["buttonDev"] ?: parentBtnDevs
        if (bDevs.isEmpty()) return

        String bEvtRaw = (cVal.tstate1 ?: "pushed").toString().trim().toLowerCase()
        String bEvt = bEvtRaw.contains("held") ? "held" : (bEvtRaw.contains("double") ? "doubleTapped" : (bEvtRaw.contains("releas") ? "released" : "pushed"))
        int btnNum = brParseInt(cVal.ButtontDev1 ?: cVal.btnNo, 1)

        // Merge local variables defined on Button Rule-5.1
        if (cSt.allLocalVars instanceof Map) {
            ((Map) cSt.allLocalVars).each { def vNameObj, def vMeta ->
                String vNm = (vNameObj ?: "").toString().trim()
                if (!vNm || vNm.contains("%") || seenLocalVarNames.contains(vNm.toLowerCase())) return
                seenLocalVarNames.add(vNm.toLowerCase())
                String rawVt = (vMeta instanceof Map ? vMeta.type : "string")?.toString()?.toLowerCase() ?: "string"
                String normVt = (rawVt in ["number", "decimal", "integer"]) ? "number" : (rawVt == "boolean" ? "boolean" : "string")
                def initV = (vMeta instanceof Map) ? vMeta.value : ""
                localVars << [name: vNm, type: normVt, initialValue: initV]
            }
        }
        if (!seenLocalVarNames.contains("privateboolean") && cSt["p.PB"] != null) {
            // Only register if referenced by an action
            List aKeys = (cSt.actionList instanceof List) ? (List) cSt.actionList : []
            Map aMap = (cSt.actions instanceof Map) ? (Map) cSt.actions : [:]
            if (aKeys.any { aMap[it.toString()]?.method?.toString()?.contains("PrivateBoolean") }) {
                seenLocalVarNames.add("privateboolean")
                localVars << [name: "PrivateBoolean", type: "boolean", initialValue: brParseBool(cSt["p.PB"], true)]
            }
        }

        String trigId = nextId("trig")
        nodes << [
            id    : trigId,
            kind  : "trigger",
            type  : "button",
            label : "Button #${btnNum} ${bEvt}",
            config: [deviceIds: bDevs, event: bEvt, buttonNumber: btnNum]
        ]

        Map subRes = rm51CompileActionListSubgraph(cVal, cDevs, devLabels, cSt, nextId, warnings, "Button #${btnNum} ${bEvt}")
        nodes.addAll((List<Map>) subRes.nodes)
        edges.addAll((List<Map>) subRes.edges)
        if (subRes.entryId) {
            edges << [from: trigId, to: (subRes.entryId as String), port: "next"]
        }
    }

    if (nodes.findAll { it.kind == "trigger" }.isEmpty() || edges.isEmpty()) {
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Button Controller '${cleanName}' (#${sourceAppId}) has no actions configured on its button rules yet."
        ]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    Map flowDoc = [
        version           : 1,
        origin            : "Import from Button Controller",
        retriggerMode     : "parallel",
        logging           : ["triggers", "actions"],
        localVariables    : localVars,
        requiredExpression: [
            enabled             : !reqConds.isEmpty(),
            operator            : "all",
            cancelPendingOnFalse: false,
            conditions          : reqConds
        ],
        nodes             : nodes,
        edges             : edges
    ]

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : flowDoc,
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// Compile RM 5.1 / Button Rule 5.1 actionList + IF/ELSE-IF/ELSE/END-IF into a DAG subgraph
Map rm51CompileActionListSubgraph(Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<Long, String> devLabels, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings, String ruleCtx) {
    List<Map> subNodes = []
    List<Map> subEdges = []
    List rawActList = (cSt.actionList instanceof List) ? (List) cSt.actionList : []
    Map actionsMeta = (cSt.actions instanceof Map) ? (Map) cSt.actions : [:]
    Set<String> disabledSet = (cSt.disabledActions instanceof Collection) ? ((Collection) cSt.disabledActions).collect { it.toString() } as Set : ([] as Set)

    String entryId = null
    List<Map> curTails = [] // [[id: nodeId, port: portName]]
    List<Map> ifStack = []
    List<Map> repeatStack = []

    Closure connectFromTails = { String targetNodeId ->
        if (entryId == null && curTails.isEmpty() && ifStack.isEmpty() && repeatStack.isEmpty()) {
            entryId = targetNodeId
        } else {
            curTails.each { Map t -> subEdges << [from: (t.id as String), to: targetNodeId, port: (t.port as String)] }
        }
    }

    Closure appendLinearStep = { Map stepNode ->
        if (!stepNode.id) stepNode.id = nextId(stepNode.kind == "wait" ? "wait" : (stepNode.kind == "decision" ? "dec" : "act"))
        subNodes << stepNode
        connectFromTails(stepNode.id as String)
        curTails = [[id: (stepNode.id as String), port: "next"]]
    }

    for (def rawK : rawActList) {
        String k = rawK.toString()
        Boolean isStepDisabled = disabledSet.contains(k) || brParseBool(cVal["disable${k}"], false)
        Map meta = (actionsMeta[k] instanceof Map) ? (Map) actionsMeta[k] : [:]
        String method = (meta.method ?: cVal["actSubType.${k}"] ?: "").toString().trim()
        if (!method || method == "getComment") continue

        // Structural IF / ELSE-IF / ELSE / END-IF
        if (method == "getIfThen") {
            Map parsedGrp = rm51ExtractEvalGroup(k, meta, cVal, cDevs, cSt, nextId, warnings)
            String decId = nextId("dec")
            Map branchMap = [port: "b0", label: "IF", operator: (parsedGrp.operator ?: "all"), conditions: (parsedGrp.conditions ?: [])]
            if (parsedGrp.groups instanceof List && !((List) parsedGrp.groups).isEmpty()) branchMap.groups = parsedGrp.groups
            if (parsedGrp.negate == true) branchMap.negate = true
            Map decNode = [
                id    : decId,
                kind  : "decision",
                type  : "ifElse",
                label : "IF Condition",
                config: [hasElse: false, branches: [branchMap]]
            ]
            if (isStepDisabled) decNode.disabled = true
            subNodes << decNode
            connectFromTails(decId)
            ifStack << [decNode: decNode, endTails: [], hasExplicitElse: false]
            curTails = [[id: decId, port: "b0"]]
            continue
        }
        if (method == "getElseIf" && !ifStack.isEmpty()) {
            Map frame = ifStack[ifStack.size() - 1]
            ((List) frame.endTails).addAll(curTails)
            List branches = (List) frame.decNode.config.branches
            int bIdx = branches.size()
            String pName = "b${bIdx}"
            Map parsedGrp = rm51ExtractEvalGroup(k, meta, cVal, cDevs, cSt, nextId, warnings)
            Map branchMap = [port: pName, label: "ELSE-IF #${bIdx}", operator: (parsedGrp.operator ?: "all"), conditions: (parsedGrp.conditions ?: [])]
            if (parsedGrp.groups instanceof List && !((List) parsedGrp.groups).isEmpty()) branchMap.groups = parsedGrp.groups
            if (parsedGrp.negate == true) branchMap.negate = true
            branches << branchMap
            curTails = [[id: (frame.decNode.id as String), port: pName]]
            continue
        }
        if (method == "getElse" && !ifStack.isEmpty()) {
            Map frame = ifStack[ifStack.size() - 1]
            ((List) frame.endTails).addAll(curTails)
            frame.decNode.config.hasElse = true
            frame.hasExplicitElse = true
            curTails = [[id: (frame.decNode.id as String), port: "else"]]
            continue
        }
        if (method == "getEndIf" && !ifStack.isEmpty()) {
            Map frame = ifStack.remove(ifStack.size() - 1)
            List<Map> allOut = new ArrayList<Map>((List) frame.endTails)
            allOut.addAll(curTails)
            if (!frame.hasExplicitElse) {
                frame.decNode.config.hasElse = true
                allOut << [id: (frame.decNode.id as String), port: "else"]
            }
            if (allOut.size() > 1) {
                String mId = nextId("mrg")
                subNodes << [id: mId, kind: "merge", type: "merge", label: "END-IF", config: [:]]
                allOut.each { Map t -> subEdges << [from: (t.id as String), to: mId, port: (t.port as String)] }
                curTails = [[id: mId, port: "next"]]
            } else {
                curTails = allOut
            }
            continue
        }
        // Structural Repeat .. End-Rep
        if (method in ["getRepeatActs", "getRepeatWhile", "getRepeatUntil"]) {
            int repH = brParseInt(cVal["repHor.${k}"] ?: cVal["delayHor.${k}"], 0)
            int repM = brParseInt(cVal["repMin.${k}"] ?: cVal["delayMin.${k}"], 0)
            int repS = brParseInt(cVal["repSec.${k}"] ?: cVal["delaySec.${k}"], 0)
            if (repH == 0 && repM == 0 && repS == 0) repS = 5
            int maxTimes = Math.max(brParseInt(cVal["repN.${k}"], 100), 1)
            Map repCfg = [
                useLoopPort  : true,
                hours        : repH,
                minutes      : repM,
                seconds      : repS,
                maxIterations: maxTimes
            ]
            Map evalMap = (cSt.eval instanceof Map) ? (Map) cSt.eval : [:]
            boolean hasWhileExpr = (method in ["getRepeatWhile", "getRepeatUntil"]) || evalMap.containsKey(k) || (meta.cond != null && meta.cond.toString() != "0" && meta.cond.toString() != "")
            if (hasWhileExpr) {
                Map wGrp = rm51ExtractEvalGroup(k, meta, cVal, cDevs, cSt, nextId, warnings)
                boolean hasAnyItems = (wGrp.conditions instanceof List && !((List) wGrp.conditions).isEmpty()) || (wGrp.groups instanceof List && !((List) wGrp.groups).isEmpty())
                if (hasAnyItems) {
                    if (method != "getRepeatUntil") {
                        wGrp.negate = !(wGrp.negate == true)
                    }
                    repCfg.stopWhen = wGrp
                }
            }
            int totRepSec = Math.max((repH * 3600) + (repM * 60) + repS, 1)
            String repId = nextId("act")
            Map repNode = [
                id    : repId,
                kind  : "action",
                type  : "repeatAction",
                label : "Repeat Every ${formatDurationCompact(totRepSec)} (x${maxTimes})",
                config: repCfg
            ]
            if (isStepDisabled) repNode.disabled = true
            subNodes << repNode
            connectFromTails(repId)
            repeatStack << [repNode: repNode]
            curTails = [[id: repId, port: "loop"]]
            continue
        }
        if (method == "getEndRep") {
            if (!repeatStack.isEmpty()) {
                Map rFrame = repeatStack.remove(repeatStack.size() - 1)
                curTails = [[id: (rFrame.repNode.id as String), port: "next"]]
            }
            continue
        }
        if (method == "getStopRepeat") {
            Map stopNode = [kind: "action", type: "cancelPendingWaits", label: "Stop Repeating Actions", config: [:]]
            if (isStepDisabled) stopNode.disabled = true
            appendLinearStep(stopNode)
            continue
        }
        if (method == "getExitRule") {
            if (isStepDisabled) {
                appendLinearStep([kind: "action", type: "logMessage", label: "Exit Rule", disabled: true, config: [level: "debug", message: "Exit Rule"]])
            } else {
                curTails = []
            }
            continue
        }

        // Per-action inline delay if configured on this step
        int inlineDelaySec = rm51ExtractInlineDelaySeconds(k, cVal)
        if (inlineDelaySec > 0) {
            Map dlyStep = [
                kind  : "wait",
                type  : "delay",
                label : "Delay ${formatDurationCompact(inlineDelaySec)}",
                config: [minutes: (int) (inlineDelaySec / 60), seconds: (inlineDelaySec % 60)]
            ]
            if (isStepDisabled) dlyStep.disabled = true
            appendLinearStep(dlyStep)
        }

        // Simple conditional wrapper on single action if meta.cond != null && meta.cond != 0
        String simpleCondKey = (meta.cond != null && meta.cond.toString() != "0" && meta.cond.toString() != "") ? meta.cond.toString() : (cVal["useCondNdx.${k}"] ?: "").toString()
        List<Map> translatedSteps = rm51TranslateSingleAction(k, method, meta, cVal, cDevs, devLabels, cSt, nextId, warnings, ruleCtx)
        if (translatedSteps.isEmpty()) continue
        if (isStepDisabled) {
            translatedSteps.each { Map stp -> stp.disabled = true }
        }

        if (simpleCondKey && simpleCondKey != "0") {
            Map sCond = rm51BuildSingleConditionByIndex(simpleCondKey, cVal, cDevs, cSt, nextId, warnings)
            if (sCond != null) {
                String decId = nextId("dec")
                String mrgId = nextId("mrg")
                Map scDecNode = [id: decId, kind: "decision", type: "ifElse", label: "Simple Condition", config: [hasElse: true, branches: [[port: "b0", label: "IF", operator: "all", conditions: [sCond]]]]]
                if (isStepDisabled) scDecNode.disabled = true
                subNodes << scDecNode
                connectFromTails(decId)
                curTails = [[id: decId, port: "b0"]]
                translatedSteps.each { Map stp -> appendLinearStep(stp) }
                subNodes << [id: mrgId, kind: "merge", type: "merge", label: "Continue", config: [:]]
                curTails.each { Map t -> subEdges << [from: (t.id as String), to: mrgId, port: (t.port as String)] }
                subEdges << [from: decId, to: mrgId, port: "else"]
                curTails = [[id: mrgId, port: "next"]]
                continue
            }
        }

        translatedSteps.each { Map stp -> appendLinearStep(stp) }
    }

    return [nodes: subNodes, edges: subEdges, entryId: entryId]
}

int rm51ExtractInlineDelaySeconds(String k, Map<String, Object> cVal) {
    String dAct = (cVal["delayAct.${k}"] ?: "none").toString().toLowerCase()
    if (dAct == "none" || dAct == "false" || dAct == "") return 0
    int h = brParseInt(cVal["delayHor.${k}"] ?: cVal["delayHrs.${k}"], 0)
    int m = brParseInt(cVal["delayMin.${k}"], 0)
    int s = brParseInt(cVal["delaySec.${k}"], 0)
    return Math.max((h * 3600) + (m * 60) + s, 0)
}

Map rm51ExtractEvalGroup(String k, Map meta, Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings) {
    Map evalMap = (cSt.eval instanceof Map) ? (Map) cSt.eval : [:]
    def tokens = evalMap[k] ?: (meta?.rule != null ? evalMap[meta.rule.toString()] : null)
    String fallbackIdx = (cVal["useCondNdx.${k}"] ?: (meta?.cond != null && meta.cond.toString() != "0" ? meta.cond.toString() : "")).toString().trim()
    Collection tokColl = (tokens instanceof Collection) ? (Collection) tokens : []
    return rm51ParseEvalConditionGroup(tokColl, fallbackIdx, cVal, cDevs, cSt, nextId, warnings)
}

Map rm51ParseEvalConditionGroup(Collection rawTokens, String fallbackIdx, Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings) {
    List<String> norm = []
    if (rawTokens != null) {
        rawTokens.each { def rt ->
            String s = (rt ?: "").toString().trim()
            if (!s) return
            StringBuilder cur = new StringBuilder()
            for (int ci = 0; ci < s.length(); ci++) {
                char ch = s.charAt(ci)
                if (ch == '(' as char || ch == ')' as char) {
                    if (cur.length() > 0) {
                        norm << cur.toString().trim()
                        cur.setLength(0)
                    }
                    norm << ch.toString()
                } else {
                    cur.append(ch)
                }
            }
            if (cur.length() > 0) {
                String rem = cur.toString().trim()
                if (rem) norm << rem
            }
        }
    }
    norm = norm.findAll { it != null && it != "" }
    if (norm.isEmpty() && fallbackIdx && fallbackIdx != "0") {
        Map fc = rm51BuildSingleConditionByIndex(fallbackIdx, cVal, cDevs, cSt, nextId, warnings)
        return [operator: "all", conditions: (fc != null ? [fc] : [])]
    }
    if (norm.isEmpty()) {
        return [operator: "all", conditions: []]
    }

    int[] pos = [0]
    Closure parseOrExpr
    Closure parseAndTerm
    Closure parseFactor

    Closure toGroupMap = { List<Map> astItems, String op ->
        List<Map> conds = []
        List<Map> grps = []
        astItems.each { Map it ->
            if (it == null) return
            if (it._astKind == "cond" && it.cond instanceof Map) {
                conds << (Map) it.cond
            } else if (it._astKind == "group" && it.group instanceof Map) {
                Map gm = (Map) it.group
                boolean hasC = (gm.conditions instanceof List && !((List) gm.conditions).isEmpty())
                boolean hasG = (gm.groups instanceof List && !((List) gm.groups).isEmpty())
                if (hasC || hasG) grps << gm
            }
        }
        Map res = [operator: op, conditions: conds]
        if (!grps.isEmpty()) res.groups = grps
        return res
    }

    parseFactor = { int depth ->
        if (pos[0] >= norm.size() || depth > 4) return null
        boolean neg = false
        while (pos[0] < norm.size() && norm[pos[0]].equalsIgnoreCase("NOT")) {
            neg = !neg
            pos[0]++
        }
        if (pos[0] >= norm.size()) return null
        String tok = norm[pos[0]]
        if (tok == "(") {
            pos[0]++
            Map innerGrp = parseOrExpr(depth + 1)
            if (pos[0] < norm.size() && norm[pos[0]] == ")") pos[0]++
            if (innerGrp == null) return null
            if (neg) innerGrp.negate = !(innerGrp.negate == true)
            return [_astKind: "group", group: innerGrp]
        }
        if (tok.isInteger()) {
            pos[0]++
            Map c = rm51BuildSingleConditionByIndex(tok, cVal, cDevs, cSt, nextId, warnings)
            if (c == null) return null
            if (neg) c.negate = !(c.negate == true)
            return [_astKind: "cond", cond: c]
        }
        pos[0]++
        return null
    }

    parseAndTerm = { int depth ->
        List<Map> items = []
        while (pos[0] < norm.size()) {
            if (norm[pos[0]] == ")" || norm[pos[0]].equalsIgnoreCase("OR") || norm[pos[0]].equalsIgnoreCase("XOR")) break
            if (norm[pos[0]].equalsIgnoreCase("AND")) {
                pos[0]++
                continue
            }
            Map f = parseFactor(depth)
            if (f != null) items << f
        }
        return items
    }

    parseOrExpr = { int depth ->
        List<List<Map>> orTerms = []
        while (pos[0] < norm.size()) {
            if (norm[pos[0]] == ")") break
            if (norm[pos[0]].equalsIgnoreCase("OR") || norm[pos[0]].equalsIgnoreCase("XOR")) {
                pos[0]++
                continue
            }
            List<Map> term = parseAndTerm(depth)
            if (!term.isEmpty()) orTerms << term
        }
        if (orTerms.isEmpty()) return [operator: "all", conditions: []]
        if (orTerms.size() == 1) {
            List<Map> singleTerm = orTerms[0]
            if (singleTerm.size() == 1 && singleTerm[0]._astKind == "group") {
                return (Map) singleTerm[0].group
            }
            return toGroupMap(singleTerm, "all")
        }
        List<Map> orAstItems = []
        orTerms.each { List<Map> term ->
            if (term.size() == 1) {
                orAstItems << term[0]
            } else {
                orAstItems << [_astKind: "group", group: toGroupMap(term, "all")]
            }
        }
        return toGroupMap(orAstItems, "any")
    }

    return parseOrExpr(0)
}

Map rm51BuildSingleConditionByIndex(String cIdx, Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings) {
    String cap = (cVal["rCapab_${cIdx}"] ?: "").toString().trim()
    String capLow = cap.toLowerCase()
    if (!cap) return null
    Boolean isNot = brParseBool(cVal["not${cIdx}"], false)

    if (capLow.contains("private boolean")) {
        Boolean wantPb = brParseBool(cVal["state_${cIdx}"], true)
        if (isNot) wantPb = !wantPb
        return [id: nextId("c"), type: "variable", config: [scope: "local", varName: "PrivateBoolean", operator: "eq", compareSource: "constant", value: wantPb.toString()]]
    }

    if (capLow.contains("between two times") || capLow.contains("time")) {
        String sX = (cVal["starting${cIdx}"] ?: "A specific time").toString()
        String eX = (cVal["ending${cIdx}"] ?: "A specific time").toString()
        String sType = (sX == "Sunrise") ? "sunrise" : ((sX == "Sunset") ? "sunset" : "clock")
        String eType = (eX == "Sunrise") ? "sunrise" : ((eX == "Sunset") ? "sunset" : "clock")
        String sTm = (sType == "clock") ? brNormalizeHHmm(cVal["startingA${cIdx}"], "07:00") : "00:00"
        String eTm = (eType == "clock") ? brNormalizeHHmm(cVal["endingA${cIdx}"], "22:00") : "00:00"
        int sOff = brParseInt(cVal["startSunriseOffset${cIdx}"] ?: cVal["startSunsetOffset${cIdx}"], 0)
        int eOff = brParseInt(cVal["endSunriseOffset${cIdx}"] ?: cVal["endSunsetOffset${cIdx}"], 0)
        Map tbCond = [id: nextId("c"), type: "timeBetween", config: [startType: sType, startTime: sTm, startOffsetMinutes: sOff, endType: eType, endTime: eTm, endOffsetMinutes: eOff]]
        if (isNot) tbCond.negate = true
        return tbCond
    }
    if (capLow.contains("days of week")) {
        List<Integer> ds = brExtractDaysOfWeek(cVal["days_${cIdx}"] ?: cVal["days${cIdx}"])
        if (!ds.isEmpty()) {
            Map dwCond = [id: nextId("c"), type: "daysOfWeek", config: [days: ds]]
            if (isNot) dwCond.negate = true
            return dwCond
        }
    }
    if (capLow == "mode") {
        Map mCfg = brExtractModesConfig(cVal["modes_${cIdx}"] ?: cVal["modes${cIdx}"] ?: cVal["state_${cIdx}"])
        if (mCfg != null) {
            if (isNot) mCfg.negate = true
            return [id: nextId("c"), type: "systemMode", config: mCfg]
        }
    }
    if (capLow.contains("hsm")) {
        List<String> sts = brExtractHsmStatuses(cVal["state_${cIdx}"])
        Map hCond = [id: nextId("c"), type: "hsmStatus", config: [statuses: sts]]
        if (isNot) hCond.negate = true
        return hCond
    }
    if (capLow.contains("variable")) {
        String vn = (cVal["var_${cIdx}"] ?: cVal["rVar_${cIdx}"] ?: "").toString().trim()
        if (vn) {
            String op = brNormalizeNumericOp(cVal["RelrDev_${cIdx}"], "eq")
            boolean isHv = false
            try { isHv = (getAllGlobalVars() ?: [:]).containsKey(vn) } catch (Exception ignored) {}
            Map vCond = [id: nextId("c"), type: "variable", config: [scope: (isHv ? "global" : "local"), varName: vn, operator: op, compareSource: "constant", value: (cVal["state_${cIdx}"] ?: "").toString()]]
            if (isNot) vCond.negate = true
            return vCond
        }
    }

    List<Long> devs = cDevs["rDev_${cIdx}"] ?: []
    if (devs.isEmpty()) return null
    String matchMode = brParseBool(cVal["AllrDev_${cIdx}"], false) ? "all" : "any"
    Map<String, String> numCapMap = ["illuminance": "illuminance", "temperature": "temperature", "humidity": "humidity", "dimmer level": "level", "shade position": "position", "power meter": "power", "energy meter": "energy", "battery": "battery"]
    String numType = numCapMap.find { k, v -> capLow.contains(k) }?.value
    if (numType != null) {
        String op = brNormalizeNumericOp(cVal["RelrDev_${cIdx}"], "lte")
        Double v = brParseDouble(cVal["state_${cIdx}"]) ?: 0d
        Map nCond = [id: nextId("c"), type: numType, config: [deviceIds: devs, operator: op, value: (v == Math.floor(v) ? v.intValue() : v), matchMode: matchMode]]
        if (isNot) nCond.negate = true
        return nCond
    }
    Map<String, String> binCapMap = ["switch": "switch", "motion": "motion", "contact": "contact", "presence": "presence", "lock": "lock", "water": "water", "smoke": "smoke", "carbon monoxide": "carbonMonoxide", "valve": "valve", "garage": "door", "door": "door", "shade": "windowShade", "acceleration": "acceleration", "shock": "shock"]
    String binType = binCapMap.find { k, v -> capLow.contains(k) }?.value ?: "switch"
    String st = (cVal["state_${cIdx}"] ?: "on").toString().trim().toLowerCase()
    if (isNot) {
        Map<String, String> inv = ["on": "off", "off": "on", "active": "inactive", "inactive": "active", "open": "closed", "closed": "open", "locked": "unlocked", "unlocked": "locked", "present": "not present", "not present": "present", "wet": "dry", "dry": "wet"]
        st = inv[st] ?: st
    }
    return [id: nextId("c"), type: binType, config: [deviceIds: devs, state: st, matchMode: matchMode]]
}
''' + "\n" + '''
List<Map> rm51TranslateSingleAction(String k, String method, Map meta, Map<String, Object> cVal, Map<String, List<Long>> cDevs, Map<Long, String> devLabels, Map<String, Object> cSt, Closure<String> nextId, List<String> warnings, String ruleCtx) {
    List<Long> swDevs = cDevs["onSwitch.${k}"] ?: cDevs["offSwitch.${k}"] ?: cDevs["onOffSwitch.${k}"] ?: cDevs["toggleSwitch.${k}"] ?: cDevs["dimA.${k}"] ?: cDevs["toggleDimmer.${k}"] ?: cDevs["bulbs.${k}"] ?: cDevs["bulb.${k}"] ?: cDevs["ctBulb.${k}"] ?: cDevs["lock.${k}"] ?: cDevs["unlock.${k}"] ?: cDevs["valve.${k}"] ?: cDevs["shade.${k}"] ?: cDevs["fan.${k}"] ?: cDevs["therm.${k}"] ?: cDevs["chime.${k}"] ?: cDevs["player.${k}"] ?: cDevs["button.${k}"] ?: cDevs["refresh.${k}"] ?: cDevs["customDev.${k}"] ?: []

    switch (method) {
        case "getOnSwitch":
            if (swDevs.isEmpty()) return []
            return [[kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getOffSwitch":
            if (swDevs.isEmpty()) return []
            return [[kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getOnOffSwitch":
            if (swDevs.isEmpty()) return []
            boolean turnOnFlag = brParseBool(cVal["onOff.${k}"], true)
            return [[kind: "action", type: (turnOnFlag ? "turnOn" : "turnOff"), label: "${turnOnFlag ? 'Turn On' : 'Turn Off'}: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getToggleSwitch":
            if (swDevs.isEmpty()) return []
            return [[kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getSetDimmer":
        case "getFadeDimmer":
            List<Long> dDevs = cDevs["dimA.${k}"] ?: cDevs["fadeDim.${k}"] ?: swDevs
            if (dDevs.isEmpty()) return []
            int lvl = Math.min(Math.max(brParseInt(cVal["dimLA.${k}"] ?: cVal["targetL.${k}"], 100), 0), 100)
            Double fadeSec = brParseDouble(cVal["dimRA.${k}"] ?: cVal["fadeT.${k}"])
            if (method == "getFadeDimmer" && fadeSec != null && brParseBool(cVal["fadeMin.${k}"], true)) fadeSec = fadeSec * 60d
            Map dCfg = [deviceIds: dDevs, level: lvl]
            if (fadeSec != null && fadeSec > 0d) dCfg.duration = fadeSec
            return [[kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${brSummarizeDevs(dDevs, devLabels)}", config: dCfg]]
        case "getToggleDimmer":
            List<Long> tdDevs = cDevs["toggleDimmer.${k}"] ?: cDevs["dimA.${k}"] ?: swDevs
            if (tdDevs.isEmpty()) return []
            int tLvl = Math.min(Math.max(brParseInt(cVal["dimLA.${k}"], 100), 0), 100)
            return [[kind: "action", type: "toggle", label: "Toggle Dimmer (${tLvl}%): ${brSummarizeDevs(tdDevs, devLabels)}", config: [deviceIds: tdDevs, level: tLvl]]]
        case "getAdjustDimmer":
            List<Long> adDevs = cDevs["dimAdjust.${k}"] ?: cDevs["dimA.${k}"] ?: swDevs
            if (adDevs.isEmpty()) return []
            int delta = brParseInt(cVal["dimLA.${k}"] ?: cVal["dimAdj.${k}"], 10)
            return [[kind: "action", type: "adjustLevel", label: "Adjust Dimmer ${delta >= 0 ? '+' + delta : delta}%", config: [deviceIds: adDevs, delta: delta]]]
        case "getRLDimmer":
            List<Long> rlDevs = cDevs["rlDim.${k}"] ?: cDevs["dimA.${k}"] ?: swDevs
            if (rlDevs.isEmpty()) return []
            String dir = (cVal["rlDir.${k}"] ?: "up").toString().toLowerCase().contains("down") || (cVal["rlDir.${k}"] ?: "").toString().toLowerCase().contains("lower") ? "down" : "up"
            return [[kind: "action", type: "startLevelChange", label: "Start Dimmer ${dir.capitalize()}", config: [deviceIds: rlDevs, direction: dir]]]
        case "getStopDimmer":
        case "getStopFade":
        case "getStopCTFade":
            List<Long> stDevs = cDevs["stopDim.${k}"] ?: cDevs["dimA.${k}"] ?: swDevs
            if (stDevs.isEmpty()) return []
            return [[kind: "action", type: "stopLevelChange", label: "Stop Dimmer Change", config: [deviceIds: stDevs]]]
        case "getSetColor":
        case "getToggleColor":
            List<Long> cBulbs = cDevs["bulbs.${k}"] ?: cDevs["bulb.${k}"] ?: swDevs
            if (cBulbs.isEmpty()) return []
            String colName = (cVal["color.${k}"] ?: "Warm White").toString()
            Map resolved = brResolveHubitatColor(colName, (cVal["colorHex.${k}"] ?: "").toString())
            int cLvl = (cVal["colorLevel.${k}"] != null && cVal["colorLevel.${k}"].toString().trim() != "") ? brParseInt(cVal["colorLevel.${k}"], 100) : (resolved.level != null ? (resolved.level as int) : 100)
            String mode = (method == "getToggleColor") ? "toggle" : (colName.toLowerCase().contains("random") ? "random" : "custom")
            return [[kind: "action", type: "setColor", label: "${mode == 'toggle' ? 'Toggle' : 'Set'} Color: ${brSummarizeDevs(cBulbs, devLabels)}", config: [deviceIds: cBulbs, mode: mode, hue: (resolved.hue ?: 11), saturation: (resolved.saturation ?: 100), level: cLvl]]]
        case "getSetColorTemp":
        case "getFadeCT":
        case "getToggleColorTemp":
            List<Long> ctBulbs = cDevs["ctBulb.${k}"] ?: cDevs["bulb.${k}"] ?: swDevs
            if (ctBulbs.isEmpty()) return []
            int ct = brParseInt(cVal["ctL.${k}"] ?: cVal["colorTemp.${k}"], 2700)
            Integer ctLvl = (cVal["ctLevel.${k}"] ?: cVal["dimLA.${k}"]) ? brParseInt(cVal["ctLevel.${k}"] ?: cVal["dimLA.${k}"], 100) : null
            if (method == "getToggleColorTemp") {
                Map tcCfg = [deviceIds: ctBulbs, colorTemperature: ct]
                if (ctLvl != null) tcCfg.level = ctLvl
                return [[kind: "action", type: "toggle", label: "Toggle CT (${ct}K): ${brSummarizeDevs(ctBulbs, devLabels)}", config: tcCfg]]
            }
            Map ctCfg = [deviceIds: ctBulbs, colorTemperature: ct]
            if (ctLvl != null) ctCfg.level = ctLvl
            Double ctFade = brParseDouble(cVal["ctFadeT.${k}"] ?: cVal["dimRA.${k}"])
            if (ctFade != null && ctFade > 0d) ctCfg.duration = ctFade
            return [[kind: "action", type: "setColorTemperature", label: "Set CT ${ct}K: ${brSummarizeDevs(ctBulbs, devLabels)}", config: ctCfg]]
        case "getAdjustCT":
        case "getRaiseLowerCT":
            List<Long> actBulbs = cDevs["ctBulb.${k}"] ?: cDevs["bulb.${k}"] ?: swDevs
            if (actBulbs.isEmpty()) return []
            int ctDelta = brParseInt(cVal["ctAdj.${k}"] ?: cVal["ctL.${k}"] ?: cVal["dimLA.${k}"], 200)
            return [[kind: "action", type: "adjustColorTemperature", label: "Adjust CT ${ctDelta >= 0 ? '+' + ctDelta : ctDelta}K", config: [deviceIds: actBulbs, delta: ctDelta, minCT: 1800, maxCT: 6500]]]
        case "getPing":
        case "ping":
            String pingIp = (cVal["pingIP.${k}"] ?: cVal["ip.${k}"] ?: cVal["host.${k}"] ?: "").toString().trim()
            if (!pingIp) return []
            int pCnt = Math.min(Math.max(brParseInt(cVal["pingCount.${k}"] ?: cVal["count.${k}"], 3), 1), 5)
            Map pCfg = [host: pingIp, count: pCnt]
            String pVar = (cVal["pingVar.${k}"] ?: cVal["var.${k}"] ?: "").toString().trim()
            if (pVar) {
                boolean isGvP = false
                try { isGvP = (getAllGlobalVars() ?: [:]).containsKey(pVar) } catch (Exception ignored) {}
                pCfg.resultScope = isGvP ? "global" : "local"
                pCfg.resultVar = pVar
                pCfg.resultField = "packetLoss"
            }
            return [[kind: "action", type: "pingHost", label: "ICMP Ping ${pingIp}", config: pCfg]]
        case "getWriteFile":
        case "getAppendFile":
            String wfName = (cVal["fileName.${k}"] ?: cVal["file.${k}"] ?: "").toString().trim()
            String wfText = (cVal["fileStr.${k}"] ?: cVal["msg.${k}"] ?: "").toString()
            if (!wfName || !wfText) return []
            return [[kind: "action", type: "appendToFile", label: "Append to ${wfName}", config: [fileName: wfName, message: wfText, addNewline: true]]]
        case "getPushButton":
            List<Long> pbDevs = cDevs["pushBut.${k}"] ?: cDevs["button.${k}"] ?: swDevs
            if (pbDevs.isEmpty()) return []
            int bNum = brParseInt(cVal["butNum.${k}"], 1)
            String bAct = (cVal["butAct.${k}"] ?: "push").toString()
            return [[kind: "action", type: "pushButton", label: "Push Button #${bNum}", config: [deviceIds: pbDevs, action: bAct, buttonNumber: bNum]]]
        case "getLock":
            if (swDevs.isEmpty()) return []
            return [[kind: "action", type: "lock", label: "Lock: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getUnlock":
            if (swDevs.isEmpty()) return []
            return [[kind: "action", type: "unlock", label: "Unlock: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]]
        case "getGarageOpen":
        case "getGarageClose":
            List<Long> gdDevs = cDevs["garage.${k}"] ?: swDevs
            if (gdDevs.isEmpty()) return []
            String gCmd = method.contains("Close") ? "close" : "open"
            return [[kind: "action", type: "controlGarageDoor", label: "${gCmd.capitalize()} Garage Door", config: [deviceIds: gdDevs, command: gCmd]]]
        case "getOpenValve":
        case "getCloseValve":
            List<Long> vDevs = cDevs["valve.${k}"] ?: swDevs
            if (vDevs.isEmpty()) return []
            String vCmd = method.contains("Close") ? "close" : "open"
            return [[kind: "action", type: "controlValve", label: "${vCmd.capitalize()} Valve", config: [deviceIds: vDevs, command: vCmd]]]
        case "getSetShade":
        case "getOpenShade":
        case "getCloseShade":
            List<Long> shDevs = cDevs["shade.${k}"] ?: swDevs
            if (shDevs.isEmpty()) return []
            if (method == "getOpenShade") return [[kind: "action", type: "openShade", label: "Open Shade", config: [deviceIds: shDevs]]]
            if (method == "getCloseShade") return [[kind: "action", type: "closeShade", label: "Close Shade", config: [deviceIds: shDevs]]]
            int pos = brParseInt(cVal["shadePos.${k}"], 50)
            return [[kind: "action", type: "setShadePosition", label: "Shade ${pos}%", config: [deviceIds: shDevs, position: pos]]]
        case "getSetFan":
        case "getAdjustFan":
            List<Long> fnDevs = cDevs["fan.${k}"] ?: swDevs
            if (fnDevs.isEmpty()) return []
            String spd = (method == "getAdjustFan") ? "cycle" : (cVal["fanSpeed.${k}"] ?: "auto").toString().toLowerCase()
            return [[kind: "action", type: "setFanSpeed", label: "Fan Speed: ${spd}", config: [deviceIds: fnDevs, speed: spd]]]
        case "getSetThermostat":
        case "getThermostatMode":
        case "getThermostatFan":
        case "getHeatingSetpoint":
        case "getCoolingSetpoint":
            List<Long> thDevs = cDevs["therm.${k}"] ?: swDevs
            if (thDevs.isEmpty()) return []
            Map thCfg = [deviceIds: thDevs]
            if (cVal["thermMode.${k}"]) thCfg.thermostatMode = cVal["thermMode.${k}"].toString().toLowerCase()
            if (cVal["thermFan.${k}"]) thCfg.fanMode = cVal["thermFan.${k}"].toString().toLowerCase()
            if (cVal["heatSp.${k}"] != null && cVal["heatSp.${k}"].toString().trim() != "") thCfg.heatingSetpoint = brParseDouble(cVal["heatSp.${k}"])
            if (cVal["coolSp.${k}"] != null && cVal["coolSp.${k}"].toString().trim() != "") thCfg.coolingSetpoint = brParseDouble(cVal["coolSp.${k}"])
            return [[kind: "action", type: "controlThermostat", label: "Thermostat Control", config: thCfg]]
        case "getSetHSM":
            String hOp = brNormalizeHsmOperation(cVal["hsm.${k}"] ?: cVal["hsmOp.${k}"])
            return [[kind: "action", type: "setHsm", label: "Set HSM: ${hOp}", config: [operation: hOp]]]
        case "getMsg":
        case "getNotify":
        case "getSpeak":
            List<Map> msgOut = []
            String mTxt = (cVal["msg.${k}"] ?: "").toString()
            Boolean ran = brParseBool(cVal["ranMsg.${k}"], false)
            List<Long> nDevs = cDevs["note.${k}"] ?: []
            List<Long> spDevs = cDevs["speakDevice.${k}"] ?: []
            if (!nDevs.isEmpty() && mTxt) {
                Map nCfg = [deviceIds: nDevs, message: mTxt]
                if (ran) nCfg.randomPick = true
                msgOut << [kind: "action", type: "sendNotification", label: "Notify: ${brSummarizeDevs(nDevs, devLabels)}", config: nCfg]
            }
            if (!spDevs.isEmpty() && mTxt) {
                Map sCfg = [deviceIds: spDevs, message: mTxt]
                if (ran) sCfg.randomPick = true
                if (cVal["speakVolume.${k}"] != null && cVal["speakVolume.${k}"].toString().trim() != "") {
                    sCfg.volume = brParseInt(cVal["speakVolume.${k}"], 50)
                }
                msgOut << [kind: "action", type: "speak", label: "Speak: ${brSummarizeDevs(spDevs, devLabels)}", config: sCfg]
            }
            return msgOut
        case "getHttpRequest":
        case "getSendHttp":
            String hUrl = (cVal["httpUrl.${k}"] ?: cVal["url.${k}"] ?: "").toString().trim()
            if (!hUrl) return []
            String hMethod = (cVal["httpMethod.${k}"] ?: "GET").toString().toUpperCase()
            return [[kind: "action", type: "httpRequest", label: "HTTP ${hMethod}", config: [method: hMethod, url: hUrl, body: (cVal["httpBody.${k}"] ?: "").toString()]]]
        case "getLogMsg":
            String lTxt = (cVal["logMsg.${k}"] ?: cVal["msg.${k}"] ?: "").toString()
            if (!lTxt) return []
            return [[kind: "action", type: "logMessage", label: "Log Message", config: [level: "info", message: lTxt]]]
        case "getSetMode":
            Map mCfg = brExtractModesConfig(cVal["mode.${k}"] ?: cVal["setMode.${k}"])
            if (mCfg == null) return []
            Long mId = (mCfg.modeIds instanceof List && !((List) mCfg.modeIds).isEmpty()) ? ((List) mCfg.modeIds)[0] as Long : null
            String mNm = (mCfg.modes instanceof List && !((List) mCfg.modes).isEmpty()) ? ((List) mCfg.modes)[0].toString() : ""
            return [[kind: "action", type: "setMode", label: "Set Mode: ${mNm ?: mId}", config: [modeId: mId, modeName: mNm]]]
        case "getSetVariable":
            String vNm = (cVal["var.${k}"] ?: cVal["setVar.${k}"] ?: "").toString().trim()
            if (!vNm) return []
            boolean isGv = false
            try { isGv = (getAllGlobalVars() ?: [:]).containsKey(vNm) } catch (Exception ignored) {}
            return [[kind: "action", type: "setVariable", label: "Set ${vNm}", config: [scope: (isGv ? "global" : "local"), varName: vNm, operation: "set", value: (cVal["varVal.${k}"] ?: cVal["val.${k}"] ?: "").toString()]]]
        case "getSetPrivateBoolean":
            return [[kind: "action", type: "setVariable", label: "Set PrivateBoolean", config: [scope: "local", varName: "PrivateBoolean", operation: "set", value: (brParseBool(cVal["pvBool.${k}"], true) ? "true" : "false")]]]
        case "getCapture":
            List<Long> capDevs = cDevs["capture.${k}"] ?: swDevs
            if (capDevs.isEmpty()) return []
            return [[kind: "action", type: "captureDevices", label: "Capture Devices", config: [deviceIds: capDevs, slot: "default"]]]
        case "getRestore":
            List<Long> resDevs = cDevs["restore.${k}"] ?: cDevs["capture.1"] ?: swDevs
            if (resDevs.isEmpty()) return []
            return [[kind: "action", type: "restoreDevices", label: "Restore Devices", config: [deviceIds: resDevs, slot: "default"]]]
        case "getRefresh":
        case "getPoll":
            List<Long> rfDevs = cDevs["refresh.${k}"] ?: cDevs["poll.${k}"] ?: swDevs
            if (rfDevs.isEmpty()) return []
            String rCmd = (method == "getPoll") ? "poll" : "refresh"
            return [[kind: "action", type: "customCommand", label: "${rCmd.capitalize()}: ${brSummarizeDevs(rfDevs, devLabels)}", config: [deviceIds: rfDevs, command: rCmd, parameters: []]]]
        case "getCustomAction":
            List<Long> caDevs = cDevs["customDev.${k}"] ?: swDevs
            String cmd = (cVal["customCmd.${k}"] ?: "").toString().trim()
            if (caDevs.isEmpty() || !cmd) return []
            List<Map> params = []
            for (int p = 1; p <= 5; p++) {
                if (cVal["pType.${k}.${p}"] != null && cVal["pVal.${k}.${p}"] != null) {
                    params << [type: cVal["pType.${k}.${p}"].toString(), value: cVal["pVal.${k}.${p}"].toString()]
                }
            }
            return [[kind: "action", type: "customCommand", label: "Custom: ${cmd}()", config: [deviceIds: caDevs, command: cmd, parameters: params]]]
        case "getDelayedActs":
            int dh = brParseInt(cVal["delayHor.${k}"] ?: cVal["delayHrs.${k}"], 0)
            int dm = brParseInt(cVal["delayMin.${k}"], 0)
            int ds = brParseInt(cVal["delaySec.${k}"], 0)
            int tot = Math.max((dh * 3600) + (dm * 60) + ds, 1)
            boolean isRand = brParseBool(cVal["randomAct.${k}"] ?: cVal["rand.${k}"], false)
            Map dlCfg = [hours: (int) (tot / 3600), minutes: (int) ((tot % 3600) / 60), seconds: (tot % 60)]
            if (isRand) dlCfg.randomUpTo = true
            return [[kind: "wait", type: "delay", label: "${isRand ? 'Random ' : ''}Delay ${formatDurationCompact(tot)}", config: dlCfg]]
        case "getWaitExpr":
            int exprTimeoutSec = (brParseInt(cVal["wTimeoutH.${k}"], 0) * 3600) + (brParseInt(cVal["wTimeoutM.${k}"], 0) * 60) + brParseInt(cVal["wTimeoutS.${k}"], 0)
            int exprStaysSec = (brParseInt(cVal["wStaysH.${k}"] ?: cVal["SHours.${k}"], 0) * 3600) + (brParseInt(cVal["wStaysM.${k}"] ?: cVal["SMins.${k}"], 0) * 60) + brParseInt(cVal["wStaysS.${k}"] ?: cVal["SSecs.${k}"], 0)
            Map wExprGrp = rm51ExtractEvalGroup(k, meta, cVal, cDevs, cSt, nextId, warnings)
            boolean hasExprItems = (wExprGrp.conditions instanceof List && !((List) wExprGrp.conditions).isEmpty()) || (wExprGrp.groups instanceof List && !((List) wExprGrp.groups).isEmpty())
            if (!hasExprItems) return []
            Map wExprCfg = [
                operator      : (wExprGrp.operator ?: "all"),
                staysSeconds  : Math.max(exprStaysSec, 0),
                timeoutSeconds: Math.max(exprTimeoutSec, 0),
                conditions    : (wExprGrp.conditions ?: [])
            ]
            if (wExprGrp.groups instanceof List && !((List) wExprGrp.groups).isEmpty()) wExprCfg.groups = wExprGrp.groups
            if (wExprGrp.negate == true) wExprCfg.negate = true
            return [[kind: "wait", type: "waitForConditions", label: "Wait for Expression", config: wExprCfg]]
        case "getWaitEvents":
        case "getWaitCond":
            Map evalMapW = (cSt.eval instanceof Map) ? (Map) cSt.eval : [:]
            if (method == "getWaitCond" && evalMapW[k] instanceof Collection && !((Collection) evalMapW[k]).isEmpty()) {
                int wcTimeoutSec = (brParseInt(cVal["wTimeoutH.${k}"], 0) * 3600) + (brParseInt(cVal["wTimeoutM.${k}"], 0) * 60) + brParseInt(cVal["wTimeoutS.${k}"], 0)
                int wcStaysSec = (brParseInt(cVal["wStaysH.${k}"] ?: cVal["SHours.${k}"], 0) * 3600) + (brParseInt(cVal["wStaysM.${k}"] ?: cVal["SMins.${k}"], 0) * 60) + brParseInt(cVal["wStaysS.${k}"] ?: cVal["SSecs.${k}"], 0)
                Map wcGrp = rm51ExtractEvalGroup(k, meta, cVal, cDevs, cSt, nextId, warnings)
                boolean hasWcItems = (wcGrp.conditions instanceof List && !((List) wcGrp.conditions).isEmpty()) || (wcGrp.groups instanceof List && !((List) wcGrp.groups).isEmpty())
                if (hasWcItems) {
                    Map wcCfg = [
                        operator      : (wcGrp.operator ?: "all"),
                        staysSeconds  : Math.max(wcStaysSec, 0),
                        timeoutSeconds: Math.max(wcTimeoutSec, 0),
                        conditions    : (wcGrp.conditions ?: [])
                    ]
                    if (wcGrp.groups instanceof List && !((List) wcGrp.groups).isEmpty()) wcCfg.groups = wcGrp.groups
                    if (wcGrp.negate == true) wcCfg.negate = true
                    return [[kind: "wait", type: "waitForConditions", label: "Wait for Conditions", config: wcCfg]]
                }
            }
            List waitIdxs = (meta.wait instanceof Collection && !((Collection) meta.wait).isEmpty()) ? new ArrayList((Collection) meta.wait) : [1]
            List<Map> wConds = []
            List<Map> wTimeNodes = []
            int maxStaysSec = 0
            int timeoutSec = (brParseInt(cVal["wTimeoutH.${k}"], 0) * 3600) + (brParseInt(cVal["wTimeoutM.${k}"], 0) * 60) + brParseInt(cVal["wTimeoutS.${k}"], 0)
            waitIdxs.each { def wIdxObj ->
                String wIdx = wIdxObj.toString()
                List<Long> wDevs = cDevs["tDev-${wIdx}"] ?: cDevs["rDev_${wIdx}"] ?: []
                String wCap = (cVal["tCapab-${wIdx}"] ?: cVal["rCapab_${wIdx}"] ?: "").toString().toLowerCase()
                if (wCap.contains("certain time") || wCap.contains("specific time")) {
                    String tmKind = (cVal["time-${wIdx}"] ?: "A specific time").toString()
                    String wVar = (cVal["timeVar-${wIdx}"] ?: cVal["wTimeVar-${wIdx}"] ?: "").toString().trim()
                    if (wVar || tmKind.toLowerCase().contains("variable")) {
                        String effVar = wVar ?: "DateTime"
                        String fbHm = brResolveHubVarTimeHHmm(effVar, "23:00")
                        boolean hvExists = false
                        try { hvExists = (getAllGlobalVars() ?: [:]).containsKey(effVar) } catch (Exception ignored) {}
                        if (hvExists) {
                            wTimeNodes << [kind: "wait", type: "waitUntilTime", label: "Wait Until %${effVar}%", config: [timeType: "variable", reference: "variable", timeVariable: effVar, time: fbHm, offsetMinutes: 0]]
                        } else {
                            warnings << "Not 100% identical: Wait DateTime variable '${effVar}' in '${ruleCtx}' was not found in Hub Variables. Closest match applied: Wait Until ${fbHm}."
                            wTimeNodes << [kind: "wait", type: "waitUntilTime", label: "Wait Until ${fbHm}", config: [timeType: "clock", reference: "clock", time: fbHm, offsetMinutes: 0]]
                        }
                        return
                    }
                    String refType = (tmKind == "Sunrise") ? "sunrise" : ((tmKind == "Sunset") ? "sunset" : "clock")
                    String hhmm = (refType == "clock") ? brNormalizeHHmm(cVal["atTime-${wIdx}"] ?: cVal["startingA-${wIdx}"], "23:00") : "00:00"
                    int offMin = brParseInt(cVal["atSunriseOffset-${wIdx}"] ?: cVal["atSunsetOffset-${wIdx}"], 0)
                    String lbl = (refType == "clock") ? "Wait Until ${hhmm}" : "Wait Until ${formatSolarOrClockPoint(refType, hhmm, offMin)}"
                    wTimeNodes << [kind: "wait", type: "waitUntilTime", label: lbl, config: [timeType: refType, reference: refType, time: hhmm, offsetMinutes: offMin]]
                    return
                }
                if (!wDevs.isEmpty()) {
                    String wSt = (cVal["tstate-${wIdx}"] ?: cVal["state_${wIdx}"] ?: "inactive").toString().toLowerCase()
                    String mm = brParseBool(cVal["AlltDev-${wIdx}"] ?: cVal["AllrDev_${wIdx}"], false) ? "all" : "any"
                    Map<String, String> numWaitMap = ["illuminance": "illuminance", "temperature": "temperature", "humidity": "humidity", "dimmer level": "level", "shade position": "position", "power meter": "power", "energy meter": "energy", "battery": "battery"]
                    String numWType = numWaitMap.find { ck, cv -> wCap.contains(ck) }?.value
                    if (numWType != null) {
                        String nOp = brNormalizeNumericOp(cVal["ReltDev-${wIdx}"] ?: cVal["RelrDev_${wIdx}"], "lte")
                        Double nv = brParseDouble(cVal["tstate-${wIdx}"] ?: cVal["state_${wIdx}"]) ?: 0d
                        wConds << [id: nextId("wc"), type: numWType, config: [deviceIds: wDevs, operator: nOp, value: (nv == Math.floor(nv) ? nv.intValue() : nv), matchMode: mm]]
                    } else {
                        Map<String, String> binWaitMap = ["contact": "contact", "switch": "switch", "presence": "presence", "lock": "lock", "water": "water", "smoke": "smoke", "carbon monoxide": "carbonMonoxide", "valve": "valve", "garage": "door", "door": "door", "shade": "windowShade", "motion": "motion"]
                        String cTp = binWaitMap.find { ck, cv -> wCap.contains(ck) }?.value ?: "motion"
                        wConds << [id: nextId("wc"), type: cTp, config: [deviceIds: wDevs, state: wSt, matchMode: mm]]
                    }
                } else if (wCap == "mode") {
                    Map mCfg = brExtractModesConfig(cVal["modes-${wIdx}"] ?: cVal["tstate-${wIdx}"])
                    if (mCfg != null) wConds << [id: nextId("wc"), type: "systemMode", config: mCfg]
                }
                if (brParseBool(cVal["stays-${wIdx}"], false)) {
                    int stS = (brParseInt(cVal["SHours-${wIdx}"], 0) * 3600) + (brParseInt(cVal["SMins-${wIdx}"], 0) * 60) + brParseInt(cVal["SSecs-${wIdx}"], 0)
                    if (stS > maxStaysSec) maxStaysSec = stS
                }
            }
            if (!wConds.isEmpty()) {
                String wOp = (waitIdxs.size() > 1 && method == "getWaitEvents") ? "any" : "all"
                return [[kind: "wait", type: "waitForConditions", label: "Wait for Conditions", config: [operator: wOp, staysSeconds: maxStaysSec, timeoutSeconds: Math.max(timeoutSec, 0), conditions: wConds]]]
            }
            if (!wTimeNodes.isEmpty()) {
                return [wTimeNodes[0]]
            }
            return []
        case "getCancelRules":
            return [[kind: "action", type: "cancelPendingWaits", label: "Cancel Pending Waits", config: [:]]]
        case "getRunActions":
        case "getPauseRules":
        case "getResumeRules":
            def rRaw = cVal["rules.${k}"]
            Long rId = (rRaw instanceof Collection && !((Collection) rRaw).isEmpty()) ? ((Collection) rRaw)[0].toString().toLong() : (rRaw?.toString()?.isLong() ? rRaw.toString().toLong() : null)
            if (rId == null) return []
            String op = method.contains("Pause") ? "pause" : (method.contains("Resume") ? "resume" : "run")
            return [[kind: "action", type: "runFlow", label: "${op.capitalize()} Rule #${rId}", config: [targetType: "ruleMachine", operation: op, targetFlowId: rId, rmVersion: "5.0"]]]
        default:
            String rawLbl = (meta.label ?: method).toString().replaceAll(/^null/, "").replaceAll(/<[^>]+>/, "").trim()
            warnings << "Not 100% identical: Button Rule action '${rawLbl}' (${method}) in '${ruleCtx}' has no direct device step. Closest match applied: Preserved as a Flow Live Log step so rule order and trace stay intact."
            return [[kind: "action", type: "logMessage", label: "Note: ${rawLbl.take(42)}", config: [level: "info", message: "Imported step note: ${rawLbl}"]]]
    }
}

Map translateBasicButtonControllerToFlow(Long sourceAppId, String cleanName, Map instApp, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels, Map<String, Object> stMap, List childPayloads) {
    List<Map> items = childPayloads ?: [ [installedApp: instApp, appSettings: [], appState: []] ]
    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }
    List<Long> parentDevs = devIdsMap["buttonDev"] ?: []

    items.each { def item ->
        if (!(item instanceof Map)) return
        Map cEx = extractStatusJsonMaps((Map) item)
        Map<String, Object> cv = (Map<String, Object>) cEx.valMap
        Map<String, List<Long>> cd = (Map<String, List<Long>>) cEx.devIdsMap
        devLabels.putAll((Map<Long, String>) cEx.devLabels)
        List<Long> bDevs = cd["buttonDev"] ?: parentDevs
        if (bDevs.isEmpty()) return
        int btnNum = brParseInt(cv.btnNo ?: cv.buttonNumber, 1)
        String bEvt = (cv.btnAct ?: cv.event ?: "pushed").toString().toLowerCase()
        Map actRes = brBuildActionNodes(1, (cv.act_1 ?: cv.action ?: "").toString(), cv, cd, devLabels, warnings)
        if (!actRes.error && actRes.nodes) {
            String tId = nextId("trig")
            nodes << [id: tId, kind: "trigger", type: "button", label: "Button #${btnNum} ${bEvt}", config: [deviceIds: bDevs, event: bEvt, buttonNumber: btnNum]]
            String prev = tId
            ((List<Map>) actRes.nodes).each { Map an ->
                an.id = nextId("act")
                nodes << an
                edges << [from: prev, to: (an.id as String), port: "next"]
                prev = an.id as String
            }
        }
    }
    if (nodes.isEmpty()) return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Basic Button Controller #${sourceAppId} has no configured button actions."]
    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [version: 1, origin: "Import from Button Controller", retriggerMode: "parallel", logging: ["triggers", "actions"], localVariables: [], requiredExpression: [enabled: !((List) rest.conditions).isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: rest.conditions], nodes: nodes, edges: edges],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

Map translateLegacyButtonController3ToFlow(Long sourceAppId, String cleanName, List<Long> bDevs, Map instApp, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels, Map<String, Object> stMap) {
    if (bDevs.isEmpty()) return [success: false]
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Legacy BC 3.x keys: e.g. lights_1_pushed, dimmers_1_pushed, level_1_pushed, toggles_1_pushed, offs_1_pushed
    ["pushed", "held", "doubleTapped", "released"].each { String evt ->
        for (int b = 1; b <= 16; b++) {
            String sfx = "${b}_${evt}"
            List<Map> acts = []
            if (devIdsMap["lights_${sfx}"]) acts << [kind: "action", type: "turnOn", label: "Turn On", config: [deviceIds: devIdsMap["lights_${sfx}"]]]
            if (devIdsMap["offs_${sfx}"]) acts << [kind: "action", type: "turnOff", label: "Turn Off", config: [deviceIds: devIdsMap["offs_${sfx}"]]]
            if (devIdsMap["toggles_${sfx}"]) acts << [kind: "action", type: "toggle", label: "Toggle", config: [deviceIds: devIdsMap["toggles_${sfx}"]]]
            if (devIdsMap["dimmers_${sfx}"]) acts << [kind: "action", type: "setLevel", label: "Set Level", config: [deviceIds: devIdsMap["dimmers_${sfx}"], level: brParseInt(valMap["level_${sfx}"], 100)]]
            if (!acts.isEmpty()) {
                String tId = nextId("trig")
                nodes << [id: tId, kind: "trigger", type: "button", label: "Button #${b} ${evt}", config: [deviceIds: bDevs, event: evt, buttonNumber: b]]
                String prev = tId
                acts.each { Map a ->
                    a.id = nextId("act")
                    nodes << a
                    edges << [from: prev, to: (a.id as String), port: "next"]
                    prev = a.id as String
                }
            }
        }
    }
    if (nodes.isEmpty()) return [success: false]
    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [version: 1, origin: "Import from Button Controller", retriggerMode: "parallel", logging: ["triggers", "actions"], localVariables: [], requiredExpression: [enabled: !((List) rest.conditions).isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: rest.conditions], nodes: nodes, edges: edges],
        deviceLabels: devLabels,
        warnings    : []
    ]
}

Map translateDimmerButtonControllerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!typeLow.contains("dimmer button controller")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Dimmer Button Controller child rule."]
    }
    String rawLabel = (valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Dimmer Button Controller #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Dimmer Button Controller #${sourceAppId}"
    return translateDimmerButtonControllerToFlow(sourceAppId, cleanName, instApp, valMap, devIdsMap, devLabels, stMap)
}

Map translateDimmerButtonControllerToFlow(Long sourceAppId, String cleanName, Map instApp, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap, Map<Long, String> devLabels, Map<String, Object> stMap) {
    List<Long> bDevs = devIdsMap["buttonDevices"] ?: []
    List<Long> rawDimmers = devIdsMap["dimmers"] ?: []
    List<Long> groupDevs = brParseBool(valMap.boolGroup, false) ? (devIdsMap["group"] ?: []) : []
    List<Long> dimmers = (new LinkedHashSet<Long>(groupDevs + rawDimmers)) as List<Long>
    List<Long> offDevs = devIdsMap["offDevices"] ?: []
    if (bDevs.isEmpty() || (dimmers.isEmpty() && offDevs.isEmpty())) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Dimmer Button Controller #${sourceAppId} is missing button or dimmer devices."]
    }

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    List<Map> localVars = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    int dimStep = Math.max(brParseInt(valMap.dimStep, 20), 1)
    Double transMs = brParseDouble(valMap.transitionTime)
    Double transSec = (transMs != null && transMs > 0d) ? Math.round((transMs / 1000d) * 100d) / 100d : null
    int maxPress = Math.min(Math.max(brParseInt(valMap.maxPressNum, 5), 1), 9)

    Boolean sendTwice = brParseBool(valMap.boolDblCmd, false)
    int meterDelayMs = Math.min(Math.max(brParseInt(valMap.meterDelay, 0), 0), 2000)

    Boolean usesOffLastScene = false
    for (int sb = 1; sb <= 12; sb++) {
        ["pushed", "held", "doubleTapped", "released"].each { String sEvt ->
            if ((valMap["btn${sb}.${sEvt}.Action"] ?: "").toString().trim() == "offLastScene") usesOffLastScene = true
        }
    }
    Map<String, Integer> sceneGroupIndexByKey = new LinkedHashMap<String, Integer>()
    Map<Integer, List<Long>> sceneDevicesByIndex = new LinkedHashMap<Integer, List<Long>>()
    if (usesOffLastScene) {
        localVars << [name: "lastSceneIdx", type: "number", initialValue: 0]
    }
    Closure<Map> applyDbcOpts = { Map cfg ->
        if (meterDelayMs > 0 && cfg.meteringMs == null) cfg.meteringMs = meterDelayMs
        if (sendTwice) cfg.sendTwice = true
        return cfg
    }

    Closure<List<Map>> buildPressActions = { int btnNum, String evt, int pNum ->
        String pfx = "btn${btnNum}.${evt}.Press${pNum}"
        String subAct = (valMap["${pfx}.SubAction"] ?: "toSettings").toString().trim()
        Boolean setForAll = brParseBool(valMap["${pfx}.SetForAll"], false)
        Boolean toggleFirst = (pNum == 1 && brParseBool(valMap["${pfx}.Toggle"], false))
        Boolean useVarLvl = brParseBool(valMap["${pfx}.UseVarLevel"], false)
        List<Map> pActs = []

        // SubAction brighten / dim on multi-press
        if (subAct == "brighten" || subAct == "dim") {
            if (!dimmers.isEmpty()) {
                int dlt = (subAct == "dim") ? -dimStep : dimStep
                pActs << [kind: "action", type: "adjustLevel", label: "Adjust Level ${dlt >= 0 ? '+' + dlt : dlt}%", config: applyDbcOpts([deviceIds: dimmers, delta: dlt])]
            }
            return pActs
        }
        // Scene / CoCoHue Scene activation on press
        List<Long> scDevs = ((devIdsMap["${pfx}.Scene"] ?: []) + (devIdsMap["${pfx}.HueScene"] ?: [])).unique()
        if (!scDevs.isEmpty()) {
            pActs << [kind: "action", type: (toggleFirst ? "toggle" : "turnOn"), label: "${toggleFirst ? 'Toggle' : 'Activate'} Scene: ${brSummarizeDevs(scDevs, devLabels)}", config: applyDbcOpts([deviceIds: scDevs])]
            if (usesOffLastScene) {
                String scKey = scDevs.sort().join(",")
                Integer scIdx = sceneGroupIndexByKey[scKey]
                if (scIdx == null) {
                    scIdx = sceneGroupIndexByKey.size() + 1
                    sceneGroupIndexByKey[scKey] = scIdx
                    sceneDevicesByIndex[scIdx] = scDevs
                }
                pActs << [kind: "action", type: "setVariable", label: "Record Last Scene #${scIdx}", config: [scope: "local", varName: "lastSceneIdx", operation: "set", value: scIdx.toString()]]
            }
            return pActs
        }

        if (setForAll && !dimmers.isEmpty()) {
            String allVar = useVarLvl ? (valMap["${pfx}.SetForAll.L.Var"] ?: "").toString().trim() : ""
            Integer allL = (valMap["${pfx}.SetForAll.L"] != null && valMap["${pfx}.SetForAll.L"].toString().trim() != "") ? brParseInt(valMap["${pfx}.SetForAll.L"], 100) : null
            Integer allCt = (valMap["${pfx}.SetForAll.CT"] != null && valMap["${pfx}.SetForAll.CT"].toString().trim() != "") ? brParseInt(valMap["${pfx}.SetForAll.CT"], 2700) : null
            Integer allH = (valMap["${pfx}.SetForAll.H"] != null && valMap["${pfx}.SetForAll.H"].toString().trim() != "") ? brParseInt(valMap["${pfx}.SetForAll.H"], 11) : null
            Integer allS = (valMap["${pfx}.SetForAll.S"] != null && valMap["${pfx}.SetForAll.S"].toString().trim() != "") ? brParseInt(valMap["${pfx}.SetForAll.S"], 100) : null
            if (toggleFirst) {
                Map tCfg = applyDbcOpts([deviceIds: dimmers])
                if (allCt != null) tCfg.colorTemperature = allCt
                if (allL != null) tCfg.level = allL
                pActs << [kind: "action", type: "toggle", label: "Toggle Dimmers", config: tCfg]
            } else if (allH != null && allS != null) {
                Map colCfg = applyDbcOpts([deviceIds: dimmers, mode: "custom", hue: allH, saturation: allS, level: (allL != null ? allL : 100)])
                pActs << [kind: "action", type: "setColor", label: "Set Color (${allL ?: 100}%)", config: colCfg]
            } else if (allCt != null) {
                Map cCfg = applyDbcOpts([deviceIds: dimmers, colorTemperature: allCt])
                if (allL != null) cCfg.level = allL
                if (allVar) cCfg.levelVar = "global:${allVar}"
                if (transSec != null) cCfg.duration = transSec
                pActs << [kind: "action", type: "setColorTemperature", label: "Set CT ${allCt}K", config: cCfg]
            } else if (allL != null || allVar) {
                Map lCfg = applyDbcOpts([deviceIds: dimmers, level: (allL != null ? allL : 100)])
                if (allVar) lCfg.levelVar = "global:${allVar}"
                if (transSec != null) lCfg.duration = transSec
                pActs << [kind: "action", type: "setLevel", label: (allVar ? "Dim Global:${allVar}" : "Dim ${allL}%"), config: lCfg]
            }
        } else {
            // Per-device L / L.Var / CT / H / S settings
            rawDimmers.each { Long dId ->
                String ds = dId.toString()
                String dVar = useVarLvl ? (valMap["${pfx}.L.Var.${ds}"] ?: "").toString().trim() : ""
                def rawL = valMap["${pfx}.L.${ds}"]
                def rawCt = valMap["${pfx}.CT.${ds}"]
                def rawH = valMap["${pfx}.H.${ds}"]
                def rawS = valMap["${pfx}.S.${ds}"]
                Integer dL = (rawL != null && rawL.toString().trim() != "") ? brParseInt(rawL, 100) : null
                Integer dCt = (rawCt != null && rawCt.toString().trim() != "") ? brParseInt(rawCt, 2700) : null
                Integer dH = (rawH != null && rawH.toString().trim() != "") ? brParseInt(rawH, 11) : null
                Integer dS = (rawS != null && rawS.toString().trim() != "") ? brParseInt(rawS, 100) : null
                if (dH != null && dS != null) {
                    pActs << [kind: "action", type: "setColor", label: "Color: ${devLabels[dId] ?: dId}", config: applyDbcOpts([deviceIds: [dId], mode: "custom", hue: dH, saturation: dS, level: (dL != null ? dL : 100)])]
                } else if (dCt != null) {
                    Map cCfg = applyDbcOpts([deviceIds: [dId], colorTemperature: dCt])
                    if (dL != null) cCfg.level = dL
                    if (dVar) cCfg.levelVar = "global:${dVar}"
                    if (transSec != null) cCfg.duration = transSec
                    pActs << [kind: "action", type: "setColorTemperature", label: "CT ${dCt}K: ${devLabels[dId] ?: dId}", config: cCfg]
                } else if (dL != null || dVar) {
                    Map lCfg = applyDbcOpts([deviceIds: [dId], level: (dL != null ? dL : 100)])
                    if (dVar) lCfg.levelVar = "global:${dVar}"
                    if (transSec != null) lCfg.duration = transSec
                    pActs << [kind: "action", type: "setLevel", label: "${dVar ? 'Dim Global:' + dVar : 'Dim ' + dL + '%'}: ${devLabels[dId] ?: dId}", config: lCfg]
                }
            }
            if (pActs.isEmpty() && pNum == 1 && !dimmers.isEmpty()) {
                pActs << [kind: "action", type: (toggleFirst ? "toggle" : "turnOn"), label: "${toggleFirst ? 'Toggle' : 'Turn On'}: ${brSummarizeDevs(dimmers, devLabels)}", config: applyDbcOpts([deviceIds: dimmers])]
            }
        }
        return pActs
    }

    // First pass when offLastScene is used: ensure all configured scene activator sets are indexed before wiring offLastScene branches
    if (usesOffLastScene) {
        for (int b0 = 1; b0 <= 12; b0++) {
            ["pushed", "held", "doubleTapped", "released"].each { String e0 ->
                for (int p0 = 1; p0 <= maxPress; p0++) {
                    List<Long> sc0 = ((devIdsMap["btn${b0}.${e0}.Press${p0}.Scene"] ?: []) + (devIdsMap["btn${b0}.${e0}.Press${p0}.HueScene"] ?: [])).unique()
                    if (!sc0.isEmpty()) {
                        String k0 = sc0.sort().join(",")
                        if (!sceneGroupIndexByKey.containsKey(k0)) {
                            int idx0 = sceneGroupIndexByKey.size() + 1
                            sceneGroupIndexByKey[k0] = idx0
                            sceneDevicesByIndex[idx0] = sc0
                        }
                    }
                }
            }
        }
    }

    for (int b = 1; b <= 12; b++) {
        ["pushed", "held", "doubleTapped", "released"].each { String evt ->
            String rawAct = (valMap["btn${b}.${evt}.Action"] ?: "").toString().trim()
            if (!rawAct) return

            List<Map> chain = []
            if (rawAct == "off") {
                List<Long> allOff = (new LinkedHashSet<Long>(dimmers + offDevs)) as List<Long>
                if (!allOff.isEmpty()) chain << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(allOff, devLabels)}", config: applyDbcOpts([deviceIds: allOff])]
            } else if (rawAct == "offLastScene") {
                List<Long> fallbackOff = (new LinkedHashSet<Long>(dimmers + offDevs)) as List<Long>
                if (!sceneDevicesByIndex.isEmpty()) {
                    String trigId = nextId("trig")
                    String decId = nextId("dec")
                    nodes << [id: trigId, kind: "trigger", type: "button", label: "Button #${b} ${evt}", config: [deviceIds: bDevs, event: evt, buttonNumber: b]]
                    List<Map> scBranches = []
                    int bi = 0
                    sceneDevicesByIndex.each { Integer scIdx, List<Long> scDevs ->
                        String pNm = "b${bi++}"
                        scBranches << [port: pNm, label: "Last Scene #${scIdx}", operator: "all", conditions: [[id: nextId("c"), type: "variable", config: [scope: "local", varName: "lastSceneIdx", operator: "eq", compareSource: "constant", value: scIdx.toString()]]]]
                        List<Long> targetOff = (new LinkedHashSet<Long>(scDevs + offDevs)) as List<Long>
                        String oId = nextId("act")
                        nodes << [id: oId, kind: "action", type: "turnOff", label: "Turn Off Last Scene: ${brSummarizeDevs(targetOff, devLabels)}", config: applyDbcOpts([deviceIds: targetOff])]
                        edges << [from: decId, to: oId, port: pNm]
                    }
                    nodes << [id: decId, kind: "decision", type: "ifElse", label: "Last Used Scene", config: [hasElse: !fallbackOff.isEmpty(), branches: scBranches]]
                    edges << [from: trigId, to: decId, port: "next"]
                    if (!fallbackOff.isEmpty()) {
                        String fbOffId = nextId("act")
                        nodes << [id: fbOffId, kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(fallbackOff, devLabels)}", config: applyDbcOpts([deviceIds: fallbackOff])]
                        edges << [from: decId, to: fbOffId, port: "else"]
                    }
                    return
                } else if (!fallbackOff.isEmpty()) {
                    chain << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(fallbackOff, devLabels)}", config: applyDbcOpts([deviceIds: fallbackOff])]
                }
            } else if (rawAct == "offScene") {
                List<Long> offSc = devIdsMap["btn${b}.${evt}.Press1.OffScene"] ?: []
                if (!offSc.isEmpty()) chain << [kind: "action", type: "turnOff", label: "Turn Off Scene: ${brSummarizeDevs(offSc, devLabels)}", config: applyDbcOpts([deviceIds: offSc])]
                if (!offDevs.isEmpty()) chain << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(offDevs, devLabels)}", config: applyDbcOpts([deviceIds: offDevs])]
            } else if (rawAct == "toggle") {
                if (!dimmers.isEmpty()) chain << [kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(dimmers, devLabels)}", config: applyDbcOpts([deviceIds: dimmers])]
            } else if (rawAct == "bri" || rawAct == "dim") {
                if (!dimmers.isEmpty()) {
                    Boolean useSlc = brParseBool(valMap["btn${b}.${evt}.UseStartLevelChange"], false)
                    if (useSlc) {
                        String dir = (rawAct == "dim") ? "down" : "up"
                        chain << [kind: "action", type: "startLevelChange", label: "Start Level Change (${dir})", config: applyDbcOpts([deviceIds: dimmers, direction: dir])]
                    } else {
                        int delta = (rawAct == "dim") ? -dimStep : dimStep
                        chain << [kind: "action", type: "adjustLevel", label: "Adjust Level ${delta >= 0 ? '+' + delta : delta}%", config: applyDbcOpts([deviceIds: dimmers, delta: delta])]
                    }
                }
            } else if (rawAct == "stopLevelChange") {
                if (!dimmers.isEmpty()) chain << [kind: "action", type: "stopLevelChange", label: "Stop Level Change", config: applyDbcOpts([deviceIds: dimmers])]
            } else if (rawAct in ["on", "scene", "hueScene"]) {
                Map<Integer, List<Map>> multiPressMap = new LinkedHashMap<Integer, List<Map>>()
                for (int p = 1; p <= maxPress; p++) {
                    List<Map> pActs = buildPressActions(b, evt, p)
                    if (!pActs.isEmpty()) multiPressMap[p] = pActs
                }
                if (multiPressMap.size() <= 1) {
                    List<Map> p1 = multiPressMap[1] ?: (!dimmers.isEmpty() ? [[kind: "action", type: "turnOn", label: "Turn On", config: [deviceIds: dimmers]]] : [])
                    chain.addAll(p1)
                } else {
                    // Multi-press cycle counter via Flow Local Variable
                    String varNm = "pressBtn${b}_${evt}"
                    localVars << [name: varNm, type: "number", initialValue: 0]
                    String trigId = nextId("trig")
                    String incId = nextId("act")
                    String decId = nextId("dec")
                    nodes << [id: trigId, kind: "trigger", type: "button", label: "Button #${b} ${evt}", config: [deviceIds: bDevs, event: evt, buttonNumber: b]]
                    nodes << [id: incId, kind: "action", type: "setVariable", label: "Increment ${varNm}", config: [scope: "local", varName: varNm, operation: "add", value: "1"]]
                    edges << [from: trigId, to: incId, port: "next"]
                    List<Map> branches = []
                    List<Integer> pKeys = new ArrayList<Integer>(multiPressMap.keySet())
                    pKeys.eachWithIndex { Integer pNum, int idx ->
                        String portNm = "b${idx}"
                        branches << [port: portNm, label: "Press #${pNum}", operator: "all", conditions: [[id: nextId("c"), type: "variable", config: [scope: "local", varName: varNm, operator: (idx == pKeys.size() - 1 ? "gte" : "eq"), compareSource: "constant", value: pNum.toString()]]]]
                        String prevP = decId
                        String prevPortP = portNm
                        multiPressMap[pNum].each { Map pa ->
                            pa.id = nextId("act")
                            nodes << pa
                            edges << [from: prevP, to: (pa.id as String), port: prevPortP]
                            prevP = pa.id as String
                            prevPortP = "next"
                        }
                        if (idx == pKeys.size() - 1) {
                            String rstId = nextId("act")
                            nodes << [id: rstId, kind: "action", type: "setVariable", label: "Reset ${varNm}", config: [scope: "local", varName: varNm, operation: "set", value: "0"]]
                            edges << [from: prevP, to: rstId, port: prevPortP]
                        }
                    }
                    nodes << [id: decId, kind: "decision", type: "ifElse", label: "Multi-Press Selector", config: [hasElse: false, branches: branches]]
                    edges << [from: incId, to: decId, port: "next"]
                    return
                }
            }

            if (!chain.isEmpty()) {
                String tId = nextId("trig")
                nodes << [id: tId, kind: "trigger", type: "button", label: "Button #${b} ${evt}", config: [deviceIds: bDevs, event: evt, buttonNumber: b]]
                String prev = tId
                chain.each { Map cAct ->
                    cAct.id = nextId("act")
                    nodes << cAct
                    edges << [from: prev, to: (cAct.id as String), port: "next"]
                    prev = cAct.id as String
                }
            }
        }
    }

    if (nodes.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Dimmer Button Controller #${sourceAppId} has no button actions configured."]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Dimmer Button Controller",
            retriggerMode     : "parallel",
            logging           : ["triggers", "actions"],
            localVariables    : localVars,
            requiredExpression: [enabled: !((List) rest.conditions).isEmpty(), operator: "all", cancelPendingOnFalse: false, conditions: rest.conditions],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}
''' + "\n" + '''
// ============================================================================
// 2. MOTION AND MODE LIGHTING IMPORTER (Motion Lighting & Mode Lighting)
// ============================================================================

Map translateMotionModeLightingStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    Boolean isModeLighting = (typeLow == "mode lighting")
    Boolean isMotionLighting = (typeLow == "motion lighting" || typeLow.contains("motion and mode"))
    if (!isModeLighting && !isMotionLighting) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Motion or Mode Lighting app."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.label ?: "${appTypeName} #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "${appTypeName} #${sourceAppId}"

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Mode catalog
    Map<String, Long> modeIdByNameLow = new LinkedHashMap<String, Long>()
    Map<Long, String> modeNameById = new LinkedHashMap<Long, String>()
    try {
        buildModesCatalog().each { Map m ->
            Long mId = m.id as Long
            String mNm = (m.name ?: "").toString().trim()
            if (mId != null && mNm) {
                modeIdByNameLow[mNm.toLowerCase()] = mId
                modeNameById[mId] = mNm
            }
        }
    } catch (Exception ignored) {}

    Closure<List<String>> parseStringListSetting = { def raw ->
        List<String> out = []
        if (raw instanceof Collection) {
            ((Collection) raw).each { if (it != null && it.toString().trim()) out << it.toString().trim() }
        } else if (raw != null) {
            String s = raw.toString().trim()
            if (s.startsWith("[") && s.endsWith("]")) s = s.substring(1, s.length() - 1)
            if (s) s.split(",").each { String p ->
                String cp = p.trim().replaceAll(/^"|"$/, "").replaceAll(/^'|'$/, "")
                if (cp) out << cp
            }
        }
        return out
    }

    List<Long> dimDevs = devIdsMap["dimM"] ?: []
    List<Long> ctDevs = devIdsMap["ctM"] ?: []
    List<Long> colorDevs = devIdsMap["colorM"] ?: []
    List<Long> swDevs = devIdsMap["switchM"] ?: []
    List<Long> swOffPerModeDevs = devIdsMap["switchO"] ?: []
    List<Long> pushDevs = devIdsMap["pushM"] ?: []
    List<Long> extraOffSwitches = devIdsMap["switchesOff"] ?: []
    List<Long> buttonOnOff = devIdsMap["buttonOff"] ?: []

    Set<Long> allControlledLightIds = new LinkedHashSet<Long>()
    allControlledLightIds.addAll(dimDevs)
    allControlledLightIds.addAll(ctDevs)
    allControlledLightIds.addAll(colorDevs)
    allControlledLightIds.addAll(swDevs)
    List<Long> allLightDevs = new ArrayList<Long>(allControlledLightIds)

    if (allLightDevs.isEmpty() && pushDevs.isEmpty() && swOffPerModeDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "${appTypeName} #${sourceAppId} has no target lights or buttons selected."]
    }

    Double fadeRate = brParseDouble(valMap.fadeRate)
    Boolean useModes = isModeLighting || brParseBool(valMap.useModes, false) || !parseStringListSetting(valMap.dimmerModes).isEmpty()
    Boolean manualOverrideEnabled = brParseBool(valMap.overrideEnable, false) && !dimDevs.isEmpty()
    List<Map> mlLocalVars = []
    if (manualOverrideEnabled) {
        mlLocalVars << [name: "manualOverride", type: "boolean", initialValue: false]
    }

    // Helper: Build On-Action chain for a specific modeName (or null when non-mode)
    Closure<List<Map>> buildLightOnActions = { String modeName ->
        List<Map> acts = []
        String mSfx = modeName ?: ""
        if (!dimDevs.isEmpty()) {
            def rawLvl = modeName ? (valMap["level${mSfx}"] ?: valMap["dimLevel${mSfx}"]) : (valMap.level ?: valMap.dimLevel ?: 100)
            if (rawLvl != null && rawLvl.toString().trim() != "") {
                int lvl = Math.min(Math.max(brParseInt(rawLvl, 100), 0), 100)
                Map dCfg = [deviceIds: dimDevs, level: lvl]
                if (fadeRate != null && fadeRate > 0d) dCfg.duration = fadeRate
                acts << [kind: "action", type: "setLevel", label: "Dim ${lvl}%${modeName ? ' (' + modeName + ')' : ''}", config: dCfg]
            } else if (!modeName) {
                acts << [kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(dimDevs, devLabels)}", config: [deviceIds: dimDevs]]
            }
        }
        if (!ctDevs.isEmpty()) {
            def rawCt = modeName ? (valMap["ct${mSfx}"] ?: valMap["colorTemp${mSfx}"]) : (valMap.ct ?: valMap.colorTemp ?: 2700)
            def rawCtL = modeName ? valMap["ctL${mSfx}"] : valMap.ctL
            if (rawCt != null && rawCt.toString().trim() != "") {
                Map cCfg = [deviceIds: ctDevs, colorTemperature: brParseInt(rawCt, 2700)]
                if (rawCtL != null && rawCtL.toString().trim() != "") cCfg.level = brParseInt(rawCtL, 100)
                if (fadeRate != null && fadeRate > 0d) cCfg.duration = fadeRate
                acts << [kind: "action", type: "setColorTemperature", label: "CT ${cCfg.colorTemperature}K", config: cCfg]
            }
        }
        if (!colorDevs.isEmpty()) {
            String cName = (modeName ? valMap["color${mSfx}"] : valMap.color)?.toString() ?: ""
            if (cName) {
                Map cRes = brResolveHubitatColor(cName, "")
                int cL = brParseInt(modeName ? valMap["colorLevel${mSfx}"] : valMap.colorLevel, (cRes.level ?: 100) as int)
                acts << [kind: "action", type: "setColor", label: "Color ${cName}", config: [deviceIds: colorDevs, mode: "custom", hue: (cRes.hue ?: 11), saturation: (cRes.saturation ?: 100), level: cL]]
            }
        }
        if (!swDevs.isEmpty()) {
            acts << [kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(swDevs, devLabels)}", config: [deviceIds: swDevs]]
        }
        if (!swOffPerModeDevs.isEmpty()) {
            acts << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(swOffPerModeDevs, devLabels)}", config: [deviceIds: swOffPerModeDevs]]
        }
        if (!pushDevs.isEmpty()) {
            int pBtn = brParseInt(modeName ? valMap["pushBtn${mSfx}"] : valMap.pushBtn, 1)
            acts << [kind: "action", type: "pushButton", label: "Push Button #${pBtn}", config: [deviceIds: pushDevs, action: "push", buttonNumber: pBtn]]
        }
        return acts
    }

    // Build On Subgraph (returns [entryId: String, tailPorts: List<Map>])
    Closure<Map> appendTurnOnSubgraph = {
        List<Map> onGuards = []
        if (manualOverrideEnabled) {
            onGuards << [id: nextId("c"), type: "variable", config: [scope: "local", varName: "manualOverride", operator: "eq", compareSource: "constant", value: "false"]]
        }
        List<Long> luxDevs = devIdsMap["luxDev"] ?: []
        Double luxLev = brParseDouble(valMap.luxLev)
        if (!luxDevs.isEmpty() && luxLev != null) {
            onGuards << [id: nextId("c"), type: "illuminance", config: [deviceIds: luxDevs, operator: "lte", value: (luxLev == Math.floor(luxLev) ? luxLev.intValue() : luxLev), matchMode: "any"]]
        }
        List<Long> swDisOn = devIdsMap["switchDisableOn"] ?: []
        if (!swDisOn.isEmpty()) {
            onGuards << [id: nextId("c"), type: "switch", config: [deviceIds: swDisOn, state: "off", matchMode: "all"]]
        }
        List<Long> ctDisOn = devIdsMap["contactDisableOn"] ?: []
        if (!ctDisOn.isEmpty()) {
            onGuards << [id: nextId("c"), type: "contact", config: [deviceIds: ctDisOn, state: "closed", matchMode: "all"]]
        }
        List<String> varDisOn = parseStringListSetting(valMap.variableDisableOn)
        varDisOn.each { String vn ->
            onGuards << [id: nextId("c"), type: "variable", config: [scope: "global", varName: vn, operator: "eq", compareSource: "constant", value: "false"]]
        }

        String guardDecId = null
        if (!onGuards.isEmpty()) {
            guardDecId = nextId("dec")
            nodes << [id: guardDecId, kind: "decision", type: "ifElse", label: "On Conditions", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: onGuards]]]]
        }

        String innerEntryId = null
        List<Map> outTails = []

        if (useModes) {
            Set<String> modeNames = new LinkedHashSet<String>()
            modeNames.addAll(parseStringListSetting(valMap.dimmerModes))
            modeNames.addAll(parseStringListSetting(valMap.ctModes))
            modeNames.addAll(parseStringListSetting(valMap.colorModes))
            modeNames.addAll(parseStringListSetting(valMap.switchModes))
            if (modeNames.isEmpty()) {
                valMap.keySet().each { String k ->
                    def m = (k =~ /^level([A-Za-z0-9_ -]+)$/)
                    if (m.matches() && valMap[k]?.toString()?.trim()) modeNames.add(m.group(1))
                }
            }
            List<Map> validModeBranches = []
            modeNames.each { String mNm ->
                Long mId = modeIdByNameLow[mNm.toLowerCase()]
                List<Map> mActs = buildLightOnActions(mNm)
                if (!mActs.isEmpty()) {
                    validModeBranches << [modeName: mNm, modeId: mId, acts: mActs]
                }
            }
            if (validModeBranches.size() == 1) {
                Map only = validModeBranches[0]
                Map mCond = (only.modeId != null) ? [modeIds: [only.modeId]] : [modes: [only.modeName]]
                String mDecId = nextId("dec")
                nodes << [id: mDecId, kind: "decision", type: "ifElse", label: "Mode: ${only.modeName}", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: mCond]]]]]]
                innerEntryId = mDecId
                String prev = mDecId
                String prevP = "b0"
                ((List<Map>) only.acts).each { Map a ->
                    a.id = nextId("act")
                    nodes << a
                    edges << [from: prev, to: (a.id as String), port: prevP]
                    prev = a.id as String
                    prevP = "next"
                }
                outTails << [id: prev, port: prevP]
            } else if (validModeBranches.size() > 1) {
                String mDecId = nextId("dec")
                List<Map> branches = []
                validModeBranches.eachWithIndex { Map mb, int idx ->
                    String pNm = "b${idx}"
                    Map mCond = (mb.modeId != null) ? [modeIds: [mb.modeId]] : [modes: [mb.modeName]]
                    branches << [port: pNm, label: mb.modeName, operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: mCond]]]
                    String prev = mDecId
                    String prevP = pNm
                    ((List<Map>) mb.acts).each { Map a ->
                        a.id = nextId("act")
                        nodes << a
                        edges << [from: prev, to: (a.id as String), port: prevP]
                        prev = a.id as String
                        prevP = "next"
                    }
                    outTails << [id: prev, port: prevP]
                }
                nodes << [id: mDecId, kind: "decision", type: "ifElse", label: "Mode Lighting Levels", config: [hasElse: false, branches: branches]]
                innerEntryId = mDecId
            }
        }

        if (innerEntryId == null) {
            List<Map> plainActs = buildLightOnActions(null)
            String prev = null
            plainActs.each { Map a ->
                a.id = nextId("act")
                nodes << a
                if (innerEntryId == null) innerEntryId = a.id as String
                if (prev != null) edges << [from: prev, to: (a.id as String), port: "next"]
                prev = a.id as String
            }
            if (prev != null) outTails << [id: prev, port: "next"]
        }

        if (guardDecId != null && innerEntryId != null) {
            edges << [from: guardDecId, to: innerEntryId, port: "b0"]
            return [entryId: guardDecId, tailPorts: outTails]
        }
        return [entryId: innerEntryId, tailPorts: outTails]
    }

    // Helper: Build Turn-Off Action chain
    Closure<String> appendTurnOffActionsChain = {
        List<Long> offTargets = new ArrayList<Long>(new LinkedHashSet<Long>(allLightDevs + extraOffSwitches))
        List<Map> offActs = []
        if (!offTargets.isEmpty()) {
            offActs << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(offTargets, devLabels)}", config: [deviceIds: offTargets]]
        }
        if (!buttonOnOff.isEmpty()) {
            offActs << [kind: "action", type: "pushButton", label: "Push Off Button", config: [deviceIds: buttonOnOff, action: "push", buttonNumber: 1]]
        }
        String firstId = null
        String prev = null
        offActs.each { Map oa ->
            oa.id = nextId("act")
            nodes << oa
            if (firstId == null) firstId = oa.id as String
            if (prev != null) edges << [from: prev, to: (oa.id as String), port: "next"]
            prev = oa.id as String
        }
        return firstId
    }

    // Activation Triggers
    List<String> activationTrigIds = []
    List<Long> motionDevs = devIdsMap["activeMotions"] ?: []
    List<Long> keepOnMotions = devIdsMap["inactiveMotions"] ?: []
    List<Long> allInactivityMotions = new ArrayList<Long>(new LinkedHashSet<Long>(motionDevs + keepOnMotions))

    if (!motionDevs.isEmpty() && !brParseBool(valMap.dontTurnOn, false)) {
        String mtId = nextId("trig")
        nodes << [id: mtId, kind: "trigger", type: "motion", label: "Motion Active: ${brSummarizeDevs(motionDevs, devLabels)}", config: [deviceIds: motionDevs, event: "active", staysSeconds: 0]]
        activationTrigIds << mtId
    }
    List<Long> swAct = (devIdsMap["switchesActivate"] ?: []) + (devIdsMap["switchesTurnOn"] ?: [])
    if (!swAct.isEmpty()) {
        List<Long> uniqSw = new ArrayList<Long>(new LinkedHashSet<Long>(swAct))
        String stId = nextId("trig")
        nodes << [id: stId, kind: "trigger", type: "switch", label: "Switch On: ${brSummarizeDevs(uniqSw, devLabels)}", config: [deviceIds: uniqSw, event: "on", staysSeconds: 0]]
        activationTrigIds << stId
    }
    List<Long> ctAct = devIdsMap["contactsActivate"] ?: []
    if (!ctAct.isEmpty()) {
        String ctId = nextId("trig")
        nodes << [id: ctId, kind: "trigger", type: "contact", label: "Contact Open: ${brSummarizeDevs(ctAct, devLabels)}", config: [deviceIds: ctAct, event: "open", staysSeconds: 0]]
        activationTrigIds << ctId
    }
    List<Long> btnAct = devIdsMap["buttonsActivate"] ?: []
    if (!btnAct.isEmpty()) {
        String btId = nextId("trig")
        nodes << [id: btId, kind: "trigger", type: "button", label: "Button Pushed: ${brSummarizeDevs(btnAct, devLabels)}", config: [deviceIds: btnAct, event: "pushed", buttonNumber: brParseInt(valMap.buttonNumActivate, 1)]]
        activationTrigIds << btId
    }

    // Mode Lighting fallback when user created Mode Lighting with per-mode levels before picking an activation switch/button
    if (isModeLighting && activationTrigIds.isEmpty() && !allLightDevs.isEmpty()) {
        warnings << "Not 100% identical: Mode Lighting had no activation switch or button selected yet. Closest match applied: Added a trigger when target light(s) turn On so per-mode dimmer levels apply automatically."
        String fbTrigId = nextId("trig")
        nodes << [id: fbTrigId, kind: "trigger", type: "switch", label: "Light Turned On", config: [deviceIds: allLightDevs, event: "on", staysSeconds: 0]]
        activationTrigIds << fbTrigId
    }

    if (!activationTrigIds.isEmpty()) {
        Map onSub = appendTurnOnSubgraph()
        if (onSub.entryId != null) {
            activationTrigIds.each { String tid -> edges << [from: tid, to: (onSub.entryId as String), port: "next"] }

            // Motion Lighting automatic inactivity wait + Turn Off
            if (isMotionLighting && !brParseBool(valMap.dontTurnOff, false) && !allInactivityMotions.isEmpty()) {
                String afterOnId
                List<Map> tPorts = (List<Map>) onSub.tailPorts
                if (tPorts.size() > 1) {
                    String mrgId = nextId("mrg")
                    nodes << [id: mrgId, kind: "merge", type: "merge", label: "After Lights On", config: [:]]
                    tPorts.each { Map tp -> edges << [from: (tp.id as String), to: mrgId, port: (tp.port as String)] }
                    afterOnId = mrgId
                } else if (tPorts.size() == 1) {
                    afterOnId = tPorts[0].id as String
                } else {
                    afterOnId = null
                }

                if (afterOnId != null) {
                    // Check off disable guards (offModes, switchDisableOff, contactDisableOff)
                    List<Map> offGuards = []
                    Set<String> noOffModeNames = parseStringListSetting(valMap.offModes).collect { it.toLowerCase() } as Set
                    if (!noOffModeNames.isEmpty() && !modeNameById.isEmpty()) {
                        List<Long> allowOffModeIds = modeNameById.findAll { k, v -> !noOffModeNames.contains(v.toLowerCase()) }.keySet().sort()
                        if (!allowOffModeIds.isEmpty()) {
                            offGuards << [id: nextId("c"), type: "systemMode", config: [modeIds: allowOffModeIds]]
                        }
                    }
                    if (devIdsMap["switchDisableOff"]) {
                        offGuards << [id: nextId("c"), type: "switch", config: [deviceIds: devIdsMap["switchDisableOff"], state: "off", matchMode: "all"]]
                    }
                    if (devIdsMap["contactDisableOff"]) {
                        offGuards << [id: nextId("c"), type: "contact", config: [deviceIds: devIdsMap["contactDisableOff"], state: "closed", matchMode: "all"]]
                    }

                    String waitAnchorId = afterOnId
                    String waitAnchorPort = "next"
                    if (!offGuards.isEmpty()) {
                        String ogDecId = nextId("dec")
                        nodes << [id: ogDecId, kind: "decision", type: "ifElse", label: "Allow Auto-Off", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: offGuards]]]]
                        edges << [from: waitAnchorId, to: ogDecId, port: "next"]
                        waitAnchorId = ogDecId
                        waitAnchorPort = "b0"
                    }

                    Map motionInactiveCond = [id: nextId("wc"), type: "motion", config: [deviceIds: allInactivityMotions, state: "inactive", matchMode: "all"]]
                    int defaultOffSec = Math.max(brParseInt(valMap.offDelay, 0) * 60 + brParseInt(valMap.offDelaySecs, 0), 0)
                    Boolean useModeDelay = brParseBool(valMap.useModeDelay, false)
                    List<String> delayModeNames = parseStringListSetting(valMap.delayModes)

                    String offActStartId = appendTurnOffActionsChain()
                    if (offActStartId != null) {
                        String postWaitTargetId = offActStartId
                        if (manualOverrideEnabled) {
                            String moGateId = nextId("dec")
                            nodes << [id: moGateId, kind: "decision", type: "ifElse", label: "Not Manually Overridden", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "variable", config: [scope: "local", varName: "manualOverride", operator: "eq", compareSource: "constant", value: "false"]]]]]]]
                            edges << [from: moGateId, to: offActStartId, port: "b0"]
                            postWaitTargetId = moGateId
                        }
                        if (useModeDelay && !delayModeNames.isEmpty()) {
                            String dDecId = nextId("dec")
                            List<Map> dBranches = []
                            delayModeNames.eachWithIndex { String dmNm, int idx ->
                                String pNm = "b${idx}"
                                Long dmId = modeIdByNameLow[dmNm.toLowerCase()]
                                Map mCfg = (dmId != null) ? [modeIds: [dmId]] : [modes: [dmNm]]
                                dBranches << [port: pNm, label: "${dmNm} Delay", operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: mCfg]]]
                                int dmSec = Math.max(brParseInt(valMap["offDelay${dmNm}"], 0) * 60, 0)
                                String wId = nextId("wait")
                                nodes << [id: wId, kind: "wait", type: "waitForConditions", label: "Inactive (${dmNm}: ${formatDurationCompact(dmSec)})", config: [operator: "all", staysSeconds: dmSec, timeoutSeconds: 0, conditions: [motionInactiveCond]]]
                                edges << [from: dDecId, to: wId, port: pNm]
                                edges << [from: wId, to: postWaitTargetId, port: "next"]
                            }
                            String defWaitId = nextId("wait")
                            nodes << [id: defWaitId, kind: "wait", type: "waitForConditions", label: "Inactive (${formatDurationCompact(defaultOffSec)})", config: [operator: "all", staysSeconds: defaultOffSec, timeoutSeconds: 0, conditions: [motionInactiveCond]]]
                            nodes << [id: dDecId, kind: "decision", type: "ifElse", label: "Off Delay By Mode", config: [hasElse: true, branches: dBranches]]
                            edges << [from: waitAnchorId, to: dDecId, port: waitAnchorPort]
                            edges << [from: dDecId, to: defWaitId, port: "else"]
                            edges << [from: defWaitId, to: postWaitTargetId, port: "next"]
                        } else {
                            String wId = nextId("wait")
                            nodes << [id: wId, kind: "wait", type: "waitForConditions", label: "Motion Inactive (${formatDurationCompact(defaultOffSec)})", config: [operator: "all", staysSeconds: defaultOffSec, timeoutSeconds: 0, conditions: [motionInactiveCond]]]
                            edges << [from: waitAnchorId, to: wId, port: waitAnchorPort]
                            edges << [from: wId, to: postWaitTargetId, port: "next"]
                        }
                    }
                }
            }
        }
    }

    // "Adjust levels when mode changes?" (modesAdjust == true)
    if (brParseBool(valMap.modesAdjust, false) && useModes && !allLightDevs.isEmpty()) {
        List<Long> allModeIds = new ArrayList<Long>(modeNameById.keySet()).sort()
        if (!allModeIds.isEmpty()) {
            String maTrigId = nextId("trig")
            String maGateId = nextId("dec")
            nodes << [id: maTrigId, kind: "trigger", type: "systemMode", label: "Mode Changed (Adjust Lights)", config: [modeIds: allModeIds]]
            nodes << [id: maGateId, kind: "decision", type: "ifElse", label: "If Lights Currently On", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "switch", config: [deviceIds: allLightDevs, state: "on", matchMode: "any"]]]]]]]
            edges << [from: maTrigId, to: maGateId, port: "next"]
            Map adjustSub = appendTurnOnSubgraph()
            if (adjustSub.entryId != null) {
                edges << [from: maGateId, to: (adjustSub.entryId as String), port: "b0"]
            }
        }
    }

    // Toggle Buttons (buttonsToggle)
    if (devIdsMap["buttonsToggle"] && !allLightDevs.isEmpty()) {
        String btId = nextId("trig")
        String togId = nextId("act")
        nodes << [id: btId, kind: "trigger", type: "button", label: "Toggle Button Pushed", config: [deviceIds: devIdsMap["buttonsToggle"], event: "pushed", buttonNumber: 1]]
        nodes << [id: togId, kind: "action", type: "toggle", label: "Toggle Lights", config: [deviceIds: allLightDevs]]
        edges << [from: btId, to: togId, port: "next"]
    }

    // Explicit Off Triggers (switchesTurnOff, contactsTurnOff, buttonsTurnOff)
    List<String> offTrigIds = []
    if (devIdsMap["switchesTurnOff"]) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "switch", label: "Off Switch Turned Off", config: [deviceIds: devIdsMap["switchesTurnOff"], event: "off", staysSeconds: 0]]
        offTrigIds << tId
    }
    if (devIdsMap["contactsTurnOff"]) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "contact", label: "Contact Closed (Turn Off)", config: [deviceIds: devIdsMap["contactsTurnOff"], event: "closed", staysSeconds: 0]]
        offTrigIds << tId
    }
    if (devIdsMap["buttonsTurnOff"]) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "button", label: "Off Button Pushed", config: [deviceIds: devIdsMap["buttonsTurnOff"], event: "pushed", buttonNumber: 1]]
        offTrigIds << tId
    }
    if (!offTrigIds.isEmpty()) {
        String expOffChainId = appendTurnOffActionsChain()
        if (expOffChainId != null) {
            offTrigIds.each { String tid -> edges << [from: tid, to: expOffChainId, port: "next"] }
        }
    }

    if (manualOverrideEnabled) {
        String physTrigId = nextId("trig")
        String setOvId = nextId("act")
        nodes << [id: physTrigId, kind: "trigger", type: "level", label: "Physical Dimmer Override", config: [deviceIds: dimDevs, operator: "changes", value: 0, crossingOnly: false, eventType: "physical"]]
        nodes << [id: setOvId, kind: "action", type: "setVariable", label: "Set manualOverride = true", config: [scope: "local", varName: "manualOverride", operation: "set", value: "true"]]
        edges << [from: physTrigId, to: setOvId, port: "next"]

        String clrTrigId = nextId("trig")
        String clrOvId = nextId("act")
        nodes << [id: clrTrigId, kind: "trigger", type: "switch", label: "Lights Off (Reset Override)", config: [deviceIds: allLightDevs, event: "off", matchMode: "all", staysSeconds: 0]]
        nodes << [id: clrOvId, kind: "action", type: "setVariable", label: "Reset manualOverride = false", config: [scope: "local", varName: "manualOverride", operation: "set", value: "false"]]
        edges << [from: clrTrigId, to: clrOvId, port: "next"]
    }

    if (nodes.findAll { it.kind == "trigger" }.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "${appTypeName} #${sourceAppId} has no triggers configured."]
    }

    // Common Restrictions (startingX/endingX, days, restrictedModes, switchToDisable)
    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    if (devIdsMap["switchToDisable"]) {
        reqConds << [id: "req_sw_dis_ml", type: "switch", config: [deviceIds: devIdsMap["switchToDisable"], state: "off", matchMode: "all"]]
    }

    List<String> loggingList = brParseBool(valMap.logging, false) ? ["events", "triggers", "actions"] : ["triggers", "actions"]
    Map flowDoc = [
        version           : 1,
        origin            : "Import from Motion and Mode Lighting",
        retriggerMode     : "restart",
        logging           : loggingList,
        localVariables    : mlLocalVars,
        requiredExpression: [
            enabled             : !reqConds.isEmpty(),
            operator            : "all",
            cancelPendingOnFalse: false,
            conditions          : reqConds
        ],
        nodes             : nodes,
        edges             : edges
    ]

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : flowDoc,
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}
