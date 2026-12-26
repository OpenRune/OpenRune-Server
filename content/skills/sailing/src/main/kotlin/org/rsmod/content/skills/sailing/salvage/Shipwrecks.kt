package org.rsmod.content.skills.sailing.salvage

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.max
import kotlin.random.Random
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/** One wreck spot at sea: raised (salvageable) or sunk. */
public class Shipwreck internal constructor(public val site: Int, internal val type: WreckType, public val coords: CoordGrid, public val angle: Int) {
    public var raised: Boolean = false
        internal set

    /** Bumped each time it sinks, so a salvage in progress knows its wreck has gone. */
    public var generation: Int = 0
        internal set

    internal var placed: Boolean = false
    internal var loc: LocInfo? = null
    internal var sinksAt: Int? = null
    internal var risesAt: Int? = null
    internal var settlesAt: Int? = null

    public val typeKey: String
        get() = type.key

    /** The wreck's footprint, west-south corner to east-north corner. */
    internal val width: Int
    internal val length: Int

    init {
        val loc = checkNotNull(ServerCacheManager.getObject(type.active.asRSCM(RSCMType.LOC)))
        val turned = angle and 1 == 1
        width = if (turned) loc.length else loc.width
        length = if (turned) loc.width else loc.length
    }

    /** Tiles from [at] to the nearest tile of the wreck (Chebyshev). */
    public fun distanceTo(at: CoordGrid): Int {
        val dx = max(0, max(coords.x - at.x, at.x - (coords.x + width - 1)))
        val dz = max(0, max(coords.z - at.z, at.z - (coords.z + length - 1)))
        return max(dx, dz)
    }
}

/**
 * The shipwrecks at sea. The cache map places every wreck sunk; at each site some are raised, and
 * one that someone salvages sinks again once its type's time is up, while another of the site's
 * sunken wrecks rises a tick later (OSRS Wiki, Shipwreck salvaging). Each sinks and rises with its
 * own loc animations and settles into its idle two ticks after. The site list and timings follow
 * other sunken wreck raises the same one again.
 */
@Singleton
public class Shipwrecks
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val collision: CollisionFlagMap,
) {
    internal var random: Random = Random.Default
    private var tick = 0
    private var started = false

    public var wrecks: List<Shipwreck> = emptyList()
        private set

    /** Raises each site's share of wrecks; a wreck is placed once its zone is loaded. */
    public fun start() {
        if (started) {
            return
        }
        started = true
        wrecks =
            SalvageData.sites.flatMapIndexed { index, site ->
                val type = Salvages.wrecks.getValue(site.type)
                site.spots.map { Shipwreck(index, type, CoordGrid(it.x, it.z, it.level), it.rotation) }
            }
        for ((index, site) in SalvageData.sites.withIndex()) {
            val spots = wrecks.filter { it.site == index }.shuffled(random)
            spots.take(site.active).forEach { it.raised = true }
        }
        placeLoaded()
    }

    public fun tick() {
        if (!started) {
            return
        }
        tick++
        placeLoaded()
        for (wreck in wrecks) {
            val risesAt = wreck.risesAt
            val sinksAt = wreck.sinksAt
            val settlesAt = wreck.settlesAt
            when {
                !wreck.raised && risesAt != null && tick >= risesAt -> {
                    wreck.risesAt = null
                    transition(wreck, raised = true)
                }
                wreck.raised && sinksAt != null && tick >= sinksAt -> sink(wreck)
                settlesAt != null && tick >= settlesAt -> {
                    wreck.settlesAt = null
                    animate(wreck, if (wreck.raised) wreck.type.idle else wreck.type.sunkenIdle)
                }
            }
        }
    }

    /** The raised wreck nearest [at] within [range] tiles, if any. */
    public fun raisedNear(at: CoordGrid, range: Int): Shipwreck? =
        nearest(at, range) { it.raised }

    /** Whether a sunken wreck lies within [range] tiles of [at]. */
    public fun sunkenNear(at: CoordGrid, range: Int): Boolean = nearest(at, range) { !it.raised } != null

    /** The raised wreck whose footprint covers [coords]. */
    public fun raisedAt(coords: CoordGrid): Shipwreck? =
        wrecks.firstOrNull { it.raised && it.coords.level == coords.level && it.distanceTo(coords) == 0 }

    /** The first salvage of a wreck starts its timer: it sinks when its type's time is up. */
    public fun startDespawn(wreck: Shipwreck) {
        if (wreck.sinksAt == null) {
            wreck.sinksAt = tick + wreck.type.despawnTicks
        }
    }

    /** Adds a raised wreck of [typeKey] at [coords], a site of its own (for tests and admin). */
    public fun spawn(typeKey: String, coords: CoordGrid, angle: Int = 0): Shipwreck {
        started = true
        val site = (wrecks.maxOfOrNull { it.site } ?: -1) + 1
        val wreck = Shipwreck(site, Salvages.wrecks.getValue(typeKey), coords, angle)
        wrecks = wrecks + wreck
        raise(wreck)
        return wreck
    }

    /** Raises [wreck] now. */
    public fun raise(wreck: Shipwreck) {
        wreck.raised = true
        wreck.sinksAt = null
        wreck.risesAt = null
        place(wreck)
    }

    /** Sinks [wreck]; a tick later another of its site's sunken wrecks rises. */
    public fun sink(wreck: Shipwreck) {
        wreck.sinksAt = null
        wreck.generation++
        transition(wreck, raised = false)
        val waiting = wrecks.filter { it !== wreck && it.site == wreck.site && !it.raised && it.risesAt == null }
        val next = if (waiting.isEmpty()) wreck else waiting.random(random)
        next.risesAt = tick + RISE_DELAY
    }

    private fun nearest(at: CoordGrid, range: Int, filter: (Shipwreck) -> Boolean): Shipwreck? =
        wrecks
            .filter { filter(it) && it.coords.level == at.level && it.distanceTo(at) <= range }
            .minByOrNull { it.distanceTo(at) }

    private fun transition(wreck: Shipwreck, raised: Boolean) {
        wreck.raised = raised
        place(wreck)
        animate(wreck, if (raised) wreck.type.rise else wreck.type.sink)
        wreck.settlesAt = tick + SETTLE_DELAY
    }

    private fun placeLoaded() {
        for (wreck in wrecks) {
            if (wreck.raised && !wreck.placed && loaded(wreck.coords)) {
                place(wreck)
            }
        }
    }

    private fun loaded(coords: CoordGrid): Boolean = collision.isZoneAllocated(coords.x, coords.z, coords.level)

    private fun place(wreck: Shipwreck) {
        if (!loaded(wreck.coords)) {
            wreck.placed = false
            return
        }
        val loc = if (wreck.raised) wreck.type.active else wreck.type.sunken
        wreck.loc = locRepo.add(wreck.coords, loc, Int.MAX_VALUE, angleOf(wreck), LocShape.CentrepieceStraight)
        wreck.placed = wreck.raised
    }

    private fun animate(wreck: Shipwreck, seq: String) {
        val loc = wreck.loc ?: return
        worldRepo.locAnim(loc, seq)
    }

    private fun angleOf(wreck: Shipwreck): LocAngle = LocAngle.entries.first { it.id == wreck.angle }

    private companion object {
        /** Ticks from a wreck's sinking until another rises. */
        const val RISE_DELAY = 1

        /** Ticks from a sinking or rising animation until the wreck's idle one. */
        const val SETTLE_DELAY = 2
    }
}
