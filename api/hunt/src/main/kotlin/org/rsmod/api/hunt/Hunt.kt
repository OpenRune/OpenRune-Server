package org.rsmod.api.hunt

import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.route.RayCastValidator
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey

public class Hunt
@Inject
constructor(
    private val validator: RayCastValidator,
    private val playerRegistry: PlayerRegistry,
    private val npcRegistry: NpcRegistry,
    private val objRegistry: ObjRegistry,
    private val locRegistry: LocRegistry,
) {
    public fun findPlayers(center: CoordGrid, maxDistance: Int, vis: HuntVis): Sequence<Player> =
        findInZones(center, maxDistance, playerRegistry::findAll) {
            !it.isInvisible && inHuntRange(center, it.coords, maxDistance, vis)
        }

    public fun findLocs(center: CoordGrid, maxDistance: Int, vis: HuntVis): Sequence<LocInfo> =
        findInZones(center, maxDistance, locRegistry::findAll) {
            inHuntRange(center, it.coords, maxDistance, vis)
        }

    public fun findNpcs(center: CoordGrid, maxDistance: Int, vis: HuntVis): Sequence<Npc> =
        findInZones(center, maxDistance, npcRegistry::findAll) {
            !it.isInvisible && inHuntRange(center, it.coords, maxDistance, vis)
        }

    public fun findObjs(center: CoordGrid, maxDistance: Int, vis: HuntVis): Sequence<Obj> =
        findInZones(center, maxDistance, objRegistry::findAll) {
            inHuntRange(center, it.coords, maxDistance, vis)
        }

    private inline fun <T> findInZones(
        center: CoordGrid,
        maxDistance: Int,
        crossinline findAll: (ZoneKey) -> Sequence<T>,
        crossinline include: (T) -> Boolean,
    ): Sequence<T> = sequence {
        val (centerX, centerZ, level) = ZoneKey.from(center)
        val zoneDistance = (maxDistance + ZONE_LENGTH_EXCLUSIVE) / ZoneGrid.LENGTH
        val minX = (centerX - zoneDistance).coerceAtLeast(0)
        val maxX = (centerX + zoneDistance).coerceAtMost(ZoneKey.X_BIT_MASK)
        val minZ = (centerZ - zoneDistance).coerceAtLeast(0)
        val maxZ = (centerZ + zoneDistance).coerceAtMost(ZoneKey.Z_BIT_MASK)
        for (x in maxX downTo minX) {
            for (z in maxZ downTo minZ) {
                for (candidate in findAll(ZoneKey(x, z, level))) {
                    if (include(candidate)) {
                        yield(candidate)
                    }
                }
            }
        }
    }

    private fun inHuntRange(
        source: CoordGrid,
        target: CoordGrid,
        maxDistance: Int,
        vis: HuntVis,
    ): Boolean {
        val distance = source.chebyshevDistance(target)
        if (distance > maxDistance) {
            return false
        }
        return when (vis) {
            HuntVis.Off -> true
            HuntVis.LineOfSight -> validator.hasLineOfSight(source, target)
            HuntVis.LineOfWalk -> validator.hasLineOfWalk(source, target)
        }
    }

    private companion object {
        private const val ZONE_LENGTH_EXCLUSIVE = ZoneGrid.LENGTH - 1
    }
}
