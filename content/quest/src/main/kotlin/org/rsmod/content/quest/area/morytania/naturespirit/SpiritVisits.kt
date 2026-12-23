package org.rsmod.content.quest.area.morytania.naturespirit

import jakarta.inject.Inject
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/** Filliman shows himself to one player at a time. */
class SpiritVisits @Inject constructor(private val npcRepo: NpcRepository) {
    fun find(player: Player): Npc? =
        npcRepo.findAll(ZoneKey.from(player.coords), ZONE_RADIUS).firstOrNull { npc ->
            npc.isSpawnOwnedBy(player) && npc.visType.gameval in FORMS
        }

    fun summon(player: Player, form: String, coords: CoordGrid, ticks: Int): Npc {
        val spirit = Npc(form, coords)
        npcRepo.add(spirit, ticks)
        spirit.assignSpawnOwner(player, player.currentMapClock)
        return spirit
    }

    internal companion object {
        const val GHOST = "npc.filliman_tarlock_spirit"
        const val NATURE_SPIRIT = "npc.filliman_tarlock_ns"
        val FORMS = listOf(GHOST, NATURE_SPIRIT)

        private const val ZONE_RADIUS = 2
    }
}
