package org.rsmod.api.death

import dev.openrune.types.ItemServerType
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public data class NpcDeathDropContext(
    public val hero: Player,
    public val dropType: ItemServerType,
    public val dropCoords: CoordGrid,
    public val duration: Int,
    public val objRepo: ObjRepository,
    public val npc: Npc? = null,
    public val count: Int = 1,
)

public fun interface NpcDeathDropHook {
    public fun tryConsume(context: NpcDeathDropContext): Boolean

    /** What to drop instead (such as its bank note), for a drop that no hook consumed. */
    public fun replaceDrop(context: NpcDeathDropContext): ItemServerType? = null

    /**
     * Whether this kill rolls no drop table or pet at all (e.g. a quest kill that drops nothing).
     */
    public fun suppressesDropTable(context: NpcDeathKillContext): Boolean = false
}
