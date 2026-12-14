package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.events.PlayerTimerEvent
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class NexAltarCooldownTest {

    @Test
    fun `autosave after a resumed minute never shortens the cooldown`() {
        val f = Fixture()
        val live = f.player(minutes = 3, ticks = 1)
        f.login(live)
        f.run(live, 150)
        val save = f.snapshot(live)
        val actual = f.ticksUntilReady(live)

        val restored = f.player(save.first, save.second)
        f.login(restored)
        val recovered = f.ticksUntilReady(restored)

        assertTrue(recovered >= actual, "recovered=$recovered actual=$actual")
        assertTrue(recovered - actual < TICKS_PER_MINUTE, "recovered=$recovered actual=$actual")
    }

    @Test
    fun `logout resumes the cooldown at the exact tick`() {
        val f = Fixture()
        val live = f.player(minutes = 3, ticks = 1)
        f.login(live)
        f.run(live, 137)
        f.logout(live)
        val save = f.snapshot(live)
        val actual = f.ticksUntilReady(live)

        val restored = f.player(save.first, save.second)
        f.login(restored)
        assertEquals(actual, f.ticksUntilReady(restored))
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val events = EventBus()

        init {
            with(NexPrison(mockk(relaxed = true), mockk(relaxed = true))) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        fun player(minutes: Int, ticks: Int): Player =
            Player().apply {
                currentMapClock = 1000
                processedMapClock = 1000
                VarPlayerIntMapSetter.set(this, DELAY, minutes)
                VarPlayerIntMapSetter.set(this, DELAY_TICKS, ticks)
            }

        fun login(player: Player) = events.publish(SessionStateEvent.Login(player))

        fun logout(player: Player) = events.publish(SessionStateEvent.Logout(player))

        fun snapshot(player: Player): Pair<Int, Int> =
            player.vars[DELAY] to player.vars[DELAY_TICKS]

        fun run(player: Player, ticks: Int) = repeat(ticks) { tick(player) }

        fun ticksUntilReady(player: Player): Int {
            var ticks = 0
            while (player.vars[DELAY] > 0) {
                check(ticks < 2000) { "Cooldown never ended" }
                tick(player)
                ticks++
            }
            return ticks
        }

        private fun tick(player: Player) {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            val key = TIMER.asRSCM(RSCMType.TIMER).toShort()
            val packed = player.softTimerMap[key] ?: return
            if (player.currentMapClock < player.softTimerMap.extractExpiry(packed)) return
            events.publish(PlayerTimerEvent.Soft(player, key.toInt() and 0xFFFF))
        }
    }

    companion object {
        private const val DELAY = "varbit.godwars_altar_delay"
        private const val DELAY_TICKS = "varp.godwars_altar_delay_ticks"
        private const val TIMER = "timer.godwars_altar_delay"
        private const val TICKS_PER_MINUTE = 100

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
