package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import java.util.IdentityHashMap
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.output.projAnimSpecific
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

fun interface HandInHook {
    fun afterHandIn(player: Player)
}

class HandInModule : PluginModule() {
    override fun bind() {
        newSetBinding<HandInHook>()
    }
}

internal data class PlannedPotion(val slot: Int, val obj: InvObj)

internal class HandInPlan(val handIn: HandIn, val potions: List<PlannedPotion>)

internal data class HandInCommit(val gained: Resin, val now: Resin)

internal object HandIns {
    const val TOTAL_ORDERS_VARP = "varp.total_mixology_orders"
    const val ORDERS_SINCE_HERB_VARBIT = "varbit.mm_orders_since_herb"
}

internal fun Player.currentOrders(): List<Order> =
    MixologyPotions.ORDER_TYPE_VARBITS.indices.map { slot ->
        Order(
            mixologyVar(MixologyPotions.ORDER_TYPE_VARBITS[slot]),
            mixologyVar(MixologyPotions.ORDER_MODIFIER_VARBITS[slot]),
        )
    }

internal fun Player.planHandIn(): HandInPlan? {
    val carried = ArrayList<CarriedPotion>()
    val planned = IdentityHashMap<CarriedPotion, PlannedPotion>()
    for ((slot, obj) in inv.objs.withIndex()) {
        obj ?: continue
        val type = ServerCacheManager.getItem(obj.id) ?: continue
        val index = MixologyPotions.indexOfFinished(type) ?: continue
        val potion =
            CarriedPotion(index, MixologyPotions.modifierOf(obj), MixologyPotions.hasDigweed(obj))
        carried += potion
        planned[potion] = PlannedPotion(slot, obj)
    }
    val deposits = OrderFormulas.match(currentOrders(), carried)
    if (deposits.isEmpty()) {
        return null
    }
    val rates = MixologyPotions.rates().associateBy { it.index }
    val handIn = OrderFormulas.handIn(deposits, rates::getValue)
    return HandInPlan(handIn, deposits.map { planned.getValue(it.potion) })
}

internal fun Player.commitHandIn(plan: HandInPlan): HandInCommit? {
    if (plan.potions.any { inv.objs.getOrNull(it.slot) != it.obj }) {
        return null
    }
    val result =
        invTransaction(inv) {
            val target = select(inv)
            for (potion in plan.potions) {
                delete(target, potion.obj.id, 1, slot = potion.slot)
            }
        }
    if (!result.success) {
        return null
    }
    val gained = plan.handIn.resin
    val gains = listOf(gained.mox, gained.aga, gained.lye)
    val totals =
        MixologyPastes.ALL.mapIndexed { i, paste ->
            val total = (mixologyVar(paste.resinVarp).toLong() + gains[i]).coerceAtMost(MAX_VAR)
            setMixologyVar(paste.resinVarp, total.toInt())
            total.toInt()
        }
    if (plan.handIn.ordersFilled > 0) {
        val orders = mixologyVar(HandIns.TOTAL_ORDERS_VARP).toLong() + 1
        setMixologyVar(HandIns.TOTAL_ORDERS_VARP, orders.coerceAtMost(MAX_VAR).toInt())
    }
    return HandInCommit(gained, Resin(totals[0], totals[1], totals[2]))
}

internal fun Player.zeroOrders() {
    for (slot in MixologyPotions.ORDER_TYPE_VARBITS.indices.reversed()) {
        setMixologyVar(MixologyPotions.ORDER_MODIFIER_VARBITS[slot], 0)
        setMixologyVar(MixologyPotions.ORDER_TYPE_VARBITS[slot], 0)
    }
}

internal fun Player.redrawOrders(random: (bound: Int) -> Int) {
    zeroOrders()
    val orders = OrderFormulas.drawAll(MixologyPotions.candidates(), stat("stat.herblore"), random)
    for ((slot, order) in orders.withIndex()) {
        setMixologyVar(MixologyPotions.ORDER_MODIFIER_VARBITS[slot], order.modifier)
        setMixologyVar(MixologyPotions.ORDER_TYPE_VARBITS[slot], order.type)
    }
}

internal fun Player.depositText(deposit: Deposit): String {
    val unfinished = checkNotNull(MixologyPotions.unfinishedOfIndex(deposit.potion.index))
    val name = checkNotNull(MixologyPotions.finishedOf(unfinished)).name
    val tag =
        chatMesColorTag(
            MixologyPastes.POTION_COLOUR_OPAQUE,
            MixologyPastes.POTION_COLOUR_TRANSPARENT,
        )
    val suffix =
        if (deposit.order != null) " and fulfil an order." else ", but fail to fulfil an order."
    return "You deposit some $tag$name</col>$suffix"
}

