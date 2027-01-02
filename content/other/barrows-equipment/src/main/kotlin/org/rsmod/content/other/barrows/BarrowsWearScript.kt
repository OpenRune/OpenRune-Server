package org.rsmod.content.other.barrows

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldEquipEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.ui.PlayerInterfaceUpdates
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onPlayerAttackImpact
import org.rsmod.api.script.onPlayerHit
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Worn Barrows items lose one point with the first hit of a fight and one every 90 ticks of it. All
 * of them share that timer, but a pristine item always turns into its first form right away.
 */
class BarrowsWearScript @Inject constructor(private val events: EventBus) : PluginScript() {
    private var Player.lastWear by intVarp("varp.barrows_last_wear")

    override fun ScriptContext.startup() {
        onPlayerAttackImpact { wearDown(player) }
        onPlayerHit { if (hit.isFromNpc || hit.isFromPlayer) wearDown(player) }
    }

    fun wearDown(player: Player) {
        val usable =
            player.worn.indices.filter { slot ->
                BarrowsStage.of(player.worn[slot])?.isBroken == false
            }
        if (usable.isEmpty()) {
            return
        }
        val clock = player.currentMapClock
        val due = player.lastWear == 0 || clock >= player.lastWear + WEAR_INTERVAL
        if (due) {
            player.lastWear = clock
        }
        for (slot in usable) {
            if (due || BarrowsStage.of(player.worn[slot])?.isPristine == true) {
                losePoint(player, slot)
            }
        }
    }

    private fun losePoint(player: Player, slot: Int) {
        val stage = BarrowsStage.of(player.worn[slot]) ?: return
        val wear = stage.wear(player) + 1
        if (!stage.isPristine && wear < BarrowsStage.POINTS_PER_STAGE) {
            stage.setWear(player, wear)
            return
        }

        if (!replaceWorn(player, slot, stage)) {
            return
        }
        // The hit that turns a pristine item into its first form already costs a point.
        stage.setWear(player, if (stage.isPristine) 1 else 0)
        player.rebuildAppearance()

        if (stage.next.id == stage.broken.id) {
            // UNVERIFIED: the wording. The wiki only says that it differs from the other one.
            player.mes("<col=ef1020>${stage.wearSubject} degraded completely.</col>")
            val wearpos = checkNotNull(Wearpos[slot])
            events.publish(HeldEquipEvents.WearposChange(player, wearpos, stage.broken))
        } else {
            player.mes("<col=ef1020>${stage.wearSubject} degraded slightly.</col>")
        }
        if (slot == Wearpos.RightHand.slot) {
            PlayerInterfaceUpdates.updateCombatTab(player)
        }
    }

    private fun replaceWorn(player: Player, slot: Int, stage: BarrowsStage): Boolean =
        player
            .invTransaction(player.worn) {
                val worn = select(player.worn)
                delete {
                    from = worn
                    obj = stage.type.id
                    strictCount = 1
                    strictSlot = slot
                }
                insert {
                    into = worn
                    obj = stage.next.id
                    strictCount = 1
                    strictSlot = slot
                }
            }
            .success

    private companion object {
        const val WEAR_INTERVAL = 90
    }
}
