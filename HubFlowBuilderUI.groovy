library(
    name: "HubFlowBuilderUI",
    namespace: "rcHubFlowBuilder",
    author: "Rasmus Christiansen",
    category: "Automations",
    description: "Main Page, Consolidated 41-Source Rule Import UI, and Config Page PrimeVue components for Hub Flow Builder."
)

// ============================================================================
// PRIMEVUE MAIN PAGE & CONFIG PAGE (ALIGNED WITH HUB SENSOR / METRIC GRAPHING)
// ============================================================================

String getSharedBootstrapHeadLinks() {
    return """<meta name="referrer" content="same-origin"><link rel="stylesheet" href="/ui2/css/vue-hub2.min.css">"""
}

String getCriticalAntiFoucCss() {
    return getCachedStaticString("criticalAntiFoucCss") {
        '''
        :root, [data-theme="light"], [data-hubitat-theme="light"] { --bg-primary: var(--surface-card, #ffffff); --surface-overlay-fb: var(--surface-overlay, var(--surface-card, #ffffff)); --text-primary: var(--text-color, #212529); --text-secondary: var(--text-color-secondary, #6c757d); --border-color: var(--surface-border, #dee2e6); --th-sticky-bg: #f8f9fa; --th-sticky-hover-bg: #eef0f4; --th-sticky-sorted-bg: color-mix(in srgb, var(--primary-color, #3f51b5) 12%, #ffffff); }
        [data-theme="dark"], [data-hubitat-theme="dark"] { --bg-primary: var(--surface-card, #1e1e24); --surface-overlay-fb: var(--surface-overlay, var(--surface-card, #1e1e24)); --text-primary: var(--text-color, #dedede); --text-secondary: var(--text-color-secondary, #9ca3af); --border-color: var(--surface-border, #383842); --th-sticky-bg: #26262e; --th-sticky-hover-bg: #2f2f3a; --th-sticky-sorted-bg: color-mix(in srgb, var(--primary-color, #818cf8) 20%, #1e1e24); }
        .mdl-card { min-height: unset !important; height: auto !important; background: transparent !important; border: none !important; box-shadow: none !important; padding: 0 !important; margin: 0 !important; width: 100% !important; max-width: 100% !important; overflow: visible !important; }
        .mdl-card__supporting-text, .mdl-grid:not(.rc-config-section-card) { padding: 0 !important; margin: 0 !important; width: 100% !important; max-width: 100% !important; box-sizing: border-box !important; overflow: visible !important; }
        .page-content, .content, .mdl-layout__content { padding-top: 0 !important; margin-top: 0 !important; }
        .mdl-cell, [class*="mdl-cell--"] { padding-left: 0 !important; padding-right: 0 !important; margin: 0 !important; width: 100% !important; max-width: 100% !important; box-sizing: border-box !important; overflow: visible !important; }
        div[style*="pre-wrap"] { white-space: normal !important; }
        .native-config-hidden, a[href*="configPage"]:not(#topGearConfigBtn):not(#openConfigPageBtn), button[name*="toConfigPage"], button[name*="configPage"]:not(#topGearConfigBtn):not(#openConfigPageBtn), input[name*="toConfigPage"], .mdl-cell:has(a[href*="configPage"]:not(#topGearConfigBtn):not(#openConfigPageBtn)):not(:has(#dataCollectionProxyCard)), .mdl-cell:has([name*="toConfigPage"]):not(:has(#dataCollectionProxyCard)), .mdl-cell:has(.rc-seed-marker):not(:has(#dataCollectionProxyCard)), .mdl-cell:has(input[name*="devicePoolConfiguredFlag"]):not(:has(#dataCollectionProxyCard)), .mdl-card:has(.rc-seed-marker):not(:has(#dataCollectionProxyCard)) { display: none !important; visibility: hidden !important; height: 0 !important; margin: 0 !important; padding: 0 !important; }
        div.capability, .mdl-cell.capability, .rc-config-section-card div.capability, .rc-config-section-card .mdl-cell.capability { position: fixed !important; left: -9999px !important; top: -9999px !important; width: 320px !important; height: 24px !important; opacity: 0 !important; pointer-events: none !important; z-index: -1 !important; }
        .rc-help-popup { visibility: hidden; opacity: 0; pointer-events: none; position: absolute; }
        .rc-modal-overlay:not(.rc-modal-open) { display: none !important; }
        '''
    }
}

String renderParentPageHeadStyles() {
    String cssUrl = getStaticAssetApiUrl("parent_css")
    if (cssUrl) {
        return """${getSharedBootstrapHeadLinks()}<style class="rc-critical-style">${getCriticalAntiFoucCss()}</style><link rel="stylesheet" href="${cssUrl}">"""
    }
    return """${getSharedBootstrapHeadLinks()}<style class="rc-theme-style">${getSharedCssBlock()}</style>"""
}

String getSharedCssBlock() {
    return getCachedStaticString("sharedCssBlock") {
        getCriticalAntiFoucCss() + "\n" + '''
        a.p-button, a.p-button:hover, a.p-button:visited, .mdl-card a.p-button, .mdl-card a.p-button:hover, .mdl-card a.p-button:visited { text-decoration: none !important; }
        html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button, html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button:hover, html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button:focus, html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button:active, html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button:visited, html body .rc-hub-topbar :is(a, button, span).p-button.p-button-text.home-page-icon-button .p-button-icon { color: var(--hubitat-control-text, var(--text-color, var(--text-primary, #363636))) !important; text-decoration: none !important; }
        #divAppUISettings #rcBackToParentLink { color: var(--primary-color, #3f51b5) !important; background: transparent !important; border: none !important; box-shadow: none !important; text-decoration: none !important; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; }
        #divAppUISettings #rcBackToParentLink > i { pointer-events: none; }
        .p-inputtext, .p-dropdown-label, .p-dropdown-item, .p-button, .p-component { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; }
        input.p-inputtext { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; }
        .p-dropdown { cursor: pointer; user-select: none; display: inline-flex; align-items: center; position: relative; box-sizing: border-box; }
        .p-dropdown .p-dropdown-label { flex: 1 1 auto; width: 1%; padding-right: 0 !important; border: 0 none !important; background: transparent !important; outline: none !important; box-shadow: none !important; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }
        .p-dropdown .p-dropdown-trigger { display: flex; align-items: center; justify-content: center; flex-shrink: 0; width: 2.5rem; color: var(--text-secondary); }
        .p-dropdown-panel { max-width: calc(100vw - 24px) !important; box-sizing: border-box; }
        .p-dropdown-panel .p-dropdown-items { margin: 0 !important; padding: 0.25rem 0 !important; list-style-type: none !important; }
        .p-dropdown-panel .p-dropdown-item { cursor: pointer; padding: 0.625rem 1rem; margin: 0; border: 0 none; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; white-space: normal; word-break: break-word; overflow-wrap: anywhere; line-height: 1.35; }
        .p-inputswitch.p-inputswitch-fixed-width { flex-shrink: 0; }
        .p-inputswitch.p-disabled { opacity: 0.5; pointer-events: none; cursor: not-allowed; }
        .p-inputswitch .p-inputswitch-input { position: absolute; top: 0; left: 0; width: 100%; height: 100%; opacity: 0; z-index: 2; margin: 0; padding: 0; cursor: pointer; }
        html body .p-inputswitch.p-highlight .p-inputswitch-slider { background: var(--primary-color, #3f51b5) !important; background-color: var(--primary-color, #3f51b5) !important; }
        .rc-pv-switch-label { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; font-weight: 400; color: var(--text-primary); line-height: 1.4; }
        .rc-pv-switch-label.is-disabled { opacity: 0.55; pointer-events: none; cursor: not-allowed; }
        .rc-help-trigger { position: relative; display: inline-flex; align-items: center; justify-content: center; color: var(--text-color-secondary, var(--text-secondary)); cursor: pointer; line-height: 1; outline: none; overflow: visible !important; margin-left: 0.35rem; transition: color 0.12s ease; }
        .rc-help-trigger:hover, .rc-help-trigger:focus-visible, .rc-help-trigger.rc-help-open { color: var(--primary-color, #3f51b5); }
        .rc-help-trigger.p-button { margin-left: 0; }
        .rc-help-popup { visibility: hidden; opacity: 0; position: absolute; left: 0; bottom: calc(100% + 8px); width: 340px; max-width: calc(100vw - 24px); background-color: var(--surface-overlay-fb, var(--surface-card, #ffffff)); color: var(--text-color, var(--text-primary, #212529)); border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); border-radius: var(--border-radius, 0.375rem); padding: 0.75rem 1rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 400; line-height: 1.45; box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.16); z-index: 99999; pointer-events: none; transition: opacity 0.15s ease, visibility 0.15s ease; white-space: normal; text-align: left; }
        .rc-topbar-help-popup { left: auto !important; right: 0 !important; bottom: auto !important; top: calc(100% + 8px) !important; width: 460px !important; max-width: calc(100vw - 24px) !important; }
        .rc-help-trigger:hover .rc-help-popup, .rc-help-trigger:focus .rc-help-popup, .rc-help-trigger.rc-help-open .rc-help-popup { visibility: visible !important; opacity: 1 !important; pointer-events: auto !important; }
        html.rc-help-portal-ready .rc-help-popup { display: none !important; }
        .rc-help-portal { position: fixed; z-index: 2147483000; background-color: var(--surface-overlay-fb, var(--surface-card, #ffffff)); color: var(--text-color, var(--text-primary, #212529)); border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); border-radius: var(--border-radius, 0.375rem); padding: 0.75rem 1rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 400; line-height: 1.45; box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.16); display: none; text-align: left; white-space: normal; pointer-events: auto; max-height: calc(100vh - 24px); overflow-y: auto; }
        [data-theme="dark"] .rc-help-portal, [data-hubitat-theme="dark"] .rc-help-portal, [data-theme="dark"] .rc-help-popup, [data-hubitat-theme="dark"] .rc-help-popup { box-shadow: 0 4px 18px 0 rgba(0, 0, 0, 0.42); }
        .rc-help-portal code, .rc-help-popup code { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 0.75rem; padding: 0.08rem 0.34rem; border-radius: var(--border-radius, 0.25rem); background: var(--surface-ground, rgba(128, 128, 128, 0.14)); border: 1px solid var(--surface-border, rgba(128, 128, 128, 0.22)); }
        .rc-hub-topbar, .rc-hub-topbar-actions, .rc-hub-topbar .home-page-icon-button, #topGearConfigBtn, .rc-topbar-help-trigger { position: relative !important; z-index: 500 !important; pointer-events: auto !important; scroll-margin-top: 76px; }
        .rc-hub-topbar .home-page-icon-button > .p-button-icon, .rc-hub-topbar .home-page-icon-button > .p-button-label { pointer-events: none; }
        .reliability-center:has(.rc-hub-topbar), .mdl-cell:has(.rc-hub-topbar), form :is(div, section):has(> .reliability-center > .rc-hub-topbar) { position: relative !important; z-index: 500 !important; pointer-events: auto !important; }
        body .p-toast:empty, body .p-toast:not(:has(.p-toast-message)) { pointer-events: none !important; }
        .mdl-cell:has(.rc-help-trigger:hover), .mdl-cell:has(.rc-help-trigger:focus-within), .mdl-cell:has(.rc-help-open), .p-card:has(.rc-help-trigger:hover), .p-card:has(.rc-help-open), details.hubitat-accordion:has(.rc-help-trigger:hover), details.hubitat-accordion:has(.rc-help-open) { position: relative !important; z-index: 99990 !important; }
        details.hubitat-accordion { overflow: visible; }
        details.hubitat-accordion > summary { cursor: pointer; padding: 1.25rem; user-select: none; outline: none; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem; list-style: none !important; font-size: 1.25rem; font-weight: 700; color: var(--text-primary); }
        details.hubitat-accordion > summary::-webkit-details-marker, details.hubitat-accordion > summary::marker { display: none !important; content: "" !important; }
        details.hubitat-accordion[open] > summary { padding-bottom: 0.75rem; }
        .rc-accordion-body { padding: 0 1.25rem 1.25rem 1.25rem; display: flex; flex-direction: column; gap: 0.75rem; width: 100%; box-sizing: border-box; }
        .hubitat-summary-right { display: flex; align-items: center; gap: 0.75rem; margin-left: auto; flex-wrap: wrap; }
        .hubitat-accordion-icon { font-size: 0.875rem; color: var(--text-secondary); width: 1rem; text-align: center; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; transition: transform 0.18s ease; }
        details.hubitat-accordion[open] > summary > .hubitat-accordion-icon, details.hubitat-accordion[open] > summary > .hubitat-summary-right > .hubitat-accordion-icon { transform: rotate(180deg); }
        #subAppMgmtAccordion > .p-card-body { padding: 1.25rem !important; }
        .reliability-healthy-icon { background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); color: var(--green-700, #15803d); }
        [data-theme="dark"] .reliability-healthy-icon, [data-hubitat-theme="dark"] .reliability-healthy-icon { background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); color: var(--green-400, #4ade80); }
        .reliability-attention-icon { background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent); color: var(--red-700, #b91c1c); }
        [data-theme="dark"] .reliability-attention-icon, [data-hubitat-theme="dark"] .reliability-attention-icon { background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent); color: var(--red-400, #f87171); }
        .rc-modal-overlay { position: fixed; inset: 0; height: 100%; width: 100%; left: 0; top: 0; display: none; align-items: center; justify-content: center; z-index: 100000; pointer-events: auto; }
        .rc-modal-overlay.rc-modal-open { display: flex !important; }
        .p-dialog .p-dialog-footer { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 0.5rem; }
        .rc-disabled-tip-wrap { display: inline-flex; align-items: center; }
        .rc-disabled-tip-wrap.is-disabled-wrap { cursor: not-allowed; }
        .rc-disabled-tip-wrap.is-disabled-wrap > button { pointer-events: none !important; }
        #newSubAppNameInput, #rcDupNewNameInput { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; height: 2.75rem !important; min-height: 2.75rem !important; padding: 0.5rem 1rem !important; border-radius: 1.5rem !important; box-sizing: border-box !important; }
        #rcDupModalContent .p-dropdown.w-full { height: 2.75rem !important; min-height: 2.75rem !important; align-items: center !important; box-sizing: border-box !important; }
        #rcDupModalContent .p-dropdown.w-full .p-dropdown-label { padding: 0 0.25rem 0 1rem !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; line-height: 1.25 !important; }
''' + "\n" + '''
        .rc-app-enable-btn { border: 1.5px solid transparent; padding: 0; margin: 0; cursor: pointer; outline: none; transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease; }
        .rc-app-enable-btn.is-enabled { background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); color: var(--green-700, #15803d); border-color: color-mix(in srgb, var(--green-600, #16a34a) 32%, transparent); }
        .rc-app-enable-btn.is-enabled:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-500, #22c55e) 25%, transparent); border-color: color-mix(in srgb, var(--green-600, #16a34a) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-app-enable-btn.is-enabled, [data-hubitat-theme="dark"] .rc-app-enable-btn.is-enabled { background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); color: var(--green-400, #4ade80); border-color: color-mix(in srgb, var(--green-400, #4ade80) 36%, transparent); }
        [data-theme="dark"] .rc-app-enable-btn.is-enabled:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-app-enable-btn.is-enabled:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-400, #4ade80) 30%, transparent); border-color: color-mix(in srgb, var(--green-400, #4ade80) 65%, transparent); transform: scale(1.04); }
        .rc-app-enable-btn.is-disabled { background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent); color: var(--red-700, #b91c1c); border-color: color-mix(in srgb, var(--red-600, #dc2626) 32%, transparent); }
        .rc-app-enable-btn.is-disabled:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-500, #ef4444) 25%, transparent); border-color: color-mix(in srgb, var(--red-600, #dc2626) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-app-enable-btn.is-disabled, [data-hubitat-theme="dark"] .rc-app-enable-btn.is-disabled { background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent); color: var(--red-400, #f87171); border-color: color-mix(in srgb, var(--red-400, #f87171) 36%, transparent); }
        [data-theme="dark"] .rc-app-enable-btn.is-disabled:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-app-enable-btn.is-disabled:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-400, #f87171) 30%, transparent); border-color: color-mix(in srgb, var(--red-400, #f87171) 65%, transparent); transform: scale(1.04); }
        .rc-app-enable-btn:disabled { opacity: 0.6; cursor: wait; }
        .rc-sensor-picker-toolbar-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-left: auto; }
        .rc-meta-pill { display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; gap: 0.375rem; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 0.875rem; font-weight: 500; padding: 0.25rem 0.75rem; border-radius: 999px; white-space: nowrap; line-height: 1.25; border: 1px solid var(--surface-border, var(--border-color)); background: var(--surface-ground, rgba(128, 128, 128, 0.08)); color: var(--text-color, var(--text-primary)); max-width: none; box-sizing: border-box; }
        .rc-meta-pill i { font-size: 0.875rem; line-height: 1; display: inline-flex; align-items: center; opacity: 0.85; flex-shrink: 0; }
        .rc-sensor-badge { display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; gap: 0.375rem; font-size: 0.875rem; font-weight: 500; padding: 0.25rem 0.75rem; border-radius: 999px; line-height: 1.25; border: 1px solid var(--surface-border, var(--border-color)); background: var(--surface-ground, transparent); color: var(--text-color-secondary, var(--text-secondary)); white-space: nowrap; }
        summary .rc-sensor-badge, summary .rc-meta-pill, details.hubitat-accordion > summary .hubitat-summary-right .rc-meta-pill, .rc-cfg-acc-badge { max-width: 100%; white-space: normal; text-align: center; height: auto; border-radius: 0.75rem; }
        .rc-sensor-badge.is-active { background: var(--highlight-bg, rgba(63, 81, 181, 0.14)); color: var(--highlight-text-color, var(--primary-color, #3f51b5)); border-color: color-mix(in srgb, var(--primary-color, #3f51b5) 38%, transparent); }
        .rc-sensor-mini-btn { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; padding: 0 1rem !important; height: 2.4rem !important; min-height: 2.4rem !important; white-space: nowrap !important; width: auto !important; min-width: 0 !important; }
        .rc-pv-dropdown-compact { height: 2.4rem !important; min-height: 2.4rem !important; width: auto !important; min-width: 170px !important; max-width: min(380px, 100%) !important; flex-shrink: 0; align-items: center !important; }
        .rc-pv-dropdown-compact .p-dropdown-label { width: auto !important; flex: 1 1 auto !important; height: auto !important; align-self: center !important; padding: 0 0.25rem 0 0.875rem !important; font-size: 1rem !important; line-height: 1.25 !important; color: var(--text-color, var(--text-primary)) !important; }
        .rc-pv-dropdown-compact .p-dropdown-trigger { width: 2rem !important; }
        .rc-pv-ms-header { display: flex; align-items: center; gap: 0.6rem; padding: 0.55rem 0.9rem; border-bottom: 1px solid var(--border-color); cursor: pointer; user-select: none; font-weight: 600; font-size: 0.875rem; color: var(--text-primary); }
        .rc-pv-ms-header:hover { background: var(--surface-ground, rgba(128,128,128,0.08)); }
        .rc-pv-ms-item { display: flex !important; align-items: center; gap: 0.6rem; padding: 0.5rem 0.9rem !important; font-size: 0.875rem; }
        .rc-pv-ms-chk { width: 1.1rem; height: 1.1rem; border-radius: var(--border-radius, 0.25rem); border: 1.5px solid var(--border-color); display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; font-size: 0.75rem; color: transparent; background: var(--bg-primary); transition: background-color 0.12s ease, border-color 0.12s ease; }
        .rc-pv-ms-chk.is-checked { background: var(--primary-color, #3f51b5); border-color: var(--primary-color, #3f51b5); color: var(--primary-color-text, #ffffff); }
        .rc-pv-ms-lbl { flex: 1 1 auto; min-width: 0; white-space: normal; word-break: break-word; overflow-wrap: anywhere; line-height: 1.35; }
        .rc-pv-ms-only { border: 1px solid var(--border-color); background: var(--bg-primary); color: var(--text-secondary); border-radius: 999px; font-size: 0.75rem; font-weight: 600; padding: 0.125rem 0.5rem; cursor: pointer; opacity: 0; transition: opacity 0.12s ease; flex-shrink: 0; line-height: 1.25; }
        .rc-pv-ms-item:hover .rc-pv-ms-only { opacity: 1; }
        .rc-pv-ms-only:hover { color: var(--primary-color, #3f51b5); border-color: color-mix(in srgb, var(--primary-color, #3f51b5) 50%, transparent); }
        .rc-import-section-hdr { padding: 0.75rem 1rem; border-bottom: 1px solid var(--surface-border, var(--border-color)); background: var(--surface-ground, rgba(128,128,128,0.05)); display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; }
        .rc-import-candidates-card { overflow: hidden; margin-bottom: 0 !important; }
        .rc-import-candidates-title { font-size: 1rem; font-weight: 600; color: var(--text-primary); }
        details.rc-import-sub-accordion { overflow: hidden; margin-bottom: 0 !important; }
        details.rc-import-sub-accordion > summary { padding: 0.75rem 1rem; font-size: 1rem; font-weight: 600; background: var(--surface-ground, rgba(128,128,128,0.05)); }
        details.rc-import-sub-accordion[open] > summary { padding-bottom: 0.75rem; border-bottom: 1px solid var(--surface-border, var(--border-color)); }
        details.rc-import-sub-accordion > .rc-accordion-body { padding: 1.25rem; }
        .rc-import-remark-text { font-size: 0.875rem; line-height: 1.38; color: var(--text-color-secondary, var(--text-secondary)); border-bottom: 1px dashed color-mix(in srgb, var(--text-color-secondary, #888888) 45%, transparent); padding-bottom: 1px; }
        .rc-import-remark-text:hover, .rc-import-remark-text:focus-visible { color: var(--text-color, var(--text-primary)); border-bottom-color: var(--primary-color, #3f51b5); outline: none; }
        .rc-import-table-scroll { width: 100%; max-height: 520px; overflow-y: auto; overflow-x: auto; }
        .rc-import-candidates-scroll { width: 100%; max-height: 520px; overflow-y: auto; overflow-x: auto; }
        .rc-import-table { width: 100%; table-layout: fixed; border-collapse: collapse; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif); font-size: 1rem; text-align: left; }
        .rc-import-table th { position: sticky; top: 0; z-index: 6; background: var(--th-sticky-bg) !important; background-color: var(--th-sticky-bg) !important; color: var(--text-color, var(--text-primary)); font-size: 0.875rem; font-weight: 600; text-transform: none; letter-spacing: normal; padding: 0.75rem 1rem; border-bottom: 1px solid var(--surface-border, var(--border-color)); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
        .rc-import-table th.rc-sortable-th { cursor: pointer; user-select: none; transition: background-color 0.12s ease, color 0.12s ease; }
        .rc-import-table th.rc-sortable-th:hover { background: var(--th-sticky-hover-bg) !important; background-color: var(--th-sticky-hover-bg) !important; color: var(--text-color, var(--text-primary)); }
        .rc-import-table th.rc-sortable-th.is-sorted, .rc-import-table th.p-sortable-column.p-highlight { background: var(--th-sticky-sorted-bg) !important; background-color: var(--th-sticky-sorted-bg) !important; color: var(--highlight-text-color, var(--primary-color, #3f51b5)); }
        .rc-import-table th.rc-sortable-th.is-sorted:hover, .rc-import-table th.p-sortable-column.p-highlight:hover { background: var(--th-sticky-sorted-bg) !important; background-color: var(--th-sticky-sorted-bg) !important; }
        .rc-th-inner { display: inline-flex; align-items: center; gap: 0.4rem; max-width: 100%; vertical-align: middle; }
        .rc-sort-icon { font-size: 0.75rem; opacity: 0.45; flex-shrink: 0; }
        .rc-import-table th.rc-sortable-th.is-sorted .rc-sort-icon { opacity: 1; }
        .rc-import-table td { padding: 0.75rem 1rem; border-bottom: 1px solid var(--surface-border, var(--border-color)); vertical-align: middle; color: var(--text-color, var(--text-primary)); overflow-wrap: break-word; }
        .rc-import-table tbody tr:last-child td { border-bottom: none; }
        .rc-cell-ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%; }
        .rc-import-src-icon { width: 1.85rem; height: 1.85rem; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; font-size: 0.875rem; padding: 0 !important; }
        .rc-import-type-badge { font-size: 0.875rem; font-weight: 500; padding: 0.25rem 0.75rem; border-radius: 999px; line-height: 1.25; border: 1px solid var(--surface-border, var(--border-color)); display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; white-space: nowrap; }
        .rc-import-type-badge.is-native { background: color-mix(in srgb, var(--blue-500, #3b82f6) 12%, transparent); color: var(--blue-700, #1d4ed8); border-color: color-mix(in srgb, var(--blue-500, #3b82f6) 28%, transparent); }
        [data-theme="dark"] .rc-import-type-badge.is-native, [data-hubitat-theme="dark"] .rc-import-type-badge.is-native { background: color-mix(in srgb, var(--blue-400, #60a5fa) 18%, transparent); color: var(--blue-300, #93c5fd); border-color: color-mix(in srgb, var(--blue-400, #60a5fa) 34%, transparent); }
        .rc-import-type-badge.is-community { background: color-mix(in srgb, var(--purple-500, #a855f7) 15%, transparent); color: var(--purple-700, #7e22ce); border-color: color-mix(in srgb, var(--purple-500, #a855f7) 32%, transparent); }
        [data-theme="dark"] .rc-import-type-badge.is-community, [data-hubitat-theme="dark"] .rc-import-type-badge.is-community { background: color-mix(in srgb, var(--purple-400, #c084fc) 20%, transparent); color: var(--purple-300, #d8b4fe); border-color: color-mix(in srgb, var(--purple-400, #c084fc) 36%, transparent); }
        .rc-import-muted-badge { font-size: 0.875rem; font-weight: 500; padding: 0.25rem 0.75rem; border-radius: 999px; line-height: 1.25; border: 1px solid var(--surface-border, var(--border-color)); background: var(--surface-ground, rgba(128, 128, 128, 0.08)); color: var(--text-color-secondary, var(--text-secondary)); white-space: nowrap; display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; }
        .rc-import-overview-row.is-clickable { cursor: pointer; transition: background-color 0.12s ease; }
        .rc-import-overview-row.is-clickable:hover { background: var(--surface-hover, rgba(128, 128, 128, 0.08)); }
        .rc-import-overview-row.is-active-filter { background: var(--highlight-bg, rgba(63, 81, 181, 0.12)); }
        .rc-import-cand-row { cursor: pointer; transition: background-color 0.12s ease; }
        .rc-import-cand-row:hover:not(.is-disabled) { background: var(--surface-hover, rgba(128, 128, 128, 0.08)); }
        .rc-import-cand-row.is-selected { background: var(--highlight-bg, rgba(63, 81, 181, 0.1)); }
        .rc-import-cand-row.is-disabled { opacity: 0.62; cursor: default; background: var(--surface-ground, rgba(128, 128, 128, 0.04)); }
        #importDetailSection .rc-sensor-picker-toolbar-actions { flex-wrap: wrap; gap: 0.5rem; flex: 1 1 auto; justify-content: flex-end; min-width: 0; }
        #importDetailSection .rc-device-search-wrap { flex: 1 1 280px; min-width: 265px; max-width: 380px; width: auto; }
        #brImportFilterInput { flex: 1 1 280px; min-width: 265px; max-width: 380px; width: 100% !important; }
        #brImportFilterInput:placeholder-shown { padding-right: 0.875rem !important; }
        @media (max-width: 1120px) { #importDetailSection .rc-device-search-wrap, #brImportFilterInput { max-width: 100% !important; flex: 1 1 265px; } }
        @media (max-width: 360px) { #importDetailSection .rc-device-search-wrap, #brImportFilterInput { min-width: 0 !important; flex: 1 1 100%; } }
        .rc-import-status-log { max-height: 160px; overflow-y: auto; border: 1px solid var(--surface-border, var(--border-color, #383842)); border-radius: var(--border-radius, 0.5rem); background: var(--surface-ground, rgba(128, 128, 128, 0.08)); padding: 0.75rem 1rem; font-size: 0.875rem; line-height: 1.45; }
        .rc-device-search-wrap { position: relative; display: inline-flex; align-items: center; min-width: 150px; max-width: 240px; flex: 1 1 180px; }
        .rc-device-search-wrap > i.rc-search-icon { position: absolute; left: 0.875rem; color: var(--text-color-secondary, var(--text-secondary)); font-size: 0.875rem; pointer-events: none; z-index: 2; }
        input.p-inputtext.rc-device-search-input, .rc-device-search-input { padding: 0.375rem 2rem 0.375rem 2.25rem !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; height: 2.4rem !important; min-height: 2.4rem !important; width: 100% !important; box-sizing: border-box !important; border-radius: 1.5rem !important; }
        .rc-device-search-clear { position: absolute; right: 0.5rem; background: transparent !important; border: none !important; color: var(--text-color-secondary, var(--text-secondary)); cursor: pointer; padding: 0.25rem; display: none; align-items: center; justify-content: center; line-height: 1; font-size: 0.875rem; }
        .rc-device-search-clear:hover { color: var(--text-color, var(--text-primary)); }
        .rc-import-badge-hover { cursor: help; }
        .rc-import-doc-link { color: var(--primary-color, #3f51b5); text-decoration: none; font-size: 0.875rem; font-weight: 500; line-height: 1.35; display: inline-flex; align-items: center; gap: 0.28rem; }
        .rc-import-doc-link:hover { text-decoration: underline; }
        [data-theme="dark"] .rc-import-doc-link, [data-hubitat-theme="dark"] .rc-import-doc-link { color: var(--blue-300, #93c5fd); }
        .rc-import-diff-list { margin: 0.35rem 0 0 0; padding-left: 1.15rem; display: flex; flex-direction: column; gap: 0.22rem; }
        .rc-mcp-code-box { font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size: 0.875rem; line-height: 1.45; padding: 0.875rem 1rem; border-radius: var(--border-radius, 0.5rem); border: 1px solid var(--border-color); background: var(--surface-ground, rgba(128, 128, 128, 0.08)); color: var(--text-primary); overflow-x: auto; margin: 0; white-space: pre; }
        .rc-flow-status-btn { width: 26px; min-width: 26px; max-width: 26px; height: 26px; padding: 0; margin: 0; border: 1.5px solid transparent; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; cursor: pointer; font-size: 0.75rem; line-height: 1; outline: none; user-select: none; transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease; }
        .rc-flow-status-btn.is-active { background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); color: var(--green-700, #15803d) !important; border-color: color-mix(in srgb, var(--green-600, #16a34a) 32%, transparent); }
        .rc-flow-status-btn.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-500, #22c55e) 25%, transparent); border-color: color-mix(in srgb, var(--green-600, #16a34a) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-flow-status-btn.is-active, [data-hubitat-theme="dark"] .rc-flow-status-btn.is-active { background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); color: var(--green-400, #4ade80) !important; border-color: color-mix(in srgb, var(--green-400, #4ade80) 36%, transparent); }
        [data-theme="dark"] .rc-flow-status-btn.is-active:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-flow-status-btn.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-400, #4ade80) 30%, transparent); border-color: color-mix(in srgb, var(--green-400, #4ade80) 65%, transparent); transform: scale(1.04); }
        .rc-flow-status-btn.is-active > i { margin-left: 1px; }
        .rc-flow-status-btn.is-paused { background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent); color: var(--red-700, #b91c1c) !important; border-color: color-mix(in srgb, var(--red-600, #dc2626) 32%, transparent); }
        .rc-flow-status-btn.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-500, #ef4444) 25%, transparent); border-color: color-mix(in srgb, var(--red-600, #dc2626) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-flow-status-btn.is-paused, [data-hubitat-theme="dark"] .rc-flow-status-btn.is-paused { background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent); color: var(--red-400, #f87171) !important; border-color: color-mix(in srgb, var(--red-400, #f87171) 36%, transparent); }
        [data-theme="dark"] .rc-flow-status-btn.is-paused:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-flow-status-btn.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-400, #f87171) 30%, transparent); border-color: color-mix(in srgb, var(--red-400, #f87171) 65%, transparent); transform: scale(1.04); }
        .rc-flow-status-btn:disabled { opacity: 0.6; cursor: wait; }
        @keyframes rcPillFlashOnce {
            0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--primary-color, #3f51b5) 0%, transparent); }
            35% { box-shadow: 0 0 0 5px color-mix(in srgb, var(--primary-color, #3f51b5) 42%, transparent), 0 0 18px 5px color-mix(in srgb, var(--primary-color, #3f51b5) 48%, transparent); }
            100% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--primary-color, #3f51b5) 0%, transparent); }
        }
        .rc-state-pill-flash-once { animation: rcPillFlashOnce 1.1s ease-out 1; }
        .rc-flow-status-pill { display: inline-flex; align-items: center; justify-content: center; vertical-align: middle; gap: 0.375rem; font-size: 0.875rem; font-weight: 600; padding: 0.25rem 0.75rem; border-radius: 999px; white-space: nowrap; line-height: 1.25; }
        .rc-flow-status-pill.is-verbose { display: flex; width: 100%; max-width: 100%; flex: 1 1 100%; white-space: normal; word-break: break-word; line-height: 1.35; padding: 0.375rem 0.75rem !important; margin-top: 0.3rem; border-radius: 0.5rem !important; justify-content: flex-start; text-align: left; }
        #dataCollectionProxyCard { flex-wrap: wrap; }
        #dataCollectionProxyCard > .flex-1 { min-width: 11rem; }
        #mainFlowFilterBar { flex-wrap: nowrap; }
        #mainFlowSearchInput { width: auto !important; flex: 1 1 16rem; height: 2.4rem !important; min-height: 2.4rem !important; }
        #mainFlowStatusFilterWrap { flex: 0 0 auto; width: auto; min-width: 18.5rem; max-width: 100%; }
        #mainFlowStatusFilterWrap .p-dropdown { width: 100% !important; min-width: 18.5rem; height: 2.4rem !important; min-height: 2.4rem !important; border-radius: 1.5rem !important; align-items: center; }
        #mainFlowStatusFilterWrap .p-dropdown .p-dropdown-label { width: auto !important; padding: 0 0.25rem 0 1rem !important; }
        @media (max-width: 760px) { #mainFlowFilterBar { flex-wrap: wrap; } #mainFlowStatusFilterWrap { flex: 1 1 100%; width: 100%; min-width: 0; } #mainFlowStatusFilterWrap .p-dropdown { min-width: 0; } }
        '''
    }
}

