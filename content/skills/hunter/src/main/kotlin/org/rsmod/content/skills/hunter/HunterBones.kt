package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Player

class HunterBones
@Inject
constructor(private val hooks: Set<@JvmSuppressWildcards NpcDeathDropHook>, private val objRepo: ObjRepository) {
    fun crush(player: Player, obj: String): Boolean {
        if (obj != BONES) return false
        val type = checkNotNull(ServerCacheManager.getItem(BONES))
        val context = NpcDeathDropContext(player, type, player.coords, 0, objRepo)
        return hooks.any { it.tryConsume(context) }
    }

    internal companion object {
        const val BONES = "obj.bones"
    }
}
