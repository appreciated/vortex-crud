// The editor canvas lives in a separate document and needs the host's color scheme.
class VortexEditorTheme extends HTMLElement {
    connectedCallback() {
        this.hidden = true;
        this.host = this.closest("vaadin-huge-rte");
        if (!this.host) return;
        this.preferences = window.matchMedia("(prefers-color-scheme: dark)");
        this.update = () => {
            const frame = this.host.querySelector(".tox-edit-area iframe");
            if (frame !== this.frame) {
                this.frame?.removeEventListener("load", this.update);
                this.frame = frame;
                frame?.addEventListener("load", this.update);
            }
            const canvas = frame?.contentDocument?.documentElement;
            if (!canvas) return;
            const inherited = getComputedStyle(this.host).colorScheme;
            const page = document.querySelector("meta[name='color-scheme']")?.content;
            const scheme = this.host.closest("[theme~='dark']") || inherited === "dark" || page === "dark"
                || (inherited !== "light" && page !== "light" && this.preferences.matches);
            canvas.style.colorScheme = scheme ? "dark" : "light";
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
