import { signal } from "@preact/signals";
import { html } from "../core/html.js";
import { linkTo } from "../core/router.js";
import { features } from "../features/index.js";
import { Icon } from "../ui/Icon.js";

const wideScreen = matchMedia("(min-width: 1024px)");
export const sideNavOpen = signal(wideScreen.matches);
wideScreen.addEventListener("change", () => { sideNavOpen.value = wideScreen.matches; });

/** On narrow screens the navigation lies over the page and leaves once a choice is made. */
function closeOverlay() {
	if (!wideScreen.matches) sideNavOpen.value = false;
}

export function SideNav({ current }) {
	if (!sideNavOpen.value) return null;
	return html`
		<div class="side-nav-backdrop" onClick=${closeOverlay}></div>
		<nav class="side-nav" aria-label="Side navigation">
			<div class="project">
				<span class="project-avatar"><${Icon} name="terminal" size=${18} /></span>
				<div><strong>Developer Tools</strong><span>Server and client</span></div>
			</div>
			${features.map(feature => html`
				<a key=${feature.id} class="side-nav-item" href=${linkTo(feature, feature.views[0])}
					aria-current=${feature === current ? "page" : null} onClick=${closeOverlay}>
					<${Icon} name=${feature.icon} />${feature.title}
				</a>
			`)}
		</nav>
	`;
}
