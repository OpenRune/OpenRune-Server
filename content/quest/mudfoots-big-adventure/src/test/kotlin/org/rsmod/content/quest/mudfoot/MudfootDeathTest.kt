package org.rsmod.content.quest.mudfoot

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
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
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.plugin.StandardPvmDeathHook
import org.rsmod.api.death.plugin.UimPlayerDeathHook
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.GravestonesYaml
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.Quest
import org.rsmod.content.quest.manager.QuestReward
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MudfootDeathTest {
    @Test
    fun `each fight places the grave and any overflow at its public entrance`() {
        for (fight in MudfootFight.entries) {
            val fixture = Fixture(fight)
            val food = InvObj("obj.shrimp", 1)
            fixture.player.inv.set(6, food)
            val grave = mockk<PlayerGraveHook>()
            every { grave.store(fixture.player, fixture.deathTile, any(), any()) } answers {
                val lost = arg<List<InvObj>>(3)
                assertEquals(fight.playerTile, thirdArg<DeathGrave>().coords)
                assertEquals(4, lost.size)
                assertTrue(food in lost)
                lost.take(1)
            }

            fixture.die(fixture.context(), grave = grave)

            assertEquals(3, fixture.player.inv.count(ITEM))
            assertEquals(1, fixture.groundItems())
            assertTrue(fixture.objs.findAll(fixture.deathTile).none())
        }
    }

    @Test
    fun `without gravestones lost items go outside and Protect Item keeps one more`() {
        val fixture = Fixture(MudfootFight.Ranger)

        fixture.die(fixture.context().copy(hasProtectItem = true), gravestones = false)

        assertEquals(4, fixture.player.inv.count(ITEM))
        assertEquals(2, fixture.groundItems())
        assertTrue(fixture.objs.findAll(fixture.deathTile).none())
    }

    @Test
    fun `an Ultimate Ironman can recover their private pile at the entrance`() {
        val fixture = Fixture(MudfootFight.Ranger)
        val other = player(2)

        fixture.die(fixture.context().copy(gamemode = PlayerGamemode.ULTIMATE_IRONMAN))

        assertEquals(0, fixture.player.inv.count(ITEM))
        assertEquals(6, fixture.groundItems())
        assertTrue(fixture.objs.findAll(fixture.deathTile).none())
        for (item in fixture.objs.findAll(fixture.entrance)) {
            assertTrue(item.isVisibleTo(fixture.player))
            assertTrue(item.neverBecomesPublic)
            assertFalse(item.isVisibleTo(other))
        }
    }

    @Test
    fun `deaths outside the owner's active scene keep the ordinary location`() {
        val fixture = Fixture(MudfootFight.Ranger)
        val outside = fixture.context().copy(coords = fixture.entrance)
        val visitor = fixture.context().copy(player = player(2))

        for (context in listOf(outside, visitor)) {
            val baseline = PlayerDeathHandlingResolver(fixture.rules, emptySet()).resolve(context)
            assertEquals(baseline, fixture.resolver.resolve(context))
        }
    }

    private class Fixture(fight: MudfootFight) {
        val entrance = fight.playerTile
        val player = player(1)
        val rules = setOf(StandardPvmDeathHook(), UimPlayerDeathHook(mockk<InstanceManager>()))
        private val clock = MapClock(100)
        private val events = EventBus()
        private val collision = CollisionFlagMap()
        private val npcs = NpcList()
        private val storage = LocZoneStorage()
        private val npcRegistry = NpcRegistry(npcs, collision, events)
        private val zoneUpdates = ZoneUpdateMap()
        val objs = ObjRepository(clock, ObjRegistry(zoneUpdates))
        private val regions =
            RegionRegistry(
                RegionListSmall(), RegionListLarge(), RegionListWorldEntity(),
                LocRegistryNormal(zoneUpdates, collision, storage), collision, storage,
                npcRegistry, ControllerRegistry(clock, ControllerList()), ZonePlayerActivityBitSet(),
            )
        private val access = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getCollision = { collision },
            getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
            getAreaChecker = { AreaChecker(regions, AreaIndex()) },
        )
        private val launcher = ProtectedAccessLauncher(mockk { every { create() } returns access })
        private val encounters = MudfootEncounters(
            RegionRepository(regions), NpcRepository(clock, npcRegistry, npcs), objs, mockk(),
            mockk(relaxUnitFun = true), launcher, mockk(relaxUnitFun = true),
            AiPlayerInteractions(events, PlayerList().also { it[player.slotId] = player }),
            mockk(), mockk(), mockk(), mockk(), clock, collision,
        ).apply { quest = mudfootQuest() }
        val resolver = PlayerDeathHandlingResolver(rules, setOf(MudfootDeathHook(encounters)))
        val deathTile = start(fight)

        private fun start(fight: MudfootFight): CoordGrid {
            player.coords = entrance
            player.currentMapClock = clock.cycle
            player.processedMapClock = clock.cycle
            for (tile in listOf(fight.playerTile, fight.outlawTile, fight.mudfootTile)) {
                val zone = ZoneKey.from(tile).toCoords()
                collision.allocateIfAbsent(zone.x, zone.z, zone.level)
            }
            assertTrue(launcher.launch(player) { with(encounters) { startFight(fight) } })
            repeat(6) {
                player.processedMapClock = ++player.currentMapClock
                player.activeCoroutine?.advance()
            }
            val region = checkNotNull(regions[player.coords])
            player.coords = region.normal[fight.playerTile.translateX(1)]
            return player.coords
        }

        fun context() = PlayerDeathContext(
            player = player,
            coords = deathTile,
            inWilderness = false,
            wildernessLevel = 0,
            inRevenantCaves = false,
            inInstance = false,
            isSkulled = false,
            hasProtectItem = false,
            recentPvpDamage = false,
            gamemode = PlayerGamemode.NORMAL,
            killer = null,
        )

        fun die(context: PlayerDeathContext, gravestones: Boolean = true, grave: PlayerGraveHook = mockk()) {
            repeat(6) { player.inv.set(it, InvObj(ITEM, 1))}
            val market = mockk<MarketPrices>()
            every { market[any()] } returns null
            val config = mockk<ServerConfig> {
                every { gameplay } returns GameplayConfig(gravestones = GravestonesYaml(enabled = gravestones))
            }
            val drops = PlayerDeathDrops(clock, objs, market, GroundItemDropResolver(emptySet()), setOf(grave), config)
            val handling = resolver.resolve(context)
            drops.applyDrops(player, drops.selectDrops(player, context, handling), handling, deathTile)
        }

        fun groundItems() = objs.findAll(entrance).sumOf { it.count }
    }

    companion object {
        private const val ITEM = "obj.bronze_dagger"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }

        private fun player(slot: Int) = Player().apply {
            client = mockk(relaxUnitFun = true)
            uuid = slot.toLong()
            observerUUID = uuid
            slotId = slot
            assignUid()
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
        }

        private fun mudfootQuest() = Quest(
            id = 186,
            key = "quest_mudfootsbigadventure",
            rowID = 0,
            displayName = "Mudfoot's Big Adventure",
            mapElement = null,
            startCoord = null,
            maxSteps = MudfootStage.COMPLETE,
            questPoints = 1,
            questVarp = "varp.mba_primary",
            questVarbit = "varbit.mba",
            rewards = QuestReward(),
            itemDisplay = ItemRewardDisplay("obj.iron_scimitar", zoom = 400, x = 78, y = 128),
        )
    }
}
