package org.rsmod.content.other.barrows

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.dialogue.mesanims
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarrowsRepairScript : PluginScript() {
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
        if (single.items.isEmpty()) {
            return
        }

        val title = "What would you like to do?"
        val singleText = "Repair that item: ${single.price.formatAmount} coins."
        val accepted =
            if (all.items.size > 1) {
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

    class Offer(val items: Map<Int, BarrowsStage>, val price: Int)

    fun ProtectedAccess.offer(slots: List<Int>, atStand: Boolean): Offer {
        val items = slots.mapNotNull { slot -> damaged(slot)?.let { slot to it } }.toMap()
        val price = items.values.sumOf { it.repairCost(player) }
        return Offer(items, if (atStand) price * (200 - player.smithingLvl) / 200 else price)
    }

    /** Swaps every item of the [offer] for a pristine one and takes the coins, or does nothing. */
    fun ProtectedAccess.repair(offer: Offer): Boolean {
        val items = offer.items.map { (slot, stage) -> InvCost(stage.type.id, 1, slot = slot) }
        val coins = InvCost("obj.coins".asRSCM(RSCMType.OBJ), offer.price)
        val pristine = offer.items.values.map { InvGain(it.pristine.id, 1) }
        return player
            .invConsumeAndAdd(
                inv,
                consume = if (offer.price > 0) items + coins else items,
                obj = pristine.first().obj,
                count = 1,
                byproducts = pristine.drop(1),
            )
            .success
    }

    private fun ProtectedAccess.damaged(slot: Int): BarrowsStage? =
        BarrowsStage.of(inv[slot])?.takeUnless { it.isPristine }

    private companion object {
        const val SQUIRE = "npc.pest_squire_blacksmith"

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
