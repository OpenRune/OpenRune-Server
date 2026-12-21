package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.output.locAnimSpecific
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal sealed interface VesselResult {
    data object Empty : VesselResult

    data class LevelTooLow(val required: Int) : VesselResult

    data class Missing(val shortfalls: List<Int>) : VesselResult

    data object NoSpace : VesselResult

    data class Taken(val potion: ItemServerType, val previousSlots: List<Int>) : VesselResult
}

internal object MixerFormulas {
    const val PASTE_PER_LETTER = 10
    const val SLOT_COUNT = 3

    fun shift(slots: List<Int>, letter: Int): List<Int> = listOf(letter, slots[0], slots[1])

    fun potionIndex(slots: List<Int>, rates: List<PotionRates>): Int {
        if (slots.size != SLOT_COUNT || slots.any { it == 0 }) {
            return 0
        }
        val mox = slots.count { it == MixologyPastes.MOX.letter }
        val aga = slots.count { it == MixologyPastes.AGA.letter }
        val lye = slots.count { it == MixologyPastes.LYE.letter }
        return rates.firstOrNull { it.mox == mox && it.aga == aga && it.lye == lye }?.index ?: 0
    }
}

internal fun Player.mixerSlots(): List<Int> = MixologyPotions.MIXER_SLOT_VARBITS.map(::mixologyVar)

internal fun Player.setMixerSlots(slots: List<Int>) {
    for ((slot, varbit) in MixologyPotions.MIXER_SLOT_VARBITS.withIndex()) {
        setMixologyVar(varbit, slots[slot])
    }
}

internal fun Player.pullLever(letter: Int): List<Int> {
    val previous = mixerSlots()
    val next = MixerFormulas.shift(previous, letter)
    setMixerSlots(next)
    val ready = MixerFormulas.potionIndex(next, MixologyPotions.rates())
    if (next.last() != 0) {
        vesselReady = ready
    }
    return previous
}

internal fun Player.takeFromVessel(): VesselResult {
    val index = vesselReady
    if (index == 0) {
        return VesselResult.Empty
    }
    val slots = mixerSlots()
    val rates = MixologyPotions.rates()
    if (MixerFormulas.potionIndex(slots, rates) != index) {
        return VesselResult.Empty
    }
    val unfinished = MixologyPotions.unfinishedOfIndex(index) ?: return VesselResult.Empty
    val required = MixologyPotions.levelOf(unfinished)
    if (stat("stat.herblore") < required) {
        return VesselResult.LevelTooLow(required)
    }
    val rate = rates.first { it.index == index }
    val needs =
        listOf(rate.mox, rate.aga, rate.lye).map { it * MixerFormulas.PASTE_PER_LETTER }
    val shortfalls =
        MixologyPastes.ALL.mapIndexed { i, paste ->
            (needs[i] - mixologyVar(paste.availableVarbit)).coerceAtLeast(0)
        }
    if (shortfalls.any { it > 0 }) {
        return VesselResult.Missing(shortfalls)
    }
    val result = invTransaction(inv) { add(select(inv), unfinished.id, 1) }
    if (!result.success) {
        return VesselResult.NoSpace
    }
    for ((i, paste) in MixologyPastes.ALL.withIndex()) {
        setMixologyVar(paste.availableVarbit, mixologyVar(paste.availableVarbit) - needs[i])
    }
    setMixerSlots(List(MixerFormulas.SLOT_COUNT) { 0 })
    return VesselResult.Taken(unfinished, slots)
}

class MixerScript @Inject constructor(private val locs: LabLocs) : PluginScript() {
    override fun ScriptContext.startup() {
        for (lever in MixologyLevers.ALL) {
            val leverSeq = lever.seq.asRSCM(RSCMType.SEQ)
            onOpLoc1(lever.loc) { pull(lever.paste, it.loc, leverSeq) }
        }
        onOpLoc1(VESSEL) { takeFrom() }
    }

    private suspend fun ProtectedAccess.pull(paste: Paste, loc: BoundLocInfo, leverSeq: Int) {
        if (!requireMachineAccess()) {
            return
        }
        arriveDelay()
        val readyBefore = player.vesselReady
        val previous = player.pullLever(paste.letter)
        anim(LEVER_PLAYER_SEQ)
        soundSynth(LEVER_SYNTH, delay = LEVER_SYNTH_DELAY)
        player.locAnimSpecific(loc, leverSeq)
        animateMixers(player, previous, player.mixerSlots())
        if (player.vesselReady != readyBefore) {
            locs.animate(player, MixologyPotions.VESSEL_COORDS, VESSEL_FILLING)
        }
    }

    private fun animateMixers(player: Player, from: List<Int>, to: List<Int>) {
        for (slot in to.indices) {
            val seq = MixologyPotions.mixerSeq(from[slot], to[slot]) ?: continue
            locs.animate(player, MixologyPotions.MIXER_COORDS[slot], seq)
        }
    }

    private suspend fun ProtectedAccess.takeFrom() {
        if (!requireMachineAccess()) {
            return
        }
        arriveDelay()
        if (player.vesselReady == 0) {
            mesbox(EMPTY)
            return
        }
        anim(TAKE_SEQ)
        delay(1)
        when (val result = player.takeFromVessel()) {
            VesselResult.Empty -> mesbox(EMPTY)
            is VesselResult.LevelTooLow ->
                mesbox("You need a Herblore level of ${result.required} to mix that potion.")
            is VesselResult.Missing -> mesbox(missingText(result.shortfalls))
            VesselResult.NoSpace -> mes(NO_SPACE)
            is VesselResult.Taken -> {
                soundSynth(TAKE_SYNTH)
                locs.animate(player, MixologyPotions.VESSEL_COORDS, VESSEL_EMPTYING)
                animateMixers(player, result.previousSlots, player.mixerSlots())
                val colour =
                    player.chatMesColorTag(
                        MixologyPastes.POTION_COLOUR_OPAQUE,
                        MixologyPastes.POTION_COLOUR_TRANSPARENT,
                    )
                mes("You collect some $colour${result.potion.name}</col> from the mixing vessel.")
                delay(1)
                player.vesselReady = 0
            }
        }
    }

    private fun missingText(shortfalls: List<Int>): String {
        val lines =
            shortfalls.mapIndexedNotNull { i, short ->
                if (short > 0) "${"%,d".format(short)} ${REAGENT_NAMES[i]}" else null
            }
        return (listOf(MISSING) + lines).joinToString("<br>")
    }

    private companion object {
        const val VESSEL = "loc.mm_lab_vessel"
        const val LEVER_PLAYER_SEQ = "seq.human_alchemy01_lever01_interact01"
        const val LEVER_SYNTH = "synth.lever"
        const val LEVER_SYNTH_DELAY = 2
        const val TAKE_SEQ = "seq.human_pickuptable_walkmerge"
        const val TAKE_SYNTH = "synth.pick2"
        const val VESSEL_FILLING = "seq.machinery_alchemy01_vessel01_filling01"
        const val VESSEL_EMPTYING = "seq.machinery_alchemy01_vessel01_emptying01"

        const val EMPTY = "The mixing vessel is currently empty."
        const val MISSING =
            "You don't currently have enough reagents to mix that potion. You<br>are missing the " +
                "following:"
        const val NO_SPACE = "You don't have enough inventory space."

        val REAGENT_NAMES = listOf("Mox", "Aga", "Lye")
    }
}
