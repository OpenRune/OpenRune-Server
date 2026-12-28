package org.rsmod.content.slayer.items

import dev.openrune.util.Wearpos
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.content.slayer.expeditiousBraceletCharges
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

object ExpeditiousBracelet {

    const val ITEM = "obj.expeditious_bracelet"
    const val MAX_CHARGES = 30
    private const val PROC_ROLL_EXCLUSIVE = 4

    private const val ELITE_COMBAT_ACHIEVEMENTS_COMPLETE = false
    private const val COMBAT_ACHIEVEMENT_RECHARGE_ROLL = 10

    fun isWearing(player: Player): Boolean = player.worn[Wearpos.Hands.slot]?.isType(ITEM) == true

    fun rollExtraKill(player: Player, random: GameRandom): Int {
        if (!isWearing(player)) {
            return 0
        }
        if (!random.randomBoolean(PROC_ROLL_EXCLUSIVE)) {
            return 0
        }

        val remaining = charges(player) - 1

        val suffix =
            when {
                remaining > 0 -> " It has $remaining charges left."
                ELITE_COMBAT_ACHIEVEMENTS_COMPLETE &&
                    random.randomBoolean(COMBAT_ACHIEVEMENT_RECHARGE_ROLL) -> {
                    " It then regenerates itself to full charge!"
                }
                else -> {
                    if (player.invDel(player.worn, ITEM, slot = Wearpos.Hands.slot).failure) {
                        return 0
                    }
                    // UNVERIFIED: Appearance packet on the last proc (wiki description).
                    player.rebuildAppearance()
                    " It then crumbles to dust."
                }
            }
        player.expeditiousBraceletCharges = if (remaining == 0) MAX_CHARGES else remaining
        player.mes("Your expeditious bracelet helps you progress your slayer task faster.$suffix")
        return 1
    }

    fun checkCharges(player: Player) {
        player.mes("Your expeditious bracelet has ${charges(player)} charges left.")
    }

    fun prepareBreak(player: Player) {
        player.expeditiousBraceletCharges = MAX_CHARGES
    }

    private fun charges(player: Player): Int =
        player.expeditiousBraceletCharges.takeUnless { it == 0 } ?: MAX_CHARGES
}
