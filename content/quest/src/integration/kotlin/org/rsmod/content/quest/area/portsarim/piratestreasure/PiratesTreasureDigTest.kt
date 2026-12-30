package org.rsmod.content.quest.area.portsarim.piratestreasure

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.generic.locs.spade.SpadeScript
import org.rsmod.content.quest.area.portsarim.piratestreasure.PiratesTreasureDig.Companion.DIG_SPOTS
import org.rsmod.content.quest.area.portsarim.piratestreasure.PiratesTreasureDig.Companion.NO_SPACE_MESSAGE
import org.rsmod.content.quest.area.portsarim.piratestreasure.PiratesTreasureQuest.Companion.CASKET
import org.rsmod.content.quest.area.portsarim.piratestreasure.PiratesTreasureQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.portsarim.piratestreasure.PiratesTreasureQuest.Companion.STAGE_MESSAGE_READ
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class PiratesTreasureDigTest {
    @Test
    fun GameTestState.`the treasure is dug up once after the delay`() = runDigTest {
        dig()
        assertMessageSent(FIRST_MESSAGE)
        advance(DIG_TICKS - 1)
        dig()
        assertNotDugUp()

        advance()
        assertMessageSent(SECOND_MESSAGE)
        assertDugUpOnce()

        player.ifClose()
        dig()
        advance(DIG_TICKS + 1)
        assertDugUpOnce()
    }

    @Test
    fun GameTestState.`a full inventory leaves the treasure for a later dig`() = runDigTest {
        fillAroundSpade()
        dig()
        advanceUntil({ !player.isDelayed }, timeoutTicks = 10)
        assertMessageSent(NO_SPACE_MESSAGE)
        assertNotDugUp()

        player.inv[1] = null
        dig()
        fillAroundSpade()
        advance(DIG_TICKS)
        assertMessageSent(NO_SPACE_MESSAGE)
        assertNotDugUp()

        player.inv[1] = null
        dig()
        advance(DIG_TICKS)
        assertDugUpOnce()
    }

    private fun GameTestState.runDigTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            PiratesTreasureDig::class,
            DigBindings(),
            PiratesTreasureQuest::class,
            SpadeScript::class,
        ) {
            player.placeAt(DIG_SPOTS.first())
            player.setVarBit("varbit.pirates_treasure_progress", STAGE_MESSAGE_READ)
            player.setVarBit("varbit.pirates_treasure_gardener", 1)
            player.inv[0] = InvObj("obj.spade", 1)
            body()
        }

    private fun GameTestScope.fillAroundSpade() {
        player.fillInv()
        player.inv[0] = InvObj("obj.spade", 1)
    }

    private fun GameTestScope.dig() = player.withProtectedAccess { opHeld1(0) }

    private fun GameTestScope.assertNotDugUp() {
        assertEquals(0, player.inv.count(CASKET))
        assertEquals(STAGE_MESSAGE_READ, player.vars["varbit.pirates_treasure_progress"])
        assertEquals(0, player.vars["varp.qp"])
    }

    private fun GameTestScope.assertDugUpOnce() {
        assertEquals(1, player.inv.count(CASKET))
        assertEquals(STAGE_COMPLETE, player.vars["varbit.pirates_treasure_progress"])
        assertEquals(QUEST_POINTS, player.vars["varp.qp"])
    }

    private class DigBindings : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), SpadeDigHook::class.java)
                .addBinding()
                .to(PiratesTreasureDig::class.java)
        }
    }

    private companion object {
        const val DIG_TICKS = 4
        const val QUEST_POINTS = 2
        const val FIRST_MESSAGE = "You dig a hole in the ground..."
        const val SECOND_MESSAGE = "and find a little chest of treasure."
    }
}