String getSharedJsPrelude() {
    return getCachedStaticString("sharedJsPrelude") {
        stripLibraryMarkers('''function escapeHtml(str) { if (!str) return ''; return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;'); }
    window.escapeHtml = escapeHtml;
    window.hubitatParseJsonResponse = function(resp) {
        if (!resp) throw new Error('Empty response');
        if (resp.redirected && resp.url && resp.url.indexOf('/login') !== -1) {
            throw new Error('Hub Login Security session expired (/login redirect)');
        }
        var ct = String((resp.headers && resp.headers.get && resp.headers.get('content-type')) || '').toLowerCase();
        return resp.text().then(function(txt) {
            var trimmed = String(txt || '').trim();
            if (ct.indexOf('text/html') !== -1 || trimmed.indexOf('<!DOCTYPE') === 0 || trimmed.indexOf('<html') === 0) {
                if (trimmed.indexOf('/login') !== -1 || trimmed.toLowerCase().indexOf('login') !== -1) {
                    throw new Error('Hub Login Security authentication required');
                }
                throw new Error('Unexpected HTML response (HTTP ' + resp.status + ')');
            }
            if (!trimmed) return null;
            return JSON.parse(trimmed);
        });
    };
    window.hubitatFetchJson = function(url, opts) {
        var reqOpts = Object.assign({ credentials: 'same-origin', cache: 'no-store' }, opts || {});
        return fetch(url, reqOpts).then(function(resp) {
            return window.hubitatParseJsonResponse(resp).then(function(data) {
                if (!resp.ok && (!data || typeof data !== 'object')) {
                    throw new Error('HTTP ' + resp.status);
                }
                return data;
            });
        });
    };
    window.hubitatPostJson = function(url, payload, edKey) {
        var hdrs = { 'Content-Type': 'application/json' };
        if (edKey) hdrs['X-Editor-Key'] = String(edKey);
        return window.hubitatFetchJson(url, {
            method: 'POST',
            headers: hdrs,
            body: JSON.stringify(payload || {})
        });
    };
    window.hubitatFetchDeviceList = function(cap) {
        return window.hubitatFetchJson('/device/listJson?capability=' + encodeURIComponent(cap))
            .then(function(rows) { return Array.isArray(rows) ? rows : []; })
            .catch(function(err) {
                console.warn('[Hub Flow Builder] /device/listJson failed:', err && err.message ? err.message : err);
                return [];
            });
    };
    window._rcPurgeDetachedPrimePortals = function(removeRegenModal) {
        document.querySelectorAll('body > .p-dropdown-panel').forEach(function(p) {
            if (p.getAttribute('data-rc-pv-panel') === '1' && (!p._pvOwner || !document.body.contains(p._pvOwner))) {
                if (p.parentNode) p.parentNode.removeChild(p);
            }
        });
        if (removeRegenModal) {
            var rm = document.getElementById('rcCfgRegenModal');
            if (rm) {
                if (rm._rcEsc) { document.removeEventListener('keydown', rm._rcEsc); rm._rcEsc = null; }
                if (rm.parentNode) rm.parentNode.removeChild(rm);
            }
        }
    };
    window.syncRcDisabledTipBtn = function(btn, isDis, tipText) {
        if (!btn) return;
        var d = Boolean(isDis);
        btn.disabled = d;
        btn.classList.toggle('p-disabled', d);
        var wrap = btn.parentElement && btn.parentElement.classList && btn.parentElement.classList.contains('rc-disabled-tip-wrap') ? btn.parentElement : null;
        var tip = String(tipText || '');
        if (wrap) {
            wrap.classList.toggle('is-disabled-wrap', d);
            if (d && tip) { wrap.setAttribute('title', tip); btn.removeAttribute('title'); }
            else { wrap.removeAttribute('title'); if (tip) btn.setAttribute('title', tip); else btn.removeAttribute('title'); }
        } else if (tip) {
            btn.setAttribute('title', tip);
        }
    };''' + "\n" + '''
    window.detectHubitatShellTheme = function() {
        try {
            var checkFlags = function(el) {
                if (!el) return null;
                var ht = el.getAttribute('data-hubitat-theme');
                if (ht === 'dark' || ht === 'light') return ht;
                var cls = (el.className && typeof el.className === 'string') ? el.className.toLowerCase() : '';
                if (cls.indexOf('dark') !== -1 || el.getAttribute('data-bs-theme') === 'dark') return 'dark';
                return null;
            };
            var f = checkFlags(document.documentElement) || checkFlags(document.body);
            if (f) return f;
            if (document.querySelector('link[rel="stylesheet"][href*="dark"], style[id*="dark"]')) return 'dark';
            var lsKeys = ['darkMode', 'theme', 'he_theme', 'hubitat_theme', 'uiMode', 'colorScheme'];
            for (var k = 0; k < lsKeys.length; k++) {
                var lv = localStorage.getItem(lsKeys[k]);
                if (lv) {
                    var v = String(lv).toLowerCase();
                    if (v === 'true' || v === 'dark' || v.indexOf('dark') !== -1) return 'dark';
                    if (v === 'false' || v === 'light') return 'light';
                }
            }
            var parseLum = function(cStr) {
                if (!cStr || cStr === 'transparent' || cStr.indexOf('rgb') !== 0) return null;
                var inner = cStr.substring(cStr.indexOf('(') + 1, cStr.lastIndexOf(')')).split(',');
                if (inner.length < 3) return null;
                if (inner.length >= 4 && parseFloat(inner[3]) < 0.2) return null;
                return (0.299 * parseInt(inner[0], 10)) + (0.587 * parseInt(inner[1], 10)) + (0.114 * parseInt(inner[2], 10));
            };
            var sels = ['.mdl-layout__content', '.page-content', 'main', 'body', 'html'];
            for (var i = 0; i < sels.length; i++) {
                var el = document.querySelector(sels[i]);
                if (!el) continue;
                var lum = parseLum(window.getComputedStyle(el).backgroundColor);
                if (lum !== null) return lum < 128 ? 'dark' : 'light';
            }
        } catch (e) {}
        return (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light';
    };
    window.syncHubitatShellTheme = function() {
        var resolved = window.detectHubitatShellTheme();
        document.documentElement.setAttribute('data-theme', resolved);
        try { localStorage.setItem('he_detected_theme', resolved); } catch (e) {}
        return resolved;
    };
    window.syncHubitatShellTheme();
    if (window._rcThemeObs) {
        try { window._rcThemeObs.disconnect(); } catch (eObs0) {}
        window._rcThemeObs = null;
    }
    if (typeof MutationObserver !== 'undefined') {
        var tObs = new MutationObserver(function() {
            if (!document.querySelector('.reliability-center, .rc-config-section-card, .rc-header-card')) {
                try { tObs.disconnect(); } catch (eObsD) {}
                if (window._rcThemeObs === tObs) window._rcThemeObs = null;
                return;
            }
            window.syncHubitatShellTheme();
        });
        if (document.documentElement) tObs.observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
        if (document.body) tObs.observe(document.body, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
        window._rcThemeObs = tObs;
    }
    window.bindRcHelpPopups = function() {
        if (window._rcHelpTriggersBound) return;
        window._rcHelpTriggersBound = true;
        document.documentElement.classList.add('rc-help-portal-ready');
        var portal = null, activeTrig = null, pinned = false, hideTimer = null;
        var HELP_TRIGGER_SEL = '.rc-help-trigger, [data-hover-html]';
        function ensurePortal() {
            if (portal && portal.parentNode) return portal;
            portal = document.getElementById('rcGlobalHelpPortal');
            if (!portal) {
                portal = document.createElement('div');
                portal.id = 'rcGlobalHelpPortal';
                portal.className = 'rc-help-portal p-overlaypanel p-component surface-overlay border-1 surface-border border-round';
                portal.setAttribute('role', 'tooltip');
                document.body.appendChild(portal);
            }
            return portal;
        }
        function resolveHelpHtml(trig) {
            if (!trig) return null;
            var attrHtml = trig.getAttribute('data-hover-html');
            if (attrHtml) return attrHtml;
            var src = trig.querySelector('.rc-help-popup');
            return src ? src.innerHTML : null;
        }
        function resolvePortalWidth(trig) {
            var src = trig.querySelector ? trig.querySelector('.rc-help-popup') : null;
            var sz = trig.getAttribute('data-help-width') || (src ? src.getAttribute('data-help-width') : '') || '';
            if (sz === 'lg' || trig.classList.contains('rc-topbar-help-trigger') || (src && src.classList.contains('rc-topbar-help-popup'))) return 460;
            if (sz === 'md' || trig.hasAttribute('data-hover-html')) return 400;
            return 340;
        }
        function positionPortal(trig) {
            var p = ensurePortal();
            var src = trig.querySelector ? trig.querySelector('.rc-help-popup') : null;
            var isTopbar = trig.classList.contains('rc-topbar-help-trigger') || Boolean(src && src.classList.contains('rc-topbar-help-popup'));
            var maxW = resolvePortalWidth(trig);
            p.style.width = Math.min(maxW, Math.max(220, window.innerWidth - 24)) + 'px';
            p.style.visibility = 'hidden';
            p.style.display = 'block';
            var pr = p.getBoundingClientRect(), tr = trig.getBoundingClientRect();
            var left = isTopbar ? (tr.right - pr.width) : tr.left;
            left = Math.max(12, Math.min(left, window.innerWidth - pr.width - 12));
            var top;
            if (isTopbar) {
                top = tr.bottom + 8;
                if (top + pr.height > window.innerHeight - 12) top = Math.max(12, window.innerHeight - pr.height - 12);
            } else if (tr.top - pr.height - 8 >= 12) {
                top = tr.top - pr.height - 8;
            } else {
                top = Math.min(Math.max(12, window.innerHeight - pr.height - 12), tr.bottom + 8);
            }
            p.style.left = Math.round(left) + 'px';
            p.style.top = Math.round(top) + 'px';
            p.style.visibility = 'visible';
        }
        function showHelp(trig, pinIt) {
            if (!trig) return;
            var html = resolveHelpHtml(trig);
            if (!html) return;
            clearTimeout(hideTimer);
            var p = ensurePortal();
            if (activeTrig !== trig || p.style.display === 'none') p.innerHTML = html;
            if (activeTrig && activeTrig !== trig) activeTrig.classList.remove('rc-help-open');
            activeTrig = trig;
            if (pinIt) { pinned = true; trig.classList.add('rc-help-open'); }
            positionPortal(trig);
        }
        function hideHelp() {
            clearTimeout(hideTimer);
            if (activeTrig) activeTrig.classList.remove('rc-help-open');
            activeTrig = null;
            pinned = false;
            if (portal) portal.style.display = 'none';
        }
        window.hideRcHelpPortal = hideHelp;
        function scheduleHide() {
            if (pinned) return;
            clearTimeout(hideTimer);
            hideTimer = setTimeout(hideHelp, 130);
        }
        document.addEventListener('mouseover', function(e) {
            var t = e.target && e.target.closest ? e.target.closest(HELP_TRIGGER_SEL) : null;
            var inP = e.target && e.target.closest ? e.target.closest('#rcGlobalHelpPortal') : null;
            if (t) showHelp(t, false);
            else if (inP) clearTimeout(hideTimer);
        });
        document.addEventListener('mouseout', function(e) {
            var fromT = e.target && e.target.closest ? e.target.closest(HELP_TRIGGER_SEL) : null;
            var fromP = e.target && e.target.closest ? e.target.closest('#rcGlobalHelpPortal') : null;
            if (!fromT && !fromP) return;
            var rel = e.relatedTarget;
            var toT = rel && rel.closest ? rel.closest(HELP_TRIGGER_SEL) : null;
            var toP = rel && rel.closest ? rel.closest('#rcGlobalHelpPortal') : null;
            if (toT === activeTrig || toP) return;
            scheduleHide();
        });
        document.addEventListener('focusin', function(e) {
            var t = e.target && e.target.closest ? e.target.closest(HELP_TRIGGER_SEL) : null;
            if (t) showHelp(t, false);
        });
        document.addEventListener('focusout', function(e) {
            var t = e.target && e.target.closest ? e.target.closest(HELP_TRIGGER_SEL) : null;
            if (t) scheduleHide();
        });
        document.addEventListener('click', function(e) {
            var trig = e.target && e.target.closest ? e.target.closest('.rc-help-trigger') : null;
            var inP = e.target && e.target.closest ? e.target.closest('#rcGlobalHelpPortal') : null;
            if (inP) return;
            if (trig) {
                e.preventDefault();
                e.stopPropagation();
                if (activeTrig === trig && pinned) hideHelp();
                else showHelp(trig, true);
            } else {
                hideHelp();
            }
        });
        document.addEventListener('keydown', function(e) { if (e.key === 'Escape') hideHelp(); });
        window.addEventListener('scroll', function(e) {
            if (!activeTrig || !portal || portal.style.display === 'none') return;
            if (e && e.target && portal.contains(e.target)) return;
            if (!document.body.contains(activeTrig)) { hideHelp(); return; }
            positionPortal(activeTrig);
        }, true);
        window.addEventListener('resize', function() {
            if (!activeTrig || !portal || portal.style.display === 'none') return;
            if (!document.body.contains(activeTrig)) { hideHelp(); return; }
            positionPortal(activeTrig);
        });
    };
    window.bindRcHelpPopups();''' + "\n" + '''
    window.initHubitatPrimeSwitches = function(rootEl) {
        var root = rootEl || document;
        root.querySelectorAll('label.mdl-switch').forEach(function(swLabel) {
            if (swLabel.closest && swLabel.closest('.capability')) return;
            var cb = swLabel.querySelector('input[type="checkbox"]');
            if (!cb) return;
            var txtEl = swLabel.querySelector('.mdl-switch__label');
            var labelHtml = txtEl ? txtEl.innerHTML : '';
            var rowWrap = document.createElement('div');
            rowWrap.className = 'flex align-items-center py-1';
            var pvSwitch = document.createElement('div');
            var isChecked = Boolean(cb.checked);
            pvSwitch.className = 'p-inputswitch p-component p-inputswitch-fixed-width mr-3' + (isChecked ? ' p-highlight' : '');
            pvSwitch.setAttribute('data-pc-name', 'inputswitch');
            pvSwitch.setAttribute('data-pc-section', 'root');
            pvSwitch.setAttribute('data-p-highlight', isChecked ? 'true' : 'false');
            pvSwitch.setAttribute('data-p-disabled', cb.disabled ? 'true' : 'false');
            pvSwitch.style.position = 'relative';

            cb.classList.remove('mdl-switch__input');
            cb.classList.add('p-inputswitch-input');
            cb.setAttribute('role', 'switch');
            cb.setAttribute('aria-checked', isChecked ? 'true' : 'false');
            cb.setAttribute('data-pc-section', 'input');

            var slider = document.createElement('span');
            slider.className = 'p-inputswitch-slider';
            slider.setAttribute('data-pc-section', 'slider');

            swLabel.parentNode.insertBefore(rowWrap, swLabel);
            swLabel.querySelectorAll('input[type="hidden"]').forEach(function(hid) {
                rowWrap.appendChild(hid);
            });
            pvSwitch.appendChild(cb);
            pvSwitch.appendChild(slider);
            rowWrap.appendChild(pvSwitch);

            if (labelHtml) {
                var newLbl = document.createElement('label');
                if (cb.id) newLbl.setAttribute('for', cb.id);
                newLbl.className = 'ml-1 cursor-pointer pl-2 rc-pv-switch-label flex flex-wrap align-items-center';
                newLbl.innerHTML = labelHtml;
                rowWrap.appendChild(newLbl);
            }
            swLabel.remove();
        });

        root.querySelectorAll('.p-inputswitch').forEach(function(pvSwitch) {
            if (pvSwitch._pvSwitchBound || (pvSwitch.closest && pvSwitch.closest('.capability'))) return;
            pvSwitch._pvSwitchBound = true;
            var cb = pvSwitch.querySelector('input[type="checkbox"]');
            if (!cb) return;
            function syncHiddenBoolInputs(checked) {
                var rawNm = String(cb.getAttribute('name') || cb.getAttribute('id') || '');
                var lbIdx = rawNm.indexOf('[');
                var rbIdx = rawNm.lastIndexOf(']');
                var settingKey = (lbIdx > 0 && rbIdx > lbIdx) ? rawNm.substring(lbIdx + 1, rbIdx) : rawNm;
                if (!settingKey) return;
                var valStr = checked ? 'true' : 'false';
                document.querySelectorAll('input[type="hidden"][name="settings[' + settingKey + ']"], input[type="hidden"][name="' + settingKey + '"]').forEach(function(hid) {
                    hid.value = valStr;
                    hid.setAttribute('value', valStr);
                });
            }
            function syncSwitchState() {
                var checked = Boolean(cb.checked);
                pvSwitch.classList.toggle('p-highlight', checked);
                pvSwitch.setAttribute('data-p-highlight', checked ? 'true' : 'false');
                cb.setAttribute('aria-checked', checked ? 'true' : 'false');
                syncHiddenBoolInputs(checked);
            }
            pvSwitch._pvSyncState = syncSwitchState;
            cb.addEventListener('change', syncSwitchState);
            cb.addEventListener('click', function() { setTimeout(syncSwitchState, 0); });
            syncSwitchState();
        });
    };
    window.initHubitatPrimeDropdowns = function(rootEl) {
        var root = rootEl || document;
        if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(false);
        if (window._rcEnsurePvOutsideListeners) window._rcEnsurePvOutsideListeners();
        root.querySelectorAll('select').forEach(function(sel) {
            if (sel.multiple) return;
            if (sel.closest && sel.closest('.capability')) return;
            if (sel._pvDropdown) { if (sel._pvSync) sel._pvSync(); return; }
            var isCompact = sel.classList.contains('rc-pv-select-compact');
            var dd = document.createElement('div');
            dd.className = 'p-dropdown p-component p-inputwrapper p-inputwrapper-filled border-round-3xl ' + (isCompact ? 'rc-pv-dropdown-compact' : 'w-full');
            dd.setAttribute('data-pc-name', 'dropdown');
            dd.setAttribute('data-pc-section', 'root');
            dd.style.position = 'relative';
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
            panel.setAttribute('data-rc-pv-panel', '1');
            panel._pvOwner = dd;
            panel.style.display = 'none';
            panel.style.position = 'fixed';
            panel.style.zIndex = '100005';
            var itemsWrapper = document.createElement('div');
            itemsWrapper.className = 'p-dropdown-items-wrapper';
            itemsWrapper.setAttribute('data-pc-section', 'wrapper');
            itemsWrapper.style.maxHeight = '220px';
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
            var renderedSig = '';
            function getOptSig() {
                var parts = [];
                for (var i = 0; i < sel.options.length; i++) {
                    var op = sel.options[i];
                    parts.push(op.value + '::' + op.textContent + '::' + (op.disabled ? '1' : '0'));
                }
                return parts.join('|');
            }
            function syncHighlightOnly() {
                var lis = ul.children;
                for (var i = 0; i < lis.length; i++) {
                    var isSel = (i === sel.selectedIndex);
                    lis[i].classList.toggle('p-highlight', isSel);
                    lis[i].setAttribute('aria-selected', isSel ? 'true' : 'false');
                    lis[i].setAttribute('data-p-highlight', isSel ? 'true' : 'false');
                }
            }
            function syncFromSelect() {
                var selectedOpt = sel.options[sel.selectedIndex] || sel.options[0];
                labelSpan.textContent = selectedOpt ? selectedOpt.textContent : '';
                dd.classList.toggle('p-disabled', Boolean(sel.disabled));
                dd.setAttribute('data-p-disabled', sel.disabled ? 'true' : 'false');
                if (dd.classList.contains('p-overlay-open')) {
                    if (ul.children.length === sel.options.length && renderedSig === getOptSig()) syncHighlightOnly();
                    else rebuildItems();
                }
            }
            function rebuildItems() {
                ul.innerHTML = '';
                renderedSig = getOptSig();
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
                var maxVw = Math.max(160, window.innerWidth - 24);
                panel.style.minWidth = Math.min(rect.width, maxVw) + 'px';
                panel.style.maxWidth = maxVw + 'px';
                var pw = panel.offsetWidth || Math.min(rect.width, maxVw);
                var spaceBelow = window.innerHeight - rect.bottom - 12;
                var spaceAbove = rect.top - 12;
                panel.style.left = Math.max(12, Math.min(rect.left, window.innerWidth - pw - 12)) + 'px';
                if (spaceBelow < 180 && spaceAbove > spaceBelow) {
                    panel.style.top = 'auto';
                    panel.style.bottom = (window.innerHeight - rect.top + 4) + 'px';
                } else {
                    panel.style.bottom = 'auto';
                    panel.style.top = (rect.bottom + 4) + 'px';
                }
            }
            function openPanel() {
                if (sel.disabled) return;
                document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(other) {
                    if (other !== dd && other._pvClose) other._pvClose();
                });
                rebuildItems();
                panel.style.display = 'block';
                dd.classList.add('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
                labelSpan.setAttribute('aria-expanded', 'true');
                positionPanel();
                var activeLi = ul.querySelector('.p-dropdown-item.p-highlight');
                if (activeLi && activeLi.scrollIntoView) activeLi.scrollIntoView({ block: 'nearest' });
            }
            function closePanel() {
                panel.style.display = 'none';
                dd.classList.remove('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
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
    };''' + "\n" + '''
    window._rcEnsurePvOutsideListeners = function() {
        if (window._pvDropdownOutsideBound) return;
        window._pvDropdownOutsideBound = true;
        document.addEventListener('click', function(e) {
            document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(dd) {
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
            document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(dd) {
                if (dd._pvPosition) dd._pvPosition();
            });
        });
        window.addEventListener('scroll', function(e) {
            document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(dd) {
                if (dd._pvPanel && e && e.target && dd._pvPanel.contains(e.target)) return;
                if (dd._pvPosition) dd._pvPosition();
            });
        }, true);
    };
    window._rcPvChevronSvg = '<svg width="14" height="14" viewBox="0 0 14 14" fill="none" xmlns="http://www.w3.org/2000/svg" class="p-icon p-dropdown-trigger-icon" aria-hidden="true"><path d="M7.017 10.4a.8.8 0 0 1-.56-.23L1.14 4.85a.75.75 0 0 1 1.13-1.1l4.75 4.72 4.75-4.72a.75.75 0 1 1 1.13 1.06L7.58 10.13a.8.8 0 0 1-.56.27Z" fill="currentColor"/></svg>';
    window.createPrimeSingleSelectDropdown = function(opts) {
        window._rcEnsurePvOutsideListeners();
        var cfg = opts || {};
        var items = Array.isArray(cfg.options) ? cfg.options.map(function(p) {
            return Array.isArray(p) ? { value: String(p[0]), label: String(p[1]) } : { value: String(p.value), label: String(p.label) };
        }) : [];
        var curVal = cfg.value !== undefined ? String(cfg.value) : (items[0] ? items[0].value : '');
        var isDis = Boolean(cfg.disabled);
        var dd = document.createElement('div');
        dd.className = 'p-dropdown p-component p-inputwrapper p-inputwrapper-filled border-round-3xl rc-pv-dropdown-compact' + (isDis ? ' p-disabled' : '');
        dd.style.position = 'relative';
        var labelSpan = document.createElement('span');
        labelSpan.className = 'p-dropdown-label p-inputtext';
        labelSpan.setAttribute('tabindex', '0');
        labelSpan.setAttribute('role', 'combobox');
        labelSpan.setAttribute('aria-haspopup', 'listbox');
        labelSpan.setAttribute('aria-expanded', 'false');
        if (cfg.ariaLabel) labelSpan.setAttribute('aria-label', cfg.ariaLabel);
        var triggerDiv = document.createElement('div');
        triggerDiv.className = 'p-dropdown-trigger';
        triggerDiv.innerHTML = window._rcPvChevronSvg;
        dd.appendChild(labelSpan);
        dd.appendChild(triggerDiv);
        var panel = document.createElement('div');
        panel.className = 'p-dropdown-panel p-component';
        panel.setAttribute('data-rc-pv-panel', '1');
        panel._pvOwner = dd;
        panel.style.cssText = 'display:none;position:fixed;z-index:100005';
        if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(false);
        var itemsWrapper = document.createElement('div');
        itemsWrapper.className = 'p-dropdown-items-wrapper';
        itemsWrapper.style.cssText = 'max-height:240px;overflow-y:auto';
        var ul = document.createElement('ul');
        ul.className = 'p-dropdown-items';
        ul.setAttribute('role', 'listbox');
        itemsWrapper.appendChild(ul);
        panel.appendChild(itemsWrapper);
        document.body.appendChild(panel);
        dd._pvPanel = panel;
        function syncLabel() {
            var found = items[0] || null;
            for (var i = 0; i < items.length; i++) {
                if (items[i].value === curVal) { found = items[i]; break; }
            }
            labelSpan.textContent = found ? found.label : '';
            var lis = ul.children;
            for (var j = 0; j < lis.length; j++) {
                var isS = Boolean(items[j] && items[j].value === curVal);
                lis[j].classList.toggle('p-highlight', isS);
                lis[j].setAttribute('aria-selected', isS ? 'true' : 'false');
            }
        }
        function rebuildItems() {
            ul.innerHTML = '';
            items.forEach(function(it) {
                var isS = (it.value === curVal);
                var li = document.createElement('li');
                li.className = 'p-dropdown-item' + (isS ? ' p-highlight' : '');
                li.setAttribute('role', 'option');
                li.setAttribute('aria-label', it.label);
                li.setAttribute('aria-selected', isS ? 'true' : 'false');
                li.textContent = it.label;
                li.addEventListener('mousedown', function(e) { e.preventDefault(); });
                li.addEventListener('click', function(e) {
                    e.preventDefault();
                    e.stopPropagation();
                    var changed = (curVal !== it.value);
                    curVal = it.value;
                    syncLabel();
                    closePanel();
                    if (changed && typeof cfg.onChange === 'function') cfg.onChange(curVal);
                });
                ul.appendChild(li);
            });
        }
        function positionPanel() {
            var r = dd.getBoundingClientRect(), sb = window.innerHeight - r.bottom - 12, sa = r.top - 12;
            var maxVw = Math.max(160, window.innerWidth - 24);
            var minW = Math.min(Math.max(r.width, 210), maxVw);
            panel.style.minWidth = minW + 'px';
            panel.style.maxWidth = maxVw + 'px';
            var pw = panel.offsetWidth || minW;
            panel.style.left = Math.max(12, Math.min(r.left, window.innerWidth - pw - 12)) + 'px';
            if (sb < 180 && sa > sb) { panel.style.top = 'auto'; panel.style.bottom = (window.innerHeight - r.top + 4) + 'px'; }
            else { panel.style.bottom = 'auto'; panel.style.top = (r.bottom + 4) + 'px'; }
        }
        function openPanel() {
            if (isDis) return;
            document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(o) { if (o !== dd && o._pvClose) o._pvClose(); });
            rebuildItems();
            panel.style.display = 'block';
            dd.classList.add('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
            labelSpan.setAttribute('aria-expanded', 'true');
            positionPanel();
        }
        function closePanel() {
            panel.style.display = 'none';
            dd.classList.remove('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
            labelSpan.setAttribute('aria-expanded', 'false');
        }
        dd._pvClose = closePanel;
        dd._pvPosition = positionPanel;
        dd.addEventListener('click', function(e) { e.preventDefault(); e.stopPropagation(); if (dd.classList.contains('p-overlay-open')) closePanel(); else openPanel(); });
        labelSpan.addEventListener('keydown', function(e) {
            if (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown') { e.preventDefault(); if (!dd.classList.contains('p-overlay-open')) openPanel(); }
            else if (e.key === 'Escape') closePanel();
        });
        rebuildItems();
        syncLabel();
        return {
            el: dd,
            getValue: function() { return curVal; },
            setValue: function(v, silent) { curVal = String(v); syncLabel(); if (!silent && typeof cfg.onChange === 'function') cfg.onChange(curVal); },
            setOptions: function(newOpts) {
                items = Array.isArray(newOpts) ? newOpts.map(function(p) {
                    return Array.isArray(p) ? { value: String(p[0]), label: String(p[1]) } : { value: String(p.value), label: String(p.label) };
                }) : [];
                rebuildItems();
                syncLabel();
            },
            setDisabled: function(flag) { isDis = Boolean(flag); dd.classList.toggle('p-disabled', isDis); if (isDis) closePanel(); }
        };
    };
    window.createPrimeMultiSelectDropdown = function(opts) {
        window._rcEnsurePvOutsideListeners();
        var cfg = opts || {};
        var options = [];
        var allMode = true;
        var excluded = {};
        var included = {};
        var isDis = Boolean(cfg.disabled);
        var dd = document.createElement('div');
        dd.className = 'p-dropdown p-component p-inputwrapper p-inputwrapper-filled border-round-3xl rc-pv-dropdown-compact rc-pv-multiselect' + (isDis ? ' p-disabled' : '');
        dd.style.position = 'relative';
        var labelSpan = document.createElement('span');
        labelSpan.className = 'p-dropdown-label p-inputtext';
        labelSpan.setAttribute('tabindex', '0');
        labelSpan.setAttribute('role', 'combobox');
        labelSpan.setAttribute('aria-haspopup', 'listbox');
        labelSpan.setAttribute('aria-expanded', 'false');
        if (cfg.ariaLabel) labelSpan.setAttribute('aria-label', cfg.ariaLabel);
        var triggerDiv = document.createElement('div');
        triggerDiv.className = 'p-dropdown-trigger';
        triggerDiv.innerHTML = window._rcPvChevronSvg;
        dd.appendChild(labelSpan);
        dd.appendChild(triggerDiv);
        var panel = document.createElement('div');
        panel.className = 'p-dropdown-panel p-component rc-pv-ms-panel';
        panel.setAttribute('data-rc-pv-panel', '1');
        panel._pvOwner = dd;
        panel.style.cssText = 'display:none;position:fixed;z-index:100005';
        if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(false);
        var hdrRow = document.createElement('div');
        hdrRow.className = 'rc-pv-ms-header';
        var hdrBox = document.createElement('span');
        hdrBox.className = 'rc-pv-ms-chk is-checked';
        hdrBox.innerHTML = '<i class="fa-regular fa-check"></i>';
        var hdrLbl = document.createElement('span');
        hdrLbl.className = 'rc-pv-ms-hdr-lbl';
        hdrLbl.textContent = 'Select All';
        hdrRow.appendChild(hdrBox);
        hdrRow.appendChild(hdrLbl);
        hdrRow.addEventListener('mousedown', function(e) { e.preventDefault(); });
        var itemsWrapper = document.createElement('div');
        itemsWrapper.className = 'p-dropdown-items-wrapper';
        itemsWrapper.style.cssText = 'max-height:240px;overflow-y:auto';
        var ul = document.createElement('ul');
        ul.className = 'p-dropdown-items';
        ul.setAttribute('role', 'listbox');
        itemsWrapper.appendChild(ul);
        panel.appendChild(hdrRow);
        panel.appendChild(itemsWrapper);
        document.body.appendChild(panel);
        dd._pvPanel = panel;
        function isChecked(v) { return allMode ? !excluded[v] : Boolean(included[v]); }
        function getCheckedList() {
            var out = [];
            for (var i = 0; i < options.length; i++) { if (isChecked(options[i])) out.push(options[i]); }
            return out;
        }
        function syncLabel() {
            if (options.length === 0) {
                labelSpan.textContent = cfg.allLabel || 'All';
                hdrBox.classList.add('is-checked');
                return;
            }
            var sel = getCheckedList();
            if (sel.length === options.length) {
                allMode = true; excluded = {}; included = {};
                labelSpan.textContent = cfg.allLabel || 'All';
                hdrBox.classList.add('is-checked');
            } else {
                hdrBox.classList.remove('is-checked');
                labelSpan.textContent = sel.length === 0 ? (cfg.emptyLabel || 'None') : (sel.length === 1 ? sel[0] : (sel.length + ' ' + (cfg.unitPlural || 'Selected')));
            }
        }
        function rebuildItems() {
            ul.innerHTML = '';
            options.forEach(function(optVal) {
                var chk = isChecked(optVal);
                var li = document.createElement('li');
                li.className = 'p-dropdown-item rc-pv-ms-item' + (chk ? ' p-highlight' : '');
                li.setAttribute('role', 'option');
                li.setAttribute('aria-selected', chk ? 'true' : 'false');
                var box = document.createElement('span');
                box.className = 'rc-pv-ms-chk' + (chk ? ' is-checked' : '');
                box.innerHTML = '<i class="fa-regular fa-check"></i>';
                var txt = document.createElement('span');
                txt.className = 'rc-pv-ms-lbl';
                txt.textContent = optVal;
                var onlyBtn = document.createElement('button');
                onlyBtn.className = 'rc-pv-ms-only';
                onlyBtn.type = 'button';
                onlyBtn.textContent = 'Only';
                onlyBtn.title = 'Select only ' + optVal;
                onlyBtn.addEventListener('mousedown', function(e) { e.preventDefault(); e.stopPropagation(); });
                onlyBtn.addEventListener('click', function(e) {
                    e.preventDefault(); e.stopPropagation();
                    allMode = false; excluded = {}; included = {}; included[optVal] = true;
                    syncLabel(); rebuildItems();
                    if (cfg.onChange) cfg.onChange();
                });
                li.appendChild(box); li.appendChild(txt); li.appendChild(onlyBtn);
                li.addEventListener('mousedown', function(e) { e.preventDefault(); });
                li.addEventListener('click', function(e) {
                    e.preventDefault(); e.stopPropagation();
                    var next = !isChecked(optVal);
                    if (allMode) { if (next) delete excluded[optVal]; else excluded[optVal] = true; }
                    else { if (next) included[optVal] = true; else delete included[optVal]; }
                    syncLabel(); rebuildItems();
                    if (cfg.onChange) cfg.onChange();
                });
                ul.appendChild(li);
            });
        }
        hdrRow.addEventListener('click', function(e) {
            e.preventDefault(); e.stopPropagation();
            var sel = getCheckedList();
            allMode = !(options.length > 0 && sel.length === options.length);
            excluded = {}; included = {};
            syncLabel(); rebuildItems();
            if (cfg.onChange) cfg.onChange();
        });
        function positionPanel() {
            var r = dd.getBoundingClientRect(), sb = window.innerHeight - r.bottom - 12, sa = r.top - 12;
            var maxVw = Math.max(160, window.innerWidth - 24);
            var minW = Math.min(Math.max(r.width, 255), maxVw);
            panel.style.minWidth = minW + 'px';
            panel.style.maxWidth = maxVw + 'px';
            var pw = panel.offsetWidth || minW;
            panel.style.left = Math.max(12, Math.min(r.left, window.innerWidth - pw - 12)) + 'px';
            if (sb < 200 && sa > sb) { panel.style.top = 'auto'; panel.style.bottom = (window.innerHeight - r.top + 4) + 'px'; }
            else { panel.style.bottom = 'auto'; panel.style.top = (r.bottom + 4) + 'px'; }
        }
        function openPanel() {
            if (isDis || options.length === 0) return;
            document.querySelectorAll('.p-dropdown.p-overlay-open').forEach(function(o) { if (o !== dd && o._pvClose) o._pvClose(); });
            rebuildItems();
            panel.style.display = 'block';
            dd.classList.add('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
            labelSpan.setAttribute('aria-expanded', 'true');
            positionPanel();
        }
        function closePanel() {
            panel.style.display = 'none';
            dd.classList.remove('p-focus', 'p-overlay-open', 'p-inputwrapper-focus');
            labelSpan.setAttribute('aria-expanded', 'false');
        }
        dd._pvClose = closePanel;
        dd._pvPosition = positionPanel;
        dd.addEventListener('click', function(e) { e.preventDefault(); e.stopPropagation(); if (dd.classList.contains('p-overlay-open')) closePanel(); else openPanel(); });
        labelSpan.addEventListener('keydown', function(e) {
            if (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown') { e.preventDefault(); if (!dd.classList.contains('p-overlay-open')) openPanel(); }
            else if (e.key === 'Escape') closePanel();
        });
        syncLabel();
        return {
            el: dd,
            setOptions: function(arr) {
                var seen = {}, clean = [];
                (arr || []).forEach(function(x) { var s = String(x || '').trim(); if (s && !seen[s]) { seen[s] = true; clean.push(s); } });
                clean.sort(function(a, b) { return a.localeCompare(b, 'da', { numeric: true, sensitivity: 'base' }); });
                options = clean;
                syncLabel();
                if (dd.classList.contains('p-overlay-open')) rebuildItems();
            },
            isAllSelected: function() { return options.length === 0 || getCheckedList().length === options.length; },
            getSelectedValues: function() { return getCheckedList(); },
            isAllowed: function(val) { return options.length === 0 || isChecked(String(val || '').trim()); },
            selectOnly: function(val, silent) {
                var s = String(val || '').trim();
                allMode = false; excluded = {}; included = {};
                if (s) included[s] = true;
                syncLabel();
                if (dd.classList.contains('p-overlay-open')) rebuildItems();
                if (!silent && cfg.onChange) cfg.onChange();
            },
            resetAll: function(silent) {
                allMode = true; excluded = {}; included = {};
                syncLabel();
                if (dd.classList.contains('p-overlay-open')) rebuildItems();
                if (!silent && cfg.onChange) cfg.onChange();
            },
            setDisabled: function(flag) { isDis = Boolean(flag); dd.classList.toggle('p-disabled', isDis); if (isDis) closePanel(); }
        };
    };''' + "\n" + '''
    window.autoCommitHubitatAppInstall = function(targetAppId, forceCommit) {
        if (!targetAppId) return Promise.resolve(false);
        var targetId = String(targetAppId), storageFlag = 'rc_hfb_committed_' + targetId;
        if (!forceCommit) {
            try { if (sessionStorage.getItem(storageFlag) === 'true') return Promise.resolve(false); } catch (eStorage) {}
        }
        return new Promise(function(resolve) {
            setTimeout(function() {
                try {
                    var bodyParams = new URLSearchParams();
                    var form = document.querySelector('form[action*="/installedapp/"]') || document.getElementById('formApp') || document.querySelector('form');
                    var formIdEl = form ? form.querySelector('input[name="id"]') : null;
                    if (form && (!formIdEl || String(formIdEl.value) === targetId)) {
                        var fd = new FormData(form);
                        fd.forEach(function(val, key) { if (typeof val === 'string') bodyParams.append(key, val); });
                    }
                    bodyParams.set('id', targetId);
                    bodyParams.set('formAction', 'update');
                    if (!bodyParams.get('_action_update')) bodyParams.set('_action_update', 'Done');
                    fetch('/installedapp/update/json', {
                        method: 'POST',
                        credentials: 'same-origin',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8', 'X-Requested-With': 'XMLHttpRequest' },
                        body: bodyParams.toString()
                    }).then(function(resp) {
                        if (resp && resp.ok && !(resp.redirected && resp.url && resp.url.indexOf('/login') !== -1)) {
                            try { sessionStorage.setItem(storageFlag, 'true'); } catch (eS) {}
                            resolve(true);
                        } else {
                            resolve(false);
                        }
                    }).catch(function(err) {
                        console.warn('[Hub Flow Builder] autoCommitHubitatAppInstall note:', err && err.message ? err.message : err);
                        resolve(false);
                    });
                } catch (eCommit) { resolve(false); }
            }, 100);
        });
    };''')
    }
}

