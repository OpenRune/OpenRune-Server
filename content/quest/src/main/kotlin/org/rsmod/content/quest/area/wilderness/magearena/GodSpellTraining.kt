package org.rsmod.content.quest.area.wilderness.magearena

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.spells.attack.SpellCastHook
import org.rsmod.content.quest.area.wilderness.magearena.ArenaGod.Companion.CASTS_TO_MASTER
import org.rsmod.game.entity.PathingEntity

/** A god spell has to be cast a hundred times in the arena before it works anywhere else. */
class GodSpellTraining @Inject constructor(private val areas: AreaChecker) : SpellCastHook {
    // UNVERIFIED: nobody tried this in a recording, so the text is the one other unlearnt spells give.
    override fun canCast(access: ProtectedAccess, attack: CombatAttack.Spell): Boolean {
        val god = ArenaGod.ofSpell(attack.spell.obj) ?: return true
        if (god.isMastered(access.player) || access.isInRing()) return true
        access.mes("You haven't learnt how to cast this spell yet.")
        return false
    }

    override fun onCast(access: ProtectedAccess, attack: CombatAttack.Spell) {
        val god = ArenaGod.ofSpell(attack.spell.obj) ?: return
        val casts = god.casts(access.player)
        if (casts < CASTS_TO_MASTER && access.isInRing()) {
            god.setCasts(access.player, casts + 1)
        }
    }

    override suspend fun afterSpell(
        access: ProtectedAccess,
        target: PathingEntity,
        attack: CombatAttack.Spell,
    ) {
        val god = ArenaGod.ofSpell(attack.spell.obj) ?: return
        if (god.casts(access.player) != CASTS_TO_MASTER) return
        god.setCasts(access.player, MASTERED)
        access.mes("You can now cast ${god.spellName} outside the Arena.")
        access.mesbox(
            "Congratulations. Your ability to summon ${god.improvedSpell} has improved. " +
                "You may now use this spell outside of the Arena."
        )
    }

    private fun ProtectedAccess.isInRing(): Boolean = areas.inArea("area.mage_arena_ring", coords)

    private companion object {
        const val MASTERED = 1000
    }
}
