package org.rsmod.content.areas.wilderness.teleblock

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getOrNull

internal class TeleBlockSpell : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        register("obj.85_teleport_block", TeleBlockAttack(manager))
    }

    // UNVERIFIED: no recording of a player's cast. The flight is that of the other spells, and the
    // lines for a monster and for a target that is still blocked or immune are unknown.
    private class TeleBlockAttack(private val manager: SpellAttackManager) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            manager.stopCombat(this)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            if (target.teleBlockCycles > 0) {
                manager.stopCombat(this)
                return
            }

            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return
            }

            val holdsStaff = getOrNull(attack.weapon)?.isCategoryType("category.staff") == true
            val anim =
                if (holdsStaff) "seq.human_casting_tele_block_staff"
                else "seq.human_casting_tele_block"
            player.anim(anim, priority = 6)

            val splash = manager.rollSplash(this, target, attack, castResult)
            val travel =
                if (splash) "spotanim.tele_block_travel_forfail" else "spotanim.teleport_reverse"
            val proj = manager.spawnProjectile(this, target, travel, "projanim.magic_spell")
            val (serverDelay, clientDelay) = proj.durations

            if (splash) {
                manager.playSplashFx(this, target, clientDelay, CAST_SOUND, SOUND_RADIUS)
                manager.queueSplashHit(this, target, attack.spell.obj, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return
            }

            statAdvance("stat.magic", LANDED_XP)
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = CAST_SOUND,
                soundRadius = SOUND_RADIUS,
                hitSpot = "spotanim.tele_block_impact",
                hitSpotHeight = 0,
                hitSound = "synth.teleportblock_impact",
            )
            target.teleBlock(player.displayName)
            target.queueCombatRetaliate(player, serverDelay)
            manager.continueCombatIfAutocast(this, target)
        }
    }

    private companion object {
        const val CAST_SOUND = "synth.teleportblock_cast"
        const val SOUND_RADIUS = 10

        /** On top of the 84 experience every cast gives. */
        const val LANDED_XP = 11.0
    }
}
