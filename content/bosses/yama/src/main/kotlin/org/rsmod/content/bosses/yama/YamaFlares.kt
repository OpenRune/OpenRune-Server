package org.rsmod.content.bosses.yama

import dev.openrune.types.NpcMode
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.VarExpr
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.content.bosses.yama.YamaVarns.FLARE_CURSOR
import org.rsmod.content.bosses.yama.YamaVarns.FLARE_DAMAGE

/**
 * Void flares: Yama raises a fire and a shadow flare on the next two flare tiles. Each charges for
 * a fixed time, then explodes, healing Yama and hitting his target for less the more it was hurt.
 */
internal object YamaFlares {
    private val SHADOW_SKIN =
        setBodyModels(
            "models.yama_voidflare_shadow01",
            "models.yama_voidflare_shadow02",
            "models.yama_voidflare_shadow03",
        )

    private class Variant(val charge: Int, val roll: IntRange, val hp: Int = MAX_HP) {
        val explodeAt: Int = charge / CYCLES_PER_TICK + EXPLODE_OFFSET
        val hpPercent: Int = hp * 100 / MAX_HP
    }

    private val ONE_TWO = Variant(CHARGE_CYCLES, 42..44)
    private val THREE_PAIR = Variant(CHARGE_PAIR_THREE, 23..25, THREE_HP)
    private val THREE_SINGLE = Variant(CHARGE_SINGLE_THREE, 23..25, THREE_HP)

    val pair: Effect = pairOf(ONE_TWO)

    val pairThree: Effect = pairOf(THREE_PAIR)

    /** Phase 3's melee-range flare: one flare, either element, with a shorter charge. */
    val singleThree: Effect =
        sequence(
            anim("seq.npc_yama01_magic01"),
            after(
                SPAWN_DELAY,
                switch(
                    FLARE_CURSOR,
                    *YamaArena.FLARE_TILES.indices.map { tile ->
                            tile to
                                sequence(
                                    oneOf(flare(tile, FIRE, THREE_SINGLE), flare(tile, SHADOW, THREE_SINGLE)),
                                    setVarn(FLARE_CURSOR, (tile + 1) % YamaArena.FLARE_TILES.size),
                                )
                        }
                        .toTypedArray(),
                ),
            ),
        )

    private fun pairOf(variant: Variant): Effect =
        sequence(
            anim("seq.npc_yama01_magic01"),
            after(
                SPAWN_DELAY,
                switch(
                    FLARE_CURSOR,
                    *YamaArena.FLARE_TILES.indices.map { first ->
                            val second = (first + 1) % YamaArena.FLARE_TILES.size
                            first to
                                sequence(
                                    oneOf(
                                        sequence(flare(first, FIRE, variant), flare(second, SHADOW, variant)),
                                        sequence(flare(first, SHADOW, variant), flare(second, FIRE, variant)),
                                    ),
                                    setVarn(FLARE_CURSOR, (first + 2) % YamaArena.FLARE_TILES.size),
                                )
                        }
                        .toTypedArray(),
                ),
            ),
        )

    private fun flare(tile: Int, element: Element, variant: Variant): Effect {
        val (dx, dz) = YamaArena.FLARE_TILES[tile]
        return summon(
            "npc.yama_voidflare",
            radius = 0,
            centeredOn = spawnTile(dx, dz),
            mode = NpcMode.None,
            duration = LIFETIME,
            owned = true,
            behaviour = life(element, variant),
        )
    }

    /** Untargetable until its charge bar shows; the shadow flare is the fire one re-skinned. */
    private fun life(element: Element, variant: Variant): Effect =
        sequence(
            hideOps(),
            setVarn(FORCED_MAX_HIT_STYLES, RANGED_AND_MAGIC),
            if (element === SHADOW) SHADOW_SKIN else Effect.NoOp,
            if (variant.hp != MAX_HP) setHp(VarExpr.Const(variant.hp)) else Effect.NoOp,
            anim("seq.npc_voidflare_spawn"),
            after(
                BAR_AT,
                sequence(
                    headbar(CHARGE_BAR, 0, 100, variant.charge),
                    headbar(HP_BAR, variant.hpPercent, variant.hpPercent, 0),
                    showOps(),
                ),
            ),
            after(variant.explodeAt, explode(element, variant)),
        )


    /**
     * Damage is a 42 to 44 roll less a quarter of the hp the flare lost; Yama heals 8/3 of it
     * whether or not a glyph stops the hit, which lands a tick later.
     */
    private fun explode(element: Element, variant: Variant): Effect =
        sequence(
            hideOps(),
            clearHeadbar(HP_BAR),
            anim("seq.npc_voidflare_explode"),
            spotanim(element.flareExplodeSpot),
            oneOf(variant.roll.map { setVarn(FLARE_DAMAGE, it) }),
            setVarn(FLARE_DAMAGE, (varn(FLARE_DAMAGE) - scale(VarExpr.Const(variant.hp) - Hp, 1, HP_PER_DAMAGE)) atLeast 0),
            healBoss(scale(varn(FLARE_DAMAGE), HEAL_MUL, HEAL_DIV)),
            // UNVERIFIED: whether a glyph-blocked explosion shows the absorb message.
            whenever(
                element.immune,
                element.absorbed,
                hit {
                    damage(fromVar(varn(FLARE_DAMAGE)))
                    type(Typeless)
                    delay = HIT_DELAY
                    hazard()
                },
            ),
            after(DESPAWN_AFTER, despawnSelf()),
        )

    private const val SPAWN_DELAY = 2
    private const val CYCLES_PER_TICK = 30
    private const val BAR_AT = 3
    private const val DESPAWN_AFTER = 2
    private const val LIFETIME = 40
    private const val CHARGE_BAR = "headbar.yama_voidflare_charge"
    private const val CHARGE_CYCLES = 630
    private const val CHARGE_PAIR_THREE = 600
    private const val CHARGE_SINGLE_THREE = 360
    private const val THREE_HP = 71
    private const val MAX_HP = 140
    private const val EXPLODE_OFFSET = 5
    private const val HP_BAR = "headbar.health_40"
    private const val FORCED_MAX_HIT_STYLES = "varn.forced_max_hit_styles"
    private const val RANGED_AND_MAGIC = 6
    private const val HP_PER_DAMAGE = 4
    private const val HEAL_MUL = 8
    private const val HEAL_DIV = 3
    private const val HIT_DELAY = 2
}
