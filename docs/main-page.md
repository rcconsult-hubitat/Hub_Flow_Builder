[← Back to Overview](../README.md) · **Main Dashboard & Rule Importer** · [Child Flow Status & Trace](child-flows.md) · [Visual Flow Canvas & Simulator](canvas.md) · [Configuration & MCP Server](configuration.md)

---

# Main Dashboard & Guided Rule Importer — Hub Flow Builder

The **Hub Flow Builder** main page is your central command center for monitoring every automation on your hub, toggling or resetting in-flight executions, migrating existing rules from **41 built-in and community Hubitat sources**, and managing backups.

![Hub Flow Builder — Main Dashboard](images/main-page.png)

---

## Top Action Bar

Located in the upper-right corner of the page, the quick-action bar provides one-click access to essential tools from anywhere on the dashboard:

- **Overview & Quick Guide (`?`)**: Opens an inline quick-start guide summarizing engine controls, Flow creation and duplication, the Interactive Step-Through Simulator, 41-source rule migration, and backup management.
- **Open Visual Flow Canvas**: Launches the standalone fullscreen [Visual Flow Canvas](canvas.md) (`/canvas`) in a new browser tab so you can build, edit, or simulate Flows side by side with your hub dashboard.
- **Open Hubitat File Manager**: Opens Hubitat's built-in File Manager (`/hub/fileManager`) where daily compressed Flow backups (`rc_flow_builder_backup_YYYY-MM-DD.json.gz`) and per-Flow version history archives (`rc_flow_builder_history_<flowId>.json.gz`) are stored locally on your hub.
- **Flow Engine Settings (`Gear`)**: Navigates directly to [Configuration & MCP Server](configuration.md) to manage engine behavior, hub-restart recovery policies, Canvas display options, OAuth security, and AI/MCP access.

---

## At-a-Glance KPI Cards & Live Status Strip

Three summary cards at the top of the page show live hub health and give you immediate hub-wide control:

1. **Flow Engine & Devices Available**:
   - **1-Click Flow Engine Toggle (`Bolt` button)**: Click the green or red circular bolt icon to pause or resume the entire Hub Flow Builder automation engine hub-wide without altering individual Flow pause states—ideal during maintenance, device pairing, or troubleshooting.
   - **Device & Active Flow Counter**: Displays the total number of hub devices available to your Flows (all hub devices are available automatically without manual authorization lists) alongside the count of active event-driven Flows.
   - **Configure Button**: Opens the [Configuration](configuration.md) page directly from the card.
2. **Flows Summary**:
   - Displays your total installed Flow count alongside a live breakdown of how many Flows are currently **active**, **in-flight** (mid-delay, hold timer, repeat loop, or event wait), or **paused**.
3. **Backup Days Stored & MCP Status**:
   - Shows how many daily compressed `.json.gz` backup archives are currently retained in Hubitat File Manager and displays the current state of the built-in MCP Server (`MCP Server disabled`, `MCP Server (Read-Only)`, or `MCP Server (Read & Write)`).

Directly beneath the three KPI cards, a **live status strip** summarizes available hub devices, the current Hubitat **Location Mode**, the timestamp of the **last automatic backup**, **MCP Server** mode, and your active **backup retention window**.

---

## Flow Management Table

The **Flow Management** accordion (open by default) lists all of your Flows alphabetically with live execution telemetry, instant search/filtering, and one-click controls.

### Live Execution Status Pills

Every Flow row displays an explicit, non-truncating live status pill so you can tell immediately what each automation is doing without opening logs:

