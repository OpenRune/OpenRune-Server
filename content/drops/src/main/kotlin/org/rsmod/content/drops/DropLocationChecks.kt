package org.rsmod.content.drops

import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Holds while the monster stands in [area]. */
public fun standsIn(area: String): (Player, Npc, AreaChecker) -> Boolean = { _, npc, areaChecker ->
    areaChecker.inArea(area, npc.coords)
}
