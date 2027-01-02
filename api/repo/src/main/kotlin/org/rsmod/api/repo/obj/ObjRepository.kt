package org.rsmod.api.repo.obj

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import java.util.concurrent.ConcurrentLinkedQueue
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.obj.ObjRegistryResult
import org.rsmod.api.registry.obj.isSuccess
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjScope
import org.rsmod.game.type.getObj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

public class ObjRepository
@Inject
constructor(private val mapClock: MapClock, private val registry: ObjRegistry) {
    private val addDurations = ArrayDeque<ObjAddDuration>()
    private val delDurations = ArrayDeque<ObjDelDuration>()
    private val addDelayed = ConcurrentLinkedQueue<ObjAddDelayed>()

    public fun add(obj: Obj, duration: Int, reveal: Int? = null): Boolean {
        val register = register(obj, duration, reveal)
        return register.isSuccess()
    }

    private fun register(obj: Obj, duration: Int, revealDelay: Int?): ObjRegistryResult.Add {
        require(obj.count > 0) { "Obj must have a `count` higher than 0: $obj" }
        val reveal = revealDelay ?: obj.defaultReveal()
        obj.setTimers(mapClock.cycle, mapClock + reveal, mapClock + duration)
        val register = registry.add(obj)
        when (register) {
            is ObjRegistryResult.Add.Merge -> updateDurations(register.merged, duration, reveal)
            is ObjRegistryResult.Add.Split -> addDurations(register.split, duration, reveal)
            is ObjRegistryResult.Add.Stack -> addDuration(obj, duration, reveal)
            is ObjRegistryResult.Add.BulkNonStackableLimitExceeded -> return register
            is ObjRegistryResult.Add.InvalidDummyitem -> {
                throw IllegalStateException("Dummyitem cannot be added to registry: $obj")
            }
        }
        GroundObjTracker.spawned(obj)
        return register
    }

    public fun add(
        type: ItemServerType,
        coords: CoordGrid,
        duration: Int,
        receiver: Player? = null,
        count: Int = 1,
        reveal: Int? = null,
    ): Obj {
        return add(RSCM.getReverseMapping(RSCMType.OBJ, type.id), coords, duration, receiver, count, reveal)
    }

    public fun add(
        type: String,
        coords: CoordGrid,
        duration: Int,
        receiver: Player? = null,
        count: Int = 1,
        reveal: Int? = null,
    ): Obj {
        val obj =
            if (receiver != null) {
                Obj.fromOwner(receiver, coords, type, count)
            } else {
                Obj.fromServer(mapClock, coords, type, count)
            }
        register(obj, duration, reveal)
        return obj
    }

    public fun add(
        invObj: InvObj,
        coords: CoordGrid,
        duration: Int,
        receiver: Player? = null,
        reveal: Int? = null,
    ): Obj {
        val obj =
            if (receiver != null) {
                Obj.fromOwner(receiver, coords, invObj)
            } else {
                Obj.fromServer(mapClock, coords, invObj)
            }
        register(obj, duration, reveal)
        return obj
    }

    public fun del(
        obj: Obj,
        duration: Int = obj.respawnRate(),
        actorCharacterId: Int? = null,
    ): Boolean {
        val deleted = registry.del(obj)
        if (!deleted.isSuccess()) {
            return false
        }
        GroundObjTracker.removed(obj, "GROUND_PICKUP", actorCharacterId)
        if (obj.canRespawn() && duration != Int.MAX_VALUE) {
            val respawnCycle = mapClock + duration
            val objDuration = ObjDelDuration(obj, respawnCycle)
            delDurations.add(objDuration)
        }
        return true
    }

    private fun Obj.defaultReveal(): Int =
        if (isPrivate && !getObj(this).tradeable) Obj.NO_TIMER else DEFAULT_REVEAL_DELAY

    private fun Obj.respawnRate(): Int = (getObj(this).respawnRate - 1).coerceAtLeast(0)

    private fun Obj.canRespawn(): Boolean = scope == ObjScope.Perm

    public fun addDelayed(obj: Obj, spawnDelay: Int, duration: Int) {
        val spawnCycle = mapClock + spawnDelay
        val objDuration = ObjAddDelayed(obj, spawnCycle, duration = duration)
        addDelayed.add(objDuration)
    }

    public fun findAll(zone: ZoneKey): Sequence<Obj> = registry.findAll(zone)

    public fun findAll(coords: CoordGrid): Sequence<Obj> = registry.findAll(coords)

    public fun containsOwned(type: String, player: Player): Boolean {
        val ownerId = player.observerUUID ?: return false
        return registry.containsOwned(type.asRSCM(RSCMType.OBJ), ownerId)
    }

    private fun addDurations(objs: Iterable<Obj>, duration: Int, reveal: Int) {
        for (obj in objs) {
            addDuration(obj, duration, reveal)
        }
    }

    private fun addDuration(obj: Obj, duration: Int, reveal: Int) {
        if (duration == Int.MAX_VALUE) {
            return
        }
        val deleteCycle = mapClock + duration
        val revealCycle = mapClock + reveal
        val objDuration = ObjAddDuration(obj, deleteCycle, revealCycle)
        addDurations.add(objDuration)
    }

    private fun updateDurations(obj: Obj, newDuration: Int, newReveal: Int) {
        if (newDuration == Int.MAX_VALUE) {
            return
        }
        val oldDuration = addDurations.firstOrNull { it.obj === obj } ?: return
        oldDuration.triggerCycle = maxOf(oldDuration.triggerCycle, mapClock + newDuration)
        oldDuration.revealCycle = mapClock + newReveal
        obj.setTimers(mapClock.cycle, oldDuration.revealCycle, oldDuration.triggerCycle)
    }

    internal fun processDurations() {
        if (delDurations.isNotEmpty()) {
            processDelDurations()
        }
        if (addDurations.isNotEmpty()) {
            processAddDurations()
        }
    }

    private fun processDelDurations() {
        val iterator = delDurations.iterator()
        while (iterator.hasNext()) {
            val duration = iterator.next()
            if (!duration.shouldTrigger()) {
                continue
            }
            val result = registry.add(duration.obj)
            check(result.isSuccess()) { "Failed to respawn obj: $duration" }
            GroundObjTracker.spawned(duration.obj)
            iterator.remove()
        }
    }

    private fun processAddDurations() {
        val iterator = addDurations.iterator()
        while (iterator.hasNext()) {
            val duration = iterator.next()
            if (mapClock.cycle == duration.revealCycle) {
                registry.reveal(duration.obj, mapClock.cycle)
            }
            if (duration.shouldTrigger()) {
                registry.del(duration.obj)
                GroundObjTracker.removed(duration.obj, "DESPAWNED")
                iterator.remove()
            }
        }
    }

    internal fun processDelayedAdd(): Int {
        if (addDelayed.isEmpty()) {
            return 0
        }
        return processAddDelayed(DELAYED_ADDS_PER_CYCLE)
    }

    /**
     * Drains all due delayed obj spawns without the per-cycle cap.
     *
     * Used during boot after plugin scripts are loaded so map objs exist before login opens.
     * Runtime [addDelayed] calls continue to use the paced [processDelayedAdd] path.
     */
    internal fun flushDelayedAdds(): Int {
        if (addDelayed.isEmpty()) {
            return 0
        }
        return processAddDelayed(limit = Int.MAX_VALUE)
    }

    private fun processAddDelayed(limit: Int): Int {
        var added = 0
        val iterator = addDelayed.iterator()
        while (iterator.hasNext() && added < limit) {
            val duration = iterator.next()
            if (duration.shouldTrigger()) {
                add(duration.obj, duration = duration.duration)
                iterator.remove()
                added++
            }
        }
        return added
    }

    private fun ObjCycleDuration.shouldTrigger(): Boolean = mapClock >= triggerCycle

    private sealed class ObjCycleDuration(val obj: Obj, var triggerCycle: Int)

    private class ObjAddDuration(obj: Obj, triggerCycle: Int, var revealCycle: Int) :
        ObjCycleDuration(obj, triggerCycle)

    private class ObjDelDuration(obj: Obj, triggerCycle: Int) : ObjCycleDuration(obj, triggerCycle)

    private class ObjAddDelayed(obj: Obj, triggerCycle: Int, val duration: Int) :
        ObjCycleDuration(obj, triggerCycle)

    public companion object {
        public const val DEFAULT_REVEAL_DELAY: Int = 100

        /** Cap for runtime delayed drains; boot flush uses an uncapped path. */
        private const val DELAYED_ADDS_PER_CYCLE: Int = 2_500
    }
}
