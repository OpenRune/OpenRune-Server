package org.rsmod.content.other.treasuretrails

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import kotlin.random.Random
import org.rsmod.api.invtx.invClear
import org.rsmod.api.invtx.set
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

/**
 * The hard puzzle box. The tiles live in `inv.trail_puzzleinv`, which the client draws and slides
 * locally; each click is mirrored here so the server knows when the picture is whole.
 */
object ClueSlidePuzzle {
    const val INTERFACE = "interface.trail_slidepuzzle"
    const val PIECES = "component.trail_slidepuzzle:pieces"
    private const val INV = "inv.trail_puzzleinv"
    private const val THEME = "varp.if1"
    private const val SOLVED = "varp.trail_puzzle_solved"
    private const val HARD_BOX_NAME = "Puzzle box (hard)"
    private const val BOX_SUFFIX = "_puzzlebox"
    private const val THEMES = 3
    private val BOX_NAMES = setOf(HARD_BOX_NAME, "Puzzle box (master)")

    private val handOutBoxes =
        listOf(
            "obj.trail_clue_hard_riddle014_puzzlebox",
            "obj.trail_clue_hard_riddle018_puzzlebox",
            "obj.trail_clue_hard_riddle020_puzzlebox",
        )

    private val masterBoxes =
        listOf(
            "obj.trail_master_zulrah_puzzlebox",
            "obj.trail_master_cerberus_puzzlebox",
            "obj.trail_master_gnomechild_puzzlebox",
            "obj.trail_master_tob_puzzlebox",
        )

    private val masterThemes = listOf("zulrah", "cerberus", "gnomechild")

    private const val TOB_THEME = 9

    private val tobTiles =
        listOf(
            "obj.trail_slidingpuzzle_tob1",
            "obj.trail_slidingpuzzle_tob2",
            "obj.trail_slidingpuzzle_tob3",
            "obj.trail_slidingpuzzle_tob4",
            "obj.trail_slidingpuzzle_tob5",
            "obj.trail_slidingpuzzle_tob6",
            "obj.trail_slidingpuzzle_tob7",
            "obj.trail_slidingpuzzle_tob8",
            "obj.trail_slidingpuzzle_tob9",
            "obj.trail_slidingpuzzle_tob10",
            "obj.trail_slidingpuzzle_tob11",
            "obj.trail_slidingpuzzle_tob12",
            "obj.trail_slidingpuzzle_tob13",
            "obj.trail_slidingpuzzle_tob14",
            "obj.trail_slidingpuzzle_tob15",
            "obj.trail_slidingpuzzle_tob16",
            "obj.trail_slidingpuzzle_tob17",
            "obj.trail_slidingpuzzle_tob18",
            "obj.trail_slidingpuzzle_tob19",
            "obj.trail_slidingpuzzle_tob20",
            "obj.trail_slidingpuzzle_tob21",
            "obj.trail_slidingpuzzle_tob22",
            "obj.trail_slidingpuzzle_tob23",
            "obj.trail_slidingpuzzle_tob24",
        )

    private val masterBoxIds: Set<Int> by lazy {
        masterBoxes.mapTo(HashSet()) { it.asRSCM(RSCMType.OBJ) }
    }

    /**
     * Matches by id, never by symbol: resolving an obj's symbol is a linear scan of the whole obj
     * table, and this runs against every obj type in the cache.
     */
    internal fun isBox(type: ItemServerType): Boolean =
        type.name in BOX_NAMES || type.id in masterBoxIds

    val boxes: List<ItemServerType>
        get() = TrailTiers.puzzleBoxes

    fun held(player: Player): ItemServerType? =
        player.inv.objs.firstNotNullOfOrNull { obj ->
            obj?.let { TrailTiers.type(it.id) }?.takeIf(::isBox)
        }

