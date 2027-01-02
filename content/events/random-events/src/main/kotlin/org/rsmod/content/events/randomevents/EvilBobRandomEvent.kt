package org.rsmod.content.events.randomevents

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class EvilBobRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val objRepo: ObjRepository,
) : EvilBobInvitation("evil_bob", OUTSIDE, events) {
    private val eventRooms = support.rooms

    private class Island(
        val goodSpot: Int,
        var mistakes: Int = 0,
        var fed: Int = 0,
        var asleep: Boolean = false,
    ) {
        val required: Int
            get() = 1 + mistakes
    }

    override fun ScriptContext.eventStartup() {
        onOpLoc1(FISHING_SPOT) { fish(it.loc.coords) }
        onOpLoc1(PORTAL) { enterPortal() }
        onOpLocU(POT, CAUGHT_CORRECT) { uncook(CAUGHT_CORRECT, UNCOOKED_CORRECT) }
        onOpLocU(POT, CAUGHT_WRONG) { uncook(CAUGHT_WRONG, UNCOOKED_WRONG) }
        onOpNpc1(BOB) { talkBob(it.npc) }
        onOpNpc1(SERVANT) { talkServant(it.npc) }
        onOpNpc1(SLEEPING_BOB) {
            if (island(player) != null) mes("Evil Bob appears to be sleeping, best not to wake him up.")
        }
        onOpNpcU(BOB) { feed(it.npc, it.objType.gameval) }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            follow(
                npc,
                "Hey, ${player.displayName}, come with me if you like fishing! Or has this " +
                    "amulet of humanspeak broken again?",
            )
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val island = Island(support.random.of(SPOT_NAMES.size))
        room.state = island
        val bob = eventRooms.spawn(room, BOB, BOB_TILE)
        val servant = eventRooms.spawn(room, SERVANT, SERVANT_TILE)
        servant.mode = NpcMode.Wander
        servant.wanderRange = SERVANT_WANDER_RANGE
        for (tile in NET_TILES) {
            objRepo.add(NET, eventRooms.local(room, tile), TIME_LIMIT_TICKS, player)
        }
        startDialogue(bob) {
            chatPlayer(confused, "Huh?")
            chatPlayer(confused, "Where am I?")
            chatNpc(neutral, "On my island.")
            chatPlayer(angry, "Take me to your leader!")
            chatNpc(angry, "I am your leader, you are but a slave!")
            chatPlayer(angry, "I am not a slave, I am a free person!")
            chatNpc(laugh, "Ah-ha-ha-ha-ha-ha!")
        }
        startDialogue(servant) {
            chatPlayer(angry, "I need help, I've been kidnapped by an evil cat!")
            chatNpc(worried, "Meow! Errr... I c-c-c-can't help you... He'll kill us all!")
            chatPlayer(angry, "Now you listen to me! He's just a little cat! There must be something I can do!")
            chatNpc(worried, hint(island))
        }
        mes("Take a fishing net from the beach, catch the right fish, uncook it and feed it to Evil Bob.")
    }

    private fun island(player: Player): Island? {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return null
        return room.state as? Island
    }

    suspend fun ProtectedAccess.fish(spotCoords: CoordGrid) {
        val island = island(player) ?: return
        val room = eventRooms.room(player) ?: return
        val seq =
            when {
                player.inv.count(NET) > 0 || player.inv.count(SMALL_NET) > 0 -> SMALL_NET_SEQ
                player.inv.count(BIG_NET) > 0 -> BIG_NET_SEQ
                else -> {
                    mes("You need a fishing net to fish here. There are some lying on the beach.")
                    return
                }
            }
        if (inv.isFull()) {
            mes("Your inventory is too full to hold any fish.")
            return
        }
        anim(seq)
        mes("You cast your net into the water...")
        delay(3)
        resetAnim()
        if (eventRooms.room(player) !== room) return
        val spot = spotOf(eventRooms.static(room, spotCoords))
        val fish = if (spot == island.goodSpot) CAUGHT_CORRECT else CAUGHT_WRONG
        player.invAddOrDrop(objRepo, fish, 1)
        objbox(
            fish,
            "You catch a... what is this?? Is this a fish?? And... it's cooked already??",
        )
    }

    private fun ProtectedAccess.uncook(from: String, to: String) {
        if (invDel(inv, from).failure) return
        player.invAddOrDrop(objRepo, to, 1)
        mes("The pot turns the fish back into an uncooked one.")
    }

    suspend fun ProtectedAccess.feed(bob: Npc, fish: String) {
        val island = island(player) ?: return
        if (island.asleep) return
        when (fish) {
            UNCOOKED_CORRECT -> {
                if (invDel(inv, fish).failure) return
                island.fed++
            }
            UNCOOKED_WRONG -> {
                if (invDel(inv, fish).failure) return
                island.mistakes++
                startDialogue(bob) {
                    chatNpc(angry, "What was this? That was absolutely disgusting!")
                    chatNpc(angry, "Don't you know what kind of fish I like? Talk to my other servants for some advice.")
                }
                return
            }
            CAUGHT_CORRECT,
            CAUGHT_WRONG -> {
                startDialogue(bob) {
                    chatNpc(
                        angry,
                        "What, are you giving me cooked fish? What am I going to do with that? " +
                            "Uncook it first!",
                    )
                    chatPlayer(confused, "Errr... Uncook it?")
                    chatNpc(
                        angry,
                        "You heard me! There's the cold fire, by the trees, now get uncooking!",
                    )
                }
                return
            }
            else -> {
                startDialogue(bob) {
                    chatNpc(
                        angry,
                        "What am I to do with that? Catch me some fish, puny human!",
                    )
                }
                return
            }
        }
        if (island.fed < island.required) {
            startDialogue(bob) {
                chatNpc(happy, "Mmm, mmm... that's delicious.")
                chatNpc(angry, "Now get me another one, you no good human!")
            }
            return
        }
        island.asleep = true
        fallAsleep(bob)
    }

    private suspend fun ProtectedAccess.fallAsleep(bob: Npc) {
        val room = eventRooms.room(player) ?: return
        val sleeper = eventRooms.spawn(room, SLEEPING_BOB, eventRooms.static(room, bob.coords))
        eventRooms.despawn(room, bob)
        sleeper.say("ZZZzzz")
        startDialogue {
            chatNpcSpecific(
                "Evil Bob",
                OUTSIDE,
                happy,
                "Mmm, mmm... that's... mmm... delicious... Now, let me take... a little... " +
                    "catnap...",
            )
        }
        mes("Evil Bob falls asleep. Leave through the portal.")
        val servant = room.npcs.firstOrNull { it.isType(SERVANT) } ?: return
        sayGoodbye(servant)
    }

    private suspend fun ProtectedAccess.enterPortal() {
        val island = island(player) ?: return
        if (!island.asleep) {
            val leave =
                choice2(
                    "Leave without a reward.",
                    true,
                    "Stay here.",
                    false,
                    "Evil Bob is still awake.",
                )
            if (leave && island(player) === island) eventRooms.leave(player)
            return
        }
        val magic = player.statBase("stat.magic") >= MAGIC_REWARD_LEVEL && support.random.of(2) == 0
        if (!eventRooms.leave(player)) return
        player.say("Be seeing you!")
        anim(RASPBERRY)
        statAdvance(
            if (magic) "stat.magic" else "stat.fishing",
            REWARD_XP,
            rate = 1.0,
            globalRate = 1.0,
        )
        mes("You feel somehow that you've become better at ${if (magic) "Magic" else "Fishing"}.")
    }

    private suspend fun ProtectedAccess.talkBob(bob: Npc) {
        if (island(player) == null) return
        startDialogue(bob) {
            chatPlayer(angry, "Let me out of here!")
            chatNpc(angry, "I will never let you go, ${player.displayName}!")
            val topic =
                choice4(
                    "Why not?",
                    1,
                    "What's it all about?",
                    2,
                    "How is it possible that you're talking?",
                    3,
                    "What did you do to Bob?",
                    4,
                )
            when (topic) {
                1 -> whyNot()
                2 -> allAbout()
                3 -> talkingCat()
                else -> otherBob()
            }
        }
    }

    private suspend fun Dialogue.whyNot() {
        chatPlayer(quiz, "Why not?")
        chatNpc(shifty, "Uhm...")
        chatNpc(angry, "Because I say so! And because I can never have enough servants!")
        chatNpc(angry, "Now catch me some fish, I'm hungry.")
        chatPlayer(quiz, "What fish, where?")
        chatNpc(angry, "Talk to my other servants, and hurry it up!")
    }

    private suspend fun Dialogue.allAbout() {
        chatPlayer(quiz, "What's it all about?")
        chatNpc(neutral, "Sit down and I'll tell you. It's a question of servant shortage.")
        chatPlayer(neutral, "Go on.")
        chatNpc(
            neutral,
            "You are a skilled worker. A human like you is worth a great deal as a slave.",
        )
        chatPlayer(
            angry,
            "A slave?? I will have nothing to do with you. Is that clear? Absolutely nothing.",
        )
        chatNpc(
            neutral,
            "Now be reasonable little human. It's just a matter of time before you will do " +
                "everything I ask you to. Play along and this can be a very nice place.",
        )
        chatPlayer(
            angry,
            "I will not make any deals with you. I'm a human. I will not be pushed, numbered, " +
                "meowed at, teleported or enslaved. My life is my own.",
        )
        chatNpc(neutral, "Is it?")
        chatPlayer(angry, "Yes. You won't hold me.")
        chatNpc(neutral, "Won't I?")
        chatNpc(neutral, "Let me assure you there's no way out.")
        chatNpc(neutral, "Just ask my servants!")
    }

    private suspend fun Dialogue.talkingCat() {
        chatPlayer(quiz, "How is it possible that you're talking?")
        chatNpc(quiz, "How is it possible that you're not meowing?")
        chatPlayer(confused, "Meowing?? Why would I be meowing?")
        chatNpc(
            neutral,
            "Most humans do, that's why I'm wearing this amulet of Man speak... but I do try to " +
                "train my staff in civilised speech.",
        )
        chatNpc(
            neutral,
            "Ah, but I suppose things are slightly different in your world... what a dreadful " +
                "place that must be.",
        )
        chatPlayer(sad, "I think I'm getting a headache...")
    }

    private suspend fun Dialogue.otherBob() {
        chatPlayer(angry, "What did you do to Bob?")
        chatNpc(confused, "Bob? I am Bob!")
        chatNpc(
            neutral,
            "Oh, you mean the Bob in your world? Nothing. I am an incarnation of Bob here on " +
                "ScapeRune.",
        )
        chatPlayer(confused, "What, you mean this is... like some kind of mirror land?")
        chatNpc(
            neutral,
            "Something like that... somewhere in ScapeRune there must be a human servant called " +
                "${player.displayName}.",
        )
        chatNpc(
            angry,
            "But you work just as well for me! Now get to work, human! Fish for me!",
        )
    }

    private suspend fun ProtectedAccess.talkServant(servant: Npc) {
        val island = island(player) ?: return
        if (island.asleep) {
            sayGoodbye(servant)
            return
        }
        startDialogue(servant) { chatNpc(worried, hint(island)) }
    }

    private suspend fun ProtectedAccess.sayGoodbye(servant: Npc) {
        startDialogue(servant) {
            chatPlayer(happy, "He's asleep! Quick, come with me!")
            chatNpc(sad, "L-l-leave? No... this island is all I know.")
            chatNpc(worried, "Hurry to the portal, ${player.displayName}, before he wakes up!")
        }
    }

    private fun hint(island: Island): String =
        "Look... over t-t-there! The ${SPOT_NAMES[island.goodSpot]} fishing spot c-c-contains " +
            "the f-f-f-fish he likes. Uncook it before you give it to him."

    private fun spotOf(static: CoordGrid): Int =
        when {
            static.x < WEST_LIMIT -> WEST
            static.x > EAST_LIMIT -> EAST
            static.z > NORTH_LIMIT -> NORTH
            else -> SOUTH
        }

    companion object {
        const val KIND = "evil_bob"
        const val OUTSIDE = "npc.macro_evil_bob_outside"
        const val BOB = "npc.random_event_evil_bob_awake"
        const val SLEEPING_BOB = "npc.macro_evil_bob_island"
        const val RASPBERRY = "seq.emote_ya_boo_sucks"
        const val SERVANT = "npc.macro_evil_bob_female_servant"
        const val FISHING_SPOT = "loc.macro_evil_bob_fishing_spot"
        private const val SERVANT_WANDER_RANGE = 5
        const val PORTAL = "loc.macro_evil_bob_portal"
        const val POT = "loc.macro_evil_bob_uncook_pot"
        const val NET = "obj.evil_bob_net"
        const val SMALL_NET = "obj.net"
        const val BIG_NET = "obj.big_net"
        const val SMALL_NET_SEQ = "seq.human_smallnet"
        const val BIG_NET_SEQ = "seq.human_largenet"
        const val CAUGHT_CORRECT = "obj.evil_bob_cooked_fish_correct"
        const val CAUGHT_WRONG = "obj.evil_bob_cooked_fish_incorrect"
        const val UNCOOKED_CORRECT = "obj.evil_bob_uncooked_fish_correct"
        const val UNCOOKED_WRONG = "obj.evil_bob_uncooked_fish_incorrect"
        val ISLAND_ITEMS =
            listOf(NET, CAUGHT_CORRECT, CAUGHT_WRONG, UNCOOKED_CORRECT, UNCOOKED_WRONG)
        val SPOT_NAMES = listOf("northern", "western", "eastern", "southern")
        const val NORTH = 0
        const val WEST = 1
        const val EAST = 2
        const val SOUTH = 3
        const val WEST_LIMIT = 2515
        const val EAST_LIMIT = 2540
        const val NORTH_LIMIT = 4777
        const val SQUARE_X = 39
        const val SQUARE_Z = 74
        const val TIME_LIMIT_TICKS = 1500
        const val REWARD_XP = 650.0
        const val MAGIC_REWARD_LEVEL = 51
        val ARRIVAL = CoordGrid(2524, 4775)
        val BOB_TILE = CoordGrid(2527, 4781)
        val SERVANT_TILE = CoordGrid(2527, 4777)
        val NET_TILES =
            listOf(
                CoordGrid(2518, 4768),
                CoordGrid(2533, 4769),
                CoordGrid(2535, 4772),
                CoordGrid(2536, 4783),
                CoordGrid(2533, 4784),
                CoordGrid(2516, 4784),
                CoordGrid(2520, 4786),
            )
    }
}
