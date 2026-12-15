library(
    name: "HubFlowBuilderImporter",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Multi-Source Rule Importer (41 Hubitat Built-In & Community Rule Sources) and Content-Signature Comparison Engine for Hub Flow Builder."
)
Map resolveImportSourceMeta(String rawSourceType, Map statusData = null) {
    String st = (rawSourceType ?: "").toString().trim().toLowerCase()
    Map inst = (statusData?.installedApp instanceof Map) ? (Map) statusData.installedApp : [:]
    String appTypeName = (inst.appType?.name ?: inst.name ?: "").toString()
    String typeLow = appTypeName.toLowerCase()

    if (st in ["abcbuttoncontroller", "abc", "advanced-button-controller", "advancedbuttoncontroller"] || (!st && (typeLow.contains("advanced button") || typeLow.startsWith("abc ") || typeLow.contains("abc child")))) {
        return [key: "abcButtonController", label: "Advanced Button Controller (ABC)", actor: "ABC Import", origin: "Import from Advanced Button Controller (ABC)"]
    }
    if (st in ["autolock", "auto-lock", "autolockdoor"] || (!st && (typeLow.contains("auto lock") || typeLow.contains("reliable lock")))) {
        return [key: "autoLock", label: "Auto Lock", actor: "Auto Lock Import", origin: "Import from Auto Lock"]
    }
    if (st in ["autoofftimer", "auto-off", "autooff", "smartswitchtimer", "switchtimer"] || (!st && (typeLow.contains("auto off") || typeLow.contains("auto-off") || typeLow.contains("switch timer")))) {
        return [key: "autoOffTimer", label: "Auto Off / Smart Switch Timer", actor: "Auto Off Timer Import", origin: "Import from Auto Off / Smart Switch Timer"]
    }
    if (st in ["batterymonitor", "battery-monitor", "bm", "bm2"] || (!st && (typeLow.contains("battery monitor") || typeLow.contains("battery notifier") || typeLow.contains("low battery")))) {
        return [key: "batteryMonitor", label: "Battery Monitor 2.0", actor: "Battery Monitor 2.0 Import", origin: "Import from Battery Monitor 2.0"]
    }
    if (st in ["laundrymonitor", "better-laundry-monitor", "betterlaundrymonitor", "appliancecycle"] || (!st && (typeLow.contains("laundry") || typeLow.contains("appliance cycle") || typeLow.contains("washer monitor")))) {
        return [key: "laundryMonitor", label: "Better Laundry Monitor / Appliance Cycle Monitor", actor: "Laundry Monitor Import", origin: "Import from Better Laundry Monitor"]
    }
    if (st in ["circadiandaylight", "circadian-daylight", "circadian", "adaptivedaylight"] || (!st && (typeLow.contains("circadian") || typeLow.contains("adaptive daylight")))) {
        return [key: "circadianDaylight", label: "Circadian / Adaptive Daylight", actor: "Circadian Daylight Import", origin: "Import from Circadian Daylight"]
    }
    if (st in ["coloranimation", "color-animation"] || (!st && typeLow.contains("color animation"))) {
        return [key: "colorAnimation", label: "Color Animation", actor: "Color Animation Import", origin: "Import from Color Animation"]
    }
    if (st in ["combinedpresence", "combined-presence", "presencegovernor"] || (!st && (typeLow.contains("combined presence") || typeLow.contains("presence governor")))) {
        return [key: "combinedPresence", label: "Combined Presence", actor: "Combined Presence Import", origin: "Import from Combined Presence"]
    }
    if (st in ["daylights", "day-lights"] || (!st && (typeLow.startsWith("day light") || typeLow.contains("day lights")))) {
        return [key: "dayLights", label: "Day Lights", actor: "Day Lights Import", origin: "Import from Day Lights"]
    }
    if (st in ["deviceactivitycheck", "device-activity-check", "dac"] || (!st && typeLow.contains("device activity check"))) {
        return [key: "deviceActivityCheck", label: "Device Activity Check", actor: "Device Activity Check Import", origin: "Import from Device Activity Check"]
    }
    if (st in ["dimmerbuttoncontroller", "dimmer-button-controller", "dbc"] || (!st && typeLow.contains("dimmer button controller"))) {
        return [key: "dimmerButtonController", label: "Dimmer Button Controller", actor: "Dimmer Button Controller Import", origin: "Import from Dimmer Button Controller"]
    }
    if (st in ["button", "buttoncontroller", "buttoncontrollers", "button-controllers", "bc"] || (!st && (typeLow.contains("button controller") || typeLow.startsWith("button rule") || typeLow.startsWith("basic button")))) {
        return [key: "buttonControllers", label: "Button Controller", actor: "Button Controller Import", origin: "Import from Button Controller"]
    }
    if (st in ["eventengine", "event-engine", "ee"] || (!st && (typeLow.contains("event engine") || typeLow.endsWith(" cog")))) {
        return [key: "eventEngine", label: "Event Engine", actor: "Event Engine Import", origin: "Import from Event Engine"]
    }
    if (st in ["group21", "group-2.1", "groups"] || (!st && (typeLow == "group-2.1" || typeLow.startsWith("group-") || typeLow.startsWith("group 2")))) {
        return [key: "group21", label: "Groups and Scenes — Group 2.1", actor: "Group-2.1 Import", origin: "Import from Group-2.1"]
    }
    if (st in ["holidaylighting", "holiday-lighting", "lightingeffects"] || (!st && (typeLow.contains("holiday light") || typeLow.contains("lighting effect")))) {
        return [key: "holidayLighting", label: "Holiday Lighting / Lighting Effects", actor: "Holiday Lighting Import", origin: "Import from Holiday Lighting / Lighting Effects"]
    }
    if (st in ["exportimportclone", "export-import-clone"]) {
        Map innerMeta = resolveImportSourceMeta("", statusData)
        boolean specificDetected = (innerMeta.key != "basicRules") || typeLow.contains("basic rule")
        String expOrigin = specificDetected ? (innerMeta.origin as String) : "Import from Hubitat Export/Import/Clone"
        return [key: innerMeta.key, label: "Hubitat Export/Import/Clone (${innerMeta.label})", actor: (specificDetected ? innerMeta.actor : "Export/Import/Clone Import"), origin: expOrigin]
    }
    if (st in ["hvaccontactautooff", "hvac-contact-auto-off", "windowhvac"] || (!st && ((typeLow.contains("hvac") || typeLow.contains("thermostat")) && (typeLow.contains("contact") || typeLow.contains("window"))))) {
        return [key: "hvacContactAutoOff", label: "HVAC / Window Contact Auto-Off", actor: "HVAC Window Auto-Off Import", origin: "Import from HVAC / Window Contact Auto-Off"]
    }
    if (st in ["hsmbuiltin", "hsm-built-in", "safety-monitor"] || (!st && (typeLow == "hubitat safety monitor" || typeLow == "hubitat® safety monitor"))) {
        return [key: "hsmBuiltIn", label: "Hubitat Safety Monitor (Built-In Rules)", actor: "HSM Built-In Import", origin: "Import from Hubitat Safety Monitor"]
    }
    if (st in ["hsmcustomrules", "hsm-custom-rules", "hsm", "hsmrule"] || (!st && (typeLow.contains("alertcustom") || typeLow.contains("hsm custom") || typeLow == "custom monitoring rule" || typeLow.contains("safety monitor")))) {
        return [key: "hsmCustomRules", label: "HSM Custom Monitoring Rule", actor: "HSM Custom Rule Import", origin: "Import from HSM Custom Monitoring Rules"]
    }
    if (st in ["mirrorswitchbindings", "mirror-switch-bindings", "mirror", "switchbindings"] || (!st && (typeLow == "mirror me" || typeLow.startsWith("mirror ") || typeLow.contains("switch binding")))) {
        return [key: "mirrorSwitchBindings", label: "Mirror / Switch Bindings", actor: "Mirror / Switch Bindings Import", origin: "Import from Mirror / Switch Bindings"]
    }
    if (st in ["modemanager", "mode-manager", "mm"] || (!st && typeLow.startsWith("mode manager"))) {
        return [key: "modeManager", label: "Mode Manager", actor: "Mode Manager Import", origin: "Import from Mode Manager"]
    }
    if (st in ["motionlighting", "modelighting", "motionmodelighting", "motion-mode-lighting", "mml"] || (!st && (typeLow == "motion lighting" || typeLow == "mode lighting" || typeLow.contains("motion and mode lighting")))) {
        String subLbl = (typeLow == "mode lighting") ? "Mode Lighting" : "Motion Lighting"
        return [key: "motionModeLighting", label: subLbl, actor: "Motion and Mode Lighting Import", origin: "Import from Motion and Mode Lighting"]
    }
    if (st in ["powerenergymanager", "power-energy-manager", "powermanager", "loadshedding"] || (!st && (typeLow.contains("power and energy") || typeLow.contains("load shedding") || typeLow.contains("maximum usage")))) {
        return [key: "powerEnergyManager", label: "Power and Energy Manager", actor: "Power and Energy Manager Import", origin: "Import from Power and Energy Manager"]
    }
    if (st in ["roomlighting", "room-lighting", "rl", "roomlights"] || (!st && (typeLow.startsWith("room light") || typeLow == "room lighting"))) {
        return [key: "roomLighting", label: "Room Lighting", actor: "Room Lighting Import", origin: "Import from Room Lighting"]
    }
    if (st in ["rulemachinelegacy", "rule-machine-legacy", "rm4", "rm41", "rule-4.1", "rule-4.0"] || (!st && (typeLow.startsWith("rule-4") || typeLow.startsWith("rule-3") || typeLow == "rule machine legacy"))) {
        return [key: "ruleMachineLegacy", label: "Rule Machine Legacy (4.0 / 4.1)", actor: "Rule Machine Legacy Import", origin: "Import from Rule Machine Legacy"]
    }
    if (st in ["rulemachine", "rule-machine", "rm", "rm5", "rm51", "rule-5.1"] || (!st && (typeLow.startsWith("rule-5") || typeLow == "rule machine"))) {
        return [key: "ruleMachine", label: "Rule Machine 5.1", actor: "Rule Machine Import", origin: "Import from Rule Machine"]
    }
    if (st in ["scenetransition", "scene-transition"] || (!st && typeLow.contains("scene transition"))) {
        return [key: "sceneTransition", label: "Groups and Scenes — Scene Transition", actor: "Scene Transition Import", origin: "Import from Scene Transition"]
    }
    if (st in ["scene", "scene12", "scene-1.2", "scenes"] || (!st && typeLow.startsWith("scene"))) {
        return [key: "scene12", label: "Scene-1.2", actor: "Scene-1.2 Import", origin: "Import from Scene-1.2"]
    }
    if (st in ["smarterhumidityfan", "smarter-humidity-fan", "humidityfan", "bathroomhumidityfan"] || (!st && (typeLow.contains("humidity fan") || typeLow.contains("smarter humidity")))) {
        return [key: "smarterHumidityFan", label: "Bathroom / Smarter Humidity Fan", actor: "Smarter Humidity Fan Import", origin: "Import from Smarter Humidity Fan"]
    }
    if (st in ["thermostatcontroller", "thermostat-controller", "tctrl"] || (!st && typeLow.startsWith("thermostat controller"))) {
        return [key: "thermostatController", label: "Thermostat Controller", actor: "Thermostat Controller Import", origin: "Import from Thermostat Controller"]
    }
    if (st in ["thermostatscheduler", "thermostat-scheduler", "tsched", "ts"] || (!st && typeLow.startsWith("thermostat scheduler"))) {
        return [key: "thermostatScheduler", label: "Thermostat Scheduler", actor: "Thermostat Scheduler Import", origin: "Import from Thermostat Scheduler"]
    }
    if (st in ["vrb", "vrb2", "visualrulebuilder", "visual-rule-builder"] || (!st && typeLow.contains("visual rule"))) {
        return [key: "visualRuleBuilder", label: "Visual Rule Builder 2.0", actor: "Visual Rule Builder Import", origin: "Import from Visual Rule Builder"]
    }
    if (st in ["sar", "sar12", "simpleautomationrules", "simple-automation-rules"] || (!st && typeLow.contains("simple automation"))) {
        return [key: "simpleAutomationRules", label: "Simple Automation Rule 1.2", actor: "Simple Automation Rules Import", origin: "Import from Simple Automation Rules"]
    }
    if (st in ["notifier", "notifier2", "notifications"] || (!st && (typeLow.contains("notifier") || typeLow.contains("notification")))) {
        return [key: "notifier", label: "Notifier 2.0", actor: "Notifier Import", origin: "Import from Notifier"]
    }
    if (st in ["oneatatime", "one-at-a-time", "mutualexclusion"] || (!st && (typeLow.contains("one at a time") || typeLow.contains("mutual exclusion")))) {
        return [key: "oneAtATime", label: "One At A Time / Mutual-Exclusion Switches", actor: "One At A Time Import", origin: "Import from One At A Time"]
    }
    if (st in ["presenceplus", "presence-plus"] || (!st && typeLow.contains("presence plus"))) {
        return [key: "presencePlus", label: "Presence Plus", actor: "Presence Plus Import", origin: "Import from Presence Plus"]
    }
    if (st in ["gentlewakeup", "gentle-wake-up", "wakeup", "wake-up", "gwu"] || (!st && (typeLow.contains("wake") || typeLow.contains("gentle")))) {
        return [key: "gentleWakeUp", label: "Wake-Up / Gentle Wake-Up", actor: "Gentle Wake-Up Import", origin: "Import from Gentle Wake-Up"]
    }
    if (st in ["vacationlighting", "vacation-lighting", "vacationlightingsimulator"] || (!st && (typeLow.contains("vacation lighting") || typeLow.contains("at home simulator")))) {
        return [key: "vacationLighting", label: "Vacation Lighting Simulator", actor: "Vacation Lighting Import", origin: "Import from Vacation Lighting Simulator"]
    }
    if (st in ["webcore", "piston", "webcore-piston"] || (!st && (typeLow.contains("webcore") || typeLow.contains("piston")))) {
        return [key: "webcore", label: "webCoRE", actor: "webCoRE Import", origin: "Import from webCoRE"]
    }
    if (st in ["zonemotioncontrollers", "zone-motion-controllers", "zmc", "motionzone"] || (!st && (typeLow.contains("zone motion") || typeLow.contains("motion zone")))) {
        return [key: "zoneMotionControllers", label: "Zone Motion Controllers", actor: "Zone Motion Controllers Import", origin: "Import from Zone Motion Controllers"]
    }
    return [key: "basicRules", label: "Basic Rule", actor: "Basic Rule Import", origin: "Import from Basic Rules"]
}

Map translateSourceAppStatusToFlow(String sourceType, Map statusData) {
    Map meta = resolveImportSourceMeta(sourceType, statusData)
    Map res = dispatchSourceAppTranslation(meta.key as String, statusData)
    if (res?.success == true && res.document instanceof Map) {
        Map doc = (Map) res.document
        normalizeImportedDecisionElseFlags(doc)
        normalizeImportedFlowOptimizations(doc, (meta.key ?: "").toString())
    }
    return res
}

void normalizeImportedFlowOptimizations(Map doc, String sourceKey = "") {
    if (doc == null) return
    normalizeImportedLoggingCategories(doc)
    consolidateImportedSharedTargetTriggers(doc)
    collapseImportedRedundantTurnOn(doc)
    applyImportedMultiDeviceMetering(doc)
    if (isImportMultiActionCardsEnabled()) {
        consolidateImportedSequentialActions(doc)
    }
    inferImportedRetriggerMode(doc, sourceKey)
}

private String buildImportedTriggerMergeKey(String trigType, Map cfg) {
    Set<String> nonDeviceTypes = ["timeOfDay", "sunriseSunset", "periodic", "systemStart", "systemMode", "hsmStatus", "hsmAlert", "variable"] as Set
    if (!trigType || nonDeviceTypes.contains(trigType) || cfg == null) return null
    if ((cfg.matchMode ?: "any").toString().trim().toLowerCase() != "any") return null
    if (!(cfg.deviceIds instanceof Collection) || ((Collection) cfg.deviceIds).isEmpty()) return null
    TreeMap<String, Object> norm = new TreeMap<String, Object>()
    cfg.each { def k, def v ->
        String ks = (k ?: "").toString()
        if (ks && ks != "deviceIds" && ks != "additionalTriggers" && v != null) {
            norm[ks] = v
        }
    }
    return "${trigType}|${groovy.json.JsonOutput.toJson(norm)}"
}

