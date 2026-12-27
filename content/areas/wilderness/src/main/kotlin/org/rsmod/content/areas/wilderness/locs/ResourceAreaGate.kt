package org.rsmod.content.areas.wilderness.locs

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.generic.locs.doors.doorCrossing
import org.rsmod.content.generic.locs.doors.swingThrough
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The gate of the Wilderness Resource Area. Entering costs coins, less with each diary tier. */
class ResourceAreaGate
@Inject
constructor(private val locRepo: LocRepository, private val playerList: PlayerList) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(GATE) { passGate(it.loc) }
        onOpLoc2(GATE) { peek(it.loc) }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        if (isOutside(gate) && !payFee()) {
            return
        }
        swingThrough(locRepo, gate, "loc.inactiveprisondoor", "synth.iron_door_open")
    }

    private suspend fun ProtectedAccess.payFee(): Boolean {
        val fee = player.entranceFee
        if (fee == 0) {
            return true
        }
        val pays = choice2("Yes", true, "No", false, title = "Pay $fee coins to enter?")
        ifClose()
        if (!pays) {
            return false
        }
        if (!invTakeFee(fee)) {
            // UNVERIFIED: nobody was recorded without the coins.
            mes("You need $fee coins to enter the resource arena.")
            return false
        }
        spam("You pay $fee coins and enter the resource arena.")
        soundSynth("synth.lever")
        return true
    }

    /** UNVERIFIED: the wiki only has the texts for an empty arena and for looking out of it. */
    private suspend fun ProtectedAccess.peek(gate: BoundLocInfo) {
        if (!isOutside(gate)) {
            mes("All you see is the barren wasteland of the Wilderness.")
            return
        }
        val seen =
            when (val inside = playerList.count { it.isInArena() }) {
                0 -> "no adventurers"
                1 -> "1 adventurer"
                else -> "$inside adventurers"
            }
        mesbox("You peek inside the gate and see $seen inside the arena.")
    }

    private fun ProtectedAccess.isOutside(gate: BoundLocInfo): Boolean {
        val (near, _) = doorCrossing(coords, gate.coords, gate.shape, gate.angle)
        return near != gate.coords
    }

    private fun Player.isInArena(): Boolean =
        coords.level == ARENA_SOUTH_WEST.level &&
            coords.x in ARENA_SOUTH_WEST.x..ARENA_NORTH_EAST.x &&
            coords.z in ARENA_SOUTH_WEST.z..ARENA_NORTH_EAST.z

    private companion object {
        const val GATE = "loc.wilderness_resource_gate"

        const val FULL_FEE = 7500
        const val MEDIUM_DIARY_FEE = 6000
        const val HARD_DIARY_FEE = 3750

        val ARENA_SOUTH_WEST = CoordGrid(3174, 3924, 0)
        val ARENA_NORTH_EAST = CoordGrid(3196, 3944, 0)

        val Player.mediumDiary by boolVarBit("varbit.wilderness_diary_medium_complete")
        val Player.hardDiary by boolVarBit("varbit.wilderness_diary_hard_complete")
        val Player.eliteDiary by boolVarBit("varbit.wilderness_diary_elite_complete")

        val Player.entranceFee: Int
            get() =
                when {
                    eliteDiary -> 0
                    hardDiary -> HARD_DIARY_FEE
                    mediumDiary -> MEDIUM_DIARY_FEE
                    else -> FULL_FEE
                }
    }
}
