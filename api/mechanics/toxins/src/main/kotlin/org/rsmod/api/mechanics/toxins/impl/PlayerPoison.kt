package org.rsmod.api.mechanics.toxins.impl

import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.config.refs.params
import org.rsmod.api.mechanics.toxins.Toxin
import org.rsmod.api.mechanics.toxins.ToxinImmunity
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.type.getInvObj

public object PlayerPoison {

    public const val TICK_INTERVAL: Int = 30

    public fun isPoisoned(player: Player): Boolean = player.vars["varp.poison_severity"] > 0

    public fun damageForSeverity(severity: Int): Int = (severity + 4) / 5

    /** The severity of an OSRS poison that starts at [initialDamage] (five hits per damage step). */
    public fun severityForInitialDamage(initialDamage: Int): Int =
        if (initialDamage <= 0) 0 else 5 * initialDamage

    public fun reduceSeverity(
        player: Player,
        amount: Int,
    ): Boolean {
        if (amount <= 0) {
            return false
        }

        val current =
            player.vars["varp.poison_severity"]

        if (current <= 0) {
            return false
        }

        val reduced =
            (current - amount)
                .coerceAtLeast(0)

        if (reduced == 0) {
            clear(player)
            return true
        }

        VarPlayerIntMapSetter.set(
            player,
            "varp.poison_severity",
            reduced,
        )

        player.timer(
            "timer.player_poison",
            TICK_INTERVAL,
        )

        Toxin.syncStatusOrbs(player)
        return true
    }

    internal fun startWithoutInitialHit(
        player: Player,
        initialDamage: Int,
    ) {
        require(initialDamage > 0) {
            "`initialDamage` must be greater than 0."
        }

        val severity =
            severityForInitialDamage(initialDamage)

        VarPlayerIntMapSetter.set(
            player,
            "varp.poison_severity",
            severity,
        )

        player.timer(
            "timer.player_poison",
            TICK_INTERVAL,
        )

        Toxin.syncStatusOrbs(player)
    }

    public fun tryPoison(player: Player, source: Npc): Boolean =
        tryPoison(player, initialDamage = 0, source = source)

    public fun tryPoison(player: Player, initialDamage: Int = 0, source: Npc): Boolean {
        val fromParam = source.visType.paramOrNull(params.npc_poison_severity) ?: 0
        return applyPoison(player, initialDamage, fromParam)
    }

    public fun tryPoison(player: Player, initialDamage: Int = 0, severity: Int = 0): Boolean =
        applyPoison(player, initialDamage, paramSeverity = severity)

    public fun tryPoison(player: Player, severity: Int, notifyOnRefresh: Boolean): Boolean =
        applyPoison(player, initialDamage = 0, paramSeverity = severity, notifyOnRefresh)

    /**
     * A single poison-type hitsplat using [initialDamage] as literal damage. Does not apply ongoing
     * poison (no severity varp, no timer, no game message). For scenery, traps, nettles, etc.
     */
    public fun incidentalPoisonHit(player: Player, initialDamage: Int): Boolean {
        if (initialDamage <= 0) return false
        queuePoisonHit(player, initialDamage)
        return true
    }

    public fun hasWornPoisonEnvenomImmunity(player: Player): Boolean {
        for (obj in player.worn) {
            if (obj == null) continue
            val type = getInvObj(obj)
            if ((type.paramOrNull(params.worn_poison_envenom_immunity) ?: 0) > 0) {
                return true
            }
        }
        return false
    }

    private fun applyPoison(
        player: Player,
        initialDamage: Int,
        paramSeverity: Int,
        notifyOnRefresh: Boolean = true,
    ): Boolean {
        val storedSeverity = when {
            paramSeverity > 0 -> paramSeverity
            initialDamage > 0 -> severityForInitialDamage(initialDamage)
            else -> 0
        }
        if (storedSeverity <= 0) return false

        val current = player.vars["varp.poison_severity"]
        if (current > 0) {
            val incomingDamage = damageForSeverity(storedSeverity)
            val currentDamage = damageForSeverity(current)
            if (incomingDamage < currentDamage) return false
            if (incomingDamage == currentDamage && storedSeverity <= current) return false
        }
        if (PlayerVenom.isEnvenomed(player)) return false
        if (ToxinImmunity.hasPoisonImmunity(player)) return false
        if (hasWornPoisonEnvenomImmunity(player)) return false

        val starting = current <= 0
        val notify = starting || notifyOnRefresh
        VarPlayerIntMapSetter.set(player, "varp.poison_severity", storedSeverity)
        if (starting) {
            player.timer("timer.player_poison", TICK_INTERVAL)
        }
        if (notify) {
            player.mes("You have been poisoned!", ChatType.Spam)
        }
        Toxin.syncStatusOrbs(player)
        if (notify) {
            Toxin.restartPoisonBuff(player)
        }
        return true
    }

    private fun queuePoisonHit(player: Player, damage: Int) {
        player.queueHit(
            delay = 1,
            type = HitType.Typeless,
            damage = damage,
            hitmark = hitmark_groups.poison_damage,
            modifier = NoopPlayerHitModifier,
        )
    }

    public fun clear(player: Player) {
        VarPlayerIntMapSetter.set(player, "varp.poison_severity", 0)
        player.clearTimer("timer.player_poison")
        Toxin.syncStatusOrbs(player)
    }

    public fun onPoisonTimerTick(player: Player) {
        var severity = player.vars["varp.poison_severity"]
        if (severity <= 0) {
            clear(player)
            return
        }

        queuePoisonHit(player, damageForSeverity(severity))

        severity--
        if (severity <= 0) {
            clear(player)
            Toxin.restartPoisonBuff(player)
            return
        }
        VarPlayerIntMapSetter.set(
            player,
            "varp.poison_severity",
            severity,
        )

        player.timer(
            "timer.player_poison",
            TICK_INTERVAL,
        )

        Toxin.syncStatusOrbs(player)
        Toxin.restartPoisonBuff(player)
    }
}
