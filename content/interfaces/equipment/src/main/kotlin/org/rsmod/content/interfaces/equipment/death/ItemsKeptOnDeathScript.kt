package org.rsmod.content.interfaces.equipment.death

import dev.openrune.definition.type.widget.IfEvent
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.refs.params
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHandlingResolver
import org.rsmod.api.death.PlayerDeathPreviewContext
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.isInCombat
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.other.gravestones.GraveFees
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

class ItemsKeptOnDeathScript
@Inject
constructor(
    private val protectedAccess: ProtectedAccessLauncher,
    private val marketPrices: MarketPrices,
    private val handlingResolver: PlayerDeathHandlingResolver,
    private val deathDrops: PlayerDeathDrops,
    private val storageHooks: Set<PlayerDeathStorageHook>,
    private val areaChecker: AreaChecker,
) : PluginScript() {
    private var Player.inInstance by boolVarBit("varbit.player_in_instance")

    override fun ScriptContext.startup() {
        onIfOverlayButton("component.wornitems:deathkeep") { player.selectKeptOnDeath() }
        onIfClose("interface.deathkeep") { player.closeKeptOnDeath() }
    }

    private fun Player.selectKeptOnDeath() {
        if (isInCombat()) {
            mes("You cannot view items kept on death while in combat.")
            return
        }
        if (isAccessProtected) {
            mes("Please finish what you're doing before opening this menu.")
            soundSynth("synth.pillory_wrong")
            return
        }
        protectedAccess.launch(this) {
            stopAction()
            showKeptOnDeath()
        }
    }

    private suspend fun ProtectedAccess.showKeptOnDeath() {
        val deathSettings = DeathSettings()
        val deathInventory = createDeathInventory(deathSettings)
        updateDeathInventory(deathInventory)
        openDeathInventory(deathInventory, deathSettings)
        initChangeListener(deathSettings)
    }

    private fun ProtectedAccess.updateDeathInventory(deathInventory: DeathInventory) {
        invTransmit(deathInventory.lost)
        invTransmit(deathInventory.data)
    }

    private fun ProtectedAccess.openDeathInventory(
        deathInventory: DeathInventory,
        deathSettings: DeathSettings,
    ) {
        ifOpenMainModal("interface.deathkeep")
        deathKeepInit(deathInventory, deathSettings)
        ifSetEvents("component.deathkeep:right", 0..3, IfEvent.PauseButton)
        updateDeathRisk(deathInventory)
    }

    private fun ProtectedAccess.updateDeathRisk(deathInventory: DeathInventory) {
        ifSetText(
            "component.deathkeep:value",
            "Guide risk value:<br><col=ffffff>" +
                "${deathInventory.risk.formatAmount}</col>",
        )
    }

    private suspend fun ProtectedAccess.initChangeListener(settings: DeathSettings) {
        val update = pauseButton()

        ifClose()

        if (update.component != "component.deathkeep:right") {
            return
        }

        val updatedSettings =
            when (val sub = update.subcomponent) {
                0 -> settings.copy(protectItemPrayer = !settings.protectItemPrayer)
                1 -> settings.copy(skullActive = !settings.skullActive)
                2 -> settings.copy(playerKill = !settings.playerKill)
                3 -> settings.copy(wildernessLvl = abs(settings.wildernessLvl - 21))
                else -> throw IllegalStateException("Invalid sub component: $sub")
            }

        val updatedInventory = createDeathInventory(updatedSettings)
        updateDeathInventory(updatedInventory)
        openDeathInventory(updatedInventory, updatedSettings)

        initChangeListener(updatedSettings)
    }

    private fun Player.closeKeptOnDeath() {
        stopInvTransmit(itemsKeptOnDeath)
        stopInvTransmit(itemsKeptOnDeathData)
    }

    private fun ProtectedAccess.createDeathInventory(settings: DeathSettings): DeathInventory {
        val lostInventory = Inventory.create("inv.deathkeep_items")
        val dataInventory = Inventory.create("inv.diango_hols_sack")

        check(lostInventory.size == dataInventory.size) {
            "Unexpected size mismatch for inventories: lost=$lostInventory, data=$dataInventory"
        }

        check(inv.size + worn.size <= lostInventory.size) {
            "Death inventory can only fit `${lostInventory.size}` objs."
        }

        val wildernessLevel = if (settings.wildernessLvl > 0) settings.wildernessLvl else 0
        val context =
            PlayerDeathPreviewContext.create(
                player = player,
                protectItem = settings.protectItemPrayer,
                skulled = settings.skullActive,
                playerKill = settings.playerKill,
                wildernessLevel = wildernessLevel,
                inInstance = player.inInstance,
                inRevenantCaves = areaChecker.inArea("area.revenant_caves", player.coords),
                gamemode = player.gamemode,
            )
        val handling = handlingResolver.resolve(context)

        val result = deathDrops.selectDrops(player, context, handling, storageHooks)

        val entries =
            markItems(result, handling, context).sortedByDescending { marketPriceSingle(it.obj) }
        for (slot in dataInventory.indices) {
            val entry = entries.getOrNull(slot)
            lostInventory.set(slot, entry?.obj)
            // Live marks the empty slots as kept.
            dataInventory.set(slot, entry?.marker ?: InvObj(MARKER_KEPT))
        }

        val lost =
            result.lostTradeable +
                result.lostUntradeable +
                result.supplyPile +
                result.dropped +
                result.deleted

        return DeathInventory(
            kept = result.protectedItems.take(PROTECTED_SLOTS),
            lost = lostInventory,
            data = dataInventory,
            risk = lost.sumOf(::marketPriceTotal),
        )
    }

    /** Pairs each item with the obj `deathkeep_left_redraw` reads to pick its section. */
    private fun markItems(
        result: PlayerDeathDrops.DeathDropResult,
        handling: PlayerDeathHandling,
        context: PlayerDeathContext,
    ): List<MarkedObj> = buildList {
        // The client lists bonds itself.
        val alwaysKept = result.alwaysKept.filterNot { getInvObj(it).param(params.bond_item) }
        for (obj in alwaysKept + result.protectedItems.drop(PROTECTED_SLOTS)) {
            add(MarkedObj(obj, InvObj(MARKER_KEPT)))
        }
        for (obj in result.lostTradeable) {
            add(MarkedObj(obj, lostMarker(obj, handling, context)))
        }
        for (obj in result.lostUntradeable) {
            add(MarkedObj(obj, untradeableMarker(obj, handling, context)))
        }
        // UNVERIFIED: Live recordings all have supply piles turned off.
        for (obj in result.supplyPile) {
            add(MarkedObj(obj, InvObj(MARKER_DROPPED)))
        }
        for (obj in result.dropped) {
            add(MarkedObj(obj, InvObj(MARKER_DROPPED)))
        }
        for (obj in result.deleted) {
            add(MarkedObj(obj, InvObj(MARKER_DELETED)))
        }
    }

    private fun lostMarker(
        obj: InvObj,
        handling: PlayerDeathHandling,
        context: PlayerDeathContext,
    ): InvObj {
        // UNVERIFIED: Items held by a retrieval service are listed with the gravestone.
        if (handling.retrieval != null) {
            return InvObj(MARKER_GRAVE)
        }
        if (!deathDrops.usesGrave(handling)) {
            return InvObj(MARKER_DROPPED)
        }
        val fee = GraveFees.slotFee(marketPriceSingle(obj), obj.count, context.isIronman)
        return amountMarker(MARKER_GRAVE, fee)
    }

    private fun untradeableMarker(
        obj: InvObj,
        handling: PlayerDeathHandling,
        context: PlayerDeathContext,
    ): InvObj =
        when (handling.untradeableHandling) {
            UntradeableHandling.DROP -> lostMarker(obj, handling, context)
            UntradeableHandling.COINS ->
                if (context.isPvpDeath) {
                    InvObj(MARKER_DROPPED)
                } else {
                    amountMarker(MARKER_COINS, deathDrops.untradeableConversionValue(obj))
                }
            UntradeableHandling.DESTROY -> InvObj(MARKER_DELETED)
            UntradeableHandling.KEEP -> InvObj(MARKER_KEPT)
        }

    /** The client reads an amount as the marker's count minus one. */
    private fun amountMarker(marker: String, amount: Long): InvObj =
        InvObj(marker, (amount + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())

    private fun marketPriceSingle(obj: InvObj?): Long {
        if (obj == null) {
            return 0
        }
        val type = getInvObj(obj)
        return (marketPrices[type] ?: type.cost).toLong()
    }

    private fun marketPriceTotal(obj: InvObj?): Long = marketPriceSingle(obj) * (obj?.count ?: 0)

    private data class DeathInventory(
        val kept: List<InvObj>,
        val lost: Inventory,
        val data: Inventory,
        val risk: Long,
    )

    private data class MarkedObj(val obj: InvObj, val marker: InvObj)

    private data class DeathSettings(
        val header: String = "",
        val skullActive: Boolean = false,
        val protectItemPrayer: Boolean = false,
        val wildernessLvl: Int = 0,
        val playerKill: Boolean = false,
    )

    private fun ProtectedAccess.deathKeepInit(inventory: DeathInventory, settings: DeathSettings) {
        val keepObjs = List(PROTECTED_SLOTS) { inventory.kept.getOrNull(it)?.id ?: -1 }
        runClientScript(
            972,
            if (settings.skullActive) 1 else 0,
            if (settings.protectItemPrayer) 1 else 0,
            settings.wildernessLvl,
            if (settings.playerKill) 1 else 0,
            settings.header,
            inventory.kept.size,
            keepObjs[0],
            keepObjs[1],
            keepObjs[2],
            keepObjs[3],
        )
    }

    private companion object {
        private const val PROTECTED_SLOTS = 4
        private const val MARKER_KEPT = "obj.burntfish1"
        private const val MARKER_DELETED = "obj.burntfish3"
        private const val MARKER_GRAVE = "obj.burntfish4"
        private const val MARKER_COINS = "obj.hundred_pirate_burned_fishcake"

        /** "Lost to the player who kills you", or "dropped near where you die" without a killer. */
        private const val MARKER_DROPPED = "obj.jug_bad_wine"
    }
}

private val Player.itemsKeptOnDeath: Inventory
    get() = invMap.getValue("inv.deathkeep_items")

private val Player.itemsKeptOnDeathData: Inventory
    get() = invMap.getValue("inv.diango_hols_sack")