Map mainPage(Map params = null) {
    Boolean oauthActive = ensureAccessToken()
    ensureInitialInstallDefaults()
    if (state.isInstalled != true) {
        state.isInstalled = true
        initialize()
    }
    Boolean inlinePoolSync = !isDevicePoolConfigured() || (params?.syncDevices?.toString() == "1")
    int initialFlowCnt = (getChildApps()?.count { it != null } ?: 0) as int
    int initialDevCnt = (state.cachedAuthorizedDevCnt != null)
        ? (state.cachedAuthorizedDevCnt as int)
        : countCapabilitySelections()

    Boolean enginePaused = isEngineDisabled()

    dynamicPage(name: "mainPage", title: "", install: true, uninstall: true) {
        if (inlinePoolSync) {
            section {
                paragraph """${renderParentPageHeadStyles()}<div class="rc-seed-marker native-config-hidden" style="display:none!important;"></div>"""
                input "devicePoolConfiguredFlag", "bool", title: "", defaultValue: true, width: 12
                DEVICE_POOL_CATALOG.each { Map cat ->
                    input(
                        name: cat.input as String,
                        type: cat.cap as String,
                        title: cat.title as String,
                        multiple: true,
                        required: false,
                        hideWhenEmpty: true,
                        width: 12
                    )
                }
            }
        }

        section {
            StringBuilder topHtml = new StringBuilder(16384)
            topHtml.append(renderAppHeaderOverview(!inlinePoolSync))
            if (!oauthActive) {
                topHtml.append(stripLibraryMarkers("""
                    <div class="reliability-center w-full"><div class="surface-card border-1 surface-border border-round-lg p-3 mb-3 flex align-items-center gap-3">
                        <span class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-warning" aria-hidden="true"><i class="fa-regular fa-triangle-exclamation text-xl"></i></span>
                        <div class="text-sm line-height-3"><strong>OAuth Setup Required:</strong> To enable the standalone Visual Flow Canvas, go to <em>Developer Tools &rarr; Apps Code</em>, open this app, click the <strong>OAuth</strong> button in the top toolbar, and click <strong>Update</strong>.</div>
                    </div></div>
                """))
            }
            topHtml.append(stripLibraryMarkers("""
                <div id="appPausedBanner" class="reliability-center w-full" style="${enginePaused ? '' : 'display:none;'}"><div class="surface-card border-1 surface-border border-round-lg p-3 mb-3 flex align-items-center gap-3">
                    <span class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-warning" aria-hidden="true"><i class="fa-regular fa-circle-pause text-xl"></i></span>
                    <div class="text-sm line-height-3"><strong>Automation Engine Paused:</strong> Flow execution is currently disabled. Flows remain editable in the Visual Flow Canvas below.</div>
                </div></div>
            """))
            topHtml.append(renderTopProxyKpiCards(initialDevCnt, initialFlowCnt))
            paragraph topHtml.toString()

            href name: "toConfigPage",
                 title: "Flow Engine Configuration",
                 page: "configPage",
                 description: ""

            paragraph renderMainPageAccordionsAndScript(initialFlowCnt, inlinePoolSync)
        }
    }
}

String renderAppHeaderOverview(Boolean includeHeadStyles = true) {
    String canvasUrl = getFlowCanvasUrl()
    String headBlock = includeHeadStyles ? renderParentPageHeadStyles() : ""
    return stripLibraryMarkers("""
        ${headBlock}
        <div class="reliability-center w-full">
            <div class="rc-hub-topbar flex justify-content-end align-items-center mb-3">
                <div class="rc-hub-topbar-actions flex flex-wrap gap-2">
                    <span class="p-button p-component p-button-icon-only p-button-rounded p-button-text home-page-icon-button flex-shrink-0 rc-help-trigger rc-topbar-help-trigger" tabindex="0" aria-label="Overview &amp; Quick Guide" data-pc-name="button" data-pc-section="root">
                        <span class="p-button-icon fa-regular fa-circle-question" data-pc-section="icon"></span>
                        <span class="p-button-label" data-pc-section="label">&nbsp;</span>
                        <span class="rc-help-popup rc-topbar-help-popup surface-card border-1 surface-border border-round-lg p-3">
                            <span class="block font-semibold text-base text-900 mb-2">Overview &amp; Quick Guide</span>
                            <span class="block text-sm text-600 line-height-3 mb-2">Build, simulate, and run structured visual flow automations with Required Expressions, multi-event (OR) Triggers, multi-step (THEN) Actions, solar &amp; per-mode presets, stateful mid-flow Waits, and optional MCP control.</span>
                            <ol class="mt-2 pt-2 pl-4 mb-0 text-sm text-900 line-height-3 border-top-1 surface-border">
                                <li class="mb-1"><strong>Enable/Disable &amp; Configure:</strong> Click the green/red <strong>bolt icon</strong> on the first card to pause or resume the Automation Engine, or click <strong>Configure</strong> (or the gear icon) to manage backup retention, Flow Version History, hub-restart state handling (resume vs. reset in-flight waits/repeats), Multi-Action Card Import Consolidation, Visual Flow Canvas live values, Single-Lane Canvas Mode, Compact vs. Verbose full-width status pills, and the built-in MCP Server. All hub devices are available automatically.</li>
                                <li class="mb-1"><strong>Create, Duplicate, Simulate, Inspect &amp; Reset Flows:</strong> In <strong>Flow Management</strong>, every row shows a live execution state pill (<em>Ready</em>, <em>Waiting</em>, <em>Repeating</em>, <em>Gated</em>, or <em>Paused</em> &mdash; or the full active step title / <em>Required Expression False</em> in <strong>Verbose</strong> mode); click <strong>Duplicate</strong> (or <strong>Duplicate...</strong>) to clone any Flow under a new name; click a Flow title to inspect its read-only diagram, live status, attributes, and execution trace; click <strong>Edit</strong> (or the top-bar diagram icon) to open the Visual Flow Canvas — use <strong>Actions &rarr; Simulate</strong> for the zero-side-effect <strong>Interactive Step-Through Simulator</strong>, select any step for <strong>Step actions &rarr; Disable / Execute / Delete</strong>, or use the <strong>Actions</strong> menu for Run, Reset State, Duplicate &amp; JSON operations; click any Flow's status circle to toggle Active/Paused, or use <strong>All On</strong> / <strong>All Off</strong> / <strong>Reset All</strong>.</li>
                                <li class="mb-1"><strong>Consolidated Rule Import (41 Sources):</strong> Expand <strong>Import Rules etc.</strong> to automatically scan installed Hubitat rules live (or load offline Hubitat <em>Export/Import/Clone</em> <code>.json</code> rule files), browse <strong>Installed Sources</strong> and <strong>Not Installed Sources</strong> (with direct Documentation links, Native vs. Community type &amp; rule counts, numerical Compatibility scores, and Compatibility remarks with hover details), and import selected rules from <strong>Import Candidates</strong> in one batch.</li>
                                <li><strong>Backup &amp; Restore:</strong> Expand <strong>File Management</strong> (or click the top-bar folder icon) to export/import portable JSON flow bundles (or Hubitat <em>Export/Import/Clone</em> <code>.json</code> files) or manage daily GZIP backups in Hubitat File Manager.</li>
                            </ol>
                        </span>
                    </span>
                    <a href="${canvasUrl}" target="_blank" class="p-button p-component p-button-icon-only p-button-rounded p-button-text home-page-icon-button app-button-link flex-shrink-0" title="Open Visual Flow Canvas" aria-label="Open Visual Flow Canvas" data-pc-name="button" data-pc-section="root">
                        <span class="p-button-icon fa-regular fa-diagram-project" data-pc-section="icon"></span>
                        <span class="p-button-label" data-pc-section="label">&nbsp;</span>
                    </a>
                    <a href="/hub/fileManager" target="_blank" class="p-button p-component p-button-icon-only p-button-rounded p-button-text home-page-icon-button app-button-link flex-shrink-0" title="Open Hubitat File Manager" aria-label="Open Hubitat File Manager" data-pc-name="button" data-pc-section="root">
                        <span class="p-button-icon fa-regular fa-folder-tree" data-pc-section="icon"></span>
                        <span class="p-button-label" data-pc-section="label">&nbsp;</span>
                    </a>
                    <button type="button" id="topGearConfigBtn" class="p-button p-component p-button-icon-only p-button-rounded p-button-text home-page-icon-button flex-shrink-0" title="Flow Engine Settings" aria-label="Flow Engine Settings" data-pc-name="button" data-pc-section="root">
                        <span class="p-button-icon fa-regular fa-gear" data-pc-section="icon"></span>
                        <span class="p-button-label" data-pc-section="label">&nbsp;</span>
                    </button>
                </div>
            </div>
        </div>
    """)
}

String renderTopProxyKpiCards(Integer preloadedAuthCnt = null, Integer initialFlowCnt = 0) {
    Boolean paused = isEngineDisabled()
    int devCount = (preloadedAuthCnt != null) ? preloadedAuthCnt.intValue() : getAuthorizedDeviceMap().size()
    int subAppCount = (initialFlowCnt != null) ? initialFlowCnt.intValue() : 0
    int initialActiveCnt = (subAppCount == 0) ? 0 : ((state.cachedActiveFlowCnt != null) ? (state.cachedActiveFlowCnt as int) : 0)
    String initialBreakdown = (subAppCount > 0) ? "Loading flow states..." : "0 active &middot; 0 waiting &middot; 0 paused"
    List backupDates = (state.knownBackupDates instanceof List) ? (List) state.knownBackupDates : []
    int backupDays = backupDates.size()
    String retStr = (settings?.backupRetentionDays != null ? settings.backupRetentionDays : 90).toString()
    Boolean mcpOn = isMcpServerEnabled()
    String mcpLabel = mcpOn
        ? "MCP Server (${isMcpWriteEnabled() ? 'Read & Write' : 'Read-Only'})"
        : "MCP Server disabled"
    String bkFmt = (getHubTimeFormat() == "12") ? "MM/dd h:mm a" : "MM/dd HH:mm"
    String lastBkStr = state.lastBackupAt ? new Date(state.lastBackupAt as Long).format(bkFmt, location?.timeZone ?: TimeZone.getDefault()) : "--"

    String collBtnStateCls = paused ? "is-disabled" : "is-enabled"
    String collBtnTitle = paused ? "Automation Engine disabled - click to enable" : "Automation Engine enabled - click to disable"
    String engineStatusTitle = paused ? "Engine paused" : "Devices available"

    return stripLibraryMarkers("""
        <div class="reliability-center w-full">
            <div class="grid mb-2">
                <div class="col-12 lg:col-4">
                    <section id="dataCollectionProxyCard" class="surface-card border-1 surface-border border-round-lg p-3 h-full flex flex-wrap align-items-center gap-3">
                        <button type="button" id="appEnableToggleBtn" class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem rc-app-enable-btn ${collBtnStateCls}" data-enabled="${!paused}" title="${collBtnTitle}" aria-label="${collBtnTitle}">
                            <i class="fa-regular fa-bolt text-xl"></i>
                        </button>
                        <div class="flex-1 min-w-0">
                            <div id="kpiAuthorizedDevCnt" class="text-2xl font-semibold">${devCount}</div>
                            <div id="kpiEngineStatusTitle" class="font-medium">${engineStatusTitle}</div>
                            <div id="kpiEngineSubSummary" class="text-sm text-600 mt-1">Event-driven &middot; <span id="kpiEngineActiveFlowsCnt">${initialActiveCnt}</span> active flow<span id="kpiEngineActiveFlowsPlural">${initialActiveCnt == 1 ? '' : 's'}</span></div>
                        </div>
                        <button type="button" id="openConfigPageBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0">
                            <span class="p-button-icon p-button-icon-left fa-regular fa-sliders-up"></span>
                            <span class="p-button-label">Configure</span>
                        </button>
                    </section>
                </div>
                <div class="col-12 lg:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <span class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-warning" aria-hidden="true">
                            <i class="fa-regular fa-diagram-project text-xl"></i>
                        </span>
                        <div>
                            <div id="kpiSubAppCount" class="text-2xl font-semibold">${subAppCount}</div>
                            <div class="font-medium">Flows</div>
                            <div id="kpiSubAppBreakdown" class="text-sm text-600 mt-1">${initialBreakdown}</div>
                        </div>
                    </section>
                </div>
                <div class="col-12 lg:col-4">
                    <section class="surface-card border-1 surface-border border-round-lg p-3 h-full flex align-items-center gap-3">
                        <span class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info" aria-hidden="true">
                            <i class="fa-regular fa-calendar-days text-xl"></i>
                        </span>
                        <div>
                            <div class="text-2xl font-semibold">${backupDays}</div>
                            <div class="font-medium">Backup days stored</div>
                            <div class="text-sm text-600 mt-1">${escapeHtml(mcpLabel)}</div>
                        </div>
                    </section>
                </div>
            </div>
            <div class="flex flex-wrap align-items-center gap-2 text-sm text-600 mb-3" role="status">
                <span id="statusAuthorizedDevTxt">${devCount} hub device${devCount == 1 ? '' : 's'} available</span>
                <span aria-hidden="true">&middot;</span>
                <span>Mode ${escapeHtml((location?.mode ?: '--').toString())}</span>
                <span aria-hidden="true">&middot;</span>
                <span>Last backup <span id="headerLastBackupVal">${escapeHtml(lastBkStr)}</span></span>
                <span aria-hidden="true">&middot;</span>
                <span>${escapeHtml(mcpLabel)}</span>
                <span aria-hidden="true">&middot;</span>
                <span>Retention ${retStr} days; daily auto-compression enabled</span>
            </div>
        </div>
    """)
}

String renderMainPageAccordionsAndScript(Integer initialFlowCnt = 0, Boolean inlinePoolSync = false) {
    int flowCnt = (initialFlowCnt != null) ? initialFlowCnt.intValue() : 0
    String rawTok = (state.accessToken ?: "").toString()
    String tok = rawTok ? URLEncoder.encode(rawTok, "UTF-8") : ""
    String apiListUrl = "/apps/api/${app.id}/api/flows/list?access_token=${tok}"
    String apiCreateUrl = "/apps/api/${app.id}/api/flows/create?access_token=${tok}"
    String apiDuplicateUrl = "/apps/api/${app.id}/api/flows/duplicate?access_token=${tok}"
    String apiPauseUrl = "/apps/api/${app.id}/api/flows/pause?access_token=${tok}"
    String apiPauseAllUrl = "/apps/api/${app.id}/api/flows/pause-all?access_token=${tok}"
    String apiResetUrl = "/apps/api/${app.id}/api/flows/reset?access_token=${tok}"
    String apiResetAllUrl = "/apps/api/${app.id}/api/flows/reset-all?access_token=${tok}"
    String apiDeleteUrl = "/apps/api/${app.id}/api/flows/delete?access_token=${tok}"
    String apiToggleEnabledUrl = "/apps/api/${app.id}/api/toggleEnabled?access_token=${tok}"
    String apiExportUrl = "/apps/api/${app.id}/api/backup/export?access_token=${tok}"
    String apiImportUrl = "/apps/api/${app.id}/api/backup/import?access_token=${tok}"
    String apiBackupNowUrl = "/apps/api/${app.id}/api/backup/now?access_token=${tok}"
    String apiClearBackupsUrl = "/apps/api/${app.id}/api/backup/clear?access_token=${tok}"
    String apiImportSourceFlowUrl = "/apps/api/${app.id}/api/import/source-flow?access_token=${tok}"
    String apiAnalyzeSourceFlowsUrl = "/apps/api/${app.id}/api/import/source-flows/analyze?access_token=${tok}"
    String apiParseExportJsonUrl = "/apps/api/${app.id}/api/import/export-json/parse?access_token=${tok}"
    String canvasBaseUrl = getFlowCanvasUrl()
    List<Map> seedCatalogList = DEVICE_POOL_CATALOG.collect { [input: it.input, cap: it.cap] }
    Boolean defaultAutoSelectPool = !isDevicePoolConfigured() || inlinePoolSync
    Boolean hasBackups = (state.lastBackupAt != null) || ((state.knownBackupDates instanceof List) && !((List) state.knownBackupDates).isEmpty())
    String edKey = ensureEditorKey()
    String bootJson = safeInlineJson([
        appId                : (app.id ?: "").toString(),
        editorKey            : edKey,
        initialFlowCnt       : flowCnt,
        inlinePoolSync       : (inlinePoolSync == true),
        defaultAutoSelectPool: defaultAutoSelectPool,
        seedPoolCatalog      : seedCatalogList,
        urls                 : [
            list              : apiListUrl,
            create            : apiCreateUrl,
            duplicate         : apiDuplicateUrl,
            pause             : apiPauseUrl,
            pauseAll          : apiPauseAllUrl,
            reset             : apiResetUrl,
            resetAll          : apiResetAllUrl,
            del               : apiDeleteUrl,
            toggleEnabled     : apiToggleEnabledUrl,
            imp               : apiImportUrl,
            impSourceFlow     : apiImportSourceFlowUrl,
            analyzeSourceFlows: apiAnalyzeSourceFlowsUrl,
            impExportJson     : apiParseExportJsonUrl,
            backupNow         : apiBackupNowUrl,
            clearBk           : apiClearBackupsUrl,
            canvasBase        : canvasBaseUrl
        ]
    ])
    String mountFn = "_rcMountFlowParentMain_${HFB_STATIC_VERSION}"
    String jsUrl = getStaticAssetApiUrl("parent_js")
    String scriptBlockHtml = jsUrl
        ? """<script>(function(){var b=${bootJson},fn='${mountFn}',u='${jsUrl}';if(typeof window[fn]==='function'){window[fn](b);return;}var s=document.createElement('script');s.src=u;s.async=false;s.onload=function(){if(typeof window[fn]==='function')window[fn](b);};document.head.appendChild(s);})();</script>"""
        : """<script>(function(){${getParentDashboardBundleJs()}\nwindow['${mountFn}'](${bootJson});})();</script>"""
    String initialListPlaceholder = (flowCnt > 0)
        ? """<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm"><i class="fa-regular fa-spinner fa-spin mr-2"></i>Loading ${flowCnt} Flow${flowCnt == 1 ? '' : 's'}...</div>"""
        : """<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm">No Flows created yet. Enter a name below and click Save to create one.</div>"""

    return stripLibraryMarkers("""
        <details id="subAppMgmtAccordion" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3 hubitat-accordion" data-pc-name="card" data-pc-section="root" open>
            <summary>
                <div class="hubitat-summary-left"><span>Flow Management</span></div>
                <div class="hubitat-summary-right">
                    <span id="subAppTotalCount" class="text-sm text-500 font-normal">${flowCnt} total</span>
                    <span id="subAppMgmtAccordionIcon" class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span>
                </div>
            </summary>
            <div class="rc-accordion-body" data-pc-section="content">
                    <div class="mb-3">
                        <div class="flex flex-wrap align-items-center justify-content-between gap-2 mb-2 w-full">
                            <div class="font-bold pl-2 flex align-items-center m-0">
                                <span>Existing Flows</span>
                                <span class="rc-help-trigger" tabindex="0"><i class="fa-regular fa-circle-question"></i><span class="rc-help-popup">Manage your Flows. Filter by name, device, status, or origin using the search bar. Every row shows its live execution state (<em>Ready</em>, <em>Waiting</em>, <em>Repeating</em>, <em>Gated</em>, or <em>Paused</em> &mdash; or the full active step title / <em>Required Expression False</em> on a full-width pill when <strong>Verbose Flow Status Pills</strong> is enabled in Configuration). Click a flow title to view its live flow diagram and trace, click <strong>Duplicate</strong> to clone a flow under a new name, click <strong>Edit</strong> to launch the Visual Flow Canvas, click the status circle to toggle Active/Paused, or use <strong>All On</strong>, <strong>All Off</strong>, and <strong>Reset All</strong> (clears pending waits, active repeats, stays timers, and optionally resets local variables).</span></span>
                            </div>
                            <div id="bulkFlowToggleGroup" class="flex flex-wrap align-items-center gap-2 ml-auto" style="${flowCnt > 0 ? 'display:flex;' : 'display:none;'}">
                                <span id="allFlowsOnBtnWrap" class="rc-disabled-tip-wrap is-disabled-wrap" title="All Flows are already active"><button type="button" id="allFlowsOnBtn" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap p-disabled" disabled><span class="p-button-icon p-button-icon-left fa-regular fa-play"></span><span class="p-button-label">All On</span></button></span>
                                <span id="allFlowsOffBtnWrap" class="rc-disabled-tip-wrap is-disabled-wrap" title="All Flows are already paused"><button type="button" id="allFlowsOffBtn" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap p-disabled" disabled><span class="p-button-icon p-button-icon-left fa-regular fa-pause"></span><span class="p-button-label">All Off</span></button></span>
                                <button type="button" id="resetAllFlowsBtn" class="p-button p-component reliability-action-button p-button-rounded rc-sensor-mini-btn white-space-nowrap" title="Clear pending waits, active repeats &amp; timers across all Flows"><span class="p-button-icon p-button-icon-left fa-regular fa-rotate-left"></span><span class="p-button-label">Reset All</span></button>
                            </div>
                        </div>
                        <div id="mainFlowFilterBar" class="flex align-items-center gap-2 mb-2 w-full" style="${flowCnt > 0 ? 'display:flex;' : 'display:none;'}">
                            <input type="text" id="mainFlowSearchInput" class="p-inputtext p-component border-round-3xl flex-1" style="height:2.4rem;min-width:14rem;font-size:1rem;padding:0 1rem;" placeholder="Search Flows by name, device, status, or origin..." aria-label="Search Flows by name, device, status, or origin..." data-pc-name="inputtext" data-pc-section="root">
                            <div id="mainFlowStatusFilterWrap">
                                <select id="mainFlowStatusFilter" class="rc-pv-dropdown-bulk" style="height:2.4rem;width:100%;" aria-label="Filter Flows by status">
                                    <option value="all" selected>All Statuses</option>
                                    <option value="active">Active</option>
                                    <option value="inflight">In-Flight (Waiting / Repeating)</option>
                                    <option value="paused">Paused</option>
                                </select>
                            </div>
                        </div>
                        <div id="subAppListContainer" class="flex flex-column gap-2 w-full">${initialListPlaceholder}</div>
                    </div>
                    <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3">
                        <div class="flex align-items-start gap-3 flex-1 min-w-0">
                            <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"><i class="fa-regular fa-plus text-xl"></i></div>
                            <div class="flex-1 min-w-0">
                                <label for="newSubAppNameInput" class="font-bold pl-2 flex align-items-center mb-1">
                                    <span>Create New Flow</span>
                                    <span class="rc-help-trigger" tabindex="0"><i class="fa-regular fa-circle-question"></i><span class="rc-help-popup">Enter a name for a brand-new Flow (or leave blank to auto-name) and click Save or Save and Open Flow, or click Duplicate... to pick an existing Flow and rename the copy before saving.</span></span>
                                </label>
                                <input type="text" id="newSubAppNameInput" class="p-inputtext p-component w-full border-round-3xl" placeholder="Enter Flow name..." aria-label="Enter Flow name..." data-pc-name="inputtext" data-pc-section="root">
                            </div>
                        </div>
                        <div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">
                            <button type="button" id="saveNewSubAppBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0"><span class="p-button-icon p-button-icon-left fa-regular fa-floppy-disk"></span><span class="p-button-label">Save</span></button>
                            <button type="button" id="saveAndOpenNewSubAppBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0"><span class="p-button-icon p-button-icon-left fa-regular fa-arrow-up-right-from-square"></span><span class="p-button-label">Save and Open Flow</span></button>
                            <button type="button" id="openDuplicateFlowModalBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0" style="${flowCnt > 0 ? '' : 'display:none;'}" title="Duplicate an existing Flow under a new name"><span class="p-button-icon p-button-icon-left fa-regular fa-copy"></span><span class="p-button-label">Duplicate...</span></button>
                        </div>
                    </div>
            </div>
        </details>

        ${renderImportRulesAccordionHtml()}

        <details id="mgmtAccordion" class="p-card p-component border-1 surface-border border-round-lg shadow-none mb-3 hubitat-accordion" data-pc-name="card" data-pc-section="root">
            <summary>
                <div class="hubitat-summary-left"><span>File Management</span></div>
                <span id="mgmtAccordionIcon" class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span>
            </summary>
            <div class="rc-accordion-body flex flex-column gap-3">
                <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3">
                    <div class="flex align-items-start gap-3 flex-1 min-w-0">
                        <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"><i class="fa-regular fa-download text-xl"></i></div>
                        <div class="flex-1 min-w-0">
                            <div class="font-semibold text-900 text-base">Export Flows</div>
                            <p class="text-sm text-600 m-0 mt-1 line-height-3">Download all configured Flows and graph definitions as a portable JSON bundle.</p>
                        </div>
                    </div>
                    <div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">
                        <a href="${apiExportUrl}" target="_blank" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0 no-underline"><span class="p-button-icon p-button-icon-left fa-regular fa-file-code"></span><span class="p-button-label">Export to JSON</span></a>
                    </div>
                </div>
                <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3">
                    <div class="flex align-items-start gap-3 flex-1 min-w-0">
                        <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"><i class="fa-regular fa-upload text-xl"></i></div>
                        <div class="flex-1 min-w-0">
                            <div class="font-semibold text-900 text-base">Import Flows</div>
                            <p class="text-sm text-600 m-0 mt-1 line-height-3">Upload an exported Flow JSON bundle or a Hubitat Export/Import/Clone <code>.json</code> rule file. Imported flows default to Paused unless specified otherwise.</p>
                        </div>
                    </div>
                    <div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">
                        <button id="importJsonBtn" type="button" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0"><span class="p-button-icon p-button-icon-left fa-regular fa-file-code"></span><span class="p-button-label">Import from JSON</span></button>
                        <input type="file" id="importJsonFileInput" accept=".json" style="display:none;">
                    </div>
                </div>
                <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3">
                    <div class="flex align-items-start gap-3 flex-1 min-w-0">
                        <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem reliability-healthy-icon"><i class="fa-regular fa-folder-tree text-xl"></i></div>
                        <div class="flex-1 min-w-0">
                            <div class="font-semibold text-900 text-base">Hubitat File Manager</div>
                            <p class="text-sm text-600 m-0 mt-1 line-height-3">Write an immediate GZIP snapshot or browse stored flow backup files on the hub.</p>
                        </div>
                    </div>
                    <div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">
                        <button id="writeBackupNowBtn" type="button" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0"><span class="p-button-icon p-button-icon-left fa-regular fa-floppy-disk"></span><span class="p-button-label">Backup Now</span></button>
                        <a href="/hub/fileManager" target="_blank" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0 no-underline"><span class="p-button-icon p-button-icon-left fa-regular fa-folder-tree"></span><span class="p-button-label">View File Manager</span></a>
                    </div>
                </div>
                <div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3">
                    <div class="flex align-items-start gap-3 flex-1 min-w-0">
                        <div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-danger"><i class="fa-regular fa-triangle-exclamation text-xl"></i></div>
                        <div class="flex-1 min-w-0">
                            <div class="font-semibold text-900 text-base">Reset Stored Backups</div>
                            <p class="text-sm text-600 m-0 mt-1 line-height-3">Delete stored backup archives in File Manager (does not delete installed Flows).</p>
                        </div>
                    </div>
                    <div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">
                        <button id="clearBackupsBtn" type="button" class="p-button p-component reliability-action-button p-button-rounded p-button-danger px-3 white-space-nowrap flex-shrink-0" style="${hasBackups ? '' : 'display:none;'}"><span class="p-button-icon p-button-icon-left fa-regular fa-trash-can"></span><span class="p-button-label">Clear Backup Files</span></button>
                    </div>
                </div>
            </div>
        </details>

        <div id="rcConfirmModal" class="p-dialog-mask p-component-overlay p-component-overlay-enter rc-modal-overlay" data-pc-section="mask" style="display:none;">
            <div class="p-dialog p-component p-confirm-dialog hubitat-confirm-dialog" role="alertdialog" aria-labelledby="rcConfirmModalTitleText" aria-modal="true" data-pc-name="dialog" data-pc-section="root" style="display:flex;flex-direction:column;pointer-events:auto;" data-pd-focustrap="true">
                <span class="p-hidden-accessible p-hidden-focusable" tabindex="0" role="presentation" aria-hidden="true" data-p-hidden-accessible="true" data-p-hidden-focusable="true" data-pc-section="firstfocusableelement"></span>
                <div class="p-dialog-header" data-pc-section="header"><span id="rcConfirmModalTitleText" class="p-dialog-title" data-pc-section="title">Confirmation</span><div class="p-dialog-header-icons" data-pc-section="icons"><button id="rcConfirmModalCloseBtn" class="p-dialog-header-icon p-dialog-header-close p-link" aria-label="Close" type="button" data-pc-section="closebutton" data-pc-group-section="headericon" data-pd-ripple="true"><i class="fa-regular fa-xmark" aria-hidden="true"></i><span role="presentation" aria-hidden="true" data-p-ink="true" data-p-ink-active="false" class="p-ink" data-pc-name="ripple" data-pc-section="root"></span></button></div></div>
                <div class="p-dialog-content" data-pc-section="content"><span id="rcConfirmModalIcon" class="fa-regular fa-triangle-exclamation p-confirm-dialog-icon"></span><span id="rcConfirmModalBody" class="p-confirm-dialog-message">Are you sure?</span></div>
                <div class="p-dialog-footer flex flex-wrap justify-content-end gap-2" data-pc-section="footer">
                    <button id="rcConfirmModalCancelBtn" class="p-button p-component p-confirm-dialog-reject p-button-primary white-space-nowrap flex-shrink-0" type="button" aria-label="No" autofocus="" data-pc-name="rejectbutton" data-pc-extend="button" data-pc-section="root" data-pd-ripple="true"><span class="p-button-label" data-pc-section="label">No</span><span role="presentation" aria-hidden="true" data-p-ink="true" data-p-ink-active="false" class="p-ink" data-pc-name="ripple" data-pc-section="root"></span></button>
                    <button id="rcConfirmModalConfirmBtn" class="p-button p-component p-confirm-dialog-accept p-button-text white-space-nowrap flex-shrink-0" type="button" aria-label="Yes" data-pc-name="acceptbutton" data-pc-extend="button" data-pc-section="root" data-pd-ripple="true"><span id="rcConfirmModalConfirmText" class="p-button-label" data-pc-section="label">Yes</span><span role="presentation" aria-hidden="true" data-p-ink="true" data-p-ink-active="false" class="p-ink" data-pc-name="ripple" data-pc-section="root"></span></button>
                </div>
                <span class="p-hidden-accessible p-hidden-focusable" tabindex="0" role="presentation" aria-hidden="true" data-p-hidden-accessible="true" data-p-hidden-focusable="true" data-pc-section="lastfocusableelement"></span>
            </div>
        </div>

        <div id="rcDuplicateFlowModal" class="p-dialog-mask p-component-overlay p-component-overlay-enter rc-modal-overlay" data-pc-section="mask" style="display:none;">
            <div class="p-dialog p-component p-confirm-dialog hubitat-confirm-dialog" role="dialog" aria-labelledby="rcDupModalTitleText" aria-modal="true" data-pc-name="dialog" data-pc-section="root" style="display:flex;flex-direction:column;pointer-events:auto;width:min(500px,92vw);max-width:500px;" data-pd-focustrap="true">
                <div class="p-dialog-header" data-pc-section="header">
                    <span id="rcDupModalTitleText" class="p-dialog-title" data-pc-section="title">Duplicate Flow</span>
                    <div class="p-dialog-header-icons" data-pc-section="icons">
                        <button id="rcDupModalCloseBtn" class="p-dialog-header-icon p-dialog-header-close p-link" aria-label="Close" type="button" data-pc-section="closebutton" data-pc-group-section="headericon"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button>
                    </div>
                </div>
                <div id="rcDupModalContent" class="p-dialog-content flex flex-column gap-3" data-pc-section="content" style="align-items:stretch;">
                    <div>
                        <label for="rcDupSourceSelect" class="font-bold pl-2 block mb-1 text-sm">Flow to Duplicate</label>
                        <select id="rcDupSourceSelect" class="w-full" aria-label="Flow to Duplicate"></select>
                    </div>
                    <div>
                        <label for="rcDupNewNameInput" class="font-bold pl-2 block mb-1 text-sm">New Flow Name</label>
                        <input type="text" id="rcDupNewNameInput" class="p-inputtext p-component w-full border-round-3xl" placeholder="Enter new Flow name..." aria-label="New Flow Name" data-pc-name="inputtext" data-pc-section="root">
                    </div>
                </div>
                <div class="p-dialog-footer flex flex-wrap justify-content-end gap-2" data-pc-section="footer">
                    <button id="rcDupModalCancelBtn" class="p-button p-component p-button-rounded p-button-text px-3 white-space-nowrap flex-shrink-0" type="button"><span class="p-button-label">Cancel</span></button>
                    <button id="rcDupModalSaveBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0" type="button"><span class="p-button-icon p-button-icon-left fa-regular fa-copy"></span><span class="p-button-label">Save</span></button>
                    <button id="rcDupModalSaveOpenBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0" type="button"><span class="p-button-icon p-button-icon-left fa-regular fa-arrow-up-right-from-square"></span><span class="p-button-label">Save and Open Flow</span></button>
                </div>
            </div>
        </div>

        ${scriptBlockHtml}
    """)
}

