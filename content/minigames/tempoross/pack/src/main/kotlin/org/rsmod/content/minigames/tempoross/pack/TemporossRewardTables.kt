package org.rsmod.content.minigames.tempoross.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

internal object TemporossRewardTables {
    private const val UNIQUE_BASE = 17_400
    private const val MAIN_BASE = 17_410
    private const val FISH_BASE = 17_420
    private const val CASKET_BASE = 17_460

    fun uniques() =
        dbTable("dbtable.tempoross_reward_uniques", serverOnly = true) {
            column("roll_order", 0, VarType.INT)
            column("reward", 1, VarType.OBJ)
            column("minimum", 2, VarType.INT)
            column("maximum", 3, VarType.INT)
            column("weight", 4, VarType.INT)
            column("duplicate_pages", 5, VarType.INT)
            column("pet", 6, VarType.BOOLEAN)
            unique(0, "obj.temporosspet", 1, 1, 1, pet = true)
            unique(1, "obj.dragon_harpoon", 1, 1, 1)
            unique(2, "obj.poh_trophydrop_harpoonfish", 1, 1, 5)
            unique(3, "obj.tome_of_water_uncharged", 1, 1, 5)
            unique(4, "obj.fish_barrel_closed", 1, 1, 20, duplicatePages = 25)
            unique(5, "obj.tackle_box", 1, 1, 20, duplicatePages = 25)
            unique(6, "obj.soaked_page", 5, 9, 149)
        }

    fun main() =
        dbTable("dbtable.tempoross_reward_main", serverOnly = true) {
            column("roll_order", 0, VarType.INT)
            column("reward", 1, VarType.OBJ)
            column("minimum", 2, VarType.INT)
            column("maximum", 3, VarType.INT)
            column("weight", 4, VarType.INT)
            column("noted", 5, VarType.BOOLEAN)
            column("fish", 6, VarType.BOOLEAN)
            main(0, "obj.raw_herring", 0, 0, 90, noted = false, fish = true)
            main(1, "obj.spirit_flakes", 32, 64, 40, noted = false)
            main(2, "obj.tempoross_reward_casket", 1, 1, 8, noted = false)
            main(3, "obj.woodplank", 20, 30, 7)
            main(4, "obj.plank_oak", 15, 25, 5)
            main(5, "obj.seaweed", 20, 60, 4)
            main(6, "obj.nails", 300, 500, 2, noted = false)
            main(7, "obj.feather", 800, 1_600, 2, noted = false)
            main(8, "obj.fishing_bait", 800, 1_600, 2, noted = false)
        }

    fun fishBands() =
        dbTable("dbtable.tempoross_fish_bands", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("roll_order", 1, VarType.INT)
            column("reward", 2, VarType.OBJ)
            column("minimum", 3, VarType.INT)
            column("maximum", 4, VarType.INT)
            column("weight", 5, VarType.INT)
            var row = 0
            for (band in FISH_BANDS) {
                for ((order, fish) in band.fish.withIndex()) {
                    val id = FISH_BASE + row++
                    row(id) {
                        column(0, band.level)
                        column(1, order)
                        columnRSCM(2, fish.obj)
                        column(3, fish.minimum)
                        column(4, fish.maximum)
                        column(5, fish.weight)
                    }
                }
            }
        }

    fun casketRewards() =
        dbTable("dbtable.tempoross_casket_rewards", serverOnly = true) {
            column("roll_order", 0, VarType.INT)
            column("reward", 1, VarType.OBJ)
            column("minimum", 2, VarType.INT)
            column("maximum", 3, VarType.INT)
            column("weight", 4, VarType.INT)
            column("noted", 5, VarType.BOOLEAN)
            for ((order, entry) in CASKET_ENTRIES.withIndex()) {
                row(CASKET_BASE + order) {
                    column(0, order)
                    columnRSCM(1, entry.obj)
                    column(2, entry.minimum)
                    column(3, entry.maximum)
                    column(4, entry.weight)
                    column(5, entry.noted)
                }
            }
        }

    private fun dev.openrune.definition.dbtables.DBTableBuilder.unique(
        order: Int,
        obj: String,
        minimum: Int,
        maximum: Int,
        weight: Int,
        duplicatePages: Int = 0,
        pet: Boolean = false,
    ) {
        row(UNIQUE_BASE + order) {
            column(0, order)
            columnRSCM(1, obj)
            column(2, minimum)
            column(3, maximum)
            column(4, weight)
            column(5, duplicatePages)
            column(6, pet)
        }
    }

    private fun dev.openrune.definition.dbtables.DBTableBuilder.main(
        order: Int,
        obj: String,
        minimum: Int,
        maximum: Int,
        weight: Int,
        noted: Boolean = true,
        fish: Boolean = false,
    ) {
        row(MAIN_BASE + order) {
            column(0, order)
            columnRSCM(1, obj)
            column(2, minimum)
            column(3, maximum)
            column(4, weight)
            column(5, noted)
            column(6, fish)
        }
    }

    private data class Fish(val obj: String, val minimum: Int, val maximum: Int, val weight: Int)

    private data class Band(val level: Int, val fish: List<Fish>)

    private data class CasketEntry(
        val obj: String,
        val minimum: Int,
        val maximum: Int,
        val weight: Int,
        val noted: Boolean = true,
    )

    private fun fish(obj: String, minimum: Int, maximum: Int, weight: Int): Fish =
        Fish(obj, minimum, maximum, weight)

    private fun casket(
        obj: String,
        minimum: Int,
        maximum: Int,
        weight: Int,
        noted: Boolean = true,
    ): CasketEntry = CasketEntry(obj, minimum, maximum, weight, noted)

