package org.rsmod.api.combat.weapon

import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.combat.commons.styles.AttackStyle
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.worn.EquipmentChecks
import org.rsmod.api.player.worn.MoonSet
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.getOrNull

public class WeaponSpeeds @Inject constructor(private val styles: AttackStyles) {
    public fun base(player: Player): Int {
        val weapon = player.righthand ?: return constants.combat_default_attackrate
        return getInvObj(weapon).param(params.attackrate)
    }

    public fun actual(player: Player, style: AttackStyle?): Int {
        val baseSpeed = base(player)
        return if (style == AttackStyle.RapidRanged) {
            max(1, baseSpeed - 1)
        } else {
            baseSpeed
        }
    }

    /**
     * The Eclipse atlatl is a tick slower against players unless the full Eclipse set is worn.
     */
    public fun actualVsPlayer(player: Player): Int {
        val speed = actual(player)
        val slowed =
            EquipmentChecks.isEclipseAtlatl(player.righthand) &&
                !MoonSet.Eclipse.wearsSetEffect(player)
        return if (slowed) speed + 1 else speed
    }

    // Avoids needing the [AttackStyle] dependency when calling `actual` unless explicitly required.
    public fun actual(player: Player): Int = actual(player, player.currentAttackStyle())

    public fun spellCast(player: Player): Int {
        val weapon = player.righthand
        if (!EquipmentChecks.isTwinflameStaff(weapon)) {
            return constants.combat_spell_attackrate
        }
        val type = getOrNull(weapon) ?: return constants.combat_spell_attackrate
        if (!type.isCategoryType("category.staff")) {
            return constants.combat_spell_attackrate
        }
        return type.paramOrNull(params.attackrate) ?: constants.combat_spell_attackrate
    }

    private fun Player.currentAttackStyle(): AttackStyle? = styles.get(this)
}
