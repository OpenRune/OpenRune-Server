import { useLayoutEffect, useRef } from "preact/hooks";
import { html } from "../core/html.js";
import { Button } from "./Button.js";

export function Lightbox({ src, alt, onClose }) {
	const dialog = useRef(null);
	useLayoutEffect(() => { dialog.current.showModal(); }, []);
	return html`
		<dialog ref=${dialog} class="lightbox" onClose=${onClose} onClick=${() => dialog.current.close()}>
			<img src=${src} alt=${alt} />
			<${Button} icon="x">Close<//>
		</dialog>
	`;
}
