package org.rsmod.content.skills.construction.games

import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GamesRoomActions @Inject constructor(private val prizeChest: PrizeChest) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((chest, limit) in PohEnums.poh_prize_chest_limits.filterValuesNotNull()) {
            val id = PohLocResolver.requireLocId(chest, op = 1, action = "Open prize chest")
            onProtectedEvent<LocEvents.Op1>(id) { with(prizeChest) { openChest(limit) } }
        }
    }
}
