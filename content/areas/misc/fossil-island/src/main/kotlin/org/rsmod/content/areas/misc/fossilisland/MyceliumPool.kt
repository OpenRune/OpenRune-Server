package org.rsmod.content.areas.misc.fossilisland

import jakarta.inject.Inject
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifCloseModal
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.FossilIslandFossilRow
import org.rsmod.api.table.FossilIslandFossilSizeRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.poolCalcite by intVarBit("varbit.fossil_pool_calcite")
private var Player.poolPyrophosphite by intVarBit("varbit.fossil_pool_pyrophosphite")
private var Player.poolIterations by intVarBit("varbit.fossil_pool_iterations")
private var Player.poolFinished by intVarBit("varbit.fossil_pool_finished")
private var Player.poolRinsed by intVarBit("varbit.fossil_pool_rinsed")
private var Player.bobber by intVarBit("varbit.fossil_pool_bob")
private var Player.previousBobber by intVarBit("varbit.fossil_pool_bob_previous")
private var Player.bobberPoked by intVarBit("varbit.fossil_pool_hit_bobber")
private var Player.ticksToStep by intVarp("varp.fossil_pool_run")

/**
 * The mycelium pool turns fossils into enriched bones. While the player is near, a step every 10 to
 * 13 ticks brings the end closer and may bring up a fossil, which can be lost unless it is poked.
 */
