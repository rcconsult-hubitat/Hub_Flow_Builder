import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field
import hubitat.helper.RMUtils
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Field static ConcurrentHashMap<String, String> STATIC_ASSET_CACHE = new ConcurrentHashMap<String, String>()
@Field static ConcurrentHashMap<String, Object> RUNTIME_META_CACHE = new ConcurrentHashMap<String, Object>()
@Field static final String HFB_STATIC_VERSION = "hfb139"
@Field static final int MAX_FLOW_HISTORY_ENTRIES = 30
@Field static final java.util.regex.Pattern LIB_MARKER_PATTERN = ~/ \/\/ library marker [A-Za-z0-9_.:-]+, line \d+/
@Field static final java.util.regex.Pattern LINE_EDGE_WS_PATTERN = ~/(?m)^[ \t]+|[ \t]+$/
@Field static final java.util.regex.Pattern BLANK_LINES_PATTERN = ~/\r?\n(?:\r?\n)+/
@Field static final java.util.regex.Pattern LOG_SECRET_KV_PATTERN = ~/(?i)(access_token|editor_key|api_key|apikey|authorization|x-editor-key)(\s*[=:]\s*)(Bearer\s+)?([^\s&"',;}\]]+)/
@Field static final List<String> CATALOG_SUPPORTED_ATTRS = [
    "acceleration", "alarm", "battery", "carbonMonoxide", "colorMode", "colorTemperature",
    "contact", "coolingSetpoint", "door", "doubleTapped", "energy", "heatingSetpoint",
    "held", "hue", "humidity", "illuminance", "level", "lock", "motion", "numberOfButtons", "position",
    "power", "presence", "pushed", "released", "saturation", "shock", "smoke", "sound",
    "speed", "switch", "temperature", "thermostatFanMode", "thermostatMode",
    "thermostatOperatingState", "valve", "volume", "water", "windowShade"
]
@Field static final java.util.regex.Pattern HTML_BADGE_PATTERN = ~/<span[^>]*>.*?<\/span>/
@Field static final java.util.regex.Pattern LEADING_NUM_PATTERN = ~/^\s*(-?\d+(?:\.\d+)?)/
@Field static final java.util.regex.Pattern SAFE_APPEND_FILE_PATTERN = ~/^[A-Za-z0-9._ -]{1,100}$/
@Field static final java.util.regex.Pattern SAFE_PING_HOST_PATTERN = ~/^[A-Za-z0-9._:-]{1,253}$/
@Field static final List<Map> DEVICE_POOL_CATALOG = [
    [input: "actuatorDevices",     cap: "capability.actuator",               icon: "fa-sliders",        title: "Actuators",                shortLabel: "Actuators"],
    [input: "alarmDevices",        cap: "capability.alarm",                  icon: "fa-bell-on",        title: "Alarms & Sirens",          shortLabel: "Alarms"],
    [input: "buttonDevices",       cap: "capability.pushableButton",         icon: "fa-circle-dot",     title: "Buttons",                  shortLabel: "Buttons"],
    [input: "coDevices",           cap: "capability.carbonMonoxideDetector", icon: "fa-cloud-exclamation", title: "Carbon Monoxide Detectors", shortLabel: "CO"],
    [input: "chimeDevices",        cap: "capability.chime",                  icon: "fa-music",          title: "Chimes & Tones",           shortLabel: "Chimes"],
    [input: "doorDevices",         cap: "capability.garageDoorControl",      icon: "fa-warehouse",      title: "Garage Doors",             shortLabel: "Doors"],
    [input: "lockDevices",         cap: "capability.lock",                   icon: "fa-lock",           title: "Locks",                    shortLabel: "Locks"],
    [input: "notificationDevices", cap: "capability.notification",           icon: "fa-bell",           title: "Notification Devices",     shortLabel: "Notifications"],
    [input: "sensorDevices",       cap: "capability.sensor",                 icon: "fa-satellite-dish", title: "Sensors",                  shortLabel: "Sensors"],
    [input: "smokeDevices",        cap: "capability.smokeDetector",          icon: "fa-fire-smoke",     title: "Smoke Detectors",          shortLabel: "Smoke"],
    [input: "speechDevices",       cap: "capability.speechSynthesis",        icon: "fa-volume-high",    title: "Speech Synthesis Devices", shortLabel: "Speech"],
    [input: "switchDevices",       cap: "capability.switch",                 icon: "fa-toggle-on",      title: "Switches",                 shortLabel: "Switches"],
    [input: "thermostatDevices",   cap: "capability.thermostat",             icon: "fa-temperature-half", title: "Thermostats",            shortLabel: "Thermostats"],
    [input: "valveDevices",        cap: "capability.valve",                  icon: "fa-faucet-drip",    title: "Valves",                   shortLabel: "Valves"],
    [input: "shadeDevices",        cap: "capability.windowShade",            icon: "fa-blinds",         title: "Window Shades",            shortLabel: "Shades"]
]
@Field static final Set<String> BINARY_DEVICE_TYPES = [
    "acceleration", "alarm", "carbonMonoxide", "contact", "door", "gas", "lock", "motion", "presence",
    "shock", "smoke", "sound", "switch", "tamper", "thermostatMode", "thermostatOperatingState",
    "valve", "water", "windowShade"
] as Set
@Field static final Set<String> NUMERIC_DEVICE_TYPES = [
    "battery", "carbonDioxide", "energy", "humidity", "illuminance", "level", "position", "power", "temperature"
] as Set
@Field static final Set<String> VALID_TRIGGER_TYPES = [
    "acceleration", "alarm", "battery", "button", "carbonDioxide", "carbonMonoxide", "contact", "customAttribute",
    "deviceHealth", "door", "energy",
    "gas", "hsmAlert", "hsmStatus", "humidity", "illuminance", "level", "lock", "motion", "periodic",
    "position", "power", "presence", "shock", "smoke", "sound", "sunriseSunset",
    "switch", "systemMode", "systemStart", "tamper", "temperature", "thermostatMode", "thermostatOperatingState",
    "timeOfDay", "valve", "variable", "water", "windowShade"
] as Set
@Field static final Set<String> VALID_CONDITION_TYPES = [
    "acceleration", "alarm", "battery", "button", "carbonDioxide", "carbonMonoxide", "contact", "customAttribute",
    "daysOfWeek", "deviceActivity", "door", "energy", "gas", "hsmAlert", "hsmStatus", "humidity", "illuminance", "level",
    "lock", "motion", "position", "power", "presence", "shock", "smoke", "sound",
    "switch", "systemMode", "tamper", "temperature", "thermostatMode", "thermostatOperatingState",
    "timeBetween", "valve", "variable", "water", "windowShade"
] as Set
@Field static final Set<String> VALID_WAIT_TYPES = [
    "delay", "waitForConditions", "waitForEvent", "waitUntilTime"
] as Set
@Field static final Set<String> VALID_ACTION_TYPES = [
    "adjustColorTemperature", "adjustLevel", "appendToFile", "cancelPendingWaits", "captureDevices", "closeShade", "controlGarageDoor",
    "controlPlayer", "controlSiren", "controlThermostat", "controlValve", "customCommand",
    "httpRequest", "lock", "logMessage", "mirrorDevices", "openShade",
    "pingHost", "playChime", "pushButton", "repeatAction", "restoreDevices", "runFlow",
    "sendNotification", "setCircadianCT", "setColor", "setColorTemperature", "setFanSpeed", "setHsm",
    "setLevel", "setLightEffect", "setMode", "setModeLighting", "setShadePosition", "setVariable", "setVolume", "speak",
    "startLevelChange", "stopLevelChange", "syncThermostatSensors", "toggle", "turnOff", "turnOn", "unlock"
] as Set
@Field static final Set<String> VALID_HSM_OPERATIONS = [
    "armAway", "armHome", "armNight", "armRules", "cancelAlerts", "disarm", "disarmAll", "disarmRules"
] as Set

definition(
    name: "Hub Flow Builder",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    version: "1.3.0",
    menu: "Automations",
    description: "Visual DAG Flow Engine & Canvas with Required Expressions, solar offsets, stateful mid-flow Waits, multi-branch IF/ELSE-IF/ELSE, Dry-Run simulator, File Manager GZIP backups, and optional built-in MCP Server.",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    installOnOpen: true,
    singleInstance: true,
    oauth: true
)

preferences {
    page(name: "mainPage")
    page(name: "configPage")
}

mappings {
    path("/canvas") { action: [GET: "handleRenderCanvas"] }
    path("/mcp") { action: [GET: "handleMcpHttpGet", POST: "handleMcpHttpPost", DELETE: "handleMcpHttpDelete"] }
    path("/api/asset") { action: [GET: "handleApiStaticAsset"] }
    path("/api/bootstrap") { action: [GET: "handleApiBootstrap"] }
    path("/api/flows/list") { action: [GET: "handleApiListFlows"] }
    path("/api/flows/get") { action: [GET: "handleApiGetFlow"] }
    path("/api/flows/status") { action: [GET: "handleApiFlowStatus"] }
    path("/api/flows/history") { action: [GET: "handleApiFlowHistory"] }
    path("/api/flows/revert") { action: [POST: "handleApiRevertFlow"] }
    path("/api/flows/validate") { action: [POST: "handleApiValidateFlow"] }
    path("/api/flows/create") { action: [POST: "handleApiCreateFlow"] }
    path("/api/flows/duplicate") { action: [POST: "handleApiDuplicateFlow"] }
    path("/api/flows/save") { action: [POST: "handleApiSaveFlow"] }
    path("/api/flows/rename") { action: [POST: "handleApiRenameFlow"] }
    path("/api/flows/pause") { action: [POST: "handleApiPauseFlow"] }
    path("/api/flows/pause-all") { action: [POST: "handleApiPauseAllFlows"] }
    path("/api/flows/reset") { action: [POST: "handleApiResetFlow"] }
    path("/api/flows/reset-all") { action: [POST: "handleApiResetAllFlows"] }
    path("/api/flows/delete") { action: [POST: "handleApiDeleteFlow"] }
    path("/api/toggleEnabled") { action: [POST: "handleApiToggleEnabled"] }
    path("/api/flows/run") { action: [POST: "handleApiRunFlow"] }
    path("/api/flows/execute-step") { action: [POST: "handleApiExecuteStep"] }
    path("/api/flows/simulate") { action: [POST: "handleApiSimulateFlow"] }
    path("/api/backup/export") { action: [GET: "handleApiExportBundle"] }
    path("/api/backup/import") { action: [POST: "handleApiImportBundle"] }
    path("/api/backup/now") { action: [POST: "handleApiBackupNow"] }
    path("/api/backup/clear") { action: [POST: "handleApiClearBackups"] }
    path("/api/import/source-flow") { action: [POST: "handleApiImportSourceFlow"] }
    path("/api/import/source-flows/analyze") { action: [POST: "handleApiAnalyzeSourceFlows"] }
    path("/api/import/export-json/parse") { action: [POST: "handleApiParseExportJson"] }
    path("/api/variables/set") { action: [POST: "handleApiSetVariable"] }
}

Boolean isDebugEnabled() {
    return (settings?.enableDebug == true)
}

String getGlobalRebootStatePolicy() {
    String raw = (settings?.rebootStatePolicy ?: "resume").toString().trim()
    return (raw in ["resume", "resetWaits", "resetAll"]) ? raw : "resume"
}

Boolean isMcpReadLoggingEnabled() {
    return (settings?.logMcpReadOps == true)
}

Boolean isMcpWriteEnabled() {
    return (settings?.allowMcpWriteOps == true)
}

String getMcpAccessMode() {
    return isMcpWriteEnabled() ? "read-write" : "read-only"
}

List<String> getMcpAllowedOps() {
    return getMcpAllowedToolNames()
}

private Map checkMcpWriteAllowed(String actor, String opName) {
    if (actor == "MCP" && !isMcpWriteEnabled()) {
        warnLog("Blocked MCP '${opName}' request: MCP Server is in Read-Only mode.")
        return [
            success   : false,
            readOnly  : true,
            accessMode: "read-only",
            allowedOps: getMcpAllowedOps(),
            error     : "MCP Server is configured as Read-Only. Enable 'Allow MCP Create, Write & Delete Operations' in Hub Flow Builder Configuration to permit '${opName}'."
        ]
    }
    return null
}

Boolean isEngineDisabled() {
    return (settings?.enableEngine == false) || (app.hasProperty("disabled") && app.disabled == true)
}

Boolean isShowCanvasLiveValues() {
    return (settings?.showCanvasLiveValues != false)
}

Boolean isVerboseStatusLabels() {
    return (settings?.verboseStatusLabels == true)
}

Boolean isSingleLaneCanvasMode() {
    return (settings?.singleLaneCanvasMode == true)
}

Boolean isImportMultiActionCardsEnabled() {
    return (settings?.importMultiActionCards != false)
}

Boolean isFlowHistoryEnabled() {
    return (settings?.enableFlowHistory != false)
}

Boolean isMcpServerEnabled() {
    return (settings?.enableMcpServer == true)
}

Boolean isDevicePoolConfigured() {
    if (state.devicePoolConfigured == true || settings?.devicePoolConfiguredFlag == true) {
        if (state.devicePoolConfigured != true) state.devicePoolConfigured = true
        return true
    }
    if (settings != null) {
        Boolean anyPresent = DEVICE_POOL_CATALOG.any { Map cat ->
            def raw = settings[cat.input as String]
            raw != null && (!(raw instanceof Collection) || !((Collection) raw).isEmpty())
        }
        if (anyPresent) {
            state.devicePoolConfigured = true
            return true
        }
    }
    return false
}

String sanitizeLogMessage(def rawMsg) {
    String s = (rawMsg != null) ? rawMsg.toString() : ""
    if (!s) return ""
    s = LOG_SECRET_KV_PATTERN.matcher(s).replaceAll('$1$2[REDACTED]')
    String tok = (state?.accessToken ?: "").toString()
    if (tok.length() >= 8) s = s.replace(tok, "[REDACTED]")
    String ek = (state?.editorKey ?: "").toString()
    if (ek.length() >= 8) s = s.replace(ek, "[REDACTED]")
    return s
}

void infoLog(def msg) {
    log.info "[Hub Flow Builder #${app.id}] ${sanitizeLogMessage(msg)}"
}

void warnLog(def msg) {
    log.warn "[Hub Flow Builder #${app.id}] ${sanitizeLogMessage(msg)}"
}

void debugLog(def msg) {
    if (isDebugEnabled()) {
        log.debug "[Hub Flow Builder #${app.id}] ${sanitizeLogMessage(msg)}"
    }
}

void logsOff() {
    app.updateSetting("enableDebug", [value: "false", type: "bool"])
    infoLog("Debug logging automatically disabled after 30 minutes.")
}

String stripLibraryMarkers(String s) {
    return s ? LIB_MARKER_PATTERN.matcher(s).replaceAll("") : ""
}

String compactStaticAsset(String raw) {
    if (!raw) return ""
    String s = stripLibraryMarkers(raw)
    s = LINE_EDGE_WS_PATTERN.matcher(s).replaceAll("")
    s = BLANK_LINES_PATTERN.matcher(s).replaceAll("\n")
    return s.trim()
}

synchronized Long getFlowStateRevision() {
    Long cur = RUNTIME_META_CACHE.get("flowStateRev") as Long
    if (cur == null || cur <= 0L) {
        cur = now()
        RUNTIME_META_CACHE.put("flowStateRev", cur)
    }
    return cur
}

synchronized Long bumpFlowStateRevision() {
    Long cur = getFlowStateRevision()
    long ts = now()
    Long next = (ts > cur) ? ts : (cur + 1L)
    RUNTIME_META_CACHE.put("flowStateRev", next)
    return next
}

void notifyChildFlowActivity(Long childId = null) {
    bumpFlowStateRevision()
}

void invalidateFlowLinkGraphCache() {
    RUNTIME_META_CACHE.remove("flowLinkGraph")
}

void invalidateDeviceCatalogCache() {
    RUNTIME_META_CACHE.remove("devMetaCatalog")
    RUNTIME_META_CACHE.remove("devUiCatalogSnap")
    RUNTIME_META_CACHE.remove("rmRulesCatalog")
    RUNTIME_META_CACHE.remove("modesCatalog")
    RUNTIME_META_CACHE.remove("flowLinkGraph")
}

String getCachedStaticString(String cacheKey, Closure<String> generator) {
    String versionedKey = "${cacheKey}_${HFB_STATIC_VERSION}"
    String cached = STATIC_ASSET_CACHE.get(versionedKey)
    if (cached != null) {
        scheduleStaticCacheIdleEviction()
        return cached
    }
    String val = compactStaticAsset(generator.call() ?: "")
    String verSuffix = "_${HFB_STATIC_VERSION}"
    STATIC_ASSET_CACHE.keySet().removeIf { String k -> k == null || !k.endsWith(verSuffix) }
    STATIC_ASSET_CACHE.put(versionedKey, val)
    scheduleStaticCacheIdleEviction()
    return val
}

void scheduleStaticCacheIdleEviction() {
    try {
        runIn(900, "evictIdleStaticCaches", [overwrite: true])
    } catch (Exception ignored) {}
}

void evictIdleStaticCaches() {
    STATIC_ASSET_CACHE.clear()
    debugLog("Released idle static UI bundle cache from JVM heap.")
}

Boolean isStaticCacheWarm() {
    return STATIC_ASSET_CACHE.containsKey("sharedCssBlock_${HFB_STATIC_VERSION}") &&
           STATIC_ASSET_CACHE.containsKey("parentDashboardBundleJs_${HFB_STATIC_VERSION}")
}

void scheduleStaticPrewarm(int delaySec = 1) {
    STATIC_ASSET_CACHE.put("__prewarm_queued_${HFB_STATIC_VERSION}", "1")
    runIn(Math.max(delaySec, 1), "prewarmStaticCaches", [overwrite: true])
}

void ensureStaticPrewarmScheduled() {
    if (!isStaticCacheWarm() && STATIC_ASSET_CACHE.putIfAbsent("__prewarm_queued_${HFB_STATIC_VERSION}", "1") == null) {
        try {
            runIn(1, "prewarmStaticCaches", [overwrite: true])
        } catch (Exception e) {
            STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
            debugLog("Static prewarm schedule note: ${e.message}")
        }
    }
}

void prewarmStaticCaches() {
    String verSuffix = "_${HFB_STATIC_VERSION}"
    try {
        STATIC_ASSET_CACHE.keySet().removeIf { String k -> k == null || !k.endsWith(verSuffix) }
        getCriticalAntiFoucCss()
        getSharedCssBlock()
        getSharedJsPrelude()
        getParentDashboardBundleJs()
        def chList = getFlowChildAppsSorted()
        if (chList) {
            chList[0]?.prewarmChildFlowCache()
        }
        buildModesCatalog()
        getFlowLinkGraphIndex()
        STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
        debugLog("Background static cache & Child Flow class prewarm completed.")
    } catch (Exception e) {
        STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
        debugLog("Static cache prewarm skipped: ${e.message}")
    }
}

String safeInlineJson(def obj) {
    return JsonOutput.toJson(obj)
        .replace("</", "<\\/")
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
}

Boolean isConstantTimeTokenValid(String providedToken) {
    String expected = state.accessToken as String
    if (!expected || !providedToken) return false
    try {
        return MessageDigest.isEqual(expected.getBytes("UTF-8"), providedToken.getBytes("UTF-8"))
    } catch (Exception ignored) {
        return false
    }
}

String ensureEditorKey() {
    String cur = (state.editorKey ?: "").toString().trim()
    if (cur.length() >= 24) return cur
    String generated = UUID.randomUUID().toString().replace("-", "")
    state.editorKey = generated
    return generated
}

String getEditorKeyForChild() {
    return ensureEditorKey()
}

Boolean isConstantTimeEditorKeyValid(String providedKey) {
    String expected = ensureEditorKey()
    if (!expected || !providedKey) return false
    try {
        return MessageDigest.isEqual(expected.getBytes("UTF-8"), providedKey.getBytes("UTF-8"))
    } catch (Exception ignored) {
        return false
    }
}

Boolean ensureOAuthToken() {
    ensureEditorKey()
    if (state.accessToken) return true
    try {
        createAccessToken()
        return (state.accessToken != null)
    } catch (Exception e) {
        debugLog("OAuth token not yet enabled: ${e.message}")
        return false
    }
}

Boolean ensureAccessToken() {
    return ensureOAuthToken()
}

String getStaticBundleVersion() {
    return HFB_STATIC_VERSION
}

String getStaticAssetApiUrl(String key) {
    ensureStaticPrewarmScheduled()
    ensureAccessToken()
    if (!state.accessToken || !key) return ""
    String tok = URLEncoder.encode(state.accessToken.toString(), "UTF-8")
    String kEnc = URLEncoder.encode(key, "UTF-8")
    return "/apps/api/${app.id}/api/asset?k=${kEnc}&v=${HFB_STATIC_VERSION}&access_token=${tok}"
}

String getFlowCanvasUrl(Long flowId = null) {
    ensureAccessToken()
    if (!state.accessToken) return "#"
    String tok = URLEncoder.encode(state.accessToken.toString(), "UTF-8")
    String fParam = (flowId != null) ? "&flowId=${flowId}" : ""
    return "/apps/api/${app.id}/canvas?access_token=${tok}${fParam}"
}

String getFlowCanvasEmbedUrl(Long flowId) {
    String base = getFlowCanvasUrl(flowId)
    return (base == "#") ? "#" : "${base}&embed=1"
}

String getFlowPauseApiUrl() {
    ensureAccessToken()
    if (!state.accessToken) return ""
    String tok = URLEncoder.encode(state.accessToken.toString(), "UTF-8")
    return "/apps/api/${app.id}/api/flows/pause?access_token=${tok}"
}

String getFlowResetApiUrl() {
    ensureAccessToken()
    if (!state.accessToken) return ""
    String tok = URLEncoder.encode(state.accessToken.toString(), "UTF-8")
    return "/apps/api/${app.id}/api/flows/reset?access_token=${tok}"
}

String getFlowStatusApiUrl(Long flowId) {
    ensureAccessToken()
    if (!state.accessToken || flowId == null) return ""
    String tok = URLEncoder.encode(state.accessToken.toString(), "UTF-8")
    return "/apps/api/${app.id}/api/flows/status?access_token=${tok}&flowId=${flowId}"
}

Long getParentAppId() {
    return app.id as Long
}

Map<String, Boolean> getAllFlowsPausedMap() {
    Map<String, Boolean> m = new LinkedHashMap<String, Boolean>()
    getFlowChildAppsSorted().each { ch ->
        try {
            if (ch?.id != null) m[ch.id.toString()] = (ch.isFlowPaused() == true)
        } catch (Exception ignored) {}
    }
    return m
}

String getParentMainPageUrl() {
    return "/installedapp/configure/${app.id}/mainPage"
}

String getMcpServerUrl() {
    ensureAccessToken()
    // Fallback local base URL; configPage rewrites protocol/host dynamically via window.location.origin for HTTPS hubs.
    try {
        String base = getFullLocalApiServerUrl()
        if (base) return "${base}/mcp"
    } catch (Exception e) {
        debugLog("getMcpServerUrl fallback note: ${e.message}")
    }
    String hubIp = (location?.hub?.localIP ?: "127.0.0.1").toString()
    return "http://${hubIp}/apps/api/${app.id}/mcp"
}

void ensureInitialInstallDefaults() {
    if (!state.initialDefaultsSeeded) {
        state.initialDefaultsSeeded = true
        try {
            if (settings?.enableEngine == null) app.updateSetting("enableEngine", [type: "bool", value: true])
            if (settings?.rebootStatePolicy == null) app.updateSetting("rebootStatePolicy", [type: "text", value: "resume"])
            if (settings?.backupRetentionDays == null) app.updateSetting("backupRetentionDays", [type: "number", value: 90L])
            if (settings?.enableMcpServer == null) app.updateSetting("enableMcpServer", [type: "bool", value: false])
            if (settings?.allowMcpWriteOps == null) app.updateSetting("allowMcpWriteOps", [type: "bool", value: false])
            if (settings?.logMcpReadOps == null) app.updateSetting("logMcpReadOps", [type: "bool", value: false])
            if (settings?.verboseStatusLabels == null) app.updateSetting("verboseStatusLabels", [type: "bool", value: false])
            if (settings?.singleLaneCanvasMode == null) app.updateSetting("singleLaneCanvasMode", [type: "bool", value: false])
            if (settings?.importMultiActionCards == null) app.updateSetting("importMultiActionCards", [type: "bool", value: true])
            if (settings?.enableFlowHistory == null) app.updateSetting("enableFlowHistory", [type: "bool", value: true])
        } catch (Exception e) {
            debugLog("ensureInitialInstallDefaults error: ${e.message}")
        }
    }
    if (state.rebootPolicyMigratedText != true) {
        state.rebootPolicyMigratedText = true
        String prevPol = getGlobalRebootStatePolicy()
        try { app.removeSetting("rebootStatePolicy") } catch (Exception ignored) {}
        try { app.updateSetting("rebootStatePolicy", [type: "text", value: prevPol]) } catch (Exception ignored) {}
    }
    if (settings?.allowMcpWriteOps == null) {
        try { app.updateSetting("allowMcpWriteOps", [type: "bool", value: false]) } catch (Exception ignored) {}
    }
    if (settings?.enableFlowHistory == null) {
        try { app.updateSetting("enableFlowHistory", [type: "bool", value: true]) } catch (Exception ignored) {}
    }
    if (settings?.importMultiActionCards == null) {
        try { app.updateSetting("importMultiActionCards", [type: "bool", value: true]) } catch (Exception ignored) {}
    }
    ensureStaticPrewarmScheduled()
}

void installed() {
    state.isInstalled = true
    ensureInitialInstallDefaults()
    state.lastEngineDisabled = isEngineDisabled()
    state.lastMcpServerEnabled = isMcpServerEnabled()
    state.lastMcpWriteEnabled = isMcpWriteEnabled()
    state.lastFlowHistoryEnabled = isFlowHistoryEnabled()
    state.lastSingleLaneCanvasMode = isSingleLaneCanvasMode()
    state.lastImportMultiActionCards = isImportMultiActionCardsEnabled()
    ensureAccessToken()
    initialize()
}

void updated() {
    state.isInstalled = true
    state.devicePoolConfigured = true
    ensureInitialInstallDefaults()
    Boolean nowDisabled = isEngineDisabled()
    if (state.lastEngineDisabled != null && (state.lastEngineDisabled as Boolean) != nowDisabled) {
        infoLog(nowDisabled
            ? "Automation Engine paused (all Flow execution suspended)."
            : "Automation Engine resumed (active Flows armed).")
    } else if (state.lastEngineDisabled == null && nowDisabled) {
        infoLog("Automation Engine saved in paused state (all Flow execution suspended).")
    }
    state.lastEngineDisabled = nowDisabled

    Boolean nowMcpOn = isMcpServerEnabled()
    Boolean nowMcpWrite = isMcpWriteEnabled()
    if (nowMcpOn) {
        if (state.lastMcpServerEnabled == true && state.lastMcpWriteEnabled != null && (state.lastMcpWriteEnabled as Boolean) != nowMcpWrite) {
            infoLog("MCP Server access mode changed to ${nowMcpWrite ? 'Read & Write (create, write, execute, and delete enabled)' : 'Read-Only (mutations blocked)'}.")
        } else if (state.lastMcpServerEnabled != true) {
            infoLog("MCP Server enabled in ${nowMcpWrite ? 'Read & Write' : 'Read-Only'} mode.")
        }
    } else if (state.lastMcpServerEnabled == true) {
        infoLog("MCP Server disabled.")
    }
    state.lastMcpServerEnabled = nowMcpOn
    state.lastMcpWriteEnabled = nowMcpWrite

    Boolean nowVerbose = isVerboseStatusLabels()
    if (state.lastVerboseStatusLabels != nowVerbose) {
        state.lastVerboseStatusLabels = nowVerbose
        getChildApps()?.each { def c ->
            try { c.refreshAppLabelBadge() } catch (Exception ignored) {}
        }
    }

    Boolean nowHist = isFlowHistoryEnabled()
    if (state.lastFlowHistoryEnabled != null && (state.lastFlowHistoryEnabled as Boolean) != nowHist) {
        infoLog("Flow Version History ${nowHist ? 'enabled' : 'disabled'}.")
    }
    state.lastFlowHistoryEnabled = nowHist

    Boolean nowSingleLane = isSingleLaneCanvasMode()
    if (state.lastSingleLaneCanvasMode != null && (state.lastSingleLaneCanvasMode as Boolean) != nowSingleLane) {
        infoLog("Single-Lane Canvas Mode ${nowSingleLane ? 'enabled' : 'disabled'}.")
    }
    state.lastSingleLaneCanvasMode = nowSingleLane

    Boolean nowImportMultiAct = isImportMultiActionCardsEnabled()
    if (state.lastImportMultiActionCards != null && (state.lastImportMultiActionCards as Boolean) != nowImportMultiAct) {
        infoLog("Consolidate Imported Actions into Multi-Action Cards ${nowImportMultiAct ? 'enabled' : 'disabled'}.")
    }
    state.lastImportMultiActionCards = nowImportMultiAct

    ensureAccessToken()
    unschedule()
    unsubscribe()
    initialize()
}

Boolean isParentUninstalling() {
    return state?.parentUninstalling == true
}

void uninstalled() {
    try { state.parentUninstalling = true } catch (Exception e) { debugLog("Uninstall flag note: ${e.message ?: e.class.simpleName}") }
    try { unschedule() } catch (Exception e) { debugLog("Uninstall unschedule note: ${e.message ?: e.class.simpleName}") }
    try { unsubscribe() } catch (Exception e) { debugLog("Uninstall unsubscribe note: ${e.message ?: e.class.simpleName}") }
    try { removeAllInUseGlobalVar() } catch (Exception e) { debugLog("Uninstall globalVar note: ${e.message ?: e.class.simpleName}") }
    try {
        new ArrayList(getChildApps() ?: []).each { def ch ->
            if (ch?.id != null) deleteChildApp(ch.id as Long)
        }
    } catch (Exception e) { debugLog("Uninstall childApps note: ${e.message ?: e.class.simpleName}") }
    try {
        new ArrayList(getChildDevices() ?: []).each { def dev ->
            if (dev?.deviceNetworkId) deleteChildDevice(dev.deviceNetworkId.toString())
        }
    } catch (Exception e) { debugLog("Uninstall childDevices note: ${e.message ?: e.class.simpleName}") }
    try { unschedule() } catch (Exception e) { debugLog("Uninstall final unschedule note: ${e.message ?: e.class.simpleName}") }
    STATIC_ASSET_CACHE.clear()
    RUNTIME_META_CACHE.clear()
    try { state.clear() } catch (Exception e) { debugLog("Uninstall state note: ${e.message ?: e.class.simpleName}") }
}

void initialize() {
    STATIC_ASSET_CACHE.clear()
    invalidateDeviceCatalogCache()
    bumpFlowStateRevision()
    subscribe(location, "systemStart", "handleSystemStart")
    schedule("25 4 0 * * ?", "nightlyBackupHousekeeping")
    if (isDebugEnabled()) {
        runIn(1800, "logsOff", [overwrite: true])
        infoLog("Debug logging enabled (will automatically turn off in 30 minutes).")
    }
    scheduleStaticPrewarm(1)
}

void scheduleDeferredBackup(int delaySec = 4) {
    runIn(Math.max(delaySec, 1), "runDeferredBackup", [overwrite: true])
}

void runDeferredBackup() {
    backupAllFlowsToFileManager()
}

void handleSystemStart(evt) {
    STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
    scheduleStaticPrewarm(6)
}

void appButtonHandler(String btn) {
    if (btn == "regenerateTokenBtn") {
        try {
            state.accessToken = null
            state.editorKey = UUID.randomUUID().toString().replace("-", "")
            createAccessToken()
            infoLog("OAuth access token and editor key regenerated.")
        } catch (Exception e) {
            log.error "[Hub Flow Builder #${app.id}] Failed to regenerate OAuth token: ${sanitizeLogMessage(e.message)}"
        }
    }
}

void notifyChildFlowRemoved(Long childId) {
    if (isParentUninstalling()) return
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Child Flow #${childId} uninstalled")
    scheduleDeferredBackup(3)
}

Map<Long, Object> getAuthorizedDeviceMap() {
    Map<Long, Object> map = new LinkedHashMap<Long, Object>()
    DEVICE_POOL_CATALOG.each { Map cat ->
        String inputKey = cat.input as String
        def raw = settings ? settings[inputKey] : null
        if (raw) {
            Collection coll = (raw instanceof Collection) ? (Collection) raw : [raw]
            coll.each { dev ->
                if (dev != null && dev.id != null) {
                    Long id = dev.id as Long
                    if (!map.containsKey(id)) {
                        map.put(id, dev)
                    }
                }
            }
        }
    }
    try {
        (getChildDevices() ?: []).each { dev ->
            if (dev != null && dev.id != null) {
                Long id = dev.id as Long
                if (!map.containsKey(id)) {
                    map.put(id, dev)
                }
            }
        }
    } catch (Exception ignored) {}
    if (state.cachedAuthorizedDevCnt != map.size()) state.cachedAuthorizedDevCnt = map.size()
    return map
}

Integer countCapabilitySelections() {
    int total = 0
    DEVICE_POOL_CATALOG.each { Map cat ->
        def raw = settings ? settings[cat.input as String] : null
        if (raw) {
            Collection coll = (raw instanceof Collection) ? (Collection) raw : [raw]
            total += coll.count { it != null && it.id != null }
        }
    }
    return total
}

def resolveAuthorizedDevice(Long deviceId) {
    if (deviceId == null) return null
    for (Map cat : DEVICE_POOL_CATALOG) {
        def raw = settings ? settings[cat.input as String] : null
        if (!raw) continue
        Collection coll = (raw instanceof Collection) ? (Collection) raw : [raw]
        for (def dev : coll) {
            if (dev != null && dev.id != null && (dev.id as Long) == deviceId) {
                return dev
            }
        }
    }
    try {
        for (def dev : (getChildDevices() ?: [])) {
            if (dev != null && dev.id != null && (dev.id as Long) == deviceId) {
                return dev
            }
        }
    } catch (Exception ignored) {}
    return null
}

def ensureImportedVirtualDevice(String driverName, String dniSuffix, String deviceLabel) {
    String cleanLbl = (deviceLabel ?: "Flow Virtual Device").toString().trim()
    String dni = "hfb_virt_${app.id}_${dniSuffix}".replaceAll(/[^A-Za-z0-9_:-]/, "_")
    try {
        def existingChild = getChildDevice(dni)
        if (existingChild != null) return existingChild
    } catch (Exception ignored) {}
    try {
        def byLabel = getAuthorizedDeviceMap().values().find { d ->
            String dn = (d?.displayName ?: d?.label ?: d?.name ?: "").toString().trim()
            dn.equalsIgnoreCase(cleanLbl)
        }
        if (byLabel != null) return byLabel
    } catch (Exception ignored) {}
    try {
        def created = addChildDevice("hubitat", driverName, dni, [name: cleanLbl, label: cleanLbl, isComponent: false])
        if (created != null) {
            invalidateDeviceCatalogCache()
            infoLog("Auto-created virtual child device '${cleanLbl}' (${driverName}, #${created.id}) for imported Flow")
        }
        return created
    } catch (Exception e) {
        warnLog("Could not auto-create virtual device '${cleanLbl}' (${driverName}): ${e.message}")
        return null
    }
}

Object extractTypedDeviceStateValue(def st) {
    if (st == null) return null
    String rawVal = st.value
    if (rawVal == null) return null
    String dt = (st.dataType ?: "").toString().toUpperCase()
    if (dt == "NUMBER") {
        try {
            BigDecimal num = st.getNumberValue()
            if (num != null) return num
        } catch (Exception ignored) {}
    }
    return rawVal
}

List<Map> buildDeviceCatalogForUi() {
    long nowTs = now()
    Map<Long, Object> authMap = getAuthorizedDeviceMap()
    String idSig = authMap.keySet().sort().join(",")
    Map snapCache = RUNTIME_META_CACHE.get("devUiCatalogSnap") as Map
    if (snapCache != null && snapCache.sig == idSig && (nowTs - ((snapCache.ts ?: 0L) as Long)) < 15000L && snapCache.data instanceof List) {
        return (List<Map>) snapCache.data
    }

    Map metaCache = RUNTIME_META_CACHE.get("devMetaCatalog") as Map
    Map<Long, Map> perDevMeta = null
    if (metaCache != null && metaCache.sig == idSig && (nowTs - ((metaCache.ts ?: 0L) as Long)) < 300000L && metaCache.data instanceof Map) {
        perDevMeta = (Map<Long, Map>) metaCache.data
    } else {
        perDevMeta = new LinkedHashMap<Long, Map>()
        Set<String> allowedAttrSet = new HashSet<String>(CATALOG_SUPPORTED_ATTRS)
        Set<String> redactedAttrs = ["lockCodes", "codeChanged", "maxCodes"] as Set
        authMap.each { Long id, def dev ->
            List<String> caps = []
            List<String> cmds = []
            List<Map> cmdSpecs = []
            List<String> suppAttrs = []
            List<String> allAttrs = []
            Map<String, Map> attrSpecs = new LinkedHashMap<String, Map>()
            try { caps = dev.capabilities?.collect { it.name.toString() } ?: [] } catch (Exception ignored) {}
            try {
                Map<String, Map> byCmdName = new LinkedHashMap<String, Map>()
                (dev.supportedCommands ?: []).each { cmdObj ->
                    String cn = cmdObj?.name?.toString()?.trim()
                    if (!cn) return
                    List<Map> pList = []
                    try {
                        def rawParams = cmdObj.hasProperty("parameters") ? cmdObj.parameters : null
                        if (rawParams instanceof Collection) {
                            rawParams.each { pObj ->
                                if (pObj != null) {
                                    String pType = (pObj.type ?: "STRING").toString().toUpperCase()
                                    List<String> pCons = []
                                    try {
                                        if (pObj.hasProperty("constraints") && pObj.constraints instanceof Collection) {
                                            pCons = pObj.constraints.collect { it?.toString() ?: "" }.findAll { it != "" && it.toUpperCase() != pType }
                                        }
                                    } catch (Exception ignored2) {}
                                    pList << [
                                        name       : (pObj.name ?: pType).toString(),
                                        type       : pType,
                                        constraints: pCons
                                    ]
                                }
                            }
                        }
                    } catch (Exception ignoredP) {}
                    if (!byCmdName.containsKey(cn) || pList.size() > ((List) byCmdName[cn].params).size()) {
                        byCmdName[cn] = [name: cn, params: pList]
                    }
                }
                cmdSpecs = new ArrayList<Map>(byCmdName.values())
                cmdSpecs.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
                cmds = cmdSpecs.collect { it.name as String }
            } catch (Exception ignored) {}
            try {
                (dev.supportedAttributes ?: []).each { aObj ->
                    String an = aObj?.name?.toString()?.trim()
                    if (!an || redactedAttrs.contains(an)) return
                    if (!attrSpecs.containsKey(an)) {
                        String dt = "STRING"
                        List<String> vals = []
                        try { if (aObj.dataType != null) dt = aObj.dataType.toString().toUpperCase() } catch (Exception ignoredDt) {}
                        try {
                            if (aObj.values instanceof Collection) {
                                vals = aObj.values.collect { it?.toString() ?: "" }.findAll { it != "" }
                                vals.sort { String x, String y -> nordicSortKey(x) <=> nordicSortKey(y) }
                            }
                        } catch (Exception ignoredV) {}
                        attrSpecs[an] = [dataType: dt, values: vals]
                    }
                }
                allAttrs = new ArrayList<String>(attrSpecs.keySet())
                allAttrs.sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) }
                suppAttrs = allAttrs.findAll { String a -> allowedAttrSet.contains(a) }
            } catch (Exception ignored) {}
            if (suppAttrs.isEmpty()) {
                suppAttrs = CATALOG_SUPPORTED_ATTRS
            }
            if (allAttrs.isEmpty()) {
                allAttrs = new ArrayList<String>(suppAttrs)
            }
            perDevMeta[id] = [
                capabilities  : caps,
                commands      : cmds,
                commandSpecs  : cmdSpecs,
                supportedAttrs: suppAttrs,
                allAttributes : allAttrs,
                attributeSpecs: attrSpecs
            ]
        }
        RUNTIME_META_CACHE.put("devMetaCatalog", [ts: nowTs, sig: idSig, data: perDevMeta])
    }

    List<Map> list = new ArrayList<Map>(authMap.size())
    authMap.each { Long id, def dev ->
        Map dm = perDevMeta[id] ?: [capabilities: [], commands: [], commandSpecs: [], supportedAttrs: CATALOG_SUPPORTED_ATTRS, allAttributes: CATALOG_SUPPORTED_ATTRS, attributeSpecs: [:]]
        Map<String, Object> curAttrs = [:]
        try {
            List<String> readList = (dm.allAttributes instanceof List && !((List) dm.allAttributes).isEmpty())
                ? ((List<String>) dm.allAttributes).take(65)
                : (List<String>) dm.supportedAttrs
            Set<String> wantedSet = new HashSet<String>(readList)
            wantedSet.remove("lockCodes")
            (dev.getCurrentStates() ?: []).each { def st ->
                String an = st?.name?.toString()
                if (an && wantedSet.contains(an)) {
                    def tv = extractTypedDeviceStateValue(st)
                    if (tv != null) curAttrs[an] = tv
                }
            }
        } catch (Exception e) {
            String dName = (dev.displayName ?: dev.label ?: dev.name ?: "Device").toString().trim()
            debugLog("Device '${dName}' (#${id}) currentStates read note: ${e.message}")
        }

        list << [
            id            : id,
            name          : (dev.displayName ?: dev.label ?: dev.name ?: "Device #${id}").toString(),
            room          : (dev.roomName ?: "").toString(),
            capabilities  : (List<String>) dm.capabilities,
            commands      : (List<String>) dm.commands,
            commandSpecs  : (List<Map>) (dm.commandSpecs ?: []),
            allAttributes : (List<String>) (dm.allAttributes ?: []),
            attributeSpecs: (Map) (dm.attributeSpecs ?: [:]),
            attributes  : curAttrs
        ]
    }
    list.sort { a, b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    RUNTIME_META_CACHE.put("devUiCatalogSnap", [ts: nowTs, sig: idSig, data: list])
    return list
}

String nordicSortKey(def raw) {
    String s = (raw ?: "").toString().toLowerCase()
    if (s.indexOf((int) 0x00E6) < 0 && s.indexOf((int) 0x00F8) < 0 && s.indexOf((int) 0x00E5) < 0) return s
    return s.replace("\u00E6", "\uE001").replace("\u00F8", "\uE002").replace("\u00E5", "\uE003")
}

List<Map> buildModesCatalog() {
    long nowTs = now()
    Map cached = RUNTIME_META_CACHE.get("modesCatalog") as Map
    if (cached != null && (nowTs - ((cached.ts ?: 0L) as Long)) < 60000L && cached.data instanceof List) {
        return (List<Map>) cached.data
    }
    List<Map> modes = []
    try {
        location?.modes?.each { m ->
            modes << [id: (m.id as Long), name: m.name.toString()]
        }
    } catch (Exception ignored) {}
    modes.sort { Map a, Map b ->
        nordicSortKey(a.name) <=> nordicSortKey(b.name) ?: ((a.id as Long) <=> (b.id as Long))
    }
    RUNTIME_META_CACHE.put("modesCatalog", [ts: nowTs, data: modes])
    return modes
}

List<Map> buildHubVariablesCatalog() {
    List<Map> vars = []
    try {
        Map allGv = getAllGlobalVars() ?: [:]
        allGv.each { def kObj, def rec ->
            String nm = (kObj ?: "").toString().trim()
            if (!nm) return
            String rawTp = ((rec instanceof Map) ? rec.type : rec?.type)?.toString() ?: "string"
            String tLow = rawTp.toLowerCase()
            String normTp = (tLow in ["boolean", "bool"]) ? "boolean" : ((tLow in ["integer", "int", "long", "bigdecimal", "decimal", "number", "double"]) ? "number" : (tLow == "datetime" ? "datetime" : "string"))
            def val = (rec instanceof Map) ? rec.value : rec?.value
            Long devId = ((rec instanceof Map && rec.deviceId != null) ? (rec.deviceId as Long) : null)
            vars << [name: nm, type: normTp, rawType: rawTp, value: val, deviceId: devId]
        }
    } catch (Exception ignored) {}
    vars.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    return vars
}

List<Map> buildRuleMachineCatalog() {
    long nowTs = now()
    Map cached = RUNTIME_META_CACHE.get("rmRulesCatalog") as Map
    if (cached != null && (nowTs - ((cached.ts ?: 0L) as Long)) < 60000L && cached.data instanceof List) {
        return (List<Map>) cached.data
    }
    List<Map> out = []
    Set<String> seen = new HashSet<String>()
    ["5.0", "4.1"].each { String ver ->
        try {
            List rawList = RMUtils.getRuleList(ver) ?: []
            rawList.each { def entryObj ->
                if (entryObj instanceof Map) {
                    ((Map) entryObj).each { def rIdObj, def rNameObj ->
                        if (rIdObj != null && rIdObj.toString().trim().isLong()) {
                            Long rId = rIdObj.toString().trim().toLong()
                            String key = "${ver}:${rId}"
                            if (!seen.contains(key)) {
                                seen.add(key)
                                out << [id: rId, name: (rNameObj ?: "RM Rule #${rId}").toString(), rmVersion: ver]
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            debugLog("RMUtils.getRuleList('${ver}') note: ${e.message}")
        }
    }
    out.sort { Map a, Map b ->
        nordicSortKey(a.name) <=> nordicSortKey(b.name) ?: ((a.id as Long) <=> (b.id as Long))
    }
    RUNTIME_META_CACHE.put("rmRulesCatalog", [ts: nowTs, data: out])
    return out
}

Map validateFlowDocument(Map doc, Long selfFlowId = null, Boolean allowStarterEmptyDevices = false) {
    List<String> errors = []
    List<Map> issues = []
    Set<Long> referencedDevices = new LinkedHashSet<Long>()
    Map<Long, Object> authDevs = getAuthorizedDeviceMap()
    Set<Long> validModeIds = buildModesCatalog().collect { it.id as Long } as Set
    Set<String> validHubVars = buildHubVariablesCatalog().collect { (it.name as String).toLowerCase() } as Set
    Set<String> validLocalVars = new HashSet<String>()
    Map<String, String> nodeLabelById = new LinkedHashMap<String, String>()
    if (doc instanceof Map && doc.nodes instanceof List) {
        ((List) doc.nodes).each { def nObj ->
            if (nObj instanceof Map) {
                Map n = (Map) nObj
                String nId = (n.id ?: "").toString().trim()
                if (nId) {
                    String lbl = "${n.label ?: nId}".toString()
                    nodeLabelById.put(nId, lbl)
                    if (n.config instanceof Map) {
                        Map nCfg = (Map) n.config
                        if (nCfg.additionalTriggers instanceof List) {
                            ((List) nCfg.additionalTriggers).eachWithIndex { def subObj, int sIdx ->
                                nodeLabelById.put("${nId}_or${sIdx + 1}", lbl)
                            }
                        }
                        if (nCfg.additionalActions instanceof List) {
                            ((List) nCfg.additionalActions).eachWithIndex { def subObj, int aIdx ->
                                nodeLabelById.put("${nId}_then${aIdx + 1}", lbl)
                            }
                        }
                        if (nCfg.branches instanceof List) {
                            ((List) nCfg.branches).eachWithIndex { def bObj, int bIdx ->
                                nodeLabelById.put("${nId}_b${bIdx}", lbl)
                            }
                        }
                    }
                    nodeLabelById.put("${nId}_evt", lbl)
                    nodeLabelById.put("${nId}_inner", lbl)
                    nodeLabelById.put("${nId}_stopWhen", lbl)
                }
            }
        }
    }
    nodeLabelById.put("requiredExpression", "Required Expression")

    Closure addIssue = { String nodeId, String field, String msg ->
        errors << msg
        issues << [nodeId: nodeId, field: field, message: msg]
    }

    if (doc == null || !(doc instanceof Map)) {
        addIssue(null, null, "Flow document must be a JSON object.")
        return [valid: false, validationErrors: errors, validationIssues: issues, referencedDeviceIds: []]
    }

    if (doc.version != 1) {
        addIssue(null, "version", "Document 'version' must be 1.")
    }

    String retrig = (doc.retriggerMode ?: "restart").toString()
    if (!(retrig in ["restart", "ignore", "parallel"])) {
        addIssue(null, "retriggerMode", "Invalid retriggerMode '${retrig}'. Must be 'restart', 'ignore', or 'parallel'.")
    }
    if (doc.rebootPolicy != null) {
        String rbPol = doc.rebootPolicy.toString().trim()
        if (!(rbPol in ["default", "resume", "resetWaits", "resetAll"])) {
            addIssue(null, "rebootPolicy", "Invalid rebootPolicy '${rbPol}'. Must be 'default', 'resume', 'resetWaits', or 'resetAll'.")
        }
    }

    if (doc.localVariables != null) {
        if (!(doc.localVariables instanceof List)) {
            addIssue(null, "localVariables", "'localVariables' must be a JSON array.")
        } else {
            ((List) doc.localVariables).eachWithIndex { def lvObj, int lvIdx ->
                if (!(lvObj instanceof Map)) {
                    addIssue("localVariables[${lvIdx}]", null, "Local variable #${lvIdx + 1} must be an object.")
                    return
                }
                Map lv = (Map) lvObj
                String lvName = (lv.name ?: "").toString().trim()
                String lvType = (lv.type ?: "string").toString().trim().toLowerCase()
                if (!lvName) {
                    addIssue("localVariables[${lvIdx}]", "name", "Local variable #${lvIdx + 1} requires a non-blank 'name'.")
                    return
                }
                if (lvName.contains("%") || lvName.contains(":")) {
                    addIssue("localVariables[${lvIdx}]", "name", "Local variable '${lvName}' cannot contain '%' or ':'.")
                }
                if (validLocalVars.contains(lvName.toLowerCase())) {
                    addIssue("localVariables[${lvIdx}]", "name", "Duplicate local variable name '${lvName}'.")
                }
                validLocalVars.add(lvName.toLowerCase())
                if (!(lvType in ["boolean", "number", "string"])) {
                    addIssue("localVariables[${lvIdx}]", "type", "Local variable '${lvName}' type must be 'boolean', 'number', or 'string'.")
                }
            }
        }
    }

    Closure validateVarExists = { String ownerId, String fieldName, def rawScope, def rawVarName ->
        String sc = ((rawScope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
        String vn = (rawVarName ?: "").toString().trim()
        if (!vn) {
            addIssue(ownerId, fieldName, "Owner '${ownerId}' requires a variable name in '${fieldName}'.")
            return
        }
        if (sc == "local" && !validLocalVars.contains(vn.toLowerCase())) {
            addIssue(ownerId, fieldName, "Owner '${ownerId}' references undefined Local Variable '${vn}'.")
        } else if (sc == "global" && !validHubVars.contains(vn.toLowerCase())) {
            addIssue(ownerId, fieldName, "Owner '${ownerId}' references unknown Global Variable '${vn}'.")
        }
    }

    Closure validateDevList = { String ownerId, String fieldName, def rawIds, boolean allowEmpty = false ->
        if (!(rawIds instanceof Collection) || ((Collection) rawIds).isEmpty()) {
            if (!allowEmpty && !(allowStarterEmptyDevices == true)) {
                addIssue(ownerId, fieldName, "Step '${nodeLabelById[ownerId] ?: ownerId}' requires at least one selected device.")
            }
            return
        }
        Set<Long> seen = new HashSet<Long>()
        ((Collection) rawIds).each { item ->
            if (item == null || !item.toString().trim().isLong()) {
                addIssue(ownerId, fieldName, "Node '${ownerId}' has non-numeric device ID '${item}'.")
                return
            }
            Long dId = item.toString().trim().toLong()
            def knownDev = authDevs.get(dId)
            String knownName = knownDev ? (knownDev.displayName ?: knownDev.label ?: knownDev.name ?: "").toString().trim() : ""
            String devRef = knownName ? "'${knownName}' (#${dId})" : "ID #${dId}"
            if (seen.contains(dId)) {
                addIssue(ownerId, fieldName, "Node '${ownerId}' lists duplicate device ${devRef}.")
            }
            seen.add(dId)
            referencedDevices.add(dId)
            if (knownDev == null) {
                addIssue(ownerId, fieldName, "Device ID #${dId} was not found in Hub Flow Builder's synced hub device pool (open Hub Flow Builder once if this device was just paired).")
            }
        }
    }

    Closure validateConditionList = { String ownerId, def condList ->
        if (!(condList instanceof List)) {
            addIssue(ownerId, "conditions", "Owner '${ownerId}' conditions must be a list.")
            return
        }
        ((List) condList).eachWithIndex { def cObj, int idx ->
            if (!(cObj instanceof Map)) {
                addIssue(ownerId, "conditions[${idx}]", "Condition #${idx + 1} in '${ownerId}' must be an object.")
                return
            }
            Map c = (Map) cObj
            String cId = (c.id ?: "${ownerId}_c${idx}").toString()
            String cType = (c.type ?: "").toString()
            Map cfg = (c.config instanceof Map) ? (Map) c.config : c
            if (!VALID_CONDITION_TYPES.contains(cType)) {
                addIssue(cId, "type", "Unsupported condition type '${cType}'.")
                return
            }
            if (BINARY_DEVICE_TYPES.contains(cType)) {
                validateDevList(cId, "deviceIds", cfg.deviceIds, false)
                if (!(cfg.state ?: cfg.value)) {
                    addIssue(cId, "state", "Condition '${cId}' (${cType}) requires a target 'state'.")
                }
            } else if (NUMERIC_DEVICE_TYPES.contains(cType)) {
                validateDevList(cId, "deviceIds", cfg.deviceIds, false)
                String op = (cfg.operator ?: "lte").toString()
                if (op != "changes" && (cfg.value == null || !cfg.value.toString().trim().replaceFirst(/^-/, "").replaceFirst(/\./, "").isNumber())) {
                    addIssue(cId, "value", "Numeric condition '${cId}' (${cType}) requires numeric 'value'.")
                }
            } else if (cType == "button") {
                validateDevList(cId, "deviceIds", cfg.deviceIds, false)
            } else if (cType == "customAttribute") {
                validateDevList(cId, "deviceIds", cfg.deviceIds, false)
                String caName = (cfg.attribute ?: "").toString().trim()
                if (!caName || caName == "lockCodes") {
                    addIssue(cId, "attribute", "Condition '${cId}' customAttribute requires a valid 'attribute' name.")
                }
            } else if (cType == "deviceActivity") {
                validateDevList(cId, "deviceIds", cfg.deviceIds, false)
                int actHrs = (cfg.hours != null && cfg.hours.toString().trim().isInteger()) ? cfg.hours.toString().trim().toInteger() : 0
                int actMins = (cfg.minutes != null && cfg.minutes.toString().trim().isInteger()) ? cfg.minutes.toString().trim().toInteger() : 0
                if ((actHrs * 60 + actMins) < 1) {
                    addIssue(cId, "hours", "Condition '${cId}' deviceActivity requires hours/minutes >= 1 minute.")
                }
            } else if (cType == "timeBetween") {
                String sT = (cfg.startType ?: "clock").toString()
                String eT = (cfg.endType ?: "clock").toString()
                if (!(sT in ["clock", "sunrise", "sunset"]) || !(eT in ["clock", "sunrise", "sunset"])) {
                    addIssue(cId, "timeBetween", "Condition '${cId}' startType/endType must be clock, sunrise, or sunset.")
                }
            } else if (cType == "daysOfWeek") {
                if (!(cfg.days instanceof List) || ((List) cfg.days).isEmpty()) {
                    addIssue(cId, "days", "Condition '${cId}' daysOfWeek requires non-empty 'days' array (1=Mon..7=Sun).")
                }
            } else if (cType == "systemMode") {
                boolean hasIds = (cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty())
                boolean hasNames = (cfg.modes instanceof List && !((List) cfg.modes).isEmpty())
                if (!hasIds && !hasNames) {
                    addIssue(cId, "modeIds", "Condition '${cId}' systemMode requires 'modeIds' or 'modes'.")
                } else if (hasIds && !validModeIds.isEmpty()) {
                    ((List) cfg.modeIds).each { mId ->
                        if (mId != null && mId.toString().isLong() && !validModeIds.contains(mId.toString().toLong())) {
                            addIssue(cId, "modeIds", "Condition '${cId}' references unknown mode ID ${mId}.")
                        }
                    }
                }
            } else if (cType == "hsmStatus") {
                boolean hasStatuses = (cfg.statuses instanceof List && !((List) cfg.statuses).isEmpty()) || (cfg.status != null && cfg.status.toString().trim() != "")
                if (!hasStatuses) {
                    addIssue(cId, "statuses", "Condition '${cId}' hsmStatus requires 'statuses' or 'status'.")
                }
            } else if (cType == "hsmAlert") {
                boolean hasAlerts = (cfg.alerts instanceof List && !((List) cfg.alerts).isEmpty()) || (cfg.alert != null && cfg.alert.toString().trim() != "")
                if (!hasAlerts) {
                    addIssue(cId, "alerts", "Condition '${cId}' hsmAlert requires 'alerts' or 'alert'.")
                }
            } else if (cType == "variable") {
                validateVarExists(cId, "varName", cfg.scope ?: "local", cfg.varName)
                if (cfg.compareSource == "variable") {
                    validateVarExists(cId, "compareVarName", cfg.compareScope ?: "local", cfg.compareVarName)
                } else if (cfg.compareSource == "device") {
                    validateDevList(cId, "compareDeviceId", cfg.compareDeviceId != null ? [cfg.compareDeviceId] : [], false)
                }
            }
        }
    }

    Closure validateConditionGroup
    validateConditionGroup = { String ownerId, Map grp, int depth = 0 ->
        if (grp == null) return
        if (depth > 4) {
            addIssue(ownerId, "groups", "Condition group '${ownerId}' exceeds maximum nesting depth of 4.")
            return
        }
        String gOp = (grp.operator ?: "all").toString()
        if (!(gOp in ["all", "any"])) {
            addIssue(ownerId, "operator", "Condition group '${ownerId}' operator must be 'all' or 'any'.")
        }
        if (grp.conditions != null) {
            validateConditionList(ownerId, grp.conditions)
        }
        if (grp.groups != null) {
            if (!(grp.groups instanceof List)) {
                addIssue(ownerId, "groups", "Condition sub-groups in '${ownerId}' must be a list.")
            } else {
                ((List) grp.groups).eachWithIndex { def subObj, int gIdx ->
                    if (subObj instanceof Map) {
                        validateConditionGroup("${ownerId}_g${gIdx}", (Map) subObj, depth + 1)
                    } else {
                        addIssue(ownerId, "groups[${gIdx}]", "Sub-group #${gIdx + 1} in '${ownerId}' must be an object.")
                    }
                }
            }
        }
    }

    if (doc.requiredExpression instanceof Map) {
        Map req = (Map) doc.requiredExpression
        if (req.enabled == true) {
            validateConditionGroup("requiredExpression", req, 0)
        }
    }

    if (!(doc.nodes instanceof List) || ((List) doc.nodes).isEmpty()) {
        addIssue(null, "nodes", "Flow must contain at least one trigger node.")
        return [valid: false, validationErrors: errors, validationIssues: issues, referencedDeviceIds: new ArrayList<Long>(referencedDevices)]
    }

    List nodes = (List) doc.nodes
    Map<String, Map> nodeById = new LinkedHashMap<String, Map>()
    int triggerCount = 0

    Closure validateTriggerSpec = { String specId, String specType, Map specCfg ->
        if (!VALID_TRIGGER_TYPES.contains(specType)) {
            addIssue(specId, "type", "Trigger '${specId}' has unsupported type '${specType}'.")
        } else if (BINARY_DEVICE_TYPES.contains(specType) || NUMERIC_DEVICE_TYPES.contains(specType) || specType == "button") {
            validateDevList(specId, "deviceIds", specCfg.deviceIds, false)
            if (specType in ["switch", "level"] && specCfg.eventType != null && specCfg.eventType.toString().trim() != "") {
                String evTp = specCfg.eventType.toString().trim().toLowerCase()
                if (!(evTp in ["any", "physical", "digital"])) {
                    addIssue(specId, "eventType", "Trigger '${specId}' eventType must be 'any', 'physical', or 'digital'.")
                }
            }
        } else if (specType == "customAttribute") {
            validateDevList(specId, "deviceIds", specCfg.deviceIds, false)
            String caAttr = (specCfg.attribute ?: "").toString().trim()
            if (!caAttr || caAttr == "lockCodes") {
                addIssue(specId, "attribute", "Trigger '${specId}' customAttribute requires a valid 'attribute' name.")
            }
        } else if (specType == "deviceHealth") {
            validateDevList(specId, "deviceIds", specCfg.deviceIds, false)
        } else if (specType == "timeOfDay") {
            String tVar = (specCfg.timeVariable ?: "").toString().trim()
            if (specCfg.timeSource?.toString() == "variable" || tVar != "") {
                validateVarExists(specId, "timeVariable", "global", tVar)
            }
        } else if (specType == "periodic") {
            String cronEx = (specCfg.cronExpression ?: "").toString().trim()
            if (!cronEx) {
                String u = (specCfg.everyUnit ?: "minutes").toString().trim().toLowerCase()
                if (!(u in ["seconds", "minutes", "hours", "days"])) {
                    addIssue(specId, "everyUnit", "Trigger '${specId}' periodic everyUnit must be seconds, minutes, hours, or days.")
                }
                int ev = (specCfg.everyValue != null && specCfg.everyValue.toString().trim().isInteger()) ? specCfg.everyValue.toString().trim().toInteger() : 0
                if (ev < 1) {
                    addIssue(specId, "everyValue", "Trigger '${specId}' periodic everyValue must be >= 1.")
                }
            }
        } else if (specType == "systemMode") {
            boolean hasIds = (specCfg.modeIds instanceof List && !((List) specCfg.modeIds).isEmpty())
            boolean hasNames = (specCfg.modes instanceof List && !((List) specCfg.modes).isEmpty())
            if (!hasIds && !hasNames) addIssue(specId, "modeIds", "Trigger '${specId}' systemMode requires modeIds or modes.")
        } else if (specType == "hsmStatus") {
            boolean hasStatuses = (specCfg.statuses instanceof List && !((List) specCfg.statuses).isEmpty()) || (specCfg.status != null && specCfg.status.toString().trim() != "")
            if (!hasStatuses) addIssue(specId, "statuses", "Trigger '${specId}' hsmStatus requires statuses or status.")
        } else if (specType == "hsmAlert") {
            boolean hasAlerts = (specCfg.alerts instanceof List && !((List) specCfg.alerts).isEmpty()) || (specCfg.alert != null && specCfg.alert.toString().trim() != "")
            if (!hasAlerts) addIssue(specId, "alerts", "Trigger '${specId}' hsmAlert requires alerts or alert.")
        } else if (specType == "variable") {
            validateVarExists(specId, "varName", "global", specCfg.varName)
            if (specCfg.compareSource == "variable") {
                validateVarExists(specId, "compareVarName", specCfg.compareScope ?: "local", specCfg.compareVarName)
            } else if (specCfg.compareSource == "device") {
                validateDevList(specId, "compareDeviceId", specCfg.compareDeviceId != null ? [specCfg.compareDeviceId] : [], false)
            }
        }
    }

    Closure validateActionSpec = { String specId, String actType, Map actCfg, boolean allowRepeat ->
        if (!VALID_ACTION_TYPES.contains(actType)) {
            addIssue(specId, "type", "Action '${specId}' has unsupported type '${actType}'.")
        } else if (!allowRepeat && actType == "repeatAction") {
            addIssue(specId, "type", "Action '${specId}' cannot nest 'repeatAction' inside additionalActions.")
        } else if (!(actType in ["appendToFile", "cancelPendingWaits", "httpRequest", "logMessage", "pingHost", "repeatAction", "runFlow", "setHsm", "setMode", "setVariable"])) {
            validateDevList(specId, "deviceIds", actCfg.deviceIds, false)
            if (actType == "customCommand" && !(actCfg.command ?: "").toString().trim()) {
                addIssue(specId, "command", "customCommand '${specId}' requires a non-blank 'command' name.")
            } else if (actType == "mirrorDevices" && actCfg.sourceDeviceId != null && actCfg.sourceDeviceId.toString().trim() != "") {
                validateDevList(specId, "sourceDeviceId", [actCfg.sourceDeviceId], false)
            } else if (actType == "syncThermostatSensors") {
                validateDevList(specId, "sensorDeviceIds", actCfg.sensorDeviceIds, false)
                if (actCfg.wrapperDeviceId != null && actCfg.wrapperDeviceId.toString().trim() != "") {
                    validateDevList(specId, "wrapperDeviceId", [actCfg.wrapperDeviceId], false)
                }
            }
        } else if (actType == "pingHost") {
            String ph = (actCfg.host ?: "").toString().trim()
            if (!ph || !SAFE_PING_HOST_PATTERN.matcher(ph).matches()) {
                addIssue(specId, "host", "pingHost '${specId}' requires a valid IP address or hostname.")
            }
            if ((actCfg.resultVar ?: "").toString().trim() != "") {
                validateVarExists(specId, "resultVar", actCfg.resultScope ?: "local", actCfg.resultVar)
            }
        } else if (actType == "appendToFile") {
            String fn = (actCfg.fileName ?: "").toString().trim()
            if (!fn) {
                addIssue(specId, "fileName", "appendToFile '${specId}' requires a non-blank 'fileName'.")
            } else if (!SAFE_APPEND_FILE_PATTERN.matcher(fn).matches() || fn.contains("..") || fn == "." || isReservedInternalHubFileName(fn)) {
                addIssue(specId, "fileName", "appendToFile '${specId}' fileName '${fn}' must be a plain Hubitat local file name and cannot target internal rc_* app storage files.")
            }
            if (!(actCfg.message ?: actCfg.text ?: "").toString().trim()) {
                addIssue(specId, "message", "appendToFile '${specId}' requires a non-blank 'message'.")
            }
        } else if (actType == "httpRequest") {
            String u = (actCfg.url ?: "").toString().trim().toLowerCase()
            if (!(u.startsWith("http://") || u.startsWith("https://"))) {
                addIssue(specId, "url", "httpRequest '${specId}' requires a valid http:// or https:// 'url'.")
            }
        } else if (actType == "logMessage") {
            if (!(actCfg.message ?: "").toString().trim()) {
                addIssue(specId, "message", "logMessage '${specId}' requires a non-blank 'message'.")
            }
        } else if (actType == "setHsm") {
            String op = (actCfg.operation ?: "").toString()
            if (!VALID_HSM_OPERATIONS.contains(op)) {
                addIssue(specId, "operation", "setHsm '${specId}' requires valid operation (${VALID_HSM_OPERATIONS.join(', ')}).")
            }
        } else if (actType == "setVariable") {
            validateVarExists(specId, "varName", actCfg.scope ?: "local", actCfg.varName)
            String vOp = (actCfg.operation ?: "set").toString()
            if (!(vOp in ["set", "toggle", "add", "subtract", "fromVariable", "fromDevice"])) {
                addIssue(specId, "operation", "setVariable '${specId}' has unsupported operation '${vOp}'.")
            } else if (vOp == "fromVariable") {
                validateVarExists(specId, "sourceVarName", actCfg.sourceScope ?: "local", actCfg.sourceVarName)
            } else if (vOp == "fromDevice") {
                validateDevList(specId, "sourceDeviceId", actCfg.sourceDeviceId != null ? [actCfg.sourceDeviceId] : [], false)
            }
        } else if (actType == "repeatAction") {
            boolean hasLoopEdges = (doc.edges instanceof List) && ((List) doc.edges).any { def eo ->
                eo instanceof Map && eo.from?.toString() == specId && eo.port?.toString() == "loop"
            }
            if (hasLoopEdges || actCfg.useLoopPort == true) {
                if (actCfg.action instanceof Map && actCfg.action.type) {
                    Map innerCfg = (actCfg.action.config instanceof Map) ? (Map) actCfg.action.config : [:]
                    if (innerCfg.deviceIds != null) validateDevList("${specId}_inner", "deviceIds", innerCfg.deviceIds, true)
                }
            } else if (actCfg.actions instanceof List && !((List) actCfg.actions).isEmpty()) {
                ((List) actCfg.actions).eachWithIndex { def actObj, int aIdx ->
                    if (!(actObj instanceof Map) || !VALID_ACTION_TYPES.contains(actObj.type?.toString()) || actObj.type == "repeatAction") {
                        addIssue(specId, "actions[${aIdx}]", "repeatAction '${specId}' inner action #${aIdx + 1} must be a valid non-nested action.")
                    } else {
                        Map innerCfg = (actObj.config instanceof Map) ? (Map) actObj.config : [:]
                        if (innerCfg.deviceIds != null) validateDevList("${specId}_inner_${aIdx}", "deviceIds", innerCfg.deviceIds, false)
                    }
                }
            } else if (!(actCfg.action instanceof Map) || !VALID_ACTION_TYPES.contains(actCfg.action.type?.toString()) || actCfg.action.type == "repeatAction") {
                addIssue(specId, "action", "repeatAction '${specId}' must contain a valid non-nested inner action or connect a 'loop' branch.")
            } else {
                Map innerCfg = (actCfg.action.config instanceof Map) ? (Map) actCfg.action.config : [:]
                if (innerCfg.deviceIds != null) validateDevList("${specId}_inner", "deviceIds", innerCfg.deviceIds, false)
            }
            if (actCfg.stopWhen instanceof Map) {
                validateConditionGroup("${specId}_stopWhen", (Map) actCfg.stopWhen, 0)
            }
        } else if (actType == "runFlow") {
            String tType = (actCfg.targetType ?: "flow").toString()
            String rOp = (actCfg.operation ?: "run").toString()
            Long tId = (actCfg.targetFlowId != null && actCfg.targetFlowId.toString().isLong()) ? actCfg.targetFlowId.toString().toLong() : null
            if (tId == null || tId <= 0L) addIssue(specId, "targetFlowId", "runFlow '${specId}' requires a positive targetFlowId.")
            if (tType == "flow" && rOp == "run" && selfFlowId != null && tId == selfFlowId) {
                addIssue(specId, "targetFlowId", "runFlow '${specId}' cannot run its own flow (#${selfFlowId}).")
            }
        }
    }

    nodes.eachWithIndex { def nObj, int idx ->
        if (!(nObj instanceof Map)) {
            addIssue("node_${idx}", null, "Node at index ${idx} must be an object.")
            return
        }
        Map n = (Map) nObj
        String nId = (n.id ?: "").toString().trim()
        if (!nId) {
            addIssue("node_${idx}", "id", "Every node must have a non-blank string 'id'.")
            return
        }
        if (nodeById.containsKey(nId)) {
            addIssue(nId, "id", "Duplicate node ID '${nId}'.")
            return
        }
        nodeById.put(nId, n)

        String kind = (n.kind ?: "").toString()
        String type = (n.type ?: "").toString()
        Map cfg = (n.config instanceof Map) ? (Map) n.config : [:]

        if (kind == "trigger") {
            triggerCount++
            validateTriggerSpec(nId, type, cfg)
            if (cfg.additionalTriggers != null) {
                if (!(cfg.additionalTriggers instanceof List)) {
                    addIssue(nId, "additionalTriggers", "Trigger '${nId}' additionalTriggers must be a list.")
                } else {
                    ((List) cfg.additionalTriggers).eachWithIndex { def subObj, int sIdx ->
                        if (!(subObj instanceof Map)) {
                            addIssue("${nId}_or${sIdx + 1}", null, "OR Trigger #${sIdx + 2} in '${nId}' must be an object.")
                        } else {
                            Map sub = (Map) subObj
                            validateTriggerSpec("${nId}_or${sIdx + 1}", (sub.type ?: "").toString(), (sub.config instanceof Map) ? (Map) sub.config : [:])
                        }
                    }
                }
            }
        } else if (kind == "decision") {
            if (cfg.branches instanceof List && !((List) cfg.branches).isEmpty()) {
                ((List) cfg.branches).eachWithIndex { def bObj, int bIdx ->
                    if (bObj instanceof Map) {
                        validateConditionGroup("${nId}_b${bIdx}", (Map) bObj, 0)
                    }
                }
            } else {
                addIssue(nId, "branches", "Decision '${nId}' requires at least one condition branch.")
            }
        } else if (kind == "wait") {
            if (!VALID_WAIT_TYPES.contains(type)) {
                addIssue(nId, "type", "Wait '${nId}' has unsupported type '${type}'.")
            } else if (type == "waitForConditions") {
                validateConditionGroup(nId, cfg, 0)
            } else if (type == "waitForEvent") {
                String evType = (cfg.eventType ?: "button").toString()
                if (evType in ["periodic", "systemStart", "timeOfDay", "sunriseSunset", "deviceHealth"]) {
                    addIssue(nId, "eventType", "Wait '${nId}' waitForEvent does not support '${evType}' (use waitUntilTime for schedules).")
                } else {
                    validateTriggerSpec("${nId}_evt", evType, cfg)
                }
            } else if (type == "waitUntilTime") {
                String wRef = (cfg.timeType ?: "clock").toString().trim().toLowerCase()
                if (!(wRef in ["clock", "sunrise", "sunset", "variable"])) {
                    addIssue(nId, "timeType", "Wait '${nId}' timeType must be clock, sunrise, sunset, or variable.")
                } else if (wRef == "variable" || (cfg.timeVariable ?: "").toString().trim() != "") {
                    validateVarExists(nId, "timeVariable", "global", cfg.timeVariable)
                }
            }
        } else if (kind == "action") {
            validateActionSpec(nId, type, cfg, true)
            if (cfg.additionalActions != null) {
                if (!(cfg.additionalActions instanceof List)) {
                    addIssue(nId, "additionalActions", "Action '${nId}' additionalActions must be a list.")
                } else {
                    ((List) cfg.additionalActions).eachWithIndex { def subActObj, int aIdx ->
                        if (!(subActObj instanceof Map)) {
                            addIssue("${nId}_then${aIdx + 1}", null, "THEN Action #${aIdx + 2} in '${nId}' must be an object.")
                        } else {
                            Map subAct = (Map) subActObj
                            validateActionSpec("${nId}_then${aIdx + 1}", (subAct.type ?: "").toString(), (subAct.config instanceof Map) ? (Map) subAct.config : [:], false)
                        }
                    }
                }
            }
        } else if (kind != "merge") {
            addIssue(nId, "kind", "Node '${nId}' has invalid kind '${kind}'.")
        }
    }

    if (triggerCount == 0) {
        addIssue(null, "nodes", "Flow must have at least one trigger node.")
    }

    List edges = (doc.edges instanceof List) ? (List) doc.edges : []
    Map<String, List<String>> adj = new LinkedHashMap<String, List<String>>()
    nodeById.keySet().each { String k -> adj[k] = [] }

    edges.eachWithIndex { def eObj, int idx ->
        if (!(eObj instanceof Map)) {
            addIssue("edge_${idx}", null, "Edge #${idx + 1} must be an object.")
            return
        }
        Map e = (Map) eObj
        String fromId = (e.from ?: "").toString()
        String toId = (e.to ?: "").toString()
        if (!nodeById.containsKey(fromId)) {
            addIssue("edge_${idx}", "from", "Edge references missing source node '${fromId}'.")
            return
        }
        if (!nodeById.containsKey(toId)) {
            addIssue("edge_${idx}", "to", "Edge references missing target node '${toId}'.")
            return
        }
        if (nodeById[toId]?.kind == "trigger") {
            addIssue(toId, "edges", "Trigger node '${toId}' cannot have incoming edges.")
        }
        adj[fromId] << toId
    }

    Map<String, Integer> color = [:]
    boolean cycleFound = false
    Closure dfsCycle
    dfsCycle = { String u ->
        color[u] = 1
        adj[u]?.each { String v ->
            int c = (color[v] ?: 0) as int
            if (c == 1) cycleFound = true
            else if (c == 0) dfsCycle(v)
        }
        color[u] = 2
    }
    nodeById.keySet().each { String id ->
        if ((color[id] ?: 0) == 0) dfsCycle(id)
    }
    if (cycleFound) {
        addIssue(null, "edges", "Graph contains a cycle. Hub Flow Builder requires an acyclic Structured DAG (use repeatAction for bounded loops).")
    }

    Set<String> visited = new LinkedHashSet<String>()
    List<String> bfsQueue = []
    nodeById.each { String id, Map n ->
        if (n?.kind == "trigger") {
            visited.add(id)
            bfsQueue << id
        }
    }
    int qHead = 0
    while (qHead < bfsQueue.size()) {
        String u = bfsQueue[qHead++]
        adj[u]?.each { String v ->
            if (!visited.contains(v)) {
                visited.add(v)
                bfsQueue << v
            }
        }
    }
    nodeById.each { String nId, Map n ->
        if (n?.kind != "trigger" && !visited.contains(nId)) {
            addIssue(nId, "edges", "Step '${n?.label ?: nId}' is disconnected (no path from any Trigger).")
        }
    }

    return [
        valid              : errors.isEmpty(),
        validationErrors   : errors,
        validationIssues   : issues,
        referencedDeviceIds: new ArrayList<Long>(referencedDevices)
    ]
}

String stripHtmlBadge(String rawLabel) {
    if (!rawLabel) return ""
    return HTML_BADGE_PATTERN.matcher(rawLabel).replaceAll("").trim()
}

Double parseDoubleSafe(def raw) {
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
        def m = LEADING_NUM_PATTERN.matcher(s)
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)) } catch (Exception ignored2) {}
        }
    }
    return null
}

List getFlowChildAppsSorted() {
    List children = getChildApps()?.findAll { it != null } ?: []
    children.sort { a, b ->
        String na = nordicSortKey(stripHtmlBadge((a.label ?: "").toString()))
        String nb = nordicSortKey(stripHtmlBadge((b.label ?: "").toString()))
        na <=> nb ?: ((a.id as Long) <=> (b.id as Long))
    }
    return children
}

def findFlowChildApp(Long flowId) {
    if (flowId == null) return null
    return getChildApps()?.find { it != null && (it.id as Long) == flowId }
}

Map getFlowLinkGraphIndex() {
    long nowTs = now()
    Map cached = RUNTIME_META_CACHE.get("flowLinkGraph") as Map
    if (cached != null && (nowTs - ((cached.ts ?: 0L) as Long)) < 300000L && cached.flowNameById instanceof Map && cached.incomingByTargetId instanceof Map) {
        return cached
    }
    Map<Long, String> flowNameById = new LinkedHashMap<Long, String>()
    Map<Long, List<Map>> incomingByTargetId = new LinkedHashMap<Long, List<Map>>()
    List children = getChildApps()?.findAll { it != null } ?: []
    children.each { ch ->
        Long cid = ch?.id as Long
        if (cid == null) return
        String cName = null
        List outList = []
        try {
            Map idxEntry = ch.getFlowLinkIndexEntry()
            cName = (idxEntry?.name ?: "").toString().trim()
            if (idxEntry?.outgoingFlowLinks instanceof List) {
                outList = (List) idxEntry.outgoingFlowLinks
            }
        } catch (Exception ignored) {
            cName = stripHtmlBadge((ch.label ?: "Flow #${cid}").toString())
        }
        if (!cName) cName = stripHtmlBadge((ch.label ?: "Flow #${cid}").toString())
        flowNameById.put(cid, cName)
        outList.each { def lkObj ->
            if (!(lkObj instanceof Map)) return
            Map lk = (Map) lkObj
            String tType = (lk.targetType ?: "flow").toString()
            Long tid = (lk.targetFlowId != null && lk.targetFlowId.toString().isLong()) ? lk.targetFlowId.toString().toLong() : null
            if (tType == "flow" && tid != null && tid > 0L && tid != cid) {
                List<Map> bucket = incomingByTargetId.get(tid)
                if (bucket == null) {
                    bucket = []
                    incomingByTargetId.put(tid, bucket)
                }
                bucket << [sourceId: cid, operation: (lk.operation ?: "run").toString()]
            }
        }
    }
    Map snap = [ts: nowTs, flowNameById: flowNameById, incomingByTargetId: incomingByTargetId]
    RUNTIME_META_CACHE.put("flowLinkGraph", snap)
    return snap
}

List<Map> getLinkedFlowsForChild(Long selfFlowId, List<Map> outgoingLinks = []) {
    List<Map> entries = []
    Set<String> seenKeys = new HashSet<String>()
    Map idx = getFlowLinkGraphIndex()
    Map<Long, String> flowNameById = (idx?.flowNameById instanceof Map) ? (Map<Long, String>) idx.flowNameById : [:]
    Map<Long, List<Map>> incomingByTargetId = (idx?.incomingByTargetId instanceof Map) ? (Map<Long, List<Map>>) idx.incomingByTargetId : [:]

    Boolean hasRmOutgoing = (outgoingLinks ?: []).any { def lkObj ->
        (lkObj instanceof Map) && (((Map) lkObj).targetType ?: "flow").toString() == "ruleMachine"
    }
    Map<Long, String> rmNameById = [:]
    if (hasRmOutgoing) {
        try {
            buildRuleMachineCatalog().each { Map rm ->
                if (rm.id != null) rmNameById[rm.id as Long] = (rm.name ?: "RM Rule #${rm.id}").toString()
            }
        } catch (Exception ignored) {}
    }

    Map<String, String> outVerb = [
        run        : "Calls",
        pause      : "Pauses",
        resume     : "Resumes",
        stop       : "Stops",
        cancelWaits: "Cancels waits"
    ]
    Map<String, String> inVerb = [
        run        : "Called by",
        pause      : "Paused by",
        resume     : "Resumed by",
        stop       : "Stopped by",
        cancelWaits: "Waits cancelled by"
    ]

    (outgoingLinks ?: []).each { def lkObj ->
        if (!(lkObj instanceof Map)) return
        Map lk = (Map) lkObj
        String tType = (lk.targetType ?: "flow").toString()
        Long tid = (lk.targetFlowId != null && lk.targetFlowId.toString().isLong()) ? lk.targetFlowId.toString().toLong() : null
        if (tid == null || tid <= 0L) return
        String op = (lk.operation ?: "run").toString()
        String verb = outVerb[op] ?: "Calls"
        String key = "out:${tType}:${tid}:${op}"
        if (seenKeys.contains(key)) return
        seenKeys.add(key)
        if (tType == "ruleMachine") {
            String rmNm = rmNameById[tid] ?: "RM Rule #${tid}"
            entries << [id: tid, targetType: "ruleMachine", label: "${verb}: ${rmNm} (RM)"]
        } else {
            String flNm = flowNameById[tid] ?: "Flow #${tid}"
            entries << [id: tid, targetType: "flow", label: "${verb}: ${flNm}"]
        }
    }

    if (selfFlowId != null) {
        List<Map> incomingList = incomingByTargetId.get(selfFlowId) ?: []
        incomingList.each { Map inc ->
            Long cid = inc?.sourceId as Long
            if (cid == null || cid == selfFlowId) return
            String op = (inc.operation ?: "run").toString()
            String verb = inVerb[op] ?: "Called by"
            String key = "in:${cid}:${op}"
            if (!seenKeys.contains(key)) {
                seenKeys.add(key)
                String srcNm = flowNameById[cid] ?: "Flow #${cid}"
                entries << [id: cid, targetType: "flow", label: "${verb}: ${srcNm}"]
            }
        }
    }

    entries.sort { Map a, Map b ->
        nordicSortKey(a.label ?: "") <=> nordicSortKey(b.label ?: "") ?: (((a.id ?: 0L) as Long) <=> ((b.id ?: 0L) as Long))
    }
    return entries
}

Map mcpGetSchema() {
    return [
        success              : true,
        schemaVersion        : 1,
        accessMode           : getMcpAccessMode(),
        readOnly             : !isMcpWriteEnabled(),
        allowedOps           : getMcpAllowedOps(),
        retriggerModes       : ["ignore", "parallel", "restart"],
        rebootPolicies       : ["default", "resetAll", "resetWaits", "resume"],
        originValues         : ["Created via MCP", "Import from <41 supported Hubitat built-in/community rule sources>", "Import from JSON", "Manually"],
        loggingCategories    : ["actions", "events", "triggers"],
        localVariablesSchema : [name: "string", type: "boolean|number|string", initialValue: "any"],
        variableScopes       : ["global", "local"],
        setVariableOperations: ["add", "fromDevice", "fromVariable", "set", "subtract", "toggle"],
        requiredExpression   : [enabled: "boolean", operator: "all|any", cancelPendingOnFalse: "boolean", conditions: "Condition[]"],
        nodeKinds            : ["action", "decision", "merge", "trigger", "wait"],
        triggerTypes         : new ArrayList<String>(VALID_TRIGGER_TYPES).sort { a, b -> nordicSortKey(a) <=> nordicSortKey(b) },
        conditionTypes       : new ArrayList<String>(VALID_CONDITION_TYPES).sort { a, b -> nordicSortKey(a) <=> nordicSortKey(b) },
        waitTypes            : new ArrayList<String>(VALID_WAIT_TYPES).sort { a, b -> nordicSortKey(a) <=> nordicSortKey(b) },
        actionTypes          : new ArrayList<String>(VALID_ACTION_TYPES).sort { a, b -> nordicSortKey(a) <=> nordicSortKey(b) }
    ]
}

Map mcpListVariables(String scopeFilter = null, Long flowIdFilter = null) {
    String sf = (scopeFilter ?: "").toString().trim().toLowerCase()
    List<Map> hubVars = (!sf || sf == "global" || sf == "all") ? buildHubVariablesCatalog() : []
    List<Map> flowLocalVars = []
    if (!sf || sf == "local" || sf == "all") {
        getFlowChildAppsSorted().each { child ->
            Long cid = child.id as Long
            if (flowIdFilter != null && cid != flowIdFilter) return
            Map doc = child.getFlowDocument()
            List<Map> defs = child.getLocalVarDefs(doc)
            Map<String, Object> live = child.getLocalVariablesLiveMap(doc)
            if (!defs.isEmpty() || flowIdFilter != null) {
                flowLocalVars << [
                    flowId   : cid,
                    flowName : child.getCleanFlowName(),
                    variables: defs.collect { Map v ->
                        [name: v.name, type: v.type, initialValue: v.initialValue, value: live[v.name as String]]
                    }
                ]
            }
        }
    }
    return [
        success       : true,
        hubVarCount   : hubVars.size(),
        hubVariables  : hubVars,
        localFlowCount: flowLocalVars.size(),
        localVariables: flowLocalVars
    ]
}

synchronized Map mcpSetVariable(String scope, String varName, def newValue, Long flowId = null, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "setVariable")
    if (denied != null) return denied

    String sc = ((scope ?: "local").toString().equalsIgnoreCase("global")) ? "global" : "local"
    String cleanNm = (varName ?: "").toString().trim()
    if (!cleanNm) return [success: false, error: "Variable 'name' cannot be blank."]

    if (sc == "local") {
        if (flowId == null) return [success: false, error: "Setting a local variable requires 'flowId'."]
        def child = findFlowChildApp(flowId)
        if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
        Map res = child.setLocalVariableFromParent(cleanNm, newValue, src)
        if (res.success == true) {
            infoLog("Set Local Variable '${res.name}' on Flow #${flowId} -> '${res.value}' (via ${src})")
        }
        return res
    }

    try {
        Map allGv = getAllGlobalVars() ?: [:]
        def hitEntry = allGv.entrySet().find { it.key?.toString()?.equalsIgnoreCase(cleanNm) }
        if (hitEntry == null) {
            return [success: false, error: "Global Variable '${cleanNm}' does not exist in Hubitat Settings -> Hub Variables."]
        }
        String canonicalName = hitEntry.key.toString()
        def rec = hitEntry.value
        String rawTp = ((rec instanceof Map) ? rec.type : rec?.type)?.toString() ?: "string"
        String tLow = rawTp.toLowerCase()
        Object coerced = newValue
        if (tLow in ["boolean", "bool"]) {
            coerced = (newValue == true || newValue?.toString()?.trim()?.toLowerCase() in ["true", "1", "on", "yes"])
        } else if (tLow in ["integer", "int", "long"]) {
            String ns = (newValue != null ? newValue.toString().trim() : "0")
            coerced = ns.isNumber() ? Math.round(Double.parseDouble(ns)) : 0L
        } else if (tLow in ["bigdecimal", "decimal", "number", "double"]) {
            String ns = (newValue != null ? newValue.toString().trim() : "0")
            coerced = ns.isNumber() ? new BigDecimal(ns) : BigDecimal.ZERO
        } else {
            coerced = (newValue != null) ? newValue.toString() : ""
        }
        Boolean ok = setGlobalVar(canonicalName, coerced)
        if (ok == false) {
            return [success: false, error: "Hubitat rejected setting Global Variable '${canonicalName}' (check value format for type '${rawTp}')."]
        }
        infoLog("Set Global Variable '${canonicalName}' -> '${coerced}' (via ${src})")
        return [
            success     : true,
            scope       : "global",
            name        : canonicalName,
            rawType     : rawTp,
            value       : coerced,
            hubVariables: buildHubVariablesCatalog()
        ]
    } catch (Exception e) {
        return [success: false, error: "Failed to set Global Variable '${cleanNm}': ${e.message}"]
    }
}

String getHubTimeFormat() {
    String tf = ""
    try {
        tf = (location?.getTimeFormat() ?: "24").toString().trim()
    } catch (Exception ignored) {
        tf = "24"
    }
    return (tf == "12" || tf.contains("12") || tf.toLowerCase().contains("a")) ? "12" : "24"
}

String getHubTimeZoneId() {
    return (location?.timeZone?.ID ?: TimeZone.getDefault().ID ?: "UTC").toString()
}

Map mcpListFlowsSummary(Map<Long, Object> preloadedAuthMap = null, Long excludeFlowId = null, def ensureIncludedChild = null) {
    Map<Long, Object> authMap = preloadedAuthMap ?: getAuthorizedDeviceMap()
    List<Map> summaries = []
    Closure buildChildEntry = { def ch ->
        Map m = new LinkedHashMap(ch.getFlowMetadataSummary() as Map)
        List<Long> devIds = (m.referencedDeviceIds instanceof List) ? (List<Long>) m.referencedDeviceIds : []
        m.referencedDeviceNames = devIds.collect { Long dId ->
            def d = authMap[dId]
            (d ? (d.displayName ?: d.label ?: d.name) : "Device #${dId}").toString()
        }.sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) }
        m.canvasUrl = getFlowCanvasUrl(ch.id as Long)
        return m
    }
    getFlowChildAppsSorted().each { child ->
        if (excludeFlowId != null && (child.id as Long) == excludeFlowId) return
        try {
            summaries << buildChildEntry(child)
        } catch (Exception e) {
            summaries << [id: (child.id as Long), name: (child.label ?: "Flow #${child.id}"), error: e.message]
        }
    }
    if (ensureIncludedChild != null) {
        Long incId = ensureIncludedChild.id as Long
        if (incId != null && (excludeFlowId == null || incId != excludeFlowId) && !summaries.any { (it.id as Long) == incId }) {
            try {
                summaries << buildChildEntry(ensureIncludedChild)
            } catch (Exception e) {
                summaries << [id: incId, name: (ensureIncludedChild.label ?: "Flow #${incId}"), error: e.message]
            }
        }
    }
    summaries.sort { Map a, Map b ->
        nordicSortKey(a.name) <=> nordicSortKey(b.name) ?: (((a.id ?: 0L) as Long) <=> ((b.id ?: 0L) as Long))
    }
    int activeFlowCnt = summaries.count { it.paused != true } as int
    if (excludeFlowId == null && state.cachedActiveFlowCnt != activeFlowCnt) {
        state.cachedActiveFlowCnt = activeFlowCnt
    }
    return [
        success            : true,
        rev                : getFlowStateRevision(),
        accessMode         : getMcpAccessMode(),
        readOnly           : !isMcpWriteEnabled(),
        allowedOps         : getMcpAllowedOps(),
        authorizedDeviceCnt: authMap.size(),
        authorizedDeviceIds: new ArrayList<Long>(authMap.keySet()),
        flowCount          : summaries.size(),
        verboseStatusLabels : isVerboseStatusLabels(),
        singleLaneCanvasMode: isSingleLaneCanvasMode(),
        flowHistoryEnabled  : isFlowHistoryEnabled(),
        lastBackupFile     : (state.lastBackupFile ?: null),
        lastBackupAt       : (state.lastBackupAt ?: null),
        flows              : summaries
    ]
}

