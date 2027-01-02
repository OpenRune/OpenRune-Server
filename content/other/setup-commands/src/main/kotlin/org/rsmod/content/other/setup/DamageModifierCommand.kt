package org.rsmod.content.other.setup

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import kotlin.math.roundToInt
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitBuilder
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DamageModifierCommand @Inject constructor(private val players: PlayerList) : PluginScript() {
    private var Player.damageModified by boolVarBit("varbit.admin_damage_modified")
    private var Player.damagePercent by intVarBit("varbit.admin_damage_percent")

    override fun ScriptContext.startup() {
        onCommand("dmgmod") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Multiply the damage you deal to npcs (ex: ::dmgmod 1.25, ::dmgmod 1 for normal)"
            cheat { setModifier(this) }
        }
        onEvent<NpcHitEvents.Incoming> { modifyDamage(hit) }
    }

    private fun setModifier(cheat: Cheat) {
        val player = cheat.player
        val input = cheat.args.firstOrNull()
        if (input == null) {
            player.mes("Damage modifier: ${player.currentModifier()}. ${DamageModifier.USAGE}")
            return
        }
        val percent = DamageModifier.parse(input)
        if (percent == null) {
            player.mes("The damage modifier has to be from 0 to ${DamageModifier.MAX}.")
            return
        }
        player.damagePercent = percent
        player.damageModified = percent != DamageModifier.NORMAL_PERCENT
        player.mes("Damage modifier: ${player.currentModifier()}.")
    }

    private fun modifyDamage(hit: HitBuilder) {
        if (!hit.isFromPlayer) return
        val attacker = hit.sourceUid?.let { PlayerUid(it).resolve(players) } ?: return
        if (attacker.damageModified) DamageModifier.apply(hit, attacker.damagePercent)
    }

    private fun Player.currentModifier(): String =
        if (damageModified) "${damagePercent / 100.0}" else "1.0 (normal)"
}

internal object DamageModifier {
    const val NORMAL_PERCENT = 100
    const val MAX = 100
    const val USAGE = "Use ::dmgmod 1.25 for 25% more, ::dmgmod 1 for normal."

    private const val MAX_HIT_DAMAGE = Short.MAX_VALUE.toLong()

    /** The modifier in percent, or null when [input] is not a number from 0 to [MAX]. */
    fun parse(input: String): Int? {
        val modifier = input.replace(',', '.').toDoubleOrNull() ?: return null
        if (modifier.isNaN() || modifier < 0.0 || modifier > MAX) return null
        return (modifier * NORMAL_PERCENT).roundToInt()
    }

    fun apply(hit: HitBuilder, percent: Int) {
        hit.damage = scale(hit.damage, percent)
        if (hit.sourceMaxDamageThreshold != Int.MAX_VALUE) {
            hit.sourceMaxDamageThreshold = scale(hit.sourceMaxDamageThreshold, percent)
        }
    }

    /** A hit that did damage keeps at least 1, as npcs such as Vorkath's spawn take 0 for a miss. */
    fun scale(damage: Int, percent: Int): Int {
        if (damage <= 0 || percent <= 0) return 0
        val scaled = damage.toLong() * percent / NORMAL_PERCENT
        return scaled.coerceIn(1, MAX_HIT_DAMAGE).toInt()
    }
}
