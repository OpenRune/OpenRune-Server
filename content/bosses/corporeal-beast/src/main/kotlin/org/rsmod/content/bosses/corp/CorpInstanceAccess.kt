package org.rsmod.content.bosses.corp

import org.rsmod.api.instances.InstanceAccess

internal object CorpInstanceAccess {
    const val IRONMAN_JOIN_REFUSED = "Ironmen cannot enter another player's instance."
    const val IRONMAN_OWNED_REFUSED = "You cannot enter an Ironman's instance."

    fun creationAccess(isIronman: Boolean, requested: InstanceAccess): InstanceAccess =
        if (isIronman) InstanceAccess.Private else requested

    fun enforcedAccess(ownerIronman: Boolean, access: InstanceAccess): InstanceAccess =
        if (ownerIronman) InstanceAccess.Private else access

    fun isIronmanOwned(recorded: Boolean?, onlineOwnerIronman: Boolean?): Boolean =
        recorded == true || onlineOwnerIronman == true

    fun joinRefusal(isOwner: Boolean, playerIronman: Boolean, ownerIronman: Boolean): String? =
        when {
            isOwner -> null
            playerIronman -> IRONMAN_JOIN_REFUSED
            ownerIronman -> IRONMAN_OWNED_REFUSED
            else -> null
        }
}
