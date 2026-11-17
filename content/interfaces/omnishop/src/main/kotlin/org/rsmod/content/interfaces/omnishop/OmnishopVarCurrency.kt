package org.rsmod.content.interfaces.omnishop

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.varp.bits
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

internal object OmnishopVarCurrencies {
    private val VARS =
        mapOf(
            "dbrow.omnishop_currency_omni_points" to "varp.giants_foundry_reward_shop_points",
            "dbrow.omnishop_currency_bh_points" to "varp.bh_2023_points",
            "dbrow.omnishop_currency_brew_pieces" to "varp.brew_pieces",
            "dbrow.omnishop_currency_deadman_points" to "varp.deadman_points_currency",
            "dbrow.omnishop_currency_mixology_aga" to "varp.mixology_aga_points",
            "dbrow.omnishop_currency_mixology_mox" to "varp.mixology_mox_points",
            "dbrow.omnishop_currency_mixology_lye" to "varp.mixology_lye_points",
            "dbrow.omnishop_currency_tithe_points" to "varbit.hosidius_tithe_rewardpoints",
            "dbrow.omnishop_currency_cw_plaudits" to "varp.castlewars_plaudits",
            "dbrow.omnishop_currency_ent_totems_research_points" to
                "varp.ent_totems_research_points",
            "dbrow.omnishop_currency_deadman_skull_points" to "varp.deadman_skull_points",
            "dbrow.omnishop_currency_tfa_supply_points" to "varbit.tfa_supply_points",
        )

    private val BY_ROW: Map<Int, String> = VARS.mapKeys { it.key.asRSCM(RSCMType.DBROW) }

    fun of(currencyRow: Int): String? = BY_ROW[currencyRow]
}

internal class OmnishopVarPayment(val variable: String, val price: Long) {
    fun balance(player: Player): Long = player.vars[variable].toLong().coerceAtLeast(0)

    fun spend(player: Player, quantity: Int) {
        val remaining = balance(player) - price * quantity
        require(remaining >= 0) { "Omnishop payment exceeds the $variable balance" }
        VarPlayerIntMapSetter.set(player, variable, remaining.toInt())
    }

    fun credit(player: Player, quantity: Int): Boolean {
        val total = balance(player) + price * quantity
        if (total > capacity()) return false
        VarPlayerIntMapSetter.set(player, variable, total.toInt())
        return true
    }

    fun canCredit(player: Player, quantity: Int): Boolean =
        balance(player) + price * quantity <= capacity()

    private fun capacity(): Long {
        if (!variable.startsWith("varbit.")) return Int.MAX_VALUE.toLong()
        val bits = ServerCacheManager.getVarbit(variable.asRSCM(RSCMType.VARBIT))!!.bits
        val width = bits.last - bits.first + 1
        return minOf((1L shl width) - 1, Int.MAX_VALUE.toLong())
    }
}
