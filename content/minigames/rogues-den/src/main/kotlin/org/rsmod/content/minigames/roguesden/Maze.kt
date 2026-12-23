package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.agilityLvl
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.thievingLvl
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.table.RoguesdenStageRow
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey

internal var Player.mazeExplained by boolVarBit("varbit.roguesden_maze_explained")
internal var Player.agilityUsed by intVarBit("varbit.roguesden_agility_used")
internal var Player.thievingUsed by intVarBit("varbit.roguesden_thieving_used")

internal const val BRIAN_NAME = "Brian O'Richard"
internal const val BRIAN = "npc.roguesden_mazemaster"
internal const val JEWEL = "obj.roguesden_gem"
internal const val FLASH_POWDER = "obj.roguesden_flash_powder"

internal val Player.isInMaze: Boolean
    get() = coords.level == 1 && MapSquareKey.from(coords) in Maze.SQUARES

/** What the maze takes from a player and how it lets go of them. */
class Maze @Inject constructor() {
    private val stages: List<RoguesdenStageRow> by lazy { RoguesdenStageRow.all() }

    fun ProtectedAccess.useAgility(levels: Int): Boolean {
        if (player.agilityLvl < levels) {
            return false
        }
        statSub("stat.agility", levels, 0)
        player.agilityUsed += levels
        return true
    }

    fun ProtectedAccess.useThieving(): Boolean {
        if (player.thievingLvl < 1) {
            return false
        }
        statSub("stat.thieving", 1, 0)
        player.thievingUsed++
        return true
    }

    /** What catches a player shows for two ticks before the maze lets go of them. */
    suspend fun ProtectedAccess.caught() {
        delay(2)
        leave()
    }

    suspend fun ProtectedAccess.leave() {
        val rate = rateAt(coords)
        fadeOverlay(0, 255, 0, 0, 50)
        delay(2)
        telejump(LOBBY, TeleportType.Exempt)
        resetAnim()
        loadDelay()
        delay(1)
        closeFadeOverlayNow()
        val wonPrize = inv.occupiedSpace() >= PRIZE_ITEMS
        takeMazeItems()
        payOut(rate, wonPrize)
    }

    private fun ProtectedAccess.takeMazeItems() {
        for (obj in MAZE_ITEMS) {
            val count = inv.count(obj)
            if (count > 0) {
                invDel(inv, obj, count)
            }
        }
    }

    private suspend fun ProtectedAccess.payOut(rate: Int, wonPrize: Boolean) {
        val thieving = player.thievingUsed * rate
        val agility = player.agilityUsed * rate
        player.thievingUsed = 0
        player.agilityUsed = 0
        statRestoreAll(RESTORED)
        if (thieving > 0) {
            player.statAdvance("stat.thieving", thieving / 10.0)
        }
        if (agility > 0) {
            player.statAdvance("stat.agility", agility / 10.0)
        }
        startDialogue {
            when {
                rate == 0 ->
                    chatNpcSpecific(
                        BRIAN_NAME, BRIAN, neutral,
                        "Oh dear, you really didn't get very far did you?",
                    )
                rate < SAFE_ROOM_RATE ->
                    chatNpcSpecific(
                        BRIAN_NAME, BRIAN, neutral,
                        "Well you didn't do too badly, but you didn't make it nearly as far as " +
                            "others have.",
                    )
                wonPrize ->
                    chatNpcSpecific(
                        BRIAN_NAME, BRIAN, happy,
                        "Wow you even managed to get the prize, well done!",
                    )
                else ->
                    chatNpcSpecific(BRIAN_NAME, BRIAN, happy, "Amazing, you made it so far!")
            }
            if (rate > 0) {
                mesbox(
                    "You gained:<br>${thieving / 10} Thieving Experience.<br>" +
                        "${agility / 10} Agility Experience."
                )
            }
        }
    }

    fun rateAt(coords: CoordGrid): Int =
        stages.firstOrNull { it.holds(coords) }?.rate ?: DEFAULT_RATE

    private fun RoguesdenStageRow.holds(coords: CoordGrid): Boolean =
        coords.x in southWest.x..northEast.x && coords.z in southWest.z..northEast.z

    internal companion object {
        val SQUARES =
            setOf(
                MapSquareKey(46, 78),
                MapSquareKey(46, 79),
                MapSquareKey(47, 78),
                MapSquareKey(47, 79),
            )
        val LOBBY = CoordGrid(3056, 4988, 1)
        val RESTORED = listOf("stat.prayer", "stat.agility", "stat.thieving")
        val MAZE_ITEMS =
            listOf(
                JEWEL,
                FLASH_POWDER,
                "obj.roguesden_puzzle_mosaic_tile1",
                "obj.roguesden_puzzle_mosaic_tile2",
                "obj.roguesden_puzzle_mosaic_tile3",
                "obj.roguesden_puzzle_mosaic_tile4",
            )

        /** Runs every tick for whoever is in the maze and works the traps. */
        const val TRAP_TIMER = "timer.roguesden_maze"
        const val DEFAULT_RATE = 3
        const val SAFE_ROOM_RATE = 120
        const val PRIZE_ITEMS = 4
    }
}
