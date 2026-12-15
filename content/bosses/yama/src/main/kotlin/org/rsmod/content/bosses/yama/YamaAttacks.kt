package org.rsmod.content.bosses.yama

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.content.bosses.yama.YamaElements.other
import org.rsmod.content.bosses.yama.YamaVarns.ELEMENT
import org.rsmod.content.bosses.yama.YamaVarns.HAZARD
import org.rsmod.content.bosses.yama.YamaVarns.SHADOW_SPECIALS_TO_FLARE
import org.rsmod.content.bosses.yama.YamaVarns.SINCE_SPECIAL

internal object YamaAttacks {
    /** Glyph step penalty by distance to Yama: 1 or less, 2, 3, 4 or more. */
    private val GLYPH_PENALTIES = listOf(12, 9, 6, 2)

    private val SPECIAL_PROJECTILE =
        ProjectileConfig.fixed(startHeight = 2000, endHeight = 0, delay = 65, travel = 115, angle = 60, progress = 100)

    /**
     * Sets the rotation up so the opening is one standard of the other element, then a special of
     * [throneElement]; the glyphs light five ticks later. Void flares take the 1st or 2nd shadow
     * special's place when the phase opens with fire, the 2nd or 3rd when it opens with shadow.
     */
    fun phaseOneSetup(throneElement: Element): Effect {
        val flareSlots = if (throneElement === FIRE) listOf(1, 2) else listOf(2, 3)
        return sequence(
            setVarn(ELEMENT, other(throneElement).value),
            setVarn(SINCE_SPECIAL, 2),
            oneOf(setVarn(HAZARD, YamaHazards.WAVE), setVarn(HAZARD, YamaHazards.STREAKS)),
            oneOf(flareSlots.map { setVarn(SHADOW_SPECIALS_TO_FLARE, it) }),
            nextAttackIn(FIRST_ATTACK),
            after(GLYPHS_LIT, lightGlyphs(throneElement)),
        )
    }

    private fun lightGlyphs(throneElement: Element): Effect =
        sequence(
            *YamaArena.GLYPHS.map { glyph ->
                    val element = if (glyph.throneSide) throneElement else other(throneElement)
                    sequence(
                        removeLoc(spawnTile(glyph.dx, glyph.dz)),
                        spawnLoc(element.glyphLoc, spawnTile(glyph.dx, glyph.dz), angle = GLYPH_ANGLE),
                        setVarn(glyph.varn, element.value),
                    )
                }
                .toTypedArray()
        )

    /**
     * A swing counts as one of the three standards between specials. The second one schedules the
     * hazard; a phase's first special comes after one standard, so it never gets one.
     */
    private fun countStandard(phaseTwo: Boolean): Effect =
        sequence(addVarn(SINCE_SPECIAL, 1), whenever(varnIs(SINCE_SPECIAL, 2), YamaHazards.next(phaseTwo)))

    fun standard(phaseTwo: Boolean): Effect =
        sequence(
            switch(ELEMENT, FIRE.value to cast(FIRE), SHADOW.value to cast(SHADOW)),
            countStandard(phaseTwo),
        )

    /** Immunity is checked on the landing tick, so a glyph absorbed mid-cast still blocks it. */
    fun cast(element: Element, leakPercent: Int? = null): Effect =
        sequence(
            anim("seq.npc_yama01_magic01", delay = CAST_CLIENT_DELAY),
            spotanim(element.castSpot, delay = CAST_CLIENT_DELAY),
            spotanimOn(CurrentTarget, element.castImpactSpot, slot = PLAYER_SPOT_SLOT),
            after(
                STANDARD_LANDS,
                whenever(
                    element.immune,
                    element.absorbed,
                    hit {
                        damage(Accuracy(Roll(0..STANDARD_MAX)))
                        type(element.standardType)
                        delay = 1
                        // UNVERIFIED: the poison chance is an estimate.
                        onHit(poison(STANDARD_POISON, chance = 1, outOf = 4))
                        if (leakPercent != null) penetration(leakPercent)
                    },
                ),
            ),
        )

    fun swing(phaseTwo: Boolean): Effect =
        sequence(
            anim("seq.npc_yama01_melee01"),
            hit {
                target = AllInRadius(SWING_RADIUS, CurrentTarget)
                // UNVERIFIED: no source gives the melee max hit; standards use 46.
                damage(Accuracy(Roll(0..STANDARD_MAX)))
                type(Melee)
                delay = SWING_DELAY
                penetration(SWING_PENETRATION)
            },
            countStandard(phaseTwo),
        )

    /**
     * The special takes the element the standards before it did not use, and ELEMENT flips with
     * it. Void flares replace one shadow special and leave ELEMENT as it is.
     */
    fun special(phaseTwo: Boolean): Effect =
        sequence(
            switch(
                ELEMENT,
                SHADOW.value to sequence(if (phaseTwo) YamaPhaseTwo.meteor else fireSpecial(), setVarn(ELEMENT, FIRE.value)),
                FIRE.value to
                    whenever(
                        varnIs(SHADOW_SPECIALS_TO_FLARE, 1),
                        sequence(YamaFlares.pair, setVarn(SHADOW_SPECIALS_TO_FLARE, 0)),
                        sequence(
                            if (phaseTwo) YamaPhaseTwo.stomp else shadowSpecial(),
                            setVarn(ELEMENT, SHADOW.value),
                            addVarn(SHADOW_SPECIALS_TO_FLARE, -1),
                        ),
                    ),
            ),
            setVarn(SINCE_SPECIAL, 0),
        )

