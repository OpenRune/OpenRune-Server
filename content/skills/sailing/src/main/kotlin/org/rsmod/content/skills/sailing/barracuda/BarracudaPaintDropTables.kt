package org.rsmod.content.skills.sailing.barracuda

import dtx.rs.RSDropTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.game.entity.Player

/** What each course's on-time Marlin finishes roll (OSRS Wiki, Barracuda paint). */
public val temporTantrumPaintDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Tempor Tantrum Barracuda paint",
        tertiaries = rsPlayerTertiaryTable { 1 outOf 240 weight "obj.sailing_paint_barracuda" count 1 },
    )

public val jubblyJivePaintDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Jubbly Jive Barracuda paint",
        tertiaries = rsPlayerTertiaryTable { 1 outOf 220 weight "obj.sailing_paint_barracuda" count 1 },
    )

public val gwenithGlidePaintDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Gwenith Glide Barracuda paint",
        tertiaries = rsPlayerTertiaryTable { 1 outOf 400 weight "obj.sailing_paint_barracuda" count 1 },
    )
