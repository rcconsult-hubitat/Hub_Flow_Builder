# Hub Flow Builder for Hubitat Elevation

**Hub Flow Builder** (`rcHubFlowBuilder`) lets you build, test, and manage your **Hubitat Elevation** automations visually on an interactive flow canvas—directly on your hub with no external servers required. Replace scattered or hard-to-read rules with clear visual flows featuring precondition gates, multi-branch logic, stateful waits, dry-run testing, version history, guided migration from **41 Hubitat rule sources**, and optional AI/MCP integration.

![Hub Flow Builder — Visual Flow Canvas](docs/images/canvas-editor.png)

---

## Documentation & Page Guides

| Guide | What It Covers |
| :--- | :--- |
| **[Main Dashboard & Guided Rule Importer](docs/main-page.md)** | Top quick-action bar, 3 live KPI cards with 1-click Flow Engine toggle, Flow Management table with live execution pills & hub-wide `Reset All` recovery, **41-source Guided Rule Importer** (`37` sources at `100%` compatibility), and JSON/GZIP backup management. |
| **[Child Flow Status, Diagram & Trace](docs/child-flows.md)** | Per-Flow live Execution Status & Required Expression Gate KPI cards, embedded read-only Flow diagram preview, native Hubitat **In Use By** resource & cross-Flow dependency chips (`flowLinkGraph`), and the 50-event **Recent Execution Trace**. |
| **[Visual Flow Canvas, Simulator & History](docs/canvas.md)** | Standalone `/canvas` studio (`Top-Down` / `Left-Right` crossing-free auto-layout, 1-click **`Auto-Align`**, manual header drag-to-snap alignment guides, live device/variable readings, pulsing active countdown rings), Required Expression Gates, 39 Triggers, 37 Conditions, 4 Stateful Waits, 44 Actions, **Interactive Step-Through Simulator**, visual/JSON diff preview, and **30-snapshot Version History** rollback. |
| **[Configuration & Built-In MCP Server](docs/configuration.md)** | Five collapsible UI2 settings accordions with live summary badges covering Engine & Reboot persistence (`Resume` vs. `Clear Waits` vs. `Reset Waits & Local Vars`), `3,650`-day backup retention, Canvas options, the built-in **MCP Server** (`8` Read-Only / `18` Read-Write tools + `mcp_config.json`), OAuth token rotation, and 30-min auto-off debug logging. |

---

## Key Features

1. **Seeing Complex Automations & Live Execution States Clearly at a Glance**
   Multi-condition automations with nested `IF / ELSE-IF / ELSE` branches, hold timers (`Stays That Way`), timeouts, and loops quickly become hard to read and maintain in nested text menus. Hub Flow Builder lays out every automation automatically on a crossing-free `Top-Down` or `Left-Right` visual canvas (with fanned `IF / ELSE-IF / ELSE` exit ports, 60 FPS manual header drag-to-snap alignment guides, and a 1-click **`Auto-Align`** button), complete with live device/variable values, explicit execution state pills (`Active · Ready`, `Active · Gate False`, `Running · Waiting`, `Running · Repeating`, `Active · Holding Trigger`, `Paused`), pulsing active countdown rings on in-flight steps, configurable **On Hub Restart** state persistence (`Resume` vs. `Clear Waits/Repeats`), and one-click **Reset All** / per-Flow **Reset State** recovery.
2. **Safe Interactive Step-Through Testing Before Touching Live Household Devices**
   Wondering why an automation did or didn't fire—or testing a change at night without waking the house—is effortless: open the **Interactive Step-Through Simulator** directly on the canvas to override virtual device attributes, variables, Location Mode, HSM status, or simulated clock, fire simulated Trigger events, watch actions mutate virtual sandbox state, fast-forward Delays/Waits, and step through `IF / ELSE-IF / ELSE` branches one node at a time—plus execute individual steps on demand or temporarily disable a single step without deleting it.
3. **Fearless Editing with Diff Preview, Version History & Automatic Backups**
   Every save shows a visual and JSON diff of your changes, keeps up to **30 compressed version snapshots per Flow** for one-click comparison or non-destructive rollback, and automatically backs up all Flows locally on your hub.
