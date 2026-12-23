package org.rsmod.content.skills.magic.spell.attacks.standard

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.npc.stat.statDrain
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statDrain
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList

class GodSpells @Inject constructor(private val worldQueues: WorldQueueList) : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        for (spell in GodSpell.entries) {
            register(spell.obj, GodSpellAttack(manager, spell))
        }
    }

    private enum class GodSpell(
        val obj: String,
        val impact: String,
        val hitSound: String,
        val failSound: String,
    ) {
        SaradominStrike(
            obj = "obj.60_saradomin_strike",
            impact = "spotanim.saradomin_lightning",
            hitSound = "synth.saradomin_strike",
            failSound = "synth.saradomin_strike_fail",
        ),
        ClawsOfGuthix(
            obj = "obj.60_claws_of_guthix",
            impact = "spotanim.guthix_claw_green",
            hitSound = "synth.claws_of_guthix",
            failSound = "synth.claws_of_guthix_fail",
        ),
        FlamesOfZamorak(
            obj = "obj.60_flames_of_zamorak",
            impact = "spotanim.zamorak_flame",
            hitSound = "synth.flames_of_zamorak",
            failSound = "synth.flames_of_zamorak_fail",
        ),
    }

    private inner class GodSpellAttack(
        private val manager: SpellAttackManager,
        private val spell: GodSpell,
    ) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            cast(target, ProjAnim.fromBoundsToNpc(player.bounds(), target, -1, PROJANIM), attack)
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            val proj = ProjAnim.fromBoundsToPlayer(player.bounds(), target, -1, PROJANIM)
            if (cast(target, proj, attack)) {
                publish(PlayerActivityEvent(player, "god_spell_player"))
            }
        }

        /** Returns whether the spell hit; a splash still uses the runes. */
        private fun ProtectedAccess.cast(
            target: PathingEntity,
            proj: ProjAnim,
            attack: CombatAttack.Spell,
        ): Boolean {
            val castResult = manager.attemptCast(this, attack)
            if (castResult.isFailure()) {
                return false
            }

            player.anim(CAST_ANIM, priority = 6)
            val (serverDelay, clientDelay) = proj.durations
            val spellObj = attack.spell.obj

            if (manager.rollSplash(this, target, attack, castResult)) {
                manager.playSplashFx(this, target, clientDelay, spell.failSound, SOUND_RADIUS)
                manager.queueSplashHit(this, target, spellObj, clientDelay, serverDelay)
                manager.continueCombatIfAutocast(this, target)
                return false
            }

            val damage = manager.rollMaxHit(this, target, attack, castResult, BASE_MAX_HIT)
            manager.playHitFx(
                source = this,
                target = target,
                clientDelay = clientDelay,
                castSound = null,
                soundRadius = SOUND_RADIUS,
                hitSpot = spell.impact,
                hitSpotHeight = 0,
                hitSound = spell.hitSound,
            )
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueMagicHit(this, target, spellObj, damage, clientDelay, serverDelay)
            queueDrain(target, serverDelay)
            manager.continueCombatIfAutocast(this, target)
            return true
        }

        private fun queueDrain(target: PathingEntity, serverDelay: Int) {
            val npcUid = (target as? Npc)?.uid
            worldQueues.add(serverDelay) {
                when (target) {
                    is Npc -> if (target.uid == npcUid && target.hitpoints > 0) drain(target)
                    is Player -> if (target.isValidTarget()) drain(target)
                }
            }
        }

        private fun drain(target: Npc) {
            when (spell) {
                GodSpell.SaradominStrike -> Unit
                GodSpell.ClawsOfGuthix -> target.statDrain("stat.defence", 1, DRAIN_PERCENT)
                GodSpell.FlamesOfZamorak -> target.statDrain("stat.magic", 1, DRAIN_PERCENT)
            }
        }

        private fun drain(target: Player) {
            when (spell) {
                GodSpell.SaradominStrike -> target.statSub("stat.prayer", 1, 0)
                GodSpell.ClawsOfGuthix -> target.statDrain("stat.defence", 1, DRAIN_PERCENT)
                GodSpell.FlamesOfZamorak -> target.statDrain("stat.magic", 1, DRAIN_PERCENT)
            }
        }
    }

    private companion object {
        const val PROJANIM = "projanim.magic_spell"
        const val CAST_ANIM = "seq.human_casting"
        const val BASE_MAX_HIT = 20
        const val SOUND_RADIUS = 8
        const val DRAIN_PERCENT = 5
    }
}
