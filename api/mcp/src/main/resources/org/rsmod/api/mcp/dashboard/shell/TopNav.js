import { html } from "../core/html.js";
import { sources } from "../core/sources.js";
import { Button } from "../ui/Button.js";
import { Lozenge } from "../ui/Lozenge.js";
import { sideNavOpen } from "./SideNav.js";

export function TopNav({ feature }) {
	return html`
		<header class="top-nav">
			<div class="top-nav-start">
				<${Button} variant="subtle" icon="panel-left" aria-label="Toggle side navigation" aria-expanded=${sideNavOpen.value}
					onClick=${() => { sideNavOpen.value = !sideNavOpen.value; }} />
				<a class="product" href="#/"><img src="icon.svg" alt="" width="24" height="24" /><span>OpenRune</span></a>
			</div>
			<div class="top-nav-center">${feature.TopBar && html`<${feature.TopBar} />`}</div>
			<div class="top-nav-end" role="status">
				${sources.map(source => html`<${Connection} key=${source.id} source=${source} />`)}
			</div>
		</header>
	`;
}

function Connection({ source: { title, connected, version } }) {
	if (connected.value) return html`<span title=${`Version ${version.value}`}><${Lozenge} tone="success">${title}<//></span>`;
	return html`<${Lozenge}>${title} ${connected.value === null ? "connecting" : "off"}<//>`;
}
