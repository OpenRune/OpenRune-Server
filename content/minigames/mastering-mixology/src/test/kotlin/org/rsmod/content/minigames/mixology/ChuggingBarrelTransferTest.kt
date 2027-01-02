package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.placeholder
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ChuggingBarrelTransferTest : MixologyTransactionTestBase() {
    private lateinit var families: PotionFamilies
    private lateinit var store: PotionStore
    private lateinit var agility: PotionFamily
    private lateinit var restore: PotionFamily

    @BeforeEach
    fun load() {
        families = PotionFamilies.load()
        store = PotionStore.load()
        agility = checkNotNull(families.of(id(AGILITY_4))).family
        restore = checkNotNull(families.of(id(RESTORE_4))).family
    }

    private fun id(name: String): Int = name.asRSCM(RSCMType.OBJ)

    private fun banker(capacity: Int = 800): Player =
        newPlayer().apply {
            invMap.set(ChuggingBarrel.INV, inventory(ChuggingBarrel.INV, ChuggingBarrel.SLOTS))
            invMap.set("inv.bank", inventory("inv.bank", 800))
            VarPlayerIntMapSetter.set(this, "varbit.bank_capacity", capacity)
            VarPlayerIntMapSetter.set(this, "varbit.auto_smash_vials", 0)
        }

    private fun Player.bank() = invMap.getOrPut("inv.bank")

    private fun Player.putInBank(name: String, count: Int) {
        val slot = bank().indexOfFirst { it == null }
        bank().set(slot, InvObj(name, count))
        VarPlayerIntMapSetter.set(this, "varbit.bank_tab_main", vars["varbit.bank_tab_main"] + 1)
    }

    private fun Player.putInBarrel(slot: Int, family: PotionFamily, doses: Int) {
        chuggingBarrel().set(slot, InvObj(checkNotNull(ServerCacheManager.getItem(family.oneDose)), doses))
    }

    private fun Player.barrelDoses(family: PotionFamily): Int =
        chuggingBarrel().filterNotNull().filter { it.id == family.oneDose }.sumOf { it.count }

    private fun Player.bankDoses(prefix: String): Int =
        (1..4).sumOf { dose ->
            val obj = id("obj.${dose}dose$prefix")
            bank().filterNotNull().filter { it.id == obj }.sumOf { it.count * dose }
        }

    @Test
    fun `depositing to the bank decants into full potions and keeps every dose`() {
        val player = banker()
        player.putInBarrel(0, agility, 11)
        assertEquals(11, player.depositFromBarrel(families, null, 0, Int.MAX_VALUE))
        assertEquals(0, player.barrelDoses(agility))
        assertEquals(11, player.bankDoses(AGILITY))
        assertEquals(2, player.bank().count(AGILITY_4))
        assertEquals(1, player.bank().count(AGILITY_3))
        assertEquals(2, player.vars["varbit.bank_tab_main"])
    }

    @Test
    fun `depositing stacks onto potions already in the bank`() {
        val player = banker()
        player.putInBank(AGILITY_4, 5)
        player.putInBarrel(0, agility, 8)
        assertEquals(8, player.depositFromBarrel(families, null, 0, 8))
        assertEquals(7, player.bank().count(AGILITY_4))
        assertEquals(1, player.vars["varbit.bank_tab_main"])
    }

    @Test
    fun `a full bank takes nothing and the barrel keeps its doses`() {
        val player = banker(capacity = 1)
        player.putInBank("obj.spade", 1)
        player.putInBarrel(0, agility, 10)
        assertEquals(0, player.depositFromBarrel(families, null, 0, 10))
        assertEquals(10, player.barrelDoses(agility))
        assertEquals(0, player.bankDoses(AGILITY))
    }

    @Test
    fun `depositing into the potion store adds the doses there`() {
        val player = banker()
        player.putInBarrel(0, agility, 30)
        assertEquals(12, player.depositFromBarrel(families, store, 0, 12))
        val entry = checkNotNull(store.find(id(AGILITY_4))).first
        assertEquals(12, player.storedDoses(entry))
        assertEquals(18, player.barrelDoses(agility))
    }

    @Test
    fun `filling from a bank stack takes only what fits and returns the rest`() {
        val player = banker()
        player.putInBank(AGILITY_4, 5)
        val result = player.fillBarrel(families, null, agility, 10)
        assertEquals(FillOutcome.Filled, result.outcome)
        assertEquals(10, result.moved)
        assertEquals(10, player.barrelDoses(agility))
        assertEquals(10, player.bankDoses(AGILITY))
        assertEquals(2, player.bank().count(VIAL))
    }

    @Test
    fun `emptying a bank stack leaves a placeholder when placeholders are on`() {
        val player = banker()
        VarPlayerIntMapSetter.set(player, "varbit.auto_smash_vials", 1)
        VarPlayerIntMapSetter.set(player, "varbit.bank_leaveplaceholders", 1)
        player.putInBank(AGILITY_4, 2)
        assertEquals(8, player.fillBarrel(families, null, agility, 8).moved)
        val left = checkNotNull(player.bank()[0])
        assertEquals(placeholder(checkNotNull(ServerCacheManager.getItem(id(AGILITY_4)))).id, left.id)
        assertEquals(0, player.bankDoses(AGILITY))
    }

    @Test
    fun `emptying a bank stack leaves the slot empty when placeholders are off`() {
        val player = banker()
        VarPlayerIntMapSetter.set(player, "varbit.auto_smash_vials", 1)
        VarPlayerIntMapSetter.set(player, "varbit.bank_leaveplaceholders", 0)
        player.putInBank(AGILITY_4, 2)
        assertEquals(8, player.fillBarrel(families, null, agility, 8).moved)
        assertNull(player.bank()[0])
    }

    @Test
    fun `filling stops at one hundred doses`() {
        val player = banker()
        player.putInBarrel(0, agility, 98)
        player.putInBank(AGILITY_4, 5)
        assertEquals(2, player.fillBarrel(families, null, agility, Int.MAX_VALUE).moved)
        assertEquals(100, player.barrelDoses(agility))
        assertEquals(18, player.bankDoses(AGILITY))
        assertEquals(FillOutcome.BarrelFull, player.fillBarrel(families, null, agility, 1).outcome)
    }

    @Test
    fun `filling with nothing stored changes nothing`() {
        val player = banker()
        assertEquals(FillOutcome.NoneStored, player.fillBarrel(families, null, agility, 4).outcome)
        assertEquals(0, player.barrelDoses(agility))
    }

    @Test
    fun `filling from the potion store takes doses from it`() {
        val player = banker()
        val entry = checkNotNull(store.find(id(AGILITY_4))).first
        VarPlayerIntMapSetter.set(player, entry.doses, 7)
        assertEquals(7, player.fillBarrel(families, store, agility, 20).moved)
        assertEquals(0, player.storedDoses(entry))
        assertEquals(7, player.barrelDoses(agility))
    }

    @Test
    fun `saving and loading a loadout swaps the barrel's potions`() {
        val player = banker()
        player.putInBarrel(0, agility, 8)
        player.saveLoadout(0)
        assertEquals(LoadoutSlot(agility.oneDose, 8), player.loadoutSlot(0, 0))

        player.chuggingBarrel().set(0, null)
        player.putInBarrel(1, restore, 20)
        player.putInBank(AGILITY_4, 3)
        val short = player.loadLoadout(families, null, 0)
        assertNotNull(short)
        assertEquals(emptyList<PotionFamily>(), short)
        assertEquals(agility.oneDose, player.chuggingBarrel()[0]?.id)
        assertEquals(8, player.barrelDoses(agility))
        assertEquals(0, player.barrelDoses(restore))
        assertEquals(20, player.bankDoses(RESTORE))
        assertEquals(4, player.bankDoses(AGILITY))
    }

    @Test
    fun `loading reports potions it could not fill`() {
        val player = banker()
        player.setLoadoutSlot(1, 0, agility.oneDose, 100)
        player.putInBank(AGILITY_4, 2)
        val short = player.loadLoadout(families, null, 1)
        assertEquals(listOf(agility), short)
        assertEquals(8, player.barrelDoses(agility))
    }

    @Test
    fun `loading with no bank room keeps the barrel as it was`() {
        val player = banker(capacity = 1)
        player.putInBank("obj.spade", 1)
        player.putInBarrel(0, restore, 20)
        player.setLoadoutSlot(2, 0, agility.oneDose, 4)
        assertNull(player.loadLoadout(families, null, 2))
        assertEquals(20, player.barrelDoses(restore))
    }

    @Test
    fun `a loadout holds each potion in one slot and stores a full cap as zero`() {
        val player = banker()
        player.clearUnsetLoadoutPotions()
        player.setLoadoutSlot(3, 0, agility.oneDose, 100)
        player.setLoadoutSlot(3, 2, agility.oneDose, 40)
        assertEquals(BarrelLoadouts.NO_POTION, player.loadoutSlot(3, 0).potion)
        assertEquals(LoadoutSlot(agility.oneDose, 40), player.loadoutSlot(3, 2))
        player.setLoadoutSlot(3, 1, restore.oneDose, 250)
        assertEquals(0, player.vars[BarrelLoadouts.CAPS[3][1]])
        assertEquals(100, player.loadoutSlot(3, 1).cap)
        player.swapLoadoutSlots(3, 1, 2)
        assertEquals(agility.oneDose, player.loadoutSlot(3, 1).potion)
    }

    private companion object {
        const val AGILITY = "1agility"
        const val AGILITY_4 = "obj.4dose1agility"
        const val AGILITY_3 = "obj.3dose1agility"
        const val RESTORE = "2restore"
        const val RESTORE_4 = "obj.4dose2restore"
        const val VIAL = "obj.vial_empty"
    }
}
