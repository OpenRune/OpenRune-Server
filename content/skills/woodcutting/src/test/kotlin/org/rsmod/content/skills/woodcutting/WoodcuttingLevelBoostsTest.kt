package org.rsmod.content.skills.woodcutting

import dev.openrune.ServerCacheManager
import dev.openrune.cache.MAPS
import dev.openrune.map.area.MapAreaDecoder
import dev.openrune.map.area.MapAreaDefinitions
import dev.openrune.map.util.InlineByteBuf
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ObjectServerType
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.controller.events.ControllerAIEvents
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.events.PlayerSkillRollEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.stat.PlayerSkillXP
import org.rsmod.api.player.stat.statRate
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.woodcutting.scripts.TreeCutting
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLastCut
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLocId
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Controller
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionLocOp
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WoodcuttingLevelBoostsTest {
    private val boosts = WoodcuttingLevelBoosts(areas)
    private val levels = InvisibleLevels(setOf(boosts))
    private val cutting = TreeCutting(XpModifiers(emptySet()), levels)
    private val oak = checkNotNull(ServerCacheManager.getObject("loc.oaktree".asRSCM()))
    private val tree = oakAt(CoordGrid(3200, 3200))

    @Test
    fun `guild follows both gates, the narrow crossing and only the upper redwood platforms`() {
        val player = Player()
        fun checkTile(x: Int, z: Int, expected: Int, level: Int = 0) {
            player.coords = CoordGrid(x, z, level)
            assertEquals(expected, bonus(player), player.coords.toString())
        }
        checkTile(1562, 3487, 0)
        checkTile(1563, 3487, 7)
        checkTile(1657, 3504, 7)
        checkTile(1658, 3504, 0)
        checkTile(1604, 3499, 7)
        checkTile(1604, 3477, 0)
        checkTile(1605, 3504, 0)
        checkTile(1611, 3489, 7)
        checkTile(1639, 3486, 0)
        checkTile(1589, 3472, 7)
        checkTile(1589, 3467, 0)
        checkTile(1627, 3515, 7)
        checkTile(1633, 3517, 0)
        for (level in 1..2) {
            checkTile(1570, 3479, 7, level)
            checkTile(1573, 3493, 7, level)
            checkTile(1581, 3496, 0, level)
        }
        checkTile(1570, 3480, 0, 3)
    }

    @Test
    fun `solo has no bonus and the same tree counts each simultaneous cutter up to ten`() {
        val players = List(12) { cutter(tree) }
        for ((count, expected) in listOf(1 to 0, 2 to 2, 9 to 9, 10 to 10, 12 to 10)) {
            val active = players.take(count)
            boosts.snapshot(tree, oak, active.asSequence())
            for (player in active.reversed()) assertEquals(expected, bonus(player))
            boosts.endTick()
        }
    }

    @Test
    fun `only connected cutters continuing a valid swing at the exact loc contribute`() {
        val player = cutter(tree)
        val others = listOf(
            cutter(tree).apply { clearInteraction() },
            cutter(tree).apply { interaction = op(tree, InteractionOp.Op1) },
            cutter(tree).apply { clientDisconnected.set(true) },
            cutter(tree).apply { pendingLogout = true },
            cutter(tree).apply { loggingOut = true },
            cutter(tree).apply { coords = coords.translateX(-5) },
            cutter(tree).apply { inv[0] = null },
            cutter(tree).apply { statMap.setCurrentLevel("stat.woodcutting", 14) },
            cutter(tree).apply { for (slot in 1 until 28) inv[slot] = InvObj("obj.logs") },
            cutter(oakAt(tree.coords.translateX(2))),
            cutter(oakAt(CoordGrid(tree.x, tree.z, 1))),
            cutter(tree.copy(entity = tree.entity.copy(id = "loc.tree".asRSCM()))),
        )
        boosts.snapshot(tree, oak, (others + player).asSequence())
        assertEquals(0, bonus(player))
    }

    @Test
    fun `guild replaces group boost and the grove exclusion stops at the grove`() {
        for ((coords, expected) in listOf(
            CoordGrid(1616, 3508) to 7,
            CoordGrid(3189, 2481) to 0,
            CoordGrid(3205, 2484) to 0,
            CoordGrid(3106, 2410) to 2,
        )) {
            val target = oakAt(coords)
            val player = cutter(target)
            boosts.snapshot(target, oak, sequenceOf(player, cutter(target)))
            assertEquals(expected, bonus(player), coords.toString())
        }
    }

    @Test
    fun `tree timer freezes the group before player turns and late cycle clears it`() {
        val first = cutter(tree)
        val second = cutter(tree)
        val locs = mockk<LocRepository>()
        val players = mockk<PlayerRepository>()
        val events = EventBus()
        val clock = MapClock(10)
        val controller = Controller("controller.woodcutting_tree_duration", tree.coords).apply {
            duration(45)
            treeLocId = tree.id
            treeLastCut = clock.cycle - 1
        }
        every { locs.findExact(tree.coords, oak) } returns
            LocInfo(tree.layer, tree.coords, tree.entity)
        every { players.findAll(ZoneKey.from(tree.coords), 1) } answers { sequenceOf(first, second) }
        with(Woodcutting(locs, mockk(), players, cutting, boosts, clock)) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        events.publish(ControllerAIEvents.Timer(controller))
        assertEquals(2, bonus(first))
        first.clearInteraction()
        assertEquals(2, bonus(second))
        events.publish(GameLifecycle.LateCycle)
        assertEquals(0, bonus(second))
        clock.tick()
        controller.treeLastCut = clock.cycle - 1
        events.publish(ControllerAIEvents.Timer(controller))
        assertEquals(0, bonus(second))
    }

    @Test
    @ResourceLock("PlayerSkillXP.eventBus")
    @OptIn(InternalApi::class)
    fun `cut roll adds the invisible bonus above 99 without unlocking trees or changing stats`() {
        val player = cutter(tree)
        val random = mockk<GameRandom> { every { randomDouble() } returns 1.0 }
        val context = ProtectedAccessContextFactory.empty().copy(getRandom = { random })
        val access = ProtectedAccess(player, GameCoroutine(), context)
        val chances = mutableListOf<Double>()
        val events = EventBus()
        events.subscribeUnbound(PlayerSkillRollEvents.Result::class.java) { chances += chance }

        fun checkRoll(target: BoundLocInfo, type: ObjectServerType, boost: Int) {
            player.currentMapClock += 4
            player.processedMapClock = player.currentMapClock
            val (low, high) = Woodcutting.cutSuccessRates(type, InvObj("obj.bronze_axe"))
            player.coords = target.coords.translateX(-1)
            player.interaction = op(target)
            player.actionDelay = player.currentMapClock
            player.skillAnimDelay = player.currentMapClock + 1
            chances.clear()
            with(cutting) {
                assertTrue(access.cutTick(target, type, { false }, {}))
            }
            assertEquals(player.statRate("stat.woodcutting", low, high, boost), chances.single())
            if (boost > 0) {
                assertTrue(chances.single() > player.statRate("stat.woodcutting", low, high, 0))
            }
            assertEquals(99, player.woodcuttingLvl)
        }

        val previous = PlayerSkillXP.eventBus
        PlayerSkillXP.eventBus = events
        try {
            boosts.snapshot(tree, oak, sequenceOf(player, cutter(tree)))
            checkRoll(tree, oak, 2)
            val normal = checkNotNull(ServerCacheManager.getObject("loc.tree".asRSCM()))
            checkRoll(tree.copy(entity = tree.entity.copy(id = normal.id)), normal, 0)
            val patch = tree.entity.copy(id = "loc.farming_tree_patch_1".asRSCM())
            checkRoll(tree.copy(entity = patch), oak, 0)
            checkRoll(oakAt(CoordGrid(1616, 3508)), oak, 7)
            player.statMap.setCurrentLevel("stat.woodcutting", 14)
            assertFalse(with(cutting) { access.canCut(oak) })
        } finally {
            PlayerSkillXP.eventBus = previous
        }
    }

    private fun oakAt(coords: CoordGrid): BoundLocInfo =
        BoundLocInfo(LocInfo(2, coords, LocEntity(oak.id, 10, 0)), oak)

    private fun op(tree: BoundLocInfo, op: InteractionOp = InteractionOp.Op3) =
        InteractionLocOp(op, tree, hasOpTrigger = true, hasApTrigger = false)

    private fun cutter(tree: BoundLocInfo) = Player().apply {
        coords = tree.coords.translateX(-1)
        interaction = op(tree)
        statMap.setCurrentLevel("stat.woodcutting", 99)
        inv = inventory("inv.inv", 28)
        worn = inventory("inv.worn", 14)
        inv[0] = InvObj("obj.bronze_axe")
    }

    private fun bonus(player: Player) = levels.get(player, "stat.woodcutting")

    private fun inventory(name: String, size: Int) =
        Inventory(checkNotNull(ServerCacheManager.getInventory(name.asRSCM())), arrayOfNulls(size))

    private companion object {
        lateinit var areas: AreaChecker

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            val index = AreaIndex()
            val squares = listOf(
                MapSquareKey(24, 54), MapSquareKey(25, 54),
                MapSquareKey(48, 37), MapSquareKey(49, 38), MapSquareKey(50, 38),
            )
            val cache = ServerCacheManager.init(revision)
            try {
                for (key in squares) {
                    val bytes = checkNotNull(cache.data(MAPS, key.id, 7))
                    MapAreaDefinitions.putAreas(index, key, MapAreaDecoder.decode(InlineByteBuf(bytes)))
                }
            } finally {
                cache.close()
            }
            areas = AreaChecker(mockk(), index)
        }
    }
}
