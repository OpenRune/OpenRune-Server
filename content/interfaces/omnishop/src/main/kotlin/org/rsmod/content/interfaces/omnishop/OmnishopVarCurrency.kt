package org.rsmod.content.interfaces.omnishop

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.varp.bits
import org.rsmod.api.enums.OmnishopCurrencyEnums
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

internal object OmnishopVarCurrencies {
    fun of(currencyRow: Int): String? {
        OmnishopCurrencyEnums.omnishop_currency_varps[currencyRow]?.let {
            return RSCM.getReverseMapping(RSCMType.VARP, it)
        }
        return OmnishopCurrencyEnums.omnishop_currency_varbits[currencyRow]?.let {
            RSCM.getReverseMapping(RSCMType.VARBIT, it)
        }
    }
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
