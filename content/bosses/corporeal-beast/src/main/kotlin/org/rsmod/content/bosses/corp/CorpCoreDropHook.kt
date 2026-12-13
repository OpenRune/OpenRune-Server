package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook

/**
 * A dark energy core killed while mid-jump drops no ashes and is gone for the rest of the fight.
 * The corpse removal runs before the drop spawn, so the core records its death tile for this hook.
 */
@Singleton
class CorpCoreDropHook @Inject constructor(private val core: DarkCore) : NpcDeathDropHook {
    override fun tryConsume(context: NpcDeathDropContext): Boolean {
        if (!context.dropType.isType("obj.ashes")) return false
        return core.consumeMidairAshes(context.dropCoords)
    }
}
