package org.rsmod.content.skills.magic.telegrab

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.config.Constants
import org.rsmod.api.player.hook.PlayerObjTakeValidator
import org.rsmod.api.player.interact.ObjInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApObjT
import org.rsmod.api.script.onOpObjT
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.game.obj.Obj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

object TelekineticGrab {
    const val SPELL_OBJ = "obj.33_tele_grab"
    const val CAST_SEQ = "seq.human_casttelegrab"
    const val CAST_SPOTANIM = "spotanim.telegrab_casting"
    const val CAST_SPOTANIM_HEIGHT = 92
    const val CAST_SOUND = "synth.telegrab_cast_and_fire"
    const val TRAVEL_SPOTANIM = "spotanim.telegrab_travel"
    const val IMPACT_SPOTANIM = "spotanim.telegrab_impact"
    const val IMPACT_SOUND = "synth.telegrab_hit"
    const val IMPACT_SOUND_RADIUS = 10
}

class TelekineticGrabScript
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val runes: MagicRuneManager,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val takeValidator: PlayerObjTakeValidator,
    private val objInteractions: ObjInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onApObjT(TELEGRAB) {
            if (!isWithinDistance(it.obj.coords, CAST_RANGE)) {
                apRange(CAST_RANGE)
                return@onApObjT
            }
            grab(it.obj)
        }
        onOpObjT(TELEGRAB) { grab(it.obj) }
    }

    private suspend fun ProtectedAccess.grab(obj: Obj) {
        val spellObj = checkNotNull(ServerCacheManager.getItem(TelekineticGrab.SPELL_OBJ)) { "No item for spell: ${TelekineticGrab.SPELL_OBJ}" }
        val spell = checkNotNull(spells.getObjSpell(spellObj)) { "No spell for item: ${TelekineticGrab.SPELL_OBJ}" }
        val type = ServerCacheManager.getItem(obj.type) ?: return
        if (objInteractions.hasScriptedTake(obj, type)) {
            mes(Constants.dm_default)
            return
        }
        val denial = takeValidator.validate(player, obj, type)
        if (denial != null) {
            mes(denial)
            return
        }
        if (!player.hasRoomFor(obj.type, obj.count)) {
            mes(Constants.dm_take_invspace)
            return
        }
        if (!runes.canCastSpell(player, spell)) {
            return
        }
        if (runes.attemptCast(player, spell).isFailure()) {
            return
        }
        faceSquare(obj.coords)
        anim(TelekineticGrab.CAST_SEQ)
        spotanim(TelekineticGrab.CAST_SPOTANIM, height = TelekineticGrab.CAST_SPOTANIM_HEIGHT)
        soundSynth(TelekineticGrab.CAST_SOUND)
        TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
        statAdvance(MAGIC, spell.castXp)
        val travel = SpotanimType(TelekineticGrab.TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val proj = worldRepo.projAnim(player, obj.coords, travel, TRAVEL_TYPE)
        spotanimMap(
            worldRepo,
            TelekineticGrab.IMPACT_SPOTANIM,
            obj.coords,
            height = IMPACT_HEIGHT,
            delay = proj.clientCycles,
        )
        soundArea(worldRepo, obj.coords, TelekineticGrab.IMPACT_SOUND, delay = IMPACT_SOUND_DELAY, radius = TelekineticGrab.IMPACT_SOUND_RADIUS)
        delay(proj.clientCycles / CLIENT_CYCLES_PER_TICK)
        take(obj)
    }

    private fun ProtectedAccess.take(obj: Obj) {
        when (
            player.grabInto(obj.type, obj.count) {
                objRepo.del(obj, actorCharacterId = player.characterId)
            }
        ) {
            GrabResult.Grabbed -> Unit
            GrabResult.NoRoom -> mes(Constants.dm_take_invspace)
            GrabResult.Gone -> mes(Constants.dm_take_taken)
        }
    }

    private companion object {
        const val TELEGRAB = "component.magic_spellbook:telegrab"
        const val MAGIC = "stat.magic"
        const val TRAVEL_TYPE = "projanim.telegrab"
        const val IMPACT_HEIGHT = 20
        const val IMPACT_SOUND_DELAY = 3
        const val CAST_RANGE = 10
        const val CLIENT_CYCLES_PER_TICK = 30
    }
}
