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
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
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
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.region.Region
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MudfootEncountersTest {
    @Test
    fun `player tick aborts a pending defeat after respawn`() {
        val fixture = Fixture()
        fixture.respawnWithPendingDefeat()

        fixture.encounters.checkPlayer(fixture.player)

        fixture.assertAborted()
    }

    @Test
    fun `Mudfoot timer aborts a pending defeat after respawn`() {
        val fixture = Fixture()
        fixture.respawnWithPendingDefeat()

        fixture.encounters.tick(fixture.mudfoot())

        fixture.assertAborted()
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val fight = MudfootFight.Mage
        private val respawn = PlayerRespawnPoint.DEFAULT
        private val clock = MapClock(100)
        private val events = EventBus()
        private val collision = CollisionFlagMap()
        private val npcs = NpcList()
        private val storage = LocZoneStorage()
        private val npcRegistry = NpcRegistry(npcs, collision, events)
        private val regions =
            RegionRegistry(
                RegionListSmall(), RegionListLarge(), RegionListWorldEntity(),
                LocRegistryNormal(ZoneUpdateMap(), collision, storage), collision, storage,
                npcRegistry, ControllerRegistry(clock, ControllerList()), ZonePlayerActivityBitSet(),
            )
        private val regionRepo = RegionRepository(regions)
        private val context =
            ProtectedAccessContextFactory.empty().copy(
                getEventBus = { events },
                getCollision = { collision },
                getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
                getAreaChecker = { AreaChecker(regions, AreaIndex()) },
            )
        private val launcher =
            ProtectedAccessLauncher(mockk { every { create() } returns context })
        val player = Player().apply {
            client = mockk(relaxUnitFun = true)
            uuid = 1L
            slotId = 1
            assignUid()
            coords = fight.playerTile
            currentMapClock = clock.cycle
            processedMapClock = clock.cycle
            mudfootStage = MudfootStage.MAGE_BRIEFED
        }
        val encounters =
            MudfootEncounters(
                regionRepo, NpcRepository(clock, npcRegistry, npcs), mockk(), mockk(),
                mockk(relaxUnitFun = true), launcher, mockk(),
                AiPlayerInteractions(events, PlayerList().also { it[player.slotId] = player }),
                mockk(), mockk(), mockk(), mockk(), clock, collision,
            ).apply {
                quest = Quest(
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
        private val region = startFight()

        private fun startFight(): Region {
            for (tile in listOf(fight.playerTile, fight.outlawTile, fight.mudfootTile)) {
                val zone = ZoneKey.from(tile).toCoords()
                collision.allocateIfAbsent(zone.x, zone.z, zone.level)
            }
            assertTrue(launcher.launch(player) { with(encounters) { startFight(fight) } })
            repeat(6) {
                player.processedMapClock = ++player.currentMapClock
                player.activeCoroutine?.advance()
            }
            assertFalse(player.isAccessProtected)
            val region = checkNotNull(regions[player.coords])
            assertEquals(region.normal[fight.playerTile], player.coords)
            return region
        }

        fun mudfoot() = npcs.single { it.isVisType(fight.mudfootType) }

        fun respawnWithPendingDefeat() {
            player.delay(6)
            assertTrue(player.isAccessProtected)
            npcs.single { it.isVisType(fight.outlawType) }.hitpoints = 0
            encounters.tick(mudfoot())
            assertTrue(encounters.inFight(player))
            assertEquals(fight.playerTile.packed, player.mudfootReturnTile)
            regions.removeInactiveSmallRegions()
            assertTrue(regionRepo.isValid(region))

            player.coords = respawn
            player.currentMapClock += 6
            player.processedMapClock = player.currentMapClock
        }

        fun assertAborted() {
            assertFalse(encounters.inFight(player))
            assertTrue(npcs.none { it.isSlotAssigned })
            assertEquals(0, player.mudfootReturnTile)
            assertEquals(fight.entryVis, player.mudfootVis)
            assertEquals(fight.fightStage, player.mudfootStage)
            assertEquals(respawn, player.coords)
            regions.removeInactiveSmallRegions()
            assertFalse(regionRepo.isValid(region))
        }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
