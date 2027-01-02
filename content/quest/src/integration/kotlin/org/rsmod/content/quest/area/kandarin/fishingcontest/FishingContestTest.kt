package org.rsmod.content.quest.area.kandarin.fishingcontest

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.CARP
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.COINS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.GARLIC
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.PASS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.ROD
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SARDINE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.TROPHY
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.WORM
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_PIPES
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WILLOW
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WON
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class FishingContestTest {
    @Test
    fun GameTestState.`garlic, worms and a rod win the trophy and open the tunnel once`() = runQuest {
        player.carry(PASS to 1, COINS to 5, WORM to 10, ROD to 1)
        player.setVarBit("varbit.fishingcompo_garlicpipe", 1)
        player.opNpc1(bonzo())
        playUntil { player.stage == STAGE_PIPES && player.idle }
        assertEquals(0, player.inv.count(COINS))

        player.placeAt(CoordGrid(2637, 3443, 0))
        player.opNpc1(spawn("npc.0_41_53_sinisterfishspot", CoordGrid(2637, 3444, 0)))
        playUntil { player.stage == STAGE_WON && player.idle }
        assertEquals(7, player.inv.count(WORM))
        assertEquals(0, player.inv.count(CARP))
        assertEquals(1, player.inv.count(TROPHY))
        assertFalse(player.contestPaid)

        player.placeAt(TOP_OF_STAIRS)
        val dwarf = spawn("npc.tunnel_dwarf1", TOP_OF_STAIRS.translateX(1))
        clickLoc("loc.tunnelstairstop", CoordGrid(2820, 3484, 0))
        playUntil { player.idle }
        assertEquals(TOP_OF_STAIRS, player.coords)

        player.opNpc1(dwarf)
        playUntil { player.stage == STAGE_COMPLETE }
        advance(4)
        assertTrue(player.ui.containsModal("interface.questscroll"))
        assertFalse(player.ui.containsModal("interface.chat_left"))
        player.ifClose()
        assertEquals(0, player.inv.count(TROPHY))
        assertEquals(1, player.vars["varp.qp"])

        player.opNpc1(dwarf)
        advance(3)
        playUntil { player.idle }
        assertEquals(1, player.vars["varp.qp"])

        clickLoc("loc.tunnelstairstop", CoordGrid(2820, 3484, 0))
        advance(3)
        assertEquals(CoordGrid(2820, 9882, 0), player.coords)
    }

    @Test
    fun GameTestState.`three sardines lose the contest and cost the entrance fee`() = runQuest {
        player.carry(PASS to 1, COINS to 10, WORM to 10, ROD to 1)
        player.opNpc3(bonzo())
        playUntil { player.stage == STAGE_WILLOW && player.idle }

        player.placeAt(CoordGrid(2630, 3434, 0))
        player.opNpc1(spawn("npc.0_41_53_compofishspot", CoordGrid(2630, 3435, 0)))
        playUntil { player.stage == STAGE_STARTED && player.idle }
        assertEquals(0, player.inv.count(SARDINE))
        assertEquals(7, player.inv.count(WORM))
        assertEquals(5, player.inv.count(COINS))
        assertEquals(0, player.contestCatches)
        assertFalse(player.contestPaid)
    }

    @Test
    fun GameTestState.`garlic moves a paid player to the pipes and is used once`() = runQuest {
        bonzo()
        spawn("npc.sinister_stranger", CoordGrid(2638, 3444, 0))
        player.carry(GARLIC to 1, GARLIC to 1)
        player.setVarBit("varbit.fishing_contest_progress", STAGE_WILLOW)
        player.contestPaid = true
        player.contestCatches = 2
        player.placeAt(CoordGrid(2638, 3445, 0))
        repeat(2) {
            useGarlicOnPipe()
            advance(2)
            playUntil { player.idle }
        }
        assertEquals(STAGE_PIPES, player.stage)
        assertEquals(1, player.inv.count(GARLIC))
        assertEquals(0, player.contestCatches)
    }

    @Test
    fun GameTestState.`the gate needs a pass on the way in and forfeits on the way out`() = runQuest {
        bonzo()
        spawn("npc.morris", CoordGrid(2643, 3440, 0))
        val inside = CoordGrid(2642, 3442, 0)
        val outside = CoordGrid(2643, 3442, 0)
        player.setVarBit("varbit.fishing_contest_progress", STAGE_STARTED)

        player.placeAt(outside)
        clickLoc("loc.fishinggateclosedl", inside)
        playUntil { player.idle }
        assertEquals(outside, player.coords)

        player.carry(PASS to 1)
        clickLoc("loc.fishinggateclosedl", inside)
        playUntil { player.idle }
        assertEquals(inside, player.coords)

        player.setVarBit("varbit.fishing_contest_progress", STAGE_PIPES)
        player.contestPaid = true
        clickLoc("loc.fishinggateclosedl", inside)
        playUntil { player.idle }
        assertEquals(outside, player.coords)
        assertEquals(STAGE_STARTED, player.stage)
        assertFalse(player.contestPaid)
    }

    private fun GameTestState.runQuest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            FishingContestQuest::class,
            FishingContestModule(),
            FishingContestQuest::class,
            FishingContestBonzo::class,
            FishingContestFishing::class,
            FishingContestGate::class,
            FishingContestPipe::class,
            FishingContestTunnel::class,
        ) {
            val oldPolicy = QuestRequirements.activePolicy()
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            try {
                player.placeAt(CoordGrid(2640, 3437, 0))
                player.clearInv()
                player.setVarBit("varbit.fishing_contest_progress", STAGE_STARTED)
                body()
            } finally {
                QuestRequirements.install(oldPolicy)
            }
        }

    private val Player.stage: Int
        get() = vars["varbit.fishing_contest_progress"]

    private val Player.idle: Boolean
        get() = !isAccessProtected && CONTINUE_BUTTONS.keys.none { ui.containsModal(it) }

    private fun Player.carry(vararg items: Pair<String, Int>) {
        items.forEachIndexed { slot, (item, count) -> inv.set(slot, InvObj(item, count))}
    }

    private fun GameTestScope.bonzo(): Npc = spawn("npc.bonzo", CoordGrid(2641, 3437, 0))

    private fun GameTestScope.spawn(npc: String, coords: CoordGrid): Npc =
        spawnNpc(coords, checkNotNull(ServerCacheManager.getNpc(npc)))

    private fun GameTestScope.clickLoc(loc: String, tile: CoordGrid) {
        val bound = bound(loc, tile, LocShape.WallStraight, LocAngle.East)
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op1(bound, bound, bound.type())))
        }
    }

    private fun GameTestScope.useGarlicOnPipe() {
        val bound =
            bound(
                "loc.garlicpipe",
                CoordGrid(2638, 3446, 0),
                LocShape.WallDecorStraightNoOffset,
                LocAngle.North,
            )
        val garlic = checkNotNull(ServerCacheManager.getItem(GARLIC.asRSCM(RSCMType.OBJ)))
        player.withProtectedAccess {
            check(
                eventBus.publish(this, LocUEvents.Ap(bound, bound, bound.type(), garlic, invSlot = 0))
            )
        }
    }

    private fun bound(loc: String, tile: CoordGrid, shape: LocShape, angle: LocAngle): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        return BoundLocInfo(LocInfo(0, tile, LocEntity(type.id, shape.id, angle.id)), type)
    }

    private fun BoundLocInfo.type() = checkNotNull(ServerCacheManager.getObject(id))

    /** Clicks through every box on the way, always taking the first option. */
    private fun GameTestScope.playUntil(done: () -> Boolean) {
        var ticks = 0
        do {
            check(ticks++ < 200) { "Stuck at stage ${player.stage}, ${player.coords}." }
            val box = CONTINUE_BUTTONS.entries.firstOrNull { player.ui.containsModal(it.key) }
            if (box != null) {
                val option = if (box.key == "interface.chatmenu") 1 else -1
                val modal = player.ui.modals.getComponent(UserInterface(box.key))
                player.ui.queueClose(checkNotNull(modal))
                player.resumeActiveCoroutine(ResumePauseButtonInput(box.value, option))
            }
            advance()
        } while (!done())
    }

    private companion object {
        val TOP_OF_STAIRS = CoordGrid(2820, 3486, 0)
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
