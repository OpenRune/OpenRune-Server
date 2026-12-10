package org.rsmod.content.skills.mining.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld5
import org.rsmod.content.skills.mining.MiningEquipment.wearingVarrockArmourAtLeast
import org.rsmod.content.skills.mining.configs.isGemRock
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private val UNCUT_GEMS =
    setOf(
        "obj.uncut_opal",
        "obj.uncut_jade",
        "obj.uncut_red_topaz",
        "obj.uncut_sapphire",
        "obj.uncut_emerald",
        "obj.uncut_ruby",
        "obj.uncut_diamond",
        "obj.uncut_dragonstone",
        "obj.uncut_onyx",
        "obj.uncut_zenyte",
    )

private var Player.celestialCharges by intVarBit("varbit.charges_celestial_ring_quantity")

class MiningEnhancerScript
@Inject
constructor(private val random: GameRandom, private val eventBus: EventBus) : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("celestialcharges") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Set the celestial ring or signet charges"
            cheat {
                val value = args.firstOrNull()?.toIntOrNull() ?: CELESTIAL_MAX_CHARGES
                player.celestialCharges = value.coerceIn(0, CELESTIAL_MAX_CHARGES)
                player.mes("Celestial charges set to ${player.celestialCharges}.")
            }
        }

        onOpHeld2(CELESTIAL_RING_CHARGED) { checkCelestialCharges("Celestial ring") }
        onOpHeld2(CELESTIAL_SIGNET_CHARGED) { checkCelestialCharges("Celestial signet") }
        onOpHeld3(CELESTIAL_RING) {
            chargeCelestial(it.slot, "Celestial ring", CELESTIAL_RING, CELESTIAL_RING_CHARGED)
        }
        onOpHeld3(CELESTIAL_RING_CHARGED) {
            chargeCelestial(it.slot, "Celestial ring", CELESTIAL_RING, CELESTIAL_RING_CHARGED)
        }
        onOpHeld3(CELESTIAL_SIGNET) {
            chargeCelestial(it.slot, "Celestial signet", CELESTIAL_SIGNET, CELESTIAL_SIGNET_CHARGED)
        }
        onOpHeld3(CELESTIAL_SIGNET_CHARGED) {
            chargeCelestial(it.slot, "Celestial signet", CELESTIAL_SIGNET, CELESTIAL_SIGNET_CHARGED)
        }
        onOpHeld5(CELESTIAL_RING_CHARGED) {
            unchargeCelestial(it.slot, "Celestial ring", CELESTIAL_RING)
        }
        onOpHeld5(CELESTIAL_SIGNET_CHARGED) {
            unchargeCelestial(it.slot, "Celestial signet", CELESTIAL_SIGNET)
        }

        onEvent<SkillingActionCompleteEvent> {
            val product = context as? SkillingActionContext.Product ?: return@onEvent
            if (product.isBonus || product.skill != "stat.mining") {
                return@onEvent
            }
            val source = product.source as? SkillingProductSource.Mining ?: return@onEvent
            val data = source.rockData
            val ore = product.item
            if (data.isGemRock || ore in UNCUT_GEMS) {
                return@onEvent
            }

            if (data.miningCape && wearingMiningCape() && random.of(100) < 5) {
                awardBonus(ore, xp = product.experienceGranted, grantsXp = true, source)
            }
            if (player.wearingVarrockArmourAtLeast(data.varrockArmourLevel) && random.of(100) < 10) {
                awardBonus(ore, xp = product.experienceGranted, grantsXp = true, source)
            }
            if (data.celestialRing && wearingChargedCelestial() && random.of(100) < 10) {
                awardBonus(ore, xp = product.experienceGranted, grantsXp = true, source)
            }
            if (data.celestialRing) {
                consumeCelestialCharge()
            }
        }
    }

    private fun ProtectedAccess.checkCelestialCharges(label: String) {
        val charges = player.celestialCharges
        val word = if (charges == 1) "charge" else "charges"
        mes("Your $label has $charges $word.")
    }

    private suspend fun ProtectedAccess.chargeCelestial(
        slot: Int,
        label: String,
        uncharged: String,
        charged: String,
    ) {
        val stardust = inv.count("obj.star_dust")
        if (stardust == 0) {
            mes("You need some Stardust to charge your $label.")
            return
        }
        val current = player.celestialCharges
        if (current >= CELESTIAL_MAX_CHARGES) {
            mes("Your $label is already fully charged.")
            return
        }
        val max = minOf(stardust, CELESTIAL_MAX_CHARGES - current)
        val requested = countDialog("How many charges would you like to add? (0 - $max)")
        val added = requested.coerceIn(0, max)
        if (added <= 0) {
            return
        }
        if (invDel(inv, "obj.star_dust", added).failure) {
            return
        }
        if (isItem(inv, slot, uncharged)) {
            if (invDel(inv, uncharged, 1, slot = slot).failure) {
                invAdd(inv, "obj.star_dust", added, strict = false)
                return
            }
            invAdd(inv, charged, 1, strict = false)
        }
        player.celestialCharges = current + added
        val word = if (added == 1) "charge" else "charges"
        val total = if (current == 0) "" else " It now has ${current + added} charges."
        mes("You add $added $word to your $label.$total")
    }

    private fun isItem(inv: Inventory, slot: Int, obj: String): Boolean {
        val item = inv[slot] ?: return false
        return ServerCacheManager.getItem(item.id)?.internalName == obj
    }

    private suspend fun ProtectedAccess.unchargeCelestial(
        slot: Int,
        label: String,
        uncharged: String,
    ) {
        val charges = player.celestialCharges
        if (charges > 0 && inv.freeSpace() == 0) {
            mes("You don't have enough room to uncharge your $label.")
            return
        }
        var confirmed = false
        startDialogue {
            confirmed =
                choice2(
                    "Yes",
                    true,
                    "No",
                    false,
                    title = "Are you sure you want to fully uncharge your $label?",
                )
        }
        if (!confirmed) {
            return
        }
        val charged =
            if (uncharged == CELESTIAL_SIGNET) CELESTIAL_SIGNET_CHARGED else CELESTIAL_RING_CHARGED
        if (invDel(inv, charged, 1, slot = slot).failure) {
            return
        }
        invAdd(inv, uncharged, 1, strict = false)
        if (charges > 0) {
            invAdd(inv, "obj.star_dust", charges, strict = false)
        }
        player.celestialCharges = 0
        mes("You fully uncharge your $label. You regain $charges Stardust in the process.")
    }

    private fun SkillingActionCompleteEvent.consumeCelestialCharge() {
        val uncharged =
            when {
                CELESTIAL_RING_CHARGED in player.worn -> CELESTIAL_RING
                CELESTIAL_SIGNET_CHARGED in player.worn -> CELESTIAL_SIGNET
                else -> return
            }
        val label = if (uncharged == CELESTIAL_SIGNET) "Celestial signet" else "Celestial ring"
        val charges = player.celestialCharges
        val left = (charges - 1).coerceAtLeast(0)
        if (charges > 0) {
            player.celestialCharges = left
        }
        if (left > 0) {
            return
        }
        val charged =
            if (uncharged == CELESTIAL_SIGNET) CELESTIAL_SIGNET_CHARGED else CELESTIAL_RING_CHARGED
        if (player.invDel(player.worn, charged, 1, slot = Wearpos.Ring.slot).failure) {
            return
        }
        player.invAdd(player.worn, uncharged, 1, strict = false)
        player.mes("Your $label has run out of charges.")
    }

    private fun SkillingActionCompleteEvent.awardBonus(
        ore: String,
        xp: Double,
        grantsXp: Boolean,
        source: SkillingProductSource.Mining,
    ) {
        player.awardSkillingProduct(
            eventBus,
            SkillingProduct(
                player = player,
                skill = "stat.mining",
                item = ore,
                count = 1,
                experience = xp,
                grantsExperience = grantsXp,
                source = source,
                isBonus = true,
            ),
        )
    }

    private fun SkillingActionCompleteEvent.wearingMiningCape(): Boolean =
        "obj.skillcape_mining" in player.worn || "obj.skillcape_mining_trimmed" in player.worn

    private fun SkillingActionCompleteEvent.wearingChargedCelestial(): Boolean =
        (CELESTIAL_RING_CHARGED in player.worn || CELESTIAL_SIGNET_CHARGED in player.worn) &&
            player.celestialCharges > 0

    private companion object {
        private const val CELESTIAL_MAX_CHARGES = 10_000
        private const val CELESTIAL_RING = "obj.celestial_ring"
        private const val CELESTIAL_RING_CHARGED = "obj.celestial_ring_charged"
        private const val CELESTIAL_SIGNET = "obj.celestial_signet"
        private const val CELESTIAL_SIGNET_CHARGED = "obj.celestial_signet_charged"
    }
}
