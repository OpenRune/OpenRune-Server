package org.rsmod.game.vars

import dev.openrune.definition.type.VarBitType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import it.unimi.dsi.fastutil.ints.AbstractInt2IntMap
import it.unimi.dsi.fastutil.ints.Int2IntMap
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectSet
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

    public fun over(saved: VarPlayerIntMap): VarPlayerIntMap = VarPlayerIntMap(View(saved.backing))

    private inner class View(private val saved: Int2IntMap) : AbstractInt2IntMap() {
        override fun get(key: Int): Int = over(key, saved.get(key))

        override fun containsKey(key: Int): Boolean =
            saved.containsKey(key) || key in this@ShownVarBits

        override val size: Int
            get() = merged().size

        override fun int2IntEntrySet(): ObjectSet<Int2IntMap.Entry> = merged().int2IntEntrySet()

        private fun merged(): Int2IntMap {
            val merged = Int2IntOpenHashMap(saved)
            for (varBit in this@ShownVarBits.values.keys) {
                val varp = varBit.baseVar.id
                merged.put(varp, get(varp))
            }
            return merged
        }
    }
}
