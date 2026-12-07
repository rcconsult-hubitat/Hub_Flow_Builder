# Hub Flow Builder for Hubitat Elevation

**Hub Flow Builder** (`rcHubFlowBuilder`) lets you build, test, and manage your **Hubitat Elevation** automations visually on an interactive flow canvas—directly on your hub with no external servers required. Replace scattered or hard-to-read rules with clear visual flows featuring precondition gates, multi-branch logic, stateful waits, dry-run testing, version history, guided migration from **32 Hubitat rule apps**, and optional AI/MCP integration.

---

## What User Needs It Solves

1. **Seeing Complex Automations Clearly at a Glance**
   Multi-condition automations with nested `IF / ELSE-IF / ELSE` branches, hold timers (`Stays That Way`), timeouts, and loops quickly become hard to read and maintain in nested text menus. Hub Flow Builder lays out every automation automatically on a clean `Top-Down` or `Left-Right` visual canvas with live device and variable status badges.
2. **Safe Testing Before Touching Live Household Devices**
   Wondering why an automation did or didn't fire—or testing a change at night without waking the house—is effortless: run a non-destructive **Dry-Run Simulation** against live hub state to highlight the exact path your flow would take, execute individual steps on demand, or temporarily disable a single step without deleting it.
3. **Fearless Editing with Diff Preview, Version History & Automatic Backups**
   Every save shows a visual and JSON diff of your changes, keeps up to **30 compressed version snapshots per Flow** for one-click comparison or non-destructive rollback, and automatically backs up all Flows locally on your hub.
4. **Guided Consolidation from 32 Built-In & Community Rule Apps**
   Migrating years of existing automations doesn't require rebuilding them from scratch. Expanding **Import Rules etc.** automatically scans your hub across **32 Hubitat built-in and community rule apps** (`Basic Rules`, `Rule Machine`, `Room Lighting`, `Button Controllers`, `Mode Manager`, `Simple Automation Rules`, `Visual Rule Builder 2.0`, `Notifier`, `Event Engine`, `webCoRE`, and more), separates **Installed Sources** from **Not Installed Sources** with transparent numerical compatibility scores (`28` apps at `100%`), detects duplicates already migrated, and batch-imports selected rules—optionally pausing the original rule and enabling the new Flow in one step.
5. **Native Hubitat Integration & Optional AI / MCP Control**
   Each Flow is a dedicated child app that populates Hubitat's native **In Use By** list on every referenced device and Hub Variable. Power users can also enable the built-in **MCP Server** (`Read-Only` by default, or `Read-Write`) to inspect, simulate, validate, or build Flows from MCP-compatible AI assistants.

---

## Automation Capabilities

### Triggers, Gates, Branching, Waits & Actions
- **Required Expression Gate**: Optional flow-level precondition (`All True` / `Any True` with nested `AND` / `OR` / `NOT` groups) with optional **Cancel pending waits when FALSE**.
- **37 Trigger Types**:
  - **19 Binary Device Triggers** (`acceleration`, `alarm`, `carbonMonoxide`, `contact`, `door`, `gas`, `lock` with lock-code filter, `motion`, `presence`, `shock`, `smoke`, `sound`, `switch` with physical/digital filter, `tamper`, `thermostatMode`, `thermostatOperatingState`, `valve`, `water`, `windowShade`) — with `any` / `all` multi-device matching and **Stays That Way** timers.
  - **9 Numeric Device Triggers** (`battery`, `carbonDioxide`, `energy`, `humidity`, `illuminance`, `level` with physical/digital filter, `position`, `power`, `temperature`) — with comparison operators, threshold `crossingOnly`, and **Stays That Way** timers.
  - **9 Hub, Button, Schedule & Variable Triggers**: `button` (`pushed`, `held`, `doubleTapped`, `released`), `timeOfDay` (clock or `DateTime` Hub Variable), `sunriseSunset` (`±` minute offsets), `periodic` (interval or Quartz cron), `systemMode`, `hsmStatus`, `hsmAlert`, `systemStart` (hub boot), and Hub `variable` changes/comparisons.
- **36 Condition Types & Multi-Branch `IF / ELSE-IF / ELSE`**: All binary/numeric device states, `deviceActivity` (`Active Within` / `Inactive For >=`), `timeBetween` (clock/sunrise/sunset across midnight), `daysOfWeek`, `systemMode`, `hsmStatus`, `hsmAlert`, and Local/Global `variable` comparisons, converging cleanly via `merge` nodes.
- **3 Stateful Mid-Flow Wait Modes & Concurrency Control**:
  - `Delay` (fixed `h/m/s`, randomized jitter/window, or dynamic Number variable), `Wait Until Time` (clock, solar offset, or `DateTime` Hub Variable), and `Wait for Conditions` (with `Stays That Way` hold and optional `timeout` output branch), paired with per-Flow re-trigger modes (`Restart`, `Ignore`, or `Parallel`).
