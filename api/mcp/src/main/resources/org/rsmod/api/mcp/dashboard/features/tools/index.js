import { loadChoices } from "./choices.js";
import { ToolsView } from "./ToolsView.js";
import { start } from "./tools.js";

export const tools = {
	id: "tools",
	title: "Tools",
	icon: "wrench",
	styles: new URL("./tools.css", import.meta.url).href,
	views: [{ id: "run", title: "Run", icon: "play", View: ToolsView }],
	start: () => {
		loadChoices();
		start();
	},
};