4. **Guided Consolidation from 41 Built-In & Community Rule Sources**
   Migrating years of existing automations doesn't require rebuilding them from scratch. Expanding **Import Rules etc.** automatically scans your hub across **41 Hubitat built-in and community rule sources** (`Basic Rules`, `Rule Machine`, `Room Lighting`, `Button Controllers`, `Day Lights`, `Mode Manager`, `Simple Automation Rules`, `Visual Rule Builder 2.0`, `Notifier`, `Event Engine`, `Advanced Button Controller`, `Better Laundry Monitor`, `Presence Plus`, `Hubitat Export/Import/Clone (.json)`, `webCoRE`, and more), separates **Installed Sources** from **Not Installed Sources** with transparent numerical compatibility scores (`37` sources at `100%`), detects duplicates already migrated, and batch-imports selected rules—optionally pausing the original rule and enabling the new Flow in one step.
5. **Native Hubitat Integration & Optional AI / MCP Control**
   Each Flow is a dedicated child app that populates Hubitat's native **In Use By** list on every referenced device and Hub Variable. Power users can also enable the built-in **MCP Server** (`Read-Only` by default, or `Read-Write`) to inspect, simulate, validate, or build Flows from MCP-compatible AI assistants.

---

## Automation Capabilities

### Triggers, Gates, Branching, Waits & Actions
- **Required Expression Gate**: Optional flow-level precondition (`All True` / `Any True` with nested `AND` / `OR` / `NOT` groups) with optional **Cancel pending waits when FALSE**.
- **39 Trigger Types**:
  - **21 Binary, Health & Custom Attribute Device Triggers** (`acceleration`, `alarm`, `carbonMonoxide`, `contact`, `customAttribute`, `deviceHealth` offline/inactivity monitor, `door`, `gas`, `lock` with lock-code filter, `motion`, `presence`, `shock`, `smoke`, `sound`, `switch` with physical/digital filter, `tamper`, `thermostatMode`, `thermostatOperatingState`, `valve`, `water`, `windowShade`) — with `any` / `all` multi-device matching and **Stays That Way** timers.
  - **9 Numeric Device Triggers** (`battery`, `carbonDioxide`, `energy`, `humidity`, `illuminance`, `level` with physical/digital filter, `position`, `power`, `temperature`) — with comparison operators, threshold `crossingOnly`, and **Stays That Way** timers.
  - **9 Hub, Button, Schedule & Variable Triggers**: `button` (`pushed`, `held`, `doubleTapped`, `released`), `timeOfDay` (clock or `DateTime` Hub Variable), `sunriseSunset` (`±` minute offsets), `periodic` (interval or Quartz cron), `systemMode`, `hsmStatus`, `hsmAlert`, `systemStart` (hub boot), and Hub `variable` changes/comparisons.
- **37 Condition Types & Multi-Branch `IF / ELSE-IF / ELSE`**: All binary/numeric device states, `customAttribute`, `deviceActivity` (`Active Within` / `Inactive For >=`), `timeBetween` (clock/sunrise/sunset across midnight), `daysOfWeek`, `systemMode`, `hsmStatus`, `hsmAlert`, and Local/Global `variable` comparisons, converging cleanly via `merge` nodes.
- **4 Stateful Mid-Flow Wait Modes & Concurrency Control**:
  - `Delay` (fixed `h/m/s`, randomized jitter/window, or dynamic Number variable), `Wait Until Time` (clock, solar offset, or `DateTime` Hub Variable), `Wait for Event` (with optional `timeout` branch), and `Wait for Conditions` (with `Stays That Way` hold and optional `timeout` output branch), paired with per-Flow re-trigger modes (`Restart`, `Ignore`, or `Parallel`).
