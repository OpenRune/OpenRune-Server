package org.rsmod.api.analytics

import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.map.CoordGrid

public object CombatZone {
    public fun of(areas: AreaChecker, coords: CoordGrid): String {
        if (areas.inArea("area.revenant_caves", coords)) {
            return "revenant_caves"
        }
        if (inBountyHunterCrater(coords)) {
            return "bounty_hunter"
        }
        if (coords.isInWildernessBasic() || areas.inArea("area.wilderness", coords)) {
            return "wilderness"
        }
        return "world"
    }

    public fun isBoss(gameval: String, name: String, combatLevel: Int, hitpoints: Int): Boolean {
        val key = gameval.lowercase()
        val label = name.lowercase()
        return key.contains("boss") ||
            label.contains("boss") ||
            combatLevel >= 150 ||
            hitpoints >= 200
    }

    public fun inBountyHunterCrater(coords: CoordGrid): Boolean =
        coords.level == 0 && coords.x in BH_MIN_X..BH_MAX_X && coords.z in BH_MIN_Z..BH_MAX_Z

    private const val BH_MIN_X = 3392
    private const val BH_MAX_X = 3455
    private const val BH_MIN_Z = 4032
    private const val BH_MAX_Z = 4095
}
