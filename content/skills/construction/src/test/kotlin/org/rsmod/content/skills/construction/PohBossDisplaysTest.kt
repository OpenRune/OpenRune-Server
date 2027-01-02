package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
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

@Isolated
class PohBossDisplaysTest {
    private val player = Player()
    private val backpack = Inventory("inv.inv", BACKPACK_SIZE).also { it.owner = player }
    private val vorkath = PohBossDisplays.all.single { it.jarGameval == JAR }

    @Test
    fun `a jar of an undefeated boss stays in the backpack`() {
        backpack.set(0, InvObj(JAR))

        assertFalse(PohBossDisplays.storeJar(player, backpack, vorkath))
        assertEquals(1, backpack.count(JAR))
        assertFalse(PohBossDisplays.isStored(player, vorkath))
    }

    @Test
    fun `a jar cannot be stored without holding it or twice`() {
        defeatVorkath()
        assertFalse(PohBossDisplays.storeJar(player, backpack, vorkath))
        assertFalse(PohBossDisplays.isStored(player, vorkath))

        backpack.set(0, InvObj(JAR))
        backpack.set(1, InvObj(JAR))
        assertTrue(PohBossDisplays.storeJar(player, backpack, vorkath))
        assertFalse(PohBossDisplays.storeJar(player, backpack, vorkath))
        assertEquals(1, backpack.count(JAR))
    }

    @Test
    fun `a jar stays in the display while the backpack is full`() {
        defeatVorkath()
        backpack.set(0, InvObj(JAR))
        assertTrue(PohBossDisplays.storeJar(player, backpack, vorkath))
        for (slot in backpack.indices) backpack.set(slot, InvObj(FILLER))

        assertFalse(PohBossDisplays.takeJar(player, backpack, vorkath))
        assertEquals(BACKPACK_SIZE, backpack.count(FILLER))
        assertTrue(PohBossDisplays.isStored(player, vorkath))

        backpack.set(0, null)
        assertTrue(PohBossDisplays.takeJar(player, backpack, vorkath))
        assertFalse(PohBossDisplays.takeJar(player, backpack, vorkath))
        assertEquals(1, backpack.count(JAR))
    }

    private fun defeatVorkath() {
        player.vars.backing.put(vorkath.kills, 1)
    }

    private companion object {
        const val BACKPACK_SIZE = 28
        const val JAR = "obj.jar_of_decay"
        const val FILLER = "obj.beer"

        @JvmStatic
        @BeforeAll
        fun installTransactions() {
            ServerCacheManager.init(240).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
