package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.interact.NpcUDefaultEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ArtefactTradeTest {
    @Test
    fun GameTestState.`simon buys every artefact but leaves the notes`() =
        runTradeTest {
            carryArtefacts()

            talkTo(SIMON)
            finishDialogue(1)

            assertEquals(50 + 1000, player.inv.count(COINS))
            assertEquals(3, player.inv.count(NOTES))
            assertEquals(0, player.inv.count(COMB))
        }

    @Test
    fun GameTestState.`simon buys notes after the easy desert diary`() =
        runTradeTest {
            carryArtefacts()
            player.withProtectedAccess { vars["varbit.desert_diary_easy_complete"] = 1 }

            talkTo(SIMON)
            finishDialogue(1)

            assertEquals(50 + 1000 + 3 * 1250, player.inv.count(COINS))
            assertEquals(1, player.inv.objs.count { it != null })
        }

    @Test
    fun GameTestState.`simon pays nothing and takes nothing when the player declines`() =
        runTradeTest {
            carryArtefacts()
            val before = player.inv.objs.toList()

            talkTo(SIMON)
            finishDialogue(2)

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`simon never takes the sceptre`() =
        runTradeTest {
            carryArtefacts()
            player.inv.set(5, InvObj(SceptreCharges.UNCHARGED))

            talkTo(SIMON)
            finishDialogue(1, 1)

            assertEquals(1050, player.inv.count(COINS))
            assertEquals(1, player.inv.count(SceptreCharges.UNCHARGED))
        }

    @Test
    fun GameTestState.`handing simon an artefact sells only that one`() =
        runTradeTest {
            player.inv.set(0, InvObj(COMB))
            player.inv.set(1, InvObj(COMB))

            use(COMB, SIMON)
            finishDialogue(1)

            assertEquals(50, player.inv.count(COINS))
            assertEquals(1, player.inv.count(COMB))
        }

    @Test
    fun GameTestState.`a pile of coins that would overflow keeps the artefacts`() =
        runTradeTest {
            player.inv.set(0, InvObj(COMB))
            player.inv.set(1, InvObj(COINS, Int.MAX_VALUE - 10))
            val before = player.inv.objs.toList()

            use(COMB, SIMON)
            finishDialogue(1)

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`the guardian recharges the sceptre for six gold artefacts`() =
        runTradeTest {
            player.inv.set(0, InvObj(SceptreCharges.UNCHARGED))
            player.inv.set(1, InvObj(NOTES, 7))

            use(SceptreCharges.UNCHARGED, GUARDIAN)
            finishDialogue(1)

            assertEquals(1, player.inv.count(SceptreCharges.CHARGED))
            assertEquals(0, player.inv.count(SceptreCharges.UNCHARGED))
            assertEquals(1, player.inv.count(NOTES))
        }

    private fun GameTestState.runTradeTest(body: GameTestScope.() -> Unit) =
        runGameTest(SimonTempletonScript::class, GuardianMummyScript::class) {
            player.clearAllInvs()
            player.withProtectedAccess { vars["varbit.agility_pyramid_simon_named"] = 1 }
            body()
        }

    private fun GameTestScope.carryArtefacts() {
        player.inv.set(0, InvObj(COMB))
        player.inv.set(1, InvObj("obj.ntk_scarab_gold"))
        player.inv.set(2, InvObj(NOTES, 3))
    }

    private fun GameTestScope.talkTo(name: String) {
        val npc = Npc(name, player.coords.translateZ(1))
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
    }

    private fun GameTestScope.use(obj: String, name: String) {
        val npc = Npc(name, player.coords.translateZ(1))
        val type = checkNotNull(ServerCacheManager.getItem(obj))
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUDefaultEvents.OpType(npc, 0, type, npc.visType)))
        }
    }

    /** Clicks through the dialogue, picking [choices] whenever it asks. */
    private fun GameTestScope.finishDialogue(vararg choices: Int) {
        val picks = choices.iterator()
        repeat(MAX_PAGES) {
            if (player.activeCoroutine == null) return
            val page = CONTINUE_BUTTONS.keys.first(player.ui::containsModal)
            val pick = if (page == CHOICE) picks.nextInt() else -1
            player.resumeActiveCoroutine(
                ResumePauseButtonInput(CONTINUE_BUTTONS.getValue(page), pick)
            )
        }
        error("The dialogue did not end.")
    }

    private companion object {
        const val SIMON = "npc.agility_pyramid_simon"
        const val GUARDIAN = "npc.ntk_mummy_guardian"
        const val COINS = "obj.coins"
        const val COMB = "obj.ntk_ivory_comb"
        const val NOTES = "obj.cert_ntk_statuette_gold"
        const val MAX_PAGES = 40

        const val CHOICE = "interface.chatmenu"
        val CONTINUE_BUTTONS =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                CHOICE to "component.chatmenu:options",
            )
    }
}
