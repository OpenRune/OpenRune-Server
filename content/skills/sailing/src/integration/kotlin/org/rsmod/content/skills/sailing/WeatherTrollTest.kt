package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.content.skills.sailing.scripts.WeatherTrollScript
import org.rsmod.game.entity.Npc

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class WeatherTrollTest {
    @Test
    fun GameTestState.`every weather task has a troll and a calm spot`() = runGameTest {
        val spots = Charting.spotsOf(ChartingType.WeatherTroll)
        assertTrue(spots.isNotEmpty())
        for (spot in spots) {
            assertTrue(spot.data.location != null && spot.data.location2 != null) { spot.key }
        }
    }

    @Test
    fun GameTestState.`the wind circles the calm spot, bending in towards it`() = runGameTest {
        val clockwise = checkNotNull(Charting.spot("weather_troll_rimmington_strait"))
        val calm = checkNotNull(clockwise.data.location2)
        // East of a clockwise calm, the wind runs south and bends west, in towards it.
        assertEquals("south west", WeatherTrollScript.windAt(clockwise, calm.translate(20, 0)))
        assertEquals("north east", WeatherTrollScript.windAt(clockwise, calm.translate(-20, 0)))
        val anticlockwise = checkNotNull(Charting.spot("weather_troll_strait_of_khazard"))
        val still = checkNotNull(anticlockwise.data.location2)
        assertEquals("north west", WeatherTrollScript.windAt(anticlockwise, still.translate(20, 0)))
    }

    @Test
    fun GameTestState.`a station is taken from the troll, filled at the calm spot and handed back`() =
        runGameTest(WeatherTrollScript::class) {
            val spot = checkNotNull(Charting.spot("weather_troll_rimmington_strait"))
            val at = checkNotNull(spot.data.location)
            val calm = checkNotNull(spot.data.location2)
            for (tile in listOf(at, calm, calm.translate(20, 0))) {
                allocZoneCollision(tile)
            }
            val troll = spawnNpc(at, checkNotNull(ServerCacheManager.getNpc(WeatherTrollScript.TROLL.asRSCM(RSCMType.NPC))))
            player.placeAt(at.translate(1, 0))

            player.setBaseLevel("stat.sailing", 56)
            player.setCurrentLevel("stat.sailing", 56)
            collect(troll)
            assertEquals(0, count(WeatherTrollScript.EMPTY))

            player.setBaseLevel("stat.sailing", 57)
            player.setCurrentLevel("stat.sailing", 57)
            collect(troll)
            assertEquals(1, count(WeatherTrollScript.EMPTY))
            // Only one at a time.
            collect(troll)
            assertEquals(1, count(WeatherTrollScript.EMPTY))

            // Away from the calm spot the station only reads the wind.
            player.placeAt(calm.translate(20, 0))
            read()
            assertEquals(1, count(WeatherTrollScript.EMPTY))
            player.placeAt(calm)
            read()
            assertEquals(0, count(WeatherTrollScript.EMPTY))
            assertEquals(1, count(WeatherTrollScript.FULL))

            player.placeAt(at.translate(1, 0))
            val xp = player.statMap.getXP("stat.sailing")
            collect(troll)
            assertTrue(Charting.isCharted(player, spot))
            assertEquals(xp + 250, player.statMap.getXP("stat.sailing"))
            assertEquals(0, count(WeatherTrollScript.FULL))
            assertEquals(0, player.vars[WeatherTrollScript.STATION])
        }

    private fun GameTestScope.count(obj: String): Int = player.inv.count { it?.id == obj.asRSCM(RSCMType.OBJ) }

    private fun GameTestScope.collect(npc: Npc) {
        val index = (0 until 5).first { npc.type.actions.getOpOrNull(it).equals("Collect-data", ignoreCase = true) } + 1
        when (index) {
            1 -> player.opNpc1(npc)
            2 -> player.opNpc2(npc)
            3 -> player.opNpc3(npc)
            else -> player.opNpc4(npc)
        }
        advance(2)
        play()
    }

    private fun GameTestScope.read() {
        val item = checkNotNull(ServerCacheManager.getItem(WeatherTrollScript.EMPTY.asRSCM(RSCMType.OBJ)))
        val op = item.interfaceOptions.indexOfFirst { it.equals("Take-reading", ignoreCase = true) } + 1
        val slot = player.inv.indexOfFirst { it?.id == item.id }
        // Clicking an item closes whatever dialogue was left open.
        player.ifClose()
        player.withProtectedAccess {
            when (op) {
                1 -> opHeld1(slot)
                2 -> opHeld2(slot)
                3 -> opHeld3(slot)
                4 -> opHeld4(slot)
                else -> opHeld5(slot)
            }
        }
        advance(2)
        play()
    }

    /** Clicks through whatever dialogue is open. */
    private fun GameTestScope.play() {
        repeat(20) {
            val coroutine = player.activeCoroutine ?: return
            val modal = CONTINUES.entries.firstOrNull { player.ui.containsModal(it.key) }?.value
            if (coroutine.isAwaiting(ResumePauseButtonInput::class) && modal != null) {
                coroutine.resumeWith(ResumePauseButtonInput(modal, -1))
            }
            advance(1)
        }
        error("The dialogue never ended")
    }

    private companion object {
        val CONTINUES =
            mapOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
                "interface.objectbox" to "component.objectbox:universe",
            )
    }
}
