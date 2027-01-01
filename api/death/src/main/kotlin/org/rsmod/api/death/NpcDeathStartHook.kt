package org.rsmod.api.death

import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public data class NpcDeathStartContext(
    public val hero: Player,
    public val npc: Npc,
    public val dropCoords: CoordGrid = npc.coords,
)

/**
 * Invoked when an NPC's death sequence begins, on the tick its death sound and animation start,
 * before the animation delay and drop spawning.
 */
public fun interface NpcDeathStartHook {
    public fun onDeathStart(context: NpcDeathStartContext)
}
