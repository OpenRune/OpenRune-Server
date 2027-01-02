package org.rsmod.api.npc.hit.modifier

import jakarta.inject.Inject
import kotlin.math.absoluteValue
import kotlin.math.min
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.hit.FULL_STYLE_PROTECTION
import org.rsmod.api.npc.hit.styleReduction
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitBuilder

public class StandardNpcHitModifier @Inject constructor(private val eventBus: EventBus) :
    NpcHitModifier {
    override fun HitBuilder.modify(target: Npc) {
        target.publishEvent(this)
        target.applyStyleProtection(this)
        target.applyFlatArmour(this)
    }

    private fun Npc.publishEvent(hit: HitBuilder) {
        eventBus.publishIfHeard { NpcHitEvents.Incoming(this, hit) }
        val event = NpcHitEvents.Modify(this, hit)
        eventBus.publish(event)
    }

    private fun Npc.applyStyleProtection(hit: HitBuilder) {
        val reduction = styleReduction(hit.type, hit.penetration)
        if (reduction > 0) {
            hit.damage = hit.damage * (FULL_STYLE_PROTECTION - reduction) / FULL_STYLE_PROTECTION
        }
    }

    private fun Npc.applyFlatArmour(hit: HitBuilder) {
        val armour = vars["varn.flat_armour"]
        if (hit.damage <= 0) return

        if (armour > 0) {
            hit.damage -= min(armour, hit.damage)
        } else if (armour < 0) {
            hit.damage += armour.absoluteValue
        }
    }
}
