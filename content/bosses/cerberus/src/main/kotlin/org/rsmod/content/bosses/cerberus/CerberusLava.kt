package org.rsmod.content.bosses.cerberus

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.combat.commons.DragonfireProtection
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.map.CoordGrid

@Singleton
class CerberusLava @Inject constructor(private val deps: BossDeps) {

    fun spit(boss: Npc, target: Player) {
        val centre = boss.cerberusCentre
        boss.anim("seq.cerberus_special_attack_spray")
        boss.say("Grrrrrrrrr")
        deps.worldRepo.soundArea(centre, "synth.grim_wolf_growl", radius = GROWL_RADIUS)

        val aim = target.coords
        throwPool(boss, CerberusHead.Right.tile(centre, aim), aim)
        scatter(boss, aim, NEAR_POOL)?.let { throwPool(boss, CerberusHead.Front.tile(centre, aim), it) }
        scatter(boss, aim, FAR_POOL)?.let { throwPool(boss, CerberusHead.Left.tile(centre, aim), it) }
    }

    private fun scatter(boss: Npc, around: CoordGrid, distance: IntRange): CoordGrid? {
        val reach = distance.last
        repeat(SCATTER_ATTEMPTS) {
            val tile =
                around.translate(
                    deps.random.of(reach * 2 + 1) - reach,
                    deps.random.of(reach * 2 + 1) - reach,
                )
            val open =
                tile.chebyshevDistance(around) in distance &&
                    CerberusRoom.inChamber(boss.spawnCoords, tile) &&
                    deps.collision.isZoneValid(tile) &&
                    !deps.collision.isWalkBlocked(tile)
            if (open) return tile
        }
        return null
    }

    private fun throwPool(boss: Npc, from: CoordGrid, tile: CoordGrid) {
        val flightTicks = boss.distanceTo(tile)
        val end = flightTicks * CLIENT_CYCLES_PER_TICK
        deps.bossProjectile(
            spotanim = FLAME.asRSCM(RSCMType.SPOTANIM),
            src = from,
            target = tile,
            startHeight = 32,
            endHeight = 0,
            delay = FLIGHT_DELAY,
            travel = end - FLIGHT_DELAY,
            curve = 100,
        )
        showLiquid(tile, delay = end)
        if (flightTicks == 0) {
            land(boss, tile)
        } else {
            deps.worldQueues.add(flightTicks) { land(boss, tile) }
        }
    }

    private fun land(boss: Npc, tile: CoordGrid) {
        if (boss.isGone()) {
            burnOut(tile)
            return
        }
        showLiquid(tile)
        for (player in playersNear(tile)) player.burn(LANDING_DAMAGE)

        deps.repeatTick(
            ticks = BURN_OUT_TICK,
            onTick = { remaining ->
                val age = BURN_OUT_TICK - remaining + 1
                val steps = age in BURN_TICKS
                val over = age == BURN_OUT_TICK || (steps && boss.isGone())
                when {
                    over -> burnOut(tile)
                    steps -> burn(tile)
                }
                !over
            },
        )
    }

    private fun burn(tile: CoordGrid) {
        showLiquid(tile)
        for (player in playersNear(tile)) {
            player.burn(if (player.coords == tile) player.poolDamage() else SPLASH_DAMAGE)
        }
    }

    private fun Player.poolDamage(): Int =
        when {
            DragonfireProtection.hasSuperAntifire(this) -> POOL_DAMAGE_SUPER_ANTIFIRE
            DragonfireProtection.hasAntifireShield(this) -> POOL_DAMAGE_PROTECTED
            DragonfireProtection.hasAntifire(this) &&
                DragonfireProtection.isProtectingFromMagic(this) -> POOL_DAMAGE_PROTECTED
            else -> POOL_DAMAGE
        }

    private fun Player.burn(damage: Int) {
        queueHit(1, HitType.Typeless, damage, NoopPlayerHitModifier)
    }

    private fun playersNear(tile: CoordGrid): List<Player> =
        deps.playerList.filter {
            it.coords.level == tile.level && it.coords.chebyshevDistance(tile) <= 1 && it.isValidTarget()
        }

    private fun showLiquid(tile: CoordGrid, delay: Int = 0) {
        val liquid = SpotanimType("spotanim.fire_liquid".asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(liquid, tile, delay = delay)
    }

    private fun burnOut(tile: CoordGrid) {
        deps.worldRepo.spotanimMap(SpotanimType(FLAME.asRSCM(RSCMType.SPOTANIM)), tile)
    }

    private companion object {
        private const val FLAME = "spotanim.cerberus_special_attack_flame"
        private const val GROWL_RADIUS = 8
        private const val CLIENT_CYCLES_PER_TICK = 30
        private const val FLIGHT_DELAY = 20

        // UNVERIFIED: how far from the target the two random pools can land.
        private val NEAR_POOL = 1..3
        private val FAR_POOL = 4..6
        private const val SCATTER_ATTEMPTS = 60

        private val BURN_TICKS = setOf(3, 5, 7, 9, 11, 13)
        private const val BURN_OUT_TICK = 14

        private const val LANDING_DAMAGE = 10
        private const val SPLASH_DAMAGE = 7
        private const val POOL_DAMAGE = 15
        private const val POOL_DAMAGE_PROTECTED = 12
        private const val POOL_DAMAGE_SUPER_ANTIFIRE = 11
    }
}
