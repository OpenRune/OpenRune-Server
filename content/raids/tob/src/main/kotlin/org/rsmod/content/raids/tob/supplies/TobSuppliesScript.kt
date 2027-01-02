package org.rsmod.content.raids.tob.supplies

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobMember
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.lastBuyAmount by intVarBit("varbit.tob_midwaychest_last_x")

/**
 * The supply chests after the Bloat and Sotetseg (tsps `Supplies`): points buy the stock in enum
 * 1952 at the costs in enum 1953, one stamina potion a chest, an onion for someone who died in
 * both rooms since the last one. Entry Mode's chest hands out ten bandages instead.
 */
class TobSuppliesScript @Inject constructor(private val raids: TobRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(TobFight.CHEST_CLOSED) { mes("The chest won't open until the room is won.") }
        onOpLoc2(TobFight.CHEST_OPEN) { search() }
        onIfModalButton(ITEMS) { click(it) }
        onOpHeld1(BANDAGES) { useBandage() }
        onOpHeld2(BANDAGES) { useBandage() }
    }

    private fun ProtectedAccess.chestFight(): TobFight? {
        val raid = raids.of(player) ?: return null
        val fight = raid.fight ?: return null
        if (fight.room.chest == null || raid.member(player).room != fight.room) return null
        return fight
    }

    private fun ProtectedAccess.member(): TobMember? = raids.of(player)?.member(player)

    private fun ProtectedAccess.search() {
        val fight = chestFight() ?: return
        val member = member() ?: return
        if (fight.raid.isEntry) {
            takeBandages(member, fight)
            return
        }
        if (member.onion) {
            if (inv.isFull()) {
                mes("You don't have enough space in your inventory.")
                return
            }
            member.onion = false
            invAdd(inv, ONION, 1)
            return
        }
        mes("You open the chest. It glimmers with rewards inside.")
        refresh(member)
        ifOpenMainModal(INTERFACE)
        ifSetEvents(
            ITEMS,
            0 until stock().size,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op10,
        )
    }

    private fun ProtectedAccess.takeBandages(member: TobMember, fight: TobFight) {
        val taken = member.bandagesTaken[fight.room] ?: 0
        val left = BANDAGES_PER_CHEST - taken
        val added = if (left > 0) invAdd(inv, BANDAGES, left, strict = false).completed() else 0
        if (added <= 0) {
            mes("The chest is empty, or your inventory is full.")
            return
        }
        member.bandagesTaken[fight.room] = taken + added
        mes(if (added == 1) "You take 1 bandage." else "You take $added bandages.")
    }

    private fun ProtectedAccess.useBandage() {
        val raid = raids.of(player)
        if (raid?.isEntry != true) {
            mes("You can only use these bandages in an Entry Mode raid.")
            return
        }
        if (!invDel(inv, BANDAGES, 1).success) return
        statHeal("stat.hitpoints", BANDAGE_HEAL, 0)
        player.runEnergy = minOf(RUN_MAX, player.runEnergy + BANDAGE_RUN)
        statHeal("stat.prayer", PRAYER_CONSTANT, PRAYER_PERCENT)
        statBoost("stat.attack", MELEE_CONSTANT, MELEE_PERCENT)
        statBoost("stat.strength", MELEE_CONSTANT, MELEE_PERCENT)
        statBoost("stat.defence", MELEE_CONSTANT, MELEE_PERCENT)
        statBoost("stat.ranged", RANGED_CONSTANT, RANGED_PERCENT)
        statBoost("stat.magic", MAGIC_CONSTANT, 0)
        PlayerPoison.clear(player)
    }

    private suspend fun ProtectedAccess.click(button: IfModalButton) {
        val member = member() ?: return
        if (chestFight() == null) return
        val stock = stock()
        val obj = stock.getOrNull(button.comsub) ?: return
        val cost = costOf(obj)
        when (button.op) {
            IfButtonOp.Op1 -> {
                val colour = if (member.supplyPoints >= cost) "00ff00" else "ff0000"
                val points = if (cost == 1) "point" else "points"
                mes("${obj.name} costs <col=$colour>$cost $points</col>.")
            }
            IfButtonOp.Op2 -> buy(member, obj, cost, 1)
            IfButtonOp.Op3 -> buy(member, obj, cost, maxOf(1, player.lastBuyAmount))
            IfButtonOp.Op4 -> buy(member, obj, cost, member.supplyPoints / cost)
            IfButtonOp.Op5 -> {
                val amount = countDialog("Enter amount:")
                if (amount <= 0 || chestFight() == null) return
                player.lastBuyAmount = minOf(amount, LAST_X_MAX)
                buy(member, obj, cost, amount)
            }
            IfButtonOp.Op10 -> mes(obj.examine)
            else -> Unit
        }
    }

    private fun ProtectedAccess.buy(member: TobMember, obj: ItemServerType, cost: Int, requested: Int) {
        val stamina = obj.internalName == STAMINA
        val plan =
            TobSupplyShop.plan(
                requested = requested,
                cost = cost,
                points = member.supplyPoints,
                limited = stamina,
                inStock = !member.staminaBought,
            )
        when (plan) {
            TobSupplyShop.Plan.OutOfStock -> mes("This item is out of stock.")
            TobSupplyShop.Plan.TooFewPoints -> {
                val count = if (requested == 1) "a" else "$requested"
                mes("You don't have enough points to buy $count ${obj.name}.")
            }
            TobSupplyShop.Plan.Nothing -> Unit
            is TobSupplyShop.Plan.Buy -> {
                var bought = 0
                while (bought < plan.amount) {
                    if (!invAdd(inv, obj.internalName, 1).success) {
                        mes("You don't have enough space in your inventory to purchase this item.")
                        break
                    }
                    bought++
                    member.supplyPoints = TobSupplyShop.spend(member.supplyPoints, cost, 1)
                    if (stamina) member.staminaBought = true
                }
            }
        }
        refresh(member)
    }

    private fun ProtectedAccess.refresh(member: TobMember) {
        VarPlayerIntMapSetter.set(player, POINTS_VARBIT, member.supplyPoints)
        VarPlayerIntMapSetter.set(player, STAMINA_VARBIT, if (member.staminaBought) 0 else 1)
    }

    private fun stock(): List<ItemServerType> {
        val rows = enum<Int, ItemServerType>(STOCK_ENUM)
        return rows.keys.sorted().mapNotNull { rows[it] }
    }

    private fun costOf(obj: ItemServerType): Int =
        enum<ItemServerType, Int>(COSTS_ENUM).firstOrNull { it.key.id == obj.id }?.value
            ?: Int.MAX_VALUE

    private companion object {
        const val INTERFACE = "interface.tob_midway_stores"
        const val STOCK_ENUM = "tob_midway_stock"
        const val COSTS_ENUM = "tob_midway_costs"
        const val ITEMS = "component.tob_midway_stores:items"
        const val POINTS_VARBIT = "varbit.tob_midwaychest_points"
        const val STAMINA_VARBIT = "varbit.tob_midwaychest_staminapot"
        const val STAMINA = "obj.4dosestamina"
        const val ONION = "obj.onion"
        const val BANDAGES = "obj.tob_bandages"
        const val BANDAGES_PER_CHEST = 10
        const val LAST_X_MAX = 65535
        const val RUN_MAX = 10_000
        const val BANDAGE_HEAL = 20
        const val BANDAGE_RUN = 2_000
        const val PRAYER_CONSTANT = 7
        const val PRAYER_PERCENT = 25
        const val MELEE_CONSTANT = 4
        const val MELEE_PERCENT = 15
        const val RANGED_CONSTANT = 4
        const val RANGED_PERCENT = 10
        const val MAGIC_CONSTANT = 4
    }
}
