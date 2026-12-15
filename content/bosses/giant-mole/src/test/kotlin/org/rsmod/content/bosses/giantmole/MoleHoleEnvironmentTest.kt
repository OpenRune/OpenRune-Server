package org.rsmod.content.bosses.giantmole

import dev.openrune.types.InvStackType
import dev.openrune.types.InventoryServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.rsmod.events.EventBus
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

class MoleHoleEnvironmentTest {
    @Test
    fun `warning advances to swarm and both stages clear their own timer`() {
        val environment = MoleHoleEnvironment(EventBus())
        environment.startup()
        val player = player()

        player.softTimer(GIANT_MOLE_INSECT_WARNING_TIMER, 16)
        environment.onWarningTimer(player)
        val clock = player.currentMapClock
        assertEquals(0, player.softTimerMap.remainingCycles(GIANT_MOLE_INSECT_WARNING_TIMER, clock))
        assertEquals(14, player.softTimerMap.remainingCycles(GIANT_MOLE_INSECT_SWARM_TIMER, clock))

        environment.onSwarmTimer(player)
        assertEquals(0, player.softTimerMap.remainingCycles(GIANT_MOLE_INSECT_WARNING_TIMER, clock))
        assertEquals(0, player.softTimerMap.remainingCycles(GIANT_MOLE_INSECT_SWARM_TIMER, clock))
        assertEquals(1, player.softTimerMap.remainingCycles(GIANT_MOLE_INSECT_DAMAGE_TIMER, clock))
    }

    private fun player(): Player =
        Player().apply {
            coords = GIANT_MOLE_ENTRY
            client = SilentClient()
            inv = emptyInventory()
            worn = emptyInventory()
        }

    private fun emptyInventory(): Inventory =
        Inventory(InventoryServerType(size = 28, stack = InvStackType.Normal), arrayOfNulls(28))

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            GiantMoleTestCache.load()
        }
    }
}
