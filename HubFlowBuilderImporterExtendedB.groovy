library(
    name: "HubFlowBuilderImporterExtendedB",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Rule Importers for Room Lighting, Rule Machine Legacy (3.x / 4.x), Thermostat Controller, webCoRE Pistons, and Zone Motion Controllers."
)

// ============================================================================
// 6. ROOM LIGHTING IMPORTER (Native — Room Lights)
// ============================================================================

Map translateRoomLightingStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = cleanImportedRuleLabel(valMap.appLabel ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Room Lighting #${sourceAppId}")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    int meterMs = brParseInt(valMap.metering ?: valMap.meterDelay, 0)
    Double transSec = brParseDouble(valMap.transitionTime ?: valMap.fadeTime)

    // Collect controlled Room Lighting devices
    Set<Long> targetDevSet = new LinkedHashSet<Long>()
    (devIdsMap["devices"] ?: devIdsMap["lights"] ?: devIdsMap["roomDevices"] ?: []).each { targetDevSet.add(it) }
    valMap.keySet().each { String k ->
        def m = (k =~ /^(?:act|lvl|level|ct|sw|off)_(\d+)(?:_.*)?$/)
        if (m.find()) targetDevSet.add(m.group(1).toLong())
    }
    if (stMap.deviceTable instanceof Map) {
        ((Map) stMap.deviceTable).keySet().each { def dk ->
            if (dk != null && dk.toString().isLong()) targetDevSet.add(dk.toString().toLong())
        }
    }
    List<Long> roomDevs = new ArrayList<Long>(targetDevSet)
    if (roomDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Room Lighting '${cleanName}' (#${sourceAppId}) has no controlled devices selected."]
    }

    // Helper to build activation actions for a given mode/period suffix ("" for default/all)
    Closure<List<Map>> buildPeriodActions = { String sfx ->
        List<Map> pActs = []
        List<Long> plainOn = []
        List<Long> plainOff = []
        roomDevs.each { Long dId ->
            String ds = dId.toString()
            Boolean doAct = brParseBool(valMap["act_${ds}${sfx}"] != null ? valMap["act_${ds}${sfx}"] : valMap["act_${ds}"], true)
            if (!doAct) return
            String swState = (valMap["sw_${ds}${sfx}"] ?: valMap["sw_${ds}"] ?: "on").toString().toLowerCase()
            if (swState == "off") {
                plainOff << dId
                return
            }
            Integer lvl = (valMap["lvl_${ds}${sfx}"] ?: valMap["lvl_${ds}"] ?: valMap["level_${ds}${sfx}"]) != null ? brParseInt(valMap["lvl_${ds}${sfx}"] ?: valMap["lvl_${ds}"] ?: valMap["level_${ds}${sfx}"], -1) : -1
            Integer ct = (valMap["ct_${ds}${sfx}"] ?: valMap["ct_${ds}"]) != null ? brParseInt(valMap["ct_${ds}${sfx}"] ?: valMap["ct_${ds}"], -1) : -1
            Integer hue = (valMap["hue_${ds}${sfx}"] ?: valMap["hue_${ds}"]) != null ? brParseInt(valMap["hue_${ds}${sfx}"] ?: valMap["hue_${ds}"], -1) : -1
            Integer sat = (valMap["sat_${ds}${sfx}"] ?: valMap["sat_${ds}"]) != null ? brParseInt(valMap["sat_${ds}${sfx}"] ?: valMap["sat_${ds}"], 100) : 100
            if (hue >= 0) {
                Map cCfg = [deviceIds: [dId], mode: "custom", hue: hue, saturation: sat, level: (lvl >= 0 ? lvl : 100)]
                if (meterMs > 0) cCfg.meteringMs = meterMs
                pActs << [kind: "action", type: "setColor", label: "Color: ${brSummarizeDevs([dId], devLabels)}", config: cCfg]
            } else if (ct >= 1500) {
                Map ctCfg = [deviceIds: [dId], colorTemperature: ct]
                if (lvl >= 0) ctCfg.level = lvl
                if (transSec != null && transSec > 0d) ctCfg.duration = transSec
                if (meterMs > 0) ctCfg.meteringMs = meterMs
                pActs << [kind: "action", type: "setColorTemperature", label: "CT ${ct}K: ${brSummarizeDevs([dId], devLabels)}", config: ctCfg]
            } else if (lvl >= 0) {
                Map lCfg = [deviceIds: [dId], level: lvl]
                if (transSec != null && transSec > 0d) lCfg.duration = transSec
                if (meterMs > 0) lCfg.meteringMs = meterMs
                pActs << [kind: "action", type: "setLevel", label: "Dim ${lvl}%: ${brSummarizeDevs([dId], devLabels)}", config: lCfg]
            } else {
                plainOn << dId
            }
        }
        if (!plainOn.isEmpty()) {
            Map onCfg = [deviceIds: plainOn]
            if (meterMs > 0) onCfg.meteringMs = meterMs
            pActs.add(0, [kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(plainOn, devLabels)}", config: onCfg])
        }
        if (!plainOff.isEmpty()) {
            Map offCfg = [deviceIds: plainOff]
            if (meterMs > 0) offCfg.meteringMs = meterMs
            pActs << [kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(plainOff, devLabels)}", config: offCfg]
        }
        if (pActs.isEmpty()) {
            Map fallbackCfg = [deviceIds: roomDevs]
            if (valMap.defaultLevel != null) {
                fallbackCfg.level = brParseInt(valMap.defaultLevel, 100)
                if (meterMs > 0) fallbackCfg.meteringMs = meterMs
                pActs << [kind: "action", type: "setLevel", label: "Activate Room (${fallbackCfg.level}%)", config: fallbackCfg]
            } else {
                if (meterMs > 0) fallbackCfg.meteringMs = meterMs
                pActs << [kind: "action", type: "turnOn", label: "Activate Room: ${brSummarizeDevs(roomDevs, devLabels)}", config: fallbackCfg]
            }
        }
        return pActs
    }

    // Means to Activate -> Triggers
    List<Map> actTrigs = []
    List<Long> motionAct = devIdsMap["motionSensors"] ?: devIdsMap["actMotion"] ?: devIdsMap["motion"] ?: []
    List<Long> contactAct = devIdsMap["contactSensors"] ?: devIdsMap["actContact"] ?: devIdsMap["contact"] ?: []
    List<Long> switchAct = new ArrayList<Long>(devIdsMap["switchesOn"] ?: devIdsMap["actSwitch"] ?: devIdsMap["activatorDevice"] ?: devIdsMap["actDev"] ?: [])
    List<Long> btnAct = devIdsMap["actButton"] ?: devIdsMap["buttonPush"] ?: devIdsMap["button"] ?: []
    List<Long> presAct = devIdsMap["actPresence"] ?: devIdsMap["presence"] ?: []

    Long rlChildActId = extcExtractChildDeviceId(statusData, devLabels)
    if (rlChildActId != null && devLabels.containsKey(rlChildActId) && !switchAct.contains(rlChildActId)) {
        switchAct << rlChildActId
    }
    String configuredActName = (valMap.actName ?: valMap.activatorName ?: "").toString().trim()
    Boolean wantsActivator = !configuredActName.isEmpty() || brParseBool(valMap.createActivator ?: valMap.useActivator, false)
    if (switchAct.isEmpty() && wantsActivator) {
        String lookupNm = configuredActName ?: "${cleanName} Activator"
        try {
            getAuthorizedDeviceMap().each { Long dId, def d ->
                String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString().trim()
                if (switchAct.isEmpty() && !roomDevs.contains(dId) && dn.equalsIgnoreCase(lookupNm)) {
                    switchAct << dId
                    devLabels[dId] = dn
                }
            }
        } catch (Exception ignored) {}
        if (switchAct.isEmpty() && statusData?._allowCreateVirtual == true) {
            def virtRl = ensureImportedVirtualDevice("Virtual Switch", "roomlight_${sourceAppId}", lookupNm)
            if (virtRl != null && virtRl.id != null) {
                Long vid = virtRl.id as Long
                switchAct << vid
                devLabels[vid] = (virtRl.displayName ?: virtRl.label ?: lookupNm).toString()
            }
        }
    }

    if (!motionAct.isEmpty()) actTrigs << [id: nextId("trig"), kind: "trigger", type: "motion", label: "Motion Active: ${brSummarizeDevs(motionAct, devLabels)}", config: [deviceIds: motionAct, event: "active", matchMode: "any", staysSeconds: 0]]
    if (!contactAct.isEmpty()) actTrigs << [id: nextId("trig"), kind: "trigger", type: "contact", label: "Contact Open: ${brSummarizeDevs(contactAct, devLabels)}", config: [deviceIds: contactAct, event: "open", matchMode: "any", staysSeconds: 0]]
    if (!switchAct.isEmpty()) actTrigs << [id: nextId("trig"), kind: "trigger", type: "switch", label: "Activator On: ${brSummarizeDevs(switchAct, devLabels)}", config: [deviceIds: switchAct, event: "on", matchMode: "any", staysSeconds: 0]]
    if (!btnAct.isEmpty()) actTrigs << [id: nextId("trig"), kind: "trigger", type: "button", label: "Button Pushed: ${brSummarizeDevs(btnAct, devLabels)}", config: [deviceIds: btnAct, event: "pushed", buttonNumber: brParseInt(valMap.actBtnNum ?: valMap.buttonNumber, 1)]]
    if (!presAct.isEmpty()) actTrigs << [id: nextId("trig"), kind: "trigger", type: "presence", label: "Arrived: ${brSummarizeDevs(presAct, devLabels)}", config: [deviceIds: presAct, event: "present", matchMode: "any", staysSeconds: 0]]

    Map actModes = brExtractModesConfig(valMap.actModes)
    if (actModes != null) actTrigs << [id: nextId("trig"), kind: "trigger", type: "systemMode", label: "Mode Changed", config: actModes]
    if (valMap.actTime != null) {
        String hm = brNormalizeHHmm(valMap.actTime, "18:00")
        actTrigs << [id: nextId("trig"), kind: "trigger", type: "timeOfDay", label: "At ${hm}", config: [time: hm]]
    }
    if (brParseBool(valMap.actSunset, false)) actTrigs << [id: nextId("trig"), kind: "trigger", type: "sunriseSunset", label: "At Sunset", config: [anchor: "sunset", offsetMinutes: brParseInt(valMap.actSunsetOffset, 0)]]
    if (brParseBool(valMap.actSunrise, false)) actTrigs << [id: nextId("trig"), kind: "trigger", type: "sunriseSunset", label: "At Sunrise", config: [anchor: "sunrise", offsetMinutes: brParseInt(valMap.actSunriseOffset, 0)]]

    if (actTrigs.isEmpty() && wantsActivator) {
        actTrigs << [id: nextId("trig"), kind: "trigger", type: "systemStart", label: "Activator Preview (${configuredActName ?: cleanName})", disabled: true, config: [:]]
    }
    if (actTrigs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Room Lighting '${cleanName}' (#${sourceAppId}) has no Means to Activate configured."]
    }
    nodes.addAll(actTrigs)

    // Detect per-mode activation table if configured
    Set<String> modeKeys = new LinkedHashSet<String>()
    valMap.keySet().each { String k ->
        def mm = (k =~ /^(?:lvl|ct|hue|sw)_\d+_(.+)$/)
        if (mm.find()) modeKeys.add(mm.group(1))
    }

    String postActivateTailId = null
    String postActivatePort = "next"

    if (!modeKeys.isEmpty()) {
        String decId = nextId("dec")
        String mrgId = nextId("mrg")
        List<Map> branches = []
        int bIdx = 0
        modeKeys.each { String mk ->
            Map mCfg = brExtractModesConfig([mk])
            if (mCfg == null) return
            String pName = "b${bIdx++}"
            branches << [port: pName, label: "Mode ${mk}", operator: "all", conditions: [[id: nextId("c"), type: "systemMode", config: mCfg]]]
            List<Map> mActs = buildPeriodActions("_${mk}")
            String prevM = decId
            String prevMPort = pName
            mActs.each { Map ma ->
                ma.id = nextId("act")
                nodes << ma
                edges << [from: prevM, to: (ma.id as String), port: prevMPort]
                prevM = ma.id as String
                prevMPort = "next"
            }
            edges << [from: prevM, to: mrgId, port: prevMPort]
        }
        if (!branches.isEmpty()) {
            nodes << [id: decId, kind: "decision", type: "ifElse", label: "Per-Mode Preset", config: [hasElse: true, branches: branches]]
            actTrigs.each { Map tn -> edges << [from: (tn.id as String), to: decId, port: "next"] }
            List<Map> defActs = buildPeriodActions("")
            String prevD = decId
            String prevDPort = "else"
            defActs.each { Map da ->
                da.id = nextId("act")
                nodes << da
                edges << [from: prevD, to: (da.id as String), port: prevDPort]
                prevD = da.id as String
                prevDPort = "next"
            }
            nodes << [id: mrgId, kind: "merge", type: "merge", label: "Activated", config: [:]]
            edges << [from: prevD, to: mrgId, port: prevDPort]
            postActivateTailId = mrgId
            postActivatePort = "next"
        }
    }

    if (postActivateTailId == null) {
        List<Map> baseActs = buildPeriodActions("")
        baseActs.eachWithIndex { Map ba, int idx ->
            ba.id = nextId("act")
            nodes << ba
            if (idx == 0) actTrigs.each { Map tn -> edges << [from: (tn.id as String), to: (ba.id as String), port: "next"] }
            else edges << [from: postActivateTailId, to: (ba.id as String), port: "next"]
            postActivateTailId = ba.id as String
        }
    }

    // Means to Turn Off (inactivity wait / timer + direct off triggers)
    List<Long> offDevs = roomDevs.findAll { Long dId -> brParseBool(valMap["off_${dId}"], true) }
    if (offDevs.isEmpty()) offDevs = roomDevs
    Map offActCfg = [deviceIds: offDevs]
    if (meterMs > 0) offActCfg.meteringMs = meterMs

    List<Long> motionOff = devIdsMap["offMotion"] ?: motionAct
    int offStaySec = (brParseInt(valMap.staysMinutes ?: valMap.offMinutes ?: valMap.motionOffMinutes, (!motionOff.isEmpty() ? 5 : 0)) * 60) + brParseInt(valMap.offSeconds, 0)
    int timerOffMin = brParseInt(valMap.offTimerMinutes ?: valMap.timerMinutes, 0)

    if (!motionOff.isEmpty() && offStaySec > 0) {
        String wId = nextId("wait")
        String oId = nextId("act")
        nodes << [id: wId, kind: "wait", type: "waitForConditions", label: "Wait Motion Inactive (${formatDurationCompact(offStaySec)})", config: [operator: "all", staysSeconds: offStaySec, timeoutSeconds: 0, conditions: [[id: nextId("wc"), type: "motion", config: [deviceIds: motionOff, state: "inactive", matchMode: "all"]]]]]
        nodes << [id: oId, kind: "action", type: "turnOff", label: "Turn Off Room: ${brSummarizeDevs(offDevs, devLabels)}", config: offActCfg]
        edges << [from: postActivateTailId, to: wId, port: postActivatePort]
        edges << [from: wId, to: oId, port: "next"]
    } else if (timerOffMin > 0) {
        String dId = nextId("wait")
        String oId = nextId("act")
        nodes << [id: dId, kind: "wait", type: "delay", label: "Delay ${timerOffMin}m", config: [hours: 0, minutes: timerOffMin, seconds: 0]]
        nodes << [id: oId, kind: "action", type: "turnOff", label: "Turn Off Room: ${brSummarizeDevs(offDevs, devLabels)}", config: offActCfg]
        edges << [from: postActivateTailId, to: dId, port: postActivatePort]
        edges << [from: dId, to: oId, port: "next"]
    }

    List<Long> offSwitches = devIdsMap["offSwitch"] ?: devIdsMap["switchesOff"] ?: switchAct
    if (!offSwitches.isEmpty()) {
        String otId = nextId("trig")
        String oaId = nextId("act")
        nodes << [id: otId, kind: "trigger", type: "switch", label: "Switch Off: ${brSummarizeDevs(offSwitches, devLabels)}", config: [deviceIds: offSwitches, event: "off", matchMode: "any", staysSeconds: 0]]
        nodes << [id: oaId, kind: "action", type: "turnOff", label: "Turn Off Room", config: offActCfg]
        edges << [from: otId, to: oaId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    List<Long> luxSens = devIdsMap["luxSensors"] ?: devIdsMap["illuminance"] ?: []
    if (!luxSens.isEmpty() && valMap.luxLevel != null) {
        reqConds << [id: nextId("rc"), type: "illuminance", config: [deviceIds: luxSens, operator: "lte", value: brParseInt(valMap.luxLevel, 50), matchMode: "any"]]
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Room Lighting",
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
// 7. RULE MACHINE LEGACY IMPORTER (Native — Rule-4.1 / Rule-4.0 / Rule-3.0)
// ============================================================================

Map translateRuleMachineLegacyStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = new LinkedHashMap<String, Object>((Map<String, Object>) ex.valMap)
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = new LinkedHashMap<String, Object>((Map<String, Object>) ex.stMap)

    // Normalize legacy RM 4.x / 3.x action method names into RM 5.1 canonical method names
    Map<String, String> legacyMethodAliases = [
        "ifThenAct"      : "getIfThen",
        "elseIfAct"      : "getElseIf",
        "elseAct"        : "getElse",
        "endIfAct"       : "getEndIf",
        "repeatActs"     : "getRepeatActs",
        "endRepAct"      : "getEndRep",
        "stopRepeatActs" : "getStopRepeat",
        "delayActs"      : "getDelayedActs",
        "waitEvents"     : "getWaitEvents",
        "waitConds"      : "getWaitCond",
        "runRuleAct"     : "getRunActions",
        "pauseRuleAct"   : "getPauseRules",
        "resumeRuleAct"  : "getResumeRules",
        "cancelRuleAct"  : "getCancelRules",
        "exitRuleAct"    : "getExitRule",
        "pingAct"        : "getPing",
        "adjustCTAct"    : "getAdjustCT",
        "setColorTempAct": "getSetColorTemp",
        "fadeDimmerAct"  : "getFadeDimmer",
        "adjustDimmerAct": "getAdjustDimmer",
        "captureAct"     : "getCapture",
        "restoreAct"     : "getRestore",
        "customAct"      : "getCustomAction",
        "setVarAct"      : "getSetVariable",
        "setPBAct"       : "getSetPrivateBoolean",
        "httpAct"        : "getHttpRequest",
        "writeFileAct"   : "getWriteFile"
    ]

    if (stMap.actions instanceof Map) {
        Map normActions = new LinkedHashMap()
        ((Map) stMap.actions).each { def k, def v ->
            if (v instanceof Map) {
                Map mv = new LinkedHashMap((Map) v)
                String rawM = (mv.method ?: "").toString()
                if (legacyMethodAliases.containsKey(rawM)) mv.method = legacyMethodAliases[rawM]
                normActions[k.toString()] = mv
            } else {
                normActions[k.toString()] = v
            }
        }
        stMap.actions = normActions
    }

    // Handle RM 3.0 True/False action lists if actionList is absent
    if (!(stMap.actionList instanceof List) && (stMap.actionListTrue instanceof List || stMap.actionListFalse instanceof List)) {
        String cleanName = cleanImportedRuleLabel(valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Rule Legacy #${sourceAppId}")
        List<String> warnings = []
        int seq = 0
        Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

        Map stTrue = new LinkedHashMap(stMap)
        stTrue.actionList = (stMap.actionListTrue instanceof List) ? stMap.actionListTrue : []
        stTrue.actions = (stMap.actionsTrue instanceof Map) ? stMap.actionsTrue : (stMap.actions ?: [:])
        Map trueSub = rm51CompileActionListSubgraph(valMap, devIdsMap, devLabels, stTrue, nextId, warnings, cleanName)

        Map stFalse = new LinkedHashMap(stMap)
        stFalse.actionList = (stMap.actionListFalse instanceof List) ? stMap.actionListFalse : []
        stFalse.actions = (stMap.actionsFalse instanceof Map) ? stMap.actionsFalse : (stMap.actions ?: [:])
        Map falseSub = rm51CompileActionListSubgraph(valMap, devIdsMap, devLabels, stFalse, nextId, warnings, cleanName)

        if (trueSub.entryId == null && falseSub.entryId == null) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Legacy Rule '${cleanName}' (#${sourceAppId}) has no actions configured."]
        }

        List<Map> nodes = []
        List<Map> edges = []
        Map evalGrp = rm51ParseEvalConditionGroup((stMap.eval instanceof Collection ? (Collection) stMap.eval : []), "1", valMap, devIdsMap, stMap, nextId, warnings)
        String decId = nextId("dec")
        Map br0 = [port: "b0", label: "Rule True", operator: (evalGrp.operator ?: "all"), conditions: (evalGrp.conditions ?: [])]
        if (evalGrp.groups) br0.groups = evalGrp.groups
        nodes << [id: decId, kind: "decision", type: "ifElse", label: "Rule Condition", config: [hasElse: (falseSub.entryId != null), branches: [br0]]]
        nodes.addAll((List<Map>) trueSub.nodes)
        edges.addAll((List<Map>) trueSub.edges)
        nodes.addAll((List<Map>) falseSub.nodes)
        edges.addAll((List<Map>) falseSub.edges)
        if (trueSub.entryId != null) edges << [from: decId, to: (trueSub.entryId as String), port: "b0"]
        if (falseSub.entryId != null) edges << [from: decId, to: (falseSub.entryId as String), port: "else"]

        // Triggers from tCapab1..N or rDev_1..N
        int tCnt = 0
        for (int ti = 1; ti <= 20; ti++) {
            Map tn = rm51BuildTriggerNode(ti.toString(), valMap, devIdsMap, devLabels, nextId, warnings, cleanName)
            if (tn != null) {
                nodes << tn
                edges << [from: (tn.id as String), to: decId, port: "next"]
                tCnt++
            }
        }
        if (tCnt == 0) {
            String phId = nextId("trig")
            nodes << [id: phId, kind: "trigger", type: "systemStart", label: "Legacy Rule Entry", disabled: true, config: [:]]
            edges << [from: phId, to: decId, port: "next"]
        }

        Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
        List<Map> reqConds = (List<Map>) rest.conditions
        return [
            success     : true,
            sourceAppId : sourceAppId,
            name        : cleanName,
            document    : [
                version           : 1,
                origin            : "Import from Rule Machine Legacy",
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

    // Delegate RM 4.0 / 4.1 directly to the RM 5.1 compiler with patched statusData
    Map patchedStatus = new LinkedHashMap(statusData)
    Map patchedInst = new LinkedHashMap(instApp)
    patchedInst.name = "Rule-5.1"
    patchedStatus.installedApp = patchedInst
    Map res = translateRuleMachine51StatusToFlow(patchedStatus)
    if (res.success == true && res.document instanceof Map) {
        ((Map) res.document).origin = "Import from Rule Machine Legacy"
    }
    return res
}
''' + "\n" + '''
// ============================================================================
// 8. THERMOSTAT CONTROLLER IMPORTER (Native — Thermostat Controller 2.0)
// ============================================================================

Map translateThermostatControllerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    String cleanName = cleanImportedRuleLabel(valMap.origLabel ?: valMap.customLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Thermostat Controller #${sourceAppId}")

    List<Long> thermDevs = devIdsMap["thermostat"] ?: devIdsMap["thermostats"] ?: devIdsMap["tStat"] ?: devIdsMap["controlledThermostat"] ?: []
    List<Long> sensorDevs = devIdsMap["tempSensors"] ?: devIdsMap["sensors"] ?: devIdsMap["remoteSensors"] ?: devIdsMap["temperatureSensors"] ?: []

    if (thermDevs.isEmpty() || sensorDevs.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Thermostat Controller '${cleanName}' (#${sourceAppId}) requires both a controlled thermostat and remote temperature sensor(s)."]
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    Double heatSp = brParseDouble(valMap.heatingSetpoint ?: valMap.heatSetpoint ?: valMap.targetHeat)
    Double coolSp = brParseDouble(valMap.coolingSetpoint ?: valMap.coolSetpoint ?: valMap.targetCool)
    Double offset = brParseDouble(valMap.offset ?: valMap.sensorOffset ?: valMap.calibrationOffset) ?: 0.0d
    String tMode = (valMap.thermostatMode ?: valMap.mode ?: "").toString().trim().toLowerCase()
    String fMode = (valMap.fanMode ?: "").toString().trim().toLowerCase()

    if (heatSp == null && coolSp == null) heatSp = 21.0d

    // Detect or auto-create Virtual Thermostat wrapper device on import
    Long wrapperId = extcExtractChildDeviceId(statusData, devLabels)
    if (wrapperId != null && (!devLabels.containsKey(wrapperId) || thermDevs.contains(wrapperId))) {
        wrapperId = null
    }
    String wrapperLabel = "${cleanName} Controller"
    if (wrapperId == null) {
        try {
            getAuthorizedDeviceMap().each { Long dId, def d ->
                String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString().trim()
                if (wrapperId == null && !thermDevs.contains(dId) && (dn.equalsIgnoreCase(wrapperLabel) || dn.equalsIgnoreCase(cleanName))) {
                    wrapperId = dId
                    devLabels[dId] = dn
                }
            }
        } catch (Exception ignored) {}
    }
    if (wrapperId == null && statusData?._allowCreateVirtual == true) {
        def virtTherm = ensureImportedVirtualDevice("Virtual Thermostat", "tstatctrl_${sourceAppId}", wrapperLabel)
        if (virtTherm != null && virtTherm.id != null) {
            wrapperId = virtTherm.id as Long
            devLabels[wrapperId] = (virtTherm.displayName ?: virtTherm.label ?: wrapperLabel).toString()
            try {
                if (heatSp != null && virtTherm.hasCommand("setHeatingSetpoint")) virtTherm.setHeatingSetpoint(heatSp)
                if (coolSp != null && virtTherm.hasCommand("setCoolingSetpoint")) virtTherm.setCoolingSetpoint(coolSp)
                if (tMode && virtTherm.hasCommand("setThermostatMode")) virtTherm.setThermostatMode(tMode)
                if (fMode && virtTherm.hasCommand("setThermostatFanMode")) virtTherm.setThermostatFanMode(fMode)
            } catch (Exception ignored) {}
        }
    }

    String tSensId = nextId("trig")
    String tPerId = nextId("trig")
    String tBootId = nextId("trig")
    String syncActId = nextId("act")

    nodes << [id: tSensId, kind: "trigger", type: "temperature", label: "Sensor Temp Changed: ${brSummarizeDevs(sensorDevs, devLabels)}", config: [deviceIds: sensorDevs, operator: "changes", value: 0, crossingOnly: false]]
    nodes << [id: tPerId, kind: "trigger", type: "periodic", label: "Periodic Calibration (15m)", config: [mode: "interval", everyValue: 15, everyUnit: "minutes"]]
    nodes << [id: tBootId, kind: "trigger", type: "systemStart", label: "System Start Sync", config: [:]]

    Map syncCfg = [
        deviceIds      : thermDevs,
        sensorDeviceIds: sensorDevs,
        sensorOffset   : offset
    ]
    if (wrapperId != null) syncCfg.wrapperDeviceId = wrapperId
    if (heatSp != null) syncCfg.targetHeatingSetpoint = heatSp
    if (coolSp != null) syncCfg.targetCoolingSetpoint = coolSp
    if (tMode) syncCfg.thermostatMode = tMode
    if (fMode) syncCfg.fanMode = fMode

    nodes << [id: syncActId, kind: "action", type: "syncThermostatSensors", label: "Sync ${brSummarizeDevs(thermDevs, devLabels)} from Sensors", config: syncCfg]
    edges << [from: tSensId, to: syncActId, port: "next"]
    edges << [from: tPerId, to: syncActId, port: "next"]
    edges << [from: tBootId, to: syncActId, port: "next"]
    if (wrapperId != null) {
        String tWrapModeId = nextId("trig")
        nodes << [id: tWrapModeId, kind: "trigger", type: "thermostatMode", label: "Controller Mode Changed: ${devLabels[wrapperId] ?: wrapperLabel}", config: [deviceIds: [wrapperId], event: "changes", matchMode: "any", staysSeconds: 0]]
        edges << [from: tWrapModeId, to: syncActId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)
    List<Long> freeSw = devIdsMap["freeSwitch"] ?: devIdsMap["disableSwitch"] ?: []
    if (!freeSw.isEmpty()) {
        reqConds << [id: nextId("rc"), type: "switch", config: [deviceIds: freeSw, state: "off", matchMode: "all"]]
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Thermostat Controller",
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
// 9. WEBCORE PISTON IMPORTER (Native / Community — webCoRE Piston)
// ============================================================================

Map translateWebCoreStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = cleanImportedRuleLabel(valMap.name ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "webCoRE Piston #${sourceAppId}")

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    // Resolve webCoRE ":devId:" references against devIdsMap
    Closure<List<Long>> resolveWcDevs = { def rawDevs ->
        List<Long> out = []
        if (rawDevs instanceof Collection) {
            ((Collection) rawDevs).each { def item ->
                String s = (item ?: "").toString().trim()
                if (s.isLong()) out << s.toLong()
                else if (devIdsMap.containsKey(s)) out.addAll(devIdsMap[s])
                else {
                    def m = (s =~ /(\d+)/)
                    if (m.find() && devIdsMap.containsKey("dev:${m.group(1)}")) out.addAll(devIdsMap["dev:${m.group(1)}"])
                }
            }
        }
        return out.unique()
    }

    Map pistonObj = (stMap.piston instanceof Map) ? new LinkedHashMap((Map) stMap.piston) : [:]
    List rawStmts = (pistonObj.s instanceof List) ? (List) pistonObj.s : ((pistonObj.statements instanceof List) ? (List) pistonObj.statements : [])

    // Decompress Base64 + GZIP binary piston chunks (state.bin / piston.bin / chunk:*) when plain JSON statements are absent
    if (rawStmts.isEmpty()) {
        try {
            StringBuilder b64Buf = new StringBuilder()
            if (pistonObj.bin) {
                b64Buf.append(pistonObj.bin.toString().trim())
            } else if (stMap.bin) {
                b64Buf.append(stMap.bin.toString().trim())
            } else {
                List<String> chunkKeys = stMap.keySet().findAll { it != null && it.toString().startsWith("chunk:") }.collect { it.toString() }.sort { String a, String b ->
                    brParseInt(a.replace("chunk:", ""), 0) <=> brParseInt(b.replace("chunk:", ""), 0)
                }
                chunkKeys.each { String ck ->
                    if (stMap[ck] != null) b64Buf.append(stMap[ck].toString().trim())
                }
            }
            String rawB64 = b64Buf.toString().replaceAll(/\s+/, "")
            if (rawB64.length() > 16) {
                String stdB64 = rawB64.replace('-', '+').replace('_', '/')
                int rem = stdB64.length() % 4
                if (rem > 0) stdB64 = stdB64 + ("=" * (4 - rem))
                byte[] compBytes = stdB64.decodeBase64()
                byte[] uncompBytes = ((compBytes.length >= 2 && (compBytes[0] & 0xFF) == 0x1F && (compBytes[1] & 0xFF) == 0x8B)
                    ? gzipDecompress(compBytes)
                    : compBytes)
                String jsonTxt = new String(uncompBytes, "UTF-8").trim()
                if (jsonTxt.startsWith("{")) {
                    def parsedBin = new JsonSlurper().parseText(jsonTxt)
                    if (parsedBin instanceof Map) {
                        Map pm = (Map) parsedBin
                        List recStmts = (pm.s instanceof List) ? (List) pm.s : ((pm.statements instanceof List) ? (List) pm.statements : ((pm.piston instanceof Map && ((Map) pm.piston).s instanceof List) ? (List) ((Map) pm.piston).s : []))
                        if (!recStmts.isEmpty()) rawStmts = recStmts
                    }
                }
            }
        } catch (Exception e) {
            debugLog("webCoRE state.bin decode skipped: ${e.message}")
        }
    }

    List<Map> trigNodes = []
    List<Map> topNodes = []
    List<Map> topEdges = []
    String entryId = null
    List<Map> curTails = []

    Closure connectWcStep = { Map stp ->
        if (!stp.id) stp.id = nextId(stp.kind == "wait" ? "wait" : (stp.kind == "decision" ? "dec" : "act"))
        topNodes << stp
        if (entryId == null && curTails.isEmpty()) entryId = stp.id as String
        else curTails.each { Map t -> topEdges << [from: (t.id as String), to: (stp.id as String), port: (t.port as String)] }
        curTails = [[id: (stp.id as String), port: "next"]]
    }

    Closure compileWcTasks = { List tasks, List<Long> stmtDevs ->
        tasks.each { def tkObj ->
            if (!(tkObj instanceof Map)) return
            Map tk = (Map) tkObj
            String cmd = (tk.c ?: tk.command ?: "").toString().trim()
            String cmdLow = cmd.toLowerCase()
            List pList = (tk.p instanceof List) ? (List) tk.p : []
            String p0 = (!pList.isEmpty() && pList[0] instanceof Map) ? (pList[0].v ?: "").toString() : (!pList.isEmpty() ? pList[0].toString() : "")

            if (cmdLow == "wait") {
                int wSec = Math.max(brParseInt(p0, 5), 1)
                connectWcStep([kind: "wait", type: "delay", label: "Wait ${formatDurationCompact(wSec)}", config: [hours: (int) (wSec / 3600), minutes: (int) ((wSec % 3600) / 60), seconds: (wSec % 60)]])
            } else if (cmdLow in ["on", "turnon"] && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "turnOn", label: "Turn On: ${brSummarizeDevs(stmtDevs, devLabels)}", config: [deviceIds: stmtDevs]])
            } else if (cmdLow in ["off", "turnoff"] && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "turnOff", label: "Turn Off: ${brSummarizeDevs(stmtDevs, devLabels)}", config: [deviceIds: stmtDevs]])
            } else if (cmdLow == "toggle" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "toggle", label: "Toggle: ${brSummarizeDevs(stmtDevs, devLabels)}", config: [deviceIds: stmtDevs]])
            } else if (cmdLow == "setlevel" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "setLevel", label: "Set Level ${brParseInt(p0, 100)}%", config: [deviceIds: stmtDevs, level: brParseInt(p0, 100)]])
            } else if (cmdLow == "setcolortemperature" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "setColorTemperature", label: "Set CT ${brParseInt(p0, 2700)}K", config: [deviceIds: stmtDevs, colorTemperature: brParseInt(p0, 2700)]])
            } else if (cmdLow == "lock" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "lock", label: "Lock", config: [deviceIds: stmtDevs]])
            } else if (cmdLow == "unlock" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "unlock", label: "Unlock", config: [deviceIds: stmtDevs]])
            } else if (cmdLow.contains("notification") && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "sendNotification", label: "Push Notification", config: [deviceIds: stmtDevs, message: (p0 ?: cleanName)]])
            } else if (cmdLow == "speak" && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "speak", label: "Speak", config: [deviceIds: stmtDevs, message: (p0 ?: cleanName)]])
            } else if (cmdLow == "log") {
                connectWcStep([kind: "action", type: "logMessage", label: "Piston Log", config: [level: "info", message: (p0 ?: cleanName)]])
            } else if (cmd && !stmtDevs.isEmpty()) {
                connectWcStep([kind: "action", type: "customCommand", label: "Piston: ${cmd}()", config: [deviceIds: stmtDevs, command: cmd, parameters: (p0 ? [[type: "STRING", value: p0]] : [])]])
            }
        }
    }

    Closure walkWcStatements
    walkWcStatements = { List stmts ->
        stmts.each { def stObj ->
            if (!(stObj instanceof Map)) return
            Map st = (Map) stObj
            String sType = (st.t ?: st.type ?: "").toString().toLowerCase()
            if (sType == "action") {
                List<Long> dIds = resolveWcDevs(st.d ?: st.devices)
                List ks = (st.k instanceof List) ? (List) st.k : ((st.tasks instanceof List) ? (List) st.tasks : [])
                compileWcTasks(ks, dIds)
            } else if (sType == "every") {
                int evVal = Math.max(brParseInt(st.v ?: st.interval, 15), 1)
                String evU = (st.u ?: st.unit ?: "minutes").toString().toLowerCase()
                String pUnit = evU.contains("sec") ? "seconds" : (evU.contains("hour") ? "hours" : (evU.contains("day") ? "days" : "minutes"))
                trigNodes << [id: nextId("trig"), kind: "trigger", type: "periodic", label: "Every ${evVal} ${pUnit}", config: [mode: "interval", everyValue: evVal, everyUnit: pUnit]]
                if (st.s instanceof List) walkWcStatements((List) st.s)
            } else if (sType in ["if", "on"]) {
                List rawConds = (st.c instanceof List) ? (List) st.c : ((st.conditions instanceof List) ? (List) st.conditions : [])
                List<Map> builtConds = []
                rawConds.each { def rc ->
                    if (!(rc instanceof Map)) return
                    List<Long> cdIds = resolveWcDevs(rc.d ?: rc.devices)
                    String attr = (rc.a ?: rc.attribute ?: "switch").toString().toLowerCase()
                    String val = (rc.v ?: rc.value ?: "on").toString().toLowerCase()
                    if (!cdIds.isEmpty()) {
                        String mappedTp = (attr in BINARY_DEVICE_TYPES) ? attr : (attr in NUMERIC_DEVICE_TYPES ? attr : "switch")
                        if (mappedTp in NUMERIC_DEVICE_TYPES) {
                            Double nv = brParseDouble(val) ?: 0d
                            trigNodes << [id: nextId("trig"), kind: "trigger", type: mappedTp, label: "${mappedTp.capitalize()}: ${brSummarizeDevs(cdIds, devLabels)}", config: [deviceIds: cdIds, operator: "lte", value: nv, crossingOnly: true]]
                            builtConds << [id: nextId("c"), type: mappedTp, config: [deviceIds: cdIds, operator: "lte", value: nv, matchMode: "any"]]
                        } else {
                            trigNodes << [id: nextId("trig"), kind: "trigger", type: mappedTp, label: "${mappedTp.capitalize()} ${val}", config: [deviceIds: cdIds, event: val, matchMode: "any", staysSeconds: 0]]
                            builtConds << [id: nextId("c"), type: mappedTp, config: [deviceIds: cdIds, state: val, matchMode: "any"]]
                        }
                    }
                }
                List thenStmts = (st.s instanceof List) ? (List) st.s : ((st.then instanceof List) ? (List) st.then : [])
                List elseStmts = (st.e instanceof List) ? (List) st.e : ((st.else instanceof List) ? (List) st.else : [])
                if (!builtConds.isEmpty() && (!thenStmts.isEmpty() || !elseStmts.isEmpty())) {
                    String decId = nextId("dec")
                    Map decNode = [id: decId, kind: "decision", type: "ifElse", label: "Piston IF", config: [hasElse: !elseStmts.isEmpty(), branches: [[port: "b0", label: "IF", operator: "all", conditions: builtConds]]]]
                    topNodes << decNode
                    if (entryId == null && curTails.isEmpty()) entryId = decId
                    else curTails.each { Map t -> topEdges << [from: (t.id as String), to: decId, port: (t.port as String)] }
                    curTails = [[id: decId, port: "b0"]]
                    walkWcStatements(thenStmts)
                    List<Map> afterThen = new ArrayList<Map>(curTails)
                    if (!elseStmts.isEmpty()) {
                        curTails = [[id: decId, port: "else"]]
                        walkWcStatements(elseStmts)
                        afterThen.addAll(curTails)
                    }
                    curTails = afterThen
                } else {
                    walkWcStatements(thenStmts)
                }
            }
        }
    }

    if (!rawStmts.isEmpty()) {
        walkWcStatements(rawStmts)
    }

    // Fallback if webCoRE piston stores encoded binary chunks (bin) instead of expanded statements
    if (topNodes.isEmpty()) {
        List<Long> allPistonDevs = []
        devIdsMap.values().each { List<Long> ids -> allPistonDevs.addAll(ids) }
        allPistonDevs = allPistonDevs.unique()
        if (allPistonDevs.isEmpty()) {
            return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "webCoRE Piston '${cleanName}' (#${sourceAppId}) has no bound Hubitat devices or readable statements."]
        }
        String tId = nextId("trig")
        String aId = nextId("act")
        trigNodes << [id: tId, kind: "trigger", type: "switch", label: "Piston Device Event: ${brSummarizeDevs(allPistonDevs, devLabels)}", config: [deviceIds: [allPistonDevs[0]], event: "changes", matchMode: "any", staysSeconds: 0]]
        topNodes << [id: aId, kind: "action", type: "logMessage", label: "Review Piston Steps in Canvas", config: [level: "info", message: "Imported webCoRE Piston '${cleanName}' device bindings (${allPistonDevs.size()} device(s))."]]
        entryId = aId
        warnings << "Not 100% identical: webCoRE Piston '${cleanName}' stores encoded binary piston chunks rather than plain JSON statements. Closest match applied: Imported bound devices into a starter Flow for Canvas refinement."
    }

    if (trigNodes.isEmpty() && entryId != null) {
        trigNodes << [id: nextId("trig"), kind: "trigger", type: "systemStart", label: "Piston Entry", disabled: true, config: [:]]
    }

    nodes.addAll(trigNodes)
    nodes.addAll(topNodes)
    edges.addAll(topEdges)
    if (entryId != null) {
        trigNodes.each { Map tn -> edges << [from: (tn.id as String), to: entryId, port: "next"] }
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from webCoRE",
            retriggerMode     : "restart",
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
// 10. ZONE MOTION CONTROLLERS IMPORTER (Native — Motion Zone)
// ============================================================================

Map translateZoneMotionControllerStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    String cleanName = cleanImportedRuleLabel(valMap.zoneName ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label, "Motion Zone #${sourceAppId}")

    List<Long> motionSensors = devIdsMap["motionSensors"] ?: devIdsMap["sensors"] ?: devIdsMap["motions"] ?: []
    if (motionSensors.isEmpty()) {
        return [success: false, sourceAppId: sourceAppId, name: cleanName, error: "Motion Zone '${cleanName}' (#${sourceAppId}) has no motion sensors selected."]
    }

    // Resolve target virtual zone device or controlled switches
    List<Long> outDevs = new ArrayList<Long>(devIdsMap["zoneDevice"] ?: devIdsMap["switches"] ?: devIdsMap["targetDevice"] ?: [])
    if (outDevs.isEmpty() && stMap.zoneDeviceId != null && stMap.zoneDeviceId.toString().isLong()) {
        Long zid = stMap.zoneDeviceId.toString().toLong()
        if (resolveAuthorizedDevice(zid) != null) outDevs << zid
    }
    if (outDevs.isEmpty()) {
        Long childZid = extcExtractChildDeviceId(statusData, devLabels)
        if (childZid != null && devLabels.containsKey(childZid)) outDevs << childZid
    }
    String expectedZoneLabel = cleanName.toLowerCase().startsWith("mzone-") ? cleanName : "mZone-${cleanName}"
    if (outDevs.isEmpty()) {
        // Check child device created by Zone Motion Controller if listed in Hubitat device pool
        try {
            getAuthorizedDeviceMap().each { Long dId, def d ->
                String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString()
                if (outDevs.isEmpty() && (dn.equalsIgnoreCase(expectedZoneLabel) || dn.equalsIgnoreCase(cleanName))) {
                    outDevs << dId
                    devLabels[dId] = dn
                }
            }
        } catch (Exception ignored) {}
    }
    if (outDevs.isEmpty() && statusData?._allowCreateVirtual == true) {
        def virtZone = ensureImportedVirtualDevice("Virtual Motion Sensor", "mzone_${sourceAppId}", expectedZoneLabel)
        if (virtZone != null && virtZone.id != null) {
            Long vid = virtZone.id as Long
            outDevs << vid
            devLabels[vid] = (virtZone.displayName ?: virtZone.label ?: expectedZoneLabel).toString()
        }
    }

    List<Map> nodes = []
    List<Map> edges = []
    List<String> warnings = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String zoneTypeLow = (valMap.zoneType ?: valMap.type ?: "Motion Aggregation").toString().toLowerCase()
    int timeoutSec = (brParseInt(valMap.timeoutMinutes ?: valMap.activityTimeoutMinutes, 0) * 60) + brParseInt(valMap.timeoutSeconds ?: valMap.activityTimeout, 60)
    if (timeoutSec <= 0) timeoutSec = 60

    // Determine whether output device supports custom active()/inactive() virtual motion commands or switch on/off
    boolean useCustomMotionCmd = false
    if (!outDevs.isEmpty()) {
        try {
            def firstOut = getAuthorizedDeviceMap()[outDevs[0]]
            if (firstOut != null && firstOut.hasCommand("active") && !firstOut.hasCommand("on")) useCustomMotionCmd = true
        } catch (Exception ignored) {}
    }

    Map activateStep = outDevs.isEmpty()
        ? [kind: "action", type: "logMessage", label: "Zone Active", config: [level: "info", message: "Motion Zone '${cleanName}' became active"]]
        : (useCustomMotionCmd
            ? [kind: "action", type: "customCommand", label: "Activate Zone Device", config: [deviceIds: outDevs, command: "active", parameters: []]]
            : [kind: "action", type: "turnOn", label: "Activate Zone: ${brSummarizeDevs(outDevs, devLabels)}", config: [deviceIds: outDevs]])

    Map deactivateStep = outDevs.isEmpty()
        ? [kind: "action", type: "logMessage", label: "Zone Inactive", config: [level: "info", message: "Motion Zone '${cleanName}' became inactive"]]
        : (useCustomMotionCmd
            ? [kind: "action", type: "customCommand", label: "Deactivate Zone Device", config: [deviceIds: outDevs, command: "inactive", parameters: []]]
            : [kind: "action", type: "turnOff", label: "Deactivate Zone: ${brSummarizeDevs(outDevs, devLabels)}", config: [deviceIds: outDevs]])

    String actId = nextId("act")
    String waitInactId = nextId("wait")
    String deactId = nextId("act")
    activateStep.id = actId
    deactivateStep.id = deactId

    if (zoneTypeLow.contains("false")) {
        // False Motion Reduction: require all (or minimum threshold) sensors active simultaneously
        String tId = nextId("trig")
        String decId = nextId("dec")
        nodes << [id: tId, kind: "trigger", type: "motion", label: "Motion Detected: ${brSummarizeDevs(motionSensors, devLabels)}", config: [deviceIds: motionSensors, event: "active", matchMode: "any", staysSeconds: 0]]
        nodes << [id: decId, kind: "decision", type: "ifElse", label: "All Zone Sensors Active?", config: [hasElse: false, branches: [[port: "b0", label: "Confirmed Motion", operator: "all", conditions: [[id: nextId("c"), type: "motion", config: [deviceIds: motionSensors, state: "active", matchMode: "all"]]]]]]]
        edges << [from: tId, to: decId, port: "next"]
        edges << [from: decId, to: actId, port: "b0"]
    } else if (zoneTypeLow.contains("trigger")) {
        // Triggered Activation: trigger on contact/switch/motion -> wait briefly for zone motion -> activate
        List<Long> trigContacts = devIdsMap["triggerContacts"] ?: devIdsMap["contacts"] ?: []
        List<Long> trigSwitches = devIdsMap["triggerSwitches"] ?: []
        List<String> trIds = []
        if (!trigContacts.isEmpty()) {
            String tcId = nextId("trig")
            nodes << [id: tcId, kind: "trigger", type: "contact", label: "Activation Contact Open", config: [deviceIds: trigContacts, event: "open", matchMode: "any", staysSeconds: 0]]
            trIds << tcId
        }
        if (!trigSwitches.isEmpty()) {
            String tsId = nextId("trig")
            nodes << [id: tsId, kind: "trigger", type: "switch", label: "Activation Switch On", config: [deviceIds: trigSwitches, event: "on", matchMode: "any", staysSeconds: 0]]
            trIds << tsId
        }
        if (trIds.isEmpty()) {
            String tmId = nextId("trig")
            nodes << [id: tmId, kind: "trigger", type: "motion", label: "Zone Motion Active", config: [deviceIds: motionSensors, event: "active", matchMode: "any", staysSeconds: 0]]
            trIds << tmId
        }
        int actWinSec = Math.max(brParseInt(valMap.activationWindow ?: 15, 15), 5)
        String wConfirmId = nextId("wait")
        nodes << [id: wConfirmId, kind: "wait", type: "waitForConditions", label: "Wait Zone Motion (${actWinSec}s window)", config: [operator: "all", staysSeconds: 0, timeoutSeconds: actWinSec, conditions: [[id: nextId("c"), type: "motion", config: [deviceIds: motionSensors, state: "active", matchMode: "any"]]]]]
        trIds.each { String tid -> edges << [from: tid, to: wConfirmId, port: "next"] }
        edges << [from: wConfirmId, to: actId, port: "next"]
    } else {
        // Motion Aggregation: any sensor active -> activate -> wait all inactive for timeout -> deactivate
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "motion", label: "Any Zone Motion Active: ${brSummarizeDevs(motionSensors, devLabels)}", config: [deviceIds: motionSensors, event: "active", matchMode: "any", staysSeconds: 0]]
        edges << [from: tId, to: actId, port: "next"]
    }

    nodes << activateStep
    nodes << [id: waitInactId, kind: "wait", type: "waitForConditions", label: "All Inactive (${formatDurationCompact(timeoutSec)})", config: [operator: "all", staysSeconds: timeoutSec, timeoutSeconds: 0, conditions: [[id: nextId("wc"), type: "motion", config: [deviceIds: motionSensors, state: "inactive", matchMode: "all"]]]]]
    nodes << deactivateStep
    edges << [from: actId, to: waitInactId, port: "next"]
    edges << [from: waitInactId, to: deactId, port: "next"]

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Zone Motion Controllers",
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
