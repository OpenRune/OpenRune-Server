package org.rsmod.api.player.hook

import dev.openrune.types.ObjectServerType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.loc.BoundLocInfo

/**
 * Content hook for shared door/gate scripts. [beforeOpen] may show feedback and return `false` to
 * cancel the open; [afterOpen] runs after the shared script has swapped the loc state.
 */
public interface DoorGateHook {
    public suspend fun beforeOpen(
        access: ProtectedAccess,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ): Boolean = true

    public suspend fun afterOpen(
        access: ProtectedAccess,
        loc: BoundLocInfo,
        type: ObjectServerType,
    ): Unit = Unit
}
