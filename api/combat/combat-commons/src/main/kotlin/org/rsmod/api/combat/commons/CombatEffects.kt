package org.rsmod.api.combat.commons

import org.rsmod.api.mechanics.toxins.impl.NpcPoison
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.mechanics.toxins.impl.PlayerVenom
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statSub
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

public object CombatEffects {

    public fun poison(target: Player, damage: Int) {
        PlayerPoison.tryPoison(target, initialDamage = damage)
    }

    public fun poison(target: Npc, damage: Int) {
        NpcPoison.tryPoison(target, PlayerPoison.severityForInitialDamage(damage))
    }

    public fun venom(target: Player): Boolean = PlayerVenom.tryVenom(target)

    private const val FREEZE_IMMUNITY_TICKS = 5
    private const val FROZEN_MESSAGE = "<col=ef1020>You have been frozen!</col>"

    /**
     * With [force] the freeze always takes, replacing one already running and ignoring the immunity
     * left by an earlier one. [notify] sends [message].
     */
    public fun freeze(
        target: Player,
        ticks: Int,
        force: Boolean = false,
        notify: Boolean = true,
        message: String? = FROZEN_MESSAGE,
    ): Boolean {
        if (!force && (target.isFrozen || target.freezeImmune)) return false
        target.frozen = true
        target.routeDestination.clear()
        target.timer("timer.combat_freeze", ticks)
        if (notify && message != null) target.mes(message, ChatType.Spam)
        return true
    }

    public fun stun(target: Player, ticks: Int) {
        val lockTicks = maxOf(ticks, frozenTicks(target))
        target.frozen = true
        target.routeDestination.clear()
        target.clearInteraction()
        target.actionDelay = target.currentMapClock + ticks
        target.timer("timer.combat_freeze", lockTicks)
    }

    public fun unfreeze(target: Player) {
        target.frozen = false
        target.freezeImmune = true
        target.clearTimer("timer.combat_freeze")
        target.timer("timer.combat_freeze_immunity", FREEZE_IMMUNITY_TICKS)
    }

    public fun clearFreezeImmunity(target: Player) {
        target.freezeImmune = false
    }

    public fun frozenTicks(target: Player): Int =
        if (target.isFrozen) {
            target.timerMap.remainingCycles("timer.combat_freeze", target.currentMapClock)
        } else {
            0
        }

    public fun isFrozen(target: Npc): Boolean =
        target.vars["varn.freeze_end_clock"] > target.currentMapClock

    public fun frozenTicks(target: Npc): Int =
        maxOf(0, target.vars["varn.freeze_end_clock"] - target.currentMapClock - 1)

    public fun isFreezeImmune(target: Npc): Boolean =
        target.vars["varn.freeze_immunity_end_clock"] > target.currentMapClock

    /** Holds the npc for [ticks] whole ticks after this one: it can step again on the next. */
    public fun freeze(target: Npc, ticks: Int, ignoreImmunity: Boolean = false): Boolean {
        if (!ignoreImmunity && isFreezeImmune(target)) return false
        val end = target.currentMapClock + ticks + 1
        target.vars["varn.freeze_end_clock"] = end
        target.vars["varn.freeze_immunity_end_clock"] = end + FREEZE_IMMUNITY_TICKS
        target.routeDestination.clear()
        return true
    }

    public fun unfreeze(target: Npc) {
        val clock = target.currentMapClock
        target.vars["varn.freeze_end_clock"] = 0
        target.vars["varn.freeze_immunity_end_clock"] = clock + FREEZE_IMMUNITY_TICKS
    }

    public fun statDrain(target: Player, stats: List<String>, amount: Int) {
        for (stat in stats) {
            target.statSub(stat, constant = amount, percent = 0)
        }
    }
}
