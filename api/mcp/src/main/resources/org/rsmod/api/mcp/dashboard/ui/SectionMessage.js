import { html } from "../core/html.js";
import { Icon } from "./Icon.js";

/** Tones: "danger", "warning" or "neutral". */
export function SectionMessage({ icon = "circle-alert", tone = "danger", title, children }) {
	return html`
		<div class="section-message" data-tone=${tone}>
			<${Icon} name=${icon} />
			<div><strong>${title}</strong>${children && html`<div class="section-message-text">${children}</div>`}</div>
		</div>
	`;
}
