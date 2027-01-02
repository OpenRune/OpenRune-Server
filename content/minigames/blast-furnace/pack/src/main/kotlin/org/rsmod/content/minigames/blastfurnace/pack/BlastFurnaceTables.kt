package org.rsmod.content.minigames.blastfurnace.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * The Blast Furnace's ores and the bars they make, with the Jagex varbits the client reads for the
 * melting pot and the bar dispenser. Coal is half a regular furnace's (OSRS wiki, Blast Furnace).
 * Bar rows are in smelting priority: a coal bar is tried before the plain bar sharing its ore, so
 * iron ore with enough coal in the pot becomes steel.
 */
object BlastFurnaceTables {
    const val ORE_OBJ = 0
    const val ORE_VARBIT = 1
    const val ORE_PRIMARY = 2

    const val BAR_OBJ = 0
    const val BAR_VARBIT = 1
    const val BAR_ORE = 2
    const val BAR_ORE_COUNT = 3
    const val BAR_SECONDARY = 4
    const val BAR_SECONDARY_COUNT = 5

    fun ores() =
        dbTable("dbtable.blast_furnace_ores", serverOnly = true) {
            column("ore", ORE_OBJ, VarType.OBJ)
            column("varbit", ORE_VARBIT, VarType.INT)
            column("primary", ORE_PRIMARY, VarType.BOOLEAN)

            fun ore(row: String, obj: String, varbit: String, primary: Boolean) {
                row(row) {
                    columnRSCM(ORE_OBJ, obj)
                    columnRSCM(ORE_VARBIT, varbit)
                    column(ORE_PRIMARY, primary)
                }
            }

            ore("dbrow.blast_furnace_ore_coal", "obj.coal", "varbit.blast_furnace_coal", false)
            ore("dbrow.blast_furnace_ore_tin", "obj.tin_ore", "varbit.blast_furnace_tin_ore", false)
            ore(
                "dbrow.blast_furnace_ore_copper",
                "obj.copper_ore",
                "varbit.blast_furnace_copper_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_iron",
                "obj.iron_ore",
                "varbit.blast_furnace_iron_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_silver",
                "obj.silver_ore",
                "varbit.blast_furnace_silver_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_gold",
                "obj.gold_ore",
                "varbit.blast_furnace_gold_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_mithril",
                "obj.mithril_ore",
                "varbit.blast_furnace_mithril_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_adamantite",
                "obj.adamantite_ore",
                "varbit.blast_furnace_adamantite_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_runite",
                "obj.runite_ore",
                "varbit.blast_furnace_runite_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_lead",
                "obj.lead_ore",
                "varbit.blast_furnace_lead_ore",
                true,
            )
            ore(
                "dbrow.blast_furnace_ore_nickel",
                "obj.nickel_ore",
                "varbit.blast_furnace_nickel_ore",
                true,
            )
        }

    fun bars() =
        dbTable("dbtable.blast_furnace_bars", serverOnly = true) {
            column("bar", BAR_OBJ, VarType.OBJ)
            column("varbit", BAR_VARBIT, VarType.INT)
            column("ore", BAR_ORE, VarType.OBJ)
            column("ore_count", BAR_ORE_COUNT, VarType.INT)
            column("secondary", BAR_SECONDARY, VarType.OBJ)
            column("secondary_count", BAR_SECONDARY_COUNT, VarType.INT)

            fun bar(
                row: String,
                obj: String,
                varbit: String,
                ore: String,
                oreCount: Int,
                secondary: String? = null,
                secondaryCount: Int = 0,
            ) {
                row(row) {
                    columnRSCM(BAR_OBJ, obj)
                    columnRSCM(BAR_VARBIT, varbit)
                    columnRSCM(BAR_ORE, ore)
                    column(BAR_ORE_COUNT, oreCount)
                    if (secondary != null) {
                        columnRSCM(BAR_SECONDARY, secondary)
                        column(BAR_SECONDARY_COUNT, secondaryCount)
                    }
                }
            }

            bar(
                "dbrow.blast_furnace_bar_runite",
                "obj.runite_bar",
                "varbit.blast_furnace_runite_bars",
                "obj.runite_ore",
                1,
                "obj.coal",
                4,
            )
            bar(
                "dbrow.blast_furnace_bar_adamantite",
                "obj.adamantite_bar",
                "varbit.blast_furnace_adamantite_bars",
                "obj.adamantite_ore",
                1,
                "obj.coal",
                3,
            )
            bar(
                "dbrow.blast_furnace_bar_mithril",
                "obj.mithril_bar",
                "varbit.blast_furnace_mithril_bars",
                "obj.mithril_ore",
                1,
                "obj.coal",
                2,
            )
            bar(
                "dbrow.blast_furnace_bar_steel",
                "obj.steel_bar",
                "varbit.blast_furnace_steel_bars",
                "obj.iron_ore",
                1,
                "obj.coal",
                1,
            )
            bar(
                "dbrow.blast_furnace_bar_iron",
                "obj.iron_bar",
                "varbit.blast_furnace_iron_bars",
                "obj.iron_ore",
                1,
            )
            bar(
                "dbrow.blast_furnace_bar_gold",
                "obj.gold_bar",
                "varbit.blast_furnace_gold_bars",
                "obj.gold_ore",
                1,
            )
            bar(
                "dbrow.blast_furnace_bar_silver",
                "obj.silver_bar",
                "varbit.blast_furnace_silver_bars",
                "obj.silver_ore",
                1,
            )
            bar(
                "dbrow.blast_furnace_bar_lead",
                "obj.lead_bar",
                "varbit.blast_furnace_lead_bars",
                "obj.lead_ore",
                2,
            )
            bar(
                "dbrow.blast_furnace_bar_cupronickel",
                "obj.cupronickel_bar",
                "varbit.blast_furnace_cupronickel_bars",
                "obj.nickel_ore",
                1,
                "obj.copper_ore",
                2,
            )
            bar(
                "dbrow.blast_furnace_bar_bronze",
                "obj.bronze_bar",
                "varbit.blast_furnace_bronze_bars",
                "obj.copper_ore",
                1,
                "obj.tin_ore",
                1,
            )
        }
}
