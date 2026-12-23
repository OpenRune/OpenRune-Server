package org.rsmod.content.areas.wilderness.ferox

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.areas.wilderness.teleblock.isTeleBlocked
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The ways in and out of the Ferox Enclave, and the safe strip in front of each of them. */
class FeroxBarriers : PluginScript() {
    private var Player.nextToEnclave by boolVarBit("varbit.wildy_hub_buffer")
    private var Player.leavesWithoutWarning by boolVarBit("varbit.wildy_hub_warning")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.wildy_hub_entry_barrier") { passThrough(it.loc) }
        onOpLoc1("loc.wildy_hub_entry_barrier_m") { passThrough(it.loc) }
        onArea("area.ferox_enclave_outskirts") { player.nextToEnclave = true }
        onAreaExit("area.ferox_enclave_outskirts") { player.nextToEnclave = false }
    }

    /** A barrier stands on the outer edge of its tile. */
    private suspend fun ProtectedAccess.passThrough(barrier: BoundLocInfo) {
        arriveDelay()
        val (outX, outZ) = outwards(barrier.angle)
        val fromBarrier = (coords.x - barrier.coords.x) * outX + (coords.z - barrier.coords.z) * outZ
        val leaving = fromBarrier <= 0
        if (leaving && !confirmLeaving()) {
            return
        }
        if (!leaving && player.isTeleBlocked) {
            mes(
                "<col=ef1020>You are currently teleblocked, it would be too dangerous to allow you " +
                    "into the Enclave.</col>"
            )
            return
        }
        anim("seq.sos_security_door_drag")
        soundSynth("synth.sote_portal_whoosh_1", loops = 2, delay = 30)
        delay(1)
        resetAnim()
        val step = if (leaving) 1 else -1
        telejump(coords.translate(outX * step, outZ * step))
    }

    private suspend fun ProtectedAccess.confirmLeaving(): Boolean {
        if (player.leavesWithoutWarning) {
            return true
        }
        mesbox(
            "When returning to the Enclave, if you are teleblocked, you will not<br>be allowed to " +
                "enter the Enclave until the teleblock has worn off.<br><col=ef1020>You will also be " +
                "attackable in the safe zone outside the Enclave if<br><col=ef1020>you are " +
                "teleblocked.</col>"
        )
        val answer =
            choice3(
                "Yes.",
                LEAVE,
                "Yes, and don't ask again.",
                LEAVE_AND_DONT_ASK,
                "No.",
                STAY,
                title = "Continue through the Barrier?",
            )
        ifClose()
        if (answer == LEAVE_AND_DONT_ASK) {
            player.leavesWithoutWarning = true
        }
        return answer != STAY
    }

    private fun outwards(angle: LocAngle): Pair<Int, Int> =
        when (angle) {
            LocAngle.West -> -1 to 0
            LocAngle.North -> 0 to 1
            LocAngle.East -> 1 to 0
            LocAngle.South -> 0 to -1
        }

    private companion object {
        const val STAY = 0
        const val LEAVE = 1
        const val LEAVE_AND_DONT_ASK = 2
    }
}
