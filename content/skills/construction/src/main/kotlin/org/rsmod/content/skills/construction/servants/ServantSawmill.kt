package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess

object ServantSawmill {
    data class PlankConversion(val logObj: String, val plankObj: String, val cost: Int)

    val CONVERSIONS = listOf(
        PlankConversion("obj.logs", "obj.woodplank", 100),
        PlankConversion("obj.oak_logs", "obj.plank_oak", 250),
        PlankConversion("obj.teak_logs", "obj.plank_teak", 500),
        PlankConversion("obj.mahogany_logs", "obj.plank_mahogany", 1500),
    )

    fun sendToSawmill(
        access: ProtectedAccess,
        state: ServantState,
        logObj: String,
        count: Int,
    ): List<Pair<Int, Int>>? {
        val conversion = CONVERSIONS.find { it.logObj == logObj } ?: return null
        if (!state.type.canSawmill) return null
        val logsAvailable = access.inv.count(logObj)
        val toConvert = minOf(count, logsAvailable, state.type.capacity)
        if (toConvert <= 0) return null
        val totalCost = toConvert * conversion.cost
        if (access.inv.count("obj.coins") < totalCost) return null
        access.invDel(access.inv, logObj, toConvert)
        access.invDel(access.inv, "obj.coins", totalCost)
        val plankId = ServerCacheManager.getItem(conversion.plankObj.asRSCM(RSCMType.OBJ))?.id ?: return null
        return listOf(plankId to toConvert)
    }
}
