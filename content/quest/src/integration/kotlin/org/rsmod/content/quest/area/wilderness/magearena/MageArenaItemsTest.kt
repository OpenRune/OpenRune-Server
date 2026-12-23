package org.rsmod.content.quest.area.wilderness.magearena

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class MageArenaItemsTest {
    @Test
    fun GameTestState.`the first chant leaves one cape on the ground`() = runChamber { deps ->
        player.mageArenaStage = STAGE_DUEL_WON
        chant()
        assertEquals(STAGE_CAPE_CHOSEN, player.mageArenaStage)
        assertEquals(1, deps.capesOnGround())
        assertEquals(0, player.inv.count(CAPE))

        resume("component.messagebox:continue")
        chant()
        assertEquals(1, deps.capesOnGround())
        assertEquals(0, player.inv.count(CAPE))
    }

    @Test
    fun GameTestState.`later chants give no more capes than asked for or than fit`() = runChamber {
        player.mageArenaStage = STAGE_COMPLETE
        player.fillInv(InvObj(SPADE))
        for (slot in 0 until 5) player.inv[slot] = null

        chant()
        resume(MENU, amount = 2)
        assertEquals(2, player.inv.count(CAPE))

        resume("component.messagebox:continue")
        chant()
        for (slot in 0 until 5) if (player.inv[slot] == null) player.inv[slot] = InvObj(SPADE)
        player.inv[27] = null
        resume(MENU, amount = 3)
        assertEquals(2, player.inv.count(CAPE))
        assertEquals(25, player.inv.count(SPADE))

        player.inv[27] = InvObj(SPADE)
        player.ifClose()
        chant()
        assertModalNotOpen("interface.skillmulti")
        assertEquals(2, player.inv.count(CAPE))
    }

    @Test
    fun GameTestState.`the guardian hands out one staff to go with the cape`() = runChamber { deps ->
        player.mageArenaStage = STAGE_CAPE_CHOSEN
        talkToGuardian()
        assertEquals(STAGE_CAPE_CHOSEN, player.mageArenaStage)
        assertEquals(0, player.inv.count(STAFF))

        player.fillInv(InvObj(SPADE))
        player.inv[0] = InvObj(CAPE)
        talkToGuardian()
        assertEquals(STAGE_COMPLETE, player.mageArenaStage)
        assertEquals(1, player.vars["varbit.miniquests_completed_count"])
        assertEquals(1, player.inv.count(CAPE))
        assertEquals(27, player.inv.count(SPADE))
        assertEquals(1, deps.onGround(STAFF, player.coords))

        player.clearInv()
        player.inv[0] = InvObj(CAPE)
        talkToGuardian()
        assertEquals(0, player.inv.count(STAFF))
        assertEquals(1, player.vars["varbit.miniquests_completed_count"])
    }

    private fun GameTestState.runChamber(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, null, MageArenaChamber::class) { deps ->
            allocZoneCollision(STATUE)
            allocZoneCollision(BESIDE_STATUE)
            player.observerUUID = 1
            player.placeAt(BESIDE_STATUE)
            player.clearAllInvs()
            block(deps)
        }

    private fun GameTestScope.chant() {
        player.opLoc1(statue)
        advance(5)
    }

    private val GameTestScope.statue: BoundLocInfo
        get() {
            val type = checkNotNull(ServerCacheManager.getObject("loc.magearena_statue_saradomin"))
            return findLoc(STATUE, type)?.let { BoundLocInfo(it, type) } ?: placeMapLoc(STATUE, type)
        }

    private fun GameTestScope.talkToGuardian() {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.magearena_guardian"))
        val guardian = npcRepo.findAll(GUARDIAN).firstOrNull() ?: spawnNpc(GUARDIAN, type)
        player.ifClose()
        player.opNpc1(guardian)
        advanceUntil({ player.activeCoroutine != null }, timeoutTicks = 10)
        repeat(12) {
            when {
                player.ui.containsModal("interface.chat_left") -> resume("component.chat_left:continue")
                player.ui.containsModal("interface.chat_right") -> resume("component.chat_right:continue")
            }
        }
    }

    private fun GameTestScope.resume(component: String, amount: Int = -1) {
        if (player.activeCoroutine?.isAwaiting(ResumePauseButtonInput::class) != true) return
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, amount))
        advance(1)
    }

    class Deps @Inject constructor(val objRepo: ObjRepository) {
        fun capesOnGround(): Int = onGround(CAPE, STATUE)

        fun onGround(obj: String, coords: CoordGrid): Int =
            objRepo.findAll(coords).count { it.type == obj.asRSCM(RSCMType.OBJ) }
    }

    private companion object {
        const val CAPE = "obj.saradomin_cape"
        const val STAFF = "obj.saradomin_staff"
        const val SPADE = "obj.spade"
        const val MENU = "component.skillmulti:a"
        val STATUE = CoordGrid(2500, 4720)
        val BESIDE_STATUE = CoordGrid(2500, 4719)
        val GUARDIAN = CoordGrid(2501, 4719)
    }
}
