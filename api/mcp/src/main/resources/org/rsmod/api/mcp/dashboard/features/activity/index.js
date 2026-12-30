import { poll } from "../../core/poll.js";
import { sources } from "../../core/sources.js";
import { refresh } from "./calls.js";
import { ListView } from "./ListView.js";
import { SummaryView } from "./SummaryView.js";
import { TimelineView } from "./TimelineView.js";
import { Actions, TopBar } from "./TopBar.js";
import { whenFilled } from "./EmptyState.js";

export const activity = {
	id: "activity",
	title: "Activity",
	icon: "activity",
	styles: new URL("./activity.css", import.meta.url).href,
	views: [
		{ id: "list", title: "List", icon: "list", View: whenFilled(ListView) },
		{ id: "timeline", title: "Timeline", icon: "chart-gantt", View: whenFilled(TimelineView) },
		{ id: "summary", title: "Summary", icon: "globe", View: whenFilled(SummaryView) },
	],
	TopBar,
	Actions,
	start: () => sources.forEach(source => poll(() => refresh(source), 800)),
};
