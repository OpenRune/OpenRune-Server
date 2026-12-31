import { html } from "../core/html.js";

/** A status label. Tones: "neutral", "information", "success", "danger", "warning". */
export function Lozenge({ tone = "neutral", children }) {
	return html`<span class="lozenge" data-tone=${tone}>${children}</span>`;
}
