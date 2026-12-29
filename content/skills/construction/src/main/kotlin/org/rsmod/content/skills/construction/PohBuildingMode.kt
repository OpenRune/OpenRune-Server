package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.EnumHelper
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onOpLocCategory4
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
    private val templates: PohTemplates,
) : PluginScript() {

    private val logger = InlineLogger()
    private val markerToHotspot = HashMap<Int, PohHotspotRow>()
    private val markerToHotspotIndex = HashMap<Int, Int>()
    private val markerGroups = HashMap<Int, List<Int>>()

    override fun ScriptContext.startup() {
        loadHotspotCatalog()
        onOpLocCategory5("category.poh_build_hotspot") { openBuildMenu(it) }
        onOpLocCategory4("category.poh_built_furniture") { upgradeFurniture(it.loc) }
        onOpLocCategory5("category.poh_built_furniture") { removeFurniturePrompt(it) }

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

    private class BuiltFurniture(
        val hotspotIndex: Int,
        val furniture: FurnitureRow,
        val fromOverlay: Boolean,
    )

    private fun ProtectedAccess.findBuilt(loc: BoundLocInfo): BuiltFurniture? {
        val cell = getCellInfo(player, loc.coords)
        val clickedHotspot = hotspotAt(player, loc.coords)

        var found: BuiltFurniture? = null
        for ((key, rowId) in getSavedFurniture(player)) {
            val hotspotIndex = hotspotInCell(key, cell) ?: continue
            val furniture = FurnitureRow.getRow(rowId)
            val rugVariant = PohDefinitions.rugVariant(furniture)
            val multiTile = if (rugVariant == null) PohDefinitions.getMultiTileDef(furniture) else null
            val matches = when {
                rugVariant != null -> loc.id in PohDefinitions.rugPartLocIds(rugVariant)
                multiTile != null -> multiTile.tiles.any { it.builtLocId == loc.id }
                else -> PohBuiltLocs.resolve(player, key, furniture)?.id == loc.id
            }
            if (matches && (found == null || hotspotIndex == clickedHotspot)) {
                found = BuiltFurniture(hotspotIndex, furniture, fromOverlay = false)
                if (clickedHotspot == null || clickedHotspot == hotspotIndex) break
            }
        }
        if (found != null) return found

        for ((key, rowId) in getStairOverlays(player)) {
            val hotspotIndex = hotspotInCell(key, cell) ?: continue
            val furniture = FurnitureRow.getRow(rowId)
            if (PohDefinitions.resolveBuiltLoc(furniture)?.id == loc.id) {
                return BuiltFurniture(hotspotIndex, furniture, fromOverlay = true)
            }
        }
        return null
    }

    private fun hotspotInCell(key: String, cell: CellInfo): Int? {
        val hotspotIndex = key.substringAfterLast('_').toIntOrNull() ?: return null
        val inCell = key == furnitureKey(cell.level, cell.cellX, cell.cellZ, hotspotIndex)
        return hotspotIndex.takeIf { inCell }
    }

    private suspend fun ProtectedAccess.removeFurniturePrompt(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) return

        val cell = getCellInfo(player, event.loc.coords)
        val built = findBuilt(event.loc)
        if (built == null) {
            mes("Nothing to remove.")
            return
        }
        val foundHotspotIndex = built.hotspotIndex
        val foundFurniture = built.furniture
        val fromOverlay = built.fromOverlay
        val isNexus = event.loc.id in NEXUS_LOCS
        if (isNexus && PohNexus.saved(player).teleports.isNotEmpty()) {
            mesbox(NEXUS_REMOVAL_WARNING)
        }

        val remove = choice2(
            choice1 = "Yes.",
            result1 = true,
            choice2 = "No.",
            result2 = false,
            title = "Really remove it?",
        )
        if (!remove) return

        val clicked = ServerCacheManager.getObject(event.loc.id)?.internalName
        val amulet = PohMountedAmulet.entries.firstOrNull { clicked in it.locs }
        if (amulet != null && invAdd(inv, amulet.returnedObj).failure) {
            // UNVERIFIED: wording
            mes("You don't have enough inventory space.")
            return
        }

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
                val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, foundHotspotIndex)
                PohPortalDestinations.set(player, key, null)
                if (isNexus) PohNexus.clear(player)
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
        val menuCell = getCellInfo(player, markerLoc.coords)
        val hideRugs = roomHasDownStair(player, menuCell)
        val options =
            furniture.filter {
                val hidden = it.hiddenInBuildMenu != null && it.hiddenInBuildMenu != 0
                !hidden && !(hideRugs && PohDefinitions.isRug(it))
            }

        val selected = chooseFurniture(hotspot, options, standing = null) ?: return
        buildFurniture(selected, markerLoc)
    }

    /** Lets the player pick from [options] what to build where [standing] is now, if anything. */
    private suspend fun ProtectedAccess.chooseFurniture(
        hotspot: PohHotspotRow,
        options: List<FurnitureRow>,
        standing: FurnitureRow?,
    ): FurnitureRow? {
        if (options.isEmpty()) {
            mes("There is nothing to build here.")
            return null
        }
        ifOpenMainModal("interface.poh_furniture_creation")

        val hasCrystalSaw = inv.contains("obj.eyeglo_crystal_saw")
        val effectiveLevel = player.constructionLvl + if (hasCrystalSaw) 3 else 0
        val shown = options.take(MAX_FURNITURE_SLOTS)
        for ((index, item) in shown.withIndex()) {
            val levelReq = item.levelRequirement.firstOrNull()?.t1 ?: 1
            val source = PohDefinitions.upgradeSource(hotspot, item)
            val canBuild = effectiveLevel >= levelReq && source?.rowId == standing?.rowId
            player.runClientScript(
                CS2_FURNITURE_ENTRY,
                index + 1,
                item.rowId,
                levelReq,
                buildFurnitureDescription(item, source),
                if (canBuild) 1 else 0,
            )
        }

        player.runClientScript(CS2_FURNITURE_FINALISE, shown.size, 0)

        ifSetEvents(
            "component.poh_furniture_creation:contents",
            1..shown.size,
            IfEvent.PauseButton,
        )

        val selected = shown.getOrNull(pauseButton().subcomponent - 1)
        if (selected == null) {
            ifClose()
            return null
        }
        val source = PohDefinitions.upgradeSource(hotspot, selected)
        if (source != null && source.rowId != standing?.rowId) {
            // UNVERIFIED: wording
            mes("You need to build the ${source.name.lowercase()} before you can build that.")
            return null
        }
        return selected
    }

    private suspend fun ProtectedAccess.upgradeFurniture(loc: BoundLocInfo) {
        if (!player.pohBuildingMode) {
            mes("You need to be in building mode to do that.")
            return
        }
        val cell = getCellInfo(player, loc.coords)
        val built = findBuilt(loc) ?: return
        val roomType = PohInstance.getRoom(player, cell.cellX, cell.cellZ, cell.level) shr 2
        val room = PohDefinitions.roomsByRoomType[roomType] ?: return
        val hotspot = room.hotspot.getOrNull(built.hotspotIndex) ?: return
        val options =
            PohDefinitions.hotspotFurniture(hotspot).filter {
                PohDefinitions.upgradeSource(hotspot, it)?.rowId == built.furniture.rowId
            }
        val upgrade = chooseFurniture(hotspot, options, built.furniture) ?: return
        if (!meetsBuildRequirements(upgrade)) return
        val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, built.hotspotIndex)
        val upgraded = PohBuiltLocs.resolve(player, key, upgrade)
        if (upgraded == null) {
            logger.error { "POH: no loc for upgrade '${upgrade.modelObj.internalName}'" }
            mes("You can't build that here.")
            return
        }
        if (!spendMaterials(upgrade)) return

        val standing =
            locRepo.findAll(ZoneKey.from(loc.coords))
                .filter { it.id == loc.id && hotspotAt(player, it.coords) == built.hotspotIndex }
                .toList()
        if (standing.isEmpty()) {
            locRepo.change(loc, upgraded, Int.MAX_VALUE)
        }
        for (part in standing) {
            locRepo.change(part, upgraded, Int.MAX_VALUE)
        }
        saveFurniture(player, cell.level, cell.cellX, cell.cellZ, built.hotspotIndex, upgrade.rowId)
        awardBuildXp(upgrade)
    }

    private fun ProtectedAccess.meetsBuildRequirements(furniture: FurnitureRow): Boolean {
        if (player.modLevel.isAtLeast(Rights.ADMINISTRATOR)) return true
        val hasCrystalSaw = inv.contains("obj.eyeglo_crystal_saw")
        val effectiveLevel = player.constructionLvl + if (hasCrystalSaw) 3 else 0
        val levelReq = furniture.levelRequirement.firstOrNull()?.t1 ?: 1
        val problem =
            when {
                effectiveLevel < levelReq ->
                    "You need a Construction level of $levelReq to build that."
                HAMMERS.none(inv::contains) -> "You need a hammer to build that."
                !hasCrystalSaw && SAWS.none(inv::contains) -> "You need a saw to build that."
                furniture.materialCost.any { PohNails.count(inv, it.t0.internalName) < it.t1 } ->
                    "You don't have all the required materials."
                else -> return true
            }
        mes(problem)
        return false
    }

    private suspend fun ProtectedAccess.spendMaterials(furniture: FurnitureRow): Boolean {
        val isAdmin = player.modLevel.isAtLeast(Rights.ADMINISTRATOR)
        val nailMaterial =
            if (isAdmin) null
            else furniture.materialCost.firstOrNull { PohNails.isNailMaterial(it.t0.internalName) }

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
                invDel(inv, material.t0.internalName, material.t1)
            }
        }

        if (nailMaterial == null) soundSynth(if (planting) PLANT_SOUND else BUILD_SOUND)
        ifClose()
        return nailMaterial == null || driveNails(nailMaterial.t0.internalName, nailMaterial.t1)
    }

    private suspend fun ProtectedAccess.buildFurniture(
        furniture: FurnitureRow,
        markerLoc: BoundLocInfo,
    ) {
        if (!meetsBuildRequirements(furniture)) return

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

        if (!spendMaterials(furniture)) return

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
            val hsIndex = markerToHotspotIndex[markerLoc.id] ?: 0
            val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, hsIndex)
            val builtLocType = PohBuiltLocs.resolve(player, key, furniture) ?: finalBuiltLoc!!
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

    /** Furniture of the same kind can fill several hotspots of a room; its tile tells them apart. */
    private fun hotspotAt(player: Player, coords: CoordGrid): Int? {
        val room = pohInstance.roomAt(player, coords) ?: return null
        return templates
            .locsIn(room.row, pohInstance.houseStyle(player), room.zone, room.rotation)
            .firstOrNull { it.coords == coords && it.id in markerToHotspotIndex }
            ?.let { markerToHotspotIndex[it.id] }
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

    private fun ProtectedAccess.awardBuildXp(furniture: FurnitureRow) {
        val xp = (PohDefinitions.buildXp(furniture) ?: 0).toDouble()
        if (xp <= 0.0) return
        statAdvance("stat.construction", xp)
        if (isPlanting(furniture)) statAdvance("stat.farming", xp)
    }

    private fun buildFurnitureDescription(
        furniture: FurnitureRow,
        upgradeSource: FurnitureRow?,
    ): String {
        val materials =
            listOfNotNull(upgradeSource?.let { "1 x ${it.name}" }) +
                furniture.materialCost.map { "${it.t1} x ${materialDisplayName(it.t0)}" }
        if (materials.isEmpty()) return furniture.name
        return "${furniture.name}|${materials.joinToString("<br>")}"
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

    private fun isPlanting(furniture: FurnitureRow): Boolean =
        furniture.materialCost.any { it.t0.internalName.startsWith(SAPLING_OBJ_PREFIX) }

    private suspend fun ProtectedAccess.driveNails(material: String, needed: Int): Boolean {
        var driven = 0
        var tick = 0
        anim(BUILD_ANIM)
        soundSynth(BUILD_SOUND)
        while (driven < needed) {
            delay(1)
            tick++
            val nailName = PohNails.next(inv, material)
            if (nailName == null || invDel(inv, nailName, 1).failure) {
                mes("You've run out of nails.")
                return false
            }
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

        private val HAMMERS =
            listOf("obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")

        private val SAWS =
            listOf("obj.poh_saw", "obj.wearable_saw", "obj.wearable_saw_offhand")

        private val NEXUS_LOCS: Set<Int> by lazy {
            listOf(
                "loc.poh_nexus_portal_1",
                "loc.poh_nexus_portal_2",
                "loc.poh_nexus_portal_3",
                "loc.poh_nexus_portal_league_5",
            )
                .mapTo(HashSet()) { it.asRSCM(RSCMType.LOC) }
        }

        // UNVERIFIED: wording
        const val NEXUS_REMOVAL_WARNING =
            "Your portal nexus still holds teleports. If you remove it, you will have to pay for " +
                "every one of them again."

        private const val BUILD_ANIM = "seq.human_poh_build"
        private const val BUILD_SOUND = "synth.poh_build_wood"
        private const val REMOVE_ANIM = "seq.human_throw_away"
        private const val SAPLING_OBJ_PREFIX = "obj.poh_sapling_"

        private const val PLANT_ANIM = "seq.farming_watering"
        private const val PLANT_SOUND = "synth.farming_watering"
        private const val PLANT_SPOTANIM = "spotanim.farming_wateringcan_water_spotanim"
        private const val PLANT_SPOTANIM_HEIGHT = 92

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
