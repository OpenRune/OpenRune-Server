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
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), option),
        )
    }
}
