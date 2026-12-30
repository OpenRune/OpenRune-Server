import { html } from "../../core/html.js";
import { Button } from "../../ui/Button.js";
import { Search } from "../../ui/Search.js";
import { InspectView } from "./InspectView.js";
import { currentId, inspect, search } from "./inspector.js";
import { loadInterfaceNames } from "./names.js";

export const interfaces = {
	id: "interfaces",
	title: "Interfaces",
	icon: "app-window",
	styles: new URL("./interfaces.css", import.meta.url).href,
	views: [{ id: "inspect", title: "Inspect", icon: "app-window", View: InspectView }],
	TopBar: () => html`<${Search} label="Search components" value=${search} />`,
	Actions: () => html`
		<${Button} icon="rotate-cw" disabled=${currentId.value === null} onClick=${() => inspect(currentId.value)}>Refresh<//>
	`,
	start: loadInterfaceNames,
};
