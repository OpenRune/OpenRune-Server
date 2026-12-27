package org.rsmod.content.minigames.shadesofmortton

import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.npc.combatDefaultRetaliate
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private val Npc.aggressivePlayer by typePlayerUidVarn("varn.aggressive_player")

class Shades
@Inject
constructor(
    private val forms: ShadeForms,
    private val interactions: AiPlayerInteractions,
    private val random: GameRandom,
    private val npcs: NpcList,
    private val worldQueues: WorldQueueList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((shadow, shade) in forms.forms) {
            onNpcQueue(shadow, "queue.com_retaliate_player") { provoke(npc) }
            onAiTimer(shade) { settle(npc) }
        }
        onEvent<PlayerHitEvents.Impact> {
            if (hit.damage > 0 && hit.isFromNpc) {
                val source = hit.resolveNpcSource(npcs)
                if (source != null && forms.isShade(source)) {
                    chill(player)
                }
            }
        }
    }

    private fun provoke(npc: Npc) {
        val attacker = interactions.resolvePlayer(npc.aggressivePlayer) ?: return
        val provokedAt = npc.currentMapClock
        npc.combatDefaultRetaliate(interactions)
        if (npc.coords.chebyshevDistance(attacker.coords) <= 1) {
            forms.rise(npc)
            npc.actionDelay = provokedAt + ShadeAttacks.FIRST_ATTACK_TICKS
            return
        }
        worldQueues.add(1) {
            if (npc.isValidTarget() && forms.isShadow(npc)) {
                forms.rise(npc)
                npc.delay(ShadeForms.RISE_TICKS)
                npc.actionDelay = provokedAt + FIRST_ATTACK_AFTER_CHASE_TICKS
            }
        }
    }

    @OptIn(InternalApi::class)
    private fun settle(npc: Npc) {
        if (npc.hitpoints > 0 && !npc.hasInteraction()) {
            forms.sink(npc)
        }
    }

    private fun chill(player: Player) {
        player.anim("seq.human_shade_defence")
        player.spotanim("spotanim.shade_attack")
        if (random.of(maxExclusive = STRENGTH_DRAIN_CHANCE) == 0) {
            player.statSub("stat.strength", constant = 1, percent = 0)
        }
    }

    private companion object {
        const val STRENGTH_DRAIN_CHANCE = 20
        const val FIRST_ATTACK_AFTER_CHASE_TICKS = 4
    }
}