private void consolidateImportedSharedTargetTriggers(Map doc) {
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    List edges = (doc.edges instanceof List) ? (List) doc.edges : []
    if (nodes.size() < 2 || edges.isEmpty()) return

    Map<String, List<Map>> outEdgesById = [:]
    Set<String> hasIncomingIds = new HashSet<String>()
    edges.each { def eObj ->
        if (!(eObj instanceof Map)) return
        Map e = (Map) eObj
        if (e.from != null) {
            String fk = e.from.toString()
            if (!outEdgesById.containsKey(fk)) outEdgesById[fk] = []
            outEdgesById[fk] << e
        }
        if (e.to != null) {
            hasIncomingIds.add(e.to.toString())
        }
    }

    Map<String, List<Map>> trigsBySharedTarget = new LinkedHashMap<String, List<Map>>()
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if ((n.kind ?: "").toString() != "trigger" || n.disabled == true || n.id == null) return
        String nid = n.id.toString()
        if (hasIncomingIds.contains(nid)) return
        List<Map> outs = outEdgesById[nid] ?: []
        if (outs.size() != 1) return
        Map eOut = outs[0]
        if ((eOut.port ?: "next").toString() != "next" || eOut.to == null) return
        String targetId = eOut.to.toString()
        if (!trigsBySharedTarget.containsKey(targetId)) trigsBySharedTarget[targetId] = []
        trigsBySharedTarget[targetId] << n
    }

    Set<String> dropTrigIds = new HashSet<String>()
    trigsBySharedTarget.each { String targetId, List<Map> group ->
        if (group.size() < 2) return
        List<Map> flatSpecs = []
        group.each { Map t ->
            Map rawCfg = (t.config instanceof Map) ? (Map) t.config : [:]
            List existingSubs = (rawCfg.additionalTriggers instanceof List) ? (List) rawCfg.additionalTriggers : []
            Map cleanBaseCfg = new LinkedHashMap(rawCfg)
            cleanBaseCfg.remove("additionalTriggers")
            flatSpecs << [type: (t.type ?: "switch").toString(), config: cleanBaseCfg]
            existingSubs.each { def subObj ->
                if (subObj instanceof Map) {
                    Map sub = (Map) subObj
                    Map subCfg = new LinkedHashMap((sub.config instanceof Map) ? (Map) sub.config : [:])
                    subCfg.remove("additionalTriggers")
                    flatSpecs << [type: (sub.type ?: "switch").toString(), config: subCfg]
                }
            }
        }

        List<Map> mergedSpecs = []
        Map<String, Map> mergeableByKey = [:]
        flatSpecs.each { Map sp ->
            String spType = (sp.type ?: "switch").toString()
            Map spCfg = (Map) sp.config
            String mKey = buildImportedTriggerMergeKey(spType, spCfg)
            if (mKey != null && mergeableByKey.containsKey(mKey)) {
                Map targetSp = mergeableByKey[mKey]
                Map tCfg = (Map) targetSp.config
                List<Long> combinedIds = new ArrayList<Long>()
                ((Collection) tCfg.deviceIds).each { def d ->
                    if (d != null && d.toString().trim().isLong()) {
                        Long lv = d.toString().trim().toLong()
                        if (!combinedIds.contains(lv)) combinedIds << lv
                    }
                }
                ((Collection) spCfg.deviceIds).each { def d ->
                    if (d != null && d.toString().trim().isLong()) {
                        Long lv = d.toString().trim().toLong()
                        if (!combinedIds.contains(lv)) combinedIds << lv
                    }
                }
                tCfg.deviceIds = combinedIds
            } else {
                Map copySp = [type: spType, config: new LinkedHashMap(spCfg)]
                mergedSpecs << copySp
                if (mKey != null) mergeableByKey[mKey] = copySp
            }
        }

        Map primary = group[0]
        Map firstSpec = mergedSpecs[0]
        primary.type = firstSpec.type
        Map finalPrimaryCfg = new LinkedHashMap((Map) firstSpec.config)
        if (mergedSpecs.size() > 1) {
            List<Map> addList = []
            for (int idx = 1; idx < mergedSpecs.size(); idx++) {
                addList << [
                    id    : "or_${idx}",
                    type  : mergedSpecs[idx].type,
                    config: new LinkedHashMap((Map) mergedSpecs[idx].config)
                ]
            }
            finalPrimaryCfg.additionalTriggers = addList
        }
        primary.config = finalPrimaryCfg

        for (int gIdx = 1; gIdx < group.size(); gIdx++) {
            if (group[gIdx].id != null) dropTrigIds.add(group[gIdx].id.toString())
        }
    }

    if (!dropTrigIds.isEmpty()) {
        nodes.removeAll { def nObj -> (nObj instanceof Map) && nObj.id != null && dropTrigIds.contains(nObj.id.toString()) }
        edges.removeAll { def eObj -> (eObj instanceof Map) && eObj.from != null && dropTrigIds.contains(eObj.from.toString()) }
    }
}

private void normalizeImportedLoggingCategories(Map doc) {
    if (!(doc.logging instanceof Collection)) {
        doc.logging = ["triggers", "actions"]
        return
    }
    Collection rawLogs = (Collection) doc.logging
    if (rawLogs.isEmpty()) return
    Set<String> clean = new LinkedHashSet<String>()
    rawLogs.each { def item ->
        String cat = (item ?: "").toString().trim().toLowerCase()
        if (cat == "triggers" || cat == "trigger" || cat == "conditions") clean.add("triggers")
        else if (cat == "actions" || cat == "action" || cat == "waits") clean.add("actions")
    }
    if (clean.isEmpty()) {
        clean.add("triggers")
        clean.add("actions")
    }
    doc.logging = new ArrayList<String>(clean)
}

private boolean actionSpecWakesDevices(String actType, Map cfg) {
    if (cfg == null) return false
    if (brParseInt(cfg.delaySeconds, 0) > 0 || brParseInt(cfg.randomPickCount, 0) > 0) return false
    if (actType == "setLevel") {
        boolean hasVar = (cfg.levelVar != null && cfg.levelVar.toString().trim() != "")
        return hasVar || brParseInt(cfg.level, 100) > 0
    }
    if (actType == "setColor") {
        return brParseInt(cfg.level, 100) > 0
    }
    if (actType == "setColorTemperature") {
        boolean hasVar = (cfg.levelVar != null && cfg.levelVar.toString().trim() != "")
        boolean hasExplicitLvl = (cfg.level != null && cfg.level.toString().trim() != "" && brParseInt(cfg.level, 0) > 0)
        return hasVar || hasExplicitLvl
    }
    return false
}

private void collapseImportedRedundantTurnOn(Map doc) {
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    List edges = (doc.edges instanceof List) ? (List) doc.edges : []
    if (nodes.isEmpty()) return

    // 1. Collapse adjacent turnOn -> setLevel/setColor/setColorTemperature specs inside multi-action nodes
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if (n.kind != "action" || n.disabled == true) return
        Map nCfg = (n.config instanceof Map) ? (Map) n.config : null
        if (nCfg == null || !(nCfg.actions instanceof List) || ((List) nCfg.actions).size() < 2) return
        List<Map> subActs = ((List) nCfg.actions).findAll { it instanceof Map }.collect { (Map) it }
        List<Map> collapsedSubs = []
        int idx = 0
        while (idx < subActs.size()) {
            Map cur = subActs[idx]
            String cType = (cur.type ?: "").toString()
            Map cCfg = (cur.config instanceof Map) ? (Map) cur.config : cur
            if (idx + 1 < subActs.size() && cType == "turnOn" && brParseInt(cCfg.delaySeconds, 0) <= 0 && brParseInt(cCfg.autoOffSeconds, 0) <= 0 && brParseInt(cCfg.randomPickCount, 0) <= 0) {
                Map nxt = subActs[idx + 1]
                String nxType = (nxt.type ?: "").toString()
                Map nxCfg = (nxt.config instanceof Map) ? (Map) nxt.config : nxt
                if (actionSpecWakesDevices(nxType, nxCfg)) {
                    List<Long> onIds = brSortedLongs(cCfg.deviceIds)
                    Set<Long> wakeIds = new HashSet<Long>(brSortedLongs(nxCfg.deviceIds))
                    List<Long> remIds = onIds.findAll { !wakeIds.contains(it) }
                    if (remIds.isEmpty()) {
                        idx++
                        continue
                    } else if (remIds.size() < onIds.size()) {
                        cCfg.deviceIds = remIds
                    }
                }
            }
            collapsedSubs << cur
            idx++
        }
        nCfg.actions = collapsedSubs
    }

    // 2. Collapse sequential turnOn -> setLevel/setColor/setColorTemperature DAG action nodes
    boolean changed = true
    int guard = 0
    while (changed && guard < 30) {
        changed = false
        guard++
        Map<String, Map> nodeById = [:]
        nodes.each { def nObj ->
            if (nObj instanceof Map && nObj.id != null) nodeById[nObj.id.toString()] = (Map) nObj
        }
        Map<String, List<Map>> outEdgesById = [:]
        edges.each { def eObj ->
            if (eObj instanceof Map && eObj.from != null) {
                String fk = eObj.from.toString()
                if (!outEdgesById.containsKey(fk)) outEdgesById[fk] = []
                outEdgesById[fk] << (Map) eObj
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            def nObj = nodes[i]
            if (!(nObj instanceof Map)) continue
            Map n = (Map) nObj
            if (n.kind != "action" || n.disabled == true || (n.type ?: "").toString() != "turnOn") continue
            Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
            if (cfg.actions instanceof List && ((List) cfg.actions).size() > 1) continue
            if (brParseInt(cfg.delaySeconds, 0) > 0 || brParseInt(cfg.autoOffSeconds, 0) > 0 || brParseInt(cfg.randomPickCount, 0) > 0) continue

            String nid = (n.id ?: "").toString()
            List<Map> outs = outEdgesById[nid] ?: []
            if (outs.size() != 1) continue
            Map eOut = outs[0]
            if (((eOut.port ?: "next").toString() != "next") || eOut.to == null) continue

            String nextId = eOut.to.toString()
            Map nextNode = nodeById[nextId]
            if (nextNode == null || nextNode.kind != "action" || nextNode.disabled == true) continue
            Map nxCfg = (nextNode.config instanceof Map) ? (Map) nextNode.config : [:]
            if (nxCfg.actions instanceof List && ((List) nxCfg.actions).size() > 1) continue
            if (!actionSpecWakesDevices((nextNode.type ?: "").toString(), nxCfg)) continue

            List<Long> onIds = brSortedLongs(cfg.deviceIds)
            Set<Long> wakeIds = new HashSet<Long>(brSortedLongs(nxCfg.deviceIds))
            if (onIds.isEmpty() || wakeIds.isEmpty()) continue
            List<Long> remIds = onIds.findAll { !wakeIds.contains(it) }
            if (remIds.size() == onIds.size()) continue

            if (remIds.isEmpty()) {
                edges.each { def eInObj ->
                    if (eInObj instanceof Map && eInObj.to?.toString() == nid) {
                        ((Map) eInObj).to = nextId
                    }
                }
                edges.removeAll { def eRm -> (eRm instanceof Map) && eRm.from?.toString() == nid && eRm.to?.toString() == nextId }
                nodes.remove(i)
                changed = true
                break
            } else {
                cfg.deviceIds = remIds
                n.config = cfg
            }
        }
    }
}

private void applyImportedMultiDeviceMetering(Map doc) {
    Set<String> meterTypes = ["turnOn", "turnOff", "toggle", "setLevel", "setColor", "setColorTemperature", "setModeLighting", "restoreDevices"] as Set
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if (n.kind != "action") return
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
            ((List) cfg.actions).each { def spObj ->
                if (!(spObj instanceof Map)) return
                Map sp = (Map) spObj
                String st = (sp.type ?: "").toString()
                Map sCfg = (sp.config instanceof Map) ? (Map) sp.config : sp
                if (meterTypes.contains(st) && (sCfg.meteringMs == null || sCfg.meteringMs.toString().trim() == "") && brSortedLongs(sCfg.deviceIds).size() >= 3) {
                    sCfg.meteringMs = 100
                }
            }
        } else {
            String at = (n.type ?: "").toString()
            if (meterTypes.contains(at) && (cfg.meteringMs == null || cfg.meteringMs.toString().trim() == "") && brSortedLongs(cfg.deviceIds).size() >= 3) {
                cfg.meteringMs = 100
                n.config = cfg
            }
            if (cfg.additionalActions instanceof List) {
                ((List) cfg.additionalActions).each { def spObj ->
                    if (!(spObj instanceof Map)) return
                    Map sp = (Map) spObj
                    String st = (sp.type ?: "").toString()
                    Map sCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                    if (meterTypes.contains(st) && (sCfg.meteringMs == null || sCfg.meteringMs.toString().trim() == "") && brSortedLongs(sCfg.deviceIds).size() >= 3) {
                        sCfg.meteringMs = 100
                        sp.config = sCfg
                    }
                }
            }
        }
    }
}

private Boolean hasInlineActionDelay(Map actNode) {
    if (actNode == null) return false
    Map cfg = (actNode.config instanceof Map) ? (Map) actNode.config : [:]
    if (brParseInt(cfg.delaySeconds, 0) > 0) return true
    if (cfg.additionalActions instanceof List) {
        return ((List) cfg.additionalActions).any { def sub ->
            (sub instanceof Map) && (sub.config instanceof Map) && brParseInt(((Map) sub.config).delaySeconds, 0) > 0
        }
    }
    return false
}

private void consolidateImportedSequentialActions(Map doc) {
    List nodes = (doc?.nodes instanceof List) ? (List) doc.nodes : null
    List edges = (doc?.edges instanceof List) ? (List) doc.edges : null
    if (!nodes || !edges || nodes.size() < 2) return

    int seq = 0
    boolean changed = true
    int guard = 0
    while (changed && guard < 120) {
        changed = false
        guard++
        Map<String, Map> nodeById = new LinkedHashMap<String, Map>()
        nodes.each { def nObj ->
            if (nObj instanceof Map && ((Map) nObj).id != null) {
                nodeById[((Map) nObj).id.toString()] = (Map) nObj
            }
        }
        Map<String, List<Map>> outById = new LinkedHashMap<String, List<Map>>()
        Map<String, List<Map>> inById = new LinkedHashMap<String, List<Map>>()
        edges.each { def eObj ->
            if (!(eObj instanceof Map)) return
            Map e = (Map) eObj
            String f = (e.from ?: "").toString()
            String t = (e.to ?: "").toString()
            if (f) {
                if (!outById.containsKey(f)) outById[f] = []
                outById[f] << e
            }
            if (t) {
                if (!inById.containsKey(t)) inById[t] = []
                inById[t] << e
            }
        }

        for (int i = 0; i < nodes.size(); i++) {
            if (!(nodes[i] instanceof Map)) continue
            Map a = (Map) nodes[i]
            String aId = (a.id ?: "").toString()
            String aType = (a.type ?: "").toString()
            if (!aId || a.kind != "action" || a.disabled == true || aType == "repeatAction" || hasInlineActionDelay(a)) continue

            List<Map> aOut = outById[aId] ?: []
            if (aOut.size() != 1 || (aOut[0].port ?: "next").toString() != "next") continue
            String bId = (aOut[0].to ?: "").toString()
            if (!bId || bId == aId) continue

            Map b = nodeById[bId]
            if (b == null || b.kind != "action" || b.disabled == true) continue
            String bType = (b.type ?: "").toString()
            if (!bType || bType == "repeatAction" || hasInlineActionDelay(b)) continue

            List<Map> bIn = inById[bId] ?: []
            if (bIn.size() != 1) continue

            Map aCfg = (a.config instanceof Map) ? new LinkedHashMap((Map) a.config) : new LinkedHashMap()
            List addList = (aCfg.additionalActions instanceof List) ? new ArrayList((List) aCfg.additionalActions) : []
            if ((1 + addList.size()) >= 8) continue

            Map bCfgRaw = (b.config instanceof Map) ? new LinkedHashMap((Map) b.config) : new LinkedHashMap()
            List bTrailing = (bCfgRaw.additionalActions instanceof List) ? new ArrayList((List) bCfgRaw.additionalActions) : []
            bCfgRaw.remove("additionalActions")

            addList << [
                id    : "then_${++seq}",
                type  : bType,
                config: bCfgRaw
            ]
            bTrailing.each { def subObj ->
                if (subObj instanceof Map) {
                    Map sub = (Map) subObj
                    Map sCfg = (sub.config instanceof Map) ? new LinkedHashMap((Map) sub.config) : new LinkedHashMap()
                    sCfg.remove("additionalActions")
                    addList << [
                        id    : (sub.id ?: "then_${++seq}").toString(),
                        type  : (sub.type ?: "turnOn").toString(),
                        config: sCfg
                    ]
                }
            }
            aCfg.additionalActions = addList
            a.config = aCfg

            String aLbl = (a.label ?: "").toString().trim()
            String bLbl = (b.label ?: "").toString().trim()
            if (aLbl && bLbl && !aLbl.contains(" + ") && (aLbl.length() + bLbl.length()) <= 54) {
                a.label = "${aLbl} + ${bLbl}"
            }

            edges.removeAll { def eRm -> (eRm instanceof Map) && eRm.from?.toString() == aId && eRm.to?.toString() == bId }
            edges.each { def eOutObj ->
                if (eOutObj instanceof Map && eOutObj.from?.toString() == bId) {
                    ((Map) eOutObj).from = aId
                }
            }
            nodes.removeAll { def nRm -> (nRm instanceof Map) && ((Map) nRm).id?.toString() == bId }
            changed = true
            break
        }
    }
}

