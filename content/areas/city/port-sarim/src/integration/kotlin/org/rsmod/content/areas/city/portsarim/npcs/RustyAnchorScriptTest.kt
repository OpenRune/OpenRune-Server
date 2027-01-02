package org.rsmod.content.areas.city.portsarim.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class RustyAnchorScriptTest {
    @Test
    fun GameTestState.`full pack keeps payment when the coin slot stays occupied`() =
        runGameTest(RustyAnchorScript::class) {
            prepareInventory(coins = 10)
            val before = player.inv.objs.toList()
            orderBeer()
            resume("component.chat_right:continue")
            assertEquals(before, player.inv.objs.toList())
            assertEquals(10, player.inv.count("obj.coins"))
            assertEquals(0, player.inv.count("obj.beer"))
        }

    @Test
    fun GameTestState.`exact payment frees the last slot for beer`() =
        runGameTest(RustyAnchorScript::class) {
            prepareInventory(coins = 2)
            orderBeer()
            resume("component.chat_right:continue")
            assertEquals(0, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count("obj.beer"))
            assertEquals(27, player.inv.count("obj.kebab"))
        }

    @Test
    fun GameTestState.`a free slot receives beer for two coins`() =
        runGameTest(RustyAnchorScript::class) {
            prepareInventory(coins = Int.MAX_VALUE)
            player.inv.set(player.inv.size - 1, null)
            orderBeer()
            resume("component.chat_right:continue")
            assertEquals(Int.MAX_VALUE - 2, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count("obj.beer"))
            assertEquals(26, player.inv.count("obj.kebab"))
        }

    @Test
    fun GameTestState.`coins disappearing during confirmation cannot grant beer`() =
        runGameTest(RustyAnchorScript::class) {
            prepareInventory(coins = 2)
            orderBeer()
            player.inv.set(0, null)
            val before = player.inv.objs.toList()
            resume("component.chat_right:continue")
            assertEquals(before, player.inv.objs.toList())
            assertEquals(0, player.inv.count("obj.beer"))
        }

    private fun GameTestScope.prepareInventory(coins: Int) {
        player.clearInv()
        player.fillInv(InvObj("obj.kebab", 1))
        player.inv.set(0, InvObj("obj.coins", coins))
    }

    private fun GameTestScope.orderBeer() {
        val npc = Npc("npc.rustyanchor_bartender", player.coords.translateZ(1))
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
        resume("component.chatmenu:options", 1)
        resume("component.chat_right:continue")
        resume("component.chat_left:continue")
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
        )
    }
}
