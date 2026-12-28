package org.rsmod.server.logging

import org.slf4j.Marker
import org.slf4j.MarkerFactory

object LogMarkers {
    /** Prints the record's message in red whatever its level; for boot timings worth staring at. */
    @JvmField val SLOW: Marker = MarkerFactory.getMarker("SLOW")
}