private void collectReqOffGatedSwitchIds(Map grp, Set<Long> acc, int depth = 0) {
    if (grp == null || depth > 5 || grp.negate == true) return
    if (grp.conditions instanceof List) {
        ((List) grp.conditions).each { def cObj ->
            if (!(cObj instanceof Map)) return
            Map c = (Map) cObj
            if ((c.type ?: "").toString() == "switch") {
                Map cfg = (c.config instanceof Map) ? (Map) c.config : c
                if ((cfg.state ?: "").toString().toLowerCase() == "off") {
                    acc.addAll(brSortedLongs(cfg.deviceIds))
                }
            }
        }
    }
    if (grp.groups instanceof List) {
        ((List) grp.groups).each { def sg ->
            if (sg instanceof Map) collectReqOffGatedSwitchIds((Map) sg, acc, depth + 1)
        }
    }
}

private void inferImportedRetriggerMode(Map doc, String sourceKey = "") {
    String curMode = (doc.retriggerMode ?: "restart").toString().trim().toLowerCase()
    if (curMode != "restart" || sourceKey == "autoOffTimer") return

    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    List edges = (doc.edges instanceof List) ? (List) doc.edges : []
    List<Map> activeTrigs = []
    Map<String, Map> nodeById = [:]
    boolean hasAnyWaitOrRepeat = false
    boolean hasCapture = false
    boolean hasRestore = false
    boolean hasCancelWaits = false
    boolean hasTurnOffOrDim = false
    Set<Long> targetLightIds = new HashSet<Long>()
    Set<String> lightActionTypes = ["turnOn", "turnOff", "toggle", "setLevel", "setColor", "setColorTemperature", "setModeLighting"] as Set

    Closure inspectActSpec = { String aType, Map aCfg ->
        if (aType == "repeatAction" || brParseInt(aCfg?.delaySeconds, 0) > 0) hasAnyWaitOrRepeat = true
        if (aType == "captureDevices") hasCapture = true
        if (aType == "restoreDevices") hasRestore = true
        if (aType == "cancelPendingWaits") hasCancelWaits = true
        if (aType in ["turnOff", "setLevel"]) hasTurnOffOrDim = true
        if (lightActionTypes.contains(aType)) targetLightIds.addAll(brSortedLongs(aCfg?.deviceIds))
    }

    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if (n.id != null) nodeById[n.id.toString()] = n
        if (n.disabled == true) return
        String k = (n.kind ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (k == "trigger") {
            activeTrigs << n
        } else if (k == "wait") {
            hasAnyWaitOrRepeat = true
        } else if (k == "action") {
            if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
                ((List) cfg.actions).each { def sp ->
                    if (sp instanceof Map) inspectActSpec((sp.type ?: "").toString(), (sp.config instanceof Map) ? (Map) sp.config : (Map) sp)
                }
            } else {
                inspectActSpec((n.type ?: "").toString(), cfg)
            }
        }
    }

    if (!hasAnyWaitOrRepeat || activeTrigs.isEmpty()) return

    Map<String, List<String>> adj = [:]
    edges.each { def eObj ->
        if (eObj instanceof Map && eObj.from != null && eObj.to != null) {
            String fk = eObj.from.toString()
            if (!adj.containsKey(fk)) adj[fk] = []
            adj[fk] << eObj.to.toString()
        }
    }

    // 1. Disjoint multi-lane flows with waits/repeats (e.g. wet repeat lane + dry cancel lane) -> "parallel"
    if (activeTrigs.size() >= 2) {
        List<Set<String>> laneReachSets = []
        activeTrigs.each { Map t ->
            String tid = (t.id ?: "").toString()
            Set<String> reached = new HashSet<String>()
            List<String> queue = new ArrayList<String>(adj[tid] ?: [])
            while (!queue.isEmpty()) {
                String cur = queue.remove(0)
                if (reached.add(cur)) {
                    (adj[cur] ?: []).each { String nxt -> if (!reached.contains(nxt)) queue << nxt }
                }
            }
            if (!reached.isEmpty()) {
                Set<String> mergedInto = laneReachSets.find { Set<String> ex -> !Collections.disjoint(ex, reached) }
                if (mergedInto != null) mergedInto.addAll(reached)
                else laneReachSets << reached
            }
        }
        if (laneReachSets.size() >= 2) {
            doc.retriggerMode = "parallel"
            return
        }
    }

    // 2. Single-lane Capture -> Wait/Delay -> Restore alert flows -> "ignore" (protects captured pre-alert state)
    if (hasCapture && hasRestore && !hasCancelWaits) {
        doc.retriggerMode = "ignore"
        return
    }

    // 3. Single-lane occupancy hold flows without a Required Expression 'Switch is Off' gate on target lights -> "ignore"
    Set<String> occupancyTrigTypes = ["motion", "contact", "presence", "acceleration", "shock", "sound"] as Set
    boolean allOccupancyTrigs = activeTrigs.every { Map t ->
        Map tCfg = (t.config instanceof Map) ? (Map) t.config : [:]
        if (tCfg.additionalTriggers instanceof List && !((List) tCfg.additionalTriggers).isEmpty()) {
            return ((List) tCfg.additionalTriggers).every { def st -> (st instanceof Map) && occupancyTrigTypes.contains((st.type ?: "").toString()) } && occupancyTrigTypes.contains((t.type ?: "").toString())
        }
        return occupancyTrigTypes.contains((t.type ?: "").toString())
    }
    if (allOccupancyTrigs && hasTurnOffOrDim && !hasCancelWaits) {
        Set<Long> reqOffIds = new HashSet<Long>()
        Map req = (doc.requiredExpression instanceof Map) ? (Map) doc.requiredExpression : null
        if (req != null && req.enabled == true) {
            collectReqOffGatedSwitchIds(req, reqOffIds, 0)
        }
        boolean hasTargetOffGate = !targetLightIds.isEmpty() && targetLightIds.any { reqOffIds.contains(it) }
        if (!hasTargetOffGate) {
            doc.retriggerMode = "ignore"
        }
    }
}

void normalizeImportedDecisionElseFlags(Map doc) {
    if (doc == null) return
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    List edges = (doc.edges instanceof List) ? (List) doc.edges : []
    Set<String> nodesWithElseEdge = new HashSet<String>()
    edges.each { def eObj ->
        if (eObj instanceof Map && (eObj.port ?: "").toString() == "else" && eObj.from != null) {
            nodesWithElseEdge.add(eObj.from.toString())
        }
    }
    nodes.each { def nObj ->
        if (!(nObj instanceof Map)) return
        Map n = (Map) nObj
        if (n.kind == "decision") {
            Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
            cfg.hasElse = nodesWithElseEdge.contains((n.id ?: "").toString())
            n.config = cfg
        }
    }
}

private Map dispatchSourceAppTranslation(String sourceKey, Map statusData) {
    switch (sourceKey) {
        case "abcButtonController":
            return translateAbcButtonControllerStatusToFlow(statusData)
        case "autoLock":
            return translateAutoLockStatusToFlow(statusData)
        case "autoOffTimer":
            return translateAutoOffTimerStatusToFlow(statusData)
        case "batteryMonitor":
            return translateBatteryMonitorStatusToFlow(statusData)
        case "buttonControllers":
            return translateButtonControllerStatusToFlow(statusData)
        case "circadianDaylight":
            return translateCircadianDaylightStatusToFlow(statusData)
        case "colorAnimation":
            return translateColorAnimationStatusToFlow(statusData)
        case "combinedPresence":
            return translateCombinedPresenceStatusToFlow(statusData)
        case "dayLights":
            return translateDayLightsStatusToFlow(statusData)
        case "deviceActivityCheck":
            return translateDeviceActivityCheckStatusToFlow(statusData)
        case "dimmerButtonController":
            return translateDimmerButtonControllerStatusToFlow(statusData)
        case "eventEngine":
            return translateEventEngineStatusToFlow(statusData)
        case "gentleWakeUp":
            return translateGentleWakeUpStatusToFlow(statusData)
        case "group21":
            return translateGroup21StatusToFlow(statusData)
        case "holidayLighting":
            return translateHolidayLightingStatusToFlow(statusData)
        case "hsmBuiltIn":
            return translateHsmBuiltInStatusToFlow(statusData)
        case "hsmCustomRules":
            return translateHsmCustomRuleStatusToFlow(statusData)
        case "hvacContactAutoOff":
            return translateHvacContactAutoOffStatusToFlow(statusData)
        case "laundryMonitor":
            return translateLaundryMonitorStatusToFlow(statusData)
        case "mirrorSwitchBindings":
            return translateMirrorSwitchBindingsStatusToFlow(statusData)
        case "modeManager":
            return translateModeManagerStatusToFlow(statusData)
        case "motionModeLighting":
            return translateMotionModeLightingStatusToFlow(statusData)
        case "notifier":
            return translateNotifierStatusToFlow(statusData)
        case "oneAtATime":
            return translateOneAtATimeStatusToFlow(statusData)
        case "powerEnergyManager":
            return translatePowerEnergyManagerStatusToFlow(statusData)
        case "presencePlus":
            return translatePresencePlusStatusToFlow(statusData)
        case "roomLighting":
            return translateRoomLightingStatusToFlow(statusData)
        case "ruleMachine":
            return translateRuleMachine51StatusToFlow(statusData)
        case "ruleMachineLegacy":
            return translateRuleMachineLegacyStatusToFlow(statusData)
        case "scene12":
            return translateScene12StatusToFlow(statusData)
        case "sceneTransition":
            return translateSceneTransitionStatusToFlow(statusData)
        case "simpleAutomationRules":
            return translateSimpleAutomationRuleStatusToFlow(statusData)
        case "smarterHumidityFan":
            return translateSmarterHumidityFanStatusToFlow(statusData)
        case "thermostatController":
            return translateThermostatControllerStatusToFlow(statusData)
        case "thermostatScheduler":
            return translateThermostatSchedulerStatusToFlow(statusData)
        case "vacationLighting":
            return translateVacationLightingStatusToFlow(statusData)
        case "visualRuleBuilder":
            return translateVrb2StatusToFlow(statusData)
        case "webcore":
            return translateWebCoreStatusToFlow(statusData)
        case "zoneMotionControllers":
            return translateZoneMotionControllerStatusToFlow(statusData)
        default:
            return translateBasicRuleStatusToFlow(statusData)
    }
}

Map analyzeSourceAppsBatch(String sourceType, List items) {
    Map<Long, String> baseDevLabels = new LinkedHashMap<Long, String>()
    try {
        getAuthorizedDeviceMap().each { Long dId, def dev ->
            if (dId != null && dev != null) {
                String dn = (dev.displayName ?: dev.label ?: dev.name ?: "").toString().trim()
                if (dn) baseDevLabels[dId] = dn
            }
        }
    } catch (Exception ignored) {}

    List<Map> existingFlows = []
    getFlowChildAppsSorted().each { child ->
        try {
            Map doc = child.getFlowDocument()
            if (doc != null) {
                existingFlows << [
                    id      : (child.id as Long),
                    name    : child.getCleanFlowName(),
                    doc     : doc,
                    exactSig: computeFlowContentSignature(doc),
                    features: extractFlowComparisonFeatures(doc)
                ]
            }
        } catch (Exception ex) {
            warnLog("Flow #${child?.id} comparison prep error: ${ex.message}")
        }
    }

    List<Map> analyzed = []
    items.each { def rawItem ->
        if (!(rawItem instanceof Map)) return
        Map statusData = (Map) rawItem
        Map meta = resolveImportSourceMeta(sourceType, statusData)
        Map inst = (statusData.installedApp instanceof Map) ? (Map) statusData.installedApp : [:]
        Long srcId = (inst.id != null && inst.id.toString().isLong()) ? inst.id.toString().toLong() : null

        Map translated
        try {
            translated = translateSourceAppStatusToFlow(meta.key as String, statusData)
        } catch (Exception e) {
            analyzed << [sourceAppId: srcId, canImport: false, alreadyImported: false, matchPercent: 0, matchDiffs: [], error: "Parse error: ${e.message}"]
            return
        }
        if (translated.success != true) {
            analyzed << [sourceAppId: srcId, canImport: false, alreadyImported: false, matchPercent: 0, matchDiffs: [], error: (translated.error ?: "Unsupported ${meta.label} configuration.")]
            return
        }

        Map doc = (Map) translated.document
        Map<Long, String> devLabels = (translated.deviceLabels instanceof Map) ? (Map<Long, String>) translated.deviceLabels : [:]
        Map<Long, String> mergedDevLabels = new LinkedHashMap<Long, String>(baseDevLabels)
        mergedDevLabels.putAll(devLabels)

        Map val = validateFlowDocument(doc, null)
        if (!val.valid) {
            List<String> enrichedErrors = ((val.validationErrors instanceof List) ? (List) val.validationErrors : []).collect { def errObj ->
                String msg = errObj.toString()
                mergedDevLabels.each { Long dId, String dLbl ->
                    msg = msg.replace("Device ID ${dId} ", "Device ID ${dId} ('${dLbl}') ")
                }
                return msg
            }
            analyzed << [sourceAppId: srcId, canImport: false, alreadyImported: false, matchPercent: 0, matchDiffs: [], error: enrichedErrors.join("; ")]
            return
        }

        List<String> ruleWarnings = (translated.warnings instanceof List) ? ((List) translated.warnings).collect { it.toString() } : []
        String candExact = computeFlowContentSignature(doc)
        Map exactHit = existingFlows.find { Map ex -> ex.exactSig == candExact }
        if (exactHit != null) {
            analyzed << [
                sourceAppId    : srcId,
                canImport      : false,
                alreadyImported: true,
                matchPercent   : 100,
                matchedFlowId  : exactHit.id,
                matchedFlowName: exactHit.name,
                matchDiffs     : [],
                warnings       : ruleWarnings
            ]
            return
        }

        Set<String> candFeatures = extractFlowComparisonFeatures(doc)
        int bestPct = 0
        Map bestEx = null
        existingFlows.each { Map ex ->
            int pct = computeFeatureSetDicePercent(candFeatures, (Set<String>) ex.features)
            if (pct >= 100) pct = 99
            if (pct > bestPct) {
                bestPct = pct
                bestEx = ex
            }
        }
        List<String> diffs = (bestEx != null && bestPct > 0)
            ? buildClosestMatchDifferences(doc, (Map) bestEx.doc, mergedDevLabels)
            : []
        analyzed << [
            sourceAppId    : srcId,
            canImport      : true,
            alreadyImported: false,
            matchPercent   : bestPct,
            matchedFlowId  : (bestEx?.id as Long),
            matchedFlowName: (bestEx?.name as String),
            matchDiffs     : diffs,
            warnings       : ruleWarnings
        ]
    }
    return [success: true, results: analyzed]
}

int computeFeatureSetDicePercent(Set<String> a, Set<String> b) {
    if (!a || !b || a.isEmpty() || b.isEmpty()) return 0
    int shared = 0
    boolean hasSubstantiveOverlap = false
    a.each { def tok ->
        String s = tok.toString()
        if (b.contains(s)) {
            shared++
            if (s != "REQ:NONE" && s != "T_STAYS:0" && s != "W_STAYS:0" && !s.startsWith("T_TYPE:") && !s.startsWith("W_TYPE:") && !s.startsWith("REQ_TYPE:")) {
                hasSubstantiveOverlap = true
            }
        }
    }
    if (shared == 0 || !hasSubstantiveOverlap) return 0
    return Math.min(Math.max((int) Math.round((200.0d * shared) / (a.size() + b.size())), 0), 99)
}

