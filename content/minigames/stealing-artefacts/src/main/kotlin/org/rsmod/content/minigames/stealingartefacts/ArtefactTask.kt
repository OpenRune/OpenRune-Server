package org.rsmod.content.minigames.stealingartefacts

import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

const val THIEVING = "stat.thieving"

val ARTEFACTS =
    listOf(
        "obj.piscarilius_stolen_pendant",
        "obj.piscarilius_stolen_ring",
        "obj.piscarilius_stolen_circlet",
        "obj.piscarilius_stolen_heirloom",
        "obj.piscarilius_stolen_box",
    )

/**
 * While a house is waiting to be robbed, the task is the number of that house. The values are the
 * ones the RuneLite plugin pajlads/StealingArtefacts reads from the varbit.
 */
object ArtefactTask {
    const val NONE = 0
    const val FAILED = 7
    const val DELIVER = 8
}

var Player.artefactTask by intVarBit("varbit.piscarilius_burglary_target")
var Player.hasDelivered by boolVarBit("varbit.piscarilius_burglary_completed")

val Player.isSmuggling: Boolean
    get() = artefactTask == ArtefactTask.DELIVER

val Player.hasArtefact: Boolean
    get() = ARTEFACTS.any { it in inv }

fun Player.loseArtefact() {
    removeArtefacts()
    artefactTask = ArtefactTask.FAILED
}

fun Player.removeArtefacts() {
    for (artefact in ARTEFACTS) {
        val count = inv.count(artefact)
        if (count > 0) invDel(inv, artefact, count)
    }
}
