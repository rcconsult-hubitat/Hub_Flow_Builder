library(
    name: "HubFlowBuilderMCP",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Built-in MCP Streamable HTTP (JSON-RPC 2.0) server for Hub Flow Builder."
)

// ============================================================================
// BUILT-IN MCP STREAMABLE HTTP SERVER (JSON-RPC 2.0)
// ============================================================================

Set<String> getMcpMutatingToolNames() {
    return [
        "backup_flows_now",
        "create_flow",
        "delete_flow",
        "duplicate_flow",
        "rename_flow",
        "revert_flow_version",
        "run_flow_actions",
        "set_flow_paused",
        "set_variable",
        "update_flow"
    ] as Set
}

List<String> getMcpAllowedToolNames() {
    List<String> readTools = [
        "get_flow_history",
        "get_flow_schema",
        "list_flows",
        "list_hub_devices",
        "list_variables",
        "read_flow",
        "simulate_flow",
        "validate_flow"
    ]
    if (!isMcpWriteEnabled()) {
        return readTools
    }
    List<String> allTools = new ArrayList<String>(readTools)
    allTools.addAll(getMcpMutatingToolNames())
    allTools.sort { String a, String b -> nordicSortKey(a) <=> nordicSortKey(b) }
    return allTools
}

def handleMcpHttpGet() {
    if (requireAuthJson("/mcp")) {
        return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32001,"message":"Unauthorized"}}')
    }
    if (!isMcpServerEnabled()) {
        warnLog("[MCP] Rejected GET /mcp: MCP Server is disabled in Configuration.")
        return render(status: 403, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32003,"message":"Hub Flow Builder MCP Server is disabled in Configuration."}}')
    }
    // Per MCP Streamable HTTP (2025-03-26), return 405 on GET when standalone SSE streaming is not offered
    return render(status: 405, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32601,"message":"SSE stream not offered; send JSON-RPC 2.0 POST requests."}}')
}

def handleMcpHttpDelete() {
    if (requireAuthJson("/mcp")) {
        return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32001,"message":"Unauthorized"}}')
    }
    return render(status: 200, contentType: "application/json; charset=utf-8", data: '{"ok":true}')
}

def handleMcpHttpPost() {
    if (requireAuthJson("/mcp")) {
        return render(status: 401, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32001,"message":"Unauthorized"}}')
    }
    if (!isMcpServerEnabled()) {
        warnLog("[MCP] Rejected POST /mcp: MCP Server is disabled in Configuration.")
        return render(status: 403, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32003,"message":"Hub Flow Builder MCP Server is disabled. Enable MCP Server in Hub Flow Builder Configuration."}}')
    }

    Object parsedBody = null
    try {
        parsedBody = request?.JSON
    } catch (Exception e) {
        warnLog("[MCP] Invalid JSON-RPC payload: ${e.message}")
        return render(status: 400, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32700,"message":"Parse error: invalid JSON payload"}}')
    }

    if (parsedBody instanceof List) {
        List batchIn = (List) parsedBody
        if (batchIn.isEmpty()) {
            return render(status: 400, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32600,"message":"Invalid Request: empty batch"}}')
        }
        List<Map> responses = []
        batchIn.each { def item ->
            if (item instanceof Map) {
                Map r = dispatchSingleMcpJsonRpc((Map) item)
                if (r != null) responses << r
            } else {
                responses << [jsonrpc: "2.0", id: null, error: [code: -32600, message: "Invalid Request"]]
            }
        }
        if (responses.isEmpty()) {
            return render(status: 202, contentType: "application/json; charset=utf-8", data: "")
        }
        return render(status: 200, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(responses))
    }

    if (!(parsedBody instanceof Map)) {
        warnLog("[MCP] Rejected non-object JSON-RPC payload")
        return render(status: 400, contentType: "application/json; charset=utf-8", data: '{"jsonrpc":"2.0","id":null,"error":{"code":-32600,"message":"Invalid Request: expected JSON-RPC object"}}')
    }

    Map singleResp = dispatchSingleMcpJsonRpc((Map) parsedBody)
    if (singleResp == null) {
        return render(status: 202, contentType: "application/json; charset=utf-8", data: "")
    }
    return render(status: 200, contentType: "application/json; charset=utf-8", data: JsonOutput.toJson(singleResp))
}

