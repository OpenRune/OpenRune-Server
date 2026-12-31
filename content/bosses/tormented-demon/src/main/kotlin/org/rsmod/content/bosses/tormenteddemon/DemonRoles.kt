package org.rsmod.content.bosses.tormenteddemon

import org.rsmod.api.random.GameRandom

internal enum class DemonStyle(val phase: String) {
    Melee("style_melee"),
    Ranged("style_ranged"),
    Magic("style_magic"),
    Bombs("style_bombs");

    val isDistance: Boolean
        get() = this == Ranged || this == Magic

    companion object {
        fun ofPhase(phase: String): DemonStyle? = entries.firstOrNull { it.phase == phase }
    }
}

/**
 * Demons on the same player share out the work: one fights in melee, one at a distance, and any
 * more throw single fire bombs. After every shared bomb each of them moves on to the next role.
 */
internal object DemonRoles {
    fun join(others: List<DemonStyle>, random: GameRandom): DemonStyle =
        when {
            others.isEmpty() -> if (random.of(2) == 0) DemonStyle.Melee else distance(random)
            DemonStyle.Melee !in others -> DemonStyle.Melee
            others.none(DemonStyle::isDistance) -> distance(random)
            else -> DemonStyle.Bombs
        }

    fun next(previous: DemonStyle, demons: Int, random: GameRandom): DemonStyle =
        when {
            demons == 1 -> alone(previous, random)
            previous == DemonStyle.Melee -> distance(random)
            previous.isDistance && demons > 2 -> DemonStyle.Bombs
            else -> DemonStyle.Melee
        }

    fun distance(random: GameRandom): DemonStyle =
        if (random.of(2) == 0) DemonStyle.Ranged else DemonStyle.Magic

    private fun alone(previous: DemonStyle, random: GameRandom): DemonStyle {
        val styles = listOf(DemonStyle.Melee, DemonStyle.Ranged, DemonStyle.Magic) - previous
        return styles[random.of(styles.size)]
    }
}
