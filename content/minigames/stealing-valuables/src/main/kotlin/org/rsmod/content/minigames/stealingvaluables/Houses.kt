package org.rsmod.content.minigames.stealingvaluables

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.table.StealingValuablesHouseRow
import org.rsmod.map.CoordGrid

class Houses @Inject constructor(private val areas: AreaChecker) {
    val all: List<StealingValuablesHouseRow> = StealingValuablesHouseRow.all()

    fun at(coords: CoordGrid): StealingValuablesHouseRow? = all.firstOrNull { isInside(it, coords) }

    fun isInside(house: StealingValuablesHouseRow, coords: CoordGrid): Boolean =
        areas.inArea(house.areaGameval, coords)
}
