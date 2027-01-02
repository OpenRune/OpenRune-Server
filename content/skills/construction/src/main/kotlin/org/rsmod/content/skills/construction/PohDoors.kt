package org.rsmod.content.skills.construction

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.construction.ConstructionDungeonDoorRow
import org.rsmod.api.table.construction.ConstructionHouseStyleRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.MapClock
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.queue.WorldQueueList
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

internal class PohDoors
@Inject
constructor(
    private val locRepo: LocRepository,
    private val regions: RegionRegistry,
    private val worldQueues: WorldQueueList,
    private val mapClock: MapClock,
) {
    /**
     * Swings every leaf of the doorway [clicked] belongs to. Neighbouring rooms each bring their
     * own pair, and an open leaf stands on the tile of the pair behind it, so all four move at
     * once. Returns them closed.
     */
    fun toggle(clicked: LocInfo, duration: Int): List<LocInfo> {
        val leaf = LEAVES[clicked.id] ?: return emptyList()
        val opening = leaf.isClosed(clicked)
        val closed = if (opening) clicked else leaf.close(clicked)
        val nearSide = listOf(closed.coords, leaf.partnerOf(closed))
        val farSide =
            nearSide.map { DoorTranslations.translateOpen(it, closed.shape, closed.angle) }
        val leaves =
            (nearSide + farSide)
                .mapNotNull { locRepo.findExact(it, clicked.shape) }
                .filter { LEAVES[it.id]?.isClosed(it) == opening }
        leaves.forEach { locRepo.delBuilt(it, duration) }
        for (loc in leaves) {
            val swung = LEAVES.getValue(loc.id)
            locRepo.add(if (opening) swung.open(loc) else swung.close(loc), duration)
        }
        return if (opening) leaves else leaves.map { LEAVES.getValue(it.id).close(it) }
    }

    /** Swings a doorway that falls shut by itself some time after it was last moved by hand. */
    fun toggleForNow(clicked: LocInfo, session: HouseSession) {
        val closed = toggle(clicked, Int.MAX_VALUE)
        val doorway = closed.minByOrNull { it.coords.packed }?.coords ?: return
        val movedAt = mapClock.cycle
        session.doorSwings[doorway] = movedAt
        worldQueues.add(SHUT_TICKS) {
            val sameHouse = regions.isValid(session.region.slot, session.region.uid)
            if (sameHouse && session.doorSwings[doorway] == movedAt) fallShut(closed)
        }
    }

    private fun fallShut(closed: List<LocInfo>) {
        val open = closed.map { LEAVES.getValue(it.id).open(it) }
        if (open.none { locRepo.findExact(it.coords, it.shape) == it }) return
        closed.forEach { locRepo.add(it, Int.MAX_VALUE) }
        open.forEach { locRepo.del(it, Int.MAX_VALUE) }
    }

    companion object {
        private const val SHUT_TICKS = 499

        val LEFT_HOTSPOTS: Set<Int> =
            listOf(
                    "loc.poh_hotspot_doorl_rimmington",
                    "loc.poh_hotspot_doorl_lumbridge",
                    "loc.poh_hotspot_doorl_pollnivneach",
                    "loc.poh_hotspot_doorl_rellekka",
                    "loc.poh_hotspot_doorl_brimhaven",
                    "loc.poh_hotspot_doorl_yanille",
                    "loc.poh_hotspot_doorl_deathly",
                    "loc.poh_hotspot_doorl_twisted",
                    "loc.poh_hotspot_doorl_hosidius",
                    "loc.poh_hotspot_doorl_xmas2020",
                    "loc.poh_hotspot_doorl_canifis",
                    "loc.poh_hotspot_doorl_civitas",
                )
                .map { it.asRSCM(RSCMType.LOC) }
                .toSet()

        val STYLE_LEAVES: Map<Int, Pair<DoorLeaf, DoorLeaf>> =
            ConstructionHouseStyleRow.all()
                .filter { it.doorClosedL != null }
                .associate {
                    val left = DoorLeaf(it.doorClosedL!!, it.doorOpenL!!, clockwise = false)
                    val right = DoorLeaf(it.doorClosedR!!, it.doorOpenR!!, clockwise = true)
                    it.styleId to (left to right)
                }

        private val LEAVES: Map<Int, DoorLeaf> = buildMap {
            val dungeon =
                ConstructionDungeonDoorRow.all().flatMap {
                    listOf(
                        DoorLeaf(it.closedL, it.openL, clockwise = true),
                        DoorLeaf(it.closedR, it.openR, clockwise = false),
                    )
                }
            for (leaf in STYLE_LEAVES.values.flatMap { it.toList() } + dungeon) {
                put(leaf.closed.id, leaf)
                put(leaf.open.id, leaf)
            }
        }
    }
}
