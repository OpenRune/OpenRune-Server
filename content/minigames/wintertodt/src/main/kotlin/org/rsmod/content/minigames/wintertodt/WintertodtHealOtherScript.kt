package org.rsmod.content.minigames.wintertodt

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.script.onApPlayerT
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal object HealOtherWarmth {
    const val WARMTH_PER_HITPOINT = 100

    fun missingHpEquivalent(missingWarmth: Int): Int =
        if (missingWarmth <= 0) 0 else (missingWarmth + WARMTH_PER_HITPOINT - 1) / WARMTH_PER_HITPOINT

    fun transferHp(casterHitpoints: Int, missingTargetHp: Int): Int =
        min(casterHitpoints * 3 / 4, missingTargetHp)
}

class WintertodtHealOtherScript
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val game: WintertodtGame,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onApPlayerT("component.magic_spellbook:heal_other") { castHealOther(it.target) }
    }

    private suspend fun ProtectedAccess.castHealOther(target: Player) {
        if (target === player) return
        if (!isWithinDistance(target, CAST_RANGE)) {
            apRange(CAST_RANGE)
            return
        }
        if (target.vars["varbit.option_acceptaid"] != 1) return

        val maxHitpoints = player.baseHitpointsLvl
        val minimumHitpoints = (maxHitpoints * 11 + 99) / 100
        if (player.hitpoints < minimumHitpoints) {
            mes("You need more hitpoints to cast this spell.")
            return
        }

        val inWarmth = game.inSession(target)
        val missingTargetHp =
            if (inWarmth) {
                HealOtherWarmth.missingHpEquivalent(game.missingWarmth(target))
            } else {
                target.baseHitpointsLvl - target.hitpoints
            }
        if (missingTargetHp <= 0) {
            mes("That player doesn't need healing.")
            return
        }

        val transferHp = HealOtherWarmth.transferHp(player.hitpoints, missingTargetHp)
        if (transferHp <= 0) return

        val spellObj = ServerCacheManager.getItem(HEAL_OTHER_OBJ) ?: return
        val spell = spells.getObjSpell(spellObj) ?: return
        if (runes.attemptCast(player, spell).isFailure()) return

        statAdvance("stat.magic", spell.castXp)
        anim("seq.human_castheal")
        spotanim("spotanim.quest_lunar_spellbook_energy_heal_spot_anim")
        statSub("stat.hitpoints", transferHp, 0)
        if (inWarmth) {
            game.healWarmth(target, transferHp * HealOtherWarmth.WARMTH_PER_HITPOINT)
        } else {
            target.statHeal("stat.hitpoints", transferHp, 0)
        }
    }

    private companion object {
        const val CAST_RANGE = 10
        const val HEAL_OTHER_OBJ = "obj.92_heal_other"
    }
}
