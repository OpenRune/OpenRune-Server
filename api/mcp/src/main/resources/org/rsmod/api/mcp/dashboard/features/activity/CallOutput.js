import { useMemo, useState } from "preact/hooks";
import { html } from "../../core/html.js";
import { formatTime } from "../../core/format.js";
import { CopyButton } from "../../ui/CopyButton.js";
import { JsonView } from "../../ui/JsonView.js";
import { Lightbox } from "../../ui/Lightbox.js";
import { SectionMessage } from "../../ui/SectionMessage.js";

/** What a call came back with: its error, images and results. */
export function CallOutput({ call }) {
	return html`
		${call.failed && call.texts.map(text => html`<${SectionMessage} title="The call failed">${text}<//>`)}
		${call.imagesDropped && html`
			<${SectionMessage} icon="image-off" tone="neutral" title="Image no longer kept">
				Only recent screenshots stay in memory.
			<//>
		`}
		${call.images.length > 0 && html`
			<section class="issue-section">
				<header><h3>Attachments</h3><span class="badge">${call.images.length}</span></header>
				${call.images.map(data => html`<${Attachment} data=${data} call=${call} />`)}
			</section>
		`}
		${!call.failed && call.texts.map(text => html`<${Result} text=${text} />`)}
	`;
}

export function Section({ title, copy, children }) {
	return html`
		<section class="issue-section">
			<header><h3>${title}</h3>${copy && html`<${CopyButton} text=${copy} />`}</header>
			${children}
		</section>
	`;
}

function Result({ text }) {
	const json = useMemo(() => parseObject(text), [text]);
	return html`
		<${Section} title="Result" copy=${json ? JSON.stringify(json, null, 2) : text}>
			${json ? html`<${JsonView} value=${json} />` : html`<pre class="plain-text">${text}</pre>`}
		<//>
	`;
}

function parseObject(text) {
	try {
		const value = JSON.parse(text);
		return value !== null && typeof value === "object" ? value : null;
	} catch {
		return null;
	}
}

function Attachment({ data, call }) {
	const [enlarged, setEnlarged] = useState(false);
	const src = `data:image/png;base64,${data}`;
	const alt = `Image returned by ${call.tool}`;
	return html`
		<button type="button" class="attachment" aria-label="Enlarge image" onClick=${() => setEnlarged(true)}>
			<img src=${src} alt=${alt} />
			<span>${call.tool}, ${formatTime(call.endedAt)}</span>
		</button>
		${enlarged && html`<${Lightbox} src=${src} alt=${alt} onClose=${() => setEnlarged(false)} />`}
	`;
}
