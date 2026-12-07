library(
    name: "HubFlowBuilderUIImport",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Consolidated Multi-Source Rule Import Overview Table (32 Sources with Compatibility & Documentation Links), Sortable Candidate Detail Table, PrimeVue Multi-Select Filtering, and Batch Importer UI for Hub Flow Builder."
)

String renderImportRulesAccordionHtml() {
    return getCachedStaticString("importAccordionHtml") {
        List<Map> sources = [
            [
                key       : "autoLock",
                title     : "Auto Lock",
                icon      : "fa-lock",
                comm      : true,
                is100     : true,
                docs      : [
                    [label: "Hubitat Community — Auto Lock", url: "https://community.hubitat.com/t/release-auto-lock/55437"],
                    [label: "GitHub", url: "https://github.com/heidrickla/Hubitat"]
                ],
                full100   : "Door contact-closed &amp; unlocked triggers, configurable auto-relock <code>stays</code>/delay timers, jam/failure retry loops (<code>repeatAction</code> stopping automatically when locked), arrival presence unlock, lock switches, failure-only or every-lock notifications &amp; TTS, and mode/day/switch restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "smarterHumidityFan",
                title     : "Bathroom / Smarter Humidity Fan",
                icon      : "fa-fan",
                comm      : true,
                is100     : true,
                docs      : [
                    [label: "Hubitat Community — Smarter Humidity Fan", url: "https://community.hubitat.com/t/release-smarter-humidity-fan/51939"]
                ],
                full100   : "Humidity threshold &amp; baseline-sensor delta comparisons (<code>setVariable</code> math + <code>humidity</code> triggers), exhaust fan <code>turnOn</code>, drop-threshold &amp; max-runtime <code>waitForConditions</code> auto-off, and mode/switch restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "basicRules",
                title     : "Basic Rules",
                icon      : "fa-wand-magic-sparkles",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Basic Rules", url: "https://docs2.hubitat.com/en/apps/basic-rules"]
                ],
                full100   : "Device, clock/sunrise/sunset, dynamic <code>DateTime</code> Hub Variable, mode &amp; HSM triggers, <code>stays</code> durations, sequential actions, delays, mid-flow waits (<code>waitForConditions</code> &amp; <code>waitUntilTime</code> including <code>DateTime</code> variables), Hub Variable dimmer/thermostat levels, and restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "batteryMonitor",
                title     : "Battery Monitor 2.0",
                icon      : "fa-battery-half",
                comm      : true,
                is100     : false,
                docs      : [
                    [label: "Hubitat Community — Battery Monitor 2.0", url: "https://community.hubitat.com/t/release-battery-monitor-2-0/138545"],
                    [label: "GitHub", url: "https://github.com/jdthomas24/Hubitat-Apps-Drivers"]
                ],
                full100   : "All non-ignored monitored battery devices, alert threshold tiers (&le;25% Poor, &le;70% Fair, etc.), Pushover priority prefixes, notification targets, daily/multi-day/weekly check schedules, stale check-in scanning (<code>deviceActivity</code> + <code>%inactiveDevicesSummary%</code>), and dynamic <code>%lowBatterySummary%</code> multi-device battery reports.",
                not100    : "Battery replacement date logs, historical drain-rate trend math, and AAA/CR2032 cell-type inventory metadata.",
                workaround: "Creates real-time <code>%device% %value%%</code> low-battery triggers plus scheduled <code>%lowBatterySummary%</code> / <code>%inactiveDevicesSummary%</code> notifications and records any catalog note in Notes."
            ],
            [
                key       : "buttonControllers",
                title     : "Button Controllers",
                icon      : "fa-sliders",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Button Controller 5.1", url: "https://docs2.hubitat.com/en/apps/button-controller-5-1"]
                ],
                full100   : "Button Controller 5.1 (<code>pushed</code> / <code>held</code> / <code>doubleTapped</code> / <code>released</code> triggers, nested <code>IF / ELSE-IF / ELSE</code> &amp; parenthesized <code>AND</code>/<code>OR</code>/<code>NOT</code> sub-groups, disabled rows, waits, <code>Repeat</code> loop subgraphs, custom commands, HTTP requests &amp; variables), Button Controller 3.x, and Basic Button Controller.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "circadianDaylight",
                title     : "Circadian / Adaptive Daylight",
                icon      : "fa-sun-bright",
                comm      : true,
                is100     : false,
                docs      : [
                    [label: "Hubitat Community — Circadian Daylight", url: "https://community.hubitat.com/t/release-app-circadian-daylight-port/5770"]
                ],
                full100   : "Target CT &amp; dimmer lights, warm/cool Kelvin bounds (<code>minCT</code>..<code>maxCT</code>), optional dynamic brightness bounds, switch-on immediate sync, 15-minute periodic updates while lights are active, and mode/switch restrictions.",
                not100    : "Continuous minute-by-minute parabolic solar color-temperature curve interpolation.",
                workaround: "Models solar progression via 15-minute <code>periodic</code> + <code>switch on</code> triggers and a 4-phase solar-window <code>IF / ELSE-IF / ELSE</code> decision (Morning Rise, Solar Midday, Golden Hour, Night)."
            ],
            [
                key       : "colorAnimation",
                title     : "Color Animation",
                icon      : "fa-rainbow",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Color Animation", url: "https://docs2.hubitat.com/en/apps/color-animation"]
                ],
                full100   : "Color Animation Activator switch (<code>on</code>/<code>off</code>), ordered custom RGB hue/saturation &amp; color-temperature sequences, per-step hold durations, repeat loops (<code>repeatAction</code> <code>LOOP</code> subgraph stopping automatically when turned off), and mode/switch restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "combinedPresence",
                title     : "Combined Presence",
                icon      : "fa-location-dot",
                comm      : true,
                is100     : true,
                docs      : [
                    [label: "Hubitat Community — Combined Presence", url: "https://community.hubitat.com/t/release-combined-presence/6577"]
                ],
                full100   : "Multi-sensor Wi-Fi, GPS, and fob presence inputs, configurable any-or-all arrival quorum, departure-delay <code>stays</code> timers, and virtual presence output actuation (<code>arrived()</code> / <code>departed()</code> via <code>customCommand</code>).",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "deviceActivityCheck",
                title     : "Device Activity Check",
                icon      : "fa-heart-pulse",
                comm      : true,
                is100     : true,
                docs      : [
                    [label: "Hubitat Community — Device Activity Check", url: "https://community.hubitat.com/t/release-device-activity-check-get-notifications-for-inactive-devices-or-view-in-report/43207"],
                    [label: "GitHub", url: "https://github.com/bertabcd1234/Hubitat/tree/master/apps/DeviceActivityCheck"]
                ],
                full100   : "Per-group inactivity thresholds (days/hours/minutes via native <code>deviceActivity</code> conditions), battery-level groups, optional <code>refresh()</code> pre-check commands, daily clock / <code>DateTime</code> Hub Variable / periodic / switch / button triggers, suppress-when-OK gates, and <code>%inactiveDevicesSummary%</code> + <code>%lowBatterySummary%</code> push &amp; TTS reports.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "dimmerButtonController",
                title     : "Dimmer Button Controller",
                icon      : "fa-circle-dot",
                comm      : true,
                is100     : false,
                docs      : [
                    [label: "Hubitat Community — Dimmer Button Controller", url: "https://community.hubitat.com/t/release-dimmer-button-controller-configure-pico-to-emulate-hue-dimmer-or-any-button-device-to-easily-control-lights/5975"],
                    [label: "GitHub", url: "https://github.com/bertabcd1234/Hubitat/tree/master/apps/DimmerButtonController"]
                ],
                full100   : "RMoRobert Dimmer Button Controller v3 child rules &mdash; <code>pushed</code> / <code>held</code> / <code>doubleTapped</code> / <code>released</code>, multi-press cycle counters (Press 1..9), per-device &amp; Set-for-All level/CT/RGB/Hub Variable levels, command-metering pacing (<code>meteringMs</code>), step dimming (<code>adjustLevel</code>), hold-to-ramp (<code>startLevelChange</code> / <code>stopLevelChange</code>), Scene/CoCoHue activators, off-devices, and mode gates.",
                not100    : "Rare 'Send on/off commands twice' hardware workaround or 'Turn off last used scene' history.",
                workaround: "Models multi-press cycle state via a Flow local counter variable (<code>pressCount</code>) with native <code>meteringMs</code> pacing and notes any hardware retry option in Notes."
            ],
            [
                key       : "eventEngine",
                title     : "Event Engine",
                icon      : "fa-cog",
                comm      : true,
                is100     : true,
                docs      : [
                    [label: "Hubitat Community — Event Engine", url: "https://community.hubitat.com/t/release-event-engine-automate-your-world-with-easy-to-use-cogs-rev-up-complex-automations-with-just-a-clicks/48906"],
                    [label: "GitHub", url: "https://github.com/bptworld/Hubitat/tree/master/Apps/Event%20Engine"]
                ],
                full100   : "BPTWorld Event Engine Cogs &mdash; binary &amp; numeric sensor triggers/conditions, <code>AND</code> / <code>OR</code> multi-condition gates, clock/sunrise/sunset schedules, switches/dimmers/CT/locks/valves, inline delays, permanent vs. auto-reverse waits, pre-cog state capture/restore, and push/TTS alerts.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "group21",
                title     : "Groups and Scenes — Group 2.1",
                icon      : "fa-layer-group",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Groups and Scenes", url: "https://docs2.hubitat.com/en/apps/groups-and-scenes"]
                ],
                full100   : "Group-2.1 Activator child device triggers, bulb/dimmer/switch member synchronization (on/off, forward-off filtering, dimmer level, color temperature, and RGB color) via loop-safe <code>mirrorDevices</code>, command metering (<code>meteringMs</code>), and restrictions.",
                not100    : "Hardware Zigbee radio group-broadcast messaging (<code>zbGroups</code>) handled inside Hubitat's Zigbee stack.",
                workaround: "Wires your existing Group Activator device directly to all member bulbs/dimmers/switches via loop-safe <code>mirrorDevices</code> + optional <code>meteringMs</code> pacing, and notes when <code>zbGroups</code> was enabled."
            ],
            [
                key       : "sceneTransition",
                title     : "Groups and Scenes — Scene Transition",
                icon      : "fa-sliders-simple",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Groups and Scenes", url: "https://docs2.hubitat.com/en/apps/groups-and-scenes"]
                ],
                full100   : "Scene Transition Activator switch triggers, start/end Scene activation, configurable transition duration &amp; step intervals, gradual dimmer ramps (<code>repeatAction</code> + <code>adjustLevel</code>), and mode/switch restrictions.",
                not100    : "Cross-app internal per-bulb color/CT snapshot math stored privately inside two external Scene child apps.",
                workaround: "Activates the Start Scene, runs a timed <code>repeatAction</code> dimmer ramp (or transition delay when referencing external Scene activators), and activates the End Scene."
            ],
            [
                key       : "hsmCustomRules",
                title     : "HSM Custom Monitoring Rules",
                icon      : "fa-shield-halved",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Hubitat Safety Monitor", url: "https://docs2.hubitat.com/en/apps/hubitat-safety-monitor"]
                ],
                full100   : "Hubitat Safety Monitor custom child rules &mdash; contact, motion, water, smoke, CO, shock, tamper, lock, temperature, humidity, battery &amp; power thresholds, <code>stays</code> durations, sirens, chimes, alert light presets, pre-alert light capture, flashing light repeats, water-valve shutoff, push &amp; TTS alerts, and restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "hsmBuiltIn",
                title     : "Hubitat Safety Monitor (Built-In Rules)",
                icon      : "fa-shield-check",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Hubitat Safety Monitor", url: "https://docs2.hubitat.com/en/apps/hubitat-safety-monitor"]
                ],
                full100   : "Built-in Intrusion (Away/Home/Night) contact &amp; motion rules with armed-state recheck after entry delay, 24/7 Smoke, CO &amp; Water Leak monitoring, automatic water-valve shutoff, sirens, pre-alert light capture/turn-on, and push/TTS notifications.",
                not100    : "Hardware security keypad PIN entry, exit-countdown beeps, and native HSM Dashboard tile alert state.",
                workaround: "Imports all intrusion, entry-delay, smoke, CO, water-valve, siren, light, and notification automations into a structured Flow while leaving keypad hardware PIN/chime handling on the Keypad driver."
            ],
            [
                key       : "mirrorSwitchBindings",
                title     : "Mirror / Switch Bindings",
                icon      : "fa-clone",
                comm      : "both",
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Mirror", url: "https://docs2.hubitat.com/en/apps/mirror"],
                    [label: "Hubitat Community — Switch Bindings 2.0", url: "https://community.hubitat.com/t/release-switch-bindings-2-0/8097"]
                ],
                full100   : "Hubitat built-in <em>Mirror Me</em> (one-way master &rarr; followers) and community <em>Switch Bindings 2.0</em> (bidirectional or master-only) syncing switch on/off, forward-off filtering, dimmer level, color temperature, RGB hue/saturation, lock state, and command metering via native <code>mirrorDevices</code>.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "modeManager",
                title     : "Mode Manager",
                icon      : "fa-clock",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Mode Manager", url: "https://docs2.hubitat.com/en/apps/mode-manager"]
                ],
                full100   : "Daily &amp; day-group clock/sunrise/sunset &amp; dynamic <code>DateTime</code> Hub Variable mode schedules, earlier-of / later-of dual times, presence departure &amp; arrival (including Return from Away), switch/button mode triggers, Ignore Modes (such as Away), and System Start initialization.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "motionModeLighting",
                title     : "Motion and Mode Lighting",
                icon      : "fa-lightbulb",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Motion and Mode Lighting Apps", url: "https://docs2.hubitat.com/en/apps/motion-and-mode-lighting-apps"]
                ],
                full100   : "Motion sensors, per-mode dimmer &amp; color-temperature levels, fade rates, active-mode level adjustment, additional motion/contact/button sensors, per-mode inactivity turn-off delays, and override/restriction switches.",
                not100    : "Implicit physical wall-dimmer manual-level override detection and legacy Scene activator links.",
                workaround: "Maps restriction/override switches and button triggers 1:1, triggers Scene activator switches directly, and notes manual-level overrides."
            ],
            [
                key       : "notifier",
                title     : "Notifier 2.0",
                icon      : "fa-bell",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Notifications", url: "https://docs2.hubitat.com/en/apps/notifications"]
                ],
                full100   : "Sensor, mode, HSM &amp; button triggers, <code>stays</code> durations, custom &amp; semicolon-random messages, TTS speaker volume, local Hubitat File Manager file appending (<code>appendToFile</code>), once-per-day / cooldown frequency limits, and repeat-until-stop notification loops.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "powerEnergyManager",
                title     : "Power and Energy Manager",
                icon      : "fa-plug-circle-bolt",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Power and Energy Manager", url: "https://docs2.hubitat.com/en/apps/power-and-energy-manager"]
                ],
                full100   : "Load Shedding (power threshold <code>stays</code> &rarr; turn off shed devices &rarr; wait until power drops below recovery threshold &rarr; restore) and Maximum Usage / Auto-Off (power <code>W</code>, energy <code>kWh</code>, or max on-duration &rarr; turn off + notifications).",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "roomLighting",
                title     : "Room Lighting",
                icon      : "fa-lamp",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Room Lighting", url: "https://docs2.hubitat.com/en/apps/room-lighting"]
                ],
                full100   : "Means to Activate (motion, contact, activator/switch, button, presence, mode, clock &amp; sunrise/sunset), per-device &amp; per-mode switch/level/CT/RGB tables, fade transitions, command metering (<code>meteringMs</code>), Means to Turn Off (motion-stays-inactive, timers &amp; off-switches), and illuminance/mode/switch restrictions.",
                not100    : "Room Lighting's virtual Activator child device auto-creation (existing Activator devices are wired directly).",
                workaround: "Translates per-mode preset tables into visual <code>IF / ELSE</code> branches with native fade durations and command metering."
            ],
            [
                key       : "ruleMachine",
                title     : "Rule Machine 5.1",
                icon      : "fa-gears",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Rule 5.1", url: "https://docs2.hubitat.com/en/apps/rule-machine/rule-5-1"]
                ],
                full100   : "Required Expressions (including parenthesized <code>AND</code>/<code>OR</code>/<code>NOT</code> sub-groups &amp; cancel-on-false), Conditional Triggers (<code>ONLY IF</code>), <code>stays</code> durations, clock/solar/<code>DateTime</code>-variable &amp; <code>Periodic</code> cron schedules, <code>Physical</code> / <code>Digital</code> switch &amp; dimmer filters, disabled triggers &amp; action steps, <code>IF / ELSE-IF / ELSE / END-IF</code>, <code>Repeat .. END-REP</code> loop subgraphs, Waits, Delays, Capture/Restore, Variables, Modes, HSM, Notifications, TTS, custom commands, and HTTP requests.",
                not100    : "Rare legacy RM-specific helper actions without a generic Hubitat device/hub equivalent (such as built-in ICMP ping).",
                workaround: "Preserves disabled steps/triggers in-place with Canvas <code>Disable / Enable</code> toggles, wires <code>Repeat</code> loops via dedicated <code>LOOP</code> ports, and records any rare RM helper action as a trace note."
            ],
            [
                key       : "ruleMachineLegacy",
                title     : "Rule Machine Legacy (4.0 / 4.1)",
                icon      : "fa-clock-rotate-left",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Rule Machine", url: "https://docs2.hubitat.com/en/apps/rule-machine"],
                    [label: "Official Legacy Guide", url: "https://community.hubitat.com/t/rule-machine-and-rule-machine-legacy/80387"]
                ],
                full100   : "Rule-4.1, Rule-4.0, and Rule-3.0 True/False rules &mdash; legacy action method aliases, parenthesized <code>AND</code>/<code>OR</code>/<code>NOT</code> expressions, <code>IF / ELSE-IF / ELSE / END-IF</code>, <code>Repeat .. END-REP</code> loops, Waits, Delays, Variables, Private Boolean, disabled steps, and restrictions.",
                not100    : "Rare deprecated RM 3.x/4.x internal helper actions.",
                workaround: "Normalizes RM 3.x True/False splits and RM 4.x action tables directly into full visual DAG Flows and records any deprecated helper action in Notes."
            ],
            [
                key       : "scene12",
                title     : "Scene-1.2",
                icon      : "fa-palette",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Groups and Scenes", url: "https://docs2.hubitat.com/en/apps/groups-and-scenes"]
                ],
                full100   : "Captured per-device switch, dimmer level, color temperature, RGB hue/saturation, and window shade presets, transition fade durations, Scene Activator / switch / button / mode triggers, turn-off handling, and mode restrictions.",
                not100    : "Live <em>Capture Scene</em> re-snapshot button inside the legacy Groups &amp; Scenes UI.",
                workaround: "Imports all captured device presets into explicit visual Flow action steps (and <code>captureDevices</code> / <code>restoreDevices</code> steps remain available in Canvas)."
            ],
            [
                key       : "simpleAutomationRules",
                title     : "Simple Automation Rules 1.2",
                icon      : "fa-bolt",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Simple Automation Rules", url: "https://docs2.hubitat.com/en/apps/simple-automation-rules"]
                ],
                full100   : "Switches, dimmers, color/CT, locks, window shades, valves, garage doors, thermostats, clock/solar &amp; dynamic <code>DateTime</code> Hub Variable schedules, From-Mode &rarr; To-Mode transitions, illuminance/sensor restrictions, and turn-off/reverse waits.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "thermostatController",
                title     : "Thermostat Controller",
                icon      : "fa-temperature-half",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Thermostat Controller", url: "https://docs2.hubitat.com/en/apps/thermostat-controller"]
                ],
                full100   : "Multi-sensor remote temperature averaging, sensor calibration offsets, dynamic heating/cooling setpoint compensation on controlled thermostats via native <code>syncThermostatSensors</code>, periodic 15-minute &amp; System Start sync, operating/fan modes, and free/restriction switches.",
                not100    : "Virtual child wrapper thermostat device exposed by Hubitat's Thermostat Controller app.",
                workaround: "Drives your physical thermostat's calibrated setpoints directly whenever remote sensor temperatures change."
            ],
            [
                key       : "thermostatScheduler",
                title     : "Thermostat Scheduler",
                icon      : "fa-sliders-up",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Thermostat Scheduler", url: "https://docs2.hubitat.com/en/apps/thermostat-scheduler"]
                ],
                full100   : "Per-mode and Wake/Leave/Return/Sleep day-group schedules (clock, solar &amp; dynamic <code>DateTime</code> Hub Variables), heating/cooling setpoints, Hub Variable setpoints, EcoMode offsets, fan/operating modes, System Start initialization, and restriction switches.",
                not100    : "Legacy Thermostat Scheduler UI manual <em>Hold</em> toggle button state.",
                workaround: "Maps restriction switches 1:1, uses Flow Active/Paused state in place of manual Hold, and notes if Hold was active."
            ],
            [
                key       : "vacationLighting",
                title     : "Vacation Lighting Simulator",
                icon      : "fa-plane-departure",
                comm      : true,
                is100     : false,
                docs      : [
                    [label: "Hubitat Community — Vacation Lighting Simulator", url: "https://community.hubitat.com/t/release-vacation-lighting-simulator/151978"]
                ],
                full100   : "Sunset/evening time-window &amp; Away-mode Required Expression Gates, optional always-on anchor lights, periodic target-light cycling (<code>repeatAction</code>), and automatic end-of-window turn-off cleanup.",
                not100    : "Per-cycle pseudo-random light subset picking and random minute jitter.",
                workaround: "Cycles selected vacation lights at your configured interval during the evening window and turns all lights off cleanly when the window ends."
            ],
            [
                key       : "visualRuleBuilder",
                title     : "Visual Rule Builder 2.0",
                icon      : "fa-diagram-project",
                comm      : false,
                is100     : true,
                docs      : [
                    [label: "Hubitat Docs — Visual Rules Builder", url: "https://docs2.hubitat.com/en/apps/visual-rules-builder"]
                ],
                full100   : "All Visual Rule Builder 2.0 triggers, <code>AND</code> / <code>OR</code> condition blocks, sequential device/mode/variable/notification actions, delays, Hub Variables, and restrictions.",
                not100    : "",
                workaround: ""
            ],
            [
                key       : "gentleWakeUp",
                title     : "Wake-Up / Gentle Wake-Up",
                icon      : "fa-sun",
                comm      : true,
                is100     : false,
                docs      : [
                    [label: "Hubitat Community — Gentle Wake Up", url: "https://community.hubitat.com/t/deprecated-gentle-wake-up/19973"]
                ],
                full100   : "Clock, sunrise/sunset, switch &amp; button triggers, gradual start &rarr; end dimmer brightness ramps, dynamic RGB hue-spectrum stepping (<code>stepHue</code>), start/end color temperatures, controller-switch cancellation, completion switches/modes/notifications, and auto-off timers.",
                not100    : "Intermediate Kelvin-by-Kelvin color-temperature interpolation and legacy Child Controller progress attributes (<code>percentComplete</code>).",
                workaround: "Builds a multi-action <code>repeatAction</code> ramp (<code>adjustLevel</code> + <code>stepHue</code>) with start/end CT presets and controller-switch stop gate."
            ],
            [
                key       : "webcore",
                title     : "webCoRE",
                icon      : "fa-code-branch",
                comm      : "both",
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — webCoRE", url: "https://docs2.hubitat.com/en/apps/webcore"]
                ],
                full100   : "Readable JSON Piston AST statements (<code>if / else</code>, <code>on events</code>, <code>every</code> periodic timers, <code>wait</code> delays, switch/level/CT/lock/notification/TTS/log/custom device commands).",
                not100    : "Binary-chunked/encrypted piston storage (<code>state.bin</code>) and dynamic webCoRE math/string expression formulas.",
                workaround: "Compiles readable piston ASTs directly into visual DAG branches and generates a device-bound starter Flow with Notes when a piston is stored as compressed binary chunks."
            ],
            [
                key       : "zoneMotionControllers",
                title     : "Zone Motion Controllers",
                icon      : "fa-bullseye",
                comm      : false,
                is100     : false,
                docs      : [
                    [label: "Hubitat Docs — Zone Motion Controllers", url: "https://docs2.hubitat.com/en/apps/zone-motion-controller"]
                ],
                full100   : "All 3 Hubitat Motion Zone modes &mdash; <em>Motion Aggregation</em>, <em>Triggered Activation</em> (contact/switch confirmation window), and <em>False Motion Reduction</em> (all-sensors active gate) &mdash; plus inactivity timeouts and virtual motion (<code>active()</code>/<code>inactive()</code>) or switch outputs.",
                not100    : "Auto-creation of a brand-new <code>mZone-*</code> virtual child device (existing <code>mZone-*</code> devices are detected and wired automatically).",
                workaround: "Automatically binds your existing <code>mZone-*</code> virtual motion device or target switch and models all 3 zone modes 1:1."
            ]
        ]
        sources.sort { Map a, Map b -> (a.title as String).toLowerCase() <=> (b.title as String).toLowerCase() }

        String ovRowsHtml = sources.collect { Map c ->
            String typeBadge = (c.comm == "both")
                ? '<span class="rc-import-type-badge is-native">Native / Community</span>'
                : ((c.comm == true)
                    ? '<span class="rc-import-type-badge is-community">Community</span>'
                    : '<span class="rc-import-type-badge is-native">Native</span>')

            String compatHoverHtml = (c.is100 == true)
                ? """<div class="font-semibold text-900 mb-1">${c.title} &mdash; 100% Import Compatibility</div><div><strong class="text-green-600"><i class="fa-regular fa-circle-check mr-1"></i>100% Supported:</strong> ${c.full100}</div>"""
                : """<div class="font-semibold text-900 mb-1">${c.title} &mdash; Closest-Match Compatibility</div><div class="mb-2"><strong class="text-orange-500"><i class="fa-regular fa-triangle-exclamation mr-1"></i>Not Covered 100%:</strong> ${c.not100}</div><div class="mb-2"><strong class="text-primary"><i class="fa-regular fa-wand-magic-sparkles mr-1"></i>Workaround on Import:</strong> ${c.workaround}</div><div><strong class="text-green-600"><i class="fa-regular fa-circle-check mr-1"></i>Covered 100%:</strong> ${c.full100}</div>"""

            String compatBadgeHtml = (c.is100 == true)
                ? """<span class="p-tag p-tag-success text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="${escapeHtml(compatHoverHtml)}">100%</span>"""
                : """<span class="p-tag p-tag-warning text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="${escapeHtml(compatHoverHtml)}">Closest match</span>"""

            List<Map> docLinks = (c.docs instanceof List) ? (List<Map>) c.docs : []
            String docsHtml = docLinks.collect { Map dl ->
                """<a href="${escapeHtml(dl.url as String)}" target="_blank" rel="noopener noreferrer" class="rc-import-doc-link" title="Open ${escapeHtml(dl.label as String)} in a new window"><span>${escapeHtml(dl.label as String)}</span><i class="fa-regular fa-arrow-up-right-from-square" style="font-size:0.68rem;opacity:0.75;"></i></a>"""
            }.join('<span class="text-500 mx-1">&middot;</span>')
            String primaryDocSort = docLinks.isEmpty() ? "" : (docLinks[0].label as String)

            return """
                <tr class="rc-import-overview-row" data-import-source="${c.key}" data-ov-compat="${c.is100 == true ? '100' : 'closest'}" data-ov-doc="${escapeHtml(primaryDocSort)}">
                    <td>
                        <div class="flex align-items-center gap-2 min-w-0">
                            <span class="rc-import-src-icon p-tag p-tag-info"><i class="fa-regular ${c.icon}"></i></span>
                            <span class="font-medium text-900 rc-cell-ellipsis" title="${escapeHtml(c.title as String)}">${escapeHtml(c.title as String)}</span>
                        </div>
                    </td>
                    <td class="white-space-nowrap">${compatBadgeHtml}</td>
                    <td><div class="flex flex-wrap align-items-center row-gap-1">${docsHtml}</div></td>
                    <td class="white-space-nowrap">${typeBadge}</td>
                    <td class="white-space-nowrap" data-ov-hub="${c.key}"><span class="rc-import-muted-badge">Checking...</span></td>
                    <td data-ov-ana="${c.key}"><span class="text-xs text-500">&mdash;</span></td>
                </tr>"""
        }.join("\n")

        return stripLibraryMarkers("""
            <details id="importAccordion" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3 hubitat-accordion" data-pc-name="card" data-pc-section="root">
                <summary>
                    <div class="hubitat-summary-left flex align-items-center">
                        <span>Import Rules etc.</span>
                        <span class="rc-help-trigger" tabindex="0"><i class="fa-regular fa-circle-question"></i><span class="rc-help-popup">Consolidated read-only importer covering 32 Hubitat Native and Community automation apps. Review Import compatibility (hover any badge for details), open official Documentation in a new window, and click Analyze to inspect installed rules live and import selected rules in one batch.</span></span>
                    </div>
                    <div class="hubitat-summary-right">
                        <span id="importAccordionSummaryMeta" class="text-sm text-500 font-normal">32 sources</span>
                        <span id="importAccordionIcon" class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span>
                    </div>
                </summary>
                <div class="rc-accordion-body flex flex-column gap-3">
                    <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column md:flex-row align-items-stretch md:align-items-center justify-content-between gap-3">
                        <div class="flex align-items-start gap-3 flex-1 min-w-0">
                            <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"><i class="fa-regular fa-file-import text-xl"></i></div>
                            <div class="flex-1 min-w-0">
                                <div class="font-semibold text-900 text-base">Consolidated Rule Discovery &amp; Import</div>
                                <p id="importAnalysisHeadline" class="text-sm text-600 m-0 mt-1 line-height-3">Supports 32 Native and Community Hubitat automation apps. Click <strong>Analyze</strong> to inspect installed rules, check match levels against existing Flows, and populate import candidates.</p>
                            </div>
                        </div>
                        <div class="flex align-items-center gap-2 flex-shrink-0">
                            <button type="button" id="runImportAnalysisBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0">
                                <span id="runImportAnalysisIcon" class="p-button-icon p-button-icon-left fa-regular fa-magnifying-glass"></span>
                                <span id="runImportAnalysisLabel" class="p-button-label">Analyze</span>
                            </button>
                        </div>
                    </div>

                    <div class="surface-card border-1 surface-border border-round-lg overflow-hidden">
                        <div class="rc-import-section-hdr">
                            <div class="font-semibold text-sm text-900 flex align-items-center gap-2">
                                <span>Supported Sources Overview</span>
                                <span class="rc-sensor-badge">32</span>
                            </div>
                            <span id="importOverviewSubhint" class="text-xs text-500">Hover compatibility badges for coverage &amp; workarounds</span>
                        </div>
                        <div class="rc-import-table-scroll p-datatable p-component p-datatable-sm p-datatable-hoverable-rows">
                            <table id="importOverviewTable" class="rc-import-table p-datatable-table">
                                <colgroup>
                                    <col style="width:20%;">
                                    <col style="width:15%;">
                                    <col style="width:25%;">
                                    <col style="width:11%;">
                                    <col style="width:13%;">
                                    <col style="width:16%;">
                                </colgroup>
                                <thead class="p-datatable-thead">
                                    <tr>
                                        <th class="rc-sortable-th p-sortable-column is-sorted p-highlight" data-ov-sort="source" tabindex="0" role="columnheader" aria-sort="ascending"><span class="rc-th-inner"><span>Source</span><i class="fa-regular fa-arrow-up rc-sort-icon"></i></span></th>
                                        <th class="rc-sortable-th p-sortable-column" data-ov-sort="compat" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Import compatibility</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                        <th class="rc-sortable-th p-sortable-column" data-ov-sort="docs" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Documentation</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                        <th class="rc-sortable-th p-sortable-column" data-ov-sort="type" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Type</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                        <th class="rc-sortable-th p-sortable-column" data-ov-sort="hub" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Hub Status</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                        <th class="rc-sortable-th p-sortable-column" data-ov-sort="analysis" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Analysis</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                    </tr>
                                </thead>
                                <tbody id="importOverviewTbody" class="p-datatable-tbody">${ovRowsHtml}
                                </tbody>
                            </table>
                        </div>
                    </div>

                    <div id="importDetailSection" class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column gap-3">
                        <div>
                            <div class="rc-sensor-picker-toolbar">
                                <div class="rc-sensor-picker-summary flex-wrap">
                                    <i id="brImportSummaryIcon" class="fa-regular fa-circle-info text-600" aria-hidden="true"></i>
                                    <span class="font-semibold text-sm text-900">Import Candidates</span>
                                    <span id="brImportSelectedBadge" class="rc-sensor-badge">0 / 0 selected</span>
                                </div>
                                <div class="rc-sensor-picker-toolbar-actions">
                                    <span id="brImportSourceFilterMount"></span>
                                    <span id="brImportVisibilityMount"></span>
                                    <div class="rc-device-search-wrap">
                                        <i class="fa-regular fa-magnifying-glass rc-search-icon" aria-hidden="true"></i>
                                        <input type="text" id="brImportFilterInput" class="p-inputtext p-component border-round-3xl rc-device-search-input" placeholder="Filter by source, name, or notes..." aria-label="Filter by source, name, or notes" disabled>
                                        <button type="button" id="brImportFilterClearBtn" class="rc-device-search-clear" title="Clear filter" aria-label="Clear filter"><i class="fa-regular fa-xmark"></i></button>
                                    </div>
                                    <button type="button" id="brImportSelectAllBtn" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap p-disabled" disabled><span class="p-button-label">Select All</span></button>
                                    <button type="button" id="brImportSelectNoneBtn" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap p-disabled" disabled><span class="p-button-label">Clear</span></button>
                                </div>
                            </div>

                            <div class="rc-import-candidates-scroll border-1 surface-border border-round p-datatable p-component p-datatable-sm p-datatable-hoverable-rows">
                                <table id="importCandidateTable" class="rc-import-table p-datatable-table">
                                    <colgroup>
                                        <col style="width:68px;">
                                        <col style="width:18%;">
                                        <col style="width:24%;">
                                        <col style="width:18%;">
                                        <col style="width:calc(40% - 68px);">
                                    </colgroup>
                                    <thead class="p-datatable-thead">
                                        <tr>
                                            <th class="rc-sortable-th p-sortable-column" data-cand-sort="selected" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Select</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                            <th class="rc-sortable-th p-sortable-column is-sorted p-highlight" data-cand-sort="source" tabindex="0" role="columnheader" aria-sort="ascending"><span class="rc-th-inner"><span>Source</span><i class="fa-regular fa-arrow-up rc-sort-icon"></i></span></th>
                                            <th class="rc-sortable-th p-sortable-column" data-cand-sort="name" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Name</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                            <th class="rc-sortable-th p-sortable-column" data-cand-sort="match" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Match</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                            <th class="rc-sortable-th p-sortable-column" data-cand-sort="notes" tabindex="0" role="columnheader" aria-sort="none"><span class="rc-th-inner"><span>Notes</span><i class="fa-regular fa-sort rc-sort-icon"></i></span></th>
                                        </tr>
                                    </thead>
                                    <tbody id="brImportFlowsList" class="p-datatable-tbody">
                                        <tr><td colspan="5" class="p-4 text-center text-sm text-600"><i class="fa-regular fa-magnifying-glass mr-2 text-primary"></i>Click <strong>Analyze</strong> above to scan installed Hubitat rules and populate potential import candidates here.</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>

                        <div id="brAutoSwitchRow" class="surface-ground border-1 surface-border border-round-lg p-3 flex align-items-center gap-3 cursor-pointer">
                            <div id="brImportAutoSwitchWrap" class="p-inputswitch p-component p-inputswitch-fixed-width" data-pc-name="inputswitch" data-pc-section="root" data-p-highlight="false" data-p-disabled="false" style="position:relative;">
                                <input type="checkbox" id="brImportAutoSwitchCb" role="switch" class="p-inputswitch-input" aria-checked="false">
                                <span class="p-inputswitch-slider"></span>
                            </div>
                            <div class="flex-1 min-w-0">
                                <div class="font-semibold text-sm text-900">Automatically disable imported source rules and enable new Flows</div>
                                <div class="text-xs text-600 mt-1">For each newly imported rule, automatically turn on Hubitat's Disabled switch on the original source rule and set the new Flow to Active (otherwise new Flows start safely Paused).</div>
                            </div>
                        </div>

                        <div class="flex flex-wrap align-items-center justify-content-between gap-2 pt-1">
                            <span id="brImportFooterHint" class="text-xs text-600">Read-only on source rules &mdash; originals are never deleted, and 100% content matches are skipped automatically.</span>
                            <button id="rcBasicImportRunBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap ml-auto p-disabled" type="button" disabled>
                                <span class="p-button-icon p-button-icon-left fa-regular fa-file-import"></span>
                                <span id="rcBasicImportRunBtnLabel" class="p-button-label">Import Selected</span>
                            </button>
                        </div>

                        <div id="brImportStatusWrap" style="display:none;">
                            <div class="font-semibold text-sm text-900 mb-1">Import Status</div>
                            <div id="brImportStatusLog" class="rc-import-status-log"></div>
                        </div>
                    </div>
                </div>
            </details>
        """)
    }
}

