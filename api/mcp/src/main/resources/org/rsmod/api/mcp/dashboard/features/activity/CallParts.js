import { html } from "../../core/html.js";
import { Icon } from "../../ui/Icon.js";
import { Lozenge } from "../../ui/Lozenge.js";
import { KINDS } from "./kinds.js";

export function KindIcon({ kind }) {
	const { icon, single } = KINDS.find(({ id }) => id === kind);
	return html`<span class="kind-icon" data-kind=${kind} title=${single}><${Icon} name=${icon} size=${12} label=${single} /></span>`;
}

export function Status({ call }) {
	return call.failed ? html`<${Lozenge} tone="danger">Failed<//>` : html`<${Lozenge} tone="success">Done<//>`;
}
