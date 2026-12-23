package org.rsmod.content.quest.area.rimmington.skippy

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.interact.NpcUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.CURE
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.STAGE_DAMP
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.STAGE_HUNGOVER
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.STAGE_SOBER
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.TEA
import org.rsmod.content.quest.area.rimmington.skippy.SkippyAndTheMogres.Companion.WATER
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SkippyItemsTest {
    @Test
    fun GameTestState.`each cure is taken once and only at its own stage`() = runMiniquest { deps ->
        val skippy = spawnNpc(CoordGrid(2979, 3195), checkNotNull(ServerCacheManager.getNpc("npc.multi_skippy")))
        player.placeAt(CoordGrid(2979, 3194))
        player.fillInv(InvObj("obj.spade"))
        for ((slot, item) in listOf(WATER, WATER, TEA, TEA, CURE, CURE).withIndex()) {
            player.inv[slot] = InvObj(item)
        }

        give(deps, skippy, slot = 4)
        give(deps, skippy, slot = 2)
        assertEquals(0, stage)

        give(deps, skippy, slot = 0)
        assertEquals(STAGE_DAMP, stage)
        give(deps, skippy, slot = 1)
        assertHeld(water = 1, buckets = 1, tea = 2, cure = 2)

        give(deps, skippy, slot = 2)
        assertEquals(STAGE_HUNGOVER, stage)
        give(deps, skippy, slot = 3)
        assertHeld(water = 1, buckets = 1, tea = 1, cure = 2)

        give(deps, skippy, slot = 4)
        assertEquals(STAGE_SOBER, stage)
        give(deps, skippy, slot = 5)
        assertHeld(water = 1, buckets = 1, tea = 1, cure = 1)
        assertEquals(22, player.inv.count("obj.spade"))
    }

    @Test
    fun GameTestState.`one explosive buys one mogre and refusals keep it`() = runMiniquest { deps ->
        val spot = placeMapLoc(CoordGrid(2982, 3113), "loc.ominous_fishing_spot_a")
        val mogres = { deps.npcs.ownedBy(player).count { it.type.gameval == MogreLure.MOGRE } }
        player.clearInv()
        player.inv[0] = InvObj(MogreLure.EXPLOSIVE, 5)
        player.placeAt(CoordGrid(2982, 3119))

        hurl(deps, spot)
        assertEquals(5, player.inv.count(MogreLure.EXPLOSIVE))

        player.setVarBit("varbit.skippy_state", STAGE_SOBER)
        player.placeAt(CoordGrid(2982, 3115))
        hurl(deps, spot)
        assertEquals(5, player.inv.count(MogreLure.EXPLOSIVE))
        assertEquals(0, mogres())

        player.placeAt(CoordGrid(2982, 3119))
        hurl(deps, spot)
        assertEquals(4, player.inv.count(MogreLure.EXPLOSIVE))
        assertEquals(1, mogres())
        hurl(deps, spot)
        assertEquals(4, player.inv.count(MogreLure.EXPLOSIVE))
        assertEquals(1, mogres())

        player.placeAt(CoordGrid(2982, 3150))
        advance(ticks = 11)
        assertEquals(0, mogres())
    }

    private fun GameTestState.runMiniquest(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, null, SkippyAndTheMogres::class, MogreLure::class) {
            val policy = QuestRequirements.activePolicy()
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            try {
                block(it)
            } finally {
                QuestRequirements.install(policy)
            }
        }

    private fun GameTestScope.give(deps: Deps, npc: Npc, slot: Int) {
        val item = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))
        player.withProtectedAccess {
            deps.npcU.interactOp(this, npc, inv, slot, npc.visType, item)
        }
        finishDialogue()
    }

    private fun GameTestScope.hurl(deps: Deps, spot: BoundLocInfo) {
        val type = checkNotNull(ServerCacheManager.getObject(spot.id))
        val item = checkNotNull(ServerCacheManager.getItem(MogreLure.EXPLOSIVE))
        player.withProtectedAccess {
            deps.locU.interactAp(this, spot, spot, type, item, inv, 0)
        }
        finishDialogue()
    }

    private fun GameTestScope.assertHeld(water: Int, buckets: Int, tea: Int, cure: Int) {
        assertEquals(water, player.inv.count(WATER))
        assertEquals(buckets, player.inv.count("obj.bucket_empty"))
        assertEquals(tea, player.inv.count(TEA))
        assertEquals(cure, player.inv.count(CURE))
    }

    private val GameTestScope.stage: Int
        get() = player.vars["varbit.skippy_state"]

    private fun GameTestScope.finishDialogue() {
        repeat(DIALOGUE_STEPS) {
            val ui = player.ui
            when {
                player.activeCoroutine == null -> {
                    player.ifClose()
                    return
                }
                ui.containsModal("interface.chat_left") -> resume("component.chat_left:continue")
                ui.containsModal("interface.chat_right") -> resume("component.chat_right:continue")
                ui.containsModal("interface.objectbox") -> resume("component.objectbox:universe")
                ui.containsModal("interface.messagebox") -> resume("component.messagebox:continue")
                else -> advance()
            }
        }
        error("The dialogue did not finish.")
    }

    private fun GameTestScope.resume(component: String) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, -1))
    }

    class Deps
    @Inject
    constructor(val npcs: NpcList, val locU: LocUInteractions, val npcU: NpcUInteractions)

    private companion object {
        const val DIALOGUE_STEPS = 80
    }
}
