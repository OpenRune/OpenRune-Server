import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "preact/hooks";
import { html } from "../core/html.js";
import { Icon } from "./Icon.js";

const SHOWN_PER_GROUP = 50;

/**
 * A text field with a searchable list of suggestions. `load` returns groups of options
 * { value, title, note } each time the list opens. Anything may be typed unless `only` is set, in
 * which case the best match is highlighted for Enter to take. With `isPlain` it looks like a normal
 * text field and shows its list only when there is something in it.
 */
export function Combobox({ id, value, load, only, isPlain, onChange, onPick, ...rest }) {
	const [isOpen, setOpen] = useState(false);
	const [groups, setGroups] = useState(null);
	const [query, setQuery] = useState("");
	const [active, setActive] = useState(-1);
	const list = useRef(null);
	const opening = useRef(0);

	const matches = useMemo(() => filter(groups ?? [], query), [groups, query]);
	const options = matches.flatMap(group => group.options);
	const picked = groups && value && groups.flatMap(group => group.options).find(option => String(option.value) === value && option.title);

	const open = () => {
		if (isOpen) return;
		const own = ++opening.current;
		setOpen(true);
		setQuery("");
		setActive(-1);
		load().catch(() => []).then(found => { if (own === opening.current) setGroups(found); });
	};
	const close = () => {
		opening.current++;
		setOpen(false);
	};
	const pick = option => {
		onPick(option);
		close();
	};

	useEffect(() => { if (only && query) setActive(options.length ? 0 : -1); }, [query, groups]);
	useLayoutEffect(() => {
		list.current?.querySelector("[aria-selected=true]")?.scrollIntoView({ block: "nearest" });
	}, [active]);
	useLayoutEffect(() => { list.current?.scrollIntoView({ block: "nearest" }); }, [isOpen, groups]);

	const onInput = event => {
		const text = event.currentTarget.value;
		open();
		setQuery(text);
		setActive(-1);
		onChange(text);
	};
	const onKeyDown = event => {
		const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
		if (step) {
			event.preventDefault();
			if (!isOpen) open();
			else if (options.length) setActive((active + step + options.length + (active < 0 && step < 0 ? 1 : 0)) % options.length);
		} else if (event.key === "Enter" && isOpen && options[active]) {
			event.preventDefault();
			pick(options[active]);
		} else if (event.key === "Escape" && isOpen) {
			event.preventDefault();
			close();
		}
	};

	// A list with nothing to add to what was typed would only cover what comes next.
	const isTypedOut = options.length === 1 && String(options[0].value).toLowerCase() === query.trim().toLowerCase();
	const isShown = isOpen && (query || isPlain ? options.length > 0 && !isTypedOut : true);
	let index = -1;
	return html`
		<div class="combobox" onFocusOut=${event => { if (!event.currentTarget.contains(event.relatedTarget)) close(); }}>
			<input ...${rest} id=${id} class="input" type="text" role="combobox" autocomplete="off" spellcheck=${false} value=${value}
				aria-expanded=${isShown} aria-controls=${`${id}-list`} aria-autocomplete="list"
				aria-activedescendant=${options[active] ? `${id}-${active}` : null}
				onInput=${onInput} onKeyDown=${onKeyDown} onClick=${open} />
			${!isPlain && html`<${Icon} name="chevron-down" />`}
			${isShown && html`
				<div class="combobox-list" id=${`${id}-list`} role="listbox" ref=${list} onPointerDown=${event => event.preventDefault()}>
					${groups === null && html`<p class="combobox-note">Loading</p>`}
					${groups !== null && !options.length && html`
						<p class="combobox-note">Nothing to suggest right now.${only ? "" : " You can type any value."}</p>
					`}
					${matches.map(group => html`
						<div role="group" aria-label=${group.title} key=${group.title}>
							<p class="combobox-group">${group.title}</p>
							${group.options.map(option => {
								index++;
								const own = index;
								return html`
									<div id=${`${id}-${own}`} class="combobox-option" role="option" aria-selected=${own === active}
										onClick=${() => pick(option)}>
										<strong>${option.title ?? option.value}</strong>
										${option.title && html`<span>${option.value}</span>`}
										${option.note && html`<em>${option.note}</em>`}
									</div>
								`;
							})}
							${group.more > 0 && html`<p class="combobox-note">${group.more.toLocaleString()} more, keep typing to narrow them down.</p>`}
						</div>
					`)}
				</div>
			`}
			${picked && html`<p class="combobox-picked">${picked.title}</p>`}
		</div>
	`;
}

/** Keeps options holding every word, those starting with the text first. */
function filter(groups, query) {
	const text = query.trim().toLowerCase();
	const words = text.split(/[\s_]+/).filter(Boolean);
	return groups.map(({ title, options }) => {
		const found = words.length ? options.filter(option => words.every(word => searchable(option).includes(word))) : options;
		const startsWith = option => String(option.value).toLowerCase() === text ? 2 : (option.title ?? String(option.value)).toLowerCase().startsWith(text) ? 1 : 0;
		const ranked = words.length ? [2, 1, 0].flatMap(rank => found.filter(option => startsWith(option) === rank)) : found;
		return { title, options: ranked.slice(0, SHOWN_PER_GROUP), more: ranked.length - SHOWN_PER_GROUP };
	}).filter(group => group.options.length);
}

const searchTexts = new WeakMap();
function searchable(option) {
	if (!searchTexts.has(option)) searchTexts.set(option, `${option.value} ${option.title ?? ""} ${option.note ?? ""}`.toLowerCase());
	return searchTexts.get(option);
}
