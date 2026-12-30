import { html } from "../core/html.js";

const LEAD = 24;

/**
 * Marks the searched words in a text. With `excerpt`, a text whose first hit lies further back
 * starts shortly before it, so the hit is not cut off in a single line.
 */
export function Highlight({ text, words, excerpt }) {
	if (!words.length) return text;
	const hits = new RegExp(`(${words.map(word => word.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("|")})`, "gi");
	const first = text.search(hits);
	const start = excerpt && first > LEAD * 2 ? text.lastIndexOf(" ", first - LEAD) + 1 : 0;
	const parts = text.slice(start).split(hits);
	return html`${start > 0 && "… "}${parts.map((part, index) => index % 2 ? html`<mark>${part}</mark>` : part)}`;
}
