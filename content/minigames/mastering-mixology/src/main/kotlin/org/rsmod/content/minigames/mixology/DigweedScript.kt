package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal const val DIGWEED_OBJ = "obj.mm_lab_special_herb"

internal object DigweedRules {
    const val DUE_MIN = 3
    const val DUE_MAX = 17
    const val LIFE_TICKS = 33

    fun canSchedule(
        ordersSinceHerb: Int,
        threshold: Int,
        anyMature: Boolean,
        due: Int,
        carriesDigweed: Boolean,
    ): Boolean = ordersSinceHerb >= threshold && !anyMature && due == 0 && !carriesDigweed
}

internal sealed interface DigweedMix {
    data object Already : DigweedMix

    data object Failed : DigweedMix

    data class Mixed(val potion: ItemServerType) : DigweedMix
}

internal fun Player.hasMatureHerb(): Boolean =
    MixologyHerbPatches.ALL.any { mixologyVar(it.readyVarbit) != 0 }

internal fun Player.scheduleDigweed(random: GameRandom): Boolean {
    val allowed =
        DigweedRules.canSchedule(
            ordersSinceHerb = mixologyVar(HandIns.ORDERS_SINCE_HERB_VARBIT),
            threshold = digweedThreshold,
            anyMature = hasMatureHerb(),
            due = digweedDue,
            carriesDigweed = inv.count(DIGWEED_OBJ) > 0,
        )
    if (!allowed) {
        return false
    }
    digweedDue = random.of(DigweedRules.DUE_MIN, DigweedRules.DUE_MAX)
    softTimer(MixologyTimers.DIGWEED, 1)
    return true
}

internal fun Player.clearDigweedState() {
    clearSoftTimer(MixologyTimers.DIGWEED)
    for (patch in MixologyHerbPatches.ALL) {
        setMixologyVar(patch.readyVarbit, 0)
    }
    digweedDue = 0
    digweedLife = 0
}

internal fun Player.collectDigweed(patch: HerbPatch): Boolean {
    val result = invTransaction(inv) { add(select(inv), DIGWEED_OBJ.asRSCM(RSCMType.OBJ), 1) }
    if (!result.success) {
        return false
    }
    if (mixologyVar(patch.readyVarbit) != 0) {
        setMixologyVar(patch.readyVarbit, 0)
        digweedLife = 0
    }
    return true
}

internal fun Player.mixDigweed(digweedSlot: Int, potionSlot: Int): DigweedMix {
    val digweed = inv[digweedSlot] ?: return DigweedMix.Failed
    val potion = inv[potionSlot] ?: return DigweedMix.Failed
    if (digweed.id != DIGWEED_OBJ.asRSCM(RSCMType.OBJ)) {
        return DigweedMix.Failed
    }
    val type = ServerCacheManager.getItem(potion.id) ?: return DigweedMix.Failed
    if (MixologyPotions.hasDigweed(potion)) {
        return DigweedMix.Already
    }
    val improved = MixologyPotions.withDigweed(potion, true)
    val result =
        invTransaction(inv) {
            val target = select(inv)
            delete(target, digweed.id, 1, slot = digweedSlot)
            delete(target, potion.id, 1, slot = potionSlot)
            add(target, improved.id, 1, vars = improved.vars, slot = potionSlot)
        }
    return if (result.success) DigweedMix.Mixed(type) else DigweedMix.Failed
}

class DigweedSpawnHook @Inject constructor(private val random: GameRandom) : HandInHook {
    override fun afterHandIn(player: Player) {
        player.scheduleDigweed(random)
    }
}

class DigweedModule : PluginModule() {
    override fun bind() {
        addSetBinding<HandInHook>(DigweedSpawnHook::class.java)
    }
}

class DigweedScript @Inject constructor(private val random: GameRandom) : PluginScript() {
    override fun ScriptContext.startup() {
        for (patch in MixologyHerbPatches.ALL) {
            onOpLoc1(patch.loc) { collect(patch) }
        }
        for (row in MixologyPotions.rows()) {
            onOpHeldU(DIGWEED_OBJ, row.unfinished) { mix(it.firstSlot, it.secondSlot) }
            val finished = MixologyPotions.finishedOf(row.unfinished) ?: continue
            onOpHeldU(DIGWEED_OBJ, finished) { mix(it.firstSlot, it.secondSlot) }
        }
        onPlayerSoftTimer(MixologyTimers.DIGWEED) { tick(player) }
    }

