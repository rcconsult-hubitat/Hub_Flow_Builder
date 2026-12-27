library(
    name: "HubFlowBuilderFlowActions",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Device Action Executor, Capture/Restore, Message Interpolation, and Local/Global Variable Runtime for Hub Flow Builder Flow."
)

String interpolateMessage(Map doc, String rawMsg) {
    if (!rawMsg) return ""
    if (!rawMsg.contains("%")) return rawMsg
    Map ctx = (simSandboxCtx != null && simSandboxCtx.triggerContext instanceof Map)
        ? (Map) simSandboxCtx.triggerContext
        : ((state.lastTriggerContext instanceof Map) ? (Map) state.lastTriggerContext : [:])
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    Date nowDt = new Date(simNowMs())
    String devStr = (ctx.device ?: "Trigger").toString()
    String valStr = (ctx.value != null ? ctx.value.toString() : "")
    String dateStr = nowDt.format("yyyy-MM-dd", tz)
    String timeStr = nowDt.format("HH:mm", tz)
    String out = rawMsg
        .replace("%device%", devStr)
        .replace("%value%", valStr)
        .replace("%date%", dateStr)
        .replace("%time%", timeStr)

    if (out.contains("%lowBatterySummary%")) {
        out = out.replace("%lowBatterySummary%", buildLowBatterySummaryText(doc))
    }
    if (out.contains("%inactiveDevicesSummary%")) {
        out = out.replace("%inactiveDevicesSummary%", buildInactiveDevicesSummaryText(doc))
    }

    if (!out.contains("%")) return out
    Map<String, Object> localLive = getLocalVariablesLiveMap(doc)
    localLive.each { String k, Object v ->
        if (k) {
            String sv = (v != null ? v.toString() : "")
            out = out.replace("%local.${k}%", sv).replace("%${k}%", sv)
        }
    }
    if (out.contains("%")) {
        if (simSandboxCtx != null && simSandboxCtx.globalVars instanceof Map) {
            ((Map) simSandboxCtx.globalVars).each { def kObj, def gvVal ->
                String k = (kObj ?: "").toString()
                if (k) {
                    String sv = (gvVal != null ? gvVal.toString() : "")
                    out = out.replace("%global.${k}%", sv).replace("%${k}%", sv)
                }
            }
        }
        try {
            Map allGv = getAllGlobalVars() ?: [:]
            allGv.each { def kObj, def rec ->
                String k = (kObj ?: "").toString()
                if (k) {
                    def gvVal = (rec instanceof Map) ? rec.value : rec?.value
                    String sv = (gvVal != null ? gvVal.toString() : "")
                    out = out.replace("%global.${k}%", sv).replace("%${k}%", sv)
                }
            }
        } catch (Exception ignored) {}
    }
    return out
}

String buildLowBatterySummaryText(Map doc) {
    Set<Long> batDevIds = new LinkedHashSet<Long>()
    Double thresh = 25.0d
    Closure scanCond = { Map c ->
        if (c?.type == "battery") {
            Map cfg = (c.config instanceof Map) ? (Map) c.config : c
            extractDeviceIds(cfg).each { batDevIds.add(it) }
            Double tv = parseDoubleSafe(cfg.value)
            if (tv != null && tv > 0) thresh = tv
        }
    }
    if (doc?.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, scanCond)
    }
    List nodes = (doc?.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def nObj ->
        if (!(nObj instanceof Map) || nObj.disabled == true) return
        Map n = (Map) nObj
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (n.kind == "trigger") {
            expandTriggerSpecs(n).each { Map sp ->
                if (sp.type == "battery") {
                    Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                    extractDeviceIds(spCfg).each { batDevIds.add(it) }
                    Double tv = parseDoubleSafe(spCfg.value)
                    if (tv != null && tv > 0) thresh = tv
                }
            }
        }
        walkConditionGroupItems(cfg, scanCond)
        if (cfg.branches instanceof List) {
            ((List) cfg.branches).each { b -> if (b instanceof Map) walkConditionGroupItems((Map) b, scanCond) }
        }
    }
    List<Map> lowItems = []
    batDevIds.each { Long dId ->
        def d = resolveDevice(dId)
        Double bv = parseDoubleSafe(readEffectiveDeviceAttr(d, "battery"))
        if (d != null && bv != null && bv <= thresh) {
            String nm = (d.displayName ?: d.label ?: d.name ?: "Device #${dId}").toString().trim()
            lowItems << [name: nm, pct: Math.round(bv)]
        }
    }
    lowItems.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    if (lowItems.isEmpty()) return "All monitored batteries OK"
    return lowItems.collect { "${it.name}: ${it.pct}%" }.join(", ")
}

String buildInactiveDevicesSummaryText(Map doc) {
    Set<Long> actDevIds = new LinkedHashSet<Long>()
    long thrMs = 24L * 3600L * 1000L
    Closure scanCond = { Map c ->
        if (c?.type == "deviceActivity") {
            Map cfg = (c.config instanceof Map) ? (Map) c.config : c
            extractDeviceIds(cfg).each { actDevIds.add(it) }
            long sec = (((cfg.hours ?: 0) as long) * 3600L) + (((cfg.minutes ?: 0) as long) * 60L)
            if (sec >= 60L) thrMs = sec * 1000L
        }
    }
    if (doc?.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, scanCond)
    }
    List nodes = (doc?.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { def nObj ->
        if (!(nObj instanceof Map) || nObj.disabled == true) return
        Map n = (Map) nObj
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        walkConditionGroupItems(cfg, scanCond)
        if (cfg.branches instanceof List) {
            ((List) cfg.branches).each { b -> if (b instanceof Map) walkConditionGroupItems((Map) b, scanCond) }
        }
    }
    long nowMs = now()
    List<Map> staleItems = []
    actDevIds.each { Long dId ->
        def d = resolveDevice(dId)
        if (d == null) return
        Date la = null
        try { la = d.getLastActivity() } catch (Exception ignored) {}
        long ageMs = (la != null) ? (nowMs - la.time) : Long.MAX_VALUE
        if (la == null || ageMs >= thrMs) {
            String nm = (d.displayName ?: d.label ?: d.name ?: "Device #${dId}").toString().trim()
            String ageStr = (la == null) ? "no activity" : "${Math.round(ageMs / 3600000.0d * 10.0d) / 10.0d}h ago"
            staleItems << [name: nm, age: ageStr]
        }
    }
    staleItems.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    if (staleItems.isEmpty()) return "All monitored devices active"
    return staleItems.collect { "${it.name} (${it.age})" }.join(", ")
}

void eachMeteredDevice(List devs, Map cfg, Closure body) {
    if (devs == null || devs.isEmpty()) return
    List targetDevs = devs
    int pickCnt = clampInt(cfg?.randomPickCount, 0, 100, 0)
    if (pickCnt > 0 && pickCnt < devs.size()) {
        targetDevs = new ArrayList(devs)
        Collections.shuffle(targetDevs, new Random())
        targetDevs = targetDevs.take(pickCnt)
    }
    int meterMs = clampInt(cfg?.meteringMs, 0, 2000, 0)
    boolean sendTwice = (cfg?.sendTwice == true)
    targetDevs.eachWithIndex { def d, int idx ->
        if (idx > 0 && meterMs > 0) {
            try { pauseExecution(meterMs) } catch (Exception ignored) {}
        }
        body.call(d)
        if (sendTwice) {
            try { pauseExecution(150) } catch (Exception ignored) {}
            body.call(d)
        }
    }
}

String executeActionNode(Map doc, Map node, Boolean dryRun = false) {
    List<Map> specs = expandActionSpecs(node)
    if (specs.isEmpty()) return ""
    List<String> parts = []
    specs.each { Map sp ->
        parts << executeSingleActionSpec(doc, node, sp, dryRun, false)
    }
    return parts.join(" -> ")
}

