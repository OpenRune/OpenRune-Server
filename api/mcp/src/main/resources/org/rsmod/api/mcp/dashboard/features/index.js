import { activity } from "./activity/index.js";
import { interfaces } from "./interfaces/index.js";
import { tools } from "./tools/index.js";

/**
 * Every area of the dashboard. A feature is { id, title, icon, styles, views, start() }, where each
 * view is a tab { id, title, icon, View }. Optional TopBar and Actions components fill the top
 * navigation and the page header.
 */
export const features = [activity, tools, interfaces];
