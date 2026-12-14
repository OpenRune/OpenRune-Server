package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.PlayerSkillRollEvents
import org.rsmod.api.player.stat.PlayerSkillXP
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
class WineFermentationTest {
    private val previousBus = PlayerSkillXP.eventBus

    @AfterEach
    fun restoreBus() {
        PlayerSkillXP.eventBus = previousBus
    }

    @Test
    fun `a full bank converts the whole input stack in its freed slot`() {
        val player = player()
        val bank = player.invMap.getOrPut("inv.bank")
        fill(bank)
        bank[0] = InvObj(UNFERMENTED, 100)
        val xp = player.statMap.getFineXP(COOKING)

        ferment(player)

        assertEquals(0, bank.count(UNFERMENTED))
        assertEquals(100, bank.count(WINE))
        assertEquals(0, bank.count(BAD_WINE))
        assertEquals(bank.size - 1, bank.objs.count { it?.id == "obj.spade".asRSCM() })
        assertEquals(200_000, player.statMap.getFineXP(COOKING) - xp)
        val after = snapshot(bank)
        ferment(player)
        assertEquals(after, snapshot(bank))
        assertEquals(200_000, player.statMap.getFineXP(COOKING) - xp)
    }

    @Test
    fun `mixed outputs that need two slots leave the full bank and XP unchanged`() {
        val player = player(level = 35)
        val bank = player.invMap.getOrPut("inv.bank")
        fill(bank)
        bank[0] = InvObj(UNFERMENTED, 100)
        val before = snapshot(bank)
        val xp = player.statMap.getFineXP(COOKING)
        alternatingRolls()

        ferment(player)

        assertEquals(before, snapshot(bank))
        assertEquals(xp, player.statMap.getFineXP(COOKING))
    }

    @Test
    fun `mixed outputs conserve jugs when existing stacks have room`() {
        val player = player(level = 35)
        val bank = player.invMap.getOrPut("inv.bank")
        fill(bank)
        bank[0] = InvObj(UNFERMENTED, 100)
        bank[1] = InvObj(WINE, 7)
        bank[2] = InvObj(BAD_WINE, 9)
        val xp = player.statMap.getFineXP(COOKING)
        alternatingRolls()

        ferment(player)

        assertEquals(0, bank.count(UNFERMENTED))
        assertEquals(57, bank.count(WINE))
        assertEquals(59, bank.count(BAD_WINE))
        assertEquals(100_000, player.statMap.getFineXP(COOKING) - xp)
    }

    @Test
    fun `overflow rolls back input deletion and every output`() {
        val player = player()
        val bank = player.invMap.getOrPut("inv.bank")
        bank[0] = InvObj(UNFERMENTED, 100)
        bank[1] = InvObj(WINE, Int.MAX_VALUE - 1)
        val before = snapshot(bank)
        val xp = player.statMap.getFineXP(COOKING)

        ferment(player)

        assertEquals(before, snapshot(bank))
        assertEquals(xp, player.statMap.getFineXP(COOKING))
    }

    @Test
    fun `a blocked bank does not undo inventory fermentation`() {
        val player = player()
        player.inv[0] = InvObj(UNFERMENTED)
        val bank = player.invMap.getOrPut("inv.bank")
        bank[0] = InvObj(UNFERMENTED, 100)
        bank[1] = InvObj(WINE, Int.MAX_VALUE)
        val before = snapshot(bank)
        val xp = player.statMap.getFineXP(COOKING)

        ferment(player)

        assertEquals(before, snapshot(bank))
        assertEquals(1, player.inv.count(WINE))
        assertEquals(0, player.inv.count(UNFERMENTED))
        assertEquals(2_000, player.statMap.getFineXP(COOKING) - xp)
    }

    private fun alternatingRolls() {
        var rolls = 0
        PlayerSkillXP.eventBus = EventBus().apply {
            subscribeUnbound(PlayerSkillRollEvents.Modify::class.java) {
                success = rolls++ % 2 == 0
            }
        }
    }

    private fun player(level: Int = 99): Player = Player().apply {
        inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
        worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
        statMap.setXP(COOKING, 13_034_431)
        statMap.setBaseLevel(COOKING, 99)
        statMap.setCurrentLevel(COOKING, level.toByte())
        xpRate = 1.0
    }

    private fun fill(inv: Inventory) {
        for (slot in inv.indices) inv[slot] = InvObj("obj.spade")
    }

    private fun snapshot(inv: Inventory) = inv.objs.map { it?.let { obj -> obj.id to obj.count } }

    private fun ferment(player: Player) {
        WineEvents::class.java.getDeclaredMethod(
            "fermentAllUnfermented", Player::class.java, String::class.java,
            String::class.java, Int::class.javaPrimitiveType,
        ).apply { isAccessible = true }.invoke(WineEvents(), player, UNFERMENTED, WINE, 68)
    }

    companion object {
        private const val COOKING = "stat.cooking"
        private const val UNFERMENTED = "obj.jug_unfermented_wine"
        private const val WINE = "obj.jug_wine"
        private const val BAD_WINE = "obj.jug_bad_wine"
        private val RESTORE = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim()
                .substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val previous = field.get(null)
                RESTORE += { field.set(null, previous) }
            }
            val previousStorage = InvVirtualStorageHolder.instance
            RESTORE += { InvVirtualStorageHolder.instance = previousStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORE.asReversed().forEach { it() }
            RESTORE.clear()
        }
    }
}