String executeSingleActionSpec(Map doc, Map node, Map spec, Boolean dryRun = false, Boolean skipDelay = false) {
    String aType = (spec.type ?: "").toString()
    Map cfg = (spec.config instanceof Map) ? (Map) spec.config : [:]
    List<Long> devIds = extractDeviceIds(cfg)
    List devs = devIds.collect { resolveDevice(it) }.findAll { it != null }
    String devNames = devs.collect { formatDeviceLogRef(it) }.join(", ")

    int delaySec = Math.max(((cfg.delaySeconds ?: 0) as int), 0)
    if (!skipDelay && delaySec > 0 && !(aType in ["repeatAction", "stopRepeat", "cancelPendingWaits"])) {
        String dSummary = "Delayed ${formatDurationSeconds(delaySec)}: ${aType}${devNames ? ' (' + devNames + ')' : ''}"
        if (!dryRun) {
            long nowMs = now()
            enqueuePendingWait([
                waitId     : "ad_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                runId      : "ad_${nowMs}",
                nodeId     : (node.id ?: "").toString(),
                specId     : (spec.id ?: node.id ?: "").toString(),
                type       : "actionDelay",
                createdAt  : nowMs,
                resumeEpoch: nowMs + (delaySec * 1000L),
                description: dSummary
            ])
            rescheduleNextWakeup()
            logFlow(doc, "actions", "Action: ${dSummary}")
            recordTrace("action", dSummary)
        }
        return dSummary
    }

    String summary = "${aType}"
    boolean hadTopError = false
    List<Long> autoOffEligibleIds = []
    Integer modeOverrideAutoOffSec = null
    try {
        switch (aType) {
            case "turnOn":
                summary = "On: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "on") { d.on() } }
                autoOffEligibleIds.addAll(devIds)
                break

            case "turnOff":
                summary = "Off: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "off") { d.off() } }
                break

            case "toggle":
                Integer tLvl = ((cfg.levelVar != null && cfg.levelVar.toString().trim() != "") || (cfg.level != null && cfg.level.toString().trim() != ""))
                    ? resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
                    : null
                Integer tCt = ((cfg.ctVar != null && cfg.ctVar.toString().trim() != "") || (cfg.colorTemperature != null && cfg.colorTemperature.toString().trim() != ""))
                    ? resolveIntWithVar(doc, cfg.colorTemperature, cfg.ctVar, 1500, 9000, 2700)
                    : null
                summary = "Toggle: ${devNames}${tCt != null ? ' (' + tCt + 'K)' : ''}${tLvl != null ? ' @ ' + tLvl + '%' : ''}"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        safeDeviceCall(d, "toggle") {
                            if (d.currentValue("switch")?.toString() == "on") {
                                d.off()
                            } else {
                                if (tCt != null && d.hasCommand("setColorTemperature")) {
                                    if (tLvl != null) d.setColorTemperature(tCt, tLvl) else d.setColorTemperature(tCt)
                                } else if (tLvl != null && d.hasCommand("setLevel")) {
                                    d.setLevel(tLvl)
                                } else {
                                    d.on()
                                }
                                if (d?.id != null && (tLvl == null || tLvl > 0)) autoOffEligibleIds << (d.id as Long)
                            }
                        }
                    }
                } else {
                    devs.each { d ->
                        if (d?.id != null && readEffectiveDeviceAttr(d, "switch")?.toString() != "on" && (tLvl == null || tLvl > 0)) {
                            autoOffEligibleIds << (d.id as Long)
                        }
                    }
                }
                break

            case "setLevel":
                int lvl = resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
                Double dur = parseDoubleSafe(cfg.duration)
                summary = (dur != null && dur > 0) ? "Dim: ${devNames} -> ${lvl}% (fade ${dur}s)" : "Dim: ${devNames} -> ${lvl}%"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        safeDeviceCall(d, "setLevel") {
                            if (dur != null && dur > 0) d.setLevel(lvl, dur) else d.setLevel(lvl)
                        }
                    }
                }
                if (lvl > 0) autoOffEligibleIds.addAll(devIds)
                break

            case "adjustLevel":
                double deltaD = resolveNumericWithVar(doc, cfg.delta, cfg.deltaVar, 10d)
                int delta = (int) Math.round(deltaD)
                Double dur = parseDoubleSafe(cfg.duration)
                boolean wrapLvl = (cfg.wrap == true)
                String sign = (delta >= 0) ? "+${delta}" : "${delta}"
                summary = "Adjust Dimmer (${sign}%): ${devNames}"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        safeDeviceCall(d, "setLevel") {
                            int curLvl = clampInt(d.currentValue("level"), 0, 100, (d.currentValue("switch")?.toString() == "on" ? 100 : 0))
                            int nextLvl = curLvl + delta
                            if (wrapLvl) {
                                if (nextLvl > 100) nextLvl = nextLvl - 100
                                else if (nextLvl < 0) nextLvl = 100 + nextLvl
                            }
                            nextLvl = Math.min(Math.max(nextLvl, 0), 100)
                            if (dur != null && dur > 0) d.setLevel(nextLvl, dur) else d.setLevel(nextLvl)
                        }
                    }
                }
                break

            case "startLevelChange":
                String dir = ((cfg.direction ?: "up").toString().toLowerCase() == "down") ? "down" : "up"
                summary = "Start Level Change (${dir}): ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "startLevelChange") { d.startLevelChange(dir) } }
                break

            case "stopLevelChange":
                summary = "Stop Level Change: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "stopLevelChange") { d.stopLevelChange() } }
                break

            case "setColor":
                String cMode = (cfg.mode ?: "custom").toString().toLowerCase()
                int l = resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
                if (cMode == "random") {
                    Random rnd = new Random()
                    int rh = rnd.nextInt(101)
                    int rs = 80 + rnd.nextInt(21)
                    summary = "Set Random Color: ${devNames} -> [hue:${rh}, sat:${rs}, level:${l}]"
                    if (!dryRun) {
                        Map colorMap = [hue: rh, saturation: rs, level: l]
                        eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "setColor") { d.setColor(colorMap) } }
                    }
                } else if (cMode == "stephue") {
                    int dh = clampInt(cfg.deltaHue, -100, 100, 5)
                    int s = clampInt(cfg.saturation, 0, 100, 100)
                    summary = "Step Hue (${dh >= 0 ? '+' + dh : dh}): ${devNames}"
                    if (!dryRun) {
                        eachMeteredDevice(devs, cfg) { d ->
                            safeDeviceCall(d, "setColor") {
                                int curH = clampInt(d.currentValue("hue"), 0, 100, 0)
                                int nextH = (curH + dh) % 101
                                if (nextH < 0) nextH += 101
                                int useL = (cfg.preserveLevel == true) ? clampInt(d.currentValue("level"), 1, 100, l) : l
                                d.setColor([hue: nextH, saturation: s, level: useL])
                            }
                        }
                    }
                } else if (cMode == "toggle") {
                    int h = clampInt(cfg.hue, 0, 100, 11)
                    int s = clampInt(cfg.saturation, 0, 100, 100)
                    summary = "Toggle Color: ${devNames} -> [hue:${h}, sat:${s}, level:${l}]"
                    if (!dryRun) {
                        Map colorMap = [hue: h, saturation: s, level: l]
                        eachMeteredDevice(devs, cfg) { d ->
                            safeDeviceCall(d, "setColor") {
                                boolean isOn = (d.currentValue("switch")?.toString() == "on")
                                Double curH = parseDoubleSafe(d.currentValue("hue"))
                                if (isOn && curH != null && Math.abs(curH - h) <= 3.0d) d.off()
                                else d.setColor(colorMap)
                            }
                        }
                    }
                } else {
                    int h = clampInt(cfg.hue, 0, 100, 11)
                    int s = clampInt(cfg.saturation, 0, 100, 100)
                    summary = "Set Color: ${devNames} -> [hue:${h}, sat:${s}, level:${l}]"
                    if (!dryRun) {
                        Map colorMap = [hue: h, saturation: s, level: l]
                        eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "setColor") { d.setColor(colorMap) } }
                    }
                }
                if (l > 0) autoOffEligibleIds.addAll(devIds)
                break

            case "setColorTemperature":
                int ct = resolveIntWithVar(doc, cfg.colorTemperature, cfg.ctVar, 1500, 9000, 2700)
                Integer lvl = ((cfg.levelVar != null && cfg.levelVar.toString().trim() != "") || (cfg.level != null && cfg.level.toString().trim() != ""))
                    ? resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
                    : null
                Double dur = parseDoubleSafe(cfg.duration)
                summary = "Set CT: ${devNames} -> ${ct}K${lvl != null ? ' @ ' + lvl + '%' : ''}${dur != null && dur > 0 ? ' (fade ' + dur + 's)' : ''}"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        safeDeviceCall(d, "setColorTemperature") {
                            if (lvl != null && dur != null && dur > 0) d.setColorTemperature(ct, lvl, dur)
                            else if (lvl != null) d.setColorTemperature(ct, lvl)
                            else d.setColorTemperature(ct)
                        }
                    }
                }
                if (lvl == null || lvl > 0) autoOffEligibleIds.addAll(devIds)
                break

            case "setModeLighting":
                Map presets = (cfg.presets instanceof Map) ? (Map) cfg.presets : [:]
                String curModeName = simLocationMode()
                Long curModeId = simLocationModeId(curModeName)
                Map pEntry = null
                if (curModeId != null && presets.containsKey(curModeId.toString()) && presets[curModeId.toString()] instanceof Map) {
                    pEntry = (Map) presets[curModeId.toString()]
                } else if (curModeName && presets.containsKey(curModeName) && presets[curModeName] instanceof Map) {
                    pEntry = (Map) presets[curModeName]
                } else {
                    def ciKey = presets.keySet().find { it != null && it.toString().equalsIgnoreCase(curModeName ?: "") }
                    if (ciKey != null && presets[ciKey] instanceof Map) pEntry = (Map) presets[ciKey]
                    else if (presets.default instanceof Map) pEntry = (Map) presets.default
                }
                String mAct = (pEntry?.action ?: "skip").toString().trim().toLowerCase()
                if (mAct == "off") {
                    summary = "Mode Lighting (${curModeName ?: 'Current'} -> Off): ${devNames}"
                    if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "off") { d.off() } }
                } else if (mAct == "on") {
                    int mLvl = clampInt(pEntry?.level, 0, 100, 100)
                    Integer mCt = (pEntry?.colorTemperature != null && pEntry.colorTemperature.toString().trim() != "")
                        ? clampInt(pEntry.colorTemperature, 1500, 9000, 2700)
                        : null
                    if (pEntry?.autoOffSeconds != null && pEntry.autoOffSeconds.toString().trim() != "") {
                        Double parsedAo = parseDoubleSafe(pEntry.autoOffSeconds)
                        if (parsedAo != null) {
                            modeOverrideAutoOffSec = Math.max((int) Math.round(parsedAo), 0)
                        }
                    }
                    summary = "Mode Lighting (${curModeName ?: 'Current'} -> ${mLvl}%${mCt != null ? ' @ ' + mCt + 'K' : ''}): ${devNames}"
                    if (!dryRun) {
                        eachMeteredDevice(devs, cfg) { d ->
                            safeDeviceCall(d, "setModeLighting") {
                                if (mLvl <= 0) {
                                    d.off()
                                } else if (mCt != null && d.hasCommand("setColorTemperature")) {
                                    d.setColorTemperature(mCt, mLvl)
                                } else if (d.hasCommand("setLevel")) {
                                    d.setLevel(mLvl)
                                } else {
                                    d.on()
                                }
                            }
                        }
                    }
                    if (mLvl > 0) autoOffEligibleIds.addAll(devIds)
                } else {
                    summary = "Mode Lighting (${curModeName ?: 'Current'} -> Skip)"
                }
                break

            case "adjustColorTemperature":
                double ctDeltaD = resolveNumericWithVar(doc, cfg.delta, cfg.deltaVar, 200d)
                int ctDelta = (int) Math.round(ctDeltaD)
                int minCt = clampInt(cfg.minCT, 1500, 9000, 1800)
                int maxCt = Math.max(clampInt(cfg.maxCT, 1500, 9000, 6500), minCt)
                Double dur = parseDoubleSafe(cfg.duration)
                String ctSign = (ctDelta >= 0) ? "+${ctDelta}" : "${ctDelta}"
                summary = "Adjust CT (${ctSign}K): ${devNames}"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        safeDeviceCall(d, "setColorTemperature") {
                            int curCt = clampInt(d.currentValue("colorTemperature"), minCt, maxCt, 2700)
                            int nextCt = Math.min(Math.max(curCt + ctDelta, minCt), maxCt)
                            if (dur != null && dur > 0 && d.currentValue("level") != null) {
                                int curLvl = clampInt(d.currentValue("level"), 1, 100, 100)
                                d.setColorTemperature(nextCt, curLvl, dur)
                            } else {
                                d.setColorTemperature(nextCt)
                            }
                        }
                    }
                }
                break

            case "setCircadianCT":
                int minCt = clampInt(cfg.minCT, 1500, 9000, 2700)
                int maxCt = Math.max(clampInt(cfg.maxCT, 1500, 9000, 5500), minCt)
                boolean adjBri = (cfg.adjustBrightness == true)
                int minLvl = clampInt(cfg.minLevel, 1, 100, 30)
                int maxLvl = Math.max(clampInt(cfg.maxLevel, 1, 100, 100), minLvl)
                boolean onlyOn = (cfg.onlyWhenOn != false)
                double solarFactor = 0.0d
                try {
                    Map sun = getSunriseAndSunset() ?: [:]
                    long srMs = (sun.sunrise instanceof Date) ? ((Date) sun.sunrise).time : 0L
                    long ssMs = (sun.sunset instanceof Date) ? ((Date) sun.sunset).time : 0L
                    long curMs = now()
                    if (srMs > 0L && ssMs > srMs && curMs >= srMs && curMs <= ssMs) {
                        double t = (curMs - srMs) / (double) (ssMs - srMs)
                        double u = (2.0d * t) - 1.0d
                        solarFactor = Math.max(0.0d, Math.min(1.0d, 1.0d - (u * u)))
                    }
                } catch (Exception ignored) {}
                int targetCt = (int) Math.round(minCt + ((maxCt - minCt) * solarFactor))
                Integer targetLvl = adjBri ? (int) Math.round(minLvl + ((maxLvl - minLvl) * solarFactor)) : null
                summary = "Circadian CT: ${devNames} -> ${targetCt}K${targetLvl != null ? ' @ ' + targetLvl + '%' : ''}"
                if (!dryRun) {
                    eachMeteredDevice(devs, cfg) { d ->
                        if (!onlyOn || d.currentValue("switch")?.toString() == "on") {
                            safeDeviceCall(d, "setColorTemperature") {
                                if (targetLvl != null && d.hasCommand("setColorTemperature")) {
                                    d.setColorTemperature(targetCt, targetLvl)
                                } else if (d.hasCommand("setColorTemperature")) {
                                    d.setColorTemperature(targetCt)
                                } else if (targetLvl != null && d.hasCommand("setLevel")) {
                                    d.setLevel(targetLvl)
                                }
                            }
                        }
                    }
                }
                break

            case "lock":
                summary = "Lock: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "lock") { d.lock() } }
                break

            case "unlock":
                summary = "Unlock: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "unlock") { d.unlock() } }
                break

            case "openShade":
                summary = "Open Shade: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "open") { d.open() } }
                break

            case "closeShade":
                summary = "Close Shade: ${devNames}"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "close") { d.close() } }
                break

            case "setShadePosition":
                int pos = resolveIntWithVar(doc, cfg.position, cfg.positionVar, 0, 100, 50)
                summary = "Shade Position: ${devNames} -> ${pos}%"
                if (!dryRun) eachMeteredDevice(devs, cfg) { d -> safeDeviceCall(d, "setPosition") { d.setPosition(pos) } }
                break

            case "controlGarageDoor":
                String gCmd = ((cfg.command ?: "open").toString().toLowerCase() == "close") ? "close" : "open"
                summary = "${gCmd.capitalize()} Garage Door: ${devNames}"
                if (!dryRun) devs.each { d -> safeDeviceCall(d, gCmd) { if (gCmd == "close") d.close() else d.open() } }
                break

            case "controlValve":
                String vCmd = ((cfg.command ?: "open").toString().toLowerCase() == "close") ? "close" : "open"
                summary = "${vCmd.capitalize()} Valve: ${devNames}"
                if (!dryRun) devs.each { d -> safeDeviceCall(d, vCmd) { if (vCmd == "close") d.close() else d.open() } }
                break

            case "controlSiren":
                String sCmd = (cfg.command ?: "both").toString().toLowerCase()
                summary = "Alarm (${sCmd}): ${devNames}"
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, sCmd) {
                            if (sCmd == "off") d.off()
                            else if (sCmd == "siren") d.siren()
                            else if (sCmd == "strobe") d.strobe()
                            else d.both()
                        }
                    }
                }
                break

            case "playChime":
                int soundNum = clampInt(cfg.soundNumber, 1, 99, 1)
                summary = "Play Chime #${soundNum}: ${devNames}"
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, "playSound") {
                            if (d.hasCommand("playSound")) d.playSound(soundNum)
                            else if (d.hasCommand("beep")) d.beep()
                            else d.on()
                        }
                    }
                }
                break

            case "setFanSpeed":
                String spd = (cfg.speed ?: "auto").toString()
                summary = "Fan Speed: ${devNames} -> ${spd}"
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, spd == "cycle" ? "cycleSpeed" : "setSpeed") {
                            if (spd == "cycle" && d.hasCommand("cycleSpeed")) d.cycleSpeed()
                            else d.setSpeed(spd)
                        }
                    }
                }
                break

            case "controlThermostat":
                Double hSp = ((cfg.heatingSetpointVar != null && cfg.heatingSetpointVar.toString().trim() != "") || (cfg.heatingSetpoint != null && cfg.heatingSetpoint.toString().trim() != ""))
                    ? resolveNumericWithVar(doc, cfg.heatingSetpoint, cfg.heatingSetpointVar, null)
                    : null
                Double cSp = ((cfg.coolingSetpointVar != null && cfg.coolingSetpointVar.toString().trim() != "") || (cfg.coolingSetpoint != null && cfg.coolingSetpoint.toString().trim() != ""))
                    ? resolveNumericWithVar(doc, cfg.coolingSetpoint, cfg.coolingSetpointVar, null)
                    : null
                Double ecoOff = parseDoubleSafe(cfg.ecoOffset)
                summary = "Thermostat: ${devNames}"
                if (!dryRun) {
                    devs.each { d ->
                        if (cfg.thermostatMode) safeDeviceCall(d, "setThermostatMode") { d.setThermostatMode(cfg.thermostatMode.toString()) }
                        if (cfg.fanMode) safeDeviceCall(d, "setThermostatFanMode") { d.setThermostatFanMode(cfg.fanMode.toString()) }
                        if (hSp != null) safeDeviceCall(d, "setHeatingSetpoint") { d.setHeatingSetpoint(hSp) }
                        else if (ecoOff != null && ecoOff != 0d) {
                            Double curH = parseDoubleSafe(d.currentValue("heatingSetpoint"))
                            if (curH != null) safeDeviceCall(d, "setHeatingSetpoint") { d.setHeatingSetpoint(curH - ecoOff) }
                        }
                        if (cSp != null) safeDeviceCall(d, "setCoolingSetpoint") { d.setCoolingSetpoint(cSp) }
                        else if (ecoOff != null && ecoOff != 0d) {
                            Double curC = parseDoubleSafe(d.currentValue("coolingSetpoint"))
                            if (curC != null) safeDeviceCall(d, "setCoolingSetpoint") { d.setCoolingSetpoint(curC + ecoOff) }
                        }
                    }
                }
                break

            case "customCommand":
                String cmdName = (cfg.command ?: "").toString().trim()
                List rawParams = (cfg.parameters instanceof List) ? (List) cfg.parameters : []
                List coerced = rawParams.collect { def p ->
                    if (p instanceof Map) {
                        String pType = (p.type ?: "string").toString().toLowerCase()
                        String pVal = interpolateMessage(doc, (p.value != null ? p.value.toString() : ""))
                        if (pType in ["number", "integer", "int"]) return pVal.isLong() ? pVal.toLong() : (parseDoubleSafe(pVal) ?: 0)
                        if (pType in ["decimal", "double", "float"]) return parseDoubleSafe(pVal) ?: 0.0d
                        return pVal
                    }
                    return p != null ? interpolateMessage(doc, p.toString()) : ""
                }
                summary = "Command ${cmdName}(${coerced.join(', ')}): ${devNames}"
                if (!dryRun && cmdName) {
                    devs.each { d ->
                        safeDeviceCall(d, cmdName) {
                            if (coerced.isEmpty()) d."${cmdName}"()
                            else d."${cmdName}"(*coerced)
                        }
                    }
                }
                break

            case "httpRequest":
                String method = (cfg.method ?: "GET").toString().trim().toUpperCase()
                String rawUrl = interpolateMessage(doc, (cfg.url ?: "").toString().trim())
                String safeUrlLog = sanitizeLogMessage(rawUrl.contains("?") ? (rawUrl.substring(0, rawUrl.indexOf("?")) + "?[query]") : rawUrl)
                String reqBody = cfg.body != null ? interpolateMessage(doc, cfg.body.toString()) : ""
                String cType = (cfg.contentType ?: "application/json").toString()
                Boolean ignoreSsl = (cfg.ignoreSSLIssues == true)
                summary = "HTTP ${method} ${safeUrlLog}"
                if (!dryRun && (rawUrl.startsWith("http://") || rawUrl.startsWith("https://"))) {
                    Map reqParams = [uri: rawUrl, timeout: 10]
                    if (ignoreSsl && rawUrl.startsWith("https://")) {
                        reqParams.ignoreSSLIssues = true
                    }
                    Map cbData = [method: method, safeUrl: safeUrlLog]
                    if (method == "POST") {
                        reqParams.requestContentType = cType
                        reqParams.contentType = cType
                        reqParams.body = reqBody
                        asynchttpPost("handleAsyncHttpActionResponse", reqParams, cbData)
                    } else if (method == "PUT") {
                        reqParams.requestContentType = cType
                        reqParams.contentType = cType
                        reqParams.body = reqBody
                        asynchttpPut("handleAsyncHttpActionResponse", reqParams, cbData)
                    } else {
                        asynchttpGet("handleAsyncHttpActionResponse", reqParams, cbData)
                    }
                }
                break

            case "mirrorDevices":
                Long explicitSrcId = (cfg.sourceDeviceId != null && cfg.sourceDeviceId.toString().trim().isLong()) ? cfg.sourceDeviceId.toString().trim().toLong() : null
                Map trigCtx = (state.lastTriggerContext instanceof Map) ? (Map) state.lastTriggerContext : [:]
                Long ctxDevId = (trigCtx.deviceId != null && trigCtx.deviceId.toString().isLong()) ? trigCtx.deviceId.toString().toLong() : null
                def srcDev = resolveDevice(explicitSrcId ?: ctxDevId)
                if (srcDev == null && !devs.isEmpty()) srcDev = devs[0]
                List followers = devs.findAll { d -> srcDev == null || (d.id as Long) != (srcDev.id as Long) }
                String srcNm = (srcDev != null) ? formatDeviceLogRef(srcDev) : "Source"
                summary = "Mirror '${srcNm}' -> ${followers.collect { formatDeviceLogRef(it) }.join(', ')}"
                if (!dryRun && srcDev != null && !followers.isEmpty()) {
                    String sSw = srcDev.currentValue("switch")?.toString()
                    Integer sLvl = parseDoubleSafe(srcDev.currentValue("level")) != null ? clampInt(srcDev.currentValue("level"), 0, 100, 100) : null
                    Integer sCt = parseDoubleSafe(srcDev.currentValue("colorTemperature")) != null ? clampInt(srcDev.currentValue("colorTemperature"), 1500, 9000, 2700) : null
                    Integer sHue = parseDoubleSafe(srcDev.currentValue("hue")) != null ? clampInt(srcDev.currentValue("hue"), 0, 100, 0) : null
                    Integer sSat = parseDoubleSafe(srcDev.currentValue("saturation")) != null ? clampInt(srcDev.currentValue("saturation"), 0, 100, 100) : null
                    String cModeSrc = srcDev.currentValue("colorMode")?.toString()?.toUpperCase()
                    String sLock = srcDev.currentValue("lock")?.toString()
                    Boolean doSw = (cfg.syncSwitch != false)
                    Boolean doOff = (cfg.forwardOff != false)
                    Boolean doLvl = (cfg.syncLevel != false)
                    Boolean doCt = (cfg.syncColorTemperature == true)
                    Boolean doCol = (cfg.syncColor == true)
                    Boolean doLck = (cfg.syncLock == true)
                    eachMeteredDevice(followers, cfg) { d ->
                        if (doLck && sLock in ["locked", "unlocked"]) {
                            if (d.currentValue("lock")?.toString() != sLock) {
                                safeDeviceCall(d, sLock == "locked" ? "lock" : "unlock") { if (sLock == "locked") d.lock() else d.unlock() }
                            }
                        }
                        if (sSw == "off") {
                            if (doSw && doOff && d.currentValue("switch")?.toString() != "off" && d.hasCommand("off")) {
                                safeDeviceCall(d, "off") { d.off() }
                            }
                        } else {
                            boolean appliedLight = false
                            if (doCol && sHue != null && sSat != null && cModeSrc == "RGB" && d.hasCommand("setColor")) {
                                int curDH = clampInt(d.currentValue("hue"), -10, 110, -10)
                                int curDS = clampInt(d.currentValue("saturation"), -10, 110, -10)
                                int useL = sLvl != null ? sLvl : clampInt(d.currentValue("level"), 1, 100, 100)
                                if (Math.abs(curDH - sHue) > 1 || Math.abs(curDS - sSat) > 2 || d.currentValue("switch")?.toString() != "on") {
                                    safeDeviceCall(d, "setColor") { d.setColor([hue: sHue, saturation: sSat, level: useL]) }
                                }
                                appliedLight = true
                            } else if (doCt && sCt != null && cModeSrc != "RGB" && d.hasCommand("setColorTemperature")) {
                                int curDCt = clampInt(d.currentValue("colorTemperature"), 0, 20000, 0)
                                if (Math.abs(curDCt - sCt) > 25 || (doLvl && sLvl != null && clampInt(d.currentValue("level"), -1, 101, -1) != sLvl) || d.currentValue("switch")?.toString() != "on") {
                                    safeDeviceCall(d, "setColorTemperature") { if (doLvl && sLvl != null) d.setColorTemperature(sCt, sLvl) else d.setColorTemperature(sCt) }
                                }
                                appliedLight = true
                            } else if (doLvl && sLvl != null && sSw == "on" && d.hasCommand("setLevel")) {
                                if (clampInt(d.currentValue("level"), -1, 101, -1) != sLvl || d.currentValue("switch")?.toString() != "on") {
                                    safeDeviceCall(d, "setLevel") { d.setLevel(sLvl) }
                                }
                                appliedLight = true
                            }
                            if (!appliedLight && doSw && sSw == "on" && d.currentValue("switch")?.toString() != "on" && d.hasCommand("on")) {
                                safeDeviceCall(d, "on") { d.on() }
                            }
                        }
                    }
                }
                break

            case "syncThermostatSensors":
                List<Long> sIds = (cfg.sensorDeviceIds instanceof Collection) ? ((Collection) cfg.sensorDeviceIds).findAll { it?.toString()?.isLong() }.collect { it.toString().toLong() } : []
                List sDevs = sIds.collect { resolveDevice(it) }.findAll { it != null }
                List<Double> temps = sDevs.collect { parseDoubleSafe(it.currentValue("temperature")) }.findAll { it != null }
                double offset = parseDoubleSafe(cfg.sensorOffset) ?: 0.0d
                Double avgSensor = temps.isEmpty() ? null : ((temps.sum() as double) / temps.size()) + offset
                def wrapDev = (cfg.wrapperDeviceId != null && cfg.wrapperDeviceId.toString().trim().isLong()) ? resolveDevice(cfg.wrapperDeviceId.toString().trim().toLong()) : null
                Double wrapHeat = (wrapDev != null) ? parseDoubleSafe(wrapDev.currentValue("heatingSetpoint")) : null
                Double wrapCool = (wrapDev != null) ? parseDoubleSafe(wrapDev.currentValue("coolingSetpoint")) : null
                String wrapMode = (wrapDev != null && wrapDev.currentValue("thermostatMode") != null) ? wrapDev.currentValue("thermostatMode").toString().trim() : ""
                String wrapFan = (wrapDev != null && wrapDev.currentValue("thermostatFanMode") != null) ? wrapDev.currentValue("thermostatFanMode").toString().trim() : ""
                Double targetHeat = (wrapHeat != null) ? wrapHeat : ((cfg.targetHeatingSetpoint != null && cfg.targetHeatingSetpoint.toString().trim() != "") ? resolveNumericWithVar(doc, cfg.targetHeatingSetpoint, cfg.heatingSetpointVar, null) : null)
                Double targetCool = (wrapCool != null) ? wrapCool : ((cfg.targetCoolingSetpoint != null && cfg.targetCoolingSetpoint.toString().trim() != "") ? resolveNumericWithVar(doc, cfg.targetCoolingSetpoint, cfg.coolingSetpointVar, null) : null)
                String effMode = wrapMode ?: (cfg.thermostatMode ? cfg.thermostatMode.toString() : "")
                String effFan = wrapFan ?: (cfg.fanMode ? cfg.fanMode.toString() : "")
                summary = "Sync Thermostat (${devNames}) from ${sDevs.size()} sensor(s)${avgSensor != null ? ' (avg ' + Math.round(avgSensor * 10.0d) / 10.0d + ')' : ''}"
                if (!dryRun) {
                    if (wrapDev != null && avgSensor != null && wrapDev.hasCommand("setTemperature")) {
                        double roundedAvg = Math.round(avgSensor * 10.0d) / 10.0d
                        Double curWrapT = parseDoubleSafe(wrapDev.currentValue("temperature"))
                        if (curWrapT == null || Math.abs(curWrapT - roundedAvg) >= 0.1d) {
                            safeDeviceCall(wrapDev, "setTemperature") { wrapDev.setTemperature(roundedAvg) }
                        }
                    }
                    if (!devs.isEmpty()) {
                        eachMeteredDevice(devs, cfg) { d ->
                            if (effMode && d.currentValue("thermostatMode")?.toString() != effMode) safeDeviceCall(d, "setThermostatMode") { d.setThermostatMode(effMode) }
                            if (effFan && d.currentValue("thermostatFanMode")?.toString() != effFan) safeDeviceCall(d, "setThermostatFanMode") { d.setThermostatFanMode(effFan) }
                            Double tTemp = parseDoubleSafe(d.currentValue("temperature"))
                            double calDelta = (avgSensor != null && tTemp != null) ? (tTemp - avgSensor) : 0.0d
                            calDelta = Math.max(Math.min(calDelta, 10.0d), -10.0d)
                            if (targetHeat != null && d.hasCommand("setHeatingSetpoint")) {
                                double adjH = Math.round((targetHeat + calDelta) * 2.0d) / 2.0d
                                Double curH = parseDoubleSafe(d.currentValue("heatingSetpoint"))
                                if (curH == null || Math.abs(curH - adjH) >= 0.4d) {
                                    safeDeviceCall(d, "setHeatingSetpoint") { d.setHeatingSetpoint(adjH) }
                                }
                            }
                            if (targetCool != null && d.hasCommand("setCoolingSetpoint")) {
                                double adjC = Math.round((targetCool + calDelta) * 2.0d) / 2.0d
                                Double curC = parseDoubleSafe(d.currentValue("coolingSetpoint"))
                                if (curC == null || Math.abs(curC - adjC) >= 0.4d) {
                                    safeDeviceCall(d, "setCoolingSetpoint") { d.setCoolingSetpoint(adjC) }
                                }
                            }
                        }
                    }
                }
                break

            case "pingHost":
                String host = interpolateMessage(doc, (cfg.host ?: "").toString().trim())
                int cnt = clampInt(cfg.count, 1, 5, 3)
                String resVar = (cfg.resultVar ?: "").toString().trim()
                String resScope = ((cfg.resultScope ?: "local").toString().toLowerCase() == "global") ? "global" : "local"
                String resField = ((cfg.resultField ?: "packetLoss").toString() == "rttAvg") ? "rttAvg" : "packetLoss"
                summary = "ICMP Ping ${host} (${cnt}x)${resVar ? ' -> ' + resVar : ''}"
                if (!dryRun && host) {
                    if (SAFE_PING_HOST_PATTERN.matcher(host).matches()) {
                        def pData = NetworkUtils.ping(host, cnt)
                        Double metricVal = (resField == "rttAvg")
                            ? parseDoubleSafe(pData?.rttAvg)
                            : parseDoubleSafe(pData?.packetLoss != null ? pData.packetLoss : (pData?.packetsLost != null && cnt > 0 ? ((pData.packetsLost as double) * 100.0d / cnt) : 100.0d))
                        if (metricVal == null) metricVal = (resField == "rttAvg") ? -1.0d : 100.0d
                        summary = "ICMP Ping ${host}: loss=${pData?.packetLoss ?: 0}%, avg=${pData?.rttAvg ?: 0}ms"
                        if (resVar) {
                            executeSetVariableAction(doc, [scope: resScope, varName: resVar, operation: "set", value: metricVal.toString()], false)
                        }
                    } else {
                        warnLog("Skipping pingHost action: invalid host/IP '${host}'")
                        summary = "ICMP Ping skipped (invalid host/IP)"
                    }
                }
                break

            case "appendToFile":
                String fName = (cfg.fileName ?: "").toString().trim()
                String fText = interpolateMessage(doc, (cfg.message ?: cfg.text ?: "").toString())
                Boolean addNl = (cfg.addNewline != false)
                summary = "Append to '${fName}': '${fText}'"
                if (!dryRun && fName && fText) {
                    parent?.appendTextToHubFile(fName, fText, addNl)
                }
                break

            case "logMessage":
                String lLevel = (cfg.level ?: "info").toString().toLowerCase()
                String lMsg = sanitizeLogMessage(interpolateMessage(doc, (cfg.message ?: "").toString()))
                summary = "Log (${lLevel}): '${lMsg}'"
                if (!dryRun && lMsg) {
                    String fPfx = "[Hub Flow Builder Flow #${app.id}] (${getCleanFlowName()})"
                    if (lLevel == "error") log.error "${fPfx} ${lMsg}"
                    else if (lLevel == "warn") log.warn "${fPfx} ${lMsg}"
                    else if (lLevel == "debug") { if (parent?.isDebugEnabled() == true) log.debug "${fPfx} ${lMsg}" }
                    else log.info "${fPfx} ${lMsg}"
                }
                break

            case "pushButton":
                String btnAct = (cfg.action ?: "push").toString()
                int btnNum = clampInt(cfg.buttonNumber, 1, 99, 1)
                summary = "Button ${btnAct} #${btnNum}: ${devNames}"
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, btnAct) {
                            if (btnAct == "hold") d.hold(btnNum)
                            else if (btnAct == "release") d.release(btnNum)
                            else if (btnAct == "doubleTap") d.doubleTap(btnNum)
                            else d.push(btnNum)
                        }
                    }
                }
                break

            case "sendNotification":
                String rawNMsg = (cfg.message ?: "").toString()
                if (cfg.randomPick == true && rawNMsg.contains(";")) {
                    List<String> nChoices = rawNMsg.split(";").collect { it.trim() }.findAll { !it.isEmpty() }
                    if (!nChoices.isEmpty()) rawNMsg = nChoices[new Random().nextInt(nChoices.size())]
                }
                String msg = interpolateMessage(doc, rawNMsg)
                summary = "Notify ${devNames}: '${msg}'"
                if (!dryRun && msg) {
                    devs.each { d -> safeDeviceCall(d, "deviceNotification") { d.deviceNotification(msg) } }
                }
                break

            case "speak":
                String rawSMsg = (cfg.message ?: "").toString()
                if (cfg.randomPick == true && rawSMsg.contains(";")) {
                    List<String> sChoices = rawSMsg.split(";").collect { it.trim() }.findAll { !it.isEmpty() }
                    if (!sChoices.isEmpty()) rawSMsg = sChoices[new Random().nextInt(sChoices.size())]
                }
                String msg = interpolateMessage(doc, rawSMsg)
                Integer vol = ((cfg.volumeVar != null && cfg.volumeVar.toString().trim() != "") || (cfg.volume != null && cfg.volume.toString().trim() != ""))
                    ? resolveIntWithVar(doc, cfg.volume, cfg.volumeVar, 0, 100, 50)
                    : null
                String voice = (cfg.voice ?: "").toString().trim()
                summary = "Speak on ${devNames}${vol != null ? ' (vol ' + vol + ')' : ''}: '${msg}'"
                if (!dryRun && msg) {
                    devs.each { d ->
                        safeDeviceCall(d, "speak") {
                            int maxArgs = getCommandMaxArgs(d, "speak")
                            if (voice && maxArgs >= 3) {
                                d.speak(msg, vol ?: 50, voice)
                            } else if (vol != null && maxArgs >= 2) {
                                d.speak(msg, vol)
                            } else {
                                if (vol != null && d.hasCommand("setVolume")) {
                                    d.setVolume(vol)
                                }
                                d.speak(msg)
                            }
                        }
                    }
                }
                break

            case "setVolume":
                int vol = resolveIntWithVar(doc, cfg.volume, cfg.volumeVar, 0, 100, 50)
                String muteOp = (cfg.mute ?: "").toString().toLowerCase()
                summary = (muteOp == "mute") ? "Mute: ${devNames}" : ((muteOp == "unmute") ? "Unmute (${vol}%): ${devNames}" : "Set Volume: ${devNames} -> ${vol}")
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, muteOp ?: "setVolume") {
                            if (muteOp == "mute" && d.hasCommand("mute")) {
                                d.mute()
                            } else if (muteOp == "unmute") {
                                if (d.hasCommand("unmute")) d.unmute()
                                if (d.hasCommand("setVolume")) d.setVolume(vol)
                            } else {
                                d.setVolume(vol)
                            }
                        }
                    }
                }
                break

            case "captureDevices":
                String slot = (cfg.slot ?: "default").toString()
                summary = "Capture State (${slot}): ${devNames}"
                if (!dryRun) captureDeviceStates(devs, slot)
                break

            case "restoreDevices":
                String slot = (cfg.slot ?: "default").toString()
                summary = "Restore State (${slot}): ${devNames}"
                if (!dryRun) restoreDeviceStates(devs, slot, cfg)
                break

            case "cancelPendingWaits":
                Long targetFlowId = (cfg.targetFlowId != null && cfg.targetFlowId.toString().isLong()) ? cfg.targetFlowId.toString().toLong() : null
                summary = targetFlowId ? "Cancel Pending Waits on Flow #${targetFlowId}" : "Cancel Pending Waits (self)"
                if (!dryRun) {
                    if (targetFlowId == null || targetFlowId == (app.id as Long)) {
                        state.pendingWaits = []
                        state.activeRepeats = [:]
                        rescheduleNextWakeup()
                    } else {
                        parent?.cancelWaitsOnChildFlow(targetFlowId)
                    }
                }
                break

            case "repeatAction":
                int intervalSec = Math.max(resolveDurationSeconds(cfg, doc), 1)
                summary = "Repeat every ${formatDurationSeconds(intervalSec)}"
                if (!dryRun) {
                    startRepeatNode(doc, node, intervalSec)
                }
                break

            case "setLightEffect":
                int effectId = clampInt(cfg.effectId, 1, 999, 1)
                summary = "Light Effect #${effectId}: ${devNames}"
                if (!dryRun) {
                    devs.each { d -> safeDeviceCall(d, "setEffect") { d.setEffect(effectId) } }
                }
                break

            case "controlPlayer":
                String pCmd = (cfg.command ?: "play").toString()
                Integer pVol = (cfg.volume != null && cfg.volume.toString().trim() != "") ? clampInt(cfg.volume, 0, 100, 50) : null
                String trackUri = (cfg.trackUri ?: "").toString().trim()
                summary = "Media (${pCmd}${trackUri ? ': ' + trackUri : ''}): ${devNames}"
                if (!dryRun) {
                    devs.each { d ->
                        safeDeviceCall(d, pCmd) {
                            if (pVol != null && pCmd != "setVolume" && d.hasCommand("setVolume")) d.setVolume(pVol)
                            switch (pCmd) {
                                case "play": d.play(); break
                                case "pause": d.pause(); break
                                case "stop": d.stop(); break
                                case "nextTrack": d.nextTrack(); break
                                case "previousTrack": d.previousTrack(); break
                                case "mute": d.mute(); break
                                case "unmute": d.unmute(); break
                                case "volumeUp": if (d.hasCommand("volumeUp")) d.volumeUp() else if (d.hasCommand("setVolume")) d.setVolume(Math.min(clampInt(d.currentValue("volume"), 0, 100, 50) + 10, 100)); break
                                case "volumeDown": if (d.hasCommand("volumeDown")) d.volumeDown() else if (d.hasCommand("setVolume")) d.setVolume(Math.max(clampInt(d.currentValue("volume"), 0, 100, 50) - 10, 0)); break
                                case "togglePlayPause":
                                    if (d.currentValue("status")?.toString()?.toLowerCase()?.contains("play")) d.pause() else d.play()
                                    break
                                case "toggleMuteUnmute":
                                    if (d.currentValue("mute")?.toString()?.toLowerCase() == "muted") d.unmute() else d.mute()
                                    break
                                case "setVolume":
                                    d.setVolume(pVol != null ? pVol : 50)
                                    break
                                case "playTrack":
                                    if (trackUri) {
                                        if (d.hasCommand("playTrack")) d.playTrack(trackUri)
                                        else if (d.hasCommand("playText")) d.playText(trackUri)
                                    }
                                    break
                            }
                        }
                    }
                }
                break

            case "setMode":
                Long mId = (cfg.modeId != null && cfg.modeId.toString().isLong()) ? cfg.modeId.toString().toLong() : null
                String mName = (cfg.modeName ?: "").toString().trim()
                boolean unlessAway = (cfg.unlessAway == true)
                boolean exitAway = (cfg.exitAway == true)
                String curLocMode = simLocationMode()
                if (exitAway) {
                    summary = "Exit Away Mode"
                    if (!dryRun && curLocMode.equalsIgnoreCase("Away")) {
                        def fallbackMode = (location?.modes ?: []).find { !it.name.toString().equalsIgnoreCase("Away") }
                        if (fallbackMode != null) setLocationMode(fallbackMode.name.toString())
                    }
                } else {
                    summary = "Set Mode -> ${mName ?: mId}${unlessAway ? ' (unless Away)' : ''}"
                    if (!dryRun && !(unlessAway && curLocMode.equalsIgnoreCase("Away"))) {
                        if (mId != null) setLocationModeById(mId)
                        else if (mName) setLocationMode(mName)
                    }
                }
                break

            case "setHsm":
                String hsmOp = (cfg.operation ?: "disarm").toString()
                summary = "Set HSM -> ${hsmOp}"
                if (!dryRun) {
                    sendLocationEvent(name: "hsmSetArm", value: hsmOp)
                }
                break

            case "setVariable":
                summary = executeSetVariableAction(doc, cfg, dryRun)
                break

            case "runFlow":
                String targetType = ((cfg.targetType ?: "flow").toString() == "ruleMachine") ? "ruleMachine" : "flow"
                String rOp = (cfg.operation ?: "run").toString()
                Long targetId = (cfg.targetFlowId != null && cfg.targetFlowId.toString().isLong()) ? cfg.targetFlowId.toString().toLong() : null
                if (targetType == "ruleMachine") {
                    String rmVer = (cfg.rmVersion ?: "5.0").toString()
                    String rmAct = (rOp == "pause") ? "pauseRule" : ((rOp == "resume") ? "resumeRule" : ((rOp == "stop" || rOp == "cancelWaits") ? "stopRuleAct" : "runRuleAct"))
                    summary = "Rule Machine (${rmVer}) ${rOp} #${targetId}"
                    if (!dryRun && targetId != null) {
                        RMUtils.sendAction([targetId], rmAct, getCleanFlowName(), rmVer)
                    }
                } else {
                    String actorTag = "Flow #${app.id} '${getCleanFlowName()}'"
                    Boolean bypass = (cfg.bypassConditions == true)
                    if (rOp == "pause" || rOp == "resume") {
                        summary = "${rOp.capitalize()} Flow #${targetId}"
                        if (!dryRun && targetId != null) {
                            parent?.mcpSetFlowPaused(targetId, (rOp == "pause"), actorTag)
                        }
                    } else if (rOp == "stop" || rOp == "cancelWaits") {
                        summary = "Cancel Waits on Flow #${targetId}"
                        if (!dryRun && targetId != null) {
                            parent?.cancelWaitsOnChildFlow(targetId)
                        }
                    } else {
                        summary = "Run Flow #${targetId} (bypassConditions=${bypass})"
                        if (!dryRun && targetId != null && targetId != (app.id as Long)) {
                            parent?.mcpRunFlowActions(targetId, bypass, actorTag)
                        }
                    }
                }
                break
        }
    } catch (Exception e) {
        hadTopError = true
        String rawErr = (e.message ?: "Action error").toString()
        String safeErr = sanitizeLogMessage((aType == "httpRequest") ? URL_QUERY_REDACT_PATTERN.matcher(rawErr).replaceAll("?[REDACTED]") : rawErr)
        errorLog("Action '${aType}' error: ${safeErr}")
        if (!dryRun) {
            recordTrace("error", "Action '${aType}' error: ${safeErr}")
        }
    }

    if (!hadTopError) {
        int autoOffSec = (modeOverrideAutoOffSec != null) ? modeOverrideAutoOffSec : Math.max(((cfg.autoOffSeconds ?: 0) as int), 0)
        if (autoOffSec > 0 && !autoOffEligibleIds.isEmpty()) {
            summary = "${summary} (auto-off ${formatDurationSeconds(autoOffSec)})"
            if (!dryRun) {
                long nowMs = now()
                enqueuePendingWait([
                    waitId     : "ao_${nowMs}_${Math.abs(new Random().nextInt(9999))}",
                    runId      : "ao_${nowMs}",
                    nodeId     : (node.id ?: "").toString(),
                    deviceIds  : new ArrayList<Long>(new LinkedHashSet<Long>(autoOffEligibleIds)),
                    type       : "actionAutoOff",
                    createdAt  : nowMs,
                    resumeEpoch: nowMs + (autoOffSec * 1000L),
                    description: "Auto-Off in ${formatDurationSeconds(autoOffSec)} (${devNames})"
                ])
                rescheduleNextWakeup()
            }
        }
    }

    if (!dryRun && !hadTopError) {
        logFlow(doc, "actions", "Action: ${summary}")
        recordTrace("action", summary)
    }
    return summary
}