Map mcpReadFlow(Long flowId) {
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return [success: false, flowId: flowId, error: "Flow #${flowId} not found"]
    }
    Map payload = child.getFullFlowPayload()
    Map val = validateFlowDocument(payload.document as Map, flowId)
    payload.success = true
    payload.valid = val.valid
    payload.validationErrors = val.validationErrors
    payload.validationIssues = val.validationIssues
    return payload
}

Map mcpValidateFlowDocument(Map doc, Long selfFlowId = null) {
    Map res = validateFlowDocument(doc, selfFlowId)
    res.success = true
    return res
}

synchronized Map mcpCreateFlow(String name, Map doc, Boolean startPaused = false, Boolean skipPostSync = false, String actor = "UI", Boolean allowStarterEmptyDevices = false) {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "createFlow")
    if (denied != null) return denied
    if (state.nextFlowNum == null) state.nextFlowNum = 1
    int num = state.nextFlowNum as int
    String cleanName = (name ?: "").toString().trim()
    if (!cleanName) {
        cleanName = "Flow #${num}"
        state.nextFlowNum = num + 1
    }
    Map val = validateFlowDocument(doc, null, (allowStarterEmptyDevices == true))
    if (!val.valid) {
        warnLog("Validation failed creating flow '${cleanName}' (via ${src}): ${val.validationErrors.join('; ')}")
        return [
            success         : false,
            valid           : false,
            error           : "Flow validation failed — flow was not created.",
            validationErrors: val.validationErrors,
            validationIssues: val.validationIssues
        ]
    }
    def child = addChildApp("rcHubFlowBuilder", "Hub Flow Builder Flow", cleanName, [:])
    Map meta = child.configureFromParent(cleanName, doc, (startPaused == true), false, src, null, null, 1)
    Long newFlowId = child.id as Long
    String initSummary = src.toLowerCase().contains("import") ? "Imported (${meta.origin ?: src})" : "Initial version"
    appendFlowHistorySnapshot(newFlowId, 1, meta.name as String, child.getFlowDocument(), src, initSummary, [])
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Created Flow #${newFlowId} '${cleanName}' v1 (paused=${meta.paused}, via ${src})")
    Map summary = null
    if (!skipPostSync) {
        scheduleDeferredBackup(4)
        summary = mcpListFlowsSummary(null, null, child)
    }
    return [
        success            : true,
        valid              : true,
        flowId             : newFlowId,
        flowVersion        : (meta.flowVersion ?: 1),
        origin             : meta.origin,
        createdAt          : meta.createdAt,
        canvasUrl          : getFlowCanvasUrl(newFlowId),
        paused             : meta.paused,
        referencedDeviceIds: val.referencedDeviceIds,
        summary            : summary
    ]
}

