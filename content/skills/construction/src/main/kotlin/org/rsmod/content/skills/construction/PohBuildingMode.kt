package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.enums.PohFurnitureEnums
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLocCategory4
import org.rsmod.api.script.onOpLocCategory5
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohHotspotRow
import org.rsmod.content.other.pets.PetHouse
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.rooms.JewelleryBox
import org.rsmod.content.skills.construction.rooms.PetHouseLimits
import org.rsmod.content.skills.construction.rooms.ThroneFloors
import org.rsmod.content.skills.construction.rooms.storedCostumesRefusal
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohBuildingMode @Inject constructor(
    private val locRepo: LocRepository,
    private val pohInstance: PohInstance,
    private val templates: PohTemplates,
    private val throneFloors: ThroneFloors,
) : PluginScript() {

    private val logger = InlineLogger()

    override fun ScriptContext.startup() {
        loadTables()
        onOpLocCategory5("category.poh_build_hotspot") { openBuildMenu(it) }
        onOpLocCategory4("category.poh_built_furniture") {
            if (isOublietteCage(it.loc)) buildIntoCage(it.loc) else upgradeFurniture(it.loc)
        }
        onOpLocCategory5("category.poh_built_furniture") { removeFurniturePrompt(it) }
    }

    /** These objects read their data on first use. Naming them makes missing data fail at boot. */
    private fun loadTables() {
        listOf(
            PohDefinitions,
            PohFurnitureParts,
            PohNails,
            PohNexusTeleports,
            PohStairs,
            PohStyledFurniture,
            JewelleryBox,
        )
    }

    private class BuiltFurniture(
        val hotspotIndex: Int,
        val furniture: FurnitureRow,
    )

    private fun ProtectedAccess.findBuilt(loc: BoundLocInfo): BuiltFurniture? {
        val cell = getCellInfo(player, loc.coords)
        val clickedHotspot = hotspotAt(player, loc.coords)
        val isCage = ThroneFloors.isCage(loc.id)

        var found: BuiltFurniture? = null
        for ((key, rowId) in getSavedFurniture(player)) {
            val hotspotIndex = hotspotInCell(key, cell) ?: continue
            val furniture = FurnitureRow.getRow(rowId)
            val matches =
                PohDefinitions.getMultiTileDef(furniture)?.tiles?.any { it.builtLocId == loc.id }
                    ?: (PohBuiltLocs.resolve(player, key, furniture)?.id == loc.id ||
                        isCage && hotspotIndex == clickedHotspot)
            if (matches && (found == null || hotspotIndex == clickedHotspot)) {
                found = BuiltFurniture(hotspotIndex, furniture)
                if (clickedHotspot == null || clickedHotspot == hotspotIndex) break
            }
        }
        return found
    }

    private fun hotspotInCell(key: String, cell: CellInfo): Int? {
        val hotspotIndex = key.substringAfterLast('_').toIntOrNull() ?: return null
        val inCell = key == furnitureKey(cell.level, cell.cellX, cell.cellZ, hotspotIndex)
        return hotspotIndex.takeIf { inCell }
    }

    private suspend fun ProtectedAccess.removeFurniturePrompt(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) return

        val cell = getCellInfo(player, event.loc.coords)
        val inCage = if (isOublietteCage(event.loc)) oublietteContents(event.loc) else null
        val built = inCage ?: findBuilt(event.loc)
        if (built == null) {
            mes("Nothing to remove.")
            return
        }
        val foundFurniture = built.furniture
        val isNexus = event.loc.id in NEXUS_LOCS
        if (isNexus && PohNexus.saved(player).teleports.isNotEmpty()) {
            mesbox(NEXUS_REMOVAL_WARNING)
        }

        if (event.loc.id in PetHouseLimits.byLoc && PetHouse.stored(player).isNotEmpty()) {
            mesbox("You can't remove the pet house while there are pets in it.")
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

        val clicked = ServerCacheManager.getObject(event.loc.id)?.internalName
        val refusal = clicked?.let(player::storedCostumesRefusal)
        if (refusal != null) {
            mes(refusal)
            return
        }
        val amulet = PohMountedAmulet.entries.firstOrNull { clicked in it.locs }
        if (amulet != null && invAdd(inv, amulet.returnedObj).failure) {
            // UNVERIFIED: wording
            mes("You don't have enough inventory space.")
            return
        }

        if (PohStairs.isStairs(foundFurniture)) {
            PohStairs.remove(player, cell.level, cell.cellX, cell.cellZ)
            anim(REMOVE_ANIM)
            with(pohInstance) { enterHouse(buildingMode = true) }
            return
        }

        takeDown(built, event.loc.coords)
        if (isNexus) PohNexus.clear(player)
    }

    private fun ProtectedAccess.takeDown(built: BuiltFurniture, coords: CoordGrid) {
        val cell = getCellInfo(player, coords)
        val furniture = built.furniture
        val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, built.hotspotIndex)
        throneFloors
            .find(player, coords)
            ?.takeIf { it.contains(coords) && throneFloors.hasCageStanding(it) }
            ?.let(throneFloors::openCage)
        restoreMarkers(player, key, furniture, coords)
        removeFurniture(player, cell.level, cell.cellX, cell.cellZ, built.hotspotIndex)
        PohPortalDestinations.set(player, key, null)
        if (PohStyledFurniture.isIcon(furniture)) refreshRoom(player, coords)
        anim(REMOVE_ANIM)
    }

    private fun ProtectedAccess.isOublietteCage(loc: BoundLocInfo): Boolean {
        val room = pohInstance.roomAt(player, loc.coords)?.row ?: return false
        return room.roomType == PohDefinitions.OUBLIETTE_ROOM_TYPE &&
            findBuilt(loc)?.hotspotIndex == CAGE_HOTSPOT
    }

    private fun ProtectedAccess.oublietteContents(loc: BoundLocInfo): BuiltFurniture? {
        val cell = getCellInfo(player, loc.coords)
        val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, CONTENTS_HOTSPOT)
        val contents = getSavedFurniture(player)[key] ?: return null
        return BuiltFurniture(CONTENTS_HOTSPOT, FurnitureRow.getRow(contents))
    }

    /** The cage keeps builders off the floor inside it, so the floor is worked on through it. */
    private suspend fun ProtectedAccess.buildIntoCage(loc: BoundLocInfo) {
        if (!player.pohBuildingMode) return
        val contents = oublietteContents(loc)
        if (contents == null) {
            openBuildMenu(loc, CONTENTS_HOTSPOT)
            return
        }
        val remove = choice2("Remove the contents of the oubliette", true, "Never mind", false)
        if (remove) takeDown(contents, loc.coords)
    }

    private fun ProtectedAccess.hasOublietteCage(cell: CellInfo): Boolean =
        furnitureKey(cell.level, cell.cellX, cell.cellZ, CAGE_HOTSPOT) in getSavedFurniture(player)

    private suspend fun ProtectedAccess.openBuildMenu(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) {
            mes("You need to be in building mode to do that.")
            return
        }

        openBuildMenu(event.loc, PohDefinitions.hotspotMarkers[event.loc.id])
    }

    private suspend fun ProtectedAccess.openBuildMenu(loc: BoundLocInfo, index: Int?) {
        val room = pohInstance.roomAt(player, loc.coords)?.row
        val hotspot = index?.let { room?.hotspot?.getOrNull(it) }
        if (hotspot == null) {
            mes("There is nothing to build here.")
            return
        }

        val furniture = PohDefinitions.hotspotFurniture(hotspot)
        if (furniture.isEmpty()) {
            mes("There is nothing to build here.")
            return
        }

        val options = furniture.filter { it.hiddenInBuildMenu == null || it.hiddenInBuildMenu == 0 }

        val selected = chooseFurniture(hotspot, options, standing = null) ?: return
        buildFurniture(selected, loc, index, hotspot)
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
        ifOpenMainModal(BUILD_MENU)

        val shown = options.take(MAX_FURNITURE_SLOTS)
        for ((index, item) in shown.withIndex()) {
            val levelReq = item.levelRequirement.firstOrNull()?.t1 ?: 1
            val source = PohDefinitions.upgradeSource(hotspot, item)
            val canBuild =
                effectiveLevel(item) >= levelReq &&
                    source?.rowId == standing?.rowId &&
                    shortfall(inv, item) == null &&
                    wateringCanShortfall(inv, item) == null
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
            ifCloseSub(BUILD_MENU)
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
        if (!PohDefinitions.isBuildable(upgrade)) {
            logger.error { "POH: no loc for upgrade '${upgrade.modelObj.internalName}'" }
            mes("You can't build that here.")
            return
        }
        if (!spendMaterials(upgrade)) return

        showParts(player, key, upgrade, hotspot, loc.coords)
        saveFurniture(player, cell.level, cell.cellX, cell.cellZ, built.hotspotIndex, upgrade.rowId)
        awardBuildXp(upgrade)
    }

    private fun ProtectedAccess.effectiveLevel(furniture: FurnitureRow): Int {
        val sawBoost = CRYSTAL_SAW in inv && !skipsCrystalSaw(furniture)
        return player.constructionLvl + if (sawBoost) 3 else 0
    }

    private suspend fun ProtectedAccess.meetsBuildRequirements(furniture: FurnitureRow): Boolean {
        if (player.modLevel.isAtLeast(Rights.ADMINISTRATOR)) return true
        val levelReq = furniture.levelRequirement.firstOrNull()?.t1 ?: 1
        if (effectiveLevel(furniture) < levelReq) {
            mesbox(
                "You need to have a Construction level of $levelReq to build that.",
                replacing = BUILD_MENU,
            )
            return false
        }
        val problem = shortfall(inv, furniture) ?: wateringCanShortfall(inv, furniture) ?: return true
        mes(problem)
        ifCloseSub(BUILD_MENU)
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
            val taken = mutableListOf<Pair<String, Int>>()
            for (material in furniture.materialCost) {
                if (material === nailMaterial) continue
                val name = material.t0.internalName
                if (invDel(inv, name, material.t1).failure) {
                    for ((takenName, takenCount) in taken) {
                        invAdd(inv, takenName, takenCount)
                    }
                    mes("You don't have all the required materials.")
                    ifCloseSub(BUILD_MENU)
                    return false
                }
                taken += name to material.t1
            }
        }

        if (nailMaterial == null) soundSynth(if (planting) PLANT_SOUND else BUILD_SOUND)
        ifClose()
        return nailMaterial == null || driveNails(nailMaterial.t0.internalName, nailMaterial.t1)
    }

    private suspend fun ProtectedAccess.buildFurniture(
        furniture: FurnitureRow,
        markerLoc: BoundLocInfo,
        hotspotIndex: Int,
        hotspot: PohHotspotRow,
    ) {
        if (!meetsBuildRequirements(furniture)) return

        if (!PohDefinitions.isBuildable(furniture)) {
            logger.error { "POH: no loc for '${furniture.modelObj.internalName}'" }
            mes("You can't build that here.")
            return
        }

        if (PohStairs.isStairs(furniture)) {
            buildStairs(furniture, markerLoc.coords)
            return
        }

        val cell = getCellInfo(player, markerLoc.coords)
        if (furniture.modelObjGameval in NEEDS_CAGE && !hasOublietteCage(cell)) {
            ifClose()
            mesbox("You must build a cage before you build that.")
            return
        }
        if (!spendMaterials(furniture)) return

        val key = furnitureKey(cell.level, cell.cellX, cell.cellZ, hotspotIndex)
        showParts(player, key, furniture, hotspot, markerLoc.coords)
        saveFurniture(player, cell.level, cell.cellX, cell.cellZ, hotspotIndex, furniture.rowId)
        if (PohStyledFurniture.isIcon(furniture)) refreshRoom(player, markerLoc.coords)

        awardBuildXp(furniture)
    }

    private suspend fun ProtectedAccess.buildStairs(stairs: FurnitureRow, coords: CoordGrid) {
        val cell = getCellInfo(player, coords)
        val goingUp =
            when {
                PohStairs.isSpiral(stairs) || cell.level == BASEMENT_LEVEL -> true
                cell.level == UPSTAIRS_LEVEL -> false
                else ->
                    choice2(
                        "Up",
                        true,
                        "Down",
                        false,
                        title = "Build stairs in which direction?",
                    )
            }
        if (!meetsBuildRequirements(stairs) || !spendMaterials(stairs)) return
        val end = if (goingUp) stairs else PohStairs.downEndOf(stairs)
        PohStairs.place(player, cell.level, cell.cellX, cell.cellZ, end)
        awardBuildXp(stairs)
        with(pohInstance) { enterHouse(buildingMode = true) }
    }

    private fun markersOf(player: Player, coords: CoordGrid, hotspotIndex: Int): List<LocInfo> {
        val room = pohInstance.roomAt(player, coords) ?: return emptyList()
        return templates
            .locsIn(room.row, pohInstance.houseStyle(player), room.zone, room.rotation)
            .filter { PohDefinitions.hotspotMarkers[it.id] == hotspotIndex }
    }

    private fun occupant(spot: LocInfo): LocInfo? =
        locRepo.findAll(spot.coords).firstOrNull { it.layer == spot.layer }

    private fun showParts(
        player: Player,
        key: String,
        furniture: FurnitureRow,
        hotspot: PohHotspotRow,
        coords: CoordGrid,
    ) {
        val markers = markersOf(player, coords, key.substringAfterLast('_').toInt())
        val parts = PohFurnitureParts.of(player, key, furniture, markers)
        if (PohFurnitureParts.hidesSpareMarkers(hotspot, furniture)) {
            for (marker in markers) {
                occupant(marker)?.let { locRepo.del(it, Int.MAX_VALUE) }
            }
        }
        for (part in parts) {
            locRepo.add(part, Int.MAX_VALUE)
        }
    }

    private fun restoreMarkers(
        player: Player,
        key: String,
        furniture: FurnitureRow,
        coords: CoordGrid,
    ) {
        val markers = markersOf(player, coords, key.substringAfterLast('_').toInt())
        for (part in PohFurnitureParts.of(player, key, furniture, markers)) {
            occupant(part)?.let { locRepo.del(it, Int.MAX_VALUE) }
        }
        for (marker in markers) {
            locRepo.add(marker, Int.MAX_VALUE)
        }
    }

    /** Shows everything in the room again, for when one piece decides how the others look. */
    private fun refreshRoom(player: Player, coords: CoordGrid) {
        val room = pohInstance.roomAt(player, coords) ?: return
        for ((index, hotspot) in room.row.hotspot.withIndex()) {
            val key = furnitureKey(room.level, room.cellX, room.cellZ, index)
            val rowId = getSavedFurniture(player)[key] ?: continue
            showParts(player, key, FurnitureRow.getRow(rowId), hotspot, coords)
        }
    }

    /** Furniture of the same kind can fill several hotspots of a room; its tile tells them apart. */
    private fun hotspotAt(player: Player, coords: CoordGrid): Int? {
        val room = pohInstance.roomAt(player, coords) ?: return null
        return templates
            .locsIn(room.row, pohInstance.houseStyle(player), room.zone, room.rotation)
            .firstOrNull { it.coords == coords && it.id in PohDefinitions.hotspotMarkers }
            ?.let { PohDefinitions.hotspotMarkers[it.id] }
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
        TrainingXpSource.note(player, "construction:${furniture.modelObjGameval}")
        statAdvance("stat.construction", xp)
        if (isPlanting(furniture)) {
            TrainingXpSource.note(player, "farming:${furniture.modelObjGameval}")
            statAdvance("stat.farming", xp)
        }
    }

    private fun buildFurnitureDescription(
        furniture: FurnitureRow,
        upgradeSource: FurnitureRow?,
    ): String {
        val materials =
            listOfNotNull(upgradeSource?.let { "${it.name}: 1" }) +
                furniture.materialCost.map { "${it.t0.name}: ${it.t1}" }
        if (materials.isEmpty()) return furniture.name
        val padded = materials + List((MATERIAL_LINES - materials.size).coerceAtLeast(0)) { "" }
        return "${furniture.name}|${padded.joinToString("<br>")}"
    }

    private fun isPlanting(furniture: FurnitureRow): Boolean =
        furniture.materialCost.any { it.t0.internalName in SAPLINGS }

    private fun skipsCrystalSaw(furniture: FurnitureRow): Boolean =
        isPlanting(furniture) || furniture.modelObj.internalName in HABITATS

    private fun needsWateringCan(furniture: FurnitureRow): Boolean =
        isPlanting(furniture) || furniture.modelObj.internalName in WATERED_HABITATS

    private fun wateringCanShortfall(inv: Inventory, furniture: FurnitureRow): String? {
        if (!needsWateringCan(furniture)) return null
        if (WATERING_CANS.any(inv::contains)) return null
        return "You need a watering can with water in order to plant garden plants."
    }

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
                mes("You don't have enough nails left.")
                return false
            }
            if (Random.nextInt(100) < PohNails.bendChance(nailName)) {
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

    companion object {
        private const val CONTENTS_HOTSPOT = 0
        private const val CAGE_HOTSPOT = 1

        // UNVERIFIED: only the tentacle pool was seen to ask for one
        private val NEEDS_CAGE = setOf("obj.poh_oubliette_pool", "obj.poh_oubliette_fire")

        private val MAX_FURNITURE_SLOTS =
            PohFurnitureEnums.poh_furniture_creation_slots.keys.count { it > 0 }
        private const val MATERIAL_LINES = 4

        private val CS2_FURNITURE_ENTRY: Int =
            "clientscript.[clientscript,poh_furniture_creation_entry]".asRSCM(RSCMType.CLIENTSCRIPT)
        private val CS2_FURNITURE_FINALISE: Int =
            "clientscript.[clientscript,script1406]"
                .asRSCM(RSCMType.CLIENTSCRIPT)
        private val HAMMERS =
            listOf("obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")

        private const val CRYSTAL_SAW = "obj.eyeglo_crystal_saw"
        private val HABITATS =
            setOf(
                "obj.poh_menagerie_habitat_1",
                "obj.poh_menagerie_habitat_2",
                "obj.poh_menagerie_habitat_3",
                "obj.poh_menagerie_habitat_4",
                "obj.poh_menagerie_habitat_5",
            )
        private val WATERED_HABITATS =
            setOf(
                "obj.poh_menagerie_habitat_1",
                "obj.poh_menagerie_habitat_2",
                "obj.poh_menagerie_habitat_3",
            )
        private val WATERING_CANS =
            listOf(
                "obj.watering_can_1",
                "obj.watering_can_2",
                "obj.watering_can_3",
                "obj.watering_can_4",
                "obj.watering_can_5",
                "obj.watering_can_6",
                "obj.watering_can_7",
                "obj.watering_can_8",
            )
        private const val BASEMENT_LEVEL = 0
        private const val UPSTAIRS_LEVEL = 2

        private val SAWS =
            listOf("obj.poh_saw", "obj.wearable_saw", "obj.wearable_saw_offhand")

        private val NEXUS_LOCS: Set<Int> =
            listOf(
                "loc.poh_nexus_portal_1",
                "loc.poh_nexus_portal_2",
                "loc.poh_nexus_portal_3",
                "loc.poh_nexus_portal_league_5",
            )
                .mapTo(HashSet()) { it.asRSCM(RSCMType.LOC) }

        // UNVERIFIED: wording
        const val NEXUS_REMOVAL_WARNING =
            "Your portal nexus still holds teleports. If you remove it, you will have to pay for " +
                "every one of them again."

        private const val BUILD_MENU = "interface.poh_furniture_creation"
        private const val BUILD_ANIM = "seq.human_poh_build"
        private const val BUILD_SOUND = "synth.poh_build_wood"
        private const val REMOVE_ANIM = "seq.human_throw_away"
        private val SAPLINGS =
            setOf(
                "obj.poh_sapling_flowera1",
                "obj.poh_sapling_flowera2",
                "obj.poh_sapling_flowera3",
                "obj.poh_sapling_flowerb1",
                "obj.poh_sapling_flowerb2",
                "obj.poh_sapling_flowerb3",
                "obj.poh_sapling_hedge1",
                "obj.poh_sapling_hedge2",
                "obj.poh_sapling_hedge3",
                "obj.poh_sapling_hedge4",
                "obj.poh_sapling_hedge5",
                "obj.poh_sapling_hedge6",
                "obj.poh_sapling_hedge7",
                "obj.poh_sapling_plant_1",
                "obj.poh_sapling_plant_2",
                "obj.poh_sapling_plant_3",
                "obj.poh_sapling_tree_1",
                "obj.poh_sapling_tree_2",
                "obj.poh_sapling_tree_3",
                "obj.poh_sapling_tree_4",
                "obj.poh_sapling_tree_5",
                "obj.poh_sapling_tree_6",
                "obj.poh_sapling_tree_7",
            )

        private const val PLANT_ANIM = "seq.farming_watering"
        private const val PLANT_SOUND = "synth.farming_watering"
        private const val PLANT_SPOTANIM = "spotanim.farming_wateringcan_water_spotanim"
        private const val PLANT_SPOTANIM_HEIGHT = 92

        val POH_FURNITURE_ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_furniture")

        /** The tool or material missing to build [furniture], or null when nothing is. */
        fun shortfall(inv: Inventory, furniture: FurnitureRow): String? =
            when {
                HAMMERS.none(inv::contains) -> "You need a hammer to build that."
                CRYSTAL_SAW !in inv && SAWS.none(inv::contains) ->
                    "You need a saw to build that."
                furniture.materialCost.any { PohNails.count(inv, it.t0.internalName) < it.t1 } ->
                    "You don't have all the required materials."
                else -> null
            }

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
    }
}
