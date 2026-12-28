library(
    name: "HubFlowBuilderCanvas",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Standalone auto-layout Visual Flow Canvas SPA for Hub Flow Builder."
)

// ============================================================================
// FULLSCREEN AUTO-LAYOUT VISUAL FLOW CANVAS (OAUTH SPA)
// ============================================================================

def handleRenderCanvas() {
    if (!isConstantTimeTokenValid(params.access_token as String)) {
        warnLog("Rejected unauthorized request to /canvas")
        return render(status: 401, contentType: "text/html; charset=utf-8", data: "<h3>401 Unauthorized — Invalid or missing OAuth access_token.</h3>")
    }
    String tokenRaw = (params.access_token ?: "").toString()
    String initFlowId = (params.flowId && params.flowId.toString().isLong()) ? params.flowId.toString() : ""
    Boolean isEmbed = (params.embed?.toString()?.toLowerCase() in ["1", "true"])
    Boolean isEmbedReadOnly = isEmbed
    String forcedDir = (params.dir?.toString()?.toUpperCase() in ["TB", "LR"]) ? params.dir.toString().toUpperCase() : ""
    String forcedTheme = (params.theme?.toString()?.toLowerCase() in ["light", "dark"]) ? params.theme.toString().toLowerCase() : ""
    String apiBase = "/apps/api/${app.id}"
    Map hfbConfigMap = [
        parentAppId        : (app.id ?: "").toString(),
        apiBase            : apiBase,
        accessToken        : tokenRaw,
        initialFlowId      : initFlowId,
        embed              : isEmbed,
        forcedDir          : forcedDir,
        forcedTheme        : forcedTheme,
        hubTimeFormat      : getHubTimeFormat(),
        hubTimeZone        : getHubTimeZoneId(),
        showLiveValues      : isShowCanvasLiveValues(),
        verboseStatusLabels : isVerboseStatusLabels(),
        singleLaneCanvasMode: isSingleLaneCanvasMode(),
        flowHistoryEnabled  : isFlowHistoryEnabled()
    ]
    if (!isEmbedReadOnly) {
        hfbConfigMap.editorKey = ensureEditorKey()
    }
    String hfbConfigJson = safeInlineJson(hfbConfigMap)

    String initThemeName = (forcedTheme == "dark") ? "dark" : "light"
    String initThemeDir = (initThemeName == "dark") ? "mdc-dark-indigo" : "mdc-light-indigo"
    String parentMainHref = "/installedapp/configure/${app.id}/mainPage"
    String canvasCssUrl = getStaticAssetApiUrl("canvas_css")
    String canvasJsUrl = getStaticAssetApiUrl("canvas_js")
    String canvasCssTag = canvasCssUrl ? """<link rel="stylesheet" href="${canvasCssUrl}">""" : """<style>${getCanvasCss()}</style>"""
    String canvasJsTag = canvasJsUrl ? """<script src="${canvasJsUrl}"></script>""" : """<script>${getCanvasJs()}</script>"""

    String html = stripLibraryMarkers("""<!DOCTYPE html>
<html lang="en" data-theme="${initThemeName}" data-hubitat-theme="${initThemeName}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="same-origin">
<link rel="apple-touch-icon" sizes="180x180" href="/ui2/images/apple-touch-icon.png">
<link rel="icon" type="image/png" sizes="32x32" href="/ui2/images/favicon-32x32.png">
<link rel="icon" type="image/png" sizes="16x16" href="/ui2/images/favicon-16x16.png">
<link rel="icon" sizes="192x192" href="/ui2/images/favicon.ico">
<link rel="shortcut icon" href="/ui2/images/favicon.ico">
<title>Hub Flow Builder — Visual Flow Canvas</title>
<link id="hePrimeThemeLink" rel="stylesheet" href="/ui2/themes/${initThemeDir}/theme.css">
<link rel="stylesheet" href="/ui2/css/primevue.min.css">
<link rel="stylesheet" href="/ui2/css/primevue-overrides.min.css">
<link rel="stylesheet" href="/ui2/css/primeicons.min.css">
<link rel="stylesheet" href="/ui2/css/primeflex.min.css">
<link rel="stylesheet" href="/ui2/css/fontawesome.min.css">
<link rel="stylesheet" href="/ui2/css/fontawesome-regular.min.css">
<link rel="stylesheet" href="/ui2/css/vue-hub2.min.css">
${canvasCssTag}
</head>
<body>
<div id="hfbApp" class="hfb-shell${isEmbed ? ' is-embed' : ''}">
<script>(function(){try{if(!${isEmbed}&&localStorage.getItem('hfb_sidebar_collapsed')==='1'){var el=document.getElementById('hfbApp');if(el)el.classList.add('is-sidebar-collapsed');}}catch(e){}})();</script>
  <aside id="hfbSidebar" class="hfb-sidebar">
    <div class="hfb-brand">
      <div class="hfb-brand-title"><i class="fa-regular fa-diagram-project"></i> <span>Hub Flow Builder</span></div>
      <button id="collapseSidebarBtn" type="button" class="hfb-icon-btn" title="Hide Left Pane" aria-label="Hide Left Pane" aria-expanded="true"><i class="fa-regular fa-chevron-left"></i></button>
    </div>
    <div class="hfb-side-actions">
      <div class="hfb-search-wrap">
        <i class="fa-regular fa-magnifying-glass hfb-search-icon" aria-hidden="true"></i>
        <input id="flowSearchInput" type="text" class="hfb-input hfb-search-in" placeholder="Filter flows..." aria-label="Filter flows">
        <button id="flowSearchClearBtn" type="button" class="hfb-search-clear" title="Clear filter" aria-label="Clear filter"><i class="fa-regular fa-xmark"></i></button>
      </div>
      <div style="display:grid;grid-template-columns:1fr auto;gap:6px;">
        <button id="newFlowBtn" class="hfb-btn hfb-btn-primary w-full"><i class="fa-regular fa-plus"></i> New Flow</button>
        <button id="dupFlowSideBtn" type="button" class="hfb-btn hfb-btn-ghost" title="Duplicate Existing Flow &amp; Rename"><i class="fa-regular fa-copy"></i> Duplicate</button>
      </div>
    </div>
    <div class="hfb-side-body">
      <div id="flowListEl" class="hfb-flow-list"></div>
      <section id="flowAttributesPanel" class="hfb-attr-panel is-open" aria-label="Flow Attributes">
        <button id="attrPanelToggleBtn" type="button" class="hfb-attr-hdr" aria-expanded="true">
          <span class="hfb-attr-hdr-left"><i class="fa-regular fa-circle-info"></i> <span>Attributes</span></span>
          <i class="fa-regular fa-chevron-up hfb-attr-chevron"></i>
        </button>
        <div id="attrPanelBody" class="hfb-attr-body"></div>
        <div class="hfb-attr-ftr">
          <div class="hfb-attr-ftr-grid">
            <button id="historyDrawerBtn" type="button" class="hfb-btn hfb-btn-ghost w-full" title="View Flow Version History &amp; Revert"><i class="fa-regular fa-rotate-left"></i> <span>History</span></button>
            <button id="traceDrawerBtn" type="button" class="hfb-btn hfb-btn-ghost w-full" title="View Recent Execution Trace"><i class="fa-regular fa-list-timeline"></i> <span>Trace</span></button>
          </div>
        </div>
      </section>
    </div>
  </aside>

  <main class="hfb-main">
    <header class="hfb-toolbar">
      <div class="hfb-toolbar-left">
        <button id="toolbarPauseBtn" type="button" class="hfb-flow-status-btn hfb-toolbar-status-btn is-active" style="display:none;" title="Active - click to Pause" aria-label="Active - click to Pause"><i id="toolbarPauseBtnIcon" class="fa-regular fa-play"></i></button>
        <div class="hfb-title-sizer">
          <span id="flowNameMirror" class="hfb-title-mirror" aria-hidden="true">Select or create a flow...&nbsp;</span>
          <input id="flowNameInput" type="text" class="hfb-title-input" placeholder="Select or create a flow..." disabled>
        </div>
        <button id="toolbarVersionBadge" type="button" class="hfb-ver-badge" style="display:none;" title="Flow Version History — click to compare or revert"><i class="fa-regular fa-rotate-left" style="font-size:0.75rem;"></i> <span id="toolbarVersionText">v1</span></button>
        <button id="dirtyIndicator" type="button" class="hfb-dirty-pill" style="display:none;" title="Click to review unsaved changes"></button>
      </div>
      <div class="hfb-toolbar-right">
        <a id="backToBuilderBtn" href="${parentMainHref}" class="hfb-blue-back-btn" title="Back to Hub Flow Builder" aria-label="Back to Hub Flow Builder"><i class="fa-regular fa-arrow-left"></i></a>
        <div id="actionsWrap" class="hfb-menu-wrap">
          <button id="actionsBtn" type="button" class="hfb-btn hfb-btn-ghost" aria-haspopup="menu" aria-expanded="false">
            <i class="fa-regular fa-bolt"></i> <span>Actions</span> <i class="fa-regular fa-chevron-down hfb-menu-caret"></i>
          </button>
          <div id="actionsMenu" class="hfb-menu-dropdown" role="menu" style="display:none;">
            <div class="hfb-menu-hdr">Flow</div>
            <button id="runNowBtn" type="button" class="hfb-menu-item" role="menuitem" title="Run Flow Actions Now">
              <i class="fa-regular fa-play"></i> <span>Run</span>
            </button>
            <button id="simulateBtn" type="button" class="hfb-menu-item" role="menuitem" title="Interactive Step-Through Simulator Without Changing Devices">
              <i class="fa-regular fa-flask"></i> <span>Simulate</span>
            </button>
            <button id="resetFlowStateBtn" type="button" class="hfb-menu-item" role="menuitem" title="Clear Pending Waits, Active Repeats &amp; Timers on This Flow">
              <i class="fa-regular fa-rotate-left"></i> <span>Reset State</span>
            </button>
            <button id="dupFlowMenuBtn" type="button" class="hfb-menu-item" role="menuitem" title="Duplicate Existing Flow &amp; Rename">
              <i class="fa-regular fa-copy"></i> <span>Duplicate...</span>
            </button>
            <div class="hfb-menu-sep"></div>
            <div class="hfb-menu-hdr">JSON</div>
            <label class="hfb-menu-item" role="menuitem" style="margin:0;">
              <i class="fa-regular fa-upload"></i> <span>Import Flows (JSON)</span>
              <input id="importBundleInput" type="file" accept=".json" style="display:none;">
            </label>
            <button id="exportBundleBtn" type="button" class="hfb-menu-item" role="menuitem">
              <i class="fa-regular fa-download"></i> <span>Export All Flows (JSON)</span>
            </button>
            <button id="jsonEditorBtn" type="button" class="hfb-menu-item" role="menuitem">
              <i class="fa-regular fa-code"></i> <span>Flow JSON Editor</span>
            </button>
          </div>
        </div>
        <button id="deleteFlowBtn" class="hfb-btn hfb-btn-danger" title="Delete Flow"><i class="fa-regular fa-trash-can"></i> <span>Delete</span></button>
        <button id="saveFlowBtn" class="hfb-btn hfb-btn-primary"><i class="fa-regular fa-floppy-disk"></i> Save</button>
      </div>
    </header>

    <div id="bannerBar" class="hfb-banner" style="display:none;"></div>

    <div class="hfb-workspace">
      <div id="canvasViewport" class="hfb-viewport">
        <div id="canvasStage" class="hfb-stage">
          <svg id="edgesSvg" class="hfb-edges-svg"></svg>
          <div id="nodesLayer" class="hfb-nodes-layer"></div>
        </div>
        <div class="hfb-zoom-bar">
          <button id="zoomOutBtn" type="button" class="hfb-icon-btn" title="Zoom Out (-5%)" aria-label="Zoom Out (-5%)"><i class="fa-regular fa-minus"></i></button>
          <div id="zoomComboWrap" class="hfb-zoom-combo">
            <input id="zoomPctInput" type="text" inputmode="numeric" class="hfb-zoom-input" value="100%" aria-label="Zoom percentage (50-200%)" title="Enter zoom (50-200%)">
            <button id="zoomPresetBtn" type="button" class="hfb-zoom-caret" title="Zoom Presets" aria-label="Zoom Presets" aria-expanded="false"><i class="fa-regular fa-chevron-up"></i></button>
            <div id="zoomPresetMenu" class="hfb-zoom-menu" role="menu">
              <button type="button" class="hfb-zoom-opt" data-zpct="50">50%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="75">75%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="100">100%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="125">125%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="150">150%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="175">175%</button>
              <button type="button" class="hfb-zoom-opt" data-zpct="200">200%</button>
            </div>
          </div>
          <button id="zoomInBtn" type="button" class="hfb-icon-btn" title="Zoom In (+5%)" aria-label="Zoom In (+5%)"><i class="fa-regular fa-plus"></i></button>
          <button id="zoomFitBtn" type="button" class="hfb-icon-btn" title="Reset View">Fit</button>
          <span class="hfb-zoom-sep" aria-hidden="true"></span>
          <button id="autoAlignBtn" type="button" class="hfb-icon-btn hfb-zoom-dir-btn" title="Auto-align blocks into crossing-free columns"><i class="fa-regular fa-wand-sparkles"></i> <span id="autoAlignLabel">Auto-Align</span></button>
          <button id="layoutDirBtn" type="button" class="hfb-icon-btn hfb-zoom-dir-btn" title="Switch Top-Down / Left-Right Layout"><i class="fa-regular fa-arrows-up-down-left-right"></i> <span id="layoutDirLabel">Top-Down</span></button>
        </div>
      </div>

      <aside id="inspectorDrawer" class="hfb-inspector" style="display:none;">
        <div class="hfb-inspector-hdr">
          <div id="inspectorTitle" class="font-bold hfb-title-with-icon"><i class="fa-regular fa-sliders"></i> <span>Configure Step</span></div>
          <button id="closeInspectorBtn" class="hfb-icon-btn" aria-label="Close"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>
        </div>
        <div class="hfb-inspector-main">
          <div id="inspectorBody" class="hfb-inspector-body"></div>
          <section id="inspectorStepActions" class="hfb-step-actions" aria-label="Step actions">
            <button id="stepActionsToggleBtn" type="button" class="hfb-attr-hdr" aria-expanded="false">
              <span class="hfb-attr-hdr-left"><i class="fa-regular fa-bolt"></i> <span>Step actions</span></span>
              <i class="fa-regular fa-chevron-up hfb-attr-chevron"></i>
            </button>
            <div id="stepActionsBody" class="hfb-step-actions-body">
              <span id="insToggleDisableBtnWrap" class="hfb-disabled-tip-wrap w-full"><button id="insToggleDisableBtn" type="button" class="hfb-btn w-full"><i id="insToggleDisableIco" class="fa-regular fa-ban"></i> <span id="insToggleDisableLbl">Disable</span></button></span>
              <button id="insExecuteStepBtn" type="button" class="hfb-btn hfb-btn-primary w-full"><i class="fa-regular fa-play"></i> <span id="insExecuteStepLbl">Execute</span></button>
              <span id="insDeleteNodeBtnWrap" class="hfb-disabled-tip-wrap w-full"><button id="insDeleteNodeBtn" type="button" class="hfb-btn hfb-btn-danger w-full"><i class="fa-regular fa-trash-can"></i> <span>Delete</span></button></span>
            </div>
          </section>
        </div>
      </aside>

      <aside id="simulatorDrawer" class="hfb-inspector hfb-simulator" style="display:none;" aria-label="Interactive Flow Simulator">
        <div class="hfb-inspector-hdr">
          <div class="font-bold hfb-title-with-icon"><i class="fa-regular fa-flask"></i> <span>Interactive Simulator</span></div>
          <div style="display:inline-flex;align-items:center;gap:6px;">
            <button id="simResetAllBtn" type="button" class="hfb-btn hfb-btn-sm" title="Reset virtual overrides &amp; trace back to live hub values"><i class="fa-regular fa-rotate-left"></i> <span>Reset</span></button>
            <button id="closeSimulatorBtn" type="button" class="hfb-icon-btn" title="Close Simulator" aria-label="Close Simulator"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>
          </div>
        </div>
        <div id="simulatorBody" class="hfb-sim-main"></div>
      </aside>
    </div>
  </main>
</div>

<div id="modalBackdrop" class="hfb-modal-backdrop" style="display:none;">
  <div class="hfb-modal">
    <div class="hfb-modal-hdr">
      <div id="modalTitle" class="font-bold">Modal</div>
      <button id="modalCloseBtn" class="hfb-icon-btn" aria-label="Close"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>
    </div>
    <div id="modalBody" class="hfb-modal-body"></div>
    <div id="modalFooter" class="hfb-modal-ftr"></div>
  </div>
</div>

<div id="confirmBackdrop" class="hfb-modal-backdrop" style="display:none;z-index:1100;">
  <div class="hfb-modal" style="width:min(460px,92vw);">
    <div class="hfb-modal-hdr">
      <div id="confirmModalTitle" class="font-bold">Confirmation</div>
      <button id="confirmModalCloseBtn" type="button" class="hfb-icon-btn" aria-label="Close"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>
    </div>
    <div id="confirmModalBody" class="hfb-modal-body" style="display:flex;align-items:flex-start;gap:12px;line-height:1.5;"></div>
    <div id="confirmModalFooter" class="hfb-modal-ftr" style="justify-content:flex-end;"></div>
  </div>
</div>

<script>
window.HFB_CONFIG = ${hfbConfigJson};
</script>
${canvasJsTag}
</body>
</html>""")

    return render(contentType: "text/html; charset=utf-8", data: html)
}

