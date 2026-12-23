package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.region.Region

class EyeRegions @Inject constructor(private val regionRepo: RegionRepository) {
    /**
     * Hands private copies of [templates] to [play] and keeps them from being cleared while the
     * player is not in them yet. Returns `false` if there is no room for them.
     */
    internal suspend fun withCopies(
        access: ProtectedAccess,
        vararg templates: RegionTemplate,
        play: suspend (List<Region>) -> Unit,
    ): Boolean {
        val copies = mutableListOf<Region>()
        try {
            for (template in templates) {
                val copy = regionRepo.add(template)
                if (copy == null) {
                    access.mes("The area is unavailable at the moment. Please try again shortly.")
                    return false
                }
                regionRepo.protect(copy)
                copies += copy
            }
            play(copies)
        } finally {
            copies.forEach(regionRepo::unprotect)
        }
        return true
    }
}
