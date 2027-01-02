package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class BeekeeperRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val outfits: EventOutfits,
    private val worldRepo: WorldRepository,
) : RandomEvent("beekeeper", INVITATION, null, events) {
    private val eventRooms = support.rooms

    override fun greeting(name: String): String = "I need your help, $name!"

    override fun callouts(name: String): List<String> =
        listOf("I need your help, $name!", "Hello, $name?", "Please help me, $name.")

    override fun ScriptContext.eventStartup() {
        onOpNpc1(KEEPER) { talkKeeper(it.npc) }
        onIfModalButton(CONFIRM) { confirm() }
        for (from in STARTS + DESTINATIONS) {
            for (into in STARTS + DESTINATIONS) {
                if (from !== into) {
                    onIfModalDrag(from.component, into.component) { move(from, into) }
                }
            }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val accepted =
            invite(
                npc,
                "I'm sorry to bother you, ${player.displayName}, but I need some help with a bee " +
                    "hive.",
                "Ooh, a bee hive. I'll help you.",
                "Buzz off!",
            )
        if (!accepted) return
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, ARRIVAL, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        val keeper = eventRooms.spawn(room, KEEPER, KEEPER_TILE)
        room.state = ATTEMPTS
        room.onExit = { visitor ->
            VarPlayerIntMapSetter.set(visitor, ATTEMPTS_LEFT, 0)
            VarPlayerIntMapSetter.set(visitor, END_CONDITION, 0)
        }
        VarPlayerIntMapSetter.set(player, ATTEMPTS_LEFT, ATTEMPTS + 1)
        delay(2)
        keeper.facePlayer(player)
        startDialogue(keeper) {
            chatNpc(
                happy,
                "Ah, ${player.displayName}. I'm sorry to drag you away like this, but I need " +
                    "some help building a new hive for my bees.",
            )
            chatPlayer(quiz, "What do you expect me to do?")
            chatNpc(
                happy,
                "All the parts of the beehive are jumbled up. You've got to put them in the " +
                    "correct order for building a hive.",
            )
            chatPlayer(neutral, "Oh, very well. Let's take a look...")
        }
        openHive()
    }

    private suspend fun ProtectedAccess.talkKeeper(keeper: Npc) {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return
        if (room.reward != null) return
        var leave = false
        startDialogue(keeper) {
            chatNpc(quiz, "Is something the matter?")
            leave = choice2("Let me look at the hive again.", false, "I want to leave.", true)
        }
        if (eventRooms.room(player) !== room) return
        if (leave) eventRooms.leave(player) else openHive()
    }

    private fun ProtectedAccess.openHive() {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return
        VarPlayerIntMapSetter.set(player, ATTEMPTS_LEFT, room.state as Int)
        val parts = support.shuffled((1..DESTINATIONS.size).toList())
        for ((index, slot) in STARTS.withIndex()) {
            setHivePart(slot, parts[index])
            setHivePart(DESTINATIONS[index], 0)
        }
        ifOpenMainModal(INTERFACE)
        for (slot in STARTS + DESTINATIONS) {
            ifSetEvents(slot.component, -1..-1, IfEvent.Depth1, IfEvent.DragTarget)
        }
        ifSetEvents(CONFIRM, -1..-1, IfEvent.Op1)
    }

    private fun ProtectedAccess.move(from: Slot, into: Slot) {
        if (!eventRooms.inRoom(player, KIND)) return
        val moved = player.vars[from.varbit]
        setHivePart(from, player.vars[into.varbit])
        setHivePart(into, moved)
    }

    private suspend fun ProtectedAccess.confirm() {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return
        val built = DESTINATIONS.map { player.vars[it.varbit] } == (1..DESTINATIONS.size).toList()
        ifClose()
        if (built) {
            if (room.reward != null) return
            room.reward = ::award
            VarPlayerIntMapSetter.set(player, END_CONDITION, 1)
            soundSynth(BUILD_SOUND)
            val keeper = room.npcs.first()
            startDialogue(keeper) {
                chatNpc(happy, "That's perfect! I'll get some bees moved in immediately.")
                chatNpc(
                    happy,
                    "Now, I'm sure I must have something to offer you for all your help...",
                )
            }
            if (eventRooms.room(player) !== room) return
            spotanim(TELEPORT_SPOTANIM, height = TELEPORT_HEIGHT)
            anim(TELEPORT_SEQ)
            soundArea(worldRepo, player.coords, TELEPORT_SOUND)
            delay(TELEPORT_TICKS)
            if (eventRooms.room(player) === room) eventRooms.leave(player)
            return
        }
        val attempts = (room.state as Int) - 1
        room.state = attempts
        if (attempts > 0) {
            mesbox("The hive doesn't fit together like that. You have $attempts attempts left.")
            if (eventRooms.inRoom(player, KIND)) openHive()
        } else if (eventRooms.leave(player)) {
            player.mes("The bees chase you off. You get nothing for your trouble.")
        }
    }

    private fun ProtectedAccess.setHivePart(slot: Slot, part: Int) {
        VarPlayerIntMapSetter.set(player, slot.varbit, part)
    }

    private class Slot(val component: String, val varbit: String)

    fun award(player: Player, tile: CoordGrid = player.coords) {
        val missing = outfits.missing(player, EventOutfits.BEEKEEPER)
        if (missing.isEmpty()) {
            val coins = support.random.of(MIN_COINS, MAX_COINS)
            support.rewards.give(player, RoomSupport.COINS, coins, dropTile = tile)
            support.rewards.give(player, FLAX, support.random.of(1, MAX_FLAX), dropTile = tile)
        } else {
            support.rewards.give(player, support.random.pick(missing), dropTile = tile)
        }
        support.rewards.give(player, GenieRandomEvent.LAMP, dropTile = tile)
    }

    companion object {
        const val KIND = "beekeeper"
        const val INVITATION = "npc.macro_beekeeper_invitation"
        const val KEEPER = "npc.macro_beekeeper"
        const val INTERFACE = "interface.beehive"
        const val CONFIRM = "component.beehive:confirm"
        const val FLAX = "obj.cert_flax"
        const val MAX_FLAX = 27
        private const val ATTEMPTS_LEFT = "varbit.beekeeper_attemptsremaining"
        private const val END_CONDITION = "varbit.beekeeper_endcondition"
        private const val BUILD_SOUND = "synth.poh_build_wood"
        private const val TELEPORT_SPOTANIM = "spotanim.teleport_casting"
        private const val TELEPORT_HEIGHT = 92
        private const val TELEPORT_SEQ = "seq.human_castteleport"
        private const val TELEPORT_SOUND = "synth.teleport_all"
        private const val TELEPORT_TICKS = 3
        const val ATTEMPTS = 6
        const val MIN_COINS = 30
        const val MAX_COINS = 99
        const val SQUARE_X = 30
        const val SQUARE_Z = 78
        const val TIME_LIMIT_TICKS = 3000
        val ARRIVAL = CoordGrid(1926, 5042)
        val KEEPER_TILE = CoordGrid(1925, 5045)

        /** Parts 1 to 4 are lid, body, entrance and legs, which is also the order they go in. */
        private val STARTS =
            listOf(
                Slot("component.beehive:start_1", "varbit.beekeeper_start_1"),
                Slot("component.beehive:start_2", "varbit.beekeeper_start_2"),
                Slot("component.beehive:start_3", "varbit.beekeeper_start_3"),
                Slot("component.beehive:start_4", "varbit.beekeeper_start_4"),
            )
        private val DESTINATIONS =
            listOf(
                Slot("component.beehive:dest_1", "varbit.beekeeper_dest_1"),
                Slot("component.beehive:dest_2", "varbit.beekeeper_dest_2"),
                Slot("component.beehive:dest_3", "varbit.beekeeper_dest_3"),
                Slot("component.beehive:dest_4", "varbit.beekeeper_dest_4"),
            )
    }
}
