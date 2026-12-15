package org.rsmod.content.skills.fletching

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.PlayerQueueEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.api.table.fletching.FletchingRecipesRow
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.validButtons
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.PlayerQueueList
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Drives the real [FletchingScript] item-use handlers and queue worker against the packed
 * `dbtable.fletching_recipes` rows. Needs the cache built with `buildCache` first.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FletchingScriptTest {
    @Test
    fun `knife on logs cuts arrow shafts over the queue with exact xp`() {
        val f = Fixture(fletching = 1)
        f.give(0, KNIFE)
        f.give(1, LOGS, 2)
        f.use(0, 1, button = 0)
        assertEquals(1, f.pending().size)
        f.drain()
        assertEquals(0, f.count(LOGS))
        assertEquals(30, f.count(SHAFT))
        assertEquals(1, f.count(KNIFE))
        assertEquals(2 * 50, f.xp())
    }

    @Test
    fun `the menu's third choice makes shortbows and the fletching knife works as a knife`() {
        val f = Fixture(fletching = 5)
        f.give(0, "obj.fletching_knife")
        f.give(1, LOGS)
        f.use(1, 0, button = 2)
        f.drain()
        assertEquals(1, f.count("obj.unstrung_shortbow"))
        assertEquals(50, f.xp())
    }

    @Test
    fun `the log menus list the longbow before the crossbow stock`() {
        val regular = Fixture()
        regular.give(0, KNIFE)
        regular.give(1, LOGS, 2)
        regular.use(0, 1, button = 3)
        regular.drain()
        assertEquals(2, regular.count("obj.unstrung_longbow"))
        regular.give(1, LOGS)
        regular.use(0, 1, button = 4)
        regular.drain()
        assertEquals(1, regular.count("obj.xbows_crossbow_stock_wood"))

        val maple = Fixture()
        maple.give(0, KNIFE)
        maple.give(1, "obj.maple_logs")
        maple.use(0, 1, button = 2)
        maple.drain()
        assertEquals(1, maple.count("obj.unstrung_maple_longbow"))
        maple.give(1, "obj.maple_logs")
        maple.use(0, 1, button = 3)
        maple.drain()
        assertEquals(1, maple.count("obj.xbows_crossbow_stock_maple"))
    }

    @Test
    fun `logs cut on the first delay then the repeat delay and the fletching knife only speeds repeats`() {
        val shafts = recipe("dbrow.fletching_logs_arrow_shaft")
        assertEquals(2, shafts.firstTicks)
        assertEquals(listOf(3, 3, 3), (1..3).map { shafts.repeatTicks(it, fletchingKnife = false) })
        assertEquals(listOf(3, 2, 2), (1..3).map { shafts.repeatTicks(it, fletchingKnife = true) })
        val longbow = recipe("dbrow.fletching_maple_longbow_u")
        assertEquals(2, longbow.firstTicks)
        assertEquals(listOf(2, 2), (1..2).map { longbow.repeatTicks(it, fletchingKnife = true) })
        val blowpipe = recipe("dbrow.fletching_camphor_blowpipe")
        assertEquals(3, blowpipe.repeatTicks(1, fletchingKnife = true))
    }

    @Test
    fun `too low a level is refused with nothing taken`() {
        val f = Fixture(fletching = 14)
        f.give(0, KNIFE)
        f.give(1, OAK_LOGS)
        val items = f.snapshot()
        f.use(0, 1, button = 0)
        assertTrue(f.pending().isEmpty())
        assertEquals(items, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `a short stack of shafts makes a partial arrow set`() {
        val f = Fixture()
        f.give(0, SHAFT, 7)
        f.give(1, FEATHER, 20)
        f.use(0, 1, button = 0)
        f.drain()
        assertEquals(0, f.count(SHAFT))
        assertEquals(13, f.count(FEATHER))
        assertEquals(7, f.count(HEADLESS))
        assertEquals(7 * 10, f.xp())
    }

    @Test
    fun `a full inventory with no slot for the output loses nothing`() {
        val f = Fixture()
        f.give(0, SHAFT, 30)
        f.give(1, FEATHER, 30)
        for (slot in 2 until 28) f.give(slot, SPADE)
        val items = f.snapshot()
        f.use(0, 1, button = 0)
        f.drain()
        assertEquals(items, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `darts are made ten at a time on each click without a menu`() {
        val f = Fixture(fletching = 10)
        f.give(0, "obj.bronze_dart_tip", 25)
        f.give(1, FEATHER, 25)
        f.use(0, 1, button = null)
        assertTrue(f.pending().isEmpty())
        assertEquals(10, f.count("obj.bronze_dart"))
        assertEquals(15, f.count("obj.bronze_dart_tip"))
        assertEquals(180, f.xp())
    }

    @Test
    fun `stale clicked slots do nothing`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)
        f.give(2, SPADE)
        val items = f.snapshot()
        f.use(0, 1, slotOfB = 2, button = 0)
        f.use(0, 1, slotOfB = 5, button = 0)
        assertTrue(f.pending().isEmpty())
        assertEquals(items, f.snapshot())
    }

    @Test
    fun `losing the knife mid batch stops before the next craft`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS, 3)
        f.use(0, 1, button = 0)
        f.step()
        assertEquals(15, f.count(SHAFT))
        f.player.inv[0] = null
        f.drain()
        assertEquals(2, f.count(LOGS))
        assertEquals(15, f.count(SHAFT))
        assertEquals(50, f.xp())
    }

    @Test
    fun `an output stack at the maximum rolls the whole craft back`() {
        val f = Fixture()
        f.give(0, HEADLESS, 15)
        f.give(1, "obj.bronze_arrowheads", 15)
        f.give(2, "obj.bronze_arrow", Int.MAX_VALUE - 5)
        val items = f.snapshot()
        f.use(0, 1, button = 0)
        f.drain()
        assertEquals(items, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `repeated clicks over one log make one batch of shafts`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, LOGS)
        f.use(0, 1, button = 0)
        f.use(0, 1, button = 0)
        f.use(1, 0, button = 0)
        f.drain()
        assertEquals(0, f.count(LOGS))
        assertEquals(15, f.count(SHAFT))
        assertEquals(50, f.xp())
    }

    @Test
    fun `every recipe row loads`() {
        val recipes = FletchingRecipesRow.all().map { it.toRecipe() }
        assertEquals(177, recipes.size)
        assertTrue(recipes.all { it.level in 1..99 && it.inputs.isNotEmpty() })
        assertTrue(groupByClickPair(recipes).isNotEmpty())
    }

    @Test
    fun `limbs used on a stock with a hammer held make an unstrung crossbow`() {
        val f = Fixture(fletching = 9)
        f.give(0, HAMMER)
        f.give(1, "obj.xbows_crossbow_stock_wood")
        f.give(2, "obj.xbows_crossbow_limbs_bronze")
        f.use(2, 1, button = 0)
        f.drain()
        assertEquals(1, f.count("obj.xbows_crossbow_unstrung_bronze"))
        assertEquals(0, f.count("obj.xbows_crossbow_stock_wood"))
        assertEquals(1, f.count(HAMMER))
        assertEquals(120, f.xp())
    }

    @Test
    fun `flighting ogre arrows takes four feathers a shaft and allows a partial set`() {
        val f = Fixture()
        f.give(0, "obj.ogre_arrow_shaft", 3)
        f.give(5, FEATHER, 30)
        f.use(0, 5, button = 0)
        f.drain()
        assertEquals(3, f.count("obj.ogre_headless_arrow"))
        assertEquals(18, f.count(FEATHER))
        assertEquals(0, f.count("obj.ogre_arrow_shaft"))
        assertEquals(27, f.xp())
    }

    @Test
    fun `achey logs cut into two to six ogre shafts with xp for each`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, "obj.achey_tree_logs")
        f.use(0, 1, button = 0)
        f.drain()
        val made = f.count("obj.ogre_arrow_shaft")
        assertTrue(made in 2..6, "made $made")
        assertEquals(0, f.count("obj.achey_tree_logs"))
        assertEquals(16 * made, f.xp())
    }

    @Test
    fun `a comp bow takes one achey log and one wolf bone`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, "obj.achey_tree_logs", 2)
        f.give(3, "obj.wolf_bones")
        f.use(0, 1, button = 1)
        f.drain()
        assertEquals(1, f.count("obj.unstrung_zogre_bow"))
        assertEquals(1, f.count("obj.achey_tree_logs"))
        assertEquals(0, f.count("obj.wolf_bones"))
        assertEquals(450, f.xp())
    }

    @Test
    fun `without wolf bones the achey menu offers ogre shafts alone`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, "obj.achey_tree_logs")
        f.use(0, 1, button = 0)
        f.drain()
        assertEquals(0, f.count("obj.unstrung_zogre_bow"))
        assertTrue(f.count("obj.ogre_arrow_shaft") in 2..6)
    }

    @Test
    @ResourceLock("QuestRequirements")
    fun `saved quest progress unlocks the ogre recipes under respect-progress`() =
        withPolicy(QuestRequirementPolicy(QuestRequirementMode.RespectProgress)) {
            val f = ogreFixture()
            val items = f.snapshot()
            f.use(0, 1, button = 0)
            f.drain()
            f.use(0, 1, button = 1)
            f.drain()
            assertEquals(items, f.snapshot())
            assertEquals(0, f.xp())

            VarPlayerIntMapSetter.set(f.player, "varp.chompybird", 1)
            f.use(0, 1, button = 1)
            f.drain()
            assertEquals(items, f.snapshot())

            VarPlayerIntMapSetter.set(f.player, "varbit.thzfe_makecompozogrebow", 1)
            f.use(0, 1, button = 1)
            f.drain()
            assertEquals(1, f.count("obj.unstrung_zogre_bow"))
            assertEquals(0, f.count("obj.wolf_bones"))
            f.use(0, 2, button = 0)
            f.drain()
            assertTrue(f.count("obj.ogre_arrow_shaft") in 2..6)
        }

    @Test
    @ResourceLock("QuestRequirements")
    fun `virtual completions unlock the ogre recipes`() =
        withPolicy(
            QuestRequirementPolicy(
                QuestRequirementMode.VirtualCompletions,
                virtualCompletions = setOf("quest_bigchompybirdhunting", "quest_zogreflesheaters"),
            )
        ) {
            val f = ogreFixture()
            f.use(0, 1, button = 1)
            f.drain()
            assertEquals(1, f.count("obj.unstrung_zogre_bow"))
            f.use(0, 2, button = 0)
            f.drain()
            assertTrue(f.count("obj.ogre_arrow_shaft") in 2..6)
        }

    private fun ogreFixture(): Fixture {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, "obj.achey_tree_logs", 2)
        f.give(3, "obj.wolf_bones")
        return f
    }

    private fun withPolicy(policy: QuestRequirementPolicy, block: () -> Unit) {
        val previous = QuestRequirements.activePolicy()
        try {
            QuestRequirements.install(policy)
            block()
        } finally {
            QuestRequirements.install(previous)
        }
    }

    @Test
    fun `broad bolts need the broader fletching slayer unlock`() {
        val f = Fixture()
        f.give(0, "obj.slayer_broad_bolt_unfinished", 20)
        f.give(1, FEATHER, 20)
        val items = f.snapshot()
        f.use(0, 1, button = null)
        assertEquals(items, f.snapshot())
        assertEquals(0, f.xp())
        VarPlayerIntMapSetter.set(f.player, "varp.slayer_rewards_unlocks", 1 shl 7)
        f.use(0, 1, button = null)
        assertEquals(10, f.count("obj.slayer_broad_bolt"))
        assertEquals(10, f.count("obj.slayer_broad_bolt_unfinished"))
        assertEquals(300, f.xp())
    }

    @Test
    fun `a knife on camphor logs with a squid beak makes a blowpipe from two logs`() {
        val f = Fixture()
        f.give(0, KNIFE)
        f.give(1, "obj.camphor_logs", 2)
        f.give(3, "obj.squid_beak")
        f.use(0, 1, button = 0)
        f.drain()
        assertEquals(1, f.count("obj.camphor_blowpipe_empty"))
        assertEquals(0, f.count("obj.camphor_logs"))
        assertEquals(0, f.count("obj.squid_beak"))
        assertEquals(1400, f.xp())
    }

    private fun recipe(row: String): FletchingRecipe =
        FletchingRecipesRow.getRow(row.asRSCM()).toRecipe()

    @OptIn(InternalApi::class)
    private class Fixture(fletching: Int = 99) {
        private val events = EventBus()
        private val coroutine = GameCoroutine("fletching-test")
        private val random = DefaultGameRandom(seed = 802L)
        private val context =
            ProtectedAccessContextFactory.empty()
                .copy(
                    getEventBus = { events },
                    getAlignment = { TextAlignment() },
                    getRandom = { random },
                )
        private var result: Result<Unit>? = null
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 802L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
                // XP sits at the level's floor so a test's gains never cross a level.
                statMap.setXP(FLETCHING, PlayerSkillXPTable.getXPFromLevel(fletching))
                statMap.setBaseLevel(FLETCHING, fletching.toByte())
                statMap.setCurrentLevel(FLETCHING, fletching.toByte())
            }
        private val initialXp = player.statMap.getFineXP(FLETCHING)

        init {
            val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
            with(FletchingScript()) { scripts.startup() }
        }

        fun xp() = player.statMap.getFineXP(FLETCHING) - initialXp

        fun count(obj: String) = player.inv.count(obj)

        /** Stackable items go in one slot; anything else fills [count] slots from [slot]. */
        fun give(slot: Int, obj: String, count: Int = 1) {
            val type = checkNotNull(ServerCacheManager.getItem(obj.asRSCM()))
            if (count == 1 || type.stackable) {
                player.inv[slot] = InvObj(obj, count)
            } else {
                repeat(count) { player.inv[slot + it] = InvObj(obj) }
            }
        }

        fun snapshot() =
            player.inv.indices.mapNotNull { slot ->
                player.inv[slot]?.let { slot to it.id to it.count }
            }

        fun pending(): List<PlayerQueueList.Queue> {
            val iterator = player.weakQueueList.iterator() ?: return emptyList()
            return buildList { while (iterator.hasNext()) add(iterator.next()) }
        }

        /**
         * Uses the item at slot [a] on the one at [b], delivered in the order the script
         * registered, then picks [button] on the skill-multi menu (or none when null).
         * [slotOfA]/[slotOfB] override the slot the event carries, to model a stale click.
         */
        fun use(a: Int, b: Int, slotOfA: Int = a, slotOfB: Int = b, button: Int?) {
            val first = checkNotNull(player.inv[a]).id
            val second = checkNotNull(player.inv[b]).id
            val forward = events.contains(HeldUEvents.Type::class.java, EventBus.composeLongKey(first, second))
            val (x, xSlot, y, ySlot) =
                if (forward) listOf(first, slotOfA, second, slotOfB)
                else listOf(second, slotOfB, first, slotOfA)
            val xType = checkNotNull(ServerCacheManager.getItem(x))
            val yType = checkNotNull(ServerCacheManager.getItem(y))
            start { events.publish(this, HeldUEvents.Type(xType, xSlot, yType, ySlot)) }
            answer(button)
        }

        /** Processes the oldest weak queue entry through the real handler. */
        fun step(): Boolean {
            val iterator = player.weakQueueList.iterator() ?: return false
            val queue = iterator.next()
            iterator.remove()
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            start { events.publish(this, PlayerQueueEvents.Protected(queue.args, queue.id)) }
            answer(null)
            return true
        }

        fun drain() {
            repeat(100) { if (!step()) return }
            error("Fletching queue never emptied")
        }

        private fun answer(button: Int?) {
            repeat(20) {
                if (coroutine.isIdle) {
                    result?.getOrThrow()
                    return
                }
                check(coroutine.isAwaiting(ResumePauseButtonInput::class)) { "Unexpected suspension" }
                val input =
                    if (player.ui.containsModal("interface.skillmulti")) {
                        ResumePauseButtonInput(validButtons[checkNotNull(button)], Int.MAX_VALUE)
                    } else {
                        ResumePauseButtonInput("component.messagebox:continue", -1)
                    }
                coroutine.resumeWith(input)
            }
            error("Interaction did not finish")
        }

        private fun start(block: suspend ProtectedAccess.() -> Unit) {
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
            result?.getOrThrow()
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
        private const val FLETCHING = "stat.fletching"
        private const val KNIFE = "obj.knife"
        private const val LOGS = "obj.logs"
        private const val OAK_LOGS = "obj.oak_logs"
        private const val SHAFT = "obj.arrow_shaft"
        private const val FEATHER = "obj.feather"
        private const val HEADLESS = "obj.headless_arrow"
        private const val SPADE = "obj.spade"
        private const val HAMMER = "obj.hammer"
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
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
