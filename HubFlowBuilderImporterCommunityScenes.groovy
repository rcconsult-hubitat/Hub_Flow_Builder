library(
    name: "HubFlowBuilderImporterCommunityScenes",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Rule Importers for Battery Monitor 2.0 (Community), Scene-1.2 (Groups and Scenes), and Wake-Up / Gentle Wake-Up Apps."
)

// ============================================================================
// 1. BATTERY MONITOR 2.0 IMPORTER (Community App — jdthomas24 & Battery Notifier variants)
// ============================================================================

Map translateBatteryMonitorStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!(typeLow.contains("battery monitor") || typeLow.contains("battery notifier") || typeLow.contains("low battery"))) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Battery Monitor app."]
    }

    String rawLabel = (valMap.customAppName ?: valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Battery Monitor #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Battery Monitor #${sourceAppId}"

    // Collect device labels saved in Battery Monitor settings (deviceName_<id>)
    valMap.each { String k, def v ->
        if (k != null && k.startsWith("deviceName_") && v != null) {
            String idPart = k.substring("deviceName_".length()).trim()
            if (idPart.isLong()) {
                Long dId = idPart.toLong()
                String nm = v.toString().trim()
                if (nm && !devLabels.containsKey(dId)) devLabels[dId] = nm
            }
        }
    }

    List<Long> rawMonitored = devIdsMap["autoDevices"] ?: devIdsMap["batteryDevices"] ?: devIdsMap["devices"] ?: devIdsMap["devs"] ?: []
    Set<Long> ignoredIds = new HashSet<Long>(brSortedLongs(stMap.ignoredDeviceIds))
    List<Long> monitoredDevs = rawMonitored.findAll { Long id -> !ignoredIds.contains(id) }
    if (monitoredDevs.isEmpty()) {
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Battery Monitor '${cleanName}' (#${sourceAppId}) has no monitored battery devices selected."
        ]
    }

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    List<Map> localVars = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    Boolean enablePush = brParseBool(valMap.enablePush, true)
    List<Long> notifyDevs = (new LinkedHashSet<Long>((devIdsMap["notifyDevices"] ?: []) + (devIdsMap["pushoverDevices"] ?: []) + (devIdsMap["notificationDevice"] ?: []))) as List<Long>

    // Determine effective battery alert threshold from Battery Monitor 2.0 tiers or numeric threshold
    Boolean notifyPoor = brParseBool(valMap.notifyPoor, true)
    Boolean notifyFair = brParseBool(valMap.notifyFair, false)
    Boolean notifyGood = brParseBool(valMap.notifyGood, false)
    Boolean notifyExc = brParseBool(valMap.notifyExcellent, false)
    int threshold = brParseInt(valMap.threshold ?: valMap.lowThreshold ?: valMap.batteryThreshold, -1)
    if (threshold < 0) {
        if (notifyExc) threshold = 100
        else if (notifyGood) threshold = 99
        else if (notifyFair) threshold = 70
        else threshold = 25
    }
    threshold = Math.min(Math.max(threshold, 1), 100)

    String pushPrefix = (brParseBool(valMap.enablePushover, false) && valMap.pushoverPrefix) ? "${valMap.pushoverPrefix.toString().trim()} " : ""
    String freq = (valMap.reportFrequency ?: "daily").toString().trim().toLowerCase()
    String summaryTime = brNormalizeHHmm(valMap.summaryTime ?: valMap.checkTime ?: valMap.time, "08:00")

    // Helper to build alert action node (sendNotification if notifyDevs configured & enabled, else logMessage)
    Closure<Map> buildAlertStep = { String lbl, String msgText ->
        if (enablePush && !notifyDevs.isEmpty()) {
            return [
                id    : nextId("act"),
                kind  : "action",
                type  : "sendNotification",
                label : lbl,
                config: [deviceIds: notifyDevs, message: msgText]
            ]
        }
        return [
            id    : nextId("act"),
            kind  : "action",
            type  : "logMessage",
            label : lbl,
            config: [level: "warn", message: msgText]
        ]
    }

    // 1. Real-time low-battery event trigger (fires immediately when any monitored battery reports <= threshold%)
    String evtTrigId = nextId("trig")
    nodes << [
        id    : evtTrigId,
        kind  : "trigger",
        type  : "battery",
        label : "Battery <= ${threshold}%",
        config: [deviceIds: monitoredDevs, operator: "lte", value: threshold]
    ]
    Map evtAlert = buildAlertStep("Low Battery Alert", "${pushPrefix}Battery alert: %device% reported %value%% (threshold <= ${threshold}%).")
    nodes << evtAlert
    edges << [from: evtTrigId, to: (evtAlert.id as String), port: "next"]

    // 2. Scheduled check at summaryTime (daily / every 2 days / every 3 days / weekly)
    if (valMap.summaryTime != null || valMap.checkTime != null || valMap.reportFrequency != null) {
        Map schedCfg = [time: summaryTime]
        if (freq == "weekly") {
            schedCfg.daysOfWeek = [1]
        }
        String schedTrigId = nextId("trig")
        nodes << [
            id    : schedTrigId,
            kind  : "trigger",
            type  : "timeOfDay",
            label : (freq == "weekly" ? "Weekly ${summaryTime}" : "Daily ${summaryTime} Check"),
            config: schedCfg
        ]

        String prevId = schedTrigId
        String prevPort = "next"

        if (freq == "every2" || freq == "every3") {
            int modDays = (freq == "every3") ? 3 : 2
            localVars << [name: "reportDayCounter", type: "number", initialValue: 0]
            String incId = nextId("act")
            nodes << [
                id    : incId,
                kind  : "action",
                type  : "setVariable",
                label : "Increment Day Counter",
                config: [scope: "local", varName: "reportDayCounter", operation: "add", value: "1"]
            ]
            edges << [from: prevId, to: incId, port: prevPort]

            String cadDecId = nextId("dec")
            nodes << [
                id    : cadDecId,
                kind  : "decision",
                type  : "ifElse",
                label : "Every ${modDays} Days?",
                config: [
                    hasElse : false,
                    branches: [[
                        port      : "b0",
                        label     : "Day >= ${modDays}",
                        operator  : "all",
                        conditions: [[id: nextId("c"), type: "variable", config: [scope: "local", varName: "reportDayCounter", operator: "gte", compareSource: "constant", value: modDays.toString()]]]
                    ]]
                ]
            ]
            edges << [from: incId, to: cadDecId, port: "next"]

            String rstId = nextId("act")
            nodes << [
                id    : rstId,
                kind  : "action",
                type  : "setVariable",
                label : "Reset Day Counter",
                config: [scope: "local", varName: "reportDayCounter", operation: "set", value: "0"]
            ]
            edges << [from: cadDecId, to: rstId, port: "b0"]
            prevId = rstId
            prevPort = "next"
        }

        Boolean skipEmpty = brParseBool(valMap.suppressEmptyReport, true)
        Boolean checkStale = brParseBool(valMap.notifyStale, false)
        int staleHrs = Math.max(brParseInt(valMap.staleHours ?: valMap.inactiveHours, 24), 1)
        String schedMsg = checkStale
            ? "${pushPrefix}Scheduled battery & activity check (${summaryTime}, <= ${threshold}%): %lowBatterySummary% | Inactive: %inactiveDevicesSummary%"
            : "${pushPrefix}Scheduled battery check (${summaryTime}, <= ${threshold}%): %lowBatterySummary%"
        Map schedAlert = buildAlertStep("Scheduled Battery Summary", schedMsg)
        if (skipEmpty || !notifyExc) {
            List<Map> schedConds = [[id: nextId("c"), type: "battery", config: [deviceIds: monitoredDevs, operator: "lte", value: threshold, matchMode: "any"]]]
            if (checkStale) {
                schedConds << [id: nextId("c"), type: "deviceActivity", config: [deviceIds: monitoredDevs, operator: "inactiveFor", hours: staleHrs, minutes: 0, matchMode: "any"]]
            }
            String battDecId = nextId("dec")
            nodes << [
                id    : battDecId,
                kind  : "decision",
                type  : "ifElse",
                label : checkStale ? "Low Battery or Stale Check-in?" : "Any Battery <= ${threshold}%?",
                config: [
                    hasElse : false,
                    branches: [[
                        port      : "b0",
                        label     : "Alert Needed",
                        operator  : "any",
                        conditions: schedConds
                    ]]
                ]
            ]
            edges << [from: prevId, to: battDecId, port: prevPort]
            nodes << schedAlert
            edges << [from: battDecId, to: (schedAlert.id as String), port: "b0"]
        } else {
            nodes << schedAlert
            edges << [from: prevId, to: (schedAlert.id as String), port: prevPort]
        }
    }

    // Explicit closest-match notes for Battery Monitor 2.0 cell-type catalog / replacement log features
    warnings << "Not 100% identical: Battery Monitor 2.0 tracks per-device battery replacement dates and AAA/CR2032 cell-type inventory metadata. Closest match applied: Imported all ${monitoredDevs.size()} monitored devices into real-time '%device% %value%%' low-battery alerts (<= ${threshold}%) plus your ${summaryTime} '%lowBatterySummary%' multi-device scheduled report."
    if (brParseBool(valMap.notifyHighDrain, false) || valMap.any { k, v -> k?.toString()?.startsWith("cliffEnabled_") && brParseBool(v, false) }) {
        warnings << "Not 100% identical: Historical drain-rate / cliff-drop trend math is specific to Battery Monitor 2.0's state database. Closest match applied: Immediate battery <= ${threshold}% event trigger catches sudden drops."
    }
    if (!enablePush || notifyDevs.isEmpty()) {
        warnings << "Note: No active push notification device was enabled in '${cleanName}', so alerts were mapped to Hubitat Live Log steps (select a notification device in Canvas to receive push alerts)."
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = (List<Map>) rest.conditions

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Battery Monitor 2.0",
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
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 2. SCENE-1.2 IMPORTER (Built-In Hubitat Groups and Scenes)
// ============================================================================

Map translateScene12StatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels
    Map<String, Object> stMap = (Map<String, Object>) ex.stMap

    if (!typeLow.startsWith("scene")) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Hubitat Scene-1.2 app."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Scene #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Scene #${sourceAppId}"

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    Double transSec = brParseDouble(valMap.transitionTime)
    if (transSec != null && transSec <= 0d) transSec = null

    // Extract captured per-device state map from Scene-1.2 appState / valMap
    Map rawCaptured = [:]
    ["captured", "capturedDevices", "capturedMap", "devSettings", "sceneSettings", "capture"].each { String ck ->
        if (rawCaptured.isEmpty() && stMap[ck] instanceof Map) {
            rawCaptured = (Map) stMap[ck]
        }
    }

    Set<Long> allMemberSet = new LinkedHashSet<Long>()
    ["bulbs", "colorBulbs", "ctBulbs", "dimmers", "switches", "shades", "devs"].each { String dk ->
        if (devIdsMap[dk]) allMemberSet.addAll(devIdsMap[dk])
    }
    rawCaptured.keySet().each { def kObj ->
        String ks = (kObj ?: "").toString().trim()
        if (ks.isLong()) allMemberSet.add(ks.toLong())
    }

    if (allMemberSet.isEmpty()) {
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Scene '${cleanName}' (#${sourceAppId}) has no member lights, switches, or shades configured."
        ]
    }

    List<Map> activateActions = []
    List<Long> turnOffFallbackIds = new ArrayList<Long>(allMemberSet)

    allMemberSet.each { Long dId ->
        String ds = dId.toString()
        Map capEntry = (rawCaptured[ds] instanceof Map) ? (Map) rawCaptured[ds] : ((rawCaptured[dId] instanceof Map) ? (Map) rawCaptured[dId] : [:])
        String swVal = (capEntry.switch ?: valMap["sw_${ds}"] ?: valMap["switch_${ds}"] ?: "on").toString().trim().toLowerCase()
        Integer lvlVal = (capEntry.level != null ? brParseInt(capEntry.level, -1) : (valMap["lvl_${ds}"] != null ? brParseInt(valMap["lvl_${ds}"], -1) : -1))
        Integer ctVal = (capEntry.colorTemperature != null ? brParseInt(capEntry.colorTemperature, -1) : (valMap["ct_${ds}"] != null ? brParseInt(valMap["ct_${ds}"], -1) : -1))
        Integer hueVal = (capEntry.hue != null ? brParseInt(capEntry.hue, -1) : (valMap["hue_${ds}"] != null ? brParseInt(valMap["hue_${ds}"], -1) : -1))
        Integer satVal = (capEntry.saturation != null ? brParseInt(capEntry.saturation, -1) : (valMap["sat_${ds}"] != null ? brParseInt(valMap["sat_${ds}"], -1) : -1))
        Integer posVal = (capEntry.position != null ? brParseInt(capEntry.position, -1) : (valMap["pos_${ds}"] != null ? brParseInt(valMap["pos_${ds}"], -1) : -1))
        String cMode = (capEntry.colorMode ?: valMap["mode_${ds}"] ?: "").toString().toUpperCase()
        String dLbl = devLabels[dId] ?: "Device #${dId}"

        if (posVal >= 0) {
            activateActions << [kind: "action", type: "setShadePosition", label: "Shade ${posVal}%: ${dLbl}", config: [deviceIds: [dId], position: Math.min(posVal, 100)]]
        } else if (swVal == "off") {
            activateActions << [kind: "action", type: "turnOff", label: "Turn Off: ${dLbl}", config: [deviceIds: [dId]]]
        } else if ((cMode == "RGB" || (cMode != "CT" && hueVal >= 0 && satVal >= 0)) && hueVal >= 0 && satVal >= 0) {
            activateActions << [kind: "action", type: "setColor", label: "Color: ${dLbl}", config: [deviceIds: [dId], mode: "custom", hue: hueVal, saturation: satVal, level: (lvlVal >= 0 ? Math.min(lvlVal, 100) : 100)]]
        } else if (ctVal > 0) {
            Map cCfg = [deviceIds: [dId], colorTemperature: ctVal]
            if (lvlVal >= 0) cCfg.level = Math.min(lvlVal, 100)
            if (transSec != null) cCfg.duration = transSec
            activateActions << [kind: "action", type: "setColorTemperature", label: "CT ${ctVal}K: ${dLbl}", config: cCfg]
        } else if (lvlVal >= 0) {
            Map lCfg = [deviceIds: [dId], level: Math.min(lvlVal, 100)]
            if (transSec != null) lCfg.duration = transSec
            activateActions << [kind: "action", type: "setLevel", label: "Dim ${lvlVal}%: ${dLbl}", config: lCfg]
        } else {
            activateActions << [kind: "action", type: "turnOn", label: "Turn On: ${dLbl}", config: [deviceIds: [dId]]]
        }
    }

    // Extract Scene Activator child device if present in statusData.childDevices or matching hub device pool
    List<Long> activatorIds = []
    if (statusData?.childDevices instanceof Collection) {
        ((Collection) statusData.childDevices).each { def cd ->
            if (cd instanceof Map) {
                def rawCid = cd.id ?: cd.deviceId
                if (rawCid != null && rawCid.toString().trim().isLong()) {
                    Long cid = rawCid.toString().trim().toLong()
                    if (resolveAuthorizedDevice(cid) != null) {
                        activatorIds << cid
                        String cLbl = (cd.label ?: cd.name ?: "").toString().trim()
                        if (cLbl) devLabels[cid] = cLbl
                    }
                }
            }
        }
    }
    if (activatorIds.isEmpty()) {
        try {
            getAuthorizedDeviceMap().each { Long dId, def d ->
                String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString().trim()
                if (activatorIds.isEmpty() && dn.equalsIgnoreCase(cleanName)) {
                    activatorIds << dId
                    devLabels[dId] = dn
                }
            }
        } catch (Exception ignored) {}
    }

    List<Long> swTrigDevs = (new LinkedHashSet<Long>((devIdsMap["activateSwitch"] ?: []) + (devIdsMap["triggerSwitch"] ?: []) + activatorIds)) as List<Long>
    List<Long> btnTrigDevs = devIdsMap["pushButton"] ?: devIdsMap["onButton"] ?: devIdsMap["button"] ?: []
    Map trigModesCfg = brExtractModesConfig(valMap.triggerModes ?: valMap.activateModes)

    if (swTrigDevs.isEmpty() && btnTrigDevs.isEmpty() && trigModesCfg == null && statusData?._allowCreateVirtual == true) {
        def virtAct = ensureImportedVirtualDevice("Virtual Switch", "scene12_${sourceAppId}", cleanName)
        if (virtAct != null && virtAct.id != null) {
            Long vid = virtAct.id as Long
            swTrigDevs << vid
            devLabels[vid] = (virtAct.displayName ?: virtAct.label ?: cleanName).toString()
        }
    }

    List<String> onTrigIds = []
    if (!swTrigDevs.isEmpty()) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "switch", label: "Activator On: ${brSummarizeDevs(swTrigDevs, devLabels)}", config: [deviceIds: swTrigDevs, event: "on"]]
        onTrigIds << tId
    }
    if (!btnTrigDevs.isEmpty()) {
        int bNum = brParseInt(valMap.buttonNumber ?: valMap.btnNum ?: valMap.pushButtonNum, 1)
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "button", label: "Button #${bNum} pushed", config: [deviceIds: btnTrigDevs, event: "pushed", buttonNumber: bNum]]
        onTrigIds << tId
    }
    if (trigModesCfg != null) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "systemMode", label: "Mode Changed", config: trigModesCfg]
        onTrigIds << tId
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = new ArrayList<Map>((List<Map>) rest.conditions)

    if (onTrigIds.isEmpty()) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "systemStart", label: "Scene Activator Entry", disabled: true, config: [:]]
        onTrigIds << tId
    }

    // Optional live Re-Capture trigger (captureSwitch / captureButton)
    List<Long> capSwDevs = devIdsMap["captureSwitch"] ?: []
    List<Long> capBtnDevs = devIdsMap["captureButton"] ?: []
    if (!capSwDevs.isEmpty() || !capBtnDevs.isEmpty()) {
        String capActId = nextId("act")
        nodes << [id: capActId, kind: "action", type: "captureDevices", label: "Capture Live Scene Preset", config: [deviceIds: turnOffFallbackIds, slot: "scenePreset"]]
        if (!capSwDevs.isEmpty()) {
            String ctId = nextId("trig")
            nodes << [id: ctId, kind: "trigger", type: "switch", label: "Capture Switch On", config: [deviceIds: capSwDevs, event: "on"]]
            edges << [from: ctId, to: capActId, port: "next"]
        }
        if (!capBtnDevs.isEmpty()) {
            int cbNum = brParseInt(valMap.captureButtonNum ?: valMap.captureBtnNum, 1)
            String cbId = nextId("trig")
            nodes << [id: cbId, kind: "trigger", type: "button", label: "Capture Button #${cbNum} pushed", config: [deviceIds: capBtnDevs, event: "pushed", buttonNumber: cbNum]]
            edges << [from: cbId, to: capActId, port: "next"]
        }
    }

    // Wire activation action chain
    String firstActId = null
    String prevActId = null
    activateActions.each { Map a ->
        a.id = nextId("act")
        nodes << a
        if (firstActId == null) firstActId = a.id as String
        if (prevActId != null) edges << [from: prevActId, to: (a.id as String), port: "next"]
        prevActId = a.id as String
    }
    onTrigIds.each { String tid ->
        if (firstActId != null) edges << [from: tid, to: firstActId, port: "next"]
    }

    // Wire Scene Off if activator switch is used and ignoreOff is not enabled
    Boolean ignoreOff = brParseBool(valMap.ignoreOff ?: valMap.disableOff, false)
    if (!swTrigDevs.isEmpty() && !ignoreOff && !turnOffFallbackIds.isEmpty()) {
        String offTrigId = nextId("trig")
        String offActId = nextId("act")
        nodes << [id: offTrigId, kind: "trigger", type: "switch", label: "Activator Off: ${brSummarizeDevs(swTrigDevs, devLabels)}", config: [deviceIds: swTrigDevs, event: "off"]]
        nodes << [id: offActId, kind: "action", type: "turnOff", label: "Turn Off Scene Devices", config: [deviceIds: turnOffFallbackIds]]
        edges << [from: offTrigId, to: offActId, port: "next"]
    }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Scene-1.2",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [
                enabled             : !reqConds.isEmpty(),
                operator            : "all",
                cancelPendingOnFalse: false,
                conditions          : reqConds
            ],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}

