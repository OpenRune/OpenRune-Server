package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Leaving the swamp is only noticed when the timer next runs, so stepping out does not restart it. */
class SwampDecay @Inject constructor(private val areas: AreaChecker) : PluginScript() {
    private val timerId by lazy { TIMER.asRSCM(RSCMType.TIMER).toShort() }

    @OptIn(InternalApi::class)
    override fun ScriptContext.startup() {
        onArea(DECAY) {
            if (player.timerMap[timerId] == null) {
                timer(TIMER, INTERVAL)
            }
        }
        onPlayerTimer(TIMER) { decay() }
    }

    private fun ProtectedAccess.decay() {
        val sheltered = areas.inArea(GROTTO, coords)
        if (!sheltered && !areas.inArea(DECAY, coords)) {
            clearTimer(TIMER)
            mes("The swamp decay effect is now over.")
            return
        }
        if (sheltered) {
            mes("The aura of Fillimans camp protects you from the swamp.")
            return
        }
        if (PROTECTION.any { it in inv || it in player.worn }) {
            mes("The blessed sickle prevents the swamp from decaying you.")
            return
        }
        mes("The swamp decays you!")
        spotanim("spotanim.mortmyre_swampstench", delay = STENCH_DELAY)
        player.combatPlayDefendAnim(STENCH_DELAY)
        queueHit(1, HitType.Typeless, random.of(DAMAGE))
    }

    internal companion object {
        // UNVERIFIED: the recordings place decay in these map squares, not where it starts exactly.
        const val DECAY = "area.mort_myre_decay"
        const val GROTTO = "area.mort_myre_grotto"
        const val TIMER = "timer.mort_myre_decay"
        const val INTERVAL = 200
        const val STENCH_DELAY = 30
        val DAMAGE = 1..3

        val PROTECTION =
            listOf(
                "obj.silver_sickle_blessed",
                "obj.silver_sickle_emerald",
                "obj.silver_sickle_enchanted",
                "obj.silver_sickle_ruby",
                "obj.silver_sickle_ruby_enchanted",
                "obj.silver_sickle_diamond",
                "obj.silver_sickle_diamond_enchanted",
                "obj.blisterwood_sickle",
                "obj.blisterwood_sickle_enhanced",
            )
    }
}
