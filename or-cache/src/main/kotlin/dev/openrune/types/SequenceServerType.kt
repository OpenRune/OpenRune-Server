package dev.openrune.types

import dev.openrune.definition.Definition
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.toml.rsconfig.RsTableHeaders

@RsTableHeaders("anims")
data class SequenceServerType(
    override var id: Int = -1,
    var priority: Int = 5,
    var tickDuration: Int = 0,
    var maxLoops: Int = 99,
    var totalDelay: Int = 0,
) : Definition {
    val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.SEQ, id)

    val internalName: String
        get() = gameval

    public fun isType(seq: String): Boolean {
        return this.id == seq.asRSCM(RSCMType.SEQ)
    }
}
