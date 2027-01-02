package org.rsmod.content.skills.thieving

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ThievingGloveRepairTest {
    @Test
    fun `a repair takes one fur and one thread`() {
        val player = player(InvObj(FUR, 2), InvObj(THREAD, 3), InvObj(NEEDLE, 1))
        assertTrue(player.takeGloveRepairMaterials(player.inv))
        assertEquals(1, player.inv.count(FUR))
        assertEquals(2, player.inv.count(THREAD))
        assertEquals(1, player.inv.count(NEEDLE))
    }

    @Test
    fun `a repair without thread takes nothing`() {
        val player = player(InvObj(FUR, 1), InvObj(NEEDLE, 1))
        assertFalse(player.takeGloveRepairMaterials(player.inv))
        assertEquals(1, player.inv.count(FUR))
        assertEquals(1, player.inv.count(NEEDLE))
    }

    @Test
    fun `a repair without fur takes nothing`() {
        val player = player(InvObj(THREAD, 1))
        assertFalse(player.takeGloveRepairMaterials(player.inv))
        assertEquals(1, player.inv.count(THREAD))
    }

    private fun player(vararg objs: InvObj): Player =
        Player().apply {
            val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
            inv = Inventory(type, arrayOfNulls(28))
            objs.forEachIndexed { slot, obj -> inv.set(slot, obj)}
        }

    companion object {
        private const val FUR = ThievingEquipment.DARK_KEBBIT_FUR
        private const val THREAD = ThievingEquipment.THREAD
        private const val NEEDLE = "obj.needle"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(241).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
