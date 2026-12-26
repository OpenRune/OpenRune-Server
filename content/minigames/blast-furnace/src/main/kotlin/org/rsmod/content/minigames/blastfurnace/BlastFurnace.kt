package org.rsmod.content.minigames.blastfurnace

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.stat.baseSmithingLvl
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.BlastFurnaceBarsRow
import org.rsmod.api.table.BlastFurnaceOresRow
import org.rsmod.api.table.smithing.SmithingBarsRow
import org.rsmod.content.skills.smithing.smelting.SmithingSmeltXp
import org.rsmod.game.entity.Player

internal object BlastFurnace {
    const val AREA = "area.blast_furnace"
    const val TIMER = "timer.blast_furnace"
    const val HUD = "interface.blast_furnace_hud"

    const val COINS = "obj.coins"
    const val COFFER_COST_PER_TICK = 12
    const val FOREMAN_FEE = 2_500
    const val FOREMAN_FEE_CHAROS = 1_250
    const val FOREMAN_FREE_LEVEL = 60
    const val FOREMAN_PERMISSION_TICKS = 1_000

    // UNVERIFIED: tick counts for the belt ride, the pour and natural cooling (Kaizen reference).
    const val BELT_TICKS = 4
    const val POUR_TICKS = 2
    const val COOL_TICKS = 16

    const val DISPENSER_EMPTY = 0
    const val DISPENSER_POURING = 1
    const val DISPENSER_HOT = 2
    const val DISPENSER_COOLED = 3

    private const val DISPENSER_VARBIT = "varbit.blast_furnace_bars_hot"
    private const val COFFER_VARBIT = "varbit.blast_furnace_coffer"
    private const val COINS_IN_COFFER_VARBIT = "varbit.blast_furnace_coinsincoffer"
    private const val BELT_TICKS_VARBIT = "varbit.blast_furnace_belt_ticks"
    private const val DISPENSER_TICKS_VARBIT = "varbit.blast_furnace_dispenser_ticks"
    private const val FOREMAN_UNTIL_VARP = "varp.blast_furnace_foreman_until"

    private val ICE_GLOVES = listOf("obj.ice_gloves", "obj.smithing_uniform_gloves_ice")

    private class OreSlot(val ore: FurnaceOre, val varbit: VarBitType)

    private class BarSlot(val recipe: BarRecipe, val varbit: VarBitType, val row: SmithingBarsRow)

    private val oreSlots: List<OreSlot> by lazy {
        BlastFurnaceOresRow.all().map {
            OreSlot(FurnaceOre(it.ore.internalName, it.primary), varbit(it.varbit))
        }
    }

    private val barSlots: List<BarSlot> by lazy {
        val smithing = SmithingBarsRow.all().associateBy { it.output.internalName }
        BlastFurnaceBarsRow.all().map {
            val bar = it.bar.internalName
            val row = checkNotNull(smithing[bar]) { "No smithing_bars row for $bar." }
            val recipe =
                BarRecipe(
                    bar = bar,
                    ore = it.ore.internalName,
                    oreCount = it.oreCount,
                    secondary = it.secondary?.internalName,
                    secondaryCount = it.secondaryCount ?: 0,
                    level = row.statReq.first().t1,
                )
            BarSlot(recipe, varbit(it.varbit), row)
        }
    }

    val ores: List<FurnaceOre>
        get() = oreSlots.map { it.ore }

    val recipes: List<BarRecipe>
        get() = barSlots.map { it.recipe }

    val bars: List<String>
        get() = barSlots.map { it.recipe.bar }

    private fun varbit(id: Int): VarBitType =
        checkNotNull(ServerCacheManager.getVarbit(id)) { "Missing varbit $id." }

    fun pot(player: Player): MutableMap<String, Int> =
        oreSlots.associateTo(linkedMapOf()) { it.ore.obj to player.vars[it.varbit] }

    fun dispenser(player: Player): MutableMap<String, Int> =
        barSlots.associateTo(linkedMapOf()) { it.recipe.bar to player.vars[it.varbit] }

    private fun Player.setPot(pot: Map<String, Int>) {
        for (slot in oreSlots) {
            VarPlayerIntMapSetter.set(this, slot.varbit, pot.getOrDefault(slot.ore.obj, 0))
        }
    }

    private fun Player.setDispenser(dispenser: Map<String, Int>) {
        for (slot in barSlots) {
            VarPlayerIntMapSetter.set(this, slot.varbit, dispenser.getOrDefault(slot.recipe.bar, 0))
        }
    }

    var Player.dispenserState: Int
        get() = vars[DISPENSER_VARBIT]
        set(value) = VarPlayerIntMapSetter.set(this, DISPENSER_VARBIT, value)

    private var Player.dispenserTicks: Int
        get() = vars[DISPENSER_TICKS_VARBIT]
        set(value) = VarPlayerIntMapSetter.set(this, DISPENSER_TICKS_VARBIT, value)

    var Player.beltTicks: Int
        get() = vars[BELT_TICKS_VARBIT]
        set(value) = VarPlayerIntMapSetter.set(this, BELT_TICKS_VARBIT, value)

    var Player.coffer: Int
        get() = vars[COFFER_VARBIT]
        set(value) {
            VarPlayerIntMapSetter.set(this, COFFER_VARBIT, value)
            VarPlayerIntMapSetter.set(this, COINS_IN_COFFER_VARBIT, if (value > 0) 1 else 0)
        }

