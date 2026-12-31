import { batch, computed, signal } from "@preact/signals";
import { callTool, read } from "../../core/mcp.js";
import { route } from "../../core/router.js";
import { client } from "../../core/sources.js";
import { componentSymbol, interfaceName } from "./names.js";
import { buildTree, toHex } from "./widgets.js";

export const search = signal("");
export const showHidden = signal(false);

/** Ids of the interfaces on screen, null until the client has answered once. */
export const openInterfaces = signal(null);

/** The interface as it was last read: { dump, image, canvas }, with the picture taken at the same time. */
const snapshot = signal(null);
export const problem = signal(null);

/** What was changed here, by component: { "12:5": { x: { from, to } } }. */
export const edits = signal({});

/** The address holds the interface and component, e.g. #/interfaces/inspect/12:5 or 12:5:3. */
const address = computed(() => {
	const [id, ...component] = (route.value.item ?? "").split(":");
	return { id: id === "" ? null : Number(id), key: component.join(":") };
});

export const linkTo = (id, key) => `#/interfaces/inspect/${id}${key ? `:${key}` : ""}`;

export const currentId = computed(() => address.value.id ?? openInterfaces.value?.[0] ?? null);
export const isOpen = computed(() => openInterfaces.value?.includes(currentId.value) ?? false);

export const current = computed(() => {
	const shot = snapshot.value;
	return shot?.dump.interfaceId === currentId.value ? { ...shot, tree: buildTree(shot.dump) } : null;
});
export const selected = computed(() => current.value?.tree.nodes.get(address.value.key) ?? null);

export const listedInterfaces = computed(() => {
	const ids = new Set(openInterfaces.value ?? []);
	if (currentId.value !== null) ids.add(currentId.value);
	return [...ids].map(id => ({ id, name: interfaceName(id) })).sort((a, b) => a.id - b.id);
});

/** A client that is still loading the game has no interfaces to list and answers with an error. */
export async function refreshList() {
	const { visibleInterfaceIds } = await read("list_interfaces").catch(() => ({ visibleInterfaceIds: [] }));
	const ids = visibleInterfaceIds.sort((a, b) => a - b);
	if (String(ids) !== String(openInterfaces.value)) openInterfaces.value = ids;
}

let latestRead = 0;

export async function inspect(interfaceId) {
	const ownRead = ++latestRead;
	try {
		const [dump, image, state] = await Promise.all([
			read("dump_interface", { interfaceId, includeHidden: true }),
			read("screenshot"),
			read("get_client_state"),
		]);
		if (ownRead !== latestRead) return;
		batch(() => {
			problem.value = null;
			snapshot.value = { dump, image, canvas: { width: state.canvasWidth, height: state.canvasHeight } };
		});
	} catch (error) {
		if (ownRead === latestRead) problem.value = error.message;
	}
}

let lastChange = Promise.resolve();

/**
 * Sends one change after the other, as the last value typed has to be the last to arrive.
 * Resolves to what went wrong, or null.
 */
function change(node, values) {
	const { componentId, childIndex } = node.widget;
	const target = childIndex === undefined ? { componentId } : { componentId, childIndex };
	latestRead++; // whatever is being read right now is out of date
	const own = lastChange = lastChange.then(async () => {
		const { content, isError } = await callTool(client, "set_widget", { ...target, ...values });
		if (isError) throw new Error(content[0].text);
	}).then(() => null, error => error.message).then(async failure => {
		if (own === lastChange) await inspect(currentId.value);
		if (failure) problem.value = failure;
		return failure;
	});
	return own;
}

/** Changes one value in the client and remembers what it was. */
export async function edit(node, field, from, to) {
	const id = `${currentId.value}:${node.key}`;
	const before = edits.value[id] ?? {};
	const own = { ...before };
	const original = own[field] ? own[field].from : from;
	if (original === to) delete own[field];
	else own[field] = { from: original, to };
	storeEdits(id, own);
	const failure = await change(node, { [field]: to });
	if (failure) storeEdits(id, before);
	return failure;
}

export function undo(node) {
	const id = `${currentId.value}:${node.key}`;
	const values = Object.entries(edits.value[id]).map(([field, { from }]) => [field, from]);
	storeEdits(id, {});
	return change(node, Object.fromEntries(values));
}

function storeEdits(id, own) {
	const { [id]: _, ...others } = edits.value;
	edits.value = Object.keys(own).length ? { ...others, [id]: own } : others;
}

/** The changes to a component as text to hand on, named the way server scripts name it. */
export function describeEdits(id) {
	const [group, child, index] = id.split(":").map(Number);
	const name = componentSymbol(group, child) ?? `${group}:${child}`;
	const show = (field, value) => field === "textColor" ? toHex(value) : value;
	const lines = Object.entries(edits.value[id]).map(([field, { from, to }]) => `  ${field}: ${show(field, from)} -> ${show(field, to)}`);
	return [index === undefined ? name : `${name}, child ${index}`, ...lines].join("\n");
}
