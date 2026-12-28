package org.rsmod.content.skills.hunter

import dev.openrune.types.aconverted.AreaType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class HunterTrapPlaces
@Inject
constructor(private val areas: AreaChecker, private val collision: CollisionFlagMap) {
    internal fun refusal(coords: CoordGrid): String? =
        PROHIBITED.backing.entries
            .firstOrNull { (area, _) -> areas.inArea(area.gameval, coords) }
            ?.value ?: INDOORS.takeIf { collision[coords.x, coords.z, coords.level] and CollisionFlag.ROOF != 0 }

    private companion object {
        val PROHIBITED by lazy { enum<AreaType, String>("hunter_trap_prohibited_areas") }
        const val INDOORS = "You can't lay a trap here."
    }
}
