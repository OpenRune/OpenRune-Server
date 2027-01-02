package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/** Picks which of the 24 orders of the four animal shapes the balloon npcs show. */
private var Player.balloonOrder by intVarBit("varbit.prisonpete_multinpcs")

@Singleton
class PrisonPeteRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val npcRepo: NpcRepository,
) :
    RandomEvent("prison_pete", INVITATION, null, events) {
    private val eventRooms = support.rooms

    /** [wanted] is the animal shape the lever showed, zero until it is pulled. */
    private class Puzzle(val balloons: Set<Npc>, var keys: Int = 0, var wanted: Int = 0)

    override fun greeting(name: String): String = "Hello, $name! Got a minute?"

    override fun callouts(name: String): List<String> =
        listOf("Please, $name, I need a hand!", "Over here, $name!", "Ehem... $name?")

    override fun ScriptContext.eventStartup() {
        onOpNpc1(PETE) { talkPete(it.npc) }
        onOpLoc1(LEVER) { pullLever() }
        for (balloon in BALLOONS) {
            onOpNpc1(balloon) { pop(it.npc) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var accepted = false
        startDialogue(npc) {
            chatNpc(
                worried,
                "${player.displayName}, I've been locked up in Prison Pete's cell and the balloon " +
                    "animals hold the key. Will you help me pop the right ones?",
            )
            accepted = choice2("Yes, I'll help.", true, "No thanks.", false)
            if (!accepted) chatNpc(sad, "Oh dear. I'll wait for someone else.")
        }
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        player.balloonOrder = support.random.of(1, BALLOON_ORDERS)
        room.onExit = { it.balloonOrder = 0 }
        val pete = eventRooms.spawn(room, PETE, PETE_TILE)
        val balloons = spawnBalloons(room)
        room.state = Puzzle(balloons.toSet())
        pete.facePlayer(player)
        mes("Welcome to ScapeRune.")
        startDialogue(pete) {
            chatNpc(sad, "So you've been captured too?")
            chatPlayer(confused, "Captured?")
            chatNpc(sad, "Yes, Evil Bob captured me and stuck me in this prison.")
            explain()
        }
    }

    private fun spawnBalloons(room: EventRooms.Room): List<Npc> =
        enum<Int, CoordGrid>(BALLOON_TILES).backing.mapNotNull { (number, tile) ->
            val type = BALLOONS[number % BALLOONS.size]
            val balloon = eventRooms.spawn(room, type, tile ?: return@mapNotNull null)
            balloon.mode = NpcMode.Wander
            balloon.wanderRange = WANDER_RANGE
            balloon
        }

    private suspend fun ProtectedAccess.talkPete(pete: Npc) {
        if (puzzle() == null) return
        var leave = false
        startDialogue(pete) {
            chatPlayer(angry, "How do I get out of here? I can't be held captive by a cat!")
            explain()
            leave = choice2("Okay.", false, "But I want to leave now.", true)
            if (leave) {
                chatNpc(sad, "Oh. Well I guess you can leave but I'll still be stuck here.")
                leave = choice2("Yes.", true, "No.", false, title = "Leave the event?")
            }
        }
        if (leave && eventRooms.leave(player)) {
            mes("You leave the prison.")
        }
    }

    private suspend fun Dialogue.explain() {
        chatNpc(
            neutral,
            "Some of these balloon animals have keys in them, and if you pull the big lever it " +
                "tells you which shape animal contains the correct key.",
        )
        chatNpc(
            neutral,
            "Pull the lever, then pop that sort of animal to get the key. I need three right " +
                "keys in a row to get out.",
        )
    }

    private suspend fun ProtectedAccess.pullLever() {
        val puzzle = puzzle() ?: return
        if (puzzle.wanted == 0) {
            puzzle.wanted = support.random.of(1, ANIMAL_MODELS.size)
        }
        ifOpenMainModal(INTERFACE)
        ifSetModel(INTERFACE_MODEL, ANIMAL_MODELS[puzzle.wanted - 1].asRSCM(RSCMType.MODELS))
    }

    suspend fun ProtectedAccess.pop(balloon: Npc) {
        val puzzle = puzzle() ?: return
        if (balloon !in puzzle.balloons) return
        val pete = eventRooms.room(player)?.npcs?.firstOrNull { it.isType(PETE) } ?: return
        if (puzzle.wanted == 0) {
            startDialogue(pete) {
                chatNpc(
                    neutral,
                    "You're meant to pull the lever to find out which sort of animal to pop!",
                )
            }
            return
        }
        val correct = animalOf(balloon, player.balloonOrder) == puzzle.wanted
        puzzle.wanted = 0
        puzzle.keys = if (correct) puzzle.keys + 1 else 0
        balloon.resetMovement()
        balloon.mode = NpcMode.None
        balloon.anim(POP_ANIM)
        delay(1)
        if (balloon.isSlotAssigned) {
            npcRepo.despawn(balloon, RESPAWN_TICKS)
        }
        startDialogue(pete) {
            chatNpc(happy, "Ooh, thanks! I'll see if it's the right one...")
            if (!correct) {
                chatNpc(
                    sad,
                    "Aww, that was the wrong key! You must have popped the wrong sort of animal. " +
                        "Try the big lever again - it'll tell you which animal to pop.",
                )
            } else if (puzzle.keys < ROUNDS) {
                chatNpc(
                    happy,
                    "Hooray, you got the right one! Now pull the lever again and let's get the " +
                        "next one unlocked!",
                )
            } else {
                chatNpc(
                    happy,
                    "You did it, you got all the keys right! Thank you! You're my friend FOREVER!",
                )
            }
        }
        if (puzzle.keys < ROUNDS || !eventRooms.leave(player)) return
        val (item, count) = support.random.pick(support.rewards.table(REWARDS))
        support.rewards.give(player, item, count)
    }

    /** The animal shape the lever showed [player], or zero. */
    fun wantedAnimal(player: Player): Int =
        (eventRooms.room(player)?.state as? Puzzle)?.wanted ?: 0

    /** The animal shape, one based, that [balloon] shows under the given [order]. */
    fun animalOf(balloon: Npc, order: Int): Int {
        val shown = balloon.visType.multiNpc[order].toInt() and 0xFFFF
        val gameval = ServerCacheManager.getNpc(shown)?.gameval
        return ANIMAL_NPCS.indexOfFirst { gameval in it } + 1
    }

    private fun ProtectedAccess.puzzle(): Puzzle? {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return null
        return room.state as? Puzzle
    }

    companion object {
        const val KIND = "prison_pete"
        const val INVITATION = "npc.macro_evil_bob_prison"
        const val PETE = "npc.prisonpete_pete"
        const val LEVER = "loc.fai_falador_party_neg_room_lever"
        const val INTERFACE = "interface.prisonpete"
        const val INTERFACE_MODEL = "component.prisonpete:balloon1"
        const val REWARDS = "random_event_prison_pete_rewards"
        const val BALLOON_TILES = "random_event_balloon_tiles"
        const val POP_ANIM = "seq.balloon_pop"
        const val WANDER_RANGE = 5
        const val RESPAWN_TICKS = 10
        const val ROUNDS = 3
        const val BALLOON_ORDERS = 24
        const val SQUARE_X = 32
        const val SQUARE_Z = 69
        const val TIME_LIMIT_TICKS = 3000
        val BALLOONS =
            listOf(
                "npc.prisonpete_balloon1",
                "npc.prisonpete_balloon2",
                "npc.prisonpete_balloon3",
                "npc.prisonpete_balloon4",
            )
        val ANIMAL_NPCS =
            listOf(
                listOf("npc.prisonpete_balloon_model_1a", "npc.prisonpete_balloon_model_1b"),
                listOf("npc.prisonpete_balloon_model_2a", "npc.prisonpete_balloon_model_2b"),
                listOf("npc.prisonpete_balloon_model_3a", "npc.prisonpete_balloon_model_3b"),
                listOf("npc.prisonpete_balloon_model_4a", "npc.prisonpete_balloon_model_4b"),
            )
        val ANIMAL_MODELS =
            listOf(
                "models.random_event_balloon_animal_1",
                "models.random_event_balloon_animal_2",
                "models.random_event_balloon_animal_3",
                "models.random_event_balloon_animal_4",
            )
        val ARRIVAL = CoordGrid(2090, 4466)
        val PETE_TILE = CoordGrid(2093, 4466)
    }
}
