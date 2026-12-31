package org.rsmod.content.skills.construction

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

object PohVars {
    var Player.pohBuildingMode: Boolean by boolVarBit("varbit.poh_building_mode")
    var Player.pohHouseStyle: Int by intVarBit("varbit.poh_house_style")
    var Player.pohHouseLocation: Int by intVarBit("varbit.poh_house_location")
    var Player.pohTeleOutside: Boolean by boolVarBit("varbit.poh_tele_toggle")
    var Player.pohDefaultBuildMode: Boolean by boolVarBit("varbit.poh_teleport_building_mode")
    var Player.pohDoorsOption: Int by intVarBit("varbit.poh_doors_option")
    var Player.pohHouseLocked: Boolean by boolVarBit("varbit.poh_house_locked")

    var Player.pohPrizeCoins: Int by intVarp("varp.poh_prize_coins")
    var Player.pohMoneyBag: Int by intVarp("varp.poh_servant_money_bag")

    var ProtectedAccess.pohBuildingMode: Boolean by boolVarBit("varbit.poh_building_mode")
    var ProtectedAccess.pohHouseLocation: Int by intVarBit("varbit.poh_house_location")
    var ProtectedAccess.pohHouseStyle: Int by intVarBit("varbit.poh_house_style")

    var Player.pohEntryCoord: CoordGrid?
        get() = vars[ENTRY_COORD_VARP].takeIf { it != 0 && it != CoordGrid.NULL.packed }?.let(::CoordGrid)
        set(value) = VarPlayerIntMapSetter.set(this, ENTRY_COORD_VARP, value?.packed ?: 0)

    private const val ENTRY_COORD_VARP = "varp.poh_entry_coord"
}

object PohFurniturePacking {
    private const val GRID_X_BITS = 3
    private const val GRID_Z_BITS = 3
    private const val LEVEL_BITS = 2
    private const val ROTATION_BITS = 2
    private const val ROOM_TYPE_BITS = 5
    private const val HEADER_BITS = GRID_X_BITS + GRID_Z_BITS + LEVEL_BITS + ROTATION_BITS + ROOM_TYPE_BITS

    private const val GRID_X_OFFSET = 0
    private const val GRID_Z_OFFSET = GRID_X_OFFSET + GRID_X_BITS
    private const val LEVEL_OFFSET = GRID_Z_OFFSET + GRID_Z_BITS
    private const val ROTATION_OFFSET = LEVEL_OFFSET + LEVEL_BITS
    private const val ROOM_TYPE_OFFSET = ROTATION_OFFSET + ROTATION_BITS

    private val HOTSPOT_BIT_WIDTHS = intArrayOf(8, 8, 8, 7, 5, 5, 5, 5, 5)

    val MAX_HOTSPOTS: Int = HOTSPOT_BIT_WIDTHS.size

    fun packRoomData(
        gridX: Int,
        gridZ: Int,
        level: Int,
        rotation: Int,
        roomType: Int,
        furnitureIndices: IntArray,
    ): IntArray {
        val result = IntArray(3)
        var int3Bits = 0
        int3Bits = int3Bits or (gridX shl GRID_X_OFFSET)
        int3Bits = int3Bits or (gridZ shl GRID_Z_OFFSET)
        int3Bits = int3Bits or (level shl LEVEL_OFFSET)
        int3Bits = int3Bits or (rotation shl ROTATION_OFFSET)
        int3Bits = int3Bits or (roomType shl ROOM_TYPE_OFFSET)

        var bitPos3 = HEADER_BITS
        var bitPos4 = 0
        var bitPos5 = 0

        for (i in 0 until minOf(furnitureIndices.size, MAX_HOTSPOTS)) {
            val value = furnitureIndices[i]
            val bitsFromInt3 = HOTSPOT_BITS_FROM_INT3[i]
            val bitsFromInt4 = HOTSPOT_BITS_FROM_INT4[i]
            val bitsFromInt5 = HOTSPOT_BITS_FROM_INT5[i]

            for (b in 0 until bitsFromInt3) {
                if ((value ushr b) and 1 == 1) {
                    int3Bits = int3Bits or (1 shl bitPos3)
                }
                bitPos3++
            }
            for (b in bitsFromInt3 until bitsFromInt3 + bitsFromInt4) {
                if ((value ushr b) and 1 == 1) {
                    result[1] = result[1] or (1 shl bitPos4)
                }
                bitPos4++
            }
            for (b in bitsFromInt3 + bitsFromInt4 until bitsFromInt3 + bitsFromInt4 + bitsFromInt5) {
                if ((value ushr b) and 1 == 1) {
                    result[2] = result[2] or (1 shl bitPos5)
                }
                bitPos5++
            }
        }

        if (int3Bits and (1 shl 31) != 0) {
            int3Bits = int3Bits and (1 shl 31).inv()
            result[1] = result[1] or (1 shl 30)
        }

        result[0] = int3Bits
        return result
    }

    private val HOTSPOT_BITS_FROM_INT3 = intArrayOf(3, 3, 3, 2, 2, 2, 2, 0, 0)
    private val HOTSPOT_BITS_FROM_INT4 = intArrayOf(2, 2, 2, 3, 3, 3, 3, 5, 5)
    private val HOTSPOT_BITS_FROM_INT5 = intArrayOf(3, 3, 3, 2, 0, 0, 0, 0, 0)
}
