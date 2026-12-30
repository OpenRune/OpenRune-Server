export const TICK_MS = 600;

const clock = new Intl.DateTimeFormat([], {
	hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23",
});

export const formatTime = ms => clock.format(ms);

export const formatDuration = ms =>
	ms < 1000 ? `${Math.round(ms)} ms` : `${(ms / 1000).toFixed(ms < 10_000 ? 2 : 1)} s`;

export function formatTicks(ms) {
	const ticks = Math.round(ms / TICK_MS * 10) / 10;
	if (ticks < 1) return "under 1 tick";
	return `${ticks} ${ticks === 1 ? "tick" : "ticks"}`;
}

export const plural = (count, word) => `${count.toLocaleString()} ${word}${count === 1 ? "" : "s"}`;

const inline = value => typeof value === "string" ? value : JSON.stringify(value);

/** One readable line for an object or array, e.g. "x 3222, y 3218". */
export function summarize(value, maxLength = 160) {
	const parts = [];
	let length = 0;
	for (const [key, item] of Object.entries(value)) {
		const part = Array.isArray(value) ? inline(item) : `${key} ${inline(item)}`;
		parts.push(part);
		length += part.length + 2;
		if (length > maxLength) break;
	}
	const text = parts.join(", ");
	return text.length > maxLength ? `${text.slice(0, maxLength)}…` : text;
}
