package org.rsmod.content.travel.canoe.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CanoeAxeStorageTest {
    @Test
    fun GameTestState.`a stored axe keeps its charges, cuts canoes and comes back once`() =
        runAxeTest { hari ->
            player.inv[5] = CHARGED_AXE
            storeAxe(hari)
            assertNull(player.inv[5])
            assertEquals(CHARGED_AXE, player.canoeAxe[0])
            assertEquals(CHARGED_AXE, findAxe(player))

            storeAxe(hari)
            assertEquals(CHARGED_AXE, player.inv[0])
            assertNull(player.canoeAxe[0])
        }

    @Test
    fun GameTestState.`the best usable axe is taken from the hand`() =
        runAxeTest { hari ->
            player.inv[0] = InvObj("obj.bronze_axe")
            player.worn[Wearpos.RightHand.slot] = CHARGED_AXE
            storeAxe(hari)
            assertNull(player.worn[Wearpos.RightHand.slot])
            assertEquals(CHARGED_AXE, player.canoeAxe[0])
            assertEquals(1, player.inv.count("obj.bronze_axe"))
        }

    @Test
    fun GameTestState.`an axe above the player's level is left alone`() =
        runAxeTest { hari ->
            player.setBaseLevel("stat.woodcutting", 30)
            player.setCurrentLevel("stat.woodcutting", 30)
            player.inv[0] = CHARGED_AXE
            storeAxe(hari)
            assertEquals(CHARGED_AXE, player.inv[0])
            assertNull(player.canoeAxe[0])
        }

    @Test
    fun GameTestState.`a full inventory leaves the axe with the guide`() =
        runAxeTest { hari ->
            player.canoeAxe[0] = CHARGED_AXE
            for (slot in player.inv.indices) player.inv[slot] = InvObj("obj.logs")
            storeAxe(hari)
            assertEquals(CHARGED_AXE, player.canoeAxe[0])
            assertEquals(player.inv.size, player.inv.count("obj.logs"))
        }

    private fun GameTestState.runAxeTest(body: GameTestScope.(Npc) -> Unit) =
        runInjectedGameTest(
            CanoeGuides::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            CanoeGuides::class,
        ) {
            player.clearAllInvs()
            player.setBaseLevel("stat.woodcutting", 99)
            player.setCurrentLevel("stat.woodcutting", 99)
            player.placeAt(CoordGrid(3132, 3510))
            val type = ServerCacheManager.getNpc("npc.canoeing_hari".asRSCM(RSCMType.NPC))!!
            val hari = spawnNpc(CoordGrid(3133, 3510), type)
            advance(ticks = 1)
            body(hari)
        }

    private fun GameTestScope.storeAxe(guide: Npc) {
        player.ifClose()
        player.opNpc3(guide)
        advance(ticks = 3)
    }

    private companion object {
        val CHARGED_AXE = InvObj("obj.infernal_axe", vars = 3_460)
    }
}
