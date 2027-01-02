package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ChuggingBarrelInvTransferTest : MixologyTransactionTestBase() {
    private lateinit var families: PotionFamilies
    private lateinit var agility: PotionFamily

    @BeforeEach
    fun load() {
        families = PotionFamilies.load()
        agility = checkNotNull(families.of(id(AGILITY_4))).family
    }

    private fun id(name: String): Int = name.asRSCM(RSCMType.OBJ)

    private fun holder(): Player =
        newPlayer().apply {
            invMap.set(ChuggingBarrel.INV, inventory(ChuggingBarrel.INV, ChuggingBarrel.SLOTS))
        }

    private fun Player.putInBarrel(slot: Int, doses: Int) {
        chuggingBarrel().set(slot, InvObj(checkNotNull(ServerCacheManager.getItem(agility.oneDose)), doses))
    }

    private fun Player.barrelDoses(): Int =
        chuggingBarrel().filterNotNull().filter { it.id == agility.oneDose }.sumOf { it.count }

    private fun Player.invDoses(): Int =
        (1..4).sumOf { dose ->
            val obj = id("obj.${dose}dose1agility")
            inv.objs.count { it?.id == obj } * dose
        }

    private fun Player.vials(): Int = inv.objs.count { it?.id == id(VIAL) }

    private fun Player.totalDoses(): Int = invDoses() + barrelDoses()

    @Test
    fun `storing every potion moves each dose and leaves a vial per potion`() {
        val player = holder()
        repeat(5) { player.inv.set(it, InvObj(AGILITY_4, 1))}
        player.inv.set(5, InvObj(AGILITY_3, 1))

        val moved = player.storeInBarrel(families, slot = 0, vials = Int.MAX_VALUE, keepVials = true)

        assertEquals(20, moved)
        assertEquals(20, player.barrelDoses())
        assertEquals(3, player.invDoses())
        assertEquals(5, player.vials())
        assertEquals(23, player.totalDoses())
    }

    @Test
    fun `storing with smashing leaves no vials behind`() {
        val player = holder()
        repeat(3) { player.inv.set(it, InvObj(AGILITY_4, 1))}

        assertEquals(12, player.storeInBarrel(families, 0, Int.MAX_VALUE, keepVials = false))
        assertEquals(0, player.vials())
        assertEquals(12, player.totalDoses())
        assertEquals(0, player.inv.objs.count { it != null })
    }

    @Test
    fun `storing stops at the barrel cap without losing the rest`() {
        val player = holder()
        player.putInBarrel(0, ChuggingBarrel.MAX_DOSES - 6)
        repeat(4) { player.inv.set(it, InvObj(AGILITY_4, 1))}
        val before = player.totalDoses()

        val moved = player.storeInBarrel(families, 0, Int.MAX_VALUE, keepVials = true)

        assertEquals(4, moved)
        assertEquals(ChuggingBarrel.MAX_DOSES - 2, player.barrelDoses())
        assertEquals(before, player.totalDoses())
        assertEquals(1, player.vials())
    }

    @Test
    fun `storing into a barrel with no free slot moves nothing`() {
        val player = holder()
        val barrel = player.chuggingBarrel()
        for (slot in barrel.indices) barrel.set(slot, InvObj("obj.4dose2restore", 1))
        player.inv.set(0, InvObj(AGILITY_4, 1))

        assertEquals(0, player.storeInBarrel(families, 0, Int.MAX_VALUE, keepVials = true))
        assertEquals(4, player.invDoses())
        assertEquals(0, player.vials())
    }

    @Test
    fun `filling from the inventory takes partial doses and keeps the remainder`() {
        val player = holder()
        player.inv.set(0, InvObj(AGILITY_4, 1))
        player.inv.set(1, InvObj(AGILITY_4, 1))
        val before = player.totalDoses()

        val moved = player.fillBarrelFromInv(families, agility, room = 6, keepVials = true)

        assertEquals(6, moved)
        assertEquals(6, player.barrelDoses())
        assertEquals(before, player.totalDoses())
        assertEquals(1, player.vials())
        assertEquals(1, player.inv.objs.count { it?.id == id(AGILITY_2) })
    }

    @Test
    fun `withdrawing everything into a nearly full inventory keeps the overflow in the barrel`() {
        val player = holder()
        player.putInBarrel(0, 20)
        player.fillWith("obj.spade", from = 2)
        player.inv.set(0, InvObj(AGILITY_2, 1))
        val before = player.totalDoses()

        val moved = player.withdrawFromBarrel(families, 0, Int.MAX_VALUE)

        assertEquals(6, moved)
        assertEquals(before, player.totalDoses())
        assertEquals(14, player.barrelDoses())
        assertEquals(2, player.inv.objs.count { it?.id == id(AGILITY_4) })
        assertEquals(26, player.inv.objs.count { it?.id == id("obj.spade") })
    }

    @Test
    fun `withdrawing into a full inventory changes nothing`() {
        val player = holder()
        player.putInBarrel(0, 8)
        player.fillWith("obj.spade")

        assertEquals(0, player.withdrawFromBarrel(families, 0, Int.MAX_VALUE))
        assertEquals(8, player.barrelDoses())
    }

    @Test
    fun `withdrawing a partial amount leaves an exact remainder`() {
        val player = holder()
        player.putInBarrel(0, 10)

        assertEquals(7, player.withdrawFromBarrel(families, 0, 7))
        assertEquals(3, player.barrelDoses())
        assertEquals(10, player.totalDoses())
    }

    private companion object {
        const val AGILITY_4 = "obj.4dose1agility"
        const val AGILITY_3 = "obj.3dose1agility"
        const val AGILITY_2 = "obj.2dose1agility"
        const val VIAL = "obj.vial_empty"
    }
}
