package org.rsmod.content.bosses.vorkath

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.player.midiSong
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * The ways out of the crater and its music. While Vorkath is up the ice chunks read "Escape", and
 * "Climb-over" while he sleeps.
 */
@Singleton
internal class VorkathCrater
@Inject
constructor(private val instances: InstanceManager, private val locRepo: LocRepository) {
    fun calm(session: InstanceSession, player: Player?) {
        place(session, SOUTH, "loc.ungael_crater_entrance_instance_leave", SOUTH_ANGLE)
        place(session, NORTH, "loc.ungael_crater_exit_instance_leave", NORTH_ANGLE)
        player?.midiSong("midi.the_desolate_isle", fadeOutSpeed = FADE, fadeInDelay = FADE)
    }

    fun fight(session: InstanceSession, player: Player) {
        place(session, SOUTH, "loc.ungael_crater_entrance_instance", SOUTH_ANGLE)
        place(session, NORTH, "loc.ungael_crater_exit_instance", NORTH_ANGLE)
        player.midiSong("midi.zombie_dragon", fadeOutSpeed = FADE, fadeInDelay = FADE)
    }

    fun sessionOf(npc: Npc): InstanceSession? =
        instances.instanceForNpc(npc)?.let(instances::sessionForId)

    private fun place(session: InstanceSession, template: CoordGrid, loc: String, angle: Int) {
        val coords = instances.resolveCoord(session, template) ?: return
        locRepo.add(coords, loc, Int.MAX_VALUE, LocAngle[angle], LocShape.CentrepieceStraight)
    }

    private companion object {
        private val SOUTH = CoordGrid(2272, 4053)
        private val NORTH = CoordGrid(2272, 4077)
        private const val SOUTH_ANGLE = 2
        private const val NORTH_ANGLE = 1
        private const val FADE = 60
    }
}