String getMainPageControllerJs() {
    return getCachedStaticString("mainPageControllerJs") {
        getMainPageCoreJs() + "\n" + getGuidedImportControllerJs()
    }
}

String getParentDashboardBundleJs() {
    return getCachedStaticString("parentDashboardBundleJs") {
        StringBuilder b = new StringBuilder(131072)
        b.append("(function(){\n")
        b.append(getSharedJsPrelude())
        b.append("\nwindow._rcMountFlowParentMain_${HFB_STATIC_VERSION}=function(boot){\n")
        b.append("var appId=String((boot&&boot.appId)||'');\n")
        b.append("var editorKey=String((boot&&boot.editorKey)||'');\n")
        b.append("var flowsData=[];\n")
        b.append("var flowsLoaded=false;\n")
        b.append("var initialFlowCnt=Number((boot&&boot.initialFlowCnt)||0);\n")
        b.append("var inlinePoolSync=Boolean(boot&&boot.inlinePoolSync);\n")
        b.append("var defaultAutoSelectPool=Boolean(boot&&boot.defaultAutoSelectPool);\n")
        b.append("var seedPoolCatalog=(boot&&Array.isArray(boot.seedPoolCatalog))?boot.seedPoolCatalog:[];\n")
        b.append("var urls=(boot&&boot.urls)||{};\n")
        b.append(getMainPageControllerJs())
        b.append("\n};\n})();")
        b.toString()
    }
}

