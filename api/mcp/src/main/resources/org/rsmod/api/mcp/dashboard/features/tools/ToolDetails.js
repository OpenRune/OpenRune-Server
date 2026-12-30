import { useLayoutEffect, useRef, useState } from "preact/hooks";
import { html } from "../../core/html.js";
import { formatDuration, formatTime } from "../../core/format.js";
import { client } from "../../core/sources.js";
import { Button } from "../../ui/Button.js";
import { Lozenge } from "../../ui/Lozenge.js";
import { SectionMessage } from "../../ui/SectionMessage.js";
import { CallOutput } from "../activity/CallOutput.js";
import { KindIcon, Status } from "../activity/CallParts.js";
import { calls, clearFilters, pin } from "../activity/calls.js";
import { KINDS } from "../activity/kinds.js";
import { fieldsFor } from "./choices.js";
import { Field } from "./Field.js";
import { readDraft } from "./fields.js";
import { draftOf, run, runTool, setDraft, stopRun } from "./tools.js";

/** Up to this many optional fields are simply shown, more are folded away. */
const FEW_FIELDS = 6;

export function ToolDetails({ tool }) {
	const kind = KINDS.find(({ id }) => id === tool.kind);
	const ownRun = run.value?.tool === tool.key ? run.value : null;
	return html`
		<article class="issue">
			<header class="issue-header"><${KindIcon} kind=${tool.kind} /><span class="call-label">${tool.source.title}, ${kind.single.toLowerCase()}</span></header>
			<h2>${tool.name}</h2>
			<div class="issue-columns">
				<div class="issue-main">
					<p class="tool-description">${tool.description}</p>
					<${Form} tool=${tool} isRunning=${ownRun?.state === "running"} />
					${ownRun && html`<${Outcome} tool=${tool} run=${ownRun} />`}
				</div>
				<${RecentCalls} tool=${tool} />
			</div>
		</article>
	`;
}

function Form({ tool, isRunning }) {
	const form = useRef(null);
	const [errors, setErrors] = useState({});
	const [showAll, setShowAll] = useState(false);
	const draft = draftOf(tool);

	const fields = fieldsFor(tool, draft);
	const optional = fields.filter(field => !field.required);
	const isFolded = !showAll && optional.length > FEW_FIELDS;
	const shown = isFolded ? fields.filter(field => field.required || draft[field.name]) : fields;
	const hidden = fields.length - shown.length;

	useLayoutEffect(() => {
		form.current.querySelector("[aria-invalid=true]")?.focus();
	}, [errors]);

	const change = values => {
		setDraft(tool, { ...draftOf(tool), ...values });
		if (Object.keys(values).some(name => errors[name])) {
			setErrors(Object.fromEntries(Object.entries(errors).filter(([name]) => !(name in values))));
		}
	};
	/** A choice can answer several fields at once, such as an object and the tile it stands on. */
	const fill = values => {
		const known = Object.entries(values).filter(([name, value]) => value !== undefined && fields.some(field => field.name === name));
		change(Object.fromEntries(known.map(([name, value]) => [name, String(value)])));
	};
	const submit = event => {
		event.preventDefault();
		if (isRunning) return;
		const { args, errors: found } = readDraft(fields, draft);
		setErrors(found);
		if (!Object.keys(found).length) runTool(tool, args);
	};
	const reset = () => {
		setDraft(tool, {});
		setErrors({});
	};

	return html`
		<form ref=${form} class="tool-form" noValidate onSubmit=${submit}>
			${shown.length > 0 && html`
				<div class="tool-fields">
					${shown.map(field => html`
						<${Field} key=${field.name} tool=${tool} field=${field} draft=${draft} error=${errors[field.name]}
							onChange=${text => change({ [field.name]: text })} onFill=${fill} />
					`)}
				</div>
			`}
			${hidden > 0 && html`
				<${Button} variant="subtle" icon="chevron-right" onClick=${() => setShowAll(true)}>
					Show ${hidden} optional fields
				<//>
			`}
			<div class="tool-actions">
				${isRunning && tool.source === client
					? html`<${Button} icon="square" onClick=${() => stopRun(tool)}>Stop<//>`
					: html`<${Button} variant="primary" icon="play" type="submit" disabled=${isRunning}>Run<//>`}
				${Object.values(draft).some(Boolean) && html`<${Button} variant="subtle" onClick=${reset}>Clear fields<//>`}
				${isRunning && html`<${Lozenge} tone="information">Running<//>`}
			</div>
		</form>
	`;
}

function Outcome({ tool, run: { state, args, runningTool, ...outcome } }) {
	if (state === "running") return null;
	if (state === "busy") {
		return html`
			<${SectionMessage} icon="triangle-alert" tone="warning" title=${`Not started, ${runningTool} is still running`}>
				The client runs one call at a time. Starting this one stops the other, which may belong to your AI.
				<div class="tool-actions">
					<${Button} onClick=${() => runTool(tool, args, { force: true })}>Run anyway<//>
				</div>
			<//>
		`;
	}
	return html`
		<div class="tool-outcome" role="status">
			<${Status} call=${outcome} />
			Took ${formatDuration(outcome.durationMs)}, finished at ${formatTime(outcome.endedAt)}
		</div>
		<${CallOutput} call=${{ ...outcome, tool: tool.name }} />
	`;
}

function RecentCalls({ tool }) {
	const recent = calls.value.filter(call => call.source === tool.source && call.tool === tool.name).slice(0, 5);
	const open = call => {
		clearFilters();
		pin(call);
	};
	return html`
		<aside class="fields" aria-label="Recent calls">
			<h3>Recent calls</h3>
			${recent.length ? html`
				<ol class="recent-calls">
					${recent.map(call => html`
						<li key=${call.key}>
							<a href="#/activity/list" onClick=${() => open(call)}>${call.label}</a>
							<span>${call.fromDashboard ? "You" : "Your AI"}</span>
							<${Status} call=${call} />
						</li>
					`)}
				</ol>
			` : html`<p class="none">Not called yet.</p>`}
		</aside>
	`;
}
