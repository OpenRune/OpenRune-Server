package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Singleton
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.game.entity.Player

@Singleton
class HunterLootTracker {
    private var eventId = 0

    internal fun track(
        player: Player,
        source: Int,
        items: List<Pair<String, Int>>,
        kind: Int = HUNTER_LOOT_SOURCE,
    ) {
        eventId = if (eventId == Int.MAX_VALUE) 1 else eventId + 1
        ClientScripts.lootTrackerAddCustomSource(player, source, eventId, kind)
        for ((obj, count) in items) {
            ClientScripts.lootTrackerAddCustomLoot(player, source, eventId, obj.asRSCM(RSCMType.OBJ), count)
        }
    }

    internal fun trackNpc(player: Player, npc: Int, kind: Int, items: List<Pair<Int, Int>>) {
        eventId = if (eventId == Int.MAX_VALUE) 1 else eventId + 1
        ClientScripts.lootTrackerAddNpcSource(player, npc, eventId, kind)
        for ((obj, count) in items) {
            ClientScripts.lootTrackerAddLoot(player, npc, eventId, obj, count)
        }
    }

    private companion object {
        const val HUNTER_LOOT_SOURCE = 7
    }

    internal fun trackObj(player: Player, source: String, obj: String, count: Int) {
        eventId = if (eventId == Int.MAX_VALUE) 1 else eventId + 1
        val sourceId = source.asRSCM(RSCMType.OBJ)
        ClientScripts.lootTrackerAddObjSource(player, sourceId, eventId, HUNTER_LOOT_SOURCE)
        ClientScripts.lootTrackerAddObjLoot(player, sourceId, eventId, obj.asRSCM(RSCMType.OBJ), count)
    }
}
