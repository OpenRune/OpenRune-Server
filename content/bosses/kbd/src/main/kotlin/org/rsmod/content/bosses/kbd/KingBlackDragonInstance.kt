package org.rsmod.content.bosses.kbd

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.instances.enterLocObjects
import org.rsmod.api.instances.hook.InstanceEnterAction
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.table.TeleportLeverRow
import org.rsmod.content.travel.maptransports.LeverTeleport
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.loc.LocLayerConstants

class KingBlackDragonInstance @Inject constructor(
    registry: BossInstanceRegistry,
    private val levers: LeverTeleport,
    private val caster: ItemTeleportCaster,
) : InstanceScript(registry) {

    override fun settingsRow(): String = "dbrow.instance_kbd"

    override fun area(): InstanceArea = INSTANCE

    override fun runsEnterPrelude(player: Player, result: InstanceManager.Result): Boolean = true

    override fun ScriptContext.configure() {
        val row = settingsRowData()
        val leverIn = TeleportLeverRow.getRow("dbrow.teleport_lever_dragon_lair_in")
        val leverOut = TeleportLeverRow.getRow("dbrow.teleport_lever_dragon_lair_out")
        val entranceLever = entranceLever()

        onEnterObject { loc -> pullIntoPublicRoom(loc, leverIn) }
        onEnterPrelude { result, enter ->
            pullIntoPrivateInstance(result, entranceLever, leverIn, enter)
        }

        row.enterLocObjects().forEach { loc ->
            onOpLoc5(loc) { enterPrivateInstance() }
            onOpLoc2(loc) { peekPublicRoom() }
        }

        onExitObject { loc -> pullOut(loc, leverOut) }
    }

    private suspend fun ProtectedAccess.enterPrivateInstance() {
        val allowed = with(caster) { canTeleport(TeleportType.WildernessLevelExempt) }
        if (allowed) {
            defaultInstanceEntry()
        }
    }

    private suspend fun ProtectedAccess.pullIntoPublicRoom(
        loc: BoundLocInfo,
        lever: TeleportLeverRow,
    ) {
        if (!with(levers) { pullAndCast(loc, lever) }) {
            return
        }
        enterPublicRoom(INSTANCE)
        if (manager.sessionForPlayer(player) != null) {
            spam(lever.arrivalMessage)
        }
    }

    private suspend fun ProtectedAccess.pullIntoPrivateInstance(
        result: InstanceManager.Result,
        loc: BoundLocInfo,
        lever: TeleportLeverRow,
        enter: InstanceEnterAction,
    ) {
        val session =
            when (result) {
                is InstanceManager.Result.Created -> result.session
                is InstanceManager.Result.Joined -> result.session
                is InstanceManager.Result.Failed -> return
            }
        if (session.isServerOwned) {
            enter()
            return
        }
        if (!with(levers) { pullAndCast(loc, lever, pullMessage = null) }) {
            return
        }
        if (manager.sessionForId(session.id) == null) {
            mes("That instance no longer exists.")
            return
        }
        enter()
    }

    private suspend fun ProtectedAccess.pullOut(loc: BoundLocInfo, lever: TeleportLeverRow) {
        if (!with(levers) { pullAndCast(loc, lever) }) {
            return
        }
        if (manager.sessionForPlayer(player) != null) {
            spam(lever.arrivalMessage)
        }
        defaultLeaveFlow()
    }

    /** The enter prelude isn't given the clicked loc, and only one entrance lever exists. */
    private fun entranceLever(): BoundLocInfo {
        val id = "loc.dragonkinginlever".asRSCM(RSCMType.LOC)
        val shape = LocShape.WallDecorStraightNoOffset.id
        val entity = LocEntity(id, shape, LocAngle.South.id)
        val info = LocInfo(LocLayerConstants.of(shape), ENTRANCE_LEVER, entity)
        return BoundLocInfo(info, checkNotNull(ServerCacheManager.getObject(id)))
    }

    private fun ProtectedAccess.peekPublicRoom() {
        val session = manager.sessionsForKey(key).firstOrNull { it.isServerOwned }
        val count = session?.occupants?.size ?: 0
        if (count == 0) {
            mes("The lair is currently empty.")
        } else {
            mes("There ${if (count == 1) "is" else "are"} $count player${if (count == 1) "" else "s"} in the lair.")
        }
    }

    private companion object {
        private val ENTRANCE_LEVER = CoordGrid(3067, 10253, 0)

        private val INSTANCE = InstanceArea.copyRegions(
            regionIds = listOf(9033),
            npcSpawns = listOf(InstanceNpc("npc.king_dragon", RegionLocal(0, 35, 73, 31, 22))),
        )
    }
}
