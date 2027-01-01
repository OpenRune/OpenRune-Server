package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.content.other.consumables.ConsumableDelayState
import org.rsmod.content.other.consumables.ConsumableType
import org.rsmod.content.skills.sailing.BoatBoarded
import org.rsmod.content.skills.sailing.BoatHitpoints
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Apply a kit. It waits out the food delay and starts one of 3 ticks, like eating; plays
 * human_repairkit (not while steering, where the helm pose stays) and the hammering sound three
 * times; and gives the boat back the kit's hitpoints, up to its maximum. A boat already at full
 * health still uses up the kit.
 */
class BoatHpScript
@Inject
constructor(private val hitpoints: BoatHitpoints, private val boats: SailingBoats) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<BoatBoarded> { if (boat.owner === player) hitpoints.boarded(boat) }
        onEvent<BoatLeft> { hitpoints.left(boat) }
        onEvent<GameLifecycle.StartCycle> { hitpoints.tick() }
        for ((kit, heals) in REPAIR_KITS) {
            val item = checkNotNull(ServerCacheManager.getItem(kit.asRSCM(RSCMType.OBJ)))
            val index = item.interfaceOptions.indexOfFirst { it.equals(APPLY, ignoreCase = true) }
            val action: suspend ProtectedAccess.(Int) -> Unit = { slot -> apply(kit, heals, slot) }
            when (index + 1) {
                1 -> onOpHeld1(item) { action(it.slot) }
                2 -> onOpHeld2(item) { action(it.slot) }
                3 -> onOpHeld3(item) { action(it.slot) }
                4 -> onOpHeld4(item) { action(it.slot) }
                5 -> onOpHeld5(item) { action(it.slot) }
            }
        }
    }

    private fun ProtectedAccess.apply(kit: String, heals: Int, slot: Int) {
        val boat = boats.boatAboard(player)
        if (boat == null || boat.inShipyard) {
            mes(NOT_ABOARD)
            return
        }
        if (hitpoints.isSinking(boat)) {
            return
        }
        if (!ConsumableDelayState.canConsume(this, ConsumableType.FOOD)) {
            return
        }
        if (invDel(inv, kit, 1, slot = slot).failure) {
            return
        }
        ConsumableDelayState.recordConsumption(this, ConsumableType.FOOD, REPAIR_DELAY, REPAIR_DELAY)
        if (boat.helmPlayer !== player) {
            anim(ANIM_REPAIR)
        }
        for (delay in SOUND_DELAYS) {
            soundSynth(SOUND_REPAIR, delay = delay)
        }
        spam(REPAIRED)
        hitpoints.heal(boat, heals)
        // Whoever else stands on the boat sees its hitpoints too.
        val now = hitpoints.current(boat)
        if (player !== boat.owner) {
            player.setVarbit(BoatHitpoints.SIDEPANEL_HP, now)
        }
    }

    companion object {
        /** Each kit and the hitpoints it repairs (Wiki: Repair kit). */
        val REPAIR_KITS: Map<String, Int> =
            linkedMapOf(
                "obj.boat_repair_kit" to 5,
                "obj.boat_repair_kit_oak" to 10,
                "obj.boat_repair_kit_teak" to 20,
                "obj.boat_repair_kit_mahogany" to 30,
                "obj.boat_repair_kit_camphor" to 40,
                "obj.boat_repair_kit_ironwood" to 45,
                "obj.boat_repair_kit_rosewood" to 50,
            )

        const val APPLY = "Apply"
        const val REPAIRED = "You use the repair kit to fix up the boat."
        const val NOT_ABOARD = "You need to be on a boat to use a repair kit."
        const val ANIM_REPAIR = "seq.human_repairkit"
        const val SOUND_REPAIR = "synth.hammer_wood"
        const val REPAIR_DELAY = 3
        val SOUND_DELAYS = intArrayOf(15, 30, 45)
    }
}
