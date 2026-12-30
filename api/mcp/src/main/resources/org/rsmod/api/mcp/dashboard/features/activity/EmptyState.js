import { html } from "../../core/html.js";
import { CopyButton } from "../../ui/CopyButton.js";
import { Icon } from "../../ui/Icon.js";
import { calls, held, paused } from "./calls.js";

/** Every view of the activity log starts out empty in the same way. */
export const whenFilled = View => () => calls.value.length ? html`<${View} />` : html`<${EmptyState} />`;

function EmptyState() {
	if (paused.value) {
		return html`
			<${Frame} icon="pause" title="Activity is paused">
				<p>${held.value.length ? "New calls are waiting. Resume to see them." : "New calls are collected until you resume."}</p>
			<//>
		`;
	}
	const command = `claude mcp add --transport http openrune-server ${location.origin}/mcp`;
	return html`
		<${Frame} icon="activity" title="Waiting for the first call">
			<p>Everything your AI does on the server or in a running client shows up here. To connect Claude Code to the server, run this once:</p>
			<div class="empty-command"><code>${command}</code><${CopyButton} text=${command} /></div>
		<//>
	`;
}

function Frame({ icon, title, children }) {
	return html`
		<section class="empty">
			<span class="empty-icon"><${Icon} name=${icon} size=${32} /></span>
			<h2>${title}</h2>
			${children}
		</section>
	`;
}
