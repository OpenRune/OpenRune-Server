package org.rsmod.content.minigames.gnomerestaurant

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

/** How far the player is with each teacher, see [TrainingTask]. */
var Player.cookingTraining by intVarp("varp.gnome_restaurant_cooking_training")
var Player.cocktailTraining by intVarp("varp.gnome_restaurant_cocktail_training")

/** Whether the open book is one of the two recipe books. */
var Player.isReadingRecipes by boolVarp("varp.gnome_recipe_book_open")

var Player.receivedTrainingDough by boolVarBit("varbit.aluft_training_reward")

val Player.isTrainedCook: Boolean
    get() = cookingTraining >= TrainingTask.ALL_DONE

val Player.isTrainedBartender: Boolean
    get() = cocktailTraining >= TrainingTask.ALL_DONE

/** Whether Gianne jnr. has explained the deliveries. */
var Player.knowsDeliveries by boolVarBit("varbit.aluft_played_before")

var Player.isDelivering by boolVarBit("varbit.aluft_minigame_started")
var Player.deliveryCustomer by intVarBit("varbit.aluft_current_customer")
var Player.deliveryOrder by intVarBit("varbit.aluft_current_order")
var Player.deliveryMinutes by intVarBit("varbit.aluft_time_allowed")

/** The minute the current order was given out or the last one was refused. */
var Player.deliveryStart by intVarp("varp.aluft_minigame_start_time")
var Player.refusedEasyOrder by boolVarBit("varbit.aluft_refused_easy_order")
var Player.refusedHardOrder by boolVarBit("varbit.aluft_refused_hard_order")

/** Credits towards the next item of food, and the items earned so far. */
var Player.deliveryCredits by intVarBit("varbit.aluft_credits")
var Player.earnedFood by intVarBit("varbit.aluft_player_delivery")

var Player.easyDeliveries by intVarBit("varbit.collection_aluft_easy_deliveries")
var Player.hardDeliveries by intVarBit("varbit.collection_aluft_hard_deliveries")