    fun boxFor(step: ClueStep): ItemServerType? =
        TrailTiers.clueObjs(step.difficulty)
            .filter { TrailTiers.objStep(it) == step.rowId }
            .firstNotNullOfOrNull { clue ->
                RSCM.getRSCMOrNull(clue.symbol() + BOX_SUFFIX, RSCMType.OBJ)
                    ?.let(ServerCacheManager::getItem)
                    ?.takeIf { it.name == HARD_BOX_NAME }
            }

    fun handOut(step: ClueStep, random: GameRandom): ItemServerType {
        boxFor(step)?.let { return it }
        val pool = if (step.difficulty == TrailTiers.MASTER) masterBoxes else handOutBoxes
        val id = random.pick(pool).asRSCM(RSCMType.OBJ)
        return boxes.first { it.id == id }
    }

    fun solved(player: Player): Boolean = player.vars[SOLVED] == 1

    fun reset(player: Player) {
        VarPlayerIntMapSetter.set(player, SOLVED, 0)
        val puzzle = player.invMap.getOrPut(INV)
        player.invClear(puzzle)
        player.stopInvTransmit(puzzle)
    }

    fun ProtectedAccess.open(box: ItemServerType) {
        val puzzle = player.invMap.getOrPut(INV)
        val theme = themeOf(box)
        if (puzzle.isEmpty()) {
            VarPlayerIntMapSetter.set(player, SOLVED, 0)
            fill(puzzle, theme, SlidePuzzle.scrambled(Random.Default))
        }
        VarPlayerIntMapSetter.set(player, THEME, theme)
        invTransmit(puzzle)
        ifOpenMainModal(INTERFACE)
        ifSetEvents(PIECES, 0 until SlidePuzzle.CELLS, IfEvent.Op1)
    }

    fun ProtectedAccess.slide(cell: Int) {
        if (solved(player)) return
        val puzzle = player.invMap.getOrPut(INV)
        val theme = player.vars[THEME]
        val board = read(puzzle, theme)
        if (!SlidePuzzle.slide(board, cell)) return
        fill(puzzle, theme, board)
        invTransmit(puzzle)
        if (SlidePuzzle.isSolved(board)) {
            VarPlayerIntMapSetter.set(player, SOLVED, 1)
            mes("You have solved the puzzle!")
        }
    }

    private fun themeOf(box: ItemServerType): Int {
        val canonical = handOutBoxes.indexOf(box.symbol())
        val master = masterBoxes.indexOf(box.symbol())
        return when {
            canonical >= 0 -> canonical + 1
            master in masterThemes.indices -> THEMES + master + 1
            master >= 0 -> TOB_THEME
            else -> box.id % THEMES + 1
        }
    }

    private fun tile(theme: Int, index: Int): String {
        if (theme == TOB_THEME) return tobTiles[index]
        val number = "%02d".format(index + 1)
        return if (theme <= THEMES) {
            "obj.trail_slidingpuzzle${THEME_LETTERS[theme - 1]}$number"
        } else {
            "obj.trail_slidingpuzzle_${masterThemes[theme - THEMES - 1]}_$number"
        }
    }

    private fun fill(puzzle: org.rsmod.game.inv.Inventory, theme: Int, board: IntArray) {
        for (cell in board.indices) {
            puzzle.set(
                cell,
                if (board[cell] == SlidePuzzle.EMPTY) null
                else InvObj(tileType(theme, board[cell]), 1),
            )
        }
    }

    private fun read(puzzle: org.rsmod.game.inv.Inventory, theme: Int): IntArray {
        val ids = (0 until SlidePuzzle.TILES).map { tileType(theme, it).id }
        return IntArray(SlidePuzzle.CELLS) { cell ->
            val obj = puzzle[cell] ?: return@IntArray SlidePuzzle.EMPTY
            ids.indexOf(obj.id)
        }
    }

    private fun tileType(theme: Int, index: Int): ItemServerType =
        requireNotNull(ServerCacheManager.getItem(tile(theme, index).asRSCM(RSCMType.OBJ)))

    private val THEME_LETTERS = listOf("b", "c", "d")
}
