package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.account.AccountManager
import org.rsmod.api.account.autosave.PlayerAutosaveOrchestrator
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.account.saver.AccountSavingService
import org.rsmod.api.account.saver.request.AccountSaveRequest
import org.rsmod.api.account.saver.request.AccountSaveResponse
import org.rsmod.api.attr.AttributeMap
import org.rsmod.api.player.events.PlayerTimerEvent
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerPersistenceHints
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.world.WorldType
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class NexAltarCooldownTest {
    private val events = EventBus()
    private val saves = mutableListOf<AccountSaveRequest>()
    private val saver =
        mockk<AccountSavingService> {
            every { queue(any()) } answers
                {
                    val request = firstArg<AccountSaveRequest>()
                    saves += request
                    request.callback(mockk<AccountSaveResponse.Success>())
                }
        }
    private val accounts =
        AccountManager(mockk(), saver, CharacterAccountRepository(mockk(), mockk()), emptySet())
    private val autosave = PlayerAutosaveOrchestrator(accounts)

    init {
        with(NexPrison(mockk(relaxed = true), mockk(relaxed = true))) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
    }

    @AfterEach
    fun releaseHooks() {
        PlayerPersistenceHints.bind {}
        AttributeMap.persistenceMutationSink = null
    }

    @Test
    fun `relogging on any tick keeps the exact remaining cooldown`() {
        for (elapsed in listOf(1, 99, 100, 101, 137, 899, 900, 901, 950, 999)) {
            val live = onCooldown(COOLDOWN)
            repeat(elapsed) { tick(live) }

            val restored = relog(live)

            assertEquals(COOLDOWN - elapsed, ticksUntilReady(restored), "elapsed=$elapsed")
        }
    }

    @Test
    fun `a relogged cooldown survives a second save in a later minute`() {
        val first = onCooldown(COOLDOWN)
        repeat(199) { tick(first) }
        val second = relog(first)
        repeat(150) { tick(second) }

        val third = relog(second)

        assertEquals(COOLDOWN - 349, ticksUntilReady(third))
    }

    @Test
    fun `cooldown only queues a save when the minute changes`() {
        val live = onCooldown(COOLDOWN)
        autosave.processEndOfTick(emptyList())
        saves.clear()

        repeat(99) { tick(live) }
        assertEquals(0, saves.size)
        tick(live)
        assertEquals(1, saves.size)
        assertEquals(COOLDOWN - 100, saves.single().account.varps[DELAY_TICKS.asRSCM()])

        repeat(COOLDOWN - 100) { tick(live) }
        assertEquals(10, saves.size)
        assertEquals(0, saves.last().account.varps[DELAY_TICKS.asRSCM()])
    }

    @Test
    fun `finished cooldown stays finished after a relog`() {
        val live = onCooldown(COOLDOWN)
        repeat(COOLDOWN) { tick(live) }

        val restored = relog(live)

        assertEquals(0, restored.vars[DELAY])
        assertEquals(false, restored.softTimerMap.isNotEmpty)
    }

    @Test
    fun `save with minutes but no ticks does not lock the altar forever`() {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, DELAY, 3)
        events.publish(SessionStateEvent.Login(player))

        assertEquals(1, ticksUntilReady(player))
        assertEquals(false, player.softTimerMap.isNotEmpty)
    }

    private fun onCooldown(ticks: Int): Player {
        val player = newPlayer()
        VarPlayerIntMapSetter.set(player, DELAY, ticks / 100)
        VarPlayerIntMapSetter.set(player, DELAY_TICKS, ticks)
        events.publish(SessionStateEvent.Login(player))
        return player
    }

    private fun relog(player: Player): Player {
        saves.clear()
        accounts.save(player) {}
        accounts.capturePendingSaves()
        val restored = newPlayer()
        restored.vars.backing.putAll(saves.single().account.varps)
        events.publish(SessionStateEvent.Login(restored))
        return restored
    }

    private fun newPlayer(): Player =
        Player().apply {
            accountId = 1
            characterId = 2
            worldType = WorldType.MAIN
            currentMapClock = 1000
            processedMapClock = 1000
        }

    private fun ticksUntilReady(player: Player): Int {
        var ticks = 0
        while (player.vars[DELAY] > 0) {
            check(ticks < 2 * COOLDOWN) { "Cooldown never ended" }
            tick(player)
            ticks++
        }
        return ticks
    }

    private fun tick(player: Player) {
        player.currentMapClock++
        player.processedMapClock = player.currentMapClock
        val timers = player.softTimerMap
        val key = TIMER.asRSCM(RSCMType.TIMER).toShort()
        val due = timers[key]?.let { player.currentMapClock >= timers.extractExpiry(it) } ?: false
        if (due) {
            events.publish(PlayerTimerEvent.Soft(player, key.toInt() and 0xFFFF))
            timers[key]?.let {
                timers.put(key, player.currentMapClock, timers.extractInterval(it))
            }
        }
        autosave.processEndOfTick(emptyList())
    }

    companion object {
        private const val DELAY = "varbit.godwars_altar_delay"
        private const val DELAY_TICKS = "varp.godwars_altar_delay_ticks"
        private const val TIMER = "timer.godwars_altar_delay"
        private const val COOLDOWN = 1000

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