synchronized Map mcpDuplicateFlow(Long sourceFlowId, String newName, Boolean startPaused = null, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "duplicateFlow")
    if (denied != null) return denied
    if (sourceFlowId == null || sourceFlowId <= 0L) {
        return [success: false, error: "Please select a source Flow to duplicate."]
    }
    def srcChild = findFlowChildApp(sourceFlowId)
    if (srcChild == null) {
        return [success: false, flowId: sourceFlowId, error: "Source Flow #${sourceFlowId} not found."]
    }
    String srcName = srcChild.getCleanFlowName()
    String cleanName = (newName ?: "").toString().trim()
    if (!cleanName) {
        cleanName = "${srcName} (Copy)"
    }
    Map clonedDoc = deepCopyJsonMap(srcChild.getFlowDocument())
    clonedDoc.createdAt = now()
    clonedDoc.origin = "Duplicated from ${srcName}"
    Boolean pausedFlag = (startPaused != null) ? (startPaused == true) : srcChild.isFlowPaused()
    Map res = mcpCreateFlow(cleanName, clonedDoc, pausedFlag, false, "Duplicate of '${srcName}' (${src})")
    if (res?.success == true) {
        res.sourceFlowId = sourceFlowId
        res.sourceFlowName = srcName
        res.name = cleanName
    }
    return res
}

