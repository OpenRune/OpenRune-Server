package org.rsmod.content.areas.godwars

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.npc.attackNpc
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.npc.aggression.NpcAggressionHook
import org.rsmod.api.npc.interact.AiNpcInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onAiTimer
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Npc.noticedRival by intVarn("varn.godwars_noticed_rival")

/** The followers that start fights with other gods' followers carry a `timer` in their config. */
internal class GodwarsFollowers
@Inject
constructor(
    private val hunt: Hunt,
    private val random: GameRandom,
    private val interactions: AiNpcInteractions,
) : PluginScript() {
    private val neverAttacked = NEVER_ATTACKED.mapTo(HashSet()) { it.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        GodwarsFaction.load()
        for (type in ServerCacheManager.getNpcs().values) {
            val faction = GodwarsFaction.followedBy(type) ?: continue
            if (type.timer > 0) {
                onAiTimer(type) { npc.watchForRivals(faction) }
            }
        }
    }

    /**
     * A follower weighs up its rivals once, when the first of them comes into sight, and leaves
     * them alone from then on unless it is attacked itself.
     *
     * UNVERIFIED: the odds. 153 of 242 recorded sightings led to a fight.
     */
    @OptIn(InternalApi::class)
    private fun Npc.watchForRivals(faction: GodwarsFaction) {
        if (hasInteraction()) {
            noticedRival = 0
            return
        }
        if (!isValidTarget() || !isAnyoneNear()) {
            return
        }
        val rivals = findRivals(faction)
        val alreadyNoticed = noticedRival == 1
        noticedRival = if (rivals.isEmpty()) 0 else 1
        if (rivals.isNotEmpty() && !alreadyNoticed && !random.randomBoolean(3)) {
            attackNpc(random.pick(rivals), interactions)
        }
    }

    private fun Npc.findRivals(faction: GodwarsFaction): List<Npc> =
        hunt
            .findNpcs(coords, huntRange, HuntVis.LineOfSight)
            .filter { it.isValidTarget() && it.id !in neverAttacked && it.isRivalOf(faction) }
            .toList()

    private fun Npc.isRivalOf(faction: GodwarsFaction): Boolean {
        val own = GodwarsFaction.followedBy(visType) ?: return false
        return own.servesZamorak != faction.servesZamorak
    }

    private companion object {
        private val NEVER_ATTACKED =
            listOf(
                "npc.godwars_ancient_imp",
                "npc.godwars_ancient_vampire",
                "npc.godwars_goblin3",
                "npc.godwars_spiritual_zamorak_mage",
                "npc.godwars_spiritual_zamorak_ranger",
                "npc.godwars_spiritual_zamorak_warrior",
            )
    }
}

internal class GodwarsAggression : NpcAggressionHook {
    override fun ignores(npc: Npc, player: Player): Boolean {
        GodwarsFaction.load()
        val faction = GodwarsFaction.followedBy(npc.visType) ?: return false
        return faction.wornItems(player) > 0
    }
}
