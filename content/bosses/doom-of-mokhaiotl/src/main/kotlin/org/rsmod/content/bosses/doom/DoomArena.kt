package org.rsmod.content.bosses.doom

import org.rsmod.api.bosses.dsl.area
import org.rsmod.api.bosses.dsl.spawnTile
import org.rsmod.api.bosses.spec.Area
import org.rsmod.map.CoordGrid

internal object DoomArena {
    private const val ENTRY_REGION = 5269
    private const val MID_REGION = 13668
    private const val DEEP_REGION = 14180
    private const val MID_FROM_LEVEL = 2
    // UNVERIFIED: the region past delve 9; the deep one is kept.
    private const val DEEP_FROM_LEVEL = 6

    val REGIONS = listOf(ENTRY_REGION, MID_REGION, DEEP_REGION)

    val BOSS_SPAWN = CoordGrid(1309, 9571, 0)
    val LANDING = CoordGrid(1311, 9559, 0)

    fun region(level: Int): Int =
        when {
            level >= DEEP_FROM_LEVEL -> DEEP_REGION
            level >= MID_FROM_LEVEL -> MID_REGION
            else -> ENTRY_REGION
        }

    private fun inRegion(region: Int, localX: Int, localZ: Int): CoordGrid =
        CoordGrid((region shr 8) * REGION_LENGTH + localX, (region and 0xFF) * REGION_LENGTH + localZ, 0)

    fun bossSpawn(level: Int): CoordGrid = inRegion(region(level), BOSS_SPAWN.lx, BOSS_SPAWN.lz)

    fun landing(level: Int): CoordGrid =
        if (region(level) == ENTRY_REGION) LANDING
        else inRegion(region(level), BOSS_SPAWN.lx + DEEP_LANDING_DX, BOSS_SPAWN.lz + DEEP_LANDING_DZ)

    private const val REGION_LENGTH = 64
    // UNVERIFIED: the landing column from delve 2 on (seen 0, 2 and 4 tiles east of the boss).
    private const val DEEP_LANDING_DX = 2
    private const val DEEP_LANDING_DZ = -5
    val GAP = CoordGrid(1310, 9557, 0)
    val LOBBY = CoordGrid(1311, 9551, 0)

    const val FLOOR_MIN_X = -10
    const val FLOOR_MAX_X = 14
    const val FLOOR_MIN_Z = -12
    const val FLOOR_MAX_Z = 14

    val ATTACK_RANGE = maxOf(FLOOR_MAX_X - FLOOR_MIN_X, FLOOR_MAX_Z - FLOOR_MIN_Z)

    val AREA: Area = area(spawnTile(FLOOR_MIN_X, FLOOR_MIN_Z), spawnTile(FLOOR_MAX_X, FLOOR_MAX_Z))

    fun onFloor(bossSpawn: CoordGrid, tile: CoordGrid): Boolean =
        tile.level == bossSpawn.level &&
            tile.x - bossSpawn.x in FLOOR_MIN_X..FLOOR_MAX_X &&
            tile.z - bossSpawn.z in FLOOR_MIN_Z..FLOOR_MAX_Z
}
