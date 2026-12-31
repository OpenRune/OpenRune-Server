package org.rsmod.content.bosses.whisperer

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

private data class SeedTile(val real: CoordGrid, val shadow: CoordGrid) {
    operator fun contains(coords: CoordGrid) = coords == real || coords == shadow

    fun inRealm(isShadow: Boolean) = if (isShadow) shadow else real
}

private class SeedPattern(val safe: List<CoordGrid>, val danger: List<CoordGrid>)

private class SeedField(val safe: MutableSet<SeedTile>, val danger: MutableSet<SeedTile>) {
    var perfect = true
}

/**
 * Seeds stand in both realms: every tile shows the same one in the real realm, while its copy in
 * the Shadow Realm tells safe from dangerous. The player can step on either copy.
 */
@Singleton
internal class WhispererSeeds @Inject constructor(private val fights: WhispererFights) {
    private val deps = fights.deps

    fun start(fight: WhispererFight, target: Player, finish: (inShadow: Boolean) -> Unit) {
        val boss = fight.boss
        boss.anim(TELEPORT_SEQ)
        target.mes(TRIGGER_MESSAGE)
        fights.later(fight, SUMMON_AT) { boss.anim(WhispererAttacks.BIND_SEQ) }
        fights.later(fight, GROW_AT) { grow(fight, target, finish) }
        fights.later(fight, GROW_AT + 2) { boss.anim(CHARGE_START_SEQ) }
        fights.later(fight, GROW_AT + 4) { boss.anim(CHARGE_IDLE_SEQ) }
    }

    private fun grow(fight: WhispererFight, target: Player, finish: (Boolean) -> Unit) {
        val resolve = fights.resolver(target)
        val toTile = { real: CoordGrid ->
            SeedTile(resolve(real), resolve(real.translate(-REALM_OFFSET_X, 0)))
        }
        val pattern = deps.random.pick(PATTERNS)
        val field =
            SeedField(
                pattern.safe.mapTo(LinkedHashSet(), toTile),
                pattern.danger.mapTo(LinkedHashSet(), toTile),
            )
        val ticks = fight.difficulty.seedTicks
        for (tile in field.safe) place(tile, SHADOW_SAFE_LOC, ticks)
        for (tile in field.danger) place(tile, SHADOW_DANGER_LOC, ticks)
        fight.cancelSpecial = { (field.safe + field.danger).forEach(::clear) }

        fights.energizeFragment(target)
        fights.chargeBar(fight, ticks)
        for (tick in 1..ticks) {
            fights.later(fight, tick) {
                if (!target.isValidTarget()) return@later
                step(fight, target, field)
                when {
                    field.safe.isEmpty() -> succeed(fight, target, field, finish)
                    tick == ticks -> hatch(fight, target, field, finish)
                }
            }
        }
    }

    private fun place(tile: SeedTile, shadowLoc: String, ticks: Int) {
        val duration = ticks + DESPAWN_BUFFER
        for ((coords, loc) in listOf(tile.real to REAL_LOC, tile.shadow to shadowLoc)) {
            deps.locRepo.add(coords, loc, duration, LocAngle.West, LocShape.CentrepieceStraight)
        }
        fights.mapSpot(SPAWN_SPOTANIM, tile.real)
    }

    private fun clear(tile: SeedTile) {
        val seeds = LOCS.map { it.asRSCM(RSCMType.LOC) }
        for (coords in listOf(tile.real, tile.shadow)) {
            deps.locRepo.findAll(coords).filter { it.id in seeds }.toList().forEach {
                deps.locRepo.del(it, Int.MAX_VALUE)
            }
        }
    }

    private fun step(fight: WhispererFight, target: Player, field: SeedField) {
        val coords = target.coords
        val inShadow = fights.isInShadow(target)
        val safe = field.safe.firstOrNull { coords in it }
        if (safe != null) {
            field.safe.remove(safe)
            clear(safe)
            fights.mapSpot(if (inShadow) SQUASH_SHADOW_SPOTANIM else SQUASH_SPOTANIM, coords)
            target.soundSynth(SQUASH_SYNTH)
            return
        }
        val danger = field.danger.firstOrNull { coords in it } ?: return
        field.danger.remove(danger)
        field.perfect = false
        clear(danger)
        fights.mapSpot(if (inShadow) VANISH_SHADOW_SPOTANIM else VANISH_SPOTANIM, coords)
        fights.spoilPerfectKill(fight.boss)
        val damage = deps.random.of(fight.difficulty.seedDangerDamage)
        fights.hit(fight.boss, target, HitType.Typeless, damage)
    }

