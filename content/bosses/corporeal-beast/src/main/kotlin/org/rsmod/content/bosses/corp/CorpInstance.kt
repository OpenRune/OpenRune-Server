package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.DEFAULT_EMPTY_INSTANCE_RECLAIM_TICKS
import org.rsmod.api.instances.DEFAULT_INSTANCE_GRACE_TICKS
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.instances.events.InstanceEndedEvent
import org.rsmod.api.instances.events.InstancePlayerJoinEvent
import org.rsmod.api.instances.events.InstancePlayerLeaveEvent
import org.rsmod.api.instances.events.InstanceStartedEvent
import org.rsmod.api.instances.events.instanceEventId
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.MusicRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorpInstance
@Inject
constructor(
    private val registry: BossInstanceRegistry,
    private val manager: InstanceManager,
    private val worldClock: MapClock,
    private val players: PlayerList,
    private val launcher: ProtectedAccessLauncher,
    private val musicPlayer: MusicPlayer,
) : PluginScript() {

    private val ironmanOwners = ConcurrentHashMap<Long, Boolean>()

    override fun ScriptContext.startup() {
        registry.register(Corp.INSTANCE_KEY, SPEC)
        onEvent<InstanceStartedEvent>(instanceEventId(Corp.INSTANCE_KEY)) {
            val owner = players.firstOrNull { it.uuid == ownerId } ?: return@onEvent
            ironmanOwners[ownerId] = owner.isAnyIronman
        }
        onEvent<InstancePlayerJoinEvent>(instanceEventId(Corp.INSTANCE_KEY)) {
            val ownerIronman =
                ironmanOwners[ownerId] ?: players.firstOrNull { it.uuid == ownerId }?.isAnyIronman
            if (!isOwner && (player.isAnyIronman || ownerIronman == true)) {
                eject(player, instanceId)
                return@onEvent
            }
            setInsideInstance(player, true)
            musicPlayer.unlockAndPlay(player, MusicRow.getRow(Corp.LOBBY_MUSIC))
        }
        onEvent<InstancePlayerLeaveEvent>(instanceEventId(Corp.INSTANCE_KEY)) {
            setInsideInstance(player, false)
        }
        onEvent<InstanceEndedEvent>(instanceEventId(Corp.INSTANCE_KEY)) {
            ironmanOwners.remove(ownerId)
        }
    }

    private fun eject(player: Player, instanceId: InstanceId) {
        val session = manager.sessionForId(instanceId) ?: return
        val exit = manager.leave(player, session, worldClock.cycle)
        player.mes("Ironmen cannot enter another player's instance.")
        launcher.launch(player) { telejump(exit, TeleportType.Exempt) }
    }

    private fun setInsideInstance(player: Player, inside: Boolean) {
        VarPlayerIntMapSetter.set(player, Corp.INSIDE_INSTANCE, if (inside) 1 else 0)
    }

    private companion object {
        private val ENTER = RegionLocal(2, 46, 66, 20, 30)
        private val EXIT = CoordGrid(2964, 4254, 2)

        private val AREA =
            InstanceArea.copyRegions(
                centerRegionId = Corp.LAIR_REGION,
                gridSize = 1,
                level = 2,
                enterCoord = ENTER,
                exitCoord = EXIT,
                npcSpawns = listOf(InstanceNpc(Corp.NPC, Corp.BOSS_SPAWN)),
            )

        private val SPEC =
            InstanceSpec(
                fee = 200_000,
                feeFromBank = false,
                maxPlayers = 100,
                reclaimTicks = DEFAULT_EMPTY_INSTANCE_RECLAIM_TICKS,
                graceTicks = DEFAULT_INSTANCE_GRACE_TICKS,
                destroyWhenEmpty = true,
                area = AREA,
                settingsRowId = 0,
                bossNpcs = null,
                bossName = "Corporeal Beast",
                recommendedCombat = 90..126,
                teamSize = 100,
                lootMultiplier = "x1.0",
                description = "The Corporeal Beast's lair.",
            )
    }
}
