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
        return render(status: 401, contentType: "text/html", data: "<h3>401 Unauthorized — Invalid or missing OAuth access_token.</h3>")
    }
    String tokenSafe = (params.access_token ?: "").toString().replace("'", "")
    String initFlowId = (params.flowId && params.flowId.toString().isLong()) ? params.flowId.toString() : ""
    Boolean isEmbed = (params.embed?.toString()?.toLowerCase() in ["1", "true"])
    String forcedDir = (params.dir?.toString()?.toUpperCase() in ["TB", "LR"]) ? params.dir.toString().toUpperCase() : ""
    String forcedTheme = (params.theme?.toString()?.toLowerCase() in ["light", "dark"]) ? params.theme.toString().toLowerCase() : ""
    String apiBase = "/apps/api/${app.id}"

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
  <aside class="hfb-sidebar">
    <div class="hfb-brand">
      <div class="hfb-brand-title"><i class="fa-regular fa-diagram-project"></i> <span>Hub Flow Builder</span></div>
      <a href="${parentMainHref}" class="hfb-icon-btn" title="Back to Hub Flow Builder" style="text-decoration:none;display:inline-flex;align-items:center;justify-content:center;"><i class="fa-regular fa-arrow-left"></i></a>
    </div>
    <div class="hfb-side-actions">
      <div class="hfb-search-wrap">
        <i class="fa-regular fa-magnifying-glass hfb-search-icon" aria-hidden="true"></i>
        <input id="flowSearchInput" type="text" class="hfb-input hfb-search-in" placeholder="Filter flows..." aria-label="Filter flows">
        <button id="flowSearchClearBtn" type="button" class="hfb-search-clear" title="Clear filter" aria-label="Clear filter"><i class="fa-regular fa-xmark"></i></button>
      </div>
      <button id="newFlowBtn" class="hfb-btn hfb-btn-primary w-full"><i class="fa-regular fa-plus"></i> New Flow</button>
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
        <button id="toolbarVersionBadge" type="button" class="hfb-ver-badge" style="display:none;" title="Flow Version History — click to compare or revert"><i class="fa-regular fa-rotate-left" style="font-size:10.5px;"></i> <span id="toolbarVersionText">v1</span></button>
        <button id="dirtyIndicator" type="button" class="hfb-dirty-pill" style="display:none;" title="Click to review unsaved changes"></button>
      </div>
      <div class="hfb-toolbar-right">
        <div id="actionsWrap" class="hfb-menu-wrap">
          <button id="actionsBtn" type="button" class="hfb-btn hfb-btn-ghost" aria-haspopup="menu" aria-expanded="false">
            <i class="fa-regular fa-bolt"></i> <span>Actions</span> <i class="fa-regular fa-chevron-down hfb-menu-caret"></i>
          </button>
          <div id="actionsMenu" class="hfb-menu-dropdown" role="menu" style="display:none;">
            <div class="hfb-menu-hdr">Flow</div>
            <button id="runNowBtn" type="button" class="hfb-menu-item" role="menuitem" title="Run Flow Actions Now">
              <i class="fa-regular fa-play"></i> <span>Run</span>
            </button>
            <button id="simulateBtn" type="button" class="hfb-menu-item" role="menuitem" title="Dry-Run Simulate Path Without Changing Devices">
              <i class="fa-regular fa-flask"></i> <span>Simulate</span>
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
          <button id="zoomOutBtn" type="button" class="hfb-icon-btn" title="Zoom Out">-</button>
          <span id="zoomPctLabel" class="hfb-zoom-lbl">100%</span>
          <button id="zoomInBtn" type="button" class="hfb-icon-btn" title="Zoom In">+</button>
          <button id="zoomFitBtn" type="button" class="hfb-icon-btn" title="Reset View">Fit</button>
          <span class="hfb-zoom-sep" aria-hidden="true"></span>
          <button id="layoutDirBtn" type="button" class="hfb-icon-btn hfb-zoom-dir-btn" title="Switch Top-Down / Left-Right Layout"><i class="fa-regular fa-arrows-up-down-left-right"></i> <span id="layoutDirLabel">Top-Down</span></button>
        </div>
      </div>

      <aside id="inspectorDrawer" class="hfb-inspector" style="display:none;">
        <div class="hfb-inspector-hdr">
          <div id="inspectorTitle" class="font-bold hfb-title-with-icon"><i class="fa-regular fa-sliders"></i> <span>Configure Step</span></div>
          <button id="closeInspectorBtn" class="hfb-icon-btn">&times;</button>
        </div>
        <div class="hfb-inspector-main">
          <div id="inspectorBody" class="hfb-inspector-body"></div>
          <section id="inspectorStepActions" class="hfb-step-actions" aria-label="Step actions">
            <button id="stepActionsToggleBtn" type="button" class="hfb-attr-hdr" aria-expanded="false">
              <span class="hfb-attr-hdr-left"><i class="fa-regular fa-bolt"></i> <span>Step actions</span></span>
              <i class="fa-regular fa-chevron-up hfb-attr-chevron"></i>
            </button>
            <div id="stepActionsBody" class="hfb-step-actions-body">
              <button id="insToggleDisableBtn" type="button" class="hfb-btn w-full"><i id="insToggleDisableIco" class="fa-regular fa-ban"></i> <span id="insToggleDisableLbl">Disable</span></button>
              <button id="insExecuteStepBtn" type="button" class="hfb-btn hfb-btn-primary w-full"><i class="fa-regular fa-play"></i> <span id="insExecuteStepLbl">Execute</span></button>
              <button id="insDeleteNodeBtn" type="button" class="hfb-btn hfb-btn-danger w-full"><i class="fa-regular fa-trash-can"></i> <span>Delete</span></button>
            </div>
          </section>
        </div>
      </aside>
    </div>
  </main>
</div>

<div id="modalBackdrop" class="hfb-modal-backdrop" style="display:none;">
  <div class="hfb-modal">
    <div class="hfb-modal-hdr">
      <div id="modalTitle" class="font-bold">Modal</div>
      <button id="modalCloseBtn" class="hfb-icon-btn">&times;</button>
    </div>
    <div id="modalBody" class="hfb-modal-body"></div>
    <div id="modalFooter" class="hfb-modal-ftr"></div>
  </div>
</div>

<div id="confirmBackdrop" class="hfb-modal-backdrop" style="display:none;z-index:1100;">
  <div class="hfb-modal" style="width:min(460px,92vw);">
    <div class="hfb-modal-hdr">
      <div id="confirmModalTitle" class="font-bold">Confirmation</div>
      <button id="confirmModalCloseBtn" type="button" class="hfb-icon-btn" aria-label="Close">&times;</button>
    </div>
    <div id="confirmModalBody" class="hfb-modal-body" style="display:flex;align-items:flex-start;gap:12px;line-height:1.5;"></div>
    <div id="confirmModalFooter" class="hfb-modal-ftr" style="justify-content:flex-end;"></div>
  </div>
</div>

