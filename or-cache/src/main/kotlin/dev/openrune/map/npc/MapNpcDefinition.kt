package dev.openrune.map.npc

import org.rsmod.game.map.Direction

@JvmInline
public value class MapNpcDefinition(public val packed: Long) {
    public val id: Int
        get() = ((packed shr ID_BIT_OFFSET) and ID_BIT_MASK).toInt()

    public val localX: Int
        get() = ((packed shr X_BIT_OFFSET) and X_BIT_MASK).toInt()

    public val localZ: Int
        get() = ((packed shr Z_BIT_OFFSET) and Z_BIT_MASK).toInt()

    public val level: Int
        get() = ((packed shr LEVEL_BIT_OFFSET) and LEVEL_BIT_MASK).toInt()

    public val facing: Direction?
        get() {
            val code = ((packed shr FACING_BIT_OFFSET) and FACING_BIT_MASK).toInt()
            return if (code == 0) null else Direction[code - 1]
        }

    public constructor(
        id: Int,
        localX: Int,
        localZ: Int,
        level: Int,
        facing: Direction? = null,
    ) : this(pack(id, localX, localZ, level, facing))

    override fun toString(): String {
        return "MapNpcDefinition(id=$id, localX=$localX, localZ=$localZ, level=$level, " +
            "facing=$facing)"
    }

    private companion object {
        private const val ID_BIT_COUNT = 16
        private const val Z_BIT_COUNT = 6
        private const val X_BIT_COUNT = 6
        private const val LEVEL_BIT_COUNT = 2
        private const val FACING_BIT_COUNT = 4

        private const val ID_BIT_OFFSET = 0
        private const val Z_BIT_OFFSET = ID_BIT_OFFSET + ID_BIT_COUNT
        private const val X_BIT_OFFSET = Z_BIT_OFFSET + Z_BIT_COUNT
        private const val LEVEL_BIT_OFFSET = X_BIT_OFFSET + X_BIT_COUNT
        private const val FACING_BIT_OFFSET = LEVEL_BIT_OFFSET + LEVEL_BIT_COUNT

        private const val ID_BIT_MASK = (1L shl ID_BIT_COUNT) - 1
        private const val Z_BIT_MASK = (1L shl Z_BIT_COUNT) - 1
        private const val X_BIT_MASK = (1L shl X_BIT_COUNT) - 1
        private const val LEVEL_BIT_MASK = (1L shl LEVEL_BIT_COUNT) - 1
        private const val FACING_BIT_MASK = (1L shl FACING_BIT_COUNT) - 1

        private fun pack(
            id: Int,
            localX: Int,
            localZ: Int,
            level: Int,
            facing: Direction?,
        ): Long {
            require(id in 0..ID_BIT_MASK) {
                "`id` value must be within range [0..$ID_BIT_MASK]. (id=$id)"
            }
            val facingCode = if (facing == null) 0L else (facing.id + 1).toLong()
            return ((id.toLong() and ID_BIT_MASK) shl ID_BIT_OFFSET) or
                ((localZ.toLong() and Z_BIT_MASK) shl Z_BIT_OFFSET) or
                ((localX.toLong() and X_BIT_MASK) shl X_BIT_OFFSET) or
                ((level.toLong() and LEVEL_BIT_MASK) shl LEVEL_BIT_OFFSET) or
                ((facingCode and FACING_BIT_MASK) shl FACING_BIT_OFFSET)
        }
    }
}