Set<String> collectPostWaitNodeIdSet(Map doc) {
    Set<String> postWait = new HashSet<String>()
    if (doc == null) return postWait
    List rawNodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    Map<String, List<String>> adj = new LinkedHashMap<String, List<String>>()
    if (doc.edges instanceof List) {
        ((List) doc.edges).each { def e ->
            if (e instanceof Map && e.from != null && e.to != null) {
                String fId = e.from.toString()
                List<String> list = adj[fId]
                if (list == null) {
                    list = []
                    adj[fId] = list
                }
                list << e.to.toString()
            }
        }
    }
    List<String> queue = []
    rawNodes.each { def nObj ->
        if (nObj instanceof Map && nObj.kind == "wait" && nObj.id != null) {
            queue << nObj.id.toString()
        }
    }
    Set<String> visited = new HashSet<String>()
    while (!queue.isEmpty()) {
        String cur = queue.remove(0)
        if (visited.contains(cur)) continue
        visited.add(cur)
        (adj[cur] ?: []).each { String nx ->
            postWait.add(nx)
            if (!visited.contains(nx)) queue << nx
        }
    }
    return postWait
}

String formatDurationCompact(int totalSeconds) {
    if (totalSeconds <= 0) return "0s"
    int h = (int) (totalSeconds / 3600)
    int m = (int) ((totalSeconds % 3600) / 60)
    int s = totalSeconds % 60
    List<String> parts = []
    if (h > 0) parts << "${h}h"
    if (m > 0) parts << "${m}m"
    if (s > 0 || parts.isEmpty()) parts << "${s}s"
    return parts.join(" ")
}

String formatSolarOrClockPoint(String pointType, String clockTime, int offsetMin) {
    String pt = (pointType ?: "clock").toString().toLowerCase()
    if (pt == "sunrise" || pt == "sunset") {
        String cap = pt.capitalize()
        if (offsetMin == 0) return cap
        return offsetMin > 0 ? "${cap} +${offsetMin}m" : "${cap} ${offsetMin}m"
    }
    return brNormalizeHHmm(clockTime, "00:00")
}

String describeFlowConditionHuman(Map c, Map<Long, String> devLabels) {
    String cType = (c.type ?: "").toString().trim()
    Map cfg = (c.config instanceof Map) ? (Map) c.config : c
    List<Long> devs = brSortedLongs(cfg.deviceIds)
    String devTxt = devs.isEmpty() ? "" : brSummarizeDevs(devs, devLabels)

    if (cType == "timeBetween") {
        String sTxt = formatSolarOrClockPoint((cfg.startType ?: "clock").toString(), (cfg.startTime ?: "00:00").toString(), brParseInt(cfg.startOffsetMinutes, 0))
        String eTxt = formatSolarOrClockPoint((cfg.endType ?: "clock").toString(), (cfg.endTime ?: "00:00").toString(), brParseInt(cfg.endOffsetMinutes, 0))
        return "Time ${sTxt}–${eTxt}"
    }
    if (cType == "daysOfWeek") {
        Map<Integer, String> dayNames = [1: "Mon", 2: "Tue", 3: "Wed", 4: "Thu", 5: "Fri", 6: "Sat", 7: "Sun"]
        List<String> ds = brParseIntList(cfg.days).sort().collect { Integer d -> dayNames[d] ?: d.toString() }
        return "Days: ${ds.join(', ')}"
    }
    if (cType == "systemMode") {
        List names = (cfg.modes instanceof Collection && !((Collection) cfg.modes).isEmpty()) ? (List) cfg.modes : brSortedLongs(cfg.modeIds)
        return "Mode ${cfg.negate == true ? 'NOT in ' : 'in '}${names.join(', ')}"
    }
    if (cType == "hsmStatus") {
        return "HSM in ${brExtractHsmStatuses(cfg.statuses ?: cfg.status).join(', ')}"
    }
    if (cType == "deviceActivity") {
        int h = brParseInt(cfg.hours, 24)
        int m = brParseInt(cfg.minutes, 0)
        String opLbl = (cfg.operator?.toString() == "activeWithin") ? "active within" : "inactive >="
        return "${devTxt ?: 'Devices'} ${opLbl} ${h > 0 ? h + 'h' : ''}${m > 0 ? (h > 0 ? ' ' : '') + m + 'm' : ''}"
    }
    if (NUMERIC_DEVICE_TYPES.contains(cType)) {
        Map<String, String> opSym = [lt: "<", lte: "<=", gt: ">", gte: ">=", eq: "=", neq: "!=", changes: "changes"]
        String op = (cfg.operator?.toString() == "changes") ? "changes" : brNormalizeNumericOp(cfg.operator, "lte")
        String sym = opSym[op] ?: op
        String val = (op == "changes") ? "" : " ${brCanonicalNumStr(cfg.value)}"
        return "${cType.capitalize()} ${sym}${val}${devTxt ? ' (' + devTxt + ')' : ''}"
    }
    if (BINARY_DEVICE_TYPES.contains(cType)) {
        String st = (cfg.state ?: cfg.value ?: "").toString().trim()
        return "${devTxt ?: cType.capitalize()} is ${st}"
    }
    return (c.label ?: cType ?: "Condition").toString()
}

String describeFlowNodeHuman(Map n, Map<Long, String> devLabels, boolean afterWait = false) {
    String kind = (n.kind ?: "").toString().trim()
    String type = (n.type ?: "").toString().trim()
    Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
    List<Long> devs = brSortedLongs(cfg.deviceIds ?: (cfg.deviceId != null ? [cfg.deviceId] : []))
    String devTxt = devs.isEmpty() ? "" : brSummarizeDevs(devs, devLabels)
    String suffix = afterWait ? " (after wait)" : ""

    String disPfx = (n.disabled == true) ? "[Disabled] " : ""

    if (kind == "trigger") {
        if (BINARY_DEVICE_TYPES.contains(type)) {
            String evt = (cfg.event ?: "changes").toString().trim()
            String evTp = (cfg.eventType ?: "").toString().trim().toLowerCase()
            String evTpTxt = (evTp in ["physical", "digital"]) ? " (${evTp})" : ""
            int st = Math.max(brParseInt(cfg.staysSeconds, 0), 0)
            String staysTxt = st > 0 ? " stays ${formatDurationCompact(st)}" : ""
            return "${disPfx}${devTxt ?: type.capitalize()} ${evt}${evTpTxt}${staysTxt}"
        }
        if (NUMERIC_DEVICE_TYPES.contains(type)) {
            Map<String, String> opSym = [lt: "<", lte: "<=", gt: ">", gte: ">=", eq: "=", neq: "!=", changes: "changes"]
            String op = (cfg.operator?.toString() == "changes") ? "changes" : brNormalizeNumericOp(cfg.operator, "lte")
            String sym = opSym[op] ?: op
            String val = (op == "changes") ? "" : " ${brCanonicalNumStr(cfg.value)}"
            String evTp = (cfg.eventType ?: "").toString().trim().toLowerCase()
            String evTpTxt = (evTp in ["physical", "digital"]) ? " (${evTp})" : ""
            return "${disPfx}${type.capitalize()} ${sym}${val}${evTpTxt}${devTxt ? ' (' + devTxt + ')' : ''}"
        }
        if (type == "timeOfDay") {
            String tVar = (cfg.timeVariable ?: "").toString().trim()
            if (cfg.timeSource?.toString() == "variable" || tVar != "") {
                return "${disPfx}At \$${tVar ?: 'timeVar'}"
            }
            return "${disPfx}At ${brNormalizeHHmm(cfg.time, '00:00')}"
        }
        if (type == "periodic") {
            String cronEx = (cfg.cronExpression ?: "").toString().trim()
            if (cronEx) return "${disPfx}Cron ${cronEx}"
            return "${disPfx}Every ${brParseInt(cfg.everyValue, 1)} ${(cfg.everyUnit ?: 'minutes')}"
        }
        if (type == "sunriseSunset") {
            return "At ${formatSolarOrClockPoint((cfg.anchor ?: 'sunset').toString(), '00:00', brParseInt(cfg.offsetMinutes, 0))}"
        }
        if (type == "button") {
            int bNo = brParseInt(cfg.buttonNumber, 0)
            String evt = (cfg.event ?: "pushed").toString()
            return "${bNo > 0 ? 'Button #' + bNo : 'Button'} ${evt}${devTxt ? ' (' + devTxt + ')' : ''}"
        }
        if (type == "systemMode") {
            List names = (cfg.modes instanceof Collection && !((Collection) cfg.modes).isEmpty()) ? (List) cfg.modes : brSortedLongs(cfg.modeIds)
            List fromNames = (cfg.fromModes instanceof Collection && !((Collection) cfg.fromModes).isEmpty()) ? (List) cfg.fromModes : brSortedLongs(cfg.fromModeIds)
            if (!fromNames.isEmpty()) {
                return "Mode ${fromNames.join(', ')} -> ${names.join(', ')}"
            }
            return "Mode becomes ${cfg.negate == true ? 'NOT ' : ''}${names.join(', ')}"
        }
        if (type == "systemStart") {
            return "System Start (Hub Reboot)"
        }
    }

    if (kind == "wait") {
        if (type == "delay") {
            int sec = (brParseInt(cfg.hours, 0) * 3600) + (brParseInt(cfg.minutes, 0) * 60) + brParseInt(cfg.seconds, 0)
            if (sec == 0 && cfg.staysSeconds != null) sec = brParseInt(cfg.staysSeconds, 0)
            return "Delay ${formatDurationCompact(sec)}"
        }
        if (type == "waitUntilTime") {
            String tVar = (cfg.timeVariable ?: "").toString().trim()
            if (cfg.timeType?.toString() == "variable" || tVar != "") {
                return "${disPfx}Wait until \$${tVar ?: 'timeVar'}"
            }
            return "${disPfx}Wait until ${formatSolarOrClockPoint((cfg.timeType ?: 'clock').toString(), (cfg.time ?: '00:00').toString(), brParseInt(cfg.offsetMinutes, 0))}"
        }
        if (type == "waitForConditions") {
            List cList = (cfg.conditions instanceof List) ? (List) cfg.conditions : []
            List<String> cs = cList.findAll { it instanceof Map }.collect { describeFlowConditionHuman((Map) it, devLabels) }
            int st = Math.max(brParseInt(cfg.staysSeconds, 0), 0)
            String staysTxt = st > 0 ? " stays ${formatDurationCompact(st)}" : ""
            return "Wait for ${cs.join(' & ')}${staysTxt}"
        }
    }

    if (kind == "decision") {
        List branches = (cfg.branches instanceof List) ? (List) cfg.branches : []
        List<String> bs = branches.findAll { it instanceof Map }.collect { Map b ->
            List bc = (b.conditions instanceof List) ? (List) b.conditions : []
            bc.findAll { it instanceof Map }.collect { describeFlowConditionHuman((Map) it, devLabels) }.join(" ${((b.operator ?: 'all').toString() == 'any') ? 'OR' : 'AND'} ")
        }.findAll { it }
        return "IF (${bs.join(' / ')})${cfg.hasElse != false ? ' + ELSE' : ''}"
    }

    if (kind == "action") {
        switch (type) {
            case "turnOn":  return "Turn on ${devTxt ?: 'device'}${suffix}"
            case "turnOff": return "Turn off ${devTxt ?: 'device'}${suffix}"
            case "toggle":  return "Toggle ${devTxt ?: 'device'}${suffix}"
            case "setLevel": return "Dim ${devTxt ?: 'device'} to ${cfg.levelVar ? ('$' + cfg.levelVar) : (brParseInt(cfg.level, 100) + '%')}${suffix}"
            case "setColorTemperature": return "Color temp ${brParseInt(cfg.colorTemperature, 2700)}K${cfg.level != null && cfg.level.toString().trim() != '' ? ' @ ' + brParseInt(cfg.level, 100) + '%' : ''} on ${devTxt ?: 'device'}${suffix}"
            case "setColor": return "Set color on ${devTxt ?: 'device'} (${brParseInt(cfg.level, 100)}%)${suffix}"
            case "lock":    return "Lock ${devTxt ?: 'lock'}${suffix}"
            case "unlock":  return "Unlock ${devTxt ?: 'lock'}${suffix}"
            case "openShade": return "Open shade ${devTxt ?: ''}".trim() + suffix
            case "closeShade": return "Close shade ${devTxt ?: ''}".trim() + suffix
            case "setShadePosition": return "Shade ${brParseInt(cfg.position, 50)}% on ${devTxt ?: 'shade'}${suffix}"
            case "sendNotification":
                String msg = (cfg.message ?: "").toString().trim()
                if (msg.length() > 36) msg = msg.substring(0, 33) + "..."
                return "Notify ${devTxt ?: 'device'}${msg ? ': \"' + msg + '\"' : ''}${suffix}"
            case "speak":
                String sMsg = (cfg.message ?: "").toString().trim()
                if (sMsg.length() > 36) sMsg = sMsg.substring(0, 33) + "..."
                return "Speak on ${devTxt ?: 'speaker'}${sMsg ? ': \"' + sMsg + '\"' : ''}${suffix}"
            case "setVariable": return "Set variable ${cfg.varName ?: ''} = ${cfg.value ?: cfg.sourceAttribute ?: ''}${suffix}"
            case "setMode": return "Set Mode ${cfg.modeName ?: cfg.modeId ?: ''}${suffix}"
            case "setHsm": return "Set HSM ${cfg.operation ?: ''}${suffix}"
            case "controlThermostat":
                List<String> tParts = []
                if (cfg.thermostatMode) tParts << "mode=${cfg.thermostatMode}"
                if (cfg.fanMode) tParts << "fan=${cfg.fanMode}"
                if (cfg.heatingSetpointVar) tParts << "heat=\$var(${cfg.heatingSetpointVar})"
                else if (cfg.heatingSetpoint != null && cfg.heatingSetpoint.toString().trim() != "") tParts << "heat=${brCanonicalNumStr(cfg.heatingSetpoint)}"
                if (cfg.coolingSetpointVar) tParts << "cool=\$var(${cfg.coolingSetpointVar})"
                else if (cfg.coolingSetpoint != null && cfg.coolingSetpoint.toString().trim() != "") tParts << "cool=${brCanonicalNumStr(cfg.coolingSetpoint)}"
                if (cfg.ecoOffset != null && cfg.ecoOffset.toString().trim() != "" && brParseDouble(cfg.ecoOffset) != null && brParseDouble(cfg.ecoOffset) != 0.0d) tParts << "eco=${brCanonicalNumStr(cfg.ecoOffset)}"
                return "Thermostat ${devTxt ?: 'thermostat'}${tParts ? ' (' + tParts.join(', ') + ')' : ''}${suffix}"
            case "customCommand": return "Run ${cfg.command ?: 'command'}() on ${devTxt ?: 'device'}${suffix}"
            case "httpRequest": return "${disPfx}HTTP ${(cfg.method ?: 'GET').toString().toUpperCase()}${suffix}"
            case "appendToFile": return "${disPfx}Append to ${cfg.fileName ?: 'file'}${suffix}"
            case "mirrorDevices": return "${disPfx}Mirror state to ${devTxt ?: 'followers'}${suffix}"
            case "syncThermostatSensors": return "${disPfx}Sync ${devTxt ?: 'thermostat'} from remote sensors${suffix}"
            case "adjustColorTemperature":
                int dCt = brParseInt(cfg.delta, 200)
                return "${disPfx}Adjust CT ${dCt >= 0 ? '+' + dCt : dCt}K on ${devTxt ?: 'lights'}${suffix}"
            case "setCircadianCT":
                return "${disPfx}Circadian CT (${brParseInt(cfg.minCT, 2700)}K..${brParseInt(cfg.maxCT, 5500)}K) on ${devTxt ?: 'lights'}${suffix}"
            case "pingHost":
                return "${disPfx}ICMP Ping ${cfg.host ?: 'host'}${suffix}"
            case "logMessage": return "${disPfx}Log ${(cfg.level ?: 'info').toString().toUpperCase()}${suffix}"
            case "runFlow": return "Run Flow ${cfg.flowName ?: cfg.targetFlowId ?: ''}${suffix}"
            case "pauseFlow": return "Pause Flow ${cfg.flowName ?: cfg.targetFlowId ?: ''}${suffix}"
            case "resumeFlow": return "Resume Flow ${cfg.flowName ?: cfg.targetFlowId ?: ''}${suffix}"
        }
    }

    String cleanLbl = (n.label ?: "${kind} ${type}").toString().trim()
    return "${cleanLbl}${suffix}"
}

