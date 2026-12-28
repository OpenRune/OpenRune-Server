package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.RoguesdenSectionRow
import org.rsmod.map.CoordGrid

@Singleton
class MazeExit @Inject constructor() {
    private val sections = RoguesdenSectionRow.all()

    /** The experience each drained level is worth when leaving the maze from [coords]. */
    fun experienceAt(coords: CoordGrid): Int =
        sections.firstOrNull { it.contains(coords) }?.experience ?: 0

    /** Sends the player back to the lobby, where Brian rewards them for how far they made it. */
    suspend fun returnToLobby(access: ProtectedAccess): Unit =
        with(access) {
            val rate = experienceAt(coords)
            val thieving = rate * drained(THIEVING)
            val agility = rate * drained(AGILITY)
            val carried = inv.occupiedSpace()

            telejump(RoguesDen.LOBBY, TeleportType.Exempt)
            player.leaveMaze()
            statAdvance(THIEVING, thieving.toDouble())
            statAdvance(AGILITY, agility.toDouble())

            startDialogue {
                when {
                    rate == 0 -> brian(laugh, "Oh dear, you really didn't get very far did you?")
                    rate < SAFE_EXPERIENCE ->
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
                        "You gained:<br>$thieving Thieving Experience.<br>" +
                            "$agility Agility Experience."
                    )
                }
            }
        }

    private fun ProtectedAccess.drained(stat: String): Int =
        (statBase(stat) - stat(stat)).coerceAtLeast(0)

    private fun RoguesdenSectionRow.contains(coords: CoordGrid): Boolean =
        areas.chunked(2).any { (southWest, northEast) ->
            coords.x in southWest.x..northEast.x && coords.z in southWest.z..northEast.z
        }

    private companion object {
        /** The experience per drained level at the safes, which only pay with a full run. */
        const val SAFE_EXPERIENCE = 12

        /** With this many items in the inventory, Brian takes it that one of them is the prize. */
        const val PRIZE_ITEMS = 4
    }
}
