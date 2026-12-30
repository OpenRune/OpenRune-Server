package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.enums.PharaohsSceptreEnums.pharaohs_sceptre_destinations
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportStyle
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.script.onOpWorn4
import org.rsmod.api.script.onOpWorn5
import org.rsmod.api.script.onOpWorn6
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PharaohsSceptreScript
@Inject
constructor(private val sceptres: SceptreCharges, private val caster: ItemTeleportCaster) :
    PluginScript() {
    /** 0 until the sceptre is first used, then one more than the destination. */
    private var Player.lastTeleport by intVarBit("varbit.pharaohs_sceptre_last_teleport")
    private var Player.jaltevasUnlocked by boolVarBit("varbit.pharaohs_sceptre_necropolis")

    override fun ScriptContext.startup() {
        onOpHeld4(SceptreCharges.UNCHARGED) { check(inv[it.slot]) }
        for (sceptre in SceptreCharges.CHARGED_SCEPTRES) {
            onOpHeldSubOp(sceptre) { if (it.op == HeldOp.Op2) teleport(inv, it.slot, it.subop) }
            onOpHeld3(sceptre) { teleport(inv, it.slot, lastDestination()) }
            onOpHeld4(sceptre) { check(inv[it.slot]) }
            onOpHeld5(sceptre) { uncharge(it.slot) }
            onOpWorn2(sceptre) { teleport(player.worn, it.slot, JALSAVRAH) }
            onOpWorn3(sceptre) { teleport(player.worn, it.slot, JALEUSTROPHOS) }
            onOpWorn4(sceptre) { teleport(player.worn, it.slot, JALDRAOCHT) }
            onOpWorn5(sceptre) { teleport(player.worn, it.slot, JALTEVAS) }
            onOpWorn6(sceptre) { check(player.worn[it.slot]) }
        }
        onOpLoc1("loc.necropolis_obelisk") { commune() }
    }

    private fun ProtectedAccess.lastDestination(): Int =
        if (player.lastTeleport == 0) JALSAVRAH else player.lastTeleport - 1

    private suspend fun ProtectedAccess.check(sceptre: InvObj?) {
        val charges = sceptres.charges(sceptre)
        if (charges == 0) {
            mesbox(
                "Your sceptre has run out of charges. Talk to the Guardian Mummy in the " +
                    "Jalsavrah Pyramid to recharge it."
            )
            return
        }
        mes("Your sceptre has ${chargesOf(charges)} left.")
    }

    private suspend fun ProtectedAccess.teleport(from: Inventory, slot: Int, destination: Int) {
        if (actionDelay > mapClock) return
        val coords = pharaohs_sceptre_destinations.backing[destination] ?: return
        if (sceptres.charges(from[slot]) == 0) {
            check(from[slot])
            return
        }
        if (destination == JALTEVAS && !player.jaltevasUnlocked) {
            mesbox("You don't yet have the power to use the sceptre to teleport there.")
            return
        }
        with(caster) {
            cast(TeleportType.MemberLevel30, coords, STYLE) {
                if (!sceptres.spend(from, slot)) return@cast false
                player.lastTeleport = destination + 1
                if (from === worn) rebuildAppearance()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.uncharge(slot: Int) {
        // UNVERIFIED: the wiki says that players can do this themselves, not how it is confirmed.
        val confirmed =
            choice2("Yes.", true, "No.", false, title = "Remove all charges from your sceptre?")
        if (confirmed) sceptres.clear(inv, slot)
    }

    private suspend fun ProtectedAccess.commune() {
        arriveDelay()
        if (player.jaltevasUnlocked) {
            mesbox("You have already unlocked the teleport to here.")
            return
        }
        if (inv.objs.none(sceptres::isSceptre)) {
            // UNVERIFIED: the wiki gives no response for this.
            mes("Nothing interesting happens.")
            return
        }
        player.jaltevasUnlocked = true
        objbox(
            SceptreCharges.UNCHARGED,
            "The obelisk communes with your sceptre in some way, unlocking a new teleport.",
        )
    }

    private companion object {
        const val JALSAVRAH = 0
        const val JALEUSTROPHOS = 1
        const val JALDRAOCHT = 2
        const val JALTEVAS = 3

        val STYLE =
            TeleportStyle(
                startAnim = "seq.ntk_human_tele",
                endAnim = null,
                spotanim = "spotanim.ntk_tele",
                spotanimHeight = 0,
                sound = "synth.teleport_all",
            )
    }
}

internal fun chargesOf(charges: Int): String = if (charges == 1) "1 charge" else "$charges charges"
