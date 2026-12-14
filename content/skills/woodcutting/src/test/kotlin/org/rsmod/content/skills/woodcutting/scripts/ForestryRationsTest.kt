package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.game.process.player.PlayerQueueProcessor
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.back
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.ui.ifCloseModal
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitScript
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitStorageHook
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLogs
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ForestryRationsTest {
    private val player = Player().apply {
        observerUUID = 1L
        coords = CoordGrid(3200, 3200, 0)
        currentMapClock = 100
        processedMapClock = 100
        inv = inventory("inv.inv")
        inv.owner = this
        worn = inventory("inv.worn")
        statMap.setXP("stat.cooking", 22_406)
        statMap.setBaseLevel("stat.cooking", 35)
        statMap.setCurrentLevel("stat.cooking", 35)
        statMap.setCurrentLevel("stat.woodcutting", 35)
    }
    private val inv = player.inv
    private val initialXp = player.statMap.getFineXP("stat.cooking")
    private val events = EventBus()
    private val random = mockk<GameRandom>()
    private val objects = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
    private val context = ProtectedAccessContextFactory.empty().copy(getEventBus = { events })
    private val launcher = ProtectedAccessLauncher(mockk { every { create() } returns context })
    private val processor = PlayerQueueProcessor(events, launcher)
    private val kit = player.invMap.getOrPut(ForestryKit.INVENTORY)

    @Test
    fun `held kit uses a stored attachment only when a leaf is awarded`() {
        inv[0] = InvObj("obj.forestry_kit")
        kit[0] = InvObj(ATTACHMENT, 2)
        every { random.of(4) } returnsMany listOf(1, 0)
        assertEquals(SkillingAwardResult.Success, chop())
        assertEquals(2, kit.physicalCount(ATTACHMENT))
        assertEquals(0, kit.physicalCount(OAK))
        assertEquals(SkillingAwardResult.Success, chop())
        assertEquals(1, kit.physicalCount(ATTACHMENT))
        assertEquals(2, kit.physicalCount(OAK))
        assertEquals(2, inv.physicalCount("obj.oak_logs"))
        assertEquals(0, inv.physicalCount(OAK))
    }

    @BeforeEach
    fun start() {
        every { random.of(4) } returns 0
        val scripts = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
        with(InvTransactionsScript(PlayerItemStorage(setOf(ForestryKitStorageHook())))) {
            scripts.startup()
        }
        with(ForestryKitScript()) { scripts.startup() }
        with(WoodcuttingLeavesScript(random, objects)) { scripts.startup() }
        with(ForesterRationsScript(XpModifiers(emptySet()))) { scripts.startup() }
    }

    @ParameterizedTest
    @CsvSource(
        "loc.oaktree, obj.leaves_oak, obj.shrimp, 4",
        "loc.willowtree, obj.leaves_willow, obj.tbone_steak, 12",
        "loc.mapletree, obj.leaves_maple, obj.red_crab_meat, 24",
        "loc.yewtree, obj.leaves_yew, obj.giant_krill, 20",
        "loc.magictree, obj.leaves_magic, obj.mantaray, 36",
    )
    fun `a chop supplies one leaf and reversed food use makes one set`(
        tree: String, leaf: String, food: String, amount: Int,
    ) {
        player.back = InvObj("obj.forestry_kit")
        assertEquals(SkillingAwardResult.Success, chop(tree))
        val logs = inv[0]
        assertEquals(0, inv.physicalCount(leaf))
        assertEquals(1, kit.physicalCount(leaf))
        assertTrue(player.invTransfer(kit, 0, 1, inv).success)
        assertEquals(InvObj(leaf), inv[1])
        inv[2] = InvObj(food)
        use(2, 1)
        advance(3)
        assertEquals(logs, inv[0])
        assertEquals(2, inv.occupiedSpace())
        assertEquals(amount, inv.count(RATION))
        assertEquals(511, cookingXp())
        assertEquals(0, player.statMap.getFineXP("stat.woodcutting"))
        verify(exactly = 1) { random.of(4) }
    }

    @Test
    fun `only successful eligible primary chops with a kit roll leaves`() {
        chop()
        inv[1] = InvObj("obj.log_basket_open")
        chop()
        inv[1] = InvObj("obj.forestry_basket_closed")
        chop("loc.tree")
        chop("loc.farming_tree_patch_1", logs = "obj.oak_logs")
        chop(bonus = true)
        chop(skill = "stat.mining")
        inv[8] = InvObj(ATTACHMENT, 2)
        every { random.of(4) } returnsMany listOf(1, 2, 3, 0)
        repeat(3) { chop() }
        assertEquals(0, kit.physicalCount(OAK))
        assertEquals(2, inv.count(ATTACHMENT))
        chop()
        assertEquals(2, kit.physicalCount(OAK))
        assertEquals(0, inv.physicalCount(OAK))
        assertEquals(1, inv.count(ATTACHMENT))
        fill()
        assertEquals(SkillingAwardResult.InventoryFull, chop())
        verify(exactly = 4) { random.of(4) }
    }

    @Test
    fun `one free kit space and a full pack split two leaves without duplication`() {
        kit[0] = InvObj(OAK, Int.MAX_VALUE - 1)
        player.back = InvObj("obj.forestry_basket_open")
        inv[0] = InvObj(ATTACHMENT, 2)
        fill()
        inv[27] = null
        assertEquals(SkillingAwardResult.Success, chop())
        assertEquals(1, inv.count("obj.oak_logs"))
        assertEquals(1, inv.count(ATTACHMENT))
        assertEquals(0, inv.physicalCount(OAK))
        assertEquals(Int.MAX_VALUE, kit.physicalCount(OAK))
        val ground = objects.findAll(player.coords).single()
        assertEquals(OAK.asRSCM(), ground.type)
        assertEquals(1, ground.count)
        assertEquals(player.observerUUID, ground.ownerId)
    }

    @Test
    fun `a capped kit falls back to the pack without losing or duplicating leaves`() {
        player.back = InvObj("obj.forestry_kit")
        kit[0] = InvObj(OAK, Int.MAX_VALUE)
        inv[0] = InvObj(ATTACHMENT)
        assertEquals(SkillingAwardResult.Success, chop())
        assertEquals(Int.MAX_VALUE, kit.physicalCount(OAK))
        assertEquals(2, inv.physicalCount(OAK))
        assertEquals(0, inv.physicalCount(ATTACHMENT))
        assertTrue(objects.findAll(player.coords).none())
    }

    @Test
    fun `full pack uses freed food slot once despite repeated clicks`() {
        inv[0] = InvObj("obj.leaves", 2)
        inv[1] = InvObj("obj.cooked_chicken")
        fill()
        use()
        use()
        advance(2)
        assertEquals(0, inv.count(RATION))
        advance(5)
        assertEquals(1, inv.count("obj.leaves"))
        assertEquals(0, inv.count("obj.cooked_chicken"))
        assertEquals(4, inv.count(RATION))
        assertEquals(26, inv.count("obj.spade"))
        assertEquals(511, cookingXp())
    }

    @Test
    fun `make X processes exactly the selected sets three ticks apart`() {
        inv[0] = InvObj(OAK, 3)
        for (slot in 1..3) inv[slot] = InvObj("obj.blue_crab_meat")
        use(amount = 2)
        advance(3)
        assertEquals(12, inv.count(RATION))
        advance(2)
        assertEquals(12, inv.count(RATION))
        advance(1)
        assertEquals(24, inv.count(RATION))
        assertEquals(1, inv.count(OAK))
        assertEquals(1, inv.count("obj.blue_crab_meat"))
        assertEquals(1022, cookingXp())
        assertTrue(player.weakQueueList.isEmpty)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 7])
    fun `a later set must fit in full before taking another leaf and food`(space: Int) {
        player.back = InvObj("obj.forestry_kit")
        kit[0] = InvObj(OAK)
        inv[0] = InvObj(OAK, 2)
        inv[1] = InvObj("obj.cooked_meat")
        inv[2] = InvObj("obj.cooked_meat")
        inv[3] = InvObj(RATION, Int.MAX_VALUE - 8 - space)
        use(amount = 2)
        advance(3)
        assertEquals(Int.MAX_VALUE - space, inv.count(RATION))
        assertEquals(1, inv.physicalCount(OAK))
        assertEquals(1, inv.count("obj.cooked_meat"))
        val before = inv.objs.toList()
        advance(3)
        assertEquals(before, inv.objs.toList())
        assertEquals(1, kit.physicalCount(OAK))
        assertEquals(511, cookingXp())
        assertTrue(player.weakQueueList.isEmpty)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 1])
    fun `an input disappearing during preparation cannot consume the other`(slot: Int) {
        inv[0] = InvObj(OAK)
        inv[1] = InvObj("obj.shark")
        use()
        events.subscribeUnbound(SkillingProductPrepareEvent::class.java) { inv[slot] = null }
        val remaining = inv[1 - slot]
        advance(3)
        assertEquals(remaining, inv[1 - slot])
        assertEquals(1, inv.occupiedSpace())
        assertEquals(0, cookingXp())
    }

    @ParameterizedTest
    @ValueSource(strings = ["stat.cooking", "stat.woodcutting"])
    fun `boosted levels are checked again before paying for a set`(skill: String) {
        inv[0] = InvObj(OAK)
        inv[1] = InvObj("obj.shark")
        val before = inv.objs.toList()
        player.statMap.setCurrentLevel(skill, 34)
        use()
        assertTrue(player.weakQueueList.isEmpty)
        player.statMap.setCurrentLevel(skill, 35)
        use()
        assertTrue(player.weakQueueList.isNotEmpty)
        player.statMap.setCurrentLevel(skill, 34)
        advance(3)
        assertEquals(before, inv.objs.toList())
        assertEquals(0, cookingXp())
    }

    @Test
    fun `unsupported food and moving players cannot start production`() {
        inv[0] = InvObj(OAK)
        val unsupported = listOf(
            "obj.raw_mantaray",
            "obj.blighted_mantaray",
            "obj.cooked_chicken_undead",
            "obj.cooked_rabbit",
        )
        for (food in unsupported) {
            inv[1] = InvObj(food)
            use()
            assertTrue(player.weakQueueList.isEmpty, food)
            assertEquals(InvObj(food), inv[1])
        }
        inv[1] = InvObj("obj.mantaray")
        player.routeDestination.add(player.coords.translateX(3))
        use()
        assertTrue(player.weakQueueList.isEmpty)
        assertEquals(1, inv.count(OAK))
        assertEquals(0, cookingXp())
    }

    private fun chop(
        loc: String = "loc.oaktree",
        logs: String? = null,
        bonus: Boolean = false,
        skill: String = "stat.woodcutting",
    ): SkillingAwardResult {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM()))
        val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, 0)
        val tree = BoundLocInfo(LocInfo(2, player.coords, entity), type)
        val item = logs?.let { checkNotNull(ServerCacheManager.getItem(it.asRSCM())) }
            ?: type.treeLogs
        val product = SkillingProduct(
            player, skill, item.internalName, grantsExperience = false,
            source = SkillingProductSource.Woodcutting(tree, item), isBonus = bonus,
        )
        return player.awardSkillingProduct(events, product)
    }

    private fun inventory(name: String): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory(name.asRSCM()))
        return Inventory(type, arrayOfNulls(type.size))
    }

    private fun fill() {
        for (slot in inv.indices) if (inv[slot] == null) inv[slot] = InvObj("obj.spade")
    }

    private fun use(first: Int = 0, second: Int = 1, amount: Int? = null) {
        fun type(slot: Int) = checkNotNull(ServerCacheManager.getItem(checkNotNull(inv[slot]).id))
        assertTrue(launcher.launch(player) {
            HeldUInteractions(events).interact(this, inv, type(first), first, type(second), second)
        })
        if (amount != null) {
            val coroutine = checkNotNull(player.activeCoroutine)
            player.ifCloseModal("interface.skillmulti", events)
            coroutine.resumeWith(ResumePauseButtonInput("component.skillmulti:a", amount))
        }
        processor.process(player)
    }

    private fun advance(ticks: Int) {
        repeat(ticks) {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            processor.process(player)
        }
    }

    private fun cookingXp() = player.statMap.getFineXP("stat.cooking") - initialXp

    companion object {
        private const val RATION = "obj.forestry_ration"
        private const val OAK = "obj.leaves_oak"
        private const val ATTACHMENT = "obj.forestry_secateurs_attachment"
        private val RESTORED = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
