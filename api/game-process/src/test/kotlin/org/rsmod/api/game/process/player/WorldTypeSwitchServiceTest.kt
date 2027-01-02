package org.rsmod.api.game.process.player

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.account.AccountManager
import org.rsmod.api.account.character.CharacterDataStage
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.account.loader.AccountLoaderService
import org.rsmod.api.account.loader.request.AccountLoadRequest
import org.rsmod.api.account.loader.request.AccountLoadResponse
import org.rsmod.api.account.saver.AccountSavingService
import org.rsmod.api.account.saver.request.AccountSaveRequest
import org.rsmod.api.account.saver.request.AccountSaveResponse
import org.rsmod.api.realm.Realm
import org.rsmod.api.registry.account.AccountRegistry
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.world.WorldType
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InventoryBackingAccess::class)
class WorldTypeSwitchServiceTest {
    private val saves = mutableListOf<AccountSaveRequest>()
    private val loads = mutableListOf<AccountLoadRequest>()
    private val capturedObjs = mutableListOf<InvObj?>()

    private val saver = mockk<AccountSavingService> {
        every { queue(any()) } answers { saves.add(firstArg()); Unit }
    }
    private val loader = mockk<AccountLoaderService> {
        every { queue(any()) } answers { loads.add(firstArg()) }
    }
    private val inventories = mockk<CharacterDataStage.Pipeline> {
        every { this@mockk.capture(any()) } answers {
            capturedObjs += firstArg<Player>().worn[0]
            mockk<CharacterDataStage.Save>()
        }
    }
    private val accounts =
        AccountManager(
            loader = loader,
            saver = saver,
            repository = CharacterAccountRepository(mockk(), mockk()),
            pipelines = setOf(inventories),
        )
    private val events = EventBus()
    private val registry = AccountRegistry(events, mockk(), accounts)
    private val realm = mockk<Realm> { every { config.devMode } returns false }
    private val service =
        WorldTypeSwitchService(accounts, registry, events, CollisionFlagMap(), realm)

    @Test
    fun `changes made while the target mode loads are in the last save of the outgoing mode`() {
        val player = player()
        service.switch(player, WorldType.GRIDMASTER, listOf(WorldType.MAIN, WorldType.GRIDMASTER))
        accounts.capturePendingSaves()
        saves.single().callback(AccountSaveResponse.Success(player))

        player.coords = MOVED_TO
        player.worn.restoreSlot(0, null)
        loads.single().callback(
            AccountLoadResponse.Ok.LoadAccount(
                auth = mockk(),
                account = mockk(),
                transforms = emptyList(),
                worldType = WorldType.GRIDMASTER,
            )
        )
        registry.handleLogins()

        assertEquals(WorldType.GRIDMASTER, player.worldType)
        assertEquals(2, saves.size)
        val last = saves.last()
        assertEquals(WorldType.MAIN, last.worldType)
        assertEquals(MOVED_TO, CoordGrid(last.account.x, last.account.z, last.account.level))
        assertNull(capturedObjs.last())
    }

    private fun player(): Player = Player().apply {
        accountId = 1
        characterId = 2
        currentMapClock = OUT_OF_COMBAT_CLOCK
        worldType = WorldType.MAIN
        coords = CoordGrid(3220, 3220, 0)
        worn = Inventory("inv.worn", 14)
        worn.restoreSlot(0, InvObj("obj.bronze_sword", 1))
        invMap["inv.worn"] = worn
    }

    private companion object {
        /** Past both the combat and prevent-logout windows, so the switch is not refused. */
        const val OUT_OF_COMBAT_CLOCK = 1000

        val MOVED_TO = CoordGrid(3222, 3225, 0)

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
