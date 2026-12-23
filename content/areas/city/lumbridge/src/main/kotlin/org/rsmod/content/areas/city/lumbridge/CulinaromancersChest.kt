package org.rsmod.content.areas.city.lumbridge

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The chest only shows once the Recipe for Disaster varbit is far enough along. */
class CulinaromancersChest @Inject constructor(private val shops: Shops) : PluginScript() {
    private var Player.recipeForDisaster by intVarBit("varbit.hundred_main_quest_var")
    private val Player.eliteDiary by boolVarBit("varbit.lumbridge_diary_elite_complete")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.showChest() }
        onOpLoc4("loc.hundred_goodchest_base") { openChest("inv.hundred_foodchest10") }
        onOpLoc5("loc.hundred_goodchest_base") { openChest("inv.hundred_rewardchest10") }
    }

    private fun Player.showChest() {
        if (QuestRequirements.hasCompleted(this, "quest_recipefordisaster")) {
            recipeForDisaster = QUEST_COMPLETE
        }
    }

    private suspend fun ProtectedAccess.openChest(stock: String) {
        arriveDelay()
        shops.open(
            player = player,
            title = "Culinaromancer's Chest",
            shopInv = stock,
            buyPercentage = BUY_PERCENTAGE,
            sellPercentage = if (player.eliteDiary) DIARY_SELL_PERCENTAGE else SELL_PERCENTAGE,
            changePercentage = CHANGE_PERCENTAGE,
        )
    }

    private companion object {
        const val QUEST_COMPLETE = 5
        const val BUY_PERCENTAGE = 40.0
        const val SELL_PERCENTAGE = 130.0
        const val DIARY_SELL_PERCENTAGE = 104.0
        const val CHANGE_PERCENTAGE = 2.0
    }
}
