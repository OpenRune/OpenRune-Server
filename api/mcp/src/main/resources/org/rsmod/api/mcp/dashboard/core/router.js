import { computed, signal } from "@preact/signals";
import { features } from "../features/index.js";

const hash = signal(location.hash);
addEventListener("hashchange", () => { hash.value = location.hash; });

export const linkTo = (feature, view) => `#/${feature.id}/${view.id}`;

/** What the address names, e.g. #/activity/timeline or #/tools/run/walk_to with an item at the end. */
export const route = computed(() => {
	const [, featureId, viewId, item] = hash.value.split("/");
	const feature = features.find(({ id }) => id === featureId) ?? features[0];
	const view = feature.views.find(({ id }) => id === viewId) ?? feature.views[0];
	return { feature, view, item };
});
