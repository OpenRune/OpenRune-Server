package org.rsmod.content.bosses.grotesqueguardians

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.righthand
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.type.getOrNull
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class GrotesqueGuardians
@Inject
constructor(
    private val deps: BossDeps,
    private val fight: GuardiansFight,
    private val hazards: RoofHazards,
) : PluginScript() {
    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(GuardianExternals.BLAST) { _, npc, target, _ ->
            hazards.blast(npc, target)
        }
        deps.extensionRegistry.register(GuardianExternals.STONE_BALL) { ctx ->
            ctx.tile?.let { hazards.stoneBall(ctx.npc, ctx.target.uid, it) }
        }
        deps.extensionRegistry.register(GuardianExternals.PRISON) { _, npc, target, _ ->
            hazards.imprison(npc, target.uid)
        }
        BossCombat.register(this, duskSpec(deps.random), deps, onModifyHit = { shieldDusk() })
        BossCombat.register(this, dawnSpec, deps, onModifyHit = { keepAlive() })
        onOpLoc1("loc.gargboss_healsphere_small") { fight.absorbSphere(player, it.loc.coords) }
        onOpLoc1("loc.gargboss_healsphere_med") { fight.absorbSphere(player, it.loc.coords) }
        onOpLoc1("loc.gargboss_healsphere_large") { fight.absorbSphere(player, it.loc.coords) }
        onNpcQueue(npcType(DuskForms.ENRAGED), "queue.death") { with(fight) { duskDies() } }
        onNpcQueue(npcType(DawnForms.AIRBORNE_AGAIN), "queue.death") { with(fight) { dawnDies() } }
    }

    private fun NpcHitEvents.Modify.shieldDusk() {
        val phase = deps.encounter(npc).currentPhaseName
        val attacker =
            hit.sourceUid
                ?.takeIf { hit.isFromPlayer }
                ?.let { PlayerUid(it).resolve(deps.playerList) }
        if (phase != DuskPhases.EXPOSED && phase != DuskPhases.ENRAGED) {
            hit.damage = 0
            attacker?.mes("Dusk is defending himself with his wing! He absorbs the attack.")
            return
        }
        if (hit.type == HitType.Ranged || hit.type == HitType.Magic) {
            hit.damage = 0
            attacker?.mes("Dusk's stone armour absorbs all magic and ranged based attacks.")
            return
        }
        keepAlive()
    }

    private fun NpcHitEvents.Modify.keepAlive() {
        if (fight.survives(npc)) {
            hit.damage = hit.damage.coerceAtMost((npc.hitpoints - LAST_HITPOINTS).coerceAtLeast(0))
        }
    }

    private fun npcType(symbol: String) = checkNotNull(ServerCacheManager.getNpc(symbol)) { symbol }

    private companion object {
        /** One more than what a rock hammer finishes off. */
        private const val LAST_HITPOINTS = 10
    }
}

/** Only halberds reach Dawn while she's in the air. */
internal class DawnFlightHook @Inject constructor(private val types: AttackTypes) :
    NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!npc.isDawn) return NpcAttackValidateResult.Pass
        val type = types.get(player)
        if (type != null && !type.isMelee) return NpcAttackValidateResult.Pass
        val weapon = getOrNull(player.righthand)
        if (weapon != null && weapon.isCategoryType("category.halberd")) {
            return NpcAttackValidateResult.Pass
        }
        return NpcAttackValidateResult.Deny(
            "Dawn is flying too high for you to attack using melee."
        )
    }
}
