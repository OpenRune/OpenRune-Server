const TIMEOUT_MS = 5000;

/** The data at a path of a source, null while that source is not running. */
export async function getJson(source, path) {
	try {
		const response = await fetch(source.path + path, { signal: AbortSignal.timeout(TIMEOUT_MS) });
		if (!response.ok) throw new Error(`${path} answered ${response.status}`);
		const data = response.status === 204 ? null : await response.json();
		source.connected.value = data !== null;
		return data;
	} catch (error) {
		source.connected.value = false;
		throw error;
	}
}
