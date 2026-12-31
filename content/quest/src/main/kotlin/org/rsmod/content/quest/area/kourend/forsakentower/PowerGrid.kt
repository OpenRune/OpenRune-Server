package org.rsmod.content.quest.area.kourend.forsakentower

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PowerGrid
@Inject
constructor(private val quest: ForsakenTowerQuest, private val random: GameRandom) :
    PluginScript() {
    private var Player.electricity by intVarBit("varbit.lovaquest_electricity")
    private var Player.foundCrank by boolVarBit("varbit.lovaquest_foundcrank")
    private var Player.gridShuffled by boolVarBit("varbit.lovaquest_power_grid_shuffle")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.lovaquest_tower_crate_crank") { searchCrate() }
        onOpLoc1("loc.lovaquest_tower_generator_inspect") { inspectGenerator() }
        onOpLoc1("loc.lovaquest_tower_generator_start") { startGenerator() }
        onOpLocU("loc.lovaquest_tower_generator_inspect", CRANK) { inspectGenerator() }
        onOpLocU("loc.lovaquest_tower_generator_start", CRANK) { startGenerator() }
        onOpLoc1("loc.lovaquest_power_grid_inspect") { inspectGrid() }
        onOpLoc1("loc.lovaquest_power_grid_align") {
            arriveDelay()
            alignGrid()
        }
        onIfModalButton("component.lovaquest_electricity:grid") { rotate(it) }
    }

    private suspend fun ProtectedAccess.searchCrate() {
        arriveDelay()
        if (player.electricity >= RUNNING || CRANK in inv) {
            // UNVERIFIED: the message.
            mes("You search the crate but find nothing of interest.")
            return
        }
        if (!take(CRANK)) return
        player.foundCrank = true
        objbox(CRANK, zoom = 400, "There is an old generator crank in the crate. You take it.")
    }

    private suspend fun ProtectedAccess.inspectGenerator() {
        arriveDelay()
        player.electricity = INSPECTED
        mesbox(CRANK_MISSING)
        if (CRANK in inv) crankGenerator()
    }

    private suspend fun ProtectedAccess.startGenerator() {
        arriveDelay()
        // UNVERIFIED: the message without the crank.
        if (CRANK in inv) crankGenerator() else mesbox(CRANK_MISSING)
    }

    private suspend fun ProtectedAccess.crankGenerator() {
        val start =
            choice2(
                "Start the generator.",
                true,
                "Leave it alone.",
                false,
                title = "You have a crank that can start the generator.",
            )
        if (!start || invDel(inv, CRANK).failure) return
        player.electricity = RUNNING
        mesbox("You use the crank to start up the generator.")
    }

    private suspend fun ProtectedAccess.inspectGrid() {
        arriveDelay()
        if (player.electricity < RUNNING) {
            // UNVERIFIED: the message.
            mesbox("It's an old power grid. It isn't receiving any power.")
            return
        }
        player.electricity = GRID_INSPECTED
        mesbox("It's an old power grid. It's receiving power, but it is not aligned.")
        alignGrid()
    }

    private suspend fun ProtectedAccess.alignGrid() {
        if (!choice2("Yes.", true, "No.", false, title = "Align the power grid?")) return
        if (!player.gridShuffled) {
            for (tile in TILES) {
                VarPlayerIntMapSetter.set(player, tile, random.of(0 until TURNS))
            }
            player.gridShuffled = true
        }
        ifOpenMainModal(INTERFACE)
        ifSetEvents("component.lovaquest_electricity:grid", TILES.indices, IfEvent.Op1, IfEvent.Op2)
    }

    /** The client turns the tile by itself and counts the same way, clockwise. */
    private suspend fun ProtectedAccess.rotate(event: IfModalButton) {
        val tile = TILES.getOrNull(event.comsub) ?: return
        if (player.electricity != GRID_INSPECTED) return
        val turns =
            when (event.op) {
                IfButtonOp.Op1 -> 1
                IfButtonOp.Op2 -> TURNS - 1
                else -> return
            }
        VarPlayerIntMapSetter.set(player, tile, (player.vars[tile] + turns) % TURNS)
        if (!isAligned(player)) return
        player.electricity = ALIGNED
        quest.solvePuzzle(player)
        ifClose()
        soundSynth("synth.found_gem")
        mesbox("You successfully align the power grid.")
    }

    private fun isAligned(player: Player): Boolean =
        TILES.withIndex().all { (index, tile) ->
            val turns = player.vars[tile]
            if (index in STRAIGHT_TILES) turns % 2 == 0 else turns == ALIGNED_TURNS[index]
        }

    private companion object {
        const val INSPECTED = 1
        const val RUNNING = 2
        const val GRID_INSPECTED = 3
        const val ALIGNED = 4
        const val TURNS = 4

        const val CRANK = "obj.lovaquest_crank"
        const val INTERFACE = "interface.lovaquest_electricity"
        const val CRANK_MISSING =
            "It's an old steam generator. There's some fuel already in it but it needs cranking " +
                "up to start it. However, the crank is missing."

        val ALIGNED_TURNS = "001001300301030331102022232001300012".map(Char::digitToInt)

        /** A straight wire looks the same after half a turn. */
        val STRAIGHT_TILES = setOf(4, 8, 14, 19, 31, 32)

        val TILES =
            listOf(
                "varbit.lovaquest_power_grid_a1",
                "varbit.lovaquest_power_grid_a2",
                "varbit.lovaquest_power_grid_a3",
                "varbit.lovaquest_power_grid_a4",
                "varbit.lovaquest_power_grid_a5",
                "varbit.lovaquest_power_grid_a6",
                "varbit.lovaquest_power_grid_b1",
                "varbit.lovaquest_power_grid_b2",
                "varbit.lovaquest_power_grid_b3",
                "varbit.lovaquest_power_grid_b4",
                "varbit.lovaquest_power_grid_b5",
                "varbit.lovaquest_power_grid_b6",
                "varbit.lovaquest_power_grid_c1",
                "varbit.lovaquest_power_grid_c2",
                "varbit.lovaquest_power_grid_c3",
                "varbit.lovaquest_power_grid_c4",
                "varbit.lovaquest_power_grid_c5",
                "varbit.lovaquest_power_grid_c6",
                "varbit.lovaquest_power_grid_d1",
                "varbit.lovaquest_power_grid_d2",
                "varbit.lovaquest_power_grid_d3",
                "varbit.lovaquest_power_grid_d4",
                "varbit.lovaquest_power_grid_d5",
                "varbit.lovaquest_power_grid_d6",
                "varbit.lovaquest_power_grid_e1",
                "varbit.lovaquest_power_grid_e2",
                "varbit.lovaquest_power_grid_e3",
                "varbit.lovaquest_power_grid_e4",
                "varbit.lovaquest_power_grid_e5",
                "varbit.lovaquest_power_grid_e6",
                "varbit.lovaquest_power_grid_f1",
                "varbit.lovaquest_power_grid_f2",
                "varbit.lovaquest_power_grid_f3",
                "varbit.lovaquest_power_grid_f4",
                "varbit.lovaquest_power_grid_f5",
                "varbit.lovaquest_power_grid_f6",
            )
    }
}
