import { useLayoutEffect, useRef, useState } from "preact/hooks";
import { html } from "../core/html.js";
import { Button } from "./Button.js";
import { Icon } from "./Icon.js";

/**
 * A button that opens a list to pick one option from: { id, title, before }. With an icon the button
 * shows just that. Use align="end" at the right edge of the page.
 */
export function Menu({ label, icon, align, options, value, onChange }) {
	const [open, setOpen] = useState(false);
	const root = useRef(null);
	const selected = options.find(option => option.id === value);

	useLayoutEffect(() => {
		if (!open) return;
		root.current.querySelector("[aria-checked=true]").focus();
		const closeOutside = event => { if (!root.current.contains(event.target)) setOpen(false); };
		addEventListener("pointerdown", closeOutside);
		return () => removeEventListener("pointerdown", closeOutside);
	}, [open]);

	const close = () => {
		setOpen(false);
		root.current.querySelector("button").focus();
	};
	const onKeyDown = event => {
		const items = [...root.current.querySelectorAll("[role=menuitemradio]")];
		const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
		if (event.key === "Escape") close();
		else if (step) items.at((items.indexOf(document.activeElement) + step) % items.length).focus();
		else return;
		event.preventDefault();
		event.stopPropagation();
	};

	return html`
		<div class="menu" data-align=${align} ref=${root} onKeyDown=${open ? onKeyDown : null}>
			${icon
				? html`<${Button} variant="subtle" icon=${icon} aria-label=${label} aria-haspopup="menu" aria-expanded=${open} onClick=${() => setOpen(!open)} />`
				: html`
					<${Button} iconAfter="chevron-down" aria-haspopup="menu" aria-expanded=${open}
						data-selected=${selected !== options[0] || null} onClick=${() => setOpen(!open)}>
						${selected === options[0] ? label : `${label}: ${selected.title}`}
					<//>
				`}
			${open && html`
				<div class="menu-list" role="menu" aria-label=${label}>
					${options.map(option => html`
						<button key=${option.id} type="button" role="menuitemradio" aria-checked=${option === selected}
							onClick=${() => { onChange(option.id); close(); }}>
							${option.before}<span>${option.title}</span>${option === selected && html`<${Icon} name="check" />`}
						</button>
					`)}
				</div>
			`}
		</div>
	`;
}
