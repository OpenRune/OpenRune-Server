package org.rsmod.content.travel.eagles

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.LocUDefaultEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class EyrieVineScriptTest {
    @Test
    fun GameTestState.`staking the vine takes exactly one stick however often it is clicked`() =
        runGameTest(EyrieVineScript::class) {
            prepare()
            player.inv[3] = InvObj(STICK)
            player.inv[7] = InvObj(STICK)
            stake(STICK, slot = 3)
            assertEquals(EyrieVineScript.STAKED, player.vars[EyrieVineScript.VINE])
            assertEquals(null, player.inv[3])
            stake(STICK, slot = 7)
            assertEquals(InvObj(STICK), player.inv[7])
        }

    @Test
    fun GameTestState.`a stick that is gone and an unsuitable item leave the vine alone`() =
        runGameTest(EyrieVineScript::class) {
            prepare()
            player.inv[3] = InvObj(STICK)
            stake(STICK, slot = 5)
            assertEquals(InvObj(STICK), player.inv[3])
            player.inv[5] = InvObj(ROPE)
            stake(ROPE, slot = 5)
            assertEquals(InvObj(ROPE), player.inv[5])
            assertEquals(0, player.vars[EyrieVineScript.VINE])
        }

    private fun GameTestScope.prepare() {
        allocZoneCollision(START)
        player.teleport(START)
        player.clearInv()
        player.setVarBit(EyrieVineScript.VINE, 0)
    }

    private fun GameTestScope.stake(obj: String, slot: Int) {
        val type = checkNotNull(ServerCacheManager.getObject(EyrieVineScript.PATCH))
        val patch = placeMapLoc(PATCH, type)
        val item = checkNotNull(ServerCacheManager.getItem(obj))
        player.clearPendingAction()
        player.withProtectedAccess {
            eventBus.publish(this, LocUDefaultEvents.OpType(patch, patch, type, item, slot))
        }
        advance(ticks = 3)
    }

    private companion object {
        const val STICK = "obj.hunting_teasing_stick"
        const val ROPE = "obj.rope"
        val START = CoordGrid(2514, 2927, 0)
        val PATCH = CoordGrid(2512, 2927, 0)
    }
}
