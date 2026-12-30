import { signal } from "@preact/signals";

/**
 * The two sides of the game this dashboard shows. The client's own MCP server is reached through
 * the game server, which passes on everything below client/.
 */
export const server = createSource("server", "Server", "");
export const client = createSource("client", "Client", "client/");

export const sources = [server, client];

function createSource(id, title, path) {
	return {
		id,
		title,
		path,
		/** null until the first request finishes. */
		connected: signal(null),
		version: signal(""),
		/** Whether tools can be run from here without cutting off a call the AI is waiting for. */
		canRun: signal(false),
	};
}
