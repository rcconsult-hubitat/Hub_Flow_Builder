[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · **Child Flow Status & Trace** · [Visual Flow Canvas & Simulator](canvas.md) · [Configuration & MCP Server](configuration.md)

---

# Child Flow Status, Diagram Preview & Execution Trace — Hub Flow Builder

Every Flow you create or import is installed as a dedicated **Hub Flow Builder Flow** child app. Clicking any Flow's title on the [Main Dashboard](main-page.md) (or opening it directly from Hubitat's **Apps** list or a device's native **In Use By** section) opens its dedicated **Child Flow Inspection Page**—giving you live execution telemetry, an embedded diagram preview, clickable resource dependency chips, and a 50-event execution trace without entering edit mode.

![Hub Flow Builder — Child Flow Status & Execution Trace](images/child-flow.png)

---

## Header Navigation & Quick Actions

- **UI2 Blue Back Arrow (`← Back to Hub Flow Builder`)**: Returns immediately to the parent [Main Dashboard](main-page.md).
- **1-Click Pause / Resume Circle**: Click the green **Play** or amber **Pause** status circle on the first KPI card to pause or resume this Flow instantaneously without reloading the page.
- **Open in Visual Flow Canvas (`Edit`)**: Positioned directly on the Flow Diagram card, launching the standalone [Visual Flow Canvas](canvas.md) (`/canvas?flowId=<ID>`) focused on this Flow—where you can also trigger **Run Actions Now** (`Actions -> Run`) or test logic in the **Interactive Simulator**.
- **Reset Flow State (`Reset`)**: Clears any pending mid-Flow Waits, `Stays That Way` hold timers, or active `Repeat Actions` loops on this Flow with a single click while leaving all other Flows untouched.

---

## Live Execution & Gate KPI Cards

Three UI2 KPI cards at the top of the Child Flow page summarize live runtime state in real time:

1. **Execution Status & Concurrency Card**:
   - Displays the Flow's live status headline (`Active · Ready`, `Active · Gate False`, `Active · Holding Trigger`, `Running · Waiting`, `Running · Repeating`, or `Paused`) alongside the active waiting step name and a live second-by-second countdown (`... · 42s left`) whenever a Wait or hold timer is active.
   - Shows the Flow's configured **Re-Trigger Mode** (`Restart`, `Ignore Re-Triggers`, or `Parallel`) and effective **On Hub Restart Policy** (`Resume on Reboot`, `Reset Waits on Reboot`, or `Reset All on Reboot`).
   - Includes the **Reset** quick-action button on the right side of the card.
2. **Required Expression Gate Card**:
   - Shows whether the Flow's optional precondition gate is **`Disabled`**, **`TRUE`** (green shield—Triggers are armed), or **`FALSE`** (amber warning shield—Triggers are gated).
   - Summarizes current **pending waits** and **active repeats** directly underneath.
3. **Flow Steps & Last Activity Card**:
   - Displays the total step count broken down into **Triggers**, **Waits / Branches**, and **Actions**, plus the timestamp of the most recent execution trace event.

---

## Embedded Read-Only Visual Flow Diagram

Beneath the KPI cards, the **Flow Diagram** card renders an interactive, read-only live preview of the Flow's visual graph:

- Automatically sizes to fit your Flow and supports smooth panning and zooming so you can trace multi-branch `IF / ELSE-IF / ELSE` logic, Required Expressions, and Wait timeouts visually.
- Reflects live device readings, variable states, and active waiting nodes directly inside the preview.
- Click the **Edit** overlay button in the corner of the diagram at any time to open the full [Visual Flow Canvas](canvas.md) editor in a new tab.

---

## Attributes & `In Use By` Dependency Inventory

The **Attributes** card organizes complete Flow metadata and a live resource inventory across four structured columns—making it effortless to audit dependencies before changing devices, variables, modes, or linked automations:

### Flow Metadata & Runtime Counters
- **Version & Origin**: Current saved Flow version (`v1`, `v2`, ...) when Version History is enabled, plus how the Flow was created (e.g., `Visual Flow Canvas`, `Imported from Rule Machine 5.1`, `Imported from Room Lighting`, `JSON Import`, or `Duplicated`).
- **Creation Date & Last Modified**: Exact local timestamps for initial creation and latest save.
- **State, Last Triggered & Run Count**: Current execution state, timestamp of the last Trigger firing, and cumulative execution count.
- **Re-Trigger, Active Waits & Schedules**: Active concurrency policy, live wait/repeat count with remaining seconds, and upcoming scheduled firing times (fixed clock schedules, `Sunrise`/`Sunset` offsets, or periodic Quartz cron triggers—automatically marked `(Paused)` when the Flow is paused).

### Native Hubitat `In Use By` & Cross-Flow Inventory Chips
- **Devices in Use**: Count badge and clickable device chips for every sensor and actuator referenced anywhere in Triggers, Required Expressions, Conditions, Waits, or Actions. Clicking any device chip opens that device's Hubitat page (`/device/edit/<ID>`) in a new tab—and because each Flow binds its devices natively (`boundSensors` / `boundActuators`), the Flow also appears automatically under **In Use By** on every referenced Hubitat device page.
- **Tracked Attributes & Variables in Use**: Displays all monitored device attributes alongside Flow **Local Variables** and Hubitat **Hub Variables** (which are registered natively via `addInUseGlobalVar` so Hubitat's **Settings -> Hub Variables** table tracks every Flow using them).
- **Modes & HSM in Use**: Chips listing every Hubitat **Location Mode** and **Hubitat Safety Monitor (HSM)** state referenced by Triggers, Conditions, Mode Lighting tables, or Actions.
- **Linked Flows & Rules (`flowLinkGraph`)**: Powered by Hub Flow Builder's fast cached **`flowLinkGraph`** cross-reference index, displays clickable chips for every upstream or downstream Flow (or Rule Machine rule) connected via `runFlow` (`run`, `pause`, `resume`, `stop`)—letting you navigate directly between linked automations in one click without slow full-hub scans.

---

## Recent Execution Trace Accordion

At the bottom of the page, the **Recent Execution Trace** collapsible accordion records a bounded, zero-bloat ring buffer of the **50 most recent execution events** for this Flow:

- **Live Summary Badge (`.rc-meta-pill`)**: The accordion header displays a live count pill (for example, `24 events · Last: 14:32:08`) so you can see immediately whether the Flow ran recently before even expanding the trace.
- **Color-Coded Step Timeline**: Expanding the accordion reveals chronological entries showing:
  - Exact timestamp (`MM/dd HH:mm:ss` or 12-hour format matching your hub setting).
  - Color-coded category badge (`TRIGGER`, `GATE`, `CONDITION`, `WAIT`, `REPEAT`, `ACTION`, `RESET`, `WARN`, `ERROR`, or `INFO`).
  - Human-readable execution detail—including which device (`'Device Name' (#ID)`) or variable triggered the Flow, how `IF / ELSE-IF / ELSE` branches evaluated, which Wait or timeout path resumed, and which Actions executed.

---

[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · **Child Flow Status & Trace** · [Visual Flow Canvas & Simulator](canvas.md) · [Configuration & MCP Server](configuration.md)
