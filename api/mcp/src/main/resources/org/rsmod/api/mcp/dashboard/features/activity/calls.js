import { batch, computed, signal } from "@preact/signals";
import { getJson } from "../../core/api.js";
import { sources } from "../../core/sources.js";
import { kindOf } from "./kinds.js";

const MAX_CALLS = 300;
/** Screenshots are megabytes each, so older ones are released before their call is. */
const MAX_CALLS_WITH_IMAGES = 40;

const NO_TOTALS = { calls: 0, failed: 0, kinds: {} };

/** Newest first, like every list of calls in here. */
export const calls = signal([]);
export const totals = signal(NO_TOTALS);
/** Names of the tools each source has, by source id. */
const toolNamesBySource = signal({});
export const toolNames = computed(() => [...new Set(Object.values(toolNamesBySource.value).flat())].sort());
/** Calls that were already discarded before this page could fetch them. */
export const missed = signal(0);

export const paused = signal(false);
/** Calls that arrived while paused. */
export const held = signal([]);

export const search = signal("");
export const onlySource = signal(null);
export const onlyKind = signal(null);
export const onlyFailed = signal(false);

const pinnedKey = signal(null);

export const visibleCalls = computed(() => {
	const words = search.value.toLowerCase().split(/\s+/).filter(Boolean);
	return calls.value.filter(call =>
		(!onlySource.value || call.source.id === onlySource.value)
		&& (!onlyKind.value || call.kind === onlyKind.value)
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
		onlySource.value = null;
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

/** How far each source has been read: { session, lastId } by source id. */
const positions = Object.fromEntries(sources.map(({ id }) => [id, { session: null, lastId: 0 }]));

export async function refresh(source) {
	const position = positions[source.id];
	let log = await getJson(source, `log?after=${position.lastId}`);
	if (log && position.session !== null && log.startedAt !== position.session) {
		// It restarted and counts from 1 again: the old position would skip calls.
		position.lastId = 0;
		log = await getJson(source, "log?after=0");
	}
	if (!log) return;
	const received = log.entries.map(entry => toCall(source, entry, log.startedAt)).filter(Boolean).reverse();
	const skipped = position.lastId > 0 && log.entries.length ? log.entries[0]?.id - position.lastId - 1 : 0;
	position.session = log.startedAt;
	position.lastId = log.last;

	batch(() => {
		source.version.value = log.version;
		// Client plugins without this field let any call from here cut off one the AI is waiting for.
		source.canRun.value = log.startedAt !== undefined;
		if (log.tools.length !== toolNamesBySource.value[source.id]?.length) {
			toolNamesBySource.value = { ...toolNamesBySource.value, [source.id]: log.tools };
		}
		if (skipped) missed.value += skipped;
		if (!received.length) return;
		if (paused.value) held.value = merge(received, held.value);
		else show(received);
	});
}

/** Each source answers on its own time, so their calls have to be put in order here. */
const merge = (received, others) => trim([...received, ...others].sort((a, b) => b.endedAt - a.endedAt));

function show(received) {
	calls.value = merge(received, calls.value);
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
function toCall(source, entry, startedAt) {
	try {
		const args = entry.args ?? {};
		const durationMs = Number(entry.durationMs) || 0;
		const endedAt = Date.parse(entry.time) || Date.now();
		return {
			key: `${source.id}:${startedAt}:${entry.id}`,
			label: `${source.id.toUpperCase()}-${entry.id}`,
			source,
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
