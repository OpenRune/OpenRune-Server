package org.rsmod.content.bosses.yama

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.content.bosses.yama.YamaVarns.ELEMENT
import org.rsmod.content.bosses.yama.YamaVarns.TURN

/**
 * Phase 3: a ten-turn cycle every seven ticks. TURN counts 0..9 through the first cycle, then
 * loops over 10..19, because the first cycle skips some of the later cycles' hazards.
 */
internal object YamaPhaseThree {
    private val CARDINAL_A = listOf(0 to 0, 3 to 0, -3 to 0)
    private val DIAGONAL = listOf(0 to 0, 2 to 2, -2 to -2)
    private val CARDINAL_B = listOf(0 to 0, 0 to 3, 0 to -3)

    val setup: Effect =
        sequence(
            setVarn(TURN, 0),
            oneOf(setVarn(ELEMENT, FIRE.value), setVarn(ELEMENT, SHADOW.value)),
            YamaStance.phaseThree,
            nextAttackIn(FIRST_ATTACK),
        )

    val turn: Effect =
        sequence(
            switch(TURN, *(0 until CYCLE * 2).map { it to turnAt(it % CYCLE, later = it >= CYCLE) }.toTypedArray()),
            whenever(varnIs(TURN, CYCLE * 2 - 1), setVarn(TURN, CYCLE), addVarn(TURN, 1)),
        )

    private fun turnAt(n: Int, later: Boolean): Effect {
        val main =
            when (n) {
                0,
                7 -> shadowCrash()
                3 -> if (later) sequence(cast(), shadowCrash()) else shadowCrash()
                else -> cast()
            }
        val hazard =
            when {
                n == 3 || (later && (n == 1 || n == 4)) -> YamaHazards.bothAtOnce()
                n == 8 -> YamaFlares.pairThree
                else -> Effect.NoOp
            }
        return sequence(whenever(WithinMeleeRange, sequence(swing(), YamaFlares.singleThree), main), hazard)
    }

    private fun cast(): Effect =
        sequence(
            switch(
                ELEMENT,
                FIRE.value to sequence(YamaAttacks.cast(FIRE, LEAK_RANGED), setVarn(ELEMENT, SHADOW.value)),
                SHADOW.value to sequence(YamaAttacks.cast(SHADOW, LEAK_RANGED), setVarn(ELEMENT, FIRE.value)),
            ),
        )

    private fun swing(): Effect =
        sequence(
            anim("seq.npc_yama01_melee01"),
            hit {
                target = AllInRadius(SWING_RADIUS, CurrentTarget)
                damage(Accuracy(Roll(0..SWING_MAX)))
                type(Melee)
                delay = SWING_DELAY
                penetration(LEAK_MELEE)
            },
        )

    /** Three crashes per player, each a line of falling rocks through where they stand when it lands. */
    private fun shadowCrash(): Effect =
        sequence(
            anim("seq.npc_yama01_magic01"),
            onEach(
                playersIn(YamaHazards.ARENA),
                sequence(
                    after(CRASH_FIRST, crash(CARDINAL_A)),
                    after(CRASH_FIRST + CRASH_GAP, crash(DIAGONAL)),
                    after(CRASH_FIRST + CRASH_GAP * 2, crash(CARDINAL_B)),
                ),
            ),
        )

    private fun crash(rocks: List<Pair<Int, Int>>): Effect =
        withTile(
            CRASH_TILE,
            CurrentTargetTile,
            sequence(
                *rocks.map { (dx, dz) ->
                        mapSpotanim(
                            ROCK_SPOT,
                            offset(tile(CRASH_TILE), dx, dz),
                            delay = if (dx == 0 && dz == 0) 0 else SIDE_DELAY,
                            private = true,
                        )
                    }
                    .toTypedArray(),
                after(
                    HIT_AFTER,
                    sequence(
                        *rocks.map { (dx, dz) ->
                                onEach(
                                    playersOn(offset(tile(CRASH_TILE), dx, dz)),
                                    hit {
                                        // UNVERIFIED: only the maximum is known.
                                        damage(Roll(0..CRASH_MAX))
                                        type(Typeless)
                                        delay = 1
                                        hazard()
                                    },
                                )
                            }
                            .toTypedArray()
                    ),
                ),
            ),
        )


    private const val CYCLE = 10
    private const val FIRST_ATTACK = 8
    private const val LEAK_RANGED = 7
    private const val LEAK_MELEE = 48
    private const val SWING_RADIUS = 3
    private const val SWING_DELAY = 2
    private const val SWING_MAX = 46
    private const val CRASH_TILE = "crash"
    private const val CRASH_FIRST = 2
    private const val CRASH_GAP = 3
    private const val SIDE_DELAY = 3
    private const val HIT_AFTER = 1
    private const val CRASH_MAX = 20
    private const val ROCK_SPOT = "spotanim.vfx_player_yama_falling_rock_impact01"
}
