package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onApNpc5
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.table.sailing.SailingBoatRow
import org.rsmod.content.skills.sailing.BoatEmporium
import org.rsmod.content.skills.sailing.BoatEmporium.openEmporium
import org.rsmod.content.skills.sailing.BoatPart
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatSelection.selectBoat
import org.rsmod.content.skills.sailing.BoatSelectionMode
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.OwnedBoat
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.Shipwrights
import org.rsmod.content.skills.sailing.Shipwrights.beforePandemonium
import org.rsmod.content.skills.sailing.Shipwrights.cantHelpYet
import org.rsmod.content.skills.sailing.Shipwrights.noBoats
import org.rsmod.content.skills.sailing.Shipwrights.noPermission
import org.rsmod.content.skills.sailing.ShipyardEntrance
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * Every port's shipwright: Talk-to's services (buy, customise, recover or destroy a boat),
 * Buy-boat's Boat Emporium and Recover-boat, where a Port Wizard teleports a boat lost at sea or
 * docked elsewhere to this port for a fee. The conversation is the OSRS Wiki's
 * (Transcript:Shipwright Sarah); the recovery's fee, its confirmations, the Port Wizard's lines,
 *. Customising is the shipyard's (ShipyardScript).
 */
class ShipwrightScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val clock: MapClock,
    private val entrance: ShipyardEntrance,
) : PluginScript() {
    /** A Port Wizard at work: who he came for, and the cycle he appeared. */
    private class Wizard(val npc: Npc, val player: Player, val start: Int)

    private val wizards = ArrayList<Wizard>()

    override fun ScriptContext.startup() {
        BoatEmporium.register()
        for (port in SailingPorts.shipwrights) {
            val npc = port.shipwright ?: continue
            onOpNpc1(npc) { talk(it.npc, port) }
            onApNpc1(npc) { across(it.npc) { talk(it, port) } }
            onOpNpc3(npc) { buyBoat(it.npc, port) }
            onApNpc3(npc) { across(it.npc) { buyBoat(it, port) } }
            onOpNpc5(npc) { recoverBoat(it.npc, port) }
            onApNpc5(npcType(npc)) { across(it.npc) { recoverBoat(it, port) } }
        }
        onPlayerLogout { BoatEmporium.forget(player) }
        onEvent<GameLifecycle.StartCycle> { tickWizards() }
    }

    private fun npcType(npc: String): NpcServerType =
        checkNotNull(ServerCacheManager.getNpc(npc.asRSCM(RSCMType.NPC))) { "No npc $npc" }

    /** Shipwrights stand behind counters, so they are reached across them. */
    private suspend fun ProtectedAccess.across(npc: Npc, action: suspend ProtectedAccess.(Npc) -> Unit) {
        if (isWithinDistance(npc, ACROSS_RANGE)) {
            action(npc)
            return
        }
        apRange(ACROSS_RANGE)
    }

    /* Talk-to */

    private suspend fun ProtectedAccess.talk(npc: Npc, port: SailingPort) {
        if (!Shipwrights.hasCompletedPandemonium(player)) {
            startDialogue(npc) { beforePandemonium() }
            return
        }
        var service = Service.None
        startDialogue(npc) {
            chatNpc(happy, "Greetings! What can I do for you?")
            val choice =
                choice5(
                    "I'd like to buy a new boat.",
                    Service.Buy,
                    "I'd like to customise a boat.",
                    Service.Customise,
                    "I'd like to recover a boat.",
                    Service.Recover,
                    "I'd like to destroy a boat.",
                    Service.Destroy,
                    "Nothing, thanks.",
                    Service.None,
                )
            when (choice) {
                Service.Buy -> {
                    chatPlayer(neutral, "I'd like to buy a new boat.")
                    if (!Shipwrights.mayUseDocks(access, port)) {
                        noPermission(port, "buy")
                        return@startDialogue
                    }
                    chatNpc(happy, "Of course! Which one would you like?")
                }
                Service.Customise -> {
                    chatPlayer(neutral, "I'd like to customise a boat.")
                    if (!Shipwrights.mayUseDocks(access, port)) {
                        noPermission(port, "customise")
                        return@startDialogue
                    }
                    if (!Shipwrights.ownsBoats(player)) {
                        noBoats()
                        return@startDialogue
                    }
                    chatNpc(
                        happy,
                        "Not a problem. Just let me know which boat you want to customise and I'll get " +
                            "things set up for you.",
                    )
                }
                Service.Recover -> {
                    chatPlayer(neutral, "I'd like to recover a boat.")
                    if (!Shipwrights.mayUseDocks(access, port)) {
                        noPermission(port, "recover")
                        return@startDialogue
                    }
                    if (!Shipwrights.ownsBoats(player)) {
                        noBoats()
                        return@startDialogue
                    }
                    chatNpc(
                        happy,
                        "Certainly! Let me know which boat you want retrieving and I'll call in a port " +
                            "wizard to teleport it over.",
                    )
                }
                Service.Destroy -> {
                    chatPlayer(neutral, "I'd like to destroy a boat.")
                    if (!Shipwrights.ownsBoats(player)) {
                        noBoats()
                        return@startDialogue
                    }
                    chatNpc(happy, "Yes, I can sort that for you. We love a bit of free scrap here.")
                }
                Service.None -> {
                    chatPlayer(neutral, "Nothing, thanks.")
                    chatNpc(neutral, "Fair enough.")
                    return@startDialogue
                }
            }
            service = choice
        }
        when (service) {
            Service.Buy -> openEmporium(port)
            Service.Customise -> entrance.customise?.invoke(this, port)
            Service.Recover -> chooseRecovery(npc, port)
            Service.Destroy -> chooseDestroy(npc, port)
            Service.None -> Unit
        }
    }

    private enum class Service {
        Buy,
        Customise,
        Recover,
        Destroy,
        None,
    }

    /* Buy-boat */

    private suspend fun ProtectedAccess.buyBoat(npc: Npc, port: SailingPort) {
        if (!Shipwrights.hasCompletedPandemonium(player)) {
            startDialogue(npc) { cantHelpYet() }
            return
        }
        if (!Shipwrights.mayUseDocks(this, port)) {
            startDialogue(npc) { noPermission(port, "buy") }
            return
        }
        openEmporium(port)
    }

    /* Recover-boat */

    private suspend fun ProtectedAccess.recoverBoat(npc: Npc, port: SailingPort) {
        if (!Shipwrights.hasCompletedPandemonium(player)) {
            startDialogue(npc) { cantHelpYet() }
            return
        }
        if (!Shipwrights.mayUseDocks(this, port)) {
            startDialogue(npc) { noPermission(port, "recover") }
            return
        }
        if (!Shipwrights.ownsBoats(player)) {
            startDialogue(npc) { noBoats() }
            return
        }
        chooseRecovery(npc, port)
    }

    /**
     * The boat chosen in the selection. A tick later, a boat with anything in its hold gets the
     * shipwright's warning and a menu; otherwise the cost is confirmed (until "don't ask again") or
     * the wizard comes at once.
     */
    private suspend fun ProtectedAccess.chooseRecovery(npc: Npc, port: SailingPort) {
        val slot = selectBoat(BoatSelectionMode.Recover, port) ?: return
        recoverable(slot, port) ?: return
        delay(1)
        val boat = recoverable(slot, port) ?: return
        val fee = recoveryFee(player, boat)
        if (CargoHold.hasCargo(CargoHold.inventory(player, slot))) {
            var recover = false
            startDialogue(npc) {
                chatNpc(
                    neutral,
                    "Ah, it seems there's something in the cargo hold of that boat. If the port wizard " +
                        "recovers the boat, any fish, salvage, crates or bounty parts will be lost.",
                )
                recover =
                    choice2(
                        "Yes, recover it without cargo.",
                        true,
                        "No, I'd like to keep my cargo.",
                        false,
                        title = "Recover your boat for ${coins(fee)} coins? Some cargo will be lost.",
                    )
                if (!recover) {
                    chatPlayer(neutral, "I won't bother then. I'd like to keep my cargo.")
                    chatNpc(neutral, "Understandable. Come back at any time.")
                }
            }
            if (!recover) {
                return
            }
        } else if (player.vars[COST_WARNING_DISMISSED] == 0) {
            var answer = CostAnswer.No
            startDialogue(npc) {
                answer =
                    choice3(
                        "Yes, pay ${coins(fee)} coins.",
                        CostAnswer.Yes,
                        "Yes, pay ${coins(fee)} coins and don't ask again.",
                        CostAnswer.YesAlways,
                        "No, don't pay.",
                        CostAnswer.No,
                        title = "Recover your boat for ${coins(fee)} coins?",
                    )
            }
            if (answer == CostAnswer.No) {
                return
            }
            if (answer == CostAnswer.YesAlways) {
                VarPlayerIntMapSetter.set(player, COST_WARNING_DISMISSED, 1)
            }
        } else {
            recoverNow(npc, port, slot)
            return
        }
        // A menu's yes: the menu closes, and the wizard comes on the next tick.
        ifClose()
        delay(1)
        recoverNow(npc, port, slot)
    }

    private enum class CostAnswer {
        Yes,
        YesAlways,
        No,
    }

    /** The boat in [slot], if it can be recovered to [port]; otherwise says why. */
    private fun ProtectedAccess.recoverable(slot: Int, port: SailingPort): OwnedBoat? {
        val boat = PlayerBoats.get(player, slot)
        if (boat == null || boats.boatOf(player)?.slot == slot) {
            mes("You can't choose that boat at the moment.")
            return null
        }
        if (boat.portId == port.portId) {
            mes("That boat is already at the nearby dock. There's no need to recover it.")
            return null
        }
        return boat
    }

    /** Pays, moors the boat here, empties what the hold loses, and calls the Port Wizard. */
    private suspend fun ProtectedAccess.recoverNow(npc: Npc, port: SailingPort, slot: Int) {
        val boat = recoverable(slot, port) ?: return
        if (!pay(recoveryFee(player, boat))) {
            return
        }
        val cause =
            when {
                boat.isCapsized -> Cause.Capsized
                boat.isLost -> Cause.Lost
                else -> Cause.Docked
            }
        PlayerBoats.setPort(player, slot, port)
        CargoHold.loseCargo(CargoHold.inventory(player, slot), player)
        castRecovery()
        delay(WIZARD_DONE)
        startDialogue(npc) {
            if (cause == Cause.Docked) {
                chatNpc(happy, "All done! The boat is now docked here at ${port.theName}.")
                chatPlayer(happy, "Thanks!")
                return@startDialogue
            }
            val because = if (cause == Cause.Capsized) "it had capsized" else "it was lost at sea"
            chatNpc(
                neutral,
                "All done! The boat is now docked here at ${port.theName}. However, I'm afraid that " +
                    "because $because, the port wizard won't have been able to recover any fish, " +
                    "salvage, crates or bounty parts from your cargo hold.",
            )
            chatPlayer(neutral, "Ah, I see. Thanks anyway.")
        }
    }

    private enum class Cause {
        Docked,
        Lost,
        Capsized,
    }

    /**
     * The shipwright's fee (OSRS Wiki, Shipwright): the boat's retrieval cost, plus 5% of it per
     * hull tier above wooden and half of it again when the boat capsized, rounded down.
     */
    private fun recoveryFee(player: Player, boat: OwnedBoat): Int {
        val base = SailingBoatRow.all().first { it.typeId == boat.type.typeId }.retrievalCost
        val hullTier = BoatParts.built(player, boat.slot, boat.type, BoatPart.Hull)?.index ?: 0
        val twentieths = 20 + hullTier + if (boat.isCapsized) 10 else 0
        return (base.toLong() * twentieths / 20).toInt()
    }

    /** Takes the fee from the bank, saying so, or else from the inventory, which says nothing. */
    private fun ProtectedAccess.pay(fee: Int): Boolean {
        if (fee <= 0) {
            return true
        }
        if (bank.count(COINS) >= fee && invDel(bank, COINS, fee).success) {
            mes("Payment has been taken from your bank.")
            return true
        }
        if (inv.count(COINS) >= fee && invDel(inv, COINS, fee).success) {
            return true
        }
        // Live's reply to a player who can't pay is unknown.
        mes("You need ${coins(fee)} coins to recover that boat.")
        return false
    }

    /* The Port Wizard */

    /** A Port Wizard teleports in next to the player, facing them; the rest follows on the clock. */
    private fun ProtectedAccess.castRecovery() {
        val npc = Npc(PORT_WIZARDS.random(), besideOrAt(player.coords))
        npcRepo.add(npc, WIZARD_GONE)
        npc.facePlayer(player)
        npc.anim(TELEPORT_IN_SEQ)
        npc.spotanim(TELEPORT_IN_SPOT)
        soundSynth(TELEPORT_IN_SOUND)
        wizards += Wizard(npc, player, clock.cycle)
    }

    /** The wizard's line, the cast and the teleport out, keyed to when he appeared. */
    private fun tickWizards() {
        if (wizards.isEmpty()) {
            return
        }
        val now = clock.cycle
        for (wizard in wizards.toList()) {
            val npc = wizard.npc
            when (now - wizard.start) {
                WIZARD_SAY -> npc.say(WIZARD_LINES.random())
                WIZARD_CAST -> {
                    npc.anim(CAST_SEQ, delay = CAST_DELAY)
                    npc.spotanim(CAST_SPOT, delay = CAST_DELAY)
                    wizard.player.soundSynth(CAST_SOUND, delay = CAST_SOUND_DELAY)
                }
                WIZARD_LEAVE -> {
                    npc.anim(TELEPORT_OUT_SEQ, delay = TELEPORT_OUT_DELAY)
                    npc.spotanim(TELEPORT_OUT_SPOT, delay = TELEPORT_OUT_DELAY + 1)
                    wizard.player.soundSynth(TELEPORT_OUT_SOUND, delay = TELEPORT_OUT_DELAY)
                }
            }
            if (now - wizard.start >= WIZARD_GONE) {
                wizards.remove(wizard)
            }
        }
    }

    /** A tile next to [origin], chosen at random among the open ones, or [origin] itself. */
    private fun besideOrAt(origin: CoordGrid): CoordGrid {
        val open =
            (-1..1)
                .flatMap { dx -> (-1..1).map { dz -> origin.translate(dx, dz) } }
                .filter { it != origin }
                .filter { tile -> collision[tile.x, tile.z, tile.level] and CollisionFlag.BLOCK_WALK == 0 }
        return open.randomOrNull() ?: origin
    }

    /* Destroy */

    /**
     * "I'd like to destroy a boat.": the boat selection, then, with anything in its hold, the
     * shipwright's warning, and "Are you sure you want to destroy your boat?".
     */
    private suspend fun ProtectedAccess.chooseDestroy(npc: Npc, port: SailingPort) {
        val slot = selectBoat(BoatSelectionMode.Destroy, port) ?: return
        if (!destroyable(slot)) {
            mes("You can't choose that boat at the moment.")
            return
        }
        delay(1)
        startDialogue(npc) {
            if (CargoHold.hasCargo(CargoHold.inventory(player, slot))) {
                chatNpc(
                    neutral,
                    "It looks like you have items stored in your cargo hold. I must warn you that these " +
                        "will be lost if the boat is destroyed.",
                )
            }
            val destroy =
                choice2(
                    "Yes, destroy it.",
                    true,
                    "No, don't destroy it.",
                    false,
                    title = "Are you sure you want to destroy your boat?",
                )
            if (!destroy || !access.destroyable(slot)) {
                return@startDialogue
            }
            PlayerBoats.remove(player, slot)
            chatNpc(happy, "There you go. Your boat has been broken up into scrap.")
        }
    }

    /** Owned, and not out at sea or in the shipyard under the player. */
    private fun ProtectedAccess.destroyable(slot: Int): Boolean =
        PlayerBoats.get(player, slot) != null && boats.boatOf(player)?.slot != slot

    private fun coins(amount: Int): String = "%,d".format(amount)

    private companion object {
        const val ACROSS_RANGE = 2
        const val COINS = "obj.coins"

        /** `boat_retrieve_cost_warning_dismissed`: while 0, a recovery asks before paying. */
        const val COST_WARNING_DISMISSED = "varbit.boat_retrieve_cost_warning_dismissed"

        /** Port Wizards Perrie, Peter and Petra; one appears for each recovery. */
        val PORT_WIZARDS =
            listOf("npc.sailing_port_wizard_1", "npc.sailing_port_wizard_2", "npc.sailing_port_wizard_3")
        val WIZARD_LINES =
            listOf(
                "Another recovery? This won't take long...",
                "Need a recovery? One moment please...",
                "Recovery is it? Right, give me a moment...",
            )

        /** Ticks after the wizard appears: his line, the cast, the shipwright's word, out, gone. */
        const val WIZARD_SAY = 2
        const val WIZARD_CAST = 3
        const val WIZARD_DONE = 5
        const val WIZARD_LEAVE = 6
        const val WIZARD_GONE = 9

        const val TELEPORT_IN_SEQ = "seq.human_castteleport_reverse"
        const val TELEPORT_IN_SPOT = "spotanim.teleport_reverse"
        const val TELEPORT_IN_SOUND = "synth.teleport_reverse"
        const val CAST_SEQ = "seq.human_castsuperheatitem"
        const val CAST_SPOT = "spotanim.boat_retrieve_cast"
        const val CAST_DELAY = 10
        const val CAST_SOUND = "synth.boat_retrieve_cast"
        const val CAST_SOUND_DELAY = 35
        const val TELEPORT_OUT_SEQ = "seq.human_castteleport"
        const val TELEPORT_OUT_SPOT = "spotanim.teleport_casting"
        const val TELEPORT_OUT_SOUND = "synth.teleport_all"
        const val TELEPORT_OUT_DELAY = 18
    }
}
