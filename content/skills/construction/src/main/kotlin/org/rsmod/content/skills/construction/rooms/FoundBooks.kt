package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.PohBookcaseBookEnums
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

internal object FoundBooks {
    val BOOKS: Map<Int, ItemServerType> =
        PohBookcaseBookEnums.poh_bookcase_books.backing.entries.associate { (line, book) ->
            line to checkNotNull(book)
        }

    private val lines: Map<Int, Int> = BOOKS.entries.associate { (line, book) -> book.id to line }

    private val SAVED =
        listOf(
            "varp.poh_books_found_1",
            "varp.poh_books_found_2",
            "varp.poh_books_found_3",
            "varp.poh_books_found_4",
            "varp.poh_books_found_5",
            "varp.poh_books_found_6",
        )

    /** What the script of the window reads. Other windows use these varps as well. */
    private val SHOWN =
        listOf(
            "varp.macro_bee_pos_1",
            "varp.if1",
            "varp.if2",
            "varp.if3",
            "varp.if4",
            "varp.if5",
        )

    fun verify() {
        check(BOOKS.keys.max() < SAVED.size * Int.SIZE_BITS) {
            "The bookcase has more books than the ${SAVED.size} varps can keep."
        }
    }

    fun add(player: Player, obj: Int) {
        val line = lines[obj] ?: return
        val varp = SAVED[line / Int.SIZE_BITS]
        VarPlayerIntMapSetter.set(player, varp, player.vars[varp] or bit(line))
    }

    fun has(player: Player, line: Int): Boolean =
        player.vars[SAVED[line / Int.SIZE_BITS]] and bit(line) != 0

    fun show(player: Player) {
        for ((saved, shown) in SAVED.zip(SHOWN)) {
            VarPlayerIntMapSetter.set(player, shown, player.vars[saved])
        }
    }

    private fun bit(line: Int): Int = 1 shl line % Int.SIZE_BITS
}
