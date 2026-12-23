package org.rsmod.content.minigames.gotr.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** UNVERIFIED: every weight is from the wiki, whose drop pages carry Jagex's own rates. */
object GotrRewardTables {
    private const val REWARD_OBJ = 0
    private const val REWARD_COUNT = 1
    private const val REWARD_WEIGHT = 2
    private const val REWARD_LEVEL = 3

    private const val TALISMAN_OBJ = 0
    private const val TALISMAN_WEIGHT = 1
    private const val TALISMAN_NOTED = 2
    private const val TALISMAN_QUEST = 3

    /** [REWARD_LEVEL] is set for runes, which come in smaller stacks below that Runecraft level. */
    fun rewards() =
        dbTable("dbtable.gotr_reward", serverOnly = true) {
            column("reward", REWARD_OBJ, VarType.OBJ)
            column("count", REWARD_COUNT, VarType.INT, VarType.INT)
            column("weight", REWARD_WEIGHT, VarType.INT)
            column("level", REWARD_LEVEL, VarType.INT)

            fun reward(row: String, obj: String, count: IntRange, weight: Int, level: Int = 1) {
                row(row) {
                    columnRSCM(REWARD_OBJ, obj)
                    column(REWARD_COUNT, count.first, count.last)
                    column(REWARD_WEIGHT, weight)
                    column(REWARD_LEVEL, level)
                }
            }

            reward("dbrow.gotr_reward_air_rune", "obj.airrune", 400..500, 4, level = 1)
            reward("dbrow.gotr_reward_water_rune", "obj.waterrune", 400..500, 4, level = 5)
            reward("dbrow.gotr_reward_earth_rune", "obj.earthrune", 400..500, 4, level = 9)
            reward("dbrow.gotr_reward_fire_rune", "obj.firerune", 400..500, 4, level = 14)
            reward("dbrow.gotr_reward_mind_rune", "obj.mindrune", 250..400, 4, level = 2)
            reward("dbrow.gotr_reward_body_rune", "obj.bodyrune", 80..150, 4, level = 20)
            reward("dbrow.gotr_reward_chaos_rune", "obj.chaosrune", 61..150, 10, level = 35)
            reward("dbrow.gotr_reward_cosmic_rune", "obj.cosmicrune", 20..30, 10, level = 27)
            reward("dbrow.gotr_reward_nature_rune", "obj.naturerune", 28..150, 10, level = 44)
            reward("dbrow.gotr_reward_law_rune", "obj.lawrune", 5..120, 10, level = 54)
            reward("dbrow.gotr_reward_death_rune", "obj.deathrune", 5..120, 10, level = 65)
            reward("dbrow.gotr_reward_blood_rune", "obj.bloodrune", 5..120, 10, level = 77)
            reward("dbrow.gotr_reward_abyssal_pearls", "obj.abyssal_pearl", 14..16, 18)
            reward("dbrow.gotr_reward_intricate_pouch", "obj.gotr_intricate_pouch", 1..1, 5)
            reward("dbrow.gotr_reward_abyssal_ashes", "obj.abyssal_ashes", 1..1, 1)
            reward("dbrow.gotr_reward_needle", "obj.needle", 1..1, 1)
        }

    fun talismans() =
        dbTable("dbtable.gotr_talisman_reward", serverOnly = true) {
            column("talisman", TALISMAN_OBJ, VarType.OBJ)
            column("weight", TALISMAN_WEIGHT, VarType.INT)
            column("noted", TALISMAN_NOTED, VarType.BOOLEAN)
            column("quest", TALISMAN_QUEST, VarType.STRING)

            fun talisman(
                row: String,
                obj: String,
                weight: Int,
                noted: Boolean = true,
                quest: String? = null,
            ) {
                row(row) {
                    columnRSCM(TALISMAN_OBJ, obj)
                    column(TALISMAN_WEIGHT, weight)
                    column(TALISMAN_NOTED, noted)
                    if (quest != null) column(TALISMAN_QUEST, quest)
                }
            }

            talisman("dbrow.gotr_talisman_reward_air", "obj.air_talisman", 3)
            talisman("dbrow.gotr_talisman_reward_water", "obj.water_talisman", 3)
            talisman("dbrow.gotr_talisman_reward_earth", "obj.earth_talisman", 3)
            talisman("dbrow.gotr_talisman_reward_fire", "obj.fire_talisman", 3)
            talisman("dbrow.gotr_talisman_reward_mind", "obj.mind_talisman", 4)
            talisman("dbrow.gotr_talisman_reward_body", "obj.body_talisman", 4)
            talisman("dbrow.gotr_talisman_reward_chaos", "obj.chaos_talisman", 4)
            talisman("dbrow.gotr_talisman_reward_cosmic", "obj.cosmic_talisman", 4)
            talisman("dbrow.gotr_talisman_reward_nature", "obj.nature_talisman", 4)
            talisman(
                "dbrow.gotr_talisman_reward_elemental",
                "obj.elemental_talisman",
                1,
                noted = false,
            )
            talisman(
                "dbrow.gotr_talisman_reward_law",
                "obj.law_talisman",
                1,
                noted = false,
                quest = "quest_trollstronghold",
            )
            talisman(
                "dbrow.gotr_talisman_reward_death",
                "obj.death_talisman",
                1,
                quest = "quest_mourningsendpart2",
            )
        }
}
