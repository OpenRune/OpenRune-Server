import { computed, effect, signal } from "@preact/signals";
import { connected } from "../../core/connection.js";
import { BusyError, callTool, cancelCall, listTools } from "../../core/mcp.js";
import { route } from "../../core/router.js";
import { kindOf } from "../activity/kinds.js";
import { toText } from "./fields.js";

const tools = signal([]);
export const search = signal("");
export const onlyKind = signal(null);

/** What is typed into each tool's form, by tool name, so switching tools loses nothing. */
const drafts = signal({});

/** The run started from this page: { tool, args, state, ... }, null before the first one. */
export const run = signal(null);

export const findTool = name => tools.value.find(tool => tool.name === name);

export const searchWords = computed(() => search.value.toLowerCase().split(/\s+/).filter(Boolean));

/** Tools with every word in their name come before those that only mention some in the description. */
export const visibleTools = computed(() => {
	const words = searchWords.value;
	const found = tools.value.filter(tool =>
		(!onlyKind.value || tool.kind === onlyKind.value)
		&& words.every(word => tool.searchText.includes(word)));
	const isNamed = tool => words.every(word => tool.name.includes(word));
	return words.length ? [...found.filter(isNamed), ...found.filter(tool => !isNamed(tool))] : found;
});

export const currentTool = computed(() => findTool(route.value.item) ?? visibleTools.value[0]);

export const linkToTool = name => `#/tools/run/${name}`;

export const draftOf = name => drafts.value[name] ?? {};
export const setDraft = (name, draft) => { drafts.value = { ...drafts.value, [name]: draft }; };

/** Opens a tool with its form filled in from an earlier call. */
export function openTool(name, args) {
	const filled = findTool(name).fields.filter(field => args[field.name] !== undefined);
	setDraft(name, Object.fromEntries(filled.map(field => [field.name, toText(args[field.name])])));
	location.hash = linkToTool(name);
}

/** Reloads the tools whenever the server comes back, as it may be a different version. */
export function start() {
	effect(() => {
		if (!connected.value) return;
		listTools().then(list => { tools.value = list.map(toTool); }, error => console.warn("Could not load the tools", error));
	});
}

export async function runTool(tool, args, options) {
	const current = { tool: tool.name, args, state: "running" };
	run.value = current;
	const startedAt = Date.now();
	const finish = outcome => {
		const endedAt = Date.now();
		if (run.value === current) run.value = { ...current, ...outcome, endedAt, durationMs: endedAt - startedAt };
	};
	try {
		const { content, isError } = await callTool(tool.name, args, options);
		finish({
			state: "done",
			failed: isError === true,
			texts: content.filter(item => item.type === "text").map(item => item.text),
			images: content.filter(item => item.type === "image").map(item => item.data),
		});
	} catch (error) {
		if (error instanceof BusyError) finish({ state: "busy", runningTool: error.runningTool });
		else finish({ state: "done", failed: true, texts: [`The server didn't answer: ${error.message}`], images: [] });
	}
}

export const stopRun = () => cancelCall();

function toTool({ name, description, inputSchema, annotations }) {
	const required = inputSchema.required ?? [];
	const fields = Object.entries(inputSchema.properties ?? {}).map(([field, schema]) => ({
		name: field, type: schema.type, help: schema.description, required: required.includes(field),
	}));
	return { name, description, fields, kind: kindOf(name, annotations?.readOnlyHint), searchText: `${name} ${description}`.toLowerCase() };
}
