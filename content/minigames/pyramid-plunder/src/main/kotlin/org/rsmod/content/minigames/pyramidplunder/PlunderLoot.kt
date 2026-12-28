package org.rsmod.content.minigames.pyramidplunder

import dtx.core.ArgMap
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid

class PlunderLoot
@Inject
constructor(
    private val runs: PlunderRuns,
    private val delivery: LootDelivery,
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
    private val dropTables: DropTableRegistry,
) {
    private val tables = PlunderContainer.entries.associateWith { container ->
        PlunderRooms.numbers.associateWith { room -> dropTable(container.lootKey(room)) }
    }

    private fun dropTable(key: String): PlunderDropTable =
        checkNotNull(dropTables.forLoc(key)) { "Missing drop table: $key" }

    /**
     * Hands over what is in the container. Finding the sceptre ends the run, so callers must stop
     * when this returns false.
     */
    suspend fun ProtectedAccess.loot(
        container: PlunderContainer,
        loc: String,
        room: PyramidPlunderRoomRow,
    ): Boolean {
        val table = tables.getValue(container).getValue(room.number)
        val drops = table.roll(player, ArgMap()).toDropList()
        // UNVERIFIED: an artefact that does not fit into the inventory lands on the floor.
        if (drops.none { it.obj == SCEPTRE }) {
            delivery.give(player, LootSource.Loc(loc), drops)
            return true
        }
        if (plunderersIn(room).any { it != player }) annoyGuardian(coords)
        with(runs) { leave() }
        val received =
            delivery.give(player, LootSource.Loc(loc), drops, coords = PlunderRooms.OUTSIDE)
        if (received.all { it.inventory != null }) {
            objbox(SCEPTRE, "You have found the Pharaoh's Sceptre.")
        } else {
            objbox(
                SCEPTRE,
                "You find a golden sceptre but don't have space to carry it. Clear some space in " +
                    "your pack and pick the sceptre up, if you want it...",
            )
        }
        guardianSays(
            "You have found my Master's Sceptre - You have been here long enough. Begone.",
        )
        return false
    }

    /** The guardian storms into the room and complains, then refills its urns for the others. */
    private fun annoyGuardian(coords: CoordGrid) {
        val guardian = Npc(ANNOYED_GUARDIAN, coords)
        guardian.respawns = false
        npcRepo.add(guardian, GUARDIAN_LIFETIME)
        guardian.say("Grrr! Someone has found the Pharaoh's sceptre!")
        guardian.aiTimer(GUARDIAN_REFILL_TICKS)
    }

    fun refillUrns(guardian: Npc) {
        guardian.say("Right! That's it. I'm clearing all the urns and refilling them now.")
        val room = PlunderRooms.at(guardian.coords) ?: return
        plunderersIn(room).forEach { it.refillUrns() }
    }

    private fun plunderersIn(room: PyramidPlunderRoomRow): List<Player> =
        playerList.filter { it.plunderRoom == room }

    companion object {
        const val ANNOYED_GUARDIAN = "npc.ntk_mummy_guardian_dummy"
        private const val GUARDIAN_REFILL_TICKS = 4
        private const val GUARDIAN_LIFETIME = 7
    }
}
