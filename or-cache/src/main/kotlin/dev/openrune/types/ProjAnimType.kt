package dev.openrune.types

import dev.openrune.definition.Definition
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.toml.rsconfig.RsTableHeaders

@RsTableHeaders("projectile")
data class ProjAnimType(
    override var id: Int = -1,
    var startHeight: Int = 0,
    var endHeight: Int = 0,
    var delay: Int = 0,
    var angle: Int = 0,
    var lengthAdjustment: Int = 0,
    var progress: Int = 11,
    var stepMultiplier: Int = 5,
    var minEndTime: Int = 0,
    var roundImpactUp: Boolean = false,
    /** Measures the flight from the shooter's south-west tile instead of its nearest edge. */
    var originDistance: Boolean = false,
) : Definition {

    val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.PROJANIM, id)

    fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.PROJANIM)
}
