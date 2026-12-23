package org.rsmod.content.skills.runecrafting.items

import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.AbyssalLanternRow
import org.rsmod.game.entity.Player

/** A lit lantern works from the inventory as well as from the shield slot. */
public object AbyssalLantern {
    private const val PERCENT = 100

    internal val lanterns: List<AbyssalLanternRow> by lazy { AbyssalLanternRow.all() }

    public fun carried(player: Player): AbyssalLanternRow? =
        lanterns.firstOrNull { it.lanternGameval in player.worn || it.lanternGameval in player.inv }

    public fun keepsPouches(player: Player): Boolean = carried(player)?.keepsPouches == true

    /** Whether a lit lantern that helps in [percent] of all cases does so this time. */
    public fun succeeds(percent: Int, random: GameRandom): Boolean =
        percent > 0 && random.of(PERCENT) < percent

    /**
     * UNVERIFIED: how the part below one rune is settled; the Raiments of the Eye leave it to chance.
     */
    internal fun extraRunes(
        player: Player,
        rune: String,
        baseRunes: Int,
        random: GameRandom,
    ): Int {
        val hundredths = baseRunes * runePercent(player, rune)
        if (hundredths == 0) return 0
        return hundredths / PERCENT + if (succeeds(hundredths % PERCENT, random)) 1 else 0
    }

    /**
     * Combination and aether runes are the only ones a rune lantern flashes for, and not every time.
     *
     * UNVERIFIED: that each of them gets its own chance.
     */
    internal fun extraCombinedRunes(
        player: Player,
        rune: String,
        baseRunes: Int,
        random: GameRandom,
    ): Int {
        val percent = runePercent(player, rune)
        return if (percent == 0) 0 else (1..baseRunes).count { succeeds(percent, random) }
    }

    private fun runePercent(player: Player, rune: String): Int {
        val lantern = carried(player) ?: return 0
        return lantern.runes + if (rune == BloodEssence.BLOOD_RUNE) lantern.bloodRunes else 0
    }

    public fun flash(player: Player) {
        carried(player)?.let { player.spotanim(it.flashGameval) }
    }
}
