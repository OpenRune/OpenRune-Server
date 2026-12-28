package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid

class PlunderLoot
@Inject
constructor(
    private val runs: PlunderRuns,
    private val random: GameRandom,
    private val objRepo: ObjRepository,
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
) {
    /** UNVERIFIED: an artefact that does not fit into the inventory lands on the floor. */
    fun ProtectedAccess.takeArtefact(artefacts: List<ItemServerType>) {
        invAddOrDrop(objRepo, random.pick(artefacts).internalName)
    }

    /**
     * Chests and sarcophagi may hold the sceptre instead of an artefact. Finding it ends the run, so
     * callers must stop when this returns true.
     */
    suspend fun ProtectedAccess.findSceptre(room: PyramidPlunderRoomRow): Boolean {
        if (random.of(room.sceptreChance) != 0) return false
        if (plunderersIn(room).any { it != player }) annoyGuardian(coords)
        with(runs) { leave() }
        val carried = invAddOrDrop(objRepo, SCEPTRE, coords = PlunderRooms.OUTSIDE)
        CollectionLog.grant(player, SCEPTRE)
        if (carried) {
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
        return true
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
        playerList.filter { it.plunderRoomNumber == room.number }

    companion object {
        const val ANNOYED_GUARDIAN = "npc.ntk_mummy_guardian_dummy"
        private const val SCEPTRE = "obj.pharaohs_sceptre"
        private const val GUARDIAN_REFILL_TICKS = 4
        private const val GUARDIAN_LIFETIME = 7
    }
}
