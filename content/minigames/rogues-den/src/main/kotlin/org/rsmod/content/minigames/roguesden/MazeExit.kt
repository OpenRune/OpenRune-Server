package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource

@Singleton
class MazeExit @Inject constructor(private val sections: MazeSections) {
    /** Sends the player back to the lobby, where Brian rewards them for how far they made it. */
    suspend fun returnToLobby(access: ProtectedAccess): Unit =
        with(access) {
            val rate = sections.xpTenths(player)
            val thieving = rate * drained(THIEVING)
            val agility = rate * drained(AGILITY)
            val carried = inv.occupiedSpace()

            fadeOverlay(
                startColour = 0,
                startTransparency = 255,
                endColour = 0,
                endTransparency = 0,
                clientDuration = FADE_CYCLES,
            )
            delay(FADE_TICKS)
            telejump(RoguesDen.LOBBY, TeleportType.Exempt)
            resetAnim()
            loadDelay()
            closeFadeOverlayNow()

            player.leaveMaze()
            TrainingXpSource.note(player, "rogues_den")
            statAdvance(THIEVING, thieving / 10.0)
            TrainingXpSource.note(player, "rogues_den")
            statAdvance(AGILITY, agility / 10.0)

            startDialogue {
                when {
                    rate == 0 -> brian(laugh, "Oh dear, you really didn't get very far did you?")
                    rate < SAFE_XP_TENTHS ->
                        brian(
                            neutral,
                            "Well you didn't do too badly, but you didn't make it nearly as far " +
                                "as others have.",
                        )
                    carried < PRIZE_ITEMS -> brian(happy, "Amazing, you made it so far!")
                    else -> brian(happy, "Wow you even managed to get the prize, well done!")
                }
                if (rate > 0) {
                    mesbox(
                        "You gained:<br>${thieving / 10} Thieving Experience.<br>" +
                            "${agility / 10} Agility Experience."
                    )
                }
            }
        }

    private fun ProtectedAccess.drained(stat: String): Int =
        (statBase(stat) - stat(stat)).coerceAtLeast(0)

    private companion object {
        const val FADE_CYCLES = 50
        const val FADE_TICKS = 2

        /** The rate at the safes, which only pay with a full run. */
        const val SAFE_XP_TENTHS = 120

        /** UNVERIFIED: with this many items, Brian takes it that one of them is the prize. */
        const val PRIZE_ITEMS = 4
    }
}
