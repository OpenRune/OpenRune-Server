package org.rsmod.game.ui

import dev.openrune.cache.filestore.definition.InterfaceType
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType

@JvmInline
public value class UserInterface(public val id: Int) {
    public constructor(type: InterfaceType) : this(type.id)

    public constructor(gameval: String) : this(gameval.asRSCM(RSCMType.INTERFACE))

    public val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.INTERFACE, id)

    public fun isType(other: String): Boolean = id == other.asRSCM(RSCMType.INTERFACE)

    public companion object {
        public val NULL: UserInterface = UserInterface(-1)
    }
}
