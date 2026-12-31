import { signal } from "@preact/signals";

const KEY = "theme";

export const THEMES = [
	{ id: "system", title: "Match browser", icon: "monitor" },
	{ id: "light", title: "Light", icon: "sun" },
	{ id: "dark", title: "Dark", icon: "moon" },
];

const stored = localStorage.getItem(KEY);
export const theme = signal(THEMES.some(({ id }) => id === stored) ? stored : "system");

export function setTheme(id) {
	theme.value = id;
	localStorage.setItem(KEY, id);
	document.documentElement.dataset.theme = id;
}
