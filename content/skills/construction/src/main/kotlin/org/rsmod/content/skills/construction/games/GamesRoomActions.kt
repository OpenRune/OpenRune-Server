package org.rsmod.content.skills.construction.games

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GamesRoomActions @Inject constructor(private val prizeChest: PrizeChest) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((chest, limit) in PRIZE_CHEST_LIMITS) {
            val id = PohLocResolver.requireLocId(chest, op = 1, action = "Open prize chest")
            onProtectedEvent<LocEvents.Op1>(id) { with(prizeChest) { openChest(limit) } }
        }
    }

    private companion object {
        val PRIZE_CHEST_LIMITS =
            listOf(
                "loc.poh_prize_chest_oak_closed" to 20_000,
                "loc.poh_prize_chest_teak_closed" to 50_000,
                "loc.poh_prize_chest_mag_closed" to 100_000,
            )
    }
}