    private fun succeed(
        fight: WhispererFight,
        target: Player,
        field: SeedField,
        finish: (Boolean) -> Unit,
    ) {
        val inShadow = fights.isInShadow(target)
        end(fight, target, field, inShadow)
        target.soundSynth(SUCCESS_SYNTH)
        larva(target, target.coords, inShadow)
        if (field.perfect) {
            target.mes(PERFECT_MESSAGE, ChatType.Spam)
            fights.restoreSanity(target, PERFECT_SANITY)
        } else {
            target.mes(SUCCESS_MESSAGE, ChatType.Spam)
        }
        finish(inShadow)
    }

    private fun hatch(
        fight: WhispererFight,
        target: Player,
        field: SeedField,
        finish: (Boolean) -> Unit,
    ) {
        val inShadow = fights.isInShadow(target)
        val hatched = field.safe.toList()
        end(fight, target, field, inShadow)
        target.mes(HATCH_MESSAGE)
        target.soundSynth(HATCH_SYNTH)
        hatched.forEach { larva(target, it.inRealm(inShadow), inShadow) }

        // UNVERIFIED: the steps in between. Recorded are 30 for nine seeds, 25 for three awakened.
        val damage = fight.difficulty.seedHatchDamage + HATCH_DAMAGE_STEP * ((hatched.size + 2) / 3)
        deps.worldQueues.add(1) {
            if (fight.boss.isSlotAssigned && target.isValidTarget()) {
                fights.hitWithSanity(fight.boss, target, damage)
            }
        }
        finish(inShadow)
    }

    private fun end(fight: WhispererFight, target: Player, field: SeedField, inShadow: Boolean) {
        fight.action++
        fight.cancelSpecial = null
        fights.clearChargeBar(fight.boss)
        fight.boss.anim(CHARGE_END_SEQ)
        (field.safe + field.danger).forEach(::clear)
        for (tile in field.danger) {
            val spotanim = if (inShadow) VANISH_SHADOW_SPOTANIM else VANISH_SPOTANIM
            fights.mapSpot(spotanim, tile.inRealm(inShadow))
        }
        fights.drainFragment(target)
    }

    private fun larva(target: Player, from: CoordGrid, inShadow: Boolean) {
        fights.mapSpot(if (inShadow) HATCH_SHADOW_SPOTANIM else HATCH_SPOTANIM, from)
        deps.bossProjectile(
            spotanim = LARVA_SPOTANIM.asRSCM(RSCMType.SPOTANIM),
            src = from,
            target = target.coords,
            startHeight = 0,
            endHeight = 0,
            delay = LARVA_START_DELAY,
            travel = LARVA_TRAVEL,
            curve = LARVA_ANGLE,
            homing = target,
        )
    }

