package org.rsmod.api.player.hook

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo

public interface AnvilOpHook {
    public fun claims(player: Player, anvil: BoundLocInfo): Boolean

    public suspend fun ProtectedAccess.use(anvil: BoundLocInfo)
}
