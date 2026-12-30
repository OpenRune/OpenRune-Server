/** Turns form text into the argument a tool expects, and back. */
const PARSERS = {
	integer: text => /^[+-]?\d+$/.test(text) && Number.isSafeInteger(Number(text)) ? Number(text) : fail("Enter a whole number."),
	number: text => Number.isFinite(Number(text)) ? Number(text) : fail("Enter a number."),
	boolean: text => text === "true",
	array: text => parseJson(text, Array.isArray, 'Enter a JSON list, for example ["one", "two"].'),
	object: text => parseJson(text, isObject, 'Enter a JSON object, for example {"x": 3222}.'),
};

export const toText = value => typeof value === "string" ? value : JSON.stringify(value);

/** Empty fields are left out, so the tool falls back to its own defaults. */
export function readDraft(fields, draft) {
	const args = {};
	const errors = {};
	for (const { name, type, required } of fields) {
		const text = draft[name] ?? "";
		if (!text.trim()) {
			if (required) errors[name] = "This field is required.";
			continue;
		}
		try {
			args[name] = PARSERS[type] ? PARSERS[type](text.trim()) : text;
		} catch (error) {
			errors[name] = error.message;
		}
	}
	return { args, errors };
}

const isObject = value => value !== null && typeof value === "object" && !Array.isArray(value);

function parseJson(text, isValid, message) {
	let value;
	try {
		value = JSON.parse(text);
	} catch {
		fail(message);
	}
	return isValid(value) ? value : fail(message);
}

function fail(message) {
	throw new Error(message);
}
