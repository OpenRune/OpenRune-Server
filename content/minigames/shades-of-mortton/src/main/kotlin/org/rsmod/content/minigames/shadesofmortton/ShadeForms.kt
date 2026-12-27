package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.queue.WorldQueueList

/** Shades drift about as shadows on the ground and only stand up to fight. */
class ShadeForms
@Inject
constructor(private val world: WorldRepository, private val worldQueues: WorldQueueList) {
    val forms: List<Pair<NpcServerType, NpcServerType>> =
        FORMS.map { (shadow, shade) -> npc(shadow) to npc(shade) }

    private val shadeOfShadow = forms.associate { (shadow, shade) -> shadow.id to shade }
    private val shadeIds = forms.map { (_, shade) -> shade.id }.toSet()

    fun isShadow(npc: Npc): Boolean = npc.visType.id in shadeOfShadow

    fun isShade(npc: Npc): Boolean = npc.visType.id in shadeIds

    /** The shade is held from the next tick on, or the hit that woke it would be put off as well. */
    fun rise(npc: Npc) {
        val shade = shadeOfShadow[npc.visType.id] ?: return
        npc.transmog(shade, Int.MAX_VALUE)
        npc.anim("seq.shade_rise")
        world.soundArea(npc.coords, "synth.shade_appear", radius = RISE_SOUND_RADIUS)
        npc.abortRoute()
        worldQueues.add(1) { npc.delay(RISE_TICKS) }
        worldQueues.add(RISE_TICKS) {
            if (npc.isSlotAssigned && npc.hitpoints > 0 && isShade(npc)) {
                npc.resetAnim()
            }
        }
    }

    fun sink(npc: Npc) {
        if (npc.type.id in shadeOfShadow) {
            npc.resetTransmog()
            npc.resetAnim()
        }
    }

    private fun npc(symbol: String): NpcServerType =
        checkNotNull(ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)))

    companion object {
        const val RISE_TICKS = 2

        private const val RISE_SOUND_RADIUS = 10

        // UNVERIFIED: only loar shades were recorded, the catacomb shades are assumed to match.
        private val FORMS =
            listOf(
                "npc.shadeshadow_level1" to "npc.shade_level1",
                "npc.shadeshadow_level2" to "npc.shade_level2",
                "npc.shadeshadow_level3" to "npc.shade_level3",
                "npc.shadeshadow_level4" to "npc.shade_level4",
                "npc.shadeshadow_level5" to "npc.shade_level5",
                "npc.shadeshadow_level6" to "npc.shade_level6",
            )
    }
}
