import { signal } from "@preact/signals";
import { loadNames } from "../../core/names.js";

/** { id: { name, components: { child: name } } } */
const names = signal({});

export const loadInterfaceNames = () => loadNames("interfaces").then(
	list => { names.value = list; }, error => console.warn("Interfaces are shown by number", error));

export const interfaceName = id => names.value[id]?.name ?? `interface ${id}`;

export const componentName = (id, child) => names.value[id]?.components[child] ?? `component ${child}`;

/** The symbol used in server scripts, by number for a nameless component. Null for an unknown interface. */
export function componentSymbol(id, child) {
	const group = names.value[id];
	return group ? `component.${group.name}:${group.components[child] ?? child}` : null;
}
