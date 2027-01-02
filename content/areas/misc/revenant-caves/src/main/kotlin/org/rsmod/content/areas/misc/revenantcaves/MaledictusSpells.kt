package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

/** The maledictus casts an air surge and a spell on the ground in turns. */
internal class MaledictusSpells @Inject constructor(private val deps: BossDeps) {
    fun startCounting(npc: Npc) {
        npc.vars[ATTACKS_LEFT] = deps.random.of(ATTACKS_BETWEEN_SPELLS)
    }

    // The caves are singles-plus, so whoever it fights is safe from the other revenants.
    fun engage(npc: Npc) {
        for (player in playersInReach(npc)) {
            player.lastCombat = deps.mapClock.cycle
            player.aggressiveNpc = npc.uid
        }
    }

    fun airSurge(npc: Npc, target: Player) {
        finish(npc, groundSpellNext = true)
        val centre = npc.centre
        val tile = target.coords
        deps.worldRepo.soundArea(centre, "synth.growl", delay = SURGE_START, radius = SOUND_RADIUS)
        deps.bossProjectile(
            spotanim = spotanim("spotanim.windsurge_travel"),
            src = centre,
            target = tile,
            startHeight = 500,
            endHeight = 32,
            delay = SURGE_START,
            travel = SURGE_TRAVEL,
            curve = 16,
            progress = 208,
        )
        deps.worldQueues.add(SURGE_TICKS) { if (npc.isValidTarget()) burst(npc, tile) }
    }

    private fun burst(npc: Npc, tile: CoordGrid) {
        blast("spotanim.windblast_impact", tile, delay = 0)
        blast("spotanim.windblast_impact", tile, delay = OUTER_DELAY)
        for ((dx, dz) in INNER_BLASTS) blast(BLAST, tile.translate(dx, dz), INNER_DELAY)
        for ((dx, dz) in OUTER_BLASTS) blast(BLAST, tile.translate(dx, dz), OUTER_DELAY)
        for (delay in listOf(0, INNER_DELAY, OUTER_DELAY)) {
            deps.worldRepo.soundArea(tile, "synth.windwave_hit", delay, radius = SOUND_RADIUS)
        }
        for (player in playersAround(tile, SURGE_DAMAGE.lastIndex)) {
            strike(npc, player, SURGE_DAMAGE[player.coords.chebyshevDistance(tile)])
        }
    }

    // The usual death sound only reaches the one player a monster is fighting.
    fun cryOut(npc: Npc) {
        for (player in playersInReach(npc)) player.soundSynth("synth.dragon_death")
    }

    fun ice(npc: Npc) =
        castOnGround(npc) { victims ->
            for (player in victims) {
                strike(npc, player, deps.random.of(ICE_DAMAGE))
                player.spotanim("spotanim.revenant_superior_barrage_impact")
                player.soundSynth("synth.ice_barrage_impact", delay = 10)
                player.mes("You have been frozen in place by the Revenant Maledictus' attack!")
                CombatEffects.stun(player, FROZEN_TICKS)
            }
        }

    fun blood(npc: Npc) =
        castOnGround(npc) { victims ->
            var dealt = 0
            for (player in victims) {
                dealt += strike(npc, player, BLOOD_DAMAGE)
                player.spotanim("spotanim.blood_blitz_impact")
                player.soundSynth("synth.blood_blitz_impact")
            }
            if (dealt == 0) return@castOnGround
            deps.worldQueues.add(HEAL_TICKS) {
                if (!npc.isValidTarget()) return@add
                npc.spotanim("spotanim.godwars_saradomin_light_attk_spot")
                val sound = "synth.godwars_saradomin_magic_impact"
                deps.worldRepo.soundArea(npc.coords, sound, radius = 8)
                // UNVERIFIED: half, as on the wiki. Grid Master recordings show 21 for a hit of 26.
                npc.heal(dealt / 2, showHitsplat = true)
            }
        }

    private fun castOnGround(npc: Npc, land: (victims: List<Player>) -> Unit) {
        finish(npc, groundSpellNext = false)
        deps.worldRepo.soundArea(npc.centre, "synth.growl5", radius = SOUND_RADIUS)
        val marked = playersInReach(npc).associate { it.uid to it.coords }
        for (tile in marked.values.toSet()) {
            blast("spotanim.shadow_burst_impact", tile, delay = 0, height = 0)
            deps.worldRepo.soundArea(tile, "synth.shadow_burst_impact", radius = 1)
        }
        deps.worldQueues.add(GROUND_SPELL_TICKS) {
            if (!npc.isValidTarget()) return@add
            val victims = marked.mapNotNull { (uid, tile) ->
                uid.resolve(deps.playerList)?.takeIf { it.isValidTarget() && it.coords == tile }
            }
            land(victims)
        }
    }

    private fun strike(npc: Npc, player: Player, damage: Int): Int =
        player
            .finishNpcHit(
                npc,
                1,
                HitType.Magic,
                damage,
                deps.playerHitModifier,
                penetration = PRAYED_PERCENT,
            )
            .damage

    private fun finish(npc: Npc, groundSpellNext: Boolean) {
        npc.vars[GROUND_SPELL_NEXT] = if (groundSpellNext) 1 else 0
        startCounting(npc)
        engage(npc)
    }

    private fun playersInReach(npc: Npc): List<Player> =
        deps.playerList.filter { it.isValidTarget() && npc.isWithinDistance(it, REACH) }

    private fun playersAround(tile: CoordGrid, distance: Int): List<Player> =
        deps.playerList.filter {
            it.isValidTarget() &&
                it.coords.level == tile.level &&
                it.coords.chebyshevDistance(tile) <= distance
        }

    private fun blast(name: String, tile: CoordGrid, delay: Int, height: Int = BLAST_HEIGHT) =
        deps.worldRepo.spotanimMap(SpotanimType(spotanim(name)), tile, height, delay)

    private fun spotanim(name: String): Int = name.asRSCM(RSCMType.SPOTANIM)

    companion object {
        const val ATTACKS_LEFT = "varn.maledictus_attacks_left"
        const val GROUND_SPELL_NEXT = "varn.maledictus_ground_spell_next"

        // UNVERIFIED: the furthest recorded attack.
        const val REACH = 11

        private const val BLAST = "spotanim.revenant_superior_special_2_impact"
        private const val BLAST_HEIGHT = 30
        private const val INNER_DELAY = 15
        private const val OUTER_DELAY = 30
        private const val SOUND_RADIUS = 10

        private const val SURGE_START = 58
        private const val SURGE_TRAVEL = 92
        private const val SURGE_TICKS = 5
        private const val GROUND_SPELL_TICKS = 3
        private const val HEAL_TICKS = 2
        private const val FROZEN_TICKS = 12
        private const val PRAYED_PERCENT = 50

        private val ATTACKS_BETWEEN_SPELLS = 2..4
        private val ICE_DAMAGE = 5..7
        private const val BLOOD_DAMAGE = 30

        // By the distance from the centre. UNVERIFIED: the wiki says up to 25 and less near the
        // edges. Recordings show steps of 5, but from 20 down and on Grid Master worlds only.
        // It also calls the surge typeless, but all seven recorded hits on players with Protect from
        // Magic were halved.
        private val SURGE_DAMAGE = listOf(25, 20, 15)

        private val INNER_BLASTS = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        private val OUTER_BLASTS =
            listOf(-1, 0, 1).flatMap { listOf(it to -2, it to 2, -2 to it, 2 to it) }

        private var Player.lastCombat by intVarp("varp.lastcombat")
        private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")
    }
}
