package org.rsmod.content.areas.city.desert.shantay

import kotlin.math.abs
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.warningCount by intVarBit("varbit.cws_warning_10")
private val Player.passesFree by boolVarBit("varbit.desert_diary_elite_complete")

/** The guarded gates into the desert, at the Shantay Pass and on both sides of Unkah. */
class ShantayGate : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(HENGE_GATE) { goThrough() }
        onOpLoc2(HENGE_GATE) { readPoster("You look at the huge stone gate.") }
        onOpLoc1(UNKAH_GATE) { goThrough() }
        onOpLoc2(UNKAH_GATE) { readPoster("You look at the huge dilapidated gate.") }
        onOpNpc3(GATE_GUARD) {
            playerWalkWithMinDelay(BESIDE_GUARD)
            goThrough()
        }

        onIfModalButton("component.cws_warning_10:warn1") {
            ifClose()
            showPass()
        }
        onIfModalButton("component.cws_warning_10:warn2") {
            ifClose()
            mesbox(
                "You decide that your visit to the desert can be postponed.<br>Perhaps indefinitely!"
            )
        }
        onIfModalButton("component.cws_warning_10:cws_toggle_button") { toggleWarning() }
    }

    private suspend fun ProtectedAccess.goThrough() {
        arriveDelay()
        val lane = nearestLane()
        if (!lane.entering(coords)) {
            cross(lane.route.reversed())
            return
        }
        if (coords != lane.route.first()) {
            playerWalk(lane.route.first())
        }
        if (player.warningCount == WARNING_OFF) {
            showPass()
            return
        }
        val canToggle = player.warningCount == WARNING_TOGGLEABLE
        if (!canToggle) player.warningCount++
        ifOpenMainModal(WARNING)
        if (canToggle) ifSetHide("component.cws_warning_10:cws_warning_layer", hide = false)
    }

    private fun ProtectedAccess.toggleWarning() {
        if (player.warningCount == WARNING_OFF) {
            player.warningCount = WARNING_TOGGLEABLE
            mes("You have toggled this warning screen on. You will see this interface again.")
        } else if (player.warningCount == WARNING_TOGGLEABLE) {
            player.warningCount = WARNING_OFF
            mes(
                "You have toggled this warning screen off. You will not see this warning screen " +
                    "unless you speak to the Doomsayer in Lumbridge to turn it on again."
            )
        }
    }

    private suspend fun ProtectedAccess.showPass() {
        val lane = nearestLane()
        if (coords != lane.route.first()) return
        if (!player.passesFree) {
            if (!invDel(inv, SHANTAY_PASS).success) {
                startDialogue {
                    chatNpcSpecific(
                        "Shantay Guard",
                        GATE_GUARD,
                        neutral,
                        "You need a Shantay pass to get through this gate. See Shantay, he will " +
                            "sell you one for a very reasonable price.",
                    )
                }
                return
            }
            mes("The guard takes your Shantay Pass as you go through the gate.")
        }
        cross(lane.route)
    }

    private suspend fun ProtectedAccess.cross(route: List<CoordGrid>) {
        if (coords != route.first()) {
            playerWalk(route.first())
        }
        val steps = route.drop(1)
        forcedWalk(steps, steps.size)
    }

    private suspend fun ProtectedAccess.readPoster(gate: String) {
        mesbox("$gate<br>Near the gate is a large billboard poster, it reads:")
        mesbox(
            "<col=800000>The Desert is a VERY Dangerous place. Do not enter if you are<br>" +
                "<col=800000>afraid of dying. Beware of high temperatures, sand storms, robbers,<br>" +
                "<col=800000>and slavers. No responsibility is taken by Shantay if anything bad<br>" +
                "<col=800000>should happen to you in any circumstances whatsoever."
        )
        mesbox("Despite this warning lots of people seem to pass through the gate.")
    }

    private fun ProtectedAccess.nearestLane(): Lane = LANES.minBy { it.distance(coords) }

    /** The tiles walked through a gate, from its sheltered side out into the desert. */
    private class Lane(val route: List<CoordGrid>) {
        fun entering(from: CoordGrid): Boolean =
            from.steps(route.first()) <= from.steps(route.last())

        fun distance(from: CoordGrid): Int = minOf(from.steps(route.first()), from.steps(route.last()))

        private fun CoordGrid.steps(to: CoordGrid): Int = abs(x - to.x) + abs(z - to.z)
    }

    private companion object {
        const val HENGE_GATE = "loc.shantay_pass_henge_doorway"
        const val UNKAH_GATE = "loc.tempoross_lobby_pass"
        const val GATE_GUARD = "npc.shantay_guard_still"
        const val SHANTAY_PASS = "obj.shantay_pass"

        const val WARNING = "interface.cws_warning_10"
        const val WARNING_TOGGLEABLE = 6
        const val WARNING_OFF = 7

        val BESIDE_GUARD = CoordGrid(3304, 3117)

        val LANES =
            listOf(3303, 3304).map { x -> Lane((3117 downTo 3115).map { CoordGrid(x, it) }) } +
                listOf(2842, 2843).map { z -> Lane((3193..3196).map { CoordGrid(it, z) }) } +
                listOf(3167, 3168).map { x -> Lane((2819 downTo 2816).map { CoordGrid(x, it) }) }
    }
}
