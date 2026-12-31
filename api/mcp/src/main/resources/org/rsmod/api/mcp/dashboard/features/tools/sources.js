import { loadNames } from "../../core/names.js";
import { read } from "../../core/mcp.js";

/**
 * Where a field's choices come from. A source gets the form as typed so far and returns groups of
 * options { value, title, note, fill }, where fill holds other fields the choice also answers.
 */
export const SOURCES = {
	npcNames: async () => inGame(byName(await npcs(), npc => ({ value: npc.name, note: near(npc) }))),
	npcIndexes: async () => inGame((await npcs()).map(npc => ({ value: npc.index, title: npc.name, note: near(npc) }))),
	npcOptions: async draft => inGame(optionsOf((await npcs()).filter(npc => matches(npc, draft.npcIndex, npc.index, draft.npcName)))),
	npcs: () => named("npcs"),

	playerNames: async () => inGame((await players()).map(player => ({ value: player.name, note: player.isLocal ? "You" : near(player) }))),
	actorNames: async () => inGame(byName(
		(await Promise.all([npcs(), players()])).flat(), actor => ({ value: actor.name, note: actor.isLocal ? "You" : near(actor) }))),

	objectNames: async () => inGame(byName(await objects(), object => ({ value: object.name, note: near(object) }))),
	objectsNearby: async () => inGame((await objects()).map(toObjectOption)),
	usableObjects: async () => inGame((await objects()).filter(isUsable).map(toObjectOption)),
	usableObjectNames: async () => inGame(byName((await objects()).filter(isUsable), object => ({ value: object.name, note: near(object) }))),
	objects: async () => [...await SOURCES.objectsNearby(), ...await named("objects")],
	objectOptions: async draft => inGame(optionsOf(
		(await objects()).filter(object => matches(object, draft.objectId, object.objectId, draft.nameFilter)))),

	groundItems: async () => inGame((await groundItems()).map(item => ({
		value: item.itemId, title: item.name, note: near(item), fill: tileOf(item),
	}))),
	groundItemNames: async () => inGame(byName(await groundItems(), item => ({ value: item.name, note: near(item) }))),

	inventoryItems: async () => inGame(itemIds(await container(INVENTORY)), "In your inventory"),
	inventoryNames: async () => inGame(itemNames(await container(INVENTORY)), "In your inventory"),
	inventoryOptions: async draft => inGame(optionsOf(
		(await container(INVENTORY)).filter(item => matches(item, draft.itemId, item.itemId, draft.itemName)), "inventoryActions")),
	bankItems: async draft => inGame(itemIds(await bankSide(draft)), "On this side of the bank"),
	bankNames: async draft => inGame(itemNames(await bankSide(draft)), "On this side of the bank"),
	shopItems: async draft => inGame(itemIds(await shopSide(draft)), "On this side of the shop"),
	shopNames: async draft => inGame(itemNames(await shopSide(draft)), "On this side of the shop"),
	items: async () => [...await SOURCES.inventoryItems(), ...await named("items")],

	dialogueOptions: async () => inGame(((await fromGame("get_dialogue")).options ?? []).map(({ option, text }) => ({ value: option, title: text }))),
	attackStyles: async () => inGame(((await fromGame("get_attack_style")).styles ?? []).filter(({ name }) => name).map(({ index, name }) => ({ value: index, title: name }))),
	spells: async () => inGame(byName((await fromGame("list_spells")).spells ?? [], ({ name }) => ({ value: name }))),
	quests: async () => inGame(((await fromGame("list_quests")).quests ?? []).map(({ name, state }) => ({ value: name, note: state }))),
	worlds: async () => inGame(((await fromGame("list_worlds")).worlds ?? []).map(({ id, activity, players: count }) => ({ value: id, title: activity, note: `${count} players` }))),
	position: async () => {
		const { worldX, worldY, plane } = await fromGame("get_client_state");
		return inGame(worldX === undefined ? [] : [{ value: worldX, title: "Where you stand", note: `${worldX}, ${worldY}`, fill: { y: worldY, fromY: worldY, plane } }]);
	},
	/**
	 * Tiles worth going to: beside a thing, on the side facing the player. Its own tile will not do,
	 * as walking is a click on the tile and would attack, climb or pick up what is on it.
	 */
	places: async () => {
		const [me, things] = await Promise.all([fromGame("get_client_state"), nearbyThings()]);
		return inGame(things.filter(thing => thing.distance > 1).map(thing => {
			const x = thing.worldX + Math.sign(me.worldX - thing.worldX);
			const y = thing.worldY + Math.sign(me.worldY - thing.worldY);
			return { value: x, title: `Next to ${thing.name}`, note: `${near(thing)}, ${x}, ${y}`, fill: { y, plane: thing.plane } };
		}), "Around you");
	},
	tiles: async () => [
		...await SOURCES.position(),
		...inGame((await nearbyThings()).map(thing => ({
			value: thing.worldX, title: thing.name, note: whereabouts(thing), fill: tileOf(thing),
		})), "Around you"),
	],

	interfaces: async () => {
		const [names, open] = await Promise.all([loadNames("interfaces"), openInterfaces()]);
		return [
			...inGame(open.map(id => ({ value: id, title: names[id]?.name })), "Open right now"),
			{ title: "All interfaces", options: Object.entries(names).map(([id, { name }]) => ({ value: id, title: name })) },
		];
	},
	components: async () => {
		const [names, open] = await Promise.all([loadNames("interfaces"), openInterfaces()]);
		const partsOf = id => Object.entries(names[id]?.components ?? {}).map(([child, part]) => ({
			value: id * 65536 + Number(child), title: `${names[id].name}:${part}`,
		}));
		return [
			...inGame(open.flatMap(partsOf), "Open right now"),
			{ title: "All components", options: Object.keys(names).flatMap(partsOf) },
		];
	},

	vars: async ({ type }) => {
		const list = { varbit: "varbits", varp: "varps", varcint: "varclients", varcstr: "varclients" }[type];
		return list ? named(list) : [];
	},
	columns: async ({ table }) => {
		const columns = (await loadNames("dbtables"))[table]?.columns ?? {};
		return [{ title: "Columns of this table", options: Object.entries(columns).map(([index, name]) => ({ value: index, title: name })) }];
	},
	dbtables: async () => [{
		title: "All tables", options: Object.entries(await loadNames("dbtables")).map(([id, { name }]) => ({ value: id, title: name })),
	}],
	animations: async (draft, tool) => named(tool.name === "wait_for" && draft.condition === "spotanim" ? "spotanims" : "animations"),
	spotanims: () => named("spotanims"),
	sprites: () => named("sprites"),
	inventories: async () => [
		{ title: "Common", options: [[93, "Inventory"], [94, "Worn equipment"], [95, "Bank"]].map(([value, title]) => ({ value, title })) },
		...await named("inventories"),
	],
};

