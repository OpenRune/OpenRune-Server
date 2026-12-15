package org.rsmod.content.bosses.giantmole

import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.table.GiantMoleBurrowPointsRow
import org.rsmod.api.table.GiantMoleHillsRow
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.get
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

internal object GiantMoleRules {
    const val NPC_SIZE = 3
    const val BURROW_CHANCE = 4
    const val BURROW_DELAY_TICKS = 2

    val SPAWN = CoordGrid(1759, 5189)

    private var started = false
    private lateinit var moleHills: List<CoordGrid>
    private lateinit var burrowPoints: List<CoordGrid>
    private lateinit var openLights: Map<String, String>

    private const val LAIR_MIN_X = 1728
    private const val LAIR_MAX_X = 1791
    private const val LAIR_MIN_Z = 5120
    private const val LAIR_MAX_Z = 5247

    fun startup() {
        if (started) {
            return
        }
        moleHills = GiantMoleHillsRow.all().map { it.coords }
        burrowPoints = GiantMoleBurrowPointsRow.all().map { it.coords }
        openLights =
            NamedEnums.giant_mole_open_lights.backing.entries
                .associate { (lit, unlit) ->
                    val target = unlit ?: error("Missing unlit item for ${lit.internalName}")
                    lit.internalName to target.internalName
                }
        require(moleHills.isNotEmpty()) { "Missing giant mole hill locations" }
        require(burrowPoints.isNotEmpty()) { "Missing giant mole burrow points" }
        require(openLights.isNotEmpty()) { "Missing giant mole open light sources" }
        started = true
    }

    fun inMoleLair(coords: CoordGrid): Boolean =
        coords.level == 0 &&
            coords.x in LAIR_MIN_X..LAIR_MAX_X &&
            coords.z in LAIR_MIN_Z..LAIR_MAX_Z

    fun onMoleHill(coords: CoordGrid): Boolean {
        check(started) { "GiantMoleRules.startup() not called" }
        return coords.level == 0 && moleHills.any { it.chebyshevDistance(coords) <= 1 }
    }

    fun canBurrow(hitpoints: Int, maxHitpoints: Int): Boolean =
        hitpoints > maxHitpoints / 20 && hitpoints <= maxHitpoints / 2

    fun isMagicSplash(type: HitType, damage: Int): Boolean =
        type == HitType.Magic && damage == 0

    fun shouldRollBurrow(
        lastTick: Int,
        lastAttacker: Int,
        tick: Int,
        attacker: Int,
    ): Boolean = lastTick != tick || lastAttacker != attacker

    fun distance(origin: CoordGrid, size: Int, target: CoordGrid): Int {
        if (origin.level != target.level) {
            return Int.MAX_VALUE
        }
        return maxOf(
            (origin.x - target.x).coerceAtLeast(0),
            (target.x - origin.x - size + 1).coerceAtLeast(0),
            (origin.z - target.z).coerceAtLeast(0),
            (target.z - origin.z - size + 1).coerceAtLeast(0),
        )
    }

    fun withinMeleeRange(origin: CoordGrid, target: CoordGrid): Boolean =
        distance(origin, NPC_SIZE, target) <= 1

    fun isWalkable(collision: CollisionFlagMap, origin: CoordGrid, size: Int): Boolean {
        for (dx in 0 until size) {
            for (dz in 0 until size) {
                val tile = origin.translate(dx, dz)
                val flags = collision[tile]
                if (flags and (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) != 0) {
                    return false
                }
            }
        }
        return true
    }

    fun burrowCandidates(
        collision: CollisionFlagMap,
        current: CoordGrid,
        blocked: Collection<CoordGrid> = emptyList(),
    ): List<CoordGrid> {
        check(started) { "GiantMoleRules.startup() not called" }
        return burrowPoints.filter { candidate ->
            candidate != current &&
                isWalkable(collision, candidate, NPC_SIZE) &&
                blocked.none { it.chebyshevDistance(candidate) <= 2 }
        }
    }

    fun openLightTarget(lit: String): String? {
        check(started) { "GiantMoleRules.startup() not called" }
        return openLights[lit]
    }
}
