package org.rsmod.content.other.diaries

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldUDefaultEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.diaries.perks.RingAlchemyScript
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RingAlchemyTest {
    @Test
    fun GameTestState.`each cast turns one item into its coins and stops at the daily limit`() =
        runGameTest(RingAlchemyScript::class) {
            player.placeAt(CoordGrid(3222, 3218))
            player.clearAllInvs()
            player.setCurrentLevel("stat.magic", 99)
            player.inv[0] = InvObj(RING, 1)
            player.inv[1] = InvObj(LOOT, 1)
            player.inv[2] = InvObj(LOOT, 1)
            val coins = checkNotNull(ServerCacheManager.getItem(LOOT)).lowAlch

            useOnRing(slot = 1)
            assertEquals(1, player.inv.count(LOOT))
            assertEquals(coins, player.inv.count("obj.coins"))
            assertEquals(1, player.vars[CASTS])

            VarPlayerIntMapSetter.set(player, CASTS, 30)
            advance(ticks = 5)
            useOnRing(slot = 2)
            assertEquals(1, player.inv.count(LOOT))
            assertEquals(coins, player.inv.count("obj.coins"))
        }

    @Test
    fun GameTestState.`examining an item in the window keeps it and costs no cast`() =
        runGameTest(RingAlchemyScript::class) {
            player.placeAt(CoordGrid(3222, 3218))
            player.clearAllInvs()
            player.setCurrentLevel("stat.magic", 99)
            player.inv[0] = InvObj(RING, 1)
            player.inv[1] = InvObj(LOOT, 1)

            pressItem(slot = 1, IfButtonOp.Op10)
            assertEquals(1, player.inv.count(LOOT))
            assertEquals(0, player.vars[CASTS])

            pressItem(slot = 1, IfButtonOp.Op1)
            assertEquals(0, player.inv.count(LOOT))
            assertEquals(1, player.vars[CASTS])
        }

    private fun GameTestScope.pressItem(slot: Int, op: IfButtonOp) {
        val items = ServerCacheManager.fromComponent("component.lumbridge_alchemy:items")
        player.withProtectedAccess {
            eventBus.publish(this, IfModalButton(items, slot, null, op))
        }
        advance()
    }

    private fun GameTestScope.useOnRing(slot: Int) {
        val ring = checkNotNull(ServerCacheManager.getItem(RING))
        val loot = checkNotNull(ServerCacheManager.getItem(LOOT))
        player.withProtectedAccess {
            eventBus.publish(this, HeldUDefaultEvents.Type(ring, 0, loot, slot))
        }
        player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
        advance()
    }

    private companion object {
        const val RING = "obj.lumbridge_ring_easy"
        const val LOOT = "obj.rune_dagger"
        const val CASTS = "varbit.lumbridge_free_alchs"
    }
}
