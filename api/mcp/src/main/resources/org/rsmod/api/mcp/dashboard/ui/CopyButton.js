import { useEffect, useState } from "preact/hooks";
import { html } from "../core/html.js";
import { Button } from "./Button.js";

const LOOKS = {
	idle: { icon: "copy", text: "Copy" },
	done: { icon: "check", text: "Copied" },
	blocked: { icon: "x", text: "Copying was blocked" },
};

export function CopyButton({ text, label = LOOKS.idle.text }) {
	const [state, setState] = useState("idle");

	useEffect(() => {
		if (state === "idle") return;
		const timer = setTimeout(() => setState("idle"), 1500);
		return () => clearTimeout(timer);
	}, [state]);

	const copy = () => navigator.clipboard.writeText(text)
		.then(() => setState("done"), () => setState("blocked"));

	return html`
		<${Button} variant="subtle" icon=${LOOKS[state].icon} onClick=${copy}>
			<span aria-live="polite">${state === "idle" ? label : LOOKS[state].text}</span>
		<//>
	`;
}