- **43 Action Types**:
  - **Lighting, Color, Solar CT & Mirroring**: `turnOn`, `turnOff`, `toggle`, `setLevel` (fade + variable), `adjustLevel`, `startLevelChange`, `stopLevelChange`, `setColor` (`custom`, `random`, `stepHue`, `toggle`), `setColorTemperature`, `adjustColorTemperature` (`±K`), `setCircadianCT` (continuous solar elevation Kelvin & brightness curve), `setLightEffect`, `mirrorDevices`, and named `captureDevices` / `restoreDevices`.
  - **Locks, Doors, Shades, Valves, Safety, Climate & Fans**: `lock`, `unlock`, `openShade`, `closeShade`, `setShadePosition`, `controlGarageDoor`, `controlValve`, `controlSiren`, `playChime`, `setFanSpeed` (incl. `cycleSpeed`), `pushButton`, `controlThermostat`, and `syncThermostatSensors` (with optional Virtual Thermostat wrapper sync).
  - **Notifications, TTS & Media**: `sendNotification`, `speak`, `setVolume`, and `controlPlayer` (13 transport/volume commands) with `%device%`, `%value%`, `%date%`, `%time%`, `%local.var%`, `%global.var%`, `%lowBatterySummary%`, and `%inactiveDevicesSummary%` message interpolation.
  - **Variables, Hub State, Loops, Network & I/O**: `setVariable` (Flow Local or Hub Global), `setMode`, `setHsm`, `repeatAction` (with `maxIterations`, `randomJitterSeconds` & `stopWhen`), `cancelPendingWaits`, `runFlow` (Hub Flow Builder Flow or Rule Machine rule: `run`, `pause`, `resume`, `stop`), `pingHost` (ICMP packet-loss/RTT check into optional variable), `customCommand`, `httpRequest` (`GET`/`POST`/`PUT`), `appendToFile`, `logMessage`, plus per-action `meteringMs` pacing, `randomPickCount` subset picking, and `sendTwice` hardware retry.

### Supported Rule Import Sources (32 Built-In & Community Apps)
- **100% Direct Translation (28 Sources)**: `Auto Lock`, `Basic Rules`, `Bathroom / Smarter Humidity Fan`, `Button Controllers (5.1 / 3.x / Basic)`, `Circadian / Adaptive Daylight`, `Color Animation`, `Combined Presence`, `Device Activity Check`, `Dimmer Button Controller`, `Event Engine`, `Groups and Scenes — Scene-1.2`, `Groups and Scenes — Scene Transition`, `HSM Custom Monitoring Rules`, `Mirror / Switch Bindings`, `Mode Manager`, `Motion and Mode Lighting`, `Notifier 2.0`, `Power and Energy Manager`, `Room Lighting`, `Rule Machine 5.1`, `Rule Machine Legacy (4.0 / 4.1)`, `Simple Automation Rules 1.2`, `Thermostat Controller`, `Thermostat Scheduler`, `Vacation Lighting Simulator`, `Visual Rule Builder 2.0`, `Wake-Up / Gentle Wake-Up`, and `Zone Motion Controllers`.
- **85%–95% Guided Translation with Compatibility Remarks (4 Sources)**: `Groups and Scenes — Group 2.1` (`95%`), `webCoRE` (`90%`), `Battery Monitor 2.0` (`85%`), and `Hubitat Safety Monitor (Built-In Rules)` (`85%`).

---

## How It Works

1. **Modular Parent / Child Flow Architecture**:
   - **Parent App (`Hub Flow Builder`, `oauth: true`)**: Hosts the Hubitat UI2 management dashboard, immutable `/api/asset` static CSS/JS bundles, the standalone auto-layout **Visual Flow Canvas** (`/canvas`), the 32-source rule analyzer/importer, GZIP File Manager backup/history storage, and the optional Streamable HTTP **MCP Server** (`/mcp`).
   - **Child App (`Hub Flow Builder Flow`)**: Dedicated per-Flow execution engine maintaining isolated event subscriptions, cron/solar/wait schedules, per-Flow **In Use By** device (`boundActuators` / `boundSensors`) and Hub Variable (`addInUseGlobalVar`) bindings, and a bounded 50-entry execution trace.
   - **19 `#include` Libraries**: Packaged automatically via `Hub_Flow_Builder_Libraries.zip` in HPM for fast compilation and prewarmed static UI bundles.
