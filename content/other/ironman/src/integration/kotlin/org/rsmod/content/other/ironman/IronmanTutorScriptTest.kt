package org.rsmod.content.other.ironman

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.game.outgoing.interfaces.IfSetText
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

class IronmanTutorScriptTest {
    @Test
    fun GameTestState.`armour is refused with one space and granted on retry with three`() =
        runGameTest(IronmanTutorScript::class) {
            val type = checkNotNull(ServerCacheManager.getNpc("npc.ironman_tutor_1"))
            val tutor = spawnNpc(CoordGrid(0, 50, 50, 29, 28), type)
            player.teleport(tutor.coords.translateZ(-1))
            player.gamemode = PlayerGamemode.ULTIMATE_IRONMAN
            val inv = player.inv
            player.fillInv(InvObj("obj.bronze_dagger", 1))
            inv.set(0, null)
            val before = inv.objs.toList()

            requestArmour(tutor)
            assertEquals(before, inv.objs.toList())
            assertTutorText("I'd give you some armour but you don't have enough room in your inventory.")
            continueChat("component.chat_left:continue")

            inv.set(1, null)
            inv.set(2, null)
            requestArmour(tutor)
            assertTutorText("There you go. Wear it with pride.")
            assertEquals(1, inv.count("obj.ultimate_ironman_helm"))
            assertEquals(1, inv.count("obj.ultimate_ironman_platebody"))
            assertEquals(1, inv.count("obj.ultimate_ironman_platelegs"))
            assertEquals(inv.size - 3, inv.count("obj.bronze_dagger"))
        }

    private fun GameTestScope.requestArmour(tutor: Npc) {
        player.opNpc3(tutor)
        advanceUntil({ player.ui.containsModal("interface.chat_right") }, timeoutTicks = 5)
        client.clearOutgoing()
        continueChat("component.chat_right:continue")
    }

    private fun GameTestScope.continueChat(component: String) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), -1),
        )
    }

    private fun GameTestScope.assertTutorText(text: String) {
        assertModalOpen("interface.chat_left")
        val lines = client.mapOf(IfSetText::text).map { it.replace("<br>", " ") }
        assertTrue(text in lines) { "Expected $text, got $lines" }
    }
}