internal fun Player.rewardText(commit: HandInCommit): String {
    fun part(resin: Resin) =
        MixologyPastes.ALL.zip(listOf(resin.mox, resin.aga, resin.lye)).joinToString("/") {
            (paste, amount) ->
            "${chatMesColorTag(paste.opaqueColour, paste.transparentColour)}${"%,d".format(amount)}</col>"
        }
    return "You are rewarded ${part(commit.gained)}. You now have ${part(commit.now)}."
}

internal fun chatterText(gained: Resin): String {
    val parts =
        MixologyPastes.ALL.zip(listOf(gained.mox, gained.aga, gained.lye)).zip(CHATTER_NAMES)
    return parts
        .filter { (entry, _) -> entry.second > 0 }
        .joinToString("") { (entry, name) ->
            val (paste, amount) = entry
            "${if (paste == MixologyPastes.MOX) "" else CHATTER_GAP}" +
                "<col=${paste.chatterColour}>+${"%,d".format(amount)} $name</col>"
        }
}

private val CHATTER_NAMES = listOf("Mox", "Aga", "Lye")
private const val CHATTER_GAP = "   "
private const val MAX_VAR = Int.MAX_VALUE.toLong()

class OrderScript
@Inject
constructor(
    private val random: GameRandom,
    private val npcRepo: NpcRepository,
    private val worldQueues: WorldQueueList,
    private val hooks: Set<@JvmSuppressWildcards HandInHook>,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(CONVEYOR) { fulfil() }
    }

    private suspend fun ProtectedAccess.fulfil() {
        if (!requireMachineAccess()) {
            return
        }
        arriveDelay()
        val plan = player.planHandIn()
        if (plan == null) {
            mesbox(NO_POTIONS)
            return
        }
        val commit = player.commitHandIn(plan) ?: return
        val handIn = plan.handIn
        for (deposit in handIn.deposits) {
            mes(player.depositText(deposit))
        }
        mes(player.rewardText(commit))
        player.redrawOrders(random::of)
        val sinceHerb = player.mixologyVar(HandIns.ORDERS_SINCE_HERB_VARBIT)
        player.setMixologyVar(HandIns.ORDERS_SINCE_HERB_VARBIT, sinceHerb + 1)
        anim(PICKUP_SEQ)
        player.projAnimSpecific(conveyorProjectile(handIn.deposits.first().potion.index))
        soundSynth(DEPOSIT_SYNTH, delay = DEPOSIT_SYNTH_DELAY)
        if (handIn.ordersFilled > 0) {
            soundSynth(FILLED_SYNTH, delay = FILLED_SYNTH_DELAY)
        }
        TrainingXpSource.note(player, "herblore:mixology_order")
        statAdvance("stat.herblore", handIn.xp)
        showChatter(commit.gained)
        for (hook in hooks) {
            hook.afterHandIn(player)
        }
    }

    private fun conveyorProjectile(index: Int): ProjAnim =
        ProjAnim(
            spotanim = MixologyPotions.conveyorProjectile(index).asRSCM(RSCMType.SPOTANIM),
            startHeight = PROJ_HEIGHT,
            endHeight = PROJ_HEIGHT,
            startTime = PROJ_START,
            endTime = PROJ_END,
            angle = 0,
            progress = 0,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = CONVEYOR_START,
            endCoord = CONVEYOR_END,
        )

    // UNVERIFIED: whether live shows the chatter only to its owner; overhead chat here is public.
    private fun showChatter(gained: Resin) {
        val text = chatterText(gained)
        val npc = Npc(CHATTER_NPC, CONVEYOR_START)
        npc.respawns = false
        npcRepo.add(npc, CHATTER_TICKS)
        npc.noneMode()
        worldQueues.add(1) {
            if (npc.isSlotAssigned) {
                npc.say(text)
            }
        }
    }

    private companion object {
        const val CONVEYOR = "loc.mm_lab_conveyor"
        const val CHATTER_NPC = "npc.mm_lab_conveyor_chatter"
        const val PICKUP_SEQ = "seq.human_pickuptable_walkmerge"
        const val DEPOSIT_SYNTH = "synth.put_down"
        const val DEPOSIT_SYNTH_DELAY = 15
        const val FILLED_SYNTH = "synth.herblore_order_ready_bell"
        const val FILLED_SYNTH_DELAY = 20
        const val CHATTER_TICKS = 10
        const val PROJ_HEIGHT = 120
        const val PROJ_START = 10
        const val PROJ_END = 120
        const val NO_POTIONS = "You're not carrying any finished potions."

        val CONVEYOR_START = CoordGrid(1394, 9331, 0)
        val CONVEYOR_END = CoordGrid(1394, 9333, 0)
    }
}
