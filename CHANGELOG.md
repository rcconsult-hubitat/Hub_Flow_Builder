# Changelog — Hub Flow Builder

All notable user-facing changes to **Hub Flow Builder** (`rcHubFlowBuilder`) are documented in this file.

## [1.3.0] - 2026-12-28

### Added
- **Crossing-Free Auto-Layout, Manual Snap-Drag & `Auto-Align`**: Upgraded the `/canvas` graph layout engine with 2-pass barycenter crossing minimization, subtree-width column reservation, fanned `IF / ELSE-IF / ELSE` branch exit ports, corner `+ Add Branch` controls, `60 FPS` manual header drag-to-snap (`16px` grid + live magnetic center/row dashed guides persisted per layout direction), and a 1-click **`Auto-Align`** button in the viewport bar.
- **Threshold Crossing Toggle on Variable Triggers**: Exposed the `crossingOnly` threshold edge-detection checkbox directly in the Node Inspector for numeric Hub Variable Triggers.

### Changed
- Redesigned **Set Lighting by Mode** (`Per-Mode Lighting`) in the Node Inspector into collapsible mode cards—keeping `No Change` and `Turn Off` modes on compact 1-line rows while giving `Set Level / CT` modes spacious spin-free `Level %`, `CT (K)`, and `Auto-Off (s)` inputs.
- Improved button, pill, dropdown, and search-box text fit across the Visual Canvas toolbar, Node Inspector, Step-Through Simulator, Main Dashboard KPI cards (`lg:col-4`), and **Import Rules etc.** source filter.

### Fixed
- Variable comparison and device-capture dropdowns in the Node Inspector now start with an explicit `-- Select Device --` prompt rather than visually showing the 1st alphabetical device before selection, and visual Diff cards now include **On Hub Restart** policy changes.

## [1.2.3] - 2026-12-27

### Added
- **GUI Branch Merging (`Connect / Merge to Existing Step`)**: Clicking **`+`** at the end of any open `IF / ELSE-IF / ELSE` or parallel branch now offers one-click **Connect / Merge Branch into Existing Step** targets (with automatic DAG cycle prevention), complemented by **Next Step / Branch Target** connection dropdowns in the Node Inspector—no JSON editing needed to reconverge split paths.
- **Per-Trigger & Multi-Tab `AND` / `OR` Trigger Matching**: Exposed **Multi-Device Match Mode** (`Any selected device (OR)` vs. `All selected devices in target state (AND)`) and threshold **`crossingOnly`** controls in the Trigger Inspector, plus **`AND` / `OR` Trigger Card Event Matching** across multi-event Trigger tabs so a single Flow can combine independent `OR` and `AND` trigger paths via Parallel Trigger Lanes.
- **Per-Mode Turn-Off & Inactivity Durations (`Set Lighting by Mode` & `Wait for Conditions`)**: Added optional per-Mode **Auto-Off (s)** durations directly inside the **Set Lighting by Mode** table and optional **Per-Mode Stays Overrides** on **Wait for Conditions**, allowing mode-dependent turn-off/inactivity delays without creating separate `IF / ELSE-IF` branches.
- **Searchable 49-Step Insert Modal & Main Dashboard Flow Filter**: Expanded the **`+` Insert Step** modal to list all **44 Actions, 4 Waits, and Decision Branch** (`49` steps sorted `A–Z`) with instant search and category pills, added a **Main Dashboard Flow Search & Status Filter** bar, exposed Virtual Thermostat wrapper sync fields on `syncThermostatSensors` and per-condition `NOT` toggles, and added unreachable/disconnected step validation on Save.

