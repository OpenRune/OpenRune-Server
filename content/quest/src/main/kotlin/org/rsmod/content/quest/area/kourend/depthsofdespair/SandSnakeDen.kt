package org.rsmod.content.quest.area.kourend.depthsofdespair

import jakarta.inject.Inject
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.ACCORD
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_ACCORD_FOUND
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_IN_CAVES
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_IN_DEN
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_KILL_SNAKE
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_SNAKE_DEAD
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.game.MapClock
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The bottom of the Crabclaw Caves. Every visit is a private copy of it. */
class SandSnakeDen
@Inject
constructor(
    private val quest: DepthsOfDespairQuest,
    private val instances: InstanceManager,
    private val clock: MapClock,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1("loc.hosidiusquest_rope_top") { climbDown() }
        onOpLoc1("loc.hosidiusquest_rope_bottom") { climbUp() }
        onOpLoc1("loc.hosidiusquest_rock_snake") {
            arriveDelay()
            climbOver(it.loc)
        }
        onOpLoc1("loc.hosidiusquest_chest") { searchChest() }
        onOpNpc1(ARTUR) { startDialogue(it.npc) { artur() } }
    }

    private suspend fun ProtectedAccess.climbDown() {
        arriveDelay()
        val stage = quest.stage(player)
        if (stage !in STAGE_IN_CAVES until STAGE_COMPLETE) {
            startDialogue { chatPlayer(neutral, "I don't really want to go down there again.") }
            return
        }
        mes("You climb down the rope.")
        anim("seq.human_pickupfloor")
        delay(1)
        val spec = if (stage < STAGE_SNAKE_DEAD) GUARDED else UNGUARDED
        val den = instances.create(player, KEY, spec, InstanceAccess.Private, clock.cycle)
        if (den !is InstanceManager.Result.Created) {
            if (den is InstanceManager.Result.Failed) mes(den.reason)
            return
        }
        instances.npcsForInstance(den.session.id).forEach { it.respawns = false }
        telejump(den.enter, TeleportType.Exempt)
        instances.finalizeEntry(player, den.session, clock.cycle)
        quest.advance(player, STAGE_IN_CAVES, STAGE_IN_DEN)
    }

    private suspend fun ProtectedAccess.climbUp() {
        arriveDelay()
        val session = instances.sessionForPlayer(player) ?: return
        mes("You climb up the rope.")
        // UNVERIFIED: the animation.
        anim("seq.human_reachforladder")
        delay(1)
        telejump(instances.leave(player, session, clock.cycle), TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.searchChest() {
        arriveDelay()
        if (quest.stage(player) < STAGE_SNAKE_DEAD) {
            // UNVERIFIED: that the snake has to be dead first, and the wording.
            mes("You can't search the chest while the snake is guarding it.")
            return
        }
        if (player.owns(ACCORD)) {
            mes("You have already recovered the Accord.")
            return
        }
        if (!invAdd(inv, ACCORD).success) {
            mes("You do not have enough inventory space to loot this chest.")
            return
        }
        quest.findAccord(player)
        objbox(
            ACCORD,
            zoom = 400,
            "You search the chest and find the original Royal Accord of Twill.",
        )
    }

    private suspend fun Dialogue.artur() {
        when (quest.stage(player)) {
            STAGE_IN_DEN -> askForHelp()
            STAGE_KILL_SNAKE -> {
                chatNpc(quiz, "Have you killed that snake yet?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(neutral, "The sooner you kill it, the sooner I can head home.")
            }
            STAGE_SNAKE_DEAD -> {
                chatPlayer(neutral, "It's dead.")
                chatNpc(happy, "Great. Now we just need to empty that chest. Would you mind?")
                chatPlayer(neutral, "...")
                chatPlayer(neutral, "Fine. Wait here.")
            }
            STAGE_ACCORD_FOUND -> sendHome()
        }
    }

    private suspend fun Dialogue.askForHelp() {
        chatNpc(neutral, "Hello. I wasn't expecting to see anyone else down here.")
        chatPlayer(quiz, "Are you Artur Hosidius?")
        chatNpc(quiz, "That's me. Who are you?")
        chatPlayer(
            neutral,
            "I'm ${player.displayName}. Your father sent me to find you. He's worried about you.",
        )
        chatNpc(
            neutral,
            "He really shouldn't worry, I'm fine. I'll head home as soon as I've finished here.",
        )
        chatPlayer(
            neutral,
            "Well could I help speed things along in some way? I promised him I'd get you home.",
        )
        chatNpc(
            neutral,
            "Now that you mention it, I could use some help. There's a chest in the next cave " +
                "with something important in it. It's got a big snake guarding it though.",
        )
        chatPlayer(quiz, "By something important do you mean the Royal Accord of Twill?")
        chatNpc(quiz, "How did you know that?")
        chatPlayer(quiz, "How do you think I found you?")
        chatNpc(
            quiz,
            "Oh. Well as you already seem to know, yes I'm here looking for the Royal Accord of " +
                "Twill. I think it's in that chest, but the snake is in the way. Could you kill " +
                "it for me?",
        )
        chatPlayer(quiz, "Can't you do it yourself?")
        chatNpc(neutral, "I tried, but I'm not very good at fighting.")
        quest.advance(player, STAGE_IN_DEN, STAGE_KILL_SNAKE)
        chatPlayer(neutral, "Typical. Fine, I'll kill the snake. Just wait here.")
    }

    private suspend fun Dialogue.sendHome() {
        chatPlayer(neutral, "I've emptied that chest.")
        chatNpc(quiz, "And?")
        chatPlayer(neutral, "I found the Accord.")
        chatNpc(happy, "Great! Hand it over then.")
        chatPlayer(neutral, "Not yet. You'll get it once you've returned home.")
        chatNpc(
            neutral,
            "Eugh. Fine, I'll go home. But you'd better not run off with the Accord.",
        )
        if (choice2(ACCORD_QUESTION, true, PROMISE, false)) {
            chatPlayer(quiz, ACCORD_QUESTION)
            chatNpc(neutral, "Why wouldn't I want it? $GOLDEN_AGE")
            discussAccord("Fair enough. Now let's be off.")
        } else {
            chatPlayer(neutral, PROMISE)
        }
    }

    internal companion object {
        const val SNAKE = "npc.hosidiusquest_snake"

        private const val ARTUR = "npc.hosidiusquest_son_caves"
        private const val ACCORD_QUESTION = "Why do you want the Accord anyway?"
        private const val PROMISE = "I won't. Now let's get going."

        private const val KEY = "sand_snake_den"
        private const val MAP_SQUARE = 6808
        private val FOOT_OF_ROPE = CoordGrid(1677, 9747)

        // UNVERIFIED: the tile.
        private val TOP_OF_ROPE = CoordGrid(1673, 9800)

        private val ARTUR_SPAWN = InstanceNpc(ARTUR, CoordGrid(1681, 9752))
        private val SNAKE_SPAWN = InstanceNpc(SNAKE, CoordGrid(1696, 9754))

        private val GUARDED = den(ARTUR_SPAWN, SNAKE_SPAWN)
        private val UNGUARDED = den(ARTUR_SPAWN)

        private fun den(vararg npcs: InstanceNpc): InstanceSpec =
            InstanceSpec(
                fee = 0,
                maxPlayers = 1,
                reclaimTicks = 0,
                graceTicks = 0,
                destroyWhenEmpty = true,
                area =
                    InstanceArea.copyRegions(
                        centerRegionId = MAP_SQUARE,
                        gridSize = 1,
                        enterCoord = FOOT_OF_ROPE.run { RegionLocal(level, mx, mz, lx, lz) },
                        exitCoord = TOP_OF_ROPE,
                        npcSpawns = npcs.toList(),
                    ),
                settingsRowId = 0,
                recordsKillTime = { false },
            )
    }
}

class SandSnakeKillHook @Inject constructor(private val quest: DepthsOfDespairQuest) :
    NpcDeathKillHook {
    override fun onKill(context: NpcDeathKillContext) {
        if (!context.npc.isType(SandSnakeDen.SNAKE)) return
        // UNVERIFIED: that the kill counts for players who have not talked to Artur yet.
        quest.advance(context.hero, STAGE_IN_DEN, STAGE_SNAKE_DEAD)
        quest.advance(context.hero, STAGE_KILL_SNAKE, STAGE_SNAKE_DEAD)
    }
}