void startRepeatNode(Map doc, Map node, int intervalSec) {
    String nId = node.id.toString()
    Map cfg = (node.config instanceof Map) ? (Map) node.config : [:]
    Map stopWhen = (cfg.stopWhen instanceof Map) ? (Map) cfg.stopWhen : [:]
    if (isConditionGroupNonEmpty(stopWhen) && evaluateConditionGroupMap(stopWhen).passed == true) {
        logFlow(doc, "actions", "Repeat '${node.label ?: nId}' skipped — stopWhen already TRUE")
        return
    }
    if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
        ((List) cfg.actions).eachWithIndex { def actObj, int aIdx ->
            if (actObj instanceof Map && actObj.type) {
                executeActionNode(doc, [id: "${nId}_inner_${aIdx}", kind: "action", type: actObj.type, config: actObj.config ?: [:]], false)
            }
        }
    } else {
        Map innerAction = (cfg.action instanceof Map) ? (Map) cfg.action : null
        if (innerAction != null) {
            executeActionNode(doc, [id: "${nId}_inner", kind: "action", type: innerAction.type, config: innerAction.config ?: [:]], false)
        }
    }
    int maxIter = ((cfg.maxIterations ?: 0) as int)
    if (maxIter == 1) return
    int jitterSec = Math.max(((cfg.randomJitterSeconds ?: 0) as int), 0)
    int firstTickSec = (jitterSec > 0)
        ? Math.max(1, intervalSec + new Random().nextInt((jitterSec * 2) + 1) - jitterSec)
        : intervalSec
    Map repeats = (state.activeRepeats instanceof Map) ? new LinkedHashMap((Map) state.activeRepeats) : [:]
    repeats[nId] = [
        nodeId       : nId,
        iterations   : 1,
        nextTickEpoch: now() + (firstTickSec * 1000L)
    ]
    state.activeRepeats = repeats
}