Map dispatchSingleMcpJsonRpc(Map msg) {
    boolean hasId = msg.containsKey("id") && msg.id != null
    def reqId = msg.id
    String method = (msg.method ?: "").toString().trim()
    Map rpcParams = (msg.params instanceof Map) ? (Map) msg.params : [:]

    if (!method) {
        if (!hasId) return null
        return [jsonrpc: "2.0", id: reqId, error: [code: -32600, message: "Invalid Request: missing 'method'"]]
    }

    // JSON-RPC notifications (no id)
    if (!hasId || method.startsWith("notifications/") || method == "initialized") {
        debugLog("[MCP] Received notification '${method}'")
        return null
    }

    try {
        switch (method) {
            case "initialize":
                String requestedProto = (rpcParams.protocolVersion ?: "2025-03-26").toString().trim()
                List<String> supportedProtos = ["2025-06-18", "2025-03-26", "2024-11-05"]
                String negotiatedProto = supportedProtos.contains(requestedProto) ? requestedProto : "2025-03-26"
                String modeLabel = getMcpAccessMode()
                if (isMcpReadLoggingEnabled()) {
                    infoLog("[MCP] Client initialized session (protocol=${negotiatedProto}, accessMode=${modeLabel})")
                } else {
                    debugLog("[MCP] Client initialized session (protocol=${negotiatedProto}, accessMode=${modeLabel})")
                }
                return [
                    jsonrpc: "2.0",
                    id     : reqId,
                    result : [
                        protocolVersion: negotiatedProto,
                        capabilities   : [
                            tools: [listChanged: false]
                        ],
                        serverInfo     : [
                            name   : "hub-flow-builder",
                            version: (this.definitionData?.version ?: "1.2.0").toString()
                        ],
                        instructions   : "Hub Flow Builder native MCP server (${modeLabel} mode). Call get_flow_schema and list_hub_devices to inspect valid node types and device/mode IDs before creating or updating Flow DAG documents."
                    ]
                ]

            case "ping":
                return [jsonrpc: "2.0", id: reqId, result: [:]]

            case "tools/list":
                List<Map> tools = buildMcpToolDefinitions()
                debugLog("[MCP] Served tools/list (${tools.size()} tool(s), accessMode=${getMcpAccessMode()})")
                return [jsonrpc: "2.0", id: reqId, result: [tools: tools]]

            case "tools/call":
                String toolName = (rpcParams.name ?: "").toString().trim()
                Map toolArgs = (rpcParams.arguments instanceof Map) ? (Map) rpcParams.arguments : [:]
                if (!toolName) {
                    return [jsonrpc: "2.0", id: reqId, error: [code: -32602, message: "Invalid params: missing tool 'name'"]]
                }
                Map toolResult = executeMcpToolCall(toolName, toolArgs)
                return [jsonrpc: "2.0", id: reqId, result: toolResult]

            case "resources/list":
                return [jsonrpc: "2.0", id: reqId, result: [resources: []]]

            case "resources/templates/list":
                return [jsonrpc: "2.0", id: reqId, result: [resourceTemplates: []]]

            case "prompts/list":
                return [jsonrpc: "2.0", id: reqId, result: [prompts: []]]

            default:
                return [jsonrpc: "2.0", id: reqId, error: [code: -32601, message: "Method not found: '${method}'"]]
        }
    } catch (Exception ex) {
        warnLog("[MCP] RPC '${method}' threw exception: ${ex.message}")
        return [jsonrpc: "2.0", id: reqId, error: [code: -32603, message: "Internal error: ${ex.message}"]]
    }
}

