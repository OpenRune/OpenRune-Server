package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.events.PlayerEmoteEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Jester
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val prizeChest: PrizeChest,
    private val playerList: PlayerList,
) : PluginScript() {

    private class Emote(val announce: String, val animSeq: String, val seqIds: Set<Int>)

    private enum class Phase {
        Countdown,
        Copy,
    }

    private class Round(
        val session: HouseSession,
        val jester: Npc,
        var emote: Emote,
        var ticksLeft: Int,
        val scores: MutableMap<PlayerUid, Int>,
        val scoredThis: MutableSet<PlayerUid> = mutableSetOf(),
        var phase: Phase = Phase.Countdown,
        var count: Int = COUNTDOWN_FROM,
    )

    private val rounds = HashMap<HouseSession, Round>()
    private lateinit var emotePool: List<Emote>

    override fun ScriptContext.startup() {
        emotePool =
            POOL.mapNotNull { (announce, op1, op2) ->
                val id1 = getAnimId(op1) ?: return@mapNotNull null
                val id2 = getAnimId(op2) ?: return@mapNotNull null
                Emote(announce, op1, setOf(id1, id2))
            }

        val locId = PohLocResolver.requireLocId(LOC, op = 1, action = "Activate jester")
        onProtectedEvent<LocEvents.Op1>(locId) { startRound(player.coords.translateX(1)) }

        onEvent<PlayerEmoteEvent> { onEmote(player, seq.id) }
        onEvent<GameLifecycle.LateCycle> { tickRounds() }
        pohInstance.addLeaveListener { leave(it) }
        pohInstance.addCloseListener { rounds[it]?.let(::endRound) }
    }

    private fun getAnimId(seqName: String): Int? =
        ServerCacheManager.getAnim(seqName.asRSCM(RSCMType.SEQ))?.id

    private fun ProtectedAccess.startRound(coords: CoordGrid) {
        val session = pohInstance.sessionOf(player)
        if (session == null) {
            mes("You can only play this in a house.")
            return
        }
        if (player.uid != session.owner) {
            mes("Only the house owner can start the jester game.")
            return
        }
        if (rounds[session] != null) {
            mes("A jester game is already in progress.")
            return
        }
        if (emotePool.isEmpty()) {
            mes("The jester doesn't seem to know any tricks.")
            return
        }
        val jester = spawnJester(coords) ?: return
        jester.facePlayer(player)
        val emote = nextEmote(null)
        val scores = session.occupants.associateWithTo(mutableMapOf()) { 0 }
        val round = Round(
            session = session,
            jester = jester,
            emote = emote,
            ticksLeft = COUNTDOWN_HOLD,
            scores = scores,
            phase = Phase.Countdown,
            count = COUNTDOWN_FROM,
        )
        rounds[session] = round
        messageAll(round, "Jacky Jester springs from his box! Watch closely...")
    }

    private fun spawnJester(coords: CoordGrid): Npc? {
        val npcId = RSCM.getRSCM(NPC)
        val npcType = ServerCacheManager.getNpc(npcId) ?: return null
        val npc = Npc(npcType, coords)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.mode = NpcMode.None
        return npc
    }

    private fun tickRounds() {
        for (round in rounds.values.toList()) {
            round.ticksLeft--
            if (round.ticksLeft > 0) {
                continue
            }
            when (round.phase) {
                Phase.Countdown -> tickCountdown(round)
                Phase.Copy -> startCountdown(round)
            }
        }
    }

    private fun tickCountdown(round: Round) {
        if (round.count > 0) {
            messageAll(round, "${round.count}...")
            round.count--
            round.ticksLeft = COUNTDOWN_HOLD
            return
        }
        round.phase = Phase.Copy
        round.scoredThis.clear()
        round.session.owner.resolve(playerList)?.let { round.jester.facePlayer(it) }
        round.jester.anim(round.emote.animSeq)
        messageAll(round, "Jacky Jester ${round.emote.announce}! Copy his emote.")
        round.ticksLeft = WINDOW_TICKS
    }

    private fun startCountdown(round: Round) {
        round.emote = nextEmote(round.emote)
        round.phase = Phase.Countdown
        round.count = COUNTDOWN_FROM
        round.ticksLeft = COUNTDOWN_HOLD
    }

    private fun nextEmote(current: Emote?): Emote {
        if (emotePool.size == 1 || current == null) {
            return emotePool.random()
        }
        var pick = emotePool.random()
        while (pick === current) {
            pick = emotePool.random()
        }
        return pick
    }

    private fun onEmote(player: Player, seqId: Int) {
        val round = pohInstance.sessionOf(player)?.let(rounds::get) ?: return
        if (player.uid !in round.scores) return
        if (seqId !in round.emote.seqIds) return
        if (player.uid in round.scoredThis) return
        round.scoredThis.add(player.uid)
        val n = (round.scores[player.uid] ?: 0) + 1
        round.scores[player.uid] = n
        player.mes("You copy the jester! ($n/$WIN_COUNT)")
        if (n >= WIN_COUNT) {
            messageAll(round, "${player.displayName} wins the jester game!")
            prizeChest.award(player)
            endRound(round)
        }
    }

    private fun endRound(round: Round) {
        npcRepo.del(round.jester, duration = Int.MAX_VALUE)
        rounds.remove(round.session)
    }

    private fun leave(player: Player) {
        for (round in rounds.values.toList()) {
            if (player.uid in round.scores) {
                round.scores.remove(player.uid)
                round.scoredThis.remove(player.uid)
                if (round.scores.isEmpty()) {
                    endRound(round)
                }
            }
        }
    }

    private fun messageAll(round: Round, text: String) {
        for (uid in round.scores.keys) {
            uid.resolve(playerList)?.mes(text)
        }
    }

    private companion object {
        const val LOC = "loc.poh_mime_jester"
        const val NPC = "npc.poh_mimic"
        const val WIN_COUNT = 10
        const val WINDOW_TICKS = 8
        const val COUNTDOWN_FROM = 3
        const val COUNTDOWN_HOLD = 2

        val POOL =
            listOf(
                Triple("performs a little dance", "seq.emote_dance", "seq.emote_dance_loop"),
                Triple("does a jig", "seq.emote_dance_scottish", "seq.emote_dance_scottish_loop"),
                Triple("spins around", "seq.emote_dance_spin", "seq.emote_dance_spin_loop"),
                Triple("headbangs", "seq.emote_dance_headbang", "seq.emote_dance_headbang_loop"),
                Triple("waves", "seq.emote_wave", "seq.emote_wave_loop"),
                Triple("cheers", "seq.emote_cheer", "seq.emote_cheer_loop"),
                Triple("claps", "seq.emote_clap", "seq.emote_clap_loop"),
                Triple("takes a bow", "seq.emote_bow", "seq.emote_bow_loop"),
                Triple("beckons", "seq.emote_beckon", "seq.emote_beckon_loop"),
                Triple("shrugs", "seq.emote_shrug", "seq.emote_shrug_loop"),
                Triple("laughs", "seq.emote_laugh", "seq.emote_laugh_loop"),
                Triple("nods yes", "seq.emote_yes", "seq.emote_yes_loop"),
                Triple("shakes his head", "seq.emote_no", "seq.emote_no_loop"),
                Triple("looks thoughtful", "seq.emote_think", "seq.emote_think_loop"),
                Triple("looks angry", "seq.emote_angry", "seq.emote_angry_loop"),
                Triple("cries", "seq.emote_cry", "seq.emote_cry_loop"),
                Triple("panics", "seq.emote_panic", "seq.emote_panic_loop"),
                Triple("blows a raspberry", "seq.emote_ya_boo_sucks", "seq.emote_ya_boo_sucks_loop"),
                Triple("blows a kiss", "seq.emote_blow_kiss", "seq.emote_blow_kiss_loop"),
                Triple("yawns", "seq.emote_yawn", "seq.emote_yawn_loop"),
                Triple("salutes", "seq.emote_fremmenik_salute", "seq.emote_fremmenik_salute_loop"),
                Triple("jumps for joy", "seq.emote_jump_with_joy", "seq.emote_jump_with_joy_loop"),
            )
    }
}
