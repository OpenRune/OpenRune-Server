package org.rsmod.content.quest.area.asgarnia.icemountain

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class BelowIceMountainTest {
    @Test
    fun GameTestState.`the pillars alone win the fight and the reward is paid once`() = runQuest {
        player.atStage(BimStage.GUARDIAN_FIGHT)
        enterFight(player)
        val guardian = checkNotNull(scenes[player]?.guardian)

        minePillar(player, 0)
        advance(5)
        val afterFirst = guardian.hitpoints
        assertTrue(afterFirst in 28..30)
        minePillar(player, 0)
        advance(5)
        assertEquals(afterFirst, guardian.hitpoints)
        minePillar(player, 1)
        advance(5)
        minePillar(player, 2)
        advance(5)
        assertTrue(guardian.hitpoints in 4..10)
        assertEquals(BimStage.GUARDIAN_FIGHT, player.bimStage)
        minePillar(player, 3)
        playUntil(player) { player.bimStage == BimStage.COMPLETE }

        assertEquals(2_000, player.inv.count("obj.coins"))
        assertEquals(1, player.vars["varp.qp"])
        assertNull(scenes[player])

        repeat(2) {
            searchBag(player)
            advance(5)
        }
        assertEquals(2_000, player.inv.count("obj.coins"))
        assertEquals(1, player.vars["varp.qp"])
    }

    @Test
    fun GameTestState.`two players fight their own guardian`() = runQuest {
        val other = registerPlayer(BimRuins.OUTSIDE, uuid = 77L)
        player.atStage(BimStage.GUARDIAN_FIGHT)
        other.atStage(BimStage.GUARDIAN_FIGHT)
        enterFight(player)
        enterFight(other)
        val mine = checkNotNull(scenes[player])
        val theirs = checkNotNull(scenes[other])
        assertNotSame(mine.guardian, theirs.guardian)

        for (pillar in 0..3) {
            minePillar(player, pillar)
            advance(5)
        }
        playUntil(player) { player.bimStage == BimStage.COMPLETE }

        assertEquals(BimStage.GUARDIAN_FIGHT, other.bimStage)
        assertEquals(40, checkNotNull(theirs.guardian).hitpoints)
        assertTrue(checkNotNull(theirs.guardian).isSlotAssigned)
        assertEquals(0, other.inv.count("obj.coins"))
        assertNotNull(scenes[other])
    }

    @Test
    fun GameTestState.`logging out mid-fight returns the player outside to a fresh fight`() =
        runQuest {
            player.atStage(BimStage.GUARDIAN_FIGHT)
            enterFight(player)
            minePillar(player, 0)
            advance(5)
            eventBus.publish(SessionStateEvent.Logout(player))
            assertNull(scenes[player])

            eventBus.publish(SessionStateEvent.PrepareLogin(player))
            assertEquals(BimRuins.OUTSIDE, player.coords)
            assertEquals(0, player.bimReturnTile)
            assertEquals(BimStage.GUARDIAN_FIGHT, player.bimStage)

            enterFight(player)
            assertEquals(40, checkNotNull(scenes[player]?.guardian).hitpoints)
        }

    @Test
    fun GameTestState.`items lost to the guardian wait outside the private ruins`() = runQuest {
        val hook = BimDeathHook(scenes)
        player.atStage(BimStage.GUARDIAN_FIGHT)
        assertNull(hook.handleDeath(player.death()))

        enterFight(player)
        val handling = checkNotNull(hook.handleDeath(player.death()))
        assertEquals(BimRuins.OUTSIDE, handling.dropCoords)
        assertEquals(BimRuins.OUTSIDE, handling.grave?.coords)
        assertEquals(player, handling.dropReceiver)
    }

    @Test
    fun GameTestState.`another private area is none of this quest's business at login`() =
        runQuest {
            val elsewhere = CoordGrid(6_500, 100)
            player.coords = elsewhere
            eventBus.publish(SessionStateEvent.PrepareLogin(player))
            assertEquals(elsewhere, player.coords)
        }

    @Test
    fun GameTestState.`a full inventory leaves the reward in the bag for later`() = runQuest {
        player.atStage(BimStage.GUARDIAN_DEAD)
        player.fillInv(InvObj("obj.bronze_pickaxe", 1))
        searchBag(player)
        advance(3)
        assertEquals(BimStage.GUARDIAN_DEAD, player.bimStage)
        assertEquals(0, player.bimClaimedReward)

        player.inv.set(5, null)
        searchBag(player)
        advance(3)
        assertEquals(BimStage.COMPLETE, player.bimStage)
        assertEquals(1, player.bimClaimedReward)
        assertEquals(2_000, player.inv.count("obj.coins"))
    }

    @Test
    fun GameTestState.`the break-in carries the player through to the fight`() = runQuest {
        player.atStage(BimStage.ENTRANCE_CUTSCENE)
        player.withProtectedAccess { deps.entrance.play(this) }
        playUntil(player) { scenes[player]?.guardian != null }
        assertEquals(BimStage.GUARDIAN_FIGHT, player.bimStage)
        assertEquals(BimCheckal.INSIDE, player.bimCheckal)
        assertEquals(BimBurntof.INSIDE, player.bimBurntof)
        assertEquals(BimMarley.INSIDE, player.bimMarley)
    }

    @Test
    fun GameTestState.`leaving during Marley's all-clear replays the betrayal from the door`() =
        runQuest {
            player.atStage(BimStage.INSIDE_CUTSCENE)
            openDoor(player)
            playUntil(player) { player.bimStage == BimStage.GUARDIAN_FIGHT }
            assertNotNull(scenes[player])
        }

    @Test
    fun GameTestState.`training charges once and runs the player across town`() = runQuest {
        player.atStage(BimStage.RECRUITING)
        player.coords = CoordGrid(3075, 3420)
        player.inv.set(0, InvObj("obj.coins", 25))
        var trained = false
        player.withProtectedAccess { trained = deps.workout.play(this, fee = 10) }
        var last = player.coords
        var ticksRunning = 0
        playUntil(player) {
            if (last.chebyshevDistance(player.coords) == 2) {
                ticksRunning++
            }
            last = player.coords
            trained
        }
        assertTrue(ticksRunning >= 80) { "Ran for only $ticksRunning ticks." }
        assertEquals(15, player.inv.count("obj.coins"))
        assertEquals(1, player.bimWorkoutCount)
        assertNull(scenes[player])
    }

    @Test
    fun GameTestState.`winning over Burntof recruits him`() = runQuest {
        player.atStage(BimStage.RECRUITING)
        player.bimBurntof = BimBurntof.RPS_ACCEPTED
        player.withProtectedAccess { deps.rps.play(this) }
        playUntil(player) { scenes[player] == null && player.bimStage > BimStage.RECRUITING }
        assertEquals(BimBurntof.RECRUITED, player.bimBurntof)
        assertEquals(BimStage.ONE_RECRUITED, player.bimStage)
    }

    @Test
    fun GameTestState.`a swap takes and gives everything or nothing`() = runQuest {
        val sandwich = listOf("obj.bread", "obj.cooked_meat")

        player.clearInv()
        player.inv.set(0, InvObj("obj.bread", 1))
        assertFalse(BimRecruiting.swap(player, sandwich, SANDWICH))
        assertEquals(1, player.inv.count("obj.bread"))

        player.fillInv(InvObj("obj.knife", 1))
        player.inv.set(0, InvObj("obj.bread", 1))
        player.inv.set(1, InvObj("obj.cooked_meat", 1))
        assertTrue(BimRecruiting.swap(player, sandwich, SANDWICH))
        assertEquals(0, player.inv.count("obj.bread"))
        assertEquals(0, player.inv.count("obj.cooked_meat"))
        assertEquals(1, player.inv.count(SANDWICH))
        assertFalse(BimRecruiting.swap(player, sandwich, SANDWICH))

        player.fillInv(InvObj("obj.knife", 1))
        player.inv.set(0, InvObj("obj.coins", 2))
        assertFalse(BimRecruiting.swap(player, listOf("obj.coins"), "obj.cabbage"))
        assertEquals(2, player.inv.count("obj.coins"))
        player.inv.set(0, InvObj("obj.coins", 1))
        assertTrue(BimRecruiting.swap(player, listOf("obj.coins"), "obj.cabbage"))
        assertEquals(1, player.inv.count("obj.cabbage"))
    }

    private lateinit var deps: Deps

    private val scenes: BimScenes
        get() = deps.scenes

    private fun GameTestState.runQuest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            Deps::class,
            QuestBindings(),
            BelowIceMountain::class,
            BelowIceMountainScript::class,
            NpcHitScript::class,
        ) {
            deps = it
            it.music.load()
            player.placeAt(BimRuins.OUTSIDE)
            body()
        }

    private fun Player.atStage(stage: Int) {
        bimStage = stage
        statMap.setBaseLevel("stat.mining", 60.toByte())
        statMap.setCurrentLevel("stat.mining", 60.toByte())
        statMap.setBaseLevel("stat.hitpoints", 99.toByte())
        statMap.setCurrentLevel("stat.hitpoints", 99.toByte())
        inv.set(27, InvObj("obj.bronze_pickaxe", 1))
    }

    private fun Player.death() =
        PlayerDeathContext(
            player = this,
            coords = coords,
            inWilderness = false,
            wildernessLevel = -1,
            inRevenantCaves = false,
            inInstance = false,
            isSkulled = false,
            hasProtectItem = false,
            recentPvpDamage = false,
            gamemode = 0,
            killer = null,
        )

    private fun GameTestScope.enterFight(player: Player) {
        openDoor(player)
        playUntil(player) { scenes[player]?.guardian != null }
        advance(2)
    }

    private fun GameTestScope.openDoor(player: Player) =
        useLoc(player, "loc.bim_door", BimRuins.OUTSIDE)

    private fun GameTestScope.searchBag(player: Player) =
        useLoc(player, "loc.bim_willows_bag", BimRuins.BAG)

    private fun GameTestScope.minePillar(player: Player, index: Int) {
        val tile = checkNotNull(scenes[player])[BimRuins.PILLARS.keys.elementAt(index)]
        playUntil(player) { !player.isAccessProtected }
        useLoc(player, BimRuins.PILLAR, tile)
    }

    private fun GameTestScope.useLoc(player: Player, loc: String, tile: CoordGrid) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, LocAngle.West.id)
        val bound = BoundLocInfo(LocInfo(layer = 2, coords = tile, entity = entity), type)
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op1(bound, bound, type)))
        }
    }

    /** Clicks through every box on the way, always taking the first option. */
    private fun GameTestScope.playUntil(player: Player, done: () -> Boolean) {
        var ticks = 0
        while (!done()) {
            check(ticks++ < 1_000) { "Stuck at stage ${player.bimStage}, ${player.coords}." }
            val box = CONTINUE_BUTTONS.entries.firstOrNull { player.ui.containsModal(it.key) }
            if (box != null) {
                val option = if (box.key == "interface.chatmenu") 1 else -1
                player.resumeActiveCoroutine(ResumePauseButtonInput(box.value, option))
            }
            advance()
        }
    }

    class Deps
    @Inject
    constructor(
        val scenes: BimScenes,
        val entrance: BimEntranceScene,
        val workout: BimWorkout,
        val rps: BimRps,
        val music: MusicRepository,
    )

    private class QuestBindings : AbstractModule() {
        override fun configure() {
            install(BelowIceMountainModule())
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        val CONTINUE_BUTTONS =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
                "interface.objectbox" to "component.objectbox:universe",
                "interface.chatmenu" to "component.chatmenu:options",
            )
    }
}
