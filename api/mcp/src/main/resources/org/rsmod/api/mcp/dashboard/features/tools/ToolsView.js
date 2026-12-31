import { useLayoutEffect, useRef } from "preact/hooks";
import { html } from "../../core/html.js";
import { plural } from "../../core/format.js";
import { sources } from "../../core/sources.js";
import { Button } from "../../ui/Button.js";
import { Highlight } from "../../ui/Highlight.js";
import { Menu } from "../../ui/Menu.js";
import { Search } from "../../ui/Search.js";
import { KindIcon } from "../activity/CallParts.js";
import { KINDS } from "../activity/kinds.js";
import { ToolDetails } from "./ToolDetails.js";
import { currentTool, linkToTool, onlyKind, onlySource, search, searchWords, visibleTools } from "./tools.js";

const SOURCES = [{ id: null, title: "Server and client" }, ...sources];
const TYPES = [
	{ id: null, title: "All types" },
	...KINDS.map(({ id, title }) => ({ id, title, before: html`<${KindIcon} kind=${id} />` })),
];

export function ToolsView() {
	const tool = currentTool.value;
	const count = visibleTools.value.length;
	const clearFilters = () => {
		search.value = "";
		onlySource.value = null;
		onlyKind.value = null;
	};
	return html`
		<div class="filters">
			<${Menu} label="Source" options=${SOURCES} value=${onlySource.value} onChange=${id => { onlySource.value = id; }} />
			<${Menu} label="Type" options=${TYPES} value=${onlyKind.value} onChange=${id => { onlyKind.value = id; }} />
			${(search.value || onlySource.value || onlyKind.value) && html`<${Button} variant="subtle" onClick=${clearFilters}>Clear filters<//>`}
			<span class="filters-count">${plural(count, "tool")}</span>
		</div>
		<div class="split">
			<div class="tool-list">
				<${Search} label="Search name or description" value=${search} onEnter=${openFirst} />
				${count ? html`<${ToolCards} current=${tool} />` : html`
					<div class="no-match"><h2>No tools match</h2><p>Try a different search or clear the filters.</p></div>
				`}
			</div>
			<section class="split-details" aria-label="Tool">
				${tool && html`<${ToolDetails} key=${tool.key} tool=${tool} />`}
			</section>
		</div>
	`;
}

function openFirst() {
	const [first] = visibleTools.value;
	if (first) location.hash = linkToTool(first);
}

function ToolCards({ current }) {
	const list = useRef(null);
	useLayoutEffect(() => {
		list.current.querySelector("[aria-current]")?.scrollIntoView({ block: "nearest" });
	}, [current]);
	return html`
		<ol class="cards" ref=${list} aria-label="Tools">
			${visibleTools.value.map(tool => html`
				<li key=${tool.key}>
					<a class="card" href=${linkToTool(tool)} aria-current=${tool === current ? "true" : null}>
						<span class="card-title"><${Highlight} text=${tool.name} words=${searchWords.value} /></span>
						<span class="card-args"><${Highlight} text=${tool.description} words=${searchWords.value} excerpt /></span>
						<span class="card-meta"><${KindIcon} kind=${tool.kind} /><span class="call-label">${tool.source.title}</span>${describeFields(tool.fields)}</span>
					</a>
				</li>
			`)}
		</ol>
	`;
}

function describeFields(fields) {
	const required = fields.filter(field => field.required).length;
	if (!fields.length) return "No fields";
	return required ? `${plural(fields.length, "field")}, ${required} required` : plural(fields.length, "field");
}