void captureDeviceStates(List devs, String slot) {
    Map allSlots = (state.capturedStates instanceof Map) ? new LinkedHashMap((Map) state.capturedStates) : [:]
    Map slotMap = [:]
    devs.each { d ->
        if (d?.id == null) return
        slotMap[d.id.toString()] = [
            switch          : d.currentValue("switch")?.toString(),
            level           : parseDoubleSafe(d.currentValue("level")),
            colorMode       : d.currentValue("colorMode")?.toString(),
            hue             : parseDoubleSafe(d.currentValue("hue")),
            saturation      : parseDoubleSafe(d.currentValue("saturation")),
            colorTemperature: parseDoubleSafe(d.currentValue("colorTemperature"))
        ]
    }
    allSlots[slot] = slotMap
    state.capturedStates = allSlots
}

void restoreDeviceStates(List devs, String slot, Map cfg = null) {
    Map allSlots = (state.capturedStates instanceof Map) ? (Map) state.capturedStates : [:]
    Map slotMap = (allSlots[slot] instanceof Map) ? (Map) allSlots[slot] : [:]
    int meterMs = clampInt(cfg?.meteringMs, 0, 2000, 0)
    boolean sendTwice = (cfg?.sendTwice == true)
    List<Map> pendingOffRestores = []
    int restoredIdx = 0
    devs.each { d ->
        if (d?.id == null) return
        Map snap = (slotMap[d.id.toString()] instanceof Map) ? (Map) slotMap[d.id.toString()] : null
        if (snap == null) return
        if (restoredIdx > 0 && meterMs > 0) {
            try { pauseExecution(meterMs) } catch (Exception ignored) {}
        }
        restoredIdx++
        if (snap.switch == "off") {
            String preOffCm = d.currentValue("colorMode")?.toString()
            safeDeviceCall(d, "restore") {
                if (d.currentValue("switch", true)?.toString() != "off") {
                    d.off()
                }
            }
            pendingOffRestores << [dev: d, snap: snap, preOffCm: preOffCm]
        } else {
            safeDeviceCall(d, "restore") {
                Closure applyOnState = {
                    if (snap.colorMode == "RGB" && snap.hue != null && snap.saturation != null) {
                        d.setColor([hue: (snap.hue as Double).intValue(), saturation: (snap.saturation as Double).intValue(), level: (snap.level != null ? (snap.level as Double).intValue() : 100)])
                    } else if (snap.colorMode == "CT" && snap.colorTemperature != null) {
                        if (snap.level != null) d.setColorTemperature((snap.colorTemperature as Double).intValue(), (snap.level as Double).intValue())
                        else d.setColorTemperature((snap.colorTemperature as Double).intValue())
                    } else if (snap.level != null && d.hasCommand("setLevel")) {
                        d.setLevel((snap.level as Double).intValue())
                    } else {
                        d.on()
                    }
                }
                applyOnState()
                if (sendTwice) {
                    try { pauseExecution(150) } catch (Exception ignored) {}
                    applyOnState()
                }
            }
        }
    }

    if (!pendingOffRestores.isEmpty()) {
        boolean anyNeedsPostOffAction = sendTwice || pendingOffRestores.any { Map item ->
            def d = item.dev
            Map snap = (Map) item.snap
            String preCm = (String) item.preOffCm
            (snap.colorMode == "CT" && snap.colorTemperature != null && preCm && preCm != "CT" && d.hasCommand("setColorTemperature")) ||
            (snap.colorMode == "RGB" && snap.hue != null && snap.saturation != null && preCm && preCm != "RGB" && d.hasCommand("setHue") && d.hasCommand("setSaturation"))
        }
        if (anyNeedsPostOffAction) {
            try { pauseExecution(650) } catch (Exception ignored) {}
            int postIdx = 0
            pendingOffRestores.each { Map item ->
                def d = item.dev
                Map snap = (Map) item.snap
                String preCm = (String) item.preOffCm
                if (postIdx > 0 && meterMs > 0) {
                    try { pauseExecution(meterMs) } catch (Exception ignored) {}
                }
                postIdx++
                safeDeviceCall(d, "restore") {
                    if (sendTwice && d.currentValue("switch", true)?.toString() != "off") {
                        d.off()
                        try { pauseExecution(250) } catch (Exception ignored) {}
                    }
                    boolean preStagedWhileOff = false
                    if (snap.colorMode == "CT" && snap.colorTemperature != null && preCm && preCm != "CT" && d.hasCommand("setColorTemperature")) {
                        d.setColorTemperature((snap.colorTemperature as Double).intValue())
                        preStagedWhileOff = true
                    } else if (snap.colorMode == "RGB" && snap.hue != null && snap.saturation != null && preCm && preCm != "RGB" && d.hasCommand("setHue") && d.hasCommand("setSaturation")) {
                        d.setHue((snap.hue as Double).intValue())
                        if (meterMs > 0) {
                            try { pauseExecution(Math.min(meterMs, 100)) } catch (Exception ignored) {}
                        }
                        d.setSaturation((snap.saturation as Double).intValue())
                        preStagedWhileOff = true
                    }
                    if (preStagedWhileOff) {
                        try { pauseExecution(250) } catch (Exception ignored) {}
                        if (d.currentValue("switch", true)?.toString() != "off") {
                            d.off()
                        }
                    }
                }
            }
        }
    }
}