// ============================================================================
// 3. WAKE-UP / GENTLE WAKE-UP IMPORTER (Built-In / Community Wake-Up Apps)
// ============================================================================

Map translateGentleWakeUpStatusToFlow(Map statusData) {
    Map ex = extractStatusJsonMaps(statusData)
    Map instApp = (Map) ex.instApp
    String appTypeName = ex.appTypeName as String
    String typeLow = appTypeName.toLowerCase()
    Long sourceAppId = ex.sourceAppId as Long
    Map<String, Object> valMap = (Map<String, Object>) ex.valMap
    Map<String, List<Long>> devIdsMap = (Map<String, List<Long>>) ex.devIdsMap
    Map<Long, String> devLabels = (Map<Long, String>) ex.devLabels

    if (!(typeLow.contains("wake") || typeLow.contains("sunrise") || typeLow.contains("gentle"))) {
        return [success: false, sourceAppId: sourceAppId, error: "App #${sourceAppId} is '${appTypeName}', not a Wake-Up / Gentle Wake-Up app."]
    }

    String rawLabel = (valMap.origLabel ?: instApp.cleanLabelForDAO ?: instApp.trueLabel ?: instApp.label ?: "Gentle Wake-Up #${sourceAppId}").toString()
    String cleanName = rawLabel.replaceAll(/<span[^>]*>.*?<\/span>/, "").replaceAll(/<[^>]+>/, "").replace("&nbsp;", " ").trim()
    if (!cleanName) cleanName = "Gentle Wake-Up #${sourceAppId}"

    List<Long> dimmers = devIdsMap["dimmers"] ?: devIdsMap["bulbs"] ?: devIdsMap["lights"] ?: devIdsMap["switches"] ?: devIdsMap["wakeDimmers"] ?: []
    if (dimmers.isEmpty()) {
        return [
            success    : false,
            sourceAppId: sourceAppId,
            name       : cleanName,
            error      : "Wake-Up rule '${cleanName}' (#${sourceAppId}) has no target dimmers or bulbs configured."
        ]
    }

    List<String> warnings = []
    List<Map> nodes = []
    List<Map> edges = []
    int seq = 0
    Closure<String> nextId = { String pfx -> "${pfx}_${++seq}" }

    String dirRaw = (valMap.direction ?: "up").toString().trim().toLowerCase()
    boolean dimDown = dirRaw.contains("down")
    int startLvl = Math.min(Math.max(brParseInt(valMap.startLevel ?: valMap.startLvl, dimDown ? 99 : 1), 0), 100)
    int endLvl = Math.min(Math.max(brParseInt(valMap.endLevel ?: valMap.endLvl ?: valMap.targetLevel, dimDown ? 0 : 100), 0), 100)
    if (startLvl == endLvl) {
        endLvl = dimDown ? 0 : 100
    }
    int durationMin = Math.max(brParseInt(valMap.duration ?: valMap.rampDuration ?: valMap.minutes ?: valMap.fadeMinutes, 30), 1)
    Integer startCt = (valMap.startTemp ?: valMap.startCT) ? brParseInt(valMap.startTemp ?: valMap.startCT, 2200) : null
    Integer endCt = (valMap.endTemp ?: valMap.endCT) ? brParseInt(valMap.endTemp ?: valMap.endCT, 4000) : null

    // Triggers: scheduled time, sunrise/sunset, controller switch, or button
    List<String> trigIds = []
    def rawTime = valMap.time ?: valMap.startTime ?: valMap.wakeTime
    List<Integer> wakeDays = brExtractDaysOfWeek(valMap.days ?: valMap.daysOfWeek)
    if (rawTime != null && rawTime.toString().trim() != "") {
        String hhmm = brNormalizeHHmm(rawTime, "07:00")
        Map tCfg = [time: hhmm]
        if (!wakeDays.isEmpty()) tCfg.daysOfWeek = wakeDays
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "timeOfDay", label: "Wake-Up at ${hhmm}", config: tCfg]
        trigIds << tId
    }
    if (brParseBool(valMap.useSunrise, false)) {
        int sOff = brParseInt(valMap.sunriseOffset, 0)
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "sunriseSunset", label: "At Sunrise${sOff ? ' (' + sOff + 'm)' : ''}", config: [event: "sunrise", offsetMinutes: sOff]]
        trigIds << tId
    }
    List<Long> startSw = devIdsMap["controllerSwitch"] ?: devIdsMap["startSwitch"] ?: devIdsMap["triggerSwitch"] ?: []
    if (!startSw.isEmpty()) {
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "switch", label: "Start Switch On", config: [deviceIds: startSw, event: "on"]]
        trigIds << tId
    }
    List<Long> startBtn = devIdsMap["startButton"] ?: devIdsMap["button"] ?: []
    if (!startBtn.isEmpty()) {
        int bNo = brParseInt(valMap.buttonNumber ?: valMap.btnNum, 1)
        String tId = nextId("trig")
        nodes << [id: tId, kind: "trigger", type: "button", label: "Button #${bNo} pushed", config: [deviceIds: startBtn, event: "pushed", buttonNumber: bNo]]
        trigIds << tId
    }
    if (trigIds.isEmpty()) {
        String tId = nextId("trig")
        Map tCfg = [time: "07:00"]
        if (!wakeDays.isEmpty()) tCfg.daysOfWeek = wakeDays
        nodes << [id: tId, kind: "trigger", type: "timeOfDay", label: "Wake-Up at 07:00", config: tCfg]
        trigIds << tId
        warnings << "Note: '${cleanName}' had no explicit start time or controller switch set; defaulted trigger to 07:00 (editable in Canvas)."
    }

    Integer startHue = (valMap.startHue != null && valMap.startHue.toString().trim() != "") ? brParseInt(valMap.startHue, -1) : -1
    Integer endHue = (valMap.endHue != null && valMap.endHue.toString().trim() != "") ? brParseInt(valMap.endHue, -1) : -1
    Integer wakeSat = brParseInt(valMap.saturation ?: valMap.colorSat, 100)

    List<Map> seqSteps = []
    if (startHue >= 0 && endHue >= 0) {
        seqSteps << [kind: "action", type: "setColor", label: "Initial Hue ${startHue} (${startLvl}%)", config: [deviceIds: dimmers, mode: "custom", hue: startHue, saturation: wakeSat, level: startLvl]]
    } else if (startCt != null) {
        seqSteps << [kind: "action", type: "setColorTemperature", label: "Initial CT ${startCt}K (${startLvl}%)", config: [deviceIds: dimmers, colorTemperature: startCt, level: startLvl]]
    } else {
        seqSteps << [kind: "action", type: "setLevel", label: "Start Level ${startLvl}%", config: [deviceIds: dimmers, level: startLvl]]
    }

    int span = Math.abs(endLvl - startLvl)
    int stepCnt = Math.min(Math.max(span, 1), 20)
    int intervalSec = Math.max((int) Math.round((durationMin * 60.0d) / stepCnt), 5)
    int rawDelta = (int) Math.round((endLvl - startLvl) / (double) stepCnt)
    if (rawDelta == 0) rawDelta = (endLvl > startLvl) ? 1 : -1

    Map repCfg = [
        intervalSeconds: intervalSec,
        maxIterations  : stepCnt,
        stopWhen       : [
            operator  : "all",
            conditions: [[
                id    : nextId("sc"),
                type  : "level",
                config: [deviceIds: dimmers, operator: (endLvl >= startLvl ? "gte" : "lte"), value: endLvl, matchMode: "all"]
            ]]
        ]
    ]
    List<Map> rampInnerActs = [
        [type: "adjustLevel", config: [deviceIds: dimmers, delta: rawDelta]]
    ]
    if (startHue >= 0 && endHue >= 0 && startHue != endHue) {
        int hDelta = (int) Math.round((endHue - startHue) / (double) stepCnt)
        if (hDelta == 0) hDelta = (endHue > startHue) ? 1 : -1
        rampInnerActs << [type: "setColor", config: [deviceIds: dimmers, mode: "stepHue", deltaHue: hDelta, saturation: wakeSat, preserveLevel: true]]
    } else if (startCt != null && endCt != null && startCt != endCt) {
        int ctDelta = (int) Math.round((endCt - startCt) / (double) stepCnt)
        if (ctDelta == 0) ctDelta = (endCt > startCt) ? 25 : -25
        rampInnerActs << [type: "adjustColorTemperature", config: [deviceIds: dimmers, delta: ctDelta, minCT: Math.min(startCt, endCt), maxCT: Math.max(startCt, endCt)]]
    }
    if (rampInnerActs.size() > 1) {
        repCfg.actions = rampInnerActs
    } else {
        repCfg.action = rampInnerActs[0]
    }

    seqSteps << [
        kind  : "action",
        type  : "repeatAction",
        label : "Ramp ${startLvl}% -> ${endLvl}% (${durationMin}m)",
        config: repCfg
    ]

    // Wait for ramp duration before running completion steps (since repeatAction ticks asynchronously)
    seqSteps << [kind: "wait", type: "delay", label: "Wait ${durationMin}m for Ramp", config: [minutes: durationMin, seconds: 0]]

    if (endCt != null) {
        seqSteps << [kind: "action", type: "setColorTemperature", label: "Final CT ${endCt}K (${endLvl}%)", config: [deviceIds: dimmers, colorTemperature: endCt, level: endLvl]]
    } else if (endLvl == 0) {
        seqSteps << [kind: "action", type: "turnOff", label: "Turn Off at End of Ramp", config: [deviceIds: dimmers]]
    } else {
        seqSteps << [kind: "action", type: "setLevel", label: "Final Level ${endLvl}%", config: [deviceIds: dimmers, level: endLvl]]
    }

    // Optional completion switches, mode, notification, and auto-off delay
    List<Long> compOn = devIdsMap["completionSwitch"] ?: devIdsMap["endSwitchesOn"] ?: []
    List<Long> compOff = devIdsMap["endSwitchesOff"] ?: []
    if (!compOn.isEmpty()) seqSteps << [kind: "action", type: "turnOn", label: "Completion Switch On", config: [deviceIds: compOn]]
    if (!compOff.isEmpty()) seqSteps << [kind: "action", type: "turnOff", label: "Completion Switch Off", config: [deviceIds: compOff]]

    Map compMode = brExtractModesConfig(valMap.completionMode ?: valMap.newMode)
    if (compMode != null) {
        Long mId = (compMode.modeIds instanceof List && !((List) compMode.modeIds).isEmpty()) ? ((List) compMode.modeIds)[0] as Long : null
        String mNm = (compMode.modes instanceof List && !((List) compMode.modes).isEmpty()) ? ((List) compMode.modes)[0].toString() : ""
        seqSteps << [kind: "action", type: "setMode", label: "Set Mode: ${mNm ?: mId}", config: [modeId: mId, modeName: mNm]]
    }

    List<Long> compNotify = devIdsMap["notifyDevices"] ?: devIdsMap["notificationDevice"] ?: []
    String compMsg = (valMap.completionMessage ?: valMap.message ?: "").toString().trim()
    if (!compNotify.isEmpty() && compMsg) {
        seqSteps << [kind: "action", type: "sendNotification", label: "Wake-Up Complete Alert", config: [deviceIds: compNotify, message: compMsg]]
    }

    int autoOffMin = brParseInt(valMap.completionDelay ?: valMap.autoOffMinutes, 0)
    if (autoOffMin > 0 && endLvl > 0) {
        seqSteps << [kind: "wait", type: "delay", label: "Auto-Off Delay (${autoOffMin}m)", config: [minutes: autoOffMin, seconds: 0]]
        seqSteps << [kind: "action", type: "turnOff", label: "Auto Turn Off", config: [deviceIds: dimmers]]
    }

    String firstStepId = null
    String prevStepId = null
    seqSteps.each { Map stp ->
        stp.id = nextId(stp.kind == "wait" ? "wait" : "act")
        nodes << stp
        if (firstStepId == null) firstStepId = stp.id as String
        if (prevStepId != null) edges << [from: prevStepId, to: (stp.id as String), port: "next"]
        prevStepId = stp.id as String
    }
    trigIds.each { String tid ->
        if (firstStepId != null) edges << [from: tid, to: firstStepId, port: "next"]
    }

    // Cancel ramp if controllerSwitch is turned off mid-ramp
    if (!startSw.isEmpty()) {
        String cancelTrigId = nextId("trig")
        String cancelWaitId = nextId("act")
        String cancelOffId = nextId("act")
        nodes << [id: cancelTrigId, kind: "trigger", type: "switch", label: "Start Switch Off (Cancel)", config: [deviceIds: startSw, event: "off"]]
        nodes << [id: cancelWaitId, kind: "action", type: "cancelPendingWaits", label: "Cancel Active Ramp", config: [:]]
        nodes << [id: cancelOffId, kind: "action", type: "turnOff", label: "Turn Off Dimmers", config: [deviceIds: dimmers]]
        edges << [from: cancelTrigId, to: cancelWaitId, port: "next"]
        edges << [from: cancelWaitId, to: cancelOffId, port: "next"]
    }

    Map rest = extractCommonRestrictions(instApp, valMap, devIdsMap)
    List<Map> reqConds = ((List<Map>) rest.conditions).findAll { Map c -> !(c.type == "daysOfWeek" && !wakeDays.isEmpty()) }

    return [
        success     : true,
        sourceAppId : sourceAppId,
        name        : cleanName,
        document    : [
            version           : 1,
            origin            : "Import from Gentle Wake-Up",
            retriggerMode     : "restart",
            logging           : ["triggers", "actions"],
            localVariables    : [],
            requiredExpression: [
                enabled             : !reqConds.isEmpty(),
                operator            : "all",
                cancelPendingOnFalse: true,
                conditions          : reqConds
            ],
            nodes             : nodes,
            edges             : edges
        ],
        deviceLabels: devLabels,
        warnings    : warnings
    ]
}
