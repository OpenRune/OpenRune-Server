package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpc2
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onApNpc4
import org.rsmod.api.script.onApNpc5
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc2
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSpot
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.charting.MermaidRiddle
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * capture has it:
 * - The five Kebbit-Monkfish sisters wait in the water at each diving task's spot, and are spoken
 *   to from the deck within its reach (from the helm, the click lets go of it).
 * - Dive: 38 Sailing and the fishbowl helmet and diving apparatus worn; then her price, her riddle
 *   and an item search for each answer (with "How many should there be?" where the riddle asks
 *   for quantities). Every answer right, in any order, and she takes the diver down: the screen
 *   fades out and back, the task is charted (175 XP) and she sees them off. A wrong answer hears
 *   the riddle again.
 * - Talk-to: her greeting and three choices, one of which is the dive.
 */
class MermaidGuideScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    private val pending = ArrayList<ChartingSpot>()
    private val spots: List<ChartingSpot> by lazy { Charting.spotsOf(ChartingType.MermaidGuide) }

    override fun ScriptContext.startup() {
        for (guide in 1..GUIDES) {
            val type = npcType(guide)
            onNpcOp(npcName(guide), opIndex(type, DIVE)) { npc -> dive(npc) }
            onNpcOp(npcName(guide), opIndex(type, TALK)) { npc -> talk(npc) }
        }
        pending += spots.filter { it.data.mermaid != null }
        onEvent<GameLifecycle.StartCycle> { spawnGuides() }
    }

    private fun npcType(guide: Int): NpcServerType =
        checkNotNull(ServerCacheManager.getNpc(npcName(guide).asRSCM(RSCMType.NPC))) { "No mermaid guide $guide" }

    private fun opIndex(type: NpcServerType, op: String): Int =
        (0 until OP_COUNT).firstOrNull { type.actions.getOpOrNull(it).equals(op, ignoreCase = true) }?.plus(1)
            ?: error("Mermaid guide ${type.id} has no $op")

    /** Op and ap alike: the mermaid is in the water, so she is reached across it. */
    private fun ScriptContext.onNpcOp(type: String, op: Int, action: suspend ProtectedAccess.(Npc) -> Unit) {
        val across: suspend ProtectedAccess.(Npc) -> Unit = { npc -> across(npc, action) }
        when (op) {
            1 -> {
                onOpNpc1(type) { across(it.npc) }
                onApNpc1(type) { across(it.npc) }
            }
            2 -> {
                onOpNpc2(type) { across(it.npc) }
                onApNpc2(type) { across(it.npc) }
            }
            3 -> {
                onOpNpc3(type) { across(it.npc) }
                onApNpc3(type) { across(it.npc) }
            }
            4 -> {
                onOpNpc4(type) { across(it.npc) }
                onApNpc4(type) { across(it.npc) }
            }
            5 -> {
                onOpNpc5(type) { across(it.npc) }
                onApNpc5(checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)))) { across(it.npc) }
            }
            else -> error("Op $op")
        }
    }

    private suspend fun ProtectedAccess.across(npc: Npc, action: suspend ProtectedAccess.(Npc) -> Unit) {
        val boat = boats.boatAboard(player)
        val from = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        if (!withinReach(from, npc.coords)) {
            if (boat == null) {
                apRange(DECK_REACH)
            } else {
                mes(CANT_REACH)
            }
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
        }
        action(npc)
    }

    private fun withinReach(from: CoordGrid, to: CoordGrid): Boolean =
        from.level == to.level && max(abs(from.x - to.x), abs(from.z - to.z)) <= DECK_REACH

    private fun spawnGuides() {
        if (pending.isEmpty()) {
            return
        }
        val ready = pending.filter { spot ->
            val at = checkNotNull(spot.data.mermaid).at
            collision.isZoneAllocated(at.x, at.z, at.level)
        }
        for (spot in ready) {
            val riddle = checkNotNull(spot.data.mermaid)
            npcRepo.add(Npc(npcName(riddle.guide), riddle.at), Int.MAX_VALUE)
        }
        pending.removeAll(ready.toSet())
    }

    /** The diving task a mermaid waits at: one of hers within a few tiles. */
    private fun taskOf(npc: Npc): ChartingSpot? {
        val guide = (1..GUIDES).firstOrNull { npc.id == npcName(it).asRSCM(RSCMType.NPC) } ?: return null
        return spots.firstOrNull { spot ->
            val riddle = spot.data.mermaid ?: return@firstOrNull false
            riddle.guide == guide &&
                max(abs(riddle.at.x - npc.coords.x), abs(riddle.at.z - npc.coords.z)) <= TASK_RADIUS
        }
    }

    /* Dive */

    private suspend fun ProtectedAccess.dive(npc: Npc) {
        val spot = taskOf(npc) ?: return
        startDialogue(npc) { diveDialogue(npc, spot) }
    }

    private suspend fun Dialogue.diveDialogue(npc: Npc, spot: ChartingSpot) {
        val riddle = checkNotNull(spot.data.mermaid)
        if (access.stat(Charting.SAILING) < LEVEL) {
            chatNpc(sad, TOO_LOW)
            mesbox(TOO_LOW_BOX)
            return
        }
        if (DIVING_GEAR.any { it !in access.player.worn }) {
            chatNpc(neutral, NO_GEAR)
            return
        }
        chatNpc(neutral, PRICE)
        while (true) {
            riddle.riddle.forEach { chatNpc(neutral, it) }
            val given = askAnswers(riddle)
            if (isRight(riddle, given)) {
                break
            }
            chatNpc(sad, WRONG)
        }
        escort(npc, spot)
    }

    /** One item search for each answer, with its count where the riddle asks for quantities. */
    private suspend fun Dialogue.askAnswers(riddle: MermaidRiddle): List<Pair<Int, Int>> {
        val given = ArrayList<Pair<Int, Int>>()
        for (i in riddle.answers.indices) {
            val prompt =
                if (riddle.answers.size == 1) {
                    "Submit your answer to the mermaid's puzzle:"
                } else {
                    "Submit your ${ORDINALS.getOrElse(i) { "next" }} answer to the mermaid's puzzle:"
                }
            val obj: ItemServerType = access.objDialog(prompt, stockMarketRestriction = false)
            val count = if (riddle.counts == null) 0 else access.countDialog("${obj.name}: How many should there be?")
            given += obj.id to count
        }
        return given
    }

    /** Every answer given once, in any order, with its count where one is asked for. */
    private fun isRight(riddle: MermaidRiddle, given: List<Pair<Int, Int>>): Boolean {
        val left = given.toMutableList()
        return riddle.answers.withIndex().all { (i, accepted) ->
            val at = left.indexOfFirst { (id, count) ->
                id in accepted && (riddle.counts == null || count == riddle.counts[i])
            }
            if (at < 0) {
                false
            } else {
                left.removeAt(at)
                true
            }
        }
    }

    /** The dive: the box stays up without a continue until she has brought the diver back. */
    private suspend fun Dialogue.escort(npc: Npc, spot: ChartingSpot) {
        with(access) {
            npc.anim(SEQ_DIVE)
            SOUNDS.forEach { soundSynth(it) }
            fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
            mesboxNp(DIVED)
            delay(MINIMAP_OFF_TICKS)
            minimapHideMap()
            delay(FADE_IN_TICKS - MINIMAP_OFF_TICKS)
            fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
            delay(CHART_TICKS - FADE_IN_TICKS)
            minimapReset()
            closeFadeOverlayNow()
            with(Charting) { chart(spot, lines = emptyList()) }
        }
        mesbox(DIVED)
        chatNpc(happy, THERE_YOU_GO)
    }

    /* Talk-to */

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        val spot = taskOf(npc)
        startDialogue(npc) {
            chatNpc(neutral, "Hello, land dweller.")
            chatPlayer(neutral, "Hello, sea dweller.")
            val choice =
                choice3(
                    "What are you doing here?",
                    1,
                    "Can I dive to the sea floor with you?",
                    2,
                    "Goodbye.",
                    3,
                )
            when (choice) {
                1 -> {
                    chatPlayer(neutral, "What are you doing here?")
                    chatNpc(
                        neutral,
                        "The sea has been getting quite busy all of a sudden. I surfaced to see what the fuss " +
                            "was about and found that lots of you seem interested in diving down to the sea floor.",
                    )
                    chatNpc(neutral, "I'm offering my services as a guide, for a price. The price in this case, is knowledge!")
                    chatPlayer(
                        neutral,
                        "Interesting... It might be good to add some data about the depth of the sea to my charts.",
                    )
                }
                2 -> {
                    chatPlayer(neutral, "Can I dive to the sea floor with you?")
                    if (spot != null) {
                        diveDialogue(npc, spot)
                    }
                }
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    chatNpc(neutral, "Goodbye, land dweller.")
                }
            }
        }
    }

    internal companion object {
        const val GUIDES = 5
        const val OP_COUNT = 5
        const val DIVE = "Dive"
        const val TALK = "Talk-to"
        const val LEVEL = 38
        const val DECK_REACH = 12
        const val TASK_RADIUS = 3
        const val SEQ_DIVE = "seq.mermaid_dive"
        val SOUNDS = listOf("synth.sailing_mermaid_diving_01", "synth.sailing_mermaid_diving_02")
        val DIVING_GEAR = listOf("obj.hundred_pirate_diving_helmet", "obj.hundred_pirate_diving_backpack")
        const val FADE_CYCLES = 50
        const val MINIMAP_OFF_TICKS = 1
        const val FADE_IN_TICKS = 8
        const val CHART_TICKS = 10
        val ORDINALS =
            listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth")

        const val CANT_REACH = "I can't reach that!"
        const val NO_GEAR = "You need to be wearing diving equipment to dive with me!"
        const val TOO_LOW = "I don't think you are practised enough to dive here. I don't want you getting swept away!"
        const val TOO_LOW_BOX = "You need a Sailing level of $LEVEL to dive here."
        const val PRICE = "I want something in return if you're going to dive with me..."
        const val WRONG = "I don't think that's right... You should try again."
        const val DIVED =
            "The mermaid, satisfied with your answer, escorts you to the bottom of the sea. You take some depth " +
                "readings from your diving equipment and note down the interesting local flora and fauna."
        const val THERE_YOU_GO = "There you go. Hope the dive got you everything you needed!"

        fun npcName(guide: Int): String = NPC_CHARTING_MERMAID_GUIDE.getValue("$guide")
    }
}

private val NPC_CHARTING_MERMAID_GUIDE: Map<String, String> =
    mapOf(
        "1" to "npc.sailing_charting_mermaid_guide_1",
        "2" to "npc.sailing_charting_mermaid_guide_2",
        "3" to "npc.sailing_charting_mermaid_guide_3",
        "4" to "npc.sailing_charting_mermaid_guide_4",
        "5" to "npc.sailing_charting_mermaid_guide_5",
    )
