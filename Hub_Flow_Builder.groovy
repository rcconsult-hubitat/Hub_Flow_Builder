import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field
import hubitat.helper.RMUtils
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Field static ConcurrentHashMap<String, String> STATIC_ASSET_CACHE = new ConcurrentHashMap<String, String>()
@Field static final String HFB_STATIC_VERSION = "hfb89"
@Field static final int MAX_FLOW_HISTORY_ENTRIES = 30
@Field static final java.util.regex.Pattern LIB_MARKER_PATTERN = ~/ \/\/ library marker [A-Za-z0-9_.:-]+, line \d+/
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
    "acceleration", "alarm", "battery", "button", "carbonDioxide", "carbonMonoxide", "contact", "door", "energy",
    "gas", "hsmAlert", "hsmStatus", "humidity", "illuminance", "level", "lock", "motion", "periodic",
    "position", "power", "presence", "shock", "smoke", "sound", "sunriseSunset",
    "switch", "systemMode", "systemStart", "tamper", "temperature", "thermostatMode", "thermostatOperatingState",
    "timeOfDay", "valve", "variable", "water", "windowShade"
] as Set
@Field static final Set<String> VALID_CONDITION_TYPES = [
    "acceleration", "alarm", "battery", "button", "carbonDioxide", "carbonMonoxide", "contact", "daysOfWeek",
    "deviceActivity", "door", "energy", "gas", "hsmAlert", "hsmStatus", "humidity", "illuminance", "level",
    "lock", "motion", "position", "power", "presence", "shock", "smoke", "sound",
    "switch", "systemMode", "tamper", "temperature", "thermostatMode", "thermostatOperatingState",
    "timeBetween", "valve", "variable", "water", "windowShade"
] as Set
@Field static final Set<String> VALID_WAIT_TYPES = [
    "delay", "waitForConditions", "waitUntilTime"
] as Set
@Field static final Set<String> VALID_ACTION_TYPES = [
    "adjustColorTemperature", "adjustLevel", "appendToFile", "cancelPendingWaits", "captureDevices", "closeShade", "controlGarageDoor",
    "controlPlayer", "controlSiren", "controlThermostat", "controlValve", "customCommand",
    "httpRequest", "lock", "logMessage", "mirrorDevices", "openShade",
    "pingHost", "playChime", "pushButton", "repeatAction", "restoreDevices", "runFlow",
    "sendNotification", "setCircadianCT", "setColor", "setColorTemperature", "setFanSpeed", "setHsm",
    "setLevel", "setLightEffect", "setMode", "setShadePosition", "setVariable", "setVolume", "speak",
    "startLevelChange", "stopLevelChange", "syncThermostatSensors", "toggle", "turnOff", "turnOn", "unlock"
] as Set
@Field static final Set<String> VALID_HSM_OPERATIONS = [
    "armAway", "armHome", "armNight", "armRules", "cancelAlerts", "disarm", "disarmAll", "disarmRules"
] as Set

definition(
    name: "Hub Flow Builder",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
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
    path("/api/flows/save") { action: [POST: "handleApiSaveFlow"] }
    path("/api/flows/rename") { action: [POST: "handleApiRenameFlow"] }
    path("/api/flows/pause") { action: [POST: "handleApiPauseFlow"] }
    path("/api/flows/pause-all") { action: [POST: "handleApiPauseAllFlows"] }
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
    path("/api/variables/set") { action: [POST: "handleApiSetVariable"] }
}

Boolean isDebugEnabled() {
    return (settings?.enableDebug == true)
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
    ensureStaticPrewarmScheduled()
    return (settings?.enableEngine == false) || (app.hasProperty("disabled") && app.disabled == true)
}

