package org.rsmod.content.other.diaries.perks

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.script.onOpWorn5
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Run energy from the Explorer's ring and prayer from the Falador shield. */
class RechargeItemsScript : PluginScript() {
    private class Recharge(val obj: String, val percent: Int, val uses: Int)

    override fun ScriptContext.startup() {
        with(ExplorersRings) {
            onOpHeld3("obj.lumbridge_ring_easy") { restoreEnergy("obj.lumbridge_ring_easy") }
            for (ring in ALL) {
                onOpHeld2(ring) { checkRing(ring) }
                onOpWorn3(ring) { restoreEnergy(ring) }
                onOpWorn5(ring) { checkRing(ring) }
            }
        }
        for (shield in SHIELDS) {
            onOpHeld3(shield.obj) { restorePrayer(shield) }
            onOpHeld4(shield.obj) { checkUses("prayer recharges", SHIELD_USES, shield) }
            onOpWorn2(shield.obj) { restorePrayer(shield) }
            onOpWorn3(shield.obj) { checkUses("prayer recharges", SHIELD_USES, shield) }
        }
    }

    private fun ProtectedAccess.checkUses(what: String, varbit: String, item: Recharge) {
        val left = (item.uses - DiaryDailies.used(player, varbit)).coerceAtLeast(0)
        mes("You have $left $what left today.")
    }

    private fun ProtectedAccess.restorePrayer(shield: Recharge) {
        val missing = player.basePrayerLvl - player.prayerLvl
        if (missing <= 0) {
            mes("You already have full prayer points.")
            return
        }
        if (!spendUse(SHIELD_USES, shield)) {
            return
        }
        val points = (player.basePrayerLvl * shield.percent / 100).coerceIn(1, missing)
        statHeal("stat.prayer", constant = points, percent = 0)
        spotanim("spotanim.elysian_shield_defend_spotanim")
        soundSynth("synth.prayer_recharge")
        checkUses("prayer recharges", SHIELD_USES, shield)
    }

    private fun ProtectedAccess.spendUse(varbit: String, item: Recharge): Boolean {
        if (DiaryDailies.used(player, varbit) >= item.uses) {
            mes("You have already used all of today's charges.")
            return false
        }
        DiaryDailies.use(player, varbit)
        return true
    }

    private companion object {
        const val SHIELD_USES = "varbit.falador_shield_recharge"
        val SHIELDS =
            listOf(
                Recharge("obj.falador_shield_easy", percent = 25, uses = 1),
                Recharge("obj.falador_shield_medium", percent = 50, uses = 1),
                Recharge("obj.falador_shield_hard", percent = 100, uses = 1),
                Recharge("obj.falador_shield_elite", percent = 100, uses = 2),
            )
    }
}
