package org.rsmod.content.skills.construction

import org.rsmod.game.region.Region

class HouseSession(
    val ownerSlot: Int,
    val ownerName: String,
    val region: Region,
    val occupants: MutableSet<Int> = mutableSetOf(),
)