| Status Pill | Compact Mode | What It Means |
| :--- | :--- | :--- |
| **`Active · Ready`** | `Ready` | The Flow is enabled, its Required Expression (if configured) is satisfied, and it is armed for its next Trigger event. |
| **`Active · Gate False`** | `Gated` | The Flow is enabled, but its Required Expression precondition is currently `FALSE`, preventing Triggers from firing until the gate becomes `TRUE`. |
| **`Active · Holding Trigger`** | `Waiting` | A Trigger with a **Stays That Way** hold duration has fired and is counting down before advancing into the Flow body. |
| **`Running · Waiting`** | `Waiting` | Execution is paused mid-Flow at a stateful **Delay**, **Wait Until Time**, **Wait for Event**, or **Wait for Conditions** step (showing the active step title and remaining countdown when **Verbose Status Labels** is enabled). |
| **`Running · Repeating`** | `Repeating` | The Flow is actively iterating inside a **Repeat Actions** loop until its iteration cap or `stopWhen` condition is reached. |
| **`Paused`** | `Paused` | The individual Flow (or master Flow Engine) is paused; subscriptions and scheduled triggers will not execute actions until resumed. |

### Search, Filter, Sort & Bulk Recovery Controls

- **Search, Filter & Sort**: Quickly narrow large automation libraries by Flow name, execution status, origin, or device/variable usage, sorted alphabetically with Nordic/locale awareness (`A–Z, Æ, Ø, Å`).
- **Bulk Controls (`All On`, `All Off`, `Reset All`)**:
  - **All On / All Off**: Resume all paused Flows or pause all active Flows across the hub in one click.
  - **Reset All**: Hub-wide recovery button that immediately clears pending mid-Flow Waits, active Repeat loops, and `Stays That Way` hold timers across every Flow on the hub (with an option to reset Flow Local Variables).

### Per-Flow Row Actions

Each Flow row supports fast, zero-reload management:

- **Status Circle (`Play` / `Pause`)**: Click the left status icon on any row to pause or resume that Flow immediately.
- **Flow Title Link**: Click the Flow's name to open its dedicated [Child Flow Status & Trace](child-flows.md) page, featuring a live read-only diagram preview, **In Use By** device/variable inventory, and execution trace.
- **Edit (Open Visual Flow Canvas)**: Opens the Flow directly in the [Visual Flow Canvas](canvas.md) (`/canvas?flowId=<ID>`) for visual editing or interactive step-through simulation.
- **Duplicate**: Clones the Flow—including all Triggers, Required Expressions, branches, Waits, Actions, and Local Variables—under a new name.
- **Reset**: Clears any in-flight Waits, timers, or Repeat loops on that specific Flow without affecting other automations.
- **Delete**: Confirmation-protected removal of the Child Flow and its runtime subscriptions.

### Create New Flow

At the bottom of **Flow Management**, the **Create New Flow** bar lets you start a new automation in seconds:

- Enter a descriptive Flow name (or leave blank to auto-name) and click **Save** to add it to the list, or click **Save and Open Flow** to create it and jump straight into the [Visual Flow Canvas](canvas.md).
- Click **Duplicate...** to pick any existing Flow as a template, preview and edit the new title, and save a ready-to-customize copy.

---

## Guided Rule Importer (41 Built-In & Community Sources)

Expanding the **Import Rules etc.** accordion launches Hub Flow Builder's live hub rule scanner and migration assistant—letting you consolidate scattered automations into clean visual Flows without rebuilding logic by hand.

![Hub Flow Builder — 41-Source Guided Rule Importer](images/main-page-importer.png)

### Installed vs. Not Installed Sources & Compatibility Scores

- **Automatic Hub Scan**: On open, the importer scans your hub across **41 supported Hubitat built-in and community automation apps** and organizes them into two clear tabs:
  - **Installed Sources**: Apps currently present on your hub, displaying whether each source is **Native** or **Community**, how many rules/instances were discovered, direct links to official app documentation, and a numerical **Compatibility Score**.
  - **Not Installed Sources**: Full reference catalog of all remaining supported apps (plus offline **Hubitat Export/Import/Clone (`.json`)** file upload) so you can inspect translation coverage before installing or uploading exported rule files.
