package org.rsmod.content.other.consumables.potion

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWilderness
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.PotionRow
import org.rsmod.content.other.consumables.ActivityConsumable
import org.rsmod.content.other.consumables.ConsumableActivityAccess
import org.rsmod.content.other.consumables.ConsumableDelayState
import org.rsmod.content.other.consumables.ConsumableType

@Singleton
class PotionDrinking
@Inject
constructor(
    private val areaChecker: AreaChecker,
    private val effects: PotionEffectService,
    private val activityAccess: ConsumableActivityAccess,
) {
    fun canDrink(access: ProtectedAccess, potion: PotionRow): Boolean =
        with(access) {
            if (potion.wildernessOnly && !canDrinkBlighted(this)) {
                mes("The blighted potion can be used only in the Wilderness.")
                return false
            }

            if (
                !activityAccess.canConsume(
                    player = player,
                    minigameOnly = potion.minigameOnly,
                    raidOnly = potion.raidOnly,
                )
            ) {
                mes(restrictedActivityMessage(potion.minigameOnly, potion.raidOnly))
                return false
            }

            val refusal =
                activityAccess.refusal(
                    player = player,
                    consumable =
                        ActivityConsumable(
                            type = ConsumableType.POTION,
                            restoresHitpoints = potion.restoresHitpoints(),
                        ),
                )

            if (refusal != null) {
                mes(refusal)
                return false
            }

            effects.canApply(this, potion.effect)
        }

    fun applyDose(access: ProtectedAccess, potion: PotionRow, heal: Int = potion.heal) {
        with(access) {
            effects.apply(access = this, effect = potion.effect)
            effects.healMix(access = this, amount = heal)

            ConsumableDelayState.recordConsumption(
                access = this,
                type = potionConsumableType(potion.mix),
                consumeDelay = potion.drinkDelay,
                combatDelay = potion.combatDelay,
            )

            player.resetFaceEntity()
        }
    }

    private fun canDrinkBlighted(access: ProtectedAccess): Boolean =
        access.coords.isInWilderness(areaChecker) || areaChecker.inArea(FEROX_ENCLAVE, access.coords)

    private fun PotionRow.restoresHitpoints(): Boolean =
        heal > 0 || effect.handler in HITPOINTS_RESTORING_HANDLERS

    private fun restrictedActivityMessage(minigameOnly: String, raidOnly: String): String {
        val key = minigameOnly.ifBlank { raidOnly }

        val activity =
            when (key) {
                "nightmare_zone" -> "The Nightmare Zone"
                "chambers_of_xeric" -> "The Chambers of Xeric"
                "tombs_of_amascut" -> "The Tombs of Amascut"
                "moons_of_peril" -> "The Moons of Peril"
                else -> key.replace('_', ' ').replaceFirstChar(Char::uppercase)
            }

        return "You can only drink this potion in $activity."
    }

    private companion object {
        const val FEROX_ENCLAVE: String = "area.ferox_enclave"

        val HITPOINTS_RESTORING_HANDLERS: Set<String> =
            setOf(
                "saradomin_brew",
                "armadyl_brew",
                "guthix_rest",
                "toa_nectar",
                "toa_ambrosia",
            )
    }
}
