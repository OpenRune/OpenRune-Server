package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.table.FossilIslandFossilRow
import org.rsmod.api.table.FossilIslandFossilSizeRow
import org.rsmod.game.inv.InvObj

internal object Fossils {
    const val LARGE = 2
    const val PLANT = 4

    val all: List<FossilIslandFossilRow> by lazy {
        FossilIslandFossilRow.all().sortedBy { it.storageSlot }
    }

    val sizes: List<FossilIslandFossilSizeRow> by lazy {
        FossilIslandFossilSizeRow.all().sortedBy { it.size }
    }

    private val byObj: Map<Int, FossilIslandFossilRow> by lazy { all.associateBy { it.fossil.id } }

    fun of(obj: InvObj?): FossilIslandFossilRow? = obj?.let { byObj[it.id] }
}
