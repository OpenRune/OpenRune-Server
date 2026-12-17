package org.rsmod.content.bosses.royaltitans

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RoyalTitansPrayerScrolls : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(DEADEYE.obj) { read(DEADEYE, it.slot) }
        onOpHeld1(MYSTIC_VIGOUR.obj) { read(MYSTIC_VIGOUR, it.slot) }
    }

    private suspend fun ProtectedAccess.read(scroll: PrayerScroll, slot: Int) {
        if (actionDelay > mapClock || inv[slot]?.isType(scroll.obj) != true) {
            return
        }
        if (player.vars[scroll.unlockedVarbit] != 0) {
            objbox(scroll.obj, ALREADY_READ_MESSAGE)
            return
        }
        if (player.basePrayerLvl < scroll.level) {
            mes(needLevelMessage(scroll))
            return
        }
        objbox(scroll.obj, READ_PROMPT)
        val learn =
            choice2(
                scroll.option,
                true,
                "Cancel",
                false,
                title = "This will consume the scroll.",
            )
        if (!learn) {
            return
        }
        if (inv[slot]?.isType(scroll.obj) != true || player.vars[scroll.unlockedVarbit] != 0) {
            return
        }
        if (player.basePrayerLvl < scroll.level) {
            mes(needLevelMessage(scroll))
            return
        }
        actionDelay = mapClock + READ_TICKS + 1
        anim(if (isBodyTypeA()) scroll.maleSeq else scroll.femaleSeq)
        spotanim(scroll.spotanim)
        playReadSounds()
        delay(READ_TICKS)
        if (!invDel(inv, scroll.obj, count = 1, slot = slot).success) {
            return
        }
        vars[scroll.unlockedVarbit] = 1
        if (vars[scroll.baseActiveVarbit] == 1) {
            vars[scroll.upgradedActiveVarbit] = 1
        }
        soundSynth(scroll.activateSound)
        objbox(
            scroll.obj,
            "You study the scroll and learn a new prayer: " +
                "<col=7f0000>${scroll.displayName}</col>",
        )
    }

    private fun ProtectedAccess.playReadSounds() {
        soundSynth(READ_WHOOSH)
        soundSynth(READ_PARTICLES, delay = 10)
        soundSynth(READ_FIRE, delay = 40)
        soundSynth(READ_END_SIZZLE, delay = 110)
    }

    private fun needLevelMessage(scroll: PrayerScroll): String =
        "You need a <col=000080>Prayer</col> level of ${scroll.level} to read this scroll."

    private data class PrayerScroll(
        val obj: String,
        val level: Int,
        val unlockedVarbit: String,
        val upgradedActiveVarbit: String,
        val baseActiveVarbit: String,
        val option: String,
        val displayName: String,
        val maleSeq: String,
        val femaleSeq: String,
        val spotanim: String,
        val activateSound: String,
    )

    private companion object {
        private const val READ_TICKS = 6
        private const val READ_PROMPT =
            "You can make out some faded words on the ancient parchment. It appears to be an " +
                "archaic invocation of the gods! Would you like to absorb its power?"
        private const val ALREADY_READ_MESSAGE =
            "You can make out some faded words on the ancient parchment. It's archaic invocation " +
                "of the gods. There is nothing more you can learn from this."
        private const val READ_WHOOSH = "synth.rt_deadeye_prayer_scroll_whoosh_01"
        private const val READ_PARTICLES = "synth.rt_deadeye_prayer_scroll_particles_01"
        private const val READ_FIRE = "synth.rt_deadeye_prayer_scroll_mystic_rigour_fire_01"
        private const val READ_END_SIZZLE = "synth.rt_deadeye_prayer_scroll_end_sizzle_03"

        private val DEADEYE =
            PrayerScroll(
                obj = "obj.deadeye_prayer_scroll",
                level = 62,
                unlockedVarbit = "varbit.prayer_deadeye_unlocked",
                upgradedActiveVarbit = "varbit.prayer_deadeye",
                baseActiveVarbit = "varbit.prayer_eagleeye",
                option = "Learn Deadeye",
                displayName = "Deadeye",
                maleSeq = "seq.human_male_prayer_scroll_read_01_deadeye",
                femaleSeq = "seq.human_female_prayer_scroll_read_02_deadeye",
                spotanim = "spotanim.vfx_human_prayer_scroll_read_01_deadeye",
                activateSound = "synth.rt_deadeye_prayer_activate",
            )
        private val MYSTIC_VIGOUR =
            PrayerScroll(
                obj = "obj.mystic_vigour_prayer_scroll",
                level = 63,
                unlockedVarbit = "varbit.prayer_mystic_vigour_unlocked",
                upgradedActiveVarbit = "varbit.prayer_mysticvigour",
                baseActiveVarbit = "varbit.prayer_mysticmight",
                option = "Learn Mystic vigour",
                displayName = "Mystic Vigour",
                maleSeq = "seq.human_male_prayer_scroll_read_01_mystic_vigour",
                femaleSeq = "seq.human_female_prayer_scroll_read_02_mystic_vigour",
                spotanim = "spotanim.vfx_human_prayer_scroll_read_02_mystic_vigour",
                activateSound = "synth.rt_mystic_vigour_activate",
            )
    }
}
