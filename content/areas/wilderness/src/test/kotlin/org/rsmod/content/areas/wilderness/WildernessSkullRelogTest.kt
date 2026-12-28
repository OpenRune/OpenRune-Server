package org.rsmod.content.areas.wilderness

import com.fasterxml.jackson.databind.ObjectMapper
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.or2.central.account.AccountData
import dev.or2.central.account.CharacterData
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.account.character.CharacterAccountLoginSegment
import org.rsmod.api.account.character.main.CharacterAccountApplier
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@ResourceLock("ServerCacheManager")
class WildernessSkullRelogTest {
    @Test
    fun `removing the amulet restarts a 2000 tick skull on login`() {
        val player = player()
        player.applyEquipmentSkull()
        player.applyPostEquipSkull()
        player.currentMapClock += 25

        val restored = relog(player)

        assertEquals(SkullSource.POST_EQUIP, restored.skullSource)
        assertEquals(2000, restored.skullTimerRemaining())
        assertNotNull(restored.skullIcon)
    }

    @Test
    fun `a combat skull restarts at 3000 ticks on login`() {
        val player = player().apply { applySkull(SkullSource.COMBAT) }

        val restored = relog(player)

        assertEquals(SkullSource.COMBAT, restored.skullSource)
        assertEquals(3000, restored.skullTimerRemaining())
    }

    @Test
    fun `a saved equipment skull does not start a countdown`() {
        val player = player().apply { applyEquipmentSkull() }

        val restored = relog(player)

        assertEquals(SkullSource.EQUIPMENT, restored.skullSource)
        assertEquals(0, restored.skullTimerRemaining())
        assertNotNull(restored.skullIcon)
    }

    @Test
    fun `a save without a skull source keeps a timer without becoming a combat skull`() {
        val player = player().apply { attr[IS_SKULLED] = true }

        val restored = relog(player)

        assertNull(restored.skullSource)
        assertEquals(3000, restored.skullTimerRemaining())
        assertNotNull(restored.skullIcon)
    }

    @Test
    fun `a skull cleared before logout does not return`() {
        val player = player().apply {
            applyEquipmentSkull()
            clearSkull(force = true)
        }

        val restored = relog(player)

        assertNull(restored.skullSource)
        assertEquals(0, restored.skullTimerRemaining())
        assertNull(restored.skullIcon)
    }

    private fun relog(source: Player): Player {
        val mapper = ObjectMapper()
        val applier = CharacterAccountApplier()
        val save = CharacterAccountRepository(mapper, applier).capture(source)
        val character = mockk<CharacterData>(relaxed = true) {
            every { varps } returns save.varps
            every { attrs } returns save.attrsJson.mapValues { mapper.readValue(it.value, Any::class.java) }
        }
        val account = mockk<AccountData>(relaxed = true) {
            every { characterData } returns character
            every { trustedDevices } returns emptyList()
        }
        val restored = player().apply { currentMapClock += 50 }
        applier.apply(restored, CharacterAccountLoginSegment(account))

        val events = EventBus()
        with(WildernessAreaScript(events)) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        events.publish(SessionStateEvent.Login(restored))
        return restored
    }

    private fun player(): Player = Player().apply {
        coords = CoordGrid(3100, 3600, 0)
        currentMapClock = 100
        inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun setup() {
            ServerCacheManager.init(242).close()
        }
    }
}