    private var Player.foremanUntil: Int
        get() = vars[FOREMAN_UNTIL_VARP]
        set(value) = VarPlayerIntMapSetter.set(this, FOREMAN_UNTIL_VARP, value)

    fun Player.hasForemanPermission(): Boolean =
        baseSmithingLvl >= FOREMAN_FREE_LEVEL || currentMapClock < foremanUntil

    fun Player.grantForemanPermission() {
        foremanUntil = currentMapClock + FOREMAN_PERMISSION_TICKS
    }

    fun Player.wearsIceGloves(): Boolean = ICE_GLOVES.any { it in worn }

    fun Player.dispenserTotal(): Int = dispenser(this).values.sum()

    /**
     * Moves every ore the plan allows from the inventory into the pot, one ore type at a time: an
     * ore is only added to the pot after its whole amount left the inventory.
     */
    fun Player.depositOres(): DepositPlan {
        val plan =
            BlastFurnaceSmelter.plan(
                ores = ores,
                recipes = recipes,
                held = { inv.physicalCount(it) },
                pot = pot(this),
                dispenserTotal = dispenserTotal(),
                level = smithingLvl,
            )
        val deposited = linkedMapOf<String, Int>()
        for ((ore, amount) in plan.amounts) {
            if (invDel(inv, ore, amount, ignoreVirtualStorage = true).success) {
                deposited[ore] = amount
            }
        }
        if (deposited.isNotEmpty()) {
            val pot = pot(this)
            for ((ore, amount) in deposited) {
                pot[ore] = pot.getOrDefault(ore, 0) + amount
            }
            setPot(pot)
            beltTicks = BELT_TICKS
        }
        return plan.copy(amounts = deposited)
    }

    /** Smelts the pot into the dispenser, granting Smithing xp per bar; returns the bars made. */
    fun Player.smeltPot(xpMods: XpModifiers): Map<String, Int> {
        val pot = pot(this)
        val dispenser = dispenser(this)
        val made = BlastFurnaceSmelter.smelt(recipes, pot, dispenser, smithingLvl)
        if (made.isEmpty()) {
            return made
        }
        setPot(pot)
        setDispenser(dispenser)
        for ((bar, count) in made) {
            val row = barSlots.first { it.recipe.bar == bar }.row
            val xp = SmithingSmeltXp.resolve(this, inv, row, false, xpMods, regularFurnace = false)
            repeat(count) { statAdvance("stat.smithing", xp) }
        }
        dispenserState = DISPENSER_POURING
        dispenserTicks = POUR_TICKS
        return made
    }

    /** One furnace tick while in the basement: coffer upkeep, the belt, and the dispenser. */
    fun Player.furnaceTick(xpMods: XpModifiers) {
        if (coffer > 0) {
            coffer = maxOf(0, coffer - COFFER_COST_PER_TICK)
        }
        if (beltTicks > 0) {
            beltTicks--
        } else if (coffer > 0) {
            smeltPot(xpMods)
        }
        if (dispenserTicks > 0) {
            dispenserTicks--
            if (dispenserTicks == 0) {
                advanceDispenser()
            }
        }
    }

    private fun Player.advanceDispenser() {
        when (dispenserState) {
            DISPENSER_POURING -> {
                dispenserState = DISPENSER_HOT
                dispenserTicks = COOL_TICKS
            }
            DISPENSER_HOT -> dispenserState = DISPENSER_COOLED
        }
    }

    fun Player.coolDispenser() {
        dispenserTicks = 0
        dispenserState = DISPENSER_COOLED
    }

    /**
     * Takes up to [requested] of [bar] from the dispenser, limited to the free inventory slots.
     * Returns how many were taken; nothing moves if the inventory cannot accept them.
     */
    fun Player.takeBars(bar: String, requested: Int): Int {
        val slot = barSlots.firstOrNull { it.recipe.bar == bar } ?: return 0
        val stored = vars[slot.varbit]
        val amount = minOf(requested, stored, inv.freeSpace())
        if (amount <= 0) {
            return 0
        }
        if (invAdd(inv, bar, amount).failure) {
            return 0
        }
        VarPlayerIntMapSetter.set(this, slot.varbit, stored - amount)
        if (dispenserTotal() == 0) {
            dispenserTicks = 0
            dispenserState = DISPENSER_EMPTY
        }
        return amount
    }

    /** Moves up to [requested] coins into the coffer; returns how many moved. */
    fun Player.depositCoffer(requested: Int): Int {
        val amount = minOf(requested, inv.physicalCount(COINS), Int.MAX_VALUE - coffer)
        if (amount <= 0) {
            return 0
        }
        if (invDel(inv, COINS, amount, ignoreVirtualStorage = true).failure) {
            return 0
        }
        coffer += amount
        return amount
    }

    /** Moves up to [requested] coins out of the coffer; returns how many moved. */
    fun Player.withdrawCoffer(requested: Int): Int {
        val amount = minOf(requested, coffer, Int.MAX_VALUE - inv.physicalCount(COINS))
        if (amount <= 0) {
            return 0
        }
        if (invAdd(inv, COINS, amount).failure) {
            return 0
        }
        coffer -= amount
        return amount
    }
}
