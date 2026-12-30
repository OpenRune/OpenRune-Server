package org.rsmod.api.combat.scripts

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.NvPCombat
import org.rsmod.api.combat.WildernessPjTimer
import org.rsmod.api.combat.npc.resolveNpcAttack
import org.rsmod.api.combat.player.aggressiveNpc
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.player.isInPvnCombat
import org.rsmod.api.player.isInPvpCombat
import org.rsmod.api.script.advanced.onDefaultAiApPlayer2
import org.rsmod.api.script.advanced.onDefaultAiOpPlayer2
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class NvPCombatScript
@Inject
constructor(
    private val combat: NvPCombat,
    private val areaChecker: AreaChecker,
    private val pjTimer: WildernessPjTimer,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onDefaultAiOpPlayer2 { attemptCombat(it.target) }
        onDefaultAiApPlayer2 { attemptCombat(it.target) }
    }

    private fun StandardNpcAccess.attemptCombat(target: Player) {
        if (!canAttack(target)) {
            resetMode()
            return
        }
        val attack = npc.resolveNpcAttack()
        combat.attack(this, target, attack)
    }

    private fun StandardNpcAccess.canAttack(target: Player): Boolean {
        if (npc.pvpInterruptionUntil > mapClock) {
            return false
        }

        // Owned spawns (barrows brothers, slayer superiors) are dedicated to their owner.
        val ownedSpawn = npc.isSpawnOwnedBy(target)
        val singleCombat = !ownedSpawn && !mapMultiway(areaChecker)
        val pvpProtected = !ownedSpawn && (pjTimer.protects(target) ||
            (singleCombat && target.isInPvpCombat()))
        if (pvpProtected && !pjTimer.isSinglesPlusException(npc, target)) {
            return false
        }

        if (singleCombat) {
            if (target.isInPvnCombat()) {
                if (target.aggressiveNpc != null && target.aggressiveNpc != npc.uid) {
                    return false
                }
            }
        }
        return true
    }
}
