package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.hunt.NpcSearch
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.util.doorCrossing
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Karamja shipyard's western gate, its guard and the workers on the docks. */
class GrandTreeShipyard
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcSearch: NpcSearch,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.grandtree_fencegate_l") { useGate(it.loc) }
        onOpLoc1("loc.grandtree_fencegate_r") { useGate(it.loc) }
        onOpNpc1(GUARD) { challenge(it.npc) }
        onOpNpc1("npc.shipyardworker1") { startDialogue(it.npc) { worker() } }
        onOpNpc1("npc.shipyardworker2") { startDialogue(it.npc) { worker() } }
    }

    private suspend fun ProtectedAccess.useGate(gate: BoundLocInfo) {
        if (coords.x >= gate.coords.x) {
            walkThrough(gate)
            return
        }
        val guard = npcSearch.find(coords, GUARD, GUARD_RANGE, HuntVis.Off) ?: return
        challenge(guard)
    }

    private suspend fun ProtectedAccess.challenge(guard: Npc) {
        if (coords.x >= LEFT_TILE.x) {
            startDialogue(guard) { worker() }
            return
        }
        var outcome = Outcome.TURNED_AWAY
        startDialogue(guard, faceFar = true) { outcome = questionVisitor() }
        ifCloseChat()
        when (outcome) {
            Outcome.TURNED_AWAY -> {}
            Outcome.LET_IN -> walkIn()
            Outcome.EXPOSED -> angerWorker()
        }
    }

    // UNVERIFIED: the nearest worker does the attacking, as the guard has no combat level (guess).
    private fun ProtectedAccess.angerWorker() {
        val worker =
            WORKERS.flatMap { npcSearch.findAll(coords, it, ANGER_RANGE, HuntVis.Off) }
                .minByOrNull { it.coords.chebyshevDistance(coords) } ?: return
        worker.opPlayer2(player, aiPlayerInteractions)
    }

    private suspend fun Dialogue.questionVisitor(): Outcome {
        chatNpc(angry, "Hey you! What are you up to?")
        chatPlayer(confused, "I'm trying to open the gate!")
        chatNpc(neutral, "I can see that! Why?")
        when (
            menu(
                "I'm from the Ministry of Health and Safety." to 0,
                "Glough sent me." to 1,
                "I'm just looking around." to 2,
            )
        ) {
            0 -> {
                chatPlayer(neutral, "I'm from the Ministry of Health and Safety.")
                chatNpc(confused, "Never 'erd of 'em.")
                chatPlayer(angry, "You will respect my authority!")
                chatNpc(angry, "Get out of here before I give you a beating!")
            }
            1 -> return givePassword()
            else -> outstare()
        }
        return Outcome.TURNED_AWAY
    }

    private suspend fun Dialogue.givePassword(): Outcome {
        chatPlayer(neutral, "Glough sent me.")
        chatNpc(confused, "Hmm...really? What for?")
        chatPlayer(angry, "You're wasting my time! Take me to your superior!")
        chatNpc(neutral, "OK. Password.")
        val first = menu("Ka." to "Ka.", "Ko." to "Ko.", "Ke." to "Ke.")
        chatPlayer(neutral, first)
        val second = menu("Lo." to "Lo.", "Lu." to "Lu.", "Le." to "Le.")
        chatPlayer(neutral, second)
        val third = menu("Mon." to "Mon.", "Min." to "Min.", "Men." to "Men.")
        chatPlayer(neutral, third)
        if (listOf(first, second, third) != PASSWORD) {
            chatNpc(angry, "You have no idea!")
            return Outcome.EXPOSED
        }
        chatNpc(neutral, "Sorry to have kept you.")
        return Outcome.LET_IN
    }

    private suspend fun Dialogue.outstare() {
        chatPlayer(neutral, "I'm just looking around.")
        chatNpc(angry, "This ain't a museum! Leave now!")
        chatPlayer(angry, "I'll leave when I choose!")
        chatNpc(angry, "Well you're not on the list so you're not coming in. Go away.")
        chatPlayer(neutral, "Well I'll just stand here then until you let me in.")
        chatNpc(neutral, "You do that!")
        chatPlayer(angry, "I will!")
        chatNpc(angry, "Yeah?")
        chatPlayer(angry, "Yeah!")
        chatNpc(bored, "....")
        chatPlayer(bored, "...")
        chatPlayer(quiz, "So are you going to let me in then?")
        chatNpc(neutral, "No.")
        chatPlayer(bored, "...")
        chatNpc(bored, "....")
        chatPlayer(quiz, "You bored yet?")
        chatNpc(neutral, "No. I can stand here all day.")
        chatPlayer(bored, "...")
        chatNpc(bored, "....")
        chatPlayer(sad, "Alright you win. I'll find another way in.")
        chatNpc(neutral, "No you won't.")
        chatPlayer(angry, "Yes I will.")
        chatNpc(
            angry,
            "I'm not starting that again. Maybe if I ignore you you'll go away...",
        )
    }

    private suspend fun ProtectedAccess.walkThrough(gate: BoundLocInfo) {
        val (near, far) = doorCrossing(coords, gate.coords, gate.shape, gate.angle)
        cross(near, far)
    }

    private suspend fun ProtectedAccess.walkIn() {
        val row = if (coords.z >= RIGHT_TILE.z) RIGHT_TILE else LEFT_TILE
        cross(row.translateX(-1), row)
    }

    private suspend fun ProtectedAccess.cross(near: CoordGrid, far: CoordGrid) {
        if (coords != near) forcedWalk(near, near.chebyshevDistance(coords))
        locRepo.add(LEFT_TILE, INVISIBLE_WALL, OPEN_TICKS, LocAngle.West, LocShape.WallStraight)
        locRepo.add(RIGHT_TILE, INVISIBLE_WALL, OPEN_TICKS, LocAngle.West, LocShape.WallStraight)
        locRepo.add(LEFT_OPEN_TILE, LEFT_OPEN, OPEN_TICKS, LocAngle.South, LocShape.WallStraight)
        locRepo.add(RIGHT_OPEN_TILE, RIGHT_OPEN, OPEN_TICKS, LocAngle.South, LocShape.WallStraight)
        soundSynth("synth.gate_open")
        forcedWalk(far, 1)
    }

    private suspend fun Dialogue.worker() {
        when (access.random.of(WORKER_CHATS)) {
            0 -> {
                chatPlayer(happy, "Hello.")
                chatPlayer(neutral, "Quite a few ships you're building!")
                chatNpc(happy, "This is just the start! The completed fleet will be awesome!")
            }
            1 -> {
                chatPlayer(happy, "Hello.")
                chatNpc(neutral, "No time to talk we've a fleet to build!")
            }
            2 -> {
                chatPlayer(happy, "Hello.")
                chatNpc(happy, "Hello matey!")
                chatPlayer(quiz, "How are you?")
                chatNpc(sad, "Tired!")
                chatPlayer(neutral, "You shouldn't work so hard!")
            }
            3 -> {
                chatPlayer(happy, "Hello.")
                chatPlayer(happy, "Quite an impressive set up!")
                chatNpc(
                    neutral,
                    "It needs to be. There's no other way to build a fleet of this size!",
                )
            }
            4 -> {
                chatPlayer(happy, "Hello.")
                chatNpc(quiz, "Hello there. I haven't seen you before.")
                chatPlayer(happy, "I'm new!")
                chatNpc(neutral, "Well it's hard work, but the pay is good.")
            }
            5 -> {
                chatPlayer(happy, "Hello!")
                chatPlayer(quiz, "How are you?")
                chatNpc(angry, "Too busy to waste time gossiping!")
                chatPlayer(shocked, "Touchy!")
            }
            6 -> {
                chatPlayer(happy, "Hello.")
                chatPlayer(neutral, "Looks like hard work.")
                chatNpc(neutral, "I like to keep busy.")
            }
            7 -> {
                chatPlayer(happy, "Hello!")
                chatPlayer(quiz, "So where are you sailing?")
                chatNpc(confused, "What do you mean?")
                chatPlayer(laugh, "Don't worry, just kidding!")
            }
            8 -> {
                chatPlayer(happy, "Hello!")
                chatNpc(happy, "Hello there, are you too lazy to work as well?")
                chatPlayer(neutral, "Something like that.")
                chatNpc(happy, "I'm just sun bathing!")
            }
            9 -> {
                chatPlayer(happy, "Hello!")
                chatNpc(neutral, "No time to talk we've a fleet to build!")
            }
            10 -> {
                chatPlayer(happy, "Hello!")
                chatPlayer(quiz, "What are you building?")
                chatNpc(confused, "Are you serious?")
                chatPlayer(laugh, "Of course not! You're obviously building a boat.")
            }
            11 -> {
                chatPlayer(happy, "Hello!")
                chatNpc(angry, "I'm getting tired of this!")
                chatPlayer(quiz, "What?")
                chatNpc(angry, "Breaking my back for pennies! It's just not on!")
            }
            12 -> {
                chatPlayer(happy, "Hello!")
                chatNpc(angry, "What do you want?")
                chatPlayer(angry, "Is that any way to talk to your new superior?")
                chatNpc(worried, "Oh, I'm sorry, I didn't realise!")
            }
            13 -> {
                chatPlayer(happy, "Hello!")
                chatNpc(sad, "Ouch!")
                chatPlayer(quiz, "What's wrong?!")
                chatNpc(sad, "I cut my finger!")
                chatNpc(quiz, "Do you have a bandage?")
                chatPlayer(sad, "I'm afraid not.")
                chatNpc(neutral, "That's ok, I'll use my shirt.")
            }
            else -> {
                chatPlayer(happy, "Hello!")
                chatNpc(quiz, "Can I help you?")
                chatPlayer(neutral, "I'm just looking around.")
                chatNpc(
                    neutral,
                    "Well there's plenty of work to be done, so if you don't mind...",
                )
                chatPlayer(neutral, "Of course. Sorry to have disturbed you.")
            }
        }
    }

    private enum class Outcome { TURNED_AWAY, LET_IN, EXPOSED }

    private companion object {
        const val GUARD = "npc.grandtree_shipyardguard"
        val WORKERS = listOf("npc.shipyardworker1", "npc.shipyardworker2")
        val PASSWORD = listOf("Ka.", "Lu.", "Min.")
        const val WORKER_CHATS = 15
        const val GUARD_RANGE = 15
        const val ANGER_RANGE = 15

        const val LEFT_OPEN = "loc.inactivefencegate_l"
        const val RIGHT_OPEN = "loc.inactivefencegate_r"
        const val INVISIBLE_WALL = "loc.inviswall"

        // A timed loc is gone one tick before its duration is up.
        const val OPEN_TICKS = 3

        val LEFT_TILE = CoordGrid(2945, 3041, 0)
        val RIGHT_TILE = CoordGrid(2945, 3042, 0)
        val LEFT_OPEN_TILE = CoordGrid(2944, 3041, 0)
        val RIGHT_OPEN_TILE = CoordGrid(2943, 3041, 0)
    }
}
