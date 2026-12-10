package org.rsmod.content.bosses.nex

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import kotlin.math.ceil
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.player.hook.AnvilOpHook
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.game.inv.isType
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcHitpointsFloorHook>(NexHitpointsFloor::class.java)
        addSetBinding<NpcAttackValidateHook>(NexAttackValidate::class.java)
        addSetBinding<NpcDeathKillHook>(NexLoot::class.java)
        addSetBinding<NpcDeathDropHook>(NexLoot::class.java)
        addSetBinding<AnvilOpHook>(NexAnvil::class.java)
    }
}

class NexHitpointsFloor @Inject constructor(private val fight: NexFight) : NpcHitpointsFloorHook {
    override fun floor(npc: Npc, hit: Hit): Int {
        val state = fight.stateOf(npc) ?: return 0
        if (state.dying) return minOf(1, npc.hitpoints)
        if (fight.nexImmune(state) || state.transitioning) return npc.hitpoints
        return fight.phaseFloor(state)
    }
}

class NexAttackValidate @Inject constructor(private val fight: NexFight) : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        val state = fight.stateOf(npc)
        if (state != null) {
            val immune = fight.nexImmune(state) || state.mageCalled || state.transitioning || state.dying
            return if (immune) NpcAttackValidateResult.Deny("Nex is immune to your attacks!")
            else NpcAttackValidateResult.Pass
        }
        if (fight.isMage(npc) && !fight.mageVulnerable(npc)) {
            return NpcAttackValidateResult.Deny("${npc.visType.name} is currently immune to your attacks.")
        }
        return NpcAttackValidateResult.Pass
    }
}

class NexHitEffects
@Inject
constructor(
    private val fight: NexFight,
    private val specials: NexSpecials,
    private val npcList: NpcList,
    private val random: GameRandom,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onEvent<PlayerHitEvents.Impact> {
            if (!hit.isFromNpc) return@onEvent
            val source = hit.resolveNpcSource(npcList) ?: return@onEvent
            val state = fight.stateOf(source)
            if (state != null) {
                if (state.sacrificeImpacts.remove(player.slotId)) {
                    specials.sacrificeImpact(player)
                    return@onEvent
                }
                onNexHit(state, source, player, hit)
                return@onEvent
            }
            if (fight.stateOfReaver(source) != null) {
                if (hit.damage > 0) source.heal(hit.damage / 4)
                return@onEvent
            }
            val mageState = fight.stateOfMage(source) ?: return@onEvent
            if (mageState.phase == NexPhase.BLOOD && hit.damage > 0) {
                fight.healBoss(source, hit.damage / 4)
            }
        }
    }

    private fun onNexHit(state: NexState, source: Npc, player: Player, hit: Hit) {
        val damage = hit.damage
        when (state.phase) {
            NexPhase.SMOKE -> if (hit.type == EngineHitType.Magic) rollDrag(state, player)
            NexPhase.SHADOW ->
                if (hit.type == EngineHitType.Ranged && damage > 0) {
                    drain(player, ceil(damage / 10.0).toInt())
                }
            NexPhase.BLOOD ->
                if (hit.type == EngineHitType.Magic && damage > 0) {
                    fight.deps.worldQueues.add(1) { fight.healBoss(source, damage / 4) }
                    drain(player, 5)
                }
            NexPhase.ICE ->
                if (hit.type == EngineHitType.Magic && damage > 0) drain(player, damage / 2)
            NexPhase.ZAROS -> {
                if (hit.type == EngineHitType.Magic) drain(player, 5)
                if (source.isVisType(NEX_SOULSPLIT)) {
                    fight.soulSplit(state, player, damage)
                } else if (hit.type == EngineHitType.Melee && damage > 0 && random.of(4) == 0) {
                    turmoil(source, player)
                }
            }
        }
    }

    private fun rollDrag(state: NexState, player: Player) {
        val praying = player.vars["varbit.prayer_protectfrommagic"] == 1
        if (random.of(if (praying) 8 else 4) == 0) specials.drag(state, player)
    }

    private fun drain(player: Player, amount: Int) {
        val shielded = player.worn[Wearpos.LeftHand.slot].isType("obj.spectral")
        val scaled = if (shielded) amount / 2 else amount
        if (scaled > 0) player.statSub("stat.prayer", scaled, 0)
    }

    private fun turmoil(source: Npc, player: Player) {
        val stats = listOf("stat.attack", "stat.strength", "stat.defence", "stat.ranged", "stat.magic")
        fight.deps.worldQueues.add(1) {
            for (stat in stats) player.statSub(stat, TURMOIL_DRAIN, 0)
            val boss = source
            if (boss.isSlotAssigned) {
                val cap = boss.baseAttackLvl * TURMOIL_CAP_PERCENT / 100
                boss.attackLvl = minOf(cap, boss.attackLvl + 1)
                boss.strengthLvl = minOf(boss.baseStrengthLvl * TURMOIL_CAP_PERCENT / 100, boss.strengthLvl + 1)
            }
        }
    }

    private companion object {
        const val TURMOIL_DRAIN = 2
        const val TURMOIL_CAP_PERCENT = 125
    }
}
