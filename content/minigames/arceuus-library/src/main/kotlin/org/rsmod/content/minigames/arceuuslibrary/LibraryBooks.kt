package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Singleton
import org.rsmod.api.table.ArceuusLibraryBooksRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

@Singleton
class LibraryBooks {
    val all: List<ArceuusLibraryBooksRow> = ArceuusLibraryBooksRow.all()

    fun byId(id: Int): ArceuusLibraryBooksRow = all.first { it.id == id }

    fun isAvailable(player: Player, book: ArceuusLibraryBooksRow): Boolean =
        book.bookGameval != VARLAMORE_ENVOY ||
            QuestRequirements.hasReached(
                player,
                "quest_depthsofdespair",
                "varbit.hosidiusquest",
                RECOMMENDED_BY_GALANA,
            )

    private companion object {
        const val VARLAMORE_ENVOY = "obj.hosidiusquest_book"
        const val RECOMMENDED_BY_GALANA = 3
    }
}

internal val ArceuusLibraryBooksRow.fullName: String
    get() = book.examine
