package org.rsmod.content.skills.sailing

import org.rsmod.events.UnboundEvent
import org.rsmod.game.entity.Player

/** The owner has boarded their boat at a dock, after "You board your boat.". */
public data class BoatBoarded(val player: Player, val boat: Boat) : UnboundEvent

/** The owner has left their boat, for [reason]. The boat is gone from the sea by now. */
public data class BoatLeft(val player: Player, val boat: Boat, val reason: BoatLeftReason) : UnboundEvent {
    val disembarked: Boolean
        get() = reason == BoatLeftReason.Disembarked
}

public enum class BoatLeftReason {
    /** Down the gangplank, or an escape while docked. */
    Disembarked,

    /** A spell, a tablet or a dev jump off the deck. */
    Teleported,

    /** The logout button: the boat is saved to come back with them. */
    LoggedOut,

    /**
     * Any other logout (idle kick, lost connection, server shutdown): the boat is saved, as on
     * [LoggedOut], but nothing else is.
     */
    Disconnected,

    /** An escape at sea, or a capsize. */
    Lost,
}

/**
 * A click on a facility row of the sidepanel that the sails and wind catcher don't use (a
 * trawling net's depth buttons): [comsub] is the clicked button, four a row.
 */
public data class BoatFacilityButton(val player: Player, val boat: Boat, val comsub: Int) : UnboundEvent

/** The crew management interface closed (after its changes were settled on deck). */
public data class CrewManagementClosed(val player: Player) : UnboundEvent
