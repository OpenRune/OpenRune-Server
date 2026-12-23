package org.rsmod.content.areas.misc.abyss

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.wilderness.isSkulled
import org.rsmod.content.skills.runecrafting.essence.teleportToRuneEssenceMine
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class AbyssItemsTest {
    @Test
    fun GameTestState.`the orb fills in place after three different wizards`() = runAbyss { deps ->
        player.fillInv(InvObj(SPADE))
        player.inv[ORB_SLOT] = InvObj(EMPTY_ORB)

        teleportWith("npc.aubury", deps)
        teleportWith("npc.head_wizard", deps)
        teleportWith("npc.aubury", deps)
        assertTrue(player.inv[ORB_SLOT].isType(EMPTY_ORB))

        teleportWith("npc.guild_wizard", deps)
        assertTrue(player.inv[ORB_SLOT].isType(FULL_ORB))
        assertEquals(27, player.inv.count(SPADE))

        teleportWith("npc.head_wizard", deps)
        assertEquals(1, player.inv.count(FULL_ORB))
        assertEquals(0, player.inv.count(EMPTY_ORB))
    }

    @Test
    fun GameTestState.`the orb buys one reward that never gets lost`() = runAbyss { deps ->
        player.abyssStage = STAGE_ORB
        player.fillInv(InvObj(SPADE))
        player.inv[ORB_SLOT] = InvObj(FULL_ORB)

        talkInVarrock()
        assertEquals(STAGE_COMPLETE, player.abyssStage)
        assertEquals(0, player.inv.count(FULL_ORB))
        assertEquals(27, player.inv.count(SPADE))
        assertEquals(1, player.inv.count(BOOK) + deps.onGround(BOOK, player.coords))
        assertEquals(1, player.inv.count(POUCH) + deps.onGround(POUCH, player.coords))
        assertEquals(1, player.vars["varbit.miniquests_completed_count"])

        player.inv[0] = InvObj(FULL_ORB)
        talkInVarrock()
        assertEquals(1, player.inv.count(FULL_ORB))
        assertEquals(1, player.inv.count(BOOK) + deps.onGround(BOOK, player.coords))
        assertEquals(1, player.vars["varbit.miniquests_completed_count"])
    }

    @Test
    fun GameTestState.`a bracelet loses a charge only when it keeps a skull away`() = runAbyss {
        player.abyssStage = STAGE_COMPLETE
        player.worn[Wearpos.Hands.slot] = InvObj("obj.jewl_runerunning_bracelet_2")

        teleportToAbyss()
        assertFalse(player.isSkulled())
        assertTrue(player.worn[Wearpos.Hands.slot].isType("obj.jewl_runerunning_bracelet_1"))

        teleportToAbyss()
        assertFalse(player.isSkulled())
        assertNull(player.worn[Wearpos.Hands.slot])

        teleportToAbyss()
        assertTrue(player.isSkulled())

        player.worn[Wearpos.Hands.slot] = InvObj("obj.jewl_runerunning_bracelet_1")
        teleportToAbyss()
        assertTrue(player.worn[Wearpos.Hands.slot].isType("obj.jewl_runerunning_bracelet_1"))
    }

    private fun GameTestState.runAbyss(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, null, EnterTheAbyssMiniquest::class, MageOfZamorak::class) { deps ->
            for (tile in listOf(VARROCK, WILDERNESS, MINE)) allocZoneCollision(tile)
            player.observerUUID = 1
            player.clearAllInvs()
            block(deps)
        }

    private fun GameTestScope.teleportWith(wizard: String, deps: Deps) {
        player.placeAt(VARROCK)
        val npc = mage(wizard)
        player.withProtectedAccess { teleportToRuneEssenceMine(npc, deps.worldRepo) }
        advance(6)
    }

    private fun GameTestScope.teleportToAbyss() {
        player.placeAt(WILDERNESS)
        player.opNpc4(mage("npc.rcu_zammy_mage1", WILDERNESS))
        advance(8)
    }

    private fun GameTestScope.talkInVarrock() {
        player.placeAt(VARROCK)
        player.ifClose()
        player.opNpc1(mage("npc.rcu_zammy_mage1_edge"))
        advanceUntil({ player.activeCoroutine != null }, timeoutTicks = 10)
        repeat(30) {
            when {
                player.ui.containsModal("interface.chat_left") -> resume("component.chat_left:continue")
                player.ui.containsModal("interface.chat_right") -> resume("component.chat_right:continue")
                player.ui.containsModal("interface.objectbox") -> resume("component.objectbox:universe")
                player.ui.containsModal("interface.objectbox_double") ->
                    resume("component.objectbox_double:pausebutton")
            }
        }
        player.ifClose()
    }

    private fun GameTestScope.mage(type: String, beside: CoordGrid = VARROCK): Npc {
        val tile = beside.translateX(1)
        val server = checkNotNull(ServerCacheManager.getNpc(type))
        return npcRepo.findAll(tile).firstOrNull { it.type.id == server.id } ?: spawnNpc(tile, server)
    }

    private fun GameTestScope.resume(component: String) {
        if (player.activeCoroutine?.isAwaiting(ResumePauseButtonInput::class) != true) return
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, -1))
        advance(1)
    }

    class Deps @Inject constructor(val objRepo: ObjRepository, val worldRepo: WorldRepository) {
        fun onGround(obj: String, coords: CoordGrid): Int =
            objRepo.findAll(coords).count { it.type == obj.asRSCM(RSCMType.OBJ) }
    }

    private companion object {
        const val STAGE_ORB = 2
        const val STAGE_COMPLETE = 4
        const val ORB_SLOT = 21
        const val EMPTY_ORB = "obj.scrying_orb_empty"
        const val FULL_ORB = "obj.scrying_orb_full"
        const val BOOK = "obj.rcu_instruction_book"
        const val POUCH = "obj.rcu_pouch_small"
        const val SPADE = "obj.spade"
        val VARROCK = CoordGrid(3258, 3385)
        val WILDERNESS = CoordGrid(3106, 3558)
        val MINE = CoordGrid(2910, 4832)

        var Player.abyssStage: Int
            get() = vars["varp.abyssal_miniquest"]
            set(value) = VarPlayerIntMapSetter.set(this, "varp.abyssal_miniquest", value)
    }
}
