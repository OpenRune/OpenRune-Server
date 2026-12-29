package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Isolated
class MenagerieStorageTest {
    private val followers = mockk<PetFollowers>(relaxed = true)
    private val actions = MenagerieActions(mockk(), followers, mockk(), mockk())
    private val player = Player()
    private val menagerie = player.invMap.getOrPut("inv.poh_menagerie_pets")

    init {
        player.inv = Inventory("inv.inv", 28).also { it.owner = player }
    }

    @Test
    fun `storing a pet moves exactly one, and a second click does nothing`() {
        player.inv[3] = InvObj(PET)

        repeat(2) { access { with(actions) { storeViaItem(petType) } } }

        assertEquals(listOf(0, 1), petCounts())
    }

    @Test
    fun `a full menagerie leaves the pet in the backpack`() {
        for (slot in menagerie.indices) menagerie[slot] = InvObj(FILLER)
        player.inv[0] = InvObj(PET)

        access { with(actions) { storeViaItem(petType) } }

        assertEquals(listOf(1, 0), petCounts())
        assertEquals(menagerie.size, menagerie.count(FILLER))
    }

    @Test
    fun `a pet taken out follows the player once`() {
        menagerie[0] = InvObj(PET)
        every { followers.hasFollower(player) } returnsMany listOf(false, true)

        repeat(2) { access { with(actions) { takePet(petType) } } }

        assertEquals(listOf(0, 0), petCounts())
        verify(exactly = 1) { followers.spawn(player, any()) }
    }

    @Test
    fun `a pet stays in the menagerie while another one follows`() {
        menagerie[0] = InvObj(PET)
        every { followers.hasFollower(player) } returns true

        access { with(actions) { takePet(petType) } }

        assertEquals(listOf(0, 1), petCounts())
        verify(exactly = 0) { followers.spawn(player, any()) }
    }

    private fun petCounts() = listOf(player.inv.count(PET), menagerie.count(PET))

    private fun access(action: suspend ProtectedAccess.() -> Unit) {
        val launched =
            ProtectedAccessLauncher.withProtectedAccess(
                player,
                ProtectedAccessContextFactory.empty(),
                block = action,
            )
        check(launched) { "player busy" }
    }

    private companion object {
        const val PET = "obj.abyssalsire_pet"
        const val FILLER = "obj.penancepet"

        val petType by lazy { ServerCacheManager.getItem(InvObj(PET).id)!! }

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
