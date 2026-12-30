import { signal } from "@preact/signals";

/** null until the first request finishes. */
export const connected = signal(null);
export const clientVersion = signal("");