    private val FISH_BANDS: List<Band> =
        listOf(
            Band(
                35,
                listOf(
                    fish("obj.raw_herring", 30, 40, 20),
                    fish("obj.raw_mackerel", 20, 30, 18),
                    fish("obj.raw_pike", 10, 20, 16),
                    fish("obj.raw_salmon", 7, 12, 14),
                    fish("obj.raw_tuna", 5, 10, 12),
                ),
            ),
            Band(
                40,
                listOf(
                    fish("obj.raw_mackerel", 30, 40, 20),
                    fish("obj.raw_pike", 20, 30, 18),
                    fish("obj.raw_salmon", 10, 20, 16),
                    fish("obj.raw_tuna", 7, 12, 14),
                    fish("obj.raw_lobster", 5, 10, 12),
                ),
            ),
            Band(
                46,
                listOf(
                    fish("obj.raw_pike", 30, 40, 20),
                    fish("obj.raw_salmon", 20, 30, 18),
                    fish("obj.raw_tuna", 10, 20, 16),
                    fish("obj.raw_lobster", 7, 12, 14),
                    fish("obj.raw_bass", 5, 10, 12),
                ),
            ),
            Band(
                50,
                listOf(
                    fish("obj.raw_salmon", 30, 40, 20),
                    fish("obj.raw_tuna", 20, 30, 18),
                    fish("obj.raw_lobster", 10, 20, 16),
                    fish("obj.raw_bass", 7, 12, 14),
                    fish("obj.raw_swordfish", 5, 10, 12),
                ),
            ),
            Band(
                76,
                listOf(
                    fish("obj.raw_tuna", 30, 40, 20),
                    fish("obj.raw_lobster", 20, 30, 18),
                    fish("obj.raw_bass", 10, 20, 16),
                    fish("obj.raw_swordfish", 7, 12, 14),
                    fish("obj.raw_shark", 5, 10, 12),
                ),
            ),
            Band(
                79,
                listOf(
                    fish("obj.raw_lobster", 30, 40, 20),
                    fish("obj.raw_bass", 20, 30, 18),
                    fish("obj.raw_swordfish", 10, 20, 16),
                    fish("obj.raw_shark", 7, 12, 14),
                    fish("obj.raw_seaturtle", 5, 10, 12),
                ),
            ),
            Band(
                81,
                listOf(
                    fish("obj.raw_bass", 30, 40, 20),
                    fish("obj.raw_swordfish", 20, 30, 18),
                    fish("obj.raw_shark", 10, 20, 16),
                    fish("obj.raw_seaturtle", 7, 12, 14),
                    fish("obj.raw_mantaray", 5, 10, 12),
                ),
            ),
        )

    private val CASKET_ENTRIES: List<CasketEntry> =
        listOf(
            casket("obj.rune_med_helm", 1, 1, 9),
            casket("obj.rune_full_helm", 1, 1, 9),
            casket("obj.rune_chainbody", 1, 1, 9),
            casket("obj.rune_platebody", 2, 3, 1),
            casket("obj.rune_platelegs", 2, 3, 1),
            casket("obj.rune_plateskirt", 2, 3, 1),
            casket("obj.rune_sq_shield", 3, 5, 1),
            casket("obj.rune_kiteshield", 3, 5, 1),
            casket("obj.sapphire_ring", 10, 14, 9),
            casket("obj.sapphire_ring", 20, 28, 1),
            casket("obj.emerald_ring", 7, 11, 9),
            casket("obj.emerald_ring", 14, 22, 1),
            casket("obj.ruby_ring", 6, 8, 9),
            casket("obj.ruby_ring", 12, 16, 1),
            casket("obj.diamond_ring", 3, 4, 9),
            casket("obj.diamond_ring", 6, 8, 1),
            casket("obj.sapphire_necklace", 10, 14, 9),
            casket("obj.sapphire_necklace", 20, 28, 1),
            casket("obj.emerald_necklace", 7, 11, 9),
            casket("obj.emerald_necklace", 14, 22, 1),
            casket("obj.ruby_necklace", 6, 8, 9),
            casket("obj.ruby_necklace", 12, 16, 1),
            casket("obj.diamond_necklace", 3, 4, 9),
            casket("obj.diamond_necklace", 4, 8, 1),
            casket("obj.jewl_sapphire_bracelet", 10, 14, 9),
            casket("obj.jewl_sapphire_bracelet", 20, 28, 1),
            casket("obj.jewl_emerald_bracelet", 7, 11, 9),
            casket("obj.jewl_emerald_bracelet", 14, 22, 1),
            casket("obj.jewl_ruby_bracelet", 6, 8, 9),
            casket("obj.jewl_ruby_bracelet", 12, 16, 1),
            casket("obj.jewl_diamond_bracelet", 3, 4, 9),
            casket("obj.jewl_diamond_bracelet", 3, 8, 1),
            casket("obj.silver_bar", 50, 100, 9),
            casket("obj.gold_bar", 50, 100, 9),
            casket("obj.uncut_opal", 25, 50, 9),
            casket("obj.uncut_jade", 25, 50, 9),
            casket("obj.uncut_red_topaz", 10, 15, 9),
            casket("obj.uncut_sapphire", 20, 30, 1),
            casket("obj.uncut_emerald", 15, 25, 1),
            casket("obj.uncut_ruby", 10, 20, 1),
            casket("obj.uncut_diamond", 8, 13, 1),
            casket("obj.uncut_dragonstone", 2, 3, 1),
            casket("obj.coins", 4_000, 6_000, 9, noted = false),
            casket("obj.coins", 25_000, 50_000, 1, noted = false),
            casket("obj.keyhalf1", 1, 1, 9),
            casket("obj.keyhalf2", 1, 1, 9),
        )
}
