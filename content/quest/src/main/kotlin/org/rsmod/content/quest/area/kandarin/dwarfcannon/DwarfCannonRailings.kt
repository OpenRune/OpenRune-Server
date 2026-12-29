package org.rsmod.content.quest.area.kandarin.dwarfcannon

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.HAMMER
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.RAILING
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonQuest.Companion.STAGE_RAILINGS
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The stockade around Captain Lawgof's camp. */
class DwarfCannonRailings @Inject constructor(private val quest: DwarfCannonQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((railing, varbit) in RAILINGS) {
            onOpLoc1(railing) { inspectBroken(varbit) }
            onOpLocU(railing, RAILING) { inspectBroken(varbit) }
            onOpLocU(railing, HAMMER) { inspectBroken(varbit) }
        }
        onOpLoc1(FIXED) { inspectFixed(it.loc) }
        onOpLocU(FIXED, RAILING) { inspectFixed(it.loc) }
        onOpLocU(FIXED, HAMMER) {
            startDialogue {
                chatPlayer(
                    happy,
                    "That's better, the goblins won't get past this piece of fencing now.",
                )
            }
        }
    }

    private suspend fun ProtectedAccess.inspectFixed(loc: BoundLocInfo) {
        val wasBroken = loc.id != FIXED.asRSCM(RSCMType.LOC)
        startDialogue {
            if (wasBroken && player.allRailingsFixed()) {
                chatPlayer(happy, ALL_FIXED)
            } else {
                // UNVERIFIED: the line for a repaired railing while others are broken (guess).
                chatPlayer(neutral, "This part of the railing seems fine.")
            }
        }
    }

    private suspend fun ProtectedAccess.inspectBroken(varbit: String) {
        mesbox("This railing is broken and needs to be replaced.")
        if (quest.stage(player) != STAGE_RAILINGS) {
            return
        }
        if (RAILING !in inv) {
            startDialogue {
                chatPlayer(
                    neutral,
                    "I'm not going to be able to fix this without a new railing. Lawgof should " +
                        "have some spare ones.",
                )
            }
            return
        }
        mes("You attempt to replace the broken railing...")
        if (!DwarfCannonItems.hasHammer(player)) {
            mes("You will need a hammer to fix the railings.")
            return
        }
        delay(SWING_DELAY)
        while (!swing(varbit)) {
            delay(RETRY_DELAY)
        }
    }

    /** Returns false only when a strained muscle leaves the player free to try again. */
    private suspend fun ProtectedAccess.swing(varbit: String): Boolean {
        anim(
            if (HAMMER in inv) "seq.mcannon_hammer_anim" else "seq.mcannon_hammer_anim_imcando_hammer"
        )
        soundSynth("synth.anvil_4")
        delay(SWING_DELAY)
        if (statRandom("stat.crafting", FIX_LOW, FIX_HIGH, invisibleBoost = 0)) {
            fixRailing(varbit)
            return true
        }
        soundSynth(HURT_SOUNDS[random.of(HURT_SOUNDS.indices)], delay = HURT_SOUND_DELAY)
        when (random.of(1..4)) {
            1 -> {
                mes("Your arm is getting tired.")
                say("Urrrgh!")
                statSub("stat.crafting", 1, 0)
                return false
            }
            2 -> {
                mes("You wrench your back trying to handle the railings.")
                say("Gah!")
                statSub("stat.strength", 1, 0)
                return false
            }
            3 -> {
                mes("You cut yourself on the rusty old railing.")
                say("Oooch!")
                queueHit(delay = 1, type = HitType.Typeless, damage = 1)
            }
            else -> {
                mes("You accidentally crush your hand in the railing.")
                say("Ow!")
                queueHit(delay = 1, type = HitType.Typeless, damage = 2)
            }
        }
        return true
    }

    private suspend fun ProtectedAccess.fixRailing(varbit: String) {
        if (!DwarfCannonItems.useRailing(player)) {
            return
        }
        vars[varbit] = 1
        mes("This railing is now fixed.")
        if (player.allRailingsFixed()) {
            startDialogue { chatPlayer(happy, ALL_FIXED) }
        }
    }

    private companion object {
        const val FIXED = "loc.mcannon_dwarf_railing_fixed"
        const val ALL_FIXED = "I've fixed all these railings now."
        const val SWING_DELAY = 2
        const val RETRY_DELAY = 4
        const val FIX_LOW = 60
        const val FIX_HIGH = 150
        const val HURT_SOUND_DELAY = 20
        val HURT_SOUNDS =
            listOf(
                "synth.human_hit_1",
                "synth.human_hit_2",
                "synth.human_hit_3",
                "synth.human_hit_4",
            )
    }
}