### Changed
- **No Unwanted 1st-Device Pre-Selection on New Flows or Steps**: Creating a blank Flow or inserting/switching Triggers, Actions, Waits, or Conditions now starts with **no devices pre-selected (`Select device(s)...`)** instead of automatically selecting the first alphabetical matching device, eliminating accidental device inclusion.
- **Leaner Hub Memory Management & Clarified Live Mode Labels**: Switched Canvas, Importer, Configuration, and Child Flow static UI bundles to on-demand generation with automatic **15-minute idle cache eviction** (freeing cached UI asset strings back to `0 KB` in JVM heap when the editor is closed), and clarified Condition card live mode labels (`System Mode (now: <Mode>) is in:`).

### Fixed
- **Child Flow Debug `logMessage` Action & Dead Condition Renderer Cleanup**: Fixed a `MissingMethodException` when a Child Flow executed a `Write to Hubitat Logs` (`logMessage`) action at `debug` level (`parent?.isDebugEnabled()`), prevented background Child Flow device events from re-triggering Parent UI static cache prewarms after idle eviction, and removed dead duplicate condition-renderer branches in the Canvas UI.

## [1.2.2] - 2026-12-23

### Changed
- **Static Cache Prewarm, Logging & Documentation Polish**: Added `config_css` and `child_css` warmth tracking to `isStaticCacheWarm()`, gated `logMessage` debug actions on the Flow debug toggle, hardened File Manager backup housekeeping error logging, and aligned Configuration guide section notes.

### Fixed
- **Smooth Flicker-Free Off-State Color Restore (`restoreDevices`)**: Restoring colour/CT lights that were originally **Off** before a temporary colour alert now fades the lights smoothly to **Off** first and silently pre-stages their previous Color Temperature or Hue/Saturation after the hardware fade completes—eliminating brief warm-white/colour flashes, mid-fade cutoffs, and redundant `sendTwice` `off()` command-retry warnings.

## [1.2.1] - 2026-12-17

### Added
- **Live Accordion Summary Badges, UI2 Back Navigation & Page Guides**: Upgraded Parent Configuration sections and Child Flow `Recent Execution Trace` with live `.rc-meta-pill` summary badges, unified UI2 primary-blue back arrows across Configuration, Child Flows, and Visual Flow Canvas, hardened SPA exit cleanup, and added multi-page `docs/` user guides with screenshots.

### Changed
- **5.5x Faster Child Flow Page Loads**: Cached cross-flow link indexing (`flowLinkGraph`) in memory with automatic mutation invalidation so Child Flow overview pages open without scanning sibling Flow documents on every render.

## [1.2.0] - 2026-12-15

### Added
- **Guided Migration Expanded from 32 to 41 Hubitat Rule Sources (`37` at `100%`)**: Added dedicated translators for `Advanced Button Controller (ABC)`, `Auto Off / Smart Switch Timer`, `Better Laundry Monitor`, `Day Lights`, `Holiday Lighting`, `HVAC / Window Contact Auto-Off`, `One At A Time`, `Presence Plus`, and offline **Hubitat Export/Import/Clone (`.json`)** rule files, with optional multi-action card consolidation and unified post-import flow optimization.
- **Interactive Step-Through Simulator, Duplicate Flow & Reboot Recovery**: Added an on-canvas **Interactive Step-Through Simulator** (`Start`, `Step`, `Run to Wait`, `Auto-Play`, `Full Path` with virtual device, variable, Mode, HSM, and clock overrides), 1-click **Duplicate Flow** across the dashboard, Canvas, and built-in MCP Server (`duplicate_flow`), configurable **On Hub Restart** state persistence (`Resume` vs. `Clear Waits/Repeats`), and 1-click **Reset State** / **Reset All** recovery controls.
- **New Triggers, Conditions, Waits & Actions (`39` / `37` / `4` / `44`)**: Added **Custom Attribute** triggers and conditions, **Device Health** offline/inactivity triggers, **Wait for Event** mid-flow waits, **Set Mode Lighting** per-Mode lighting tables, and per-action delay offsets.

