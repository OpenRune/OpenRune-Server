package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType

internal class PotionFamily(val vial: Int, private val doseObjs: List<Int>) {
    val maxDoses: Int
        get() = doseObjs.size

    val oneDose: Int
        get() = doseObjs.first()

    fun obj(doses: Int): Int = doseObjs[doses - 1]
}

internal data class PotionDoses(val family: PotionFamily, val doses: Int)

internal class PotionFamilies private constructor(private val byObj: Map<Int, PotionDoses>) {
    fun of(objId: Int): PotionDoses? = byObj[objId]

    val objs: Set<Int>
        get() = byObj.keys

    companion object {
        private val ROOTS = listOf("enum.prepot_families_4dose", "enum.prepot_families_2dose")

        fun load(): PotionFamilies {
            val byObj = HashMap<Int, PotionDoses>()
            for (root in ROOTS) {
                val families = ServerCacheManager.getEnum(root.asRSCM(RSCMType.ENUM)) ?: continue
                for (value in families.values.values) {
                    val doseEnum = ServerCacheManager.getEnum((value as Number).toInt()) ?: continue
                    val vial = (doseEnum.values[0] as? Number)?.toInt() ?: continue
                    val doseObjs = ArrayList<Int>()
                    while (true) {
                        val next = doseEnum.values[doseObjs.size + 1] ?: break
                        doseObjs += (next as Number).toInt()
                    }
                    if (doseObjs.isEmpty()) continue
                    val family = PotionFamily(vial, doseObjs)
                    doseObjs.forEachIndexed { index, obj ->
                        byObj.putIfAbsent(obj, PotionDoses(family, index + 1))
                    }
                }
            }
            return PotionFamilies(byObj)
        }
    }
}
