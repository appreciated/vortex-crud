import embed from "vega-embed";

class DemoVegaChart extends HTMLElement {
    static observedAttributes = ["spec"];

    connectedCallback() {
        this.requestRender();
        this.theme = new MutationObserver(() => this.requestRender());
        this.theme.observe(document.documentElement, { attributes: true });
        this.theme.observe(document.body, { attributes: true });
        this.theme.observe(document.head, { attributes: true, childList: true, subtree: true });
        this.resize = new ResizeObserver(() => {
            if (this.result && this.width !== this.clientWidth) {
                this.width = this.clientWidth;
                this.result.view.resize().runAsync();
            }
        });
        this.resize.observe(this);
    }

    attributeChangedCallback() {
        if (this.isConnected) this.requestRender();
    }

    requestRender() {
        cancelAnimationFrame(this.frame);
        this.frame = requestAnimationFrame(() => this.render());
    }

    async render() {
        const source = this.getAttribute("spec");
        if (!source || !this.isConnected) return;
        const style = getComputedStyle(this);
        const ink = style.color;
        if (source === this.source && ink === this.ink && this.result) return;
        this.source = source;
        this.ink = ink;
        const token = this.token = Symbol();
        this.result?.finalize();
        this.result = null;
        const target = document.createElement("div");
        this.replaceChildren(target);
        try {
            const result = await embed(target, JSON.parse(source), {
                mode: "vega-lite",
                renderer: "svg",
                actions: false,
                config: {
                    background: "transparent",
                    view: { stroke: null },
                    font: style.fontFamily,
                    axis: {
                        domain: false, ticks: false, labelColor: ink, titleColor: ink,
                        gridColor: "rgba(130, 140, 155, .22)", labelPadding: 8, labelFontSize: 12
                    },
                    legend: { labelColor: ink, titleColor: ink }
                }
            });
            if (this.token !== token || !this.isConnected) result.finalize();
            else this.result = result;
        } catch (error) {
            if (this.token === token) {
                target.textContent = "The chart could not be displayed.";
                console.error(error);
            }
        }
    }

    disconnectedCallback() {
        cancelAnimationFrame(this.frame);
        this.token = null;
        this.theme?.disconnect();
        this.resize?.disconnect();
        this.result?.finalize();
        this.result = null;
    }
}

customElements.define("demo-vega-chart", DemoVegaChart);
