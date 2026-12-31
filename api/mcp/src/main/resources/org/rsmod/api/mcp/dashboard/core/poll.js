/** Runs an async task forever, waiting between runs; a failed run never stops the loop. */
export function poll(task, intervalMs) {
	const run = async () => {
		try {
			await task();
		} catch (error) {
			console.debug("Polling failed, retrying", error);
		}
		setTimeout(run, intervalMs);
	};
	run();
}
