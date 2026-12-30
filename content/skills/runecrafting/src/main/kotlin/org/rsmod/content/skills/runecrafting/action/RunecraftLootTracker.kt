package org.rsmod.content.skills.runecrafting.action

import jakarta.inject.Singleton
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.game.entity.Player

@Singleton
class RunecraftLootTracker {
    private var eventId = 0

    internal fun track(player: Player, locId: Int, obj: Int, count: Int) {
        eventId = if (eventId == Int.MAX_VALUE) 1 else eventId + 1
        ClientScripts.lootTrackerAddLocSource(player, locId, eventId, RUNECRAFT_LOOT_SOURCE)
        ClientScripts.lootTrackerAddLocLoot(player, locId, eventId, obj, count)
    }

    private companion object {
        const val RUNECRAFT_LOOT_SOURCE = 4
    }
}
