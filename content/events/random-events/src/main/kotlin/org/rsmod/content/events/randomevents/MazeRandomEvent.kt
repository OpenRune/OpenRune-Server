package org.rsmod.content.events.randomevents

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

private var Player.rewardLeft by intVarp("varp.macro_transmit")

@Singleton
class MazeRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val support: RoomSupport,
    private val clock: MapClock,
    private val eventBus: EventBus,
    private val locRepo: LocRepository,
) : RandomEvent("maze", INVITATION, null, events) {
    private class Run(var chestsOpened: Int = 0)

    private val eventRooms = support.rooms

    override fun greeting(name: String): String = "Ah, $name! I have a challenge for you."

    override fun callouts(name: String): List<String> =
        listOf("A moment, $name.", "Will you not hear me out, $name?", "Hello, $name?")

    override fun ScriptContext.eventStartup() {
        onOpLoc1(SHRINE) { touch() }
        onOpLoc1(CHEST) { openChest(it.loc) }
        onOpLoc1(EMPTY_CHEST) { mes("The chest is empty.") }
        for (gate in GATES) {
            onOpLoc1(gate) { passGate(it.loc) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        var accepted = false
        startDialogue(npc) {
            chatNpc(
                neutral,
                "${player.displayName}, would you try my maze? Reach the strange shrine in the " +
                    "middle and you'll be rewarded. The longer you take, the less you get.",
            )
            accepted = choice2("I'll try it.", true, "No thanks.", false)
            if (!accepted) chatNpc(neutral, "Perhaps another time.")
        }
        if (!accepted) return
        val start = support.random.pick(STARTS)
        val room =
            eventRooms.enter(player, KIND, SQUARE_X, SQUARE_Z, start, TIME_LIMIT_TICKS)
                ?: return mes("Nothing happens.")
        showRewardLeft(player, room)
        mes("Find the strange shrine in the middle of the maze. Your reward shrinks as time passes.")
    }

    fun showRewardLeft(player: Player, room: EventRooms.Room) {
        room.state = Run()
        player.rewardLeft = rewardLeft(room)
        player.ifOpenOverlay(TIMER_OVERLAY, OVERLAY_TARGET, eventBus)
        room.onTick = { it.rewardLeft = rewardLeft(room) }
        room.onExit = {
            it.ifCloseOverlay(TIMER_OVERLAY, eventBus)
            it.rewardLeft = 0
        }
    }

    private fun rewardLeft(room: EventRooms.Room): Int {
        val chests = (room.state as? Run)?.chestsOpened ?: 0
        return maxOf(0, potential(clock.cycle - room.startCycle) - chests)
    }

    private fun ProtectedAccess.openChest(chest: BoundLocInfo) {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return
        val run = room.state as? Run ?: return
        faceLoc(chest)
        anim(CHEST_SEQ)
        soundSynth(CHEST_SOUND)
        locRepo.change(chest, EMPTY_CHEST, CHEST_TICKS)
        run.chestsOpened++
        player.rewardLeft = rewardLeft(room)
        val (item, count) = support.random.pick(support.rewards.table(CHEST_LOOT))
        support.rewards.give(player, item, count, "You find in the chest")
    }

    /**
     * A gate is a wall on one edge of its tile, so passing it is a step over that edge. It can be
     * clicked from a tile beside it as well, and then the player first steps in front of it.
     */
    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        if (!eventRooms.inRoom(player, KIND)) return
        val (dx, dz) = WALL_SIDES[gate.angleId]
        val across = gate.coords.translate(dx, dz)
        val beyond = (coords.x - gate.coords.x) * dx + (coords.z - gate.coords.z) * dz > 0
        val near = if (beyond) across else gate.coords
        if (coords != near) {
            walk(near)
            delay(2)
            if (coords != near) return
        }
        swingOpen(gate, across)
        soundSynth(GATE_SOUND)
        walk(if (beyond) gate.coords else across)
        delay(GATE_TICKS)
    }

    /** The open gate is left out where it would take the place of another wall. */
    private fun swingOpen(gate: BoundLocInfo, across: CoordGrid) {
        locRepo.del(gate, GATE_TICKS)
        val occupied = locRepo.findAll(across).any { it.layer == gate.layer }
        if (occupied) return
        locRepo.add(across, OPEN_GATE, GATE_TICKS, gate.turnAngle(rotations = 1), gate.shape)
    }

    private fun ProtectedAccess.touch() {
        val room = eventRooms.room(player)?.takeIf { it.kind == KIND } ?: return
        val potential = rewardLeft(room)
        if (!eventRooms.leave(player)) return
        if (potential <= 0) {
            player.mes("You took too long and the shrine gives you nothing.")
            return
        }
        player.mes("The shrine sends you back. Your reward potential was $potential%.")
        reward(player, potential)
    }

    private fun reward(player: Player, potential: Int) {
        val table = support.rewards.table(REWARDS)
        val level = player.roomTotalLevel().coerceIn(1, ROOM_MAX_TOTAL_LEVEL)
        repeat(PICKS) {
            val (item, divisor) = support.random.pick(table)
            support.rewards.give(player, item, amount(divisor, level, potential))
        }
    }

    companion object {
        const val KIND = "maze"
        const val INVITATION = "npc.macro_maze_invitation"
        const val SHRINE = "loc.macro_maze_complete"
        const val CHEST = "loc.macro_maze_chest"
        const val EMPTY_CHEST = "loc.macro_maze_chestempty"
        const val CHEST_LOOT = "random_event_maze_chest"
        const val CHEST_SEQ = "seq.human_openchest"
        const val CHEST_SOUND = "synth.chest_open"
        const val CHEST_TICKS = 100
        const val OPEN_GATE = "loc.macro_maze_wallinactive"
        const val GATE_TICKS = 2
        const val GATE_SOUND = "synth.door_open"
        const val REWARDS = "random_event_maze_rewards"
        const val TIMER_OVERLAY = "interface.mazetimer"
        const val OVERLAY_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
        const val SQUARE_X = 45
        const val SQUARE_Z = 71
        const val PICKS = 3
        const val TICKS_PER_PERCENT = 5
        const val TIME_LIMIT_TICKS = 100 * TICKS_PER_PERCENT
        val GATES =
            listOf(
                "loc.macro_maze_walllow",
                "loc.macro_maze_walllow_safe1",
                "loc.macro_maze_walllow_safe2",
                "loc.macro_maze_walllow_safe3",
                "loc.macro_maze_walllow_safe4",
            )
        /** Tile offset across the wall, by loc angle: west, north, east, south. */
        private val WALL_SIDES = listOf(-1 to 0, 0 to 1, 1 to 0, 0 to -1)
        val STARTS =
            listOf(
                CoordGrid(2891, 4555),
                CoordGrid(2937, 4551),
                CoordGrid(2887, 4601),
                CoordGrid(2937, 4601),
            )

        fun potential(elapsedTicks: Int): Int = 100 - elapsedTicks / TICKS_PER_PERCENT

        /** Total level times the potential as a fraction, times 10/3, over the item's divisor. */
        fun amount(divisor: Int, totalLevel: Int, potential: Int): Int =
            maxOf(1, totalLevel * potential * 10 / (300 * divisor))
    }
}