    private companion object {
        private const val TELEPORT_SEQ = "seq.npc_whisperer_01_teleport_02"
        private const val CHARGE_START_SEQ = "seq.npc_whisperer_01_attack_screech_01_start"
        private const val CHARGE_IDLE_SEQ = "seq.npc_whisperer_01_attack_screech_01_idle"
        private const val CHARGE_END_SEQ = "seq.npc_whisperer_01_attack_screech_01_end"
        private const val SUMMON_AT = 2
        private const val GROW_AT = 5
        private const val DESPAWN_BUFFER = 5

        private const val TRIGGER_MESSAGE =
            "<col=a53fff>Leeches begin to grow from the shadows..."
        private const val PERFECT_MESSAGE =
            "<col=229628>You manage to deter all of the shadow leeches perfectly, " +
                "regaining some sanity."
        private const val SUCCESS_MESSAGE =
            "<col=229628>You manage to deter all of the shadow leeches."
        private const val HATCH_MESSAGE =
            "<col=ff3045>Leeches from the shadows hatch, draining your health and mind!"

        private const val REAL_LOC = "loc.whisperer_seed_regular_realm_weak"
        private const val SHADOW_SAFE_LOC = "loc.whisperer_seed_shadow_realm_weak"
        private const val SHADOW_DANGER_LOC = "loc.whisperer_seed_shadow_realm_danger"
        private val LOCS = listOf(REAL_LOC, SHADOW_SAFE_LOC, SHADOW_DANGER_LOC)

        private const val SPAWN_SPOTANIM = "spotanim.npc_whisperer_egg_spawn"
        private const val SQUASH_SPOTANIM = "spotanim.npc_whisperer_egg_squash_normal"
        private const val SQUASH_SHADOW_SPOTANIM = "spotanim.npc_whisperer_egg_squash_shadow"
        private const val VANISH_SPOTANIM = "spotanim.npc_whisperer_egg_vanish_normal"
        private const val VANISH_SHADOW_SPOTANIM = "spotanim.npc_whisperer_egg_vanish_shadow"
        private const val HATCH_SPOTANIM = "spotanim.npc_whisperer_egg_hatch_normal"
        private const val HATCH_SHADOW_SPOTANIM = "spotanim.npc_whisperer_egg_hatch_shadow"
        private const val LARVA_SPOTANIM = "spotanim.projanim_whisperer_egg_01_larvae_01"
        private const val LARVA_START_DELAY = 30
        private const val LARVA_TRAVEL = 40
        private const val LARVA_ANGLE = 255

        private const val SQUASH_SYNTH = "synth.dt2_whisperer_egg_hatch_04"
        private const val SUCCESS_SYNTH = "synth.dt2_whisperer_all_eggs_hatch_lavrae_return_05"
        private const val HATCH_SYNTH = "synth.dt2_whisperer_all_eggs_hatch_lavrae_return_06"

        private const val PERFECT_SANITY = 15
        private const val HATCH_DAMAGE_STEP = 5

        private fun tiles(vararg coords: Pair<Int, Int>): List<CoordGrid> =
            coords.map { (x, z) -> CoordGrid(x, z, 0) }

        private val PATTERNS =
            listOf(
                SeedPattern(
                    safe =
                        tiles(
                            2652 to 6367, 2652 to 6369, 2652 to 6371, 2654 to 6365,
                            2654 to 6369, 2654 to 6373, 2656 to 6365, 2656 to 6367,
                            2656 to 6371, 2656 to 6373, 2658 to 6365, 2658 to 6369,
                            2658 to 6373, 2660 to 6367, 2660 to 6369, 2660 to 6371,
                        ),
                    danger =
                        tiles(
                            2653 to 6366, 2653 to 6368, 2654 to 6367, 2655 to 6366,
                            2657 to 6372, 2658 to 6371, 2659 to 6370, 2659 to 6372,
                        ),
                ),
                SeedPattern(
                    safe =
                        tiles(
                            2652 to 6367, 2652 to 6371, 2654 to 6365, 2654 to 6369,
                            2654 to 6373, 2656 to 6367, 2656 to 6371, 2658 to 6365,
                            2658 to 6369, 2658 to 6373, 2660 to 6367, 2660 to 6371,
                        ),
                    danger =
                        tiles(
                            2652 to 6369, 2653 to 6366, 2653 to 6368, 2654 to 6367,
                            2655 to 6366, 2656 to 6365, 2656 to 6373, 2657 to 6372,
                            2658 to 6371, 2659 to 6370, 2659 to 6372, 2660 to 6369,
                        ),
                ),
                SeedPattern(
                    safe =
                        tiles(
                            2651 to 6367, 2651 to 6369, 2651 to 6371, 2653 to 6367,
                            2653 to 6371, 2655 to 6365, 2655 to 6373, 2657 to 6365,
                            2657 to 6373, 2659 to 6367, 2659 to 6371, 2661 to 6367,
                            2661 to 6369, 2661 to 6371,
                        ),
                    danger =
                        tiles(
                            2650 to 6369, 2652 to 6369, 2653 to 6369, 2655 to 6363,
                            2655 to 6375, 2656 to 6363, 2656 to 6365, 2656 to 6373,
                            2656 to 6375, 2657 to 6363, 2657 to 6375, 2659 to 6369,
                            2660 to 6369, 2662 to 6369,
                        ),
                ),
                SeedPattern(
                    safe =
                        tiles(
                            2651 to 6369, 2653 to 6367, 2653 to 6371, 2655 to 6363,
                            2655 to 6365, 2655 to 6373, 2655 to 6375, 2657 to 6363,
                            2657 to 6365, 2657 to 6373, 2657 to 6375, 2659 to 6367,
                            2659 to 6371, 2661 to 6369,
                        ),
                    danger =
                        tiles(
                            2650 to 6369, 2651 to 6367, 2651 to 6371, 2652 to 6369,
                            2653 to 6369, 2656 to 6363, 2656 to 6365, 2656 to 6373,
                            2656 to 6375, 2659 to 6369, 2660 to 6369, 2661 to 6367,
                            2661 to 6371, 2662 to 6369,
                        ),
                ),
            )
    }
}
