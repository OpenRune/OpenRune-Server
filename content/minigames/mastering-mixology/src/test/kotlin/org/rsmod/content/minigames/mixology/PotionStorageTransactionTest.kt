package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.VirtualStorageMutationListener
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.api.invtx.set
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PotionStorageTransactionTest : MixologyTransactionTestBase() {
    private lateinit var store: PotionStore
    private lateinit var agility: PotionStoreEntry
    private lateinit var guam: PotionStoreEntry

    @BeforeEach
    fun load() {
        store = PotionStore.load()
        agility = checkNotNull(store.find(id(AGILITY_4))).first
        guam = checkNotNull(store.find(id(GUAM_UNF))).first
    }

    private fun id(name: String): Int = name.asRSCM(RSCMType.OBJ)

    private fun Player.doses(potion: PotionStoreEntry): Int = storedDoses(potion)

    private fun Player.depositAll(name: String) {
        for (slot in inv.indices) {
            if (inv[slot]?.id == id(name)) storePotion(store, inv, slot, Int.MAX_VALUE)
        }
    }

    private fun Player.heldDoses(): Int =
        inv.count(AGILITY_4) * 4 + inv.count(AGILITY_3) * 3 + inv.count(AGILITY_2) * 2 +
            inv.count(AGILITY_1)

    private fun Player.setVials(value: Int) =
        VarPlayerIntMapSetter.set(this, PotionStore.VIALS, value)

    @Test
    fun `depositing potions stores every dose and one vial per potion`() {
        val player = newPlayer()
        for (slot in 0 until 3) player.inv.set(slot, InvObj(AGILITY_4, 1))
        player.inv.set(3, InvObj(AGILITY_2, 1))
        assertTrue(player.storePotion(store, player.inv, 0, Int.MAX_VALUE))
        assertTrue(player.storePotion(store, player.inv, 3, 1))
        assertEquals(0, player.heldDoses())
        assertEquals(14, player.doses(agility))
        assertEquals(4, player.storedVials())
        assertEquals(4, player.vialSize(agility))
    }

    @Test
    fun `potions in locked slots are neither stored nor lost`() {
        val player = newPlayer()
        for (slot in 0 until 4) player.inv.set(slot, InvObj(AGILITY_4, 1))
        val locked = setOf(0, 2)
        assertFalse(player.storePotion(store, player.inv, 0, 1, locked))
        assertTrue(player.storePotion(store, player.inv, 1, Int.MAX_VALUE, locked))
        assertEquals(
            listOf(InvObj(AGILITY_4, 1), null, InvObj(AGILITY_4, 1), null),
            player.inv.take(4),
        )
        assertEquals(8, player.doses(agility))
        assertEquals(2, player.storedVials())
    }

    @Test
    fun `noted potions are stored by count`() {
        val player = newPlayer()
        player.inv.set(0, InvObj("obj.cert_4dose1agility", 25))
        assertTrue(player.storePotion(store, player.inv, 0, 10))
        assertEquals(15, player.inv.count("obj.cert_4dose1agility"))
        assertEquals(40, player.doses(agility))
        assertEquals(10, player.storedVials())
    }

    @Test
    fun `a deposit that would overflow the doses is refused and keeps the potion`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, agility.doses, Int.MAX_VALUE - 3)
        player.inv.set(0, InvObj(AGILITY_4, 1))
        assertFalse(player.storePotion(store, player.inv, 0, 1))
        assertEquals(1, player.inv.count(AGILITY_4))
        assertEquals(Int.MAX_VALUE - 3, player.doses(agility))
        assertEquals(0, player.storedVials())
    }

    @Test
    fun `empty vials are stored as vials only`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(PotionStore.VIAL, 1))
        player.inv.set(1, InvObj(PotionStore.VIAL, 1))
        assertTrue(player.storePotion(store, player.inv, 0, Int.MAX_VALUE))
        assertEquals(0, player.inv.count(PotionStore.VIAL))
        assertEquals(2, player.storedVials())
    }

    @Test
    fun `items that are not storable are left for the bank`() {
        val player = newPlayer()
        player.inv.set(0, InvObj("obj.spade", 1))
        assertFalse(player.storePotion(store, player.inv, 0, 1))
        assertEquals(1, player.inv.count("obj.spade"))
    }

    @Test
    fun `withdrawing without vials takes nothing`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, agility.doses, 8)
        assertEquals(WithdrawResult.NoVials, player.withdrawPotion(store, agility, 2))
        assertEquals(8, player.doses(agility))
        assertEquals(0, player.heldDoses())
    }

    @Test
    fun `withdrawing decants to the vial size and finishes with a smaller potion`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(AGILITY_4, 1))
        player.inv.set(1, InvObj(AGILITY_3, 1))
        player.inv.set(2, InvObj(AGILITY_4, 1))
        player.depositAll(AGILITY_4)
        player.depositAll(AGILITY_3)
        assertEquals(11, player.doses(agility))
        assertEquals(WithdrawResult.Withdrawn, player.withdrawPotion(store, agility, Int.MAX_VALUE))
        assertEquals(2, player.inv.count(AGILITY_4))
        assertEquals(1, player.inv.count(AGILITY_3))
        assertEquals(0, player.doses(agility))
        assertEquals(0, player.storedVials())
    }

    @Test
    fun `withdrawing stops at the stored vials`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, agility.doses, 40)
        player.setVialSize(agility, 4)
        player.setVials(3)
        assertEquals(WithdrawResult.Withdrawn, player.withdrawPotion(store, agility, 10))
        assertEquals(3, player.inv.count(AGILITY_4))
        assertEquals(28, player.doses(agility))
        assertEquals(0, player.storedVials())
    }

    @Test
    fun `withdrawing with a full inventory takes nothing`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, agility.doses, 8)
        player.setVials(2)
        player.fillWith("obj.spade")
        assertEquals(WithdrawResult.NoSpace, player.withdrawPotion(store, agility, 2))
        assertEquals(8, player.doses(agility))
        assertEquals(2, player.storedVials())
    }

    @Test
    fun `withdrawing more than fits keeps every dose accounted for`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, agility.doses, 40)
        player.setVialSize(agility, 4)
        player.setVials(10)
        player.fillWith("obj.spade", from = 3)
        assertEquals(WithdrawResult.PartlyWithdrawn, player.withdrawPotion(store, agility, 10))
        assertEquals(3, player.inv.count(AGILITY_4))
        assertEquals(40, player.doses(agility) + player.heldDoses())
        assertEquals(7, player.storedVials())
    }

    @Test
    fun `unfinished potions round-trip one vial each`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(GUAM_UNF, 1))
        player.inv.set(1, InvObj(GUAM_UNF, 1))
        player.depositAll(GUAM_UNF)
        assertEquals(2, player.doses(guam))
        assertEquals(WithdrawResult.Withdrawn, player.withdrawPotion(store, guam, 5))
        assertEquals(2, player.inv.count(GUAM_UNF))
        assertEquals(0, player.doses(guam))
        assertEquals(0, player.storedVials())
    }

    @Test
    fun `a repeated withdraw after emptying the store does nothing`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(AGILITY_4, 1))
        player.depositAll(AGILITY_4)
        assertEquals(WithdrawResult.Withdrawn, player.withdrawPotion(store, agility, 1))
        assertEquals(WithdrawResult.NothingStored, player.withdrawPotion(store, agility, 1))
        assertEquals(1, player.inv.count(AGILITY_4))
    }

    @Test
    fun `vial size is clamped to the potion's doses`() {
        val player = newPlayer()
        player.setVialSize(agility, 9)
        assertEquals(4, player.vialSize(agility))
        player.setVialSize(guam, 3)
        assertEquals(1, player.vialSize(guam))
    }

    @Test
    fun `snapshot records stored potions as vial items`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(AGILITY_4, 1))
        player.inv.set(1, InvObj(AGILITY_2, 1))
        player.depositAll(AGILITY_4)
        player.depositAll(AGILITY_2)
        assertEquals(
            mapOf(id(AGILITY_4) to 1, id(AGILITY_2) to 1),
            store.snapshot(player),
        )
    }

    @Test
    fun `snapshot counts leftover empty vials once`() {
        val player = newPlayer()
        player.inv.set(0, InvObj(PotionStore.VIAL, 1))
        player.inv.set(1, InvObj(PotionStore.VIAL, 1))
        player.inv.set(2, InvObj(AGILITY_4, 1))
        player.depositAll(PotionStore.VIAL)
        player.depositAll(AGILITY_4)
        assertEquals(
            mapOf(id(AGILITY_4) to 1, store.vial to 2),
            store.snapshot(player),
        )
    }

    @Test
    fun `deposit and withdrawal emit one stored potion each`() {
        val player = newPlayer()
        player.characterId = 11
        val moves = ArrayList<Pair<Int, Int>>()
        val previous = VirtualStorageTracking.listener
        VirtualStorageTracking.listener =
            VirtualStorageMutationListener { _, _, itemId, delta, _ ->
                moves += itemId to delta
            }
        try {
            VirtualStorageTracking.register(store)
            VirtualStorageTracking.capture(player)
            player.inv.set(0, InvObj(AGILITY_4, 1))
            player.depositAll(AGILITY_4)
            assertEquals(listOf(id(AGILITY_4) to 1), moves.toList())
            moves.clear()
            assertEquals(WithdrawResult.Withdrawn, player.withdrawPotion(store, agility, 1))
            assertEquals(listOf(id(AGILITY_4) to -1), moves.toList())
        } finally {
            VirtualStorageTracking.listener = previous
            VirtualStorageTracking.forget(player.characterId)
        }
    }

    @Test
    fun `favourites toggle and hold at most eight`() {
        val player = newPlayer()
        player.clearUnsetFavourites()
        val potions = store.potions.take(9)
        potions.forEach { player.toggleFavourite(it) }
        val stored = PotionStore.FAVOURITES.map { player.vars[it] }
        assertEquals(potions.take(8).map { it.base }, stored)
        player.toggleFavourite(potions[0])
        assertEquals(PotionStore.NO_FAVOURITE, player.vars[PotionStore.FAVOURITES[0]])
    }

    private companion object {
        const val AGILITY_4 = "obj.4dose1agility"
        const val AGILITY_3 = "obj.3dose1agility"
        const val AGILITY_2 = "obj.2dose1agility"
        const val AGILITY_1 = "obj.1dose1agility"
        const val GUAM_UNF = "obj.guamvial"
    }
}
