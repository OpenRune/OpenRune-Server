package org.rsmod.content.areas.city.ardougne.npcs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcUDefaultEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CivilianTest {
    @Test
    fun GameTestState.`a death rune stack without room for the payment keeps the cat`() {
        for ((diary, runes) in PAYMENTS) {
            runGameTest(Civilian::class) {
                prepareInventory(diary, deathRunes = Int.MAX_VALUE - runes + 1)
                val before = player.inv.objs.toList()
                sellCat()
                assertEquals(before, player.inv.objs.toList())
                assertModalNotOpen(SALE_BOX)
            }
        }
    }

    @Test
    fun GameTestState.`a death rune stack with exact room takes one cat for the full payment`() {
        for ((diary, runes) in PAYMENTS) {
            runGameTest(Civilian::class) {
                prepareInventory(diary, deathRunes = Int.MAX_VALUE - runes)
                sellCat()
                assertEquals(1, player.inv.count(CAT))
                assertEquals(Int.MAX_VALUE, player.inv.count(DEATH_RUNE))
                assertModalOpen(SALE_BOX)
            }
        }
    }

    @Test
    fun GameTestState.`a full pack without death runes is paid into the freed slot`() {
        for ((diary, runes) in PAYMENTS) {
            runGameTest(Civilian::class) {
                prepareInventory(diary, deathRunes = 0)
                sellCat()
                assertEquals(1, player.inv.count(CAT))
                assertEquals(runes, player.inv.count(DEATH_RUNE))
                assertModalOpen(SALE_BOX)
            }
        }
    }

    private fun GameTestScope.prepareInventory(diary: Int, deathRunes: Int) {
        player.setVarBit("varbit.ardougne_diary_easy_complete", diary)
        player.clearInv()
        player.fillInv(InvObj("obj.kebab", 1))
        player.inv.set(0, InvObj(CAT, 1))
        player.inv.set(1, InvObj(CAT, 1))
        if (deathRunes > 0) player.inv.set(2, InvObj(DEATH_RUNE, deathRunes))
    }

    private fun GameTestScope.sellCat() {
        val npc = Npc("npc.wantcat1", player.coords.translateZ(1))
        val cat = checkNotNull(ServerCacheManager.getItem(CAT))
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUDefaultEvents.OpType(npc, 0, cat, npc.visType)))
        }
    }

    private companion object {
        const val CAT = "obj.growncatobject"
        const val DEATH_RUNE = "obj.deathrune"
        const val SALE_BOX = "interface.messagebox"
        val PAYMENTS = listOf(0 to 100, 1 to 200)
    }
}
