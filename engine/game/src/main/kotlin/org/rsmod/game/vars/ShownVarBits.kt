package org.rsmod.game.vars

import dev.openrune.definition.type.VarBitType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap
import org.rsmod.utils.bits.withBits

public class ShownVarBits {
    private val values = HashMap<VarBitType, Int>()

    public operator fun set(varBit: VarBitType, value: Int) {
        VarPlayerIntMap.assertVarBitBounds(varBit, value)
        values[varBit] = value
    }

    public operator fun contains(varp: Int): Boolean = values.keys.any { it.baseVar.id == varp }

    public fun over(varp: Int, saved: Int): Int =
        values.entries.fold(saved) { packed, (varBit, value) ->
            if (varBit.baseVar.id == varp) packed.withBits(varBit.bits, value) else packed
        }

    public fun over(saved: VarPlayerIntMap): VarPlayerIntMap {
        if (values.isEmpty()) return saved
        val shown = Int2IntOpenHashMap(saved.backing)
        for ((varBit, value) in values) {
            val varp = varBit.baseVar.id
            shown[varp] = shown.getOrDefault(varp, 0).withBits(varBit.bits, value)
        }
        return VarPlayerIntMap(shown)
    }
}
