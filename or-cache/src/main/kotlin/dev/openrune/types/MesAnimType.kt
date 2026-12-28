package dev.openrune.types

import dev.openrune.definition.Definition
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.toml.rsconfig.RsTableHeaders

@RsTableHeaders("mesanim")
data class MesAnimType(
    override var id: Int = -1,
    public var len1: Int = -1,
    public var len2: Int = -1,
    public var len3: Int = -1,
    public var len4: Int = -1,
) : Definition {

    val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.MESANIM, id)

    fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.MESANIM)
}
