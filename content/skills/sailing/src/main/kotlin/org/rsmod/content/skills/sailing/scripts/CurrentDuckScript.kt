package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSpot
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * - Track-current, aboard and within 8 tiles of a duck task's start (after Current Affairs and at
 *   22 Sailing; the quest's own Catherby current always): the duck is placed in the water and
 *   swims the current's captured route a tile a tick, quacking as it sets off on each leg, and
 *   stops at its end, quacking every 10 ticks for two minutes.
 * - Collect, from the deck within 12 tiles once it has stopped: the task is charted (125 XP, and
 *   again on every later run) and the duck climbs back into the inventory.
 * - While a duck is out, the tools compartment won't hand out another until it is collected or its
 *   two minutes are up. Dismiss sends the held duck back to the compartment.
 * Ours: the duck is seen by everyone nearby, though only its owner can collect it.
 */
@Singleton
class CurrentDuckScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val world: WorldRepository,
    private val collision: CollisionFlagMap,
    private val clock: MapClock,
) : PluginScript() {
    private class Duck(
        val player: Player,
        val spot: ChartingSpot,
        val npc: Npc,
        val steps: List<CoordGrid>,
        val legs: Set<Int>,
    ) {
        var reached = 0
        var stoppedAt = -1
        var stuckTicks = 0
    }

    private val ducks = HashMap<Player, Duck>()

    /** The duck [player] has out at sea, if any. */
    fun duckOf(player: Player): Npc? = ducks[player]?.npc

    /** Whether [player]'s duck has come to a stop and waits to be collected. */
    fun isStopped(player: Player): Boolean = (ducks[player]?.stoppedAt ?: -1) >= 0

    override fun ScriptContext.startup() {
        val item = checkNotNull(ServerCacheManager.getItem(DUCK.asRSCM(RSCMType.OBJ)))
        for ((index, op) in item.interfaceOptions.withIndex()) {
            val action: (suspend ProtectedAccess.() -> Unit)? =
                when (op?.lowercase()) {
                    "track-current" -> { { trackCurrent() } }
                    "inspect" -> { { objbox(DUCK, INSPECT) } }
                    "dismiss" -> { { dismiss() } }
                    else -> null
                }
            action ?: continue
            when (index + 1) {
                1 -> onOpHeld1(item) { action() }
                2 -> onOpHeld2(item) { action() }
                3 -> onOpHeld3(item) { action() }
                4 -> onOpHeld4(item) { action() }
                5 -> onOpHeld5(item) { action() }
            }
        }
        for (npc in listOf(NPC_MOVING, NPC_STOPPED)) {
            onOpNpc1(npc) { collect(it.npc) }
            onApNpc1(npc) { collect(it.npc) }
        }
        onEvent<GameLifecycle.StartCycle> { tick() }
        onPlayerLogin { player.refreshDeadline() }
        onPlayerLogout { ducks.remove(player)?.let { removeNpc(it) } }
    }

    /* Track-current */

    private suspend fun ProtectedAccess.trackCurrent() {
        val boat = boats.boatAboard(player)
        if (boat == null) {
            mes(NOT_ABOARD)
            return
        }
        val here = boat.entity.deckToRoot(player.coords)
        val spot = spotNear(here)
        if (spot == null || !canTrack(spot)) {
            mes(NOTHING)
            return
        }
        if (player in ducks || remainingSeconds(player) > 0) {
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
        }
        anim(SEQ_PLACE)
        delay(1)
        release(spot)
    }

    private fun ProtectedAccess.canTrack(spot: ChartingSpot): Boolean =
        spot.key == QUEST_CURRENT ||
            (SailingQuests.completed(player, CURRENT_AFFAIRS) && stat(Charting.SAILING) >= LEVEL)

    private fun spotNear(here: CoordGrid): ChartingSpot? =
        Charting.spotsOf(ChartingType.CurrentDuck)
            .filter { it.data.route.isNotEmpty() && it.data.location != null }
            .map { it to distance(checkNotNull(it.data.location), here) }
            .filter { it.second <= RELEASE_RANGE }
            .minByOrNull { it.second }
            ?.first

    private suspend fun ProtectedAccess.release(spot: ChartingSpot) {
        if (player in ducks || DUCK !in inv) {
            return
        }
        val route = spot.data.route
        val npc = Npc(NPC_MOVING, route.first())
        // The duck swims the sea, which is blocked to anything on foot.
        npc.moveRestrict = MoveRestrict.BlockedNormal
        // It follows the current, not a wander round where it was let go.
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        invDel(inv, DUCK, 1)
        mes(RELEASED)
        if (player.vars[ARROW_DISABLED] != 1) {
            player.setVarbit(HINT_ARROW, HINT_ARROW_DUCK)
            MiscOutput.hintArrowNpc(player, npc.slotId)
        }
        val steps = routeSteps(route)
        val duck = Duck(player, spot, npc, steps, legStarts(route, steps))
        ducks[player] = duck
        player.setDeadline((steps.size + 1) * SECONDS_PER_TICK + STOPPED_SECONDS)
        delay(1)
        if (ducks[player] === duck) {
            quack(duck, "Quack!", 1)
            npc.walk(steps)
        }
    }

    /* The swim and the wait */

    private fun tick() {
        if (ducks.isEmpty()) {
            return
        }
        for (duck in ducks.values.toList()) {
            if (duck.stoppedAt < 0) {
                swim(duck)
            } else {
                wait(duck)
            }
        }
    }

    private fun swim(duck: Duck) {
        duck.npc.mode = NpcMode.None
        val at = duck.npc.coords
        if (duck.reached < duck.steps.size && duck.steps[duck.reached] == at) {
            reach(duck)
        } else if (++duck.stuckTicks >= STUCK_TICKS && duck.reached < duck.steps.size) {
            // Something in the water the walk won't cross: on to the current's next tile.
            duck.npc.telejump(collision, duck.steps[duck.reached])
            reach(duck)
            duck.npc.walk(duck.steps.drop(duck.reached))
        }
        if (duck.reached >= duck.steps.size) {
            stop(duck)
        }
    }

    /** The duck is on its next step: the quack if a new leg sets off from it. */
    private fun reach(duck: Duck) {
        if (duck.reached + 1 in duck.legs) {
            quack(duck, "Quack!", 1)
        }
        duck.reached += 1
        duck.stuckTicks = 0
    }

    private fun List<CoordGrid>.indexOf(coords: CoordGrid, from: Int): Int {
        for (i in from.coerceAtLeast(0) until size) {
            if (this[i] == coords) {
                return i
            }
        }
        return -1
    }

    private fun stop(duck: Duck) {
        duck.stoppedAt = clock.cycle
        duck.npc.transmog(npcType(NPC_STOPPED), Int.MAX_VALUE)
        duck.player.mes(STOPPED)
        quack(duck, STOP_QUACK, 2)
        duck.player.setDeadline(STOPPED_SECONDS)
    }

    private fun wait(duck: Duck) {
        if (remainingSeconds(duck.player) <= 0) {
            finish(duck)
            return
        }
        if ((clock.cycle - duck.stoppedAt) % STOPPED_QUACK_TICKS == 0 && clock.cycle != duck.stoppedAt) {
            quack(duck, STOP_QUACK, 2)
        }
    }

    private fun quack(duck: Duck, text: String, times: Int) {
        duck.npc.say(text)
        repeat(times) { world.soundArea(duck.npc, SOUND_QUACK, delay = it * SECOND_QUACK_DELAY, radius = SOUND_RANGE) }
    }

    /* Collect */

    private suspend fun ProtectedAccess.collect(npc: Npc) {
        val duck = ducks[player]
        if (duck == null || duck.npc !== npc) {
            return
        }
        val boat = boats.boatAboard(player)
        val from = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        if (distance(from, npc.coords) > COLLECT_RANGE) {
            if (boat == null) {
                apRange(COLLECT_RANGE)
            }
            return
        }
        if (duck.stoppedAt < 0) {
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
        }
        anim(SEQ_PICKUP)
        delay(1)
        if (ducks[player] !== duck) {
            return
        }
        if (inv.isFull()) {
            mes(NO_ROOM)
            return
        }
        finish(duck)
        with(Charting) { chart(duck.spot, lines = emptyList()) }
        invAdd(inv, DUCK)
        objbox(DUCK, COLLECTED)
    }

    /* Dismiss */

    private fun ProtectedAccess.dismiss() {
        if (DUCK !in inv) {
            return
        }
        invDel(inv, DUCK, 1)
        mes(DISMISSED)
    }

    /** The duck out of the sea, and its variables back to 0. */
    private fun finish(duck: Duck) {
        ducks.remove(duck.player)
        removeNpc(duck)
        duck.player.setDeadline(0)
        duck.player.setVarbit(HINT_ARROW, 0)
        MiscOutput.hintArrowReset(duck.player)
    }

    private fun removeNpc(duck: Duck) {
        if (duck.npc.isValidTarget()) {
            npcRepo.del(duck.npc, Int.MAX_VALUE)
        }
    }

    private fun Player.setDeadline(seconds: Int) {
        VarPlayerIntMapSetter.set(this, DEADLINE, if (seconds <= 0) 0 else (nowSeconds() + seconds).toInt())
        refreshDeadline()
    }

    /** The client's reset variable, in epoch minutes as captured; 0 once passed. */
    private fun Player.refreshDeadline() {
        if (vars[DEADLINE] != 0 && vars[DEADLINE] <= nowSeconds()) {
            VarPlayerIntMapSetter.set(this, DEADLINE, 0)
        }
        val deadline = vars[DEADLINE]
        VarPlayerIntMapSetter.set(this, RESET, if (deadline == 0) 0 else (deadline + 59) / 60)
    }

    private fun npcType(name: String) = checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)))

    companion object {
        const val DUCK = "obj.sailing_charting_current_duck"
        const val NPC_MOVING = "npc.sailing_charting_current_duck_moving"
        const val NPC_STOPPED = "npc.sailing_charting_current_duck_stopped"
        const val SEQ_PLACE = "seq.human_sailing_charting_duck_place01"
        const val SEQ_PICKUP = "seq.human_sailing_charting_duck_pickup01"
        const val SOUND_QUACK = "synth.quack"
        const val SOUND_RANGE = 10
        const val SECOND_QUACK_DELAY = 12
        const val RESET = "varp.sailing_charting_current_duck_reset"
        const val DEADLINE = "varp.sailing_charting_current_duck_deadline"
        const val HINT_ARROW = "varbit.current_hint_arrow"
        const val HINT_ARROW_DUCK = 5
        const val ARROW_DISABLED = "varbit.sailing_current_duck_hintarrow_disabled"
        const val CURRENT_AFFAIRS = "quest_currentaffairs"
        const val QUEST_CURRENT = "current_duck_catherby_bay"
        const val LEVEL = 22
        const val RELEASE_RANGE = 8
        const val COLLECT_RANGE = 12
        const val STOPPED_SECONDS = 120
        const val STOPPED_QUACK_TICKS = 10
        const val STUCK_TICKS = 3
        const val SECONDS_PER_TICK = 1

        const val STOP_QUACK = "Quack! Quack! Quack!"
        const val RELEASED = "<col=3366ff>You release your current duck and he begins tracking the currents...</col>"
        const val STOPPED = "<col=3366ff>Your current duck comes to a stop.</col>"
        const val NOTHING = "You don't spot any currents worth tracking."
        const val COLLECTED =
            "The duck recognises your boat and climbs aboard. He shares the secrets of the currents he travelled on " +
                "with you."
        const val NOT_ABOARD = "You need to be on your boat to release the duck."
        const val NO_ROOM = "You don't have enough inventory space."
        const val INSPECT =
            "This duck can be used to chart the currents of the sea. Place him in an area where you wish to chart " +
                "currents, then collect the duck from wherever he ends up."
        const val DISMISSED = "You dismiss the duck and he flies away."

        private fun nowSeconds(): Long = System.currentTimeMillis() / 1000

        private fun distance(a: CoordGrid, b: CoordGrid): Int = max(abs(a.x - b.x), abs(a.z - b.z))

        /** Seconds until another duck may be taken from the tools compartment; 0 when it may. */
        fun remainingSeconds(player: Player): Int {
            val deadline = player.vars[DEADLINE]
            return if (deadline == 0) 0 else (deadline - nowSeconds()).toInt().coerceAtLeast(0)
        }

        /** Every tile of the route after its first, a tile a step (diagonals first). */
        fun routeSteps(route: List<CoordGrid>): List<CoordGrid> {
            val steps = ArrayList<CoordGrid>()
            var x = route.first().x
            var z = route.first().z
            for (next in route.drop(1)) {
                while (x != next.x || z != next.z) {
                    x += (next.x - x).sign
                    z += (next.z - z).sign
                    steps += CoordGrid(x, z, 0)
                }
            }
            return steps
        }

        /**
         * The steps that set off on a new leg (diagonal steps, then straight ones): a diagonal after a
         * straight step, or a turn between two steps of the same kind. Indexes into the steps.
         */
        fun legStarts(route: List<CoordGrid>, steps: List<CoordGrid>): Set<Int> {
            val starts = HashSet<Int>()
            fun direction(i: Int): Pair<Int, Int> {
                val from = if (i == 0) route.first() else steps[i - 1]
                return (steps[i].x - from.x) to (steps[i].z - from.z)
            }
            for (i in 1 until steps.size) {
                val (ax, az) = direction(i - 1)
                val (bx, bz) = direction(i)
                if (ax == bx && az == bz) {
                    continue
                }
                val diagonalBefore = ax != 0 && az != 0
                val diagonal = bx != 0 && bz != 0
                if (diagonal || !diagonalBefore) {
                    starts += i
                }
            }
            return starts
        }
    }
}