String getGuidedImportControllerJs() {
    return '''
  // Consolidated Multi-Source Overview Table (32 Sources), Sortable Candidate Table & PrimeVue Filters
  var IMPORT_SOURCE_CATALOG = {
      autoLock: {
          key: 'autoLock',
          title: 'Auto Lock',
          singular: 'Auto Lock rule',
          icon: 'fa-lock',
          comm: true,
          is100: true,
          matchType: function(t) { return /^Auto Lock/i.test(t) && !/Parent/i.test(t); },
          matchParent: function(t) { return /^Auto Lock.*Parent/i.test(t) || t === 'Auto Lock'; },
          matchCode: function(n) { return /Auto Lock/i.test(n); }
      },
      smarterHumidityFan: {
          key: 'smarterHumidityFan',
          title: 'Bathroom / Smarter Humidity Fan',
          singular: 'Smarter Humidity Fan rule',
          icon: 'fa-fan',
          comm: true,
          is100: true,
          matchType: function(t) { return /Smarter Humidity Fan|Bathroom Humidity Fan/i.test(t) && !/Parent/i.test(t); },
          matchParent: function(t) { return /Humidity Fan.*Parent/i.test(t); },
          matchCode: function(n) { return /Smarter Humidity Fan|Bathroom Humidity Fan/i.test(n); }
      },
      basicRules: {
          key: 'basicRules',
          title: 'Basic Rules',
          singular: 'Basic Rule',
          icon: 'fa-wand-magic-sparkles',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'Basic Rule-1.0' || /^Basic Rule[- ]/i.test(t); },
          matchParent: function(t) { return t === 'Basic Rules'; },
          matchCode: null
      },
      batteryMonitor: {
          key: 'batteryMonitor',
          title: 'Battery Monitor 2.0',
          singular: 'Battery Monitor 2.0 app',
          icon: 'fa-battery-half',
          comm: true,
          is100: false,
          matchType: function(t) { return /^Battery Monitor/i.test(t) || /^Battery Notifier/i.test(t) || /^Low Battery/i.test(t); },
          matchParent: function() { return false; },
          matchCode: function(n) { return /Battery Monitor|Battery Notifier/i.test(n); }
      },
      buttonControllers: {
          key: 'buttonControllers',
          title: 'Button Controllers',
          singular: 'Button Controller',
          icon: 'fa-sliders',
          comm: false,
          is100: true,
          matchType: function(t) {
              return t === 'Button Controller-5.1' || t === 'Button Controller-5.0' ||
                  t.indexOf('Button Controller-') === 0 || t.indexOf('Basic Button Controller') === 0;
          },
          matchParent: function(t) { return t === 'Button Controllers'; },
          matchCode: null
      },
      circadianDaylight: {
          key: 'circadianDaylight',
          title: 'Circadian / Adaptive Daylight',
          singular: 'Circadian Daylight app',
          icon: 'fa-sun-bright',
          comm: true,
          is100: false,
          matchType: function(t) { return /Circadian Daylight|Adaptive Daylight/i.test(t) && !/Parent|Coordinator/i.test(t); },
          matchParent: function(t) { return /Circadian Daylight.*Parent|Circadian Daylight Coordinator/i.test(t); },
          matchCode: function(n) { return /Circadian Daylight|Adaptive Daylight/i.test(n); }
      },
      colorAnimation: {
          key: 'colorAnimation',
          title: 'Color Animation',
          singular: 'Color Animation instance',
          icon: 'fa-rainbow',
          comm: false,
          is100: true,
          matchType: function(t) { return /^Color Animation[- ]/i.test(t) || t === 'Color Animation Child' || t === 'Color Animation App'; },
          matchParent: function(t) { return t === 'Color Animation' || t === 'Color Animations'; },
          matchCode: null
      },
      combinedPresence: {
          key: 'combinedPresence',
          title: 'Combined Presence',
          singular: 'Combined Presence rule',
          icon: 'fa-location-dot',
          comm: true,
          is100: true,
          matchType: function(t) { return (/Combined Presence/i.test(t) && t !== 'Combined Presence') || /Presence Combiner|Presence Governor/i.test(t); },
          matchParent: function(t) { return t === 'Combined Presence' || t === 'Presence Governor'; },
          matchCode: function(n) { return /Combined Presence|Presence Governor/i.test(n); }
      },
      deviceActivityCheck: {
          key: 'deviceActivityCheck',
          title: 'Device Activity Check',
          singular: 'Device Activity Check app',
          icon: 'fa-heart-pulse',
          comm: true,
          is100: true,
          matchType: function(t) { return /^Device Activity Check/i.test(t); },
          matchParent: function() { return false; },
          matchCode: function(n) { return /Device Activity Check/i.test(n); }
      },
      dimmerButtonController: {
          key: 'dimmerButtonController',
          title: 'Dimmer Button Controller',
          singular: 'Dimmer Button Controller rule',
          icon: 'fa-circle-dot',
          comm: true,
          is100: false,
          matchType: function(t) { return t.indexOf('Dimmer Button Controller (Child App)') === 0; },
          matchParent: function(t) { return t.indexOf('Dimmer Button Controller') === 0 && t.indexOf('(Child App)') === -1; },
          matchCode: function(n) { return /Dimmer Button Controller/i.test(n); }
      },
      eventEngine: {
          key: 'eventEngine',
          title: 'Event Engine',
          singular: 'Event Engine Cog',
          icon: 'fa-cog',
          comm: true,
          is100: true,
          matchType: function(t) { return /Event Engine Cog/i.test(t) || /^EE[- ]Cog/i.test(t); },
          matchParent: function(t) { return t === 'Event Engine'; },
          matchCode: function(n) { return /Event Engine/i.test(n); }
      },
      group21: {
          key: 'group21',
          title: 'Groups and Scenes \u2014 Group 2.1',
          singular: 'Group-2.1 group',
          icon: 'fa-layer-group',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Group-2.1' || t === 'Group-2.0' || /^Group[- ]2[.]/i.test(t); },
          matchParent: function(t) { return t === 'Groups and Scenes'; },
          matchCode: null
      },
      sceneTransition: {
          key: 'sceneTransition',
          title: 'Groups and Scenes \u2014 Scene Transition',
          singular: 'Scene Transition',
          icon: 'fa-sliders-simple',
          comm: false,
          is100: false,
          matchType: function(t) { return /^Scene Transition/i.test(t); },
          matchParent: function(t) { return t === 'Groups and Scenes'; },
          matchCode: null
      },
      hsmCustomRules: {
          key: 'hsmCustomRules',
          title: 'HSM Custom Monitoring Rules',
          singular: 'HSM Custom Rule',
          icon: 'fa-shield-halved',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'AlertCustom' || /^Custom Monitoring/i.test(t) || /^HSM Custom/i.test(t); },
          matchParent: function(t) { return /Safety Monitor/i.test(t); },
          matchCode: null
      },
      hsmBuiltIn: {
          key: 'hsmBuiltIn',
          title: 'Hubitat Safety Monitor (Built-In Rules)',
          singular: 'Hubitat Safety Monitor configuration',
          icon: 'fa-shield-check',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Hubitat Safety Monitor' || t === 'Hubitat\u00ae Safety Monitor'; },
          matchParent: function() { return false; },
          matchCode: null
      },
''' + "\n" + '''
      mirrorSwitchBindings: {
          key: 'mirrorSwitchBindings',
          title: 'Mirror / Switch Bindings',
          singular: 'Mirror / Switch Binding',
          icon: 'fa-clone',
          comm: 'both',
          is100: true,
          matchType: function(t) { return t === 'Mirror Me' || /^Mirror Me[- ]/i.test(t) || /^Switch Binding/i.test(t); },
          matchParent: function(t) { return t === 'Mirror' || /^Switch Bindings/i.test(t); },
          matchCode: function(n) { return /Switch Binding/i.test(n); }
      },
      modeManager: {
          key: 'modeManager',
          title: 'Mode Manager',
          singular: 'Mode Manager configuration',
          icon: 'fa-clock',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'Mode Manager' || t.indexOf('Mode Manager ') === 0 || t.indexOf('Mode Manager-') === 0; },
          matchParent: function() { return false; },
          matchCode: null
      },
      motionModeLighting: {
          key: 'motionModeLighting',
          title: 'Motion and Mode Lighting',
          singular: 'Motion/Mode Lighting rule',
          icon: 'fa-lightbulb',
          comm: false,
          is100: false,
          matchType: function(t) {
              return t === 'Motion Lighting' || t === 'Mode Lighting' ||
                  t.indexOf('Motion Lighting ') === 0 || t.indexOf('Motion Lighting-') === 0 ||
                  t.indexOf('Mode Lighting ') === 0 || t.indexOf('Mode Lighting-') === 0;
          },
          matchParent: function(t) { return t.indexOf('Motion and Mode Lighting') === 0; },
          matchCode: null
      },
      notifier: {
          key: 'notifier',
          title: 'Notifier 2.0',
          singular: 'Notifier rule',
          icon: 'fa-bell',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'Notifier' || t.indexOf('Notifier ') === 0 || t.indexOf('Notifier-') === 0; },
          matchParent: function(t) { return t === 'Notifications'; },
          matchCode: null
      },
      powerEnergyManager: {
          key: 'powerEnergyManager',
          title: 'Power and Energy Manager',
          singular: 'Power and Energy rule',
          icon: 'fa-plug-circle-bolt',
          comm: false,
          is100: true,
          matchType: function(t) { return /Load Shedding|Maximum Usage|Power Auto[- ]?Off/i.test(t); },
          matchParent: function(t) { return t === 'Power and Energy Manager'; },
          matchCode: null
      },
      roomLighting: {
          key: 'roomLighting',
          title: 'Room Lighting',
          singular: 'Room Lighting instance',
          icon: 'fa-lamp',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Room Lights' || /^Room Light/i.test(t) && t !== 'Room Lighting'; },
          matchParent: function(t) { return t === 'Room Lighting'; },
          matchCode: null
      },
      ruleMachine: {
          key: 'ruleMachine',
          title: 'Rule Machine 5.1',
          singular: 'Rule Machine 5.1 rule',
          icon: 'fa-gears',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Rule-5.1' || t === 'Rule-5.0' || /^Rule-5[.]/i.test(t); },
          matchParent: function(t) { return t === 'Rule Machine'; },
          matchCode: null
      },
      ruleMachineLegacy: {
          key: 'ruleMachineLegacy',
          title: 'Rule Machine Legacy (4.0 / 4.1)',
          singular: 'Legacy Rule Machine rule',
          icon: 'fa-clock-rotate-left',
          comm: false,
          is100: false,
          matchType: function(t) { return /^Rule-[34][.]/i.test(t); },
          matchParent: function(t) { return t === 'Rule Machine Legacy'; },
          matchCode: null
      },
      scene12: {
          key: 'scene12',
          title: 'Scene-1.2',
          singular: 'Scene-1.2 scene',
          icon: 'fa-palette',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Scene-1.2' || t === 'Scene-1.1' || /^Scene[- ]1[.]/i.test(t); },
          matchParent: function(t) { return t === 'Groups and Scenes'; },
          matchCode: null
      },
      simpleAutomationRules: {
          key: 'simpleAutomationRules',
          title: 'Simple Automation Rules 1.2',
          singular: 'Simple Automation Rule',
          icon: 'fa-bolt',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'Simple Automation Rule 1.2' || t.indexOf('Simple Automation Rule ') === 0 || t.indexOf('Simple Automation Rule-') === 0; },
          matchParent: function(t) { return t === 'Simple Automation Rules'; },
          matchCode: null
      },
      thermostatController: {
          key: 'thermostatController',
          title: 'Thermostat Controller',
          singular: 'Thermostat Controller instance',
          icon: 'fa-temperature-half',
          comm: false,
          is100: false,
          matchType: function(t) { return /^Thermostat Controller[- ]2/i.test(t) || t === 'Thermostat Controller Child' || (t.indexOf('Thermostat Controller') === 0 && t !== 'Thermostat Controllers'); },
          matchParent: function(t) { return t === 'Thermostat Controllers'; },
          matchCode: null
      },
      thermostatScheduler: {
          key: 'thermostatScheduler',
          title: 'Thermostat Scheduler',
          singular: 'Thermostat Scheduler',
          icon: 'fa-sliders-up',
          comm: false,
          is100: false,
          matchType: function(t) { return t === 'Thermostat Scheduler 2.0' || t === 'Thermostat Scheduler' || t.indexOf('Thermostat Scheduler ') === 0 || t.indexOf('Thermostat Scheduler-') === 0; },
          matchParent: function(t) { return t === 'Thermostat Schedulers'; },
          matchCode: null
      },
      vacationLighting: {
          key: 'vacationLighting',
          title: 'Vacation Lighting Simulator',
          singular: 'Vacation Lighting rule',
          icon: 'fa-plane-departure',
          comm: true,
          is100: false,
          matchType: function(t) { return /Vacation Lighting|At Home Simulator/i.test(t) && !/Parent/i.test(t); },
          matchParent: function(t) { return /Vacation Lighting.*Parent/i.test(t); },
          matchCode: function(n) { return /Vacation Lighting|At Home Simulator/i.test(n); }
      },
      visualRuleBuilder: {
          key: 'visualRuleBuilder',
          title: 'Visual Rule Builder 2.0',
          singular: 'Visual Rule Builder rule',
          icon: 'fa-diagram-project',
          comm: false,
          is100: true,
          matchType: function(t) { return t === 'Visual Rule Builder 2.0' || t.indexOf('Visual Rule Builder ') === 0 || t.indexOf('Visual Rule Builder-') === 0; },
          matchParent: function(t) { return t === 'Visual Rule Builder'; },
          matchCode: null
      },
      gentleWakeUp: {
          key: 'gentleWakeUp',
          title: 'Wake-Up / Gentle Wake-Up',
          singular: 'Wake-Up rule',
          icon: 'fa-sun',
          comm: true,
          is100: false,
          matchType: function(t) { return /Gentle Wake/i.test(t) || /^Wake[- ]?Up/i.test(t); },
          matchParent: function() { return false; },
          matchCode: function(n) { return /Gentle Wake|Wake[- ]?Up/i.test(n); }
      },
      webcore: {
          key: 'webcore',
          title: 'webCoRE',
          singular: 'webCoRE Piston',
          icon: 'fa-code-branch',
          comm: 'both',
          is100: false,
          matchType: function(t) { return /webCoRE Piston/i.test(t); },
          matchParent: function(t) { return /^webCoRE$/i.test(t); },
          matchCode: function(n) { return /webCoRE/i.test(n); }
      },
      zoneMotionControllers: {
          key: 'zoneMotionControllers',
          title: 'Zone Motion Controllers',
          singular: 'Motion Zone',
          icon: 'fa-bullseye',
          comm: false,
          is100: false,
          matchType: function(t) { return /^Motion Zone/i.test(t); },
          matchParent: function(t) { return t === 'Zone Motion Controllers'; },
          matchCode: null
      }
  };
''' + "\n" + '''

  var SORTED_IMPORT_SOURCE_KEYS = Object.keys(IMPORT_SOURCE_CATALOG).sort(function(a, b) {
      return IMPORT_SOURCE_CATALOG[a].title.toLowerCase().localeCompare(IMPORT_SOURCE_CATALOG[b].title.toLowerCase());
  });
  var TOTAL_IMPORT_SOURCES_CNT = SORTED_IMPORT_SOURCE_KEYS.length;

  var impAccEl = document.getElementById('importAccordion');
  var impSummaryMetaEl = document.getElementById('importAccordionSummaryMeta');
  var impHeadlineEl = document.getElementById('importAnalysisHeadline');
  var impOverviewSubhintEl = document.getElementById('importOverviewSubhint');
  var ovTbodyEl = document.getElementById('importOverviewTbody');
  var runAnalyzeBtn = document.getElementById('runImportAnalysisBtn');
  var runAnalyzeIcon = document.getElementById('runImportAnalysisIcon');
  var runAnalyzeLbl = document.getElementById('runImportAnalysisLabel');
  var srcFilterMountEl = document.getElementById('brImportSourceFilterMount');
  var visFilterMountEl = document.getElementById('brImportVisibilityMount');
  var brFilterInput = document.getElementById('brImportFilterInput');
  var brFilterClearBtn = document.getElementById('brImportFilterClearBtn');
  var brSelAllBtn = document.getElementById('brImportSelectAllBtn');
  var brSelNoneBtn = document.getElementById('brImportSelectNoneBtn');
  var brListEl = document.getElementById('brImportFlowsList');
  var brSelBadge = document.getElementById('brImportSelectedBadge');
  var brSumIcon = document.getElementById('brImportSummaryIcon');
  var brAutoSwRow = document.getElementById('brAutoSwitchRow');
  var brAutoSwWrap = document.getElementById('brImportAutoSwitchWrap');
  var brAutoSwCb = document.getElementById('brImportAutoSwitchCb');
  var brRunBtn = document.getElementById('rcBasicImportRunBtn');
  var brRunBtnLbl = document.getElementById('rcBasicImportRunBtnLabel');
  var brStatusWrap = document.getElementById('brImportStatusWrap');
  var brStatusLog = document.getElementById('brImportStatusLog');
  var candScrollEl = document.querySelector('.rc-import-candidates-scroll');

  var hubPresenceBySource = {};
  var importSourcesSummary = {};
  var allAnalyzedCandidates = [];
  var hasRunFullAnalysis = false;
  var presenceChecking = false;
  var lastPresenceCheckAt = 0;
  var brAnalyzing = false;
  var brImporting = false;
  var showAlreadyImported = false;

  // Sort states (Candidate default: grouped by Source ascending, then Name ascending)
  var ovSortCol = 'source';
  var ovSortDir = 'asc';
  var candSortCol = 'source';
  var candSortDir = 'asc';

  SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
      hubPresenceBySource[k] = { checked: false, ruleCount: 0, parentInstalled: false, codeInstalled: false, stubs: [] };
      importSourcesSummary[k] = { state: 'idle', total: 0, ready100: 0, similarFlow: 0, closestMatch: 0, importable: 0, alreadyImported: 0, cannotImport: 0 };
  });

  // PrimeVue Multi-Select (Source filter) & Single-Select (Candidates vs Include Imported)
  var sourceMultiSelect = null;
  var visibilityDropdown = null;
  if (srcFilterMountEl && window.createPrimeMultiSelectDropdown) {
      sourceMultiSelect = window.createPrimeMultiSelectDropdown({
          allLabel: 'All Sources',
          emptyLabel: '0 Sources',
          unitPlural: 'Sources',
          ariaLabel: 'Filter candidates by source',
          disabled: true,
          onChange: function() {
              renderAllOverviewRows();
              renderCandidateDetailRows();
          }
      });
      srcFilterMountEl.innerHTML = '';
      srcFilterMountEl.appendChild(sourceMultiSelect.el);
  }
  if (visFilterMountEl && window.createPrimeSingleSelectDropdown) {
      visibilityDropdown = window.createPrimeSingleSelectDropdown({
          options: [['candidates', 'Candidates Only'], ['all', 'Include Imported']],
          value: 'candidates',
          ariaLabel: 'Filter imported status',
          disabled: true,
          onChange: function(val) {
              showAlreadyImported = (val === 'all');
              syncFilterControlsState();
              renderCandidateDetailRows();
          }
      });
      visFilterMountEl.innerHTML = '';
      visFilterMountEl.appendChild(visibilityDropdown.el);
  }

  // Badge hover popups delegate directly to shared UI2 #rcGlobalHelpPortal via [data-hover-html]
  function hideImportDiffPopup() {
      if (window.hideRcHelpPortal) window.hideRcHelpPortal();
  }
  if (candScrollEl) {
      candScrollEl.addEventListener('scroll', hideImportDiffPopup, { passive: true });
  }
''' + "\n" + '''
  function natStrCmp(a, b) {
      return String(a || '').localeCompare(String(b || ''), undefined, { numeric: true, sensitivity: 'base' });
  }

  function parseSourceTreeWithPresence(nodes, sc, outRules, stateRef) {
      if (!Array.isArray(nodes)) return;
      nodes.forEach(function(n) {
          var d = n && n.data ? n.data : null;
          var tStr = d ? String(d.type || '') : '';
          if (d && sc.matchParent && sc.matchParent(tStr)) {
              stateRef.parentInstalled = true;
          }
          if (d && d.id && sc.matchType(tStr)) {
              var hasMatchingChild = false;
              if (Array.isArray(n.children) && n.children.length > 0 && tStr.indexOf('Button Controller-5') !== 0 && sc.key !== 'hsmBuiltIn') {
                  hasMatchingChild = n.children.some(function(ch) {
                      return ch && ch.data && sc.matchType(String(ch.data.type || ''));
                  });
              }
              if (hasMatchingChild) {
                  stateRef.parentInstalled = true;
              } else {
                  var rawHtml = String(d.name || '');
                  var stateBadge = d.disabled ? 'Disabled' : 'Active';
                  if (!d.disabled) {
                      if (/Paused/i.test(rawHtml)) stateBadge = 'Paused';
                      else if (/Required Expression false/i.test(rawHtml)) stateBadge = 'Req. Expr. false';
                      else if (/Restricted/i.test(rawHtml)) stateBadge = 'Restricted';
                  }
                  var clean = rawHtml.replace(/<span[^>]*>.*?<[/]span>/gi, '').replace(/<[^>]+>/g, '').replace(/&nbsp;/g, ' ').trim();
                  var childRuleIds = [];
                  if (Array.isArray(n.children) && n.children.length > 0 && tStr.indexOf('Button Controller-5') === 0) {
                      n.children.forEach(function(ch) {
                          if (ch && ch.data && ch.data.id) childRuleIds.push(Number(ch.data.id));
                      });
                  }
                  outRules.push({
                      id: Number(d.id),
                      sourceKey: sc.key,
                      sourceTitle: sc.title,
                      sourceSingular: sc.singular,
                      sourceIcon: sc.icon,
                      isCommunity: Boolean(sc.comm),
                      childRuleIds: childRuleIds,
                      name: clean || sc.singular,
                      disabled: Boolean(d.disabled),
                      basicStatus: stateBadge,
                      canSelect: false,
                      selected: false,
                      alreadyImported: false,
                      canImport: true,
                      matchPercent: 0,
                      matchedFlowName: '',
                      matchDiffs: [],
                      warnings: [],
                      analysisError: '',
                      statusJson: null,
                      importState: 'checking',
                      importNote: ''
                  });
                  if (childRuleIds.length > 0) return;
              }
          }
          if (n && Array.isArray(n.children) && n.children.length > 0) {
              parseSourceTreeWithPresence(n.children, sc, outRules, stateRef);
          }
      });
  }

  function getHubStatusRank(pres) {
      if (!pres || !pres.checked) return 0;
      if (pres.ruleCount > 0) return 1000 + pres.ruleCount;
      if (pres.parentInstalled) return 2;
      if (pres.codeInstalled) return 1;
      return 0;
  }

  function sortOverviewRowsDom() {
      if (!ovTbodyEl) return;
      var rows = Array.prototype.slice.call(ovTbodyEl.querySelectorAll('.rc-import-overview-row'));
      var mul = (ovSortDir === 'desc') ? -1 : 1;
      rows.sort(function(ra, rb) {
          var ka = ra.getAttribute('data-import-source') || '';
          var kb = rb.getAttribute('data-import-source') || '';
          var sa = IMPORT_SOURCE_CATALOG[ka] || { title: ka, comm: false, is100: false };
          var sb = IMPORT_SOURCE_CATALOG[kb] || { title: kb, comm: false, is100: false };
          var pa = hubPresenceBySource[ka] || {};
          var pb = hubPresenceBySource[kb] || {};
          var ua = importSourcesSummary[ka] || {};
          var ub = importSourcesSummary[kb] || {};
          var cmp = 0;
          if (ovSortCol === 'compat') {
              var ca = sa.is100 ? 0 : 1;
              var cb = sb.is100 ? 0 : 1;
              cmp = (ca - cb) * mul;
          } else if (ovSortCol === 'docs') {
              var da = ra.getAttribute('data-ov-doc') || '';
              var db = rb.getAttribute('data-ov-doc') || '';
              cmp = natStrCmp(da, db) * mul;
          } else if (ovSortCol === 'type') {
              var ta = sa.comm === 'both' ? 'Native / Community' : (sa.comm ? 'Community' : 'Native');
              var tb = sb.comm === 'both' ? 'Native / Community' : (sb.comm ? 'Community' : 'Native');
              cmp = natStrCmp(ta, tb) * mul;
          } else if (ovSortCol === 'hub') {
              cmp = (getHubStatusRank(pa) - getHubStatusRank(pb)) * mul;
          } else if (ovSortCol === 'analysis') {
              var aa = (ua.importable || 0) * 1000 + (ua.alreadyImported || 0);
              var ab = (ub.importable || 0) * 1000 + (ub.alreadyImported || 0);
              cmp = (aa - ab) * mul;
          } else {
              cmp = natStrCmp(sa.title, sb.title) * mul;
          }
          if (cmp !== 0) return cmp;
          return natStrCmp(sa.title, sb.title);
      });
      rows.forEach(function(r) { ovTbodyEl.appendChild(r); });

      document.querySelectorAll('#importOverviewTable th.rc-sortable-th').forEach(function(th) {
          var col = th.getAttribute('data-ov-sort');
          var active = (col === ovSortCol);
          th.classList.toggle('is-sorted', active);
          th.classList.toggle('p-highlight', active);
          th.setAttribute('aria-sort', active ? (ovSortDir === 'desc' ? 'descending' : 'ascending') : 'none');
          var ic = th.querySelector('.rc-sort-icon');
          if (ic) {
              ic.className = 'fa-regular ' + (active ? (ovSortDir === 'desc' ? 'fa-arrow-down' : 'fa-arrow-up') : 'fa-sort') + ' rc-sort-icon';
          }
      });
  }

  function renderOverviewRowDom(srcKey) {
      var hubCell = document.querySelector('[data-ov-hub="' + srcKey + '"]');
      var anaCell = document.querySelector('[data-ov-ana="' + srcKey + '"]');
      var rowEl = document.querySelector('.rc-import-overview-row[data-import-source="' + srcKey + '"]');
      var sc = IMPORT_SOURCE_CATALOG[srcKey];
      var pres = hubPresenceBySource[srcKey] || { checked: false, ruleCount: 0, parentInstalled: false, codeInstalled: false };
      var sum = importSourcesSummary[srcKey] || { state: 'idle', total: 0, ready100: 0, similarFlow: 0, closestMatch: 0, importable: 0, alreadyImported: 0, cannotImport: 0 };

      if (hubCell) {
          if (!pres.checked) {
              hubCell.innerHTML = '<span class="rc-import-muted-badge">Checking...</span>';
          } else if (pres.ruleCount > 0) {
              hubCell.innerHTML = '<span class="p-tag p-tag-success text-xs px-2 py-1 border-round white-space-nowrap">In use (' + pres.ruleCount + ')</span>';
          } else if (pres.parentInstalled) {
              hubCell.innerHTML = '<span class="rc-sensor-badge">Installed (0 used)</span>';
          } else if (pres.codeInstalled) {
              hubCell.innerHTML = '<span class="rc-sensor-badge">Code installed (0 used)</span>';
          } else {
              hubCell.innerHTML = '<span class="rc-import-muted-badge">Not installed</span>';
          }
      }

      if (anaCell) {
          if (sum.state === 'queued') {
              anaCell.innerHTML = '<span class="text-xs text-500">Queued (' + pres.ruleCount + ')...</span>';
          } else if (sum.state === 'analyzing') {
              anaCell.innerHTML = '<span class="text-xs text-primary font-medium"><i class="fa-regular fa-spinner fa-spin mr-1"></i>Analyzing (' + pres.ruleCount + ')...</span>';
          } else if (sum.state === 'error') {
              anaCell.innerHTML = '<span class="p-tag p-tag-danger text-xs px-2 py-1 border-round white-space-nowrap">Check failed</span>';
          } else if (sum.state === 'ready') {
              if (sum.total === 0) {
                  anaCell.innerHTML = '<span class="text-xs text-500">&mdash;</span>';
              } else {
                  var chips = [];
                  if (sum.ready100 > 0) {
                      chips.push('<span class="p-tag p-tag-success text-xs px-2 py-1 border-round white-space-nowrap">' + sum.ready100 + ' ready</span>');
                  }
                  if (sum.closestMatch > 0) {
                      chips.push('<span class="p-tag p-tag-warning text-xs px-2 py-1 border-round white-space-nowrap">' + sum.closestMatch + ' closest match</span>');
                  }
                  if (sum.similarFlow > 0) {
                      chips.push('<span class="p-tag p-tag-info text-xs px-2 py-1 border-round white-space-nowrap">' + sum.similarFlow + ' similar ' + (sum.similarFlow === 1 ? 'Flow' : 'Flows') + '</span>');
                  }
                  if (sum.alreadyImported > 0) {
                      var impTxt = (sum.alreadyImported === sum.total)
                          ? ('All ' + sum.total + ' imported')
                          : (sum.alreadyImported + ' imported');
                      chips.push('<span class="rc-sensor-badge"><i class="fa-regular fa-check mr-1"></i>' + impTxt + '</span>');
                  }
                  if (sum.cannotImport > 0) {
                      chips.push('<span class="p-tag p-tag-danger text-xs px-2 py-1 border-round white-space-nowrap">' + sum.cannotImport + ' unsupported</span>');
                  }
                  anaCell.innerHTML = '<div class="flex flex-wrap align-items-center gap-1">' + chips.join('') + '</div>';
              }
          } else {
              if (pres.checked && pres.ruleCount > 0) {
                  anaCell.innerHTML = '<span class="text-xs text-600">Pending analysis</span>';
              } else {
                  anaCell.innerHTML = '<span class="text-xs text-500">&mdash;</span>';
              }
          }
      }

      if (rowEl && sc) {
          var canClickFilter = hasRunFullAnalysis && pres.ruleCount > 0;
          var isFilteredOnly = Boolean(
              canClickFilter && sourceMultiSelect && !sourceMultiSelect.isAllSelected() &&
              sourceMultiSelect.isAllowed(sc.title)
          );
          rowEl.classList.toggle('is-clickable', canClickFilter);
          rowEl.classList.toggle('is-active-filter', isFilteredOnly);
      }
  }

  function renderAllOverviewRows() {
      SORTED_IMPORT_SOURCE_KEYS.forEach(renderOverviewRowDom);
      sortOverviewRowsDom();
  }

  function recomputeSourceSummaryFromCandidates(srcKey) {
      var list = allAnalyzedCandidates.filter(function(r) { return r.sourceKey === srcKey; });
      var r100 = 0;
      var simFlow = 0;
      var closest = 0;
      var alr = 0;
      var bad = 0;
      list.forEach(function(r) {
          if (r.alreadyImported) {
              alr++;
          } else if (!r.canImport) {
              bad++;
          } else {
              if (Array.isArray(r.warnings) && r.warnings.length > 0) {
                  closest++;
              } else {
                  r100++;
              }
              if (r.matchPercent >= 25) {
                  simFlow++;
              }
          }
      });
      importSourcesSummary[srcKey] = {
          state: 'ready',
          total: list.length,
          ready100: r100,
          similarFlow: simFlow,
          closestMatch: closest,
          importable: r100 + closest,
          alreadyImported: alr,
          cannotImport: bad
      };
      renderOverviewRowDom(srcKey);
      if (ovSortCol === 'analysis') sortOverviewRowsDom();
  }

  function syncOverallSummaryHeadline() {
      var usedSources = 0;
      var totalStubs = 0;
      SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
          var p = hubPresenceBySource[k];
          if (p && p.ruleCount > 0) {
              usedSources++;
              totalStubs += p.ruleCount;
          }
      });

      if (!hasRunFullAnalysis) {
          if (impSummaryMetaEl) {
              impSummaryMetaEl.textContent = totalStubs > 0
                  ? (usedSources + (usedSources === 1 ? ' source' : ' sources') + ' in use \u00b7 ' + totalStubs + (totalStubs === 1 ? ' rule' : ' rules'))
                  : (TOTAL_IMPORT_SOURCES_CNT + ' sources');
          }
          if (impHeadlineEl && lastPresenceCheckAt > 0 && !brAnalyzing) {
              if (totalStubs > 0) {
                  impHeadlineEl.innerHTML = 'Detected <strong>' + totalStubs + (totalStubs === 1 ? ' rule' : ' rules') + '</strong> across <strong>' + usedSources + '</strong> active Hubitat ' + (usedSources === 1 ? 'source' : 'sources') + '. Click <strong>Analyze</strong> to inspect rules, check match levels against existing Flows, and populate candidates.';
              } else {
                  impHeadlineEl.innerHTML = 'Checked all ' + TOTAL_IMPORT_SOURCES_CNT + ' supported Native and Community sources &mdash; no rules are currently configured in those apps on this hub.';
              }
          }
          return;
      }

      var totalCand = allAnalyzedCandidates.filter(function(r) { return r.canImport && !r.alreadyImported; }).length;
      var totalAlr = allAnalyzedCandidates.filter(function(r) { return r.alreadyImported; }).length;
      var total100 = allAnalyzedCandidates.filter(function(r) {
          return r.canImport && !r.alreadyImported && (!Array.isArray(r.warnings) || r.warnings.length === 0);
      }).length;
      var totalClosest = totalCand - total100;

      if (impSummaryMetaEl) {
          impSummaryMetaEl.textContent = totalCand > 0
              ? (totalCand + (totalCand === 1 ? ' candidate' : ' candidates') + (totalAlr > 0 ? (' \u00b7 ' + totalAlr + ' imported') : ''))
              : (totalAlr > 0 ? ('All ' + totalAlr + ' imported') : '0 candidates');
      }
      if (impHeadlineEl && !brAnalyzing) {
          if (allAnalyzedCandidates.length === 0) {
              impHeadlineEl.innerHTML = 'Analysis complete &mdash; no installed rules were found across the ' + TOTAL_IMPORT_SOURCES_CNT + ' supported sources.';
          } else if (totalCand === 0 && totalAlr === allAnalyzedCandidates.length) {
              impHeadlineEl.innerHTML = 'Analysis complete (<strong>' + allAnalyzedCandidates.length + '</strong> rules across <strong>' + usedSources + '</strong> sources): all <strong>' + totalAlr + '</strong> rules are already 100% imported into Flows.';
          } else {
              var detailParts = [];
              if (total100 > 0) detailParts.push(total100 + ' at 100%');
              if (totalClosest > 0) detailParts.push(totalClosest + ' closest match');
              var breakdownStr = detailParts.length > 0 ? (' (' + detailParts.join(', ') + ')') : '';
              impHeadlineEl.innerHTML = 'Analysis complete (<strong>' + allAnalyzedCandidates.length + '</strong> rules across <strong>' + usedSources + '</strong> sources): <strong>' + totalCand + '</strong> import ' + (totalCand === 1 ? 'candidate' : 'candidates') + ' ready' + breakdownStr + (totalAlr > 0 ? (' &middot; <strong>' + totalAlr + '</strong> already imported.') : '.');
          }
      }
  }

  async function checkImportSourcesPresence(forceRefresh) {
      if (presenceChecking || brAnalyzing || brImporting) return;
      if (!forceRefresh && lastPresenceCheckAt > 0 && (Date.now() - lastPresenceCheckAt) < 8000) return;
      presenceChecking = true;
      try {
          var results = await Promise.all([
              fetch('/hub2/appsList', { cache: 'no-store' }).then(function(r) { return r.ok ? r.json() : null; }),
              fetch('/app/list/data', { cache: 'no-store' }).then(function(r) { return r.ok ? r.json() : null; }).catch(function() { return null; })
          ]);
          var appsData = results[0];
          var codeList = Array.isArray(results[1]) ? results[1] : [];
          var appsTree = (appsData && Array.isArray(appsData.apps)) ? appsData.apps : [];

          SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
              var sc = IMPORT_SOURCE_CATALOG[k];
              var found = [];
              var stateRef = { parentInstalled: false };
              parseSourceTreeWithPresence(appsTree, sc, found, stateRef);
              found.sort(function(a, b) { return natStrCmp(a.name, b.name) || (a.id - b.id); });
              var codeFound = false;
              if (sc.matchCode && codeList.length > 0) {
                  codeFound = codeList.some(function(c) {
                      var nm = String((c && (c.name || c.title)) || '');
                      return sc.matchCode(nm);
                  });
              }
              hubPresenceBySource[k] = {
                  checked: true,
                  ruleCount: found.length,
                  parentInstalled: stateRef.parentInstalled,
                  codeInstalled: codeFound,
                  stubs: found
              };
          });
          lastPresenceCheckAt = Date.now();
          renderAllOverviewRows();
          syncOverallSummaryHeadline();
      } catch (err) {
          SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
              hubPresenceBySource[k].checked = true;
          });
          renderAllOverviewRows();
      }
      presenceChecking = false;
  }
''' + "\n" + '''
  async function fetchSourceItemStatusWithChildren(item) {
      try {
          var r = await fetch('/installedapp/statusJson/' + encodeURIComponent(item.id), { cache: 'no-store' });
          if (!r.ok) return null;
          var mainJson = await r.json();
          if (!mainJson) return null;
          if (Array.isArray(item.childRuleIds) && item.childRuleIds.length > 0) {
              var childPayloads = await Promise.all(item.childRuleIds.map(function(cid) {
                  return fetch('/installedapp/statusJson/' + encodeURIComponent(cid), { cache: 'no-store' })
                      .then(function(cr) { return cr.ok ? cr.json() : null; })
                      .catch(function() { return null; });
              }));
              mainJson.childRules = childPayloads.filter(function(cp) { return cp != null; });
          }
          return mainJson;
      } catch (e) {
          return null;
      }
  }

  function formatCleanWarningText(w, ruleName) {
      var txt = String(w || '').trim();
      txt = txt.replace(/^Not 100% identical:[ ]*/i, '');
      if (ruleName) {
          var targetSub = " in '" + ruleName + "'";
          var pos = txt.indexOf(targetSub);
          if (pos !== -1) {
              txt = txt.substring(0, pos) + txt.substring(pos + targetSub.length);
          }
      }
      return txt;
  }

  function getCandidatePlainNotesText(r) {
      if (!r.canImport && r.analysisError) {
          return String(r.analysisError);
      }
      var parts = [];
      if (Array.isArray(r.warnings) && r.warnings.length > 0) {
          r.warnings.forEach(function(w) { parts.push(formatCleanWarningText(w, r.name)); });
      }
      if (r.alreadyImported && r.matchedFlowName) {
          parts.push('Matches existing Flow "' + r.matchedFlowName + '"');
      } else if (r.matchPercent >= 25 && r.matchedFlowName) {
          parts.push('Similar to Flow "' + r.matchedFlowName + '" (' + r.matchPercent + '% match)');
      }
      return parts.join(' ');
  }

  function buildCandidateNotesHtml(r) {
      if (r.importState === 'checking') {
          return '<span class="text-xs text-500">&mdash;</span>';
      }
      if (!r.canImport && r.analysisError) {
          return '<div class="text-xs text-red-500 line-height-3">' + escapeHtml(r.analysisError) + '</div>';
      }
      var lines = [];
      if (Array.isArray(r.warnings) && r.warnings.length > 0) {
          r.warnings.forEach(function(w) {
              lines.push('<div><i class="fa-regular fa-circle-info text-orange-500 mr-1"></i>' + escapeHtml(formatCleanWarningText(w, r.name)) + '</div>');
          });
      }
      if (r.alreadyImported && r.matchedFlowName && r.importState !== 'imported') {
          lines.push('<div class="text-600">100% identical to Flow <strong>' + escapeHtml(r.matchedFlowName) + '</strong></div>');
      } else if (r.matchPercent >= 25 && r.matchedFlowName) {
          lines.push('<div class="text-600">Overlaps existing Flow <strong>' + escapeHtml(r.matchedFlowName) + '</strong> (' + r.matchPercent + '% &mdash; hover <em>Similar</em> badge for diff)</div>');
      }
      if (lines.length === 0) {
          return '<span class="text-xs text-400">&mdash;</span>';
      }
      return '<div class="text-xs text-700 line-height-3 flex flex-column gap-1">' + lines.join('') + '</div>';
  }

  function getCandidateMatchRank(r) {
      if (r.importState === 'imported') return 0;
      if (r.alreadyImported) return 1;
      if (r.canImport && r.matchPercent >= 25) return 2;
      if (r.canImport) return 3;
      return 4;
  }

  function compareCandidatesForCurrentSort(a, b) {
      var mul = (candSortDir === 'desc') ? -1 : 1;
      var cmp = 0;
      if (candSortCol === 'selected') {
          var sa = (a.selected && a.canSelect) ? 0 : (a.canSelect ? 1 : 2);
          var sb = (b.selected && b.canSelect) ? 0 : (b.canSelect ? 1 : 2);
          cmp = (sa - sb) * mul;
      } else if (candSortCol === 'name') {
          cmp = natStrCmp(a.name, b.name) * mul;
      } else if (candSortCol === 'match') {
          cmp = (getCandidateMatchRank(a) - getCandidateMatchRank(b)) * mul;
          if (cmp === 0) cmp = ((b.matchPercent || 0) - (a.matchPercent || 0)) * mul;
          if (cmp === 0) {
              var wa = (Array.isArray(a.warnings) && a.warnings.length > 0) ? 1 : 0;
              var wb = (Array.isArray(b.warnings) && b.warnings.length > 0) ? 1 : 0;
              cmp = (wa - wb) * mul;
          }
      } else if (candSortCol === 'notes') {
          var na = getCandidatePlainNotesText(a);
          var nb = getCandidatePlainNotesText(b);
          if (Boolean(na) !== Boolean(nb)) {
              cmp = (na ? -1 : 1) * mul;
          } else {
              cmp = natStrCmp(na, nb) * mul;
          }
      } else {
          // Default ('source'): group by Source (asc/desc), then Name alphabetically (asc)
          cmp = natStrCmp(a.sourceTitle, b.sourceTitle) * mul;
      }
      if (cmp !== 0) return cmp;
      var tieSrc = natStrCmp(a.sourceTitle, b.sourceTitle);
      if (candSortCol === 'source') {
          var tieNameFirst = natStrCmp(a.name, b.name);
          if (tieNameFirst !== 0) return tieNameFirst;
          return (a.id || 0) - (b.id || 0);
      }
      if (tieSrc !== 0) return tieSrc;
      var tieName = natStrCmp(a.name, b.name);
      if (tieName !== 0) return tieName;
      return (a.id || 0) - (b.id || 0);
  }

  function syncCandidateSortHeadersDom() {
      document.querySelectorAll('#importCandidateTable th.rc-sortable-th').forEach(function(th) {
          var col = th.getAttribute('data-cand-sort');
          var active = (col === candSortCol);
          th.classList.toggle('is-sorted', active);
          th.classList.toggle('p-highlight', active);
          th.setAttribute('aria-sort', active ? (candSortDir === 'desc' ? 'descending' : 'ascending') : 'none');
          var ic = th.querySelector('.rc-sort-icon');
          if (ic) {
              ic.className = 'fa-regular ' + (active ? (candSortDir === 'desc' ? 'fa-arrow-down' : 'fa-arrow-up') : 'fa-sort') + ' rc-sort-icon';
          }
      });
  }

  function syncFilterControlsState() {
      var hasAny = allAnalyzedCandidates.length > 0;
      var candCnt = allAnalyzedCandidates.filter(function(r) {
          return !r.alreadyImported || r.importState === 'imported';
      }).length;
      var totalCnt = allAnalyzedCandidates.length;

      if (sourceMultiSelect) {
          var srcTitles = [];
          SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
              var anyInSrc = allAnalyzedCandidates.some(function(r) {
                  return r.sourceKey === k && (showAlreadyImported || !r.alreadyImported || r.importState === 'imported');
              });
              if (anyInSrc) srcTitles.push(IMPORT_SOURCE_CATALOG[k].title);
          });
          sourceMultiSelect.setOptions(srcTitles);
          sourceMultiSelect.setDisabled(!hasAny || brAnalyzing || brImporting || srcTitles.length === 0);
      }

      if (visibilityDropdown) {
          visibilityDropdown.setOptions([
              ['candidates', hasAny ? ('Candidates Only (' + candCnt + ')') : 'Candidates Only'],
              ['all', hasAny ? ('Include Imported (' + totalCnt + ')') : 'Include Imported']
          ]);
          visibilityDropdown.setDisabled(!hasAny || brAnalyzing || brImporting);
      }

      if (brFilterInput) {
          brFilterInput.disabled = (!hasAny || brAnalyzing);
      }
  }

  function getActiveImportFilterQuery() {
      return brFilterInput ? String(brFilterInput.value || '').trim().toLowerCase() : '';
  }

  function getRuleStatusSearchText(r) {
      var notesTxt = getCandidatePlainNotesText(r);
      var hasWarns = Array.isArray(r.warnings) && r.warnings.length > 0;
      var compatTxt = hasWarns ? 'closest match' : '100% compatible';
      if (r.alreadyImported) return 'already imported ' + compatTxt + ' ' + notesTxt;
      if (!r.canImport) return 'cannot import ' + notesTxt;
      var simTxt = (r.matchPercent >= 25) ? ('similar flow ' + r.matchPercent + '% ') : 'no match new ';
      return compatTxt + ' ' + simTxt + notesTxt;
  }

  function isCandidateVisible(r) {
      if (!showAlreadyImported && r.alreadyImported && r.importState !== 'imported') return false;
      if (sourceMultiSelect && !sourceMultiSelect.isAllowed(r.sourceTitle)) return false;
      var q = getActiveImportFilterQuery();
      if (!q) return true;
      var hay = (String(r.sourceTitle || '') + ' ' + String(r.name || '') + ' ' + String(r.basicStatus || '') + ' ' + getRuleStatusSearchText(r)).toLowerCase();
      return hay.indexOf(q) !== -1;
  }

  function syncCandidateSelectionSummary() {
      var selectableAll = allAnalyzedCandidates.filter(function(r) { return r.canSelect; });
      var selTotal = selectableAll.filter(function(r) { return r.selected; }).length;
      var visibleSelectable = allAnalyzedCandidates.filter(function(r) { return r.canSelect && isCandidateVisible(r); });
      var visibleSelectedCnt = visibleSelectable.filter(function(r) { return r.selected; }).length;
      var hasSourceSubFilter = Boolean(sourceMultiSelect && !sourceMultiSelect.isAllSelected());

      if (brSelBadge) {
          brSelBadge.textContent = selTotal + ' / ' + selectableAll.length + ' selected';
          brSelBadge.className = 'rc-sensor-badge ' + (selTotal > 0 ? 'is-active' : '');
      }
      if (brSumIcon) {
          brSumIcon.className = selTotal > 0 ? 'fa-regular fa-circle-check text-green-500' : 'fa-regular fa-circle-info text-600';
      }
      if (brSelAllBtn) {
          var allDis = !hasRunFullAnalysis || brImporting || brAnalyzing || visibleSelectable.length === 0 || visibleSelectedCnt === visibleSelectable.length;
          brSelAllBtn.disabled = allDis;
          brSelAllBtn.classList.toggle('p-disabled', allDis);
      }
      if (brSelNoneBtn) {
          var hasFilter = hasSourceSubFilter || Boolean(getActiveImportFilterQuery());
          var clrDis = !hasRunFullAnalysis || brImporting || brAnalyzing || (hasFilter ? visibleSelectedCnt === 0 : selTotal === 0);
          brSelNoneBtn.disabled = clrDis;
          brSelNoneBtn.classList.toggle('p-disabled', clrDis);
      }
      if (brRunBtn && !brImporting) {
          var runDis = brAnalyzing || selTotal === 0;
          brRunBtn.disabled = runDis;
          brRunBtn.classList.toggle('p-disabled', runDis);
          if (brRunBtnLbl) {
              brRunBtnLbl.textContent = brAnalyzing ? 'Analyzing...' : (selTotal > 0 ? ('Import Selected (' + selTotal + ')') : 'Import Selected');
          }
      }
  }

  function buildImportStatusBadgeHtml(r) {
      if (r.importState === 'checking') {
          return '<span class="rc-sensor-badge">Analyzing...</span>';
      }
      if (r.importState === 'running') {
          return '<span class="p-tag p-tag-info text-xs px-2 py-1 border-round white-space-nowrap"><i class="fa-regular fa-spinner fa-spin mr-1"></i>Importing...</span>';
      }
      if (r.importState === 'imported') {
          return '<span class="p-tag p-tag-success text-xs px-2 py-1 border-round white-space-nowrap">' + escapeHtml(r.importNote || 'Imported') + '</span>';
      }
      if (r.importState === 'error') {
          var failHover = '<strong>Import failed:</strong> ' + escapeHtml(r.analysisError || 'Unknown error');
          return '<span class="p-tag p-tag-danger text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="' + escapeHtml(failHover) + '">Failed</span>';
      }
      if (!r.canImport && !r.alreadyImported) {
          var errHover = '<strong>Cannot import:</strong> ' + escapeHtml(r.analysisError || ('Unsupported ' + (r.sourceSingular || 'rule') + ' configuration.'));
          return '<span class="p-tag p-tag-danger text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="' + escapeHtml(errHover) + '">Cannot import</span>';
      }

      var pills = [];
      if (r.alreadyImported) {
          var exHover = r.matchedFlowName
              ? ('<strong>100% content match</strong> with existing Flow <strong>' + escapeHtml(r.matchedFlowName) + '</strong>.<div class="text-600 mt-1">All triggers, conditions, restrictions, waits, and actions match identically.</div>')
              : '<strong>100% content match</strong> with an existing Flow.';
          pills.push('<span class="rc-sensor-badge rc-import-badge-hover white-space-nowrap" tabindex="0" data-hover-html="' + escapeHtml(exHover) + '">Already imported</span>');
      } else if (r.matchPercent >= 25) {
          var hdr = r.matchedFlowName
              ? ('<strong>' + r.matchPercent + '% Flow overlap</strong> with existing Flow <strong>' + escapeHtml(r.matchedFlowName) + '</strong>')
              : ('<strong>' + r.matchPercent + '% Flow overlap</strong>');
          var diffsArr = Array.isArray(r.matchDiffs) ? r.matchDiffs : [];
          var diffListHtml = diffsArr.length > 0
              ? ('<div class="text-600 mt-1 font-semibold">Differences from existing Flow:</div><ul class="rc-import-diff-list">' + diffsArr.map(function(d) { return '<li>' + escapeHtml(d) + '</li>'; }).join('') + '</ul>')
              : '<div class="text-600 mt-1">Shares devices or actions with this Flow, with modified parameters or steps.</div>';
          var simHover = hdr + diffListHtml;
          pills.push('<span class="p-tag p-tag-info text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="' + escapeHtml(simHover) + '">Similar &middot; ' + r.matchPercent + '%</span>');
      } else {
          var newHover = '<strong>No existing Flow match (0% overlap):</strong> No existing Flow shares this rule&rsquo;s triggers and actions &mdash; imports cleanly as a new Flow.';
          pills.push('<span class="rc-import-muted-badge rc-import-badge-hover white-space-nowrap" tabindex="0" data-hover-html="' + escapeHtml(newHover) + '">No match</span>');
      }

      // Only add a yellow notification badge when this candidate cannot be imported 100% identically
      var warnArr = Array.isArray(r.warnings) ? r.warnings : [];
      if (warnArr.length > 0) {
          var wHover = '<strong><i class="fa-regular fa-triangle-exclamation mr-1"></i>Not 100% identical (' + warnArr.length + (warnArr.length === 1 ? ' workaround' : ' workarounds') + '):</strong><ul class="rc-import-diff-list mt-1">' +
              warnArr.map(function(w) { return '<li>' + escapeHtml(formatCleanWarningText(w, r.name)) + '</li>'; }).join('') + '</ul>';
          pills.push('<span class="p-tag p-tag-warning text-xs px-2 py-1 border-round white-space-nowrap rc-import-badge-hover" tabindex="0" data-hover-html="' + escapeHtml(wHover) + '"><i class="fa-regular fa-triangle-exclamation mr-1"></i>Closest match</span>');
      }

      return '<div class="flex flex-wrap align-items-center gap-1">' + pills.join('') + '</div>';
  }
''' + "\n" + '''
  function renderCandidateDetailRows() {
      if (!brListEl) return;
      hideImportDiffPopup();
      syncCandidateSortHeadersDom();

      if (!hasRunFullAnalysis && !brAnalyzing && allAnalyzedCandidates.length === 0) {
          brListEl.innerHTML = '<tr><td colspan="5" class="p-4 text-center text-sm text-600"><i class="fa-regular fa-magnifying-glass mr-2 text-primary"></i>Click <strong>Analyze</strong> above to scan installed Hubitat rules and populate potential import candidates here.</td></tr>';
          syncCandidateSelectionSummary();
          return;
      }

      if (allAnalyzedCandidates.length === 0) {
          var emptyMsg = brAnalyzing
              ? '<i class="fa-regular fa-spinner fa-spin mr-2 text-primary"></i>Scanning installed Hubitat rules and streaming candidates...'
              : ('No installed rules were found across the ' + TOTAL_IMPORT_SOURCES_CNT + ' supported Hubitat sources.');
          brListEl.innerHTML = '<tr><td colspan="5" class="p-4 text-center text-sm text-600">' + emptyMsg + '</td></tr>';
          syncCandidateSelectionSummary();
          return;
      }

      var visibleEntries = [];
      allAnalyzedCandidates.forEach(function(r, idx) {
          if (isCandidateVisible(r)) visibleEntries.push({ r: r, idx: idx });
      });
      visibleEntries.sort(function(ea, eb) {
          return compareCandidatesForCurrentSort(ea.r, eb.r);
      });

      if (visibleEntries.length === 0) {
          var hiddenImpCnt = allAnalyzedCandidates.filter(function(r) {
              return r.alreadyImported && r.importState !== 'imported' && (!sourceMultiSelect || sourceMultiSelect.isAllowed(r.sourceTitle));
          }).length;
          if (!showAlreadyImported && hiddenImpCnt > 0 && !getActiveImportFilterQuery()) {
              brListEl.innerHTML = '<tr><td colspan="5" class="p-4 text-center text-sm text-600">All <strong>' + hiddenImpCnt + '</strong> matching ' + (hiddenImpCnt === 1 ? 'rule is' : 'rules are') + ' already 100% imported into Flows. Switch the status filter above to <strong>Include Imported</strong> to view them.</td></tr>';
          } else {
              brListEl.innerHTML = '<tr><td colspan="5" class="p-4 text-center text-sm text-600">No candidate rules match the current filter.</td></tr>';
          }
          syncCandidateSelectionSummary();
          return;
      }

      brListEl.innerHTML = visibleEntries.map(function(entry) {
          var r = entry.r;
          var idx = entry.idx;
          var isSel = Boolean(r.selected && r.canSelect);
          var rowDis = !r.canSelect || brImporting || brAnalyzing;
          var trCls = 'rc-import-cand-row' + (isSel ? ' is-selected p-highlight' : '') + (!r.canSelect && r.importState !== 'checking' ? ' is-disabled' : '');
          var swCls = 'p-inputswitch p-component p-inputswitch-fixed-width' + (isSel ? ' p-highlight' : '') + (rowDis ? ' p-disabled' : '');
          var statusBadgeHtml = buildImportStatusBadgeHtml(r);
          var notesHtml = buildCandidateNotesHtml(r);
          return '<tr class="' + trCls + '" data-idx="' + idx + '">' +
              '<td>' +
                  '<div class="' + swCls + '" data-pc-name="inputswitch" data-pc-section="root" data-p-highlight="' + (isSel ? 'true' : 'false') + '" data-p-disabled="' + (rowDis ? 'true' : 'false') + '" style="position:relative;">' +
                      '<input type="checkbox" role="switch" class="p-inputswitch-input br-row-cb" data-idx="' + idx + '" aria-checked="' + (isSel ? 'true' : 'false') + '"' + (isSel ? ' checked' : '') + (rowDis ? ' disabled' : '') + '>' +
                      '<span class="p-inputswitch-slider"></span>' +
                  '</div>' +
              '</td>' +
              '<td><div class="flex align-items-center gap-2 rc-cell-ellipsis" title="' + escapeHtml(r.sourceTitle) + '"><i class="fa-regular ' + escapeHtml(r.sourceIcon || 'fa-bolt') + ' text-600 flex-shrink-0"></i><span class="text-sm text-800 rc-cell-ellipsis">' + escapeHtml(r.sourceTitle) + '</span></div></td>' +
              '<td><div class="font-medium text-900">' + escapeHtml(r.name) + ' <span class="text-500 font-normal text-xs">(' + escapeHtml(r.basicStatus) + ')</span></div></td>' +
              '<td>' + statusBadgeHtml + '</td>' +
              '<td>' + notesHtml + '</td>' +
          '</tr>';
      }).join('');

      brListEl.querySelectorAll('.rc-import-cand-row').forEach(function(tr) {
          var i = Number(tr.getAttribute('data-idx'));
          var r = allAnalyzedCandidates[i];
          var cb = tr.querySelector('.br-row-cb');
          if (!r || !cb) return;
          tr.onclick = function(e) {
              if (e.target === cb || (e.target && e.target.closest && e.target.closest('a, .rc-import-badge-hover'))) return;
              e.preventDefault();
              if (!r.canSelect || brImporting || brAnalyzing) return;
              r.selected = !r.selected;
              renderCandidateDetailRows();
          };
          cb.onchange = function(e) {
              e.stopPropagation();
              if (!r.canSelect || brImporting || brAnalyzing) return;
              r.selected = Boolean(cb.checked);
              renderCandidateDetailRows();
          };
      });

      syncCandidateSelectionSummary();
  }

  async function runConsolidatedImportAnalysis() {
      if (brAnalyzing || brImporting) return;
      brAnalyzing = true;
      if (runAnalyzeBtn) {
          runAnalyzeBtn.disabled = true;
          runAnalyzeBtn.classList.add('p-disabled');
      }
      if (runAnalyzeIcon) runAnalyzeIcon.className = 'p-button-icon p-button-icon-left fa-regular fa-spinner fa-spin';
      if (runAnalyzeLbl) runAnalyzeLbl.textContent = 'Analyzing...';
      if (brStatusWrap) brStatusWrap.style.display = 'none';
      if (brStatusLog) brStatusLog.innerHTML = '';

      allAnalyzedCandidates = [];
      if (sourceMultiSelect) sourceMultiSelect.resetAll(true);
      syncFilterControlsState();
      renderCandidateDetailRows();

      try {
          if (window._rcDevicePoolSyncPromise) {
              try { await window._rcDevicePoolSyncPromise; } catch (eSync) {}
          }
          var results = await Promise.all([
              fetch('/hub2/appsList', { cache: 'no-store' }).then(function(r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); }),
              fetch('/app/list/data', { cache: 'no-store' }).then(function(r) { return r.ok ? r.json() : null; }).catch(function() { return null; })
          ]);
          var appsData = results[0];
          var codeList = Array.isArray(results[1]) ? results[1] : [];
          var appsTree = (appsData && Array.isArray(appsData.apps)) ? appsData.apps : [];

          var activeSources = [];
          SORTED_IMPORT_SOURCE_KEYS.forEach(function(k) {
              var sc = IMPORT_SOURCE_CATALOG[k];
              var found = [];
              var stateRef = { parentInstalled: false };
              parseSourceTreeWithPresence(appsTree, sc, found, stateRef);
              found.sort(function(a, b) { return natStrCmp(a.name, b.name) || (a.id - b.id); });
              var codeFound = false;
              if (sc.matchCode && codeList.length > 0) {
                  codeFound = codeList.some(function(c) {
                      var nm = String((c && (c.name || c.title)) || '');
                      return sc.matchCode(nm);
                  });
              }
              hubPresenceBySource[k] = {
                  checked: true,
                  ruleCount: found.length,
                  parentInstalled: stateRef.parentInstalled,
                  codeInstalled: codeFound,
                  stubs: found
              };
              if (found.length > 0) {
                  importSourcesSummary[k] = { state: 'queued', total: found.length, ready100: 0, similarFlow: 0, closestMatch: 0, importable: 0, alreadyImported: 0, cannotImport: 0 };
                  activeSources.push(k);
              } else {
                  importSourcesSummary[k] = { state: 'ready', total: 0, ready100: 0, similarFlow: 0, closestMatch: 0, importable: 0, alreadyImported: 0, cannotImport: 0 };
              }
          });
          lastPresenceCheckAt = Date.now();
          renderAllOverviewRows();

          for (var sIdx = 0; sIdx < activeSources.length; sIdx++) {
              var srcKey = activeSources[sIdx];
              var scCur = IMPORT_SOURCE_CATALOG[srcKey];
              var srcStubs = hubPresenceBySource[srcKey].stubs || [];
              importSourcesSummary[srcKey].state = 'analyzing';
              renderOverviewRowDom(srcKey);
              if (impHeadlineEl) {
                  impHeadlineEl.innerHTML = '<i class="fa-regular fa-spinner fa-spin mr-1 text-primary"></i>Analyzing <strong>' + escapeHtml(scCur.title) + '</strong> (' + (sIdx + 1) + ' of ' + activeSources.length + ' active sources)...';
              }

              var statusPayloads = await Promise.all(srcStubs.map(function(item) {
                  return fetchSourceItemStatusWithChildren(item);
              }));

              var validPayloads = [];
              srcStubs.forEach(function(item, idx) {
                  item.statusJson = statusPayloads[idx];
                  if (statusPayloads[idx]) {
                      validPayloads.push(statusPayloads[idx]);
                  } else {
                      item.importState = 'ready';
                      item.canImport = false;
                      item.canSelect = false;
                      item.selected = false;
                      item.analysisError = 'Could not read ' + scCur.singular + ' settings.';
                  }
              });

              var byId = {};
              if (validPayloads.length > 0) {
                  var anaResp = await fetch(urls.analyzeSourceFlows, {
                      method: 'POST',
                      headers: { 'Content-Type': 'application/json' },
                      body: JSON.stringify({ sourceType: srcKey, items: validPayloads })
                  });
                  var anaData = await anaResp.json();
                  if (anaData && Array.isArray(anaData.results)) {
                      anaData.results.forEach(function(res) {
                          var kId = (res && res.sourceAppId != null) ? res.sourceAppId : null;
                          if (kId != null) byId[String(kId)] = res;
                      });
                  }
              }

              srcStubs.forEach(function(item) {
                  var a = byId[String(item.id)];
                  item.importState = 'ready';
                  if (a) {
                      item.alreadyImported = Boolean(a.alreadyImported);
                      item.canImport = Boolean(a.canImport);
                      item.matchPercent = Number(a.matchPercent || 0);
                      item.matchedFlowName = String(a.matchedFlowName || '');
                      item.matchDiffs = Array.isArray(a.matchDiffs) ? a.matchDiffs : [];
                      item.warnings = Array.isArray(a.warnings) ? a.warnings : [];
                      item.analysisError = String(a.error || '');
                      item.canSelect = Boolean(a.canImport && !a.alreadyImported);
                      item.selected = item.canSelect;
                  }
                  allAnalyzedCandidates.push(item);
              });

              recomputeSourceSummaryFromCandidates(srcKey);
              syncFilterControlsState();
              renderCandidateDetailRows();
          }

          hasRunFullAnalysis = true;
          brAnalyzing = false;
          if (impOverviewSubhintEl) {
              impOverviewSubhintEl.innerHTML = 'Hover compatibility badges for details &middot; Click an active row to filter candidates';
          }
          syncFilterControlsState();
          renderAllOverviewRows();
          syncOverallSummaryHeadline();
      } catch (err) {
          brAnalyzing = false;
          if (impHeadlineEl) {
              impHeadlineEl.innerHTML = '<span class="text-red-500">Analysis failed: ' + escapeHtml(err && err.message ? err.message : String(err)) + '</span>';
          }
      }

      if (runAnalyzeBtn) {
          runAnalyzeBtn.disabled = false;
          runAnalyzeBtn.classList.remove('p-disabled');
      }
      if (runAnalyzeIcon) runAnalyzeIcon.className = 'p-button-icon p-button-icon-left fa-regular ' + (hasRunFullAnalysis ? 'fa-rotate-right' : 'fa-magnifying-glass');
      if (runAnalyzeLbl) runAnalyzeLbl.textContent = hasRunFullAnalysis ? 'Re-analyze' : 'Analyze';
      syncFilterControlsState();
      renderCandidateDetailRows();
  }
''' + "\n" + '''
  if (runAnalyzeBtn) {
      runAnalyzeBtn.onclick = function(e) {
          e.preventDefault();
          runConsolidatedImportAnalysis();
      };
  }

  // Sortable header bindings for Overview Table & Candidate Detail Table
  document.querySelectorAll('#importOverviewTable th.rc-sortable-th').forEach(function(th) {
      function toggleOvSort() {
          var col = th.getAttribute('data-ov-sort') || 'source';
          if (ovSortCol === col) {
              ovSortDir = (ovSortDir === 'asc') ? 'desc' : 'asc';
          } else {
              ovSortCol = col;
              ovSortDir = (col === 'hub' || col === 'analysis') ? 'desc' : 'asc';
          }
          sortOverviewRowsDom();
      }
      th.addEventListener('click', toggleOvSort);
      th.addEventListener('keydown', function(e) {
          if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); toggleOvSort(); }
      });
  });

  document.querySelectorAll('#importCandidateTable th.rc-sortable-th').forEach(function(th) {
      function toggleCandSort() {
          var col = th.getAttribute('data-cand-sort') || 'source';
          if (candSortCol === col) {
              candSortDir = (candSortDir === 'asc') ? 'desc' : 'asc';
          } else {
              candSortCol = col;
              candSortDir = 'asc';
          }
          renderCandidateDetailRows();
      }
      th.addEventListener('click', toggleCandSort);
      th.addEventListener('keydown', function(e) {
          if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); toggleCandSort(); }
      });
  });

  document.querySelectorAll('.rc-import-overview-row').forEach(function(rowEl) {
      rowEl.addEventListener('click', function(e) {
          if (e.target && e.target.closest && e.target.closest('a, .rc-import-badge-hover')) return;
          var srcKey = rowEl.getAttribute('data-import-source') || '';
          var sc = IMPORT_SOURCE_CATALOG[srcKey];
          var pres = hubPresenceBySource[srcKey];
          if (!hasRunFullAnalysis || !sc || !pres || pres.ruleCount === 0 || !sourceMultiSelect) return;

          var selList = sourceMultiSelect.getSelectedValues();
          if (!sourceMultiSelect.isAllSelected() && selList.length === 1 && selList[0] === sc.title) {
              sourceMultiSelect.resetAll(false);
          } else {
              var hasUnimported = allAnalyzedCandidates.some(function(r) { return r.sourceKey === srcKey && !r.alreadyImported; });
              if (!hasUnimported && !showAlreadyImported && visibilityDropdown) {
                  showAlreadyImported = true;
                  visibilityDropdown.setValue('all', true);
                  syncFilterControlsState();
              }
              sourceMultiSelect.selectOnly(sc.title, false);
          }
      });
  });

  if (brFilterInput) {
      brFilterInput.addEventListener('input', function() {
          if (brFilterClearBtn) brFilterClearBtn.style.display = getActiveImportFilterQuery() ? 'inline-flex' : 'none';
          renderCandidateDetailRows();
      });
  }
  if (brFilterClearBtn) {
      brFilterClearBtn.addEventListener('click', function(e) {
          e.preventDefault();
          e.stopPropagation();
          if (brFilterInput) {
              brFilterInput.value = '';
              brFilterClearBtn.style.display = 'none';
              renderCandidateDetailRows();
              brFilterInput.focus();
          }
      });
  }

  function setAutoSwitchVisual(val) {
      if (!brAutoSwCb || !brAutoSwWrap) return;
      var v = Boolean(val);
      brAutoSwCb.checked = v;
      brAutoSwCb.setAttribute('aria-checked', v ? 'true' : 'false');
      brAutoSwWrap.classList.toggle('p-highlight', v);
      brAutoSwWrap.setAttribute('data-p-highlight', v ? 'true' : 'false');
  }
  if (brAutoSwRow && brAutoSwCb) {
      brAutoSwRow.onclick = function(e) {
          if (brImporting) return;
          if (e.target === brAutoSwCb) return;
          e.preventDefault();
          setAutoSwitchVisual(!brAutoSwCb.checked);
      };
      brAutoSwCb.onchange = function(e) {
          e.stopPropagation();
          setAutoSwitchVisual(Boolean(brAutoSwCb.checked));
      };
  }

  if (brSelAllBtn) {
      brSelAllBtn.onclick = function(e) {
          e.preventDefault();
          if (brImporting || brAnalyzing) return;
          allAnalyzedCandidates.forEach(function(r) {
              if (r.canSelect && isCandidateVisible(r)) r.selected = true;
          });
          renderCandidateDetailRows();
      };
  }
  if (brSelNoneBtn) {
      brSelNoneBtn.onclick = function(e) {
          e.preventDefault();
          if (brImporting || brAnalyzing) return;
          var hasFilter = Boolean((sourceMultiSelect && !sourceMultiSelect.isAllSelected()) || getActiveImportFilterQuery());
          allAnalyzedCandidates.forEach(function(r) {
              if (!hasFilter || isCandidateVisible(r)) r.selected = false;
          });
          renderCandidateDetailRows();
      };
  }

  if (impAccEl) {
      impAccEl.addEventListener('toggle', function() {
          if (impAccEl.open) {
              checkImportSourcesPresence(false);
          } else {
              hideImportDiffPopup();
          }
      });
      if (impAccEl.open) {
          setTimeout(function() { checkImportSourcesPresence(false); }, 60);
      }
  }

  function appendBrStatusLine(cls, htmlText) {
      if (!brStatusWrap || !brStatusLog) return;
      brStatusWrap.style.display = 'block';
      var line = document.createElement('div');
      line.className = 'py-1 border-bottom-1 surface-border ' + (cls || 'text-900');
      line.innerHTML = htmlText;
      brStatusLog.appendChild(line);
      brStatusLog.scrollTop = brStatusLog.scrollHeight;
  }

  if (brRunBtn) {
      brRunBtn.onclick = async function(e) {
          e.preventDefault();
          if (brImporting || brAnalyzing) return;
          var targets = allAnalyzedCandidates.filter(function(r) { return r.selected && r.canSelect; });
          if (targets.length === 0) return;

          var autoSwitch = brAutoSwCb ? Boolean(brAutoSwCb.checked) : false;

          brImporting = true;
          brRunBtn.disabled = true;
          brRunBtn.classList.add('p-disabled');
          if (runAnalyzeBtn) {
              runAnalyzeBtn.disabled = true;
              runAnalyzeBtn.classList.add('p-disabled');
          }
          if (brAutoSwCb) brAutoSwCb.disabled = true;
          if (brAutoSwWrap) brAutoSwWrap.classList.add('p-disabled');
          if (brStatusLog) brStatusLog.innerHTML = '';
          if (brStatusWrap) brStatusWrap.style.display = 'block';
          syncFilterControlsState();
          renderCandidateDetailRows();

          var importedCnt = 0;
          var skippedCnt = 0;
          var failedCnt = 0;

          for (var i = 0; i < targets.length; i++) {
              var item = targets[i];
              var srcTag = '[' + escapeHtml(item.sourceTitle) + '] ';
              item.importState = 'running';
              if (brRunBtnLbl) brRunBtnLbl.textContent = 'Importing ' + (i + 1) + ' of ' + targets.length + '...';
              renderCandidateDetailRows();

              try {
                  var statusData = item.statusJson;
                  if (!statusData) {
                      statusData = await fetchSourceItemStatusWithChildren(item);
                      if (!statusData) throw new Error('Could not read ' + (item.sourceSingular || 'rule'));
                  }

                  var impResp = await fetch(urls.impSourceFlow, {
                      method: 'POST',
                      headers: { 'Content-Type': 'application/json' },
                      body: JSON.stringify({
                          sourceType: item.sourceKey,
                          statusData: statusData,
                          skipExisting: true,
                          enableImportedFlow: autoSwitch
                      })
                  });
                  var res = await impResp.json();

                  if (res && res.skipped) {
                      skippedCnt++;
                      item.alreadyImported = true;
                      item.canSelect = false;
                      item.selected = false;
                      item.importState = 'ready';
                      item.matchedFlowName = String(res.matchedFlowName || '');
                      appendBrStatusLine('text-700', '<strong>Already imported:</strong> ' + srcTag + escapeHtml(item.name) + ' &mdash; matches existing Flow <strong>' + escapeHtml(res.matchedFlowName || '') + '</strong>.');
                  } else if (res && res.success) {
                      importedCnt++;
                      if (res.summary && typeof applySummaryPayload === 'function') {
                          applySummaryPayload(res.summary);
                      } else if (res.summary && res.summary.flows) {
                          flowsData = res.summary.flows;
                          flowsLoaded = true;
                          renderFlowsList();
                      }
                      if (res.flowId && window.autoCommitHubitatAppInstall) {
                          try { await window.autoCommitHubitatAppInstall(res.flowId, false); } catch (eCommit) {}
                      }
                      var disableMsg = '';
                      if (autoSwitch) {
                          try {
                              var disResp = await fetch('/installedapp/disable', {
                                  method: 'POST',
                                  headers: { 'Content-Type': 'application/json' },
                                  cache: 'no-store',
                                  body: JSON.stringify({ id: item.id, disable: true })
                              });
                              if (Array.isArray(item.childRuleIds) && item.childRuleIds.length > 0) {
                                  await Promise.all(item.childRuleIds.map(function(cid) {
                                      return fetch('/installedapp/disable', {
                                          method: 'POST',
                                          headers: { 'Content-Type': 'application/json' },
                                          cache: 'no-store',
                                          body: JSON.stringify({ id: cid, disable: true })
                                      }).catch(function() { return null; });
                                  }));
                              }
                              if (disResp.ok) {
                                  item.disabled = true;
                                  item.basicStatus = 'Disabled';
                                  disableMsg = ' &middot; Disabled ' + escapeHtml(item.sourceSingular || 'source rule');
                              } else {
                                  disableMsg = ' &middot; (Could not auto-disable ' + escapeHtml(item.sourceSingular || 'source rule') + ')';
                              }
                          } catch (disErr) {
                              disableMsg = ' &middot; (Could not auto-disable ' + escapeHtml(item.sourceSingular || 'source rule') + ')';
                          }
                      }
                      if (Array.isArray(res.warnings) && res.warnings.length > 0) {
                          item.warnings = res.warnings;
                      }
                      var warnSuffix = (Array.isArray(res.warnings) && res.warnings.length > 0)
                          ? ('<div class="text-xs text-600 mt-1 pl-2" style="border-left:2px solid #f59e0b;">' + res.warnings.map(function(w) { return '&bull; ' + escapeHtml(formatCleanWarningText(w, item.name)); }).join('<br>') + '</div>')
                          : ' <span class="text-green-600 text-xs font-medium">(100% 1:1 imported)</span>';
                      item.alreadyImported = true;
                      item.canSelect = false;
                      item.selected = false;
                      item.importState = 'imported';
                      item.importNote = res.paused ? 'Imported (Paused)' : 'Imported (Active)';
                      appendBrStatusLine('text-900', '<strong>Imported:</strong> ' + srcTag + escapeHtml(item.name) + ' &rarr; Created Flow (' + (res.paused ? 'Paused / disabled by default' : 'Active') + ')' + disableMsg + '.' + warnSuffix);
                  } else {
                      failedCnt++;
                      item.importState = 'error';
                      var errTxt = (res && res.error) ? res.error : 'Unknown import error';
                      item.analysisError = errTxt;
                      appendBrStatusLine('text-red-500', '<strong>Failed:</strong> ' + srcTag + escapeHtml(item.name) + ' &mdash; ' + escapeHtml(errTxt));
                  }
              } catch (err) {
                  failedCnt++;
                  item.importState = 'error';
                  var msgErr = err && err.message ? err.message : String(err);
                  item.analysisError = msgErr;
                  appendBrStatusLine('text-red-500', '<strong>Failed:</strong> ' + srcTag + escapeHtml(item.name) + ' &mdash; ' + escapeHtml(msgErr));
              }
              recomputeSourceSummaryFromCandidates(item.sourceKey);
              syncOverallSummaryHeadline();
              renderCandidateDetailRows();
          }

          appendBrStatusLine('font-semibold text-900', 'Finished (' + targets.length + ' processed): ' + importedCnt + ' imported, ' + skippedCnt + ' already imported, ' + failedCnt + ' failed.');

          brImporting = false;
          if (runAnalyzeBtn) {
              runAnalyzeBtn.disabled = false;
              runAnalyzeBtn.classList.remove('p-disabled');
          }
          if (brAutoSwCb) brAutoSwCb.disabled = false;
          if (brAutoSwWrap) brAutoSwWrap.classList.remove('p-disabled');
          syncFilterControlsState();
          renderCandidateDetailRows();
          if (importedCnt > 0 && typeof refreshFlowsListFromServer === 'function') {
              await refreshFlowsListFromServer();
          }
      };
  }
  '''
}
