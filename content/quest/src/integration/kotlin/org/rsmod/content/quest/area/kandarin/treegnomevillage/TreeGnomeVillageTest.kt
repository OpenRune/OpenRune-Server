package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.invtx.set
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.AMULET
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.LOGS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORBS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_BREACHED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FETCH_LOGS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_TRACKERS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_WARLORD
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_LOGS_GIVEN
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_WARLORD_DEAD
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TreeGnomeVillageTest {
    @Test
    fun GameTestState.`montai takes six logs once and sets the coordinate`() = runQuest {
        player.setVarBit(PROGRESS, 0)
        player.opNpc1(npc("npc.king_bolren"))
        playUntil { player.stage == STAGE_STARTED && player.idle }
        assertEquals(MAZE_ENTRANCE, player.coords)

        player.carry(*Array(8) { LOGS })
        val montai = npc("npc.commander_montai")
        player.opNpc1(montai)
        playUntil { player.stage == STAGE_FETCH_LOGS && player.idle }
        player.opNpc1(montai)
        playUntil { player.stage == STAGE_LOGS_GIVEN && player.idle }
        assertEquals(2, player.inv.count(LOGS))
        player.opNpc1(montai)
        playUntil(option = 2) { player.stage == STAGE_FIND_TRACKERS && player.idle }
        assertEquals(2, player.inv.count(LOGS))
        assertTrue(player.strongholdX in 0..3)
    }

    @Test
    fun GameTestState.`only the right coordinate after all three trackers breaches the wall`() =
        runQuest {
            player.setVarBit(PROGRESS, STAGE_FIND_TRACKERS)
            player.strongholdX = 2
            player.placeAt(CoordGrid(2509, 3209, 0))
            clickBallista()
            playUntil(option = 3) { player.idle }
            assertEquals(STAGE_FIND_TRACKERS, player.stage)

            player.knowsHeight = true
            player.knowsY = true
            player.knowsX = true
            clickBallista()
            playUntil(option = 1) { player.idle }
            assertEquals(STAGE_FIND_TRACKERS, player.stage)
            clickBallista()
            playUntil(option = 3) { player.idle }
            assertEquals(STAGE_BREACHED, player.stage)
        }

    @Test
    fun GameTestState.`the chest holds one orb at a time and none after the king has it`() =
        runQuest {
            player.setVarBit(PROGRESS, STAGE_BREACHED)
            player.placeAt(CoordGrid(2506, 3258, 1))
            player.fillInv()
            searchChest()
            assertEquals(STAGE_BREACHED, player.stage)
            player.clearInv()
            repeat(2) { searchChest() }
            assertEquals(STAGE_ORB_FOUND, player.stage)
            assertEquals(1, player.inv.count(ORB))

            player.placeAt(NEAR_KING)
            player.opNpc1(npc("npc.king_bolren"))
            playUntil { player.stage == STAGE_FIND_WARLORD && player.idle }
            assertEquals(0, player.inv.count(ORB))
            player.placeAt(CoordGrid(2506, 3258, 1))
            searchChest()
            assertEquals(0, player.inv.count(ORB))
        }

    @Test
    fun GameTestState.`orbs drop only at their own stage and only once`() = runQuest { deps ->
        val commander = npc("npc.khazard_commander")
        val warlord = npc(KhazardWarlord.FIGHTER)
        val expected =
            mapOf(
                STAGE_FIND_TRACKERS to emptyList(),
                STAGE_BREACHED to listOf(ORB),
                STAGE_ORB_FOUND to listOf(ORB),
                STAGE_FIND_WARLORD to listOf(ORBS),
                STAGE_WARLORD_DEAD to listOf(ORBS),
                STAGE_COMPLETE to emptyList(),
            )
        for ((stage, orbs) in expected) {
            player.setVarBit(PROGRESS, stage)
            val dropped = listOf(commander, warlord).flatMap { deps.drops.drops(player, it) }
            assertEquals(orbs, dropped.map { it.obj })
            if (orbs.isEmpty()) continue
            player.carry(orbs.single())
            assertTrue(listOf(commander, warlord).all { deps.drops.drops(player, it).isEmpty() })
            player.clearInv()
        }
    }

    @Test
    fun GameTestState.`the warlord fights one player at a time and gives up when ignored`() =
        runQuest { deps ->
            player.setVarBit(PROGRESS, STAGE_FIND_WARLORD)
            val warlord = npc("npc.khazard_warlord")
            player.opNpc1(warlord)
            playUntil { deps.npcs.ownedBy(player).any() }
            assertEquals(1, player.vars["varbit.khazard_warlord_fighting"])
            assertEquals(7, player.vars["varbit.current_hint_arrow"])
            player.opNpc1(warlord)
            advance(3)
            playUntil { player.idle }
            assertEquals(1, deps.npcs.ownedBy(player).count())

            player.placeAt(MAZE_ENTRANCE)
            advance(60)
            assertEquals(0, deps.npcs.ownedBy(player).count())
            assertEquals(0, player.vars["varbit.khazard_warlord_fighting"])
            assertEquals(0, player.vars["varbit.current_hint_arrow"])
        }

    @Test
    fun GameTestState.`the ceremony trades the orbs for one amulet and completes the quest`() =
        runQuest {
            player.setVarBit(PROGRESS, STAGE_WARLORD_DEAD)
            player.carry(ORBS)
            val king = npc("npc.king_bolren")
            player.opNpc1(king)
            playUntil { player.treeOrbs == 1 }
            assertEquals(0, player.inv.count(ORBS))
            playUntil { player.treeOrbs == 2 }
            assertEquals(KING_SPOT, king.coords)
            playUntil { player.stage == STAGE_COMPLETE }
            assertEquals(2, player.treeOrbs)
            assertEquals(1, player.inv.count(AMULET))
            assertEquals(2, player.vars["varp.qp"])
            advance(4)
            player.ifClose()

            player.opNpc1(king)
            advance(3)
            playUntil { player.idle }
            assertEquals(1, player.inv.count(AMULET))
            player.clearInv()
            player.opNpc1(king)
            advance(3)
            playUntil { player.idle }
            assertEquals(1, player.inv.count(AMULET))
        }

    @Test
    fun GameTestState.`an interrupted ceremony still completes`() = runQuest {
        player.setVarBit(PROGRESS, STAGE_WARLORD_DEAD)
        player.carry(ORBS)
        val king = npc("npc.king_bolren")
        player.opNpc1(king)
        playUntil { player.treeOrbs == 1 }
        player.cancelActiveCoroutine()
        player.ifClose()
        advance(2)
        player.opNpc1(king)
        playUntil { player.stage == STAGE_COMPLETE }
        assertEquals(1, player.inv.count(AMULET))
    }

    private class Deps
    @Inject
    constructor(val drops: OrbDrops, val npcs: NpcList)

    private fun GameTestState.runQuest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            TreeGnomeVillageModule(),
            TreeGnomeVillageQuest::class,
            ElkoyEscort::class,
            KingBolren::class,
            GnomeBattlefield::class,
            KhazardStronghold::class,
            KhazardWarlord::class,
        ) { deps ->
            val oldPolicy = QuestRequirements.activePolicy()
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            try {
                player.placeAt(NEAR_KING)
                player.clearInv()
                body(deps)
            } finally {
                QuestRequirements.install(oldPolicy)
            }
        }

    private val Player.stage: Int
        get() = vars[PROGRESS]

    private val Player.idle: Boolean
        get() = !isAccessProtected && CONTINUE_BUTTONS.keys.none { ui.containsModal(it) }

    private fun Player.carry(vararg items: String) {
        items.forEachIndexed { slot, item -> inv.set(slot, InvObj(item, 1)) }
    }

    private fun GameTestScope.npc(npc: String): Npc =
        spawnNpc(player.coords.translateX(1), checkNotNull(ServerCacheManager.getNpc(npc)))

    private fun GameTestScope.clickBallista() {
        val ballista = bound("loc.catabow", CoordGrid(2508, 3210, 0))
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op2(ballista, ballista, ballista.type())))
        }
    }

    private fun GameTestScope.searchChest() {
        val chest = bound("loc.chestopen_khazard", CoordGrid(2506, 3259, 1))
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op1(chest, chest, chest.type())))
        }
        playUntil { player.idle }
    }

    private fun bound(loc: String, tile: CoordGrid): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, LocAngle.West.id)
        return BoundLocInfo(LocInfo(0, tile, entity), type)
    }

    private fun BoundLocInfo.type() = checkNotNull(ServerCacheManager.getObject(id))

    /** Clicks through every box on the way, always taking the same [option] in a menu. */
    private fun GameTestScope.playUntil(option: Int = 1, done: () -> Boolean) {
        var ticks = 0
        do {
            check(ticks++ < 200) { "Stuck at stage ${player.stage}, ${player.coords}." }
            val box = CONTINUE_BUTTONS.entries.firstOrNull { player.ui.containsModal(it.key) }
            if (box != null) {
                val choice = if (box.key == "interface.chatmenu") option else -1
                val modal = player.ui.modals.getComponent(UserInterface(box.key))
                player.ui.queueClose(checkNotNull(modal))
                player.resumeActiveCoroutine(ResumePauseButtonInput(box.value, choice))
            }
            advance()
        } while (!done())
    }

    private companion object {
        const val PROGRESS = "varbit.tree_gnome_village_progress"
        val NEAR_KING = CoordGrid(2541, 3170, 0)
        val KING_SPOT = CoordGrid(2542, 3169, 0)
        val MAZE_ENTRANCE = CoordGrid(2504, 3191, 0)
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
