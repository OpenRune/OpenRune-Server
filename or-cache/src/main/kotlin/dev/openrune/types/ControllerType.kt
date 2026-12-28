package dev.openrune.types

import dev.openrune.definition.Definition
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType

class ControllerType(override var id: Int) : Definition {

    val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.CONTROLLER, id)

    fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.CONTROLLER)
}
