package org.rsmod.content.other.pets

import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Npc

/** Lets content outside this module own pets that walk around without following anyone. */
@Singleton
class RoamingPets {
    private val keepers = ArrayList<ProtectedAccess.(Npc) -> Boolean>()

    /** [pickUp] returns false for every npc that it does not keep for the player. */
    fun register(pickUp: ProtectedAccess.(Npc) -> Boolean) {
        keepers += pickUp
    }

    fun pickUp(access: ProtectedAccess, npc: Npc): Boolean = keepers.any { it(access, npc) }
}
