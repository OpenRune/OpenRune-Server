/** Name lists made by the build from RuneLite's constants. Some are megabytes, so each loads when first needed. */
const lists = new Map();

export function loadNames(list) {
	if (!lists.has(list)) {
		lists.set(list, fetch(new URL(`../names/${list}.json`, import.meta.url)).then(response => {
			if (!response.ok) throw new Error(`No names for ${list}`);
			return response.json();
		}).catch(error => {
			lists.delete(list);
			throw error;
		}));
	}
	return lists.get(list);
}