void cancelPendingWaitsExternal() {
    state.pendingWaits = []
    state.activeRepeats = [:]
    Map doc = getFlowDocument()
    recordTrace("wait", "Canceled pending waits/repeats via external request")
    refreshAppLabelBadge(doc)
    rescheduleNextWakeup()
}

int getCommandMaxArgs(def dev, String cmdName) {
    try {
        List cmds = dev?.supportedCommands?.findAll { it?.name == cmdName } ?: []
        int maxP = 0
        cmds.each { c ->
            int sz = (c?.parameters instanceof Collection) ? ((Collection) c.parameters).size() : ((c?.arguments instanceof Collection) ? ((Collection) c.arguments).size() : 0)
            if (sz > maxP) maxP = sz
        }
        return maxP
    } catch (Exception ignored) {
        return 1
    }
}

void handleAsyncHttpActionResponse(def resp, def data) {
    String m = (data instanceof Map && data.method) ? data.method.toString() : "HTTP"
    String u = (data instanceof Map && data.safeUrl) ? data.safeUrl.toString() : "endpoint"
    try {
        int st = (resp?.status ?: 0) as int
        if (resp?.hasError() || st >= 400 || st <= 0) {
            String errDetail = sanitizeLogMessage(resp?.getErrorMessage() ?: "HTTP ${st}")
            warnLog("Async ${m} ${u} returned HTTP ${st}: ${errDetail}")
        }
    } catch (Exception e) {
        warnLog("Async ${m} ${u} callback error: ${e.message}")
    }
}

Boolean safeDeviceCall(def dev, String opName, Closure action) {
    try {
        action.call()
        return true
    } catch (Exception e) {
        String dName = (dev?.displayName ?: dev?.label ?: dev?.name ?: "unknown").toString()
        String dIdSuffix = (dev?.id != null) ? " (#${dev.id})" : ""
        warnLog("Device '${dName}'${dIdSuffix} command '${opName}' failed: ${e.message}")
        recordTrace("error", "Device '${dName}'${dIdSuffix} ${opName} failed: ${sanitizeLogMessage(e.message)}")
        return false
    }
}

// ============================================================================
// LOCAL VARIABLES & HUBITAT HUB VARIABLES SUBSYSTEM
// ============================================================================

String normalizeVarType(def rawType) {
    String t = (rawType ?: "string").toString().trim().toLowerCase()
    if (t in ["boolean", "bool"]) return "boolean"
    if (t in ["number", "integer", "int", "long", "bigdecimal", "decimal", "double", "float"]) return "number"
    if (t == "datetime") return "datetime"
    return "string"
}

Object coerceVarValue(Object rawVal, String rawType) {
    String t = (rawType ?: "string").toString().trim().toLowerCase()
    if (t in ["boolean", "bool"]) {
        if (rawVal instanceof Boolean) return rawVal
        String s = (rawVal != null ? rawVal.toString().trim().toLowerCase() : "")
        return (s in ["true", "1", "on", "yes", "active", "open", "present", "locked", "wet", "detected"])
    }
    if (t in ["integer", "int", "long"]) {
        Double d = parseDoubleSafe(rawVal)
        return (d != null) ? Math.round(d) : 0L
    }
    if (t == "bigdecimal" || t == "decimal") {
        Double d = parseDoubleSafe(rawVal)
        return (d != null) ? BigDecimal.valueOf(d) : BigDecimal.ZERO
    }
    if (t in ["number", "double", "float"]) {
        Double d = parseDoubleSafe(rawVal)
        if (d == null) return 0L
        return (d == Math.floor(d) && !Double.isInfinite(d)) ? d.longValue() : BigDecimal.valueOf(d)
    }
    return (rawVal != null) ? rawVal.toString() : ""
}

List<Map> getLocalVarDefs(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    List raw = (d?.localVariables instanceof List) ? (List) d.localVariables : []
    List<Map> defs = []
    Set<String> seen = new HashSet<String>()
    raw.each { def item ->
        if (!(item instanceof Map)) return
        Map m = (Map) item
        String nm = (m.name ?: "").toString().trim()
        if (!nm || seen.contains(nm.toLowerCase())) return
        seen.add(nm.toLowerCase())
        String tp = normalizeVarType(m.type)
        Object initV = coerceVarValue(m.initialValue, tp)
        defs << [name: nm, type: tp, initialValue: initV]
    }
    defs.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    return defs
}

void syncLocalVarState(Map doc = null) {
    Map d = doc ?: getFlowDocument()
    List<Map> defs = getLocalVarDefs(d)
    Map cur = (state.localVars instanceof Map) ? new LinkedHashMap((Map) state.localVars) : [:]
    Map<String, Object> nextMap = new LinkedHashMap<String, Object>()
    defs.each { Map v ->
        String nm = v.name as String
        String tp = v.type as String
        if (cur.containsKey(nm) && cur[nm] != null) {
            nextMap[nm] = coerceVarValue(cur[nm], tp)
        } else {
            nextMap[nm] = coerceVarValue(v.initialValue, tp)
        }
    }
    state.localVars = nextMap
}

Map<String, Object> getLocalVariablesLiveMap(Map doc = null) {
    Map d = doc ?: ((simSandboxCtx?.doc instanceof Map) ? (Map) simSandboxCtx.doc : getFlowDocument())
    List<Map> defs = getLocalVarDefs(d)
    Map cur = (state.localVars instanceof Map) ? (Map) state.localVars : [:]
    Map simCur = (simSandboxCtx != null && simSandboxCtx.localVars instanceof Map) ? (Map) simSandboxCtx.localVars : null
    Map<String, Object> out = new LinkedHashMap<String, Object>()
    defs.each { Map v ->
        String nm = v.name as String
        String tp = v.type as String
        Object val = (simCur != null && simCur.containsKey(nm))
            ? coerceVarValue(simCur[nm], tp)
            : (cur.containsKey(nm) ? coerceVarValue(cur[nm], tp) : v.initialValue)
        out[nm] = val
    }
    return out
}

synchronized Map setLocalVariableFromParent(String varName, def newValue, String actor = "UI") {
    String cleanNm = (varName ?: "").toString().trim()
    Map doc = getFlowDocument()
    List<Map> defs = getLocalVarDefs(doc)
    Map vDef = defs.find { (it.name as String).equalsIgnoreCase(cleanNm) }
    if (vDef == null) {
        return [success: false, error: "Local variable '${cleanNm}' is not defined on Flow #${app.id}."]
    }
    String canonicalName = vDef.name as String
    String tp = vDef.type as String
    Object coerced = coerceVarValue(newValue, tp)
    Map cur = (state.localVars instanceof Map) ? new LinkedHashMap((Map) state.localVars) : [:]
    cur[canonicalName] = coerced
    state.localVars = cur

    String src = (actor ?: "UI").toString()
    recordTrace("variable", "Local variable '${canonicalName}' set to '${coerced}' (via ${src})")
    logFlow(doc, "actions", "Local variable '${canonicalName}' set to '${coerced}' (via ${src})")

    if (!isFlowInactive()) {
        syncRequiredExpressionState(doc, "localVar:${canonicalName}")
        processPendingWaits(doc, now(), null)
        processActiveRepeats(doc, now())
        refreshAppLabelBadge(doc)
        rescheduleNextWakeup()
    }
    return [success: true, scope: "local", name: canonicalName, type: tp, value: coerced, localVariableValues: getLocalVariablesLiveMap(doc)]
}

