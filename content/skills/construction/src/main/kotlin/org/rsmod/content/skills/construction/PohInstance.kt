package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.api.table.construction.ConstructionHouseStyleRow
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.PohVars.pohHouseLocked
import org.rsmod.content.skills.construction.servants.ServantNpc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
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
    private val templates: PohTemplates,
    private val playerList: PlayerList,
    private val followers: PetFollowers,
) {
    private val enterListeners = mutableListOf<(Player) -> Unit>()
    private val sessions = HouseSessions { region ->
        regionRepo.unprotect(region)
        regionRegistry.unregister(region)
    }

    fun addLeaveListener(listener: (Player) -> Unit) {
        sessions.leaveListeners += listener
    }

    /** Runs when a player has entered a house and all of its furniture stands. */
    fun addEnterListener(listener: (Player) -> Unit) {
        enterListeners += listener
    }

    /** Runs when a house is torn down, which also happens each time its owner loads it again. */
    fun addCloseListener(listener: (HouseSession) -> Unit) {
        sessions.closeListeners += listener
    }

    val Player.pohRegion: Region?
        get() = sessionOf(this)?.region

    fun sessionOf(player: Player): HouseSession? = sessions.of(player)

    fun hostSession(owner: Player): HouseSession? = sessions.hostedBy(owner)

    fun hasGuests(owner: Player): Boolean =
        hostSession(owner)?.occupants.orEmpty().any { it != owner.uid }

    /** Why [player] can't start to build now, or null when they can. */
    fun buildingModeRefusal(player: Player): String? =
        when {
            followers.hasFollower(player) ->
                "You should pick up your follower before entering building mode."
            // UNVERIFIED: wording
            hasGuests(player) -> "You can't enter building mode while guests are in your house."
            else -> null
        }

    /** The owner of the house [player] is in, or null when they have logged out. */
    fun hostOf(player: Player): Player? = sessionOf(player)?.owner?.resolve(playerList)

    /** Takes [owner] out of their house. Returns it with the guests who now have no host. */
    fun endHosting(owner: Player): Pair<HouseSession, List<Player>>? =
        sessions.endHosting(owner)?.let { session ->
            session to session.occupants.mapNotNull { it.resolve(playerList) }
        }

    /** Sends [guest] out of the house of [session] on the next tick, if they are still in it. */
    fun expel(guest: Player, session: HouseSession) {
        guest.strongQueue(EXPEL_QUEUE, 1, session)
    }

    fun isInHouse(player: Player): Boolean {
        val region = sessionOf(player)?.region ?: return false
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
        val region = hostSession(owner)?.region ?: return null
        val cellX = (coords.x - region.southWest.x) / 8 - REGION_OFFSET
        val cellZ = (coords.z - region.southWest.z) / 8 - REGION_OFFSET
        if (cellX !in 0 until GRID_SIZE || cellZ !in 0 until GRID_SIZE) return null
        val packed = getRoom(owner, cellX, cellZ, coords.level)
        val row = PohDefinitions.roomsByRoomType[packed shr 2]
        if (packed == 0 || row == null) return null
        return PlacedRoom(row, ZoneKey.from(coords), coords.level, cellX, cellZ, packed and 3)
    }

    fun cellZoneOf(owner: Player, level: Int, cellX: Int, cellZ: Int): ZoneKey? =
        hostSession(owner)?.region?.let { cellZone(it, level, cellX, cellZ) }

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
        sessions.leave(player)
    }

    suspend fun ProtectedAccess.enterHouse(buildingMode: Boolean = false) {
        if (!hasAnyRoom(player)) {
            mes("You don't own a house. Speak to an estate agent to purchase one.")
            return
        }
        val alreadyBuilding = pohBuildingMode && isInHouse(player)
        val refusal = if (alreadyBuilding || !buildingMode) null else buildingModeRefusal(player)
        if (refusal != null) {
            mes(refusal)
            return
        }
        pohBuildingMode = buildingMode

        rememberEntryCoord()
        healLegacyHouseVars(player)
        showHouseEntry(houseStyle(player))

        val existing = hostSession(player)
        if (existing != null && hasGuests(player)) {
            sessions.join(existing, player)
            val spawn = houseSpawnCoords(player, existing.region)
            telejump(spawn)
            rebuildAppearance()
            servantNpc.checkReturn(player)
            servantNpc.spawnServant(player, spawn.translate(1, 0))
            finishHouseEntry()
            return
        }

        val oldRegion = hostSession(player)?.region
        val region = buildHouse(player, buildingMode)
        if (region == null) {
            closeHouseEntry()
            mes(NO_ROOM_FOR_HOUSE)
            return
        }

        val spawnCoords =
            if (oldRegion != null && oldRegion.contains(player.coords)) {
                CoordGrid(
                    region.southWest.x + player.coords.x - oldRegion.southWest.x,
                    region.southWest.z + player.coords.z - oldRegion.southWest.z,
                    player.coords.level,
                )
            } else {
                houseSpawnCoords(player, region)
            }

        telejump(spawnCoords)
        rebuildAppearance()
        servantNpc.checkReturn(player)
        servantNpc.spawnServant(player, spawnCoords.translate(1, 0))
        finishHouseEntry()
    }

    /** Builds the house of [owner] from their saves, whoever it is that wants to go in. */
    private fun buildHouse(owner: Player, buildingMode: Boolean, isHome: Boolean = true): Region? {
        val (styleBaseZoneX, styleLevel) = styleZoneInfo(houseStyle(owner))
        val landSourceZone = ZoneKey(styleBaseZoneX + 1, POH_TEMPLATE_BASE_ZONE_Z, styleLevel)
        val basementSourceZone = ZoneKey(styleBaseZoneX + 3, POH_TEMPLATE_BASE_ZONE_Z, styleLevel)
        val blankSourceZone = ZoneKey(styleBaseZoneX + 4, POH_TEMPLATE_BASE_ZONE_Z + 1, styleLevel)
        val occupiedByLevel = Array(3) { mutableSetOf<Long>() }
        val activeLevels = mutableSetOf<Int>()
        val indoorGroundCells = mutableSetOf<Long>()

        val template = RegionTemplate.create {
            forEachRoom(owner) { level, cellX, cellZ, roomType, rotation ->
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

                if (level == 1 && roomRow.isIndoor) {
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
                            val roofZone = getRoofZone(owner, styleBaseZoneX, styleLevel, cellX, cellZ)
                            this[ox, oz, 2] = RegionZoneCopy(roofZone.first, rotation = roofZone.second, flag = null)
                        } else if (upperOccupied.isNotEmpty()) {
                            this[ox, oz, 2] = RegionZoneCopy(blankSourceZone, rotation = 0, flag = null)
                        }
                    }
                }
            }
        }

        val region = regionRepo.add(template) ?: return null
        regionRepo.protect(region)
        sessions.open(owner, region, isHome)

        val garden = arrivalGarden(owner)
        if (garden != null && !garden.hasExitPortal) {
            placeExitPortal(region, garden.level, garden.cellX, garden.cellZ)
        }
        restoreSavedFurniture(owner, region)
        replaceWindowPlaceholders(owner, region)
        if (!buildingMode) {
            spawnDoorsAtConnectedEdges(owner, region)
            despawnAllDoorMarkers(owner, region)
            despawnHotspotMarkers(owner, region)
        }
        return region
    }

    /** Has to come before the player joins a house, which is closed to anyone standing outside. */
    private suspend fun ProtectedAccess.showHouseEntry(styleId: Int) {
        soundSynth(ENTRY_SOUND)
        ifOpenFullOverlay("interface.poh_loading")
        Cinematic.setMinimapState(player, MinimapState.MinimapHidden)
        midiSong(SILENCE_MIDI)
        styleJingle(styleId)?.let { midiJingle(it) }
        delay(HOUSE_REBUILD_DELAY_TICKS)
    }

    private fun ProtectedAccess.closeHouseEntry() {
        ifCloseSub("interface.poh_loading")
        Cinematic.setMinimapState(player, MinimapState.Normal)
    }

    private suspend fun ProtectedAccess.finishHouseEntry() {
        enterListeners.forEach { it(player) }
        midiSong(HOUSE_MIDI)
        delay(HOUSE_OVERLAY_CLOSE_TICKS)
        closeHouseEntry()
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
                        isIndoor(neighborPacked shr 2)
                    } else false
                } else false

                val useWall = neighborIsIndoor && wallType != null
                val replacementType = if (useWall) wallType!! else windowType
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, replacementType, Int.MAX_VALUE, loc.angle, loc.shape)
            }
        }
    }

    private fun spawnDoorsAtConnectedEdges(player: Player, region: Region) {
        val doorsOption = with(PohVars) { player.pohDoorsOption }
        val (left, right) = PohDoors.STYLE_LEAVES[houseStyle(player)] ?: return
        if (doorsOption == PohPortals.DOORS_NONE) return

        val doors = mutableListOf<LocInfo>()
        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            if (level == BASEMENT_LEVEL || !isIndoor(roomType)) return@forEachRoom
            for (loc in locRepo.findAll(cellZone(region, level, cellX, cellZ))) {
                val type = ServerCacheManager.getObject(loc.id) ?: continue
                if (type.category != DOOR_HOTSPOT_CATEGORY) continue
                val side = wallSide(loc)
                if (!hasDoor(roomType, rotation, side)) continue
                val neighbor =
                    getRoom(
                        player,
                        cellX + when (side) { 1 -> 1; 3 -> -1; else -> 0 },
                        cellZ + when (side) { 0 -> 1; 2 -> -1; else -> 0 },
                        level,
                    )
                val neighborType = neighbor shr 2
                if (neighbor == 0 || !isIndoor(neighborType)) continue
                if (!hasDoor(neighborType, neighbor and 3, (side + 2) and 3)) continue

                val leaf = if (loc.id in PohDoors.LEFT_HOTSPOTS) left else right
                val closed = loc.copy(entity = loc.entity.copy(id = leaf.closed.id))
                doors += if (doorsOption == PohPortals.DOORS_OPEN) leaf.open(closed) else closed
            }
        }
        doors.forEach { locRepo.add(it, Int.MAX_VALUE) }
    }

    /** The compass side of the room a wall [loc] stands on, counted clockwise from north. */
    private fun wallSide(loc: LocInfo): Int = (loc.angleId + 3) and 3

    private fun hasDoor(roomType: Int, rotation: Int, side: Int): Boolean {
        val room = PohDefinitions.roomsByRoomType[roomType] ?: return false
        return room.doorSides.any { (it + rotation) and 3 == side }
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
        if (saved.isEmpty()) return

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

        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val cellKey = (level.toLong() shl 48) or (cellX.toLong() shl 32) or cellZ.toLong()
            val builtByIndex = parsed[cellKey] ?: return@forEachRoom

            val zoneAbsX = region.southWest.x + (cellX + REGION_OFFSET) * 8
            val zoneAbsZ = region.southWest.z + (cellZ + REGION_OFFSET) * 8
            val zone = ZoneKey.fromAbsolute(zoneAbsX, zoneAbsZ, pohLevelToRegionLevel(level))
            val cellLocs = locRepo.findAll(zone).toList()

            val roomRow = PohDefinitions.roomsByRoomType[roomType]
            if (roomRow != null) {
                val template = templates.locsIn(roomRow, houseStyle(player), zone, rotation)
                for ((hsIndex, rowId) in builtByIndex) {
                    val key = PohBuildingMode.furnitureKey(level, cellX, cellZ, hsIndex)
                    val furniture = FurnitureRow.getRow(rowId)
                    val markers = template.filter { PohDefinitions.hotspotMarkers[it.id] == hsIndex }
                    val hotspot = roomRow.hotspot.getOrNull(hsIndex) ?: continue
                    if (PohFurnitureParts.hidesSpareMarkers(hotspot, furniture)) {
                        for (marker in markers) {
                            cellLocs
                                .firstOrNull { it.coords == marker.coords && it.layer == marker.layer }
                                ?.let { locRepo.del(it, Int.MAX_VALUE) }
                        }
                    }
                    for (part in PohFurnitureParts.of(player, key, furniture, markers)) {
                        locRepo.add(part, Int.MAX_VALUE)
                    }
                }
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
        if (isOwner(player)) {
            servantNpc.despawnServant(player)
        }
        sessions.leave(player)
        telejump(exitCoords(player))
        rebuildAppearance()
    }

    private fun ProtectedAccess.rememberEntryCoord() {
        if (isInHouse(player) || RegionRegistry.inWorkingArea(player.coords)) return
        with(PohVars) { player.pohEntryCoord = player.coords }
    }

    fun isOwner(player: Player): Boolean = sessionOf(player)?.owner == player.uid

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

    fun portalCoords(owner: Player, region: Region): CoordGrid = houseSpawnCoords(owner, region)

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

    /** Why nobody can visit [host] now, or null when they can. */
    fun visitRefusal(host: Player): String? =
        when {
            // UNVERIFIED: wording
            !hasAnyRoom(host) -> "${host.displayName} doesn't own a house."
            host.pohHouseLocked -> {
                val whose = POSSESSIVES[host.appearance.subjectPronoun()] ?: "their"
                "${host.displayName} has locked $whose house to visitors."
            }
            host.pohBuildingMode -> "${host.displayName} is in building mode at the moment."
            else -> null
        }

    /** Visits [host], whose house has to be at [from] if that is given. */
    suspend fun ProtectedAccess.visitHouse(host: Player, from: Int? = null) {
        val location = houseLocation(host)
        if (from != null && location != from) {
            mes("Their house is in ${PohHouseLocations.name(location)}.")
            return
        }
        if (host.uid == player.uid) {
            enterHouse(buildingMode = false)
            return
        }
        if (player.isAnyIronman) {
            // UNVERIFIED: wording, and group members may visit each other
            mes("You are an Iron Man, so you can't enter another player's house.")
            return
        }
        visitRefusal(host)?.let {
            mes(it)
            return
        }
        ifClose()
        pohBuildingMode = false
        player.attr[LAST_VISITED_ATTR] = host.displayName
        rememberEntryCoord()
        showHouseEntry(houseStyle(host))
        visitRefusal(host)?.let {
            closeHouseEntry()
            mes(it)
            return
        }
        if (hostSession(host) == null) buildHouse(host, buildingMode = false, isHome = false)
        val session = hostSession(host)
        if (session == null) {
            closeHouseEntry()
            mes(NO_ROOM_FOR_HOUSE)
            return
        }
        sessions.join(session, player)
        val spawn = houseSpawnCoords(host, session.region)
        telejump(spawn)
        rebuildAppearance()
        finishHouseEntry()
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
        const val EXPEL_QUEUE = "queue.poh_expelled"

        val LAST_VISITED_ATTR = AttributeKey<String>(persistenceKey = "poh_last_visited")

        private const val NO_ROOM_FOR_HOUSE =
            "Could not create house instance. Try again in a few seconds."
        private val POSSESSIVES = mapOf("He" to "his", "She" to "her")

        const val POH_TEMPLATE_BASE_ZONE_X = 232
        const val POH_TEMPLATE_BASE_ZONE_Z = 880
        const val GROUND_REGION_LEVEL = 1
        const val GRID_SIZE = 7
        const val GRID_CENTER = 3
        const val REGION_OFFSET = 4

        const val STARTER_STYLE = 1
        private const val BASEMENT_LEVEL = 0
        const val STARTER_LOCATION = 1

        private const val CENTREPIECE_HOTSPOT = 0

        private val GARDEN_ROOM_TYPES =
            setOf(PohDefinitions.GARDEN_ROOM_TYPE, PohDefinitions.FORMAL_GARDEN_ROOM_TYPE)

        private val EXIT_PORTAL_ROWS: Set<Int> =
            setOf(
                "dbrow.poh_garden_centrepiece_1".asRSCM(RSCMType.DBROW),
                "dbrow.poh_garden_centrepiece_6".asRSCM(RSCMType.DBROW),
            )

        private const val ENTRY_SOUND = "synth.poh_teleport"
        private const val SILENCE_MIDI = "midi.silence"
        private const val HOUSE_MIDI = "midi.home_sweet_home"
        private const val HOUSE_REBUILD_DELAY_TICKS = 1
        private const val HOUSE_OVERLAY_CLOSE_TICKS = 1

        private val CENTREPIECE_MARKERS: Set<Int> =
            setOf(
                "loc.poh_crude_garden_1".asRSCM(RSCMType.LOC),
                "loc.poh_posh_garden_1".asRSCM(RSCMType.LOC),
            )
        private val EXIT_PORTAL_LOC_ID: Int = "loc.poh_exit_portal".asRSCM(RSCMType.LOC)
        fun isMarker(loc: LocInfo): Boolean {
            val category = ServerCacheManager.getObject(loc.id)?.category
            return category == BUILD_MODE_CATEGORY || category == DOOR_HOTSPOT_CATEGORY
        }

        private val BUILD_MODE_CATEGORY: Int =
            "category.poh_build_hotspot".asRSCM(RSCMType.CATEGORY)
        private val DOOR_HOTSPOT_CATEGORY: Int =
            "category.poh_door_hotspot".asRSCM(RSCMType.CATEGORY)
        private val DYNAMIC_WINDOW_PLACEHOLDER: Int = "loc.poh_dynamic_window".asRSCM(RSCMType.LOC)

        private val CHAPEL_WINDOW_HOTSPOTS: IntArray =
            listOf(
                    "loc.poh_chapelwindow_hotspot_lumbridge",
                    "loc.poh_chapelwindow_hotspot_rellekka",
                    "loc.poh_chapelwindow_hotspot_rimmington",
                    "loc.poh_chapelwindow_hotspot_yanille",
                    "loc.poh_chapelwindow_hotspot_pollnivneach",
                    "loc.poh_chapelwindow_hotspot_brimhaven",
                    "loc.poh_chapelwindow_hotspot_deathly",
                    "loc.poh_chapelwindow_hotspot_hosidius",
                    "loc.poh_chapelwindow_hotspot_twisted",
                    "loc.poh_chapelwindow_hotspot_xmas2020",
                    "loc.poh_chapelwindow_hotspot_civitas",
                    "loc.poh_chapelwindow_hotspot_canifis",
                    "loc.poh_chapelwindow_hotspot_deadman",
                )
                .map { it.asRSCM(RSCMType.LOC) }
                .toIntArray()

        private val styleRows: Map<Int, ConstructionHouseStyleRow> =
            ConstructionHouseStyleRow.all().associateBy { it.styleId }
        private val STYLE_WINDOW_LOCS: Map<Int, Int> = styleRows.mapValues { it.value.window.id }
        private val STYLE_WALL_LOCS: Map<Int, Int> = styleRows.mapValues { it.value.wall.id }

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
                return packed != 0 && isIndoor(packed shr 2)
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

        fun isIndoor(roomType: Int): Boolean =
            PohDefinitions.roomsByRoomType[roomType]?.isIndoor == true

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
