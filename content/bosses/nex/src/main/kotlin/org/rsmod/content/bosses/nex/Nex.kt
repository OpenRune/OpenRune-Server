package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Nex
@Inject
constructor(
    private val deps: BossDeps,
    private val fight: NexFight,
    private val specials: NexSpecials,
    private val death: NpcDeath,
) : PluginScript() {

    override fun ScriptContext.startup() {
        specials.register()

        BossCombat.register(
            this,
            nexSpec(),
            deps,
            onModifyHit = { fight.onModifyBossHit(npc, hit) },
            onCombatTick = { fight.stateOf(npc)?.let { fight.capDefenceDrain(npc) } },
            onHit = { fight.onBossHitLanded(npc, hit) },
        )
        registerMage(fumusSpec(), FUMUS)
        registerMage(umbraSpec(), UMBRA)
        registerMage(cruorSpec(), CRUOR)
        registerMage(glaciesSpec(), GLACIES)
        registerReaver()

        val bossIds =
            listOf(NEX, NEX_SPAWNING, NEX_SOULSPLIT, NEX_DEFLECT, NEX_DYING)
                .map { it.asRSCM(RSCMType.NPC) }
                .toSet()
        onEvent<NpcStateEvents.Delete> {
            if (npc.type.id in bossIds) fight.stop(npc)
        }
    }

    private fun ScriptContext.registerMage(spec: BossSpec, type: String) {
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { if (!fight.mageVulnerable(npc)) hit.damage = 0 },
        )
        val npcType = ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)) ?: return
        onNpcQueue(npcType, "queue.death") {
            fight.onMageDeath(npc)
            death.deathNoDrops(this)
        }
    }

    private fun ScriptContext.registerReaver() {
        BossCombat.register(
            this,
            reaverSpec(),
            deps,
            onHit = { healAttacker(this) },
        )
        val npcType = ServerCacheManager.getNpc(REAVER.asRSCM(RSCMType.NPC)) ?: return
        onNpcQueue(npcType, "queue.death") { death.deathNoDrops(this) }
    }

    private fun healAttacker(event: NpcHitEvents.Impact) {
        if (!event.hit.isFromPlayer || event.hit.damage <= 0) return
        val attacker = event.hit.resolvePlayerSource(deps.playerList) ?: return
        attacker.statHeal("stat.hitpoints", event.hit.damage / 2, 0)
    }
}

private fun reaverSpec(): BossSpec =
    boss(REAVER) {
        stats(attackRate = 4)
        ability(
            "attack",
            hit {
                damage(Accuracy(on = Roll(0..REAVER_MAX_HIT)))
                type(Melee)
            },
        )
        phase("combat") {
            attackRate = 4
            weightedSelectorRandom { +random("attack", weight = 1, requires = WithinMeleeRange) }
        }
    }

private const val REAVER_MAX_HIT = 20
