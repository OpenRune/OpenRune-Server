package org.rsmod.game.loc

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import org.rsmod.map.CoordGrid

public data class LocInfo(
    public val layer: Int,
    public val coords: CoordGrid,
    public val entity: LocEntity,
) {
    public val id: Int
        get() = entity.id

    public val shape: LocShape
        get() = LocShape[shapeId]

    public val shapeId: Int
        get() = entity.shape

    public val angle: LocAngle
        get() = LocAngle[angleId]

    public val angleId: Int
        get() = entity.angle

    public fun turnAngle(rotations: Int = 1): LocAngle = angle.turn(rotations)

    public fun isType(type: ObjectServerType): Boolean = type.id == id

    public fun isType(gameval: String): Boolean = id == gameval.asRSCM(RSCMType.LOC)

    public val gameval: String
        get() = RSCM.getReverseMapping(RSCMType.LOC, id)
}
