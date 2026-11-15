package org.rsmod.content.bosses.nex

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class Meltable(val obj: String, val name: String, val components: Int)

internal class TorvaRepair(
    val broken: String,
    val repaired: String,
    val name: String,
    val components: Int,
)

internal object NexForgeData {
    const val COMPONENT = "obj.bandosian_component"
    const val ANVIL = "loc.lovakengj_anvil"
    const val FORGE = "loc.nex_furnace"
    const val SMITHING_LEVEL = 90
    const val REPAIR_XP = 2250.0
    const val REPAIR_STEPS = 3
    const val STEP_TICKS = 4
    const val MELT_TICKS = 3

    val MELTABLES =
        listOf(
            Meltable("obj.bandos_chestplate", "Bandos chestplate", 3),
            Meltable("obj.bandos_skirt", "Bandos tassets", 2),
        )

    val REPAIRS =
        listOf(
            TorvaRepair("obj.broken_torva_helm", "obj.torva_helm", "Torva full helm", 1),
            TorvaRepair("obj.broken_torva_chest", "obj.torva_chest", "Torva platebody", 2),
            TorvaRepair("obj.broken_torva_legs", "obj.torva_legs", "Torva platelegs", 2),
        )

    val PRISON_SW = CoordGrid(2880, 5184, 0)
    val PRISON_NE = CoordGrid(2943, 5247, 0)

    val HAMMERS = listOf("obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")
}

class NexForge : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1(NexForgeData.FORGE) { melt() }
        for (repair in NexForgeData.REPAIRS) {
            onOpLocU(NexForgeData.ANVIL, repair.broken) { repair(repair) }
            onOpHeld2(repair.broken) { mes("You can't wear this damaged armour.") }
        }
    }

    private suspend fun ProtectedAccess.melt() {
        val piece = NexForgeData.MELTABLES.firstOrNull { invTotal(inv, it.obj) > 0 }
        if (piece == null) {
            mes("You don't have anything suitable to put in the forge.")
            return
        }
        val prompt = "Melt down your ${piece.name} into ${piece.components} Bandosian components?"
        if (!choice2("Yes", true, "No", false, title = prompt)) return
        anim("seq.human_furnace")
        soundSynth("synth.furnace")
        mes("You use the forge to melt the armour down into some components.")
        delay(NexForgeData.MELT_TICKS)
        val swapped =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, piece.obj.asRSCM(RSCMType.OBJ), 1)
                    add(target, NexForgeData.COMPONENT.asRSCM(RSCMType.OBJ), piece.components)
                }
                .success
        if (!swapped) mes("You require more inventory space to do that.")
    }

    private fun ProtectedAccess.hasHammer(): Boolean =
        NexForgeData.HAMMERS.any { invTotal(inv, it) > 0 }

    private fun ProtectedAccess.inPrison(): Boolean {
        val c = player.coords
        val sw = NexForgeData.PRISON_SW
        val ne = NexForgeData.PRISON_NE
        return c.level == sw.level && c.x in sw.x..ne.x && c.z in sw.z..ne.z
    }

    private fun ProtectedAccess.canRepair(repair: TorvaRepair): Boolean =
        invTotal(inv, repair.broken) > 0 &&
            invTotal(inv, NexForgeData.COMPONENT) >= repair.components &&
            hasHammer()

    private suspend fun ProtectedAccess.repair(repair: TorvaRepair) {
        if (!inPrison()) {
            mes("You can only repair Torva armour at the anvil in the Ancient Prison.")
            return
        }
        if (invTotal(inv, NexForgeData.COMPONENT) < repair.components) {
            mes(
                "You need ${repair.components} Bandosian components to repair your ${repair.name}."
            )
            return
        }
        if (player.smithingLvl < NexForgeData.SMITHING_LEVEL) {
            mes(
                "You need a Smithing level of ${NexForgeData.SMITHING_LEVEL} to repair your " +
                    "${repair.name}."
            )
            return
        }
        if (!hasHammer()) {
            mes("You need a hammer to repair your ${repair.name}.")
            return
        }
        val prompt = "Repair your ${repair.name} with ${repair.components} Bandosian components?"
        if (!choice2("Yes", true, "No", false, title = prompt)) return
        mes("You set to work on the ${repair.name}...")
        repeat(NexForgeData.REPAIR_STEPS) {
            anim("seq.human_smithing")
            soundSynth("synth.anvil02")
            delay(NexForgeData.STEP_TICKS)
            if (!canRepair(repair)) return
        }
        val done =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, repair.broken.asRSCM(RSCMType.OBJ), 1)
                    delete(target, NexForgeData.COMPONENT.asRSCM(RSCMType.OBJ), repair.components)
                    add(target, repair.repaired.asRSCM(RSCMType.OBJ), 1)
                }
                .success
        if (!done) {
            mes("You require more inventory space to do that.")
            return
        }
        statAdvance("stat.smithing", NexForgeData.REPAIR_XP)
        objbox(
            repair.repaired,
            "You use ${repair.components} Bandosian components to repair your ${repair.name}. " +
                "You feel mentally and physically exhausted.",
        )
    }
}