class MyceliumPool
@Inject
constructor(private val eventBus: EventBus, private val random: GameRandom) : PluginScript() {
    private val sizes: List<FossilIslandFossilSizeRow> by lazy {
        Fossils.sizes.filter { it.size != Fossils.PLANT }
    }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_hopper") { useHopper() }
        onOpLoc1("loc.fossil_pool_gate_closed") { openGate() }
        onOpLoc1("loc.fossil_rinsing_pool_empty") { checkEmptyRinsingPool() }
        onOpLoc1("loc.fossil_rinsing_pool_full") { takeBones() }
        onOpNpc1("npc.fossil_pool_bobber") { pokeBobber() }

        onIfModalButton("component.fossil_pool:small") { addFossil { it.size == SMALL } }
        onIfModalButton("component.fossil_pool:medium") { addFossil { it.size == MEDIUM } }
        onIfModalButton("component.fossil_pool:large") { addFossil { it.size == Fossils.LARGE } }
        onIfModalButton("component.fossil_pool:rare") { addFossil { it.size == RARE } }
        onIfModalButton("component.fossil_pool:plant") { addFossil { it.size == Fossils.PLANT } }
        onIfModalButton("component.fossil_pool:unid") { addFossil { !it.identified } }
        onIfModalButton("component.fossil_pool:calcium_button") { addCalcite() }
        onIfModalButton("component.fossil_pool:phosphate_button") { addPyrophosphite() }

        onPlayerSoftTimer(POOL_TIMER) { player.tickPool() }
        onPlayerQueue(FINISHED_QUEUE) { mesbox(FINISHED) }
    }

    private suspend fun ProtectedAccess.useHopper() {
        arriveDelay()
        if (player.poolRinsed != 0) {
            mes(RINSING_POOL_FULL)
            mesbox(RINSING_POOL_FULL)
            return
        }
        if (player.poolFinished != 0) {
            mes(FINISHED)
            mesbox(FINISHED)
            return
        }
        ifOpenSide("interface.fossil_pool")
        player.showContents()
        ifOpenOverlay("interface.fossil_pool_overlay", "component.toplevel_osrs_stretch:overlay_hud")
        player.showIterations()
        softTimer(POOL_TIMER, 1, afterInteractions = true)
        // UNVERIFIED: no recording comes back to a pool that was left bubbling.
        if (player.ticksToStep == 0 && player.canReact()) {
            player.ticksToStep = random.of(STEP_TICKS)
        }
    }

    fun ProtectedAccess.addFossil(accepts: (FossilIslandFossilRow) -> Boolean) {
        if (!player.takesMore()) {
            return
        }
        val slot = inv.indexOfFirst { obj -> Fossils.of(obj)?.let(accepts) == true }
        val fossil = if (slot == -1) null else Fossils.of(inv[slot])
        if (fossil == null) {
            mes("You don't have any of those to add to the pool.")
            return
        }
        // UNVERIFIED: the limits are the wiki's; what a full pool answers is not recorded.
        if (player.fossilsAdded() >= FOSSIL_LIMIT) {
            return
        }
        if (invDel(inv, fossil.fossilGameval, 1, slot = slot).failure) {
            return
        }
        val dissolves =
            fossil.size == Fossils.PLANT ||
                !fossil.identified && fossil.size == Fossils.LARGE && random.randomBoolean(2)
        if (dissolves) {
            mes("The fossil dissolves entirely as it enters the pool.")
            return
        }
        val pool = checkNotNull(sizes.first { it.size == fossil.size }.poolVarbit)
        vars[pool] = vars[pool] + 1
        player.added()
    }

    fun ProtectedAccess.addCalcite() {
        if (addCrystal("obj.fossil_calcite", player.poolCalcite)) {
            player.poolCalcite++
            spam("You add the crystal of calcite to the pool.")
            player.added()
        }
    }

    fun ProtectedAccess.addPyrophosphite() {
        if (addCrystal("obj.fossil_pyrophosphite", player.poolPyrophosphite)) {
            player.poolPyrophosphite++
            spam("You add the crystal of pyrophosphite to the pool.")
            player.added()
        }
    }

    private fun ProtectedAccess.addCrystal(obj: String, inPool: Int): Boolean {
        if (!player.takesMore()) {
            return false
        }
        if (obj !in inv) {
            mes("You don't have any of that to add.")
            return false
        }
        return inPool < CRYSTAL_LIMIT && invDel(inv, obj, 1).success
    }

    private fun Player.takesMore(): Boolean = poolFinished == 0 && poolRinsed == 0

    /** The client gets the number of steps from before the addition. */
    private fun Player.added() {
        showContents()
        showIterations()
        poolIterations =
            if (poolIterations == 0) MAX_ITERATIONS else minOf(MAX_ITERATIONS, poolIterations + 1)
        if (ticksToStep == 0 && canReact()) {
            mes("The pool begins to bubble.")
            // The timer still runs in the tick of the click.
            ticksToStep = random.of(STEP_TICKS) + 1
        }
    }

    private fun Player.canReact(): Boolean =
        poolCalcite >= CRYSTALS_NEEDED && poolPyrophosphite >= CRYSTALS_NEEDED && fossilsAdded() > 0

    private fun Player.tickPool() {
        if (!isByPool()) {
            stopWatching()
            return
        }
        if (ticksToStep > 0) {
            ticksToStep--
            if (ticksToStep == 0) {
                stepPool()
            }
        }
    }

    private fun Player.stopWatching() {
        clearSoftTimer(POOL_TIMER)
        ticksToStep = 0
        ifCloseOverlay("interface.fossil_pool_overlay", eventBus)
    }

    /**
     * UNVERIFIED: the odds here fit the 38 recorded steps. An unpoked fossil was lost in about half
     * of the cases and never while crystals were used up, which happened in a third of the steps.
     */
    fun Player.stepPool() {
        if (poolCalcite < CRYSTALS_NEEDED || poolPyrophosphite < CRYSTALS_NEEDED) {
            showContents()
            showIterations()
            return
        }
        val dissolved = bobber != 0 && random.randomBoolean(2) && loseFossil()
        val next = nextBobber()
        previousBobber = bobber
        bobber = next
        if (bobber != 0) {
            mes("A fossil bobs to the surface and begins to degrade.", ChatType.Spam)
        }
        bobberPoked = 0
        poolIterations--
        if (!dissolved && random.randomBoolean(3)) {
            poolCalcite--
            poolPyrophosphite--
        }
        if (poolIterations == 0) {
            finish()
            return
        }
        showContents()
        showIterations()
        ticksToStep = random.of(STEP_TICKS)
    }

    private fun Player.nextBobber(): Int {
        val hadBobber = bobber != 0 || bobberPoked != 0
        if (hadBobber && random.randomBoolean(3)) {
            return 0
        }
        val last = if (bobber != 0) bobber else previousBobber
        return random.pick((1..BOBBERS).filter { it != last })
    }

    private fun Player.loseFossil(): Boolean {
        val left = sizes.flatMap { size -> List(bonesLeft(size)) { size } }
        if (left.isEmpty()) {
            return false
        }
        mes("One of your fossils dissolves away as it was exposed to the air for too long.")
        val lost = checkNotNull(random.pick(left).lostVarbit)
        VarPlayerIntMapSetter.set(this, lost, vars[lost] + 1)
        return true
    }

    private fun Player.finish() {
        bobber = 0
        poolFinished = 1
        mes(FINISHED)
        stopWatching()
        showContents()
        showIterations()
        ifCloseModal("interface.fossil_pool", eventBus)
        queue(FINISHED_QUEUE, 1)
    }

    private fun ProtectedAccess.pokeBobber() {
        if (player.bobber == 0) {
            return
        }
        player.bobberPoked = 1
        player.previousBobber = player.bobber
        player.bobber = 0
    }

    suspend fun ProtectedAccess.openGate() {
        arriveDelay()
        if (player.poolRinsed != 0) {
            return
        }
        if (player.poolFinished == 0) {
            val flush =
                choice2(
                    "Flush the pool and lose all the contents.",
                    true,
                    "Leave it alone.",
                    false,
                    title = "<col=ff0000>The process has not finished!</col>",
                )
            if (flush) {
                ifClose()
                player.emptyPool()
            } else {
                mesbox("You don't need to do that at the moment.")
            }
            return
        }
        anim("seq.human_pickuptable")
        player.poolRinsed = 1
        mesbox(
            "You open the sluice, allowing the contents of the pool to drain into the rinsing pool."
        )
    }

    private suspend fun ProtectedAccess.checkEmptyRinsingPool() {
        arriveDelay()
        if (player.poolFinished == 0) {
            mesbox(
                "You need to finish the chemical reaction in the main pool before you can take " +
                    "anything from this pool."
            )
        } else {
            mes("You need to move the finished bones into the rinsing pool first.")
        }
    }

    suspend fun ProtectedAccess.takeBones() {
        arriveDelay()
        if (player.poolRinsed == 0) {
            return
        }
        val bones = sizes.sumOf { player.bonesLeft(it) }
        if (inv.freeSpace() < bones) {
            mes("You need $bones free spaces in your inventory to take those.")
            return
        }
        for (size in sizes) {
            val left = player.bonesLeft(size)
            if (left > 0) {
                invAdd(inv, checkNotNull(size.boneGameval), left)
            }
        }
        player.emptyPool()
    }

    private fun Player.emptyPool() {
        for (size in sizes) {
            VarPlayerIntMapSetter.set(this, checkNotNull(size.poolVarbit), 0)
            VarPlayerIntMapSetter.set(this, checkNotNull(size.lostVarbit), 0)
        }
        poolCalcite = 0
        poolPyrophosphite = 0
        poolIterations = 0
        poolFinished = 0
        poolRinsed = 0
        bobberPoked = 0
        bobber = 0
        previousBobber = 0
        ticksToStep = 0
    }

    private fun Player.inPool(size: FossilIslandFossilSizeRow): Int =
        vars[checkNotNull(size.poolVarbit)]

    private fun Player.bonesLeft(size: FossilIslandFossilSizeRow): Int =
        inPool(size) - vars[checkNotNull(size.lostVarbit)]

    private fun Player.fossilsAdded(): Int = sizes.sumOf { inPool(it) }

    private fun Player.showContents() {
        val (small, medium, large, rare) = sizes.map { inPool(it) }
        runClientScript(CONTENTS_SCRIPT, small, medium, large, rare, poolCalcite, poolPyrophosphite)
    }

    private fun Player.showIterations() {
        runClientScript(ITERATIONS_SCRIPT, poolIterations)
    }

    private fun Player.isByPool(): Boolean {
        val dx = coords.x - POOL.x
        val dz = coords.z - POOL.z
        return coords.level == POOL.level && dx * dx + dz * dz < POOL_RADIUS * POOL_RADIUS
    }

    private companion object {
        const val SMALL = 0
        const val MEDIUM = 1
        const val RARE = 3

        const val POOL_TIMER = "timer.fossil_pool"
        const val FINISHED_QUEUE = "queue.fossil_pool_finished"
        const val CONTENTS_SCRIPT = 2014
        const val ITERATIONS_SCRIPT = 2015

        const val MAX_ITERATIONS = 10
        const val CRYSTALS_NEEDED = 3
        const val CRYSTAL_LIMIT = 10
        const val FOSSIL_LIMIT = 28
        const val BOBBERS = 8
        val STEP_TICKS = 10..13

        const val POOL_RADIUS = 11
        val POOL = CoordGrid(3689, 3883, 0)

        const val FINISHED =
            "The chemical process in the pool has finished and you should now transfer the " +
                "contents to the rinsing pool."
        const val RINSING_POOL_FULL =
            "The rinsing pool must be empty before you start a new process."
    }
}
