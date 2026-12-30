package org.rsmod.content.minigames.pyramidplunder

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropWeightedTableScope
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal typealias PlunderDropTable = RSDropTable<Player, DropRollItem>

/** All rooms share their locs, so the drop tables are registered by container and room instead. */
enum class PlunderContainer(private val key: String) {
    Urn("pyramid_plunder_urn"),
    Chest("pyramid_plunder_chest"),
    Sarcophagus("pyramid_plunder_sarcophagus");

    fun lootKey(room: Int): String = "${key}_room_$room"
}

internal const val SCEPTRE = "obj.pharaohs_sceptre"
private const val IVORY_COMB = "obj.ntk_ivory_comb"
private const val POTTERY_SCARAB = "obj.ntk_scarab_pottery"
private const val POTTERY_STATUETTE = "obj.ntk_statuette_pottery"
private const val STONE_SEAL = "obj.ntk_seal_stone"
private const val STONE_SCARAB = "obj.ntk_scarab_stone"
private const val STONE_STATUETTE = "obj.ntk_statuette_stone"
private const val GOLD_SEAL = "obj.ntk_seal_gold"
private const val GOLD_SCARAB = "obj.ntk_scarab_gold"
private const val GOLD_STATUETTE = "obj.ntk_statuette_gold"

// The wiki lists the artefacts in each room's urns but no rates. From room 6 on the weights are how
// often each artefact came up in a recording. UNVERIFIED: rooms 1 to 5, where all are equal.

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom1DropTable: PlunderDropTable =
    urn(room = 1) {
        1 weight IVORY_COMB count 1
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom2DropTable: PlunderDropTable =
    urn(room = 2) {
        1 weight IVORY_COMB count 1
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom3DropTable: PlunderDropTable =
    urn(room = 3) {
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom4DropTable: PlunderDropTable =
    urn(room = 4) {
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom5DropTable: PlunderDropTable =
    urn(room = 5) {
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
        1 weight GOLD_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom6DropTable: PlunderDropTable =
    urn(room = 6) {
        12 weight STONE_SEAL count 1
        17 weight STONE_SCARAB count 1
        4 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
        1 weight GOLD_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom7DropTable: PlunderDropTable =
    urn(room = 7) {
        35 weight STONE_SEAL count 1
        88 weight STONE_SCARAB count 1
        51 weight STONE_STATUETTE count 1
        12 weight GOLD_SEAL count 1
        9 weight GOLD_SCARAB count 1
        2 weight GOLD_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderUrnRoom8DropTable: PlunderDropTable =
    urn(room = 8) {
        18 weight STONE_SCARAB count 1
        24 weight STONE_STATUETTE count 1
        7 weight GOLD_SEAL count 1
        2 weight GOLD_SCARAB count 1
        1 weight GOLD_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom1DropTable: PlunderDropTable =
    chest(room = 1, sceptreOdds = 4200) {
        1 weight STONE_SEAL count 1
        2 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom2DropTable: PlunderDropTable =
    chest(room = 2, sceptreOdds = 2800) {
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom3DropTable: PlunderDropTable =
    chest(room = 3, sceptreOdds = 1600) {
        1 weight STONE_SCARAB count 1
        2 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom4DropTable: PlunderDropTable =
    chest(room = 4, sceptreOdds = 950) {
        1 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom5DropTable: PlunderDropTable =
    chest(room = 5, sceptreOdds = 800) {
        1 weight STONE_STATUETTE count 1
        2 weight GOLD_SEAL count 1
        1 weight GOLD_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom6DropTable: PlunderDropTable =
    chest(room = 6, sceptreOdds = 750) {
        1 weight GOLD_SEAL count 1
        1 weight GOLD_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom7DropTable: PlunderDropTable =
    chest(room = 7, sceptreOdds = 650) {
        1 weight GOLD_SEAL count 1
        2 weight GOLD_SCARAB count 1
        1 weight GOLD_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderChestRoom8DropTable: PlunderDropTable =
    chest(room = 8, sceptreOdds = 650) {
        1 weight GOLD_SCARAB count 1
        1 weight GOLD_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom1DropTable: PlunderDropTable =
    sarcophagus(room = 1, sceptreOdds = 4200) {
        1 weight POTTERY_SCARAB count 1
        2 weight POTTERY_STATUETTE count 1
        1 weight STONE_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom2DropTable: PlunderDropTable =
    sarcophagus(room = 2, sceptreOdds = 2800) {
        1 weight POTTERY_STATUETTE count 1
        1 weight STONE_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom3DropTable: PlunderDropTable =
    sarcophagus(room = 3, sceptreOdds = 1600) {
        1 weight POTTERY_STATUETTE count 1
        2 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom4DropTable: PlunderDropTable =
    sarcophagus(room = 4, sceptreOdds = 950) {
        1 weight STONE_SEAL count 1
        1 weight STONE_SCARAB count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom5DropTable: PlunderDropTable =
    sarcophagus(room = 5, sceptreOdds = 800) {
        1 weight STONE_SEAL count 1
        2 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom6DropTable: PlunderDropTable =
    sarcophagus(room = 6, sceptreOdds = 750) {
        1 weight STONE_SCARAB count 1
        1 weight STONE_STATUETTE count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom7DropTable: PlunderDropTable =
    sarcophagus(room = 7, sceptreOdds = 650) {
        1 weight STONE_SCARAB count 1
        2 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

@field:RegisterDropTable
@JvmField
internal val plunderSarcophagusRoom8DropTable: PlunderDropTable =
    sarcophagus(room = 8, sceptreOdds = 650) {
        1 weight STONE_STATUETTE count 1
        1 weight GOLD_SEAL count 1
    }

private fun urn(room: Int, artefacts: DropWeightedTableScope.() -> Unit): PlunderDropTable =
    RSDropTable(
        tableIdentifier = "Pyramid Plunder urn, room $room",
        locs = locs(PlunderContainer.Urn.lootKey(room)),
        mainTable =
            rsPlayerWeightedTable {
                name("Pyramid Plunder urn, room $room")
                artefacts()
            },
    )

private fun chest(
    room: Int,
    sceptreOdds: Int,
    artefacts: DropWeightedTableScope.() -> Unit,
): PlunderDropTable =
    sceptreOrArtefact(
        name = "Pyramid Plunder golden chest, room $room",
        key = PlunderContainer.Chest.lootKey(room),
        sceptreOdds,
        artefacts,
    )

private fun sarcophagus(
    room: Int,
    sceptreOdds: Int,
    artefacts: DropWeightedTableScope.() -> Unit,
): PlunderDropTable =
    sceptreOrArtefact(
        name = "Pyramid Plunder sarcophagus, room $room",
        key = PlunderContainer.Sarcophagus.lootKey(room),
        sceptreOdds,
        artefacts,
    )

/** The sceptre replaces the artefact, which rules out a tertiary roll. */
private fun sceptreOrArtefact(
    name: String,
    key: String,
    sceptreOdds: Int,
    artefacts: DropWeightedTableScope.() -> Unit,
): PlunderDropTable =
    RSDropTable(
        tableIdentifier = name,
        locs = locs(key),
        mainTable =
            rsPlayerWeightedTable(total = sceptreOdds) {
                name(name)
                boosted { 1 weight SCEPTRE count 1 }
                (sceptreOdds - 1) weight
                    rsPlayerWeightedTable {
                        name("$name, artefact")
                        artefacts()
                    }
            },
    )
