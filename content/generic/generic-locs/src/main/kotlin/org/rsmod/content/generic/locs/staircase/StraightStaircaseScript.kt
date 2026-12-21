package org.rsmod.content.generic.locs.staircase

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.rotatePoint
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Landing offsets for straight house staircases, measured on an unrotated instance of each model and
 * rotated with the loc. The narrow wooden flight is modelled facing the opposite way.
 */
private enum class StraightStairs(val loc: String, val dx: Int, val dz: Int, val dLevel: Int) {
    PoorUp("loc.poor_stairs", 1, 3, 1),
    PoorDown("loc.poor_stairstop", 1, -2, -1),
    Up("loc.stairs", 1, 3, 1),
    Down("loc.stairstop", 1, -2, -1),
    NarrowWoodenUp("loc.narrowstairs_wooden_bottom", 0, -1, 1),
    NarrowWoodenDown("loc.narrowstairs_wooden_top", 0, 3, -1),
    VarrockTallerUp("loc.fai_varrock_stairs_taller", 1, 3, 1),
    VarrockTallerFixedUp("loc.fai_varrock_stairs_taller_new_fix", 1, 3, 1),
    VarrockCastleUp("loc.fai_varrock_woodenstairs_castle", 1, 3, 1),
}

class StraightStaircaseScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (stairs in StraightStairs.entries) {
            onOpLoc1(stairs.loc) {
                climbStraightStairs(it.loc, stairs.dx, stairs.dz, stairs.dLevel)
            }
        }
    }
}

suspend fun ProtectedAccess.climbStraightStairs(loc: BoundLocInfo, dx: Int, dz: Int, dLevel: Int) {
    arriveDelay()
    telejump(loc.rotatePoint(dx, dz).translateLevel(dLevel))
}