<script>
window.HFB_CONFIG = {
  parentAppId: '${app.id ?: ""}',
  apiBase: '${apiBase}',
  accessToken: '${tokenSafe}',
  initialFlowId: '${initFlowId}',
  embed: ${isEmbed},
  forcedDir: '${forcedDir}',
  forcedTheme: '${forcedTheme}',
  showLiveValues: ${isShowCanvasLiveValues()}
};
</script>
${canvasJsTag}
</body>
</html>""")

    return render(contentType: "text/html", data: html)
}

String getCanvasCss() {
    return getCachedStaticString("canvasCss_v8") {
        '''
:root, [data-theme="light"], [data-hubitat-theme="light"] {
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
.hfb-shell.is-embed .hfb-sidebar, .hfb-shell.is-embed .hfb-toolbar, .hfb-shell.is-embed .hfb-inspector { display: none !important; }
.hfb-shell.is-embed .hfb-node { cursor: default; }
.hfb-shell.is-embed .hfb-node:hover { border-color: var(--hfb-border); }
.hfb-shell.is-embed .hfb-zoom-bar { left: 12px; bottom: 12px; opacity: 0.96; }
.hfb-sidebar { width: 440px; min-width: 340px; max-width: 38vw; flex-shrink: 0; margin: 0; padding: 0; border-top: 0; background: var(--hfb-surface); border-right: 1px solid var(--hfb-border); display: flex; flex-direction: column; position: relative; overflow: hidden; }
.hfb-brand { height: 58px; min-height: 58px; max-height: 58px; margin: 0; padding: 0 16px; border-top: 0; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; flex-shrink: 0; box-sizing: border-box; }
.hfb-brand-title { font-weight: 700; font-size: 16px; line-height: 1.25; margin: 0; display: flex; align-items: center; gap: 8px; color: var(--hfb-text); }
.hfb-brand-title > i { color: var(--hfb-accent); }
.hfb-side-actions { padding: 12px; display: flex; flex-direction: column; gap: 8px; border-bottom: 1px solid var(--hfb-border); flex-shrink: 0; z-index: 5; background: var(--hfb-surface); }
.hfb-search-wrap { position: relative; display: flex; align-items: center; width: 100%; }
.hfb-search-icon { position: absolute; left: 0.8rem; color: var(--hfb-muted); font-size: 0.82rem; pointer-events: none; z-index: 2; }
#flowSearchInput, .hfb-search-in { height: 2.2rem !important; min-height: 2.2rem !important; font-size: 0.875rem !important; border-radius: 1.5rem !important; padding: 0.35rem 1.9rem 0.35rem 2.25rem !important; }
.hfb-search-clear { position: absolute; right: 0.5rem; background: transparent; border: none; color: var(--hfb-muted); cursor: pointer; padding: 0.2rem; display: none; align-items: center; justify-content: center; font-size: 0.82rem; line-height: 1; }
.hfb-search-clear:hover { color: var(--hfb-text); }
.hfb-side-body { flex: 1; min-height: 0; position: relative; display: flex; flex-direction: column; overflow: hidden; }
.hfb-flow-list { flex: 1; overflow-y: auto; padding: 10px 10px 56px 10px; display: flex; flex-direction: column; gap: 6px; position: relative; z-index: 1; }
.hfb-flow-item { padding: 8px 12px; border-radius: var(--border-radius, 0.5rem); border: 1px solid var(--hfb-border); background: var(--hfb-surface); cursor: pointer; transition: border-color 0.14s ease, background-color 0.14s ease; }
.hfb-flow-item:hover { border-color: var(--hfb-accent); background: var(--hfb-hover); }
.hfb-flow-item.active { border-color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-flow-item-hdr { display: flex; align-items: center; gap: 8px; margin: 0; min-width: 0; flex-wrap: nowrap; }
.hfb-flow-item-title { font-weight: 600; font-size: 0.875rem; margin: 0; color: var(--hfb-text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; flex: 1 1 auto; min-width: 0; }
.hfb-flow-status-btn { width: 26px; min-width: 26px; max-width: 26px; height: 26px; padding: 0; margin: 0; border: 1.5px solid transparent; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; cursor: pointer; font-size: 11px; line-height: 1; outline: none; user-select: none; transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease; }
.hfb-toolbar-status-btn { width: 28px; min-width: 28px; max-width: 28px; height: 28px; font-size: 11.5px; }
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
.hfb-attr-hdr { width: 100%; padding: 9px 13px; border: 0; border-bottom: 1px solid transparent; background: var(--hfb-surface); color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 12.5px; font-weight: 700; display: flex; align-items: center; justify-content: space-between; gap: 8px; cursor: pointer; flex-shrink: 0; transition: background-color 0.14s ease; }
.hfb-attr-hdr:hover { background: var(--hfb-hover); }
.hfb-attr-panel.is-open .hfb-attr-hdr { border-bottom-color: var(--hfb-border); }
.hfb-attr-hdr-left { display: inline-flex; align-items: center; gap: 7px; }
.hfb-attr-hdr-left > i { color: var(--hfb-accent); }
.hfb-attr-chevron { font-size: 11px; color: var(--hfb-muted); transition: transform 0.16s ease; }
.hfb-attr-panel.is-open .hfb-attr-chevron { transform: rotate(180deg); }
.hfb-attr-body { flex: 1; min-height: 0; overflow-y: auto; padding: 10px 13px 11px 13px; display: none; flex-direction: column; gap: 9px; font-size: 12px; }
.hfb-attr-panel.is-open .hfb-attr-body { display: flex; }
.hfb-attr-group { display: flex; flex-direction: column; gap: 7px; }
.hfb-attr-group + .hfb-attr-group { padding-top: 8px; border-top: 1px dashed var(--hfb-border); }
.hfb-attr-ftr { padding: 8px 13px 10px 13px; border-top: 1px solid var(--hfb-border); background: var(--hfb-surface); display: none; flex-shrink: 0; }
.hfb-attr-panel.is-open .hfb-attr-ftr { display: block; }
.hfb-attr-ftr-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.hfb-attr-row { display: flex; flex-direction: column; gap: 3px; }
.hfb-attr-lbl { font-size: 10.5px; font-weight: 700; color: var(--hfb-muted); text-transform: uppercase; letter-spacing: 0.03em; display: flex; align-items: center; justify-content: space-between; gap: 6px; }
.hfb-attr-lbl-grp { display: inline-flex; align-items: center; gap: 5px; }
.hfb-attr-plus-btn { width: 18px; min-width: 18px; max-width: 18px; height: 18px; padding: 0; margin: 0; border-radius: 50%; border: 1px solid var(--hfb-border); background: var(--hfb-hover); color: var(--hfb-text); display: inline-flex; align-items: center; justify-content: center; cursor: pointer; font-size: 9.5px; line-height: 1; flex-shrink: 0; transition: background-color 0.12s ease, border-color 0.12s ease, color 0.12s ease; }
.hfb-attr-plus-btn:hover { background: var(--hfb-accent); border-color: var(--hfb-accent); color: #ffffff; }
.hfb-attr-val { font-size: 12px; color: var(--hfb-text); font-weight: 500; word-break: break-word; }
.hfb-attr-chips { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 1px; }
.hfb-attr-chips.is-stacked { flex-direction: column; flex-wrap: nowrap; align-items: flex-start; }
.hfb-attr-chip { display: inline-flex; align-items: center; gap: 4px; padding: 2px 8px; border-radius: 999px; border: 1px solid var(--hfb-border); background: var(--hfb-bg); color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 11.5px; font-weight: 500; text-decoration: none; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; transition: border-color 0.12s ease, color 0.12s ease; }
a.hfb-attr-chip:hover, button.hfb-attr-chip:hover { border-color: var(--hfb-accent); color: var(--hfb-accent); cursor: pointer; }
.hfb-menu-wrap { position: relative; display: inline-flex; }
.hfb-menu-caret { font-size: 10px; opacity: 0.72; margin-left: 1px; transition: transform 0.14s ease; }
.hfb-menu-wrap.is-open .hfb-menu-caret { transform: rotate(180deg); }
.hfb-menu-dropdown { position: absolute; top: calc(100% + 6px); right: 0; min-width: 215px; background: var(--hfb-overlay); border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 5px; box-shadow: var(--hfb-card-shadow), 0 8px 24px rgba(0, 0, 0, 0.16); z-index: 250; display: flex; flex-direction: column; gap: 2px; }
.hfb-menu-item { display: flex; align-items: center; gap: 9px; width: 100%; padding: 8px 11px; border: 0; border-radius: var(--border-radius, 0.375rem); background: transparent; color: var(--hfb-text); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 500; text-align: left; cursor: pointer; white-space: nowrap; transition: background-color 0.12s ease, color 0.12s ease; }
.hfb-menu-item > i { width: 15px; text-align: center; color: var(--hfb-muted); flex-shrink: 0; }
.hfb-menu-item:hover:not(:disabled) { background: var(--hfb-hover); color: var(--hfb-accent); }
.hfb-menu-item:hover:not(:disabled) > i { color: var(--hfb-accent); }
.hfb-menu-item:disabled { opacity: 0.45; cursor: not-allowed; }
.hfb-menu-hdr { padding: 5px 11px 3px 11px; font-size: 10.5px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-muted); user-select: none; }
.hfb-menu-sep { height: 1px; background: var(--hfb-border); margin: 4px 6px; }
''' + "\n" + '''
.hfb-main { flex: 1; margin: 0; padding: 0; border-top: 0; display: flex; flex-direction: column; min-width: 0; }
.hfb-toolbar { height: 58px; min-height: 58px; max-height: 58px; margin: 0; padding: 0 16px; border-top: 0; background: var(--hfb-surface); border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: nowrap; flex-shrink: 0; box-sizing: border-box; }
.hfb-toolbar-left { display: flex; align-items: center; gap: 8px; flex: 1 1 auto; min-width: 0; overflow: hidden; }
.hfb-toolbar-right { display: flex; align-items: center; gap: 8px; flex: 0 0 auto; white-space: nowrap; }
.hfb-title-sizer { display: inline-grid; grid-template-columns: minmax(0, max-content); align-items: center; flex: 0 1 auto; min-width: 160px; max-width: 100%; }
.hfb-title-mirror, .hfb-title-input { grid-area: 1 / 1; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 16px; font-weight: 700; line-height: 1.25; padding: 6px 14px; border-radius: 999px; border: 1px solid transparent; margin: 0; min-width: 0; box-sizing: border-box; }
.hfb-title-mirror { visibility: hidden; white-space: pre; pointer-events: none; overflow: hidden; height: 0; padding-top: 0; padding-bottom: 0; border-top-width: 0; border-bottom-width: 0; }
.hfb-title-input { width: 100%; height: 2.2rem; background: transparent; color: var(--hfb-text); text-overflow: ellipsis; transition: border-color 0.14s ease, background-color 0.14s ease; }
.hfb-title-input:hover:not(:disabled), .hfb-title-input:focus { border-color: var(--hfb-border); background: var(--hfb-bg); outline: none; }
@media (max-width: 860px) { .hfb-toolbar { height: auto; max-height: none; padding: 8px 16px; flex-wrap: wrap; } .hfb-toolbar-right { flex-wrap: wrap; } }
.hfb-input, select.hfb-input { width: 100%; height: 2.2rem; min-height: 2.2rem; background: var(--surface-card, var(--hfb-surface)); color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: 1.5rem; padding: 0.35rem 0.85rem; font-size: 0.875rem; outline: none; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
textarea.hfb-input { width: 100%; height: auto; min-height: 4.5rem; background: var(--surface-card, var(--hfb-surface)); color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: var(--border-radius, 0.5rem); padding: 0.5rem 0.85rem; font-size: 0.875rem; outline: none; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-input:focus, textarea.hfb-input:focus { border-color: var(--hfb-accent); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.p-dropdown.hfb-pv-dropdown { cursor: pointer; user-select: none; display: inline-flex; align-items: center; position: relative; background: var(--surface-card, var(--hfb-surface)); border: 1px solid var(--surface-border, var(--hfb-border)); border-radius: 1.5rem; min-height: 2.2rem; height: 2.2rem; color: var(--text-color, var(--hfb-text)); font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.p-dropdown.hfb-pv-dropdown:hover { border-color: var(--hfb-accent); }
.p-dropdown.hfb-pv-dropdown.p-focus { border-color: var(--hfb-accent); box-shadow: 0 0 0 2px var(--hfb-accent-soft); }
.p-dropdown.hfb-pv-dropdown .p-dropdown-label { flex: 1 1 auto; width: 1%; padding: 0.35rem 0.25rem 0.35rem 0.85rem !important; border: 0 none !important; background: transparent !important; outline: none !important; box-shadow: none !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 0.875rem !important; line-height: 1.3 !important; color: var(--text-color, var(--hfb-text)) !important; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }
.p-dropdown.hfb-pv-dropdown .p-dropdown-trigger { display: flex; align-items: center; justify-content: center; flex-shrink: 0; width: 2rem; color: var(--hfb-muted); }
.p-dropdown-panel .p-dropdown-items { margin: 0 !important; padding: 0.25rem 0 !important; list-style-type: none !important; }
.p-dropdown-panel .p-dropdown-item { cursor: pointer; padding: 0.55rem 0.95rem; margin: 0; border: 0 none; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.hfb-btn { display: inline-flex; align-items: center; justify-content: center; gap: 6px; border-radius: 999px; height: 2.2rem; min-height: 2.2rem; padding: 0 0.85rem; margin: 0; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 600; border: 1px solid var(--hfb-border); background: var(--hfb-surface); color: var(--hfb-text); cursor: pointer; white-space: nowrap; transition: background-color 0.14s ease, border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-btn:hover { background: var(--hfb-hover); border-color: var(--hfb-accent); }
.hfb-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.hfb-btn-primary { background: var(--hfb-accent); border-color: var(--hfb-accent); color: var(--primary-color-text, #ffffff); }
.hfb-btn-primary:hover:not(:disabled) { background: var(--hfb-accent); border-color: var(--hfb-accent); filter: brightness(1.06); }
.hfb-btn-danger { background: var(--red-600, #dc2626); border-color: var(--red-600, #dc2626); color: #ffffff; }
.hfb-btn-danger:hover:not(:disabled) { background: var(--red-700, #b91c1c); border-color: var(--red-700, #b91c1c); color: #ffffff; }
.hfb-btn-ghost { background: var(--hfb-surface); }
.hfb-btn-danger-ghost { background: transparent; color: var(--hfb-err); border-color: color-mix(in srgb, var(--red-500, #ef4444) 32%, transparent); }
.hfb-btn-danger-ghost:hover { background: var(--hfb-err-soft); border-color: var(--hfb-err); }
.hfb-btn-sm { padding: 0 0.7rem; height: 1.95rem; min-height: 1.95rem; font-size: 0.8125rem; }
''' + "\n" + '''
.hfb-icon-btn { display: inline-flex; align-items: center; justify-content: center; gap: 6px; margin: 0; background: var(--hfb-surface); color: var(--hfb-text); border: 1px solid var(--hfb-border); border-radius: 999px; min-width: 2.2rem; height: 2.2rem; padding: 0 0.6rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; cursor: pointer; font-weight: 600; white-space: nowrap; transition: background-color 0.14s ease, border-color 0.14s ease; }
.hfb-icon-btn:hover { background: var(--hfb-hover); border-color: var(--hfb-accent); }
.hfb-pill { font-size: 11px; font-weight: 700; padding: 2px 9px; border-radius: 999px; display: inline-flex; align-items: center; gap: 4px; flex-shrink: 0; white-space: nowrap; }
.hfb-pill-ok { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-pill-warn { background: var(--hfb-warn-soft); color: var(--hfb-warn); }
.hfb-pill-err { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-pill-info { background: var(--hfb-accent-soft); color: var(--hfb-accent); }
.hfb-pill-muted { background: var(--hfb-bg); color: var(--hfb-muted); border: 1px solid var(--hfb-border); }
.hfb-dirty-pill { font-size: 11.5px; font-weight: 700; padding: 4px 11px; margin: 0; border-radius: 999px; border: 1px solid var(--hfb-warn); background: var(--hfb-warn-soft); color: var(--hfb-warn); cursor: pointer; display: inline-flex; align-items: center; gap: 5px; flex-shrink: 0; white-space: nowrap; }
.hfb-dirty-pill:hover { filter: brightness(1.06); }
.hfb-ver-badge { font-size: 11.5px; font-weight: 700; padding: 3px 9px; margin: 0; border-radius: 999px; border: 1px solid var(--hfb-border); background: var(--hfb-bg); color: var(--hfb-muted); cursor: pointer; display: inline-flex; align-items: center; gap: 4px; flex-shrink: 0; white-space: nowrap; transition: border-color 0.14s ease, color 0.14s ease, background-color 0.14s ease; }
.hfb-ver-badge:hover:not(:disabled) { border-color: var(--hfb-accent); color: var(--hfb-accent); background: var(--hfb-accent-soft); }
.hfb-banner { padding: 9px 16px; font-size: 0.875rem; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.hfb-banner.err { background: var(--hfb-err-soft); color: var(--hfb-err); }
.hfb-banner.ok { background: var(--hfb-ok-soft); color: var(--hfb-ok); }
.hfb-banner.info { background: var(--hfb-accent-soft); color: var(--hfb-accent); }
.hfb-workspace { flex: 1; display: flex; position: relative; overflow: hidden; }
.hfb-viewport { flex: 1; position: relative; overflow: hidden; cursor: grab; background-color: var(--hfb-bg); background-image: radial-gradient(var(--hfb-grid) 1.15px, transparent 1.15px); background-size: 22px 22px; }
.hfb-viewport.panning { cursor: grabbing; }
.hfb-stage { position: absolute; top: 0; left: 0; transform-origin: 0 0; }
.hfb-edges-svg { position: absolute; top: 0; left: 0; overflow: visible; pointer-events: none; }
.hfb-nodes-layer { position: absolute; top: 0; left: 0; width: 10000px; height: 10000px; pointer-events: none; }
.hfb-node { position: absolute; width: max-content; min-width: 280px; max-width: 480px; border-radius: var(--border-radius, 0.5rem); background: var(--hfb-surface); border: 1px solid var(--hfb-border); box-shadow: var(--hfb-card-shadow); padding: 11px 14px; cursor: pointer; user-select: none; pointer-events: auto; transition: border-color 0.14s ease, box-shadow 0.14s ease; }
.hfb-node[data-kind="trigger"] { border-left: 3px solid var(--kind-trig-fg); }
.hfb-node[data-kind="decision"] { border-left: 3px solid var(--kind-dec-fg); }
.hfb-node[data-kind="wait"] { border-left: 3px solid var(--kind-wait-fg); }
.hfb-node[data-kind="action"] { border-left: 3px solid var(--kind-act-fg); }
.hfb-node:hover { border-color: var(--hfb-accent); }
.hfb-node.diff-added { border-color: var(--hfb-ok); box-shadow: 0 0 0 2px var(--hfb-ok-soft); }
.hfb-node.diff-modified { border-color: var(--hfb-warn); box-shadow: 0 0 0 2px var(--hfb-warn-soft); }
.hfb-node.selected { border-color: var(--hfb-accent); box-shadow: 0 0 0 3px var(--hfb-accent-soft); }
.hfb-node.sim-hit { border-color: var(--hfb-ok); box-shadow: 0 0 0 3px var(--hfb-ok-soft); }
.hfb-node-req { border: 1.5px dashed var(--hfb-border); }
.hfb-node-hdr { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 6px; }
.hfb-node-kind { font-size: 10.5px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; padding: 2px 8px; border-radius: 999px; white-space: nowrap; flex-shrink: 0; display: inline-flex; align-items: center; gap: 5px; }
.hfb-node-kind > i { font-size: 10px; line-height: 1; }
.kind-req { background: var(--kind-req-bg); color: var(--kind-req-fg); }
.kind-trigger { background: var(--kind-trig-bg); color: var(--kind-trig-fg); }
.kind-decision { background: var(--kind-dec-bg); color: var(--kind-dec-fg); }
.kind-wait { background: var(--kind-wait-bg); color: var(--kind-wait-fg); }
.kind-action { background: var(--kind-act-bg); color: var(--kind-act-fg); }
.kind-merge { background: var(--hfb-bg); color: var(--hfb-muted); }
.hfb-node-title { font-weight: 600; font-size: 13.5px; line-height: 1.35; margin-bottom: 5px; color: var(--hfb-text); overflow-wrap: anywhere; display: flex; align-items: center; gap: 7px; }
.hfb-node-title-ico { font-size: 12.5px; line-height: 1; flex-shrink: 0; opacity: 0.88; }
.hfb-node-req .hfb-node-title-ico { color: var(--kind-req-fg); }
.hfb-node[data-kind="trigger"] .hfb-node-title-ico { color: var(--kind-trig-fg); }
.hfb-node[data-kind="decision"] .hfb-node-title-ico { color: var(--kind-dec-fg); }
.hfb-node[data-kind="wait"] .hfb-node-title-ico { color: var(--kind-wait-fg); }
.hfb-node[data-kind="action"] .hfb-node-title-ico { color: var(--kind-act-fg); }
.hfb-title-with-icon { display: inline-flex; align-items: center; gap: 7px; min-width: 0; }
.hfb-title-with-icon > i { color: var(--hfb-accent); font-size: 13.5px; flex-shrink: 0; }
.hfb-node-sub { font-size: 12px; color: var(--hfb-muted); line-height: 1.42; display: flex; flex-direction: column; gap: 3px; }
.hfb-sub-group { display: flex; flex-direction: column; gap: 2px; }
.hfb-sub-group + .hfb-sub-group { margin-top: 3px; padding-top: 4px; border-top: 1px dashed var(--hfb-border); }
.hfb-sub-line { display: flex; align-items: baseline; gap: 5px; overflow-wrap: anywhere; }
.hfb-sub-op { font-size: 10px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-accent); flex-shrink: 0; }
.hfb-sub-dev { padding-left: 10px; color: var(--hfb-text); opacity: 0.92; overflow-wrap: anywhere; }
.hfb-dev-val { color: var(--hfb-muted); font-weight: 500; font-size: 11.5px; margin-left: 3px; }
.hfb-edge-btn { position: absolute; width: 24px; height: 24px; margin-left: -12px; margin-top: -12px; border-radius: 50%; background: var(--hfb-surface); border: 1.5px solid var(--hfb-accent); color: var(--hfb-accent); font-weight: 700; font-size: 14px; line-height: 1; display: flex; align-items: center; justify-content: center; cursor: pointer; pointer-events: auto; z-index: 5; box-shadow: 0 1px 4px rgba(0,0,0,0.12); }
#addTriggerQuickBtn { pointer-events: auto; }
.hfb-edge-btn:hover { background: var(--hfb-accent); color: #fff; transform: scale(1.1); }
.hfb-edge-lbl { position: absolute; transform: translate(-50%, -50%); font-size: 10.5px; font-weight: 600; padding: 1px 7px; border-radius: 999px; background: var(--hfb-surface); border: 1px solid var(--hfb-border); color: var(--hfb-muted); pointer-events: none; z-index: 4; }
.hfb-zoom-bar { position: absolute; left: 16px; bottom: 16px; background: var(--hfb-surface); border: 1px solid var(--hfb-border); border-radius: 999px; padding: 4px 6px; display: flex; align-items: center; gap: 5px; box-shadow: var(--hfb-card-shadow); z-index: 6; }
.hfb-zoom-lbl { font-size: 12px; font-weight: 600; min-width: 44px; text-align: center; color: var(--hfb-text); }
.hfb-zoom-sep { width: 1px; height: 18px; background: var(--hfb-border); margin: 0 2px; flex-shrink: 0; }
.hfb-zoom-dir-btn { padding: 0 11px; }
.hfb-inspector { width: 410px; flex-shrink: 0; background: var(--hfb-surface); border-left: 1px solid var(--hfb-border); display: flex; flex-direction: column; position: relative; overflow: hidden; z-index: 10; }
.hfb-inspector-hdr { padding: 13px 16px; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; font-size: 15px; flex-shrink: 0; background: var(--hfb-surface); z-index: 5; }
.hfb-inspector-main { flex: 1; min-height: 0; position: relative; display: flex; flex-direction: column; overflow: hidden; }
.hfb-inspector-body { flex: 1; min-height: 0; overflow-y: auto; padding: 14px 16px 54px 16px; display: flex; flex-direction: column; gap: 12px; position: relative; z-index: 1; }
.hfb-step-actions { position: absolute; left: 0; right: 0; bottom: 0; z-index: 20; background: var(--hfb-surface); border-top: 1px solid var(--hfb-border); box-shadow: 0 -6px 20px rgba(0, 0, 0, 0.12); display: flex; flex-direction: column; }
[data-theme="dark"] .hfb-step-actions, [data-hubitat-theme="dark"] .hfb-step-actions { box-shadow: 0 -8px 24px rgba(0, 0, 0, 0.42); }
.hfb-step-actions.is-open .hfb-attr-hdr { border-bottom-color: var(--hfb-border); }
.hfb-step-actions.is-open .hfb-attr-chevron { transform: rotate(180deg); }
.hfb-step-actions-body { padding: 10px 14px 12px 14px; display: none; flex-direction: column; gap: 7px; background: var(--hfb-surface); }
.hfb-step-actions.is-open .hfb-step-actions-body { display: flex; }
.hfb-field { display: flex; flex-direction: column; gap: 5px; flex-shrink: 0; }
.hfb-field.hfb-field-grow { flex: 1 0 auto; min-height: 0; }
.hfb-field label { font-size: 12px; font-weight: 600; color: var(--hfb-muted); display: inline-flex; align-items: center; gap: 0.45rem; }
.hfb-dev-box { max-height: 185px; overflow-y: auto; border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 6px; background: var(--hfb-bg); display: flex; flex-direction: column; gap: 3px; }
.hfb-inspector-body .hfb-dev-box { max-height: none; overflow-y: visible; }
.hfb-field.hfb-field-grow > .hfb-dev-box { flex: 1 0 auto; }
.hfb-dev-row { display: flex; align-items: center; gap: 0.6rem; padding: 0.4rem 0.65rem; border-radius: var(--border-radius, 0.375rem); cursor: pointer; font-size: 0.875rem; color: var(--hfb-text); transition: background-color 0.12s ease; }
.hfb-dev-row:hover { background: var(--hfb-hover); }
.hfb-dev-row input[type="checkbox"], .hfb-field input[type="checkbox"], .hfb-cond-card input[type="checkbox"] { accent-color: var(--primary-color, #3f51b5); width: 1.05rem; height: 1.05rem; border-radius: 0.25rem; cursor: pointer; flex-shrink: 0; margin: 0; }
.hfb-cond-card { border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); padding: 10px; background: var(--hfb-bg); display: flex; flex-direction: column; gap: 8px; }
.hfb-modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; }
.hfb-modal { width: min(860px, 94vw); max-height: 88vh; background: var(--hfb-overlay); border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); display: flex; flex-direction: column; box-shadow: 0 16px 42px rgba(0,0,0,0.28); }
.hfb-modal-hdr, .hfb-modal-ftr { padding: 13px 18px; border-bottom: 1px solid var(--hfb-border); display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.hfb-modal-ftr { border-bottom: none; border-top: 1px solid var(--hfb-border); justify-content: space-between; }
.hfb-modal-ftr > :only-child { margin-left: auto; }
.hfb-modal-body { padding: 16px 18px; overflow-y: auto; flex: 1; }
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
.hfb-diff-col-lbl { font-size: 10.5px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--hfb-muted); margin-bottom: 2px; }
.hfb-jdiff { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 12px; line-height: 1.45; border: 1px solid var(--hfb-border); border-radius: var(--border-radius, 0.5rem); background: var(--hfb-bg); overflow: auto; max-height: 440px; }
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
.hfb-hist-summary { font-size: 13px; font-weight: 600; color: var(--hfb-text); line-height: 1.4; word-break: break-word; }
.hfb-hist-sub { font-size: 11.5px; color: var(--hfb-muted); display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.hfb-hist-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; align-self: center; }
.hfb-node.is-disabled { opacity: 0.56; border-style: dashed; }
.hfb-node.is-disabled .hfb-node-title > span { text-decoration: line-through; }
'''
    }
}

String getCanvasJs() {
    return getCachedStaticString("canvasJs_v7") {
        getCanvasJsPart1() + "\n" + getCanvasRendererJs() + "\n" + getCanvasJsPart2() + "\n" + getCanvasJsPart3() + "\n" + getCanvasJsPart4()
    }
}

String getCanvasJsPart1() {
    return '''
(function() {
  var CFG = window.HFB_CONFIG || {};
  var state = {
    devices: [],
    deviceMap: {},
    modes: [],
    hubVariables: [],
    rmRules: [],
    localVariableValues: {},
    curMode: '',
    showLiveValues: (CFG.showLiveValues !== false),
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
    attrPanelOpen: (localStorage.getItem('hfb_attr_open') !== '0'),
    stepActionsOpen: false,
    doc: null,
    savedDoc: null,
    liveStatus: null,
    recentTrace: [],
    simulatedIds: {},
    dirty: false,
    cachedDiff: null,
    lastStatusSig: '',
    selectedNodeId: null,
    layoutDir: CFG.forcedDir || localStorage.getItem('hfb_layout_dir') || 'TB',
    zoom: 1,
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
    if (CFG.embed && state.lastBounds && typeof centerFlowInViewport === 'function') centerFlowInViewport(true);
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

  function apiGet(path, query) {
    return fetch(apiUrl(path, query), { credentials: 'same-origin' }).then(function(r) { return r.json(); });
  }

  function apiPost(path, bodyObj) {
    return fetch(apiUrl(path), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'same-origin',
      body: JSON.stringify(bodyObj || {})
    }).then(function(r) { return r.json(); });
  }

  function esc(s) {
    if (s === null || s === undefined) return '';
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function showBanner(msg, kind, autoHideMs) {
    var el = document.getElementById('bannerBar');
    el.className = 'hfb-banner ' + (kind || 'info');
    el.innerHTML = '<span>' + esc(msg) + '</span><button class="hfb-icon-btn" onclick="this.parentElement.style.display=\\'none\\'">&times;</button>';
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
    carbonDioxide: 'Carbon Dioxide (CO2)', carbonMonoxide: 'Carbon Monoxide Detector', contact: 'Contact Sensor', door: 'Garage Door / Door',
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
    carbonDioxide: 'Carbon Dioxide (CO2)', carbonMonoxide: 'Carbon Monoxide Detector', contact: 'Contact Sensor', daysOfWeek: 'Days of Week',
    deviceActivity: 'Device Activity / Stale Check', door: 'Garage Door / Door', energy: 'Energy Meter', gas: 'Gas Detector', hsmAlert: 'HSM Alert', hsmStatus: 'HSM Status',
    humidity: 'Humidity', illuminance: 'Illuminance (Lux)', level: 'Dimmer Level',
    lock: 'Lock / Lock Code', motion: 'Motion Sensor', position: 'Shade Position',
    power: 'Power Meter', presence: 'Presence Sensor', shock: 'Shock Sensor',
    smoke: 'Smoke Detector', sound: 'Sound Sensor', switch: 'Switch',
    systemMode: 'System Mode', tamper: 'Tamper Sensor', temperature: 'Temperature', thermostatMode: 'Thermostat Mode',
    thermostatOperatingState: 'Thermostat Operating State', timeBetween: 'Time Between',
    valve: 'Valve', variable: 'Variable (Local / Global)', water: 'Water / Leak Sensor', windowShade: 'Window Shade'
  };
  var WAIT_TYPE_LABELS = { waitForConditions: 'Wait for Conditions', waitUntilTime: 'Wait Until Time', delay: 'Fixed Delay' };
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

  function getVarLiveValue(scope, name) {
    if (!name) return undefined;
    var sc = String(scope || 'local').toLowerCase() === 'global' ? 'global' : 'local';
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
      return String(labelFn(a) || '').localeCompare(String(labelFn(b) || ''), undefined, { numeric: true, sensitivity: 'base' });
    });
  }

  function cleanupCanvasPrimeDropdowns(rootEl) {
    if (!rootEl) return;
    rootEl.querySelectorAll('.p-dropdown.hfb-pv-dropdown').forEach(function(dd) {
      if (dd._pvPanel && dd._pvPanel.parentNode) dd._pvPanel.parentNode.removeChild(dd._pvPanel);
    });
  }

  function initCanvasPrimeDropdowns(rootEl) {
    var root = rootEl || document;
    if (!window._hfbDropdownOutsideBound) {
      window._hfbDropdownOutsideBound = true;
      document.addEventListener('click', function(e) {
        document.querySelectorAll('.p-dropdown.hfb-pv-dropdown.p-overlay-open').forEach(function(dd) {
          if (!dd.contains(e.target) && (!dd._pvPanel || !dd._pvPanel.contains(e.target))) {
            if (dd._pvClose) dd._pvClose();
          }
        });
      });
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
      var autoW = (sel.style && sel.style.width === 'auto');
      var dd = document.createElement('div');
      dd.className = 'p-dropdown p-component p-inputwrapper p-inputwrapper-filled hfb-pv-dropdown ' + (autoW ? '' : 'w-full');
      dd.setAttribute('data-pc-name', 'dropdown');
      dd.setAttribute('data-pc-section', 'root');
      if (autoW) { dd.style.width = 'auto'; dd.style.minWidth = '154px'; }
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
        panel.style.minWidth = rect.width + 'px';
        var spaceBelow = window.innerHeight - rect.bottom - 12;
        var spaceAbove = rect.top - 12;
        var leftPos = Math.min(rect.left, Math.max(8, window.innerWidth - Math.max(rect.width, 220) - 8));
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
      return 'fa-regular fa-bolt';
    }
    if (kind === 'decision') return 'fa-regular fa-code-branch';
    if (kind === 'wait') {
      if (type === 'delay') return 'fa-regular fa-stopwatch';
      if (type === 'waitUntilTime') return 'fa-regular fa-clock';
      return 'fa-regular fa-hourglass-half';
    }
    if (kind === 'action') {
      if (type === 'turnOn' || type === 'turnOff' || type === 'toggle') return 'fa-regular fa-power-off';
      if (type === 'setLevel' || type === 'adjustLevel' || type === 'startLevelChange' || type === 'stopLevelChange' || type === 'setLightEffect') return 'fa-regular fa-lightbulb';
      if (type === 'setColor' || type === 'setColorTemperature' || type === 'adjustColorTemperature') return 'fa-regular fa-palette';
      if (type === 'setCircadianCT') return 'fa-regular fa-sun-bright';
      if (type === 'pingHost') return 'fa-regular fa-network-wired';
      if (type === 'sendNotification') return 'fa-regular fa-bell';
      if (type === 'speak' || type === 'setVolume') return 'fa-regular fa-volume-high';
      if (type === 'setVariable') return 'fa-regular fa-brackets-curly';
      if (type === 'setHsm') return 'fa-regular fa-shield-halved';
      if (type === 'repeatAction') return 'fa-regular fa-arrows-rotate';
      if (type === 'runFlow' || type === 'cancelPendingWaits') return 'fa-regular fa-diagram-project';
      if (type === 'appendToFile') return 'fa-regular fa-file-lines';
      if (type === 'mirrorDevices') return 'fa-regular fa-clone';
      if (type === 'syncThermostatSensors') return 'fa-regular fa-temperature-half';
      if (type === 'customCommand' || type === 'httpRequest' || type === 'logMessage') return 'fa-regular fa-code';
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
    if (rt === 'clock') return clockStr || '00:00';
    var base = timeRefLabel(rt);
    var off = Number(offsetMin || 0);
    if (!off) return base;
    return base + (off > 0 ? (' +' + off + 'm') : (' ' + off + 'm'));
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
    if (attrName === 'pushed' || attrName === 'held' || attrName === 'doubleTapped' || attrName === 'released') return 'Btn #' + s;
    return stateValueLabel(s);
  }

  function formatDeviceLiveParen(id, attrSpec) {
    if (!state.showLiveValues || state.suppressLiveInDiff || !attrSpec) return '';
    var d = state.deviceMap[String(id)];
    var a = d && d.attributes ? d.attributes : null;
    if (!a) return '';
    var parts = [];
    if (attrSpec.indexOf('action:') === 0) {
      var act = attrSpec.substring(7);
      if (act === 'turnOn' || act === 'turnOff' || act === 'toggle' || act === 'captureDevices' || act === 'restoreDevices') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
      } else if (act === 'setLevel' || act === 'adjustLevel' || act === 'startLevelChange' || act === 'stopLevelChange') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
        if (a.level !== undefined) parts.push(formatSingleAttrValue('level', a.level));
      } else if (act === 'setColorTemperature' || act === 'adjustColorTemperature' || act === 'setCircadianCT') {
        if (a.switch !== undefined) parts.push(formatSingleAttrValue('switch', a.switch));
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

  function renderDeviceLinesHtml(ids, attrSpec) {
    if (!Array.isArray(ids) || ids.length === 0) {
      return '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No devices selected)</div>';
    }
    return ids.map(function(id) {
      return '<div class="hfb-sub-dev">&bull; ' + esc(devLabel(id)) + formatDeviceLiveParen(id, attrSpec) + '</div>';
    }).join('');
  }

  function renderSingleConditionGroupHtml(c, opPrefix) {
    if (!c) return '';
    var cfg = c.config || c;
    var t = c.type || '';
    var negWord = (c.negate || (cfg.negate && t !== 'systemMode')) ? 'NOT ' : '';
    var combinedPrefix = ((opPrefix ? (opPrefix + ' ') : '') + negWord).trim();
    var prefixHtml = combinedPrefix ? ('<span class="hfb-sub-op">' + esc(combinedPrefix) + '</span>') : '';
    if (t === 'timeBetween') {
      var s = formatTimePointVerbose(cfg.startType || 'clock', cfg.startTime || '00:00', cfg.startOffsetMinutes);
      var e = formatTimePointVerbose(cfg.endType || 'clock', cfg.endTime || '00:00', cfg.endOffsetMinutes);
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>Time Between: ' + esc(s) + ' &ndash; ' + esc(e) + '</span></div></div>';
    }
    if (t === 'daysOfWeek') {
      var days = Array.isArray(cfg.days) ? cfg.days : [];
      var dayLines = days.length > 0
        ? days.map(function(d) { return '<div class="hfb-sub-dev">&bull; ' + esc(dayLabel(d)) + '</div>'; }).join('')
        : '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No days selected)</div>';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>Days of Week:</span></div>' + dayLines + '</div>';
    }
    if (t === 'systemMode') {
      var rawModes = Array.isArray(cfg.modeIds) && cfg.modeIds.length ? cfg.modeIds : (Array.isArray(cfg.modes) ? cfg.modes : []);
      var modeLines = rawModes.length > 0
        ? rawModes.map(function(m) { return '<div class="hfb-sub-dev">&bull; ' + esc(modeLabel(m)) + '</div>'; }).join('')
        : '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No modes selected)</div>';
      var curModeParen = (state.showLiveValues && !state.suppressLiveInDiff && state.curMode) ? (' <span class="hfb-dev-val">(' + esc(state.curMode) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>System Mode is ' + (cfg.negate ? 'NOT in' : 'in') + curModeParen + ':</span></div>' + modeLines + '</div>';
    }
    if (t === 'hsmStatus') {
      var hList = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
      var hLines = hList.length > 0
        ? hList.map(function(s) { return '<div class="hfb-sub-dev">&bull; ' + esc(stateValueLabel(s)) + '</div>'; }).join('')
        : '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No HSM status selected)</div>';
      var curHsmParen = (state.showLiveValues && !state.suppressLiveInDiff && state.hsmStatus) ? (' <span class="hfb-dev-val">(' + esc(stateValueLabel(state.hsmStatus)) + ')</span>') : '';
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>HSM Status is in' + curHsmParen + ':</span></div>' + hLines + '</div>';
    }
    if (t === 'hsmAlert') {
      var aList = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : ['any']);
      var aLines = aList.map(function(s) { return '<div class="hfb-sub-dev">&bull; ' + esc(stateValueLabel(s)) + '</div>'; }).join('');
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>HSM Alert:</span></div>' + aLines + '</div>';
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
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(vScLbl + ' "' + vNm + '"') + formatVarLiveParen(vSc, cfg.varName) + ' ' + esc(opSymbol(cfg.operator || 'eq') + ' ' + rhsTxt) + '</span></div></div>';
    }
    var devIds = Array.isArray(cfg.deviceIds) ? cfg.deviceIds : [];
    var matchSuffix = devIds.length > 1 ? (' (' + (cfg.matchMode === 'all' ? 'All devices' : 'Any device') + ')') : '';
    if (t === 'button') {
      var btnHdr = 'Button ' + (cfg.buttonNumber ? ('#' + cfg.buttonNumber + ' ') : '') + stateValueLabel(cfg.event || 'pushed');
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(btnHdr) + '</span></div>' + renderDeviceLinesHtml(devIds, cfg.event || 'pushed') + '</div>';
    }
    if (t === 'deviceActivity') {
      var actVerb = (cfg.operator === 'activeWithin') ? 'Active within ' : 'Inactive >= ';
      var actDur = ((cfg.hours || 0) ? ((cfg.hours || 0) + 'h ') : '') + ((cfg.minutes || 0) ? ((cfg.minutes || 0) + 'm') : (!cfg.hours ? '24h' : ''));
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc('Device Activity: ' + actVerb + actDur.trim() + matchSuffix) + '</span></div>' + renderDeviceLinesHtml(devIds, null) + '</div>';
    }
    if (NUMERIC_TYPES_LIST.indexOf(t) !== -1) {
      var hdrNum = (cfg.operator === 'changes')
        ? (conditionTypeLabel(t) + ' changes')
        : (conditionTypeLabel(t) + ' ' + opSymbol(cfg.operator || 'lte') + ' ' + (cfg.value !== undefined ? cfg.value : '') + matchSuffix);
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(hdrNum) + '</span></div>' + renderDeviceLinesHtml(devIds, t) + '</div>';
    }
    var codeSuffix = (t === 'lock' && (cfg.anyLockCode || (Array.isArray(cfg.lockCodes) && cfg.lockCodes.length > 0)))
      ? (' (Code: ' + (cfg.anyLockCode ? 'Any' : cfg.lockCodes.join(', ')) + ')')
      : '';
    var hdrBin = conditionTypeLabel(t) + ' is ' + stateValueLabel(cfg.state || '') + codeSuffix + matchSuffix;
    return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + prefixHtml + '<span>' + esc(hdrBin) + '</span></div>' + renderDeviceLinesHtml(devIds, t) + '</div>';
  }

  function renderConditionListHtml(conds, groupOperator, subGroups) {
    var list = Array.isArray(conds) ? conds : [];
    var grps = Array.isArray(subGroups) ? subGroups : [];
    if (list.length === 0 && grps.length === 0) {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">(No conditions configured)</div></div>';
    }
    var joinWord = (groupOperator === 'any') ? 'OR' : 'AND';
    var parts = [];
    list.forEach(function(c) {
      parts.push(renderSingleConditionGroupHtml(c, parts.length > 0 ? joinWord : ''));
    });
    grps.forEach(function(sg) {
      if (!sg || typeof sg !== 'object') return;
      var sgJoin = parts.length > 0 ? (joinWord + ' ') : '';
      var sgOpLbl = (sg.operator === 'any') ? 'Any True (OR)' : 'All True (AND)';
      var sgNeg = sg.negate ? 'NOT ' : '';
      parts.push(
        '<div class="hfb-sub-group" style="padding-left:8px;border-left:2px solid var(--hfb-border);">' +
          '<div class="hfb-sub-line"><span class="hfb-sub-op">' + esc((sgJoin + sgNeg + 'Group').trim()) + '</span><span>(' + esc(sgOpLbl) + ')</span></div>' +
          renderConditionListHtml(sg.conditions || [], sg.operator || 'all', sg.groups || []) +
        '</div>'
      );
    });
    return parts.join('');
  }

  function renderReqCardBodyHtml(doc) {
    var req = (doc && doc.requiredExpression) ? doc.requiredExpression : { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] };
    if (!req.enabled) {
      return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + (CFG.embed ? 'Required Expression disabled' : 'Click to configure Required Expression gate or flow settings') + '</div></div>';
    }
    var html = renderConditionListHtml(req.conditions || [], req.operator || 'all', req.groups || []);
    if (req.cancelPendingOnFalse) {
      html += '<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">Note</span><span>Cancel pending waits when FALSE</span></div></div>';
    }
    return html;
  }
''' + "\n" + '''
  function renderSingleActionGroupHtml(actType, cfg, opPrefix) {
    var pfx = opPrefix ? ('<span class="hfb-sub-op">' + esc(opPrefix) + '</span>') : '';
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
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Play Chime / Tone #' + esc(cfg.soundNumber || 1) + '</span></div>');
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
      var mCurParen = (state.showLiveValues && !state.suppressLiveInDiff && state.curMode) ? (' <span class="hfb-dev-val">(' + esc(state.curMode) + ')</span>') : '';
      lines.push('<div class="hfb-sub-line">' + pfx + '<span>Set System Mode: ' + esc(mTarget) + mCurParen + '</span></div>');
    } else if (actType === 'setHsm') {
      var hsmCurParen = (state.showLiveValues && !state.suppressLiveInDiff && state.hsmStatus) ? (' <span class="hfb-dev-val">(' + esc(stateValueLabel(state.hsmStatus)) + ')</span>') : '';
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
    if (needsDevs) {
      lines.push(renderDeviceLinesHtml(cfg.deviceIds || [], 'action:' + actType));
    }
    var out = '<div class="hfb-sub-group">' + lines.join('') + '</div>';
    if (actType === 'repeatAction') {
      if (cfg.useLoopPort) {
        out += '<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">Loop</span><span>Connected LOOP branch steps</span></div></div>';
      } else if (Array.isArray(cfg.actions) && cfg.actions.length > 0) {
        cfg.actions.forEach(function(ia, iaIdx) {
          if (ia && ia.type) out += renderSingleActionGroupHtml(ia.type, ia.config || ia, iaIdx === 0 ? 'Do' : 'Then');
        });
      } else if (cfg.action && cfg.action.type) {
        out += renderSingleActionGroupHtml(cfg.action.type, cfg.action.config || cfg.action, 'Do');
      }
      if (cfg.stopWhen && ((Array.isArray(cfg.stopWhen.conditions) && cfg.stopWhen.conditions.length > 0) || (Array.isArray(cfg.stopWhen.groups) && cfg.stopWhen.groups.length > 0))) {
        out += renderConditionListHtml(cfg.stopWhen.conditions || [], cfg.stopWhen.operator || 'all', cfg.stopWhen.groups || []);
      }
    }
    return out;
  }
''' + "\n" + '''
  function renderNodeBodyHtml(n) {
    if (!n) return '';
    var cfg = n.config || {};
    var t = n.type || '';
    if (n.kind === 'trigger') {
      if (t === 'timeOfDay') {
        if (cfg.timeSource === 'variable' || cfg.timeVariable) {
          return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Time of Day: GlobalVar &ldquo;' + esc(cfg.timeVariable || '?') + '&rdquo;' + formatVarLiveParen('global', cfg.timeVariable) + '</span></div></div>';
        }
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Time of Day: ' + esc(cfg.time || '00:00') + '</span></div></div>';
      }
      if (t === 'periodic') {
        if (cfg.cronExpression) {
          return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Cron Schedule: <code>' + esc(cfg.cronExpression) + '</code></span></div></div>';
        }
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>Periodic: Every ' + esc(cfg.everyValue || 5) + ' ' + esc(cfg.everyUnit || 'minutes') + '</span></div></div>';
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
        var mLines = mList.length > 0
          ? mList.map(function(m) { return '<div class="hfb-sub-dev">&bull; ' + esc(modeLabel(m)) + '</div>'; }).join('')
          : '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No modes selected)</div>';
        var fromNote = fromList.length > 0 ? (' (From: ' + esc(fromList.map(modeLabel).join(', ')) + ')') : '';
        var trigModeParen = (state.showLiveValues && !state.suppressLiveInDiff && state.curMode) ? (' <span class="hfb-dev-val">(' + esc(state.curMode) + ')</span>') : '';
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>System Mode becomes' + (cfg.negate ? ' NOT' : '') + fromNote + trigModeParen + ':</span></div>' + mLines + '</div>';
      }
      if (t === 'hsmStatus') {
        var hsList = Array.isArray(cfg.statuses) ? cfg.statuses : (cfg.status ? [cfg.status] : []);
        var hsLines = hsList.length > 0
          ? hsList.map(function(s) { return '<div class="hfb-sub-dev">&bull; ' + esc(stateValueLabel(s)) + '</div>'; }).join('')
          : '<div class="hfb-sub-dev" style="opacity:0.65;">&bull; (No HSM status selected)</div>';
        var trigHsmParen = (state.showLiveValues && !state.suppressLiveInDiff && state.hsmStatus) ? (' <span class="hfb-dev-val">(' + esc(stateValueLabel(state.hsmStatus)) + ')</span>') : '';
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>HSM Status becomes' + trigHsmParen + ':</span></div>' + hsLines + '</div>';
      }
      if (t === 'hsmAlert') {
        var haList = Array.isArray(cfg.alerts) ? cfg.alerts : (cfg.alert ? [cfg.alert] : ['any']);
        var haLines = haList.map(function(s) { return '<div class="hfb-sub-dev">&bull; ' + esc(stateValueLabel(s)) + '</div>'; }).join('');
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>HSM Alert triggered:</span></div>' + haLines + '</div>';
      }
      if (t === 'variable') {
        var tvNm = cfg.varName || '(Select Global Variable)';
        var tvOp = cfg.operator || 'changes';
        var tvDesc = (tvOp === 'changes' || tvOp === 'any')
          ? 'changes'
          : (opSymbol(tvOp) + ' ' + (cfg.compareSource === 'variable'
              ? (((cfg.compareScope || 'local') === 'global' ? 'GlobalVar ' : 'LocalVar ') + (cfg.compareVarName || '?'))
              : (cfg.compareSource === 'device' ? (devLabel(cfg.compareDeviceId) + '.' + (cfg.compareAttribute || 'switch')) : String(cfg.value !== undefined ? cfg.value : ''))));
        var tvHtml = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>GlobalVar &ldquo;' + esc(tvNm) + '&rdquo;' + formatVarLiveParen('global', cfg.varName) + ' ' + esc(tvDesc) + '</span></div>';
        if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
          tvHtml += '<div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div>';
        }
        tvHtml += '</div>';
        return tvHtml;
      }
      if (NUMERIC_TYPES_LIST.indexOf(t) !== -1) {
        var hdrT = (cfg.operator === 'changes')
          ? (triggerTypeLabel(t) + ' changes')
          : (triggerTypeLabel(t) + ' ' + opSymbol(cfg.operator || 'lte') + ' ' + (cfg.value !== undefined ? cfg.value : ''));
        if (t === 'level' && (cfg.eventType === 'physical' || cfg.eventType === 'digital')) {
          hdrT += ' [' + (cfg.eventType === 'physical' ? 'Physical Only' : 'Digital Only') + ']';
        }
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(hdrT) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], t) + '</div>';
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
      var htmlTrig = '<div class="hfb-sub-group"><div class="hfb-sub-line"><span>' + esc(evtHeadline) + '</span></div>' + renderDeviceLinesHtml(cfg.deviceIds || [], trigEvtAttr);
      if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
        htmlTrig += '<div class="hfb-sub-line"><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div>';
      }
      htmlTrig += '</div>';
      return htmlTrig;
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
      var wHtml = renderConditionListHtml(cfg.conditions || [], cfg.operator || 'all', cfg.groups || []);
      if (cfg.staysSeconds && Number(cfg.staysSeconds) > 0) {
        wHtml += '<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">Hold</span><span>Stays That Way: ' + esc(formatDurationVerbose(cfg.staysSeconds)) + '</span></div></div>';
      }
      if (cfg.timeoutSeconds && Number(cfg.timeoutSeconds) > 0) {
        wHtml += '<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">Limit</span><span>Timeout: ' + esc(formatDurationVerbose(cfg.timeoutSeconds)) + '</span></div></div>';
      }
      return wHtml;
    }
    if (n.kind === 'decision') {
      var brs = Array.isArray(cfg.branches) ? cfg.branches : [];
      var bParts = brs.map(function(b, idx) {
        var bName = b.label || (idx === 0 ? 'IF' : ('ELSE-IF #' + idx));
        var totalCondItems = (Array.isArray(b.conditions) ? b.conditions.length : 0) + (Array.isArray(b.groups) ? b.groups.length : 0);
        var opNote = (totalCondItems > 1) ? (' (' + (GROUP_OP_LABELS[b.operator || 'all'] || 'All True') + ')') : '';
        var inner = totalCondItems > 0
          ? renderConditionListHtml(b.conditions || [], b.operator || 'all', b.groups || [])
          : '<div class="hfb-sub-line">(No conditions)</div>';
        return '<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">' + esc(bName) + '</span><span>' + esc(opNote) + '</span></div>' + inner + '</div>';
      });
      if (cfg.hasElse !== false) {
        bParts.push('<div class="hfb-sub-group"><div class="hfb-sub-line"><span class="hfb-sub-op">ELSE</span><span>Otherwise branch</span></div></div>');
      }
      return bParts.join('');
    }
    if (n.kind === 'action') {
      return renderSingleActionGroupHtml(t, cfg, '');
    }
    return '<div class="hfb-sub-group"><div class="hfb-sub-line">' + esc(kindLabel(n.kind)) + '</div></div>';
  }

  function loadBootstrap() {
    apiGet('/api/bootstrap', { flowId: CFG.initialFlowId || '' }).then(function(res) {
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
      if (res.showLiveValues !== undefined) state.showLiveValues = Boolean(res.showLiveValues);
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
    state.activeFlowLastTriggeredAt = r.lastTriggeredAt || null;
    state.activeFlowRunCount = Number(r.runCount || 0);
    state.activeFlowNextScheduleEpoch = r.nextScheduleEpoch || null;
    state.activeFlowNextScheduleLabel = r.nextScheduleLabel || null;
    state.activeFlowConfiguredSchedules = Array.isArray(r.configuredSchedules) ? r.configuredSchedules : [];
    state.savedName = state.activeFlowName;
    state.paused = Boolean(r.paused);
    state.doc = JSON.parse(JSON.stringify(r.document || { version: 1, origin: state.activeFlowOrigin, retriggerMode: 'restart', logging: ['triggers','actions'], localVariables: [], requiredExpression: { enabled: false, operator: 'all', cancelPendingOnFalse: false, conditions: [] }, nodes: [], edges: [] }));
    if (!Array.isArray(state.doc.localVariables)) state.doc.localVariables = [];
    if (!state.doc.origin) state.doc.origin = state.activeFlowOrigin;
    if (!state.doc.createdAt && state.activeFlowCreatedAt) state.doc.createdAt = state.activeFlowCreatedAt;
    state.savedDoc = JSON.parse(JSON.stringify(state.doc));
    state.localVariableValues = r.localVariableValues || {};
    if (Array.isArray(r.hubVariables)) state.hubVariables = r.hubVariables;
    state.liveStatus = r.liveStatus || null;
    state.recentTrace = r.recentTrace || [];
    state.lastStatusSig = JSON.stringify({ p: state.paused, ls: state.liveStatus });
    state.simulatedIds = {};
    state.selectedNodeId = null;
    setDirty(false);
    document.getElementById('inspectorDrawer').style.display = 'none';
    syncToolbar();
    renderFlowSidebar();
    renderCanvas();
    centerFlowInViewport(true);
  }
'''
}