### Changed
- **Hubitat UI2 / PrimeVue Canvas Upgrade & Modular Split**: Upgraded all Canvas Inspector toggles, device pickers, Variables Manager selects, Simulator controls, and Reset dialogs to native Hubitat UI2 / PrimeVue `.p-inputswitch` and `.p-dropdown` components, standardized UI2 typography, pills, and Nordic (`A–Z, æ, ø, å`) sorting, and modularized Canvas History and Simulator into dedicated libraries (`21` total `#include` libraries).

## [1.1.1] - 2026-12-07

### Changed
- **Faster Dashboard, Flow Overview & Canvas Page Loads**: Externalized static stylesheets and scripts across the main dashboard, **Flow Engine Settings**, individual Flow overview pages, and the **Visual Flow Canvas** into browser-cached `/api/asset` bundles with instant in-app re-mounting and anti-flash critical styling—cutting warm dashboard and Flow page HTML downloads and response times to ~`150–360 ms`.
- **Smoother In-App Navigation & Status Polling**: Added change-signature diffing on dashboard Flow list refreshes so idle 8-second background polls never rebuild unchanged Flow rows mid-click, cleaned up background polling timers, theme observers, and cross-tab sync listeners across SPA transitions, precompiled child-page display patterns for lower hub CPU overhead, and aligned built-in MCP server version metadata with `v1.1.1`.

## [1.1.0] - 2026-12-07

### Added
- **New Lighting, Network & Vacation Simulation Actions (43 Total Actions)**: Added **Set Circadian Solar CT** (`setCircadianCT`), **Adjust Color Temp (±K)** (`adjustColorTemperature`), and **ICMP Ping Host / IP** (`pingHost`), along with randomized delay/repeat jitter (`randomJitterSeconds`, `randomUpTo`), random device subset selection (`randomPickCount`), and 150 ms hardware command retry (`sendTwice`).

### Changed
- **Streamlined Rule Import UI**: Expanding **Import Rules etc.** now scans your installed Hubitat rules automatically without manual clicks, organizes all 32 supported apps into separate **Installed Sources** and **Not Installed Sources** lists (with **Not Installed Sources** minimized by default), and displays direct documentation links, Native/Community rule counts, numerical **Compatibility** percentages, and concise **Compatibility remarks** with hover breakdowns (`Covered`, `Not covered`, and `Workaround`) in compact 10-row scrollable tables.
- **Higher Rule Migration Fidelity (28 of 32 Apps Now at 100%)**: Upgraded direct rule translation from 15 to **28 Hubitat apps at 100% compatibility**—including `Room Lighting`, `Rule Machine 5.1 & Legacy`, `Motion and Mode Lighting`, `Groups and Scenes (Scene-1.2 & Scene Transition)`, `Thermostat Controller`, `Thermostat Scheduler`, `Zone Motion Controllers`, `Circadian / Adaptive Daylight`, `Dimmer Button Controller`, `Vacation Lighting Simulator`, and `Wake-Up / Gentle Wake-Up`—with automatic virtual child device creation during import when needed, plus **90%** `webCoRE` migration via compressed piston decoding.

### Fixed
- **Configuration Page & UI2 Navigation Polish**: Fixed an uncaught background polling promise error when viewing **Flow Engine Settings** (`configPage`) and improved top-bar keyboard/navigation handling.

## [1.0.0] - 2026-12-07

### Added
- **Initial Public HPM Release**: Visual automation flow builder and runtime for Hubitat Elevation with an interactive auto-layout **Visual Flow Canvas** (`Top-Down` and `Left-Right`), **Required Expression** gates, **37 trigger types**, **36 condition types**, multi-branch **IF / ELSE-IF / ELSE** logic, **stateful mid-flow Waits** (`Delay`, `Wait Until Time`, and `Wait for Conditions` with hold & timeout ports), **Repeat** loops, **Capture / Restore**, **40 device and hub actions**, **Dry-Run** simulation, single-step testing, version history with visual diff & revert, guided migration from **32 Hubitat built-in and community rule apps**, automatic local backups, optional built-in **MCP Server**, and Hubitat **UI2** light/dark theme styling.
