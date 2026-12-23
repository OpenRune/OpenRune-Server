package org.rsmod.content.skills.thieving

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.random.GameRandom
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.table.thieving.ThievingUrchinDistractionRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val DISTRACTION_SINCE = "varn.thieving_distraction_since"
private const val OPEN_POCKET_TICKS = 38

internal fun Npc.isDistracted(cycle: Int): Boolean {
    val since = vars[DISTRACTION_SINCE]
    return since > 0 && cycle - since in 0..OPEN_POCKET_TICKS
}

/**
 * The street urchins of Civitas illa Fortis each draw a wealthy citizen aside at the same moment,
 * leaving that citizen's pockets open to every thief until the act is over.
 */
class UrchinDistractions
@Inject
constructor(
    private val npcList: NpcList,
    private val playerList: PlayerList,
    private val worldQueues: WorldQueueList,
    private val routeFactory: RouteFactory,
    private val random: GameRandom,
    private val clock: MapClock,
) : PluginScript() {
    private val acts = ThievingUrchinDistractionRow.all()
    private val urchins = URCHINS.mapTo(HashSet()) { it.asRSCM(RSCMType.NPC) }
    private val citizens = CITIZENS.mapTo(HashSet()) { it.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        scheduleNext()
        for (urchin in URCHINS) {
            onOpNpc1(urchin) { startDialogue(it.npc) { urchin(it.npc) } }
        }
        for (citizen in CITIZENS) {
            onOpNpc3(citizen) { startDialogue(it.npc) { citizen() } }
        }
    }

    private fun scheduleNext() {
        worldQueues.add(random.of(INTERVAL)) {
            distract()
            scheduleNext()
        }
    }

    internal fun distract() {
        val performing = npcList.filter { it.id in urchins }.filter { perform(it) }
        for (player in playerList) {
            if (performing.none { it.isWithin(player.coords, NOTICE_RANGE) }) continue
            player.mes("@mes_hl_pur@You notice an urchin distract a wealthy citizen nearby.")
            player.soundSynth("synth.coins_jingle_4", delay = 30)
        }
    }

    private fun Npc.isWithin(coords: CoordGrid, range: Int): Boolean =
        this.coords.level == coords.level && this.coords.chebyshevDistance(coords) <= range

    private fun perform(urchin: Npc): Boolean {
        val audience =
            npcList.filter {
                it.id in citizens &&
                    it.isWithin(urchin.coords, CITIZEN_RANGE) &&
                    !it.isDistracted(clock.cycle)
            }
        val citizen = random.pickOrNull(audience) ?: return false
        val act = random.pick(acts)

        citizen.vars[DISTRACTION_SINCE] = clock.cycle
        urchin.vars[DISTRACTION_SINCE] = clock.cycle
        urchin.hold()
        urchin.say(act.opening)
        worldQueues.add(2) {
            citizen.hold()
            citizen.faceNpc(urchin)
            citizen.walkTo(routeFactory, urchin.avatar)
        }
        for (cycle in ACT_CYCLES) {
            worldQueues.add(cycle) {
                urchin.faceNpc(citizen)
                urchin.anim(random.pick(act.urchinSeqsGamevals))
                citizen.anim(act.citizenSeqGameval, delay = 30)
            }
        }
        worldQueues.add(20) { urchin.say(random.pick(act.remarks)) }
        worldQueues.add(23) { citizen.say(random.pick(act.replies)) }
        worldQueues.add(39) {
            urchin.say(act.closing)
            citizen.anim("seq.emote_think")
        }
        worldQueues.add(41) {
            citizen.say("That was strange.")
            citizen.release()
            urchin.release()
        }
        return true
    }

    private fun Npc.hold() {
        mode = NpcMode.None
        abortRoute()
    }

    private fun Npc.release() {
        resetFaceEntity()
        mode = defaultMode
    }

    // UNVERIFIED: the words of both dialogues are the wiki's, the expressions a guess.
    private suspend fun Dialogue.urchin(urchin: Npc) {
        chatPlayer(quiz, "What are you doing here?")
        chatNpc(shifty, "I'm blending in. Scopin' out the place.")
        chatPlayer(quiz, "Are you preparing for a heist? You're only a kid.")
        chatNpc(
            shifty,
            "Let's just say there are some wealthy people about, with full pockets.",
        )
        chatPlayer(quiz, "Any tips? I'm not having much luck myself.")
        chatNpc(
            shifty,
            "I'm quite sneaky. Every now and then I'll get their attention so their pockets " +
                "aren't being so carefully watched.",
        )
        chatPlayer(neutral, "That is sneaky. I'll keep an eye out for your... distractions.")
        if (urchin.isDistracted(clock.cycle)) {
            chatNpc(shifty, "Now leave me be. I'm already distracting!")
        }
    }

    private suspend fun Dialogue.citizen() {
        chatPlayer(happy, "Hello there.")
        chatNpc(happy, "Hello. How are you liking the city?")
        chatPlayer(happy, "It's truly spectacular.")
        chatNpc(
            happy,
            "I'd recommend the Colosseum. Me and a few associates always wager bets on the " +
                "contenders.",
        )
        chatNpc(
            happy,
            "As you can tell, I'm doing quite well winning! Plenty of coin to pass around.",
        )
        chatPlayer(quiz, "Got any spare for me?")
        chatNpc(angry, "No! We don't care for begging in the city!")
    }

    private companion object {
        val INTERVAL = 140..165
        val ACT_CYCLES = listOf(4, 8, 12, 16, 24, 28, 32, 36)
        const val NOTICE_RANGE = 6

        // UNVERIFIED: no citizen further away than this was picked, but none ever stood there.
        const val CITIZEN_RANGE = 8

        val URCHINS =
            listOf(
                "npc.varlamore_thieving_street_urchin_a",
                "npc.varlamore_thieving_street_urchin_b",
                "npc.varlamore_thieving_street_urchin_c",
            )
        val CITIZENS =
            listOf(
                "npc.varlamore_wealthy_citizen_a",
                "npc.varlamore_wealthy_citizen_b",
                "npc.varlamore_wealthy_citizen_c",
                "npc.varlamore_wealthy_citizen_d",
            )
    }
}
