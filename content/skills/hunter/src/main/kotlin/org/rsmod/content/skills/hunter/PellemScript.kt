package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.api.table.crafting.CraftingHandRow
import org.rsmod.api.table.hunter.HunterPellemArmourRow
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class PellemArmour(row: HunterPellemArmourRow) {
    private val recipe = CraftingHandRow.getRow(row.recipe.rowId)
    val furs = recipe.inputGamevals.zip(recipe.inputAmount).filter { (obj, _) -> obj != MIXED_HIDE_BASE }
    val product = recipe.outputGamevals.single()
    val fee = row.fee
    val label = row.label
    val price = "${row.fee.formatAmount} coins and ${row.furs}"
    val order = row.label.replaceFirstChar(Char::uppercase) + "."

    private companion object {
        const val MIXED_HIDE_BASE = "obj.hg_mixedhide_base"
    }
}

class PellemScript @Inject constructor(private val shops: Shops) : PluginScript() {
    internal val top = piece("dbrow.hunter_pellem_armour_top")
    internal val legs = piece("dbrow.hunter_pellem_armour_legs")
    internal val boots = piece("dbrow.hunter_pellem_armour_boots")
    internal val cape = piece("dbrow.hunter_pellem_armour_cape")

    override fun ScriptContext.startup() {
        onOpNpc1(PELLEM) { startDialogue(it.npc) { ifQualified { greet(it.npc) } } }
        // UNVERIFIED: Trade and Fur-clothing are refused with his Talk-to line (Leagues capture only)
        onOpNpc3(PELLEM) {
            if (player.qualifiedForGuild()) openShop(it.npc) else startDialogue(it.npc) { refuseUnqualified() }
        }
        onOpNpc4(PELLEM) {
            if (player.qualifiedForGuild()) openFurClothing() else startDialogue(it.npc) { refuseUnqualified() }
        }
    }

    private fun piece(row: String) = PellemArmour(HunterPellemArmourRow.getRow(row))

    private fun ProtectedAccess.openShop(npc: Npc) {
        shops.open(player, npc, "Pellem's Fur Store", "inv.fur_shop_guild")
    }

    private suspend fun Dialogue.ifQualified(talk: suspend Dialogue.() -> Unit) {
        if (player.qualifiedForGuild()) talk() else refuseUnqualified()
    }

    // UNVERIFIED: the expressions in all of his dialogue (guess)
    private suspend fun Dialogue.greet(npc: Npc) {
        chatNpc(happy, "Hi there. How can I help you today?")
        val choice =
            choice5(
                "What do you do here?",
                0,
                "Do you sell anything?",
                1,
                "Can you do much with animal furs?",
                2,
                "Can you make some armour for me?",
                3,
                "Never mind.",
                4,
            )
        if (choice != 0) {
            answer(npc, choice)
            return
        }
        aboutHim()
        val next =
            choice4(
                "Do you sell anything?",
                1,
                "Can you do much with animal furs?",
                2,
                "Can you make some armour for me?",
                3,
                "Never mind.",
                4,
            )
        answer(npc, next)
    }

    private suspend fun Dialogue.aboutHim() {
        chatPlayer(neutral, "What do you do here?")
        chatNpc(neutral, "I'm just a fur trader. I come across from the city most days.")
        chatPlayer(quiz, "Are you a hunter too?")
        chatNpc(neutral, "Oh no, that life isn't for me. I'm just a tailor.")
        chatNpc(quiz, "What's brought you out here anyway?")
        if (choice2("I'm just exploring.", true, "I'm here to work with the guild.", false)) {
            chatPlayer(neutral, "I'm just exploring.")
            chatNpc(happy, "Oh, enjoy yourself then!")
        } else {
            chatPlayer(neutral, "I'm here to work with the guild.")
            chatNpc(
                happy,
                "That's exciting! I expect I'll be turning some furs into clothes for you soon then?",
            )
            chatPlayer(neutral, "That depends on how much I manage to catch.")
        }
    }

    private suspend fun Dialogue.answer(npc: Npc, choice: Int) {
        when (choice) {
            1 -> {
                chatPlayer(quiz, "Do you sell anything?")
                chatNpc(happy, "Why yes I do. Here's what I have available.")
                access.openShop(npc)
            }
            2 -> {
                chatPlayer(quiz, "Can you do much with animal furs?")
                chatNpc(happy, "Of course! Why don't you take a look?")
                access.openFurClothing()
            }
            3 -> armour()
            else -> chatPlayer(neutral, "Never mind.")
        }
    }

    private suspend fun Dialogue.armour() {
        chatPlayer(quiz, "Can you make some armour for me?")
        chatNpc(happy, "I can indeed. What would you like?")
        val piece = choice5(top.order, top, legs.order, legs, boots.order, boots, cape.order, cape, "Nothing.", null)
        if (piece == null) {
            chatPlayer(neutral, "Nothing.")
            chatNpc(neutral, "Fair enough.")
            return
        }
        chatPlayer(neutral, piece.order)
        if (!access.make(piece)) {
            chatNpc(
                neutral,
                "You don't have the required items for me to make ${piece.label} for you. You need ${piece.price}.",
            )
            return
        }
        chatNpc(happy, "Here you go. Enjoy it.")
        // UNVERIFIED: the piece is in the box (the wiki has its text alone)
        objbox(piece.product, "You trade ${piece.price} for ${piece.label}.")
    }

    internal fun ProtectedAccess.make(piece: PellemArmour): Boolean =
        player
            .invTransaction(inv) {
                val target = select(inv)
                delete(target, COINS.asRSCM(RSCMType.OBJ), piece.fee)
                for ((fur, count) in piece.furs) delete(target, fur.asRSCM(RSCMType.OBJ), count)
                add(target, piece.product.asRSCM(RSCMType.OBJ), 1)
            }
            .success

    private companion object {
        const val PELLEM = "npc.hg_fur_trader"
        const val COINS = "obj.coins"
    }
}
