package org.rsmod.content.bosses.moons.neypotzli

import jakarta.inject.Inject
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.herblore.HerbloreCrushingRow
import org.rsmod.api.table.herblore.HerbloreFinishedRow
import org.rsmod.content.skills.herblore.BrewBonus
import org.rsmod.content.skills.herblore.CrushBonus
import org.rsmod.content.skills.herblore.HerbloreHook
import org.rsmod.game.entity.Player

// TODO: port to SkillingProductPrepareEvent and delete HerbloreHook.
class MoonsHerbloreHook @Inject constructor(private val random: GameRandom) : HerbloreHook {

    override fun crushBonus(player: Player, recipe: HerbloreCrushingRow): CrushBonus? {
        if (recipe.input.internalName != GRUB) return null
        if (player.inv.count(GRUB) < 2) return null
        if (!roll(player)) return null
        return CrushBonus(1, "Your herblore knowledge allows you to crush an extra grub.")
    }

    override fun brewBonus(player: Player, potion: HerbloreFinishedRow): BrewBonus? {
        if (potion.output.internalName != POTION_2) return null
        if (!roll(player)) return null
        if (!roll(player)) {
            return BrewBonus(
                POTION_3,
                "Your potion making knowledge allows you to squeeze out an extra dose!",
            )
        }
        return BrewBonus(
            POTION_4,
            "Your potion making knowledge allows you to squeeze out two extra doses!",
        )
    }

    private fun roll(player: Player): Boolean = player.rollsExtra(random, "stat.herblore")

    private companion object {
        private const val GRUB = "obj.moonlight_grub"
        private const val POTION_2 = "obj.2dosemoonlightpotion"
        private const val POTION_3 = "obj.3dosemoonlightpotion"
        private const val POTION_4 = "obj.4dosemoonlightpotion"
    }
}
