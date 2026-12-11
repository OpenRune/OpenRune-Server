package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.midiSong
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction

/**
 * Yama's domain between fights and the start of one: the throne summons him, flames close the
 * arena, he appears two ticks later and can be fought three ticks after that.
 */
@Singleton
internal class YamaFights
@Inject
constructor(
    private val deps: BossDeps,
    private val instances: InstanceManager,
    private val hpBar: BossHpBarScript,
) {
    private val fights = HashMap<Long, Npc?>()

    fun challenge(player: Player, throne: Npc) {
        val session = instances.sessionForPlayer(player) ?: return
        if (session.id.value in fights) return
        fights[session.id.value] = null

        throne.anim(THRONE_SUMMON_SEQ)
        throne.spotanim(THRONE_SUMMON_SPOTANIM)
        placeFirewall(session)
        player.midiSong(MUSIC, fadeOutSpeed = MUSIC_FADE, fadeInDelay = MUSIC_FADE)

        deps.worldQueues.add(SUMMON_TICK) { summon(session, player) }
        deps.worldQueues.add(EMPTY_THRONE_TICK) {
            if (yamaOf(session) != null && inSession(session, player)) player.throneState = THRONE_EMPTY
        }
        deps.worldQueues.add(ENGAGE_TICK) { engage(session, player) }
    }

    fun onDeleted(npc: Npc) {
        fights.entries.removeIf { it.value === npc }
    }

    private fun yamaOf(session: InstanceSession): Npc? =
        fights[session.id.value]?.takeIf { it.isSlotAssigned }

    private fun summon(session: InstanceSession, player: Player) {
        if (!inSession(session, player)) {
            fights.remove(session.id.value)
            return
        }
        val coords = instances.resolveCoord(session, YamaArena.YAMA_SPAWN)
        val type = ServerCacheManager.getNpc(Yama.YAMA_NPC.asRSCM(RSCMType.NPC))
        if (coords == null || type == null) {
            fights.remove(session.id.value)
            return
        }
        val yama = Npc(type, coords)
        yama.respawnDir = Direction.North
        deps.npcRepo.add(yama, Int.MAX_VALUE)
        instances.registerSessionNpc(player, yama)
        fights[session.id.value] = yama
        deps.runAbility(yama, player, Yama.SUMMON_ABILITY)
    }

    private fun engage(session: InstanceSession, player: Player) {
        val yama = yamaOf(session) ?: return
        if (!inSession(session, player)) return
        hpBar.onOpen(player, yama)
        yama.apPlayer2(player, deps.interactions)
    }

    private fun placeFirewall(session: InstanceSession) {
        for ((tile, angle) in YamaArena.FIREWALL) {
            val coords = instances.resolveCoord(session, tile) ?: continue
            deps.locRepo.add(coords, FIREWALL_LOC, Int.MAX_VALUE, angle, LocShape.CentrepieceStraight)
        }
    }

    private fun inSession(session: InstanceSession, player: Player): Boolean =
        player.isValidTarget() && instances.sessionForPlayer(player)?.id == session.id

    private companion object {
        const val THRONE_SUMMON_SEQ = "seq.npc_yama_noncombat_summon01"
        const val THRONE_SUMMON_SPOTANIM = "spotanim.vfx_yama_noncombat_summon_spotanim01"
        const val FIREWALL_LOC = "loc.yama_firewall"
        const val MUSIC = "midi.yama_combat"
        const val MUSIC_FADE = 60
        const val THRONE_EMPTY = 1

        const val SUMMON_TICK = 2
        const val EMPTY_THRONE_TICK = 4
        const val ENGAGE_TICK = 5
    }
}
