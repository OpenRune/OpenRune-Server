import { useId, useMemo } from "preact/hooks";
import { html } from "../../core/html.js";
import { Button } from "../../ui/Button.js";
import { Combobox } from "../../ui/Combobox.js";
import { Icon } from "../../ui/Icon.js";
import { choiceFor, choices } from "./choices.js";

const isWide = type => type === "array" || type === "object";
const YES_NO = [{ value: "true", title: "Yes" }, { value: "false", title: "No" }];

export function Field({ tool, field, draft, error, onChange, onFill }) {
	const id = useId();
	const value = draft[field.name] ?? "";
	const choice = useMemo(() => field.type === "boolean" ? { pick: YES_NO } : choiceFor(tool, field), [tool, field.name, field.type, choices.value]);
	const shared = {
		id,
		value,
		"aria-required": field.required,
		"aria-invalid": Boolean(error),
		"aria-describedby": `${id}-help`,
	};
	const onInput = event => onChange(event.currentTarget.value);

	const control = choice.many ? html`<${Many} id=${id} options=${choice.many} value=${value} onChange=${onChange} />`
		: choice.pick ? html`
			<div class="combobox">
				<select ...${shared} class="input" onInput=${onInput}>
					<option value="">${field.required ? "Choose" : "Not set"}</option>
					${choice.pick.map(option => html`
						<option key=${option.value} value=${option.value}>${option.title ? `${option.title}${field.type === "boolean" ? "" : ` (${option.value})`}` : option.value}</option>
					`)}
				</select>
				<${Icon} name="chevron-down" />
			</div>
		`
		: isWide(field.type) ? html`<textarea ...${shared} class="input" rows="4" spellcheck=${false} onInput=${onInput}></textarea>`
		: html`
			<${Combobox} ...${shared} load=${() => choice.load(draft)} only=${choice.only} isPlain=${choice.isOwnOnly} onChange=${onChange}
				onPick=${option => onFill({ ...option.fill, [field.name]: option.value })} />
		`;

	return html`
		<div class="field" data-wide=${isWide(field.type) || null}>
			<label for=${id}>${field.name}${field.required && html`<span class="required" aria-hidden="true">*</span>`}</label>
			${control}
			<div id=${`${id}-help`}>
				${error && html`<p class="field-error">${error}</p>`}
				<p class="field-help">${field.help}</p>
			</div>
		</div>
	`;
}

/** Several of a few fixed values, kept in the form as the JSON list the tool expects. */
function Many({ id, options, value, onChange }) {
	let chosen = [];
	try {
		chosen = JSON.parse(value || "[]");
	} catch {
		// Not a list, so nothing is chosen.
	}
	const toggle = option => {
		const next = chosen.includes(option) ? chosen.filter(item => item !== option) : [...chosen, option];
		onChange(next.length ? JSON.stringify(next) : "");
	};
	return html`
		<div class="many" id=${id} role="group">
			${options.map(option => html`
				<${Button} key=${option} aria-pressed=${chosen.includes(option)} onClick=${() => toggle(option)}>${option}<//>
			`)}
		</div>
	`;
}
