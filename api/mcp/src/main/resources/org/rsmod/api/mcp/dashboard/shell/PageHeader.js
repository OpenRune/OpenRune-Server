import { html } from "../core/html.js";
import { linkTo } from "../core/router.js";
import { Icon } from "../ui/Icon.js";

export function PageHeader({ feature, view }) {
	return html`
		<header class="page-header">
			<nav class="breadcrumbs" aria-label="Breadcrumbs">
				<span>Developer Tools</span><span aria-hidden="true">/</span>
				<a href=${linkTo(feature, feature.views[0])}>${feature.title}</a>
			</nav>
			<div class="page-title">
				<h1>${feature.title}</h1>
				${feature.Actions && html`<${feature.Actions} />`}
			</div>
			${feature.views.length > 1 && html`
				<nav class="tabs" aria-label=${`${feature.title} views`}>
					${feature.views.map(item => html`
						<a key=${item.id} href=${linkTo(feature, item)} aria-current=${item === view ? "page" : null}>
							<${Icon} name=${item.icon} />${item.title}
						</a>
					`)}
				</nav>
			`}
		</header>
	`;
}
