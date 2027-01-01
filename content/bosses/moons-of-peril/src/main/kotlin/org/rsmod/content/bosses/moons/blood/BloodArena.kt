package org.rsmod.content.bosses.moons.blood

import org.rsmod.api.bosses.dsl.onEach
import org.rsmod.api.bosses.dsl.playersIn
import org.rsmod.api.bosses.dsl.soundTo
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.content.bosses.moons.Moon
import org.rsmod.content.bosses.moons.arena

internal object BloodArena {
    fun toFighters(effect: Effect): Effect = onEach(playersIn(Moon.Blood.arena()), effect)

    fun heard(synth: String): Effect = toFighters(soundTo(synth))

    fun perimeter(min: Int, max: Int): List<Pair<Int, Int>> =
        (min..max)
            .flatMap { x -> (min..max).map { z -> x to z } }
            .filter { (x, z) -> x == min || x == max || z == min || z == max }
}
