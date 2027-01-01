package org.rsmod.content.minigames.fightcaves

import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onPlayerHit
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FightCavesScript
@Inject
internal constructor(
    private val deps: BossDeps,
    private val controller: FightCavesController,
    private val npcList: NpcList,
    private val npcDeath: NpcDeath,
) : PluginScript() {
    override fun ScriptContext.startup() {
        BossCombat.register(this, FightCaveSpecs.tokXil, deps)
        BossCombat.register(this, FightCaveSpecs.ytMejKot(controller::canMejKotHeal), deps)
        BossCombat.register(this, FightCaveSpecs.ketZek, deps)
        BossCombat.register(
            this,
            FightCaveSpecs.jad,
            deps,
            onHit = { controller.onJadHit(npc, hit.damage) },
        )
        deps.extensionRegistry.register(FightCaveSpecs.MEJKOT_HEAL_HANDLER) { _, npc, _, _ ->
            controller.mejKotHeal(npc)
        }

        onNpcQueue(FightCaveNpc.TZTOK_JAD.type, "queue.death") {
            controller.onJadKilled(npc)
            npcDeath.deathWithDrops(this)
        }
        onEvent<NpcStateEvents.Delete> { controller.onNpcRemoved(npc) }

        onPlayerHit {
            if (!hit.isFromNpc) return@onPlayerHit
            val source = hit.resolveNpcSource(npcList) ?: return@onPlayerHit
            when (FightCaveNpc.of(source)) {
                FightCaveNpc.TZ_KIH,
                FightCaveNpc.TZ_KIH_ALT -> player.statSub("stat.prayer", 1, 0)
                else -> {}
            }
        }

        for (kek in listOf(FightCaveNpc.TZ_KEK, FightCaveNpc.TZ_KEK_ALT)) {
            onNpcHit(kek.type) {
                if (!hit.isFromPlayer || hit.type != HitType.Melee) return@onNpcHit
                val attacker = hit.resolvePlayerSource(deps.playerList) ?: return@onNpcHit
                attacker.queueHit(
                    delay = 1,
                    type = HitType.Typeless,
                    damage = 1,
                    modifier = deps.playerHitModifier,
                )
            }
        }

        onNpcHit(FightCaveNpc.YT_HURKOT.type) {
            if (!hit.isFromPlayer) return@onNpcHit
            val attacker = hit.resolvePlayerSource(deps.playerList) ?: return@onNpcHit
            controller.tagHealer(npc, attacker)
        }
    }
}