Map executeMcpToolCall(String toolName, Map args) {
    long startMs = now()
    Set<String> mutatingSet = getMcpMutatingToolNames()
    boolean isMutating = mutatingSet.contains(toolName)
    def rawFlowId = args.flowId
    Long flowId = (rawFlowId != null && rawFlowId.toString().trim().isLong())
        ? rawFlowId.toString().trim().toLong()
        : null

    if (isMutating && !isMcpWriteEnabled()) {
        long elapsedMs = now() - startMs
        String errMsg = "MCP Server is configured as Read-Only. Enable 'Allow MCP Create, Write & Delete Operations' in Hub Flow Builder Configuration to permit '${toolName}'."
        warnLog("[MCP] ${toolName}${flowId != null ? ' flowId=' + flowId : ''} blocked (${elapsedMs}ms): Read-Only mode active")
        recordMcpAuditState(toolName, flowId, "blocked: read-only", elapsedMs)
        Map blockedPayload = [
            success   : false,
            readOnly  : true,
            accessMode: "read-only",
            allowedOps: getMcpAllowedToolNames(),
            error     : errMsg
        ]
        return [
            content: [[type: "text", text: JsonOutput.toJson(blockedPayload)]],
            isError: true
        ]
    }

    Map res = null
    String opDetail = ""
    try {
        switch (toolName) {
            case "get_flow_history":
                if (flowId == null) {
                    res = [success: false, error: "Missing required numeric 'flowId'."]
                } else {
                    res = mcpGetFlowHistory(flowId, "MCP")
                    if (res?.versionCount != null) opDetail = "versions=${res.versionCount}"
                }
                break

            case "get_flow_schema":
                res = mcpGetSchema()
                break

            case "list_flows":
                res = mcpListFlowsSummary()
                if (res?.flowCount != null) opDetail = "flows=${res.flowCount}"
                break

            case "list_hub_devices":
                String q = (args.query ?: "").toString().trim().toLowerCase()
                String capFilter = (args.capability ?: "").toString().trim().toLowerCase()
                List<Map> devs = buildDeviceCatalogForUi()
                if (q) {
                    devs = devs.findAll { Map d ->
                        d.id.toString() == q ||
                        (d.name ?: "").toString().toLowerCase().contains(q) ||
                        (d.room ?: "").toString().toLowerCase().contains(q)
                    }
                }
                if (capFilter) {
                    devs = devs.findAll { Map d ->
                        ((List) (d.capabilities ?: [])).any { String c -> c.toLowerCase() == capFilter || c.toLowerCase().contains(capFilter) }
                    }
                }
                res = [
                    success     : true,
                    deviceCount : devs.size(),
                    curMode     : (location?.mode ?: "").toString(),
                    hsmStatus   : (location?.hsmStatus ?: "disarmed").toString(),
                    modes       : buildModesCatalog(),
                    hubVariables: buildHubVariablesCatalog(),
                    rmRules     : buildRuleMachineCatalog(),
                    devices     : devs
                ]
                opDetail = "devices=${devs.size()}"
                break

            case "list_variables":
                String scFilter = (args.scope ?: "").toString()
                res = mcpListVariables(scFilter, flowId)
                opDetail = "globalVars=${res?.hubVarCount ?: 0}, localFlows=${res?.localFlowCount ?: 0}"
                break

            case "read_flow":
                if (flowId == null) {
                    res = [success: false, error: "Missing required numeric 'flowId'."]
                } else {
                    res = mcpReadFlow(flowId)
                    if (res?.name) opDetail = "'${res.name}'"
                }
                break

            case "validate_flow":
                Map vDoc = parseMcpDocumentArg(args.document)
                res = (vDoc != null)
                    ? mcpValidateFlowDocument(vDoc, flowId)
                    : [success: false, valid: false, validationErrors: ["Missing or invalid 'document' object."]]
                opDetail = "valid=${res?.valid == true}"
                break

            case "simulate_flow":
                if (flowId == null) {
                    res = [success: false, error: "Missing required numeric 'flowId'."]
                } else {
                    res = mcpSimulateFlow(flowId, "MCP")
                }
                break

            case "create_flow":
                Map cDoc = parseMcpDocumentArg(args.document)
                Boolean startPaused = (args.paused == true || args.paused?.toString()?.equalsIgnoreCase("true"))
                String reqName = (args.name ?: "").toString()
                res = (cDoc != null)
                    ? mcpCreateFlow(reqName, cDoc, startPaused, false, "MCP")
                    : [success: false, error: "Missing or invalid 'document' object."]
                if (res?.flowId != null) flowId = (res.flowId as Long)
                if (res?.summary instanceof Map) res.remove("summary")
                opDetail = "${reqName ? '\'' + reqName + '\' ' : ''}(paused=${startPaused})"
                break

            case "update_flow":
                Map uDoc = parseMcpDocumentArg(args.document)
                String optName = (args.name != null) ? args.name.toString() : null
                if (flowId == null) {
                    res = [success: false, error: "Missing required numeric 'flowId'."]
                } else if (uDoc == null) {
                    res = [success: false, error: "Missing or invalid 'document' object."]
                } else {
                    res = mcpUpdateFlow(flowId, uDoc, optName, "MCP")
                }
                if (res?.summary instanceof Map) res.remove("summary")
                if (res?.name) opDetail = "'${res.name}'"
                break

            case "rename_flow":
                String targetName = (args.name ?: "").toString()
                res = (flowId != null)
                    ? mcpRenameFlow(flowId, targetName, "MCP")
                    : [success: false, error: "Missing required numeric 'flowId'."]
                if (res?.name) opDetail = "-> '${res.name}'"
                break

            case "duplicate_flow":
                def rawSrcId = (args.sourceFlowId != null) ? args.sourceFlowId : args.flowId
                Long srcFlowId = (rawSrcId != null && rawSrcId.toString().trim().isLong()) ? rawSrcId.toString().trim().toLong() : null
                String dupName = (args.name ?: "").toString()
                Boolean dupPaused = (args.paused != null) ? (args.paused == true || args.paused?.toString()?.equalsIgnoreCase("true")) : null
                res = (srcFlowId != null)
                    ? mcpDuplicateFlow(srcFlowId, dupName, dupPaused, "MCP")
                    : [success: false, error: "Missing required numeric 'sourceFlowId'."]
                if (res?.summary instanceof Map) res.remove("summary")
                if (res?.name) opDetail = "#${srcFlowId} -> '${res.name}'"
                break

            case "revert_flow_version":
                Integer targetVer = (args.targetVersion != null && args.targetVersion.toString().trim().isInteger())
                    ? args.targetVersion.toString().trim().toInteger()
                    : null
                if (flowId == null) {
                    res = [success: false, error: "Missing required numeric 'flowId'."]
                } else if (targetVer == null) {
                    res = [success: false, error: "Missing required integer 'targetVersion'."]
                } else {
                    res = mcpRevertFlowVersion(flowId, targetVer, "MCP")
                }
                if (res?.summary instanceof Map) res.remove("summary")
                if (res?.flowVersion != null) opDetail = "v${targetVer} -> v${res.flowVersion}"
                break

            case "set_flow_paused":
                Boolean pauseFlag = (args.paused == true || args.paused?.toString()?.equalsIgnoreCase("true"))
                res = (flowId != null)
                    ? mcpSetFlowPaused(flowId, pauseFlag, "MCP")
                    : [success: false, error: "Missing required numeric 'flowId'."]
                if (res?.summary instanceof Map) res.remove("summary")
                opDetail = "paused=${pauseFlag}"
                break

            case "set_variable":
                String vScope = (args.scope ?: "local").toString()
                String vName = (args.name ?: args.varName ?: "").toString()
                res = mcpSetVariable(vScope, vName, args.value, flowId, "MCP")
                opDetail = "${vScope}:${vName} -> ${res?.value}"
                break

            case "delete_flow":
                res = (flowId != null)
                    ? mcpDeleteFlow(flowId, "MCP")
                    : [success: false, error: "Missing required numeric 'flowId'."]
                if (res?.summary instanceof Map) res.remove("summary")
                if (res?.deletedName) opDetail = "'${res.deletedName}'"
                break

            case "run_flow_actions":
                Boolean bypass = (args.bypassConditions == true || args.bypassConditions?.toString()?.equalsIgnoreCase("true"))
                res = (flowId != null)
                    ? mcpRunFlowActions(flowId, bypass, "MCP")
                    : [success: false, error: "Missing required numeric 'flowId'."]
                opDetail = "bypassConditions=${bypass}"
                break

            case "backup_flows_now":
                res = mcpBackupAllFlowsNow("MCP")
                if (res?.lastBackupFile) opDetail = "${res.lastBackupFile}"
                break

            default:
                res = [success: false, error: "Unknown MCP tool '${toolName}'. Allowed tools: ${getMcpAllowedToolNames().join(', ')}"]
                break
        }
    } catch (Exception ex) {
        long elapsedMs = now() - startMs
        warnLog("[MCP] ${toolName}${flowId != null ? ' flowId=' + flowId : ''} threw exception (${elapsedMs}ms): ${ex.message}")
        recordMcpAuditState(toolName, flowId, "failed", elapsedMs)
        return [
            content: [[type: "text", text: JsonOutput.toJson([success: false, error: ex.message])]],
            isError: true
        ]
    }

    long elapsedMs = now() - startMs
    boolean ok = (res?.success != false)
    String errSummary = (!ok)
        ? (res?.error ?: (res?.validationErrors instanceof List ? ((List) res.validationErrors).join("; ") : "failed")).toString()
        : null
    String flowPart = (flowId != null) ? " flowId=${flowId}" : ""
    String detailPart = opDetail ? " ${opDetail}" : ""

    if (!ok) {
        warnLog("[MCP] ${toolName}${flowPart}${detailPart} failed (${elapsedMs}ms): ${errSummary}")
    } else if (isMutating || isMcpReadLoggingEnabled()) {
        infoLog("[MCP] ${toolName}${flowPart}${detailPart} succeeded (${elapsedMs}ms)")
    } else {
        debugLog("[MCP] ${toolName}${flowPart}${detailPart} succeeded (${elapsedMs}ms)")
    }

    recordMcpAuditState(toolName, flowId, ok ? "ok" : "failed", elapsedMs)
    return [
        content: [[type: "text", text: JsonOutput.toJson(res)]],
        isError: !ok
    ]
}

