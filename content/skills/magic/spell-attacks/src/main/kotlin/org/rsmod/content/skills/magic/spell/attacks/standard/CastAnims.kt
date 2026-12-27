package org.rsmod.content.skills.magic.spell.attacks.standard

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.game.type.getOrNull

internal fun CombatAttack.Spell.castAnim(staffAnim: String, unarmedAnim: String): String {
    val holdsStaff = getOrNull(weapon)?.isCategoryType("category.staff") == true
    return if (holdsStaff) staffAnim else unarmedAnim
}