2. **Zero-Parse Hot Event Dispatch & GZIP History**:
   - Parsed Flow DAG documents are cached in `PARSED_DOC_CACHE` keyed by Flow revision so incoming device events evaluate conditions and actions in memory without repeated JSON parsing.
   - Per-Flow version history (`rc_flow_builder_history_<flowId>.json.gz`, up to 30 versions) and daily full-app backups (`rc_flow_builder_backup_YYYY-MM-DD.json.gz`, default `90`-day retention) are stored in Hubitat File Manager rather than bloating hub app `state`.
3. **Security & Privilege Separation**:
   - Enforces constant-time OAuth token verification (`MessageDigest.isEqual`) across all `/canvas`, `/mcp`, and `/api/*` routes, `same-origin` referrer headers, 100% local `/ui2/*` Hubitat styling assets (zero external CDNs), and a disabled-by-default MCP Server that defaults to **Read-Only** (`8` inspection/simulation tools; `9` write tools gated behind explicit opt-in).

---

## Installation

### Via Hubitat Package Manager (Recommended)
1. Open **Hubitat Package Manager (HPM)** on your hub.
2. Search for **Hub Flow Builder** (via **Search by Keywords** or **Browse by Tags**), or select **Install** -> **From a URL** and paste:
   ```text
   https://raw.githubusercontent.com/rcconsult-hubitat/Hub_Flow_Builder/main/packageManifest.json
   ```
3. Follow the prompts. HPM will install the **19 required libraries** (`Hub_Flow_Builder_Libraries.zip`) plus **Hub Flow Builder** (with **OAuth** enabled automatically) and **Hub Flow Builder Flow**.
4. Go to **Apps** -> **Add User App** -> **Hub Flow Builder** (installs immediately on open).

### Manual Installation
1. In Hubitat **Developer Tools -> Bundles**, import `Hub_Flow_Builder_Libraries.zip` (or save all 19 `HubFlowBuilder*.groovy` libraries in **Libraries Code**).
2. In **Developer Tools -> Apps Code**, import `Hub_Flow_Builder.groovy`, click **Save**, then click **OAuth** -> **Enable OAuth in App** -> **Update**.
3. Click **New App** again, import `Hub_Flow_Builder_Flow.groovy`, and click **Save**.
4. Go to **Apps** -> **Add User App** -> **Hub Flow Builder**.

---

## Configuration Reference

### Parent App — Settings (`Configure` / Gear Icon)
| Section | Setting | Default | Description |
| :--- | :--- | :--- | :--- |
| **Engine and Retention** | **Enable Flow Engine** | `Enabled` | Master switch to pause or resume all Flow executions hub-wide without modifying individual Flow states. |
| | **Backup Retention (Days)** | `90` | Days (`1` to `3,650`) to retain daily `.json.gz` Flow backup archives in Hubitat File Manager. |
| **Visual Flow Canvas** | **Show Live Device & Variable Values** | `Enabled` | Displays live device readings and variable values directly on Canvas nodes and condition inspectors. |
| **MCP Server** | **Enable Built-In MCP Server** | `Disabled` | Enables the JSON-RPC 2.0 Streamable HTTP MCP endpoint (`/mcp`) and displays a ready-to-copy `mcp_config.json` snippet. |
| | **Allow MCP Write Operations** | `Disabled` | Keeps MCP strictly `Read-Only` when off (`list`/`read`/`validate`/`simulate`); enables Flow create/update/pause/run tools when on. |
| | **Log MCP Read Operations** | `Disabled` | Logs read-only MCP tool calls in Hubitat Logs (write operations are always logged). |
| **Security & OAuth Token** | **Regenerate OAuth Token** | *Action button* | Confirmation-protected rotation of the app's OAuth `access_token` (revokes existing Canvas/MCP URLs immediately). |
| **Logging** | **Enable Debug Logging** | `Disabled` | Enables verbose diagnostic logging across Parent and Child Flows and automatically turns off after 30 minutes. |

---

## Repository Policy

This repository serves as an automated release mirror for **Hubitat Package Manager (HPM)** and is maintained directly from the author's local workspace. External Pull Requests and GitHub Issues are disabled.

## License

Released under the [MIT License](LICENSE).
