package org.rsmod.content.minigames.gotr

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getInvObj

@Execution(ExecutionMode.SAME_THREAD)
class IntricatePouchTest {
    @Test
    fun GameTestState.`each opening uses up one pouch and gives one reward`() =
        runInjectedGameTest(
            LootDelivery::class,
            LootModule,
            InvTransactionsScript::class,
            IntricatePouch::class,
        ) {
            repeat(OPENINGS) {
                player.clearInv()
                player.inv[0] = InvObj(POUCH)
                player.inv[1] = InvObj(POUCH)
                val pouch = checkNotNull(player.inv[0])
                val open = HeldObjEvents.Op1(0, pouch, getInvObj(pouch), player.inv)
                player.withProtectedAccess { check(eventBus.publish(this, open)) }
                advance(1)
                assertEquals(1, player.inv.count(POUCH))
                val gained = player.inv.filterNotNull { it.id != pouch.id }
                assertTrue(gained.size in 1..2) { "$gained" }
                player.ifClose()
                advance(1)
            }
        }

    private object LootModule : AbstractModule() {
        override fun configure() {
            install(PlayerItemStorageModule())
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }

    private companion object {
        const val POUCH = "obj.gotr_intricate_pouch"
        const val OPENINGS = 50
    }
}
