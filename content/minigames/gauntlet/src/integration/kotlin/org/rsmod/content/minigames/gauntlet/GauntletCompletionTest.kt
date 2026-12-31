package org.rsmod.content.minigames.gauntlet

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import kotlin.random.Random
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Test
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.minigames.gauntlet.layout.GauntletLayout

class GauntletCompletionTest {
    @Test
    fun GameTestState.`completion reports the split and awards the run once`() = runGameTest {
        val rewards = GauntletRewards(mockk(), mockk())
        advance(2)
        player.setVarBit(PRECISE, 1)
        client.clearOutgoing()
        val run = run(GauntletMode.NORMAL)

        rewards.complete(player, run, completionTick = 8048)
        rewards.complete(player, run, completionTick = 8049)

        val countMessage = "Your Gauntlet completion count is: <col=ff0000>1</col>."
        val countVarp = "varp.total_completed_gauntlet".asRSCM(RSCMType.VARP)
        val countUpdates =
            client.outgoingMessages.mapNotNull {
                when {
                    it is MessageGame && it.message == countMessage -> it.message
                    it is VarpSmall && it.id == countVarp -> it.value
                    else -> null
                }
            }
        assertEquals(listOf(countMessage, 1), countUpdates)
        assertEquals(
            listOf(
                "Challenge duration: <col=ff0000>9:23.40</col> (new personal best).",
                "Preparation time: <col=ff0000>6:39.60</col>. Hunllef kill time: <col=ff0000>2:43.80</col>.",
                countMessage,
            ),
            messages(),
        )
        assertEquals(1, player.vars["varp.total_completed_gauntlet"])
        assertEquals(1, player.vars["varbit.gauntlet_reward_available"])
    }

    @Test
    fun GameTestState.`repeat times preserve the best unless faster in the same mode`() = runGameTest {
        val rewards = GauntletRewards(mockk(), mockk())
        player.setVarBit(PRECISE, 1)
        rewards.complete(player, run(GauntletMode.NORMAL), completionTick = 8048)

        for ((tick, duration) in listOf(8048 to "9:23.40", 8049 to "9:24.00")) {
            client.clearOutgoing()
            rewards.complete(player, run(GauntletMode.NORMAL), completionTick = tick)
            assertEquals(
                "Challenge duration: <col=ff0000>$duration</col>. Personal best: 9:23.40.",
                messages().first(),
            )
        }

        client.clearOutgoing()
        rewards.complete(player, run(GauntletMode.NORMAL), completionTick = 8047)
        assertEquals(
            "Challenge duration: <col=ff0000>9:22.80</col> (new personal best).",
            messages().first(),
        )

        client.clearOutgoing()
        player.setVarBit(PRECISE, 0)
        rewards.complete(player, run(GauntletMode.CORRUPTED), completionTick = 8049)
        assertEquals(
            listOf(
                "Corrupted challenge duration: <col=ff0000>9:24</col> (new personal best).",
                "Preparation time: <col=ff0000>6:40</col>. Hunllef kill time: <col=ff0000>2:44</col>.",
                "Your Corrupted Gauntlet completion count is: <col=ff0000>1</col>.",
            ),
            messages(),
        )
        assertEquals(4, player.vars["varp.total_completed_gauntlet"])
        assertEquals(1, player.vars["varp.total_completed_gauntlet_hm"])
    }

    private fun run(mode: GauntletMode): GauntletRun =
        GauntletRun(GauntletLayout.generate(Random(0)), mode, emptyMap(), startedAt = 7109).apply {
            bossStartedAt = 7775
        }

    private fun GameTestScope.messages(): List<String> =
        client.filterIsInstance<MessageGame>().filter { it.type == ChatType.GameMessage.id }.map { it.message }

    private companion object {
        const val PRECISE = "varbit.option_precise_timing"
    }
}
