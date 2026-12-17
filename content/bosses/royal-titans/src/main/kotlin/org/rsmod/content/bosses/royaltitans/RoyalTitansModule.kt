package org.rsmod.content.bosses.royaltitans

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Provider
import org.rsmod.api.combat.commons.NpcRangedAccuracyHook
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.standardKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.spells.attack.NpcSpellHitHook
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule

class RoyalTitansModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerRespawnHook>(RoyalTitansDeaths::class.java)
        addSetBinding<PlayerDeathHook>(RoyalTitansDeathHook::class.java)
        addSetBinding<NpcRangedAccuracyHook>(RoyalTitansRangedAccuracy::class.java)
        addSetBinding<NpcSpellHitHook>(RoyalTitansElementalSpells::class.java)
        addSetBinding<NpcDeathDropHook>(RoyalTitansDropHook::class.java)
    }
}

class RoyalTitansDropHook @Inject constructor() : NpcDeathDropHook {
    override fun tryConsume(context: NpcDeathDropContext): Boolean = false

    override fun suppressesDropTable(context: NpcDeathKillContext): Boolean =
        context.npc.isType("npc.rt_fire_queen") ||
            context.npc.isType("npc.rt_ice_king") ||
            context.npc.isType("npc.rt_fire_queen_inactive") ||
            context.npc.isType("npc.rt_ice_king_inactive")
}

/**
 * Counts deaths on the scoreboard. The encounter keeps the normal unsafe death handling: items go
 * to a grave outside the tunnel, as the entrance warning says.
 *
 * This runs from the respawn hook rather than [org.rsmod.api.death.PlayerDeathHook] so it also
 * counts deaths for staff accounts, which skip the drop/hook pipeline.
 */
class RoyalTitansDeaths @Inject constructor(private val encounter: RoyalTitansEncounter) :
    PlayerRespawnHook {
    override fun respawnCoords(player: Player): CoordGrid? {
        encounter.countDeath(player)
        return null
    }
}

class RoyalTitansDeathHook @Inject constructor(private val manager: InstanceManager) : PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        if (context.recentPvpDamage || !context.inInstance) {
            return null
        }
        val player = context.player
        val session = manager.sessionForPlayer(player) ?: return null
        if (session.key != RoyalTitansEncounter.INSTANCE_KEY) {
            return null
        }
        return PlayerDeathHandling(
            keepCount = standardKeepCount(context.hasProtectItem),
            dropReceiver = player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = PVP_REVEAL_DELAY,
            supplyPile = player.vars["varbit.gravestone_supplypiles_disabled"] == 0,
            untradeableHandling = UntradeableHandling.DROP,
            grave = DeathGrave(coords = GRAVE_COORD),
            alwaysKeptItemIds = GIANTSOUL_AMULET_IDS,
        )
    }

    companion object {
        val GRAVE_COORD: CoordGrid = CoordGrid(2950, 9574)
        private val GIANTSOUL_AMULET_IDS =
            setOf(
                GiantsoulAmuletRefs.CHARGED.asRSCM(RSCMType.OBJ),
                GiantsoulAmuletRefs.UNCHARGED.asRSCM(RSCMType.OBJ),
            )
    }
}

/** The titans are far more vulnerable to ranged attacks while they are out of melee reach. */
class RoyalTitansRangedAccuracy @Inject constructor(
    private val encounter: Provider<RoyalTitansEncounter>,
) : NpcRangedAccuracyHook {
    override fun multiplier(player: Player, npc: Npc): Double =
        encounter.get().rangedAccuracyMultiplier(npc)
}
