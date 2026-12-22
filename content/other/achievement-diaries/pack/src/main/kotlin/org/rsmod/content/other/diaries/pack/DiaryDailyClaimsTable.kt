package org.rsmod.content.other.diaries.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** What each daily claim gives, by the number a diary's easy, medium, hard and elite reward. */
object DiaryDailyClaimsTable {
    private const val REWARD = 0
    private const val COST = 1
    private const val COST_EACH = 2
    private const val AMOUNTS = 3

    fun claims() =
        dbTable("dbtable.diary_daily_claims", serverOnly = true) {
            column("reward", REWARD, VarType.OBJ)
            column("cost", COST, VarType.OBJ)
            column("cost_each", COST_EACH, VarType.INT)
            column("amounts", AMOUNTS, VarType.INT)

            row("dbrow.diary_daily_essence") {
                columnRSCM(REWARD, "obj.blankrune_high")
                column(AMOUNTS, 0, 100, 150, 250)
            }
            row("dbrow.diary_daily_bow_strings") {
                columnRSCM(REWARD, "obj.bow_string")
                columnRSCM(COST, "obj.flax")
                column(COST_EACH, 1)
                column(AMOUNTS, 30, 60, 120, 250)
            }
            row("dbrow.diary_daily_dynamite") {
                columnRSCM(REWARD, "obj.lovakengj_dynamite_fused")
                column(AMOUNTS, 0, 20, 40, 80)
            }
            row("dbrow.diary_daily_ogre_arrows") {
                columnRSCM(REWARD, "obj.ogre_arrow")
                column(AMOUNTS, 25, 50, 100, 150)
            }
            row("dbrow.diary_daily_battlestaves") {
                columnRSCM(REWARD, "obj.battlestaff")
                columnRSCM(COST, "obj.coins")
                column(COST_EACH, 7000)
                column(AMOUNTS, 15, 30, 60, 120)
            }
            row("dbrow.diary_daily_runes") {
                columnRSCM(
                    REWARD,
                    "obj.mindrune",
                    "obj.bodyrune",
                    "obj.naturerune",
                    "obj.chaosrune",
                    "obj.lawrune",
                    "obj.cosmicrune",
                    "obj.deathrune",
                )
                column(AMOUNTS, 40, 80, 120, 200)
            }
            row("dbrow.diary_daily_sand") {
                columnRSCM(REWARD, "obj.bucket_sand")
                column(AMOUNTS, 0, 84, 84, 84)
            }
            row("dbrow.diary_daily_slime") {
                columnRSCM(REWARD, "obj.bucket_ectoplasm", "obj.pot_bonemeal")
                column(AMOUNTS, 0, 13, 26, 39)
            }
        }
}
