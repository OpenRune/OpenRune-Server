package org.rsmod.content.raids.tob.raid

import jakarta.inject.Singleton

/** Builds each room's fight; a room without a boss yet is walked straight through. */
@Singleton
class TobEncounters {
    private val factories = HashMap<TobRoom, (TobRaid, TobRaids) -> TobFight>()

    fun register(room: TobRoom, factory: (TobRaid, TobRaids) -> TobFight) {
        factories[room] = factory
    }

    fun create(raid: TobRaid, room: TobRoom, raids: TobRaids): TobFight =
        factories[room]?.invoke(raid, raids) ?: TobEmptyFight(raid, room, raids)
}
