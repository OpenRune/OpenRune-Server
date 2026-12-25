package org.rsmod.content.travel.waterbirth

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class PetRockScriptTest {
    @Test
    fun GameTestState.`every claim gives exactly one pet rock`() =
        runGameTest(PetRockScript::class) {
            for (form in FORMS) {
                player.clearInv()
                val askeladden = prepare(form)
                claim(askeladden)
                assertEquals(1, player.inv.count { it?.id == rockId() })
                claim(askeladden)
                assertEquals(2, player.inv.count { it?.id == rockId() })
            }
        }

    @Test
    fun GameTestState.`a full pack gets no pet rock and loses nothing`() =
        runGameTest(PetRockScript::class) {
            for (form in FORMS) {
                player.clearInv()
                val askeladden = prepare(form)
                player.fillInv()
                val before = player.inv.toList()
                claim(askeladden)
                assertEquals(before, player.inv.toList())
                assertEquals(0, player.inv.count { it?.id == rockId() })
            }
        }

    private fun GameTestScope.prepare(form: String): Npc {
        allocZoneCollision(START)
        player.teleport(START)
        val type = checkNotNull(ServerCacheManager.getNpc(form))
        return spawnNpc(START.translateX(1), type)
    }

    private fun GameTestScope.claim(askeladden: Npc) {
        player.clearPendingAction()
        player.ifClose()
        player.opNpc3(askeladden)
        advance(ticks = 3)
    }

    private fun rockId(): Int = checkNotNull(ServerCacheManager.getItem(PET_ROCK)).id

    private companion object {
        const val PET_ROCK = PetRockScript.PET_ROCK
        val START = CoordGrid(2620, 3666, 0)
        val FORMS = listOf("npc.viking_askelladen_rockop", "npc.askeladden_child_rockop")
    }
}
