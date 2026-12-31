package org.rsmod.content.skills.runecrafting.essencepouch

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

class CordeliaUnlockTest {
    @Test
    fun GameTestState.`the pearls are only paid when the contact is set up`() =
        runGameTest(PouchRepairEvents::class) {
            player.placeAt(TEMPLE)
            val type = checkNotNull(ServerCacheManager.getNpc("npc.gotr_cordelia_1op"))
            val cordelia = spawnNpc(TEMPLE.translateX(1), type)
            player.inv[0] = InvObj("obj.abyssal_pearl", 30)
            player.opNpc1(cordelia)
            advance(2)
            resume("component.chat_right:continue")
            resume("component.chat_left:continue")
            resume("component.chatmenu:options", sub = 1)
            resume("component.chat_right:continue")
            advance(6)
            resume("component.chat_left:continue")
            assertEquals(30, player.inv.count("obj.abyssal_pearl"))
            assertEquals(0, player.vars["varbit.gotr_cordelia_repair_pouch"])

            resume("component.chat_left:continue")
            assertEquals(5, player.inv.count("obj.abyssal_pearl"))
            assertEquals(1, player.vars["varbit.gotr_cordelia_repair_pouch"])
        }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, sub))
    }

    private companion object {
        val TEMPLE = CoordGrid(3615, 9488)
    }
}