Boolean isShowCanvasLiveValues() {
    return (settings?.showCanvasLiveValues != false)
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

void infoLog(String msg) {
    log.info "[Hub Flow Builder] ${msg}"
}

void warnLog(String msg) {
    log.warn "[Hub Flow Builder] ${msg}"
}

void debugLog(String msg) {
    if (isDebugEnabled()) {
        log.debug "[Hub Flow Builder] ${msg}"
    }
}

void logsOff() {
    app.updateSetting("enableDebug", [value: "false", type: "bool"])
    infoLog("Debug logging automatically disabled after 30 minutes.")
}

String stripLibraryMarkers(String s) {
    return s ? LIB_MARKER_PATTERN.matcher(s).replaceAll("") : ""
}

String getCachedStaticString(String cacheKey, Closure<String> generator) {
    String versionedKey = "${cacheKey}_${HFB_STATIC_VERSION}"
    String cached = STATIC_ASSET_CACHE.get(versionedKey)
    if (cached != null) return cached
    String val = stripLibraryMarkers(generator.call() ?: "")
    String prefix = "${cacheKey}_"
    STATIC_ASSET_CACHE.keySet().removeIf { String k -> k != null && k.startsWith(prefix) && k != versionedKey }
    STATIC_ASSET_CACHE.put(versionedKey, val)
    return val
}

Boolean isStaticCacheWarm() {
    return STATIC_ASSET_CACHE.containsKey("parentDashboardBundleJs_${HFB_STATIC_VERSION}") &&
           STATIC_ASSET_CACHE.containsKey("canvasJs_v7_${HFB_STATIC_VERSION}") &&
           STATIC_ASSET_CACHE.containsKey("configPageBundleJs_${HFB_STATIC_VERSION}") &&
           STATIC_ASSET_CACHE.containsKey("childFlowBundleJs_${HFB_STATIC_VERSION}")
}

void scheduleStaticPrewarm(int delaySec = 1) {
    STATIC_ASSET_CACHE.put("__prewarm_queued_${HFB_STATIC_VERSION}", "1")
    runIn(Math.max(delaySec, 1), "prewarmStaticCaches", [overwrite: true])
}

void ensureStaticPrewarmScheduled() {
    if (!isStaticCacheWarm() && STATIC_ASSET_CACHE.putIfAbsent("__prewarm_queued_${HFB_STATIC_VERSION}", "1") == null) {
        try {
            runIn(1, "prewarmStaticCaches", [overwrite: true])
        } catch (Exception ignored) {
            STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
        }
    }
}

void prewarmStaticCaches() {
    try {
        getCriticalAntiFoucCss()
        getSharedCssBlock()
        getSharedJsPrelude()
        renderImportRulesAccordionHtml()
        getParentDashboardBundleJs()
        getConfigPageCssBlock()
        getConfigPageBundleJs()
        getChildFlowCssBlock()
        getChildFlowBundleJs()
        renderInlineRetentionValidation()
        getCanvasCss()
        getCanvasJs()
        def chList = getFlowChildAppsSorted()
        if (chList) {
            chList[0]?.prewarmChildFlowCache()
        }
        debugLog("Background static cache & Child Flow class prewarm completed.")
    } catch (Exception e) {
        STATIC_ASSET_CACHE.remove("__prewarm_queued_${HFB_STATIC_VERSION}")
        debugLog("Static cache prewarm skipped: ${e.message}")
    }
}

String safeInlineJson(def obj) {
    return JsonOutput.toJson(obj)
        .replace("</script>", "<\\/script>")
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

Boolean ensureAccessToken() {
    if (state.accessToken) return true
    try {
        createAccessToken()
        return (state.accessToken != null)
    } catch (Exception e) {
        debugLog("OAuth token not yet enabled: ${e.message}")
        return false
    }
}

String getStaticBundleVersion() {
    return HFB_STATIC_VERSION
}

String getStaticAssetApiUrl(String key) {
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
    try {
        String base = getFullLocalApiServerUrl()
        if (base) return "${base}/mcp"
    } catch (Exception ignored) {}
    String hubIp = (location?.hub?.localIP ?: "127.0.0.1").toString()
    return "http://${hubIp}/apps/api/${app.id}/mcp"
}

void ensureInitialInstallDefaults() {
    if (!state.initialDefaultsSeeded) {
        state.initialDefaultsSeeded = true
        try {
            if (settings?.enableEngine == null) app.updateSetting("enableEngine", [type: "bool", value: true])
            if (settings?.backupRetentionDays == null) app.updateSetting("backupRetentionDays", [type: "number", value: 90L])
            if (settings?.enableMcpServer == null) app.updateSetting("enableMcpServer", [type: "bool", value: false])
            if (settings?.allowMcpWriteOps == null) app.updateSetting("allowMcpWriteOps", [type: "bool", value: false])
            if (settings?.logMcpReadOps == null) app.updateSetting("logMcpReadOps", [type: "bool", value: false])
        } catch (Exception e) {
            debugLog("ensureInitialInstallDefaults error: ${e.message}")
        }
    }
    if (settings?.allowMcpWriteOps == null) {
        try { app.updateSetting("allowMcpWriteOps", [type: "bool", value: false]) } catch (Exception ignored) {}
    }
    ensureStaticPrewarmScheduled()
}

void installed() {
    state.isInstalled = true
    ensureInitialInstallDefaults()
    state.lastEngineDisabled = isEngineDisabled()
    state.lastMcpServerEnabled = isMcpServerEnabled()
    state.lastMcpWriteEnabled = isMcpWriteEnabled()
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

    ensureAccessToken()
    unschedule()
    unsubscribe()
    initialize()
}

void uninstalled() {
}

void initialize() {
    STATIC_ASSET_CACHE.clear()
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
            createAccessToken()
            log.info "[Hub Flow Builder] OAuth access token regenerated."
        } catch (Exception e) {
            log.error "[Hub Flow Builder] Failed to regenerate OAuth token: ${e.message}"
        }
    }
}

void notifyChildFlowRemoved(Long childId) {
    deleteFlowHistoryFile(childId)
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
            infoLog("Auto-created virtual child device '${cleanLbl}' (${driverName}, #${created.id}) for imported Flow")
        }
        return created
    } catch (Exception e) {
        warnLog("Could not auto-create virtual device '${cleanLbl}' (${driverName}): ${e.message}")
        return null
    }
}

List<Map> buildDeviceCatalogForUi() {
    List<Map> list = []
    getAuthorizedDeviceMap().each { Long id, def dev ->
        List<String> caps = []
        List<String> cmds = []
        Map<String, Object> curAttrs = [:]
        try { caps = dev.capabilities?.collect { it.name.toString() } ?: [] } catch (Exception ignored) {}
        try { cmds = dev.supportedCommands?.collect { it.name.toString() }?.unique() ?: [] } catch (Exception ignored) {}
        try {
            [
                "acceleration", "alarm", "battery", "carbonMonoxide", "colorMode", "colorTemperature",
                "contact", "coolingSetpoint", "door", "doubleTapped", "energy", "heatingSetpoint",
                "held", "hue", "humidity", "illuminance", "level", "lock", "motion", "position",
                "power", "presence", "pushed", "released", "saturation", "shock", "smoke", "sound",
                "speed", "switch", "temperature", "thermostatFanMode", "thermostatMode",
                "thermostatOperatingState", "valve", "volume", "water", "windowShade"
            ].each { String a ->
                def v = dev.currentValue(a)
                if (v != null) curAttrs[a] = v
            }
        } catch (Exception ignored) {}

        list << [
            id          : id,
            name        : (dev.displayName ?: dev.label ?: dev.name ?: "Device #${id}").toString(),
            room        : (dev.roomName ?: "").toString(),
            capabilities: caps,
            commands    : cmds,
            attributes  : curAttrs
        ]
    }
    list.sort { a, b -> (a.name as String).toLowerCase() <=> (b.name as String).toLowerCase() }
    return list
}

