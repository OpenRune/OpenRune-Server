package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.set
import org.rsmod.api.table.construction.ConstructionTrophyRow
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.type.getOrNull
import org.rsmod.plugin.scripts.ScriptContext

@Isolated
class TrophiesTest {
    private val player = Player()
    private val backpack = Inventory("inv.inv", 28)

    @Test
    fun `mounting takes one head for each time and keeps the trophy`() {
        backpack.set(2, InvObj(HEAD))
        backpack.set(7, InvObj(HEAD))
        val (trophy, obj) = trophyOf(HEAD)

        assertTrue(Trophies.mount(player, backpack, trophy, obj))
        assertEquals(1, backpack.count(HEAD))
        assertTrue(Trophies.has(player, trophy))

        assertTrue(Trophies.mount(player, backpack, trophy, obj))
        assertEquals(0, backpack.count(HEAD))
        assertTrue(Trophies.has(player, trophy))
    }

    @Test
    fun `a head that is gone by the time it is mounted gives nothing`() {
        backpack.set(0, InvObj(OTHER_HEAD))
        val (trophy, obj) = trophyOf(HEAD)

        assertFalse(Trophies.mount(player, backpack, trophy, obj))

        assertFalse(Trophies.has(player, trophy))
        assertEquals(1, backpack.count(OTHER_HEAD))
    }

    @Test
    fun `an upgraded display still shows the same trophy, one display further`() {
        for (furniture in Trophies.all()) {
            val before = checkNotNull(Trophies.displayOf(furniture))
            val upgrade = Trophies.upgradeOf(furniture)
            if (upgrade == null) {
                assertEquals(before.mount.display.lastIndex, before.tier, furniture.name)
                continue
            }
            val after = checkNotNull(Trophies.displayOf(upgrade.result))
            assertEquals(before.trophy?.line, after.trophy?.line, furniture.name)
            assertEquals(before.mount.rowId, after.mount.rowId, furniture.name)
            assertEquals(before.tier + 1, after.tier, furniture.name)
        }
    }

    private fun trophyOf(obj: String): Pair<ConstructionTrophyRow, ItemServerType> {
        val type = checkNotNull(getOrNull(InvObj(obj)))
        return checkNotNull(Trophies.ofStuffed(type)) to type
    }

    private companion object {
        const val HEAD = "obj.poh_trophydrop_kurask_stuffed"
        const val OTHER_HEAD = "obj.poh_trophydrop_basilisk_stuffed"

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
