package org.rsmod.content.skills.crafting.rings

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.table.AncientRingRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AncientRingScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (row in AncientRingRow.all()) {
            onOpHeldU("obj.chisel", row.oldRing.internalName) { breakDownRing(row) }
            onOpHeldU(row.oldIcon.internalName, row.vestige.internalName) { combineIcon(row) }
            onOpLocCategoryU("category.furnace", row.icon.internalName) { craftRing(row) }

            onOpHeld1(row.oldIcon) { inspect(row.oldIcon.internalName, OLD_ICON_TEXT) }
            onOpHeld1(row.vestige) { inspect(row.vestige.internalName, VESTIGE_TEXT) }
            onOpHeld1(row.icon) { inspect(row.icon.internalName, ICON_TEXT) }
        }
        onOpLocCategoryU("category.furnace", CHROMIUM_INGOT) { craftHeldRing() }
    }

    private suspend fun ProtectedAccess.inspect(obj: String, text: String) = objbox(obj, text)

    private companion object {
        private const val OLD_ICON_TEXT =
            "It's an icon from an old ring. With the help of a Fremennik, you might be able to " +
                "combine it with something else."
        private const val VESTIGE_TEXT =
            "It's an ancient vestige filled with power. You might be able to combine it with " +
                "something else."
        private const val ICON_TEXT =
            "It's an ancient icon filled with power. You might be able to use it to craft a " +
                "powerful ring."
    }
}