synchronized Map mcpUpdateFlow(Long flowId, Map doc, String optionalNewName = null, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "updateFlow")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    }
    Map oldDoc = deepCopyJsonMap(child.getFlowDocument())
    Map curMeta = child.getFlowMetadataSummary(oldDoc)

    Map val = validateFlowDocument(doc, flowId)
    if (!val.valid) {
        warnLog("Validation failed updating Flow #${flowId} '${curMeta.name}' (via ${src}): ${val.validationErrors.join('; ')}")
        return [
            success         : false,
            flowId          : flowId,
            valid           : false,
            error           : "Validation failed — live running flow was NOT modified.",
            validationErrors: val.validationErrors,
            validationIssues: val.validationIssues
        ]
    }

    Boolean histOn = isFlowHistoryEnabled()
    List<Map> existingHistory = histOn ? readFlowHistoryEntries(flowId, child, false) : []
    int maxHistVer = existingHistory ? (existingHistory.collect { ((it.flowVersion ?: 1) as Number).intValue() }.max() ?: 1) : 1
    int nextVer = histOn ? (Math.max(child.resolveFlowVersion(), maxHistVer) + 1) : child.resolveFlowVersion()
    String targetName = (optionalNewName != null && optionalNewName.trim()) ? optionalNewName.trim() : (curMeta.name as String)
    String diffSummary = summarizeFlowVersionDiff(curMeta.name as String, oldDoc, targetName, doc, "Updated flow")

    Map updatedMeta = child.configureFromParent(targetName, doc, null, true, src, null, null, nextVer)
    if (histOn) {
        appendFlowHistorySnapshot(flowId, nextVer, updatedMeta.name as String, child.getFlowDocument(), src, diffSummary, existingHistory)
    }
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Updated Flow #${flowId} '${updatedMeta.name}' -> v${nextVer} (${diffSummary}, via ${src})")
    scheduleDeferredBackup(4)
    Map summary = mcpListFlowsSummary()
    return [
        success            : true,
        valid              : true,
        flowId             : flowId,
        flowVersion        : nextVer,
        changeSummary      : diffSummary,
        name               : updatedMeta.name,
        lastModifiedAt     : updatedMeta.lastModifiedAt,
        nextScheduleEpoch  : updatedMeta.nextScheduleEpoch,
        nextScheduleLabel  : updatedMeta.nextScheduleLabel,
        paused             : updatedMeta.paused,
        referencedDeviceIds: val.referencedDeviceIds,
        summary            : summary
    ]
}

