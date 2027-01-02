package org.rsmod.content.areas.misc.miningguild.npcs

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
class GadrinCapePurchaseTest {
    @Test
    fun GameTestState.`only maxed Mining buys the untrimmed cape and hood`() =
        runGameTest(GadrinScript::class) {
            player.clearInv()
            player.inv.set(0, InvObj("obj.coins", 99_000))
            player.setBaseLevel("stat.smithing", 98)
            player.setCurrentLevel("stat.smithing", 99)

            buyCape()

            assertEquals(0, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count("obj.skillcape_mining"))
            assertEquals(0, player.inv.count("obj.skillcape_mining_trimmed"))
            assertEquals(1, player.inv.count("obj.skillcape_mining_hood"))
        }

    @Test
    fun GameTestState.`a second maxed skill buys the trimmed cape and hood once per confirmation`() =
        runGameTest(GadrinScript::class) {
            player.clearInv()
            player.inv.set(0, InvObj("obj.coins", 198_000))
            player.setBaseLevel("stat.smithing", 99)
            player.setCurrentLevel("stat.smithing", 98)

            buyCape()
            resume("component.chat_right:continue")

            assertEquals(99_000, player.inv.count("obj.coins"))
            assertEquals(0, player.inv.count("obj.skillcape_mining"))
            assertEquals(1, player.inv.count("obj.skillcape_mining_trimmed"))
            assertEquals(1, player.inv.count("obj.skillcape_mining_hood"))
        }

    @Test
    fun GameTestState.`one free slot leaves the inventory unchanged even with exact payment`() =
        runGameTest(GadrinScript::class) {
            player.fillInv(InvObj("obj.kebab", 1))
            player.inv.set(0, InvObj("obj.coins", 99_000))
            player.inv.set(player.inv.size - 1, null)
            val before = player.inv.objs.toList()

            buyCape()

            assertEquals(before, player.inv.objs.toList())
        }

    private fun GameTestScope.buyCape() {
        player.setBaseLevel("stat.mining", 99)
        val npc = Npc("npc.mguild_capeseller", player.coords.translateZ(1))
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
        resume("component.chat_left:continue")
        resume("component.chatmenu:options", 3)
        resume("component.chat_right:continue")
        resume("component.chat_left:continue")
        resume("component.chatmenu:options", 2)
        resume("component.chat_right:continue")
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
        )
    }
}
