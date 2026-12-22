package org.rsmod.content.skills.magic.utility

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLocT
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ChargeOrbScript @Inject constructor(private val casts: SpellCasts) : PluginScript() {
    private class Orb(
        val spell: String,
        val obelisk: String,
        val obj: String,
        val spotanim: String,
        val sound: String,
    )

    override fun ScriptContext.startup() {
        for (orb in ORBS) {
            val spell = casts.find(orb.spell)
            onOpLocT(orb.obelisk, spell.component) { charge(spell, orb) }
        }
    }

    private fun ProtectedAccess.charge(spell: MagicSpell, orb: Orb) {
        if (actionDelay > mapClock || !casts.takeRunes(player, spell)) {
            return
        }
        invAdd(inv, orb.obj)
        actionDelay = mapClock + CAST_TICKS
        anim("seq.human_castchargeorb")
        spotanim(orb.spotanim, height = SPOTANIM_HEIGHT)
        soundSynth(orb.sound)
        statAdvance("stat.magic", spell.castXp)
    }

    private companion object {
        const val CAST_TICKS = 3
        const val SPOTANIM_HEIGHT = 92
        val ORBS =
            listOf(
                Orb(
                    "obj.56_charge_water_orb",
                    "loc.obelisk_water",
                    "obj.water_orb",
                    "spotanim.chargewaterorb_casting",
                    "synth.charge_water_orb",
                ),
                Orb(
                    "obj.60_charge_earth_orb",
                    "loc.obelisk_earth",
                    "obj.earth_orb",
                    "spotanim.chargeearthorb_casting",
                    "synth.charge_earth_orb",
                ),
                Orb(
                    "obj.63_charge_fire_orb",
                    "loc.obelisk_fire",
                    "obj.fire_orb",
                    "spotanim.chargefireorb_casting",
                    "synth.charge_fire_orb",
                ),
                Orb(
                    "obj.66_charge_air_orb",
                    "loc.obelisk_air",
                    "obj.air_orb",
                    "spotanim.chargewindorb_casting",
                    "synth.charge_air_orb",
                ),
            )
    }
}
