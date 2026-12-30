const BUSY = -32001;
let nextId = 1;

/** Another call is running, and this one was not started so as not to cut it off. */
export class BusyError extends Error {
	constructor(runningTool) {
		super(`${runningTool} is running`);
		this.runningTool = runningTool;
	}
}

export async function listTools() {
	return (await request("tools/list")).tools;
}

/** With force, a call that is still running is stopped to make way for this one. */
export function callTool(name, args, { force = false, quiet = false } = {}) {
	return request("tools/call", {
		name,
		arguments: args,
		_meta: { "openrune/dashboard": true, "openrune/force": force, "openrune/quiet": quiet },
	});
}

/** Runs a tool for the page itself: no entry in the activity log, a failure is thrown. */
export async function read(name, args = {}) {
	const { content: [item], isError } = await callTool(name, args, { quiet: true });
	if (isError) throw new Error(item.text);
	return item.type === "image" ? `data:${item.mimeType};base64,${item.data}` : JSON.parse(item.text);
}

export const cancelCall = () => send({ method: "notifications/cancelled" });

async function request(method, params) {
	const { result, error } = await (await send({ id: nextId++, method, params })).json();
	if (error?.code === BUSY) throw new BusyError(error.data.runningTool);
	if (error) throw new Error(error.message);
	return result;
}

const send = message => fetch("/mcp", {
	method: "POST",
	headers: { "Content-Type": "application/json" },
	body: JSON.stringify({ jsonrpc: "2.0", ...message }),
});
