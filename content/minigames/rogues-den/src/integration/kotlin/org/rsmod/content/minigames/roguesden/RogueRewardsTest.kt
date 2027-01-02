package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class RogueRewardsTest {
    @Test
    fun GameTestState.`players pick what is in the crate`() {
        assertFound("obj.roguesden_helm", "Opening the crate, you find a Rogue mask.", 1, 1)
        assertFound(
            "obj.roguesden_body",
            "Opening the crate, you find a Rogue top... how convenient.",
            1,
            2,
        )
        assertFound(
            "obj.roguesden_legs",
            "Opening the crate, you find a pair of Rogue trousers.",
            1,
            3,
        )
        assertFound(
            "obj.roguesden_boots",
            "Opening the crate, you find a pair of Rogue boots.",
            1,
            4,
        )
        assertFound(
            "obj.roguesden_gloves",
            "Opening the crate, you find a pair of Rogue gloves.",
            1,
            5,
        )
        assertFound(KIT, "Opening the crate, you find a Rogue kit.", 2)
    }

    @Test
    fun GameTestState.`a kit turns into one of four tools`() =
        runGameTest(RogueRewardsScript::class) {
            player.clearAllInvs()
            player.inv.set(0, InvObj(KIT, 5))
            val tools = listOf("obj.spade", "obj.chisel", "obj.rope", "obj.tinderbox")
            for ((choice, tool) in tools.withIndex()) {
                use(KIT, choice + 1)
                assertEquals(1, player.inv.count(tool))
                assertEquals(4 - choice, player.inv.count(KIT))
            }
        }

    @Test
    fun GameTestState.`building needs room unless it is the last kit`() =
        runGameTest(RogueRewardsScript::class) {
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bones"))
            player.inv.set(0, InvObj(KIT, 2))
            use(KIT, 3)
            assertMessageSent("You don't have enough inventory space.")
            assertEquals(2, player.inv.count(KIT))

            player.inv.set(0, InvObj(KIT, 1))
            use(KIT, 3)
            assertEquals(1, player.inv.count("obj.rope"))
        }

    private fun GameTestState.assertFound(obj: String, message: String, vararg choices: Int) =
        runGameTest(RogueRewardsScript::class) {
            player.clearAllInvs()
            player.inv.set(0, InvObj(CRATE))
            use(CRATE, *choices)
            assertMessageSent(message)
            assertEquals(1, player.inv.count(obj))
            assertEquals(0, player.inv.count(CRATE))
        }

    private fun GameTestScope.use(obj: String, vararg choices: Int) {
        val type = ServerCacheManager.getItemOrDefault(obj)
        val held = checkNotNull(player.inv[0])
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op1(0, held, type, player.inv)))
        }
        finishDialogue(*choices)
    }

    private companion object {
        const val CRATE = "obj.roguesden_crate"
        const val KIT = "obj.roguesden_kit"
    }
}
