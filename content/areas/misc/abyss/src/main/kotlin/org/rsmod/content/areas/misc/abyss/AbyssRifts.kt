package org.rsmod.content.areas.misc.abyss

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The rifts to the runic altars. Both ways through the blood rift are recorded; the other
 * refusals are the wiki's and the destinations the Shortest Path plugin's.
 */
class AbyssRifts @Inject constructor(private val transports: MapTransportTable) : PluginScript() {
    private var Player.lastUsedKourendBlood by boolVarBit("varbit.abyss_blood_rift_last_used")
    private val Player.kourendBloodAltar by intVarBit("varbit.zeah_blood_altar_unlocked")
    private val Player.kourendSoulAltar by intVarBit("varbit.zeah_soul_altar_unlocked")

    override fun ScriptContext.startup() {
        for (rift in OPEN_RIFTS) {
            onOpLoc1(rift) { exitThrough(rift) }
        }
        onOpLoc1(COSMIC) {
            exitThrough(COSMIC, "quest_lostcity", "You need to have completed the Lost City Quest to use this rift.")
        }
        onOpLoc1(LAW) {
            exitThrough(LAW, "quest_trollstronghold", "You need to have completed Troll Stronghold to use this rift.")
        }
        onOpLoc1(DEATH) {
            exitThrough(DEATH, "quest_mourningsendpart2", "A strange power blocks your exit.")
        }
        onOpLoc1(SOUL) {
            if (kourendAltarOpen(player.kourendSoulAltar, "Soul")) exitThrough(SOUL)
        }
        onOpLoc1(BLOOD_TRUE) { exitToTrueBloodAltar() }
        onOpLoc2(BLOOD_TRUE) { exitToKourendBloodAltar() }
        onOpLoc1(BLOOD_KOUREND) { exitToKourendBloodAltar() }
        onOpLoc2(BLOOD_KOUREND) { exitToTrueBloodAltar() }
    }

    private fun ProtectedAccess.exitThrough(rift: String, quest: String, refusal: String) {
        if (!QuestRequirements.hasCompleted(player, quest)) {
            mes(refusal)
            return
        }
        exitThrough(rift)
    }

    private fun ProtectedAccess.exitThrough(rift: String) {
        val routes = transports.byLocAndOp.getValue(rift.asRSCM(RSCMType.LOC) to 1)
        telejump(routes.first().destination, TeleportType.Exempt)
    }

    private fun ProtectedAccess.exitToTrueBloodAltar() {
        if (!QuestRequirements.hasCompleted(player, "quest_sinsofthefather")) {
            mes("You need to have completed the Sins of the Father quest to use this rift.")
            return
        }
        player.lastUsedKourendBlood = false
        telejump(TRUE_BLOOD_ALTAR, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.exitToKourendBloodAltar() {
        if (!kourendAltarOpen(player.kourendBloodAltar, "Blood")) return
        player.lastUsedKourendBlood = true
        telejump(KOUREND_BLOOD_ALTAR, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.kourendAltarOpen(progress: Int, rune: String): Boolean {
        when (progress) {
            0 -> mes("You have not yet unlocked this rift.")
            1 ->
                mesbox(
                    "The rift cannot find the true $rune Altar. However, if you bring a sample of " +
                        "the Dark Altar's power to the rift, the Dark Altar can redirect the " +
                        "rift to the place in Arceuus where it focuses the $rune Altar's energy."
                )
            else -> return true
        }
        return false
    }

    private companion object {
        const val COSMIC = "loc.abyss_exit_to_cosmic"
        const val LAW = "loc.abyss_exit_to_law"
        const val DEATH = "loc.abyss_exit_to_death"
        const val SOUL = "loc.abyss_exit_to_soul"
        const val BLOOD_TRUE = "loc.abyss_exit_to_blood_child_true"
        const val BLOOD_KOUREND = "loc.abyss_exit_to_blood_child_kourend"

        val OPEN_RIFTS =
            listOf(
                "loc.abyss_exit_to_air",
                "loc.abyss_exit_to_mind",
                "loc.abyss_exit_to_water",
                "loc.abyss_exit_to_earth",
                "loc.abyss_exit_to_fire",
                "loc.abyss_exit_to_body",
                "loc.abyss_exit_to_nature",
                "loc.abyss_exit_to_chaos",
            )

        val TRUE_BLOOD_ALTAR = CoordGrid(3226, 4831)
        val KOUREND_BLOOD_ALTAR = CoordGrid(1719, 3829)
    }
}
