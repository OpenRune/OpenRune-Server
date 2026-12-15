package org.rsmod.content.skills.firemaking

import dev.openrune.map.MapSingletons.collision
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.firemakingLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.obj.isSuccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpObj4
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.FiremakingColoredLogsRow
import org.rsmod.api.table.FiremakingLogsRow
import org.rsmod.game.MapClock
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.game.map.collision.firstStepDestination
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

public class BurnLogEvents @Inject constructor(
    private val objRepo: ObjRepository,
    private val objRegistry: ObjRegistry,
    private val locRepo: LocRepository,
    private val worldClock: MapClock,
    private val xpMods: XpModifiers,
) : PluginScript() {

    private val walkDirections = listOf(
        Direction.West,
        Direction.East,
        Direction.South,
        Direction.North,
    )

    private val coloredLogs = FiremakingColoredLogsRow.all().map { it.logItem.internalName }.toSet()

    private val coloredFire: Map<String, String> = FiremakingColoredLogsRow.all()
        .associate { it.logItem.internalName to it.fireObject.internalName }

    override fun ScriptContext.startup() {
        FiremakingLogsRow.all().forEach { log ->
            onOpHeldU("obj.tinderbox", log.input) {
                startBurn(log, method = BurnMethod.Tinderbox, logSlot = it.secondSlot)
            }
            onOpHeldU(log.input) {
                val barbarianAnim = it.second.paramOrNull(params.barbarian_firemaking_anim)
                    ?: return@onOpHeldU
                val animName = RSCM.getReverseMapping(RSCMType.SEQ, barbarianAnim.id)
                if (animName.isBlank()) {
                    return@onOpHeldU
                }
                startBurn(log, method = BurnMethod.Bow, burnAnim = animName, logSlot = it.firstSlot)
            }
            onOpObj4(log.input) { startBurn(log, it.obj, BurnMethod.Tinderbox) }
        }

        onPlayerQueueWithArgs("queue.firemaking_light") { processBurnTick(it.args) }
    }

    private fun ProtectedAccess.startBurn(
        log: FiremakingLogsRow,
        groundObj: Obj? = null,
        method: BurnMethod,
        burnAnim: String = "seq.human_createfire",
        logSlot: Int? = null,
    ) {
        if (!canBurn(log, groundObj, method)) {
            resetAnim()
            return
        }

        val obj = groundObj ?: dropLog(log, checkNotNull(logSlot)) ?: return

        stopAction()
        anim(burnAnim)
        player.spam(
            when (method) {
                BurnMethod.Tinderbox -> "You attempt to light the logs."
                // UNVERIFIED: bow attempt message type (guess)
                BurnMethod.Bow -> "You attempt to light the logs with your bow."
            },
        )

        val cycles = player.skillCycles("stat.firemaking", 4)
        // Ground ops run after this tick's queue pass; held ops run before it.
        // UNVERIFIED: first-roll offset matches inventory lights for ground logs (guess)
        val delay = if (groundObj == null) cycles else (cycles - 1).coerceAtLeast(1)
        weakQueue("queue.firemaking_light", delay, BurnTask(log, obj, method, coords))
    }

    private fun ProtectedAccess.dropLog(log: FiremakingLogsRow, slot: Int): Obj? {
        val name = log.input.internalName
        val removal = invDel(inv, name, slot = slot, autoCommit = false, ignoreVirtualStorage = true)
        if (!removal.success) {
            return null
        }
        val obj = Obj.fromOwner(player, coords, name, 1)
        if (!objRepo.add(obj, duration = 300)) {
            return null
        }
        removal.commitAll()
        return obj
    }

    private fun ProtectedAccess.canBurn(
        log: FiremakingLogsRow,
        obj: Obj?,
        method: BurnMethod,
    ): Boolean {
        if (obj != null && objRegistry.findAll(obj.coords).none { it === obj && it.isVisibleTo(player) }) {
            return false
        }

        if (method == BurnMethod.Tinderbox && !inv.contains("obj.tinderbox")) {
            player.mes("You do not have any fire source to light this.")
            return false
        }

        val reqLevel = when (method) {
            BurnMethod.Tinderbox -> log.statReq.first().t1
            BurnMethod.Bow -> (log.statReq.first().t1 + 20).coerceAtMost(99)
        }
        if (player.firemakingLvl < reqLevel) {
            player.mes("You need a Firemaking level of $reqLevel to burn ${log.input.name} this way.")
            return false
        }

        val fireTile = obj?.coords ?: coords
        if (tileHasCentrepieceLoc(fireTile)) {
            player.mes("You can't light a fire here.")
            return false
        }

        return true
    }

    private fun tileHasCentrepieceLoc(tile: CoordGrid): Boolean =
        locRepo.findExact(tile, LocShape.CentrepieceStraight) != null ||
            locRepo.findExact(tile, LocShape.CentrepieceDiagonal) != null

    @OptIn(InternalApi::class)
    private fun ProtectedAccess.processBurnTick(task: BurnTask) {
        val finishTile = task.finishTile
        if (player.hitpoints == 0 || player.pendingLogout || player.isPendingLogout() ||
            coords != (finishTile ?: task.startTile) || !canBurn(task.log, task.obj, task.method)
        ) {
            if (finishTile == null) {
                resetAnim()
            }
            return
        }
        if (finishTile != null) {
            completeBurn(task)
            return
        }

        val success = coloredLogs.contains(task.log.input.internalName) ||
            player.skillSuccess(
                "stat.firemaking",
                64,
                512,
                player.firemakingLvl,
                task.log.input.internalName,
            )

        if (!success) {
            // A weak queue added here counts the current tick.
            weakQueue("queue.firemaking_light", player.skillCycles("stat.firemaking", 4) + 1, task)
            return
        }

        resetAnim()
        val step = if (coords == task.obj.coords && !player.bound && !player.isFrozen) {
            collision.firstStepDestination(coords, walkDirections)
        } else {
            null
        }
        step?.let(::walk)
        task.finishTile = step ?: coords
        // The next log click must not cancel an ignition after its step.
        queue("queue.firemaking_light", 1, task)
    }

    private fun ProtectedAccess.completeBurn(task: BurnTask) {
        if (!objRegistry.del(task.obj).isSuccess()) {
            return
        }

        val fireCoords = task.obj.coords
        val fireId = coloredFire[task.log.input.internalName] ?: "loc.fire"

        locRepo.add(
            fireCoords,
            fireId,
            (100..200).random(),
            LocAngle.North,
            LocShape.CentrepieceStraight,
            onDespawn = {
                val ashes = Obj.fromServer(worldClock, fireCoords, "obj.ashes", 1)
                objRegistry.add(ashes)
            },
        )

        player.spam("The fire catches and the logs begin to burn.")
        faceSquare(fireCoords)
        soundSynth("synth.fire_lit")

        val xpModifier = xpMods.get(player, "stat.firemaking")
        val xp = task.log.xp * task.method.xpMultiplier(task.log.input.internalName) * xpModifier
        statAdvance("stat.firemaking", xp)
        val context =
            SkillingActionContext.Firemaking(
                log = task.log.input.internalName,
                experienceGranted = xp,
                usedBow = task.method == BurnMethod.Bow,
            )
        publish(SkillingActionCompleteEvent(player, context))
    }

    private class BurnTask(
        val log: FiremakingLogsRow,
        val obj: Obj,
        val method: BurnMethod,
        val startTile: CoordGrid,
        var finishTile: CoordGrid? = null,
    )

    enum class BurnMethod {
        Tinderbox,
        Bow,
        ;

        fun xpMultiplier(logInternalName: String): Double {
            if (this != Bow) {
                return 1.0
            }
            return when (logInternalName) {
                "obj.camphor_logs" -> 1.361
                "obj.ironwood_logs" -> 1.451
                "obj.rosewood_logs" -> 1.567
                else -> 1.0
            }
        }
    }
}
