package org.rsmod.content.other.itemcontainers.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Containers that store a fixed set of objs, a capped amount of each, with Fill / Open / Close /
 * Check / Empty inventory ops.
 *
 * `contents` and `storage` are parallel lists: `storage[i]` is the varbit holding the count of
 * `contents[i]`, listed in the order the container empties. Containers of one family (gem bag →
 * gem pouch line → gem sack, herb sack → silklined herb sack) point at the same varbits, so
 * upgrading a container keeps its contents.
 */
object ItemContainersTable {
    const val CLOSED = 0
    const val OPEN = 1
    const val CAPACITY = 2
    const val CONTENTS = 3
    const val STORAGE = 4

    private val UNCUT_POUCH_GEMS =
        listOf("obj.uncut_opal", "obj.uncut_jade", "obj.uncut_red_topaz")
    private val POUCH_GEM_STORAGE =
        listOf(
            "varbit.gem_container_opal",
            "varbit.gem_container_jade",
            "varbit.gem_container_red_topaz",
        )

    private val UNCUT_BAG_GEMS =
        listOf(
            "obj.uncut_sapphire",
            "obj.uncut_emerald",
            "obj.uncut_ruby",
            "obj.uncut_diamond",
            "obj.uncut_dragonstone",
        )
    private val BAG_GEM_STORAGE =
        listOf(
            "varbit.gem_container_sapphire",
            "varbit.gem_container_emerald",
            "varbit.gem_container_ruby",
            "varbit.gem_container_diamond",
            "varbit.gem_container_dragonstone",
        )

    private val GRIMY_HERBS =
        listOf(
            "obj.unidentified_guam",
            "obj.unidentified_marentill",
            "obj.unidentified_tarromin",
            "obj.unidentified_harralander",
            "obj.unidentified_ranarr",
            "obj.unidentified_toadflax",
            "obj.unidentified_irit",
            "obj.unidentified_avantoe",
            "obj.unidentified_kwuarm",
            "obj.unidentified_huasca",
            "obj.unidentified_snapdragon",
            "obj.unidentified_cadantine",
            "obj.unidentified_lantadyme",
            "obj.unidentified_dwarf_weed",
            "obj.unidentified_torstol",
        )
    private val HERB_STORAGE =
        listOf(
            "varbit.herb_sack_guam",
            "varbit.herb_sack_marrentill",
            "varbit.herb_sack_tarromin",
            "varbit.herb_sack_harralander",
            "varbit.herb_sack_ranarr",
            "varbit.herb_sack_toadflax",
            "varbit.herb_sack_irit",
            "varbit.herb_sack_avantoe",
            "varbit.herb_sack_kwuarm",
            "varbit.herb_sack_huasca",
            "varbit.herb_sack_snapdragon",
            "varbit.herb_sack_cadantine",
            "varbit.herb_sack_lantadyme",
            "varbit.herb_sack_dwarf_weed",
            "varbit.herb_sack_torstol",
        )

    fun containers() =
        dbTable("dbtable.item_containers", serverOnly = true) {
            column("closed", CLOSED, VarType.OBJ)
            column("open", OPEN, VarType.OBJ)
            column("capacity", CAPACITY, VarType.INT)
            column("contents", CONTENTS, VarType.OBJ)
            column("storage", STORAGE, VarType.INT)

            fun container(
                row: String,
                closed: String,
                open: String,
                capacity: Int,
                contents: List<String>,
                storage: List<String>,
            ) {
                check(contents.size == storage.size) { "$row: contents/storage size mismatch." }
                row(row) {
                    columnRSCM(CLOSED, closed)
                    columnRSCM(OPEN, open)
                    column(CAPACITY, capacity)
                    columnRSCM(CONTENTS, *contents.toTypedArray())
                    columnRSCM(STORAGE, *storage.toTypedArray())
                }
            }

            container(
                "dbrow.item_container_gem_bag",
                "obj.gem_bag",
                "obj.gem_bag_open",
                60,
                UNCUT_BAG_GEMS,
                BAG_GEM_STORAGE,
            )
            container(
                "dbrow.item_container_gem_pouch",
                "obj.gem_pouch",
                "obj.gem_pouch_open",
                5,
                UNCUT_POUCH_GEMS,
                POUCH_GEM_STORAGE,
            )
            container(
                "dbrow.item_container_gem_satchel",
                "obj.gem_satchel",
                "obj.gem_satchel_open",
                10,
                UNCUT_POUCH_GEMS,
                POUCH_GEM_STORAGE,
            )
            container(
                "dbrow.item_container_gem_tote",
                "obj.gem_tote",
                "obj.gem_tote_open",
                20,
                UNCUT_POUCH_GEMS,
                POUCH_GEM_STORAGE,
            )
            container(
                "dbrow.item_container_gem_sack",
                "obj.gem_sack",
                "obj.gem_sack_open",
                60,
                UNCUT_POUCH_GEMS + UNCUT_BAG_GEMS,
                POUCH_GEM_STORAGE + BAG_GEM_STORAGE,
            )
            container(
                "dbrow.item_container_herb_sack",
                "obj.slayer_herb_sack",
                "obj.slayer_herb_sack_open",
                30,
                GRIMY_HERBS,
                HERB_STORAGE,
            )
            container(
                "dbrow.item_container_herb_sack_silk",
                "obj.slayer_herb_sack_silk",
                "obj.slayer_herb_sack_silk_open",
                100,
                GRIMY_HERBS,
                HERB_STORAGE,
            )
        }
}