- **Transparent Numerical Compatibility Scores**:
  - **37 Sources at `100%` Direct Translation**: `Advanced Button Controller (ABC)`, `Auto Lock`, `Auto Off / Smart Switch Timer`, `Basic Rules`, `Bathroom / Smarter Humidity Fan`, `Better Laundry Monitor / Appliance Cycle Monitor`, `Button Controllers (5.1 / 3.x / Basic)`, `Circadian / Adaptive Daylight`, `Color Animation`, `Combined Presence`, `Day Lights`, `Device Activity Check`, `Dimmer Button Controller`, `Event Engine`, `Groups and Scenes — Scene-1.2`, `Groups and Scenes — Scene Transition`, `Holiday Lighting / Lighting Effects`, `HSM Custom Monitoring Rules`, `Hubitat Export/Import/Clone (.json)`, `HVAC / Window Contact Auto-Off`, `Mirror / Switch Bindings`, `Mode Manager`, `Motion and Mode Lighting`, `Notifier 2.0`, `One At A Time / Mutual-Exclusion Switches`, `Power and Energy Manager`, `Presence Plus`, `Room Lighting`, `Rule Machine 5.1`, `Rule Machine Legacy (4.0 / 4.1)`, `Simple Automation Rules 1.2`, `Thermostat Controller`, `Thermostat Scheduler`, `Vacation Lighting Simulator`, `Visual Rule Builder 2.0`, `Wake-Up / Gentle Wake-Up`, and `Zone Motion Controllers`.
  - **4 Sources at `85%–95%` Guided Translation**: `Groups and Scenes — Group 2.1` (`95%`), `webCoRE` (`90%`), `Battery Monitor 2.0` (`85%`), and `Hubitat Safety Monitor (Built-In Rules)` (`85%`), complete with hoverable compatibility remarks explaining any platform-specific nuances (such as Zigbee group messaging vs. explicit device targeting).

### Duplicate Detection & One-Step Batch Migration

Selecting any installed source (or uploading a Hubitat Export/Import/Clone `.json` file) populates the **Import Candidates** table:

- **Duplicate Detection**: Rules that have already been migrated to Hub Flow Builder are automatically badged so you never accidentally create duplicate automations running in parallel.
- **Per-Rule Analysis Preview**: Inspect discovered triggers, conditions, actions, and translation notes before importing.
- **Batch Cutover Options**: Select one, several, or all candidate rules and choose your cutover behavior in a single batch action:
  - **Pause source rule after import**: Automatically pauses the original Hubitat rule (where supported by the source app) so both rules do not fire twice for the same event.
  - **Enable new Flow immediately**: Choose whether newly imported Flows start **Paused** (safe default for reviewing or simulating on the Canvas first) or **Active** right away.

---

## File Management & Daily Backups

Expanding the **File Management** accordion provides portable JSON bundle export/import and local hub GZIP backup administration:

- **Export Flows (`Export to JSON`)**: Downloads all configured Flows, DAG node/edge layouts, Required Expressions, and Local Variable definitions as a single portable UTF-8 `.json` bundle for off-hub safekeeping or hub-to-hub migration.
- **Import Flows (`Import from JSON`)**: Upload a previously exported Hub Flow Builder `.json` bundle or a native Hubitat *Export/Import/Clone* `.json` file. Imported Flows default to **Paused** unless enabled during import so you can verify device mappings safely.
- **Local Daily GZIP Backups (Hubitat File Manager)**:
  - Hub Flow Builder automatically writes compressed daily archives (`rc_flow_builder_backup_YYYY-MM-DD.json.gz`) to local Hubitat File Manager storage without bloating hub app `state` memory.
  - Trigger an immediate on-demand snapshot (**Backup Now**), restore from stored backups, or prune older backup archives according to your configured retention window (default `90` days, configurable up to `3,650` days in [Configuration](configuration.md)).

---

[← Back to Overview](../README.md) · **Main Dashboard & Rule Importer** · [Child Flow Status & Trace](child-flows.md) · [Visual Flow Canvas & Simulator](canvas.md) · [Configuration & MCP Server](configuration.md)
