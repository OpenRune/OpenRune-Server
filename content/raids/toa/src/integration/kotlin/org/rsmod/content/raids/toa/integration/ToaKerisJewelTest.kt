package org.rsmod.content.raids.toa.integration

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.raids.toa.raid.ToaKerisJewelScript
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ToaKerisJewelTest {
    @Test
    fun GameTestState.`attaching and dismantling trade the same three items`() =
        runGameTest(ToaKerisJewelScript::class) {
            player.clearAllInvs()
            player.inv.set(3, InvObj(PARTISAN))
            player.inv.set(5, InvObj(JEWEL))

            repeat(2) { attach(5) }
            assertCarried(3 to WITH_JEWEL)

            repeat(2) { dismantle(3) }
            assertCarried(0 to JEWEL, 3 to PARTISAN)

            repeat(2) { useJewelOnPartisan(jewelSlot = 0, partisanSlot = 3) }
            assertCarried(3 to WITH_JEWEL)
        }

    @Test
    fun GameTestState.`a full inventory keeps the jewel attached`() =
        runGameTest(ToaKerisJewelScript::class) {
            player.clearAllInvs()
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bronze_dagger"))
            player.inv.set(3, InvObj(WITH_JEWEL))

            dismantle(3)

            assertEquals(1, player.inv.count(WITH_JEWEL))
            assertEquals(0, player.inv.count(PARTISAN))
            assertEquals(0, player.inv.count(JEWEL))
        }

    @Test
    fun GameTestState.`a wielded partisan takes a jewel from level 80 attack`() =
        runGameTest(ToaKerisJewelScript::class) {
            player.clearAllInvs()
            player.worn.set(Wearpos.RightHand.slot, InvObj(PARTISAN))
            player.inv.set(0, InvObj(JEWEL))

            player.setBaseLevel("stat.attack", 79)
            attach(0)
            assertCarried(0 to JEWEL)
            assertEquals(1, player.worn.count(PARTISAN))

            player.setBaseLevel("stat.attack", 80)
            attach(0)
            assertTrue(player.inv.isEmpty())
            assertEquals(1, player.worn.count(WITH_JEWEL))
            assertEquals(0, player.worn.count(PARTISAN))
        }

    private fun GameTestScope.assertCarried(vararg expected: Pair<Int, String>) {
        val carried = player.inv.indices.mapNotNull { i -> player.inv[i]?.let { i to it } }
        assertEquals(expected.map { (slot, obj) -> slot to InvObj(obj) }, carried)
    }

    private fun GameTestScope.attach(slot: Int) {
        val obj = player.inv[slot] ?: return
        val event = HeldObjEvents.Op1(slot, obj, type(JEWEL), player.inv)
        player.withProtectedAccess { check(eventBus.publish(this, event)) }
    }

    private fun GameTestScope.dismantle(slot: Int) {
        val event = HeldObjEvents.Op3(slot, InvObj(WITH_JEWEL), type(WITH_JEWEL), player.inv)
        player.withProtectedAccess { check(eventBus.publish(this, event)) }
    }

    private fun GameTestScope.useJewelOnPartisan(jewelSlot: Int, partisanSlot: Int) {
        val event = HeldUEvents.Type(type(JEWEL), jewelSlot, type(PARTISAN), partisanSlot)
        player.withProtectedAccess {
            if (!eventBus.publish(this, event)) {
                val swapped = HeldUEvents.Type(event.second, partisanSlot, event.first, jewelSlot)
                check(eventBus.publish(this, swapped))
            }
        }
    }

    private fun type(obj: String) = checkNotNull(ServerCacheManager.getItem(obj))

    private companion object {
        const val PARTISAN = "obj.keris_partisan"
        const val JEWEL = "obj.eye_of_the_corruptor"
        const val WITH_JEWEL = "obj.keris_partisan_corruption"
    }
}
