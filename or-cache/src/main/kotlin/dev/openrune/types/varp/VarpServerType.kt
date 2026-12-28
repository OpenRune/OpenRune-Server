package dev.openrune.types.varp

import dev.openrune.definition.Definition
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.toml.rsconfig.RsTableHeaders

@RsTableHeaders("varp")
public data class VarpServerType(
    override var id: Int = -1,
    var bitProtect: Boolean = false,
    var configType: Int = -1,
    var scope: VarpLifetime = VarpLifetime.Perm,
    var transmit: VarpTransmitLevel = VarpTransmitLevel.OnSetAlways,
) : Definition {

    public val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.VARP, id)

    public fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.VARP)

    public fun isType(other: VarpServerType): Boolean = id == other.id
}