String getMainPageCoreJs() {
    return '''
  function syncThemeAuto() {
      if (window.syncHubitatShellTheme) window.syncHubitatShellTheme();
  }
  if (window._rcMainPageSpaCleanup) window._rcMainPageSpaCleanup();
  if (window._rcChildFlowSpaCleanup) window._rcChildFlowSpaCleanup();
  if (window._rcConfigPageSpaCleanup) window._rcConfigPageSpaCleanup();
  if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);
  var staleBackWrap = document.getElementById('rcBackToParentWrap');
  if (staleBackWrap && staleBackWrap.parentNode) staleBackWrap.parentNode.removeChild(staleBackWrap);
  syncThemeAuto();
  function postMainApi(url, payload) {
      return window.hubitatPostJson(url, payload, editorKey);
  }

  var flowMgmtEl = document.getElementById('subAppMgmtAccordion');
  if (flowMgmtEl) flowMgmtEl.open = true;
  ['importAccordion', 'importNotInstalledSourcesAccordion', 'mgmtAccordion'].forEach(function(id) {
      var el = document.getElementById(id);
      if (!el) return;
      el.open = false;
  });

  // Hide native Hubitat href to configPage & wire Configure button + top gear icon + app enable toggle
  function findNativeConfigHref() {
      var all = document.querySelectorAll('a, button, input[type="submit"], input[type="button"]');
      for (var i = 0; i < all.length; i++) {
          var el = all[i];
          if (el.id === 'dataCollectionProxyCard' || el.closest('#dataCollectionProxyCard') || el.id === 'topGearConfigBtn' || el.id === 'openConfigPageBtn' || el.id === 'appEnableToggleBtn') continue;
          var txt = (el.innerText || el.textContent || el.value || '').trim();
          var href = el.getAttribute('href') || '';
          var nm = el.getAttribute('name') || '';
          if (txt === 'Flow Engine Configuration' || href.indexOf('configPage') !== -1 || nm.indexOf('configPage') !== -1 || nm === 'toConfigPage') return el;
      }
      return null;
  }
  function hideNativeHref() {
      var el = findNativeConfigHref();
      if (el) {
          var cell = el.closest('.mdl-cell') || el.closest('.form-group') || el.parentElement;
          if (cell && cell !== document.body && !cell.contains(document.getElementById('dataCollectionProxyCard'))) {
              cell.classList.add('native-config-hidden');
              cell.style.setProperty('display', 'none', 'important');
          } else {
              el.classList.add('native-config-hidden');
              el.style.setProperty('display', 'none', 'important');
          }
      }
  }
  hideNativeHref();
  setTimeout(hideNativeHref, 80);

  function openConfigPage(e) {
      if (e) { e.preventDefault(); e.stopPropagation(); }
      if (window.hideRcHelpPortal) window.hideRcHelpPortal();
      var t = findNativeConfigHref();
      if (t) {
          if (typeof t.click === 'function') t.click();
          else t.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window }));
          return;
      }
      var basePath = window.location.pathname.replace(/[/]+$/, '');
      window.location.href = (basePath.indexOf('/mainPage') !== -1 ? basePath : (basePath + '/mainPage')) + '/configPage';
  }
  var openCfgBtn = document.getElementById('openConfigPageBtn');
  if (openCfgBtn) openCfgBtn.addEventListener('click', openConfigPage);
  var gearBtn = document.getElementById('topGearConfigBtn');
  if (gearBtn) gearBtn.addEventListener('click', openConfigPage);
  if (window._rcMainCfgClickHandler) document.removeEventListener('click', window._rcMainCfgClickHandler, true);
  window._rcMainCfgClickHandler = function(ev) {
      var btn = ev && ev.target && ev.target.closest ? ev.target.closest('#topGearConfigBtn, #openConfigPageBtn') : null;
      if (btn) openConfigPage(ev);
  };
  document.addEventListener('click', window._rcMainCfgClickHandler, true);
  if (window._rcMainCfgKeyHandler) document.removeEventListener('keydown', window._rcMainCfgKeyHandler, true);
  window._rcMainCfgKeyHandler = function(ev) {
      if (!ev || ev.key !== 'Enter') return;
      var btn = ev.target && ev.target.closest ? ev.target.closest('#topGearConfigBtn, #openConfigPageBtn') : null;
      if (btn) openConfigPage(ev);
  };
  document.addEventListener('keydown', window._rcMainCfgKeyHandler, true);

  var appEnableBtn = document.getElementById('appEnableToggleBtn');
  if (appEnableBtn && urls.toggleEnabled) {
      appEnableBtn.addEventListener('click', function(e) {
          e.preventDefault();
          e.stopPropagation();
          var curEn = appEnableBtn.getAttribute('data-enabled') === 'true';
          var wantEn = !curEn;
          appEnableBtn.disabled = true;
          postMainApi(urls.toggleEnabled, { enabled: wantEn })
          .then(function(d) {
              if (d && d.success) {
                  var nowEn = (d.enabled === true);
                  var ttl = nowEn ? 'Automation Engine enabled - click to disable' : 'Automation Engine disabled - click to enable';
                  appEnableBtn.setAttribute('data-enabled', nowEn ? 'true' : 'false');
                  appEnableBtn.classList.toggle('is-enabled', nowEn);
                  appEnableBtn.classList.toggle('is-disabled', !nowEn);
                  appEnableBtn.setAttribute('title', ttl);
                  appEnableBtn.setAttribute('aria-label', ttl);
                  var stEl = document.getElementById('kpiEngineStatusTitle');
                  if (stEl) stEl.textContent = nowEn ? 'Devices available' : 'Engine paused';
                  var ban = document.getElementById('appPausedBanner');
                  if (ban) ban.style.display = nowEn ? 'none' : '';
                  if (d.summary && d.summary.flows) {
                      flowsData = d.summary.flows;
                      renderFlowsList();
                  }
                  if (d.hubDisabled && wantEn) {
                      showNoticeModal('App Disabled in Hubitat', 'This app is currently disabled in Hubitat Apps list. Uncheck Disable on the Hubitat Apps page to re-enable Flow execution.', false);
                  }
              } else {
                  showNoticeModal('Toggle Failed', escapeHtml((d && d.error) || 'Could not update engine status.'), true);
              }
          })
          .catch(function(err) {
              console.warn('[Hub Flow Builder] toggleEnabled failed:', err && err.message ? err.message : err);
              showNoticeModal('Toggle Failed', 'Network error while toggling Automation Engine.', true);
          })
          .finally(function() {
              appEnableBtn.disabled = false;
          });
      });
  }

  // Hide offscreen device-sync cells & automatically authorize all hub devices in the background
  var seedMarker = document.querySelector('.rc-seed-marker');
  if (seedMarker) {
      var seedCell = seedMarker.closest('.mdl-cell') || seedMarker.parentElement;
      if (seedCell && !seedCell.querySelector('#dataCollectionProxyCard')) {
          seedCell.classList.add('native-config-hidden');
          seedCell.style.setProperty('display', 'none', 'important');
      }
      var seedCard = seedMarker.closest('.mdl-card');
      if (seedCard && !seedCard.querySelector('#dataCollectionProxyCard')) {
          seedCard.classList.add('native-config-hidden');
          seedCard.style.setProperty('display', 'none', 'important');
      }
  }
  var mainFlagIn = document.querySelector('input[name="settings[devicePoolConfiguredFlag]"], input[id*="devicePoolConfiguredFlag"]');
  if (mainFlagIn) {
      var mainFlagCell = mainFlagIn.closest('.mdl-cell') || mainFlagIn.parentElement;
      if (mainFlagCell && !mainFlagCell.querySelector('#dataCollectionProxyCard')) {
          mainFlagCell.classList.add('native-config-hidden');
          mainFlagCell.style.setProperty('display', 'none', 'important');
      }
  }
''' + "\n" + '''
  var knownAuthorizedIds = {};
  var lastFlowsListRev = '';
  function updateDeviceCountUi(cnt) {
      if (cnt == null || isNaN(Number(cnt))) return;
      var n = Number(cnt);
      var kpiDev = document.getElementById('kpiAuthorizedDevCnt');
      var stDev = document.getElementById('statusAuthorizedDevTxt');
      if (kpiDev) kpiDev.textContent = String(n);
      if (stDev) stDev.textContent = n + ' hub device' + (n === 1 ? '' : 's') + ' available';
  }

  var mainSeenExecSeq = {};
  var mainSeenStatusSig = {};
  var mainExecFlashUntil = {};
  var mainStatusFlashUntil = {};
  var mainExecFlashTimer = null;
  var mainExecSeeded = false;

  function scheduleMainExecFlashClear() {
      if (mainExecFlashTimer) clearTimeout(mainExecFlashTimer);
      var nowMs = Date.now();
      var earliest = null;
      Object.keys(mainExecFlashUntil).forEach(function(fid) {
          var until = Number(mainExecFlashUntil[fid] || 0);
          if (until <= nowMs) {
              delete mainExecFlashUntil[fid];
          } else if (earliest === null || until < earliest) {
              earliest = until;
          }
      });
      Object.keys(mainStatusFlashUntil).forEach(function(fid) {
          var u2 = Number(mainStatusFlashUntil[fid] || 0);
          if (u2 <= nowMs) {
              delete mainStatusFlashUntil[fid];
          } else if (earliest === null || u2 < earliest) {
              earliest = u2;
          }
      });
      if (earliest !== null) {
          mainExecFlashTimer = setTimeout(function() {
              mainExecFlashTimer = null;
              lastRenderedFlowsSig = null;
              renderFlowsList();
              scheduleMainExecFlashClear();
          }, Math.max(earliest - nowMs + 30, 80));
      }
  }

  function applySummaryPayload(summary) {
      if (!summary || typeof summary !== 'object') return;
      if (summary.rev !== undefined && summary.rev !== null) lastFlowsListRev = String(summary.rev);
      if (summary.unchanged === true && flowsLoaded) return;
      if (Array.isArray(summary.flows)) {
          var nowMs = Date.now();
          var hadExecFlash = false;
          summary.flows.forEach(function(f) {
              if (!f || f.id == null) return;
              var fid = String(f.id);
              var seq = Number(f.lastExecSeq || 0);
              var stObj = f.executionState || {};
              var curStSig = String(Boolean(f.paused)) + '|' + String(stObj.code || '') + '|' + String(stObj.label || '') + '|' + String(stObj.detail || '');
              var prev = mainSeenExecSeq[fid];
              var prevStSig = mainSeenStatusSig[fid];
              if (!mainExecSeeded || prev === undefined) {
                  mainSeenExecSeq[fid] = seq;
                  mainSeenStatusSig[fid] = curStSig;
              } else {
                  if (seq > prev) {
                      var deltaSteps = Math.min(Math.max(seq - prev, 1), 8);
                      mainSeenExecSeq[fid] = seq;
                      if (!f.paused && stObj.code !== 'enginePaused') {
                          mainExecFlashUntil[fid] = nowMs + Math.max(deltaSteps * 650, 950);
                          mainStatusFlashUntil[fid] = nowMs + 1150;
                          hadExecFlash = true;
                      }
                  }
                  if (prevStSig !== undefined && prevStSig !== curStSig) {
                      mainSeenStatusSig[fid] = curStSig;
                      mainStatusFlashUntil[fid] = nowMs + 1150;
                      hadExecFlash = true;
                  } else {
                      mainSeenStatusSig[fid] = curStSig;
                  }
              }
          });
          mainExecSeeded = true;
          flowsData = summary.flows;
          if (hadExecFlash) {
              lastRenderedFlowsSig = null;
              scheduleMainExecFlashClear();
          }
      }
      flowsLoaded = true;
      if (summary.authorizedDeviceCnt != null) updateDeviceCountUi(summary.authorizedDeviceCnt);
      if (Array.isArray(summary.authorizedDeviceIds)) {
          knownAuthorizedIds = {};
          summary.authorizedDeviceIds.forEach(function(id) { knownAuthorizedIds[String(id)] = true; });
      }
      renderFlowsList();
  }

  var mainTabId = 'main_' + Math.random().toString(36).substring(2, 10);
  var mainSyncKey = 'rc_hfb_live_sync_' + String(appId || 'default');
  if (window._rcMainFlowsSyncChannel) {
      try { window._rcMainFlowsSyncChannel.close(); } catch (eCloseMc) {}
      window._rcMainFlowsSyncChannel = null;
  }
  var mainSyncChannel = (typeof BroadcastChannel !== 'undefined') ? new BroadcastChannel(mainSyncKey) : null;
  window._rcMainFlowsSyncChannel = mainSyncChannel;

  function broadcastMainFlowPauseSync(payload) {
      var msg = Object.assign({ ts: Date.now(), src: mainTabId, type: 'flowPauseChanged' }, payload || {});
      try { if (mainSyncChannel) mainSyncChannel.postMessage(msg); } catch (eBc) {}
      try { localStorage.setItem(mainSyncKey, JSON.stringify(msg)); } catch (eLs) {}
  }

  function handleMainIncomingPauseSync(msg) {
      if (!msg || msg.src === mainTabId || msg.type !== 'flowPauseChanged') return;
      var updated = false;
      if (msg.allPaused !== undefined && msg.allPaused !== null) {
          var pAll = Boolean(msg.allPaused);
          (flowsData || []).forEach(function(r) {
              if (Boolean(r.paused) !== pAll) { r.paused = pAll; updated = true; }
          });
      } else if (msg.flowId !== undefined && msg.flowId !== null) {
          var pSingle = Boolean(msg.paused);
          (flowsData || []).forEach(function(r) {
              if (Number(r.id) === Number(msg.flowId) && Boolean(r.paused) !== pSingle) {
                  r.paused = pSingle;
                  updated = true;
              }
          });
      }
      if (updated) renderFlowsList();
      refreshFlowsListFromServer();
  }

  if (mainSyncChannel) {
      mainSyncChannel.onmessage = function(ev) { if (ev && ev.data) handleMainIncomingPauseSync(ev.data); };
  }
  if (window._rcMainFlowsStorageHandler) window.removeEventListener('storage', window._rcMainFlowsStorageHandler);
  window._rcMainFlowsStorageHandler = function(ev) {
      if (ev && ev.key === mainSyncKey && ev.newValue) {
          try { handleMainIncomingPauseSync(JSON.parse(ev.newValue)); } catch (eP) {}
      }
  };
  window.addEventListener('storage', window._rcMainFlowsStorageHandler);
  var flowsPollInFlight = false;
  var lastMainUserActiveMs = Date.now();
  var lastMainFlowsPollMs = 0;
  if (window._rcMainActivityCleanup) window._rcMainActivityCleanup();
  var onMainAct = function() {
      var nowA = Date.now();
      var wasIdle = (nowA - lastMainUserActiveMs) >= 120000;
      lastMainUserActiveMs = nowA;
      if (wasIdle && !document.hidden && !flowsPollInFlight && document.getElementById('subAppListContainer')) {
          lastMainFlowsPollMs = nowA;
          refreshFlowsListFromServer();
      }
  };
  window.addEventListener('pointerdown', onMainAct, { passive: true });
  window.addEventListener('keydown', onMainAct, { passive: true });
  window._rcMainActivityCleanup = function() {
      window.removeEventListener('pointerdown', onMainAct);
      window.removeEventListener('keydown', onMainAct);
  };
  if (window._rcFlowsFocusHandler) window.removeEventListener('focus', window._rcFlowsFocusHandler);
  window._rcFlowsFocusHandler = function() {
      lastMainUserActiveMs = Date.now();
      if (document.getElementById('subAppListContainer')) {
          lastMainFlowsPollMs = Date.now();
          refreshFlowsListFromServer();
      }
  };
  window.addEventListener('focus', window._rcFlowsFocusHandler);
  if (window._rcFlowsVisHandler) document.removeEventListener('visibilitychange', window._rcFlowsVisHandler);
  window._rcFlowsVisHandler = function() {
      if (!document.hidden && document.getElementById('subAppListContainer')) {
          lastMainUserActiveMs = Date.now();
          lastMainFlowsPollMs = Date.now();
          refreshFlowsListFromServer();
      }
  };
  document.addEventListener('visibilitychange', window._rcFlowsVisHandler);
  window._rcMainPageSpaCleanup = function() {
      if (window._rcFlowsPollTimer) { clearInterval(window._rcFlowsPollTimer); window._rcFlowsPollTimer = null; }
      if (window._rcMainCountdownTimer) { clearInterval(window._rcMainCountdownTimer); window._rcMainCountdownTimer = null; }
      if (mainExecFlashTimer) { clearTimeout(mainExecFlashTimer); mainExecFlashTimer = null; }
      if (window._rcMainActivityCleanup) { window._rcMainActivityCleanup(); window._rcMainActivityCleanup = null; }
      if (window._rcFlowsFocusHandler) { window.removeEventListener('focus', window._rcFlowsFocusHandler); window._rcFlowsFocusHandler = null; }
      if (window._rcFlowsVisHandler) { document.removeEventListener('visibilitychange', window._rcFlowsVisHandler); window._rcFlowsVisHandler = null; }
      if (window._rcMainFlowsStorageHandler) { window.removeEventListener('storage', window._rcMainFlowsStorageHandler); window._rcMainFlowsStorageHandler = null; }
      if (window._rcMainFlowsSyncChannel) { try { window._rcMainFlowsSyncChannel.close(); } catch (eC) {} window._rcMainFlowsSyncChannel = null; }
      if (window._rcMainCfgClickHandler) { document.removeEventListener('click', window._rcMainCfgClickHandler, true); window._rcMainCfgClickHandler = null; }
      if (window._rcMainCfgKeyHandler) { document.removeEventListener('keydown', window._rcMainCfgKeyHandler, true); window._rcMainCfgKeyHandler = null; }
      if (window._rcImportResizeHandler) { window.removeEventListener('resize', window._rcImportResizeHandler); window._rcImportResizeHandler = null; }
      if (window.hideRcHelpPortal) window.hideRcHelpPortal();
      if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);
  };
  if (window._rcFlowsPollTimer) clearInterval(window._rcFlowsPollTimer);
  window._rcFlowsPollTimer = setInterval(function() {
      if (!document.getElementById('subAppListContainer')) {
          if (window._rcMainPageSpaCleanup) window._rcMainPageSpaCleanup();
          return;
      }
      if (document.hidden || flowsPollInFlight) return;
      var nowP = Date.now();
      var idleP = nowP - lastMainUserActiveMs;
      var hasFocusP = (typeof document.hasFocus === 'function') ? document.hasFocus() : true;
      var minIntMs = (!hasFocusP || idleP >= 900000) ? 15000 : (idleP >= 120000 ? 5000 : 1500);
      if ((nowP - lastMainFlowsPollMs) >= minIntMs) {
          lastMainFlowsPollMs = nowP;
          refreshFlowsListFromServer();
      }
  }, 1000);''' + "\n" + '''

  function refreshFlowsListFromServer() {
      if (!document.getElementById('subAppListContainer')) return Promise.resolve(null);
      if (!urls.list || urls.list.indexOf('access_token=&') !== -1 || /[?]access_token=$/.test(urls.list)) {
          flowsLoaded = true;
          renderFlowsList();
          return Promise.resolve(null);
      }
      flowsPollInFlight = true;
      var listUrl = urls.list + (flowsLoaded && lastFlowsListRev ? ((urls.list.indexOf('?') !== -1 ? '&' : '?') + 'rev=' + encodeURIComponent(lastFlowsListRev)) : '');
      return window.hubitatFetchJson(listUrl)
          .then(function(d) {
              flowsPollInFlight = false;
              if (d && d.success) {
                  applySummaryPayload(d);
              } else {
                  flowsLoaded = true;
                  renderFlowsList();
              }
              return d;
          })
          .catch(function(err) {
              console.warn('[Hub Flow Builder] refreshFlowsListFromServer note:', err && err.message ? err.message : err);
              flowsPollInFlight = false;
              renderFlowsList();
              return null;
          });
  }

  var initialFlowsFetchPromise = (function() {
      if (!urls.list || urls.list.indexOf('access_token=&') !== -1 || /[?]access_token=$/.test(urls.list)) {
          flowsLoaded = true;
          return Promise.resolve(null);
      }
      return window.hubitatFetchJson(urls.list)
          .then(function(d) {
              if (d && d.success) {
                  applySummaryPayload(d);
              } else {
                  flowsLoaded = true;
                  renderFlowsList();
              }
              return d;
          })
          .catch(function(err) {
              console.warn('[Hub Flow Builder] initialFlowsFetch failed:', err && err.message ? err.message : err);
              flowsLoaded = true;
              var box = document.getElementById('subAppListContainer');
              if (box && initialFlowCnt > 0) {
                  box.innerHTML = '<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm">Could not load Flows list. <button type="button" id="retryLoadFlowsBtn" class="p-button p-component p-button-text p-button-sm ml-2">Retry</button></div>';
                  var rBtn = document.getElementById('retryLoadFlowsBtn');
                  if (rBtn) rBtn.onclick = function() { window.location.reload(); };
              }
              return null;
          });
  })();

  function syncBackgroundDevicePoolViaHiddenPage() {
      if (!appId) return Promise.resolve(false);
      var syncUrl = window.location.pathname + (window.location.pathname.indexOf('/mainPage') !== -1 ? '' : '/mainPage') + '?syncDevices=1';
      return fetch(syncUrl, { cache: 'no-store', credentials: 'same-origin' })
          .then(function(r) {
              if (!r || !r.ok || (r.redirected && r.url && r.url.indexOf('/login') !== -1)) return '';
              return r.text();
          })
          .then(function(html) {
              if (!html) return false;
              var doc = new DOMParser().parseFromString(html, 'text/html');
              var form = doc.querySelector('form[action*="/installedapp/"]') || doc.getElementById('formApp') || doc.querySelector('form');
              if (!form) return false;
              var bodyParams = new URLSearchParams();
              var fd = new FormData(form);
              fd.forEach(function(val, key) { if (typeof val === 'string') bodyParams.append(key, val); });
              return Promise.all(seedPoolCatalog.map(function(cat) {
                  return window.hubitatFetchDeviceList(cat.cap).then(function(rows) {
                      var ids = [];
                      rows.forEach(function(r) {
                          var id = Array.isArray(r) ? String(r[0] || '').trim() : String((r && r.id) || '').trim();
                          if (!id) return;
                          ids.push(id);
                          knownAuthorizedIds[id] = true;
                      });
                      ids.sort();
                      bodyParams.delete('settings[' + cat.input + ']');
                      ids.forEach(function(id) { bodyParams.append('settings[' + cat.input + ']', id); });
                      return ids;
                  });
              })).then(function() {
                  bodyParams.set('id', String(appId));
                  bodyParams.set('formAction', 'update');
                  if (!bodyParams.get('_action_update')) bodyParams.set('_action_update', 'Done');
                  return fetch('/installedapp/update/json', {
                      method: 'POST',
                      credentials: 'same-origin',
                      headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8', 'X-Requested-With': 'XMLHttpRequest' },
                      body: bodyParams.toString()
                  }).then(function(resp) {
                      if (resp && resp.ok && !(resp.redirected && resp.url && resp.url.indexOf('/login') !== -1)) {
                          updateDeviceCountUi(Object.keys(knownAuthorizedIds).length);
                          try { sessionStorage.setItem('rc_hfb_pool_chk_' + appId, String(Date.now())); } catch (eS) {}
                          return true;
                      }
                      return false;
                  });
              });
          })
          .catch(function(err) {
              console.warn('[Hub Flow Builder] syncBackgroundDevicePool note:', err && err.message ? err.message : err);
              return false;
          });
  }

  window._rcDevicePoolSyncPromise = (function() {
      if (!Array.isArray(seedPoolCatalog)) {
          return Promise.resolve(false);
      }
      if (!inlinePoolSync) {
          return initialFlowsFetchPromise.then(function() {
              try {
                  var lastChk = Number(sessionStorage.getItem('rc_hfb_pool_chk_' + appId) || 0);
                  if (lastChk > 0 && (Date.now() - lastChk) < 120000) return false;
              } catch (eChk) {}
              return new Promise(function(resolveIdle) {
                  setTimeout(function() {
                      Promise.all([
                          window.hubitatFetchDeviceList('capability.actuator'),
                          window.hubitatFetchDeviceList('capability.sensor')
                      ]).then(function(lists) {
                          var missingNew = false;
                          lists.forEach(function(rows) {
                              if (!Array.isArray(rows)) return;
                              rows.forEach(function(r) {
                                  var id = Array.isArray(r) ? String(r[0] || '').trim() : String((r && r.id) || '').trim();
                                  if (!id) return;
                                  if (!knownAuthorizedIds[id]) missingNew = true;
                              });
                          });
                          if (!missingNew) {
                              try { sessionStorage.setItem('rc_hfb_pool_chk_' + appId, String(Date.now())); } catch (eS2) {}
                              resolveIdle(false);
                          } else {
                              syncBackgroundDevicePoolViaHiddenPage().then(resolveIdle);
                          }
                      });
                  }, 450);
              });
          });
      }
      return new Promise(function(resolveSync) {
          var seedUniq = {};
          var sIdx = 0;
          function seedNextCat() {
              if (sIdx >= seedPoolCatalog.length) {
                  updateDeviceCountUi(Object.keys(seedUniq).length);
                  try { sessionStorage.setItem('rc_hfb_pool_chk_' + appId, String(Date.now())); } catch (eS3) {}
                  if (window.autoCommitHubitatAppInstall && typeof appId !== 'undefined' && appId) {
                      window.autoCommitHubitatAppInstall(appId, true).then(function() { resolveSync(true); });
                  } else {
                      resolveSync(false);
                  }
                  return;
              }
              var cat = seedPoolCatalog[sIdx++];
              window.hubitatFetchDeviceList(cat.cap).then(function(rows) {
                  var ids = [];
                  rows.forEach(function(r) {
                      var id = Array.isArray(r) ? String(r[0] || '').trim() : String((r && r.id) || '').trim();
                      if (!id) return;
                      ids.push(id);
                      seedUniq[id] = true;
                  });
                  ids.sort();
                  var csv = ids.join(',');
                  document.querySelectorAll('input[name="settings[' + cat.input + ']"]').forEach(function(h) {
                      h.disabled = false;
                      h.removeAttribute('disabled');
                      h.value = csv;
                      h.setAttribute('value', csv);
                      try { h.dispatchEvent(new Event('input', { bubbles: true })); } catch (e0) {}
                      try { h.dispatchEvent(new Event('change', { bubbles: true })); } catch (e) {}
                  });
                  var sel = document.querySelector('select[name="settings[' + cat.input + ']"], select[name="' + cat.input + '"]');
                  if (sel && sel.options) {
                      var want = {};
                      ids.forEach(function(id) { want[id] = true; });
                      for (var i = 0; i < sel.options.length; i++) {
                          sel.options[i].selected = Boolean(want[String(sel.options[i].value || '').trim()]);
                      }
                  }
                  seedNextCat();
              });
          }
          seedNextCat();
      });
  })();
''' + "\n" + '''
  function openPrimeConfirmModal(opts) {
      var modal = document.getElementById('rcConfirmModal');
      var titleEl = document.getElementById('rcConfirmModalTitleText');
      var bodyEl = document.getElementById('rcConfirmModalBody');
      var iconEl = document.getElementById('rcConfirmModalIcon');
      var closeBtn = document.getElementById('rcConfirmModalCloseBtn');
      var cancelBtn = document.getElementById('rcConfirmModalCancelBtn');
      var confirmBtn = document.getElementById('rcConfirmModalConfirmBtn');
      var confirmTxt = document.getElementById('rcConfirmModalConfirmText');
      if (!modal || !confirmBtn || !cancelBtn) return;
      var isNotice = Boolean(opts && opts.noticeOnly);
      if (titleEl) titleEl.textContent = (opts && opts.title) || (isNotice ? 'Notice' : 'Confirmation');
      if (bodyEl) {
          bodyEl.innerHTML = (opts && opts.htmlMessage) || 'Are you sure?';
          if (window.initHubitatPrimeSwitches) window.initHubitatPrimeSwitches(bodyEl);
      }
      if (iconEl) iconEl.className = 'fa-regular ' + ((opts && opts.iconClass) || (isNotice ? 'fa-circle-info' : 'fa-triangle-exclamation')) + ' p-confirm-dialog-icon';
      var cText = (opts && opts.confirmText) || (isNotice ? 'OK' : 'Yes');
      if (confirmTxt) confirmTxt.textContent = cText;
      confirmBtn.setAttribute('aria-label', cText);
      confirmBtn.className = isNotice ? 'p-button p-component p-confirm-dialog-accept p-button-primary white-space-nowrap flex-shrink-0' : 'p-button p-component p-confirm-dialog-accept p-button-text white-space-nowrap flex-shrink-0';
      cancelBtn.style.display = isNotice ? 'none' : '';
      if (modal._rcKeyHandler) {
          document.removeEventListener('keydown', modal._rcKeyHandler);
          modal._rcKeyHandler = null;
      }
      function closeModal() {
          modal.classList.remove('rc-modal-open');
          if (modal._rcKeyHandler) {
              document.removeEventListener('keydown', modal._rcKeyHandler);
              modal._rcKeyHandler = null;
          }
      }
      modal._rcKeyHandler = function(evt) { if (evt.key === 'Escape') closeModal(); };
      if (closeBtn) closeBtn.onclick = function(e) { if (e) { e.preventDefault(); e.stopPropagation(); } closeModal(); };
      cancelBtn.onclick = function(e) { if (e) { e.preventDefault(); e.stopPropagation(); } closeModal(); };
      modal.onclick = function(e) { if (e && e.target === modal) closeModal(); };
      confirmBtn.onclick = function(e) {
          if (e) { e.preventDefault(); e.stopPropagation(); }
          closeModal();
          if (opts && typeof opts.onConfirm === 'function') opts.onConfirm();
      };
      document.addEventListener('keydown', modal._rcKeyHandler);
      modal.classList.add('rc-modal-open');
      try { (isNotice ? confirmBtn : cancelBtn).focus(); } catch (err) {}
  }

  function showConfirm(title, htmlMsg, onYes, confirmLabel) {
      openPrimeConfirmModal({
          title: title || 'Confirmation',
          htmlMessage: htmlMsg,
          confirmText: confirmLabel || 'Yes',
          noticeOnly: false,
          iconClass: 'fa-triangle-exclamation',
          onConfirm: onYes
      });
  }

  function showNoticeModal(title, htmlMsg, isError) {
      openPrimeConfirmModal({
          title: title || (isError ? 'Error' : 'Notice'),
          htmlMessage: htmlMsg,
          confirmText: 'OK',
          noticeOnly: true,
          iconClass: isError ? 'fa-circle-exclamation' : 'fa-circle-info'
      });
  }

''' + "\n" + '''
  var lastRenderedFlowsSig = null;

  function renderFlowsList() {
      var box = document.getElementById('subAppListContainer');
      var kpiCnt = document.getElementById('kpiSubAppCount');
      var kpiBrk = document.getElementById('kpiSubAppBreakdown');
      var totCnt = document.getElementById('subAppTotalCount');
      var bulkGrp = document.getElementById('bulkFlowToggleGroup');
      var filterBar = document.getElementById('mainFlowFilterBar');
      var allOnBtn = document.getElementById('allFlowsOnBtn');
      var allOffBtn = document.getElementById('allFlowsOffBtn');

      var rawList = Array.isArray(flowsData) ? flowsData : [];
      var list = rawList.slice().sort(function(a, b) {
          return String(a && a.name || '').localeCompare(String(b && b.name || ''), 'da', { numeric: true, sensitivity: 'base' }) || ((Number(a && a.id) || 0) - (Number(b && b.id) || 0));
      });
      var activeCnt = list.filter(function(r) { return !r.paused; }).length;
      var nowFlashCheck = Date.now();
      var isRowInFlight = function(r) {
          var es = r.executionState || {};
          var flashOn = Boolean(mainExecFlashUntil[String(r.id)] && mainExecFlashUntil[String(r.id)] > nowFlashCheck);
          return !r.paused && (flashOn || (r.pendingWaitCount || 0) > 0 || (r.activeRepeatCount || 0) > 0 || (r.triggerStaysCount || 0) > 0 || es.hasInFlightState);
      };
      var runningCnt = list.filter(isRowInFlight).length;
      var pausedCnt = list.length - activeCnt;

      if (filterBar) {
          if (flowsLoaded || initialFlowCnt > 0) {
              filterBar.style.display = list.length > 0 ? 'flex' : 'none';
          }
          if (!filterBar._rcFilterBound) {
              filterBar._rcFilterBound = true;
              if (window.initHubitatPrimeDropdowns) window.initHubitatPrimeDropdowns(filterBar);
              var srchIn = document.getElementById('mainFlowSearchInput');
              var stSel = document.getElementById('mainFlowStatusFilter');
              if (srchIn) {
                  srchIn.addEventListener('input', function() {
                      lastRenderedFlowsSig = '';
                      renderFlowsList();
                  });
              }
              if (stSel) {
                  stSel.addEventListener('change', function() {
                      lastRenderedFlowsSig = '';
                      renderFlowsList();
                  });
              }
          }
      }

      var searchInEl = document.getElementById('mainFlowSearchInput');
      var statusSelEl = document.getElementById('mainFlowStatusFilter');
      var qStr = String((searchInEl && searchInEl.value) || '').trim().toLowerCase();
      var stFilter = String((statusSelEl && statusSelEl.value) || 'all').trim().toLowerCase();

      var filtered = list.filter(function(r) {
          if (stFilter === 'active' && r.paused) return false;
          if (stFilter === 'paused' && !r.paused) return false;
          if (stFilter === 'inflight' && !isRowInFlight(r)) return false;
          if (qStr) {
              var es = r.executionState || {};
              var hay = [
                  String(r.name || ''),
                  Array.isArray(r.referencedDeviceNames) ? r.referencedDeviceNames.join(' ') : '',
                  String(r.origin || ''),
                  String(es.label || r.statusBadge || (r.paused ? 'Paused' : 'Ready')),
                  String(es.detail || ''),
                  String(r.id || ''),
                  '#' + String(r.id || '')
              ].join(' ').toLowerCase();
              if (hay.indexOf(qStr) === -1) return false;
          }
          return true;
      });

      if (kpiCnt) kpiCnt.textContent = String(list.length);
      if (kpiBrk) kpiBrk.textContent = activeCnt + ' active · ' + runningCnt + ' in-flight · ' + pausedCnt + ' paused';
      if (totCnt) {
          totCnt.textContent = (!flowsLoaded && initialFlowCnt > 0)
              ? (initialFlowCnt + ' total')
              : (filtered.length === list.length ? (list.length + ' total') : ('Showing ' + filtered.length + ' of ' + list.length));
      }
      var actFlowsCntEl = document.getElementById('kpiEngineActiveFlowsCnt');
      var actFlowsPlEl = document.getElementById('kpiEngineActiveFlowsPlural');
      if (actFlowsCntEl) actFlowsCntEl.textContent = String(activeCnt);
      if (actFlowsPlEl) actFlowsPlEl.textContent = (activeCnt === 1 ? '' : 's');

      if (!flowsLoaded && initialFlowCnt > 0) {
          return;
      }
      if (bulkGrp) bulkGrp.style.display = list.length > 0 ? 'flex' : 'none';
      if (filterBar) filterBar.style.display = list.length > 0 ? 'flex' : 'none';
      var openDupTopBtn = document.getElementById('openDuplicateFlowModalBtn');
      if (openDupTopBtn) openDupTopBtn.style.display = list.length > 0 ? '' : 'none';
      if (allOnBtn) {
          var disOn = (pausedCnt === 0);
          var tipOn = pausedCnt > 0 ? ('Enable all ' + pausedCnt + ' paused Flow' + (pausedCnt === 1 ? '' : 's')) : 'All Flows are already active';
          if (window.syncRcDisabledTipBtn) window.syncRcDisabledTipBtn(allOnBtn, disOn, tipOn);
          else { allOnBtn.disabled = disOn; allOnBtn.classList.toggle('p-disabled', disOn); allOnBtn.title = tipOn; }
      }
      if (allOffBtn) {
          var disOff = (activeCnt === 0);
          var tipOff = activeCnt > 0 ? ('Pause all ' + activeCnt + ' active Flow' + (activeCnt === 1 ? '' : 's')) : 'All Flows are already paused';
          if (window.syncRcDisabledTipBtn) window.syncRcDisabledTipBtn(allOffBtn, disOff, tipOff);
          else { allOffBtn.disabled = disOff; allOffBtn.classList.toggle('p-disabled', disOff); allOffBtn.title = tipOff; }
      }
      var resetAllBtn = document.getElementById('resetAllFlowsBtn');
      if (resetAllBtn) {
          var disRst = (list.length === 0);
          resetAllBtn.disabled = disRst;
          resetAllBtn.classList.toggle('p-disabled', disRst);
      }
      if (!box) return;
      var nextListSig = JSON.stringify({ l: list, f: mainExecFlashUntil, sf: mainStatusFlashUntil, q: qStr, st: stFilter });
      if (flowsLoaded && nextListSig === lastRenderedFlowsSig && !box.querySelector('.fa-spinner')) {
          return;
      }
      lastRenderedFlowsSig = nextListSig;
      if (list.length === 0) {
          box.innerHTML = '<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm">No Flows created yet. Enter a name below and click Save to create one.</div>';
          return;
      }
      if (filtered.length === 0) {
          box.innerHTML = '<div class="surface-ground border-1 surface-border border-round-lg p-3 text-center text-600 text-sm">No Flows match the current search or status filter.</div>';
          return;
      }

      box.innerHTML = filtered.map(function(r) {
          var sortedDevNames = Array.isArray(r.referencedDeviceNames)
              ? r.referencedDeviceNames.slice().sort(function(a, b) { return String(a || '').localeCompare(String(b || ''), 'da', { numeric: true, sensitivity: 'base' }); })
              : [];
          var devNames = sortedDevNames.length > 0 ? sortedDevNames.join(', ') : 'None';
          var origTxt = String(r.origin || '').trim();
          var origHtml = origTxt ? ' <span class="text-500">&middot; <strong class="text-700 font-semibold">Origin:</strong> ' + escapeHtml(origTxt) + '</span>' : '';
          var cUrl = r.canvasUrl || (urls.canvasBase + '&flowId=' + r.id);
          var subUrl = '/installedapp/configure/' + encodeURIComponent(r.id);
          var isPaused = Boolean(r.paused);
          var pIcon = isPaused ? 'fa-pause' : 'fa-play';
          var pTitle = isPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
          var es = r.executionState || {};
          var isVerboseRow = Boolean(es.verbose);
          var isEngineOff = (es.code === 'enginePaused');
          var nowRowMs = Date.now();
          var isExecFlashing = Boolean(!isPaused && !isEngineOff && mainExecFlashUntil[String(r.id)] && mainExecFlashUntil[String(r.id)] > nowRowMs);
          var isChangedFlash = Boolean(mainStatusFlashUntil[String(r.id)] && mainStatusFlashUntil[String(r.id)] > nowRowMs);
          var stLabel = isExecFlashing ? 'Executing' : (es.label || r.statusBadge || (isPaused ? 'Paused' : 'Ready'));
          var stTone = isExecFlashing ? 'info' : (es.tone || (isPaused ? 'muted' : 'ok'));
          var tagCls = stTone === 'ok' ? 'p-tag p-tag-success' : (stTone === 'info' ? 'p-tag p-tag-info' : (stTone === 'warn' ? 'p-tag p-tag-warning' : 'p-tag surface-200 text-700'));
          var hasInFlight = Boolean(es.hasInFlightState || (r.pendingWaitCount || 0) > 0 || (r.activeRepeatCount || 0) > 0 || (r.triggerStaysCount || 0) > 0);
          var pillGlowCls = isChangedFlash ? ' rc-state-pill-flash-once' : '';
          var rowGlowCls = '';
          var stDetailBase = isExecFlashing ? 'Executing steps' : (es.detail ? String(es.detail) : '');
          var stDetail = stDetailBase;
          var dueAttr = '';
          var pillTextDisp = stLabel;
          var pillDueAttr = '';
          if (!isExecFlashing && es.nextDueEpoch) {
              var remS = Math.max(Math.ceil((Number(es.nextDueEpoch) - Date.now()) / 1000), 0);
              if (isVerboseRow) {
                  pillTextDisp = stLabel + ' \u00b7 ' + remS + 's left';
                  pillDueAttr = ' data-rc-due="' + Number(es.nextDueEpoch) + '" data-rc-prefix="' + escapeHtml(stLabel) + '"';
              } else {
                  stDetail = (stDetailBase ? (stDetailBase + ' \u00b7 ') : '') + remS + 's left';
                  dueAttr = ' data-rc-due="' + Number(es.nextDueEpoch) + '" data-rc-prefix="' + escapeHtml(stDetailBase) + '"';
              }
          }
          var resetRowBtnHtml = hasInFlight
              ? '<button type="button" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0 btn-reset-flow" data-id="' + r.id + '" data-name="' + escapeHtml(r.name) + '" title="Clear in-flight waits/repeats on this Flow"><span class="p-button-icon p-button-icon-left fa-regular fa-rotate-left"></span><span class="p-button-label">Reset</span></button>'
              : '';
          var pillClsFinal = tagCls + pillGlowCls + ' rc-flow-status-pill' + (isVerboseRow ? ' is-verbose text-sm font-semibold' : ' text-sm font-semibold');
          var pillHtmlFinal = '<span class="' + pillClsFinal + '" title="' + escapeHtml(stDetailBase ? (stLabel + ' \u00b7 ' + stDetailBase) : stLabel) + '"' + pillDueAttr + '>' + escapeHtml(pillTextDisp) + '</span>';

          return '<div class="surface-card border-1 surface-border border-round-lg p-3 flex flex-column lg:flex-row align-items-stretch lg:align-items-center justify-content-between gap-3 cursor-pointer subapp-card-row' + rowGlowCls + '" data-href="' + subUrl + '">' +
              '<div class="flex align-items-center gap-3 flex-1 min-w-0">' +
                  '<div class="flex align-items-center justify-content-center border-circle flex-shrink-0 w-3rem h-3rem p-tag p-tag-info"><i class="fa-regular fa-diagram-project text-xl"></i></div>' +
                  '<div class="flex-1 min-w-0">' +
                      '<div class="flex flex-wrap align-items-center gap-2 min-w-0">' +
                          '<button type="button" class="rc-flow-status-btn ' + (isPaused ? 'is-paused' : 'is-active') + ' btn-pause-flow" data-id="' + r.id + '" data-paused="' + isPaused + '" title="' + pTitle + '" aria-label="' + pTitle + '"><i class="fa-regular ' + pIcon + '"></i></button>' +
                          '<a href="' + subUrl + '" class="font-semibold text-900 text-base no-underline hover:underline">' + escapeHtml(r.name) + '</a>' +
                          (!isVerboseRow ? pillHtmlFinal : '') +
                          (!isVerboseRow && stDetail && (isExecFlashing || hasInFlight || isEngineOff) ? '<span class="text-xs text-600"' + dueAttr + '>' + escapeHtml(stDetail) + '</span>' : '') +
                      '</div>' +
                      (isVerboseRow ? pillHtmlFinal : '') +
                      '<div class="text-sm text-600 line-height-3 mt-1"><strong class="text-900 font-semibold">Referenced Devices:</strong> ' + escapeHtml(devNames) + origHtml + '</div>' +
                  '</div>' +
              '</div>' +
              '<div class="flex flex-wrap align-items-center gap-2 flex-shrink-0">' +
                  resetRowBtnHtml +
                  '<button type="button" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0 btn-dup-flow" data-id="' + r.id + '" data-name="' + escapeHtml(r.name) + '" title="Duplicate this Flow under a new name"><span class="p-button-icon p-button-icon-left fa-regular fa-copy"></span><span class="p-button-label">Duplicate</span></button>' +
                  '<a href="' + cUrl + '" target="_blank" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap flex-shrink-0 no-underline"><span class="p-button-icon p-button-icon-left fa-regular fa-arrow-up-right-from-square"></span><span class="p-button-label">Edit</span></a>' +
                  '<button type="button" class="p-button p-component reliability-action-button p-button-rounded p-button-danger px-3 white-space-nowrap flex-shrink-0 btn-delete-flow" data-id="' + r.id + '" data-name="' + escapeHtml(r.name) + '"><span class="p-button-icon p-button-icon-left fa-regular fa-trash-can"></span><span class="p-button-label">Delete</span></button>' +
              '</div>' +
          '</div>';
      }).join('');

      box.querySelectorAll('.subapp-card-row').forEach(function(card) {
          card.addEventListener('click', function(e) {
              if (e.target && e.target.closest && e.target.closest('button, a, .rc-flow-status-btn')) return;
              if (window.getSelection && String(window.getSelection()).length > 0) return;
              var href = card.getAttribute('data-href');
              if (href) window.location.href = href;
          });
      });

      box.querySelectorAll('.btn-pause-flow').forEach(function(btn) {
          btn.onclick = function(e) {
              e.preventDefault();
              e.stopPropagation();
              var rid = Number(btn.getAttribute('data-id'));
              var curPaused = btn.getAttribute('data-paused') === 'true';
              btn.disabled = true;
              postMainApi(urls.pause, { flowId: rid, paused: !curPaused })
                  .then(function(d) {
                      if (d && d.summary && d.summary.flows) flowsData = d.summary.flows;
                      renderFlowsList();
                      if (d && d.success) broadcastMainFlowPauseSync({ flowId: rid, paused: Boolean(d.paused) });
                  })
                  .catch(function(err) {
                      console.warn('[Hub Flow Builder] pause flow failed:', err && err.message ? err.message : err);
                      renderFlowsList();
                  });
          };
      });

      function runBulkFlowPause(pauseAllFlag) {
          if (!urls.pauseAll) return;
          if (allOnBtn) { allOnBtn.disabled = true; allOnBtn.classList.add('p-disabled'); }
          if (allOffBtn) { allOffBtn.disabled = true; allOffBtn.classList.add('p-disabled'); }
          box.querySelectorAll('.btn-pause-flow').forEach(function(b) { b.disabled = true; });
          postMainApi(urls.pauseAll, { paused: pauseAllFlag })
          .then(function(d) {
              if (d && d.success === false) {
                  showNoticeModal('Bulk Toggle Failed', escapeHtml(d.error || 'Could not update Flows.'), true);
              }
              if (d && d.summary && d.summary.flows) flowsData = d.summary.flows;
              renderFlowsList();
              if (d && d.success !== false) broadcastMainFlowPauseSync({ allPaused: Boolean(pauseAllFlag) });
          })
          .catch(function(err) {
              renderFlowsList();
              showNoticeModal('Bulk Toggle Failed', escapeHtml((err && err.message) || 'Network error while updating Flows.'), true);
          });
      }
      if (allOnBtn && !allOnBtn._bulkBound) {
          allOnBtn._bulkBound = true;
          allOnBtn.addEventListener('click', function(e) {
              e.preventDefault();
              runBulkFlowPause(false);
          });
      }
      if (allOffBtn && !allOffBtn._bulkBound) {
          allOffBtn._bulkBound = true;
          allOffBtn.addEventListener('click', function(e) {
              e.preventDefault();
              runBulkFlowPause(true);
          });
      }
''' + "\n" + '''
      if (resetAllBtn && !resetAllBtn._bulkBound) {
          resetAllBtn._bulkBound = true;
          resetAllBtn.addEventListener('click', function(e) {
              e.preventDefault();
              if (!urls.resetAll) return;
              window._rcResetAllVarsOpt = false;
              var confirmHtml = '<div>Clear all in-flight <strong>Pending Waits</strong>, <strong>Active Repeats</strong>, <strong>Trigger Stays Timers</strong>, and <strong>Captured Device Snapshots</strong> across all ' + list.length + ' Flow' + (list.length === 1 ? '' : 's') + '?</div>' +
                  '<div class="flex align-items-center gap-2 mt-3">' +
                  '<div class="p-inputswitch p-component p-inputswitch-fixed-width" data-pc-name="inputswitch" data-pc-section="root" style="position:relative;"><input type="checkbox" id="rcResetAllVarsCb" role="switch" class="p-inputswitch-input" aria-checked="false" onchange="window._rcResetAllVarsOpt=this.checked;"><span class="p-inputswitch-slider"></span></div>' +
                  '<label for="rcResetAllVarsCb" class="cursor-pointer rc-pv-switch-label" style="font-size:1rem;">Also reset all Flow Local Variables back to their initial values</label></div>';
              showConfirm('Reset All Flows', confirmHtml, function() {
                  var doVars = Boolean(window._rcResetAllVarsOpt);
                  resetAllBtn.disabled = true;
                  resetAllBtn.classList.add('p-disabled');
                  postMainApi(urls.resetAll, { resetLocalVars: doVars })
                  .then(function(d) {
                      if (d && d.summary && d.summary.flows) flowsData = d.summary.flows;
                      renderFlowsList();
                      if (d && d.success) {
                          broadcastMainFlowPauseSync({ allReset: true });
                          showNoticeModal('Reset All Complete', 'Reset runtime state across <strong>' + (d.resetCount || 0) + '</strong> Flow(s) (' + (d.clearedWaits || 0) + ' wait(s), ' + (d.clearedRepeats || 0) + ' repeat(s), ' + (d.clearedStays || 0) + ' timer(s) cleared' + (doVars ? ', ' + (d.resetVarsCount || 0) + ' local variable(s) reset' : '') + ').', false);
                      } else {
                          showNoticeModal('Reset All Failed', escapeHtml((d && d.error) || 'Failed resetting Flows.'), true);
                      }
                  })
                  .catch(function(err) {
                      console.warn('[Hub Flow Builder] resetAll failed:', err && err.message ? err.message : err);
                      renderFlowsList();
                      showNoticeModal('Reset All Failed', 'Network error while resetting Flows.', true);
                  });
              }, 'Reset All');
          });
      }
      box.querySelectorAll('.btn-reset-flow').forEach(function(btn) {
          btn.onclick = function(e) {
              e.preventDefault();
              e.stopPropagation();
              var rid = Number(btn.getAttribute('data-id'));
              var nm = btn.getAttribute('data-name') || ('Flow #' + rid);
              window._rcResetOneVarsOpt = false;
              var msg = '<div>Clear in-flight waits, repeats, and timers on <strong>' + escapeHtml(nm) + '</strong>?</div>' +
                  '<div class="flex align-items-center gap-2 mt-3">' +
                  '<div class="p-inputswitch p-component p-inputswitch-fixed-width" data-pc-name="inputswitch" data-pc-section="root" style="position:relative;"><input type="checkbox" id="rcResetOneVarsCb" role="switch" class="p-inputswitch-input" aria-checked="false" onchange="window._rcResetOneVarsOpt=this.checked;"><span class="p-inputswitch-slider"></span></div>' +
                  '<label for="rcResetOneVarsCb" class="cursor-pointer rc-pv-switch-label" style="font-size:1rem;">Also reset Local Variables to initial values</label></div>';
              showConfirm('Reset Flow State', msg, function() {
                  btn.disabled = true;
                  postMainApi(urls.reset, { flowId: rid, resetLocalVars: Boolean(window._rcResetOneVarsOpt) })
                  .then(function(d) {
                      if (d && d.summary && d.summary.flows) flowsData = d.summary.flows;
                      renderFlowsList();
                      if (d && d.success) broadcastMainFlowPauseSync({ flowId: rid, reset: true });
                  })
                  .catch(function(err) {
                      console.warn('[Hub Flow Builder] reset flow failed:', err && err.message ? err.message : err);
                      renderFlowsList();
                  });
              }, 'Reset Flow');
          };
      });
''' + "\n" + '''
      box.querySelectorAll('.btn-dup-flow').forEach(function(btn) {
          btn.onclick = function(e) {
              e.preventDefault();
              e.stopPropagation();
              var rid = Number(btn.getAttribute('data-id'));
              openMainDuplicateFlowModal(rid);
          };
      });

      box.querySelectorAll('.btn-delete-flow').forEach(function(btn) {
          btn.onclick = function(e) {
              e.preventDefault();
              e.stopPropagation();
              var rid = Number(btn.getAttribute('data-id'));
              var nm = btn.getAttribute('data-name') || ('Flow #' + rid);
              showConfirm('Delete Flow', 'This will permanently remove <strong>' + escapeHtml(nm) + '</strong>. Are you sure?', function() {
                  btn.disabled = true;
                  postMainApi(urls.del, { flowId: rid })
                      .then(function(d) {
                          if (d && d.summary && d.summary.flows) flowsData = d.summary.flows;
                          renderFlowsList();
                          if (typeof window.invalidateImportAnalysisCache === 'function') window.invalidateImportAnalysisCache();
                      })
                      .catch(function(err) {
                          console.warn('[Hub Flow Builder] delete flow failed:', err && err.message ? err.message : err);
                          renderFlowsList();
                      });
              });
          };
      });
  }
  if (initialFlowCnt === 0) renderFlowsList();
  if (window._rcMainCountdownTimer) clearInterval(window._rcMainCountdownTimer);
  var lastMainZeroFetch = 0;
  window._rcMainCountdownTimer = setInterval(function() {
      var hostBox = document.getElementById('subAppListContainer');
      if (!hostBox) {
          clearInterval(window._rcMainCountdownTimer);
          window._rcMainCountdownTimer = null;
          return;
      }
      if (document.hidden) return;
      var dueEls = hostBox.querySelectorAll('[data-rc-due]');
      if (!dueEls || dueEls.length === 0) return;
      var nowMs = Date.now();
      var hitZero = false;
      dueEls.forEach(function(el) {
          var ep = Number(el.getAttribute('data-rc-due') || 0);
          if (!ep) return;
          var rem = Math.max(Math.ceil((ep - nowMs) / 1000), 0);
          var pfx = el.getAttribute('data-rc-prefix') || '';
          el.textContent = (pfx ? (pfx + ' · ') : '') + rem + 's left';
          if (rem <= 0) hitZero = true;
      });
      if (hitZero && (nowMs - lastMainZeroFetch) > 1500) {
          lastMainZeroFetch = nowMs;
          lastFlowsListRev = '';
          refreshFlowsListFromServer();
      }
  }, 1000);

  function createNewFlow(openCanvasAfter, btnEl) {
      var nameIn = document.getElementById('newSubAppNameInput');
      var nm = nameIn ? nameIn.value.trim() : '';
      btnEl.disabled = true;
      var orig = btnEl.innerHTML;
      btnEl.innerHTML = '<span class="p-button-icon p-button-icon-left fa-regular fa-spinner fa-spin"></span><span class="p-button-label">Saving...</span>';
      postMainApi(urls.create, { name: nm, paused: false })
          .then(function(d) {
              if (d && d.success) {
                  if (nameIn) nameIn.value = '';
                  if (d.flowId && window.autoCommitHubitatAppInstall) {
                      window.autoCommitHubitatAppInstall(d.flowId, false);
                  }
                  if (d.summary) applySummaryPayload(d.summary);
                  else renderFlowsList();
                  if (openCanvasAfter && d.canvasUrl) {
                      btnEl.disabled = false;
                      btnEl.innerHTML = orig;
                      window.open(d.canvasUrl, '_blank');
                  } else {
                      btnEl.innerHTML = '<span class="p-button-icon p-button-icon-left fa-regular fa-check"></span><span class="p-button-label">Saved!</span>';
                      setTimeout(function() { btnEl.innerHTML = orig; btnEl.disabled = false; }, 1500);
                  }
              } else {
                  btnEl.disabled = false;
                  btnEl.innerHTML = orig;
                  showNoticeModal('Could Not Create Flow', escapeHtml((d && (d.validationErrors ? d.validationErrors.join('; ') : d.error)) || 'Could not create flow. Check Hubitat Logs for details.'), true);
              }
          }).catch(function(err) {
              console.warn('[Hub Flow Builder] create flow failed:', err && err.message ? err.message : err);
              btnEl.disabled = false;
              btnEl.innerHTML = orig;
          });
  }

  var saveBtn = document.getElementById('saveNewSubAppBtn');
  if (saveBtn) saveBtn.onclick = function(e) { e.preventDefault(); createNewFlow(false, saveBtn); };
  var saveOpenBtn = document.getElementById('saveAndOpenNewSubAppBtn');
  if (saveOpenBtn) saveOpenBtn.onclick = function(e) { e.preventDefault(); createNewFlow(true, saveOpenBtn); };

  function openMainDuplicateFlowModal(preselectedFlowId) {
      var modal = document.getElementById('rcDuplicateFlowModal');
      var selEl = document.getElementById('rcDupSourceSelect');
      var nameIn = document.getElementById('rcDupNewNameInput');
      var closeBtn = document.getElementById('rcDupModalCloseBtn');
      var cancelBtn = document.getElementById('rcDupModalCancelBtn');
      var dupSaveBtn = document.getElementById('rcDupModalSaveBtn');
      var dupSaveOpenBtn = document.getElementById('rcDupModalSaveOpenBtn');
      if (!modal || !selEl || !nameIn) return;
      var sortedFlows = (Array.isArray(flowsData) ? flowsData : []).slice().sort(function(a, b) {
          return String((a && a.name) || '').localeCompare(String((b && b.name) || ''), 'da', { numeric: true, sensitivity: 'base' });
      });
      if (sortedFlows.length === 0) {
          showNoticeModal('No Flows to Duplicate', 'Create a Flow first before duplicating.', false);
          return;
      }
      var initSrc = sortedFlows.find(function(f) { return Number(f.id) === Number(preselectedFlowId); }) || sortedFlows[0];
      var makeCopyName = function(fObj) { return ((fObj && fObj.name) ? fObj.name : 'Flow') + ' (Copy)'; };
      selEl.innerHTML = sortedFlows.map(function(f) {
          return '<option value="' + f.id + '"' + (Number(f.id) === Number(initSrc.id) ? ' selected' : '') + '>' + escapeHtml(f.name || ('Flow #' + f.id)) + '</option>';
      }).join('');
      if (window.initHubitatPrimeDropdowns) {
          window.initHubitatPrimeDropdowns(document.getElementById('rcDupModalContent'));
      }
      if (selEl._pvSync) selEl._pvSync();
      var lastAutoName = makeCopyName(initSrc);
      var manualEdited = false;
      nameIn.value = lastAutoName;
      nameIn.classList.add('p-filled');
      nameIn.oninput = function() {
          manualEdited = (nameIn.value.trim() !== '' && nameIn.value !== lastAutoName);
      };
      selEl.onchange = function() {
          var chosen = sortedFlows.find(function(f) { return Number(f.id) === Number(selEl.value); });
          var nextAuto = makeCopyName(chosen);
          if (!manualEdited || !nameIn.value.trim() || nameIn.value === lastAutoName) {
              nameIn.value = nextAuto;
              manualEdited = false;
          }
          lastAutoName = nextAuto;
      };
      var closeDupModal = function() {
          if (selEl._pvDropdown && selEl._pvDropdown._pvClose) selEl._pvDropdown._pvClose();
          modal.classList.remove('rc-modal-open');
          modal.style.display = 'none';
          if (modal._rcEsc) {
              document.removeEventListener('keydown', modal._rcEsc);
              modal._rcEsc = null;
          }
      };
      var submitDup = function(openAfter, btnTarget) {
          if (!urls.duplicate) return;
          var srcId = Number(selEl.value || initSrc.id);
          var newNm = nameIn.value.trim();
          var origHtml = btnTarget.innerHTML;
          dupSaveBtn.disabled = true;
          dupSaveOpenBtn.disabled = true;
          btnTarget.innerHTML = '<span class="p-button-icon p-button-icon-left fa-regular fa-spinner fa-spin"></span><span class="p-button-label">Duplicating...</span>';
          postMainApi(urls.duplicate, { sourceFlowId: srcId, name: newNm })
          .then(function(d) {
              dupSaveBtn.disabled = false;
              dupSaveOpenBtn.disabled = false;
              btnTarget.innerHTML = origHtml;
              if (d && d.success) {
                  closeDupModal();
                  if (d.flowId && window.autoCommitHubitatAppInstall) {
                      window.autoCommitHubitatAppInstall(d.flowId, false);
                  }
                  if (d.summary) applySummaryPayload(d.summary);
                  else renderFlowsList();
                  if (openAfter && d.canvasUrl) {
                      window.open(d.canvasUrl, '_blank');
                  }
              } else {
                  closeDupModal();
                  showNoticeModal('Could Not Duplicate Flow', escapeHtml((d && (d.validationErrors ? d.validationErrors.join('; ') : d.error)) || 'Duplicate failed.'), true);
              }
          })
          .catch(function(err) {
              console.warn('[Hub Flow Builder] duplicate flow failed:', err && err.message ? err.message : err);
              dupSaveBtn.disabled = false;
              dupSaveOpenBtn.disabled = false;
              btnTarget.innerHTML = origHtml;
              closeDupModal();
              showNoticeModal('Could Not Duplicate Flow', 'Network error while duplicating Flow.', true);
          });
      };
      if (closeBtn) closeBtn.onclick = function(e) { e.preventDefault(); e.stopPropagation(); closeDupModal(); };
      if (cancelBtn) cancelBtn.onclick = function(e) { e.preventDefault(); e.stopPropagation(); closeDupModal(); };
      modal.onclick = function(e) { if (e && e.target === modal) closeDupModal(); };
      if (dupSaveBtn) dupSaveBtn.onclick = function(e) { e.preventDefault(); e.stopPropagation(); submitDup(false, dupSaveBtn); };
      if (dupSaveOpenBtn) dupSaveOpenBtn.onclick = function(e) { e.preventDefault(); e.stopPropagation(); submitDup(true, dupSaveOpenBtn); };
      nameIn.onkeydown = function(ev) {
          if (ev.key === 'Enter') { ev.preventDefault(); submitDup(false, dupSaveBtn); }
          else if (ev.key === 'Escape') { ev.preventDefault(); closeDupModal(); }
      };
      if (modal._rcEsc) document.removeEventListener('keydown', modal._rcEsc);
      modal._rcEsc = function(ev) { if (ev.key === 'Escape') closeDupModal(); };
      document.addEventListener('keydown', modal._rcEsc);
      modal.style.display = '';
      modal.classList.add('rc-modal-open');
      setTimeout(function() { try { nameIn.focus(); nameIn.select(); } catch (eF) {} }, 25);
  }
  var openDupModalTopBtn = document.getElementById('openDuplicateFlowModalBtn');
  if (openDupModalTopBtn) {
      openDupModalTopBtn.onclick = function(e) {
          e.preventDefault();
          e.stopPropagation();
          openMainDuplicateFlowModal(null);
      };
  }

  var impBtn = document.getElementById('importJsonBtn');
  var impInput = document.getElementById('importJsonFileInput');
  if (impBtn && impInput) {
      impBtn.onclick = function(e) { e.preventDefault(); impInput.value = ''; impInput.click(); };
      impInput.onchange = function(e) {
          var f = e.target.files && e.target.files[0];
          if (!f) return;
          if (f.size > 5 * 1024 * 1024) {
              impInput.value = '';
              showNoticeModal('Import File Too Large', 'Selected JSON file exceeds the 5 MB browser import limit.', true);
              return;
          }
          var reader = new FileReader();
          reader.onload = function() {
              try {
                  var rawTxt = String(reader.result || '');
                  if (rawTxt.charCodeAt(0) === 0xFEFF) rawTxt = rawTxt.slice(1);
                  var bundle = JSON.parse(rawTxt);
                  postMainApi(urls.imp, bundle)
                      .then(function(d) {
                          if (d && !d.success && d.error && !d.importedCnt) {
                              showNoticeModal('Import Failed', escapeHtml(d.error), true);
                              return;
                          }
                          if (d && d.summary && d.summary.flows) applySummaryPayload(d.summary);
                          else renderFlowsList();
                          if (typeof window.invalidateImportAnalysisCache === 'function') window.invalidateImportAnalysisCache();
                          var skipNote = (d && d.skippedCnt > 0) ? (' (' + d.skippedCnt + ' already imported skipped)') : '';
                          showNoticeModal('Import Complete', 'Imported <strong>' + (d.importedCnt || 0) + '</strong> Flow(s)' + skipNote + '.', false);
                      })
                      .catch(function(err) {
                          console.warn('[Hub Flow Builder] import bundle failed:', err && err.message ? err.message : err);
                          showNoticeModal('Import Failed', escapeHtml((err && err.message) || 'Network error while importing JSON.'), true);
                      });
              } catch (err) {
                  showNoticeModal('Import Failed', 'Invalid JSON file: ' + escapeHtml(err.message), true);
              }
          };
          reader.readAsText(f, 'UTF-8');
      };
  }

  var bkNowBtn = document.getElementById('writeBackupNowBtn');
  if (bkNowBtn) {
      bkNowBtn.onclick = function(e) {
          e.preventDefault();
          var orig = bkNowBtn.innerHTML;
          bkNowBtn.disabled = true;
          bkNowBtn.innerHTML = '<span class="p-button-icon p-button-icon-left fa-regular fa-spinner fa-spin"></span><span class="p-button-label">Saving...</span>';
          postMainApi(urls.backupNow, {}).then(function() {
              bkNowBtn.innerHTML = '<span class="p-button-icon p-button-icon-left fa-regular fa-check"></span><span class="p-button-label">Saved!</span>';
              setTimeout(function() { bkNowBtn.innerHTML = orig; bkNowBtn.disabled = false; }, 1400);
          }).catch(function(err) {
              console.warn('[Hub Flow Builder] backupNow failed:', err && err.message ? err.message : err);
              bkNowBtn.innerHTML = orig;
              bkNowBtn.disabled = false;
          });
      };
  }

  var clrBkBtn = document.getElementById('clearBackupsBtn');
  if (clrBkBtn) {
      clrBkBtn.onclick = function(e) {
          e.preventDefault();
          showConfirm('Clear Backup Files', 'Permanently delete stored backup files from Hubitat File Manager? Installed flows will NOT be deleted.', function() {
              postMainApi(urls.clearBk, {}).then(function() { window.location.reload(); }).catch(function(err) {
                  console.warn('[Hub Flow Builder] clearBackups failed:', err && err.message ? err.message : err);
              });
          });
      };
  }
  '''
}


