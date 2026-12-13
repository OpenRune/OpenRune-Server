package org.rsmod.content.bosses.corp

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import java.util.IdentityHashMap
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.isInCombat
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.table.MusicRow
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorpLair
@Inject
constructor(
    private val followers: PetFollowers,
    private val locRepo: LocRepository,
    private val players: PlayerList,
    private val areaChecker: AreaChecker,
    private val hud: CorpDamageHud,
    private val instances: InstanceManager,
    private val musicPlayer: MusicPlayer,
) : PluginScript(), PlayerPostTickHook {

    private val insideLair = IdentityHashMap<Player, Boolean>()

    override fun ScriptContext.startup() {
        onOpLoc1(Corp.CAVE_ENTRANCE) { enterCave() }
        onOpLoc1(Corp.PASSAGE) { usePassage(it.loc.coords.z) }
        onOpLoc2(Corp.PASSAGE) { peek(it.loc.coords.z) }
        onOpLoc1(Corp.CAVE_EXIT) { leaveCave() }
        onPlayerLogout { insideLair.remove(player) }
    }

    override fun onPostTick(player: Player) {
        val session = corpSession(player)
        updateInsideInstance(player, session != null)
        val inside = session != null || areaChecker.inArea(LAIR_AREA, player.coords)
        if (inside == insideLair[player]) return
        insideLair[player] = inside
        if (inside) hud.open(player) else hud.close(player)
        if (session != null) return
        if (player.coords.z >= IRONMAN_Z_OFFSET) return
        if (inside) brazierOn() else brazierOffIfEmpty()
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

    private suspend fun ProtectedAccess.usePassage(locZ: Int) {
        val session = corpSession(player)
        if (session != null) {
            useInstancePassage(session)
            return
        }
        val ironman = isIronmanSide(locZ)
        val leaving = player.coords.x >= CorpRoom.BOSS_ROOM_MIN_X
        val destination =
            when {
                leaving && ironman -> Corp.IRONMAN_PASSAGE_BACK
                leaving -> Corp.PUBLIC_PASSAGE_BACK
                ironman -> Corp.IRONMAN_DOOR_ARRIVAL
                else -> Corp.PUBLIC_DOOR_ARRIVAL
            }
        telejump(destination, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.useInstancePassage(session: InstanceSession) {
        val bossRoomWest = instances.resolveCoord(session, Corp.PUBLIC_DOOR_ARRIVAL)?.x ?: return
        val leaving = player.coords.x >= bossRoomWest
        val staticTarget =
            if (leaving) Corp.PUBLIC_PASSAGE_BACK else Corp.PUBLIC_DOOR_ARRIVAL
        val target = instances.resolveCoord(session, staticTarget) ?: return
        val music = if (leaving) Corp.LOBBY_MUSIC else Corp.BOSS_MUSIC
        musicPlayer.unlockAndPlay(player, MusicRow.getRow(music))
        telejump(target, TeleportType.Exempt)
    }

    private fun ProtectedAccess.peek(locZ: Int) {
        val session = corpSession(player)
        if (session != null) {
            val bossRoomWest = instances.resolveCoord(session, Corp.PUBLIC_DOOR_ARRIVAL)?.x
            val occupied =
                bossRoomWest != null &&
                    players.any { other ->
                        other.uuid?.let(session.occupants::contains) == true &&
                            other.coords.x >= bossRoomWest &&
                            other.hitpoints > 0
                    }
            mes(if (occupied) PEEK_OCCUPIED_MESSAGE else PEEK_EMPTY_MESSAGE)
            return
        }
        val room = if (isIronmanSide(locZ)) CorpRoom.IRONMAN else CorpRoom.PUBLIC
        val occupied = players.any { it.coords.let(room::inBossRoom) && it.hitpoints > 0 }
        mes(if (occupied) PEEK_OCCUPIED_MESSAGE else PEEK_EMPTY_MESSAGE)
    }

    private suspend fun ProtectedAccess.leaveCave() {
        telejump(Corp.WILDERNESS_EXIT, TeleportType.Exempt)
    }

    private fun corpSession(player: Player): InstanceSession? =
        instances.sessionForPlayer(player)?.takeIf { it.key == Corp.INSTANCE_KEY }

    private fun updateInsideInstance(player: Player, inside: Boolean) {
        val value = if (inside) 1 else 0
        if (player.vars[Corp.INSIDE_INSTANCE] == value) return
        VarPlayerIntMapSetter.set(player, Corp.INSIDE_INSTANCE, value)
    }

    private fun brazierOn() {
        if (locRepo.findLoc(Corp.BRAZIER_TILE, Corp.BRAZIER_ON)) return
        changeBrazier(Corp.BRAZIER_ON)
    }

    private fun brazierOffIfEmpty() {
        val occupied =
            players.any { it.coords.let(CorpRoom.PUBLIC::inBossRoom) && it.hitpoints > 0 }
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
