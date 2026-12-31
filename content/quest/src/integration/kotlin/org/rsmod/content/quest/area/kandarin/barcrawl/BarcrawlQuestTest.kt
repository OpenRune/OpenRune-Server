package org.rsmod.content.quest.area.kandarin.barcrawl

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.stat.stat
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BarcrawlQuestTest {
    @Test
    fun GameTestState.`every bar charges once and signs only its own line`() = runBarcrawl {
        carry(InvObj(BARCRAWL_CARD), InvObj("obj.coins", 208))
        player.barcrawl = BARCRAWL_STARTED
        setLevels(70)

        val prices = mutableMapOf<BarcrawlBar, Int>()
        for (bar in BarcrawlBar.entries) {
            val coins = player.inv.count("obj.coins")
            order(bar)
            prices[bar] = coins - player.inv.count("obj.coins")
            assertTrue(bar.hasSigned(player))
            assertEquals(bar.ordinal + 1, BarcrawlBar.entries.count { it.hasSigned(player) })
            assertFalse(player.canOrderBarcrawlDrink(bar))
        }

        assertEquals(0, player.inv.count("obj.coins"))
        assertEquals(FULL_CARD, player.barcrawl)
        assertEquals(50, prices[BarcrawlBar.BlueMoon])
        assertEquals(70, prices[BarcrawlBar.RisingSun])
        assertEquals(1, player.inv.count(BARCRAWL_CARD))
    }

    @Test
    fun GameTestState.`drinks take the recorded levels and hitpoints`() = runBarcrawl {
        carry(InvObj(BARCRAWL_CARD), InvObj("obj.coins", 1000))
        player.barcrawl = BARCRAWL_STARTED
        setLevels(72)

        order(BarcrawlBar.BlueMoon)
        assertEquals(64, player.stat("stat.attack"))
        assertEquals(64, player.stat("stat.smithing"))
        assertEquals(70, player.stat("stat.hitpoints"))

        order(BarcrawlBar.DragonInn)
        assertEquals(53, player.stat("stat.attack"))

        player.setCurrentLevel("stat.hitpoints", 72)
        order(BarcrawlBar.FlyingHorse)
        assertEquals(54, player.stat("stat.hitpoints"))
    }

    @Test
    fun GameTestState.`a drink the player cannot afford changes nothing`() = runBarcrawl {
        for (bar in BarcrawlBar.entries) {
            carry(InvObj(BARCRAWL_CARD), InvObj("obj.coins", 6))
            player.barcrawl = BARCRAWL_STARTED
            order(bar)
            assertEquals(6, player.inv.count("obj.coins"))
            assertEquals(BARCRAWL_STARTED, player.barcrawl)
        }
    }

    @Test
    fun GameTestState.`the guard gives one card and only when it fits`() = runBarcrawl { guard ->
        player.fillInv(InvObj("obj.spade"))
        askToEnter(guard)
        assertEquals(0, player.barcrawl)
        assertEquals(0, player.inv.count(BARCRAWL_CARD))

        player.inv[3] = null
        askToEnter(guard)
        assertEquals(BARCRAWL_STARTED, player.barcrawl)
        assertEquals(1, player.vars["varbit.barcrawl_progress"])
        assertEquals(1, player.inv.count(BARCRAWL_CARD))
        assertEquals(27, player.inv.count("obj.spade"))

        talk(guard)
        assertEquals(1, player.inv.count(BARCRAWL_CARD))
    }

    @Test
    fun GameTestState.`a lost card is replaced by an unsigned one`() = runBarcrawl { guard ->
        player.barcrawl = FULL_CARD
        player.fillInv(InvObj("obj.spade"))
        talk(guard)
        assertEquals(FULL_CARD, player.barcrawl)

        player.clearInv()
        talk(guard)
        assertEquals(BARCRAWL_STARTED, player.barcrawl)
        assertEquals(1, player.inv.count(BARCRAWL_CARD))
    }

    @Test
    fun GameTestState.`handing in the full card completes the miniquest once`() =
        runBarcrawl { guard ->
            carry(InvObj(BARCRAWL_CARD), InvObj("obj.spade"))
            player.barcrawl = FULL_CARD
            talk(guard)
            assertEquals(BARCRAWL_COMPLETE, player.barcrawl)
            assertEquals(2, player.vars["varbit.barcrawl_progress"])
            assertEquals(1, player.vars["varbit.miniquests_completed_count"])
            assertEquals(1, player.vars["varbit.auto_smash_vials"])
            assertEquals(0, player.inv.count(BARCRAWL_CARD))
            assertEquals(1, player.inv.count("obj.spade"))

            carry(InvObj(BARCRAWL_CARD))
            talk(guard)
            assertEquals(1, player.vars["varbit.miniquests_completed_count"])
            assertEquals(0, player.vars["varbit.auto_smash_vials"])
            assertEquals(1, player.inv.count(BARCRAWL_CARD))
        }

    private fun GameTestState.runBarcrawl(block: GameTestScope.(Npc) -> Unit) =
        runGameTest(BarcrawlQuest::class) {
            val outpost = CoordGrid(2543, 3570)
            player.placeAt(outpost)
            block(spawnNpc(outpost.translateX(1), checkNotNull(ServerCacheManager.getNpc(GUARD))))
        }

    private fun GameTestScope.order(bar: BarcrawlBar) {
        val staff = Npc(bar.staff.first(), player.coords.translateZ(1))
        player.ifClose()
        player.withProtectedAccess { startDialogue(staff) { orderBarcrawlDrink(bar) } }
        finishDialogue()
    }

    private fun GameTestScope.talk(guard: Npc) {
        player.opNpc1(guard)
        advance()
        finishDialogue()
    }

    private fun GameTestScope.askToEnter(guard: Npc) {
        player.opNpc1(guard)
        advance()
        finishDialogue(1, 2)
    }

    /** Clicks through to the end, taking [choices] in order and the first option after that. */
    private fun GameTestScope.finishDialogue(vararg choices: Int) {
        val pending = choices.toMutableList()
        repeat(DIALOGUE_STEPS) {
            val ui = player.ui
            when {
                player.activeCoroutine == null -> return
                ui.containsModal("interface.chat_left") -> resume("component.chat_left:continue")
                ui.containsModal("interface.chat_right") -> resume("component.chat_right:continue")
                ui.containsModal("interface.objectbox") -> resume("component.objectbox:universe")
                ui.containsModal("interface.chatmenu") ->
                    resume("component.chatmenu:options", pending.removeFirstOrNull() ?: 1)
                else -> advance()
            }
        }
        error("The dialogue did not finish.")
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, sub))
    }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun GameTestScope.setLevels(level: Int) {
        for (stat in ServerCacheManager.getStats().values) {
            player.setBaseLevel(stat, level)
            player.setCurrentLevel(stat, level)
        }
    }

    private companion object {
        const val GUARD = "npc.barbguard1"
        const val FULL_CARD = 8185
        const val DIALOGUE_STEPS = 80
    }
}
