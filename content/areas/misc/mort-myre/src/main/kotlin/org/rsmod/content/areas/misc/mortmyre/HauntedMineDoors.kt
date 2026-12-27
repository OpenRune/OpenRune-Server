package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.generic.locs.doors.swingDoubleThrough
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The large doors of the Abandoned Mine, locked from both sides without the crystal-mine key. */
class HauntedMineDoors @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(LEFT) { passDoors(it.loc, left = leaf(it.loc), right = partner(it.loc, RIGHT)) }
        onOpLoc1(RIGHT) { passDoors(it.loc, left = partner(it.loc, LEFT), right = leaf(it.loc)) }
    }

    private suspend fun ProtectedAccess.passDoors(
        clicked: BoundLocInfo,
        left: LocInfo?,
        right: LocInfo?,
    ) {
        if ("obj.hauntedmine_reward_key" !in inv) {
            mes("This door appears to be locked.")
            soundSynth("synth.locked")
            return
        }
        swingDoubleThrough(
            locRepo,
            left = left,
            leftOpen = "loc.inaccastledoubledoorl",
            right = right,
            rightOpen = "loc.inaccastledoubledoorr",
            clicked = clicked,
            sound = "synth.nicedoor_open",
        )
    }

    private fun leaf(door: BoundLocInfo): LocInfo? = locRepo.findExact(door.coords, door.shape)

    private fun partner(door: BoundLocInfo, type: String): LocInfo? {
        val id = type.asRSCM(RSCMType.LOC)
        return NEIGHBOURS.firstNotNullOfOrNull { (dx, dz) ->
            locRepo.findExact(door.coords.translate(dx, dz), door.shape)?.takeIf { it.id == id }
        }
    }

    private companion object {
        const val LEFT = "loc.hauntedmine_rewarddoor_l"
        const val RIGHT = "loc.hauntedmine_rewarddoor_r"

        val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
