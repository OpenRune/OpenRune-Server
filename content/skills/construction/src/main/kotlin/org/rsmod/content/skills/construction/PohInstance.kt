package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.api.table.construction.ConstructionHouseStyleRow
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.content.skills.construction.servants.ServantNpc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Singleton
class PohInstance
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val locRepo: LocRepository,
    private val regionRegistry: RegionRegistry,
    private val servantNpc: ServantNpc,
) {
    private val logger = InlineLogger()
    private val sessionsByOwner = ConcurrentHashMap<Int, HouseSession>()
    private val sessionByOccupant = ConcurrentHashMap<Int, HouseSession>()
    private val leaveListeners = mutableListOf<(Player) -> Unit>()
    private val enterListeners = mutableListOf<(Player) -> Unit>()

    fun addLeaveListener(listener: (Player) -> Unit) {
        leaveListeners.add(listener)
    }

    fun addEnterListener(listener: (Player) -> Unit) {
        enterListeners.add(listener)
    }

    val Player.pohRegion: Region?
        get() = sessionByOccupant[slotId]?.region

    fun sessionOf(player: Player): HouseSession? = sessionByOccupant[player.slotId]

    fun hostSession(ownerSlot: Int): HouseSession? = sessionsByOwner[ownerSlot]

    private fun addOccupant(session: HouseSession, player: Player) {
        session.occupants.add(player.slotId)
        sessionByOccupant[player.slotId] = session
        enterListeners.forEach { it(player) }
    }

    private fun removeOccupant(player: Player) {
        val session = sessionByOccupant[player.slotId] ?: return
        leaveListeners.forEach { it(player) }
        sessionByOccupant.remove(player.slotId)
        session.occupants.remove(player.slotId)
        if (session.occupants.isEmpty()) {
            release(session.region)
            sessionsByOwner.remove(session.ownerSlot)
        }
    }

    private fun release(region: Region) {
        regionRepo.unprotect(region)
        regionRegistry.unregister(region)
    }

    fun isInHouse(player: Player): Boolean {
        val region = sessionByOccupant[player.slotId]?.region ?: return false
        return region.contains(player.coords)
    }

    private fun cellZone(region: Region, level: Int, cellX: Int, cellZ: Int): ZoneKey =
        ZoneKey.fromAbsolute(
            region.southWest.x + (cellX + REGION_OFFSET) * 8,
            region.southWest.z + (cellZ + REGION_OFFSET) * 8,
            pohLevelToRegionLevel(level),
        )

    /** The room of [owner]'s own house that [coords] stand in. */
    fun roomAt(owner: Player, coords: CoordGrid): PlacedRoom? {
        val region = hostSession(owner.slotId)?.region ?: return null
        val cellX = (coords.x - region.southWest.x) / 8 - REGION_OFFSET
        val cellZ = (coords.z - region.southWest.z) / 8 - REGION_OFFSET
        if (cellX !in 0 until GRID_SIZE || cellZ !in 0 until GRID_SIZE) return null
        val packed = getRoom(owner, cellX, cellZ, coords.level)
        val row = PohDefinitions.roomsByRoomType[packed shr 2]
        if (packed == 0 || row == null) return null
        return PlacedRoom(row, ZoneKey.from(coords), coords.level, cellX, cellZ, packed and 3)
    }

    fun cellZoneOf(owner: Player, level: Int, cellX: Int, cellZ: Int): ZoneKey? =
        hostSession(owner.slotId)?.region?.let { cellZone(it, level, cellX, cellZ) }

    private fun Region.contains(coords: CoordGrid): Boolean =
        coords.x in southWest.x..northEast.x && coords.z in southWest.z..northEast.z

    private fun healLegacyHouseVars(player: Player) {
        with(PohVars) {
            if (player.pohHouseStyle !in styleRows.keys) player.pohHouseStyle = STARTER_STYLE
            if (player.pohHouseLocation <= 0) player.pohHouseLocation = STARTER_LOCATION
        }
    }

    fun houseStyle(player: Player): Int =
        with(PohVars) { player.pohHouseStyle }.takeIf { it in styleRows.keys } ?: STARTER_STYLE

    fun houseLocation(player: Player): Int =
        with(PohVars) { player.pohHouseLocation }.takeIf { it > 0 } ?: STARTER_LOCATION

    fun clearRegion(player: Player) {
        removeOccupant(player)
    }

    suspend fun ProtectedAccess.enterHouse(buildingMode: Boolean = false) {
        pohBuildingMode = buildingMode

        if (!hasAnyRoom(player)) {
            mes("You don't own a house. Speak to an estate agent to purchase one.")
            return
        }

        rememberEntryCoord()
        healLegacyHouseVars(player)

        val existing = sessionsByOwner[player.slotId]
        if (existing != null && existing.occupants.any { it != player.slotId }) {
            pohBuildingMode = false
            addOccupant(existing, player)
            val spawn = houseSpawnCoords(player, existing.region)
            playHouseEntry(houseStyle(player))
            telejump(spawn)
            rebuildAppearance()
            servantNpc.checkReturn(player)
            servantNpc.spawnServant(player, spawn.translate(1, 0))
            finishHouseEntry()
            return
        }

        val styleId = houseStyle(player)
        val (styleBaseZoneX, styleLevel) = styleZoneInfo(styleId)
        val landSourceZone = ZoneKey(styleBaseZoneX + 1, POH_TEMPLATE_BASE_ZONE_Z, styleLevel)
        val basementSourceZone = ZoneKey(styleBaseZoneX + 3, POH_TEMPLATE_BASE_ZONE_Z, styleLevel)
        val blankSourceZone = ZoneKey(styleBaseZoneX + 4, POH_TEMPLATE_BASE_ZONE_Z + 1, styleLevel)
        val occupiedByLevel = Array(3) { mutableSetOf<Long>() }
        val activeLevels = mutableSetOf<Int>()
        val indoorGroundCells = mutableSetOf<Long>()

        val template = RegionTemplate.create {
            forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
                val roomRow = PohDefinitions.roomsByRoomType[roomType] ?: return@forEachRoom
                if (roomRow.sourceOffset.size < 2) return@forEachRoom

                val zoneX = styleBaseZoneX + (roomRow.sourceOffset[0] / 8)
                val zoneZ = POH_TEMPLATE_BASE_ZONE_Z + (roomRow.sourceOffset[1] / 8)
                val sourceZone = ZoneKey(zoneX, zoneZ, styleLevel)
                val regionLevel = pohLevelToRegionLevel(level)

                this[cellX + REGION_OFFSET, cellZ + REGION_OFFSET, regionLevel] =
                    RegionZoneCopy(sourceZone, rotation = rotation, flag = null)
                occupiedByLevel[regionLevel].add((cellX + REGION_OFFSET).toLong() shl 32 or (cellZ + REGION_OFFSET).toLong())
                activeLevels.add(regionLevel)

                if (level == 1 && roomRow.hasRoof != null && roomRow.hasRoof != 0) {
                    indoorGroundCells.add(cellX.toLong() shl 32 or cellZ.toLong())
                }
            }

            val groundOccupied = occupiedByLevel[GROUND_REGION_LEVEL]
            for (cellX in 0 until GRID_SIZE) {
                for (cellZ in 0 until GRID_SIZE) {
                    val ox = cellX + REGION_OFFSET
                    val oz = cellZ + REGION_OFFSET
                    if (groundOccupied.contains(ox.toLong() shl 32 or oz.toLong())) continue
                    this[ox, oz, GROUND_REGION_LEVEL] =
                        RegionZoneCopy(landSourceZone, rotation = 0, flag = null)
                }
            }

            val basementOccupied = occupiedByLevel[0]
            if (basementOccupied.isNotEmpty()) {
                for (cellX in 0 until GRID_SIZE) {
                    for (cellZ in 0 until GRID_SIZE) {
                        val ox = cellX + REGION_OFFSET
                        val oz = cellZ + REGION_OFFSET
                        if (basementOccupied.contains(ox.toLong() shl 32 or oz.toLong())) continue
                        if (buildingMode) {
                            this[ox, oz, 0] = RegionZoneCopy(blankSourceZone, rotation = 0, flag = null)
                        } else {
                            this[ox, oz, 0] = RegionZoneCopy(basementSourceZone, rotation = 0, flag = null)
                        }
                    }
                }
            }

            val upperOccupied = occupiedByLevel[2]
            if (upperOccupied.isNotEmpty() || indoorGroundCells.isNotEmpty()) {
                for (cellX in 0 until GRID_SIZE) {
                    for (cellZ in 0 until GRID_SIZE) {
                        val ox = cellX + REGION_OFFSET
                        val oz = cellZ + REGION_OFFSET
                        if (upperOccupied.contains(ox.toLong() shl 32 or oz.toLong())) continue

                        val cellKey = cellX.toLong() shl 32 or cellZ.toLong()
                        if (!buildingMode && cellKey in indoorGroundCells) {
                            val roofZone = getRoofZone(player, styleBaseZoneX, styleLevel, cellX, cellZ)
                            this[ox, oz, 2] = RegionZoneCopy(roofZone.first, rotation = roofZone.second, flag = null)
                        } else if (upperOccupied.isNotEmpty()) {
                            this[ox, oz, 2] = RegionZoneCopy(blankSourceZone, rotation = 0, flag = null)
                        }
                    }
                }
            }
        }

        val region = regionRepo.add(template)
        if (region == null) {
            mes("Could not create house instance. Try again in a few seconds.")
            return
        }
        regionRepo.protect(region)

        val oldSession = sessionsByOwner.remove(player.slotId)
        val oldRegion = oldSession?.region
        if (oldSession != null) {
            oldSession.occupants.forEach { sessionByOccupant.remove(it) }
            release(oldSession.region)
        }
        val session = HouseSession(player.slotId, player.displayName, region, mutableSetOf())
        sessionsByOwner[player.slotId] = session
        addOccupant(session, player)

        val garden = arrivalGarden(player)
        val gardenCellX = garden?.cellX ?: GRID_CENTER
        val gardenCellZ = garden?.cellZ ?: GRID_CENTER

        if (garden != null && !garden.hasExitPortal) {
            placeExitPortal(region, garden.level, garden.cellX, garden.cellZ)
        }

        restoreSavedFurniture(player, region)
        replaceWindowPlaceholders(player, region)
        if (!buildingMode) {
            spawnDoorsAtConnectedEdges(player, region)
            despawnAllDoorMarkers(player, region)
            despawnHotspotMarkers(player, region)
        }

        val keepPosition = oldRegion != null && oldRegion.contains(player.coords)
        val spawnCoords = if (keepPosition && oldRegion != null) {
            val relX = player.coords.x - oldRegion.southWest.x
            val relZ = player.coords.z - oldRegion.southWest.z
            val relLevel = player.coords.level
            CoordGrid(region.southWest.x + relX, region.southWest.z + relZ, relLevel)
        } else {
            val spawnZone = ZoneKey.fromAbsolute(
                region.southWest.x + (gardenCellX + REGION_OFFSET) * 8,
                region.southWest.z + (gardenCellZ + REGION_OFFSET) * 8,
                GROUND_REGION_LEVEL,
            )
            CoordGrid(spawnZone.x * 8 + 3, spawnZone.z * 8 + 3, GROUND_REGION_LEVEL)
        }

        playHouseEntry(styleId)
        telejump(spawnCoords)
        rebuildAppearance()
        servantNpc.checkReturn(player)
        servantNpc.spawnServant(player, spawnCoords.translate(1, 0))
        finishHouseEntry()
    }

    private fun ProtectedAccess.playHouseEntry(styleId: Int) {
        soundSynth(ENTRY_SOUND)
        ifOpenFullOverlay("interface.poh_loading")
        Cinematic.setMinimapState(player, MinimapState.MinimapHidden)
        midiSong(SILENCE_MIDI)
        styleJingle(styleId)?.let { midiJingle(it) }
    }

    private suspend fun ProtectedAccess.finishHouseEntry() {
        delay(LOADING_OVERLAY_TICKS)
        ifCloseSub("interface.poh_loading")
        Cinematic.setMinimapState(player, MinimapState.Normal)
        midiSong(HOUSE_MIDI)
    }

    private fun styleJingle(styleId: Int): String? =
        ConstructionHouseStyleRow.all()
            .firstOrNull { it.styleId == styleId }
            ?.jingle
            ?.takeIf { it.isNotBlank() }

    private fun replaceWindowPlaceholders(player: Player, region: Region) {
        val styleId = houseStyle(player)
        val windowLocId = STYLE_WINDOW_LOCS[styleId] ?: return
        val wallLocId = STYLE_WALL_LOCS[styleId] ?: windowLocId
        val windowType = ServerCacheManager.getObject(windowLocId) ?: return
        val wallType = ServerCacheManager.getObject(wallLocId)
        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val roomRow = PohDefinitions.roomsByRoomType[roomType]
            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))
            for (loc in locRepo.findAll(zone)) {
                if (loc.id != DYNAMIC_WINDOW_PLACEHOLDER) continue

                val tileX = loc.coords.x - zoneAbsX
                val tileZ = loc.coords.z - zoneAbsZ
                val direction = when {
                    tileZ <= 0 -> 2
                    tileZ >= 7 -> 0
                    tileX <= 0 -> 3
                    tileX >= 7 -> 1
                    else -> -1
                }

                val neighborIsIndoor = if (direction != -1) {
                    val nx = cellX + when (direction) { 1 -> 1; 3 -> -1; else -> 0 }
                    val nz = cellZ + when (direction) { 0 -> 1; 2 -> -1; else -> 0 }
                    val neighborPacked = getRoom(player, nx, nz, level)
                    if (neighborPacked != 0) {
                        val neighborRow = PohDefinitions.roomsByRoomType[neighborPacked shr 2]
                        neighborRow?.hasRoof != null && neighborRow.hasRoof != 0
                    } else false
                } else false

                val useWall = neighborIsIndoor && wallType != null
                val replacementType = if (useWall) wallType!! else windowType
                val rotatedAngle = loc.angle.turn(rotation)
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, replacementType, Int.MAX_VALUE, rotatedAngle, loc.shape)
            }
        }
    }

    private fun spawnDoorsAtConnectedEdges(player: Player, region: Region) {
        val styleId = houseStyle(player)
        val doorSet = STYLE_DOOR_SETS[styleId]
        val wantOpen = with(PohVars) { player.pohDoorsOption } == PohPortals.DOORS_OPEN
        val wantNone = with(PohVars) { player.pohDoorsOption } == PohPortals.DOORS_NONE
        if (doorSet == null || wantNone) {
            despawnAllDoorMarkers(player, region)
            return
        }

        val leftLoc = if (wantOpen) doorSet.openL else doorSet.closedL
        val rightLoc = if (wantOpen) doorSet.openR else doorSet.closedR
        val closedLType = ServerCacheManager.getObject(leftLoc)
        val closedRType = ServerCacheManager.getObject(rightLoc)
        if (closedLType == null && closedRType == null) {
            despawnAllDoorMarkers(player, region)
            return
        }

        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val roomRow = PohDefinitions.roomsByRoomType[roomType] ?: return@forEachRoom
            if (!isIndoor(roomType)) return@forEachRoom
            val allowedSides = roomRow.doorLocations.map { (it + rotation) and 3 }.toSet()

            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))

            for (loc in locRepo.findAll(zone)) {
                val type = ServerCacheManager.getObject(loc.id) ?: continue
                if (type.category != DOOR_HOTSPOT_CATEGORY) continue

                val tileX = loc.coords.x - zoneAbsX
                val tileZ = loc.coords.z - zoneAbsZ
                val direction = when {
                    tileZ <= 0 -> 2
                    tileZ >= 7 -> 0
                    tileX <= 0 -> 3
                    tileX >= 7 -> 1
                    else -> continue
                }
                if (direction !in allowedSides) continue

                val neighborPacked = getRoom(player,
                    cellX + when (direction) { 1 -> 1; 3 -> -1; else -> 0 },
                    cellZ + when (direction) { 0 -> 1; 2 -> -1; else -> 0 },
                    level,
                )
                if (neighborPacked == 0 || !isIndoor(neighborPacked shr 2)) continue

                val isLeft = type.internalName?.contains("doorl") == true
                val rotatedAngle = loc.angle.turn(rotation)
                val doorType = if (isLeft) closedLType else closedRType
                if (doorType != null) {
                    locRepo.del(loc, Int.MAX_VALUE)
                    @Suppress("DEPRECATION")
                    locRepo.add(loc.coords, doorType, Int.MAX_VALUE, rotatedAngle, loc.shape)
                }
            }
        }
    }

    private fun despawnAllDoorMarkers(player: Player, region: Region) {
        forEachRoom(player) { level, cellX, cellZ, _, _ ->
            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))
            for (loc in locRepo.findAll(zone)) {
                val type = ServerCacheManager.getObject(loc.id) ?: continue
                if (type.category == DOOR_HOTSPOT_CATEGORY) {
                    locRepo.del(loc, Int.MAX_VALUE)
                }
            }
        }
    }

    private fun despawnHotspotMarkers(player: Player, region: Region) {
        val markers = mutableListOf<LocInfo>()
        forEachRoom(player) { level, cellX, cellZ, _, _ ->
            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))
            for (loc in locRepo.findAll(zone)) {
                val type = ServerCacheManager.getObject(loc.id) ?: continue
                if (type.category == BUILD_MODE_CATEGORY) {
                    if (loc.id in CHAPEL_WINDOW_HOTSPOTS) continue
                    markers.add(loc)
                }
            }
        }
        for (loc in markers) {
            locRepo.del(loc, Int.MAX_VALUE)
        }
    }

    private fun restoreSavedFurniture(player: Player, region: Region) {
        val saved = PohBuildingMode.getSavedFurniture(player)
        val stairOverlays = PohBuildingMode.getStairOverlays(player)
        if (saved.isEmpty() && stairOverlays.isEmpty()) return

        fun parse(map: Map<String, Int>): HashMap<Long, HashMap<Int, Int>> {
            val out = HashMap<Long, HashMap<Int, Int>>()
            for ((key, rowId) in map) {
                val parts = key.split("_")
                if (parts.size != 4) continue
                val lvl = parts[0].toIntOrNull() ?: continue
                val cx = parts[1].toIntOrNull() ?: continue
                val cz = parts[2].toIntOrNull() ?: continue
                val hi = parts[3].toIntOrNull() ?: continue
                val cellKey = (lvl.toLong() shl 48) or (cx.toLong() shl 32) or cz.toLong()
                out.getOrPut(cellKey) { HashMap() }[hi] = rowId
            }
            return out
        }

        val parsed = parse(saved)
        val parsedStairs = parse(stairOverlays)

        val markerHsIndex = PohBuildingMode.getMarkerToHotspotIndex()

        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val cellKey = (level.toLong() shl 48) or (cellX.toLong() shl 32) or cellZ.toLong()
            val builtByIndex = parsed[cellKey]
            val stairByIndex = parsedStairs[cellKey]
            if (builtByIndex == null && stairByIndex == null) return@forEachRoom

            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))
            val cellLocs = locRepo.findAll(zone).toList()

            val swapMap = HashMap<Int, Int>()
            for ((hsIndex, rowId) in builtByIndex ?: emptyMap()) {
                val furniture = FurnitureRow.getRow(rowId)
                val rugVariant = PohDefinitions.rugVariant(furniture)
                val multiTile = if (rugVariant == null) PohDefinitions.getMultiTileDef(furniture) else null
                if (rugVariant != null) {
                    cellLocs
                        .filter {
                            ServerCacheManager.getObject(it.id)?.category == BUILD_MODE_CATEGORY &&
                                markerHsIndex[it.id] == hsIndex
                        }
                        .forEach { marker ->
                            val markerName = ServerCacheManager.getObject(marker.id)?.internalName ?: return@forEach
                            val builtId = PohDefinitions.rugPartLocId(markerName, rugVariant) ?: return@forEach
                            swapMap[marker.id] = builtId
                        }
                } else if (multiTile != null) {
                    for (tile in multiTile.tiles) {
                        if (markerHsIndex[tile.markerLocId] != hsIndex) continue
                        swapMap[tile.markerLocId] = tile.builtLocId
                    }
                } else {
                    val key = PohBuildingMode.furnitureKey(level, cellX, cellZ, hsIndex)
                    val builtLoc = PohBuiltLocs.resolve(player, key, furniture) ?: continue
                    val builtName = builtLoc.internalName
                    val hsMarkers = cellLocs
                        .filter {
                            ServerCacheManager.getObject(it.id)?.category == BUILD_MODE_CATEGORY &&
                                markerHsIndex[it.id] == hsIndex
                        }
                        .toList()
                    val anchor = hsMarkers.firstOrNull { marker ->
                        val markerName = ServerCacheManager.getObject(marker.id)?.internalName ?: ""
                        builtName.contains("stairs") && markerName.contains("stairs")
                    } ?: hsMarkers.minByOrNull { it.id }
                    if (anchor != null) {
                        swapMap[anchor.id] = builtLoc.id
                    }
                }
            }

            for ((hsIndex, rowId) in stairByIndex ?: emptyMap()) {
                val builtLoc = PohDefinitions.resolveBuiltLoc(FurnitureRow.getRow(rowId)) ?: continue
                cellLocs
                    .filter {
                        ServerCacheManager.getObject(it.id)?.category == BUILD_MODE_CATEGORY &&
                            markerHsIndex[it.id] == hsIndex &&
                            ServerCacheManager.getObject(it.id)?.internalName?.contains("stairs") == true
                    }
                    .forEach { swapMap[it.id] = builtLoc.id }
            }

            if (swapMap.isEmpty()) return@forEachRoom

            for (loc in cellLocs) {
                val builtLocId = swapMap[loc.id] ?: continue
                val builtLocType = ServerCacheManager.getObject(builtLocId) ?: continue
                val rotatedAngle = loc.angle.turn(rotation)
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, builtLocType, Int.MAX_VALUE, rotatedAngle, loc.shape)
            }
        }
    }

    private fun placeExitPortal(region: Region, level: Int, cellX: Int, cellZ: Int) {
        val regionZone = cellZone(region, level, cellX, cellZ)
        for (loc in locRepo.findAll(regionZone)) {
            if (loc.id in CENTREPIECE_MARKERS) {
                val portalType = ServerCacheManager.getObject(EXIT_PORTAL_LOC_ID) ?: return
                @Suppress("DEPRECATION")
                locRepo.add(
                    loc.coords,
                    portalType,
                    Int.MAX_VALUE,
                    loc.angle,
                    loc.shape,
                )
                break
            }
        }
    }

    suspend fun ProtectedAccess.leaveHouse() {
        val session = sessionByOccupant[player.slotId]
        if (session?.ownerSlot == player.slotId) {
            servantNpc.despawnServant(player)
        }
        removeOccupant(player)
        telejump(exitCoords(player))
        rebuildAppearance()
        mes("You leave your house.")
    }

    private fun ProtectedAccess.rememberEntryCoord() {
        if (isInHouse(player) || RegionRegistry.inWorkingArea(player.coords)) return
        with(PohVars) { player.pohEntryCoord = player.coords }
    }

    fun isOwner(player: Player): Boolean = sessionOf(player)?.ownerSlot == player.slotId

    fun leaveByTeleport(player: Player) {
        if (isOwner(player)) {
            servantNpc.despawnServant(player)
        }
        clearRegion(player)
        with(PohVars) { player.pohEntryCoord = null }
    }

    fun hasEntryCoord(player: Player): Boolean = with(PohVars) { player.pohEntryCoord != null }

    fun exitCoords(player: Player): CoordGrid =
        with(PohVars) {
            val coords = player.pohEntryCoord
            player.pohEntryCoord = null
            if (coords == null || RegionRegistry.inWorkingArea(coords)) RIMMINGTON_PORTAL else coords
        }

    private fun houseSpawnCoords(owner: Player, region: Region): CoordGrid {
        val garden = arrivalGarden(owner)
        val spawnZone = ZoneKey.fromAbsolute(
            region.southWest.x + ((garden?.cellX ?: GRID_CENTER) + REGION_OFFSET) * 8,
            region.southWest.z + ((garden?.cellZ ?: GRID_CENTER) + REGION_OFFSET) * 8,
            GROUND_REGION_LEVEL,
        )
        return CoordGrid(spawnZone.x * 8 + 3, spawnZone.z * 8 + 3, GROUND_REGION_LEVEL)
    }

    private data class ArrivalGarden(
        val level: Int,
        val cellX: Int,
        val cellZ: Int,
        val hasExitPortal: Boolean,
    )

    private fun arrivalGarden(owner: Player): ArrivalGarden? {
        val saved = PohBuildingMode.getSavedFurniture(owner)
        var fallback: ArrivalGarden? = null
        var withPortal: ArrivalGarden? = null
        forEachRoom(owner) { level, cellX, cellZ, roomType, _ ->
            if (roomType !in GARDEN_ROOM_TYPES) return@forEachRoom
            val centrepiece = saved[PohBuildingMode.furnitureKey(level, cellX, cellZ, CENTREPIECE_HOTSPOT)]
            val portal = centrepiece != null && centrepiece in EXIT_PORTAL_ROWS
            val candidate = ArrivalGarden(level, cellX, cellZ, portal)
            if (portal) {
                if (withPortal == null) withPortal = candidate
            } else if (fallback == null) {
                fallback = candidate
            }
        }
        return withPortal ?: fallback
    }

    suspend fun ProtectedAccess.visitHouse(host: Player) {
        if (host.slotId == player.slotId) {
            enterHouse(buildingMode = false)
            return
        }
        val hostSession = sessionsByOwner[host.slotId]
        if (hostSession == null || host.slotId !in hostSession.occupants) {
            mes("Your friend doesn't seem to be home.")
            return
        }
        if (host.pohBuildingMode) {
            mes("Your friend is in building mode.")
            return
        }
        if (sessionByOccupant[player.slotId] != null) {
            removeOccupant(player)
        }
        pohBuildingMode = false
        rememberEntryCoord()
        addOccupant(hostSession, player)
        val spawn = houseSpawnCoords(host, hostSession.region)
        playHouseEntry(houseStyle(host))
        telejump(spawn)
        rebuildAppearance()
        finishHouseEntry()
        mes("You enter ${host.displayName}'s house.")
    }

    data class PlacedRoom(
        val row: PohRoomRow,
        val zone: ZoneKey,
        val level: Int,
        val cellX: Int,
        val cellZ: Int,
        val rotation: Int,
    ) {
        fun furnitureKey(hotspot: Int): String =
            PohBuildingMode.furnitureKey(level, cellX, cellZ, hotspot)
    }

    data class PohRoomData(
        val name: String,
        val zoneX: Int,
        val zoneZ: Int,
        val roomType: Int,
    )

    companion object {
        const val POH_TEMPLATE_BASE_ZONE_X = 232
        const val POH_TEMPLATE_BASE_ZONE_Z = 880
        const val GROUND_REGION_LEVEL = 1
        const val GRID_SIZE = 7
        const val GRID_CENTER = 3
        const val REGION_OFFSET = 4

        const val STARTER_STYLE = 1
        const val STARTER_LOCATION = 1

        private const val CENTREPIECE_HOTSPOT = 0

        private val GARDEN_ROOM_TYPES =
            setOf(PohDefinitions.GARDEN_ROOM_TYPE, PohDefinitions.FORMAL_GARDEN_ROOM_TYPE)

        private val EXIT_PORTAL_ROWS: Set<Int> by lazy {
            setOf(
                "dbrow.poh_garden_centrepiece_1".asRSCM(RSCMType.DBROW),
                "dbrow.poh_garden_centrepiece_6".asRSCM(RSCMType.DBROW),
            )
        }

        private const val ENTRY_SOUND = "synth.poh_teleport"
        private const val SILENCE_MIDI = "midi.silence"
        private const val HOUSE_MIDI = "midi.home_sweet_home"
        private const val LOADING_OVERLAY_TICKS = 2

        private val CENTREPIECE_MARKERS: Set<Int> by lazy {
            setOf(
                "loc.poh_crude_garden_1".asRSCM(RSCMType.LOC),
                "loc.poh_posh_garden_1".asRSCM(RSCMType.LOC),
            )
        }
        private val EXIT_PORTAL_LOC_ID: Int by lazy {
            "loc.poh_exit_portal".asRSCM(RSCMType.LOC)
        }
        private val BUILD_MODE_CATEGORY: Int by lazy {
            "category.poh_build_hotspot".asRSCM(RSCMType.CATEGORY)
        }
        private val DOOR_HOTSPOT_CATEGORY: Int by lazy {
            "category.poh_door_hotspot".asRSCM(RSCMType.CATEGORY)
        }
        private val DYNAMIC_WINDOW_PLACEHOLDER: Int by lazy {
            "loc.poh_dynamic_window".asRSCM(RSCMType.LOC)
        }

        private val CHAPEL_WINDOW_HOTSPOTS: IntArray by lazy {
            PohLocResolver
                .resolveLocIds("poh_chapelwindow_hotspot_")
                .toIntArray()
        }

        private val styleRows: Map<Int, ConstructionHouseStyleRow> by lazy {
            ConstructionHouseStyleRow.all().associateBy { it.styleId }
        }
        private val STYLE_WINDOW_LOCS: Map<Int, Int> by lazy {
            styleRows.mapValues { it.value.window.id }
        }
        private val STYLE_WALL_LOCS: Map<Int, Int> by lazy {
            styleRows.mapValues { it.value.wall.id }
        }

        private const val ROOFTOP_ZONE_Z_OFFSET = 2

        private fun getRoofZone(
            player: Player,
            styleBaseZoneX: Int,
            styleLevel: Int,
            cellX: Int,
            cellZ: Int,
        ): Pair<ZoneKey, Int> {
            val roofZoneZ = POH_TEMPLATE_BASE_ZONE_Z + ROOFTOP_ZONE_Z_OFFSET
            val straightZone = ZoneKey(styleBaseZoneX + 1, roofZoneZ, styleLevel)
            val threeWayZone = ZoneKey(styleBaseZoneX + 3, roofZoneZ, styleLevel)
            val fourWayZone = ZoneKey(styleBaseZoneX + 5, roofZoneZ, styleLevel)

            var adjacents = 0
            var north = false
            var south = false
            var west = false
            var east = false

            fun isIndoorGround(cx: Int, cz: Int): Boolean {
                val packed = getRoom(player, cx, cz, 1)
                if (packed == 0) return false
                val row = PohDefinitions.roomsByRoomType[packed shr 2] ?: return false
                return row.hasRoof != null && row.hasRoof != 0
            }

            if (isIndoorGround(cellX, cellZ + 1) && !hasRoom(player, cellX, cellZ + 1, 2)) {
                adjacents++; north = true
            }
            if (isIndoorGround(cellX, cellZ - 1) && !hasRoom(player, cellX, cellZ - 1, 2)) {
                adjacents++; south = true
            }
            if (isIndoorGround(cellX - 1, cellZ) && !hasRoom(player, cellX - 1, cellZ, 2)) {
                adjacents++; west = true
            }
            if (isIndoorGround(cellX + 1, cellZ) && !hasRoom(player, cellX + 1, cellZ, 2)) {
                adjacents++; east = true
            }

            return when (adjacents) {
                0 -> straightZone to 0
                1 -> {
                    if (west || east) straightZone to 1
                    else straightZone to 0
                }
                2 -> {
                    if (west && east) straightZone to 1
                    else if (north && south) straightZone to 0
                    else if (east) threeWayZone to 0
                    else threeWayZone to 2
                }
                3 -> {
                    if (!west) threeWayZone to 0
                    else if (!north) threeWayZone to 1
                    else if (!east) threeWayZone to 2
                    else threeWayZone to 3
                }
                else -> fourWayZone to 0
            }
        }

        val RIMMINGTON_PORTAL = CoordGrid(2955, 3224, 0)

        fun pohLevelToRegionLevel(pohLevel: Int): Int = when (pohLevel) {
            0 -> 0
            1 -> 1
            2 -> 2
            else -> 1
        }

        fun styleZoneInfo(styleId: Int): Pair<Int, Int> {
            val index = styleRows[styleId]?.templateIndex ?: 0
            return when (index) {
                in 0..3 -> 29 * 8 to index
                in 4..7 -> 30 * 8 to (index - 4)
                in 8..11 -> 31 * 8 to (index - 8)
                else -> 29 * 8 to 0
            }
        }

        private data class StyleDoorSet(
            val closedL: Int,
            val closedR: Int,
            val openL: Int,
            val openR: Int,
        )

        private val STYLE_DOOR_SETS: Map<Int, StyleDoorSet> by lazy {
            styleRows.values
                .filter { it.doorClosedL != null }
                .associate {
                    it.styleId to StyleDoorSet(
                        closedL = it.doorClosedL!!.id,
                        closedR = it.doorClosedR!!.id,
                        openL = it.doorOpenL!!.id,
                        openR = it.doorOpenR!!.id,
                    )
                }
        }

        private const val LEVELS = 3
        private val GRID_TOTAL = GRID_SIZE * GRID_SIZE * LEVELS

        val POH_ROOM_ORDER_ATTR =
            AttributeKey<MutableList<Int>>(persistenceKey = "poh_room_order")

        val POH_ROOMS_ATTR = AttributeKey<MutableList<Int>>(persistenceKey = "poh_room_grid")

        private fun gridIndex(cellX: Int, cellZ: Int, level: Int): Int =
            level * GRID_SIZE * GRID_SIZE + cellZ * GRID_SIZE + cellX

        @Suppress("UNCHECKED_CAST")
        fun getGrid(player: Player): MutableList<Int> {
            val raw: Any? = player.attr[POH_ROOMS_ATTR]
            if (raw is MutableList<*> && raw.size >= GRID_TOTAL) {
                return raw as MutableList<Int>
            }
            val fresh = MutableList(GRID_TOTAL) { 0 }
            if (raw is MutableList<*>) {
                for (i in raw.indices) {
                    if (i < GRID_TOTAL) fresh[i] = (raw[i] as? Number)?.toInt() ?: 0
                }
            }
            player.attr[POH_ROOMS_ATTR] = fresh
            return fresh
        }

        fun getRoom(player: Player, cellX: Int, cellZ: Int, level: Int): Int {
            val grid = getGrid(player)
            val idx = gridIndex(cellX, cellZ, level)
            if (idx !in grid.indices) return 0
            return grid[idx]
        }

        fun setRoomGrid(player: Player, cellX: Int, cellZ: Int, level: Int, roomType: Int, rotation: Int) {
            val grid = getGrid(player)
            val idx = gridIndex(cellX, cellZ, level)
            if (idx !in grid.indices) return
            val order = getRoomOrder(player)
            grid[idx] = (roomType shl 2) or (rotation and 3)
            if (idx !in order) order.add(idx)
        }

        fun clearRoomCell(player: Player, cellX: Int, cellZ: Int, level: Int) {
            val grid = getGrid(player)
            val idx = gridIndex(cellX, cellZ, level)
            if (idx !in grid.indices) return
            grid[idx] = 0
            getRoomOrder(player).remove(idx)
        }

        fun relocateRoom(
            player: Player,
            fromCellX: Int,
            fromCellZ: Int,
            fromLevel: Int,
            toCellX: Int,
            toCellZ: Int,
            toLevel: Int,
            roomType: Int,
            rotation: Int,
        ) {
            val grid = getGrid(player)
            val fromIdx = gridIndex(fromCellX, fromCellZ, fromLevel)
            val toIdx = gridIndex(toCellX, toCellZ, toLevel)
            if (fromIdx !in grid.indices || toIdx !in grid.indices) return
            val order = getRoomOrder(player)
            if (fromIdx != toIdx) order.remove(toIdx)
            val slot = order.indexOf(fromIdx)
            if (slot >= 0) order[slot] = toIdx else order.add(toIdx)
            grid[fromIdx] = 0
            grid[toIdx] = (roomType shl 2) or (rotation and 3)
        }

        fun removeRoomFromGrid(player: Player, cellX: Int, cellZ: Int, level: Int) {
            if (getRoom(player, cellX, cellZ, level) shr 2 == PohNexus.ROOM_TYPE) {
                PohNexus.clear(player)
            }
            clearRoomCell(player, cellX, cellZ, level)
            clearFurnitureForCell(player, level, cellX, cellZ)
        }

        private fun clearFurnitureForCell(player: Player, level: Int, cellX: Int, cellZ: Int) {
            val prefix = "${level}_${cellX}_${cellZ}_"
            PohPortalDestinations.clear(player, prefix)
            val map = player.attr[PohBuildingMode.POH_FURNITURE_ATTR] ?: return
            map.keys.removeAll { it.startsWith(prefix) }
        }

        fun hasRoom(player: Player, cellX: Int, cellZ: Int, level: Int): Boolean =
            getRoom(player, cellX, cellZ, level) != 0

        fun isIndoor(roomType: Int): Boolean {
            val row = PohDefinitions.roomsByRoomType[roomType] ?: return false
            return row.hasRoof != null && row.hasRoof != 0
        }

        fun hasAnyRoom(player: Player): Boolean =
            getGrid(player).any { it != 0 }

        fun hasAdjacentRoom(player: Player, cellX: Int, cellZ: Int, level: Int): Boolean =
            hasRoom(player, cellX - 1, cellZ, level) ||
                hasRoom(player, cellX + 1, cellZ, level) ||
                hasRoom(player, cellX, cellZ - 1, level) ||
                hasRoom(player, cellX, cellZ + 1, level)

        fun countRooms(player: Player): Int = getGrid(player).count { it != 0 }

        fun countRoomsByType(player: Player, roomType: Int): Int =
            getGrid(player).count { it != 0 && (it shr 2) == roomType }

        fun forEachRoom(player: Player, action: (level: Int, cellX: Int, cellZ: Int, roomType: Int, rotation: Int) -> Unit) {
            val grid = getGrid(player)
            for (idx in getRoomOrder(player).toList()) {
                if (idx !in grid.indices) continue
                val packed = grid[idx]
                if (packed == 0) continue
                val level = idx / (GRID_SIZE * GRID_SIZE)
                val rest = idx % (GRID_SIZE * GRID_SIZE)
                action(level, rest % GRID_SIZE, rest / GRID_SIZE, packed shr 2, packed and 3)
            }
        }

        private fun getRoomOrder(player: Player): MutableList<Int> {
            val grid = getGrid(player)
            val raw: Any? = player.attr[POH_ROOM_ORDER_ATTR]
            val order =
                if (raw is MutableList<*>) {
                    val normalised =
                        raw.mapNotNull { (it as? Number)?.toInt() }.distinct().toMutableList()
                    player.attr[POH_ROOM_ORDER_ATTR] = normalised
                    normalised
                } else {
                    val fresh = mutableListOf<Int>()
                    player.attr[POH_ROOM_ORDER_ATTR] = fresh
                    fresh
                }
            order.retainAll { it in grid.indices && grid[it] != 0 }
            for (idx in grid.indices) {
                if (grid[idx] != 0 && idx !in order) order.add(idx)
            }
            return order
        }
    }
}
