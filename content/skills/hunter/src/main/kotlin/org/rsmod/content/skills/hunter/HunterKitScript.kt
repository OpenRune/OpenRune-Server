package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.enums.HunterEnums.hunter_kit_contents
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HunterKitScript
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val areas: AreaChecker,
) : PluginScript() {
    private val contents = hunter_kit_contents.values.filterNotNull().map { it.internalName }

    override fun ScriptContext.startup() {
        onIfOverlayButton(SPELL) { cast() }
        onOpHeld1(KIT) { open(it.slot) }
    }

    private suspend fun ProtectedAccess.cast() {
        val spellObj = checkNotNull(ServerCacheManager.getItem(SPELL_OBJ)) { "No item for spell: $SPELL_OBJ" }
        val spell = checkNotNull(spells.getObjSpell(spellObj)) { "No spell for item: $SPELL_OBJ" }
        if (KIT in inv || contents.all { it in inv }) {
            mes("Why do you want to create a kit? You already have all the Hunter equipment it contains.")
            return
        }
        if (inv.freeSpace() == 0) {
            // UNVERIFIED: the message with no free slot for the kit (guess).
            mes("You don't have enough inventory space.")
            return
        }
        if (runes.attemptCast(player, spell).isFailure()) return
        anim(CAST_SEQ)
        spotanim(CAST_SPOTANIM, height = CAST_SPOTANIM_HEIGHT)
        // UNVERIFIED: the sound of the cast (Leagues capture only).
        soundSynth(CAST_SYNTH)
        // UNVERIFIED: the runes, XP and kit on the tick of the cast (Leagues capture only).
        TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
        statAdvance(MAGIC, spell.castXp)
        invAdd(inv, KIT)
        delay(CAST_TICKS)
    }

    private fun ProtectedAccess.open(slot: Int) {
        if (areas.inArea(ENTRANA, coords)) {
            mes("Some forms of Hunter gear are not appreciated by the monks.")
            return
        }
        // UNVERIFIED: 8 free slots to open the kit, and the message (guess).
        if (inv.freeSpace() < contents.size - 1) {
            mes("You need ${contents.size - 1} free inventory spaces to open the kit.")
            return
        }
        val opened =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, KIT.asRSCM(RSCMType.OBJ), 1, slot)
                for (item in contents) add(target, item.asRSCM(RSCMType.OBJ), 1)
            }
        if (opened.failure) return
        // UNVERIFIED: the sound of opening the kit (Leagues capture only).
        soundSynth(OPEN_SYNTH)
    }

    private companion object {
        const val SPELL = "component.magic_spellbook:hunter_kit"
        const val SPELL_OBJ = "obj.71_hunter_kit"

        // UNVERIFIED: the outline inside which a Hunter kit stays shut (guess).
        const val ENTRANA = "area.entrana"
        const val KIT = "obj.dream_hunter_box"
        const val MAGIC = "stat.magic"
        const val CAST_SEQ = "seq.dream_player_hunter_box_spell"
        const val CAST_SPOTANIM = "spotanim.dream_hunter_spell_spotanim"
        const val CAST_SPOTANIM_HEIGHT = 62
        const val CAST_SYNTH = "synth.lunar_hunter_kit"
        const val OPEN_SYNTH = "synth.lunar_hunter_kit_inv"
        const val CAST_TICKS = 3
    }
}
