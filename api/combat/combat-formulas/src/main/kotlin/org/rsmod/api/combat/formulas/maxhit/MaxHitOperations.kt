package org.rsmod.api.combat.formulas.maxhit

import java.util.EnumSet
import kotlin.math.max
import org.rsmod.api.combat.formulas.attributes.DamageReductionAttributes
import org.rsmod.api.combat.formulas.scale

internal object MaxHitOperations {
    fun applyDamageReductions(
        startDamage: Int,
        activeDefenceBonus: Int?,
        reductionAttributes: EnumSet<DamageReductionAttributes>,
    ): Int {
        var modified = startDamage

        val elysianProc = DamageReductionAttributes.ElysianProc in reductionAttributes
        if (elysianProc) {
            modified = scale(modified, multiplier = 3, divisor = 4)
        }

        if (DamageReductionAttributes.DinhsBlock in reductionAttributes) {
            modified = scale(modified, multiplier = 4, divisor = 5)
        }

        if (DamageReductionAttributes.Justiciar in reductionAttributes) {
            val factor = checkNotNull(activeDefenceBonus) / 3000.0
            val damageBase = if (elysianProc) startDamage else modified
            val reduction = max(1, (damageBase * factor).toInt())
            modified = max(0, modified - reduction)
        }

        if (DamageReductionAttributes.WardOfArceuus in reductionAttributes) {
            modified -= modified / 10
        }

        return modified
    }
}
