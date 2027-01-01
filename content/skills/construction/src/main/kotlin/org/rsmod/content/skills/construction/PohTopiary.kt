package org.rsmod.content.skills.construction

import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.construction.ConstructionBossDisplayRow
import org.rsmod.game.entity.Player

/** The boss the topiary bush of a house is clipped into. */
internal object PohTopiary {
    const val PLAIN_BUSH = "loc.poh_topiary_null"

    val shapes: List<ConstructionBossDisplayRow> =
        PohBossDisplays.all.filter { it.topiary != null }

    private var Player.topiaryShape: Int by intVarp("varp.poh_topiary_shape")

    fun shape(player: Player): ConstructionBossDisplayRow? =
        shapes.firstOrNull { it.ordinal == player.topiaryShape - 1 }

    fun clip(player: Player, shape: ConstructionBossDisplayRow?) {
        player.topiaryShape = if (shape == null) 0 else shape.ordinal + 1
    }
}
