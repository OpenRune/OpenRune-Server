package org.rsmod.content.bosses.corp

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.isInCombat
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocShape
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorpLair
@Inject
constructor(
    private val followers: PetFollowers,
    private val locRepo: LocRepository,
    private val players: PlayerList,
    private val hud: CorpDamageHud,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1(Corp.CAVE_ENTRANCE) { enterCave() }
        onOpLoc1(Corp.PASSAGE) { enterLair(it.loc.coords.z) }
        onOpLoc2(Corp.PASSAGE) { peek(it.loc.coords.z) }
        onOpLoc1(Corp.CAVE_EXIT) { leaveCave() }
        onArea(LAIR_AREA) {
            hud.open(player)
            if (player.coords.z < IRONMAN_Z_OFFSET) brazierOn()
        }
        onAreaExit(LAIR_AREA) { onLairExit() }
    }

    private suspend fun ProtectedAccess.enterCave() {
        if (player.isInCombat()) {
            mes(IN_COMBAT_MESSAGE)
            return
        }
        if (followers.hasFollower(player)) {
            mes(PET_REFUSAL_MESSAGE)
            return
        }
        val destination =
            if (player.isAnyIronman && player.combatLevel >= Corp.IRONMAN_COMBAT_REQUIREMENT) {
                Corp.IRONMAN_LOBBY
            } else {
                Corp.PUBLIC_LOBBY
            }
        telejump(destination, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.enterLair(locZ: Int) {
        val destination =
            if (isIronmanSide(locZ)) Corp.IRONMAN_DOOR_ARRIVAL else Corp.PUBLIC_DOOR_ARRIVAL
        telejump(destination, TeleportType.Exempt)
    }

    private fun ProtectedAccess.peek(locZ: Int) {
        val room = if (isIronmanSide(locZ)) CorpRoom.IRONMAN else CorpRoom.PUBLIC
        val occupied =
            players.any { it.coords.let(room::inBossRoom) && it.hitpoints > 0 }
        mes(if (occupied) PEEK_OCCUPIED_MESSAGE else PEEK_EMPTY_MESSAGE)
    }

    private suspend fun ProtectedAccess.leaveCave() {
        telejump(Corp.WILDERNESS_EXIT, TeleportType.Exempt)
    }

    private fun ProtectedAccess.onLairExit() {
        hud.close(player)
        if (player.coords.z < IRONMAN_Z_OFFSET) {
            brazierOffIfEmpty()
        }
    }

    private fun brazierOn() {
        if (locRepo.findLoc(Corp.BRAZIER_TILE, Corp.BRAZIER_ON)) return
        changeBrazier(Corp.BRAZIER_ON)
    }

    private fun brazierOffIfEmpty() {
        val occupied = players.any { it.coords.let(CorpRoom.PUBLIC::inBossRoom) && it.hitpoints > 0 }
        if (occupied) return
        if (!locRepo.findLoc(Corp.BRAZIER_TILE, Corp.BRAZIER_ON)) return
        changeBrazier(Corp.BRAZIER_OFF)
    }

    private fun changeBrazier(name: String) {
        val from = locRepo.findExact(Corp.BRAZIER_TILE, LocShape.CentrepieceStraight) ?: return
        val type = ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)) ?: return
        locRepo.change(from, type, Int.MAX_VALUE)
    }

    private fun isIronmanSide(locZ: Int): Boolean = locZ >= IRONMAN_Z_OFFSET

    private companion object {
        private const val LAIR_AREA = "area.corporeal_beast_lair"
        private const val IRONMAN_Z_OFFSET = 4300
        private const val IN_COMBAT_MESSAGE = "You cannot enter the cave whilst in combat."
        private const val PET_REFUSAL_MESSAGE =
            "Your follower hides in fear and refuses to enter the cave."
        private const val PEEK_EMPTY_MESSAGE =
            "You look inside the passage and see no adventurers inside the cave."
        private const val PEEK_OCCUPIED_MESSAGE =
            "You look inside the passage and see some adventurers inside the cave."
    }
}
