package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.constants
import org.rsmod.api.enums.NamedEnums.infernal_axe_log_xp
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_axe_depleted
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_felling_axes
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.ring
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardPreparedSkillingProduct
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.player.stat.skillNeedsSpace
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.cutSuccessRates
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.findAxe
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.hasBlockedCrystalAxe
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLevelReq
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLogs
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeXp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isAnyType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getInvObj

/** The per-attempt cutting rules, shared by wild trees and farmed trees. */
@Singleton
class TreeCutting
@Inject
constructor(
    private val xpMods: XpModifiers,
    private val invisibleLvls: InvisibleLevels,
) {
    /** Level and free-slot checks; messages the player on failure. */
    fun ProtectedAccess.canCut(type: ObjectServerType): Boolean {
        if (player.woodcuttingLvl < type.treeLevelReq) {
            mes("You need a Woodcutting level of ${type.treeLevelReq} to chop down this tree.")
            return false
        }

        if (inv.isFull() && player.skillNeedsSpace("stat.woodcutting", type.internalName)) {
            val product = type.treeLogs
            mes("Your inventory is too full to hold any more ${product.name.lowercase()}.")
            soundSynth("synth.pillory_wrong")
            return false
        }
        return true
    }

    /** Starts the swing anim and message; false (with a message) when there is no usable axe. */
    fun ProtectedAccess.beginSwing(type: ObjectServerType): Boolean {
        val axe = findAxe(player, type)
        if (axe == null) {
            mesAxeMissing()
            return false
        }
        anim(axeAnim(axe))
        spam("You swing your axe at the tree.")
        return true
    }

    /**
     * [depletes] receives true only for a committed, depleting chop, even if no log survived.
     * [onDeplete] runs when the tree is used up. Returns false when a
     * precondition (axe, level, inventory space) stopped the cut.
     */
    fun ProtectedAccess.cutTick(
        tree: BoundLocInfo,
        type: ObjectServerType,
        depletes: (cutLogs: Boolean) -> Boolean,
        onDeplete: () -> Unit,
    ): Boolean {
        val axe = findAxe(player, type)
        if (axe == null) {
            mesAxeMissing()
            return false
        }

        if (!canCut(type)) {
            return false
        }

        if (skillAnimDelay <= mapClock) {
            skillAnimDelay = mapClock + 4
            anim(axeAnim(axe))
        }

        var cutLogs = false

        if (actionDelay < mapClock) {
            actionDelay = mapClock + chopDelay(type)
        } else if (actionDelay == mapClock) {
            if (vars[ROLL_TICK] == mapClock + 1) return true
            vars[ROLL_TICK] = mapClock + 1
            val (low, high) = cutSuccessRates(type, axe)
            cutLogs = statRandom("stat.woodcutting", low, high, invisibleLvls, type.internalName)
        }

        val yielded = cutLogs && awardChop(tree, type.treeLogs, type.treeXp, axe)
        if (depletes(yielded) && yielded) {
            onDeplete()
        }
        return true
    }

    internal fun ProtectedAccess.awardChop(
        tree: BoundLocInfo,
        logs: ItemServerType,
        baseXp: Double,
        axe: InvObj,
    ): Boolean {
        val type = getInvObj(axe)
        val depleted = woodcutting_axe_depleted[type]
        val hasRation = RATION.item in inv
        val felling = hasRation && type in woodcutting_felling_axes
        val energised = hasRation && player.runEnergy < ENERGY_THRESHOLD && random.of(10) < 3
        val consumeRation = felling || energised
        val container = if (player.righthand === axe) worn else inv
        val slot =
            if (container === worn) Wearpos.RightHand.slot else inv.indexOfFirst { it === axe }
        if ((depleted != null || consumeRation) && slot < 0) return false

        val xp = baseXp * xpMods.get(player, "stat.woodcutting")
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.woodcutting",
                item = logs.internalName,
                experience = if (felling) xp * FELLING_XP else xp,
                source = SkillingProductSource.Woodcutting(tree, logs),
                inputs = if (consumeRation) listOf(RATION) else emptyList(),
            )
        publish(SkillingProductPrepareEvent(product))
        if (product.cancelled || (slot >= 0 && container[slot] != axe)) return false
        if (consumeRation && RATION !in product.inputs) return false

        val charges = if (depleted != null) axe.axeCharges else 0
        val burnXp =
            if (charges > 0 && !type.isCrystalAxe && vars[BURN_DISABLED] == 0) {
                infernal_axe_log_xp[logs]?.takeIf { random.of(3) == 0 }
            } else {
                null
            }
        val cleanCut = felling && random.of(CLEAN_CUT_ODDS) == 0
        val result =
            awardPreparedSkillingProduct(product, destroyProduct = cleanCut || burnXp != null) {
                if (depleted != null && (charges == 0 || burnXp != null || drainCrystal(type, logs))) {
                    spendCharge(axe, container, slot, depleted)
                }
                if (burnXp != null && product.grantsExperience) {
                    val firemakingXp = burnXp / 20.0 * xpMods.get(player, "stat.firemaking")
                    statAdvance("stat.firemaking", firemakingXp)
                }
            }
        if (result != SkillingAwardResult.Success) return false
        if (energised) {
            player.runEnergy = (player.runEnergy + ENERGY_RESTORE).coerceAtMost(constants.run_max_energy)
            UpdateRun.energy(player, player.runEnergy)
            if (felling) {
                spam("The Forester's ration restores some of your energy.")
            } else {
                spam("You consume a Forester's ration and feel energised.")
            }
        }
        when {
            cleanCut -> spam(
                "You consume a Forester's ration to fuel a mighty chop. " +
                    "You strike a clean cut without gathering any material."
            )
            burnXp == null -> spam("You get some ${logs.lowercaseName}.")
        }
        return product.depletes
    }

    private fun ProtectedAccess.spendCharge(
        axe: InvObj,
        container: Inventory,
        slot: Int,
        depleted: ItemServerType,
    ) {
        // Inventory commits recreate unchanged objects and can run inventory-change hooks.
        if (container[slot] != axe) return
        val remaining = (axe.axeCharges - 1).coerceAtLeast(0)
        val type = getInvObj(axe)
        if (remaining > 0) {
            container[slot] = axe.withAxeCharges(type, remaining)
            return
        }
        val empty = axe.withAxeCharges(depleted, 0)
        if (container === worn) player.righthand = empty else container[slot] = empty
        mes("<col=ff0000>Your ${type.lowercaseName} has run out of charges.</col>")
    }

    private fun ProtectedAccess.drainCrystal(axe: ItemServerType, logs: ItemServerType): Boolean {
        if (!axe.isCrystalAxe) return false
        if (logs.internalName == "obj.celastrus_wood" || logs.internalName == "obj.prif_crystal_shard") {
            return false
        }
        val signet =
            player.ring.isAnyType(
                "obj.elven_signet", "obj.celestial_signet", "obj.celestial_signet_charged"
            )
        return !signet || random.of(10) != 0
    }

    /** The swing rolls on the tick after this delay ends, so one attempt takes one tick more. */
    private fun ProtectedAccess.chopDelay(type: ObjectServerType): Int =
        (player.skillCycles("stat.woodcutting", CHOP_CYCLE, type.internalName) - 1).coerceAtLeast(1)

    private fun axeAnim(axe: InvObj): String =
        RSCM.getReverseMapping(RSCMType.SEQ, getInvObj(axe).axeWoodcuttingAnim.id)

    private fun ProtectedAccess.mesAxeMissing() {
        mes("You need an axe to chop down this tree.")
        when {
            player.hasBlockedCrystalAxe() ->
                mes("You need to complete Song of the Elves to use this axe.")
            else -> mes("You do not have an axe which you have the woodcutting level to use.")
        }
    }

    private companion object {
        const val CHOP_CYCLE = 4
        const val CLEAN_CUT_ODDS = 5
        const val FELLING_XP = 1.1
        val RATION = SkillingInput(ForestryKit.RATION)
        const val ENERGY_THRESHOLD = constants.run_max_energy * 90 / 100
        const val ENERGY_RESTORE = constants.run_max_energy * 20 / 100
        const val ROLL_TICK = "varp.woodcutting_roll_tick"
    }
}
