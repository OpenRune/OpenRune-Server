package org.rsmod.content.minigames.mahoganyhomes

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.table.MahoganyHomesSuppliesRow
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SupplyCrateScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(CRATE) { openSupplyCrate() }
        onOpHeld3(CRATE) { openAllSupplyCrates() }
        // UNVERIFIED: the text is from the wiki; no recording inspects the blueprints.
        onOpHeld1("obj.hosidius_blueprints") {
            mes(
                "These blueprints appear to be a set of instructions for creating the Hosidius " +
                    "player-owned house theme. Perhaps an Estate Agent can make use of these?"
            )
        }
    }
}

private const val CRATE = "obj.construction_supply_crate"

internal fun ProtectedAccess.openAllSupplyCrates() {
    repeat(inv.count(CRATE)) {
        if (!openSupplyCrate()) return
    }
}

/** Returns whether a crate was swapped for its supplies. */
internal fun ProtectedAccess.openSupplyCrate(): Boolean {
    val supplies = rollSupplies(random)
    val opened =
        player.invTransaction(inv) {
            val held = select(inv)
            delete {
                from = held
                obj = CRATE.asRSCM(RSCMType.OBJ)
                strictCount = 1
            }
            insert {
                into = held
                obj = supplies.id
                strictCount = supplies.count
            }
        }
    // UNVERIFIED: no recording opens a crate, so any message with the supplies is missing.
    if (opened.failure) {
        mes("You don't have enough inventory space.")
        return false
    }
    return true
}

internal fun ProtectedAccess.rollSupplies(random: GameRandom): InvObj {
    val rows = MahoganyHomesSuppliesRow.all()
    val total = rows.sumOf { row -> row.rolls.chunked(2).sumOf { it[1] } }
    var roll = random.of(total)
    for (row in rows) {
        for ((count, weight) in row.rolls.chunked(2)) {
            if (roll < weight) return InvObj(ocCert(row.objGameval), count)
            roll -= weight
        }
    }
    error("Roll out of range")
}
