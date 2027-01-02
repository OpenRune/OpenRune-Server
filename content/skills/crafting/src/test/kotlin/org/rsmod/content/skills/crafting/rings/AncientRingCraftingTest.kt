package org.rsmod.content.skills.crafting.rings

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.AncientRingRow
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class AncientRingCraftingTest {
    @Test
    fun `each step swaps its materials for one result in a full inventory`() {
        for (row in AncientRingRow.all()) {
            val f = Fixture()
            f.fillWithSpades()
            f.give(3, CHISEL)
            f.give(7, row.oldRing.internalName)
            f.run { breakDownRing(row) }
            f.assertSwapped(7, row.oldIcon.internalName, row.oldRing.internalName)
            assertEquals(1, f.count(CHISEL))

            f.give(9, row.vestige.internalName)
            f.give(10, BLOOD_RUNE, 501)
            f.run { combineIcon(row) }
            f.assertSwapped(7, row.icon.internalName, row.oldIcon.internalName)
            assertEquals(0, f.count(row.vestige.internalName))
            assertEquals(1, f.count(BLOOD_RUNE))

            f.give(11, RING_MOULD)
            for (slot in 12..15) f.give(slot, CHROMIUM_INGOT)
            f.run { craftRing(row) }
            f.assertSwapped(7, row.ring.internalName, row.icon.internalName)
            assertEquals(1, f.count(CHROMIUM_INGOT))
            assertEquals(1, f.count(RING_MOULD))

            assertEquals(29_000, f.xp("stat.crafting"))
            assertEquals(4_000, f.xp("stat.magic"))
        }
    }

    @Test
    fun `declining or missing one material changes nothing`() {
        val row = AncientRingRow.all().first()
        val f = Fixture()
        f.give(0, CHISEL)
        f.give(1, row.oldRing.internalName)
        f.give(2, row.oldIcon.internalName)
        f.give(3, row.vestige.internalName)
        f.give(4, row.icon.internalName)
        f.give(5, RING_MOULD)
        f.give(6, BLOOD_RUNE, 500)
        for (slot in 7..9) f.give(slot, CHROMIUM_INGOT)

        f.assertUnchanged(choice = 2) { breakDownRing(row) }
        f.assertUnchanged(choice = 2) { combineIcon(row) }
        f.assertUnchanged(choice = 2) { craftRing(row) }

        f.give(6, BLOOD_RUNE, 499)
        f.assertUnchanged { combineIcon(row) }
        f.player.inv.set(7, null)
        f.assertUnchanged { craftRing(row) }
        f.give(7, CHROMIUM_INGOT)
        f.player.inv.set(5, null)
        f.assertUnchanged { craftRing(row) }
    }

    @Test
    fun `materials that vanish during the confirmation are not replaced`() {
        val row = AncientRingRow.all().first()
        val steps =
            listOf<Pair<String, suspend ProtectedAccess.() -> Unit>>(
                CHISEL to { breakDownRing(row) },
                row.oldRing.internalName to { breakDownRing(row) },
                row.oldIcon.internalName to { combineIcon(row) },
                row.vestige.internalName to { combineIcon(row) },
                BLOOD_RUNE to { combineIcon(row) },
                row.icon.internalName to { craftRing(row) },
                CHROMIUM_INGOT to { craftRing(row) },
                RING_MOULD to { craftRing(row) },
            )
        for ((vanishing, step) in steps) {
            val f = Fixture()
            f.give(0, CHISEL)
            f.give(1, row.oldRing.internalName)
            f.give(2, row.oldIcon.internalName)
            f.give(3, row.vestige.internalName)
            f.give(4, row.icon.internalName)
            f.give(5, RING_MOULD)
            f.give(6, BLOOD_RUNE, 500)
            for (slot in 7..9) f.give(slot, CHROMIUM_INGOT)
            val left = f.snapshot().toMutableList()
            left.remove(left.first { it.second == vanishing.asRSCM() })

            f.run(beforeChoice = { f.remove(vanishing) }, block = step)

            assertEquals(left, f.snapshot(), vanishing)
            assertEquals(0, f.xp("stat.crafting") + f.xp("stat.magic"), vanishing)
        }
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val coroutine = GameCoroutine("ancient-ring-test")
        private val context =
            ProtectedAccessContextFactory.empty()
                .copy(getEventBus = { EventBus() }, getAlignment = { TextAlignment() })
        private var result: Result<Unit>? = null
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 801L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv = Inventory("inv.inv", 28)
                worn = Inventory("inv.worn", 14)
                for (stat in listOf("stat.crafting", "stat.magic")) {
                    statMap.setBaseLevel(stat, 90)
                    statMap.setCurrentLevel(stat, 90)
                }
            }
        private val initialXp =
            listOf("stat.crafting", "stat.magic").associateWith(player.statMap::getFineXP)

        init {
            VarPlayerIntMapSetter.set(player, "varbit.dt2_player_learned_icon_fusing", 1)
        }

        fun xp(stat: String) = player.statMap.getFineXP(stat) - initialXp.getValue(stat)

        fun count(obj: String) = player.inv.count(obj)

        fun give(slot: Int, obj: String, count: Int = 1) {
            player.inv.set(slot, InvObj(obj, count))
        }

        fun remove(obj: String) {
            player.inv.set(player.inv.indices.first { player.inv[it]?.id == obj.asRSCM() }, null)
        }

        fun fillWithSpades() {
            for (slot in player.inv.indices) give(slot, "obj.spade")
        }

        fun snapshot() =
            player.inv.indices.mapNotNull { slot ->
                player.inv[slot]?.let { Triple(slot, it.id, it.count) }
            }

        fun assertSwapped(slot: Int, result: String, material: String) {
            assertEquals(result.asRSCM(), player.inv[slot]?.id)
            assertEquals(1, count(result))
            assertEquals(0, count(material))
        }

        fun assertUnchanged(choice: Int = 1, block: suspend ProtectedAccess.() -> Unit) {
            val before = snapshot()
            run(choice, block = block)
            assertEquals(before, snapshot())
            assertEquals(0, xp("stat.crafting") + xp("stat.magic"))
        }

        fun run(
            choice: Int = 1,
            beforeChoice: () -> Unit = {},
            block: suspend ProtectedAccess.() -> Unit,
        ) {
            result = null
            player.activeCoroutine = coroutine
            val body: suspend () -> Unit = { ProtectedAccess(player, coroutine, context).block() }
            body.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        this@Fixture.result = result
                    }
                }
            )
            repeat(20) {
                if (coroutine.isIdle) {
                    result?.getOrThrow()
                    return
                }
                coroutine.resumeWith(nextInput(choice, beforeChoice))
            }
            error("Interaction did not finish")
        }

        private fun nextInput(choice: Int, beforeChoice: () -> Unit): ResumePauseButtonInput {
            val ui = player.ui
            return when {
                ui.containsModal("interface.chatmenu") -> {
                    beforeChoice()
                    ResumePauseButtonInput("component.chatmenu:options", choice)
                }
                ui.containsModal("interface.objectbox") ->
                    ResumePauseButtonInput("component.objectbox:universe", -1)
                ui.containsModal("interface.objectbox_double") ->
                    ResumePauseButtonInput("component.objectbox_double:pausebutton", -1)
                else -> ResumePauseButtonInput("component.messagebox:continue", -1)
            }
        }
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val CHISEL = "obj.chisel"
        private const val BLOOD_RUNE = "obj.bloodrune"
        private const val RING_MOULD = "obj.ring_mould"
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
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
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
