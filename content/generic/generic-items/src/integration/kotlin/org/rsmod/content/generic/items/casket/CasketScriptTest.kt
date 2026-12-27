package org.rsmod.content.generic.items.casket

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
class CasketScriptTest {
    @Test
    fun GameTestState.`each opening uses up one casket and gives one reward`() =
        runInjectedGameTest(
            LootDelivery::class,
            LootModule,
            InvTransactionsScript::class,
            CasketScript::class,
        ) {
            repeat(OPENINGS) {
                player.clearInv()
                player.inv[0] = InvObj(CASKET)
                player.inv[1] = InvObj(CASKET)
                val casket = checkNotNull(player.inv[0])
                val open = HeldObjEvents.Op1(0, casket, getInvObj(casket), player.inv)
                player.withProtectedAccess { check(eventBus.publish(this, open)) }
                advance(1)
                assertEquals(1, player.inv.count(CASKET))
                val gained = player.inv.filterNotNull { it.id != casket.id }
                assertTrue(gained.size == 1) { "$gained" }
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
        const val CASKET = "obj.casket"
        const val OPENINGS = 50
    }
}
