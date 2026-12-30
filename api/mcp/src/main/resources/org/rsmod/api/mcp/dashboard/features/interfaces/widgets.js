import { componentName } from "./names.js";

const TYPES = {
	0: { title: "Layer", icon: "layers" },
	3: { title: "Rectangle", icon: "square" },
	4: { title: "Text", icon: "type" },
	5: { title: "Graphic", icon: "image" },
	6: { title: "Model", icon: "box" },
	9: { title: "Line", icon: "minus" },
};

export const typeOf = widget => TYPES[widget.type] ?? { title: `Type ${widget.type}`, icon: "component" };

export const toHex = colour => `#${colour.toString(16).padStart(6, "0")}`;

/**
 * Builds the tree of an interface from a flat dump. A node's key is "child", or "child:index"
 * for the children a script has created at runtime.
 */
export function buildTree({ interfaceId, components }) {
	const nodes = new Map();
	const add = (widget, key, name) => {
		const node = { key, name, widget, parent: null, children: [] };
		nodes.set(key, node);
		return node;
	};
	for (const widget of components) {
		const node = add(widget, String(widget.childId), componentName(interfaceId, widget.childId));
		for (const child of widget.dynamicChildren ?? []) {
			const made = add(child, `${widget.childId}:${child.childIndex}`, `child ${child.childIndex}`);
			made.parent = node;
			made.isDynamic = true;
			node.children.push(made);
		}
	}
	for (const widget of components) {
		const parent = nodes.get(String(widget.childId));
		for (const packed of widget.staticChildIds ?? []) {
			const child = nodes.get(String(packed & 0xffff));
			if (packed >>> 16 !== interfaceId || !child || child.parent || child === parent) continue;
			child.parent = parent;
			parent.children.push(child);
		}
	}
	return { interfaceId, nodes, roots: [...nodes.values()].filter(node => !node.parent) };
}

export function pathTo(node) {
	const path = [];
	for (let at = node.parent; at; at = at.parent) path.push(at);
	return path;
}

const area = ({ width, height }) => width * height;

const isShown = ({ widget }) => !widget.hidden && widget.bounds && area(widget.bounds) > 0;

/** The smallest visible component under a point of the canvas. */
export function nodeAt(tree, x, y) {
	let best = null;
	for (const node of tree.nodes.values()) {
		if (!isShown(node)) continue;
		const { bounds } = node.widget;
		const isInside = x >= bounds.x && y >= bounds.y && x < bounds.x + bounds.width && y < bounds.y + bounds.height;
		// Of equally large ones the later one is drawn on top.
		if (isInside && (!best || area(bounds) <= area(best.widget.bounds))) best = node;
	}
	return best;
}

/**
 * The part of the canvas an interface covers, with a little room around it. Layers only group
 * other components and often span the whole screen, so they count only when there is nothing else.
 */
export function regionOf(tree, canvas, margin = 12) {
	const shown = [...tree.nodes.values()].filter(isShown);
	const visible = shown.filter(node => node.widget.type !== 0);
	const drawn = (visible.length ? visible : shown).map(node => node.widget.bounds);
	if (!drawn.length) return { x: 0, y: 0, width: canvas.width, height: canvas.height };
	const left = Math.max(0, Math.min(...drawn.map(b => b.x)) - margin);
	const top = Math.max(0, Math.min(...drawn.map(b => b.y)) - margin);
	const right = Math.min(canvas.width, Math.max(...drawn.map(b => b.x + b.width)) + margin);
	const bottom = Math.min(canvas.height, Math.max(...drawn.map(b => b.y + b.height)) + margin);
	return right > left && bottom > top
		? { x: left, y: top, width: right - left, height: bottom - top }
		: { x: 0, y: 0, width: canvas.width, height: canvas.height };
}
