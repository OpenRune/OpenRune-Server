package org.rsmod.api.specials.energy

import org.rsmod.api.config.constants
import org.rsmod.api.player.ring
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

internal const val SPEC_REGEN_TIMER: String = "timer.spec_regen"
internal const val SPEC_REGEN_RING: String = "obj.lightbearer"
internal const val SPEC_REGEN_RING_INTERVAL: Int = constants.spec_regen_interval / 2

internal fun Player.specRegenInterval(): Int =
    if (ring.isType(SPEC_REGEN_RING)) SPEC_REGEN_RING_INTERVAL else constants.spec_regen_interval

internal fun Player.restartSpecRegenTimer() {
    softTimer(SPEC_REGEN_TIMER, specRegenInterval())
}
