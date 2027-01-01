package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.table.ArceuusLibraryBooksRow
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest
import org.rsmod.game.entity.Player

@Singleton
class LibraryBooks @Inject constructor(private val quest: DepthsOfDespairQuest) {
    val all: List<ArceuusLibraryBooksRow> = ArceuusLibraryBooksRow.all()
    val envoy: ArceuusLibraryBooksRow = all.first { it.bookGameval == "obj.hosidiusquest_book" }

    fun byId(id: Int): ArceuusLibraryBooksRow = all.first { it.id == id }

    fun isAvailable(player: Player, book: ArceuusLibraryBooksRow): Boolean =
        book.id != envoy.id || quest.hasReached(player, DepthsOfDespairQuest.STAGE_FIND_ENVOY)
}

internal val ArceuusLibraryBooksRow.fullName: String
    get() = book.examine
