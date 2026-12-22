package org.rsmod.content.areas.city.desert.nardah

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.table.herblore.HerbloreCleaningRow
import org.rsmod.api.table.herblore.HerbloreUnfinishedRow
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Zahur : PluginScript() {
    private val herbs: List<HerbloreCleaningRow> by lazy {
        HerbloreCleaningRow.all().filter { it.category == "Herbs" }
    }

    private val unfinished: List<HerbloreUnfinishedRow> by lazy {
        val herbItems = herbs.map { it.output.id }.toSet()
        HerbloreUnfinishedRow.all().filter { it.input.id in herbItems && it.brewTicks.isEmpty() }
    }
    private val waterNote: String by lazy {
        checkNotNull(ServerCacheManager.getItem(WATER)).note()
    }

    override fun ScriptContext.startup() {
        onOpNpc1(ZAHUR) { startDialogue(it.npc) { zahur() } }
        onOpNpc3(ZAHUR) { startDialogue(it.npc) { decantPotions() } }
        onOpNpc5(ZAHUR) { startDialogue(it.npc) { makeUnfinished() } }
        onOpNpc4(ZAHUR) { startDialogue(it.npc) { cleanHerbs(herbs) } }
        onOpNpcU(ZAHUR) { use ->
            val used = herbs.filter { it.input.id == use.objType.id }
            startDialogue(use.npc) { cleanHerbs(used) }
        }
    }

    private suspend fun Dialogue.zahur() {
        chatNpc(
            happy,
            "Hi there. Do you need anything? I can clean herbs for a fee of $FEE coins per herb. " +
                "I can clean all of your herbs at once, or I can do individual herbs if you show " +
                "them to me.",
        )
        val topic =
            menu(
                "Please clean all my herbs." to Topic.Clean,
                "Please decant my potions." to Topic.Decant,
                "Why would I pay for you to clean herbs?" to Topic.Why,
                "Who's that kid outside your shop?" to Topic.Kid,
                "Maybe another time." to Topic.Leave,
            )
        when (topic) {
            Topic.Clean -> cleanHerbs(herbs)
            Topic.Decant -> decantPotions()
            Topic.Why -> {
                chatPlayer(quiz, "Why would I pay for you to clean herbs?")
                chatNpc(
                    neutral,
                    "Many of my customers wish to sell the herbs which they can't clean to other " +
                        "adventurers. They might hope for a better price by doing this.",
                )
            }
            Topic.Kid -> {
                chatPlayer(quiz, "Who's that kid outside your shop?")
                chatNpc(
                    neutral,
                    "I do not know where he came from. He came to Nardah recently, and said his " +
                        "business might help my customers, so I let him have some space out there.",
                )
            }
            Topic.Leave -> chatPlayer(neutral, "Maybe another time.")
        }
    }

    private suspend fun Dialogue.cleanHerbs(wanted: List<HerbloreCleaningRow>) {
        val takesNotes = player.vars[HARD_DIARY] != 0
        val jobs =
            wanted.flatMap { herb ->
                val plain = herb.inputGameval to herb.outputGameval
                if (takesNotes) listOf(plain, herb.input.note() to herb.output.note())
                else listOf(plain)
            }
        if (jobs.none { (grimy, _) -> grimy in player.inv }) {
            chatNpc(neutral, "I didn't find anything that I could clean.")
            return
        }
        val cleaned = jobs.sumOf { (grimy, clean) -> serve(player, mapOf(grimy to 1), clean) }
        if (cleaned == 0) {
            chatNpc(neutral, "I charge $FEE coins for each herb. Come back when you have the money.")
            return
        }
        access.publish(PlayerActivityEvent(player, "herbs_cleaned:Zahur", cleaned))
        chatNpc(happy, "There you go.")
    }

    private suspend fun Dialogue.makeUnfinished() {
        if (player.vars[HARD_DIARY] == 0 && HERBLORE_CAPES.none { it in player.worn }) {
            chatNpc(
                neutral,
                "I only do that for those who have finished the hard tasks of the Desert Diary, " +
                    "or who wear the Herblore cape.",
            )
            return
        }
        val made =
            unfinished.sumOf { potion ->
                val herb = potion.input
                val notedOutput = potion.output.note()
                serve(player, mapOf(herb.internalName to 1, WATER to 1), potion.outputGameval) +
                    serve(player, mapOf(herb.note() to 1, WATER to 1), notedOutput) +
                    serve(player, mapOf(herb.internalName to 1, waterNote to 1), notedOutput) +
                    serve(player, mapOf(herb.note() to 1, waterNote to 1), notedOutput)
            }
        if (made == 0) {
            chatNpc(
                neutral,
                "Bring me clean herbs, vials of water and $FEE coins for each potion you'd like.",
            )
            return
        }
        chatNpc(happy, "There you go.")
    }

    private suspend fun Dialogue.decantPotions() {
        val dose =
            choice5(
                "One dose.",
                1,
                "Two doses.",
                2,
                "Three doses.",
                3,
                "Four doses.",
                4,
                "Cancel.",
                0,
                title = "How many doses in each vial?",
            )
        if (dose == 0) {
            return
        }
        when (Decanting.decant(player, dose)) {
            Decanting.Result.Decanted -> chatNpc(happy, "There you go.")
            Decanting.Result.NothingToDecant ->
                chatNpc(neutral, "I don't think you've got anything that I can decant.")
            Decanting.Result.CannotPayForVials ->
                chatNpc(
                    neutral,
                    "You'll need more vials for that, or ${Decanting.vialPrice()} coins for each " +
                        "one I supply, and the space to carry them.",
                )
        }
    }

    private fun ItemServerType.note(): String =
        checkNotNull(ServerCacheManager.getItem(certlink)).internalName

    private enum class Topic {
        Clean,
        Decant,
        Why,
        Kid,
        Leave,
    }

    internal companion object {
        const val ZAHUR = "npc.elid_herbalist"
        const val COINS = "obj.coins"
        const val FEE = 200
        const val WATER = "obj.vial_water"
        const val HARD_DIARY = "varbit.desert_hard_reward"
        val HERBLORE_CAPES =
            setOf("obj.skillcape_herblore", "obj.skillcape_herblore_trimmed")

        /** Swaps as many of [each] as the player holds and can pay for. Returns how many. */
        fun serve(player: Player, each: Map<String, Int>, output: String): Int {
            val held = each.minOf { (obj, perPotion) -> player.inv.count(obj) / perPotion }
            val count = minOf(held, player.inv.count(COINS) / FEE)
            val costs = each.mapValues { it.value * count } + (COINS to count * FEE)
            return if (count > 0 && player.invExchange(costs, output, count)) count else 0
        }
    }
}
