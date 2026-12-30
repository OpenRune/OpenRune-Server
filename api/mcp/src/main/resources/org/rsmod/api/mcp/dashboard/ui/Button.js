import { html } from "../core/html.js";
import { Icon } from "./Icon.js";

/** Variants: "default", "primary" for the main action, "subtle" without a border. */
export function Button({ icon, iconAfter, variant = "default", children, ...rest }) {
	return html`
		<button type="button" class="button" data-variant=${variant} data-icon-only=${children ? null : true} ...${rest}>
			${icon && html`<${Icon} name=${icon} />`}
			${children}
			${iconAfter && html`<${Icon} name=${iconAfter} />`}
		</button>
	`;
}
