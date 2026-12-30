import { signal } from "@preact/signals";
import { loadNames } from "../../core/names.js";
import { client } from "../../core/sources.js";
import { calls } from "../activity/calls.js";
import { toText } from "./fields.js";
import { SOURCES } from "./sources.js";

const RECENT = 6;

/** { fields: { "tool.field" or "field": choice }, conditions } from choices.json. */
export const choices = signal({ fields: {}, conditions: {} });

export async function loadChoices() {
	choices.value = await (await fetch(new URL("./choices.json", import.meta.url))).json();
}

/** The conditions of wait_for each use only a few of its fields, so only those are shown. */
export function fieldsFor(tool, draft) {
	if (!isWaitFor(tool)) return tool.fields;
	const condition = choices.value.conditions[draft.condition];
	const { needs = [], uses = [] } = condition ?? {};
	const wanted = ["condition", ...needs, ...uses, "timeoutMs"];
	return wanted.map(name => tool.fields.find(field => field.name === name)).filter(Boolean)
		.map(field => ({ ...field, required: field.required || needs.includes(field.name), help: shortHelp(field) }));
}

const isWaitFor = tool => tool.source === client && tool.name === "wait_for";

/** The help lists every condition, or names those a field is for. The form shows both by itself. */
const shortHelp = ({ name, help }) => name === "condition" ? help.replace(/:.*$/, ".") : help.replace(/^[a-z_/]+: /, "");

/**
 * How a field is best filled in. The server says so itself for its fields, choices.json does for the
 * client's: { pick } for a few fixed values, { many } for several of them, or
 * { load } for a searchable list. Lists marked `only` accept nothing else, `isOwnOnly` ones hold
 * nothing but values used before.
 */
export function choiceFor(tool, field) {
	if (field.options) return { pick: field.options.map(value => ({ value })) };
	const isCondition = isWaitFor(tool) && field.name === "condition";
	const known = tool.source === client ? choices.value.fields : {};
	const choice = known[`${tool.name}.${field.name}`] ?? known[field.name] ?? {};
	if (choice.pick) return { pick: choice.pick.map(toOption) };
	if (choice.many) return { many: choice.many };
	const own = isCondition ? async () => [{ title: "Conditions", options: conditionOptions() }]
		: choice.enum ? async () => [{ title: "Allowed values", options: (await loadNames("enums"))[choice.enum].map(value => ({ value })) }]
		: choice.suggest ? async () => [{ title: "Suggestions", options: choice.suggest.map(toOption) }]
		: choice.from ? SOURCES[choice.from]
		: async () => [];
	return {
		only: isCondition || Boolean(choice.enum),
		isOwnOnly: !isCondition && !choice.enum && !choice.suggest && !choice.from,
		load: async draft => {
			const groups = await own(draft, tool);
			const recent = isCondition || choice.enum ? [] : recentValues(tool, field);
			return recent.length ? [{ title: "Recently used", options: recent }, ...groups] : groups;
		},
	};
}

const toOption = ([value, title]) => ({ value, title });

const conditionOptions = () => Object.entries(choices.value.conditions).map(([value, { title }]) => ({ value, title }));

/** Values of earlier calls. An x is no use without its y, so a tile is offered as a whole. */
function recentValues(tool, field) {
	const options = new Map();
	for (const { source, tool: name, args } of calls.value) {
		if (source !== tool.source || name !== tool.name || args[field.name] === undefined) continue;
		const value = toText(args[field.name]);
		const isTile = field.name === "x" && args.y !== undefined;
		const option = isTile ? { value, title: `${args.x}, ${args.y}`, fill: { y: args.y, plane: args.plane } } : { value };
		if (!options.has(option.title ?? value)) options.set(option.title ?? value, option);
		if (options.size === RECENT) break;
	}
	return [...options.values()];
}