synchronized Map mcpRenameFlow(Long flowId, String newName, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "renameFlow")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String clean = (newName ?: "").toString().trim()
    if (!clean) return [success: false, flowId: flowId, error: "New flow name cannot be blank."]
    String prevName = child.getCleanFlowName()
    if (clean == prevName) {
        return [success: true, flowId: flowId, name: prevName, flowVersion: child.resolveFlowVersion()]
    }
    Boolean histOn = isFlowHistoryEnabled()
    List<Map> existingHistory = histOn ? readFlowHistoryEntries(flowId, child, false) : []
    int maxHistVer = existingHistory ? (existingHistory.collect { ((it.flowVersion ?: 1) as Number).intValue() }.max() ?: 1) : 1
    int nextVer = histOn ? (Math.max(child.resolveFlowVersion(), maxHistVer) + 1) : child.resolveFlowVersion()
    Map meta = child.updateFlowNameFromParent(clean, src, nextVer)
    String renameSummary = "Renamed '${prevName}' -> '${meta.name}'"
    if (histOn) {
        appendFlowHistorySnapshot(flowId, nextVer, meta.name as String, child.getFlowDocument(), src, renameSummary, existingHistory)
    }
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Renamed Flow #${flowId} to '${meta.name}' -> v${nextVer} (via ${src})")
    scheduleDeferredBackup(4)
    return [success: true, flowId: flowId, name: meta.name, flowVersion: nextVer, changeSummary: renameSummary]
}