String getCanvasCss() {
    return getCachedStaticString("canvasCss_v26") {
        '''
:root, [data-theme="light"], [data-hubitat-theme="light"] {
  --bg-primary: var(--surface-card, #ffffff);
  --surface-overlay-fb: var(--surface-overlay, var(--surface-card, #ffffff));
  --text-primary: var(--text-color, #212529);
  --text-secondary: var(--text-color-secondary, #6c757d);
  --border-color: var(--surface-border, #dee2e6);
  --th-sticky-bg: #f8f9fa;
  --th-sticky-hover-bg: #eef0f4;
  --th-sticky-sorted-bg: color-mix(in srgb, var(--primary-color, #3f51b5) 12%, #ffffff);
  --hfb-bg: var(--surface-ground, #f8f9fa);
  --hfb-surface: var(--surface-card, #ffffff);
  --hfb-overlay: var(--surface-overlay, var(--surface-card, #ffffff));
  --hfb-surface-2: var(--surface-hover, rgba(0, 0, 0, 0.03));
  --hfb-hover: var(--surface-hover, rgba(0, 0, 0, 0.03));
  --hfb-border: var(--surface-border, #dee2e6);
  --hfb-text: var(--text-color, #212529);
  --hfb-muted: var(--text-color-secondary, #6c757d);
  --hfb-accent: var(--primary-color, #3f51b5);
  --hfb-accent-soft: var(--highlight-bg, color-mix(in srgb, var(--primary-color, #3f51b5) 12%, transparent));
  --hfb-ok: var(--green-700, #15803d);
  --hfb-ok-soft: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent);
  --hfb-warn: var(--yellow-700, #b45309);
  --hfb-warn-soft: color-mix(in srgb, var(--yellow-500, #eab308) 16%, transparent);
  --hfb-err: var(--red-600, #dc2626);
  --hfb-err-soft: color-mix(in srgb, var(--red-500, #ef4444) 14%, transparent);
  --hfb-grid: rgba(100, 116, 139, 0.15);
  --hfb-edge: #8695a6;
  --hfb-card-shadow: 0 1px 4px rgba(0, 0, 0, 0.06), 0 4px 12px rgba(0, 0, 0, 0.04);
  --kind-req-bg: color-mix(in srgb, var(--purple-500, #a855f7) 14%, transparent); --kind-req-fg: var(--purple-700, #7e22ce);
  --kind-trig-bg: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); --kind-trig-fg: var(--green-700, #15803d);
  --kind-dec-bg: color-mix(in srgb, var(--yellow-500, #eab308) 16%, transparent); --kind-dec-fg: var(--yellow-700, #b45309);
  --kind-wait-bg: color-mix(in srgb, var(--blue-500, #3b82f6) 14%, transparent); --kind-wait-fg: var(--blue-700, #1d4ed8);
  --kind-act-bg: color-mix(in srgb, var(--primary-color, #3f51b5) 14%, transparent); --kind-act-fg: var(--primary-color, #3f51b5);
}
[data-theme="dark"], [data-hubitat-theme="dark"] {
  --bg-primary: var(--surface-card, #1e1e24);
  --surface-overlay-fb: var(--surface-overlay, var(--surface-card, #1e1e24));
  --text-primary: var(--text-color, #dedede);
  --text-secondary: var(--text-color-secondary, #9ca3af);
  --border-color: var(--surface-border, #383842);
  --th-sticky-bg: #26262e;
  --th-sticky-hover-bg: #2f2f3a;
  --th-sticky-sorted-bg: color-mix(in srgb, var(--primary-color, #818cf8) 20%, #1e1e24);
  --hfb-bg: var(--surface-ground, #121216);
  --hfb-surface: var(--surface-card, #1e1e24);
  --hfb-overlay: var(--surface-overlay, var(--surface-card, #1e1e24));
  --hfb-surface-2: var(--surface-hover, rgba(255, 255, 255, 0.04));
  --hfb-hover: var(--surface-hover, rgba(255, 255, 255, 0.04));
  --hfb-border: var(--surface-border, #383842);
  --hfb-text: var(--text-color, #dedede);
  --hfb-muted: var(--text-color-secondary, #9ca3af);
  --hfb-accent: var(--primary-color, #3f51b5);
  --hfb-accent-soft: var(--highlight-bg, color-mix(in srgb, var(--primary-color, #3f51b5) 22%, transparent));
  --hfb-ok: var(--green-400, #4ade80);
  --hfb-ok-soft: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent);
  --hfb-warn: var(--yellow-400, #fbbf24);
  --hfb-warn-soft: color-mix(in srgb, var(--yellow-400, #fbbf24) 20%, transparent);
  --hfb-err: var(--red-400, #f87171);
  --hfb-err-soft: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent);
  --hfb-grid: rgba(156, 163, 175, 0.12);
  --hfb-edge: #7c8594;
  --hfb-card-shadow: 0 4px 16px rgba(0, 0, 0, 0.28);
  --kind-req-bg: color-mix(in srgb, var(--purple-400, #c084fc) 20%, transparent); --kind-req-fg: var(--purple-300, #d8b4fe);
  --kind-trig-bg: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); --kind-trig-fg: var(--green-400, #4ade80);
  --kind-dec-bg: color-mix(in srgb, var(--yellow-400, #fbbf24) 20%, transparent); --kind-dec-fg: var(--yellow-400, #fbbf24);
  --kind-wait-bg: color-mix(in srgb, var(--blue-400, #60a5fa) 20%, transparent); --kind-wait-fg: var(--blue-300, #93c5fd);
  --kind-act-bg: color-mix(in srgb, var(--indigo-400, #818cf8) 20%, transparent); --kind-act-fg: var(--indigo-300, #a5b4fc);
}
* { box-sizing: border-box; }
html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; background: var(--hfb-bg); color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 14px; }
.hfb-shell { display: flex; width: 100vw; height: 100vh; }
.hfb-shell.is-embed .hfb-sidebar, .hfb-shell.is-embed .hfb-toolbar, .hfb-shell.is-embed .hfb-inspector, .hfb-shell.is-embed #autoAlignBtn { display: none !important; }
.hfb-shell.is-sidebar-collapsed .hfb-sidebar { display: none !important; }
.hfb-icon-btn.hfb-expand-sidebar-btn { display: none; flex-shrink: 0; }
.hfb-shell.is-sidebar-collapsed .hfb-icon-btn.hfb-expand-sidebar-btn { display: inline-flex !important; }
.hfb-shell.is-embed .hfb-node { cursor: default; }
.hfb-shell.is-embed .hfb-node:hover { border-color: var(--hfb-border); }
.hfb-shell.is-embed .hfb-zoom-bar { left: 12px; bottom: 12px; opacity: 0.96; }
.hfb-sidebar { width: 440px; min-width: 340px; max-width: 38vw; flex-shrink: 0; margin: 0; padding: 0; border-top: 0; background: var(--hfb-surface); border-right: 1px solid var(--hfb-border); display: flex; flex-direction: column; position: relative; overflow: hidden; }
.hfb-brand { height: 58px; min-height: 58px; max-height: 58px; margin: 0; padding: 0 16px; border-top: 0; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; flex-shrink: 0; box-sizing: border-box; }
.hfb-brand-title { font-weight: 700; font-size: 1.25rem; line-height: 1.25; margin: 0; display: flex; align-items: center; gap: 8px; color: var(--hfb-text); }
.hfb-brand-title > i { color: var(--hfb-accent); }
.hfb-side-actions { padding: 12px; display: flex; flex-direction: column; gap: 8px; border-bottom: 1px solid var(--hfb-border); flex-shrink: 0; z-index: 5; background: var(--hfb-surface); }
.hfb-search-wrap { position: relative; display: flex; align-items: center; width: 100%; }
.hfb-search-icon { position: absolute; left: 0.875rem; color: var(--hfb-muted); font-size: 0.875rem; pointer-events: none; z-index: 2; }
#flowSearchInput, .hfb-search-in { height: 2.4rem !important; min-height: 2.4rem !important; font-size: 1rem !important; border-radius: 1.5rem !important; padding: 0.375rem 2rem 0.375rem 2.25rem !important; }
.hfb-search-clear { position: absolute; right: 0.5rem; background: transparent; border: none; color: var(--hfb-muted); cursor: pointer; padding: 0.25rem; display: none; align-items: center; justify-content: center; font-size: 0.875rem; line-height: 1; }
.hfb-search-clear:hover { color: var(--hfb-text); }
.hfb-side-body { flex: 1; min-height: 0; position: relative; display: flex; flex-direction: column; overflow: hidden; }
.hfb-flow-list { flex: 1; overflow-y: auto; padding: 10px 10px 56px 10px; display: flex; flex-direction: column; gap: 6px; position: relative; z-index: 1; }
.hfb-flow-item { padding: 8px 12px; border-radius: var(--border-radius, 0.5rem); border: 1px solid var(--hfb-border); background: var(--hfb-surface); cursor: pointer; transition: border-color 0.14s ease, background-color 0.14s ease; }
.hfb-flow-item:hover { border-color: var(--hfb-accent); background: var(--hfb-hover); }
.hfb-flow-item.active { border-color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-flow-item-hdr { display: flex; align-items: center; gap: 8px; margin: 0; min-width: 0; flex-wrap: nowrap; }
.hfb-flow-item-title { font-weight: 600; font-size: 1rem; line-height: 1.3; margin: 0; color: var(--hfb-text); white-space: normal; word-break: break-word; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; flex: 1 1 auto; min-width: 0; }
.hfb-flow-item.is-verbose .hfb-flow-item-hdr { flex-wrap: wrap; row-gap: 6px; }
.hfb-flow-item.is-verbose .hfb-flow-item-title { display: block; -webkit-line-clamp: unset; flex: 1 1 calc(100% - 40px); white-space: normal; word-break: break-word; overflow: visible; text-overflow: clip; line-height: 1.3; }
''' + "\n" + '''
.hfb-flow-status-btn { width: 26px; min-width: 26px; max-width: 26px; height: 26px; padding: 0; margin: 0; border: 1.5px solid transparent; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; cursor: pointer; font-size: 0.75rem; line-height: 1; outline: none; user-select: none; transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease; }
.hfb-toolbar-status-btn { width: 28px; min-width: 28px; max-width: 28px; height: 28px; font-size: 0.75rem; }
.hfb-flow-status-btn.is-active { background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); color: var(--green-700, #15803d) !important; border-color: color-mix(in srgb, var(--green-600, #16a34a) 32%, transparent); }
.hfb-flow-status-btn.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-500, #22c55e) 25%, transparent); border-color: color-mix(in srgb, var(--green-600, #16a34a) 58%, transparent); transform: scale(1.04); }
[data-theme="dark"] .hfb-flow-status-btn.is-active, [data-hubitat-theme="dark"] .hfb-flow-status-btn.is-active { background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); color: var(--green-400, #4ade80) !important; border-color: color-mix(in srgb, var(--green-400, #4ade80) 36%, transparent); }
[data-theme="dark"] .hfb-flow-status-btn.is-active:hover:not(:disabled), [data-hubitat-theme="dark"] .hfb-flow-status-btn.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-400, #4ade80) 30%, transparent); border-color: color-mix(in srgb, var(--green-400, #4ade80) 65%, transparent); transform: scale(1.04); }
.hfb-flow-status-btn.is-active > i { margin-left: 1px; }
.hfb-flow-status-btn.is-paused { background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent); color: var(--red-700, #b91c1c) !important; border-color: color-mix(in srgb, var(--red-600, #dc2626) 32%, transparent); }
.hfb-flow-status-btn.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-500, #ef4444) 25%, transparent); border-color: color-mix(in srgb, var(--red-600, #dc2626) 58%, transparent); transform: scale(1.04); }
[data-theme="dark"] .hfb-flow-status-btn.is-paused, [data-hubitat-theme="dark"] .hfb-flow-status-btn.is-paused { background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent); color: var(--red-400, #f87171) !important; border-color: color-mix(in srgb, var(--red-400, #f87171) 36%, transparent); }
[data-theme="dark"] .hfb-flow-status-btn.is-paused:hover:not(:disabled), [data-hubitat-theme="dark"] .hfb-flow-status-btn.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-400, #f87171) 30%, transparent); border-color: color-mix(in srgb, var(--red-400, #f87171) 65%, transparent); transform: scale(1.04); }
.hfb-flow-status-btn:disabled { opacity: 0.6; cursor: wait; }
.hfb-attr-panel { position: absolute; left: 0; right: 0; bottom: 0; z-index: 20; max-height: 74%; background: var(--hfb-surface); border-top: 1px solid var(--hfb-border); box-shadow: 0 -6px 20px rgba(0, 0, 0, 0.12); display: flex; flex-direction: column; }
[data-theme="dark"] .hfb-attr-panel, [data-hubitat-theme="dark"] .hfb-attr-panel { box-shadow: 0 -8px 24px rgba(0, 0, 0, 0.42); }
.hfb-attr-hdr { width: 100%; padding: 0.625rem 1rem; border: 0; border-bottom: 1px solid transparent; background: var(--hfb-surface); color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; font-weight: 700; display: flex; align-items: center; justify-content: space-between; gap: 8px; cursor: pointer; flex-shrink: 0; transition: background-color 0.14s ease; }
.hfb-attr-hdr:hover { background: var(--hfb-hover); }
.hfb-attr-panel.is-open .hfb-attr-hdr { border-bottom-color: var(--hfb-border); }
.hfb-attr-hdr-left { display: inline-flex; align-items: center; gap: 7px; }
.hfb-attr-hdr-left > i { color: var(--hfb-accent); }
.hfb-attr-chevron { font-size: 0.75rem; color: var(--hfb-muted); transition: transform 0.16s ease; }
.hfb-attr-panel.is-open .hfb-attr-chevron { transform: rotate(180deg); }
.hfb-attr-body { flex: 1; min-height: 0; overflow-y: auto; padding: 10px 13px 11px 13px; display: none; flex-direction: column; gap: 9px; font-size: 0.875rem; }
.hfb-attr-panel.is-open .hfb-attr-body { display: flex; }
.hfb-attr-group { display: flex; flex-direction: column; gap: 7px; }
.hfb-attr-group + .hfb-attr-group { padding-top: 8px; border-top: 1px dashed var(--hfb-border); }
.hfb-attr-ftr { padding: 8px 13px 10px 13px; border-top: 1px solid var(--hfb-border); background: var(--hfb-surface); display: none; flex-shrink: 0; }
.hfb-attr-panel.is-open .hfb-attr-ftr { display: block; }
.hfb-attr-ftr-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.hfb-attr-row { display: flex; flex-direction: column; gap: 3px; }
.hfb-attr-lbl { font-size: 0.75rem; font-weight: 700; color: var(--hfb-muted); text-transform: uppercase; letter-spacing: 0.03em; display: flex; align-items: center; justify-content: space-between; gap: 6px; }
.hfb-attr-lbl-grp { display: inline-flex; align-items: center; gap: 5px; }
.hfb-attr-plus-btn { width: 1.375rem; min-width: 1.375rem; max-width: 1.375rem; height: 1.375rem; padding: 0; margin: 0; border-radius: 50%; border: 1px solid var(--hfb-border); background: var(--hfb-hover); color: var(--hfb-text); display: inline-flex; align-items: center; justify-content: center; cursor: pointer; font-size: 0.75rem; line-height: 1; flex-shrink: 0; transition: background-color 0.12s ease, border-color 0.12s ease, color 0.12s ease; }
.hfb-attr-plus-btn:hover { background: var(--hfb-accent); border-color: var(--hfb-accent); color: #ffffff; }
.hfb-attr-val { font-size: 0.875rem; color: var(--hfb-text); font-weight: 500; word-break: break-word; }
.hfb-attr-chips { display: flex; flex-wrap: wrap; gap: 0.375rem; margin-top: 0.125rem; }
.hfb-attr-chips.is-stacked { flex-direction: column; flex-wrap: nowrap; align-items: flex-start; }
.hfb-attr-chip { display: inline-flex; align-items: center; gap: 0.375rem; padding: 0.25rem 0.75rem; border-radius: 999px; border: 1px solid var(--hfb-border); background: var(--hfb-bg); color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 500; line-height: 1.25; text-decoration: none; max-width: 100%; overflow: visible; text-overflow: clip; white-space: normal; word-break: break-word; transition: border-color 0.12s ease, color 0.12s ease; }
a.hfb-attr-chip:hover, button.hfb-attr-chip:hover { border-color: var(--hfb-accent); color: var(--hfb-accent); cursor: pointer; }
.hfb-menu-wrap { position: relative; display: inline-flex; }
.hfb-menu-caret { font-size: 0.75rem; opacity: 0.72; margin-left: 1px; transition: transform 0.14s ease; }
.hfb-menu-wrap.is-open .hfb-menu-caret { transform: rotate(180deg); }
.hfb-menu-dropdown { position: absolute; top: calc(100% + 6px); right: 0; min-width: 215px; background: var(--hfb-overlay); border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 5px; box-shadow: var(--hfb-card-shadow), 0 8px 24px rgba(0, 0, 0, 0.16); z-index: 250; display: flex; flex-direction: column; gap: 2px; }
.hfb-menu-item { display: flex; align-items: center; gap: 9px; width: 100%; padding: 8px 11px; border: 0; border-radius: var(--border-radius, 0.375rem); background: transparent; color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; font-weight: 500; text-align: left; cursor: pointer; white-space: nowrap; transition: background-color 0.12s ease, color 0.12s ease; }
.hfb-menu-item > i { width: 15px; text-align: center; color: var(--hfb-muted); flex-shrink: 0; }
.hfb-menu-item:hover:not(:disabled) { background: var(--hfb-hover); color: var(--hfb-accent); }
.hfb-menu-item:hover:not(:disabled) > i { color: var(--hfb-accent); }
.hfb-menu-item:disabled { opacity: 0.45; cursor: not-allowed; }
.hfb-menu-hdr { padding: 5px 11px 3px 11px; font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-muted); user-select: none; }
.hfb-menu-sep { height: 1px; background: var(--hfb-border); margin: 4px 6px; }
''' + "\n" + '''
.hfb-main { flex: 1; margin: 0; padding: 0; border-top: 0; display: flex; flex-direction: column; min-width: 0; }
.hfb-toolbar { height: 58px; min-height: 58px; max-height: 58px; margin: 0; padding: 0 16px; border-top: 0; background: var(--hfb-surface); border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: nowrap; flex-shrink: 0; box-sizing: border-box; }
.hfb-toolbar-left { display: flex; align-items: center; gap: 8px; flex: 1 1 auto; min-width: 0; overflow: hidden; }
.hfb-toolbar-right { display: flex; align-items: center; gap: 8px; flex: 0 0 auto; white-space: nowrap; }
.hfb-title-sizer { display: inline-grid; grid-template-columns: minmax(0, max-content); align-items: center; flex: 0 1 auto; min-width: 80px; max-width: 100%; }
.hfb-title-mirror, .hfb-title-input { grid-area: 1 / 1; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; font-weight: 700; line-height: 1.25; padding: 0 1rem; border-radius: 999px; border: 1px solid transparent; margin: 0; min-width: 0; box-sizing: border-box; }
.hfb-title-mirror { visibility: hidden; white-space: pre; pointer-events: none; overflow: hidden; height: 0; padding-top: 0; padding-bottom: 0; border-top-width: 0; border-bottom-width: 0; }
.hfb-title-input { width: 100%; height: 2.4rem; background: transparent; color: var(--hfb-text); text-overflow: ellipsis; transition: border-color 0.14s ease, background-color 0.14s ease; }
.hfb-title-input:hover:not(:disabled), .hfb-title-input:focus { border-color: var(--hfb-border); background: var(--hfb-bg); outline: none; }
@media (max-width: 1120px) { .hfb-toolbar { height: auto; min-height: 58px; max-height: none; padding: 8px 16px; flex-wrap: wrap; } .hfb-toolbar-left, .hfb-toolbar-right { flex-wrap: wrap; } }
.hfb-input, select.hfb-input { width: 100%; height: 2.75rem; min-height: 2.75rem; background: var(--surface-card, var(--hfb-surface)); color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: 1.5rem; padding: 0.5rem 1rem; font-size: 1rem; outline: none; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
textarea.hfb-input { width: 100%; height: auto; min-height: 4.5rem; background: var(--surface-card, var(--hfb-surface)); color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: var(--border-radius, 0.5rem); padding: 0.75rem 1rem; font-size: 1rem; outline: none; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-input:focus, textarea.hfb-input:focus { border-color: var(--hfb-accent); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.p-dropdown.hfb-pv-dropdown { cursor: pointer; user-select: none; display: inline-flex; align-items: center; position: relative; background: var(--surface-card, var(--hfb-surface)); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: 1.5rem; min-height: 2.75rem; height: 2.75rem; color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.p-dropdown.hfb-pv-dropdown:hover { border-color: var(--hfb-accent); }
.p-dropdown.hfb-pv-dropdown.p-focus { border-color: var(--hfb-accent); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.p-dropdown.hfb-pv-dropdown .p-dropdown-label { flex: 1 1 auto; width: 1%; padding: 0 0.25rem 0 1rem !important; border: 0 none !important; background: transparent !important; outline: none !important; box-shadow: none !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; line-height: 1.25 !important; color: var(--text-color, var(--hfb-text)) !important; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }
.p-dropdown.hfb-pv-dropdown .p-dropdown-trigger { display: flex; align-items: center; justify-content: center; flex-shrink: 0; width: 2.25rem; color: var(--hfb-muted); }
.hfb-compact-grid .hfb-input, .hfb-var-cell .hfb-input, .hfb-sg-hdr .hfb-input, .hfb-input.hfb-input-cell { height: 2.25rem; min-height: 2.25rem; padding: 0.25rem 0.625rem; font-size: 0.875rem; }
.hfb-compact-grid input[type="number"], .hfb-inspector input[type="number"] { -moz-appearance: textfield; appearance: textfield; }
.hfb-compact-grid input[type="number"]::-webkit-outer-spin-button, .hfb-compact-grid input[type="number"]::-webkit-inner-spin-button, .hfb-inspector input[type="number"]::-webkit-outer-spin-button, .hfb-inspector input[type="number"]::-webkit-inner-spin-button { -webkit-appearance: none; margin: 0; }
.p-dropdown.hfb-pv-dropdown.is-cell { height: 2.25rem !important; min-height: 2.25rem !important; }
.p-dropdown.hfb-pv-dropdown.is-cell .p-dropdown-label { padding: 0 0.25rem 0 0.75rem !important; font-size: 0.875rem !important; }
.p-dropdown.hfb-pv-dropdown.is-cell .p-dropdown-trigger { width: 1.75rem !important; }
.hfb-input.hfb-input-compact, .p-dropdown.hfb-pv-dropdown.is-compact { height: 2.4rem !important; min-height: 2.4rem !important; font-size: 0.875rem !important; }
.p-dropdown-panel { max-width: calc(100vw - 24px); }
.p-dropdown-panel .p-dropdown-items { margin: 0 !important; padding: 0.25rem 0 !important; list-style-type: none !important; }
.p-dropdown-panel .p-dropdown-item { cursor: pointer; padding: 0.625rem 1rem; margin: 0; border: 0 none; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; line-height: 1.35; white-space: normal; word-break: break-word; overflow-wrap: anywhere; }
.p-inputswitch { position: relative; display: inline-block; width: 3rem; height: 1.75rem; flex-shrink: 0; vertical-align: middle; }
.p-inputswitch.p-inputswitch-fixed-width { flex-shrink: 0; }
.p-inputswitch.p-disabled { opacity: 0.5; pointer-events: none; cursor: not-allowed; }
.p-inputswitch .p-inputswitch-input { position: absolute !important; top: 0 !important; left: 0 !important; width: 100% !important; height: 100% !important; opacity: 0 !important; z-index: 2 !important; margin: 0 !important; padding: 0 !important; cursor: pointer !important; }
html body .p-inputswitch.p-highlight .p-inputswitch-slider { background: var(--primary-color, #3f51b5) !important; background-color: var(--primary-color, #3f51b5) !important; }
.hfb-disabled-tip-wrap { display: inline-flex; align-items: center; }
.hfb-disabled-tip-wrap.w-full { display: flex; width: 100%; }
.hfb-disabled-tip-wrap.is-disabled-wrap { cursor: not-allowed; }
.hfb-disabled-tip-wrap.is-disabled-wrap > button { pointer-events: none !important; }
.hfb-btn { display: inline-flex; align-items: center; justify-content: center; gap: 0.375rem; border-radius: 999px; height: 2.4rem; min-height: 2.4rem; padding: 0 1rem; margin: 0; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; font-weight: 600; border: 1px solid var(--hfb-border); background: var(--hfb-surface); color: var(--hfb-text); cursor: pointer; white-space: nowrap; transition: background-color 0.14s ease, border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-btn:hover { background: var(--hfb-hover); border-color: var(--hfb-accent); }
.hfb-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.hfb-btn-primary { background: var(--hfb-accent); border-color: var(--hfb-accent); color: var(--primary-color-text, #ffffff); }
.hfb-btn-primary:hover:not(:disabled) { background: var(--hfb-accent); border-color: var(--hfb-accent); filter: brightness(1.06); }
.hfb-btn-danger { background: var(--red-600, #dc2626); border-color: var(--red-600, #dc2626); color: #ffffff; }
.hfb-btn-danger:hover:not(:disabled) { background: var(--red-700, #b91c1c); border-color: var(--red-700, #b91c1c); color: #ffffff; }
.hfb-btn-ghost { background: var(--hfb-surface); }
.hfb-btn-danger-ghost { background: transparent; color: var(--hfb-err); border-color: color-mix(in srgb, var(--red-500, #ef4444) 32%, transparent); }
.hfb-btn-danger-ghost:hover { background: var(--hfb-err-soft); border-color: var(--hfb-err); }
.hfb-btn-sm { padding: 0 0.75rem; height: 2rem; min-height: 2rem; font-size: 0.875rem; line-height: 1.25; }
''' + "\n" + '''
.hfb-icon-btn { display: inline-flex; align-items: center; justify-content: center; gap: 0.375rem; margin: 0; background: var(--hfb-surface); color: var(--hfb-text); border: 1px solid var(--hfb-border); border-radius: 999px; min-width: 2.4rem; height: 2.4rem; padding: 0 0.75rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; cursor: pointer; font-weight: 600; white-space: nowrap; transition: background-color 0.14s ease, border-color 0.14s ease; }
.hfb-icon-btn:hover { background: var(--hfb-hover); border-color: var(--hfb-accent); }
#backToBuilderBtn, .hfb-blue-back-btn { color: var(--primary-color, #3f51b5) !important; background: transparent !important; border: none !important; box-shadow: none !important; font-size: 1.25rem !important; text-decoration: none !important; padding: 0.25rem 0.5rem !important; min-width: 0 !important; height: auto !important; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; transition: opacity 0.14s ease; }
#backToBuilderBtn:hover, .hfb-blue-back-btn:hover { opacity: 0.82; background: transparent !important; border: none !important; }
#backToBuilderBtn > i, .hfb-blue-back-btn > i { pointer-events: none; }
.hfb-zoom-bar .hfb-icon-btn { min-width: 2rem; height: 2rem; padding: 0 0.5rem; font-size: 0.875rem; }
.hfb-zoom-bar .hfb-zoom-dir-btn { padding: 0 0.75rem; }
.hfb-pill { font-size: 0.875rem; font-weight: 600; line-height: 1.25; padding: 0.25rem 0.75rem; border-radius: 999px; display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; gap: 0.375rem; flex-shrink: 0; white-space: nowrap; }
.hfb-pill.is-verbose, .hfb-flow-item.is-verbose .hfb-pill { display: flex; width: 100%; max-width: 100%; flex: 1 1 100%; white-space: normal; word-break: break-word; line-height: 1.35; padding: 0.375rem 0.75rem; border-radius: 0.5rem; justify-content: flex-start; text-align: left; }
.hfb-pill-ok { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-pill-warn { background: var(--hfb-warn-soft); color: var(--hfb-warn); }
.hfb-pill-err { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-pill-info { background: var(--hfb-accent-soft); color: var(--hfb-accent); }
.hfb-pill-muted { background: var(--hfb-bg); color: var(--hfb-muted); border: 1px solid var(--hfb-border); }
.hfb-dirty-pill { font-size: 0.875rem; font-weight: 600; line-height: 1.25; padding: 0.25rem 0.75rem; margin: 0; border-radius: 999px; border: 1px solid var(--hfb-warn); background: var(--hfb-warn-soft); color: var(--hfb-warn); cursor: pointer; display: inline-flex; align-items: center; gap: 0.375rem; flex-shrink: 0; white-space: nowrap; }
.hfb-dirty-pill:hover { filter: brightness(1.06); }
.hfb-ver-badge { font-size: 0.875rem; font-weight: 600; line-height: 1.25; padding: 0.25rem 0.75rem; margin: 0; border-radius: 999px; border: 1px solid var(--hfb-border); background: var(--hfb-bg); color: var(--hfb-muted); cursor: pointer; display: inline-flex; align-items: center; gap: 0.375rem; flex-shrink: 0; white-space: nowrap; transition: border-color 0.14s ease, color 0.14s ease, background-color 0.14s ease; }
.hfb-ver-badge:hover:not(:disabled) { border-color: var(--hfb-accent); color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-banner { padding: 9px 16px; font-size: 0.875rem; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.hfb-banner.err { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-banner.ok { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-banner.warn { background: var(--hfb-warn-soft); color: var(--hfb-warn); }
.hfb-workspace { flex: 1; display: flex; position: relative; overflow: hidden; }
.hfb-viewport { flex: 1; position: relative; overflow: hidden; cursor: grab; background-color: var(--hfb-bg); background-image: radial-gradient(var(--hfb-grid) 1.15px, transparent 1.15px); background-size: 22px 22px; }
.hfb-viewport.panning { cursor: grabbing; }
.hfb-stage { position: absolute; top: 0; left: 0; transform-origin: 0 0; }
.hfb-edges-svg { position: absolute; top: 0; left: 0; overflow: visible; pointer-events: none; }
.hfb-nodes-layer { position: absolute; top: 0; left: 0; width: 10000px; height: 10000px; pointer-events: none; }
.hfb-node { position: absolute; width: max-content; min-width: 450px; max-width: 640px; border-radius: var(--border-radius, 0.5rem); background: var(--hfb-surface); border: 1px solid var(--hfb-border); box-shadow: var(--hfb-card-shadow); padding: 11px 14px; cursor: pointer; user-select: none; pointer-events: auto; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-node[data-kind="trigger"] { border-left: 3px solid var(--kind-trig-fg); }
.hfb-node[data-kind="decision"] { border-left: 3px solid var(--kind-dec-fg); }
.hfb-node[data-kind="wait"] { border-left: 3px solid var(--kind-wait-fg); }
.hfb-node[data-kind="action"] { border-left: 3px solid var(--kind-act-fg); }
.hfb-node:hover { border-color: var(--hfb-accent); }
.hfb-node.diff-added { border-color: var(--hfb-ok); box-shadow: 0 0 0 2px var(--hfb-ok-soft); }
.hfb-node.diff-modified { border-color: var(--hfb-warn); box-shadow: 0 0 0 2px var(--hfb-warn-soft); }
.hfb-node.selected { border-color: var(--hfb-accent); box-shadow: 0 0 0 3px var(--hfb-accent-soft); }
.hfb-node.sim-hit { border-color: var(--hfb-ok); outline: 2px solid var(--hfb-ok); box-shadow: 0 0 0 5px color-mix(in srgb, var(--hfb-ok) 30%, transparent), 0 0 24px 6px color-mix(in srgb, var(--hfb-ok) 28%, transparent); }
.hfb-node-req { border: 1.5px dashed var(--hfb-border); }
.hfb-node-hdr { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px; row-gap: 4px; margin-bottom: 6px; }
.hfb-shell:not(.is-embed) .hfb-node-hdr { cursor: grab; }
.hfb-node.is-dragging, .hfb-node.is-dragging .hfb-node-hdr { cursor: grabbing !important; z-index: 18 !important; box-shadow: 0 12px 30px rgba(0, 0, 0, 0.28), 0 0 0 2px var(--hfb-accent) !important; transition: none !important; }
.hfb-snap-guide { position: absolute; pointer-events: none; z-index: 16; opacity: 0.82; display: none; }
.hfb-snap-guide.is-v { top: 0; height: 10000px; width: 0; border-left: 1.5px dashed var(--hfb-accent); }
.hfb-snap-guide.is-h { left: 0; width: 10000px; height: 0; border-top: 1.5px dashed var(--hfb-accent); }
#autoAlignBtn.has-custom-pos { border: 1px solid var(--hfb-accent); color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-node-kind { font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; padding: 2px 8px; border-radius: 999px; white-space: nowrap; flex-shrink: 0; display: inline-flex; align-items: center; gap: 5px; }
.hfb-node-kind > i { font-size: 0.75rem; line-height: 1; }
.kind-req { background: var(--kind-req-bg); color: var(--kind-req-fg); }
.kind-trigger { background: var(--kind-trig-bg); color: var(--kind-trig-fg); }
.kind-decision { background: var(--kind-dec-bg); color: var(--kind-dec-fg); }
.kind-wait { background: var(--kind-wait-bg); color: var(--kind-wait-fg); }
.kind-action { background: var(--kind-act-bg); color: var(--kind-act-fg); }
.kind-merge { background: var(--hfb-bg); color: var(--hfb-muted); }
.hfb-node-title { font-weight: 600; font-size: 1rem; line-height: 1.35; margin-bottom: 12px; color: var(--hfb-text); overflow-wrap: anywhere; display: flex; align-items: center; gap: 7px; }
.hfb-node-title-ico { font-size: 0.875rem; line-height: 1; flex-shrink: 0; opacity: 0.88; }
.hfb-node-req .hfb-node-title-ico { color: var(--kind-req-fg); }
.hfb-node[data-kind="trigger"] .hfb-node-title-ico { color: var(--kind-trig-fg); }
.hfb-node[data-kind="decision"] .hfb-node-title-ico { color: var(--kind-dec-fg); }
.hfb-node[data-kind="wait"] .hfb-node-title-ico { color: var(--kind-wait-fg); }
.hfb-node[data-kind="action"] .hfb-node-title-ico { color: var(--kind-act-fg); }
.hfb-title-with-icon { display: inline-flex; align-items: center; gap: 7px; min-width: 0; }
.hfb-title-with-icon > i { color: var(--hfb-accent); font-size: 1rem; flex-shrink: 0; }
.hfb-node-sub { font-size: 0.875rem; color: var(--hfb-muted); line-height: 1.42; display: flex; flex-direction: column; gap: 3px; }
.hfb-sub-group { display: flex; flex-direction: column; gap: 2px; }
.hfb-sub-group + .hfb-sub-group { margin-top: 2px; padding-top: 0; border-top: 0; }
.hfb-op-divider { display: flex; align-items: center; gap: 7px; margin: 4px 0; color: var(--hfb-accent); font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.06em; }
.hfb-op-divider::before, .hfb-op-divider::after { content: ""; flex: 1; height: 1px; border-top: 1px dashed var(--hfb-border); }
.hfb-dev-op { font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.05em; color: var(--hfb-accent); padding-left: 10px; line-height: 1.3; opacity: 0.9; }
.hfb-sub-line { display: flex; align-items: baseline; gap: 5px; width: 100%; overflow-wrap: anywhere; }
.hfb-cond-stat { margin-left: auto; flex-shrink: 0; align-self: center; font-size: 0.75rem; font-weight: 700; letter-spacing: 0.04em; padding: 1px 6px; border-radius: 999px; line-height: 1.35; text-transform: uppercase; }
.hfb-cond-stat.is-true { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-cond-stat.is-false { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-sub-op { font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-accent); flex-shrink: 0; }
.hfb-sub-dev { padding-left: 10px; color: var(--hfb-text); opacity: 0.92; overflow-wrap: anywhere; }
.hfb-dev-list { padding-left: 10px; display: flex; flex-direction: column; gap: 2px; }
.hfb-dev-row-line { display: flex; align-items: center; overflow-wrap: anywhere; }
.hfb-dev-val { color: var(--hfb-muted); font-weight: 500; font-size: 0.875rem; margin-left: 3px; }
.hfb-edge-btn { position: absolute; width: 24px; height: 24px; margin-left: -12px; margin-top: -12px; border-radius: 50%; background: var(--hfb-surface); border: 1.5px solid var(--hfb-accent); color: var(--hfb-accent); font-weight: 700; font-size: 0.75rem; line-height: 1; display: flex; align-items: center; justify-content: center; cursor: pointer; pointer-events: auto; z-index: 5; box-shadow: 0 1px 4px rgba(0,0,0,0.12); }
.hfb-branch-add-btn { z-index: 6; }
#addTriggerQuickBtn { pointer-events: auto; }
.hfb-edge-btn:hover { background: var(--hfb-accent); color: #fff; transform: scale(1.1); }
.hfb-edge-lbl { position: absolute; transform: translate(-50%, -50%); font-size: 0.75rem; font-weight: 600; padding: 1px 7px; border-radius: 999px; background: var(--hfb-surface); border: 1px solid var(--hfb-border); color: var(--hfb-muted); pointer-events: none; z-index: 4; }
.hfb-zoom-bar { position: absolute; left: 16px; bottom: 16px; background: var(--hfb-surface); border: 1px solid var(--hfb-border); border-radius: 999px; padding: 4px 6px; display: flex; align-items: center; gap: 5px; box-shadow: var(--hfb-card-shadow); z-index: 6; }
.hfb-zoom-combo { position: relative; display: inline-flex; align-items: center; border: 1px solid var(--hfb-border); border-radius: 999px; background: var(--hfb-bg); height: 2rem; padding: 0 2px 0 6px; }
.hfb-zoom-combo:focus-within { border-color: var(--hfb-accent); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.hfb-zoom-input { width: 44px; border: 0; outline: none; background: transparent; font-size: 0.875rem; font-weight: 600; text-align: center; color: var(--hfb-text); padding: 0; font-family: inherit; }
.hfb-zoom-caret { width: 22px; height: 22px; border: 0; border-radius: 999px; background: transparent; color: var(--hfb-muted); display: inline-flex; align-items: center; justify-content: center; cursor: pointer; font-size: 0.75rem; padding: 0; flex-shrink: 0; }
.hfb-zoom-caret:hover { background: var(--hfb-hover); color: var(--hfb-text); }
.hfb-zoom-menu { position: absolute; left: 50%; bottom: calc(100% + 8px); transform: translateX(-50%); min-width: 84px; background: var(--hfb-overlay); border: 1px solid var(--hfb-border); border-radius: 0.5rem; box-shadow: 0 10px 26px rgba(0, 0, 0, 0.18); padding: 4px; display: none; flex-direction: column; gap: 2px; z-index: 30; }
.hfb-zoom-menu.is-open { display: flex; }
.hfb-zoom-opt { border: 0; background: transparent; color: var(--hfb-text); font-size: 0.875rem; font-weight: 600; padding: 5px 10px; border-radius: 0.35rem; text-align: center; cursor: pointer; font-family: inherit; }
.hfb-zoom-opt:hover { background: var(--hfb-hover); }
.hfb-zoom-opt.is-active { background: var(--hfb-accent-soft); color: var(--hfb-accent); }
.hfb-zoom-sep { width: 1px; height: 18px; background: var(--hfb-border); margin: 0 2px; flex-shrink: 0; }
.hfb-inspector { width: 440px; flex-shrink: 0; background: var(--hfb-surface); border-left: 1px solid var(--hfb-border); display: flex; flex-direction: column; position: relative; overflow: hidden; z-index: 10; }
.hfb-inspector-hdr { padding: 13px 16px; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; font-size: 1.25rem; flex-shrink: 0; background: var(--hfb-surface); z-index: 5; }
.hfb-inspector-main { flex: 1; min-height: 0; position: relative; display: flex; flex-direction: column; overflow: hidden; }
.hfb-inspector-body { flex: 1; min-height: 0; overflow-y: auto; padding: 14px 16px 54px 16px; display: flex; flex-direction: column; gap: 12px; position: relative; z-index: 1; }
.hfb-step-actions { position: absolute; left: 0; right: 0; bottom: 0; z-index: 20; background: var(--hfb-surface); border-top: 1px solid var(--hfb-border); box-shadow: 0 -6px 20px rgba(0, 0, 0, 0.12); display: flex; flex-direction: column; }
[data-theme="dark"] .hfb-step-actions, [data-hubitat-theme="dark"] .hfb-step-actions { box-shadow: 0 -8px 24px rgba(0, 0, 0, 0.42); }
.hfb-step-actions.is-open .hfb-attr-hdr { border-bottom-color: var(--hfb-border); }
.hfb-step-actions.is-open .hfb-attr-chevron { transform: rotate(180deg); }
.hfb-step-actions-body { padding: 10px 14px 12px 14px; display: none; flex-direction: column; gap: 7px; background: var(--hfb-surface); }
.hfb-step-actions.is-open .hfb-step-actions-body { display: flex; }
.hfb-field { display: flex; flex-direction: column; gap: 0.375rem; flex-shrink: 0; }
.hfb-field.hfb-field-grow { flex: 1 0 auto; min-height: 0; }
.hfb-field label, .hfb-cond-card label { font-size: 1rem; font-weight: 600; color: var(--text-primary, var(--hfb-text)); display: inline-flex; align-items: center; gap: 0.45rem; }
.hfb-compact-grid .hfb-field label, .hfb-cond-card .hfb-compact-grid label { font-size: 0.875rem; color: var(--hfb-muted); }
.hfb-field label:has(.p-inputswitch), .hfb-cond-card label:has(.p-inputswitch) { font-size: 1rem; font-weight: 400; color: var(--hfb-text); cursor: pointer; gap: 0.625rem; line-height: 1.35; }
.hfb-compact-checks label:has(.p-inputswitch) { font-size: 0.875rem !important; gap: 0.5rem !important; }
.hfb-dev-box { max-height: 185px; overflow-y: auto; border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 6px; background: var(--hfb-bg); display: flex; flex-direction: column; gap: 4px; }
.hfb-inspector-body .hfb-dev-box { max-height: none; overflow-y: visible; }
.hfb-field.hfb-field-grow > .hfb-dev-box { flex: 1 0 auto; }
.hfb-dev-row { display: flex; align-items: center; gap: 0.625rem; padding: 0.375rem 0.625rem; border-radius: var(--border-radius, 0.375rem); cursor: pointer; font-size: 0.875rem; font-weight: 400 !important; color: var(--hfb-text) !important; transition: background-color 0.12s ease; }
.hfb-dev-row:hover { background: var(--hfb-hover); }
.hfb-dev-row input[type="checkbox"]:not(.p-inputswitch-input), .hfb-field input[type="checkbox"]:not(.p-inputswitch-input), .hfb-cond-card input[type="checkbox"]:not(.p-inputswitch-input) { accent-color: var(--primary-color, #3f51b5); width: 1.05rem; height: 1.05rem; border-radius: 0.25rem; cursor: pointer; flex-shrink: 0; margin: 0; }
.hfb-cond-card { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 10px; background: var(--hfb-bg); display: flex; flex-direction: column; gap: 8px; }
.hfb-modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; }
.hfb-modal { width: min(860px, 94vw); max-height: 88vh; background: var(--hfb-overlay); border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); display: flex; flex-direction: column; box-shadow: 0 16px 42px rgba(0,0,0,0.28); }
.hfb-modal-hdr, .hfb-modal-ftr { padding: 1rem 1.25rem; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.hfb-modal-hdr { font-size: 1.25rem; }
.hfb-modal-ftr { border-bottom: none; border-top: 1px solid var(--hfb-border); justify-content: space-between; flex-wrap: wrap; }
.hfb-modal-ftr > div { flex-wrap: wrap; }
.hfb-modal-ftr > :only-child { margin-left: auto; }
.hfb-modal-body { padding: 1.25rem; overflow-y: auto; flex: 1; font-size: 1rem; }
.hfb-diff-list { display: flex; flex-direction: column; gap: 10px; }
.hfb-diff-card { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 10px 12px; background: var(--hfb-bg); display: flex; flex-direction: column; gap: 8px; }
.hfb-diff-card.is-add { border-left: 4px solid var(--hfb-ok); }
.hfb-diff-card.is-mod { border-left: 4px solid var(--hfb-warn); }
.hfb-diff-card.is-del { border-left: 4px solid var(--hfb-err); }
.hfb-diff-hdr { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
.hfb-diff-cols { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
@media (max-width: 680px) { .hfb-diff-cols { grid-template-columns: 1fr; } }
.hfb-diff-col { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 8px 10px; background: var(--hfb-surface); display: flex; flex-direction: column; gap: 4px; }
.hfb-diff-col.col-before { border-top: 2px solid var(--hfb-err); }
.hfb-diff-col.col-after { border-top: 2px solid var(--hfb-ok); }
.hfb-diff-col-lbl { font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-muted); margin-bottom: 2px; }
.hfb-jdiff { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 0.875rem; line-height: 1.45; border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); background: var(--hfb-bg); overflow: auto; max-height: 440px; }
.hfb-jline { padding: 1px 10px; white-space: pre; }
.hfb-jline.j-add { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-jline.j-del { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-jline.j-ctx { color: var(--hfb-muted); }
.hfb-jline.j-skip { background: var(--hfb-hover); color: var(--hfb-muted); font-style: italic; padding: 3px 10px; border-top: 1px dashed var(--hfb-border); border-bottom: 1px dashed var(--hfb-border); }
.hfb-hist-list { display: flex; flex-direction: column; gap: 10px; }
.hfb-hist-card { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 11px 14px; background: var(--hfb-bg); display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; transition: border-color 0.14s ease; }
.hfb-hist-card.is-current { border-color: var(--hfb-accent); background: var(--hfb-surface); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.hfb-hist-meta { flex: 1 1 300px; min-width: 0; display: flex; flex-direction: column; gap: 4px; }
.hfb-hist-top { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.hfb-hist-summary { font-size: 1rem; font-weight: 600; color: var(--hfb-text); line-height: 1.4; word-break: break-word; }
.hfb-hist-sub { font-size: 0.875rem; color: var(--hfb-muted); display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.hfb-hist-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; align-self: center; }
.hfb-node.is-disabled { opacity: 0.56; border-style: dashed; }
.hfb-node.is-disabled .hfb-node-title > span { text-decoration: line-through; }
''' + "\n" + '''
@keyframes hfbSimPulse {
  0%, 100% {
    box-shadow:
      0 0 0 5px color-mix(in srgb, var(--hfb-accent) 34%, transparent),
      0 0 26px 8px color-mix(in srgb, var(--hfb-accent) 44%, transparent),
      0 0 52px 16px color-mix(in srgb, var(--hfb-accent) 22%, transparent);
  }
  50% {
    box-shadow:
      0 0 0 12px color-mix(in srgb, var(--hfb-accent) 48%, transparent),
      0 0 46px 18px color-mix(in srgb, var(--hfb-accent) 62%, transparent),
      0 0 76px 28px color-mix(in srgb, var(--hfb-accent) 34%, transparent);
  }
}
@keyframes hfbSimWaitPulse {
  0%, 100% {
    box-shadow:
      0 0 0 5px color-mix(in srgb, var(--hfb-warn) 36%, transparent),
      0 0 26px 8px color-mix(in srgb, var(--hfb-warn) 46%, transparent),
      0 0 52px 16px color-mix(in srgb, var(--hfb-warn) 24%, transparent);
  }
  50% {
    box-shadow:
      0 0 0 12px color-mix(in srgb, var(--hfb-warn) 52%, transparent),
      0 0 46px 18px color-mix(in srgb, var(--hfb-warn) 64%, transparent),
      0 0 76px 28px color-mix(in srgb, var(--hfb-warn) 36%, transparent);
  }
}
.hfb-node.sim-cursor { border-color: var(--hfb-accent) !important; outline: 2.5px solid var(--hfb-accent); animation: hfbSimPulse 1.5s ease-in-out infinite; z-index: 7; }
.hfb-node.sim-waiting { border-color: var(--hfb-warn) !important; outline: 2.5px solid var(--hfb-warn); animation: hfbSimWaitPulse 1.5s ease-in-out infinite; z-index: 7; }
.hfb-simulator { width: 420px; min-width: 380px; max-width: 46vw; border-left: 1px solid var(--hfb-border); background: var(--hfb-surface); display: flex; flex-direction: column; }
.hfb-sim-main { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; padding: 10px 12px 18px; }
.hfb-sim-banner { border: 1px solid var(--hfb-border); background: var(--hfb-bg); border-radius: var(--border-radius, 0.5rem); padding: 9px 10px; display: flex; flex-direction: column; gap: 7px; }
.hfb-sim-banner.is-cursor { border-color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-sim-banner.is-waiting { border-color: var(--hfb-warn); background: var(--hfb-warn-soft); }
.hfb-sim-banner.is-done { border-color: var(--hfb-ok); background: var(--hfb-ok-soft); }
.hfb-sim-controls { display: flex; flex-wrap: wrap; gap: 5px; align-items: center; }
.hfb-sim-sec { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); background: var(--hfb-surface); overflow: hidden; flex-shrink: 0; }
.hfb-sim-sec-hdr { width: 100%; border: 0; background: var(--hfb-surface-2); color: var(--hfb-text); font-size: 0.875rem; font-weight: 700; padding: 8px 10px; display: flex; align-items: center; justify-content: space-between; cursor: pointer; text-align: left; font-family: inherit; }
.hfb-sim-sec-body { padding: 8px 10px; display: flex; flex-direction: column; gap: 7px; border-top: 1px solid var(--hfb-border); }
.hfb-sim-row { display: grid; grid-template-columns: minmax(0, 1fr) 160px; gap: 8px; align-items: center; font-size: 0.875rem; padding: 3px 0; border-bottom: 1px dashed color-mix(in srgb, var(--hfb-border) 55%, transparent); }
.hfb-sim-row:last-child { border-bottom: 0; }
.hfb-sim-lbl { min-width: 0; display: flex; flex-direction: column; gap: 1px; }
.hfb-sim-dev { font-weight: 600; color: var(--hfb-text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.hfb-sim-attr { font-size: 0.75rem; color: var(--hfb-muted); display: inline-flex; align-items: center; gap: 5px; flex-wrap: wrap; }
.hfb-sim-input { width: 100%; height: 2.25rem; min-height: 2.25rem; padding: 0.25rem 0.75rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; border: 1px solid var(--hfb-border); border-radius: 1.5rem; background: var(--hfb-bg); color: var(--hfb-text); outline: none; }
.hfb-sim-tag { font-size: 0.75rem; font-weight: 700; padding: 1px 6px; border-radius: 999px; background: var(--hfb-accent-soft); color: var(--hfb-accent); border: 1px solid color-mix(in srgb, var(--hfb-accent) 35%, transparent); cursor: pointer; display: inline-flex; align-items: center; gap: 3px; white-space: nowrap; flex-shrink: 0; }
.hfb-sim-trig-item { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 6px 8px; border: 1px solid var(--hfb-border); border-radius: 6px; background: var(--hfb-bg); font-size: 0.875rem; }
.hfb-sim-trace-list { display: flex; flex-direction: column; gap: 6px; max-height: 270px; overflow-y: auto; }
.hfb-sim-trace-item { border: 1px solid var(--hfb-border); border-radius: 6px; padding: 6px 8px; background: var(--hfb-bg); font-size: 0.875rem; cursor: pointer; display: flex; flex-direction: column; gap: 3px; }
.hfb-sim-trace-item:hover { border-color: var(--hfb-accent); }
.hfb-sim-mut { font-size: 0.75rem; color: var(--hfb-ok); font-weight: 600; display: flex; align-items: center; gap: 4px; }
.hfb-sim-cond { font-size: 0.75rem; color: var(--hfb-muted); padding-left: 6px; border-left: 2px solid var(--hfb-border); }
.hfb-node.live-running-node { border-color: var(--hfb-accent) !important; outline: 2.5px solid var(--hfb-accent); animation: hfbSimPulse 1.5s ease-in-out infinite; z-index: 7; }
.hfb-node.live-gate-blocked-node { border-color: var(--hfb-warn) !important; outline: 2.5px solid var(--hfb-warn); animation: hfbSimWaitPulse 1.5s ease-in-out infinite; z-index: 7; }
.hfb-node.live-retrigger-armed-node { border-color: color-mix(in srgb, var(--hfb-accent) 72%, var(--hfb-border)) !important; outline: 1.5px dashed color-mix(in srgb, var(--hfb-accent) 70%, transparent); box-shadow: 0 0 0 3px color-mix(in srgb, var(--hfb-accent) 18%, transparent), 0 0 16px 3px color-mix(in srgb, var(--hfb-accent) 18%, transparent); z-index: 5; }
@keyframes hfbPillFlashOnce {
  0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--hfb-accent) 0%, transparent); }
  35% { box-shadow: 0 0 0 5px color-mix(in srgb, var(--hfb-accent) 44%, transparent), 0 0 18px 5px color-mix(in srgb, var(--hfb-accent) 48%, transparent); }
  100% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--hfb-accent) 0%, transparent); }
}
.hfb-pill-flash-once { animation: hfbPillFlashOnce 1.1s ease-out 1; }
.hfb-or-trig-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; }
.hfb-or-trig-tab, .hfb-then-act-tab { border: 1px solid var(--hfb-border); background: var(--hfb-bg); color: var(--hfb-text); font-size: 0.875rem; font-weight: 600; line-height: 1.25; padding: 0.25rem 0.75rem; border-radius: 0.75rem; max-width: 100%; white-space: normal; word-break: break-word; text-align: left; cursor: pointer; display: inline-flex; align-items: center; gap: 5px; font-family: inherit; transition: border-color 0.12s ease, background-color 0.12s ease, color 0.12s ease; }
.hfb-or-trig-tab:hover { border-color: var(--hfb-accent); background: var(--hfb-hover); }
.hfb-or-trig-tab.is-active { border-color: var(--kind-trig-fg); background: var(--kind-trig-bg); color: var(--kind-trig-fg); }
.hfb-or-trig-add { border: 1px dashed var(--hfb-accent); background: transparent; color: var(--hfb-accent); font-size: 0.875rem; font-weight: 600; padding: 0.25rem 0.75rem; border-radius: 999px; cursor: pointer; display: inline-flex; align-items: center; gap: 4px; font-family: inherit; }
.hfb-or-trig-add:hover { background: var(--hfb-accent-soft); }
.hfb-then-act-tab.is-active { border-color: var(--kind-act-fg, var(--hfb-accent)); background: var(--kind-act-bg, var(--hfb-accent-soft)); color: var(--kind-act-fg, var(--hfb-accent)); }
.hfb-picker-filter-bar { display:flex; align-items:center; justify-content:space-between; font-size:0.75rem; color:var(--hfb-muted); margin-bottom:4px; gap:6px; }
.hfb-picker-toggle-link { border:none; background:none; color:var(--hfb-accent); font-size:0.75rem; font-weight:600; cursor:pointer; padding:0; font-family:inherit; text-decoration:underline; }
'''
    }
}

