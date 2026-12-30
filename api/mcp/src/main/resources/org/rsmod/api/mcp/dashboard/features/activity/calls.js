import { batch, computed, signal } from "@preact/signals";
import { getJson } from "../../core/api.js";
import { clientVersion } from "../../core/connection.js";
import { kindOf } from "./kinds.js";

const MAX_CALLS = 300;
/** Screenshots are megabytes each, so older ones are released before their call is. */
const MAX_CALLS_WITH_IMAGES = 40;

const NO_TOTALS = { calls: 0, failed: 0, kinds: {} };

/** Newest first, like every list of calls in here. */
export const calls = signal([]);
export const totals = signal(NO_TOTALS);
export const toolNames = signal([]);
/** Calls the server had already discarded before this page could fetch them. */
export const missed = signal(0);

export const paused = signal(false);
/** Calls that arrived while paused. */
export const held = signal([]);

export const search = signal("");
export const onlyKind = signal(null);
export const onlyFailed = signal(false);

const pinnedKey = signal(null);

export const visibleCalls = computed(() => {
	const words = search.value.toLowerCase().split(/\s+/).filter(Boolean);
	return calls.value.filter(call =>
		(!onlyKind.value || call.kind === onlyKind.value)
		&& (!onlyFailed.value || call.failed)
		&& words.every(word => call.searchText.includes(word)));
});

const pinnedCall = computed(() =>
	pinnedKey.value && visibleCalls.value.find(call => call.key === pinnedKey.value));

/** Whether the details stay on a chosen call instead of following the newest one. */
export const isPinned = computed(() => Boolean(pinnedCall.value));
export const currentCall = computed(() => pinnedCall.value || visibleCalls.value[0]);

export const pin = call => { pinnedKey.value = call.key; };
export const followNewest = () => { pinnedKey.value = null; };

export function clearFilters() {
	batch(() => {
		search.value = "";
		onlyKind.value = null;
		onlyFailed.value = false;
	});
}

export function clearCalls() {
	batch(() => {
		calls.value = [];
		totals.value = NO_TOTALS;
		missed.value = 0;
	});
}

export function togglePause() {
	batch(() => {
		paused.value = !paused.value;
		if (!paused.value) {
			show(held.value);
			held.value = [];
		}
	});
}

let session = null;
let lastId = 0;

export async function refresh() {
	let log = await getJson(`/log?after=${lastId}`);
	if (session !== null && log.startedAt !== session) {
		// The server restarted and counts from 1 again: the old position would skip calls.
		lastId = 0;
		log = await getJson("/log?after=0");
	}
	const received = log.entries.map(entry => toCall(entry, log.startedAt)).filter(Boolean).reverse();
	const skipped = lastId > 0 && log.entries.length ? log.entries[0]?.id - lastId - 1 : 0;
	session = log.startedAt;
	lastId = log.last;

	batch(() => {
		clientVersion.value = log.version;
		if (log.tools.length !== toolNames.value.length) toolNames.value = log.tools.sort();
		if (skipped) missed.value += skipped;
		if (!received.length) return;
		if (paused.value) held.value = trim([...received, ...held.value]);
		else show(received);
	});
}

function show(received) {
	calls.value = trim([...received, ...calls.value]);
	const next = { ...totals.value, kinds: { ...totals.value.kinds } };
	for (const call of received) {
		const kind = next.kinds[call.kind] ?? { calls: 0, durationMs: 0 };
		next.calls++;
		next.kinds[call.kind] = { calls: kind.calls + 1, durationMs: kind.durationMs + call.durationMs };
		if (call.failed) next.failed++;
	}
	totals.value = next;
}

function trim(list) {
	let withImages = 0;
	return list.slice(0, MAX_CALLS).map(call =>
		call.images.length && ++withImages > MAX_CALLS_WITH_IMAGES
			? { ...call, images: [], imagesDropped: true }
			: call);
}

/** Null for an entry that cannot be read, so it is left out instead of blocking the rest. */
function toCall(entry, startedAt) {
	try {
		const args = entry.args ?? {};
		const durationMs = Number(entry.durationMs) || 0;
		const endedAt = Date.parse(entry.time) || Date.now();
		return {
			key: `${startedAt}:${entry.id}`,
			label: `CALL-${entry.id}`,
			tool: entry.tool,
			kind: kindOf(entry.tool, entry.readOnly),
			args,
			failed: entry.isError === true,
			fromDashboard: entry.fromDashboard === true,
			startedAt: endedAt - durationMs,
			endedAt,
			receivedAt: Date.now(),
			durationMs,
			texts: entry.texts ?? [],
			images: entry.images ?? [],
			imagesDropped: entry.imagesDropped === true,
			searchText: `${entry.tool} ${JSON.stringify(args)}`.toLowerCase(),
		};
	} catch (error) {
		console.warn("Skipping an unreadable call", entry, error);
		return null;
	}
}
