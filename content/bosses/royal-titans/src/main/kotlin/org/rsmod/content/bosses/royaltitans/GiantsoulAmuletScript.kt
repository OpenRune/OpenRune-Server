package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import java.text.NumberFormat
import java.util.Locale
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.script.onOpWorn4
import org.rsmod.api.script.onOpWorn5
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GiantsoulAmuletScript
@Inject
constructor(
    private val teleportValidator: PlayerTeleportValidator,
    private val areaChecker: AreaChecker,
) : PluginScript() {
    private val charges =
        GiantsoulAmuletCharges(
            chargedName = GiantsoulAmuletRefs.CHARGED,
            unchargedName = GiantsoulAmuletRefs.UNCHARGED,
            bits =
                checkNotNull(
                        ServerCacheManager.getVarObj(
                            GiantsoulAmuletRefs.CHARGE_VAROBJ.asRSCM(RSCMType.VAROBJ)
                        )
                    )
                    .bits,
            max = GiantsoulAmuletRefs.MAX_CHARGES,
        )

    override fun ScriptContext.startup() {
        onOpHeld3(GiantsoulAmuletRefs.UNCHARGED) { charge(it.slot) }
        onOpHeld3(GiantsoulAmuletRefs.CHARGED) { check(inv[it.slot]) }
        onOpHeld4(GiantsoulAmuletRefs.CHARGED) { openDestinationMenu(inv, it.slot) }
        onOpHeldSubOp(GiantsoulAmuletRefs.CHARGED) { event ->
            if (event.op == HeldOp.Op4) {
                val destination = DESTINATIONS.getOrNull(event.subop) ?: return@onOpHeldSubOp
                teleport(inv, event.slot, destination)
            }
        }

        onOpWorn2(GiantsoulAmuletRefs.CHARGED) {
            teleport(player.worn, it.slot, DESTINATIONS[BRYOPHYTA_INDEX])
        }
        onOpWorn3(GiantsoulAmuletRefs.CHARGED) {
            teleport(player.worn, it.slot, DESTINATIONS[OBOR_INDEX])
        }
        onOpWorn4(GiantsoulAmuletRefs.CHARGED) {
            teleport(player.worn, it.slot, DESTINATIONS[ROYAL_TITANS_INDEX])
        }
        onOpWorn5(GiantsoulAmuletRefs.CHARGED) { check(player.worn[it.slot]) }

        val materials =
            listOf(
                GiantsoulAmuletRefs.BIG_BONES,
                GiantsoulAmuletRefs.NOTED_BIG_BONES,
                GiantsoulAmuletRefs.LAW_RUNE,
            )
        for (amulet in listOf(GiantsoulAmuletRefs.CHARGED, GiantsoulAmuletRefs.UNCHARGED)) {
            for (material in materials) {
                onOpHeldU(amulet, material) { charge(it.firstSlot) }
            }
        }
    }

    private suspend fun ProtectedAccess.charge(slot: Int) {
        val amulet = inv[slot] ?: return
        if (!charges.isAmulet(amulet)) {
            return
        }
        if (charges.room(amulet) <= 0) {
            mes(FULL_MESSAGE)
            return
        }
        val max = charges.maxAdd(inv, slot)
        if (max <= 0) {
            objbox(GiantsoulAmuletRefs.CHARGED, NEED_MATERIALS_MESSAGE)
            return
        }
        val requested =
            if (max == 1) {
                1
            } else {
                countDialog("How many charges would you like to add? (0 - $max)")
                    .coerceIn(0, max)
            }
        if (requested <= 0) {
            return
        }
        when (val result = charges.add(inv, slot, requested)) {
            is ChargeResult.Charged -> {
                val added = result.added
                val total = result.total
                mes(
                    "You add ${NUMBER.format(added)} ${chargeWord(added)} to your Giantsoul " +
                        "amulet, giving it a total of ${NUMBER.format(total)} ${chargeWord(total)}."
                )
            }
            ChargeResult.Full -> mes(FULL_MESSAGE)
            ChargeResult.NoMaterials -> objbox(GiantsoulAmuletRefs.CHARGED, NEED_MATERIALS_MESSAGE)
            ChargeResult.Missing,
            ChargeResult.Invalid,
            -> Unit
        }
    }

    private fun ProtectedAccess.check(obj: InvObj?) {
        if (obj == null || !obj.isType(GiantsoulAmuletRefs.CHARGED)) {
            return
        }
        val count = charges.charges(obj)
        mes("Your Giantsoul amulet has ${NUMBER.format(count)} charges left powering it.")
    }

    private suspend fun ProtectedAccess.openDestinationMenu(container: Inventory, slot: Int) {
        if (actionDelay > mapClock) {
            return
        }
        val amulet = container[slot] ?: return
        if (!amulet.isType(GiantsoulAmuletRefs.CHARGED)) {
            return
        }
        val picked =
            choice4(
                BRYOPHYTA_LABEL,
                BRYOPHYTA_INDEX,
                OBOR_LABEL,
                OBOR_INDEX,
                ROYAL_TITANS_LABEL,
                ROYAL_TITANS_INDEX,
                NOWHERE,
                -1,
                title = MENU_TITLE,
            )
        if (picked < 0) {
            return
        }
        teleport(container, slot, DESTINATIONS[picked])
    }

    private suspend fun ProtectedAccess.teleport(
        container: Inventory,
        slot: Int,
        destination: Destination,
    ) {
        if (actionDelay > mapClock) {
            return
        }
        val amulet = container[slot] ?: return
        if (!amulet.isType(GiantsoulAmuletRefs.CHARGED)) {
            return
        }
        if (charges.charges(amulet) <= 0) {
            mes(NO_CHARGES_MESSAGE)
            return
        }
        if (!canTeleport()) {
            return
        }
        actionDelay = mapClock + ACTION_DELAY
        anim(TELEPORT_ANIM)
        spotanim(TELEPORT_SPOTANIM)
        soundSynth(TELEPORT_SOUND)
        delay(TELEPORT_DELAY)
        if (!canTeleport()) {
            resetAnim()
            resetSpotanim()
            return
        }
        val left = charges.spend(container, slot)
        if (left == null) {
            resetAnim()
            resetSpotanim()
            return
        }
        if (container === worn && left == 0) {
            rebuildAppearance()
        }
        telejump(destination.coords, TELEPORT_TYPE)
        soundSynth(ARRIVE_SOUND)
        if (left == 0) {
            mes(NO_CHARGES_MESSAGE)
        }
    }

    private fun ProtectedAccess.canTeleport(): Boolean {
        val denial = teleportValidator.validate(player, TELEPORT_TYPE, areaChecker)
        if (denial == null) {
            return true
        }
        player.clearMapFlag()
        mes(denial)
        return false
    }

    private data class Destination(val coords: CoordGrid)

    private companion object {
        private const val BRYOPHYTA_INDEX = 0
        private const val OBOR_INDEX = 1
        private const val ROYAL_TITANS_INDEX = 2
        private const val BRYOPHYTA_LABEL = "Bryophyta's lair"
        private const val OBOR_LABEL = "Obor's lair"
        private const val ROYAL_TITANS_LABEL = "Branda and Eldric's lair"
        private const val NOWHERE = "Nowhere"
        private const val MENU_TITLE = "Where would you like to teleport to?"
        private const val NEED_MATERIALS_MESSAGE =
            "You need 1 law rune and 1 big bone to charge the Giantsoul amulet."
        private const val FULL_MESSAGE = "Your Giantsoul amulet is already fully charged."
        private const val NO_CHARGES_MESSAGE =
            "You have no remaining charges in your Giantsoul amulet."
        private const val TELEPORT_ANIM = "seq.human_teleport_giantsoul_amulet_01"
        private const val TELEPORT_SPOTANIM = "spotanim.vfx_human_teleport_giantsoul_amulet_01"
        private const val TELEPORT_SOUND = "synth.rt_twin_giant_soul_amulet_teleport_01"
        private const val ARRIVE_SOUND = "synth.rt_twin_giant_soul_amulet_teleport_02"
        private const val TELEPORT_DELAY = 2
        private const val ACTION_DELAY = 3
        private val TELEPORT_TYPE = TeleportType.MemberLevel30
        private val DESTINATIONS =
            listOf(
                Destination(CoordGrid(3174, 9898, 0)),
                Destination(CoordGrid(3096, 9833, 0)),
                Destination(CoordGrid(2952, 9574, 0)),
            )
        private val NUMBER = NumberFormat.getIntegerInstance(Locale.UK)
        private fun chargeWord(count: Int): String = if (count == 1) "charge" else "charges"
    }
}
