package org.rsmod.content.quest.area.kandarin.grandtree

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.enums.NamedEnums.grand_tree_roots
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.events.interact.LocUDefaultEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BARK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ROCK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.SCROLL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_O
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_T
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_U
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TWIG_Z
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_BARK_GIVEN
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_TWIGS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEARCHING_ROOTS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRAPDOOR_OPEN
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

@Execution(ExecutionMode.SAME_THREAD)
class GrandTreeTest {
    @Test
    fun GameTestState.`twigs open the trapdoor only on their own pillars`() = runQuest { objRepo ->
        player.setVarBit("varbit.grand_tree_progress", STAGE_GOT_TWIGS)
        player.carry(TWIG_T to 1, TWIG_U to 1, TWIG_Z to 1, TWIG_O to 1)
        player.observerUUID = 1
        player.placeAt(CoordGrid(2486, 3466, 2))

        useOnPillar("loc.grandtree_pillart", 2485, TWIG_T)
        useOnPillar("loc.grandtree_pillart", 2485, TWIG_T)
        useOnPillar("loc.grandtree_pillarz", 2487, TWIG_U)
        useOnPillar("loc.grandtree_pillaro", 2488, TWIG_O)
        assertEquals(STAGE_GOT_TWIGS, player.stage)
        assertEquals(1, player.inv.count(TWIG_Z))
        assertEquals(1, objRepo.onPillars(TWIG_T))

        useOnPillar("loc.grandtree_pillarz", 2487, TWIG_Z)
        assertEquals(STAGE_GOT_TWIGS, player.stage)
        player.carry(TWIG_U to 1)
        useOnPillar("loc.grandtree_pillaru", 2486, TWIG_U)
        assertEquals(STAGE_TRAPDOOR_OPEN, player.stage)
        for (twig in listOf(TWIG_T, TWIG_Z, TWIG_O)) {
            assertEquals(0, player.inv.count(twig))
            assertEquals(0, objRepo.onPillars(twig))
        }
    }

    @Test
    fun GameTestState.`the king takes the plans once and only for all four twigs`() = runQuest {
        player.setVarBit("varbit.grand_tree_progress", STAGE_FOUND_PLANS)
        player.carry(*Array(28) { "obj.bones" to 1 })
        player.carry(PLANS to 1)
        val king = spawn(KING, player.coords.translateX(1))
        player.opNpc1(king)
        playUntil { player.idle }
        assertEquals(STAGE_FOUND_PLANS, player.stage)
        assertEquals(1, player.inv.count(PLANS))

        for (slot in 1..3) player.inv[slot] = null
        player.opNpc1(king)
        playUntil { player.stage == STAGE_GOT_TWIGS && player.idle }
        assertEquals(0, player.inv.count(PLANS))
        for (twig in TWIGS) assertEquals(1, player.inv.count(twig))
    }

    @Test
    fun GameTestState.`the rock lies under one root and ends the quest once`() = runQuest {
        player.setVarBit("varbit.grand_tree_progress", STAGE_SEARCHING_ROOTS)
        player.placeAt(CoordGrid(2444, 9880, 0))
        repeat(2) {
            searchRoots()
            assertEquals(1, player.inv.count(ROCK))
        }
        player.opNpc1(spawn(KING, player.coords.translateX(1)))
        playUntil { player.stage == STAGE_COMPLETE }
        advance(4)
        player.ifClose()
        assertEquals(0, player.inv.count(ROCK))
        assertEquals(5, player.vars["varp.qp"])
        searchRoots()
        assertEquals(0, player.inv.count(ROCK))
    }

    @Test
    fun GameTestState.`hazelmere trades one bark sample for one scroll`() = runQuest {
        player.setVarBit("varbit.grand_tree_progress", STAGE_STARTED)
        player.carry(BARK to 1)
        for (slot in 1 until 28) player.inv[slot] = InvObj("obj.bones", 1)
        player.placeAt(CoordGrid(2678, 3087, 1))
        val hazelmere = spawn("npc.grandtree_hazelmere", player.coords.translateX(1))
        repeat(2) {
            player.opNpc1(hazelmere)
            advance()
            playUntil { player.idle }
            assertEquals(STAGE_BARK_GIVEN, player.stage)
            assertEquals(0, player.inv.count(BARK))
            assertEquals(1, player.inv.count(SCROLL))
        }
        assertEquals(27, player.inv.count("obj.bones"))
    }

    private fun GameTestState.runQuest(body: GameTestScope.(ObjRepository) -> Unit) =
        runInjectedGameTest(
            ObjRepository::class,
            QuestModule,
            GrandTreeQuest::class,
            GrandTreeKing::class,
            GrandTreeHazelmere::class,
            GrandTreeWatchtower::class,
            GrandTreeDemon::class,
            GrandTreeRoots::class,
        ) { objRepo ->
            val oldPolicy = QuestRequirements.activePolicy()
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            try {
                player.placeAt(CoordGrid(2465, 9895, 0))
                player.clearInv()
                body(objRepo)
            } finally {
                QuestRequirements.install(oldPolicy)
            }
        }

    private fun GameTestScope.searchRoots() {
        for (root in grand_tree_roots.backing.entries) {
            val bound =
                bound(
                    "loc.largeroot_gnome",
                    checkNotNull(root.value),
                    LocShape.CentrepieceStraight,
                    LocAngle.West,
                )
            player.withProtectedAccess {
                check(eventBus.publish(this, LocEvents.Op1(bound, bound, bound.type())))
            }
            playUntil { player.idle }
        }
    }

    private fun GameTestScope.useOnPillar(loc: String, x: Int, twig: String) {
        val bound =
            bound(loc, CoordGrid(x, 3467, 2), LocShape.CentrepieceStraight, LocAngle.West)
        val item = checkNotNull(ServerCacheManager.getItem(twig.asRSCM(RSCMType.OBJ)))
        player.withProtectedAccess {
            val use = LocUDefaultEvents.OpType(bound, bound, bound.type(), item, invSlot = 0)
            check(eventBus.publish(this, use))
        }
        playUntil { player.idle }
    }

    private fun ObjRepository.onPillars(twig: String): Int {
        val type = twig.asRSCM(RSCMType.OBJ)
        return (2485..2488).sumOf { x ->
            findAll(CoordGrid(x, 3467, 2)).count { it.type == type }
        }
    }

    private val Player.stage: Int
        get() = vars["varbit.grand_tree_progress"]

    private val Player.idle: Boolean
        get() = !isAccessProtected && CONTINUE_BUTTONS.keys.none { ui.containsModal(it) }

    private fun Player.carry(vararg items: Pair<String, Int>) {
        items.forEachIndexed { slot, (item, count) -> inv[slot] = InvObj(item, count) }
    }

    private fun GameTestScope.spawn(npc: String, coords: CoordGrid): Npc =
        spawnNpc(coords, checkNotNull(ServerCacheManager.getNpc(npc)))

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

    /** The test scope already binds the npc op hooks that [GrandTreeModule] adds to. */
    private object QuestModule : AbstractModule() {
        override fun configure() {
            bind(GrandTreeQuest::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
        }
    }

    private companion object {
        const val KING = "npc.grandtree_narnode_1op"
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
