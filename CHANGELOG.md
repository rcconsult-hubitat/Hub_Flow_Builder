# Changelog — Hub Flow Builder

All notable user-facing changes to **Hub Flow Builder** (`rcHubFlowBuilder`) are documented in this file.

## [1.1.1] - 2026-12-07

- **Faster Dashboard, Flow Overview & Canvas Page Loads**: Externalized static stylesheets and scripts across the main dashboard, **Flow Engine Settings**, individual Flow overview pages, and the **Visual Flow Canvas** into browser-cached `/api/asset` bundles with instant in-app re-mounting and anti-flash critical styling—cutting warm dashboard and Flow page HTML downloads and response times to ~`150–360 ms`.
- **Smoother In-App Navigation & Status Polling**: Added change-signature diffing on dashboard Flow list refreshes so idle 8-second background polls never rebuild unchanged Flow rows mid-click, cleaned up background polling timers, theme observers, and cross-tab sync listeners across SPA transitions, precompiled child-page display patterns for lower hub CPU overhead, and aligned built-in MCP server version metadata with `v1.1.1`.

## [1.1.0] - 2026-12-07

- **Streamlined Rule Import UI**: Expanding **Import Rules etc.** now scans your installed Hubitat rules automatically without manual clicks, organizes all 32 supported apps into separate **Installed Sources** and **Not Installed Sources** lists (with **Not Installed Sources** minimized by default), and displays direct documentation links, Native/Community rule counts, numerical **Compatibility** percentages, and concise **Compatibility remarks** with hover breakdowns (`Covered`, `Not covered`, and `Workaround`) in compact 10-row scrollable tables.
- **Higher Rule Migration Fidelity (28 of 32 Apps Now at 100%)**: Upgraded direct rule translation from 15 to **28 Hubitat apps at 100% compatibility**—including `Room Lighting`, `Rule Machine 5.1 & Legacy`, `Motion and Mode Lighting`, `Groups and Scenes (Scene-1.2 & Scene Transition)`, `Thermostat Controller`, `Thermostat Scheduler`, `Zone Motion Controllers`, `Circadian / Adaptive Daylight`, `Dimmer Button Controller`, `Vacation Lighting Simulator`, and `Wake-Up / Gentle Wake-Up`—with automatic virtual child device creation during import when needed, plus **90%** `webCoRE` migration via compressed piston decoding.
- **New Lighting, Network & Vacation Simulation Actions (43 Total Actions)**: Added **Set Circadian Solar CT** (`setCircadianCT`), **Adjust Color Temp (±K)** (`adjustColorTemperature`), and **ICMP Ping Host / IP** (`pingHost`), along with randomized delay/repeat jitter (`randomJitterSeconds`, `randomUpTo`), random device subset selection (`randomPickCount`), and 150 ms hardware command retry (`sendTwice`).
- **Configuration Page & UI2 Navigation Polish**: Fixed an uncaught background polling promise error when viewing **Flow Engine Settings** (`configPage`) and improved top-bar keyboard/navigation handling.

## [1.0.0] - 2026-12-07

- **Initial Public HPM Release**: Visual automation flow builder and runtime for Hubitat Elevation with an interactive auto-layout **Visual Flow Canvas** (`Top-Down` and `Left-Right`), **Required Expression** gates, **37 trigger types**, **36 condition types**, multi-branch **IF / ELSE-IF / ELSE** logic, **stateful mid-flow Waits** (`Delay`, `Wait Until Time`, and `Wait for Conditions` with hold & timeout ports), **Repeat** loops, **Capture / Restore**, **40 device and hub actions**, **Dry-Run** simulation, single-step testing, version history with visual diff & revert, guided migration from **32 Hubitat built-in and community rule apps**, automatic local backups, optional built-in **MCP Server**, and Hubitat **UI2** light/dark theme styling.
