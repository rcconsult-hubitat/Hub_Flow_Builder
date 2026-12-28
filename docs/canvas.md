[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · [Child Flow Status & Trace](child-flows.md) · **Visual Flow Canvas & Simulator** · [Configuration & MCP Server](configuration.md)

---

# Visual Flow Canvas, Step-Through Simulator & Version History — Hub Flow Builder

The standalone **Visual Flow Canvas** (`/canvas` or `/canvas?flowId=<ID>`) is an interactive, auto-layout visual automation studio hosted directly on your Hubitat hub (`100%` local `/ui2/*` assets, zero external CDNs). Build multi-branch automations cleanly without wrestling with nested menus, watch live device values and active countdown rings right on the graph, dry-run logic safely in the **Interactive Step-Through Simulator**, and review diffs or roll back across **30 version snapshots**.

![Hub Flow Builder — Standalone Visual Flow Canvas](images/canvas-editor.png)

---

## Workspace Overview, Sidebar & Top Toolbar

### Collapsible Left Flow Switcher & Attributes Sidebar
- **Instant Flow Switcher & Filter**: Search and switch between any Flow on your hub (`Filter flows...`) without leaving the Canvas, with live status indicators on every Flow item.
- **Create & Duplicate**: Click **New Flow** to start a fresh graph or **Duplicate** to clone any existing Flow under a new name.
- **Collapsible `Attributes` Panel**: View the active Flow's live execution state, version, origin, device/variable counts, and schedules, or launch the **History** (30-version snapshots) and **Trace** (recent execution trace) drawers in one click.
- **Collapse Left Pane (`‹`)**: Fold the sidebar away (persisted across sessions) whenever you want maximum screen area for large multi-branch diagrams.

### Top Flow Toolbar
- **1-Click Pause / Resume Circle & Inline Flow Title**: Toggle the active Flow between **Active** and **Paused** or click its title to rename it inline.
- **Version Badge (`v1`, `v2`, ...) & Unsaved Changes Pill**: Click the version badge to open **Flow Version History**, or click the unsaved-changes pill to preview your pending diff before saving.
- **UI2 Blue Back Arrow (`←`)**: Returns directly to the [Main Dashboard](main-page.md) (prompting first if you have unsaved edits).
- **`Actions` Dropdown Menu**:
  - **Flow Operations**: **Run** (executes the Flow's actions immediately on demand), **Simulate** (opens the zero-side-effect Interactive Simulator), **Reset State** (clears pending Waits, timers, and active Repeats on this Flow), and **Duplicate...**.
  - **JSON Operations**: **Import Flows (JSON)**, **Export All Flows (JSON)**, and **Flow JSON Editor** (for power users inspecting or pasting raw Flow DAG JSON with full schema validation).
- **Delete & Save**: Confirmation-protected **Delete** button and **Save** button (with visual and JSON diff review).

---

## Auto-Layout, Live Values & Pulsing Countdown Rings

- **Crossing-Free Automatic Graph Layout (`Top-Down` vs. `Left-Right`)**: Every node you add, branch, or merge is laid out automatically via a 2-pass barycenter + subtree-width engine with fanned `IF → ELSE-IF → ELSE` branch exit ports, top-aligned rows, dead-straight 1-to-1 vertical chains, and centered branch merges. Toggle between **`Top-Down`** and **`Left-Right`** orientation at any time from the bottom-right viewport bar, or enable **Single-Lane Canvas Mode** in [Configuration](configuration.md) for compact linear Flows.
- **Manual Header Drag-to-Snap & 1-Click `Auto-Align`**: Want custom card placement? Drag any node's header bar to reposition it smoothly at `60 FPS` on a `16px` grid with live magnetic center/row dashed alignment guides (saved per orientation inside your Flow), or click **`Auto-Align`** in the bottom-right bar at any time to clear manual offsets and snap the entire diagram back to ideal alignment.
- **Zoom, Fit & Smooth Panning**: Use mouse-wheel zoom, click-and-drag canvas panning, **`-` / `+`** zoom buttons, quick zoom presets (`50%` to `200%`), or **Fit** to frame any Flow cleanly.
- **Automatic Light / Dark Theme Synchronization**: Inherits your Hubitat UI2 Light or Dark theme automatically for comfortable day or nighttime editing.
- **Live Device & Variable Values on Nodes**: When live values are enabled, Trigger, Condition, Wait, and Action cards display real-time device readings (e.g., `on`, `72%`, `21.4°C`, `closed`, `18 lx`) and current Local/Global variable values right on the Canvas.
- **Pulsing Active Countdown Rings**: Whenever a Flow is holding on a `Stays That Way` Trigger or waiting mid-Flow at a **Delay**, **Wait Until Time**, **Wait for Event**, or **Wait for Conditions** node, the active step highlights with a pulsing countdown ring and live remaining time.

---

## Required Expression Gate (Flow Precondition)

At the top of every Flow, the optional **Required Expression** card lets you define a flow-level precondition gate that must evaluate to `TRUE` before any Trigger is allowed to start the Flow:

- **Nested Boolean Logic (`AND` / `OR` / `NOT`)**: Combine any of the 37 supported Condition types using `All True (AND)`, `Any True (OR)`, and nested `AND` / `OR` / `NOT` condition groups—showing each condition's live `TRUE`/`FALSE` state inline.
- **Cancel Pending Waits When `FALSE`**: Optionally enable automatic cancellation of any in-flight Delays, Waits, or Repeat loops the instant the Required Expression transitions from `TRUE` to `FALSE` (for example, stopping an evening lighting sequence immediately if Location Mode switches to `Night` or `Away`).
- **Edge-Triggered Transition Accuracy**: Evaluates continuously as underlying devices, variables, modes, or time windows change so state transitions are tracked reliably.

---

## Node Inspector: Triggers, Conditions, Waits & Actions

Clicking any node (or any **`+`** insertion anchor on an edge or open branch tail) opens the **49-Step Searchable Insert Modal** (with one-click **Connect / Merge Branch into Existing Step** on open branch tails) or the right-hand **Node Inspector** (`Edit Step`) with searchable device pickers (starting cleanly unselected so unwanted devices are never added automatically), capability-aware parameter fields, and live validation.

### 39 Trigger Types (`OR` & `AND` Multi-Event Triggers + Parallel Trigger Lanes)
Add one or multiple Triggers per card (selectable between **`Any Event Fires (OR)`** and **`All Trigger Conditions Match (AND)`**) or add **Parallel Trigger Lanes** (`+ Add Parallel Lane`) to combine independent `OR` and `AND` trigger paths in the same Flow:
- **21 Binary, Health & Custom Attribute Device Triggers**: `acceleration`, `alarm`, `carbonMonoxide`, `contact`, `customAttribute`, `deviceHealth` (offline / inactivity monitor), `door`, `gas`, `lock` (with optional lock-code user/slot filter), `motion`, `presence`, `shock`, `smoke`, `sound`, `switch` (with `Any`, `Physical Only`, or `Digital Only` actuation filter), `tamper`, `thermostatMode`, `thermostatOperatingState`, `valve`, `water`, and `windowShade`—supporting multi-device **`Any selected device (OR)` / `All selected devices in target state (AND)`** matching and **`Stays That Way`** hold timers.
- **9 Numeric Device Triggers**: `battery`, `carbonDioxide`, `energy`, `humidity`, `illuminance`, `level` (with physical/digital filter), `position`, `power`, and `temperature`—with comparison operators (`<`, `<=`, `==`, `!=`, `>=`, `>`, `changes`), multi-device **`Any (OR)` / `All (AND)`** matching, **`crossingOnly`** threshold edge-detection (fires only when crossing the threshold rather than on every repeated sensor report), and **`Stays That Way`** hold timers.
- **9 Hub, Button, Schedule & Variable Triggers**: `button` (`pushed`, `held`, `doubleTapped`, `released` per button number), `timeOfDay` (fixed clock or `DateTime` Hub Variable), `sunriseSunset` (with `±` minute offsets), `periodic` (fixed interval with optional `atMinute` / `atTime` anchor or Quartz cron expression), `systemMode` (with optional `From Mode` filter), `hsmStatus`, `hsmAlert`, `systemStart` (hub boot), and Hub `variable` changes or comparisons.

### 37 Condition Types, Multi-Branch `IF / ELSE-IF / ELSE` & GUI Branch Merging
Route execution dynamically without deeply nested menus:
- **Rich Condition Catalog**: Check any binary or numeric device state (with per-condition **`NOT`** negation and `Any`/`All` multi-device matching), `customAttribute`, `deviceActivity` (`Active Within` / `Inactive For >=`), `timeBetween` (fixed clock or `Sunrise`/`Sunset` offsets, including overnight ranges across midnight), `daysOfWeek`, `systemMode`, `hsmStatus`, `hsmAlert`, and Flow Local or Hub Global `variable` comparisons.
- **Multi-Branch `IF / ELSE-IF / ELSE` & 1-Click GUI Branch Merging**: Add as many `ELSE-IF` branches and optional `ELSE` paths as needed, then click **`+`** at the end of any branch (or use **Next Step / Branch Target** in the Node Inspector) and pick **Connect / Merge Branch into Existing Step** to reconverge split paths cleanly into shared downstream steps without duplicating actions or editing JSON.

### 4 Stateful Waits & Flow Concurrency Modes
Pause execution mid-Flow without tying up hub threads (100% non-blocking scheduled/event callbacks):
- **`Delay`**: Wait for a fixed duration (`hours / minutes / seconds`), a randomized jitter/window, or a dynamic `Number` variable duration.
- **`Wait Until Time`**: Resume at a specific wall-clock time, `Sunrise`/`Sunset` `±` offset, or `DateTime` Hub Variable.
- **`Wait for Event`**: Subscribe dynamically until a target device, button, mode, or variable event fires—with an optional **`Timeout` output branch** so your Flow can take alternate action if the event never arrives within your deadline.
- **`Wait for Conditions`**: Wait until one or more conditions become `TRUE` with an optional **`Stays That Way`** hold duration, **Per-Mode Stays Overrides** (e.g. `20m` in Day mode vs. `5m` in Night mode in a single node), and an optional **`Timeout` branch**.
- **Per-Flow Re-Trigger Modes**: Choose how the Flow responds if a new Trigger arrives while a Wait or Repeat is already in flight:
  - **`Restart`** *(default)*: Cancels pending Waits from the earlier run and restarts cleanly from the new Trigger.
  - **`Ignore`**: Drops new Triggers while the Flow still has an active in-flight Wait or Repeat.
  - **`Parallel`**: Allows overlapping executions to proceed independently.

### 44 Action Types, Multi-Action Cards & Per-Step Controls
Perform everything from circadian lighting and appliance notifications to HTTP integrations:
- **Lighting, Mode Lighting, Color, Solar CT & Mirroring**: `turnOn`, `turnOff`, `toggle`, `setLevel` (with transition fade duration or variable level), `adjustLevel` (`±%`), `startLevelChange`, `stopLevelChange`, `setModeLighting` (collapsible per-Location-Mode cards that stay 1-line compact on `No Change` / `Turn Off` and expand clean spin-free `Level %`, `CT (K)`, and `Auto-Off (s)` fields on `Set Level / CT`), `setColor` (`custom`, `random`, `stepHue`, `toggle`), `setColorTemperature`, `adjustColorTemperature` (`±K`), `setCircadianCT` (continuous solar-elevation Kelvin & brightness curve), `setLightEffect`, `mirrorDevices`, and named `captureDevices` / `restoreDevices` snapshots.
- **Locks, Doors, Shades, Valves, Safety, Climate & Fans**: `lock`, `unlock`, `openShade`, `closeShade`, `setShadePosition`, `controlGarageDoor`, `controlValve`, `controlSiren`, `playChime`, `setFanSpeed` (including `cycleSpeed`), `pushButton`, `controlThermostat`, and `syncThermostatSensors` (with optional Virtual Thermostat wrapper sync).
- **Notifications, TTS & Media**: `sendNotification`, `speak`, `setVolume`, and `controlPlayer` (13 media transport & volume commands) with rich token interpolation: `%device%`, `%value%`, `%date%`, `%time%`, `%local.var%`, `%global.var%`, `%lowBatterySummary%`, and `%inactiveDevicesSummary%`.
- **Variables, Hub State, Loops, Network & I/O**: `setVariable` (math, string, boolean, timestamp, or device-attribute capture into Flow Local or Hub Global variables), `setMode`, `setHsm`, `repeatAction` (with `maxIterations`, `randomJitterSeconds`, and `stopWhen` exit condition), `cancelPendingWaits`, `runFlow` (control another Hub Flow Builder Flow or Rule Machine rule: `run`, `pause`, `resume`, `stop`), `pingHost` (ICMP packet-loss/RTT check into an optional variable), `customCommand` (invoke any driver command with typed parameters), `httpRequest` (`GET` / `POST` / `PUT`), `appendToFile` (write logs/CSV data to Hubitat File Manager), and `logMessage`.
- **Hardware Reliability & Multi-Action Cards**:
  - Group sequential commands into clean **Multi-Action Cards** to keep diagrams compact while re-ordering sub-actions effortlessly.
  - Configure optional **`meteringMs`** pacing between multi-device commands (preventing Zigbee/Z-Wave mesh floods), **`randomPickCount`** subset selection (great for vacation lighting), and **`sendTwice`** hardware command retry for stubborn RF devices.
- **Docked `Step actions` Drawer (`Disable`, `Execute`, `Delete`)**:
  - At the bottom of the Node Inspector, expand **Step actions** on any step to:
    - **Disable / Enable (`Disable Step`)**: Temporarily bypass a single step (clearly dimmed and badged on the Canvas) during testing or seasonal adjustments without deleting or unwiring it.
    - **Execute (`Run Action Now`)**: Fire just the selected Action step live on your hub right from the inspector to verify dimmer levels, TTS volume, custom commands, or webhooks immediately.
    - **Delete**: Remove the step cleanly while re-linking surrounding edges.

---

## Interactive Step-Through Simulator (`Actions -> Simulate`)

Testing complex `IF / ELSE-IF / ELSE` rules, overnight time windows, or multi-sensor hold timers no longer means running around the house waving at motion sensors or toggling bedroom lights at midnight. Click **`Actions -> Simulate`** in the top toolbar to open the **Interactive Simulator** drawer (`#simulatorDrawer`).

![Hub Flow Builder — Interactive Step-Through Simulator](images/canvas-simulator.png)

Everything inside the Simulator runs in an isolated **virtual sandbox** seeded with your current live hub values—**zero real device commands, notifications, variable writes, or HTTP calls are ever sent** during simulation:

1. **Virtual Sandbox Overrides**:
   - Override any referenced **device attribute** (e.g., flip a virtual contact sensor to `open`, set illuminance to `5 lx`, or set power draw to `2 W`).
   - Override **Flow Local Variables**, **Hub Global Variables**, **Location Mode** (e.g., test `Night` or `Away` during the afternoon), **HSM Status**, and the **Simulated Clock / Time of Day** (e.g., test `23:45` or `Sunrise - 15m` behavior on demand).
2. **Fire Simulated Triggers**:
   - Pick any Trigger configured on your Flow, customize its simulated incoming event payload, and watch the Required Expression gate and Trigger filter (`crossingOnly`, `Stays That Way`, physical/digital) evaluate immediately.
3. **Interactive Step-Through & Fast-Forward Waits**:
   - Step forward **one node at a time** or run continuously to the next Wait/completion.
   - Watch simulated Actions mutate your virtual sandbox state in real time (so downstream Conditions see updated virtual switch/variable states!).
   - When execution reaches a **Delay**, **Wait Until Time**, **Wait for Event**, or **Wait for Conditions**, choose whether to **Fast-Forward / Satisfy** the wait or test the **`Timeout` branch** immediately—all highlighted live on the Canvas edges and nodes.
4. **Full Step Trace & 1-Click Reset**:
   - Inspect every evaluated comparison, branch decision, token-interpolated message preview, and virtual state change in the Simulator's step trace, or click **Reset** in the Simulator header to re-sync all virtual overrides back to live hub values.

---

## Visual & JSON Diff Preview Before Save

Whenever you modify a Flow, an unsaved-changes indicator appears in the top toolbar:

- Review a clear **Visual Summary & JSON Diff Preview** of every added, modified, disabled, or deleted Trigger, Required Expression, Condition, Wait, Action, Local Variable, or Flow setting before committing your changes.
- Automated structural validation checks for disconnected nodes, missing required device/variable fields, or invalid expressions prior to saving so broken graphs cannot overwrite a working automation.

---

## 30-Snapshot Version History & 1-Click Rollback

When **Enable Flow Version History** is active in [Configuration](configuration.md), every save automatically archives a GZIP-compressed snapshot in Hubitat File Manager (`rc_flow_builder_history_<flowId>.json.gz`, retaining up to **30 versions per Flow** without consuming hub `state` memory):

- Open **History** from the left sidebar's `Attributes` footer or by clicking the toolbar version badge (`v1`, `v2`, ...).
- Browse timestamps, version numbers, step counts, and change summaries across up to 30 historical revisions.
- **Compare** any historical snapshot against your current Flow to inspect structural and JSON differences side by side.
- Click **Revert / Restore** on any snapshot to perform a **1-click non-destructive rollback**—restoring the chosen revision cleanly while preserving your history trail so you can always move forward or back with complete confidence.

---

[← Back to Overview](../README.md) · [Main Dashboard & Rule Importer](main-page.md) · [Child Flow Status & Trace](child-flows.md) · **Visual Flow Canvas & Simulator** · [Configuration & MCP Server](configuration.md)
