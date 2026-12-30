package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.enums.ArceuusEnums.arceuus_library_bookcases
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.ArceuusLibraryBooksRow
import org.rsmod.api.table.ArceuusLibraryOrdersRow
import org.rsmod.map.CoordGrid

/**
 * Where the books are. The library picks one of its orders and a bookcase to start from, then deals
 * the books out in that order, always leaving the same number of bookcases in between.
 */
@Singleton
class Bookcases
@Inject
constructor(private val random: GameRandom, private val books: LibraryBooks) {
    private val bookcases: List<CoordGrid> =
        arceuus_library_bookcases.backing.entries.sortedBy { it.key }.mapNotNull { it.value }
    private val orders: List<List<Int>> =
        ArceuusLibraryOrdersRow.all().map { row -> row.books.map { it.id } }
    private val stride = bookcases.size / books.all.size

    private var order = 0
    private var start = 0

    fun shuffle() {
        arrange(random.of(orders.size), random.of(bookcases.size))
    }

    fun arrange(order: Int, start: Int) {
        this.order = order
        this.start = start
    }

    /** A few bookcases take two turns when the books are dealt out, so they can hold two books. */
    fun booksAt(coords: CoordGrid): List<ArceuusLibraryBooksRow> =
        books.all.filter { find(it) == coords }

    fun find(book: ArceuusLibraryBooksRow): CoordGrid {
        val position = orders[order].indexOf(book.book.id)
        return bookcases[(start + position * stride) % bookcases.size]
    }
}
