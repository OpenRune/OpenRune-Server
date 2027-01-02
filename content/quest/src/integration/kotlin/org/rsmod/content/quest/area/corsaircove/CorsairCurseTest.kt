package org.rsmod.content.quest.area.corsaircove

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CorsairCurseTest {
    @Test
    fun GameTestState.`the relic is only handed out and taken back when it is due`() = runQuest {
        player.curseStage = CurseStage.AT_THE_COVE
        player.curseArsen = CurseArsen.INTERVIEWED
        player.fillInv()
        talkThrough(player, TOCK)
        assertEquals(CurseArsen.INTERVIEWED, player.curseArsen)
        assertEquals(0, player.inv.count(OGRE_RELIC))

        player.clearInv()
        repeat(2) { talkThrough(player, TOCK) }
        assertEquals(CurseArsen.RELIC_TAKEN, player.curseArsen)
        assertEquals(1, player.inv.count(OGRE_RELIC))

        player.inv.set(5, InvObj(OGRE_RELIC, 1))
        talkThrough(player, TESS)
        assertEquals(CurseArsen.RELIC_RETURNED, player.curseArsen)
        assertEquals(1, player.inv.count(OGRE_RELIC))

        player.curseArsen = CurseArsen.REASSURED
        talkThrough(player, TESS)
        assertEquals(CurseArsen.REASSURED, player.curseArsen)
        assertEquals(1, player.inv.count(OGRE_RELIC))
    }

    @Test
    fun GameTestState.`killing Ithoi counts for his own opponent and is rewarded once`() =
        runQuest {
            val other = registerPlayer(HutRamp.BOTTOM, uuid = 77L)
            val mine = enterFight(player)
            val theirs = enterFight(other)
            assertNotSame(mine, theirs)

            mine.queueHit(player, delay = 1, type = HitType.Typeless, damage = mine.hitpoints)
            playUntil(player) { scenes[player] == null }
            assertEquals(CurseStage.ITHOI_SLAIN, player.curseStage)
            assertEquals(HutRamp.TOP, player.coords)
            assertEquals(CurseStage.KILL_ORDERED, other.curseStage)
            assertTrue(theirs.isSlotAssigned)

            repeat(2) { talkThrough(player, TOCK) }
            assertEquals(CurseStage.COMPLETE, player.curseStage)
            assertEquals(2, player.vars["varp.qp"])
        }

    @Test
    fun GameTestState.`logging out mid-fight returns the player to the foot of the ramp`() =
        runQuest {
            enterFight(player)
            eventBus.publish(SessionStateEvent.Logout(player))
            assertNull(scenes[player])

            eventBus.publish(SessionStateEvent.PrepareLogin(player))
            assertEquals(HutRamp.BOTTOM, player.coords)
            assertEquals(CurseStage.KILL_ORDERED, player.curseStage)

            val elsewhere = CoordGrid(6_500, 100)
            player.coords = elsewhere
            eventBus.publish(SessionStateEvent.PrepareLogin(player))
            assertEquals(elsewhere, player.coords)
        }

    @Test
    fun GameTestState.`items lost to Ithoi wait outside his hut`() = runQuest {
        val hook = IthoiDeathHook(scenes)
        assertNull(hook.handleDeath(player.death()))
        enterFight(player)
        val handling = checkNotNull(hook.handleDeath(player.death()))
        assertEquals(HutRamp.BOTTOM, handling.dropCoords)
        assertEquals(HutRamp.BOTTOM, handling.grave?.coords)
    }

    @Test
    fun GameTestState.`a copy of the hut is let go without anything left on its floor`() =
        runQuest {
            enterFight(player)
            val region = checkNotNull(scenes[player]).region
            val floor = player.coords
            dropArrow(floor)
            deps.worldQueues.add(3) { dropArrow(floor) }

            player.placeAt(HutRamp.BOTTOM)
            eventBus.publish(SessionStateEvent.Logout(player))
            assertEquals(0, deps.objRepo.findAll(floor).count())
            advance(15)
            assertEquals(0, region.toZoneList().sumOf { deps.objRepo.findAll(it).count() })
        }

    @Test
    fun GameTestState.`walking away from the last crewmate still rules out the theories`() =
        runQuest {
            player.curseStage = CurseStage.AT_THE_COVE
            player.curseIthoi = 1
            player.curseColin = CurseColin.REASSURED
            player.curseGnocci = CurseGnocci.REASSURED
            player.curseArsen = CurseArsen.RELIC_RETURNED
            val arsen = Npc("npc.corscurs_thief_sick", player.coords)
            player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(arsen))) }
            playUntil(player) { player.curseArsen == CurseArsen.REASSURED }
            player.ifClose(eventBus)
            advance()
            assertEquals(CurseStage.THEORIES_RULED_OUT, player.curseStage)
        }

    @Test
    fun GameTestState.`each cutscene ends on the real map with its progress saved`() = runQuest {
        val start = CoordGrid(2531, 2836)
        player.placeAt(start)
        player.curseStage = CurseStage.ITHOI_CHALLENGED
        playThrough(player) { with(deps.driftwood) { lightDriftwood() } }
        assertEquals(CurseStage.ITHOI_EXPOSED, player.curseStage)
        assertEquals(CoordGrid(2529, 2838), player.coords)

        val telescope = CoordGrid(2528, 2836, 1)
        player.placeAt(telescope)
        player.curseStage = CurseStage.AT_THE_COVE
        player.curseColin = CurseColin.INTERVIEWED
        playThrough(player) { with(deps.telescope) { useTelescope() } }
        assertEquals(CurseColin.TELESCOPE_USED, player.curseColin)
        assertEquals(telescope, player.coords)
        assertNull(player.npcViewDistance)

        player.curseIthoi = 1
        player.curseColin = 0
        talkThrough(player, "npc.corscurs_cabinboy")
        talkThrough(player, "npc.corscurs_cook")
        assertEquals(CurseColin.INTERVIEWED, player.curseColin)
        assertEquals(CurseGnocci.INTERVIEWED, player.curseGnocci)
        assertEquals(telescope, player.coords)
        assertEquals(0, player.curseReturnTile)
    }

    @Test
    fun GameTestState.`the spade in the sand goes to one player with room for it`() = runQuest {
        val sand = placeMapLoc(SAND, "loc.sand_withspade")
        val other = registerPlayer(SAND.translateX(3), uuid = 77L)
        player.placeAt(SAND.translateX(-1))

        player.fillInv()
        player.opLoc1(sand)
        advance(2)
        assertEquals(0, player.inv.count(SPADE))
        assertTrue(locExists(sand))

        player.clearInv()
        player.placeAt(other.coords)
        player.opLoc1(sand)
        other.opLoc1(sand)
        advance(5)
        assertEquals(1, player.inv.count(SPADE) + other.inv.count(SPADE))
        assertFalse(locExists(sand))

        val late = if (player.inv.count(SPADE) == 0) player else other
        advanceUntil({ locExists(sand) }, timeoutTicks = 20)
        assertEquals(0, late.inv.count(SPADE))
        late.opLoc1(sand)
        advance(2)
        assertEquals(1, late.inv.count(SPADE))
    }

    private lateinit var deps: Deps

    private val scenes: CurseScenes
        get() = deps.scenes

    private fun GameTestState.runQuest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            Deps::class,
            QuestBindings(),
            CorsairCurse::class,
            CorsairCurseScript::class,
            CaptainTock::class,
            TockAtSea::class,
            Tess::class,
            Arsen::class,
            Colin::class,
            Gnocci::class,
            NpcHitScript::class,
            WeaponAttackStylesScript::class,
        ) {
            deps = it
            it.music.load()
            player.placeAt(HutRamp.BOTTOM)
            body()
        }

    private fun GameTestScope.enterFight(player: Player): Npc {
        player.curseStage = CurseStage.KILL_ORDERED
        player.statMap.setBaseLevel("stat.hitpoints", 99.toByte())
        player.statMap.setCurrentLevel("stat.hitpoints", 99.toByte())
        player.withProtectedAccess { with(deps.fight) { enterFight() } }
        advance(2)
        val set = checkNotNull(scenes[player])
        return deps.npcs.first { it in set }
    }

    private fun dropArrow(tile: CoordGrid) {
        deps.objRepo.add("obj.bronze_arrow", tile, duration = 500, receiver = null)
    }

    private fun GameTestScope.talkThrough(player: Player, type: String) {
        val npc = Npc(type, player.coords)
        playThrough(player) { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
    }

    private fun GameTestScope.playThrough(
        player: Player,
        action: suspend ProtectedAccess.() -> Unit,
    ) {
        player.ifClose(eventBus)
        var finished = false
        player.withProtectedAccess {
            action()
            finished = true
        }
        playUntil(player) { finished }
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

    /** Clicks through every box on the way, always taking the first option. */
    private fun GameTestScope.playUntil(player: Player, done: () -> Boolean) {
        var ticks = 0
        while (!done()) {
            check(ticks++ < 1_000) { "Stuck at stage ${player.curseStage}, ${player.coords}." }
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
        val scenes: CurseScenes,
        val fight: IthoiFight,
        val driftwood: DriftwoodScene,
        val telescope: TelescopeScene,
        val music: MusicRepository,
        val npcs: NpcList,
        val objRepo: ObjRepository,
        val worldQueues: WorldQueueList,
    )

    private class QuestBindings : AbstractModule() {
        override fun configure() {
            install(CorsairCurseModule())
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        const val TOCK = "npc.corsair_captain_2ops"
        const val TESS = "npc.ogress_tess"
        const val SPADE = "obj.spade"

        val SAND = CoordGrid(0, 50, 50, 20, 20)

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
