import { html } from "../../core/html.js";
import { formatDuration, formatTicks, formatTime } from "../../core/format.js";
import { Button } from "../../ui/Button.js";
import { JsonView } from "../../ui/JsonView.js";
import { findTool, openTool } from "../tools/tools.js";
import { CallOutput, Section } from "./CallOutput.js";
import { KindIcon, Status } from "./CallParts.js";
import { followNewest, isPinned } from "./calls.js";
import { KINDS } from "./kinds.js";

/** Pass onClose where the details sit in a panel of their own. */
export function CallDetails({ call, onClose }) {
	const hasArgs = Object.keys(call.args).length > 0;
	return html`
		<article class="issue">
			<header class="issue-header">
				<${KindIcon} kind=${call.kind} /><span class="call-label">${call.label}</span>
				<span class="issue-actions">
					${findTool(call.source, call.tool) && html`
						<${Button} variant="subtle" icon="rotate-cw" onClick=${() => openTool(call.source, call.tool, call.args)}>Run again<//>
					`}
					${onClose
						? html`<${Button} variant="subtle" icon="x" aria-label="Close details" onClick=${onClose} />`
						: isPinned.value
							? html`<${Button} variant="subtle" icon="arrow-up-to-line" onClick=${followNewest}>Go to newest<//>`
							: html`<span class="following">Following the newest call</span>`}
				</span>
			</header>
			<h2>${call.tool}</h2>
			<div class="issue-columns">
				<div class="issue-main">
					<${Section} title="Arguments" copy=${hasArgs && JSON.stringify(call.args, null, 2)}>
						${hasArgs ? html`<${JsonView} value=${call.args} />` : html`<p class="none">None</p>`}
					<//>
					<${CallOutput} call=${call} />
				</div>
				<aside class="fields" aria-label="Details">
					<h3>Details</h3>
					<dl>
						<dt>Status</dt><dd><${Status} call=${call} /></dd>
						<dt>Source</dt><dd>${call.source.title}</dd>
						<dt>Type</dt><dd><${KindIcon} kind=${call.kind} />${KINDS.find(({ id }) => id === call.kind).single}</dd>
						<dt>Run by</dt><dd>${call.fromDashboard ? "You" : "Your AI"}</dd>
						<dt>Duration</dt><dd>${formatDuration(call.durationMs)}</dd>
						<dt>Game ticks</dt><dd>${formatTicks(call.durationMs)}</dd>
						<dt>Started</dt><dd>${formatTime(call.startedAt)}</dd>
						<dt>Finished</dt><dd>${formatTime(call.endedAt)}</dd>
					</dl>
				</aside>
			</div>
		</article>
	`;
}
