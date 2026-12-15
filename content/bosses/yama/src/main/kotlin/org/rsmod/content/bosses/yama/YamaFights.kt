package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import dtx.core.ArgMap
import dtx.core.with
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.content.drops.LootDelivery
import org.rsmod.content.drops.tables.monsters.yamaJunkDropTable
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.midiJingle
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
    private val registry: DropTableRegistry,
    private val loot: LootDelivery,
) {
    private val fights = HashMap<Long, Npc?>()
    private val thrones = HashMap<Long, Npc>()

    fun challenge(player: Player, throne: Npc) {
        val session = instances.sessionForPlayer(player) ?: return
        if (session.id.value in fights) return
        fights[session.id.value] = null
        thrones[session.id.value] = throne

        throne.anim(THRONE_SUMMON_SEQ)
        throne.spotanim(THRONE_SUMMON_SPOTANIM)
        placeFirewall(session)
        for (challenger in playersOf(session)) {
            challenger.midiSong(MUSIC, fadeOutSpeed = MUSIC_FADE, fadeInDelay = MUSIC_FADE)
        }

        deps.worldQueues.add(SUMMON_TICK) { summon(session, player) }
        deps.worldQueues.add(EMPTY_THRONE_TICK) {
            if (yamaOf(session) != null) playersOf(session).forEach { it.throneState = THRONE_EMPTY }
        }
        deps.worldQueues.add(ENGAGE_TICK) { engage(session) }
    }

    fun onDeleted(npc: Npc) {
        fights.entries.removeIf { it.value === npc }
    }

    /** Everyone in [session]'s domain: one challenger, or two in a duo. */
    fun playersOf(session: InstanceSession): List<Player> =
        deps.playerList.filter { inSession(session, it) }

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
        yama.respawns = false
        instances.registerSessionNpc(player, yama)
        fights[session.id.value] = yama
        deps.runAbility(yama, player, Yama.SUMMON_ABILITY)
    }

    private fun engage(session: InstanceSession) {
        val yama = yamaOf(session) ?: return
        val challengers = playersOf(session)
        if (challengers.isEmpty()) return
        challengers.forEach { hpBar.onOpen(it, yama) }
        yama.apPlayer2(challengers[deps.random.of(challengers.size)], deps.interactions)
    }

    private fun placeFirewall(session: InstanceSession) {
        for ((tile, angle) in YamaArena.FIREWALL) {
            val coords = instances.resolveCoord(session, tile) ?: continue
            deps.locRepo.add(coords, FIREWALL_LOC, Int.MAX_VALUE, angle, LocShape.CentrepieceStraight)
        }
    }

    /** Yama's killing blow: the fight's props clear straight away, the throne reacts five ticks on. */
    fun win(yama: Npc) {
        val sessionId = fights.entries.firstOrNull { it.value === yama }?.key ?: return
        val session = instances.sessionForId(InstanceId(sessionId)) ?: return
        val challengers = playersOf(session)
        val throne = thrones[sessionId]
        deps.runAbility(yama, challengers.firstOrNull() ?: return, Yama.DIE_ABILITY)
        clearFirewall(session)
        deps.worldQueues.add(WIN_THRONE_TICK) {
            throne?.anim(THRONE_WIN_SEQ)
            throne?.spotanim(THRONE_WIN_SPOTANIM)
            for (player in playersOf(session)) {
                player.throneState = THRONE_OCCUPIED
                player.midiJingle(WIN_JINGLE)
            }
        }
        deps.worldQueues.add(WIN_SAY_TICK) { throne?.say(WIN_LINE) }
        deps.worldQueues.add(WIN_LOOT_TICK) {
            if (throne != null) playersOf(session).forEach { giveLoot(session, it, throne, yama) }
        }
    }

    private fun giveLoot(session: InstanceSession, player: Player, throne: Npc, yama: Npc) {
        val share = yama.damageContributions.damageBy(player).toDouble() / yama.baseHitpointsLvl
        val table = if (share < JUNK_SHARE) yamaJunkDropTable else registry.forNpc(LOOT_TABLE) ?: return
        val tile = instances.resolveCoord(session, YamaArena.LOOT_TILE) ?: return
        val args = ArgMap(KillRollContext.npc with throne, KillRollContext.contribution with share)
        val drops = table.roll(player, args).toDropList()
        loot.give(player, LootSource.Npc(throne), drops, destination = null, coords = tile)
    }

    private fun clearFirewall(session: InstanceSession) {
        for ((tile, _) in YamaArena.FIREWALL) {
            val coords = instances.resolveCoord(session, tile) ?: continue
            deps.locRepo.findExact(coords, LocShape.CentrepieceStraight)?.let { deps.locRepo.del(it, Int.MAX_VALUE) }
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
        const val THRONE_OCCUPIED = 0
        const val THRONE_WIN_SEQ = "seq.npc_yama_noncombat_spawn02"
        const val THRONE_WIN_SPOTANIM = "spotanim.vfx_yama_noncombat_spawn_spotanim02"
        const val WIN_JINGLE = "jingle.arena_wave_complete"
        const val WIN_LINE = "A satisfying warmup. Collect your loot and let us continue."
        const val LOOT_TABLE = "npc.yama_throne_occupied"
        const val WIN_THRONE_TICK = 5
        const val WIN_SAY_TICK = 9
        const val WIN_LOOT_TICK = 11
        const val JUNK_SHARE = 0.15

        const val SUMMON_TICK = 2
        const val EMPTY_THRONE_TICK = 4
        const val ENGAGE_TICK = 5
    }
}
