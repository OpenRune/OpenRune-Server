package org.rsmod.content.skills.sailing.seacombat

import dev.openrune.types.dbcol.DbHelper
import org.rsmod.content.skills.sailing.BoatFacilities

/**
 * A boat cannon's stats: its `sailing_boat_facility` row and that row's `sailing_combat_facility`
 * data (accuracy, strength, the best cannonball it fires, its rate and reach). The combat table's
 * Sailing level is empty in the cache; the facility's own building level is the one it takes
 *.
 */
public data class CannonStats(
    val loc: Int,
    val facilityRow: Int,
    val dataRow: Int,
    val accuracy: Int,
    val strength: Int,
    val maxTier: Int,
    val attackRate: Int,
    val range: Int,
    val sailingLevel: Int,
    val rangedLevel: Int,
)

public object Cannons {
    private const val COMBAT = "dbcol.sailing_combat_facility"

    /**
     * Wiki (Cannon (facility)): every cannon reaches 15 tiles. The cache's `attack_range` says 10,
     * which isn't how far they fire live, so the Wiki's is used.
     */
    public const val DEFAULT_RANGE: Int = 15

    private val byLoc: Map<Int, CannonStats> by lazy {
        val stats = HashMap<Int, CannonStats>()
        for (row in DbHelper.table("dbtable.sailing_boat_facility")) {
            val data = int(row, "dbcol.sailing_boat_facility:combat_facility_data") ?: continue
            val facility = BoatFacilities.facility(row.id) ?: continue
            if (facility.crewFacility != CREW_CANNON) continue
            val combat = runCatching { DbHelper.row(data) }.getOrNull() ?: continue
            for (loc in facility.locs) {
                stats[loc] =
                    CannonStats(
                        loc = loc,
                        facilityRow = row.id,
                        dataRow = data,
                        accuracy = int(combat, "$COMBAT:accuracy") ?: 0,
                        strength = int(combat, "$COMBAT:damage") ?: 0,
                        maxTier = int(combat, "$COMBAT:ammunition_max_tier") ?: 1,
                        attackRate = int(combat, "$COMBAT:attack_rate") ?: 7,
                        range = DEFAULT_RANGE,
                        sailingLevel =
                            int(combat, "$COMBAT:sailing_level_required")?.takeIf { it > 0 } ?: facility.sailingLevel,
                        rangedLevel = int(combat, "$COMBAT:ranged_level_required") ?: 1,
                    )
            }
        }
        stats
    }

    public fun of(loc: Int): CannonStats? = byLoc[loc]

    public val all: Collection<CannonStats>
        get() = byLoc.values

    private fun int(row: DbHelper, column: String): Int? =
        runCatching { row.getColumn(column).column.values?.firstOrNull() as Int? }.getOrNull()

    /** `crew_facility` of a cannon (`sailing_boat_facility`). */
    private const val CREW_CANNON = 8
}
