package org.rsmod.content.other.barrows

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.dialogue.mesanims
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarrowsRepairScript : PluginScript() {
    private var Player.coinsLost by intVarp("varp.tracking_coins_lost")

    override fun ScriptContext.startup() {
        for (npc in REPAIR_OPS) {
            onOpNpc4(npc) { repairAny(it.npc) }
        }
        val repairable = BarrowsStage.all.filterNot { it.isPristine }
        for (npc in REPAIRERS.map { checkNotNull(ServerCacheManager.getNpc(it)) }) {
            for (stage in repairable) {
                onOpNpcU(npc, stage.type) { offerRepair(it.npc, it.invSlot) }
            }
        }
        for (npc in REFUSES_OTHER_ITEMS) {
            onOpNpcU(npc) {
                chatNpc(
                    it.npc,
                    mesanims.confused,
                    "Sorry friend, but I can't do anything with that.",
                )
            }
        }
        for (stage in repairable) {
            onOpLocU("loc.poh_repair_3", stage.type) { offerRepair(npc = null, it.invSlot) }
        }
        onOpNpc1(SQUIRE) { squireDialogue(it.npc) }
    }

    private suspend fun ProtectedAccess.squireDialogue(npc: Npc) {
        chatPlayer(mesanims.quiz, "Can you repair my items for me?")
        chatNpc(
            npc,
            mesanims.happy,
            "Of course I'll repair it, though the materials may cost you. Just hand me the item " +
                "and I'll have a look.",
        )
    }

    private suspend fun ProtectedAccess.repairAny(npc: Npc) {
        val first = inv.indices.firstOrNull { damaged(it) != null }
        if (first == null) {
            chatNpc(npc, mesanims.neutral, "You don't have anything I can repair.")
            return
        }
        offerRepair(npc, first)
    }

    private suspend fun ProtectedAccess.offerRepair(npc: Npc?, slot: Int) {
        val single = offer(listOf(slot), atStand = npc == null)
        val all = offer(inv.indices.toList(), atStand = npc == null)
        if (single.repairs.isEmpty()) {
            return
        }

        val title = "What would you like to do?"
        val singleText = "Repair that item: ${single.price.formatAmount} coins."
        val accepted =
            if (all.repairs.size > 1) {
                val allText = "Repair all items: ${all.price.formatAmount} coins."
                choice3(singleText, single, allText, all, "Cancel.", null, title)
            } else {
                choice2(singleText, single, "Cancel.", null, title)
            } ?: return

        val repaired = repair(accepted)
        if (npc == null) {
            // UNVERIFIED: the wording.
            if (!repaired) mes("You need ${accepted.price.formatAmount} coins to repair that.")
        } else if (repaired) {
            chatNpc(npc, mesanims.happy, "There you go, happy doing business with you!")
        } else {
            val price = accepted.price.formatAmount
            chatNpc(npc, mesanims.neutral, "I'll need $price coins to repair that.")
        }
    }

    class Repair(val slot: Int, val stage: BarrowsStage, val price: Int)

    class Offer(val repairs: List<Repair>, val atStand: Boolean) {
        val price: Int = repairs.sumOf { it.price }
    }

    fun ProtectedAccess.offer(slots: List<Int>, atStand: Boolean): Offer {
        val repairs =
            slots.mapNotNull { slot ->
                val stage = damaged(slot) ?: return@mapNotNull null
                val cost = stage.repairCost(player)
                val price = if (atStand) (cost * (200 - player.smithingLvl) + 100) / 200 else cost
                Repair(slot, stage, price)
            }
        return Offer(repairs, atStand)
    }

    /** Swaps every item of the [offer] for a pristine one and takes the coins, or does nothing. */
    fun ProtectedAccess.repair(offer: Offer): Boolean {
        val items = offer.repairs.map { InvCost(it.stage.type.id, 1, slot = it.slot) }
        val coins = InvCost("obj.coins".asRSCM(RSCMType.OBJ), offer.price)
        val pristine = offer.repairs.map { InvGain(it.stage.pristine.id, 1) }
        val result =
            player.invConsumeAndAdd(
                inv,
                consume = if (offer.price > 0) items + coins else items,
                obj = pristine.first().obj,
                count = 1,
                byproducts = pristine.drop(1),
            )
        if (!result.success) {
            return false
        }
        for (repair in offer.repairs) {
            player.coinsLost += minOf(repair.price, Int.MAX_VALUE - player.coinsLost)
        }
        if (offer.atStand) {
            TrainingXpSource.note(player, "smithing:loc.poh_repair_3")
            statAdvance("stat.smithing", STAND_XP * offer.repairs.size)
        }
        return true
    }

    private fun ProtectedAccess.damaged(slot: Int): BarrowsStage? =
        BarrowsStage.of(inv[slot])?.takeUnless { it.isPristine }

    private companion object {
        const val SQUIRE = "npc.pest_squire_blacksmith"
        const val STAND_XP = 25.0

        val REPAIR_OPS = listOf("npc.bob", "npc.prif_armourstore", "npc.fortis_shop_blacksmith")

        val REFUSES_OTHER_ITEMS = listOf("npc.bob", "npc.death_smithy", SQUIRE)

        val REPAIRERS =
            listOf(
                "npc.bob",
                "npc.tindel_marchant",
                "npc.death_smithy",
                SQUIRE,
                "npc.prif_armourstore",
                "npc.fortis_shop_blacksmith",
            )
    }
}
