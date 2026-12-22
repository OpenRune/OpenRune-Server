package org.rsmod.api.combat.scripts

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.NvPCombat
import org.rsmod.api.combat.WildernessPjTimer
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatAttack.NpcDefenceRoll
import org.rsmod.api.combat.commons.CombatAttack.NpcMagic
import org.rsmod.api.combat.commons.CombatAttack.NpcMelee
import org.rsmod.api.combat.commons.CombatAttack.NpcRanged
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.combat.commons.types.RangedAttackType
import org.rsmod.api.combat.player.aggressiveNpc
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.player.isInPvnCombat
import org.rsmod.api.player.isInPvpCombat
import org.rsmod.api.script.advanced.onDefaultAiApPlayer2
import org.rsmod.api.script.advanced.onDefaultAiOpPlayer2
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class NvPCombatScript
@Inject
constructor(
    private val combat: NvPCombat,
    private val areaChecker: AreaChecker,
    private val pjTimer: WildernessPjTimer,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onDefaultAiOpPlayer2 { attemptCombat(it.target) }
        onDefaultAiApPlayer2 { attemptCombat(it.target) }
    }

    private fun StandardNpcAccess.attemptCombat(target: Player) {
        if (!canAttack(target)) {
            resetMode()
            return
        }
        val attack = npc.resolveNpcAttack()
        combat.attack(this, target, attack)
    }

    private fun StandardNpcAccess.canAttack(target: Player): Boolean {
        if (npc.pvpInterruptionUntil > mapClock) {
            return false
        }

        // Owned spawns (barrows brothers, slayer superiors) are dedicated to their owner.
        val ownedSpawn = npc.isSpawnOwnedBy(target)
        val singleCombat = !ownedSpawn && !mapMultiway(areaChecker)
        val pvpProtected = !ownedSpawn && (pjTimer.protects(target) ||
            (singleCombat && target.isInPvpCombat()))
        if (pvpProtected && !pjTimer.isSinglesPlusException(npc, target)) {
            return false
        }

        if (singleCombat) {
            if (target.isInPvnCombat()) {
                if (target.aggressiveNpc != null && target.aggressiveNpc != npc.uid) {
                    return false
                }
            }
        }
        return true
    }

    private fun Npc.resolveNpcAttack(): CombatAttack.NpcAttack {
        val category = visType.paramOrNull(params.npc_attack_type) ?: return CRUSH
        // `maxHit = 0` defers max-hit resolution to the npc's magic stats in [NvPCombat].
        return when {
            category.isType("category.attacktype_stab") -> NpcMelee(MeleeAttackType.Stab)
            category.isType("category.attacktype_slash") -> NpcMelee(MeleeAttackType.Slash)
            category.isType("category.attacktype_light") -> NpcRanged(RangedAttackType.Light)
            category.isType("category.attacktype_standard") -> NpcRanged(RangedAttackType.Standard)
            category.isType("category.attacktype_heavy") -> NpcRanged(RangedAttackType.Heavy)
            category.isType("category.attacktype_magic") -> NpcMagic(maxHit = 0)
            category.isType("category.attacktype_magical_melee") ->
                NpcMelee(MeleeAttackType.Crush, NpcDefenceRoll.Magic)
            category.isType("category.attacktype_ranged_melee") ->
                NpcMelee(MeleeAttackType.Crush, NpcDefenceRoll.Ranged)
            category.isType("category.attacktype_magical_ranged") ->
                NpcRanged(RangedAttackType.Standard, NpcDefenceRoll.Magic)
            category.isType("category.attacktype_ranged_magic") ->
                NpcMagic(maxHit = 0, defence = NpcDefenceRoll.Ranged)
            else -> CRUSH
        }
    }

    private companion object {
        private val CRUSH = NpcMelee(MeleeAttackType.Crush)
    }
}
