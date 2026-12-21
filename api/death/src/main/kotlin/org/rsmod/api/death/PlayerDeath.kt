package org.rsmod.api.death

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.api.mechanics.burn.Burn
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.player.canReceivePvpLoot
import org.rsmod.api.player.death.DEATH_CAUSE_ATTR
import org.rsmod.api.player.death.DeathCause
import org.rsmod.api.player.deathResetTimers
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hasProtectItemPrayer
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid

@Singleton
public class PlayerDeath
@Inject
constructor(
    private val mapClock: MapClock,
    private val drops: PlayerDeathDrops,
    private val handlingResolver: PlayerDeathHandlingResolver,
    private val preDropHooks: Set<PlayerDeathPreDropHook>,
    private val cleanupHooks: Set<PlayerDeathCleanupHook>,
    private val storageHooks: Set<PlayerDeathStorageHook>,
    private val respawnPoint: PlayerRespawnPoint,
    private val deathOverrideHooks: Set<PlayerDeathOverrideHook>,
    private val areaChecker: AreaChecker,
    private val burn: Burn,
    private val players: PlayerList,
) {
    private var Player.specialAttackType by intVarp("varp.sa_attack")
    private var Player.inInstance by boolVarBit("varbit.player_in_instance")
    private var Player.deaths by intVarp("varp.tracking_deaths")
    private var Player.insideWilderness by boolVarBit("varbit.inside_wilderness")

    public suspend fun death(access: ProtectedAccess) {
        for (hook in deathOverrideHooks) {
            if (with(hook) { access.override() }) return
        }
        access.deathSequence()
    }

    private suspend fun ProtectedAccess.deathSequence() {
        val hooked = respawnPoint.hooked(player)
        val respawn = hooked ?: PlayerRespawnPoint.DEFAULT
        val randomRespawn =
            if (hooked != null) null else mapFindSquareLineOfWalk(respawn, minRadius = 0, maxRadius = 2)

        player.deaths++
        stopAction()
        delay(2)
        anim("seq.human_death")
        delay(4)
        combatClearQueue()
        clearQueue("queue.death")

        val deathCoords = player.coords
        handleDeathDrops(player, deathCoords)

        mes("Oh dear, you are dead!")
        midiSong("midi.silence")
        midiJingle("jingle.death")
        telejump(randomRespawn ?: respawn, TeleportType.Exempt)
        resetAnim()
        resetPlayerState()
        restoreToplevelTabs(
            "component.toplevel_osrs_stretch:pvp_icons",
            "component.toplevel_osrs_stretch:side1",
            "component.toplevel_osrs_stretch:side2",
            "component.toplevel_osrs_stretch:side4",
            "component.toplevel_osrs_stretch:side5",
            "component.toplevel_osrs_stretch:side6",
            "component.toplevel_osrs_stretch:side9",
            "component.toplevel_osrs_stretch:side8",
            "component.toplevel_osrs_stretch:side7",
            "component.toplevel_osrs_stretch:side10",
            "component.toplevel_osrs_stretch:side11",
            "component.toplevel_osrs_stretch:side12",
            "component.toplevel_osrs_stretch:side13",
        )
    }

    private fun handleDeathDrops(player: Player, deathCoords: CoordGrid) {
        for (hook in preDropHooks) {
            hook.beforeDrops(player)
        }

        val bypassAdmin = player.deathDropsBypassAdmin()
        player.attr.remove(DEATH_DROPS_BYPASS_ADMIN_ATTR)
        if (player.modLevel.isAtLeast(Rights.ADMINISTRATOR) && !bypassAdmin) return

        val killer = when (val cause = player.attr[DEATH_CAUSE_ATTR]) {
            is DeathCause.ByPlayer -> cause.killer
            else -> player.attr[DEATH_KILLER_ATTR]
        }

        val context = buildContext(player, deathCoords, killer)
        val handling = handlingResolver.resolve(context)

        val emptied = storageHooks.flatMap { it.empty(player, context.isPvpDeath) }
        val result = drops.withLost(drops.selectDrops(player, context, handling), emptied)
        drops.applyDrops(player, result, handling, deathCoords)
        drops.spawnRemains(deathCoords, handling)

        player.attr.remove(DEATH_KILLER_ATTR)
        player.attr.remove(DEATH_CAUSE_ATTR)
    }

    private fun buildContext(player: Player, deathCoords: CoordGrid, killer: Player?): PlayerDeathContext {
        val wildernessLevel = deathCoords.wildernessLevel()
        val inWilderness = player.insideWilderness
        val recipient =
            if (killer != null && killer !== player && inWilderness) {
                player.damageContributions.pvpLootRecipient(killer, players, Player::canReceivePvpLoot)
            } else {
                killer
            }

        return PlayerDeathContext(
            player = player,
            coords = deathCoords,
            inWilderness = inWilderness,
            wildernessLevel = wildernessLevel,
            inRevenantCaves = areaChecker.inArea("area.revenant_caves", deathCoords),
            inInstance = player.inInstance,
            isSkulled = player.hasSkullDeathPenalty(),
            hasProtectItem = player.hasProtectItemPrayer() && !player.isHighRiskSkulled(),
            // Losing the recipient during the death animation must not turn PvP into PvM.
            recentPvpDamage = (killer != null && recipient == null) || wasRecentlyHitByPlayer(player),
            gamemode = player.gamemode,
            killer = recipient,
        )
    }

    private fun ProtectedAccess.resetPlayerState() {
        player.disablePrayers()
        player.cureAllToxins()
        burn.clear(player)
        player.deathResetTimers()

        player.specialAttackType = 0
        player.skullIcon = null

        for (hook in cleanupHooks) {
            hook.cleanup(player)
        }

        rebuildAppearance()
        camReset()
        statRestoreAll(ServerCacheManager.getStats().values.map { RSCM.getReverseMapping(RSCMType.STAT, it.id) })
        minimapReset()
    }

    private fun wasRecentlyHitByPlayer(player: Player): Boolean {
        val lastHitTick = player.attr[LAST_PVP_HIT_TICK_ATTR] ?: return false
        return (mapClock - lastHitTick) <= RECENT_PVP_HIT_TICKS
    }

    private companion object {
        private fun CoordGrid.wildernessLevel(): Int {
            if (!isInWildernessBasic()) return -1
            val y = z
            return when {
                level == 0 && x in 2944..3392 && y in 3520..4351 -> ((y - 3520) shr 3) + 1
                level == 0 && x in 3008..3071 && y in 10112..10175 -> ((y - 9920) shr 3) - 1
                level == 0 && x in 2944..3455 && y in 9920..10879 -> ((y - 9920) shr 3) + 1
                else -> 1
            }
        }
    }
}
