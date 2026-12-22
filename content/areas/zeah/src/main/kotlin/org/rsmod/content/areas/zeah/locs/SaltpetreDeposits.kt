package org.rsmod.content.areas.zeah.locs

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.miningLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * One of five spots in Hosidius holds saltpetre at a time. How long a deposit lasts is not
 * recorded anywhere, so [MOVE_CHANCE] is a guess.
 */
class SaltpetreDeposits @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    private var active: LocInfo? = null

    override fun ScriptContext.startup() {
        onOpLoc1(DEPOSIT) { dig(it.loc) }
        moveDeposit(SPOTS.first())
    }

    private fun ProtectedAccess.dig(deposit: BoundLocInfo) {
        if ("obj.spade" !in inv) {
            mes("You need a spade to dig here.")
            return
        }
        if (active?.coords != deposit.coords) {
            return resetAnim()
        }
        if (inv.isFull()) {
            mes("Your inventory is too full to hold any more saltpetre.")
            return resetAnim()
        }
        if (actionDelay != mapClock) {
            if (actionDelay < mapClock) {
                startDig()
            }
            return opLoc1(deposit)
        }
        val count = if (random.of(1, 100) <= player.miningLvl) 2 else 1
        if (invAdd(inv, SALTPETRE, count).failure && invAdd(inv, SALTPETRE).failure) {
            return resetAnim()
        }
        if (random.of(1, MOVE_CHANCE) == 1) {
            val next = SPOTS.filter { it != deposit.coords }
            moveDeposit(next[random.of(0, next.lastIndex)])
            return resetAnim()
        }
        startDig()
        opLoc1(deposit)
    }

    private fun ProtectedAccess.startDig() {
        actionDelay = mapClock + DIG_TICKS
        anim("seq.human_dig")
    }

    private fun moveDeposit(spot: CoordGrid) {
        active?.let { locRepo.del(it, Int.MAX_VALUE) }
        active =
            locRepo.add(
                spot,
                DEPOSIT,
                Int.MAX_VALUE,
                LocAngle.West,
                LocShape.CentrepieceStraight,
            )
    }

    private companion object {
        const val DEPOSIT = "loc.hosidius_saltpetre_1"
        const val SALTPETRE = "obj.hosidius_saltpetre"
        const val DIG_TICKS = 4
        const val MOVE_CHANCE = 40
        val SPOTS =
            listOf(
                CoordGrid(1708, 3545),
                CoordGrid(1716, 3518),
                CoordGrid(1687, 3512),
                CoordGrid(1686, 3529),
                CoordGrid(1702, 3508),
            )
    }
}
