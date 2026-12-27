package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.ShadePyreRow
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Logs soaked in sacred oil burn hot enough to cremate the remains of a shade. */
class SacredOil : PluginScript() {
    override fun ScriptContext.startup() {
        for (pyre in ShadePyreRow.all()) {
            for (vial in SACRED_OIL) {
                onOpHeldU(vial, pyre.logs) { startSoaking(pyre) }
            }
        }
        onPlayerQueueWithArgs<Soaking>("queue.shade_pyre_soak") { soak(it.args) }
    }

    private suspend fun ProtectedAccess.startSoaking(pyre: ShadePyreRow) {
        val servings =
            SACRED_OIL.indices.sumOf { dosesIn(it) / pyre.oilDoses * inv.count(SACRED_OIL[it]) }
        val possible = minOf(inv.count(pyre.logs.internalName), servings)
        if (possible <= 1) {
            if (!soakOne(pyre)) {
                // UNVERIFIED: the answer to using too few doses was not recorded.
                mes(constants.dm_default)
            }
            return
        }
        val menu =
            SkillMultiConfig(
                verb = "make",
                entries = listOf(SkillMultiEntry(pyre.pyreLogs.internalName)),
                maxCountProvider = { _, _ -> possible },
            )
        openSkillMulti(menu) { soak(Soaking(pyre, it.amount)) }
    }

    private fun ProtectedAccess.soak(task: Soaking) {
        if (soakOne(task.pyre) && task.logsLeft > 1) {
            weakQueue("queue.shade_pyre_soak", SOAK_TICKS, task.copy(logsLeft = task.logsLeft - 1))
        }
    }

    private fun ProtectedAccess.soakOne(pyre: ShadePyreRow): Boolean {
        val logs = inv.indexOfFirst { it?.id == pyre.logs.id }
        val oil =
            SACRED_OIL.indices.firstOrNull {
                dosesIn(it) >= pyre.oilDoses && SACRED_OIL[it] in inv
            }
        if (logs == -1 || oil == null) {
            return false
        }
        val vial = SACRED_OIL[oil].asRSCM(RSCMType.OBJ)
        val vialSlot = inv.indexOfFirst { it?.id == vial }
        val dosesLeft = dosesIn(oil) - pyre.oilDoses
        val poured = if (dosesLeft == 0) "obj.vial_empty" else SACRED_OIL[dosesLeft - 1]
        val soaked =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, pyre.logs.id, 1, slot = logs)
                delete(target, vial, 1, slot = vialSlot)
                add(target, pyre.pyreLogs.id, 1, slot = logs)
                add(target, poured.asRSCM(RSCMType.OBJ), 1, slot = vialSlot)
            }
        if (!soaked.success) {
            return false
        }
        spam("You use the sacred oil on the logs and get pyre logs.")
        soundSynth("synth.oil_pour")
        statAdvance("stat.firemaking", pyre.oilDoses * XP_PER_DOSE)
        return true
    }

    private fun dosesIn(vial: Int): Int = vial + 1

    internal data class Soaking(val pyre: ShadePyreRow, val logsLeft: Int)

    private companion object {
        val SACRED_OIL =
            listOf("obj.sacred_oil1", "obj.sacred_oil2", "obj.sacred_oil3", "obj.sacred_oil4")

        const val XP_PER_DOSE = 5.0

        // UNVERIFIED: the wiki's pace, only single logs were recorded.
        const val SOAK_TICKS = 4
    }
}
