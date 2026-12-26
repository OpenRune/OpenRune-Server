package org.rsmod.content.raids.tob.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.death.PlayerDeathRetrievalHook
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.death.DEATH_CAUSE_ATTR
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hasProtectItemPrayer
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.resetPrayersAndTimersOnDeath
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit

private var Player.specialAttackType by intVarp("varp.sa_attack")
private var Player.trackingDeaths by intVarp("varp.tracking_deaths")

private val ALL_STATS: List<String> by lazy {
    ServerCacheManager.getStats().values.map { RSCM.getReverseMapping(RSCMType.STAT, it.id) }
}

/**
 * Wiki: deaths in the Theatre lose nothing while the party fights on; the dead wait in the room's
 * jail until the wave is won, and anyone dying outside a fight gets up at their room's entrance.
 * A Normal Mode death is still unsafe, so it loses whatever any raid's retrieval chest holds.
 */
class TobDeathOverrideHook
@Inject
constructor(private val raids: TobRaids, cleanupHooks: Set<PlayerDeathCleanupHook>) :
    PlayerDeathOverrideHook {
    private val retrievalHooks = cleanupHooks.filterIsInstance<PlayerDeathRetrievalHook>()

    override suspend fun ProtectedAccess.override(): Boolean {
        if (raids.of(player) == null) return false
        player.attr.remove(DEATH_CAUSE_ATTR)
        player.trackingDeaths++
        stopAction()
        combatClearQueue()
        delay(2)
        anim("seq.human_death")
        delay(4)
        combatClearQueue()
        resetAnim()
        val raid = raids.of(player)
        raid?.member(player)?.protectItem = player.hasProtectItemPrayer()
        if (raid != null && !raid.isEntry) retrievalHooks.forEach { it.cleanup(player) }
        val dest = raids.died(player, player.coords)
        player.disablePrayers()
        player.cureAllToxins()
        player.resetPrayersAndTimersOnDeath()
        player.statRestoreAll(ALL_STATS)
        player.specialAttackType = 0
        player.skullIcon = null
        player.rebuildAppearance()
        camReset()
        if (dest != null) telejump(dest, TeleportType.Exempt)
        raids.afterDeath(player)
        return true
    }
}

/** Wiki: only escape crystals teleport out of the Theatre. */
class TobTeleportHook @Inject constructor(private val raids: TobRaids) :
    PlayerTeleportValidateHook {
    override fun validate(player: Player, type: TeleportType, areaChecker: AreaChecker): String? {
        if (type == TeleportType.Exempt || raids.of(player) == null) return null
        return "You can't teleport from the Theatre of Blood."
    }
}

/** The jailed can't fight, and nobody fights a room's npcs from outside its barrier. */
class TobAttackHook @Inject constructor(private val raids: TobRaids) : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        val fight = raids.fightOf(npc) ?: return NpcAttackValidateResult.Pass
        val member = fight.raid.memberOrNull(player) ?: return NpcAttackValidateResult.Pass
        if (member.jailed) return NpcAttackValidateResult.Deny("You can't do that right now.")
        return NpcAttackValidateResult.Pass
    }
}

/** Damage dealt to a room's npcs counts for that room's stats and supply points. */
class TobDamageHook @Inject constructor(private val raids: TobRaids) : NpcDamageContributor {
    override fun onPlayerDamageNpc(npc: Npc, source: Player, damage: Int) {
        raids.fightOf(npc)?.recordDamage(source, damage)
    }
}

/** Bosses that run their own deaths keep a hitpoint until the fight ends them. */
class TobHpFloor @Inject constructor(private val raids: TobRaids) : NpcHitpointsFloorHook {
    override fun floor(npc: Npc, hit: Hit): Int = raids.fightOf(npc)?.hitpointsFloor(npc, hit) ?: 0
}
