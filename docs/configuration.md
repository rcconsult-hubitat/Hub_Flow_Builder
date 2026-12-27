[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · [Child Flow Status & Trace](child-flows.md) · [Visual Flow Canvas & Simulator](canvas.md) · **Configuration & MCP Server**

---

# Configuration & Built-In MCP Server — Hub Flow Builder

Click **Configure** on the first KPI card or the top-right **Gear** icon on the [Main Dashboard](main-page.md) to open **Hub Flow Builder Configuration**. This page organizes all hub-wide engine defaults, reboot recovery policies, Visual Flow Canvas preferences, AI/MCP integration settings, OAuth token security, and diagnostic logging into five collapsible UI2 accordions.

![Hub Flow Builder — Configuration & MCP Server](images/configuration.png)

---

## Navigation & Live Summary Badges

- **UI2 Blue Back Arrow (`←`)**: Located at the top of the configuration page, returning you cleanly to the [Main Dashboard](main-page.md) while saving your current preferences.
- **Live Summary Pills (`.rc-meta-pill`)**: Each of the five collapsible configuration accordions displays a live summary badge on the right side of its header—letting you verify your active engine state, reboot policy, retention window, Canvas display flags, MCP access mode, OAuth status, and debug logging state at a glance without expanding every section.

---

## 1. Engine and Retention

Controls how the automation runtime executes Flows, recovers after a power outage or hub firmware reboot, stores history, and structures imported rules:

| Setting | Default | What You Can Do |
| :--- | :--- | :--- |
| **Enable Automation Engine** | `Enabled` | Master hub-wide switch that pauses or resumes all Hub Flow Builder automations at once while preserving each individual Flow's own Active/Paused state. |
| **On Hub Restart / Reboot** | `Resume` | Governs how in-flight stateful Waits, `Stays That Way` holds, and `Repeat Actions` loops behave when your Hubitat hub restarts:<br>• **`Resume`**: Persists active deadlines across reboots and resumes pending Waits, holds, and Repeats automatically (catching up immediately if a deadline elapsed during reboot).<br>• **`Clear in-flight waits & repeats on hub restart`**: Cancels any in-flight Waits, holds, and Repeat loops on boot while keeping Flow Local Variables intact.<br>• **`Clear waits, repeats & reset local variables on hub restart`**: Clears all in-flight Waits/Repeats and resets Flow Local Variables back to their configured initial values on boot.<br>*(Individual Flows can inherit this hub-wide policy or override it per Flow on the Canvas.)* |
| **Backup Retention (Days)** | `90` | Sets how many days (`1` to `3,650` days—up to 10 years) of daily compressed `.json.gz` full-app backups are retained automatically in Hubitat File Manager before older archives are pruned. |
| **Enable Flow Version History** | `Enabled` | Automatically records up to **30 GZIP-compressed version snapshots per Flow** (`rc_flow_builder_history_<flowId>.json.gz`) whenever a Flow is saved, enabling visual/JSON diffing and 1-click rollback on the [Visual Flow Canvas](canvas.md). |

---

## 2. Visual Flow Canvas

Customizes how Flow diagrams, imported rules, and status indicators render across the [Main Dashboard](main-page.md), [Child Flow](child-flows.md) previews, and the standalone [Visual Flow Canvas](canvas.md):

- **Show Device / Attribute Current Values in Canvas Boxes** (`Enabled` by default): Overlays real-time device attribute readings (such as current switch state, dimmer `%`, lux, temperature, power, or contact state) and live Local/Global variable values directly onto Canvas nodes and Condition inspectors.
- **Single-Lane Canvas Mode** (`Disabled` by default): Places sequential Trigger, Condition, Wait, and Action steps into a compact single track whenever there is no parallel branching, maximizing screen space on laptops and tablets.
- **Verbose Flow Status Pills (Show Full Active Step Title)** (`Disabled` by default): Expands compact status badges (`Ready`, `Gated`, `Waiting`, `Repeating`, `Paused`) into full descriptive status pills (`Active · Ready`, `Active · Gate False`, `Running · Waiting`, `Running · Repeating`, `Active · Holding Trigger`, plus the active waiting step title and countdown).
- **Consolidate Imported Actions into Multi-Action Cards** (`Enabled` by default): When migrating rules through the [41-Source Guided Rule Importer](main-page.md), automatically groups consecutive sequential actions into compact multi-action Canvas cards rather than separate single-action boxes.

---

## 3. MCP Server (Optional AI Assistant Integration)

Hub Flow Builder includes a built-in **JSON-RPC 2.0 Streamable HTTP MCP Server** (`/mcp`) hosted directly on your Hubitat hub—requiring zero external Node/Python bridges or cloud relays when connecting local MCP-compatible AI assistants.

### Security-First Access Modes (`8` Read-Only vs. `18` Read-Write Tools)

- **Enable MCP Server** (`Disabled` by default): Turns on the local `/mcp` OAuth-authenticated endpoint. When disabled, all `/mcp` requests are rejected with `403`.
- **Allow MCP Create, Write & Delete Operations** (`Disabled` / **Read-Only** by default):
  - **Read-Only Mode (`8` tools)**: Safely inspect your hub's device catalog, variables, Flow schemas, version history, and Flow definitions, plus validate and dry-run simulate Flow logic in memory without permitting any modifications:
    - `get_flow_history`, `get_flow_schema`, `list_flows`, `list_hub_devices`, `list_variables`, `read_flow`, `simulate_flow`, `validate_flow`
  - **Read & Write Mode (`18` tools — `8` read + `10` write)**: Explicitly opting in unlocks 10 additional mutating tools so an AI assistant can create, edit, duplicate, rename, pause/resume, execute, roll back, or back up Flows and set variables:
    - `backup_flows_now`, `create_flow`, `delete_flow`, `duplicate_flow`, `rename_flow`, `revert_flow_version`, `run_flow_actions`, `set_flow_paused`, `set_variable`, `update_flow`
- **Log MCP Read & Query Operations** (`Disabled` by default): Write operations are always audited in Hubitat Logs; enabling this toggle also logs every read-only `initialize`, `tools/list`, and read/simulate tool invocation for full audit visibility.

### Ready-to-Copy `mcp_config.json`

When **Enable MCP Server** is turned on, Configuration displays a ready-to-copy **`mcp_config.json`** snippet pre-populated with your hub's local app endpoint and Bearer authorization header (supporting both `http://` and `https://`):

```json
{
  "mcpServers": {
    "hub-flow-builder": {
      "url": "http://hubitat.local/apps/api/<APP_ID>/mcp",
      "headers": {
        "Authorization": "Bearer <YOUR_TOKEN>"
      }
    }
  }
}
```

> **Tip:** Never commit your personal `access_token` to public repositories. You can rotate your token at any time under **Security & OAuth Token** below.

---

## 4. Security & OAuth Token

All `/canvas`, `/mcp`, and `/api/*` routes are protected by constant-time OAuth token verification (`MessageDigest.isEqual`), `same-origin` referrer policies, and explicit write-session separation:

- **OAuth Status Pill**: The accordion header summary pill confirms at a glance whether Hubitat OAuth is active (`OAuth Active` / `OAuth Off`).
- **Regenerate OAuth Token**: Provides a confirmation-protected action button that immediately rotates the app's OAuth `access_token`. Rotating the token revokes any previously bookmarked `/canvas` links or external `mcp_config.json` clients until updated with the new `<YOUR_TOKEN>`.

---

## 5. Logging

- **Enable Debug Logging** (`Disabled` by default): Turns on detailed diagnostic trace output across both the **Hub Flow Builder** parent app and all **Hub Flow Builder Flow** child apps in Hubitat Logs (`/logs`).
- **Automatic 30-Minute Auto-Off**: To keep your hub database clean and prevent excessive log growth, debug logging automatically disables itself **30 minutes** after being turned on. Standard operational errors, warnings, MCP write audits, and per-Flow configured logging (`Triggers` / `Actions`) continue normally.
- **Automatic Credential Redaction**: All log outputs automatically strip and redact `access_token`, `editor_key`, and sensitive query/header credentials.

---

[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · [Child Flow Status & Trace](child-flows.md) · [Visual Flow Canvas & Simulator](canvas.md) · **Configuration & MCP Server**
