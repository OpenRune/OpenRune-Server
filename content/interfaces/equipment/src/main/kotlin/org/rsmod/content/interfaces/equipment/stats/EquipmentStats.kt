package org.rsmod.content.interfaces.equipment.stats

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.combat.weapon.WeaponSpeeds
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.EquipmentEnums.equipment_stats_to_slots_map
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.interact.WornInteractions
import org.rsmod.api.player.output.ClientScripts.statGroupTooltip
import org.rsmod.api.player.output.UpdateInventory.resendSlot
import org.rsmod.api.player.output.objExamine
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.IfModalDrag
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EquipmentStats
@Inject
constructor(
    private val eventBus: EventBus,
    private val protectedAccess: ProtectedAccessLauncher,
    private val wornInteractions: WornInteractions,
    private val wornBonuses: WornBonuses,
    private val weaponSpeeds: WeaponSpeeds,
    private val marketPrices: MarketPrices,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton("component.wornitems:equipment") { player.selectStats() }

        val componentWornSlots = equipment_stats_to_slots_map.filterValuesNotNull().map { it.key to RSCM.getReverseMapping(RSCMType.COMPONENT, it.value.packed) }
        for ((slot, component) in componentWornSlots) {
            onIfModalButton(component) { opWornMain(slot, it.op) }
        }

        onIfModalButton("component.equipment_side:items") { opHeldSide(it.comsub, it.op) }
        onIfModalDrag("component.equipment_side:items") { dragHeldButton(it) }
    }

    private fun Player.selectStats() {
        ifClose(eventBus)
        protectedAccess.launch(this) { openStats() }
    }

    private fun ProtectedAccess.openStats() {
        stopAction()
        resetAnim()
        resetSpotanim()
        invTransmit(inv)
        ifOpenMainSidePair(
            main = "interface.equipment",
            side = "interface.equipment_side",
        )
        interfaceInvInit(
            inv = inv,
            target = "component.equipment_side:items",
            objRowCount = 4,
            objColCount = 7,
            dragType = 1,
            op1 = "Equip",
        )
        ifSetEvents(
            target = "component.equipment_side:items",
            range = inv.indices,
            IfEvent.Op1,
            IfEvent.Op10,
            IfEvent.Depth1,
            IfEvent.DragTarget,
        )
        updateBonuses()
    }

    private fun ProtectedAccess.updateBonuses() {
        val stats = wornBonuses.calculate(player)
        val speedBase = weaponSpeeds.base(player)
        val speedActual = weaponSpeeds.actual(player)
        val magicDmg = stats.finalMagicDmg
        val magicDmgSuffix = stats.magicDmgSuffix
        val undeadSuffix = stats.undeadSuffix
        val slayerSuffix = stats.slayerSuffix
        ifSetText("component.equipment:stabatt", "Stab: ${stats.offStab.signed}")
        ifSetText("component.equipment:slashatt", "Slash: ${stats.offSlash.signed}")
        ifSetText("component.equipment:crushatt", "Crush: ${stats.offCrush.signed}")
        ifSetText("component.equipment:magicatt", "Magic: ${stats.offMagic.signed}")
        ifSetText("component.equipment:rangeatt", "Range: ${stats.offRange.signed}")
        ifSetText("component.equipment:attackspeedbase", "Base: ${speedBase.tickToSecs}")
        ifSetText("component.equipment:attackspeedactual", "Actual: ${speedActual.tickToSecs}")
        ifSetText("component.equipment:stabdef", "Stab: ${stats.defStab.signed}")
        ifSetText("component.equipment:slashdef", "Slash: ${stats.defSlash.signed}")
        ifSetText("component.equipment:crushdef", "Crush: ${stats.defCrush.signed}")
        ifSetText("component.equipment:magicdef", "Magic: ${stats.defMagic.signed}")
        ifSetText("component.equipment:rangedef", "Range: ${stats.defRange.signed}")
        ifSetText("component.equipment:meleestrength", "Melee STR: ${stats.meleeStr.signed}")
        ifSetText("component.equipment:rangestrength", "Ranged STR: ${stats.rangedStr.signed}")
        ifSetText("component.equipment:magicdamage", "Magic DMG: $magicDmg$magicDmgSuffix")
        ifSetText("component.equipment:prayer", "Prayer: ${stats.prayer.signed}")
        ifSetText(
            "component.equipment:typemultiplier",
            "Undead: ${stats.undead.formatWholePercent}$undeadSuffix",
        )
        statGroupTooltip(
            player,
            "component.equipment:tooltip",
            "component.equipment:typemultiplier",
            "Increases your effective accuracy and damage against undead creatures. " +
                "For multi-target Ranged and Magic attacks, this applies only to the " +
                "primary target. It does not stack with the Slayer multiplier.",
        )
        ifSetText(
            "component.equipment:slayermultiplier",
            "Slayer: ${stats.slayer.formatWholePercent}$slayerSuffix",
        )
    }

    private suspend fun ProtectedAccess.opWornMain(wornSlot: Int, op: IfButtonOp) {
        val obj = worn[wornSlot] ?: return resendSlot(worn, wornSlot)
        wornInteractions.interact(this, worn, wornSlot, op)

        if (op == IfButtonOp.Op1) {
            // Cheap way of checking if obj was unequipped.
            val unequipped = obj != worn[wornSlot]
            if (unequipped) {
                updateBonuses()
            }
        }
    }

    private suspend fun ProtectedAccess.opHeldSide(invSlot: Int, op: IfButtonOp) {
        val obj = inv[invSlot] ?: return resendSlot(inv, invSlot)
        if (op == IfButtonOp.Op10) {
            val type = getInvObj(obj)
            val price = marketPrices[type] ?: 0
            player.objExamine(type, obj.count, price)
            return
        }

        if (op == IfButtonOp.Op1) {
            if (!getInvObj(obj).isEquipable) {
                mes("You can't equip that.")
                return
            }

            when (getInvObj(obj).param(params.wear_op_index)) {
                1 -> opHeld1(invSlot)
                3 -> opHeld3(invSlot)
                4 -> opHeld4(invSlot)
                5 -> opHeld5(invSlot)
                else -> opHeld2(invSlot)
            }

            // Cheap way of checking if obj was equipped.
            val equipped = obj != inv[invSlot]
            if (equipped) {
                updateBonuses()
            }
            return
        }

        throw IllegalStateException("Op not allowed: $op (obj=$obj, invSlot=$invSlot, inv=$inv)")
    }

    private fun ProtectedAccess.dragHeldButton(drag: IfModalDrag) {
        val fromSlot = drag.selectedSlot ?: return
        val intoSlot = drag.targetSlot ?: return
        invMoveToSlot(inv, inv, fromSlot, intoSlot)
    }
}

private val Int.signed: String
    get() = if (this < 0) "$this" else "+$this"

private val Int.formatPercent: String
    get() = "+${this / 10.0}%"

private val Int.formatWholePercent: String
    get() = if (this == 0) "0%" else "+${this / 10}%"

private val Int.tickToSecs: String
    get() = "${(this * 600) / 1000.0}s"

private val WornBonuses.Bonuses.finalMagicDmg: String
    get() = multipliedMagicDmg.formatPercent

private val WornBonuses.Bonuses.magicDmgSuffix: String
    get() = if (magicDmgAdditive == 0) "" else "<col=be66f4> ($magicDmgAdditive%)</col>"

// Undead bonus has a trailing whitespace when bonus is at 0.
private val WornBonuses.Bonuses.undeadSuffix: String
    get() = if (undead == 0) " " else if (undeadMeleeOnly) " (melee)" else " (all styles)"

private val WornBonuses.Bonuses.slayerSuffix: String
    get() = if (slayer == 0) "" else if (slayerMeleeOnly) " (melee)" else " (all styles)"
