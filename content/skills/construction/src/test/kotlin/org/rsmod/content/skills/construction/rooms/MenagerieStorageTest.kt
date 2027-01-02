package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.content.other.pets.PetForm
import org.rsmod.content.other.pets.PetHouse
import org.rsmod.content.other.pets.Pets
import org.rsmod.content.other.pets.ownsPet
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class MenagerieStorageTest {
    private val player = Player().also { it.inv = Inventory("inv.inv", 28).apply { owner = it } }

    @Test
    fun `an insurable pet moves in and out as exactly one, in the form it had`() {
        val form = formOf("obj.phoenixpet_white")
        player.inv.set(3, InvObj(form.obj))

        assertTrue(PetHouse.store(player, form))
        assertFalse(PetHouse.store(player, form))
        assertEquals(listOf(0, 1), counts(form))

        assertTrue(PetHouse.take(player, form))
        assertFalse(PetHouse.take(player, form))
        assertEquals(listOf(1, 0), counts(form))
    }

    @Test
    fun `a second form of a pet that already lives there stays in the backpack`() {
        val first = formOf("obj.phoenixpet")
        val second = formOf("obj.phoenixpet_white")
        player.inv.set(0, InvObj(first.obj))
        player.inv.set(1, InvObj(second.obj))

        assertTrue(PetHouse.store(player, first))
        assertFalse(PetHouse.store(player, second))

        assertEquals(listOf(0, 1), counts(first))
        assertEquals(listOf(1, 0), counts(second))
    }

    @Test
    fun `a full backpack leaves every kind of pet in the pet house`() {
        val pets = listOf(formOf("obj.abyssalsire_pet"), formOf(CAT))
        for ((slot, pet) in pets.withIndex()) {
            player.inv.set(slot, InvObj(pet.obj))
            assertTrue(PetHouse.store(player, pet))
        }
        for (slot in player.inv.indices) player.inv.set(slot, InvObj(FILLER))

        for (pet in pets) {
            assertFalse(PetHouse.take(player, pet))
            assertEquals(listOf(0, 1), counts(pet))
        }
    }

    @Test
    fun `a cat stays in the backpack when there is no slot left for it`() {
        val others = PetHouse.inventory(player)
        for (slot in others.indices) others.set(slot, InvObj(CAT))
        player.inv.set(0, InvObj(CAT))

        assertFalse(PetHouse.store(player, formOf(CAT)))

        assertEquals(1, player.inv.count(CAT))
        assertEquals(others.size, others.count(CAT))
    }

    @Test
    fun `a pet in the pet house still counts as owned, so it can't be reclaimed on top`() {
        val form = formOf("obj.abyssalsire_pet")
        val pet = checkNotNull(Pets.forObj(form.objId)).first
        player.inv.set(0, InvObj(form.obj))

        PetHouse.store(player, form)

        assertTrue(player.ownsPet(pet))
    }

    private fun counts(form: PetForm) =
        listOf(player.inv.count(form.obj), PetHouse.stored(player).count { it === form })

    private fun formOf(obj: String): PetForm = checkNotNull(PetHouse.formOf(InvObj(obj).id))

    private companion object {
        const val FILLER = "obj.beer"
        const val CAT = "obj.growncatobject"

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
