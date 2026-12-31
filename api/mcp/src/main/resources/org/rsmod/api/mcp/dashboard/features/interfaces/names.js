import { effect, signal } from "@preact/signals";
import { loadNames } from "../../core/names.js";
import { client } from "../../core/sources.js";

/** { id: { name, components: { child: name } } } */
const names = signal({});

export const loadInterfaceNames = () => effect(() => {
	if (!client.connected.value || !client.canRun.value) return;
	loadNames("interfaces").then(list => { names.value = list; }, error => console.warn("Interfaces are shown by number", error));
});

export const interfaceName = id => names.value[id]?.name ?? `interface ${id}`;

export const componentName = (id, child) => names.value[id]?.components[child] ?? `component ${child}`;

/** The symbol used in server scripts, by number for a nameless component. Null for an unknown interface. */
export function componentSymbol(id, child) {
	const group = names.value[id];
	return group ? `component.${group.name}:${group.components[child] ?? child}` : null;
}
