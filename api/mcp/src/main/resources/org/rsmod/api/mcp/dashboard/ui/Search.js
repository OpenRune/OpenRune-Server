import { useEffect, useRef } from "preact/hooks";
import { html } from "../core/html.js";
import { Icon } from "./Icon.js";

/** A search field bound to a signal. The slash key jumps to it. */
export function Search({ label, value, suggestions = [], onEnter }) {
	const input = useRef(null);
	useEffect(() => {
		const focusOnSlash = event => {
			if (event.key !== "/" || event.target.closest?.("input, textarea, select")) return;
			event.preventDefault();
			input.current.focus();
		};
		addEventListener("keydown", focusOnSlash);
		return () => removeEventListener("keydown", focusOnSlash);
	}, []);
	return html`
		<label class="search">
			<${Icon} name="search" />
			<input ref=${input} type="search" list="search-suggestions" placeholder=${label} aria-label=${label}
				value=${value.value} onInput=${event => { value.value = event.currentTarget.value; }}
				onKeyDown=${event => { if (event.key === "Enter") onEnter?.(); }} />
			<datalist id="search-suggestions">
				${suggestions.map(name => html`<option key=${name} value=${name} />`)}
			</datalist>
		</label>
	`;
}
