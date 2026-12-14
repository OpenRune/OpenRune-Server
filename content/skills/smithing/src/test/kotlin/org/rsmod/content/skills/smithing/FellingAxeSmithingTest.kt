package org.rsmod.content.skills.smithing

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FellingAxeSmithingTest {
    private val xpMods = XpModifiers(emptySet())

    @ParameterizedTest
    @CsvSource(
        "obj.bronze_axe, 1, obj.bronze_axe_2h",
        "obj.iron_axe, 1, obj.iron_axe_2h",
        "obj.steel_axe, 6, obj.steel_axe_2h",
        "obj.black_axe, 11, obj.black_axe_2h",
        "obj.mithril_axe, 21, obj.mithril_axe_2h",
        "obj.adamant_axe, 31, obj.adamant_axe_2h",
        "obj.rune_axe, 41, obj.rune_axe_2h",
        "obj.dragon_axe, 61, obj.dragon_axe_2h",
    )
    fun `only the selected pair is converted once at the boosted level in a full pack`(
        axe: String, level: Int, product: String,
    ) {
        val player = player(axe)
        val recipe = FellingAxeSmithing.RECIPES.single { it.axe.isType(axe) }
        val before = player.inv.toList()
        player.statMap.setCurrentLevel("stat.smithing", (level - 1).toByte())
        assertFalse(recipe.forge(player, 2, 3, xpMods))
        assertEquals(before, player.inv.toList())
        assertEquals(0, player.statMap.getFineXP("stat.smithing"))

        player.statMap.setCurrentLevel("stat.smithing", level.toByte())
        assertTrue(recipe.forge(player, 2, 3, xpMods))
        assertFalse(recipe.forge(player, 2, 3, xpMods))
        val expected = before.toMutableList()
        expected[2] = InvObj(product)
        expected[3] = null
        assertEquals(expected, player.inv.toList())
        assertEquals(50, player.statMap.getFineXP("stat.smithing"))
    }

    @Test
    fun `missing or replaced input or lost hammer aborts despite spare materials`() {
        val recipe = FellingAxeSmithing.RECIPES.single { it.axe.isType("obj.dragon_axe") }
        for (slot in 2..4) {
            for (replacement in listOf(null, InvObj("obj.coins", Int.MAX_VALUE))) {
                val player = player("obj.dragon_axe")
                player.inv[slot] = replacement
                val before = player.inv.toList()
                assertFalse(recipe.forge(player, 2, 3, xpMods))
                assertEquals(before, player.inv.toList())
                assertEquals(0, player.statMap.getFineXP("stat.smithing"))
            }
        }
    }

    private fun player(axe: String) = Player().apply {
        inv = Inventory.create("inv.inv")
        worn = Inventory.create("inv.worn")
        for (slot in inv.indices) inv[slot] = InvObj("obj.spade")
        inv[0] = InvObj(axe)
        inv[1] = InvObj("obj.forestry_2h_axe_handle")
        inv[2] = InvObj(axe)
        inv[3] = InvObj("obj.forestry_2h_axe_handle")
        inv[4] = InvObj("obj.hammer")
        inv[5] = InvObj("obj.coins", Int.MAX_VALUE)
        statMap.setCurrentLevel("stat.smithing", 61)
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() = restored.asReversed().forEach { it() }
    }
}
