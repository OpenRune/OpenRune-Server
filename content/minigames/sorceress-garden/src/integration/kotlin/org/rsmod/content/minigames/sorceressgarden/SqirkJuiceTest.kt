package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.alkharid.princealirescue.PrinceAliRescueQuest
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.Osman
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class SqirkJuiceTest {
    @Test
    fun GameTestState.`fruits are squeezed for as long as there is enough for a glass`() =
        runGameTest(SqirkJuiceScript::class) {
            carry(PESTLE to 1, GLASS to 6, SUMMER_SQIRK to 11)

            useOnPestle(SUMMER_SQIRK)
            val glasses =
                List(12) {
                    advance()
                    player.inv.count(SUMMER_JUICE)
                }

            assertEquals(listOf(1, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 5), glasses)
            assertEquals(1, player.inv.count(SUMMER_SQIRK))
            assertEquals(1, player.inv.count(GLASS))
            assertEquals(1, player.inv.count(PESTLE))
            assertEquals(25.0, player.statMap.getFineXP("stat.cooking") / 10.0)
        }

    @Test
    fun GameTestState.`fruits are kept without a glass or enough of them`() =
        runGameTest(SqirkJuiceScript::class) {
            for (supplies in
                listOf(
                    arrayOf(PESTLE to 1, SUMMER_SQIRK to 2),
                    arrayOf(PESTLE to 1, GLASS to 1, SUMMER_SQIRK to 1),
                )) {
                carry(*supplies)
                val before = player.inv.objs.toList()
                useOnPestle(SUMMER_SQIRK)
                assertModalOpen("interface.chat_right")
                advance(ticks = 4)
                assertEquals(before, player.inv.objs.toList())
                click("component.chat_right:continue")
            }
        }

    @Test
    fun GameTestState.`osman takes all juice and pays for each kind`() =
        runGameTest(Osman::class) {
            player.setVarp("varp.princequest", PrinceAliRescueQuest.STAGE_COMPLETE)
            carry(SUMMER_JUICE to 2, "obj.osman_squirk_j_winter" to 1, GLASS to 1)

            talkToOsman()
            click("component.chat_left:continue")
            click("component.chatmenu:options", option = 1)
            click("component.chat_right:continue")

            assertTrue(player.ui.containsModal("interface.messagebox"))
            assertEquals(1, player.inv.occupiedSpace())
            assertEquals(6350.0, player.statMap.getFineXP("stat.thieving") / 10.0)
        }

    @Test
    fun GameTestState.`osman follows the quest policy for players who never started`() =
        runGameTest(Osman::class) {
            val previous = QuestRequirements.activePolicy()
            try {
                for ((mode, talksAboutSqirks) in
                    listOf(
                        QuestRequirementMode.AssumeCompleted to true,
                        QuestRequirementMode.RespectProgress to false,
                    )) {
                    QuestRequirements.install(QuestRequirementPolicy(mode))
                    talkToOsman()
                    click("component.chat_left:continue")
                    click("component.chatmenu:options", option = 1)
                    click("component.chat_right:continue")

                    assertEquals(talksAboutSqirks, player.ui.containsModal("interface.chatmenu"))
                    player.ifClose()
                }
            } finally {
                QuestRequirements.install(previous)
            }
        }

    private fun GameTestScope.talkToOsman() {
        val osman = Npc("npc.contact_osman_multi", player.coords.translateZ(1))
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(osman))) }
    }

    private fun GameTestScope.carry(vararg supplies: Pair<String, Int>) {
        player.clearAllInvs()
        val objs = supplies.flatMap { (obj, count) -> List(count) { InvObj(obj) } }
        for ((slot, obj) in objs.withIndex()) player.inv.set(slot, obj)
    }

    private fun GameTestScope.useOnPestle(fruit: String) {
        val pestle = checkNotNull(ServerCacheManager.getItem(PESTLE))
        val type = checkNotNull(ServerCacheManager.getItem(fruit))
        val slot = player.inv.indexOfFirst { it?.id == type.id }
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldUEvents.Type(pestle, 0, type, slot)))
        }
    }

    private fun GameTestScope.click(button: String, option: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(button, option))
    }

    private companion object {
        const val PESTLE = "obj.pestle_and_mortar"
        const val GLASS = "obj.beer_glass"
        const val SUMMER_SQIRK = "obj.osman_squirk_summer"
        const val SUMMER_JUICE = "obj.osman_squirk_j_summer"
    }
}
