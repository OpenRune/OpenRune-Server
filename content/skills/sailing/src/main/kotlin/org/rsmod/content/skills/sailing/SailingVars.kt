package org.rsmod.content.skills.sailing

import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

private val varbitProperty: Int = 0

/** Sets a varbit by name and sends it to the client, for names built at run time. */
internal fun Player.setVarbit(internal: String, value: Int) {
    intVarBit(internal).setValue(this, ::varbitProperty, value)
}

internal fun Player.varbit(internal: String): Int = vars[internal]
