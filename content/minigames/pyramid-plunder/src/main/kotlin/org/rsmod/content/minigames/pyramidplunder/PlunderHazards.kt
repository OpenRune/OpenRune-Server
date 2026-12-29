package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.config.constants
import org.rsmod.api.player.hit.processor.StandardPlayerHitProcessor
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

/** What a speartrap or the snake in an urn deals: 1, 2, 2, 2, 3, 3, 3 and 4 from room to room. */
internal val PyramidPlunderRoomRow.hazardDamage: Int
    get() = (number + 4) / 3

/** Hurts on this very tick, with the usual sound. A queued hit would only land on the next one. */
internal fun ProtectedAccess.hurt(damage: Int) {
    takeInstantHit(
        type = HitType.Typeless,
        damage = damage,
        processor = { hit -> with(StandardPlayerHitProcessor) { this@hurt.process(hit) } },
    )
}

/** Knocks the player over to [dest] while they keep facing where they came from. */
internal fun ProtectedAccess.stumbleBack(dest: CoordGrid) {
    val from = coords
    val facing =
        when {
            from.x > dest.x -> constants.em_face_east
            from.x < dest.x -> constants.em_face_west
            from.z > dest.z -> constants.em_face_north
            else -> constants.em_face_south
        }
    anim("seq.human_stumble_back", delay = STUMBLE_START)
    exactMove(from, dest, STUMBLE_START, STUMBLE_END, facing, TeleportType.Exempt)
}

private const val STUMBLE_START = 10
private const val STUMBLE_END = 30
