package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionPrizeReward {
    const val CHEST_TIER = 0
    const val WEIGHT = 1
    const val MIN_QTY = 2
    const val MAX_QTY = 3
    const val REWARD_OBJ = 4

    fun table() = dbTable("dbtable.construction_prize_reward", serverOnly = true) {
        column("chest_tier", CHEST_TIER, VarType.INT)
        column("weight", WEIGHT, VarType.INT)
        column("min_qty", MIN_QTY, VarType.INT)
        column("max_qty", MAX_QTY, VarType.INT)
        column("reward_obj", REWARD_OBJ, VarType.STRING)

        row("dbrow.construction_prize_reward_oak_coins") {
            column(CHEST_TIER, 1); column(WEIGHT, 60); column(MIN_QTY, 300); column(MAX_QTY, 1500); column(REWARD_OBJ, "obj.coins")
        }
        row("dbrow.construction_prize_reward_oak_sapphire") {
            column(CHEST_TIER, 1); column(WEIGHT, 25); column(MIN_QTY, 1); column(MAX_QTY, 2); column(REWARD_OBJ, "obj.uncut_sapphire")
        }
        row("dbrow.construction_prize_reward_oak_law") {
            column(CHEST_TIER, 1); column(WEIGHT, 15); column(MIN_QTY, 5); column(MAX_QTY, 15); column(REWARD_OBJ, "obj.lawrune")
        }
        row("dbrow.construction_prize_reward_teak_coins") {
            column(CHEST_TIER, 2); column(WEIGHT, 60); column(MIN_QTY, 1500); column(MAX_QTY, 5000); column(REWARD_OBJ, "obj.coins")
        }
        row("dbrow.construction_prize_reward_teak_emerald") {
            column(CHEST_TIER, 2); column(WEIGHT, 25); column(MIN_QTY, 1); column(MAX_QTY, 3); column(REWARD_OBJ, "obj.uncut_emerald")
        }
        row("dbrow.construction_prize_reward_teak_death") {
            column(CHEST_TIER, 2); column(WEIGHT, 15); column(MIN_QTY, 10); column(MAX_QTY, 25); column(REWARD_OBJ, "obj.deathrune")
        }
        row("dbrow.construction_prize_reward_mag_coins") {
            column(CHEST_TIER, 3); column(WEIGHT, 55); column(MIN_QTY, 5000); column(MAX_QTY, 12000); column(REWARD_OBJ, "obj.coins")
        }
        row("dbrow.construction_prize_reward_mag_ruby") {
            column(CHEST_TIER, 3); column(WEIGHT, 30); column(MIN_QTY, 1); column(MAX_QTY, 3); column(REWARD_OBJ, "obj.uncut_ruby")
        }
        row("dbrow.construction_prize_reward_mag_diamond") {
            column(CHEST_TIER, 3); column(WEIGHT, 15); column(MIN_QTY, 1); column(MAX_QTY, 2); column(REWARD_OBJ, "obj.uncut_diamond")
        }
    }
}
