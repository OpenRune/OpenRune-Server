package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.plugin.StandardPvmDeathHook
import org.rsmod.api.death.plugin.UimPlayerDeathHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.GravestonesYaml
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class UimDeathDropsTest {
    @Test
    fun `a death without player combat leaves a pile only its owner ever sees`() {
        val deaths =
            listOf<(PlayerDeathContext) -> PlayerDeathContext>(
                { it },
                { it.copy(inInstance = true) },
                { it.copy(inWilderness = true) },
                { it.copy(inWilderness = true, inRevenantCaves = true) },
                { it.copy(inWilderness = true, inInstance = true) },
            )
        for (death in deaths) {
            for (gravestones in listOf(true, false)) {
                val f = Fixture(gravestones)
                val context = death(f.context)
                f.die(context)
                f.assertPile(context, visibleTo = f.player, hiddenFrom = listOf(f.other))
                f.advance(PlayerDeathDrops.DROP_DURATION_STANDARD - 1)
                f.assertPile(context, visibleTo = f.player, hiddenFrom = listOf(f.other))
                f.advance(1)
                assertTrue(f.ground().isEmpty(), "$context")
            }
        }
    }

    @Test
    fun `an instance death leaves the pile outside the instance`() {
        val f = Fixture()
        val context = f.context.copy(inInstance = true)
        f.die(context)
        assertEquals(EXIT, f.pile)
        f.assertPile(context, visibleTo = f.player, hiddenFrom = listOf(f.other))
    }

    @Test
    fun `an encounter's own recovery tile keeps the pile private`() {
        for (gravestones in listOf(true, false)) {
            val f = Fixture(gravestones)
            val encounter =
                object : PlayerDeathHook {
                    override val priority: Int = 10

                    override fun handleDeath(context: PlayerDeathContext) =
                        PlayerDeathDrops.ultimateIronmanPile(context.player, RECOVERY)
                }
            f.die(f.context, extraHooks = listOf(encounter))
            assertEquals(RECOVERY, f.pile)
            f.assertPile(f.context, visibleTo = f.player, hiddenFrom = listOf(f.other))
            f.advance(PlayerDeathDrops.DROP_DURATION_STANDARD - 1)
            f.assertPile(f.context, visibleTo = f.player, hiddenFrom = listOf(f.other))
        }
    }

    @Test
    fun `a killer's loot from an instance death lands outside the instance`() {
        for (inWilderness in listOf(false, true)) {
            val f = Fixture()
            val context =
                f.context.copy(inWilderness = inWilderness, inInstance = true, killer = f.killer)
            f.die(context)
            assertEquals(EXIT, f.pile)
            f.assertPile(context, visibleTo = f.killer, hiddenFrom = listOf(f.player, f.other))
        }
    }

    @Test
    fun `a killer receives every item before it turns public`() {
        for (inWilderness in listOf(false, true)) {
            for (recentPvp in listOf(false, true)) {
                val f = Fixture()
                val context =
                    f.context.copy(
                        inWilderness = inWilderness,
                        recentPvpDamage = recentPvp,
                        killer = f.killer,
                    )
                f.die(context)
                f.assertPile(
                    context,
                    visibleTo = f.killer,
                    hiddenFrom = listOf(f.player, f.other),
                )
                f.advance(PlayerDeathDrops.PVP_REVEAL_DELAY)
                for (obj in f.ground()) {
                    val privateSupply = inWilderness && obj.type == SUPPLY.id
                    assertEquals(!privateSupply, obj.isVisibleTo(f.other), "$obj $context")
                    assertTrue(obj.isVisibleTo(f.killer), "$obj $context")
                }
            }
        }
    }

    @Test
    fun `recent player damage without a known killer is not a private pile`() {
        for (inWilderness in listOf(false, true)) {
            val f = Fixture()
            val context = f.context.copy(inWilderness = inWilderness, recentPvpDamage = true)
            f.die(context)
            f.assertAccountedFor(context)
            for (obj in f.ground()) {
                val privateSupply = inWilderness && obj.type == SUPPLY.id
                assertEquals(!privateSupply, obj.isVisibleTo(f.other), "$obj $context")
            }
        }
    }

    @Test
    fun `dropping onto the pile neither reveals it nor shortens it`() {
        val f = Fixture()
        f.die(f.context)
        f.objs.add(COINS, TILE, duration = 300, receiver = f.player, count = 5, reveal = 100)
        f.objs.add(
            FEATHERS,
            TILE,
            duration = 300,
            receiver = f.player,
            count = 5,
            reveal = Int.MAX_VALUE,
        )
        assertEquals(CARRIED.getValue(COINS) + 5, f.groundCount(COINS))
        assertEquals(CARRIED.getValue(FEATHERS) + 5, f.groundCount(FEATHERS))
        f.advance(100)
        val shown = f.ground().single { it.isVisibleTo(f.other) }
        assertEquals(COINS.id to 5, shown.type to shown.count)
        f.advance(200)
        assertEquals(CARRIED.getValue(COINS), f.groundCount(COINS))
        assertEquals(CARRIED.getValue(FEATHERS) + 5, f.groundCount(FEATHERS))
        assertTrue(f.ground().none { it.isVisibleTo(f.other) })
    }

    @Test
    fun `other accounts keep their own death rules`() {
        val f = Fixture()
        val normal = f.context.copy(gamemode = PlayerGamemode.NORMAL, hasProtectItem = false)
        assertNull(UimPlayerDeathHook(mockk()).handleDeath(normal))
        val handlings =
            listOf(
                StandardPvmDeathHook().handleDeath(normal),
                WildernessDeathHook().handleDeath(normal.copy(inWilderness = true)),
            )
        for (handling in handlings) {
            assertEquals(3, handling?.keepCount)
            assertNotNull(handling?.grave)
        }
    }

    private class Fixture(private val gravestones: Boolean = true) {
        private val clock = MapClock(100)
        val objs = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))
        private val lifecycle =
            EntityLifecycleProcess(
                npcRepo = mockk(relaxed = true),
                locRepo = mockk(relaxed = true),
                objRepo = objs,
                conRepo = mockk(relaxed = true),
            )

        val player = player(104L)
        val other = player(105L)
        val killer = player(106L)

        val context =
            PlayerDeathContext(
                player = player,
                coords = TILE,
                inWilderness = false,
                wildernessLevel = 0,
                inRevenantCaves = false,
                inInstance = false,
                isSkulled = false,
                hasProtectItem = true,
                recentPvpDamage = false,
                gamemode = PlayerGamemode.ULTIMATE_IRONMAN,
                killer = null,
            )

        private val instances =
            mockk<InstanceManager>().also { every { it.exitFor(player) } returns EXIT }

        var pile: CoordGrid = TILE
            private set

        init {
            for ((slot, obj) in CARRIED.entries.withIndex()) {
                player.inv[slot] = InvObj(obj.key, obj.value)
            }
            player.worn[3] = InvObj(WORN, 1)
        }

        /** Resolves the hooks in both orders, since they share a priority across modules. */
        fun die(context: PlayerDeathContext, extraHooks: List<PlayerDeathHook> = emptyList()) {
            val hooks =
                extraHooks +
                    listOf(
                        UimPlayerDeathHook(instances),
                        StandardPvmDeathHook(),
                        WildernessDeathHook(),
                    )
            val handling = PlayerDeathHandlingResolver(hooks.toSet()).resolve(context)
            val reversed = PlayerDeathHandlingResolver(hooks.reversed().toSet()).resolve(context)
            assertEquals(handling, reversed)
            val areas = mockk<AreaChecker>()
            every { areas.inArea("area.wilderness", any()) } returns context.inWilderness
            val market = mockk<MarketPrices>()
            every { market[any()] } returns null
            val config = mockk<ServerConfig>()
            every { config.gameplay } returns
                GameplayConfig(gravestones = GravestonesYaml(enabled = gravestones))
            val drops =
                PlayerDeathDrops(
                    clock,
                    objs,
                    market,
                    GroundItemDropResolver(setOf(WildernessGroundItemHook(areas))),
                    setOf(mockk()),
                    config,
                )
            val result = drops.selectDrops(player, context, handling)
            drops.applyDrops(player, result, handling, context.coords)
            pile = handling.dropCoords ?: context.coords
        }

        fun advance(ticks: Int) {
            repeat(ticks) {
                clock.tick()
                lifecycle.process()
            }
        }

        fun ground(): List<Obj> = objs.findAll(pile).toList()

        fun groundCount(obj: String): Int = ground().filter { it.type == obj.id }.sumOf { it.count }

        fun assertPile(context: PlayerDeathContext, visibleTo: Player, hiddenFrom: List<Player>) {
            assertAccountedFor(context)
            for (obj in ground()) {
                assertTrue(obj.isVisibleTo(visibleTo), "$obj $context")
                assertFalse(hiddenFrom.any(obj::isVisibleTo), "$obj $context")
                assertTrue(obj.isOriginalOwner(player), "$obj $context")
                if (visibleTo === player) assertTrue(obj.neverBecomesPublic, "$obj $context")
            }
        }

        fun assertAccountedFor(context: PlayerDeathContext) {
            assertTrue(player.inv.filterNotNull { true }.isEmpty(), "$context")
            assertTrue(player.worn.filterNotNull { true }.isEmpty(), "$context")
            if (pile != TILE) assertTrue(objs.findAll(TILE).none(), "$context")
            val expected = (CARRIED + (WORN to 1)).mapKeys { it.key.id }
            val actual = ground().groupBy { it.type }.mapValues { (_, o) -> o.sumOf { it.count } }
            assertEquals(expected, actual, "$context")
        }

        private fun player(id: Long) =
            Player().apply {
                uuid = id
                observerUUID = id
                coords = TILE
                currentMapClock = 100
                inv = inventory("inv.inv", 28)
                worn = inventory("inv.worn", 14)
            }

        private fun inventory(type: String, size: Int) =
            Inventory(
                checkNotNull(ServerCacheManager.getInventory(type.asRSCM())),
                arrayOfNulls(size),
            )
    }

    private companion object {
        private val TILE = CoordGrid(3100, 3600, 0)
        private val EXIT = CoordGrid(3104, 3600, 0)
        private val RECOVERY = CoordGrid(3108, 3600, 0)
        private const val GEAR = "obj.rune_platebody"
        private const val SUPPLY = "obj.lobster"
        private const val COINS = "obj.coins"
        private const val FEATHERS = "obj.feather"
        private const val WORN = "obj.rune_scimitar"
        private val CARRIED =
            mapOf(
                GEAR to 1,
                "obj.tzhaar_cape_fire" to 1,
                SUPPLY to 1,
                COINS to 5000,
                FEATHERS to 200,
            )

        private val String.id: Int
            get() = asRSCM(RSCMType.OBJ)

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