String getCanvasJs() {
    return getCachedStaticString("canvasJs_v31") {
        getCanvasJsPart1() + "\n" + getCanvasRendererJs() + "\n" + getCanvasJsPart2() + "\n" + getCanvasJsPart3() + "\n" + getCanvasJsPart4() + "\n" + getCanvasJsPart5()
    }
}

String getCanvasJsPart1() {
    return '''
(function() {
  var CFG = window.HFB_CONFIG || {};
  var hfbGlobalZoomKey = 'hfb_global_zoom_pct';
  var hfbLastFlowKey = 'hfb_last_flow_id_' + String(CFG.parentAppId || 'default');
  function readSavedGlobalZoom() {
    if (CFG.embed) return 1;
    try {
      var rawZ = localStorage.getItem(hfbGlobalZoomKey);
      if (rawZ !== null && rawZ !== '') {
        var pz = Math.round(Number(rawZ));
        if (isFinite(pz) && pz >= 50 && pz <= 200) return pz / 100;
      }
    } catch (eZ) {}
    return 1;
  }
  function persistGlobalZoomPct(pct) {
    if (CFG.embed) return;
    try { localStorage.setItem(hfbGlobalZoomKey, String(pct)); } catch (eZ2) {}
  }
  var state = {
    devices: [],
    deviceMap: {},
    modes: [],
    hubVariables: [],
    rmRules: [],
    localVariableValues: {},
    curMode: '',
    sunriseHHmm: '',
    sunsetHHmm: '',
    hubTimeFormat: String(CFG.hubTimeFormat || '24'),
    hubTimeZone: String(CFG.hubTimeZone || ''),
    globalRebootPolicy: 'resume',
    showLiveValues: (CFG.showLiveValues !== false),
    verboseStatusLabels: Boolean(CFG.verboseStatusLabels),
    singleLaneCanvasMode: Boolean(CFG.singleLaneCanvasMode),
    flowHistoryEnabled: (CFG.flowHistoryEnabled !== false),
    suppressLiveInDiff: false,
    flows: [],
    activeFlowId: null,
    activeFlowName: '',
    activeFlowVersion: 1,
    activeFlowOrigin: 'Manually',
    activeFlowCreatedAt: null,
    activeFlowLastModifiedAt: null,
    activeFlowLastTriggeredAt: null,
    activeFlowRunCount: 0,
    activeFlowNextScheduleEpoch: null,
    activeFlowNextScheduleLabel: null,
    activeFlowConfiguredSchedules: [],
    savedName: '',
    paused: false,
    sidebarCollapsed: (!CFG.embed && localStorage.getItem('hfb_sidebar_collapsed') === '1'),
    attrPanelOpen: (localStorage.getItem('hfb_attr_open') !== '0'),
    stepActionsOpen: false,
    doc: null,
    savedDoc: null,
    liveStatus: null,
    recentTrace: [],
    simulatedIds: {},
    simulatedEdges: {},
    simStepNums: {},
    simCursorId: null,
    simWaitingId: null,
    simSession: null,
    lastSeenExecSeq: 0,
    lastLiteStatusRev: '',
    liveExecQueue: [],
    liveExecAnimNodeId: null,
    liveExecAnimPort: null,
    dirty: false,
    localSaveInFlight: false,
    localSaveEpoch: 0,
    promptedExternalModKey: '',
    cachedDiff: null,
    lastStatusSig: '',
    selectedNodeId: null,
    inspectorLastNodeId: null,
    activeTriggerSubIdx: 0,
    activeActionSubIdx: 0,
    devPickerShowAll: {},
    layoutDir: CFG.forcedDir || localStorage.getItem('hfb_layout_dir') || 'TB',
    zoom: readSavedGlobalZoom(),
    panX: 60,
    panY: 40,
    searchQuery: ''
  };

  function detectHubitatTheme() {
    if (CFG.forcedTheme === 'dark' || CFG.forcedTheme === 'light') return CFG.forcedTheme;
    var inspectDoc = function(docObj) {
      if (!docObj || !docObj.documentElement) return null;
      var de = docObj.documentElement;
      var ht = de.getAttribute('data-hubitat-theme') || de.getAttribute('data-theme');
      if (ht === 'dark' || ht === 'light') return ht;
      var bCls = (docObj.body && typeof docObj.body.className === 'string') ? docObj.body.className.toLowerCase() : '';
      if (bCls.indexOf('dark') !== -1 || de.getAttribute('data-bs-theme') === 'dark') return 'dark';
      if (docObj.querySelector && docObj.querySelector('link[rel="stylesheet"][href*="dark"]:not(#hePrimeThemeLink)')) return 'dark';
      return null;
    };
    try { if (window.parent && window.parent !== window) { var pf = inspectDoc(window.parent.document); if (pf) return pf; } } catch (e1) {}
    try { if (window.opener && window.opener.document) { var of = inspectDoc(window.opener.document); if (of) return of; } } catch (e2) {}
    try {
      var lsKeys = ['darkMode', 'theme', 'he_theme', 'hubitat_theme', 'uiMode', 'colorScheme', 'he_detected_theme'];
      for (var i = 0; i < lsKeys.length; i++) {
        var raw = localStorage.getItem(lsKeys[i]);
        if (raw) {
          var v = String(raw).toLowerCase();
          if (v === 'true' || v === 'dark' || v.indexOf('dark') !== -1) return 'dark';
          if (v === 'false' || v === 'light') return 'light';
        }
      }
    } catch (e3) {}
    return (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light';
  }

  function applyCanvasTheme(explicitTheme) {
    var resolved = (explicitTheme === 'dark' || explicitTheme === 'light') ? explicitTheme : detectHubitatTheme();
    document.documentElement.setAttribute('data-theme', resolved);
    document.documentElement.setAttribute('data-hubitat-theme', resolved);
    var linkEl = document.getElementById('hePrimeThemeLink');
    if (linkEl) {
      var wantHref = '/ui2/themes/' + (resolved === 'dark' ? 'mdc-dark-indigo' : 'mdc-light-indigo') + '/theme.css';
      if (linkEl.getAttribute('href') !== wantHref) linkEl.setAttribute('href', wantHref);
    }
  }
  applyCanvasTheme();
  var hfbTabId = 'canvas_' + Math.random().toString(36).substring(2, 10);
  var hfbSyncKey = 'rc_hfb_live_sync_' + String(CFG.parentAppId || 'default');
  var hfbSyncChannel = (typeof BroadcastChannel !== 'undefined') ? new BroadcastChannel(hfbSyncKey) : null;

  function broadcastFlowPauseSync(payload) {
    var msg = Object.assign({ ts: Date.now(), src: hfbTabId, type: 'flowPauseChanged' }, payload || {});
    try { if (hfbSyncChannel) hfbSyncChannel.postMessage(msg); } catch (eBc) {}
    try { localStorage.setItem(hfbSyncKey, JSON.stringify(msg)); } catch (eLs) {}
  }

  function handleIncomingFlowPauseSync(msg) {
    if (!msg || msg.src === hfbTabId || msg.type !== 'flowPauseChanged') return;
    var changedSidebar = false;
    if (msg.allPaused !== undefined && msg.allPaused !== null) {
      var pAll = Boolean(msg.allPaused);
      (state.flows || []).forEach(function(f) {
        if (Boolean(f.paused) !== pAll) { f.paused = pAll; changedSidebar = true; }
      });
      if (state.activeFlowId && Boolean(state.paused) !== pAll) {
        state.paused = pAll;
        syncToolbar();
        renderFlowAttributesPanel();
      }
    } else if (msg.flowId !== undefined && msg.flowId !== null) {
      var pFlag = Boolean(msg.paused);
      (state.flows || []).forEach(function(f) {
        if (Number(f.id) === Number(msg.flowId) && Boolean(f.paused) !== pFlag) {
          f.paused = pFlag;
          changedSidebar = true;
        }
      });
      if (state.activeFlowId && Number(state.activeFlowId) === Number(msg.flowId) && Boolean(state.paused) !== pFlag) {
        state.paused = pFlag;
        syncToolbar();
        renderFlowAttributesPanel();
      }
    }
    if (changedSidebar && !CFG.embed) renderFlowSidebar();
    if (typeof pollLiveFlowStatus === 'function') pollLiveFlowStatus(true);
  }

  if (hfbSyncChannel) {
    hfbSyncChannel.onmessage = function(ev) { if (ev && ev.data) handleIncomingFlowPauseSync(ev.data); };
  }
  window.addEventListener('storage', function(ev) {
    if (!CFG.forcedTheme) applyCanvasTheme();
    if (ev && ev.key === hfbSyncKey && ev.newValue) {
      try { handleIncomingFlowPauseSync(JSON.parse(ev.newValue)); } catch (eP) {}
    }
  });
  window.addEventListener('focus', function() {
    if (!CFG.forcedTheme) applyCanvasTheme();
    if (typeof pollLiveFlowStatus === 'function') pollLiveFlowStatus(true);
  });
  window.addEventListener('message', function(ev) {
    if (ev && ev.data && ev.data.type === 'hfbSetTheme') applyCanvasTheme(ev.data.theme);
    if (ev && ev.data && ev.data.type === 'hfbRefreshStatus' && typeof pollLiveFlowStatus === 'function') pollLiveFlowStatus();
  });
  window.addEventListener('resize', function() {
    if (CFG.embed && state.lastBounds && typeof centerFlowInViewport === 'function') centerFlowInViewport(false);
  });
  if (window.matchMedia) {
    try { window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', function() { if (!CFG.forcedTheme) applyCanvasTheme(); }); } catch (eM) {}
  }

  function apiUrl(path, query) {
    var sep = path.indexOf('?') === -1 ? '?' : '&';
    var url = CFG.apiBase + path + sep + 'access_token=' + encodeURIComponent(CFG.accessToken);
    if (query) {
      Object.keys(query).forEach(function(k) {
        if (query[k] !== null && query[k] !== undefined) {
          url += '&' + encodeURIComponent(k) + '=' + encodeURIComponent(query[k]);
        }
      });
    }
    return url;
  }

  function parseCanvasJsonResponse(r) {
    if (!r) throw new Error('Empty response');
    if (r.redirected && r.url && r.url.indexOf('/login') !== -1) {
      throw new Error('Hub Login Security session expired (/login redirect)');
    }
    var ct = String((r.headers && r.headers.get && r.headers.get('content-type')) || '').toLowerCase();
    return r.text().then(function(txt) {
      var trimmed = String(txt || '').trim();
      if (ct.indexOf('text/html') !== -1 || trimmed.indexOf('<!DOCTYPE') === 0 || trimmed.indexOf('<html') === 0) {
        throw new Error('Unexpected HTML response (HTTP ' + r.status + ')');
      }
      if (!trimmed) return { success: false, error: 'Empty response (HTTP ' + r.status + ')' };
      return JSON.parse(trimmed);
    });
  }

  function apiGet(path, query) {
    return fetch(apiUrl(path, query), { credentials: 'same-origin', cache: 'no-store' }).then(parseCanvasJsonResponse);
  }

  function apiPost(path, bodyObj) {
    var hdrs = { 'Content-Type': 'application/json' };
    if (CFG.editorKey) hdrs['X-Editor-Key'] = String(CFG.editorKey);
    return fetch(apiUrl(path), {
      method: 'POST',
      headers: hdrs,
      credentials: 'same-origin',
      body: JSON.stringify(bodyObj || {})
    }).then(parseCanvasJsonResponse);
  }

  function esc(s) {
    if (s === null || s === undefined) return '';
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function showBanner(msg, kind, autoHideMs) {
    if (!kind || kind === 'info') return;
    var el = document.getElementById('bannerBar');
    if (!el) return;
    el.className = 'hfb-banner ' + kind;
    el.innerHTML = '<span>' + esc(msg) + '</span><button class="hfb-icon-btn" onclick="this.parentElement.style.display=\\'none\\'"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>';
    el.style.display = 'flex';
    if (autoHideMs) {
      setTimeout(function() { if (el.textContent.indexOf(msg) !== -1) el.style.display = 'none'; }, autoHideMs);
    }
  }

  function setDirty(flag) {
    var el = document.getElementById('dirtyIndicator');
    if (!flag || !state.savedDoc || !state.doc) {
      state.dirty = false;
      state.cachedDiff = null;
      if (el) el.style.display = 'none';
      return;
    }
    var d = computeFlowDiff();
    state.cachedDiff = d;
    state.dirty = Boolean(d.hasAnyChange);
    if (el) {
      if (state.dirty) {
        var n = Math.max(d.totalChanges, 1);
        el.innerHTML = '<i class="fa-regular fa-code-compare"></i> <span>' + n + ' unsaved change' + (n === 1 ? '' : 's') + ' &middot; Review</span>';
        el.style.display = 'inline-flex';
      } else {
        el.style.display = 'none';
      }
    }
  }

''' + "\n" + '''
  var KIND_LABELS = { trigger: 'Trigger', decision: 'Condition Branch', wait: 'Wait', action: 'Action', merge: 'Merge' };
  var TRIGGER_TYPE_LABELS = {
    acceleration: 'Acceleration Sensor', alarm: 'Alarm / Siren', battery: 'Battery Level', button: 'Button',
    carbonDioxide: 'Carbon Dioxide (CO2)', carbonMonoxide: 'Carbon Monoxide Detector', contact: 'Contact Sensor',
    customAttribute: 'Custom Device Attribute', deviceHealth: 'Device Health / Offline', door: 'Garage Door / Door',
    energy: 'Energy Meter', gas: 'Gas Detector', hsmAlert: 'HSM Alert', hsmStatus: 'HSM Status', humidity: 'Humidity',
    illuminance: 'Illuminance (Lux)', level: 'Dimmer Level', lock: 'Lock / Lock Code',
    motion: 'Motion Sensor', periodic: 'Periodic / Cron Schedule', position: 'Shade Position', power: 'Power Meter',
    presence: 'Presence Sensor', shock: 'Shock Sensor', smoke: 'Smoke Detector',
    sound: 'Sound Sensor', sunriseSunset: 'Sunrise / Sunset', switch: 'Switch',
    systemMode: 'System Mode', systemStart: 'System Start (Hub Reboot)', tamper: 'Tamper Sensor', temperature: 'Temperature', thermostatMode: 'Thermostat Mode',
    thermostatOperatingState: 'Thermostat Operating State', timeOfDay: 'Time of Day',
    valve: 'Valve', variable: 'Global Variable', water: 'Water / Leak Sensor', windowShade: 'Window Shade'
  };
  var CONDITION_TYPE_LABELS = {
    acceleration: 'Acceleration Sensor', alarm: 'Alarm / Siren', battery: 'Battery Level', button: 'Button Event',
    carbonDioxide: 'Carbon Dioxide (CO2)', carbonMonoxide: 'Carbon Monoxide Detector', contact: 'Contact Sensor',
    customAttribute: 'Custom Device Attribute', daysOfWeek: 'Days of Week',
    deviceActivity: 'Device Activity / Stale Check', door: 'Garage Door / Door', energy: 'Energy Meter', gas: 'Gas Detector', hsmAlert: 'HSM Alert', hsmStatus: 'HSM Status',
    humidity: 'Humidity', illuminance: 'Illuminance (Lux)', level: 'Dimmer Level',
    lock: 'Lock / Lock Code', motion: 'Motion Sensor', position: 'Shade Position',
    power: 'Power Meter', presence: 'Presence Sensor', shock: 'Shock Sensor',
    smoke: 'Smoke Detector', sound: 'Sound Sensor', switch: 'Switch',
    systemMode: 'System Mode', tamper: 'Tamper Sensor', temperature: 'Temperature', thermostatMode: 'Thermostat Mode',
    thermostatOperatingState: 'Thermostat Operating State', timeBetween: 'Time Between',
    valve: 'Valve', variable: 'Variable (Local / Global)', water: 'Water / Leak Sensor', windowShade: 'Window Shade'
  };
  var WAIT_TYPE_LABELS = { waitForConditions: 'Wait for Conditions', waitForEvent: 'Wait for Event', waitUntilTime: 'Wait Until Time', delay: 'Fixed Delay' };
  var ACTION_TYPE_LABELS = {
    adjustColorTemperature: 'Adjust Color Temperature (±K)',
    adjustLevel: 'Adjust Dimmer Level (±)',
    appendToFile: 'Append to Local File',
    cancelPendingWaits: 'Cancel Pending Waits', captureDevices: 'Capture Device State',
    closeShade: 'Close Shade', controlGarageDoor: 'Control Garage Door',
    controlPlayer: 'Control Media Player', controlSiren: 'Control Alarm / Siren', controlThermostat: 'Control Thermostat',
    controlValve: 'Control Valve', customCommand: 'Run Custom Device Command', httpRequest: 'Send HTTP Request',
    lock: 'Lock', logMessage: 'Write to Hubitat Logs', mirrorDevices: 'Mirror / Sync Devices', openShade: 'Open Shade',
    pingHost: 'ICMP Ping Host / IP',
    playChime: 'Play Chime / Tone', pushButton: 'Push / Hold Button',
    repeatAction: 'Repeat Action', restoreDevices: 'Restore Device State',
    runFlow: 'Run / Control Flow', sendNotification: 'Send Notification',
    setCircadianCT: 'Set Circadian Solar CT',
    setColor: 'Set RGB Color', setColorTemperature: 'Set Color Temperature',
    setFanSpeed: 'Set Fan Speed', setHsm: 'Set HSM Arm State',
    setLevel: 'Set Dimmer Level', setLightEffect: 'Set Light Effect', setMode: 'Set System Mode',
    setModeLighting: 'Set Lighting by Mode',
    setShadePosition: 'Set Shade Position', setVariable: 'Set Variable (Local / Global)',
    setVolume: 'Set Speaker Volume / Mute',
    speak: 'Speak Message (TTS)', startLevelChange: 'Start Dimmer Level Change',
    stopLevelChange: 'Stop Dimmer Level Change', syncThermostatSensors: 'Sync Thermostat from Remote Sensors', toggle: 'Toggle Switch',
    turnOff: 'Turn Off', turnOn: 'Turn On', unlock: 'Unlock'
  };
  var DECISION_TYPE_LABELS = { ifElse: 'IF / ELSE Branch' };
  var RETRIGGER_LABELS = { restart: 'Restart', ignore: 'Ignore Re-Triggers', parallel: 'Parallel' };
  var GROUP_OP_LABELS = { all: 'All True', any: 'Any True' };
  var TIME_REF_LABELS = { clock: 'Clock Time', sunrise: 'Sunrise', sunset: 'Sunset', variable: 'DateTime Hub Variable' };
  var STATE_VALUE_LABELS = {
    active: 'Active', inactive: 'Inactive', open: 'Open', closed: 'Closed', opening: 'Opening', closing: 'Closing',
    'partially open': 'Partially Open', on: 'On', off: 'Off', wet: 'Wet', dry: 'Dry',
    present: 'Present', 'not present': 'Not Present', locked: 'Locked', unlocked: 'Unlocked',
    detected: 'Detected', clear: 'Clear', tested: 'Tested', 'not detected': 'Not Detected',
    pushed: 'Pushed', held: 'Held', doubleTapped: 'Double Tapped', released: 'Released',
    any: 'Any Change', changes: 'Changes',
    armedAway: 'Armed Away', armedHome: 'Armed Home', armedNight: 'Armed Night',
    disarmed: 'Disarmed', allDisarmed: 'All Disarmed', armingAway: 'Arming Away', armingHome: 'Arming Home', armingNight: 'Arming Night',
    intrusion: 'Intrusion', 'intrusion-home': 'Intrusion (Home)', 'intrusion-night': 'Intrusion (Night)',
    armAway: 'Arm Away', armHome: 'Arm Home', armNight: 'Arm Night', disarm: 'Disarm', disarmAll: 'Disarm All',
    armRules: 'Arm Rules', disarmRules: 'Disarm Rules', cancelAlerts: 'Cancel Alerts',
    heating: 'Heating', cooling: 'Cooling', idle: 'Idle', 'fan only': 'Fan Only'
  };
  var HSM_STATUS_OPTIONS = ['any', 'allDisarmed', 'armedAway', 'armedHome', 'armedNight', 'disarmed'];
  var HSM_ALERT_OPTIONS = ['any', 'arming', 'cancel', 'intrusion', 'intrusion-home', 'intrusion-night', 'smoke', 'water'];
  var HSM_OPERATION_OPTIONS = ['armAway', 'armHome', 'armNight', 'armRules', 'cancelAlerts', 'disarm', 'disarmAll', 'disarmRules'];
  var NUMERIC_TYPES_LIST = ['battery', 'carbonDioxide', 'energy', 'humidity', 'illuminance', 'level', 'position', 'power', 'temperature'];
  var OP_SYMBOL_MAP = { lt: '<', lte: '<=', gt: '>', gte: '>=', eq: '==', neq: '!=', contains: 'contains', changes: 'changes' };
  var OP_SELECT_OPTIONS = [
    ['lt', '< (Less than)'], ['lte', '<= (Less than or equal)'], ['eq', '== (Equal to)'],
    ['neq', '!= (Not equal to)'], ['gte', '>= (Greater than or equal)'], ['gt', '> (Greater than)'],
    ['changes', 'Changes (Any new reading)']
  ];
  var VAR_OP_SELECT_OPTIONS = [
    ['eq', '== (Equal to)'], ['neq', '!= (Not equal to)'], ['lt', '< (Less than)'],
    ['lte', '<= (Less than or equal)'], ['gte', '>= (Greater than or equal)'], ['gt', '> (Greater than)'],
    ['contains', 'Contains text']
  ];
  var COMMON_DEVICE_ATTRS = [
    'acceleration', 'battery', 'carbonMonoxide', 'colorTemperature', 'contact', 'coolingSetpoint',
    'door', 'energy', 'heatingSetpoint', 'hue', 'humidity', 'illuminance', 'level', 'lock',
    'motion', 'position', 'power', 'presence', 'saturation', 'shock', 'smoke', 'sound',
    'speed', 'switch', 'temperature', 'thermostatMode', 'thermostatOperatingState',
    'valve', 'volume', 'water', 'windowShade'
  ];

  function getDocLocalVars() {
    var raw = (state.doc && Array.isArray(state.doc.localVariables)) ? state.doc.localVariables : [];
    return sortByAlphaLabel(raw, function(v) { return v && v.name ? v.name : ''; });
  }

  function getSortedHubVars() {
    return sortByAlphaLabel(state.hubVariables || [], function(v) { return v && v.name ? v.name : ''; });
  }

  function getEffectiveCurMode() {
    if (state.simSession && state.simSession.active && state.simSession.sandbox && state.simSession.sandbox.mode) {
      return state.simSession.sandbox.mode;
    }
    return state.curMode;
  }

  function getEffectiveHsmStatus() {
    if (state.simSession && state.simSession.active && state.simSession.sandbox && state.simSession.sandbox.hsmStatus) {
      return state.simSession.sandbox.hsmStatus;
    }
    return state.hsmStatus;
  }

  function getVarLiveValue(scope, name) {
    if (!name) return undefined;
    var sc = String(scope || 'local').toLowerCase() === 'global' ? 'global' : 'local';
    if (state.simSession && state.simSession.active && state.simSession.sandbox) {
      var bag = sc === 'global' ? state.simSession.sandbox.globalVars : state.simSession.sandbox.localVars;
      if (bag && bag[name] !== undefined) return bag[name];
    }
    if (sc === 'local') {
      if (state.localVariableValues && state.localVariableValues[name] !== undefined) return state.localVariableValues[name];
      var def = getDocLocalVars().find(function(x) { return String(x.name || '').toLowerCase() === String(name).toLowerCase(); });
      return def ? def.initialValue : undefined;
    }
    var hv = (state.hubVariables || []).find(function(x) { return String(x.name || '').toLowerCase() === String(name).toLowerCase(); });
    return hv ? hv.value : undefined;
  }

  function formatVarLiveParen(scope, name) {
    if (!state.showLiveValues || state.suppressLiveInDiff || !name) return '';
    var v = getVarLiveValue(scope, name);
    if (v === undefined || v === null) return '';
    return ' <span class="hfb-dev-val">(= ' + esc(String(v)) + ')</span>';
  }

  function formatVarRefInline(refStr) {
    if (!refStr) return '';
    var s = String(refStr);
    if (s.indexOf('global:') === 0) {
      var gn = s.substring(7);
      return 'GlobalVar ' + esc(gn) + formatVarLiveParen('global', gn);
    }
    if (s.indexOf('local:') === 0) {
      var ln = s.substring(6);
      return 'LocalVar ' + esc(ln) + formatVarLiveParen('local', ln);
    }
    return esc(s);
  }

  function renderNumberVarRefSelectHtml(elId, curRef) {
    var cur = curRef || '';
    var lVars = getDocLocalVars().filter(function(v) { return (v.type || 'string') === 'number'; });
    var hVars = getSortedHubVars().filter(function(v) { return (v.type || 'string') === 'number'; });
    var opts = ['<option value="">-- Constant Value --</option>'];
    lVars.forEach(function(v) {
      var val = 'local:' + v.name;
      opts.push('<option value="' + esc(val) + '"' + (cur === val ? ' selected' : '') + '>Local: ' + esc(v.name) + '</option>');
    });
    hVars.forEach(function(v) {
      var val2 = 'global:' + v.name;
      opts.push('<option value="' + esc(val2) + '"' + (cur === val2 ? ' selected' : '') + '>Global: ' + esc(v.name) + '</option>');
    });
    return '<select id="' + esc(elId) + '" class="hfb-input">' + opts.join('') + '</select>';
  }
  var ISO_DAYS = [[1, 'Monday'], [2, 'Tuesday'], [3, 'Wednesday'], [4, 'Thursday'], [5, 'Friday'], [6, 'Saturday'], [7, 'Sunday']];

  function sortByAlphaLabel(arr, labelFn) {
    return arr.slice().sort(function(a, b) {
      return String(labelFn(a) || '').localeCompare(String(labelFn(b) || ''), 'da', { numeric: true, sensitivity: 'base' });
    });
  }

  function syncCanvasDisabledTipBtn(btn, isDis, tipText) {
    if (!btn) return;
    var d = Boolean(isDis);
    btn.disabled = d;
    var wrap = btn.parentElement && btn.parentElement.classList && btn.parentElement.classList.contains('hfb-disabled-tip-wrap') ? btn.parentElement : null;
    var tip = String(tipText || '');
    if (wrap) {
      wrap.classList.toggle('is-disabled-wrap', d);
      if (d && tip) { wrap.setAttribute('title', tip); btn.removeAttribute('title'); }
      else { wrap.removeAttribute('title'); if (tip) btn.setAttribute('title', tip); else btn.removeAttribute('title'); }
    } else if (tip) {
      btn.setAttribute('title', tip);
    } else {
      btn.removeAttribute('title');
    }
  }

  function initCanvasPrimeSwitches(rootEl) {
    var root = rootEl || document;
    var chkDesc = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'checked');
    root.querySelectorAll('input[type="checkbox"]').forEach(function(cb) {
      if (cb.getAttribute('data-pv-skip') === '1') return;
      var existingSw = cb.closest ? cb.closest('.p-inputswitch') : null;
      if (existingSw) {
        if (cb._pvSyncSwitch) cb._pvSyncSwitch();
        return;
      }
      var isChecked = Boolean(cb.checked);
      var isDisabled = Boolean(cb.disabled);
      var pvSwitch = document.createElement('div');
      pvSwitch.className = 'p-inputswitch p-component p-inputswitch-fixed-width' + (isChecked ? ' p-highlight' : '') + (isDisabled ? ' p-disabled' : '');
      pvSwitch.setAttribute('data-pc-name', 'inputswitch');
      pvSwitch.setAttribute('data-pc-section', 'root');
      pvSwitch.setAttribute('data-p-highlight', isChecked ? 'true' : 'false');
      pvSwitch.setAttribute('data-p-disabled', isDisabled ? 'true' : 'false');
      pvSwitch.style.position = 'relative';
      cb.classList.add('p-inputswitch-input');
      cb.setAttribute('role', 'switch');
      cb.setAttribute('aria-checked', isChecked ? 'true' : 'false');
      var slider = document.createElement('span');
      slider.className = 'p-inputswitch-slider';
      slider.setAttribute('data-pc-section', 'slider');
      if (cb.parentNode) {
        cb.parentNode.insertBefore(pvSwitch, cb);
        pvSwitch.appendChild(cb);
        pvSwitch.appendChild(slider);
      }
      function syncSwitch() {
        var c = chkDesc && chkDesc.get ? Boolean(chkDesc.get.call(cb)) : Boolean(cb.checked);
        var d = Boolean(cb.disabled);
        pvSwitch.classList.toggle('p-highlight', c);
        pvSwitch.classList.toggle('p-disabled', d);
        pvSwitch.setAttribute('data-p-highlight', c ? 'true' : 'false');
        pvSwitch.setAttribute('data-p-disabled', d ? 'true' : 'false');
        cb.setAttribute('aria-checked', c ? 'true' : 'false');
      }
      cb._pvSyncSwitch = syncSwitch;
      pvSwitch._pvSyncState = syncSwitch;
      if (chkDesc && chkDesc.set && chkDesc.get && !cb._pvCheckedHooked) {
        cb._pvCheckedHooked = true;
        try {
          Object.defineProperty(cb, 'checked', {
            get: function() { return chkDesc.get.call(this); },
            set: function(v) { chkDesc.set.call(this, v); syncSwitch(); },
            configurable: true
          });
        } catch (eDef) {}
      }
      cb.addEventListener('change', syncSwitch);
      cb.addEventListener('click', function() { setTimeout(syncSwitch, 0); });
      syncSwitch();
    });
  }

  function cleanupCanvasPrimeDropdowns(rootEl) {
    if (!rootEl) return;
    rootEl.querySelectorAll('.p-dropdown.hfb-pv-dropdown').forEach(function(dd) {
      if (dd._pvPanel && dd._pvPanel.parentNode) dd._pvPanel.parentNode.removeChild(dd._pvPanel);
    });
  }
''' + "\n" + '''
  function initCanvasPrimeDropdowns(rootEl) {
    var root = rootEl || document;
    document.querySelectorAll('.p-dropdown-panel').forEach(function(p) {
      if (p._pvOwnerSelect && !document.body.contains(p._pvOwnerSelect) && p.parentNode) p.parentNode.removeChild(p);
    });
    if (!window._hfbDropdownOutsideBound) {
      window._hfbDropdownOutsideBound = true;
      document.addEventListener('click', function(e) {
        document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
          if (!dd.contains(e.target) && (!dd._pvPanel || !dd._pvPanel.contains(e.target))) {
            if (dd._pvClose) dd._pvClose();
          }
        });
      }, true);
      document.addEventListener('keydown', function(e) {
        var k = e && (e.key || e.code || '');
        if (k === 'Escape' || k === 'Esc' || (e && e.keyCode === 27)) {
          var openDds = document.querySelectorAll('.p-dropdown.p-overlay-open');
          if (openDds.length > 0) {
            e.preventDefault();
            e.stopPropagation();
            openDds.forEach(function(dd) { if (dd._pvClose) dd._pvClose(); });
          }
        }
      }, true);
      window.addEventListener('resize', function() {
        document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
          if (dd._pvPosition) dd._pvPosition();
        });
      });
      window.addEventListener('scroll', function(e) {
        document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
          if (dd._pvPanel && e && e.target && dd._pvPanel.contains(e.target)) return;
          if (dd._pvPosition) dd._pvPosition();
        });
      }, true);
    }
    root.querySelectorAll('select').forEach(function(sel) {
      if (sel.multiple) return;
      if (sel._pvDropdown) { if (sel._pvSync) sel._pvSync(); return; }
      var isSimOrCell = sel.classList.contains('hfb-sim-input') || sel.classList.contains('hfb-input-cell') || Boolean(sel.closest && sel.closest('.hfb-compact-grid, .hfb-sim-main, .hfb-var-cell, .hfb-sg-hdr'));
      var isCompact = !isSimOrCell && sel.classList.contains('hfb-input-compact');
      var rawStyleW = (sel.style && sel.style.width) ? String(sel.style.width).trim() : '';
      var hasCustomW = Boolean(rawStyleW && rawStyleW !== '100%');
      var dd = document.createElement('div');
      dd.className = 'p-dropdown p-component p-inputwrapper p-inputwrapper-filled hfb-pv-dropdown' + (isSimOrCell ? ' is-cell' : (isCompact ? ' is-compact' : '')) + (hasCustomW ? '' : ' w-full');
      dd.setAttribute('data-pc-name', 'dropdown');
      dd.setAttribute('data-pc-section', 'root');
      if (hasCustomW) {
        dd.style.width = rawStyleW;
        if (rawStyleW === 'auto') dd.style.minWidth = '154px';
      }
      var labelSpan = document.createElement('span');
      labelSpan.className = 'p-dropdown-label p-inputtext';
      labelSpan.setAttribute('tabindex', '0');
      labelSpan.setAttribute('role', 'combobox');
      labelSpan.setAttribute('aria-haspopup', 'listbox');
      labelSpan.setAttribute('aria-expanded', 'false');
      labelSpan.setAttribute('data-pc-section', 'input');
      var ariaLbl = sel.getAttribute('aria-label');
      if (ariaLbl) labelSpan.setAttribute('aria-label', ariaLbl);
      var triggerDiv = document.createElement('div');
      triggerDiv.className = 'p-dropdown-trigger';
      triggerDiv.setAttribute('data-pc-section', 'trigger');
      triggerDiv.innerHTML = '<svg width="14" height="14" viewBox="0 0 14 14" fill="none" xmlns="http://www.w3.org/2000/svg" class="p-icon p-dropdown-trigger-icon" aria-hidden="true" data-pc-section="dropdownicon"><path d="M7.01744 10.398C6.91269 10.3985 6.8089 10.378 6.71215 10.3379C6.61541 10.2977 6.52766 10.2386 6.45405 10.1641L1.13907 4.84913C1.03306 4.69404 0.985221 4.5065 1.00399 4.31958C1.02276 4.13266 1.10693 3.95838 1.24166 3.82747C1.37639 3.69655 1.55301 3.61742 1.74039 3.60402C1.92777 3.59062 2.11386 3.64382 2.26584 3.75424L7.01744 8.47394L11.769 3.75424C11.9189 3.65709 12.097 3.61306 12.2748 3.62921C12.4527 3.64535 12.6199 3.72073 12.7498 3.84328C12.8797 3.96582 12.9647 4.12842 12.9912 4.30502C13.0177 4.48162 12.9841 4.662 12.8958 4.81724L7.58083 10.1322C7.50996 10.2125 7.42344 10.2775 7.32656 10.3232C7.22968 10.3689 7.12449 10.3944 7.01744 10.398Z" fill="currentColor"></path></svg>';
      dd.appendChild(labelSpan);
      dd.appendChild(triggerDiv);
      var panel = document.createElement('div');
      panel.className = 'p-dropdown-panel p-component';
      panel.setAttribute('data-pc-section', 'panel');
      panel.style.display = 'none';
      panel.style.position = 'fixed';
      panel.style.zIndex = '100005';
      panel._pvOwnerSelect = sel;
      var itemsWrapper = document.createElement('div');
      itemsWrapper.className = 'p-dropdown-items-wrapper';
      itemsWrapper.setAttribute('data-pc-section', 'wrapper');
      itemsWrapper.style.maxHeight = '240px';
      itemsWrapper.style.overflowY = 'auto';
      var ul = document.createElement('ul');
      ul.className = 'p-dropdown-items';
      ul.setAttribute('role', 'listbox');
      ul.setAttribute('data-pc-section', 'list');
      itemsWrapper.appendChild(ul);
      panel.appendChild(itemsWrapper);
      document.body.appendChild(panel);
      sel.classList.add('p-hidden-accessible');
      sel.style.display = 'none';
      sel.parentNode.insertBefore(dd, sel.nextSibling);
      sel._pvDropdown = dd;
      dd._pvPanel = panel;

      function syncFromSelect() {
        var opt = sel.options[sel.selectedIndex] || sel.options[0];
        labelSpan.textContent = opt ? opt.textContent : '';
        dd.classList.toggle('p-disabled', Boolean(sel.disabled));
        dd.setAttribute('data-p-disabled', sel.disabled ? 'true' : 'false');
        if (dd.classList.contains('p-overlay-open')) rebuildItems();
      }
      function rebuildItems() {
        ul.innerHTML = '';
        Array.prototype.forEach.call(sel.options, function(opt, idx) {
          var li = document.createElement('li');
          var isSel = (idx === sel.selectedIndex);
          li.className = 'p-dropdown-item' + (isSel ? ' p-highlight' : '') + (opt.disabled ? ' p-disabled' : '');
          li.setAttribute('role', 'option');
          li.setAttribute('aria-label', opt.textContent);
          li.setAttribute('aria-selected', isSel ? 'true' : 'false');
          li.setAttribute('data-p-highlight', isSel ? 'true' : 'false');
          li.setAttribute('data-p-focused', 'false');
          li.setAttribute('data-p-disabled', opt.disabled ? 'true' : 'false');
          li.setAttribute('data-pc-section', 'item');
          li.textContent = opt.textContent;
          li.addEventListener('mousedown', function(e) { e.preventDefault(); });
          li.addEventListener('click', function(e) {
            e.preventDefault();
            e.stopPropagation();
            if (opt.disabled) return;
            var changed = (sel.selectedIndex !== idx || sel.value !== opt.value);
            closePanel();
            if (changed) {
              sel.selectedIndex = idx;
              sel.value = opt.value;
              syncFromSelect();
              sel.dispatchEvent(new Event('change', { bubbles: true }));
            } else {
              syncFromSelect();
            }
          });
          ul.appendChild(li);
        });
      }
      function positionPanel() {
        var rect = dd.getBoundingClientRect();
        var maxPanelW = Math.max(220, window.innerWidth - 24);
        panel.style.minWidth = Math.min(rect.width, maxPanelW) + 'px';
        panel.style.maxWidth = maxPanelW + 'px';
        var panelW = panel.offsetWidth || Math.max(rect.width, 220);
        var spaceBelow = window.innerHeight - rect.bottom - 12;
        var spaceAbove = rect.top - 12;
        var leftPos = Math.min(rect.left, Math.max(12, window.innerWidth - panelW - 12));
        panel.style.left = leftPos + 'px';
        if (spaceBelow < 180 && spaceAbove > spaceBelow) {
          panel.style.top = 'auto';
          panel.style.bottom = (window.innerHeight - rect.top + 4) + 'px';
        } else {
          panel.style.bottom = 'auto';
          panel.style.top = (rect.bottom + 4) + 'px';
        }
      }
''' + "\n" + '''
      function openPanel() {
        if (sel.disabled) return;
        document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(other) {
          if (other !== dd && other._pvClose) other._pvClose();
        });
        rebuildItems();
        panel.style.display = 'block';
        dd.classList.add('p-focus', 'p-overlay-open');
        labelSpan.setAttribute('aria-expanded', 'true');
        positionPanel();
        var activeLi = ul.querySelector('.p-dropdown-item.p-highlight');
        if (activeLi && activeLi.scrollIntoView) activeLi.scrollIntoView({ block: 'nearest' });
      }
      function closePanel() {
        panel.style.display = 'none';
        dd.classList.remove('p-focus', 'p-overlay-open');
        labelSpan.setAttribute('aria-expanded', 'false');
      }
      dd._pvClose = closePanel;
      dd._pvPosition = positionPanel;
      sel._pvSync = syncFromSelect;
      dd.addEventListener('click', function(e) {
        e.preventDefault();
        e.stopPropagation();
        if (dd.classList.contains('p-overlay-open')) closePanel();
        else openPanel();
      });
      labelSpan.addEventListener('keydown', function(e) {
        if (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown') {
          e.preventDefault();
          if (!dd.classList.contains('p-overlay-open')) openPanel();
        } else if (e.key === 'Escape') {
          closePanel();
        }
      });
      sel.addEventListener('change', syncFromSelect);
      if (window.MutationObserver) {
        var mo = new MutationObserver(function() { syncFromSelect(); });
        mo.observe(sel, { childList: true, subtree: true, attributes: true });
      }
      var valDesc = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, 'value');
      if (valDesc && valDesc.set && valDesc.get) {
        Object.defineProperty(sel, 'value', {
          get: function() { return valDesc.get.call(this); },
          set: function(v) { valDesc.set.call(this, v); syncFromSelect(); },
          configurable: true
        });
      }
      syncFromSelect();
    });
  }

  function humanizeCamel(s) {
    if (!s) return '';
    var str = String(s).replace(/([a-z0-9])([A-Z])/g, '$1 $2').replace(/[_-]+/g, ' ').trim();
    return str.charAt(0).toUpperCase() + str.slice(1);
  }
  function kindLabel(k) { return KIND_LABELS[k] || humanizeCamel(k); }
  function kindIconClass(k) {
    if (k === 'req' || k === '__req__') return 'fa-regular fa-shield-halved';
    if (k === 'trigger') return 'fa-regular fa-bolt';
    if (k === 'decision') return 'fa-regular fa-code-branch';
    if (k === 'wait') return 'fa-regular fa-hourglass-half';
    if (k === 'action') return 'fa-regular fa-play';
    if (k === 'merge') return 'fa-regular fa-diagram-project';
    return 'fa-regular fa-sliders';
  }
  function nodeIconClass(kind, type) {
    if (kind === 'req' || kind === '__req__') return 'fa-regular fa-shield-halved';
    if (kind === 'trigger') {
      if (type === 'timeOfDay' || type === 'sunriseSunset' || type === 'periodic') return 'fa-regular fa-clock';
      if (type === 'systemStart') return 'fa-regular fa-power-off';
      if (type === 'hsmStatus' || type === 'hsmAlert') return 'fa-regular fa-shield-halved';
      if (type === 'variable') return 'fa-regular fa-brackets-curly';
      if (type === 'deviceHealth') return 'fa-regular fa-heart-pulse';
      if (type === 'customAttribute') return 'fa-regular fa-sliders';
      return 'fa-regular fa-bolt';
    }
    if (kind === 'decision') return 'fa-regular fa-code-branch';
    if (kind === 'wait') {
      if (type === 'delay') return 'fa-regular fa-stopwatch';
      if (type === 'waitUntilTime') return 'fa-regular fa-clock';
      if (type === 'waitForEvent') return 'fa-regular fa-bolt';
      return 'fa-regular fa-hourglass-half';
    }
    if (kind === 'action') {
      if (type === 'turnOn' || type === 'turnOff' || type === 'toggle') return 'fa-regular fa-power-off';
      if (type === 'setLevel' || type === 'adjustLevel' || type === 'startLevelChange' || type === 'stopLevelChange' || type === 'setLightEffect') return 'fa-regular fa-lightbulb';
      if (type === 'setColor' || type === 'setColorTemperature' || type === 'adjustColorTemperature' || type === 'setModeLighting') return 'fa-regular fa-palette';
      if (type === 'setCircadianCT') return 'fa-regular fa-sun-bright';
      if (type === 'captureDevices') return 'fa-regular fa-camera';
      if (type === 'restoreDevices') return 'fa-regular fa-rotate-left';
      if (type === 'controlSiren') return 'fa-regular fa-bell-on';
      if (type === 'controlGarageDoor') return 'fa-regular fa-warehouse';
      if (type === 'controlValve') return 'fa-regular fa-faucet-drip';
      if (type === 'playChime' || type === 'controlPlayer') return 'fa-regular fa-music';
      if (type === 'lock') return 'fa-regular fa-lock';
      if (type === 'unlock') return 'fa-regular fa-lock-open';
      if (type === 'openShade' || type === 'closeShade' || type === 'setShadePosition') return 'fa-regular fa-sliders';
      if (type === 'setFanSpeed') return 'fa-regular fa-fan';
      if (type === 'pushButton') return 'fa-regular fa-bolt';
      if (type === 'setMode') return 'fa-regular fa-house-night';
      if (type === 'pingHost') return 'fa-regular fa-network-wired';
      if (type === 'sendNotification') return 'fa-regular fa-bell';
      if (type === 'speak' || type === 'setVolume') return 'fa-regular fa-volume-high';
      if (type === 'setVariable') return 'fa-regular fa-brackets-curly';
      if (type === 'setHsm') return 'fa-regular fa-shield-halved';
      if (type === 'repeatAction') return 'fa-regular fa-arrows-rotate';
      if (type === 'runFlow' || type === 'cancelPendingWaits') return 'fa-regular fa-diagram-project';
      if (type === 'appendToFile') return 'fa-regular fa-file-lines';
      if (type === 'mirrorDevices') return 'fa-regular fa-clone';
      if (type === 'controlThermostat' || type === 'syncThermostatSensors') return 'fa-regular fa-temperature-half';
      if (type === 'httpRequest') return 'fa-regular fa-file-code';
      if (type === 'logMessage') return 'fa-regular fa-list-timeline';
      if (type === 'customCommand') return 'fa-regular fa-code';
      return 'fa-regular fa-play';
    }
    return kindIconClass(kind);
  }
  function triggerTypeLabel(t) { return TRIGGER_TYPE_LABELS[t] || humanizeCamel(t); }
  function conditionTypeLabel(t) { return CONDITION_TYPE_LABELS[t] || humanizeCamel(t); }
  function waitTypeLabel(t) { return WAIT_TYPE_LABELS[t] || humanizeCamel(t); }
  function actionTypeLabel(t) { return ACTION_TYPE_LABELS[t] || humanizeCamel(t); }
  function nodeTypeLabel(kind, type) {
    if (kind === 'trigger') return triggerTypeLabel(type);
    if (kind === 'wait') return waitTypeLabel(type);
    if (kind === 'action') return actionTypeLabel(type);
    if (kind === 'decision') return DECISION_TYPE_LABELS[type] || 'IF / ELSE Branch';
    return humanizeCamel(type);
  }
  function stateValueLabel(v) { return STATE_VALUE_LABELS[v] || humanizeCamel(v); }
  function timeRefLabel(r) { return TIME_REF_LABELS[r] || humanizeCamel(r); }

  function formatClockForHub(rawHHmm) {
    if (!rawHHmm || typeof rawHHmm !== 'string') return rawHHmm || '';
    var m = rawHHmm.trim().match(/^([0-9]{1,2}):([0-9]{2})/);
    if (!m) return rawHHmm;
    var hh = parseInt(m[1], 10);
    var mm = m[2];
    if (String(state.hubTimeFormat) === '12') {
      var sfx = hh >= 12 ? ' PM' : ' AM';
      var h12 = hh % 12;
      if (h12 === 0) h12 = 12;
      return h12 + ':' + mm + sfx;
    }
    return (hh < 10 ? '0' : '') + hh + ':' + mm;
  }

  function formatDateTimeForHub(epochMs) {
    if (!epochMs) return '--';
    var d = new Date(Number(epochMs));
    if (isNaN(d.getTime())) return '--';
    var use12 = (String(state.hubTimeFormat) === '12');
    var opts = { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: use12 };
    if (state.hubTimeZone) opts.timeZone = state.hubTimeZone;
    try {
      return d.toLocaleString(undefined, opts);
    } catch (eDt) {
      delete opts.timeZone;
      try { return d.toLocaleString(undefined, opts); } catch (eDt2) { return d.toLocaleString(); }
    }
  }

  function calcSolarPointHHmm(refType, offsetMin) {
    if (refType !== 'sunrise' && refType !== 'sunset') return '';
    var anchorHHmm = (refType === 'sunrise') ? state.sunriseHHmm : state.sunsetHHmm;
    if (!anchorHHmm || typeof anchorHHmm !== 'string') return '';
    var m = anchorHHmm.match(/^([0-9]{1,2}):([0-9]{2})/);
    if (!m) return '';
    var baseTotal = parseInt(m[1], 10) * 60 + parseInt(m[2], 10);
    var shifted = (baseTotal + Math.round(Number(offsetMin || 0))) % 1440;
    if (shifted < 0) shifted += 1440;
    var hh = Math.floor(shifted / 60);
    var mm = shifted % 60;
    var hhmm24 = (hh < 10 ? '0' : '') + hh + ':' + (mm < 10 ? '0' : '') + mm;
    return formatClockForHub(hhmm24);
  }

  function timeRefOptionLabel(r) {
    var base = timeRefLabel(r);
    if (r === 'sunrise' || r === 'sunset') {
      var hhmm = calcSolarPointHHmm(r, 0);
      if (hhmm) return base + ' (' + hhmm + ')';
    }
    return base;
  }
  function opSymbol(op) { return OP_SYMBOL_MAP[op] || op || '<='; }

  function devLabel(id) {
    var d = state.deviceMap[String(id)];
    return d ? d.name : ('Device #' + id);
  }

  function modeLabel(mIdOrName) {
    var s = String(mIdOrName);
    var found = (state.modes || []).find(function(m) { return String(m.id) === s || String(m.name) === s; });
    return found ? found.name : s;
  }

  function dayLabel(dNum) {
    var n = Number(dNum);
    var found = ISO_DAYS.find(function(p) { return p[0] === n; });
    return found ? found[1] : String(dNum);
  }

  function formatTimePointVerbose(refType, clockStr, offsetMin) {
    var rt = refType || 'clock';
    if (rt === 'clock') return formatClockForHub(clockStr || '00:00');
    var base = timeRefLabel(rt);
    var off = Number(offsetMin || 0);
    var label = !off ? base : (base + (off > 0 ? (' +' + off + 'm') : (' ' + off + 'm')));
    if (!state.suppressLiveInDiff && (rt === 'sunrise' || rt === 'sunset')) {
      var resolvedHHmm = calcSolarPointHHmm(rt, off);
      if (resolvedHHmm) label += ' (' + resolvedHHmm + ')';
    }
    return label;
  }

  function formatDurationVerbose(totalSeconds) {
    var sec = Math.max(Math.round(Number(totalSeconds || 0)), 0);
    if (sec <= 0) return '0s';
    var h = Math.floor(sec / 3600);
    var m = Math.floor((sec % 3600) / 60);
    var s = sec % 60;
    var parts = [];
    if (h > 0) parts.push(h + 'h');
    if (m > 0) parts.push(m + 'm');
    if (s > 0 || parts.length === 0) parts.push(s + 's');
    return parts.join(' ');
  }

  function portDisplayLabel(fromNode, portName) {
    var p = portName || 'next';
    if (p === 'else') return 'ELSE';
    if (p === 'loop') return 'LOOP';
    if (p === 'timeout') return 'Timeout';
    if (fromNode && fromNode.kind === 'decision') {
      var brs = (fromNode.config && fromNode.config.branches) ? fromNode.config.branches : [];
      var idx = brs.findIndex(function(b, i) { return (b.port || ('b' + i)) === p; });
      if (idx !== -1) {
        return brs[idx].label || (idx === 0 ? 'IF' : ('ELSE-IF #' + idx));
      }
    }
    return p === 'next' ? 'Next' : humanizeCamel(p);
  }

  function resolveDeviceButtonCount(deviceIds) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds !== undefined && deviceIds !== null && deviceIds !== '' ? [deviceIds] : []);
    var maxFound = 0;
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      var nb = d && d.attributes ? Number(d.attributes.numberOfButtons || 0) : 0;
      if (isFinite(nb) && nb >= 1) {
        var whole = Math.round(nb);
        if (whole > maxFound) maxFound = whole;
      }
    });
    return maxFound;
  }

  function renderButtonNumberSelectHtml(elAttrHtml, deviceIds, currentVal, allowAny) {
    var detected = resolveDeviceButtonCount(deviceIds);
    var rawNum = Number(currentVal);
    var curNum = (isFinite(rawNum) && rawNum >= (allowAny ? 0 : 1)) ? Math.round(rawNum) : (allowAny ? 0 : 1);
    var maxBtn = Math.max(detected > 0 ? detected : 8, curNum);
    var opts = [];
    if (allowAny) {
      opts.push('<option value="0"' + (curNum === 0 ? ' selected' : '') + '>Any Button</option>');
    }
    for (var b = 1; b <= maxBtn; b++) {
      opts.push('<option value="' + b + '"' + (curNum === b ? ' selected' : '') + '>Button ' + b + '</option>');
    }
    return '<select ' + elAttrHtml + ' class="hfb-input">' + opts.join('') + '</select>';
  }
''' + "\n" + '''
  var NAMED_COLOR_PRESETS = [
    ['amber', 'Amber', 10, 100],
    ['blue', 'Blue', 67, 100],
    ['cyan', 'Cyan', 50, 100],
    ['daylight', 'Daylight', 53, 18],
    ['green', 'Green', 33, 100],
    ['orange', 'Orange', 7, 100],
    ['pink', 'Pink', 91, 72],
    ['purple', 'Purple', 79, 100],
    ['red', 'Red', 0, 100],
    ['softWhite', 'Soft White', 11, 56],
    ['warmWhite', 'Warm White', 13, 38],
    ['yellow', 'Yellow', 17, 100]
  ];

  var STEP_CAPABILITY_FILTERS = {
    acceleration: ['AccelerationSensor'], alarm: ['Alarm'], battery: ['Battery'],
    button: ['PushableButton', 'HoldableButton', 'DoubleTapableButton', 'ReleasableButton'],
    carbonDioxide: ['CarbonDioxideMeasurement'], carbonMonoxide: ['CarbonMonoxideDetector'],
    contact: ['ContactSensor'], door: ['DoorControl', 'GarageDoorControl'],
    energy: ['EnergyMeter'], gas: ['GasDetector'], humidity: ['RelativeHumidityMeasurement'],
    illuminance: ['IlluminanceMeasurement'], level: ['SwitchLevel', 'Switch'],
    lock: ['Lock'], motion: ['MotionSensor'], position: ['WindowShade'],
    power: ['PowerMeter'], presence: ['PresenceSensor'], shock: ['ShockSensor'],
    smoke: ['SmokeDetector'], sound: ['SoundSensor'], switch: ['Switch'],
    tamper: ['TamperAlert'], temperature: ['TemperatureMeasurement'],
    thermostatMode: ['Thermostat', 'ThermostatMode'],
    thermostatOperatingState: ['Thermostat', 'ThermostatOperatingState'],
    valve: ['Valve'], water: ['WaterSensor'], windowShade: ['WindowShade'],
    adjustColorTemperature: ['ColorTemperature'], adjustLevel: ['SwitchLevel'],
    captureDevices: ['Switch', 'SwitchLevel', 'ColorTemperature', 'ColorControl'],
    closeShade: ['WindowShade'], controlGarageDoor: ['GarageDoorControl', 'DoorControl'],
    controlPlayer: ['MusicPlayer', 'AudioVolume', 'MediaTransport'],
    controlSiren: ['Alarm'], controlThermostat: ['Thermostat'], controlValve: ['Valve'],
    mirrorDevices: ['Switch', 'SwitchLevel', 'ColorTemperature', 'ColorControl', 'Lock'],
    openShade: ['WindowShade'], playChime: ['Chime', 'Tone'],
    pushButton: ['PushableButton', 'HoldableButton', 'DoubleTapableButton', 'ReleasableButton'],
    restoreDevices: ['Switch', 'SwitchLevel', 'ColorTemperature', 'ColorControl'],
    sendNotification: ['Notification'], setCircadianCT: ['ColorTemperature'],
    setColor: ['ColorControl'], setColorTemperature: ['ColorTemperature'],
    setFanSpeed: ['FanControl'], setLevel: ['SwitchLevel'], setLightEffect: ['LightEffects'],
    setModeLighting: ['Switch', 'SwitchLevel', 'ColorTemperature'],
    setShadePosition: ['WindowShade'], setVolume: ['AudioVolume', 'MusicPlayer', 'SpeechSynthesis'],
    speak: ['SpeechSynthesis', 'MusicPlayer'],
    startLevelChange: ['ChangeLevel', 'SwitchLevel'], stopLevelChange: ['ChangeLevel', 'SwitchLevel'],
    syncThermostatSensors: ['Thermostat'], toggle: ['Switch'], turnOff: ['Switch'], turnOn: ['Switch'], unlock: ['Lock']
  };

  function capFilterForStep(type) {
    return STEP_CAPABILITY_FILTERS[type] || null;
  }

  function getDeviceSupportedButtonEvents(deviceIds, isCommand) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds ? [deviceIds] : []);
    var allEvts = isCommand ? ['doubleTap', 'hold', 'push', 'release'] : ['doubleTapped', 'held', 'pushed', 'released'];
    if (ids.length === 0) return sortByAlphaLabel(allEvts, isCommand ? humanizeCamel : stateValueLabel);
    var capMap = isCommand
      ? { PushableButton: 'push', HoldableButton: 'hold', DoubleTapableButton: 'doubleTap', ReleasableButton: 'release' }
      : { PushableButton: 'pushed', HoldableButton: 'held', DoubleTapableButton: 'doubleTapped', ReleasableButton: 'released' };
    var found = {};
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      var caps = (d && Array.isArray(d.capabilities)) ? d.capabilities : [];
      Object.keys(capMap).forEach(function(ck) {
        if (caps.indexOf(ck) !== -1) found[capMap[ck]] = true;
      });
    });
    var keys = Object.keys(found);
    return sortByAlphaLabel(keys.length > 0 ? keys : allEvts, isCommand ? humanizeCamel : stateValueLabel);
  }

  function getDevicesUnionAttributes(deviceIds) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds !== undefined && deviceIds !== null && deviceIds !== '' ? [deviceIds] : []);
    var attrSet = {};
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      if (!d) return;
      var list = Array.isArray(d.allAttributes) && d.allAttributes.length > 0
        ? d.allAttributes
        : (d.attributes ? Object.keys(d.attributes) : []);
      list.forEach(function(a) {
        if (a && a !== 'lockCodes' && a !== 'codeChanged' && a !== 'maxCodes') attrSet[String(a)] = true;
      });
    });
    var out = Object.keys(attrSet);
    if (out.length === 0) out = COMMON_DEVICE_ATTRS.slice();
    return sortByAlphaLabel(out, function(x) { return x; });
  }

  function getDeviceAttributeSpec(deviceIds, attrName) {
    if (!attrName) return { dataType: '', values: [] };
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds !== undefined && deviceIds !== null && deviceIds !== '' ? [deviceIds] : []);
    var valSet = {};
    var dt = '';
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      var sp = d && d.attributeSpecs ? d.attributeSpecs[attrName] : null;
      if (sp) {
        if (!dt && sp.dataType) dt = String(sp.dataType).toUpperCase();
        if (Array.isArray(sp.values)) {
          sp.values.forEach(function(v) { if (v !== null && v !== undefined && String(v) !== '') valSet[String(v)] = true; });
        }
      }
    });
    return { dataType: dt, values: sortByAlphaLabel(Object.keys(valSet), function(x) { return x; }) };
  }

  function getDevicesJsonListAttr(deviceIds, attrName, fallbackList) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds ? [deviceIds] : []);
    var itemSet = {};
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      var raw = d && d.attributes ? d.attributes[attrName] : null;
      if (!raw) return;
      var parsed = null;
      if (Array.isArray(raw)) parsed = raw;
      else if (typeof raw === 'string') {
        var s = raw.trim();
        try { parsed = JSON.parse(s); } catch (eJ) {
          if (s.charAt(0) === '[' && s.charAt(s.length - 1) === ']') {
            parsed = s.substring(1, s.length - 1).split(',').map(function(x) { return x.trim().replace(/^["']|["']$/g, ''); }).filter(Boolean);
          }
        }
      }
      if (Array.isArray(parsed)) {
        parsed.forEach(function(v) { if (v !== null && v !== undefined && String(v).trim() !== '') itemSet[String(v).trim()] = true; });
      }
    });
    var keys = Object.keys(itemSet);
    return sortByAlphaLabel(keys.length > 0 ? keys : (fallbackList || []), humanizeCamel);
  }

  function getDevicesJsonMapAttr(deviceIds, attrName) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds ? [deviceIds] : []);
    var mapOut = {};
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      var raw = d && d.attributes ? d.attributes[attrName] : null;
      if (!raw) return;
      var obj = null;
      if (typeof raw === 'object' && !Array.isArray(raw)) obj = raw;
      else if (typeof raw === 'string') {
        try { obj = JSON.parse(raw.trim()); } catch (eM) {}
      }
      if (obj && typeof obj === 'object') {
        Object.keys(obj).forEach(function(k) {
          var numK = Number(k);
          if (isFinite(numK) && obj[k]) mapOut[String(numK)] = String(obj[k]);
        });
      }
    });
    var entries = Object.keys(mapOut).map(function(k) {
      return { id: Number(k), name: String(mapOut[k]), label: String(mapOut[k]) + ' (#' + k + ')' };
    });
    return sortByAlphaLabel(entries, function(e) { return e.name; });
  }

  function getDevicesCommandSpecs(deviceIds) {
    var ids = Array.isArray(deviceIds) ? deviceIds : (deviceIds ? [deviceIds] : []);
    var byName = {};
    ids.forEach(function(id) {
      var d = state.deviceMap[String(id)];
      if (!d) return;
      if (Array.isArray(d.commandSpecs) && d.commandSpecs.length > 0) {
        d.commandSpecs.forEach(function(cs) {
          if (cs && cs.name && !byName[cs.name]) {
            byName[cs.name] = { name: cs.name, params: Array.isArray(cs.params) ? cs.params : [] };
          }
        });
      } else if (Array.isArray(d.commands)) {
        d.commands.forEach(function(cn) {
          if (cn && !byName[cn]) byName[cn] = { name: cn, params: [] };
        });
      }
    });
    return sortByAlphaLabel(Object.keys(byName).map(function(k) { return byName[k]; }), function(x) { return x.name; });
  }

  function getFlowCaptureSlots() {
    var slots = { 'default': true };
    var nodes = (state.doc && Array.isArray(state.doc.nodes)) ? state.doc.nodes : [];
    nodes.forEach(function(n) {
      if (!n || n.kind !== 'action') return;
      if (n.type === 'captureDevices' && n.config && n.config.slot) slots[String(n.config.slot).trim()] = true;
      var subs = (n.config && Array.isArray(n.config.additionalActions)) ? n.config.additionalActions : [];
      subs.forEach(function(s) {
        if (s && s.type === 'captureDevices' && s.config && s.config.slot) slots[String(s.config.slot).trim()] = true;
      });
    });
    return sortByAlphaLabel(Object.keys(slots).filter(Boolean), function(x) { return x; });
  }

  function getVarDataType(scope, varName) {
    if (!varName) return 'string';
    var pool = String(scope || 'local').toLowerCase() === 'global' ? getSortedHubVars() : getDocLocalVars();
    var hit = pool.find(function(v) { return String(v.name || '').toLowerCase() === String(varName).toLowerCase(); });
    return hit && hit.type ? String(hit.type).toLowerCase() : 'string';
  }

  function formatSingleAttrValue(attrName, rawVal) {
    if (rawVal === null || rawVal === undefined) return '';
    var s = String(rawVal).trim();
    if (!s) return '';
    if (attrName === 'illuminance') return s + ' lx';
    if (attrName === 'temperature' || attrName === 'heatingSetpoint' || attrName === 'coolingSetpoint') return s + '°';
    if (attrName === 'humidity' || attrName === 'level' || attrName === 'battery' || attrName === 'position' || attrName === 'volume' || attrName === 'saturation') return s + '%';
    if (attrName === 'power') return s + ' W';
    if (attrName === 'energy') return s + ' kWh';
    if (attrName === 'colorTemperature') return s + 'K';
    if (attrName === 'pushed' || attrName === 'held' || attrName === 'doubleTapped' || attrName === 'released') return '';
    return stateValueLabel(s);
  }
''' + "\n" + '''
  function formatDeviceLiveParen(id, attrSpec) {
    if (!state.showLiveValues || state.suppressLiveInDiff || !attrSpec) return '';
    var d = state.deviceMap[String(id)];
    var baseA = d && d.attributes ? d.attributes : null;
    var simA = (state.simSession && state.simSession.active && state.simSession.sandbox && state.simSession.sandbox.devices)
      ? state.simSession.sandbox.devices[String(id)]
      : null;
    if (!baseA && !simA) return '';
    var a = {};
    if (baseA) { Object.keys(baseA).forEach(function(k) { a[k] = baseA[k]; }); }
    if (simA) { Object.keys(simA).forEach(function(k) { a[k] = simA[k]; }); }
    var parts = [];
    if (attrSpec.indexOf('action:') === 0) {
      var act = attrSpec.substring(7);
      if (act === 'turnOn' || act === 'turnOff' || act === 'toggle' || act === 'captureDevices' || act === 'restoreDevices') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
      } else if (act === 'setLevel' || act === 'adjustLevel' || act === 'startLevelChange' || act === 'stopLevelChange') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
        if (a.level !== undefined) parts.push(formatSingleAttrValue('level', a.level));
      } else if (act === 'setColorTemperature' || act === 'adjustColorTemperature' || act === 'setCircadianCT' || act === 'setModeLighting') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
        if (a.level !== undefined && act === 'setModeLighting') parts.push(formatSingleAttrValue('level', a.level));
        if (a.colorTemperature !== undefined) parts.push(formatSingleAttrValue('colorTemperature', a.colorTemperature));
      } else if (act === 'setColor') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
        if (a.level !== undefined) parts.push(formatSingleAttrValue('level', a.level));
      } else if (act === 'lock' || act === 'unlock') {
        if (a.lock !== undefined) parts.push(formatSingleAttrValue('lock', a.lock));
      } else if (act === 'openShade' || act === 'closeShade' || act === 'setShadePosition') {
        if (a.windowShade !== undefined) parts.push(formatSingleAttrValue('windowShade', a.windowShade));
        if (a.position !== undefined) parts.push(formatSingleAttrValue('position', a.position));
      } else if (act === 'controlGarageDoor') {
        if (a.door !== undefined) parts.push(formatSingleAttrValue('door', a.door));
      } else if (act === 'controlValve') {
        if (a.valve !== undefined) parts.push(formatSingleAttrValue('valve', a.valve));
      } else if (act === 'controlSiren') {
        if (a.alarm !== undefined) parts.push(formatSingleAttrValue('alarm', a.alarm));
      } else if (act === 'setFanSpeed') {
        if (a.speed !== undefined) parts.push(formatSingleAttrValue('speed', a.speed));
      } else if (act === 'controlThermostat') {
        if (a.thermostatMode !== undefined) parts.push(formatSingleAttrValue('thermostatMode', a.thermostatMode));
        if (a.temperature !== undefined) parts.push(formatSingleAttrValue('temperature', a.temperature));
      } else if (act === 'setVolume' || act === 'speak') {
        if (a.volume !== undefined) parts.push(formatSingleAttrValue('volume', a.volume));
      }
    } else {
      if (a[attrSpec] !== undefined) parts.push(formatSingleAttrValue(attrSpec, a[attrSpec]));
    }
    var filtered = parts.filter(function(p) { return Boolean(p); });
    if (filtered.length === 0) return '';
    return ' <span class="hfb-dev-val">(' + esc(filtered.join(', ')) + ')</span>';
  }

  function renderOpDividerHtml(opWord) {
    if (!opWord) return '';
    return '<div class="hfb-op-divider"><span>' + esc(opWord) + '</span></div>';
  }

  function renderValueItemsHtml(labels, emptyText, joinOp) {
    if (!Array.isArray(labels) || labels.length === 0) {
      return '<div class="hfb-sub-dev" style="opacity:0.65;">' + esc(emptyText || '(None selected)') + '</div>';
    }
    var opTag = joinOp ? ('<div class="hfb-dev-op">' + esc(joinOp) + '</div>') : '';
    return labels.map(function(lbl, idx) {
      return (idx > 0 ? opTag : '') + '<div class="hfb-sub-dev">' + esc(lbl) + '</div>';
    }).join('');
  }

  function renderDeviceLinesHtml(ids, attrSpec, joinOp) {
    if (!Array.isArray(ids) || ids.length === 0) {
      return '<div class="hfb-dev-list"><div class="hfb-dev-row-line" style="color:var(--p-orange-500,#d97706);font-weight:600;"><i class="fa-regular fa-triangle-exclamation" style="margin-right:4px;"></i>Select device(s)...</div></div>';
    }
    var opTag = joinOp ? ('<div class="hfb-dev-op">' + esc(joinOp) + '</div>') : '';
    return ids.map(function(id, idx) {
      return (idx > 0 ? opTag : '') + '<div class="hfb-sub-dev">' + esc(devLabel(id)) + formatDeviceLiveParen(id, attrSpec) + '</div>';
    }).join('');
  }

  function formatCondEvalBadgeHtml(evalPassed) {
    if (evalPassed === true) return '<span class="hfb-cond-stat is-true">TRUE</span>';
    if (evalPassed === false) return '<span class="hfb-cond-stat is-false">FALSE</span>';
    return '';
  }

  function resolveCondDeviceJoinOp(t, cfg) {
    if (cfg && cfg.matchMode === 'all') return 'AND';
    if (cfg && cfg.matchMode === 'any') return 'OR';
    var st = String((cfg && (cfg.state || cfg.value)) || '');
    if ((t === 'presence' || t === 'lock') && (st === 'present' || st === 'locked')) return 'AND';
    return 'OR';
  }

  function renderSingleConditionGroupHtml(c, evalPassed) {
    if (!c) return '';
    var cfg = c.config || c;
    var t = c.type || '';
    var negWord = (c.negate || (cfg.negate && t !== 'systemMode')) ? 'NOT ' : '';
    var prefixHtml = negWord ? ('<span class="hfb-sub-op">' + esc(negWord.trim()) + '</span>') : '';
    var evalBadge = formatCondEvalBadgeHtml(evalPassed);
    if (t === 'timeBetween') {
      var s = formatTimePointVerbose(cfg.startType || 'clock', cfg.startTime || '00:00', cfg.startOffsetMinutes);
      var e = formatTimePointVerbose(cfg.endType || 'clock', cfg.endTime || '00:00', cfg.endOffsetMinutes);
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>Time Between: ' + esc(s) + ' &ndash; ' + esc(e) + '</span>' + evalBadge + '</div></div>';
    }
    if (t === 'daysOfWeek') {
      var days = Array.isArray(cfg.days) ? cfg.days : [];
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>Days of Week:</span>' + evalBadge + '</div>' + renderValueItemsHtml(days.map(dayLabel), '(No days selected)', 'OR') + '</div>';
    }
    if (t === 'systemMode') {
      var rawModes = Array.isArray(cfg.modeIds) && cfg.modeIds.length ? cfg.modeIds : (Array.isArray(cfg.modes) ? cfg.modes : []);
      var curModeParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveCurMode()) ? (' <span class="hfb-dev-val">(now: ' + esc(getEffectiveCurMode()) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>System Mode' + curModeParen + ' is ' + (cfg.negate ? 'NOT in' : 'in') + ':</span>' + evalBadge + '</div>' + renderValueItemsHtml(rawModes.map(modeLabel), '(No modes selected)', cfg.negate ? 'AND' : 'OR') + '</div>';
    }
    if (t === 'hsmStatus') {
      var hList = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
      var curHsmParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveHsmStatus()) ? (' <span class="hfb-dev-val">(now: ' + esc(stateValueLabel(getEffectiveHsmStatus())) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>HSM Status' + curHsmParen + ' is in:</span>' + evalBadge + '</div>' + renderValueItemsHtml(hList.map(stateValueLabel), '(No HSM status selected)', 'OR') + '</div>';
    }
    if (t === 'hsmAlert') {
      var aList = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : ['any']);
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>HSM Alert:</span>' + evalBadge + '</div>' + renderValueItemsHtml(aList.map(stateValueLabel), '(No HSM alert selected)', 'OR') + '</div>';
    }
    if (t === 'variable') {
      var vSc = (cfg.scope || 'local') === 'global' ? 'global' : 'local';
      var vScLbl = vSc === 'global' ? 'GlobalVar' : 'LocalVar';
      var vNm = cfg.varName || '(Select variable)';
      var rhsTxt = String(cfg.value !== undefined ? cfg.value : '');
      if (cfg.compareSource === 'variable') {
        rhsTxt = ((cfg.compareScope || 'local') === 'global' ? 'GlobalVar ' : 'LocalVar ') + (cfg.compareVarName || '?');
      } else if (cfg.compareSource === 'device') {
        rhsTxt = devLabel(cfg.compareDeviceId) + '.' + (cfg.compareAttribute || 'switch');
      }
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(vScLbl + ' "' + vNm + '"') + formatVarLiveParen(vSc, cfg.varName) + ' ' + esc(opSymbol(cfg.operator || 'eq') + ' ' + rhsTxt) + '</span>' + evalBadge + '</div></div>';
    }
    var devIds = Array.isArray(cfg.deviceIds) ? cfg.deviceIds : [];
    var devJoin = resolveCondDeviceJoinOp(t, cfg);
    if (t === 'button') {
      var btnHdr = 'Button ' + (cfg.buttonNumber ? ('#' + cfg.buttonNumber + ' ') : '') + stateValueLabel(cfg.event || 'pushed');
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(btnHdr) + '</span>' + evalBadge + '</div>' + renderDeviceLinesHtml(devIds, cfg.event || 'pushed', 'OR') + '</div>';
    }
    if (t === 'deviceActivity') {
      var actVerb = (cfg.operator === 'activeWithin') ? 'Active within ' : 'Inactive >= ';
      var actDur = ((cfg.hours || 0) ? ((cfg.hours || 0) + 'h ') : '') + ((cfg.minutes || 0) ? ((cfg.minutes || 0) + 'm') : (!cfg.hours ? '24h' : ''));
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc('Device Activity: ' + actVerb + actDur.trim()) + '</span>' + evalBadge + '</div>' + renderDeviceLinesHtml(devIds, null, devJoin) + '</div>';
    }
    if (t === 'customAttribute') {
      var caName = cfg.attribute || '(attribute)';
      var caOp = cfg.operator || 'eq';
      var caHdr = (caOp === 'changes') ? (caName + ' changes') : (caName + ' ' + opSymbol(caOp) + ' ' + (cfg.value !== undefined ? cfg.value : ''));
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(caHdr) + '</span>' + evalBadge + '</div>' + renderDeviceLinesHtml(devIds, cfg.attribute || null, devJoin) + '</div>';
    }
    if (NUMERIC_TYPES_LIST.indexOf(t) !== -1) {
      var hdrNum = (cfg.operator === 'changes')
        ? (conditionTypeLabel(t) + ' changes')
        : (conditionTypeLabel(t) + ' ' + opSymbol(cfg.operator || 'lte') + ' ' + (cfg.value !== undefined ? cfg.value : ''));
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(hdrNum) + '</span>' + evalBadge + '</div>' + renderDeviceLinesHtml(devIds, t, devJoin) + '</div>';
    }
    var codeSuffix = (t === 'lock' && (cfg.anyLockCode || (Array.isArray(cfg.lockCodes) && cfg.lockCodes.length > 0)))
      ? (' (Code: ' + (cfg.anyLockCode ? 'Any' : cfg.lockCodes.join(', ')) + ')')
      : '';
    var hdrBin = conditionTypeLabel(t) + ' is ' + stateValueLabel(cfg.state || '') + codeSuffix;
    return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(hdrBin) + '</span>' + evalBadge + '</div>' + renderDeviceLinesHtml(devIds, t, devJoin) + '</div>';
  }

  function renderConditionListHtml(conds, groupOperator, subGroups, evalDetails) {
    var list = Array.isArray(conds) ? conds : [];
    var grps = Array.isArray(subGroups) ? subGroups : [];
    var evArr = Array.isArray(evalDetails) ? evalDetails : null;
    if (list.length === 0 && grps.length === 0) {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">(No conditions configured)</div></div>';
    }
    var joinWord = (groupOperator === 'any') ? 'OR' : 'AND';
    var parts = [];
    var evIdx = 0;
    list.forEach(function(c) {
      var itemEv = (evArr && evIdx < evArr.length) ? evArr[evIdx] : null;
      evIdx++;
      var itemPassed = (itemEv && typeof itemEv.passed === 'boolean') ? itemEv.passed : null;
      parts.push(renderSingleConditionGroupHtml(c, itemPassed));
    });
    grps.forEach(function(sg) {
      if (!sg || typeof sg !== 'object') return;
      var sgEv = (evArr && evIdx < evArr.length) ? evArr[evIdx] : null;
      evIdx++;
      var sgPassed = (sgEv && typeof sgEv.passed === 'boolean') ? sgEv.passed : null;
      var sgSubDetails = (sgEv && Array.isArray(sgEv.details)) ? sgEv.details : null;
      var sgNeg = sg.negate ? 'NOT ' : '';
      parts.push(
        '<div class="hfb-sub-group" style="padding-left:8px;border-left:2px solid var(--hfb-border);">' +
          '<div class="hfb-sub-line"><span class="hfb-sub-op">' + esc((sgNeg + 'Group').trim()) + '</span>' + formatCondEvalBadgeHtml(sgPassed) + '</div>' +
          renderConditionListHtml(sg.conditions || [], sg.operator || 'all', sg.groups || [], sgSubDetails) +
        '</div>'
      );
    });
    return parts.join(renderOpDividerHtml(joinWord));
  }

  function renderReqCardBodyHtml(doc, evalDetails) {
    var req = (doc && doc.requiredExpression) ? doc.requiredExpression : { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
    var hasReqItems = (Array.isArray(req.conditions) && req.conditions.length > 0) || (Array.isArray(req.groups) && req.groups.length > 0);
    if (!req.enabled || !hasReqItems) {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>No requirements</span></div></div>';
    }
    var html = renderConditionListHtml(req.conditions || [], req.operator || 'all', req.groups || [], evalDetails);
    if (req.cancelPendingOnFalse) {
      html += renderOpDividerHtml('ON FALSE') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Cancel pending waits</span></div></div>';
    }
    return html;
  }
''' + "\n" + '''
  function renderSingleActionGroupHtml(actType, cfg, opPrefix) {
    var pfx = '';
    var topDivider = opPrefix ? renderOpDividerHtml(opPrefix) : '';
    var lines = [];
    var needsDevs = ['appendToFile', 'cancelPendingWaits', 'setMode', 'setHsm', 'runFlow', 'repeatAction', 'setVariable', 'httpRequest', 'logMessage'].indexOf(actType) === -1;
    if (actType === 'setLevel') {
      var lvlDisp = cfg.levelVar ? formatVarRefInline(cfg.levelVar) : (esc(cfg.level !== undefined ? cfg.level : 100) + '%');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set Dimmer Level: ' + lvlDisp + '</span></div>');
      if (cfg.duration !== undefined && cfg.duration !== null && cfg.duration !== '') {
        lines.push('<div class="hfb-sub-line"><span>Fade Duration: ' + esc(cfg.duration) + 's</span></div>');
      }
    } else if (actType === 'toggle' && (cfg.level !== undefined || cfg.levelVar || cfg.colorTemperature !== undefined || cfg.ctVar)) {
      var tgParts = [];
      if (cfg.colorTemperature !== undefined || cfg.ctVar) tgParts.push('CT ' + (cfg.ctVar ? formatVarRefInline(cfg.ctVar) : (esc(cfg.colorTemperature) + 'K')));
      if (cfg.level !== undefined || cfg.levelVar) tgParts.push('Level ' + (cfg.levelVar ? formatVarRefInline(cfg.levelVar) : (esc(cfg.level) + '%')));
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Toggle (' + tgParts.join(', ') + ')</span></div>');
    } else if (actType === 'adjustLevel') {
      var dVal = Number(cfg.delta !== undefined ? cfg.delta : 10);
      var dDisp = cfg.deltaVar ? formatVarRefInline(cfg.deltaVar) : (esc((dVal >= 0 ? '+' : '') + dVal) + '%');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Adjust Dimmer Level: ' + dDisp + (cfg.wrap ? ' (Wrap)' : '') + '</span></div>');
    } else if (actType === 'startLevelChange') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Start Dimmer Change: ' + esc((cfg.direction || 'up') === 'down' ? 'Down (Lower)' : 'Up (Raise)') + '</span></div>');
    } else if (actType === 'stopLevelChange') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Stop Dimmer Level Change</span></div>');
    } else if (actType === 'setColor') {
      var cMode = cfg.mode || 'custom';
      var cLvl = cfg.levelVar ? formatVarRefInline(cfg.levelVar) : (esc(cfg.level !== undefined ? cfg.level : 100) + '%');
      if (cMode === 'random') {
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>Random Color @ ' + cLvl + '</span></div>');
      } else if (cMode === 'stepHue' || cMode === 'stephue') {
        var dh = Number(cfg.deltaHue !== undefined ? cfg.deltaHue : 5);
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>Step Hue: ' + esc((dh >= 0 ? '+' : '') + dh) + ', Sat ' + esc(cfg.saturation !== undefined ? cfg.saturation : 100) + '</span></div>');
      } else if (cMode === 'toggle') {
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>Toggle Color: Hue ' + esc(cfg.hue) + ', Sat ' + esc(cfg.saturation) + ', Level ' + cLvl + '</span></div>');
      } else {
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set RGB Color: Hue ' + esc(cfg.hue) + ', Sat ' + esc(cfg.saturation) + ', Level ' + cLvl + '</span></div>');
      }
    } else if (actType === 'setColorTemperature') {
      var ctDisp = cfg.ctVar ? formatVarRefInline(cfg.ctVar) : (esc(cfg.colorTemperature || 2700) + 'K');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Color Temperature: ' + ctDisp + '</span></div>');
      if (cfg.levelVar || (cfg.level !== undefined && cfg.level !== null && cfg.level !== '')) {
        var ctLvlDisp = cfg.levelVar ? formatVarRefInline(cfg.levelVar) : (esc(cfg.level) + '%');
        lines.push('<div class="hfb-sub-line"><span>Dimmer Level: ' + ctLvlDisp + '</span></div>');
      }
    } else if (actType === 'adjustColorTemperature') {
      var dCtVal = Number(cfg.delta !== undefined ? cfg.delta : 200);
      var dCtDisp = cfg.deltaVar ? formatVarRefInline(cfg.deltaVar) : (esc((dCtVal >= 0 ? '+' : '') + dCtVal) + 'K');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Adjust CT: ' + dCtDisp + ' (' + esc(cfg.minCT || 1800) + 'K..' + esc(cfg.maxCT || 6500) + 'K)</span></div>');
    } else if (actType === 'setCircadianCT') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Solar CT: ' + esc(cfg.minCT || 2700) + 'K..' + esc(cfg.maxCT || 5500) + 'K' + (cfg.adjustBrightness ? (' (' + esc(cfg.minLevel || 30) + '%..' + esc(cfg.maxLevel || 100) + '%)') : '') + '</span></div>');
    } else if (actType === 'pingHost') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>ICMP Ping: <strong>' + esc(cfg.host || '(host)') + '</strong> (' + esc(cfg.count || 3) + 'x)' + (cfg.resultVar ? (' &rarr; ' + esc(cfg.resultVar)) : '') + '</span></div>');
    } else if (actType === 'sendNotification') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Send Notification' + (cfg.randomPick ? ' (Random)' : '') + ': &ldquo;' + esc(cfg.message || '') + '&rdquo;</span></div>');
    } else if (actType === 'speak') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Speak Message' + (cfg.randomPick ? ' (Random)' : '') + ': &ldquo;' + esc(cfg.message || '') + '&rdquo;</span></div>');
      if (cfg.volumeVar || (cfg.volume !== undefined && cfg.volume !== null && cfg.volume !== '')) {
        var spkVol = cfg.volumeVar ? formatVarRefInline(cfg.volumeVar) : (esc(cfg.volume) + '%');
        lines.push('<div class="hfb-sub-line"><span>Speaker Volume: ' + spkVol + '</span></div>');
      }
    } else if (actType === 'setVolume') {
      var volDisp = cfg.volumeVar ? formatVarRefInline(cfg.volumeVar) : (esc(cfg.volume !== undefined ? cfg.volume : 50) + '%');
      if (cfg.mute === 'mute') lines.push('<div class="hfb-sub-line">' + pfx + '<span>Mute Speaker</span></div>');
      else if (cfg.mute === 'unmute') lines.push('<div class="hfb-sub-line">' + pfx + '<span>Unmute Speaker (' + volDisp + ')</span></div>');
      else lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set Speaker Volume: ' + volDisp + '</span></div>');
    } else if (actType === 'setShadePosition') {
      var posDisp = cfg.positionVar ? formatVarRefInline(cfg.positionVar) : (esc(cfg.position !== undefined ? cfg.position : 50) + '%');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set Shade Position: ' + posDisp + '</span></div>');
    } else if (actType === 'setVariable') {
      var svSc = (cfg.scope || 'local') === 'global' ? 'global' : 'local';
      var svScLbl = svSc === 'global' ? 'GlobalVar' : 'LocalVar';
      var svNm = cfg.varName || '(Select variable)';
      var svOp = cfg.operation || 'set';
      var svRhs = '';
      if (svOp === 'toggle') svRhs = 'Toggle Boolean';
      else if (svOp === 'add') svRhs = '+ ' + (cfg.valueVar ? formatVarRefInline(cfg.valueVar) : esc(cfg.value !== undefined ? cfg.value : 1));
      else if (svOp === 'subtract') svRhs = '- ' + (cfg.valueVar ? formatVarRefInline(cfg.valueVar) : esc(cfg.value !== undefined ? cfg.value : 1));
      else if (svOp === 'fromVariable') svRhs = '= ' + esc(((cfg.sourceScope || 'local') === 'global' ? 'GlobalVar ' : 'LocalVar ') + (cfg.sourceVarName || '?'));
      else if (svOp === 'fromDevice') svRhs = '= ' + esc(devLabel(cfg.sourceDeviceId) + '.' + (cfg.sourceAttribute || 'switch'));
      else svRhs = '= ' + (cfg.valueVar ? formatVarRefInline(cfg.valueVar) : esc(cfg.value !== undefined ? cfg.value : ''));
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>' + esc(svScLbl + ' "' + svNm + '"') + formatVarLiveParen(svSc, cfg.varName) + ' ' + svRhs + '</span></div>');
    } else if (actType === 'controlGarageDoor') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Garage Door: ' + esc(stateValueLabel(cfg.command || 'open')) + '</span></div>');
    } else if (actType === 'controlValve') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Valve: ' + esc(stateValueLabel(cfg.command || 'open')) + '</span></div>');
    } else if (actType === 'controlSiren') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Alarm / Siren: ' + esc(humanizeCamel(cfg.command || 'both')) + '</span></div>');
    } else if (actType === 'playChime') {
      var chimeMap = getDevicesJsonMapAttr(cfg.deviceIds, 'soundEffects');
      var chimeHit = chimeMap.find(function(x) { return Number(x.id) === Number(cfg.soundNumber || 1); });
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Play Chime / Tone: ' + esc(chimeHit ? chimeHit.label : ('#' + (cfg.soundNumber || 1))) + '</span></div>');
    } else if (actType === 'setLightEffect') {
      var effMap = getDevicesJsonMapAttr(cfg.deviceIds, 'lightEffects');
      var effHit = effMap.find(function(x) { return Number(x.id) === Number(cfg.effectId || 1); });
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set Light Effect: ' + esc(effHit ? effHit.label : ('#' + (cfg.effectId || 1))) + '</span></div>');
    } else if (actType === 'setModeLighting') {
      var mlPresets = (cfg.presets && typeof cfg.presets === 'object') ? cfg.presets : {};
      var mlParts = [];
      sortByAlphaLabel(state.modes || [], function(m) { return m.name; }).forEach(function(m) {
        var pe = mlPresets[String(m.id)] || mlPresets[m.name];
        if (!pe || !pe.action || pe.action === 'skip') return;
        if (pe.action === 'off') {
          mlParts.push(m.name + ': Off');
        } else {
          var aoSfx = (pe.autoOffSeconds && Number(pe.autoOffSeconds) > 0) ? (' (off ' + formatDurationVerbose(pe.autoOffSeconds) + ')') : '';
          mlParts.push(m.name + ': ' + (pe.level !== undefined ? pe.level : 100) + '%' + (pe.colorTemperature ? (' @ ' + pe.colorTemperature + 'K') : '') + aoSfx);
        }
      });
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Lighting by Mode: ' + esc(mlParts.join(' · ') || 'Configure modes') + '</span></div>');
    } else if (actType === 'setFanSpeed') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set Fan Speed: ' + esc(stateValueLabel(cfg.speed || 'auto')) + '</span></div>');
    } else if (actType === 'controlThermostat') {
      var tParts = [];
      if (cfg.thermostatMode) tParts.push('Mode ' + cfg.thermostatMode);
      if (cfg.fanMode) tParts.push('Fan ' + cfg.fanMode);
      if (cfg.heatingSetpointVar) tParts.push('Heat ' + formatVarRefInline(cfg.heatingSetpointVar));
      else if (cfg.heatingSetpoint !== undefined && cfg.heatingSetpoint !== null && cfg.heatingSetpoint !== '') tParts.push('Heat ' + esc(cfg.heatingSetpoint) + '°');
      if (cfg.coolingSetpointVar) tParts.push('Cool ' + formatVarRefInline(cfg.coolingSetpointVar));
      else if (cfg.coolingSetpoint !== undefined && cfg.coolingSetpoint !== null && cfg.coolingSetpoint !== '') tParts.push('Cool ' + esc(cfg.coolingSetpoint) + '°');
      if (cfg.ecoOffset !== undefined && cfg.ecoOffset !== null && cfg.ecoOffset !== '' && Number(cfg.ecoOffset) !== 0) tParts.push('Eco ±' + esc(cfg.ecoOffset) + '°');
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Thermostat: ' + (tParts.join(', ') || 'Configure') + '</span></div>');
    } else if (actType === 'customCommand') {
      var cParams = Array.isArray(cfg.parameters) ? cfg.parameters.map(function(p) { return (p && typeof p === 'object') ? String(p.value !== undefined ? p.value : '') : String(p !== undefined ? p : ''); }) : [];
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Command: ' + esc((cfg.command || 'command') + '(' + cParams.join(', ') + ')') + '</span></div>');
    } else if (actType === 'httpRequest') {
      var cleanUrl = String(cfg.url || '').split('?')[0];
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>HTTP ' + esc(String(cfg.method || 'GET').toUpperCase()) + ': ' + esc(cleanUrl || '(URL)') + '</span></div>');
    } else if (actType === 'appendToFile') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Append to File <strong>' + esc(cfg.fileName || 'file.txt') + '</strong>: &ldquo;' + esc(cfg.message || cfg.text || '') + '&rdquo;</span></div>');
    } else if (actType === 'mirrorDevices') {
      var mSrcTxt = cfg.sourceDeviceId ? devLabel(cfg.sourceDeviceId) : 'Triggering Device';
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Mirror from <strong>' + esc(mSrcTxt) + '</strong></span></div>');
    } else if (actType === 'syncThermostatSensors') {
      var sList = Array.isArray(cfg.sensorDeviceIds) ? cfg.sensorDeviceIds : [];
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Sync Setpoint from ' + sList.length + ' Sensor(s)</span></div>');
    } else if (actType === 'logMessage') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Log [' + esc(String(cfg.level || 'info').toUpperCase()) + ']: &ldquo;' + esc(cfg.message || '') + '&rdquo;</span></div>');
    } else if (actType === 'pushButton') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Button ' + esc(humanizeCamel(cfg.action || 'push')) + ' #' + esc(cfg.buttonNumber || 1) + '</span></div>');
    } else if (actType === 'captureDevices') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Capture State (Slot: ' + esc(cfg.slot || 'default') + ')</span></div>');
    } else if (actType === 'restoreDevices') {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Restore State (Slot: ' + esc(cfg.slot || 'default') + ')</span></div>');
    } else if (actType === 'cancelPendingWaits') {
      var cwTarget = cfg.targetFlowId ? (state.flows || []).find(function(x) { return Number(x.id) === Number(cfg.targetFlowId); }) : null;
      var cwLbl = cfg.targetFlowId ? ('Cancel Waits on ' + (cwTarget ? (cwTarget.name + ' (#' + cwTarget.id + ')') : ('Flow #' + cfg.targetFlowId))) : 'Cancel Pending Waits (Self)';
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>' + esc(cwLbl) + '</span></div>');
    } else if (actType === 'setMode') {
      var mTarget = cfg.modeId !== undefined && cfg.modeId !== null && cfg.modeId !== '' ? modeLabel(cfg.modeId) : (cfg.modeName ? modeLabel(cfg.modeName) : '(Select mode)');
      var mCurParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveCurMode()) ? (' <span class="hfb-dev-val">(' + esc(getEffectiveCurMode()) + ')</span>') : '';
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set System Mode: ' + esc(mTarget) + mCurParen + '</span></div>');
    } else if (actType === 'setHsm') {
      var hsmCurParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveHsmStatus()) ? (' <span class="hfb-dev-val">(' + esc(stateValueLabel(getEffectiveHsmStatus())) + ')</span>') : '';
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set HSM: ' + esc(stateValueLabel(cfg.operation || 'disarm')) + hsmCurParen + '</span></div>');
    } else if (actType === 'runFlow') {
      var rOpVerb = humanizeCamel(cfg.operation || 'run');
      if (cfg.targetType === 'ruleMachine') {
        var rmHit = (state.rmRules || []).find(function(x) { return Number(x.id) === Number(cfg.targetFlowId); });
        var rmLbl = rmHit ? (rmHit.name + ' (RM #' + rmHit.id + ')') : ('RM Rule #' + (cfg.targetFlowId || '?'));
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>' + esc(rOpVerb + ': ' + rmLbl) + '</span></div>');
      } else {
        var targetR = (state.flows || []).find(function(x) { return Number(x.id) === Number(cfg.targetFlowId); });
        var rLbl = targetR ? (targetR.name + ' (#' + targetR.id + ')') : (cfg.targetFlowId ? ('Flow #' + cfg.targetFlowId) : '(Select flow)');
        lines.push('<div class="hfb-sub-line">' + pfx + '<span>' + esc(rOpVerb + ' Flow: ' + rLbl) + '</span></div>');
      }
    } else if (actType === 'repeatAction') {
      var ivSec = ((Number(cfg.hours || 0) * 3600) + (Number(cfg.minutes || 0) * 60) + Number(cfg.seconds || 0)) || Number(cfg.intervalSeconds || 0);
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Repeat Every: ' + esc(formatDurationVerbose(ivSec)) + '</span></div>');
      if (cfg.maxIterations) lines.push('<div class="hfb-sub-line"><span>Max Repeats: ' + esc(cfg.maxIterations) + '</span></div>');
    } else {
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>' + esc(actionTypeLabel(actType)) + '</span></div>');
    }
    if (cfg.delaySeconds && Number(cfg.delaySeconds) > 0) {
      lines.push('<div class="hfb-sub-line"><span style="color:var(--hfb-muted);">Delay Before: ' + esc(formatDurationVerbose(cfg.delaySeconds)) + '</span></div>');
    }
    if (cfg.autoOffSeconds && Number(cfg.autoOffSeconds) > 0) {
      lines.push('<div class="hfb-sub-line"><span style="color:var(--hfb-muted);">Auto-Off After: ' + esc(formatDurationVerbose(cfg.autoOffSeconds)) + '</span></div>');
    }
    if (needsDevs) {
      var actDevOp = (cfg.randomPick || Number(cfg.randomPickCount || 0) > 0) ? 'OR' : 'AND';
      lines.push(renderDeviceLinesHtml(cfg.deviceIds || [], 'action:' + actType, actDevOp));
    }
    var out = topDivider + '<div class="hfb-sub-group">' + lines.join('') + '</div>';
    if (actType === 'repeatAction') {
      if (cfg.useLoopPort) {
        out += renderOpDividerHtml('LOOP') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Connected LOOP branch steps</span></div></div>';
      } else if (Array.isArray(cfg.actions) && cfg.actions.length > 0) {
        cfg.actions.forEach(function(ia, iaIdx) {
          if (ia && ia.type) out += renderSingleActionGroupHtml(ia.type, ia.config || ia, iaIdx === 0 ? 'DO' : 'THEN');
        });
      } else if (cfg.action && cfg.action.type) {
        out += renderSingleActionGroupHtml(cfg.action.type, cfg.action.config || cfg.action, 'DO');
      }
      if (cfg.stopWhen && ((Array.isArray(cfg.stopWhen.conditions) && cfg.stopWhen.conditions.length > 0) || (Array.isArray(cfg.stopWhen.groups) && cfg.stopWhen.groups.length > 0))) {
        out += renderOpDividerHtml('UNTIL') + renderConditionListHtml(cfg.stopWhen.conditions || [], cfg.stopWhen.operator || 'all', cfg.stopWhen.groups || []);
      }
    }
    return out;
  }
''' + "\n" + '''
  function renderSingleTriggerSpecHtml(t, cfg) {
    cfg = cfg || {};
    t = t || '';
    if (t === 'timeOfDay') {
      if (cfg.timeSource === 'variable' || cfg.timeVariable) {
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Time of Day: GlobalVar &ldquo;' + esc(cfg.timeVariable || '?') + '&rdquo;' + formatVarLiveParen('global', cfg.timeVariable) + '</span></div></div>';
      }
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Time of Day: ' + esc(formatClockForHub(cfg.time || '00:00')) + '</span></div></div>';
    }
    if (t === 'periodic') {
      if (cfg.cronExpression) {
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Cron Schedule: <code>' + esc(cfg.cronExpression) + '</code></span></div></div>';
      }
      var pUnit = cfg.everyUnit || 'minutes';
      var pAtSfx = '';
      if (pUnit === 'hours' && cfg.atMinute !== undefined && cfg.atMinute !== null && cfg.atMinute !== '') {
        var pMinNum = Math.max(0, Math.min(59, parseInt(cfg.atMinute, 10) || 0));
        pAtSfx = ' at :' + (pMinNum < 10 ? '0' : '') + pMinNum;
      } else if (pUnit === 'days' && cfg.atTime) {
        pAtSfx = ' at ' + formatClockForHub(String(cfg.atTime));
      }
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Periodic: Every ' + esc(cfg.everyValue || 5) + ' ' + esc(pUnit) + esc(pAtSfx) + '</span></div></div>';
    }
    if (t === 'sunriseSunset') {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Solar Event: ' + esc(formatTimePointVerbose(cfg.anchor || 'sunset', '00:00', cfg.offsetMinutes)) + '</span></div></div>';
    }
    if (t === 'systemStart') {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Fires when Hubitat hub boots up</span></div></div>';
    }
    if (t === 'systemMode') {
      var mList = Array.isArray(cfg.modeIds) && cfg.modeIds.length ? cfg.modeIds : (Array.isArray(cfg.modes) ? cfg.modes : []);
      var fromList = Array.isArray(cfg.fromModes) && cfg.fromModes.length ? cfg.fromModes : (Array.isArray(cfg.fromModeIds) ? cfg.fromModeIds : []);
      var fromNote = fromList.length > 0 ? (' (From: ' + esc(fromList.map(modeLabel).join(', ')) + ')') : '';
      var trigModeParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveCurMode()) ? (' <span class="hfb-dev-val">(' + esc(getEffectiveCurMode()) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>System Mode becomes' + (cfg.negate ? ' NOT' : '') + fromNote + trigModeParen + ':</span></div>' + renderValueItemsHtml(mList.map(modeLabel), '(No modes selected)', cfg.negate ? 'AND' : 'OR') + '</div>';
    }
    if (t === 'hsmStatus') {
      var hsList = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
      var trigHsmParen = (state.showLiveValues && !state.suppressLiveInDiff && getEffectiveHsmStatus()) ? (' <span class="hfb-dev-val">(' + esc(stateValueLabel(getEffectiveHsmStatus())) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>HSM Status becomes' + trigHsmParen + ':</span></div>' + renderValueItemsHtml(hsList.map(stateValueLabel), '(No HSM status selected)', 'OR') + '</div>';
    }
    if (t === 'hsmAlert') {
      var haList = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : ['any']);
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>HSM Alert triggered:</span></div>' + renderValueItemsHtml(haList.map(stateValueLabel), '(No HSM alert selected)', 'OR') + '</div>';
    }
    if (t === 'variable') {
      var tvNm = cfg.varName || '(Select Global Variable)';
      var tvOp = cfg.operator || 'changes';
      var tvDesc = (tvOp === 'changes' || tvOp === 'any')
        ? 'changes'
        : (opSymbol(tvOp) + ' ' + (cfg.compareSource === 'variable'
            ? (((cfg.compareScope || 'local') === 'global' ? 'GlobalVar ' : 'LocalVar ') + (cfg.compareVarName || '?'))
            : (cfg.compareSource === 'device' ? (devLabel(cfg.compareDeviceId) + '.' + (cfg.compareAttribute || 'switch')) : String(cfg.value !== undefined ? cfg.value : ''))));
      var tvHtml = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>GlobalVar &ldquo;' + esc(tvNm) + '&rdquo;' + formatVarLiveParen('global', cfg.varName) + ' ' + esc(tvDesc) + '</span></div></div>';
      if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
        tvHtml += renderOpDividerHtml('WAIT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div></div>';
      }
      return tvHtml;
    }
    if (t === 'customAttribute') {
      var caAttr = cfg.attribute || '(attribute)';
      var caTrigOp = cfg.operator || 'eq';
      var caTrigHdr = (caTrigOp === 'changes') ? (caAttr + ' changes') : (caAttr + ' ' + opSymbol(caTrigOp) + ' ' + (cfg.value !== undefined ? cfg.value : ''));
      var caTrigJoin = (cfg.matchMode === 'all') ? 'AND' : 'OR';
      var caTrigHtml = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(caTrigHdr) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], cfg.attribute || null, caTrigJoin) + '</div>';
      if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
        caTrigHtml += renderOpDividerHtml('WAIT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div></div>';
      }
      return caTrigHtml;
    }
    if (t === 'deviceHealth') {
      var dhParts = [];
      if (cfg.checkOffline !== false) dhParts.push('Offline');
      var dhHrs = Number(cfg.inactiveHours || 0);
      var dhMins = Number(cfg.inactiveMinutes || 0);
      if (dhHrs > 0 || dhMins > 0) dhParts.push('Inactive >= ' + (dhHrs > 0 ? (dhHrs + 'h ') : '') + (dhMins > 0 ? (dhMins + 'm') : ''));
      var dhHdr = 'Device Health: ' + (dhParts.join(' or ') || 'Offline');
      return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(dhHdr.trim()) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], 'healthStatus', 'OR') + '</div>';
    }
    if (NUMERIC_TYPES_LIST.indexOf(t) !== -1) {
      var hdrT = (cfg.operator === 'changes')
        ? (triggerTypeLabel(t) + ' changes')
        : (triggerTypeLabel(t) + ' ' + opSymbol(cfg.operator || 'lte') + ' ' + (cfg.value !== undefined ? cfg.value : ''));
      if (t === 'level' && (cfg.eventType === 'physical' || cfg.eventType === 'digital')) {
        hdrT += ' [' + (cfg.eventType === 'physical' ? 'Physical Only' : 'Digital Only') + ']';
      }
      var numTrigJoin = (cfg.matchMode === 'all') ? 'AND' : 'OR';
      var numTrigHtml = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(hdrT) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], t, numTrigJoin) + '</div>';
      if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
        numTrigHtml += renderOpDividerHtml('WAIT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div></div>';
      }
      return numTrigHtml;
    }
    var trigEvtAttr = (t === 'button') ? (cfg.event || 'pushed') : t;
    var evtHeadline = (cfg.event === 'any' || cfg.event === 'changes')
      ? (triggerTypeLabel(t) + ' changes')
      : (triggerTypeLabel(t) + ' becomes ' + stateValueLabel(cfg.event || (t === 'button' ? 'pushed' : 'active')));
    if (t === 'switch' && (cfg.eventType === 'physical' || cfg.eventType === 'digital')) {
      evtHeadline += ' [' + (cfg.eventType === 'physical' ? 'Physical Only' : 'Digital Only') + ']';
    }
    if (t === 'button') evtHeadline += (cfg.buttonNumber ? (' (Button #' + cfg.buttonNumber + ')') : ' (Any Button)');
    if (t === 'lock' && (cfg.anyLockCode || (Array.isArray(cfg.lockCodes) && cfg.lockCodes.length > 0))) {
      evtHeadline += ' [Code: ' + (cfg.anyLockCode ? 'Any' : cfg.lockCodes.join(', ')) + ']';
    }
    var binTrigJoin = (t === 'button') ? 'OR' : ((cfg.matchMode === 'all') ? 'AND' : 'OR');
    var htmlTrig = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(evtHeadline) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], trigEvtAttr, binTrigJoin) + '</div>';
    if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
      htmlTrig += renderOpDividerHtml('WAIT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div></div>';
    }
    return htmlTrig;
  }

  function renderNodeBodyHtml(n) {
    if (!n) return '';
    var cfg = n.config || {};
    var t = n.type || '';
    if (n.kind === 'trigger') {
      var trigOut = renderSingleTriggerSpecHtml(t, cfg);
      var addTrigs = Array.isArray(cfg.additionalTriggers) ? cfg.additionalTriggers : [];
      var trigJoinOp = (cfg.triggerOperator === 'all') ? 'AND' : 'OR';
      addTrigs.forEach(function(sub) {
        if (sub && typeof sub === 'object') {
          trigOut += renderOpDividerHtml(trigJoinOp) + renderSingleTriggerSpecHtml(sub.type || '', sub.config || {});
        }
      });
      return trigOut;
    }
    if (n.kind === 'wait') {
      if (t === 'delay') {
        if (cfg.secondsVar) {
          return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Delay (sec): ' + formatVarRefInline(cfg.secondsVar) + '</span></div></div>';
        }
        var dSec = (Number(cfg.hours || 0) * 3600) + (Number(cfg.minutes || 0) * 60) + Number(cfg.seconds || 0);
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Fixed Delay: ' + esc(formatDurationVerbose(dSec)) + '</span></div></div>';
      }
      if (t === 'waitUntilTime') {
        if (cfg.timeType === 'variable' || cfg.timeVariable) {
          return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Wait Until: GlobalVar &ldquo;' + esc(cfg.timeVariable || '?') + '&rdquo;' + formatVarLiveParen('global', cfg.timeVariable) + '</span></div></div>';
        }
        var pt = formatTimePointVerbose(cfg.timeType || 'clock', cfg.time || '23:00', cfg.offsetMinutes);
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Wait Until: ' + esc(pt) + '</span></div></div>';
      }
      if (t === 'waitForEvent') {
        var weHtml = renderSingleTriggerSpecHtml(cfg.eventType || 'switch', cfg);
        if (cfg.timeoutSeconds && Number(cfg.timeoutSeconds) > 0) {
          weHtml += renderOpDividerHtml('TIMEOUT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Timeout: ' + esc(formatDurationVerbose(cfg.timeoutSeconds)) + '</span></div></div>';
        }
        return weHtml;
      }
      var wHtml = renderConditionListHtml(cfg.conditions || [], cfg.operator || 'all', cfg.groups || []);
      var modeStaysParts = [];
      if (cfg.staysByMode && typeof cfg.staysByMode === 'object') {
        var seenModeKeys = {};
        sortByAlphaLabel(state.modes || [], function(m) { return m.name; }).forEach(function(m) {
          var rawOv = cfg.staysByMode[String(m.id)] !== undefined ? cfg.staysByMode[String(m.id)] : cfg.staysByMode[m.name];
          seenModeKeys[String(m.id)] = true;
          seenModeKeys[String(m.name)] = true;
          if (rawOv !== undefined && rawOv !== null && String(rawOv).trim() !== '' && !isNaN(Number(rawOv)) && Number(rawOv) >= 0) {
            modeStaysParts.push(m.name + ': ' + (Number(rawOv) > 0 ? formatDurationVerbose(Number(rawOv)) : '0s'));
          }
        });
        Object.keys(cfg.staysByMode).sort(function(a, b) {
          return String(a).localeCompare(String(b), 'da', { numeric: true, sensitivity: 'base' });
        }).forEach(function(mk) {
          if (seenModeKeys[mk]) return;
          var rawOv2 = cfg.staysByMode[mk];
          if (rawOv2 !== undefined && rawOv2 !== null && String(rawOv2).trim() !== '' && !isNaN(Number(rawOv2)) && Number(rawOv2) >= 0) {
            modeStaysParts.push(modeLabel(mk) + ': ' + (Number(rawOv2) > 0 ? formatDurationVerbose(Number(rawOv2)) : '0s'));
          }
        });
      }
      var baseStaysSec = Number(cfg.staysSeconds || 0);
      if (baseStaysSec > 0 || modeStaysParts.length > 0) {
        var staysTxt = (baseStaysSec > 0 ? formatDurationVerbose(baseStaysSec) : '0s') + (modeStaysParts.length > 0 ? (' (' + modeStaysParts.join(', ') + ')') : '');
        wHtml += renderOpDividerHtml('WAIT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Stays That Way: ' + esc(staysTxt) + '</span></div></div>';
      }
      if (cfg.timeoutSeconds && Number(cfg.timeoutSeconds) > 0) {
        wHtml += renderOpDividerHtml('TIMEOUT') + '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Timeout: ' + esc(formatDurationVerbose(cfg.timeoutSeconds)) + '</span></div></div>';
      }
      return wHtml;
    }
    if (n.kind === 'decision') {
      var brs = Array.isArray(cfg.branches) ? cfg.branches : [];
      var bParts = brs.map(function(b, idx) {
        var bName = b.label || (idx === 0 ? 'IF' : ('ELSE-IF #' + idx));
        var totalCondItems = (Array.isArray(b.conditions) ? b.conditions.length : 0) + (Array.isArray(b.groups) ? b.groups.length : 0);
        var inner = totalCondItems > 0
          ? renderConditionListHtml(b.conditions || [], b.operator || 'all', b.groups || [])
          : '<div class="hfb-sub-group"><div class="hfb-sub-line">(No conditions)</div></div>';
        return renderOpDividerHtml(bName) + inner;
      });
      return bParts.join('');
    }
    if (n.kind === 'action') {
      var actOut = renderSingleActionGroupHtml(t, cfg, '');
      var addActs = Array.isArray(cfg.additionalActions) ? cfg.additionalActions : [];
      addActs.forEach(function(sub) {
        if (sub && typeof sub === 'object' && sub.type) {
          actOut += renderSingleActionGroupHtml(sub.type, sub.config || {}, 'THEN');
        }
      });
      return actOut;
    }
    return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + esc(kindLabel(n.kind)) + '</div></div>';
  }

  function loadBootstrap() {
    var bootFid = CFG.initialFlowId || '';
    if (!bootFid && !CFG.embed) {
      try {
        var urlFid = new URLSearchParams(window.location.search).get('flowId');
        bootFid = urlFid || localStorage.getItem(hfbLastFlowKey) || '';
      } catch (eUf) {}
    }
    apiGet('/api/bootstrap', { flowId: bootFid }).then(function(res) {
      if (!res || !res.success) {
        showBanner((res && res.error) || 'Failed to load Hub Flow Builder bootstrap', 'err');
        return;
      }
      state.devices = res.devices || [];
      state.deviceMap = {};
      state.devices.forEach(function(d) { state.deviceMap[String(d.id)] = d; });
      state.modes = res.modes || [];
      state.hubVariables = res.hubVariables || [];
      state.rmRules = res.rmRules || [];
      state.curMode = res.curMode || '';
      state.hsmStatus = res.hsmStatus || 'disarmed';
      if (res.hubTimeFormat) state.hubTimeFormat = String(res.hubTimeFormat);
      if (res.hubTimeZone) state.hubTimeZone = String(res.hubTimeZone);
      if (res.sunriseHHmm) state.sunriseHHmm = String(res.sunriseHHmm);
      if (res.sunsetHHmm) state.sunsetHHmm = String(res.sunsetHHmm);
      if (res.globalRebootPolicy) state.globalRebootPolicy = String(res.globalRebootPolicy);
      if (res.showLiveValues !== undefined) state.showLiveValues = Boolean(res.showLiveValues);
      if (res.verboseStatusLabels !== undefined) state.verboseStatusLabels = Boolean(res.verboseStatusLabels);
      else if (res.summary && res.summary.verboseStatusLabels !== undefined) state.verboseStatusLabels = Boolean(res.summary.verboseStatusLabels);
      if (res.singleLaneCanvasMode !== undefined) state.singleLaneCanvasMode = Boolean(res.singleLaneCanvasMode);
      else if (res.summary && res.summary.singleLaneCanvasMode !== undefined) state.singleLaneCanvasMode = Boolean(res.summary.singleLaneCanvasMode);
      if (res.flowHistoryEnabled !== undefined) state.flowHistoryEnabled = Boolean(res.flowHistoryEnabled);
      else if (res.summary && res.summary.flowHistoryEnabled !== undefined) state.flowHistoryEnabled = Boolean(res.summary.flowHistoryEnabled);
      state.flows = (res.summary && res.summary.flows) ? res.summary.flows : [];
      renderFlowSidebar();
      if (res.activeFlow && res.activeFlow.success) {
        applyLoadedFlow(res.activeFlow);
      } else {
        syncToolbar();
        renderEmptyCanvas();
      }
    });
  }

  function applyLoadedFlow(r) {
    state.activeFlowId = r.id;
    state.activeFlowName = r.name || ('Flow #' + r.id);
    state.activeFlowVersion = Number(r.flowVersion || 1);
    state.activeFlowOrigin = r.origin || (r.document && r.document.origin) || 'Manually';
    state.activeFlowCreatedAt = r.createdAt || (r.document && r.document.createdAt) || null;
    state.activeFlowLastModifiedAt = r.lastModifiedAt || r.updatedAt || state.activeFlowCreatedAt || null;
    state.promptedExternalModKey = String(state.activeFlowLastModifiedAt || 0) + '_' + String(state.activeFlowVersion || 1);
    state.activeFlowLastTriggeredAt = r.lastTriggeredAt || null;
    state.activeFlowRunCount = Number(r.runCount || 0);
    state.activeFlowNextScheduleEpoch = r.nextScheduleEpoch || null;
    state.activeFlowNextScheduleLabel = r.nextScheduleLabel || null;
    state.activeFlowConfiguredSchedules = Array.isArray(r.configuredSchedules) ? r.configuredSchedules : [];
    state.savedName = state.activeFlowName;
    state.paused = Boolean(r.paused);
    state.doc = JSON.parse(JSON.stringify(r.document || { version: 1, origin: state.activeFlowOrigin, retriggerMode: 'restart', rebootPolicy: 'default', logging: ['triggers','actions'], localVariables: [], requiredExpression: { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] }, nodes: [], edges: [] }));
    if (!state.doc.rebootPolicy) state.doc.rebootPolicy = 'default';
    if (!Array.isArray(state.doc.localVariables)) state.doc.localVariables = [];
    if (!state.doc.origin) state.doc.origin = state.activeFlowOrigin;
    if (!state.doc.createdAt && state.activeFlowCreatedAt) state.doc.createdAt = state.activeFlowCreatedAt;
    state.savedDoc = JSON.parse(JSON.stringify(state.doc));
    state.localVariableValues = r.localVariableValues || {};
    if (Array.isArray(r.hubVariables)) state.hubVariables = r.hubVariables;
    state.liveStatus = r.liveStatus || null;
    state.recentTrace = r.recentTrace || [];
    state.lastSeenExecSeq = Number(r.lastExecSeq || 0);
    state.lastLiteStatusRev = '';
    state.liveExecQueue = [];
    state.liveExecAnimNodeId = null;
    state.liveExecAnimPort = null;
    if (typeof resetLiveExecGlowTimer === 'function') resetLiveExecGlowTimer();
    state.lastStatusSig = JSON.stringify({ p: state.paused, ls: state.liveStatus });
    state.simulatedIds = {};
    state.simulatedEdges = {};
    state.simStepNums = {};
    state.simCursorId = null;
    state.simWaitingId = null;
    if (typeof closeInteractiveSimulator === 'function') closeInteractiveSimulator(true);
    cleanupCanvasPrimeDropdowns(document.getElementById('inspectorBody'));
    state.selectedNodeId = null;
    setDirty(false);
    var insDrwEl = document.getElementById('inspectorDrawer');
    if (insDrwEl) insDrwEl.style.display = 'none';
    if (!CFG.embed && r && r.id != null) {
      try { localStorage.setItem(hfbLastFlowKey, String(r.id)); } catch (eLf) {}
      try {
        var curUrl = new URL(window.location.href);
        if (curUrl.searchParams.get('flowId') !== String(r.id)) {
          curUrl.searchParams.set('flowId', String(r.id));
          window.history.replaceState(null, '', curUrl.toString());
        }
      } catch (eUrl) {}
    }
    syncToolbar();
    renderFlowSidebar();
    var emptyTrig = (!CFG.embed && state.doc && Array.isArray(state.doc.nodes) && state.doc.nodes.length <= 2)
      ? state.doc.nodes.find(function(n) { return n && n.kind === 'trigger' && Array.isArray(n.config && n.config.deviceIds) && n.config.deviceIds.length === 0; })
      : null;
    if (emptyTrig) {
      state.selectedNodeId = emptyTrig.id;
      renderCanvas();
      if (typeof openInspector === 'function') openInspector(emptyTrig.id);
      centerFlowInViewport(false);
    } else {
      renderCanvas();
      centerFlowInViewport(false);
    }
  }
'''
}
