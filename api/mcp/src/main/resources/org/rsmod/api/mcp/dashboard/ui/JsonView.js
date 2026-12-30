import { useState } from "preact/hooks";
import { html } from "../core/html.js";
import { summarize } from "../core/format.js";
import { Button } from "./Button.js";
import { Icon } from "./Icon.js";

const PAGE = 100;
const isBranch = value => value !== null && typeof value === "object" && Object.keys(value).length > 0;
const isShortList = value => Array.isArray(value) && value.length <= 8 && !value.some(isBranch);

/** A collapsible tree. Children are built when opened, so large results stay cheap. */
export function JsonView({ value }) {
	return html`<div class="json"><${Node} value=${value} open=${true} /></div>`;
}

function Node({ name, value, open }) {
	if (isBranch(value) && !isShortList(value)) {
		return html`<${Branch} name=${name} value=${value} open=${open} />`;
	}
	return html`<div class="json-row"><${Name} name=${name} /><${Leaf} value=${value} /></div>`;
}

function Name({ name }) {
	return name === undefined ? null : html`<span class="json-name">${name}</span>`;
}

function Leaf({ value }) {
	if (Array.isArray(value) && value.length) {
		return html`<span class="json-list">${value.map(item => html`<${Leaf} value=${item} />`)}</span>`;
	}
	if (value !== null && typeof value === "object") {
		return html`<span class="json-value" data-type="null">${Array.isArray(value) ? "empty list" : "empty"}</span>`;
	}
	return html`<span class="json-value" data-type=${value === null ? "null" : typeof value}>${String(value)}</span>`;
}

function Branch({ name, value, open: initiallyOpen }) {
	const [open, setOpen] = useState(initiallyOpen);
	const [limit, setLimit] = useState(PAGE);
	const keys = Object.keys(value);
	const hidden = keys.length - limit;
	const isRoot = name === undefined;

	return html`
		<div>
			${!isRoot && html`
				<button type="button" class="json-row json-toggle" aria-expanded=${open} onClick=${() => setOpen(!open)}>
					<${Icon} name=${open ? "chevron-down" : "chevron-right"} size=${14} />
					<${Name} name=${name} />
					<span class="json-preview">${open ? "" : summarize(value)}</span>
				</button>
			`}
			${open && html`
				<div class=${isRoot ? null : "json-children"}>
					${keys.slice(0, limit).map(key => html`
						<${Node} key=${key} name=${key} value=${value[key]} open=${keys.length === 1} />
					`)}
					${hidden > 0 && html`
						<${Button} onClick=${() => setLimit(limit + PAGE)}>
							Show ${Math.min(hidden, PAGE)} more of ${hidden}
						<//>
					`}
				</div>
			`}
		</div>
	`;
}
