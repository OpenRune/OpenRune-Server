import { useSignal } from "@preact/signals";
import { html } from "../../core/html.js";
import { currentId, linkTo, selected } from "./inspector.js";
import { nodeAt, regionOf } from "./widgets.js";

/** The interface cut out of the screenshot. Pointing finds a component, clicking selects it. */
export function Preview({ shot: { tree, image, canvas } }) {
	const hovered = useSignal(null);
	const region = regionOf(tree, canvas);
	const toCanvas = event => {
		const box = event.currentTarget.getBoundingClientRect();
		return [
			region.x + (event.clientX - box.left) / box.width * region.width,
			region.y + (event.clientY - box.top) / box.height * region.height,
		];
	};
	const select = event => {
		const node = nodeAt(tree, ...toCanvas(event));
		if (node) location.hash = linkTo(currentId.value, node.key);
	};
	const hoveredNode = hovered.value && tree.nodes.get(hovered.value);
	return html`
		<div class="preview" style=${{ aspectRatio: `${region.width} / ${region.height}`, "--width": `${region.width}px`, "--ratio": region.width / region.height }}
			onPointerMove=${event => { hovered.value = nodeAt(tree, ...toCanvas(event))?.key ?? null; }}
			onPointerLeave=${() => { hovered.value = null; }} onClick=${select}>
			<img src=${image} alt="Screenshot of the interface" draggable=${false} style=${{
				width: `${canvas.width / region.width * 100}%`,
				left: `${-region.x / region.width * 100}%`,
				top: `${-region.y / region.height * 100}%`,
			}} />
			${hoveredNode && hoveredNode !== selected.value && html`<${Outline} node=${hoveredNode} region=${region} />`}
			${selected.value && html`<${Outline} node=${selected.value} region=${region} isSelected />`}
		</div>
		<p class="preview-hint">
			${hoveredNode ? describe(hoveredNode) : "Point at the picture to find a component, click to select it."}
		</p>
	`;
}

function describe({ name, widget: { bounds } }) {
	return `${name}, ${bounds.width} x ${bounds.height} at ${bounds.x}, ${bounds.y}`;
}

function Outline({ node, region, isSelected }) {
	const { bounds } = node.widget;
	if (!bounds) return null;
	return html`
		<div class="outline" data-selected=${isSelected || null} style=${{
			left: `${(bounds.x - region.x) / region.width * 100}%`,
			top: `${(bounds.y - region.y) / region.height * 100}%`,
			width: `${bounds.width / region.width * 100}%`,
			height: `${bounds.height / region.height * 100}%`,
		}}></div>
	`;
}
