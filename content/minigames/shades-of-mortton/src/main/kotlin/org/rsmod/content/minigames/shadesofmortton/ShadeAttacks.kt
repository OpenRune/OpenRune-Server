package org.rsmod.content.minigames.shadesofmortton

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.combat.commons.npc.NpcAttackOverride
import org.rsmod.api.combat.commons.npc.NpcAttackOverrideHook
import org.rsmod.api.combat.commons.player.combatPlayDefendAnim
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** A shade that misses shows no hitsplat, and its target does not count as being in combat. */
class ShadeAttacks
@Inject
constructor(
    private val forms: ShadeForms,
    private val accuracy: AccuracyFormulae,
    private val maxHits: MaxHitFormulae,
    private val random: GameRandom,
) : NpcAttackHook, NpcAttackOverrideHook {
    override fun onAttack(npc: Npc, target: Player) {}

    override fun replacesAttack(npc: Npc, target: Player): Boolean {
        if (forms.isShadow(npc)) {
            forms.rise(npc)
            npc.actionDelay = npc.currentMapClock + FIRST_ATTACK_TICKS
            return true
        }
        if (!forms.isShade(npc) || accuracy.rollMeleeAccuracy(npc, target, CRUSH, random)) {
            return false
        }
        npc.anim("seq.shade_attack")
        target.soundSynth("synth.shade_attack")
        target.combatPlayDefendAnim()
        return true
    }

    override fun override(npc: Npc, target: Player): NpcAttackOverride? {
        if (!forms.isShade(npc)) {
            return null
        }
        return NpcAttackOverride.MaxHit(
            maxHit = maxHits.getMeleeMaxHit(npc, target, CRUSH),
            guaranteed = true,
        )
    }

    companion object {
        const val FIRST_ATTACK_TICKS = 6

        private val CRUSH = MeleeAttackType.Crush
    }
}
