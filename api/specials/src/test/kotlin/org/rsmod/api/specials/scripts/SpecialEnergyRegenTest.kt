package org.rsmod.api.specials.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.game.process.player.PlayerTimerProcessor
import org.rsmod.api.player.events.PlayerWornEvents
import org.rsmod.api.player.resetPrayersAndTimersOnDeath
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.specials.energy.SpecialAttackEnergy
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InventoryBackingAccess::class)
class SpecialEnergyRegenTest {
    private val events = EventBus()
    private val clock = MapClock()
    private val timers = PlayerTimerProcessor(clock, events, mockk())
    private val script = SpecialEnergyScript()
    private val lightbearer = checkNotNull(ServerCacheManager.getItem("obj.lightbearer"))
    private val player = Player().apply {
        currentMapClock = clock.cycle
        worn = Inventory("inv.worn", 14)
    }

    init {
        with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
    }

    @ParameterizedTest
    @CsvSource("24, 25", "25, 25", "26, 24")
    fun `equip never postpones the next gain and subsequent gains take 25 ticks`(
        elapsed: Int,
        firstDelay: Int,
    ) {
        login()
        advance(elapsed)
        wearLightbearer()

        expectGainAfter(firstDelay, 100)
        expectGainAfter(25, 200)
    }

    @Test
    fun `removing the ring restarts the normal interval`() {
        login()
        wearLightbearer()
        advance(10)
        player.worn.restoreSlot(Wearpos.Ring.slot, null)
        events.publish(PlayerWornEvents.Unequip(player, lightbearer, Wearpos.Ring))

        expectGainAfter(50, 100)
    }

    @Test
    fun `login with the ring worn starts a 25-tick timer`() {
        player.worn.restoreSlot(Wearpos.Ring.slot, InvObj(lightbearer))
        login()

        expectGainAfter(25, 100)
    }

    @ParameterizedTest
    @CsvSource("true, 25", "false, 50")
    fun `the first gain after death uses the retained equipment`(retained: Boolean, delay: Int) {
        login()
        wearLightbearer()
        advance(10)
        if (!retained) player.worn.restoreSlot(Wearpos.Ring.slot, null)
        player.resetPrayersAndTimersOnDeath()
        script.cleanup(player)

        expectGainAfter(delay, 100)
    }

    @Test
    fun `a special attack from full energy restarts the countdown`() {
        login()
        VarPlayerIntMapSetter.set(player, ENERGY, 1000)
        advance(40)

        SpecialAttackEnergy(events, mockk<GameRandom>(relaxed = true))
            .takeSpecialEnergy(player, 550)

        expectGainAfter(50, 550)
    }

    private fun login() {
        events.publish(SessionStateEvent.Login(player))
    }

    private fun wearLightbearer() {
        player.worn.restoreSlot(Wearpos.Ring.slot, InvObj(lightbearer))
        events.publish(PlayerWornEvents.Equip(player, lightbearer, Wearpos.Ring))
    }

    private fun expectGainAfter(delay: Int, energy: Int) {
        assertEquals(energy - 100, player.vars[ENERGY])
        advance(delay - 1)
        assertEquals(energy - 100, player.vars[ENERGY])
        advance(1)
        assertEquals(energy, player.vars[ENERGY])
    }

    private fun advance(cycles: Int) {
        repeat(cycles) {
            clock.cycle++
            player.currentMapClock = clock.cycle
            timers.process(player)
        }
    }

    companion object {
        private const val ENERGY = "varp.sa_energy"

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
