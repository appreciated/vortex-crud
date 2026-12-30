// The editor canvas lives in a separate document and needs the host's color scheme and Aura tokens.
class VortexEditorTheme extends HTMLElement {
    connectedCallback() {
        this.hidden = true;
        this.host = this.closest("vaadin-huge-rte");
        if (!this.host) return;
        this.preferences = window.matchMedia("(prefers-color-scheme: dark)");
        this.update = () => {
            if (this._updating) return;
            this._updating = true;
            try {
                const frame = this.host.querySelector(".tox-edit-area iframe");
                if (frame !== this.frame) {
                    this.frame?.removeEventListener("load", this.update);
                    this.frame = frame;
                    frame?.addEventListener("load", this.update);
                }
                const canvas = frame?.contentDocument?.documentElement;
                if (!canvas) return;
                const hostStyle = getComputedStyle(this.host);
                const inherited = hostStyle.colorScheme;
                const page = document.querySelector("meta[name='color-scheme']")?.content;
                const scheme = this.host.closest("[theme~='dark']") || inherited === "dark" || page === "dark"
                    || (inherited !== "light" && page !== "light" && this.preferences.matches);
                canvas.style.colorScheme = scheme ? "dark" : "light";

                // Sync resolved Vaadin Aura input surface, ink, accent, and font into the editor and iframe.
                const sampleInput = document.querySelector("vaadin-text-field, vaadin-email-field, vaadin-number-field, vaadin-select, vaadin-combo-box");
                const inputPart = sampleInput?.shadowRoot?.querySelector("[part='input-field']");
                const probe = document.createElement("div");
                probe.style.cssText = "position:fixed;visibility:hidden;pointer-events:none;"
                    + "background:var(--vaadin-background-color,var(--lumo-base-color));"
                    + "color:var(--vaadin-text-color,var(--lumo-body-text-color));"
                    + "border-color:var(--aura-accent-text-color,var(--lumo-primary-text-color));"
                    + "font-family:var(--vaadin-font-family,var(--lumo-font-family,inherit));";
                this.host.appendChild(probe);
                const resolved = getComputedStyle(probe);
                const pageBg = resolved.backgroundColor;
                const inputStyle = inputPart ? getComputedStyle(inputPart) : null;
                const inputBg = inputStyle?.backgroundColor;
                const inputBorder = inputStyle?.borderTopColor;
                const fg = resolved.color;
                const accent = resolved.borderTopColor;
                const font = resolved.fontFamily;
                probe.remove();

                const surface = (inputBg && inputBg !== "rgba(0, 0, 0, 0)" && inputBg !== "transparent") ? inputBg : pageBg;
                if (surface && surface !== "rgba(0, 0, 0, 0)" && surface !== "transparent") {
                    this.host.style.setProperty("--editor-base", surface);
                }
                if (inputBorder && inputBorder !== "rgba(0, 0, 0, 0)" && inputBorder !== "transparent") {
                    this.host.style.setProperty("--editor-line", inputBorder);
                }
                if (fg) {
                    canvas.style.setProperty("--editor-ink", fg);
                }
                if (accent) {
                    canvas.style.setProperty("--editor-accent", accent);
                }
                if (font) {
                    canvas.style.fontFamily = font;
                }
            } finally {
                this.observer?.takeRecords();
                this._updating = false;
            }
        };
        this.observer = new MutationObserver(this.update);
        this.observer.observe(this.host, {childList: true, subtree: true});
        this.observer.observe(document.documentElement, {attributes: true});
        this.observer.observe(document.body, {attributes: true});
        this.observer.observe(document.head, {attributes: true, subtree: true, childList: true});
        this.preferences.addEventListener("change", this.update);
        this.update();
    }

    disconnectedCallback() {
        this.observer?.disconnect();
        this.frame?.removeEventListener("load", this.update);
        this.preferences?.removeEventListener("change", this.update);
        this.frame = null;
    }
}

customElements.define("vortex-editor-theme", VortexEditorTheme);
