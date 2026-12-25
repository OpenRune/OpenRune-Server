package org.rsmod.content.travel.balloons

import dev.openrune.types.ItemServerType
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.BalloonLogRow

/** Paying for a flight, and the log crates beside every basket. */
object BalloonLogs {
    const val CAPACITY = 100
    const val STORAGE_FIRST = "varbit.balloon_storage_first"

    fun logOf(obj: Int): BalloonLogRow = BalloonLogRow.all().first { it.obj.id == obj }

    suspend fun ProtectedAccess.payFare(log: BalloonLogRow, cost: Int): Boolean {
        val stored = vars[log.storageVarbit]
        val held = invTotal(inv, log.objGameval)
        val fromStorage =
            when {
                stored >= cost && held >= cost ->
                    vars[STORAGE_FIRST] == 1 ||
                        choice2("Use logs from inventory", false, "Use logs from storage", true)
                stored >= cost -> true
                held >= cost -> false
                else -> {
                    val logs = log.obj.name.lowercase()
                    val needed = if (cost == 1) logs.removeSuffix("s") else logs
                    mes("You need $cost $needed to make this trip.")
                    return false
                }
            }
        if (!fromStorage) {
            return invDel(inv, log.objGameval, cost).success
        }
        val left = vars[log.storageVarbit]
        if (left < cost) {
            return false
        }
        vars[log.storageVarbit] = left - cost
        return true
    }

    /** Moves up to [requested] logs of [log], unnoted first, into its crate. Returns the count. */
    fun ProtectedAccess.depositLogs(log: BalloonLogRow, requested: Int): Int {
        val stored = vars[log.storageVarbit]
        val limit = minOf(requested, CAPACITY - stored)
        var moved = 0
        for (obj in listOf(log.objGameval, log.notedGameval)) {
            val take = minOf(limit - moved, invTotal(inv, obj))
            if (take > 0 && invDel(inv, obj, take).success) {
                moved += take
            }
        }
        vars[log.storageVarbit] = stored + moved
        return moved
    }

    suspend fun ProtectedAccess.storeLogs() {
        val held =
            BalloonLogRow.all().filter {
                invTotal(inv, it.objGameval) + invTotal(inv, it.notedGameval) > 0
            }
        if (held.isEmpty()) {
            mes("You have no logs that you are able to store right now.")
            return
        }
        val choices = held.map { it.obj.name }
        val picked = menu("Which of your logs would you like to store?", false, choices)
        ifClose()
        storeType(held.getOrNull(picked) ?: return)
    }

    suspend fun ProtectedAccess.storeUsed(obj: ItemServerType) {
        val log = BalloonLogRow.all().firstOrNull { obj.id == it.obj.id || obj.id == it.noted.id }
        if (log == null) {
            mes(constants.dm_default)
            return
        }
        storeType(log)
    }

    private suspend fun ProtectedAccess.storeType(log: BalloonLogRow) {
        if (vars[log.storageVarbit] >= CAPACITY) {
            mes("You have no room for any more logs of that type.")
            return
        }
        val carried = invTotal(inv, log.objGameval) + invTotal(inv, log.notedGameval)
        val requested =
            if (carried > 1) countDialog("How many logs would you like to store?") else 1
        val moved = depositLogs(log, requested)
        if (moved > 0) {
            val total = vars[log.storageVarbit]
            objbox(
                log.objGameval,
                "You put the ${log.obj.name} in the crate. You now have $total stored.",
            )
        }
    }

    suspend fun ProtectedAccess.choosePreference() {
        mesbox(
            "When you travel with logs in storage as well as your inventory, which would you " +
                "like to use? This can be changed at any of the storage crates."
        )
        vars[STORAGE_FIRST] =
            choice2(
                "Take logs from storage first.",
                1,
                "Ask me what logs to use every time.",
                0,
                title = "Which logs would you like to use up first?",
            )
    }

    suspend fun ProtectedAccess.checkCrate() {
        val counts =
            BalloonLogRow.all().map { "${vars[it.storageVarbit]} ${it.obj.name.lowercase()}" }
        mesbox(
            "This crate currently contains ${counts.dropLast(1).joinToString(", ")} and " +
                "${counts.last()}."
        )
    }
}
