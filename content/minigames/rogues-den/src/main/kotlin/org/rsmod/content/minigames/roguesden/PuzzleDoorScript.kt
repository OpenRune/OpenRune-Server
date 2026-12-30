package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PuzzleDoorScript
@Inject
constructor(
    private val doors: MazeDoors,
    private val traps: HiddenTraps,
    private val locRepo: LocRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(MOSAIC_DOOR) { openPuzzle(it.loc) { ifOpenMain(MOSAIC) } }
        for ((tile, button) in RoguesDen.TILES.zip(TILE_BUTTONS)) {
            onIfModalButton(button) { insertTile(tile) }
        }

        onOpLoc1(DIAL_DOOR) { openPuzzle(it.loc) { showDials() } }
        for ((dial, button) in DIAL_BUTTONS.withIndex()) {
            onIfModalButton(button) { turnDial(dial, clockwise = it.op == IfButtonOp.Op1) }
        }
    }

    private suspend fun ProtectedAccess.openPuzzle(
        door: BoundLocInfo,
        open: suspend ProtectedAccess.() -> Unit,
    ) {
        arriveDelay()
        if (door.isBefore(coords)) {
            mes(MazeDoorScript.WONT_OPEN)
            return
        }
        faceLoc(door)
        open()
    }

    private suspend fun ProtectedAccess.insertTile(tile: String) {
        val door = doorHere(MOSAIC_DOOR) ?: return
        if (tile !in inv) return
        ifClose()
        if (tile != RoguesDen.TILES.first()) {
            traps.spring(this, MazeTrap.FloorSpikes.message)
            return
        }
        invDel(inv, tile, 1)
        mes("A perfect match!")
        doors.passPuzzleDoor(this, door)
    }

    /** A door that is not in the middle of being solved first turns some dials by itself. */
    // UNVERIFIED: the wiki has the three turns, but not how fast they follow each other.
    private suspend fun ProtectedAccess.showDials() {
        ifOpenMain(DIALS)
        val puzzle = dials()
        if (!puzzle.solved) {
            for ((dial, button) in DIAL_BUTTONS.withIndex()) {
                ifSetAnim(button, ServerCacheManager.getAnim(pose(puzzle[dial])))
            }
            return
        }
        val turns =
            List(SCRAMBLE_TURNS) {
                puzzle.turn(random.of(DialPuzzle.DIALS), clockwise = random.randomBoolean())
            }
        save(puzzle)
        for (turn in turns) {
            delay(1)
            if (!player.ui.containsModal(DIALS)) return
            show(turn)
        }
    }

    // UNVERIFIED: the sound, and whether the door opens the way the mosaic door does.
    private suspend fun ProtectedAccess.turnDial(dial: Int, clockwise: Boolean) {
        val door = doorHere(DIAL_DOOR) ?: return
        val puzzle = dials()
        show(puzzle.turn(dial, clockwise))
        save(puzzle)
        delay(1)
        if (puzzle.solved) {
            ifClose()
            doors.passPuzzleDoor(this, door)
        }
    }

    private fun ProtectedAccess.show(turns: List<DialPuzzle.Turn>) {
        soundSynth("synth.rogue_gear_select")
        for (turn in turns) {
            val seqs = if (turn.clockwise) CLOCKWISE else ANTICLOCKWISE
            ifSetAnim(DIAL_BUTTONS[turn.dial], ServerCacheManager.getAnim(seqs[turn.from]))
        }
    }

    /** The turns stay on their last frame, so they double as the poses that they end in. */
    private fun pose(direction: Int): String =
        if (direction == DialPuzzle.UP) UPRIGHT else CLOCKWISE[direction - 1]

    private fun ProtectedAccess.dials() = DialPuzzle(DIAL_VARBITS.map { vars[it] })

    private fun ProtectedAccess.save(puzzle: DialPuzzle) {
        for ((dial, varbit) in DIAL_VARBITS.withIndex()) vars[varbit] = puzzle[dial]
    }

    /** Players stand on the tile of the door while they work on its puzzle. */
    private fun ProtectedAccess.doorHere(type: String): BoundLocInfo? {
        val config = ServerCacheManager.getObject(type) ?: return null
        return locRepo.findExact(coords, config)?.let { BoundLocInfo(it, config) }
    }

    private companion object {
        const val MOSAIC_DOOR = "loc.roguesden_puzzle_door_mosaic"
        const val MOSAIC = "interface.roguesden_mosaic"
        const val DIAL_DOOR = "loc.roguesden_puzzle_door_rotation"
        const val DIALS = "interface.roguesden_dials"
        const val SCRAMBLE_TURNS = 3

        /** In the order of [RoguesDen.TILES]. */
        val TILE_BUTTONS =
            listOf(
                "component.roguesden_mosaic:tile1",
                "component.roguesden_mosaic:tile2",
                "component.roguesden_mosaic:tile3",
                "component.roguesden_mosaic:tile4",
            )

        val DIAL_BUTTONS =
            listOf(
                "component.roguesden_dials:dial_top_left",
                "component.roguesden_dials:dial_top_middle",
                "component.roguesden_dials:dial_top_right",
                "component.roguesden_dials:dial_middle_left",
                "component.roguesden_dials:dial_middle_middle",
                "component.roguesden_dials:dial_middle_right",
                "component.roguesden_dials:dial_bottom_left",
                "component.roguesden_dials:dial_bottom_middle",
                "component.roguesden_dials:dial_bottom_right",
            )

        val DIAL_VARBITS =
            listOf(
                "varbit.roguesden_puzzle_dial0",
                "varbit.roguesden_puzzle_dial1",
                "varbit.roguesden_puzzle_dial2",
                "varbit.roguesden_puzzle_dial3",
                "varbit.roguesden_puzzle_dial4",
                "varbit.roguesden_puzzle_dial5",
                "varbit.roguesden_puzzle_dial6",
                "varbit.roguesden_puzzle_dial7",
                "varbit.roguesden_puzzle_dial8",
            )

        const val UPRIGHT = "seq.roguesden_interface_dial"

        /** Both by the direction that the dial turns away from, clockwise from the top. */
        val CLOCKWISE =
            listOf(
                "seq.roguesden_interface_dial_ne_clockwise",
                "seq.roguesden_interface_dial_es_clockwise",
                "seq.roguesden_interface_dial_sw_clockwise",
                "seq.roguesden_interface_dial_wn_clockwise",
            )
        val ANTICLOCKWISE =
            listOf(
                "seq.roguesden_interface_dial_nw_anticlockwise",
                "seq.roguesden_interface_dial_en_anticlockwise",
                "seq.roguesden_interface_dial_se_anticlockwise",
                "seq.roguesden_interface_dial_ws_anticlockwise",
            )
    }
}
