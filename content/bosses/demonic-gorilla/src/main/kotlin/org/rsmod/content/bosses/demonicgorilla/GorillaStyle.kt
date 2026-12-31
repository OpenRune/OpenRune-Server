package org.rsmod.content.bosses.demonicgorilla

import org.rsmod.api.bosses.dsl.TargetPraying
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.HitType as BossHitType
import org.rsmod.game.hit.HitType

/** A style is both what a gorilla fights with ([phase]) and what it prays against. */
internal enum class GorillaStyle(
    val phase: String,
    val protectVarn: String,
    private val hitType: HitType,
    val blocked: Condition,
) {
    Melee("melee", "varn.protect_melee", HitType.Melee, TargetPraying(BossHitType.Melee)),
    Ranged("ranged", "varn.protect_ranged", HitType.Ranged, TargetPraying(BossHitType.Ranged)),
    Magic("magic", "varn.protect_magic", HitType.Magic, TargetPraying(BossHitType.Magic));

    companion object {
        fun of(hitType: HitType): GorillaStyle? = entries.firstOrNull { it.hitType == hitType }
    }
}

/** The two looks a gorilla comes in, each with one npc type per prayer. */
internal val GORILLA_FORMS: List<Map<GorillaStyle, String>> =
    listOf(
        mapOf(
            GorillaStyle.Melee to "npc.mm2_demon_gorilla_1_melee",
            GorillaStyle.Ranged to "npc.mm2_demon_gorilla_1_ranged",
            GorillaStyle.Magic to "npc.mm2_demon_gorilla_1_magic",
        ),
        mapOf(
            GorillaStyle.Melee to "npc.mm2_demon_gorilla_2_melee",
            GorillaStyle.Ranged to "npc.mm2_demon_gorilla_2_ranged",
            GorillaStyle.Magic to "npc.mm2_demon_gorilla_2_magic",
        ),
    )
