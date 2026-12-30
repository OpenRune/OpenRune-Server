import { render } from "preact";
import { html } from "./core/html.js";
import { server } from "./core/sources.js";
import { route } from "./core/router.js";
import { features } from "./features/index.js";
import { PageHeader } from "./shell/PageHeader.js";
import { SideNav, sideNavOpen } from "./shell/SideNav.js";
import { TopNav } from "./shell/TopNav.js";
import { ErrorBoundary } from "./ui/ErrorBoundary.js";
import { Icon } from "./ui/Icon.js";

function App() {
	const { feature, view } = route.value;
	return html`
		<a class="skip-link" href="#main" onClick=${skipToMain}>Skip to content</a>
		${server.connected.value === false && html`
			<div class="banner" role="alert">
				<${Icon} name="triangle-alert" />
				The server isn't answering. Start it with mcp enabled in game.yml, this page reconnects by itself.
			</div>
		`}
		<${TopNav} feature=${feature} />
		<div class="layout" data-side-nav=${sideNavOpen.value ? "open" : "closed"}>
			<${SideNav} current=${feature} />
			<main class="main" id="main" tabindex="-1">
				<${PageHeader} feature=${feature} view=${view} />
				<${ErrorBoundary} key=${`${feature.id}/${view.id}`} message=${`${view.title} stopped working. Reload the page to restart it.`}>
					<${view.View} />
				<//>
			</main>
		</div>
	`;
}

/** The hash belongs to the router, so the link moves focus itself. */
function skipToMain(event) {
	event.preventDefault();
	document.getElementById("main").focus();
}

function loadStyles(href) {
	return new Promise(resolve => {
		const link = document.createElement("link");
		link.rel = "stylesheet";
		link.href = href;
		link.onload = link.onerror = resolve;
		document.head.append(link);
	});
}

await Promise.all(features.map(feature => loadStyles(feature.styles)));
features.forEach(feature => feature.start());
render(html`<${App} />`, document.getElementById("app"));
