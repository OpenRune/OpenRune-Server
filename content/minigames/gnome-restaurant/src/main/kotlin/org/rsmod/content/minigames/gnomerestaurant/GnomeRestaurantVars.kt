package org.rsmod.content.minigames.gnomerestaurant

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

/** How far the player is with each teacher, see [TrainingTask]. */
var Player.cookingTraining by intVarp("varp.gnome_restaurant_cooking_training")
var Player.cocktailTraining by intVarp("varp.gnome_restaurant_cocktail_training")

var Player.receivedTrainingDough by boolVarBit("varbit.aluft_training_reward")

val Player.isTrainedCook: Boolean
    get() = cookingTraining >= TrainingTask.ALL_DONE

val Player.isTrainedBartender: Boolean
    get() = cocktailTraining >= TrainingTask.ALL_DONE