const INVENTORY = 93;
const BANK = 95;

const npcs = async () => (await fromGame("list_npcs", { maxResults: 200 })).npcs ?? [];
const players = async () => (await fromGame("list_players", { maxResults: 200 })).players ?? [];
const objects = async () => ((await fromGame("list_objects", { maxResults: 1000 })).objects ?? []).filter(({ name }) => name);
const groundItems = async () => (await fromGame("list_ground_items", { maxResults: 200 })).items ?? [];
async function nearbyThings() {
	const found = await Promise.all([npcs(), players(), objects().then(all => all.filter(isUsable)), groundItems()]);
	return found.flat().filter(thing => thing.name && !thing.isLocal && thing.worldX !== undefined).sort((a, b) => a.distance - b.distance);
}
const container = async inventoryId => ((await fromGame("get_inventory", { inventoryId })).items ?? []).filter(({ itemId }) => itemId >= 0);
const openInterfaces = async () => (await fromGame("list_interfaces")).visibleInterfaceIds ?? [];

const bankSide = ({ side }) => container(side === "inventory" ? INVENTORY : BANK);
const shopSide = async ({ side }) => side === "inventory" ? container(INVENTORY) : (await fromGame("list_shop")).stock ?? [];

/** Outside the game, or with no bank or shop open, there is simply nothing to offer. */
const fromGame = (tool, args) => read(tool, args).catch(() => ({}));

const inGame = (options, title = "In the game now") => options.length ? [{ title, options }] : [];

const named = async list => [{ title: "By name", options: await namedOptions(list) }];

const byList = new Map();
async function namedOptions(list) {
	const names = await loadNames(list);
	if (!byList.has(list)) byList.set(list, Object.entries(names).map(([id, name]) => ({ value: id, title: name })));
	return byList.get(list);
}

const near = ({ distance }) => distance === undefined ? undefined : distance === 1 ? "1 tile away" : `${distance} tiles away`;
const whereabouts = thing => `${near(thing)}, ${thing.worldX}, ${thing.worldY}`;
const isUsable = ({ actions }) => actions?.length > 0;
const toObjectOption = object => ({ value: object.objectId, title: object.name, note: whereabouts(object), fill: tileOf(object) });
const tileOf = ({ worldX, worldY, plane }) => ({ x: worldX, y: worldY, plane });

/** The nearest of several things with the same name, which is also the one the tools pick. */
function byName(things, toOption) {
	const seen = new Map();
	for (const thing of things) if (thing.name && !seen.has(thing.name)) seen.set(thing.name, toOption(thing));
	return [...seen.values()];
}

const itemIds = items => byName(items, item => ({ value: item.itemId, title: item.name }));
const itemNames = items => byName(items, item => ({ value: item.name }));

/** Whether a thing is the one named in the form. With nothing chosen yet, everything counts. */
function matches(thing, wantedId, id, wantedName) {
	if (wantedId) return String(id) === wantedId.trim();
	return !wantedName || (thing.name ?? "").toLowerCase().includes(wantedName.trim().toLowerCase());
}

function optionsOf(things, field = "actions") {
	const options = new Map();
	for (const thing of things) {
		for (const action of thing[field] ?? []) if (action && !options.has(action)) options.set(action, { value: action, note: thing.name });
	}
	return [...options.values()];
}
