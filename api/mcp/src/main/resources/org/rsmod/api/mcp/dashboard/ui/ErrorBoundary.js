import { useErrorBoundary } from "preact/hooks";
import { html } from "../core/html.js";
import { SectionMessage } from "./SectionMessage.js";

/** Keeps one broken part from taking the page down. Give it a key to recover on new content. */
export function ErrorBoundary({ message, children }) {
	const [error] = useErrorBoundary(cause => console.error(cause));
	return error ? html`<div class="content"><${SectionMessage} title=${message} /></div>` : children;
}
