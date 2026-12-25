package org.rsmod.content.travel.eagles

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The vine up to the Feldip Hills eyrie. Staked once, it takes about 40 minutes of play to bear
 * the player's weight and then stays grown. Climbing down works at any stage.
 */
class EyrieVineScript : PluginScript() {
    private var Player.vine by intVarBit(VINE)

    override fun ScriptContext.startup() {
        onPlayerLogin {
            if (player.vine in STAKED until TALL) {
                player.softTimer(TIMER, STAGE_TICKS)
            }
        }
        onPlayerSoftTimer(TIMER) { player.growVine() }
        onOpLocU(PATCH) { stake(it.objType.gameval, it.invSlot) }
        onOpLoc1(PATCH) { climbUp() }
        onOpLoc1("loc.eaglepeak_cavein_jungle") { climbUp() }
        onOpLoc1("loc.eaglepeak_jungle_cave_entrance") { climb(VINE_FOOT) }
        onOpLoc1("loc.eaglepeak_jungle_cave_entrance_big") { climb(VINE_FOOT) }
    }

    private fun Player.growVine() {
        vine = (vine + 1).coerceAtMost(TALL)
        if (vine == TALL) {
            clearSoftTimer(TIMER)
            mes("Those vines should be worth checking on now.")
        }
    }

    private suspend fun ProtectedAccess.stake(obj: String, slot: Int) {
        if (obj !in STAKES) {
            mes("Nothing interesting happens.")
            return
        }
        if (vars[VINE] != 0) {
            mes("The vine already has something to grow up.")
            return
        }
        arriveDelay()
        if (vars[VINE] != 0 || invDel(inv, obj, count = 1, slot = slot).failure) {
            return
        }
        vars[VINE] = STAKED
        softTimer(TIMER, STAGE_TICKS)
        anim("seq.human_pickupfloor")
        mes("You push the stick into the ground for the vine to grow up.")
    }

    private suspend fun ProtectedAccess.climbUp() {
        if (vars[VINE] < TALL) {
            mes("The vine isn't strong enough to hold your weight yet.")
            return
        }
        climb(EYRIE)
    }

    private suspend fun ProtectedAccess.climb(dest: CoordGrid) {
        arriveDelay()
        anim("seq.human_climbing")
        delay(2)
        telejump(dest)
        resetAnim()
    }

    companion object {
        const val VINE = "varbit.eaglepeak_jungle_vine"
        const val PATCH = "loc.eaglepeak_vines_patch"
        const val STAKED = 1
        const val TALL = 3
        const val STAGE_TICKS = 2000
        private const val TIMER = "timer.eagle_vine_growth"
        private val EYRIE = CoordGrid(2526, 9324, 0)
        private val VINE_FOOT = CoordGrid(2514, 2927, 0)
        private val STAKES =
            setOf(
                "obj.fenk_cane",
                "obj.hunting_teasing_stick",
                "obj.thatching_spar_light",
                "obj.thatching_spar_med",
                "obj.thatching_spar_dense",
            )
    }
}
