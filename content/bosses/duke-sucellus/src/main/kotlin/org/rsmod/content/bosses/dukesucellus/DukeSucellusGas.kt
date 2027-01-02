package org.rsmod.content.bosses.dukesucellus

import org.rsmod.api.player.hat
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getOrNull

private val MASKED_DAMAGE = 5..6
private val MASKED_DAMAGE_AWAKENED = 11..12

// UNVERIFIED: the maximums are from the wiki. Only the weaker quest Duke was recorded without a
// mask (rsprox.net #1703, 10 per hit).
private val DAMAGE = 11..12
private val DAMAGE_AWAKENED = 26..27

internal fun GameRandom.rollDukeGas(duke: Npc, player: Player): Int {
    val masked = player.hat.filtersGas()
    val range =
        when {
            duke.isAwakenedDuke() -> if (masked) MASKED_DAMAGE_AWAKENED else DAMAGE_AWAKENED
            masked -> MASKED_DAMAGE
            else -> DAMAGE
        }
    return of(range)
}

private fun InvObj?.filtersGas(): Boolean =
    isType("obj.gasmask") || getOrNull(this)?.isContentType("content.slayer_helmet") == true
