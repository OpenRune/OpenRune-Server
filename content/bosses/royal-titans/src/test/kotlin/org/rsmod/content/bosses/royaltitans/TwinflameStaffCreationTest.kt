package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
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
class TwinflameStaffCreationTest {
    @Test
    fun `creating a staff consumes one of each ingredient`() {
        val unrelated = InvObj("obj.coins", 123_456)
        val inv =
            inventory(
                InvObj(BATTLESTAFF),
                InvObj(FIRE_CROWN),
                unrelated,
                InvObj(ICE_CROWN),
            )

        assertTrue(creation().canCreate(inv))
        assertTrue(creation().create(inv))

        assertEquals(InvObj(STAFF), inv[0])
        assertNull(inv[1])
        assertEquals(unrelated, inv[2])
        assertNull(inv[3])
    }

    @Test
    fun `a missing ingredient leaves the inventory untouched`() {
        val inv =
            inventory(InvObj(BATTLESTAFF), InvObj(FIRE_CROWN), InvObj("obj.coins", 50))

        assertFalse(creation().canCreate(inv))
        assertFalse(creation().create(inv))

        assertEquals(InvObj(BATTLESTAFF), inv[0])
        assertEquals(InvObj(FIRE_CROWN), inv[1])
        assertEquals(InvObj("obj.coins", 50), inv[2])
    }

    @Test
    fun `duplicate ingredients preserve the extras`() {
        val inv =
            inventory(
                InvObj(BATTLESTAFF, 2),
                InvObj(FIRE_CROWN, 2),
                InvObj(ICE_CROWN, 2),
            )

        assertTrue(creation().create(inv))

        assertEquals(1, inv[0]?.count)
        assertEquals(InvObj(BATTLESTAFF), inv[0])
        assertEquals(InvObj(FIRE_CROWN), inv[1])
        assertEquals(InvObj(ICE_CROWN), inv[2])
        assertEquals(InvObj(STAFF), inv[3])
    }

    @Test
    fun `a full inventory can create the staff when consuming frees a slot`() {
        val inv = fullInventory()
        inv[0] = InvObj(BATTLESTAFF)
        inv[1] = InvObj(FIRE_CROWN)
        inv[27] = InvObj(ICE_CROWN)
        val unrelatedBefore = (2 until 27).map { inv[it] }

        assertTrue(creation().create(inv))

        assertEquals(InvObj(STAFF), inv[0])
        assertNull(inv[1])
        assertNull(inv[27])
        assertEquals(unrelatedBefore, (2 until 27).map { inv[it] })
    }

    @Test
    fun `a full inventory fails without changes when no slot is freed`() {
        val inv = fullInventory()
        inv[0] = InvObj(BATTLESTAFF, 2)
        inv[1] = InvObj(FIRE_CROWN, 2)
        inv[2] = InvObj(ICE_CROWN, 2)
        val before = (0 until inv.size).map { inv[it] }

        assertFalse(creation().canCreate(inv))
        assertFalse(creation().create(inv))

        assertEquals(before, (0 until inv.size).map { inv[it] })
    }

    @Test
    fun `an unrelated item with the same slots is not mistaken for an ingredient`() {
        val inv =
            inventory(
                InvObj("obj.fire_battlestaff"),
                InvObj(FIRE_CROWN),
                InvObj(ICE_CROWN),
            )

        assertFalse(creation().create(inv))
        assertEquals(id("obj.fire_battlestaff"), inv[0]?.id)
        assertEquals(id(FIRE_CROWN), inv[1]?.id)
        assertEquals(id(ICE_CROWN), inv[2]?.id)
    }

    private fun creation() = TwinflameStaffCreation()

    private fun id(name: String): Int = name.asRSCM(RSCMType.OBJ)

    private fun inventory(vararg objs: InvObj?): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
        val inv = Inventory(type, arrayOfNulls(28))
        objs.forEachIndexed { slot, obj -> inv[slot] = obj }
        return inv
    }

    private fun fullInventory(): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
        val inv = Inventory(type, arrayOfNulls(28))
        for (slot in 0 until inv.size) {
            inv[slot] = InvObj("obj.coins", 10 + slot)
        }
        return inv
    }

    private companion object {
        const val STAFF = TwinflameStaffRefs.STAFF
        const val BATTLESTAFF = TwinflameStaffRefs.BATTLESTAFF
        const val FIRE_CROWN = TwinflameStaffRefs.FIRE_CROWN
        const val ICE_CROWN = TwinflameStaffRefs.ICE_CROWN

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
