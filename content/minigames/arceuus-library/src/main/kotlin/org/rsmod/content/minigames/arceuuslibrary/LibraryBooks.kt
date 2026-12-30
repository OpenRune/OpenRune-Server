package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Singleton
import org.rsmod.api.table.ArceuusLibraryBooksRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

@Singleton
class LibraryBooks {
    val all: List<ArceuusLibraryBooksRow> = ArceuusLibraryBooksRow.all()

    fun byId(id: Int): ArceuusLibraryBooksRow = all.first { it.id == id }

    /** The library only parts with this book once it has played its part in the quest. */
    fun isAvailable(player: Player, book: ArceuusLibraryBooksRow): Boolean =
        book.bookGameval != VARLAMORE_ENVOY ||
            QuestRequirements.hasCompleted(player, DEPTHS_OF_DESPAIR)

    private companion object {
        const val VARLAMORE_ENVOY = "obj.hosidiusquest_book"
        const val DEPTHS_OF_DESPAIR = "quest_depthsofdespair"
    }
}

/** What the visitors call the book, which is also what its item says when examined. */
internal val ArceuusLibraryBooksRow.fullName: String
    get() = book.examine