synchronized Map mcpSetFlowPaused(Long flowId, Boolean pauseFlag, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "setFlowPaused")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    Map meta = child.setPausedFromParent(pauseFlag == true, src)
    infoLog("${meta.paused ? 'Paused' : 'Resumed'} Flow #${flowId} '${meta.name}' (via ${src})")
    scheduleDeferredBackup(4)
    Map summary = mcpListFlowsSummary()
    return [success: true, flowId: flowId, paused: meta.paused, statusBadge: meta.statusBadge, summary: summary]
}

synchronized Map mcpSetAllFlowsPaused(Boolean pauseFlag, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "setAllFlowsPaused")
    if (denied != null) return denied
    Boolean targetPaused = (pauseFlag == true)
    int changedCnt = 0
    getFlowChildAppsSorted().each { child ->
        try {
            Boolean curPaused = (child.isFlowPaused() == true)
            if (curPaused != targetPaused) {
                child.setPausedFromParent(targetPaused, src, true)
                changedCnt++
            }
        } catch (Exception e) {
            warnLog("Failed updating pause state on Flow #${child?.id}: ${e.message}")
        }
    }
    infoLog("${targetPaused ? 'Paused' : 'Resumed'} ${changedCnt} Flow(s) via All ${targetPaused ? 'Off' : 'On'} (${src})")
    if (changedCnt > 0) {
        scheduleDeferredBackup(4)
    }
    Map summary = mcpListFlowsSummary()
    return [success: true, paused: targetPaused, updatedCount: changedCnt, summary: summary]
}

synchronized Map mcpResetFlowState(Long flowId, Boolean resetLocalVars = false, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "resetFlowState")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    Map res = child.resetFlowRuntimeState(resetLocalVars == true, src, false)
    bumpFlowStateRevision()
    infoLog("Reset runtime state on Flow #${flowId} '${res.name}' (resetLocalVars=${resetLocalVars == true}, via ${src})")
    Map summary = mcpListFlowsSummary()
    return res + [summary: summary]
}

synchronized Map mcpResetAllFlowsState(Boolean resetLocalVars = false, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "resetAllFlowsState")
    if (denied != null) return denied
    Boolean doVars = (resetLocalVars == true)
    int resetCnt = 0
    int totalWaits = 0
    int totalRepeats = 0
    int totalStays = 0
    int totalVars = 0
    getFlowChildAppsSorted().each { child ->
        try {
            Map r = child.resetFlowRuntimeState(doVars, src, true)
            resetCnt++
            totalWaits += ((r.clearedWaits ?: 0) as int)
            totalRepeats += ((r.clearedRepeats ?: 0) as int)
            totalStays += ((r.clearedStays ?: 0) as int)
            totalVars += ((r.resetVarsCount ?: 0) as int)
        } catch (Exception e) {
            warnLog("Failed resetting runtime state on Flow #${child?.id}: ${e.message}")
        }
    }
    bumpFlowStateRevision()
    infoLog("Reset All executed across ${resetCnt} Flow(s): cleared ${totalWaits} wait(s), ${totalRepeats} repeat(s), ${totalStays} stays timer(s)${doVars ? ', reset ' + totalVars + ' local variable(s)' : ''} (via ${src})")
    Map summary = mcpListFlowsSummary()
    return [
        success       : true,
        resetCount    : resetCnt,
        clearedWaits  : totalWaits,
        clearedRepeats: totalRepeats,
        clearedStays  : totalStays,
        resetVarsCount: totalVars,
        summary       : summary
    ]
}

synchronized Map mcpDeleteFlow(Long flowId, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "deleteFlow")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String deletedName = child.getCleanFlowName()
    deleteChildApp(flowId)
    deleteFlowHistoryFile(flowId)
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Deleted Flow #${flowId} '${deletedName}' (via ${src})")
    scheduleDeferredBackup(4)
    Map summary = mcpListFlowsSummary(null, flowId)
    return [success: true, deletedFlowId: flowId, deletedName: deletedName, summary: summary]
}

Map mcpGetFlowHistory(Long flowId, String actor = "UI") {
    if (!isFlowHistoryEnabled()) {
        return [success: false, flowId: flowId, historyDisabled: true, error: "Flow Version History is disabled in Flow Engine Settings."]
    }
    String src = (actor ?: "UI").toString()
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    }
    List<Map> entries = readFlowHistoryEntries(flowId, child, false)
    List<Map> newestFirst = new ArrayList<Map>(entries)
    newestFirst.sort { Map a, Map b ->
        (((b.flowVersion ?: 0) as Number).intValue() <=> ((a.flowVersion ?: 0) as Number).intValue())
    }
    if (src == "MCP" && isMcpReadLoggingEnabled()) {
        infoLog("Read version history for Flow #${flowId} '${child.getCleanFlowName()}' (${newestFirst.size()} version(s), via MCP)")
    }
    return [
        success       : true,
        flowId        : flowId,
        name          : child.getCleanFlowName(),
        currentVersion: child.resolveFlowVersion(),
        maxRetained   : MAX_FLOW_HISTORY_ENTRIES,
        versionCount  : newestFirst.size(),
        entries       : newestFirst
    ]
}

synchronized Map mcpRevertFlowVersion(Long flowId, Integer targetVersion, String actor = "UI") {
    if (!isFlowHistoryEnabled()) {
        return [success: false, flowId: flowId, historyDisabled: true, error: "Flow Version History is disabled in Flow Engine Settings."]
    }
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "revertFlowVersion")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    }
    if (targetVersion == null || targetVersion < 1) {
        return [success: false, flowId: flowId, error: "Missing or invalid targetVersion."]
    }
    List<Map> entries = readFlowHistoryEntries(flowId, child, false)
    Map targetEntry = entries.find { ((it.flowVersion ?: 0) as Number).intValue() == targetVersion.intValue() }
    if (targetEntry == null || !(targetEntry.document instanceof Map)) {
        return [success: false, flowId: flowId, error: "Version v${targetVersion} was not found in history for Flow #${flowId}."]
    }
    Map restoredDoc = deepCopyJsonMap((Map) targetEntry.document)
    restoredDoc.origin = child.resolveFlowOrigin(restoredDoc)
    Long cAt = child.resolveFlowCreatedAt(restoredDoc)
    if (cAt != null) restoredDoc.createdAt = cAt

    Map val = validateFlowDocument(restoredDoc, flowId)
    if (!val.valid) {
        warnLog("Validation failed reverting Flow #${flowId} to v${targetVersion} (via ${src}): ${val.validationErrors.join('; ')}")
        return [
            success         : false,
            flowId          : flowId,
            valid           : false,
            error           : "Cannot revert to v${targetVersion}: ${val.validationErrors.join('; ')}",
            validationErrors: val.validationErrors,
            validationIssues: val.validationIssues
        ]
    }

    int maxHistVer = entries ? (entries.collect { ((it.flowVersion ?: 1) as Number).intValue() }.max() ?: 1) : 1
    int nextVer = Math.max(child.resolveFlowVersion(), maxHistVer) + 1
    String restoredName = (targetEntry.name ?: child.getCleanFlowName()).toString().trim()
    String revSummary = "Reverted to v${targetVersion}"
    Map updatedMeta = child.configureFromParent(restoredName, restoredDoc, null, true, "Revert to v${targetVersion} (${src})", null, null, nextVer)
    appendFlowHistorySnapshot(flowId, nextVer, updatedMeta.name as String, child.getFlowDocument(), src, revSummary, entries)
    invalidateFlowLinkGraphCache()
    bumpFlowStateRevision()
    infoLog("Reverted Flow #${flowId} '${updatedMeta.name}' to v${targetVersion} -> v${nextVer} (via ${src})")
    scheduleDeferredBackup(4)
    return [
        success          : true,
        valid            : true,
        flowId           : flowId,
        revertedToVersion: targetVersion.intValue(),
        flowVersion      : nextVer,
        changeSummary    : revSummary,
        name             : updatedMeta.name,
        lastModifiedAt   : updatedMeta.lastModifiedAt,
        paused           : updatedMeta.paused,
        flow             : mcpReadFlow(flowId),
        summary          : mcpListFlowsSummary()
    ]
}

Map mcpRunFlowActions(Long flowId, Boolean bypassConditions = false, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "runFlowActions")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String flowName = child.getCleanFlowName()
    infoLog("Triggered Flow #${flowId} '${flowName}' actions (bypassConditions=${bypassConditions}, via ${src})")
    Map res = child.runFlowFromParent(bypassConditions == true, src)
    res.flowId = flowId
    return res
}

Map mcpExecuteFlowStep(Long flowId, String nodeId, Map overrideNode = null, Map overrideReq = null, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "runFlowActions")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String flowName = child.getCleanFlowName()
    infoLog("Executed step '${nodeId}' on Flow #${flowId} '${flowName}' (via ${src})")
    Map res = child.executeSingleStepFromParent(nodeId, overrideNode, overrideReq, src)
    res.flowId = flowId
    return res
}

Map mcpSimulateFlow(Long flowId, String actor = "UI", Map reqBody = null) {
    String src = (actor ?: "UI").toString()
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String op = (reqBody?.op ?: "full").toString()
    if (src == "MCP" && isMcpReadLoggingEnabled()) {
        infoLog("Simulated Flow #${flowId} '${child.getCleanFlowName()}' dry-run (${op}, via MCP)")
    } else {
        debugLog("Dry-run simulation (${op}) requested for Flow #${flowId} (via ${src})")
    }
    return (reqBody instanceof Map) ? child.simulateFlowInteractive(reqBody) : child.simulateFlowDryRun()
}

void cancelWaitsOnChildFlow(Long flowId) {
    findFlowChildApp(flowId)?.cancelPendingWaitsExternal()
}

Map buildExportBundleMap() {
    List<Map> flowsExport = []
    getFlowChildAppsSorted().each { child ->
        Map doc = child.getFlowDocument()
        Map meta = child.getFlowMetadataSummary(doc)
        flowsExport << [
            originalId         : (child.id as Long),
            name               : meta.name,
            flowVersion        : (meta.flowVersion ?: 1),
            origin             : meta.origin,
            createdAt          : meta.createdAt,
            paused             : (meta.paused == true),
            localVariableValues: child.getLocalVariablesLiveMap(doc),
            document           : doc
        ]
    }
    return [
        bundleFormat : "rcHubFlowBuilderBundle",
        bundleVersion: 1,
        exportedAt   : now(),
        hubName      : (location?.name ?: "Hubitat"),
        flowCount    : flowsExport.size(),
        flows        : flowsExport
    ]
}

Map mcpBackupAllFlowsNow(String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "backupAllFlowsNow")
    if (denied != null) return denied
    Boolean ok = backupAllFlowsToFileManager(true, src)
    return [
        success       : ok,
        lastBackupFile: state.lastBackupFile,
        lastBackupAt  : state.lastBackupAt,
        backupDates   : (state.knownBackupDates ?: [])
    ]
}

