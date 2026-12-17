package org.rsmod.content.skills.magic.spell.attacks.standard

import dev.openrune.types.ItemServerType
import org.rsmod.api.combat.commons.magic.ElementalSpellTier
import org.rsmod.api.combat.commons.magic.MagicSpellChecks

internal object TwinflameStaffMechanics {
    const val SMART_CAST_FAILURE_MESSAGE =
        "You lack the requirements to automate the superior elemental spell against your foe."
    const val ECHO_CLIENT_DELAY = 30
    const val ECHO_HIT_DELAY_OFFSET = 1

    fun echoDamage(firstHitDamage: Int): Int = firstHitDamage * 2 / 5

    fun smartCastSpellName(
        selected: ItemServerType,
        weaknessPercent: Int,
        weaknessType: Int,
    ): String? {
        if (weaknessPercent <= 0) return null
        if (weaknessType !in MIN_ELEMENT..MAX_ELEMENT) return null
        val tier = MagicSpellChecks.elementalTier(selected) ?: return null
        if (tier == ElementalSpellTier.Surge) return null
        val selectedElement = MagicSpellChecks.elementalElement(selected) ?: return null
        if (selectedElement == weaknessType) return null
        return MagicSpellChecks.elementalSpellFor(weaknessType, tier)
    }

    private const val MIN_ELEMENT = 0
    private const val MAX_ELEMENT = 3
}
