import { useEffect, useId, useRef, useState } from "preact/hooks";
import { html } from "../../core/html.js";
import { Button } from "../../ui/Button.js";
import { CopyButton } from "../../ui/CopyButton.js";
import { Icon } from "../../ui/Icon.js";
import { Lozenge } from "../../ui/Lozenge.js";
import { currentId, describeEdits, edit, edits, linkTo, undo } from "./inspector.js";
import { componentSymbol } from "./names.js";
import { toHex, typeOf } from "./widgets.js";

const wholeNumber = text => /^-?\d+$/.test(text.trim()) ? Number(text) : undefined;
const colour = text => /^#?[0-9a-f]{6}$/i.test(text.trim()) ? parseInt(text.trim().replace("#", ""), 16) : undefined;

/** The values set_widget can change. `read` gives the current one, `parse` undefined for a typing error. */
const FIELDS = [
	{ name: "x", title: "X", read: w => w.originalX, parse: wholeNumber },
	{ name: "y", title: "Y", read: w => w.originalY, parse: wholeNumber },
	{ name: "width", title: "Width", read: w => w.originalWidth ?? w.width, parse: wholeNumber },
	{ name: "height", title: "Height", read: w => w.originalHeight ?? w.height, parse: wholeNumber },
	{ name: "opacity", title: "Transparency", read: w => w.opacity ?? 0, parse: wholeNumber, help: "0 is solid, 255 invisible" },
	{ name: "spriteId", title: "Sprite", read: w => w.spriteId, parse: wholeNumber },
	{ name: "itemId", title: "Item", read: w => w.itemId, parse: wholeNumber },
	{ name: "itemQuantity", title: "Quantity", read: w => w.itemQuantity, parse: wholeNumber },
	{ name: "textColor", title: "Text colour", read: w => w.textColor && parseInt(w.textColor, 16), parse: colour, show: toHex },
	{ name: "text", title: "Text", read: w => w.type === 4 ? w.text ?? "" : w.text, parse: text => text, isLong: true },
];

export function Properties({ node, canEdit }) {
	const { widget, name, parent } = node;
	const id = `${currentId.value}:${node.key}`;
	const own = edits.value[id];
	const type = typeOf(widget);
	const symbol = node.isDynamic ? null : componentSymbol(widget.interfaceId, widget.childId);
	const { bounds } = widget;

	return html`
		<aside class="properties" aria-label="Properties">
			<h2><${Icon} name=${type.icon} />${name}</h2>
			<dl>
				<dt>Type</dt><dd>${type.title}${widget.hidden && html`<${Lozenge}>Hidden<//>`}</dd>
				<dt>Id</dt><dd>${id}</dd>
				<dt>Packed id</dt><dd>${widget.componentId}</dd>
				${bounds && html`<dt>On screen</dt><dd>${bounds.width} x ${bounds.height} at ${bounds.x}, ${bounds.y}</dd>`}
				${parent && html`<dt>Inside</dt><dd><a href=${linkTo(currentId.value, parent.key)}>${parent.name}</a></dd>`}
			</dl>
			<div class="properties-copy">
				${symbol && html`<${CopyButton} text=${symbol} label="Symbol" />`}
				<${CopyButton} text=${String(widget.componentId)} label="Packed id" />
			</div>

			<h3>Edit live</h3>
			<p class="field-help">Changes only this client's picture. The server may overwrite them when it updates the interface.</p>
			<fieldset disabled=${!canEdit}>
				${FIELDS.map(field => {
					const value = field.read(widget);
					return value !== undefined && html`
						<${ValueField} key=${field.name} field=${field} value=${value} widget=${widget} isChanged=${Boolean(own?.[field.name])}
							onChange=${next => edit(node, field.name, value, next)} />
					`;
				})}
				<${Button} aria-pressed=${Boolean(widget.selfHidden)}
					onClick=${() => edit(node, "hidden", Boolean(widget.selfHidden), !widget.selfHidden)}>
					${widget.selfHidden ? "Show component" : "Hide component"}
				<//>
			</fieldset>
			${own && html`
				<div class="properties-changes">
					<${CopyButton} text=${describeEdits(id)} label="Copy changes" />
					<${Button} variant="subtle" icon="undo-2" disabled=${!canEdit} onClick=${() => undo(node)}>Undo all<//>
				</div>
			`}
		</aside>
	`;
}

/** Applies on Enter or when leaving the field. Up and down nudge numbers, by 10 with shift. */
function ValueField({ field, value, widget, isChanged, onChange }) {
	const id = useId();
	const shown = field.show ? field.show(value) : String(value);
	const [draft, setDraft] = useState(shown);
	const [isWrong, setWrong] = useState(false);
	// Keys can come faster than the page redraws, so the newest text and value are kept at hand.
	const typed = useRef(shown);
	const sent = useRef(value);
	const underway = useRef(0);
	const isTyping = useRef(false);
	const reported = useRef(null);
	reported.current = { value, shown };
	const type = text => {
		typed.current = text;
		setDraft(text);
	};
	// While own changes are underway, what the client reports is already outdated.
	useEffect(() => { if (!underway.current && !isTyping.current) type(shown); }, [shown]);
	useEffect(() => { if (!underway.current) sent.current = value; }, [widget]);

	const apply = async () => {
		const next = field.parse(typed.current);
		setWrong(next === undefined);
		if (next === undefined) return;
		isTyping.current = false;
		if (next === sent.current) return;
		sent.current = next;
		underway.current++;
		const failure = await onChange(next);
		underway.current--;
		if (failure) {
			sent.current = reported.current.value;
			type(reported.current.shown);
		}
	};
	const onKeyDown = event => {
		if (event.key === "Enter") apply();
		const direction = { ArrowUp: 1, ArrowDown: -1 }[event.key];
		const number = field.parse === wholeNumber ? wholeNumber(typed.current) : undefined;
		if (direction && number !== undefined) {
			event.preventDefault();
			type(String(number + direction * (event.shiftKey ? 10 : 1)));
			apply();
		}
		if (event.key === "Escape") {
			isTyping.current = false;
			type(shown);
			setWrong(false);
		}
	};
	return html`
		<div class="field" data-wide=${field.isLong || null} data-changed=${isChanged || null}>
			<label for=${id}>${field.title}</label>
			<input id=${id} class="input" type="text" value=${draft} aria-invalid=${isWrong} spellcheck=${false} autocomplete="off"
				onInput=${event => { isTyping.current = true; type(event.currentTarget.value); }} onBlur=${apply} onKeyDown=${onKeyDown} />
			${isWrong && html`<p class="field-error">${field.show ? "Use the form #ff981f." : "Enter a whole number."}</p>`}
			${field.help && html`<p class="field-help">${field.help}</p>`}
		</div>
	`;
}
