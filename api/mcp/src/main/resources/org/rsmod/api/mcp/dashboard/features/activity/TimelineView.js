import { useEffect, useRef } from "preact/hooks";
import { useComputed, useSignal } from "@preact/signals";
import { html } from "../../core/html.js";
import { TICK_MS, formatDuration, formatTime } from "../../core/format.js";
import { ErrorBoundary } from "../../ui/ErrorBoundary.js";
import { Icon } from "../../ui/Icon.js";
import { CallDetails } from "./CallDetails.js";
import { KindIcon, Status } from "./CallParts.js";
import { calls, currentCall, followNewest, isPinned, pin, visibleCalls } from "./calls.js";
import { KINDS } from "./kinds.js";

const WINDOW_MS = 64_000;
/** Room right of "now", so the newest bars and their labels are not cut off. */
const AHEAD_MS = 4_000;
/** Once the AI goes quiet the view stops here instead of scrolling the last calls away. */
const IDLE_MS = 6_000;
const MARKS_S = [60, 45, 30, 15, 0];

const nextTick = ms => Math.ceil(ms / TICK_MS) * TICK_MS;
const percent = ms => `${ms / WINDOW_MS * 100}%`;

/** The last minute as a plan: one group per type, one row per call. */
export function TimelineView() {
	const clock = useSignal(nextTick(Date.now()));
	const closed = useSignal(new Set());
	useEffect(() => {
		const timer = setInterval(() => { clock.value = nextTick(Date.now()); }, TICK_MS);
		return () => clearInterval(timer);
	}, []);
	const now = useComputed(() => Math.min(clock.value, nextTick(calls.value[0]?.endedAt ?? 0) + IDLE_MS)).value;
	const start = now + AHEAD_MS - WINDOW_MS;
	// Bars keep a fixed place and the whole track slides, which the browser can animate cheaply.
	const origin = useRef(start).current;
	const track = { transform: `translateX(${percent(origin - start)})` };

	const recent = visibleCalls.value.filter(call => call.endedAt > start);
	const isLive = now === clock.value;

	const toggle = id => {
		const next = new Set(closed.value);
		if (!next.delete(id)) next.add(id);
		closed.value = next;
	};

	return html`
		<div class="timeline-layout">
			<div class="timeline" role="table" aria-label="Calls of the last minute">
				<div class="timeline-row timeline-head" role="row">
					<div role="columnheader">Calls</div>
					<div class="timeline-scale" role="columnheader">
						${MARKS_S.map(seconds => html`
							<span style=${{ left: percent(now - seconds * 1000 - start) }}>
								${seconds ? `${seconds} s ago` : isLive ? "Now" : formatTime(now)}
							</span>
						`)}
					</div>
				</div>
				${KINDS.map(kind => {
					const own = recent.filter(call => call.kind === kind.id);
					const isOpen = !closed.value.has(kind.id);
					return html`
						<div key=${kind.id} class="timeline-row timeline-group" role="row">
							<div role="cell">
								<button type="button" class="timeline-toggle" aria-expanded=${isOpen} onClick=${() => toggle(kind.id)}>
									<${Icon} name=${isOpen ? "chevron-down" : "chevron-right"} />
									<${KindIcon} kind=${kind.id} />${kind.title}<span class="badge">${own.length}</span>
								</button>
							</div>
							<div class="timeline-plot" role="cell">
								<div class="timeline-track" style=${track}>
									${own.map(call => html`<${Bar} key=${call.key} call=${call} origin=${origin} />`)}
								</div>
							</div>
						</div>
						${isOpen && own.map(call => html`
							<div key=${call.key} class="timeline-row" role="row" data-current=${isPinned.value && call === currentCall.value || null}>
								<div role="cell">
									<button type="button" class="timeline-call" onClick=${() => pin(call)}>
										<span class="call-label">${call.label}</span><span class="timeline-tool">${call.tool}</span>
										${call.failed && html`<${Status} call=${call} />`}
									</button>
								</div>
								<div class="timeline-plot" role="cell">
									<div class="timeline-track" style=${track}>
										<${Bar} call=${call} origin=${origin} label=${formatDuration(call.durationMs)} />
									</div>
								</div>
							</div>
						`)}
					`;
				})}
				${isLive && html`<div class="timeline-now" style=${{ "--at": percent(now - start) }}></div>`}
			</div>
			${isPinned.value && html`
				<aside class="timeline-details" aria-label="Call details">
					<${ErrorBoundary} key=${currentCall.value.key} message="This call can't be displayed">
						<${CallDetails} call=${currentCall.value} onClose=${followNewest} />
					<//>
				</aside>
			`}
		</div>
	`;
}

function Bar({ call, origin, label }) {
	return html`
		<div class="bar" data-kind=${call.kind} data-failed=${call.failed || null}
			title=${`${call.label} ${call.tool}, ${formatDuration(call.durationMs)}${call.failed ? ", failed" : ""}`}
			style=${{ left: percent(call.startedAt - origin), width: percent(call.durationMs) }} onClick=${() => pin(call)}>
			${label && html`<span>${label}</span>`}
		</div>
	`;
}
