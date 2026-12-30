export const KINDS = [
	{ id: "read", title: "Reads", single: "Read", icon: "eye" },
	{ id: "action", title: "Actions", single: "Action", icon: "mouse-pointer-click" },
	{ id: "wait", title: "Waits", single: "Wait", icon: "timer" },
	{ id: "screenshot", title: "Screenshots", single: "Screenshot", icon: "camera" },
];

const SCREENSHOT = /(^|_)screenshot$/;
const WAIT = /^wait_/;
const ACTION = new RegExp([
	"^(act|logout|run_batch|widget_op)$",
	"^(cast|clear|click|continue|drag|enter|hop|hover|interact|invoke|mark|pickup|press|select|set|toggle|type|use|walk)(_|$)",
	"_action$",
].join("|"));

/** Tools may say themselves whether they only read. For the others the name has to do. */
export function kindOf(tool, readOnly) {
	if (readOnly !== undefined) return readOnly ? "read" : "action";
	if (SCREENSHOT.test(tool)) return "screenshot";
	if (WAIT.test(tool)) return "wait";
	return ACTION.test(tool) ? "action" : "read";
}
