package org.rsmod.content.minigames.fightcaves

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.player.hook.PlayerLogoutRequestHook
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule

internal class FightCavesDeathHook
@Inject
constructor(private val controller: FightCavesController) : PlayerDeathHook {
    override val priority: Int = 50

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        controller.runFor(context.player) ?: return null
        return PlayerDeathHandling(
            keepCount = Int.MAX_VALUE,
            dropReceiver = null,
            dropDuration = 0,
            revealDelay = 0,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.KEEP,
            safe = true,
        )
    }
}

internal class FightCavesRespawnHook
@Inject
constructor(private val controller: FightCavesController) : PlayerRespawnHook {
    override fun respawnCoords(player: Player): CoordGrid? =
        controller.runFor(player)?.let { FightCaves.DEATH_RESPAWN }

    override fun announceDeath(player: Player): Boolean = controller.onPlayerDied(player)
}

/** Reaching 0 hitpoints after TzTok-Jad has already fallen does not lose the fight. */
internal class FightCavesVictoryDeathHook
@Inject
constructor(private val controller: FightCavesController) : PlayerDeathOverrideHook {
    override suspend fun ProtectedAccess.override(): Boolean {
        if (controller.runFor(player)?.jadKilled != true) return false
        // UNVERIFIED: how much health the player is left with.
        statRestore("stat.hitpoints")
        return true
    }
}

internal class FightCavesLogoutHook
@Inject
constructor(private val controller: FightCavesController) : PlayerLogoutRequestHook {
    override fun onLogoutRequest(player: Player): Boolean {
        val run = controller.runFor(player) ?: return false
        if (run.finished || player.fcLogoutRequested) return false
        player.fcLogoutRequested = true
        player.mes(
            "<col=ef1020>Your logout request has been received. The minigame will be paused at the " +
                "end of this wave.<br><col=ef1020>If you try to log out before that, you will have " +
                "to repeat this wave."
        )
        return true
    }
}

internal class FightCavesHealerHook
@Inject
constructor(private val controller: FightCavesController) : NpcAttackHook {
    override fun onAttack(npc: Npc, target: Player) {}

    override fun replacesAttack(npc: Npc, target: Player): Boolean =
        FightCaveNpc.of(npc) == FightCaveNpc.YT_HURKOT && controller.healInsteadOfAttack(npc)
}

class FightCavesModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackHook>(FightCavesHealerHook::class.java)
        addSetBinding<PlayerDeathHook>(FightCavesDeathHook::class.java)
        addSetBinding<PlayerRespawnHook>(FightCavesRespawnHook::class.java)
        addSetBinding<PlayerDeathOverrideHook>(FightCavesVictoryDeathHook::class.java)
        addSetBinding<PlayerLogoutRequestHook>(FightCavesLogoutHook::class.java)
    }
}
