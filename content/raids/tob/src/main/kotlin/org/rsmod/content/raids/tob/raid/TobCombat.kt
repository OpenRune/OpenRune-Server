package org.rsmod.content.raids.tob.raid

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import kotlin.math.abs
import kotlin.math.max
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

private val Player.protectFromMagic by intVarBit("varbit.prayer_protectfrommagic")
private val Player.protectFromMissiles by intVarBit("varbit.prayer_protectfrommissiles")
private val Player.protectFromMelee by intVarBit("varbit.prayer_protectfrommelee")

/** A captured projectile: launch cycle, flight time plus cycles per tile (clamped), heights, arc and offset. */
data class TobProjectile(
    val delay: Int,
    val perTile: Int,
    val startHeight: Int,
    val endHeight: Int,
    val angle: Int,
    val progress: Int,
    val duration: Int = 0,
    val minDuration: Int = 0,
    val maxDuration: Int = Int.MAX_VALUE,
) {
    fun landingCycles(from: CoordGrid, to: CoordGrid): Int =
        delay + (duration + perTile * distance(from, to)).coerceIn(minDuration, maxDuration)

    fun landingTicks(from: CoordGrid, to: CoordGrid): Int = (landingCycles(from, to) + CYCLES - 1) / CYCLES

    fun send(
        world: WorldRepository,
        spotanim: String,
        from: CoordGrid,
        to: CoordGrid,
        homing: Player? = null,
    ): Int {
        val end = landingCycles(from, to)
        world.projAnim(
            ProjAnim(
                spotanim = spotanim.asRSCM(RSCMType.SPOTANIM),
                startHeight = startHeight,
                endHeight = endHeight,
                startTime = delay,
                endTime = end,
                angle = angle,
                progress = progress,
                sourceIndex = 0,
                targetIndex = homing?.let { -(it.slotId + 1) } ?: 0,
                startCoord = from,
                endCoord = to,
            )
        )
        return (end + CYCLES - 1) / CYCLES
    }

    companion object {
        const val CYCLES = 30
    }
}

fun distance(from: CoordGrid, to: CoordGrid): Int = max(abs(from.x - to.x), abs(from.z - to.z))

/** Tiles between two footprints, 0 when they touch or overlap. */
fun gap(a: PathingEntity, b: PathingEntity): Int = gap(a.coords, a.size, b.coords, b.size)

fun gap(a: CoordGrid, aSize: Int, b: CoordGrid, bSize: Int): Int {
    val dx = maxOf(0, b.x - (a.x + aSize - 1), a.x - (b.x + bSize - 1))
    val dz = maxOf(0, b.z - (a.z + aSize - 1), a.z - (b.z + bSize - 1))
    return max(dx, dz)
}

fun Player.isProtected(type: HitType): Boolean =
    when (type) {
        HitType.Magic -> protectFromMagic == 1
        HitType.Ranged -> protectFromMissiles == 1
        HitType.Melee -> protectFromMelee == 1
        HitType.Typeless -> false
    }

/**
 * A styled hit from a room's attack outside the npc's own swing: rolled up to [maxHit], cut to
 * [prayerMultiplier] by the matching protection prayer. Returns the damage queued.
 */
fun Player.strike(
    npc: Npc,
    type: HitType,
    maxHit: Double,
    delay: Int,
    roll: (Int) -> Int,
    prayerMultiplier: Double = 0.0,
    landed: Boolean = true,
): Int {
    var damage = if (landed) roll(maxOf(0, maxHit.toInt())) else 0
    if (isProtected(type)) damage = (damage * prayerMultiplier).toInt()
    queueHit(npc, maxOf(1, delay), type, damage, NoopPlayerHitModifier)
    return damage
}

/** Whether [npc]'s attack in [type] would land on [target], by the usual npc accuracy roll. */
fun BossDeps.rollAccuracy(npc: Npc, target: Player, type: HitType): Boolean =
    when (type) {
        HitType.Melee -> accuracy.rollMeleeAccuracy(npc, target, null, random)
        HitType.Ranged -> accuracy.rollRangedAccuracy(npc, target, random)
        HitType.Magic -> accuracy.rollMagicAccuracy(npc, target, random)
        HitType.Typeless -> true
    }

fun Player.typeless(amount: Int, delay: Int = 1) {
    if (amount <= 0) return
    queueHit(delay = delay, type = HitType.Typeless, damage = amount, modifier = NoopPlayerHitModifier)
}

/** Keeps a room-driven npc out of the engine's own combat without cutting its scripted walk. */
fun Npc.scripted() {
    if (mode != NpcMode.None) noneMode()
}

fun Npc.heal(amount: Int) {
    if (amount <= 0 || hitpoints <= 0) return
    hitpoints = minOf(baseHitpointsLvl, hitpoints + amount)
}

fun CollisionFlagMap.floorFree(tile: CoordGrid): Boolean =
    this[tile.x, tile.z, tile.level] and (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) == 0

fun WorldRepository.spotanimAt(spotanim: String, tile: CoordGrid, delay: Int = 0) {
    spotanimMap(SpotanimType(spotanim.asRSCM(RSCMType.SPOTANIM)), tile, delay = delay)
}
