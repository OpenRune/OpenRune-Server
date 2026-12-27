package org.rsmod.content.other.consumables.food

import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.other.consumables.restoreRunEnergy

@Singleton
class FoodEffectService {
    fun apply(
        access: ProtectedAccess,
        effect: String,
    ) {
        with(access) {
            when (effect) {
                "jug_of_wine" -> {
                    drainFlat(
                        stat = "stat.attack",
                        amount = 2,
                    )
                }

                "ixcoztic_white" -> {
                    boostFlat("stat.farming", 1)
                    drainFlat("stat.attack", 5)
                    drainFlat("stat.herblore", 1)
                }

                "eclipse_red" -> wine(boost = "stat.woodcutting", drain = "stat.fletching")
                "blackbird_red" -> wine(boost = "stat.hunter", drain = "stat.slayer")
                "chilhuac_red" -> wine(boost = "stat.firemaking", drain = "stat.cooking")
                "metztonalli_white" -> wine(boost = "stat.runecrafting", drain = "stat.firemaking")
                "chichilihui_rose" -> wine(boost = "stat.herblore", drain = "stat.farming")
                "imperial_rose" -> wine(boost = "stat.slayer", drain = "stat.agility")

                "tonameyo_white" -> {
                    restoreStat("stat.prayer", 1)
                    drainFlat("stat.attack", 5)
                    drainFlat("stat.thieving", 1)
                }

                "barnacle_blaster" -> tikiCocktail(boost = "stat.fishing")
                "kraken_colada" -> tikiCocktail(boost = "stat.slayer")
                "sailors_mirage" -> tikiCocktail(boost = "stat.hunter")

                "whirlpool_surprise" -> {
                    boostFlat("stat.cooking", 2)
                    boostFlat("stat.sailing", 3)
                    drainFlat("stat.agility", 2)
                }

                "kraken_ink_stout" -> {
                    boostFlat("stat.magic", 2)
                    boostFlat("stat.sailing", 1)
                    drainFlat("stat.attack", 2)
                }

                "perildance_bitter" -> {
                    boostFlat("stat.sailing", 1)
                    boostFlat("stat.strength", 2)
                    boostFlat("stat.ranged", 2)
                    drainFlat("stat.magic", 2)
                }

                "trawlers_trust" -> {
                    boostFlat("stat.sailing", 2)
                    boostFlat("stat.fishing", 2)
                    drainFlat("stat.attack", 2)
                }

                "horizons_lure" -> {
                    boostFlat("stat.sailing", 4)
                    drainFlat("stat.thieving", 2)
                }

                "mature_asgarnian_ale",
                "mature_dragon_bitter",
                    -> {
                    boostFlat("stat.strength", 3)
                    drainFlat("stat.attack", 6)
                }

                "mature_wizards_mind_bomb" -> {
                    boostFormula("stat.magic", 2, 3)
                    drainFormula("stat.attack", 5, 2)
                    drainFormula("stat.defence", 5, 2)
                    drainFormula("stat.strength", 5, 2)
                }

                "mature_greenmans_ale" -> {
                    boostFlat("stat.herblore", 2)
                    drainFlat("stat.attack", 2)
                    drainFlat("stat.strength", 2)
                }

                "mature_dwarven_stout" -> {
                    boostFlat("stat.mining", 2)
                    boostFlat("stat.smithing", 2)
                    drainFormula("stat.attack", 4, 3)
                    drainFormula("stat.defence", 4, 3)
                    drainFormula("stat.strength", 4, 3)
                }

                "mature_axemans_folly" -> {
                    boostFlat("stat.woodcutting", 2)
                    drainFlat("stat.attack", 4)
                    drainFlat("stat.strength", 4)
                }

                "mature_chefs_delight" -> {
                    boostFormula("stat.cooking", 5, 2)
                    drainFormula("stat.attack", 5, 3)
                    drainFormula("stat.strength", 5, 3)
                }

                "mature_slayers_respite" -> {
                    boostFlat("stat.slayer", 4)
                    drainFlat("stat.attack", 2)
                    drainFlat("stat.strength", 2)
                }

                "mature_cider" -> {
                    boostFlat("stat.farming", 2)
                    drainFlat("stat.attack", 5)
                    drainFlat("stat.strength", 5)
                }

                "sunbeam_ale" -> {
                    boostFlat("stat.agility", 1)
                    boostFlat("stat.strength", 1)
                    drainFormula("stat.attack", 5, 1)
                }

                "steamforge_brew" -> {
                    boostFlat("stat.mining", 1)
                    boostFlat("stat.magic", 1)
                    drainFormula("stat.attack", 5, 2)
                    drainFormula("stat.defence", 5, 2)
                }

                "trappers_tipple" -> {
                    boostFlat("stat.hunter", 2)
                    drainFlat("stat.strength", 1)
                    drainFlat("stat.attack", 2)
                }

                "lizardkicker" -> {
                    boostFlat("stat.ranged", 4)
                    drainFormula("stat.strength", 4, 2)
                    drainFormula("stat.magic", 4, 2)
                }

                "elven_dawn" -> {
                    boostFlat("stat.agility", 1)
                    drainFlat("stat.strength", 1)
                }

                "bandits_brew" -> {
                    boostFlat("stat.thieving", 1)
                    boostFlat("stat.attack", 1)
                    drainFormula("stat.strength", 6, 3)
                    drainFormula("stat.defence", 6, 3)
                }

                "blood_pint" -> {
                    boostFormula("stat.attack", 4, 2)
                    boostFormula("stat.strength", 4, 2)
                    drainFormula("stat.magic", 4, 2)
                    drainFormula("stat.prayer", 4, 2)
                }

                "moonlite" -> {
                    boostFormula("stat.strength", 5, 1)
                    drainFormula("stat.attack", 5, 1)
                }

                "sunshine" -> {
                    boostFormula("stat.strength", 5, 1)
                    drainFlat("stat.attack", 4)
                }

                "gourmet_dorgesh" -> boostFlat("stat.cooking", 1)

                "damiana_tea" -> restoreRunEnergy(6)

                "beer" -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 2,
                        constant = 1,
                    )
                    drainFormula(
                        stat = "stat.attack",
                        percent = 6,
                        constant = 1,
                    )
                }

                "asgarnian_ale" -> {
                    boostFlat("stat.strength", 2)
                    drainFormula(
                        stat = "stat.attack",
                        percent = 5,
                        constant = 2,
                    )
                }

                "wizards_mind_bomb" -> {
                    boostFormula(
                        stat = "stat.magic",
                        percent = 2,
                        constant = 2,
                    )
                    drainFormula("stat.attack", 5, 1)
                    drainFormula("stat.defence", 5, 1)
                    drainFormula("stat.strength", 5, 1)
                }

                "greenmans_ale" -> {
                    boostFlat("stat.herblore", 1)
                    drainFormula("stat.attack", 4, 2)
                    drainFormula("stat.defence", 4, 2)
                    drainFormula("stat.strength", 4, 2)
                }

                "dragon_bitter" -> {
                    boostFlat("stat.strength", 2)
                    drainFormula("stat.attack", 5, 2)
                }

                "dwarven_stout" -> {
                    boostFlat("stat.mining", 1)
                    boostFlat("stat.smithing", 1)
                    drainFormula("stat.attack", 4, 2)
                    drainFormula("stat.defence", 4, 2)
                    drainFormula("stat.strength", 4, 2)
                }

                "cider" -> {
                    boostFormula("stat.farming", 2, 1)
                    drainFormula("stat.attack", 2, 2)
                    drainFormula("stat.strength", 2, 2)
                }

                "winter_sqirkjuice" -> restoreRunEnergy(5)

                "spring_sqirkjuice" -> {
                    restoreRunEnergy(10)
                    boostFlat("stat.thieving", 1)
                }

                "autumn_sqirkjuice" -> {
                    restoreRunEnergy(15)
                    boostFlat("stat.thieving", 2)
                }

                "summer_sqirkjuice" -> {
                    restoreRunEnergy(20)
                    boostFlat("stat.thieving", 3)
                }

                "axemans_folly" -> {
                    boostFlat("stat.woodcutting", 1)
                    drainFormula("stat.attack", 2, 2)
                    drainFormula("stat.strength", 2, 2)
                }

                "chefs_delight" -> {
                    boostFormula(
                        stat = "stat.cooking",
                        percent = 5,
                        constant = 1,
                    )
                    drainFormula("stat.attack", 5, 2)
                    drainFormula("stat.strength", 5, 2)
                }

                "slayers_respite" -> {
                    boostFlat("stat.slayer", 2)
                    drainFormula("stat.attack", 2, 2)
                    drainFormula("stat.strength", 2, 2)
                }

                "grog" -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 4,
                        constant = 1,
                    )
                    drainFormula("stat.attack", 5, 3)
                }

                "short_green_guy",
                "premade_short_green_guy",
                "rum",
                "vodka",
                "whisky",
                "gin",
                "brandy",
                    -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 5,
                        constant = 1,
                    )
                    drainFormula(
                        stat = "stat.attack",
                        percent = 2,
                        constant = 3,
                    )
                }

                "keg_of_beer" -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 10,
                        constant = 2,
                    )
                    drainFormula("stat.attack", 50, 5)
                }

                "kovacs_grog" -> {
                    boostFlat("stat.smithing", 4)
                    drainFlat("stat.attack", 2)
                    drainFlat("stat.ranged", 2)
                    drainFlat("stat.magic", 2)
                }

                "garden_pie" ->
                    boostFlat("stat.farming", 3)

                "fish_pie" ->
                    boostFlat("stat.fishing", 3)

                "botanical_pie" ->
                    boostFlat("stat.herblore", 4)

                "mushroom_pie" ->
                    boostFlat("stat.crafting", 4)

                "admiral_pie" ->
                    boostFlat("stat.fishing", 5)

                "dragonfruit_pie" ->
                    boostFlat("stat.fletching", 4)

                "wild_pie" -> {
                    boostFlat("stat.slayer", 5)
                    boostFlat("stat.ranged", 4)
                }

                "summer_pie" -> {
                    boostFlat("stat.agility", 5)
                    restoreRunEnergy(10)
                }

                "jangerberries" -> {
                    boostFlat("stat.attack", 2)
                    boostFlat("stat.strength", 1)

                    statHeal(
                        stat = "stat.prayer",
                        constant = 1,
                        percent = 0,
                    )

                    drainFlat("stat.defence", 1)
                }

                "papaya_fruit" ->
                    restoreRunEnergy(5)

                "yellowfin" ->
                    restoreRunEnergy(20)

                "bluefin" ->
                    restoreStat(
                        stat = "stat.prayer",
                        amount = 5,
                    )

                "magic_cabbage" ->
                    boostFormula(
                        stat = "stat.defence",
                        percent = 2,
                        constant = 1,
                    )

                "cup_of_tea" -> {
                    say("Aaah, nothing like a nice cuppa tea!")
                    boostFormula(
                        stat = "stat.attack",
                        percent = 2,
                        constant = 2,
                    )
                }

                "white_tree_fruit" ->
                    restoreRunEnergy(
                        random.of(
                            minInclusive = 5,
                            maxInclusive = 10,
                        ),
                    )

                "strange_fruit" ->
                    restoreRunEnergy(30)

                "mint_cake",
                "rare_tuber",
                    -> restoreRunEnergy(50)

                "tbone_steak" ->
                    boostFlat(
                        stat = "stat.strength",
                        amount = 2,
                    )

                "blurberry_special",
                "premade_blurberry_special",
                "drunk_dragon",
                "premade_drunk_dragon",
                "chocolate_saturday",
                "premade_chocolate_saturday",
                    -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 5,
                        constant = 2,
                    )
                    drainFormula(
                        stat = "stat.attack",
                        percent = 2,
                        constant = 3,
                    )
                }

                "wizard_blizzard",
                "premade_wizard_blizzard",
                    -> {
                    boostFormula(
                        stat = "stat.strength",
                        percent = 6,
                        constant = 1,
                    )
                    drainFormula(
                        stat = "stat.attack",
                        percent = 2,
                        constant = 3,
                    )
                }

                else ->
                    error(
                        "Unknown food effect: '$effect'.",
                    )
            }
        }
    }

    private fun ProtectedAccess.wine(boost: String, drain: String) {
        boostFlat(boost, 1)
        drainFlat("stat.attack", 5)
        drainFlat(drain, 1)
    }

    private fun ProtectedAccess.tikiCocktail(boost: String) {
        boostFlat(boost, 1)
        drainFormula("stat.sailing", 2, 2)
        drainFormula("stat.attack", 2, 2)
        drainFormula("stat.strength", 2, 2)
        drainFormula("stat.defence", 2, 2)
    }

    private fun ProtectedAccess.boostFlat(
        stat: String,
        amount: Int,
    ) {
        if (amount > 0) {
            statBoost(
                stat = stat,
                constant = amount,
                percent = 0,
            )
        }
    }

    private fun ProtectedAccess.boostFormula(
        stat: String,
        percent: Int,
        constant: Int,
    ) {
        val amount =
            (
                statBase(stat) * percent / 100 +
                    constant
                ).coerceAtLeast(0)

        boostFlat(
            stat = stat,
            amount = amount,
        )
    }

    private fun ProtectedAccess.drainFlat(
        stat: String,
        amount: Int,
    ) {
        if (amount > 0) {
            statSub(
                stat = stat,
                constant = amount,
                percent = 0,
            )
        }
    }

    private fun ProtectedAccess.drainFormula(
        stat: String,
        percent: Int,
        constant: Int,
    ) {
        val amount =
            (
                statBase(stat) * percent / 100 +
                    constant
                ).coerceAtLeast(0)

        drainFlat(
            stat = stat,
            amount = amount,
        )
    }

    private fun ProtectedAccess.restoreStat(
        stat: String,
        amount: Int,
    ) {
        if (amount <= 0) {
            return
        }

        statHeal(
            stat = stat,
            constant = amount,
            percent = 0,
        )
    }
}
