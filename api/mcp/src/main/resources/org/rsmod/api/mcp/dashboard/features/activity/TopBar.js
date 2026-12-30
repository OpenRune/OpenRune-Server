import { html } from "../../core/html.js";
import { Button } from "../../ui/Button.js";
import { Search } from "../../ui/Search.js";
import { calls, clearCalls, held, paused, search, togglePause, toolNames } from "./calls.js";

export function TopBar() {
	const waiting = held.value.length;
	return html`
		<${Search} label="Search calls" value=${search} suggestions=${toolNames.value} />
		${paused.value
			? html`<${Button} variant="primary" icon="play" onClick=${togglePause}>${waiting ? `Resume, ${waiting} new` : "Resume"}<//>`
			: html`<${Button} variant="primary" icon="pause" onClick=${togglePause}>Pause<//>`}
	`;
}

export function Actions() {
	return html`<${Button} icon="trash-2" disabled=${calls.value.length === 0} onClick=${clearCalls}>Clear<//>`;
}
