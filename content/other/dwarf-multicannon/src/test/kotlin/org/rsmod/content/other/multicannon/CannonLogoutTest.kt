package org.rsmod.content.other.multicannon

import dev.openrune.ServerCacheManager
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CannonLogoutTest {
    @Test
    fun `logging out stops the cannon and keeps the repaired railings`() {
        val events = EventBus()
        with(multicannon()) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        val player = Player()
        for (railing in RAILINGS) VarPlayerIntMapSetter.set(player, railing, 1)
        VarPlayerIntMapSetter.set(player, "varbit.mcannon_firing", 1)

        events.publish(SessionStateEvent.Logout(player))

        assertEquals(0, player.vars["varbit.mcannon_firing"])
        for (railing in RAILINGS) assertEquals(1, player.vars[railing], railing)
    }

    private fun multicannon() =
        DwarfMulticannon(
            locRepo = mockk(),
            worldRepo = mockk(),
            npcRepo = mockk(),
            collision = mockk(),
            random = mockk(),
            npcHitModifier = mockk(),
            gameClock = mockk(),
            areas = mockk(),
            serverConfig = mockk(),
            attackTypes = mockk(),
            attackStyles = mockk(),
            rangedAccuracy = mockk(),
            meleeAccuracy = mockk(),
            rangedAttributes = mockk(),
            meleeAttributes = mockk(),
        )

    private companion object {
        val RAILINGS =
            listOf(
                "varbit.mcannon_railing1_fixed",
                "varbit.mcannon_railing2_fixed",
                "varbit.mcannon_railing3_fixed",
                "varbit.mcannon_railing4_fixed",
                "varbit.mcannon_railing5_fixed",
                "varbit.mcannon_railing6_fixed",
            )

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
