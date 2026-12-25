package org.rsmod.api.registry.region

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.controller.isSuccess
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.npc.isSuccess
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.game.entity.Controller
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.map.collision.add
import org.rsmod.game.map.collision.addLoc
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.game.region.Region
import org.rsmod.game.region.Region.Companion.INVALID_SLOT
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.game.region.util.RegionRotations
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.game.region.zone.RegionZoneCopyMap
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag
import org.rsmod.routefinder.util.Rotations

public class RegionRegistry
@Inject
constructor(
    private val smallRegions: RegionListSmall,
    private val largeRegions: RegionListLarge,
    private val worldEntityRegions: RegionListWorldEntity,
    private val normalLocReg: LocRegistryNormal,
    private val collision: CollisionFlagMap,
    private val locZones: LocZoneStorage,
    private val npcRegistry: NpcRegistry,
    private val conRegistry: ControllerRegistry,
    private val zoneActivity: ZonePlayerActivityBitSet,
) {
    init {
        workingAreaSmall.assertValidBounds(smallRegions.capacity)
        workingAreaLarge.assertValidBounds(largeRegions.capacity)
        workingAreaWorldEntity.assertValidBounds(worldEntityRegions.capacity)
    }

    private val zones: RegionZoneCopyMap = RegionZoneCopyMap()
    private val pinnedUids = HashSet<Int>()
    private var uid = 0

    public fun protect(uid: Int) {
        pinnedUids += uid
    }

    public fun unprotect(uid: Int) {
        pinnedUids -= uid
    }

    public fun registerSmall(): RegionRegistryResult.Add {
        val slot = smallRegions.nextFreeSlot() ?: return RegionRegistryResult.Add.NoAvailableSlot

        val squareLength = SMALL_REGION_SQUARE_LENGTH
        val southWest = workingAreaSmall.calculateCoord(slot)
        val northEast = southWest.translate(squareLength, squareLength)

        val uid = uid++

        val region = Region(southWest, northEast, uid, slot)
        smallRegions[slot] = region
        return RegionRegistryResult.Add.CreateSmall(region)
    }

    public fun registerLarge(): RegionRegistryResult.Add {
        val slot = largeRegions.nextFreeSlot() ?: return RegionRegistryResult.Add.NoAvailableSlot

        val squareLength = LARGE_REGION_SQUARE_LENGTH
        val southWest = workingAreaLarge.calculateCoord(slot)
        val northEast = southWest.translate(squareLength, squareLength)

        val uid = uid++

        val region = Region(southWest, northEast, uid, slot)
        largeRegions[slot] = region
        return RegionRegistryResult.Add.CreateLarge(region)
    }

    /**
     * World entity copies back player-owned boats. They are allocated from their own band and,
     * unlike small and large copies, are never swept by an inactivity pass; the owner of the boat
     * is responsible for calling [unregister].
     */
    public fun registerWorldEntity(): RegionRegistryResult.Add {
        val slot = worldEntityRegions.nextFreeSlot() ?: return RegionRegistryResult.Add.NoAvailableSlot

        val squareLength = WORLDENTITY_REGION_SQUARE_LENGTH
        val southWest = workingAreaWorldEntity.calculateCoord(slot)
        val northEast = southWest.translate(squareLength, squareLength)

        val uid = uid++

        val region = Region(southWest, northEast, uid, slot)
        worldEntityRegions[slot] = region
        return RegionRegistryResult.Add.CreateWorldEntity(region)
    }

    public fun unregister(region: Region): RegionRegistryResult.Delete =
        when (region.southWest) {
            in workingAreaWorldEntity -> unregisterWorldEntity(region)
            in workingAreaSmall -> unregisterSmall(region)
            in workingAreaLarge -> unregisterLarge(region)
            else -> error("Coords not associated with a region area: region=$region")
        }

    private fun unregisterWorldEntity(region: Region): RegionRegistryResult.Delete {
        if (region.slot == INVALID_SLOT) {
            return RegionRegistryResult.Delete.UnexpectedSlot
        }

        if (worldEntityRegions[region.slot] != region) {
            return RegionRegistryResult.Delete.ListSlotMismatch(worldEntityRegions[region.slot])
        }

        clearAllZones(region)
        worldEntityRegions.remove(region.slot)
        region.slot = INVALID_SLOT

        return RegionRegistryResult.Delete.RemoveWorldEntity
    }

    private fun unregisterSmall(region: Region): RegionRegistryResult.Delete {
        if (region.slot == INVALID_SLOT) {
            return RegionRegistryResult.Delete.UnexpectedSlot
        }

        if (smallRegions[region.slot] != region) {
            return RegionRegistryResult.Delete.ListSlotMismatch(smallRegions[region.slot])
        }

        clearAllZones(region)
        smallRegions.remove(region.slot)
        region.slot = INVALID_SLOT

        return RegionRegistryResult.Delete.RemoveSmall
    }

    private fun unregisterLarge(region: Region): RegionRegistryResult.Delete {
        if (region.slot == INVALID_SLOT) {
            return RegionRegistryResult.Delete.UnexpectedSlot
        }

        if (largeRegions[region.slot] != region) {
            return RegionRegistryResult.Delete.ListSlotMismatch(largeRegions[region.slot])
        }

        clearAllZones(region)
        largeRegions.remove(region.slot)
        region.slot = INVALID_SLOT

        return RegionRegistryResult.Delete.RemoveLarge
    }

    public fun removeInactiveSmallRegions() {
        val filtered = smallRegions.filter { it.uid !in pinnedUids && isEmpty(it) }
        for (region in filtered) {
            unregisterSmall(region)
        }
    }

    public fun removeInactiveLargeRegions() {
        val filtered = largeRegions.filter { it.uid !in pinnedUids && isEmpty(it) }
        for (region in filtered) {
            unregisterLarge(region)
        }
    }

    public fun isEmpty(region: Region): Boolean {
        return !zoneActivity.isAnyLevelFlagged(region.southWestZone, region.northEastZone)
    }

    public fun isValid(regionSlot: Int, regionUid: Int): Boolean {
        val validSmallRegion = smallRegions[regionSlot]?.uid == regionUid
        if (validSmallRegion) {
            return true
        }
        val validLargeRegion = largeRegions[regionSlot]?.uid == regionUid
        if (validLargeRegion) {
            return true
        }
        val validWorldEntityRegion = worldEntityRegions[regionSlot]?.uid == regionUid
        return validWorldEntityRegion
    }

    public operator fun get(coords: CoordGrid): Region? {
        if (coords in workingAreaWorldEntity) {
            val slot = workingAreaWorldEntity.calculateSlot(coords)
            return worldEntityRegions[slot]
        }

        if (coords in workingAreaSmall) {
            val slot = workingAreaSmall.calculateSlot(coords)
            return smallRegions[slot]
        }

        if (coords in workingAreaLarge) {
            val slot = workingAreaLarge.calculateSlot(coords)
            return largeRegions[slot]
        }

        return null
    }

    public operator fun get(zone: ZoneKey): RegionZoneCopy = zones[zone]

    /**
     * Constructs a [region] by registering and initializing its zones based on [copyZones].
     *
     * This function performs the following steps:
     * - Registers all valid zones within the region using [registerZones].
     * - Clears any collision flags from **unoccupied zones** within the region using
     *   [clearNullRegionZones].
     * - Removes any **bordering zones** that were allocated but are not part of the region's usable
     *   area using [clearNullBorderZones].
     */
    public fun build(region: Region, copyZones: RegionZoneCopyMap) {
        registerZones(region, copyZones)
        clearNullRegionZones(region)
        clearNullBorderZones(region)
    }

    private fun registerZones(region: Region, copyZones: RegionZoneCopyMap) {
        val regionZones = region.toZoneList()
        for (regionZone in regionZones) {
            val copyZone = copyZones[regionZone]
            if (copyZone == RegionZoneCopy.NULL) {
                continue
            }
            registerZone(region, regionZone, copyZone)
        }
    }

    public fun registerZone(region: Region, regionZone: ZoneKey, copyZone: RegionZoneCopy) {
        require(copyZone != RegionZoneCopy.NULL) { "`copyZone` cannot be null." }
        check(regionZone !in zones) { "Region zone is already occupied: ${zones[regionZone]}" }

        val regionBase = regionZone.toCoords()
        val normalZone = copyZone.normalZone()
        val normalBase = normalZone.toCoords()

        if (region.terrainOnly) {
            collision.allocateIfAbsent(regionBase.x, regionBase.z, regionBase.level)
            zones[regionZone] = copyZone
            region.registerZone(copyZone, regionZone)
            return
        }

        val rotation = copyZone.rotation

        // Allocate collision flags for the region zone if the normal zone collision flags have
        // been allocated. This ensures factors like underlays, which are not kept in memory,
        // are still accounted for. Without this, a zone that only has underlays (which is still
        // a valid zone) would not allocate collision for the region zone, even though it should.
        if (collision.isZoneValid(normalZone)) {
            collision.allocateIfAbsent(regionBase.x, regionBase.z, regionBase.level)
        }

        // Some collision flags are embedded in the map files within the cache, rather than being
        // applied by spawned locs from the loc files.
        //
        // These map-file-based collision flags must be accounted for separately when building the
        // region. To do this, we iterate through the zone's coordinates, extract only the relevant
        // collision flags, and apply them to the corresponding translated region coordinates.
        for (x in 0 until ZoneGrid.LENGTH) {
            for (z in 0 until ZoneGrid.LENGTH) {
                val coordX = normalBase.x + x
                val coordZ = normalBase.z + z
                val coordLevel = normalBase.level

                val fullFlags = collision[coordX, coordZ, coordLevel]
                val extractedFlags = fullFlags and (CollisionFlag.ROOF or CollisionFlag.BLOCK_WALK)

                if (extractedFlags == 0) {
                    continue
                }

                val normalGrid = ZoneGrid(x, z, coordLevel)
                val translation = RegionRotations.translateCoords(rotation, normalGrid)
                val regionCoords = regionBase.translate(translation)

                collision.add(regionCoords, extractedFlags)
            }
        }

        // Copy and apply the respective collision flags based on the currently found locs within
        // the normal zone.
        val normalLocs = normalLocReg.findAll(normalZone)
        for (normalLoc in normalLocs) {
            val locType = ServerCacheManager.getObject(normalLoc.id)!!

            val width = Rotations.rotate(normalLoc.angleId, locType.width, locType.length)
            val length = Rotations.rotate(normalLoc.angleId, locType.length, locType.width)

            val normalGrid = ZoneGrid.from(normalLoc.coords)
            val translation = RegionRotations.translateLoc(rotation, normalGrid, width, length)

            val regionAngle = (normalLoc.angleId + rotation) and LocEntity.ANGLE_BIT_MASK
            val regionEntity = normalLoc.entity.copy(angle = regionAngle)
            val regionCoords = regionBase.translate(translation)
            val regionLoc = normalLoc.copy(coords = regionCoords, entity = regionEntity)

            collision.addLoc(regionLoc, locType)

            // Some locs may be translated **out** of the expected region zone given the right
            // combination of their dimensions, angle, and region rotation. Normally, our region
            // implementation looks up the "untranslated" normal loc based on the region zone it is
            // currently in. However, in these cases, the translated loc now belongs to a different
            // zone, which breaks this lookup.
            //
            // To fix this, we detect when a loc moves **out of its expected zone bounds** (e.g.,
            // its translation moves it outside the region zone). When this happens, we store the
            // loc's **original normal coordinates** alongside its **new region coordinates** so
            // that future lookups still resolve correctly.
            val shiftedZones = translation.x < 0 || translation.z < 0
            if (shiftedZones) {
                // We store these "remapped" loc coordinates within `region` rather than in this
                // registry class to simplify cleanup when a region is deleted. If we stored them
                // globally in this registry, we would need an additional mechanism to track which
                // remapped locs belong to which region - either via an explicit mapping or by
                // iterating through all of them on region deletion.
                region.remapLocCoords(regionLoc.coords, normalLoc.coords)
            }
        }

        zones[regionZone] = copyZone

        // Trigger the region's zone registration.
        region.registerZone(copyZone, regionZone)
    }

    /**
     * Removes any collision flags from empty zones in [region].
     *
     * This includes any zones that have not been registered through [registerZone] or have a value
     * of [RegionZoneCopy.NULL] in the [zones] map.
     *
     * This function runs for all four levels (0-3) to ensure consistency across all levels.
     *
     * @see [CollisionFlagMap.deallocateIfPresent]
     */
    public fun clearNullRegionZones(region: Region) {
        clearNullRegionZones(region, level = 0)
        clearNullRegionZones(region, level = 1)
        clearNullRegionZones(region, level = 2)
        clearNullRegionZones(region, level = 3)
    }

    /**
     * Removes any collision flags from empty zones in [region] at the specified [level].
     *
     * This includes any zones that have not been registered through [registerZone] or have a value
     * of [RegionZoneCopy.NULL] in the [zones] map.
     *
     * Unlike [clearNullRegionZones], which operates on all four levels (0-3), this function only
     * clears zones at the given [level].
     *
     * @see [CollisionFlagMap.deallocateIfPresent]
     */
    public fun clearNullRegionZones(region: Region, level: Int) {
        val southWest = region.southWest
        val zoneLength = (region.northEast.x - southWest.x) / ZoneGrid.LENGTH
        for (x in 0 until zoneLength) {
            for (z in 0 until zoneLength) {
                val coordX = southWest.x + (x * ZoneGrid.LENGTH)
                val coordZ = southWest.z + (z * ZoneGrid.LENGTH)

                val zone = ZoneKey.fromAbsolute(coordX, coordZ, level)
                if (zone in zones) {
                    continue
                }

                collision.deallocateIfPresent(coordX, coordZ, level)
            }
        }
    }

    /**
     * Removes any collision flags from **bordering zones** around [region] that were allocated but
     * are not part of the region's usable area.
     *
     * These "buffer zones" exist adjacent to the region and may have been allocated due to region
     * rotation transformations. This function ensures they do not retain unnecessary collision
     * flags.
     *
     * This function runs for all four levels (0-3) to ensure consistency across all levels.
     *
     * @see [CollisionFlagMap.deallocateIfPresent]
     */
    public fun clearNullBorderZones(region: Region) {
        clearNullBorderZones(region, level = 0)
        clearNullBorderZones(region, level = 1)
        clearNullBorderZones(region, level = 2)
        clearNullBorderZones(region, level = 3)
    }

    /**
     * Removes any collision flags from **bordering zones** around [region] at the specified [level]
     * that were allocated but are not part of the region's usable area.
     *
     * These "buffer zones" exist adjacent to the region and may have been allocated due to region
     * rotation transformations. This function ensures they do not retain unnecessary collision
     * flags.
     *
     * Unlike [clearNullBorderZones], which operates on all four levels (0-3), this function only
     * clears zones at the given [level].
     *
     * @see [CollisionFlagMap.deallocateIfPresent]
     */
    public fun clearNullBorderZones(region: Region, level: Int) {
        val southWest = region.southWest
        val zoneLength = (region.northEast.x - southWest.x) / ZoneGrid.LENGTH

        for (x in 0 until zoneLength) {
            val coordX = southWest.x + (x * ZoneGrid.LENGTH)
            val coordZ = southWest.z - ZoneGrid.LENGTH
            collision.deallocateIfPresent(coordX, coordZ, level)
        }

        for (x in 0 until zoneLength) {
            val coordX = southWest.x + (x * ZoneGrid.LENGTH)
            val coordZ = southWest.z + (zoneLength * ZoneGrid.LENGTH)
            collision.deallocateIfPresent(coordX, coordZ, level)
        }

        for (z in 0 until zoneLength) {
            val coordX = southWest.x - ZoneGrid.LENGTH
            val coordZ = southWest.z + (z * ZoneGrid.LENGTH)
            collision.deallocateIfPresent(coordX, coordZ, level)
        }

        for (z in 0 until zoneLength) {
            val coordX = southWest.x + (zoneLength * ZoneGrid.LENGTH)
            val coordZ = southWest.z + (z * ZoneGrid.LENGTH)
            collision.deallocateIfPresent(coordX, coordZ, level)
        }
    }

    private fun clearAllZones(region: Region) {
        val regionZones = region.toZoneList()
        for (zone in regionZones) {
            val removed = zones.remove(zone)
            if (!removed) {
                continue
            }

            // No need to manually iterate over spawned locs; `clearZone(zone)` simply removes the
            // entire zone key from the global `spawnedLocs` map. Any scheduled `LocRepository.add`
            // or `LocRepository.del` operations automatically become stale, as `LocRepository`
            // handles validation for locs in deleted regions.
            locZones.spawnedLocs.clearZone(zone)

            val controllers = conRegistry.findAll(zone).toList()
            for (controller in controllers) {
                deleteCon(controller)
            }

            val npcs = npcRegistry.findAll(zone).toList()
            for (npc in npcs) {
                deleteNpc(npc)
            }

            val coords = zone.toCoords()
            collision.deallocateIfPresent(coords.x, coords.z, coords.level)
        }

        region.clear()
    }

    private fun deleteNpc(npc: Npc) {
        // Pets can be left behind in regions for at least 1 cycle before they process and are able
        // to discern that they have to teleport.
        // Note: We may want to teleport the pet to a "secure" location. By simply returning here,
        // we allow them to stay in a zone that will soon be "invalidated." While this should not
        // cause issues currently, it's worth noting in case future systems enforce stricter
        // validation for npcs in invalid zones.
        if (npc.type.isFollower) {
            return
        }
        val delete = npcRegistry.del(npc)

        // This should _never_ happen (famous last words), but if a npc cannot be deleted, it's
        // best to inform the server rather than silently failing. This could be changed to an
        // assert if needed, but I personally advise keeping it as-is.
        check(delete.isSuccess()) { "Could not delete npc: $npc (result=$delete)" }
    }

    private fun deleteCon(controller: Controller) {
        val delete = conRegistry.del(controller)

        // Similar to `deleteNpc`, this failure should not occur. While it could be suppressed,
        // it's best to report the error to ensure the server remains aware of unexpected issues.
        check(delete.isSuccess()) { "Could not delete controller: $controller (result=$delete)" }
    }

    /**
     * Converts a coordinate in a region to its corresponding coordinate in the copied normal zone.
     *
     * If the provided [regionCoords] does not belong to a valid region zone, [CoordGrid.NULL] is
     * returned.
     *
     * The mapping accounts for both the region's origin offset and any rotation applied to the
     * copy.
     *
     * @param regionCoords the absolute coordinate within the copied region space.
     * @return the equivalent coordinate in the normal zone, or [CoordGrid.NULL] if the region is
     *   not a valid copy.
     */
    public fun normalizeCoords(regionCoords: CoordGrid): CoordGrid {
        val key = ZoneKey.from(regionCoords)
        val zone = zones[key]
        if (zone == RegionZoneCopy.NULL) {
            return CoordGrid.NULL
        }
        val regionBase = key.toCoords()
        val regionDelta = regionCoords - regionBase

        val normalBase = zone.normalZone().toCoords()
        val normalCoords = normalBase + regionDelta

        if (zone.rotation == 0) {
            return normalCoords
        }

        val regionGrid = ZoneGrid.from(regionCoords)
        val translation = RegionRotations.translateCoords(zone.inverseRotation, regionGrid)
        return normalBase.translate(translation)
    }

    public data class WorkingArea(
        val horizontalRegionCap: Int,
        val verticalRegionCap: Int,
        val regionSquareLength: Int,
        val startCoordX: Int,
        val startCoordZ: Int,
        val maxCoordZ: Int,
        val maxCoordX: Int,
        val padding: Int = PADDING_SQUARES,
    ) {
        private val workingRegionLength: Int
            get() = padding + regionSquareLength + padding

        // `maxCoord` is the exclusive edge of the band, matching how a region's `northEast` is the
        // exclusive corner of its square. Using an inclusive range here would make a band contain
        // the first coord of the band that follows it.
        public operator fun contains(coords: CoordGrid): Boolean =
            coords.x in startCoordX until maxCoordX && coords.z in startCoordZ until maxCoordZ

        public fun calculateSlot(coords: CoordGrid): Int {
            require(coords in this) {
                "`coords` is not within the working area: $coords (workingArea=$this)"
            }
            val relativeX = coords.x - startCoordX
            val relativeZ = coords.z - startCoordZ
            val regionX = relativeX / workingRegionLength
            val regionZ = relativeZ / workingRegionLength
            return (regionZ * horizontalRegionCap) + regionX
        }

        public fun calculateCoord(slot: Int): CoordGrid {
            val regionX = slot % horizontalRegionCap
            val regionZ = slot / horizontalRegionCap
            val coordX = startCoordX + (regionX * workingRegionLength) + padding
            val coordZ = startCoordZ + (regionZ * workingRegionLength) + padding
            val coord = CoordGrid(coordX, coordZ)
            check(coord in this) { "Unexpected coord result: slot=$slot, coord=$coord" }
            return coord
        }

        public fun assertValidBounds(regionCapacity: Int) {
            // The trailing padding of the final region runs up to the band edge, so it is not
            // counted here; the usable area ends with the last region's own square.
            val endX = startCoordX + (horizontalRegionCap * workingRegionLength) - padding
            check(endX <= maxCoordX) {
                "Working area cannot hold $horizontalRegionCap horizontal " +
                    "regions as it goes out of expected bounds. " +
                    "(maxCoordX=$maxCoordX, workingAreaEndX=$endX)"
            }

            val endZ = startCoordZ + (verticalRegionCap * workingRegionLength) - padding
            check(endZ <= maxCoordZ) {
                "Working area cannot hold $verticalRegionCap vertical " +
                    "regions as it goes out of expected bounds. " +
                    "(maxCoordZ=$maxCoordZ, workingAreaEndZ=$endZ)"
            }

            val totalRegions = horizontalRegionCap * verticalRegionCap
            check(totalRegions <= regionCapacity) {
                "Working area cannot hold $totalRegions as it goes " +
                    "beyond expected list capacity. (capacity=$regionCapacity)"
            }
        }
    }

    public companion object {
        public const val PADDING_SQUARES: Int = 32

        public const val PADDING_BETWEEN_INSTANCES: Int = PADDING_SQUARES * 2

        public const val INSTANCE_MIN_X: Int = 6400

        /**
         * Instanced space is divided into vertical bands by `x`, each spanning the full `z` axis.
         * Large copies occupy the first band, small copies the second, and world entity copies the
         * third.
         */
        public const val LARGE_MIN_X: Int = INSTANCE_MIN_X

        public const val SMALL_MIN_X: Int = 10240

        public const val WORLDENTITY_MIN_X: Int = 14080

        public const val MAX_CONCURRENT_SMALL_REGIONS: Int = 1700
        public const val MAX_CONCURRENT_LARGE_REGIONS: Int = 420
        public const val MAX_CONCURRENT_WORLDENTITY_REGIONS: Int = 9216

        public const val START_COORD_Z: Int = PADDING_SQUARES

        public const val SMALL_REGION_SQUARE_LENGTH: Int = 128
        public const val LARGE_REGION_SQUARE_LENGTH: Int = 320
        public const val WORLDENTITY_REGION_SQUARE_LENGTH: Int = 64

        public val workingAreaLarge: WorkingArea =
            WorkingArea(
                horizontalRegionCap = 10,
                verticalRegionCap = 42,
                regionSquareLength = LARGE_REGION_SQUARE_LENGTH,
                startCoordX = LARGE_MIN_X + PADDING_SQUARES,
                startCoordZ = START_COORD_Z,
                maxCoordX = SMALL_MIN_X,
                maxCoordZ = CoordGrid.MAP_LENGTH,
            )

        public val workingAreaSmall: WorkingArea =
            WorkingArea(
                horizontalRegionCap = 20,
                verticalRegionCap = 85,
                regionSquareLength = SMALL_REGION_SQUARE_LENGTH,
                startCoordX = SMALL_MIN_X + PADDING_SQUARES,
                startCoordZ = START_COORD_Z,
                maxCoordX = WORLDENTITY_MIN_X,
                maxCoordZ = CoordGrid.MAP_LENGTH,
            )

        /** Unlike the other bands, world entity copies are packed with no padding between them. */
        public val workingAreaWorldEntity: WorkingArea =
            WorkingArea(
                horizontalRegionCap = 36,
                verticalRegionCap = 256,
                regionSquareLength = WORLDENTITY_REGION_SQUARE_LENGTH,
                startCoordX = WORLDENTITY_MIN_X,
                startCoordZ = 0,
                maxCoordX = CoordGrid.MAP_WIDTH,
                maxCoordZ = CoordGrid.MAP_LENGTH,
                padding = 0,
            )

        public fun inWorkingArea(coords: CoordGrid): Boolean = coords.x >= INSTANCE_MIN_X

        public fun inWorkingArea(key: ZoneKey): Boolean = key.x * ZoneGrid.LENGTH >= INSTANCE_MIN_X
    }
}
