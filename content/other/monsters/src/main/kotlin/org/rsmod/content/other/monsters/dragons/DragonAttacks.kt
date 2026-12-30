package org.rsmod.content.other.monsters.dragons

import org.rsmod.api.bosses.dsl.AbilityRef
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.BossSpecBuilder
import org.rsmod.api.bosses.dsl.DragonfireMetal
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.dsl.oneOf
import org.rsmod.api.bosses.dsl.roll
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType

internal const val BREATH_MAX = 50
internal const val BREATH_SEQ = "seq.dragon_firebreath_all_attack"

private const val MELEE_SYNTH = "synth.dragon_attack"
private const val HEAD_HEIGHT = 92

internal fun BossSpecBuilder.dragonMelee(vararg seqs: String): AbilityRef =
    ability("melee") {
        include(oneOf(seqs.map { Effect.Anim(it, 0) }))
        soundTo(MELEE_SYNTH)
        hit {
            damage(Accuracy(on = npcMaxHit()))
            type(Melee)
        }
    }

/** A breath with no projectile: it is judged at once and burns a tick later. */
internal fun BossSpecBuilder.closeBreath(fire: HitType): AbilityRef =
    ability("breath") {
        anim(BREATH_SEQ)
        spotanim("spotanim.firebreath_attack", height = HEAD_HEIGHT)
        soundTo("synth.dragonslayer_dragonbreath")
        hit {
            damage(0..BREATH_MAX).roll()
            type(fire)
            delay = 2
            resolveOnImpact()
        }
    }

/** A fireball that is judged when it lands, so protection can change while it flies. */
internal fun BossSpecBuilder.fireball(synth: String? = null): AbilityRef =
    ability("fireball") {
        anim(BREATH_SEQ)
        synth?.let { soundTo(it) }
        projectile(
            spotanim = "spotanim.firebreath_travel",
            travel = "projanim.dragon_fireball",
            hit = Effect.Hit(damage = (0..BREATH_MAX).roll(), type = DragonfireMetal),
            resolveOnImpact = true,
        )
    }

internal fun BossSpecBuilder.dragonSpell(spotanim: String): AbilityRef =
    ability("magic") {
        anim("seq.brut_dragon_casting")
        soundTo(MELEE_SYNTH)
        projectile(
            spotanim = spotanim,
            travel = "projanim.dragon_spell",
            hit = Effect.Hit(damage = Accuracy(on = npcMaxHit()), type = Magic),
        )
    }
