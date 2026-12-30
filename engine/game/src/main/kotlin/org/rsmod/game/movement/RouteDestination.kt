package org.rsmod.game.movement

import java.util.ArrayDeque
import java.util.Deque
import org.rsmod.map.CoordGrid

/**
 * The deque is allocated on the first [add] rather than in the constructor: every npc in the world
 * owns a `RouteDestination`, and most of them never take a step.
 */
public data class RouteDestination(private var waypoints: Deque<CoordGrid>? = null) {
    public val size: Int
        get() = waypoints?.size ?: 0

    private fun waypointsOrCreate(): Deque<CoordGrid> =
        waypoints ?: ArrayDeque<CoordGrid>().also { waypoints = it }

    public fun add(coord: CoordGrid) {
        waypointsOrCreate().add(coord)
    }

    public fun addAll(coords: Iterable<CoordGrid>) {
        waypointsOrCreate().addAll(coords)
    }

    public fun clear() {
        waypoints?.clear()
    }

    public fun peekFirst(): CoordGrid? = waypoints?.peekFirst()

    public fun pollFirst(): CoordGrid? = waypoints?.pollFirst()

    public fun peekLast(): CoordGrid? = waypoints?.peekLast()

    public fun lastOrNull(): CoordGrid? = waypoints?.lastOrNull()

    public fun isEmpty(): Boolean = waypoints?.isEmpty() != false

    public fun isNotEmpty(): Boolean = waypoints?.isNotEmpty() == true

    public fun toList(): List<CoordGrid> = waypoints?.toList() ?: emptyList()

    public operator fun plusAssign(coord: CoordGrid) {
        add(coord)
    }

    public operator fun plusAssign(coords: Iterable<CoordGrid>) {
        addAll(coords)
    }
}
