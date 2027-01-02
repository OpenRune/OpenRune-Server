package org.rsmod.content.bosses.brutus

import dev.openrune.ServerCacheManager
import dev.openrune.types.util.UncheckedType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.plugin.StandardPvmDeathHook
import org.rsmod.api.death.plugin.UimPlayerDeathHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.GravestonesYaml
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.content.quest.area.lumbridge.idesofmilk.IdesOfMilkQuest
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@OptIn(InternalApi::class, UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BrutusDeathHookTest {
    private val clock = MapClock(100)
    private val objs = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))
    private val graved = mutableListOf<InvObj>()

    private val carried =
        listOf(
            InvObj("obj.abyssal_whip"),
            InvObj("obj.rune_platebody"),
            InvObj("obj.tzhaar_cape_fire"),
            InvObj("obj.lobster"),
            InvObj("obj.bronze_dagger"),
            InvObj("obj.feather", 200),
        )
    private val equipped = InvObj("obj.rune_scimitar")
    private val everything = (carried + equipped).toSet()

    private val player =
        Player().apply {
            client = mockk(relaxUnitFun = true)
            uuid = 1
            observerUUID = 1
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            carried.forEachIndexed { slot, obj -> inv.set(slot, obj)}
            worn.set(3, equipped)
        }

    private val session = mockk<InstanceSession> { every { key } returns "cowboss" }

    private val manager =
        mockk<InstanceManager> {
            every { sessionForPlayer(player) } returns session
            every { exitFor(player) } returns EXIT
            every { resolveCoord(session, any()) } answers
                {
                    CoordGrid(secondArg<Int>()).translate(COPY_X, COPY_Z)
                }
        }

    @Test
    fun `three items are kept and a grave on the real field takes the rest`() {
        die(PlayerGamemode.NORMAL) { lost -> emptyList<InvObj>().also { graved += lost } }

        assertEquals(3, held().size)
        assertTrue(ground(DEATH_TILE).isEmpty())
        assertEquals(everything.size, held().size + graved.size)
        assertEquals(everything, (held() + graved).toSet())
    }

    @Test
    fun `items the grave cannot hold drop on the real field`() {
        die(PlayerGamemode.NORMAL) { lost -> lost.drop(1).also { graved += lost.first() } }

        val dropped = ground(DEATH_TILE)
        assertEquals(everything.size, held().size + graved.size + dropped.size)
        assertEquals(everything, (held() + graved + dropped).toSet())
        assertTrue(ground(INSTANCE_TILE).isEmpty())
    }

    @Test
    fun `an ultimate ironman's whole pile drops at the exit`() {
        die(PlayerGamemode.ULTIMATE_IRONMAN) { error("An ultimate ironman has no grave.") }

        assertTrue(held().isEmpty())
        assertEquals(everything.size, ground(EXIT).size)
        assertEquals(everything, ground(EXIT).toSet())
        assertTrue(ground(INSTANCE_TILE).isEmpty())
    }

    private fun die(gamemode: Int, takeItems: (List<InvObj>) -> List<InvObj>) {
        val quest =
            mockk<IdesOfMilkQuest> { every { stage(player) } returns IdesOfMilkQuest.STAGE_COMPLETE }
        val hooks =
            setOf(
                StandardPvmDeathHook(),
                UimPlayerDeathHook(manager),
                BrutusDeathHook(manager, quest, mockk(relaxUnitFun = true)),
            )
        val grave =
            mockk<PlayerGraveHook> {
                every { store(player, INSTANCE_TILE, DeathGrave(DEATH_TILE), any()) } answers
                    {
                        takeItems(arg(3))
                    }
            }
        val config =
            mockk<ServerConfig> {
                every { gameplay } returns
                    GameplayConfig(gravestones = GravestonesYaml(enabled = true))
            }
        val market = mockk<MarketPrices>()
        every { market[any()] } returns null
        val drops =
            PlayerDeathDrops(
                clock,
                objs,
                market,
                GroundItemDropResolver(emptySet()),
                setOf(grave),
                config,
            )
        val context =
            PlayerDeathContext(
                player = player,
                coords = INSTANCE_TILE,
                inWilderness = false,
                wildernessLevel = 0,
                inRevenantCaves = false,
                inInstance = true,
                isSkulled = false,
                hasProtectItem = false,
                recentPvpDamage = false,
                gamemode = gamemode,
                killer = null,
            )
        val handling = PlayerDeathHandlingResolver(hooks, emptySet()).resolve(context)
        val result = drops.selectDrops(player, context, handling)
        drops.applyDrops(player, result, handling, context.coords)
    }

    private fun held(): List<InvObj> =
        player.inv.filterNotNull { true } + player.worn.filterNotNull { true }

    private fun ground(tile: CoordGrid): List<InvObj> =
        objs.findAll(tile).map { InvObj(it.type, it.count) }.toList()

    private companion object {
        private const val COPY_X = 3200
        private const val COPY_Z = 6400
        private val DEATH_TILE = CoordGrid(3262, 3291)
        private val INSTANCE_TILE = DEATH_TILE.translate(COPY_X, COPY_Z)
        private val EXIT = CoordGrid(3252, 3267)

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
        }
    }
}
