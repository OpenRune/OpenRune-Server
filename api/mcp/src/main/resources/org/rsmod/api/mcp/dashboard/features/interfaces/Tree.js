import { useLayoutEffect, useRef } from "preact/hooks";
import { signal } from "@preact/signals";
import { html } from "../../core/html.js";
import { Icon } from "../../ui/Icon.js";
import { Lozenge } from "../../ui/Lozenge.js";
import { current, currentId, edits, linkTo, listedInterfaces, search, selected, showHidden } from "./inspector.js";
import { pathTo, typeOf } from "./widgets.js";

/** Nodes opened or closed by hand, by "interface:component". Others follow isOpenByDefault. */
const toggled = signal({});

/** Runtime children are often hundreds of slots, so they wait to be asked for. */
const isOpenByDefault = node => !node.children.some(child => child.isDynamic);

export function Tree() {
	const list = useRef(null);
	const node = selected.value;
	useLayoutEffect(() => {
		list.current.querySelector("[aria-current=true]")?.scrollIntoView({ block: "nearest" });
	}, [node?.key, currentId.value]);

	return html`
		<nav class="tree" ref=${list} aria-label="Open interfaces">
			${listedInterfaces.value.map(({ id, name }) => {
				const isCurrent = id === currentId.value;
				return html`
					<div key=${id}>
						<a class="tree-row tree-interface" href=${linkTo(id)} aria-expanded=${isCurrent}
							aria-current=${isCurrent && !node ? "true" : null}>
							<${Icon} name=${isCurrent ? "chevron-down" : "chevron-right"} size=${14} />
							<span class="tree-name">${name}</span><span class="tree-id">${id}</span>
						</a>
						${isCurrent && current.value && html`<${Components} tree=${current.value.tree} />`}
					</div>
				`;
			})}
		</nav>
	`;
}

function Components({ tree }) {
	const words = search.value.toLowerCase().split(/\s+/).filter(Boolean);
	if (words.length) {
		const found = [...tree.nodes.values()].filter(node =>
			isListed(node) && words.every(word => `${node.name} ${node.key} ${node.widget.text ?? ""}`.toLowerCase().includes(word)));
		return found.length
			? found.slice(0, 200).map(node => html`<${Row} key=${node.key} node=${node} depth=${1} />`)
			: html`<p class="tree-empty">No component matches.</p>`;
	}
	const onPath = new Set(selected.value ? pathTo(selected.value) : []);
	return tree.roots.map(node => html`<${Branch} key=${node.key} node=${node} depth=${1} onPath=${onPath} />`);
}

const isListed = node => showHidden.value || !node.widget.hidden || node === selected.value;

function Branch({ node, depth, onPath }) {
	if (!isListed(node) && !onPath.has(node)) return null;
	const children = node.children.filter(child => isListed(child) || onPath.has(child));
	const id = `${currentId.value}:${node.key}`;
	const isOpen = toggled.value[id] ?? (isOpenByDefault(node) || onPath.has(node));
	return html`
		<${Row} node=${node} depth=${depth} isOpen=${children.length ? isOpen : null}
			onToggle=${() => { toggled.value = { ...toggled.value, [id]: !isOpen }; }} />
		${isOpen && children.map(child => html`<${Branch} key=${child.key} node=${child} depth=${depth + 1} onPath=${onPath} />`)}
	`;
}

function Row({ node, depth, isOpen = null, onToggle }) {
	const { widget, name, key } = node;
	const type = typeOf(widget);
	return html`
		<div class="tree-row" style=${{ "--depth": depth }} aria-current=${node === selected.value ? "true" : null}
			data-hidden=${widget.hidden || null}>
			${isOpen === null ? html`<span class="tree-space"></span>` : html`
				<button type="button" class="tree-toggle" aria-expanded=${isOpen} aria-label=${`Children of ${name}`} onClick=${onToggle}>
					<${Icon} name=${isOpen ? "chevron-down" : "chevron-right"} size=${14} />
				</button>
			`}
			<a href=${linkTo(currentId.value, key)}>
				<${Icon} name=${type.icon} size=${14} label=${type.title} />
				<span class="tree-name">${name}</span>
				${widget.text && html`<span class="tree-text">${plainText(widget.text)}</span>`}
				${edits.value[`${currentId.value}:${key}`] && html`<${Lozenge} tone="information">Changed<//>`}
			</a>
		</div>
	`;
}

/** Game text carries colour tags and line breaks that only get in the way here. */
const plainText = text => text.replace(/<br>/g, " ").replace(/<[^>]*>/g, "");
