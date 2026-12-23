package org.rsmod.content.minigames.gotr

import kotlin.math.min
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.skills.runecrafting.items.AbyssalLantern
import org.rsmod.game.entity.Player

internal var Player.isInRift by boolVarBit("varbit.gotr_is_playing")
internal var Player.riftGameId by intVarp("varp.gotr_game_id_on_player")
internal var Player.riftsClosed by intVarp("varp.total_gotr_kills")

internal var Player.elementalEnergy by intVarBit("varbit.gotr_elemental_earned_this_game")
internal var Player.catalyticEnergy by intVarBit("varbit.gotr_catalytic_earned_this_game")
internal var Player.resourcesMined by intVarBit("varbit.gotr_mining_count")
internal var Player.rechargeXp by intVarBit("varbit.gotr_recharge_xp")
internal var Player.rechargeEnergy by intVarBit("varbit.gotr_recharge_energy")
internal var Player.isAtHugeRemains by boolVarBit("varbit.gotr_portal_bottom_visible")

internal var Player.elementalPoints by intVarBit("varbit.gotr_elemental_points")
internal var Player.catalyticPoints by intVarBit("varbit.gotr_catalytic_points")
internal var Player.pearlSearches by intVarBit("varbit.gotr_pearl_searches")
internal var Player.riftSearches by intVarp("varp.gotr_searches")

internal var Player.portalEffectsOff by boolVarBit("varbit.gotr_colourful_fade_disabled")
internal var Player.portalEffectsAsked by boolVarBit("varbit.gotr_colourful_fade_prompt_disabled")

internal const val MAX_ENERGY_PER_TYPE = 1000
internal const val MAX_ENERGY = 1200
internal const val MIN_ENERGY_FOR_POINTS = 300
internal const val ENERGY_PER_POINT = 100

/** The most that fits the varbits which keep the points. */
internal const val MAX_POINTS = 2047

/**
 * A lit oak, yew or redwood lantern raises the limit and doubles each kind by its own chance.
 *
 * UNVERIFIED: the message at the limit is wiki only.
 */
internal fun ProtectedAccess.awardEnergy(elemental: Int, catalytic: Int) {
    val percent = AbyssalLantern.carried(player)?.energy ?: 0
    val isElementalDoubled = AbyssalLantern.succeeds(percent, random)
    val isCatalyticDoubled = AbyssalLantern.succeeds(percent, random)
    val maxEnergy = MAX_ENERGY + MAX_ENERGY * percent / 100
    player.earnEnergy(
        elemental = if (isElementalDoubled) elemental * 2 else elemental,
        catalytic = if (isCatalyticDoubled) catalytic * 2 else catalytic,
        maxEnergy = maxEnergy,
    )
    if (isElementalDoubled || isCatalyticDoubled) AbyssalLantern.flash(player)
    val isAtLimit = player.elementalEnergy + player.catalyticEnergy >= maxEnergy
    if (isAtLimit && elemental + catalytic > 0) {
        mes(
            "You are fully attuned with runic energy and cannot earn anymore until the rift has " +
                "been closed."
        )
    }
}

private fun Player.earnEnergy(elemental: Int, catalytic: Int, maxEnergy: Int) {
    val addedElemental =
        min(elemental, MAX_ENERGY_PER_TYPE - elementalEnergy)
            .coerceAtMost(maxEnergy - elementalEnergy - catalyticEnergy)
            .coerceAtLeast(0)
    elementalEnergy += addedElemental
    val addedCatalytic =
        min(catalytic, MAX_ENERGY_PER_TYPE - catalyticEnergy)
            .coerceAtMost(maxEnergy - elementalEnergy - catalyticEnergy)
            .coerceAtLeast(0)
    catalyticEnergy += addedCatalytic
}

internal fun Player.resetRiftProgress(gameId: Int) {
    elementalEnergy = 0
    catalyticEnergy = 0
    resourcesMined = 0
    rechargeXp = 0
    rechargeEnergy = 0
    isAtHugeRemains = false
    riftGameId = gameId
}
