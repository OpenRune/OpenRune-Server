import { useRef } from "preact/hooks";
import { html } from "../../core/html.js";
import { formatDuration, formatTime, plural, summarize } from "../../core/format.js";
import { sources } from "../../core/sources.js";
import { Button } from "../../ui/Button.js";
import { ErrorBoundary } from "../../ui/ErrorBoundary.js";
import { Lozenge } from "../../ui/Lozenge.js";
import { Menu } from "../../ui/Menu.js";
import { CallDetails } from "./CallDetails.js";
import { KindIcon, Status } from "./CallParts.js";
import {
	clearFilters, currentCall, missed, onlyFailed, onlyKind, onlySource, pin, search, totals, visibleCalls,
} from "./calls.js";
import { KINDS } from "./kinds.js";

const STEPS = { ArrowDown: 1, ArrowUp: -1 };
/** Long enough to see where a new call landed, short enough not to replay when filters change. */
const FRESH_MS = 700;

export function ListView() {
	const call = currentCall.value;
	return html`
		<${Filters} />
		<div class="split">
			<${Cards} />
			<section class="split-details" aria-label="Call details">
				${call && html`
					<${ErrorBoundary} key=${call.key} message="This call can't be displayed">
						<${CallDetails} call=${call} />
					<//>
				`}
			</section>
		</div>
	`;
}

const SOURCES = [{ id: null, title: "Server and client" }, ...sources];
const TYPES = [
	{ id: null, title: "All types" },
	...KINDS.map(({ id, title }) => ({ id, title, before: html`<${KindIcon} kind=${id} />` })),
];

function Filters() {
	const isFiltered = Boolean(search.value || onlySource.value || onlyKind.value || onlyFailed.value);
	return html`
		<div class="filters">
			<${Menu} label="Source" options=${SOURCES} value=${onlySource.value} onChange=${id => { onlySource.value = id; }} />
			<${Menu} label="Type" options=${TYPES} value=${onlyKind.value} onChange=${id => { onlyKind.value = id; }} />
			<${Button} aria-pressed=${onlyFailed.value} onClick=${() => { onlyFailed.value = !onlyFailed.value; }}>
				Failed only <span class="badge">${totals.value.failed.toLocaleString()}</span>
			<//>
			${isFiltered && html`<${Button} variant="subtle" onClick=${clearFilters}>Clear filters<//>`}
			<span class="filters-count">
				${missed.value > 0 && html`
					<span title="Server and client each keep their last 100 calls. These were gone before this page could fetch them.">
						<${Lozenge} tone="warning">${plural(missed.value, "call")} missed<//>
					</span>
				`}
				${plural(visibleCalls.value.length, "call")}
			</span>
		</div>
	`;
}

function Cards() {
	const list = useRef(null);
	const visible = visibleCalls.value;
	const current = currentCall.value;

	if (!visible.length) {
		return html`<div class="no-match"><h2>No calls match</h2><p>Try a different search or clear the filters.</p></div>`;
	}

	const moveWithArrows = event => {
		const next = STEPS[event.key] && visible[visible.indexOf(current) + STEPS[event.key]];
		if (!next) return;
		event.preventDefault();
		pin(next);
		list.current.querySelector(`[data-key="${next.key}"]`).focus();
	};

	return html`
		<ol class="cards" ref=${list} aria-label="Calls, newest first" onKeyDown=${moveWithArrows}>
			${visible.map(call => html`
				<li key=${call.key}>
					<button type="button" class="card" data-key=${call.key}
						data-fresh=${Date.now() - call.receivedAt < FRESH_MS || null}
						aria-current=${call === current || null} onClick=${() => pin(call)}>
						<span class="card-title">${call.tool}</span>
						<span class="card-args">${summarize(call.args) || "No arguments"}</span>
						<span class="card-meta">
							<${KindIcon} kind=${call.kind} />
							<span class="call-label">${call.label}</span>
							<span>${formatTime(call.endedAt)}</span>
							<span class="card-end">${call.failed && html`<${Status} call=${call} />`}${formatDuration(call.durationMs)}</span>
						</span>
					</button>
				</li>
			`)}
		</ol>
	`;
}
