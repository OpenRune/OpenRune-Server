package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GiantsoulAmuletExchangeTest {
    private val exchange = GiantsoulAmuletExchange(UNCHARGED, CHARGED, NOTED_BIG_BONES)

    @Test
    fun `single exchange removes the amulet and gives thirty noted bones`() {
        val inv = inventory(InvObj(UNCHARGED))

        assertTrue(exchange.exchange(inv, 1))
        assertEquals(0, exchange.count(inv))
        assertEquals(id(NOTED_BIG_BONES), inv[0]?.id)
        assertEquals(30, inv[0]?.count)
    }

    @Test
    fun `exchange accepts both amulet variants`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(CHARGED), InvObj(UNCHARGED))

        assertEquals(3, exchange.count(inv))
        assertTrue(exchange.exchange(inv, 2))
        assertEquals(1, exchange.count(inv))
        assertEquals(60, inv.count(NOTED_BIG_BONES))
    }

    @Test
    fun `exchange clamps the requested amount to owned amulets`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(CHARGED))

        assertTrue(exchange.exchange(inv, 99))
        assertEquals(0, exchange.count(inv))
        assertEquals(60, inv.count(NOTED_BIG_BONES))
    }

    @Test
    fun `existing noted bone stack receives the exchange in a full inventory`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(NOTED_BIG_BONES, 100))
        for (slot in 2 until inv.size) {
            inv[slot] = InvObj("obj.coins", 1_000)
        }

        assertTrue(exchange.exchange(inv, 1))
        assertEquals(130, inv[1]?.count)
        assertEquals(0, inv.count(UNCHARGED))
        assertEquals(26, inv.filterNotNull().count { it.id == id("obj.coins") })
    }

    @Test
    fun `a full inventory still gets noted bones in the freed amulet slot`() {
        val inv = inventory()
        for (slot in 0 until inv.size) {
            inv[slot] = InvObj(UNCHARGED)
        }

        assertTrue(exchange.exchange(inv, 2))
        assertEquals(26, exchange.count(inv))
        assertEquals(60, inv.count(NOTED_BIG_BONES))
        assertEquals(1, inv.filterNotNull().count { it.id == id(NOTED_BIG_BONES) })
    }

    @Test
    fun `a noted bone stack that would overflow leaves everything unchanged`() {
        val held = Int.MAX_VALUE - 10
        val inv = inventory(InvObj(UNCHARGED), InvObj(NOTED_BIG_BONES, held))

        assertFalse(exchange.exchange(inv, 1))
        assertEquals(id(UNCHARGED), inv[0]?.id)
        assertEquals(held, inv[1]?.count)
        assertEquals(1, exchange.count(inv))
    }

    @Test
    fun `zero or missing requests change nothing`() {
        val inv = inventory(InvObj(UNCHARGED))

        assertFalse(exchange.exchange(inv, 0))
        assertEquals(id(UNCHARGED), inv[0]?.id)
        assertFalse(exchange.exchange(inv, -5))
        assertEquals(id(UNCHARGED), inv[0]?.id)

        val empty = inventory()
        assertFalse(exchange.exchange(empty, 1))
        assertTrue(empty.filterNotNull().isEmpty())
    }

    @Test
    fun `exchanged count and resulting stack stay balanced`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(CHARGED), InvObj(UNCHARGED), InvObj(CHARGED))
        val before = exchange.count(inv)

        assertTrue(exchange.exchange(inv, 3))

        val remaining = exchange.count(inv)
        val bones = inv.count(NOTED_BIG_BONES)
        assertEquals(before - 3, remaining)
        assertEquals(90, bones)
        assertEquals(1, inv.count(UNCHARGED) + inv.count(CHARGED))
        assertEquals(1, remaining)
    }

    private fun id(name: String): Int = name.asRSCM(RSCMType.OBJ)

    private fun inventory(vararg objs: InvObj?): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
        val inv = Inventory(type, arrayOfNulls(28))
        objs.forEachIndexed { slot, obj -> inv[slot] = obj }
        return inv
    }

    private companion object {
        const val CHARGED = GiantsoulAmuletRefs.CHARGED
        const val UNCHARGED = GiantsoulAmuletRefs.UNCHARGED
        const val NOTED_BIG_BONES = GiantsoulAmuletRefs.NOTED_BIG_BONES

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
