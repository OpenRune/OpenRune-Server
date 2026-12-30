import { client } from "./sources.js";

/** Name lists that come with the client. Some are megabytes, so each loads when first needed. */
const lists = new Map();

export function loadNames(list) {
	if (!lists.has(list)) {
		lists.set(list, fetch(`${client.path}names/${list}.json`).then(response => {
			if (response.status !== 200) throw new Error(`No names for ${list}`);
			return response.json();
		}).catch(error => {
			lists.delete(list);
			throw error;
		}));
	}
	return lists.get(list);
}