    private suspend fun ProtectedAccess.collect(patch: HerbPatch) {
        if (!player.inv.hasFreeSpace()) {
            mes(NO_SPACE)
            return
        }
        arriveDelay()
        anim(COLLECT_SEQ)
        delay(1)
        player.setMixologyVar(BUSY_VARBIT, 1)
        try {
            soundSynth(COLLECT_SYNTH, delay = COLLECT_SYNTH_DELAY)
            delay(1)
        } finally {
            player.setMixologyVar(BUSY_VARBIT, 0)
        }
        if (player.collectDigweed(patch)) {
            mes(COLLECTED, ChatType.Spam)
        } else {
            mes(NO_SPACE)
        }
    }

    private fun ProtectedAccess.mix(digweedSlot: Int, potionSlot: Int) {
        when (val result = player.mixDigweed(digweedSlot, potionSlot)) {
            DigweedMix.Already -> mes(ALREADY_IMPROVED)
            DigweedMix.Failed -> Unit
            is DigweedMix.Mixed -> {
                anim(MIX_SEQ)
                soundSynth(MIX_SYNTH)
                val colour =
                    player.chatMesColorTag(
                        MixologyPastes.POTION_COLOUR_OPAQUE,
                        MixologyPastes.POTION_COLOUR_TRANSPARENT,
                    )
                mes(
                    "You mix the digweed into the $colour${result.potion.name}</col>, " +
                        "drastically improving its quality!"
                )
            }
        }
    }

    private fun tick(player: Player) {
        if (player.digweedDue > 0) {
            player.digweedDue -= 1
            if (player.digweedDue == 0) {
                mature(player)
            }
        } else if (player.digweedLife > 0) {
            player.digweedLife -= 1
            if (player.digweedLife == 0) {
                wither(player)
            }
        }
        if (player.digweedDue == 0 && player.digweedLife == 0) {
            player.clearSoftTimer(MixologyTimers.DIGWEED)
        }
    }

    private fun mature(player: Player) {
        val patch = MixologyHerbPatches.ALL[random.of(MixologyHerbPatches.ALL.size)]
        player.setMixologyVar(patch.readyVarbit, 1)
        val colour = player.chatMesColorTag(GREEN_OPAQUE, GREEN_TRANSPARENT)
        player.mes("${colour}A herb to the ${patch.direction} has matured...")
        player.soundSynth(HERB_SYNTH)
        player.setMixologyVar(HandIns.ORDERS_SINCE_HERB_VARBIT, 0)
        player.digweedThreshold = DigweedThreshold.roll(player.stat("stat.herblore"), random::of)
        player.digweedLife = DigweedRules.LIFE_TICKS
    }

    private fun wither(player: Player) {
        for (patch in MixologyHerbPatches.ALL) {
            player.setMixologyVar(patch.readyVarbit, 0)
        }
        val colour = player.chatMesColorTag(RED_OPAQUE, RED_TRANSPARENT)
        player.mes("${colour}The matured herb has died.", ChatType.Spam)
        player.soundSynth(HERB_SYNTH)
    }

    private companion object {
        const val BUSY_VARBIT = "varbit.busy"
        const val COLLECT_SEQ = "seq.picking_low_short"
        const val COLLECT_SYNTH = "synth.pick"
        const val COLLECT_SYNTH_DELAY = 15
        const val HERB_SYNTH = "synth.farming_sprinkle"
        const val MIX_SEQ = "seq.human_herbing_vial"
        const val MIX_SYNTH = "synth.grind"
        const val GREEN_OPAQUE = "06600c"
        const val GREEN_TRANSPARENT = "229628"
        const val RED_OPAQUE = "e00a19"
        const val RED_TRANSPARENT = "ff3045"
        const val COLLECTED = "You collect a handful of digweed."
        const val NO_SPACE = "You don't have enough inventory space to do that."
        const val ALREADY_IMPROVED = "This potion has already been improved with digweed."
    }
}
