package org.rsmod.content.bosses.yama

import dev.openrune.types.HitmarkTypeGroup
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType

/** One of Yama's two elements: the varn value, its glyph locs, messages and attack graphics. */
internal class Element(
    val value: Int,
    val name: String,
    val colour: String,
    val immuneUntil: String,
    val rearmAt: String,
    val glyphLoc: String,
    val glyphDeactivate: String,
    val immunitySpot: String,
    val castSpot: String,
    val castImpactSpot: String,
    val standardType: HitType,
    val flareExplodeSpot: String,
) {
    val immune: Condition = varnAtLeast(immuneUntil, 1) and !varnExpired(immuneUntil)
    val rearmed: Condition = varnIs(rearmAt, 0) or varnExpired(rearmAt)

    /** What an attack of this element does to a player its glyph protects. */
    val absorbed: Effect =
        sequence(
            message("<col=$colour>The Glyph of $name absorbs the damage from the attack."),
            hit {
                damage(Fixed(0))
                type(Typeless)
                delay = 1
                hazard()
                hitmark(HitmarkTypeGroup(lit = "hitmark.shield_damage_max"))
            },
        )
}

internal object YamaElements {
    val FIRE =
        Element(
            value = 1,
            name = "Fire",
            colour = "ff8e32",
            immuneUntil = YamaVarns.FIRE_IMMUNE_UNTIL,
            rearmAt = YamaVarns.FIRE_REARM_AT,
            glyphLoc = "loc.floorkit_summoning03_full02",
            glyphDeactivate = "loc.floorkit_summoning03_full02_deactivate",
            immunitySpot = "spotanim.vfx_yama_fire_immunity",
            castSpot = "spotanim.vfx_npc_yama_magic_fire_spotanim01",
            castImpactSpot = "spotanim.vfx_player_yama_magic_fire_impact01",
            standardType = HitType.Magic,
            flareExplodeSpot = "spotanim.vfx_voidflare_explode_red",
        )

    val SHADOW =
        Element(
            value = 2,
            name = "Shadow",
            colour = "a53fff",
            immuneUntil = YamaVarns.SHADOW_IMMUNE_UNTIL,
            rearmAt = YamaVarns.SHADOW_REARM_AT,
            glyphLoc = "loc.floorkit_summoning03_full01",
            glyphDeactivate = "loc.floorkit_summoning03_full01_deactivate",
            immunitySpot = "spotanim.vfx_yama_shadow_immunity",
            castSpot = "spotanim.vfx_npc_yama_magic_shadow_spotanim01",
            castImpactSpot = "spotanim.vfx_player_yama_magic_shadow_impact01",
            standardType = HitType.Ranged,
            flareExplodeSpot = "spotanim.vfx_voidflare_explode_blue",
        )

    fun other(element: Element): Element = if (element === FIRE) SHADOW else FIRE
}