Map parseMcpDocumentArg(def rawDoc) {
    if (rawDoc instanceof Map) return (Map) rawDoc
    if (rawDoc instanceof String && rawDoc.trim()) {
        try {
            Object p = new JsonSlurper().parseText(rawDoc.trim())
            if (p instanceof Map) return (Map) p
        } catch (Exception ignored) {}
    }
    return null
}

void recordMcpAuditState(String toolName, Long flowId, String statusWord, long elapsedMs) {
    String target = (flowId != null) ? " #${flowId}" : ""
    state.lastMcpCommand = "${toolName}${target} (${statusWord}, ${elapsedMs}ms)"
    state.lastMcpAt = now()
}

List<Map> buildMcpToolDefinitions() {
    List<Map> tools = [
        [
            name       : "get_flow_history",
            description: "Read the GZIP-backed version history (up to 30 snapshots: flowVersion, savedAt, actor, name, changeSummary, and full document) for an installed Flow.",
            inputSchema: [
                type                : "object",
                properties          : [
                    flowId: [type: "integer", description: "Numeric Flow ID from list_flows"]
                ],
                required            : ["flowId"],
                additionalProperties: false
            ]
        ],
        [
            name       : "get_flow_schema",
            description: "Return the Hub Flow Builder DAG schema (version 1): supported trigger, condition, wait, and action types, retrigger modes, logging categories, and current MCP access mode (read-only vs read-write).",
            inputSchema: [
                type                : "object",
                properties          : [:],
                additionalProperties: false
            ]
        ],
        [
            name       : "list_flows",
            description: "List all installed Flows sorted alphabetically with status badges (Ready, Waiting, Repeating, Gated / Required Expression False, Paused), referenced device names, and backup timestamps.",
            inputSchema: [
                type                : "object",
                properties          : [:],
                additionalProperties: false
            ]
        ],
        [
            name       : "list_hub_devices",
            description: "List Hubitat devices available for Flows (including numeric device IDs, display names, rooms, capabilities, commands, and live attribute values), plus hub modes, HSM status, Hubitat Global Variables, and Rule Machine rules.",
            inputSchema: [
                type                : "object",
                properties          : [
                    capability: [type: "string", description: "Optional capability filter (e.g. 'MotionSensor', 'Switch', 'IlluminanceMeasurement')"],
                    query     : [type: "string", description: "Optional case-insensitive filter matching device name, room, or numeric ID"]
                ],
                additionalProperties: false
            ]
        ],
        [
            name       : "list_variables",
            description: "List Hubitat Global Variables and Flow Local Variables (definitions and live values).",
            inputSchema: [
                type                : "object",
                properties          : [
                    flowId: [type: "integer", description: "Optional Flow ID to filter Flow Local Variables"],
                    scope : [type: "string", description: "Optional filter: 'global', 'local', or 'all' (default: 'all')"]
                ],
                additionalProperties: false
            ]
        ],
        [
            name       : "read_flow",
            description: "Read a single Flow's complete JSON DAG document (nodes, edges, requiredExpression, logging, retriggerMode), live condition evaluation snapshot, validation status, and recent execution trace.",
            inputSchema: [
                type                : "object",
                properties          : [
                    flowId: [type: "integer", description: "Numeric Flow ID from list_flows"]
                ],
                required            : ["flowId"],
                additionalProperties: false
            ]
        ],
        [
            name       : "simulate_flow",
            description: "Run a non-destructive dry-run simulation of an existing Flow against live hub device/mode/time state without sending any commands to devices.",
            inputSchema: [
                type                : "object",
                properties          : [
                    flowId: [type: "integer", description: "Numeric Flow ID to simulate"]
                ],
                required            : ["flowId"],
                additionalProperties: false
            ]
        ],
        [
            name       : "validate_flow",
            description: "Validate a candidate Flow JSON DAG document (checking node types, device IDs, edges, and acyclic DAG constraints) without creating or modifying any flow.",
            inputSchema: [
                type                : "object",
                properties          : [
                    document: [type: "object", description: "Candidate Flow document (version: 1, nodes: [...], edges: [...])"],
                    flowId  : [type: "integer", description: "Optional self Flow ID when validating an update to an existing flow"]
                ],
                required            : ["document"],
                additionalProperties: false
            ]
        ]
    ]

    if (isMcpWriteEnabled()) {
        tools.addAll([
            [
                name       : "backup_flows_now",
                description: "Immediately write a GZIP backup archive of all Flows to Hubitat File Manager.",
                inputSchema: [
                    type                : "object",
                    properties          : [:],
                    additionalProperties: false
                ]
            ],
            [
                name       : "create_flow",
                description: "Validate and create a new Flow from a structured JSON DAG document.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        document: [type: "object", description: "Flow JSON DAG document (version: 1, nodes: [...], edges: [...])"],
                        name    : [type: "string", description: "Display name for the new Flow"],
                        paused  : [type: "boolean", description: "Start the flow in Paused state (default: false)"]
                    ],
                    required            : ["name", "document"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "delete_flow",
                description: "Permanently delete an installed Flow by ID.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        flowId: [type: "integer", description: "Numeric Flow ID to delete"]
                    ],
                    required            : ["flowId"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "duplicate_flow",
                description: "Duplicate an existing Flow into a new Flow with a custom name.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        name        : [type: "string", description: "Display name for the duplicated Flow"],
                        paused      : [type: "boolean", description: "Optional initial Paused state (defaults to copying source Flow state)"],
                        sourceFlowId: [type: "integer", description: "Numeric Flow ID of the existing Flow to duplicate"]
                    ],
                    required            : ["sourceFlowId", "name"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "rename_flow",
                description: "Rename an existing Flow.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        flowId: [type: "integer", description: "Numeric Flow ID to rename"],
                        name  : [type: "string", description: "New display name for the Flow"]
                    ],
                    required            : ["flowId", "name"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "revert_flow_version",
                description: "Revert an installed Flow to an earlier historical version (targetVersion), saving the restored graph as a new head version v(N+1) so full undo history is preserved.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        flowId       : [type: "integer", description: "Numeric Flow ID to revert"],
                        targetVersion: [type: "integer", description: "Historical flowVersion number (e.g. 1, 2, ...) from get_flow_history"]
                    ],
                    required            : ["flowId", "targetVersion"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "run_flow_actions",
                description: "Manually trigger an active Flow's entry actions.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        bypassConditions: [type: "boolean", description: "Bypass Required Expression check (default: false)"],
                        flowId          : [type: "integer", description: "Numeric Flow ID to execute"]
                    ],
                    required            : ["flowId"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "set_flow_paused",
                description: "Pause or resume an installed Flow.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        flowId: [type: "integer", description: "Numeric Flow ID"],
                        paused: [type: "boolean", description: "true to Pause the flow, false to Resume it"]
                    ],
                    required            : ["flowId", "paused"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "set_variable",
                description: "Update the live value of a Hubitat Global Variable or a Flow Local Variable.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        flowId: [type: "integer", description: "Required when scope is 'local': numeric Flow ID"],
                        name  : [type: "string", description: "Variable name"],
                        scope : [type: "string", description: "'local' (Flow Local Variable) or 'global' (Hubitat Global Variable)"],
                        value : [description: "New boolean, number, or string value"]
                    ],
                    required            : ["scope", "name", "value"],
                    additionalProperties: false
                ]
            ],
            [
                name       : "update_flow",
                description: "Validate and update an existing Flow's JSON DAG document.",
                inputSchema: [
                    type                : "object",
                    properties          : [
                        document: [type: "object", description: "Updated Flow JSON DAG document (version: 1, nodes: [...], edges: [...])"],
                        flowId  : [type: "integer", description: "Numeric Flow ID to update"],
                        name    : [type: "string", description: "Optional updated display name"]
                    ],
                    required            : ["flowId", "document"],
                    additionalProperties: false
                ]
            ]
        ])
    }

    tools.sort { Map a, Map b -> nordicSortKey(a.name) <=> nordicSortKey(b.name) }
    return tools
}
