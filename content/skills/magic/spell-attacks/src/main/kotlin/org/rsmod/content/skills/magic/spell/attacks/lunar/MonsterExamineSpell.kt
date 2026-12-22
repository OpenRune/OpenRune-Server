package org.rsmod.content.skills.magic.spell.attacks.lunar

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackMap
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/**
 * The cache types this as a combat spell, so it is cast like one but never hits. The official
 * four-tab panel is not in yet, so the stats are listed in the chatbox instead.
 */
class MonsterExamineSpell : SpellAttackMap {
    override fun SpellAttackRepository.register(manager: SpellAttackManager) {
        register("obj.66_monster_examine", MonsterExamine(manager))
    }

    private class MonsterExamine(private val manager: SpellAttackManager) : SpellAttack {
        override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
            if (manager.attemptCast(this, attack).isFailure()) {
                return
            }
            anim("seq.dream_player_monsterexam_statspy")
            target.spotanim("spotanim.dream_spell_monsterexam_statspy_spotanim")
            soundSynth("synth.lunar_stat_spy")
            statAdvance("stat.magic", attack.spell.castXp)
            describe(target)
            publish(PlayerActivityEvent(player, "monster_examine:${target.visType.name}"))
        }

        override suspend fun ProtectedAccess.attack(target: Player, attack: CombatAttack.Spell) {
            mes("You can only cast this spell on monsters.")
        }

        private fun ProtectedAccess.describe(npc: Npc) {
            val type = npc.visType
            mes("${type.name}: combat level ${type.combatLevel}, hitpoints ${npc.hitpoints}.")
            mes(
                "Attack ${npc.attackLvl}, Strength ${npc.strengthLvl}, " +
                    "Defence ${npc.defenceLvl}, Ranged ${npc.rangedLvl}, Magic ${npc.magicLvl}."
            )
            val defences =
                listOf(
                    "stab" to BaseParams.defence_stab,
                    "slash" to BaseParams.defence_slash,
                    "crush" to BaseParams.defence_crush,
                    "magic" to BaseParams.defence_magic,
                    "light ranged" to BaseParams.defence_light,
                    "standard ranged" to BaseParams.defence_standard,
                    "heavy ranged" to BaseParams.defence_heavy,
                )
            mes(
                "Defence bonuses: " +
                    defences.joinToString { (name, param) ->
                        "$name ${type.paramOrNull(param) ?: 0}"
                    }
            )
        }
    }
}
