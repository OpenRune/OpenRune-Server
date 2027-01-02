package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.enums.MmHerbPasteEnums
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.herblore.HerbloreUnfinishedRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal data class Refinable(val pasteObj: Int, val amount: Int)

internal enum class RefineResult {
    Refined,
    NothingToRefine,
    NoSpace,
}

internal sealed interface DepositResult {
    data object NoPaste : DepositResult

    data object Full : DepositResult

    data class Deposited(val amounts: List<Int>) : DepositResult
}

internal object Refining {
    const val REFINE_XP = 6.0
    const val HOPPER_CAPACITY = 3_000

    fun recipes(): Map<Int, Refinable> {
        val recipes = HashMap<Int, Refinable>()
        for ((herb, paste) in MmHerbPasteEnums.mm_herb_paste_type) {
            val amount = MmHerbPasteEnums.mm_herb_paste_amount[herb] ?: continue
            if (paste == null) continue
            recipes[herb.id] = Refinable(paste.id, amount)
        }
        for (row in HerbloreUnfinishedRow.all()) {
            val recipe = recipes[row.input.id] ?: continue
            recipes.putIfAbsent(row.output.id, recipe)
        }
        return recipes
    }
}

internal fun Player.refineOne(recipes: Map<Int, Refinable>): RefineResult {
    val slot = inv.objs.indexOfFirst { it != null && recipes.containsKey(it.id) }
    if (slot < 0) {
        return RefineResult.NothingToRefine
    }
    val obj = inv.objs[slot] ?: return RefineResult.NothingToRefine
    val recipe = recipes.getValue(obj.id)
    val result =
        invTransaction(inv) {
            val target = select(inv)
            delete(target, obj.id, 1, slot = slot)
            add(target, recipe.pasteObj, recipe.amount)
        }
    if (!result.success) {
        return RefineResult.NoSpace
    }
    TrainingXpSource.note(this, "herblore:mixology_refine")
    statAdvance("stat.herblore", Refining.REFINE_XP)
    return RefineResult.Refined
}

internal fun Player.depositPaste(): DepositResult {
    val carried = MixologyPastes.ALL.map { inv.physicalCount(it.obj) }
    if (carried.all { it == 0 }) {
        return DepositResult.NoPaste
    }
    val amounts =
        MixologyPastes.ALL.mapIndexed { index, paste ->
            val room = Refining.HOPPER_CAPACITY - mixologyVar(paste.availableVarbit)
            minOf(carried[index], room).coerceAtLeast(0)
        }
    if (amounts.all { it == 0 }) {
        return DepositResult.Full
    }
    val result =
        invTransaction(inv) {
            val target = select(inv)
            for ((index, paste) in MixologyPastes.ALL.withIndex()) {
                if (amounts[index] > 0) {
                    delete(target, pasteId(paste), amounts[index])
                }
            }
        }
    if (!result.success) {
        return DepositResult.Full
    }
    for ((index, paste) in MixologyPastes.ALL.withIndex()) {
        if (amounts[index] > 0) {
            setMixologyVar(paste.availableVarbit, mixologyVar(paste.availableVarbit) + amounts[index])
        }
    }
    return DepositResult.Deposited(amounts)
}

private fun pasteId(paste: Paste): Int = paste.obj.asRSCM(RSCMType.OBJ)

class RefinerScript @Inject constructor() : PluginScript() {
    private lateinit var recipes: Map<Int, Refinable>

    override fun ScriptContext.startup() {
        recipes = Refining.recipes()

        onOpLoc1(MILL) { operate() }
        for (id in recipes.keys) {
            val item = ServerCacheManager.getItem(id) ?: continue
            onOpLocU(MILL, item) { operate() }
        }
        onPlayerSoftTimer(MixologyTimers.REFINER) { refineTick(player) }

        onOpLoc1(HOPPER) { deposit() }
        for (paste in MixologyPastes.ALL) {
            onOpLocU(HOPPER, paste.obj) { deposit() }
        }
    }

    private suspend fun ProtectedAccess.operate() {
        if (!requireMachineAccess()) {
            return
        }
        arriveDelay()
        when (player.refineOne(recipes)) {
            RefineResult.Refined -> {
                anim(MILL_SEQ)
                player.refineOrigin = player.coords
                softTimer(MixologyTimers.REFINER, REFINE_TICKS, afterInteractions = true)
            }
            RefineResult.NothingToRefine -> {
                player.clearSoftTimer(MixologyTimers.REFINER)
                mes(NOTHING_TO_REFINE)
            }
            RefineResult.NoSpace -> {
                player.clearSoftTimer(MixologyTimers.REFINER)
                mes(NO_SPACE)
            }
        }
    }

    private fun refineTick(player: Player) {
        if (player.coords != player.refineOrigin) {
            player.clearSoftTimer(MixologyTimers.REFINER)
            return
        }
        when (player.refineOne(recipes)) {
            RefineResult.Refined -> player.anim(MILL_SEQ)
            else -> player.clearSoftTimer(MixologyTimers.REFINER)
        }
    }

    private suspend fun ProtectedAccess.deposit() {
        if (!requireMachineAccess()) {
            return
        }
        arriveDelay()
        when (val result = player.depositPaste()) {
            DepositResult.NoPaste -> mesbox(NO_PASTE)
            DepositResult.Full -> mesbox(HOPPER_FULL)
            is DepositResult.Deposited -> {
                anim(HOPPER_SEQ)
                soundSynth(HOPPER_SYNTH)
                mesbox(depositedText(result.amounts))
            }
        }
    }

    private fun depositedText(amounts: List<Int>): String {
        val lines =
            amounts.mapIndexedNotNull { index, amount ->
                if (amount > 0) "${"%,d".format(amount)} ${PASTE_NAMES[index]}" else null
            }
        return (listOf(DEPOSITED) + lines).joinToString("<br>")
    }

    private companion object {
        const val MILL = "loc.mm_lab_mill"
        const val HOPPER = "loc.mm_lab_hopper"
        const val MILL_SEQ = "seq.human_alchemy01_mill01_interact01"
        const val HOPPER_SEQ = "seq.human_alchemy01_hopper01_interact01"
        const val HOPPER_SYNTH = "synth.put_down"
        const val REFINE_TICKS = 2

        const val NOTHING_TO_REFINE = "You have nothing that can be refined."
        const val NO_SPACE = "You don't have enough inventory space."
        const val DEPOSITED = "You deposit the following into the mixer:"
        const val HOPPER_FULL = "The mixer can't hold any more of the paste you're carrying."
        const val NO_PASTE = "You'll need some Mox, Aga or Lyre paste to deposit here."

        val PASTE_NAMES = listOf("Mox paste", "Aga paste", "Lye paste")
    }
}
