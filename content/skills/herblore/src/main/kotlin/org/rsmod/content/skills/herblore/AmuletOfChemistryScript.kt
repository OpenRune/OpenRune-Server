package org.rsmod.content.skills.herblore

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpWorn2
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AmuletOfChemistryScript : PluginScript() {

    override fun ScriptContext.startup() {
        onOpHeld3(AmuletOfChemistry.AMULET) { openOptions(it.slot) }
        onOpHeld4(AmuletOfChemistry.AMULET) { breakAmulet(it.slot) }
        onOpWorn2(AmuletOfChemistry.AMULET) { openOptionsWorn() }
    }

    private suspend fun ProtectedAccess.openOptions(slot: Int) {
        if (inv[slot]?.isType(AmuletOfChemistry.AMULET) != true) return
        showOptionsMenu()
    }

    private suspend fun ProtectedAccess.openOptionsWorn() {
        if (!AmuletOfChemistry.isWearing(player)) {
            return
        }
        showOptionsMenu()
    }

    private suspend fun ProtectedAccess.showOptionsMenu() {
        val stop = player.shouldStopBrewingOnChemistryCrumble()
        val charges = player.chemistryChargeCount()
        val stopOnCrumble = choice2(
            choice1 = "Continue making potions when the amulet crumbles.",
            result1 = false,
            choice2 = "Stop making potions when the amulet crumbles.",
            result2 = true,
            title = "Amulet of chemistry ($charges charges)"
        )
        if (stopOnCrumble) {
            player.chemistryStopOnCrumble = true
            if (!stop) {
                mes("You will stop making potions when your amulet crumbles.")
            }
        } else {
            player.chemistryStopOnCrumble = false
            if (stop) {
                mes("You will continue making potions when your amulet crumbles.")
            }
        }
    }

    private suspend fun ProtectedAccess.breakAmulet(slot: Int) {
        if (inv[slot]?.isType(AmuletOfChemistry.AMULET) != true) return
        val confirmed = choice2(
            choice1 = "Break the amulet of chemistry?",
            result1 = true,
            choice2 = "Cancel.",
            result2 = false,
            title = "This will destroy the amulet."
        )
        if (!confirmed) {
            return
        }
        if (invDel(inv, AmuletOfChemistry.AMULET, 1, slot = slot).failure) {
            return
        }
        AmuletOfChemistry.resetCharges(player)
        mes("You destroy the amulet. Your next amulet of chemistry will have 5 charges.")
    }
}