Map configPage(Map params = null) {
    ensureInitialInstallDefaults()
    String curRebootPol = getGlobalRebootStatePolicy()
    Boolean oauthReady = ensureAccessToken()
    Boolean mcpCurrentlyOn = isMcpServerEnabled()
    Boolean mcpWriteCurrentlyOn = isMcpWriteEnabled()
    String mcpEndpointUrl = getMcpServerUrl()
    String realToken = oauthReady ? (state.accessToken ?: "").toString() : ""
    String realBearer = realToken ? "Bearer ${realToken}" : "Bearer <ENABLE_OAUTH_IN_APPS_CODE_FIRST>"
    String maskedBearer = realToken ? "Bearer <BEARER_TOKEN>" : realBearer

    String mcpRealSnippet = groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson([
        mcpServers: [
            "hub-flow-builder": [
                url    : mcpEndpointUrl,
                headers: [
                    Authorization: realBearer
                ]
            ]
        ]
    ]))
    String mcpMaskedSnippet = groovy.json.JsonOutput.prettyPrint(groovy.json.JsonOutput.toJson([
        mcpServers: [
            "hub-flow-builder": [
                url    : mcpEndpointUrl,
                headers: [
                    Authorization: maskedBearer
                ]
            ]
        ]
    ]))
    String mcpServerNote = oauthReady
        ? "Built-in MCP endpoint ready (${mcpEndpointUrl}) · Bearer Token is auto-filled — click Copy MCP Config and paste directly into your AI client."
        : "Enable OAuth for Hub Flow Builder in Developer Tools -> Apps Code to auto-generate the MCP Bearer Token."

    String mcpHelpHtml = """<span class="rc-help-trigger" tabindex="0"><i class="fa-regular fa-circle-question"></i><span class="rc-help-popup">Exposes a native built-in MCP Streamable HTTP server directly from <strong>Hub Flow Builder</strong> (no extra driver or child device required) with typed tools for Flows.<br><br><strong>Safe Default (Read-Only):</strong> By default only read, validate, and dry-run simulate tools are exposed until you explicitly enable <em>Allow MCP Create, Write &amp; Delete Operations</em>.<br><br><strong>Zero-Setup Config:</strong> Your Bearer Token is automatically populated from Hub Flow Builder's OAuth token — just click <strong>Copy MCP Config</strong> and paste into your AI client's <code>mcp_config.json</code>.</span></span>"""

    dynamicPage(name: "configPage", title: "", nextPage: "mainPage", nextText: "Done") {
        section {
            paragraph """<div class="rc-header-card native-config-hidden" style="display:none!important;">${renderConfigPageBootstrapStyles()}</div>"""
            input "devicePoolConfiguredFlag", "bool", title: "", defaultValue: true, width: 12
            input "rebootStatePolicy", "text", title: "", defaultValue: "resume", required: false, width: 12
            DEVICE_POOL_CATALOG.each { Map cat ->
                input(
                    name: cat.input as String,
                    type: cat.cap as String,
                    title: cat.title as String,
                    multiple: true,
                    required: false,
                    hideWhenEmpty: true,
                    width: 12
                )
            }
        }

        section("Engine and Retention") {
            input "enableEngine", "bool",
                title: "Enable Automation Engine",
                defaultValue: true,
                width: 12

            String rebootHelpHtml = """<span class="rc-help-trigger" tabindex="0"><i class="fa-regular fa-circle-question"></i><span class="rc-help-popup">Controls what happens to in-flight <strong>Delays/Waits</strong>, <strong>Active Repeats</strong>, <strong>Trigger Stays Timers</strong>, and <strong>Local Variables</strong> when the Hubitat hub reboots (<code>systemStart</code>). Individual Flows can also override this default inside <em>Gate &amp; Flow Settings</em> on the Visual Flow Canvas.</span></span>"""
            paragraph stripLibraryMarkers("""
                <div id="rcRebootPolicyBlock" class="w-full">
                    <label for="rcRebootPolicySelect" class="font-bold flex align-items-center">
                        <span>On Hub Restart / Reboot</span>
                        ${rebootHelpHtml}
                    </label>
                    <select id="rcRebootPolicySelect" aria-label="On Hub Restart / Reboot">
                        <option value="resetWaits"${curRebootPol == 'resetWaits' ? ' selected' : ''}>Clear in-flight waits &amp; repeats on hub restart</option>
                        <option value="resetAll"${curRebootPol == 'resetAll' ? ' selected' : ''}>Clear waits, repeats &amp; reset local variables on hub restart</option>
                        <option value="resume"${curRebootPol == 'resume' ? ' selected' : ''}>Resume saved waits, repeats &amp; variables on hub restart</option>
                    </select>
                </div>
            """)

            input "backupRetentionDays", "number",
                title: "Backup Retention (Days: 1 to 3650)" + renderInlineRetentionValidation(),
                range: "1..3650",
                defaultValue: 90,
                required: false,
                width: 12

            input "enableFlowHistory", "bool",
                title: 'Enable Flow Version History <span class="text-sm text-600 font-normal ml-2">(Saves previous versions when a Flow is updated so you can compare changes or restore an earlier version)</span>',
                defaultValue: true,
                width: 12
        }

        section("Visual Flow Canvas") {
            input "importMultiActionCards", "bool",
                title: 'Consolidate Imported Actions into Multi-Action Cards <span class="text-sm text-600 font-normal ml-2">(On = Combines back-to-back imported actions into one multi-step THEN Action card when possible &middot; Off = Imports each action as its own separate Action card)</span>',
                defaultValue: true,
                width: 12

            input "showCanvasLiveValues", "bool",
                title: 'Show Device / Attribute Current Values in Canvas Boxes <span class="text-sm text-600 font-normal ml-2">(Displays live value in parentheses, e.g. Inactive, Off, 45 lx)</span>',
                defaultValue: true,
                width: 12

            input "singleLaneCanvasMode", "bool",
                title: 'Single-Lane Canvas Mode <span class="text-sm text-600 font-normal ml-2">(Off = Shows + Add Parallel Lane on the Canvas for multi-lane Flows &middot; On = Hides parallel-lane creation once a Trigger card exists so Flows stay single-lane with OR events inside one Trigger card)</span>',
                defaultValue: false,
                width: 12

            input "verboseStatusLabels", "bool",
                title: 'Verbose Flow Status Pills (Show Full Active Step Title) <span class="text-sm text-600 font-normal ml-2">(Off = Compact status pills like Ready, Waiting, Repeating, Gated &middot; On = Full-width status pills showing the active step title or Required Expression False)</span>',
                defaultValue: false,
                width: 12
        }

        section("MCP Server") {
            input "enableMcpServer", "bool",
                title: "Enable MCP Server " + mcpHelpHtml,
                defaultValue: false,
                width: 12

            input "allowMcpWriteOps", "bool",
                title: 'Allow MCP Create, Write &amp; Delete Operations <span class="text-sm text-600 font-normal ml-2">(Off = Read-Only safe default: list, read, validate &amp; dry-run simulate only &middot; On = also allow create, edit, pause/resume, run, backup &amp; delete)</span>',
                defaultValue: false,
                width: 12

            input "logMcpReadOps", "bool",
                title: 'Log MCP Read &amp; Query Operations <span class="text-sm text-600 font-normal ml-2">(Mutating MCP calls always log at INFO; enable to also log schema, list, read, device lookup, validate, and simulate calls)</span>',
                defaultValue: false,
                width: 12

            paragraph stripLibraryMarkers("""
                <div id="rcMcpConfigSection" class="flex flex-column gap-2 mt-2" style="${mcpCurrentlyOn ? '' : 'display:none;'}">
                    <div class="flex align-items-center justify-content-between flex-wrap gap-2">
                        <div>
                            <div class="flex align-items-center gap-2 flex-wrap">
                                <span class="font-semibold text-900 text-sm">MCP Client Configuration (<code>mcp_config.json</code>)</span>
                                <span id="rcMcpAccessBadge" class="p-tag ${mcpWriteCurrentlyOn ? 'p-tag-warning' : 'p-tag-info'} rc-meta-pill">${mcpWriteCurrentlyOn ? 'Read &amp; Write Enabled' : 'Read-Only Mode'}</span>
                            </div>
                            <div id="rcMcpServerNote" class="text-xs text-600 mt-1">${escapeHtml(mcpServerNote)}</div>
                        </div>
                        <div class="flex align-items-center gap-2 flex-shrink-0">
                            <button type="button" id="toggleMcpTokenBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap"><span id="toggleMcpTokenBtnIcon" class="p-button-icon p-button-icon-left fa-regular fa-eye"></span><span id="toggleMcpTokenBtnLabel" class="p-button-label">Show Token</span></button>
                            <button type="button" id="copyMcpConfigBtn" class="p-button p-component reliability-action-button p-button-rounded px-3 white-space-nowrap"><span class="p-button-icon p-button-icon-left fa-regular fa-copy"></span><span id="copyMcpConfigBtnLabel" class="p-button-label">Copy MCP Config</span></button>
                        </div>
                    </div>
                    <pre id="mcpConfigCodeBlock" class="rc-mcp-code-box" data-real-config="${escapeHtml(mcpRealSnippet)}" data-masked-config="${escapeHtml(mcpMaskedSnippet)}">${escapeHtml(mcpMaskedSnippet)}</pre>
                </div>
            """)
        }

        section("Security & OAuth Token") {
            paragraph stripLibraryMarkers("""
                <div class="flex align-items-center justify-content-between gap-3 flex-wrap">
                    <div class="text-base text-900 line-height-3 mb-0" style="flex:1 1 240px; color: var(--text-primary);">
                        <span>Regenerate OAuth token if existing endpoints are compromised. Active Visual Flow Canvas links refresh automatically when reopened from Hubitat; if MCP Server is enabled, re-copy <code>mcp_config.json</code> above after regenerating.</span>
                    </div>
                    <div class="mgmt-btn-group">
                        <button type="button" id="proxyRegenerateOAuthBtn" class="p-button p-component reliability-action-button p-button-rounded p-button-danger px-3 white-space-nowrap flex-shrink-0"><span class="p-button-icon p-button-icon-left fa-regular fa-key"></span><span class="p-button-label">Regenerate OAuth Token</span></button>
                    </div>
                </div>
            """)
            input "regenerateTokenBtn", "button", title: "Regenerate OAuth Token", width: 12
        }

        section("Logging") {
            input "enableDebug", "bool",
                title: "Enable Debug Logging (automatically turns off after 30 minutes)",
                defaultValue: false,
                width: 12
        }
    }
}

String getConfigPageCssBlock() {
    return getCachedStaticString("configPageCssBlock") {
        getSharedCssBlock() + "\n" + '''
            .mdl-cell:empty, .mdl-card:empty { display: none !important; margin: 0 !important; padding: 0 !important; height: 0 !important; border: none !important; }
            .rc-header-section-wrapper, .mdl-card:has(.rc-config-section-card), .mdl-card:has(.rc-header-card), .form-horizontal {
                background: transparent !important; border: none !important; box-shadow: none !important; padding: 0 !important; margin: 0 !important; min-height: unset !important; height: auto !important; width: 100% !important; max-width: 100% !important; display: block !important; box-sizing: border-box !important; overflow: visible !important;
            }
            .rc-config-section-card { padding: 0 !important; margin: 0 0 1rem 0 !important; width: 100% !important; max-width: 100% !important; box-sizing: border-box !important; overflow: visible !important; display: block !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; color: var(--text-color, var(--text-primary)) !important; background: var(--bg-primary) !important; }
            details.rc-config-section-card > summary { padding: 1.25rem !important; font-size: 1.25rem !important; font-weight: 700 !important; color: var(--text-color, var(--text-primary)) !important; display: flex !important; flex-wrap: wrap !important; align-items: center !important; justify-content: space-between !important; gap: 0.75rem !important; cursor: pointer !important; user-select: none !important; list-style: none !important; }
            details.rc-config-section-card > summary::-webkit-details-marker, details.rc-config-section-card > summary::marker { display: none !important; content: "" !important; }
            details.rc-config-section-card[open] > summary { border-bottom: 1px solid var(--surface-border, var(--border-color)) !important; padding-bottom: 1rem !important; }
            details.rc-config-section-card[open] > summary .hubitat-accordion-icon { transform: rotate(180deg); }
            .rc-cfg-accordion-body { padding: 1.25rem !important; display: flex !important; flex-direction: column !important; gap: 1.25rem !important; width: 100% !important; box-sizing: border-box !important; }
            .rc-cfg-accordion-body .mdl-card__supporting-text { display: flex !important; flex-direction: column !important; gap: 1.25rem !important; width: 100% !important; box-sizing: border-box !important; }
            .rc-cfg-native-heading-hidden { display: none !important; height: 0 !important; margin: 0 !important; padding: 0 !important; }
            .rc-cfg-acc-badge { max-width: 100%; white-space: normal; text-align: center; height: auto; border-radius: 0.75rem; }
            .rc-config-section-card .mdl-grid { display: flex !important; flex-direction: column !important; gap: 1.25rem !important; position: relative !important; margin: 0 !important; padding: 0 !important; width: 100% !important; max-width: 100% !important; box-sizing: border-box !important; overflow: visible !important; }
            .rc-config-section-card .mdl-grid:not(:has(.mdl-cell:not(.capability):not(.native-config-hidden):not(:has(> .rc-cfg-native-heading-hidden)))) { display: none !important; margin: 0 !important; padding: 0 !important; height: 0 !important; }
            .rc-config-section-card .mdl-grid > .form-group:not(:has(.mdl-cell)):not(:has(input:not([type="hidden"]))) { position: absolute !important; width: 0 !important; height: 0 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; pointer-events: none !important; }
            .rc-cfg-accordion-body .mdl-cell, .rc-cfg-accordion-body [class*="mdl-cell--"], .rc-cfg-accordion-body .col-xs-12, .rc-cfg-accordion-body .col-sm-12, .rc-cfg-accordion-body .col-md-12, .rc-cfg-accordion-body .col-lg-12, .rc-cfg-accordion-body .col-xs-6, .rc-cfg-accordion-body .col-sm-6, .rc-cfg-accordion-body .col-md-6, .rc-cfg-accordion-body .col-md-4, .rc-cfg-accordion-body .col-md-8 { margin: 0 !important; padding: 0 !important; width: 100% !important; max-width: 100% !important; flex: 0 0 auto !important; min-height: unset !important; display: block !important; box-sizing: border-box !important; overflow: visible !important; }
            .rc-cfg-accordion-body .mdl-cell:has(> .rc-cfg-native-heading-hidden) { display: none !important; margin: 0 !important; }
            .rc-config-section-card div.flex.align-items-center.py-1 { padding: 0 !important; }
            div.capability, .rc-config-section-card div.capability, .rc-config-section-card .mdl-cell.capability {
                position: fixed !important; left: -9999px !important; top: -9999px !important; width: 320px !important; height: 24px !important; opacity: 0 !important; pointer-events: none !important; z-index: -1 !important;
            }
            .rc-config-section-card .form-group, .rc-config-section-card .mdl-textfield, .rc-config-section-card .mdl-selectfield, .rc-config-section-card .input-field, .rc-config-section-card .he-input-wrapper { margin: 0 !important; padding: 0 !important; width: 100% !important; max-width: 100% !important; display: block !important; position: relative !important; box-sizing: border-box !important; }
            .rc-config-section-card .mdl-textfield:after, .rc-config-section-card .mdl-textfield:before, .rc-config-section-card .mdl-textfield__label:after, .rc-config-section-card .mdl-textfield i.mdl-icon-toggle__label { display: none !important; content: none !important; }
            .rc-config-section-card .control-label, .rc-config-section-card label.mdl-textfield__label, .rc-config-section-card label.mdl-selectfield__label, .rc-config-section-card .mdl-cell label:not(.mdl-switch):not(.mdl-checkbox):not(.rc-pv-switch-label), .rc-config-section-card .form-group > label:not(.mdl-switch):not(.mdl-checkbox):not(.rc-pv-switch-label), .rc-config-section-card .mdl-textfield > label:not(.mdl-switch):not(.mdl-checkbox):not(.rc-pv-switch-label) { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; font-weight: 600 !important; color: var(--text-color, var(--text-primary)) !important; margin: 0 0 0.375rem 0 !important; padding: 0 0 0 0.25rem !important; display: flex !important; align-items: center !important; position: static !important; top: auto !important; left: auto !important; transform: none !important; pointer-events: auto !important; width: 100% !important; line-height: 1.4 !important; }
            .rc-config-section-card .p-dropdown.w-full { max-width: min(620px, 100%) !important; height: 2.75rem !important; min-height: 2.75rem !important; align-items: center !important; }
            .rc-config-section-card .p-dropdown.w-full .p-dropdown-label { padding: 0 0.25rem 0 1rem !important; font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; line-height: 1.25 !important; }
            .rc-config-section-card input[type="number"], .rc-config-section-card input[type="text"], .rc-config-section-card input[type="password"] { font-family: var(--font-family, Roboto, Helvetica, Arial, sans-serif) !important; font-size: 1rem !important; height: 2.75rem !important; min-height: 2.75rem !important; padding: 0.5rem 1rem !important; border-radius: 1.5rem !important; border: 1px solid var(--surface-border, var(--border-color)) !important; background: var(--bg-primary) !important; color: var(--text-primary) !important; width: 100% !important; max-width: 440px !important; box-sizing: border-box !important; }
            .rc-config-section-card .req-ind, .rc-config-section-card .required-indicator, .rc-config-section-card span.required-indicator, .rc-config-section-card .form-group .required-indicator { display: none !important; }
            .rc-config-section-card input[type="number"]::-webkit-outer-spin-button, .rc-config-section-card input[type="number"]::-webkit-inner-spin-button { -webkit-appearance: none !important; margin: 0 !important; display: none !important; }
            .rc-config-section-card input[type="number"] { -moz-appearance: textfield !important; appearance: textfield !important; }
        '''
    }
}

String getConfigPageBundleJs() {
    return getCachedStaticString("configPageBundleJs") {
        StringBuilder b = new StringBuilder(65536)
        b.append("(function(){\n")
        b.append(getSharedJsPrelude())
        b.append("\nwindow._rcMountFlowConfig_${HFB_STATIC_VERSION}=function(boot){\n")
        b.append("var BOOT=boot||{};\n")
        b.append("var poolCatalog=(BOOT&&Array.isArray(BOOT.poolCatalog))?BOOT.poolCatalog:[];\n")
        b.append("var editorKey=String((BOOT&&BOOT.editorKey)||'');\n")
        b.append(getConfigPageJs())
        b.append("\n};\n})();")
        b.toString()
    }
}

String renderConfigPageBootstrapStyles() {
    List<Map> catalogMeta = DEVICE_POOL_CATALOG.collect { Map cat ->
        [input: (cat.input as String), cap: (cat.cap as String)]
    }
    int curRetentionDays = (settings?.backupRetentionDays != null && settings.backupRetentionDays.toString().trim().isInteger())
        ? (settings.backupRetentionDays.toString().trim() as Integer)
        : 90
    String curMcpMode = !isMcpServerEnabled() ? "disabled" : (isMcpWriteEnabled() ? "readWrite" : "readOnly")
    Boolean hasTok = Boolean.valueOf(state?.accessToken != null && state.accessToken.toString().length() > 0)
    String bootJson = safeInlineJson([
        appId                 : (app.id ?: "").toString(),
        poolCatalog           : catalogMeta,
        editorKey             : ensureEditorKey(),
        engineEnabled         : (settings?.enableEngine != false),
        rebootPolicy          : getGlobalRebootStatePolicy(),
        traceRetentionDays    : curRetentionDays,
        enableVersionHistory  : isFlowHistoryEnabled(),
        canvasLayout          : (isSingleLaneCanvasMode() ? "singleLane" : "multiLane"),
        canvasShowLiveValues  : isShowCanvasLiveValues(),
        canvasNodeStatusDetail: (isVerboseStatusLabels() ? "verbose" : "compact"),
        mcpMode               : curMcpMode,
        hasAccessToken        : hasTok,
        enableInfo            : (settings?.enableInfo != false),
        enableDebug           : isDebugEnabled()
    ])
    String mountFn = "_rcMountFlowConfig_${HFB_STATIC_VERSION}"
    String cssUrl = getStaticAssetApiUrl("config_css")
    String jsUrl = getStaticAssetApiUrl("config_js")
    if (cssUrl && jsUrl) {
        return """${getSharedBootstrapHeadLinks()}<style class="rc-critical-style">${getCriticalAntiFoucCss()}</style><link rel="stylesheet" href="${cssUrl}"><script>(function(){var b=${bootJson},fn='${mountFn}',u='${jsUrl}';if(typeof window[fn]==='function'){window[fn](b);return;}var s=document.createElement('script');s.src=u;s.async=false;s.onload=function(){if(typeof window[fn]==='function')window[fn](b);};document.head.appendChild(s);})();</script>"""
    }
    return """${getSharedBootstrapHeadLinks()}<style class="rc-theme-style">${getConfigPageCssBlock()}</style><script>(function(){${getConfigPageBundleJs()}\nwindow['${mountFn}'](${bootJson});})();</script>"""
}

