package org.rsmod.content.skills.construction

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.other.pets.PetHouse
import org.rsmod.content.skills.construction.PohInstance.Companion.countRoomsByType
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.removeRoomFromGrid
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.rooms.hasStoredCostumes
import org.rsmod.game.entity.Player

class PohRoomRemoval @Inject constructor(private val pohInstance: PohInstance) {
    suspend fun ProtectedAccess.removeRoom(cellX: Int, cellZ: Int, level: Int): Boolean {
        if (!player.pohBuildingMode || !pohInstance.isOwner(player)) {
            mes("You can only do this in building mode.")
            return false
        }
        val roomType = getRoom(player, cellX, cellZ, level) shr 2
        val room = PohDefinitions.roomsByRoomType[roomType]
        if (roomType == 0 || room == null) {
            mes("There's no room there to remove.")
            return false
        }
        refusal(player, cellX, cellZ, level)?.let {
            mes(it)
            return false
        }
        if (roomType == PohNexus.ROOM_TYPE && PohNexus.saved(player).teleports.isNotEmpty()) {
            mesbox(PohBuildingMode.NEXUS_REMOVAL_WARNING)
        }
        val confirmed =
            choice2("Yes", true, "No", false, title = "Remove the ${room.name.lowercase()}?")
        if (!confirmed) return false

        removeRoomFromGrid(player, cellX, cellZ, level)
        mes("You remove the ${room.name.lowercase()}.")
        with(pohInstance) { enterHouse(buildingMode = true) }
        return true
    }

    private fun refusal(player: Player, cellX: Int, cellZ: Int, level: Int): String? {
        val roomType = getRoom(player, cellX, cellZ, level) shr 2
        val gardens =
            countRoomsByType(player, PohDefinitions.GARDEN_ROOM_TYPE) +
                countRoomsByType(player, PohDefinitions.FORMAL_GARDEN_ROOM_TYPE)
        val lastGarden =
            (roomType == PohDefinitions.GARDEN_ROOM_TYPE ||
                roomType == PohDefinitions.FORMAL_GARDEN_ROOM_TYPE) && gardens <= 1
        return when {
            lastGarden -> "You can't remove your last garden."
            level == GROUND && hasRoom(player, cellX, cellZ, level + 1) ->
                "That room is supporting something else, so it can't be removed."
            // UNVERIFIED: wording
            roomType == PohDefinitions.COSTUME_ROOM_TYPE && player.hasStoredCostumes() ->
                "You must remove everything stored in the costume room before removing it."
            roomType in PohDefinitions.MENAGERIE_ROOM_TYPES &&
                PetHouse.stored(player).isNotEmpty() ->
                "You can't remove the menagerie while there are pets in it."
            else -> null
        }
    }

    private companion object {
        const val GROUND = 1
    }
}
