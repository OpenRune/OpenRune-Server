package org.rsmod.content.skills.construction

import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.construction.ConstructionDungeonDoorRow
import org.rsmod.api.table.construction.ConstructionHouseStyleRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/** One leaf of a double door. The partner of a [clockwise] leaf stands one tile clockwise. */
internal class DoorLeaf(
    val closed: ObjectServerType,
    val open: ObjectServerType,
    private val clockwise: Boolean,
) {
    fun isClosed(loc: LocInfo): Boolean = loc.id == closed.id

    fun open(from: LocInfo): LocInfo =
        LocInfo(
            from.layer,
            DoorTranslations.translateOpen(from.coords, from.shape, from.angle),
            LocEntity(open.id, from.shapeId, from.turnAngle(if (clockwise) 3 else 1).id),
        )

    fun close(from: LocInfo): LocInfo =
        LocInfo(
            from.layer,
            if (clockwise) {
                DoorTranslations.translateCloseOpposite(from.coords, from.shape, from.angle)
            } else {
                DoorTranslations.translateClose(from.coords, from.shape, from.angle)
            },
            LocEntity(closed.id, from.shapeId, from.turnAngle(if (clockwise) 1 else 3).id),
        )

    fun partnerOf(closed: LocInfo): CoordGrid =
        if (clockwise) {
            DoorTranslations.translateClose(closed.coords, closed.shape, closed.angle)
        } else {
            DoorTranslations.translateCloseOpposite(closed.coords, closed.shape, closed.angle)
        }
}

internal class PohDoors @Inject constructor(private val locRepo: LocRepository) {
    /**
     * Swings every leaf of the doorway [clicked] belongs to. Neighbouring rooms each bring their
     * own pair, and an open leaf stands on the tile of the pair behind it, so all four move at
     * once.
     * Taking a leaf away uncovers the hotspot marker of the room's template, which has to go too.
     */
    fun toggle(clicked: LocInfo, duration: Int) {
        val leaf = LEAVES[clicked.id] ?: return
        val opening = leaf.isClosed(clicked)
        val closed = if (opening) clicked else leaf.close(clicked)
        val nearSide = listOf(closed.coords, leaf.partnerOf(closed))
        val farSide =
            nearSide.map { DoorTranslations.translateOpen(it, closed.shape, closed.angle) }
        val leaves =
            (nearSide + farSide)
                .mapNotNull { locRepo.findExact(it, clicked.shape) }
                .filter { LEAVES[it.id]?.isClosed(it) == opening }
        for (loc in leaves) {
            locRepo.del(loc, duration)
            locRepo.findAll(loc.coords)
                .filter { it.layer == loc.layer && PohInstance.isMarker(it) }
                .toList()
                .forEach { locRepo.del(it, duration) }
        }
        for (loc in leaves) {
            val swung = LEAVES.getValue(loc.id)
            locRepo.add(if (opening) swung.open(loc) else swung.close(loc), duration)
        }
    }

    companion object {
        val STYLE_LEAVES: Map<Int, Pair<DoorLeaf, DoorLeaf>> by lazy {
            ConstructionHouseStyleRow.all()
                .filter { it.doorClosedL != null }
                .associate {
                    val left = DoorLeaf(it.doorClosedL!!, it.doorOpenL!!, clockwise = false)
                    val right = DoorLeaf(it.doorClosedR!!, it.doorOpenR!!, clockwise = true)
                    it.styleId to (left to right)
                }
        }

        private val LEAVES: Map<Int, DoorLeaf> by lazy {
            val house = STYLE_LEAVES.values.flatMap { it.toList() }
            val dungeon =
                ConstructionDungeonDoorRow.all().flatMap {
                    listOf(
                        DoorLeaf(it.closedL, it.openL, clockwise = true),
                        DoorLeaf(it.closedR, it.openR, clockwise = false),
                    )
                }
            (house + dungeon).flatMap { listOf(it.closed.id to it, it.open.id to it) }.toMap()
        }
    }
}
