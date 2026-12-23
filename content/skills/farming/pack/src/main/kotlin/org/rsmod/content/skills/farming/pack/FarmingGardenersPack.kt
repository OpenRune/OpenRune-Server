package org.rsmod.content.skills.farming.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.PluginPack
import dev.openrune.rscm.RSCM.asRSCM

internal val PAYMENTS: Map<String, PaymentSpec> =
    mapOf(
        "potato" to PaymentSpec("obj.bucket_compost", 2, "2 buckets of compost"),
        "onion" to PaymentSpec("obj.sack_potato_10", 1, "one sack of potatoes"),
        "cabbage" to PaymentSpec("obj.sack_onion_10", 1, "one sack of onions"),
        "tomato" to PaymentSpec("obj.sack_cabbage_10", 2, "2 sacks of cabbages"),
        "sweetcorn" to PaymentSpec("obj.jute_fibre", 10, "10 jute fibres"),
        "strawberry" to PaymentSpec("obj.basket_apple_5", 1, "one basket of apples"),
        "watermelon" to PaymentSpec("obj.curry_leaf", 10, "10 curry leaves"),
        "snape_grass" to PaymentSpec("obj.jangerberries", 5, "5 jangerberries"),
        "oak" to PaymentSpec("obj.basket_tomato_5", 1, "one basket of tomatoes"),
        "willow" to PaymentSpec("obj.basket_apple_5", 1, "one basket of apples"),
        "maple" to PaymentSpec("obj.basket_orange_5", 1, "one basket of oranges"),
        "yew" to PaymentSpec("obj.cactus_spine", 10, "10 cactus spines"),
        "magic" to PaymentSpec("obj.coconut", 25, "25 coconuts"),
        "celastrus" to PaymentSpec("obj.cactus_potato", 8, "8 potato cacti"),
    )

class FarmingGardenersPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(gardeners())

    /** Patches are listed in the order of the gardener's Pay options. */
    private fun gardeners() =
        dbTable("dbtable.farming_gardener", serverOnly = true) {
            column("npc", NPC, VarType.NPC)
            column("patches", PATCHES, VarType.LOC, VarType.STRING)

            fun gardener(row: String, npcs: List<String>, vararg patches: Pair<String, String>) =
                row(row) {
                    column(NPC, *npcs.map { it.asRSCM() }.toTypedArray())
                    val values = patches.flatMap { (loc, name) -> listOf<Any>(loc.asRSCM(), name) }
                    column(PATCHES, *values.toTypedArray())
                }

            gardener(
                "dbrow.farming_gardener_elstan",
                listOf("npc.elstan"),
                "loc.farming_veg_patch_1" to "north-western",
                "loc.farming_veg_patch_2" to "south-eastern",
            )
            gardener(
                "dbrow.farming_gardener_dantaera",
                listOf("npc.dantaera"),
                "loc.farming_veg_patch_3" to "northern",
                "loc.farming_veg_patch_4" to "southern",
            )
            gardener(
                "dbrow.farming_gardener_kragen",
                listOf("npc.kragen"),
                "loc.farming_veg_patch_5" to "northern",
                "loc.farming_veg_patch_6" to "southern",
            )
            gardener(
                "dbrow.farming_gardener_lyra",
                listOf("npc.lyra"),
                "loc.farming_veg_patch_7" to "north-western",
                "loc.farming_veg_patch_8" to "south-eastern",
            )
            gardener(
                "dbrow.farming_gardener_marisi",
                listOf("npc.hosidius_allotment_gardener"),
                "loc.farming_veg_patch_10" to "north-eastern",
                "loc.farming_veg_patch_11" to "south-western",
            )
            gardener(
                "dbrow.farming_gardener_oswallt",
                listOf("npc.prif_gardener"),
                "loc.farming_veg_patch_14" to "northern",
                "loc.farming_veg_patch_15" to "southern",
            )
            gardener(
                "dbrow.farming_gardener_harminia",
                listOf("npc.fortis_gardener"),
                "loc.farming_veg_patch_16" to "north-western",
                "loc.farming_veg_patch_17" to "south-eastern",
            )
            gardener(
                "dbrow.farming_gardener_alan",
                listOf("npc.farming_gardener_farmguild_t1"),
                "loc.farming_veg_patch_12" to "northern",
                "loc.farming_veg_patch_13" to "southern",
            )
            gardener(
                "dbrow.farming_gardener_alain",
                listOf("npc.farming_gardener_tree_1"),
                "loc.farming_tree_patch_1" to "only",
            )
            gardener(
                "dbrow.farming_gardener_heskel",
                listOf("npc.farming_gardener_tree_2"),
                "loc.farming_tree_patch_2" to "only",
            )
            gardener(
                "dbrow.farming_gardener_treznor",
                listOf("npc.farming_gardener_tree_3", "npc.farming_gardener_tree_3_02"),
                "loc.farming_tree_patch_3" to "only",
            )
            gardener(
                "dbrow.farming_gardener_fayeth",
                listOf("npc.farming_gardener_tree_4"),
                "loc.farming_tree_patch_4" to "only",
            )
            gardener(
                "dbrow.farming_gardener_prissy_scilla",
                listOf("npc.farming_gardener_tree_gnome"),
                "loc.farming_tree_patch_5" to "only",
            )
            gardener(
                "dbrow.farming_gardener_rosie",
                listOf("npc.farming_gardener_farmguild_t2"),
                "loc.farming_tree_patch_6" to "only",
            )
            gardener(
                "dbrow.farming_gardener_aub",
                listOf("npc.farming_gardener_tree_7"),
                "loc.farming_tree_patch_7" to "only",
            )
            gardener(
                "dbrow.farming_gardener_taylor",
                listOf("npc.farming_gardener_farmguild_celastrus"),
                "loc.farming_celastrus_patch_1" to "only",
            )
        }

    private companion object {
        const val NPC = 0
        const val PATCHES = 1
    }
}
