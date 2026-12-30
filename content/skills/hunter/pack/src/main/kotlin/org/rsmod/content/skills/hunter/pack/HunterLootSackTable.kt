package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterLootSackTable {
    const val SACK = 0
    const val ROLLS = 1
    const val UNIQUES = 2
    const val EXPERT_UNIQUES = 3
    const val TORN_PERFECTED = 4

    const val ENTRIES = 0

    private fun cascade(obj: String, low: Int, high: Int, req: Int = 1) =
        listOf(ConstantProvider.getMapping(obj), low, high, req)

    fun lootSackRules() =
        dbTable("dbtable.hunter_loot_sack_rules", serverOnly = true) {
            column("enhanced_milestone", 0, VarType.INT)
            column("perfected_milestone", 1, VarType.INT)
            column("unique_rate", 2, VarType.INT)
            column("pet_rate", 3, VarType.INT)
            column("pet_rate_max_xp", 4, VarType.INT)

            row("dbrow.hunter_loot_sack_rules") {
                column(0, 100)
                column(1, 250)
                column(2, 50)
                column(3, 1000)
                column(4, 67)
            }
        }

    fun lootSacks() =
        dbTable("dbtable.hunter_loot_sacks", serverOnly = true) {
            column("sack", SACK, VarType.OBJ)
            column("rolls", ROLLS, VarType.INT)
            column("uniques", UNIQUES, VarType.BOOLEAN)
            column("expert_uniques", EXPERT_UNIQUES, VarType.BOOLEAN)
            column("torn_perfected", TORN_PERFECTED, VarType.BOOLEAN)

            fun sack(row: String, obj: String, rolls: Int, uniques: Boolean, expert: Boolean, tornPerfected: Boolean) =
                row(row) {
                    columnRSCM(SACK, obj)
                    column(ROLLS, rolls)
                    column(UNIQUES, uniques)
                    column(EXPERT_UNIQUES, expert)
                    column(TORN_PERFECTED, tornPerfected)
                }

            sack("dbrow.hunter_loot_sack_basic", "obj.hg_lootsack_t0", 5, false, false, false)
            // UNVERIFIED: the torn perfected blueprint in it (four wiki pages say so, one says expert and master only)
            sack("dbrow.hunter_loot_sack_adept", "obj.hg_lootsack_t1", 7, true, false, true)
            sack("dbrow.hunter_loot_sack_expert", "obj.hg_lootsack_t2", 9, true, true, true)
            sack("dbrow.hunter_loot_sack_master", "obj.hg_lootsack_t3", 11, true, true, true)
            // UNVERIFIED: the torn perfected blueprint in it (four wiki pages say so, one says expert and master only)
            sack("dbrow.hunter_loot_sack_supplies", "obj.hg_lootsack_trade", 11, false, false, true)
        }

    fun cascades() =
        dbTable("dbtable.hunter_loot_sack_cascades", serverOnly = true) {
            column("entries", ENTRIES, VarType.OBJ, VarType.INT, VarType.INT, VarType.INT)

            row("dbrow.hunter_loot_sack_herbs") {
                column(
                    ENTRIES,
                    listOf(
                        cascade("obj.cert_unidentified_lantadyme", -30, 60, 34),
                        cascade("obj.cert_unidentified_cadantine", -10, 70, 13),
                        cascade("obj.cert_unidentified_kwuarm", 10, 85),
                        cascade("obj.cert_unidentified_avantoe", 20, 100),
                        cascade("obj.cert_unidentified_irit", 30, 115),
                        cascade("obj.cert_unidentified_ranarr", 10, 170),
                        cascade("obj.cert_unidentified_tarromin", 70, -20),
                        cascade("obj.cert_unidentified_harralander", 256, 256),
                    ).flatten(),
                )
            }
            row("dbrow.hunter_loot_sack_logs") {
                column(
                    ENTRIES,
                    listOf(
                        cascade("obj.cert_magic_logs", -60, 60, 50),
                        cascade("obj.cert_yew_logs", -50, 90, 36),
                        cascade("obj.cert_mahogany_logs", -40, 130, 24),
                        cascade("obj.cert_maple_logs", 0, 160),
                        cascade("obj.cert_teak_logs", 256, 256),
                    ).flatten(),
                )
            }
        }
}
