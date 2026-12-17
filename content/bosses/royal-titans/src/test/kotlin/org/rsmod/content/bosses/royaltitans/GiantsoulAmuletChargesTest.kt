package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.utils.bits.withBits

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GiantsoulAmuletChargesTest {
    @Test
    fun `charging an uncharged amulet consumes one bone and one law rune`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(BIG_BONES), InvObj(LAW_RUNE, 1))

        val result = charges().add(inv, 0, 1)

        assertEquals(ChargeResult.Charged(added = 1, total = 1), result)
        assertEquals(id(CHARGED), inv[0]?.id)
        assertEquals(1, charges().charges(inv[0]))
        assertNull(inv[1])
        assertNull(inv[2])
        assertEquals(0, inv.count(BIG_BONES))
        assertEquals(0, inv.count(LAW_RUNE))
    }

    @Test
    fun `noted big bones charge the amulet`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(NOTED_BIG_BONES, 5), InvObj(LAW_RUNE, 3))

        assertEquals(3, charges().maxAdd(inv, 0))
        assertEquals(ChargeResult.Charged(added = 3, total = 3), charges().add(inv, 0, 3))
        assertEquals(3, charges().charges(inv[0]))
        assertEquals(2, inv[1]?.count)
        assertNull(inv[2])
    }

    @Test
    fun `charging stops at the cap and leaves extra materials`() {
        val inv =
            inventory(
                charged(15_999),
                InvObj(BIG_BONES, 5),
                InvObj(LAW_RUNE, 5),
            )

        assertEquals(ChargeResult.Charged(added = 1, total = 16_000), charges().add(inv, 0, 5))
        assertEquals(16_000, charges().charges(inv[0]))
        assertEquals(4, inv.count(BIG_BONES))
        assertEquals(4, inv.count(LAW_RUNE))
    }

    @Test
    fun `a full amulet consumes nothing`() {
        val inv = inventory(charged(16_000), InvObj(BIG_BONES, 5), InvObj(LAW_RUNE, 5))

        assertEquals(0, charges().maxAdd(inv, 0))
        assertEquals(ChargeResult.Full, charges().add(inv, 0, 1))
        assertEquals(16_000, charges().charges(inv[0]))
        assertEquals(5, inv.count(BIG_BONES))
        assertEquals(5, inv.count(LAW_RUNE))
    }

    @Test
    fun `missing materials consumes nothing`() {
        val inv = inventory(InvObj(UNCHARGED), InvObj(BIG_BONES, 3))

        assertEquals(0, charges().maxAdd(inv, 0))
        assertEquals(ChargeResult.NoMaterials, charges().add(inv, 0, 1))
        assertEquals(id(UNCHARGED), inv[0]?.id)
        assertEquals(3, inv.count(BIG_BONES))
    }

    @Test
    fun `a vanished amulet consumes no materials`() {
        val inv = inventory(null, InvObj(BIG_BONES, 3), InvObj(LAW_RUNE, 3))

        assertEquals(ChargeResult.Missing, charges().add(inv, 0, 1))
        assertEquals(3, inv.count(BIG_BONES))
        assertEquals(3, inv.count(LAW_RUNE))
    }

    @Test
    fun `charging preserves unrelated item vars`() {
        val otherBits = 1 shl 20
        val inv =
            inventory(
                InvObj(UNCHARGED, vars = otherBits),
                InvObj(BIG_BONES),
                InvObj(LAW_RUNE),
            )

        assertEquals(ChargeResult.Charged(1, 1), charges().add(inv, 0, 1))
        assertEquals(otherBits, inv[0]?.vars?.and(otherBits) ?: 0)
        assertEquals(1, charges().charges(inv[0]))
    }

    @Test
    fun `spending charges returns the uncharged amulet on the last charge`() {
        val inv = inventory(charged(2))

        assertEquals(1, charges().spend(inv, 0))
        assertEquals(1, charges().charges(inv[0]))
        assertEquals(0, charges().spend(inv, 0))
        assertEquals(id(UNCHARGED), inv[0]?.id)
        assertEquals(0, charges().charges(inv[0]))
        assertNull(charges().spend(inv, 0))
    }

    @Test
    fun `spending cannot touch an uncharged or missing amulet`() {
        val uncharged = inventory(InvObj(UNCHARGED))
        assertNull(charges().spend(uncharged, 0))
        assertEquals(InvObj(UNCHARGED), uncharged[0])

        val missing = inventory(null)
        assertNull(charges().spend(missing, 0))
    }

    private fun charges() =
        GiantsoulAmuletCharges(
            chargedName = CHARGED,
            unchargedName = UNCHARGED,
            bits = bits(),
            max = GiantsoulAmuletRefs.MAX_CHARGES,
        )

    private fun charged(count: Int) = InvObj(CHARGED, 1, 0.withBits(bits(), count))

    private fun bits(): IntRange =
        checkNotNull(
                ServerCacheManager.getVarObj(
                    GiantsoulAmuletRefs.CHARGE_VAROBJ.asRSCM(RSCMType.VAROBJ)
                )
            )
            .bits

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
        const val BIG_BONES = GiantsoulAmuletRefs.BIG_BONES
        const val NOTED_BIG_BONES = GiantsoulAmuletRefs.NOTED_BIG_BONES
        const val LAW_RUNE = GiantsoulAmuletRefs.LAW_RUNE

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
