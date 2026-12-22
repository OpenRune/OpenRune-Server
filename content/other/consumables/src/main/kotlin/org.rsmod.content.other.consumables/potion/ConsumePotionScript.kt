package org.rsmod.content.other.consumables.potion

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWilderness
import org.rsmod.api.player.events.PlayerConsumeEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.table.PotionRow
import org.rsmod.content.other.consumables.ActivityConsumable
import org.rsmod.content.other.consumables.ConsumableActivityAccess
import org.rsmod.content.other.consumables.ConsumableDelayState
import org.rsmod.content.other.consumables.ConsumableType
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ConsumePotionScript
@Inject
constructor(
    private val areaChecker: AreaChecker,
    private val effects: PotionEffectService,
    private val activityAccess: ConsumableActivityAccess,
) : PluginScript() {
    private val Player.smashVials by boolVarBit("varbit.auto_smash_vials")

    override fun ScriptContext.startup() {
        val registrations =
            mutableListOf<PotionRegistration>()

        val registeredItems =
            mutableMapOf<Int, String>()

        val errors =
            mutableListOf<String>()

        PotionRow.all().forEach { potion ->
            if (!effects.supports(potion.effect)) {
                errors +=
                    "Potion row '${potion.name}' uses unsupported " +
                        "effect handler '${potion.effect.handler}'."
            }

            potion.items.forEach { item ->
                val option =
                    item.consumeOption()

                if (option == -1) {
                    errors +=
                        "Potion row '${potion.name}' contains " +
                            "non-consumable item '${item.internalName}' " +
                            "(id=${item.id}, name='${item.name}', " +
                            "options=${item.optionSummary()})."
                    return@forEach
                }

                val previous =
                    registeredItems.putIfAbsent(
                        item.id,
                        potion.name,
                    )

                if (previous != null) {
                    errors +=
                        "Potion item '${item.internalName}' is registered " +
                            "by both '$previous' and '${potion.name}'."
                    return@forEach
                }

                registrations +=
                    PotionRegistration(
                        potion = potion,
                        item = item,
                        option = option,
                    )
            }
        }

        require(errors.isEmpty()) {
            buildString {
                appendLine(
                    "Potion table validation failed with " +
                        "${errors.size} problem(s):",
                )

                errors
                    .sorted()
                    .forEach { error ->
                        appendLine(" - $error")
                    }
            }
        }

        registrations.forEach { registration ->
            registerConsumeOption(
                potion = registration.potion,
                item = registration.item,
                option = registration.option,
            )
        }
    }

    private fun ScriptContext.registerConsumeOption(
        potion: PotionRow,
        item: ItemServerType,
        option: Int,
    ) {
        when (option) {
            1 ->
                onOpHeld1(item) {
                    drink(
                        potion = potion,
                        slot = it.slot,
                        type = it.type,
                        inventory = it.inventory,
                    )
                }

            2 ->
                onOpHeld2(item) {
                    drink(
                        potion = potion,
                        slot = it.slot,
                        type = it.type,
                        inventory = it.inventory,
                    )
                }

            3 ->
                onOpHeld3(item) {
                    drink(
                        potion = potion,
                        slot = it.slot,
                        type = it.type,
                        inventory = it.inventory,
                    )
                }

            4 ->
                onOpHeld4(item) {
                    drink(
                        potion = potion,
                        slot = it.slot,
                        type = it.type,
                        inventory = it.inventory,
                    )
                }

            else ->
                error(
                    "Unsupported potion consume option: $option.",
                )
        }
    }

    private fun ProtectedAccess.drink(
        potion: PotionRow,
        slot: Int,
        type: ItemServerType,
        inventory: Inventory,
    ) {
        if (
            !ConsumableDelayState.canConsume(
                access = this,
                type = potionConsumableType(potion.mix),
            )
        ) {
            return
        }

        val doseIndex =
            potion.items.indexOfFirst { item ->
                item.id == type.id
            }

        if (doseIndex == -1) {
            return
        }

        if (potion.wildernessOnly && !canDrinkBlighted()) {
            mes("The blighted potion can be used only in the Wilderness.")
            return
        }

        if (
            !activityAccess.canConsume(
                player = player,
                minigameOnly = potion.minigameOnly,
                raidOnly = potion.raidOnly,
            )
        ) {
            mes(
                restrictedActivityMessage(
                    minigameOnly = potion.minigameOnly,
                    raidOnly = potion.raidOnly,
                ),
            )
            return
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
            return
        }

        if (!effects.canApply(this, potion.effect)) {
            return
        }

        val nextDose =
            potion.items.getOrNull(doseIndex + 1)

        val smashVial =
            nextDose == null &&
                player.smashVials &&
                potion.emptyGameval == EMPTY_VIAL

        val prepare =
            PlayerConsumeEvents.Prepare(
                player = player,
                item = type,
                potion = true,
                heal = potion.heal,
            )

        publish(prepare)

        if (inventory[slot]?.id != type.id) {
            return
        }

        if (prepare.consumed) {
            val transaction =
                if (smashVial) {
                    invDel(
                        inv = inventory,
                        type = type.gameval,
                        slot = slot,
                    )
                } else {
                    invReplaceSlot(
                        inv = inventory,
                        slot = slot,
                        count = 1,
                        replacement = nextDose ?: potion.empty,
                    )
                }

            if (transaction.failure) {
                return
            }
        }

        anim(DRINK_ANIMATION)
        soundSynth(DRINK_SOUND)

        effects.apply(
            access = this,
            effect = potion.effect,
        )

        effects.healMix(
            access = this,
            amount = prepare.heal,
        )

        ConsumableDelayState.recordConsumption(
            access = this,
            type = potionConsumableType(potion.mix),
            consumeDelay = potion.drinkDelay,
            combatDelay = potion.combatDelay,
        )

        player.resetFaceEntity()

        spam(
            "You drink some of your ${potion.name.lowercase()}.",
        )

        spam(
            remainingDoseMessage(
                potion = potion,
                consumedIndex = if (prepare.consumed) doseIndex else doseIndex - 1,
            ),
        )

        if (smashVial && prepare.consumed) {
            spam("You quickly smash the empty vial using the trick a Barbarian taught you.")
        }

        publish(
            SkillingActionCompleteEvent(
                player,
                SkillingActionContext.Consumed(type, potion = true),
            ),
        )
    }

    private fun ProtectedAccess.canDrinkBlighted(): Boolean =
        coords.isInWilderness(areaChecker) || areaChecker.inArea(FEROX_ENCLAVE, coords)

    private fun remainingDoseMessage(
        potion: PotionRow,
        consumedIndex: Int,
    ): String {
        val remaining =
            potion.items.lastIndex - consumedIndex

        return when (remaining) {
            0 -> "You have finished your potion."
            1 -> "You have 1 dose of potion left."
            else -> "You have $remaining doses of potion left."
        }
    }

    private fun ItemServerType.consumeOption(): Int {
        val index =
            interfaceOptions.indexOfFirst { option ->
                CONSUME_OPTIONS.any { consumeOption ->
                    option.equals(
                        other = consumeOption,
                        ignoreCase = true,
                    )
                }
            }

        return if (index in 0..3) {
            index + 1
        } else {
            -1
        }
    }

    private fun ItemServerType.optionSummary(): String =
        interfaceOptions
            .mapIndexed { index, option ->
                "${index + 1}='$option'"
            }
            .joinToString(
                prefix = "[",
                postfix = "]",
            )

    private fun PotionRow.restoresHitpoints(): Boolean =
        heal > 0 || effect.handler in HITPOINTS_RESTORING_HANDLERS

    private fun restrictedActivityMessage(
        minigameOnly: String,
        raidOnly: String,
    ): String {
        val key =
            minigameOnly.ifBlank {
                raidOnly
            }

        val activity =
            when (key) {
                "nightmare_zone" ->
                    "The Nightmare Zone"

                "chambers_of_xeric" ->
                    "The Chambers of Xeric"

                "tombs_of_amascut" ->
                    "The Tombs of Amascut"

                "moons_of_peril" ->
                    "The Moons of Peril"

                else ->
                    key
                        .replace('_', ' ')
                        .replaceFirstChar(Char::uppercase)
            }

        return "You can only drink this potion in $activity."
    }

    private data class PotionRegistration(
        val potion: PotionRow,
        val item: ItemServerType,
        val option: Int,
    )

    private companion object {
        val HITPOINTS_RESTORING_HANDLERS: Set<String> =
            setOf(
                "saradomin_brew",
                "armadyl_brew",
                "guthix_rest",
                "toa_nectar",
                "toa_ambrosia",
            )

        const val EMPTY_VIAL: String =
            "obj.vial_empty"

        const val DRINK_SOUND: String =
            "synth.liquid"

        const val DRINK_ANIMATION: String =
            "seq.human_eat"

        const val FEROX_ENCLAVE: String = "area.ferox_enclave"

        val CONSUME_OPTIONS: Set<String> =
            setOf(
                "Drink",
                "Crush",
                "Apply",
                "Crack",
            )
    }
}

internal fun potionConsumableType(mix: Boolean): ConsumableType =
    if (mix) ConsumableType.FOOD else ConsumableType.POTION