List<String> buildClosestMatchDifferences(Map candDoc, Map exDoc, Map<Long, String> devLabels) {
    List<String> diffs = []
    if (candDoc == null || exDoc == null) return diffs

    Closure compareBucket = { String categoryLabel, Map<String, String> ruleMap, Map<String, String> flowMap ->
        List<String> onlyRule = []
        List<String> onlyFlow = []
        ruleMap.each { String sig, String desc -> if (!flowMap.containsKey(sig)) onlyRule << desc }
        flowMap.each { String sig, String desc -> if (!ruleMap.containsKey(sig)) onlyFlow << desc }
        if (!onlyRule.isEmpty() && !onlyFlow.isEmpty()) {
            diffs << "${categoryLabel}: Rule has ${onlyRule.join(', ')}; Flow has ${onlyFlow.join(', ')}"
        } else if (!onlyRule.isEmpty()) {
            diffs << "${categoryLabel} only in Rule: ${onlyRule.join(', ')}"
        } else if (!onlyFlow.isEmpty()) {
            diffs << "${categoryLabel} only in Flow: ${onlyFlow.join(', ')}"
        }
    }

    // 1. Triggers
    Map<String, String> rTrigs = new LinkedHashMap<String, String>()
    Map<String, String> fTrigs = new LinkedHashMap<String, String>()
    ((candDoc.nodes instanceof List) ? (List) candDoc.nodes : []).findAll { it instanceof Map && it.kind == "trigger" }.each { Map n ->
        rTrigs[canonicalNodeSemanticSig(n)] = describeFlowNodeHuman(n, devLabels, false)
    }
    ((exDoc.nodes instanceof List) ? (List) exDoc.nodes : []).findAll { it instanceof Map && it.kind == "trigger" }.each { Map n ->
        fTrigs[canonicalNodeSemanticSig(n)] = describeFlowNodeHuman(n, devLabels, false)
    }
    compareBucket("Triggers", rTrigs, fTrigs)

    // 2. Restrictions / Required Expression
    Map<String, String> rReqs = new LinkedHashMap<String, String>()
    Map<String, String> fReqs = new LinkedHashMap<String, String>()
    List cReqList = (candDoc.requiredExpression instanceof Map && candDoc.requiredExpression.enabled != false && candDoc.requiredExpression.conditions instanceof List) ? (List) candDoc.requiredExpression.conditions : []
    List eReqList = (exDoc.requiredExpression instanceof Map && exDoc.requiredExpression.enabled != false && exDoc.requiredExpression.conditions instanceof List) ? (List) exDoc.requiredExpression.conditions : []
    cReqList.findAll { it instanceof Map }.each { Map c -> rReqs[canonicalConditionSig(c)] = describeFlowConditionHuman(c, devLabels) }
    eReqList.findAll { it instanceof Map }.each { Map c -> fReqs[canonicalConditionSig(c)] = describeFlowConditionHuman(c, devLabels) }
    compareBucket("Restrictions", rReqs, fReqs)

    // 3. Waits & IF/ELSE Decisions
    Map<String, String> rWaits = new LinkedHashMap<String, String>()
    Map<String, String> fWaits = new LinkedHashMap<String, String>()
    ((candDoc.nodes instanceof List) ? (List) candDoc.nodes : []).findAll { it instanceof Map && (it.kind == "wait" || it.kind == "decision") }.each { Map n ->
        rWaits[canonicalNodeSemanticSig(n)] = describeFlowNodeHuman(n, devLabels, false)
    }
    ((exDoc.nodes instanceof List) ? (List) exDoc.nodes : []).findAll { it instanceof Map && (it.kind == "wait" || it.kind == "decision") }.each { Map n ->
        fWaits[canonicalNodeSemanticSig(n)] = describeFlowNodeHuman(n, devLabels, false)
    }
    compareBucket("Waits / Conditions", rWaits, fWaits)

    // 4. Actions (with pre-wait vs post-wait phase)
    Set<String> candPostWait = collectPostWaitNodeIdSet(candDoc)
    Set<String> exPostWait = collectPostWaitNodeIdSet(exDoc)
    Map<String, String> rActs = new LinkedHashMap<String, String>()
    Map<String, String> fActs = new LinkedHashMap<String, String>()
    ((candDoc.nodes instanceof List) ? (List) candDoc.nodes : []).findAll { it instanceof Map && it.kind == "action" }.each { Map n ->
        boolean post = (n.id != null && candPostWait.contains(n.id.toString()))
        rActs["${post ? 'POST' : 'PRE'}:${canonicalNodeSemanticSig(n)}"] = describeFlowNodeHuman(n, devLabels, post)
    }
    ((exDoc.nodes instanceof List) ? (List) exDoc.nodes : []).findAll { it instanceof Map && it.kind == "action" }.each { Map n ->
        boolean post = (n.id != null && exPostWait.contains(n.id.toString()))
        fActs["${post ? 'POST' : 'PRE'}:${canonicalNodeSemanticSig(n)}"] = describeFlowNodeHuman(n, devLabels, post)
    }
    compareBucket("Actions", rActs, fActs)

    if (diffs.isEmpty()) {
        String cRetrig = (candDoc.retriggerMode ?: "restart").toString().toLowerCase()
        String eRetrig = (exDoc.retriggerMode ?: "restart").toString().toLowerCase()
        if (cRetrig != eRetrig) {
            diffs << "Retrigger mode: Rule uses '${cRetrig}'; Flow uses '${eRetrig}'"
        } else {
            diffs << "Branch / step wiring order differs from closest Flow"
        }
    }

    if (diffs.size() > 6) {
        int extra = diffs.size() - 5
        diffs = new ArrayList<String>(diffs.subList(0, 5))
        diffs << "...and ${extra} more difference${extra == 1 ? '' : 's'}"
    }
    return diffs
}

Set<String> extractFlowComparisonFeatures(Map doc) {
    Set<String> feats = new LinkedHashSet<String>()
    if (doc == null) return feats

    List reqConds = (doc.requiredExpression instanceof Map && doc.requiredExpression.enabled != false && doc.requiredExpression.conditions instanceof List)
        ? (List) doc.requiredExpression.conditions
        : []
    if (reqConds.isEmpty()) {
        feats.add("REQ:NONE")
    } else {
        reqConds.findAll { it instanceof Map }.each { Map c ->
            String cType = (c.type ?: "").toString().trim()
            Map cfg = (c.config instanceof Map) ? (Map) c.config : c
            feats.add("REQ_TYPE:${cType}")
            List<Long> devs = brSortedLongs(cfg.deviceIds)
            if (cType == "timeBetween") {
                String sT = (cfg.startType ?: "clock").toString().toLowerCase()
                String eT = (cfg.endType ?: "clock").toString().toLowerCase()
                String sTm = (sT == "clock") ? brNormalizeHHmm(cfg.startTime, "00:00") : ""
                String eTm = (eT == "clock") ? brNormalizeHHmm(cfg.endTime, "00:00") : ""
                int sOff = (sT == "clock") ? 0 : brParseInt(cfg.startOffsetMinutes, 0)
                int eOff = (eT == "clock") ? 0 : brParseInt(cfg.endOffsetMinutes, 0)
                feats.add("REQ_START:${sT}:${sTm}:${sOff}")
                feats.add("REQ_END:${eT}:${eTm}:${eOff}")
            } else if (NUMERIC_DEVICE_TYPES.contains(cType)) {
                String val = brCanonicalNumStr(cfg.value)
                String op = brNormalizeNumericOp(cfg.operator, "lte")
                devs.each { Long d ->
                    feats.add("REQ_DEV:${cType}:${d}")
                    feats.add("REQ_NUM_VAL:${cType}:${d}:${val}")
                }
                feats.add("REQ_NUM_OP:${cType}:${op}")
            } else if (BINARY_DEVICE_TYPES.contains(cType)) {
                String st = (cfg.state ?: cfg.value ?: "").toString().trim().toLowerCase()
                devs.each { Long d -> feats.add("REQ_BIN:${cType}:${d}:${st}") }
            } else {
                feats.add("REQ_OTHER:${canonicalConditionSig(c)}")
            }
        }
    }

    List rawNodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    Map<String, List<String>> adj = new LinkedHashMap<String, List<String>>()
    if (doc.edges instanceof List) {
        ((List) doc.edges).each { def e ->
            if (e instanceof Map && e.from != null && e.to != null) {
                String fId = e.from.toString()
                List<String> list = adj[fId]
                if (list == null) {
                    list = []
                    adj[fId] = list
                }
                list << e.to.toString()
            }
        }
    }

    Set<String> postWaitNodeIds = new HashSet<String>()
    List<String> bfsQueue = []
    rawNodes.each { def nObj ->
        if (nObj instanceof Map && nObj.kind == "wait" && nObj.id != null) {
            bfsQueue << nObj.id.toString()
        }
    }
    Set<String> bfsVisited = new HashSet<String>()
    while (!bfsQueue.isEmpty()) {
        String cur = bfsQueue.remove(0)
        if (bfsVisited.contains(cur)) continue
        bfsVisited.add(cur)
        List<String> nexts = adj[cur] ?: []
        nexts.each { String nx ->
            postWaitNodeIds.add(nx)
            if (!bfsVisited.contains(nx)) bfsQueue << nx
        }
    }

    rawNodes.findAll { it instanceof Map }.each { Map n ->
        String kind = (n.kind ?: "").toString().trim()
        String type = (n.type ?: "").toString().trim()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        List<Long> devs = brSortedLongs(cfg.deviceIds ?: (cfg.deviceId != null ? [cfg.deviceId] : []))

        if (kind == "trigger") {
            feats.add("T_TYPE:${type}")
            if (BINARY_DEVICE_TYPES.contains(type)) {
                String evt = (cfg.event ?: "").toString().toLowerCase()
                devs.each { Long d ->
                    feats.add("T_DEV:${type}:${d}")
                    feats.add("T_EVT:${type}:${d}:${evt}")
                }
                feats.add("T_STAYS:${Math.max(brParseInt(cfg.staysSeconds, 0), 0)}")
            } else if (type == "sunriseSunset") {
                String anc = (cfg.anchor ?: "sunset").toString().toLowerCase()
                feats.add("T_SOLAR:${anc}")
                feats.add("T_SOLAR_OFF:${anc}:${brParseInt(cfg.offsetMinutes, 0)}")
            } else if (type == "timeOfDay") {
                feats.add("T_CLOCK:${brNormalizeHHmm(cfg.time, '00:00')}")
            } else {
                feats.add("T_SIG:${canonicalNodeSemanticSig(n)}")
            }
        } else if (kind == "wait") {
            feats.add("W_TYPE:${type}")
            if (type == "delay") {
                int sec = (brParseInt(cfg.hours, 0) * 3600) + (brParseInt(cfg.minutes, 0) * 60) + brParseInt(cfg.seconds, 0)
                feats.add("W_DELAY:${sec}")
            } else if (type == "waitUntilTime") {
                String ref = (cfg.timeType ?: "clock").toString().toLowerCase()
                String tm = (ref == "clock") ? brNormalizeHHmm(cfg.time, "00:00") : ""
                feats.add("W_TIME:${ref}:${tm}:${ref == 'clock' ? 0 : brParseInt(cfg.offsetMinutes, 0)}")
            } else if (type == "waitForConditions") {
                feats.add("W_STAYS:${Math.max(brParseInt(cfg.staysSeconds, 0), 0)}")
                List wc = (cfg.conditions instanceof List) ? (List) cfg.conditions : []
                wc.findAll { it instanceof Map }.each { Map c ->
                    String cType = (c.type ?: "").toString()
                    Map cCfg = (c.config instanceof Map) ? (Map) c.config : c
                    String st = (cCfg.state ?: cCfg.value ?: "").toString().toLowerCase()
                    brSortedLongs(cCfg.deviceIds).each { Long d ->
                        feats.add("W_COND:${cType}:${d}:${st}")
                    }
                }
            }
        } else if (kind == "action") {
            String phase = (n.id != null && postWaitNodeIds.contains(n.id.toString())) ? "POST" : "PRE"
            if (type == "turnOn" || (type == "setLevel" && brParseInt(cfg.level, 100) > 0) || (type == "setColor" && brParseInt(cfg.level, 100) > 0) || type == "setColorTemperature") {
                devs.each { Long d -> feats.add("A_${phase}_ON_INTENT:${d}") }
            }
            if (type == "turnOff" || (type == "setLevel" && brParseInt(cfg.level, 100) == 0)) {
                devs.each { Long d -> feats.add("A_${phase}_OFF_INTENT:${d}") }
            }
            devs.each { Long d -> feats.add("A_${phase}_TYPE:${type}:${d}") }
            feats.add("A_${phase}_EXACT:${canonicalNodeSemanticSig(n)}")
        } else if (kind == "decision") {
            feats.add("D_EXACT:${canonicalNodeSemanticSig(n)}")
        }
    }
    Set<String> strFeats = new LinkedHashSet<String>()
    feats.each { def f -> if (f != null) strFeats.add(f.toString()) }
    return strFeats
}

synchronized Map importSingleSourceAppToFlow(String sourceType, Map statusData, Boolean skipExisting, Boolean enableImportedFlow) {
    Map meta = resolveImportSourceMeta(sourceType, statusData)
    Map translated
    try {
        Map importStatusPayload = (statusData instanceof Map) ? new LinkedHashMap((Map) statusData) : [:]
        importStatusPayload._allowCreateVirtual = true
        translated = translateSourceAppStatusToFlow(meta.key as String, importStatusPayload)
    } catch (Exception e) {
        warnLog("${meta.label} translation exception: ${e.message}")
        return [success: false, error: "Failed to parse ${meta.label}: ${e.message}"]
    }
    if (translated.success != true) {
        return translated
    }

    String flowName = (translated.name ?: "Imported ${meta.label}").toString()
    Long srcAppId = translated.sourceAppId as Long
    Map doc = (Map) translated.document
    doc.origin = meta.origin
    Map<Long, String> devLabels = (translated.deviceLabels instanceof Map) ? (Map<Long, String>) translated.deviceLabels : [:]

    if (skipExisting) {
        String candidateSig = computeFlowContentSignature(doc)
        def matchedChild = null
        String matchedName = null
        for (def child : getFlowChildAppsSorted()) {
            try {
                Map existingDoc = child.getFlowDocument()
                if (existingDoc != null && computeFlowContentSignature(existingDoc) == candidateSig) {
                    matchedChild = child
                    matchedName = child.getCleanFlowName()
                    break
                }
            } catch (Exception ignored) {}
        }
        if (matchedChild != null) {
            debugLog("Skipped ${meta.label} #${srcAppId} '${flowName}' — content matches existing Flow #${matchedChild.id} '${matchedName}'")
            return [
                success        : true,
                skipped        : true,
                sourceAppId    : srcAppId,
                name           : flowName,
                matchedFlowId  : (matchedChild.id as Long),
                matchedFlowName: matchedName
            ]
        }
    }

    Boolean startPaused = (translated.forceStartPaused == true) ? true : !enableImportedFlow
    Map createRes = mcpCreateFlow(flowName, doc, startPaused, false, meta.actor as String)
    if (createRes.success != true) {
        List<String> enrichedErrors = ((createRes.validationErrors instanceof List) ? (List) createRes.validationErrors : []).collect { def errObj ->
            String msg = errObj.toString()
            devLabels.each { Long dId, String dLbl ->
                msg = msg.replace("Device ID ${dId} ", "Device ID ${dId} ('${dLbl}') ")
            }
            return msg
        }
        return [
            success         : false,
            sourceAppId     : srcAppId,
            name            : flowName,
            error           : enrichedErrors ? enrichedErrors.join("; ") : (createRes.error ?: "Flow validation failed."),
            validationErrors: enrichedErrors
        ]
    }

    infoLog("Imported ${meta.label} #${srcAppId} '${flowName}' -> Flow #${createRes.flowId} (paused=${createRes.paused})")
    return [
        success    : true,
        skipped    : false,
        sourceAppId: srcAppId,
        name       : flowName,
        flowId     : createRes.flowId,
        paused     : createRes.paused,
        canvasUrl  : createRes.canvasUrl,
        warnings   : (translated.warnings ?: []),
        summary    : createRes.summary
    ]
}

