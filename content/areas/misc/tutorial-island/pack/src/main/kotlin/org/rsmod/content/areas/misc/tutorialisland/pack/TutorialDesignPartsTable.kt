package org.rsmod.content.areas.misc.tutorialisland.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object TutorialDesignPartsTable {
    const val NAME = 0
    const val SLOT = 1
    const val MAX = 2
    const val COLOUR = 3
    const val MALE_DEFAULT = 4
    const val FEMALE_DEFAULT = 5
    const val DEFAULT_COLOUR = 6

    fun table() =
        dbTable("dbtable.tutorial_design_parts", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("slot", SLOT, VarType.INT)
            column("max", MAX, VarType.INT)
            column("colour", COLOUR, VarType.BOOLEAN)
            column("male_default", MALE_DEFAULT, VarType.INT)
            column("female_default", FEMALE_DEFAULT, VarType.INT)
            column("default_colour", DEFAULT_COLOUR, VarType.INT)

            fun style(row: String, name: String, slot: Int, male: Int, female: Int) {
                row(row) {
                    column(NAME, name)
                    column(SLOT, slot)
                    column(MAX, 0)
                    column(COLOUR, false)
                    column(MALE_DEFAULT, male)
                    column(FEMALE_DEFAULT, female)
                    column(DEFAULT_COLOUR, 0)
                }
            }

            fun colour(row: String, name: String, slot: Int, max: Int, default: Int) {
                row(row) {
                    column(NAME, name)
                    column(SLOT, slot)
                    column(MAX, max)
                    column(COLOUR, true)
                    column(MALE_DEFAULT, 0)
                    column(FEMALE_DEFAULT, 0)
                    column(DEFAULT_COLOUR, default)
                }
            }

            style("dbrow.tutorial_design_head", "head", 0, 9, 45)
            style("dbrow.tutorial_design_jaw", "jaw", 1, 14, 292)
            style("dbrow.tutorial_design_torso", "torso", 2, 109, 56)
            style("dbrow.tutorial_design_arms", "arms", 3, 26, 61)
            style("dbrow.tutorial_design_hands", "hands", 4, 33, 67)
            style("dbrow.tutorial_design_legs", "legs", 5, 36, 70)
            style("dbrow.tutorial_design_feet", "feet", 6, 42, 79)
            colour("dbrow.tutorial_design_hair", "hair", 0, 11, 0)
            colour("dbrow.tutorial_design_torso_col", "torso_col", 1, 15, 3)
            colour("dbrow.tutorial_design_legs_col", "legs_col", 2, 15, 2)
            colour("dbrow.tutorial_design_feet_col", "feet_col", 3, 5, 0)
            colour("dbrow.tutorial_design_skin", "skin", 4, 7, 0)
        }
}