- **44 Action Types**:
  - **Lighting, Mode Lighting, Color, Solar CT & Mirroring**: `turnOn`, `turnOff`, `toggle`, `setLevel` (fade + variable), `adjustLevel`, `startLevelChange`, `stopLevelChange`, `setModeLighting` (per-Mode dimmer/CT/color table), `setColor` (`custom`, `random`, `stepHue`, `toggle`), `setColorTemperature`, `adjustColorTemperature` (`±K`), `setCircadianCT` (continuous solar elevation Kelvin & brightness curve), `setLightEffect`, `mirrorDevices`, and named `captureDevices` / `restoreDevices`.
  - **Locks, Doors, Shades, Valves, Safety, Climate & Fans**: `lock`, `unlock`, `openShade`, `closeShade`, `setShadePosition`, `controlGarageDoor`, `controlValve`, `controlSiren`, `playChime`, `setFanSpeed` (incl. `cycleSpeed`), `pushButton`, `controlThermostat`, and `syncThermostatSensors` (with optional Virtual Thermostat wrapper sync).
  - **Notifications, TTS & Media**: `sendNotification`, `speak`, `setVolume`, and `controlPlayer` (13 transport/volume commands) with `%device%`, `%value%`, `%date%`, `%time%`, `%local.var%`, `%global.var%`, `%lowBatterySummary%`, and `%inactiveDevicesSummary%` message interpolation.
  - **Variables, Hub State, Loops, Network & I/O**: `setVariable` (Flow Local or Hub Global), `setMode`, `setHsm`, `repeatAction` (with `maxIterations`, `randomJitterSeconds` & `stopWhen`), `cancelPendingWaits`, `runFlow` (Hub Flow Builder Flow or Rule Machine rule: `run`, `pause`, `resume`, `stop`), `pingHost` (ICMP packet-loss/RTT check into optional variable), `customCommand`, `httpRequest` (`GET`/`POST`/`PUT`), `appendToFile`, `logMessage`, plus per-action `meteringMs` pacing, `randomPickCount` subset picking, and `sendTwice` hardware retry.

### Supported Rule Import Sources (41 Built-In & Community Sources)
- **100% Direct Translation (37 Sources)**: `Advanced Button Controller (ABC)`, `Auto Lock`, `Auto Off / Smart Switch Timer`, `Basic Rules`, `Bathroom / Smarter Humidity Fan`, `Better Laundry Monitor / Appliance Cycle Monitor`, `Button Controllers (5.1 / 3.x / Basic)`, `Circadian / Adaptive Daylight`, `Color Animation`, `Combined Presence`, `Day Lights`, `Device Activity Check`, `Dimmer Button Controller`, `Event Engine`, `Groups and Scenes — Scene-1.2`, `Groups and Scenes — Scene Transition`, `Holiday Lighting / Lighting Effects`, `HSM Custom Monitoring Rules`, `Hubitat Export/Import/Clone (.json)`, `HVAC / Window Contact Auto-Off`, `Mirror / Switch Bindings`, `Mode Manager`, `Motion and Mode Lighting`, `Notifier 2.0`, `One At A Time / Mutual-Exclusion Switches`, `Power and Energy Manager`, `Presence Plus`, `Room Lighting`, `Rule Machine 5.1`, `Rule Machine Legacy (4.0 / 4.1)`, `Simple Automation Rules 1.2`, `Thermostat Controller`, `Thermostat Scheduler`, `Vacation Lighting Simulator`, `Visual Rule Builder 2.0`, `Wake-Up / Gentle Wake-Up`, and `Zone Motion Controllers`.
- **85%–95% Guided Translation with Compatibility Remarks (4 Sources)**: `Groups and Scenes — Group 2.1` (`95%`), `webCoRE` (`90%`), `Battery Monitor 2.0` (`85%`), and `Hubitat Safety Monitor (Built-In Rules)` (`85%`).

---

## How It Works

### 1. Modular Parent / Child Flow Architecture
- **Parent App (`Hub Flow Builder`, `oauth: true`)**: Hosts the Hubitat UI2 management dashboard, immutable `/api/asset` static CSS/JS bundles, the standalone auto-layout **Visual Flow Canvas** (`/canvas`), the 41-source rule analyzer/importer, GZIP File Manager backup/history storage, and the optional Streamable HTTP **MCP Server** (`/mcp`).
- **Child App (`Hub Flow Builder Flow`)**: Dedicated per-Flow execution engine maintaining isolated event subscriptions, cron/solar/wait schedules, per-Flow **In Use By** device (`boundActuators` / `boundSensors`) and Hub Variable (`addInUseGlobalVar`) bindings, and a bounded 50-entry execution trace.
- **21 `#include` Libraries**: Packaged automatically via `Hub_Flow_Builder_Libraries.zip` in HPM for fast compilation and prewarmed static UI bundles.

