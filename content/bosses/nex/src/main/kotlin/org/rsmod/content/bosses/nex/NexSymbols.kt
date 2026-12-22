package org.rsmod.content.bosses.nex

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Bounds

internal const val NEX = "npc.nex"
internal const val NEX_SPAWNING = "npc.nex_spawning"
internal const val NEX_SOULSPLIT = "npc.nex_soulsplit"
internal const val NEX_DEFLECT = "npc.nex_deflect"
internal const val NEX_DYING = "npc.nex_dying"
internal const val FUMUS = "npc.nex_smokemage"
internal const val UMBRA = "npc.nex_shadowmage"
internal const val CRUOR = "npc.nex_bloodmage"
internal const val GLACIES = "npc.nex_icemage"
internal const val REAVER = "npc.nex_prison_blood_reaver_boss"

internal const val SPECIAL_IN = "varn.nex_special_in"
internal const val SPECIAL_LANE = "varn.nex_special_lane"
internal const val MELEE_CHAIN = "varn.nex_melee_chain"
internal const val MELEE_LOCK = "varn.nex_melee_lock"
internal const val CURSE_IN = "varn.nex_curse_in"
internal const val CURSE_STEP = "varn.nex_curse_step"

internal const val ATTACK_RATE = 4
internal const val SPECIAL_READY = 5
internal const val PHASE_OPEN_TICKS = 4
internal const val MELEE_LOCK_TICKS = 6
internal const val MELEE_CHAIN_MAX = 3
internal const val CURSE_EVERY = 3
internal const val ATTACK_RANGE = 10
internal const val MAX_DEFENCE_DRAIN = 10
internal const val ZAROS_HEAL = 500
internal const val DEFLECT_PERCENT = 50
internal const val SOULSPLIT_PERCENT = 20

internal val Npc.centreTile: CoordGrid
    get() = coords.translate(size / 2, size / 2)

internal fun faceAngle(from: CoordGrid, to: CoordGrid): Int {
    val radians = atan2(-(to.x - from.x).toDouble(), -(to.z - from.z).toDouble())
    return Math.floorMod((radians / (2 * PI) * 2048).roundToInt(), 2048)
}

internal fun Npc.edgeDistanceTo(target: CoordGrid): Int =
    Bounds(coords.x, coords.z, coords.level, size, size).distanceTo(Bounds(target))