Map resolveVariableSnapshot(Map doc, String scope, String varName, String overrideEvtName = null, String overrideEvtVal = null) {
    String cleanNm = (varName ?: "").toString().trim()
    String sc = ((scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
    if (!cleanNm) return [exists: false, scope: sc, name: "", type: "string", rawType: "string", value: null]
    if (sc == "local") {
        List<Map> defs = getLocalVarDefs(doc)
        Map vDef = defs.find { (it.name as String).equalsIgnoreCase(cleanNm) }
        if (vDef == null) return [exists: false, scope: "local", name: cleanNm, type: "string", rawType: "string", value: null]
        String cName = vDef.name as String
        String tp = vDef.type as String
        Map cur = (state.localVars instanceof Map) ? (Map) state.localVars : [:]
        Map simLocal = (simSandboxCtx != null && simSandboxCtx.localVars instanceof Map) ? (Map) simSandboxCtx.localVars : null
        def simHit = (simLocal != null) ? simLocal.entrySet().find { it.key?.toString()?.equalsIgnoreCase(cName) } : null
        Object val = (simHit != null)
            ? coerceVarValue(simHit.value, tp)
            : (cur.containsKey(cName) ? coerceVarValue(cur[cName], tp) : vDef.initialValue)
        if (overrideEvtName != null && (overrideEvtName.equalsIgnoreCase("local:${cName}") || overrideEvtName.equalsIgnoreCase(cName)) && overrideEvtVal != null) {
            val = coerceVarValue(overrideEvtVal, tp)
        }
        return [exists: true, scope: "local", name: cName, type: tp, rawType: tp, value: val]
    }
    try {
        def gv = getGlobalVar(cleanNm)
        if (gv == null) {
            Map allGv = getAllGlobalVars() ?: [:]
            def hitEntry = allGv.entrySet().find { it.key?.toString()?.equalsIgnoreCase(cleanNm) }
            if (hitEntry != null) {
                cleanNm = hitEntry.key.toString()
                gv = hitEntry.value
            }
        }
        Map simGlobal = (simSandboxCtx != null && simSandboxCtx.globalVars instanceof Map) ? (Map) simSandboxCtx.globalVars : null
        def simGvHit = (simGlobal != null) ? simGlobal.entrySet().find { it.key?.toString()?.equalsIgnoreCase(cleanNm) } : null
        if (gv == null && simGvHit == null) return [exists: false, scope: "global", name: cleanNm, type: "string", rawType: "string", value: null]
        String rawTp = (gv != null) ? (((gv instanceof Map) ? gv.type : gv?.type)?.toString() ?: "string") : "string"
        String normTp = normalizeVarType(rawTp)
        Object val = (simGvHit != null) ? coerceVarValue(simGvHit.value, rawTp) : ((gv instanceof Map) ? gv.value : gv?.value)
        if (overrideEvtName != null && (overrideEvtName == "variable:${cleanNm}" || overrideEvtName.equalsIgnoreCase("variable:${cleanNm}") || overrideEvtName.equalsIgnoreCase(cleanNm)) && overrideEvtVal != null) {
            val = coerceVarValue(overrideEvtVal, rawTp)
        }
        return [exists: true, scope: "global", name: cleanNm, type: normTp, rawType: rawTp, value: val]
    } catch (Exception ignored) {
        return [exists: false, scope: "global", name: cleanNm, type: "string", rawType: "string", value: null]
    }
}

Object resolveVarRefValue(Map doc, def rawVarRef) {
    if (rawVarRef == null) return null
    String ref = rawVarRef.toString().trim()
    if (!ref) return null
    String sc = "local"
    String nm = ref
    if (ref.startsWith("global:")) {
        sc = "global"
        nm = ref.substring(7).trim()
    } else if (ref.startsWith("local:")) {
        sc = "local"
        nm = ref.substring(6).trim()
    }
    Map snap = resolveVariableSnapshot(doc, sc, nm)
    return snap.exists ? snap.value : null
}

Double resolveNumericWithVar(Map doc, def rawConst, def rawVarRef, Double fallback = null) {
    if (rawVarRef != null && rawVarRef.toString().trim() != "") {
        Object vv = resolveVarRefValue(doc, rawVarRef)
        Double vd = parseDoubleSafe(vv)
        if (vd != null) return vd
    }
    Double cd = parseDoubleSafe(rawConst)
    return (cd != null) ? cd : fallback
}

int resolveIntWithVar(Map doc, def rawConst, def rawVarRef, int minV, int maxV, int fallback) {
    Double d = resolveNumericWithVar(doc, rawConst, rawVarRef, null)
    if (d == null) return fallback
    int v = (int) Math.round(d)
    return Math.min(Math.max(v, minV), maxV)
}

Map evaluateVariableComparison(Map doc, String scope, String varName, String op, String compareSource, Map cfg, String evtName = null, String evtVal = null) {
    Map lhs = resolveVariableSnapshot(doc, scope, varName, evtName, evtVal)
    String scLbl = (scope == "global") ? "GlobalVar" : "LocalVar"
    if (!lhs.exists) {
        return [passed: false, summary: "${scLbl} '${varName}' (missing)"]
    }
    if (op == "changes") {
        boolean isVarEvt = (scope == "global") && evtName != null && (evtName == "variable:${lhs.name}" || evtName.equalsIgnoreCase("variable:${lhs.name}"))
        return [passed: isVarEvt, summary: "${scLbl} '${lhs.name}' changes"]
    }

    Object rhsVal = cfg?.value
    String rhsDesc = "${cfg?.value}"
    String src = (compareSource ?: "constant").toString()
    if (src == "variable") {
        String rSc = ((cfg?.compareScope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
        String rNm = (cfg?.compareVarName ?: "").toString().trim()
        Map rhsSnap = resolveVariableSnapshot(doc, rSc, rNm, evtName, evtVal)
        rhsVal = rhsSnap.value
        rhsDesc = "${rSc == 'global' ? 'GlobalVar' : 'LocalVar'} '${rNm}' (${rhsVal})"
    } else if (src == "device") {
        Long dId = (cfg?.compareDeviceId != null && cfg.compareDeviceId.toString().trim().isLong()) ? cfg.compareDeviceId.toString().trim().toLong() : null
        String attr = (cfg?.compareAttribute ?: "switch").toString()
        def dev = resolveDevice(dId)
        rhsVal = readEffectiveDeviceAttr(dev, attr)
        String dRef = (dev != null) ? formatDeviceLogRef(dev, dId) : "Device (#${dId})"
        rhsDesc = "${dRef}.${attr} (${rhsVal})"
    }

    Object lVal = lhs.value
    String lType = lhs.type as String
    boolean passed = false
    if (op == "contains") {
        String ls = (lVal != null ? lVal.toString() : "").toLowerCase()
        String rs = (rhsVal != null ? rhsVal.toString() : "").toLowerCase()
        passed = rs ? ls.contains(rs) : false
    } else if (lType == "number" || op in ["lt", "lte", "gt", "gte"]) {
        Double ld = parseDoubleSafe(lVal)
        Double rd = parseDoubleSafe(rhsVal)
        passed = (ld != null && rd != null) && compareNumeric(ld, op, rd)
    } else if (lType == "boolean") {
        boolean lb = (coerceVarValue(lVal, "boolean") == true)
        boolean rb = (coerceVarValue(rhsVal, "boolean") == true)
        passed = (op == "neq" || op == "!=") ? (lb != rb) : (lb == rb)
    } else {
        String ls = (lVal != null ? lVal.toString().trim() : "")
        String rs = (rhsVal != null ? rhsVal.toString().trim() : "")
        passed = (op == "neq" || op == "!=") ? !ls.equalsIgnoreCase(rs) : ls.equalsIgnoreCase(rs)
    }
    return [passed: passed, summary: "${scLbl} '${lhs.name}' (${lVal}) ${formatOp(op)} ${rhsDesc}"]
}

Boolean isSameVarInReqExprAndTrigger(Map doc, String varName) {
    if (!varName || !isReqExprEnabled(doc)) return false
    List rConds = (doc.requiredExpression?.conditions instanceof List) ? (List) doc.requiredExpression.conditions : []
    return rConds.any { c ->
        if (!(c instanceof Map) || c.type != "variable") return false
        Map cCfg = (c.config instanceof Map) ? (Map) c.config : (Map) c
        boolean m1 = ((cCfg.scope ?: "local").toString().equalsIgnoreCase("global")) && varName.equalsIgnoreCase((cCfg.varName ?: "").toString())
        boolean m2 = (cCfg.compareSource == "variable") && ((cCfg.compareScope ?: "local").toString().equalsIgnoreCase("global")) && varName.equalsIgnoreCase((cCfg.compareVarName ?: "").toString())
        return m1 || m2
    }
}

void evaluateVariableTriggerOnEvent(Map doc, Map trig, String varName, String evtVal, Boolean reqAllowed, Map specOverride = null) {
    Map spec = specOverride ?: trig
    String ownerNodeId = trig.id.toString()
    String tId = (spec.id ?: ownerNodeId).toString()
    Map cfg = (spec.config instanceof Map) ? (Map) spec.config : [:]
    String targetVar = (cfg.varName ?: "").toString().trim()
    if (!targetVar || !targetVar.equalsIgnoreCase(varName)) return

    String op = (cfg.operator ?: "changes").toString()
    if (op == "changes" || op == "any") {
        if (reqAllowed) {
            if (checkTriggerCardSiblingGate(doc, trig, tId, null, "variable:${targetVar}", evtVal)) {
                fireTriggerNode(doc, trig, "Global Variable '${targetVar}' changed to ${evtVal}", false, [device: targetVar, value: evtVal])
            } else {
                logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
            }
        }
        return
    }

    Map vEval = evaluateVariableComparison(doc, "global", targetVar, op, (cfg.compareSource ?: "constant").toString(), cfg, "variable:${targetVar}", evtVal)
    boolean passesNow = (vEval.passed == true)
    int staysSec = Math.max(((cfg.staysSeconds ?: 0) as int), 0)

    if (staysSec > 0) {
        String timerKey = "${tId}"
        Map trigTimers = (state.triggerStaysTimers instanceof Map) ? new LinkedHashMap((Map) state.triggerStaysTimers) : [:]
        if (passesNow && reqAllowed) {
            if (!trigTimers.containsKey(timerKey)) {
                trigTimers[timerKey] = [nodeId: ownerNodeId, specId: tId, deadlineEpoch: now() + (staysSec * 1000L), device: targetVar, value: evtVal]
                state.triggerStaysTimers = trigTimers
                String startMsg = "Trigger '${trig.label ?: ownerNodeId}' started ${staysSec}s stays countdown (${vEval.summary})"
                logFlow(doc, "triggers", startMsg)
                recordTrace("trigger", startMsg)
            }
        } else if (trigTimers.containsKey(timerKey)) {
            trigTimers.remove(timerKey)
            state.triggerStaysTimers = trigTimers
            String cancelMsg = "Trigger '${trig.label ?: ownerNodeId}' canceled stays countdown (${targetVar}=${evtVal})"
            logFlow(doc, "triggers", cancelMsg)
            recordTrace("trigger", cancelMsg)
        }
        return
    }

    boolean crossingOnly = (cfg.crossingOnly != false) && (op in ["lt", "lte", "gt", "gte"])
    String crossKey = "var:${tId}:${targetVar.toLowerCase()}"
    Map crossMap = (state.crossingState instanceof Map) ? new LinkedHashMap((Map) state.crossingState) : [:]
    Boolean wasPassing = crossMap.containsKey(crossKey) ? (crossMap[crossKey] == true) : false
    crossMap[crossKey] = passesNow
    state.crossingState = crossMap

    if (passesNow) {
        if (crossingOnly && wasPassing) {
            logDebug("Variable trigger '${trig.label ?: tId}' (${vEval.summary}) skipped: already past threshold (crossingOnly)")
        } else if (!reqAllowed) {
            logDebug("Variable trigger '${trig.label ?: tId}' (${vEval.summary}) skipped: Required Expression is FALSE")
        } else if (!checkTriggerCardSiblingGate(doc, trig, tId, null, "variable:${targetVar}", evtVal)) {
            logDebug("Trigger '${trig.label ?: tId}' event matched on '${tId}', waiting for sibling AND trigger condition(s)")
        } else {
            fireTriggerNode(doc, trig, vEval.summary as String, false, [device: targetVar, value: evtVal])
        }
    }
}

String executeSetVariableAction(Map doc, Map cfg, Boolean dryRun = false) {
    String scope = ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
    String varName = (cfg.varName ?: "").toString().trim()
    String op = (cfg.operation ?: "set").toString()
    String scLabel = (scope == "global") ? "Global Variable" : "Local Variable"
    if (!varName) return "Set ${scLabel} (no variable selected)"

    Map snap = resolveVariableSnapshot(doc, scope, varName)
    String targetType = snap.exists ? (snap.rawType as String) : "string"
    String normType = snap.exists ? (snap.type as String) : "string"
    Object curVal = snap.value
    Object nextVal = null

    if (op == "toggle") {
        boolean curB = (coerceVarValue(curVal, "boolean") == true)
        nextVal = !curB
    } else if (op == "add" || op == "subtract") {
        double curD = parseDoubleSafe(curVal) ?: 0d
        double delta = resolveNumericWithVar(doc, cfg.value, cfg.valueVar, 1d)
        double resD = (op == "subtract") ? (curD - delta) : (curD + delta)
        nextVal = coerceVarValue(resD, targetType)
    } else if (op == "fromVariable") {
        String sSc = ((cfg.sourceScope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
        String sNm = (cfg.sourceVarName ?: "").toString().trim()
        Map srcSnap = resolveVariableSnapshot(doc, sSc, sNm)
        nextVal = coerceVarValue(srcSnap.value, targetType)
    } else if (op == "fromDevice") {
        Long dId = (cfg.sourceDeviceId != null && cfg.sourceDeviceId.toString().trim().isLong()) ? cfg.sourceDeviceId.toString().trim().toLong() : null
        String attr = (cfg.sourceAttribute ?: "switch").toString()
        def dev = resolveDevice(dId)
        nextVal = coerceVarValue(readEffectiveDeviceAttr(dev, attr), targetType)
    } else {
        Object rawV = cfg.value
        if (normType == "string" && rawV != null) {
            rawV = interpolateMessage(doc, rawV.toString())
        } else if (normType == "number" && cfg.valueVar != null && cfg.valueVar.toString().trim() != "") {
            rawV = resolveNumericWithVar(doc, cfg.value, cfg.valueVar, 0d)
        }
        nextVal = coerceVarValue(rawV, targetType)
    }

    String summary = "Set ${scLabel} '${snap.name ?: varName}' (${op}) -> ${nextVal}"
    if (!dryRun && snap.exists) {
        if (scope == "local") {
            Map curMap = (state.localVars instanceof Map) ? new LinkedHashMap((Map) state.localVars) : [:]
            curMap[snap.name as String] = nextVal
            state.localVars = curMap
            syncRequiredExpressionState(doc, "localVar:${snap.name}")
            processPendingWaits(doc, now(), null)
            processActiveRepeats(doc, now())
        } else {
            setGlobalVar(snap.name as String, nextVal)
        }
    }
    return summary
}

Set<String> collectReferencedHubVars(Map doc) {
    Set<String> vars = new LinkedHashSet<String>()
    if (doc == null) return vars
    Map allGv = [:]
    try { allGv = getAllGlobalVars() ?: [:] } catch (Exception ignored) {}

    Closure addIfGlobal = { def sc, def nm ->
        if (sc?.toString()?.equalsIgnoreCase("global") && nm != null && nm.toString().trim()) {
            vars.add(nm.toString().trim())
        }
    }
    Closure addFromRef = { def refObj ->
        if (refObj != null && refObj.toString().trim().startsWith("global:")) {
            String v = refObj.toString().trim().substring(7).trim()
            if (v) vars.add(v)
        }
    }
    Closure scanMsgTokens = { def rawTxt ->
        String txt = (rawTxt ?: "").toString()
        if (!txt.contains("%")) return
        def mExplicit = GLOBAL_VAR_TOKEN_PATTERN.matcher(txt)
        while (mExplicit.find()) {
            String nm = mExplicit.group(1)?.trim()
            if (nm) vars.add(nm)
        }
        allGv.keySet().each { def kObj ->
            String k = (kObj ?: "").toString()
            if (k && txt.contains("%${k}%")) vars.add(k)
        }
    }
    Closure inspectCond = { Map c ->
        if (c == null) return
        Map cfg = (c.config instanceof Map) ? (Map) c.config : c
        if (c.type == "variable") {
            addIfGlobal(cfg.scope, cfg.varName)
            if (cfg.compareSource == "variable") addIfGlobal(cfg.compareScope, cfg.compareVarName)
        }
    }
    Closure inspectCfg = { String kind, String type, Map cfg ->
        if (cfg == null) return
        if ((kind == "trigger" && type == "timeOfDay") || (kind == "wait" && type == "waitUntilTime")) {
            if (cfg.timeVariable) vars.add(cfg.timeVariable.toString().trim())
        }
        if ((kind == "trigger" && type == "variable") || (kind == "wait" && type == "waitForEvent" && cfg.eventType?.toString() == "variable")) {
            if (cfg.varName) vars.add(cfg.varName.toString().trim())
            if (cfg.compareSource == "variable") addIfGlobal(cfg.compareScope, cfg.compareVarName)
        }
        if (kind == "action" && type == "setVariable") {
            addIfGlobal(cfg.scope, cfg.varName)
            if (cfg.operation == "fromVariable") addIfGlobal(cfg.sourceScope, cfg.sourceVarName)
            scanMsgTokens(cfg.value)
        }
        if (kind == "action" && type == "pingHost") {
            addIfGlobal(cfg.resultScope, cfg.resultVar)
        }
        ["levelVar", "positionVar", "volumeVar", "ctVar", "deltaVar", "valueVar", "secondsVar", "heatingSetpointVar", "coolingSetpointVar"].each { String rk ->
            addFromRef(cfg[rk])
        }
        scanMsgTokens(cfg.message)
        scanMsgTokens(cfg.text)
    }

    if (doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, inspectCond)
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map)) return
        String kind = (n.kind ?: "").toString()
        String type = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (kind == "trigger") {
            expandTriggerSpecs((Map) n).each { Map sp ->
                inspectCfg("trigger", (sp.type ?: "").toString(), (sp.config instanceof Map) ? (Map) sp.config : [:])
            }
        } else if (kind == "action") {
            expandActionSpecs((Map) n).each { Map sp ->
                inspectCfg("action", (sp.type ?: "").toString(), (sp.config instanceof Map) ? (Map) sp.config : [:])
            }
        } else {
            inspectCfg(kind, type, cfg)
        }
        walkConditionGroupItems(cfg, inspectCond)
        if (cfg.branches instanceof List) {
            ((List) cfg.branches).each { b ->
                if (b instanceof Map) walkConditionGroupItems((Map) b, inspectCond)
            }
        }
        if (cfg.action instanceof Map) {
            inspectCfg("action", (cfg.action.type ?: "").toString(), (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:])
        }
        if (cfg.actions instanceof List) {
            ((List) cfg.actions).each { ao ->
                if (ao instanceof Map) inspectCfg("action", (ao.type ?: "").toString(), (ao.config instanceof Map) ? (Map) ao.config : [:])
            }
        }
        if (cfg.stopWhen instanceof Map) {
            walkConditionGroupItems((Map) cfg.stopWhen, inspectCond)
        }
    }
    return vars
}

Set<String> collectSubscribedHubVars(Map doc) {
    Set<String> vars = new LinkedHashSet<String>()
    if (doc == null) return vars
    Closure inspectCond = { Map c ->
        if (c == null || c.type != "variable") return
        Map cfg = (c.config instanceof Map) ? (Map) c.config : c
        if ((cfg.scope ?: "local").toString().equalsIgnoreCase("global") && cfg.varName) {
            vars.add(cfg.varName.toString().trim())
        }
        if (cfg.compareSource == "variable" && (cfg.compareScope ?: "local").toString().equalsIgnoreCase("global") && cfg.compareVarName) {
            vars.add(cfg.compareVarName.toString().trim())
        }
    }
    if (isReqExprEnabled(doc) && doc.requiredExpression instanceof Map) {
        walkConditionGroupItems((Map) doc.requiredExpression, inspectCond)
    }
    List nodes = (doc.nodes instanceof List) ? (List) doc.nodes : []
    nodes.each { n ->
        if (!(n instanceof Map) || n.disabled == true) return
        String kind = (n.kind ?: "").toString()
        String type = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]
        if (kind == "trigger") {
            expandTriggerSpecs((Map) n).each { Map sp ->
                String spType = (sp.type ?: "").toString()
                Map spCfg = (sp.config instanceof Map) ? (Map) sp.config : [:]
                if (spType == "timeOfDay" && spCfg.timeVariable) {
                    vars.add(spCfg.timeVariable.toString().trim())
                } else if (spType == "variable") {
                    if (spCfg.varName) vars.add(spCfg.varName.toString().trim())
                    if (spCfg.compareSource == "variable" && (spCfg.compareScope ?: "local").toString().equalsIgnoreCase("global") && spCfg.compareVarName) {
                        vars.add(spCfg.compareVarName.toString().trim())
                    }
                }
            }
        } else if (kind == "wait" && type == "waitUntilTime") {
            if (cfg.timeVariable) vars.add(cfg.timeVariable.toString().trim())
        } else if (kind == "wait" && type == "waitForEvent" && cfg.eventType?.toString() == "variable") {
            if (cfg.varName) vars.add(cfg.varName.toString().trim())
            if (cfg.compareSource == "variable" && (cfg.compareScope ?: "local").toString().equalsIgnoreCase("global") && cfg.compareVarName) {
                vars.add(cfg.compareVarName.toString().trim())
            }
        } else if (kind == "wait" && type == "waitForConditions") {
            walkConditionGroupItems(cfg, inspectCond)
        } else if (kind == "action" && type == "repeatAction" && cfg.stopWhen instanceof Map) {
            walkConditionGroupItems((Map) cfg.stopWhen, inspectCond)
        }
    }
    return vars
}

void renameVariable(String oldName, String newName) {
    if (!oldName || !newName || oldName == newName) return
    String raw = (state.flowJson ?: "").toString()
    if (!raw) return
    String oldJsonStr = groovy.json.JsonOutput.toJson(oldName)
    String newJsonStr = groovy.json.JsonOutput.toJson(newName)
    String oldJsonInner = oldJsonStr.substring(1, oldJsonStr.length() - 1)
    String newJsonInner = newJsonStr.substring(1, newJsonStr.length() - 1)
    String updatedRaw = raw
        .replace("\"varName\":${oldJsonStr}", "\"varName\":${newJsonStr}")
        .replace("\"compareVarName\":${oldJsonStr}", "\"compareVarName\":${newJsonStr}")
        .replace("\"sourceVarName\":${oldJsonStr}", "\"sourceVarName\":${newJsonStr}")
        .replace("\"global:${oldJsonInner}\"", "\"global:${newJsonInner}\"")
        .replace("%global.${oldJsonInner}%", "%global.${newJsonInner}%")
        .replace("%${oldJsonInner}%", "%${newJsonInner}%")
        .replace("\"varName\":\"${oldName}\"", "\"varName\":${newJsonStr}")
        .replace("\"compareVarName\":\"${oldName}\"", "\"compareVarName\":${newJsonStr}")
        .replace("\"sourceVarName\":\"${oldName}\"", "\"sourceVarName\":${newJsonStr}")
        .replace("\"global:${oldName}\"", "\"global:${newJsonInner}\"")
        .replace("%global.${oldName}%", "%global.${newJsonInner}%")
        .replace("%${oldName}%", "%${newJsonInner}%")
    if (updatedRaw != raw) {
        long nowTs = now()
        state.flowJson = updatedRaw
        state.updatedAt = nowTs
        state.lastModifiedAt = nowTs
        evictParsedDocCache()
        recordTrace("config", "Updated Global Variable reference '${oldName}' -> '${newName}'")
        initializeFlowRuntime()
        parent?.notifyChildFlowActivity(app?.id as Long)
    }
}

List<Map> applyVirtualActionMutations(Map doc, Map node, Map sandbox) {
    List<Map> mutations = []
    if (sandbox == null || node == null) return mutations
    expandActionSpecs(node).each { Map sp ->
        mutations.addAll(applySingleVirtualActionSpecMutations(doc, sp, sandbox))
    }
    return mutations
}

List<Map> applySingleVirtualActionSpecMutations(Map doc, Map spec, Map sandbox) {
    List<Map> mutations = []
    if (sandbox == null || spec == null) return mutations
    String aType = (spec.type ?: "").toString()
    Map cfg = (spec.config instanceof Map) ? (Map) spec.config : [:]
    List<Long> devIds = extractDeviceIds(cfg)
    List devs = devIds.collect { resolveDevice(it) }.findAll { it != null }
    if (!(sandbox.devices instanceof Map)) sandbox.devices = new LinkedHashMap()
    if (!(sandbox.localVars instanceof Map)) sandbox.localVars = new LinkedHashMap()
    if (!(sandbox.globalVars instanceof Map)) sandbox.globalVars = new LinkedHashMap()
    if (!(sandbox.captures instanceof Map)) sandbox.captures = new LinkedHashMap()
    Map devBag = (Map) sandbox.devices

    Closure setDevAttr = { def d, String attr, Object newVal ->
        if (d?.id == null || !attr) return
        String dKey = d.id.toString()
        String dName = (d.displayName ?: d.label ?: d.name ?: "Device #${dKey}").toString()
        Object oldVal = readEffectiveDeviceAttr(d, attr)
        if (!(devBag[dKey] instanceof Map)) devBag[dKey] = new LinkedHashMap()
        ((Map) devBag[dKey])[attr] = newVal
        if ("${oldVal}" != "${newVal}") {
            mutations << [kind: "device", deviceId: dKey, deviceName: dName, attribute: attr, from: oldVal, to: newVal, summary: "${dName}.${attr}: ${oldVal} -> ${newVal}"]
        }
    }

    switch (aType) {
        case "turnOn":
            devs.each { d -> setDevAttr(d, "switch", "on") }
            break
        case "turnOff":
            devs.each { d -> setDevAttr(d, "switch", "off") }
            break
        case "toggle":
            Integer tLvl = ((cfg.levelVar != null && cfg.levelVar.toString().trim() != "") || (cfg.level != null && cfg.level.toString().trim() != ""))
                ? resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100) : null
            Integer tCt = ((cfg.ctVar != null && cfg.ctVar.toString().trim() != "") || (cfg.colorTemperature != null && cfg.colorTemperature.toString().trim() != ""))
                ? resolveIntWithVar(doc, cfg.colorTemperature, cfg.ctVar, 1500, 9000, 2700) : null
            devs.each { d ->
                String curSw = readEffectiveDeviceAttr(d, "switch")?.toString()
                if (curSw == "on") {
                    setDevAttr(d, "switch", "off")
                } else {
                    setDevAttr(d, "switch", "on")
                    if (tLvl != null) setDevAttr(d, "level", tLvl)
                    if (tCt != null) setDevAttr(d, "colorTemperature", tCt)
                }
            }
            break
        case "setLevel":
            int lvl = resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
            devs.each { d ->
                setDevAttr(d, "level", lvl)
                setDevAttr(d, "switch", (lvl > 0 ? "on" : "off"))
            }
            break
        case "adjustLevel":
            int delta = (int) Math.round(resolveNumericWithVar(doc, cfg.delta, cfg.deltaVar, 10d))
            boolean wrapLvl = (cfg.wrap == true)
            devs.each { d ->
                int curLvl = clampInt(readEffectiveDeviceAttr(d, "level"), 0, 100, (readEffectiveDeviceAttr(d, "switch")?.toString() == "on" ? 100 : 0))
                int nextLvl = curLvl + delta
                if (wrapLvl) {
                    if (nextLvl > 100) nextLvl = nextLvl - 100
                    else if (nextLvl < 0) nextLvl = 100 + nextLvl
                }
                nextLvl = Math.min(Math.max(nextLvl, 0), 100)
                setDevAttr(d, "level", nextLvl)
                setDevAttr(d, "switch", (nextLvl > 0 ? "on" : "off"))
            }
            break
        case "setColor":
            String cMode = (cfg.mode ?: "custom").toString().toLowerCase()
            int l = resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100)
            int h = clampInt(cfg.hue, 0, 100, 11)
            int s = clampInt(cfg.saturation, 0, 100, 100)
            devs.each { d ->
                if (cMode == "toggle") {
                    boolean isOn = (readEffectiveDeviceAttr(d, "switch")?.toString() == "on")
                    Double curH = parseDoubleSafe(readEffectiveDeviceAttr(d, "hue"))
                    if (isOn && curH != null && Math.abs(curH - h) <= 3.0d) {
                        setDevAttr(d, "switch", "off")
                        return
                    }
                }
                setDevAttr(d, "switch", (l > 0 ? "on" : "off"))
                setDevAttr(d, "level", l)
                setDevAttr(d, "hue", h)
                setDevAttr(d, "saturation", s)
            }
            break
        case "setColorTemperature":
            int ct = resolveIntWithVar(doc, cfg.colorTemperature, cfg.ctVar, 1500, 9000, 2700)
            Integer lvl = ((cfg.levelVar != null && cfg.levelVar.toString().trim() != "") || (cfg.level != null && cfg.level.toString().trim() != ""))
                ? resolveIntWithVar(doc, cfg.level, cfg.levelVar, 0, 100, 100) : null
            devs.each { d ->
                setDevAttr(d, "switch", (lvl != null && lvl <= 0) ? "off" : "on")
                setDevAttr(d, "colorTemperature", ct)
                if (lvl != null) setDevAttr(d, "level", lvl)
            }
            break
        case "lock":
            devs.each { d -> setDevAttr(d, "lock", "locked") }
            break
        case "unlock":
            devs.each { d -> setDevAttr(d, "lock", "unlocked") }
            break
        case "openShade":
            devs.each { d -> setDevAttr(d, "windowShade", "open"); setDevAttr(d, "position", 100) }
            break
        case "closeShade":
            devs.each { d -> setDevAttr(d, "windowShade", "closed"); setDevAttr(d, "position", 0) }
            break
        case "setShadePosition":
            int pos = resolveIntWithVar(doc, cfg.position, cfg.positionVar, 0, 100, 50)
            String shSt = (pos <= 0) ? "closed" : ((pos >= 100) ? "open" : "partially open")
            devs.each { d -> setDevAttr(d, "position", pos); setDevAttr(d, "windowShade", shSt) }
            break
        case "controlGarageDoor":
            String gSt = ((cfg.command ?: "open").toString().toLowerCase() == "close") ? "closed" : "open"
            devs.each { d -> setDevAttr(d, "door", gSt); setDevAttr(d, "contact", gSt) }
            break
        case "controlValve":
            String vSt = ((cfg.command ?: "open").toString().toLowerCase() == "close") ? "closed" : "open"
            devs.each { d -> setDevAttr(d, "valve", vSt) }
            break
        case "controlSiren":
            String sCmd = (cfg.command ?: "both").toString().toLowerCase()
            devs.each { d -> setDevAttr(d, "alarm", sCmd) }
            break
        case "setFanSpeed":
            String spd = (cfg.speed ?: "auto").toString()
            devs.each { d ->
                setDevAttr(d, "speed", spd)
                setDevAttr(d, "switch", (spd == "off" ? "off" : "on"))
            }
            break
        case "controlThermostat":
            Double hSp = ((cfg.heatingSetpointVar != null && cfg.heatingSetpointVar.toString().trim() != "") || (cfg.heatingSetpoint != null && cfg.heatingSetpoint.toString().trim() != ""))
                ? resolveNumericWithVar(doc, cfg.heatingSetpoint, cfg.heatingSetpointVar, null) : null
            Double cSp = ((cfg.coolingSetpointVar != null && cfg.coolingSetpointVar.toString().trim() != "") || (cfg.coolingSetpoint != null && cfg.coolingSetpoint.toString().trim() != ""))
                ? resolveNumericWithVar(doc, cfg.coolingSetpoint, cfg.coolingSetpointVar, null) : null
            Double ecoOff = parseDoubleSafe(cfg.ecoOffset)
            devs.each { d ->
                if (cfg.thermostatMode) setDevAttr(d, "thermostatMode", cfg.thermostatMode.toString())
                if (cfg.fanMode) setDevAttr(d, "thermostatFanMode", cfg.fanMode.toString())
                if (hSp != null) setDevAttr(d, "heatingSetpoint", hSp)
                else if (ecoOff != null && ecoOff != 0d) {
                    Double curH = parseDoubleSafe(readEffectiveDeviceAttr(d, "heatingSetpoint"))
                    if (curH != null) setDevAttr(d, "heatingSetpoint", curH - ecoOff)
                }
                if (cSp != null) setDevAttr(d, "coolingSetpoint", cSp)
                else if (ecoOff != null && ecoOff != 0d) {
                    Double curC = parseDoubleSafe(readEffectiveDeviceAttr(d, "coolingSetpoint"))
                    if (curC != null) setDevAttr(d, "coolingSetpoint", curC + ecoOff)
                }
            }
            break
        case "controlPlayer":
            String pCmd = (cfg.command ?: "play").toString()
            Integer pVol = (cfg.volume != null && cfg.volume.toString().trim() != "") ? clampInt(cfg.volume, 0, 100, 50) : null
            devs.each { d ->
                if (pVol != null) setDevAttr(d, "volume", pVol)
                if (pCmd == "mute") setDevAttr(d, "mute", "muted")
                else if (pCmd == "unmute") setDevAttr(d, "mute", "unmuted")
                else if (pCmd == "play" || pCmd == "playTrack") setDevAttr(d, "status", "playing")
                else if (pCmd == "pause") setDevAttr(d, "status", "paused")
                else if (pCmd == "stop") setDevAttr(d, "status", "stopped")
            }
            break
        case "captureDevices":
            String slot = (cfg.slot ?: "default").toString()
            Map capSlot = new LinkedHashMap()
            devs.each { d ->
                if (d?.id != null) {
                    capSlot[d.id.toString()] = [
                        switch          : readEffectiveDeviceAttr(d, "switch"),
                        level           : readEffectiveDeviceAttr(d, "level"),
                        hue             : readEffectiveDeviceAttr(d, "hue"),
                        saturation      : readEffectiveDeviceAttr(d, "saturation"),
                        colorTemperature: readEffectiveDeviceAttr(d, "colorTemperature")
                    ]
                }
            }
            ((Map) sandbox.captures)[slot] = capSlot
            mutations << [kind: "capture", slot: slot, summary: "Captured virtual state to slot '${slot}'"]
            break
        case "restoreDevices":
            String slot = (cfg.slot ?: "default").toString()
            Map capSlot = (((Map) sandbox.captures)[slot] instanceof Map) ? (Map) ((Map) sandbox.captures)[slot] : null
            if (capSlot != null) {
                devs.each { d ->
                    Map st = (d?.id != null && capSlot[d.id.toString()] instanceof Map) ? (Map) capSlot[d.id.toString()] : null
                    if (st != null) {
                        st.each { def k, def v -> if (v != null) setDevAttr(d, k.toString(), v) }
                    }
                }
            }
            break
        case "setMode":
            Long mId = (cfg.modeId != null && cfg.modeId.toString().isLong()) ? cfg.modeId.toString().toLong() : null
            String mName = (cfg.modeName ?: "").toString().trim()
            if (!mName && mId != null) {
                def mObj = (location?.modes ?: []).find { (it?.id as Long) == mId }
                if (mObj != null) mName = mObj.name.toString()
            }
            boolean unlessAway = (cfg.unlessAway == true)
            boolean exitAway = (cfg.exitAway == true)
            String curMode = simLocationMode()
            if (exitAway && curMode.equalsIgnoreCase("Away")) {
                def fb = (location?.modes ?: []).find { !it.name.toString().equalsIgnoreCase("Away") }
                if (fb != null) {
                    String nextM = fb.name.toString()
                    sandbox.mode = nextM
                    mutations << [kind: "mode", from: curMode, to: nextM, summary: "Location Mode: ${curMode} -> ${nextM}"]
                }
            } else if (mName && !(unlessAway && curMode.equalsIgnoreCase("Away")) && !curMode.equalsIgnoreCase(mName)) {
                sandbox.mode = mName
                mutations << [kind: "mode", from: curMode, to: mName, summary: "Location Mode: ${curMode} -> ${mName}"]
            }
            break
        case "setHsm":
            String hsmOp = (cfg.operation ?: "disarm").toString()
            Map hsmMap = [armAway: "armedAway", armHome: "armedHome", armNight: "armedNight", disarm: "disarmed", disarmAll: "allDisarmed"]
            String nextHsm = (hsmMap[hsmOp] ?: hsmOp).toString()
            String oldHsm = simHsmStatus()
            if (oldHsm != nextHsm) {
                sandbox.hsmStatus = nextHsm
                mutations << [kind: "hsm", from: oldHsm, to: nextHsm, summary: "HSM Status: ${oldHsm} -> ${nextHsm}"]
            }
            break
        case "setVariable":
            String scope = ((cfg.scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
            String varName = (cfg.varName ?: "").toString().trim()
            String op = (cfg.operation ?: "set").toString()
            if (varName) {
                Map snap = resolveVariableSnapshot(doc, scope, varName)
                String targetType = snap.exists ? (snap.rawType as String) : "string"
                String normType = snap.exists ? (snap.type as String) : "string"
                String cName = (snap.name ?: varName).toString()
                Object curVal = snap.value
                Object nextVal = null
                if (op == "toggle") {
                    nextVal = !(coerceVarValue(curVal, "boolean") == true)
                } else if (op == "add" || op == "subtract") {
                    double curD = parseDoubleSafe(curVal) ?: 0d
                    double delta = resolveNumericWithVar(doc, cfg.value, cfg.valueVar, 1d)
                    nextVal = coerceVarValue((op == "subtract") ? (curD - delta) : (curD + delta), targetType)
                } else if (op == "fromVariable") {
                    String sSc = ((cfg.sourceScope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
                    String sNm = (cfg.sourceVarName ?: "").toString().trim()
                    nextVal = coerceVarValue(resolveVariableSnapshot(doc, sSc, sNm).value, targetType)
                } else if (op == "fromDevice") {
                    Long dId = (cfg.sourceDeviceId != null && cfg.sourceDeviceId.toString().trim().isLong()) ? cfg.sourceDeviceId.toString().trim().toLong() : null
                    String attr = (cfg.sourceAttribute ?: "switch").toString()
                    nextVal = coerceVarValue(readEffectiveDeviceAttr(resolveDevice(dId), attr), targetType)
                } else {
                    Object rawV = cfg.value
                    if (normType == "string" && rawV != null) rawV = interpolateMessage(doc, rawV.toString())
                    else if (normType == "number" && cfg.valueVar != null && cfg.valueVar.toString().trim() != "") rawV = resolveNumericWithVar(doc, cfg.value, cfg.valueVar, 0d)
                    nextVal = coerceVarValue(rawV, targetType)
                }
                if (scope == "local") ((Map) sandbox.localVars)[cName] = nextVal
                else ((Map) sandbox.globalVars)[cName] = nextVal
                if ("${curVal}" != "${nextVal}") {
                    mutations << [kind: "variable", scope: scope, name: cName, from: curVal, to: nextVal, summary: "${scope == 'global' ? 'Global' : 'Local'} %${cName}%: ${curVal} -> ${nextVal}"]
                }
            }
            break
        case "setModeLighting":
            Map presets = (cfg.presets instanceof Map) ? (Map) cfg.presets : [:]
            String curModeName = simLocationMode()
            Long curModeId = simLocationModeId(curModeName)
            Map pEntry = null
            if (curModeId != null && presets.containsKey(curModeId.toString()) && presets[curModeId.toString()] instanceof Map) {
                pEntry = (Map) presets[curModeId.toString()]
            } else if (curModeName && presets.containsKey(curModeName) && presets[curModeName] instanceof Map) {
                pEntry = (Map) presets[curModeName]
            } else {
                def ciKey = presets.keySet().find { it != null && it.toString().equalsIgnoreCase(curModeName ?: "") }
                if (ciKey != null && presets[ciKey] instanceof Map) pEntry = (Map) presets[ciKey]
                else if (presets.default instanceof Map) pEntry = (Map) presets.default
            }
            String mAct = (pEntry?.action ?: "skip").toString().trim().toLowerCase()
            if (mAct == "off") {
                devs.each { d -> setDevAttr(d, "switch", "off") }
            } else if (mAct == "on") {
                int mLvl = clampInt(pEntry?.level, 0, 100, 100)
                Integer mCt = (pEntry?.colorTemperature != null && pEntry.colorTemperature.toString().trim() != "")
                    ? clampInt(pEntry.colorTemperature, 1500, 9000, 2700) : null
                devs.each { d ->
                    setDevAttr(d, "switch", (mLvl > 0 ? "on" : "off"))
                    if (mLvl > 0) setDevAttr(d, "level", mLvl)
                    if (mLvl > 0 && mCt != null) setDevAttr(d, "colorTemperature", mCt)
                }
            }
            break
    }
    return mutations
}