### 2. Zero-Parse Hot Event Dispatch & GZIP History
- Parsed Flow DAG documents are cached in `PARSED_DOC_CACHE` keyed by Flow revision so incoming device events evaluate conditions and actions in memory without repeated JSON parsing.
- Per-Flow version history (`rc_flow_builder_history_<flowId>.json.gz`, up to 30 versions) and daily full-app backups (`rc_flow_builder_backup_YYYY-MM-DD.json.gz`, default `90`-day retention) are stored in Hubitat File Manager rather than bloating hub app `state`.

### 3. Security & Privilege Separation
- Enforces constant-time OAuth token verification (`MessageDigest.isEqual`) across all `/canvas`, `/mcp`, and `/api/*` routes, `same-origin` referrer headers, 100% local `/ui2/*` Hubitat styling assets (zero external CDNs), and a disabled-by-default MCP Server that defaults to **Read-Only** (`8` inspection/simulation tools; `10` write tools including `duplicate_flow` gated behind explicit opt-in).

---

## Hub Footprint, Memory & Storage

| Resource | Footprint & Bounds |
| :--- | :--- |
| **Code & HPM Bundle Size** | `2` Apps (Parent + Child Flow) + `21` `#include` Libraries — **`2,322 KB` (`2.27 MB`)** Groovy source (`42,341` lines covering the Visual Canvas, Step-Through Simulator, 41-Source Importer, and MCP Server; **`~412 KB`** compressed HPM library `.zip`) |
| **File Manager Disk Storage** | **`0 KB` required for Flow execution**; optional per-Flow GZIP version history (`rc_flow_builder_history_<id>.json.gz`, capped at `30` versions = **`~2–8 KB` per Flow**) and optional daily GZIP full-app backups (`~5–25 KB` per archive, `90`-day default retention) |
| **App `state` & Steady-State RAM** | **`~10–25 KB`** Parent `state` + **`~4–12 KB`** per Child Flow `state` (Flow DAG JSON + bounded `50`-event trace); on-demand UI bundle caching with **15-minute idle cache eviction** drops cached UI HTML/CSS/JS strings to **`0 KB`** when the editor is closed (`< 50 KB` live heap per additional Flow). *Platform compile note:* compiling all `21` Groovy libraries during HPM install/update expands Hubitat's committed JVM OS memory (`freeOSMemory`) by `~50–80 MB` during `groovyc` compilation |
| **Background CPU & Timers** | Purely event-driven subscriptions and single next-wakeup timer scheduling per active Flow (`0` polling loops when idle; background dashboard/canvas tab status polling pauses when hidden) |

---

## Installation

### Via Hubitat Package Manager (Recommended)
1. Open **Hubitat Package Manager (HPM)** on your hub.
2. Search for **Hub Flow Builder** (via **Search by Keywords** or **Browse by Tags**), or select **Install** -> **From a URL** and paste:
   ```text
   https://raw.githubusercontent.com/rcconsult-hubitat/Hub_Flow_Builder/main/packageManifest.json
   ```
3. Follow the prompts. HPM will install the **21 required libraries** (`Hub_Flow_Builder_Libraries.zip`) plus **Hub Flow Builder** (with **OAuth** enabled automatically) and **Hub Flow Builder Flow**.
4. Go to **Apps** -> **Add User App** -> **Hub Flow Builder** (installs immediately on open).

### Manual Installation
1. In Hubitat **Developer Tools -> Bundles**, import `Hub_Flow_Builder_Libraries.zip` (or save all 21 `HubFlowBuilder*.groovy` libraries in **Libraries Code**).
2. In **Developer Tools -> Apps Code**, import `Hub_Flow_Builder.groovy`, click **Save**, then click **OAuth** -> **Enable OAuth in App** -> **Update**.
3. Click **New App** again, import `Hub_Flow_Builder_Flow.groovy`, and click **Save**.
4. Go to **Apps** -> **Add User App** -> **Hub Flow Builder**.

---

## Configuration Reference

