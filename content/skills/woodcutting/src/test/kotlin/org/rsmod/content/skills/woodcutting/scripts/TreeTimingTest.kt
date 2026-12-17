package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.controller.events.ControllerAIEvents
import org.rsmod.api.player.events.interact.LocContentEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.controller.ControllerRepository
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.content.skills.woodcutting.WoodcuttingLevelBoosts
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeActivelyCutTicks
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.coroutine.suspension.GameCoroutineSimpleCompletion
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.client.NoopClient
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TreeTimingTest {
    @Test
    fun `first interaction with a usable axe counts and two cutters share a single tick`() {
        val f = Fixture("loc.oaktree")
        f.start(f.cutter(hasAxe = false))
        f.advance()
        assertNull(f.progress)

        f.start()
        f.advance()
        assertEquals(1, f.progress)
        val other = f.cutter()
        repeat(9) {
            f.swing()
            f.swing(other)
            f.advance()
        }
        assertEquals(10, f.progress)
        f.advance(4)
        assertEquals(6, f.progress)
        f.advance(6)
        assertNull(f.progress)
    }

    @Test
    fun `expired timer waits for success without accumulating negative time during failed rolls`() {
        val f = Fixture("loc.avium_oak_1")
        f.start()
        f.advance()
        f.chop(43)
        f.swing(success = true)
        f.assertStanding()
        f.advance()
        f.swing()
        f.assertStanding()
        f.advance(2)
        assertEquals(44, f.progress)
        f.swing(success = true)
        f.assertStanding()
        f.advance()
        f.swing(success = true)
        f.assertRespawn("loc.avium_oak_1_stump", 14)
    }

    @Test
    fun `timed trees fall on a successful boundary roll and respawn after the visible interval`() {
        fun checkTree(name: String, stump: String, duration: Int, respawn: Int) {
            val f = Fixture(name)
            f.start()
            f.advance()
            f.chop(duration - 1)
            f.swing(success = true)
            f.assertRespawn(stump, respawn)
        }

        checkTree("loc.hollow_tree", "loc.hollow_tree_stump", 60, 43)
        checkTree("loc.hollow_tree_big", "loc.hollow_tree_stump_big", 60, 43)
        checkTree("loc.yewtree_update2", "loc.yewtree_update2_stump", 190, 99)
    }

    @Test
    fun `single log trees use their matching stump for both extremes of the respawn roll`() {
        fun checkTree(name: String, stump: String, high: Boolean) {
            val f = Fixture(name)
            every { f.random.of(any<Int>(), any()) } answers {
                if (high) secondArg<Int>() else firstArg<Int>()
            }
            f.swing()
            f.assertStanding()
            f.swing(success = true)
            f.assertRespawn(stump, if (high) 98 else 59)
        }

        checkTree("loc.tree5", "loc.treestump2", high = false)
        checkTree("loc.avium_deadtree_1", "loc.avium_deadtree_stump_1", high = true)
        checkTree(
            "loc.prif_outside_tree_normal_2",
            "loc.prif_outside_tree_normal_2_stump",
            high = true,
        )
    }

    @Test
    fun `juniper depletes on one of sixteen successful rolls and never on a miss`() {
        val f = Fixture("loc.mature_juniper_tree")
        every { f.random.of(16) } returnsMany (15 downTo 0).toList()
        f.swing()
        repeat(15) {
            f.swing(success = true)
            f.assertStanding()
        }
        f.swing(success = true)
        assertEquals("loc.mature_juniper_tree_stump", f.visible)
    }

    private class Fixture(name: String) {
        private val type = checkNotNull(ServerCacheManager.getObject(name.asRSCM()))
        private val coords = CoordGrid(3200, 3200, 0)
        private val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, 1)
        private val tree = BoundLocInfo(LocInfo(LocLayerConstants.GROUND, coords, entity), type)
        private val events = EventBus()
        private val clock = MapClock(100)
        private val list = ControllerList()
        private val controllers = ControllerRepository(ControllerRegistry(clock, list), list)
        private val storage = LocZoneStorage()
        private val normal = LocRegistryNormal(ZoneUpdateMap(), CollisionFlagMap(), storage)
        private val locs = LocRepository(clock, LocRegistry(storage, normal, mockk()), mockk())
        private val lifecycle = EntityLifecycleProcess(
            mockk(relaxUnitFun = true), locs, mockk(relaxUnitFun = true), controllers,
        )
        private val overlays = mutableListOf<RunClientScript>()
        val random = mockk<GameRandom>()
        private val context = ProtectedAccessContextFactory.empty().copy(
            getRandom = { random },
            getLocInteractions = { mockk(relaxUnitFun = true) },
        )
        private val player = cutter()
        private var rolledLogs = false
        val progress get() = controllers.findExact(coords)?.treeActivelyCutTicks
        val visible get() = locs.findExact(coords, tree.shape)?.let {
            ServerCacheManager.getObject(it.id)?.internalName
        }

        init {
            val key = LocZoneKey(ZoneGrid.from(coords), tree.layer)
            storage.mapLocs[ZoneKey.from(coords), key] = entity
            player.client = object : Client<Any, Any> by NoopClient {
                override fun write(message: Any) {
                    if (message is RunClientScript) overlays += message
                }
            }
            val nearby = mockk<PlayerRepository>()
            every { nearby.findAll(any(), any()) } returns sequenceOf(player)
            val cutting = mockk<TreeCutting>()
            with(cutting) {
                every { any<ProtectedAccess>().canCut(type) } returns true
                every { any<ProtectedAccess>().cutTick(tree, type, any(), any()) } answers {
                    val depletes = arg<(Boolean) -> Boolean>(3)
                    val onDeplete = arg<() -> Unit>(4)
                    if (depletes(rolledLogs)) onDeplete()
                    true
                }
            }
            val boosts = WoodcuttingLevelBoosts(mockk(relaxed = true))
            with(Woodcutting(locs, controllers, nearby, cutting, boosts, clock)) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        fun cutter(hasAxe: Boolean = true) = Player().apply {
            val inventory = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
            val equipment = checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM()))
            inv = Inventory(inventory, arrayOfNulls(28))
            worn = Inventory(equipment, arrayOfNulls(14))
            statMap.setCurrentLevel("stat.woodcutting", 99)
            if (hasAxe) inv[0] = InvObj("obj.bronze_axe")
        }

        fun start(player: Player = this.player) =
            act(player, LocContentEvents.Op1(tree, tree, type, type.contentGroup))

        fun chop(ticks: Int) {
            repeat(ticks) {
                swing()
                advance()
            }
        }

        fun swing(player: Player = this.player, success: Boolean = false) {
            rolledLogs = success
            act(player, LocContentEvents.Op3(tree, tree, type, type.contentGroup))
        }

        @OptIn(InternalApi::class)
        private fun act(player: Player, op: LocContentEvents.Op) {
            player.currentMapClock = clock.cycle
            val access = ProtectedAccess(player, GameCoroutine(), context)
            val action: suspend () -> Unit = { assertTrue(events.publish(access, op)) }
            action.startCoroutine(GameCoroutineSimpleCompletion)
        }

        fun advance(ticks: Int = 1) {
            repeat(ticks) {
                clock.tick()
                lifecycle.process()
                controllers.findExact(coords)?.let {
                    assertTrue(events.publish(ControllerAIEvents.Timer(it)))
                }
            }
        }

        fun assertStanding() = assertEquals(type.internalName, visible)

        fun assertRespawn(stump: String, ticks: Int) {
            advance()
            assertNull(progress)
            assertEquals(stump, visible)
            val overlay = overlays.single().values
            assertEquals(stump.asRSCM(), overlay[1])
            assertEquals(ticks, overlay[4])
            advance(ticks - 1)
            assertEquals(stump, visible)
            advance()
            assertStanding()
        }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
