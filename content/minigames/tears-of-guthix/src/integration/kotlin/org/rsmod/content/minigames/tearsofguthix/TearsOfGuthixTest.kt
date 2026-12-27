package org.rsmod.content.minigames.tearsofguthix

import kotlin.reflect.KClass
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.music.MusicModule
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.TogRewardRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript

@Execution(ExecutionMode.SAME_THREAD)
class TearsOfGuthixTest {
    @Test
    fun `xp for each tear grows with the xp in the skill up to sixty`() {
        assertEquals(670.0, TearsReward.xp(tears = 67, experience = 0, diaryBonus = false), 0.05)
        assertEquals(1165.6, TearsReward.xp(tears = 62, experience = 2_383, diaryBonus = false), 0.05)
        assertEquals(600.0, TearsReward.xp(tears = 10, experience = 13_500, diaryBonus = false), 0.05)
        assertEquals(600.0, TearsReward.xp(tears = 10, experience = 9_000_000, diaryBonus = false), 0.05)
        assertEquals(660.0, TearsReward.xp(tears = 10, experience = 9_000_000, diaryBonus = true), 0.05)
    }

    @Test
    fun GameTestState.`a visit takes the bowl back and is rewarded once`() =
        runTears {
            val juna = prepare()
            enter(juna)
            assertTrue(player.righthand != null)
            VarPlayerIntMapSetter.set(player, "varbit.tog_tears_collected", 100)
            val xp = player.totalXp()

            VarPlayerIntMapSetter.set(player, "varp.tog_end_clock", player.currentMapClock + 3)
            advance(40)

            assertNull(player.righthand)
            assertEquals(TearsRun.BEFORE_JUNA, player.coords)
            assertEquals(0, player.vars["varbit.tog_tears_collected"])
            assertEquals(xp + 100 * 10, player.totalXp())

            player.opLoc2(juna)
            advance(3)
            answer()
            advance(20)
            assertNull(player.righthand)
            assertEquals(TearsRun.BEFORE_JUNA, player.coords)
            assertFalse(TearsVisits.mayEnter(player))
        }

    @Test
    fun GameTestState.`the bowl is gone when the player is taken out of the cave`() =
        runTears {
            enter(prepare())
            VarPlayerIntMapSetter.set(player, "varbit.tog_tears_collected", 100)
            val xp = player.totalXp()

            player.placeAt(CoordGrid(3222, 3218, 0))
            advance(3)

            assertNull(player.righthand)
            assertEquals(xp, player.totalXp())
            assertEquals(0, player.vars["varbit.tog_tears_collected"])
        }

    @Test
    fun GameTestState.`Juna refuses somebody who holds something`() =
        runTears {
            val juna = prepare()
            player.righthand = InvObj("obj.bronze_sword")
            player.opLoc2(juna)
            advance(3)
            answer()
            advance(10)
            assertEquals("obj.bronze_sword".let(::InvObj).id, player.righthand?.id)
            assertEquals(TearsRun.BEFORE_JUNA, player.coords)
        }

    private fun GameTestState.runTears(test: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            TearStreams::class,
            MusicModule(),
            MUSIC_SCRIPT,
            TearsOfGuthixScript::class,
            Juna::class,
        ) {
            test()
        }

    private fun GameTestScope.prepare(): BoundLocInfo {
        for (x in 3240..3264 step 8) {
            for (z in 9504..9528 step 8) {
                allocZoneCollision(CoordGrid(x, z, 2))
            }
        }
        val juna =
            placeMapLoc(
                CoordGrid(3252, 9516, 2),
                "loc.tog_juna",
                LocShape.CentrepieceStraight,
                LocAngle.North,
            )
        VarPlayerIntMapSetter.set(player, "varbit.tog_juna_bowl", 2)
        player.placeAt(TearsRun.BEFORE_JUNA)
        advance(2)
        return juna
    }

    private fun GameTestScope.enter(juna: BoundLocInfo) {
        player.opLoc2(juna)
        advance(3)
        answer()
        advance(12)
        assertEquals(CoordGrid(3257, 9517, 2), player.coords)
    }

    /** Clicks through whatever is being said until nobody speaks any more. */
    private fun GameTestScope.answer() {
        repeat(8) {
            for ((interf, button) in CONTINUE) {
                if (player.ui.containsModal(interf)) {
                    player.resumeActiveCoroutine(ResumePauseButtonInput(button, -1))
                    return@repeat
                }
            }
        }
    }

    private fun Player.totalXp(): Int = TogRewardRow.all().sumOf { statMap.getXP(it.statGameval) }

    private companion object {
        @Suppress("UNCHECKED_CAST")
        val MUSIC_SCRIPT =
            Class.forName("org.rsmod.api.music.scripts.MusicRepositoryScript").kotlin
                as KClass<out PluginScript>

        val CONTINUE =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.messagebox" to "component.messagebox:continue",
            )
    }
}