Map extractStatusJsonMaps(Map statusData) {
    Map instApp = (statusData?.installedApp instanceof Map) ? (Map) statusData.installedApp : [:]
    String appTypeName = (instApp.appType?.name ?: instApp.name ?: "").toString()
    Long sourceAppId = (instApp.id != null && instApp.id.toString().isLong()) ? instApp.id.toString().toLong() : null

    Map<String, Object> valMap = new LinkedHashMap<String, Object>()
    Map<String, List<Long>> devIdsMap = new LinkedHashMap<String, List<Long>>()
    Map<Long, String> devLabels = new LinkedHashMap<Long, String>()

    try {
        getAuthorizedDeviceMap().each { Long dId, def dev ->
            if (dId != null && dev != null) {
                String dn = (dev.displayName ?: dev.label ?: dev.name ?: "").toString().trim()
                if (dn) devLabels[dId] = dn
            }
        }
    } catch (Exception ignored) {}

    List rawSettings = (statusData?.appSettings instanceof List) ? (List) statusData.appSettings : []
    rawSettings.each { def item ->
        if (!(item instanceof Map)) return
        Map s = (Map) item
        String nm = (s.name ?: "").toString()
        if (!nm) return
        valMap[nm] = s.value

        List<Long> ids = []
        if (s.deviceIdsForDeviceList instanceof Collection) {
            ((Collection) s.deviceIdsForDeviceList).each { def v ->
                if (v != null && v.toString().trim().isLong()) {
                    Long idL = v.toString().trim().toLong()
                    if (!ids.contains(idL)) ids << idL
                }
            }
        }
        if (s.deviceList instanceof Map) {
            ((Map) s.deviceList).each { def k, def v ->
                if (k != null && k.toString().trim().isLong()) {
                    Long idL = k.toString().trim().toLong()
                    if (!ids.contains(idL)) ids << idL
                    if (v != null && v.toString().trim()) devLabels[idL] = v.toString().trim()
                }
            }
        }
        if (ids.isEmpty() && s.type?.toString()?.startsWith("capability") && s.value != null) {
            s.value.toString().split(",").each { String part ->
                if (part.trim().isLong()) {
                    Long idL = part.trim().toLong()
                    if (!ids.contains(idL)) ids << idL
                }
            }
        }
        if (!ids.isEmpty()) {
            devIdsMap[nm] = ids
        }
    }

    Map<String, Object> stMap = new LinkedHashMap<String, Object>()
    List rawState = (statusData?.appState instanceof List) ? (List) statusData.appState : []
    rawState.each { def item ->
        if (item instanceof Map && item.name != null) {
            stMap[item.name.toString()] = item.value
        }
    }

    return [
        instApp    : instApp,
        appTypeName: appTypeName,
        sourceAppId: sourceAppId,
        valMap     : valMap,
        devIdsMap  : devIdsMap,
        devLabels  : devLabels,
        stMap      : stMap
    ]
}

Map extractCommonRestrictions(Map instApp, Map<String, Object> valMap, Map<String, List<Long>> devIdsMap) {
    List<Map> reqConds = []
    String startingX = (valMap.startingX ?: "").toString().trim()
    String endingX = (valMap.endingX ?: "").toString().trim()
    String startingRaw = (valMap.starting ?: "").toString().trim()
    String endingRaw = (valMap.ending ?: "").toString().trim()
    boolean hasStart = (startingX in ["Sunrise", "Sunset"]) || (startingX == "A specific time" && !startingRaw.isEmpty())
    boolean hasEnd = (endingX in ["Sunrise", "Sunset"]) || (endingX == "A specific time" && !endingRaw.isEmpty())
    if (hasStart && hasEnd) {
        String sType = (startingX == "Sunrise") ? "sunrise" : ((startingX == "Sunset") ? "sunset" : "clock")
        String eType = (endingX == "Sunrise") ? "sunrise" : ((endingX == "Sunset") ? "sunset" : "clock")
        int sOff = (sType == "sunrise") ? brParseInt(valMap.startSunriseOffset, 0) : ((sType == "sunset") ? brParseInt(valMap.startSunsetOffset ?: valMap.startSunriseOffset, 0) : 0)
        int eOff = (eType == "sunrise") ? brParseInt(valMap.endSunriseOffset, 0) : ((eType == "sunset") ? brParseInt(valMap.endSunsetOffset ?: valMap.endSunriseOffset, 0) : 0)
        String sTime = (sType == "clock") ? brNormalizeHHmm(startingRaw, "00:00") : "00:00"
        String eTime = (eType == "clock") ? brNormalizeHHmm(endingRaw, "00:00") : "00:00"
        reqConds << [
            id    : "req_time",
            type  : "timeBetween",
            config: [
                startType         : sType,
                startTime         : sTime,
                startOffsetMinutes: sOff,
                endType           : eType,
                endTime           : eTime,
                endOffsetMinutes  : eOff,
                crossesMidnight   : "auto"
            ]
        ]
    }

    [
        [id: "req_lux",    type: "illuminance", devKey: "luxRDev",    relKey: "luxRRel",    valKey: "luxRLevel",    defOp: "lt"],
        [id: "req_temp",   type: "temperature", devKey: "tempRDev",   relKey: "tempRRel",   valKey: "tempRLevel",   defOp: "lt"],
        [id: "req_humid",  type: "humidity",    devKey: "humidRDev",  relKey: "humidRRel",  valKey: "humidRLevel",  defOp: "lt"],
        [id: "req_power",  type: "power",       devKey: "powerRDev",  relKey: "powerRRel",  valKey: "powerRLevel",  defOp: "lt"],
        [id: "req_energy", type: "energy",      devKey: "energyRDev", relKey: "energyRRel", valKey: "energyRLevel", defOp: "lt"],
        [id: "req_batt",   type: "battery",     devKey: "battRDev",   relKey: "battRRel",   valKey: "battRLevel",   defOp: "lt"],
        [id: "req_level",  type: "level",       devKey: "dimRDev",    relKey: "dimRRel",    valKey: "dimRLevel",    defOp: "lt"]
    ].each { Map nr ->
        List<Long> rDevs = devIdsMap[nr.devKey as String] ?: []
        Double rLvl = brParseDouble(valMap[nr.valKey as String])
        if (!rDevs.isEmpty() && rLvl != null) {
            String rOp = brNormalizeNumericOp(valMap[nr.relKey as String], nr.defOp as String)
            reqConds << [
                id    : nr.id,
                type  : nr.type,
                config: [
                    deviceIds: rDevs,
                    operator : rOp,
                    value    : (rLvl == Math.floor(rLvl)) ? rLvl.intValue() : rLvl,
                    matchMode: "any"
                ]
            ]
        }
    }

    List<Long> disableSwDevs = devIdsMap["disabled"] ?: devIdsMap["switchRDev"] ?: []
    if (!disableSwDevs.isEmpty()) {
        Boolean disableWhenOff = brParseBool(valMap.disabledOff ?: valMap.switchROff, false)
        reqConds << [
            id    : "req_sw",
            type  : "switch",
            config: [
                deviceIds: disableSwDevs,
                state    : disableWhenOff ? "on" : "off",
                matchMode: "all"
            ]
        ]
    }

    if (devIdsMap["contactRDev"]) {
        Boolean disWhenClosed = brParseBool(valMap.contactRClosed, false)
        reqConds << [id: "req_contact", type: "contact", config: [deviceIds: devIdsMap["contactRDev"], state: disWhenClosed ? "open" : "closed", matchMode: "all"]]
    }
    if (devIdsMap["motionRDev"]) {
        Boolean disWhenInactive = brParseBool(valMap.motionRInactive, false)
        reqConds << [id: "req_motion", type: "motion", config: [deviceIds: devIdsMap["motionRDev"], state: disWhenInactive ? "active" : "inactive", matchMode: "all"]]
    }
    if (devIdsMap["presRDev"]) {
        Boolean disWhenNotPresent = brParseBool(valMap.presRNotPresent, false)
        reqConds << [id: "req_pres", type: "presence", config: [deviceIds: devIdsMap["presRDev"], state: disWhenNotPresent ? "present" : "not present", matchMode: "all"]]
    }
    if (devIdsMap["lockRDev"]) {
        Boolean disWhenUnlocked = brParseBool(valMap.lockRUnlocked, false)
        reqConds << [id: "req_lock", type: "lock", config: [deviceIds: devIdsMap["lockRDev"], state: disWhenUnlocked ? "locked" : "unlocked", matchMode: "all"]]
    }
    if (devIdsMap["waterRDev"]) {
        Boolean disWhenDry = brParseBool(valMap.waterRDry, false)
        reqConds << [id: "req_water", type: "water", config: [deviceIds: devIdsMap["waterRDev"], state: disWhenDry ? "wet" : "dry", matchMode: "all"]]
    }
    if (devIdsMap["smokeRDev"]) {
        Boolean disWhenClear = brParseBool(valMap.smokeRClear, false)
        reqConds << [id: "req_smoke", type: "smoke", config: [deviceIds: devIdsMap["smokeRDev"], state: disWhenClear ? "detected" : "clear", matchMode: "all"]]
    }
    List<Long> coReqDevs = devIdsMap["coRDev"] ?: devIdsMap["carbonMonoxideRDev"] ?: []
    if (!coReqDevs.isEmpty()) {
        Boolean disWhenClear = brParseBool(valMap.coRClear, false)
        reqConds << [id: "req_co", type: "carbonMonoxide", config: [deviceIds: coReqDevs, state: disWhenClear ? "detected" : "clear", matchMode: "all"]]
    }
    List<Long> accelReqDevs = devIdsMap["accelRDev"] ?: devIdsMap["accelerationRDev"] ?: []
    if (!accelReqDevs.isEmpty()) {
        Boolean disWhenInactive = brParseBool(valMap.accelRInactive, false)
        reqConds << [id: "req_accel", type: "acceleration", config: [deviceIds: accelReqDevs, state: disWhenInactive ? "active" : "inactive", matchMode: "all"]]
    }
    List<Long> doorReqDevs = devIdsMap["garageDoorRDev"] ?: devIdsMap["doorRDev"] ?: []
    if (!doorReqDevs.isEmpty()) {
        Boolean disWhenClosed = brParseBool(valMap.doorRClosed ?: valMap.garageDoorRClosed, false)
        reqConds << [id: "req_door", type: "door", config: [deviceIds: doorReqDevs, state: disWhenClosed ? "open" : "closed", matchMode: "all"]]
    }
    if (devIdsMap["valveRDev"]) {
        Boolean disWhenClosed = brParseBool(valMap.valveRClosed, false)
        reqConds << [id: "req_valve", type: "valve", config: [deviceIds: devIdsMap["valveRDev"], state: disWhenClosed ? "open" : "closed", matchMode: "all"]]
    }
    if (devIdsMap["shadeRDev"]) {
        Boolean disWhenClosed = brParseBool(valMap.shadeRClosed, false)
        reqConds << [id: "req_shade", type: "windowShade", config: [deviceIds: devIdsMap["shadeRDev"], state: disWhenClosed ? "open" : "closed", matchMode: "all"]]
    }

    Map modeReq = brExtractModesConfig(valMap.modes ?: instApp.restrictedModes)
    if (modeReq != null) {
        reqConds << [id: "req_mode", type: "systemMode", config: modeReq]
    }

    List<String> hsmReq = brExtractHsmStatuses(valMap.rHsm ?: valMap.hsmRStatus ?: valMap.hsmModes ?: valMap.restrictedHsm)
    if (!hsmReq.isEmpty()) {
        reqConds << [id: "req_hsm", type: "hsmStatus", config: [statuses: hsmReq]]
    }

    List<Integer> dayNums = brExtractDaysOfWeek(valMap.days)
    if (!dayNums.isEmpty()) {
        reqConds << [id: "req_days", type: "daysOfWeek", config: [days: dayNums]]
    }

    Boolean cancelPendingOnFalse = (valMap.allowToRun != null && valMap.allowToRun.toString().trim() != "") ? !brParseBool(valMap.allowToRun, true) : false
    return [
        enabled             : !reqConds.isEmpty(),
        operator            : "all",
        cancelPendingOnFalse: cancelPendingOnFalse,
        conditions          : reqConds
    ]
}

String canonicalConditionGroupSig(Map grp, int depth = 0) {
    if (grp == null || depth > 5) return "empty"
    List conds = (grp.conditions instanceof List) ? (List) grp.conditions : []
    List subGroups = (grp.groups instanceof List) ? (List) grp.groups : []
    List<String> parts = []
    conds.findAll { it instanceof Map }.each { parts << canonicalConditionSig((Map) it) }
    subGroups.findAll { it instanceof Map }.each { parts << "G(${canonicalConditionGroupSig((Map) it, depth + 1)})" }
    parts.sort()
    if (parts.isEmpty()) return "empty"
    String op = (parts.size() <= 1) ? "all" : ((grp.operator ?: "all").toString().trim().toLowerCase())
    String neg = (grp.negate == true) ? "!" : ""
    return "${neg}${op}:[${parts.join('|')}]"
}

String computeFlowContentSignature(Map doc) {
    if (doc == null) return "empty"
    String retrig = (doc.retriggerMode ?: "restart").toString().trim().toLowerCase()

    String reqSig = "req:none"
    if (doc.requiredExpression instanceof Map && doc.requiredExpression.enabled != false) {
        String grpSig = canonicalConditionGroupSig((Map) doc.requiredExpression, 0)
        if (grpSig != "empty") {
            boolean cancelOnFalse = (doc.requiredExpression.cancelPendingOnFalse == true)
            reqSig = "req:${cancelOnFalse}:${grpSig}"
        }
    }

    List rawNodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    Map<String, Map> nodeById = new LinkedHashMap<String, Map>()
    rawNodes.each { def n ->
        if (n instanceof Map && n.id != null) {
            nodeById[n.id.toString()] = (Map) n
        }
    }
    Map<String, List<Map>> adj = new LinkedHashMap<String, List<Map>>()
    if (doc.edges instanceof List) {
        ((List) doc.edges).each { def e ->
            if (e instanceof Map && e.from != null && e.to != null) {
                String fId = e.from.toString()
                List<Map> list = adj[fId]
                if (list == null) {
                    list = []
                    adj[fId] = list
                }
                list << [port: (e.port ?: "next").toString(), to: e.to.toString()]
            }
        }
    }

    List<String> trigTrees = []
    rawNodes.each { def tObj ->
        if (tObj instanceof Map && tObj.kind == "trigger" && tObj.id != null) {
            trigTrees << walkFlowNodeSubtreeSig(tObj.id.toString(), nodeById, adj, new HashSet<String>())
        }
    }
    trigTrees.sort()

    return "v1|retrig:${retrig}|${reqSig}|flows:[${trigTrees.join('||')}]"
}

String walkFlowNodeSubtreeSig(String nId, Map<String, Map> nodeById, Map<String, List<Map>> adj, Set<String> pathVisited) {
    Map node = nodeById[nId]
    if (node == null) return "missing"
    if (pathVisited.contains(nId)) return "cycle"
    Set<String> nextVisited = new HashSet<String>(pathVisited)
    nextVisited.add(nId)
    String selfSig = canonicalNodeSemanticSig(node)
    List<Map> edgesOut = adj[nId] ?: []
    List<String> childSigs = edgesOut.collect { Map edge ->
        "${edge.port}->(${walkFlowNodeSubtreeSig(edge.to as String, nodeById, adj, nextVisited)})"
    }.sort()
    return childSigs.isEmpty() ? selfSig : "${selfSig}=>[${childSigs.join(',')}]"
}

