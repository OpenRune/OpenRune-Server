package org.rsmod.content.minigames.gnomerestaurant

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.GnomeRestaurantTrainingRow

/**
 * A dish the trainee makes for a teacher. Each teacher has four of them, and the training counts
 * two stages for each: the teacher still has to ask for it, or the trainee is making it.
 */
enum class TrainingTask(row: String, position: Int) {
    TOAD_CRUNCHIES("dbrow.gnome_training_toad_crunchies", 0),
    CHOCCHIP_CRUNCHIES("dbrow.gnome_training_chocchip_crunchies", 1),
    TOAD_BATTA("dbrow.gnome_training_toad_batta", 2),
    CHEESE_TOMATO_BATTA("dbrow.gnome_training_cheese_tomato_batta", 3),
    FRUIT_BLAST("dbrow.gnome_training_fruit_blast", 0),
    PINEAPPLE_PUNCH("dbrow.gnome_training_pineapple_punch", 1),
    WIZARD_BLIZZARD("dbrow.gnome_training_wizard_blizzard", 2),
    SHORT_GREEN_GUY("dbrow.gnome_training_short_green_guy", 3);

    private val row by lazy { GnomeRestaurantTrainingRow.getRow(row) }

    val toAsk: Int = 1 + 2 * position
    val making: Int = toAsk + 1
    val done: Int = toAsk + 2

    val dish: String
        get() = row.dishGameval

    val premade: String
        get() = row.premadeGameval

    val utensil: String
        get() = row.utensilGameval

    val supplies: List<String>
        get() = row.suppliesGamevals

    companion object {
        const val NOT_STARTED = 0
        const val ALL_DONE = 9
    }
}

internal fun Dialogue.carries(obj: String): Boolean = obj in player.inv

// UNVERIFIED: what happens to supplies that do not fit.
internal fun Dialogue.handOver(objRepo: ObjRepository, objs: List<String>) {
    objs.forEach { access.invAddOrDrop(objRepo, it) }
}
