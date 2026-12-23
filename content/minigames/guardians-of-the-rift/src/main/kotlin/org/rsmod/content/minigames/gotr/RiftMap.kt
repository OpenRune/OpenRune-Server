package org.rsmod.content.minigames.gotr

import org.rsmod.api.table.GotrPortalRow
import org.rsmod.api.table.runecrafting.RunecraftingAltarsRow
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey

internal object RiftMap {
    val RIFT = CoordGrid(3612, 9526)
    val ENTRANCE = CoordGrid(3613, 9483)
    val GREAT_GUARDIAN = CoordGrid(3613, 9501)
    val APPRENTICES = CoordGrid(3615, 9489)
    val ALTAR_RETURN = CoordGrid(3615, 9491)
    val HUGE_REMAINS = CoordGrid(3592, 9503)
    val RIFT_BEAM = CoordGrid(3615, 9506)

    private const val BARRIER_ROW = 9483
    private const val HUGE_REMAINS_EAST = 3595

    private val temple = MapSquareKey.from(GREAT_GUARDIAN)

    val portals: List<GotrPortalRow> = GotrPortalRow.all()
    val elementalPortals = portals.filterNot { it.catalytic }
    val catalyticPortals = portals.filter { it.catalytic }

    private val portalsByAltarSquare =
        portals.associateBy { MapSquareKey.from(it.landings.first()) }

    private val levels: Map<Int, Int> =
        portals.associate { portal ->
            val altar = RunecraftingAltarsRow.all().first { it.altarObject.id == portal.altar.id }
            portal.rowId to altar.rune.statReq.first().t1
        }

    val GotrPortalRow.level: Int
        get() = levels.getValue(rowId)

    fun isInTemple(coords: CoordGrid): Boolean =
        MapSquareKey.from(coords) == temple && coords.z > BARRIER_ROW

    fun isAtHugeRemains(coords: CoordGrid): Boolean =
        isInTemple(coords) && coords.x <= HUGE_REMAINS_EAST

    /** The portal whose altar stands in the same map square as [coords]. */
    fun altarPortal(coords: CoordGrid): GotrPortalRow? = portalsByAltarSquare[MapSquareKey.from(coords)]

    fun isWithinRift(coords: CoordGrid): Boolean = isInTemple(coords) || altarPortal(coords) != null
}