String canonicalConditionSig(Map c) {
    String negPfx = (c.negate == true || (c.config instanceof Map && c.config.negate == true && c.type != "systemMode")) ? "NOT:" : ""
    String cType = (c.type ?: "").toString().trim()
    Map cfg = (c.config instanceof Map) ? (Map) c.config : c
    List<Long> devs = brSortedLongs(cfg.deviceIds)
    if (BINARY_DEVICE_TYPES.contains(cType)) {
        String st = (cfg.state ?: cfg.value ?: "").toString().trim().toLowerCase()
        String mm = (devs.size() <= 1) ? "any" : ((cfg.matchMode ?: ((cType in ["presence", "lock"] && st in ["present", "locked"]) ? "all" : "any")).toString().toLowerCase())
        String lc = (cType == "lock" && (cfg.anyLockCode == true || cfg.lockCodes instanceof Collection)) ? ":lc=${cfg.anyLockCode == true ? 'any' : ((Collection) cfg.lockCodes).collect { it.toString().trim().toLowerCase() }.sort()}" : ""
        return "${negPfx}${cType}:${devs}:${mm}:${st}${lc}"
    }
    if (NUMERIC_DEVICE_TYPES.contains(cType)) {
        String op = (cfg.operator?.toString() == "changes") ? "changes" : brNormalizeNumericOp(cfg.operator, "lte")
        String val = (op == "changes") ? "" : brCanonicalNumStr(cfg.value)
        String mm = (devs.size() <= 1) ? "any" : ((cfg.matchMode ?: "any").toString().toLowerCase())
        return "${cType}:${devs}:${mm}:${op}:${val}"
    }
    if (cType == "button") {
        return "${negPfx}button:${devs}:${(cfg.event ?: 'pushed').toString().toLowerCase()}:${brParseInt(cfg.buttonNumber, 0)}"
    }
    if (cType == "deviceActivity") {
        int totMin = (brParseInt(cfg.hours, 0) * 60) + brParseInt(cfg.minutes, 0)
        String mm = (devs.size() <= 1) ? "any" : ((cfg.matchMode ?: "any").toString().toLowerCase())
        return "${negPfx}deviceActivity:${devs}:${mm}:${(cfg.operator ?: 'inactiveFor').toString()}:${totMin}"
    }
    if (cType == "timeBetween") {
        String sT = (cfg.startType ?: "clock").toString().toLowerCase()
        String eT = (cfg.endType ?: "clock").toString().toLowerCase()
        String sTm = (sT == "clock") ? brNormalizeHHmm(cfg.startTime, "00:00") : ""
        String eTm = (eT == "clock") ? brNormalizeHHmm(cfg.endTime, "00:00") : ""
        int sOff = (sT == "clock") ? 0 : brParseInt(cfg.startOffsetMinutes, 0)
        int eOff = (eT == "clock") ? 0 : brParseInt(cfg.endOffsetMinutes, 0)
        return "timeBetween:${sT}:${sTm}:${sOff}->${eT}:${eTm}:${eOff}"
    }
    if (cType == "daysOfWeek") {
        List<Integer> d = brParseIntList(cfg.days).sort()
        return "daysOfWeek:${d}"
    }
    if (cType == "systemMode") {
        List<Long> mIds = brSortedLongs(cfg.modeIds)
        List<String> mNames = (cfg.modes instanceof Collection) ? ((Collection) cfg.modes).collect { it.toString().trim().toLowerCase() }.sort() : []
        return "systemMode:${mIds}:${mNames}:${cfg.negate == true}"
    }
    if (cType == "hsmStatus") {
        List<String> sts = brExtractHsmStatuses(cfg.statuses ?: cfg.status).sort()
        return "hsmStatus:${sts}"
    }
    if (cType == "hsmAlert") {
        List<String> als = brExtractHsmAlerts(cfg.alerts ?: cfg.alert).sort()
        return "hsmAlert:${als}"
    }
    return "${cType}:${groovy.json.JsonOutput.toJson(cfg)}"
}

String canonicalNodeSemanticSig(Map n) {
    String disPfx = (n.disabled == true) ? "DIS:" : ""
    String kind = (n.kind ?: "").toString().trim()
    String type = (n.type ?: "").toString().trim()
    Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
    List<Long> devs = brSortedLongs(cfg.deviceIds ?: (cfg.deviceId != null ? [cfg.deviceId] : []))

    if (kind == "trigger") {
        if (BINARY_DEVICE_TYPES.contains(type)) {
            String evt = (cfg.event ?: "").toString().trim().toLowerCase()
            String evTp = (cfg.eventType ?: "").toString().trim().toLowerCase()
            String evTpSig = (evTp in ["physical", "digital"]) ? ":et=${evTp}" : ""
            String mm = (devs.size() <= 1) ? "any" : ((cfg.matchMode ?: (type == "presence" && evt == "not present" ? "all" : "any")).toString().toLowerCase())
            int st = Math.max(brParseInt(cfg.staysSeconds, 0), 0)
            String lc = (type == "lock" && (cfg.anyLockCode == true || cfg.lockCodes instanceof Collection)) ? ":lc=${cfg.anyLockCode == true ? 'any' : ((Collection) cfg.lockCodes).collect { it.toString().trim().toLowerCase() }.sort()}" : ""
            return "${disPfx}T:${type}:${devs}:${evt}:${mm}:${st}${lc}${evTpSig}"
        }
        if (type == "button") {
            return "${disPfx}T:button:${devs}:${(cfg.event ?: 'pushed').toString().toLowerCase()}:${brParseInt(cfg.buttonNumber, 0)}"
        }
        if (NUMERIC_DEVICE_TYPES.contains(type)) {
            String op = (cfg.operator?.toString() == "changes") ? "changes" : brNormalizeNumericOp(cfg.operator, "lte")
            String val = (op == "changes") ? "" : brCanonicalNumStr(cfg.value)
            String evTp = (cfg.eventType ?: "").toString().trim().toLowerCase()
            String evTpSig = (evTp in ["physical", "digital"]) ? ":et=${evTp}" : ""
            return "${disPfx}T:${type}:${devs}:${op}:${val}:${cfg.crossingOnly != false}${evTpSig}"
        }
        if (type == "timeOfDay") {
            String tVar = (cfg.timeVariable ?: "").toString().trim()
            if (cfg.timeSource?.toString() == "variable" || tVar != "") {
                return "${disPfx}T:timeOfDay:var:${tVar.toLowerCase()}"
            }
            return "${disPfx}T:timeOfDay:${brNormalizeHHmm(cfg.time, '00:00')}"
        }
        if (type == "periodic") {
            String cronEx = (cfg.cronExpression ?: "").toString().trim()
            if (cronEx) return "${disPfx}T:periodic:cron:${cronEx}"
            return "${disPfx}T:periodic:${brParseInt(cfg.everyValue, 1)}:${(cfg.everyUnit ?: 'minutes').toString().toLowerCase()}"
        }
        if (type == "sunriseSunset") {
            return "T:sunriseSunset:${(cfg.anchor ?: 'sunset').toString().toLowerCase()}:${brParseInt(cfg.offsetMinutes, 0)}"
        }
        if (type == "systemMode") {
            List<String> fNames = (cfg.fromModes instanceof Collection) ? ((Collection) cfg.fromModes).collect { it.toString().trim().toLowerCase() }.sort() : []
            return "T:systemMode:${brSortedLongs(cfg.modeIds)}:${brSortedLongs(cfg.fromModeIds)}:${fNames}:${cfg.negate == true}"
        }
        if (type == "systemStart") {
            return "T:systemStart"
        }
        if (type == "hsmStatus") {
            return "T:hsmStatus:${brExtractHsmStatuses(cfg.statuses ?: cfg.status).sort()}"
        }
        if (type == "hsmAlert") {
            return "T:hsmAlert:${brExtractHsmAlerts(cfg.alerts ?: cfg.alert).sort()}"
        }
    }

    if (kind == "wait") {
        if (type == "delay") {
            int totalSec = (brParseInt(cfg.hours, 0) * 3600) + (brParseInt(cfg.minutes, 0) * 60) + brParseInt(cfg.seconds, 0)
            if (totalSec == 0 && cfg.staysSeconds != null) totalSec = brParseInt(cfg.staysSeconds, 0)
            return "W:delay:${totalSec}"
        }
        if (type == "waitUntilTime") {
            String ref = (cfg.timeType ?: "clock").toString().toLowerCase()
            String tVar = (cfg.timeVariable ?: "").toString().trim()
            if (ref == "variable" || tVar != "") {
                return "${disPfx}W:waitUntilTime:var:${tVar.toLowerCase()}"
            }
            String tm = (ref == "clock") ? brNormalizeHHmm(cfg.time, "00:00") : ""
            int off = (ref == "clock") ? 0 : brParseInt(cfg.offsetMinutes, 0)
            return "${disPfx}W:waitUntilTime:${ref}:${tm}:${off}"
        }
        if (type == "waitForConditions") {
            String grpSig = canonicalConditionGroupSig(cfg, 0)
            int st = Math.max(brParseInt(cfg.staysSeconds, 0), 0)
            int to = Math.max(brParseInt(cfg.timeoutSeconds, 0), 0)
            return "${disPfx}W:waitForConditions:${st}:${to}:${grpSig}"
        }
    }

    if (kind == "decision") {
        List branches = (cfg.branches instanceof List) ? (List) cfg.branches : []
        List<String> bSigs = branches.findAll { it instanceof Map }.collect { Map b ->
            "${b.port ?: 'b'}:${canonicalConditionGroupSig(b, 0)}"
        }
        return "${disPfx}D:${cfg.hasElse != false}:[${bSigs.join(';')}]"
    }

    if (kind == "merge") {
        return "M"
    }

    if (kind == "action") {
        String rawActSig
        switch (type) {
            case "turnOn":
            case "turnOff":
            case "lock":
            case "unlock":
            case "openShade":
            case "closeShade":
            case "stopLevelChange":
                rawActSig = "A:${type}:${devs}"
                break
            case "toggle":
                String tLvl = (cfg.level != null && cfg.level.toString().trim() != "") ? brCanonicalNumStr(cfg.level) : ""
                String tCt = (cfg.colorTemperature != null && cfg.colorTemperature.toString().trim() != "") ? brCanonicalNumStr(cfg.colorTemperature) : ""
                rawActSig = "A:toggle:${devs}:${tLvl}:${cfg.levelVar ?: ''}:${tCt}:${cfg.ctVar ?: ''}:${brCanonicalNumStr(cfg.duration ?: 0)}"
                break
            case "startLevelChange":
                rawActSig = "A:startLevelChange:${devs}:${(cfg.direction ?: 'up').toString().toLowerCase()}"
                break
            case "controlGarageDoor":
            case "controlValve":
            case "controlSiren":
                rawActSig = "A:${type}:${devs}:${(cfg.command ?: 'open').toString().toLowerCase()}"
                break
            case "playChime":
                rawActSig = "A:playChime:${devs}:${brParseInt(cfg.soundNumber, 1)}"
                break
            case "setLevel":
                rawActSig = "A:setLevel:${devs}:${brParseInt(cfg.level, 100)}:${cfg.levelVar ?: ''}:${brCanonicalNumStr(cfg.duration ?: 0)}"
                break
            case "adjustLevel":
                rawActSig = "A:adjustLevel:${devs}:${brParseInt(cfg.delta, 10)}:${cfg.deltaVar ?: ''}:${cfg.wrap == true}:${brCanonicalNumStr(cfg.duration ?: 0)}"
                break
            case "setColor":
                rawActSig = "A:setColor:${devs}:${(cfg.mode ?: 'custom').toString().toLowerCase()}:${brParseInt(cfg.hue, 11)}:${brParseInt(cfg.deltaHue, 0)}:${brParseInt(cfg.saturation, 100)}:${brParseInt(cfg.level, 100)}"
                break
            case "mirrorDevices":
                rawActSig = "A:mirrorDevices:${devs}:${cfg.sourceDeviceId ?: 'trig'}:${cfg.syncSwitch != false}:${cfg.syncLevel != false}:${cfg.syncColorTemperature == true}:${cfg.syncColor == true}:${cfg.syncLock == true}:${cfg.forwardOff != false}"
                break
            case "syncThermostatSensors":
                List<Long> sDevs = brSortedLongs(cfg.sensorDeviceIds)
                rawActSig = "A:syncThermostatSensors:${devs}:${sDevs}:${brCanonicalNumStr(cfg.targetHeatingSetpoint ?: '')}:${brCanonicalNumStr(cfg.targetCoolingSetpoint ?: '')}:${brCanonicalNumStr(cfg.sensorOffset ?: 0)}:${(cfg.thermostatMode ?: '').toString().toLowerCase()}"
                break
            case "setVariable":
                rawActSig = "A:setVariable:${(cfg.scope ?: 'local').toString().toLowerCase()}:${(cfg.varName ?: '').toString().toLowerCase()}:${cfg.operation ?: 'set'}:${cfg.value ?: ''}:${cfg.sourceVarName ?: ''}:${cfg.sourceDeviceId ?: ''}:${cfg.sourceAttribute ?: ''}"
                break
            case "setColorTemperature":
                String optLvl = (cfg.level != null && cfg.level.toString().trim() != "") ? brParseInt(cfg.level, 100).toString() : ""
                rawActSig = "A:setColorTemperature:${devs}:${brParseInt(cfg.colorTemperature, 2700)}:${optLvl}:${cfg.sendTwice == true}"
                break
            case "adjustColorTemperature":
                rawActSig = "A:adjustColorTemperature:${devs}:${brParseInt(cfg.delta, 200)}:${brParseInt(cfg.minCT, 1800)}:${brParseInt(cfg.maxCT, 6500)}"
                break
            case "setCircadianCT":
                rawActSig = "A:setCircadianCT:${devs}:${brParseInt(cfg.minCT, 2700)}:${brParseInt(cfg.maxCT, 5500)}:${cfg.adjustBrightness == true}:${brParseInt(cfg.minLevel, 30)}:${brParseInt(cfg.maxLevel, 100)}"
                break
            case "pingHost":
                rawActSig = "A:pingHost:${(cfg.host ?: '').toString().trim().toLowerCase()}:${brParseInt(cfg.count, 3)}:${(cfg.resultVar ?: '').toString().toLowerCase()}"
                break
            case "sendNotification":
                rawActSig = "A:sendNotification:${devs}:${cfg.randomPick == true}:${(cfg.message ?: '').toString().trim()}"
                break
            case "speak":
                String vol = (cfg.volume != null && cfg.volume.toString().trim() != "") ? brParseInt(cfg.volume, 50).toString() : ""
                rawActSig = "A:speak:${devs}:${vol}:${cfg.randomPick == true}:${(cfg.message ?: '').toString().trim()}"
                break
            case "setVolume":
                rawActSig = "A:setVolume:${devs}:${brParseInt(cfg.volume, 50)}:${(cfg.mute ?: '').toString()}"
                break
            case "setShadePosition":
                rawActSig = "A:setShadePosition:${devs}:${brParseInt(cfg.position, 50)}"
                break
            case "setFanSpeed":
                rawActSig = "A:setFanSpeed:${devs}:${(cfg.speed ?: 'auto').toString().toLowerCase()}"
                break
            case "pushButton":
                rawActSig = "A:pushButton:${devs}:${(cfg.action ?: 'push').toString()}:${brParseInt(cfg.buttonNumber, 1)}"
                break
            case "setLightEffect":
                rawActSig = "A:setLightEffect:${devs}:${brParseInt(cfg.effectId, 1)}"
                break
            case "controlPlayer":
                rawActSig = "A:controlPlayer:${devs}:${(cfg.command ?: 'play').toString()}:${cfg.volume ?: ''}:${(cfg.trackUri ?: '').toString().trim()}"
                break
            case "repeatAction":
                int repSec = (brParseInt(cfg.hours, 0) * 3600) + (brParseInt(cfg.minutes, 0) * 60) + brParseInt(cfg.seconds, 0)
                int maxIt = Math.max(brParseInt(cfg.maxIterations, 0), 0)
                String inSig = "loop"
                if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
                    inSig = ((List) cfg.actions).findAll { it instanceof Map }.collect { Map ao ->
                        canonicalNodeSemanticSig([kind: "action", type: (ao.type ?: ""), config: (ao.config instanceof Map ? ao.config : [:])])
                    }.join(";")
                } else if (cfg.action instanceof Map && cfg.action.type) {
                    inSig = canonicalNodeSemanticSig([kind: "action", type: (cfg.action.type ?: ""), config: (cfg.action.config instanceof Map ? cfg.action.config : [:])])
                }
                String swSig = (cfg.stopWhen instanceof Map) ? canonicalConditionGroupSig((Map) cfg.stopWhen, 0) : "none"
                rawActSig = "A:repeatAction:${repSec}:${maxIt}:(${inSig}):${swSig}"
                break
            case "setMode":
                rawActSig = "A:setMode:${cfg.modeId ?: ''}:${(cfg.modeName ?: '').toString().toLowerCase()}:${cfg.unlessAway == true}:${cfg.exitAway == true}"
                break
            case "setHsm":
                rawActSig = "A:setHsm:${(cfg.operation ?: '').toString()}"
                break
            case "runFlow":
                String tTp = (cfg.targetType ?: 'flow').toString()
                rawActSig = "A:runFlow:${tTp}:${cfg.operation ?: 'run'}:${cfg.targetFlowId ?: ''}:${cfg.bypassConditions == true}"
                break
            case "pauseFlow":
            case "resumeFlow":
                rawActSig = "A:${type}:${cfg.targetFlowId ?: ''}"
                break
            case "cancelPendingWaits":
                rawActSig = "A:cancelPendingWaits:${cfg.targetFlowId ?: 'self'}"
                break
            case "controlThermostat":
                String hSp = (cfg.heatingSetpoint != null && cfg.heatingSetpoint.toString().trim() != "") ? brCanonicalNumStr(cfg.heatingSetpoint) : ""
                String cSp = (cfg.coolingSetpoint != null && cfg.coolingSetpoint.toString().trim() != "") ? brCanonicalNumStr(cfg.coolingSetpoint) : ""
                String ecoSp = (cfg.ecoOffset != null && cfg.ecoOffset.toString().trim() != "") ? brCanonicalNumStr(cfg.ecoOffset) : ""
                rawActSig = "A:controlThermostat:${devs}:${(cfg.thermostatMode ?: '').toString().toLowerCase()}:${(cfg.fanMode ?: '').toString().toLowerCase()}:${hSp}:${cfg.heatingSetpointVar ?: ''}:${cSp}:${cfg.coolingSetpointVar ?: ''}:${ecoSp}"
                break
            case "customCommand":
                List pList = (cfg.parameters instanceof List) ? (List) cfg.parameters : []
                List<String> pSigs = pList.collect { def p ->
                    if (p instanceof Map) return "${(p.type ?: 'STRING').toString().toUpperCase()}:${(p.value ?: '').toString()}"
                    return "STRING:${p?.toString() ?: ''}"
                }
                rawActSig = "A:customCommand:${devs}:${(cfg.command ?: '').toString().trim()}:[${pSigs.join('|')}]"
                break
            case "httpRequest":
                rawActSig = "A:httpRequest:${(cfg.method ?: 'GET').toString().toUpperCase()}:${(cfg.url ?: '').toString().trim()}:${(cfg.contentType ?: 'application/json').toString().toLowerCase()}:${(cfg.body ?: '').toString().trim()}"
                break
            case "appendToFile":
                rawActSig = "A:appendToFile:${(cfg.fileName ?: '').toString().trim()}:${(cfg.message ?: cfg.text ?: '').toString().trim()}:${cfg.addNewline != false}"
                break
            case "logMessage":
                rawActSig = "A:logMessage:${(cfg.level ?: 'info').toString().toLowerCase()}:${(cfg.message ?: '').toString().trim()}"
                break
            default:
                rawActSig = "A:${type}:${devs}:${groovy.json.JsonOutput.toJson(cfg)}"
        }
        String meterSig = (brParseInt(cfg.meteringMs, 0) > 0) ? ":m=${brParseInt(cfg.meteringMs, 0)}" : ""
        return "${disPfx}${rawActSig}${meterSig}"
    }

    return "${disPfx}${kind}:${type}:${devs}"
}