    private fun fireSpecial(): Effect =
        sequence(
            message("<col=ff8e32>Yama conjures a fire-based attack at you."),
            anim("seq.npc_yama01_magic02"),
            spotanim("spotanim.vfx_yama_flaming_rock_spotanim_01"),
            sound("synth.judge_hit", radius = SPECIAL_SOUND_RADIUS, at = Centre),
            soundTo("synth.yama_flaming_rock_impact_01", delay = SPECIAL_FLIGHT),
            spotanimOn(CurrentTarget, "spotanim.vfx_yama_flaming_rock_impact_01", delay = SPECIAL_FLIGHT),
            projectile(
                "spotanim.vfx_yama_flaming_rock_projectile_01",
                config = SPECIAL_PROJECTILE,
                impactLead = 1,
                onImpact = whenever(FIRE.immune, FIRE.absorbed, specialHit()),
            ),
        )

    private fun shadowSpecial(): Effect =
        sequence(
            message("<col=a53fff>Yama launches a shadow-based attack at you."),
            anim("seq.npc_yama01_magic02"),
            spotanim("spotanim.vfx_yama_shadow_spike_spotanim_01"),
            sound("synth.judge_hit", radius = SPECIAL_SOUND_RADIUS, at = Centre),
            soundTo("synth.yama_shadow_spike_impact_01", delay = SPECIAL_FLIGHT),
            projectile(
                "spotanim.vfx_yama_shadow_spike_projectile_01",
                config = SPECIAL_PROJECTILE,
                impactLead = 1,
                onImpact =
                    sequence(
                        spotanimOn(CurrentTarget, "spotanim.vfx_yama_shadow_spike_impactanim_01"),
                        whenever(SHADOW.immune, SHADOW.absorbed, specialHit()),
                    ),
            ),
        )

    // UNVERIFIED: special damage is an estimate; the fire special's burn and the shadow special's
    // prayer drain are not modelled.
    private fun specialHit(): Effect.Hit = hit {
        damage(Roll(0..SPECIAL_MAX))
        type(Typeless)
        delay = 1
    }

    /** Runs every tick: a player on a lit glyph's centre absorbs it, unless its element is still re-arming. */
    val glyphTick: Effect =
        sequence(
            *YamaArena.GLYPHS.map { glyph ->
                    onEach(
                        playersOn(spawnTile(glyph.dx + 1, glyph.dz + 1)),
                        whenever(
                            varnIs(glyph.varn, FIRE.value) and FIRE.rearmed,
                            absorb(glyph, FIRE),
                            whenever(varnIs(glyph.varn, SHADOW.value) and SHADOW.rearmed, absorb(glyph, SHADOW)),
                        ),
                    )
                }
                .toTypedArray()
        )

    private fun absorb(glyph: Glyph, element: Element): Effect {
        val loc = spawnTile(glyph.dx, glyph.dz)
        return sequence(
            setVarn(glyph.varn, 0),
            setVarn(element.immuneUntil, Now + IMMUNITY),
            setVarn(element.rearmAt, Now + (IMMUNITY + REARM_GAP)),
            message("<col=${element.colour}>You absorb a Glyph of ${element.name}."),
            spotanimOn(CurrentTarget, element.immunitySpot, slot = PLAYER_SPOT_SLOT),
            replaceLoc(loc, element.glyphDeactivate),
            after(1, replaceLoc(loc, GLYPH_INACTIVE)),
            if (element === FIRE) fireGlyphBurn() else shadowGlyphDrain(),
            after(IMMUNITY, message("<col=ff3045>The Glyph of ${element.name} fades away.")),
        )
    }

    private fun fireGlyphBurn(): Effect = hit {
        damage(DamageExpr.Custom { yama, player -> glyphPenalty(yama, player) })
        type(Typeless)
        delay = 1
        hazard()
    }

    private fun shadowGlyphDrain(): Effect {
        val farthest: Effect = statDrain("stat.prayer", amount = GLYPH_PENALTIES.last())
        return GLYPH_PENALTIES.dropLast(1).withIndex().reversed().fold(farthest) { otherwise, (tier, amount) ->
            whenever(
                Condition.Custom { yama, player -> player != null && footprintDistance(yama, player) <= tier + 1 },
                statDrain("stat.prayer", amount = amount),
                otherwise,
            )
        }
    }

    private fun glyphPenalty(yama: Npc, player: Player): Int =
        GLYPH_PENALTIES[(footprintDistance(yama, player) - 1).coerceIn(0, GLYPH_PENALTIES.lastIndex)]

    private fun footprintDistance(yama: Npc, player: Player): Int {
        val p = player.coords
        val dx = maxOf(yama.coords.x - p.x, p.x - (yama.coords.x + yama.size - 1), 0)
        val dz = maxOf(yama.coords.z - p.z, p.z - (yama.coords.z + yama.size - 1), 0)
        return maxOf(dx, dz)
    }

    private const val FIRST_ATTACK = 8
    private const val GLYPHS_LIT = 5
    private const val GLYPH_ANGLE = 2
    private const val GLYPH_INACTIVE = "loc.floorkit_summoning03_inactive"
    private const val IMMUNITY = 10
    private const val REARM_GAP = 2

    private const val PLAYER_SPOT_SLOT = 2
    private const val CAST_CLIENT_DELAY = 30
    private const val STANDARD_LANDS = 3
    private const val STANDARD_MAX = 46
    private const val STANDARD_POISON = 20

    private const val SWING_RADIUS = 3
    private const val SWING_DELAY = 2
    private const val SWING_PENETRATION = 13

    private const val SPECIAL_MAX = 46
    private const val SPECIAL_FLIGHT = 180
    private const val SPECIAL_SOUND_RADIUS = 9
}
