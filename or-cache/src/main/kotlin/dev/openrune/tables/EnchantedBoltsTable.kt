package dev.openrune.tables

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object EnchantedBoltsTable {

    const val EFFECT = 0
    const val BOLT = 1
    const val DRAGON_BOLT = 2
    const val PVM_PER_MILLE = 3
    const val PVP_PER_MILLE = 4

    fun enchantedBolts() =
        dbTable("dbtable.enchanted_bolts", serverOnly = true) {
            column("effect", EFFECT, VarType.STRING)
            column("bolt", BOLT, VarType.OBJ)
            column("dragon_bolt", DRAGON_BOLT, VarType.OBJ)
            column("pvm_per_mille", PVM_PER_MILLE, VarType.INT)
            column("pvp_per_mille", PVP_PER_MILLE, VarType.INT)

            bolt("dbrow.enchanted_bolt_opal", "opal", "obj.xbows_crossbow_bolts_bronze_tipped_opal_enchanted", "obj.dragon_bolts_enchanted_opal", 50, 50)
            bolt("dbrow.enchanted_bolt_jade", "jade", "obj.xbows_crossbow_bolts_blurite_tipped_jade_enchanted", "obj.dragon_bolts_enchanted_jade", 60, 60)
            bolt("dbrow.enchanted_bolt_pearl", "pearl", "obj.xbows_crossbow_bolts_iron_tipped_pearl_enchanted", "obj.dragon_bolts_enchanted_pearl", 60, 60)
            bolt("dbrow.enchanted_bolt_topaz", "topaz", "obj.xbows_crossbow_bolts_steel_tipped_redtopaz_enchanted", "obj.dragon_bolts_enchanted_topaz", 0, 40)
            bolt("dbrow.enchanted_bolt_sapphire", "sapphire", "obj.xbows_crossbow_bolts_mithril_tipped_sapphire_enchanted", "obj.dragon_bolts_enchanted_sapphire", 250, 50)
            bolt("dbrow.enchanted_bolt_emerald", "emerald", "obj.xbows_crossbow_bolts_mithril_tipped_emerald_enchanted", "obj.dragon_bolts_enchanted_emerald", 550, 540)
            bolt("dbrow.enchanted_bolt_ruby", "ruby", "obj.xbows_crossbow_bolts_adamantite_tipped_ruby_enchanted", "obj.dragon_bolts_enchanted_ruby", 60, 110)
            bolt("dbrow.enchanted_bolt_diamond", "diamond", "obj.xbows_crossbow_bolts_adamantite_tipped_diamond_enchanted", "obj.dragon_bolts_enchanted_diamond", 100, 50)
            bolt("dbrow.enchanted_bolt_dragonstone", "dragonstone", "obj.xbows_crossbow_bolts_runite_tipped_dragonstone_enchanted", "obj.dragon_bolts_enchanted_dragonstone", 60, 60)
            bolt("dbrow.enchanted_bolt_onyx", "onyx", "obj.xbows_crossbow_bolts_runite_tipped_onyx_enchanted", "obj.dragon_bolts_enchanted_onyx", 110, 100)
        }

    private fun dev.openrune.definition.dbtables.DBTableBuilder.bolt(
        row: String,
        effect: String,
        bolt: String,
        dragonBolt: String,
        pvm: Int,
        pvp: Int,
    ) {
        row(row) {
            column(EFFECT, effect)
            columnRSCM(BOLT, bolt)
            columnRSCM(DRAGON_BOLT, dragonBolt)
            column(PVM_PER_MILLE, pvm)
            column(PVP_PER_MILLE, pvp)
        }
    }
}
