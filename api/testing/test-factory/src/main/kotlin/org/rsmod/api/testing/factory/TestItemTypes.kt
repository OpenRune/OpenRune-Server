package org.rsmod.api.testing.factory

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType

public fun itemType(gameval: String): ItemServerType =
    checkNotNull(ServerCacheManager.getItem(gameval)) {
        "No item type for `$gameval`."
    }
