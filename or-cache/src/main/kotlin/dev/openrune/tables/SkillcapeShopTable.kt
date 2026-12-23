package dev.openrune.tables

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object SkillcapeShopTable {
    private const val SHOP = 0
    private const val STAT = 1
    private const val CAPE_SHOP = 2
    private const val TRIMMED_CAPE_SHOP = 3

    fun skillcapeShops() = dbTable("dbtable.skillcape_shop", serverOnly = true) {
        column("shop", SHOP, VarType.INV)
        column("stat", STAT, VarType.STAT)
        column("cape_shop", CAPE_SHOP, VarType.INV)
        column("trimmed_cape_shop", TRIMMED_CAPE_SHOP, VarType.INV)

        row("dbrow.skillcape_shop_fletching") {
            columnRSCM(SHOP, "inv.archeryshop2")
            columnRSCM(STAT, "stat.fletching")
            columnRSCM(CAPE_SHOP, "inv.archeryshop2_skillcape")
            columnRSCM(TRIMMED_CAPE_SHOP, "inv.archeryshop2_skillcape_trimmed")
        }
        row("dbrow.skillcape_shop_magic") {
            columnRSCM(SHOP, "inv.magicguildshop2")
            columnRSCM(STAT, "stat.magic")
            columnRSCM(CAPE_SHOP, "inv.magicguildshop2_skillcape")
            columnRSCM(TRIMMED_CAPE_SHOP, "inv.magicguildshop2_skillcape_trimmed")
        }
        row("dbrow.skillcape_shop_ranged") {
            columnRSCM(SHOP, "inv.ranging_guild_armourshop")
            columnRSCM(STAT, "stat.ranged")
            columnRSCM(CAPE_SHOP, "inv.ranging_guild_armourshop_skillcape")
            columnRSCM(TRIMMED_CAPE_SHOP, "inv.ranging_guild_armourshop_skillcape_trimmed")
        }
        row("dbrow.skillcape_shop_runecraft") {
            columnRSCM(SHOP, "inv.runeshop")
            columnRSCM(STAT, "stat.runecrafting")
            columnRSCM(CAPE_SHOP, "inv.runeshop_skillcape")
            columnRSCM(TRIMMED_CAPE_SHOP, "inv.runeshop_skillcape_trimmed")
        }
        row("dbrow.skillcape_shop_thieving") {
            columnRSCM(SHOP, "inv.roguesden_shop")
            columnRSCM(STAT, "stat.thieving")
            columnRSCM(CAPE_SHOP, "inv.roguesden_shop_skillcape")
            columnRSCM(TRIMMED_CAPE_SHOP, "inv.roguesden_shop_skillcape_trimmed")
        }
    }
}
