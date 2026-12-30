import { computed, effect, signal } from "@preact/signals";
import { BusyError, callTool, cancelCall, listTools } from "../../core/mcp.js";
import { route } from "../../core/router.js";
import { sources } from "../../core/sources.js";
import { kindOf } from "../activity/kinds.js";
import { toText } from "./fields.js";

/** The tools of each source that can be used right now, by source id. */
const toolsBySource = signal({});
const tools = computed(() => sources.flatMap(({ id }) => toolsBySource.value[id] ?? []));
export const search = signal("");
export const onlySource = signal(null);
export const onlyKind = signal(null);

/** What is typed into each tool's form, by tool key, so switching tools loses nothing. */
const drafts = signal({});

/** The run started from this page: { tool, args, state, ... }, null before the first one. */
export const run = signal(null);

/** Server and client may both have a tool of the same name, so the key holds the source as well. */
const keyOf = (source, name) => `${source.id}:${name}`;
const byKey = key => tools.value.find(tool => tool.key === key);
export const findTool = (source, name) => byKey(keyOf(source, name));

export const searchWords = computed(() => search.value.toLowerCase().split(/\s+/).filter(Boolean));

/** Tools with every word in their name come before those that only mention some in the description. */
export const visibleTools = computed(() => {
	const words = searchWords.value;
	const found = tools.value.filter(tool =>
		(!onlySource.value || tool.source.id === onlySource.value)
		&& (!onlyKind.value || tool.kind === onlyKind.value)
		&& words.every(word => tool.searchText.includes(word)));
	const isNamed = tool => words.every(word => tool.name.includes(word));
	return words.length ? [...found.filter(isNamed), ...found.filter(tool => !isNamed(tool))] : found;
});

export const currentTool = computed(() => byKey(route.value.item) ?? visibleTools.value[0]);

export const linkToTool = tool => `#/tools/run/${tool.key}`;

export const draftOf = tool => drafts.value[tool.key] ?? {};
export const setDraft = (tool, draft) => { drafts.value = { ...drafts.value, [tool.key]: draft }; };

/** Opens a tool with its form filled in from an earlier call. */
export function openTool(source, name, args) {
	const tool = findTool(source, name);
	const filled = tool.fields.filter(field => args[field.name] !== undefined);
	setDraft(tool, Object.fromEntries(filled.map(field => [field.name, toText(args[field.name])])));
	location.hash = linkToTool(tool);
}

/** Reloads a source's tools whenever it comes back, as it may be a different version. */
export function start() {
	for (const source of sources) {
		const store = list => { toolsBySource.value = { ...toolsBySource.peek(), [source.id]: list.map(tool => toTool(source, tool)) }; };
		effect(() => {
			if (!source.connected.value || !source.canRun.value) return store([]);
			listTools(source).then(store, error => console.warn(`Could not load the tools of the ${source.id}`, error));
		});
	}
}

export async function runTool(tool, args, options) {
	const current = { tool: tool.key, args, state: "running" };
	run.value = current;
	const startedAt = Date.now();
	const finish = outcome => {
		const endedAt = Date.now();
		if (run.value === current) run.value = { ...current, ...outcome, endedAt, durationMs: endedAt - startedAt };
	};
	try {
		const { content, isError } = await callTool(tool.source, tool.name, args, options);
		finish({
			state: "done",
			failed: isError === true,
			texts: content.filter(item => item.type === "text").map(item => item.text),
			images: content.filter(item => item.type === "image").map(item => item.data),
		});
	} catch (error) {
		if (error instanceof BusyError) finish({ state: "busy", runningTool: error.runningTool });
		else finish({ state: "done", failed: true, texts: [`The ${tool.source.id} didn't answer: ${error.message}`], images: [] });
	}
}

export const stopRun = tool => cancelCall(tool.source);

function toTool(source, { name, description, inputSchema, annotations }) {
	const required = inputSchema.required ?? [];
	const fields = Object.entries(inputSchema.properties ?? {}).map(([field, schema]) => ({
		name: field, type: schema.type, help: schema.description, options: schema.enum, required: required.includes(field),
	}));
	return {
		source,
		key: keyOf(source, name),
		name,
		description,
		fields,
		kind: kindOf(name, annotations?.readOnlyHint),
		searchText: `${name} ${description}`.toLowerCase(),
	};
}
