package org.rsmod.content.skills.herblore.decanting

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.events.EventBus
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HandDecantingScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (potion in PotionDoses.ALL) {
            registerPotion(potion)
        }
    }

    private fun ScriptContext.registerPotion(potion: PotionDoses) {
        for (used in 1 until potion.capacity) {
            for (target in 1 until potion.capacity) {
                onUse(potion.ofDose(used), potion.ofDose(target)) {
                    combine(it, potion, used + target)
                }
            }
        }
        for (dose in 2..potion.capacity) {
            val less = potion.ofDose(dose / 2)
            val more = potion.ofDose(dose - dose / 2)
            onUse(potion.ofDose(dose), potion.vessel) { divide(it, less, more) }
            onUse(potion.vessel, potion.ofDose(dose)) { divide(it, more, less) }
        }
    }

    // `onOpHeldU` hides which of the two items was clicked first, and that decides the slots.
    private fun ScriptContext.onUse(
        used: ItemServerType,
        target: ItemServerType,
        action: suspend ProtectedAccess.(HeldUEvents.Type) -> Unit,
    ) = onProtectedEvent(EventBus.composeLongKey(used.id, target.id), action)

    private fun ProtectedAccess.combine(use: HeldUEvents.Type, potion: PotionDoses, doses: Int) {
        val filled = doses.coerceAtMost(potion.capacity)
        val left = potion.ofDoseOrVessel(doses - filled)
        if (replaceBoth(use, left, potion.ofDose(filled))) {
            spam("You have combined the liquid into ${DOSE_NAMES[filled]} doses.")
            soundSynth("synth.liquid")
        }
    }

    private fun ProtectedAccess.divide(
        use: HeldUEvents.Type,
        first: ItemServerType,
        second: ItemServerType,
    ) {
        if (replaceBoth(use, first, second)) {
            spam("You divide the liquid between the vessels.")
            soundSynth("synth.liquid")
        }
    }

    private fun ProtectedAccess.replaceBoth(
        use: HeldUEvents.Type,
        first: ItemServerType,
        second: ItemServerType,
    ): Boolean =
        player
            .invTransaction(inv) {
                val target = select(inv)
                delete(target, use.first.id, 1, slot = use.firstSlot)
                delete(target, use.second.id, 1, slot = use.secondSlot)
                add(target, first.id, 1, slot = use.firstSlot)
                add(target, second.id, 1, slot = use.secondSlot)
            }
            .success

    private companion object {
        val DOSE_NAMES = mapOf(2 to "two", 3 to "three", 4 to "four")
    }
}
