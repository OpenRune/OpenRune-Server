package org.rsmod.api.combat.commons.magic

import dev.openrune.types.ItemServerType
import org.rsmod.api.config.constants

public object MagicSpellChecks {
    public fun isStrikeSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.01_wind_strike",
            "obj.05_water_strike",
            "obj.09_earth_strike",
            "obj.13_fire_strike",
        )

    public fun isBoltSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.17_wind_bolt",
            "obj.23_water_bolt",
            "obj.29_earth_bolt",
            "obj.35_fire_bolt",
        )

    public fun isBlastSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.41_wind_blast",
            "obj.47_water_blast",
            "obj.53_earth_blast",
            "obj.59_fire_blast",
        )

    public fun isWaveSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.62_wind_wave",
            "obj.65_water_wave",
            "obj.70_earth_wave",
            "obj.75_fire_wave",
        )

    public fun isSurgeSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.81_wind_surge",
            "obj.85_water_surge",
            "obj.90_earth_surge",
            "obj.95_fire_surge",
        )

    public fun isEchoSpell(spell: ItemServerType): Boolean =
        isBoltSpell(spell) || isBlastSpell(spell) || isWaveSpell(spell)

    public fun elementalTier(spell: ItemServerType): ElementalSpellTier? =
        when {
            isStrikeSpell(spell) -> ElementalSpellTier.Strike
            isBoltSpell(spell) -> ElementalSpellTier.Bolt
            isBlastSpell(spell) -> ElementalSpellTier.Blast
            isWaveSpell(spell) -> ElementalSpellTier.Wave
            isSurgeSpell(spell) -> ElementalSpellTier.Surge
            else -> null
        }

    public fun elementalElement(spell: ItemServerType): Int? =
        when {
            isWindSpell(spell) -> constants.elemental_weakness_wind
            isWaterSpell(spell) -> constants.elemental_weakness_water
            isEarthSpell(spell) -> constants.elemental_weakness_earth
            isFireSpell(spell) -> constants.elemental_weakness_fire
            else -> null
        }

    public fun elementalSpellFor(element: Int, tier: ElementalSpellTier): String? =
        when (tier) {
            ElementalSpellTier.Strike ->
                when (element) {
                    constants.elemental_weakness_wind -> "obj.01_wind_strike"
                    constants.elemental_weakness_water -> "obj.05_water_strike"
                    constants.elemental_weakness_earth -> "obj.09_earth_strike"
                    constants.elemental_weakness_fire -> "obj.13_fire_strike"
                    else -> null
                }
            ElementalSpellTier.Bolt ->
                when (element) {
                    constants.elemental_weakness_wind -> "obj.17_wind_bolt"
                    constants.elemental_weakness_water -> "obj.23_water_bolt"
                    constants.elemental_weakness_earth -> "obj.29_earth_bolt"
                    constants.elemental_weakness_fire -> "obj.35_fire_bolt"
                    else -> null
                }
            ElementalSpellTier.Blast ->
                when (element) {
                    constants.elemental_weakness_wind -> "obj.41_wind_blast"
                    constants.elemental_weakness_water -> "obj.47_water_blast"
                    constants.elemental_weakness_earth -> "obj.53_earth_blast"
                    constants.elemental_weakness_fire -> "obj.59_fire_blast"
                    else -> null
                }
            ElementalSpellTier.Wave ->
                when (element) {
                    constants.elemental_weakness_wind -> "obj.62_wind_wave"
                    constants.elemental_weakness_water -> "obj.65_water_wave"
                    constants.elemental_weakness_earth -> "obj.70_earth_wave"
                    constants.elemental_weakness_fire -> "obj.75_fire_wave"
                    else -> null
                }
            ElementalSpellTier.Surge ->
                when (element) {
                    constants.elemental_weakness_wind -> "obj.81_wind_surge"
                    constants.elemental_weakness_water -> "obj.85_water_surge"
                    constants.elemental_weakness_earth -> "obj.90_earth_surge"
                    constants.elemental_weakness_fire -> "obj.95_fire_surge"
                    else -> null
                }
        }

    public fun isGodSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.60_claws_of_guthix",
            "obj.60_flames_of_zamorak",
            "obj.60_saradomin_strike",
        )

    public fun isDemonbaneSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.br_mithril_scimitar",
            "obj.br_willow_bow",
            "obj.br_adamant_scimitar",
        )

    public fun isBindSpell(spell: ItemServerType): Boolean =
        spell.isAnyType("obj.20_bind", "obj.50_snare", "obj.79_entangle")

    public fun isWindSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.01_wind_strike",
            "obj.17_wind_bolt",
            "obj.41_wind_blast",
            "obj.62_wind_wave",
            "obj.81_wind_surge",
        )

    public fun isWaterSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.05_water_strike",
            "obj.23_water_bolt",
            "obj.47_water_blast",
            "obj.65_water_wave",
            "obj.85_water_surge",
        )

    public fun isEarthSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.09_earth_strike",
            "obj.29_earth_bolt",
            "obj.53_earth_blast",
            "obj.70_earth_wave",
            "obj.90_earth_surge",
        )

    public fun isFireSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.13_fire_strike",
            "obj.35_fire_bolt",
            "obj.59_fire_blast",
            "obj.75_fire_wave",
            "obj.95_fire_surge",
        )

    public fun isWaterBlastOrGreater(spell: ItemServerType): Boolean =
        spell.isAnyType("obj.47_water_blast", "obj.65_water_wave", "obj.85_water_surge")

    public fun isFireBlastOrGreater(spell: ItemServerType): Boolean =
        spell.isAnyType("obj.59_fire_blast", "obj.75_fire_wave", "obj.95_fire_surge")

    public fun isIceSpell(spell: ItemServerType): Boolean =
        spell.isAnyType(
            "obj.58_ice_rush",
            "obj.70_ice_burst",
            "obj.82_ice_blitz",
            "obj.94_ice_barrage",
        )
}