Boolean backupAllFlowsToFileManager(Boolean isManual = false, String actor = "Auto") {
    long startMs = now()
    try {
        Map bundle = buildExportBundleMap()
        String prettyJson = JsonOutput.prettyPrint(JsonOutput.toJson(bundle))
        byte[] rawBytes = prettyJson.getBytes("UTF-8")
        uploadHubFile("rc_flow_builder_flows_latest.json", rawBytes)

        TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
        String todayStr = new Date(now()).format("yyyy-MM-dd", tz)
        String gzName = "rc_flow_builder_backup_${todayStr}.json.gz"
        byte[] gzBytes = gzipCompress(rawBytes)
        if (gzBytes != null && gzBytes.length > 0) {
            uploadHubFile(gzName, gzBytes)
            List<String> knownBackups = (state.knownBackupDates instanceof List) ? new ArrayList((List) state.knownBackupDates) : []
            if (!knownBackups.contains(todayStr)) {
                knownBackups << todayStr
                knownBackups.sort()
                state.knownBackupDates = knownBackups
            }
            state.lastBackupFile = gzName
            state.lastBackupAt = now()
        }
        String summaryMsg = "Backed up ${bundle.flowCount} flow(s) to ${gzName} (${rawBytes.length}B -> ${gzBytes?.length ?: 0}B gz in ${now() - startMs}ms)"
        if (isManual == true) {
            infoLog("${summaryMsg} (via ${actor ?: 'UI'})")
        } else {
            debugLog(summaryMsg)
        }
        return true
    } catch (Exception e) {
        warnLog("${isManual ? 'Manual' : 'Automatic'} File Manager backup failed${isManual ? ' (via ' + (actor ?: 'UI') + ')' : ''}: ${e.message}")
        return false
    }
}

void clearAllBackupFiles() {
    List<String> known = (state.knownBackupDates instanceof List) ? new ArrayList((List) state.knownBackupDates) : []
    known.each { String d ->
        try {
            deleteHubFile("rc_flow_builder_backup_${d}.json.gz")
        } catch (java.nio.file.NoSuchFileException ignored) {
        } catch (Exception eDel) {
            debugLog("clearAllBackupFiles delete note for '${d}': ${eDel.message}")
        }
    }
    try {
        deleteHubFile("rc_flow_builder_flows_latest.json")
    } catch (java.nio.file.NoSuchFileException ignored) {
    } catch (Exception eLat) {
        debugLog("clearAllBackupFiles latest delete note: ${eLat.message}")
    }
    state.knownBackupDates = []
    state.lastBackupFile = null
    state.lastBackupAt = null
    infoLog("Cleared ${known.size()} backup archive date(s) from File Manager")
}

Boolean isReservedInternalHubFileName(String rawFileName) {
    String low = (rawFileName ?: "").toString().trim().toLowerCase()
    if (!low) return false
    return low.startsWith("rc_battery_") ||
           low.startsWith("rc_bulk_updater") ||
           low.startsWith("rc_device_metrics") ||
           low.startsWith("rc_flow_builder") ||
           low.startsWith("rc_hub_metrics")
}

synchronized Boolean appendTextToHubFile(String rawFileName, String textToAppend, Boolean addNewline = true) {
    String fn = (rawFileName ?: "").toString().trim()
    if (!fn || !SAFE_APPEND_FILE_PATTERN.matcher(fn).matches() || fn.contains("..") || fn == "." || isReservedInternalHubFileName(fn)) {
        warnLog("Rejected appendTextToHubFile for unsafe fileName '${fn}'")
        return false
    }
    try {
        byte[] existing = null
        try {
            existing = downloadHubFile(fn)
        } catch (java.nio.file.NoSuchFileException ignored) {
            existing = null
        } catch (Exception e) {
            debugLog("appendTextToHubFile initial read note for '${fn}': ${e.message}")
            existing = null
        }
        String prevStr = (existing != null && existing.length > 0) ? new String(existing, "UTF-8") : ""
        String suffix = (addNewline != false) ? "\n" : ""
        String combined = prevStr + (textToAppend ?: "") + suffix
        byte[] outBytes = combined.getBytes("UTF-8")
        if (outBytes.length > 1048576) {
            String tail = combined.substring(Math.max(0, combined.length() - 900000))
            int nlPos = tail.indexOf("\n")
            if (nlPos > 0 && nlPos < 2000) tail = tail.substring(nlPos + 1)
            outBytes = tail.getBytes("UTF-8")
        }
        uploadHubFile(fn, outBytes)
        return true
    } catch (Exception e) {
        warnLog("appendTextToHubFile('${fn}') failed: ${e.message}")
        return false
    }
}

void nightlyBackupHousekeeping() {
    backupAllFlowsToFileManager()
    try {
        int keepDays = Math.min(Math.max(((settings?.backupRetentionDays ?: 90) as int), 1), 3650)
        TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
        String cutoff = new Date(now() - (keepDays * 86400000L)).format("yyyy-MM-dd", tz)
        List<String> known = (state.knownBackupDates instanceof List) ? new ArrayList((List) state.knownBackupDates) : []
        List<String> retained = []
        known.each { String d ->
            if (d < cutoff) {
                try {
                    deleteHubFile("rc_flow_builder_backup_${d}.json.gz")
                } catch (java.nio.file.NoSuchFileException ignored) {
                } catch (Exception ePrune) {
                    debugLog("nightlyBackupHousekeeping prune note for '${d}': ${ePrune.message}")
                }
            } else {
                retained << d
            }
        }
        state.knownBackupDates = retained
    } catch (Exception e) {
        debugLog("nightlyBackupHousekeeping note: ${e.message}")
    }
}

byte[] gzipCompress(byte[] input) {
    if (!input || input.length == 0) return new byte[0]
    ByteArrayOutputStream baos = new ByteArrayOutputStream()
    GZIPOutputStream gzos = new GZIPOutputStream(baos)
    try {
        gzos.write(input)
        gzos.finish()
        return baos.toByteArray()
    } finally {
        try { gzos.close() } catch (Exception ignored) {}
        try { baos.close() } catch (Exception ignored) {}
    }
}

byte[] gzipDecompress(byte[] gzBytes) {
    if (!gzBytes || gzBytes.length == 0) return new byte[0]
    ByteArrayInputStream bais = new ByteArrayInputStream(gzBytes)
    GZIPInputStream gzis = new GZIPInputStream(bais)
    ByteArrayOutputStream baos = new ByteArrayOutputStream()
    try {
        byte[] buf = new byte[4096]
        int n
        while ((n = gzis.read(buf)) > 0) {
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    } finally {
        try { gzis.close() } catch (Exception ignored) {}
        try { bais.close() } catch (Exception ignored) {}
        try { baos.close() } catch (Exception ignored) {}
    }
}

String flowHistoryFileName(Long flowId) {
    return "rc_flow_builder_history_${flowId}.json.gz"
}

Map deepCopyJsonMap(Map src) {
    if (src == null) return [:]
    Object parsed = new JsonSlurper().parseText(JsonOutput.toJson(src))
    return (parsed instanceof Map) ? new LinkedHashMap((Map) parsed) : [:]
}

List<Map> readFlowHistoryEntries(Long flowId, def seedFromChild = null, Boolean persistSeed = false) {
    List<Map> entries = []
    if (flowId != null) {
        String fn = flowHistoryFileName(flowId)
        byte[] rawFile = null
        try {
            rawFile = downloadHubFile(fn)
        } catch (java.nio.file.NoSuchFileException ignored) {
            rawFile = null
        } catch (Exception e) {
            debugLog("Could not read history file ${fn}: ${e.message}")
            rawFile = null
        }
        if (rawFile != null && rawFile.length > 0) {
            try {
                boolean isGz = (rawFile.length >= 2 && rawFile[0] == (byte) 0x1f && rawFile[1] == (byte) 0x8b)
                byte[] utf8Bytes = isGz ? gzipDecompress(rawFile) : rawFile
                if (utf8Bytes != null && utf8Bytes.length > 0) {
                    Object parsed = new JsonSlurper().parseText(new String(utf8Bytes, "UTF-8"))
                    List rawList = null
                    if (parsed instanceof Map && parsed.entries instanceof List) {
                        rawList = (List) parsed.entries
                    } else if (parsed instanceof List) {
                        rawList = (List) parsed
                    }
                    if (rawList != null) {
                        rawList.each { def item ->
                            if (item instanceof Map && item.document instanceof Map) {
                                entries << new LinkedHashMap((Map) item)
                            }
                        }
                    }
                }
            } catch (Exception e) {
                warnLog("Could not parse history file ${fn}: ${e.message}")
            }
        }
    }
    if (entries.isEmpty() && seedFromChild != null) {
        try {
            Map curDoc = deepCopyJsonMap(seedFromChild.getFlowDocument())
            int curVer = seedFromChild.resolveFlowVersion()
            Long baseTs = seedFromChild.resolveLastModifiedAt(curDoc) ?: seedFromChild.resolveFlowCreatedAt(curDoc) ?: now()
            entries << [
                flowVersion  : curVer,
                savedAt      : baseTs,
                actor        : seedFromChild.resolveFlowOrigin(curDoc),
                name         : seedFromChild.getCleanFlowName(),
                changeSummary: (curVer <= 1) ? "Initial version" : "Baseline version (v${curVer})",
                document     : curDoc
            ]
            if (persistSeed && flowId != null) {
                writeFlowHistoryEntries(flowId, entries)
            }
        } catch (Exception e) {
            debugLog("History baseline seed note for Flow #${flowId}: ${e.message}")
        }
    }
    entries.sort { Map a, Map b ->
        (((a.flowVersion ?: 0) as Number).intValue() <=> ((b.flowVersion ?: 0) as Number).intValue())
    }
    return entries
}

Boolean writeFlowHistoryEntries(Long flowId, List<Map> entries) {
    if (flowId == null) return false
    try {
        List<Map> sorted = new ArrayList<Map>(entries ?: [])
        sorted.sort { Map a, Map b ->
            (((a.flowVersion ?: 0) as Number).intValue() <=> ((b.flowVersion ?: 0) as Number).intValue())
        }
        if (sorted.size() > MAX_FLOW_HISTORY_ENTRIES) {
            sorted = new ArrayList<Map>(sorted.subList(sorted.size() - MAX_FLOW_HISTORY_ENTRIES, sorted.size()))
        }
        Map wrapper = [
            format   : "rcHubFlowBuilderHistory",
            version  : 1,
            flowId   : flowId,
            updatedAt: now(),
            entries  : sorted
        ]
        byte[] rawBytes = JsonOutput.toJson(wrapper).getBytes("UTF-8")
        byte[] gzBytes = gzipCompress(rawBytes)
        if (gzBytes != null && gzBytes.length > 0) {
            uploadHubFile(flowHistoryFileName(flowId), gzBytes)
            return true
        }
    } catch (Exception e) {
        warnLog("Failed saving version history for Flow #${flowId}: ${e.message}")
    }
    return false
}

void appendFlowHistorySnapshot(Long flowId, int versionNum, String flowName, Map doc, String actor, String changeSummary, List<Map> baseEntries = null) {
    if (flowId == null || doc == null || !isFlowHistoryEnabled()) return
    List<Map> list = (baseEntries != null) ? new ArrayList<Map>(baseEntries) : readFlowHistoryEntries(flowId, null, false)
    list.removeIf { Map m -> ((m.flowVersion ?: 0) as Number).intValue() == versionNum }
    list << [
        flowVersion  : versionNum,
        savedAt      : now(),
        actor        : (actor ?: "UI").toString(),
        name         : (flowName ?: "Flow #${flowId}").toString(),
        changeSummary: (changeSummary ?: "Updated flow").toString(),
        document     : deepCopyJsonMap(doc)
    ]
    writeFlowHistoryEntries(flowId, list)
}

void deleteFlowHistoryFile(Long flowId) {
    if (flowId == null) return
    try {
        deleteHubFile(flowHistoryFileName(flowId))
    } catch (java.nio.file.NoSuchFileException ignored) {
    } catch (Exception e) {
        debugLog("deleteFlowHistoryFile note for Flow #${flowId}: ${e.message}")
    }
}

String summarizeFlowVersionDiff(String oldName, Map oldDoc, String newName, Map newDoc, String fallbackSummary = "Updated flow") {
    List<String> parts = []
    String oName = (oldName ?: "").trim()
    String nName = (newName ?: "").trim()
    if (oName && nName && oName != nName) {
        parts << "Renamed '${oName}' -> '${nName}'"
    }
    Map dOld = oldDoc ?: [:]
    Map dNew = newDoc ?: [:]
    Map<String, Map> oldNodes = [:]
    Map<String, Map> newNodes = [:]
    if (dOld.nodes instanceof List) {
        ((List) dOld.nodes).each { def n -> if (n instanceof Map && n.id != null) oldNodes[n.id.toString()] = (Map) n }
    }
    if (dNew.nodes instanceof List) {
        ((List) dNew.nodes).each { def n -> if (n instanceof Map && n.id != null) newNodes[n.id.toString()] = (Map) n }
    }
    int addedCnt = 0
    int removedCnt = 0
    int modCnt = 0
    boolean layoutMoved = false
    String singleAddedLbl = null
    String singleRemovedLbl = null
    String singleModLbl = null
    Closure stripCoords = { Map n ->
        Map cp = new LinkedHashMap(n)
        cp.remove("x")
        cp.remove("y")
        return JsonOutput.toJson(cp)
    }
    newNodes.each { String id, Map n ->
        if (!oldNodes.containsKey(id)) {
            addedCnt++
            singleAddedLbl = (n.label ?: n.type ?: id).toString()
        } else {
            Map on = oldNodes[id]
            if (stripCoords(on) != stripCoords(n)) {
                modCnt++
                singleModLbl = (n.label ?: n.type ?: id).toString()
            } else if (on.x != n.x || on.y != n.y) {
                layoutMoved = true
            }
        }
    }
    oldNodes.each { String id, Map on ->
        if (!newNodes.containsKey(id)) {
            removedCnt++
            singleRemovedLbl = (on.label ?: on.type ?: id).toString()
        }
    }
    if (addedCnt == 1 && singleAddedLbl) parts << "+1 step (${singleAddedLbl})"
    else if (addedCnt > 1) parts << "+${addedCnt} steps"

    if (removedCnt == 1 && singleRemovedLbl) parts << "-1 step (${singleRemovedLbl})"
    else if (removedCnt > 1) parts << "-${removedCnt} steps"

    if (modCnt == 1 && singleModLbl) parts << "Modified '${singleModLbl}'"
    else if (modCnt > 1) parts << "~${modCnt} steps modified"

    if (JsonOutput.toJson(dOld.requiredExpression ?: [:]) != JsonOutput.toJson(dNew.requiredExpression ?: [:])) {
        parts << "Gate updated"
    }
    if (addedCnt == 0 && removedCnt == 0 && JsonOutput.toJson(dOld.edges ?: []) != JsonOutput.toJson(dNew.edges ?: [])) {
        parts << "Connections updated"
    }
    if (dOld.retriggerMode != dNew.retriggerMode || (dOld.rebootPolicy ?: "default") != (dNew.rebootPolicy ?: "default") || JsonOutput.toJson(dOld.logging ?: []) != JsonOutput.toJson(dNew.logging ?: []) || JsonOutput.toJson(dOld.localVariables ?: []) != JsonOutput.toJson(dNew.localVariables ?: [])) {
        parts << "Settings updated"
    }
    if (parts.isEmpty() && layoutMoved) {
        parts << "Canvas layout adjusted"
    }
    return parts.isEmpty() ? fallbackSummary : parts.join(", ")
}

def handleApiStaticAsset() {
    if (!isConstantTimeTokenValid(extractProvidedOAuthToken())) {
        return render(status: 401, contentType: "text/plain; charset=utf-8", data: "Unauthorized")
    }
    String k = (params?.k ?: "").toString().trim()
    Map<String, String> immHeaders = ["Cache-Control": "private, max-age=31536000, immutable"]
    switch (k) {
        case "parent_css":
            return render(contentType: "text/css; charset=utf-8", headers: immHeaders, data: getSharedCssBlock())
        case "parent_js":
            return render(contentType: "application/javascript; charset=utf-8", headers: immHeaders, data: getParentDashboardBundleJs())
        case "config_css":
            return render(contentType: "text/css; charset=utf-8", headers: immHeaders, data: getConfigPageCssBlock())
        case "config_js":
            return render(contentType: "application/javascript; charset=utf-8", headers: immHeaders, data: getConfigPageBundleJs())
        case "child_css":
            return render(contentType: "text/css; charset=utf-8", headers: immHeaders, data: getChildFlowCssBlock())
        case "child_js":
            return render(contentType: "application/javascript; charset=utf-8", headers: immHeaders, data: getChildFlowBundleJs())
        case "canvas_css":
            return render(contentType: "text/css; charset=utf-8", headers: immHeaders, data: getCanvasCss())
        case "canvas_js":
            return render(contentType: "application/javascript; charset=utf-8", headers: immHeaders, data: getCanvasJs())
        default:
            return render(status: 404, contentType: "text/plain; charset=utf-8", data: "Not found")
    }
}

private String extractProvidedOAuthToken() {
    String qp = (params?.access_token ?: "").toString().trim()
    if (qp) return qp
    Map hdrs = (request?.headers instanceof Map) ? (Map) request.headers : [:]
    for (Map.Entry entry : hdrs.entrySet()) {
        if (entry.key != null && entry.key.toString().equalsIgnoreCase("Authorization")) {
            def rawVal = entry.value
            String hVal = (rawVal instanceof Collection)
                ? (((Collection) rawVal).find { it != null }?.toString() ?: "")
                : (rawVal?.toString() ?: "")
            hVal = hVal.trim()
            if (hVal.regionMatches(true, 0, "Bearer ", 0, 7)) {
                return hVal.substring(7).trim()
            }
        }
    }
    return ""
}

private Map requireAuthJson(String endpointName = "api") {
    if (!isConstantTimeTokenValid(extractProvidedOAuthToken())) {
        warnLog("Rejected unauthorized request to ${endpointName}")
        return [unauthorized: true]
    }
    return null
}

private String extractProvidedEditorKey(Map body = null) {
    String qp = (params?.editor_key ?: "").toString().trim()
    if (qp) return qp
    Map hdrs = (request?.headers instanceof Map) ? (Map) request.headers : [:]
    for (Map.Entry entry : hdrs.entrySet()) {
        if (entry.key != null && entry.key.toString().equalsIgnoreCase("X-Editor-Key")) {
            def rawVal = entry.value
            String hVal = (rawVal instanceof Collection)
                ? (((Collection) rawVal).find { it != null }?.toString() ?: "")
                : (rawVal?.toString() ?: "")
            hVal = hVal.trim()
            if (hVal) return hVal
        }
    }
    if (body != null && body.editor_key != null) {
        String bp = body.editor_key.toString().trim()
        if (bp) return bp
    }
    return ""
}

private def requireEditorAuthJson(String routeLabel = "api", Map preParsedBody = null) {
    if (requireAuthJson(routeLabel)) {
        return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    }
    Map bodyMap = (preParsedBody != null) ? preParsedBody : ((request?.JSON instanceof Map) ? (Map) request.JSON : null)
    if (!isConstantTimeEditorKeyValid(extractProvidedEditorKey(bodyMap))) {
        warnLog("Rejected request with missing or invalid editor_key to ${routeLabel}")
        return render(status: 403, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Forbidden: missing or invalid editor_key"}')
    }
    return null
}

private Long parseRequestFlowId(Map body = null) {
    def raw = (body != null) ? body.flowId : params.flowId
    return (raw != null && raw.toString().trim().isLong()) ? raw.toString().trim().toLong() : null
}

Map getTodaySolarHHmmMap() {
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    String dayKey = new Date().format("yyyy-MM-dd", tz)
    Object rawCached = RUNTIME_META_CACHE.get("solarHHmm")
    if (rawCached instanceof Map && ((Map) rawCached).day == dayKey) {
        return (Map) rawCached
    }
    Date sr = null
    Date ss = null
    try {
        Map sun = getSunriseAndSunset()
        sr = sun?.sunrise as Date
        ss = sun?.sunset as Date
    } catch (Exception ignored) {}
    if (sr == null) sr = location?.sunrise
    if (ss == null) ss = location?.sunset
    Map res = [
        day        : dayKey,
        sunriseHHmm: (sr != null) ? sr.format("HH:mm", tz) : null,
        sunsetHHmm : (ss != null) ? ss.format("HH:mm", tz) : null
    ]
    if (res.sunriseHHmm || res.sunsetHHmm) {
        RUNTIME_META_CACHE.put("solarHHmm", res)
    }
    return res
}

def handleApiBootstrap() {
    if (requireAuthJson("/api/bootstrap")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    long t0 = now()
    Map<Long, Object> authMap = getAuthorizedDeviceMap()
    Map summary = mcpListFlowsSummary(authMap)
    Long initialFlowId = parseRequestFlowId(null)
    if (initialFlowId == null && summary.flows instanceof List && !((List) summary.flows).isEmpty()) {
        initialFlowId = ((Map) ((List) summary.flows)[0]).id as Long
    }
    Map selectedFlow = (initialFlowId != null) ? mcpReadFlow(initialFlowId) : null
    Map solarMap = getTodaySolarHHmmMap()
    Map payload = [
        success       : true,
        appId         : (app.id as Long),
        hubName       : (location?.name ?: "Hubitat"),
        curMode       : (location?.mode ?: ""),
        hsmStatus     : (location?.hsmStatus ?: "disarmed"),
        hubTimeFormat : getHubTimeFormat(),
        hubTimeZone   : getHubTimeZoneId(),
        sunriseHHmm   : solarMap.sunriseHHmm,
        sunsetHHmm    : solarMap.sunsetHHmm,
        showLiveValues     : isShowCanvasLiveValues(),
        verboseStatusLabels : isVerboseStatusLabels(),
        singleLaneCanvasMode: isSingleLaneCanvasMode(),
        flowHistoryEnabled  : isFlowHistoryEnabled(),
        globalRebootPolicy : getGlobalRebootStatePolicy(),
        devices       : buildDeviceCatalogForUi(),
        modes         : buildModesCatalog(),
        hubVariables  : buildHubVariablesCatalog(),
        rmRules       : buildRuleMachineCatalog(),
        summary       : summary,
        activeFlow    : selectedFlow
    ]
    debugLog("Served /api/bootstrap (flowId=${initialFlowId}, flows=${summary.flowCount}, devs=${authMap.size()}) in ${now() - t0}ms")
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(payload))
}

def handleApiListFlows() {
    if (requireAuthJson("/api/flows/list")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    String clientRev = (params?.rev ?: "").toString().trim()
    Long curRev = getFlowStateRevision()
    if (clientRev && clientRev == curRev.toString()) {
        return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson([success: true, unchanged: true, rev: curRev]))
    }
    return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson(mcpListFlowsSummary()))
}

def handleApiGetFlow() {
    if (requireAuthJson("/api/flows/get")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpReadFlow(flowId)))
}

