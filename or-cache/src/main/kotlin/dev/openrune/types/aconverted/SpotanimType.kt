package dev.openrune.types.aconverted

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType

public data class SpotanimType(val id: Int) {

    public val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.SPOTANIM, id)

    public fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.SPOTANIM)
}