String renderInlineRetentionValidation() {
    return getCachedStaticString("inlineRetentionValidation") {
        '''<script>(function(){function setupValidation(){var input=document.querySelector('input[name="settings[backupRetentionDays]"]')||document.querySelector('input[name="backupRetentionDays"]');var form=input?input.closest('form'):document.querySelector('form');if(!input)return;if(form)form.setAttribute('novalidate','true');input.addEventListener('invalid',function(e){e.preventDefault();});function getActionButtons(){return document.querySelectorAll('input[name*="action"], button[name*="action"], input[type="submit"], button[type="submit"], .mdl-button--primary, #Done, #btnNext');}function validate(){var raw=input.value.trim();var val=Number(raw);var isInvalid=raw===''||isNaN(val)||!Number.isInteger(val)||val<1||val>3650;var buttons=getActionButtons();if(isInvalid){input.classList.add('p-invalid');buttons.forEach(function(btn){btn.disabled=true;btn.setAttribute('disabled','disabled');btn.classList.add('p-disabled');});}else{input.classList.remove('p-invalid');buttons.forEach(function(btn){btn.disabled=false;btn.removeAttribute('disabled');btn.classList.remove('p-disabled');});}}['input','keyup','change','paste','blur'].forEach(function(evt){input.addEventListener(evt,validate);});validate();}if(document.readyState==='loading'){document.addEventListener('DOMContentLoaded',setupValidation);}else{setupValidation();}})();</script>'''
    }
}

String getConfigPageJs() {
    return getCachedStaticString("configPageJs") {
        '''
  var isMutating = false;
  var syncedIdsByInput = {};
  var preloadDone = false;
  var preloadRunning = false;
  if (window._rcMainPageSpaCleanup) window._rcMainPageSpaCleanup();
  if (window._rcChildFlowSpaCleanup) window._rcChildFlowSpaCleanup();
  if (window._rcConfigPageSpaCleanup) window._rcConfigPageSpaCleanup();
  if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);
  var staleBackWrap = document.getElementById('rcBackToParentWrap');
  if (staleBackWrap && staleBackWrap.parentNode) staleBackWrap.parentNode.removeChild(staleBackWrap);

  function ensureFlowConfigHostBackButton() {
      var bar = document.getElementById('divAppUISettings');
      var appIdStr = String((BOOT && BOOT.appId) || '').trim();
      if (!bar || !appIdStr || document.getElementById('rcBackToParentWrap')) return;
      var pUrl = '/installedapp/configure/' + encodeURIComponent(appIdStr) + '/mainPage';
      var ttl = 'Back to Hub Flow Builder';
      var w = document.createElement('div');
      w.id = 'rcBackToParentWrap';
      w.className = 'p-2';
      var a = document.createElement('a');
      a.id = 'rcBackToParentLink';
      a.href = pUrl;
      a.title = ttl;
      a.setAttribute('aria-label', ttl);
      a.className = 'no-underline';
      a.addEventListener('click', function(ev) {
          if (ev && (ev.ctrlKey || ev.metaKey || ev.shiftKey || ev.altKey || (ev.button != null && ev.button !== 0))) return;
          if (ev) { ev.preventDefault(); ev.stopPropagation(); }
          if (window._rcConfigPageSpaCleanup) window._rcConfigPageSpaCleanup();
          window.location.href = pUrl;
      });
      var ic = document.createElement('i');
      ic.className = 'fa-regular fa-arrow-left text-2xl';
      a.appendChild(ic);
      w.appendChild(a);
      var tEl = document.getElementById('divAppUIAppTitle');
      if (tEl && tEl.parentElement === bar) bar.insertBefore(w, tEl.nextSibling);
      else {
          var fIc = bar.querySelector('a[href*="/installedapp/status/"], #divExpandAppUI, a[href*="/logs"]');
          var rW = fIc ? (fIc.parentElement === bar ? fIc : fIc.parentElement) : bar.firstChild;
          bar.insertBefore(w, rW);
      }
  }
  var cfgBackObs = null;
  if (window.MutationObserver && document.body) {
      cfgBackObs = new MutationObserver(function() {
          if (!document.querySelector('.rc-header-card')) {
              if (window._rcConfigPageSpaCleanup) window._rcConfigPageSpaCleanup();
          }
      });
      cfgBackObs.observe(document.body, { childList: true, subtree: true });
  }

  function findCfgCheckbox(settingName) {
      return document.querySelector('input[type="checkbox"][name="settings[' + settingName + ']"], input[type="checkbox"][name="' + settingName + '"], input[type="checkbox"][id*="' + settingName + '"]');
  }

  function computeConfigSectionBadge(secKey) {
      if (secKey === 'engine and retention') {
          var engCb = findCfgCheckbox('enableEngine');
          var engOn = engCb ? Boolean(engCb.checked) : (BOOT.engineEnabled !== false);
          var rbSel = document.getElementById('rcRebootPolicySelect');
          var rbIn = document.querySelector('input[name="settings[rebootStatePolicy]"], input[name="rebootStatePolicy"], input[id*="rebootStatePolicy"]');
          var rbVal = rbSel ? String(rbSel.value || '') : (rbIn && rbIn.value ? String(rbIn.value).trim() : String(BOOT.rebootPolicy || 'resume'));
          var rbLbl = (rbVal === 'resetAll') ? 'Reset All' : ((rbVal === 'resetWaits') ? 'Reset Waits' : 'Resume');
          var retIn = document.querySelector('input[name="settings[backupRetentionDays]"], input[name="backupRetentionDays"], input[id*="backupRetentionDays"]');
          var rawRet = retIn ? String(retIn.value || '').trim() : '';
          var retDays = (rawRet && !isNaN(Number(rawRet)) && Number(rawRet) >= 1) ? Math.round(Number(rawRet)) : Number(BOOT.traceRetentionDays || 90);
          var histCb = findCfgCheckbox('enableFlowHistory');
          var verHist = histCb ? Boolean(histCb.checked) : (BOOT.enableVersionHistory !== false);
          return 'Engine: ' + (engOn ? 'On' : 'Paused') + ' · Reboot: ' + rbLbl + ' · Retention: ' + retDays + 'd · History: ' + (verHist ? 'On' : 'Off');
      }
      if (secKey === 'visual flow canvas') {
          var slCb = findCfgCheckbox('singleLaneCanvasMode');
          var isSingle = slCb ? Boolean(slCb.checked) : (String(BOOT.canvasLayout || '') === 'singleLane');
          var layoutLbl = isSingle ? 'Single-Lane' : 'Multi-Lane';
          var lvCb = findCfgCheckbox('showCanvasLiveValues');
          var liveVal = lvCb ? Boolean(lvCb.checked) : (BOOT.canvasShowLiveValues !== false);
          var vbCb = findCfgCheckbox('verboseStatusLabels');
          var isVerbose = vbCb ? Boolean(vbCb.checked) : (String(BOOT.canvasNodeStatusDetail || '') === 'verbose');
          var statusDetailLbl = isVerbose ? 'Verbose' : 'Compact';
          return layoutLbl + ' · Live Values: ' + (liveVal ? 'On' : 'Off') + ' · Status: ' + statusDetailLbl;
      }
      if (secKey === 'mcp server') {
          var mCb = findCfgCheckbox('enableMcpServer');
          var mwCb = findCfgCheckbox('allowMcpWriteOps');
          var mcpMode = mCb ? (!mCb.checked ? 'disabled' : ((mwCb && mwCb.checked) ? 'readWrite' : 'readOnly')) : String(BOOT.mcpMode || 'disabled');
          return mcpMode === 'readWrite' ? 'Read & Write' : (mcpMode === 'readOnly' ? 'Read-Only' : 'Disabled');
      }
      if (secKey === 'security & oauth token') {
          return BOOT.hasAccessToken ? 'OAuth Active' : 'OAuth Off';
      }
      if (secKey === 'logging') {
          var dbgCb = findCfgCheckbox('enableDebug');
          var dbgOn = dbgCb ? Boolean(dbgCb.checked) : Boolean(BOOT.enableDebug);
          return dbgOn ? 'Info + Debug (30m)' : 'Info & Warnings';
      }
      return '';
  }

  function updateAllConfigBadges() {
      document.querySelectorAll('details.rc-config-section-card[data-sec-key]').forEach(function(det) {
          var k = det.getAttribute('data-sec-key') || '';
          var pill = det.querySelector('summary .rc-cfg-acc-badge');
          if (!pill || !k) return;
          var txt = computeConfigSectionBadge(k);
          if (pill.textContent !== txt) pill.textContent = txt;
      });
  }

  var onCfgBadgeEvt = function(ev) {
      var t = ev && ev.target;
      if (!t || !t.closest || !t.closest('.rc-config-section-card')) return;
      if (ev.type === 'click') {
          setTimeout(updateAllConfigBadges, 0);
      } else {
          updateAllConfigBadges();
      }
  };
  document.addEventListener('input', onCfgBadgeEvt);
  document.addEventListener('change', onCfgBadgeEvt);
  document.addEventListener('click', onCfgBadgeEvt);

  window._rcConfigPageSpaCleanup = function() {
      if (cfgBackObs) { try { cfgBackObs.disconnect(); } catch (eCo) {} cfgBackObs = null; }
      var bk = document.getElementById('rcBackToParentWrap');
      if (bk && bk.parentNode) bk.parentNode.removeChild(bk);
      document.removeEventListener('input', onCfgBadgeEvt);
      document.removeEventListener('change', onCfgBadgeEvt);
      document.removeEventListener('click', onCfgBadgeEvt);
      var regenMod = document.getElementById('rcCfgRegenModal');
      if (regenMod) {
          if (regenMod._cls) regenMod._cls();
          if (regenMod._rcEsc) { document.removeEventListener('keydown', regenMod._rcEsc); regenMod._rcEsc = null; }
          if (regenMod.parentNode) regenMod.parentNode.removeChild(regenMod);
      }
      window._rcCfgNativeRegenBtn = null;
      if (window.hideRcHelpPortal) window.hideRcHelpPortal();
      if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);
      window._rcConfigPageSpaCleanup = null;
  };

  function syncInputToHubitat(inputName) {
      var ids = syncedIdsByInput[inputName];
      if (!Array.isArray(ids)) return;
      var csv = ids.join(',');
      document.querySelectorAll('input[name="settings[' + inputName + ']"]').forEach(function(h) {
          h.disabled = false;
          h.removeAttribute('disabled');
          h.value = csv;
          h.setAttribute('value', csv);
          try { h.dispatchEvent(new Event('input', { bubbles: true })); } catch (e0) {}
          try { h.dispatchEvent(new Event('change', { bubbles: true })); } catch (e) {}
      });
      var sel = document.querySelector('select[name="settings[' + inputName + ']"], select[name="' + inputName + '"]');
      if (sel && sel.options) {
          var want = {};
          ids.forEach(function(id) { want[id] = true; });
          for (var i = 0; i < sel.options.length; i++) {
              sel.options[i].selected = Boolean(want[String(sel.options[i].value || '').trim()]);
          }
          try { sel.dispatchEvent(new Event('change', { bubbles: true })); } catch (e2) {}
      }
  }

  function syncRebootPolicyToHubitat() {
      var proxySel = document.getElementById('rcRebootPolicySelect');
      if (!proxySel) return;
      var val = String(proxySel.value || 'resume');
      document.querySelectorAll('input[name="settings[rebootStatePolicy]"], input[name="rebootStatePolicy"], input[id*="rebootStatePolicy"]').forEach(function(inp) {
          inp.value = val;
          inp.setAttribute('value', val);
          try { inp.dispatchEvent(new Event('input', { bubbles: true })); } catch (e0) {}
          try { inp.dispatchEvent(new Event('change', { bubbles: true })); } catch (e1) {}
      });
      updateAllConfigBadges();
  }

  function flushAllInputsToHubitat() {
      syncRebootPolicyToHubitat();
      document.querySelectorAll('.p-inputswitch').forEach(function(pvSw) {
          if (pvSw._pvSyncState) pvSw._pvSyncState();
      });
      ['allowMcpWriteOps', 'logMcpReadOps'].forEach(function(nm) {
          var el = document.querySelector('input[name="settings[' + nm + ']"], input[id*="' + nm + '"]');
          if (el && el.disabled) el.disabled = false;
      });
      poolCatalog.forEach(function(cat) {
          if (syncedIdsByInput[cat.input]) syncInputToHubitat(cat.input);
      });
  }

  function bindDoneFlushGuard() {
      var formEl = document.querySelector('form');
      if (formEl && !formEl._rcFlushBound) {
          formEl._rcFlushBound = true;
          formEl.addEventListener('submit', flushAllInputsToHubitat, true);
      }
      document.querySelectorAll('#Done, #btnNext, button[name*="_action"], input[name*="_action"], button[type="submit"], input[type="submit"]').forEach(function(btn) {
          if (btn._rcFlushBound || (btn.closest && btn.closest('.capability, .rc-config-section-card'))) return;
          btn._rcFlushBound = true;
          btn.addEventListener('click', flushAllInputsToHubitat, true);
      });
  }

  function autoSyncAllHubDevices() {
      if (preloadRunning || preloadDone || !window.hubitatFetchDeviceList) return;
      preloadRunning = true;
      var idx = 0;
      function nextCat() {
          if (idx >= poolCatalog.length) {
              preloadRunning = false;
              preloadDone = true;
              return;
          }
          var cat = poolCatalog[idx++];
          window.hubitatFetchDeviceList(cat.cap).then(function(rows) {
              var ids = [];
              rows.forEach(function(r) {
                  var id = Array.isArray(r) ? String(r[0] || '').trim() : String((r && r.id) || '').trim();
                  if (!id) return;
                  ids.push(id);
              });
              ids.sort();
              syncedIdsByInput[cat.input] = ids;
              syncInputToHubitat(cat.input);
              nextCat();
          });
      }
      nextCat();
  }''' + "\n" + '''

  function applyBootstrapStyling() {
      if (isMutating) return;
      isMutating = true;
      try {
          if (window.syncHubitatShellTheme) window.syncHubitatShellTheme();
          ensureFlowConfigHostBackButton();

          var headerCard = document.querySelector('.rc-header-card');
          if (headerCard) {
              var hdrCell = headerCard.closest('.mdl-cell');
              if (hdrCell) hdrCell.style.setProperty('display', 'none', 'important');
              var pCard = headerCard.closest('.mdl-card');
              if (pCard) pCard.classList.add('rc-header-section-wrapper');
          }
          var cfgFlagIn = document.querySelector('input[name="settings[devicePoolConfiguredFlag]"], input[id*="devicePoolConfiguredFlag"]');
          if (cfgFlagIn) {
              var flagCell = cfgFlagIn.closest('.mdl-cell') || cfgFlagIn.parentElement;
              if (flagCell && !flagCell.classList.contains('rc-config-section-card')) {
                  flagCell.classList.add('native-config-hidden');
                  flagCell.style.setProperty('display', 'none', 'important');
              }
          }
          var rbHiddenIn = document.querySelector('input[name="settings[rebootStatePolicy]"], input[name="rebootStatePolicy"], input[id*="rebootStatePolicy"]');
          if (rbHiddenIn) {
              var rbCell = rbHiddenIn.closest('.mdl-cell') || rbHiddenIn.parentElement;
              if (rbCell && !rbCell.classList.contains('rc-config-section-card') && !rbCell.querySelector('#rcRebootPolicyBlock')) {
                  rbCell.classList.add('native-config-hidden');
                  rbCell.style.setProperty('display', 'none', 'important');
              }
          }
          var rbProxySel = document.getElementById('rcRebootPolicySelect');
          if (rbProxySel && !rbProxySel._rcSyncBound) {
              rbProxySel._rcSyncBound = true;
              if (rbHiddenIn && rbHiddenIn.value && ['resetWaits', 'resetAll', 'resume'].indexOf(rbHiddenIn.value.trim()) !== -1) {
                  rbProxySel.value = rbHiddenIn.value.trim();
              }
              rbProxySel.addEventListener('change', syncRebootPolicyToHubitat);
              syncRebootPolicyToHubitat();
          }

          var SECTION_TITLES = {
              'engine and retention': true,
              'visual flow canvas': true,
              'mcp server': true,
              'security & oauth token': true,
              'logging': true
          };
          var isFooter = function(node) {
              if (!node) return false;
              return node.id === 'Done' || node.id === 'btnNext' || node.id === 'removeApp' || Boolean(node.querySelector && node.querySelector('#Done, #btnNext, #removeApp, button[name*="_action"], input[name*="_action"]'));
          };

          var headings = [];
          document.querySelectorAll('h2, h3, h4, h5, legend, .section-title, .mdl-card__title-text, .collapse-title').forEach(function(h) {
              if (h.closest('.rc-header-card, .capability')) return;
              var txt = String(h.textContent || '').replace(/\\s+/g, ' ').trim().toLowerCase();
              if (SECTION_TITLES[txt] && headings.indexOf(h) === -1) headings.push(h);
          });

          headings.forEach(function(h) {
              if (h.closest('.rc-config-section-card')) return;
              var rawTitle = String(h.textContent || '').replace(/\\s+/g, ' ').trim();
              var secKey = rawTitle.toLowerCase();
              var cur = h.parentElement;
              var topEl = h;
              while (cur && cur !== document.body && cur.tagName !== 'FORM' && cur.tagName !== 'MAIN') {
                  if (cur.querySelector('.rc-header-card') || isFooter(cur)) break;
                  var cnt = headings.filter(function(x) { return cur.contains(x); }).length;
                  if (cnt > 1) break;
                  topEl = cur;
                  cur = cur.parentElement;
              }
              if (topEl && topEl.parentElement) {
                  var det = document.createElement('details');
                  det.className = 'rc-config-section-card p-card p-component border-1 surface-border border-round-lg shadow-none mb-3 hubitat-accordion';
                  det.setAttribute('data-sec-key', secKey);

                  var sumEl = document.createElement('summary');
                  var badgeTxt = computeConfigSectionBadge(secKey);
                  var badgeHtml = badgeTxt ? ('<span class="rc-meta-pill rc-cfg-acc-badge">' + escapeHtml(badgeTxt) + '</span>') : '';
                  sumEl.innerHTML = '<div class="hubitat-summary-left flex align-items-center"><span>' + escapeHtml(rawTitle) + '</span></div>' +
                      '<div class="hubitat-summary-right">' + badgeHtml + '<span class="hubitat-accordion-icon"><i class="fa-regular fa-chevron-down"></i></span></div>';

                  var bodyWrap = document.createElement('div');
                  bodyWrap.className = 'rc-accordion-body rc-cfg-accordion-body';

                  det.appendChild(sumEl);
                  det.appendChild(bodyWrap);
                  topEl.parentElement.insertBefore(det, topEl);

                  h.classList.add('rc-cfg-native-heading-hidden');
                  var nx = topEl;
                  while (nx) {
                      var after = nx.nextElementSibling;
                      if (nx !== topEl) {
                          if (nx.classList && nx.classList.contains('rc-config-section-card')) break;
                          var hitsOther = headings.some(function(sh) { return sh !== h && (nx === sh || nx.contains(sh)); });
                          if (hitsOther || isFooter(nx)) break;
                      }
                      bodyWrap.appendChild(nx);
                      nx = after;
                  }
              }
          });

          document.querySelectorAll('.rc-config-section-card input[type="text"]:not(.p-inputtext), .rc-config-section-card input[type="number"]:not(.p-inputtext), .rc-config-section-card input[type="password"]:not(.p-inputtext), .rc-config-section-card .mdl-textfield__input:not(.p-inputtext)').forEach(function(el) {
              if (el.closest('.capability')) return;
              el.classList.remove('form-control-sm', 'mdl-textfield__input', 'form-control');
              el.classList.add('p-inputtext', 'p-component', 'w-full', 'border-round-3xl');
              el.setAttribute('data-pc-name', 'inputtext');
              el.setAttribute('data-pc-section', 'root');
              if (el.value && el.value.trim() !== '') el.classList.add('p-filled');
              var w = el.closest('.mdl-textfield, .form-group, .mdl-cell');
              if (w) {
                  w.classList.remove('mdl-textfield', 'mdl-js-textfield', 'mdl-textfield--floating-label', 'is-upgraded', 'is-dirty');
                  var lbl = w.querySelector('label:not(.mdl-switch):not(.rc-pv-switch-label)');
                  if (lbl) {
                      lbl.classList.remove('mdl-textfield__label');
                      lbl.classList.add('font-bold', 'pl-2', 'mb-1', 'flex', 'align-items-center');
                  }
              }
          });

          if (window.initHubitatPrimeSwitches) window.initHubitatPrimeSwitches(document);
          if (window.initHubitatPrimeDropdowns) window.initHubitatPrimeDropdowns(document);
          document.querySelectorAll('#btnNext, button[name="_action_next"]').forEach(function(nb) {
              var lblSpan = nb.querySelector ? nb.querySelector('.p-button-label') : null;
              if (lblSpan) { if (lblSpan.textContent.trim() === 'Next') lblSpan.textContent = 'Done'; }
              else if (nb.tagName === 'BUTTON' && nb.textContent.trim() === 'Next') nb.textContent = 'Done';
          });

          // Disable secondary MCP switches when Enable MCP Server is off & update access badge live
          var mcpCb = document.querySelector('input[name="settings[enableMcpServer]"], input[id*="enableMcpServer"]');
          var mcpWriteCb = document.querySelector('input[name="settings[allowMcpWriteOps]"], input[id*="allowMcpWriteOps"]');
          var mcpLogReadCb = document.querySelector('input[name="settings[logMcpReadOps]"], input[id*="logMcpReadOps"]');
          var mcpSec = document.getElementById('rcMcpConfigSection');
          var mcpAccessBadge = document.getElementById('rcMcpAccessBadge');
          var syncMcpDependentUi = function() {
              var on = mcpCb ? Boolean(mcpCb.checked) : false;
              if (mcpSec) {
                  mcpSec.style.display = on ? 'flex' : 'none';
                  var mcpCell = mcpSec.closest ? mcpSec.closest('.mdl-cell') : null;
                  if (mcpCell && !mcpCell.querySelector('input[type="checkbox"]')) {
                      mcpCell.style.display = on ? '' : 'none';
                  }
              }
              [mcpWriteCb, mcpLogReadCb].forEach(function(cb) {
                  if (!cb) return;
                  cb.disabled = !on;
                  cb.setAttribute('aria-disabled', (!on) ? 'true' : 'false');
                  var pvSw = cb.closest('.p-inputswitch');
                  if (pvSw) {
                      pvSw.classList.toggle('p-disabled', !on);
                      pvSw.setAttribute('data-p-disabled', (!on) ? 'true' : 'false');
                  }
                  var rowWrap = pvSw ? pvSw.parentElement : cb.parentElement;
                  var lbl = rowWrap ? rowWrap.querySelector('.rc-pv-switch-label') : null;
                  if (lbl) {
                      lbl.classList.toggle('is-disabled', !on);
                  }
              });
              if (mcpAccessBadge && mcpWriteCb) {
                  var writeOn = Boolean(mcpWriteCb.checked);
                  mcpAccessBadge.className = 'p-tag ' + (writeOn ? 'p-tag-warning' : 'p-tag-info') + ' rc-meta-pill';
                  mcpAccessBadge.textContent = writeOn ? 'Read & Write Enabled' : 'Read-Only Mode';
              }
              updateAllConfigBadges();
          };
          syncMcpDependentUi();
          if (mcpCb && !mcpCb._mcpBound) {
              mcpCb._mcpBound = true;
              mcpCb.addEventListener('change', syncMcpDependentUi);
          }
          if (mcpWriteCb && !mcpWriteCb._mcpWriteBound) {
              mcpWriteCb._mcpWriteBound = true;
              mcpWriteCb.addEventListener('change', syncMcpDependentUi);
          }

          // Wire Show/Hide Token & Copy MCP Config clipboard buttons
          var toggleTokBtn = document.getElementById('toggleMcpTokenBtn');
          var toggleTokLbl = document.getElementById('toggleMcpTokenBtnLabel');
          var toggleTokIco = document.getElementById('toggleMcpTokenBtnIcon');
          var copyBtn = document.getElementById('copyMcpConfigBtn');
          var copyLbl = document.getElementById('copyMcpConfigBtnLabel');
          var codePre = document.getElementById('mcpConfigCodeBlock');
          if (codePre && !codePre._originRewritten && window.location && window.location.origin) {
              codePre._originRewritten = true;
              var rewriteMcpOrigin = function(str) {
                  return String(str || '').replace(/https?:[/][/][^"' \\t\\r\\n/]+([/]apps[/]api[/][0-9]+[/]mcp)/g, window.location.origin + '$1');
              };
              var realCfg = rewriteMcpOrigin(codePre.getAttribute('data-real-config') || '');
              var maskCfg = rewriteMcpOrigin(codePre.getAttribute('data-masked-config') || '');
              codePre.setAttribute('data-real-config', realCfg);
              codePre.setAttribute('data-masked-config', maskCfg);
              codePre.textContent = (codePre.getAttribute('data-showing-real') === '1') ? realCfg : maskCfg;
              var noteEl = document.getElementById('rcMcpServerNote');
              if (noteEl && noteEl.textContent) {
                  noteEl.textContent = rewriteMcpOrigin(noteEl.textContent);
              }
          }
          if (toggleTokBtn && codePre && !toggleTokBtn._tokBound) {
              toggleTokBtn._tokBound = true;
              toggleTokBtn.addEventListener('click', function(e) {
                  e.preventDefault();
                  e.stopPropagation();
                  var showing = codePre.getAttribute('data-showing-real') === '1';
                  var nextReal = !showing;
                  codePre.setAttribute('data-showing-real', nextReal ? '1' : '0');
                  codePre.textContent = nextReal
                      ? (codePre.getAttribute('data-real-config') || '')
                      : (codePre.getAttribute('data-masked-config') || '');
                  if (toggleTokLbl) toggleTokLbl.textContent = nextReal ? 'Hide Token' : 'Show Token';
                  if (toggleTokIco) toggleTokIco.className = 'p-button-icon p-button-icon-left fa-regular ' + (nextReal ? 'fa-eye-slash' : 'fa-eye');
              });
          }
          if (copyBtn && codePre && !copyBtn._copyBound) {
              copyBtn._copyBound = true;
              copyBtn.addEventListener('click', function(e) {
                  e.preventDefault();
                  e.stopPropagation();
                  var txt = codePre.getAttribute('data-real-config') || codePre.textContent || '';
                  var markCopied = function() {
                      if (copyLbl) copyLbl.textContent = 'Copied!';
                      setTimeout(function() { if (copyLbl) copyLbl.textContent = 'Copy MCP Config'; }, 1800);
                  };
                  if (navigator.clipboard && navigator.clipboard.writeText) {
                      navigator.clipboard.writeText(txt).then(markCopied).catch(function() { fallbackCopy(txt, markCopied); });
                  } else {
                      fallbackCopy(txt, markCopied);
                  }
              });
          }

          // Hide native Regenerate OAuth button & wire proxy button with UI2 confirmation modal
          var nativeRegen = null;
          document.querySelectorAll('.rc-config-section-card button, .rc-config-section-card input[type="button"], .rc-config-section-card input[type="submit"]').forEach(function(b) {
              if (b.id === 'proxyRegenerateOAuthBtn' || b.id === 'copyMcpConfigBtn' || b.id === 'toggleMcpTokenBtn' || b.closest('.capability')) return;
              var t = ((b.getAttribute('name') || '') + ' ' + (b.value || '') + ' ' + (b.textContent || '')).toLowerCase();
              if (t.indexOf('regeneratetokenbtn') !== -1 || t.indexOf('regenerate oauth token') !== -1) {
                  nativeRegen = b;
                  var cell = b.closest('.mdl-cell');
                  if (cell && !cell.querySelector('#proxyRegenerateOAuthBtn')) {
                      cell.classList.add('native-config-hidden');
                      cell.style.setProperty('display', 'none', 'important');
                  } else {
                      b.classList.add('native-config-hidden');
                      b.style.setProperty('display', 'none', 'important');
                  }
              }
          });
          window._rcCfgNativeRegenBtn = nativeRegen;
          var proxyRegen = document.getElementById('proxyRegenerateOAuthBtn');
          if (proxyRegen && !proxyRegen._hasRegenListener) {
              proxyRegen._hasRegenListener = true;
              proxyRegen.addEventListener('click', function(e) {
                  e.preventDefault();
                  e.stopPropagation();
                  var targetNative = window._rcCfgNativeRegenBtn || nativeRegen;
                  if (!targetNative) return;
                  var m = document.getElementById('rcCfgRegenModal');
                  if (!m) {
                      m = document.createElement('div');
                      m.id = 'rcCfgRegenModal';
                      m.className = 'p-dialog-mask p-component-overlay p-component-overlay-enter rc-modal-overlay';
                      m.setAttribute('data-pc-section', 'mask');
                      m.innerHTML = '<div class="p-dialog p-component p-confirm-dialog hubitat-confirm-dialog" role="alertdialog" aria-labelledby="rcCfgRegenTitle" aria-modal="true" data-pc-name="dialog" data-pc-section="root" style="display:flex;flex-direction:column;pointer-events:auto;" data-pd-focustrap="true"><div class="p-dialog-header" data-pc-section="header"><span id="rcCfgRegenTitle" class="p-dialog-title" data-pc-section="title">Regenerate OAuth Token</span><div class="p-dialog-header-icons" data-pc-section="headericons"><button id="rcCfgRegenClose" class="p-dialog-header-icon p-dialog-header-close p-link" aria-label="Close" type="button" data-pc-section="closebutton" data-pc-group-section="headericon"><i class="fa-regular fa-xmark" aria-hidden="true"></i></button></div></div><div class="p-dialog-content" data-pc-section="content"><span class="fa-regular fa-triangle-exclamation p-confirm-dialog-icon"></span><span class="p-confirm-dialog-message">This will immediately revoke active OAuth tokens across Hub Flow Builder (Visual Flow Canvas and MCP Server). Active Canvas tabs refresh automatically when reopened from Hubitat; if MCP Server is enabled, re-copy mcp_config.json after regenerating. Continue?</span></div><div class="p-dialog-footer flex flex-wrap justify-content-end gap-2" data-pc-section="footer"><button id="rcCfgRegenNo" class="p-button p-component p-confirm-dialog-reject p-button-primary white-space-nowrap flex-shrink-0" type="button" aria-label="Cancel" autofocus="" data-pc-name="rejectbutton" data-pc-extend="button" data-pc-section="root"><span class="p-button-label" data-pc-section="label">Cancel</span></button><button id="rcCfgRegenYes" class="p-button p-component p-confirm-dialog-accept p-button-text white-space-nowrap flex-shrink-0" type="button" aria-label="Regenerate" data-pc-name="acceptbutton" data-pc-extend="button" data-pc-section="root"><span class="p-button-label" data-pc-section="label">Regenerate</span></button></div></div>';
                      document.body.appendChild(m);
                      var cls = function() {
                          m.classList.remove('rc-modal-open');
                          m.style.display = 'none';
                          if (m._rcEsc) { document.removeEventListener('keydown', m._rcEsc); m._rcEsc = null; }
                      };
                      m._cls = cls;
                      document.getElementById('rcCfgRegenClose').onclick = cls;
                      document.getElementById('rcCfgRegenNo').onclick = cls;
                      m.onclick = function(ev) { if (ev.target === m) cls(); };
                      document.getElementById('rcCfgRegenYes').onclick = function() {
                          cls();
                          var nb = window._rcCfgNativeRegenBtn || nativeRegen;
                          if (nb) nb.click();
                      };
                  }
                  if (m._rcEsc) document.removeEventListener('keydown', m._rcEsc);
                  m._rcEsc = function(ev) { if (ev.key === 'Escape' && m._cls) m._cls(); };
                  document.addEventListener('keydown', m._rcEsc);
                  m.style.display = '';
                  m.classList.add('rc-modal-open');
                  var noBtn = document.getElementById('rcCfgRegenNo');
                  if (noBtn) { try { noBtn.focus(); } catch (eF) {} }
              });
          }

          updateAllConfigBadges();
          bindDoneFlushGuard();
          autoSyncAllHubDevices();
      } finally {
          isMutating = false;
      }
  }

  function fallbackCopy(txt, cb) {
      var ta = document.createElement('textarea');
      ta.value = txt;
      ta.style.position = 'fixed';
      ta.style.left = '-9999px';
      document.body.appendChild(ta);
      ta.select();
      try { document.execCommand('copy'); } catch (e) {}
      document.body.removeChild(ta);
      cb();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', applyBootstrapStyling);
  else applyBootstrapStyling();
  setTimeout(applyBootstrapStyling, 80);
  setTimeout(applyBootstrapStyling, 300);
  '''
    }
}

