package org.rsmod.content.events.randomevents

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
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
) : RandomEvent("evil_bob", OUTSIDE, null, events) {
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

    override fun greeting(name: String): String = "Hey, $name! Come and see my island!"

    override fun callouts(name: String): List<String> =
        listOf("Psst, $name!", "Over here, $name!", "Ehem... $name?")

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
        onOpNpcU(BOB) { feed(it.npc, support.rewards.symbol(it.objType)) }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var accepted = false
        startDialogue(npc) {
            chatNpc(
                happy,
                "${player.displayName}! I'm Evil Bob, and I'm cranky. Could you help me get to " +
                    "sleep? I'll take you to my island.",
            )
            accepted = choice2("All right.", true, "No thanks.", false)
            if (!accepted) chatNpc(sad, "Hmph. Fine.")
        }
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val island = Island(support.random.of(SPOT_NAMES.size))
        room.state = island
        room.onExit = { p -> dropItems(p) }
        eventRooms.spawn(room, BOB, BOB_TILE)
        val servant = eventRooms.spawn(room, SERVANT, SERVANT_TILE)
        servant.mode = NpcMode.Wander
        servant.wanderRange = SERVANT_WANDER_RANGE
        for (tile in NET_TILES) {
            objRepo.add(NET, eventRooms.local(room, tile), TIME_LIMIT_TICKS, player)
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
        mes("You catch a fish.")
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
            else -> {
                mes("Bob isn't interested in that.")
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
        fallAsleep(bob, island)
    }

    private suspend fun ProtectedAccess.fallAsleep(bob: Npc, island: Island) {
        val room = eventRooms.room(player) ?: return
        island.asleep = true
        val sleeper = eventRooms.spawn(room, SLEEPING_BOB, eventRooms.static(room, bob.coords))
        eventRooms.despawn(room, bob)
        sleeper.say("ZZZzzz")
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
        if (!eventRooms.leave(player)) return
        player.say("Be seeing you!")
        anim(RASPBERRY)
        val (item, count) = support.random.pick(support.rewards.table(PrisonPeteRandomEvent.REWARDS))
        support.rewards.give(player, item, count)
    }

    private suspend fun ProtectedAccess.talkBob(bob: Npc) {
        val island = island(player) ?: return
        startDialogue(bob) {
            chatPlayer(angry, "Let me out of here!")
            chatNpc(angry, "I will never let you go, ${player.displayName}!")
            chatNpc(angry, "Now catch me some fish, I'm hungry. Talk to my other servants, and hurry it up!")
        }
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

    private fun dropItems(player: Player) {
        for (item in ISLAND_ITEMS) {
            val count = player.inv.count(item)
            if (count > 0) player.invDel(player.inv, item, count)
        }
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
