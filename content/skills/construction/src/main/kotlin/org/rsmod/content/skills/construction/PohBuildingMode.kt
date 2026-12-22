package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.or2.central.account.Rights
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.EnumHelper
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onOpLocCategory5
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohHotspotRow
import org.rsmod.api.table.construction.ConstructionHotspotMarkerRow
import org.rsmod.api.table.construction.ConstructionMultiTileRow
import org.rsmod.content.skills.construction.PohInstance.Companion.POH_TEMPLATE_BASE_ZONE_X
import org.rsmod.content.skills.construction.PohInstance.Companion.POH_TEMPLATE_BASE_ZONE_Z
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohBuildingMode @Inject constructor(
    private val locRepo: LocRepository,
    private val pohInstance: PohInstance,
    private val protectedAccess: ProtectedAccessLauncher,
) : PluginScript() {

    private val logger = InlineLogger()
    private val markerToHotspot = HashMap<Int, PohHotspotRow>()
    private val markerToHotspotIndex = HashMap<Int, Int>()
    private val markerGroups = HashMap<Int, List<Int>>()

    override fun ScriptContext.startup() {
        loadHotspotCatalog()
        onOpLocCategory5("category.poh_build_hotspot") { openBuildMenu(it) }
        onOpLocCategory5("category.poh_built_furniture") { removeFurniturePrompt(it) }
        // `interface.poh_furniture_creation` is shared with Daddy's Home, which already registers
        // the close handler that restores chat input; the event bus allows only one per id.
        onCommand("genhotspots") {
            desc = "Generate construction-hotspots.toml from cache data"
            cheat {
                generateHotspotToml()
                player.mes("Hotspot TOML generated — check server logs.")
            }
        }
        onCommand("testbuild") {
            desc = "Test build+remove cycle for all furniture in current room"
            cheat {
                protectedAccess.launch(player) { testAllFurniture() }
            }
        }
    }

    private fun loadHotspotCatalog() {
        val roomsByName = PohDefinitions.rooms.associateBy { it.name.lowercase() }

        val grouped = LinkedHashMap<Pair<String, Int>, MutableList<Int>>()
        for (row in ConstructionHotspotMarkerRow.all()) {
            grouped.getOrPut(row.room.lowercase() to row.hotspotIndex) { mutableListOf() }.add(row.marker.id)
        }

        for ((key, markerLocs) in grouped) {
            val room = roomsByName[key.first] ?: continue
            val hotspot = room.hotspot.getOrNull(key.second) ?: continue
            for (locId in markerLocs) {
                markerToHotspot[locId] = hotspot
                markerToHotspotIndex[locId] = key.second
                staticMarkerToHotspotIndex[locId] = key.second
                if (markerLocs.size > 1) {
                    markerGroups[locId] = markerLocs
                }
            }
        }

        PohDefinitions.loadMultiTileDefs(loadMultiTileDefsFromTable())
        PohDefinitions.warmIndexes()
    }

    private fun loadMultiTileDefsFromTable(): List<MultiTileDef> {
        val byObj = LinkedHashMap<String, MutableList<TileSwap>>()
        for (row in ConstructionMultiTileRow.all()) {
            val objName = row.furnitureObj.internalName.removePrefix("obj.")
            byObj.getOrPut(objName) { mutableListOf() }.add(TileSwap(row.marker.id, row.built.id))
        }
        return byObj.map { MultiTileDef(it.key, it.value) }
    }

    private fun generateHotspotToml() {
        val sb = StringBuilder()
        for (room in PohDefinitions.rooms) {
            if (room.sourceOffset.size < 2) continue
            if (room.hotspot.isEmpty()) continue

            val zoneX = POH_TEMPLATE_BASE_ZONE_X + (room.sourceOffset[0] / 8)
            val zoneZ = POH_TEMPLATE_BASE_ZONE_Z + (room.sourceOffset[1] / 8)
            val zone = ZoneKey(zoneX, zoneZ, 0)

            val markersByName = LinkedHashMap<String, MutableList<Int>>()
            for (loc in locRepo.findAll(zone)) {
                val type = ServerCacheManager.getObject(loc.id) ?: continue
                if (type.category != BUILD_HOTSPOT_CATEGORY) continue
                val name = type.name ?: "unknown"
                markersByName.getOrPut(name) { mutableListOf() }.add(loc.id)
            }
            for (list in markersByName.values) {
                val seen = mutableSetOf<Int>()
                list.retainAll { seen.add(it) }
            }

            val hotspotTypes = LinkedHashMap<Int, MutableList<Int>>()
            for ((index, hotspot) in room.hotspot.withIndex()) {
                hotspotTypes.getOrPut(hotspot.rowId) { mutableListOf() }.add(index)
            }

            val markerGroups = markersByName.values.toList()
            val hotspotGroups = hotspotTypes.values.toList()

            sb.appendLine("[[room_hotspots]]")
            sb.appendLine("room = \"${room.name.lowercase()}\"")
            sb.appendLine("hotspots = [")

            if (markerGroups.size == hotspotGroups.size) {
                for ((gi, markerGroup) in markerGroups.withIndex()) {
                    val hotspotIndices = hotspotGroups.getOrNull(gi) ?: continue
                    val slotCount = hotspotIndices.size

                    if (slotCount <= markerGroup.size) {
                        for ((si, slotIndex) in hotspotIndices.withIndex()) {
                            val mainMarker = markerGroup[si]
                            val extras = if (si == hotspotIndices.lastIndex) {
                                markerGroup.drop(slotCount).toList()
                            } else {
                                emptyList()
                            }
                            val extrasStr = extras.joinToString(", ")
                            sb.appendLine("    { hotspot_index = $slotIndex, marker_loc = $mainMarker, extra_marker_locs = [$extrasStr] },")
                        }
                    } else {
                        for (slotIndex in hotspotIndices) {
                            val mainMarker = markerGroup.firstOrNull() ?: continue
                            sb.appendLine("    { hotspot_index = $slotIndex, marker_loc = $mainMarker, extra_marker_locs = [] },")
                        }
                    }
                }
            } else {
                sb.appendLine("    # MISMATCH: ${markerGroups.size} marker groups vs ${hotspotGroups.size} hotspot groups — needs manual mapping")
                for ((gi, markerGroup) in markerGroups.withIndex()) {
                    sb.appendLine("    # group $gi: locs=${markerGroup}")
                }
            }

            sb.appendLine("]")
            sb.appendLine()
        }
        logger.info { "Generated construction-hotspots.toml:\n$sb" }
    }

    private fun testAllFurniture() {
        val ok = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val seen = mutableSetOf<Int>()

        for (hotspot in PohDefinitions.hotspots) {
            for (furniture in hotspot.builddata) {
                if (!seen.add(furniture.rowId)) continue
                val objName = furniture.modelObj.internalName.removePrefix("obj.")
                val multiTile = PohDefinitions.getMultiTileDef(furniture)
                if (multiTile != null) {
                    var allGood = true
                    for (tile in multiTile.tiles) {
                        val builtType = ServerCacheManager.getObject(tile.builtLocId)
                        if (builtType == null) {
                            failed.add("$objName tile marker=${tile.markerLocId} built=${tile.builtLocId} — built loc not in cache")
                            allGood = false
                        }
                    }
                    if (allGood) ok.add("$objName (multi-tile, ${multiTile.tiles.size} tiles)")
                } else {
                    val builtLoc = PohDefinitions.resolveBuiltLoc(furniture)
                    if (builtLoc != null) {
                        ok.add("$objName → ${builtLoc.internalName}")
                    } else {
                        failed.add("$objName (${furniture.name}) — no loc found")
                    }
                }
            }
        }

        val sb = StringBuilder()
        sb.appendLine("=== Build Test Results ===")
        sb.appendLine("OK: ${ok.size} | FAILED: ${failed.size}")
        sb.appendLine()
        if (failed.isNotEmpty()) {
            sb.appendLine("--- FAILURES ---")
            for (f in failed) sb.appendLine("  ✗ $f")
            sb.appendLine()
        }
        sb.appendLine("--- PASSED ---")
        for (o in ok) sb.appendLine("  ✓ $o")
        logger.info { sb.toString() }
    }

    private suspend fun ProtectedAccess.removeFurniturePrompt(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) return

        val clickedLocId = event.loc.id
        val cell = getCellInfo(player, event.loc.coords)
        val saved = getSavedFurniture(player)

        var foundHotspotIndex: Int? = null
        var foundFurniture: FurnitureRow? = null
        var fromOverlay = false
        for ((key, fRowId) in saved) {
            val parts = key.split("_")
            if (parts.size != 4) continue
            val lvl = parts[0].toIntOrNull() ?: continue
            val cx = parts[1].toIntOrNull() ?: continue
            val cz = parts[2].toIntOrNull() ?: continue
            val hi = parts[3].toIntOrNull() ?: continue
            if (lvl != cell.level || cx != cell.cellX || cz != cell.cellZ) continue
            val fur = FurnitureRow.getRow(fRowId)
            val rugVariant = PohDefinitions.rugVariant(fur)
            val multiTile = if (rugVariant == null) PohDefinitions.getMultiTileDef(fur) else null
            val matches = when {
                rugVariant != null -> clickedLocId in PohDefinitions.rugPartLocIds(rugVariant)
                multiTile != null -> multiTile.tiles.any { it.builtLocId == clickedLocId }
                else -> PohDefinitions.resolveBuiltLoc(fur)?.id == clickedLocId
            }
            if (matches) {
                foundHotspotIndex = hi
                foundFurniture = fur
                break
            }
        }

        if (foundFurniture == null) {
            for ((key, fRowId) in getStairOverlays(player)) {
                val parts = key.split("_")
                if (parts.size != 4) continue
                val lvl = parts[0].toIntOrNull() ?: continue
                val cx = parts[1].toIntOrNull() ?: continue
                val cz = parts[2].toIntOrNull() ?: continue
                val hi = parts[3].toIntOrNull() ?: continue
                if (lvl != cell.level || cx != cell.cellX || cz != cell.cellZ) continue
                val fur = FurnitureRow.getRow(fRowId)
                if (PohDefinitions.resolveBuiltLoc(fur)?.id == clickedLocId) {
                    foundHotspotIndex = hi
                    foundFurniture = fur
                    fromOverlay = true
                    break
                }
            }
        }

        if (foundHotspotIndex == null || foundFurniture == null) {
            mes("Nothing to remove.")
            return
        }

        val remove = choice2(
            choice1 = "Yes.",
            result1 = true,
            choice2 = "No.",
            result2 = false,
            title = "Really remove it?",
        )
        if (!remove) return

        val rugVariant = PohDefinitions.rugVariant(foundFurniture)
        val multiTile = if (rugVariant == null) PohDefinitions.getMultiTileDef(foundFurniture) else null
        val zone = ZoneKey.from(event.loc.coords)
        if (rugVariant != null) {
            val inverseTurn = (4 - cell.rotation) and 3
            val builtToMarker = HashMap<Int, Int>()
            for ((mid, idx) in markerToHotspotIndex) {
                if (idx != foundHotspotIndex) continue
                val mName = ServerCacheManager.getObject(mid)?.internalName ?: continue
                val bId = PohDefinitions.rugPartLocId(mName, rugVariant) ?: continue
                builtToMarker[bId] = mid
            }
            for (loc in locRepo.findAll(zone).toList()) {
                val mid = builtToMarker[loc.id] ?: continue
                val markerType = ServerCacheManager.getObject(mid) ?: continue
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, markerType, Int.MAX_VALUE, loc.angle.turn(inverseTurn), loc.shape)
            }
            removeFurniture(player, cell.level, cell.cellX, cell.cellZ, foundHotspotIndex)
        } else if (multiTile != null) {
            val reverseSwap = multiTile.tiles.associate { it.builtLocId to it.markerLocId }
            val toRevert = locRepo.findAll(zone).filter { reverseSwap.containsKey(it.id) }.toList()
            for (loc in toRevert) {
                val mid = reverseSwap[loc.id] ?: continue
                val markerType = ServerCacheManager.getObject(mid) ?: continue
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, markerType, Int.MAX_VALUE, loc.angle, loc.shape)
                val hsIdx = markerToHotspotIndex[mid] ?: 0
                removeFurniture(player, cell.level, cell.cellX, cell.cellZ, hsIdx)
            }
        } else {
            val markerLocId = findMarkerForHotspot(player, cell.level, cell.cellX, cell.cellZ, foundHotspotIndex)
            if (markerLocId != null) {
                val markerType = ServerCacheManager.getObject(markerLocId)
                if (markerType != null) {
                    locRepo.del(event.loc, Int.MAX_VALUE)
                    @Suppress("DEPRECATION")
                    locRepo.add(event.loc.coords, markerType, Int.MAX_VALUE, event.loc.angle, event.loc.shape)
                }
            }
            if (fromOverlay) {
                removeStairOverlay(player, cell.level, cell.cellX, cell.cellZ, foundHotspotIndex)
                val packed = PohInstance.getRoom(player, cell.cellX, cell.cellZ, cell.level)
                if (packed != 0 && PohDefinitions.isStairDownRoom(packed shr 2)) {
                    PohDefinitions.stairBaseVariant(packed shr 2)?.let { base ->
                        PohInstance.setRoomGrid(player, cell.cellX, cell.cellZ, cell.level, base.roomType, cell.rotation)
                    }
                    val belowLevel = cell.level - 1
                    if (belowLevel >= 0) {
                        removeStairOverlay(player, belowLevel, cell.cellX, cell.cellZ, 0)
                    }
                    anim(REMOVE_ANIM)
                    with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
                    return
                }
                val aboveLevel = cell.level + 1
                if (aboveLevel <= 2 && PohInstance.hasRoom(player, cell.cellX, cell.cellZ, aboveLevel)) {
                    val abovePacked = PohInstance.getRoom(player, cell.cellX, cell.cellZ, aboveLevel)
                    if (abovePacked != 0 && PohDefinitions.isStairDownRoom(abovePacked shr 2)) {
                        removeStairOverlay(player, aboveLevel, cell.cellX, cell.cellZ, 0)
                        PohInstance.removeRoomFromGrid(player, cell.cellX, cell.cellZ, aboveLevel)
                        anim(REMOVE_ANIM)
                        with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
                        return
                    }
                }
            } else {
                removeFurniture(player, cell.level, cell.cellX, cell.cellZ, foundHotspotIndex)
            }
        }
        anim(REMOVE_ANIM)
    }

    private suspend fun ProtectedAccess.openBuildMenu(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) {
            mes("You need to be in building mode to do that.")
            return
        }

        val clickedId = event.loc.id
        val hotspot = markerToHotspot[clickedId]
        if (hotspot == null) {
            mes("There is nothing to build here.")
            return
        }

        val furniture = PohDefinitions.hotspotFurniture(hotspot)
        if (furniture.isEmpty()) {
            mes("There is nothing to build here.")
            return
        }

        val markerLoc = event.loc

        ifOpenMainModal("interface.poh_furniture_creation")

        val hasCrystalSaw = inv.contains("obj.eyeglo_crystal_saw")
        val effectiveLevel = player.constructionLvl + if (hasCrystalSaw) 3 else 0

        var slotCount = 0
        val slotFurniture = mutableListOf<FurnitureRow>()

        val menuCell = getCellInfo(player, markerLoc.coords)
        val hideRugs = roomHasDownStair(player, menuCell)

        for (item in furniture) {
            if (slotCount >= MAX_FURNITURE_SLOTS) break
            if (item.hiddenInBuildMenu != null && item.hiddenInBuildMenu != 0) {
                continue
            }
            if (hideRugs && PohDefinitions.isRug(item)) continue

            val levelReq = item.levelRequirement.firstOrNull()?.t1 ?: 1
            val canBuild = effectiveLevel >= levelReq
            val description = buildFurnitureDescription(item)

            player.runClientScript(
                CS2_FURNITURE_ENTRY,
                slotCount + 1,
                item.rowId,
                levelReq,
                description,
                if (canBuild) 1 else 0,
            )

            slotFurniture.add(item)
            slotCount++
        }

        if (slotCount == 0) {
            ifClose()
            mes("There is nothing to build here.")
            return
        }

        player.runClientScript(CS2_FURNITURE_FINALISE, slotCount, 0)

        ifSetEvents(
            "component.poh_furniture_creation:contents",
            1..slotCount,
            IfEvent.PauseButton,
        )

        val input = pauseButton()

        val selectedIndex = input.subcomponent - 1
        if (selectedIndex < 0 || selectedIndex >= slotFurniture.size) {
            ifClose()
            return
        }

        val selected = slotFurniture[selectedIndex]
        buildFurniture(selected, markerLoc)
    }

    private suspend fun ProtectedAccess.buildFurniture(
        furniture: FurnitureRow,
        markerLoc: BoundLocInfo,
    ) {
        val isAdmin = player.modLevel.isAtLeast(Rights.ADMINISTRATOR)
        val hasCrystalSaw = inv.contains("obj.eyeglo_crystal_saw")
        val effectiveLevel = player.constructionLvl + if (hasCrystalSaw) 3 else 0
        val levelReq = furniture.levelRequirement.firstOrNull()?.t1 ?: 1
        if (effectiveLevel < levelReq && !isAdmin) {
            mes("You need a Construction level of $levelReq to build that.")
            return
        }

        if (!isAdmin) {
            if (HAMMERS.none(inv::contains)) {
                mes("You need a hammer to build that.")
                return
            }

            if (!hasCrystalSaw && SAWS.none(inv::contains)) {
                mes("You need a saw to build that.")
                return
            }

            val missing = furniture.materialCost.mapNotNull { material ->
                val name = resolveMaterial(material.t0.internalName)
                if (name == null || inv.count(name) < material.t1) material else null
            }
            if (missing.isNotEmpty()) {
                mes("You don't have all the required materials.")
                return
            }
        }

        val rugVariant = PohDefinitions.rugVariant(furniture)
        val multiTile = if (rugVariant == null) PohDefinitions.getMultiTileDef(furniture) else null
        val resolvedBuiltLoc =
            if (rugVariant == null && multiTile == null) PohDefinitions.resolveBuiltLoc(furniture) else null
        if (rugVariant == null && multiTile == null && resolvedBuiltLoc == null) {
            if (!PohDefinitions.isRug(furniture)) {
                logger.error { "POH: failed to resolve loc for '${furniture.modelObj.internalName}' (furniture: ${furniture.name})" }
            }
            mes("You can't build that here.")
            return
        }

        val guardCell = getCellInfo(player, markerLoc.coords)
        if (rugVariant != null && roomHasDownStair(player, guardCell)) {
            mes("You can't build a rug over the staircase.")
            return
        }

        var finalBuiltLoc = resolvedBuiltLoc
        var savedRowId = furniture.rowId
        var stairGoesDown = false
        if (resolvedBuiltLoc != null && PohDefinitions.isStraightStaircase(furniture)) {
            val goUp = choice2(
                choice1 = "Up",
                result1 = true,
                choice2 = "Down",
                result2 = false,
                title = "Build stairs in which direction?",
            )
            if (!goUp) {
                stairGoesDown = true
                finalBuiltLoc = PohDefinitions.stairDownLoc(furniture) ?: resolvedBuiltLoc
                savedRowId = PohDefinitions.stairDownRowId(furniture) ?: furniture.rowId
            }
        }

        val nailMaterial =
            if (isAdmin) null
            else furniture.materialCost.firstOrNull { isNailMaterial(it.t0.internalName) }
        val nailObj = nailMaterial?.let { resolveMaterial(it.t0.internalName) }

        // Packet order copied from the live game: animation, then the materials leaving the
        // backpack, then the sound, then the menu closing, and the experience last.
        val planting = isPlanting(furniture)
        if (nailMaterial == null) {
            if (planting) {
                anim(PLANT_ANIM)
                spotanim(PLANT_SPOTANIM, height = PLANT_SPOTANIM_HEIGHT)
            } else {
                anim(BUILD_ANIM)
            }
        }

        if (!isAdmin) {
            for (material in furniture.materialCost) {
                if (material === nailMaterial) continue
                val name = resolveMaterial(material.t0.internalName) ?: continue
                invDel(inv, name, material.t1)
            }
        }

        if (nailMaterial == null) soundSynth(if (planting) PLANT_SOUND else BUILD_SOUND)
        ifClose()
        if (nailMaterial != null && nailObj != null) {
            if (!driveNails(nailObj, nailMaterial.t1)) return
        }

        val cell = getCellInfo(player, markerLoc.coords)

        if (PohDefinitions.isStraightStaircase(furniture) && stairGoesDown) {
            removeRugFromRoom(player, cell)
            val packed = PohInstance.getRoom(player, cell.cellX, cell.cellZ, cell.level)
            PohDefinitions.stairDownVariant(packed shr 2)?.let { aRoom ->
                PohInstance.setRoomGrid(player, cell.cellX, cell.cellZ, cell.level, aRoom.roomType, cell.rotation)
            }
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            saveStairOverlay(player, cell.level, cell.cellX, cell.cellZ, hsIndex, savedRowId)
            autoBuildDungeonBelow(player, cell)
            val belowLevel = cell.level - 1
            if (belowLevel >= 0 && PohInstance.hasRoom(player, cell.cellX, cell.cellZ, belowLevel)) {
                saveStairOverlay(player, belowLevel, cell.cellX, cell.cellZ, 0, furniture.rowId)
            }
            awardBuildXp(furniture)
            with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
            return
        }

        if (PohDefinitions.isStraightStaircase(furniture) && !stairGoesDown) {
            removeRugFromRoom(player, cell)
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            saveStairOverlay(player, cell.level, cell.cellX, cell.cellZ, hsIndex, savedRowId)
            autoBuildRoomAbove(player, cell, furniture)
            awardBuildXp(furniture)
            with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
            return
        }

        if (rugVariant != null) {
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            val zone = ZoneKey.from(markerLoc.coords)
            for (loc in locRepo.findAll(zone).toList()) {
                if (markerToHotspotIndex[loc.id] != hsIndex) continue
                val markerName = ServerCacheManager.getObject(loc.id)?.internalName ?: continue
                val builtId = PohDefinitions.rugPartLocId(markerName, rugVariant) ?: continue
                val builtType = ServerCacheManager.getObject(builtId) ?: continue
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, builtType, Int.MAX_VALUE, loc.angle.turn(cell.rotation), loc.shape)
            }
            saveFurniture(player, cell.level, cell.cellX, cell.cellZ, hsIndex, furniture.rowId)
        } else if (multiTile != null) {
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            val swapMap = multiTile.tiles.associate { it.markerLocId to it.builtLocId }
            val zone = ZoneKey.from(markerLoc.coords)
            val toSwap = locRepo.findAll(zone)
                .filter { swapMap.containsKey(it.id) && markerToHotspotIndex[it.id] == hsIndex }
                .toList()
            for (loc in toSwap) {
                val builtLocId = swapMap[loc.id] ?: continue
                val builtLocType = ServerCacheManager.getObject(builtLocId) ?: continue
                locRepo.del(loc, Int.MAX_VALUE)
                @Suppress("DEPRECATION")
                locRepo.add(loc.coords, builtLocType, Int.MAX_VALUE, loc.angle.turn(cell.rotation), loc.shape)
            }
            saveFurniture(player, cell.level, cell.cellX, cell.cellZ, hsIndex, furniture.rowId)
        } else {
            val builtLocType = finalBuiltLoc!!
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            if (PohDefinitions.isStraightStaircase(furniture)) {
                val zone = ZoneKey.from(markerLoc.coords)
                val stairMarkers = locRepo.findAll(zone).filter {
                    markerToHotspotIndex[it.id] == hsIndex &&
                        ServerCacheManager.getObject(it.id)?.internalName?.contains("stairs") == true
                }.toList()
                if (stairMarkers.isNotEmpty()) {
                    for (target in stairMarkers) {
                        locRepo.del(target, Int.MAX_VALUE)
                        @Suppress("DEPRECATION")
                        locRepo.add(target.coords, builtLocType, Int.MAX_VALUE, target.angle.turn(cell.rotation), target.shape)
                    }
                } else {
                    locRepo.del(markerLoc, Int.MAX_VALUE)
                    @Suppress("DEPRECATION")
                    locRepo.add(markerLoc.coords, builtLocType, Int.MAX_VALUE, markerLoc.angle.turn(cell.rotation), markerLoc.shape)
                }
                saveStairOverlay(player, cell.level, cell.cellX, cell.cellZ, hsIndex, savedRowId)
            } else {
                val zone = ZoneKey.from(markerLoc.coords)
                val sameMarkers = locRepo.findAll(zone).filter { it.id == markerLoc.id }.toList()
                if (sameMarkers.isNotEmpty()) {
                    for (target in sameMarkers) {
                        @Suppress("DEPRECATION")
                        locRepo.add(target.coords, builtLocType, Int.MAX_VALUE, target.angle.turn(cell.rotation), target.shape)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    locRepo.add(markerLoc.coords, builtLocType, Int.MAX_VALUE, markerLoc.angle.turn(cell.rotation), markerLoc.shape)
                }
                saveFurniture(player, cell.level, cell.cellX, cell.cellZ, hsIndex, savedRowId)
            }
        }

        awardBuildXp(furniture)

        val built = finalBuiltLoc
        if (built != null && (built.width > 1 || built.length > 1)) {
            with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
        }
    }

    private fun autoBuildDungeonBelow(player: Player, cell: CellInfo) {
        val belowLevel = cell.level - 1
        if (belowLevel < 0 || PohInstance.hasRoom(player, cell.cellX, cell.cellZ, belowLevel)) return
        val dungeon = PohDefinitions.roomsByRoomType[PohDefinitions.DUNGEON_STAIRS_ROOM_TYPE] ?: return
        val levelReq = dungeon.levelRequirement.firstOrNull()?.t1 ?: 70
        if (player.constructionLvl < levelReq) return
        PohInstance.setRoomGrid(player, cell.cellX, cell.cellZ, belowLevel, dungeon.roomType, cell.rotation)
    }

    private fun autoBuildRoomAbove(player: Player, cell: CellInfo, furniture: FurnitureRow) {
        val aboveLevel = cell.level + 1
        if (aboveLevel > 2) return
        val downRowId = PohDefinitions.stairDownRowId(furniture) ?: furniture.rowId
        if (PohInstance.hasRoom(player, cell.cellX, cell.cellZ, aboveLevel)) {
            saveStairOverlay(player, aboveLevel, cell.cellX, cell.cellZ, 0, downRowId)
            return
        }
        val packed = PohInstance.getRoom(player, cell.cellX, cell.cellZ, cell.level)
        if (packed == 0) return
        val dsRoom = PohDefinitions.stairDownVariant(packed shr 2) ?: return
        PohInstance.setRoomGrid(player, cell.cellX, cell.cellZ, aboveLevel, dsRoom.roomType, cell.rotation)
        saveStairOverlay(player, aboveLevel, cell.cellX, cell.cellZ, 0, downRowId)
    }

    private fun roomHasDownStair(player: Player, cell: CellInfo): Boolean {
        val packed = PohInstance.getRoom(player, cell.cellX, cell.cellZ, cell.level)
        if (packed == 0) return false
        return PohDefinitions.isStairDownRoom(packed shr 2)
    }

    private fun removeRugFromRoom(player: Player, cell: CellInfo) {
        val prefix = "${cell.level}_${cell.cellX}_${cell.cellZ}_"
        val map = player.attr[POH_FURNITURE_ATTR] ?: return
        val rugKeys = map.filter { (key, rowId) ->
            key.startsWith(prefix) && PohDefinitions.isRug(FurnitureRow.getRow(rowId))
        }.keys.toList()
        rugKeys.forEach { map.remove(it) }
    }

    private fun findMarkerForHotspot(
        player: Player,
        level: Int,
        cellX: Int,
        cellZ: Int,
        hotspotIndex: Int,
    ): Int? {
        val packed = PohInstance.getRoom(player, cellX, cellZ, level)
        if (packed == 0) return null
        val room = PohDefinitions.roomsByRoomType[packed shr 2] ?: return null
        val hotspot = room.hotspot.getOrNull(hotspotIndex) ?: return null
        for ((locId, hsIdx) in markerToHotspotIndex) {
            if (hsIdx == hotspotIndex && markerToHotspot[locId]?.rowId == hotspot.rowId) return locId
        }
        return null
    }

    data class CellInfo(val level: Int, val cellX: Int, val cellZ: Int, val rotation: Int)

    private fun ProtectedAccess.getCellInfo(player: Player, coords: CoordGrid): CellInfo {
        val region = with(pohInstance) { player.pohRegion } ?: return CellInfo(0, 0, 0, 0)
        val level = coords.level
        val cellX = (coords.x - region.southWest.x) / 8 - PohInstance.REGION_OFFSET
        val cellZ = (coords.z - region.southWest.z) / 8 - PohInstance.REGION_OFFSET
        val packed = PohInstance.getRoom(player, cellX, cellZ, level)
        val rotation = if (packed != 0) packed and 3 else 0
        return CellInfo(level, cellX, cellZ, rotation)
    }

    /**
     * Planting a sapling pays the same amount into Farming as it does into Construction — a bagged
     * plant 1 gives 31 of each, a bagged plant 2 gives 70 of each, a bagged nice tree 44 of each.
     */
    private fun ProtectedAccess.awardBuildXp(furniture: FurnitureRow) {
        val xp = (PohDefinitions.buildXp(furniture) ?: 0).toDouble()
        if (xp <= 0.0) return
        statAdvance("stat.construction", xp)
        if (isPlanting(furniture)) statAdvance("stat.farming", xp)
    }


    private fun buildFurnitureDescription(furniture: FurnitureRow): String {
        val materials = furniture.materialCost
        if (materials.isEmpty()) {
            return furniture.name
        }

        val materialLines = materials.joinToString("\n") { material ->
            "${material.t1} x ${materialDisplayName(material.t0)}"
        }

        return "${furniture.name}|$materialLines"
    }

    private fun materialDisplayName(item: ItemServerType): String {
        if (item.name.isNotBlank()) return item.name
        return when (item.internalName.removePrefix("obj.")) {
            "woodplank" -> "Plank"
            "plank_oak" -> "Oak plank"
            "plank_teak" -> "Teak plank"
            "plank_mahogany" -> "Mahogany plank"
            "any_nails" -> "Nails"
            "nails_bronze" -> "Bronze nails"
            "nails_iron" -> "Iron nails"
            "nails_black" -> "Black nails"
            "nails" -> "Steel nails"
            "nails_mithril" -> "Mithril nails"
            "nails_adamant" -> "Adamantite nails"
            "nails_rune" -> "Rune nails"
            "nails_dragon" -> "Dragon nails"
            "limestonebrick" -> "Limestone brick"
            "steel_bar" -> "Steel bar"
            "softclay" -> "Soft clay"
            "cloth" -> "Bolt of cloth"
            "gold_leaf" -> "Gold leaf"
            "marble_block" -> "Marble block"
            "poh_magic_crystal" -> "Magic stone"
            "hammer" -> "Hammer"
            "poh_saw" -> "Saw"
            else -> item.internalName.removePrefix("obj.").replace("_", " ").replaceFirstChar { it.uppercase() }
        }
    }

    private fun isNailMaterial(name: String): Boolean =
        name.removePrefix("obj.") in NAIL_OBJS

    /**
     * Maps a `furniture:material_cost` obj to one the player can actually be holding. Every nailed
     * piece costs `obj.any_nails`, which is a menu placeholder (it is named "Steel nails" but no
     * drop or shop ever hands it out), so it stands for whichever real nails are in the backpack.
     * Inventory order decides which, since the game gives no signal about preferring a tier.
     */
    private fun ProtectedAccess.resolveMaterial(name: String): String? {
        if (name.removePrefix("obj.") != ANY_NAILS) return name
        return inv.firstNotNullOfOrNull { obj ->
            obj?.id?.let(ServerCacheManager::getItem)?.internalName?.takeIf {
                it.removePrefix("obj.") in REAL_NAIL_OBJS
            }
        }
    }

    private fun isPlanting(furniture: FurnitureRow): Boolean =
        furniture.materialCost.any { it.t0.internalName.startsWith(SAPLING_OBJ_PREFIX) }

    /**
     * Drives [needed] nails home, one attempt per tick, replaying the build animation every tick
     * and the hammer every second tick. A bent nail is consumed without counting towards [needed],
     * so the nails a piece of furniture actually eats is open-ended; the materials have already
     * been taken by the time this runs, matching the live game, where running dry part-way through
     * loses them.
     *
     * Returns false if the player ran out of nails.
     */
    private suspend fun ProtectedAccess.driveNails(nailName: String, needed: Int): Boolean {
        var driven = 0
        var tick = 0
        anim(BUILD_ANIM)
        soundSynth(BUILD_SOUND)
        while (driven < needed) {
            delay(1)
            tick++
            if (inv.count(nailName) < 1) {
                mes("You've run out of nails.")
                return false
            }
            invDel(inv, nailName, 1)
            if (rollNailBend(nailName)) {
                spam("You accidentally bend a nail.")
            } else {
                spam("You use a nail.")
                driven++
            }
            anim(BUILD_ANIM)
            if (tick % 2 == 0 || driven == needed) soundSynth(BUILD_SOUND)
        }
        return true
    }

    /**
     * Chance for a nail to bend, as a percentage. Measured from rsprox captures: iron nails bend
     * 570 times in 1,416 attempts (40.3%), with no drift across Construction levels 15-32, so the
     * rate is fixed per nail type rather than scaling with the skill.
     */
    private fun rollNailBend(nailName: String): Boolean {
        val chance = when (nailName.removePrefix("obj.")) {
            "nails_bronze" -> 50
            "any_nails", "nails_iron" -> 40
            "nails" -> 32
            "nails_black" -> 24
            "nails_mithril" -> 16
            "nails_adamant" -> 8
            "nails_rune" -> 2
            "nails_dragon" -> 2
            else -> 40
        }
        return (1..100).random() <= chance
    }

    companion object {
        /**
         * How many entries the build menu can show, from the slot-to-component map the client
         * itself reads (`enum.poh_furniture_creation_slots`). A hotspot with more buildable pieces
         * than this has nowhere to draw the rest.
         */
        private val MAX_FURNITURE_SLOTS: Int by lazy {
            EnumHelper.of("enum.poh_furniture_creation_slots".asRSCM(RSCMType.ENUM))
                .enum
                .values
                .keys
                .count { (it as? Number)?.toInt()?.let { slot -> slot > 0 } == true }
        }

        private val CS2_FURNITURE_ENTRY: Int by lazy {
            "clientscript.[clientscript,poh_furniture_creation_entry]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        private val CS2_FURNITURE_FINALISE: Int by lazy {
            "clientscript.[clientscript,script1406]"
                .asRSCM(RSCMType.CLIENTSCRIPT)
        }
        private val BUILD_HOTSPOT_CATEGORY: Int by lazy {
            "category.poh_build_hotspot".asRSCM(RSCMType.CATEGORY)
        }

        /** Both tools have a wieldable and an off-hand form, and either satisfies the check. */
        private val HAMMERS =
            listOf("obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")

        private val SAWS =
            listOf("obj.poh_saw", "obj.wearable_saw", "obj.wearable_saw_offhand")

        private const val ANY_NAILS = "any_nails"
        private const val BUILD_ANIM = "seq.human_poh_build"
        private const val BUILD_SOUND = "synth.poh_build_wood"
        private const val REMOVE_ANIM = "seq.human_throw_away"
        private const val SAPLING_OBJ_PREFIX = "obj.poh_sapling_"

        // Planting a sapling in the garden is the watering-can action, not a build.
        private const val PLANT_ANIM = "seq.farming_watering"
        private const val PLANT_SOUND = "synth.farming_watering"
        private const val PLANT_SPOTANIM = "spotanim.farming_wateringcan_water_spotanim"
        private const val PLANT_SPOTANIM_HEIGHT = 92

        private val REAL_NAIL_OBJS =
            setOf(
                "nails",
                "nails_bronze",
                "nails_iron",
                "nails_black",
                "nails_mithril",
                "nails_adamant",
                "nails_rune",
                "nails_dragon",
            )

        private val NAIL_OBJS = REAL_NAIL_OBJS + ANY_NAILS

        val POH_FURNITURE_ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_furniture")
        val POH_STAIR_OVERLAY_ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_stair_overlay")
        private val staticMarkerToHotspotIndex = HashMap<Int, Int>()

        fun getMarkerToHotspotIndex(): Map<Int, Int> = staticMarkerToHotspotIndex

        fun furnitureKey(level: Int, cellX: Int, cellZ: Int, hotspotIndex: Int): String =
            "${level}_${cellX}_${cellZ}_$hotspotIndex"

        fun saveFurniture(player: Player, level: Int, cellX: Int, cellZ: Int, hotspotIndex: Int, furnitureRowId: Int) {
            val map = player.attr.getOrPut(POH_FURNITURE_ATTR) { mutableMapOf() }
            map[furnitureKey(level, cellX, cellZ, hotspotIndex)] = furnitureRowId
        }

        fun removeFurniture(player: Player, level: Int, cellX: Int, cellZ: Int, hotspotIndex: Int) {
            val map = player.attr[POH_FURNITURE_ATTR] ?: return
            map.remove(furnitureKey(level, cellX, cellZ, hotspotIndex))
        }

        fun getSavedFurniture(player: Player): Map<String, Int> {
            return player.attr[POH_FURNITURE_ATTR] ?: emptyMap()
        }

        fun saveStairOverlay(player: Player, level: Int, cellX: Int, cellZ: Int, hotspotIndex: Int, furnitureRowId: Int) {
            val map = player.attr.getOrPut(POH_STAIR_OVERLAY_ATTR) { mutableMapOf() }
            map[furnitureKey(level, cellX, cellZ, hotspotIndex)] = furnitureRowId
        }

        fun removeStairOverlay(player: Player, level: Int, cellX: Int, cellZ: Int, hotspotIndex: Int) {
            val map = player.attr[POH_STAIR_OVERLAY_ATTR] ?: return
            map.remove(furnitureKey(level, cellX, cellZ, hotspotIndex))
        }

        fun getStairOverlays(player: Player): Map<String, Int> {
            return player.attr[POH_STAIR_OVERLAY_ATTR] ?: emptyMap()
        }
    }
}
