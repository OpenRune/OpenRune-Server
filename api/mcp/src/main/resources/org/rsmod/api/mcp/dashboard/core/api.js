import { connected } from "./connection.js";

const TIMEOUT_MS = 5000;

export async function getJson(path) {
	let response;
	try {
		response = await fetch(path, { signal: AbortSignal.timeout(TIMEOUT_MS) });
	} catch (error) {
		connected.value = false;
		throw error;
	}
	if (!response.ok) throw new Error(`${path} answered ${response.status}`);
	const data = await response.json();
	connected.value = true;
	return data;
}