def handleApiFlowStatus() {
    if (requireAuthJson("/api/flows/status")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    String curMode = (location?.mode ?: "").toString()
    String curHsm = (location?.hsmStatus ?: "disarmed").toString()
    String statusRev = "${getFlowStateRevision()}_${curMode}_${curHsm}"
    Boolean isLite = (params?.lite?.toString() == "1")
    String clientRev = isLite ? (params?.rev ?: "").toString().trim() : ""
    if (isLite && clientRev && (clientRev == statusRev || clientRev.startsWith(statusRev + "_"))) {
        return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson([success: true, id: flowId, unchanged: true, rev: clientRev]))
    }
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return render(status: 404, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([success: false, flowId: flowId, error: "Flow #${flowId} not found"]))
    }
    Long childLastMod = child.resolveLastModifiedAt()
    String fullStatusRev = "${statusRev}_${child.resolveFlowVersion()}_${childLastMod ?: 0}"
    if (isLite) {
        if (clientRev && clientRev == fullStatusRev) {
            return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson([success: true, id: flowId, unchanged: true, rev: fullStatusRev]))
        }
        Map litePayload = [
            success          : true,
            id               : flowId,
            rev              : fullStatusRev,
            flowVersion      : child.resolveFlowVersion(),
            lastModifiedAt   : childLastMod,
            lastModifiedActor: child.resolveLastModifiedActor(),
            paused           : child.isFlowPaused(),
            lastExecSeq      : child.getLastExecSeq(),
            executionState   : child.buildExecutionStateSummary()
        ]
        return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson(litePayload))
    }
    Map statusPayload = child.getLiveStatusPayload()
    Map solarSt = getTodaySolarHHmmMap()
    statusPayload.rev = fullStatusRev
    statusPayload.hubTimeFormat = getHubTimeFormat()
    statusPayload.hubTimeZone = getHubTimeZoneId()
    statusPayload.sunriseHHmm = solarSt.sunriseHHmm
    statusPayload.sunsetHHmm = solarSt.sunsetHHmm
    statusPayload.allFlowsPaused = getAllFlowsPausedMap()
    return render(contentType: "application/json; charset=utf-8", headers: ["Cache-Control": "no-store"], data: JsonOutput.toJson(statusPayload))
}

def handleApiFlowHistory() {
    if (requireAuthJson("/api/flows/history")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    Map res = mcpGetFlowHistory(flowId, "UI")
    return render(status: (res.success == false ? 404 : 200), contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(res))
}

def handleApiRevertFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/revert", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    Integer targetVer = (body.targetVersion != null && body.targetVersion.toString().trim().isInteger())
        ? body.targetVersion.toString().trim().toInteger()
        : null
    Map res = mcpRevertFlowVersion(fId, targetVer, "UI")
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(res))
}

def handleApiValidateFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/validate", body)
    if (authErr) return authErr
    Map doc = (body.document instanceof Map) ? (Map) body.document : body
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpValidateFlowDocument(doc, fId)))
}

def handleApiCreateFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/create", body)
    if (authErr) return authErr
    String name = (body.name ?: "").toString()
    Boolean paused = (body.paused == true)
    boolean isBlankStarter = !((body?.flow instanceof Map) || (body?.document instanceof Map))
    Map doc = (body?.document instanceof Map) ? (Map) body.document : ((body?.flow instanceof Map) ? (Map) body.flow : buildStarterFlowDocument())
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpCreateFlow(name, doc, paused, false, "UI", isBlankStarter)))
}

def handleApiDuplicateFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/duplicate", body)
    if (authErr) return authErr
    Long srcId = (body.sourceFlowId != null && body.sourceFlowId.toString().trim().isLong())
        ? body.sourceFlowId.toString().trim().toLong()
        : parseRequestFlowId(body)
    String name = (body.name ?: "").toString()
    Boolean paused = (body.paused != null) ? (body.paused == true) : null
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpDuplicateFlow(srcId, name, paused, "UI")))
}

def handleApiSaveFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/save", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    Map doc = (body.document instanceof Map) ? (Map) body.document : null
    String optName = (body.name != null) ? body.name.toString() : null
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpUpdateFlow(fId, doc, optName)))
}

def handleApiRenameFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/rename", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpRenameFlow(fId, (body.name ?: "").toString())))
}

def handleApiPauseFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/pause", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpSetFlowPaused(fId, body.paused == true)))
}

def handleApiPauseAllFlows() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/pause-all", body)
    if (authErr) return authErr
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpSetAllFlowsPaused(body.paused == true, "UI")))
}

def handleApiResetFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/reset", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpResetFlowState(fId, body.resetLocalVars == true, "UI")))
}

def handleApiResetAllFlows() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/reset-all", body)
    if (authErr) return authErr
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpResetAllFlowsState(body.resetLocalVars == true, "UI")))
}

def handleApiToggleEnabled() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/toggleEnabled", body)
    if (authErr) return authErr
    Boolean hubDisabled = (app.hasProperty("disabled") && app.disabled == true)
    Boolean curEnabled = (settings?.enableEngine != false) && !hubDisabled
    Boolean nextEnabled = (body.enabled != null) ? (body.enabled == true) : !curEnabled
    app.updateSetting("enableEngine", [value: nextEnabled ? "true" : "false", type: "bool"])
    Boolean effectiveEnabled = nextEnabled && !hubDisabled
    state.lastEngineDisabled = !effectiveEnabled
    bumpFlowStateRevision()
    infoLog(effectiveEnabled
        ? "Automation Engine enabled (active Flows armed, via UI)."
        : "Automation Engine disabled (all Flow execution suspended, via UI).")
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([
        success    : true,
        enabled    : effectiveEnabled,
        paused     : !effectiveEnabled,
        hubDisabled: hubDisabled,
        summary    : mcpListFlowsSummary()
    ]))
}

def handleApiDeleteFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/delete", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpDeleteFlow(fId)))
}

def handleApiRunFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/run", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpRunFlowActions(fId, body.bypassConditions == true)))
}

def handleApiExecuteStep() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/execute-step", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    String nId = (body.nodeId ?: "").toString().trim()
    Map ovNode = (body.node instanceof Map) ? (Map) body.node : null
    Map ovReq = (body.requiredExpression instanceof Map) ? (Map) body.requiredExpression : null
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpExecuteFlowStep(fId, nId, ovNode, ovReq, "UI")))
}

def handleApiSimulateFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/flows/simulate", body)
    if (authErr) return authErr
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpSimulateFlow(fId, "UI", body)))
}

def handleApiExportBundle() {
    if (requireAuthJson("/api/backup/export")) return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"success":false,"error":"Unauthorized"}')
    infoLog("Exported Flows JSON bundle (via UI)")
    String todayStr = new Date().format("yyyy-MM-dd", location?.timeZone ?: TimeZone.getDefault())
    return render(
        contentType: "application/json; charset=utf-8",
        headers: ["Content-Disposition": "attachment; filename=\"rc_flow_builder_flows_${todayStr}.json\""],
        data: JsonOutput.prettyPrint(JsonOutput.toJson(buildExportBundleMap()))
    )
}

def handleApiBackupNow() {
    def authErr = requireEditorAuthJson("/api/backup/now")
    if (authErr) return authErr
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(mcpBackupAllFlowsNow("UI")))
}

def handleApiClearBackups() {
    def authErr = requireEditorAuthJson("/api/backup/clear")
    if (authErr) return authErr
    clearAllBackupFiles()
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([success: true]))
}

def handleApiImportBundle() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/backup/import", body)
    if (authErr) return authErr
    if (!(body.flows instanceof List)) {
        List<Map> exportedRules = normalizeHubitatExportJsonToStatusList(body)
        if (!exportedRules.isEmpty()) {
            if (exportedRules.size() > 250) {
                return render(status: 400, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([success: false, error: "Export file exceeds 250 rules limit"]))
            }
            int impCnt = 0
            int skipCnt = 0
            List<String> expErrs = []
            exportedRules.each { Map stData ->
                Map res = importSingleSourceAppToFlow("exportImportClone", stData, true, false)
                if (res.skipped == true) skipCnt++
                else if (res.success == true) impCnt++
                else expErrs << "${res.name ?: 'Exported Rule'}: ${res.error ?: 'Validation failed'}"
            }
            if (impCnt > 0) {
                backupAllFlowsToFileManager(false, "Export/Import/Clone JSON Import")
            }
            Map summary = mcpListFlowsSummary()
            infoLog("Imported ${impCnt} Flow(s) from Hubitat Export/Import/Clone JSON (${skipCnt} already imported, ${expErrs.size()} error(s), via UI)")
            return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([
                success    : expErrs.isEmpty(),
                importedCnt: impCnt,
                skippedCnt : skipCnt,
                errors     : expErrs,
                summary    : summary
            ]))
        }
    }
    List flowsIn = (body.flows instanceof List) ? (List) body.flows : []
    if (flowsIn.size() > 250) {
        return render(status: 400, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([success: false, error: "Import bundle exceeds 250 flows limit"]))
    }
    int createdCnt = 0
    List<String> errs = []
    flowsIn.eachWithIndex { def item, int idx ->
        if (!(item instanceof Map)) return
        String fName = (item.name ?: "Imported Flow #${idx + 1}").toString()
        Boolean paused = (item.paused != false)
        Map doc = (item.document instanceof Map) ? new LinkedHashMap((Map) item.document) : null
        if (doc != null) {
            String itemOrig = (item.origin ?: "").toString().trim()
            String docOrig = (doc.origin ?: "").toString().trim()
            doc.origin = (itemOrig && itemOrig != "Manually") ? itemOrig : ((docOrig && docOrig != "Manually") ? docOrig : "Import from JSON")
            doc.remove("createdAt")
            Map res = mcpCreateFlow(fName, doc, paused, true, "JSON Bundle Import")
            if (res.success == true) {
                createdCnt++
                if (item.localVariableValues instanceof Map && res.flowId != null) {
                    def newChild = findFlowChildApp(res.flowId as Long)
                    ((Map) item.localVariableValues).each { def vk, def vv ->
                        if (vk != null) newChild?.setLocalVariableFromParent(vk.toString(), vv, "JSON Bundle Import")
                    }
                }
            } else {
                errs << "${fName}: ${(res.validationErrors ?: [res.error]).join('; ')}"
            }
        }
    }
    if (createdCnt > 0) {
        backupAllFlowsToFileManager(false, "JSON Bundle Import")
    }
    Map summary = mcpListFlowsSummary()
    infoLog("Imported ${createdCnt} Flow(s) from JSON bundle (${errs.size()} error(s), via UI)")
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([
        success    : errs.isEmpty(),
        importedCnt: createdCnt,
        errors     : errs,
        summary    : summary
    ]))
}

def handleApiImportSourceFlow() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/import/source-flow", body)
    if (authErr) return authErr
    Map statusData = (body.statusData instanceof Map) ? (Map) body.statusData : null
    if (statusData == null) {
        return render(status: 400, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson([success: false, error: "Missing statusData payload."]))
    }
    Boolean skipExisting = (body.skipExisting != false)
    Boolean enableImportedFlow = (body.enableImportedFlow == true)
    String srcType = (body.sourceType ?: "").toString()
    Map result = importSingleSourceAppToFlow(srcType, statusData, skipExisting, enableImportedFlow)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(result))
}

def handleApiAnalyzeSourceFlows() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/import/source-flows/analyze", body)
    if (authErr) return authErr
    List items = (body.items instanceof List) ? (List) body.items : []
    String srcType = (body.sourceType ?: "").toString()
    Map result = analyzeSourceAppsBatch(srcType, items)
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(result))
}

def handleApiParseExportJson() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/import/export-json/parse", body)
    if (authErr) return authErr
    Map result = parseHubitatExportJsonCandidates(body)
    return render(status: (result.success == true ? 200 : 400), contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(result))
}

def handleApiSetVariable() {
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    def authErr = requireEditorAuthJson("/api/variables/set", body)
    if (authErr) return authErr
    String scope = (body.scope ?: "local").toString()
    String varName = (body.name ?: body.varName ?: "").toString()
    Long fId = parseRequestFlowId(body)
    Map res = mcpSetVariable(scope, varName, body.value, fId, "UI")
    return render(contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(res))
}

Map buildStarterFlowDocument() {
    return [
        version           : 1,
        origin            : "Manually",
        retriggerMode     : "restart",
        rebootPolicy      : "default",
        logging           : ["triggers", "actions"],
        requiredExpression: [
            enabled             : false,
            operator            : "all",
            cancelPendingOnFalse: false,
            conditions          : []
        ],
        nodes             : [
            [
                id    : "trig_1",
                kind  : "trigger",
                type  : "motion",
                label : "Motion Active",
                config: [deviceIds: [], event: "active"]
            ],
            [
                id    : "act_1",
                kind  : "action",
                type  : "turnOn",
                label : "Turn On",
                config: [deviceIds: []]
            ]
        ],
        edges             : [
            [from: "trig_1", to: "act_1", port: "next"]
        ]
    ]
}

String escapeHtml(String s) {
    if (!s) return ""
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
}

#include rcHubFlowBuilder.HubFlowBuilderCanvas
#include rcHubFlowBuilder.HubFlowBuilderCanvasHistory
#include rcHubFlowBuilder.HubFlowBuilderCanvasInspector
#include rcHubFlowBuilder.HubFlowBuilderCanvasRenderer
#include rcHubFlowBuilder.HubFlowBuilderCanvasSimulator
#include rcHubFlowBuilder.HubFlowBuilderImporter
#include rcHubFlowBuilder.HubFlowBuilderImporterBasicRules
#include rcHubFlowBuilder.HubFlowBuilderImporterButtonLighting
#include rcHubFlowBuilder.HubFlowBuilderImporterCommunityScenes
#include rcHubFlowBuilder.HubFlowBuilderImporterExtendedA
#include rcHubFlowBuilder.HubFlowBuilderImporterExtendedB
#include rcHubFlowBuilder.HubFlowBuilderImporterExtendedC
#include rcHubFlowBuilder.HubFlowBuilderImporterModeThermostat
#include rcHubFlowBuilder.HubFlowBuilderImporterOtherSources
#include rcHubFlowBuilder.HubFlowBuilderImporterRuleMachine
#include rcHubFlowBuilder.HubFlowBuilderMCP
#include rcHubFlowBuilder.HubFlowBuilderUI
#include rcHubFlowBuilder.HubFlowBuilderUIImport
