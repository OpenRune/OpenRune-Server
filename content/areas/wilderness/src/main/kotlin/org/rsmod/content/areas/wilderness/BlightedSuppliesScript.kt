package org.rsmod.content.areas.wilderness

import org.rsmod.api.area.checker.BlightedSupplyAreas
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onPlayerAreaEntered
import org.rsmod.api.script.onPlayerAreaExited
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BlightedSuppliesScript : PluginScript() {
    private var Player.blightedItemsAllowed by boolVarBit("varbit.blighted_items_allowed")

    override fun ScriptContext.startup() {
        for (area in BlightedSupplyAreas.NAMES) {
            onPlayerAreaEntered(area) { player.updateBlightedArea() }
            onPlayerAreaExited(area) { player.updateBlightedArea() }
        }
    }

    private fun Player.updateBlightedArea() {
        blightedItemsAllowed = BlightedSupplyAreas.isActiveFor(this)
    }
}
