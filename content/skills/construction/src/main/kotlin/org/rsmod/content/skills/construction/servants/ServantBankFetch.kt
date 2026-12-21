package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess

object ServantBankFetch {
    fun fetchFromBank(
        access: ProtectedAccess,
        state: ServantState,
        objName: String,
        count: Int,
    ): List<Pair<Int, Int>> {
        val available = access.bank.count(objName)
        if (available <= 0) return emptyList()
        val toFetch = minOf(count, available, state.type.capacity)
        val result = access.invDel(access.bank, objName, toFetch, strict = true)
        if (result.failure) return emptyList()
        val objId = ServerCacheManager.getItem(objName.asRSCM(RSCMType.OBJ))?.id ?: return emptyList()
        return listOf(objId to toFetch)
    }
}
