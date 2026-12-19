package org.rsmod.content.areas.wilderness

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class SkullyTest {
    @Test
    fun GameTestState.`all chest explanations cover key loss and transfer before returning to the menu`() =
        runGameTest(SkullyScript::class) {
            val skully = Npc("npc.wildy_hub_refugee1", player.coords.translateZ(1))
            fun explainChest(newcomer: Boolean, iron: Boolean) {
                player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(skully))) }
                respond()
                respond(1)
                npcPage("loot")
                playerPage(if (newcomer) "haven't" else "yes")
                if (newcomer) npcPage("loot")
                npcPage("enchantment")
                playerPage("how")
                npcPage("chest")
                playerPage("lose")
                npcPage("key")
                npcPage("skull")
                playerPage("their key")
                npcPage("open")
                if (iron) {
                    npcPage("Iron")
                } else {
                    npcPage("worth")
                    npcPage("destroy")
                }
                npcPage("food")
                npcPage("fee")
                assertModalOpen("interface.chatmenu")
                player.clearPendingAction()
            }

            explainChest(newcomer = true, iron = false)
            player.setVarBit("varbit.wildy_has_player_kill", 1)
            explainChest(newcomer = false, iron = false)
            player.setVarBit("varbit.wildy_has_player_kill", 0)
            player.gamemode = PlayerGamemode.IRONMAN
            explainChest(newcomer = false, iron = true)
        }

    private fun GameTestScope.npcPage(topic: String) {
        assertModalOpen("interface.chat_left")
        checkPage(topic)
    }

    private fun GameTestScope.playerPage(topic: String) {
        assertModalOpen("interface.chat_right")
        checkPage(topic)
    }

    private fun GameTestScope.checkPage(topic: String) {
        val text = client.filterIsInstance<MessageGame>().last().message.substringAfter('|')
        check(text.contains(topic, ignoreCase = true)) { "Expected '$topic' in '$text'" }
        respond()
    }

    @Test
    fun GameTestState.`price questions and declining return to the right menus without charging`() =
        runGameTest(SkullyScript::class) {
            val skully = Npc("npc.wildy_hub_refugee1", player.coords.translateZ(1))
            player.clearInv()
            player.inv[0] = InvObj("obj.coins", 1_000_000)
            player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(skully))) }
            respond()
            respond(2)
            playerPage("keys")
            npcPage("keys")
            npcPage("million")
            respond(3)
            assertModalOpen("interface.chat_right")
            assertMessageSent("${player.displayName}|How much?!")
            respond()
            npcPage("million")
            playerPage("why")
            npcPage("runes")
            npcPage("beer")
            playerPage("beer")
            npcPage("brews")
            npcPage("coins")
            npcPage("million")
            respond(2)
            playerPage("not now")
            npcPage("else")
            respond(3)
            playerPage("claimed")
            npcPage("yet")
            respond(4)
            playerPage("who")
            npcPage("monsters")
            npcPage("Wilderness")
            npcPage("skull")
            playerPage("happened")
            npcPage("hunter")
            npcPage("Bone Yard")
            npcPage("spear")
            playerPage("survive")
            npcPage("ring of life")
            npcPage("lost")
            npcPage("Ferox")
            playerPage("Wilderness")
            npcPage("shop")
            npcPage("else")
            respond(5)
            playerPage("goodbye")
            npcPage("keys")
            assertModalNotOpen("interface.chatmenu")
            assertEquals(0, player.vars["varbit.wildy_keys_unlocked"])
            assertEquals(1_000_000, player.inv.physicalCount("obj.coins"))
        }

    @Test
    fun GameTestState.`unlocked talk explains all settings and both threshold outcomes return to settings`() =
        runGameTest(SkullyScript::class) {
            val skully = Npc("npc.wildy_hub_refugee1", player.coords.translateZ(1))
            player.setVarBit("varbit.wildy_keys_unlocked", 1)
            player.setVarp("varp.wildy_key_threshold", 100_000)
            player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(skully))) }
            respond()
            respond(2)
            playerPage("settings")
            npcPage("free")
            npcPage("potions")
            npcPage("valuable")
            for (enabled in listOf(1, 0)) {
                respond(1)
                respond()
                assertEquals(enabled, player.vars["varbit.wildy_keys_enabled"])
                respond(2)
                npcPage("potions")
                assertEquals(enabled, player.vars["varbit.wildy_keys_drop_supplies"])
                respond(3)
                npcPage("valuable")
                assertEquals(enabled, player.vars["varbit.wildy_keys_drop_valuables"])
            }
            for (threshold in listOf(100_000, 250_000)) {
                respond(4)
                npcPage("threshold")
                player.resumeCountDialog(threshold)
                advance()
                npcPage(if (threshold == 100_000) "already" else "valuable")
                assertEquals(threshold, player.vars["varp.wildy_key_threshold"])
                assertModalOpen("interface.chatmenu")
            }
        }

    @Test
    fun GameTestState.`Skully rechecks the coins after the last purchase prompt`() =
        runGameTest(SkullyScript::class) {
            val skully = Npc("npc.wildy_hub_refugee1", player.coords.translateZ(1))
            player.clearInv()
            player.inv[0] = InvObj("obj.coins", 2_000_000)
            offer(skully)
            player.inv[0] = InvObj("obj.coins", 999_999)
            respond(1)
            npcPage("million")
            assertEquals(999_999, player.inv.physicalCount("obj.coins"))
            assertEquals(0, player.vars["varbit.wildy_keys_unlocked"])
            assertEquals(0, player.vars["varbit.wildy_keys_enabled"])
        }

    @Test
    fun GameTestState.`settings cannot sell keys and talk requires a separate payment confirmation`() =
        runGameTest(SkullyScript::class) {
            val skully = Npc("npc.wildy_hub_refugee1", player.coords.translateZ(1))
            player.clearInv()
            player.inv[0] = InvObj("obj.coins", 2_000_000)
            player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op4(skully))) }
            respond()
            assertModalNotOpen("interface.chatmenu")
            assertEquals(0, player.vars["varbit.wildy_keys_unlocked"])
            assertEquals(2_000_000, player.inv.physicalCount("obj.coins"))
            player.clearPendingAction()

            offer(skully)
            respond(2)
            assertEquals(0, player.vars["varbit.wildy_keys_unlocked"])
            assertEquals(2_000_000, player.inv.physicalCount("obj.coins"))
            player.clearPendingAction()
            offer(skully)
            respond(1)
            assertEquals(1, player.vars["varbit.wildy_keys_unlocked"])
            assertEquals(1, player.vars["varbit.wildy_keys_enabled"])
            assertEquals(1_000_000, player.inv.physicalCount("obj.coins"))
            player.clearPendingAction()

            player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op4(skully))) }
            respond(1)
            assertEquals(0, player.vars["varbit.wildy_keys_enabled"])
            assertEquals(1_000_000, player.inv.physicalCount("obj.coins"))
        }

    private fun GameTestScope.offer(skully: Npc) {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(skully))) }
        assertModalOpen("interface.chat_left")
        respond()
        respond(2)
        assertModalOpen("interface.chat_right")
        repeat(3) { respond() }
        respond(1)
        playerPage("pay")
        assertModalOpen("interface.chat_left")
        respond()
        assertModalOpen("interface.chatmenu")
        assertEquals(2_000_000, player.inv.physicalCount("obj.coins"))
    }

    private fun GameTestScope.respond(option: Int = -1) {
        if (option != -1) assertModalOpen("interface.chatmenu")
        val component = when {
            option != -1 -> "component.chatmenu:options"
            player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
            player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
            else -> error("No dialogue to continue")
        }
        val packed = component.asRSCM(RSCMType.COMPONENT)
        client.clearOutgoing()
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), option),
        )
    }
}
