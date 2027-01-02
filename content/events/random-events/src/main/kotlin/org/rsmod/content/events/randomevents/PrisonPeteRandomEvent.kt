package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MesAnimType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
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
    private val locRepo: LocRepository,
    private val protectedAccess: ProtectedAccessLauncher,
) : EvilBobInvitation("prison_pete", INVITATION, events) {
    private val eventRooms = support.rooms
    private lateinit var balloonTiles: Map<Int, CoordGrid>

    /**
     * [wanted] is the animal shape the lever showed, zero until it is pulled. [keyFits] tells
     * whether the key the player was last given is the right one, and is null without a key.
     */
    private class Puzzle(
        val balloons: Set<Npc>,
        val doors: List<LocInfo>,
        var keys: Int = 0,
        var wanted: Int = 0,
        var keyFits: Boolean? = null,
        var leverPulled: Boolean = false,
    ) {
        val solved: Boolean
            get() = keys >= ROUNDS
    }

    override fun ScriptContext.eventStartup() {
        balloonTiles = requireEnum(BALLOON_TILES)
        onOpNpc1(PETE) { talkPete(it.npc) }
        onOpNpcU(PETE) {
            if (it.objType.gameval == KEY) {
                giveKey(it.npc)
            } else {
                pete("No thanks, I don't want that just now.")
            }
        }
        onOpHeld1(KEY) { returnKey() }
        onOpLoc1(LEVER) { pullLever() }
        for (door in LOCKED_DOORS) {
            onOpLoc1(door) {
                if (puzzle() != null) pete("Oi! We'll be using the exit that's over here.")
            }
        }
        for (balloon in BALLOONS) {
            onOpNpc1(balloon) { pop(it.npc) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            follow(
                npc,
                "Do you wanna meet my pet? His name's Pete. Or has this amulet of humanspeak " +
                    "broken again?",
            )
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        player.balloonOrder = support.random.of(1, BALLOON_ORDERS)
        room.onExit = { it.balloonOrder = 0 }
        room.onTick = { prisoner -> checkEscape(room, prisoner) }
        val pete = eventRooms.spawn(room, PETE, PETE_TILE)
        val doors =
            DOOR_TILES.map { tile ->
                val coords = eventRooms.local(room, tile)
                checkNotNull(locRepo.findExact(coords, LocShape.CentrepieceStraight))
            }
        room.state = Puzzle(spawnBalloons(room).toSet(), doors)
        pete.facePlayer(player)
        mes("Welcome to ScapeRune.")
        var leave = false
        startDialogue(pete) {
            chatNpc(sad, "So you've been captured too?")
            chatPlayer(confused, "Captured?")
            chatNpc(sad, "Yes, Evil Bob captured me and stuck me in this prison.")
            leave = explain()
        }
        if (leave) leavePrison(room)
    }

    private fun spawnBalloons(room: EventRooms.Room): List<Npc> =
        balloonTiles.map { (number, tile) ->
            val balloon = eventRooms.spawn(room, BALLOONS[number % BALLOONS.size], tile)
            balloon.mode = NpcMode.Wander
            balloon.wanderRange = WANDER_RANGE
            balloon
        }

    private suspend fun ProtectedAccess.pete(line: String, mood: Dialogue.() -> MesAnimType = { neutral }) {
        startDialogue { chatNpcSpecific("Prison Pete", PETE, mood(), line) }
    }

    suspend fun ProtectedAccess.talkPete(pete: Npc) {
        val puzzle = puzzle() ?: return
        val room = eventRooms.room(player) ?: return
        if (puzzle.solved) return pete(LEAVE_LINE)
        if (KEY in inv) return giveKey(pete)
        var leave = false
        startDialogue(pete) {
            val asksPlace =
                choice2("What is this place?", true, "How do I get out of here?", false)
            if (asksPlace) {
                chatPlayer(quiz, "What is this place?")
                chatNpc(
                    neutral,
                    "Don't you remember? This is ScapeRune's prison. Evil Bob caught you and " +
                        "brought you here.",
                )
                chatPlayer(
                    angry,
                    "What gives him the right to lock me up? I demand to see a lawyer! I know " +
                        "my rights!",
                )
                chatNpc(
                    sad,
                    "Evil Bob doesn't care about people's rights. He's cruel and utterly " +
                        "merciless. He's a cat.",
                )
            }
            leave = explain()
        }
        if (leave) leavePrison(room)
    }

    private fun ProtectedAccess.leavePrison(room: EventRooms.Room) {
        if (eventRooms.room(player) !== room) return
        eventRooms.leave(player)
        mes("You leave the prison.")
    }

    /** True when the player wants to leave without helping. */
    private suspend fun Dialogue.explain(): Boolean {
        chatPlayer(angry, "How do I get out of here? I can't be held captive by a cat!")
        chatNpc(
            neutral,
            "Some of these balloon animals have keys in them, and if you pull the big lever it " +
                "tells you which shape animal contains the correct key, but I can never find it.",
        )
        chatNpc(
            neutral,
            "You need to pull the lever to find out which shape animal contains the key, then " +
                "pop that sort of animal to get the key.",
        )
        chatNpc(neutral, "Bring me any keys you get and I'll try them on the doors.")
        val leave = choice2("Okay.", false, "But I want to leave now.", true)
        if (!leave) {
            chatPlayer(neutral, "Okay.")
            return false
        }
        chatPlayer(sad, "But I want to leave now.")
        chatNpc(sad, "Oh. Well I guess you can leave but I'll still be stuck here.")
        return choice2("Yes.", true, "No.", false, title = "Leave the event?")
    }

    private suspend fun ProtectedAccess.pullLever() {
        val puzzle = puzzle() ?: return
        if (puzzle.solved) return pete(LEAVE_LINE)
        if (KEY in inv) return pete(BRING_KEY_LINE)
        if (puzzle.wanted == 0) {
            puzzle.wanted = support.random.of(1, ANIMAL_MODELS.size)
        }
        ifOpenMainModal(INTERFACE)
        ifSetModel(INTERFACE_MODEL, ANIMAL_MODELS[puzzle.wanted - 1].asRSCM(RSCMType.MODELS))
        if (puzzle.leverPulled) return
        puzzle.leverPulled = true
        pete(
            "That's right, pull it. Then remember what kind of animal shape you see. That's the " +
                "animal that contains the right key.",
        )
    }

    suspend fun ProtectedAccess.pop(balloon: Npc) {
        val puzzle = puzzle() ?: return
        if (balloon !in puzzle.balloons) return
        if (puzzle.solved) return pete(LEAVE_LINE)
        if (KEY in inv) return pete(BRING_KEY_LINE)
        if (puzzle.wanted == 0) {
            return pete("You're meant to pull the lever to find out which sort of animal to pop!")
        }
        if (inv.isFull()) return mes("You need a free inventory space to hold the key.")
        puzzle.keyFits = animalOf(balloon, player.balloonOrder) == puzzle.wanted
        balloon.resetMovement()
        balloon.mode = NpcMode.None
        balloon.anim(POP_ANIM)
        invAdd(inv, KEY, 1)
        delay(1)
        if (balloon.isSlotAssigned) {
            npcRepo.despawn(balloon, RESPAWN_TICKS)
        }
        pete("Great, now you've got a key! Bring it to me so I can try it on the doors.") { happy }
    }

    suspend fun ProtectedAccess.returnKey() {
        val room = eventRooms.room(player)?.takeIf { puzzle() != null }
        val pete = room?.npcs?.firstOrNull { it.isType(PETE) }
        if (pete == null) {
            invDel(inv, KEY)
            return
        }
        if (!player.isWithinDistance(pete, 1)) {
            playerWalk(eventRooms.nearestOpen(pete.coords.translateX(-1)))
        }
        giveKey(pete)
    }

    private suspend fun ProtectedAccess.giveKey(pete: Npc) {
        val puzzle = puzzle() ?: return
        val fits = puzzle.keyFits
        if (invDel(inv, KEY, inv.count(KEY)).failure || fits == null) return
        puzzle.keyFits = null
        puzzle.wanted = 0
        if (fits) {
            puzzle.doors.getOrNull(puzzle.keys)?.let { locRepo.del(it, Int.MAX_VALUE) }
            puzzle.keys++
        } else {
            puzzle.doors.take(puzzle.keys).forEach { locRepo.add(it, Int.MAX_VALUE) }
            puzzle.keys = 0
        }
        if (puzzle.solved) {
            eventRooms.room(player)?.reward = { helper, tile ->
                support.rewards.roll(helper, RandomEventDropTables.PRISON_PETE, dropTile = tile)
            }
        }
        midiJingle(if (fits) RIGHT_JINGLE else WRONG_JINGLE)
        startDialogue(pete) {
            chatNpc(happy, "Ooh, thanks! I'll see if it's the right one...")
            when {
                !fits ->
                    chatNpc(
                        sad,
                        "Aww, that was the wrong key! You must have popped the wrong sort of " +
                            "animal. Try the big lever again - it'll tell you which animal to pop.",
                    )
                !puzzle.solved ->
                    chatNpc(
                        happy,
                        "Hooray, you got the right one! Now pull the lever again and let's get " +
                            "the next portal unlocked!",
                    )
                else -> {
                    chatNpc(
                        happy,
                        "You did it, you got all the keys right! Thank you! You're my friend " +
                            "FOREVER!",
                    )
                    chatPlayer(happy, "Let's get out of here before that cat notices.")
                }
            }
        }
    }

    private fun checkEscape(room: EventRooms.Room, prisoner: Player) {
        if ((room.state as? Puzzle)?.solved != true) return
        if (eventRooms.static(room, prisoner.coords).x < EXIT_X) return
        protectedAccess.launch(prisoner) {
            if (eventRooms.room(player) !== room) return@launch
            mes("You quickly escape the prison with Pete.")
            eventRooms.leave(player)
            startDialogue {
                chatNpcSpecific(
                    "Prison Pete",
                    PETE,
                    happy,
                    "Thanks a lot for your help! Here, have a present:",
                )
                chatPlayer(happy, "Thanks! See you around!")
            }
        }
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
        const val KEY = "obj.prisonpete_key"
        private const val RIGHT_JINGLE = "jingle.prisonpete_sucess"
        private const val WRONG_JINGLE = "jingle.prisonpete_fail"
        private const val LEAVE_LINE =
            "Come on, we should leave before Evil Bob comes back! You go first; I'll follow along."
        private const val BRING_KEY_LINE =
            "Hey, bring me that key you've got! I wanna get out of here!"

        /** The corridor behind the three portals. */
        private const val EXIT_X = 2101
        val DOOR_TILES = listOf(CoordGrid(2098, 4466), CoordGrid(2099, 4466), CoordGrid(2100, 4466))
        private val LOCKED_DOORS =
            listOf(
                "loc.fai_falador_party_neg_room_door_bars_big_mirror",
                "loc.fai_falador_party_neg_room_door_bars_mirror",
            )
        const val BALLOON_TILES = "enum.random_event_balloon_tiles"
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
