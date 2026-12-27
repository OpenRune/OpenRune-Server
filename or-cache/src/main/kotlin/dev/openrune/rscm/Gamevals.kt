package dev.openrune.rscm

import dev.openrune.cache.filestore.definition.InterfaceType
import dev.openrune.definition.type.DBRowType
import dev.openrune.definition.type.DBTableType
import dev.openrune.definition.type.VarBitType
import dev.openrune.definition.type.widget.ComponentType
import dev.openrune.rscm.RSCM.asRSCM

public val DBRowType.gameval: String
    get() = RSCM.getReverseMapping(RSCMType.DBROW, id)

public val DBTableType.gameval: String
    get() = RSCM.getReverseMapping(RSCMType.DBTABLE, id)

public val VarBitType.gameval: String
    get() = RSCM.getReverseMapping(RSCMType.VARBIT, id)

public val InterfaceType.gameval: String
    get() = RSCM.getReverseMapping(RSCMType.INTERFACE, id)

public val ComponentType.gameval: String
    get() = RSCM.getReverseMapping(RSCMType.COMPONENT, packed)

public fun DBRowType.isType(other: String): Boolean = id == other.asRSCM(RSCMType.DBROW)

public fun DBTableType.isType(other: String): Boolean = id == other.asRSCM(RSCMType.DBTABLE)

public fun VarBitType.isType(other: String): Boolean = id == other.asRSCM(RSCMType.VARBIT)
