import { html } from "../../core/html.js";
import { formatDuration, formatTime } from "../../core/format.js";
import { Icon } from "../../ui/Icon.js";
import { KindIcon, Status } from "./CallParts.js";
import { calls, clearFilters, pin, totals } from "./calls.js";
import { KINDS } from "./kinds.js";

const LIST = "#/activity/list";

export function SummaryView() {
	const { calls: count, failed, kinds } = totals.value;
	// Waits last as long as the game makes them, so they say nothing about speed.
	const waits = kinds.wait ?? { calls: 0, durationMs: 0 };
	const timed = count - waits.calls;
	const spent = Object.values(kinds).reduce((sum, kind) => sum + kind.durationMs, 0) - waits.durationMs;
	const slowest = calls.value.reduce((slow, call) =>
		call.kind !== "wait" && call.durationMs > (slow?.durationMs ?? -1) ? call : slow, null);
	const lastMinute = calls.value.filter(call => call.endedAt > Date.now() - 60_000).length;

	return html`
		<div class="content summary">
			<${Fact} icon="circle-check" value=${`${(count - failed).toLocaleString()} done`} note=${`${lastMinute.toLocaleString()} calls in the last minute`} />
			<${Fact} icon="circle-alert" value=${`${failed.toLocaleString()} failed`} note=${failed ? "open the list to see why" : "nothing needs your attention"} />
			<${Fact} icon="gauge" value=${timed ? `${formatDuration(spent / timed)} on average` : "No timing yet"} note="without waits" />
			<${Fact} icon="timer" value=${slowest ? `${formatDuration(slowest.durationMs)} at most` : "No timing yet"} note=${slowest?.tool ?? "without waits"} />
			<${StatusOverview} done=${count - failed} failed=${failed} />
			<${RecentActivity} />
			<${TypesOfCalls} count=${count} kinds=${kinds} />
			<${BusiestTools} />
		</div>
	`;
}

function Fact({ icon, value, note }) {
	return html`
		<div class="tile fact">
			<span class="fact-icon"><${Icon} name=${icon} size=${20} /></span>
			<div><strong>${value}</strong><span>${note}</span></div>
		</div>
	`;
}

function Tile({ title, note, children }) {
	return html`<section class="tile"><h2>${title}</h2><p class="tile-note">${note}</p>${children}</section>`;
}

/** Shows the list, unfiltered so the chosen call is sure to be in it. */
function openCall(call) {
	clearFilters();
	pin(call);
}

function StatusOverview({ done, failed }) {
	const count = done + failed;
	return html`
		<${Tile} title="Status overview" note=${html`How the calls ended. <a href=${LIST}>View all calls</a>`}>
			<div class="donut">
				<div class="donut-ring">
					<svg viewBox="0 0 120 120" role="img" aria-label=${`${done} done, ${failed} failed`}>
						<circle class="donut-done" cx="60" cy="60" r="48" pathLength="100" />
						${failed > 0 && html`
							<circle class="donut-failed" cx="60" cy="60" r="48" pathLength="100" stroke-dasharray=${`${failed / count * 100} 100`} />
						`}
					</svg>
					<div class="donut-total"><strong>${count.toLocaleString()}</strong><span>${count === 1 ? "Call" : "Calls"}</span></div>
				</div>
				<ul>
					<li data-status="done">Done: ${done.toLocaleString()}</li>
					<li data-status="failed">Failed: ${failed.toLocaleString()}</li>
				</ul>
			</div>
		<//>
	`;
}

function RecentActivity() {
	return html`
		<${Tile} title="Recent activity" note="The latest calls on the server and in the client.">
			<ol class="feed">
				${calls.value.slice(0, 6).map(call => html`
					<li key=${call.key}>
						<${KindIcon} kind=${call.kind} />
						<a href=${LIST} onClick=${() => openCall(call)}>${call.label}</a>
						<span class="feed-tool">${call.tool}</span>
						<${Status} call=${call} />
						<time>${formatTime(call.endedAt)}</time>
					</li>
				`)}
			</ol>
		<//>
	`;
}

function TypesOfCalls({ count, kinds }) {
	return html`
		<${Tile} title="Types of calls" note="What the calls are spent on.">
			<table class="shares">
				<thead><tr><th>Type</th><th>Distribution</th></tr></thead>
				<tbody>
					${KINDS.map(kind => {
						const share = Math.round((kinds[kind.id]?.calls ?? 0) / count * 100);
						return html`
							<tr key=${kind.id}>
								<td><${KindIcon} kind=${kind.id} />${kind.title}</td>
								<td><div class="share"><span style=${{ width: `${share}%` }}></span><em>${share}%</em></div></td>
							</tr>
						`;
					})}
				</tbody>
			</table>
		<//>
	`;
}

function BusiestTools() {
	const tools = new Map();
	for (const call of calls.value) {
		const tool = tools.get(`${call.source.id}:${call.tool}`) ?? { name: call.tool, source: call.source, kind: call.kind, calls: 0, durationMs: 0 };
		tool.calls++;
		tool.durationMs += call.durationMs;
		tools.set(`${call.source.id}:${call.tool}`, tool);
	}
	const busiest = [...tools.values()].sort((a, b) => b.calls - a.calls || b.durationMs - a.durationMs).slice(0, 5);
	return html`
		<${Tile} title="Busiest tools" note="Most used among the calls in the list.">
			<table class="shares">
				<thead><tr><th>Tool</th><th class="number">Source</th><th class="number">Calls</th><th class="number">Average</th></tr></thead>
				<tbody>
					${busiest.map(tool => html`
						<tr key=${`${tool.source.id}:${tool.name}`}>
							<td><${KindIcon} kind=${tool.kind} />${tool.name}</td>
							<td class="number">${tool.source.title}</td>
							<td class="number">${tool.calls}</td>
							<td class="number">${formatDuration(tool.durationMs / tool.calls)}</td>
						</tr>
					`)}
				</tbody>
			</table>
		<//>
	`;
}
