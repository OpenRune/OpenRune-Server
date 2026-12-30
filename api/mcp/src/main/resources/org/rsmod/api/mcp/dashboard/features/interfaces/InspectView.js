import { useEffect } from "preact/hooks";
import { html } from "../../core/html.js";
import { connected } from "../../core/connection.js";
import { Button } from "../../ui/Button.js";
import { Icon } from "../../ui/Icon.js";
import { SectionMessage } from "../../ui/SectionMessage.js";
import {
	current, currentId, inspect, isOpen, listedInterfaces, openInterfaces, problem, refreshList, selected, showHidden,
} from "./inspector.js";
import { interfaceName } from "./names.js";
import { Preview } from "./Preview.js";
import { Properties } from "./Properties.js";
import { Tree } from "./Tree.js";

const LIST_INTERVAL_MS = 2000;

export function InspectView() {
	const id = currentId.value;
	const isConnected = connected.value;

	useEffect(() => {
		if (!isConnected) return;
		const refresh = () => {
			if (!document.hidden) refreshList();
		};
		refresh();
		const timer = setInterval(refresh, LIST_INTERVAL_MS);
		return () => clearInterval(timer);
	}, [isConnected]);

	const shouldRead = isConnected && id !== null && isOpen.value;
	useEffect(() => {
		if (shouldRead) inspect(id);
	}, [id, shouldRead]);

	if (openInterfaces.value === null) return html`<div class="content none">Reading the open interfaces</div>`;
	if (!listedInterfaces.value.length) return html`<${NothingOpen} />`;

	const shot = current.value;
	const node = selected.value;
	return html`
		<div class="filters">
			<${Button} aria-pressed=${showHidden.value} onClick=${() => { showHidden.value = !showHidden.value; }}>Show hidden<//>
			<span class="filters-count">${shot && `${shot.tree.nodes.size.toLocaleString()} components in ${interfaceName(id)}`}</span>
		</div>
		<div class="inspect">
			<${Tree} />
			<div class="inspect-middle">
				${!isOpen.value && html`
					<${SectionMessage} icon="circle-alert" tone="neutral" title=${`${interfaceName(id)} is not open right now`}>
						${shot ? "This is how it looked last." : "Open it in the game to inspect it."}
					<//>
				`}
				${problem.value && html`<${SectionMessage} title="The client could not do that">${problem.value}<//>`}
				${shot && html`<${Preview} shot=${shot} />`}
			</div>
			${node && html`<${Properties} key=${`${id}:${node.key}`} node=${node} canEdit=${isOpen.value} />`}
		</div>
	`;
}

function NothingOpen() {
	return html`
		<section class="empty">
			<span class="empty-icon"><${Icon} name="app-window" size=${32} /></span>
			<h2>No interfaces are open</h2>
			<p>Log in to the game. Everything on screen, from the chatbox to the bank, then shows up here by itself.</p>
		</section>
	`;
}
