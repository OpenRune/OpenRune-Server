package org.rsmod.content.travel.teleports

import jakarta.inject.Inject
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Diango's Chronicle: teleport cards charge the player rather than the book. */
class ChronicleScript @Inject constructor(private val teleportCaster: ItemTeleportCaster) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU(CHRONICLE, TELEPORT_CARD) { addCards() }
        onOpHeld3(CHRONICLE) { teleport() }
        onOpHeld4(CHRONICLE) { checkCharges() }
        onOpWorn2(CHRONICLE) { checkCharges() }
        onOpWorn3(CHRONICLE) { teleport() }
    }

    fun ProtectedAccess.addCards() {
        val charges = vars[CHARGES]
        val added = minOf(MAX_CHARGES - charges, inv.count(TELEPORT_CARD))
        if (added <= 0) {
            mes("Your book is fully charged! It has 1,000 charges already.")
            return
        }
        if (invDel(inv, TELEPORT_CARD, count = added).failure) {
            return
        }
        val total = charges + added
        vars[CHARGES] = total
        val cards = if (added == 1) "a single charge" else "$added charges"
        val now = if (total == 1) "one charge" else "$total charges"
        mes("You add $cards to your book. It now has $now.")
    }

    private fun ProtectedAccess.checkCharges() {
        when (val charges = vars[CHARGES]) {
            0 -> mes(NO_CHARGES)
            1 -> mes("You have one charge left in your book.")
            else -> mes("Your book has $charges charges left.")
        }
    }

    suspend fun ProtectedAccess.teleport() {
        with(teleportCaster) {
            if (!canTeleport(TeleportType.Chronicle)) {
                return
            }
            if (vars[CHARGES] == 0) {
                mes(NO_CHARGES)
                return
            }
            val target = mapFindSquareLineOfWalk(CHAMPIONS_GUILD, 0, LANDING_RADIUS)
            cast(TeleportType.Chronicle, target ?: CHAMPIONS_GUILD) { spendCharge() }
        }
    }

    private fun ProtectedAccess.spendCharge(): Boolean {
        val left = vars[CHARGES] - 1
        if (left < 0) {
            return false
        }
        vars[CHARGES] = left
        when (left) {
            0 -> mes("<col=ef1020>Your book has run out of charges.</col>")
            1 -> mes("<col=ef1020>You have one charge left in your book.</col>")
            else -> mes("<col=ef1020>Your book has $left charges left.</col>")
        }
        return true
    }

    private companion object {
        const val CHRONICLE = "obj.chronicle"
        const val TELEPORT_CARD = "obj.chronicle_tele_card"
        const val CHARGES = "varp.chronicle_charges"
        const val MAX_CHARGES = 1000
        const val LANDING_RADIUS = 2
        const val NO_CHARGES =
            "Your book does not have any charges. Purchase some Teleport Cards from Diango."
        val CHAMPIONS_GUILD = CoordGrid(3201, 3355, 0)
    }
}
