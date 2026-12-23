package org.rsmod.content.skills.runecrafting.items

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseFiremakingLvl
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.AbyssalLanternRow
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AbyssalLanternEvents : PluginScript() {
    override fun ScriptContext.startup() {
        for (row in AbyssalLantern.lanterns) {
            onOpHeldU(row.logs, UNLIT) { light(row, it.secondSlot) }
            onOpHeld3(row.lantern) { extinguish(row, it.slot) }
            onOpHeld4(row.lantern) { objbox(row.lanternGameval, row.inspect) }
            for (other in AbyssalLantern.lanterns) {
                onOpHeldU(other.logs, row.lantern) {
                    objbox(row.lanternGameval, "The lantern is already lit. I should extinguish it first.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.light(row: AbyssalLanternRow, slot: Int) {
        if (!canLight(row)) return
        soundSynth("synth.skill_light_candle")
        delay(1)
        if (canLight(row) && replaceLantern(row, slot)) {
            mes("You light the abyssal lantern with ${row.logs.name.lowercase()}.")
        }
    }

    /** UNVERIFIED: the refusal for a low level, and that a lit lantern in the bank counts. */
    private fun ProtectedAccess.canLight(row: AbyssalLanternRow): Boolean {
        val level = row.lantern.param(params.statreq1_level)
        val refusal =
            when {
                ownsLitLantern() ->
                    "You cannot light the abyssal lantern as you already have one lit."
                "obj.tinderbox" !in inv -> "You need a tinderbox to light the abyssal lantern."
                player.baseFiremakingLvl < level ->
                    "You need a Firemaking level of $level to light this."
                inv.count(row.logsGameval) < LOGS_NEEDED ->
                    "You need six ${row.shortage} to light the abyssal lantern."
                else -> return true
            }
        mes(refusal)
        return false
    }

    private fun ProtectedAccess.ownsLitLantern(): Boolean {
        val bank = player.invMap.getOrPut("inv.bank")
        return AbyssalLantern.carried(player) != null ||
            AbyssalLantern.lanterns.any { it.lanternGameval in bank }
    }

    private fun ProtectedAccess.replaceLantern(row: AbyssalLanternRow, slot: Int): Boolean {
        val lantern = inv[slot]?.takeIf { it.isType(UNLIT) } ?: return false
        return player
            .invTransaction(inv) {
                val held = select(inv)
                delete {
                    from = held
                    obj = row.logs.id
                    strictCount = LOGS_NEEDED
                }
                delete {
                    from = held
                    obj = lantern.id
                    strictCount = 1
                    strictSlot = slot
                }
                insert {
                    into = held
                    obj = row.lantern.id
                    strictCount = 1
                    strictSlot = slot
                }
            }
            .success
    }

    private fun ProtectedAccess.extinguish(row: AbyssalLanternRow, slot: Int) {
        if (inv[slot]?.isType(row.lantern) != true) return
        val unlit = checkNotNull(ServerCacheManager.getItem(UNLIT.asRSCM(RSCMType.OBJ)))
        if (invReplaceSlot(inv, slot, 1, unlit).success) {
            mes("You extinguish the abyssal lantern.")
        }
    }

    private companion object {
        const val UNLIT = "obj.abyssal_lantern"
        const val LOGS_NEEDED = 6
    }
}
