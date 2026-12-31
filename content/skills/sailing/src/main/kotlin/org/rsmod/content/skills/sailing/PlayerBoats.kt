package org.rsmod.content.skills.sailing

import org.rsmod.game.entity.Player

/** One of a player's boats, as kept in the `sailing_boat_N_*` varbits. */
public data class OwnedBoat(val slot: Int, val type: BoatType, val portId: Int) {
    public val port: SailingPort?
        get() = SailingPorts.byPortId(portId)

    /** Lost at sea or capsized: only a shipwright's recovery brings it back to a port. */
    public val isLost: Boolean
        get() = portId == PlayerBoats.LOST_AT_SEA || portId == PlayerBoats.CAPSIZED

    public val isCapsized: Boolean
        get() = portId == PlayerBoats.CAPSIZED
}

/**
 * A player's boats live in the cache's per-boat varbits, which the client's boat interfaces also
 * read: `sailing_boat_N_owned`, `_type` (the `sailing_boat` row's type id) and `_port` (the port
 * it is moored at, or the port it last docked at while at sea, or one of the special values cache
 * script 8997 reads: 253 lost at sea, 254 capsized). `_bottle_previous_port` is 255 for every
 */
public object PlayerBoats {
    public const val MAX_BOATS: Int = 5
    public const val LOST_AT_SEA: Int = 253
    public const val CAPSIZED: Int = 254
    private const val NO_PREVIOUS_PORT = 255

    public fun all(player: Player): List<OwnedBoat> = (1..MAX_BOATS).mapNotNull { get(player, it) }

    public fun get(player: Player, slot: Int): OwnedBoat? {
        if (player.vars[owned(slot)] == 0) {
            return null
        }
        val type = BoatType.fromTypeId(player.vars[type(slot)]) ?: return null
        return OwnedBoat(slot, type, player.vars[port(slot)])
    }

    public fun freeSlot(player: Player): Int? = (1..MAX_BOATS).firstOrNull { player.vars[owned(it)] == 0 }

    /** How many boats a player may own at a Sailing level: 1, then 2 at 15, 3 at 50, 4 at 78, 5 at 91. */
    public fun allowed(level: Int): Int = BOAT_LEVELS.count { level >= it }

    private val BOAT_LEVELS = intArrayOf(1, 15, 50, 78, 91)

    public fun add(player: Player, slot: Int, type: BoatType, port: SailingPort) {
        player.setVarbit(owned(slot), 1)
        player.setVarbit(type(slot), type.typeId)
        player.setVarbit(port(slot), port.portId)
        player.setVarbit(bottlePreviousPort(slot), NO_PREVIOUS_PORT)
        BoatFacilities.setDefaults(player, slot, type)
        BoatNames.randomise(player, slot)
    }

    /** Destroys the boat in [slot]: every varbit it kept, its facilities and its hold go. */
    public fun remove(player: Player, slot: Int) {
        val type = get(player, slot)?.type
        if (type != null) {
            BoatFacilities.clear(player, slot, type)
        }
        BoatNames.clear(player, slot)
        BoatParts.clear(player, slot)
        CargoHold.inventory(player, slot).let { hold -> hold.indices.forEach { hold[it] = null } }
        player.setVarbit(bottlePreviousPort(slot), 0)
        player.setVarbit(port(slot), 0)
        player.setVarbit(type(slot), 0)
        player.setVarbit(owned(slot), 0)
    }

    /** The boat in [slot] left at sea (an Escape): a shipwright has to recover it. */
    public fun markLost(player: Player, slot: Int) {
        player.setVarbit(port(slot), LOST_AT_SEA)
    }

    /** The boat in [slot] capsized: a shipwright has to recover it. */
    public fun markCapsized(player: Player, slot: Int) {
        player.setVarbit(port(slot), CAPSIZED)
    }

    public fun setPort(player: Player, slot: Int, port: SailingPort) {
        player.setVarbit(port(slot), port.portId)
    }

    public fun at(player: Player, port: SailingPort): List<OwnedBoat> = all(player).filter { it.portId == port.portId }

    private fun owned(slot: Int) = VARBIT_BOAT_OWNED.getValue("$slot")

    private fun type(slot: Int) = VARBIT_BOAT_TYPE.getValue("$slot")

    private fun port(slot: Int) = VARBIT_BOAT_PORT.getValue("$slot")

    private fun bottlePreviousPort(slot: Int) = VARBIT_BOAT_BOTTLE_PREVIOUS_PORT.getValue("$slot")
}

private val VARBIT_BOAT_OWNED: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_owned",
        "2" to "varbit.sailing_boat_2_owned",
        "3" to "varbit.sailing_boat_3_owned",
        "4" to "varbit.sailing_boat_4_owned",
        "5" to "varbit.sailing_boat_5_owned",
    )

private val VARBIT_BOAT_TYPE: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_type",
        "2" to "varbit.sailing_boat_2_type",
        "3" to "varbit.sailing_boat_3_type",
        "4" to "varbit.sailing_boat_4_type",
        "5" to "varbit.sailing_boat_5_type",
    )

private val VARBIT_BOAT_PORT: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_port",
        "2" to "varbit.sailing_boat_2_port",
        "3" to "varbit.sailing_boat_3_port",
        "4" to "varbit.sailing_boat_4_port",
        "5" to "varbit.sailing_boat_5_port",
    )

private val VARBIT_BOAT_BOTTLE_PREVIOUS_PORT: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_bottle_previous_port",
        "2" to "varbit.sailing_boat_2_bottle_previous_port",
        "3" to "varbit.sailing_boat_3_bottle_previous_port",
        "4" to "varbit.sailing_boat_4_bottle_previous_port",
        "5" to "varbit.sailing_boat_5_bottle_previous_port",
    )
