package org.rsmod.content.skills.construction.games

import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.games.GamesRoom.openPrizeChest
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GamesRoomActions : PluginScript() {

    override fun ScriptContext.startup() {
        for ((locName, tier) in PRIZE_CHEST_TIERS) {
            val id = PohLocResolver.requireLocId(locName, op = 1, action = "Open prize chest")
            onProtectedEvent<LocEvents.Op1>(id) { openPrizeChest(tier) }
        }
    }

    private companion object {
        val PRIZE_CHEST_TIERS =
            listOf(
                "loc.poh_prize_chest_oak_closed" to 1,
                "loc.poh_prize_chest_teak_closed" to 2,
                "loc.poh_prize_chest_mag_closed" to 3,
            )
    }
}
