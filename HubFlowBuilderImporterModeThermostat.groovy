library(
    name: "HubFlowBuilderImporterModeThermostat",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "100% Fidelity Rule Importers for Hubitat Mode Manager and Thermostat Scheduler 2.0."
)

// ============================================================================
// 1. MODE MANAGER IMPORTER (Mode Manager 2.0 / Legacy)
// ============================================================================

Map translateModeManagerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!appTypeName.toLowerCase().contains("mode manager")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not Mode Manager."]
    }

    String rawLabel = (instApp.label ?: "Mode Manager").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Mode Manager"

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Build mode ID <-> Name lookup from appState and live hub modes
    Map<Long, String> modeNameById = new LinkedHashMap<Long, String>()
    Map<String, Long> modeIdByNameLow = new LinkedHashMap<String, Long>()
    try {
        buildModesCatalog().each { Map m ->
            Long mId = m.id as Long
            String mNm = (m.name ?: "").toString().trim()
            if (mId != null && mNm) {
                modeNameById[mId] = mNm
                modeIdByNameLow[mNm.toLowerCase()] = mId
            }
        }
    } catch (Exception ignored) {}
    if (stMap.modeNames instanceof Map) {
        ((Map) stMap.modeNames).each { def k, def v ->
            if (k != null && k.toString().trim().isLong() && v != null && v.toString().trim()) {
                Long mId = k.toString().trim().toLong()
                String mNm = v.toString().trim()
                modeNameById[mId] = mNm
                modeIdByNameLow[mNm.toLowerCase()] = mId
            }
        }
    }

    Closure<Long> resolveModeId = { def rawM ->
        if (rawM == null) return null
        String s = rawM.toString().trim()
        if (!s) return null
        if (s.isLong()) return s.toLong()
        return modeIdByNameLow[s.toLowerCase()]
    }
    Closure<String> resolveModeName = { Long mId, String fallback = "" ->
        (mId != null && modeNameById[mId]) ? modeNameById[mId] : fallback
    }

    // Parse Modes to Ignore (ignoreModes for Times table, ignoreModesP for Presence table)
    Closure<Set<Long>> parseModeIdSet = { def rawVal ->
        Set<Long> res = new LinkedHashSet<Long>()
        if (rawVal == null) return res
        List tokens = []
        if (rawVal instanceof Collection) {
            tokens.addAll((Collection) rawVal)
        } else {
            String str = rawVal.toString().trim()
            if (str.startsWith("[") && str.endsWith("]")) {
                str = str.substring(1, str.length() - 1)
            }
            if (str) {
                str.split(",").each { String p ->
                    String cp = p.trim().replaceAll(/^"|"$/, "").replaceAll(/^'|'$/, "")
                    if (cp) tokens << cp
                }
            }
        }
        tokens.each { def tok ->
            Long mId = resolveModeId(tok)
            if (mId != null) res.add(mId)
        }
        return res
    }

    Set<Long> ignoreTimeModeIds = parseModeIdSet(valMap.ignoreModes)
    Set<Long> ignorePresModeIds = parseModeIdSet(valMap.ignoreModesP)

    Closure<Map> buildNotInModesCondition = { Set<Long> ignoredIds, String cid ->
        if (!ignoredIds || ignoredIds.isEmpty()) return null
        List<Long> allowedIds = modeNameById.keySet().findAll { !ignoredIds.contains(it) }.sort()
        if (!allowedIds.isEmpty()) {
            return [id: cid, type: "systemMode", config: [modeIds: allowedIds]]
        }
        return [id: cid, type: "systemMode", config: [modeIds: new ArrayList<Long>(ignoredIds), negate: true]]
    }

    // Parse Day Groups: {"1": [true, true, ...]} -> ISO days 1..7
    Map<String, List<Integer>> dayGroupsIso = new LinkedHashMap<String, List<Integer>>()
    if (stMap.dayGroups instanceof Map) {
        ((Map) stMap.dayGroups).each { def gKey, def gVal ->
            if (gVal instanceof List) {
                List<Integer> isoDays = []
                ((List) gVal).eachWithIndex { def flag, int dIdx ->
                    if (dIdx < 7 && brParseBool(flag, false)) {
                        isoDays << (dIdx + 1)
                    }
                }
                if (!isoDays.isEmpty()) {
                    dayGroupsIso[gKey.toString()] = isoDays
                }
            }
        }
    }
    if (dayGroupsIso.isEmpty()) {
        dayGroupsIso["1"] = [1, 2, 3, 4, 5, 6, 7]
    }

    // Helper: append trigger -> optional guard conditions -> action(s)
    Closure wireTriggerWithGuards = { Map trigNode, List<Map> guardConds, List<Map> actChain ->
        if (!trigNode || !actChain || actChain.isEmpty()) return
        if (!trigNode.id) trigNode.id = nextId("trig")
        nodes << trigNode
        String prevId = trigNode.id as String
        String prevPort = "next"
        if (guardConds != null && !guardConds.isEmpty()) {
            String decId = nextId("dec")
            nodes << [
                id    : decId,
                kind  : "decision",
                type  : "ifElse",
                label : "Guard Check",
                config: [
                    hasElse : false,
                    branches: [[port: "b0", label: "IF", operator: "all", conditions: guardConds]]
                ]
            ]
            edges << [from: prevId, to: decId, port: prevPort]
            prevId = decId
            prevPort = "b0"
        }
        actChain.each { Map rawAct ->
            Map actCopy = new LinkedHashMap(rawAct)
            actCopy.id = nextId("act")
            nodes << actCopy
            edges << [from: prevId, to: (actCopy.id as String), port: prevPort]
            prevId = actCopy.id as String
            prevPort = "next"
        }
    }

    Closure<Map> parseModeTimePoint = { String pfx, String keySuffix, String contextLabel ->
        String kindRaw = (valMap["${pfx}${keySuffix}"] ?: "").toString().trim()
        if (!kindRaw) return null
        if (kindRaw == "Sunrise") {
            int off = brParseInt(valMap["atSunriseOffset${pfx == 'timeB' ? 'B' : ''}${keySuffix}"] ?: valMap["sunriseOffset${keySuffix}"], 0)
            return [refType: "sunrise", time: "00:00", offsetMinutes: off, label: formatSolarOrClockPoint("sunrise", "00:00", off)]
        }
        if (kindRaw == "Sunset") {
            int off = brParseInt(valMap["atSunsetOffset${pfx == 'timeB' ? 'B' : ''}${keySuffix}"] ?: valMap["sunsetOffset${keySuffix}"], 0)
            return [refType: "sunset", time: "00:00", offsetMinutes: off, label: formatSolarOrClockPoint("sunset", "00:00", off)]
        }
        if (kindRaw == "Variable time") {
            String vName = (valMap["varTime${pfx == 'timeB' ? 'B' : ''}${keySuffix}"] ?: valMap["timeVar${keySuffix}"] ?: "DateTime variable").toString().trim()
            String resolvedHm = brResolveHubVarTimeHHmm(vName, "08:00")
            boolean hvOk = false
            try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(vName) } catch (Exception ignored) {}
            if (hvOk) {
                return [refType: "variable", time: resolvedHm, timeVariable: vName, offsetMinutes: 0, label: "%${vName}%"]
            }
            warnings << "Not 100% identical: Mode Manager '${contextLabel}' references missing Hub Variable '${vName}'. Closest match applied: Imported as fixed Time of Day '${resolvedHm}'."
            return [refType: "clock", time: resolvedHm, offsetMinutes: 0, label: "${resolvedHm} (${vName})"]
        }
        String rawClock = (valMap["atTime${pfx == 'timeB' ? 'B' : ''}${keySuffix}"] ?: "").toString().trim()
        if (!rawClock) return null
        String hm = brNormalizeHHmm(rawClock, "08:00")
        return [refType: "clock", time: hm, offsetMinutes: 0, label: hm]
    }

    Closure<Map> buildTimeTriggerFromPoint = { Map pt, String modeLbl ->
        if (pt.refType in ["sunrise", "sunset"]) {
            return [kind: "trigger", type: "sunriseSunset", label: "${pt.label} (${modeLbl})", config: [anchor: pt.refType, offsetMinutes: pt.offsetMinutes]]
        }
        if (pt.refType == "variable" && pt.timeVariable) {
            return [kind: "trigger", type: "timeOfDay", label: "At %${pt.timeVariable}% (${modeLbl})", config: [timeSource: "variable", timeVariable: pt.timeVariable, time: pt.time]]
        }
        return [kind: "trigger", type: "timeOfDay", label: "At ${pt.time} (${modeLbl})", config: [time: pt.time]]
    }

    // 1. Parse Times Table rows: time<modeId>.<groupIdx>
    List<Map> timeTableEntries = []
    Set<String> seenTimeKeys = new LinkedHashSet<String>()
    valMap.keySet().each { String k ->
        def m = (k =~ /^time(\d+)\.(\d+)$/)
        if (m.matches()) {
            seenTimeKeys.add("${m.group(1)}.${m.group(2)}")
        }
    }
    Set<String> skippedModeIdsInTimeTable = new LinkedHashSet<String>()
    if (stMap.skipModes instanceof Collection) {
        ((Collection) stMap.skipModes).each { if (it != null) skippedModeIdsInTimeTable.add(it.toString()) }
    }

    seenTimeKeys.sort().each { String pairKey ->
        String[] parts = pairKey.split("\\.")
        Long mId = parts[0].toLong()
        String grpIdx = parts[1]
        if (ignoreTimeModeIds.contains(mId) || skippedModeIdsInTimeTable.contains(mId.toString())) return
        String mName = resolveModeName(mId, "Mode ${mId}")
        Map pt1 = parseModeTimePoint("time", pairKey, "${mName} (Group ${grpIdx})")
        if (pt1 == null) return

        String tType = (valMap["timeType${pairKey}"] ?: "Single Time").toString().trim()
        Map pt2 = (tType in ["Earlier of Two Times", "Later of Two Times"])
            ? (parseModeTimePoint("timeB", pairKey, "${mName} 2nd time") ?: parseModeTimePoint("time2", pairKey, "${mName} 2nd time"))
            : null

        List<Integer> grpDays = dayGroupsIso[grpIdx] ?: [1, 2, 3, 4, 5, 6, 7]
        List<Map> baseGuards = []
        if (grpDays.size() < 7) {
            baseGuards << [id: nextId("c"), type: "daysOfWeek", config: [days: grpDays]]
        }
        Map notIgnoredCond = buildNotInModesCondition(ignoreTimeModeIds, nextId("c"))
        if (notIgnoredCond != null) baseGuards << notIgnoredCond

        Map setModeAct = [kind: "action", type: "setMode", label: "Set Mode: ${mName}", config: [modeId: mId, modeName: mName]]

        if (pt2 != null && tType == "Earlier of Two Times") {
            List<Map> g1 = new ArrayList<Map>(baseGuards)
            g1 << [id: nextId("c"), type: "timeBetween", config: [startType: "clock", startTime: "00:00", startOffsetMinutes: 0, endType: pt2.refType, endTime: pt2.time, endOffsetMinutes: pt2.offsetMinutes]]
            wireTriggerWithGuards(buildTimeTriggerFromPoint(pt1, "${mName} Earlier #1"), g1, [setModeAct])

            List<Map> g2 = new ArrayList<Map>(baseGuards)
            g2 << [id: nextId("c"), type: "timeBetween", config: [startType: "clock", startTime: "00:00", startOffsetMinutes: 0, endType: pt1.refType, endTime: pt1.time, endOffsetMinutes: pt1.offsetMinutes]]
            wireTriggerWithGuards(buildTimeTriggerFromPoint(pt2, "${mName} Earlier #2"), g2, [setModeAct])
        } else if (pt2 != null && tType == "Later of Two Times") {
            List<Map> g1 = new ArrayList<Map>(baseGuards)
            g1 << [id: nextId("c"), type: "timeBetween", config: [startType: pt2.refType, startTime: pt2.time, startOffsetMinutes: pt2.offsetMinutes, endType: "clock", endTime: "23:59", endOffsetMinutes: 0]]
            wireTriggerWithGuards(buildTimeTriggerFromPoint(pt1, "${mName} Later #1"), g1, [setModeAct])

            List<Map> g2 = new ArrayList<Map>(baseGuards)
            g2 << [id: nextId("c"), type: "timeBetween", config: [startType: pt1.refType, startTime: pt1.time, startOffsetMinutes: pt1.offsetMinutes, endType: "clock", endTime: "23:59", endOffsetMinutes: 0]]
            wireTriggerWithGuards(buildTimeTriggerFromPoint(pt2, "${mName} Later #2"), g2, [setModeAct])
        } else {
            wireTriggerWithGuards(buildTimeTriggerFromPoint(pt1, mName), baseGuards, [setModeAct])
        }

        timeTableEntries << [modeId: mId, modeName: mName, groupIdx: grpIdx, days: grpDays, point: pt1]
    }

    // Helper: Build "Return from Away / Set Mode from Time Table" subgraph
    Closure<String> appendTimeTableDispatchSubgraph = { Boolean requireCurrentlyAway ->
        if (timeTableEntries.isEmpty()) {
            Long dayId = modeIdByNameLow["day"] ?: modeNameById.keySet().find { !resolveModeName(it).equalsIgnoreCase("Away") }
            if (dayId == null) return null
            String actId = nextId("act")
            String dNm = resolveModeName(dayId, "Day")
            nodes << [id: actId, kind: "action", type: "setMode", label: "Set Mode: ${dNm}", config: [modeId: dayId, modeName: dNm]]
            return actId
        }
        // Sort Group 1 entries (or all entries) in chronological order using state.timeSort if available
        List<String> sortOrder = (stMap.timeSort instanceof Collection) ? ((Collection) stMap.timeSort).collect { it.toString() } : []
        List<Map> ordered = timeTableEntries.sort { Map a, Map b ->
            int ia = sortOrder.indexOf(a.modeId.toString())
            int ib = sortOrder.indexOf(b.modeId.toString())
            if (ia != -1 && ib != -1 && ia != ib) return ia <=> ib
            return (a.modeId as Long) <=> (b.modeId as Long)
        }
        if (ordered.size() == 1) {
            Map only = ordered[0]
            String actId = nextId("act")
            nodes << [id: actId, kind: "action", type: "setMode", label: "Set Mode: ${only.modeName}", config: [modeId: only.modeId, modeName: only.modeName]]
            if (!requireCurrentlyAway) return actId
            Long awayId = modeIdByNameLow["away"]
            if (awayId == null) return actId
            String gateDecId = nextId("dec")
            nodes << [id: gateDecId, kind: "decision", type: "ifElse", label: "If Currently Away", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: [modeIds: [awayId]]]]]]]]
            edges << [from: gateDecId, to: actId, port: "b0"]
            return gateDecId
        }

        List<Map> branches = []
        String decId = nextId("dec")
        for (int i = 0; i < ordered.size() - 1; i++) {
            Map cur = ordered[i]
            Map nxt = ordered[i + 1]
            Map pStart = (Map) cur.point
            Map pEnd = (Map) nxt.point
            List<Map> bConds = [[
                id    : nextId("c"),
                type  : "timeBetween",
                config: [
                    startType         : pStart.refType,
                    startTime         : pStart.time,
                    startOffsetMinutes: pStart.offsetMinutes,
                    endType           : pEnd.refType,
                    endTime           : pEnd.time,
                    endOffsetMinutes  : pEnd.offsetMinutes
                ]
            ]]
            if ((cur.days as List).size() < 7) {
                bConds << [id: nextId("c"), type: "daysOfWeek", config: [days: cur.days]]
            }
            String portName = "b${i}"
            branches << [port: portName, label: (i == 0 ? "IF" : "ELSE-IF #${i}"), operator: "all", conditions: bConds]
            String actId = nextId("act")
            nodes << [id: actId, kind: "action", type: "setMode", label: "Set Mode: ${cur.modeName}", config: [modeId: cur.modeId, modeName: cur.modeName]]
            edges << [from: decId, to: actId, port: portName]
        }
        Map lastEntry = ordered[ordered.size() - 1]
        String elseActId = nextId("act")
        nodes << [id: elseActId, kind: "action", type: "setMode", label: "Set Mode: ${lastEntry.modeName}", config: [modeId: lastEntry.modeId, modeName: lastEntry.modeName]]
        nodes << [id: decId, kind: "decision", type: "ifElse", label: "Active Time Period", config: [hasElse: true, branches: branches]]
        edges << [from: decId, to: elseActId, port: "else"]

        if (requireCurrentlyAway) {
            Long awayId = modeIdByNameLow["away"]
            if (awayId != null) {
                String awayGateId = nextId("dec")
                nodes << [id: awayGateId, kind: "decision", type: "ifElse", label: "If Currently Away", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: [modeIds: [awayId]]]]]]]]
                edges << [from: awayGateId, to: decId, port: "b0"]
                return awayGateId
            }
        } else {
            Map notIgn = buildNotInModesCondition(ignoreTimeModeIds, nextId("c"))
            if (notIgn != null) {
                String ignGateId = nextId("dec")
                nodes << [id: ignGateId, kind: "decision", type: "ifElse", label: "Unless Ignored Mode", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [notIgn]]]]]
                edges << [from: ignGateId, to: decId, port: "b0"]
                return ignGateId
            }
        }
        return decId
    }

    // 2. Startup Mode Sync ("Set mode at system startup based on time table")
    if (brParseBool(valMap.startup, false) && !timeTableEntries.isEmpty()) {
        String startTargetId = appendTimeTableDispatchSubgraph(false)
        if (startTargetId != null) {
            String stTrigId = nextId("trig")
            nodes << [id: stTrigId, kind: "trigger", type: "systemStart", label: "Hub System Startup", config: [:]]
            edges << [from: stTrigId, to: startTargetId, port: "next"]
        }
    }

    // 3. Presence Table: presence<modeId> and presenceReturn
    devIdsMap.each { String sKey, List<Long> pDevs ->
        if (!sKey.startsWith("presence") || sKey == "presenceModes" || pDevs == null || pDevs.isEmpty()) return
        String suffix = sKey.substring("presence".length())
        if (suffix == "Return") {
            Boolean isAllRet = brParseBool(stMap["any~Return"], false)
            String trigId = nextId("trig")
            nodes << [id: trigId, kind: "trigger", type: "presence", label: "Presence Return (${brSummarizeDevs(pDevs, devLabels)})", config: [deviceIds: pDevs, event: "present", staysSeconds: 0]]
            String retSubId = appendTimeTableDispatchSubgraph(true)
            if (retSubId != null) {
                if (isAllRet && pDevs.size() > 1) {
                    String allDecId = nextId("dec")
                    nodes << [id: allDecId, kind: "decision", type: "ifElse", label: "All Present", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: [[id: nextId("c"), type: "presence", config: [deviceIds: pDevs, state: "present", matchMode: "all"]]]]]]]
                    edges << [from: trigId, to: allDecId, port: "next"]
                    edges << [from: allDecId, to: retSubId, port: "b0"]
                } else {
                    edges << [from: trigId, to: retSubId, port: "next"]
                }
            }
            return
        }
        Long mId = resolveModeId(suffix)
        if (mId == null) return
        String mName = resolveModeName(mId, "Mode ${mId}")
        boolean defaultLeave = mName.equalsIgnoreCase("Away")
        boolean isArrive = (stMap["arrive~${suffix}"] != null) ? brParseBool(stMap["arrive~${suffix}"], !defaultLeave) : !defaultLeave
        boolean isAny = (stMap["any~${suffix}"] != null) ? brParseBool(stMap["any~${suffix}"], !defaultLeave) : !defaultLeave
        String evtVal = isArrive ? "present" : "not present"

        List<Map> guards = []
        if (!isAny && pDevs.size() > 1) {
            guards << [id: nextId("c"), type: "presence", config: [deviceIds: pDevs, state: evtVal, matchMode: "all"]]
        }
        Map notIgnP = buildNotInModesCondition(ignorePresModeIds, nextId("c"))
        if (notIgnP != null) guards << notIgnP

        Map trigNode = [kind: "trigger", type: "presence", label: "${isArrive ? 'Arrival' : 'Departure'} -> ${mName}", config: [deviceIds: pDevs, event: evtVal, staysSeconds: 0]]
        Map actNode = [kind: "action", type: "setMode", label: "Set Mode: ${mName}", config: [modeId: mId, modeName: mName]]
        wireTriggerWithGuards(trigNode, guards, [actNode])
    }

    // 4. Buttons Table: button<modeId>, buttons<modeId>, buttonReturn, or buttonTable state
    devIdsMap.each { String sKey, List<Long> bDevs ->
        if (!(sKey.startsWith("button") || sKey.startsWith("butDev")) || sKey == "buttonModes" || bDevs == null || bDevs.isEmpty()) return
        String suffix = sKey.replaceFirst(/^(buttons?|butDev)/, "")
        int btnNo = brParseInt(valMap["butNum${suffix}"] ?: valMap["buttonNumber${suffix}"], 1)
        String rawAct = (valMap["butAct${suffix}"] ?: "pushed").toString().toLowerCase()
        String bEvt = rawAct.contains("held") ? "held" : (rawAct.contains("double") ? "doubleTapped" : (rawAct.contains("releas") ? "released" : "pushed"))
        if (suffix == "Return") {
            String trigId = nextId("trig")
            nodes << [id: trigId, kind: "trigger", type: "button", label: "Button #${btnNo} ${bEvt} (Return)", config: [deviceIds: bDevs, event: bEvt, buttonNumber: btnNo]]
            String retId = appendTimeTableDispatchSubgraph(true)
            if (retId != null) edges << [from: trigId, to: retId, port: "next"]
            return
        }
        Long mId = resolveModeId(suffix)
        if (mId == null) return
        String mName = resolveModeName(mId, "Mode ${mId}")
        wireTriggerWithGuards(
            [kind: "trigger", type: "button", label: "Button #${btnNo} ${bEvt} -> ${mName}", config: [deviceIds: bDevs, event: bEvt, buttonNumber: btnNo]],
            [],
            [[kind: "action", type: "setMode", label: "Set Mode: ${mName}", config: [modeId: mId, modeName: mName]]]
        )
    }

    // 5. Switches Table: switchOn<modeId> / switchOff<modeId> / switch<modeId> / switchOnReturn / switchOffReturn
    devIdsMap.each { String sKey, List<Long> swDevs ->
        if (!(sKey.startsWith("switch") || sKey.startsWith("swOn") || sKey.startsWith("swOff")) || sKey == "switchModes" || swDevs == null || swDevs.isEmpty()) return
        boolean isOff = sKey.toLowerCase().contains("off")
        String suffix = sKey.replaceFirst(/^(switchOn|switchOff|switches|switch|swOn|swOff)/, "")
        String swEvt = isOff ? "off" : "on"
        if (suffix == "Return") {
            String trigId = nextId("trig")
            nodes << [id: trigId, kind: "trigger", type: "switch", label: "Switch ${swEvt.capitalize()} (Return)", config: [deviceIds: swDevs, event: swEvt, staysSeconds: 0]]
            String retId = appendTimeTableDispatchSubgraph(true)
            if (retId != null) edges << [from: trigId, to: retId, port: "next"]
            return
        }
        Long mId = resolveModeId(suffix)
        if (mId == null) return
        String mName = resolveModeName(mId, "Mode ${mId}")
        wireTriggerWithGuards(
            [kind: "trigger", type: "switch", label: "Switch ${swEvt.capitalize()} -> ${mName}", config: [deviceIds: swDevs, event: swEvt, staysSeconds: 0]],
            [],
            [[kind: "action", type: "setMode", label: "Set Mode: ${mName}", config: [modeId: mId, modeName: mName]]]
        )
    }

    if (nodes.findAll { it.kind == "trigger" }.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Mode Manager #${sourceAppId} has no configured Time, Presence, Button, or Switch mode triggers yet."]
    }

    List<String> loggingList = brParseBool(valMap.logging, false) ? ["events", "triggers", "actions"] : ["triggers", "actions"]
    Map flowDoc = [
        version           : 1,
        origin            : "Import from Mode Manager",
        retriggerMode     : "parallel",
        logging           : loggingList,
        localVariables    : [],
        requiredExpression: [enabled: false, operator: "all", cancelPendingOnFalse: false, conditions: []],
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
''' + "\n" + '''
// ============================================================================
// 2. THERMOSTAT SCHEDULER IMPORTER (Thermostat Scheduler 2.0 / Legacy)
// ============================================================================

Map translateThermostatSchedulerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!appTypeName.toLowerCase().contains("thermostat scheduler")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Thermostat Scheduler."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.label ?: "Thermostat Scheduler #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Thermostat Scheduler #${sourceAppId}"

    List<Long> thermDevs = devIdsMap["therm"] ?: devIdsMap["thermostats"] ?: []
    if (thermDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Thermostat Scheduler #${sourceAppId} has no thermostat device selected."]
    }

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Restrictions (moreOptions: startingX/endingX, days, modesR, disabled switch)
    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    if (valMap.modesR != null) {
        Map mRest = brExtractModesConfig(valMap.modesR)
        if (mRest != null && !reqConds.any { it.type == "systemMode" }) {
            reqConds << [id: "req_modes_r", type: "systemMode", config: mRest]
        }
    }

    // Optional "Turn thermostats off when restricted by switch"
    List<Long> disSwDevs = devIdsMap["disabled"] ?: []
    if (!disSwDevs.isEmpty() && brParseBool(valMap.turnThermOff, false)) {
        String offTrigId = nextId("trig")
        String offActId = nextId("act")
        nodes << [id: offTrigId, kind: "trigger", type: "switch", label: "Disable Switch On", config: [deviceIds: disSwDevs, event: "on", staysSeconds: 0]]
        nodes << [id: offActId, kind: "action", type: "controlThermostat", label: "Thermostat Off", config: [deviceIds: thermDevs, thermostatMode: "off"]]
        edges << [from: offTrigId, to: offActId, port: "next"]
    }

    Boolean holdWasActive = brParseBool(stMap.hold, false)
    List<Map> tsLocalVars = [
        [name: "thermostatHold", type: "boolean", initialValue: holdWasActive]
    ]

    // Mode lookup
    Map<Long, String> modeNameById = new LinkedHashMap<Long, String>()
    Map<String, Long> modeIdByNameLow = new LinkedHashMap<String, Long>()
    try {
        buildModesCatalog().each { Map m ->
            Long mId = m.id as Long
            String mNm = (m.name ?: "").toString().trim()
            if (mId != null && mNm) {
                modeNameById[mId] = mNm
                modeIdByNameLow[mNm.toLowerCase()] = mId
            }
        }
    } catch (Exception ignored) {}

    Closure<String> normalizeThermFan = { def rawFan ->
        String s = (rawFan ?: "").toString().trim().toLowerCase()
        if (s in ["auto", "on", "circulate"]) return s
        return ""
    }
    Closure<String> normalizeThermMode = { def rawMod ->
        String s = (rawMod ?: "").toString().trim().toLowerCase()
        if (s in ["auto", "cool", "emergency heat", "heat", "off"]) return s
        return ""
    }

    Closure<Map> buildThermActionCfg = { def rawHeat, def rawCool, def rawFan, def rawMod ->
        Map cfg = [deviceIds: thermDevs]
        if (rawHeat != null && rawHeat.toString().trim() != "") {
            Double hd = brParseDouble(rawHeat)
            if (hd != null) cfg.heatingSetpoint = (hd == Math.floor(hd)) ? hd.intValue() : hd
            else cfg.heatingSetpointVar = "global:${rawHeat.toString().trim()}"
        }
        if (rawCool != null && rawCool.toString().trim() != "") {
            Double cd = brParseDouble(rawCool)
            if (cd != null) cfg.coolingSetpoint = (cd == Math.floor(cd)) ? cd.intValue() : cd
            else cfg.coolingSetpointVar = "global:${rawCool.toString().trim()}"
        }
        String fm = normalizeThermFan(rawFan)
        if (fm) cfg.fanMode = fm
        String tm = normalizeThermMode(rawMod)
        if (tm) cfg.thermostatMode = tm
        return (cfg.size() > 1) ? cfg : null
    }

    String schedTypeL = (valMap.schedTypeL ?: "").toString().trim()
    Boolean isHubModes = (schedTypeL == "Hub Modes") || (schedTypeL.isEmpty() && brParseBool(valMap.schedType, false))

    if (isHubModes) {
        Map rawModeTbl = (stMap.modeTable instanceof Map) ? (Map) stMap.modeTable : [:]
        List<Map> modeEntries = []
        rawModeTbl.each { def mKey, def mVal ->
            if (!(mVal instanceof Map)) return
            Map row = (Map) mVal
            if (row.used == false) return
            String kStr = mKey.toString().trim()
            Long mId = kStr.isLong() ? kStr.toLong() : modeIdByNameLow[kStr.toLowerCase()]
            if (mId == null) return
            Map actCfg = buildThermActionCfg(row.heat, row.cool, row.fan, row.mode ?: row.mod)
            if (actCfg != null) {
                modeEntries << [modeId: mId, modeName: (modeNameById[mId] ?: "Mode ${mId}"), actCfg: actCfg]
            }
        }
        // Away EcoMode or explicit Away setpoints if Away not already in modeTable
        Long awayModeId = modeIdByNameLow["away"]
        if (awayModeId != null && !modeEntries.any { (it.modeId as Long) == awayModeId }) {
            Boolean useEcoAway = brParseBool(stMap.useEcoModeAway, false)
            Double ecoSet = brParseDouble(valMap.ecoSet)
            if (useEcoAway && ecoSet != null && ecoSet > 0d) {
                modeEntries << [modeId: awayModeId, modeName: "Away", actCfg: [deviceIds: thermDevs, ecoOffset: ecoSet]]
            } else {
                Map awayCfg = buildThermActionCfg(stMap.heatAway, stMap.coolAway, stMap.fanAway, stMap.modAway)
                if (awayCfg != null) {
                    modeEntries << [modeId: awayModeId, modeName: "Away", actCfg: awayCfg]
                }
            }
        }

        if (modeEntries.isEmpty()) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Thermostat Scheduler #${sourceAppId} ('Hub Modes') has no mode setpoints configured yet."]
        }

        List<Long> triggerModeIds = modeEntries.collect { it.modeId as Long }
        String trigId = nextId("trig")
        nodes << [id: trigId, kind: "trigger", type: "systemMode", label: "Mode Schedule Trigger", config: [modeIds: triggerModeIds]]

        String targetEntryId
        if (modeEntries.size() == 1) {
            Map only = modeEntries[0]
            String actId = nextId("act")
            nodes << [id: actId, kind: "action", type: "controlThermostat", label: "${only.modeName} Setpoints", config: only.actCfg]
            targetEntryId = actId
        } else {
            String decId = nextId("dec")
            List<Map> branches = []
            modeEntries.eachWithIndex { Map me, int idx ->
                String pName = "b${idx}"
                branches << [port: pName, label: (idx == 0 ? "IF" : "ELSE-IF #${idx}"), operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: [modeIds: [me.modeId]]]]]
                String actId = nextId("act")
                nodes << [id: actId, kind: "action", type: "controlThermostat", label: "${me.modeName} Setpoints", config: me.actCfg]
                edges << [from: decId, to: actId, port: pName]
            }
            nodes << [id: decId, kind: "decision", type: "ifElse", label: "Select Mode Setpoints", config: [hasElse: false, branches: branches]]
            targetEntryId = decId
        }
        edges << [from: trigId, to: targetEntryId, port: "next"]

        if (brParseBool(valMap.setOnStart, false)) {
            String bootTrigId = nextId("trig")
            nodes << [id: bootTrigId, kind: "trigger", type: "systemStart", label: "Hub System Startup", config: [:]]
            edges << [from: bootTrigId, to: targetEntryId, port: "next"]
        }
    } else {
        // Time Periods mode
        Map<String, List<Integer>> dayGroupsIso = new LinkedHashMap<String, List<Integer>>()
        if (stMap.dayGroups instanceof Map) {
            ((Map) stMap.dayGroups).each { def gKey, def gVal ->
                if (gVal instanceof List) {
                    List<Integer> isoDays = []
                    ((List) gVal).eachWithIndex { def flag, int dIdx ->
                        if (dIdx < 7 && brParseBool(flag, false)) isoDays << (dIdx + 1)
                    }
                    if (!isoDays.isEmpty()) dayGroupsIso[gKey.toString()] = isoDays
                }
            }
        }
        if (dayGroupsIso.isEmpty()) dayGroupsIso["1"] = [1, 2, 3, 4, 5, 6, 7]

        Set<String> periodGroupPairs = new LinkedHashSet<String>()
        valMap.keySet().each { String k ->
            def m = (k =~ /^time([A-Za-z0-9_ -]+)\.(\d+)$/)
            if (m.matches()) periodGroupPairs.add("${m.group(1)}|${m.group(2)}")
        }

        Long awayModeId = modeIdByNameLow["away"]
        Boolean useEcoAway = brParseBool(stMap.useEcoModeAway, false)
        Double ecoSet = brParseDouble(valMap.ecoSet)
        Map awayThermCfg = (useEcoAway && ecoSet != null && ecoSet > 0d)
            ? [deviceIds: thermDevs, ecoOffset: ecoSet]
            : buildThermActionCfg(stMap.heatAway, stMap.coolAway, stMap.fanAway, stMap.modAway)

        List<Map> scheduledPeriods = []
        periodGroupPairs.sort().each { String pg ->
            String[] sp = pg.split("\\|")
            String perName = sp[0]
            String grpIdx = sp[1]
            String suffix = "${perName}.${grpIdx}"
            String timeKind = (valMap["time${suffix}"] ?: "").toString().trim()
            if (!timeKind) return

            Map pt = null
            if (timeKind == "Sunrise") {
                int off = brParseInt(valMap["atSunriseOffset${suffix}"], 0)
                pt = [refType: "sunrise", time: "00:00", offsetMinutes: off, label: formatSolarOrClockPoint("sunrise", "00:00", off)]
            } else if (timeKind == "Sunset") {
                int off = brParseInt(valMap["atSunsetOffset${suffix}"], 0)
                pt = [refType: "sunset", time: "00:00", offsetMinutes: off, label: formatSolarOrClockPoint("sunset", "00:00", off)]
            } else if (timeKind == "Variable time") {
                String vName = (valMap["varTime${suffix}"] ?: "DateTime variable").toString().trim()
                String hm = brResolveHubVarTimeHHmm(vName, "07:00")
                boolean hvOk = false
                try { hvOk = (getAllGlobalVars() ?: [:]).containsKey(vName) } catch (Exception ignored) {}
                if (hvOk) {
                    pt = [refType: "variable", time: hm, timeVariable: vName, offsetMinutes: 0, label: "%${vName}%"]
                } else {
                    warnings << "Not 100% identical: Period '${perName}' (Group ${grpIdx}) references missing Variable time '${vName}'. Closest match applied: Imported as fixed Time of Day '${hm}'."
                    pt = [refType: "clock", time: hm, offsetMinutes: 0, label: "${hm} (${vName})"]
                }
            } else {
                String rawAt = (valMap["atTime${suffix}"] ?: "").toString().trim()
                if (rawAt) {
                    String hm = brNormalizeHHmm(rawAt, "07:00")
                    pt = [refType: "clock", time: hm, offsetMinutes: 0, label: hm]
                }
            }
            if (pt == null) return

            Map actCfg = buildThermActionCfg(
                stMap["heat${suffix}"] != null ? stMap["heat${suffix}"] : stMap["heat${perName}.1"],
                stMap["cool${suffix}"] != null ? stMap["cool${suffix}"] : stMap["cool${perName}.1"],
                stMap["fan${suffix}"] != null ? stMap["fan${suffix}"] : stMap["fan${perName}.1"],
                stMap["mod${suffix}"] != null ? stMap["mod${suffix}"] : stMap["mod${perName}.1"]
            )
            if (actCfg == null) return

            List<Integer> grpDays = dayGroupsIso[grpIdx] ?: [1, 2, 3, 4, 5, 6, 7]
            String trigId = nextId("trig")
            if (pt.refType in ["sunrise", "sunset"]) {
                nodes << [id: trigId, kind: "trigger", type: "sunriseSunset", label: "${perName} (${pt.label})", config: [anchor: pt.refType, offsetMinutes: pt.offsetMinutes]]
            } else if (pt.refType == "variable" && pt.timeVariable) {
                nodes << [id: trigId, kind: "trigger", type: "timeOfDay", label: "${perName} (%${pt.timeVariable}%)", config: [timeSource: "variable", timeVariable: pt.timeVariable, time: pt.time]]
            } else {
                nodes << [id: trigId, kind: "trigger", type: "timeOfDay", label: "${perName} (${pt.time})", config: [time: pt.time]]
            }

            List<Map> guards = []
            if (grpDays.size() < 7) {
                guards << [id: nextId("c"), type: "daysOfWeek", config: [days: grpDays]]
            }
            if (awayModeId != null && awayThermCfg != null) {
                List<Long> nonAwayIds = modeNameById.keySet().findAll { it != awayModeId }.sort()
                if (!nonAwayIds.isEmpty()) {
                    guards << [id: nextId("c"), type: "systemMode", config: [modeIds: nonAwayIds]]
                }
            }

            String actId = nextId("act")
            nodes << [id: actId, kind: "action", type: "controlThermostat", label: "${perName} Setpoints", config: actCfg]
            if (!guards.isEmpty()) {
                String decId = nextId("dec")
                nodes << [id: decId, kind: "decision", type: "ifElse", label: "${perName} Day/Mode Check", config: [hasElse: false, branches: [[port: "b0", label: "IF", operator: "all", conditions: guards]]]]
                edges << [from: trigId, to: decId, port: "next"]
                edges << [from: decId, to: actId, port: "b0"]
            } else {
                edges << [from: trigId, to: actId, port: "next"]
            }
            scheduledPeriods << [period: perName, groupIdx: grpIdx, days: grpDays, point: pt, actCfg: actCfg]
        }

        if (awayModeId != null && awayThermCfg != null && !scheduledPeriods.isEmpty()) {
            String awayTrigId = nextId("trig")
            String awayActId = nextId("act")
            nodes << [id: awayTrigId, kind: "trigger", type: "systemMode", label: "Mode Becomes Away", config: [modeIds: [awayModeId]]]
            nodes << [id: awayActId, kind: "action", type: "controlThermostat", label: "Away Thermostat Settings", config: awayThermCfg]
            edges << [from: awayTrigId, to: awayActId, port: "next"]
        }

        if (scheduledPeriods.isEmpty()) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Thermostat Scheduler #${sourceAppId} ('Time Periods') has no scheduled period times and setpoints configured yet."]
        }

        // Startup sync (setOnStart) -> apply first matching time period
        if (brParseBool(valMap.setOnStart, false)) {
            String bootTrigId = nextId("trig")
            nodes << [id: bootTrigId, kind: "trigger", type: "systemStart", label: "Hub System Startup", config: [:]]
            if (scheduledPeriods.size() == 1) {
                String actId = nextId("act")
                nodes << [id: actId, kind: "action", type: "controlThermostat", label: "${scheduledPeriods[0].period} Setpoints", config: scheduledPeriods[0].actCfg]
                edges << [from: bootTrigId, to: actId, port: "next"]
            } else {
                String decId = nextId("dec")
                List<Map> branches = []
                for (int i = 0; i < scheduledPeriods.size() - 1; i++) {
                    Map cur = scheduledPeriods[i]
                    Map nxt = scheduledPeriods[i + 1]
                    Map pS = (Map) cur.point
                    Map pE = (Map) nxt.point
                    List<Map> bConds = [[id: nextId("c"), type: "timeBetween", config: [startType: pS.refType, startTime: pS.time, startOffsetMinutes: pS.offsetMinutes, endType: pE.refType, endTime: pE.time, endOffsetMinutes: pE.offsetMinutes]]]
                    if ((cur.days as List).size() < 7) bConds << [id: nextId("c"), type: "daysOfWeek", config: [days: cur.days]]
                    String pName = "b${i}"
                    branches << [port: pName, label: (i == 0 ? "IF" : "ELSE-IF #${i}"), operator: "all", conditions: bConds]
                    String actId = nextId("act")
                    nodes << [id: actId, kind: "action", type: "controlThermostat", label: "${cur.period} Setpoints", config: cur.actCfg]
                    edges << [from: decId, to: actId, port: pName]
                }
                Map lastP = scheduledPeriods[scheduledPeriods.size() - 1]
                String elseActId = nextId("act")
                nodes << [id: elseActId, kind: "action", type: "controlThermostat", label: "${lastP.period} Setpoints", config: lastP.actCfg]
                nodes << [id: decId, kind: "decision", type: "ifElse", label: "Active Startup Period", config: [hasElse: true, branches: branches]]
                edges << [from: bootTrigId, to: decId, port: "next"]
                edges << [from: decId, to: elseActId, port: "else"]
            }
        }
    }

    reqConds << [id: "req_therm_hold", type: "variable", config: [scope: "local", varName: "thermostatHold", operator: "eq", compareSource: "constant", value: "false"]]
    List<String> loggingList = brParseBool(valMap.logging, false) ? ["events", "triggers", "actions"] : ["triggers", "actions"]
    Map flowDoc = [
        version           : 1,
        origin            : "Import from Thermostat Scheduler",
        retriggerMode     : "parallel",
        logging           : loggingList,
        localVariables    : tsLocalVars,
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
        success         : true,
        sourceAppId     : sourceAppId,
        name            : cleanName,
        document        : flowDoc,
        deviceLabels    : devLabels,
        warnings        : warnings,
        forceStartPaused: holdWasActive
    ]
}