List<Map> buildModesCatalog() {
    List<Map> modes = []
    try {
        location?.modes?.each { m ->
            modes << [id: (m.id as Long), name: m.name.toString()]
        }
    } catch (Exception ignored) {}
    modes.sort { Map a, Map b ->
        (a.name as String).toLowerCase() <=> (b.name as String).toLowerCase() ?: ((a.id as Long) <=> (b.id as Long))
    }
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
    vars.sort { Map a, Map b -> (a.name as String).toLowerCase() <=> (b.name as String).toLowerCase() }
    return vars
}

List<Map> buildRuleMachineCatalog() {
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
        } catch (Exception ignored) {}
    }
    out.sort { Map a, Map b ->
        (a.name as String).toLowerCase() <=> (b.name as String).toLowerCase() ?: ((a.id as Long) <=> (b.id as Long))
    }
    return out
}

Map validateFlowDocument(Map doc, Long selfFlowId = null) {
    List<String> errors = []
    List<Map> issues = []
    Set<Long> referencedDevices = new LinkedHashSet<Long>()
    Map<Long, Object> authDevs = getAuthorizedDeviceMap()
    Set<Long> validModeIds = buildModesCatalog().collect { it.id as Long } as Set
    Set<String> validHubVars = buildHubVariablesCatalog().collect { (it.name as String).toLowerCase() } as Set
    Set<String> validLocalVars = new HashSet<String>()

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
            if (!allowEmpty) addIssue(ownerId, fieldName, "Node '${ownerId}' requires at least one device in '${fieldName}'.")
            return
        }
        Set<Long> seen = new HashSet<Long>()
        ((Collection) rawIds).each { item ->
            if (item == null || !item.toString().trim().isLong()) {
                addIssue(ownerId, fieldName, "Node '${ownerId}' has non-numeric device ID '${item}'.")
                return
            }
            Long dId = item.toString().trim().toLong()
            if (seen.contains(dId)) {
                addIssue(ownerId, fieldName, "Node '${ownerId}' lists duplicate device ID ${dId}.")
            }
            seen.add(dId)
            referencedDevices.add(dId)
            if (!authDevs.containsKey(dId)) {
                addIssue(ownerId, fieldName, "Device ID ${dId} was not found in Hub Flow Builder's synced hub device pool (open Hub Flow Builder once if this device was just paired).")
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
            if (!VALID_TRIGGER_TYPES.contains(type)) {
                addIssue(nId, "type", "Trigger '${nId}' has unsupported type '${type}'.")
            } else if (BINARY_DEVICE_TYPES.contains(type) || NUMERIC_DEVICE_TYPES.contains(type) || type == "button") {
                validateDevList(nId, "deviceIds", cfg.deviceIds, false)
                if (type in ["switch", "level"] && cfg.eventType != null && cfg.eventType.toString().trim() != "") {
                    String evTp = cfg.eventType.toString().trim().toLowerCase()
                    if (!(evTp in ["any", "physical", "digital"])) {
                        addIssue(nId, "eventType", "Trigger '${nId}' eventType must be 'any', 'physical', or 'digital'.")
                    }
                }
            } else if (type == "timeOfDay") {
                String tVar = (cfg.timeVariable ?: "").toString().trim()
                if (cfg.timeSource?.toString() == "variable" || tVar != "") {
                    validateVarExists(nId, "timeVariable", "global", tVar)
                }
            } else if (type == "periodic") {
                String cronEx = (cfg.cronExpression ?: "").toString().trim()
                if (!cronEx) {
                    String u = (cfg.everyUnit ?: "minutes").toString().trim().toLowerCase()
                    if (!(u in ["seconds", "minutes", "hours", "days"])) {
                        addIssue(nId, "everyUnit", "Trigger '${nId}' periodic everyUnit must be seconds, minutes, hours, or days.")
                    }
                    int ev = (cfg.everyValue != null && cfg.everyValue.toString().trim().isInteger()) ? cfg.everyValue.toString().trim().toInteger() : 0
                    if (ev < 1) {
                        addIssue(nId, "everyValue", "Trigger '${nId}' periodic everyValue must be >= 1.")
                    }
                }
            } else if (type == "systemMode") {
                boolean hasIds = (cfg.modeIds instanceof List && !((List) cfg.modeIds).isEmpty())
                boolean hasNames = (cfg.modes instanceof List && !((List) cfg.modes).isEmpty())
                if (!hasIds && !hasNames) addIssue(nId, "modeIds", "Trigger '${nId}' systemMode requires modeIds or modes.")
            } else if (type == "hsmStatus") {
                boolean hasStatuses = (cfg.statuses instanceof List && !((List) cfg.statuses).isEmpty()) || (cfg.status != null && cfg.status.toString().trim() != "")
                if (!hasStatuses) addIssue(nId, "statuses", "Trigger '${nId}' hsmStatus requires statuses or status.")
            } else if (type == "hsmAlert") {
                boolean hasAlerts = (cfg.alerts instanceof List && !((List) cfg.alerts).isEmpty()) || (cfg.alert != null && cfg.alert.toString().trim() != "")
                if (!hasAlerts) addIssue(nId, "alerts", "Trigger '${nId}' hsmAlert requires alerts or alert.")
            } else if (type == "variable") {
                validateVarExists(nId, "varName", "global", cfg.varName)
                if (cfg.compareSource == "variable") {
                    validateVarExists(nId, "compareVarName", cfg.compareScope ?: "local", cfg.compareVarName)
                } else if (cfg.compareSource == "device") {
                    validateDevList(nId, "compareDeviceId", cfg.compareDeviceId != null ? [cfg.compareDeviceId] : [], false)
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
            } else if (type == "waitUntilTime") {
                String wRef = (cfg.timeType ?: "clock").toString().trim().toLowerCase()
                if (!(wRef in ["clock", "sunrise", "sunset", "variable"])) {
                    addIssue(nId, "timeType", "Wait '${nId}' timeType must be clock, sunrise, sunset, or variable.")
                } else if (wRef == "variable" || (cfg.timeVariable ?: "").toString().trim() != "") {
                    validateVarExists(nId, "timeVariable", "global", cfg.timeVariable)
                }
            }
        } else if (kind == "action") {
            if (!VALID_ACTION_TYPES.contains(type)) {
                addIssue(nId, "type", "Action '${nId}' has unsupported type '${type}'.")
            } else if (!(type in ["appendToFile", "cancelPendingWaits", "httpRequest", "logMessage", "pingHost", "repeatAction", "runFlow", "setHsm", "setMode", "setVariable"])) {
                validateDevList(nId, "deviceIds", cfg.deviceIds, false)
                if (type == "customCommand" && !(cfg.command ?: "").toString().trim()) {
                    addIssue(nId, "command", "customCommand '${nId}' requires a non-blank 'command' name.")
                } else if (type == "mirrorDevices" && cfg.sourceDeviceId != null && cfg.sourceDeviceId.toString().trim() != "") {
                    validateDevList(nId, "sourceDeviceId", [cfg.sourceDeviceId], false)
                } else if (type == "syncThermostatSensors") {
                    validateDevList(nId, "sensorDeviceIds", cfg.sensorDeviceIds, false)
                    if (cfg.wrapperDeviceId != null && cfg.wrapperDeviceId.toString().trim() != "") {
                        validateDevList(nId, "wrapperDeviceId", [cfg.wrapperDeviceId], false)
                    }
                }
            } else if (type == "pingHost") {
                String ph = (cfg.host ?: "").toString().trim()
                if (!ph || !SAFE_PING_HOST_PATTERN.matcher(ph).matches()) {
                    addIssue(nId, "host", "pingHost '${nId}' requires a valid IP address or hostname.")
                }
                if ((cfg.resultVar ?: "").toString().trim() != "") {
                    validateVarExists(nId, "resultVar", cfg.resultScope ?: "local", cfg.resultVar)
                }
            } else if (type == "appendToFile") {
                String fn = (cfg.fileName ?: "").toString().trim()
                if (!fn) {
                    addIssue(nId, "fileName", "appendToFile '${nId}' requires a non-blank 'fileName'.")
                } else if (!SAFE_APPEND_FILE_PATTERN.matcher(fn).matches() || fn.contains("..") || fn == "." || fn.toLowerCase().startsWith("rc_flow_builder")) {
                    addIssue(nId, "fileName", "appendToFile '${nId}' fileName '${fn}' must be a plain Hubitat local file name and cannot target internal rc_flow_builder files.")
                }
                if (!(cfg.message ?: cfg.text ?: "").toString().trim()) {
                    addIssue(nId, "message", "appendToFile '${nId}' requires a non-blank 'message'.")
                }
            } else if (type == "httpRequest") {
                String u = (cfg.url ?: "").toString().trim().toLowerCase()
                if (!(u.startsWith("http://") || u.startsWith("https://"))) {
                    addIssue(nId, "url", "httpRequest '${nId}' requires a valid http:// or https:// 'url'.")
                }
            } else if (type == "logMessage") {
                if (!(cfg.message ?: "").toString().trim()) {
                    addIssue(nId, "message", "logMessage '${nId}' requires a non-blank 'message'.")
                }
            } else if (type == "setHsm") {
                String op = (cfg.operation ?: "").toString()
                if (!VALID_HSM_OPERATIONS.contains(op)) {
                    addIssue(nId, "operation", "setHsm '${nId}' requires valid operation (${VALID_HSM_OPERATIONS.join(', ')}).")
                }
            } else if (type == "setVariable") {
                validateVarExists(nId, "varName", cfg.scope ?: "local", cfg.varName)
                String vOp = (cfg.operation ?: "set").toString()
                if (!(vOp in ["set", "toggle", "add", "subtract", "fromVariable", "fromDevice"])) {
                    addIssue(nId, "operation", "setVariable '${nId}' has unsupported operation '${vOp}'.")
                } else if (vOp == "fromVariable") {
                    validateVarExists(nId, "sourceVarName", cfg.sourceScope ?: "local", cfg.sourceVarName)
                } else if (vOp == "fromDevice") {
                    validateDevList(nId, "sourceDeviceId", cfg.sourceDeviceId != null ? [cfg.sourceDeviceId] : [], false)
                }
            } else if (type == "repeatAction") {
                boolean hasLoopEdges = (doc.edges instanceof List) && ((List) doc.edges).any { def eo ->
                    eo instanceof Map && eo.from?.toString() == nId && eo.port?.toString() == "loop"
                }
                if (hasLoopEdges || cfg.useLoopPort == true) {
                    if (cfg.action instanceof Map && cfg.action.type) {
                        Map innerCfg = (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:]
                        if (innerCfg.deviceIds != null) validateDevList("${nId}_inner", "deviceIds", innerCfg.deviceIds, true)
                    }
                } else if (cfg.actions instanceof List && !((List) cfg.actions).isEmpty()) {
                    ((List) cfg.actions).eachWithIndex { def actObj, int aIdx ->
                        if (!(actObj instanceof Map) || !VALID_ACTION_TYPES.contains(actObj.type?.toString()) || actObj.type == "repeatAction") {
                            addIssue(nId, "actions[${aIdx}]", "repeatAction '${nId}' inner action #${aIdx + 1} must be a valid non-nested action.")
                        } else {
                            Map innerCfg = (actObj.config instanceof Map) ? (Map) actObj.config : [:]
                            if (innerCfg.deviceIds != null) validateDevList("${nId}_inner_${aIdx}", "deviceIds", innerCfg.deviceIds, false)
                        }
                    }
                } else if (!(cfg.action instanceof Map) || !VALID_ACTION_TYPES.contains(cfg.action.type?.toString()) || cfg.action.type == "repeatAction") {
                    addIssue(nId, "action", "repeatAction '${nId}' must contain a valid non-nested inner action or connect a 'loop' branch.")
                } else {
                    Map innerCfg = (cfg.action.config instanceof Map) ? (Map) cfg.action.config : [:]
                    if (innerCfg.deviceIds != null) validateDevList("${nId}_inner", "deviceIds", innerCfg.deviceIds, false)
                }
                if (cfg.stopWhen instanceof Map) {
                    validateConditionGroup("${nId}_stopWhen", (Map) cfg.stopWhen, 0)
                }
            } else if (type == "runFlow") {
                String tType = (cfg.targetType ?: "flow").toString()
                String rOp = (cfg.operation ?: "run").toString()
                Long tId = (cfg.targetFlowId != null && cfg.targetFlowId.toString().isLong()) ? cfg.targetFlowId.toString().toLong() : null
                if (tId == null || tId <= 0L) addIssue(nId, "targetFlowId", "runFlow '${nId}' requires a positive targetFlowId.")
                if (tType == "flow" && rOp == "run" && selfFlowId != null && tId == selfFlowId) {
                    addIssue(nId, "targetFlowId", "runFlow '${nId}' cannot run its own flow (#${selfFlowId}).")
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
        String na = stripHtmlBadge((a.label ?: "").toString()).toLowerCase()
        String nb = stripHtmlBadge((b.label ?: "").toString()).toLowerCase()
        na <=> nb ?: ((a.id as Long) <=> (b.id as Long))
    }
    return children
}

def findFlowChildApp(Long flowId) {
    if (flowId == null) return null
    return getChildApps()?.find { it != null && (it.id as Long) == flowId }
}

List<Map> getLinkedFlowsForChild(Long selfFlowId, List<Map> outgoingLinks = []) {
    List<Map> entries = []
    Set<String> seenKeys = new HashSet<String>()
    List children = getFlowChildAppsSorted()
    Map<Long, String> flowNameById = [:]
    children.each { ch ->
        try {
            flowNameById[ch.id as Long] = ch.getCleanFlowName()?.toString() ?: "Flow #${ch.id}"
        } catch (Exception ignored) {
            flowNameById[ch.id as Long] = stripHtmlBadge((ch.label ?: "Flow #${ch.id}").toString())
        }
    }
    Map<Long, String> rmNameById = [:]
    try {
        buildRuleMachineCatalog().each { Map rm ->
            if (rm.id != null) rmNameById[rm.id as Long] = (rm.name ?: "RM Rule #${rm.id}").toString()
        }
    } catch (Exception ignored) {}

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
        children.each { ch ->
            Long cid = ch.id as Long
            if (cid == selfFlowId) return
            try {
                Map meta = ch.getFlowMetadataSummary()
                List outList = (meta?.outgoingFlowLinks instanceof List) ? (List) meta.outgoingFlowLinks : []
                outList.each { def lkObj ->
                    if (!(lkObj instanceof Map)) return
                    Map lk = (Map) lkObj
                    String tType = (lk.targetType ?: "flow").toString()
                    Long tid = (lk.targetFlowId != null && lk.targetFlowId.toString().isLong()) ? lk.targetFlowId.toString().toLong() : null
                    if (tType == "flow" && tid == selfFlowId) {
                        String op = (lk.operation ?: "run").toString()
                        String verb = inVerb[op] ?: "Called by"
                        String key = "in:${cid}:${op}"
                        if (!seenKeys.contains(key)) {
                            seenKeys.add(key)
                            String srcNm = flowNameById[cid] ?: "Flow #${cid}"
                            entries << [id: cid, targetType: "flow", label: "${verb}: ${srcNm}"]
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    entries.sort { Map a, Map b ->
        ((a.label ?: "") as String).toLowerCase() <=> ((b.label ?: "") as String).toLowerCase() ?: (((a.id ?: 0L) as Long) <=> ((b.id ?: 0L) as Long))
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
        originValues         : ["Created via MCP", "Import from <32 supported Hubitat built-in/community rule sources>", "Import from JSON", "Manually"],
        loggingCategories    : ["actions", "events", "triggers"],
        localVariablesSchema : [name: "string", type: "boolean|number|string", initialValue: "any"],
        variableScopes       : ["global", "local"],
        setVariableOperations: ["add", "fromDevice", "fromVariable", "set", "subtract", "toggle"],
        requiredExpression   : [enabled: "boolean", operator: "all|any", cancelPendingOnFalse: "boolean", conditions: "Condition[]"],
        nodeKinds            : ["action", "decision", "merge", "trigger", "wait"],
        triggerTypes         : new ArrayList<String>(VALID_TRIGGER_TYPES).sort { a, b -> a.toLowerCase() <=> b.toLowerCase() },
        conditionTypes       : new ArrayList<String>(VALID_CONDITION_TYPES).sort { a, b -> a.toLowerCase() <=> b.toLowerCase() },
        waitTypes            : new ArrayList<String>(VALID_WAIT_TYPES).sort { a, b -> a.toLowerCase() <=> b.toLowerCase() },
        actionTypes          : new ArrayList<String>(VALID_ACTION_TYPES).sort { a, b -> a.toLowerCase() <=> b.toLowerCase() }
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

Map mcpListFlowsSummary(Map<Long, Object> preloadedAuthMap = null, Long excludeFlowId = null, def ensureIncludedChild = null) {
    Map<Long, Object> authMap = preloadedAuthMap ?: getAuthorizedDeviceMap()
    List<Map> summaries = []
    Closure buildChildEntry = { def ch ->
        Map m = new LinkedHashMap(ch.getFlowMetadataSummary() as Map)
        List<Long> devIds = (m.referencedDeviceIds instanceof List) ? (List<Long>) m.referencedDeviceIds : []
        m.referencedDeviceNames = devIds.collect { Long dId ->
            def d = authMap[dId]
            (d ? (d.displayName ?: d.label ?: d.name) : "Device #${dId}").toString()
        }.sort { String a, String b -> a.toLowerCase() <=> b.toLowerCase() }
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
        ((a.name ?: "") as String).toLowerCase() <=> ((b.name ?: "") as String).toLowerCase() ?: (((a.id ?: 0L) as Long) <=> ((b.id ?: 0L) as Long))
    }
    int activeFlowCnt = summaries.count { it.paused != true } as int
    if (excludeFlowId == null && state.cachedActiveFlowCnt != activeFlowCnt) {
        state.cachedActiveFlowCnt = activeFlowCnt
    }
    return [
        success            : true,
        accessMode         : getMcpAccessMode(),
        readOnly           : !isMcpWriteEnabled(),
        allowedOps         : getMcpAllowedOps(),
        authorizedDeviceCnt: authMap.size(),
        authorizedDeviceIds: new ArrayList<Long>(authMap.keySet()),
        flowCount          : summaries.size(),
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

synchronized Map mcpCreateFlow(String name, Map doc, Boolean startPaused = false, Boolean skipPostSync = false, String actor = "UI") {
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
    Map val = validateFlowDocument(doc, null)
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

    List<Map> existingHistory = readFlowHistoryEntries(flowId, child, false)
    int maxHistVer = existingHistory ? (existingHistory.collect { ((it.flowVersion ?: 1) as Number).intValue() }.max() ?: 1) : 1
    int nextVer = Math.max(child.resolveFlowVersion(), maxHistVer) + 1
    String targetName = (optionalNewName != null && optionalNewName.trim()) ? optionalNewName.trim() : (curMeta.name as String)
    String diffSummary = summarizeFlowVersionDiff(curMeta.name as String, oldDoc, targetName, doc, "Updated flow")

    Map updatedMeta = child.configureFromParent(targetName, doc, null, true, src, null, null, nextVer)
    appendFlowHistorySnapshot(flowId, nextVer, updatedMeta.name as String, child.getFlowDocument(), src, diffSummary, existingHistory)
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
    List<Map> existingHistory = readFlowHistoryEntries(flowId, child, false)
    int maxHistVer = existingHistory ? (existingHistory.collect { ((it.flowVersion ?: 1) as Number).intValue() }.max() ?: 1) : 1
    int nextVer = Math.max(child.resolveFlowVersion(), maxHistVer) + 1
    Map meta = child.updateFlowNameFromParent(clean, src, nextVer)
    String renameSummary = "Renamed '${prevName}' -> '${meta.name}'"
    appendFlowHistorySnapshot(flowId, nextVer, meta.name as String, child.getFlowDocument(), src, renameSummary, existingHistory)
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

synchronized Map mcpDeleteFlow(Long flowId, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    Map denied = checkMcpWriteAllowed(src, "deleteFlow")
    if (denied != null) return denied
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    String deletedName = child.getCleanFlowName()
    deleteChildApp(flowId)
    deleteFlowHistoryFile(flowId)
    infoLog("Deleted Flow #${flowId} '${deletedName}' (via ${src})")
    scheduleDeferredBackup(4)
    Map summary = mcpListFlowsSummary(null, flowId)
    return [success: true, deletedFlowId: flowId, deletedName: deletedName, summary: summary]
}

Map mcpGetFlowHistory(Long flowId, String actor = "UI") {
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

Map mcpSimulateFlow(Long flowId, String actor = "UI") {
    String src = (actor ?: "UI").toString()
    def child = findFlowChildApp(flowId)
    if (child == null) return [success: false, flowId: flowId, error: "Flow #${flowId} not found."]
    if (src == "MCP" && isMcpReadLoggingEnabled()) {
        infoLog("Simulated Flow #${flowId} '${child.getCleanFlowName()}' dry-run (via MCP)")
    } else {
        debugLog("Dry-run simulation requested for Flow #${flowId} (via ${src})")
    }
    return child.simulateFlowDryRun()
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
        }

        List<String> knownBackups = (state.knownBackupDates instanceof List) ? new ArrayList((List) state.knownBackupDates) : []
        if (!knownBackups.contains(todayStr)) {
            knownBackups << todayStr
            knownBackups.sort()
            state.knownBackupDates = knownBackups
        }
        state.lastBackupFile = gzName
        state.lastBackupAt = now()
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
        try { deleteHubFile("rc_flow_builder_backup_${d}.json.gz") } catch (Exception ignored) {}
    }
    try { deleteHubFile("rc_flow_builder_flows_latest.json") } catch (Exception ignored) {}
    state.knownBackupDates = []
    state.lastBackupFile = null
    state.lastBackupAt = null
    infoLog("Cleared ${known.size()} backup archive date(s) from File Manager")
}

synchronized Boolean appendTextToHubFile(String rawFileName, String textToAppend, Boolean addNewline = true) {
    String fn = (rawFileName ?: "").toString().trim()
    if (!fn || !SAFE_APPEND_FILE_PATTERN.matcher(fn).matches() || fn.contains("..") || fn == "." || fn.toLowerCase().startsWith("rc_flow_builder")) {
        warnLog("Rejected appendTextToHubFile for unsafe fileName '${fn}'")
        return false
    }
    try {
        byte[] existing = null
        try { existing = downloadHubFile(fn) } catch (Exception ignored) { existing = null }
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
                try { deleteHubFile("rc_flow_builder_backup_${d}.json.gz") } catch (Exception ignored) {}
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
        } catch (Exception ignored) {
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
    if (flowId == null || doc == null) return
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
    } catch (Exception ignored) {}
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
    if (dOld.retriggerMode != dNew.retriggerMode || JsonOutput.toJson(dOld.logging ?: []) != JsonOutput.toJson(dNew.logging ?: []) || JsonOutput.toJson(dOld.localVariables ?: []) != JsonOutput.toJson(dNew.localVariables ?: [])) {
        parts << "Settings updated"
    }
    if (parts.isEmpty() && layoutMoved) {
        parts << "Canvas layout adjusted"
    }
    return parts.isEmpty() ? fallbackSummary : parts.join(", ")
}

def handleApiStaticAsset() {
    if (!isConstantTimeTokenValid(extractProvidedOAuthToken())) {
        return render(status: 401, text: "Unauthorized")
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
            return render(status: 404, text: "Not found")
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

private Long parseRequestFlowId(Map body = null) {
    def raw = (body != null) ? body.flowId : params.flowId
    return (raw != null && raw.toString().trim().isLong()) ? raw.toString().trim().toLong() : null
}

def handleApiBootstrap() {
    if (requireAuthJson("/api/bootstrap")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    long t0 = now()
    Map<Long, Object> authMap = getAuthorizedDeviceMap()
    Map summary = mcpListFlowsSummary(authMap)
    Long initialFlowId = parseRequestFlowId(null)
    if (initialFlowId == null && summary.flows instanceof List && !((List) summary.flows).isEmpty()) {
        initialFlowId = ((Map) ((List) summary.flows)[0]).id as Long
    }
    Map selectedFlow = (initialFlowId != null) ? mcpReadFlow(initialFlowId) : null
    Map payload = [
        success       : true,
        appId         : (app.id as Long),
        hubName       : (location?.name ?: "Hubitat"),
        curMode       : (location?.mode ?: ""),
        hsmStatus     : (location?.hsmStatus ?: "disarmed"),
        showLiveValues: isShowCanvasLiveValues(),
        devices       : buildDeviceCatalogForUi(),
        modes         : buildModesCatalog(),
        hubVariables  : buildHubVariablesCatalog(),
        rmRules       : buildRuleMachineCatalog(),
        summary       : summary,
        activeFlow    : selectedFlow
    ]
    debugLog("Served /api/bootstrap (flowId=${initialFlowId}, flows=${summary.flowCount}, devs=${authMap.size()}) in ${now() - t0}ms")
    return render(contentType: "application/json", data: JsonOutput.toJson(payload))
}

def handleApiListFlows() {
    if (requireAuthJson("/api/flows/list")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpListFlowsSummary()))
}

def handleApiGetFlow() {
    if (requireAuthJson("/api/flows/get")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpReadFlow(flowId)))
}

def handleApiFlowStatus() {
    if (requireAuthJson("/api/flows/status")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    def child = findFlowChildApp(flowId)
    if (child == null) {
        return render(status: 404, contentType: "application/json", data: JsonOutput.toJson([success: false, flowId: flowId, error: "Flow #${flowId} not found"]))
    }
    Map statusPayload = child.getLiveStatusPayload()
    statusPayload.allFlowsPaused = getAllFlowsPausedMap()
    return render(contentType: "application/json", data: JsonOutput.toJson(statusPayload))
}

def handleApiFlowHistory() {
    if (requireAuthJson("/api/flows/history")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Long flowId = parseRequestFlowId(null)
    Map res = mcpGetFlowHistory(flowId, "UI")
    return render(status: (res.success == false ? 404 : 200), contentType: "application/json", data: JsonOutput.toJson(res))
}

def handleApiRevertFlow() {
    if (requireAuthJson("/api/flows/revert")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    Integer targetVer = (body.targetVersion != null && body.targetVersion.toString().trim().isInteger())
        ? body.targetVersion.toString().trim().toInteger()
        : null
    Map res = mcpRevertFlowVersion(fId, targetVer, "UI")
    return render(contentType: "application/json", data: JsonOutput.toJson(res))
}

def handleApiValidateFlow() {
    if (requireAuthJson("/api/flows/validate")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Map doc = (body.document instanceof Map) ? (Map) body.document : body
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpValidateFlowDocument(doc, fId)))
}

def handleApiCreateFlow() {
    if (requireAuthJson("/api/flows/create")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    String name = (body.name ?: "").toString()
    Boolean paused = (body.paused == true)
    Map doc = (body.document instanceof Map) ? (Map) body.document : buildStarterFlowDocument()
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpCreateFlow(name, doc, paused)))
}

def handleApiSaveFlow() {
    if (requireAuthJson("/api/flows/save")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    Map doc = (body.document instanceof Map) ? (Map) body.document : null
    String optName = (body.name != null) ? body.name.toString() : null
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpUpdateFlow(fId, doc, optName)))
}

def handleApiRenameFlow() {
    if (requireAuthJson("/api/flows/rename")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpRenameFlow(fId, (body.name ?: "").toString())))
}

def handleApiPauseFlow() {
    if (requireAuthJson("/api/flows/pause")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpSetFlowPaused(fId, body.paused == true)))
}

def handleApiPauseAllFlows() {
    if (requireAuthJson("/api/flows/pause-all")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpSetAllFlowsPaused(body.paused == true, "UI")))
}

def handleApiToggleEnabled() {
    if (requireAuthJson("/api/toggleEnabled")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Boolean hubDisabled = (app.hasProperty("disabled") && app.disabled == true)
    Boolean curEnabled = (settings?.enableEngine != false) && !hubDisabled
    Boolean nextEnabled = (body.enabled != null) ? (body.enabled == true) : !curEnabled
    app.updateSetting("enableEngine", [value: nextEnabled ? "true" : "false", type: "bool"])
    Boolean effectiveEnabled = nextEnabled && !hubDisabled
    state.lastEngineDisabled = !effectiveEnabled
    infoLog(effectiveEnabled
        ? "Automation Engine enabled (active Flows armed, via UI)."
        : "Automation Engine disabled (all Flow execution suspended, via UI).")
    return render(contentType: "application/json", data: JsonOutput.toJson([
        success    : true,
        enabled    : effectiveEnabled,
        paused     : !effectiveEnabled,
        hubDisabled: hubDisabled
    ]))
}

def handleApiDeleteFlow() {
    if (requireAuthJson("/api/flows/delete")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpDeleteFlow(fId)))
}

def handleApiRunFlow() {
    if (requireAuthJson("/api/flows/run")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpRunFlowActions(fId, body.bypassConditions == true)))
}

def handleApiExecuteStep() {
    if (requireAuthJson("/api/flows/execute-step")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    String nId = (body.nodeId ?: "").toString().trim()
    Map ovNode = (body.node instanceof Map) ? (Map) body.node : null
    Map ovReq = (body.requiredExpression instanceof Map) ? (Map) body.requiredExpression : null
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpExecuteFlowStep(fId, nId, ovNode, ovReq, "UI")))
}

def handleApiSimulateFlow() {
    if (requireAuthJson("/api/flows/simulate")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Long fId = parseRequestFlowId(body)
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpSimulateFlow(fId)))
}

def handleApiExportBundle() {
    if (requireAuthJson("/api/backup/export")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    infoLog("Exported Flows JSON bundle (via UI)")
    return render(contentType: "application/json", data: JsonOutput.prettyPrint(JsonOutput.toJson(buildExportBundleMap())))
}

def handleApiBackupNow() {
    if (requireAuthJson("/api/backup/now")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    return render(contentType: "application/json", data: JsonOutput.toJson(mcpBackupAllFlowsNow("UI")))
}

def handleApiClearBackups() {
    if (requireAuthJson("/api/backup/clear")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    clearAllBackupFiles()
    return render(contentType: "application/json", data: JsonOutput.toJson([success: true]))
}

def handleApiImportBundle() {
    if (requireAuthJson("/api/backup/import")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    List flowsIn = (body.flows instanceof List) ? (List) body.flows : []
    if (flowsIn.size() > 250) {
        return render(status: 400, contentType: "application/json", data: JsonOutput.toJson([success: false, error: "Import bundle exceeds 250 flows limit"]))
    }
    int createdCnt = 0
    List<String> errs = []
    flowsIn.eachWithIndex { def item, int idx ->
        if (!(item instanceof Map)) return
        String fName = (item.name ?: "Imported Flow #${idx + 1}").toString()
        Boolean paused = (item.paused != false)
        Map doc = (item.document instanceof Map) ? new LinkedHashMap((Map) item.document) : null
        if (doc != null) {
            doc.origin = "Import from JSON"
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
    return render(contentType: "application/json", data: JsonOutput.toJson([
        success    : errs.isEmpty(),
        importedCnt: createdCnt,
        errors     : errs,
        summary    : summary
    ]))
}

def handleApiImportSourceFlow() {
    if (requireAuthJson("/api/import/source-flow")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    Map statusData = (body.statusData instanceof Map) ? (Map) body.statusData : null
    if (statusData == null) {
        return render(status: 400, contentType: "application/json", data: JsonOutput.toJson([success: false, error: "Missing statusData payload."]))
    }
    Boolean skipExisting = (body.skipExisting != false)
    Boolean enableImportedFlow = (body.enableImportedFlow == true)
    String srcType = (body.sourceType ?: "").toString()
    Map result = importSingleSourceAppToFlow(srcType, statusData, skipExisting, enableImportedFlow)
    return render(contentType: "application/json", data: JsonOutput.toJson(result))
}

def handleApiAnalyzeSourceFlows() {
    if (requireAuthJson("/api/import/source-flows/analyze")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    List items = (body.items instanceof List) ? (List) body.items : []
    String srcType = (body.sourceType ?: "").toString()
    Map result = analyzeSourceAppsBatch(srcType, items)
    return render(contentType: "application/json", data: JsonOutput.toJson(result))
}

def handleApiSetVariable() {
    if (requireAuthJson("/api/variables/set")) return render(status: 401, contentType: "application/json", data: '{"success":false,"error":"Unauthorized"}')
    Map body = (request.JSON instanceof Map) ? (Map) request.JSON : [:]
    String scope = (body.scope ?: "local").toString()
    String varName = (body.name ?: body.varName ?: "").toString()
    Long fId = parseRequestFlowId(body)
    Map res = mcpSetVariable(scope, varName, body.value, fId, "UI")
    return render(contentType: "application/json", data: JsonOutput.toJson(res))
}

Map buildStarterFlowDocument() {
    List<Map> devs = buildDeviceCatalogForUi()
    Long firstMotion = (devs.find { (it.capabilities as List).contains("MotionSensor") }?.id) as Long
    Long firstSwitch = (devs.find { (it.capabilities as List).contains("Switch") }?.id) as Long
    Map starterAct = (firstSwitch != null)
        ? [id: "act_1", kind: "action", type: "turnOn", label: "Turn On", config: [deviceIds: [firstSwitch]]]
        : [id: "act_1", kind: "action", type: "logMessage", label: "Write Log", config: [level: "info", message: "Starter flow triggered"]]
    return [
        version           : 1,
        origin            : "Manually",
        retriggerMode     : "restart",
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
                type  : (firstMotion != null ? "motion" : "timeOfDay"),
                label : (firstMotion != null ? "Motion Active" : "At 08:00"),
                config: (firstMotion != null ? [deviceIds: [firstMotion], event: "active"] : [time: "08:00"])
            ],
            starterAct
        ],
        edges             : [
            [from: "trig_1", to: "act_1", port: "next"]
        ]
    ]
}

String escapeHtml(String s) {
    if (!s) return ""
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

#include rcHubFlowBuilder.HubFlowBuilderCanvas
#include rcHubFlowBuilder.HubFlowBuilderCanvasInspector
#include rcHubFlowBuilder.HubFlowBuilderCanvasRenderer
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
