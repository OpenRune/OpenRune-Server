package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.strengthLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal data class ShantayGateCrossing(
    val dest: CoordGrid,
    val enteringDesert: Boolean,
)

internal fun shantayGateCrossing(
    player: CoordGrid,
    gate: CoordGrid,
    angle: LocAngle,
): ShantayGateCrossing {
    val (dx, dz) = desertDirection(angle)
    val side = (player.x - gate.x) * dx + (player.z - gate.z) * dz
    val enteringDesert = side <= 0
    val dest =
        if (enteringDesert) {
            gate.translate(dx, dz)
        } else {
            gate.translate(-dx, -dz)
        }
    return ShantayGateCrossing(dest, enteringDesert)
}

private fun desertDirection(angle: LocAngle): Pair<Int, Int> =
    when (angle) {
        LocAngle.West -> -1 to 0
        LocAngle.North -> 0 to 1
        LocAngle.East -> 1 to 0
        LocAngle.South -> 0 to -1
    }

class TemporossRuinsInteractions
@Inject
constructor(
    private val locRepo: LocRepository,
    private val objRepo: ObjRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(TemporossConstants.SHANTAY_GATE) { passGate(it.loc) }
        onOpLoc2(TemporossConstants.SHANTAY_GATE) { lookAtPass() }
        onOpLoc1(TemporossConstants.MINING_STONE_PICK) { takePickaxe(it.loc) }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        arriveDelay()
        val crossing = shantayGateCrossing(player.coords, gate.coords, gate.angle)
        if (crossing.enteringDesert) {
            if (player.inv.count(TemporossConstants.SHANTAY_PASS) < 1) {
                mes("You need a Shantay pass to go through the gate into the desert.")
                return
            }
            if (invDel(player.inv, TemporossConstants.SHANTAY_PASS, 1).failure) {
                mes("You need a Shantay pass to go through the gate into the desert.")
                return
            }
        }
        val route =
            if (player.coords == gate.coords) {
                listOf(crossing.dest)
            } else {
                listOf(gate.coords, crossing.dest)
            }
        forcedWalk(route, crossTiles = 2)
    }

    private fun ProtectedAccess.lookAtPass() {
        mes("You look at the huge stone gate.")
        mes("Near the gate is a large billboard poster, it reads:")
        mes(
            "The Desert is a VERY Dangerous place. Do not enter if you are afraid of dying. " +
                "Beware of high temperatures, sand storms, robbers, and slavers. No " +
                "responsibility is taken by Shantay if anything bad should happen to you in " +
                "any circumstances whatsoever.",
        )
        mes("Despite this warning lots of people seem to pass through the gate.")
    }

    private suspend fun ProtectedAccess.takePickaxe(rock: BoundLocInfo) {
        arriveDelay()
        if (player.strengthLvl < PICKAXE_STRENGTH) {
            mes("You need a Strength level of $PICKAXE_STRENGTH to pull the pick from the rock.")
            return
        }
        if (player.inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        locRepo.change(rock, TemporossConstants.MINING_STONE, PICKAXE_RESPAWN_TICKS)
        invAddOrDrop(objRepo, TemporossConstants.BRONZE_PICKAXE)
        soundSynth("synth.remove_axe")
        objbox(TemporossConstants.BRONZE_PICKAXE, 400, "You take a bronze pickaxe from the rock.")
    }

    private companion object {
        private const val PICKAXE_STRENGTH = 5
        private const val PICKAXE_RESPAWN_TICKS = 50
    }
}