String getChildFlowCssBlock() {
    return getCachedStaticString("childFlowCssBlock") {
        getSharedCssBlock() + "\n" + getChildFlowExtraCss()
    }
}

String getChildFlowExtraCss() {
    return '''
        .rc-flow-status-circle { width: 3rem; min-width: 3rem; max-width: 3rem; height: 3rem; padding: 0; margin: 0; border: 1.5px solid transparent; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; cursor: pointer; outline: none; font-size: 1.25rem; line-height: 1; transition: background-color 0.14s ease, color 0.14s ease, border-color 0.14s ease, transform 0.12s ease; }
        .rc-flow-status-circle.is-active { background-color: color-mix(in srgb, var(--green-500, #22c55e) 15%, transparent); color: var(--green-700, #15803d) !important; border-color: color-mix(in srgb, var(--green-600, #16a34a) 32%, transparent); }
        .rc-flow-status-circle.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-500, #22c55e) 25%, transparent); border-color: color-mix(in srgb, var(--green-600, #16a34a) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-flow-status-circle.is-active, [data-hubitat-theme="dark"] .rc-flow-status-circle.is-active { background-color: color-mix(in srgb, var(--green-400, #4ade80) 20%, transparent); color: var(--green-400, #4ade80) !important; border-color: color-mix(in srgb, var(--green-400, #4ade80) 36%, transparent); }
        [data-theme="dark"] .rc-flow-status-circle.is-active:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-flow-status-circle.is-active:hover:not(:disabled) { background-color: color-mix(in srgb, var(--green-400, #4ade80) 30%, transparent); border-color: color-mix(in srgb, var(--green-400, #4ade80) 65%, transparent); transform: scale(1.04); }
        .rc-flow-status-circle.is-active > i { margin-left: 2px; }
        .rc-flow-status-circle.is-paused { background-color: color-mix(in srgb, var(--red-500, #ef4444) 15%, transparent); color: var(--red-700, #b91c1c) !important; border-color: color-mix(in srgb, var(--red-600, #dc2626) 32%, transparent); }
        .rc-flow-status-circle.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-500, #ef4444) 25%, transparent); border-color: color-mix(in srgb, var(--red-600, #dc2626) 58%, transparent); transform: scale(1.04); }
        [data-theme="dark"] .rc-flow-status-circle.is-paused, [data-hubitat-theme="dark"] .rc-flow-status-circle.is-paused { background-color: color-mix(in srgb, var(--red-400, #f87171) 20%, transparent); color: var(--red-400, #f87171) !important; border-color: color-mix(in srgb, var(--red-400, #f87171) 36%, transparent); }
        [data-theme="dark"] .rc-flow-status-circle.is-paused:hover:not(:disabled), [data-hubitat-theme="dark"] .rc-flow-status-circle.is-paused:hover:not(:disabled) { background-color: color-mix(in srgb, var(--red-400, #f87171) 30%, transparent); border-color: color-mix(in srgb, var(--red-400, #f87171) 65%, transparent); transform: scale(1.04); }
        .rc-flow-status-circle:disabled { opacity: 0.6; cursor: wait; }
        #childFlowDiagramCard > .p-card-body, #childFlowAttributesCard > .p-card-body { padding: 1.25rem !important; }
        #childFlowDiagramCard .p-card-title, #childFlowAttributesCard .p-card-title { font-size: 1.25rem !important; font-weight: 700 !important; color: var(--text-color, var(--text-primary)) !important; line-height: 1.35; }
        .rc-child-flow-frame-wrap { position: relative; width: 100%; border-radius: var(--border-radius, 0.5rem); overflow: hidden; border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); background: var(--surface-ground, #f8f9fa); }
        .rc-child-flow-iframe { display: block; width: 100%; height: 460px; border: 0; background: transparent; }
        .rc-diagram-edit-btn { position: absolute !important; right: 12px; bottom: 12px; z-index: 8; box-shadow: 0 2px 10px rgba(15, 23, 42, 0.14); }
        .rc-child-attr-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1.15rem 1.5rem; width: 100%; }
        .rc-child-attr-col { display: flex; flex-direction: column; gap: 0.8rem; min-width: 0; }
        .rc-child-attr-col + .rc-child-attr-col { padding-left: 1.5rem; border-left: 1px dashed var(--surface-border, var(--border-color, #dee2e6)); }
        @media (max-width: 1100px) {
            .rc-child-attr-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
            .rc-child-attr-col:nth-child(3) { padding-left: 0; border-left: 0; }
        }
        @media (max-width: 640px) {
            .rc-child-attr-grid { grid-template-columns: 1fr; }
            .rc-child-attr-col + .rc-child-attr-col { padding-left: 0; border-left: 0; padding-top: 0.8rem; border-top: 1px dashed var(--surface-border, var(--border-color, #dee2e6)); }
        }
        .rc-attr-row { display: flex; flex-direction: column; gap: 0.25rem; min-width: 0; }
        .rc-attr-lbl { font-size: 0.75rem; font-weight: 700; color: var(--text-color-secondary, var(--text-secondary, #6c757d)); text-transform: uppercase; letter-spacing: 0.04em; display: flex; align-items: center; gap: 0.45rem; }
        .rc-attr-cnt { font-size: 0.75rem; font-weight: 700; padding: 0.125rem 0.5rem; border-radius: 999px; border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); background: var(--surface-ground, rgba(128, 128, 128, 0.08)); color: var(--text-color-secondary, var(--text-secondary, #6c757d)); line-height: 1.25; }
        .rc-attr-val { font-size: 0.875rem; font-weight: 500; color: var(--text-color, var(--text-primary, #212529)); word-break: break-word; }
        .rc-attr-none { font-size: 0.875rem; color: var(--text-color-secondary, var(--text-secondary, #6c757d)); }
        .rc-attr-chips { display: flex; flex-wrap: wrap; gap: 0.375rem; margin-top: 0.125rem; }
        .rc-attr-chip { display: inline-flex; align-items: center; gap: 0.375rem; padding: 0.25rem 0.75rem; border-radius: 999px; border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); background: var(--surface-ground, rgba(128, 128, 128, 0.06)); color: var(--text-color, var(--text-primary, #212529)) !important; font-size: 0.875rem; font-weight: 500; line-height: 1.25; text-decoration: none !important; max-width: 100%; overflow: visible; text-overflow: clip; white-space: normal; word-break: break-word; transition: border-color 0.12s ease, color 0.12s ease; }
        a.rc-attr-chip:hover { border-color: var(--primary-color, #3f51b5); color: var(--primary-color, #3f51b5) !important; }
        .rc-trace-list { max-height: 360px; overflow-y: auto; border: 1px solid var(--surface-border, var(--border-color, #dee2e6)); border-radius: var(--border-radius, 0.5rem); background: var(--surface-ground, rgba(128, 128, 128, 0.06)); display: flex; flex-direction: column; }
        .rc-trace-row { display: flex; align-items: baseline; gap: 0.65rem; padding: 0.5rem 0.875rem; font-size: 0.875rem; line-height: 1.4; border-bottom: 1px solid var(--surface-border, var(--border-color, #dee2e6)); flex-wrap: wrap; }
        .rc-trace-row:last-child { border-bottom: none; }
        .rc-trace-ts { font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size: 0.75rem; color: var(--text-color-secondary, var(--text-secondary, #6c757d)); white-space: nowrap; flex-shrink: 0; }
        .rc-trace-cat { font-size: 0.75rem !important; font-weight: 700 !important; padding: 0.125rem 0.5rem !important; border-radius: 999px !important; letter-spacing: 0.04em; flex-shrink: 0; }
        .rc-trace-msg { color: var(--text-color, var(--text-primary, #212529)); flex: 1 1 260px; word-break: break-word; }
    '''
}

String getChildFlowBundleJs() {
    return getCachedStaticString("childFlowBundleJs") {
        StringBuilder b = new StringBuilder(65536)
        b.append("(function(){\n")
        b.append(getSharedJsPrelude())
        b.append("\nwindow._rcMountChildFlow_${HFB_STATIC_VERSION}=function(boot){\n")
        b.append(getChildFlowControllerJs())
        b.append("\n};\n})();")
        b.toString()
    }
}

String getChildFlowControllerJs() {
    return '''
        var appIdStr = String((boot && boot.appId) || '');
        var parentAppIdStr = String((boot && boot.parentAppId) || 'default');
        var parentMainUrl = String((boot && boot.parentMainUrl) || '');
        var editorKey = String((boot && boot.editorKey) || '');
        var selfFlowId = Number((boot && boot.flowId) || appIdStr || 0);
        if (window._rcMainPageSpaCleanup) window._rcMainPageSpaCleanup();
        if (window._rcChildFlowSpaCleanup) window._rcChildFlowSpaCleanup();
        if (window._rcConfigPageSpaCleanup) window._rcConfigPageSpaCleanup();
        if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);

        function ensureHostBackButton() {
            try {
                var pUrl = parentMainUrl;
                var bar = document.getElementById('divAppUISettings');
                if (!pUrl || !bar || document.getElementById('rcBackToParentWrap')) return;
                var w = document.createElement('div');
                w.id = 'rcBackToParentWrap';
                w.className = 'p-2';
                var a = document.createElement('a');
                a.id = 'rcBackToParentLink';
                a.className = 'no-underline';
                a.href = pUrl;
                a.title = 'Back to Hub Flow Builder';
                a.setAttribute('aria-label', 'Back to Hub Flow Builder');
                a.addEventListener('click', function(ev) {
                    if (ev && (ev.ctrlKey || ev.metaKey || ev.shiftKey || ev.altKey || (ev.button != null && ev.button !== 0))) return;
                    if (ev) { ev.preventDefault(); ev.stopPropagation(); }
                    window.location.href = pUrl;
                });
                var ic = document.createElement('i');
                ic.className = 'fa-regular fa-arrow-left text-2xl';
                a.appendChild(ic);
                w.appendChild(a);
                var tEl = document.getElementById('divAppUIAppTitle');
                if (tEl && tEl.parentElement === bar) {
                    bar.insertBefore(w, tEl.nextSibling);
                } else {
                    var firstIcon = bar.querySelector('a[href*="/installedapp/status/"], #divExpandAppUI, a[href*="/logs"]');
                    var refWrap = firstIcon ? (firstIcon.parentElement === bar ? firstIcon : firstIcon.parentElement) : bar.firstChild;
                    bar.insertBefore(w, refWrap);
                }
            } catch (eBack) {}
        }
        ensureHostBackButton();
        setTimeout(ensureHostBackButton, 50);
        if (window.autoCommitHubitatAppInstall) {
            window.autoCommitHubitatAppInstall(appIdStr, false);
        }
        var iframe = document.getElementById('rcChildFlowIframe');
        function applyChildTheme() {
            var themeName = window.syncHubitatShellTheme
                ? window.syncHubitatShellTheme()
                : ((window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light');
            document.documentElement.setAttribute('data-theme', themeName);
            var curIframe = document.getElementById('rcChildFlowIframe');
            if (curIframe && curIframe.contentWindow) {
                try { curIframe.contentWindow.postMessage({ type: 'hfbSetTheme', theme: themeName }, '*'); } catch (e2) {}
            }
            return themeName;
        }
        var initialTheme = applyChildTheme();
        if (window._rcChildFlowThemeObs) {
            try { window._rcChildFlowThemeObs.disconnect(); } catch (eObs) {}
            window._rcChildFlowThemeObs = null;
        }
        if (typeof MutationObserver !== 'undefined') {
            var obs = new MutationObserver(applyChildTheme);
            if (document.documentElement) obs.observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
            if (document.body) obs.observe(document.body, { attributes: true, attributeFilter: ['class', 'data-bs-theme', 'data-hubitat-theme'] });
            window._rcChildFlowThemeObs = obs;
        }

        var acc = document.getElementById('traceAccordion');
        if (acc) {
            acc.open = false;
        }

        var childTabId = 'child_' + Math.random().toString(36).substring(2, 10);
        var childSyncKey = 'rc_hfb_live_sync_' + parentAppIdStr;
        if (window._rcChildFlowSyncChannel) {
            try { window._rcChildFlowSyncChannel.close(); } catch (eClose) {}
            window._rcChildFlowSyncChannel = null;
        }
        var childSyncChannel = (typeof BroadcastChannel !== 'undefined') ? new BroadcastChannel(childSyncKey) : null;
        window._rcChildFlowSyncChannel = childSyncChannel;
        var statusBtn = document.getElementById('childFlowStatusToggleBtn');
        var childStatusApiUrl = statusBtn ? (statusBtn.getAttribute('data-status-url') || '') : '';

        function broadcastChildFlowPauseSync(isPausedVal) {
            var msg = { ts: Date.now(), src: childTabId, type: 'flowPauseChanged', flowId: selfFlowId, paused: Boolean(isPausedVal) };
            try { if (childSyncChannel) childSyncChannel.postMessage(msg); } catch (eBc) {}
            try { localStorage.setItem(childSyncKey, JSON.stringify(msg)); } catch (eLs) {}
        }

        function applyChildFlowPausedUi(isNowPaused, optActiveSched) {
            var curBtn = document.getElementById('childFlowStatusToggleBtn');
            if (!curBtn) return;
            curBtn.setAttribute('data-paused', String(isNowPaused));
            curBtn.classList.toggle('is-paused', isNowPaused);
            curBtn.classList.toggle('is-active', !isNowPaused);
            var ttl = isNowPaused ? 'Paused - click to Resume' : 'Active - click to Pause';
            curBtn.setAttribute('title', ttl);
            curBtn.setAttribute('aria-label', ttl);
            var ic = document.getElementById('childFlowStatusToggleIcon');
            if (ic) {
                ic.className = 'fa-regular ' + (isNowPaused ? 'fa-pause' : 'fa-play');
            }
            var hl = document.getElementById('childFlowStatusHeadline');
            if (hl) {
                hl.textContent = isNowPaused ? 'Paused' : 'Active';
            }
            if (optActiveSched !== undefined && optActiveSched !== null) {
                curBtn.setAttribute('data-active-sched', optActiveSched);
            }
            var schedEl = document.getElementById('childFlowAttrSchedules');
            if (schedEl) {
                schedEl.textContent = isNowPaused
                    ? (curBtn.getAttribute('data-paused-sched') || 'None')
                    : (curBtn.getAttribute('data-active-sched') || 'None');
            }
            var fName = curBtn.getAttribute('data-flow-name') || '';
            var foundAnyBadge = false;
            document.querySelectorAll('.text-hubitat-danger').forEach(function(badgeEl) {
                var txt = (badgeEl.textContent || '').trim();
                if (txt === '(Paused)') {
                    foundAnyBadge = true;
                    badgeEl.style.display = isNowPaused ? '' : 'none';
                }
            });
            if (isNowPaused && !foundAnyBadge && fName) {
                document.querySelectorAll('h1, h2, h3, h4, .p-breadcrumb-item-label, .app-header-title, .text-xl, .font-bold').forEach(function(hEl) {
                    if (hEl.closest('.reliability-center')) return;
                    if (hEl.children && hEl.children.length > 0 && !hEl.querySelector('.text-hubitat-danger')) {
                        var hasBlockChild = Array.prototype.some.call(hEl.children, function(ch) { return ch.tagName !== 'SPAN'; });
                        if (hasBlockChild) return;
                    }
                    var rawT = (hEl.textContent || '').trim();
                    if (rawT === fName) {
                        var sp = document.createElement('span');
                        sp.className = 'text-hubitat-danger';
                        sp.textContent = ' (Paused)';
                        hEl.appendChild(sp);
                    }
                });
            }
            var curIframe = document.getElementById('rcChildFlowIframe');
            if (curIframe && curIframe.contentWindow) {
                try { curIframe.contentWindow.postMessage({ type: 'hfbRefreshStatus' }, '*'); } catch (e3) {}
            }
        }

        var lastChildStatusRev = '';
        function pollChildFlowStatusFromServer() {
            var curBtn = document.getElementById('childFlowStatusToggleBtn');
            if (!curBtn) {
                if (window._rcChildFlowPollTimer) {
                    clearInterval(window._rcChildFlowPollTimer);
                    window._rcChildFlowPollTimer = null;
                }
                return;
            }
            if (!childStatusApiUrl || document.hidden) return;
            var sep = childStatusApiUrl.indexOf('?') !== -1 ? '&' : '?';
            var pollUrl = childStatusApiUrl + sep + 'lite=1' + (lastChildStatusRev ? ('&rev=' + encodeURIComponent(lastChildStatusRev)) : '');
            window.hubitatFetchJson(pollUrl)
                .then(function(st) {
                    var liveBtn = document.getElementById('childFlowStatusToggleBtn');
                    if (!st || st.success !== true || !liveBtn) return;
                    if (st.rev) lastChildStatusRev = String(st.rev);
                    if (st.unchanged === true) return;
                    var curPaused = liveBtn.getAttribute('data-paused') === 'true';
                    var srvPaused = Boolean(st.paused);
                    if (curPaused !== srvPaused) {
                        applyChildFlowPausedUi(srvPaused);
                    }
                    if (st.executionState) {
                        var stLblNow = st.executionState.label || (srvPaused ? 'Paused' : 'Ready');
                        var hl2 = document.getElementById('childFlowStatusHeadline');
                        if (hl2) hl2.textContent = stLblNow;
                        var detEl = document.getElementById('childFlowExecDetail');
                        var attrStEl = document.getElementById('childFlowAttrState');
                        var baseDet = st.executionState.detail || '';
                        var fullDet = baseDet;
                        if (st.executionState.nextDueEpoch) {
                            var rS = Math.max(Math.ceil((Number(st.executionState.nextDueEpoch) - Date.now()) / 1000), 0);
                            fullDet = (baseDet ? (baseDet + ' · ') : '') + rS + 's left';
                        }
                        if (detEl) {
                            detEl.setAttribute('data-rc-prefix', baseDet);
                            if (st.executionState.nextDueEpoch) {
                                detEl.setAttribute('data-rc-due', String(st.executionState.nextDueEpoch));
                            } else {
                                detEl.removeAttribute('data-rc-due');
                            }
                            detEl.textContent = fullDet;
                        }
                        if (attrStEl) {
                            attrStEl.textContent = stLblNow + (fullDet ? (' · ' + fullDet) : '');
                        }
                        var curIf2 = document.getElementById('rcChildFlowIframe');
                        if (curIf2 && curIf2.contentWindow) {
                            try { curIf2.contentWindow.postMessage({ type: 'hfbRefreshStatus' }, '*'); } catch (e4) {}
                        }
                    }
                    var prevMod = Number(liveBtn.getAttribute('data-last-modified') || 0);
                    var srvMod = Number(st.lastModifiedAt || 0);
                    var verEl = document.getElementById('childFlowAttrVersion');
                    var prevVer = Number((verEl && verEl.getAttribute('data-version')) || liveBtn.getAttribute('data-flow-version') || 1);
                    var nextVer = (st.flowVersion != null) ? Number(st.flowVersion || 1) : prevVer;
                    if ((srvMod > 0 && prevMod > 0 && srvMod !== prevMod) || (nextVer >= 1 && nextVer !== prevVer)) {
                        liveBtn.setAttribute('data-last-modified', String(srvMod || prevMod));
                        liveBtn.setAttribute('data-flow-version', String(nextVer));
                        window.location.reload();
                        return;
                    }
                })
                .catch(function(err) {
                    console.warn('[Hub Flow Builder] childFlow status poll note:', err && err.message ? err.message : err);
                });
        }''' + "\n" + '''

        function handleChildIncomingPauseSync(msg) {
            if (!msg || msg.src === childTabId || msg.type !== 'flowPauseChanged') return;
            if (msg.allPaused !== undefined && msg.allPaused !== null) {
                applyChildFlowPausedUi(Boolean(msg.allPaused));
                pollChildFlowStatusFromServer();
            } else if (Number(msg.flowId) === selfFlowId) {
                applyChildFlowPausedUi(Boolean(msg.paused));
                pollChildFlowStatusFromServer();
            }
        }

        if (childSyncChannel) {
            childSyncChannel.onmessage = function(ev) { if (ev && ev.data) handleChildIncomingPauseSync(ev.data); };
        }
        if (window._rcChildFlowStorageHandler) window.removeEventListener('storage', window._rcChildFlowStorageHandler);
        window._rcChildFlowStorageHandler = function(ev) {
            if (ev && ev.key === childSyncKey && ev.newValue) {
                try { handleChildIncomingPauseSync(JSON.parse(ev.newValue)); } catch (eP) {}
            }
        };
        window.addEventListener('storage', window._rcChildFlowStorageHandler);

        var lastChildUserActiveMs = Date.now();
        var lastChildPollExecMs = 0;
        if (window._rcChildActivityCleanup) window._rcChildActivityCleanup();
        var onChildAct = function() {
            var nowCA = Date.now();
            var wasIdleCA = (nowCA - lastChildUserActiveMs) >= 120000;
            lastChildUserActiveMs = nowCA;
            if (wasIdleCA && !document.hidden) {
                lastChildPollExecMs = nowCA;
                pollChildFlowStatusFromServer();
            }
        };
        window.addEventListener('pointerdown', onChildAct, { passive: true });
        window.addEventListener('keydown', onChildAct, { passive: true });
        window._rcChildActivityCleanup = function() {
            window.removeEventListener('pointerdown', onChildAct);
            window.removeEventListener('keydown', onChildAct);
        };

        if (window._rcChildFlowFocusHandler) window.removeEventListener('focus', window._rcChildFlowFocusHandler);
        window._rcChildFlowFocusHandler = function() {
            lastChildUserActiveMs = Date.now();
            lastChildPollExecMs = Date.now();
            pollChildFlowStatusFromServer();
        };
        window.addEventListener('focus', window._rcChildFlowFocusHandler);

        if (window._rcChildFlowVisHandler) document.removeEventListener('visibilitychange', window._rcChildFlowVisHandler);
        window._rcChildFlowVisHandler = function() {
            if (!document.hidden) {
                lastChildUserActiveMs = Date.now();
                lastChildPollExecMs = Date.now();
                pollChildFlowStatusFromServer();
            }
        };
        document.addEventListener('visibilitychange', window._rcChildFlowVisHandler);

        window._rcChildFlowSpaCleanup = function() {
            if (window._rcChildFlowPollTimer) { clearInterval(window._rcChildFlowPollTimer); window._rcChildFlowPollTimer = null; }
            if (window._rcChildCountdownTimer) { clearInterval(window._rcChildCountdownTimer); window._rcChildCountdownTimer = null; }
            if (window._rcChildActivityCleanup) { window._rcChildActivityCleanup(); window._rcChildActivityCleanup = null; }
            if (window._rcChildFlowFocusHandler) { window.removeEventListener('focus', window._rcChildFlowFocusHandler); window._rcChildFlowFocusHandler = null; }
            if (window._rcChildFlowVisHandler) { document.removeEventListener('visibilitychange', window._rcChildFlowVisHandler); window._rcChildFlowVisHandler = null; }
            if (window._rcChildFlowStorageHandler) { window.removeEventListener('storage', window._rcChildFlowStorageHandler); window._rcChildFlowStorageHandler = null; }
            if (window._rcChildFlowSyncChannel) { try { window._rcChildFlowSyncChannel.close(); } catch (eC) {} window._rcChildFlowSyncChannel = null; }
            if (window._rcChildFlowThemeObs) { try { window._rcChildFlowThemeObs.disconnect(); } catch (eO) {} window._rcChildFlowThemeObs = null; }
            if (window._rcChildFlowMsgHandler) { window.removeEventListener('message', window._rcChildFlowMsgHandler); window._rcChildFlowMsgHandler = null; }
            if (window._rcChildFlowResizeHandler) { window.removeEventListener('resize', window._rcChildFlowResizeHandler); window._rcChildFlowResizeHandler = null; }
            var bkWrap = document.getElementById('rcBackToParentWrap');
            if (bkWrap && bkWrap.parentNode) bkWrap.parentNode.removeChild(bkWrap);
            if (window.hideRcHelpPortal) window.hideRcHelpPortal();
            if (window._rcPurgeDetachedPrimePortals) window._rcPurgeDetachedPrimePortals(true);
        };

        if (window._rcChildFlowPollTimer) clearInterval(window._rcChildFlowPollTimer);
        window._rcChildFlowPollTimer = setInterval(function() {
            if (!document.getElementById('childFlowStatusToggleBtn')) {
                if (window._rcChildFlowSpaCleanup) window._rcChildFlowSpaCleanup();
                return;
            }
            if (document.hidden) return;
            var nowCP = Date.now();
            var idleCP = nowCP - lastChildUserActiveMs;
            var hasFocusCP = (typeof document.hasFocus === 'function') ? document.hasFocus() : true;
            var minChildIntMs = (!hasFocusCP || idleCP >= 900000) ? 15000 : (idleCP >= 120000 ? 5000 : 1500);
            if ((nowCP - lastChildPollExecMs) >= minChildIntMs) {
                lastChildPollExecMs = nowCP;
                pollChildFlowStatusFromServer();
            }
        }, 1500);
        if (window._rcChildCountdownTimer) clearInterval(window._rcChildCountdownTimer);
        var lastChildZeroPoll = 0;
        window._rcChildCountdownTimer = setInterval(function() {
            var curBtn2 = document.getElementById('childFlowStatusToggleBtn');
            if (!curBtn2) {
                clearInterval(window._rcChildCountdownTimer);
                window._rcChildCountdownTimer = null;
                return;
            }
            if (document.hidden) return;
            var detEl2 = document.getElementById('childFlowExecDetail');
            if (!detEl2) return;
            var ep = Number(detEl2.getAttribute('data-rc-due') || 0);
            if (!ep) return;
            var nowMs = Date.now();
            var rem = Math.max(Math.ceil((ep - nowMs) / 1000), 0);
            var pfx = detEl2.getAttribute('data-rc-prefix') || '';
            var dStr2 = (pfx ? (pfx + ' · ') : '') + rem + 's left';
            detEl2.textContent = dStr2;
            var attrStEl2 = document.getElementById('childFlowAttrState');
            var hlEl2 = document.getElementById('childFlowStatusHeadline');
            if (attrStEl2 && hlEl2) {
                attrStEl2.textContent = hlEl2.textContent + ' · ' + dStr2;
            }
            if (rem <= 0 && (nowMs - lastChildZeroPoll) > 1500) {
                lastChildZeroPoll = nowMs;
                lastChildStatusRev = '';
                pollChildFlowStatusFromServer();
            }
        }, 1000);

        if (statusBtn) {
            var resetChildBtn = document.getElementById('childFlowResetStateBtn');
            if (resetChildBtn) {
                resetChildBtn.addEventListener('click', function(ev) {
                    ev.preventDefault();
                    var rUrl = resetChildBtn.getAttribute('data-reset-url') || '';
                    var fId = Number(statusBtn.getAttribute('data-flow-id') || 0);
                    if (!rUrl || !fId) return;
                    resetChildBtn.disabled = true;
                    window.hubitatPostJson(rUrl, { flowId: fId, resetLocalVars: false }, editorKey)
                    .then(function(res) {
                        resetChildBtn.disabled = false;
                        if (res && res.success) {
                            lastChildStatusRev = '';
                            pollChildFlowStatusFromServer();
                            var curIf3 = document.getElementById('rcChildFlowIframe');
                            if (curIf3 && curIf3.contentWindow) {
                                try { curIf3.contentWindow.postMessage({ type: 'hfbRefreshStatus' }, '*'); } catch (e5) {}
                            }
                        }
                    })
                    .catch(function(err) {
                        console.warn('[Hub Flow Builder] childFlow reset failed:', err && err.message ? err.message : err);
                        resetChildBtn.disabled = false;
                    });
                });
            }
            statusBtn.addEventListener('click', function(ev) {
                ev.preventDefault();
                var pUrl = statusBtn.getAttribute('data-pause-url') || '';
                var fId = Number(statusBtn.getAttribute('data-flow-id') || 0);
                if (!pUrl || !fId) return;
                var curPaused = statusBtn.getAttribute('data-paused') === 'true';
                var nextPaused = !curPaused;
                statusBtn.disabled = true;
                window.hubitatPostJson(pUrl, { flowId: fId, paused: nextPaused }, editorKey)
                .then(function(res) {
                    if (!res || res.success !== true) return;
                    var isNowPaused = Boolean(res.paused);
                    applyChildFlowPausedUi(isNowPaused);
                    broadcastChildFlowPauseSync(isNowPaused);
                })
                .catch(function(err) {
                    console.warn('[Hub Flow Builder] childFlow pause toggle failed:', err && err.message ? err.message : err);
                })
                .finally(function() {
                    statusBtn.disabled = false;
                });
            });
        }

        if (iframe) {
            var baseUrl = iframe.getAttribute('data-embed-url') || '';
            if (baseUrl && baseUrl !== '#') {
                iframe.src = baseUrl + '&theme=' + encodeURIComponent(initialTheme);
            }
            var initElemCnt = Number(iframe.getAttribute('data-elem-count') || 0);
            var latestEmbedBounds = null;
            function getCumulativeScrollTop(el) {
                var sum = window.pageYOffset || document.documentElement.scrollTop || 0;
                var cur = el ? el.parentElement : null;
                while (cur && cur !== document.documentElement) {
                    if (cur.scrollTop) sum += cur.scrollTop;
                    cur = cur.parentElement;
                }
                return sum;
            }
            function computeFillBottomHeight() {
                var cardEl = document.getElementById('childFlowDiagramCard');
                var iframeRect = iframe.getBoundingClientRect();
                var unscrolledTop = Math.max(120, iframeRect.top + getCumulativeScrollTop(iframe));
                var cardBottomPad = cardEl ? Math.max(18, Math.ceil(cardEl.getBoundingClientRect().bottom - iframeRect.bottom)) : 22;
                return Math.min(1100, Math.max(440, Math.floor(window.innerHeight - unscrolledTop - cardBottomPad - 12)));
            }
            function applyDiagramIframeHeight(bounds) {
                if (!document.getElementById('rcChildFlowIframe')) return;
                var rawH = bounds ? Number(bounds.height || 0) : 0;
                var rawW = bounds ? Number(bounds.width || 0) : 0;
                var nCnt = bounds && bounds.nodeCount != null ? Number(bounds.nodeCount) : initElemCnt;
                var elemCnt = Math.max(initElemCnt, nCnt);
                var fillBottomH = computeFillBottomHeight();
                var manyElements = (elemCnt >= 4) || (rawW > 760) || (rawH + 84 > 440);
                var desired;
                if (manyElements) {
                    desired = fillBottomH;
                } else if (rawH > 0) {
                    desired = Math.min(fillBottomH, Math.max(360, Math.ceil(rawH + 84)));
                } else {
                    desired = Math.min(fillBottomH, 420);
                }
                iframe.style.minHeight = '';
                iframe.style.height = desired + 'px';
            }
            if (initElemCnt >= 4) {
                applyDiagramIframeHeight(null);
            }
            if (window._rcChildFlowMsgHandler) window.removeEventListener('message', window._rcChildFlowMsgHandler);
            window._rcChildFlowMsgHandler = function(ev) {
                var d = ev && ev.data;
                if (!d || d.type !== 'hfbEmbedBounds') return;
                latestEmbedBounds = d;
                applyDiagramIframeHeight(d);
            };
            window.addEventListener('message', window._rcChildFlowMsgHandler);

            if (window._rcChildFlowResizeHandler) window.removeEventListener('resize', window._rcChildFlowResizeHandler);
            window._rcChildFlowResizeHandler = function() {
                if (latestEmbedBounds || initElemCnt >= 4) applyDiagramIframeHeight(latestEmbedBounds);
            };
            window.addEventListener('resize', window._rcChildFlowResizeHandler);
        }
    '''
}