List<Long> brSortedLongs(def raw) {
    Set<Long> out = new TreeSet<Long>()
    if (raw instanceof Collection) {
        ((Collection) raw).each { v ->
            if (v != null && v.toString().trim().isLong()) out.add(v.toString().trim().toLong())
        }
    } else if (raw != null && raw.toString().trim().isLong()) {
        out.add(raw.toString().trim().toLong())
    }
    return new ArrayList<Long>(out)
}

List<Integer> brParseIntList(def raw) {
    if (raw == null) return []
    if (raw instanceof Collection) {
        List<Integer> res = []
        ((Collection) raw).each { v ->
            if (v != null && v.toString().trim().isInteger()) res << v.toString().trim().toInteger()
        }
        return res
    }
    String s = raw.toString().trim()
    if (!s || s == "[]") return []
    return s.findAll(/-?\d+/).collect { it.toInteger() }
}

Boolean brParseBool(def raw, Boolean fallback = false) {
    if (raw == null) return fallback
    if (raw instanceof Boolean) return (Boolean) raw
    String s = raw.toString().trim().toLowerCase()
    if (s == "true" || s == "1") return true
    if (s == "false" || s == "0") return false
    return fallback
}

int brParseInt(def raw, int fallback = 0) {
    Double d = brParseDouble(raw)
    return (d != null) ? (int) Math.round(d) : fallback
}

Double brParseDouble(def raw) {
    if (raw == null) return null
    if (raw instanceof Number) {
        double d = ((Number) raw).doubleValue()
        return (Double.isNaN(d) || Double.isInfinite(d)) ? null : d
    }
    String s = raw.toString().trim()
    if (!s) return null
    try {
        double d = Double.parseDouble(s)
        return (Double.isNaN(d) || Double.isInfinite(d)) ? null : d
    } catch (Exception ignored) {
        return null
    }
}

String brCanonicalNumStr(def raw) {
    Double d = brParseDouble(raw)
    if (d == null) return ""
    if (Math.abs(d - Math.rint(d)) < 0.0001d) return ((long) Math.rint(d)).toString()
    return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()
}

String brNormalizeHHmm(def raw, String fallback = "00:00") {
    if (raw == null) return fallback
    String s = raw.toString().trim()
    if (!s) return fallback
    def isoMatch = (s =~ /T(\d{2}):(\d{2})/)
    if (isoMatch.find()) {
        return "${isoMatch.group(1)}:${isoMatch.group(2)}"
    }
    def hmMatch = (s =~ /^(\d{1,2}):(\d{2})/)
    if (hmMatch.find()) {
        int h = Math.min(Math.max(hmMatch.group(1).toInteger(), 0), 24)
        int m = Math.min(Math.max(hmMatch.group(2).toInteger(), 0), 59)
        return String.format("%02d:%02d", h, m)
    }
    if (s.length() == 4 && s.isInteger()) {
        return "${s.substring(0, 2)}:${s.substring(2, 4)}"
    }
    return fallback
}

String brNormalizeNumericOp(def raw, String fallback = "lte") {
    String s = (raw ?: "").toString().trim().toLowerCase()
    switch (s) {
        case "lt": case "<": return "lt"
        case "lte": case "<=": return "lte"
        case "gt": case ">": return "gt"
        case "gte": case ">=": return "gte"
        case "eq": case "=": case "==": return "eq"
        case "neq": case "!=": return "neq"
        default: return fallback
    }
}

Map brResolveHubitatColor(String colorName, String hexColor) {
    String c = (colorName ?: "").trim().toLowerCase()
    switch (c) {
        case "white": return [hue: 52, saturation: 19]
        case "daylight": return [hue: 53, saturation: 91]
        case "soft white": return [hue: 23, saturation: 56]
        case "warm white": return [hue: 20, saturation: 80]
        case "blue": return [hue: 65, saturation: 100]
        case "green": return [hue: 39, saturation: 100]
        case "yellow": return [hue: 25, saturation: 100]
        case "orange": return [hue: 11, saturation: 100]
        case "purple": return [hue: 75, saturation: 100]
        case "pink": return [hue: 83, saturation: 100]
        case "red": return [hue: 100, saturation: 100]
    }
    String hx = (hexColor ?: "").trim()
    def m = (hx =~ /^#?([0-9a-fA-F]{6})$/)
    if (m.find()) {
        String hex = m.group(1)
        double r = Integer.parseInt(hex.substring(0, 2), 16) / 255.0d
        double g = Integer.parseInt(hex.substring(2, 4), 16) / 255.0d
        double b = Integer.parseInt(hex.substring(4, 6), 16) / 255.0d
        double maxC = Math.max(r, Math.max(g, b))
        double minC = Math.min(r, Math.min(g, b))
        double delta = maxC - minC
        double hDeg = 0d
        if (delta > 0.0001d) {
            if (maxC == r) hDeg = 60.0d * (((g - b) / delta) % 6.0d)
            else if (maxC == g) hDeg = 60.0d * (((b - r) / delta) + 2.0d)
            else hDeg = 60.0d * (((r - g) / delta) + 4.0d)
            if (hDeg < 0d) hDeg += 360.0d
        }
        int hue100 = (int) Math.round(hDeg / 3.6d)
        int sat100 = (maxC <= 0.0001d) ? 0 : (int) Math.round((delta / maxC) * 100.0d)
        return [hue: Math.min(Math.max(hue100, 0), 100), saturation: Math.min(Math.max(sat100, 0), 100)]
    }
    return [hue: 11, saturation: 100]
}

Map brExtractModesConfig(def rawModes) {
    if (rawModes == null) return null
    List items = (rawModes instanceof Collection) ? (List) rawModes : rawModes.toString().replaceAll(/^\[|\]$/, "").split(",").collect { it.trim().replaceAll(/^["']+|["']+$/, "").trim() }.findAll { !it.isEmpty() }
    if (items.isEmpty()) return null
    List hubModes = location?.modes ?: []
    List<Long> modeIds = []
    List<String> modeNames = []
    items.each { def item ->
        String s = item.toString().trim().replaceAll(/^["']+|["']+$/, "").trim()
        if (!s) return
        if (s.isLong()) {
            Long idL = s.toLong()
            def found = hubModes.find { (it.id as Long) == idL }
            if (found != null) {
                if (!modeIds.contains(idL)) modeIds << idL
                if (!modeNames.contains(found.name.toString())) modeNames << found.name.toString()
            } else if (!modeIds.contains(idL)) {
                modeIds << idL
            }
        } else {
            def found = hubModes.find { it.name.toString().equalsIgnoreCase(s) }
            if (found != null) {
                Long idL = found.id as Long
                if (!modeIds.contains(idL)) modeIds << idL
                if (!modeNames.contains(found.name.toString())) modeNames << found.name.toString()
            } else if (!modeNames.contains(s)) {
                modeNames << s
            }
        }
    }
    if (modeIds.isEmpty() && modeNames.isEmpty()) return null
    return [modeIds: modeIds, modes: modeNames]
}

List<Integer> brExtractDaysOfWeek(def rawDays) {
    if (rawDays == null) return []
    Map<String, Integer> dayMap = [
        "monday": 1, "mon": 1, "1": 1,
        "tuesday": 2, "tue": 2, "2": 2,
        "wednesday": 3, "wed": 3, "3": 3,
        "thursday": 4, "thu": 4, "4": 4,
        "friday": 5, "fri": 5, "5": 5,
        "saturday": 6, "sat": 6, "6": 6,
        "sunday": 7, "sun": 7, "7": 7
    ]
    List items = (rawDays instanceof Collection) ? (List) rawDays : rawDays.toString().replaceAll(/^\[|\]$/, "").split(",").collect { it.trim().replaceAll(/^["']+|["']+$/, "").trim() }
    Set<Integer> out = new TreeSet<Integer>()
    items.each { def d ->
        Integer v = dayMap[d?.toString()?.trim()?.replaceAll(/^["']+|["']+$/, "")?.trim()?.toLowerCase()]
        if (v != null) out.add(v)
    }
    return new ArrayList<Integer>(out)
}

String brResolveTriggerNumericOp(String trigLow, def explicitRel) {
    if (explicitRel != null && explicitRel.toString().trim() != "") {
        String r = explicitRel.toString().trim().toLowerCase()
        if (r.contains("change")) return "changes"
        return brNormalizeNumericOp(r, "gt")
    }
    if (trigLow.contains("change")) return "changes"
    if (trigLow.contains("<=")) return "lte"
    if (trigLow.contains(">=")) return "gte"
    if (trigLow.contains("!=") || trigLow.contains("not equal")) return "neq"
    if (trigLow.contains("<") || trigLow.contains("below") || trigLow.contains("drops") || trigLow.contains("less") || trigLow.contains("decreas")) return "lt"
    if (trigLow.contains("=")) return "eq"
    return "gt"
}

List<String> brExtractLockCodes(def rawCodes) {
    if (rawCodes == null) return []
    List items = (rawCodes instanceof Collection) ? (List) rawCodes : rawCodes.toString().replaceAll(/^\[|\]$/, "").split(",").collect { it.trim().replaceAll(/^["']+|["']+$/, "").trim() }
    List<String> out = []
    items.each { def c ->
        String s = (c ?: "").toString().trim().replaceAll(/^["']+|["']+$/, "").trim()
        if (!s) return
        if (s.equalsIgnoreCase("any") || s.equalsIgnoreCase("any lock code") || s == "*") {
            if (!out.contains("any")) out << "any"
        } else if (!out.contains(s)) {
            out << s
        }
    }
    return out
}

List<String> brExtractHsmStatuses(def rawHsm) {
    if (rawHsm == null) return []
    List items = (rawHsm instanceof Collection) ? (List) rawHsm : rawHsm.toString().replaceAll(/^\[|\]$/, "").split(",").collect { it.trim().replaceAll(/^["']+|["']+$/, "").trim() }
    List<String> out = []
    items.each { def item ->
        String s = (item ?: "").toString().trim()
        if (!s) return
        String low = s.toLowerCase()
        String norm = null
        if (low in ["armedaway", "armed away", "arm away"]) norm = "armedAway"
        else if (low in ["armedhome", "armed home", "arm home"]) norm = "armedHome"
        else if (low in ["armednight", "armed night", "arm night"]) norm = "armedNight"
        else if (low in ["alldisarmed", "all disarmed", "disarm all"]) norm = "allDisarmed"
        else if (low in ["disarmed", "disarm"]) norm = "disarmed"
        else if (low in ["armingaway", "arming away"]) norm = "armingAway"
        else if (low in ["arminghome", "arming home"]) norm = "armingHome"
        else if (low in ["armingnight", "arming night"]) norm = "armingNight"
        else if (low.contains("change") || low == "any") norm = "any"
        else if (low.contains("away")) norm = "armedAway"
        else if (low.contains("home")) norm = "armedHome"
        else if (low.contains("night")) norm = "armedNight"
        else if (low.contains("all") && low.contains("disarm")) norm = "allDisarmed"
        else if (low.contains("disarm")) norm = "disarmed"
        if (norm != null && !out.contains(norm)) out << norm
    }
    return out
}

List<String> brExtractHsmAlerts(def rawAlerts) {
    if (rawAlerts == null) return ["any"]
    List items = (rawAlerts instanceof Collection) ? (List) rawAlerts : rawAlerts.toString().replaceAll(/^\[|\]$/, "").split(",").collect { it.trim() }
    List<String> out = []
    items.each { def item ->
        String low = (item ?: "").toString().trim().toLowerCase()
        if (!low) return
        String norm = "any"
        if (low.contains("intrusion") && low.contains("home")) norm = "intrusion-home"
        else if (low.contains("intrusion") && low.contains("night")) norm = "intrusion-night"
        else if (low.contains("intrusion")) norm = "intrusion"
        else if (low.contains("smoke")) norm = "smoke"
        else if (low.contains("water")) norm = "water"
        else if (low.contains("arming") || low.contains("failure")) norm = "arming"
        else if (low.contains("cancel")) norm = "cancel"
        else if (low in ["intrusion", "intrusion-home", "intrusion-night", "smoke", "water", "arming", "cancel", "rule", "any"]) norm = low
        if (!out.contains(norm)) out << norm
    }
    return out.isEmpty() ? ["any"] : out
}

String brNormalizeHsmOperation(def rawOp) {
    String low = (rawOp ?: "").toString().trim().toLowerCase()
    if (low in ["armaway", "arm away"] || low.contains("away")) return "armAway"
    if (low in ["armhome", "arm home"] || low.contains("home")) return "armHome"
    if (low in ["armnight", "arm night"] || low.contains("night")) return "armNight"
    if (low in ["disarmall", "disarm all"] || (low.contains("disarm") && low.contains("all"))) return "disarmAll"
    if (low in ["armrules", "arm rules"] || (low.contains("arm") && low.contains("rule"))) return "armRules"
    if (low in ["disarmrules", "disarm rules"] || (low.contains("disarm") && low.contains("rule"))) return "disarmRules"
    if (low in ["cancelalerts", "cancel alerts"] || low.contains("cancel")) return "cancelAlerts"
    return "disarm"
}

String brSummarizeDevs(List<Long> devIds, Map<Long, String> devLabels) {
    if (!devIds || devIds.isEmpty()) return "Devices"
    List<String> names = devIds.collect { Long id -> devLabels[id] ?: "Device #${id}" }
    return (names.size() <= 2) ? names.join(", ") : "${names[0]} +${names.size() - 1}"
}

String brResolveHubVarTimeHHmm(def rawVarName, String fallback = "08:00") {
    String vn = (rawVarName ?: "").toString().trim()
    if (!vn) return fallback
    try {
        Map allGv = getAllGlobalVars() ?: [:]
        def entry = allGv.find { k, v -> k?.toString()?.equalsIgnoreCase(vn) }?.value
        if (entry != null) {
            def val = (entry instanceof Map) ? entry.value : entry
            if (val != null && val.toString().trim()) {
                return brNormalizeHHmm(val, fallback)
            }
        }
    } catch (Exception ignored) {}
    return fallback
}