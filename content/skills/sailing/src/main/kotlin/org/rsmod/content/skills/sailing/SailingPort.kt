package org.rsmod.content.skills.sailing

import org.rsmod.map.CoordGrid

/** A boat's position in the root world: fine units (128 a tile) and an angle out of 2048. */
public data class BoatPlacement(val fineX: Int, val fineZ: Int, val level: Int, val angle: Int)

public data class SailingPort(
    /** Our key, the port's name as the cache's gangplank and buoy types spell it. */
    val id: String,
    /** The value kept in `sailing_boat_N_port`. */
    val portId: Int,
    val name: String,
    /** The port's name inside a sentence, such as "the Isle of Souls". */
    val theName: String,
    /** The Sailing level needed to dock or disembark here. */
    val level: Int,
    /** A mooring point (an island's) rather than a port's gangplank. */
    val mooringPoint: Boolean,
    val gangplankLoc: String,
    val buoyLoc: String,
    /** The port's shipwright, where it has one. */
    val shipwright: String?,
    val buoy: CoordGrid,
    val gangplank: CoordGrid,
    /** Where a player steps ashore. */
    val landing: CoordGrid,
    val raftMooring: BoatPlacement,
    val skiffMooring: BoatPlacement,
    val sloopMooring: BoatPlacement,
) {
    public fun mooring(type: BoatType): BoatPlacement =
        when (type) {
            BoatType.Raft -> raftMooring
            BoatType.Skiff -> skiffMooring
            BoatType.Sloop -> sloopMooring
        }
}