| Section | Setting | Default | Description |
| :--- | :--- | :--- | :--- |
| **Engine and Retention** | **Enable Automation Engine** | `Enabled` | Master switch to pause or resume all Flow executions hub-wide without modifying individual Flow states. |
| | **On Hub Restart / Reboot** | `Resume` | Controls whether active Waits, Stays holds, and Repeats resume after a hub reboot (`Resume`, `Clear in-flight waits & repeats on hub restart`, or `Clear waits, repeats & reset local variables on hub restart`), with optional per-Flow overrides. |
| | **Backup Retention (Days)** | `90` | Days (`1` to `3,650`) to retain daily `.json.gz` Flow backup archives in Hubitat File Manager. |
| | **Enable Flow Version History** | `Enabled` | Records up to 30 compressed per-Flow version snapshots on save for visual/JSON diffing and 1-click rollback. |
| **Visual Flow Canvas** | **Show Device / Attribute Current Values in Canvas Boxes** | `Enabled` | Displays live device readings and variable values directly on Canvas nodes and condition inspectors. |
| | **Single-Lane Canvas Mode** | `Disabled` | Renders sequential nodes in a compact single lane when possible instead of separate parallel trigger lanes. |
| | **Verbose Flow Status Pills (Show Full Active Step Title)** | `Disabled` | Shows expanded execution status text (`Active · Ready`, `Active · Gate False`, active step title, and countdown) on Flow status pills. |
| | **Consolidate Imported Actions into Multi-Action Cards** | `Enabled` | Groups consecutive imported actions into cleaner multi-action Canvas nodes during rule migration. |
| **MCP Server** | **Enable MCP Server** | `Disabled` | Enables the JSON-RPC 2.0 Streamable HTTP MCP endpoint (`/mcp`) and displays a ready-to-copy `mcp_config.json` snippet. |
| | **Allow MCP Create, Write & Delete Operations** | `Disabled` | Keeps MCP strictly `Read-Only` when off (`list`/`read`/`validate`/`simulate`); enables Flow create/update/pause/run tools when on. |
| | **Log MCP Read & Query Operations** | `Disabled` | Logs read-only MCP tool calls in Hubitat Logs (write operations are always logged). |
| **Security & OAuth Token** | **Regenerate OAuth Token** | *Action button* | Confirmation-protected rotation of the app's OAuth `access_token` (revokes existing Canvas/MCP URLs immediately). |
| **Logging** | **Enable Debug Logging** | `Disabled` | Enables verbose diagnostic logging across Parent and Child Flows and automatically turns off after 30 minutes. |

---

## Troubleshooting, Upgrades & Data Preservation

- **In-Place HPM Upgrades**: Updating via Hubitat Package Manager preserves all Child Flows, local variables, in-flight Waits/Repeats, OAuth/MCP tokens, version history snapshots, and File Manager backups automatically. See [CHANGELOG.md](CHANGELOG.md) for release history.
- **Uninstallation & Data Preservation**: Removing the app cleanly deletes Child Flow instances, unschedules timers, unsubscribes device events, unregisters **In Use By** Global Variables, and clears all static caches and `state` while **intentionally leaving `rc_flow_builder_*.json.gz` history and backup archives intact in Hubitat File Manager** so you can re-import your Flows later (delete manually in **Settings → File Manager** only if you want to purge backups).
- **Hub `freeOSMemory` After Install vs. Steady-State Flow Footprint**: Because Hub Flow Builder compiles `21` modular `#include` libraries (`36,572` library lines / `42,341` total lines), Hubitat's JVM expands its committed OS heap during HPM installation/updates (`~50–80 MB` drop in `freeOSMemory`), which is normal JVM metaspace/heap behavior on Hubitat; static UI bundles automatically evict after `15` minutes of editor inactivity, and each additional Child Flow adds `< 50 KB` of live memory.
- **Recovering Stuck Waits, TLS & Hub Login Security**: Use **Reset State** on an individual Flow or **Reset All** on the Main Dashboard to clear any pending Waits, Repeats, or `Stays` timers in one click. Standalone `/canvas` and `/mcp` OAuth endpoints work seamlessly over both `http://` and `https://` whether Hub Login Security is enabled or disabled.

---

## Repository Policy

This repository is a read-only release mirror maintained from the author's local workspace for **Hubitat Package Manager (HPM)** distribution. External Pull Requests and GitHub Issues are disabled.

## License

Released under the [MIT License](LICENSE).
