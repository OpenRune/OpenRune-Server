package org.rsmod.api.combat.formulas

import dev.openrune.types.NpcServerType
import org.rsmod.api.config.refs.params

public object Demonbane {
    public const val STANDARD_VULNERABILITY: Int = 100
    public const val ARCLIGHT: Int = 700
    public const val BURNING_CLAWS: Int = 50
    public const val SILVERLIGHT: Int = 600
    public const val SCORCHING_BOW: Int = 300
    public const val SPELL: Int = 200
    public const val MARKED_SPELL: Int = 400
    public const val PERMILLE: Int = 1000

    public fun vulnerability(type: NpcServerType): Int {
        val custom = type.param(params.demonbane_vulnerability)
        return if (custom != 0) custom else STANDARD_VULNERABILITY
    }

    /** A weapon's bonus against a standard demon, [standardPermille], scaled by [vulnerability]. */
    public fun bonus(standardPermille: Int, vulnerability: Int): Int =
        standardPermille * vulnerability / STANDARD_VULNERABILITY

    internal fun apply(value: Int, standardPermille: Int, vulnerability: Int): Int =
        scale(value, PERMILLE + bonus(standardPermille, vulnerability), PERMILLE)
}
