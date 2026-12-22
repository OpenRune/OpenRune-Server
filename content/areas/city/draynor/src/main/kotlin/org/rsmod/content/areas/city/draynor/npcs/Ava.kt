package org.rsmod.content.areas.city.draynor.npcs

import jakarta.inject.Inject
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseRangedLvl
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Ava @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(AVA) { startDialogue(it.npc) { ava(it.npc) } }
        onOpNpc3(AVA) { openShop(it.npc) }
        onOpNpc4(AVA) { startDialogue(it.npc) { devices() } }
    }

    private fun ProtectedAccess.openShop(npc: Npc) {
        shops.open(player, npc, "Ava's Odds and Ends", "inv.anma_shop")
    }

    private suspend fun Dialogue.ava(npc: Npc) {
        chatNpc(
            happy,
            "Hello again. Are you after another device, or some information, or would you like " +
                "to see my goods for sale?",
        )
        when (
            choice3(
                "Devices, please.",
                1,
                "I'd like information, please.",
                2,
                "I'd like to see your stuff for sale, please.",
                3,
            )
        ) {
            1 -> {
                chatPlayer(happy, "Devices, please.")
                devices()
            }
            2 -> {
                chatPlayer(happy, "I'd like information, please.")
                for (line in INFORMATION) {
                    chatNpc(neutral, line)
                }
            }
            3 -> {
                chatPlayer(happy, "I'd like to see your stuff for sale, please.")
                chatNpc(happy, "Here's my shop.")
                access.openShop(npc)
            }
        }
    }

    private suspend fun Dialogue.devices() {
        if (!QuestRequirements.hasCompleted(player, "quest_animalmagnetism")) {
            chatNpc(neutral, "I don't have anything ready for you yet.")
            return
        }
        when (
            choice4(
                "Ava's attractor ($PRICE coins)",
                1,
                "Ava's accumulator ($ARROWS steel arrows, and $PRICE coins or an attractor)",
                2,
                "Ava's assembler ($ARROWS mithril arrows, Vorkath's head and an accumulator)",
                3,
                "Nothing, thanks.",
                4,
            )
        ) {
            1 -> buy(mapOf(COINS to PRICE), ATTRACTOR)
            2 -> buyAccumulator()
            3 -> buyAssembler()
        }
    }

    private suspend fun Dialogue.buyAssembler() {
        if (player.baseRangedLvl < ASSEMBLER_LEVEL) {
            chatNpc(neutral, "You need a Ranged level of $ASSEMBLER_LEVEL to use that one.")
            return
        }
        val base = if (ACCUMULATOR in player.inv) ACCUMULATOR to 1 else COINS to ASSEMBLER_PRICE
        buy(mapOf("obj.mithril_arrow" to ARROWS, "obj.vorkath_head" to 1, base), "obj.avas_assembler")
    }

    private suspend fun Dialogue.buyAccumulator() {
        if (player.baseRangedLvl < ACCUMULATOR_LEVEL) {
            chatNpc(neutral, "You need a Ranged level of $ACCUMULATOR_LEVEL to use that one.")
            return
        }
        val upfront = if (ATTRACTOR in player.inv) ATTRACTOR to 1 else COINS to PRICE
        buy(mapOf(STEEL_ARROW to ARROWS, upfront), ACCUMULATOR)
    }

    private suspend fun Dialogue.buy(costs: Map<String, Int>, device: String) {
        if (costs.any { (obj, count) -> player.inv.count(obj) < count }) {
            chatNpc(sad, "You don't have everything I need for that.")
            return
        }
        if (!player.invExchange(costs, device)) {
            access.mes("You don't have enough inventory space.")
            return
        }
        if (device == ACCUMULATOR) {
            access.publish(PlayerActivityEvent(player, "ava_device:accumulator"))
        }
        objbox(device, "Ava hands you a new device.")
    }

    private companion object {
        const val AVA = "npc.anma_assistant"
        const val COINS = "obj.coins"
        const val STEEL_ARROW = "obj.steel_arrow"
        const val ATTRACTOR = "obj.anma_30_reward"
        const val ACCUMULATOR = "obj.anma_50_reward"
        const val PRICE = 999
        const val ARROWS = 75
        const val ACCUMULATOR_LEVEL = 50
        const val ASSEMBLER_LEVEL = 70
        const val ASSEMBLER_PRICE = 4_999
        val INFORMATION =
            listOf(
                "Just a few bits of information before you run away to persecute rock crabs or " +
                    "cows.",
                "Firstly, your new device won't work if you are wearing certain metallic chest " +
                    "armours.",
                "The magnetic attraction required for operation would cause feedback, so the " +
                    "device does not allow such incompatible item equip page.",
                "Secondly, although the device is calibrated to attract only arrow heads, there " +
                    "is a chance that other magnetically active items will be attracted.",
                "The arrow recovery function of the devices is slightly different and relies " +
                    "upon a harmonic bond between your arrows and the chicken's magnet. You'll " +
                    "thus only recover arrows which you have fired rather than those",
                "fired by nearby folks.",
                "You'll also need to move about if you want to collect arrows since the " +
                    "gathering of long-lost arrowheads can't work otherwise.",
                "Finally, the device will only work when worn. It automatically deactivates in " +
                    "other circumstances.",
                "I was worried about what would happen if you were to place it in a bank in its " +
                    "active state, so I've made sure it only works when it's on your back.",
            )
    }
}
