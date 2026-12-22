package org.rsmod.content.areas.city.rellekka

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Fremennik Isles is not in yet, so nothing has to be learnt from Mawnis Burowgar first. */
class NeitiznotShieldStump : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(STUMP) { makeShield() }
        onOpLocU(STUMP, ARCTIC_PINE) { makeShield() }
    }

    private suspend fun ProtectedAccess.makeShield() {
        arriveDelay()
        if (stat("stat.woodcutting") < WOODCUTTING_LEVEL) {
            mes("You need a Woodcutting level of $WOODCUTTING_LEVEL to make a Neitiznot shield.")
            return
        }
        if (HAMMER !in inv) {
            mes("You need a hammer to make a Neitiznot shield.")
            return
        }
        if (MATERIALS.any { (obj, count) -> invTotal(inv, obj) < count }) {
            mes("You need two arctic pine logs, a bronze nail and a rope to make a shield.")
            return
        }
        anim("seq.human_hammer_hit")
        delay(MAKE_TICKS)
        if (player.invExchange(MATERIALS, SHIELD)) {
            statAdvance("stat.crafting", CRAFTING_XP)
            mes("You make a Neitiznot shield.")
            publish(PlayerActivityEvent(player, "neitiznot_shield"))
        }
    }

    private companion object {
        const val STUMP = "loc.iznot_shield_stump"
        const val ARCTIC_PINE = "obj.arctic_pine_log"
        const val HAMMER = "obj.hammer"
        const val SHIELD = "obj.fremmenik_round_shield"
        const val WOODCUTTING_LEVEL = 56
        const val CRAFTING_XP = 34.0
        const val MAKE_TICKS = 3
        val MATERIALS = mapOf(ARCTIC_PINE to 2, "obj.nails_bronze" to 1, "obj.rope" to 1)
    }
}
